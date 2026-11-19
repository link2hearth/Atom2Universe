package com.Atom2Universe.app.games.bulles

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils

/**
 * Le dessin d'une bulle : une petite bête ronde par couleur, pour les distinguer sans compter sur
 * la teinte seule (ourson corail, lapin bleu aux oreilles tombantes, poussin jaune, grenouille
 * verte, chat violet, cochon rose). Le losange est une bulle de verre qui porte un losange doré.
 *
 * Tout est dessiné en code, dans un repère où la bulle a un rayon de 1. Les couleurs sont celles
 * du jeu, les mêmes de jour comme de nuit. Sert au plateau, aux menus et à la tuile du hub.
 */
class BullesPainter {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()

    private val shaders = Array(BullesBoard.COLORS) {
        RadialGradient(-0.3f, -0.42f, 1.55f, intArrayOf(LIGHT[it], BODY[it], DEEP[it]),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    }

    fun color(kind: Int): Int = if (kind in BODY.indices) BODY[kind] else GOLD
    /** La même couleur en plus sombre et en plus claire, pour un trait lisible sur fond clair ou sombre. */
    fun deep(kind: Int): Int = if (kind in DEEP.indices) DEEP[kind] else GOLD_DEEP
    fun light(kind: Int): Int = if (kind in LIGHT.indices) LIGHT[kind] else GOLD_LIGHT

    /** Une bulle de rayon [radius] centrée en ([x], [y]) ; [alpha] de 0 à 1 ; [mood] = son expression. */
    fun draw(canvas: Canvas, x: Float, y: Float, radius: Float, kind: Int, alpha: Float = 1f, mood: Int = OPEN) {
        val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
        if (a == 0 || radius <= 0f) return
        val reach = radius * REACH
        val layered = a < 255
        if (layered) canvas.saveLayerAlpha(x - reach, y - reach, x + reach, y + reach, a) else canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius, radius)
        if (kind == BullesBoard.GEM) gem(canvas) else critter(canvas, kind, mood)
        canvas.restore()
    }

    private fun critter(c: Canvas, kind: Int, mood: Int) {
        val deep = DEEP[kind]
        // Ce qui dépasse derrière la tête.
        when (kind) {
            BEAR -> for (s in SIDES) {
                fill.color = deep
                c.drawCircle(s * 0.6f, -0.62f, 0.28f, fill)
                fill.color = LIGHT[kind]
                c.drawCircle(s * 0.6f, -0.62f, 0.14f, fill)
            }
            CHICK -> {
                fill.color = deep
                for (s in intArrayOf(-1, 0, 1)) {
                    c.save()
                    c.rotate(s * 28f, 0f, -0.78f)
                    rect.set(-0.08f, -1.1f, 0.08f, -0.74f)
                    c.drawOval(rect, fill)
                    c.restore()
                }
            }
            FROG -> {
                fill.color = BODY[kind]
                stroke.color = deep
                stroke.strokeWidth = 0.05f
                for (s in SIDES) {
                    c.drawCircle(s * 0.42f, -0.6f, 0.31f, fill)
                    c.drawCircle(s * 0.42f, -0.6f, 0.31f, stroke)
                }
            }
            CAT -> ears(c, CAT_EAR, CAT_EAR_IN, deep, 0xFFFFC2DC.toInt())
            PIG -> ears(c, PIG_EAR, null, deep, 0)
        }

        // La tête : un dégradé rond, un liseré plus sombre.
        fill.shader = shaders[kind]
        c.drawCircle(0f, 0f, HEAD, fill)
        fill.shader = null
        stroke.color = ColorUtils.setAlphaComponent(deep, 150)
        stroke.strokeWidth = 0.05f
        c.drawCircle(0f, 0f, HEAD - 0.025f, stroke)

        // Les joues.
        fill.color = BLUSH
        for (s in SIDES) {
            rect.set(s * 0.55f - 0.15f, 0.16f, s * 0.55f + 0.15f, 0.36f)
            c.drawOval(rect, fill)
        }

        when (kind) {
            BEAR -> {
                fill.color = 0xFFFFE8DC.toInt()
                rect.set(-0.33f, 0.02f, 0.33f, 0.5f)
                c.drawOval(rect, fill)
                eyes(c, 0.36f, -0.1f, mood)
                fill.color = INK
                rect.set(-0.1f, 0.08f, 0.1f, 0.22f)
                c.drawOval(rect, fill)
                mouth(c, 0.3f, mood)
            }
            BUNNY -> {
                // Les oreilles tombantes, par-dessus la tête.
                for (s in SIDES) {
                    c.save()
                    c.rotate(s * -9f, s * 0.72f, -0.5f)
                    fill.color = deep
                    rect.set(s * 0.74f - 0.2f, -0.6f, s * 0.74f + 0.2f, 0.42f)
                    c.drawOval(rect, fill)
                    fill.color = 0xFFFFD3E6.toInt()
                    rect.set(s * 0.74f - 0.09f, -0.42f, s * 0.74f + 0.09f, 0.28f)
                    c.drawOval(rect, fill)
                    c.restore()
                }
                eyes(c, 0.27f, -0.06f, mood)
                fill.color = 0xFFFF7FA8.toInt()
                rect.set(-0.07f, 0.1f, 0.07f, 0.2f)
                c.drawOval(rect, fill)
                mouth(c, 0.26f, mood)
                if (mood != HAPPY) {
                    fill.color = WHITE
                    rect.set(-0.09f, 0.33f, 0.09f, 0.5f)
                    c.drawRoundRect(rect, 0.03f, 0.03f, fill)
                    stroke.color = INK
                    stroke.strokeWidth = 0.025f
                    c.drawLine(0f, 0.35f, 0f, 0.48f, stroke)
                }
            }
            CHICK -> {
                eyes(c, 0.36f, -0.08f, mood)
                fill.color = 0xFFFF8A3D.toInt()
                c.drawPath(if (mood == HAPPY) BEAK_OPEN else BEAK, fill)
            }
            FROG -> {
                // Les yeux sont dans les deux bosses du haut.
                for (s in SIDES) {
                    if (mood == OPEN) {
                        fill.color = WHITE
                        c.drawCircle(s * 0.42f, -0.6f, 0.2f, fill)
                        fill.color = INK
                        c.drawCircle(s * 0.42f, -0.58f, 0.11f, fill)
                        fill.color = WHITE
                        c.drawCircle(s * 0.42f - 0.04f, -0.62f, 0.04f, fill)
                    } else lid(c, s * 0.42f, -0.58f, 0.14f, mood)
                }
                stroke.color = INK
                stroke.strokeWidth = 0.06f
                rect.set(-0.42f, -0.2f, 0.42f, 0.38f)
                if (mood == HAPPY) {
                    fill.color = MOUTH
                    rect.set(-0.3f, -0.08f, 0.3f, 0.44f)
                    c.drawArc(rect, 0f, 180f, true, fill)
                } else c.drawArc(rect, 25f, 130f, false, stroke)
            }
            CAT -> {
                eyes(c, 0.34f, -0.06f, mood)
                fill.color = 0xFFFF7FA8.toInt()
                c.drawPath(CAT_NOSE, fill)
                stroke.color = INK
                stroke.strokeWidth = 0.05f
                if (mood == HAPPY) mouth(c, 0.3f, mood)
                else for (s in SIDES) {
                    rect.set(s * 0.11f - 0.11f, 0.12f, s * 0.11f + 0.11f, 0.34f)
                    c.drawArc(rect, 10f, 160f, false, stroke)
                }
                stroke.color = ColorUtils.setAlphaComponent(INK, 150)
                stroke.strokeWidth = 0.035f
                for (s in SIDES) {
                    c.drawLine(s * 0.5f, 0.1f, s * 0.82f, 0.04f, stroke)
                    c.drawLine(s * 0.5f, 0.2f, s * 0.8f, 0.24f, stroke)
                }
            }
            PIG -> {
                eyes(c, 0.36f, -0.14f, mood)
                fill.color = 0xFFFF6FB2.toInt()
                rect.set(-0.28f, 0.0f, 0.28f, 0.36f)
                c.drawOval(rect, fill)
                fill.color = 0xFFB8346F.toInt()
                for (s in SIDES) {
                    rect.set(s * 0.1f - 0.045f, 0.1f, s * 0.1f + 0.045f, 0.26f)
                    c.drawOval(rect, fill)
                }
                mouth(c, 0.46f, mood, 0.1f)
            }
        }

        gloss(c)
    }

    private fun ears(c: Canvas, outer: Path, inner: Path?, color: Int, innerColor: Int) {
        for (s in SIDES) {
            c.save()
            c.scale(s.toFloat(), 1f)
            fill.color = color
            c.drawPath(outer, fill)
            stroke.color = color
            stroke.strokeWidth = 0.1f
            c.drawPath(outer, stroke)
            if (inner != null) {
                fill.color = innerColor
                c.drawPath(inner, fill)
            }
            c.restore()
        }
    }

    private fun eyes(c: Canvas, ex: Float, ey: Float, mood: Int) {
        for (s in SIDES) {
            if (mood == OPEN) {
                fill.color = INK
                c.drawCircle(s * ex, ey, 0.115f, fill)
                fill.color = WHITE
                c.drawCircle(s * ex - 0.04f, ey - 0.045f, 0.045f, fill)
            } else lid(c, s * ex, ey, 0.12f, mood)
        }
    }

    /** Un œil fermé : en « u » pour un clignement, en « ^ » pour la joie. */
    private fun lid(c: Canvas, x: Float, y: Float, size: Float, mood: Int) {
        stroke.color = INK
        stroke.strokeWidth = 0.065f
        rect.set(x - size, y - size, x + size, y + size)
        if (mood == HAPPY) {
            rect.offset(0f, size * 0.5f)
            c.drawArc(rect, 205f, 130f, false, stroke)
        } else {
            rect.offset(0f, -size * 0.5f)
            c.drawArc(rect, 25f, 130f, false, stroke)
        }
    }

    private fun mouth(c: Canvas, y: Float, mood: Int, half: Float = 0.13f) {
        if (mood == HAPPY) {
            fill.color = MOUTH
            rect.set(-half * 1.2f, y - half * 1.3f, half * 1.2f, y + half * 1.3f)
            c.drawArc(rect, 0f, 180f, true, fill)
        } else {
            stroke.color = INK
            stroke.strokeWidth = 0.05f
            rect.set(-half, y - half, half, y + half * 0.6f)
            c.drawArc(rect, 20f, 140f, false, stroke)
        }
    }

    /** Le reflet de bulle, en haut à gauche. */
    private fun gloss(c: Canvas) {
        stroke.color = 0x8CFFFFFF.toInt()
        stroke.strokeWidth = 0.09f
        rect.set(-0.68f, -0.68f, 0.68f, 0.68f)
        c.drawArc(rect, 198f, 44f, false, stroke)
        fill.color = 0x8CFFFFFF.toInt()
        c.drawCircle(-0.2f, -0.69f, 0.045f, fill)
    }

    private fun gem(c: Canvas) {
        fill.color = 0x66FFFFFF
        c.drawCircle(0f, 0f, HEAD, fill)
        stroke.color = 0xFFB9A7E8.toInt()
        stroke.strokeWidth = 0.07f
        c.drawCircle(0f, 0f, HEAD - 0.035f, stroke)
        stroke.color = 0xB3FFFFFF.toInt()
        stroke.strokeWidth = 0.04f
        c.drawCircle(0f, 0f, HEAD - 0.1f, stroke)
        fill.color = GOLD
        c.drawPath(DIAMOND, fill)
        fill.color = GOLD_LIGHT
        c.drawPath(DIAMOND_FACET, fill)
        stroke.color = GOLD_DEEP
        stroke.strokeWidth = 0.05f
        c.drawPath(DIAMOND, stroke)
        gloss(c)
    }

    companion object {
        const val OPEN = 0
        const val BLINK = 1
        const val HAPPY = 2
        const val MOODS = 3

        const val BEAR = 0
        const val BUNNY = 1
        const val CHICK = 2
        const val FROG = 3
        const val CAT = 4
        const val PIG = 5

        /** Jusqu'où le dessin dépasse du rayon de la bulle (oreilles, houppette). */
        const val REACH = 1.25f
        private const val HEAD = 0.9f

        const val GOLD = 0xFFFFC53D.toInt()
        const val GOLD_LIGHT = 0xFFFFE9A6.toInt()
        const val GOLD_DEEP = 0xFFD98A12.toInt()
        private const val INK = 0xFF3A2A4D.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val BLUSH = 0x70FF5C8A
        private const val MOUTH = 0xFF8A3352.toInt()
        private val SIDES = intArrayOf(-1, 1)

        /** Corail, bleu, jaune, vert, violet, rose. */
        private val BODY = intArrayOf(
            0xFFFF7A5C.toInt(), 0xFF5CB4FF.toInt(), 0xFFFFD34D.toInt(),
            0xFF6FD68A.toInt(), 0xFFB08CFF.toInt(), 0xFFFF94CC.toInt(),
        )
        private val LIGHT = IntArray(BODY.size) { ColorUtils.blendARGB(BODY[it], WHITE, 0.5f) }
        private val DEEP = IntArray(BODY.size) { ColorUtils.blendARGB(BODY[it], 0xFF46205A.toInt(), 0.34f) }

        private fun outline(vararg xy: Float): Path = Path().apply {
            for (i in xy.indices step 2) if (i == 0) moveTo(xy[i], xy[i + 1]) else lineTo(xy[i], xy[i + 1])
            close()
        }

        // Tracés du côté gauche ; le droit est leur miroir.
        private val CAT_EAR = outline(-0.8f, -0.36f, -0.74f, -0.98f, -0.24f, -0.78f)
        private val CAT_EAR_IN = outline(-0.7f, -0.52f, -0.67f, -0.84f, -0.42f, -0.74f)
        private val PIG_EAR = outline(-0.76f, -0.46f, -0.6f, -0.94f, -0.26f, -0.76f)
        private val CAT_NOSE = outline(-0.07f, 0.06f, 0.07f, 0.06f, 0f, 0.15f)
        private val BEAK = outline(-0.15f, 0.12f, 0f, 0.05f, 0.15f, 0.12f, 0f, 0.3f)
        private val BEAK_OPEN = outline(-0.17f, 0.1f, 0f, 0.02f, 0.17f, 0.1f, 0f, 0.4f)
        private val DIAMOND = outline(0f, -0.5f, 0.38f, 0f, 0f, 0.5f, -0.38f, 0f)
        private val DIAMOND_FACET = outline(0f, -0.5f, 0.38f, 0f, 0f, -0.08f, -0.38f, 0f)
    }
}
