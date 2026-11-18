package com.Atom2Universe.app.games.bulles

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Trois étoiles côte à côte, dont [lit] allumées. [size] = côté d'une étoile, en pixels. */
@SuppressLint("ViewConstructor")
class BullesStars(context: Context, private val size: Int, private val dim: Int) : View(context) {

    var lit = 0
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val star = Path().apply {
        for (i in 0 until 10) {
            val angle = -PI / 2 + PI * i / 5
            val radius = if (i % 2 == 0) 0.5f else 0.21f
            val x = 0.5f + (cos(angle) * radius).toFloat()
            val y = 0.52f + (sin(angle) * radius).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension((size * 3 + GAP * size * 2).toInt(), size)
    }

    override fun onDraw(canvas: Canvas) {
        for (i in 0 until 3) {
            paint.color = if (i < lit) BullesPainter.GOLD else dim
            canvas.save()
            canvas.translate(i * size * (1f + GAP), 0f)
            canvas.scale(size.toFloat(), size.toFloat())
            canvas.drawPath(star, paint)
            canvas.restore()
        }
    }

    private companion object {
        const val GAP = 0.12f
    }
}
