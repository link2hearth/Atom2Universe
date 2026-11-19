package com.Atom2Universe.app.games.bulles

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.games.kit.KitPalette
import kotlin.random.Random

/**
 * L'habillage du jeu : un ciel pastel où flottent des nuages, des petites bêtes rondes en guise de
 * bulles, des fiches blanches aux coins très ronds. Deux versions, choisies d'après le thème de
 * l'appli : le jour (bleu ciel qui tourne au rose) et le soir (violet, étoiles et lune).
 */
class BullesSkin(val night: Boolean) {

    val skyTop = if (night) 0xFF272252.toInt() else 0xFFB5E3FF.toInt()
    val skyBottom = if (night) 0xFF6A4486.toInt() else 0xFFFFDDEE.toInt()
    /** Les nuages : du plafond, du lanceur, du décor. */
    val cloud = if (night) 0xFF8E7CC4.toInt() else 0xFFFFFFFF.toInt()
    val ink = if (night) 0xFFFFF4FB.toInt() else 0xFF4B3F66.toInt()
    val soft = if (night) 0xFFCDBFEA.toInt() else 0xFF857A9E.toInt()
    val card = if (night) 0xFF40366F.toInt() else 0xFFFFFFFF.toInt()
    val raised = if (night) 0xFF51458A.toInt() else 0xFFFFF5FA.toInt()
    val outline = if (night) 0xFF7565AE.toInt() else 0xFFE7DAF2.toInt()
    val accent = if (night) 0xFFFF8FBE.toInt() else 0xFFFF6FA8.toInt()
    val accentDeep = ColorUtils.blendARGB(accent, 0xFF5A1F4A.toInt(), 0.3f)
    /** Le plateau : une vitre claire posée sur le ciel. */
    val glass = if (night) 0x33FFFFFF else 0x73FFFFFF
    val glassEdge = if (night) 0x66FFFFFF else 0xE6FFFFFF.toInt()

    /** Les mêmes couleurs au format du kit, pour ses aides (bouton déroulant, fête de fin). */
    val palette = KitPalette(
        isLight = !night,
        background = skyBottom,
        surface = card,
        raised = card,
        text = ink,
        secondary = soft,
        tertiary = ColorUtils.blendARGB(soft, card, 0.4f),
        outline = outline,
        accent = accent,
        accentDim = ColorUtils.blendARGB(card, accent, 0.35f),
    )

    /** Le fond de l'écran : le dégradé du ciel, des nuages le jour, des étoiles et la lune le soir. */
    fun sky(): Drawable = Sky(this)

    private class Sky(private val skin: BullesSkin) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val gradient = Paint()

        override fun onBoundsChange(bounds: Rect) {
            gradient.shader = LinearGradient(0f, bounds.top.toFloat(), 0f, bounds.bottom.toFloat(),
                skin.skyTop, skin.skyBottom, Shader.TileMode.CLAMP)
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            val w = b.width().toFloat()
            val h = b.height().toFloat()
            canvas.drawRect(b, gradient)
            val unit = minOf(w, h)
            if (skin.night) {
                val random = Random(11)
                for (i in 0 until 46) {
                    paint.color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), 60 + random.nextInt(150))
                    canvas.drawCircle(b.left + random.nextFloat() * w, b.top + random.nextFloat() * h * 0.8f,
                        unit * (0.0022f + random.nextFloat() * 0.0034f), paint)
                }
                // Un croissant : un disque clair, mordu par un disque de la couleur du ciel.
                val mx = b.left + w * 0.84f
                val my = b.top + h * 0.12f
                paint.color = 0xFFFFF1C2.toInt()
                canvas.drawCircle(mx, my, unit * 0.055f, paint)
                paint.color = ColorUtils.blendARGB(skin.skyTop, skin.skyBottom, 0.12f)
                canvas.drawCircle(mx + unit * 0.026f, my - unit * 0.014f, unit * 0.047f, paint)
            }
            // Dans un calque : les ronds d'un même nuage se recouvrent sans se voir par transparence.
            canvas.saveLayerAlpha(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
                if (skin.night) 60 else 165)
            paint.color = skin.cloud
            for (i in CLOUDS.indices step 3) {
                cloud(canvas, b.left + CLOUDS[i] * w, b.top + CLOUDS[i + 1] * h, CLOUDS[i + 2] * unit, paint)
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }

    companion object {
        fun from(context: Context) = BullesSkin(!AppearanceStyle.isLight(context))

        /** Position (en fraction de l'écran) et largeur (en fraction du petit côté) des nuages du décor. */
        private val CLOUDS = floatArrayOf(
            0.14f, 0.07f, 0.26f,
            0.72f, 0.19f, 0.2f,
            0.3f, 0.36f, 0.16f,
            0.9f, 0.5f, 0.3f,
            0.08f, 0.66f, 0.24f,
            0.62f, 0.84f, 0.34f,
            0.2f, 0.95f, 0.22f,
        )

        private val box = ThreadLocal<RectF>()

        /** Un nuage de largeur [width], centré en [cx], posé à plat sur la ligne [baseY]. */
        fun cloud(canvas: Canvas, cx: Float, baseY: Float, width: Float, paint: Paint) {
            val rect = box.get() ?: RectF().also { box.set(it) }
            val base = width * 0.2f
            rect.set(cx - width / 2f, baseY - base * 1.1f, cx + width / 2f, baseY)
            canvas.drawRoundRect(rect, base * 0.55f, base * 0.55f, paint)
            canvas.drawCircle(cx - width * 0.26f, baseY - base, width * 0.17f, paint)
            canvas.drawCircle(cx + width * 0.02f, baseY - base * 1.35f, width * 0.24f, paint)
            canvas.drawCircle(cx + width * 0.29f, baseY - base * 0.95f, width * 0.15f, paint)
        }
    }
}
