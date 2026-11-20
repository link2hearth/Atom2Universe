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
    private val ICON_SHIELD = arrayOf("##########", "#........#", ".#......#.", "..#....#..", "...####...")
    private val ICON_LASER = arrayOf("#........#", "#........#", "#........#", "..........", ".########.")
    private val ICON_BOMB = arrayOf(".#.#.", "..#..", "#####", "..#..", ".#.#.")
    private val CRACK = arrayOf("#........", ".#...#...", "..#.#.#..", "...#...#.", "........#")

    /** Peint une pièce dans une image de [w] × [h] pixels, le terrain commençant en ([ox], [oy]). */
    fun paint(buf: IntArray, w: Int, h: Int, p: PaPiece, ox: Int = 0, oy: Int = 0) {
        val sh = p.shape
        val ramp = RAMP[p.tint]
        val hot = p.type == PaCode.HARD && p.hp == 1
        val x0 = max(-ox, floor(sh.minX).toInt()); val x1 = min(w - 1 - ox, ceil(sh.maxX).toInt())
        val y0 = max(-oy, floor(sh.minY).toInt()); val y1 = min(h - 1 - oy, ceil(sh.maxY).toInt())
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
                // Bombe : un corps noir, cerclé de rouge.
                PaCode.B_BOMB -> c = if (d < 1f) SfPal.BLACK else if (d < 2.5f) SfPal.RED else if (lit > .3f && d < 4.5f) ramp[2] else ramp[0]
                // Eau : des vaguelettes claires.
                PaCode.B_WATER -> if (d >= 2f && y % 4 == 1 && (x + y) % 8 < 4) c = ramp[3]
                // Bulle : un cœur clair et un reflet, comme du verre soufflé.
                PaCode.B_BUBBLE -> if (d >= 2f && d < 3.6f && lit > .5f) c = SfPal.WHITE else if (d >= 5f) c = ramp[3]
                // Cristal : des facettes blanches en biais.
                PaCode.B_CRYSTAL -> if (d >= 2f) c = when ((x + y) % 6) { 0, 1 -> SfPal.WHITE; 2 -> SfPal.CYAN; else -> ramp[2] }
                // Roc : une pierre mouchetée, fendue.
                PaCode.B_ROCK -> if (d >= 2f) c = if ((x * 7 + y * 3) % 5 == 0) ramp[0] else if ((x * 3 + y * 5) % 7 == 0) ramp[3] else ramp[1]
            }
            buf[(y + oy) * w + x + ox] = c
        }
        val cx = ((sh.minX + sh.maxX) / 2f).toInt(); val cy = ((sh.minY + sh.maxY) / 2f).toInt()
        when {
            p.type == PaCode.MULTI -> stencil(buf, w, h, sh, ICON_MULTI, cx, cy, ramp[0], ox, oy)
            p.type == PaCode.WIDE -> stencil(buf, w, h, sh, ICON_WIDE, cx, cy, ramp[0], ox, oy)
            p.type == PaCode.B_SHIELD -> stencil(buf, w, h, sh, ICON_SHIELD, cx, cy, ramp[0], ox, oy)
            p.type == PaCode.B_LASER -> stencil(buf, w, h, sh, ICON_LASER, cx, cy, ramp[0], ox, oy)
            p.type == PaCode.B_BOMB -> stencil(buf, w, h, sh, ICON_BOMB, cx, cy, SfPal.YELLOW, ox, oy)
            hot -> stencil(buf, w, h, sh, CRACK, cx, cy, ramp[0], ox, oy)
        }
    }

    private fun stencil(buf: IntArray, w: Int, h: Int, sh: PaShape, rows: Array<String>, cx: Int, cy: Int, color: Int, ox: Int, oy: Int) {
        val x0 = cx - rows[0].length / 2; val y0 = cy - rows.size / 2
        for ((r, row) in rows.withIndex()) for ((k, ch) in row.withIndex()) {
            if (ch != '#') continue
            val x = x0 + k; val y = y0 + r
            if (x + ox < 0 || x + ox >= w || y + oy < 0 || y + oy >= h || sh.depth(x + .5f, y + .5f) < 2f) continue
            buf[(y + oy) * w + x + ox] = color
        }
    }

    /**
     * Le fond du terrain (ou d'un menu, à la taille voulue), très sombre pour laisser la matière
     * briller. Monde carré : un carrelage ; monde rond : des bulles serrées ; monde à facettes :
     * des triangles.
     */
    fun backdrop(world: Int, w: Int = Pa.FW, h: Int = Pa.FH): IntArray = when (world) {
        2 -> bubbles(w, h)
        3 -> facets(w, h)
        else -> tiles(w, h)
    }

    /** Des bulles rangées en quinconce. */
    private fun bubbles(w: Int, h: Int): IntArray {
        val out = IntArray(w * h)
        val step = 30; val rowH = 26
        for (y in 0 until h) for (x in 0 until w) {
            // La bulle la plus proche est dans cette rangée ou dans la suivante.
            var best = 1e9f; var bestRow = 0; var bestCol = 0; var bx = 0f; var by = 0f
            val r0 = y / rowH
            for (row in r0..r0 + 1) {
                val shift = if (row and 1 == 0) 0 else step / 2
                val col = Math.floorDiv(x - shift + step / 2, step)
                val cx = (col * step + shift).toFloat(); val cy = (row * rowH).toFloat()
                val d = (x - cx) * (x - cx) + (y - cy) * (y - cy)
                if (d < best) { best = d; bestRow = row; bestCol = col; bx = cx; by = cy }
            }
            out[y * w + x] = when {
                best >= 13f * 13f -> SfPal.BLACK
                x - bx in -6f..-4f && y - by in -6f..-4f -> SfPal.NAVY
                best >= 11f * 11f -> DEEP_C
                Math.floorMod(bestRow + bestCol * 2, 3) == 0 -> DEEP_B
                else -> DEEP_A
            }
        }
        return out
    }

    /** Des triangles, pointe en haut et pointe en bas, en trois tons. */
    private fun facets(w: Int, h: Int): IntArray {
        val out = IntArray(w * h)
        val size = 24
        for (y in 0 until h) for (x in 0 until w) {
            // Deux familles de lignes en biais (deux pixels de haut pour un de large) et une à plat.
            val a = 2 * x - y; val b = 2 * x + y
            val edge = y % size == 0 || Math.floorMod(a, 2 * size) < 2 || Math.floorMod(b, 2 * size) < 2
            out[y * w + x] = if (edge) SfPal.BLACK else when (Math.floorMod(Math.floorDiv(a, 2 * size) + Math.floorDiv(b, 2 * size) * 2 + y / size, 3)) {
                0 -> DEEP_A
                1 -> DEEP_B
                else -> DEEP_C
            }
        }
        return out
    }

    /** Le carrelage du monde carré, à la taille voulue. */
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
    private const val DEEP_C = 0xFF1A1A2C.toInt()

    /** Les couleurs du plasma, du plus chaud (jeune) au plus froid (mourant). */
    val PLASMA = intArrayOf(SfPal.VIOLET, SfPal.PINK, SfPal.CYAN, SfPal.YELLOW, SfPal.CREAM, SfPal.WHITE, SfPal.WHITE)
}
