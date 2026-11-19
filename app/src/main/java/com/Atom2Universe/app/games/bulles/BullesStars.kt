package com.Atom2Universe.app.games.bulles

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Trois étoiles dodues côte à côte, dont [lit] allumées. [size] = côté d'une étoile, en pixels. */
@SuppressLint("ViewConstructor")
class BullesStars(context: Context, private val size: Int, private val dim: Int) : View(context) {

    var lit = 0
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    /** Avancement de l'entrée en scène ([popIn]) : 1 = toutes les étoiles en place. */
    private var shown = 1f
    private var animator: ValueAnimator? = null
    private val bounce = OvershootInterpolator(2.6f)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        pathEffect = CornerPathEffect(0.09f)
    }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.06f
        strokeJoin = Paint.Join.ROUND
        pathEffect = CornerPathEffect(0.09f)
        color = BullesPainter.GOLD_DEEP
    }
    private val star = Path().apply {
        for (i in 0 until 10) {
            val angle = -PI / 2 + PI * i / 5
            val radius = if (i % 2 == 0) 0.46f else 0.24f
            val x = 0.5f + (cos(angle) * radius).toFloat()
            val y = 0.52f + (sin(angle) * radius).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** Les étoiles allumées arrivent l'une après l'autre en rebondissant. */
    fun popIn() {
        animator?.cancel()
        shown = 0f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 900L
            startDelay = 200L
            addUpdateListener {
                shown = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        shown = 1f
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension((size * 3 + GAP * size * 2).toInt(), size)
    }

    override fun onDraw(canvas: Canvas) {
        for (i in 0 until 3) {
            canvas.save()
            canvas.translate(i * size * (1f + GAP), 0f)
            canvas.scale(size.toFloat(), size.toFloat())
            // L'étoile du milieu est un peu plus haute : une petite guirlande.
            if (i == 1) canvas.translate(0f, -0.04f) else canvas.translate(0f, 0.04f)
            val on = i < lit
            val t = if (on) ((shown * 3f - i * 0.8f) / 1.4f).coerceIn(0f, 1f) else 1f
            if (on && t < 1f) {
                paint.shader = null
                paint.color = dim
                canvas.drawPath(star, paint)
                val s = bounce.getInterpolation(t)
                canvas.scale(s, s, 0.5f, 0.52f)
            }
            if (on) {
                paint.shader = GLOW
                canvas.drawPath(star, paint)
                canvas.drawPath(star, edge)
            } else {
                paint.shader = null
                paint.color = dim
                canvas.drawPath(star, paint)
            }
            canvas.restore()
        }
    }

    private companion object {
        const val GAP = 0.1f
        val GLOW = LinearGradient(0f, 0f, 0f, 1f, BullesPainter.GOLD_LIGHT, BullesPainter.GOLD, Shader.TileMode.CLAMP)
    }
}

/** Une petite bête du jeu, toute seule : pour les titres, les buts et la fiche de fin. */
@SuppressLint("ViewConstructor")
class BullesFace(context: Context, private val size: Int) : View(context) {

    private val painter = BullesPainter()

    var kind = BullesPainter.CAT
        set(value) {
            if (field != value) { field = value; invalidate() }
        }
    var mood = BullesPainter.OPEN
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(size, size)

    override fun onDraw(canvas: Canvas) {
        painter.draw(canvas, size / 2f, size * 0.54f, size / (2f * BullesPainter.REACH) * 1.08f, kind, mood = mood)
    }
}

/** L'avancement vers le but du niveau : une barre ronde qui se remplit. */
@SuppressLint("ViewConstructor")
class BullesProgress(context: Context, private val skin: BullesSkin) : View(context) {

    /** De 0 à 1. */
    var fraction = 0f
        set(value) {
            val v = value.coerceIn(0f, 1f)
            if (field != v) { field = v; invalidate() }
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        paint.shader = null
        paint.color = skin.outline
        box.set(0f, 0f, w, h)
        canvas.drawRoundRect(box, h / 2f, h / 2f, paint)
        if (fraction <= 0f) return
        box.right = maxOf(h, w * fraction)
        paint.shader = LinearGradient(0f, 0f, box.right, 0f, BullesPainter.GOLD, skin.accent, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(box, h / 2f, h / 2f, paint)
        paint.shader = null
        paint.color = 0x66FFFFFF
        box.set(h * 0.5f, h * 0.2f, box.right - h * 0.5f, h * 0.42f)
        if (box.width() > 0f) canvas.drawRoundRect(box, h, h, paint)
    }
}
