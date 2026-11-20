package com.Atom2Universe.app.crypto.rpg.ui

import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld

/**
 * La carte des mondes : une ligne par monde, avec l'étage atteint et son minerai. Toucher un monde ouvert
 * y envoie le héros et referme le panneau ([close]) ; un monde fermé montre ce qui l'ouvre (le boss de
 * l'étage 10 du précédent).
 */
internal class RpgWorldPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                            private val close: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_worlds)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)

    override fun refresh() {
        list.removeAllViews()
        val s = engine.state
        for (world in RpgWorld.ALL.indices) {
            val open = s.unlocked(world)
            val here = world == s.world
            val row = ui.row().apply {
                background = ui.surface(if (here) palette.cellHighlight else palette.raised, 14f, if (here) palette.accent else palette.outline, if (here) 2f else 1f)
                setPadding(px(10f), px(8f), px(12f), px(8f))
                alpha = if (open) 1f else .5f
            }
            // Son premier monstre pour le reconnaître, ou un cadenas.
            val picture = if (open) art.foe(world, RpgFoe.SLIME, 1)[0] else art.sprite("lock", 2)
            row.addView(RpgPixelView(activity, picture), LinearLayout.LayoutParams(px(46f), px(40f)))
            val text = ui.column().apply { setPadding(px(10f), 0, px(8f), 0) }
            text.addView(ui.label(15f, palette.text, bold = true).apply { this.text = names[world] })
            text.addView(ui.label(12f, palette.secondary).apply {
                this.text = if (open) activity.getString(R.string.rpg_floor, s.floors[world])
                else activity.getString(R.string.rpg_join2, names[world - 1], activity.getString(R.string.rpg_floor, RpgWorld.STEP))
            })
            row.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (open) {
                row.addView(RpgPixelView(activity, art.ore(world)), LinearLayout.LayoutParams(px(20f), px(20f)))
                row.addView(ui.label(14f, palette.text, bold = true).apply { this.text = ui.format.short(s.ores[world]); setPadding(px(4f), 0, 0, 0) })
                if (!here) row.setOnClickListener {
                    if (engine.travel(world)) onChanged()
                    close()
                }
            }
            list.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6f) })
        }
    }
}
