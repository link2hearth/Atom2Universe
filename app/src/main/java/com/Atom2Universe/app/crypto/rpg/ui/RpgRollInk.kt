package com.Atom2Universe.app.crypto.rpg.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import android.view.View
import androidx.core.graphics.ColorUtils
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules

/**
 * Où le tirage d'un affixe tombe dans sa fourchette, montré par une pastille en tête de sa ligne (26/11/2026, sa
 * demande) : noire au minimum pile, puis tout de suite rouge pourpre, rouge clair, orange, jaune, vert clair, vert
 * foncé en haut ; au maximum, toute en arc-en-ciel, qui tourne (palette revue le 26/11 à sa demande).
 */
internal object RpgRollInk {
    /** Le minimum pile : la pastille noire, hors de la rampe. */
    private const val BLACK = 0xFF000000.toInt()
    /** Rouge pourpre, rouge clair, orange, jaune, vert clair, vert foncé : de juste au-dessus du minimum au maximum. */
    private val STOPS = intArrayOf(0xFF8E1035.toInt(), 0xFFFF4A4A.toInt(), 0xFFFF9A30.toInt(), 0xFFFFE04A.toInt(),
        0xFF8EE85A.toInt(), 0xFF1E8C3A.toInt())
    /** Le tirage le plus haut (valeurs arrondies au dixième : le maximum tombe pile sur [RpgAffix.high]). */
    private const val TOP = 0.999
    /** Le tirage le plus bas, de même : le minimum tombe pile sur [RpgAffix.low]. */
    private const val BOTTOM = 0.001

    /** Où tombe le tirage de l'affixe [i] dans sa fourchette : 0 au plus bas, 1 au plus haut. */
    fun share(item: RpgItem, i: Int): Double = RpgRules.bonusShare(item.kind(i), item.bonusValues[i])

    fun isTop(share: Double) = share >= TOP

    /** La couleur d'un tirage [share]. */
    fun color(share: Double): Int {
        if (share <= BOTTOM) return BLACK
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
