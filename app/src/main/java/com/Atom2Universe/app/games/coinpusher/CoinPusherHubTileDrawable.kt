package com.Atom2Universe.app.games.coinpusher

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Vignette dessinée dans le style des tables : caisson laqué rouge et or, fronton à rayons bordé
 * d'ampoules, feutre vert couvert de pièces, rideaux et flaques de projecteurs. Ne charge pas la physique.
 * Le bas reste sombre (tapis) pour le titre.
 */
class CoinPusherHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {
    override fun render(c: Canvas, w: Float, h: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val u = min(w, h)
        fun lin(x0: Float, y0: Float, x1: Float, y1: Float, vararg cols: Int) =
            LinearGradient(x0, y0, x1, y1, cols, null, Shader.TileMode.CLAMP)
        fun glow(x: Float, y: Float, r: Float, col: Int, core: Boolean = true) {
            p.shader = RadialGradient(x, y, r, intArrayOf(if (core) 0xFFFFFFFF.toInt() else col, col, col and 0x00FFFFFF),
                floatArrayOf(0f, .22f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p); p.shader = null
        }

        // ---- Salle : rideaux de velours, flaques des projecteurs, tapis ----
        val floorY = h * .76f
        p.shader = lin(0f, 0f, 0f, floorY, 0xFF2A060A.toInt(), 0xFF4A0C12.toInt())
        c.drawRect(0f, 0f, w, floorY, p); p.shader = null
        val folds = 14
        for (i in 0 until folds) {
            val x0 = w * i / folds; val x1 = w * (i + 1) / folds
            p.shader = lin(x0, 0f, x1, 0f, 0x55000000, 0x00000000, 0x22FF6070, 0x00000000, 0x55000000)
            c.drawRect(x0, 0f, x1, floorY, p)
        }
        p.shader = null
        for (s in floatArrayOf(.1f, .9f)) {
            p.shader = RadialGradient(w * s, h * .32f, u * .3f, intArrayOf(0x66FFB070, 0x00FFB070),
                null, Shader.TileMode.CLAMP)
            c.drawCircle(w * s, h * .32f, u * .3f, p)
        }
        p.shader = lin(0f, floorY, 0f, h, 0xFF3A0A10.toInt(), 0xFF120305.toInt())
        c.drawRect(0f, floorY, w, h, p); p.shader = null
        p.color = 0x22E0B24A; p.style = Paint.Style.STROKE; p.strokeWidth = u * .006f
        val step = w / 9
        for (i in -1..9) for (j in 0..3) {
            val cx = step * (i + .5f + (j % 2) * .5f); val cy = floorY + h * (.035f + j * .06f)
            val d = step * .28f
            c.drawPath(Path().apply { moveTo(cx, cy - d * .5f); lineTo(cx + d, cy); lineTo(cx, cy + d * .5f); lineTo(cx - d, cy); close() }, p)
        }
        p.style = Paint.Style.FILL

        // ---- Caisson ----
        val red = 0xFFB0141E.toInt(); val redDark = 0xFF5C070D.toInt()
        val gold = 0xFFF2C14E.toInt(); val goldDark = 0xFF8A5A14.toInt()
        val fTop = h * .40f; val fBot = h * .70f
        val inTL = w * .27f; val inTR = w * .73f; val inBL = w * .09f; val inBR = w * .91f
        // Ombre sous la machine
        p.shader = RadialGradient(w / 2, floorY, w * .55f, intArrayOf(0xAA000000.toInt(), 0x00000000), null, Shader.TileMode.CLAMP)
        c.drawOval(w * -.05f, floorY - h * .05f, w * 1.05f, floorY + h * .06f, p); p.shader = null

        // Tours de côté (laque rouge, chapeau doré, lampe au sommet)
        for (s in intArrayOf(-1, 1)) {
            val xi = if (s < 0) w * .07f else w * .75f
            val xo = xi + w * .18f
            p.shader = lin(xi, 0f, xo, 0f, if (s < 0) red else redDark, if (s < 0) redDark else red)
            c.drawRect(xi, h * .17f, xo, fBot, p)
            p.shader = lin(0f, h * .14f, 0f, h * .19f, 0xFFFFE6A0.toInt(), gold, goldDark)
            c.drawRect(xi - w * .01f, h * .145f, xo + w * .01f, h * .185f, p); p.shader = null
            val lx = (xi + xo) / 2
            p.color = goldDark; c.drawRect(lx - u * .025f, h * .115f, lx + u * .025f, h * .145f, p)
            glow(lx, h * .10f, u * .09f, 0xFFFFD890.toInt())
        }
        // Joues dorées en pente, avec rangée d'ampoules
        for (s in intArrayOf(-1, 1)) {
            val path = Path()
            if (s < 0) { path.moveTo(inTL, fTop - h * .02f); path.lineTo(inTL - w * .06f, fTop - h * .02f); path.lineTo(w * .02f, fBot); path.lineTo(inBL, fBot) }
            else { path.moveTo(inTR, fTop - h * .02f); path.lineTo(inTR + w * .06f, fTop - h * .02f); path.lineTo(w * .98f, fBot); path.lineTo(inBR, fBot) }
            path.close()
            p.shader = lin(0f, fTop, 0f, fBot, 0xFFFFE08A.toInt(), gold, goldDark)
            c.drawPath(path, p); p.shader = null
            for (k in 0..7) {
                val t = k / 7f
                val x = if (s < 0) inTL - w * .03f + (w * .055f - inTL + w * .03f) * t else inTR + w * .03f + (w * .945f - inTR - w * .03f) * t
                glow(x, fTop + (fBot - fTop) * t, u * (.018f + t * .012f), 0xFFFFE2A0.toInt())
            }
        }

        // Fronton : arche laquée, rayons dorés, ampoules
        val arch = RectF(w * .22f, h * .05f, w * .78f, h * .52f)
        p.shader = lin(0f, arch.top, 0f, h * .32f, 0xFFD02A30.toInt(), redDark)
        c.drawArc(arch, 180f, 180f, true, p)
        c.drawRect(arch.left, h * .285f, arch.right, h * .315f, p); p.shader = null
        val cx = w / 2; val cy = h * .285f
        val rays = 13
        for (i in 0 until rays) {
            val a0 = PI + PI * i / rays; val a1 = PI + PI * (i + .5) / rays
            val r = arch.width() / 2 * .88f
            if (i % 2 == 0) {
                p.color = 0x66FFC060
                c.drawPath(Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx + (cos(a0) * r).toFloat(), cy + (sin(a0) * r * .84f).toFloat())
                    lineTo(cx + (cos(a1) * r).toFloat(), cy + (sin(a1) * r * .84f).toFloat()); close()
                }, p)
            }
        }
        p.shader = RadialGradient(cx, cy, u * .1f, intArrayOf(0xFFFFF0B0.toInt(), gold, goldDark), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
        c.drawArc(RectF(cx - u * .09f, cy - u * .09f, cx + u * .09f, cy + u * .09f), 180f, 180f, true, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = u * .022f
        p.shader = lin(0f, arch.top, 0f, h * .3f, 0xFFFFE6A0.toInt(), gold, goldDark)
        c.drawArc(arch, 180f, 180f, false, p); p.shader = null; p.style = Paint.Style.FILL
        for (k in 0..14) {
            val a = PI + PI * k / 14
            glow(cx + (cos(a) * arch.width() / 2).toFloat(), cy + (sin(a) * arch.height() / 2).toFloat(),
                u * .026f, if (k % 2 == 0) 0xFFFFE8A8.toInt() else 0xFFFF7A50.toInt())
        }
        p.shader = lin(0f, h * .3f, 0f, h * .32f, 0xFFFFE6A0.toInt(), goldDark)
        c.drawRect(arch.left - w * .01f, h * .305f, arch.right + w * .01f, h * .325f, p); p.shader = null

        // Vitre du fond : panneau sombre à points lumineux
        p.color = 0xFF14060A.toInt(); c.drawRect(inTL, h * .325f, inTR, fTop, p)
        p.color = 0x66FFB060
        for (j in 0..3) for (i in 0..15) {
            c.drawCircle(inTL + (inTR - inTL) * (i + .5f + (j % 2) * .25f) / 16.3f, h * .335f + j * h * .017f, u * .0045f, p)
        }

        // Plateau en feutre vert
        val field = Path().apply { moveTo(inTL, fTop); lineTo(inTR, fTop); lineTo(inBR, fBot); lineTo(inBL, fBot); close() }
        p.shader = lin(0f, fTop, 0f, fBot, 0xFF0E3A24.toInt(), 0xFF1E6B42.toInt())
        c.drawPath(field, p); p.shader = null
        p.shader = RadialGradient(w / 2, h * .55f, w * .42f, intArrayOf(0x33FFF0C0, 0x00FFF0C0), null, Shader.TileMode.CLAMP)
        c.drawPath(field, p); p.shader = null

        // Pousseur : acier brossé, plaque chromée, filet lumineux
        val pBot = h * .465f
        p.shader = lin(0f, fTop, 0f, pBot, 0xFFF4F6FA.toInt(), 0xFF9AA2AE.toInt(), 0xFF5E6672.toInt())
        c.drawRect(inTL + w * .006f, fTop, inTR - w * .006f, pBot, p); p.shader = null
        p.color = 0x22FFFFFF
        for (k in 0..10) c.drawRect(inTL, fTop + (pBot - fTop) * k / 11f, inTR, fTop + (pBot - fTop) * k / 11f + 1f, p)
        p.shader = lin(0f, pBot - h * .008f, 0f, pBot + h * .006f, 0xFFFFE6A0.toInt(), gold)
        c.drawRect(inTL - w * .004f, pBot - h * .004f, inTR + w * .004f, pBot + h * .006f, p); p.shader = null
        p.shader = lin(0f, pBot, 0f, pBot + h * .03f, 0x55FFD27A, 0x00FFD27A)
        c.drawRect(inTL, pBot, inTR, pBot + h * .03f, p); p.shader = null

        // Pièces (or, argent, cuivre) et quelques piles de jetons violets
        val rnd = Random(11)
        val coins = ArrayList<FloatArray>()
        repeat(70) {
            val t = rnd.nextFloat().let { it * it * .25f + it * .75f }
            val y = pBot + h * .02f + (fBot - pBot - h * .035f) * t
            val ft = (y - fTop) / (fBot - fTop)
            val half = ((inTR - inTL) + ((inBR - inBL) - (inTR - inTL)) * ft) / 2 - u * .04f
            coins += floatArrayOf(w / 2 + (rnd.nextFloat() * 2 - 1) * half, y, (.75f + ft * .6f), rnd.nextInt(3).toFloat())
        }
        coins.sortBy { it[1] }
        val faces = intArrayOf(0xFFF6C44C.toInt(), 0xFFDCE1E8.toInt(), 0xFFE0874E.toInt())
        val edges = intArrayOf(0xFF8A5E12.toInt(), 0xFF6C727C.toInt(), 0xFF7A3A18.toInt())
        val r0 = u * .036f
        for (k in coins.indices) {
            val (x, y, sc, kind) = coins[k]
            val r = r0 * sc; val ry = r * .5f; val col = kind.toInt()
            p.color = 0x55000000; c.drawOval(x - r, y - ry * .3f, x + r * 1.1f, y + ry * 1.6f, p)
            p.color = edges[col]; c.drawOval(x - r, y - ry + r * .12f, x + r, y + ry + r * .12f, p)
            p.shader = RadialGradient(x - r * .35f, y - ry * .4f, r * 1.5f, intArrayOf(0xFFFFFFFF.toInt(), faces[col], edges[col]),
                floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
            c.drawOval(x - r, y - ry, x + r, y + ry, p); p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = r * .1f; p.color = 0x55000000
            c.drawOval(x - r * .7f, y - ry * .7f, x + r * .7f, y + ry * .7f, p); p.style = Paint.Style.FILL
            if (k % 11 == 5) chips(c, p, x + r * 1.6f, y, r * 1.05f, 3 + k % 3)
        }

        // Bord avant chromé, fosse lumineuse, panneau avant avec ampoules
        p.shader = lin(0f, fBot, 0f, fBot + h * .012f, 0xFFFFFFFF.toInt(), 0xFF8C94A0.toInt())
        c.drawRect(inBL, fBot, inBR, fBot + h * .012f, p); p.shader = null
        p.shader = lin(0f, fBot + h * .012f, 0f, h * .745f, 0xFF050102.toInt(), 0xFF1A0306.toInt())
        c.drawRect(w * .02f, fBot + h * .012f, w * .98f, h * .745f, p); p.shader = null
        for (s in floatArrayOf(.05f, .95f)) glow(w * s, h * .73f, u * .06f, 0xCCFF3A30.toInt(), core = false)
        p.shader = lin(0f, h * .745f, 0f, h * .80f, 0xFFFFE08A.toInt(), gold, goldDark)
        c.drawRect(w * .02f, h * .745f, w * .98f, h * .80f, p); p.shader = null
        for (k in 0..15) glow(w * (.05f + .9f * k / 15f), h * .7625f, u * .02f, if (k % 2 == 0) 0xFFFFE6A0.toInt() else 0xFFFF8A60.toInt())

        // Voile sombre en bas pour le titre
        p.shader = lin(0f, h * .74f, 0f, h, 0x00000000, 0xCC000000.toInt())
        c.drawRect(0f, h * .74f, w, h, p); p.shader = null
    }

    /** Pile de jetons violets à liseré blanc. */
    private fun chips(c: Canvas, p: Paint, x: Float, y: Float, r: Float, n: Int) {
        val ry = r * .5f; val th = r * .22f
        p.color = 0x55000000; c.drawOval(x - r, y - ry * .3f, x + r * 1.15f, y + ry * 1.7f, p)
        for (i in 0 until n) {
            val yy = y - i * th
            p.color = 0xFF4A1E78.toInt(); c.drawRect(x - r, yy - th, x + r, yy, p); c.drawOval(x - r, yy - ry, x + r, yy + ry, p)
            p.color = 0xFFEDE6F5.toInt()
            for (k in 0..3) { val sx = x - r + r * (.25f + k * .5f); c.drawRect(sx - r * .07f, yy - th * .8f, sx + r * .07f, yy + ry * .7f, p) }
        }
        val top = y - n * th
        p.color = 0xFF7A3FC0.toInt(); c.drawOval(x - r, top - ry, x + r, top + ry, p)
        p.color = 0xFFEDE6F5.toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = r * .1f
        c.drawOval(x - r * .62f, top - ry * .62f, x + r * .62f, top + ry * .62f, p); p.style = Paint.Style.FILL
    }
}
