package com.Atom2Universe.app.crypto.rpg.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import android.view.View
import androidx.core.graphics.ColorUtils
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem

/**
 * Où le tirage d'un affixe tombe dans sa fourchette, montré par une pastille en tête de sa ligne (26/11/2026, sa
 * demande) : blanche au plus bas, puis bleue, verte, jaune, orange, rouge en haut ; au maximum, toute en
 * arc-en-ciel, qui tourne.
 */
internal object RpgRollInk {
    /** Blanc, bleu, vert, jaune, orange, rouge : de 0 à 1 par cinquièmes (26/11, palette élargie à sa demande). */
    private val STOPS = intArrayOf(0xFFFFFFFF.toInt(), 0xFF4A8CFF.toInt(), 0xFF4CD964.toInt(), 0xFFFFE04A.toInt(),
        0xFFFF9A30.toInt(), 0xFFFF2B2B.toInt())
    /** Le tirage le plus haut (valeurs arrondies au dixième : le maximum tombe pile sur [RpgAffix.high]). */
    private const val TOP = 0.999

    /** Où tombe le tirage de l'affixe [i] dans sa fourchette : 0 au plus bas, 1 au plus haut. */
    fun share(item: RpgItem, i: Int): Double {
        val kind = item.kind(i)
        return ((item.bonusValues[i] - kind.low) / (kind.high - kind.low)).coerceIn(0.0, 1.0)
    }

    fun isTop(share: Double) = share >= TOP

    /** La couleur d'un tirage [share]. */
    fun color(share: Double): Int {
        val pos = (share.coerceIn(0.0, 1.0) * (STOPS.size - 1)).toFloat()
        val k = pos.toInt().coerceAtMost(STOPS.size - 2)
        return ColorUtils.blendARGB(STOPS[k], STOPS[k + 1], pos - k)
    }
}

/**
 * La pastille d'un tirage ([RpgRollInk]). Un fin cercle [outline] la garde visible sur un fond clair. Au maximum, ses
 * couleurs ne tournent que quand elle est à l'écran.
 */
internal class RpgRollDot(context: Context, share: Double, outline: Int) : View(context) {
    private val top = RpgRollInk.isTop(share)
    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RpgRollInk.color(share) }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = outline
        strokeWidth = density
    }
    /** Au maximum, l'arc-en-ciel de la pastille, fait une fois au premier dessin puis seulement tourné. */
    private var rainbow: SweepGradient? = null
    private val matrix = Matrix()
    private var angle = 0f
    /** 30 images par seconde suffisent à un si petit cercle : deux fois moins de dessins qu'en suivant l'écran. */
    private val spin = object : Runnable {
        override fun run() { angle = (angle + 6f) % 360f; invalidate(); postOnAnimationDelayed(this, 33L) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (top) postOnAnimation(spin) }
    override fun onDetachedFromWindow() { removeCallbacks(spin); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy) - ring.strokeWidth / 2f
        if (top) {
            val sweep = rainbow ?: SweepGradient(cx, cy, RAINBOW, null).also { rainbow = it; fill.shader = it }
            matrix.setRotate(angle, cx, cy)
            sweep.setLocalMatrix(matrix)
        }
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, ring)
    }

    private companion object {
        /** Rouge, jaune, vert, cyan, bleu, violet, et retour au rouge pour boucler sans couture. */
        val RAINBOW = intArrayOf(0xFFFF3B3B.toInt(), 0xFFFFE04A.toInt(), 0xFF4CE06A.toInt(), 0xFF3FD8FF.toInt(),
            0xFF4A6BFF.toInt(), 0xFFC45CFF.toInt(), 0xFFFF3B3B.toInt())
    }
}
