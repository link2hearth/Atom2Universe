package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.PopupWindow
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgPower
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.games.pixel.PxSprite
import java.util.Locale

/** Une case du sac ou de l'équipement : la pièce dans un cadre à la couleur de sa rareté. */
@SuppressLint("ViewConstructor")
internal class RpgTile(context: Context, private val ui: RpgUi) : View(context) {
    private val palette = ui.palette
    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixel = Paint().apply { isFilterBitmap = false }
    private val box = RectF()
    private val src = Rect()
    private val dst = Rect()
    private val tick = Path()
    private val star = Path()
    private var bitmap: Bitmap? = null
    private var item: RpgItem? = null
    private var forge = 0
    private var better = false
    private var chosen = false
    private var picked = false
    private var favorite = false

    /**
     * [chosen] : la case ouverte (cadre d'accent) ; [picked] : cochée pendant une sélection de plusieurs pièces ;
     * [forge] : le niveau de forge de l'emplacement, pour une case de l'équipement ; [favorite] : l'étoile du coin.
     */
    fun bind(item: RpgItem?, better: Boolean, chosen: Boolean, picked: Boolean = false, forge: Int = 0, favorite: Boolean = false) {
        bitmap = item?.let { ui.bitmap(ui.art.icon(it)) }
        this.item = item; this.forge = forge; this.better = better; this.chosen = chosen; this.picked = picked; this.favorite = favorite
        isSelected = chosen || picked
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val inset = 2.5f * dp
        box.set(inset, inset, width - inset, height - inset)
        val radius = AppearanceStyle.corner(context, 10f)
        val lit = chosen || picked
        paint.style = Paint.Style.FILL
        paint.color = if (lit) palette.cellHighlight else palette.raised
        canvas.drawRoundRect(box, radius, radius, paint)
        val it = item
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = (if (lit) 3f else 2f) * dp
        paint.color = if (lit) palette.accent else if (it == null) palette.outline else RpgArt.rarityColor(it.rarity.ordinal)
        canvas.drawRoundRect(box, radius, radius, paint)
        if (it == null) return
        bitmap?.let { b ->
            // L'icône remplit sa case : les grandes icônes du pack d'objets s'agrandissent par demi-crans.
            val k = pixelScale(width * .8f / maxOf(b.width, b.height), maxOf(b.width, b.height))
            val bw = (b.width * k).toInt(); val bh = (b.height * k).toInt()
            val left = (width - bw) / 2; val top = (height - bh) / 2
            src.set(0, 0, b.width, b.height); dst.set(left, top, left + bw, top + bh)
            canvas.drawBitmap(b, src, dst, pixel)
        }
        paint.style = Paint.Style.FILL
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = width * .2f
        if (picked) {
            // La coche de la sélection, à la place du niveau de forge.
            val r = width * .13f; val cx = width - r - 5f * dp; val cy = r + 5f * dp
            paint.color = palette.accent
            canvas.drawCircle(cx, cy, r, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = r * .32f; paint.color = palette.onAccent
            tick.rewind(); tick.moveTo(cx - r * .5f, cy); tick.lineTo(cx - r * .12f, cy + r * .4f); tick.lineTo(cx + r * .5f, cy - r * .35f)
            canvas.drawPath(tick, paint)
            paint.style = Paint.Style.FILL
        } else if (forge > 0) {
            paint.color = palette.text; paint.textAlign = Paint.Align.RIGHT
            canvas.drawText(context.getString(R.string.rpg_item_forge, forge), width - 6f * dp, paint.textSize + 4f * dp, paint)
        } else if (favorite) {
            // L'étoile des favorites, dorée et cernée de sombre : elle se lit sur toutes les icônes.
            val r = width * .15f; val cx = width - r - 4f * dp; val cy = r + 4f * dp
            star.rewind()
            for (k in 0 until 10) {
                val a = Math.PI * (k / 5.0 - .5); val d = if (k % 2 == 0) r else r * .45f
                val x = cx + (d * Math.cos(a)).toFloat(); val y = cy + (d * Math.sin(a)).toFloat()
                if (k == 0) star.moveTo(x, y) else star.lineTo(x, y)
            }
            star.close()
            paint.color = STAR; canvas.drawPath(star, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.5f * dp; paint.strokeJoin = Paint.Join.ROUND; paint.color = STAR_EDGE
            canvas.drawPath(star, paint)
            paint.style = Paint.Style.FILL
        }
        paint.color = palette.secondary; paint.textAlign = Paint.Align.LEFT
        canvas.drawText(it.level.toString(), 6f * dp, height - 6f * dp, paint)
        // L'œuf du monde d'où elle vient, dans le coin en bas à droite (le même qu'en haut de la bande).
        ui.bitmap(ui.art.zoneIcon(it.world)).let { b ->
            val k = pixelScale(width * .3f / b.width, b.width)
            val bw = (b.width * k).toInt(); val bh = (b.height * k).toInt()
            val left = width - bw - (4f * dp).toInt(); val top = height - bh - (4f * dp).toInt()
            src.set(0, 0, b.width, b.height); dst.set(left, top, left + bw, top + bh)
            canvas.drawBitmap(b, src, dst, pixel)
        }
        if (better) ui.bitmap(ui.art.sprite("up")).let { b ->
            val k = (width * .22f / b.width).toInt().coerceAtLeast(1)
            val left = (5f * dp).toInt(); val top = (5f * dp).toInt()
            src.set(0, 0, b.width, b.height); dst.set(left, top, left + b.width * k, top + b.height * k)
            canvas.drawBitmap(b, src, dst, pixel)
        }
    }

    companion object {
        /** L'or de l'étoile des favorites, et son trait. */
        const val STAR = 0xFFFFC83D.toInt()
        const val STAR_EDGE = 0xFF5A3A00.toInt()
    }
}

/**
 * La page du héros : son portrait et ses chiffres, ce qu'il porte, puis le sac, sans limite de taille (ses
 * cases sont recyclées, il peut contenir des centaines de pièces).
 *
 * Toucher un emplacement ne garde dans le sac que les pièces qui y vont et ouvre la pièce portée (forge,
 * refonte). Toucher une pièce du sac l'ouvre sous sa rangée : la pièce du sac et celle du héros côte à côte,
 * puis ce que l'échange changerait. « Démonter… » (ou un appui long) passe en sélection : on coche des pièces
 * et la barre du bas les démonte d'un coup.
 */
internal class RpgHeroPage(private val ui: RpgUi, private val engine: RpgEngine, inner: Int, private val onChanged: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val format = ui.format
    private val res = ui.res
    private val prefs = activity.getSharedPreferences("rpg_ui", Context.MODE_PRIVATE)
    private val rarities = res.getStringArray(R.array.rpg_rarities)
    private val slots = res.getStringArray(R.array.rpg_slots)
    private val statNames = res.getStringArray(R.array.rpg_stats)
    private val worldNames = res.getStringArray(R.array.rpg_worlds)
    /** Le nom de chaque dessin, emplacement par emplacement, dans l'ordre des dessins (voir [RpgArt.designIndex]). */
    private val names = arrayOf(res.getStringArray(R.array.rpg_item_names_0), res.getStringArray(R.array.rpg_item_names_1),
        res.getStringArray(R.array.rpg_item_names_2), res.getStringArray(R.array.rpg_item_names_3), res.getStringArray(R.array.rpg_item_names_4),
        res.getStringArray(R.array.rpg_item_names_5), res.getStringArray(R.array.rpg_item_names_6), res.getStringArray(R.array.rpg_item_names_7))
    /** L'emplacement de l'amulette reçoit aussi des livres : le mot qui les désigne. */
    private val bookWord = activity.getString(R.string.rpg_book)
    private val powerTexts = res.getStringArray(R.array.rpg_powers)

    private val columns = (inner / ui.px(58f)).coerceIn(4, 8)
    private val tileSize = inner / columns
    /** Le héros montré : le toucher ouvre le coiffeur ([RpgHairPicker]), où il choisit aussi son habit. */
    private val portrait = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_hairdresser)
        setOnClickListener { RpgHairPicker(ui, engine) { changed() }.show(engine.state.lead) }
    }
    /** Sur le portrait, le symbole du héros montré : le toucher passe à l'autre, qui prend aussi la tête de la file. */
    private val symbols = arrayOf(activity.getString(R.string.rpg_symbol_him), activity.getString(R.string.rpg_symbol_her))
    private val switch = ui.chip(symbols[0]) {
        engine.lead(1 - engine.state.lead)
        selected = null; leaveSelection(); changed()
    }.apply { contentDescription = activity.getString(R.string.rpg_switch_hero) }
    /** Montrer ou cacher le casque porté. L'icône du casque, pâle quand il est caché. */
    private val helmToggle = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_show_helmet)
        setOnClickListener {
            val who = engine.state.lead
            engine.state.helmShown[who] = !engine.state.helmShown[who]
            changed()
        }
    }
    /** Pour elle, en bas, près des pieds : ses bottes en cuissardes (pantalon) ou sa robe. L'icône des bottes, pâle pour la robe. */
    private val bootsToggle = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_show_boots)
        setOnClickListener {
            engine.state.bootsShown = !engine.state.bootsShown
            changed()
        }
    }
    /** En bas à gauche, pour l'un et l'autre : montrer ou cacher la cape de l'armure. La cape à sa couleur, pâle quand elle est cachée. */
    private val capeToggle = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_show_cape)
        setOnClickListener {
            val who = engine.state.lead
            engine.state.capeShown[who] = !engine.state.capeShown[who]
            changed()
        }
    }
    private val headline = ui.label(16f, palette.text, bold = true)
    private val statsBox = GridLayout(activity).apply { columnCount = if (ui.wide) 4 else 2 }
    private val resources = ui.flow()
    private val slotsBox = ui.column()
    private val bagCount = ui.label(13f, palette.secondary).apply { maxLines = 1 }
    private val best = ui.button(activity.getString(R.string.rpg_equip_best), main = true) {
        if (engine.equipBest() > 0) { selected = null; changed() }
    }
    private val header = ui.column()
    private val list = RecyclerView(activity)
    private val pickedCount = ui.label(14f, palette.text, bold = true)
    private val selectionBar = ui.row()
    override val view: LinearLayout = ui.column()

    /** L'emplacement touché : le sac ne montre que ses pièces. */
    private var focus: RpgSlot? = null
    /** La pièce du sac ouverte. */
    private var selected: RpgItem? = null
    /** Sélection de plusieurs pièces en cours, et les pièces cochées. */
    private var picking = false
    private val picked = LinkedHashSet<RpgItem>()
    /** Les pièces du sac affichées, dans l'ordre ; [entries] y glisse la fiche de la pièce ouverte, sous sa rangée. */
    private var shownItems: List<RpgItem> = emptyList()
    private var entries: List<Any> = emptyList()
    private var cardAt = -1
    private var card: View? = null
    private var shownLook: RpgArt.HeroLook? = null
    private var shownWho = -1
    private var pendingPulse = 0f
    private var pendingShake = false

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    private class Holder(view: View) : RecyclerView.ViewHolder(view)

    /** La liste : l'en-tête (héros, emplacements, outils du sac), puis les cases, et la fiche ouverte sur toute la largeur. */
    private val adapter = object : RecyclerView.Adapter<Holder>() {
        // Des identifiants stables : un butin qui tombe refait le sac sans arracher l'en-tête (ses listes déroulantes
        // ouvertes restent ouvertes, un toucher en cours n'est pas perdu).
        init { setHasStableIds(true) }
        override fun getItemId(position: Int): Long =
            if (position == 0) HEADER_ID else (entries[position - 1] as? RpgItem)?.id ?: CARD_ID
        override fun getItemCount() = 1 + entries.size
        override fun getItemViewType(position: Int) = if (position == 0) HEADER else if (entries[position - 1] === CARD_ROW) CARD else TILE
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = when (viewType) {
            HEADER -> Holder(header.also { (it.parent as? ViewGroup)?.removeView(it) })
            TILE -> Holder(RpgTile(activity, ui).apply { layoutParams = RecyclerView.LayoutParams(fill, tileSize) })
            else -> Holder(FrameLayout(activity).apply { layoutParams = RecyclerView.LayoutParams(fill, wrap) })
        }
        override fun onBindViewHolder(holder: Holder, position: Int) {
            when (holder.itemViewType) {
                TILE -> bindTile(holder.itemView as RpgTile, entries[position - 1] as RpgItem)
                CARD -> (holder.itemView as FrameLayout).let { frame ->
                    frame.removeAllViews()
                    selected?.let { frame.addView(card(it, inBag = true), FrameLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f); bottomMargin = px(6f) }) }
                }
            }
        }
    }

    init {
        val top = ui.row(Gravity.TOP).apply { setPadding(0, 0, 0, px(4f)) }
        val frame = FrameLayout(activity)
        frame.addView(portrait, FrameLayout.LayoutParams(px(96f), px(128f)))
        frame.addView(switch, FrameLayout.LayoutParams(wrap, wrap, Gravity.TOP or Gravity.START))
        frame.addView(helmToggle, FrameLayout.LayoutParams(px(26f), px(26f), Gravity.TOP or Gravity.END))
        frame.addView(bootsToggle, FrameLayout.LayoutParams(px(26f), px(26f), Gravity.BOTTOM or Gravity.END))
        frame.addView(capeToggle, FrameLayout.LayoutParams(px(26f), px(26f), Gravity.BOTTOM or Gravity.START))
        top.addView(frame, LinearLayout.LayoutParams(px(96f), px(128f)))
        val side = ui.column().apply { setPadding(px(12f), 0, 0, 0) }
        // Le niveau, et en face, à droite, le bouton des options de la bande.
        val headRow = ui.row()
        headRow.addView(headline, LinearLayout.LayoutParams(0, wrap, 1f))
        headRow.addView(android.widget.ImageView(activity).apply {
            setImageResource(R.drawable.ic_settings_24)
            imageTintList = android.content.res.ColorStateList.valueOf(palette.text)
            background = ui.surface(palette.raised, 10f, palette.outline)
            val m = px(5f); setPadding(m, m, m, m)
            contentDescription = activity.getString(R.string.rpg_options)
            setOnClickListener { showOptions() }
        }, LinearLayout.LayoutParams(px(32f), px(32f)).apply { leftMargin = px(6f) })
        side.addView(headRow)
        side.addView(statsBox)
        top.addView(side, LinearLayout.LayoutParams(0, wrap, 1f))
        header.addView(top)
        header.addView(resources, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
        header.addView(slotsBox, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })

        // Le sac : son contenu et le tri, puis ses actions (démonter en masse, équiper le mieux) et le démontage automatique.
        val sort = KitDropdown.create(activity, palette, res.getStringArray(R.array.rpg_sorts).toList(), { prefs.getInt(KEY_SORT, 0) }) {
            prefs.edit().putInt(KEY_SORT, it).apply(); refresh()
        }.apply { contentDescription = activity.getString(R.string.rpg_sort_desc) }
        val auto = KitDropdown.create(activity, palette, res.getStringArray(R.array.rpg_auto_dismantle).toList(), { engine.state.autoDismantle + 1 }) {
            engine.state.autoDismantle = it - 1
        }.apply { contentDescription = activity.getString(R.string.rpg_auto_desc) }
        val tools = ui.row().apply { setPadding(0, px(10f), 0, px(6f)) }
        tools.addView(RpgPixelView(activity, art.ui("bag")), LinearLayout.LayoutParams(px(22f), px(22f)))
        tools.addView(bagCount.apply { setPadding(px(6f), 0, px(8f), 0) }, LinearLayout.LayoutParams(0, wrap, 1f))
        tools.addView(sort)
        header.addView(tools)
        val actions = ui.row().apply { setPadding(0, 0, 0, px(6f)) }
        actions.addView(ui.button(activity.getString(R.string.rpg_dismantle_many)) { picking = true; selected = null; refresh() })
        ui.add(actions, best)
        actions.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f))
        header.addView(actions)
        if (ui.wide) actions.addView(auto)
        else header.addView(ui.row(Gravity.END).apply { setPadding(0, 0, 0, px(6f)); addView(auto) })
        header.layoutParams = RecyclerView.LayoutParams(fill, wrap)

        list.layoutManager = GridLayoutManager(activity, columns).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = if (adapter.getItemViewType(position) == TILE) 1 else columns
            }
        }
        list.adapter = adapter
        list.itemAnimator = null
        list.isVerticalScrollBarEnabled = false
        list.recycledViewPool.setMaxRecycledViews(TILE, columns * 6)
        view.addView(list, LinearLayout.LayoutParams(fill, 0, 1f))

        // La barre de la sélection, sous le sac : elle n'apparaît que pendant une sélection.
        selectionBar.background = ui.surface(palette.raised, 16f, palette.accent, 2f)
        selectionBar.setPadding(px(12f), px(8f), px(8f), px(8f))
        selectionBar.addView(pickedCount, LinearLayout.LayoutParams(0, wrap, 1f))
        // « Cocher » déroule Tout puis chaque rareté : le choix s'ajoute aux pièces déjà cochées, sans jamais prendre
        // une pièce meilleure que celle portée. Le bouton revient ensuite sur son nom, prêt pour une autre rareté.
        val tickLabels = listOf(activity.getString(R.string.rpg_tick), activity.getString(R.string.rpg_select_all)) + rarities
        lateinit var tick: android.widget.Spinner
        tick = KitDropdown.create(activity, palette, tickLabels, { 0 }) { choice ->
            for (item in shownItems) if ((choice == 1 || item.rarity.ordinal == choice - 2) && !item.favorite && !engine.isBetter(item)) picked.add(item)
            tick.setSelection(0, false)
            refresh()
        }
        ui.add(selectionBar, tick)
        ui.add(selectionBar, ui.button(activity.getString(android.R.string.cancel)) { leaveSelection(); refresh() })
        ui.add(selectionBar, ui.button(activity.getString(R.string.rpg_dismantle), main = true) {
            engine.dismantleAll(picked)
            leaveSelection(); changed()
        })
        view.addView(selectionBar, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })
    }

    private fun leaveSelection() { picking = false; picked.clear() }

    override fun back(): Boolean {
        if (picking) { leaveSelection(); refresh(); return true }
        if (selected != null) { selected = null; refresh(); return true }
        if (focus != null) { focus = null; refresh(); return true }
        return false
    }

    // ── Contenu ───────────────────────────────────────────────────────────────────────────────

    /** Chaque dessin a son nom, unique dans tout le jeu. */
    private fun itemName(item: RpgItem): String = names[item.slot.ordinal].getOrElse(art.designIndex(item)) { slots[item.slot.ordinal] }

    /** La forge de l'emplacement où va cette pièce : elle vaut pour la pièce portée comme pour celles du sac. */
    private fun forgeOf(item: RpgItem): Int = engine.state.forgesOf(engine.state.lead)[item.slot.ordinal]

    private fun decimal(v: Double, digits: Int = 1): String = String.format(Locale.getDefault(), "%.${digits}f", v)
    /** Un petit chiffre garde une décimale : entre deux pièces l'écart est souvent de quelques dixièmes. */
    private fun fine(v: Double): String = if (v < 100.0) decimal(v) else format.short(v)
    private fun percent(fraction: Double): String = activity.getString(R.string.rpg_percent, decimal(fraction * 100.0))
    /** La couleur d'une rareté, assez contrastée pour un texte sur les cadres de la page. */
    private fun rarityInk(item: RpgItem) = KitPalette.ensureContrast(RpgArt.rarityColor(item.rarity.ordinal), palette.raised, 4.5)

    /**
     * Les chiffres de la fiche, dans l'ordre où la page les montre : la puissance de l'équipe, puis les stats de
     * [com.Atom2Universe.app.crypto.rpg.engine.RpgStat] : celles du héros montré ([own] : ses coups, sa vie, ses
     * critiques sont les siens, ce qui s'affiche est ce qui compte en combat), l'or et la trouvaille de l'équipe.
     */
    private fun figures(team: com.Atom2Universe.app.crypto.rpg.engine.RpgStats, own: com.Atom2Universe.app.crypto.rpg.engine.RpgStats) =
        doubleArrayOf(team.power, own.attack, own.hp, own.defense, own.speed, own.crit, own.critDamage, own.lifesteal, team.find, team.gold)
    private fun figureName(i: Int) = when (i) {
        0 -> activity.getString(R.string.rpg_power)
        else -> statNames[i - 1]
    }
    private fun figureText(i: Int, v: Double) = when {
        i == 0 || i == 3 -> fine(v); i <= 2 -> format.short(v); i == 4 -> decimal(v, 2)
        else -> percent(v)
    }
    /** Ce que les collections terminées de l'emplacement donnent à la pièce qu'on y porte : la fiche montre les chiffres qui comptent. */
    private fun boost(item: RpgItem): Double = 1.0 + RpgRules.collectBonus(engine.state, item.slot.ordinal) / 100.0

    private var resKey = ""

    private var gearKey = 0L

    /** Ce que le héros porte et ce que contient le sac, en un nombre : il change dès qu'une pièce arrive ou part. */
    private fun gearKeyOf(s: com.Atom2Universe.app.crypto.rpg.engine.RpgState): Long {
        var key = s.bag.size.toLong()
        for (item in s.bag) key = key * 31 + item.id
        for (who in 0..1) for (slot in RpgSlot.ALL) key = key * 31 + (s.equippedIn(slot, who)?.id ?: 0L)
        key = key * 31 + s.lead
        // Ce que le combat change aussi sur la fiche : niveau, étage et monde (en-tête, stats), forge payable ou non.
        key = key * 31 + s.level
        key = key * 31 + s.depth()
        for (level in s.pets) key = key * 31 + level
        for (slot in RpgSlot.ALL) key = key * 2 + if (engine.canUpgrade(slot)) 1 else 0
        return key
    }

    /** Les ressources montent pendant que la fiche est ouverte, et le butin qui tombe entre dans le sac sous les yeux. */
    override fun tick() {
        val s = engine.state
        if (gearKeyOf(s) != gearKey) { refresh(); return }
        val key = ui.resourceKey(s)
        if (key != resKey) { resKey = key; ui.fillResources(resources, s) }
    }

    override fun refresh() {
        val s = engine.state
        gearKey = gearKeyOf(s)
        if (selected != null && selected !in s.bag) selected = null
        // Une pièce cochée a pu quitter le sac (équipée, démontée pour faire de la place) : le compte reste juste.
        if (picked.isNotEmpty()) picked.retainAll(s.bag.toHashSet())
        if (shownWho != s.lead || shownLook?.matches(s) != true) {
            val look = art.hero(s, s.lead); shownLook = look; shownWho = s.lead; portrait.sprite = HeroPainter.portrait(look)
        }
        switch.text = symbols[s.lead]
        // En pièces de personnage (pas dans un habit d'avant) : casque, bottes et cape se cachent.
        val newLook = s.heroSkin[s.lead] == 0
        val helm = s.equippedIn(RpgSlot.HELMET, s.lead)
        helmToggle.visibility = if (newLook && helm != null) View.VISIBLE else View.GONE
        if (newLook && helm != null) { helmToggle.sprite = art.icon(helm); helmToggle.alpha = if (s.helmShown[s.lead]) 1f else .35f }
        val boots = if (newLook && s.lead == 1) s.equippedIn(RpgSlot.BOOTS, 1) else null
        bootsToggle.visibility = if (boots != null) View.VISIBLE else View.GONE
        if (boots != null) { bootsToggle.sprite = art.icon(boots); bootsToggle.alpha = if (s.bootsShown) 1f else .35f }
        val cape = if (newLook) art.capeIcon(s, s.lead) else null
        capeToggle.visibility = if (cape != null) View.VISIBLE else View.GONE
        if (cape != null) { capeToggle.sprite = cape; capeToggle.alpha = if (s.capeShown[s.lead]) 1f else .35f }
        headline.text = activity.getString(R.string.rpg_join3, activity.getString(R.string.rpg_hero_level, s.level), worldNames[s.world], activity.getString(R.string.rpg_floor, s.floor))

        statsBox.removeAllViews()
        val now = figures(engine.stats, engine.duo[s.lead])
        for (i in now.indices) {
            // Vol de vie, trouvaille et or n'apparaissent qu'une fois gagnés.
            if (i >= 7 && now[i] <= 0.0) continue
            val strong = i == 0
            statsBox.addView(ui.label(13f, if (strong) palette.text else palette.secondary, strong).apply { text = figureName(i); setPadding(0, px(1f), px(10f), px(1f)) })
            statsBox.addView(ui.label(13f, palette.text, strong).apply { text = figureText(i, now[i]); setPadding(0, 0, px(22f), 0) })
        }

        ui.fillResources(resources, s); resKey = ui.resourceKey(s)

        card = null; pendingPulse = 0f; pendingShake = false
        buildSlots()
        buildBag()
        selectionBar.visibility = if (picking) View.VISIBLE else View.GONE
        pickedCount.text = res.getQuantityString(R.plurals.rpg_pieces, picked.size, picked.size)
        // Le sac est sous ses yeux : tout ce qu'il contient est vu, la flèche de la bande s'éteint.
        if (s.bagSeen < s.nextId - 1) { s.bagSeen = s.nextId - 1; onChanged() }
    }

    /** Les huit emplacements : sur une rangée si la page est assez large, sinon sur deux. */
    private fun buildSlots() {
        val s = engine.state
        slotsBox.removeAllViews()
        val perRow = if (columns >= RpgSlot.ALL.size) RpgSlot.ALL.size else RpgSlot.ALL.size / 2
        var line = ui.row(Gravity.TOP)
        for (slot in RpgSlot.ALL) {
            if (slot.ordinal % perRow == 0) { line = ui.row(Gravity.TOP); slotsBox.addView(line) }
            val item = s.equippedIn(slot, s.lead)
            val on = focus == slot
            val cell = ui.column().apply { gravity = Gravity.CENTER_HORIZONTAL }
            cell.addView(RpgTile(activity, ui).apply {
                bind(item, false, on, forge = s.forgesOf(s.lead)[slot.ordinal])
                contentDescription = slots[slot.ordinal]
                setOnClickListener {
                    focus = if (on) null else slot
                    selected = null
                    refresh()
                }
            }, LinearLayout.LayoutParams(tileSize, tileSize))
            cell.addView(ui.label(11f, if (on) palette.ink else palette.tertiary, on).apply { text = slots[slot.ordinal]; gravity = Gravity.CENTER; maxLines = 1 })
            line.addView(cell, LinearLayout.LayoutParams(tileSize, wrap))
        }
        // La pièce portée à l'emplacement touché, tant qu'aucune pièce du sac n'est ouverte.
        val worn = focus?.let { s.equippedIn(it, s.lead) }
        if (worn != null && selected == null && !picking)
            slotsBox.addView(card(worn, inBag = false), LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun buildBag() {
        val s = engine.state
        val slot = focus
        best.visibility = if (s.bag.any { engine.isBetter(it, s.lead) }) View.VISIBLE else View.GONE
        shownItems = when {
            // Un emplacement touché : ses pièces, la plus utile d'abord.
            slot != null -> s.bag.filter { it.slot == slot }.sortedByDescending { engine.powerWith(it) }
            prefs.getInt(KEY_SORT, 0) == 1 -> s.bag.sortedWith(compareBy<RpgItem> { it.slot.ordinal }.thenByDescending { it.base() / it.slot.base })
            prefs.getInt(KEY_SORT, 0) == 2 -> s.bag.sortedWith(compareByDescending<RpgItem> { it.level }.thenByDescending { it.rarity.ordinal })
            else -> s.bag.sortedWith(compareByDescending<RpgItem> { it.rarity.ordinal }.thenByDescending { it.level })
        }
        // Le sac entier : ses pièces sur ses places ; un emplacement touché : le nombre de ses pièces.
        bagCount.text = if (slot == null) activity.getString(R.string.rpg_bag_count, s.bag.size, s.bagRoom)
            else activity.getString(R.string.rpg_join2, slots[slot.ordinal], res.getQuantityString(R.plurals.rpg_pieces, shownItems.size, shownItems.size))
        // La pièce ouverte se déplie sous sa rangée : sa fiche se glisse juste après la dernière case de la rangée.
        val out = ArrayList<Any>(shownItems.size + 1)
        out.addAll(shownItems)
        val open = selected
        val at = if (open == null) -1 else shownItems.indexOfFirst { it === open }
        cardAt = -1
        if (at >= 0) {
            val index = minOf((at / columns + 1) * columns, shownItems.size)
            out.add(index, CARD_ROW)
            cardAt = index + 1
        }
        entries = out
        adapter.notifyDataSetChanged()
    }

    private fun bindTile(tile: RpgTile, item: RpgItem) {
        tile.bind(item, engine.isBetter(item, engine.state.lead), item === selected, item in picked, favorite = item.favorite)
        tile.contentDescription = itemName(item)
        tile.setOnClickListener {
            if (picking) toggle(item) else selected = if (selected === item) null else item
            refresh(); reveal()
        }
        tile.setOnLongClickListener { selected = null; picking = true; toggle(item); refresh(); true }
    }

    private fun toggle(item: RpgItem) { if (!item.favorite && !picked.remove(item)) picked.add(item) }

    /** Fait défiler juste assez pour que la fiche de la pièce ouverte se voie. */
    private fun reveal() {
        val position = cardAt
        if (position >= 0) list.post { if (position < adapter.itemCount) list.smoothScrollToPosition(position) }
    }

    /** L'image d'une pièce, son nom à la couleur de sa rareté (avec la forge de l'emplacement si [forged]), puis [subtitle]. */
    private fun title(item: RpgItem, subtitle: String, size: Float, forged: Boolean = false, star: Boolean = false): LinearLayout {
        val forge = if (forged) forgeOf(item) else 0
        val row = ui.row()
        row.addView(RpgPixelView(activity, art.icon(item)), LinearLayout.LayoutParams(px(size), px(size)))
        val words = ui.column().apply { setPadding(px(8f), 0, 0, 0) }
        words.addView(ui.label(if (size >= 40f) 16f else 14f, rarityInk(item), bold = true).apply {
            text = if (forge > 0) activity.getString(R.string.rpg_item_title, itemName(item), forge) else itemName(item)
        })
        words.addView(ui.label(12f, palette.secondary).apply { text = subtitle })
        row.addView(words, LinearLayout.LayoutParams(0, wrap, 1f))
        row.addView(RpgPixelView(activity, art.zoneIcon(item.world)).apply { contentDescription = worldNames.getOrNull(item.world) },
            LinearLayout.LayoutParams(px(26f), px(26f)).apply { leftMargin = px(6f); rightMargin = px(2f) })
        if (star) ui.add(row, favoriteChip(item))
        return row
    }

    /** L'étoile des favorites : vide, elle se remplit d'or au toucher ; une favorite n'est ni démontée, ni fondue, ni proposée. */
    private fun favoriteChip(item: RpgItem): View =
        ui.chip(activity.getString(if (item.favorite) R.string.rpg_symbol_favorite else R.string.rpg_symbol_not_favorite)) {
            item.favorite = !item.favorite
            picked.remove(item)
            changed()
        }.apply {
            contentDescription = activity.getString(R.string.rpg_favorite)
            if (item.favorite) setTextColor(KitPalette.ensureContrast(RpgTile.STAR, palette.raised, 3.0))
        }

    /**
     * Ce que vaut une pièce : sa stat (forge de l'emplacement comprise : deux pièces se comparent à forge égale),
     * ses bonus (chacun avec sa refonte si [reroll]) et son pouvoir.
     */
    /**
     * La bulle de confirmation d'une refonte, sous le bouton touché : elle nomme le bonus [stat] et son prix [dust]
     * en poussière. Toucher ailleurs la referme sans rien faire.
     */
    private fun confirmReroll(anchor: View, stat: String, dust: String, action: () -> Unit) {
        val box = ui.row().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(10f), px(6f), px(8f), px(6f))
        }
        val bubble = PopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        box.addView(ui.label(13f, palette.text).apply { text = activity.getString(R.string.rpg_reroll_ask, stat) })
        box.addView(RpgPixelView(activity, art.dust()), LinearLayout.LayoutParams(px(16f), px(16f)).apply { leftMargin = px(5f) })
        box.addView(ui.label(13f, palette.text, bold = true).apply { text = activity.getString(R.string.rpg_reroll_price, dust); setPadding(px(2f), 0, 0, 0) })
        ui.add(box, ui.button(activity.getString(R.string.rpg_reroll_yes), true, true, 13f, 13f) { bubble.dismiss(); action() }, 10f)
        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        // Alignée sur le bord droit du bouton, juste dessous.
        bubble.showAsDropDown(anchor, anchor.width - box.measuredWidth, px(4f))
    }

    /**
     * Les pierres runiques qu'on a, une pastille par sorte (« +10 ×3 ») : toucher l'une demande confirmation, puis la
     * grave sur la pièce, qui monte d'autant de niveaux sans dépasser le plus haut étage atteint. Rien à montrer sans
     * pierre, ou quand la pièce y est déjà.
     */
    private fun runes(item: RpgItem): View? {
        val s = engine.state
        if (s.runes.all { it <= 0 } || item.level >= RpgRules.runeCap(s)) return null
        val row = ui.flow().apply { justifyContent = com.google.android.flexbox.JustifyContent.FLEX_END }
        row.addView(ui.label(13f, palette.tertiary, bold = true).apply { setText(R.string.rpg_runes); setPadding(0, 0, px(4f), 0) })
        for (rank in s.runes.indices) {
            if (s.runes[rank] <= 0) continue
            val ink = KitPalette.ensureContrast(RpgArt.rarityColor(RpgRules.runeRarity(rank)), palette.surface, 4.5)
            val chip = ui.row().apply {
                gravity = Gravity.CENTER
                background = ui.surface(palette.surface, 12f, RpgArt.rarityColor(RpgRules.runeRarity(rank)))
                setPadding(px(6f), px(2f), px(8f), px(2f))
                contentDescription = activity.getString(R.string.rpg_rune_name, RpgRules.RUNE_LEVELS[rank])
                setOnClickListener { confirmRune(it, item, rank) }
            }
            chip.addView(RpgPixelView(activity, art.rune(rank)), LinearLayout.LayoutParams(px(20f), px(24f)))
            chip.addView(ui.label(13f, ink, bold = true).apply { text = activity.getString(R.string.rpg_reward, RpgRules.RUNE_LEVELS[rank]); setPadding(px(3f), 0, 0, 0) })
            chip.addView(ui.label(12f, palette.secondary).apply { text = activity.getString(R.string.rpg_rune_count, s.runes[rank]); setPadding(px(4f), 0, 0, 0) })
            row.addView(chip, com.google.android.flexbox.FlexboxLayout.LayoutParams(wrap, wrap).apply { leftMargin = px(6f); topMargin = px(2f); bottomMargin = px(2f) })
        }
        return row
    }

    /**
     * La bulle de confirmation d'une pierre runique, sous la pastille touchée : le niveau avant et après, puis ce que
     * la pièce y gagne, sa stat de base et chacun de ses affixes (« Critique 1,2 % → 1,3 % ▲ »).
     */
    private fun confirmRune(anchor: View, item: RpgItem, rank: Int) {
        if (!engine.canEngrave(item, rank)) return
        val to = RpgRules.engraved(engine.state, item, rank)
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(10f), px(6f), px(8f), px(6f))
        }
        val bubble = PopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        val head = ui.row()
        head.addView(RpgPixelView(activity, art.rune(rank)), LinearLayout.LayoutParams(px(20f), px(24f)))
        head.addView(ui.label(13f, palette.text, bold = true).apply {
            text = activity.getString(R.string.rpg_rune_ask, item.level, to); setPadding(px(5f), 0, 0, 0)
        })
        box.addView(head)
        fun gain(name: String, before: String, after: String) {
            if (before == after) return
            box.addView(ui.label(13f, palette.success).apply {
                text = activity.getString(R.string.rpg_stat_line, name, activity.getString(R.string.rpg_change_up, before, after))
                setPadding(px(25f), px(1f), 0, 0)
            })
        }
        val forge = forgeOf(item)
        val set = boost(item)
        gain(statNames[item.slot.stat.ordinal], fine(item.base(forge) * set), fine(item.base(forge, to) * set))
        for (i in item.bonusStats.indices)
            gain(statNames[item.bonusStats[i]], percent(item.affix(i) * set / 100.0), percent(item.affix(i, to) * set / 100.0))
        val foot = ui.row(Gravity.END).apply { setPadding(0, px(4f), 0, 0) }
        foot.addView(ui.button(activity.getString(R.string.rpg_rune_yes), true, true, 13f, 13f) {
            bubble.dismiss()
            if (engine.engrave(item, rank)) { changed(); pulse(1.06f) }
        })
        box.addView(foot, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, wrap))
        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        bubble.showAsDropDown(anchor, anchor.width - box.measuredWidth, px(4f))
    }

    private fun describe(item: RpgItem, against: RpgItem?, reroll: Boolean): LinearLayout {
        val box = ui.column()
        val forge = forgeOf(item)
        val set = boost(item)
        val base = item.base(forge) * set
        val line = ui.row().apply { setPadding(0, px(2f), 0, 0) }
        line.addView(ui.label(14f, palette.text, bold = true).apply { text = activity.getString(R.string.rpg_stat_line, statNames[item.slot.stat.ordinal], fine(base)) })
        val delta = if (against != null) base - against.base(forge) * set else 0.0
        if (fine(kotlin.math.abs(delta)) != fine(0.0)) line.addView(ui.label(14f, if (delta > 0) palette.success else palette.error, bold = true).apply {
            text = activity.getString(if (delta > 0) R.string.rpg_delta_up else R.string.rpg_delta_down, fine(kotlin.math.abs(delta)))
            setPadding(px(8f), 0, 0, 0)
        })
        box.addView(line)
        for (i in item.bonusStats.indices) {
            val bonus = ui.label(13f, palette.secondary).apply { text = activity.getString(R.string.rpg_bonus_line, decimal(item.affix(i) * set), statNames[item.bonusStats[i]]) }
            if (!reroll) { box.addView(bonus.apply { setPadding(0, px(2f), 0, 0) }); continue }
            // Refonte : le bonus devient un autre contre de la poussière ; le prix monte à chaque refonte de la pièce.
            val row = ui.row()
            row.addView(bonus, LinearLayout.LayoutParams(0, wrap, 1f))
            val chip = ui.row().apply {
                gravity = Gravity.CENTER
                background = ui.surface(palette.surface, 12f, palette.outline)
                setPadding(px(8f), px(3f), px(8f), px(3f))
                alpha = if (engine.canReroll(item, i)) 1f else .4f
                contentDescription = activity.getString(R.string.rpg_reroll)
                // Les refontes sont serrées les unes sous les autres : une petite bulle demande d'abord confirmation.
                setOnClickListener { chip -> if (engine.canReroll(item, i)) confirmReroll(chip, statNames[item.bonusStats[i]], RpgRules.rerollDust(item).toString()) { if (engine.reroll(item, i)) { changed(); pulse(1.03f) } } }
            }
            chip.addView(ui.label(13f, palette.text, bold = true).apply { text = activity.getString(R.string.rpg_reroll_symbol) })
            chip.addView(RpgPixelView(activity, art.dust()), LinearLayout.LayoutParams(px(16f), px(16f)).apply { leftMargin = px(4f) })
            chip.addView(ui.label(12f, palette.text).apply { text = RpgRules.rerollDust(item).toString(); setPadding(px(2f), 0, 0, 0) })
            row.addView(chip)
            box.addView(row, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(2f) })
        }
        // Ses pouvoirs : celui de son dessin, et le second d'une Mythique.
        for (power in intArrayOf(item.power, item.power2)) if (power >= 0) box.addView(ui.label(13f, rarityInk(item), bold = true).apply {
            val v = RpgPower.ALL[power].value
            text = String.format(Locale.getDefault(), powerTexts[power], if (v % 1.0 == 0.0) v.toInt().toString() else decimal(v))
            setPadding(0, px(3f), 0, 0)
        })
        return box
    }

    /** Un des deux cadres de la comparaison : d'où vient la pièce ([heading]), son image, son nom, ce qu'elle vaut. */
    private fun side(item: RpgItem, against: RpgItem?, heading: Int, star: Boolean = false): LinearLayout = ui.column().apply {
        background = ui.surface(palette.surface, 12f, RpgArt.rarityColor(item.rarity.ordinal))
        setPadding(px(10f), px(8f), px(10f), px(8f))
        addView(ui.label(12f, palette.tertiary, bold = true).apply { setText(heading); setPadding(0, 0, 0, px(4f)) })
        addView(title(item, activity.getString(R.string.rpg_join2, rarities[item.rarity.ordinal], activity.getString(R.string.rpg_item_level, item.level)), 34f, star = star))
        addView(describe(item, against, reroll = false), LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
    }

    /** Ce que l'échange changerait aux chiffres du héros : avant → après, en vert ce qui monte, en rouge ce qui baisse. */
    private fun changes(item: RpgItem): View? {
        val before = figures(engine.stats, engine.duo[engine.state.lead])
        val after = figures(engine.statsWith(item), engine.heroWith(item))
        val cells = ArrayList<View>()
        for (i in before.indices) {
            val a = figureText(i, before[i]); val b = figureText(i, after[i])
            if (a == b) continue
            val up = after[i] > before[i]
            val cell = ui.row().apply { setPadding(0, px(2f), px(8f), 0) }
            cell.addView(ui.label(13f, if (i == 0) palette.text else palette.secondary, i == 0).apply { text = figureName(i); setPadding(0, 0, px(8f), 0) })
            cell.addView(ui.label(13f, if (up) palette.success else palette.error, bold = true).apply {
                text = activity.getString(if (up) R.string.rpg_change_up else R.string.rpg_change_down, a, b)
            })
            cells.add(cell)
        }
        if (cells.isEmpty()) return null
        val box = ui.column().apply { setPadding(0, px(8f), 0, 0) }
        box.addView(ui.label(12f, palette.tertiary, bold = true).apply { setText(R.string.rpg_if_equipped) })
        for (chunk in cells.chunked(if (ui.wide) 2 else 1)) {
            val line = ui.row(Gravity.TOP)
            for (cell in chunk) line.addView(cell, LinearLayout.LayoutParams(0, wrap, 1f))
            if (chunk.size == 1 && ui.wide) line.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f))
            box.addView(line)
        }
        return box
    }

    /**
     * La fiche d'une pièce. Du sac : elle et celle du héros dans deux cadres côte à côte, puis ce que l'échange
     * changerait. Portée : ses bonus avec leur refonte, puis la forge de son emplacement. Enfin les actions.
     */
    private fun card(item: RpgItem, inBag: Boolean): View {
        val s = engine.state
        val worn = if (inBag) s.equippedIn(item.slot, s.lead) else null
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, RpgArt.rarityColor(item.rarity.ordinal), 2f)
            setPadding(px(12f), px(8f), px(12f), px(8f))
        }
        card = box
        // La fiche d'une pièce du sac n'est fabriquée qu'à la mise en page : l'animation demandée entre-temps se joue ici.
        if (pendingPulse != 0f) pulse(pendingPulse) else if (pendingShake) shake()
        pendingPulse = 0f; pendingShake = false

        if (worn != null) {
            val both = ui.row(Gravity.TOP).apply { isBaselineAligned = false }
            both.addView(side(item, worn, R.string.rpg_in_bag, star = true), LinearLayout.LayoutParams(0, fill, 1f))
            both.addView(side(worn, null, R.string.rpg_worn), LinearLayout.LayoutParams(0, fill, 1f).apply { leftMargin = px(8f) })
            box.addView(both)
        } else {
            box.addView(title(item, activity.getString(R.string.rpg_join3, rarities[item.rarity.ordinal],
                activity.getString(R.string.rpg_item_level, item.level), if (art.isBook(item)) bookWord else slots[item.slot.ordinal]), 40f, forged = true, star = true))
            box.addView(describe(item, null, reroll = !inBag), LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
        }
        if (inBag) changes(item)?.let { box.addView(it) }

        // La forge de l'emplacement, sur la pièce portée : ce que coûte le niveau suivant, sa chance de réussir, et
        // son bouton au bout de la même ligne (sur un téléphone la ligne serait trop longue : le bouton y rejoint
        // les autres actions).
        val forge = forgeOf(item)
        val canForge = !inBag
        val upgrade = if (!canForge) null else ui.button(activity.getString(R.string.rpg_upgrade), main = true, enabled = engine.canUpgrade(item.slot), pad = 14f) {
            when (engine.upgrade(item.slot)) {
                RpgEngine.Forge.SUCCESS -> { changed(); pulse(1.06f) }
                RpgEngine.Forge.FAILED -> { changed(); shake() }
                RpgEngine.Forge.REFUSED -> Unit
            }
        }
        if (upgrade != null) {
            val cost = ui.row(Gravity.CENTER_VERTICAL or Gravity.END).apply { setPadding(0, px(6f), 0, 0) }
            // À gauche, ce que rapporte le niveau suivant : la stat de la pièce et son gain (« Attaque ▲ 0,4 »).
            val gain = (item.base(forge + 1) - item.base(forge)) * boost(item)
            cost.addView(ui.label(13f, palette.success, bold = true).apply {
                text = activity.getString(R.string.rpg_stat_line, statNames[item.slot.stat.ordinal],
                    activity.getString(R.string.rpg_delta_up, if (gain < 1.0) decimal(gain, 2) else fine(gain)))
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            ui.price(cost, art.coin(), format.short(RpgRules.forgeGold(forge)), s.gold >= RpgRules.forgeGold(forge))
            ui.price(cost, art.ore(), format.short(RpgRules.forgeOre(forge)), s.ore >= RpgRules.forgeOre(forge))
            val chance = RpgRules.forgeChance(forge, s.pitiesOf(s.lead)[item.slot.ordinal])
            if (chance < 100) cost.addView(ui.label(13f, palette.secondary, bold = true).apply { text = activity.getString(R.string.rpg_chance, chance); setPadding(px(12f), 0, 0, 0) })
            if (ui.wide) ui.add(cost, upgrade, 12f)
            box.addView(cost)
        }
        runes(item)?.let { box.addView(it, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) }) }

        // Les autres actions : sur une rangée si la place le permet, sinon sur deux.
        var actions = ui.row(Gravity.CENTER_VERTICAL or Gravity.END).apply { setPadding(0, px(6f), 0, 0) }
        if (inBag && !item.favorite) ui.add(actions, ui.button(activity.getString(R.string.rpg_dismantle), pad = 14f) { engine.dismantle(item); changed() })
        if (inBag && !ui.wide) {
            box.addView(actions)
            actions = ui.row(Gravity.CENTER_VERTICAL or Gravity.END).apply { setPadding(0, px(6f), 0, 0) }
        }
        if (upgrade != null && !ui.wide) ui.add(actions, upgrade)
        if (inBag) ui.add(actions, ui.button(activity.getString(R.string.rpg_equip), main = true, pad = 14f) {
            if (engine.equip(item)) { selected = null; changed() }
        })
        if (actions.childCount > 0) box.addView(actions)
        return box
    }

    private fun changed() { refresh(); onChanged() }

    /** Les options de la bande : une case par réglage (les chiffres des dégâts et des soins, ceux du butin). */
    private fun showOptions() {
        val s = engine.state
        com.Atom2Universe.app.util.ImmersiveAlertDialogBuilder(activity)
            .setTitle(R.string.rpg_options)
            .setMultiChoiceItems(arrayOf(activity.getString(R.string.rpg_damage_numbers), activity.getString(R.string.rpg_loot_numbers)),
                booleanArrayOf(s.damageText, s.lootText)) { _, which, on ->
                if (which == 0) s.damageText = on else s.lootText = on
                onChanged()
            }
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun pulse(scale: Float) {
        val target = card ?: run { pendingPulse = scale; return }
        target.scaleX = scale; target.scaleY = scale
        target.animate().scaleX(1f).scaleY(1f).setDuration(220L).start()
    }

    private fun shake() {
        val target = card ?: run { pendingShake = true; return }
        target.translationX = px(8f).toFloat()
        target.animate().translationX(0f).setDuration(260L).setInterpolator(android.view.animation.BounceInterpolator()).start()
    }

    private companion object {
        const val KEY_SORT = "sort"
        const val HEADER = 0
        const val TILE = 1
        const val CARD = 2
        /** Les identifiants de l'en-tête et de la fiche : ceux des pièces commencent à 1. */
        const val HEADER_ID = -1L
        const val CARD_ID = -2L
        /** La place de la fiche de la pièce ouverte, dans la liste du sac. */
        val CARD_ROW = Any()
    }
}
