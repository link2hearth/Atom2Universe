package com.Atom2Universe.app.games.coinpusher

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Gros objets posés sur le plateau, poussés comme les pièces ; tombés dans le bac, ils rapportent [value] pièces.
 * Tailles identiques aux formes physiques de coinpusher_core.h (itemShape) : les modifier ensemble.
 * [halfHeight] : demi-hauteur couché à plat (pour le poser au départ).
 */
enum class CpItemKind(val value: Int, private val baseHalfHeight: Float) {
    GOLD_BAR(50, .21f),
    CASH_ROLL(30, .34f),
    CASINO_CHIP(20, .08f),
    CAR_KEY(40, .09f),
    /** Tabouret doré fixé au sol (machine à sous) : on y pose une pile de jetons ; lui ne bouge jamais. */
    STOOL(25, .45f);

    val halfHeight get() = baseHalfHeight * SCALE

    companion object {
        /** Échelle des objets (même valeur que ITEM_SCALE dans coinpusher_core.h). */
        const val SCALE = 2f
        /** Objets qu'on pose couchés ou qu'on relâche au hasard (pas le tabouret). */
        val LOOSE = listOf(GOLD_BAR, CASH_ROLL, CASINO_CHIP, CAR_KEY)
        /** Type renvoyé par la physique pour un objet gagné : 100 + n° de sorte. */
        const val WON_TYPE_BASE = 100
        fun of(i: Int) = entries[i.coerceIn(0, entries.size - 1)]
    }
}

/** Un objet au départ du niveau. */
data class CpItem(val kind: CpItemKind, val x: Float, val y: Float, val z: Float, val yaw: Float = 0f)

/**
 * Maillages des objets : sommets (x, y, z, nx, ny, nz, r, g, b, matière), matière 0 = mat, 0,5 = plastique
 * brillant, 1 = métal (reflets).
 */
object CoinPusherItemMeshes {

    private class Mesh {
        val v = ArrayList<Float>()
        fun vert(x: Float, y: Float, z: Float, n: FloatArray, c: FloatArray) {
            v += x; v += y; v += z; v += n[0]; v += n[1]; v += n[2]; v += c[0]; v += c[1]; v += c[2]; v += c[3]
        }
        fun tri(a: FloatArray, b: FloatArray, c: FloatArray, col: FloatArray) {
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val wx = c[0] - a[0]; val wy = c[1] - a[1]; val wz = c[2] - a[2]
            var nx = uy * wz - uz * wy; var ny = uz * wx - ux * wz; var nz = ux * wy - uy * wx
            val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
            nx /= l; ny /= l; nz /= l
            val n = floatArrayOf(nx, ny, nz)
            vert(a[0], a[1], a[2], n, col); vert(b[0], b[1], b[2], n, col); vert(c[0], c[1], c[2], n, col)
        }
        /** Quadrilatère a b c d (sens antihoraire vu de l'extérieur). */
        fun quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, col: FloatArray) { tri(a, b, c, col); tri(a, c, d, col) }
        fun box(cx: Float, cy: Float, cz: Float, hx: Float, hy: Float, hz: Float, col: FloatArray) {
            fun p(x: Int, y: Int, z: Int) = floatArrayOf(cx + x * hx, cy + y * hy, cz + z * hz)
            quad(p(1, -1, -1), p(1, 1, -1), p(1, 1, 1), p(1, -1, 1), col)
            quad(p(-1, -1, 1), p(-1, 1, 1), p(-1, 1, -1), p(-1, -1, -1), col)
            quad(p(-1, 1, -1), p(-1, 1, 1), p(1, 1, 1), p(1, 1, -1), col)
            quad(p(-1, -1, 1), p(-1, -1, -1), p(1, -1, -1), p(1, -1, 1), col)
            quad(p(-1, -1, 1), p(1, -1, 1), p(1, 1, 1), p(-1, 1, 1), col)
            quad(p(1, -1, -1), p(-1, -1, -1), p(-1, 1, -1), p(1, 1, -1), col)
        }
        fun array() = v.toFloatArray()
    }

    private fun c(r: Float, g: Float, b: Float, m: Float) = floatArrayOf(r, g, b, m)

    /** Maillage à la taille du jeu (tailles de base × CpItemKind.SCALE ; les normales ne changent pas). */
    fun build(kind: CpItemKind): FloatArray {
        val v = when (kind) {
            CpItemKind.GOLD_BAR -> goldBar()
            CpItemKind.CASH_ROLL -> cashRoll()
            CpItemKind.CASINO_CHIP -> casinoChip()
            CpItemKind.CAR_KEY -> carKey()
            CpItemKind.STOOL -> stool()
        }
        for (i in v.indices step 10) { v[i] *= CpItemKind.SCALE; v[i + 1] *= CpItemKind.SCALE; v[i + 2] *= CpItemKind.SCALE }
        return v
    }

    /** Lingot : tronc de pyramide doré, dessus un peu plus clair. */
    private fun goldBar(): FloatArray {
        val m = Mesh()
        val gold = c(1f, .76f, .3f, 1f)
        val top = c(1f, .84f, .45f, 1f)
        fun b(x: Int, z: Int) = floatArrayOf(x * .85f, -.21f, z * .42f)
        fun t(x: Int, z: Int) = floatArrayOf(x * .68f, .21f, z * .28f)
        m.quad(t(-1, -1), t(-1, 1), t(1, 1), t(1, -1), top)
        m.quad(b(-1, 1), b(-1, -1), b(1, -1), b(1, 1), gold)
        m.quad(b(-1, 1), b(1, 1), t(1, 1), t(-1, 1), gold)
        m.quad(b(1, -1), b(-1, -1), t(-1, -1), t(1, -1), gold)
        m.quad(b(1, 1), b(1, -1), t(1, -1), t(1, 1), gold)
        m.quad(b(-1, -1), b(-1, 1), t(-1, 1), t(-1, -1), gold)
        return m.array()
    }

    /** Rouleau de billets verts couché le long de x, serré par une bande claire au milieu. */
    private fun cashRoll(): FloatArray {
        val m = Mesh()
        val seg = 28
        val r = .34f; val h = .62f
        val paper = c(.42f, .62f, .4f, 0f)
        val paperDark = c(.33f, .5f, .32f, 0f)
        val band = c(.93f, .86f, .66f, .2f)
        val end = c(.55f, .72f, .5f, 0f)
        val xs = floatArrayOf(-h, -.12f, .12f, h)
        for (i in 0 until seg) {
            val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
            for (k in 0 until 3) {
                val rr = if (k == 1) r + .012f else r
                val col = if (k == 1) band else if (i % 7 == 0) paperDark else paper
                val p00 = floatArrayOf(xs[k], rr * cos(a0), rr * sin(a0)); val p01 = floatArrayOf(xs[k], rr * cos(a1), rr * sin(a1))
                val p10 = floatArrayOf(xs[k + 1], rr * cos(a0), rr * sin(a0)); val p11 = floatArrayOf(xs[k + 1], rr * cos(a1), rr * sin(a1))
                m.quad(p00, p01, p11, p10, col)
            }
            // Bouts : spirale suggérée par un anneau plus foncé.
            for (s in intArrayOf(-1, 1)) {
                val x = s * h
                val ctr = floatArrayOf(x, 0f, 0f)
                val q0 = floatArrayOf(x, r * cos(a0), r * sin(a0)); val q1 = floatArrayOf(x, r * cos(a1), r * sin(a1))
                val i0 = floatArrayOf(x, r * .55f * cos(a0), r * .55f * sin(a0)); val i1 = floatArrayOf(x, r * .55f * cos(a1), r * .55f * sin(a1))
                if (s > 0) { m.quad(i0, q0, q1, i1, end); m.tri(ctr, i0, i1, paperDark) }
                else { m.quad(i1, q1, q0, i0, end); m.tri(ctr, i1, i0, paperDark) }
            }
        }
        return m.array()
    }

    /** Jeton de casino : rouge, tranche et bord du dessus en créneaux blancs, cercle blanc au centre. */
    private fun casinoChip(): FloatArray {
        val m = Mesh()
        val seg = 48
        val r = .8f; val h = .08f
        val red = c(.82f, .12f, .14f, .45f)
        val white = c(.95f, .95f, .93f, .45f)
        val rings = floatArrayOf(0f, .4f, .45f, .62f, r)
        for (i in 0 until seg) {
            val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
            val block = (i / 4) % 2 == 0
            // Tranche.
            m.quad(floatArrayOf(r * cos(a0), -h, r * sin(a0)), floatArrayOf(r * cos(a0), h, r * sin(a0)),
                floatArrayOf(r * cos(a1), h, r * sin(a1)), floatArrayOf(r * cos(a1), -h, r * sin(a1)), if (block) white else red)
            // Dessus et dessous, en anneaux.
            for (k in 0 until 4) {
                val col = when (k) { 1 -> white; 3 -> if (block) white else red; else -> red }
                for (y in floatArrayOf(h, -h)) {
                    val r0 = rings[k]; val r1 = rings[k + 1]
                    val p00 = floatArrayOf(r0 * cos(a0), y, r0 * sin(a0)); val p01 = floatArrayOf(r0 * cos(a1), y, r0 * sin(a1))
                    val p10 = floatArrayOf(r1 * cos(a0), y, r1 * sin(a0)); val p11 = floatArrayOf(r1 * cos(a1), y, r1 * sin(a1))
                    if (y > 0) m.quad(p00, p01, p11, p10, col) else m.quad(p00, p10, p11, p01, col)
                }
            }
        }
        return m.array()
    }

    /** Tabouret : colonne dorée debout (rayon 0,42, haut 0,9), anneaux plus foncés, dessus rouge. */
    private fun stool(): FloatArray {
        val m = Mesh()
        val seg = 32
        val r = .42f; val h = .45f
        val gold = c(1f, .78f, .32f, 1f)
        val dark = c(.78f, .55f, .2f, 1f)
        val cushion = c(.75f, .1f, .14f, .5f)
        val ys = floatArrayOf(-h, -h + .07f, h - .07f, h)
        for (i in 0 until seg) {
            val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
            for (k in 0 until 3) {
                val col = if (k == 1) gold else dark
                val p00 = floatArrayOf(r * cos(a0), ys[k], r * sin(a0)); val p01 = floatArrayOf(r * cos(a1), ys[k], r * sin(a1))
                val p10 = floatArrayOf(r * cos(a0), ys[k + 1], r * sin(a0)); val p11 = floatArrayOf(r * cos(a1), ys[k + 1], r * sin(a1))
                m.quad(p00, p10, p11, p01, col)
            }
            val top = floatArrayOf(0f, h, 0f); val bottom = floatArrayOf(0f, -h, 0f)
            m.tri(top, floatArrayOf(r * cos(a1), h, r * sin(a1)), floatArrayOf(r * cos(a0), h, r * sin(a0)), cushion)
            m.tri(bottom, floatArrayOf(r * cos(a0), -h, r * sin(a0)), floatArrayOf(r * cos(a1), -h, r * sin(a1)), dark)
        }
        return m.array()
    }

    /** Clé de voiture : boîtier noir brillant avec deux boutons, lame chromée. */
    private fun carKey(): FloatArray {
        val m = Mesh()
        val black = c(.07f, .07f, .08f, .5f)
        val chrome = c(.82f, .84f, .88f, 1f)
        val button = c(.75f, .1f, .1f, .5f)
        val grey = c(.35f, .36f, .4f, .5f)
        m.box(0f, 0f, -.25f, .24f, .09f, .36f, black)
        m.box(0f, .095f, -.35f, .12f, .012f, .08f, button)
        m.box(0f, .095f, -.13f, .12f, .012f, .08f, grey)
        m.box(0f, -.03f, .43f, .07f, .03f, .34f, chrome)
        return m.array()
    }
}
