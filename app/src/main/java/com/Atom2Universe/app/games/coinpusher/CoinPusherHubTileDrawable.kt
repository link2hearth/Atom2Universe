package com.Atom2Universe.app.games.coinpusher

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable
import kotlin.math.min
import kotlin.random.Random

/** Vignette dessinée : plateau vu de trois quarts, pousseur et tas de pièces. Ne charge pas la physique. */
class CoinPusherHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {
    override fun render(c: Canvas, w: Float, h: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h, 0xFF0B1424.toInt(), 0xFF1C2F46.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p); p.shader = null
        // plateau en trapèze
        val path = android.graphics.Path().apply {
            moveTo(w * .22f, h * .30f); lineTo(w * .78f, h * .30f); lineTo(w * .95f, h * .86f); lineTo(w * .05f, h * .86f); close()
        }
        p.color = 0xFF1B2A3A.toInt(); c.drawPath(path, p)
        p.color = 0xFF16A3A0.toInt(); p.strokeWidth = w * .02f; p.style = Paint.Style.STROKE; c.drawPath(path, p); p.style = Paint.Style.FILL
        // pousseur
        p.shader = LinearGradient(0f, h * .30f, 0f, h * .42f, 0xFFE8ECF2.toInt(), 0xFF8C94A0.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(RectF(w * .23f, h * .31f, w * .77f, h * .40f), p); p.shader = null
        p.color = 0xFFFFD27A.toInt(); c.drawRect(w * .22f, h * .40f, w * .78f, h * .415f, p)
        // pièces
        val rnd = Random(7)
        val size = min(w, h) * .055f
        val colors = intArrayOf(0xFFFFC857.toInt(), 0xFFDDE1E8.toInt(), 0xFFE58A55.toInt())
        for (i in 0 until 46) {
            val t = rnd.nextFloat()
            val y = h * (.47f + t * .36f)
            val spread = .30f + t * .40f
            val x = w * (.5f + (rnd.nextFloat() - .5f) * 2 * spread * .5f)
            val s = size * (.8f + t * .5f)
            val col = colors[rnd.nextInt(3)]
            p.color = 0x66000000; c.drawOval(x - s, y - s * .35f + s * .25f, x + s, y + s * .35f + s * .25f, p)
            p.shader = RadialGradient(x - s * .3f, y - s * .15f, s * 1.4f, intArrayOf(0xFFFFFFFF.toInt(), col, 0xFF5A4420.toInt()), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
            c.drawOval(x - s, y - s * .42f, x + s, y + s * .42f, p); p.shader = null
        }
    }
}
