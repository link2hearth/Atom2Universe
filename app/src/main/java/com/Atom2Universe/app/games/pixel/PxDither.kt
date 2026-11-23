package com.Atom2Universe.app.games.pixel

/**
 * Ramène des couleurs à une palette réduite en les tramant : une couleur qui tombe entre deux couleurs de la palette
 * prend l'une ou l'autre selon un motif ordonné 4 × 4, dans la proportion de sa place entre elles. Un dégradé (le ciel
 * du soir, assombri) devient un fondu tramé au lieu d'une marche nette, et les ombres d'un décor ne se fondent plus
 * toutes dans la même couleur. Une couleur de la palette reste telle quelle ; une couleur qu'aucune paire n'encadre
 * prend la plus proche, sans trame. Chaque couleur n'est calculée qu'une fois (puis retenue).
 *
 *     val dither = PxDither(PxColor.retroPalette)
 *     buf[i] = dither.at(couleur, x, y)
 *
 * Les distances pèsent les canaux comme [PxColor.retro] : le vert compte double, le bleu un peu plus que le rouge.
 */
class PxDither(private val palette: IntArray) {
    /** Les couleurs retenues : la couleur demandée, la plus proche, sa voisine, et la part de la voisine (sur 16). */
    private val seen = IntArray(SLOTS)
    private val near = IntArray(SLOTS)
    private val far = IntArray(SLOTS)
    private val mix = IntArray(SLOTS)

    /** [color] (opaque) ramenée à la palette, au pixel ([x], [y]) : la plus proche, ou sa voisine si le motif le veut. */
    fun at(color: Int, x: Int, y: Int): Int {
        val h = (color * -0x61c88647) ushr SHIFT
        if (seen[h] != color) solve(color, h)
        val m = mix[h]
        return if (m != 0 && ORDER[((y and 3) shl 2) or (x and 3)] < m) far[h] else near[h]
    }

    private fun solve(color: Int, h: Int) {
        val r = color shr 16 and 255; val g = color shr 8 and 255; val b = color and 255
        // La plus proche.
        var a = 0; var da = Int.MAX_VALUE
        for (k in palette.indices) {
            val p = palette[k]
            val dr = (p shr 16 and 255) - r; val dg = (p shr 8 and 255) - g; val db = (p and 255) - b
            val d = 2 * dr * dr + 4 * dg * dg + 3 * db * db
            if (d < da) { da = d; a = k }
        }
        val pa = palette[a]
        val ar = pa shr 16 and 255; val ag = pa shr 8 and 255; val ab = pa and 255
        val cr = (r - ar).toFloat(); val cg = (g - ag).toFloat(); val cb = (b - ab).toFloat()
        // Sa voisine : celle qui, mêlée à la plus proche, rend le mieux la couleur (la couleur est sur le chemin entre les deux).
        var best = -1; var bestErr = da.toFloat(); var bestT = 0f
        if (da > 0) for (k in palette.indices) {
            if (k == a) continue
            val p = palette[k]
            val vr = ((p shr 16 and 255) - ar).toFloat(); val vg = ((p shr 8 and 255) - ag).toFloat(); val vb = ((p and 255) - ab).toFloat()
            val len = 2f * vr * vr + 4f * vg * vg + 3f * vb * vb
            if (len <= 0f) continue
            val dot = 2f * vr * cr + 4f * vg * cg + 3f * vb * cb
            if (dot <= 0f) continue
            val t = minOf(1f, dot / len)
            val er = cr - t * vr; val eg = cg - t * vg; val eb = cb - t * vb
            val err = 2f * er * er + 4f * eg * eg + 3f * eb * eb
            if (err < bestErr) { bestErr = err; best = k; bestT = t }
        }
        val alpha = color and (0xFF shl 24)
        seen[h] = color
        near[h] = alpha or (pa and 0xFFFFFF)
        // Une voisine qui n'aide guère, ou une part trop petite pour faire autre chose que des points épars : pas de trame.
        val m = (bestT * 16f + .5f).toInt().coerceIn(0, 16)
        if (best < 0 || bestErr > da * HELP || m < MIN_MIX) { mix[h] = 0; far[h] = near[h] }
        else { mix[h] = m; far[h] = alpha or (palette[best] and 0xFFFFFF) }
    }

    companion object {
        private const val SHIFT = 19
        private const val SLOTS = 1 shl (32 - SHIFT)
        /** Une voisine sert si le mélange rend la couleur nettement mieux que la plus proche seule. */
        private const val HELP = .8f
        /** La plus petite part de la voisine qui se trame (sur 16). */
        private const val MIN_MIX = 2
        /** Le motif ordonné 4 × 4 (Bayer) : un pixel prend la voisine si sa case est sous la part de celle-ci. */
        private val ORDER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    }
}
