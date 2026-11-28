package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgFinds
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgPower
import com.Atom2Universe.app.crypto.rpg.engine.RpgSets
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgTally
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.pixel.PxSprite
import java.util.Locale

/**
 * L'album d'une collection : les dessins d'un emplacement déjà tombés une fois, en grille. Ceux trouvés dans la
 * rareté choisie sont montrés dans un cadre à sa couleur ; ceux trouvés seulement dans une autre restent des ombres.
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
    /** Les dessins trouvés, dans l'ordre de [codes] (un emplacement en a plus de soixante-quatre : pas de masque de bits). */
    private var found = BooleanArray(0)
    private var columns = 1
    /** Un toucher sur un dessin : son rang dans [codes] et le point touché (en points de la vue). */
    var onPick: ((Int, Rect) -> Unit)? = null
    private var downX = 0f
    private var downY = 0f

    init {
        setOnClickListener {
            if (width == 0) return@setOnClickListener
            val cell = width / columns
            val i = (downY / cell).toInt() * columns + (downX / cell).toInt().coerceIn(0, columns - 1)
            if (i in codes.indices) onPick?.invoke(i, Rect(downX.toInt(), downY.toInt(), downX.toInt(), downY.toInt()))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) { downX = event.x; downY = event.y }
        return super.onTouchEvent(event)
    }

    fun bind(designs: Array<PxSprite>, found: BooleanArray, rarity: Int) {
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
                val found = found.getOrElse(i) { false }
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
 * Un monstre du bestiaire au repos, animé : ses images ([frames], toutes du même cadre : il ne tremble pas),
 * agrandies sans flou d'un même facteur. Il ne se redessine que quand il se voit.
 */
@SuppressLint("ViewConstructor")
internal class RpgIdleView(context: Context, private val frames: Array<Bitmap>, fps: Float) : View(context) {
    private val paint = Paint().apply { isFilterBitmap = false }
    private val src = Rect()
    private val dst = Rect()
    private val seen = Rect()
    private val step = (1000f / fps.coerceAtLeast(1f)).toLong()
    /** Chaque monstre part d'une image au hasard : la page ne bat pas la mesure d'un seul bloc. */
    private val start = SystemClock.uptimeMillis() - (Math.random() * step * frames.size).toLong()
    private val next = object : Runnable {
        override fun run() {
            if (isShown && getLocalVisibleRect(seen)) invalidate()
            postDelayed(this, step)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (frames.size > 1) postDelayed(next, step)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(next)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val b = frames[(((SystemClock.uptimeMillis() - start) / step) % frames.size).toInt()]
        // Un grand dessin (zombies, démon) remplit sa case au plus juste : arrondi au demi-cran, un dessin de 95 px
        // tombait à ×1 quand son voisin de 90 px passait à ×1,5, et paraissait bien plus petit (sa remarque du 26/11/2026).
        val exact = minOf(width.toFloat() / b.width, height.toFloat() / b.height)
        val k = if (maxOf(b.width, b.height) >= FINE_SIZE) exact else pixelScale(exact, maxOf(b.width, b.height))
        val bw = (b.width * k).toInt(); val bh = (b.height * k).toInt()
        src.set(0, 0, b.width, b.height)
        // Posé sur le bas de la case, comme sur le chemin.
        val left = (width - bw) / 2; val top = height - bh
        dst.set(left, top, left + bw, top + bh)
        canvas.drawBitmap(b, src, dst, paint)
    }

    private companion object {
        /** À partir de ce côté (en pixels du dessin), l'agrandissement n'est plus arrondi. */
        const val FINE_SIZE = 80
    }
}

/**
 * Le bestiaire, en trois volets. Les monstres : une case par dessin (une place qui tire un dessin parmi plusieurs à
 * chaque combat en a une pour chacun, comptée à part), un onglet par zone (le monde du héros, chaque monde envahisseur,
 * puis chaque étage bonus une fois vu) et un dernier pour tous les boss, dont les chefs des étages bonus et le mimic ;
 * chaque case montre le monstre, combien de fois il a été battu et le palier suivant (un album : les paliers ne
 * donnent rien). Chaque monstre bouge au repos ; un monstre jamais battu n'a pas de case (sa demande du 28/11/2026 :
 * rien ne se devine avant le premier combat), et une zone sans monstre battu n'a pas d'onglet.
 * Les objets : les huit emplacements en cases ; pour celui qu'on touche, une collection par rareté (tous ses dessins,
 * trouvés dans cette rareté), et l'album de celle qu'on touche. Un album seulement : une collection terminée se coche.
 * Les stats : tout ce que la partie a compté (temps, combats, coups, butin, progression, étages bonus).
 * Les compteurs suivent le combat qui continue derrière la fenêtre.
 */
internal class RpgBeastPage(private val ui: RpgUi, private val engine: RpgEngine, private val inner: Int) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_beasts)
    /** Les noms du style « Nouveaux dessins », pour les mondes qui y sont passés ([RpgArt.ghBeast]). */
    private val ghNames = ui.res.getStringArray(R.array.rpg_beasts_gh)
    /** Les noms des autres dessins des places qui en ont plusieurs ([RpgArt.altName]). */
    private val altNames = ui.res.getStringArray(R.array.rpg_beasts_alt)
    /** Le nom des monstres de chaque monde, pour leurs onglets : le monde du héros (« Monde »), puis les envahisseurs (Crypte…). */
    private val invaders = ui.res.getStringArray(R.array.rpg_invaders)
    private val slots = ui.res.getStringArray(R.array.rpg_slots)
    private val rarities = ui.res.getStringArray(R.array.rpg_rarities)
    /** Le nom de chaque dessin, emplacement par emplacement ([RpgArt.designIndex]), le nom des sets, les textes des pouvoirs. */
    private val itemNames = arrayOf(R.array.rpg_item_names_0, R.array.rpg_item_names_1, R.array.rpg_item_names_2, R.array.rpg_item_names_3,
        R.array.rpg_item_names_4, R.array.rpg_item_names_5, R.array.rpg_item_names_6, R.array.rpg_item_names_7).map { ui.res.getStringArray(it) }
    private val setNames = ui.res.getStringArray(R.array.rpg_set_names)
    private val powerTexts = ui.res.getStringArray(R.array.rpg_powers)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    /** Le volet montré ([MONSTERS], [ITEMS] ou [STATS]) ; et, pour les objets, l'emplacement et la rareté choisis. */
    private var tab = MONSTERS
    /** La zone montrée dans le volet des monstres : le monde du héros (0), un envahisseur, un étage bonus ([YARD]…) ou les boss ([BOSSES]). */
    private var zone = 0
    private var slot = 0
    private var rarity = 0

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    /** Une case et ce qui y change pendant le combat. */
    private inner class Cell(val beast: Int, val drawing: Int) {
        val count = ui.label(12f, palette.secondary).apply { maxLines = 1 }
        val gauge = RpgGauge(activity, palette)
        var shown = -1L

        fun bind() {
            val s = engine.state
            val kills = s.killsOf(beast, drawing)
            if (kills == shown) return
            shown = kills
            val tier = RpgRules.beastTier(beast, kills)
            val goal = RpgRules.beastGoal(beast, tier)
            val from = if (tier == 0) 0L else RpgRules.beastGoal(beast, tier - 1)
            count.text = activity.getString(R.string.rpg_progress, ui.format.short(kills.toDouble()), ui.format.short(goal.toDouble()))
            gauge.fraction = (kills - from).toFloat() / (goal - from)
        }
    }

    private val cells = ArrayList<Cell>()
    private var shape = ""

    /** Ce qui change la forme de la page : le volet, les monstres déjà rencontrés, ou les dessins trouvés et la pièce portée. */
    private fun shapeKey(): String {
        val s = engine.state
        if (tab == STATS) return "t" + (0..2).joinToString("") { if (bonusSeen(it)) "1" else "0" }
        if (tab == ITEMS) return "i$slot.$rarity." + RpgWorld.ALL.indices.joinToString(";") { s.found[it][slot].joinToString(",") } +
            "." + s.equipped.joinToString(",") { it?.id?.toString() ?: "" }
        return buildString {
            append(zone)
            // Un dessin battu le reste : leur nombre suffit à dire qu'un nouveau est apparu.
            append('.').append(s.slain.count { it > 0 }).append('.').append(s.slainAlt.count { it > 0 })
            append('.').append(s.finds.size).append('.').append(s.findNew.size)
        }
    }

    /** Un monstre est connu (il a sa case) dès qu'il a été battu une fois ; avant, rien, même découvert. */
    private fun known(beast: Int, drawing: Int): Boolean = engine.state.killsOf(beast, drawing) > 0

    // ── La révélation des découvertes ─────────────────────────────────────────────────────────

    /**
     * La scène de l'antre, sans son dragon, en mode découverte ([RpgChestScene.showBeast]) : en haut de la page tant
     * qu'une découverte attend ([RpgEngine.seenFind]). Toucher la scène passe l'animation, puis montre la suivante.
     */
    private val findScene by lazy { RpgChestScene(art, lair = false) }
    private var findView: RpgChestView? = null
    private val findTitle = ui.label(15f, palette.text, bold = true).apply { gravity = Gravity.CENTER }
    private val findName = ui.label(13f, palette.secondary, bold = true).apply { gravity = Gravity.CENTER }
    /** Le dessin montré par la scène (-1 : aucun). */
    private var showing = -1

    private fun reveal() {
        val look = engine.state.findNew.firstOrNull() ?: return
        val view = findView ?: RpgChestView(activity, findScene) { findName.text = name(RpgFinds.beastOf(showing), RpgFinds.drawingOf(showing)) }
            .also { v ->
                findView = v
                v.setOnClickListener {
                    if (findScene.busy) findScene.skip()
                    else if (showing >= 0) { engine.seenFind(showing); showing = -1; refresh() }
                }
            }
        if (showing != look) {
            showing = look
            val beast = RpgFinds.beastOf(look)
            val idle = art.beastIdle(beast, RpgFinds.drawingOf(look))
            findScene.showBeast(idle.anim.frames, idle.fps, RpgFinds.isBoss(look))
            view.arm()
            findTitle.text = when {
                RpgFinds.opensWorld(engine.state, look) -> activity.getString(R.string.rpg_find_invasion, invaders[RpgRules.beastWorld(beast)])
                RpgFinds.isBoss(look) -> activity.getString(R.string.rpg_find_boss)
                else -> activity.getString(R.string.rpg_find_monster)
            }
            findName.text = ""
        }
        list.addView(findTitle, LinearLayout.LayoutParams(fill, wrap).apply { bottomMargin = px(4f) })
        list.addView(view, LinearLayout.LayoutParams(fill, wrap))
        list.addView(findName, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f); bottomMargin = px(10f) })
    }

    /** Les images d'un monstre au repos et leur cadence. */
    private class Idle(val frames: Array<Bitmap>, val fps: Float, val bytes: Int)

    /** Les images déjà faites, gardées tant qu'elles tiennent dans [IDLE_KB] : passer d'un onglet à l'autre ne redécode rien. */
    private val idles = object : LruCache<Int, Idle>(IDLE_KB) {
        override fun sizeOf(key: Int, value: Idle): Int = value.bytes / 1024 + 1
    }

    /**
     * Le dessin [drawing] du monstre [beast] au repos, rogné au plus juste sur toutes ses images à la fois (les
     * dessins des packs ont de grandes marges).
     */
    private fun idle(beast: Int, drawing: Int): Idle {
        val key = beast * RpgRules.ALT_STRIDE + drawing
        idles.get(key)?.let { return it }
        val look = art.beastIdle(beast, drawing)
        val shown = look.anim.frames
        var x0 = Int.MAX_VALUE; var y0 = Int.MAX_VALUE; var x1 = -1; var y1 = -1
        for (f in shown) {
            val px = f.px
            for (y in 0 until f.h) for (x in 0 until f.w) if (px[y * f.w + x] ushr 24 != 0) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
            }
        }
        if (x1 < 0) { x0 = 0; y0 = 0; x1 = 0; y1 = 0 }
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        val frames = Array(shown.size) { i ->
            val f = shown[i]; val src = f.px
            val out = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                val sx = x0 + x; val sy = y0 + y
                if (sx < f.w && sy < f.h) out[y * w + x] = src[sy * f.w + sx]
            }
            Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
        }
        return Idle(frames, look.fps, w * h * 4 * frames.size).also { idles.put(key, it) }
    }

    /** Le nom du dessin [drawing] du monstre [beast]. */
    private fun name(beast: Int, drawing: Int): String =
        if (drawing > 0) art.altName(beast, drawing).let { if (it >= 0) altNames[it] else names[beast] }
        else art.ghBeast(beast).let { if (it >= 0) ghNames[it] else names[beast] }

    private fun cell(entry: Long): View {
        val beast = (entry ushr 8).toInt(); val drawing = (entry and 0xFF).toInt()
        val box = ui.row().apply {
            background = ui.surface(palette.raised, 12f, palette.outline)
            setPadding(px(6f), px(5f), px(8f), px(5f))
        }
        val look = idle(beast, drawing)
        box.addView(RpgIdleView(activity, look.frames, look.fps), LinearLayout.LayoutParams(px(PICTURE_WIDE), px(PICTURE)))
        val text = ui.column().apply { setPadding(px(8f), 0, 0, 0) }
        text.addView(ui.label(13f, palette.text, bold = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            this.text = name(beast, drawing)
        })
        val c = Cell(beast, drawing)
        val line = ui.row()
        line.addView(c.count, LinearLayout.LayoutParams(0, wrap, 1f))
        text.addView(line)
        text.addView(c.gauge, LinearLayout.LayoutParams(fill, px(3f)).apply { topMargin = px(3f) })
        c.bind()
        cells.add(c)
        box.addView(text, LinearLayout.LayoutParams(0, wrap, 1f))
        return box
    }

    /** Les cases des dessins [beasts] ([entries]) : deux par rangée quand la page est large, une seule sinon. */
    private fun grid(beasts: List<Long>) {
        val perRow = if (ui.wide) 2 else 1
        var line = ui.row()
        for (k in beasts.indices) {
            if (k % perRow == 0) {
                line = ui.row().apply { isBaselineAligned = false }
                list.addView(line, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
            }
            line.addView(cell(beasts[k]), LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(if (k % perRow == 0) 0f else 5f) })
        }
        // Une rangée incomplète garde des cases de la même largeur.
        if (beasts.size % perRow != 0) line.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f).apply { leftMargin = px(5f) })
    }

    /** Les cases du monstre [beast] : une par dessin déjà battu (rang du monstre × 256 + dessin). */
    private fun entries(beast: Int): List<Long> =
        (0 until RpgRules.drawings(beast)).filter { !RpgFinds.retired(beast, it) && known(beast, it) }.map { (beast.toLong() shl 8) or it.toLong() }

    private fun yardSeen(): Boolean = (RpgWorld.ALL.size * RpgRules.WORLD_BEASTS until RpgRules.MIMIC).any { engine.state.slain[it] > 0 }

    /** La forêt des critters a été vue : un de ses monstres (ou leur chef) a été battu. */
    private fun woodsSeen(): Boolean = (RpgRules.CRITTER..RpgRules.CRITTER_CHIEF).any { engine.state.slain[it] > 0 }

    /** Le camp de la horde a été vu : un de ses monstres (ou leur chef) a été battu. */
    private fun campSeen(): Boolean = (RpgRules.HORDE..RpgRules.HORDE_CHIEF).any { engine.state.slain[it] > 0 }

    /** Les onglets des zones : le monde du héros, les envahisseurs, les étages bonus déjà vus, les boss. Ils défilent de côté si la place manque. */
    private fun zones() {
        val s = engine.state
        val line = ui.row()
        var chosen: View? = null
        fun tab(title: String, id: Int) {
            val on = zone == id
            val view = ui.label(12f, if (on) palette.text else palette.secondary, bold = true).apply {
                text = title; gravity = Gravity.CENTER; maxLines = 1
                setPadding(px(9f), px(5f), px(9f), px(5f))
                background = ui.surface(if (on) palette.cellHighlight else palette.raised, 12f, if (on) palette.accent else palette.outline, if (on) 2f else 1f)
                setOnClickListener { if (!on) { zone = id; refresh() } }
            }
            if (on) chosen = view
            line.addView(view, LinearLayout.LayoutParams(wrap, wrap).apply { leftMargin = px(if (line.childCount == 0) 0f else 5f) })
        }
        tab(invaders[0], 0)
        for (w in s.worldsOpen) if (w > 0 && zoneCells(w).isNotEmpty()) tab(invaders[w], w)
        if (yardSeen()) tab(activity.getString(R.string.rpg_graveyard), YARD)
        if (woodsSeen()) tab(activity.getString(R.string.rpg_critter_woods), WOODS)
        if (campSeen()) tab(activity.getString(R.string.rpg_horde_camp), CAMP)
        if (zoneCells(BOSSES).isNotEmpty()) tab(activity.getString(R.string.rpg_bosses), BOSSES)
        val strip = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(line) }
        list.addView(strip, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f); bottomMargin = px(2f) })
        // L'onglet choisi reste en vue quand la rangée défile.
        strip.post { chosen?.let { strip.scrollTo((it.left - px(40f)).coerceAtLeast(0), 0) } }
    }

    /** Les trois volets, en haut de la page : monstres, objets, stats. */
    private fun switcher() {
        val line = ui.row()
        fun choice(title: Int, on: Boolean, pick: () -> Unit) {
            line.addView(ui.label(13f, if (on) palette.text else palette.secondary, bold = true).apply {
                setText(title); gravity = Gravity.CENTER; maxLines = 1
                setPadding(px(8f), px(6f), px(8f), px(6f))
                background = ui.surface(if (on) palette.cellHighlight else palette.raised, 14f, if (on) palette.accent else palette.outline, if (on) 2f else 1f)
                setOnClickListener { if (!on) { pick(); refresh() } }
            }, LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(if (line.childCount == 0) 0f else 6f) })
        }
        choice(R.string.rpg_beasts_monsters, tab == MONSTERS) { tab = MONSTERS }
        choice(R.string.rpg_beasts_items, tab == ITEMS) { tab = ITEMS }
        choice(R.string.rpg_beasts_stats, tab == STATS) { tab = STATS }
        list.addView(line)
    }

    private fun monsters() {
        if (zone != 0 && zoneCells(zone).isEmpty()) zone = 0
        zones()
        grid(zoneCells(zone))
    }

    /** Les cases de la zone [id] : ses monstres déjà battus (vide pour un monde pas encore ouvert). */
    private fun zoneCells(id: Int): List<Long> {
        val s = engine.state
        val yard = RpgWorld.ALL.size * RpgRules.WORLD_BEASTS
        if (id in 1 until RpgRules.FOE_WORLDS && id !in s.worldsOpen) return emptyList()
        val beasts = ArrayList<Int>()
        when (id) {
            // Tous les boss : ceux des mondes ouverts, les chefs des étages bonus, le mimic.
            BOSSES -> {
                for (w in s.worldsOpen) for (p in 4..5) RpgFinds.beastAt(w, p).let { if (it >= 0) beasts += it }
                if (yardSeen()) beasts += RpgRules.MIMIC - 1
                if (woodsSeen()) beasts += RpgRules.CRITTER_CHIEF
                if (campSeen()) beasts += RpgRules.HORDE_CHIEF
                beasts += RpgRules.MIMIC
            }
            YARD -> for (k in yard until RpgRules.MIMIC - 1) beasts += k
            WOODS -> for (k in RpgRules.CRITTER until RpgRules.CRITTER_CHIEF) beasts += k
            CAMP -> for (k in RpgRules.HORDE until RpgRules.HORDE_CHIEF) beasts += k
            else -> {
                for (p in intArrayOf(0, 1, 2, 3, 6, 7)) RpgFinds.beastAt(id, p).let { if (it >= 0) beasts += it }
            }
        }
        return beasts.flatMap { entries(it) }
    }

    /**
     * Les huit emplacements, en cases (la pièce portée dans chacune, comme sur la fiche du héros et dans l'antre) : un
     * toucher choisit celui dont on regarde les collections. Sur une rangée si la page est assez large, sinon sur deux.
     */
    private fun slotTiles() {
        val s = engine.state
        val columns = (inner / px(58f)).coerceIn(4, 8)
        val tile = inner / columns
        val perRow = if (columns >= RpgSlot.ALL.size) RpgSlot.ALL.size else RpgSlot.ALL.size / 2
        val box = ui.column()
        var line = ui.row(Gravity.TOP)
        for ((at, piece) in RpgSlot.SHOWN.withIndex()) {
            if (at % perRow == 0) { line = ui.row(Gravity.TOP); box.addView(line) }
            val on = piece.ordinal == slot
            val cell = ui.column().apply { gravity = Gravity.CENTER_HORIZONTAL }
            cell.addView(RpgTile(activity, ui).apply {
                showLevel = false
                bind(s.equippedIn(piece), false, on)
                contentDescription = slots[piece.ordinal]
                // La case choisie, touchée à nouveau, ouvre la bulle de la pièce portée.
                setOnClickListener { v ->
                    if (!on) { slot = piece.ordinal; refresh() }
                    else s.equippedIn(piece)?.let { designBubble(v, Rect(0, 0, v.width, v.height), piece, designOf(it)) }
                }
            }, LinearLayout.LayoutParams(tile, tile))
            cell.addView(ui.label(11f, if (on) palette.ink else palette.tertiary, on).apply { text = slots[piece.ordinal]; gravity = Gravity.CENTER; maxLines = 1 })
            line.addView(cell, LinearLayout.LayoutParams(tile, wrap))
        }
        list.addView(box, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = px(8f); bottomMargin = px(2f); gravity = Gravity.CENTER_HORIZONTAL })
    }

    /**
     * Les collections de l'emplacement choisi : une ligne par rareté, puis l'album de celle qui est choisie. Tous les
     * dessins tombent dès l'étage 1 : l'album montre ceux déjà tombés, des six parts du catalogue à la suite ([RpgArt.zone]).
     */
    private fun collections() {
        val s = engine.state
        val piece = RpgSlot.ALL[slot]
        slotTiles()
        val parts = RpgWorld.ALL.indices.map { art.zone(piece, it) }
        val designs = parts.flatMap { it.asList() }.toTypedArray()
        /** Les dessins trouvés dans la rareté [r], dans l'ordre de [designs]. */
        fun found(r: Int): BooleanArray {
            val out = BooleanArray(designs.size)
            var at = 0
            for (w in parts.indices) {
                val bits = s.found[w][slot][r]
                for (i in parts[w].indices) out[at + i] = i < 63 && bits and (1L shl i) != 0L
                at += parts[w].size
            }
            return out
        }
        // Les raretés en petites cases, de la taille de celles des emplacements (28/11/2026, sa demande) : le cadre à la
        // couleur de la rareté, le compte et sa jauge dedans, la coche quand elle est terminée, le nom dessous.
        val columns = (inner / px(58f)).coerceIn(4, 8)
        val tile = inner / columns
        val perRow = if (columns >= RpgRarity.ALL.size) RpgRarity.ALL.size else (RpgRarity.ALL.size + 1) / 2
        val box = ui.column()
        var line = ui.row(Gravity.TOP)
        for (r in RpgRarity.ALL.indices) {
            if (r % perRow == 0) { line = ui.row(Gravity.TOP); box.addView(line) }
            val on = r == rarity
            val count = found(r).count { it }
            val done = engine.collectionDone(piece, r)
            val cell = ui.column().apply { gravity = Gravity.CENTER_HORIZONTAL }
            val face = ui.column().apply {
                gravity = Gravity.CENTER
                background = ui.surface(if (on) palette.cellHighlight else palette.raised, 10f, RpgArt.rarityColor(r), if (on) 3f else 1.5f)
                contentDescription = rarities[r]
                setOnClickListener { if (!on) { rarity = r; refresh() } }
            }
            if (done) face.addView(ui.label(13f, palette.accent, bold = true).apply {
                setText(R.string.rpg_done_symbol); gravity = Gravity.CENTER; maxLines = 1
            })
            face.addView(ui.label(12f, palette.text, bold = true).apply {
                text = activity.getString(R.string.rpg_progress, count.toString(), designs.size.toString())
                gravity = Gravity.CENTER; maxLines = 1
            })
            face.addView(RpgGauge(activity, palette).apply { fraction = count.toFloat() / designs.size.coerceAtLeast(1) },
                LinearLayout.LayoutParams(tile * 3 / 5, px(3f)).apply { topMargin = px(5f) })
            cell.addView(face, LinearLayout.LayoutParams(tile - px(6f), tile - px(6f)).apply { topMargin = px(3f) })
            cell.addView(ui.label(11f, if (on) palette.ink else palette.tertiary, on).apply {
                text = rarities[r]; gravity = Gravity.CENTER; maxLines = 2
            }, LinearLayout.LayoutParams(tile, wrap).apply { topMargin = px(2f) })
            line.addView(cell, LinearLayout.LayoutParams(tile, wrap))
        }
        list.addView(box, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = px(4f); gravity = Gravity.CENTER_HORIZONTAL })
        // L'album ne montre que les dessins déjà tombés au moins une fois, dans n'importe quelle rareté (sa demande du
        // 28/11/2026) : ceux de la rareté choisie dans leur cadre, les autres en ombre.
        val seen = BooleanArray(designs.size)
        for (r in RpgRarity.ALL.indices) found(r).forEachIndexed { i, f -> if (f) seen[i] = true }
        val kept = designs.indices.filter { seen[it] }
        val here = found(rarity)
        list.addView(RpgDesignGrid(activity, ui).apply {
            bind(Array(kept.size) { designs[kept[it]] }, BooleanArray(kept.size) { here[kept[it]] }, rarity)
            onPick = { i, cell -> designBubble(this, cell, piece, kept[i]) }
        }, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })
    }

    // ── La bulle d'un dessin ──────────────────────────────────────────────────────────────────

    /** La part du catalogue et le numéro dans cette part du dessin [d] de l'emplacement [slot] ([RpgArt.designIndex]). */
    private fun place(slot: RpgSlot, d: Int): IntArray {
        var from = 0
        for (w in RpgWorld.ALL.indices) {
            val n = art.catalog.size(slot, w)
            if (d < from + n) return intArrayOf(w, d - from)
            from += n
        }
        return intArrayOf(-1, -1)
    }

    /** Le dessin [d] est-il tombé dans la rareté [r] ? */
    private fun foundIn(slot: RpgSlot, d: Int, r: Int): Boolean {
        val (w, skin) = place(slot, d)
        return w >= 0 && skin < 63 && engine.state.found[w][slot.ordinal][r] and (1L shl skin) != 0L
    }

    private fun seen(slot: RpgSlot, d: Int): Boolean = RpgRarity.ALL.indices.any { foundIn(slot, d, it) }

    private fun designOf(item: RpgItem?): Int = if (item == null) -1 else art.designIndex(item)

    /**
     * La bulle d'un dessin de l'album ou d'une pièce portée (29/11/2026, sa demande : « un max d'infos ») : son image
     * et son nom dans l'écriture de son set, l'emplacement, s'il est porté et combien en a le sac ; les raretés où il
     * est tombé ; le pouvoir qu'il porte en Légendaire ; puis son set : son bonus et toutes ses pièces (celles jamais
     * tombées restent cachées, comme dans l'album).
     */
    private fun designBubble(anchor: View, cell: Rect, slot: RpgSlot, d: Int) {
        val s = engine.state
        val back = palette.raised
        val set = RpgSetLooks.OF[slot.ordinal].getOrElse(d) { -1 }
        val (w, skin) = place(slot, d)
        if (w < 0) return
        val box = ui.column().apply {
            background = ui.surface(back, 14f, palette.accent, 2f)
            setPadding(px(12f), px(8f), px(12f), px(10f))
        }
        // L'image et le nom, l'emplacement dessous.
        val head = ui.row()
        head.addView(RpgPixelView(activity, art.zone(slot, w)[skin]), LinearLayout.LayoutParams(px(36f), px(36f)).apply { rightMargin = px(8f) })
        val words = ui.column()
        val name = itemNames[slot.ordinal].getOrElse(d) { slots[slot.ordinal] }
        words.addView(if (set >= 0) RpgSetLabel(activity).apply { show(name, set, 15f * ui.big, back) }
            else ui.label(15f, palette.text, bold = true).apply { text = name })
        var where = slots[slot.ordinal]
        if (designOf(s.equippedIn(slot)) == d) where = activity.getString(R.string.rpg_join2, where, activity.getString(R.string.rpg_design_worn))
        val inBag = s.bag.count { it.slot == slot && designOf(it) == d }
        if (inBag > 0) where = activity.getString(R.string.rpg_join2, where, activity.getString(R.string.rpg_design_bag, inBag))
        words.addView(ui.label(12f, palette.secondary).apply { text = where })
        head.addView(words)
        box.addView(head)
        // Les raretés où il est tombé : une pastille par rareté, pleine quand il y est.
        val found = ui.row().apply { setPadding(0, px(8f), 0, 0) }
        found.addView(ui.label(13f, palette.secondary).apply { setText(R.string.rpg_design_found); setPadding(0, 0, px(8f), 0) })
        for (r in RpgRarity.ALL.indices) {
            val has = foundIn(slot, d, r)
            found.addView(View(activity).apply {
                background = ui.surface(if (has) RpgArt.rarityColor(r) else back, 4f, RpgArt.rarityColor(r), 1.5f)
                contentDescription = rarities[r]
            }, LinearLayout.LayoutParams(px(14f), px(14f)).apply { rightMargin = px(4f) })
        }
        box.addView(found)
        // Le pouvoir de son dessin, en Légendaire (une Mythique en a un second, tiré au hasard).
        val element = RpgItemElements.CODES[slot.ordinal].getOrElse(d) { '0' } - '0'
        val named = RpgItemElements.POWERS[slot.ordinal].getOrElse(d) { '-' }.let { if (it == '-') -1 else it - 'A' }
        val power = RpgRules.legendPower(slot, w, skin, element, named)
        if (power >= 0) {
            val v = Math.round(RpgPower.ALL[power].value * 10.0) / 10.0
            val line = String.format(Locale.getDefault(), powerTexts[power], if (v % 1.0 == 0.0) v.toInt().toString() else ui.decimal(v))
            box.addView(ui.label(13f, palette.text).apply {
                text = activity.getString(R.string.rpg_design_power, line.replace(MARKUP, "$1"))
                maxWidth = px(300f); setPadding(0, px(6f), 0, 0)
            })
        }
        // Son set : le nom, les pièces portées, le bonus, puis chaque pièce.
        if (set >= 0) {
            val info = RpgSets.ALL[set]
            val worn = RpgRules.setCount(s, set)
            val top = ui.row().apply { setPadding(0, px(10f), 0, 0) }
            top.addView(ui.label(14f, KitPalette.ensureContrast(RpgSetLooks.INK[set], back, 4.5), bold = true).apply { text = setNames[set] },
                LinearLayout.LayoutParams(0, wrap, 1f))
            top.addView(ui.label(13f, if (worn >= info.need) palette.text else palette.secondary, bold = true).apply {
                text = activity.getString(R.string.rpg_set_count, worn, info.size); setPadding(px(16f), 0, 0, 0)
            })
            box.addView(top, LinearLayout.LayoutParams(fill, wrap))
            val on = worn >= info.need
            box.addView(ui.label(13f, if (on) palette.text else palette.secondary, bold = on).apply {
                text = activity.getString(R.string.rpg_set_need, info.need, ui.setBonus(info)); maxWidth = px(300f); setPadding(0, px(2f), 0, px(4f))
            })
            for (piece in RpgSlot.SHOWN) {
                val looks = RpgSetLooks.OF[piece.ordinal]
                for (k in looks.indices) if (looks[k] == set) {
                    val known = seen(piece, k)
                    val wears = designOf(s.equippedIn(piece)) == k
                    val label = if (known) itemNames[piece.ordinal].getOrElse(k) { slots[piece.ordinal] } else activity.getString(R.string.rpg_design_unknown)
                    box.addView(ui.label(12f, when { wears -> palette.ink; known -> palette.text; else -> palette.tertiary }, wears).apply {
                        text = activity.getString(R.string.rpg_design_piece, slots[piece.ordinal], label)
                        if (k == d && piece == slot) setTypeface(typeface, android.graphics.Typeface.BOLD)
                        maxLines = 1
                    })
                }
            }
        }
        showBubble(box, anchor, cell)
    }

    /** Montre la bulle [box] sous [cell] (le point touché, ou la case) de [anchor], au-dessus s'il n'y a pas la place, sans sortir de l'écran. */
    private fun showBubble(box: View, anchor: View, cell: Rect) {
        val bubble = com.Atom2Universe.app.util.ImmersivePopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        box.setOnClickListener { bubble.dismiss() }
        val screen = activity.resources.displayMetrics
        box.measure(View.MeasureSpec.makeMeasureSpec(screen.widthPixels - px(16f), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED)
        val at = IntArray(2).also { anchor.getLocationOnScreen(it) }
        // Centrée sur le doigt, juste dessous ; au-dessus s'il n'y a pas la place.
        val x = (at[0] + cell.centerX() - box.measuredWidth / 2).coerceAtMost(screen.widthPixels - box.measuredWidth - px(8f)).coerceAtLeast(px(8f))
        val below = at[1] + cell.bottom + px(12f)
        val y = if (below + box.measuredHeight <= screen.heightPixels) below else (at[1] + cell.top - box.measuredHeight - px(12f)).coerceAtLeast(px(8f))
        // Gravity.TOP or START : sans gravité, la fenêtre compterait x et y depuis le centre de l'écran.
        // La bulle se place dans la fenêtre du bestiaire, qui ne commence pas au coin de l'écran.
        val window = IntArray(2).also { anchor.rootView.getLocationOnScreen(it) }
        bubble.showAtLocation(anchor, Gravity.TOP or Gravity.START, x - window[0], y - window[1])
    }

    // ── Stats ─────────────────────────────────────────────────────────────────────────────────

    /** Une ligne de l'onglet Stats : sa valeur est relue à chaque battement de la page. */
    private class StatLine(val view: TextView, val value: () -> String) {
        private var shown: String? = null
        fun bind() { val v = value(); if (v != shown) { shown = v; view.text = v } }
    }

    private val lines = ArrayList<StatLine>()

    /** Un encadré de l'onglet Stats : son titre, puis une ligne par compteur (son nom à gauche, sa valeur à droite). */
    private inner class Section(title: String) {
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 12f, palette.outline)
            setPadding(px(10f), px(7f), px(10f), px(8f))
            addView(ui.label(13f, palette.accent, bold = true).apply { text = title; maxLines = 1 })
        }

        /** [dot] : la couleur d'une pastille devant le nom (celle d'une rareté), 0 : aucune. */
        fun line(label: String, dot: Int = 0, value: () -> String) {
            val row = ui.row()
            if (dot != 0) row.addView(View(activity).apply { background = ui.surface(dot, 5f) },
                LinearLayout.LayoutParams(px(10f), px(10f)).apply { rightMargin = px(7f) })
            row.addView(ui.label(12f, palette.secondary).apply {
                text = label; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            val shown = ui.label(13f, palette.text, bold = true).apply { maxLines = 1; gravity = Gravity.END; setPadding(px(8f), 0, 0, 0) }
            row.addView(shown)
            box.addView(row, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(3f) })
            lines.add(StatLine(shown, value).also { it.bind() })
        }

        fun line(label: Int, value: () -> String) = line(activity.getString(label), 0, value)

        /** Un intertitre dans l'encadré (le nom d'une zone). */
        fun sub(title: String) {
            box.addView(ui.label(12f, palette.text, bold = true).apply { text = title; maxLines = 1 },
                LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
        }
    }

    private fun n(v: Double): String = ui.format.short(v)
    private fun n(v: Long): String = ui.format.short(v.toDouble())
    private fun n(v: Int): String = ui.format.short(v.toDouble())
    private fun of(part: Long, whole: Long): String = activity.getString(R.string.rpg_progress, n(part), n(whole))
    private fun of(part: Int, whole: Int): String = of(part.toLong(), whole.toLong())

    /** Une part en pour cent, arrondie à l'unité. */
    private fun percent(part: Long, whole: Long): String = activity.getString(R.string.rpg_percent,
        String.format(Locale.getDefault(), "%.0f", if (whole > 0L) part * 100.0 / whole else 0.0))

    /** Une durée : « 12 min », « 3 h 05 », puis « 2 j 7 h ». */
    private fun duration(seconds: Double): String {
        val m = (seconds / 60.0).toLong()
        return when {
            m >= DAY -> activity.getString(R.string.rpg_stat_days, (m / DAY).toInt(), (m % DAY / 60).toInt())
            m >= 60 -> activity.getString(R.string.rpg_clock_hours, (m / 60).toInt(), (m % 60).toInt())
            else -> activity.getString(R.string.rpg_clock_minutes, m.toInt())
        }
    }

    /** Toutes les victoires contre les monstres [beasts], tous dessins confondus (sous une aura seulement : [aura]). */
    private fun killsIn(beasts: Iterable<Int>, aura: Boolean = false): Long {
        var sum = 0L
        for (b in beasts) for (d in 0 until RpgRules.drawings(b)) sum += engine.state.killsOf(b, d, aura)
        return sum
    }

    /** La zone bonus [kind] ([RpgTally.YARD]…) a été vue : rencontrée, ou un de ses monstres battu. */
    private fun bonusSeen(kind: Int): Boolean = engine.state.tally.bonusMet[kind] > 0 || when (kind) {
        RpgTally.YARD -> yardSeen()
        RpgTally.WOODS -> woodsSeen()
        else -> campSeen()
    }

    /** Les encadrés : un par sujet ; deux par rangée quand la page est large. */
    private fun stats() {
        val s = engine.state
        val t = s.tally
        val sections = ArrayList<View>()
        fun section(title: String, fill: Section.() -> Unit) { sections += Section(title).apply(fill).box }
        fun section(title: Int, fill: Section.() -> Unit) = section(activity.getString(title), fill)

        section(R.string.rpg_stat_time) {
            line(R.string.rpg_stat_total_time) { duration(t.playTime + t.awayTime) }
            line(R.string.rpg_stat_screen_time) { duration(t.playTime) }
            line(R.string.rpg_stat_away_time) { duration(t.awayTime) }
            line(R.string.rpg_stat_per_hour) { val hours = (t.playTime + t.awayTime) / 3600.0; n(if (hours > 0.0) t.kills / hours else 0.0) }
        }
        section(R.string.rpg_stat_fights) {
            line(R.string.rpg_stat_kills) { n(s.kills) }
            line(R.string.rpg_stat_bosses) { n(s.bossKills) }
            line(R.string.rpg_stat_auras) { n(killsIn(0 until RpgRules.BEASTS, aura = true)) }
            line(R.string.rpg_stat_mimics_caught) { n(t.mimics) }
            line(R.string.rpg_stat_mimics_beaten) { n(s.slain[RpgRules.MIMIC]) }
            line(R.string.rpg_stat_downs) { n(t.downs) }
            line(R.string.rpg_stat_boss_downs) { n(t.bossDowns) }
        }
        section(R.string.rpg_stat_hits) {
            line(R.string.rpg_stat_strikes) { n(t.strikes) }
            line(R.string.rpg_stat_crits) { activity.getString(R.string.rpg_stat_share, n(t.crits), percent(t.crits, t.strikes)) }
            line(R.string.rpg_stat_taps) { n(t.taps) }
            line(R.string.rpg_stat_tap_hits) { n(t.tapHits) }
            line(R.string.rpg_stat_damage) { n(t.damage) }
            line(R.string.rpg_stat_best_hit) { n(t.bestHit) }
            line(R.string.rpg_stat_hurt) { n(t.hurt) }
        }
        section(R.string.rpg_stat_loot) {
            line(R.string.rpg_stat_items) { n(t.items.sum()) }
            for (r in RpgRarity.ALL.indices) line(rarities[r], RpgArt.rarityColor(r)) { n(t.items[r]) }
            line(R.string.rpg_stat_scrapped) { n(t.scrapped) }
            line(R.string.rpg_stat_gold) { n(t.gold) }
            line(R.string.rpg_stat_chests) { n(s.chests) }
            line(R.string.rpg_stat_runes) { n(t.runes) }
            line(R.string.rpg_stat_scrolls) { n(t.scrolls) }
        }
        section(R.string.rpg_stat_progress) {
            line(R.string.rpg_stat_floor) { n(s.floor) }
            line(R.string.rpg_stat_record) { n(s.maxFloor) }
            line(R.string.rpg_stat_skins) { of(s.skins.size, RpgSkins.KEYS.size) }
            line(R.string.rpg_stat_known) {
                var known = 0; var all = 0
                for (b in 0 until RpgRules.BEASTS) for (d in 0 until RpgRules.drawings(b)) { all++; if (s.killsOf(b, d) > 0) known++ }
                of(known, all)
            }
            line(R.string.rpg_stat_tiers) {
                var tiers = 0
                for (b in 0 until RpgRules.BEASTS) for (d in 0 until RpgRules.drawings(b)) tiers += RpgRules.beastTier(b, s.killsOf(b, d))
                n(tiers)
            }
            line(R.string.rpg_stat_forged) { n(t.forged) }
            line(R.string.rpg_stat_forge_fails) { n(t.forgeFails) }
            line(R.string.rpg_stat_rerolls) { n(t.rerolls) }
            line(R.string.rpg_stat_engraved) { n(t.engraved) }
        }
        // Les étages bonus, une zone après l'autre : combien de fois on y est tombé, puis tous les monstres battus là-bas
        // (le chef compris). Seules les zones déjà vues sont nommées, comme dans le volet des monstres.
        val yard = RpgWorld.ALL.size * RpgRules.WORLD_BEASTS
        val bonus = listOf(
            Triple(R.string.rpg_graveyard, RpgTally.YARD, yard until RpgRules.MIMIC),
            Triple(R.string.rpg_critter_woods, RpgTally.WOODS, RpgRules.CRITTER..RpgRules.CRITTER_CHIEF),
            Triple(R.string.rpg_horde_camp, RpgTally.CAMP, RpgRules.HORDE..RpgRules.HORDE_CHIEF),
        ).filter { bonusSeen(it.second) }
        if (bonus.isNotEmpty()) section(R.string.rpg_stat_bonus) {
            for ((name, kind, beasts) in bonus) {
                sub(activity.getString(name))
                line(R.string.rpg_stat_met) { n(t.bonusMet[kind]) }
                line(R.string.rpg_stat_kills) { n(killsIn(beasts)) }
            }
        }
        // Les collections : les cases des albums remplies, et celles terminées (une par emplacement et par rareté).
        section(R.string.rpg_beasts_items) {
            line(R.string.rpg_stat_designs) {
                var found = 0L; var all = 0L
                for (w in RpgWorld.ALL.indices) for (slot in RpgSlot.ALL) {
                    val size = art.catalog.size(slot, w)
                    for (r in RpgRarity.ALL.indices) { all += size; found += java.lang.Long.bitCount(s.found[w][slot.ordinal][r]) }
                }
                of(found, all)
            }
            line(R.string.rpg_stat_collections) {
                var done = 0
                for (slot in RpgSlot.ALL) for (r in RpgRarity.ALL.indices) if (engine.collectionDone(slot, r)) done++
                of(done, RpgSlot.ALL.size * RpgRarity.ALL.size)
            }
        }

        val grid = RpgStatGrid(activity, px(STAT_WIDTH), px(6f))
        for (box in sections) grid.addView(box)
        list.addView(grid, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
    }

    override fun refresh() {
        list.removeAllViews()
        cells.clear()
        lines.clear()
        shape = shapeKey()
        reveal()
        switcher()
        when (tab) { ITEMS -> collections(); STATS -> stats(); else -> monsters() }
    }

    override fun tick() {
        if (shapeKey() != shape) refresh() else { for (c in cells) c.bind(); for (l in lines) l.bind() }
    }

    private companion object {
        /** Le côté du dessin d'une case, et ce que les images des monstres au repos peuvent garder en mémoire (Ko). */
        const val PICTURE = 52f
        /** Un mot souligné des textes de pouvoir, `[[id|mot]]` : dans la bulle d'un dessin, le mot seul. */
        val MARKUP = Regex("""\[\[[^|\]]*\|([^\]]*)]]""")
        /**
         * La largeur du dessin d'une case, plus grande que sa hauteur : un monstre large (le démon de la Prairie, ailes
         * ouvertes et épée en flammes) se cale sur sa hauteur au lieu de rapetisser pour tenir en largeur (26/11/2026).
         */
        const val PICTURE_WIDE = 70f
        const val IDLE_KB = 32 * 1024
        /** La largeur la plus petite d'une colonne de l'onglet Stats, avant l'agrandissement de la tablette. */
        const val STAT_WIDTH = 220f
        /** Les minutes d'une journée, pour les durées de l'onglet Stats. */
        const val DAY = 24 * 60L
        /** Les onglets qui ne sont pas un monde : les trois étages bonus et les boss. */
        const val YARD = 100
        const val WOODS = 102
        const val CAMP = 103
        const val BOSSES = 101
        /** Les trois volets. */
        const val MONSTERS = 0
        const val ITEMS = 1
        const val STATS = 2
    }
}

/**
 * Les encadrés de l'onglet Stats en colonnes : autant qu'il en tient dans la largeur (chacune au moins [minWidth]),
 * et chaque encadré posé sous la colonne la plus courte. Les colonnes finissent à peu près à la même hauteur, sans
 * trou sous un encadré court (27/11/2026, sa demande : des tuiles qui s'adaptent à la place).
 */
@SuppressLint("ViewConstructor")
internal class RpgStatGrid(context: Context, private val minWidth: Int, private val gap: Int) : ViewGroup(context) {
    private var lefts = IntArray(0)
    private var tops = IntArray(0)

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = MeasureSpec.getSize(widthSpec)
        val columns = ((width + gap) / (minWidth + gap)).coerceIn(1, childCount.coerceAtLeast(1))
        val column = (width - gap * (columns - 1)) / columns
        val heights = IntArray(columns)
        lefts = IntArray(childCount); tops = IntArray(childCount)
        val childWidth = MeasureSpec.makeMeasureSpec(column, MeasureSpec.EXACTLY)
        val childHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.measure(childWidth, childHeight)
            var c = 0
            for (k in 1 until columns) if (heights[k] < heights[c]) c = k
            lefts[i] = c * (column + gap); tops[i] = heights[c]
            heights[c] += child.measuredHeight + gap
        }
        setMeasuredDimension(width, ((heights.maxOrNull() ?: 0) - gap).coerceAtLeast(0))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (i >= lefts.size) break
            child.layout(lefts[i], tops[i], lefts[i] + child.measuredWidth, tops[i] + child.measuredHeight)
        }
    }
}
