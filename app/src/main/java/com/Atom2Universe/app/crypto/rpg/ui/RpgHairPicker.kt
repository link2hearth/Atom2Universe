package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.util.ImmersiveDialog
import kotlin.math.sqrt

/**
 * Le coiffeur, ouvert d'un toucher sur le héros de sa fiche. À gauche le héros en grand qui respire ; à droite ses
 * habits complets, le héros en pièces (homme ou femme) en tête ; quand il porte celui-là, ses coupes en bustes
 * suivent dessous et les teintes, en petites billes, apparaissent en bas (sa demande du 30/11/2026 : les autres habits
 * ont leurs cheveux dessinés). Un toucher change tout de suite l'habit, la coupe ou la teinte du héros, sur la fiche
 * comme dans la bande : rien à valider. Un toucher hors de la fenêtre, ou le retour, la referme.
 */
internal class RpgHairPicker(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art

    fun show(who: Int) {
        val s = engine.state
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), ui.px(520f))
        val inner = width - 2 * ui.px(14f)
        val gap = ui.px(10f)
        // Trois coupes par rangée, trois rangées et le haut de la quatrième à la hauteur du héros : on voit que la
        // liste défile (16 coupes : les siennes d'abord, puis celles de l'autre).
        val stageW = (inner * .42f).toInt()
        val tile = (inner - stageW - gap) / K.COLUMNS
        val stageH = (tile * 3.4f).toInt()

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.surface(palette.surface, 20f, palette.accent, 2f)
            setPadding(ui.px(14f), ui.px(14f), ui.px(14f), ui.px(12f))
        }
        val top = ui.row(Gravity.TOP)
        val stage = Stage(activity).apply {
            background = ui.surface(palette.raised, 16f, palette.outline)
            contentDescription = activity.getString(R.string.rpg_hairdresser)
        }
        top.addView(stage, LinearLayout.LayoutParams(stageW, stageH))
        // À droite, d'abord les habits complets (le héros en pièces en tête), puis ses coupes, montrées seulement
        // quand il porte celui-là : les autres habits ont leurs cheveux dessinés.
        val skinGrid = GridLayout(activity).apply { columnCount = K.COLUMNS }
        val grid = GridLayout(activity).apply { columnCount = K.COLUMNS }
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(skinGrid)
            addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        }
        val scroll = ScrollView(activity).apply { isVerticalScrollBarEnabled = false; addView(list) }
        top.addView(scroll, LinearLayout.LayoutParams(0, stageH, 1f).apply { leftMargin = gap })
        root.addView(top)
        // En bas, sur la même ligne : les teintes, puis ♂/♀ à droite, qui passe à l'autre héros (sa demande du
        // 28/11/2026 : il était sur la fiche).
        val bottom = ui.row(Gravity.CENTER_VERTICAL)
        val colors = ui.flow().apply { justifyContent = com.google.android.flexbox.JustifyContent.CENTER }
        bottom.addView(colors, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        lateinit var dialog: ImmersiveDialog
        val symbol = activity.getString(if (who == 0) R.string.rpg_symbol_him else R.string.rpg_symbol_her)
        val switch = ui.chip(symbol) {
            engine.look(1 - who)
            onChanged()
            dialog.dismiss()
            RpgHairPicker(ui, engine, onChanged).show(1 - who)
        }.apply { contentDescription = activity.getString(R.string.rpg_switch_hero) }
        bottom.addView(switch, LinearLayout.LayoutParams(ui.px(38f), ui.px(38f)).apply { leftMargin = ui.px(6f) })
        root.addView(bottom, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(10f) })

        val cells = ArrayList<FrameLayout>()
        val busts = ArrayList<RpgPixelView>()
        val swatches = ArrayList<View>()
        // Les habits complets : une case chacun, le héros en pièces (0, celui qu'on coiffe) en tête.
        val olds = ArrayList<FrameLayout>()
        val oldViews = ArrayList<RpgPixelView>()
        // Tous au choix dès la nouvelle partie, chacun teint par ce qu'il porte.
        val oldSkins = if (who == 0) intArrayOf(0, RpgArt.SKIN_KNIGHT, RpgArt.SKIN_FREE_KNIGHT, RpgArt.SKIN_BANDIT, RpgArt.SKIN_HERO_KNIGHT,
            RpgArt.SKIN_KNIGHT_PACK)
            else intArrayOf(0, RpgArt.SKIN_KNIGHT, RpgArt.SKIN_SHAIA, RpgArt.SKIN_KNIGHT_GIRL)
        val oldNames = if (who == 0) intArrayOf(R.string.rpg_skin_man, R.string.rpg_skin_knight, R.string.rpg_skin_free_knight, R.string.rpg_skin_bandit,
            R.string.rpg_skin_hero_knight, R.string.rpg_skin_steel_knight)
            else intArrayOf(R.string.rpg_skin_woman, R.string.rpg_skin_swordswoman, R.string.rpg_skin_shaia, R.string.rpg_skin_knight_girl)
        fun skin(): Int = s.heroSkin[who]
        fun paintCells() {
            for (k in olds.indices) {
                val on = skin() == oldSkins[k]
                olds[k].background = ui.surface(if (on) palette.cellHighlight else palette.raised, 12f, if (on) palette.accent else palette.outline, if (on) 3f else 1f)
                olds[k].isSelected = on
            }
            for (i in cells.indices) {
                val on = skin() == 0 && i == s.hair[who]
                cells[i].background = ui.surface(if (on) palette.cellHighlight else palette.raised, 12f, if (on) palette.accent else palette.outline, if (on) 3f else 1f)
                cells[i].isSelected = on
            }
            for (i in swatches.indices) {
                val on = i == s.hairColor[who]
                swatches[i].background = if (on) ui.surface(palette.cellHighlight, 40f, palette.accent, 2.5f) else null
                swatches[i].isSelected = on
            }
        }
        fun drawBusts() { for (i in busts.indices) busts[i].sprite = art.hairBust(s, who, i, s.hairColor[who]) }
        fun drawHero() {
            stage.anim = if (skin() != 0) art.hero(s, who).idle else art.hairLook(s, who, s.hair[who], s.hairColor[who])
            // La case du héros en pièces suit sa coupe et sa teinte.
            oldViews.getOrNull(0)?.sprite = RpgArt.HeroLook(art, s, who, 0).idle.frames[0]
            // Coupes et teintes ne servent qu'au héros en pièces : cachées sous les autres habits.
            grid.visibility = if (skin() == 0) View.VISIBLE else View.GONE
            colors.visibility = if (skin() == 0) View.VISIBLE else View.INVISIBLE
        }

        for (i in 0 until art.hairCount(who)) {
            val cell = FrameLayout(activity).apply {
                contentDescription = activity.getString(R.string.rpg_hair_style, i + 1)
                setOnClickListener {
                    if (skin() == 0 && s.hair[who] == i) return@setOnClickListener
                    s.hair[who] = i
                    s.heroSkin[who] = 0
                    paintCells(); drawHero(); onChanged()
                }
            }
            val bust = RpgPixelView(activity, null)
            cell.addView(bust, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                val m = ui.px(5f); setMargins(m, m, m, m)
            })
            cells += cell; busts += bust
            val m = ui.px(3f)
            grid.addView(cell, GridLayout.LayoutParams().apply { this.width = tile - 2 * m; height = tile - 2 * m; setMargins(m, m, m, m) })
        }
        val m3 = ui.px(3f)
        for (k in oldSkins.indices) {
            val cell = FrameLayout(activity).apply {
                contentDescription = activity.getString(oldNames[k])
                setOnClickListener {
                    if (skin() == oldSkins[k]) return@setOnClickListener
                    s.heroSkin[who] = oldSkins[k]
                    paintCells(); drawHero(); onChanged()
                }
            }
            val look = RpgPixelView(activity, RpgArt.HeroLook(art, s, who, oldSkins[k]).idle.frames[0])
            cell.addView(look,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    val m = ui.px(5f); setMargins(m, m, m, m)
                })
            olds += cell; oldViews += look
            skinGrid.addView(cell, GridLayout.LayoutParams().apply { this.width = tile - 2 * m3; height = tile - 2 * m3; setMargins(m3, m3, m3, m3) })
        }

        val names = ui.res.getStringArray(R.array.rpg_hair_colors)
        val side = ui.px(38f)
        for (i in 0 until art.hairColors) {
            // La bille au milieu de sa place : la teinte portée s'entoure d'un anneau à la couleur d'accent.
            val swatch = FrameLayout(activity).apply {
                contentDescription = names.getOrNull(i)
                addView(RpgPixelView(activity, ball(art.hairRamp(i))), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    val m = ui.px(6f); setMargins(m, m, m, m)
                })
                setOnClickListener {
                    if (s.hairColor[who] == i) return@setOnClickListener
                    s.hairColor[who] = i
                    paintCells(); drawBusts(); drawHero(); onChanged()
                }
            }
            swatches += swatch
            colors.addView(swatch, com.google.android.flexbox.FlexboxLayout.LayoutParams(side, side).apply {
                val m = ui.px(2f); setMargins(m, m, m, m)
            })
        }
        paintCells(); drawBusts(); drawHero()
        // L'habit porté, ou sa coupe sous le héros en pièces, se voit, même tout en bas de la liste.
        scroll.post {
            val y = if (skin() != 0) olds.getOrNull(oldSkins.indexOf(skin()))?.top
                else cells.getOrNull(s.hair[who])?.let { grid.top + it.top }
            if (y != null) scroll.scrollTo(0, maxOf(0, y - tile / 2))
        }

        dialog = ImmersiveDialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        // Pas de voile sombre, comme la fenêtre de l'Aventure : la fiche et le combat restent visibles autour.
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.show()
    }

    companion object {
    /**
     * Une bille de la teinte [ramp] (quatre tons, du sombre au clair), éclairée d'en haut à gauche et cernée du trait
     * noir des dessins du pack : la pastille d'une teinte.
     */
    fun ball(ramp: IntArray): PxSprite {
        val n = 11
        val c = (n - 1) / 2f
        val px = IntArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            val dx = x - c; val dy = y - c
            val d = sqrt(dx * dx + dy * dy)
            if (d > c + .4f) continue
            if (d > c - .6f) { px[y * n + x] = K.OUTLINE; continue }
            val lx = x - (c - 1.8f); val ly = y - (c - 1.8f)
            val l = sqrt(lx * lx + ly * ly)
            px[y * n + x] = ramp[when { l < 1.5f -> 3; l < 3.5f -> 2; l < 5.5f -> 1; else -> 0 }]
        }
        return PxSprite(n, n, px)
    }
    }

    /** Le héros en grand, au repos : son animation en boucle, les pieds sur une ombre, agrandi d'un facteur entier. */
    @SuppressLint("ViewConstructor")
    class Stage(context: Context) : View(context) {
        private val pixel = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
        private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }
        private val src = Rect()
        private val dst = Rect()
        private val oval = RectF()
        private var frames: Array<Bitmap> = emptyArray()
        private var ax = 0
        private var ay = 0
        private val start = System.nanoTime()

        var anim: PxAnim? = null
            set(value) {
                field = value
                frames = value?.frames?.map { Bitmap.createBitmap(it.px, it.w, it.h, Bitmap.Config.ARGB_8888) }?.toTypedArray() ?: emptyArray()
                ax = value?.ax ?: 0; ay = value?.ay ?: 0
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            if (frames.isEmpty()) return
            val time = (System.nanoTime() - start) / 1e9f
            val b = frames[(time * FPS).toInt() % frames.size]
            // Le héros tient dans 86 % de la hauteur : agrandi d'un facteur entier, les pieds au bas de cette zone.
            val k = kotlin.math.floor(minOf(width * .9f / b.width, height * .86f / b.height)).coerceAtLeast(1f).toInt()
            val foot = (height * .92f).toInt()
            val left = width / 2 - ax * k
            val topY = foot - ay * k
            oval.set(width / 2f - 9f * k, foot - 1.6f * k, width / 2f + 9f * k, foot + 1.6f * k)
            canvas.drawOval(oval, shade)
            src.set(0, 0, b.width, b.height)
            dst.set(left, topY, left + b.width * k, topY + b.height * k)
            canvas.drawBitmap(b, src, dst, pixel)
            postInvalidateDelayed((1000f / FPS).toLong())
        }

        private companion object {
            const val FPS = 6f
        }
    }

    private object K {
        const val COLUMNS = 3
        /** Le trait noir des dessins du pack. */
        const val OUTLINE = 0xFF13131C.toInt()
    }
}
