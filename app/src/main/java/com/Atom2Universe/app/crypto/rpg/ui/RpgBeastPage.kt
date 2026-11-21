package com.Atom2Universe.app.crypto.rpg.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgStat
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.pixel.PxSprite
import java.util.Locale

/**
 * Le bestiaire : une case par monstre, rangées par monde (ceux qui sont ouverts), puis le cimetière des zombies une
 * fois le premier battu. Chaque case montre le monstre, combien de fois il a été battu et le palier suivant, ce que
 * ses paliers donnent contre lui, et combien de fois il portait une aura. Un monstre jamais battu reste une ombre.
 * Les compteurs suivent le combat qui continue derrière la fenêtre.
 */
internal class RpgBeastPage(private val ui: RpgUi, private val engine: RpgEngine) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_beasts)
    private val worlds = ui.res.getStringArray(R.array.rpg_worlds)
    private val attack = ui.res.getStringArray(R.array.rpg_stats)[RpgStat.ATTACK.ordinal]
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    /** Une case et ce qui y change pendant le combat. */
    private inner class Cell(val beast: Int) {
        val count = ui.label(12f, palette.secondary).apply { maxLines = 1 }
        val bonus = ui.label(13f, palette.accent, bold = true).apply { maxLines = 1 }
        val auras = ui.label(12f, palette.secondary).apply { maxLines = 1 }
        val flame = RpgPixelView(activity, art.sprite("flame"))
        val gauge = RpgGauge(activity, palette)
        var shown = -1L

        fun bind() {
            val s = engine.state
            val kills = s.slain[beast]
            if (kills == shown) return
            shown = kills
            val tier = RpgRules.beastTier(beast, kills)
            val goal = RpgRules.beastGoal(beast, tier)
            val from = if (tier == 0) 0L else RpgRules.beastGoal(beast, tier - 1)
            count.text = activity.getString(R.string.rpg_progress, ui.format.short(kills.toDouble()), ui.format.short(goal.toDouble()))
            gauge.fraction = (kills - from).toFloat() / (goal - from)
            bonus.text = if (tier == 0) "" else activity.getString(R.string.rpg_bonus_line,
                String.format(Locale.getDefault(), "%.0f", RpgRules.BEAST_STEP * tier), attack)
            val n = s.auraSlain[beast]
            auras.text = ui.format.short(n.toDouble())
            auras.visibility = if (n > 0) View.VISIBLE else View.GONE
            flame.visibility = auras.visibility
        }
    }

    private val cells = ArrayList<Cell>()
    private var shape = ""

    /** Ce qui change la forme de la page : les mondes ouverts et les monstres déjà rencontrés. */
    private fun shapeKey(): String {
        val s = engine.state
        return buildString {
            for (w in RpgWorld.ALL.indices) append(if (s.unlocked(w)) '1' else '0')
            for (k in s.slain) append(if (k > 0) 'x' else '.')
        }
    }

    private val shadows = HashMap<Int, PxSprite>()

    /** Le dessin d'un monstre, ou son ombre tant qu'il n'a jamais été battu. */
    private fun picture(beast: Int, known: Boolean): PxSprite {
        val sp = art.beast(beast).anim.frames[0]
        if (known) return sp
        return shadows.getOrPut(beast) { PxSprite(sp.w, sp.h, IntArray(sp.px.size) { if (sp.px[it] != 0) palette.outline else 0 }) }
    }

    private fun cell(beast: Int): View {
        val known = engine.state.slain[beast] > 0
        val box = ui.row().apply {
            background = ui.surface(palette.raised, 12f, palette.outline)
            setPadding(px(6f), px(5f), px(8f), px(5f))
        }
        box.addView(RpgPixelView(activity, picture(beast, known)), LinearLayout.LayoutParams(px(42f), px(42f)))
        val text = ui.column().apply { setPadding(px(8f), 0, 0, 0) }
        text.addView(ui.label(13f, if (known) palette.text else palette.tertiary, bold = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            this.text = if (known) names[beast] else activity.getString(R.string.rpg_unknown)
        })
        if (known) {
            val c = Cell(beast)
            val line = ui.row()
            line.addView(c.count, LinearLayout.LayoutParams(0, wrap, 1f))
            line.addView(c.flame, LinearLayout.LayoutParams(px(13f), px(13f)))
            line.addView(c.auras.apply { setPadding(px(2f), 0, px(8f), 0) })
            line.addView(c.bonus)
            text.addView(line)
            text.addView(c.gauge, LinearLayout.LayoutParams(fill, px(3f)).apply { topMargin = px(3f) })
            c.bind()
            cells.add(c)
        }
        box.addView(text, LinearLayout.LayoutParams(0, wrap, 1f))
        return box
    }

    private fun group(title: String, from: Int, count: Int, first: Boolean) {
        list.addView(ui.label(13f, palette.secondary, bold = true).apply {
            text = title
            setPadding(px(2f), px(if (first) 0f else 10f), 0, px(2f))
        })
        // Deux cases par rangée quand la page est large, une seule sinon.
        val perRow = if (ui.wide) 2 else 1
        var line = ui.row()
        for (k in 0 until count) {
            if (k % perRow == 0) {
                line = ui.row().apply { isBaselineAligned = false }
                list.addView(line, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
            }
            line.addView(cell(from + k), LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(if (k % perRow == 0) 0f else 5f) })
        }
        // Une rangée incomplète garde des cases de la même largeur.
        if (count % perRow != 0) line.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f).apply { leftMargin = px(5f) })
    }

    override fun refresh() {
        list.removeAllViews()
        cells.clear()
        shape = shapeKey()
        val s = engine.state
        var first = true
        for (w in RpgWorld.ALL.indices) {
            if (!s.unlocked(w)) continue
            group(worlds[w], w * RpgRules.WORLD_BEASTS, RpgRules.WORLD_BEASTS, first)
            first = false
        }
        val yard = RpgWorld.ALL.size * RpgRules.WORLD_BEASTS
        if ((yard until RpgRules.BEASTS).any { s.slain[it] > 0 }) group(activity.getString(R.string.rpg_graveyard), yard, RpgRules.BEASTS - yard, first)
    }

    override fun tick() {
        if (shapeKey() != shape) refresh() else for (c in cells) c.bind()
    }
}
