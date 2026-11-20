package com.Atom2Universe.app.crypto.rpg.ui

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.util.ImmersiveDialog

/**
 * La carte des mondes : une ligne par monde, avec l'étage atteint et son minerai. Toucher un monde ouvert
 * y envoie le héros ; un monde fermé montre ce qui l'ouvre (le boss de l'étage 10 du précédent).
 */
class RpgWorldSheet(private val activity: Activity, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val palette = KitPalette.from(activity)
    private val art = RpgGame.art(activity)
    private val format = RpgGame.format(activity)
    private val res = activity.resources
    private val dp = res.displayMetrics.density
    private val big = if (res.configuration.smallestScreenWidthDp >= 600) 1.25f else 1f

    private fun px(v: Float) = (v * dp * big).toInt()

    private fun label(size: Float, color: Int, bold: Boolean = false) = TextView(activity).apply {
        textSize = size * big; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun surface(color: Int, radius: Float, stroke: Int, width: Float = 1f) = GradientDrawable().apply {
        cornerRadius = AppearanceStyle.corner(activity, radius); setColor(color)
        setStroke((width * dp).toInt().coerceAtLeast(1), stroke)
    }

    fun show() {
        val dialog = ImmersiveDialog(activity)
        val s = engine.state
        val names = res.getStringArray(R.array.rpg_worlds)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = surface(palette.surface, 20f, palette.outline)
            setPadding(px(16f), px(12f), px(16f), px(12f))
        }
        root.addView(label(18f, palette.text, bold = true).apply { setText(R.string.rpg_worlds_title); setPadding(0, 0, 0, px(6f)) })
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        for (world in RpgWorld.ALL.indices) {
            val open = s.unlocked(world)
            val here = world == s.world
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = surface(if (here) palette.cellHighlight else palette.raised, 14f, if (here) palette.accent else palette.outline, if (here) 2f else 1f)
                setPadding(px(10f), px(8f), px(12f), px(8f))
                alpha = if (open) 1f else .5f
            }
            // Son premier monstre pour le reconnaître, ou un cadenas.
            val picture = if (open) art.foe(world, RpgFoe.SLIME, 1)[0] else art.sprite("lock", 2)
            row.addView(RpgPixelView(activity, picture), LinearLayout.LayoutParams(px(46f), px(40f)))
            val text = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(px(10f), 0, px(8f), 0) }
            text.addView(label(15f, palette.text, bold = true).apply { this.text = names[world] })
            text.addView(label(12f, palette.secondary).apply {
                this.text = if (open) activity.getString(R.string.rpg_floor, s.floors[world])
                else activity.getString(R.string.rpg_join2, names[world - 1], activity.getString(R.string.rpg_floor, RpgWorld.STEP))
            })
            row.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (open) {
                row.addView(RpgPixelView(activity, art.ore(world)), LinearLayout.LayoutParams(px(20f), px(20f)))
                row.addView(label(14f, palette.text, bold = true).apply { this.text = format.short(s.ores[world]); setPadding(px(4f), 0, 0, 0) })
                if (!here) row.setOnClickListener {
                    if (engine.travel(world)) onChanged()
                    dialog.dismiss()
                }
            }
            list.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6f) })
        }
        root.addView(ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false })

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.window?.setLayout(minOf((res.displayMetrics.widthPixels * .9f).toInt(), px(420f)), ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.window?.setGravity(Gravity.CENTER)
        dialog.show()
    }
}
