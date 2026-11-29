package com.Atom2Universe.app.crypto.rpg.ui

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxVfx
import com.Atom2Universe.app.util.ImmersiveAlertDialogBuilder
import com.Atom2Universe.app.util.ImmersiveDialog

/**
 * Le panneau de l'Aventure : cinq onglets (héros et sac, décors, bestiaire, antre, taverne) dans une seule fenêtre, pour
 * passer de l'un à l'autre sans la refermer. La fenêtre prend la hauteur de ce qu'elle montre, pas plus, et se pose
 * sous la bande [band] (ou au-dessus) quand la place le permet : le combat reste visible. [onChanged] prévient
 * la bande quand quelque chose a changé.
 */
class RpgPanel(private val activity: Activity, private val engine: RpgEngine, private val band: View? = null,
               private val onChanged: () -> Unit) {
    private val ui = RpgUi(activity)
    private val palette = ui.palette
    private val pages = arrayOfNulls<RpgPage>(TEAM + 1)
    private val tabs = ArrayList<LinearLayout>()
    private val tabLabels = ArrayList<TextView?>()
    private val content = FrameLayout(activity)
    private var current = HERO
    private var inner = 0

    private val dialog = object : ImmersiveDialog(activity) {
        @Deprecated("Deprecated in Java")
        override fun onBackPressed() {
            @Suppress("DEPRECATION")
            if (pages[current]?.back() != true) super.onBackPressed()
        }
    }

    /** Une colonne qui ne dépasse jamais [maxHeight] : la fenêtre a la hauteur de son contenu, jusqu'à cette limite. */
    private class Capped(context: Context) : LinearLayout(context) {
        var maxHeight = Int.MAX_VALUE
        init { orientation = VERTICAL }
        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            val given = if (MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED) maxHeight else MeasureSpec.getSize(heightSpec)
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(minOf(given, maxHeight), MeasureSpec.AT_MOST))
        }
    }

    fun show(tab: Int) {
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), ui.px(520f))
        inner = width - 2 * ui.px(14f)
        // Où poser la fenêtre : sous la bande s'il y a la place, sinon au-dessus, sinon par-dessus.
        val screen = metrics.heightPixels
        val gap = ui.px(8f)
        var side = Gravity.TOP
        var offset = (screen * .05f).toInt()
        var room = (screen * .9f).toInt()
        band?.takeIf { it.isShown && it.height > 0 }?.let { b ->
            val at = IntArray(2)
            b.getLocationOnScreen(at)
            val below = screen - (at[1] + b.height) - 2 * gap
            val above = at[1] - 2 * gap
            if (below >= ui.px(MIN_ROOM)) { offset = at[1] + b.height + gap; room = below }
            else if (above >= ui.px(MIN_ROOM)) { side = Gravity.BOTTOM; offset = screen - at[1] + gap; room = above }
        }
        val root = Capped(activity).apply {
            maxHeight = room
            background = ui.surface(palette.surface, 20f, palette.outline)
            setPadding(ui.px(14f), ui.px(10f), ui.px(14f), ui.px(12f))
        }
        // En-tête : les onglets, rien d'autre (l'aide est dans la page de la boutique). Pas de bouton pour fermer : un toucher hors de la fenêtre suffit.
        val header = ui.row()
        // Chaque onglet porte l'image de son bouton sur la bande ; son nom s'y ajoute quand la place le permet.
        val titles = intArrayOf(R.string.rpg_sheet_title, R.string.rpg_worlds_title, R.string.rpg_beasts_title, R.string.rpg_shop_title, R.string.rpg_tavern_title)
        val icons = arrayOf("bag", "map", "skull", "chest", "mug")
        for (i in titles.indices) {
            val tab = ui.row(Gravity.CENTER).apply {
                minimumHeight = ui.px(RpgUi.CHIP)
                contentDescription = activity.getString(titles[i])
                setOnClickListener { open(i) }
            }
            // Les mêmes icônes que les boutons de la bande.
            val icon = ui.art.ui(icons[i])
            tab.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(ui.px(22f), ui.px(22f)))
            val label = if (!ui.wide) null else TextView(activity).apply {
                setText(titles[i])
                textSize = 14f * ui.big; typeface = Typeface.DEFAULT_BOLD; maxLines = 1
                setPadding(ui.px(6f), 0, 0, 0)
            }
            label?.let { tab.addView(it) }
            tabs.add(tab); tabLabels.add(label)
            header.addView(tab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) leftMargin = ui.px(6f) })
        }
        // Tout à droite, les options de la bande.
        header.addView(android.widget.ImageView(activity).apply {
            setImageResource(R.drawable.ic_settings_24)
            imageTintList = android.content.res.ColorStateList.valueOf(palette.text)
            background = ui.surface(palette.raised, 18f, palette.outline)
            val m = ui.px(8f); setPadding(m, m, m, m)
            contentDescription = activity.getString(R.string.rpg_options)
            setOnClickListener { showOptions() }
        }, LinearLayout.LayoutParams(ui.px(RpgUi.CHIP), ui.px(RpgUi.CHIP)).apply { leftMargin = ui.px(6f) })
        root.addView(header)
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = ui.px(8f) })

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.window?.let { w ->
            w.setGravity(side or Gravity.CENTER_HORIZONTAL)
            // Pas de voile sombre derrière : la page et le combat restent bien visibles.
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            w.attributes = w.attributes.apply { y = offset }
        }
        // Refermée pendant une roulette de l'antre : la pièce tirée peut briller sur la bande.
        dialog.setOnDismissListener { if (engine.rolling != null) { engine.rolling = null; onChanged() } }
        open(tab)
        dialog.show()
        // Le combat continue derrière : la page ouverte se met à jour deux fois par seconde, tant que la fenêtre est là.
        val tick = object : Runnable {
            override fun run() {
                if (!dialog.isShowing) return
                pages[current]?.tick()
                glow = !glow; paintTabs()
                root.postDelayed(this, 500L)
            }
        }
        root.postDelayed(tick, 500L)
    }

    /**
     * Une page a changé la partie : la bande est prévenue, et c'est tout de suite sur le disque (une forge réussie ne
     * se perd pas, une forge ratée ou un coffre payés ne se reprennent pas).
     */
    private val changed: () -> Unit = { RpgGame.save(activity); onChanged() }

    private fun open(wanted: Int) {
        // Un onglet sans rien dedans (décors, taverne) n'est pas là : on arrive sur le héros.
        val tab = if (has(wanted)) wanted else HERO
        current = tab
        for (i in tabs.indices) {
            val on = i == tab
            // Seul l'onglet ouvert écrit son nom, et il prend la place de deux.
            tabLabels[i]?.let { it.setTextColor(palette.text); it.visibility = if (on) View.VISIBLE else View.GONE }
            (tabs[i].layoutParams as? LinearLayout.LayoutParams)?.let { lp -> lp.weight = if (on && tabLabels[i] != null) 2.4f else 1f; tabs[i].layoutParams = lp }
            tabs[i].isSelected = on
        }
        paintTabs()
        val page = pages[tab] ?: when (tab) {
            SKINS -> RpgSkinPage(ui, engine, changed) { open(SHOP) }
            SHOP -> RpgShopPage(ui, engine, inner, changed, { hero().describeLot(it) }) { showHelp() }
            BEASTS -> RpgBeastPage(ui, engine, inner)
            TEAM -> RpgTeamPage(ui, engine, changed) { dialog.dismiss(); (band as? RpgBandView)?.arrange() }
            else -> RpgHeroPage(ui, engine, inner, changed)
        }.also { pages[tab] = it }
        page.refresh()
        content.removeAllViews()
        content.addView(page.view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** La page du héros, faite au besoin : l'antre lui emprunte la description complète d'une pièce. */
    private fun hero(): RpgHeroPage = (pages[HERO] as? RpgHeroPage) ?: RpgHeroPage(ui, engine, inner, changed).also { pages[HERO] = it }

    /** Le battement de la lueur des onglets qui ont du nouveau ([paintTabs]), deux fois par seconde. */
    private var glow = false

    /**
     * Le fond de chaque onglet : celui qui est ouvert à la couleur d'accent ; un autre qui a du nouveau (une meilleure
     * pièce, une boule à paysage à secouer) bat doucement d'une lueur dorée.
     */
    private fun paintTabs() {
        val s = engine.state
        // Les décors et la taverne n'ont d'onglet qu'une fois quelque chose dedans (sa demande du 28/11/2026).
        for (i in tabs.indices) tabs[i].visibility = if (i == current || has(i)) View.VISIBLE else View.GONE
        for (i in tabs.indices) {
            val on = i == current
            val news = !on && when (i) {
                HERO -> s.bag.any { it.id > s.bagSeen && it !== engine.rolling && engine.isBetter(it) }
                SHOP -> s.globes > 0
                // Une découverte attend sa révélation ([RpgBeastPage]).
                BEASTS -> s.findNew.isNotEmpty()
                // Un compagnon ou une apparence attend sa révélation, ou un œuf d'être ouvert ([RpgTeamPage]).
                TEAM -> s.palNew.isNotEmpty() || s.eggs > 0
                else -> false
            }
            tabs[i].background = when {
                on -> ui.surface(palette.cellHighlight, 18f, palette.accent, 2f)
                news -> ui.surface(if (glow) NEWS_FILL else palette.raised, 18f, NEWS_EDGE, if (glow) 2f else 1.5f)
                else -> ui.surface(palette.raised, 18f, palette.outline)
            }
        }
    }

    /**
     * Vrai si l'onglet [tab] a de quoi se montrer : les décors dès un décor gagné ; la taverne dès un compagnon, une
     * arrivée à révéler ou un œuf à ouvrir ; les autres toujours.
     */
    private fun has(tab: Int): Boolean = engine.state.let { s ->
        when (tab) {
            SKINS -> s.skins.isNotEmpty()
            TEAM -> s.pals.isNotEmpty() || s.palNew.isNotEmpty() || s.eggs > 0
            else -> true
        }
    }

    /** Les couleurs des coups au toucher : une pastille par couleur, à cocher ou décocher ; la dernière cochée le reste. */
    private fun showTapColors() {
        val s = engine.state
        val art = RpgGame.art(activity)
        val flow = ui.flow()
        val size = ui.px(44f)
        fun build() {
            flow.removeAllViews()
            for (k in RpgTapColors.RAMPS.indices) {
                // Pas encore trouvée : une case vide, qu'on ne peut pas toucher.
                if (s.tapOwned and (1L shl k) == 0L) {
                    flow.addView(View(activity).apply { background = ui.surface(palette.raised, 12f, palette.outline, 1f); alpha = .55f },
                        com.google.android.flexbox.FlexboxLayout.LayoutParams(size, size).apply { val m = ui.px(4f); setMargins(m, m, m, m) })
                    continue
                }
                val on = s.tapColors and (1L shl k) != 0L
                // La couleur de l'arme du héros (null), avec son dessin dessus.
                val weapon = s.equippedIn(RpgSlot.WEAPON)
                val ramp = RpgTapColors.RAMPS[k] ?: weapon?.let { art.bladeRamp(it) } ?: PxRamps.STEEL
                val cell = FrameLayout(activity).apply {
                    background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                        intArrayOf(ramp[5], ramp[3], ramp[1])).apply {
                        cornerRadius = ui.px(12f).toFloat()
                        setStroke(ui.px(if (on) 3f else 1f), if (on) palette.accent else palette.outline)
                    }
                    alpha = if (on) 1f else .55f
                    setOnClickListener {
                        val bits = if (on) s.tapColors and (1L shl k).inv() else s.tapColors or (1L shl k)
                        if (bits and s.tapOwned != 0L) { s.tapColors = bits; changed(); build() }
                    }
                }
                if (RpgTapColors.RAMPS[k] == null && weapon != null) cell.addView(RpgPixelView(activity, art.icon(weapon)),
                    FrameLayout.LayoutParams(size * 2 / 3, size * 2 / 3, Gravity.CENTER))
                flow.addView(cell, com.google.android.flexbox.FlexboxLayout.LayoutParams(size, size).apply {
                    val m = ui.px(4f); setMargins(m, m, m, m)
                })
            }
        }
        build()
        val box = FrameLayout(activity).apply { val m = ui.px(16f); setPadding(m, m, m, 0); addView(flow) }
        ImmersiveAlertDialogBuilder(activity)
            .setTitle(R.string.rpg_tap_colors)
            .setView(box)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** Les options de la bande : une case par réglage (chiffres des dégâts et du butin, place de la jauge, un seul bouton), et les couleurs du toucher. */
    private fun showOptions() {
        val s = engine.state
        ImmersiveAlertDialogBuilder(activity)
            .setTitle(R.string.rpg_options)
            .setMultiChoiceItems(arrayOf(activity.getString(R.string.rpg_damage_numbers), activity.getString(R.string.rpg_loot_numbers),
                activity.getString(R.string.rpg_climb_low), activity.getString(R.string.rpg_one_icon)),
                booleanArrayOf(s.damageText, s.lootText, s.climbLow, s.oneIcon)) { _, which, on ->
                when (which) {
                    0 -> s.damageText = on
                    1 -> s.lootText = on
                    2 -> s.climbLow = on
                    else -> s.oneIcon = on
                }
                changed()
            }
            .setNeutralButton(R.string.rpg_tap_colors) { _, _ -> showTapColors() }
            // Redescendre de dix étages, gratuitement ; absent à l'étage 1.
            .apply {
                if (s.floor > 1) setNegativeButton(activity.getString(R.string.rpg_descend, RpgRules.DESCEND)) { _, _ ->
                    confirmDescend()
                }
            }
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** La bulle qui confirme la descente : l'étage d'arrivée, puis Descendre ou Annuler. */
    private fun confirmDescend() {
        val target = (engine.state.floor - RpgRules.DESCEND).coerceAtLeast(1)
        ImmersiveAlertDialogBuilder(activity)
            .setMessage(activity.getString(R.string.rpg_descend_confirm, target))
            .setPositiveButton(R.string.rpg_descend_go) { _, _ -> if (engine.descend()) changed() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showHelp() {
        ImmersiveAlertDialogBuilder(activity)
            .setTitle(R.string.rpg_help)
            .setMessage(R.string.rpg_help_text)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    companion object {
        const val HERO = 0
        const val SKINS = 1
        const val BEASTS = 2
        const val SHOP = 3
        const val TEAM = 4
        /** La hauteur qu'il faut à côté de la bande pour s'y poser sans la couvrir (avant l'agrandissement de la tablette). */
        private const val MIN_ROOM = 440f
        /** La lueur dorée d'un onglet qui a du nouveau : son bord, et son fond au battement. */
        private const val NEWS_EDGE = 0xFFF9C22B.toInt()
        private const val NEWS_FILL = 0x40F9C22B
    }
}
