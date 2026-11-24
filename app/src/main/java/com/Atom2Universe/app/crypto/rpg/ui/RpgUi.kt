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
     * La bulle du haut d'une fiche de l'équipe ([stage]) avec, dans son coin haut droit, l'œil qui montre ou cache ce
     * personnage dans la bande ([hidden], [flip]) : ouvert, il se voit ; fermé, il ne se voit plus et la bulle pâlit.
     */
    fun eyeStage(stage: View, hidden: () -> Boolean, flip: () -> Unit): FrameLayout {
        val box = FrameLayout(activity)
        box.addView(stage, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val eye = RpgPixelView(activity, null)
        fun paint() {
            val shut = hidden()
            eye.sprite = art.sprite(if (shut) "eye_shut" else "eye", 2)
            eye.contentDescription = activity.getString(if (shut) R.string.rpg_crew_show else R.string.rpg_crew_hide)
            stage.alpha = if (shut) .4f else 1f
        }
        eye.setPadding(px(6f), px(6f), px(6f), px(6f))
        eye.setOnClickListener { flip(); paint() }
        box.addView(eye, FrameLayout.LayoutParams(px(44f), px(36f), android.view.Gravity.TOP or android.view.Gravity.END).apply {
            val m = px(4f); setMargins(m, m, m, m)
        })
        paint()
        return box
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
     * Le détail des ressources : l'or, le minerai, la poussière, les vivres, puis les pierres runiques qu'on a. Dans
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
        resource(art.sprite("coin"), format.short(s.gold)); resource(art.ore(), format.short(s.ore))
        resource(art.sprite("dust"), format.short(s.dust)); if (s.foodOpen) resource(art.food(), format.short(s.food))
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
        "${s.gold.toLong()}|${s.dust}|${s.ore}|${s.food}|${s.foodOpen}|${s.runes.joinToString(",")}|${s.globes}"

    companion object {
        /** Côté d'une pastille et hauteur d'un onglet, avant l'agrandissement de la tablette. */
        const val CHIP = 36f
    }
}
