package com.Atom2Universe.app.crypto.rpg.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.SparseArray
import android.util.TypedValue
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.Atom2Universe.app.R
import com.Atom2Universe.app.games.kit.KitPalette

/**
 * Un nom écrit dans l'écriture de son set (28/11/2026, sa demande : « chaque set reconnaissable rien qu'à la façon
 * dont il est écrit », à la place de la couleur de la rareté) : la police, la couleur et l'effet de [RpgSetLooks].
 * La couleur est assez contrastée sur le fond [background] ; le halo et l'ombre se font plus discrets sur un fond clair.
 */
internal class RpgSetLabel(context: Context) : AppCompatTextView(context) {
    private var effect = RpgSetLooks.PLAIN
    private var ink = 0
    private var ink2 = 0
    /** Vrai pendant le dessin du contour : changer de couleur n'y redemande pas de dessin. */
    private var drawing = false

    /** Écrit [text] dans l'écriture du set [set], à la taille [sp] (agrandie pour les polices qui écrivent petit). */
    fun show(text: CharSequence, set: Int, sp: Float, background: Int) {
        val font = RpgSetLooks.FONTS[set]
        typeface = typeface(context, font)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * (SCALE[font] ?: 1f))
        ink = KitPalette.ensureContrast(RpgSetLooks.INK[set], background, 4.5)
        effect = RpgSetLooks.EFFECT[set]
        val light = ColorUtils.calculateLuminance(background) > .4
        ink2 = RpgSetLooks.INK2[set].let { c ->
            when (effect) {
                RpgSetLooks.GRAD -> KitPalette.ensureContrast(c, background, 3.0)
                RpgSetLooks.GLOW -> if (light) ColorUtils.setAlphaComponent(c, 0x90) else c or (0xFF shl 24)
                else -> c or (0xFF shl 24)
            }
        }
        val dp = resources.displayMetrics.density
        when (effect) {
            RpgSetLooks.GLOW -> setShadowLayer((if (light) 3f else 5f) * dp, 0f, 0f, ink2)
            RpgSetLooks.SHADOW -> setShadowLayer(1.5f * dp, 1.2f * dp, 1.2f * dp, if (light) 0x55000000 else 0xC0000000.toInt())
            else -> setShadowLayer(0f, 0f, 0f, 0)
        }
        // Le halo déborde des lettres : un peu de place autour pour qu'il ne soit pas coupé.
        val pad = if (effect == RpgSetLooks.GLOW || effect == RpgSetLooks.OUTLINE) (3f * dp).toInt() else 0
        setPadding(pad, 0, pad, 0)
        setTextColor(ink)
        this.text = text
        shade()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        shade()
    }

    /** Le dégradé, du haut des lettres au bas. */
    private fun shade() {
        paint.shader = if (effect != RpgSetLooks.GRAD || height == 0) null
        else LinearGradient(0f, paddingTop.toFloat(), 0f, (height - paddingBottom).toFloat(), ink, ink2, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        if (effect != RpgSetLooks.OUTLINE) { super.onDraw(canvas); return }
        // Le contour : le texte dessiné une fois en trait épais de la seconde couleur, puis plein par-dessus.
        drawing = true
        setTextColor(ink2)
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = textSize * .14f
        super.onDraw(canvas)
        setTextColor(ink)
        paint.style = Paint.Style.FILL
        super.onDraw(canvas)
        drawing = false
    }

    override fun invalidate() { if (!drawing) super.invalidate() }

    companion object {
        private val typefaces = SparseArray<Typeface>()

        /** Les polices à graisse variable, écrites un peu plus grasses (sinon trop fines à côté des autres). */
        private val VARIABLE = setOf(R.font.rpg_set_cinzel, R.font.rpg_set_caveat, R.font.rpg_set_orbitron, R.font.rpg_set_grenzegotisch)

        /** Les polices qui écrivent plus petit ou plus grand que les autres, ramenées à la même taille à l'œil. */
        private val SCALE = mapOf(
            R.font.rpg_set_greatvibes to 1.25f, R.font.rpg_set_caveat to 1.18f, R.font.rpg_set_jimnightshade to 1.15f,
            R.font.rpg_set_kalam to 1.02f, R.font.rpg_set_orbitron to .88f, R.font.rpg_set_audiowide to .9f,
            R.font.rpg_set_rye to .9f, R.font.rpg_set_sancreek to .95f, R.font.rpg_set_eater to .9f,
            R.font.rpg_set_cinzeldecorative to .95f, R.font.rpg_set_cinzel to .97f,
        )

        fun typeface(context: Context, font: Int): Typeface = typefaces[font] ?: run {
            val base = ResourcesCompat.getFont(context, font) ?: Typeface.DEFAULT
            val tf = if (font in VARIABLE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Typeface.create(base, 600, false) else base
            typefaces.put(font, tf)
            tf
        }
    }
}
