package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import java.util.Locale

/**
 * Le paysage d'un monde, comme dans la bande : son décor, son boss et ses monstres, et le héros s'il s'y
 * trouve. Un monde encore fermé reste dans l'ombre, sous un cadenas.
 */
@SuppressLint("ViewConstructor")
internal class RpgWorldView(context: Context, private val ui: RpgUi, private val backdrop: RpgBackdrop) : View(context) {
    private val pixel = Paint().apply { isFilterBitmap = false }
    private val veil = Paint().apply { color = 0x99000000.toInt() }
    private val src = Rect()
    private val dst = Rect()
    private var world = 0
    private var open = false
    private var here = false
    private var state: RpgState? = null
    private var bitmap: Bitmap? = null

    fun bind(world: Int, state: RpgState) {
        this.world = world; this.state = state
        open = state.unlocked(world); here = world == state.world
        bitmap = null
        invalidate()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthSpec), HEIGHT * ui.pixel)

    private fun render(): Bitmap? {
        val st = state ?: return null
        val k = ui.pixel
        val gw = (width + k - 1) / k
        if (gw <= 0) return null
        val s = PxScreen(gw, HEIGHT, HEIGHT)
        val ground = HEIGHT - 10
        backdrop.draw(s, world, gw, HEIGHT, ground, world * 131f, 0f)
        if (open) {
            // Le boss au fond à droite, ses monstres devant lui ; le héros leur fait face s'il est dans ce monde.
            val left = if (here) 50 else 4
            var x = gw - 3
            for (foe in LINE) {
                val look = ui.art.foe(world, foe, st.floors[world], small = true, turn = st.bossTurns[world])
                val anim = look.anim
                x -= anim.restW
                if (x < left) break
                if (look.lift < 20) s.shade(x + 2, ground + 1, anim.restW - 4, 2, PxPal.MAROON, 2)
                anim.put(s, anim.frames[0], x + anim.restW / 2, ground + 1 - look.lift)
                x -= 4
            }
            if (here) {
                s.shade(16, ground + 1, 16, 2, PxPal.MAROON, 2)
                HeroPainter.stand(s, ui.art.hero(st), 24, ground)
            }
        }
        return Bitmap.createBitmap(s.buf, 0, gw, gw, HEIGHT, Bitmap.Config.ARGB_8888)
    }

    override fun onDraw(canvas: Canvas) {
        val k = ui.pixel
        val b = bitmap?.takeIf { it.width == (width + k - 1) / k } ?: render()?.also { bitmap = it } ?: return
        src.set(0, 0, b.width, b.height); dst.set(0, 0, b.width * k, b.height * k)
        canvas.drawBitmap(b, src, dst, pixel)
        if (open) return
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), veil)
        val lock = ui.bitmap(ui.art.sprite("lock", 2))
        val lk = k * 2
        val x = (width - lock.width * lk) / 2; val y = (height - lock.height * lk) / 2
        src.set(0, 0, lock.width, lock.height); dst.set(x, y, x + lock.width * lk, y + lock.height * lk)
        canvas.drawBitmap(lock, src, dst, pixel)
    }

    private companion object {
        /** Hauteur du paysage, en pixels du jeu. */
        const val HEIGHT = 72
        /** Dans quel ordre les monstres se rangent, de la droite vers la gauche. */
        val LINE = arrayOf(RpgFoe.KING, RpgFoe.BOAR, RpgFoe.SLIME, RpgFoe.WASP, RpgFoe.SHROOM)
    }
}

/**
 * La carte des mondes : une tuile par monde, son paysage au-dessus, son nom, l'étage atteint et son minerai
 * dessous. Toucher un monde ouvert y envoie le héros et referme le panneau ([close]) ; un monde fermé montre
 * ce qui l'ouvre (le boss de l'étage 100 du précédent).
 */
internal class RpgWorldPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                            private val close: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_worlds)
    private val stats = ui.res.getStringArray(R.array.rpg_stats)

    /** Un bonus en pour cent : un chiffre après la virgule tant qu'il est petit. */
    private fun bonus(v: Double): String = String.format(Locale.getDefault(), if (v < 100.0) "%.1f" else "%.0f", v)
    private val backdrop = RpgBackdrop(art)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    private fun tile(world: Int): View {
        val s = engine.state
        val open = s.unlocked(world)
        val here = world == s.world
        val tile = ui.column().apply {
            // Le paysage est rogné aux coins arrondis de la tuile ; le cadre se dessine par-dessus.
            background = ui.surface(if (here) palette.cellHighlight else palette.raised, 12f)
            clipToOutline = true
            foreground = ui.surface(0, 12f, if (here) palette.accent else palette.outline, if (here) 2f else 1f)
        }
        tile.addView(RpgWorldView(activity, ui, backdrop).apply { bind(world, s) }, LinearLayout.LayoutParams(fill, wrap))
        val caption = ui.row().apply { setPadding(px(10f), px(5f), px(10f), px(2f)) }
        caption.addView(ui.label(14f, if (open) palette.text else palette.secondary, bold = true).apply { text = names[world]; maxLines = 1 })
        // L'élément de ses monstres, puis celui de son second boss quand c'est une machine de foudre.
        val element = RpgRules.worldElement(world)
        if (element != 0) {
            val elements = ui.res.getStringArray(R.array.rpg_elements)
            fun icon(e: Int) = caption.addView(RpgPixelView(activity, art.element(e)).apply { contentDescription = elements[e] },
                LinearLayout.LayoutParams(px(22f), px(22f)).apply { leftMargin = px(5f) })
            icon(element)
            if (RpgRules.mechaBoss(world, second = true)) icon(com.Atom2Universe.app.crypto.rpg.engine.RpgElement.BOLT.ordinal)
        }
        caption.addView(ui.label(12f, palette.secondary).apply {
            text = if (open) activity.getString(R.string.rpg_floor, s.floors[world])
            else activity.getString(R.string.rpg_join2, names[world - 1], activity.getString(R.string.rpg_floor, RpgWorld.GATE))
            maxLines = 1
            setPadding(px(8f), 0, px(6f), 0)
        }, LinearLayout.LayoutParams(0, wrap, 1f))
        if (open) {
            if (!here) tile.setOnClickListener {
                if (engine.travel(world)) onChanged()
                close()
            }
        }
        tile.addView(caption)
        // Ce que ce monde entraîne chez le héros : son niveau ici et ce qu'il y a gagné (un monde fermé dit seulement quoi).
        val stat = stats[RpgWorld.ALL[world].stat.ordinal]
        tile.addView(ui.label(12f, palette.secondary).apply {
            text = if (!open) stat else activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_item_level, s.levels[world]),
                activity.getString(if (RpgWorld.ALL[world].flat) R.string.rpg_points_line else R.string.rpg_bonus_line,
                    bonus(RpgRules.worldBonus(RpgWorld.ALL[world], s.levels[world])), stat))
            maxLines = 1
            setPadding(px(10f), 0, px(10f), px(6f))
        })
        if (open && s.skins.isNotEmpty()) tile.addView(decor(world), LinearLayout.LayoutParams(fill, wrap))
        return tile
    }

    private val skinNames = ui.res.getStringArray(R.array.rpg_skins)

    /**
     * Le décor que la bande montre dans ce monde : « Alterner » (le décor de base et les décors gagnés dont ce monde est
     * le thème, à tour de rôle), « Classique » (celui de base), ou n'importe quel décor gagné, d'où qu'il vienne.
     */
    private fun decor(world: Int): View {
        val s = engine.state
        val won = RpgSkins.KEYS.indices.filter { RpgSkins.KEYS[it] in s.skins }
        val labels = listOf(activity.getString(R.string.rpg_skin_alternate), activity.getString(R.string.rpg_skin_classic)) +
            won.map { skinNames.getOrElse(it) { RpgSkins.KEYS[it] } }
        val values = listOf(RpgRules.SKIN_ALTERNATE, RpgRules.SKIN_CLASSIC) + won.map { RpgSkins.KEYS[it] }
        val row = ui.row().apply { setPadding(px(10f), 0, px(10f), px(8f)) }
        row.addView(ui.label(12f, palette.secondary).apply { text = activity.getString(R.string.rpg_skin_label); maxLines = 1; setPadding(0, 0, px(8f), 0) })
        row.addView(KitDropdown.create(activity, palette, labels, { values.indexOf(s.skinPick[world]).coerceAtLeast(0) }) {
            s.skinPick[world] = values[it]
            onChanged()
        })
        return row
    }

    override fun refresh() {
        list.removeAllViews()
        // Deux tuiles par rangée quand la page est large, une seule sinon.
        val perRow = if (ui.wide) 2 else 1
        var line = ui.row()
        for (world in RpgWorld.ALL.indices) {
            if (world % perRow == 0) {
                line = ui.row().apply { isBaselineAligned = false }
                list.addView(line, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(if (world == 0) 0f else 6f) })
            }
            line.addView(tile(world), LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(if (world % perRow == 0) 0f else 6f) })
        }
    }
}
