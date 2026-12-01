package com.Atom2Universe.app.games.pixel

import com.Atom2Universe.app.studio.dsp.Clap
import com.Atom2Universe.app.studio.dsp.GxSynth
import com.Atom2Universe.app.studio.dsp.Hat
import com.Atom2Universe.app.studio.dsp.Instrument
import com.Atom2Universe.app.studio.dsp.Kick
import com.Atom2Universe.app.studio.dsp.PingPongDelay
import com.Atom2Universe.app.studio.dsp.PolySynth
import com.Atom2Universe.app.studio.dsp.Snare
import com.Atom2Universe.app.studio.dsp.StereoReverb
import com.Atom2Universe.app.studio.dsp.SynthPresets
import com.Atom2Universe.app.studio.dsp.Tom
import kotlin.math.exp

/**
 * Les sons d'un morceau en mode Studio : un son du synthé du Studio ([SynthPresets], par identifiant) pour la mélodie,
 * les arpèges, la basse, la nappe qui tient les accords et la contre-voix.
 */
class PxKit(val lead: String, val arp: String, val bass: String, val pad: String, val counter: String = lead)

/**
 * Un morceau des jeux pixel : un accord par mesure ([chords], « Am F C G ») et une mesure de mélodie de 16 doubles
 * croches par mesure ([lead] : `e5` une note, `-` tenir, `.` couper). [programs] : les instruments SCC (numéros
 * General MIDI) de la mélodie, des arpèges, de la basse et, s'il y est, de la contre-voix (sinon celui des arpèges).
 * [kit] : ses sons en mode Studio. [bassStyle] et [drumStyle] : une ligne de [PxMusic.BASS] et de [PxMusic.DRUMS].
 * [kits] et [kitOfBar] (mode Studio) : des sons qui changent en cours de morceau, le rang dans [kits] de chaque mesure
 * (un répertoire habille chacune de ses pièces autrement).
 */
class PxSong(val bpm: Int, val loop: Boolean, chords: String, lead: List<String>, val bassStyle: Int, val drumStyle: Int,
             val programs: IntArray, val kit: PxKit? = null, val kits: List<PxKit>? = null, val kitOfBar: IntArray? = null,
             /** La première mesure de chaque pièce d'un répertoire : un morceau qui boucle part d'une pièce au hasard. */
             val pieceStarts: IntArray? = null) {
    internal val roots: IntArray
    internal val minor: BooleanArray
    internal val lead: Array<IntArray>
    val bars: Int

    init {
        val c = chords.split(' ')
        bars = c.size
        roots = IntArray(bars) { PxMusic.note(c[it].removeSuffix("m").lowercase() + "3") }
        minor = BooleanArray(bars) { c[it].endsWith("m") }
        this.lead = lead.map { bar ->
            val t = bar.trim().split(Regex("\\s+"))
            require(t.size == 16) { "Mesure de ${t.size} pas : $bar" }
            IntArray(16) { when (t[it]) { "-" -> PxMusic.HOLD; "." -> PxMusic.REST; else -> PxMusic.note(t[it]) } }
        }.toTypedArray()
        require(bassStyle in PxMusic.BASS.indices && drumStyle in PxMusic.DRUMS.indices)
        require(kitOfBar == null || (kits != null && kitOfBar.size == bars && kitOfBar.all { it in kits.indices }))
    }
}

/**
 * La musique des jeux pixel, en deux sonorités :
 * - puce ([studio] faux) : les voix passent par le moteur SCC du Studio ([GxSynth]) et la batterie du Studio est un
 *   peu dégradée pour sonner « puce » ;
 * - Studio ([studio] vrai) : le synthé du Studio ([PolySynth], les sons du [PxKit] de chaque morceau), une nappe qui
 *   tient les accords, la réverbération et l'écho du Studio, la batterie nette et la « pompe » sur la grosse caisse.
 * Voix : mélodie, arpèges, basse, contre-voix (et la nappe en mode Studio).
 *
 * Le jeu donne une intensité de 0 (calme) à 3 (déluge) ; les couches entrent et sortent au début d'une mesure :
 * - 0 : mélodie douce, basse sur les temps forts, charleston léger (en mode Studio, le son est étouffé) ;
 * - 1 : arpèges en croches, basse complète, grosse caisse et caisse claire ;
 * - 2 : arpèges en doubles croches, batterie complète avec ses deux variantes, roulement toutes les 4 mesures ;
 * - 3 : contre-voix, charleston en doubles croches, clap, cymbale toutes les 8 mesures.
 * Une montée s'annonce par un roulement de toms sur le dernier temps ; une descente attend deux mesures calmes.
 *
 * Chaque tour du morceau change quelque chose : un tour sur deux, la mélodie s'orne (sauts d'octave sur les notes
 * tenues) et les arpèges changent de dessin ; au troisième et au quatrième tour, tout monte d'un ton.
 *
 * Tout tourne dans le fil audio, sans allocation ; [play] et [intensity] peuvent venir de n'importe quel fil.
 */
class PxMusic(private val rate: Int, songs: List<PxSong>, private val studio: Boolean = false) {
    @Volatile private var songs = songs
    @Volatile private var swapped = false
    @Volatile private var wantedTrack = -1
    @Volatile private var wantedLevel = 1

    /** Le morceau à jouer (-1 : silence). Les morceaux qui ne bouclent pas sont joués à l'intensité 2. */
    fun play(track: Int) { wantedTrack = track }

    /**
     * Change de répertoire (les morceaux classiques ou les originaux, rangés aux mêmes numéros) : le morceau en cours
     * reprend au début dans l'autre répertoire.
     */
    fun library(list: List<PxSong>) { if (list !== songs) { songs = list; swapped = true } }

    /** L'intensité voulue, de 0 à 3 : elle prend effet au début de la mesure suivante. */
    fun intensity(level: Int) { wantedLevel = level.coerceIn(0, 3) }

    private var track = -1
    private var song: PxSong? = null
    private var index = 0
    private var stepLeft = 0
    private var pass = 0
    private var shift = 0
    /** L'intensité qui sonne en ce moment. */
    var level = 1; private set
    private var calmBars = 0
    private var rising = false
    private var crash = false
    private var leadNote = -1
    private var holdRun = 0
    private var kitNow = -1

    private val voices: Array<Instrument> = Array(4) { if (studio) PolySynth(rate, POLY[it]) else GxSynth(rate, 2, it) }
    private val pad: PolySynth? = if (studio) PolySynth(rate, 6) else null
    private val padNotes = IntArray(3) { -1 }
    private val held = IntArray(4) { -1 }
    private val kick = Kick(rate)
    private val snare = Snare(rate)
    private val clap = Clap(rate)
    private val hat = Hat(rate, false)
    private val openHat = Hat(rate, true)
    private val tom = Tom(rate)
    private val cymbal = Hat(rate, true).apply { setVoice(2, -2, 150) }
    private val drums = arrayOf(kick, snare, clap, hat, openHat, tom, cymbal)
    private val left = FloatArray(CHUNK)
    private val right = FloatArray(CHUNK)
    private val reverbBus = FloatArray(CHUNK)
    private val delayBus = FloatArray(CHUNK)
    private val reverb: StereoReverb? = if (studio) StereoReverb(rate).apply { roomSize = .7f; damping = .55f } else null
    private val echo: PingPongDelay? = if (studio) PingPongDelay(rate).apply { feedback = .35f } else null
    // La pompe : l'enveloppe de la grosse caisse, qui creuse la basse, la nappe et les arpèges à chaque coup.
    private val duck: FloatArray? = if (studio) FloatArray(CHUNK) else null
    private var duckEnv = 0f
    private var duckRising = false
    private val duckAttack = (1.0 - exp(-1.0 / (.0015 * rate))).toFloat()
    private var duckRelease = 0f

    init {
        for ((i, d) in drums.withIndex()) { d.level = DRUM_GAIN[i]; d.crush = if (studio) 0f else CRUSH; d.reverbSend = if (studio) DRUM_REVERB[i] else 0f }
        for ((i, v) in voices.withIndex()) {
            v.level = if (studio) STUDIO_GAIN[i] else GAIN[i]
            if (studio) { v.reverbSend = REVERB[i]; v.delaySend = DELAY[i]; v.pump = PUMP[i] }
        }
        pad?.apply { level = PAD_GAIN; reverbSend = .5f; pump = .6f }
    }

    /** Ajoute [count] échantillons de musique à out[0 until count]. [audible] faux : le morceau avance sans être calculé. */
    fun mix(out: FloatArray, count: Int, audible: Boolean) {
        if (wantedTrack != track || swapped) { swapped = false; start(wantedTrack) }
        var done = 0
        while (done < count) {
            val s = song ?: return
            if (stepLeft <= 0) {
                step(s)
                stepLeft = rate * 15 / s.bpm
                if (song == null) return
            }
            // Les notes tombent au bon échantillon : on ne calcule jamais par-dessus une frontière de pas.
            val c = minOf(count - done, stepLeft, CHUNK)
            stepLeft -= c
            if (audible) render(out, done, c)
            done += c
        }
    }

    private fun render(out: FloatArray, at: Int, c: Int) {
        left.fill(0f, 0, c); right.fill(0f, 0, c); reverbBus.fill(0f, 0, c); delayBus.fill(0f, 0, c)
        val d = duck
        if (d != null) pumpEnvelope(d, c)
        for (v in voices) v.render(left, right, reverbBus, delayBus, 0, c, d)
        pad?.render(left, right, reverbBus, delayBus, 0, c, d)
        for (dr in drums) dr.render(left, right, reverbBus, delayBus, 0, c)
        val verb = reverb; val ech = echo
        if (verb != null && ech != null) {
            verb.process(reverbBus, left, right, 0, c, REVERB_WET)
            ech.process(delayBus, left, right, 0, c, DELAY_WET)
            for (k in 0 until c) out[at + k] += (left[k] + right[k]) * (CENTER * .5f)
        } else {
            // Tout au centre : le canal gauche seul, remis à son niveau (le panoramique y laisse 1/√2).
            for (k in 0 until c) out[at + k] += left[k] * CENTER
        }
    }

    private fun pumpEnvelope(d: FloatArray, c: Int) {
        if (!duckRising && duckEnv <= 1e-4f) { d.fill(0f, 0, c); duckEnv = 0f; return }
        var e = duckEnv
        for (i in 0 until c) {
            if (duckRising) { e += (1f - e) * duckAttack; if (e > .995f) { e = 1f; duckRising = false } } else e *= duckRelease
            d[i] = e
        }
        duckEnv = e
    }

    private fun start(t: Int) {
        track = t; song = songs.getOrNull(t)
        index = 0; stepLeft = 0; pass = 0; shift = 0; calmBars = 0; rising = false; crash = false; leadNote = -1; holdRun = 0
        for (v in voices) if (v is GxSynth) v.clear() else v.allOff()
        pad?.allOff()
        held.fill(-1); padNotes.fill(-1)
        for (d in drums) d.allOff()
        duckEnv = 0f; duckRising = false
        val s = song ?: return
        // Un répertoire qui boucle ne recommence pas toujours par la même pièce : il part de l'une d'elles, au hasard.
        val starts = s.pieceStarts
        if (s.loop && starts != null && starts.size > 1) index = starts[Math.floorMod(System.nanoTime().toInt() xor (System.nanoTime() ushr 20).toInt(), starts.size)] * 16
        if (studio) {
            kitNow = -1
            dress(s.kits?.get(s.kitOfBar!![index / 16]) ?: s.kit ?: DEFAULT_KIT)
            echo?.delaySeconds = 3f * 15f / s.bpm
            duckRelease = exp(-1.0 / (60.0 / s.bpm * PUMP_BEATS * rate)).toFloat()
        } else {
            for (i in 0 until 3) (voices[i] as GxSynth).select(false, s.programs[i])
            (voices[COUNTER] as GxSynth).select(false, s.programs.getOrElse(3) { s.programs[1] })
        }
        level = if (s.loop) wantedLevel else 2
        muffle()
    }

    /** Mode Studio : les sons d'un habillage, sur les quatre voix et la nappe. */
    private fun dress(kit: PxKit) {
        val ids = arrayOf(kit.lead, kit.arp, kit.bass, kit.counter)
        for (i in 0 until 4) (voices[i] as PolySynth).patch = SynthPresets.byId(ids[i])
        pad?.patch = SynthPresets.byId(kit.pad)
    }

    private fun play(voice: Int, midi: Int, velocity: Float) {
        if (held[voice] >= 0) voices[voice].noteOff(held[voice])
        held[voice] = midi
        if (midi >= 0) voices[voice].noteOn(midi, velocity)
    }

    private fun step(s: PxSong) {
        if (index >= s.bars * 16) {
            if (!s.loop) { for (i in 0 until 4) play(i, -1, 0f); padChord(-1, 0, 0f); song = null; return }
            index = 0; pass++
            shift = if (s.bars >= 8) KEY_SHIFT[pass % KEY_SHIFT.size] else 0
        }
        val bar = index / 16; val pos = index % 16
        if (pos == 0) newBar(s, bar)
        // Une montée en vue : un roulement de toms sur le dernier temps l'annonce.
        if (pos == 12 && s.loop && wantedLevel > level) rising = true
        val root = s.roots[bar] + shift
        val third = if (s.minor[bar]) 3 else 4
        if (pos == 0) padChord(root, third, if (level == 0) .4f else .55f)
        lead(s, bar, pos, root, third)
        arp(bar, pos, root, third)
        bass(s, pos, root)
        drums(s, bar, pos)
        index++
    }

    private fun newBar(s: PxSong, bar: Int) {
        // Une nouvelle pièce du répertoire : ses propres sons.
        val kits = s.kits; val kitOfBar = s.kitOfBar
        if (studio && kits != null && kitOfBar != null && kitOfBar[bar] != kitNow) {
            if (kitNow >= 0) for (i in 0 until 4) play(i, -1, 0f)
            kitNow = kitOfBar[bar]; dress(kits[kitNow])
        }
        val want = if (s.loop) wantedLevel else 2
        crash = false
        val before = level
        if (want > level) {
            level = want; calmBars = 0
            crash = level >= 2
        } else if (want < level) {
            if (++calmBars >= 2) { level--; calmBars = 0 }
        } else calmBars = 0
        if (level == 3 && bar % 8 == 0) crash = true
        if (level < 3 && held[COUNTER] >= 0) play(COUNTER, -1, 0f)
        if (level == 0 && held[ARP] >= 0) play(ARP, -1, 0f)
        if (level != before) muffle()
        rising = false
    }

    /** Mode Studio : au calme, la mélodie et la nappe passent sous un filtre qui les étouffe. */
    private fun muffle() {
        if (!studio) return
        val f = if (level == 0) MUFFLE else 0f
        voices[LEAD].filterSweep = f; voices[COUNTER].filterSweep = f; pad?.filterSweep = f
    }

    /** La nappe tient l'accord de la mesure : fondamentale, tierce et quinte, à l'octave au-dessus de la basse. */
    private fun padChord(root: Int, third: Int, velocity: Float) {
        val p = pad ?: return
        for (n in padNotes) if (n >= 0) p.noteOff(n)
        if (root < 0) { padNotes.fill(-1); return }
        padNotes[0] = root + 12; padNotes[1] = root + 12 + third; padNotes[2] = root + 19
        for (n in padNotes) p.noteOn(n, velocity)
    }

    private fun lead(s: PxSong, bar: Int, pos: Int, root: Int, third: Int) {
        val line = s.lead[bar % s.lead.size]
        when (val tok = line[pos]) {
            HOLD -> {
                holdRun++
                // Un tour sur deux, une note longue saute à l'octave le temps d'une double croche.
                if (leadNote >= 0 && level >= 2 && pass % 2 == 1) {
                    val next = if (pos < 15) line[pos + 1] else REST
                    if (holdRun == 2 && next == HOLD) play(LEAD, leadNote + 12, .6f)
                    else if (holdRun == 3 && held[LEAD] == leadNote + 12) play(LEAD, leadNote, .75f)
                }
            }
            REST -> {
                play(LEAD, -1, 0f); leadNote = -1
                if (held[COUNTER] >= 0) play(COUNTER, -1, 0f)
            }
            else -> {
                leadNote = tok + shift; holdRun = 0
                play(LEAD, leadNote, if (level == 0) .7f else 1f)
                if (level == 3) play(COUNTER, harmony(leadNote, root, third), .55f)
            }
        }
    }

    private fun arp(bar: Int, pos: Int, root: Int, third: Int) {
        if (level == 0) return
        // Intensité 1 : en croches seulement.
        if (level == 1 && pos % 2 == 1) return
        val shape = ARPS[(pass + bar / 4) % ARPS.size]
        val off = when (shape[pos % shape.size]) { 0 -> 0; 1 -> third; 2 -> 7; else -> 12 }
        val octave = if (level == 3 && bar % 2 == 1) 24 else 12
        play(ARP, root + octave + off, if (level == 1) .65f else .8f)
    }

    private fun bass(s: PxSong, pos: Int, root: Int) {
        val b = if (level == 0) when (pos) { 0, 8 -> 0; 6, 14 -> -2; else -> -1 } else BASS[s.bassStyle][pos]
        if (b >= 0) play(BASS_VOICE, root - 12 + b, if (level == 0) .8f else 1f) else if (b == -2) play(BASS_VOICE, -1, 0f)
    }

    private fun hitKick(velocity: Float) {
        kick.noteOn(60, velocity)
        duckRising = true
    }

    private fun drums(s: PxSong, bar: Int, pos: Int) {
        val style = DRUMS[s.drumStyle]
        val groove = if (level >= 2 && (bar / 4 + pass) % 2 == 1) style.b else style.a
        if (crash && pos == 0) cymbal.noteOn(60, .8f)
        if (rising && pos >= 12) {
            tom.noteOn(TOMS_UP[pos - 12], .55f + .12f * (pos - 12))
            if (pos == 12) hitKick(1f)
            hats(groove, bar, pos)
            return
        }
        if (level == 0) {
            if (groove.hat[pos] != '.') closedHat(.45f)
            if (pos == 0) hitKick(.55f)
            return
        }
        if (s.loop && level >= 2 && bar % 4 == 3 && pos >= 12) {
            if (pos == 12) hitKick(1f)
            if ((bar / 4) % 2 == 0) snare.noteOn(60, SNARE_ROLL[pos - 12])
            else tom.noteOn(TOMS_DOWN[pos - 12], .75f)
            hats(groove, bar, pos)
            return
        }
        val k = groove.kick[pos]
        if (k == 'x' || (k == 'g' && level >= 2)) hitKick(if (k == 'x') 1f else .5f)
        val sn = groove.snare[pos]
        if (sn == 'x') { snare.noteOn(60, 1f); if (level == 3) clap.noteOn(60, .8f) }
        else if (sn == 'g' && level >= 2) snare.noteOn(60, .35f)
        hats(groove, bar, pos)
    }

    private fun hats(groove: Groove, bar: Int, pos: Int) {
        val h = groove.hat[pos]
        // `o` : un charleston ouvert dès l'intensité 2 (fermé avant).
        if (h == 'o' && level >= 2) { openHat.noteOn(60, .7f); return }
        if (level >= 2 && pos == 14 && bar % 2 == 1) { openHat.noteOn(60, .6f); return }
        if (h != '.') closedHat(if (level == 1) .6f else .8f)
        else if (level == 3) closedHat(.4f)
    }

    private fun closedHat(velocity: Float) {
        openHat.choke()
        hat.noteOn(60, velocity)
    }

    /** Une note de l'accord, une tierce à une sixte sous la mélodie. */
    private fun harmony(note: Int, root: Int, third: Int): Int {
        for (k in 3..9) {
            val iv = ((note - k - root) % 12 + 12) % 12
            if (iv == 0 || iv == third || iv == 7) return note - k
        }
        return note - 12
    }

    /**
     * Une mesure de batterie : 16 pas par ligne, `x` un coup, `g` un coup fantôme (doux, dès l'intensité 2) ; dans la
     * ligne du charleston, `o` est un charleston ouvert dès l'intensité 2.
     */
    class Groove(val kick: String, val snare: String, val hat: String) {
        init { require(kick.length == 16 && snare.length == 16 && hat.length == 16) }
    }

    /** Un style de batterie : la mesure de base et sa variante, jouée une phrase de 4 mesures sur deux dès l'intensité 2. */
    class DrumStyle(val a: Groove, val b: Groove)

    companion object {
        const val HOLD = -1
        const val REST = -2
        private val NAMES = mapOf('c' to 0, 'd' to 2, 'e' to 4, 'f' to 5, 'g' to 7, 'a' to 9, 'b' to 11)

        /** Numéro MIDI d'une note écrite `c4`, `f#3`, `bb4`. */
        fun note(name: String): Int {
            var semi = NAMES.getValue(name[0]); var i = 1
            if (name[i] == '#') { semi++; i++ } else if (name[i] == 'b') { semi--; i++ }
            return 12 * (name.substring(i).toInt() + 1) + semi
        }

        private const val CHUNK = 256
        private const val LEAD = 0
        private const val ARP = 1
        private const val BASS_VOICE = 2
        private const val COUNTER = 3
        /** Niveau de chaque voix SCC dans le mélange : mélodie, arpèges, basse, contre-voix. */
        private val GAIN = floatArrayOf(.19f, .15f, .42f, .09f)
        /** Mode Studio : niveau, voix, envoi à la réverbération et à l'écho, pompe de chaque voix (mêmes rangs). */
        private val STUDIO_GAIN = floatArrayOf(.16f, .1f, .3f, .07f)
        private val POLY = intArrayOf(4, 4, 2, 3)
        private val REVERB = floatArrayOf(.25f, .2f, 0f, .3f)
        private val DELAY = floatArrayOf(.3f, .2f, 0f, .1f)
        private val PUMP = floatArrayOf(0f, .35f, .45f, .2f)
        private const val PAD_GAIN = .1f
        private const val REVERB_WET = .3f
        private const val DELAY_WET = .22f
        /** La durée de la pompe, en temps. */
        private const val PUMP_BEATS = .25
        /** Le filtre du calme (mode Studio) : −1 étouffe tout, 0 rien. */
        private const val MUFFLE = -.45f
        private val DEFAULT_KIT = PxKit("lead", "pluck", "bass", "pad")
        /** Niveau de chaque fût : grosse caisse, caisse claire, clap, charleston fermé, ouvert, toms, cymbale. */
        private val DRUM_GAIN = floatArrayOf(.34f, .2f, .12f, .1f, .08f, .26f, .07f)
        private val DRUM_REVERB = floatArrayOf(0f, .2f, .25f, .05f, .08f, .15f, .2f)
        private const val CENTER = 1.4142135f
        /** Le grain « puce » de la batterie : une dizaine de bits, un échantillon sur trois. */
        private const val CRUSH = .4f
        /** Le ton de chaque tour : les deux premiers tels qu'écrits, les deux suivants un ton plus haut. */
        private val KEY_SHIFT = intArrayOf(0, 0, 2, 2)

        /** Les dessins d'arpège, en notes de l'accord : 0 fondamentale, 1 tierce, 2 quinte, 3 octave. */
        private val ARPS = arrayOf(intArrayOf(0, 2, 3, 2, 1, 2, 3, 2), intArrayOf(0, 1, 2, 3, 2, 1, 2, 3), intArrayOf(3, 2, 1, 2, 0, 2, 1, 2))
        private val TOMS_UP = intArrayOf(55, 60, 64, 67)
        private val TOMS_DOWN = intArrayOf(67, 64, 60, 55)
        private val SNARE_ROLL = floatArrayOf(.45f, .55f, .7f, .9f)

        /** Basse, en demi-tons au-dessus de la fondamentale ; -1 tenir, -2 couper. */
        val BASS = arrayOf(
            intArrayOf(0, -1, -2, 0, 12, -1, -2, 0, 0, -1, -2, 0, 12, -1, 7, -1),
            intArrayOf(0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 12, 7, 12),
            intArrayOf(0, -1, -1, -1, -1, -1, 7, -1, 0, -1, -1, -1, -1, -1, 12, -1),
            intArrayOf(0, -1, 0, -2, 0, -1, 0, -2, 7, -1, 7, -2, 0, -1, 12, -2),
            // 4 : à contretemps, entre les coups de grosse caisse.
            intArrayOf(-2, -1, 0, -2, -2, -1, 0, -2, -2, -1, 0, -2, -2, -1, 12, -2)
        )

        val DRUMS = arrayOf(
            // 0 : la marche.
            DrumStyle(Groove("x.......x.x.....", "....x.......x...", "..x...x...x...x."),
                Groove("x.......x.x...x.", "....x..g....x.g.", "..x...x...x...x.")),
            // 1 : la course.
            DrumStyle(Groove("x.x...x.x.x.....", "....x.......x.xx", ".x.x.x.x.x.x.x.x"),
                Groove("x.x...x.x.x.x...", "....x..g....x.xg", ".x.x.x.x.x.x.x.x")),
            // 2 : l'attente, en demi-mesure.
            DrumStyle(Groove("x.........x.....", "........x.......", "....x.......x..."),
                Groove("x......x..x.....", "........x.....g.", "....x.......x.x.")),
            // 3 : le galop.
            DrumStyle(Groove("x.......xx......", "....x.......x..x", "..xx..xx..x...x."),
                Groove("x.....x.xx......", "....x.......x.gx", "..xx..xx..xx..x.")),
            // 4 : quatre temps, charleston ouvert à contretemps.
            DrumStyle(Groove("x...x...x...x...", "....x.......x...", "..o...o...o...o."),
                Groove("x...x...x...x.x.", "....x.......x..g", "..o...o...o.x.o.")),
            // 5 : la cassée.
            DrumStyle(Groove("x.....x...x.....", "....x.......x...", "x.x.x.x.x.x.x.x."),
                Groove("x.....x.x.x...x.", "....x..g....x.g.", "x.x.x.x.x.xxx.x."))
        )
    }
}
