package com.Atom2Universe.app.games.pixel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader

/**
 * Les tuiles du hub des jeux en pixel art : une scène dessinée par le jeu dans un petit [PxScreen],
 * agrandie sans lissage sur toute la tuile, puis une bande sombre sous le libellé.
 */
object PxTile {
    /** Pose sur toute la tuile la zone ([sw] × [sh]) de [s] qui commence en ([ox], [oy]). */
    fun draw(canvas: Canvas, s: PxScreen, w: Float, h: Float, ox: Int = 0, oy: Int = 0, sw: Int = s.w, sh: Int = s.h) {
        val bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        bmp.setPixels(s.buf, oy * s.w + ox, s.w, 0, 0, sw, sh)
        canvas.drawBitmap(bmp, Rect(0, 0, sw, sh), RectF(0f, 0f, w, h), Paint().apply { isFilterBitmap = false })
        bmp.recycle()
    }

    /** Bande douce derrière le libellé, à partir de [from] (part de la hauteur) : aucun texte n'est intégré à l'image. */
    fun labelBand(canvas: Canvas, w: Float, h: Float, from: Float) {
        val paint = Paint()
        paint.shader = LinearGradient(0f, h * from, 0f, h, intArrayOf(Color.TRANSPARENT, 0xC00B0B14.toInt(), 0xE60B0B14.toInt()),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * from, w, h, paint)
    }
}
