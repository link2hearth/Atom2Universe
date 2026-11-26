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
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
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
 * Le bestiaire, en deux volets. Les monstres : une case par dessin (une place qui tire un dessin parmi plusieurs à
 * chaque combat en a une pour chacun, comptée à part), un onglet par zone (les mondes ouverts, puis
 * le cimetière des zombies une fois le premier battu) et un dernier pour tous les boss, dont le chef des zombies
 * et le mimic ; chaque case montre le monstre, combien de fois il a
 * été battu et le palier suivant, et ce que ses paliers donnent contre lui.
 * Chaque monstre bouge au repos ; un monstre jamais battu reste une ombre immobile. Les objets : chaque monde a ses dessins de pièces ; pour le monde et
 * l'emplacement choisis, une collection par rareté (tous ces dessins, trouvés dans cette rareté), et l'album de
 * celle qu'on touche. Une collection terminée renforce pour toujours la pièce portée à cet emplacement.
 * Les compteurs suivent le combat qui continue derrière la fenêtre.
 */
internal class RpgBeastPage(private val ui: RpgUi, private val engine: RpgEngine) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_beasts)
    /** Les noms du style « Nouveaux dessins », pour les mondes qui y sont passés ([RpgArt.ghBeast]). */
    private val ghNames = ui.res.getStringArray(R.array.rpg_beasts_gh)
    /** Les noms des autres dessins des places qui en ont plusieurs ([RpgArt.altName]). */
    private val altNames = ui.res.getStringArray(R.array.rpg_beasts_alt)
    private val worlds = ui.res.getStringArray(R.array.rpg_worlds)
    private val slots = ui.res.getStringArray(R.array.rpg_slots)
    private val rarities = ui.res.getStringArray(R.array.rpg_rarities)
    private val damage = activity.getString(R.string.rpg_damage)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    /** Le volet montré : les monstres, ou les objets ; et, pour les objets, le monde, l'emplacement et la rareté choisis. */
    private var items = false
    /** La zone montrée dans le volet des monstres : un monde, le cimetière ([YARD]) ou les boss ([BOSSES]). */
    private var zone = engine.state.world
    private var world = engine.state.world
    private var slot = 0
    private var rarity = 0

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    /** Une case et ce qui y change pendant le combat. */
    private inner class Cell(val beast: Int, val drawing: Int) {
        val count = ui.label(12f, palette.secondary).apply { maxLines = 1 }
        val bonus = ui.label(13f, palette.accent, bold = true).apply { maxLines = 1 }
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
            bonus.text = if (tier == 0) "" else activity.getString(R.string.rpg_bonus_line,
                String.format(Locale.getDefault(), "%.0f", RpgRules.BEAST_STEP * tier), damage)
        }
    }

    private val cells = ArrayList<Cell>()
    private var shape = ""

    /** Ce qui change la forme de la page : le volet, les mondes ouverts et les monstres déjà rencontrés, ou les dessins trouvés. */
    private fun shapeKey(): String {
        val s = engine.state
        if (items) return "i$world.$slot.$rarity." + s.found[world][slot].joinToString(",") + RpgWorld.ALL.indices.count { s.unlocked(it) }
        return buildString {
            append(zone)
            for (w in RpgWorld.ALL.indices) append(if (s.unlocked(w)) '1' else '0')
            // Un dessin battu le reste : leur nombre suffit à dire qu'un nouveau est apparu.
            append('.').append(s.slain.count { it > 0 }).append('.').append(s.slainAlt.count { it > 0 })
        }
    }

    /** Les images d'un monstre au repos (une seule, son ombre, tant qu'il n'a jamais été battu) et leur cadence. */
    private class Idle(val frames: Array<Bitmap>, val fps: Float, val bytes: Int)

    /** Les images déjà faites, gardées tant qu'elles tiennent dans [IDLE_KB] : passer d'un onglet à l'autre ne redécode rien. */
    private val idles = object : LruCache<Int, Idle>(IDLE_KB) {
        override fun sizeOf(key: Int, value: Idle): Int = value.bytes / 1024 + 1
    }

    /**
     * Le dessin [drawing] du monstre [beast] au repos, rogné au plus juste sur toutes ses images à la fois (les
     * dessins des packs ont de grandes marges) ; tant qu'il n'a jamais été battu, sa première image en ombre.
     */
    private fun idle(beast: Int, drawing: Int, known: Boolean): Idle {
        val key = (beast * RpgRules.ALT_STRIDE + drawing) * 2 + if (known) 1 else 0
        idles.get(key)?.let { return it }
        val look = art.beastIdle(beast, drawing)
        val all = look.anim.frames
        val shown = if (known) all else arrayOf(all[0])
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
        val shade = palette.outline
        val frames = Array(shown.size) { i ->
            val f = shown[i]; val src = f.px
            val out = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                val sx = x0 + x; val sy = y0 + y
                if (sx < f.w && sy < f.h) {
                    val c = src[sy * f.w + sx]
                    out[y * w + x] = if (known || c ushr 24 == 0) c else shade
                }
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
        val known = engine.state.killsOf(beast, drawing) > 0
        val box = ui.row().apply {
            background = ui.surface(palette.raised, 12f, palette.outline)
            setPadding(px(6f), px(5f), px(8f), px(5f))
        }
        val look = idle(beast, drawing, known)
        box.addView(RpgIdleView(activity, look.frames, look.fps), LinearLayout.LayoutParams(px(PICTURE_WIDE), px(PICTURE)))
        val text = ui.column().apply { setPadding(px(8f), 0, 0, 0) }
        text.addView(ui.label(13f, if (known) palette.text else palette.tertiary, bold = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            this.text = if (known) name(beast, drawing) else activity.getString(R.string.rpg_unknown)
        })
        if (known) {
            val c = Cell(beast, drawing)
            val line = ui.row()
            line.addView(c.count, LinearLayout.LayoutParams(0, wrap, 1f))
            line.addView(c.bonus.apply { setPadding(px(8f), 0, 0, 0) })
            text.addView(line)
            text.addView(c.gauge, LinearLayout.LayoutParams(fill, px(3f)).apply { topMargin = px(3f) })
            c.bind()
            cells.add(c)
        }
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

    /** Toutes les cases du monstre [beast] : une par dessin (rang du monstre × 256 + dessin). */
    private fun entries(beast: Int): List<Long> = List(RpgRules.drawings(beast)) { (beast.toLong() shl 8) or it.toLong() }

    private fun yardSeen(): Boolean = (RpgWorld.ALL.size * RpgRules.WORLD_BEASTS until RpgRules.MIMIC).any { engine.state.slain[it] > 0 }

    /** La forêt des critters a été vue : un de ses monstres (ou leur chef) a été battu. */
    private fun woodsSeen(): Boolean = (RpgRules.CRITTER..RpgRules.CRITTER_CHIEF).any { engine.state.slain[it] > 0 }

    /** Le camp de la horde a été vu : un de ses monstres (ou leur chef) a été battu. */
    private fun campSeen(): Boolean = (RpgRules.HORDE..RpgRules.HORDE_CHIEF).any { engine.state.slain[it] > 0 }

    /** Les onglets des zones : les mondes ouverts, le cimetière s'il a été vu, les boss. Ils défilent de côté si la place manque. */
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
        for (w in RpgWorld.ALL.indices) if (s.unlocked(w)) tab(worlds[w], w)
        if (yardSeen()) tab(activity.getString(R.string.rpg_graveyard), YARD)
        if (woodsSeen()) tab(activity.getString(R.string.rpg_critter_woods), WOODS)
        if (campSeen()) tab(activity.getString(R.string.rpg_horde_camp), CAMP)
        tab(activity.getString(R.string.rpg_bosses), BOSSES)
        val strip = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(line) }
        list.addView(strip, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f); bottomMargin = px(2f) })
        // L'onglet choisi reste en vue quand la rangée défile.
        strip.post { chosen?.let { strip.scrollTo((it.left - px(40f)).coerceAtLeast(0), 0) } }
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
        val yard = RpgWorld.ALL.size * RpgRules.WORLD_BEASTS
        if (zone < RpgWorld.ALL.size && !s.unlocked(zone) || zone == YARD && !yardSeen() || zone == WOODS && !woodsSeen() || zone == CAMP && !campSeen()) zone = s.world
        zones()
        val beasts = ArrayList<Int>()
        when (zone) {
            // Tous les boss : les deux de chaque monde ouvert, le chef des zombies, le mimic.
            BOSSES -> {
                for (w in RpgWorld.ALL.indices) if (s.unlocked(w)) { beasts += w * RpgRules.WORLD_BEASTS + 4; beasts += w * RpgRules.WORLD_BEASTS + 5 }
                if (yardSeen()) beasts += RpgRules.MIMIC - 1
                if (woodsSeen()) beasts += RpgRules.CRITTER_CHIEF
                if (campSeen()) beasts += RpgRules.HORDE_CHIEF
                beasts += RpgRules.MIMIC
            }
            YARD -> for (k in yard until RpgRules.MIMIC - 1) beasts += k
            WOODS -> for (k in RpgRules.CRITTER until RpgRules.CRITTER_CHIEF) beasts += k
            CAMP -> for (k in RpgRules.HORDE until RpgRules.HORDE_CHIEF) beasts += k
            else -> {
                for (k in 0 until 4) beasts += zone * RpgRules.WORLD_BEASTS + k
                for (k in 0 until 2) beasts += RpgRules.EXTRA + zone * 2 + k
            }
        }
        grid(beasts.flatMap { entries(it) })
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

    private companion object {
        /** Le côté du dessin d'une case, et ce que les images des monstres au repos peuvent garder en mémoire (Ko). */
        const val PICTURE = 52f
        /**
         * La largeur du dessin d'une case, plus grande que sa hauteur : un monstre large (le démon de la Prairie, ailes
         * ouvertes et épée en flammes) se cale sur sa hauteur au lieu de rapetisser pour tenir en largeur (26/11/2026).
         */
        const val PICTURE_WIDE = 70f
        const val IDLE_KB = 32 * 1024
        /** Les deux onglets qui ne sont pas un monde. */
        const val YARD = 100
        const val WOODS = 102
        const val CAMP = 103
        const val BOSSES = 101
    }
}
