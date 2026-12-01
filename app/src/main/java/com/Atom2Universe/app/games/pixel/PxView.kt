package com.Atom2Universe.app.games.pixel

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.locks.LockSupport
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Un jeu en pixel art tel que [PxView] le fait tourner. Tout est appelé depuis le fil du jeu,
 * jamais depuis celui de l'interface ; les coordonnées des doigts sont en pixels du jeu.
 */
interface PxGame {
    val screen: PxScreen
    /** Images par seconde voulues ; 0 : aussi vite que la surface les accepte. */
    val frameRate: Int
    /** Secousse de l'image, en pixels du jeu. */
    val shake: Float get() = 0f
    fun frame(elapsed: Float)
    fun resize(width: Int, height: Int)
    fun pause()
    fun pointerDown(id: Int, x: Float, y: Float)
    fun pointerMove(id: Int, x: Float, y: Float)
    fun pointerUp(id: Int, x: Float, y: Float)
    /** Nombre d'images posées par-dessus l'écran du jeu, à la finesse de l'écran réel ([layer]). */
    val layerCount: Int get() = 0
    fun layer(i: Int): PxLayer = throw IndexOutOfBoundsException()
}

/**
 * Une image posée par-dessus celle du jeu, à la précision du pixel de l'écran et non du pixel du jeu :
 * elle glisse et tourne ainsi sans marches d'escalier. ([x], [y]) est le point du jeu où se place le
 * point ([pivotX], [pivotY]) de l'image, tournée de [angle] radians.
 */
class PxLayer(var sprite: PxSprite) {
    var x = 0f
    var y = 0f
    var angle = 0f
    var pivotX = 0f
    var pivotY = 0f
}

/** La place de l'écran du jeu dans l'écran réel : agrandissement, taille en pixels du jeu, marges. */
class PxViewport {
    var scale = 1f; private set
    var w = 1; private set
    var h = 1; private set
    var offX = 0; private set
    var offY = 0; private set

    fun set(scale: Float, w: Int, h: Int, realW: Int, realH: Int) {
        this.scale = scale; this.w = w; this.h = h
        offX = ((realW - w * scale) / 2).toInt(); offY = ((realH - h * scale) / 2).toInt()
    }
}

/** Comment l'écran du jeu remplit l'écran réel. */
class PxFit private constructor(private val mode: Int, private val w: Int, private val h: Int) {

    fun place(realW: Int, realH: Int, out: PxViewport) {
        val scale = when (mode) {
            COLUMN -> minOf(realW / w.toFloat(), realH / h.toFloat()).coerceAtLeast(1f)
            SHORT_SIDE -> (minOf(realW, realH) / w.toFloat()).coerceAtLeast(1f)
            else -> { val raw = minOf(realW / w.toFloat(), realH / h.toFloat()); if (raw >= 2f) floor(raw) else raw.coerceAtLeast(1f) }
        }
        val vw = if (mode == COLUMN) w else (realW / scale).toInt().coerceIn(1, if (mode == SHORT_SIDE) PxScreen.MAX_H else MAX_W)
        out.set(scale, vw, (realH / scale).toInt().coerceIn(1, PxScreen.MAX_H), realW, realH)
    }

    companion object {
        private const val COLUMN = 0; private const val SHORT_SIDE = 1; private const val BOARD = 2
        private const val MAX_W = 1300

        /** Une colonne de [w] pixels qui prend toute la largeur ; couché, au moins [minH] lignes restent visibles. */
        fun column(w: Int, minH: Int) = PxFit(COLUMN, w, minH)

        /** Le petit côté de l'écran fait [side] pixels du jeu, debout comme couché. */
        fun shortSide(side: Int) = PxFit(SHORT_SIDE, side, side)

        /** Un plateau de [w] × [minH] montré en entier ; à partir de 2, l'agrandissement reste entier. */
        fun board(w: Int, minH: Int) = PxFit(BOARD, w, minH)
    }
}

/**
 * Pousse un [PxScreen] sur un Canvas, agrandi sans lissage. Le Bitmap intermédiaire est gardé
 * d'une image à l'autre : une image ne coûte qu'une copie de pixels et un dessin.
 */
class PxPresenter {
    private var bitmap: Bitmap? = null
    val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }
    private val src = Rect()
    /** Où l'image est tombée au dernier [draw], en pixels de l'écran réel. */
    val dst = Rect()

    fun draw(canvas: Canvas, s: PxScreen, left: Int, top: Int, scale: Float) {
        var bmp = bitmap
        if (bmp == null || bmp.width != s.w || bmp.height != s.h) {
            bmp?.recycle(); bmp = Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888); bitmap = bmp
        }
        bmp!!.setPixels(s.buf, 0, s.w, 0, 0, s.w, s.h)
        src.set(0, 0, s.w, s.h)
        dst.set(left, top, left + (s.w * scale).roundToInt(), top + (s.h * scale).roundToInt())
        canvas.drawBitmap(bmp, src, dst, paint)
    }

    /**
     * Comme [draw], mais seulement le rectangle de [s] de ([x0], [y0]) à ([x1], [y1]) (exclus) : le reste n'est ni
     * envoyé ni posé (une couche qui n'a reçu que quelques lignes).
     */
    fun drawPart(canvas: Canvas, s: PxScreen, x0: Int, y0: Int, x1: Int, y1: Int, left: Int, top: Int, scale: Float,
                 upload: Boolean = true, light: android.graphics.Shader? = null) {
        if (x1 <= x0 || y1 <= y0) return
        var bmp = bitmap
        var up = upload
        if (bmp == null || bmp.width != s.w || bmp.height != s.h) {
            bmp?.recycle(); bmp = Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888); bitmap = bmp
            bitmapShader = null; composed = null; up = true
        }
        // Les pixels n'ont pas changé ([upload] faux) : rien n'est renvoyé, la carte graphique garde les siens, s'ils
        // couvrent bien ce qu'on pose.
        if (!up && (x0 < upX0 || y0 < upY0 || x1 > upX1 || y1 > upY1)) up = true
        // Une autre image que la dernière envoyée (le caveau du mimic, puis le décor qu'on retrouve) : toujours envoyée.
        if (s !== source) { up = true; source = s }
        if (up) {
            bmp!!.setPixels(s.buf, y0 * s.w + x0, s.w, x0, y0, x1 - x0, y1 - y0)
            upX0 = x0; upY0 = y0; upX1 = x1; upY1 = y1
        }
        src.set(x0, y0, x1, y1)
        dst.set(left + (x0 * scale).roundToInt(), top + (y0 * scale).roundToInt(), left + (x1 * scale).roundToInt(), top + (y1 * scale).roundToInt())
        if (light == null) { canvas.drawBitmap(bmp!!, src, dst, paint); return }
        // Éclairé par la carte graphique : chaque pixel multiplié par [light] (l'ambiance de la nuit, en coordonnées du canvas).
        val bs = bitmapShader ?: android.graphics.BitmapShader(bmp!!, android.graphics.Shader.TileMode.CLAMP,
            android.graphics.Shader.TileMode.CLAMP).also { bitmapShader = it; composed = null; shaderScale = Float.NaN }
        // (Un nouveau shader, après un changement de taille de la couche, naît sans échelle : la lui donner toujours,
        // sinon il est posé à l'échelle 1 et son bord est étiré sur toute la bande.)
        if (scale != shaderScale || left != shaderLeft || top != shaderTop) {
            shaderMatrix.setScale(scale, scale); shaderMatrix.postTranslate(left.toFloat(), top.toFloat())
            bs.setLocalMatrix(shaderMatrix)
            shaderScale = scale; shaderLeft = left; shaderTop = top
            composed = null
        }
        val cs = composed?.takeIf { composedLight === light }
            ?: android.graphics.ComposeShader(light, bs, android.graphics.PorterDuff.Mode.MULTIPLY).also { composed = it; composedLight = light }
        litPaint.shader = cs
        canvas.drawRect(dst, litPaint)
    }

    /** Ce qui a été envoyé à la carte graphique au dernier [drawPart] : de ([upX0], [upY0]) à ([upX1], [upY1]). */
    private var upX0 = 0; private var upY0 = 0; private var upX1 = 0; private var upY1 = 0
    private var source: PxScreen? = null
    private var bitmapShader: android.graphics.BitmapShader? = null
    private var composed: android.graphics.ComposeShader? = null
    private var composedLight: android.graphics.Shader? = null
    private val shaderMatrix = android.graphics.Matrix()
    private var shaderScale = Float.NaN; private var shaderLeft = 0; private var shaderTop = 0
    private val litPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }

    fun release() { bitmap?.recycle(); bitmap = null; bitmapShader = null; composed = null; source = null }
}

/**
 * L'écran d'un jeu en pixel art. Le jeu se dessine dans une petite image ([PxScreen]) que cette vue
 * agrandit sans lissage selon [fit]. La partie tourne sur son propre fil, cadencé par le jeu lui-même
 * ([PxGame.frameRate]) ; les doigts et les ordres de l'activité ([send]) lui parviennent dans l'ordre,
 * par une file qui ne fabrique aucun objet pendant le jeu.
 */
@SuppressLint("ViewConstructor")
class PxView<G : PxGame>(context: Context, private val name: String, private val fit: PxFit) :
    SurfaceView(context), SurfaceHolder.Callback, Runnable {

    @Volatile private var app: G? = null
    private var makeApp: ((Int, Int) -> G)? = null
    private val input = Input()
    private val pending = ConcurrentLinkedQueue<(G) -> Unit>()
    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile private var resumed = false
    @Volatile private var surfaceReady = false
    private var hardware = true
    // Écrit par le fil de l'interface, lu par celui du jeu : une taille arrive toujours entière.
    @Volatile private var view = PxViewport()
    private val presenter = PxPresenter()
    @Volatile private var frameNanos = 8_333_333L
    private var layerBitmaps: HashMap<PxSprite, Bitmap>? = null

    init { holder.addCallback(this); isFocusable = true }

    /** [factory] construit le jeu une fois la taille de l'écran du jeu connue. */
    fun attach(factory: (width: Int, height: Int) -> G) { makeApp = factory }

    /** Un ordre à exécuter sur le fil du jeu, à son tour parmi les doigts. */
    fun send(action: (G) -> Unit) { pending.add(action); input.add(ACTION, 0, 0f, 0f) }

    fun hostResume() { resumed = true; startLoop() }
    fun hostPause() {
        resumed = false
        stopLoop()
        app?.pause()
    }

    override fun surfaceCreated(holder: SurfaceHolder) { surfaceReady = true; startLoop() }
    override fun surfaceDestroyed(holder: SurfaceHolder) { surfaceReady = false; stopLoop() }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        val v = PxViewport().also { fit.place(width, height, it) }
        view = v
        frameNanos = (1_000_000_000.0 / (display?.refreshRate ?: 60f).coerceIn(30f, 144f)).toLong()
        send { it.resize(v.w, v.h) }
        if (app == null) app = makeApp?.invoke(v.w, v.h)
    }

    private fun startLoop() {
        if (!resumed || !surfaceReady || thread?.isAlive == true) return
        running = true
        thread = Thread(this, name).apply { start() }
    }

    private fun stopLoop() {
        running = false
        try { thread?.join(600) } catch (_: InterruptedException) {}
        thread = null
    }

    override fun run() {
        var last = System.nanoTime()
        while (running) {
            val start = System.nanoTime()
            val game = app
            if (game == null) { LockSupport.parkNanos(8_000_000L); last = start; continue }
            input.drain(game)
            game.frame(((start - last) / 1e9f).coerceIn(0f, .05f))
            last = start
            present(game)
            // La surface ne cadence pas d'elle-même : on dort jusqu'à l'image suivante de l'écran.
            // Jamais plus vite que nécessaire : c'est ce qui garde l'appareil froid, même sur un écran à 120 Hz.
            val rate = game.frameRate
            val left = (if (rate == 0) 0L else maxOf(frameNanos, 1_000_000_000L / rate)) - (System.nanoTime() - start)
            if (left > 200_000L) LockSupport.parkNanos(left - 150_000L)
        }
    }

    private fun present(game: G) {
        val canvas = lock() ?: return
        try {
            canvas.drawColor(Color.BLACK)
            val v = view
            // La secousse se compte en pixels du jeu : l'image saute d'un cran entier, jamais d'un demi.
            val k = game.shake
            val sx = if (k > 0f) ((Math.sin(System.nanoTime() / 1.1e7) * k * .5f).roundToInt() * v.scale).toInt() else 0
            val sy = if (k > 0f) ((Math.cos(System.nanoTime() / 0.9e7) * k * .5f).roundToInt() * v.scale).toInt() else 0
            presenter.draw(canvas, game.screen, v.offX + sx, v.offY + sy, v.scale)
            val n = game.layerCount
            if (n > 0) {
                val dst = presenter.dst
                for (i in 0 until n) {
                    val l = game.layer(i)
                    canvas.save()
                    canvas.translate(dst.left + (l.x + .5f) * v.scale, dst.top + (l.y + .5f) * v.scale)
                    canvas.rotate(Math.toDegrees(l.angle.toDouble()).toFloat())
                    canvas.scale(v.scale, v.scale)
                    canvas.drawBitmap(layerBitmap(l.sprite), -l.pivotX, -l.pivotY, presenter.paint)
                    canvas.restore()
                }
            }
        } finally { holder.unlockCanvasAndPost(canvas) }
    }

    /** Les images posées par-dessus ne changent pas : chacune devient un Bitmap une seule fois. */
    private fun layerBitmap(s: PxSprite): Bitmap = (layerBitmaps ?: HashMap<PxSprite, Bitmap>().also { layerBitmaps = it }).getOrPut(s) {
        Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888).also { it.setPixels(s.px, 0, s.w, 0, 0, s.w, s.h) }
    }

    /** Canevas matériel si la surface l'accepte ; un refus vaut pour toujours. */
    private fun lock(): Canvas? {
        if (hardware) try { return holder.lockHardwareCanvas() } catch (_: Throwable) { hardware = false }
        return try { holder.lockCanvas() } catch (_: Throwable) { null }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val v = view
        fun vx(i: Int) = (event.getX(i) - v.offX) / v.scale
        fun vy(i: Int) = (event.getY(i) - v.offY) / v.scale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                input.add(DOWN, event.getPointerId(i), vx(i), vy(i))
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) input.add(MOVE, event.getPointerId(i), vx(i), vy(i))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = event.actionIndex
                input.add(UP, event.getPointerId(i), vx(i), vy(i))
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
            MotionEvent.ACTION_CANCEL -> for (i in 0 until event.pointerCount) input.add(UP, event.getPointerId(i), -999f, -999f)
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    /**
     * La file des doigts : quatre tableaux remplis par le fil de l'interface et vidés d'un coup par
     * celui du jeu, qui les recopie avant de les lire pour ne jamais bloquer l'interface.
     * Pleine (le jeu ne suit plus), elle laisse tomber les glissements, jamais un appui ni un lâcher.
     */
    private inner class Input {
        private val kind = IntArray(CAP); private val pid = IntArray(CAP); private val xs = FloatArray(CAP); private val ys = FloatArray(CAP)
        private val rKind = IntArray(CAP); private val rPid = IntArray(CAP); private val rXs = FloatArray(CAP); private val rYs = FloatArray(CAP)
        private var n = 0

        fun add(k: Int, id: Int, x: Float, y: Float) {
            synchronized(this) {
                if (n >= CAP - RESERVE && k == MOVE || n == CAP) return
                kind[n] = k; pid[n] = id; xs[n] = x; ys[n] = y; n++
            }
        }

        fun drain(game: G) {
            val count: Int
            synchronized(this) {
                count = n
                System.arraycopy(kind, 0, rKind, 0, count); System.arraycopy(pid, 0, rPid, 0, count)
                System.arraycopy(xs, 0, rXs, 0, count); System.arraycopy(ys, 0, rYs, 0, count)
                n = 0
            }
            for (i in 0 until count) when (rKind[i]) {
                ACTION -> pending.poll()?.invoke(game)
                DOWN -> game.pointerDown(rPid[i], rXs[i], rYs[i])
                MOVE -> game.pointerMove(rPid[i], rXs[i], rYs[i])
                else -> game.pointerUp(rPid[i], rXs[i], rYs[i])
            }
        }
    }

    private companion object {
        const val ACTION = -1; const val DOWN = 0; const val MOVE = 1; const val UP = 2
        const val CAP = 512; const val RESERVE = 32
    }
}
