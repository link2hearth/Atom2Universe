package com.Atom2Universe.app.games.coinpusher

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Gestes :
 * - toucher bref : lâche une pièce là où le doigt vise ;
 * - appui long : rafale de pièces qui suit le doigt ;
 * - glisser un doigt : tourner autour de la machine et l'incliner (avec élan) ;
 * - deux doigts : pincer pour zoomer, glisser pour déplacer, tourner pour pivoter.
 */
@SuppressLint("ViewConstructor")
class CoinPusherSurface(context: Context, val scene: CoinPusherRenderer, private val level: CpLevel) : GLSurfaceView(context) {

    /** Demande de lâcher une pièce en x (monde). Renvoie false si le porte-monnaie est vide. */
    var dropRequested: ((Float) -> Boolean)? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val holdDelay = 320L
    private val streamDelay = 170L

    private enum class Mode { NONE, PENDING, ORBIT, STREAM, MULTI, DONE }
    private var mode = Mode.NONE
    private var downX = 0f; private var downY = 0f
    private var lastX = 0f; private var lastY = 0f
    private var tracker: VelocityTracker? = null

    private var midX = 0f; private var midY = 0f
    private var span = 0f; private var angle = 0f
    private var twistAcc = 0f; private var twisting = false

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
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val bw = (w * renderScale).roundToInt().coerceAtLeast(1)
        val bh = (h * renderScale).roundToInt().coerceAtLeast(1)
        post { holder.setFixedSize(bw, bh) }
    }

    private fun dropAt(x: Float, y: Float) {
        val hit = scene.camera.pickOnPlane(x / width, y / height, level.aimY) ?: return
        val wx = hit[0].coerceIn(-level.halfWidth, level.halfWidth)
        if (dropRequested?.invoke(wx) == true) scene.queueDrop(wx)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                mode = Mode.PENDING
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                tracker?.recycle(); tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                scene.camera.beginDrag()
                postDelayed(holdRunnable, holdDelay)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                removeCallbacks(holdRunnable); removeCallbacks(streamTick)
                if (e.pointerCount >= 2) { mode = Mode.MULTI; startMulti(e) }
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(e)
                when (mode) {
                    Mode.PENDING -> if (hypot(e.x - downX, e.y - downY) > slop) {
                        removeCallbacks(holdRunnable)
                        mode = Mode.ORBIT
                        lastX = e.x; lastY = e.y
                    }
                    Mode.ORBIT -> {
                        scene.camera.orbit((e.x - lastX) / width, (e.y - lastY) / height)
                        lastX = e.x; lastY = e.y
                    }
                    Mode.STREAM -> { lastX = e.x; lastY = e.y }
                    Mode.MULTI -> if (e.pointerCount >= 2) moveMulti(e)
                    else -> {}
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                // Un doigt levé sur deux : on ignore le reste du geste pour éviter un saut de caméra.
                if (mode == Mode.MULTI) { mode = Mode.DONE; scene.camera.endDrag(0f, 0f) }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(holdRunnable); removeCallbacks(streamTick)
                tracker?.addMovement(e)
                when (mode) {
                    Mode.PENDING -> { scene.camera.endDrag(0f, 0f); dropAt(e.x, e.y) }
                    Mode.ORBIT -> {
                        val t = tracker
                        t?.computeCurrentVelocity(1000)
                        scene.camera.endDrag((t?.xVelocity ?: 0f) / width, (t?.yVelocity ?: 0f) / height)
                    }
                    else -> scene.camera.endDrag(0f, 0f)
                }
                tracker?.recycle(); tracker = null
                mode = Mode.NONE
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(holdRunnable); removeCallbacks(streamTick)
                scene.camera.endDrag(0f, 0f)
                tracker?.recycle(); tracker = null
                mode = Mode.NONE
            }
        }
        return true
    }

    private fun startMulti(e: MotionEvent) {
        midX = (e.getX(0) + e.getX(1)) / 2; midY = (e.getY(0) + e.getY(1)) / 2
        span = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)).coerceAtLeast(1f)
        angle = atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0))
        twistAcc = 0f; twisting = false
    }

    private fun moveMulti(e: MotionEvent) {
        val mx = (e.getX(0) + e.getX(1)) / 2; val my = (e.getY(0) + e.getY(1)) / 2
        val s = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)).coerceAtLeast(1f)
        val a = atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0))
        var da = a - angle
        if (da > Math.PI) da -= (2 * Math.PI).toFloat()
        if (da < -Math.PI) da += (2 * Math.PI).toFloat()
        val cam = scene.camera
        cam.pinch(s / span)
        cam.pan((mx - midX) / width, (my - midY) / height)
        // La rotation ne démarre qu'après un vrai mouvement de rotation, pour ne pas gêner le zoom.
        if (!twisting) { twistAcc += da; if (abs(twistAcc) > .14f) twisting = true }
        else cam.twist(-da)
        midX = mx; midY = my; span = s; angle = a
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(holdRunnable); removeCallbacks(streamTick)
        super.onDetachedFromWindow()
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
