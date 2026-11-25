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
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.kit.KitDropdown

/**
 * Une tuile de la page des paysages : l'aperçu du décor, son nom dessous, sa case du roulement en haut à droite.
 * Le décor que montre la bande est cerclé de la couleur d'accent ; un décor pas encore gagné reste dans l'ombre,
 * sous un cadenas, sans nom ni case. Un toucher sur la case la coche ou la décoche ([onCheck]), ailleurs il montre
 * le décor tout de suite ([onPick]).
 */
@SuppressLint("ViewConstructor")
internal class RpgSkinTile(context: Context, private val ui: RpgUi, val key: String, private val name: String,
                           private val onPick: (String) -> Unit, private val onCheck: (String) -> Unit) : View(context) {
    private val palette = ui.palette
    private val pixel = Paint().apply { isFilterBitmap = false }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f * ui.big * resources.displayMetrics.scaledDensity }
    private val clip = Path()
    private val box = RectF()
    private val src = Rect()
    private val dst = Rect()
    private var thumb: Bitmap? = null
    private var asked = false

    var owned = false
    var current = false
        set(v) { if (field != v) { field = v; invalidate() } }
    var checked = false
        set(v) { if (field != v) { field = v; invalidate() } }
    /** Le décor de base du monde où l'on est : la clé de son aperçu ([RpgSkinThumbs]). */
    var thumbKey = key
        set(v) { if (field != v) { field = v; thumb = null; asked = false; invalidate() } }

    private fun px(v: Float) = ui.px(v).toFloat()
    private val nameBar get() = px(26f)

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = getDefaultSize(suggestedMinimumWidth, widthSpec)
        setMeasuredDimension(w, (w * RpgSkinThumbs.H / RpgSkinThumbs.W + nameBar).toInt())
    }

    /** La case du roulement : un carré en haut à droite de l'aperçu (le doigt a un peu plus de place autour). */
    private fun checkBox(out: RectF) {
        val s = px(22f); val m = px(6f)
        out.set(width - m - s, m, width - m, m + s)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val r = px(10f)
        val picH = h - nameBar
        clip.reset(); box.set(0f, 0f, w, h); clip.addRoundRect(box, r, r, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)
        // Le fond du nom : surligné pour le décor de la bande.
        fillPaint.color = if (current) palette.cellHighlight else palette.raised
        canvas.drawRect(0f, picH, w, h, fillPaint)
        val b = thumb ?: if (asked) null else RpgSkinThumbs.of(context).get(thumbKey) { made -> if (made !== thumb) { thumb = made; invalidate() } }.also { asked = true; thumb = it }
        if (b != null) {
            src.set(0, 0, b.width, b.height); dst.set(0, 0, width, picH.toInt())
            canvas.drawBitmap(b, src, dst, pixel)
        } else {
            // Pas encore peint : un fond sombre qui attend son tour.
            fillPaint.color = 0xFF1C1A24.toInt()
            canvas.drawRect(0f, 0f, w, picH, fillPaint)
        }
        if (!owned) {
            // Pas encore gagné : l'aperçu s'assombrit sous un cadenas.
            fillPaint.color = 0xB0000000.toInt()
            canvas.drawRect(0f, 0f, w, picH, fillPaint)
            val lock = ui.bitmap(ui.art.sprite("lock", 2))
            val lk = (picH * .4f / lock.height).toInt().coerceAtLeast(1)
            val lx = ((w - lock.width * lk) / 2).toInt(); val ly = ((picH - lock.height * lk) / 2).toInt()
            src.set(0, 0, lock.width, lock.height); dst.set(lx, ly, lx + lock.width * lk, ly + lock.height * lk)
            canvas.drawBitmap(lock, src, dst, pixel)
        }
        // Le nom (un décor pas encore gagné garde son mystère).
        text.color = if (!owned) palette.secondary else if (current) palette.ink else palette.text
        text.typeface = if (current) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        val label = if (owned) name else context.getString(R.string.rpg_skin_hidden)
        val shown = TextUtils.ellipsize(label, text, w - px(16f), TextUtils.TruncateAt.END).toString()
        val ty = picH + nameBar / 2 - (text.descent() + text.ascent()) / 2
        canvas.drawText(shown, px(8f), ty, text)
        canvas.restore()
        // Le cadre : épais et de la couleur d'accent pour le décor de la bande.
        line.color = if (current) palette.accent else palette.outline
        line.strokeWidth = if (current) px(3f) else px(1f)
        val inset = line.strokeWidth / 2
        box.set(inset, inset, w - inset, h - inset)
        canvas.drawRoundRect(box, r, r, line)
        if (owned) drawCheck(canvas)
    }

    private fun drawCheck(canvas: Canvas) {
        checkBox(box)
        val r = px(5f)
        fillPaint.color = if (checked) palette.accent else 0x99000000.toInt()
        canvas.drawRoundRect(box, r, r, fillPaint)
        line.color = if (checked) palette.accent else 0xFFFFFFFF.toInt()
        line.strokeWidth = px(1.5f)
        canvas.drawRoundRect(box, r, r, line)
        if (!checked) return
        line.color = palette.onAccent; line.strokeWidth = px(2.5f)
        val s = box.width()
        canvas.drawLine(box.left + s * .24f, box.top + s * .52f, box.left + s * .43f, box.top + s * .71f, line)
        canvas.drawLine(box.left + s * .43f, box.top + s * .71f, box.left + s * .78f, box.top + s * .3f, line)
    }

    private var downX = 0f
    private var downY = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; isPressed = true; return true }
            MotionEvent.ACTION_CANCEL -> isPressed = false
            MotionEvent.ACTION_UP -> {
                isPressed = false
                if (!owned) return true
                checkBox(box)
                val reach = px(8f)
                if (downX >= box.left - reach && downY <= box.bottom + reach) onCheck(key) else onPick(key)
                return true
            }
        }
        return super.onTouchEvent(e)
    }
}

/**
 * Les paysages : tous les décors de la bande en tuiles, rangés par monde (le thème de chaque décor). En tête, le décor
 * du monde où l'on se bat. Toucher une tuile montre ce décor tout de suite ; sa case le met dans le roulement (la
 * bande passe d'un décor coché au suivant après [RpgRules.SKIN_TURN] secondes). En haut : combien de décors sont
 * gagnés, les boules à paysage à secouer ([openLair] ouvre l'antre), un bouton pour tout cocher ou tout décocher, et
 * un filtre (tous, gagnés, au roulement, ou un monde).
 */
internal class RpgSkinPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                           private val openLair: () -> Unit,
                           /** Faux sous les tuiles des mondes ([RpgMapPage]) : le décor du monde se coche sur sa tuile, pas ici. */
                           private val worldTile: Boolean = true) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_skins)
    private val worlds = ui.res.getStringArray(R.array.rpg_worlds)
    /** Les paysages ; la page des mondes ([RpgMapPage]) les pose sous les tuiles des mondes. */
    val list = ui.column()
    override val view by lazy { ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false } }
    private val tiles = ArrayList<RpgSkinTile>()
    /** Le filtre : [ALL] tous (les gagnés : les autres sont cachés), [TURNS] au roulement, [WORLD] le monde [filterWorld]. */
    private var filter = ALL
    private var filterWorld = 0
    private var shape = ""

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    /** Ce qui change la page elle-même (les tuiles à montrer) ; le reste ne fait que repeindre les tuiles. */
    private fun shapeOf(): String = "${engine.state.skins.size}|${engine.state.globes}|$filter|$filterWorld|${engine.state.world}|" +
        if (filter == TURNS) engine.state.skinTurns.joinToString(",") else ""

    private fun pick(key: String) {
        if (!engine.showSkin(key)) return
        onChanged()
        mark()
    }

    private fun check(key: String) {
        engine.setSkinTurn(key, key !in engine.state.skinTurns)
        onChanged()
        if (filter == TURNS) refresh() else mark()
    }

    /** La bande, le roulement : chaque tuile suit sans être refaite. */
    fun mark() {
        val s = engine.state
        for (t in tiles) { t.current = t.key == s.skinNow; t.checked = t.key in s.skinTurns }
        allButton?.text = activity.getString(if (allChecked()) R.string.rpg_skin_none else R.string.rpg_skin_all)
    }

    private fun owned(key: String) = key == RpgRules.SKIN_WORLD || key in engine.state.skins
    private fun allChecked() = (listOf(RpgRules.SKIN_WORLD) + engine.state.skins).all { it in engine.state.skinTurns }

    private var allButton: android.widget.TextView? = null

    private fun tile(key: String, name: String): RpgSkinTile = RpgSkinTile(activity, ui, key, name, ::pick, ::check).also {
        it.owned = owned(key)
        if (key == RpgRules.SKIN_WORLD) it.thumbKey = RpgSkinThumbs.world(engine.state.world)
        it.contentDescription = if (it.owned) name else activity.getString(R.string.rpg_skin_hidden)
        tiles += it
    }

    /** Des tuiles, deux par rangée. */
    private fun grid(items: List<Pair<String, String>>) {
        var line: LinearLayout? = null
        for ((i, item) in items.withIndex()) {
            if (i % PER_ROW == 0) line = ui.row().apply { isBaselineAligned = false }.also {
                list.addView(it, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
            }
            line!!.addView(tile(item.first, item.second), LinearLayout.LayoutParams(0, wrap, 1f).apply { if (i % PER_ROW > 0) leftMargin = px(6f) })
        }
        // Une rangée incomplète garde des tuiles de la même largeur.
        val rest = items.size % PER_ROW
        if (rest > 0) for (k in rest until PER_ROW) line!!.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f).apply { leftMargin = px(6f) })
    }

    /** Le titre d'un monde : son œuf, son nom, combien de ses décors sont gagnés. */
    private fun section(world: Int, got: Int, all: Int) {
        val row = ui.row().apply { setPadding(0, px(12f), 0, 0) }
        row.addView(RpgPixelView(activity, art.zoneIcon(world)), LinearLayout.LayoutParams(px(20f), px(20f)))
        row.addView(ui.label(14f, palette.text, bold = true).apply { text = worlds[world]; setPadding(px(6f), 0, px(8f), 0) })
        row.addView(ui.label(12f, palette.secondary).apply { text = activity.getString(R.string.rpg_bag_count, got, all) })
        list.addView(row)
    }

    override fun refresh() {
        list.removeAllViews(); tiles.clear()
        val s = engine.state
        shape = shapeOf()
        // En haut : les décors gagnés, les boules à secouer, tout cocher, le filtre.
        val top = ui.row()
        top.addView(ui.label(13f, palette.secondary).apply {
            text = activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_skins_won),
                activity.getString(R.string.rpg_bag_count, s.skins.size, RpgSkins.KEYS.size))
            maxLines = 1
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        if (s.globes > 0) {
            // Une boule à secouer : un toucher ouvre l'antre, où elle se secoue.
            val globe = ui.row(Gravity.CENTER).apply {
                background = ui.surface(palette.cellHighlight, 16f, palette.accent)
                setPadding(px(8f), px(2f), px(10f), px(2f))
                contentDescription = activity.getString(R.string.rpg_globe_shake)
                setOnClickListener { openLair() }
            }
            globe.addView(RpgPixelView(activity, art.globe().frames[0]), LinearLayout.LayoutParams(px(22f), px(24f)))
            globe.addView(ui.label(13f, palette.text, bold = true).apply { text = activity.getString(R.string.rpg_rune_count, s.globes); setPadding(px(3f), 0, 0, 0) })
            top.addView(globe, LinearLayout.LayoutParams(wrap, wrap).apply { leftMargin = px(6f) })
        }
        allButton = ui.button(activity.getString(R.string.rpg_skin_all), size = 12f, pad = 11f) {
            val on = !allChecked()
            for (key in listOf(RpgRules.SKIN_WORLD) + s.skins) engine.setSkinTurn(key, on)
            onChanged()
            if (filter == TURNS) refresh() else mark()
        }
        ui.add(top, allButton!!, 6f)
        // Les décors pas encore gagnés sont cachés (sa demande, 25/11/2026) : le filtre ne propose que les mondes qui en
        // ont au moins un de gagné.
        val homes = RpgWorld.ALL.indices.filter { w -> RpgSkins.KEYS.indices.any { RpgSkins.HOME[it] == w && RpgSkins.KEYS[it] in s.skins } }
        if (filter == WORLD && filterWorld !in homes) filter = ALL
        val filters = listOf(activity.getString(R.string.rpg_select_all), activity.getString(R.string.rpg_skin_turns)) + homes.map { worlds[it] }
        top.addView(KitDropdown.create(activity, palette, filters, { if (filter == WORLD) WORLD + homes.indexOf(filterWorld) else filter }) {
            val next = if (it >= WORLD) WORLD else it
            val world = if (it >= WORLD) homes[it - WORLD] else filterWorld
            if (next != filter || world != filterWorld) { filter = next; filterWorld = world; refresh() }
        }, LinearLayout.LayoutParams(wrap, wrap).apply { leftMargin = px(6f) })
        list.addView(top)

        fun shown(key: String) = owned(key) && (filter != TURNS || key in s.skinTurns)
        // En tête, le décor du monde où l'on se bat (sauf si l'on ne regarde qu'un autre monde).
        if (worldTile && filter != WORLD && shown(RpgRules.SKIN_WORLD)) grid(listOf(RpgRules.SKIN_WORLD to activity.getString(R.string.rpg_skin_world, worlds[s.world])))
        for (world in RpgWorld.ALL.indices) {
            if (filter == WORLD && world != filterWorld) continue
            val all = RpgSkins.KEYS.indices.filter { RpgSkins.HOME[it] == world }
            val items = all.filter { shown(RpgSkins.KEYS[it]) }.map { RpgSkins.KEYS[it] to names.getOrElse(it) { RpgSkins.KEYS[it] } }
            if (items.isEmpty()) continue
            section(world, all.count { RpgSkins.KEYS[it] in s.skins }, all.size)
            grid(items)
        }
        mark()
    }

    override fun tick() {
        if (shapeOf() != shape) { refresh(); return }
        mark()
    }

    private companion object {
        const val PER_ROW = 2
        const val ALL = 0
        const val TURNS = 1
        const val WORLD = 2
    }
}
