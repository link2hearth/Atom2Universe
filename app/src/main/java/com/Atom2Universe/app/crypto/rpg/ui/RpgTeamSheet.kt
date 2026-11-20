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
import com.Atom2Universe.app.crypto.rpg.engine.RpgAlly
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgPet
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.util.ImmersiveDialog
import java.util.Locale

/**
 * La taverne : les compagnons qu'on recrute, qu'on entraîne et qu'on met dans l'équipe, puis les familiers
 * qu'on nourrit et dont un seul suit le héros. Un compagnon se paie en or et avec le minerai de son monde,
 * un familier se nourrit du minerai du sien.
 */
class RpgTeamSheet(private val activity: Activity, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val palette = KitPalette.from(activity)
    private val art = RpgGame.art(activity)
    private val format = RpgGame.format(activity)
    private val res = activity.resources
    private val dp = res.displayMetrics.density
    private val big = if (res.configuration.smallestScreenWidthDp >= 600) 1.25f else 1f
    private val worlds = res.getStringArray(R.array.rpg_worlds)
    private val stats = res.getStringArray(R.array.rpg_stats)
    private val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

    private fun px(v: Float) = (v * dp * big).toInt()

    private fun label(size: Float, color: Int, bold: Boolean = false) = TextView(activity).apply {
        textSize = size * big; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun surface(color: Int, radius: Float, stroke: Int, width: Float = 1f) = GradientDrawable().apply {
        cornerRadius = AppearanceStyle.corner(activity, radius); setColor(color)
        if (stroke != 0) setStroke((width * dp).toInt().coerceAtLeast(1), stroke)
    }

    fun show() {
        val dialog = ImmersiveDialog(activity)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = surface(palette.surface, 20f, palette.outline)
            setPadding(px(16f), px(12f), px(16f), px(12f))
        }
        root.addView(label(18f, palette.text, bold = true).apply { setText(R.string.rpg_tavern_title) })
        root.addView(ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.window?.setLayout(minOf((res.displayMetrics.widthPixels * .94f).toInt(), px(480f)), (res.displayMetrics.heightPixels * .86f).toInt())
        dialog.window?.setGravity(Gravity.CENTER)
        refresh()
        dialog.show()
    }

    private fun changed() { refresh(); onChanged() }

    private fun section(text: String) {
        list.addView(label(13f, palette.secondary, bold = true).apply { this.text = text; setPadding(0, px(12f), 0, px(2f)) })
    }

    /** Une ligne : l'image, deux lignes de texte, puis à droite ce que ça coûte et les boutons. */
    private fun row(picture: PxSprite, title: String, subtitle: String, highlighted: Boolean, dim: Boolean,
                    fill: (LinearLayout) -> Unit): LinearLayout {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = surface(if (highlighted) palette.cellHighlight else palette.raised, 14f,
                if (highlighted) palette.accent else palette.outline, if (highlighted) 2f else 1f)
            setPadding(px(10f), px(8f), px(10f), px(8f))
            alpha = if (dim) .5f else 1f
        }
        val top = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(RpgPixelView(activity, picture), LinearLayout.LayoutParams(px(44f), px(44f)))
        val text = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(px(10f), 0, 0, 0) }
        text.addView(label(15f, palette.text, bold = true).apply { this.text = title })
        text.addView(label(12f, palette.secondary).apply { this.text = subtitle })
        top.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(top)
        val actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL or Gravity.END }
        fill(actions)
        if (actions.childCount > 0) row.addView(actions, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(4f) })
        list.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6f) })
        return row
    }

    private fun price(into: LinearLayout, icon: PxSprite, text: String, enough: Boolean) {
        into.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(18f), px(18f)).apply { leftMargin = px(8f) })
        into.addView(label(13f, if (enough) palette.text else palette.error).apply { this.text = text; setPadding(px(3f), 0, 0, 0) })
    }

    private fun button(into: LinearLayout, textRes: Int, main: Boolean, enabled: Boolean, action: () -> Unit) {
        into.addView(TextView(activity).apply {
            setText(textRes); textSize = 13f * big; typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (main) palette.onAccent else palette.text)
            background = surface(if (main) palette.accent else palette.surface, 16f, if (main) 0 else palette.outline)
            setPadding(px(14f), px(7f), px(14f), px(7f))
            alpha = if (enabled) 1f else .4f
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = px(10f) })
    }

    private fun refresh() {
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
                    price(actions, art.sprite("coin"), format.short(RpgRules.recruitGold(ally)), s.gold >= RpgRules.recruitGold(ally))
                    price(actions, ore, RpgRules.recruitOre(ally).toString(), s.ores[ally.world] >= RpgRules.recruitOre(ally))
                    button(actions, R.string.rpg_recruit, true, engine.canRecruit(ally)) { if (engine.recruit(ally)) changed() }
                } else {
                    if (level < s.level) {
                        price(actions, art.sprite("coin"), format.short(RpgRules.trainGold(ally, level)), s.gold >= RpgRules.trainGold(ally, level))
                        price(actions, ore, RpgRules.trainOre(level).toString(), s.ores[ally.world] >= RpgRules.trainOre(level))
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
            val line = row(if (found) art.pet(pet.ordinal)[0] else art.sprite("lock", 2), petNames[pet.ordinal], subtitle,
                found && s.pet == pet.ordinal, !found) { actions ->
                if (!found) return@row
                if (level < RpgRules.PET_MAX) price(actions, art.ore(pet.ordinal), RpgRules.feedOre(level).toString(), s.ores[pet.ordinal] >= RpgRules.feedOre(level))
                button(actions, R.string.rpg_feed, false, engine.canFeed(pet)) { if (engine.feed(pet)) changed() }
                button(actions, R.string.rpg_follow, s.pet == pet.ordinal, true) { if (engine.choosePet(pet)) changed() }
            }
            line.tag = pet
        }
    }
}
