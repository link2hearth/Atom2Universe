package com.Atom2Universe.app.games.pixel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le tramage vers une palette réduite ([PxDither]) : les couleurs de la palette restent, l'entre-deux se trame en proportion. */
class PxDitherTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    /** Combien des 16 pixels d'un carré 4 × 4 prennent [target] quand on y pose [color]. */
    private fun count(d: PxDither, color: Int, target: Int): Int {
        var n = 0
        for (y in 0 until 4) for (x in 0 until 4) if (d.at(color, x, y) == target) n++
        return n
    }

    @Test
    fun `une couleur de la palette reste telle quelle`() {
        val d = PxDither(PxColor.retroPalette)
        for (c in PxColor.retroPalette) assertEquals(16, count(d, c, c))
        val bw = PxDither(intArrayOf(black, white))
        assertEquals(16, count(bw, black, black))
        assertEquals(16, count(bw, white, white))
    }

    @Test
    fun `un gris se trame en proportion entre noir et blanc`() {
        val d = PxDither(intArrayOf(black, white))
        assertEquals(8, count(d, 0xFF808080.toInt(), white))
        val quarter = count(d, 0xFF404040.toInt(), white)
        assertTrue("un quart de blanc : $quarter", quarter in 3..5)
        // Tout près du noir, pas de points blancs épars.
        assertEquals(0, count(d, 0xFF080808.toInt(), white))
    }

    @Test
    fun `un degrade ne fait plus de marche`() {
        // Un ciel qui fonce ligne à ligne, ramené à la palette « vieille console » : chaque pas du dégradé change la part
        // de la seconde couleur, au lieu de basculer d'un coup d'une couleur à l'autre.
        val d = PxDither(PxColor.retroPalette)
        val shares = IntArray(24) { row ->
            val k = row / 23f
            val c = (0xFF shl 24) or ((0x17 + (0x4a - 0x17) * k).toInt() shl 16) or ((0x3a + (0x55 - 0x3a) * k).toInt() shl 8) or (0x6b + (0x78 - 0x6b) * k).toInt()
            count(d, c, d.at(c, 0, 0))
        }
        // Au moins quelques lignes mêlent deux couleurs.
        assertTrue(shares.joinToString(), shares.count { it in 1..15 } >= 4)
    }
}
