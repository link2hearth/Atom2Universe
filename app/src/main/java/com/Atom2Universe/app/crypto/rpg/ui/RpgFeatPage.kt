package com.Atom2Universe.app.crypto.rpg.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgFeat
import com.Atom2Universe.app.crypto.rpg.engine.RpgPrize
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.pixel.PxSprite

/**
 * Les succès : une ligne par succès, avec où il en est de son palier et ce que ce palier rapporte (or, minerai,
 * vivres, poussière, pierres runiques : [RpgRules.featPrize], qui suit la progression). Les paliers atteints d'un
 * succès se prennent tous d'une seule touche ; les succès à prendre viennent en tête, ceux qui sont terminés à la
 * fin. En haut, l'aide du jeu ([onHelp]) à gauche, puis ce que le joueur possède.
 */
internal class RpgFeatPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                           private val onHelp: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_feats)
    private val rarities = ui.res.getStringArray(R.array.rpg_rarities)
    private val list = ui.column()
    private val purse = ui.flow()
    private var purseKey = ""
    private var rowsKey = ""
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    private fun icon(feat: RpgFeat): PxSprite = when (feat) {
        RpgFeat.FLOOR -> art.sprite("stairs", 2)
        RpgFeat.WORLDS -> art.sprite("map")
        RpgFeat.LEVEL -> art.sprite("level", 2)
        RpgFeat.KILLS -> art.sprite("skull", 2)
        RpgFeat.BOSSES -> art.sprite("crown", 2)
        RpgFeat.RARITY -> art.sprite("bag", 2)
        RpgFeat.FORGE -> art.sprite("hammer", 2)
        RpgFeat.ALLIES -> art.sprite("mug", 2)
        RpgFeat.PETS -> art.sprite("heart", 2)
    }

    /** Un chiffre de succès en clair : une rareté par son nom, une forge en « +8 », le reste en nombre court. */
    private fun amount(feat: RpgFeat, value: Long): String = when (feat) {
        RpgFeat.RARITY -> rarities[value.toInt().coerceIn(0, rarities.size - 1)]
        RpgFeat.FORGE -> activity.getString(R.string.rpg_item_forge, value.toInt())
        else -> ui.format.short(value.toDouble())
    }

    /** Une récompense : chaque ressource avec son image, l'or d'abord, les pierres runiques à la fin. */
    private fun prize(into: ViewGroup, p: RpgPrize) {
        fun item(icon: PxSprite, text: String, w: Float = 16f, h: Float = 16f) {
            val pair = ui.row().apply { setPadding(px(8f), 0, 0, 0) }
            pair.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(w), px(h)))
            if (text.isNotEmpty()) pair.addView(ui.label(12f, palette.text, bold = true).apply { this.text = text; setPadding(px(3f), 0, 0, 0) })
            into.addView(pair)
        }
        if (p.gold > 0.0) item(art.sprite("coin"), ui.format.short(p.gold))
        if (p.ore > 0) item(art.ore(), ui.format.short(p.ore))
        if (p.food > 0) item(art.food(), ui.format.short(p.food))
        if (p.dust > 0) item(art.sprite("dust"), ui.format.short(p.dust))
        for (rank in p.runes.indices) if (p.runes[rank] > 0)
            item(art.rune(rank), if (p.runes[rank] > 1) activity.getString(R.string.rpg_rune_count, p.runes[rank]) else "", 14f, 17f)
    }

    private fun row(feat: RpgFeat) {
        val tier = engine.state.feats[feat.ordinal]
        val goal = feat.goal(tier)
        val done = goal == null
        val value = engine.featValue(feat)
        val ready = engine.canClaim(feat)
        val box = ui.column().apply {
            background = ui.surface(if (ready) palette.cellHighlight else palette.raised, 12f,
                if (ready) palette.accent else palette.outline, if (ready) 2f else 1f)
            setPadding(px(8f), px(5f), px(8f), px(6f))
            alpha = if (done) .55f else 1f
        }
        val line = ui.row()
        line.addView(RpgPixelView(activity, icon(feat)), LinearLayout.LayoutParams(px(28f), px(28f)))
        val text = ui.column().apply { setPadding(px(8f), 0, px(6f), 0) }
        text.addView(ui.label(14f, palette.text, bold = true).apply { this.text = names[feat.ordinal]; maxLines = 1 })
        // Où il en est, puis ce que rapporte le palier : tous ceux qui sont atteints s'il y en a, sinon le prochain.
        val detail = ui.flow()
        detail.addView(ui.label(12f, palette.secondary).apply {
            maxLines = 1
            this.text = if (done || ready) amount(feat, value)
            else activity.getString(R.string.rpg_progress, amount(feat, minOf(value, goal!!)), amount(feat, goal))
        })
        if (!done) prize(detail, if (ready) engine.readyPrize(feat) else engine.featPrize(feat, tier))
        text.addView(detail)
        line.addView(text, LinearLayout.LayoutParams(0, wrap, 1f))
        if (done) line.addView(ui.label(15f, palette.tertiary, bold = true).apply { setText(R.string.rpg_done_symbol) })
        else if (ready) ui.add(line, ui.button(activity.getString(R.string.rpg_claim), main = true, size = 13f, pad = 13f) { claim(feat) })
        box.addView(line)
        if (!done) {
            // Où il en est entre le palier d'avant et le suivant.
            val from = feat.goal(tier - 1) ?: 0L
            val part = if (ready) 1f else ((value - from).toFloat() / (goal!! - from)).coerceIn(0f, 1f)
            val bar = ui.row().apply { background = ui.surface(palette.outline, 2f); clipToOutline = true }
            if (part > 0f) bar.addView(View(activity).apply { background = ui.surface(palette.accent, 2f) }, LinearLayout.LayoutParams(0, fill, part))
            if (part < 1f) bar.addView(View(activity), LinearLayout.LayoutParams(0, fill, 1f - part))
            box.addView(bar, LinearLayout.LayoutParams(fill, px(3f)).apply { topMargin = px(5f) })
        }
        list.addView(box, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(5f) })
    }

    private fun claim(feat: RpgFeat) {
        var claimed = false
        while (engine.claim(feat) >= 0) claimed = true
        if (!claimed) return
        // Tout de suite sur le disque : un palier payé ne doit pas pouvoir se reprendre.
        RpgGame.save(activity)
        refresh()
        onChanged()
    }

    /** Ce qui change les lignes : les paliers pris, ceux qui sont prêts, et la profondeur dont dépend l'or promis. */
    private fun rowsKey(): String = RpgFeat.ALL.joinToString(",") { "${engine.state.feats[it.ordinal]}${if (engine.canClaim(it)) "!" else ""}" } +
        "|" + RpgRules.runeCap(engine.state)

    override fun refresh() {
        list.removeAllViews()
        // L'aide à gauche ; ce que le joueur possède, à droite.
        val top = ui.row()
        top.addView(ui.chip(activity.getString(R.string.rpg_help_symbol)) { onHelp() }.apply { contentDescription = activity.getString(R.string.rpg_help) })
        (purse.parent as? ViewGroup)?.removeView(purse)
        top.addView(purse, LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(10f) })
        list.addView(top)
        ui.fillResources(purse, engine.state); purseKey = ui.resourceKey(engine.state)
        val state = engine.state
        fun rank(feat: RpgFeat) = if (engine.canClaim(feat)) 0 else if (feat.goal(state.feats[feat.ordinal]) != null) 1 else 2
        for (feat in RpgFeat.ALL.sortedBy { rank(it) }) row(feat)
        rowsKey = rowsKey()
    }

    override fun tick() {
        // Un palier atteint pendant que la page est ouverte : elle se refait ; sinon seules les ressources bougent.
        if (rowsKey() != rowsKey) { refresh(); return }
        val key = ui.resourceKey(engine.state)
        if (key == purseKey) return
        purseKey = key
        ui.fillResources(purse, engine.state)
    }
}
