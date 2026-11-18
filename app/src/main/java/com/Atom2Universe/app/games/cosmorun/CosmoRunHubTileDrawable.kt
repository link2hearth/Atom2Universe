package com.Atom2Universe.app.games.cosmorun

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : la piste qui file vers une planète à anneaux, et le coureur vu de dos. */
class CosmoRunHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {
    override fun render(canvas: Canvas, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        val horizon = h * .46f
        paint.shader = LinearGradient(0f, 0f, 0f, horizon, 0xFF2A8FF0.toInt(), 0xFFFFDCEB.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, horizon, paint)
        paint.shader = null
        // Planète et anneau.
        val r = h * .17f; val cx = w * .74f; val cy = h * .2f
        paint.color = 0xFFFFA06B.toInt(); canvas.drawCircle(cx, cy, r, paint)
        paint.color = 0x40FFFFFF; canvas.drawCircle(cx - r * .25f, cy - r * .25f, r * .6f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = r * .14f; paint.color = 0xCCFFF3DC.toInt()
        canvas.save(); canvas.rotate(-18f, cx, cy)
        canvas.drawOval(RectF(cx - r * 1.7f, cy - r * .38f, cx + r * 1.7f, cy + r * .38f), paint)
        canvas.restore(); paint.style = Paint.Style.FILL
        // Sol et piste en perspective.
        paint.color = 0xFF3ED3C2.toInt(); canvas.drawRect(0f, horizon, w, h, paint)
        fun trapezoid(top: Float, bottom: Float, color: Int) {
            path.rewind(); path.moveTo(w * .5f - top, horizon); path.lineTo(w * .5f + top, horizon)
            path.lineTo(w * .5f + bottom, h); path.lineTo(w * .5f - bottom, h); path.close()
            paint.color = color; canvas.drawPath(path, paint)
        }
        trapezoid(w * .035f, w * .62f, 0xFFECEFFA.toInt())
        trapezoid(w * .03f, w * .56f, 0xFF5C69A0.toInt())
        paint.color = 0xFFF2F5FF.toInt(); paint.strokeWidth = h * .012f
        for (side in intArrayOf(-1, 1)) canvas.drawLine(w * .5f + side * w * .01f, horizon, w * .5f + side * w * .19f, h, paint)
        // Une chenille endormie sur la voie de gauche, des atomes au centre.
        paint.color = 0xFF2EC4D6.toInt()
        canvas.drawOval(RectF(w * .26f, h * .46f, w * .42f, h * .67f), paint)
        paint.color = 0xFFFFF1C2.toInt()
        canvas.drawOval(RectF(w * .28f, h * .6f, w * .4f, h * .675f), paint)
        paint.color = 0xFF2A3050.toInt(); paint.style = Paint.Style.STROKE; paint.strokeWidth = h * .008f
        for (side in intArrayOf(-1, 1)) canvas.drawArc(RectF(w * .34f + side * w * .035f - w * .018f, h * .52f,
            w * .34f + side * w * .035f + w * .018f, h * .56f), 0f, 180f, false, paint)
        paint.style = Paint.Style.FILL
        paint.color = 0xFFFFD23F.toInt()
        for (i in 0..2) canvas.drawCircle(w * .5f, h * (.53f + i * .07f), h * (.016f + i * .008f), paint)
        // Le coureur.
        val x = w * .5f; val y = h * .82f; val s = h * .1f
        paint.color = 0x50101838; canvas.drawOval(RectF(x - s * .9f, y + s * 1.25f, x + s * .9f, y + s * 1.5f), paint)
        paint.color = 0xFFF4F7FF.toInt()
        canvas.drawRoundRect(RectF(x - s * .6f, y - s * .2f, x + s * .6f, y + s * .9f), s * .3f, s * .3f, paint)
        canvas.drawRoundRect(RectF(x - s * .55f, y + s * .7f, x - s * .1f, y + s * 1.4f), s * .2f, s * .2f, paint)
        canvas.drawRoundRect(RectF(x + s * .1f, y + s * .55f, x + s * .55f, y + s * 1.15f), s * .2f, s * .2f, paint)
        paint.color = 0xFF1FC4D6.toInt()
        canvas.drawRoundRect(RectF(x - s * .42f, y - s * .05f, x + s * .42f, y + s * .7f), s * .16f, s * .16f, paint)
        paint.color = 0xFFF4F7FF.toInt(); canvas.drawCircle(x, y - s * .65f, s * .62f, paint)
        paint.color = Color.WHITE
    }
}
