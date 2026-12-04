package com.Atom2Universe.app.games.coinpusher

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.OverScroller
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.util.enableImmersiveMode
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Salon d'entrée du pousse-pièces : on choisit sa machine avant de jouer. */
class CoinPusherMenuActivity : ThemedActivity() {

    private val prefs by lazy { getSharedPreferences(CoinPusherActivity.PREFS, Context.MODE_PRIVATE) }
    private lateinit var lounge: LoungeView
    private lateinit var walletText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        lounge = LoungeView(this) { m ->
            startActivity(Intent(this, CoinPusherActivity::class.java).putExtra(CoinPusherActivity.EXTRA_MACHINE, m.id))
        }
        val root = FrameLayout(this)
        root.addView(lounge, FrameLayout.LayoutParams(-1, -1))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        bar.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_arrow_back_24)
            setColorFilter(0xFFF3E2C0.toInt())
            contentDescription = getString(R.string.coinpusher_back)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x66140808) }
            setPadding(dp(11), dp(11), dp(11), dp(11))
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        walletText = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (resources.configuration.smallestScreenWidthDp >= 600) 24f else 19f)
            setTextColor(0xFFF8E7C4.toInt())
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setShadowLayer(dp(3).toFloat(), 0f, dp(1).toFloat(), 0xC0000000.toInt())
            compoundDrawablePadding = dp(8)
            setCompoundDrawablesRelativeWithIntrinsicBounds(GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(0xFFFFE08A.toInt(), 0xFFD9962B.toInt())
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dp(14).toFloat()
                setStroke(dp(2), 0xFF9A6614.toInt())
                setSize(dp(26), dp(26))
            }, null, null, null)
            background = GradientDrawable().apply { setColor(0x66140808); cornerRadius = dp(20).toFloat() }
            setPadding(dp(12), dp(6), dp(16), dp(6))
        }
        bar.addView(walletText)
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        walletText.text = getString(R.string.coinpusher_wallet, prefs.getInt(CoinPusherActivity.KEY_WALLET, CoinPusherActivity.START_WALLET))
        lounge.last = CpMachine.from(prefs.getString(CoinPusherActivity.KEY_MACHINE, null))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    /**
     * Le salon : mur de velours bordeaux, lambris, deux suspensions qui éclairent doucement, et les
     * machines présentées dans des cadres. Le mur est cuit une fois dans une image, le titre et chaque cadre
     * dans la leur ; à chaque trame (30 par seconde) ne bougent que quelques halos chauds qui flottent et respirent.
     * Cadres de taille fixe (04/12) : quand il y en a trop pour l'écran, le titre et les cadres défilent au doigt.
     */
    @SuppressLint("ViewConstructor")
    private class LoungeView(context: Context, val onPick: (CpMachine) -> Unit) : View(context) {
        private val d = resources.displayMetrics.density
        private val machines = CpMachine.entries
        private val cards = ArrayList<RectF>()
        private var baked: Bitmap? = null
        private var titleBmp: Bitmap? = null
        private val cardBmps = arrayOfNulls<Bitmap>(machines.size)
        private var cardPad = 0f
        private var vignette: Paint? = null
        // Défilement vertical : décalage, limite, lancer, glisser.
        private var scroll = 0f
        private var maxScroll = 0f
        private val scroller = OverScroller(context)
        private var velocity: VelocityTracker? = null
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private var downY = 0f
        private var lastY = 0f
        private var dragging = false
        private var showLast = true
        private var halo: Bitmap? = null
        private var haloRect = RectF()
        private var sprite: Bitmap? = null
        private var pressed = -1
        private val lamps = ArrayList<FloatArray>()     // x, y des ampoules des suspensions
        private val motes = ArrayList<FloatArray>()     // x, y, rayon, phase, vitesse
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val start = SystemClock.uptimeMillis()
        var last: CpMachine = CpMachine.RINGS
            set(v) { if (field != v) { field = v; halo = null; showLast = true; invalidate() } }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            baked?.recycle(); baked = null; halo = null
            titleBmp?.recycle(); titleBmp = null
            for (i in cardBmps.indices) { cardBmps[i]?.recycle(); cardBmps[i] = null }
            showLast = true
        }

        /** Cadres de largeur fixe (environ [CARD_DP] dp) : autant de colonnes que la largeur en tient, au moins 2. */
        private fun layout(w: Float, h: Float): Float {
            cards.clear()
            val big = min(w, h) > 1200
            val margin = (if (big) 40 else 20) * d
            val gap = (if (big) 28 else 16) * d
            val target = (if (big) CARD_DP_BIG else CARD_DP) * d
            val cols = ((w - 2 * margin + gap) / (target + gap)).toInt().coerceIn(2, 6)
            val rows = ceil(machines.size / cols.toFloat()).toInt()
            val titleSize = min(w * .1f, 64 * d)
            val top = 64 * d + titleSize * 2.1f
            val bottom = h - margin
            val cw = (w - 2 * margin - gap * (cols - 1)) / cols
            val ch = cw * 1.22f
            val gw = cw * cols + gap * (cols - 1); val gh = ch * rows + gap * (rows - 1)
            val x0 = (w - gw) / 2
            // Peu de cadres : centrés dans la hauteur ; sinon à la suite, et la page défile.
            val y0 = if (gh < bottom - top) top + (bottom - top - gh) / 2 else top
            for (i in machines.indices) {
                val cx = x0 + (i % cols) * (cw + gap); val cy = y0 + (i / cols) * (ch + gap)
                cards += RectF(cx, cy, cx + cw, cy + ch)
            }
            maxScroll = maxOf(0f, y0 + gh + margin - h)
            scroll = scroll.coerceIn(0f, maxScroll)
            cardPad = 24 * d
            return titleSize
        }

        private fun bake(w: Int, h: Int) {
            val wf = w.toFloat(); val hf = h.toFloat()
            val titleSize = layout(wf, hf)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            fun lin(x0: Float, y0: Float, x1: Float, y1: Float, vararg cols: Int) =
                LinearGradient(x0, y0, x1, y1, cols, null, Shader.TileMode.CLAMP)

            // Mur de velours, rayures sourdes
            val wainscot = hf * .84f
            p.shader = lin(0f, 0f, 0f, wainscot, 0xFF1A0709.toInt(), 0xFF3A1014.toInt(), 0xFF2A0B0E.toInt())
            c.drawRect(0f, 0f, wf, wainscot, p); p.shader = null
            val stripe = 34 * d
            var sx = 0f; var k = 0
            while (sx < wf) {
                p.shader = lin(sx, 0f, sx + stripe, 0f, 0x00000000, if (k % 2 == 0) 0x14FFC890 else 0x0AFFC890, 0x00000000)
                c.drawRect(sx, 0f, sx + stripe, wainscot, p)
                sx += stripe; k++
            }
            p.shader = null
            // Petits losanges dorés très discrets
            p.color = 0x10E8C07A
            var yy = 30 * d; var row = 0
            while (yy < wainscot) {
                var xx = (if (row % 2 == 0) 0f else stripe) + stripe / 2
                while (xx < wf) {
                    val s = 4 * d
                    c.drawPath(Path().apply { moveTo(xx, yy - s); lineTo(xx + s * .7f, yy); lineTo(xx, yy + s); lineTo(xx - s * .7f, yy); close() }, p)
                    xx += stripe * 2
                }
                yy += 46 * d; row++
            }
            // Lambris de noyer et main courante en laiton
            p.shader = lin(0f, wainscot, 0f, hf, 0xFF3C2416.toInt(), 0xFF1A0E08.toInt())
            c.drawRect(0f, wainscot, wf, hf, p); p.shader = null
            val panelW = 120 * d
            var px = 10 * d
            while (px < wf) {
                val pr = RectF(px, wainscot + 14 * d, px + panelW - 20 * d, hf - 10 * d)
                p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d
                p.color = 0x55000000; c.drawRoundRect(pr, 4 * d, 4 * d, p)
                p.color = 0x22FFD8A8; c.drawRoundRect(RectF(pr).apply { offset(d, d) }, 4 * d, 4 * d, p)
                p.style = Paint.Style.FILL
                px += panelW
            }
            p.shader = lin(0f, wainscot - 4 * d, 0f, wainscot + 4 * d, 0xFFFFE6A8.toInt(), 0xFFC9963E.toInt(), 0xFF6A4516.toInt())
            c.drawRect(0f, wainscot - 4 * d, wf, wainscot + 4 * d, p); p.shader = null

            // Deux suspensions : fil, abat-jour de laiton, flaque de lumière chaude
            lamps.clear()
            for (fx in floatArrayOf(.13f, .87f)) {
                val lx = wf * fx; val ly = 64 * d + titleSize * .55f
                p.shader = RadialGradient(lx, ly + 40 * d, wf * .42f, intArrayOf(0x40FFB86A, 0x18FFB86A, 0x00FFB86A),
                    floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(lx, ly + 40 * d, wf * .42f, p); p.shader = null
                p.color = 0xFF0C0606.toInt(); p.strokeWidth = 1.5f * d
                c.drawLine(lx, 0f, lx, ly - 14 * d, p)
                val shade = Path().apply { moveTo(lx - 8 * d, ly - 16 * d); lineTo(lx + 8 * d, ly - 16 * d); lineTo(lx + 22 * d, ly); lineTo(lx - 22 * d, ly); close() }
                p.shader = lin(lx - 22 * d, 0f, lx + 22 * d, 0f, 0xFF6A4516.toInt(), 0xFFE8C27A.toInt(), 0xFF8A5E22.toInt())
                c.drawPath(shade, p); p.shader = null
                lamps += floatArrayOf(lx, ly + 2 * d)
            }

            // Titre doré, lueur douce, filet orné : dans sa propre image, qui défile avec les cadres.
            val tb = Bitmap.createBitmap(w, (64 * d + titleSize * 2.1f).toInt(), Bitmap.Config.ARGB_8888)
            titleBmp = tb
            drawTitle(Canvas(tb), wf, titleSize, p)

            baked = bmp

            // Assombrissement des bords, posé par-dessus les cadres à chaque trame.
            vignette = Paint().apply {
                shader = RadialGradient(wf / 2, hf * .45f, maxOf(wf, hf) * .75f, intArrayOf(0x00000000, 0x00000000, 0x99000000.toInt()),
                    floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
            }
            bakeMotes(wf, hf)
        }

        private fun drawTitle(c: Canvas, wf: Float, titleSize: Float, p: Paint) {
            fun lin(x0: Float, y0: Float, x1: Float, y1: Float, vararg cols: Int) =
                LinearGradient(x0, y0, x1, y1, cols, null, Shader.TileMode.CLAMP)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER; textSize = titleSize
            }
            val title = context.getString(R.string.coinpusher_title)
            val ty = 64 * d + titleSize * 1.05f
            tp.color = 0x99FF9A3A.toInt(); tp.maskFilter = BlurMaskFilter(titleSize * .18f, BlurMaskFilter.Blur.NORMAL)
            c.drawText(title, wf / 2, ty, tp); tp.maskFilter = null
            tp.shader = lin(0f, ty - titleSize, 0f, ty, 0xFFFFF2C8.toInt(), 0xFFF0C35A.toInt(), 0xFFB07A22.toInt())
            c.drawText(title, wf / 2, ty, tp); tp.shader = null
            val oy = ty + titleSize * .45f; val ow = min(tp.measureText(title) * .5f, wf * .3f)
            p.shader = lin(wf / 2 - ow, 0f, wf / 2 + ow, 0f, 0x00E8C07A, 0xFFE8C07A.toInt(), 0x00E8C07A)
            c.drawRect(wf / 2 - ow, oy - d * .75f, wf / 2 + ow, oy + d * .75f, p); p.shader = null
            p.color = 0xFFF0C870.toInt()
            val ds = 5 * d
            c.drawPath(Path().apply { moveTo(wf / 2, oy - ds); lineTo(wf / 2 + ds, oy); lineTo(wf / 2, oy + ds); lineTo(wf / 2 - ds, oy); close() }, p)
        }

        /** Image d'un cadre (ombre comprise), faite la première fois qu'il paraît à l'écran. */
        private fun cardBitmap(i: Int): Bitmap {
            cardBmps[i]?.let { return it }
            val r = cards[i]
            val bmp = Bitmap.createBitmap((r.width() + 2 * cardPad).toInt(), (r.height() + 2 * cardPad).toInt(), Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.translate(cardPad - r.left, cardPad - r.top)
            drawCard(c, r, machines[i])
            cardBmps[i] = bmp
            return bmp
        }

        private fun bakeMotes(wf: Float, hf: Float) {
            // Halo qui flotte (poussière dorée dans la lumière)
            if (sprite == null) {
                val s = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(64f, 64f, 64f, intArrayOf(0xFFFFE2B0.toInt(), 0x66FFC070, 0x00FFB060),
                        floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP)
                    Canvas(s).drawCircle(64f, 64f, 64f, this)
                }
                sprite = s
            }
            motes.clear()
            val rnd = Random(3)
            repeat(22) {
                motes += floatArrayOf(rnd.nextFloat() * wf, rnd.nextFloat() * hf, (6 + rnd.nextFloat() * 26) * d,
                    rnd.nextFloat() * 6.28f, .3f + rnd.nextFloat() * .7f)
            }
        }

        private fun drawCard(c: Canvas, r: RectF, m: CpMachine) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val rad = 14 * d
            // Ombre portée
            p.color = 0xAA000000.toInt(); p.maskFilter = BlurMaskFilter(14 * d, BlurMaskFilter.Blur.NORMAL)
            c.drawRoundRect(RectF(r).apply { offset(0f, 6 * d) }, rad, rad, p); p.maskFilter = null
            // Cadre de noyer
            p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(0xFF5A3420.toInt(), 0xFF2A160C.toInt(), 0xFF4A2A18.toInt()),
                null, Shader.TileMode.CLAMP)
            c.drawRoundRect(r, rad, rad, p); p.shader = null
            val inner = RectF(r).apply { inset(8 * d, 8 * d) }
            // Fond de feutre sombre, éclairé d'en haut
            p.shader = RadialGradient(inner.centerX(), inner.top + inner.height() * .2f, inner.height() * .9f,
                intArrayOf(0xFF2C4A3A.toInt(), 0xFF142A20.toInt(), 0xFF081410.toInt()), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
            c.drawRoundRect(inner, rad * .6f, rad * .6f, p); p.shader = null
            val rnd = Random(m.ordinal + 40)
            p.color = 0x0EFFFFFF
            repeat((inner.width() * inner.height() / (d * d * 40)).toInt()) {
                c.drawCircle(inner.left + rnd.nextFloat() * inner.width(), inner.top + rnd.nextFloat() * inner.height(), .6f * d, p)
            }
            // Cône du projecteur sur la machine
            val cone = Path().apply {
                moveTo(inner.centerX() - inner.width() * .08f, inner.top)
                lineTo(inner.centerX() + inner.width() * .08f, inner.top)
                lineTo(inner.centerX() + inner.width() * .5f, inner.top + inner.height() * .8f)
                lineTo(inner.centerX() - inner.width() * .5f, inner.top + inner.height() * .8f); close()
            }
            p.shader = LinearGradient(0f, inner.top, 0f, inner.top + inner.height() * .8f, 0x30FFE2B0, 0x00FFE2B0, Shader.TileMode.CLAMP)
            c.save(); c.clipRect(inner); c.drawPath(cone, p); c.restore(); p.shader = null
            // Filet doré intérieur
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d
            p.shader = LinearGradient(inner.left, inner.top, inner.right, inner.bottom, intArrayOf(0xFFFFE6A8.toInt(), 0xFFB08436.toInt(), 0xFFFFE6A8.toInt()),
                null, Shader.TileMode.CLAMP)
            c.drawRoundRect(inner, rad * .6f, rad * .6f, p); p.shader = null; p.style = Paint.Style.FILL

            // Plaque de laiton gravée du nom, à sa taille
            val name = context.getString(m.labelRes)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = min(inner.width() * .085f, 26 * d).coerceAtLeast(13 * d)
            }
            while (tp.measureText(name) > inner.width() * .8f && tp.textSize > 10 * d) tp.textSize *= .92f
            val plateH = tp.textSize * 1.7f
            val plateW = tp.measureText(name) + tp.textSize * 1.6f
            val plate = RectF(inner.centerX() - plateW / 2, inner.bottom - plateH - inner.height() * .05f,
                inner.centerX() + plateW / 2, inner.bottom - inner.height() * .05f)
            p.color = 0x88000000.toInt(); c.drawRoundRect(RectF(plate).apply { offset(0f, 2 * d) }, plateH * .25f, plateH * .25f, p)
            p.shader = LinearGradient(0f, plate.top, 0f, plate.bottom, intArrayOf(0xFFF6DDA0.toInt(), 0xFFD0A450.toInt(), 0xFF9A7030.toInt()),
                null, Shader.TileMode.CLAMP)
            c.drawRoundRect(plate, plateH * .25f, plateH * .25f, p); p.shader = null
            for (sx in floatArrayOf(plate.left + plateH * .3f, plate.right - plateH * .3f)) {
                p.color = 0xFF6A4A1C.toInt(); c.drawCircle(sx, plate.centerY(), plateH * .07f, p)
            }
            val by = plate.centerY() + tp.textSize * .35f
            tp.color = 0x66FFF4D0; c.drawText(name, plate.centerX(), by + d, tp)
            tp.color = 0xFF3A2410.toInt(); c.drawText(name, plate.centerX(), by, tp)

            // La machine, sous son projecteur
            val art = inner.height() - plateH - inner.height() * .08f
            val side = min(inner.width() * .96f, art * 1.05f)
            val mr = RectF(inner.centerX() - side / 2, inner.top + inner.height() * .03f, inner.centerX() + side / 2, inner.top + inner.height() * .03f + side)
            CoinPusherMiniMachine.draw(c, mr, m)
        }

        private fun bakeHalo() {
            val i = machines.indexOf(last).takeIf { it >= 0 && it < cards.size } ?: return
            val r = cards[i]
            val pad = 26 * d
            val bmp = Bitmap.createBitmap((r.width() + 2 * pad).toInt(), (r.height() + 2 * pad).toInt(), Bitmap.Config.ARGB_8888)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 10 * d; color = 0xFFFFC870.toInt()
                maskFilter = BlurMaskFilter(14 * d, BlurMaskFilter.Blur.NORMAL)
            }
            Canvas(bmp).drawRoundRect(RectF(pad, pad, pad + r.width(), pad + r.height()), 14 * d, 14 * d, p)
            halo = bmp
            haloRect = RectF(r.left - pad, r.top - pad, r.right + pad, r.bottom + pad)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width; val h = height
            if (w == 0 || h == 0) return
            if (baked == null) bake(w, h)
            if (halo == null) bakeHalo()
            val t = (SystemClock.uptimeMillis() - start) / 1000f
            paint.alpha = 255
            if (scroller.computeScrollOffset()) scroll = scroller.currY.toFloat().coerceIn(0f, maxScroll)
            if (showLast) {
                // Dernière machine jouée : visible à l'ouverture (centrée si elle est plus bas).
                showLast = false
                machines.indexOf(last).takeIf { it in cards.indices }?.let { i ->
                    val r = cards[i]
                    if (r.bottom - scroll > h || r.top - scroll < 0) scroll = (r.centerY() - h / 2f).coerceIn(0f, maxScroll)
                }
            }
            canvas.drawBitmap(baked!!, 0f, 0f, paint)
            titleBmp?.let { canvas.drawBitmap(it, 0f, -scroll, paint) }
            for (i in cards.indices) {
                val r = cards[i]
                if (r.bottom + cardPad - scroll < 0 || r.top - cardPad - scroll > h) continue
                canvas.drawBitmap(cardBitmap(i), r.left - cardPad, r.top - cardPad - scroll, paint)
            }
            halo?.let {
                // Dernière machine jouée : un halo doré qui respire autour de son cadre.
                paint.alpha = (85 + 55 * sin(t * 1.6f)).toInt()
                canvas.drawBitmap(it, null, RectF(haloRect).apply { offset(0f, -scroll) }, paint)
            }
            paint.alpha = 255
            vignette?.let { canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), it) }
            val s = sprite!!
            // Ampoules des suspensions qui respirent
            for ((i, l) in lamps.withIndex()) {
                val k = .85f + .15f * sin(t * 1.3f + i * 2.1f)
                val r = 34 * d * k
                paint.alpha = (230 * k).toInt()
                canvas.drawBitmap(s, null, RectF(l[0] - r, l[1] - r, l[0] + r, l[1] + r), paint)
            }
            // Poussière dorée qui flotte
            for (m in motes) {
                val y = ((m[1] - t * m[4] * 9 * d) % h + h) % h
                val x = m[0] + sin(t * .4f * m[4] + m[3]) * 14 * d
                val a = .5f + .5f * sin(t * .7f + m[3])
                paint.alpha = (16 + 34 * a).toInt()
                canvas.drawBitmap(s, null, RectF(x - m[2], y - m[2], x + m[2], y + m[2]), paint)
            }
            if (pressed >= 0) {
                paint.alpha = 255
                val r = RectF(cards[pressed]).apply { offset(0f, -scroll) }
                val pp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFE2B0 }
                canvas.drawRoundRect(r, 14 * d, 14 * d, pp)
            }
            paint.alpha = 255
            // Au doigt ou lancé : à chaque image ; sinon 30 trames par seconde pour les halos.
            if (dragging || !scroller.isFinished) postInvalidateOnAnimation()
            else if (windowVisibility == VISIBLE) postInvalidateDelayed(33)
        }

        override fun onWindowVisibilityChanged(visibility: Int) {
            super.onWindowVisibilityChanged(visibility)
            if (visibility == VISIBLE) invalidate()
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            val hit = cards.indexOfFirst { it.contains(e.x, e.y + scroll) }
            val vt = velocity ?: VelocityTracker.obtain().also { velocity = it }
            vt.addMovement(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    scroller.forceFinished(true)
                    downY = e.y; lastY = e.y; dragging = false
                    pressed = hit; invalidate(); return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && maxScroll > 0 && kotlin.math.abs(e.y - downY) > touchSlop) { dragging = true; pressed = -1 }
                    if (dragging) scroll = (scroll - (e.y - lastY)).coerceIn(0f, maxScroll)
                    else if (hit != pressed) pressed = -1
                    lastY = e.y
                    invalidate()
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        vt.computeCurrentVelocity(1000)
                        scroller.fling(0, scroll.roundToInt(), 0, -vt.yVelocity.roundToInt(), 0, 0, 0, maxScroll.roundToInt())
                    }
                    val p = pressed; pressed = -1
                    val wasDragging = dragging; dragging = false
                    velocity?.recycle(); velocity = null
                    invalidate()
                    if (!wasDragging && p >= 0 && p == hit) { performClick(); onPick(machines[p]) }
                }
                MotionEvent.ACTION_CANCEL -> {
                    pressed = -1; dragging = false
                    velocity?.recycle(); velocity = null
                    invalidate()
                }
            }
            return true
        }

        override fun performClick(): Boolean { super.performClick(); return true }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            baked?.recycle(); baked = null
            titleBmp?.recycle(); titleBmp = null
            for (i in cardBmps.indices) { cardBmps[i]?.recycle(); cardBmps[i] = null }
        }

        companion object {
            /** Largeur visée d'un cadre (dp) : téléphone, puis tablette. */
            const val CARD_DP = 165f
            const val CARD_DP_BIG = 270f
        }
    }
}
