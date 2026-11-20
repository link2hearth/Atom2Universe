package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.studio.dsp.GxSynth
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Le son de Particules, sur le modèle de Space Fight et de Survivor : la musique passe par le
 * moteur SCC du Studio ([GxSynth]) — mélodie, arpèges, basse — et la batterie comme les
 * bruitages sont calculés ici. Aucun fichier son : l'hôte ne fait que vider [render].
 */
class PaChip(private val rate: Int = 48000) {
    @Volatile var soundOn = true
    @Volatile var musicOn = true
    @Volatile private var wantedTrack = -1
    private val pending = BooleanArray(PaSfx.entries.size)

    fun sfx(s: PaSfx) { pending[s.ordinal] = true }
    fun music(track: Int) { wantedTrack = track }

    /** Un morceau : un accord et une mesure de mélodie (16 doubles croches) par mesure. */
    private class Song(val bpm: Int, val loop: Boolean, chords: String, lead: List<String>, val bassStyle: Int, val drumStyle: Int, val programs: IntArray) {
        val chords: List<String> = chords.split(' ')
        val lead: List<List<String>> = lead.map { bar -> bar.trim().split(Regex("\\s+")).also { require(it.size == 16) { "Mesure de ${it.size} pas : $bar" } } }
        val bars: Int get() = this.chords.size
    }

    private var song: Song? = null
    private var track = -1
    private var stepLeft = 0
    private var stepIndex = 0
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
        when (val tok = s.lead[bar % s.lead.size][pos]) {
            "-" -> Unit
            "." -> play(0, -1, 0f)
            else -> play(0, note(tok), 1f)
        }
        play(1, root + 12 + triad[ARP[pos % ARP.size]], .8f)
        val b = BASS[s.bassStyle][pos]
        if (b >= 0) play(2, root - 12 + b, 1f) else if (b == -2) play(2, -1, 0f)
        val d = DRUMS[s.drumStyle][pos]
        if (d != '.') { drum = when (d) { 'k' -> 1; 's' -> 2; else -> 3 }; drumT = 0f; drumPhase = 0f }
        stepIndex++
    }

    /** Un morceau de bruitage : une onde ([wave] 0 carrée, 1 triangle, 2 bruit) qui glisse de [f0] à [f1]. */
    private class Part(val at: Float, val wave: Int, val f0: Float, val f1: Float, val dur: Float, val vol: Float, val duty: Float = .5f)

    private val fxT = FloatArray(PaSfx.entries.size) { 99f }
    private val fxPhase = Array(PaSfx.entries.size) { FloatArray(6) }
    private val fxHold = Array(PaSfx.entries.size) { FloatArray(6) }

    fun render(out: ShortArray, n: Int) {
        if (wantedTrack != track) startTrack(wantedTrack)
        for (i in pending.indices) if (pending[i]) { pending[i] = false; if (soundOn) { fxT[i] = 0f; fxPhase[i].fill(0f) } }
        var done = 0
        while (done < n) {
            val s = song
            if (s != null && stepLeft <= 0) { stepMusic(s); stepLeft = rate * 15 / s.bpm }
            val count = minOf(n - done, CHUNK, if (song != null) stepLeft else CHUNK)
            mixBuf.fill(0f, 0, count)
            if (song != null) {
                stepLeft -= count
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
        private val GAIN = floatArrayOf(.3f, .15f, .42f)
        private val ARP = intArrayOf(0, 2, 3, 2, 1, 2, 3, 2)
        // Basse, en demi-tons au-dessus de la fondamentale ; -1 tenir, -2 couper.
        private val BASS = arrayOf(
            intArrayOf(0, -1, -2, 0, 12, -1, -2, 0, 0, -1, -2, 0, 12, -1, 7, -1),
            intArrayOf(0, -1, -1, -1, -1, -1, 7, -1, 0, -1, -1, -1, -1, -1, 12, -1)
        )
        private val DRUMS = arrayOf("k.h.s.h.k.khs.h.", "k...h...s...h...")

        private fun bars(vararg b: String) = b.toList()

        /** 0 accueil, 1 monde carré, 2 niveau fini, 3 partie perdue. */
        private val SONGS = listOf(
            Song(96, true, "Am F C G Am F Dm E", bars(
                "a4 - - - c5 - - - e5 - - - c5 - - -", "a4 - - - c5 - - - f5 - - - c5 - - -",
                "g4 - - - c5 - - - e5 - - - g5 - - -", "g4 - - - b4 - - - d5 - - - b4 - - -",
                "a4 - - - e5 - - - a5 - - - e5 - c5 -", "f4 - - - c5 - - - f5 - - - a5 - - -",
                "d5 - - - f5 - - - a5 - - - f5 - d5 -", "e5 - - - g#5 - - - b5 - - - - - - -"), 1, 1, intArrayOf(80, 46, 38)),
            Song(138, true, "C Am F G C Am Dm G", bars(
                "c5 - e5 - g5 - e5 - c6 - - g5 e5 - g5 -", "a4 - c5 - e5 - c5 - a5 - - e5 c5 - e5 -",
                "f4 - a4 - c5 - a4 - f5 - - c5 a4 - c5 -", "g4 - b4 - d5 - b4 - g5 - - d5 b4 - d5 -",
                "e5 - - g5 c6 - - e6 d6 - c6 - g5 - e5 -", "e5 - - a5 c6 - - e6 d6 - c6 - a5 - e5 -",
                "f5 - - a5 d6 - - f6 e6 - d6 - a5 - f5 -", "g5 - b5 - d6 - g6 - - - d6 - b5 - g5 -"), 0, 0, intArrayOf(81, 6, 38)),
            Song(140, false, "F G C C", bars(
                "f5 . a5 . c6 - a5 - c6 - - - f6 - - -", "g5 . b5 . d6 - b5 - d6 - - - g6 - - -",
                "c6 . e6 . g6 - e6 - g6 - - - c7 - - -", "c7 - - - - - - - g6 - - - c6 - . ."), 1, 1, intArrayOf(56, 46, 38)),
            Song(96, false, "Dm A", bars(
                "f5 - - - d5 - - - a4 - - - f4 - - -", "e4 - - - c#4 - - - a3 - - - - - . ."), 1, 1, intArrayOf(80, 46, 38))
        )

        private fun p(at: Float, wave: Int, f0: Float, f1: Float, dur: Float, vol: Float, duty: Float = .5f) = Part(at, wave, f0, f1, dur, vol, duty)

        /** Dans l'ordre de [PaSfx]. */
        private val FX: Array<Array<Part>> = arrayOf(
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
            /* SHOT */ arrayOf(p(0f, 0, 1900f, 600f, .05f, .045f, .25f))
        )

        init { require(FX.size == PaSfx.entries.size) }
    }
}
