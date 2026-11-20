package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Les raquettes au choix. Chacune a sa façon de diriger la balle :
 * - [CLASSIC] : dessus plat, et la balle repart selon l'endroit où elle tombe (le casse-briques de toujours) ;
 * - [BAR] : un pur rectangle, la balle repart en miroir, seul l'élan de la raquette lui donne de l'effet ;
 * - [DOME] : un arc, c'est la courbure qui dirige ;
 * - [PYRAMID] : un toit plat entre deux pentes, trois angles nets ;
 * - [BOWL] : une cuvette, qui ramène la balle vers le milieu ;
 * - [LIQUID] : une goutte, dont la bosse se tasse du côté opposé au mouvement.
 */
enum class PaPad(val label: PaText) {
    CLASSIC(PaText.PAD_CLASSIC), BAR(PaText.PAD_BAR), DOME(PaText.PAD_DOME),
    PYRAMID(PaText.PAD_PYRAMID), BOWL(PaText.PAD_BOWL), LIQUID(PaText.PAD_LIQUID)
}

/**
 * La raquette : un profil (une ligne brisée, de gauche à droite) posé sur un socle. Les rebonds
 * s'y calculent comme sur les pièces : face reculée du rayon de la balle, coins arrondis d'autant.
 */
class PaPaddle(private var baseY: Float = Pa.PAD_Y) {
    var kind = PaPad.CLASSIC
    var x = Pa.FW / 2f
    var half = Pa.PAD_HALF
    var vel = 0f
    /** Raquette liquide : décalage de la bosse, en pixels. */
    var lean = 0f

    /** Les points du profil, en coordonnées du terrain. */
    val px = FloatArray(MAX_POINTS)
    val py = FloatArray(MAX_POINTS)
    var n = 0; private set
    var bottom = 0f; private set

    /** Hauteur du dessus pour chaque colonne de pixels, de [left] à [left] + [cols] - 1. */
    val tops = FloatArray(MAX_COLS)
    var left = 0; private set
    var cols = 0; private set

    private fun add(xr: Float, dy: Float) { px[n] = x + xr; py[n] = baseY + dy; n++ }

    /** Recalcule le profil d'après la forme, la position et la largeur. */
    fun build() {
        n = 0
        val h = half
        var deep = 0f
        when (kind) {
            PaPad.CLASSIC -> { add(-h, 2f); add(-h + 2f, 0f); add(h - 2f, 0f); add(h, 2f); deep = 2f }
            PaPad.BAR -> { add(-h, 0f); add(h, 0f); deep = 2f }
            PaPad.DOME -> {
                val r = h * 2.5f
                for (i in 0..CURVE) { val xr = -h + 2f * h * i / CURVE; add(xr, r - sqrt(r * r - xr * xr)) }
                deep = r - sqrt(r * r - h * h)
            }
            PaPad.PYRAMID -> { deep = h * .2424f; add(-h, deep); add(-h * .4f, 0f); add(h * .4f, 0f); add(h, deep) }
            PaPad.BOWL -> {
                deep = h * .21f
                for (i in 0..CURVE) { val u = -1f + 2f * i / CURVE; add(u * h, deep * (1f - u * u)) }
            }
            PaPad.LIQUID -> {
                deep = h * .25f
                val a = lean.coerceIn(-h * .6f, h * .6f)
                for (i in 0..CURVE) {
                    val xr = -h + 2f * h * i / CURVE
                    val u = if (xr < a) (a - xr) / (a + h) else (xr - a) / (h - a)
                    add(xr, deep * u * u)
                }
            }
        }
        bottom = baseY + deep + Pa.PAD_BASE
        left = floor(x - h).toInt()
        cols = min(MAX_COLS, ceil(x + h).toInt() - left)
        for (i in 0 until cols) tops[i] = topAt(left + i + .5f)
    }

    /** Hauteur du dessus de la raquette à l'abscisse [xc] (bornée à ses bouts). */
    fun topAt(xc: Float): Float {
        val c = xc.coerceIn(px[0], px[n - 1])
        var k = 0
        while (k < n - 2 && px[k + 1] < c) k++
        val span = px[k + 1] - px[k]
        return if (span > 1e-4f) py[k] + (py[k + 1] - py[k]) * (c - px[k]) / span else py[k]
    }

    // Les arêtes : le flanc gauche (-1), le profil (0 à n - 2), le flanc droit (n - 1).
    private fun ax(k: Int) = if (k < 0) px[0] else px[k]
    private fun ay(k: Int) = if (k < 0) bottom else py[k]
    private fun bx(k: Int) = if (k >= n - 1) px[n - 1] else px[k + 1]
    private fun by(k: Int) = if (k >= n - 1) bottom else py[k + 1]

    /** Comme [PaShape.sweep], pour la raquette. Le dessous ne compte pas : une balle passée est perdue. */
    fun sweep(sx: Float, sy: Float, dx: Float, dy: Float, radius: Float, maxT: Float, hit: PaHit): Boolean {
        val pad = radius + maxT
        if (sx < px[0] - pad || sx > px[n - 1] + pad || sy < baseY - pad || sy > bottom + pad) return false
        var best = maxT
        var found = false
        for (k in -1 until n) {
            val x0 = ax(k); val y0 = ay(k)
            val ex = bx(k) - x0; val ey = by(k) - y0
            val len2 = ex * ex + ey * ey
            if (len2 < 1e-8f) continue
            val len = sqrt(len2)
            val nx = ey / len; val ny = -ex / len
            val denom = dx * nx + dy * ny
            if (denom > -1e-6f) continue
            val dist = (sx - x0) * nx + (sy - y0) * ny - radius
            if (dist < -radius) continue
            val t = if (dist <= 0f) 0f else dist / -denom
            if (t >= best) continue
            val s = (sx + dx * t - x0) * ex + (sy + dy * t - y0) * ey
            if (s < 0f || s > len2) continue
            best = t; found = true
            hit.nx = nx; hit.ny = ny; hit.corner = false
        }
        for (k in 0 until n) {
            val t = paRayDisc(sx - px[k], sy - py[k], dx, dy, radius)
            if (t >= best) continue
            val qx = sx + dx * t - px[k]; val qy = sy + dy * t - py[k]
            val len = sqrt(qx * qx + qy * qy)
            if (len < 1e-5f) continue
            best = t; found = true
            hit.nx = qx / len; hit.ny = qy / len; hit.corner = true
        }
        if (found) hit.t = best
        return found
    }

    /**
     * La raquette a pu avancer dans la balle. Si le disque la chevauche, range dans [hit] la
     * direction où le repousser (nx, ny) et de combien (t), et rend vrai.
     */
    fun overlap(cx: Float, cy: Float, radius: Float, hit: PaHit): Boolean {
        if (cx < px[0] - radius || cx > px[n - 1] + radius || cy < baseY - radius || cy > bottom) return false
        var bestD = 1e9f; var qx = 0f; var qy = 0f; var fnx = 0f; var fny = -1f
        for (k in -1 until n) {
            val x0 = ax(k); val y0 = ay(k)
            val ex = bx(k) - x0; val ey = by(k) - y0
            val len2 = ex * ex + ey * ey
            if (len2 < 1e-8f) continue
            val s = (((cx - x0) * ex + (cy - y0) * ey) / len2).coerceIn(0f, 1f)
            val ux = x0 + ex * s; val uy = y0 + ey * s
            val d = sqrt((cx - ux) * (cx - ux) + (cy - uy) * (cy - uy))
            if (d < bestD) { bestD = d; qx = ux; qy = uy; val len = sqrt(len2); fnx = ey / len; fny = -ex / len }
        }
        if (bestD >= radius - 1e-3f) return false
        val ox = cx - qx; val oy = cy - qy
        val outside = ox * fnx + oy * fny >= 0f
        if (outside && bestD > 1e-4f) { hit.nx = ox / bestD; hit.ny = oy / bestD; hit.t = radius - bestD }
        else {
            // Le centre est déjà sous la surface : au-delà de quelques pixels, la balle est passée.
            if (bestD > 6f) return false
            hit.nx = fnx; hit.ny = fny; hit.t = radius + bestD
        }
        return true
    }

    /**
     * Dessine la raquette. Son socle montre les trois fioles : [fills] dit où en est chacune
     * (0 à 1) et [colors] sa couleur.
     */
    fun draw(s: SfScreen, ox: Int, oy: Int, fills: FloatArray, colors: IntArray, full: Boolean, wide: Boolean, frame: Int) {
        val bot = bottom.roundToInt()
        val o = kind.ordinal
        val blink = frame and 1 == 0
        for (i in 0 until cols) {
            val top = tops[i].roundToInt()
            val edge = i == 0 || i == cols - 1
            val tip = kind == PaPad.CLASSIC && (i < 5 || i >= cols - 5)
            val seg = (i * 3 / cols).coerceAtMost(2)
            val segStart = seg * cols / 3; val segLen = (seg + 1) * cols / 3 - segStart
            val lit = fills[seg] > 0f && (i - segStart) < segLen * fills[seg]
            for (y in top..bot) {
                val c = when {
                    edge || y == bot -> SfPal.BLACK
                    y == top -> if (full && blink) SfPal.YELLOW else if (kind == PaPad.LIQUID && ((i + frame) and 3) == 0) SfPal.CYAN else TOP[o]
                    y == top + 1 -> SECOND[o]
                    y >= bot - 3 && i == segStart && seg > 0 -> SfPal.BLACK
                    y >= bot - 3 && lit -> if (full && blink) SfPal.WHITE else colors[seg]
                    y >= bot - 3 -> SfPal.SLATE
                    wide -> SfPal.LIME
                    tip -> SfPal.RED
                    else -> BODY[o]
                }
                s.px(ox + left + i, oy + y, c)
            }
        }
    }

    companion object {
        const val MAX_POINTS = 24
        const val MAX_COLS = 128
        /** Nombre de segments des profils courbes. */
        const val CURVE = 16
        private val TOP = intArrayOf(SfPal.WHITE, SfPal.PALE, SfPal.WHITE, SfPal.CREAM, SfPal.WHITE, SfPal.WHITE)
        private val SECOND = intArrayOf(SfPal.PALE, SfPal.GREY, SfPal.PALE, SfPal.YELLOW, SfPal.AQUA, SfPal.CYAN)
        private val scratch by lazy { PaPaddle() }
        private val NO_FILL = FloatArray(3)
        private val NO_COLOR = IntArray(3)
        private val BODY = intArrayOf(SfPal.GREY, SfPal.STEEL, SfPal.GREY, SfPal.ORANGE, SfPal.TEAL, SfPal.SKY)

        /** La silhouette d'une raquette, en petit, pour les menus : centrée sur [cx], dessus en [y]. */
        fun icon(s: SfScreen, kind: PaPad, cx: Int, y: Int) {
            val p = scratch
            p.baseY = y.toFloat(); p.kind = kind; p.x = cx.toFloat(); p.half = 16f; p.lean = 0f
            p.build()
            p.draw(s, 0, 0, NO_FILL, NO_COLOR, false, false, 0)
        }

        /** Largeur maximale de l'effet donné par l'élan de la raquette, selon la forme. */
        fun english(kind: PaPad) = when (kind) { PaPad.BAR -> .35f; PaPad.CLASSIC, PaPad.LIQUID -> 0f; else -> .15f }
    }
}
