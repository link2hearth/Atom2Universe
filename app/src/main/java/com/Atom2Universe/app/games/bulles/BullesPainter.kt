package com.Atom2Universe.app.games.bulles

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.Atom2Universe.app.games.kit.KitPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Le dessin d'une bulle, en formes simples : un disque de couleur, un reflet, et au centre une
 * petite forme propre à chaque couleur (pour les distinguer sans compter sur la teinte seule).
 * Le losange est une bulle neutre qui porte un losange doré.
 *
 * Sert au plateau comme à la tuile du hub ; les couleurs viennent de la palette du thème.
 */
class BullesPainter(palette: KitPalette) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val body = IntArray(BullesBoard.COLORS) { palette.piece(HUES[it]) }
    private val rim = IntArray(BullesBoard.COLORS) { palette.blend(body[it], 0xFF000000.toInt(), 0.28f) }
    private val mark = IntArray(BullesBoard.COLORS) { palette.blend(body[it], 0xFF000000.toInt(), 0.34f) }
    private val gemBody = palette.blend(palette.surface, palette.text, 0.22f)
    private val gemRim = palette.blend(palette.surface, palette.text, 0.5f)

    fun color(kind: Int): Int = if (kind in body.indices) body[kind] else GOLD

    /** Une bulle de rayon [radius] centrée en ([x], [y]) ; [alpha] de 0 à 1. */
    fun draw(canvas: Canvas, x: Float, y: Float, radius: Float, kind: Int, alpha: Float = 1f) {
        val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
        if (a == 0 || radius <= 0f) return
        val gem = kind == BullesBoard.GEM
        val r = radius * 0.95f
        fill.color = if (gem) gemBody else body[kind]
        fill.alpha = a
        canvas.drawCircle(x, y, r, fill)
        stroke.color = if (gem) gemRim else rim[kind]
        stroke.alpha = a
        stroke.strokeWidth = radius * 0.09f
        canvas.drawCircle(x, y, r - stroke.strokeWidth / 2f, stroke)

        fill.color = if (gem) GOLD else mark[kind]
        fill.alpha = a
        canvas.save()
        canvas.translate(x, y)
        val s = radius * (if (gem) 0.56f else 0.4f)
        canvas.scale(s, s)
        canvas.drawPath(if (gem) DIAMOND else MARKS[kind], fill)
        canvas.restore()

        fill.color = 0xFFFFFFFF.toInt()
        fill.alpha = (a * 0.38f).toInt()
        canvas.drawCircle(x - radius * 0.34f, y - radius * 0.36f, radius * 0.17f, fill)
    }

    companion object {
        const val GOLD = 0xFFFFC53D.toInt()

        /** Les teintes de la palette pour les six couleurs : rouge, bleu, jaune, vert, violet, rose. */
        private val HUES = intArrayOf(0, 5, 2, 3, 6, 7)

        private fun polygon(sides: Int, start: Double, inner: Float = 0f): Path = Path().apply {
            val count = if (inner > 0f) sides * 2 else sides
            for (i in 0 until count) {
                val angle = start + 2 * PI * i / count
                val radius = if (inner > 0f && i % 2 == 1) inner else 1f
                val px = (cos(angle) * radius).toFloat()
                val py = (sin(angle) * radius).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }

        private val DIAMOND = Path().apply {
            moveTo(0f, -1f); lineTo(0.72f, 0f); lineTo(0f, 1f); lineTo(-0.72f, 0f); close()
        }

        private fun outline(vararg xy: Float): Path = Path().apply {
            for (i in xy.indices step 2) if (i == 0) moveTo(xy[i], xy[i + 1]) else lineTo(xy[i], xy[i + 1])
            close()
        }

        /** Rond, carré, triangle, croix, étoile, hexagone. */
        private val MARKS = arrayOf(
            Path().apply { addCircle(0f, 0f, 0.8f, Path.Direction.CW) },
            polygon(4, PI / 4),
            polygon(3, -PI / 2),
            outline(-0.32f, -0.95f, 0.32f, -0.95f, 0.32f, -0.32f, 0.95f, -0.32f, 0.95f, 0.32f, 0.32f, 0.32f,
                0.32f, 0.95f, -0.32f, 0.95f, -0.32f, 0.32f, -0.95f, 0.32f, -0.95f, -0.32f, -0.32f, -0.32f),
            polygon(5, -PI / 2, inner = 0.45f),
            polygon(6, 0.0),
        )
    }
}
