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
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgChest
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.games.pixel.PxScreen
import kotlin.random.Random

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

    private var downX = 0f
    private var downY = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) { downX = event.x; downY = event.y }
        return super.onTouchEvent(event)
    }

    /** Le dernier toucher est-il tombé sur le lot sorti du coffre ([RpgChestScene.lotZone]) ? */
    fun touchedLot(): Boolean {
        val k = zoom(width)
        return width > 0 && scene.lotZone(downX / k, downY / k, (width + k - 1) / k)
    }

    /** Le point du dernier toucher, en points de la vue (pour y poser une bulle). */
    fun touchPoint(): Rect = Rect(downX.toInt(), downY.toInt(), downX.toInt(), downY.toInt())

    /** Le dernier toucher est-il tombé sur le coffre ou sur son prix ([RpgChestScene.chestZone]) ? */
    fun touchedChest(): Boolean {
        val k = zoom(width)
        return width > 0 && scene.chestZone(downX / k, downY / k, (width + k - 1) / k)
    }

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
 * contenait, puis les huit emplacements à cocher (comme les cases de la fiche du héros : la pièce de chacun vient
 * pour l'un des cochés). Toucher la scène ouvre un coffre, son prix est dessous. Pendant la roulette, ouvrir et secouer ne font rien
 * (toucher la scène la passe).
 */
internal class RpgShopPage(private val ui: RpgUi, private val engine: RpgEngine, inner: Int, private val onChanged: () -> Unit,
                           private val describe: (RpgItem) -> View, private val onHelp: () -> Unit) : RpgPage {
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

    /** Les cases des huit emplacements : sur une rangée si la page est assez large, sinon sur deux (comme la fiche du héros). */
    private val columns = (inner / ui.px(58f)).coerceIn(4, 8)
    private val tileSize = inner / columns
    private val aimBox = ui.column()
    /** Le dernier coffre ouvert, et vrai tant que son contenu n'est pas encore sorti. */
    private var chest: RpgChest? = null
    private var hidden = false
    /** Le dernier décor sorti d'une boule à paysage (rang dans [RpgSkins.KEYS]), ou -1. */
    private var won = -1
    private val skinNames = ui.res.getStringArray(R.array.rpg_skins)

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    private val purse = ui.flow()
    private var purseKey = ""
    private val scene = RpgChestView(activity, RpgChestScene(art)) { unveil() }
    /**
     * Le façonnage (29/11/2026, sa demande : une tuile-bouton par rareté, plus de liste déroulante) : une tuile par
     * rareté dont on a des éclats, avec l'éclat payé et son compteur (ce qu'on a / le prix), mis à jour dès qu'on coche
     * ou décoche un emplacement. La toucher façonne cette rareté ; pâle quand les éclats manquent (le toucher ne fait rien).
     */
    private val forgeBar = ui.row(Gravity.CENTER)
    /** La tuile de chaque rareté façonnable (de la Peu commune à la Mythique), et son compteur. */
    private val forgeTiles = arrayOfNulls<LinearLayout>(RpgRarity.ALL.size)
    private val forgeCounts = arrayOfNulls<TextView>(RpgRarity.ALL.size)
    /** Les boules à paysage : leur image, combien il y en a, le bouton qui en secoue une. Cachée sans boule. */
    private val globeBar = ui.row(Gravity.CENTER_VERTICAL or Gravity.END)
    private val globeCount = ui.label(14f, palette.text, bold = true)
    private val shakeButton = ui.button(activity.getString(R.string.rpg_globe_shake), main = true) { shakeGlobe() }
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
        // Le coffre et son prix sont le bouton (29/11/2026, sa demande) : les toucher l'ouvre ; toucher la scène passe la roulette en cours.
        // Son prix est écrit dans le décor, sous l'estrade ([RpgChestScene.price]).
        scene.setOnClickListener {
            when {
                hidden || scene.scene.busy -> scene.scene.skip()
                scene.touchedLot() -> lotBubble()
                scene.touchedChest() -> open()
            }
        }
        scene.scene.font = com.Atom2Universe.app.games.pixel.PxFont.load(activity.assets)
        // Les emplacements à cocher.
        list.addView(aimBox, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = px(6f); gravity = Gravity.CENTER_HORIZONTAL })
        buildAims()
        // Le façonnage, sous les coffres : les mêmes emplacements cochés, payé en éclats ; une tuile par rareté.
        val ink = { r: Int -> com.Atom2Universe.app.games.kit.KitPalette.ensureContrast(RpgArt.rarityColor(r), palette.raised, 4.5) }
        val forgeWidth = inner / (RpgRarity.ALL.size - 1)
        for (target in 1 until RpgRarity.ALL.size) {
            val count = ui.label(12f, palette.text, bold = true).apply { maxLines = 1; setPadding(px(3f), 0, 0, 0) }
            val cost = ui.row(Gravity.CENTER).apply {
                addView(RpgPixelView(activity, RpgArt.shard(target - 1)), LinearLayout.LayoutParams(px(16f), px(16f)))
                addView(count)
            }
            val tile = ui.column().apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(px(4f), px(6f), px(4f), px(6f))
                background = ui.surface(palette.raised, 12f, RpgArt.rarityColor(target), 2f)
                contentDescription = activity.getString(R.string.rpg_forge) + " " + rarities[target]
                // Le nom de la rareté obtenue, à sa couleur ; il rapetisse pour tenir dans la tuile.
                addView(ui.label(12f, ink(target), bold = true).apply {
                    text = rarities[target]; maxLines = 1; gravity = Gravity.CENTER
                    setAutoSizeTextTypeUniformWithConfiguration(7, (12f * ui.big).toInt(), 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                }, LinearLayout.LayoutParams(fill, px(18f)))
                addView(cost, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = px(3f) })
                setOnClickListener { forge(target) }
            }
            forgeTiles[target] = tile; forgeCounts[target] = count
            forgeBar.addView(tile, LinearLayout.LayoutParams(forgeWidth - px(6f), wrap).apply { leftMargin = px(3f); rightMargin = px(3f) })
        }
        list.addView(forgeBar, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })
        // Sous les coffres, les boules à paysage : une secousse, un décor pas encore gagné.
        globeBar.addView(RpgPixelView(activity, art.globe().frames[0]), LinearLayout.LayoutParams(px(26f), px(28f)))
        globeBar.addView(globeCount.apply { setPadding(px(3f), 0, 0, 0) })
        ui.add(globeBar, shakeButton, 10f)
        list.addView(globeBar, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(6f) })
        globes()
    }

    /**
     * Les huit emplacements, chacun avec la pièce que porte le héros choisi : un toucher le coche ou le décoche ; le
     * dernier coché reste coché (le toucher ne fait rien).
     */
    private fun buildAims() {
        val s = engine.state
        aimBox.removeAllViews()
        val perRow = if (columns >= RpgSlot.ALL.size) RpgSlot.ALL.size else RpgSlot.ALL.size / 2
        var line = ui.row(Gravity.TOP)
        for ((at, slot) in RpgSlot.SHOWN.withIndex()) {
            if (at % perRow == 0) { line = ui.row(Gravity.TOP); aimBox.addView(line) }
            val on = s.chestAim[slot.ordinal]
            val cell = ui.column().apply { gravity = Gravity.CENTER_HORIZONTAL }
            cell.addView(RpgTile(activity, ui).apply {
                bind(s.equippedIn(slot), false, false, picked = on)
                contentDescription = slots[slot.ordinal]
                setOnClickListener { if (engine.aimChest(slot, !on)) { buildAims(); price() } }
            }, LinearLayout.LayoutParams(tileSize, tileSize))
            cell.addView(ui.label(11f, if (on) palette.ink else palette.tertiary, on).apply { text = slots[slot.ordinal]; gravity = Gravity.CENTER; maxLines = 1 })
            line.addView(cell, LinearLayout.LayoutParams(tileSize, wrap))
        }
    }

    /** La rangée des boules : visible seulement s'il y en a. */
    private fun globes() {
        val n = engine.state.globes
        globeBar.visibility = if (n > 0) View.VISIBLE else View.GONE
        globeCount.text = activity.getString(R.string.rpg_rune_count, n)
    }

    /** Secoue une boule : la scène la montre, et le décor gagné se nomme quand il s'est déplié. */
    private fun shakeGlobe() {
        if (hidden) return
        val skin = engine.shakeGlobe()
        if (skin < 0) return
        chest = null; won = skin; hidden = true
        scene.scene.showGlobe(art.globe(), RpgSkinThumbs.of(activity).sprite(RpgSkins.KEYS[skin]))
        scene.arm()
        globes(); price()
        onChanged()
    }

    private fun itemName(item: RpgItem): String = names[item.slot.ordinal].getOrElse(art.designIndex(item)) { slots[item.slot.ordinal] }

    /** Le lot vient de se fixer : la bande s'éclaire à sa couleur ; le toucher ouvre sa bulle ([lotBubble]). */
    private fun unveil() {
        if (hidden) chest?.let { engine.announce(it) }
        hidden = false; price()
    }

    private fun open() {
        // Pendant la roulette, le bouton ne fait rien : le lot doit d'abord sortir.
        if (hidden) return
        // Les chances du coffre, lues avant de l'ouvrir (l'ouverture fait avancer les garanties).
        val shares = RpgRules.chestShares(engine.state)
        val got = engine.openChest() ?: return
        chest = got; hidden = true; won = -1
        val decoys = decoys()
        val icon = when (got.lot) {
            RpgChest.ITEM -> art.icon(got.item!!)
            RpgChest.RUNE -> art.rune(got.rune)
            RpgChest.SCROLL -> art.scroll()
            RpgChest.ORE -> art.ore()
            else -> art.dust()
        }
        scene.scene.show(icon, got.rarity, decoys, shares)
        scene.arm()
        price()
        onChanged()
    }

    /**
     * La roulette mêle au lot des dessins de pièces au hasard (tous tombent dès l'étage 1), des seuls emplacements cochés
     * (tous si aucun) : ce qui défile peut vraiment sortir.
     */
    private fun decoys(): List<com.Atom2Universe.app.games.pixel.PxSprite> {
        val s = engine.state
        val aimed = RpgSlot.ALL.filter { s.chestAim[it.ordinal] }.ifEmpty { RpgSlot.ALL.toList() }
        return List(DECOYS) { art.designIcon(aimed[Random.nextInt(aimed.size)], Random.nextInt(RpgWorld.ALL.size), Random.nextInt(1000)) }
    }

    /** Le façonnage : la même roulette que le coffre, qui sort à coup sûr une pièce de la rareté [target]. */
    private fun forge(target: Int) {
        if (hidden) return
        val got = engine.forge(target) ?: return
        chest = got; hidden = true; won = -1
        // Le façonnage sort à coup sûr la rareté visée : toutes les cartes sont de sa couleur.
        scene.scene.show(art.icon(got.item!!), got.rarity, decoys(),
            FloatArray(RpgRarity.ALL.size).also { it[got.rarity] = 1f })
        scene.arm()
        price()
        onChanged()
    }

    /**
     * La bulle du lot sorti, sous le doigt (29/11/2026, sa demande : plus de ligne sous la scène) : son nom, sa rareté,
     * et pour une pièce son emplacement, son niveau, son set, la flèche verte si elle est meilleure ; pour un décor, de
     * quoi le montrer tout de suite sur la bande.
     */
    private fun lotBubble() {
        // Cerclée de la couleur de la rareté du lot ; un décor (boule à paysage) n'en a pas : la couleur d'accent.
        val edge = chest?.takeIf { won < 0 }?.let { RpgArt.rarityColor(it.rarity) } ?: palette.accent
        val box = ui.column().apply {
            background = ui.surface(palette.raised, 14f, edge, 2f)
            setPadding(px(12f), px(8f), px(12f), px(10f))
        }
        val found = ui.row()
        fillResult(found)
        if (found.childCount == 0) return
        box.addView(found)
        // Une pièce : son emplacement, puis tout ce qu'elle vaut, comme sur la fiche du héros (stat comparée à la pièce
        // portée, niveau, affixes et leurs pastilles, pouvoirs, set).
        chest?.item?.takeIf { won < 0 }?.let { item ->
            box.addView(ui.label(12f, palette.secondary).apply { text = slots[item.slot.ordinal]; setPadding(0, px(2f), 0, 0) })
            box.addView(describe(item), LinearLayout.LayoutParams(px(280f), wrap).apply { topMargin = px(4f) })
        }
        ui.bubble(box, scene, scene.touchPoint())
    }

    /** Ce que le dernier coffre contenait, en une ligne : rien tant qu'il n'est pas sorti du coffre. */
    private fun fillResult(found: LinearLayout) {
        if (won >= 0 && !hidden) {
            // Le décor gagné : son nom, et de quoi le montrer tout de suite sur la bande.
            val key = RpgSkins.KEYS[won]
            found.addView(ui.label(15f, palette.text, bold = true).apply {
                text = skinNames.getOrElse(won) { key }; maxLines = 1; setPadding(0, 0, px(8f), 0)
            }, LinearLayout.LayoutParams(0, wrap, 1f))
            if (engine.state.skinNow != key) {
                lateinit var show: View
                show = ui.button(activity.getString(R.string.rpg_skin_show), size = 13f, pad = 13f) {
                    if (engine.showSkin(key)) { show.visibility = View.GONE; onChanged() }
                }
                ui.add(found, show)
            }
            return
        }
        val got = chest?.takeUnless { hidden } ?: return
        val item = got.item
        if (item == null) {
            val icon = when (got.lot) {
                RpgChest.ORE -> art.ore(); RpgChest.RUNE -> art.rune(got.rune); RpgChest.SCROLL -> art.scroll(); else -> art.dust()
            }
            found.addView(RpgPixelView(activity, icon), LinearLayout.LayoutParams(px(22f), px(22f)))
            // Une pierre runique se nomme par ce qu'elle donne (« Rune +10 »), un parchemin par son nom, un lot par sa quantité.
            val words = when (got.lot) {
                RpgChest.RUNE -> activity.getString(R.string.rpg_rune_name, RpgRules.RUNE_LEVELS[got.rune])
                RpgChest.SCROLL -> activity.getString(R.string.rpg_scroll)
                else -> activity.getString(R.string.rpg_reward, ui.format.short(got.amount))
            }
            val rare = got.lot == RpgChest.RUNE || got.lot == RpgChest.SCROLL
            found.addView(ui.label(15f, if (rare) RpgArt.rarityColor(got.rarity) else palette.text, bold = true).apply { text = words; setPadding(px(5f), 0, 0, 0) })
            return
        }
        val color = RpgArt.rarityColor(got.rarity)
        found.addView(View(activity).apply { background = ui.surface(color, 5f) }, LinearLayout.LayoutParams(px(10f), px(10f)))
        // Une pièce d'un set s'écrit comme son set.
        found.addView(if (item.set >= 0) RpgSetLabel(activity).apply {
            show(itemName(item), item.set, 16f * ui.big, palette.raised); maxLines = 1
            setPadding(paddingLeft + px(7f), 0, paddingRight + px(8f), 0)
        } else ui.label(15f, palette.text, bold = true).apply { text = itemName(item); maxLines = 1; setPadding(px(7f), 0, px(8f), 0) })
        found.addView(ui.label(13f, palette.secondary).apply { text = rarities[got.rarity]; maxLines = 1 })
        // Meilleure que celle portée : la même flèche verte que dans le sac.
        if (got.better) found.addView(RpgPixelView(activity, art.sprite("up")), LinearLayout.LayoutParams(px(18f), px(18f)).apply { leftMargin = px(6f) })
    }

    private fun price() {
        val enough = engine.canOpenChest()
        scene.scene.price = ui.format.short(engine.chestPrice())
        scene.scene.priceOk = enough
        val s = engine.state
        // Une tuile par rareté dont on a des éclats, sauf celles que le démontage automatique prend (leurs éclats se
        // convertissent tout seuls, [RpgEngine.convertShards]) ; aucune tuile, pas de rangée.
        var any = false
        for (target in 1 until RpgRarity.ALL.size) {
            val tile = forgeTiles[target] ?: continue
            val have = s.shards[target - 1]
            val shown = have > 0 && target > s.autoDismantle
            any = any || shown
            tile.visibility = if (shown) View.VISIBLE else View.GONE
            val forgeable = engine.canForge(target)
            forgeCounts[target]?.apply {
                text = activity.getString(R.string.rpg_progress, ui.format.short(have.toDouble()), engine.forgePrice(target).toString())
                setTextColor(if (forgeable) palette.text else palette.error)
            }
            tile.alpha = if (forgeable && !hidden) 1f else .45f
        }
        forgeBar.visibility = if (any) View.VISIBLE else View.GONE
        shakeButton.alpha = if (hidden) .4f else 1f
    }

    override fun refresh() {
        purseKey = ""
        // Le héros a pu changer de pièce ou de chef de file : les cases montrent ce qu'il porte maintenant.
        buildAims()
        tick()
    }

    override fun tick() {
        // Les éclats ne sont pas dans le détail des ressources : ils changent aussi le prix de la forge.
        val key = ui.resourceKey(engine.state) + engine.state.shards.joinToString(",")
        if (key == purseKey) return
        purseKey = key
        ui.fillResources(purse, engine.state)
        price()
        globes()
    }

    private companion object {
        /** Combien de dessins différents la roulette mêle au lot. */
        const val DECOYS = 16
    }
}
