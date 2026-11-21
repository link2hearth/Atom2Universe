package com.Atom2Universe.app.crypto.rpg.ui

import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgAlly
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgPet
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.pixel.PxSprite
import java.util.Locale

/**
 * La taverne : les compagnons qu'on recrute et qu'on entraîne, puis les familiers qu'on nourrit. Un de chaque
 * par monde ; tous ceux qu'on a suivent le héros. Un compagnon se paie en or et avec le minerai de son monde,
 * un familier se nourrit du minerai du sien.
 */
internal class RpgTeamPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val format = ui.format
    private val res = ui.res
    private val worlds = res.getStringArray(R.array.rpg_worlds)
    private val stats = res.getStringArray(R.array.rpg_stats)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fillWidth = ViewGroup.LayoutParams.MATCH_PARENT

    private fun changed() { refresh(); onChanged() }

    private fun section(text: String) {
        list.addView(ui.label(13f, palette.secondary, bold = true).apply { this.text = text; setPadding(0, px(if (list.childCount == 0) 2f else 10f), 0, 0) })
    }

    /**
     * Une ligne compacte : l'image, le nom et son niveau, ce qu'il fait, puis à droite ce que ça coûte et les
     * boutons. Sur un écran étroit les boutons passent dessous et les textes tiennent sur une seule ligne.
     */
    private fun row(picture: PxSprite, title: String, level: String?, subtitle: String, highlighted: Boolean, dim: Boolean,
                    fill: (LinearLayout) -> Unit) {
        val box = (if (ui.wide) ui.row() else ui.column()).apply {
            background = ui.surface(if (highlighted) palette.cellHighlight else palette.raised, 12f,
                if (highlighted) palette.accent else palette.outline, if (highlighted) 2f else 1f)
            setPadding(px(8f), px(5f), px(8f), px(5f))
            alpha = if (dim) .5f else 1f
        }
        val name = ui.label(14f, palette.text, bold = true).apply { text = title; maxLines = 1 }
        val rank = level?.let { ui.label(12f, palette.secondary).apply { text = it; maxLines = 1; setPadding(px(8f), 0, 0, 0) } }
        val what = ui.label(12f, palette.secondary).apply { text = subtitle; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val actions = ui.row(Gravity.CENTER_VERTICAL or Gravity.END)
        fill(actions)
        if (ui.wide) {
            box.addView(RpgPixelView(activity, picture), LinearLayout.LayoutParams(px(34f), px(34f)))
            val text = ui.column().apply { setPadding(px(8f), 0, 0, 0) }
            text.addView(ui.row(Gravity.BOTTOM).apply { addView(name); rank?.let { addView(it) } })
            text.addView(what)
            box.addView(text, LinearLayout.LayoutParams(0, wrap, 1f))
            if (actions.childCount > 0) box.addView(actions)
        } else {
            val top = ui.row()
            top.addView(RpgPixelView(activity, picture), LinearLayout.LayoutParams(px(28f), px(28f)))
            top.addView(name.apply { setPadding(px(8f), 0, 0, 0) })
            rank?.let { top.addView(it) }
            top.addView(what.apply { setPadding(px(8f), 0, 0, 0) }, LinearLayout.LayoutParams(0, wrap, 1f))
            box.addView(top)
            if (actions.childCount > 0) box.addView(actions, LinearLayout.LayoutParams(fillWidth, wrap).apply { topMargin = px(2f) })
        }
        list.addView(box, LinearLayout.LayoutParams(fillWidth, wrap).apply { topMargin = px(5f) })
    }

    private fun button(into: LinearLayout, textRes: Int, main: Boolean, enabled: Boolean, action: () -> Unit) =
        ui.add(into, ui.button(activity.getString(textRes), main, enabled, 13f, 13f, action), 8f)

    override fun refresh() {
        list.removeAllViews()
        val s = engine.state
        // En haut, le détail des ressources : ce qu'on peut dépenser ici.
        list.addView(ui.row().also { ui.fillResources(it, s) })
        val allyNames = res.getStringArray(R.array.rpg_allies)
        val roles = res.getStringArray(R.array.rpg_ally_roles)
        section(activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_companions),
            activity.getString(R.string.rpg_bag_count, s.allies.count { it > 0 }, RpgAlly.ALL.size)))
        for (ally in RpgAlly.ALL) {
            val level = s.allies[ally.ordinal]
            val open = s.unlocked(ally.world)
            val picture = if (open) art.ally(ally.ordinal).idle.frames[0] else art.sprite("lock", 2)
            // Fermé : le monde qui l'ouvre, à la place de ce qu'il fait.
            val subtitle = if (open) roles[ally.ordinal] else worlds[ally.world]
            row(picture, allyNames[ally.ordinal], if (level > 0) activity.getString(R.string.rpg_item_level, level) else null,
                subtitle, false, !open) { actions ->
                if (!open) return@row
                val ore = art.ore(ally.world)
                if (level == 0) {
                    ui.price(actions, art.sprite("coin"), format.short(RpgRules.recruitGold(ally)), s.gold >= RpgRules.recruitGold(ally))
                    ui.price(actions, ore, RpgRules.recruitOre(ally).toString(), s.ores[ally.world] >= RpgRules.recruitOre(ally))
                    button(actions, R.string.rpg_recruit, true, engine.canRecruit(ally)) { if (engine.recruit(ally)) changed() }
                } else {
                    if (level < s.levels[ally.world]) {
                        ui.price(actions, art.sprite("coin"), format.short(RpgRules.trainGold(ally, level)), s.gold >= RpgRules.trainGold(ally, level))
                        ui.price(actions, ore, RpgRules.trainOre(level).toString(), s.ores[ally.world] >= RpgRules.trainOre(level))
                    }
                    button(actions, R.string.rpg_train, false, engine.canTrain(ally)) { if (engine.train(ally)) changed() }
                }
            }
        }

        val petNames = res.getStringArray(R.array.rpg_pets)
        section(activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_familiars),
            activity.getString(R.string.rpg_bag_count, s.pets.count { it > 0 }, RpgPet.ALL.size)))
        for (pet in RpgPet.ALL) {
            val level = s.pets[pet.ordinal]
            val found = level > 0
            val bonus = activity.getString(R.string.rpg_bonus_line,
                String.format(Locale.getDefault(), "%.1f", RpgRules.petBonus(pet, level.coerceAtLeast(1))), stats[pet.stat.ordinal])
            val subtitle = if (found) bonus else activity.getString(R.string.rpg_join2, worlds[pet.ordinal], bonus)
            row(if (found) art.pet(pet.ordinal).frames[0] else art.sprite("lock", 2), petNames[pet.ordinal],
                if (found) activity.getString(R.string.rpg_item_level, level) else null, subtitle,
                false, !found) { actions ->
                if (!found) return@row
                if (level < RpgRules.PET_MAX) ui.price(actions, art.ore(pet.ordinal), RpgRules.feedOre(level).toString(), s.ores[pet.ordinal] >= RpgRules.feedOre(level))
                button(actions, R.string.rpg_feed, false, engine.canFeed(pet)) { if (engine.feed(pet)) changed() }
            }
        }
    }
}
