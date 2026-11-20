package com.Atom2Universe.app.games.pixel

import kotlin.math.pow
import kotlin.math.tanh

/** Les petits outils de son communs aux puces des jeux en pixel art. */
object PxSound {
    /** Une onde triangle en 16 marches, comme sur les vieilles consoles ; [p] en tours. */
    fun tri(p: Float): Float {
        val x = p % 1f
        val v = if (x < .5f) x * 4f - 1f else 3f - x * 4f
        return (v * 7.5f).toInt() / 7.5f
    }

    /** Un échantillon du mélange vers 16 bits. Limiteur doux : au-delà de 70 %, la crête s'arrondit au lieu de s'écraser. */
    fun pcm(x: Float): Short {
        val a = if (x < 0f) -x else x
        val y = if (a < .7f) a else .7f + .3f * tanh((a - .7f) / .3f)
        return ((if (x < 0f) -y else y) * 30000f).toInt().toShort()
    }
}

/** Le bruit des vieilles consoles : un registre à décalage de 15 bits, +1 ou -1 à chaque appel. */
class PxNoise {
    private var lfsr = 0x4a3f

    fun next(): Float {
        val bit = (lfsr xor (lfsr shr 1)) and 1
        lfsr = (lfsr shr 1) or (bit shl 14)
        return if (lfsr and 1 == 0) 1f else -1f
    }
}

/**
 * Les bruitages d'un jeu, calculés en ondes carrées, triangles et bruit. Chaque bruitage est une
 * suite de [Part] ; le jeu en demande un avec [trigger] (depuis n'importe quel fil), la puce les
 * lance avec [start] puis les ajoute à son mélange avec [mix].
 */
class PxSfx(private val rate: Int, private val sounds: Array<Array<Part>>, private val noise: PxNoise) {

    /** Un morceau de bruitage : une onde ([wave] 0 carrée, 1 triangle, 2 bruit) qui glisse de [f0] à [f1]. */
    class Part(val at: Float, val wave: Int, val f0: Float, val f1: Float, val dur: Float, val vol: Float, val duty: Float = .5f)

    private val pending = BooleanArray(sounds.size)
    private val time = FloatArray(sounds.size) { IDLE }
    private val phase = Array(sounds.size) { FloatArray(sounds[it].size) }
    private val hold = Array(sounds.size) { FloatArray(sounds[it].size) }

    fun trigger(id: Int) { pending[id] = true }

    /** Lance les bruitages demandés depuis le dernier bloc ; son coupé, la demande est oubliée. */
    fun start(soundOn: Boolean) {
        for (i in pending.indices) if (pending[i]) { pending[i] = false; if (soundOn) { time[i] = 0f; phase[i].fill(0f) } }
    }

    fun mix(out: FloatArray, count: Int) {
        val dt = 1f / rate
        for (id in time.indices) {
            if (time[id] > 4f) continue
            val parts = sounds[id]; val ph = phase[id]; val hd = hold[id]
            var t = time[id]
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
                        1 -> PxSound.tri(ph[p])
                        else -> { if (ph[p] >= 1f) { ph[p] -= 1f; hd[p] = noise.next() }; hd[p] }
                    }
                    // Enveloppe : attaque franche, fin adoucie pour ne pas claquer.
                    v += x * part.vol * (if (u > .7f) (1f - u) / .3f else 1f)
                }
                out[k] += v
                t += dt
                if (!live) { t = IDLE; break }
            }
            time[id] = t
        }
    }

    private companion object { const val IDLE = 99f }
}
