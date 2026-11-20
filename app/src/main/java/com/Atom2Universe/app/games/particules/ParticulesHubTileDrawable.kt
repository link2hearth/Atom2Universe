package com.Atom2Universe.app.games.particules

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

/** La tuile du hub : un coin de niveau, dessiné par le jeu lui-même puis agrandi sans lissage. */
class ParticulesHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = SfScreen(sw, sh)
        System.arraycopy(PaArt.tiles(sw, sh), 0, s.buf, 0, sw * sh)
        // Trois rangées de briques, dont une entamée.
        val rows = intArrayOf(0, 2, 5)
        var id = 0
        for ((r, tint) in rows.withIndex()) for (c in 0 until 5) {
            if (r == 2 && c in 1..2) continue
            PaArt.paint(s.buf, sw, sh, PaPiece(id++, PaShape.box(c * 24f, 6f + r * 12f, 24f, 12f), if (r == 0 && c == 3) PaCode.HARD else PaCode.NORMAL, tint))
        }
        // La brique fondue : sa pluie, un peu de vapeur, une flammèche de plasma.
        val drop = PaArt.RAMP[5]
        for (k in 0 until 26) s.rect(26 + (k * 11) % 44, 32 + (k * 7) % (sh / 3), 1, 2, drop[3])
        s.disc(46f, 27f, 4f, SfPal.WHITE); s.disc(52f, 25f, 3f, SfPal.PALE); s.disc(41f, 26f, 3f, SfPal.PALE)
        for (k in 0 until 14) s.px(60 + (k * 5) % 9, 24 + (k * 3) % 7, PaArt.PLASMA[k % PaArt.PLASMA.size])
        // La balle et la raquette.
        val by = sh * .5f
        s.disc(78f, by, 4f, SfPal.BLACK); s.disc(78f, by, 3f, SfPal.PALE); s.disc(77f, by - 1f, 1.2f, SfPal.WHITE)
        val py = (sh * .62f).toInt()
        s.rect(40, py, 40, 6, SfPal.BLACK); s.rect(41, py + 1, 38, 4, SfPal.GREY); s.rect(43, py, 34, 1, SfPal.WHITE); s.rect(41, py + 3, 22, 2, SfPal.ORANGE)
        val bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        bmp.setPixels(s.buf, 0, sw, 0, 0, sw, sh)
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), paint)
        bmp.recycle()
        // Bande douce derrière le libellé : aucun texte n'est intégré à l'image.
        paint.shader = LinearGradient(0f, h * .4f, 0f, h, intArrayOf(Color.TRANSPARENT, 0xC00B0B14.toInt(), 0xE60B0B14.toInt()),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .4f, w, h, paint)
    }
}
