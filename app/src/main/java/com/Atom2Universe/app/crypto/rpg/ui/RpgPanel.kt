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
import com.Atom2Universe.app.util.ImmersiveAlertDialogBuilder
import com.Atom2Universe.app.util.ImmersiveDialog

/**
 * Le panneau de l'Aventure : cinq onglets (héros et sac, taverne, mondes et paysages, bestiaire, antre) dans une seule fenêtre, pour passer
 * de l'un à l'autre sans la refermer. La fenêtre prend la hauteur de ce qu'elle montre, pas plus, et se pose
 * sous la bande [band] (ou au-dessus) quand la place le permet : le combat reste visible. [onChanged] prévient
 * la bande quand quelque chose a changé ; [onArrange] lui demande de laisser le joueur ranger son équipe.
 */
class RpgPanel(private val activity: Activity, private val engine: RpgEngine, private val band: View? = null,
               private val onArrange: (() -> Unit)? = null, private val onChanged: () -> Unit) {
    private val ui = RpgUi(activity)
    private val palette = ui.palette
    private val pages = arrayOfNulls<RpgPage>(5)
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
        val titles = intArrayOf(R.string.rpg_sheet_title, R.string.rpg_tavern_title, R.string.rpg_worlds_title, R.string.rpg_beasts_title, R.string.rpg_shop_title)
        val icons = arrayOf("bag", "mug", "map", "skull", "chest")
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
        open(tab)
        dialog.show()
        // Le combat continue derrière : la page ouverte se met à jour deux fois par seconde, tant que la fenêtre est là.
        val tick = object : Runnable {
            override fun run() {
                if (!dialog.isShowing) return
                pages[current]?.tick()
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

    private fun open(tab: Int) {
        current = tab
        for (i in tabs.indices) {
            val on = i == tab
            // Cinq onglets : seul celui qui est ouvert écrit son nom, et il prend la place de deux.
            tabLabels[i]?.let { it.setTextColor(palette.text); it.visibility = if (on) View.VISIBLE else View.GONE }
            (tabs[i].layoutParams as? LinearLayout.LayoutParams)?.let { lp -> lp.weight = if (on && tabLabels[i] != null) 2.4f else 1f; tabs[i].layoutParams = lp }
            tabs[i].background = ui.surface(if (on) palette.cellHighlight else palette.raised, 18f, if (on) palette.accent else palette.outline, if (on) 2f else 1f)
            tabs[i].isSelected = on
        }
        val page = pages[tab] ?: when (tab) {
            TAVERN -> RpgTeamPage(ui, engine, changed, onArrange?.let { go -> { dialog.dismiss(); go() } })
            WORLDS -> RpgMapPage(ui, engine, changed, { dialog.dismiss() }) { open(SHOP) }
            SHOP -> RpgShopPage(ui, engine, inner, changed) { showHelp() }
            BEASTS -> RpgBeastPage(ui, engine)
            else -> RpgHeroPage(ui, engine, inner, changed)
        }.also { pages[tab] = it }
        page.refresh()
        content.removeAllViews()
        content.addView(page.view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** Les options de la bande : une case par réglage (les chiffres des dégâts et des soins, ceux du butin). */
    private fun showOptions() {
        val s = engine.state
        ImmersiveAlertDialogBuilder(activity)
            .setTitle(R.string.rpg_options)
            .setMultiChoiceItems(arrayOf(activity.getString(R.string.rpg_damage_numbers), activity.getString(R.string.rpg_loot_numbers)),
                booleanArrayOf(s.damageText, s.lootText)) { _, which, on ->
                if (which == 0) s.damageText = on else s.lootText = on
                changed()
            }
            .setPositiveButton(android.R.string.ok, null)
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
        const val TAVERN = 1
        const val WORLDS = 2
        const val BEASTS = 3
        const val SHOP = 4
        /** La hauteur qu'il faut à côté de la bande pour s'y poser sans la couvrir (avant l'agrandissement de la tablette). */
        private const val MIN_ROOM = 440f
    }
}
