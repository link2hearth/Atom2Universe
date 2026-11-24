package com.Atom2Universe.app.crypto.rpg.ui

import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgAlly
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgPet
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.pixel.PxSprite
import com.google.android.flexbox.FlexboxLayout
import java.util.Locale

/**
 * La taverne : les compagnons qu'on recrute et qu'on entraîne, puis les familiers. Un de chaque par monde ; tous
 * ceux qu'on a suivent le héros. Chacun est une case carrée : son dessin, son niveau et ce qu'il apporte (un
 * compagnon recruté : ses dégâts par seconde ou ses soins, sa fiche [RpgAllyWindow] d'un toucher ; un familier : son
 * bonus, sa robe d'un toucher).
 */
internal class RpgTeamPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                           private val onArrange: (() -> Unit)? = null) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val res = ui.res
    private val stats = res.getStringArray(R.array.rpg_stats)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT
    /** Le côté d'une case, le même pour les compagnons et les familiers. */
    private val side get() = px(if (ui.wide) 92f else 76f)

    private fun changed() { refresh(); onChanged() }

    private fun section(text: String) {
        list.addView(ui.label(13f, palette.secondary, bold = true).apply { this.text = text; setPadding(0, px(if (list.childCount == 0) 2f else 10f), 0, 0) })
    }

    private var resRow: android.view.ViewGroup? = null
    private var resKey = ""
    private var shape = ""

    /** Ce qui change la page elle-même : le niveau de chaque familier, chaque compagnon recruté ou non, son monde ouvert ou non. */
    private fun shapeOf(s: com.Atom2Universe.app.crypto.rpg.engine.RpgState) =
        RpgPet.ALL.joinToString(",") { "${s.pets[it.ordinal]}" } + "|" +
            RpgAlly.ALL.joinToString(",") { ally -> "${s.allies[ally.ordinal] > 0}:${s.unlocked(ally.world)}" }

    /** Pendant que la taverne est ouverte : les ressources montent, la page se refait si un familier change de niveau. */
    override fun tick() {
        val s = engine.state
        if (shapeOf(s) != shape) { refresh(); return }
        val key = ui.resourceKey(s)
        if (key != resKey) { resKey = key; resRow?.let { ui.fillResources(it, s) } }
    }

    /** Une case vide de la grille [grid] : le cadre, pâle si [dim], qui réagit à [tap]. */
    private fun cell(grid: FlexboxLayout, name: String, dim: Boolean, tap: (() -> Unit)?): FrameLayout {
        val cell = FrameLayout(activity).apply {
            background = ui.surface(palette.raised, 12f, palette.outline, 1f)
            contentDescription = name
            alpha = if (dim) .5f else 1f
            tap?.let { t -> setOnClickListener { t() } }
        }
        grid.addView(cell, FlexboxLayout.LayoutParams(side, side).apply { val m = px(3f); setMargins(m, m, m, m) })
        return cell
    }

    private fun picture(into: FrameLayout, sprite: PxSprite, margin: Float, top: Float = margin, bottom: Float = margin) =
        into.addView(RpgPixelView(activity, sprite), FrameLayout.LayoutParams(fill, fill).apply {
            setMargins(px(margin), px(top), px(margin), px(bottom))
        })

    /** Un petit texte centré sur une ligne. */
    private fun small(text: String, size: Float, color: Int, bold: Boolean) = ui.label(size, color, bold).apply {
        this.text = text; maxLines = 1; gravity = Gravity.CENTER; ellipsize = android.text.TextUtils.TruncateAt.END
    }

    /**
     * La ligne du bas d'une case, sur une seule ligne : la valeur en gras ([value]), puis ce qu'elle mesure ([what])
     * en plus discret.
     */
    private fun bottomLine(cell: FrameLayout, value: String, what: String) {
        val text = android.text.SpannableStringBuilder().apply {
            append(value, android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0)
            append(" ")
            append(what, android.text.style.ForegroundColorSpan(palette.secondary), 0)
        }
        cell.addView(small("", 10f, palette.text, false).apply { setText(text) },
            FrameLayout.LayoutParams(fill, wrap, Gravity.BOTTOM).apply { bottomMargin = px(4f); leftMargin = px(4f); rightMargin = px(4f) })
    }

    override fun refresh() {
        list.removeAllViews()
        val s = engine.state
        shape = shapeOf(s)
        // En haut, le détail des ressources : ce qu'on peut dépenser ici.
        resKey = ui.resourceKey(s)
        val top = ui.row()
        top.addView(ui.flow().also { resRow = it; ui.fillResources(it, s) }, LinearLayout.LayoutParams(0, wrap, 1f))
        // À droite : ranger l'équipe sur la bande, dès qu'il y a quelqu'un à déplacer.
        val arrange = onArrange
        if (arrange != null && (s.allies.any { it > 0 } || s.pets.any { it > 0 }))
            top.addView(ui.button(activity.getString(R.string.rpg_arrange), false, true, 13f, 13f, arrange))
        list.addView(top)

        // Les compagnons. Pas encore recruté : son dessin seul, pâle ; monde fermé : un cadenas, qui ne réagit pas.
        section(activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_companions),
            activity.getString(R.string.rpg_bag_count, s.allies.count { it > 0 }, RpgAlly.ALL.size)))
        art.syncAllyLooks(s.allyLook)
        val allies = ui.flow()
        val allyNames = res.getStringArray(R.array.rpg_allies)
        for (ally in RpgAlly.ALL) {
            val open = s.unlocked(ally.world)
            val cell = cell(allies, allyNames[ally.ordinal], s.allies[ally.ordinal] == 0,
                if (open) { { RpgAllyWindow(ui, engine) { changed() }.show(ally.ordinal) } } else null)
            val level = s.allies[ally.ordinal]
            if (!open) { picture(cell, art.sprite("lock", 2), 22f); continue }
            if (level == 0) { picture(cell, art.ally(ally.ordinal).idle.frames[0], 8f); continue }
            // Recruté : comme un familier, son niveau en haut (sur le plafond de son monde), ce qu'il fait en bas
            // (ses soins par coup pour la soigneuse, ses dégâts par seconde pour les autres).
            picture(cell, art.ally(ally.ordinal).idle.frames[0], 12f, top = 16f, bottom = 16f)
            cell.addView(small(activity.getString(R.string.rpg_ally_level, level, s.levels[ally.world]), 10f, palette.secondary, false),
                FrameLayout.LayoutParams(fill, wrap, Gravity.TOP).apply { topMargin = px(3f); leftMargin = px(4f); rightMargin = px(4f) })
            val value = if (ally.heals) engine.allyHeal(ally, level) else engine.allyHit(ally, level) / ally.interval
            bottomLine(cell, ui.format.short(value), activity.getString(if (ally.heals) R.string.rpg_ally_heal else R.string.rpg_ally_dps))
        }
        list.addView(allies, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(3f) })

        // Les familiers : le dessin, son niveau en haut, son bonus en bas (« +30,5 % » puis la qualité). Pas encore
        // trouvé : un cadenas.
        val petNames = res.getStringArray(R.array.rpg_pets)
        art.syncCoats(s.petCoat)
        section(activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_familiars),
            activity.getString(R.string.rpg_bag_count, s.pets.count { it > 0 }, RpgPet.ALL.size)))
        val pets = ui.flow()
        for (pet in RpgPet.ALL) {
            val level = s.pets[pet.ordinal]
            if (level == 0) { picture(cell(pets, petNames[pet.ordinal], true, null), art.sprite("lock", 2), 22f); continue }
            // Un toucher ouvre sa bulle ([RpgCoatPicker]) : le choix de sa robe quand il en a plusieurs, et l'œil qui le cache de la bande.
            val cell = cell(pets, petNames[pet.ordinal], false) { RpgCoatPicker(ui, engine) { changed() }.show(pet.ordinal) }
            picture(cell, art.petIdle(pet.ordinal).frames[0], 14f, top = 16f, bottom = 16f)
            val value = String.format(Locale.getDefault(), "%.1f", RpgRules.petBonus(pet, level))
            cell.addView(small(activity.getString(R.string.rpg_item_level, level), 10f, palette.secondary, false),
                FrameLayout.LayoutParams(fill, wrap, Gravity.TOP).apply { topMargin = px(3f); leftMargin = px(4f); rightMargin = px(4f) })
            bottomLine(cell, activity.getString(R.string.rpg_ally_percent, value), stats[pet.stat.ordinal])
        }
        list.addView(pets, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(3f) })
    }
}
