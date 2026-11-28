package com.Atom2Universe.app.crypto.rpg.ui

import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgPal
import com.Atom2Universe.app.crypto.rpg.engine.RpgPalPerk
import com.Atom2Universe.app.crypto.rpg.engine.RpgPalRole
import com.Atom2Universe.app.crypto.rpg.engine.RpgPals
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.util.ImmersiveDialog
import com.google.android.flexbox.FlexboxLayout

/**
 * La taverne (lots 3 et 4 des découvertes, 27/11/2026 ; reprise de celle d'avant la refonte, sans recrutement ni
 * vivres) : les compagnons trouvés, en cases carrées, et l'ombre de ceux qui restent. En haut, comme au bestiaire, la
 * révélation de ce qui vient d'arriver (un compagnon, une apparence) ; un toucher sur un compagnon ouvre le choix de
 * ses apparences trouvées. Tous ceux qu'on a se battent derrière le héros.
 */
internal class RpgTeamPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                           private val onArrange: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_pals)
    private val skinNames = ui.res.getStringArray(R.array.rpg_pal_skins)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT
    private val side get() = px(if (ui.wide) 92f else 76f)

    /** Le rang de chaque apparence dans [skinNames] : toutes, dans l'ordre du catalogue. */
    private val skinOrder = RpgPals.ALL.flatMap { it.skins.toList() }.filter { '~' !in it }
    private val dogCoats = ui.res.getStringArray(R.array.rpg_dog_coats)
    private val foxCoats = ui.res.getStringArray(R.array.rpg_fox_coats)
    private fun skinName(skin: String): String {
        // Une robe d'avant la refonte (« dessin~robe ») : le renard prend le nom de sa robe, le chien sa race et sa robe.
        if ('~' in skin) {
            val look = skin.substringBefore('~'); val k = skin.substringAfter('~').toIntOrNull() ?: 0
            return if (look == "gc_fox") foxCoats.getOrElse(k) { skin }
            else activity.getString(R.string.rpg_coat_name, skinName(look), dogCoats.getOrElse(k) { "" })
        }
        return skinNames.getOrElse(skinOrder.indexOf(skin)) { skin }
    }

    private var shape = ""
    private fun shapeOf(): String {
        val s = engine.state
        return s.pals.joinToString(",") + "|" + s.palSkins.size + "|" + s.palNew.size + "|" + s.eggs
    }

    override fun tick() { if (shapeOf() != shape) refresh() }

    override fun refresh() {
        list.removeAllViews()
        shape = shapeOf()
        val s = engine.state
        reveal()
        // Le titre, et à droite le bouton qui laisse ranger l'équipe sur la bande, au doigt.
        val head = ui.row()
        head.addView(ui.label(13f, palette.secondary, bold = true).apply {
            text = activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_companions),
                activity.getString(R.string.rpg_bag_count, s.pals.size, RpgPals.ALL.size))
            setPadding(0, px(2f), 0, 0)
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        if (s.pals.isNotEmpty()) head.addView(ui.button(activity.getString(R.string.rpg_arrange), false, true, 13f, 13f, onArrange))
        list.addView(head, LinearLayout.LayoutParams(fill, wrap))
        val grid = ui.flow()
        // Un œuf à ouvrir (28/11/2026) : une tuile de plus, la première, l'œuf en gros qui bat doucement ; la toucher l'ouvre.
        if (s.eggs > 0) {
            val cell = FrameLayout(activity).apply {
                background = ui.surface(palette.cellHighlight, 12f, palette.accent, 2f)
                contentDescription = activity.getString(R.string.rpg_pal_hatch)
                setOnClickListener { hatch() }
            }
            grid.addView(cell, FlexboxLayout.LayoutParams(side, side).apply { val m = px(3f); setMargins(m, m, m, m) })
            val egg = RpgPixelView(activity, art.palEgg(0))
            cell.addView(egg, FrameLayout.LayoutParams(fill, fill).apply { setMargins(px(14f), px(8f), px(14f), px(18f)) })
            pulse(egg)
            cell.addView(small(activity.getString(R.string.rpg_pal_hatch)), FrameLayout.LayoutParams(fill, wrap, Gravity.BOTTOM).apply {
                bottomMargin = px(3f); leftMargin = px(3f); rightMargin = px(3f)
            })
            if (s.eggs > 1) cell.addView(small(activity.getString(R.string.rpg_rune_count, s.eggs)),
                FrameLayout.LayoutParams(wrap, wrap, Gravity.TOP or Gravity.END).apply { topMargin = px(2f); rightMargin = px(4f) })
        }
        for (pal in RpgPals.ALL) {
            val owned = pal.key in s.pals
            val skin = if (owned) s.palWear[pal.key] ?: pal.skins.firstOrNull { it in s.palSkins } ?: pal.skins[0] else pal.skins[0]
            val cell = FrameLayout(activity).apply {
                background = ui.surface(palette.raised, 12f, palette.outline, 1f)
                contentDescription = if (owned) names[RpgPals.index(pal.key)] else "?"
                if (owned) setOnClickListener { pickSkin(pal.key) }
            }
            grid.addView(cell, FlexboxLayout.LayoutParams(side, side).apply { val m = px(3f); setMargins(m, m, m, m) })
            val idle = art.palLook(skin).idle.frames[0]
            val picture = RpgPixelView(activity, if (owned) idle else shadow(idle))
            cell.addView(picture, FrameLayout.LayoutParams(fill, fill).apply {
                setMargins(px(10f), px(if (owned) 6f else 10f), px(10f), px(if (owned) 30f else 10f))
            })
            if (!owned) continue
            // Ce qu'il fait, au-dessus de son nom : ses dégâts par seconde, ou ce que rend chaque soin.
            cell.addView(ui.label(10f, if (pal.perk != RpgPalPerk.NONE) PERK_TEXT else if (pal.role == RpgPalRole.HEAL) HEAL_TEXT else palette.accent, bold = true).apply {
                text = power(pal); maxLines = 1; gravity = Gravity.CENTER
            }, FrameLayout.LayoutParams(fill, wrap, Gravity.BOTTOM).apply { bottomMargin = px(16f); leftMargin = px(3f); rightMargin = px(3f) })
            // L'œil, en haut à gauche : montrer ou cacher ce compagnon dans la bande (caché, il se bat quand même).
            val eye = RpgPixelView(activity, null)
            fun paintEye() {
                val shut = pal.key in s.palHidden
                eye.sprite = art.sprite(if (shut) "eye_shut" else "eye", 2)
                eye.contentDescription = activity.getString(if (shut) R.string.rpg_crew_show else R.string.rpg_crew_hide)
                picture.alpha = if (shut) .35f else 1f
            }
            eye.setPadding(px(4f), px(4f), px(4f), px(4f))
            eye.setOnClickListener {
                if (pal.key in s.palHidden) s.palHidden -= pal.key else s.palHidden += pal.key
                paintEye(); onChanged()
            }
            cell.addView(eye, FrameLayout.LayoutParams(px(30f), px(24f), Gravity.TOP or Gravity.START))
            paintEye()
            val found = pal.skins.count { it in s.palSkins }
            cell.addView(small(names[RpgPals.index(pal.key)]), FrameLayout.LayoutParams(fill, wrap, Gravity.BOTTOM).apply {
                bottomMargin = px(3f); leftMargin = px(3f); rightMargin = px(3f)
            })
            // Combien d'apparences trouvées, quand il en a plusieurs.
            if (pal.skins.size > 1) cell.addView(small(activity.getString(R.string.rpg_bag_count, found, pal.skins.size)),
                FrameLayout.LayoutParams(wrap, wrap, Gravity.TOP or Gravity.END).apply { topMargin = px(2f); rightMargin = px(4f) })
        }
        list.addView(grid, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(3f) })
    }

    /** L'œuf de la tuile bat doucement, lentement ; l'animation s'arrête quand la tuile quitte l'écran. */
    private fun pulse(v: android.view.View) {
        val a = android.animation.ObjectAnimator.ofPropertyValuesHolder(v,
            android.animation.PropertyValuesHolder.ofFloat(android.view.View.SCALE_X, 1f, EGG_BEAT),
            android.animation.PropertyValuesHolder.ofFloat(android.view.View.SCALE_Y, 1f, EGG_BEAT)).apply {
            duration = EGG_BEAT_MS
            repeatCount = android.animation.ValueAnimator.INFINITE
            repeatMode = android.animation.ValueAnimator.REVERSE
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
        }
        v.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: android.view.View) { if (!a.isStarted) a.start() }
            override fun onViewDetachedFromWindow(view: android.view.View) { a.cancel() }
        })
        if (v.isAttachedToWindow) a.start()
    }

    /** Ouvre un œuf : le compagnon qui en sort passe en tête de la révélation, qui montre l'œuf éclater. */
    private fun hatch() {
        val skin = engine.hatchEgg()
        if (skin.isEmpty()) return
        hatched = skin
        refresh(); onChanged()
        view.smoothScrollTo(0, 0)
    }

    private fun small(text: String) = ui.label(10f, palette.secondary).apply {
        this.text = text; maxLines = 1; gravity = Gravity.CENTER; ellipsize = android.text.TextUtils.TruncateAt.END
    }

    /** La ligne de la tuile : « 1,2 k /s » pour qui frappe, « +340 » pour la soigneuse. */
    private fun power(pal: RpgPal): String = when (pal.perk) {
        RpgPalPerk.FIND -> activity.getString(R.string.rpg_pal_find_short, number(RpgPals.CAT_FIND))
        RpgPalPerk.GOLD -> activity.getString(R.string.rpg_pal_gold_short, number(RpgPals.FOX_GOLD))
        RpgPalPerk.BOOST -> activity.getString(R.string.rpg_pal_boost_short, number(RpgPals.DOG_BOOST * 100))
        RpgPalPerk.LIGHT -> activity.getString(R.string.rpg_pal_light_short)
        RpgPalPerk.NONE -> if (pal.role == RpgPalRole.HEAL) activity.getString(R.string.rpg_pal_heal_short, ui.format.short(engine.palHeal()))
        else activity.getString(R.string.rpg_pal_dps, ui.format.short(engine.palDps()))
    }

    /** La ligne de sa fiche, en clair : ses dégâts par seconde, ou ce que rend la soigneuse et à quel rythme. */
    private fun sheet(pal: RpgPal): List<String> = listOf(when (pal.perk) {
        RpgPalPerk.FIND -> activity.getString(R.string.rpg_pal_find_line, number(RpgPals.CAT_FIND))
        RpgPalPerk.GOLD -> activity.getString(R.string.rpg_pal_gold_line, number(RpgPals.FOX_GOLD))
        RpgPalPerk.BOOST -> activity.getString(R.string.rpg_pal_boost_line, number(RpgPals.DOG_BOOST * 100))
        RpgPalPerk.LIGHT -> activity.getString(R.string.rpg_pal_light_line)
        RpgPalPerk.NONE -> if (pal.role == RpgPalRole.HEAL) activity.getString(R.string.rpg_pal_heal_line, ui.format.short(engine.palHeal()),
            number(RpgPals.interval(pal.role).toDouble()))
        else activity.getString(R.string.rpg_pal_hit_line, ui.format.short(engine.palDps()))
    })

    /** Un petit nombre à une décimale au plus, à la façon de la langue (« 1,8 », « 10 »). */
    private fun number(v: Double): String = java.text.NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(v)

    /** L'ombre d'un dessin : ce qu'on n'a pas encore trouvé. */
    private fun shadow(sp: PxSprite): PxSprite {
        val src = sp.px
        return PxSprite(sp.w, sp.h, IntArray(src.size) { if (src[it] ushr 24 != 0) SHADOW else 0 })
    }

    // ── La révélation ─────────────────────────────────────────────────────────────────────────

    private val findScene by lazy { RpgChestScene(art, lair = false) }
    private var findView: RpgChestView? = null
    private val findTitle = ui.label(15f, palette.text, bold = true).apply { gravity = Gravity.CENTER }
    private val findName = ui.label(13f, palette.secondary, bold = true).apply { gravity = Gravity.CENTER }
    private var showing = ""
    /** Le compagnon qui vient de sortir de son œuf ([hatch]) : sa révélation passe avant les autres et montre l'œuf. */
    private var hatched = ""

    /** En haut de la page tant qu'une arrivée attend ([RpgEngine.seenPal]) : toucher la scène passe l'animation, puis montre la suivante. */
    private fun reveal() {
        val skin = hatched.takeIf { it in engine.state.palNew } ?: engine.state.palNew.firstOrNull() ?: return
        val pal = RpgPals.ofSkin(skin) ?: return
        val view = findView ?: RpgChestView(activity, findScene) { findName.text = label(showing) }.also { v ->
            findView = v
            v.setOnClickListener {
                if (findScene.busy) findScene.skip()
                else if (showing.isNotEmpty()) {
                    engine.seenPal(showing)
                    if (showing == hatched) hatched = ""
                    showing = ""; refresh(); onChanged()
                }
            }
        }
        if (showing != skin) {
            showing = skin
            val look = art.palLook(skin)
            findScene.showBeast(look.idle.frames, 8f, false,
                if (skin == hatched) Array(3) { art.palEgg(it) } else null)
            view.arm()
            // Sa toute première apparence (la première de ses apparences trouvées) : c'est lui qui arrive ; sinon, une de plus.
            val first = engine.state.palSkins.first { RpgPals.ofSkin(it) === pal } == skin
            findTitle.text = activity.getString(if (first) R.string.rpg_pal_join else R.string.rpg_pal_skin)
            findName.text = ""
        }
        list.addView(findTitle, LinearLayout.LayoutParams(fill, wrap).apply { bottomMargin = px(4f) })
        list.addView(view, LinearLayout.LayoutParams(fill, wrap))
        list.addView(findName, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f); bottomMargin = px(10f) })
    }

    private fun label(skin: String): String {
        val pal = RpgPals.ofSkin(skin) ?: return ""
        val name = names[RpgPals.index(pal.key)]
        return if (pal.skins.size > 1) activity.getString(R.string.rpg_join2, name, skinName(skin)) else name
    }

    // ── Le choix des apparences ───────────────────────────────────────────────────────────────

    /** Les apparences du compagnon [key] : celles trouvées se choisissent d'un toucher, les autres restent dans l'ombre. */
    private fun pickSkin(key: String) {
        val pal = RpgPals.of(key) ?: return
        val s = engine.state
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), px(520f))
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.surface(palette.surface, 20f, palette.accent, 2f)
            setPadding(px(14f), px(12f), px(14f), px(12f))
        }
        root.addView(ui.label(15f, palette.text, bold = true).apply { text = names[RpgPals.index(key)] })
        // Sa fiche : ce qu'il fait au combat, avec l'équipement du moment.
        for (line in sheet(pal)) root.addView(ui.label(13f, palette.secondary).apply { text = line; setPadding(0, px(2f), 0, 0) })
        val grid = ui.flow()
        val dialog = ImmersiveDialog(activity)
        for (skin in pal.skins) {
            val found = skin in s.palSkins
            val on = s.palWear[key] == skin
            val cell = FrameLayout(activity).apply {
                background = ui.surface(if (on) palette.cellHighlight else palette.raised, 12f, if (on) palette.accent else palette.outline, if (on) 3f else 1f)
                contentDescription = if (found) skinName(skin) else "?"
                if (found) setOnClickListener {
                    if (engine.wearPal(key, skin)) { onChanged(); refresh() }
                    dialog.dismiss()
                }
            }
            val idle = art.palLook(skin).idle.frames[0]
            cell.addView(RpgPixelView(activity, if (found) idle else shadow(idle)), FrameLayout.LayoutParams(fill, fill).apply {
                setMargins(px(8f), px(6f), px(8f), px(if (found) 18f else 8f))
            })
            if (found) cell.addView(small(skinName(skin)), FrameLayout.LayoutParams(fill, wrap, Gravity.BOTTOM).apply {
                bottomMargin = px(3f); leftMargin = px(3f); rightMargin = px(3f)
            })
            grid.addView(cell, FlexboxLayout.LayoutParams(side, side).apply { val m = px(3f); setMargins(m, m, m, m) })
        }
        root.addView(ScrollView(activity).apply { isVerticalScrollBarEnabled = false; addView(grid) },
            LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.show()
    }

    private companion object {
        const val SHADOW = 0xFF2A2A33.toInt()
        /** Le vert des soins (comme leur chiffre sur la bande). */
        const val HEAL_TEXT = 0xFF8BE36B.toInt()
        /** L'or des bonus des bêtes (trouvaille, or, force, lumière). */
        const val PERK_TEXT = 0xFFE8B04A.toInt()
        /** Le battement de l'œuf à ouvrir : jusqu'à tant de fois sa taille, en tant de millisecondes par demi-battement. */
        const val EGG_BEAT = 1.07f
        const val EGG_BEAT_MS = 1600L
    }
}
