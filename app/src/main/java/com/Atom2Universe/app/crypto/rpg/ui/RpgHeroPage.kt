package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.LinearLayout
import com.Atom2Universe.app.util.ImmersivePopupWindow as PopupWindow
import android.widget.TableLayout
import android.widget.TableRow
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgAffix
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgPalPerk
import com.Atom2Universe.app.crypto.rpg.engine.RpgPalRole
import com.Atom2Universe.app.crypto.rpg.engine.RpgPals
import com.Atom2Universe.app.crypto.rpg.engine.RpgPower
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSet
import com.Atom2Universe.app.crypto.rpg.engine.RpgSets
import com.Atom2Universe.app.crypto.rpg.engine.RpgSpell
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgStat
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.roguelike.LexiconText
import java.util.Locale

/** Une case du sac ou de l'équipement : la pièce dans un cadre à la couleur de sa rareté. */
@SuppressLint("ViewConstructor")
internal class RpgTile(context: Context, private val ui: RpgUi) : View(context) {
    private val palette = ui.palette
    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixel = Paint().apply { isFilterBitmap = false }
    private val box = RectF()
    private val ringBox = RectF()
    private val src = Rect()
    private val dst = Rect()
    private val tick = Path()
    private val star = Path()
    private var bitmap: Bitmap? = null
    private var item: RpgItem? = null
    private var better = false
    private var chosen = false
    private var picked = false
    private var favorite = false
    /** Faux : pas de niveau dans le coin (les cases des emplacements du bestiaire). */
    var showLevel = true

    /**
     * [chosen] : la case ouverte (liseré blanc) ; [picked] : cochée pendant une sélection de plusieurs pièces (liseré et coche) ;
     * [favorite] : l'étoile du coin.
     */
    fun bind(item: RpgItem?, better: Boolean, chosen: Boolean, picked: Boolean = false, favorite: Boolean = false) {
        bitmap = item?.let { ui.bitmap(ui.art.icon(it)) }
        this.item = item; this.better = better; this.chosen = chosen; this.picked = picked; this.favorite = favorite
        isSelected = chosen || picked
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        // La case est un peu en retrait de sa place (la grille reste alignée) : le liseré blanc de la sélection se
        // dessine dans ce retrait, autour du cadre de rareté, qui garde sa couleur.
        val inset = 3.5f * dp
        box.set(inset, inset, width - inset, height - inset)
        val radius = AppearanceStyle.corner(context, 10f)
        val lit = chosen || picked
        paint.style = Paint.Style.FILL
        paint.color = palette.raised
        canvas.drawRoundRect(box, radius, radius, paint)
        val it = item
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * dp
        paint.color = if (it == null) palette.outline else RpgArt.rarityColor(it.rarity.ordinal)
        canvas.drawRoundRect(box, radius, radius, paint)
        if (lit) {
            val ring = 2.25f * dp
            ringBox.set(box.left - ring, box.top - ring, box.right + ring, box.bottom + ring)
            paint.strokeWidth = 1.5f * dp
            paint.color = Color.WHITE
            canvas.drawRoundRect(ringBox, radius + ring, radius + ring, paint)
        }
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
            // La coche de la sélection, dans le coin.
            val r = width * .13f; val cx = width - r - 5f * dp; val cy = r + 5f * dp
            paint.color = palette.accent
            canvas.drawCircle(cx, cy, r, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = r * .32f; paint.color = palette.onAccent
            tick.rewind(); tick.moveTo(cx - r * .5f, cy); tick.lineTo(cx - r * .12f, cy + r * .4f); tick.lineTo(cx + r * .5f, cy - r * .35f)
            canvas.drawPath(tick, paint)
            paint.style = Paint.Style.FILL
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
        if (showLevel) canvas.drawText(it.level.toString(), 6f * dp, height - 6f * dp, paint)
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
 * refonte). Toucher une pièce du sac ouvre sa fiche au-dessus des emplacements : celle du héros et la pièce du sac côte à côte.
 * « Démonter… » (ou un appui long) passe en sélection : on coche des pièces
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
    /** Les affixes qui ne sont pas une stat du héros : touchers (pour cent, points, cadence), minerai, pouvoir. */
    private val affixExtra = res.getStringArray(R.array.rpg_affix_extra)
    /** Les noms courts des chiffres en face du portrait (Atq, PV…), dans l'ordre de [figures] : la place y manque. */
    private val figureNames = res.getStringArray(R.array.rpg_figures_short)
    /** Le nom de chaque dessin, emplacement par emplacement, dans l'ordre des dessins (voir [RpgArt.designIndex]). */
    private val names = arrayOf(res.getStringArray(R.array.rpg_item_names_0), res.getStringArray(R.array.rpg_item_names_1),
        res.getStringArray(R.array.rpg_item_names_2), res.getStringArray(R.array.rpg_item_names_3), res.getStringArray(R.array.rpg_item_names_4),
        res.getStringArray(R.array.rpg_item_names_5), res.getStringArray(R.array.rpg_item_names_6), res.getStringArray(R.array.rpg_item_names_7))
    private val powerTexts = res.getStringArray(R.array.rpg_powers)
    /** Le nom de chaque set, dans l'ordre de [RpgSets.ALL]. */
    private val setNames = res.getStringArray(R.array.rpg_set_names)

    private val innerWidth = inner
    private val columns = (inner / ui.px(58f)).coerceIn(4, 8)
    private val tileSize = inner / columns
    /** Le héros montré : le toucher ouvre le coiffeur ([RpgHairPicker]), où il choisit aussi son habit. */
    private val portrait = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_hairdresser)
        setOnClickListener { RpgHairPicker(ui, engine) { changed() }.show(engine.state.sex) }
    }
    /** Montrer ou cacher le casque porté. L'icône du casque, pâle quand il est caché. */
    private val helmToggle = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_show_helmet)
        setOnClickListener {
            val who = engine.state.sex
            engine.state.helmShown[who] = !engine.state.helmShown[who]
            changed()
        }
    }
    /**
     * Pour elle, en bas, près des pieds : son bas tourne entre jupe longue, cuissardes (ses bottes en pantalon, s'il y a
     * des bottes) et jupe courte. L'icône montre ce qu'elle porte : la jupe, ou les bottes.
     */
    private val bootsToggle = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_show_boots)
        setOnClickListener {
            val s = engine.state
            s.legs = (s.legs + 1) % 3
            if (s.legs == 1 && s.equippedIn(RpgSlot.BOOTS) == null) s.legs = 2
            changed()
        }
    }
    /** En bas à gauche, pour l'un et l'autre : montrer ou cacher la cape de l'armure. La cape à sa couleur, pâle quand elle est cachée. */
    private val capeToggle = RpgPixelView(activity, null).apply {
        contentDescription = activity.getString(R.string.rpg_show_cape)
        setOnClickListener {
            val who = engine.state.sex
            engine.state.capeShown[who] = !engine.state.capeShown[who]
            changed()
        }
    }
    private val statsBox = GridLayout(activity).apply { columnCount = if (ui.wide) 4 else 2 }
    private val resources = ui.flow()
    private val slotsBox = ui.column()
    private val bagCount = ui.label(13f, palette.secondary).apply { maxLines = 1 }
    /** La place du bouton qui choisit un set (sac trié par set) ; la liste qu'il montre ; le set gardé (-1 : tous). */
    private val setPick = android.widget.FrameLayout(activity)
    private var setPickKey: List<Pair<Int, Int?>> = emptyList()
    /** Le démontage automatique : son bouton se refait quand un choix se débloque ([RpgEngine.dismantleChoices]). */
    private val autoBox = android.widget.FrameLayout(activity)
    private var autoCount = 0
    /** Le bouton « Cocher » de la sélection : il se refait quand la rareté la plus basse portée change ([refreshTick]). */
    private val tickBox = android.widget.FrameLayout(activity)
    private var tickCount = -1
    private var setChosen = -1
    private val best = ui.button(activity.getString(R.string.rpg_equip_best), main = true) {
        if (engine.equipBest() > 0) { selected = null; justWorn = null; changed() }
    }
    private val header = ui.column()
    private val list = RecyclerView(activity)
    private val pickedCount = ui.label(14f, palette.text, bold = true)
    private val selectionBar = ui.row()
    /** Les actions du sac, sous la liste ; la barre de la sélection les remplace pendant une sélection. */
    private val bagBar = ui.column()
    /** La place de la fiche ouverte, dans l'en-tête entre le héros et ses emplacements. */
    private val cardBox = ui.column()
    override val view: LinearLayout = ui.column()

    /** L'emplacement touché : le sac ne montre que ses pièces. */
    private var focus: RpgSlot? = null
    /** La pièce qu'on vient d'équiper depuis la comparaison : sa fiche reste ouverte, sans comparaison, tant qu'on n'ouvre rien d'autre. */
    private var justWorn: RpgItem? = null
    /** La pièce du sac ouverte. */
    private var selected: RpgItem? = null
    /** Sélection de plusieurs pièces en cours, et les pièces cochées. */
    private var picking = false
    private val picked = LinkedHashSet<RpgItem>()
    /** Les pièces du sac affichées, dans l'ordre. */
    private var shownItems: List<RpgItem> = emptyList()
    private var card: View? = null
    /** La pièce dont la fiche est ouverte : quand elle change, la page monte la fiche en haut ou revient tout en haut. */
    private var cardItem: RpgItem? = null
    private var shownLook: RpgArt.HeroLook? = null
    private var shownWho = -1
    /** Les images du portrait animé (repos, puis charme), recadrées ensemble ; null : un portrait fixe. */
    private var still: List<Array<PxSprite>>? = null
    private var stillStart = 0L
    private var charmStart = -1L
    private var nextCharm = 0L
    /** Le charme qui se joue (son rang dans [still]), tiré au sort à chaque fois. */
    private var charmAt = 1
    private val stillRandom = java.util.Random()
    /** La colonne de boutons à gauche du portrait, et la colonne des stats en face. */
    private lateinit var toggles: LinearLayout
    private lateinit var side: LinearLayout
    /** Les animations de [still] (avant recadrage : le bord de la lame y est repéré), et où sont ses pieds dans le portrait. */
    private var stillAnims: List<PxAnim> = emptyList()
    private val stillFoot = IntArray(2)
    /** Les étincelles de son épée dans le portrait ([RpgBladeSparks]), la toile où elles se posent sur lui, et la dernière image. */
    private val stillSparks = RpgBladeSparks()
    private var sparkCanvas: PxScreen? = null
    private var sparkTick = 0L
    /** Le temps jusqu'au prochain charme, au hasard autour d'une minute. */
    private fun charmGap(): Long = ((CHARM_MIN + stillRandom.nextFloat() * (CHARM_MAX - CHARM_MIN)) * 1e9f).toLong()
    /** Une image du portrait animé : le repos en boucle, le charme joué une fois quand son heure vient. */
    private val stillTick = object : Runnable {
        override fun run() {
            val frames = still ?: return
            if (!portrait.isAttachedToWindow) return
            val now = System.nanoTime()
            if (charmStart < 0 && now >= nextCharm && frames.size > 1) { charmStart = now; charmAt = 1 + stillRandom.nextInt(frames.size - 1) }
            var a = 0; var i: Int
            if (charmStart >= 0) {
                val k = ((now - charmStart) / 1e9f * CHARM_FPS).toInt()
                if (k < frames[charmAt].size) { a = charmAt; i = k } else { charmStart = -1L; nextCharm = now + charmGap(); i = 0 }
            } else i = ((now - stillStart) / 1e9f * IDLE_FPS).toInt() % frames[0].size
            val sprite = frames[a][i]
            val look = shownLook
            val ramp = look?.sparkRamp
            if (look == null || ramp == null) {
                if (sprite !== portrait.sprite) portrait.sprite = sprite
                portrait.postDelayed(this, 1000L / 12)
                return
            }
            // Ses étincelles : le portrait est refait à chaque image, lui puis elles par-dessus.
            val dt = if (sparkTick == 0L) 0f else (now - sparkTick) / 1e9f
            sparkTick = now
            stillSparks.step(dt, look.sparkLevel, look.dots(stillAnims[a].frames[i]), stillFoot[0].toFloat(), stillFoot[1].toFloat(), look.grain, false, false)
            val c = sparkCanvas?.takeIf { it.w == sprite.w && it.h == sprite.h } ?: PxScreen(sprite.w, sprite.h, sprite.h).also { sparkCanvas = it }
            System.arraycopy(sprite.px, 0, c.buf, 0, sprite.w * sprite.h)
            stillSparks.draw(c, ramp)
            portrait.sprite = PxSprite(c.w, c.h, c.buf.copyOf(c.w * c.h))
            portrait.postDelayed(this, 1000L / SPARK_FPS)
        }
    }

    init {
        // Hors de l'écran (un autre onglet), l'animation s'arrête ([stillTick]) : elle repart quand le portrait revient.
        portrait.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                portrait.removeCallbacks(stillTick)
                if (still != null) { sparkTick = 0L; portrait.post(stillTick) }
            }
            override fun onViewDetachedFromWindow(v: View) { portrait.removeCallbacks(stillTick) }
        })
    }
    private var pendingPulse = 0f
    private var pendingShake = false

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    private class Holder(view: View) : RecyclerView.ViewHolder(view)

    /** La liste : l'en-tête (héros, fiche ouverte, emplacements, outils du sac), puis les cases. */
    private val adapter = object : RecyclerView.Adapter<Holder>() {
        // Des identifiants stables : un butin qui tombe refait le sac sans arracher l'en-tête (ses listes déroulantes
        // ouvertes restent ouvertes, un toucher en cours n'est pas perdu).
        init { setHasStableIds(true) }
        override fun getItemId(position: Int): Long = if (position == 0) HEADER_ID else shownItems[position - 1].id
        override fun getItemCount() = 1 + shownItems.size
        override fun getItemViewType(position: Int) = if (position == 0) HEADER else TILE
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = when (viewType) {
            HEADER -> Holder(header.also { (it.parent as? ViewGroup)?.removeView(it) })
            else -> Holder(RpgTile(activity, ui).apply { layoutParams = RecyclerView.LayoutParams(fill, tileSize) })
        }
        override fun onBindViewHolder(holder: Holder, position: Int) {
            if (holder.itemViewType == TILE) bindTile(holder.itemView as RpgTile, shownItems[position - 1])
        }
    }

    init {
        val top = ui.row(Gravity.TOP).apply { setPadding(0, 0, 0, px(4f)) }
        // À gauche, une colonne de boutons (casque, cape, bottes ; lui ou elle se choisit chez le coiffeur) ; puis le
        // héros sur toute la hauteur de sa case, recadré sur lui ([trim]) ; puis ses stats, centrées en face.
        toggles = ui.column().apply { gravity = Gravity.CENTER_HORIZONTAL }
        for ((k, toggle) in arrayOf(helmToggle, capeToggle, bootsToggle).withIndex())
            toggles.addView(toggle, LinearLayout.LayoutParams(px(TOOL - 6f), px(TOOL - 6f)).apply { if (k > 0) topMargin = px(6f) })
        top.addView(toggles, LinearLayout.LayoutParams(wrap, wrap))
        top.addView(portrait, LinearLayout.LayoutParams(px(PORTRAIT * .6f), px(PORTRAIT)).apply { leftMargin = px(6f) })
        side = ui.column().apply { setPadding(px(14f), 0, 0, 0); gravity = Gravity.CENTER_VERTICAL; minimumHeight = px(PORTRAIT) }
        side.addView(statsBox)
        top.addView(side, LinearLayout.LayoutParams(0, wrap, 1f))
        header.addView(top)
        header.addView(resources, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
        // La fiche ouverte (pièce du sac ou pièce portée) se pose ici, entre le héros et ses emplacements.
        header.addView(cardBox, LinearLayout.LayoutParams(fill, wrap))
        header.addView(slotsBox, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })

        // Le sac : son contenu et le tri. Ses actions (démonter en masse, équiper le mieux, démontage automatique)
        // sont en bas de la page, sous la liste.
        val sort = KitDropdown.create(activity, palette, res.getStringArray(R.array.rpg_sorts).toList(), { prefs.getInt(KEY_SORT, 0) },
            size = DROP_TEXT * ui.big, arrow = true) {
            prefs.edit().putInt(KEY_SORT, it).apply(); refresh()
        }.apply { contentDescription = activity.getString(R.string.rpg_sort_desc) }
        autoPick()
        val tools = ui.row().apply { setPadding(0, px(10f), 0, px(6f)) }
        tools.addView(RpgPixelView(activity, art.ui("bag")), LinearLayout.LayoutParams(px(22f), px(22f)))
        tools.addView(bagCount.apply { setPadding(px(6f), 0, px(8f), 0) }, LinearLayout.LayoutParams(0, wrap, 1f))
        // Trié par set : un second bouton choisit un set précis (ou tous), devant celui du tri.
        tools.addView(setPick, LinearLayout.LayoutParams(wrap, wrap).apply { rightMargin = px(6f) })
        tools.addView(sort)
        header.addView(tools)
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
        // Une marge du bas (vide) laisse monter la fiche ouverte tout en haut même quand le sac est presque vide.
        list.clipToPadding = false
        view.addView(list, LinearLayout.LayoutParams(fill, 0, 1f))

        // Les actions du sac, en bas de la page sous la liste : sur une rangée si la place le permet, sinon sur deux.
        val actions = ui.row()
        actions.addView(ui.button(activity.getString(R.string.rpg_dismantle_many)) { picking = true; selected = null; justWorn = null; refresh() })
        ui.add(actions, best)
        actions.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f))
        bagBar.addView(actions)
        if (ui.wide) actions.addView(autoBox)
        else bagBar.addView(ui.row(Gravity.END).apply { setPadding(0, px(6f), 0, 0); addView(autoBox) })
        view.addView(bagBar, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })

        // La barre de la sélection, sous le sac : elle n'apparaît que pendant une sélection.
        selectionBar.background = ui.surface(palette.raised, 16f, palette.accent, 2f)
        selectionBar.setPadding(px(12f), px(8f), px(8f), px(8f))
        selectionBar.addView(pickedCount, LinearLayout.LayoutParams(0, wrap, 1f))
        ui.add(selectionBar, tickBox)
        ui.add(selectionBar, ui.button(activity.getString(android.R.string.cancel)) { leaveSelection(); refresh() })
        ui.add(selectionBar, ui.button(activity.getString(R.string.rpg_dismantle), main = true) {
            engine.dismantleAll(picked)
            leaveSelection(); changed()
        })
        view.addView(selectionBar, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })
    }

    private fun leaveSelection() { picking = false; picked.clear() }

    /**
     * « Cocher » déroule les raretés que le héros porte au moins à chaque emplacement (02/12, sa demande : de l'Usé et
     * du Commun sur lui, il propose l'Usé ; un cran sous le démontage automatique ; plus de « Tout »). Le choix s'ajoute
     * aux pièces déjà cochées, sans jamais prendre une pièce meilleure que celle portée ; le bouton revient sur son nom.
     * Sans rareté à proposer (un emplacement vide), le bouton disparaît.
     */
    private fun refreshTick() {
        val count = 1 + (engine.worstWorn() + 1).coerceAtMost(rarities.size)
        if (count == tickCount) return
        tickCount = count
        tickBox.removeAllViews()
        if (count < 2) return
        val labels = (listOf(activity.getString(R.string.rpg_tick)) + rarities).take(count)
        lateinit var tick: android.widget.Spinner
        tick = KitDropdown.create(activity, palette, labels, { 0 }, size = DROP_TEXT * ui.big, arrow = true) { choice ->
            for (item in shownItems) if (item.rarity.ordinal == choice - 1 && !item.favorite && !engine.isBetter(item)) picked.add(item)
            tick.setSelection(0, false)
            refresh()
        }
        tickBox.addView(tick)
    }

    override fun back(): Boolean {
        if (picking) { leaveSelection(); refresh(); return true }
        if (selected != null) { selected = null; refresh(); return true }
        if (justWorn != null) { justWorn = null; refresh(); return true }
        if (focus != null) { focus = null; refresh(); return true }
        return false
    }

    // ── Contenu ───────────────────────────────────────────────────────────────────────────────

    /** Chaque dessin a son nom, unique dans tout le jeu. */
    private fun itemName(item: RpgItem): String = names[item.slot.ordinal].getOrElse(art.designIndex(item)) { slots[item.slot.ordinal] }

    private fun decimal(v: Double, digits: Int = 1): String = String.format(Locale.getDefault(), "%.${digits}f", v)
    /** Un petit chiffre garde une décimale : entre deux pièces l'écart est souvent de quelques dixièmes. */
    private fun fine(v: Double): String = if (v < 100.0) decimal(v) else format.short(v)
    private fun percent(fraction: Double): String = activity.getString(R.string.rpg_percent, decimal(fraction * 100.0))
    /** La couleur d'une rareté, assez contrastée pour un texte sur les cadres de la page. */
    private fun rarityInk(item: RpgItem) = KitPalette.ensureContrast(RpgArt.rarityColor(item.rarity.ordinal), palette.raised, 4.5)

    /**
     * Les chiffres de la fiche, dans l'ordre où la page les montre : la note de l'équipement (la somme de celles des
     * pièces portées), puis les stats du héros et ses touchers (dégâts d'un toucher, touchers par seconde).
     */
    private fun figures(own: com.Atom2Universe.app.crypto.rpg.engine.RpgStats) =
        doubleArrayOf(engine.gearNote(), own.attack, own.hp, own.defense, own.speed, own.crit, own.critDamage, own.lifesteal, own.find, own.gold,
            engine.tapHit(), own.tapRate)
    private fun figureName(i: Int) = figureNames[i]
    /** Le nom d'un affixe : celui de sa stat, ou le sien (touchers). */
    private fun affixName(kind: RpgAffix): String = kind.stat?.let { statNames[it.ordinal] } ?: affixExtra[kind.ordinal - RpgAffix.TAP.ordinal]
    /** La valeur d'un affixe telle qu'elle s'affiche : « 12,5 » en points, « 2,5 % » en pourcentage, « 0,8 /s » en cadence. */
    private fun affixValue(kind: RpgAffix, v: Double): String = when {
        kind == RpgAffix.TAP_RATE -> activity.getString(R.string.rpg_rate, decimal(v))
        kind.flat -> fine(v)
        else -> percent(v / 100.0)
    }
    /** Le nombre seul d'un affixe, signé : « +12,5 » ou « +2,5 » ; son unité va dans sa colonne ([affixUnit]). */
    private fun affixAmount(kind: RpgAffix, v: Double): String =
        activity.getString(R.string.rpg_points_line, if (kind.flat) fine(v) else decimal(v), "").trim()
    /** L'unité d'un affixe : « % », « /s » pour la cadence des touchers, ou un tiret pour un affixe en points. */
    private fun affixUnit(kind: RpgAffix): String = when {
        kind == RpgAffix.TAP_RATE -> activity.getString(R.string.rpg_rate, "").trim()
        kind.flat -> activity.getString(R.string.rpg_points_unit)
        else -> activity.getString(R.string.rpg_percent, "").trim()
    }
    private fun figureText(i: Int, v: Double) = when {
        i == 0 -> format.short(v); i == 3 || i == 10 -> fine(v); i <= 2 -> format.short(v); i == 4 -> decimal(v, 2)
        i == 11 -> activity.getString(R.string.rpg_rate, decimal(v))
        else -> percent(v)
    }
    /** La note d'une pièce telle que la fiche la montre ([RpgRules.shownNote]). */
    private fun noteText(item: RpgItem): String = format.short(RpgRules.shownNote(item).toDouble())

    private var resKey = ""

    private var gearKey = 0L

    /** Ce que le héros porte et ce que contient le sac, en un nombre : il change dès qu'une pièce arrive ou part. */
    private fun gearKeyOf(s: com.Atom2Universe.app.crypto.rpg.engine.RpgState): Long {
        var key = s.bag.size.toLong()
        for (item in s.bag) key = key * 31 + item.id
        for (slot in RpgSlot.ALL) key = key * 31 + (s.equippedIn(slot)?.id ?: 0L)
        key = key * 31 + s.sex
        // Les runes : le bouton Fusionner des fiches apparaît ou disparaît avec elles.
        key = key * 31 + s.runes
        // Ce que le combat change aussi sur la fiche : l'étage (la défense compte selon lui).
        key = key * 31 + s.floor
        return key
    }

    /** Les ressources montent pendant que la fiche est ouverte, et le butin qui tombe entre dans le sac sous les yeux. */
    override fun tick() {
        val s = engine.state
        if (gearKeyOf(s) != gearKey) { refresh(); return }
        val key = ui.resourceKey(s)
        if (key != resKey) { resKey = key; ui.fillResources(resources, s) }
    }

    /**
     * Combien le portrait peut être large par rapport à sa hauteur : la place que lui laissent la colonne de boutons et
     * les stats (mesurées telles qu'elles sont), jamais moins de [PORTRAIT_RATIO]. Une longue épée n'est plus coupée
     * quand la place est là (sa remarque du 28/11/2026).
     */
    private fun portraitRatio(): Float {
        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        statsBox.measure(unspecified, unspecified)
        val column = if (toggles.visibility == View.VISIBLE) px(TOOL) + px(6f) else 0
        val room = innerWidth - column - px(14f) - px(2f) - statsBox.measuredWidth
        return maxOf(PORTRAIT_RATIO, room.toFloat() / px(PORTRAIT))
    }

    /** Refait le bouton du démontage automatique si le nombre de ses choix a changé. */
    private fun autoPick() {
        val count = engine.dismantleChoices()
        if (count == autoCount) return
        autoCount = count
        autoBox.removeAllViews()
        val labels = activity.resources.getStringArray(R.array.rpg_auto_dismantle).take(count)
        autoBox.addView(KitDropdown.create(activity, palette, labels, { engine.state.autoDismantle + 1 },
            size = DROP_TEXT * ui.big, arrow = true) {
            engine.setAutoDismantle(it - 1); changed()
        }.apply { contentDescription = activity.getString(R.string.rpg_auto_desc) })
    }

    override fun refresh() {
        val s = engine.state
        autoPick()
        gearKey = gearKeyOf(s)
        if (selected != null && selected !in s.bag) selected = null
        // Une pièce cochée a pu quitter le sac (équipée, démontée pour faire de la place) : le compte reste juste.
        if (picked.isNotEmpty()) picked.retainAll(s.bag.toHashSet())
        // En pièces de personnage (pas dans un habit d'avant) : casque, bottes et cape se cachent.
        val newLook = s.heroSkin[s.sex] == 0
        val helm = s.equippedIn(RpgSlot.HELMET)
        helmToggle.visibility = if (newLook && helm != null) View.VISIBLE else View.GONE
        if (newLook && helm != null) { helmToggle.sprite = art.icon(helm); helmToggle.alpha = if (s.helmShown[s.sex]) 1f else .35f }
        val her = newLook && s.sex == 1
        bootsToggle.visibility = if (her) View.VISIBLE else View.GONE
        if (her) {
            val boots = s.equippedIn(RpgSlot.BOOTS)
            bootsToggle.sprite = if (boots != null && s.legs == 1) art.icon(boots) else art.skirtIcon(s)
        }
        val cape = if (newLook) art.capeIcon(s, s.sex) else null
        capeToggle.visibility = if (cape != null) View.VISIBLE else View.GONE
        if (cape != null) { capeToggle.sprite = cape; capeToggle.alpha = if (s.capeShown[s.sex]) 1f else .35f }
        // Rien à régler (Shaia et les autres habits d'avant) : la colonne disparaît et le portrait se cale à gauche
        // (sa remarque du 28/11/2026).
        val alone = helmToggle.visibility == View.GONE && capeToggle.visibility == View.GONE && bootsToggle.visibility == View.GONE
        toggles.visibility = if (alone) View.GONE else View.VISIBLE
        (portrait.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            val margin = if (alone) 0 else px(6f)
            if (lp.leftMargin != margin) { lp.leftMargin = margin; portrait.layoutParams = lp }
        }

        statsBox.removeAllViews()
        val now = figures(engine.stats)
        val link = KitPalette.ensureContrast(palette.accent, palette.raised, 4.5)
        // Sa demande du 28/11/2026 : pas de note ; les deux touchers côte à côte (juste après les six stats toujours là,
        // ils commencent une rangée), l'or à la fin.
        for (i in SHOWN_FIGURES) {
            // Vol de vie, trouvaille et or n'apparaissent qu'une fois gagnés.
            if (i in 7..9 && now[i] <= 0.0) continue
            val strong = i == 0
            // Le nom est un lien : un toucher (sur lui ou sa valeur) ouvre la bulle de la stat ([statBubble]).
            val name = ui.label(STAT_TEXT, link, strong).apply {
                text = android.text.SpannableString(figureName(i)).apply { setSpan(android.text.style.UnderlineSpan(), 0, length, 0) }
                setPadding(0, px(2f), px(10f), px(2f))
                setOnClickListener { statBubble(this, i) }
            }
            statsBox.addView(name)
            statsBox.addView(ui.label(STAT_TEXT, palette.text, strong).apply {
                text = figureText(i, now[i]); setPadding(0, px(2f), px(20f), px(2f))
                setOnClickListener { statBubble(name, i) }
            })
        }

        // Le portrait après les stats : il prend toute la place qu'elles lui laissent.
        if (shownWho != s.sex || shownLook?.matches(s) != true) {
            val look = art.hero(s, s.sex); shownLook = look; shownWho = s.sex
            // Un habit aux dessins intacts respire dans sa fiche (son repos), et de temps en temps fait un de ses
            // charmes, s'il en a ([stillTick]) ; autour de son épée, les étincelles de son arme, s'il en a.
            stillAnims = listOf(look.idle) + look.charms
            val pad = if (look.sparkRamp != null) kotlin.math.ceil(look.grain * SPARK_PAD).toInt() else 0
            still = if (look.paced) HeroPainter.frames(stillAnims, portraitRatio(), pad, stillFoot) else null
            stillSparks.clear(); sparkTick = 0L
            portrait.removeCallbacks(stillTick)
            val hero = still?.get(0)?.get(0) ?: trim(HeroPainter.portrait(look))
            portrait.sprite = hero
            if (still != null) { stillStart = System.nanoTime(); charmStart = -1L; nextCharm = stillStart + charmGap(); portrait.post(stillTick) }
            // La case prend la largeur du héros mis à toute sa hauteur.
            (portrait.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                val w = (lp.height.toFloat() * hero.w / hero.h).toInt() + px(2f)
                if (lp.width != w) { lp.width = w; portrait.layoutParams = lp }
            }
        }

        ui.fillResources(resources, s); resKey = ui.resourceKey(s)

        card = null
        buildSlots()
        buildBag()
        buildCard()
        if (picking) refreshTick()
        selectionBar.visibility = if (picking) View.VISIBLE else View.GONE
        bagBar.visibility = if (picking) View.GONE else View.VISIBLE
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
        for ((at, slot) in RpgSlot.SHOWN.withIndex()) {
            if (at % perRow == 0) { line = ui.row(Gravity.TOP); slotsBox.addView(line) }
            val item = s.equippedIn(slot)
            val on = focus == slot
            val cell = ui.column().apply { gravity = Gravity.CENTER_HORIZONTAL }
            cell.addView(RpgTile(activity, ui).apply {
                bind(item, false, on)
                contentDescription = slots[slot.ordinal]
                setOnClickListener {
                    focus = if (on) null else slot
                    selected = null; justWorn = null
                    refresh()
                }
            }, LinearLayout.LayoutParams(tileSize, tileSize))
            cell.addView(ui.label(11f, if (on) palette.ink else palette.tertiary, on).apply { text = slots[slot.ordinal]; gravity = Gravity.CENTER; maxLines = 1 })
            line.addView(cell, LinearLayout.LayoutParams(tileSize, wrap))
        }
    }

    /**
     * La fiche ouverte : la pièce du sac touchée, sinon la pièce portée à l'emplacement touché. Elle se pose entre le
     * héros et ses emplacements ; à l'ouverture la page monte pour la mettre tout en haut (le héros et ses stats restent
     * au-dessus, en remontant) ; à la fermeture la page revient tout en haut.
     */
    private fun buildCard() {
        val s = engine.state
        val worn = focus?.let { s.equippedIn(it) }
        if (justWorn?.let { s.equippedIn(it.slot) === it } != true) justWorn = null
        val item = selected ?: (justWorn ?: worn)?.takeIf { !picking }
        cardBox.removeAllViews()
        if (item != null) cardBox.addView(card(item, inBag = item === selected), LinearLayout.LayoutParams(fill, wrap))
        cardBox.visibility = if (item != null) View.VISIBLE else View.GONE
        pendingPulse = 0f; pendingShake = false
        if (item === cardItem) return
        // Seule la première ouverture fait défiler : passer d'une pièce à l'autre laisse la page où elle est.
        val opening = cardItem == null
        cardItem = item
        if (item == null) {
            list.setPadding(0, 0, 0, 0)
            (list.layoutManager as GridLayoutManager).scrollToPositionWithOffset(0, 0)
        } else list.post { liftCard(scroll = opening) }
    }

    /**
     * Laisse sous le sac assez de vide pour que la fiche ouverte puisse monter tout en haut de la page ; à la première
     * ouverture ([scroll]), la page monte pour que le bord de la fiche soit à ras du haut de la fenêtre.
     */
    private fun liftCard(scroll: Boolean) {
        val w = list.width - list.paddingLeft - list.paddingRight
        if (w <= 0 || cardItem == null) return
        // L'en-tête a pu sortir de l'écran (une pièce touchée loin dans le sac) : on le mesure ici pour connaître la
        // place de la fiche, la liste le remettra en page elle-même.
        header.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        header.layout(header.left, header.top, header.left + w, header.top + header.measuredHeight)
        val offset = cardBox.top
        // Le vide sous le sac : de quoi monter la fiche tout en haut quel que soit le nombre de pièces (sous la fiche il
        // y a au moins la fiche elle-même : le vide ne dépasse jamais ce qui manque à la page).
        list.setPadding(0, 0, 0, maxOf(0, list.height - cardBox.measuredHeight))
        if (!scroll) return
        (list.layoutManager as GridLayoutManager).scrollToPositionWithOffset(0, -offset)
        // Une fois la page refaite, on vérifie où est vraiment le bord de la fiche et on corrige l'écart.
        list.post { settleCard(3) }
    }

    /** Fait coïncider le bord haut de la fiche avec le haut de la page, en quelques essais si la page bouge encore. */
    private fun settleCard(tries: Int) {
        if (cardItem == null || header.parent !== list) return
        val gap = header.top + cardBox.top - list.paddingTop
        if (gap == 0) return
        list.scrollBy(0, gap)
        if (tries > 1) list.post { settleCard(tries - 1) }
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun buildBag() {
        val s = engine.state
        val slot = focus
        best.visibility = if (s.bag.any { engine.isBetter(it) }) View.VISIBLE else View.GONE
        val order = prefs.getInt(KEY_SORT, 0)
        // Par set (28/11/2026, sa demande) : chaque set avec ses pièces ; le second bouton en garde un seul. Les pièces
        // sans set viennent à la fin. Les pièces portées comptent (29/11, sa demande) : les sets que porte le héros
        // passent en tête (le plus porté d'abord), puis les autres par nom ; le nombre de chaque set compte aussi les
        // pièces portées.
        val counts = HashMap<Int, Int>()
        val worn = HashMap<Int, Int>()
        if (order == SORT_SET) {
            for (item in s.bag) if (item.set >= 0) counts[item.set] = (counts[item.set] ?: 0) + 1
            for (item in s.equipped) if (item != null && item.set >= 0) {
                counts[item.set] = (counts[item.set] ?: 0) + 1
                worn[item.set] = (worn[item.set] ?: 0) + 1
            }
        }
        val owned = counts.keys.sortedWith(compareByDescending<Int> { worn[it] ?: 0 }
            .thenBy(java.text.Collator.getInstance()) { setNames[it] })
        // Trié par set, un emplacement touché montre les pièces du sac du set de la pièce portée là (29/11, sa demande),
        // de tous les emplacements ; si elle n'a pas de set, celles de l'emplacement, comme dans les autres tris.
        val slotSet = if (order == SORT_SET && slot != null) s.equippedIn(slot)?.set ?: -1 else -1
        val chosen = if (order != SORT_SET) -1 else if (slotSet >= 0) slotSet
            else RpgSets.ALL.indexOfFirst { it.key == prefs.getString(KEY_SET, "") }.takeIf { it in counts } ?: -1
        pickSets(order == SORT_SET, owned, counts, chosen)
        // Un emplacement touché : seulement ses pièces, mais toujours dans l'ordre choisi (26/11, sa demande).
        var pool = if (slot != null && slotSet < 0) s.bag.filter { it.slot == slot } else s.bag
        if (chosen >= 0) pool = pool.filter { it.set == chosen }
        val rank = HashMap<Int, Int>().apply { owned.forEachIndexed { n, k -> put(k, n) } }
        shownItems = when (order) {
            SORT_SET -> pool.sortedWith(compareBy<RpgItem> { rank[it.set] ?: Int.MAX_VALUE }.thenBy { it.slot.ordinal }
                .thenByDescending { it.rarity.ordinal }.thenByDescending { it.level })
            // Les dernières tombées d'abord.
            1 -> pool.sortedByDescending { it.id }
            // La note de la pièce, celle qui choisit « Auto » et la flèche verte.
            2 -> pool.sortedByDescending { RpgRules.note(it) }
            // Le potentiel : la même note, la pièce montée par la fusion au plus haut niveau possible.
            3 -> pool.sortedByDescending { engine.potential(it) }
            else -> pool.sortedWith(compareByDescending<RpgItem> { it.rarity.ordinal }.thenByDescending { it.level })
        }
        // Le sac entier : ses pièces sur ses places ; un emplacement touché : le nombre de ses pièces.
        bagCount.text = if (slot == null && chosen < 0) activity.getString(R.string.rpg_bag_count, s.bagUsed, s.bagRoom)
            else activity.getString(R.string.rpg_join2, if (chosen >= 0) setNames[chosen] else slots[slot!!.ordinal],
                res.getQuantityString(R.plurals.rpg_pieces, shownItems.size, shownItems.size))
        adapter.notifyDataSetChanged()
    }

    /**
     * Le bouton du choix d'un set, seulement quand le sac est trié par set : « Tous les sets », puis chaque set du sac
     * avec son nombre de pièces, à la couleur du set (police du système). Refait seulement quand cette liste change.
     */
    private fun pickSets(shown: Boolean, owned: List<Int>, counts: Map<Int, Int>, chosen: Int) {
        setPick.visibility = if (shown) View.VISIBLE else View.GONE
        setChosen = chosen
        if (!shown) return
        val key = owned.map { it to counts[it] }
        if (key == setPickKey && setPick.childCount > 0) {
            (setPick.getChildAt(0) as android.widget.Spinner).setSelection(owned.indexOf(chosen) + 1, false)
            return
        }
        setPickKey = key
        setPick.removeAllViews()
        val labels = listOf(activity.getString(R.string.rpg_set_all)) +
            owned.map { activity.getString(R.string.rpg_join2, setNames[it], (counts[it] ?: 0).toString()) }
        setPick.addView(KitDropdown.create(activity, palette, labels, { owned.indexOf(setChosen) + 1 }, size = DROP_TEXT * ui.big, arrow = true,
            restyle = { position, label, dropDown ->
                if (position > 0) {
                    val k = owned[position - 1]
                    label.setTextColor(KitPalette.ensureContrast(RpgSetLooks.INK[k], if (dropDown) palette.surface else palette.raised, 4.5))
                }
            }) { position ->
            prefs.edit().putString(KEY_SET, if (position == 0) "" else RpgSets.ALL[owned[position - 1]].key).apply()
            // Un set choisi ici l'emporte sur l'emplacement touché (qui montrait le set de sa pièce).
            focus = null
            refresh()
        }.apply { contentDescription = activity.getString(R.string.rpg_set_pick_desc) })
    }

    private fun bindTile(tile: RpgTile, item: RpgItem) {
        tile.bind(item, engine.isBetter(item), item === selected, item in picked, favorite = item.favorite)
        tile.contentDescription = itemName(item)
        tile.setOnClickListener {
            justWorn = null
            if (picking) toggle(item) else selected = if (selected === item) null else item
            refresh()
        }
        tile.setOnLongClickListener { selected = null; justWorn = null; picking = true; toggle(item); refresh(); true }
    }

    private fun toggle(item: RpgItem) { if (!item.favorite && !picked.remove(item)) picked.add(item) }

    /**
     * L'image d'une pièce, son nom à la couleur de sa rareté, puis
     * [subtitle] ; au bout, sa note ([RpgRules.note]), avec l'écart à la pièce [against] quand on compare.
     */
    private fun title(item: RpgItem, subtitle: String, size: Float, star: Boolean = false, against: RpgItem? = null,
                      back: Int = palette.raised): LinearLayout {
        val row = ui.row()
        row.addView(RpgPixelView(activity, art.icon(item)), LinearLayout.LayoutParams(px(size), px(size)))
        val words = ui.column().apply { setPadding(px(8f), 0, 0, 0) }
        val name = itemName(item)
        val sp = if (size >= 40f) 16f else 14f
        // Une pièce d'un set s'écrit comme son set ; les autres, à la couleur de leur rareté.
        words.addView(if (item.set >= 0) RpgSetLabel(activity).apply { show(name, item.set, (sp + 1f) * ui.big, back) }
            else ui.label(sp, rarityInk(item), bold = true).apply { text = name })
        if (subtitle.isNotEmpty()) words.addView(ui.label(12f, palette.secondary).apply { text = subtitle })
        row.addView(words, LinearLayout.LayoutParams(0, wrap, 1f))
        val note = ui.column().apply { gravity = Gravity.END; setPadding(px(6f), 0, px(2f), 0) }
        note.addView(ui.label(11f, palette.tertiary, bold = true).apply { setText(R.string.rpg_note); gravity = Gravity.END })
        note.addView(ui.label(if (size >= 40f) 17f else 15f, palette.text, bold = true).apply { text = noteText(item); gravity = Gravity.END })
        if (against != null) {
            val delta = RpgRules.shownNote(item) - RpgRules.shownNote(against)
            if (delta != 0L) note.addView(ui.label(12f, if (delta > 0) palette.success else palette.error, bold = true).apply {
                text = activity.getString(if (delta > 0) R.string.rpg_delta_up else R.string.rpg_delta_down, format.short(kotlin.math.abs(delta).toDouble()))
                gravity = Gravity.END
            })
        }
        row.addView(note)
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
     * Ce que vaut une pièce : sa stat,
     * ses bonus (chacun avec sa refonte si [reroll]) et son pouvoir.
     */
    /**
     * La bulle de confirmation d'une refonte, sous le bouton touché : elle nomme le bonus [stat] et son prix [dust]
     * en poussière. Toucher ailleurs la referme sans rien faire.
     */
    private fun confirmReroll(anchor: View, item: RpgItem, i: Int) {
        if (!engine.canReroll(item, i)) return
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(10f), px(6f), px(8f), px(6f))
        }
        // La poussière payée, la fiche se refait à la fermeture, qu'on ait gardé ou passé.
        var paid = false
        val bubble = PopupWindow(box, wrap, wrap, true).apply {
            elevation = px(8f).toFloat()
            setOnDismissListener { if (paid) changed() }
        }
        val ask = ui.row()
        ask.addView(ui.label(13f, palette.text).apply { text = activity.getString(R.string.rpg_reroll_ask, affixName(item.kind(i))) })
        ask.addView(RpgPixelView(activity, art.dust()), LinearLayout.LayoutParams(px(16f), px(16f)).apply { leftMargin = px(5f) })
        ask.addView(ui.label(13f, palette.text, bold = true).apply {
            text = activity.getString(R.string.rpg_reroll_price, format.short(RpgRules.rerollDust(item))); setPadding(px(2f), 0, 0, 0)
        })
        // Refondre : le nouveau bonus s'affiche sous l'ancien dans la même bulle, qui demande s'il est gardé (26/11, sa demande).
        ui.add(ask, ui.button(activity.getString(R.string.rpg_reroll_yes), true, true, 13f, 13f) {
            val offer = engine.reroll(item, i) ?: return@button
            paid = true
            box.removeAllViews()
            box.addView(affixChoice(RpgRollInk.share(item, i), item.kind(i), item.affix(i), palette.secondary, false))
            val shown = Math.round(offer.value * RpgRules.affixGrowth(offer.kind, item.level) * 10.0) / 10.0
            box.addView(affixChoice(RpgRules.bonusShare(offer.kind, offer.value), offer.kind, shown, palette.text, true).apply { setPadding(0, px(3f), 0, 0) })
            val foot = ui.row(Gravity.END).apply { setPadding(0, px(6f), 0, 0) }
            ui.add(foot, ui.button(activity.getString(R.string.rpg_reroll_pass), size = 13f, pad = 13f) { bubble.dismiss() })
            ui.add(foot, ui.button(activity.getString(R.string.rpg_reroll_keep), true, true, 13f, 13f) {
                engine.keepReforge(item, offer); bubble.dismiss(); pulse(1.03f)
            }, 8f)
            box.addView(foot, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, wrap))
            place(bubble, box, anchor)
        }, 10f)
        box.addView(ask)
        place(bubble, box, anchor)
    }

    /** Une ligne d'affixe dans une bulle : sa pastille de tirage, son nom et sa valeur. */
    private fun affixChoice(share: Double, kind: RpgAffix, value: Double, ink: Int, bold: Boolean): LinearLayout {
        val line = ui.row()
        line.addView(RpgRollDot(activity, share, palette.outline), LinearLayout.LayoutParams(px(11f), px(11f)).apply { rightMargin = px(6f) })
        line.addView(ui.label(13f, ink, bold = bold).apply { text = activity.getString(R.string.rpg_stat_line, affixName(kind), affixValue(kind, value)) })
        return line
    }

    /**
     * Ouvre la bulle [box] sous [anchor], calée sur son bord droit, ou la recale quand son contenu vient de changer :
     * au-dessus s'il n'y a pas la place dessous, sans sortir de l'écran. Placée à la main comme [RpgUi.bubble]. La
     * fenêtre garde sa taille « au contenu » : lui donner celle de [box] oubliait la marge de son fond, et les boutons
     * de la refonte sortaient écrasés (02/12).
     */
    private fun place(bubble: PopupWindow, box: View, anchor: View) {
        val screen = activity.resources.displayMetrics
        box.measure(View.MeasureSpec.makeMeasureSpec(screen.widthPixels - px(16f), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED)
        val pad = Rect().also { bubble.background?.getPadding(it) }
        val w = box.measuredWidth + pad.left + pad.right
        val h = box.measuredHeight + pad.top + pad.bottom
        if (!anchor.isAttachedToWindow) return
        val at = IntArray(2).also { anchor.getLocationOnScreen(it) }
        val x = (at[0] + anchor.width - w).coerceAtMost(screen.widthPixels - w - px(8f)).coerceAtLeast(px(8f))
        val below = at[1] + anchor.height + px(4f)
        val y = if (below + h <= screen.heightPixels - px(8f)) below else (at[1] - h - px(4f)).coerceAtLeast(px(8f))
        // Gravity.TOP or START, en points de la fenêtre des pages (un dialogue), qui ne commence pas au coin de l'écran.
        val window = IntArray(2).also { anchor.rootView.getLocationOnScreen(it) }
        if (bubble.isShowing) bubble.update(x - window[0], y - window[1], -1, -1)
        else bubble.showAtLocation(anchor, Gravity.TOP or Gravity.START, x - window[0], y - window[1])
    }

    /**
     * La bulle d'un parchemin, sous l'affixe touché (26/11, sa demande) : l'affixe avec sa pastille, les parchemins qui
     * restent et le bouton qui en use un. Elle reste ouverte après usage, avec l'ancienne et la nouvelle valeur, pour
     * en user un autre ; la fiche se refait à sa fermeture.
     */
    private fun confirmScroll(anchor: View, item: RpgItem, i: Int) {
        if (!engine.canUseScroll(item, i)) return
        val kind = item.kind(i)
        val box = ui.row().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(10f), px(6f), px(8f), px(6f))
        }
        var used = false
        val bubble = PopupWindow(box, wrap, wrap, true).apply {
            elevation = px(8f).toFloat()
            setOnDismissListener { if (used) changed() }
        }
        fun fill(before: String?) {
            box.removeAllViews()
            val now = affixValue(kind, item.affix(i))
            box.addView(RpgRollDot(activity, RpgRollInk.share(item, i), palette.outline), LinearLayout.LayoutParams(px(11f), px(11f)).apply { rightMargin = px(6f) })
            box.addView(ui.label(13f, if (before != null) palette.success else palette.text, bold = before != null).apply {
                text = activity.getString(R.string.rpg_stat_line, affixName(kind),
                    if (before != null) activity.getString(R.string.rpg_change_up, before, now) else now)
            })
            if (!engine.canUseScroll(item, i)) return
            box.addView(RpgPixelView(activity, art.scroll()), LinearLayout.LayoutParams(px(18f), px(18f)).apply { leftMargin = px(10f) })
            box.addView(ui.label(12f, palette.secondary).apply {
                text = activity.getString(R.string.rpg_rune_count, engine.state.scrolls); setPadding(px(2f), 0, 0, 0)
            })
            ui.add(box, ui.button(activity.getString(R.string.rpg_scroll_yes), true, true, 13f, 13f) {
                if (engine.useScroll(item, i)) { used = true; fill(now); place(bubble, box, anchor) }
            }, 10f)
        }
        fill(null)
        place(bubble, box, anchor)
    }

    /**
     * Les parchemins qu'on a (26/11, sa demande) : leur icône et leur nombre, à gauche de la ligne des runes. Ils
     * servent en touchant la pastille d'un affixe ([confirmScroll]).
     */
    private fun scrolls(): View? {
        val n = engine.state.scrolls
        if (n <= 0) return null
        val row = ui.row().apply {
            contentDescription = activity.getString(R.string.rpg_scroll)
            setPadding(0, 0, px(6f), px(2f))
        }
        row.addView(RpgPixelView(activity, art.scroll()), LinearLayout.LayoutParams(px(20f), px(20f)))
        row.addView(ui.label(12f, palette.secondary).apply { text = activity.getString(R.string.rpg_rune_count, n); setPadding(px(3f), 0, 0, 0) })
        return row
    }

    /**
     * La liste des pièces du sac qui peuvent fusionner dans la pièce portée [worn] (même rareté, niveau plus haut, tous
     * emplacements, la plus haute d'abord) : en toucher une ouvre la bulle de la fusion ([confirmFuse]).
     */
    private fun chooseDonor(anchor: View, worn: RpgItem) {
        val donors = engine.donors(worn).take(DONORS_SHOWN)
        if (donors.isEmpty()) return
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(10f), px(6f), px(10f), px(6f))
        }
        val bubble = PopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        val head = ui.row()
        head.addView(RpgPixelView(activity, art.rune(RpgRules.RUNE_ART)), LinearLayout.LayoutParams(px(20f), px(24f)))
        head.addView(ui.label(13f, palette.text, bold = true).apply { setText(R.string.rpg_fuse_pick); setPadding(px(5f), 0, 0, 0) })
        box.addView(head)
        for (donor in donors) {
            val line = title(donor, activity.getString(R.string.rpg_item_level, donor.level), 30f)
            line.setPadding(0, px(4f), 0, px(4f))
            line.setOnClickListener { bubble.dismiss(); confirmFuse(anchor, worn, donor) }
            box.addView(line, LinearLayout.LayoutParams(px(300f), wrap))
        }
        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        bubble.showAsDropDown(anchor, anchor.width - box.measuredWidth, px(4f))
    }

    /**
     * La bulle de la fusion (03/12/2026), sous le bouton touché : ce qui va se passer (la pièce du sac et une rune sont
     * consommées, la pièce portée passe au niveau de l'autre), ce que [worn] y gagne (sa note, sa stat de base et chacun
     * de ses affixes, « Critique 1,2 % → 1,3 % ▲ »), puis Accepter ou Annuler.
     */
    private fun confirmFuse(anchor: View, worn: RpgItem, donor: RpgItem) {
        if (!engine.canFuse(worn, donor)) return
        val to = donor.level
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(10f), px(6f), px(8f), px(6f))
        }
        val bubble = PopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        // Une phrase : « Consommer [rune] et [pièce du sac] pour passer [pièce portée] au niveau N ? »
        val sentence = ui.flow()
        fun word(text: String) = ui.label(14f, palette.text, bold = true).apply { this.text = text; setPadding(px(3f), 0, px(3f), 0) }
        fun icon(sprite: com.Atom2Universe.app.games.pixel.PxSprite) = RpgPixelView(activity, sprite)
        val iconSize = px(26f)
        sentence.addView(word(activity.getString(R.string.rpg_fuse_consume)))
        sentence.addView(icon(art.rune(RpgRules.RUNE_ART)), com.google.android.flexbox.FlexboxLayout.LayoutParams(iconSize, iconSize))
        sentence.addView(word(activity.getString(R.string.rpg_fuse_and)))
        sentence.addView(icon(art.icon(donor)), com.google.android.flexbox.FlexboxLayout.LayoutParams(iconSize, iconSize))
        sentence.addView(word(activity.getString(R.string.rpg_fuse_raise)))
        sentence.addView(icon(art.icon(worn)), com.google.android.flexbox.FlexboxLayout.LayoutParams(iconSize, iconSize))
        sentence.addView(word(activity.getString(R.string.rpg_fuse_to_level, to)))
        box.addView(sentence, LinearLayout.LayoutParams(px(300f), wrap))
        // Chaque gain : la valeur d'avant en blanc, celle d'après en vert.
        fun gain(name: String, before: String, after: String) {
            if (before == after) return
            val change = activity.getString(R.string.rpg_change_up, before, after)
            val whole = android.text.SpannableStringBuilder(activity.getString(R.string.rpg_stat_line, name, change))
            val from = whole.length - change.length + before.length
            whole.setSpan(android.text.style.ForegroundColorSpan(palette.success), from, whole.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            box.addView(ui.label(13f, palette.text).apply { text = whole; setPadding(px(3f), px(1f), 0, 0) })
        }
        gain(activity.getString(R.string.rpg_note), noteText(worn), format.short(Math.round(RpgRules.note(worn, to)).toDouble()))
        gain(statNames[worn.slot.stat.ordinal], fine(worn.base()), fine(worn.base(to)))
        for (i in worn.bonusStats.indices)
            gain(affixName(worn.kind(i)), affixValue(worn.kind(i), worn.affix(i)), affixValue(worn.kind(i), worn.affix(i, to)))
        val foot = ui.row(Gravity.END).apply { setPadding(0, px(6f), 0, 0) }
        foot.addView(ui.button(activity.getString(R.string.rpg_fuse_no), false, true, 13f, 13f) { bubble.dismiss() })
        ui.add(foot, ui.button(activity.getString(R.string.rpg_fuse_yes), true, true, 13f, 13f) {
            bubble.dismiss()
            if (engine.fuse(worn, donor)) { selected = null; changed(); pulse(1.06f) }
        }, 10f)
        box.addView(foot, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, wrap))
        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        bubble.showAsDropDown(anchor, anchor.width - box.measuredWidth, px(4f))
    }

    /** Ce que vaut une pièce ; avec [level], son niveau au bout de la ligne de sa stat, sous l'étoile des favorites. */
    /**
     * Ce que vaut une pièce sortie d'un coffre ou de la forge, pour la bulle de l'antre : sa stat (comparée à celle de la
     * pièce portée), son niveau, ses affixes, ses pouvoirs et son set ; sans refonte ni parchemin.
     */
    internal fun describeLot(item: RpgItem): View =
        describe(item, engine.state.equippedIn(item.slot)?.takeIf { it !== item }, reroll = false, level = true, actions = false)

    private fun describe(item: RpgItem, against: RpgItem?, reroll: Boolean, level: Boolean = false, back: Int = palette.raised,
                         actions: Boolean = true): LinearLayout {
        val box = ui.column()
        val base = item.base()
        val line = ui.row().apply { setPadding(0, px(2f), 0, 0) }
        line.addView(ui.label(14f, palette.text, bold = true).apply { text = activity.getString(R.string.rpg_stat_line, statNames[item.slot.stat.ordinal], fine(base)) })
        val delta = if (against != null) base - against.base() else 0.0
        if (fine(kotlin.math.abs(delta)) != fine(0.0)) line.addView(ui.label(14f, if (delta > 0) palette.success else palette.error, bold = true).apply {
            text = activity.getString(if (delta > 0) R.string.rpg_delta_up else R.string.rpg_delta_down, fine(kotlin.math.abs(delta)))
            setPadding(px(8f), 0, 0, 0)
        })
        if (level) {
            line.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f))
            line.addView(ui.label(14f, palette.text, bold = true).apply {
                text = activity.getString(R.string.rpg_item_level, item.level); maxLines = 1; setPadding(px(8f), 0, 0, 0)
            })
        }
        box.addView(line)
        // Les affixes en tableau (26/11, sa demande) : la pastille du tirage, la valeur alignée à droite, le nom, et la
        // refonte au bout.
        val table = TableLayout(activity).apply { setColumnStretchable(3, true); setColumnShrinkable(3, true) }
        for (i in item.bonusStats.indices) {
            // L'affixe de pouvoir se montre sous les pouvoirs, qu'il renforce.
            if (item.kind(i) == RpgAffix.POWER) continue
            val kind = item.kind(i)
            val row = TableRow(activity).apply { gravity = Gravity.CENTER_VERTICAL }
            // Sa pastille dit où son tirage tombe dans la fourchette : noire au minimum, puis du rouge pourpre au vert foncé, arc-en-ciel au maximum.
            row.addView(RpgRollDot(activity, RpgRollInk.share(item, i), palette.outline),
                TableRow.LayoutParams(px(11f), px(11f)).apply { gravity = Gravity.CENTER_VERTICAL; rightMargin = px(8f) })
            // Toucher la pastille (ou sa ligne, plus facile à viser) propose un parchemin, s'il en reste et si le tirage peut monter.
            if (actions && engine.canUseScroll(item, i)) row.setOnClickListener { confirmScroll(it, item, i) }
            row.addView(ui.label(13f, palette.text, bold = true).apply { text = affixAmount(kind, item.affix(i)); gravity = Gravity.END },
                TableRow.LayoutParams(wrap, wrap).apply { gravity = Gravity.CENTER_VERTICAL })
            // Son unité, dans sa colonne : « % » pour un affixe en pourcentage, un tiret pour un affixe en points.
            row.addView(ui.label(13f, palette.secondary).apply { text = affixUnit(kind); gravity = Gravity.CENTER; setPadding(px(4f), 0, 0, 0) },
                TableRow.LayoutParams(wrap, wrap).apply { gravity = Gravity.CENTER_VERTICAL })
            row.addView(ui.label(13f, palette.secondary).apply { text = affixName(kind); setPadding(px(8f), 0, px(8f), 0) },
                TableRow.LayoutParams(wrap, wrap).apply { gravity = Gravity.CENTER_VERTICAL })
            table.addView(row, TableLayout.LayoutParams(fill, wrap).apply { topMargin = px(if (reroll) 3f else 2f) })
            if (!reroll) continue
            // Refonte : le bonus devient un autre contre de la poussière ; le prix monte à chaque refonte de la pièce.
            val chip = ui.row().apply {
                gravity = Gravity.CENTER
                background = ui.surface(palette.surface, 12f, palette.outline)
                setPadding(px(8f), px(3f), px(8f), px(3f))
                alpha = if (engine.canReroll(item, i)) 1f else .4f
                contentDescription = activity.getString(R.string.rpg_reroll)
                // Les refontes sont serrées les unes sous les autres : une petite bulle demande d'abord confirmation,
                // puis montre le nouveau bonus, à garder ou non.
                setOnClickListener { chip -> confirmReroll(chip, item, i) }
            }
            chip.addView(ui.label(13f, palette.text, bold = true).apply { text = activity.getString(R.string.rpg_reroll_symbol) })
            chip.addView(RpgPixelView(activity, art.dust()), LinearLayout.LayoutParams(px(16f), px(16f)).apply { leftMargin = px(4f) })
            chip.addView(ui.label(12f, palette.text).apply { text = format.short(RpgRules.rerollDust(item)); setPadding(px(2f), 0, 0, 0) })
            row.addView(chip, TableRow.LayoutParams(wrap, wrap).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL })
        }
        if (table.childCount > 0) box.addView(table, LinearLayout.LayoutParams(fill, wrap))
        // Ses pouvoirs : celui de son dessin, et le second d'une Mythique. Un « + » au bout quand le héros l'a déjà par
        // une autre pièce : il ne compte qu'une fois (24/11, sa demande).
        // Leur force est celle que donne l'affixe de pouvoir, s'il y en a un.
        val strength = 1.0 + item.powerBoost()
        // En blanc (26/11, sa demande) : la couleur de la rareté est déjà sur le nom et le cadre de la pièce.
        for (power in intArrayOf(item.power, item.power2)) if (power >= 0) box.addView(ui.label(13f, palette.text, bold = true).apply {
            val v = Math.round(RpgPower.ALL[power].value * strength * 10.0) / 10.0
            val line = String.format(Locale.getDefault(), powerTexts[power], if (v % 1.0 == 0.0) v.toInt().toString() else decimal(v))
            linked(this, if (doubled(item, power)) activity.getString(R.string.rpg_power_doubled, line) else line)
            setPadding(0, px(3f), 0, 0)
        })
        if (item.powerBoost() > 0.0) box.addView(ui.label(13f, KitPalette.ensureContrast(RpgTile.STAR, palette.raised, 4.5), bold = true).apply {
            text = activity.getString(R.string.rpg_power_boost, decimal(item.powerBoost() * 100.0, 0))
            setPadding(0, px(3f), 0, 0)
        })
        if (item.set >= 0) box.addView(setLine(item, back), LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(5f) })
        return box
    }

    /**
     * Le set de la pièce (28/11/2026, sa demande : comme les stats, une bulle au toucher, sans soulignement) : son nom dans l'écriture du set,
     * puis les pièces du set que porte vraiment le héros sur toutes celles du set (29/11, sa demande : une pièce du sac
     * d'un set qu'il ne porte pas montre 0). Toucher la ligne ouvre la bulle de son bonus ([setBubble]).
     */
    private fun setLine(item: RpgItem, back: Int): View {
        val set = RpgSets.ALL[item.set]
        val count = RpgRules.setCount(engine.state, item.set)
        val head = ui.row()
        head.addView(setName(item.set, 14f, back))
        head.addView(ui.label(12f, if (count >= set.need) palette.text else palette.secondary, bold = true).apply {
            text = activity.getString(R.string.rpg_set_count, count, set.size); setPadding(px(6f), 0, 0, 0)
        })
        head.setOnClickListener { setBubble(it, item.set, count) }
        return head
    }

    /**
     * Le nom d'un set : la police du système, à la couleur du set (28/11/2026, sa demande : la police du set reste
     * au nom de la pièce).
     */
    private fun setName(k: Int, size: Float, back: Int): View =
        ui.label(size, KitPalette.ensureContrast(RpgSetLooks.INK[k], back, 4.5), bold = true).apply { text = setNames[k] }

    /** La bulle d'un set, sous sa ligne : son nom, puis ce qu'il donne avec assez de pièces portées (allumé quand c'est le cas). */
    private fun setBubble(anchor: View, k: Int, count: Int) {
        val set = RpgSets.ALL[k]
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(12f), px(8f), px(12f), px(10f))
        }
        val head = ui.row()
        head.addView(setName(k, 15f, palette.raised), LinearLayout.LayoutParams(0, wrap, 1f))
        head.addView(ui.label(14f, palette.text, bold = true).apply {
            text = activity.getString(R.string.rpg_set_count, count, set.size); setPadding(px(16f), 0, 0, 0)
        })
        box.addView(head, LinearLayout.LayoutParams(fill, wrap))
        val on = count >= set.need
        box.addView(ui.label(13f, if (on) palette.text else palette.secondary, bold = on).apply {
            text = activity.getString(R.string.rpg_set_need, set.need, setBonus(set)); maxWidth = px(280f); setPadding(0, px(4f), 0, 0)
        })
        val bubble = PopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        box.setOnClickListener { bubble.dismiss() }
        bubble.showAsDropDown(anchor, 0, px(4f))
    }

    private fun setBonus(set: RpgSet): String = ui.setBonus(set)

    /**
     * Affiche dans [label] un texte de pouvoir : chaque mot marqué `[[id|mot]]` y est souligné, à la couleur d'accent,
     * et ouvre sous la ligne une bulle d'une ou deux lignes ([explain]).
     */
    private fun linked(label: android.widget.TextView, markup: String) {
        label.text = LexiconText.render(markup, KitPalette.ensureContrast(palette.accent, palette.raised, 4.5)) { explain(label, it) }
        label.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        label.highlightColor = Color.TRANSPARENT
    }

    /**
     * La bulle d'une stat de la fiche (sa demande du 28/11/2026), sous son nom : son nom entier et sa valeur, ce qu'elle
     * fait en jeu, puis d'où elle vient (le héros, ses pièces, leurs bonus, ses compagnons, ses pouvoirs) et ce qu'elle
     * entraîne (les compagnons qui frappent en proportion de l'attaque, la part des dégâts que retire la défense…).
     */
    private fun statBubble(anchor: View, i: Int) {
        val s = engine.state
        val st = engine.stats
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(12f), px(8f), px(12f), px(10f))
        }
        val head = ui.row()
        head.addView(ui.label(15f, palette.text, bold = true).apply { text = res.getStringArray(R.array.rpg_figures_long)[i] },
            LinearLayout.LayoutParams(0, wrap, 1f))
        head.addView(ui.label(15f, palette.text, bold = true).apply { text = figureText(i, figures(st)[i]); setPadding(px(16f), 0, 0, 0) })
        box.addView(head, LinearLayout.LayoutParams(fill, wrap))
        box.addView(ui.label(13f, palette.secondary).apply {
            text = res.getStringArray(R.array.rpg_figures_help)[i]; maxWidth = px(280f); setPadding(0, px(4f), 0, px(4f))
        })
        fun line(label: Int, value: String, named: String? = null) {
            val row = ui.row().apply { setPadding(0, px(2f), 0, 0) }
            row.addView(ui.label(13f, palette.secondary).apply { text = named ?: activity.getString(label) }, LinearLayout.LayoutParams(0, wrap, 1f))
            row.addView(ui.label(13f, palette.text).apply { text = value; setPadding(px(16f), 0, 0, 0) })
            box.addView(row, LinearLayout.LayoutParams(fill, wrap))
        }
        fun plus(v: String) = activity.getString(R.string.rpg_part_plus, v)
        fun pct(points: Double) = percent(points / 100.0)
        val pals = RpgPals
        fun pal(perk: RpgPalPerk): String? {
            val k = pals.ALL.indexOfFirst { it.perk == perk && it.key in s.pals }
            return if (k < 0) null else res.getStringArray(R.array.rpg_pals).getOrNull(k)
        }
        /** Héros, pièces, bonus en points et en pour cent d'une stat en points (attaque, vie, défense). */
        fun flat(stat: RpgStat, points: RpgAffix, pc: RpgAffix) {
            val parts = RpgRules.statParts(s, stat, points, pc)
            if (parts.hero > 0.0) line(R.string.rpg_part_hero, fine(parts.hero))
            if (parts.gear > 0.0) line(R.string.rpg_part_gear, plus(fine(parts.gear)))
            if (parts.points > 0.0) line(R.string.rpg_part_points, plus(fine(parts.points)))
            if (parts.percent > 0.0) line(R.string.rpg_part_percent, plus(pct(parts.percent)))
        }
        /** Les bonus en pour cent des pièces, pour une stat en pour cent. */
        fun share(pc: RpgAffix): Double = RpgRules.statParts(s, null, null, pc).percent
        fun gear(pc: RpgAffix) { share(pc).takeIf { it > 0.0 }?.let { line(R.string.rpg_part_gear, plus(pct(it))) } }
        when (i) {
            1 -> {
                flat(RpgStat.ATTACK, RpgAffix.ATTACK_POINTS, RpgAffix.ATTACK)
                val fighters = pals.ALL.count { it.key in s.pals && it.perk == RpgPalPerk.NONE && it.role != RpgPalRole.HEAL }
                if (fighters > 0) line(R.string.rpg_part_fighters, activity.getString(R.string.rpg_part_fighters_value, fighters, percent(pals.SHARE)))
                pal(RpgPalPerk.BOOST)?.let { line(0, activity.getString(R.string.rpg_part_to_pals, plus(percent(pals.DOG_BOOST))), it) }
            }
            2 -> {
                flat(RpgStat.HEALTH, RpgAffix.HEALTH_POINTS, RpgAffix.HEALTH)
                val healers = pals.ALL.count { it.key in s.pals && it.perk == RpgPalPerk.NONE && it.role == RpgPalRole.HEAL }
                if (healers > 0) line(R.string.rpg_part_healers, activity.getString(R.string.rpg_part_healers_value, healers, percent(pals.HEAL_SHARE * pals.boost(s))))
                if (st.has(RpgPower.REGROWTH)) line(R.string.rpg_part_regrowth, percent(st.power(RpgPower.REGROWTH)))
            }
            3 -> {
                flat(RpgStat.DEFENSE, RpgAffix.DEFENSE_POINTS, RpgAffix.DEFENSE)
                if (st.defense > 0.0) line(R.string.rpg_part_taken, activity.getString(R.string.rpg_part_minus,
                    percent(1.0 - RpgRules.damageTaken(1.0, st.defense, s.floor))))
            }
            4 -> {
                line(R.string.rpg_part_base, decimal(1.0, 2))
                share(RpgAffix.SPEED).takeIf { it > 0.0 }?.let { line(R.string.rpg_part_percent, plus(pct(it))) }
                if (st.has(RpgPower.DOUBLE)) line(R.string.rpg_part_double, percent(st.power(RpgPower.DOUBLE)))
            }
            5 -> {
                line(R.string.rpg_part_base, percent(.05))
                gear(RpgAffix.CRIT)
                if (st.has(RpgPower.FORESIGHT)) line(R.string.rpg_part_power, plus(percent(st.power(RpgPower.FORESIGHT))))
                line(R.string.rpg_part_cap, percent(.05 + RpgRules.CRIT_SOFT))
            }
            6 -> {
                line(R.string.rpg_part_base, percent(RpgRules.CRIT_BASE))
                gear(RpgAffix.CRIT_DAMAGE)
            }
            7 -> {
                gear(RpgAffix.LIFESTEAL)
                line(R.string.rpg_part_cap, percent(RpgRules.STEAL_SOFT))
            }
            8 -> {
                gear(RpgAffix.FIND)
                pal(RpgPalPerk.FIND)?.let { line(0, plus(pct(pals.CAT_FIND)), it) }
            }
            9 -> {
                gear(RpgAffix.GOLD)
                pal(RpgPalPerk.GOLD)?.let { line(0, plus(pct(pals.FOX_GOLD)), it) }
            }
            10 -> {
                line(R.string.rpg_part_attack_share, percent(RpgRules.TAP_SHARE))
                if (st.tapPoints > 0.0) line(R.string.rpg_part_points, plus(fine(st.tapPoints)))
                if (st.tap > 0.0) line(R.string.rpg_part_percent, plus(percent(st.tap)))
                if (st.has(RpgPower.WARCRY)) line(R.string.rpg_part_power, plus(percent(st.power(RpgPower.WARCRY))))
            }
            11 -> {
                line(R.string.rpg_part_base, activity.getString(R.string.rpg_rate, decimal(RpgRules.TAP_RATE)))
                val more = RpgRules.statParts(s, null, RpgAffix.TAP_RATE, null).points
                if (more > 0.0) line(R.string.rpg_part_gear, plus(activity.getString(R.string.rpg_rate, decimal(more))))
                line(R.string.rpg_part_cap, activity.getString(R.string.rpg_rate, decimal(RpgRules.TAP_RATE_MAX)))
            }
        }
        val bubble = PopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        box.setOnClickListener { bubble.dismiss() }
        bubble.showAsDropDown(anchor, 0, px(4f))
    }

    /** La bulle d'un mot souligné, sous sa ligne : toucher ailleurs ou dedans la referme. */
    private fun explain(anchor: View, id: String) {
        val tip = TIPS[id] ?: return
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, palette.accent, 2f)
            setPadding(px(10f), px(6f), px(10f), px(6f))
        }
        box.addView(ui.label(13f, palette.text).apply { setText(tip); maxWidth = px(260f) })
        val bubble = PopupWindow(box, wrap, wrap, true).apply { elevation = px(8f).toFloat() }
        box.setOnClickListener { bubble.dismiss() }
        bubble.showAsDropDown(anchor, 0, px(4f))
    }

    /** Vrai quand le héros a déjà le pouvoir [power] par une pièce d'un autre emplacement : les deux ne s'additionnent pas. */
    private fun doubled(item: RpgItem, power: Int): Boolean =
        engine.state.equipped.any { it != null && it.slot != item.slot && (it.power == power || it.power2 == power) }

    /** Un des deux cadres de la comparaison : d'où vient la pièce ([heading]), son image, son nom, ce qu'elle vaut. */
    private fun side(item: RpgItem, against: RpgItem?, heading: Int, star: Boolean = false): LinearLayout = ui.column().apply {
        background = ui.surface(palette.surface, 12f, RpgArt.rarityColor(item.rarity.ordinal))
        setPadding(px(10f), px(8f), px(10f), px(8f))
        addView(ui.label(12f, palette.tertiary, bold = true).apply { setText(heading); setPadding(0, 0, 0, px(4f)) })
        addView(title(item, activity.getString(R.string.rpg_item_level, item.level), 34f, star = star, against = against, back = palette.surface))
        addView(describe(item, against, reroll = false, back = palette.surface), LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
    }

    /**
     * La fiche d'une pièce. Du sac : celle du héros à gauche et elle à droite, dans deux cadres côte à côte.
     * Portée : ses bonus avec leur refonte. Enfin les actions.
     */
    private fun card(item: RpgItem, inBag: Boolean): View {
        val s = engine.state
        val worn = if (inBag) s.equippedIn(item.slot) else null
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
            // À gauche ce que porte le héros, à droite la pièce du sac.
            both.addView(side(worn, null, R.string.rpg_worn), LinearLayout.LayoutParams(0, fill, 1f))
            both.addView(side(item, worn, R.string.rpg_in_bag, star = true), LinearLayout.LayoutParams(0, fill, 1f).apply { leftMargin = px(8f) })
            box.addView(both)
        } else {
            // En haut, l'image et le nom seuls : le niveau va au bout de la ligne de la stat, sous l'étoile des favorites.
            box.addView(title(item, "", 40f, star = true))
            box.addView(describe(item, null, reroll = !inBag, level = true), LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
        }

        val scrollRow = scrolls()
        if (scrollRow != null) {
            val line = ui.row(Gravity.BOTTOM).apply { setPadding(0, px(6f), 0, 0) }
            line.addView(scrollRow)
            box.addView(line, LinearLayout.LayoutParams(fill, wrap))
        }

        // Les autres actions : sur une rangée si la place le permet, sinon sur deux.
        var actions = ui.row(Gravity.CENTER_VERTICAL or Gravity.END).apply { setPadding(0, px(6f), 0, 0) }
        // Fusionner (à gauche de Démonter) : en comparaison, si la pièce du sac est de même rareté et de niveau plus haut que
        // celle du héros, et qu'on a une rune.
        // Sur la pièce portée : Fusionner propose les pièces du sac de n'importe quel emplacement qui peuvent la nourrir.
        if (!inBag && engine.donors(item).isNotEmpty()) {
            var fuse: View? = null
            fuse = ui.button(activity.getString(R.string.rpg_fuse), pad = 14f) { fuse?.let { chooseDonor(it, item) } }
            ui.add(actions, fuse)
        }
        if (inBag && worn != null && engine.canFuse(worn, item)) {
            var fuse: View? = null
            fuse = ui.button(activity.getString(R.string.rpg_fuse), pad = 14f) { fuse?.let { confirmFuse(it, worn, item) } }
            ui.add(actions, fuse)
        }
        if (inBag && !item.favorite) ui.add(actions, ui.button(activity.getString(R.string.rpg_dismantle), pad = 14f) { engine.dismantle(item); changed() })
        if (inBag && !ui.wide) {
            box.addView(actions)
            actions = ui.row(Gravity.CENTER_VERTICAL or Gravity.END).apply { setPadding(0, px(6f), 0, 0) }
        }
        if (inBag) ui.add(actions, ui.button(activity.getString(R.string.rpg_equip), main = true, pad = 14f) {
            // La fiche reste ouverte : elle montre la pièce maintenant portée, sans comparaison.
            if (engine.equip(item)) { selected = null; justWorn = item; changed() }
        })
        if (actions.childCount > 0) box.addView(actions)
        return box
    }

    private fun changed() { refresh(); onChanged() }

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
        /** Les bulles des mots soulignés des pouvoirs (`[[id|mot]]` dans rpg_powers et rpg_power_doubled). */
        val TIPS = mapOf(
            "stack" to R.string.rpg_tip_stack, "double" to R.string.rpg_tip_double, "barrier" to R.string.rpg_tip_barrier,
            "thorns" to R.string.rpg_tip_thorns, "weakened" to R.string.rpg_tip_weakened, "taps" to R.string.rpg_tip_taps,
            "boss" to R.string.rpg_tip_boss, "phoenix" to R.string.rpg_tip_phoenix, "storm" to R.string.rpg_tip_storm,
            "fury" to R.string.rpg_tip_fury, "overkill" to R.string.rpg_tip_overkill, "berserk" to R.string.rpg_tip_berserk,
            "dodge" to R.string.rpg_tip_dodge, "burn" to R.string.rpg_tip_burn,
            "crit" to R.string.rpg_tip_crit, "harvest" to R.string.rpg_tip_harvest,
        )
        /** L'ordre des stats en face du portrait (rangs de [figures]) : attaque… dégâts critiques, les touchers, vol de vie, trouvaille, or, minerai. */
        val SHOWN_FIGURES = intArrayOf(1, 2, 3, 4, 5, 6, 10, 11, 7, 8, 9)
        const val KEY_SORT = "sort"
        /** Combien de pièces la liste de la fusion montre au plus. */
        const val DONORS_SHOWN = 8
        /** Le tri par set (rang dans rpg_sorts), et la clé du set gardé (vide : tous). */
        const val SORT_SET = 4
        const val KEY_SET = "sort_set"
        const val HEADER = 0
        const val TILE = 1
        /** L'identifiant de l'en-tête : ceux des pièces commencent à 1. */
        const val HEADER_ID = -1L
        /** La taille du texte des listes déroulantes de la page (tri, démontage automatique, cocher). */
        const val DROP_TEXT = 15f
        /** La hauteur de la case du héros, et le côté des boutons posés à sa gauche (en dp, avant l'agrandissement de la tablette). */
        const val PORTRAIT = 150f
        const val TOOL = 34f
        /** La taille du texte des stats, en face du héros. */
        const val STAT_TEXT = 15f
        /** Le portrait animé (Shaia) : la cadence de son repos et de son charme, et l'écart entre deux charmes, en secondes. */
        const val IDLE_FPS = 7f
        /** Le portrait ne dépasse pas cette largeur (par rapport à sa hauteur) : les stats restent en face, visibles. */
        const val PORTRAIT_RATIO = .72f
        const val CHARM_FPS = 7f
        /** Le portrait refait à cette cadence quand son épée scintille, et la marge laissée autour (en pixels de la bande). */
        const val SPARK_FPS = 30L
        const val SPARK_PAD = 5f
        const val CHARM_MIN = 40f
        const val CHARM_MAX = 80f

        /** Le dessin recadré sur ses pixels pleins : le héros remplit sa case au lieu de flotter dans du vide. */
        fun trim(sprite: PxSprite): PxSprite {
            val p = sprite.px; val w = sprite.w; val h = sprite.h
            var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
            for (y in 0 until h) for (x in 0 until w) if (p[y * w + x] ushr 24 != 0) {
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
            }
            if (x1 < 0) return sprite
            val cw = x1 - x0 + 1; val ch = y1 - y0 + 1
            return PxSprite(cw, ch, IntArray(cw * ch) { p[(y0 + it / cw) * w + x0 + it % cw] })
        }
    }
}
