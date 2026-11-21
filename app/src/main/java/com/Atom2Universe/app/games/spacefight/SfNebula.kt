package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import java.util.zip.Inflater

/**
 * Une nébuleuse peinte (pack « Seamless Space Backgrounds » de Screaming Brain Studios, CC0), transcrite par
 * `tools/spacefight/convertir_nebuleuses.py`. Chaque pixel ne garde qu'une matière (0 le voile, 1 l'accent,
 * 2 les étoiles) et un niveau de 0 à 15, jamais de couleur : les couleurs viennent d'un dégradé de la palette
 * par matière, qu'on change à tout moment, en fondu tramé si on veut, sans jamais sortir de la palette.
 */
class SfNebula private constructor(val w: Int, val h: Int, private val px: ByteArray) {
    /** La couleur de chaque (matière × 16 + niveau), pour chacune des 16 cases de la trame. */
    private val lut = IntArray(VALUES * 16)
    private val from = IntArray(VALUES * 16)
    private val to = IntArray(VALUES * 16)
    private var fade = 1f
    private var fadeSpeed = 1f

    /** Une autre nébuleuse sur la même image, avec ses propres couleurs. */
    fun fresh() = SfNebula(w, h, px)

    /**
     * Les dégradés, en lettres de [PxPal] du plus sombre au plus clair : [veil] pour le voile, [accent] pour
     * l'accent, [stars] pour les étoiles. Avec [seconds], les nouvelles couleurs gagnent case de trame par case.
     */
    fun colors(veil: String, accent: String, stars: String = STARS, seconds: Float = 0f) {
        System.arraycopy(lut, 0, from, 0, lut.size)
        val ramps = arrayOf(veil, accent, stars)
        for (v in 0 until VALUES) {
            val ramp = ramps[v / 16]
            val f = (v % 16) / 15f * (ramp.length - 1)
            val i = f.toInt()
            for (b in 0 until 16) to[v * 16 + b] = PxPal.of(ramp[if (f - i > (BAYER[b] + .5f) / 16f) i + 1 else i])
        }
        if (seconds <= 0f) { System.arraycopy(to, 0, lut, 0, lut.size); fade = 1f } else { fade = 0f; fadeSpeed = 1f / seconds }
    }

    fun update(dt: Float) {
        if (fade >= 1f) return
        fade = minOf(1f, fade + dt * fadeSpeed)
        for (b in 0 until 16) {
            val src = if (fade > (DISSOLVE[b] + .5f) / 16f) to else from
            for (v in 0 until VALUES) lut[v * 16 + b] = src[v * 16 + b]
        }
    }

    /** Recopie l'image sur l'écran, [top] étant sa ligne qui s'affiche tout en haut. La trame suit l'image. */
    fun draw(s: PxScreen, top: Int) {
        val buf = s.buf; val lut = lut; val px = px; val w = w
        for (y in 0 until s.h) {
            val row = (top + y) % h
            val src = row * w; val dst = y * w
            val cell = (row and 3) shl 2
            for (x in 0 until w) buf[dst + x] = lut[((px[src + x].toInt() and 0xff) shl 4) + cell + (x and 3)]
        }
    }

    companion object {
        private const val VALUES = 48
        const val STARS = "2345"
        private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
        /** L'ordre du fondu : la même trame couchée, pour ne pas suivre celle des dégradés. */
        private val DISSOLVE = IntArray(16) { BAYER[(it and 3) * 4 + (it shr 2)] }

        /** Lit une nébuleuse écrite par le script (compressée) ; null si la donnée est abîmée. */
        fun read(data: ByteArray): SfNebula? = try {
            val inf = Inflater().apply { setInput(data) }
            val head = ByteArray(4)
            if (inf.inflate(head) != 4) null else {
                val w = (head[0].toInt() and 0xff shl 8) or (head[1].toInt() and 0xff)
                val h = (head[2].toInt() and 0xff shl 8) or (head[3].toInt() and 0xff)
                val px = ByteArray(w * h)
                var n = 0
                while (n < px.size && !inf.finished()) { val k = inf.inflate(px, n, px.size - n); if (k == 0 && inf.needsInput()) break; n += k }
                inf.end()
                if (n != px.size || px.any { (it.toInt() and 0xff) >= VALUES }) null else SfNebula(w, h, px)
            }
        } catch (_: Exception) { null }
    }
}
