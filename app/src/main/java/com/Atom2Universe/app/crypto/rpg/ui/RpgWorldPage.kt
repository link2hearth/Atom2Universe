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
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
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
        // Les couches du décor sous la bande, posées dessous avant les personnages.
        if (backdrop.deck.count > 0) {
            val out = IntArray(gw * HEIGHT)
            backdrop.deck.paint(out, gw, HEIGHT, 1)
            RpgDeck.lay(out, gw, HEIGHT, 1, s, 1)
            System.arraycopy(out, 0, s.buf, 0, out.size)
        }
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
 * La case du roulement des décors, posée sur la tuile du monde où l'on se bat : cochée, le décor de ce monde passe
 * dans la bande à son tour, comme les paysages cochés dessous. Même dessin que la case des paysages ([RpgSkinTile]).
 */
@SuppressLint("ViewConstructor")
internal class RpgTurnCheck(context: Context, private val ui: RpgUi) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val box = android.graphics.RectF()
    var checked = false
        set(v) { if (field != v) { field = v; invalidate() } }

    override fun onDraw(canvas: Canvas) {
        val m = ui.px(4f).toFloat()
        box.set(m, m, width - m, height - m)
        val r = ui.px(5f).toFloat()
        val palette = ui.palette
        fill.color = if (checked) palette.accent else 0x99000000.toInt()
        canvas.drawRoundRect(box, r, r, fill)
        line.color = if (checked) palette.accent else 0xFFFFFFFF.toInt()
        line.strokeWidth = ui.px(1.5f).toFloat()
        canvas.drawRoundRect(box, r, r, line)
        if (!checked) return
        line.color = palette.onAccent; line.strokeWidth = ui.px(2.5f).toFloat()
        val s = box.width()
        canvas.drawLine(box.left + s * .24f, box.top + s * .52f, box.left + s * .43f, box.top + s * .71f, line)
        canvas.drawLine(box.left + s * .43f, box.top + s * .71f, box.left + s * .78f, box.top + s * .3f, line)
    }
}

/**
 * La carte des mondes : une tuile par monde, son paysage au-dessus, son nom, l'étage atteint et son minerai
 * dessous. Toucher un monde ouvert y envoie le héros et referme le panneau ([close]) ; un monde fermé montre
 * ce qui l'ouvre (le boss de l'étage 100 du précédent).
 */
internal class RpgWorldPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit,
                            private val close: () -> Unit,
                            /** Vrai sous l'onglet des mondes ([RpgMapPage]) : la tuile du monde en cours porte la case du roulement. */
                            private val turns: Boolean = false) : RpgPage {
    private var turnCheck: RpgTurnCheck? = null

    /** La case du roulement suit la partie (« tout cocher » des paysages) sans refaire la page. */
    fun mark() { turnCheck?.checked = RpgRules.SKIN_WORLD in engine.state.skinTurns }

    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_worlds)
    private val stats = ui.res.getStringArray(R.array.rpg_stats)

    /** Un bonus en pour cent : un chiffre après la virgule tant qu'il est petit. */
    private fun bonus(v: Double): String = String.format(Locale.getDefault(), if (v < 100.0) "%.1f" else "%.0f", v)
    private val backdrop = RpgBackdrop(art)
    /** Les tuiles des mondes ; la page des mondes ([RpgMapPage]) les pose en tête, au-dessus des paysages. */
    val list = ui.column()
    override val view by lazy { ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false } }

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
        val picture = RpgWorldView(activity, ui, backdrop).apply { bind(world, s) }
        if (here && turns) {
            // Le monde où l'on se bat : sa case du roulement en haut à droite ; un toucher ailleurs montre son décor tout de suite.
            val frame = android.widget.FrameLayout(activity)
            frame.addView(picture, android.widget.FrameLayout.LayoutParams(fill, wrap))
            val check = RpgTurnCheck(activity, ui).apply {
                checked = RpgRules.SKIN_WORLD in s.skinTurns
                contentDescription = activity.getString(R.string.rpg_skin_turns)
                setOnClickListener {
                    engine.setSkinTurn(RpgRules.SKIN_WORLD, RpgRules.SKIN_WORLD !in engine.state.skinTurns)
                    onChanged()
                }
            }
            turnCheck = check
            frame.addView(check, android.widget.FrameLayout.LayoutParams(px(34f), px(34f), android.view.Gravity.TOP or android.view.Gravity.END))
            tile.addView(frame, LinearLayout.LayoutParams(fill, wrap))
            tile.setOnClickListener { if (engine.showSkin(RpgRules.SKIN_WORLD)) onChanged() }
        } else tile.addView(picture, LinearLayout.LayoutParams(fill, wrap))
        val caption = ui.row().apply { setPadding(px(10f), px(5f), px(10f), px(2f)) }
        caption.addView(ui.label(14f, if (open) palette.text else palette.secondary, bold = true).apply { text = names[world]; maxLines = 1 })
        // L'œuf du monde : le même qu'en haut de la bande quand on y est, et que sur les pièces qu'on y trouve.
        caption.addView(RpgPixelView(activity, art.zoneIcon(world)).apply { contentDescription = names[world] },
            LinearLayout.LayoutParams(px(22f), px(22f)).apply { leftMargin = px(5f) })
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
        return tile
    }

    override fun refresh() {
        list.removeAllViews()
        turnCheck = null
        // Deux tuiles par rangée quand la page est large, une seule sinon.
        val perRow = if (ui.wide) 2 else 1
        var line = ui.row()
        // Seulement les mondes ouverts : ceux qui restent fermés sont cachés (sa demande, 25/11/2026).
        val open = RpgWorld.ALL.indices.filter { engine.state.unlocked(it) }
        for ((i, world) in open.withIndex()) {
            if (i % perRow == 0) {
                line = ui.row().apply { isBaselineAligned = false }
                list.addView(line, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(if (i == 0) 0f else 6f) })
            }
            line.addView(tile(world), LinearLayout.LayoutParams(0, wrap, 1f).apply { leftMargin = px(if (i % perRow == 0) 0f else 6f) })
        }
        // Une rangée incomplète garde des tuiles de la même largeur.
        if (open.size % perRow != 0) line.addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f).apply { leftMargin = px(6f) })
    }
}
