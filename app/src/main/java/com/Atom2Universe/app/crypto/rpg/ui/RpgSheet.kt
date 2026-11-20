package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgPower
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgStat
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.util.ImmersiveAlertDialogBuilder
import com.Atom2Universe.app.util.ImmersiveDialog
import java.util.Locale

/** Une image en pixels agrandie d'un facteur entier, sans lissage, au centre de la vue. */
@SuppressLint("ViewConstructor")
class RpgPixelView(context: Context, sprite: PxSprite?) : View(context) {
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private var bitmap: Bitmap? = null
    private val src = Rect()
    private val dst = Rect()

    var sprite: PxSprite? = null
        set(value) {
            field = value
            bitmap = value?.let { Bitmap.createBitmap(it.px, it.w, it.h, Bitmap.Config.ARGB_8888) }
            invalidate()
        }

    init { this.sprite = sprite }

    override fun onDraw(canvas: Canvas) {
        val b = bitmap ?: return
        val k = minOf(width / b.width, height / b.height).coerceAtLeast(1)
        src.set(0, 0, b.width, b.height)
        val left = (width - b.width * k) / 2; val top = (height - b.height * k) / 2
        dst.set(left, top, left + b.width * k, top + b.height * k)
        canvas.drawBitmap(b, src, dst, paint)
    }
}

/** Une case du sac ou de l'équipement : la pièce dans un cadre à la couleur de sa rareté. */
@SuppressLint("ViewConstructor")
private class RpgTile(context: Context, private val palette: KitPalette, private val art: RpgArt) : View(context) {
    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixel = Paint().apply { isFilterBitmap = false }
    private val box = RectF()
    private val src = Rect()
    private val dst = Rect()
    private var bitmap: Bitmap? = null
    private var item: RpgItem? = null
    private var better = false
    private var selectedTile = false
    private var upArrow: Bitmap? = null

    fun bind(item: RpgItem?, better: Boolean, selected: Boolean) {
        if (item !== this.item) bitmap = item?.let { art.icon(it) }?.let { Bitmap.createBitmap(it.px, it.w, it.h, Bitmap.Config.ARGB_8888) }
        this.item = item; this.better = better; this.selectedTile = selected
        if (better && upArrow == null) upArrow = art.sprite("up").let { Bitmap.createBitmap(it.px, it.w, it.h, Bitmap.Config.ARGB_8888) }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val inset = 2f * dp
        box.set(inset, inset, width - inset, height - inset)
        val radius = AppearanceStyle.corner(context, 10f)
        paint.style = Paint.Style.FILL
        paint.color = if (selectedTile) palette.cellHighlight else palette.raised
        canvas.drawRoundRect(box, radius, radius, paint)
        val it = item
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = (if (selectedTile) 3f else 2f) * dp
        paint.color = if (it == null) palette.outline else RpgArt.rarityColor(it.rarity.ordinal)
        canvas.drawRoundRect(box, radius, radius, paint)
        if (it == null) return
        bitmap?.let { b ->
            val room = (width * .62f).toInt()
            val k = minOf(room / b.width, room / b.height).coerceAtLeast(1)
            val left = (width - b.width * k) / 2; val top = (height - b.height * k) / 2
            src.set(0, 0, b.width, b.height); dst.set(left, top, left + b.width * k, top + b.height * k)
            canvas.drawBitmap(b, src, dst, pixel)
        }
        paint.style = Paint.Style.FILL
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = width * .2f
        if (it.forge > 0) {
            paint.color = palette.text; paint.textAlign = Paint.Align.RIGHT
            canvas.drawText(context.getString(R.string.rpg_item_forge, it.forge), width - 6f * dp, paint.textSize + 4f * dp, paint)
        }
        paint.color = palette.secondary; paint.textAlign = Paint.Align.LEFT
        canvas.drawText(it.level.toString(), 6f * dp, height - 6f * dp, paint)
        if (better) upArrow?.let { b ->
            val k = (width * .22f / b.width).toInt().coerceAtLeast(1)
            val left = (5f * dp).toInt(); val top = (5f * dp).toInt()
            src.set(0, 0, b.width, b.height); dst.set(left, top, left + b.width * k, top + b.height * k)
            canvas.drawBitmap(b, src, dst, pixel)
        }
    }
}

/**
 * La fiche du héros : ce qu'il porte, ses stats, le sac, et la forge sur la pièce choisie.
 * Le combat continue derrière ; [onChanged] prévient la bande quand l'équipement ou le sac a changé.
 */
class RpgSheet(private val activity: Activity, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val palette = KitPalette.from(activity)
    private val art = RpgGame.art(activity)
    private val format = RpgGame.format(activity)
    private val res = activity.resources
    private val dp = res.displayMetrics.density
    /** Sur tablette tout est un peu plus grand. */
    private val big = if (res.configuration.smallestScreenWidthDp >= 600) 1.25f else 1f
    private val prefs = activity.getSharedPreferences("rpg_ui", Context.MODE_PRIVATE)
    private val rarities = res.getStringArray(R.array.rpg_rarities)
    private val slots = res.getStringArray(R.array.rpg_slots)
    private val statNames = res.getStringArray(R.array.rpg_stats)
    private val worldNames = res.getStringArray(R.array.rpg_worlds)
    private val names = arrayOf(res.getStringArray(R.array.rpg_weapons), res.getStringArray(R.array.rpg_helmets),
        res.getStringArray(R.array.rpg_armors), res.getStringArray(R.array.rpg_boots), res.getStringArray(R.array.rpg_shields),
        res.getStringArray(R.array.rpg_gloves), res.getStringArray(R.array.rpg_rings), res.getStringArray(R.array.rpg_amulets))
    private val powerTexts = res.getStringArray(R.array.rpg_powers)

    private val dialog = ImmersiveDialog(activity)
    private val portrait = RpgPixelView(activity, null)
    private val headline = label(16f, palette.text, bold = true)
    private val statsBox = GridLayout(activity).apply { columnCount = 2 }
    private val resources = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val equippedRow = GridLayout(activity)
    private val bagCount = label(13f, palette.secondary)
    private val grid = GridLayout(activity)
    private val card = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private var selected: RpgItem? = null
    private var tileSize = 0
    private var shown: RpgArt.HeroLook? = null

    private fun px(v: Float) = (v * dp * big).toInt()

    private fun label(size: Float, color: Int, bold: Boolean = false) = TextView(activity).apply {
        textSize = size * big; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun surface(color: Int, radius: Float, stroke: Int = 0) = GradientDrawable().apply {
        cornerRadius = AppearanceStyle.corner(activity, radius); setColor(color)
        if (stroke != 0) setStroke(dp.toInt().coerceAtLeast(1), stroke)
    }

    fun show() {
        val width = minOf((res.displayMetrics.widthPixels * .94f).toInt(), px(520f))
        val inner = width - px(32f)
        val columns = (inner / px(58f)).coerceIn(4, 8)
        tileSize = inner / columns
        grid.columnCount = columns
        // Les huit emplacements : sur une ligne si la fiche est assez large, sinon sur deux.
        equippedRow.columnCount = if (columns >= RpgSlot.ALL.size) RpgSlot.ALL.size else RpgSlot.ALL.size / 2

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = surface(palette.surface, 20f, palette.outline)
            setPadding(px(16f), px(12f), px(16f), px(12f))
        }
        // En-tête : le titre, puis l'aide.
        val header = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(label(18f, palette.text, bold = true).apply { setText(R.string.rpg_sheet_title) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(chip("?") { showHelp() }.apply { contentDescription = activity.getString(R.string.rpg_help) })
        root.addView(header)

        val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(8f), 0, px(4f)) }
        top.addView(portrait, LinearLayout.LayoutParams(px(96f), px(128f)))
        val side = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12f), 0, 0, 0) }
        side.addView(headline)
        side.addView(statsBox)
        top.addView(side, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        body.addView(top)
        body.addView(equippedRow)
        body.addView(resources, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(8f) })

        // Le sac : son remplissage, puis les deux réglages (tri, démontage automatique).
        val tools = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(8f), 0, px(4f)) }
        tools.addView(RpgPixelView(activity, art.sprite("bag")), LinearLayout.LayoutParams(px(22f), px(22f)))
        tools.addView(bagCount.apply { setPadding(px(6f), 0, px(8f), 0) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sort = KitDropdown.create(activity, palette, res.getStringArray(R.array.rpg_sorts).toList(), { prefs.getInt(KEY_SORT, 0) }) {
            prefs.edit().putInt(KEY_SORT, it).apply(); refresh()
        }.apply { contentDescription = activity.getString(R.string.rpg_sort_desc) }
        tools.addView(sort)
        val auto = KitDropdown.create(activity, palette, res.getStringArray(R.array.rpg_auto_dismantle).toList(), { engine.state.autoDismantle + 1 }) {
            engine.state.autoDismantle = it - 1
        }.apply { contentDescription = activity.getString(R.string.rpg_auto_desc) }
        body.addView(tools)
        body.addView(auto, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.END; bottomMargin = px(6f) })
        body.addView(grid)
        root.addView(ScrollView(activity).apply { addView(body); isVerticalScrollBarEnabled = false },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(card)

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.window?.setLayout(width, (res.displayMetrics.heightPixels * .86f).toInt())
        dialog.window?.setGravity(Gravity.CENTER)
        refresh()
        dialog.show()
    }

    private fun chip(text: String, action: () -> Unit) = TextView(activity).apply {
        this.text = text
        textSize = 15f * big; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(palette.text)
        background = surface(palette.raised, 16f, palette.outline)
        minWidth = px(36f); minHeight = px(36f)
        setPadding(px(12f), px(6f), px(12f), px(6f))
        setOnClickListener { action() }
    }

    private fun showHelp() {
        ImmersiveAlertDialogBuilder(activity)
            .setTitle(R.string.rpg_help)
            .setMessage(R.string.rpg_help_text)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    // ── Contenu ───────────────────────────────────────────────────────────────────────────────

    private fun itemName(item: RpgItem): String {
        val name = names[item.slot.ordinal][item.model]
        return if (item.forge > 0) activity.getString(R.string.rpg_item_title, name, item.forge) else name
    }

    private fun decimal(v: Double, digits: Int = 1): String = String.format(Locale.getDefault(), "%.${digits}f", v)
    private fun percent(fraction: Double): String = activity.getString(R.string.rpg_percent, decimal(fraction * 100.0))

    private fun refresh() {
        val s = engine.state
        val st = engine.stats
        if (selected != null && selected !in s.bag && selected !in s.equipped) selected = null
        if (shown?.matches(s) != true) { val look = art.hero(s); shown = look; portrait.sprite = HeroPainter.portrait(look) }
        headline.text = activity.getString(R.string.rpg_join3, activity.getString(R.string.rpg_hero_level, s.level), worldNames[s.world], activity.getString(R.string.rpg_floor, s.floor))

        statsBox.removeAllViews()
        fun stat(name: String, value: String, strong: Boolean = false) {
            statsBox.addView(label(13f, if (strong) palette.text else palette.secondary, strong).apply { text = name; setPadding(0, px(1f), px(12f), px(1f)) })
            statsBox.addView(label(13f, palette.text, strong).apply { text = value })
        }
        stat(activity.getString(R.string.rpg_power), format.short(st.power), strong = true)
        stat(statNames[RpgStat.ATTACK.ordinal], format.short(st.attack))
        stat(statNames[RpgStat.HEALTH.ordinal], format.short(st.hp))
        stat(statNames[RpgStat.DEFENSE.ordinal], format.short(st.defense))
        stat(statNames[RpgStat.SPEED.ordinal], decimal(st.speed, 2))
        stat(statNames[RpgStat.CRIT.ordinal], percent(st.crit))
        stat(statNames[RpgStat.CRIT_DAMAGE.ordinal], percent(st.critDamage))
        if (st.lifesteal > 0.0) stat(statNames[RpgStat.LIFESTEAL.ordinal], percent(st.lifesteal))
        if (st.find > 0.0) stat(statNames[RpgStat.FIND.ordinal], percent(st.find))
        if (st.gold > 0.0) stat(statNames[RpgStat.GOLD.ordinal], percent(st.gold))

        resources.removeAllViews()
        fun resource(icon: PxSprite, value: String) {
            resources.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(20f), px(20f)))
            resources.addView(label(14f, palette.text, bold = true).apply { text = value; setPadding(px(4f), 0, px(12f), 0) })
        }
        resource(art.sprite("coin"), format.short(s.gold)); resource(art.sprite("dust"), format.short(s.dust))
        // Un minerai par monde : celui du monde en cours, et ceux qu'il a en réserve.
        for (w in s.ores.indices) if (w == s.world || s.ores[w] > 0) resource(art.ore(w), format.short(s.ores[w]))

        equippedRow.removeAllViews()
        for (slot in RpgSlot.ALL) {
            val item = s.equippedIn(slot)
            val cell = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            cell.addView(tile(item, false), LinearLayout.LayoutParams(tileSize, tileSize))
            cell.addView(label(11f, palette.tertiary).apply { text = slots[slot.ordinal]; gravity = Gravity.CENTER })
            equippedRow.addView(cell)
        }

        bagCount.text = activity.getString(R.string.rpg_bag_count, s.bag.size, s.bagSize)
        grid.removeAllViews()
        val order = when (prefs.getInt(KEY_SORT, 0)) {
            1 -> s.bag.sortedWith(compareBy<RpgItem> { it.slot.ordinal }.thenByDescending { it.base() })
            2 -> s.bag.sortedWith(compareByDescending<RpgItem> { it.level }.thenByDescending { it.rarity.ordinal })
            else -> s.bag.sortedWith(compareByDescending<RpgItem> { it.rarity.ordinal }.thenByDescending { it.level })
        }
        for (item in order) grid.addView(tile(item, engine.isBetter(item)), ViewGroup.LayoutParams(tileSize, tileSize))
        showCard()
    }

    private fun tile(item: RpgItem?, better: Boolean): View = RpgTile(activity, palette, art).apply {
        bind(item, better, item != null && item === selected)
        if (item != null) setOnClickListener { selected = if (selected === item) null else item; refresh() }
    }

    /** La fiche de la pièce choisie : ce qu'elle vaut face à celle portée, puis ses actions. */
    private fun showCard() {
        card.removeAllViews()
        card.visibility = if (selected == null) View.GONE else View.VISIBLE
        val item = selected ?: return
        val s = engine.state
        val worn = s.equippedIn(item.slot)
        val inBag = item in s.bag
        card.background = surface(palette.raised, 14f, RpgArt.rarityColor(item.rarity.ordinal))
        card.setPadding(px(12f), px(10f), px(12f), px(10f))
        (card.layoutParams as LinearLayout.LayoutParams).topMargin = px(8f)

        card.addView(label(16f, RpgArt.rarityColor(item.rarity.ordinal), bold = true).apply { text = itemName(item) })
        card.addView(label(12f, palette.secondary).apply {
            text = activity.getString(R.string.rpg_join3, rarities[item.rarity.ordinal], activity.getString(R.string.rpg_item_level, item.level), slots[item.slot.ordinal])
        })
        fun line(text: String, delta: Double) {
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(2f), 0, 0) }
            row.addView(label(14f, palette.text).apply { this.text = text })
            if (delta != 0.0) row.addView(label(14f, if (delta > 0) palette.success else palette.error, bold = true).apply {
                this.text = (if (delta > 0) "  ▲ " else "  ▼ ") + format.short(kotlin.math.abs(delta))
            })
            card.addView(row)
        }
        val base = item.base()
        line(activity.getString(R.string.rpg_stat_line, statNames[item.slot.stat.ordinal], format.short(base)), if (inBag && worn != null) base - worn.base() else 0.0)
        // Les bonus secondaires ; chacun peut être refondu contre de la poussière (le prix monte à chaque refonte).
        for (i in item.bonusStats.indices) {
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(label(13f, palette.secondary).apply { text = activity.getString(R.string.rpg_bonus_line, decimal(item.bonusValues[i]), statNames[item.bonusStats[i]]) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val chip = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = surface(palette.surface, 12f, palette.outline)
                setPadding(px(8f), px(3f), px(8f), px(3f))
                alpha = if (engine.canReroll(item, i)) 1f else .4f
                contentDescription = activity.getString(R.string.rpg_reroll)
                setOnClickListener { if (engine.reroll(item, i)) { changed(); pulse(1.03f) } }
            }
            chip.addView(label(13f, palette.text, bold = true).apply { text = activity.getString(R.string.rpg_reroll_symbol) })
            chip.addView(RpgPixelView(activity, art.sprite("dust")), LinearLayout.LayoutParams(px(16f), px(16f)).apply { leftMargin = px(4f) })
            chip.addView(label(12f, palette.text).apply { text = RpgRules.rerollDust(item).toString(); setPadding(px(2f), 0, 0, 0) })
            row.addView(chip)
            card.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(2f) })
        }
        // Le pouvoir des Légendaires et des Mythiques.
        if (item.power >= 0) card.addView(label(13f, RpgArt.rarityColor(item.rarity.ordinal), bold = true).apply {
            text = String.format(Locale.getDefault(), powerTexts[item.power], Math.round(RpgPower.ALL[item.power].value * item.powerStrength()).toInt())
            setPadding(0, px(3f), 0, 0)
        })
        if (inBag) line(activity.getString(R.string.rpg_power), engine.powerWith(item) - engine.stats.power)

        // La forge : ce que coûte le niveau suivant, et sa chance de réussir.
        val canForge = item.forge < item.rarity.forgeMax
        if (canForge) {
            val cost = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL or Gravity.END; setPadding(0, px(6f), 0, 0) }
            fun price(icon: PxSprite, text: String, enough: Boolean) {
                cost.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(18f), px(18f)).apply { leftMargin = px(10f) })
                cost.addView(label(13f, if (enough) palette.text else palette.error).apply { this.text = text; setPadding(px(3f), 0, 0, 0) })
            }
            price(art.sprite("coin"), format.short(RpgRules.upgradeGold(item)), s.gold >= RpgRules.upgradeGold(item))
            price(art.ore(item.world), RpgRules.upgradeOre(item).toString(), s.ores[item.world] >= RpgRules.upgradeOre(item))
            if (RpgRules.upgradeDust(item) > 0) price(art.sprite("dust"), RpgRules.upgradeDust(item).toString(), s.dust >= RpgRules.upgradeDust(item))
            val chance = RpgRules.upgradeChance(item)
            if (chance < 100) cost.addView(label(13f, palette.secondary, bold = true).apply { text = activity.getString(R.string.rpg_chance, chance); setPadding(px(12f), 0, 0, 0) })
            card.addView(cost)
        }
        var actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, px(8f), 0, 0) }
        fun button(textRes: Int, main: Boolean, enabled: Boolean, action: () -> Unit) {
            actions.addView(TextView(activity).apply {
                setText(textRes); textSize = 14f * big; typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (main) palette.onAccent else palette.text)
                background = surface(if (main) palette.accent else palette.surface, 16f, if (main) 0 else palette.outline)
                setPadding(px(16f), px(9f), px(16f), px(9f))
                alpha = if (enabled) 1f else .4f
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = px(8f) })
        }
        if (inBag) button(R.string.rpg_dismantle, false, true) { engine.dismantle(item); changed() }
        // Fusion : cette pièce et deux semblables du sac en donnent une de la rareté au-dessus.
        if (inBag && RpgRules.canFuse(item.rarity)) {
            actions.addView(RpgPixelView(activity, art.sprite("dust")), LinearLayout.LayoutParams(px(16f), px(16f)).apply { leftMargin = px(10f) })
            actions.addView(label(12f, if (s.dust >= RpgRules.fuseDust(item.rarity)) palette.text else palette.error).apply {
                text = RpgRules.fuseDust(item.rarity).toString(); gravity = Gravity.CENTER_VERTICAL; setPadding(px(2f), px(9f), 0, 0) })
            button(R.string.rpg_fuse, false, engine.canFuse(item)) {
                val made = engine.fuse(item)
                if (made != null) { selected = made; changed(); pulse(1.06f) }
            }
        }
        card.addView(actions)
        actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, px(6f), 0, 0) }
        if (canForge) button(R.string.rpg_upgrade, !inBag, engine.canUpgrade(item)) {
            when (engine.upgrade(item)) {
                RpgEngine.Forge.SUCCESS -> { changed(); pulse(1.06f) }
                RpgEngine.Forge.FAILED -> { changed(); shake() }
                RpgEngine.Forge.REFUSED -> Unit
            }
        }
        if (inBag) button(R.string.rpg_equip, true, true) { engine.equip(item); changed() }
        card.addView(actions)
    }

    private fun changed() { refresh(); onChanged() }

    private fun pulse(scale: Float) {
        card.animate().cancel()
        card.scaleX = scale; card.scaleY = scale
        card.animate().scaleX(1f).scaleY(1f).setDuration(220L).start()
    }

    private fun shake() {
        card.animate().cancel()
        card.translationX = px(8f).toFloat()
        card.animate().translationX(0f).setDuration(260L).setInterpolator(android.view.animation.BounceInterpolator()).start()
    }

    private companion object { const val KEY_SORT = "sort" }
}
