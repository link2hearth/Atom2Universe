package com.Atom2Universe.app.games.coinpusher

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.Choreographer
import android.view.MotionEvent
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Gestes :
 * - un doigt pose les pièces, jamais la caméra : toucher bref = une pièce là où le doigt vise,
 *   appui long = rafale qui suit le doigt ;
 * - deux doigts : glisser pour tourner autour et incliner, pincer pour zoomer ;
 * - trois doigts : glisser pour déplacer la vue.
 */
@SuppressLint("ViewConstructor")
class CoinPusherSurface(context: Context, val scene: CoinPusherRenderer, private val level: CpLevel) : GLSurfaceView(context) {

    /** Demande de lâcher une pièce en x (monde) ; ignorée si le porte-monnaie est vide. */
    var dropRequested: ((Float) -> Unit)? = null

    private val holdDelay = 320L
    private val streamDelay = 170L

    private enum class Mode { NONE, PENDING, STREAM, MULTI, DONE }
    private var mode = Mode.NONE
    private var lastX = 0f; private var lastY = 0f

    private var midX = 0f; private var midY = 0f
    private var span = 0f
    private var restartMulti = false

    private val holdRunnable = Runnable { if (mode == Mode.PENDING) { mode = Mode.STREAM; streamTick.run() } }
    private val streamTick: Runnable = object : Runnable {
        override fun run() {
            if (mode != Mode.STREAM) return
            dropAt(lastX, lastY)
            postDelayed(this, streamDelay)
        }
    }

    // Image 3D calculée à ~1,75 pixel par dp puis agrandie par l'écran (comme le billard).
    private val renderScale = (1.75f / resources.displayMetrics.density).coerceIn(.5f, 1f)

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(MsaaChooser())
        setRenderer(scene)
        preserveEGLContextOnPause = true
        // Au plus 60 images par seconde (écran à 120 Hz : une image sur deux) : moins de chauffe.
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    private var lastFrame = 0L
    private val frameTicker = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (frameTimeNanos - lastFrame >= MIN_FRAME_NS) { lastFrame = frameTimeNanos; requestRender() }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Choreographer.getInstance().postFrameCallback(frameTicker)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val bw = (w * renderScale).roundToInt().coerceAtLeast(1)
        val bh = (h * renderScale).roundToInt().coerceAtLeast(1)
        post { holder.setFixedSize(bw, bh) }
    }

    private fun dropAt(x: Float, y: Float) {
        // Planche vitrée : on vise la planche elle-même ; sinon le dessus du pousseur.
        val hit = level.board?.let { scene.camera.pickOnPlaneZ(x / width, y / height, it.zMid) }
            ?: scene.camera.pickOnPlane(x / width, y / height, level.aimY) ?: return
        val wx = hit[0].coerceIn(-level.halfWidth, level.halfWidth)
        dropRequested?.invoke(wx)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                mode = Mode.PENDING
                lastX = e.x; lastY = e.y
                postDelayed(holdRunnable, holdDelay)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                removeCallbacks(holdRunnable); removeCallbacks(streamTick)
                if (mode != Mode.MULTI) scene.camera.beginDrag()
                mode = Mode.MULTI
                restartMulti = true
            }
            MotionEvent.ACTION_MOVE -> when (mode) {
                Mode.PENDING, Mode.STREAM -> { lastX = e.x; lastY = e.y }
                Mode.MULTI -> if (e.pointerCount >= 2) {
                    if (restartMulti) { startMulti(e); restartMulti = false } else moveMulti(e)
                }
                else -> {}
            }
            MotionEvent.ACTION_POINTER_UP -> if (mode == Mode.MULTI) {
                // Le doigt levé compte encore dans cet événement : on repart des doigts restants au prochain mouvement.
                if (e.pointerCount - 1 >= 2) restartMulti = true
                else { mode = Mode.DONE; scene.camera.endDrag(0f, 0f) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(holdRunnable); removeCallbacks(streamTick)
                if (mode == Mode.PENDING && e.actionMasked == MotionEvent.ACTION_UP) dropAt(e.x, e.y)
                if (mode == Mode.MULTI) scene.camera.endDrag(0f, 0f)
                mode = Mode.NONE
            }
        }
        return true
    }

    private fun mid(e: MotionEvent, n: Int): FloatArray {
        var x = 0f; var y = 0f
        for (i in 0 until n) { x += e.getX(i); y += e.getY(i) }
        return floatArrayOf(x / n, y / n)
    }

    private fun startMulti(e: MotionEvent) {
        val m = mid(e, e.pointerCount.coerceAtMost(3))
        midX = m[0]; midY = m[1]
        span = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)).coerceAtLeast(1f)
    }

    private fun moveMulti(e: MotionEvent) {
        val n = e.pointerCount.coerceAtMost(3)
        val m = mid(e, n)
        val dx = (m[0] - midX) / width; val dy = (m[1] - midY) / height
        val cam = scene.camera
        if (n >= 3) cam.pan(dx, dy)
        else {
            val s = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)).coerceAtLeast(1f)
            cam.pinch(s / span)
            cam.orbit(dx, dy)
            span = s
        }
        midX = m[0]; midY = m[1]
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(holdRunnable); removeCallbacks(streamTick)
        Choreographer.getInstance().removeFrameCallback(frameTicker)
        super.onDetachedFromWindow()
    }

    private companion object {
        /** Écart minimal entre deux images : un peu moins de 1/60 s (les vsync à 120 Hz tombent à 8,3 ms). */
        const val MIN_FRAME_NS = 15_000_000L
    }

    /** 4× MSAA si possible (bords des pièces nets), sinon sans. */
    private class MsaaChooser : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val withMsaa = intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24, EGL10.EGL_RENDERABLE_TYPE, 0x40 /* EGL_OPENGL_ES3_BIT */,
                EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, 4, EGL10.EGL_NONE)
            val plain = intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24, EGL10.EGL_RENDERABLE_TYPE, 0x40, EGL10.EGL_NONE)
            for (attrs in arrayOf(withMsaa, plain)) {
                val num = IntArray(1)
                val configs = arrayOfNulls<EGLConfig>(1)
                if (egl.eglChooseConfig(display, attrs, configs, 1, num) && num[0] > 0) return configs[0]!!
            }
            throw IllegalStateException("No EGL config")
        }
    }
}
