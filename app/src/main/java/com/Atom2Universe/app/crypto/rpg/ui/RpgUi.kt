package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.R
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.games.pixel.PxSprite

/** Une image en pixels agrandie d'un facteur entier, sans lissage, au centre de la vue. */
@SuppressLint("ViewConstructor")
class RpgPixelView(context: Context, sprite: PxSprite?) : View(context) {
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private var bitmap: Bitmap? = null
    private val src = Rect()
    private val dst = Rect()

    var sprite: PxSprite? = null
        set(value) {
            field = value
            bitmap = value?.let { Bitmap.createBitmap(it.px, it.w, it.h, Bitmap.Config.ARGB_8888) }
            invalidate()
        }

    init { this.sprite = sprite }

    override fun onDraw(canvas: Canvas) {
        val b = bitmap ?: return
        val k = pixelScale(minOf(width.toFloat() / b.width, height.toFloat() / b.height), maxOf(b.width, b.height))
        val bw = (b.width * k).toInt(); val bh = (b.height * k).toInt()
        src.set(0, 0, b.width, b.height)
        val left = (width - bw) / 2; val top = (height - bh) / 2
        dst.set(left, top, left + bw, top + bh)
        canvas.drawBitmap(b, src, dst, paint)
    }
}

/** Une jauge sans chiffres : un fond arrondi et son remplissage à la couleur d'accent, de 0 à 1. */
@SuppressLint("ViewConstructor")
internal class RpgGauge(context: Context, private val palette: KitPalette) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    var fraction = 0f
        set(value) {
            val v = value.coerceIn(0f, 1f)
            if (v != field) { field = v; invalidate() }
        }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val r = h / 2f
        paint.color = palette.outline
        rect.set(0f, 0f, w, h); canvas.drawRoundRect(rect, r, r, paint)
        if (fraction > 0f) {
            paint.color = palette.accent
            rect.set(0f, 0f, maxOf(w * fraction, h), h); canvas.drawRoundRect(rect, r, r, paint)
        }
    }
}

/**
 * L'agrandissement d'un dessin de [size] pixels quand la place permettrait [exact] fois sa taille. Un petit
 * dessin garde un agrandissement entier, pour des pixels bien carrés. Une grande icône (celles du pack d'objets,
 * une soixantaine de pixels) avance par demi-crans pour remplir sa case, et rétrécit si la case est plus petite qu'elle.
 */
internal fun pixelScale(exact: Float, size: Int): Float = when {
    size < 40 -> kotlin.math.floor(exact).coerceAtLeast(1f)
    exact >= 1f -> kotlin.math.floor(exact * 2f) / 2f
    else -> exact
}

/** Une page du panneau de l'Aventure (héros, taverne, mondes). */
internal interface RpgPage {
    val view: View
    fun refresh()
    /** Appelé deux fois par seconde tant que la fenêtre est ouverte : la page met à jour ce qui bouge pendant le combat. */
    fun tick() {}
    /** Le retour d'Android : vrai si la page s'en est servie (quitter une sélection) au lieu de fermer. */
    fun back(): Boolean = false
}

/**
 * Ce que les pages de l'Aventure ont en commun : couleurs du thème, tailles (tout grandit sur tablette),
 * textes, cadres, et des boutons assez hauts pour le doigt.
 */
internal class RpgUi(val activity: Activity) {
    val palette = KitPalette.from(activity)
    val art = RpgGame.art(activity)
    val format = RpgGame.format(activity)
    val res: Resources = activity.resources
    private val dp = res.displayMetrics.density
    val wide = res.configuration.smallestScreenWidthDp >= 600
    val big = if (wide) 1.25f else 1f

    fun px(v: Float) = (v * dp * big).toInt()

    /**
     * Montre la bulle [box] sous [cell] (le point touché, ou une case, en points de [anchor]), centrée dessus ; au-dessus
     * s'il n'y a pas la place, sans sortir de l'écran. La toucher la referme. Rend la bulle.
     */
    fun bubble(box: View, anchor: View, cell: Rect): com.Atom2Universe.app.util.ImmersivePopupWindow {
        val wrap = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        val bubble = com.Atom2Universe.app.util.ImmersivePopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        box.setOnClickListener { bubble.dismiss() }
        val screen = activity.resources.displayMetrics
        box.measure(View.MeasureSpec.makeMeasureSpec(screen.widthPixels - px(16f), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED)
        val at = IntArray(2).also { anchor.getLocationOnScreen(it) }
        // Centrée sur le doigt, juste dessous ; au-dessus s'il n'y a pas la place.
        val x = (at[0] + cell.centerX() - box.measuredWidth / 2).coerceAtMost(screen.widthPixels - box.measuredWidth - px(8f)).coerceAtLeast(px(8f))
        val below = at[1] + cell.bottom + px(12f)
        val y = if (below + box.measuredHeight <= screen.heightPixels) below else (at[1] + cell.top - box.measuredHeight - px(12f)).coerceAtLeast(px(8f))
        // Gravity.TOP or START : sans gravité, la fenêtre compterait x et y depuis le centre de l'écran.
        // La bulle se place dans la fenêtre des pages (un dialogue), qui ne commence pas au coin de l'écran.
        val window = IntArray(2).also { anchor.rootView.getLocationOnScreen(it) }
        bubble.showAtLocation(anchor, Gravity.TOP or Gravity.START, x - window[0], y - window[1])
        return bubble
    }

    fun decimal(v: Double, digits: Int = 1): String = String.format(java.util.Locale.getDefault(), "%.${digits}f", v)

    /** Ce que donne un set complet : « Attaque +6 % », ou son sort (fiche du héros et bestiaire). */
    fun setBonus(set: com.Atom2Universe.app.crypto.rpg.engine.RpgSet): String {
        set.affix?.let { affix ->
            val v = com.Atom2Universe.app.crypto.rpg.engine.RpgSets.value(affix)
            val name = affix.stat?.let { res.getStringArray(R.array.rpg_stats)[it.ordinal] }
                ?: res.getStringArray(R.array.rpg_affix_extra)[affix.ordinal - com.Atom2Universe.app.crypto.rpg.engine.RpgAffix.TAP.ordinal]
            val value = when {
                affix == com.Atom2Universe.app.crypto.rpg.engine.RpgAffix.TAP_RATE -> activity.getString(R.string.rpg_rate, decimal(v))
                affix.flat -> decimal(v)
                else -> activity.getString(R.string.rpg_percent, decimal(v))
            }
            return activity.getString(R.string.rpg_set_stat, value, name)
        }
        val share = decimal(set.share * 100.0, 0)
        val every = if (set.every % 1f == 0f) set.every.toInt().toString() else decimal(set.every.toDouble())
        return activity.getString(when (set.spell) {
            com.Atom2Universe.app.crypto.rpg.engine.RpgSpell.DRAIN -> R.string.rpg_spell_drain
            com.Atom2Universe.app.crypto.rpg.engine.RpgSpell.HEAL -> R.string.rpg_spell_heal
            com.Atom2Universe.app.crypto.rpg.engine.RpgSpell.WARD -> R.string.rpg_spell_ward
            else -> R.string.rpg_spell_hit
        }, share, every)
    }

    /** Agrandissement entier d'un paysage en pixels dessiné dans une page (trois points d'écran par pixel sur la tablette). */
    val pixel = Math.round(dp * big * 1.2f).coerceAtLeast(2)

    /** L'image d'un dessin, fabriquée une seule fois : le sac en montre des centaines. */
    private val bitmaps = java.util.IdentityHashMap<PxSprite, Bitmap>()
    fun bitmap(sprite: PxSprite): Bitmap = bitmaps.getOrPut(sprite) { Bitmap.createBitmap(sprite.px, sprite.w, sprite.h, Bitmap.Config.ARGB_8888) }

    fun label(size: Float, color: Int, bold: Boolean = false) = TextView(activity).apply {
        textSize = size * big; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    fun surface(color: Int, radius: Float, stroke: Int = 0, width: Float = 1f) = GradientDrawable().apply {
        cornerRadius = AppearanceStyle.corner(activity, radius); setColor(color)
        if (stroke != 0) setStroke((width * dp).toInt().coerceAtLeast(1), stroke)
    }

    fun row(gravity: Int = Gravity.CENTER_VERTICAL) = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; this.gravity = gravity }
    fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

    /**
     * Un petit bouton à sa largeur naturelle ; [main] le remplit de la couleur d'accent. Éteint, il reste visible
     * mais pâle. Les boutons restent petits exprès (demande du 20/11 : pas de gros boutons comme dans le Donjon).
     */
    fun button(text: CharSequence, main: Boolean = false, enabled: Boolean = true, size: Float = 14f, pad: Float = 16f, action: () -> Unit) = TextView(activity).apply {
        this.text = text
        textSize = size * big; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; maxLines = 1
        setPadding(px(pad), px(pad - 7f), px(pad), px(pad - 7f))
        setOnClickListener { action() }
        setTextColor(if (main) palette.onAccent else palette.text)
        background = surface(if (main) palette.accent else palette.surface, 16f, if (main) 0 else palette.outline)
        alpha = if (enabled) 1f else .4f
    }

    /** Une pastille carrée pour un symbole (aide, fermer). */
    fun chip(text: CharSequence, action: () -> Unit) = TextView(activity).apply {
        this.text = text
        textSize = 15f * big; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(palette.text)
        background = surface(palette.raised, 16f, palette.outline)
        minWidth = px(CHIP); minHeight = px(CHIP)
        setOnClickListener { action() }
    }

    /** Ajoute [button] dans une rangée, avec l'écart habituel à sa gauche. */
    fun add(into: LinearLayout, button: View, gap: Float = 8f) {
        into.addView(button, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = px(gap) })
    }

    /** Une rangée qui passe à la ligne quand la place manque (le détail des ressources). */
    fun flow() = com.google.android.flexbox.FlexboxLayout(activity).apply {
        flexWrap = com.google.android.flexbox.FlexWrap.WRAP
        alignItems = com.google.android.flexbox.AlignItems.CENTER
    }

    /**
     * Le détail des ressources : l'or, le minerai, la poussière, puis les pierres runiques qu'on a. Dans
     * une [flow], il continue à la ligne suivante sur un écran étroit ; une icône ne quitte jamais son compte.
     */
    fun fillResources(into: android.view.ViewGroup, s: com.Atom2Universe.app.crypto.rpg.engine.RpgState) {
        into.removeAllViews()
        fun resource(icon: PxSprite, value: String) {
            val pair = row()
            pair.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(20f), px(20f)))
            pair.addView(label(14f, palette.text, bold = true).apply { text = value; setPadding(px(4f), 0, px(12f), 0) })
            into.addView(pair)
        }
        resource(art.coin(), format.short(s.gold)); resource(art.ore(), format.short(s.ore))
        resource(art.dust(), format.short(s.dust))
        // Les pierres runiques : seulement celles qu'on a.
        for (rank in s.runes.indices) if (s.runes[rank] > 0) resource(art.rune(rank), s.runes[rank].toString())
        // Les boules à paysage, s'il y en a.
        if (s.globes > 0) resource(art.globe().frames[0], s.globes.toString())
    }

    /** Un prix : l'image de la ressource puis le montant, en rouge s'il en manque. */
    fun price(into: LinearLayout, icon: PxSprite, text: String, enough: Boolean): TextView {
        into.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(18f), px(18f)).apply { leftMargin = px(10f) })
        return label(13f, if (enough) palette.text else palette.error).apply { this.text = text; setPadding(px(3f), 0, 0, 0) }.also { into.addView(it) }
    }

    /** Ce qui change le détail des ressources : si c'est pareil qu'avant, inutile de le redessiner. */
    fun resourceKey(s: com.Atom2Universe.app.crypto.rpg.engine.RpgState): String =
        "${s.gold}|${s.dust}|${s.ore}|${s.runes.joinToString(",")}|${s.globes}"

    companion object {
        /** Côté d'une pastille et hauteur d'un onglet, avant l'agrandissement de la tablette. */
        const val CHIP = 36f
    }
}
