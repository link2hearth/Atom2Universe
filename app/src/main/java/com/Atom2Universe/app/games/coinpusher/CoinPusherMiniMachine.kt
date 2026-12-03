package com.Atom2Universe.app.games.coinpusher

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Petit portrait dessiné d'une machine, aux couleurs de son thème (caisson, joues, fronton, étages,
 * pièces). Sert aux cartes du menu ; dessiné une fois dans une image, jamais à chaque trame.
 */
object CoinPusherMiniMachine {

    fun draw(c: Canvas, r: RectF, m: CpMachine) {
        val t = m.theme
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val u = min(r.width(), r.height())
        fun x(f: Float) = r.left + f * r.width()
        fun y(f: Float) = r.top + f * r.height()
        fun lin(x0: Float, y0: Float, x1: Float, y1: Float, vararg cols: Int) =
            LinearGradient(x0, y0, x1, y1, cols, null, Shader.TileMode.CLAMP)
        fun glow(cx: Float, cy: Float, rad: Float, col: Int) {
            p.shader = RadialGradient(cx, cy, rad, intArrayOf(0xFFFFFFFF.toInt(), col, col and 0x00FFFFFF),
                floatArrayOf(0f, .25f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, rad, p); p.shader = null
        }
        val cab = t.cabinet; val cabLight = mix(cab, 0xFFFFFFFF.toInt(), .3f); val cabDark = mix(cab, 0xFF000000.toInt(), .45f)
        val rail = t.railTop; val railDark = mix(rail, 0xFF000000.toInt(), .45f)
        val trim = t.trim
        val fTop = y(.40f); val fBot = y(.70f)
        val inTL = x(.27f); val inTR = x(.73f); val inBL = x(.09f); val inBR = x(.91f)

        // Ombre au sol
        p.shader = RadialGradient(x(.5f), y(.83f), r.width() * .55f, intArrayOf(0x99000000.toInt(), 0x00000000), null, Shader.TileMode.CLAMP)
        c.drawOval(x(-.02f), y(.76f), x(1.02f), y(.90f), p); p.shader = null

        // Tours, chapeau, lampe
        for (s in intArrayOf(-1, 1)) {
            val xi = if (s < 0) x(.05f) else x(.77f); val xo = xi + r.width() * .18f
            p.shader = lin(xi, 0f, xo, 0f, if (s < 0) cabLight else cabDark, if (s < 0) cabDark else cabLight)
            c.drawRect(xi, y(.17f), xo, fBot, p)
            p.shader = lin(0f, y(.145f), 0f, y(.185f), mix(trim, 0xFFFFFFFF.toInt(), .4f), trim, mix(trim, 0xFF000000.toInt(), .4f))
            c.drawRect(xi - r.width() * .01f, y(.145f), xo + r.width() * .01f, y(.185f), p); p.shader = null
            val lx = (xi + xo) / 2
            p.color = mix(trim, 0xFF000000.toInt(), .4f); c.drawRect(lx - u * .022f, y(.115f), lx + u * .022f, y(.145f), p)
            glow(lx, y(.10f), u * .08f, t.lampA)
        }
        // Joues en pente, ampoules
        for (s in intArrayOf(-1, 1)) {
            val path = Path()
            if (s < 0) { path.moveTo(inTL, fTop - r.height() * .02f); path.lineTo(inTL - r.width() * .06f, fTop - r.height() * .02f); path.lineTo(x(.03f), fBot); path.lineTo(inBL, fBot) }
            else { path.moveTo(inTR, fTop - r.height() * .02f); path.lineTo(inTR + r.width() * .06f, fTop - r.height() * .02f); path.lineTo(x(.97f), fBot); path.lineTo(inBR, fBot) }
            path.close()
            p.shader = lin(0f, fTop, 0f, fBot, mix(rail, 0xFFFFFFFF.toInt(), .3f), rail, railDark)
            c.drawPath(path, p); p.shader = null
            for (k in 0..6) {
                val f = k / 6f
                val bx = if (s < 0) inTL - r.width() * .03f + (x(.06f) - inTL + r.width() * .03f) * f
                    else inTR + r.width() * .03f + (x(.94f) - inTR - r.width() * .03f) * f
                glow(bx, fTop + (fBot - fTop) * f, u * (.016f + f * .01f), if (k % 2 == 0) t.lampA else t.lampB)
            }
        }

        // Fronton : arche du caisson, panneau d'art, ampoules
        val arch = RectF(x(.22f), y(.05f), x(.78f), y(.52f))
        val cx = arch.centerX(); val cy = arch.centerY()
        p.shader = lin(0f, arch.top, 0f, cy, cabLight, cab)
        c.drawArc(arch, 180f, 180f, true, p); p.shader = null
        val art = RectF(arch).apply { inset(arch.width() * .07f, arch.height() * .09f); offset(0f, arch.height() * .04f) }
        p.color = t.art; c.drawArc(art, 180f, 180f, true, p)
        when {
            t.artMat == CpMat.CLOCK -> {
                val cr = art.height() * .3f; val ccy = art.centerY() - cr * 1.05f
                p.color = 0xFFF2EEE2.toInt(); c.drawCircle(cx, ccy, cr, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = cr * .12f; p.color = 0xFF6A4A20.toInt(); c.drawCircle(cx, ccy, cr, p)
                p.strokeWidth = cr * .06f; p.color = 0xFF222222.toInt()
                for (k in 0 until 12) {
                    val a = k * PI / 6
                    c.drawLine(cx + (cos(a) * cr * .78f).toFloat(), ccy + (sin(a) * cr * .78f).toFloat(),
                        cx + (cos(a) * cr * .9f).toFloat(), ccy + (sin(a) * cr * .9f).toFloat(), p)
                }
                p.strokeWidth = cr * .09f; c.drawLine(cx, ccy, cx + cr * .35f, ccy - cr * .3f, p)
                p.strokeWidth = cr * .06f; c.drawLine(cx, ccy, cx - cr * .1f, ccy - cr * .7f, p)
                p.style = Paint.Style.FILL
            }
            else -> {
                val rays = 13; val rr = art.width() / 2
                p.color = (t.lampA and 0x00FFFFFF) or 0x66000000
                for (i in 0 until rays step 2) {
                    val a0 = PI + PI * i / rays; val a1 = PI + PI * (i + 1) / rays
                    c.drawPath(Path().apply {
                        moveTo(cx, cy)
                        lineTo(cx + (cos(a0) * rr).toFloat(), cy + (sin(a0) * rr * art.height() / art.width()).toFloat())
                        lineTo(cx + (cos(a1) * rr).toFloat(), cy + (sin(a1) * rr * art.height() / art.width()).toFloat()); close()
                    }, p)
                }
                p.shader = RadialGradient(cx, cy, u * .09f, intArrayOf(0xFFFFF0B0.toInt(), t.lampA, mix(t.lampA, 0xFF000000.toInt(), .5f)),
                    floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
                c.drawArc(RectF(cx - u * .08f, cy - u * .08f, cx + u * .08f, cy + u * .08f), 180f, 180f, true, p); p.shader = null
            }
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = u * .02f; p.color = trim
        c.drawArc(art, 180f, 180f, false, p); p.style = Paint.Style.FILL
        for (k in 0..12) {
            val a = PI + PI * k / 12
            glow(cx + (cos(a) * art.width() / 2).toFloat(), art.centerY() + (sin(a) * art.height() / 2).toFloat(),
                u * .022f, if (k % 2 == 0) t.lampA else t.lampB)
        }
        p.shader = lin(0f, y(.30f), 0f, y(.33f), cabLight, cabDark)
        c.drawRect(arch.left - r.width() * .01f, y(.305f), arch.right + r.width() * .01f, y(.33f), p); p.shader = null

        // Panneau du fond (points lumineux), ou écran à rouleaux pour la machine à sous
        p.color = mix(t.board, 0xFF000000.toInt(), .3f); c.drawRect(inTL, y(.33f), inTR, fTop, p)
        p.color = (t.lampA and 0x00FFFFFF) or 0x77000000
        for (j in 0..3) for (i in 0..13) c.drawCircle(inTL + (inTR - inTL) * (i + .5f + (j % 2) * .25f) / 14.3f, y(.34f) + j * r.height() * .016f, u * .004f, p)
        if (m.slots) {
            val sw = r.width() * .26f; val sh = r.height() * .1f
            val sr = RectF(cx - sw / 2, y(.215f), cx + sw / 2, y(.215f) + sh)
            p.color = 0xFF1A0A0C.toInt(); c.drawRoundRect(RectF(sr).apply { inset(-u * .015f, -u * .015f) }, u * .02f, u * .02f, p)
            p.color = trim; p.style = Paint.Style.STROKE; p.strokeWidth = u * .01f
            c.drawRoundRect(RectF(sr).apply { inset(-u * .015f, -u * .015f) }, u * .02f, u * .02f, p); p.style = Paint.Style.FILL
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC); textAlign = Paint.Align.CENTER; textSize = sh * .7f; color = 0xFFD01C22.toInt() }
            for (k in 0..2) {
                val rx0 = sr.left + sw * k / 3 + u * .006f; val rx1 = sr.left + sw * (k + 1) / 3 - u * .006f
                p.shader = lin(0f, sr.top, 0f, sr.bottom, 0xFFB8B8B8.toInt(), 0xFFFFFFFF.toInt(), 0xFFB8B8B8.toInt())
                c.drawRect(rx0, sr.top, rx1, sr.bottom, p); p.shader = null
                c.drawText("7", (rx0 + rx1) / 2, sr.centerY() + tp.textSize * .36f, tp)
            }
        }

        // Plateau : un champ par étage, du fond (le plus étroit) vers l'avant
        val n = m.tiers.size
        val field = Path().apply { moveTo(inTL, fTop); lineTo(inTR, fTop); lineTo(inBR, fBot); lineTo(inBL, fBot); close() }
        p.shader = lin(0f, fTop, 0f, fBot, mix(t.field, 0xFF000000.toInt(), .45f), mix(t.field, 0xFFFFFFFF.toInt(), .08f))
        c.drawPath(field, p); p.shader = null
        fun halfAt(yy: Float): Float { val f = (yy - fTop) / (fBot - fTop); return ((inTR - inTL) + ((inBR - inBL) - (inTR - inTL)) * f) / 2 }
        if (t.fieldMat == CpMat.WOOD || t.fieldMat == CpMat.BRUSHED) {
            p.color = if (t.fieldMat == CpMat.WOOD) 0x33000000 else 0x18FFFFFF
            p.strokeWidth = u * .004f
            val lines = if (t.fieldMat == CpMat.WOOD) 9 else 22
            for (k in 1 until lines) {
                val f = k / lines.toFloat()
                c.drawLine(inTL + (inTR - inTL) * f, fTop, inBL + (inBR - inBL) * f, fBot, p)
            }
        }
        val rnd = Random(m.ordinal * 31 + 5)
        val faces = intArrayOf(0xFFF6C44C.toInt(), 0xFFDCE1E8.toInt(), 0xFFE0874E.toInt())
        val edges = intArrayOf(0xFF8A5E12.toInt(), 0xFF6C727C.toInt(), 0xFF7A3A18.toInt())
        for (k in 0 until n) {
            // Étage k (0 = fond) : bande du pousseur puis champ de pièces, puis marche vers l'étage suivant.
            val a = fTop + (fBot - fTop) * k / n; val b = fTop + (fBot - fTop) * (k + 1) / n
            val pb = a + (b - a) * (if (n == 1) .22f else .3f)
            val ha = halfAt(a); val hb = halfAt(pb)
            p.shader = lin(0f, a, 0f, pb, mix(t.pusher, 0xFFFFFFFF.toInt(), .5f), t.pusher, mix(t.pusher, 0xFF000000.toInt(), .4f))
            c.drawPath(Path().apply { moveTo(cx - ha, a); lineTo(cx + ha, a); lineTo(cx + hb, pb); lineTo(cx - hb, pb); close() }, p)
            p.shader = null
            p.color = t.strip; c.drawRect(cx - hb, pb - u * .004f, cx + hb, pb + u * .004f, p)
            p.shader = lin(0f, pb, 0f, pb + r.height() * .025f, (t.strip and 0x00FFFFFF) or 0x55000000, t.strip and 0x00FFFFFF)
            c.drawRect(cx - hb, pb, cx + hb, pb + r.height() * .025f, p); p.shader = null
            if (k < n - 1) {
                val hs = halfAt(b)
                p.color = mix(t.shelf, 0xFF000000.toInt(), .2f); c.drawRect(cx - hs, b - r.height() * .012f, cx + hs, b, p)
                p.color = trim; c.drawRect(cx - hs, b - r.height() * .012f, cx + hs, b - r.height() * .008f, p)
                for (q in 0..6) glow(cx - hs + 2 * hs * (q + .5f) / 7f, b - r.height() * .006f, u * .012f, t.lampA)
            }
            // Pièces de l'étage, triées de l'arrière vers l'avant
            // (x, y, échelle, couleur, hauteur de la pile) ; table des tours : quelques pièces et des piles debout.
            val count = if (m.towers) 6 else if (n == 1) 26 else 30 / n + 6
            val list = ArrayList<FloatArray>()
            fun scaleAt(yy: Float) = .7f + (yy - fTop) / (fBot - fTop) * .55f
            repeat(count) {
                val f = rnd.nextFloat()
                val yy = pb + r.height() * .015f + (b - pb - r.height() * .03f) * (f * .4f + f * f * .6f)
                val hw = halfAt(yy) - u * .03f
                list += floatArrayOf(cx + (rnd.nextFloat() * 2 - 1) * hw, yy, scaleAt(yy), rnd.nextInt(3).toFloat(), 1f)
            }
            if (m.towers) {
                for ((fx, fy, h) in listOf(Triple(0f, .3f, 16), Triple(-.45f, .24f, 11), Triple(.45f, .24f, 11),
                    Triple(-.72f, .5f, 9), Triple(.72f, .5f, 9), Triple(-.3f, .58f, 5), Triple(-.22f, .64f, 5), Triple(.3f, .58f, 5),
                    Triple(.22f, .64f, 5), Triple(-.14f, .86f, 6), Triple(.14f, .86f, 6))) {
                    val yy = pb + (b - pb) * fy
                    list += floatArrayOf(cx + fx * (halfAt(yy) - u * .03f), yy, scaleAt(yy), rnd.nextInt(3).toFloat(), h.toFloat())
                }
            }
            list.sortBy { it[1] }
            for (e in list) {
                val cxn = e[0]; val cyn = e[1]; val col = e[3].toInt(); val h = e[4].toInt()
                val rr = u * .03f * e[2]; val ry = rr * .5f; val step = rr * .16f
                p.color = 0x55000000; c.drawOval(cxn - rr, cyn - ry * .3f, cxn + rr * 1.1f, cyn + ry * 1.6f, p)
                for (k in 0 until h) {
                    val yk = cyn - k * step
                    p.color = if (k % 2 == 0) edges[col] else mix(edges[col], 0xFF000000.toInt(), .3f)
                    c.drawOval(cxn - rr, yk - ry + rr * .12f, cxn + rr, yk + ry + rr * .12f, p)
                }
                val top = cyn - (h - 1) * step
                p.shader = RadialGradient(cxn - rr * .35f, top - ry * .4f, rr * 1.5f, intArrayOf(0xFFFFFFFF.toInt(), faces[col], edges[col]),
                    floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
                c.drawOval(cxn - rr, top - ry, cxn + rr, top + ry, p); p.shader = null
            }
        }

        // Bord chromé, fosse, panneau avant à ampoules
        p.shader = lin(0f, fBot, 0f, fBot + r.height() * .012f, 0xFFFFFFFF.toInt(), 0xFF8C94A0.toInt())
        c.drawRect(inBL, fBot, inBR, fBot + r.height() * .012f, p); p.shader = null
        p.color = 0xFF050203.toInt(); c.drawRect(x(.03f), fBot + r.height() * .012f, x(.97f), y(.745f), p)
        for (s in floatArrayOf(.06f, .94f)) {
            p.shader = RadialGradient(x(s), y(.73f), u * .05f, intArrayOf((t.gutter and 0x00FFFFFF) or 0xCC000000.toInt(), t.gutter and 0x00FFFFFF),
                null, Shader.TileMode.CLAMP)
            c.drawCircle(x(s), y(.73f), u * .05f, p); p.shader = null
        }
        p.shader = lin(0f, y(.745f), 0f, y(.80f), cabLight, cab, cabDark)
        c.drawRect(x(.03f), y(.745f), x(.97f), y(.80f), p); p.shader = null
        for (k in 0..12) glow(x(.07f + .86f * k / 12f), y(.762f), u * .017f, if (k % 2 == 0) t.lampA else t.lampB)
        p.color = 0xFF0A0506.toInt(); c.drawRect(x(.36f), y(.775f), x(.64f), y(.79f), p)
    }

    fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - f) + ((b shr s) and 255) * f).toInt().coerceIn(0, 255)
        return (((a ushr 24) and 255) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
