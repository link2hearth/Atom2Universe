package com.Atom2Universe.app.crypto.rpg.ui

import android.app.Activity
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.util.ImmersiveAlertDialogBuilder
import com.Atom2Universe.app.util.ImmersiveDialog

/**
 * Le panneau de l'Aventure : trois onglets (héros et sac, taverne, mondes) dans une seule fenêtre, pour passer
 * de l'un à l'autre sans la refermer. Le combat continue derrière ; [onChanged] prévient la bande quand
 * quelque chose a changé.
 */
class RpgPanel(private val activity: Activity, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val ui = RpgUi(activity)
    private val palette = ui.palette
    private val pages = arrayOfNulls<RpgPage>(3)
    private val tabs = ArrayList<TextView>()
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

    fun show(tab: Int) {
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), ui.px(520f))
        inner = width - 2 * ui.px(14f)
        val root = ui.column().apply {
            background = ui.surface(palette.surface, 20f, palette.outline)
            setPadding(ui.px(14f), ui.px(10f), ui.px(14f), ui.px(12f))
        }
        // En-tête : les onglets, puis l'aide et la fermeture.
        val header = ui.row()
        val titles = intArrayOf(R.string.rpg_sheet_title, R.string.rpg_tavern_title, R.string.rpg_worlds_title)
        for (i in titles.indices) {
            val tab = TextView(activity).apply {
                setText(titles[i])
                textSize = 14f * ui.big; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; maxLines = 1
                minHeight = ui.px(RpgUi.CHIP)
                setOnClickListener { open(i) }
            }
            tabs.add(tab)
            header.addView(tab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = ui.px(6f) })
        }
        header.addView(ui.chip(activity.getString(R.string.rpg_help_symbol)) { showHelp() }.apply { contentDescription = activity.getString(R.string.rpg_help) })
        ui.add(header, ui.chip(activity.getString(R.string.rpg_close_symbol)) { dialog.dismiss() }.apply { contentDescription = activity.getString(R.string.rpg_close) }, 6f)
        root.addView(header)
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = ui.px(8f) })

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.window?.setLayout(width, (metrics.heightPixels * .9f).toInt())
        dialog.window?.setGravity(Gravity.CENTER)
        open(tab)
        dialog.show()
    }

    private fun open(tab: Int) {
        current = tab
        for (i in tabs.indices) {
            val on = i == tab
            tabs[i].setTextColor(if (on) palette.text else palette.secondary)
            tabs[i].background = ui.surface(if (on) palette.cellHighlight else palette.raised, 18f, if (on) palette.accent else palette.outline, if (on) 2f else 1f)
            tabs[i].isSelected = on
        }
        val page = pages[tab] ?: when (tab) {
            TAVERN -> RpgTeamPage(ui, engine, onChanged)
            WORLDS -> RpgWorldPage(ui, engine, onChanged) { dialog.dismiss() }
            else -> RpgHeroPage(ui, engine, inner, onChanged)
        }.also { pages[tab] = it }
        page.refresh()
        content.removeAllViews()
        content.addView(page.view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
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
    }
}
