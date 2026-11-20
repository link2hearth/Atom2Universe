package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.studio.dsp.GxSynth
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Le son du jeu. La musique passe par le moteur SCC du Studio ([GxSynth], la puce des jeux de tir
 * sur MSX) : une voix de mélodie, une d'arpèges, une de basse. La batterie et les bruitages sont
 * calculés ici, en ondes carrées, triangles et bruit. Aucun fichier son, aucune dépendance Android :
 * l'hôte ne fait que vider [render].
 */
class SfChip(private val rate: Int = 48000) {
    @Volatile var soundOn = true
    @Volatile var musicOn = true
    @Volatile private var wantedTrack = -1
    private val pending = BooleanArray(Sfx.entries.size)

    fun sfx(s: Sfx) { pending[s.ordinal] = true }
    fun music(track: Int) { wantedTrack = track }

    // ═══ Musique ══════════════════════════════════════════════════════════════════════════════

    /**
     * Un morceau : un accord et une mesure de mélodie (16 doubles croches) par mesure.
     * [programs] : les instruments SCC (numéros General MIDI) de la mélodie, des arpèges et de la basse.
     */
    private class Song(val bpm: Int, val loop: Boolean, chords: String, lead: List<String>, val bassStyle: Int, val drumStyle: Int, val programs: IntArray) {
        val chords: List<String> = chords.split(' ')
        val lead: List<List<String>> = lead.map { bar -> bar.trim().split(Regex("\\s+")).also { require(it.size == 16) { "Mesure de ${it.size} pas : $bar" } } }
        val bars: Int get() = this.chords.size
    }

    private var song: Song? = null
    private var track = -1
    private var stepLeft = 0
    private var stepIndex = 0
    // Voix SCC : 0 mélodie, 1 arpège, 2 basse.
    private val voices = arrayOf(GxSynth(rate, 2, 0), GxSynth(rate, 2, 1), GxSynth(rate, 2, 2))
    private val held = IntArray(3) { -1 }
    private val tmp = FloatArray(CHUNK)
    private val mixBuf = FloatArray(CHUNK)
    private var drum = 0; private var drumT = 1f; private var drumPhase = 0f
    private var lfsr = 0x4a3f
    private var noiseHold = 0f; private var noiseT = 0f

    private fun startTrack(t: Int) {
        track = t; song = SONGS.getOrNull(t); stepIndex = 0; stepLeft = 0; drum = 0
        for (v in voices) v.clear()
        held.fill(-1)
        song?.let { s -> for (i in 0 until 3) voices[i].select(false, s.programs[i]) }
    }

    private fun play(voice: Int, midi: Int, velocity: Float) {
        if (held[voice] >= 0) voices[voice].noteOff(held[voice])
        held[voice] = midi
        if (midi >= 0) voices[voice].noteOn(midi, velocity)
    }

    private fun stepMusic(s: Song) {
        val total = s.bars * 16
        if (stepIndex >= total) { if (s.loop) stepIndex = 0 else { for (i in 0 until 3) play(i, -1, 0f); song = null; return } }
        val bar = stepIndex / 16; val pos = stepIndex % 16
        val chord = s.chords[bar]
        val minor = chord.endsWith("m")
        val root = note(chord.removeSuffix("m").lowercase() + "3")
        val triad = intArrayOf(0, if (minor) 3 else 4, 7, 12)
        // Mélodie.
        when (val tok = s.lead[bar % s.lead.size][pos]) {
            "-" -> Unit
            "." -> play(0, -1, 0f)
            else -> play(0, note(tok), 1f)
        }
        // Arpège : les notes de l'accord égrenées en doubles croches.
        play(1, root + 12 + triad[ARP[pos % ARP.size]], .8f)
        // Basse.
        val b = BASS[s.bassStyle][pos]
        if (b >= 0) play(2, root - 12 + b, 1f) else if (b == -2) play(2, -1, 0f)
        // Batterie.
        val d = DRUMS[s.drumStyle][pos]
        if (d != '.') { drum = when (d) { 'k' -> 1; 's' -> 2; else -> 3 }; drumT = 0f; drumPhase = 0f }
        stepIndex++
    }

    // ═══ Bruitages ════════════════════════════════════════════════════════════════════════════

    /** Un morceau de bruitage : une onde ([wave] 0 carrée, 1 triangle, 2 bruit) qui glisse de [f0] à [f1]. */
    private class Part(val at: Float, val wave: Int, val f0: Float, val f1: Float, val dur: Float, val vol: Float, val duty: Float = .5f)

    private val fxT = FloatArray(Sfx.entries.size) { 99f }
    private val fxPhase = Array(Sfx.entries.size) { FloatArray(6) }
    private val fxHold = Array(Sfx.entries.size) { FloatArray(6) }

    // ═══ Rendu ════════════════════════════════════════════════════════════════════════════════

    fun render(out: ShortArray, n: Int) {
        if (wantedTrack != track) startTrack(wantedTrack)
        for (i in pending.indices) if (pending[i]) { pending[i] = false; if (soundOn) { fxT[i] = 0f; fxPhase[i].fill(0f) } }
        var done = 0
        while (done < n) {
            val s = song
            if (s != null && stepLeft <= 0) { stepMusic(s); stepLeft = rate * 15 / s.bpm }
            // Un morceau s'arrête sur une frontière de pas : les notes tombent au bon échantillon.
            val count = minOf(n - done, CHUNK, if (song != null) stepLeft else CHUNK)
            mixBuf.fill(0f, 0, count)
            if (song != null) {
                stepLeft -= count
                // Musique coupée : les voix ne sont même pas calculées.
                if (musicOn) for (v in 0 until 3) if (voices[v].renderMono(tmp, count)) { val g = GAIN[v]; for (k in 0 until count) mixBuf[k] += tmp[k] * g }
                if (musicOn) for (k in 0 until count) mixBuf[k] += drumSample()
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
                    // Enveloppe : attaque franche, fin adoucie pour ne pas claquer.
                    v += x * part.vol * (if (u > .7f) (1f - u) / .3f else 1f)
                }
                mixBuf[k] += v
                t += dt
                if (!live) { t = 99f; break }
            }
            fxT[id] = t
        }
    }

    private fun drumSample(): Float {
        if (drum == 0) return 0f
        val dt = 1f / rate
        drumT += dt
        return when (drum) {
            1 -> { val e = 1f - drumT / .11f; if (e <= 0f) { drum = 0; 0f } else { drumPhase += (48f + 130f * e * e) * dt; sin(drumPhase * 2f * PI.toFloat()) * e * .3f } }
            2 -> { val e = 1f - drumT / .13f; if (e <= 0f) { drum = 0; 0f } else { noiseT += 9000f * dt; if (noiseT >= 1f) { noiseT -= 1f; noiseHold = noise() }; noiseHold * e * e * .17f } }
            else -> { val e = 1f - drumT / .035f; if (e <= 0f) { drum = 0; 0f } else noise() * e * .07f }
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
        private val NAMES = mapOf('c' to 0, 'd' to 2, 'e' to 4, 'f' to 5, 'g' to 7, 'a' to 9, 'b' to 11)

        /** Numéro MIDI d'une note écrite `c4`, `f#3`, `bb4`. */
        fun note(name: String): Int {
            var semi = NAMES.getValue(name[0]); var i = 1
            if (name[i] == '#') { semi++; i++ } else if (name[i] == 'b') { semi--; i++ }
            return 12 * (name.substring(i).toInt() + 1) + semi
        }

        private const val CHUNK = 256
        /** Niveau de chaque voix SCC dans le mélange : mélodie, arpèges, basse. */
        private val GAIN = floatArrayOf(.3f, .15f, .42f)

        private val ARP = intArrayOf(0, 2, 3, 2, 1, 2, 3, 2)
        // Basse, en demi-tons au-dessus de la fondamentale ; -1 tenir, -2 couper.
        private val BASS = arrayOf(
            intArrayOf(0, -1, -2, 0, 12, -1, -2, 0, 0, -1, -2, 0, 12, -1, 7, -1),
            intArrayOf(0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 12, 7, 12),
            intArrayOf(0, -1, -1, -1, -1, -1, 7, -1, 0, -1, -1, -1, -1, -1, 12, -1),
            intArrayOf(0, -1, 0, -2, 0, -1, 0, -2, 7, -1, 7, -2, 0, -1, 12, -2)
        )
        private val DRUMS = arrayOf(
            "k.h.s.h.k.khs.h.", "khkhshkhkhkhshss", "k...h...s...h...", "k.hhs.hhkkh.s.hs"
        )

        private fun bars(vararg b: String) = b.toList()

        /** 0 titre, 1-3 missions, 4 boss, 5 victoire, 6 échec. */
        private val SONGS = listOf(
            Song(112, true, "Am F C G Am F Dm E", bars(
                "e5 - - - c5 - - - a4 - - - c5 - e5 -", "f5 - - - c5 - - - a4 - - - c5 - - -",
                "g5 - - - e5 - - - c5 - - - e5 - g5 -", "d5 - - - b4 - - - g4 - - - b4 - - -",
                "a5 - - - e5 - - - c5 - - - e5 - a5 -", "c6 - - - a5 - - - f5 - - - a5 - - -",
                "a5 - - - f5 - - - d5 - - - f5 - a5 -", "g#5 - - - e5 - - - b4 - - - e5 - - -"), 2, 2, intArrayOf(80, 46, 38)),
            Song(150, true, "Am F C G Am F G E", bars(
                "a4 - c5 - e5 - - d5 c5 - a4 - c5 - - -", "a4 - c5 - f5 - - e5 c5 - a4 - c5 - - -",
                "g4 - c5 - e5 - - d5 e5 - g5 - e5 - - -", "d5 - - b4 g4 - b4 - d5 - - - b4 - - -",
                "e5 - - e5 d5 - c5 - a4 - c5 - e5 - a5 -", "a5 - - g5 f5 - - e5 f5 - a5 - c6 - - -",
                "b5 - - a5 g5 - - d5 g5 - b5 - d6 - - -", "e6 - - d6 b5 - g#5 - e5 - g#5 - b5 - e6 -"), 0, 0, intArrayOf(81, 6, 38)),
            Song(138, true, "Dm Bb F C Dm Bb Gm A", bars(
                "d5 - - - f5 - a5 - - - g5 - f5 - e5 -", "d5 - - - f5 - bb5 - - - a5 - f5 - d5 -",
                "c5 - - - f5 - a5 - - - c6 - a5 - f5 -", "e5 - - - g5 - c6 - - - bb5 - g5 - e5 -",
                "f5 - a5 - d6 - - - c6 - a5 - f5 - a5 -", "bb5 - - - a5 - f5 - d5 - f5 - bb5 - - -",
                "g5 - - - bb5 - d6 - - - bb5 - g5 - - -", "a5 - - - c#6 - e6 - - - c#6 - a5 - - -"), 3, 0, intArrayOf(80, 11, 38)),
            Song(160, true, "Em C D B Em C Am B", bars(
                "e5 - g5 - b5 - - a5 g5 - e5 - g5 - b5 -", "e5 - g5 - c6 - - b5 g5 - e5 - g5 - - -",
                "f#5 - a5 - d6 - - c6 a5 - f#5 - a5 - d6 -", "f#5 - - b5 d#6 - - - b5 - f#5 - d#5 - - -",
                "e6 - - d6 b5 - g5 - e5 - g5 - b5 - e6 -", "g6 - - e6 c6 - - g5 c6 - e6 - g6 - - -",
                "a5 - c6 - e6 - - c6 a5 - e5 - a5 - c6 -", "b5 - - - d#6 - f#6 - - - d#6 - b5 - - -"), 1, 3, intArrayOf(81, 6, 39)),
            Song(176, true, "Em Em F F Em Em G B", bars(
                "e5 e5 . e5 g5 . e5 . b5 . a5 . g5 . e5 .", "e5 e5 . e5 g5 . b5 . e6 - - . b5 . g5 .",
                "f5 f5 . f5 a5 . f5 . c6 . b5 . a5 . f5 .", "f5 f5 . f5 a5 . c6 . f6 - - . c6 . a5 .",
                "e5 . e6 . d6 . b5 . g5 . b5 . e6 . g6 .", "e6 - d6 - b5 - g5 - e5 - g5 - b5 - e6 -",
                "g5 . b5 . d6 . g6 . d6 . b5 . g5 . d5 .", "f#5 . b5 . d#6 . f#6 - - . d#6 . b5 . f#5 ."), 1, 1, intArrayOf(62, 6, 38)),
            Song(140, false, "C F G C", bars(
                "c5 . c5 c5 e5 - g5 - c6 - - - g5 - c6 -", "a5 - - - f5 - a5 - c6 - - - a5 - - -",
                "b5 - - - g5 - b5 - d6 - - - b5 - d6 -", "e6 - - - - - - - c6 - - - - - . ."), 2, 2, intArrayOf(56, 46, 38)),
            Song(100, false, "Am E", bars(
                "e5 - - - c5 - - - a4 - - - e4 - - -", "g#4 - - - e4 - - - b3 - - - - - . ."), 2, 2, intArrayOf(80, 46, 38)),
            // 7 : la tempête, rapide et tendue.
            Song(168, true, "Dm C Bb A Dm C Bb A", bars(
                "d5 - f5 - a5 - d6 - c6 - a5 - f5 - a5 -", "c5 - e5 - g5 - c6 - bb5 - g5 - e5 - g5 -",
                "bb4 - d5 - f5 - bb5 - a5 - f5 - d5 - f5 -", "a4 - c#5 - e5 - a5 - g5 - e5 - c#5 - e5 -",
                "d6 - - c6 a5 - - g5 f5 - a5 - d6 - f6 -", "e6 - - d6 c6 - - g5 e5 - g5 - c6 - e6 -",
                "f6 - - e6 d6 - - bb5 f5 - bb5 - d6 - f6 -", "e6 - c#6 - a5 - e5 - a5 - c#6 - e6 - a6 -"), 1, 1, intArrayOf(81, 6, 38)),
            // 8 : la ruche, qui bourdonne en mineur.
            Song(132, true, "Gm Eb F D Gm Eb Cm D", bars(
                "g4 - bb4 - d5 - g5 - - - f5 - d5 - bb4 -", "eb5 - - - g5 - bb5 - - - g5 - eb5 - - -",
                "f5 - a5 - c6 - - - a5 - f5 - c5 - - -", "d5 - f#5 - a5 - - - d6 - - - a5 - f#5 -",
                "g5 . g5 . bb5 . d6 - - - c6 - bb5 - a5 -", "bb5 - - g5 eb5 - g5 - bb5 - eb6 - - - - -",
                "c6 - - bb5 g5 - eb5 - c5 - eb5 - g5 - c6 -", "d6 - - - a5 - f#5 - d5 - f#5 - a5 - d6 -"), 3, 3, intArrayOf(80, 11, 38))
        )

        private fun p(at: Float, wave: Int, f0: Float, f1: Float, dur: Float, vol: Float, duty: Float = .5f) = Part(at, wave, f0, f1, dur, vol, duty)

        /** Dans l'ordre de [Sfx]. */
        private val FX: Array<Array<Part>> = arrayOf(
            /* SHOT */ arrayOf(p(0f, 0, 1150f, 520f, .045f, .045f, .25f)),
            /* HIT */ arrayOf(p(0f, 2, 6000f, 3000f, .03f, .06f)),
            /* BOOM_S */ arrayOf(p(0f, 2, 2400f, 400f, .17f, .2f)),
            /* BOOM_M */ arrayOf(p(0f, 2, 1500f, 160f, .32f, .27f), p(0f, 1, 130f, 45f, .25f, .22f)),
            /* BOOM_L */ arrayOf(p(0f, 2, 1000f, 70f, .75f, .34f), p(0f, 1, 100f, 30f, .6f, .3f), p(.1f, 2, 500f, 60f, .5f, .2f)),
            /* PICK */ arrayOf(p(0f, 0, 660f, 660f, .06f, .14f), p(.06f, 0, 990f, 990f, .09f, .14f)),
            /* POWER */ arrayOf(p(0f, 0, 523f, 523f, .055f, .15f), p(.055f, 0, 659f, 659f, .055f, .15f), p(.11f, 0, 784f, 784f, .055f, .15f), p(.165f, 0, 1047f, 1047f, .14f, .15f)),
            /* MEDAL */ arrayOf(p(0f, 0, 1319f, 1319f, .03f, .07f, .25f), p(.03f, 0, 1760f, 1760f, .05f, .07f, .25f)),
            /* GRAZE */ arrayOf(p(0f, 0, 2600f, 3200f, .018f, .04f, .125f)),
            /* BOMB */ arrayOf(p(0f, 2, 300f, 5000f, .35f, .3f), p(.3f, 2, 4000f, 90f, .8f, .3f), p(0f, 1, 420f, 36f, 1f, .32f)),
            /* DIE */ arrayOf(p(0f, 0, 640f, 55f, .6f, .22f), p(0f, 2, 1800f, 120f, .5f, .26f)),
            /* WARN */ arrayOf(p(0f, 0, 440f, 440f, .16f, .16f), p(.2f, 0, 349f, 349f, .16f, .16f), p(.4f, 0, 440f, 440f, .16f, .16f), p(.6f, 0, 349f, 349f, .16f, .16f), p(.8f, 0, 440f, 440f, .16f, .16f), p(1f, 0, 349f, 349f, .3f, .16f)),
            /* BEAM */ arrayOf(p(0f, 0, 1900f, 1100f, .42f, .14f, .125f), p(0f, 2, 5000f, 2500f, .42f, .08f)),
            /* UI */ arrayOf(p(0f, 0, 880f, 880f, .04f, .12f)),
            /* START */ arrayOf(p(0f, 0, 392f, 392f, .06f, .15f), p(.06f, 0, 523f, 523f, .06f, .15f), p(.12f, 0, 659f, 659f, .06f, .15f), p(.18f, 0, 784f, 784f, .06f, .15f), p(.24f, 0, 1047f, 1047f, .2f, .15f)),
            /* CLEAR */ arrayOf(p(0f, 0, 784f, 784f, .08f, .13f), p(.08f, 0, 1047f, 1047f, .2f, .13f)),
            /* FAIL */ arrayOf(p(0f, 0, 330f, 110f, .7f, .16f)),
            /* EXTEND */ arrayOf(p(0f, 0, 1047f, 1047f, .07f, .15f), p(.07f, 0, 1319f, 1319f, .07f, .15f), p(.14f, 0, 1568f, 1568f, .07f, .15f), p(.21f, 0, 2093f, 2093f, .2f, .15f)),
            /* CANCEL */ arrayOf(p(0f, 0, 1500f, 2800f, .3f, .1f, .25f), p(0f, 2, 8000f, 9000f, .25f, .07f)),
            /* BACK */ arrayOf(p(0f, 0, 440f, 440f, .04f, .12f)),
            // Un rayon se charge : une montée qui dit « attention » avant le coup.
            /* CHARGE */ arrayOf(p(0f, 0, 260f, 1250f, .55f, .085f, .25f), p(0f, 1, 130f, 620f, .55f, .1f)),
            /* ZAP */ arrayOf(p(0f, 2, 7000f, 3200f, .05f, .045f), p(0f, 0, 1900f, 900f, .04f, .025f, .125f)),
            /* SQUAD */ arrayOf(p(0f, 0, 784f, 784f, .05f, .12f), p(.05f, 0, 988f, 988f, .05f, .12f), p(.1f, 0, 1175f, 1175f, .05f, .12f), p(.15f, 0, 1568f, 1568f, .16f, .12f)),
            /* NOVA */ arrayOf(p(0f, 2, 3200f, 300f, .2f, .12f), p(0f, 1, 300f, 80f, .18f, .13f)),
            /* TINK */ arrayOf(p(0f, 0, 2400f, 2300f, .03f, .05f, .125f))
        )

        init { require(FX.size == Sfx.entries.size) }
    }
}
