package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.spacefight.SfPal
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Le dessin du jeu. Rien n'est stocké en image : les pièces sont peintes d'après leur forme
 * (liseré sombre, arête claire du côté de la lumière, arête sombre de l'autre), ce qui marche
 * pour une brique droite comme pour un cristal tourné.
 */
object PaArt {
    /** Les couleurs de matière : des dégradés à quatre tons de [SfPal]. */
    val TINTS = arrayOf("red", "fire", "gold", "green", "teal", "blue", "purple", "rose", "white", "sand", "steel", "ice", "lime", "sun", "lava", "stone", "brown", "candy")
    val RAMP: Array<IntArray> = Array(TINTS.size) { i -> SfPal.RAMPS.getValue(TINTS[i]).let { r -> IntArray(4) { SfPal.of(r[it]) } } }

    /** La lumière vient d'en haut à gauche. */
    private const val LX = -.507f
    private const val LY = -.862f
    private val probe = PaHit()

    private val ICON_MULTI = arrayOf("...##...", "...##...", "........", "##....##", "##....##")
    private val ICON_WIDE = arrayOf("..#....#..", ".##....##.", "##########", ".##....##.", "..#....#..")
    private val CRACK = arrayOf("#........", ".#...#...", "..#.#.#..", "...#...#.", "........#")

    /** Peint une pièce dans une image de [w] × [h] pixels. */
    fun paint(buf: IntArray, w: Int, h: Int, p: PaPiece) {
        val sh = p.shape
        val ramp = RAMP[p.tint]
        val hot = p.type == PaCode.HARD && p.hp == 1
        val x0 = max(0, floor(sh.minX).toInt()); val x1 = min(w - 1, ceil(sh.maxX).toInt())
        val y0 = max(0, floor(sh.minY).toInt()); val y1 = min(h - 1, ceil(sh.maxY).toInt())
        for (y in y0..y1) for (x in x0..x1) {
            val d = sh.depth(x + .5f, y + .5f, probe)
            if (d < 0f) continue
            val lit = probe.nx * LX + probe.ny * LY
            var c = when {
                d < 1f -> ramp[0]
                d < 2f -> if (lit > .25f) ramp[3] else if (lit < -.25f) ramp[1] else ramp[2]
                else -> ramp[2]
            }
            when (p.type) {
                PaCode.HARD -> if (d >= 3f && d < 4f) c = ramp[1] else if (hot && d >= 4f) c = ramp[3]
                PaCode.METAL -> if (d >= 2f && (x + y) % 6 == 0) c = ramp[1]
                // Lave : un cœur sombre parcouru de veines qui luisent.
                PaCode.B_LAVA -> if (d >= 2f) c = when ((x * 3 + y * 5) % 7) { 0 -> ramp[3]; 1 -> ramp[2]; else -> ramp[1] }
                // Glace : des reflets en biais.
                PaCode.B_ICE -> if (d >= 2f && (x - y + 600) % 8 == 0) c = SfPal.WHITE
                // Acide : des bulles sombres.
                PaCode.B_ACID -> if (d >= 2f && (x * 5 + y * 3) % 11 == 0) c = ramp[0]
                // Poudre : un grain serré.
                PaCode.B_POWDER -> if (d >= 2f && (x + y) and 1 == 0) c = ramp[1]
            }
            buf[y * w + x] = c
        }
        val cx = ((sh.minX + sh.maxX) / 2f).toInt(); val cy = ((sh.minY + sh.maxY) / 2f).toInt()
        when {
            p.type == PaCode.MULTI -> stencil(buf, w, h, sh, ICON_MULTI, cx, cy, ramp[0])
            p.type == PaCode.WIDE -> stencil(buf, w, h, sh, ICON_WIDE, cx, cy, ramp[0])
            hot -> stencil(buf, w, h, sh, CRACK, cx, cy, ramp[0])
        }
    }

    private fun stencil(buf: IntArray, w: Int, h: Int, sh: PaShape, rows: Array<String>, cx: Int, cy: Int, color: Int) {
        val x0 = cx - rows[0].length / 2; val y0 = cy - rows.size / 2
        for ((r, row) in rows.withIndex()) for ((k, ch) in row.withIndex()) {
            if (ch != '#') continue
            val x = x0 + k; val y = y0 + r
            if (x < 0 || x >= w || y < 0 || y >= h || sh.depth(x + .5f, y + .5f) < 2f) continue
            buf[y * w + x] = color
        }
    }

    /** Le fond du terrain. Monde carré : un carrelage sombre, tout en angles droits. */
    fun backdrop(@Suppress("UNUSED_PARAMETER") world: Int): IntArray = tiles(Pa.FW, Pa.FH)

    /** Le même carrelage, à la taille voulue (fond des menus). */
    fun tiles(w: Int, h: Int): IntArray {
        val out = IntArray(w * h)
        val tile = 24
        for (y in 0 until h) for (x in 0 until w) {
            val tx = x % tile; val ty = y % tile
            val dark = ((x / tile) + (y / tile)) and 1 == 0
            out[y * w + x] = when {
                tx == 0 || ty == 0 -> SfPal.BLACK
                dark -> DEEP_A
                (tx in 10..13) && (ty in 10..13) -> SfPal.NAVY
                else -> DEEP_B
            }
        }
        return out
    }

    /** Deux tons très sombres, entre le noir et le bleu nuit de la palette. */
    private const val DEEP_A = 0xFF0F0F1B.toInt()
    private const val DEEP_B = 0xFF141422.toInt()

    /** Les couleurs du plasma, du plus chaud (jeune) au plus froid (mourant). */
    val PLASMA = intArrayOf(SfPal.VIOLET, SfPal.PINK, SfPal.CYAN, SfPal.YELLOW, SfPal.CREAM, SfPal.WHITE, SfPal.WHITE)
}
