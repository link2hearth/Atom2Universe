package com.Atom2Universe.app.games.flipper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : trois cibles sous les étoiles, deux batteurs et une bille, agrandis sans lissage. */
class FlipperHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = SfScreen(sw, sh)
        s.clear(SfPal.NAVY)
        s.rect(0, 0, sw, sh / 3, SfPal.of('l'))
        for (i in 0 until 40) { val k = i * 7919 + 13; s.px((k * 31) % sw, (k * 17) % sh, if (i % 4 == 0) SfPal.PALE else SfPal.STEEL) }
        val mid = sh * .34f
        s.blitC(FlArt.smalls[0], 30f, mid - 8f); s.blitC(FlArt.bigs[0], 60f, mid - 8f); s.blitC(FlArt.freezers[0], 90f, mid - 8f); s.blitC(FlArt.smalls[1], 45f, mid + 18f); s.blitC(FlArt.smalls[0], 75f, mid + 18f)
        val fy = sh * .62f
        for (side in 0..1) {
            val px = if (side == 0) 26f else 94f; val tx = if (side == 0) 54f else 66f
            val ty = if (side == 0) fy + 12f else fy - 10f
            FlArt.capsule(s, px, fy, tx, ty, 6f, 4f, SfPal.BLACK)
            FlArt.capsule(s, px, fy, tx, ty, 5f, 3f, SfPal.ORANGE)
            FlArt.capsule(s, px, fy - 1f, tx, ty - 1f, 3f, 1f, SfPal.YELLOW)
        }
        s.blitC(FlArt.ball, 74f, fy - 24f)
        val bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        bmp.setPixels(s.buf, 0, sw, 0, 0, sw, sh)
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), paint)
        bmp.recycle()
        // Bande douce derrière le libellé : aucun texte n'est intégré à l'image.
        paint.shader = LinearGradient(0f, h * .55f, 0f, h, intArrayOf(Color.TRANSPARENT, 0xC00B0B14.toInt(), 0xE60B0B14.toInt()),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .55f, w, h, paint)
    }
}
