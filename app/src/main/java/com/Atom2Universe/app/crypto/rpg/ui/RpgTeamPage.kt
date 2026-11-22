package com.Atom2Universe.app.crypto.rpg.ui

import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgAlly
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgPet
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.pixel.PxSprite
import java.util.Locale

/**
 * La taverne : les compagnons qu'on recrute et qu'on entraîne, puis les familiers qu'on nourrit. Un de chaque
 * par monde ; tous ceux qu'on a suivent le héros. Un compagnon se paie en or et avec le minerai de son monde,
 * un familier se nourrit du minerai du sien.
 */
internal class RpgTeamPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                           private val onArrange: (() -> Unit)? = null) : RpgPage {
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
    private fun row(picture: PxSprite, title: String, level: String?, subtitle: String, dim: Boolean,
                    fill: (LinearLayout) -> Unit) {
        val box = (if (ui.wide) ui.row() else ui.column()).apply {
            background = ui.surface(palette.raised, 12f, palette.outline, 1f)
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

    /** La jauge d'un familier, à mettre à jour en direct. */
    private class Live(val pet: Int, val gauge: RpgGauge)
    private val live = ArrayList<Live>()
    private var resRow: android.view.ViewGroup? = null
    private var resKey = ""
    private var shape = ""

    /** Où en est le familier vers son prochain niveau (0 à 1) ; plein quand il a atteint le niveau de son monde. */
    private fun fraction(s: com.Atom2Universe.app.crypto.rpg.engine.RpgState, pet: Int): Float {
        val level = s.pets[pet]
        return if (level >= RpgRules.petCap(s, pet)) 1f else (s.petXps[pet] / RpgRules.petKills(level)).toFloat().coerceIn(0f, 1f)
    }

    /** Ce qui change la page elle-même : le niveau de chaque familier, et s'il grandit encore ou a atteint son monde. */
    private fun shapeOf(s: com.Atom2Universe.app.crypto.rpg.engine.RpgState) =
        RpgPet.ALL.joinToString(",") { "${s.pets[it.ordinal]}${if (s.pets[it.ordinal] in 1 until RpgRules.petCap(s, it.ordinal)) "+" else ""}" } + "|" +
            // Et chaque compagnon : son niveau, celui de son monde, et ce qu'on peut payer (prix rouges ou non, boutons pâles ou non).
            RpgAlly.ALL.joinToString(",") { ally ->
                val level = s.allies[ally.ordinal]
                val gold = if (level == 0) RpgRules.recruitGold(ally) else RpgRules.trainGold(ally, level)
                val food = if (level == 0) RpgRules.recruitFood(ally) else RpgRules.trainFood(level)
                "$level:${s.levels[ally.world]}:${if (s.gold >= gold) 1 else 0}${if (s.food >= food) 1 else 0}"
            }

    /** L'instant du dernier recrutement : « Entraîner » prend la place de « Recruter », un double toucher ne doit pas payer les deux. */
    private var recruitedAt = 0L

    /** Pendant que la taverne est ouverte : les ressources et les compteurs des familiers montent, la page se refait si un familier change de niveau. */
    override fun tick() {
        val s = engine.state
        if (shapeOf(s) != shape) { refresh(); return }
        for (l in live) l.gauge.fraction = fraction(s, l.pet)
        val key = ui.resourceKey(s)
        if (key != resKey) { resKey = key; resRow?.let { ui.fillResources(it, s) } }
    }

    override fun refresh() {
        list.removeAllViews()
        live.clear()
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
        // Style « Nouveaux dessins » : d'autres compagnons, donc d'autres noms.
        val allyNames = res.getStringArray(if (art.lady) R.array.rpg_allies_new else R.array.rpg_allies)
        val roles = res.getStringArray(if (art.lady) R.array.rpg_ally_roles_new else R.array.rpg_ally_roles)
        section(activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_companions),
            activity.getString(R.string.rpg_bag_count, s.allies.count { it > 0 }, RpgAlly.ALL.size)))
        for (ally in RpgAlly.ALL) {
            val level = s.allies[ally.ordinal]
            val open = s.unlocked(ally.world)
            val picture = if (open) art.ally(ally.ordinal).idle.frames[0] else art.sprite("lock", 2)
            // Fermé : le monde qui l'ouvre, à la place de ce qu'il fait.
            val subtitle = if (open) roles[ally.ordinal] else worlds[ally.world]
            row(picture, allyNames[ally.ordinal], if (level > 0) activity.getString(R.string.rpg_item_level, level) else null,
                subtitle, !open) { actions ->
                if (!open) return@row
                val food = art.food()
                if (level == 0) {
                    ui.price(actions, art.sprite("coin"), format.short(RpgRules.recruitGold(ally)), s.gold >= RpgRules.recruitGold(ally))
                    ui.price(actions, food, RpgRules.recruitFood(ally).toString(), s.food >= RpgRules.recruitFood(ally))
                    button(actions, R.string.rpg_recruit, true, engine.canRecruit(ally)) {
                        if (engine.recruit(ally)) { recruitedAt = android.os.SystemClock.uptimeMillis(); changed() }
                    }
                } else {
                    if (level < s.levels[ally.world]) {
                        ui.price(actions, art.sprite("coin"), format.short(RpgRules.trainGold(ally, level)), s.gold >= RpgRules.trainGold(ally, level))
                        ui.price(actions, food, RpgRules.trainFood(level).toString(), s.food >= RpgRules.trainFood(level))
                    }
                    button(actions, R.string.rpg_train, false, engine.canTrain(ally)) {
                        if (android.os.SystemClock.uptimeMillis() - recruitedAt >= DOUBLE_TAP && engine.train(ally)) changed()
                    }
                }
            }
        }

        val petNames = res.getStringArray(if (art.lady) R.array.rpg_pets_new else R.array.rpg_pets)
        art.catCoat = s.catCoat
        section(activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_familiars),
            activity.getString(R.string.rpg_bag_count, s.pets.count { it > 0 }, RpgPet.ALL.size)))
        for (pet in RpgPet.ALL) {
            val level = s.pets[pet.ordinal]
            val value = String.format(Locale.getDefault(), "%.1f", RpgRules.petBonus(pet, level.coerceAtLeast(1)))
            if (level > 0) { petRow(s, pet, petNames[pet.ordinal], level, value); continue }
            // Pas encore trouvé : son monde et le bonus qu'il donnera.
            row(art.sprite("lock", 2), petNames[pet.ordinal], null,
                activity.getString(R.string.rpg_join2, worlds[pet.ordinal], activity.getString(R.string.rpg_bonus_line, value, stats[pet.stat.ordinal])),
                true) { }
        }
    }

    private fun isCat(pet: RpgPet): Boolean = art.lady && pet.ordinal == RpgArt.CAT

    /**
     * La robe du chat : un seul bouton qui montre la robe portée (le chat assis et son nom) et déroule les autres,
     * chacune avec son chat. Un choix se voit tout de suite sur la bande.
     */
    private fun coatButton(): View {
        val names = res.getStringArray(R.array.rpg_cat_coats)
        return KitDropdown.create(activity, palette, names.toList(), { engine.state.catCoat.coerceIn(0, names.size - 1) },
            icon = { coatIcon(it) }) { coat ->
            engine.state.catCoat = coat
            art.catCoat = coat
            changed()
        }
    }

    /** Le chat assis de la robe [coat], agrandi d'un facteur entier pour des pixels bien carrés. */
    private fun coatIcon(coat: Int): Drawable {
        val sprite = art.catSitting(coat).frames[0]
        val k = (px(24f) / sprite.h).coerceAtLeast(1)
        return BitmapDrawable(res, ui.bitmap(sprite)).apply { paint.isFilterBitmap = false; setBounds(0, 0, sprite.w * k, sprite.h * k) }
    }

    /**
     * Un familier trouvé. À gauche, sous son nom : une jauge sans chiffres qui monte avec les monstres battus dans son
     * monde (elle reste pleine quand il a atteint le niveau de ce monde), puis son niveau au bout. À droite, en grand,
     * son bonus sur une seule ligne, centré en hauteur (« +30 % Or »).
     */
    private fun petRow(s: com.Atom2Universe.app.crypto.rpg.engine.RpgState, pet: RpgPet, name: String, level: Int, value: String) {
        val box = ui.row().apply {
            background = ui.surface(palette.raised, 12f, palette.outline, 1f)
            setPadding(px(8f), px(5f), px(8f), px(5f))
        }
        box.addView(RpgPixelView(activity, (if (art.lady) art.petIdle(pet.ordinal) else art.pet(pet.ordinal)).frames[0]), LinearLayout.LayoutParams(px(34f), px(34f)))
        val left = ui.column().apply { setPadding(px(8f), 0, 0, 0) }
        val title = ui.label(14f, palette.text, bold = true).apply { text = name; maxLines = 1 }
        // Le chat : sa robe se choisit à côté de son nom.
        if (isCat(pet)) left.addView(ui.row().apply { addView(title); ui.add(this, coatButton(), 10f) })
        else left.addView(title)
        val progress = ui.row()
        val gauge = RpgGauge(activity, palette).apply { fraction = fraction(s, pet.ordinal) }
        live.add(Live(pet.ordinal, gauge))
        progress.addView(gauge, LinearLayout.LayoutParams(px(96f), px(8f)))
        progress.addView(ui.label(12f, palette.secondary).apply { text = activity.getString(R.string.rpg_item_level, level); maxLines = 1; setPadding(px(8f), 0, 0, 0) })
        left.addView(progress, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = px(3f) })
        box.addView(left, LinearLayout.LayoutParams(0, wrap, 1f))
        // Une seule ligne, centrée en hauteur : « +30 % Or ».
        box.addView(ui.label(18f, palette.text, bold = true).apply {
            text = activity.getString(R.string.rpg_bonus_line, value, stats[pet.stat.ordinal]); maxLines = 1; gravity = Gravity.END
        }, LinearLayout.LayoutParams(wrap, wrap).apply { leftMargin = px(8f) })
        list.addView(box, LinearLayout.LayoutParams(fillWidth, wrap).apply { topMargin = px(5f) })
    }

    private companion object {
        /** Millisecondes après un recrutement pendant lesquelles « Entraîner », venu à la même place, ne répond pas. */
        const val DOUBLE_TAP = 400L
    }
}
