package com.Atom2Universe.app.games.bulles

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : un coin de plateau, avec les vraies bulles du jeu et une bulle en vol. */
class BullesHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {
    override fun render(canvas: Canvas, w: Float, h: Float) {
        val palette = KitPalette.artwork(0xFF5AA9FF.toInt())
        val painter = BullesPainter(palette)
        canvas.drawColor(palette.background)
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
        val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.withAlpha(painter.color(1), 0.8f) }
        for (i in 1..3) canvas.drawCircle(w * (0.5f + 0.035f * i), h * (0.86f - 0.075f * i), cell * 0.07f, dots)
        painter.draw(canvas, w * 0.66f, h * 0.56f, cell / 2f, 1)

        // Même réserve sombre sous le titre que les autres tuiles illustrées.
        val shade = Paint().apply {
            shader = LinearGradient(0f, h * .55f, 0f, h, Color.TRANSPARENT,
                palette.withAlpha(palette.background, 0.93f), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, h * .55f, w, h, shade)
    }
}
