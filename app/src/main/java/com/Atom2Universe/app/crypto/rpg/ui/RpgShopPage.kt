package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgChest
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.pixel.PxScreen

/**
 * La scène des coffres, dans la page : [RpgChestScene] agrandie d'un facteur entier, qui s'anime tant qu'elle est à
 * l'écran. Un toucher passe l'animation en cours. [onRevealed] : le contenu vient de sortir du coffre.
 */
@SuppressLint("ViewConstructor")
internal class RpgChestView(context: Context, val scene: RpgChestScene, private val onRevealed: () -> Unit) : View(context) {
    private val paint = Paint().apply { isFilterBitmap = false }
    private val src = Rect()
    private val dst = Rect()
    private var screen: PxScreen? = null
    private var bitmap: Bitmap? = null
    /** La couche fine de la scène (une pierre runique), posée par-dessus. */
    private var fineBitmap: Bitmap? = null
    /** La couche de dessous (le caveau et le dragon de l'antre), posée avant la scène. */
    private var backBitmap: Bitmap? = null
    private var last = 0L
    private var told = true

    init { setOnClickListener { scene.skip() } }

    /** Un coffre vient d'être ouvert : [onRevealed] sera rappelé quand son contenu se montrera. */
    fun arm() { told = false }

    /** Le zoom : environ 210 pixels de jeu dans la largeur, quel que soit l'écran. */
    private fun zoom(width: Int): Int = (width / 210).coerceAtLeast(2)

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = getDefaultSize(suggestedMinimumWidth, widthSpec)
        setMeasuredDimension(w, RpgChestScene.HEIGHT * zoom(w))
    }

    override fun onDraw(canvas: Canvas) {
        val k = zoom(width)
        val gw = (width + k - 1) / k
        if (gw <= 0) return
        val s = screen?.takeIf { it.w == gw } ?: PxScreen(gw, RpgChestScene.HEIGHT, RpgChestScene.HEIGHT).also {
            screen = it; bitmap = Bitmap.createBitmap(gw, RpgChestScene.HEIGHT, Bitmap.Config.ARGB_8888)
        }
        val b = bitmap ?: return
        val now = System.nanoTime()
        val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, .1f)
        last = now
        scene.step(dt)
        scene.draw(s)
        dst.set(0, 0, gw * k, RpgChestScene.HEIGHT * k)
        val under = scene.back
        if (scene.backed && under != null) {
            val ub = backBitmap?.takeIf { it.width == under.w && it.height == under.h }
                ?: Bitmap.createBitmap(under.w, under.h, Bitmap.Config.ARGB_8888).also { backBitmap = it }
            ub.setPixels(under.buf, 0, under.w, 0, 0, under.w, under.h)
            src.set(0, 0, under.w, under.h)
            canvas.drawBitmap(ub, src, dst, paint)
        }
        b.setPixels(s.buf, 0, gw, 0, 0, gw, RpgChestScene.HEIGHT)
        src.set(0, 0, gw, RpgChestScene.HEIGHT)
        canvas.drawBitmap(b, src, dst, paint)
        val f = scene.fine
        if (scene.layered && f != null) {
            val fb = fineBitmap?.takeIf { it.width == f.w && it.height == f.h }
                ?: Bitmap.createBitmap(f.w, f.h, Bitmap.Config.ARGB_8888).also { fineBitmap = it }
            fb.setPixels(f.buf, 0, f.w, 0, 0, f.w, f.h)
            src.set(0, 0, f.w, f.h)
            canvas.drawBitmap(fb, src, dst, paint)
        }
        if (!told && scene.revealed) { told = true; post(onRevealed) }
        postInvalidateOnAnimation()
    }
}

/**
 * La boutique : des coffres à acheter avec l'or. La scène en haut montre le coffre et l'ouvre ; dessous, ce qu'il
 * contenait, puis l'emplacement visé (un seul bouton qui déroule : n'importe lequel, ou l'un des huit), le prix et
 * le bouton pour ouvrir. Rouvrir pendant l'animation la passe : on peut enchaîner les coffres aussi vite qu'on veut.
 */
internal class RpgShopPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                           private val onHelp: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val res = ui.res
    private val rarities = res.getStringArray(R.array.rpg_rarities)
    private val slots = res.getStringArray(R.array.rpg_slots)
    /** Le nom de chaque dessin, emplacement par emplacement, dans l'ordre des dessins (voir [RpgArt.designIndex]). */
    private val names = arrayOf(res.getStringArray(R.array.rpg_item_names_0), res.getStringArray(R.array.rpg_item_names_1),
        res.getStringArray(R.array.rpg_item_names_2), res.getStringArray(R.array.rpg_item_names_3), res.getStringArray(R.array.rpg_item_names_4),
        res.getStringArray(R.array.rpg_item_names_5), res.getStringArray(R.array.rpg_item_names_6), res.getStringArray(R.array.rpg_item_names_7))

    /** L'emplacement visé : -1, n'importe lequel. */
    private var target = -1
    /** Le dernier coffre ouvert, et vrai tant que son contenu n'est pas encore sorti. */
    private var chest: RpgChest? = null
    private var hidden = false

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    private val purse = ui.flow()
    private var purseKey = ""
    private val scene = RpgChestView(activity, RpgChestScene(art)) { hidden = false; result() }
    private val found = ui.row().apply { minimumHeight = px(30f) }
    private val cost = ui.row()
    private val openButton = ui.button(activity.getString(R.string.rpg_shop_open), main = true) { open() }
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    init {
        // L'aide du jeu à gauche ; ce que le joueur possède, à droite.
        val top = ui.row()
        top.addView(ui.chip(activity.getString(R.string.rpg_help_symbol)) { onHelp() }.apply { contentDescription = activity.getString(R.string.rpg_help) })
        top.addView(purse, LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(10f) })
        list.addView(top)
        // La scène est rognée aux coins arrondis de son cadre.
        val frame = ui.column().apply {
            background = ui.surface(palette.raised, 12f); clipToOutline = true
            foreground = ui.surface(0, 12f, palette.outline)
        }
        frame.addView(scene, LinearLayout.LayoutParams(fill, wrap))
        list.addView(frame, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
        list.addView(found, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
        // Les commandes, posées à droite : l'emplacement visé, le prix, le bouton.
        val bar = ui.row(Gravity.CENTER_VERTICAL or Gravity.END)
        bar.addView(KitDropdown.create(activity, palette, listOf(activity.getString(R.string.rpg_select_all)) + slots, { target + 1 }) {
            target = it - 1; price()
        })
        bar.addView(cost)
        ui.add(bar, openButton, 10f)
        list.addView(bar, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f) })
    }

    private fun itemName(item: RpgItem): String = names[item.slot.ordinal].getOrElse(art.designIndex(item)) { slots[item.slot.ordinal] }

    private fun open() {
        val got = engine.openChest(target) ?: return
        chest = got; hidden = true
        // Une pièce ou une pierre runique garde ses pixels fins : elle se pose sur la couche fine de la scène.
        when (got.lot) {
            RpgChest.ITEM -> scene.scene.show(art.icon(got.item!!), got.rarity, fine = true)
            RpgChest.RUNE -> scene.scene.show(art.rune(got.rune), got.rarity, fine = true)
            RpgChest.ORE -> scene.scene.show(art.sprite("ore", 2), got.rarity)
            RpgChest.DUST -> scene.scene.show(art.sprite("dust", 2), got.rarity)
            else -> scene.scene.show(art.sprite("food", 2), got.rarity)
        }
        scene.arm()
        result(); price()
        onChanged()
    }

    /** Ce que le dernier coffre contenait : rien tant qu'il n'est pas sorti du coffre. */
    private fun result() {
        found.removeAllViews()
        val got = chest?.takeUnless { hidden } ?: return
        val item = got.item
        if (item == null) {
            val icon = when (got.lot) { RpgChest.ORE -> art.ore(); RpgChest.DUST -> art.sprite("dust"); RpgChest.RUNE -> art.rune(got.rune); else -> art.food() }
            found.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(22f), px(22f)))
            // Une pierre runique se nomme par ce qu'elle donne (« Rune +10 »), un lot par sa quantité.
            val words = if (got.lot == RpgChest.RUNE) activity.getString(R.string.rpg_rune_name, RpgRules.RUNE_LEVELS[got.rune]) else activity.getString(R.string.rpg_reward, got.amount)
            found.addView(ui.label(15f, if (got.lot == RpgChest.RUNE) RpgArt.rarityColor(got.rarity) else palette.text, bold = true).apply { text = words; setPadding(px(5f), 0, 0, 0) })
            return
        }
        val color = RpgArt.rarityColor(got.rarity)
        found.addView(View(activity).apply { background = ui.surface(color, 5f) }, LinearLayout.LayoutParams(px(10f), px(10f)))
        found.addView(ui.label(15f, palette.text, bold = true).apply { text = itemName(item); maxLines = 1; setPadding(px(7f), 0, px(8f), 0) })
        found.addView(ui.label(13f, palette.secondary).apply { text = rarities[got.rarity]; maxLines = 1 })
        // Meilleure que celle portée : la même flèche verte que dans le sac.
        if (got.better) found.addView(RpgPixelView(activity, art.sprite("up")), LinearLayout.LayoutParams(px(18f), px(18f)).apply { leftMargin = px(6f) })
    }

    private fun price() {
        val enough = engine.canOpenChest(target)
        cost.removeAllViews()
        ui.price(cost, art.sprite("coin"), ui.format.short(engine.chestPrice(target)), enough)
        openButton.alpha = if (enough) 1f else .4f
    }

    override fun refresh() {
        purseKey = ""
        tick()
    }

    override fun tick() {
        val key = ui.resourceKey(engine.state)
        if (key == purseKey) return
        purseKey = key
        ui.fillResources(purse, engine.state)
        price()
    }
}
