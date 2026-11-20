package com.Atom2Universe.app.games.jackpot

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

/** La tuile du hub : des clous, quelques billes, et une ligne de rouleaux, agrandis sans lissage. */
class JackpotHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = SfScreen(sw, sh)
        s.clear(SfPal.NAVY)
        val split = (sh * .42f).toInt()
        for (r in 0 until split / 12) for (k in 0 until 9) s.blit(JpArt.peg, 4 + k * 14 + (r and 1) * 7, 6 + r * 12)
        val spots = intArrayOf(20, 9, 47, 22, 66, 12, 88, 27, 104, 15, 35, 33)
        for (i in 0 until spots.size / 2) if (spots[i * 2 + 1] < split - 6) s.blit(JpArt.ball, spots[i * 2], spots[i * 2 + 1])
        // Les rouleaux : un bandeau doré, trois symboles identiques.
        s.rect(0, split, sw, 34, SfPal.ORANGE); s.rect(0, split, sw, 1, SfPal.CREAM); s.rect(2, split + 2, sw - 4, 30, SfPal.of('q'))
        for (i in 0 until 3) {
            val x = 6 + i * 37
            s.rect(x, split + 4, 34, 26, SfPal.WHITE)
            s.blit(JpArt.symbols[6], x + 6, split + 6)
        }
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
