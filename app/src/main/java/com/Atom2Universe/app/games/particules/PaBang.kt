package com.Atom2Universe.app.games.particules

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

/**
 * Les sons du feu d'artifice, calculés une fois (pas de son de puce) : le souffle d'une fusée qui monte, la détonation
 * (un claquement, un coup grave, un grondement, et son écho qui revient de loin), les crépitements. Chaque son a
 * plusieurs variantes, et chaque tir est un peu plus ou moins loin : plus faible, et entendu un peu après l'éclair.
 * Les sons se calculent hors du fil audio ; tant qu'ils ne sont pas prêts, le feu d'artifice est muet.
 */
class PaBang(private val rate: Int) {
    @Volatile private var bank: Array<Array<FloatArray>>? = null
    init { Thread({ bank = build() }, "PaBang").start() }

    // Les voix qui jouent : le son, la position (négative : pas encore arrivé), le volume.
    private val voiceSound = arrayOfNulls<FloatArray>(VOICES)
    private val voicePos = IntArray(VOICES)
    private val voiceGain = FloatArray(VOICES)
    @Volatile private var wantKind = IntArray(QUEUE); @Volatile private var wantN = 0
    private val lock = Any()
    private var rng = System.nanoTime().toInt() or 1
    private fun rnd(): Float { rng = rng xor (rng shl 13); rng = rng xor (rng ushr 17); rng = rng xor (rng shl 5); return (rng ushr 8) / 16777216f }

    /** Demande un son ([LAUNCH], [BOOM], [CRACKLE]) ; il partira au prochain bloc du fil audio. */
    fun trigger(kind: Int) { synchronized(lock) { if (wantN < QUEUE) wantKind[wantN++] = kind } }

    /** Ajoute les sons en cours à out[0 until count]. */
    fun mix(out: FloatArray, count: Int) {
        val b = bank
        synchronized(lock) {
            for (q in 0 until wantN) if (b != null) start(b, wantKind[q])
            wantN = 0
        }
        for (v in 0 until VOICES) {
            val s = voiceSound[v] ?: continue
            var p = voicePos[v]; val g = voiceGain[v]
            for (k in 0 until count) {
                if (p >= 0) { if (p >= s.size) { voiceSound[v] = null; break }; out[k] += s[p] * g }
                p++
            }
            voicePos[v] = p
        }
    }

    private fun start(b: Array<Array<FloatArray>>, kind: Int) {
        var v = voiceSound.indexOfFirst { it == null }
        if (v < 0) { v = 0; for (k in 1 until VOICES) if (voicePos[k] > voicePos[v]) v = k }
        val variants = b[kind]
        voiceSound[v] = variants[(rnd() * variants.size).toInt().coerceAtMost(variants.size - 1)]
        // La distance : plus loin, plus faible et plus tard (le son voyage moins vite que la lumière).
        val far = rnd()
        voiceGain[v] = GAIN[kind] * (1f - .5f * far)
        voicePos[v] = if (kind == LAUNCH) 0 else -(far * .22f * rate).toInt()
    }

    // ═══ Fabrication ═══════════════════════════════════════════════════════════════════════

    private var seed = 0x2545F491
    private fun noise(): Float { seed = seed xor (seed shl 13); seed = seed xor (seed ushr 17); seed = seed xor (seed shl 5); return seed / 2147483648f }

    private fun build(): Array<Array<FloatArray>> = arrayOf(
        Array(2) { launch(it) },
        Array(4) { boom(it) },
        Array(2) { crackle(it) }
    )

    /** Une fusée : un souffle de bruit dont la couleur monte, sans sifflet. */
    private fun launch(v: Int): FloatArray {
        val n = (rate * (.75f + .15f * v)).toInt()
        val out = FloatArray(n)
        var lo = 0f; var bp = 0f
        for (i in 0 until n) {
            val t = i / n.toFloat()
            val f = 500f + 2200f * t * t
            val g = tan(PI * f / rate).toFloat()
            // Un filtre à deux états qui laisse passer une bande autour de f (le « fff » qui monte).
            val hp = noise() - lo - .9f * bp
            bp += g * hp; lo += g * bp
            val env = minOf(1f, t / .08f) * (1f - t) * (1f - t)
            out[i] = bp * env
        }
        return normalize(out)
    }

    /** Un bang : un claquement sec et un petit coup sourd, éteints en moins d'une demi-seconde. Pas de grondement ni d'écho. */
    private fun boom(v: Int): FloatArray {
        val n = (rate * .4f).toInt()
        val out = FloatArray(n)
        val crackTau = .012f + .006f * (v % 2); val thump = 80f + 15f * v
        var crackLp = 0f; var phase = 0.0
        val kc = 1f - exp(-2f * PI.toFloat() * (2500f + 500f * v) / rate)
        for (i in 0 until n) {
            val t = i / rate.toFloat()
            crackLp += kc * (noise() - crackLp)
            val crack = crackLp * exp(-t / crackTau) * minOf(1f, t / .001f)
            phase += 2.0 * PI * (thump * (.6f + .4f * exp(-t / .03f))) / rate
            val low = sin(phase).toFloat() * exp(-t / .05f)
            out[i] = crack + low * .6f
        }
        val fade = (rate * .05f).toInt()
        for (i in 0 until fade) out[n - 1 - i] *= i / fade.toFloat()
        return normalize(out)
    }

    /** Des crépitements : de petits claquements secs, serrés au début puis de plus en plus rares. */
    private fun crackle(v: Int): FloatArray {
        val n = (rate * 1.3f).toInt()
        val out = FloatArray(n)
        val count = 55 + 15 * v
        for (c in 0 until count) {
            val u = (noise() + 1f) / 2f
            val at = (u * u * (n - rate * .02f)).toInt()
            val len = (rate * (.002f + .004f * (noise() + 1f) / 2f)).toInt()
            val amp = .4f + .6f * (noise() + 1f) / 2f
            var prev = 0f
            for (k in 0 until len) {
                val x = noise()
                // Un passe-haut grossier : seul le « tic » sec reste.
                out[at + k] += (x - prev) * amp * (1f - k / len.toFloat())
                prev = x
            }
        }
        return normalize(out)
    }

    private fun normalize(a: FloatArray): FloatArray {
        var peak = 1e-6f
        for (x in a) { val m = if (x < 0f) -x else x; if (m > peak) peak = m }
        val k = 1f / peak
        for (i in a.indices) a[i] *= k
        return a
    }

    companion object {
        const val LAUNCH = 0; const val BOOM = 1; const val CRACKLE = 2
        private const val VOICES = 10
        private const val QUEUE = 8
        /** Les volumes : discrets, le feu d'artifice accompagne le bilan sans le couvrir. */
        private val GAIN = floatArrayOf(.05f, .12f, .1f)
    }
}
