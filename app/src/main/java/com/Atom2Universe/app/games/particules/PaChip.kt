package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxChip
import com.Atom2Universe.app.games.pixel.PxNoise
import com.Atom2Universe.app.games.pixel.PxPiano
import com.Atom2Universe.app.games.pixel.PxKits
import com.Atom2Universe.app.games.pixel.PxMusic
import com.Atom2Universe.app.games.pixel.PxSfx
import com.Atom2Universe.app.games.pixel.PxSound
import com.Atom2Universe.app.games.pixel.PxSong
import com.Atom2Universe.app.studio.dsp.GxSynth
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Le son de Particules. La musique passe par la banque Famicom du Studio ([GxSynth]) et s'écrit comme
 * sur la console : une voix carrée pour la mélodie, une seconde pour l'écho, la tierce ou les arpèges,
 * un triangle pour la basse, et une batterie de bruit calculée ici, comme les bruitages.
 * Aucun fichier son : l'hôte ne fait que vider [render].
 *
 * Un thème par mode de jeu (Sans fin, Carré, Rond, Facettes), plus l'accueil et les deux fins de partie.
 * Chaque morceau est une suite de sections, mise à plat en tableaux à la construction : le fil audio
 * ne fait que les lire, un pas (une triple croche) à la fois.
 */
class PaChip(private val rate: Int = PxAudio.RATE) : PxChip {
    @Volatile var soundOn = true
    @Volatile var musicOn = true
    /** Vrai : les morceaux « classiques » ([PaClassic], une pièce par niveau) ; faux : les morceaux originaux. */
    @Volatile var classic = true
        set(v) { if (v != field) { field = v; swapped = true } }
    /** Les morceaux classiques passent par le Studio (piano électrique, flûte, orgue, cordes…), pas par la puce. */
    private val classicTune = PxMusic(rate, CLASSIC, studio = true)
    @Volatile private var swapped = false
    /** Le piano (lecteur SF2 de l'appli), chargé à côté : la banque ne se lit pas dans le fil audio. */
    @Volatile private var piano: PxPiano? = null
    @Volatile private var pianoWanted = false
    init { Thread({ piano = PxPiano(rate, "pixel/piano/particules_home.txt") }, "PaPiano").start() }
    @Volatile private var wantedTrack = -1

    /** Les sons du feu d'artifice : de vrais souffles et détonations calculés, pas de son de puce. */
    private val bang = PaBang(rate)

    fun sfx(s: PaSfx) = when (s) {
        PaSfx.ROCKET -> bang.trigger(PaBang.LAUNCH)
        PaSfx.POP -> bang.trigger(PaBang.BOOM)
        PaSfx.SPARKLE -> bang.trigger(PaBang.CRACKLE)
        else -> fx.trigger(s.ordinal)
    }

    /** Change de morceau ([PaApp.TRACK_HOME]…, -1 = silence). Après un silence, le même morceau reprend où il en était. */
    fun music(track: Int) { wantedTrack = track }

    // ═══ Écriture de la musique ═══════════════════════════════════════════════════════════════

    /** Un timbre : son programme dans la banque Famicom (numéro General MIDI) et son niveau dans le mélange. */
    private class Patch(val program: Int, val gain: Float)

    /** Un arpège de seconde voix : une note tous les [speed] pas, prise dans l'accord selon [pattern]. */
    private class Arp(val speed: Int, val pattern: IntArray)

    /**
     * Une section. Les mesures sont séparées par `|`.
     * [chords] : un, deux ou quatre accords par mesure. [lead] : des notes à durées égales dans chaque mesure
     * (`c5`, `-` tenir, `.` silence). [second] : `echoN` (la mélodie, N pas plus tard), `harm` (la mélodie doublée
     * par en dessous sur les sons de l'accord) ou le nom d'un arpège de [ARPS]. [bass] et [drums] : une lettre
     * par mesure, reprises en boucle, voir [BASS] et [DRUMS]. [key] transpose toute la section.
     */
    private class Section(
        val chords: String, val lead: String = "", val second: String = "", val bass: String = "c", val drums: String = "_",
        val leadPatch: Patch = SQ50, val secondPatch: Patch = BELL, val bassPatch: Patch = TRI, val key: Int = 0
    )

    /** Un morceau mis à plat : une case par pas et par voix. [beat] : doubles croches par mesure (16, ou 12 pour un 6/8). */
    private class Song(val bpm: Int, val beat: Int, val loop: Boolean, loopBar: Int, sections: List<Section>) {
        val tpb = beat * 2
        val bars = sections.sumOf { cut(it.chords).size }
        val ticks = bars * tpb
        val loopTick = loopBar * tpb
        // Mélodie, seconde voix, basse : note MIDI + force (octet suivant), ou HOLD / OFF.
        val lead = IntArray(ticks) { HOLD }
        val second = IntArray(ticks) { HOLD }
        val bass = IntArray(ticks) { HOLD }
        val drums = IntArray(ticks)
        val programs = IntArray(bars * 3)
        val gains = FloatArray(bars * 3)
        // L'harmonie, double croche par double croche : fondamentale, note de basse et sons de l'accord.
        val roots = IntArray(bars * beat)
        val lows = IntArray(bars * beat)
        val tones = Array(bars * beat) { QUALITIES.getValue("") }

        init {
            require(loopBar in 0 until bars)
            var bar0 = 0
            for (s in sections) { val n = cut(s.chords).size; arrange(s, bar0, n); bar0 += n }
            articulate(lead); articulate(second); articulate(bass)
        }

        private fun arrange(s: Section, bar0: Int, count: Int) {
            for ((b, text) in cut(s.chords).withIndex()) {
                val bar = bar0 + b
                val names = words(text)
                require(names.size <= 4 && beat % names.size == 0) { "Mesure ${bar + 1} : ${names.size} accords" }
                for (i in 0 until beat) {
                    val name = names[i * names.size / beat]
                    val slash = name.indexOf('/')
                    val head = if (slash < 0) name else name.substring(0, slash)
                    val split = if (head.length > 1 && (head[1] == '#' || head[1] == 'b')) 2 else 1
                    val at = bar * beat + i
                    roots[at] = (pitchClass(head.substring(0, split)) + s.key + 120) % 12
                    lows[at] = if (slash < 0) roots[at] else (pitchClass(name.substring(slash + 1)) + s.key + 120) % 12
                    tones[at] = QUALITIES[head.substring(split)] ?: error("Mesure ${bar + 1} : accord inconnu $name")
                }
                val patches = arrayOf(s.leadPatch, s.secondPatch, s.bassPatch)
                for (v in 0 until 3) { programs[bar * 3 + v] = patches[v].program; gains[bar * 3 + v] = patches[v].gain }
            }
            val first = bar0 * tpb
            val end = first + count * tpb

            // La mélodie.
            if (s.lead.isEmpty()) lead[first] = OFF else {
                val lines = cut(s.lead)
                require(lines.size == count) { "Mesure ${bar0 + 1} : ${lines.size} mesures de mélodie pour $count d'accords" }
                for ((b, text) in lines.withIndex()) {
                    val tokens = words(text)
                    require(beat % tokens.size == 0) { "Mesure ${bar0 + b + 1} : ${tokens.size} notes" }
                    val span = tpb / tokens.size
                    for ((i, tok) in tokens.withIndex()) lead[first + b * tpb + i * span] = when (tok) {
                        "-" -> HOLD
                        "." -> OFF
                        else -> (note(tok) + s.key) or (255 shl 8)
                    }
                }
            }

            // La seconde voix.
            val mode = s.second
            when {
                mode.isEmpty() -> second[first] = OFF
                mode.startsWith("echo") -> {
                    val delay = mode.removePrefix("echo").toInt()
                    second[first] = OFF
                    for (t in first + delay until end) second[t] = soften(lead[t - delay], ECHO)
                }
                mode == "harm" -> for (t in first until end) {
                    val c = lead[t]
                    second[t] = if (c < 0) c else {
                        // Le son de l'accord le plus proche, au moins une tierce sous la mélodie.
                        var h = (c and 0xFF) - 3
                        while ((h - roots[t / 2] + 120) % 12 !in tones[t / 2]) h--
                        h or (HARM shl 8)
                    }
                }
                else -> {
                    val arp = ARPS[mode] ?: error("Seconde voix inconnue : $mode")
                    for (t in first until end) {
                        val inBar = t % tpb
                        if (inBar % arp.speed != 0) continue
                        val k = inBar / arp.speed
                        val idx = arp.pattern[k % arp.pattern.size]
                        val q = tones[t / 2]
                        val tone = if (idx % 4 < q.size) q[idx % 4] else q[0] + 12
                        val base = 55 + (roots[t / 2] - 7 + 12) % 12
                        second[t] = (base + tone + 12 * (idx / 4)) or ((if (k % arp.pattern.size == 0) 255 else 180) shl 8)
                    }
                }
            }

            // La basse et la batterie, une figure par mesure.
            val bassStyle = s.bass.filter { it != ' ' }
            val drumStyle = s.drums.filter { it != ' ' }
            for (b in 0 until count) {
                val bar = bar0 + b
                val line = BASS[bassStyle[b % bassStyle.length]] ?: error("Basse inconnue : ${bassStyle[b % bassStyle.length]}")
                val hits = DRUMS[drumStyle[b % drumStyle.length]] ?: error("Batterie inconnue : ${drumStyle[b % drumStyle.length]}")
                require(line.length == beat && hits.length == beat) { "Mesure ${bar + 1} : figure de ${line.length} ou ${hits.length} pas pour une mesure de $beat" }
                for (i in 0 until beat) {
                    val at = bar * beat + i
                    val t = at * 2
                    // La basse reste entre fa grave et mi : assez haut pour un petit haut-parleur.
                    val root = 41 + (roots[at] - 5 + 12) % 12
                    val low = 41 + (lows[at] - 5 + 12) % 12
                    val n = when (line[i]) {
                        '-' -> HOLD
                        '.' -> OFF
                        '0' -> low
                        '8' -> low + 12
                        '3' -> root + tones[at][1]
                        '5' -> root + tones[at][2]
                        else -> error("Basse : ${line[i]}")
                    }
                    bass[t] = if (n >= 0) n or (255 shl 8) else n
                    when (hits[i]) {
                        '.' -> Unit
                        'k' -> drums[t] = KICK
                        'K' -> drums[t] = KICK or (HAT shl 4)
                        'c' -> drums[t] = KICK or (CRASH shl 4)
                        's' -> drums[t] = BODY or (SNARE shl 4)
                        'r' -> { drums[t] = BODY or (SNARE shl 4); drums[t + 1] = SNARE shl 4 }
                        'h' -> drums[t] = HAT shl 4
                        'o' -> drums[t] = OPEN shl 4
                        't' -> drums[t] = TOM_HIGH
                        'm' -> drums[t] = TOM_MID
                        'l' -> drums[t] = TOM_LOW
                        else -> error("Batterie : ${hits[i]}")
                    }
                }
            }
        }

        private fun soften(cell: Int, force: Int) = if (cell < 0) cell else (cell and 0xFF) or (force shl 8)

        /** Deux fois la même note à la suite : la première s'arrête un pas plus tôt, pour qu'on entende la reprise. */
        private fun articulate(line: IntArray) {
            var last = -1
            for (t in line.indices) {
                val c = line[t]
                if (c == OFF) last = -1
                else if (c >= 0) {
                    if ((c and 0xFF) == last && line[t - 1] == HOLD) line[t - 1] = OFF
                    last = c and 0xFF
                }
            }
        }
    }

    // ═══ Lecture ══════════════════════════════════════════════════════════════════════════════

    private var song: Song? = null
    private var track = -1
    /** La boucle mise en silence, qui reprendra où elle en était si on la redemande. */
    private var paused = -1
    private var tick = 0
    private var tickLeft = 0f
    private val dt = 1f / rate
    // Les trois voix sont accordées à quelques centièmes l'une de l'autre : l'écho épaissit la mélodie.
    private val voices = arrayOf(GxSynth(rate, 2, 3), GxSynth(rate, 2, 1), GxSynth(rate, 2, 2))
    private val held = IntArray(3) { -1 }
    private val gain = FloatArray(3)
    private var leadAge = 0f
    private val tmp = FloatArray(CHUNK)
    private val bus = FloatArray(CHUNK)
    private val mixBuf = FloatArray(CHUNK)
    private var dcIn = 0f; private var dcOut = 0f
    // Batterie : un coup de triangle qui chute (grosse caisse, toms, corps de la caisse claire) et un coup de bruit.
    private var toneKind = 0; private var toneT = 0f; private var tonePhase = 0f
    private var hissKind = 0; private var hissT = 0f; private var hissPhase = 0f; private var hissHold = 0f
    private val noise = PxNoise()
    private val fx = PxSfx(rate, FX, noise)

    /**
     * Les pièces des niveaux tournent d'une ouverture du jeu à l'autre : dans chaque monde, chaque niveau garde une pièce
     * à lui, mais pas toujours la même (le premier niveau ne commence pas toujours pareil).
     */
    private val worldSizes = intArrayOf(PaClassic.World1.pieces.size, PaClassic.World2.pieces.size, PaClassic.World3.pieces.size)
    private val worldTurn = IntArray(3) { java.util.concurrent.ThreadLocalRandom.current().nextInt(worldSizes[it]) }

    private fun levelPiece(t: Int): Int {
        if (t < LEVEL_TRACK) return t
        var k = t - LEVEL_TRACK; var first = LEVEL_TRACK
        for (w in 0 until 3) {
            val n = worldSizes[w]
            if (k < n) return first + (k + worldTurn[w]) % n
            k -= n; first += n
        }
        return t
    }

    private fun startTrack(t: Int) {
        val before = track
        track = t
        if (t < 0) {
            paused = if (song?.loop == true) before else -1
            for (v in 0 until 3) play(v, OFF)
            song = null
            return
        }
        val resume = t == paused
        paused = -1
        // En musique classique, l'accueil passe au piano (Satie, à son vrai tempo) : pas de morceau écrit pour la puce.
        pianoWanted = classic && t == PIANO_TRACK
        classicTune.play(if (classic && !pianoWanted) levelPiece(t) else -1)
        // Un niveau pousse un peu plus que l'accueil et les fins.
        classicTune.intensity(if (t >= LEVEL_TRACK || t == 3) 2 else 1)
        song = if (classic) null else SONGS.getOrNull(t)
        for (v in voices) { v.clear(); v.bend = 1.0 }
        held.fill(-1)
        toneKind = 0; hissKind = 0
        if (!resume) { tick = 0; tickLeft = 0f }
    }

    private fun play(voice: Int, cell: Int) {
        if (cell == HOLD) return
        if (held[voice] >= 0) { voices[voice].noteOff(held[voice]); held[voice] = -1 }
        if (cell >= 0) {
            held[voice] = cell and 0xFF
            voices[voice].noteOn(cell and 0xFF, (cell shr 8) / 255f)
            if (voice == 0) { leadAge = 0f; voices[0].bend = 1.0 }
        }
    }

    private fun tickMusic(s: Song) {
        if (tick >= s.ticks) {
            if (s.loop) tick = s.loopTick else { for (v in 0 until 3) play(v, OFF); song = null; return }
        }
        if (tick % s.tpb == 0) {
            val bar = tick / s.tpb
            for (v in 0 until 3) { voices[v].select(true, s.programs[bar * 3 + v]); gain[v] = s.gains[bar * 3 + v] }
        }
        play(0, s.lead[tick]); play(1, s.second[tick]); play(2, s.bass[tick])
        val d = s.drums[tick]
        if (d and 15 != 0) { toneKind = d and 15; toneT = 0f; tonePhase = 0f }
        if (d shr 4 != 0) { hissKind = d shr 4; hissT = 0f }
        tick++
    }

    override fun render(out: ShortArray, n: Int) {
        if (wantedTrack != track || swapped) { swapped = false; startTrack(wantedTrack) }
        fx.start(soundOn)
        var done = 0
        while (done < n) {
            var s = song
            if (s != null && tickLeft <= 0f) { tickMusic(s); tickLeft += rate * 7.5f / s.bpm; s = song }
            var count = minOf(n - done, CHUNK)
            if (s != null) { val left = tickLeft.toInt() + 1; if (left < count) count = left; tickLeft -= count }
            mixBuf.fill(0f, 0, count)
            if (musicOn) musicBus(count)
            piano?.let { it.play(pianoWanted); it.mix(mixBuf, 0, count, musicOn) }
            classicTune.mix(mixBuf, count, musicOn)
            if (soundOn) { fx.mix(mixBuf, count); bang.mix(mixBuf, count) }
            for (k in 0 until count) out[done + k] = PxSound.pcm(mixBuf[k])
            done += count
        }
    }

    private fun musicBus(count: Int) {
        // Vibrato : une note de mélodie tenue se met à onduler, comme sous les doigts.
        if (held[0] >= 0) {
            leadAge += count * dt
            val a = leadAge - VIBRATO_DELAY
            if (a > 0f) voices[0].bend = 2.0.pow((minOf(1f, a / .25f) * VIBRATO_DEPTH * sin(a * VIBRATO_RATE * 2f * PI.toFloat())).toDouble())
        }
        var sounding = toneKind != 0 || hissKind != 0
        bus.fill(0f, 0, count)
        for (v in 0 until 3) if (voices[v].renderMono(tmp, count)) {
            sounding = true
            val g = gain[v] * LEVEL
            for (k in 0 until count) bus[k] += tmp[k] * g
        }
        if (!sounding && dcOut > -1e-4f && dcOut < 1e-4f) return
        if (toneKind != 0 || hissKind != 0) for (k in 0 until count) bus[k] += drumSample() * LEVEL
        // Les ondes étroites de la Famicom ne sont pas centrées : on retire la composante continue.
        var x1 = dcIn; var y1 = dcOut
        for (k in 0 until count) {
            val x = bus[k]
            y1 = x - x1 + .997f * y1
            x1 = x
            mixBuf[k] += y1
        }
        dcIn = x1; dcOut = y1
    }

    private fun drumSample(): Float {
        var v = 0f
        if (toneKind != 0) {
            val k = toneKind
            val e = 1f - toneT / TONE_TIME[k]
            if (e <= 0f) toneKind = 0 else {
                tonePhase += (TONE_LOW[k] + (TONE_HIGH[k] - TONE_LOW[k]) * e * e) * dt
                v += PxSound.tri(tonePhase) * e * TONE_GAIN[k]
                toneT += dt
            }
        }
        if (hissKind != 0) {
            val k = hissKind
            val e = 1f - hissT / HISS_TIME[k]
            if (e <= 0f) hissKind = 0 else {
                hissPhase += HISS_RATE[k] * dt
                if (hissPhase >= 1f) { hissPhase -= 1f; hissHold = noise.next() }
                v += hissHold * e * e * HISS_GAIN[k]
                hissT += dt
            }
        }
        return v
    }

    companion object {
        private const val CHUNK = 256
        private const val HOLD = -1
        private const val OFF = -2
        /** Le niveau de toute la musique, sous les bruitages. */
        private const val LEVEL = .42f
        // Force de la seconde voix quand elle fait l'écho ou la tierce (sur 255).
        private const val ECHO = 115
        private const val HARM = 180
        private const val VIBRATO_DELAY = .2f
        private const val VIBRATO_RATE = 5.8f
        /** En octaves : un huitième de ton de chaque côté. */
        private const val VIBRATO_DEPTH = .011f

        private val NAMES = mapOf('c' to 0, 'd' to 2, 'e' to 4, 'f' to 5, 'g' to 7, 'a' to 9, 'b' to 11)

        /** Numéro MIDI d'une note écrite `c4`, `f#3`, `bb4`. */
        fun note(name: String): Int {
            var semi = NAMES.getValue(name[0]); var i = 1
            if (name[i] == '#') { semi++; i++ } else if (name[i] == 'b') { semi--; i++ }
            return 12 * (name.substring(i).toInt() + 1) + semi
        }

        private fun pitchClass(name: String): Int {
            val semi = NAMES.getValue(name[0].lowercaseChar())
            return if (name.length == 1) semi else if (name[1] == '#') semi + 1 else semi - 1
        }

        private fun cut(text: String) = text.split('|').map { it.trim() }
        private fun words(text: String) = text.trim().split(Regex("\\s+"))

        private val QUALITIES = mapOf(
            "" to intArrayOf(0, 4, 7), "m" to intArrayOf(0, 3, 7), "7" to intArrayOf(0, 4, 7, 10),
            "m7" to intArrayOf(0, 3, 7, 10), "dim" to intArrayOf(0, 3, 6)
        )

        // ─── Les timbres de la banque Famicom ───
        // Carrés tenus : plein (50 %), creux (25 %), nasillard (12 %).
        private val SQ50 = Patch(80, 1f)
        private val SQ25 = Patch(82, 1f)
        private val SQ12 = Patch(84, 1.05f)
        /** Carré creux pincé, qui s'éteint tout seul. */
        private val PLUCK = Patch(3, 1.1f)
        /** Le triangle en mélodie : une flûte ronde. */
        private val FLUTE = Patch(87, .42f)
        // Seconde voix : les mêmes carrés, en retrait, et deux timbres d'arpège (clochette, boîte à musique).
        private val P2_50 = Patch(80, .6f)
        private val P2_25 = Patch(82, .6f)
        private val P2_12 = Patch(84, .6f)
        private val BELL = Patch(14, .5f)
        private val BOX = Patch(10, .3f)
        private val TRI = Patch(38, .5f)

        private val ARPS = mapOf(
            // Croches tranquilles, doubles croches, et le scintillement en triples croches.
            "arp8" to Arp(4, intArrayOf(0, 2, 1, 2, 3, 2, 1, 2)),
            "arp16" to Arp(2, intArrayOf(0, 2, 1, 2, 3, 2, 1, 2)),
            "arp32" to Arp(1, intArrayOf(0, 1, 2, 3)),
            // Mesures à 6/8 : une vague par temps, ou une par mesure.
            "arp12" to Arp(2, intArrayOf(0, 1, 2, 3, 2, 1)),
            "arp6" to Arp(4, intArrayOf(0, 1, 2, 3, 2, 1))
        )

        /** Figures de basse : `0` fondamentale, `3` tierce, `5` quinte, `8` octave, `-` tenir, `.` couper. */
        private val BASS = mapOf(
            'a' to "0.008.0.0.008.5.",
            'b' to "0.8.0.8.0.8.0.8.",
            'c' to "0.0.0.0.0.0.0.0.",
            'd' to "0-----0-5---8-5-",
            'e' to "0.000.000.000.00",
            'f' to "0-------........",
            'g' to "0--0--0-0--0--5-",
            'h' to "0-----5-8---5---",
            // 6/8.
            'u' to "0.5.8.0.5.8.",
            'v' to "0-----0---5-",
            'w' to "0---..5---8."
        )

        /** Figures de batterie : `k` grosse caisse (`K` avec charleston, `c` avec cymbale), `s` caisse claire (`r` roulée), `h` `o` charleston fermé, ouvert, `t` `m` `l` toms. */
        private val DRUMS = mapOf(
            '_' to "................",
            'A' to "K.h.s.h.K.K.s.h.",
            'Z' to "c.h.s.h.K.K.s.h.",
            'B' to "k.o.s.o.k.o.s.o.",
            'Y' to "c.o.s.o.k.o.s.o.",
            'C' to "k.h.h.h.h.h.h.h.",
            'S' to "k.hks.hkh.k.s.h.",
            'H' to "K...h...s...h.k.",
            'I' to "k...k...k...k...",
            'L' to "k...h...s...h...",
            'M' to "k...h...s.s.h.ss",
            'R' to "k.s.k.s.ksksksks",
            'F' to "K.h.s.h.s.s.ttml",
            'E' to "c...............",
            // 6/8.
            'W' to "k.h.h.s.h.h.",
            'Q' to "c.h.h.s.h.h.",
            'V' to "k...h.h...h.",
            'X' to "k.h.h.s.sstm"
        )

        private const val KICK = 1; private const val TOM_HIGH = 2; private const val TOM_MID = 3; private const val TOM_LOW = 4; private const val BODY = 5
        private val TONE_HIGH = floatArrayOf(0f, 170f, 330f, 250f, 185f, 250f)
        private val TONE_LOW = floatArrayOf(0f, 42f, 170f, 125f, 90f, 170f)
        private val TONE_TIME = floatArrayOf(1f, .12f, .15f, .16f, .18f, .06f)
        private val TONE_GAIN = floatArrayOf(0f, .34f, .26f, .26f, .28f, .14f)
        private const val SNARE = 1; private const val HAT = 2; private const val OPEN = 3; private const val CRASH = 4
        private val HISS_RATE = floatArrayOf(0f, 7000f, 22000f, 18000f, 11000f)
        private val HISS_TIME = floatArrayOf(1f, .14f, .035f, .17f, .75f)
        private val HISS_GAIN = floatArrayOf(0f, .17f, .06f, .05f, .12f)

        // ─── Les partitions ───

        // Le thème du Sans fin et celui des Facettes reviennent plusieurs fois, habillés autrement.
        private const val ENDLESS_CHORDS = "Dm | Dm | Bb | C | Dm | Dm | Bb | A"
        private const val ENDLESS_THEME =
            "d5 - - - f5 - a5 - - - g5 - f5 - e5 - | f5 - - - d5 - - - . . a4 - d5 - e5 - | " +
            "f5 - - - bb5 - a5 - - - g5 - f5 - d5 - | e5 - - - g5 - - - c6 - - - e5 - g5 - | " +
            "a5 - - - f5 - a5 - - - g5 - f5 - e5 - | f5 - - - d5 - - - . . a5 - d6 - e6 - | " +
            "f6 - - - d6 - bb5 - - - d6 - f6 - - - | e6 - - - c#6 - a5 - - - c#6 - e6 - - -"
        private const val FACETS_CHORDS = "Em | Em | C | D | Em | Em | C | B7"
        private const val FACETS_THEME =
            "e5 - - g5 - - b5 - e6 - - d6 - - b5 - | d6 - - b5 - - g5 - a5 - b5 - - - . . | " +
            "c6 - - e6 - - c6 - g5 - - e5 - - g5 - | f#5 - - a5 - - d6 - c6 - b5 - a5 - - - | " +
            "e5 - - g5 - - b5 - e6 - - d6 - - b5 - | d6 - - b5 - - g5 - b5 - e6 - - - . . | " +
            "e6 - - c6 - - g5 - e6 - - c6 - - g5 - | d#6 - - b5 - - f#5 - b5 - - - d#6 - f#6 -"
        private const val SQUARE_HOOK = "c5 d5 e5 g5 - - e5 g5 | a5 - g5 - d5 - - . | c5 d5 e5 a5 - - e5 a5 | g5 - f5 e5 f5 - c5 - | "
        private const val ROUND_HOOK = "a5 - f#5 g5 - a5 | b5 - a5 f#5 - d5 | g5 - e5 f#5 - g5 | a5 - g5 e5 - c#5 | "
        private const val ROUND_CHORDS = "D | Bm | G | A | G | D/F# | Em A | D"
        private const val ROUND_THEME = ROUND_HOOK + "b5 - g5 b5 - d6 | a5 - f#5 a5 - d6 | g5 - e5 a5 - c#6 | d6 - - - - ."

        /** Dans l'ordre des pistes de [PaApp] : accueil, niveau fini, partie perdue, puis Sans fin, Carré, Rond, Facettes. */
        private val SONGS = listOf(
            // 0. Accueil, en do, tranquille : do ré mi sol, la matière qui monte d'un état à chaque note.
            Song(104, 16, true, 0, listOf(
                Section("C | Am | F | G | C | Am | Dm G | C",
                    "c5 d5 e5 g5 - - e5 - | a5 - g5 e5 - - c5 - | f5 g5 a5 c6 - - a5 - | b5 - a5 g5 - - d5 - | " +
                    "c5 d5 e5 g5 - - c6 - | e6 - d6 c6 - - a5 - | f5 a5 d6 - b5 - g5 - | c6 - - - - - . .",
                    "arp8", "h", "L", PLUCK, BOX),
                Section("F | Em | Dm | C | F | Em | Dm | G",
                    "a5 - c6 - a5 f5 - - | g5 - b5 - g5 e5 - - | f5 - a5 - f5 d5 - - | e5 - g5 - c6 - - - | " +
                    "a5 - c6 - f5 - a5 c6 | b5 - g5 - e5 - g5 b5 | a5 - f5 - d5 - f5 a5 | g5 - - - - - . .",
                    "harm", "h", "LLLLLLLM", SQ25, P2_25)
            )),
            // 1. Niveau fini : une fanfare de quatre mesures.
            Song(152, 16, false, 0, listOf(
                Section("Bb | C | F | F",
                    "d6 . d6 d6 f6 - d6 - | e6 . e6 e6 g6 - e6 - | f6 - c6 - a5 - c6 - | f6 - - - - - . .",
                    "harm", "cccf", "AAFE", SQ50, P2_25)
            )),
            // 2. Partie perdue : la mélodie redescend.
            Song(100, 16, false, 0, listOf(
                Section("Dm | A", "f5 - d5 - a4 - f4 - | e4 - c#4 - a3 - - .", "echo3", "f", "_", SQ25, P2_25)
            )),
            // 3. Sans fin, en ré mineur : une basse au galop qui ne lâche pas, puis le thème remonte d'un ton.
            Song(160, 16, true, 4, listOf(
                Section("Dm | Dm | Dm | Dm", "", "arp16", "e", "CCCF"),
                Section(ENDLESS_CHORDS, ENDLESS_THEME, "echo6", "e", "ZAAAAAAF", SQ50, P2_50),
                Section("F | C | Dm | Am | Bb | F | Gm | A",
                    "c6 - - a5 c6 - f6 - | e6 - - c6 g5 - c6 - | d6 - - a5 d6 - f6 - | e6 - - - c6 a5 e5 - | " +
                    "d6 - - bb5 d6 - f6 - | c6 - - a5 f5 - a5 - | bb5 - a5 g5 bb5 - d6 - | c#6 - - - e6 - a5 -",
                    "harm", "b", "YBBBBBBF", SQ25, P2_25),
                Section(ENDLESS_CHORDS, ENDLESS_THEME, "harm", "e", "ZAAAAAAF", SQ50, P2_25),
                Section("Dm | Dm | Bb | Bb | Gm | Gm | A | A", "", "arp32", "e", "CCCCRRRF"),
                Section(ENDLESS_CHORDS, ENDLESS_THEME, "harm", "a", "ZAAAAAAF", SQ50, P2_25, key = 2),
                Section("A | A", "a5 - c#6 - e6 - c#6 - | a5 - - - . . . .", "harm", "c", "AF", SQ50, P2_25)
            )),
            // 4. Monde Carré, en do : la pop d'arcade, bien d'aplomb sur ses temps.
            Song(148, 16, true, 2, listOf(
                Section("C | G", "", "arp16", "c", "IF"),
                Section("C | G | Am | F | C | G | F G | C",
                    SQUARE_HOOK + "c5 d5 e5 g5 - - e5 g5 | b5 - a5 g5 d5 - - g5 | a5 - c6 - b5 - d6 - | c6 - - - - - g5 e5",
                    "echo3", "a", "ZAAAAAAF", SQ50, P2_50),
                Section("C | G | Am | F | F | C | Dm G | C",
                    SQUARE_HOOK + "a5 - - g5 - - f5 - a5 - - g5 - - f5 - | g5 - - e5 - - c5 - g5 - - e5 - - c5 - | f5 - a5 - g5 - b5 - | c6 - - - - . . .",
                    "harm", "a", "AAAAAAAF", SQ50, P2_25),
                Section("F | G | Em | Am | Dm | G | C | G",
                    "c6 - a5 - f5 a5 c6 - | b5 - g5 - d5 g5 b5 - | b5 a5 g5 - e5 - g5 - | a5 - - - e5 a5 c6 - | " +
                    "d6 - c6 a5 f5 - a5 - | b5 - a5 g5 d5 - g5 - | e5 g5 c6 e6 - - d6 c6 | d6 - - - b5 g5 d5 .",
                    "arp16", "b", "YBBBBBBF", SQ25, BELL),
                Section("Am | Em | F | C | Am | Em | F | G",
                    "e5 - - - a5 - - - | g5 - - - e5 - - - | f5 - - - a5 - c6 - | g5 - - - - - e5 g5 | " +
                    "a5 - - - c6 - - - | b5 - - - g5 - - - | a5 - c6 - f6 - e6 d6 | d6 - b5 - g5 a5 b5 -",
                    "harm", "d", "HHHHHHHF", SQ12, P2_25)
            )),
            // 5. Monde Rond, en ré et à 6/8 : ça tangue, une flûte et des bulles.
            Song(156, 12, true, 2, listOf(
                Section("D | A", "", "arp6", "v", "V"),
                Section("D | Bm | G | A | D | Bm | G A | D",
                    ROUND_HOOK + "a5 - f#5 g5 - a5 | b5 - d6 b5 - a5 | g5 - b5 a5 - e5 | d5 - - f#5 - a5",
                    "echo4", "wwwwwwvw", "QWWWWWWX", FLUTE, P2_25),
                Section(ROUND_CHORDS, ROUND_THEME, "harm", "wwwwwwvw", "WWWWWWWX", SQ25, P2_25),
                Section("Bm | F#m | G | D | Em | Bm | G | A",
                    "f#5 - - b5 - - | c#6 - - a5 - f#5 | b5 - - d6 - - | a5 - - f#5 - d5 | " +
                    "g5 - f#5 e5 - g5 | f#5 - e5 d5 - f#5 | d5 - e5 g5 - b5 | a5 - - c#6 - e6",
                    "arp12", "v", "VVVVVVVX", FLUTE, BELL),
                Section("G | D | Em | Bm | G | D | A | A",
                    "d6 - b5 g5 - b5 | a5 - f#5 d5 - f#5 | g5 - e5 g5 - b5 | f#5 - - d5 - - | " +
                    "g5 - b5 d6 - b5 | a5 - d6 f#6 - d6 | e6 - c#6 a5 - c#6 | e6 - d6 c#6 - b5",
                    "harm", "u", "QWWWWWWX", SQ25, P2_25),
                Section(ROUND_CHORDS, ROUND_THEME, "arp12", "uuuuuuvu", "QWWWWWWX", SQ50, BELL)
            )),
            // 6. Monde Facettes, en mi mineur : anguleux, syncopé, des arpèges qui scintillent comme du cristal.
            Song(152, 16, true, 4, listOf(
                Section("Em | Em | C | B7", "", "arp32", "g", "__CF"),
                Section(FACETS_CHORDS, FACETS_THEME, "echo6", "g", "ZSSSSSSF", SQ12, P2_12),
                Section("Am | D | G | C | Am | B7 | Em | B7",
                    "e6 - d6 c6 - - a5 - c6 - b5 a5 - - e5 - | d6 - c6 b5 - - a5 - f#5 - a5 - d6 - - - | " +
                    "d6 - c6 b5 - - g5 - b5 - a5 g5 - - d5 - | c6 - b5 a5 - - g5 - e5 - g5 - c6 - - - | " +
                    "a5 c6 e6 a5 c6 e6 a5 c6 | b5 d#6 f#6 d#6 b5 d#6 f#6 d#6 | e6 - - - b5 - g5 - | f#5 - - b5 - d#6 b5 -",
                    "harm", "b", "YAAAAAAF", SQ25, P2_25),
                Section(FACETS_CHORDS, FACETS_THEME, "arp32", "g", "ZSSSSSSF", SQ12, BELL),
                Section("C | D | Em | Em | C | D | B7 | B7",
                    "g5 - - - e5 - c5 - | a5 - - - f#5 - d5 - | b5 - - - g5 - e5 - | e6 - - - - - . . | " +
                    "g5 - - - e5 - c6 - | a5 - - - f#5 - d6 - | d#6 - - - b5 - f#5 - | b5 - d#6 - f#6 - d#6 b5",
                    "arp32", "d", "HHHHHHHF", PLUCK, BELL)
            ))
        )

        // ─── Les morceaux classiques ───

        /** Le premier numéro de morceau des niveaux : le morceau LEVEL_TRACK + n est celui du niveau n. */
        const val LEVEL_TRACK = 7
        /** Le morceau joué au piano en musique classique : l'accueil. */
        private const val PIANO_TRACK = 0

        /**
         * Aux numéros des morceaux : accueil (joué au piano), niveau fini, partie perdue, Sans fin, puis (4 à 6) le Sans fin
         * encore, enfin une pièce par niveau, habillée selon son monde (Carré clair, Rond doux, Facettes sombre).
         */
        private val CLASSIC: List<PxSong> = run {
            val endless = PaClassic.Endless.song(160, true, 1, 1, PxKits.ACTION)
            listOf(PaClassic.Home.song(104, true, 2, 2, PxKits.WARM), PaClassic.Clear.song(152, false, 0, 4, PxKits.BRIGHT),
                PaClassic.Fail.song(100, false, 2, 2, PxKits.WARM), endless, endless, endless, endless) +
                PaClassic.World1.pieces.indices.map { PaClassic.World1.single(it, 148, 0, 4, PxKits.BRIGHT) } +
                PaClassic.World2.pieces.indices.map { PaClassic.World2.single(it, 132, 2, 0, PxKits.WARM) } +
                PaClassic.World3.pieces.indices.map { PaClassic.World3.single(it, 152, 3, 5, PxKits.DARK) }
        }

        private fun p(at: Float, wave: Int, f0: Float, f1: Float, dur: Float, vol: Float, duty: Float = .5f) = PxSfx.Part(at, wave, f0, f1, dur, vol, duty)

        /** Dans l'ordre de [PaSfx]. */
        private val FX: Array<Array<PxSfx.Part>> = arrayOf(
            /* WALL */ arrayOf(p(0f, 1, 520f, 470f, .03f, .1f)),
            /* PADDLE */ arrayOf(p(0f, 0, 330f, 440f, .05f, .1f, .25f)),
            /* MELT */ arrayOf(p(0f, 1, 700f, 240f, .09f, .14f), p(0f, 2, 3000f, 900f, .06f, .05f)),
            /* CRACK */ arrayOf(p(0f, 0, 1500f, 1500f, .02f, .06f, .125f), p(.02f, 2, 5000f, 2500f, .04f, .05f)),
            /* METAL */ arrayOf(p(0f, 0, 2600f, 2600f, .03f, .05f, .125f), p(.03f, 0, 2000f, 2000f, .04f, .04f, .125f)),
            /* STEAM */ arrayOf(p(0f, 2, 5000f, 9000f, .14f, .035f)),
            /* PLASMA */ arrayOf(p(0f, 2, 1400f, 180f, .26f, .2f), p(0f, 0, 1900f, 300f, .12f, .07f, .25f), p(0f, 1, 140f, 50f, .2f, .18f)),
            /* CATCH */ arrayOf(p(0f, 0, 1568f, 1976f, .03f, .035f, .25f)),
            /* BONUS */ arrayOf(p(0f, 0, 784f, 784f, .05f, .12f), p(.05f, 0, 1047f, 1047f, .05f, .12f), p(.1f, 0, 1568f, 1568f, .1f, .12f)),
            /* POWER */ arrayOf(p(0f, 2, 300f, 5000f, .25f, .16f), p(0f, 0, 523f, 1047f, .22f, .1f), p(.2f, 0, 1047f, 2093f, .2f, .1f)),
            /* LOST */ arrayOf(p(0f, 0, 440f, 110f, .35f, .16f), p(0f, 2, 1500f, 300f, .2f, .1f)),
            /* LAUNCH */ arrayOf(p(0f, 0, 440f, 880f, .07f, .1f, .25f)),
            /* CLEAR */ arrayOf(p(0f, 0, 784f, 784f, .08f, .13f), p(.08f, 0, 1047f, 1047f, .2f, .13f)),
            /* FAIL */ arrayOf(p(0f, 0, 330f, 110f, .7f, .16f)),
            /* UI */ arrayOf(p(0f, 0, 880f, 880f, .04f, .12f)),
            /* BACK */ arrayOf(p(0f, 0, 440f, 440f, .04f, .12f)),
            /* HURT */ arrayOf(p(0f, 0, 300f, 90f, .18f, .16f), p(0f, 2, 2000f, 400f, .12f, .12f)),
            /* THUNDER */ arrayOf(p(0f, 0, 2400f, 300f, .06f, .1f, .125f), p(0f, 2, 3000f, 120f, .5f, .3f), p(0f, 1, 90f, 40f, .6f, .3f)),
            /* CRACKLE */ arrayOf(p(0f, 2, 9000f, 5000f, .012f, .05f), p(.03f, 2, 7000f, 9000f, .01f, .04f), p(.055f, 2, 10000f, 6000f, .012f, .04f)),
            /* BOOM */ arrayOf(p(0f, 2, 2600f, 90f, .42f, .34f), p(0f, 1, 150f, 34f, .5f, .34f), p(.02f, 0, 520f, 60f, .16f, .14f, .25f)),
            /* THUD */ arrayOf(p(0f, 1, 130f, 45f, .16f, .3f), p(0f, 2, 1200f, 300f, .09f, .16f)),
            /* SHOT */ arrayOf(p(0f, 0, 1900f, 600f, .05f, .045f, .25f)),
            // Le feu d'artifice passe par PaBang : ces trois-là ne sont jamais joués par la puce.
            /* ROCKET */ arrayOf(p(0f, 2, 1000f, 1000f, .01f, 0f)),
            /* POP */ arrayOf(p(0f, 2, 1000f, 1000f, .01f, 0f)),
            /* SPARKLE */ arrayOf(p(0f, 2, 1000f, 1000f, .01f, 0f))
        )

        init { require(FX.size == PaSfx.entries.size) }
    }
}
