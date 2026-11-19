package com.Atom2Universe.app.games.bulles

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : un coin de plateau au crépuscule, avec les vraies bêtes du jeu et une bulle en vol. */
class BullesHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {
    override fun render(canvas: Canvas, w: Float, h: Float) {
        val palette = KitPalette.artwork(0xFFFF8FBE.toInt())
        val skin = BullesSkin(night = true)
        val painter = BullesPainter()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, h, skin.skyTop, skin.skyBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.color = skin.cloud
        BullesSkin.cloud(canvas, w * 0.2f, h * 0.78f, w * 0.42f, paint)
        BullesSkin.cloud(canvas, w * 0.86f, h * 0.9f, w * 0.5f, paint)

        val board = BullesBoard().apply {
            load(listOf(
                "aabbccddaa",
                "abbccddaa",
                "c.a.bb.d.c",
                "c.a.c.d.c",
                "*..*..*..*",
            ))
        }
        // Six bulles de large : on ne montre que le milieu du plateau.
        val cell = w / 6f
        val left = (w - BullesBoard.WIDTH * cell) / 2f
        val top = -0.25f * cell
        for (row in 0 until 5) for (col in 0 until board.width(row)) {
            val kind = board[row, col]
            if (kind != BullesBoard.EMPTY) painter.draw(canvas, left + board.x(row, col) * cell, top + board.y(row) * cell, cell / 2f, kind)
        }
        // La bulle tirée et son sillage de points.
        for (i in 1..3) {
            val x = w * (0.5f + 0.035f * i)
            val y = h * (0.86f - 0.075f * i)
            paint.color = 0xE6FFFFFF.toInt()
            canvas.drawCircle(x, y, cell * 0.1f, paint)
            paint.color = painter.color(BullesPainter.BUNNY)
            canvas.drawCircle(x, y, cell * 0.07f, paint)
        }
        painter.draw(canvas, w * 0.66f, h * 0.56f, cell / 2f, BullesPainter.BUNNY, mood = BullesPainter.HAPPY)

        // Même réserve sombre sous le titre que les autres tuiles illustrées.
        val shade = Paint().apply {
            shader = LinearGradient(0f, h * .55f, 0f, h, Color.TRANSPARENT,
                palette.withAlpha(palette.background, 0.93f), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, h * .55f, w, h, shade)
    }
}
