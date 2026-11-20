package com.Atom2Universe.app.games.jackpot

import com.Atom2Universe.app.studio.dsp.GxSynth
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Le son du jeu. La musique passe par le moteur SCC du Studio ([GxSynth]) : une mélodie, une seconde
 * voix, des accords et une basse ; la batterie comme les bruitages sont calculés ici.
 * Aucun fichier son : l'hôte ne fait que vider [render].
 *
 * La musique est un petit orchestre de casino : un thème de swing canaille (une broderie chromatique
 * qui grimpe vers la tierce puis saute, « da-di-DAH »), écrit une fois et décliné dans tous les morceaux.
 * Chaque morceau est une suite de sections (grille d'accords, lignes écrites, façon d'accompagner) ;
 * tout est mis à plat en tableaux à la construction, pour que le fil audio n'ait plus qu'à les lire.
 */
class JpChip(private val rate: Int = 48000) {
    @Volatile var soundOn = true
    @Volatile var musicOn = true
    @Volatile private var wantedTrack = -1
    @Volatile private var wantedTempo = 1f
    private val pending = BooleanArray(JpSfx.entries.size)

    /** La mesure en cours du morceau (lecture seule : pour les bancs d'essai, ou pour battre la mesure à l'écran). */
    @Volatile var bar = 0; private set

    fun sfx(s: JpSfx) { pending[s.ordinal] = true }

    /** Change de morceau ([TRACK_HOME]…, -1 = silence). [TRACK_PLAY], [TRACK_DANGER] et [TRACK_RUSH] reprennent où ils en étaient ; l'accueil et la fin de partie les remettent au début. */
    fun music(track: Int) { wantedTrack = track }

    /** Presse (au-dessus de 1) ou retient (en dessous) le morceau en cours, sans le relancer. */
    fun tempo(scale: Float) { wantedTempo = scale.coerceIn(.5f, 2f) }

    // ═══ Écriture de la musique ═══════════════════════════════════════════════════════════════

    /** Un instrument : son programme SCC (numéro General MIDI) et son niveau dans le mélange. */
    private class Patch(val program: Int, val gain: Float)

    /** Une famille d'accords : ses sons, ceux que joue l'accompagnement, et les couleurs admises sur un temps fort. */
    private class Quality(val tones: IntArray, val voicing: IntArray, val colors: IntArray)

    /**
     * Une section d'un morceau. Les mesures sont séparées par `|`.
     * [chords] : un, deux ou quatre accords par mesure. [lead], [second], [bassLine] : 1, 2, 4, 8 ou 16 notes par
     * mesure (`c5`, `-` tenir, `.` silence ; `*` après une note = appoggiature voulue sur un temps fort).
     * [second] = `=` : la seconde voix double la mélodie par en dessous, sur les sons de l'accord.
     * [bass], [comp], [drums] : une lettre par mesure (reprises en boucle), voir [bassBar], [COMP] et [DRUMS].
     * [key] transpose toute la section, [shift] la mélodie seule ; [bpm] et [swing] à zéro = ceux du morceau.
     */
    private data class Section(
        val name: String, val chords: String, val lead: String = "", val second: String = "", val bassLine: String = "",
        val bass: String = "w", val comp: String = "s", val drums: String = "S",
        val key: Int = 0, val shift: Int = 0, val bpm: Int = 0, val swing: Float = 0f,
        val leadPatch: Patch = TRUMPET, val secondPatch: Patch = SECTION, val compPatch: Patch = GUITAR, val bassPatch: Patch = UPRIGHT,
        val level: Float = 1f, val drumLevel: Float = 1f
    )

    /**
     * Un morceau, mis à plat : une case par double croche et par voix.
     * [resume] : le morceau reprend à la mesure où on l'a quitté ; [resets] : le lancer remet les autres au début.
     */
    private class Song(tempo: Int, feel: Float, val loop: Boolean, loopBar: Int, val resume: Boolean, val resets: Boolean, sections: List<Section>) {
        val bars = sections.sumOf { cut(it.chords).size }
        val steps = bars * 16
        val loopStep = loopBar * 16
        // Mélodie, seconde voix, basse : note MIDI + force (octet suivant), ou HOLD / OFF.
        val lead = IntArray(steps) { HOLD }
        val second = IntArray(steps) { HOLD }
        val bass = IntArray(steps) { HOLD }
        // Accords : jusqu'à quatre notes, un octet chacune, ou HOLD / OFF.
        val comp = IntArray(steps) { HOLD }
        val compVel = FloatArray(steps)
        val drums = IntArray(steps)
        val bpm = FloatArray(bars)
        val swing = FloatArray(bars)
        val drumLevel = FloatArray(bars)
        val programs = IntArray(bars * 4)
        // L'harmonie, temps par temps : fondamentale, note de basse et famille de l'accord.
        private val root = IntArray(bars * 4)
        private val low = IntArray(bars * 4)
        private val quality = Array(bars * 4) { QUALITIES.getValue("") }

        init {
            var bar0 = 0
            for (s in sections) {
                val grid = cut(s.chords)
                for ((b, text) in grid.withIndex()) {
                    val names = words(text)
                    require(names.size == 1 || names.size == 2 || names.size == 4) { "${s.name}, mesure ${b + 1} : ${names.size} accords" }
                    for (beat in 0 until 4) {
                        val name = names[beat * names.size / 4]
                        val at = (bar0 + b) * 4 + beat
                        val slash = name.indexOf('/')
                        val head = if (slash < 0) name else name.substring(0, slash)
                        val split = if (head.length > 1 && (head[1] == '#' || head[1] == 'b')) 2 else 1
                        root[at] = (pitchClass(head.substring(0, split)) + s.key + 120) % 12
                        low[at] = if (slash < 0) root[at] else (pitchClass(name.substring(slash + 1)) + s.key + 120) % 12
                        quality[at] = QUALITIES[head.substring(split)] ?: error("${s.name}, mesure ${b + 1} : accord inconnu $name")
                    }
                }
                bar0 += grid.size
            }
            require(loopBar in 0 until bars)
            bar0 = 0
            for (s in sections) { arrange(s, bar0, tempo, feel); bar0 += cut(s.chords).size }
        }

        private fun arrange(s: Section, bar0: Int, tempo: Int, feel: Float) {
            val count = cut(s.chords).size
            val first = bar0 * 16
            val end = first + count * 16
            for (b in bar0 until bar0 + count) {
                bpm[b] = (if (s.bpm > 0) s.bpm else tempo).toFloat()
                swing[b] = if (s.swing > 0f) s.swing else feel
                drumLevel[b] = s.drumLevel
                programs[b * 4 + LEAD] = s.leadPatch.program; programs[b * 4 + SECOND] = s.secondPatch.program
                programs[b * 4 + STRUM] = s.compPatch.program; programs[b * 4 + BASS] = s.bassPatch.program
            }
            line(s, "mélodie", s.lead, lead, first, count, s.key + s.shift, s.leadPatch.gain * s.level, 55, 93)
            if (s.second == "=") harmonize(first, end, s.secondPatch.gain * s.level)
            else line(s, "seconde voix", s.second, second, first, count, s.key + s.shift, s.secondPatch.gain * s.level, 48, 90)
            if (s.bassLine.isNotEmpty()) line(s, "basse", s.bassLine, bass, first, count, s.key, s.bassPatch.gain * s.level, 28, 60)
            val bassStyle = s.bass.filter { it != ' ' }
            val compStyle = s.comp.filter { it != ' ' }
            val drumStyle = s.drums.filter { it != ' ' }
            for (i in 0 until count) {
                val b = bar0 + i
                if (s.bassLine.isEmpty()) bassBar(bassStyle[i % bassStyle.length], b, s.bassPatch.gain * s.level)
                compBar(COMP[compStyle[i % compStyle.length]] ?: error("${s.name} : accompagnement inconnu"), b, s.compPatch.gain * s.level)
                val kit = DRUMS[drumStyle[i % drumStyle.length]] ?: error("${s.name} : batterie inconnue")
                for (k in 0 until 16) drums[b * 16 + k] = skin(kit.first[k]) or (cymbal(kit.second[k]) shl 8)
            }
        }

        /** Une ligne écrite note à note. Garde-fous : nombre de pas, tessiture, et un son de l'accord sur les temps 1 et 3. */
        private fun line(s: Section, what: String, text: String, out: IntArray, first: Int, count: Int, shift: Int, gain: Float, lowest: Int, highest: Int) {
            out[first] = OFF
            if (text.isEmpty()) return
            val measures = cut(text)
            require(measures.size == count) { "${s.name}, $what : ${measures.size} mesures pour $count" }
            for ((b, measure) in measures.withIndex()) {
                val tokens = words(measure)
                require(tokens.size == 1 || tokens.size == 2 || tokens.size == 4 || tokens.size == 8 || tokens.size == 16) { "${s.name}, $what, mesure ${b + 1} : ${tokens.size} pas" }
                val span = 16 / tokens.size
                for ((k, raw) in tokens.withIndex()) {
                    val at = first + b * 16 + k * span
                    if (raw == "-") { if (at == first) out[at] = HOLD; continue }
                    if (raw == ".") { out[at] = OFF; continue }
                    val free = raw.endsWith("*")
                    val midi = note(if (free) raw.dropLast(1) else raw) + shift
                    require(midi in lowest..highest) { "${s.name}, $what, mesure ${b + 1} : $raw hors tessiture" }
                    if (!free && k * span % 8 == 0) {
                        val degree = (midi - root[at / 4] + 120) % 12
                        require(degree in quality[at / 4].tones || degree in quality[at / 4].colors) { "${s.name}, $what, mesure ${b + 1} : $raw étranger à l'accord sur un temps fort" }
                    }
                    out[at] = midi
                }
            }
            dress(out, first, first + count * 16, gain)
        }

        /** Nuances : une note tenue (plus qu'une croche) est appuyée, une note de passage glisse. */
        private fun dress(out: IntArray, from: Int, to: Int, gain: Float) {
            for (at in from until to) {
                val midi = out[at]
                if (midi < 0) continue
                var length = 1
                while (at + length < to && out[at + length] == HOLD) length++
                put(out, at, midi, gain * if (length >= 3) 1f else .84f)
            }
        }

        /** La seconde voix suit la mélodie, sur le son de l'accord le plus proche à une tierce ou plus en dessous. */
        private fun harmonize(from: Int, to: Int, gain: Float) {
            second[from] = OFF
            for (at in from until to) {
                val top = lead[at]
                if (top == HOLD) continue
                if (top == OFF) { second[at] = OFF; continue }
                var p = (top and 0xFF) - 3
                while ((p - root[at / 4] + 120) % 12 !in quality[at / 4].tones) p--
                second[at] = p
            }
            dress(second, from, to, gain)
        }

        // ─── La basse ───

        private fun after(beat: Int) = if (beat < bars * 4) beat else if (loop) loopStep / 4 + beat - bars * 4 else bars * 4 - 1
        private fun same(a: Int, b: Int) = root[a] == root[b] && low[a] == low[b] && quality[a] === quality[b]

        /** Le k-ième son de l'accord au-dessus de sa basse, en demi-tons (12 s'il n'y en a plus). */
        private fun above(beat: Int, k: Int): Int {
            var seen = 0
            for (i in 1..11) if ((low[beat] + i - root[beat] + 12) % 12 in quality[beat].tones) { if (seen == k) return i; seen++ }
            return 12
        }

        /** La quinte (le deuxième son au-dessus de la basse), ramenée dans le grave. */
        private fun fifth(beat: Int, r: Int): Int { val f = r + above(beat, 1); return if (f > WALK + 12) f - 12 else f }

        /** La note d'approche : un demi-ton sous la cible, ou au-dessus quand on en vient déjà. */
        private fun approach(from: Int, target: Int): Int {
            val a = if (from <= target) target - 1 else target + 1
            return if (a == from) 2 * target - a else a
        }

        /**
         * Une mesure de basse. `w` basse qui marche (une note par temps, approche chromatique de l'accord suivant),
         * `t` à deux temps (fondamentale, quinte, levée), `o` « oum » du stride (deux notes brèves), `b` boogie en croches,
         * `l` bossa, `p` pédale en croches piquées avec sauts d'octave, `h` tenue, `s` un seul coup, `_` silence.
         */
        private fun bassBar(style: Char, b: Int, gain: Float) {
            val beat = b * 4
            val at = b * 16
            val r1 = pitch(low[beat], WALK)
            val r3 = pitch(low[beat + 2], WALK)
            val next = pitch(low[after(beat + 4)], WALK)
            val split = !same(beat, beat + 2)
            when (style) {
                'w' -> {
                    var i = 0
                    while (i < 4) {
                        var n = 1
                        while (i + n < 4 && same(beat + i, beat + i + n)) n++
                        val here = beat + i
                        val r = pitch(low[here], WALK)
                        val target = pitch(low[after(here + n)], WALK)
                        var m = 0
                        while (above(here, m) < 12) m++
                        // Fondamentale grave : la ligne monte par les sons de l'accord ; aiguë : elle descend.
                        val rising = r <= WALK + 5
                        var x = if (rising) r + above(here, 0) else r - 12 + above(here, m - 1)
                        var y = if (rising) r + above(here, 1) else r - 12 + above(here, m - 2)
                        // Deuxième mesure sur le même accord : les deux notes du milieu s'échangent.
                        if (n == 4 && b > 0 && same(here - 4, here) && same(here - 1, here)) { val t = x; x = y; y = t }
                        put(bass, here * 4, r, gain)
                        when (n) {
                            2 -> put(bass, here * 4 + 4, approach(r, target), gain * .9f)
                            3 -> { put(bass, here * 4 + 4, x, gain * .9f); put(bass, here * 4 + 8, approach(x, target), gain * .9f) }
                            4 -> { put(bass, here * 4 + 4, x, gain * .9f); put(bass, here * 4 + 8, y, gain * .95f); put(bass, here * 4 + 12, approach(y, target), gain * .9f) }
                        }
                        i += n
                    }
                }
                't', 'o' -> {
                    val second = if (split) r3 else fifth(beat, r1)
                    val short = style == 'o'
                    put(bass, at, r1, gain); bass[at + if (short) 3 else 6] = OFF
                    put(bass, at + 8, second, gain * .92f); bass[at + if (short) 11 else 14] = OFF
                    if (!short && b % 2 == 1 && next != second) put(bass, at + 14, approach(second, next), gain * .8f)
                }
                'b' -> for (j in 0 until 4) {
                    // Do, mi, sol, la, si bémol, la, sol, mi : le motif repart à chaque changement d'accord.
                    var start = j
                    while (start > 0 && same(beat + start - 1, beat + j)) start--
                    val q = quality[beat + j]
                    val r = pitch(low[beat + j], BOOGIE)
                    for (e in 0 until 2) {
                        val degree = when ((j - start) * 2 + e) { 0 -> 0; 1, 7 -> q.tones[1]; 2, 6 -> q.tones[2]; 3, 5 -> 9; else -> 10 }
                        put(bass, at + j * 4 + e * 2, r + degree, gain * if (e == 0) 1f else .85f)
                    }
                }
                'l' -> {
                    put(bass, at, r1, gain)
                    put(bass, at + 6, fifth(beat, r1), gain * .85f)
                    if (split) put(bass, at + 8, r3, gain)
                    put(bass, at + 14, next, gain * .85f)
                }
                'p' -> for (e in 0 until 8) {
                    val r = pitch(low[beat + e / 2], PEDAL)
                    put(bass, at + e * 2, if (e == 2 || e == 6) r + 12 else r, gain * if (e % 2 == 0) 1f else .8f)
                    bass[at + e * 2 + 1] = OFF
                }
                'h' -> { put(bass, at, r1, gain); if (split) put(bass, at + 8, r3, gain) }
                's' -> { put(bass, at, r1, gain); bass[at + 2] = OFF }
                '_' -> bass[at] = OFF
                else -> error("Basse inconnue : $style")
            }
        }

        // ─── Les accords ───

        /** Les notes de l'accord rangées dans une octave fixe : d'un accord au suivant, les voix bougent à peine. */
        private fun voicing(beat: Int): IntArray {
            val q = quality[beat]
            return IntArray(q.voicing.size) { pitch((root[beat] + q.voicing[it]) % 12, CHORDS) }.also { it.sort() }
        }

        private fun compBar(pattern: String, b: Int, gain: Float) {
            for (k in 0 until 16) {
                val c = pattern[k]
                val at = b * 16 + k
                if (c == '-') continue
                if (c == '.') { comp[at] = OFF; continue }
                // `>` : l'accord du temps suivant, joué en avance.
                val notes = voicing(if (c == '>') after(b * 4 + k / 4 + 1) else b * 4 + k / 4)
                var packed = 0
                if (c in '0'..'3') { val i = c - '0'; packed = if (i < notes.size) notes[i] else notes[0] + 12 }
                else for (i in notes.indices) packed = packed or (notes[i] shl (8 * i))
                comp[at] = packed
                compVel[at] = gain * when (c) { 'X', '>' -> 1f; 'q' -> .6f; 'x' -> .8f; else -> .9f }
            }
        }
    }

    // ═══ Lecture de la musique ════════════════════════════════════════════════════════════════

    private var song: Song? = null
    private var track = -1
    private var stepLeft = 0
    private var stepIndex = 0
    private var stepRest = 0f                       // la fraction d'échantillon reportée d'un pas sur le suivant
    private var pace = 1f                           // le tempo joué, qui rejoint celui demandé en douceur
    private val resumeAt = IntArray(SONGS.size)
    // Voix SCC : mélodie, seconde voix, accords, basse.
    private val voices = arrayOf(GxSynth(rate, 2, 0), GxSynth(rate, 2, 1), GxSynth(rate, 8, 2), GxSynth(rate, 2, 3))
    private val held = IntArray(4) { -1 }
    private val chord = IntArray(4) { -1 }
    private val tmp = FloatArray(CHUNK)
    private val mixBuf = FloatArray(CHUNK)
    // Batterie : un canal pour les peaux, un pour les cymbales.
    private val tick = 1f / rate
    private var skin = 0; private var skinT = 0f; private var skinVol = 0f; private var skinPhase = 0f
    private var cymbal = 0; private var cymbalT = 0f; private var cymbalVol = 0f; private var cymbalLast = 0f
    private var drumLevel = 1f
    private var lfsr = 0x4a3f
    private var noiseHold = 0f; private var noiseT = 0f

    private fun startTrack(t: Int) {
        // On retient la mesure où l'on quitte le morceau : il la reprendra à son début.
        val old = song
        if (old != null && old.resume) resumeAt[track] = maxOf(0, stepIndex - 1) / 16 * 16
        val s = SONGS.getOrNull(t)
        if (s != null && s.resets) resumeAt.fill(0)
        track = t; song = s
        stepIndex = if (s != null && s.resume) resumeAt[t] else 0
        stepLeft = 0; stepRest = 0f; skin = 0; cymbal = 0; bar = stepIndex / 16
        for (v in voices) v.clear()
        held.fill(-1); chord.fill(-1)
    }

    private fun play(voice: Int, event: Int) {
        if (held[voice] >= 0) voices[voice].noteOff(held[voice])
        if (event < 0) { held[voice] = -1; return }
        val midi = event and 0xFF
        held[voice] = midi
        voices[voice].noteOn(midi, (event ushr 8) * (1f / 255f))
    }

    private fun strum(notes: Int, velocity: Float) {
        val v = voices[STRUM]
        for (i in 0 until 4) if (chord[i] >= 0) { v.noteOff(chord[i]); chord[i] = -1 }
        var rest = notes; var i = 0
        while (rest > 0) { chord[i] = rest and 0xFF; v.noteOn(chord[i], velocity); rest = rest ushr 8; i++ }
    }

    /** Joue le pas courant et fixe sa durée : le tempo du morceau, celui demandé par le jeu, et le balancement des croches. */
    private fun stepMusic(s: Song) {
        if (stepIndex >= s.steps) {
            if (s.loop) stepIndex = s.loopStep
            else { for (i in 0 until 4) if (i != STRUM) play(i, OFF); strum(OFF, 0f); song = null; return }
        }
        val i = stepIndex; val pos = i and 15; val b = i shr 4
        if (pos == 0) {
            bar = b
            for (v in 0 until 4) voices[v].select(false, s.programs[b * 4 + v])
            drumLevel = s.drumLevel[b]
        }
        if (s.lead[i] != HOLD) play(LEAD, s.lead[i])
        if (s.second[i] != HOLD) play(SECOND, s.second[i])
        if (s.bass[i] != HOLD) play(BASS, s.bass[i])
        if (s.comp[i] != HOLD) strum(s.comp[i], s.compVel[i])
        val d = s.drums[i]
        if (d and 0xF != 0) { skin = d and 0xF; skinT = 0f; skinPhase = 0f; skinVol = (d shr 4 and 0xF) * .1f * drumLevel }
        if (d and 0xF00 != 0) { cymbal = d shr 8 and 0xF; cymbalT = 0f; cymbalVol = (d shr 12 and 0xF) * .1f * drumLevel }
        stepIndex++
        pace += (wantedTempo - pace) * .12f
        // Swing : dans chaque temps, la première croche s'allonge et la seconde raccourcit d'autant.
        val length = rate * 15f / (s.bpm[b] * pace) * (if (pos and 2 == 0) 2f * s.swing[b] else 2f - 2f * s.swing[b]) + stepRest
        stepLeft = maxOf(1, length.toInt())
        stepRest = length - stepLeft
    }

    private fun drumSample(): Float {
        var v = 0f
        if (skin != 0) {
            skinT += tick
            var x = 0f
            when (skin) {
                KICK -> { val e = 1f - skinT / .11f; if (e <= 0f) skin = 0 else { skinPhase += (48f + 130f * e * e) * tick; x = sin(skinPhase * TAU) * e * .3f } }
                SNARE -> { val e = 1f - skinT / .13f; if (e <= 0f) skin = 0 else { noiseT += 9000f * tick; if (noiseT >= 1f) { noiseT -= 1f; noiseHold = noise() }; x = noiseHold * e * e * .17f } }
                TOM -> { val e = 1f - skinT / .14f; if (e <= 0f) skin = 0 else { skinPhase += (150f + 170f * e * e) * tick; x = sin(skinPhase * TAU) * e * .24f } }
                FLOOR_TOM -> { val e = 1f - skinT / .16f; if (e <= 0f) skin = 0 else { skinPhase += (95f + 110f * e * e) * tick; x = sin(skinPhase * TAU) * e * .26f } }
                else -> { val e = 1f - skinT / .05f; if (e <= 0f) skin = 0 else { skinPhase += 1150f * tick; x = sin(skinPhase * TAU) * e * e * .13f } }
            }
            v = x * skinVol
        }
        if (cymbal != 0) {
            cymbalT += tick
            var x = 0f
            when (cymbal) {
                HAT -> { val e = 1f - cymbalT / .035f; if (e <= 0f) cymbal = 0 else x = noise() * e * .07f }
                OPEN -> { val e = 1f - cymbalT / .16f; if (e <= 0f) cymbal = 0 else x = noise() * e * e * .06f }
                // La ride : le bruit privé de ses graves (différence de deux tirages), plus long et plus fin qu'une charleston.
                RIDE -> { val e = 1f - cymbalT / .1f; if (e <= 0f) cymbal = 0 else { val n = noise(); x = (n - cymbalLast) * e * e * .035f; cymbalLast = n } }
                CRASH -> { val e = 1f - cymbalT / .5f; if (e <= 0f) cymbal = 0 else x = noise() * e * e * e * .09f }
                else -> { val e = 1f - cymbalT / .02f; if (e <= 0f) cymbal = 0 else x = (if (cymbalT * 2400f % 1f < .5f) 1f else -1f) * e * .05f }
            }
            v += x * cymbalVol
        }
        return v
    }

    // ═══ Bruitages ════════════════════════════════════════════════════════════════════════════

    /** Un morceau de bruitage : une onde ([wave] 0 carrée, 1 triangle, 2 bruit) qui glisse de [f0] à [f1]. */
    private class Part(val at: Float, val wave: Int, val f0: Float, val f1: Float, val dur: Float, val vol: Float, val duty: Float = .5f)

    private val fxT = FloatArray(JpSfx.entries.size) { 99f }
    private val fxPhase = Array(JpSfx.entries.size) { FloatArray(8) }
    private val fxHold = Array(JpSfx.entries.size) { FloatArray(8) }

    // ═══ Rendu ════════════════════════════════════════════════════════════════════════════════

    fun render(out: ShortArray, n: Int) {
        if (wantedTrack != track) startTrack(wantedTrack)
        for (i in pending.indices) if (pending[i]) { pending[i] = false; if (soundOn) { fxT[i] = 0f; fxPhase[i].fill(0f) } }
        var done = 0
        while (done < n) {
            val s = song
            if (s != null && stepLeft <= 0) stepMusic(s)
            // Un morceau s'arrête sur une frontière de pas : les notes tombent au bon échantillon.
            val count = minOf(n - done, CHUNK, if (song != null) stepLeft else CHUNK)
            mixBuf.fill(0f, 0, count)
            if (song != null) {
                stepLeft -= count
                // Musique coupée : les voix ne sont même pas calculées.
                if (musicOn) for (v in 0 until 4) if (voices[v].renderMono(tmp, count)) for (k in 0 until count) mixBuf[k] += tmp[k] * MUSIC
                if (musicOn) for (k in 0 until count) mixBuf[k] += drumSample() * MUSIC
            }
            if (soundOn) effects(count)
            for (k in 0 until count) {
                // Limiteur doux : au-delà de 70 %, la crête s'arrondit au lieu de s'écraser.
                val x = mixBuf[k]; val a = if (x < 0f) -x else x
                val y = if (a < .7f) a else .7f + .3f * kotlin.math.tanh((a - .7f) / .3f)
                out[done + k] = ((if (x < 0f) -y else y) * 30000f).toInt().toShort()
            }
            done += count
        }
    }

    private fun effects(count: Int) {
        val dt = 1f / rate
        for (id in fxT.indices) {
            if (fxT[id] > 4f) continue
            val parts = FX[id]; val ph = fxPhase[id]; val hold = fxHold[id]
            var t = fxT[id]
            for (k in 0 until count) {
                var live = false
                var v = 0f
                for (p in parts.indices) {
                    val part = parts[p]; val u = (t - part.at) / part.dur
                    if (u < 0f) { live = true; continue }
                    if (u >= 1f) continue
                    live = true
                    ph[p] += part.f0 * (part.f1 / part.f0).pow(u) * dt
                    val x = when (part.wave) {
                        0 -> if (ph[p] % 1f < part.duty) 1f else -1f
                        1 -> tri(ph[p])
                        else -> { if (ph[p] >= 1f) { ph[p] -= 1f; hold[p] = noise() }; hold[p] }
                    }
                    v += x * part.vol * (if (u > .7f) (1f - u) / .3f else 1f)
                }
                mixBuf[k] += v
                t += dt
                if (!live) { t = 99f; break }
            }
            fxT[id] = t
        }
    }

    private fun tri(p: Float): Float {
        val x = p % 1f
        val v = if (x < .5f) x * 4f - 1f else 3f - x * 4f
        return (v * 7.5f).toInt() / 7.5f
    }

    private fun noise(): Float {
        val bit = (lfsr xor (lfsr shr 1)) and 1
        lfsr = (lfsr shr 1) or (bit shl 14)
        return if (lfsr and 1 == 0) 1f else -1f
    }

    companion object {
        const val TRACK_HOME = 0
        const val TRACK_PLAY = 1
        const val TRACK_FEVER = 2
        const val TRACK_OVER = 3
        const val TRACK_DANGER = 4
        /** Une version plus pressée de la partie (le thème en ré, puis les deux blues), pour une fin de partie tendue. */
        const val TRACK_RUSH = 5

        private val NAMES = mapOf('c' to 0, 'd' to 2, 'e' to 4, 'f' to 5, 'g' to 7, 'a' to 9, 'b' to 11)

        /** Numéro MIDI d'une note écrite `c4`, `f#3`, `bb4`. */
        fun note(name: String): Int {
            var semi = NAMES.getValue(name[0]); var i = 1
            if (name[i] == '#') { semi++; i++ } else if (name[i] == 'b') { semi--; i++ }
            return 12 * (name.substring(i).toInt() + 1) + semi
        }

        /** Hauteur (0 à 11) d'un nom d'accord : `C`, `F#`, `Bb`. */
        private fun pitchClass(name: String): Int =
            NAMES.getValue(name[0].lowercaseChar()) + if (name.length > 1) (if (name[1] == '#') 1 else -1) else 0

        /** La note de hauteur [pc] la plus grave à partir de [floor]. */
        private fun pitch(pc: Int, floor: Int) = floor + ((pc - floor) % 12 + 12) % 12

        private fun put(out: IntArray, at: Int, midi: Int, velocity: Float) { out[at] = midi or ((velocity * 255f).roundToInt().coerceIn(1, 255) shl 8) }
        private fun cut(text: String) = text.split('|').map { it.trim() }.filter { it.isNotEmpty() }
        private fun words(text: String) = text.trim().split(Regex("\\s+"))

        private const val CHUNK = 256
        private const val TAU = 2f * PI.toFloat()
        private const val MUSIC = 1f
        private const val HOLD = -1
        private const val OFF = -2
        private const val LEAD = 0; private const val SECOND = 1; private const val STRUM = 2; private const val BASS = 3
        // Registres : la basse qui marche et le boogie partent de mi 2, la pédale de ré 2, les accords de sol 3.
        private const val WALK = 40; private const val BOOGIE = 40; private const val PEDAL = 38; private const val CHORDS = 55
        private const val KICK = 1; private const val SNARE = 2; private const val TOM = 3; private const val FLOOR_TOM = 4; private const val BLOCK = 5
        private const val HAT = 1; private const val OPEN = 2; private const val RIDE = 3; private const val CRASH = 4; private const val TICK = 5

        /** Une peau de batterie et sa force (en dixièmes) : grosse caisse (`j` effleurée, `K` appuyée), caisse claire (`g` effleurée), toms, woodblock. */
        private fun skin(c: Char): Int = when (c) {
            '.' -> 0
            'k' -> KICK or (8 shl 4); 'K' -> KICK or (11 shl 4); 'j' -> KICK or (5 shl 4)
            's' -> SNARE or (9 shl 4); 'S' -> SNARE or (12 shl 4); 'g' -> SNARE or (4 shl 4)
            't' -> TOM or (10 shl 4); 'u' -> FLOOR_TOM or (10 shl 4); 'w' -> BLOCK or (10 shl 4)
            else -> error("Peau inconnue : $c")
        }

        /** Une cymbale : charleston fermée ou ouverte, ride, crash, tic d'horloge. */
        private fun cymbal(c: Char): Int = when (c) {
            '.' -> 0
            'h' -> HAT or (10 shl 4); 'o' -> OPEN or (10 shl 4); 'r' -> RIDE or (10 shl 4); 'c' -> CRASH or (10 shl 4); 'i' -> TICK or (10 shl 4)
            else -> error("Cymbale inconnue : $c")
        }

        private fun family(tones: String, voicing: String, colors: String = "") = Quality(
            tones.split(' ').map { it.toInt() }.toIntArray(), voicing.split(' ').map { it.toInt() }.toIntArray(),
            if (colors.isEmpty()) IntArray(0) else colors.split(' ').map { it.toInt() }.toIntArray()
        )

        /** Les accords connus, en demi-tons au-dessus de la fondamentale : sons, notes jouées par l'accompagnement, couleurs. */
        private val QUALITIES = mapOf(
            "" to family("0 4 7", "0 4 7", "2 9"), "6" to family("0 4 7 9", "0 4 9", "2"), "M7" to family("0 4 7 11", "4 7 11", "2 9"),
            "7" to family("0 4 7 10", "0 4 10", "2 9"), "7+" to family("0 4 8 10", "4 8 10"), "+" to family("0 4 8", "0 4 8"),
            "m" to family("0 3 7", "0 3 7", "2 5"), "m6" to family("0 3 7 9", "0 3 9", "2 5"), "m7" to family("0 3 7 10", "3 7 10", "2 5"),
            "m7b5" to family("0 3 6 10", "3 6 10", "5"), "o7" to family("0 3 6 9", "0 3 6 9"), "o" to family("0 3 6", "0 3 6")
        )

        /**
         * Les accompagnements, une mesure de 16 doubles croches : `x` accord (`X` appuyé, `q` effleuré), `>` l'accord
         * suivant joué en avance, `0`-`3` une seule note de l'accord (arpège), `-` tenir, `.` couper.
         */
        private val COMP = mapOf(
            '_' to "................",
            's' to "....x.......x...",   // swing : un accord sec sur les temps 2 et 4
            'c' to "X-....x-........",   // charleston
            'd' to "......x-....X-..",   // charleston décalé
            'p' to "q-..X...q-..X...",   // la pompe manouche : quatre temps, 2 et 4 claqués
            'o' to "....x-......x-..",   // le « pah » du stride
            'b' to "..x...x...x...x.",   // les contretemps du boogie
            'l' to "x--x--x---x--x--",   // bossa
            'm' to "x--x--x--x---x--",   // bossa, mesure de réponse
            'a' to "0-1-2-3-2-1-2-1-",   // arpège de harpe
            'h' to "x-------x-------",   // nappe
            'k' to "X-..............",   // coup d'arrêt
            'K' to "X-......X-......",   // deux coups
            'z' to "....X-..X--....."    // « two bits » : la chute
        )

        init { require(COMP.values.all { it.length == 16 }) }

        /** Les batteries, une mesure : la ligne des peaux et celle des cymbales (voir [skin] et [cymbal]). */
        private val DRUMS = mapOf(
            '_' to ("................" to "................"),
            'I' to ("j.......j......." to "....h.......h..."),   // lever de rideau : le pied seul
            'S' to ("j.......j.....g." to "r...h.r.r...h.r."),   // swing léger, « ting, ting-a-ting »
            'W' to ("j...s...j...s.g." to "r...h.r.r...h.r."),   // swing appuyé : caisse claire sur 2 et 4
            'X' to ("K...s...j...s.g." to "c...h.r.r...h.r."),   // le même, avec la cymbale d'entrée
            'T' to ("k...w...k...w.w." to "..h...h...h...h."),   // deux temps au woodblock
            'U' to ("k...s...k...s..." to "h.h.h.h.h.h.h.h."),   // deux temps au galop
            'V' to ("K...s...k...s..." to "c.h.h.h.h.h.h.h."),   // le même, avec la cymbale d'entrée
            'M' to ("j...g...j...g..." to "h...h.h.h...h.h."),   // manouche, aux balais
            'B' to ("k...s...k.k.s..." to "h.h.h.h.h.h.h.o."),   // shuffle du boogie
            'C' to ("K...s...k.k.s..." to "c.h.h.h.h.h.h.o."),   // le même, avec la cymbale d'entrée
            'L' to ("k..w..w.k.w..w.." to "h.h.h.h.h.h.h.h."),   // bossa : la clave au woodblock
            'D' to ("k.....k.s.....k." to "i.i.i.i.i.i.i.i."),   // danger : le tic-tac
            'F' to ("k...s...s.s.ssss" to "r...h.r........."),   // relance à la caisse claire
            'G' to ("k...s...t.t.u.u." to "r...h.r........."),   // relance aux toms
            'Q' to ("k.......k......." to "c.......c......."),   // deux coups d'arrêt
            'O' to ("k.......k......." to "................"),   // un pas lourd par soupir
            'Y' to ("w...w.w.w...w..." to "................"),   // le woodblock double la chute
            'Z' to ("....k...K......." to "....c...c.......")    // « two bits »
        )

        init { require(DRUMS.values.all { it.first.length == 16 && it.second.length == 16 }) }

        // ─── L'orchestre (les gains tiennent compte de l'amplitude propre à chaque onde SCC) ───
        private val TRUMPET = Patch(56, .46f)     // trompette : carré irrégulier
        private val REED = Patch(80, .30f)        // clarinette : carré plein
        private val HONKY = Patch(3, .38f)        // piano bastringue : carré 25 % qui s'éteint
        private val XYLO = Patch(13, .37f)        // xylophone
        private val VIBES = Patch(11, .26f)       // vibraphone : triangle qui s'éteint
        private val FLUTE = Patch(73, .12f)       // flûte : sinus
        private val FIDDLE = Patch(40, .30f)      // violon manouche
        private val TROMBONE = Patch(57, .36f)
        private val SECTION = Patch(56, .25f)     // les cuivres qui doublent ou répondent
        private val CHORUS = Patch(80, .19f)      // les anches qui doublent
        private val PAD = Patch(71, .07f)         // nappe de notes guides
        private val GUITAR = Patch(24, .13f)      // guitare nylon
        private val STEEL = Patch(25, .12f)       // guitare acier
        private val BANJO = Patch(15, .13f)       // impulsion fine et piquée
        private val KEYS = Patch(1, .08f)         // piano doux : triangle
        private val HARP = Patch(46, .13f)
        private val UPRIGHT = Patch(32, .16f)     // contrebasse
        private val SLAP = Patch(36, .2f)        // basse claquée du boogie
        private val SUB = Patch(38, .32f)         // basse ronde
        private val LOUNGE = Patch(38, .25f)      // la même, en retrait
        private val TUBA = Patch(58, .5f)

        // ─── Le thème, en do : 16 mesures, la grille d'un vieux standard de dixieland ───
        private const val GRID = "C6 | C6 | Dm7 | G7 | Dm7 | G7 | C6 | C6 G7 | C6 | C7 | F6 | F#o7 | C6/G | A7 | D7 G7 | "
        // Le motif (ré dièse-mi qui saute au sol, au la, puis au do) et sa marche sur ré mineur - sol 7 (mi-fa vers la, do, ré).
        private const val THEME_1 = "e5 g5 . d#5 e5 a5 . d#5 | e5 c6 - a5 g5 - . e5 | f5 a5 . e5 f5 c6 . e5 | f5 d6 - b5 g5 - . . | "
        // La réponse, qui redescend vers la tonique ; et sa variante en croches pour la reprise.
        private const val THEME_2 = "d6 - c6 a5 - f5 a5 - | g5 - b5 d6 - b5 g5 f5 | e5 - g5 c6 - - a5 g5 | e5 - c5 - . . . d#5 | "
        private const val THEME_2B = "d6 c6 a5 f5 d5 f5 a5 c6 | b5 - g5 b5 d6 - f6 - | e6 - c6 a5 - g5 e5 - | g5 - e5 c5 - . . d#5 | "
        // Le motif part vers la sous-dominante, grimpe jusqu'au mi aigu et retombe par la cadence.
        private const val THEME_3 = "e5 g5 . d#5 e5 a5 . d#5 | e5 c6 - bb5 g5 - . g#5 | a5 c6 . g#5 a5 d6 . g#5 | a5 eb6 - c6 a5 - f#5 - | " +
            "g5 - e5 g5 c6 - e6 - | c#6 - a5 g5 - e5 c#5 - | d5 f#5 a5 c6 b5 - g5 b5 | "
        private const val THEME = THEME_1 + THEME_2 + THEME_3
        private const val THEME_B = THEME_1 + THEME_2B + THEME_3

        // ─── Le trio, en fa : le même saut de tierce, étiré en valeurs longues sur un deux-temps de bastringue ───
        private const val TRIO_GRID_1 = "F6 | F6 | C7 | C7 | C7 | C7 | F6 | F6 C7"
        private const val TRIO_1 = "c6 - - a5 - - f5 g#5 | a5 - - f5 - - . . | bb5 - - g5 - - e5 f#5 | g5 - - e5 - - . . | " +
            "e5 g5 bb5 d6 - c6 bb5 g5 | e5 - g5 bb5 - g5 e5 - | f5 - a5 c6 - d6 c6 a5 | f5 - - - . . a5 bb5"
        private const val TRIO_GRID_2 = "F6 | F7 | Bb6 | Bbm6 | F6/C | D7 | G7 C7 | "
        private const val TRIO_2 = "c6 - - a5 - - f5 g#5 | a5 - - eb6 - - c6 - | d6 - - bb5 - - g5 a5 | bb5 - - db6 - - bb5 g5 | " +
            "a5 - c6 f6 - - c6 a5 | f#5 - a5 c6 - a5 f#5 d5 | g5 b5 d6 f6 e6 - c6 bb5 | "

        // ─── Le pont manouche, en ré mineur : le motif en mineur, puis deux septièmes qui glissent d'un demi-ton ───
        private const val GYPSY_GRID = "Dm6 | Dm6 | Gm6 | Gm6 | Bb7 | A7 | Dm6 | "
        private const val GYPSY = "f5 a5 . e5 f5 b5 . e5 | f5 d6 - b5 a5 - . a4 | bb4 d5 . a4 bb4 e5 . a4 | bb4 g5 - e5 d5 - . . | " +
            "d5 f5 ab5 bb5 - ab5 f5 d5 | c#5 e5 g5 a5 - g5 e5 c#5 | d5 - f5 a5 - d6 - - | "

        // ─── Les deux blues, en sol : un riff et sa réponse, puis le chorus de xylophone ───
        private val BLUES_1 = Section(
            "blues 1", "G6 | C7 | G6 | G7 | C7 | C7 | G6 | G6 | D7 | C7 | G6 E7 | A7 D7",
            lead = "b4 d5 e5 g5 - e5 d5 - | . . . . . . . a#4 | b4 d5 e5 g5 - e5 d5 - | f5 - d5 b4 - . . a4 | " +
                "bb4 d5 e5 g5 - e5 d5 - | . . . . . . . a#4 | b4 d5 e5 g5 - e5 d5 - | g5 - e5 d5 - b4 g4 - | " +
                "a4 c5 d5 f#5 - d5 c5 - | g4 bb4 c5 e5 - c5 bb4 - | b4 d5 g5 - g#5 - e5 - | c#5 e5 g5 - f#5 - d5 -",
            second = ". | . . e5 . e5 g5 - . | . | . | . | . . e5 . e5 bb5 - . | . | . | . | . | . | .",
            bass = "b", comp = "s", drums = "CBBBBBBBBBBG", secondPatch = CHORUS, compPatch = KEYS, bassPatch = SLAP, drumLevel = .85f
        )
        private val BLUES_2 = Section(
            "blues 2", "G6 | G6 | G6 | G7 | C7 | C7 | G6 | E7 | A7 | D7 | G6 C7 | G6 A7",
            lead = "d6 - b5 g5 - e5 g5 a#5 | b5 d6 e6 - d6 b5 g5 - | e5 g5 a5 b5 - d6 b5 g5 | f5 - - d5 f5 g5 b5 d6 | " +
                "e6 - c6 bb5 - g5 e5 - | g5 bb5 c6 e6 - c6 g5 a#5 | b5 d6 . a#5 b5 e6 . g5 | g#5 b5 d6 e6 - d6 b5 g#5 | " +
                "g5 a5 c#6 e6 - c#6 a5 g5 | f#5 a5 c6 d6 - c6 a5 f#5 | g5 b5 d6 - e6 - c6 bb5 | b5 - g5 - e5 g5 a5 f5",
            // Sous le chorus, la ligne des notes guides descend par demi-tons.
            second = "b3 | d4 | e4 | f4 | e4 | e4 | d4 | d4 | c#4 | c4 | b3 bb3 | b3 c#4",
            bass = "b", comp = "b", drums = "CBBBBBBBBBBG", leadPatch = XYLO, secondPatch = PAD, compPatch = KEYS, bassPatch = SLAP, drumLevel = .85f
        )

        // ─── Le thème en mineur (do mineur), pour le danger ───
        private const val MINOR_GRID = "Cm6 | Cm6 | Dm7b5 | G7 | Dm7b5 | G7 | Cm6 | Cm6 G7 | Cm6 | C7 | Fm6 | F#o7 | Cm6/G | Ab7 | Dm7b5 G7 | "
        private const val MINOR = "eb5 g5 . d5 eb5 a5 . d5 | eb5 c6 - a5 g5 - . e5 | f5 ab5 . e5 f5 c6 . e5 | f5 d6 - b5 g5 - . . | " +
            "d6 - c6 ab5 - f5 ab5 - | g5 - b5 d6 - b5 g5 f5 | eb5 - g5 c6 - - a5 g5 | eb5 - c5 - . . . d5 | " +
            "eb5 g5 . d5 eb5 a5 . d5 | e5 c6 - bb5 g5 - . g5 | ab5 c6 . g5 ab5 d6 . g5 | a5 eb6 - c6 a5 - f#5 - | " +
            "g5 - eb5 g5 c6 - eb6 - | c6 - ab5 gb5 - eb5 c5 - | d5 f5 ab5 c6 b5 - g5 b5 | "

        private val SONGS: List<Song> = listOf(
            // 0. Accueil : le thème en bossa de salon, en sol puis le trio en do ; vibraphone, flûte, guitare.
            Song(100, .5f, loop = true, loopBar = 2, resume = false, resets = true, sections = listOf(
                Section("accueil, entrée", "C6 | G7", lead = ". | . . . . . . . d#5", key = -5, bass = "l", comp = "lm", drums = "L",
                    leadPatch = VIBES, bassPatch = LOUNGE, drumLevel = .7f),
                Section("accueil, thème", GRID + "C6 C6 C7 C7", lead = THEME + "c6 - . g5 bb5 - a5 bb5", key = -5, bass = "l", comp = "lm", drums = "L",
                    leadPatch = VIBES, bassPatch = LOUNGE, drumLevel = .7f),
                Section("accueil, trio", TRIO_GRID_1, lead = TRIO_1, key = -5, bass = "l", comp = "a", drums = "L",
                    leadPatch = FLUTE, compPatch = HARP, bassPatch = LOUNGE, drumLevel = .6f),
                Section("accueil, trio 2", TRIO_GRID_2 + "F6 G7", lead = TRIO_2 + "a5 - f5 - . . . d#5", key = -5, bass = "l", comp = "a", drums = "L",
                    leadPatch = FLUTE, compPatch = HARP, bassPatch = LOUNGE, drumLevel = .6f),
                Section("accueil, reprise", GRID + "C6 C6 C6 G7", lead = THEME_B + "c6 - . g5 c6 - . d#5", second = "=", key = -5, bass = "l", comp = "lm", drums = "L",
                    leadPatch = VIBES, secondPatch = Patch(11, .14f), bassPatch = LOUNGE, drumLevel = .7f)
            )),
            // 1. La partie : thème en do (deux fois), trio en fa, pont manouche en ré mineur, deux blues en sol, thème en ré, retour.
            Song(152, .62f, loop = true, loopBar = 4, resume = true, resets = false, sections = listOf(
                Section("entrée", "C6 A7 | Dm7 G7 | C6 A7 | Dm7 G7", lead = ". | . | e5 g5 a5 c6 c#6 - a5 - | d6 - a5 f5 g5 - . d#5",
                    bass = "t", comp = "s", drums = "IISF", level = .9f),
                Section("thème", GRID + "C6 C6 C6 G7", lead = THEME + "c6 - . g5 c6 - . d#5", bass = "w", comp = "c", drums = "SSSSSSSFSSSSSSSG", level = .92f),
                Section("thème, reprise", GRID + "C6 C6 C7 C7", lead = THEME_B + "c6 - . g5 bb5 - a5 bb5", second = "=",
                    bass = "w", comp = "p", drums = "XWWWWWWFWWWWWWWG"),
                Section("trio", TRIO_GRID_1, lead = TRIO_1, bass = "o", comp = "o", drums = "T", leadPatch = HONKY, compPatch = BANJO, level = .9f),
                Section("trio 2", TRIO_GRID_2 + "F6 F6 F6 A7", lead = TRIO_2 + "a5 - f5 - . . . e5", second = "=", bass = "o", comp = "o", drums = "TTTTTTTF",
                    leadPatch = HONKY, secondPatch = Patch(3, .2f), compPatch = BANJO, level = .95f),
                Section("pont manouche", GYPSY_GRID + "D7", lead = GYPSY + "c6 - a5 f#5 - d5 . a#4", bass = "t", comp = "p", drums = "MMMMMMMF",
                    leadPatch = FIDDLE, level = .9f),
                BLUES_1, BLUES_2,
                Section("thème en ré", GRID + "C6", lead = THEME + "c6 - . g5 c6 - . .", second = "=", key = 2, bass = "w", comp = "cd", drums = "XWWWWWWFWWWWWWWG"),
                Section("retour", "D6 B7 | Em7 A7 | Dm7 G7 | G7", lead = "f#5 a5 d6 - d#6 - b5 - | e6 - b5 g5 c#6 - a5 - | d6 - a5 f5 b5 - g5 - | g5 . g5 . g5 - . d#5",
                    second = "=", bass = "t", comp = "K", drums = "QQQF")
            )),
            // 2. Jackpot : le thème au galop, en mi bémol puis en fa ; xylophone, cuivres, banjo.
            Song(208, .54f, loop = true, loopBar = 0, resume = false, resets = false, sections = listOf(
                Section("fièvre", GRID + "C6 C6 A7 A7", lead = THEME + "c6 - . g5 a5 - . f5", second = "=", key = 3, bass = "o", comp = "o", drums = "VUUUUUUFUUUUUUUG",
                    leadPatch = XYLO, secondPatch = Patch(13, .22f), compPatch = BANJO, drumLevel = .78f),
                Section("fièvre, un ton plus haut", GRID + "C6 C6 F7 F7", lead = THEME + "c6 - . g5 a5 - . c#5", second = "=", key = 5, bass = "o", comp = "o", drums = "VUUUUUUFUUUUUUUG",
                    leadPatch = XYLO, secondPatch = Patch(13, .22f), compPatch = BANJO, drumLevel = .78f)
            )),
            // 3. Partie finie : le trombone qui dégringole (« wah, wah, wah, waaah »), puis la pirouette « shave and a haircut, two bits ».
            Song(100, .5f, loop = false, loopBar = 0, resume = false, resets = true, sections = listOf(
                Section("dégringolade", "Bb7 A7 | Ab7 G7", lead = "d5 - - . c#5 - - . | c5 - - . b4 - - -", second = "ab4 - - . g4 - - . | gb4 - - . f4 - - -",
                    bassLine = "bb2 - - . a2 - - . | ab2 - - . g2 - - -", comp = "_", drums = "O",
                    leadPatch = TROMBONE, secondPatch = Patch(57, .26f), bassPatch = TUBA),
                Section("pirouette", "C6 | C6 G7 C6 C6", lead = "c5 - g4 g4 a4 - g4 - | . . b4 - c5 - . .",
                    bassLine = "c3 - g2 g2 a2 - g2 - | . . b2 - c3 - . .", comp = "_z", drums = "YZ", bpm = 126,
                    leadPatch = HONKY, compPatch = BANJO, bassPatch = TUBA)
            )),
            // 4. Danger : le thème en do mineur, pressé par le tic-tac ; le pont manouche en fa mineur au milieu.
            Song(164, .56f, loop = true, loopBar = 2, resume = true, resets = false, sections = listOf(
                Section("danger, entrée", "Cm6 | G7", lead = ". | . . . . . . . d5", bass = "p", comp = "_", drums = "D", leadPatch = REED, bassPatch = SUB, drumLevel = .82f),
                Section("danger", MINOR_GRID + "Cm6 Cm6 C7 C7", lead = MINOR + "c6 - . g5 bb5 - . g5", bass = "p", comp = "p", drums = "DDDDDDDFDDDDDDDG",
                    leadPatch = REED, compPatch = STEEL, bassPatch = SUB, drumLevel = .82f),
                Section("danger, pont", GYPSY_GRID + "E7", lead = GYPSY + "d6 - b5 g#5 - e5 . b4", key = 3, bass = "w", comp = "b", drums = "DDDDDDDF",
                    leadPatch = FIDDLE, compPatch = STEEL, bassPatch = SUB, drumLevel = .82f),
                Section("danger, reprise", MINOR_GRID + "Cm6 Cm6 Cm6 G7", lead = MINOR + "c6 - . g5 c6 - . d5", second = "=", bass = "p", comp = "p", drums = "DDDDDDDFDDDDDDDG",
                    leadPatch = REED, secondPatch = CHORUS, compPatch = STEEL, bassPatch = SUB, drumLevel = .82f)
            )),
            // 5. La partie, pressée : le thème en ré puis les deux blues en sol, plus vite et caisse claire en avant.
            Song(176, .6f, loop = true, loopBar = 0, resume = true, resets = false, sections = listOf(
                Section("thème pressé", GRID + "C6 C6 C7 C7", lead = THEME_B + "c6 - . g5 bb5 - . g#4", second = "=", key = 2,
                    bass = "w", comp = "p", drums = "XWWWWWWFWWWWWWWG"),
                BLUES_1.copy(drums = "CBBBBBBGBBBG"), BLUES_2
            ))
        )

        private fun p(at: Float, wave: Int, f0: Float, f1: Float, dur: Float, vol: Float, duty: Float = .5f) = Part(at, wave, f0, f1, dur, vol, duty)

        /** Dans l'ordre de [JpSfx]. */
        private val FX: Array<Array<Part>> = arrayOf(
            /* PEG */ arrayOf(p(0f, 1, 1900f, 1600f, .018f, .045f)),
            /* DROP */ arrayOf(p(0f, 0, 300f, 220f, .03f, .04f, .25f)),
            /* HOLE */ arrayOf(p(0f, 1, 520f, 780f, .06f, .1f)),
            /* GOLD */ arrayOf(p(0f, 0, 1047f, 1047f, .05f, .11f), p(.05f, 0, 1568f, 1568f, .05f, .11f), p(.1f, 0, 2093f, 2093f, .1f, .11f)),
            /* REEL */ arrayOf(p(0f, 2, 900f, 300f, .04f, .12f), p(0f, 1, 160f, 110f, .05f, .14f)),
            /* LOCK */ arrayOf(p(0f, 0, 1400f, 1400f, .02f, .07f, .125f), p(.025f, 0, 1000f, 1000f, .03f, .07f, .125f)),
            /* SPIN */ arrayOf(p(0f, 2, 400f, 3000f, .18f, .07f), p(0f, 0, 220f, 440f, .15f, .07f, .25f)),
            /* WIN */ arrayOf(p(0f, 0, 988f, 988f, .05f, .1f), p(.05f, 0, 1319f, 1319f, .05f, .1f), p(.1f, 0, 1568f, 1568f, .09f, .1f)),
            /* BIG */ arrayOf(p(0f, 0, 784f, 784f, .05f, .11f), p(.05f, 0, 988f, 988f, .05f, .11f), p(.1f, 0, 1319f, 1319f, .05f, .11f),
                p(.15f, 0, 1568f, 1568f, .05f, .11f), p(.2f, 0, 2093f, 2093f, .14f, .11f)),
            /* JACKPOT */ arrayOf(p(0f, 0, 523f, 523f, .09f, .12f), p(.09f, 0, 659f, 659f, .09f, .12f), p(.18f, 0, 784f, 784f, .09f, .12f),
                p(.27f, 0, 1047f, 1047f, .09f, .12f), p(.36f, 0, 1319f, 1319f, .1f, .12f), p(.46f, 0, 1568f, 2093f, .4f, .12f), p(0f, 2, 300f, 6000f, .5f, .08f)),
            /* OVER */ arrayOf(p(0f, 0, 330f, 110f, .7f, .16f)),
            /* UI */ arrayOf(p(0f, 0, 880f, 880f, .04f, .12f)),
            /* BACK */ arrayOf(p(0f, 0, 440f, 440f, .04f, .12f)),
            /* REFILL */ arrayOf(p(0f, 0, 659f, 659f, .05f, .1f, .25f), p(.05f, 0, 988f, 988f, .05f, .1f, .25f), p(.1f, 0, 1319f, 1976f, .12f, .1f, .25f)),
            /* BONUS */ arrayOf(p(0f, 1, 880f, 1760f, .08f, .12f), p(.06f, 0, 1319f, 2637f, .12f, .08f, .25f), p(0f, 2, 6000f, 9000f, .08f, .04f)),
            /* CASH */ arrayOf(p(0f, 0, 1319f, 1319f, .04f, .09f, .25f), p(.04f, 0, 1568f, 1568f, .04f, .09f, .25f), p(.08f, 0, 2093f, 2093f, .04f, .09f, .25f),
                p(.12f, 0, 2637f, 2637f, .1f, .09f, .25f), p(0f, 2, 8000f, 4000f, .2f, .04f)),
            /* BUMP */ arrayOf(p(0f, 0, 170f, 520f, .06f, .13f, .25f), p(0f, 2, 2600f, 700f, .04f, .07f))
        )

        init { require(FX.size == JpSfx.entries.size) }
    }
}
