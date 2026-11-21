package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgStat
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.pixel.PxSprite
import java.util.Locale

/**
 * L'album d'une collection : tous les dessins d'un emplacement dans un monde, en grille. Ceux déjà trouvés dans
 * la rareté choisie sont montrés dans un cadre à sa couleur ; les autres restent des ombres.
 */
@SuppressLint("ViewConstructor")
internal class RpgDesignGrid(context: Context, private val ui: RpgUi) : View(context) {
    private val pixel = Paint().apply { isFilterBitmap = false }
    private val shadow = Paint().apply { isFilterBitmap = false; colorFilter = PorterDuffColorFilter(ui.palette.outline, PorterDuff.Mode.SRC_IN) }
    private val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ui.px(1.5f).toFloat() }
    private val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ui.palette.surface }
    private val src = Rect()
    private val dst = Rect()
    private val box = RectF()
    private var codes = emptyArray<PxSprite>()
    /** Les dessins trouvés : un bit par dessin, dans l'ordre de [codes]. */
    private var found = 0L
    private var columns = 1

    fun bind(designs: Array<PxSprite>, found: Long, rarity: Int) {
        codes = designs; this.found = found
        frame.color = RpgArt.rarityColor(rarity)
        requestLayout(); invalidate()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = getDefaultSize(suggestedMinimumWidth, widthSpec)
        columns = (w / ui.px(CELL)).coerceAtLeast(1)
        setMeasuredDimension(w, (codes.size + columns - 1) / columns * (w / columns))
    }

    override fun onDraw(canvas: Canvas) {
        val cell = width / columns
        val pad = ui.px(3f)
        val round = ui.px(6f).toFloat()
        for (i in codes.indices) {
            val x = i % columns * cell; val y = i / columns * cell
            // Rien n'est décodé ni dessiné hors de ce qui se voit.
            if (!canvas.quickReject(x.toFloat(), y.toFloat(), (x + cell).toFloat(), (y + cell).toFloat(), Canvas.EdgeType.BW)) {
                val found = found and (1L shl i) != 0L
                val b = ui.bitmap(codes[i])
                if (found) {
                    box.set(x + pad / 2f, y + pad / 2f, x + cell - pad / 2f, y + cell - pad / 2f)
                    canvas.drawRoundRect(box, round, round, back); canvas.drawRoundRect(box, round, round, frame)
                }
                val room = cell - 2 * pad - ui.px(4f)
                val k = pixelScale(minOf(room.toFloat() / b.width, room.toFloat() / b.height), maxOf(b.width, b.height))
                val bw = (b.width * k).toInt(); val bh = (b.height * k).toInt()
                src.set(0, 0, b.width, b.height)
                dst.set(x + (cell - bw) / 2, y + (cell - bh) / 2, x + (cell - bw) / 2 + bw, y + (cell - bh) / 2 + bh)
                canvas.drawBitmap(b, src, dst, if (found) pixel else shadow)
            }
        }
    }

    private companion object {
        /** Le côté d'une case, au plus petit, avant l'agrandissement de la tablette. */
        const val CELL = 44f
    }
}

/**
 * Le bestiaire, en deux volets. Les monstres : une case par monstre, rangées par monde (ceux qui sont ouverts),
 * puis le cimetière des zombies une fois le premier battu, et le caveau du mimic ; chaque case montre le monstre, combien de fois il a
 * été battu et le palier suivant, ce que ses paliers donnent contre lui, et combien de fois il portait une aura.
 * Un monstre jamais battu reste une ombre. Les objets : chaque monde a ses dessins de pièces ; pour le monde et
 * l'emplacement choisis, une collection par rareté (tous ces dessins, trouvés dans cette rareté), et l'album de
 * celle qu'on touche. Une collection terminée renforce pour toujours la pièce portée à cet emplacement.
 * Les compteurs suivent le combat qui continue derrière la fenêtre.
 */
internal class RpgBeastPage(private val ui: RpgUi, private val engine: RpgEngine) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_beasts)
    private val worlds = ui.res.getStringArray(R.array.rpg_worlds)
    private val stats = ui.res.getStringArray(R.array.rpg_stats)
    private val slots = ui.res.getStringArray(R.array.rpg_slots)
    private val rarities = ui.res.getStringArray(R.array.rpg_rarities)
    private val attack = stats[RpgStat.ATTACK.ordinal]
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    /** Le volet montré : les monstres, ou les objets ; et, pour les objets, le monde, l'emplacement et la rareté choisis. */
    private var items = false
    private var world = engine.state.world
    private var slot = 0
    private var rarity = 0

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

    /** Ce qui change la forme de la page : le volet, les mondes ouverts et les monstres déjà rencontrés, ou les dessins trouvés. */
    private fun shapeKey(): String {
        val s = engine.state
        if (items) return "i$world.$slot.$rarity." + s.found[world][slot].joinToString(",") + RpgWorld.ALL.indices.count { s.unlocked(it) }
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

    private fun group(title: String, from: Int, count: Int) {
        list.addView(ui.label(13f, palette.secondary, bold = true).apply {
            text = title
            setPadding(px(2f), px(10f), 0, px(2f))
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

    /** Les deux volets, en haut de la page : monstres, objets. */
    private fun switcher() {
        val line = ui.row()
        fun tab(title: Int, on: Boolean, pick: () -> Unit) {
            line.addView(ui.label(13f, if (on) palette.text else palette.secondary, bold = true).apply {
                setText(title); gravity = Gravity.CENTER; maxLines = 1
                setPadding(px(8f), px(6f), px(8f), px(6f))
                background = ui.surface(if (on) palette.cellHighlight else palette.raised, 14f, if (on) palette.accent else palette.outline, if (on) 2f else 1f)
                setOnClickListener { if (!on) { pick(); refresh() } }
            }, LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(if (line.childCount == 0) 0f else 6f) })
        }
        tab(R.string.rpg_beasts_monsters, !items) { items = false }
        tab(R.string.rpg_beasts_items, items) { items = true }
        list.addView(line)
    }

    private fun monsters() {
        val s = engine.state
        for (w in RpgWorld.ALL.indices) if (s.unlocked(w)) group(worlds[w], w * RpgRules.WORLD_BEASTS, RpgRules.WORLD_BEASTS)
        val yard = RpgWorld.ALL.size * RpgRules.WORLD_BEASTS
        if ((yard until RpgRules.MIMIC).any { s.slain[it] > 0 }) group(activity.getString(R.string.rpg_graveyard), yard, RpgRules.MIMIC - yard)
        // Le mimic a son caveau : une ombre tant qu'aucun coffre n'a été battu.
        group(activity.getString(R.string.rpg_vault), RpgRules.MIMIC, 1)
    }

    /** Les collections du monde et de l'emplacement choisis : une ligne par rareté, puis l'album de celle qui est choisie. */
    private fun collections() {
        val s = engine.state
        val piece = RpgSlot.ALL[slot]
        val head = ui.row().apply { setPadding(0, px(8f), 0, px(2f)) }
        // Un bouton pour le monde (ceux qui sont ouverts), un pour l'emplacement : chacun montre le choix et déroule les autres.
        val open = RpgWorld.ALL.indices.filter { s.unlocked(it) }
        if (world !in open) world = open.last()
        head.addView(KitDropdown.create(activity, palette, open.map { worlds[it] }, { open.indexOf(world) }) { world = open[it]; refresh() })
        ui.add(head, KitDropdown.create(activity, palette, slots.toList(), { slot }) { slot = it; refresh() }, 6f)
        // Ce que toutes les collections terminées de cet emplacement donnent à la pièce qu'on y porte.
        val total = RpgRules.collectBonus(s, slot)
        head.addView(ui.label(13f, palette.accent, bold = true).apply {
            text = if (total <= 0.0) "" else activity.getString(R.string.rpg_plus_percent, total.toInt())
            gravity = Gravity.END; maxLines = 1
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        list.addView(head)
        val designs = art.zone(piece, world)
        for (r in RpgRarity.ALL.indices) {
            val on = r == rarity
            val count = java.lang.Long.bitCount(s.found[world][slot][r])
            val done = engine.collectionDone(world, piece, r)
            val box = ui.column().apply {
                background = ui.surface(if (on) palette.cellHighlight else palette.raised, 12f, if (on) palette.accent else palette.outline, if (on) 2f else 1f)
                setPadding(px(8f), px(5f), px(8f), px(6f))
                setOnClickListener { if (!on) { rarity = r; refresh() } }
            }
            val line = ui.row()
            line.addView(View(activity).apply { background = ui.surface(RpgArt.rarityColor(r), 5f) }, LinearLayout.LayoutParams(px(10f), px(10f)))
            line.addView(ui.label(13f, palette.text, bold = true).apply { text = rarities[r]; maxLines = 1; setPadding(px(7f), 0, px(6f), 0) },
                LinearLayout.LayoutParams(0, wrap, 1f))
            line.addView(ui.label(12f, palette.secondary).apply {
                text = activity.getString(R.string.rpg_progress, count.toString(), designs.size.toString()); maxLines = 1
            })
            // Terminée : ce qu'elle donne, et sa coche.
            line.addView(ui.label(13f, palette.accent, bold = true).apply {
                text = if (!done) "" else activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_plus_percent, RpgRules.COLLECT_STEP.toInt()),
                    activity.getString(R.string.rpg_done_symbol))
                gravity = Gravity.END; maxLines = 1
            }, LinearLayout.LayoutParams(px(74f), wrap))
            box.addView(line)
            box.addView(RpgGauge(activity, palette).apply { fraction = count.toFloat() / designs.size.coerceAtLeast(1) },
                LinearLayout.LayoutParams(fill, px(3f)).apply { topMargin = px(4f) })
            list.addView(box, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
        }
        list.addView(RpgDesignGrid(activity, ui).apply { bind(designs, s.found[world][slot][rarity], rarity) }, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })
    }

    override fun refresh() {
        list.removeAllViews()
        cells.clear()
        shape = shapeKey()
        switcher()
        if (items) collections() else monsters()
    }

    override fun tick() {
        if (shapeKey() != shape) refresh() else for (c in cells) c.bind()
    }
}
