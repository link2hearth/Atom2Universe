package com.Atom2Universe.app.crypto.rpg.ui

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
 * La taverne : les compagnons qu'on recrute, qu'on entraîne et qu'on met dans l'équipe, puis les familiers
 * qu'on nourrit et dont un seul suit le héros. Un compagnon se paie en or et avec le minerai de son monde,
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

    private fun changed() { refresh(); onChanged() }

    private fun section(text: String) {
        list.addView(ui.label(13f, palette.secondary, bold = true).apply { this.text = text; setPadding(0, px(12f), 0, px(2f)) })
    }

    /** Une ligne : l'image, deux lignes de texte, puis dessous à droite ce que ça coûte et les boutons. */
    private fun row(picture: PxSprite, title: String, subtitle: String, highlighted: Boolean, dim: Boolean,
                    fill: (LinearLayout) -> Unit): LinearLayout {
        val row = ui.column().apply {
            background = ui.surface(if (highlighted) palette.cellHighlight else palette.raised, 14f,
                if (highlighted) palette.accent else palette.outline, if (highlighted) 2f else 1f)
            setPadding(px(10f), px(8f), px(10f), px(8f))
            alpha = if (dim) .5f else 1f
        }
        val top = ui.row()
        top.addView(RpgPixelView(activity, picture), LinearLayout.LayoutParams(px(44f), px(44f)))
        val text = ui.column().apply { setPadding(px(10f), 0, 0, 0) }
        text.addView(ui.label(15f, palette.text, bold = true).apply { this.text = title })
        text.addView(ui.label(12f, palette.secondary).apply { this.text = subtitle })
        top.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(top)
        val actions = ui.row(Gravity.CENTER_VERTICAL or Gravity.END)
        fill(actions)
        if (actions.childCount > 0) row.addView(actions, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(4f) })
        list.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6f) })
        return row
    }

    private fun button(into: LinearLayout, textRes: Int, main: Boolean, enabled: Boolean, action: () -> Unit) =
        ui.add(into, ui.button(activity.getString(textRes), main, enabled, 13f, 14f, action), 10f)

    override fun refresh() {
        list.removeAllViews()
        val s = engine.state
        val allyNames = res.getStringArray(R.array.rpg_allies)
        val roles = res.getStringArray(R.array.rpg_ally_roles)
        var inTeam = 0
        for (i in 0 until s.teamSlots()) if (s.team[i] >= 0) inTeam++
        section(activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_companions),
            activity.getString(R.string.rpg_bag_count, inTeam, s.teamSlots())))
        for (ally in RpgAlly.ALL) {
            val level = s.allies[ally.ordinal]
            val open = s.unlocked(ally.world)
            val picture = if (open) art.ally(ally.ordinal)[0] else art.sprite("lock", 2)
            val subtitle = when {
                !open -> worlds[ally.world]
                level == 0 -> roles[ally.ordinal]
                else -> activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_item_level, level), roles[ally.ordinal])
            }
            row(picture, allyNames[ally.ordinal], subtitle, level > 0 && s.inTeam(ally.ordinal), !open) { actions ->
                if (!open) return@row
                val ore = art.ore(ally.world)
                if (level == 0) {
                    ui.price(actions, art.sprite("coin"), format.short(RpgRules.recruitGold(ally)), s.gold >= RpgRules.recruitGold(ally))
                    ui.price(actions, ore, RpgRules.recruitOre(ally).toString(), s.ores[ally.world] >= RpgRules.recruitOre(ally))
                    button(actions, R.string.rpg_recruit, true, engine.canRecruit(ally)) { if (engine.recruit(ally)) changed() }
                } else {
                    if (level < s.level) {
                        ui.price(actions, art.sprite("coin"), format.short(RpgRules.trainGold(ally, level)), s.gold >= RpgRules.trainGold(ally, level))
                        ui.price(actions, ore, RpgRules.trainOre(level).toString(), s.ores[ally.world] >= RpgRules.trainOre(level))
                    }
                    button(actions, R.string.rpg_train, false, engine.canTrain(ally)) { if (engine.train(ally)) changed() }
                    button(actions, R.string.rpg_in_team, s.inTeam(ally.ordinal), true) { if (engine.toggleTeam(ally)) changed() }
                }
            }
        }

        val petNames = res.getStringArray(R.array.rpg_pets)
        section(activity.getString(R.string.rpg_familiars))
        for (pet in RpgPet.ALL) {
            val level = s.pets[pet.ordinal]
            val found = level > 0
            val bonus = activity.getString(R.string.rpg_bonus_line,
                String.format(Locale.getDefault(), "%.1f", RpgRules.petBonus(pet, level.coerceAtLeast(1))), stats[pet.stat.ordinal])
            val subtitle = if (found) activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_item_level, level), bonus)
                else activity.getString(R.string.rpg_join2, worlds[pet.ordinal], bonus)
            row(if (found) art.pet(pet.ordinal)[0] else art.sprite("lock", 2), petNames[pet.ordinal], subtitle,
                found && s.pet == pet.ordinal, !found) { actions ->
                if (!found) return@row
                if (level < RpgRules.PET_MAX) ui.price(actions, art.ore(pet.ordinal), RpgRules.feedOre(level).toString(), s.ores[pet.ordinal] >= RpgRules.feedOre(level))
                button(actions, R.string.rpg_feed, false, engine.canFeed(pet)) { if (engine.feed(pet)) changed() }
                button(actions, R.string.rpg_follow, s.pet == pet.ordinal, true) { if (engine.choosePet(pet)) changed() }
            }
        }
    }
}
