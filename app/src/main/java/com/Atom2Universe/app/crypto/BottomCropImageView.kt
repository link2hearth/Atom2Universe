package com.Atom2Universe.app.crypto

import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView

/** Où l'image se pose sur la page. */
enum class ImageFit {
    /** Bas de l'image collé en bas de la vue. */
    BOTTOM,
    /** Image centrée verticalement dans toute la vue. */
    CENTER,
    /** Image entière, centrée dans la zone que les bandes de jeu (clicker, Aventure) ne recouvrent pas. */
    FREE
}

/**
 * ImageView qui affiche l'image entière (fit-inside, barres noires si besoin) selon un [ImageFit].
 * En mode FREE, [setFit] reçoit la hauteur recouverte en haut et en bas.
 */
class BottomCropImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private var fit = ImageFit.BOTTOM
    private var coveredTop = 0
    private var coveredBottom = 0

    init {
        scaleType = ScaleType.MATRIX
    }

    fun setFit(mode: ImageFit, top: Int = 0, bottom: Int = 0) {
        val topNow = if (mode == ImageFit.FREE) top.coerceAtLeast(0) else 0
        val bottomNow = if (mode == ImageFit.FREE) bottom.coerceAtLeast(0) else 0
        if (fit == mode && coveredTop == topNow && coveredBottom == bottomNow) return
        fit = mode
        coveredTop = topNow
        coveredBottom = bottomNow
        applyCropMatrix()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyCropMatrix()
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        applyCropMatrix()
    }

    private fun applyCropMatrix() {
        val d = drawable ?: return
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        if (viewW <= 0f || viewH <= 0f) return
        val imgW = d.intrinsicWidth.toFloat()
        val imgH = d.intrinsicHeight.toFloat()
        if (imgW <= 0f || imgH <= 0f) return

        // Zone disponible : toute la vue, sauf en mode FREE où les bandes de jeu en retirent le haut et le bas.
        val top = coveredTop.toFloat().coerceAtMost(viewH - 1f)
        val areaH = (viewH - top - coveredBottom).coerceAtLeast(1f)
        // minOf = fit-inside, l'image est affichée entièrement (barres noires si nécessaire)
        val scale = minOf(viewW / imgW, areaH / imgH)
        val scaledW = imgW * scale
        val scaledH = imgH * scale

        val dx = (viewW - scaledW) / 2f
        val dy = when (fit) {
            ImageFit.BOTTOM -> viewH - scaledH
            ImageFit.CENTER -> (viewH - scaledH) / 2f
            ImageFit.FREE -> top + (areaH - scaledH) / 2f
        }

        val m = Matrix()
        m.setScale(scale, scale)
        m.postTranslate(dx, dy)
        imageMatrix = m
    }
}
