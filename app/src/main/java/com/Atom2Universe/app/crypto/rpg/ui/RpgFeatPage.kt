package com.Atom2Universe.app.crypto.rpg.ui

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.clicker.NeutrinoRepository
import com.Atom2Universe.app.crypto.clicker.NeutrinoRewards
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgFeat
import com.Atom2Universe.app.games.pixel.PxSprite

/**
 * Les succès : une ligne par succès, avec où il en est de son palier et ce que ce palier rapporte en neutrinos
 * (la monnaie que les jeux versent au clicker). Les paliers atteints d'un succès se prennent tous d'une seule
 * touche ; les succès à prendre viennent en tête, ceux qui sont terminés à la fin. En haut, l'aide du jeu ([onHelp])
 * à gauche, les neutrinos du joueur à droite.
 */
internal class RpgFeatPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                           private val onHelp: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_feats)
    private val rarities = ui.res.getStringArray(R.array.rpg_rarities)
    private val wallet = NeutrinoRepository(activity)
    private val list = ui.column()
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
        RpgFeat.FUSIONS -> art.sprite("dust", 2)
        RpgFeat.ALLIES -> art.sprite("mug", 2)
        RpgFeat.PETS -> art.sprite("heart", 2)
    }

    /** Un chiffre de succès en clair : une rareté par son nom, une forge en « +8 », le reste en nombre court. */
    private fun amount(feat: RpgFeat, value: Long): String = when (feat) {
        RpgFeat.RARITY -> rarities[value.toInt().coerceIn(0, rarities.size - 1)]
        RpgFeat.FORGE -> activity.getString(R.string.rpg_item_forge, value.toInt())
        else -> ui.format.short(value.toDouble())
    }

    private fun neutrinos(into: LinearLayout, text: String, size: Float = 13f) {
        into.addView(RpgPixelView(activity, art.sprite("neutrino", 2)), LinearLayout.LayoutParams(px(18f), px(18f)))
        into.addView(ui.label(size, palette.text, bold = true).apply { this.text = text; setPadding(px(3f), 0, 0, 0) })
    }

    private fun row(feat: RpgFeat) {
        val tier = engine.state.feats[feat.ordinal]
        val done = tier >= feat.goals.size
        val value = engine.featValue(feat)
        // Les paliers atteints et pas encore pris : une touche les prend tous.
        var reached = tier
        var reward = 0
        while (reached < feat.goals.size && value >= feat.goals[reached]) { reward += NeutrinoRewards.rpgFeat(reached); reached++ }
        val ready = reached > tier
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
        text.addView(ui.label(12f, palette.secondary).apply {
            maxLines = 1
            this.text = if (done || ready) amount(feat, value)
            else activity.getString(R.string.rpg_progress, amount(feat, minOf(value, feat.goals[tier].toLong())), amount(feat, feat.goals[tier].toLong()))
        })
        line.addView(text, LinearLayout.LayoutParams(0, wrap, 1f))
        if (done) line.addView(ui.label(15f, palette.tertiary, bold = true).apply { setText(R.string.rpg_done_symbol) })
        else {
            neutrinos(line, activity.getString(R.string.rpg_reward, if (ready) reward else NeutrinoRewards.rpgFeat(tier)))
            if (ready) ui.add(line, ui.button(activity.getString(R.string.rpg_claim), main = true, size = 13f, pad = 13f) { claim(feat) })
        }
        box.addView(line)
        if (!done) {
            // Où il en est entre le palier d'avant et le suivant.
            val from = if (tier == 0) 0 else feat.goals[tier - 1]
            val part = if (ready) 1f else ((value - from).toFloat() / (feat.goals[tier] - from)).coerceIn(0f, 1f)
            val bar = ui.row().apply { background = ui.surface(palette.outline, 2f); clipToOutline = true }
            if (part > 0f) bar.addView(View(activity).apply { background = ui.surface(palette.accent, 2f) }, LinearLayout.LayoutParams(0, fill, part))
            if (part < 1f) bar.addView(View(activity), LinearLayout.LayoutParams(0, fill, 1f - part))
            box.addView(bar, LinearLayout.LayoutParams(fill, px(3f)).apply { topMargin = px(5f) })
        }
        list.addView(box, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(5f) })
    }

    private fun claim(feat: RpgFeat) {
        var reward = 0
        while (true) {
            val tier = engine.claim(feat)
            if (tier < 0) break
            reward += NeutrinoRewards.rpgFeat(tier)
        }
        if (reward == 0) return
        wallet.addBalance(reward)
        // Tout de suite sur le disque : un palier payé ne doit pas pouvoir se reprendre.
        RpgGame.save(activity)
        refresh()
        onChanged()
    }

    override fun refresh() {
        list.removeAllViews()
        // L'aide à gauche ; ce que le joueur possède, à droite.
        val purse = ui.row()
        purse.addView(ui.chip(activity.getString(R.string.rpg_help_symbol)) { onHelp() }.apply { contentDescription = activity.getString(R.string.rpg_help) })
        purse.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f))
        neutrinos(purse, ui.format.short(wallet.getBalance().toDouble()), 14f)
        list.addView(purse)
        val state = engine.state
        fun rank(feat: RpgFeat) = if (engine.canClaim(feat)) 0 else if (state.feats[feat.ordinal] < feat.goals.size) 1 else 2
        for (feat in RpgFeat.ALL.sortedBy { rank(it) }) row(feat)
    }
}
