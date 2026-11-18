package com.Atom2Universe.app.games.cosmorun

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import com.Atom2Universe.app.games.cosmorun.render.CosmoRunRenderer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.roundToInt

/**
 * La surface 3D du jeu. La partie avance sur le fil du dessin, au rythme de l'écran ; les gestes y sont
 * envoyés par [queueEvent] et l'écran reçoit ses nouvelles (score, fin de course) sur le fil de l'interface.
 */
class CosmoRunSurface @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : GLSurfaceView(context, attrs) {
    val sfx = CosmoRunSfx(context)
    private val stage = CosmoRunStage(sfx)
    private val renderer = CosmoRunRenderer(stage)
    var listener: CosmoRunStage.Listener? = null
    var feedbackEnabled = true
    /** Une course est en cours et n'est pas en pause : les gestes comptent. */
    private var playing = false
    private val gesture = CosmoRunGesture(24f * resources.displayMetrics.density)
    private var gestureDone = false
    private var pointerId = -1
    private val renderScale = (2f / resources.displayMetrics.density).coerceIn(.6f, 1f)

    var suit: Int
        get() = renderer.suit
        set(value) { renderer.suit = value; requestRender() }

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(DepthConfig())
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusableInTouchMode = true
        stage.listener = object : CosmoRunStage.Listener {
            override fun onHud(hud: CosmoHud) { post { listener?.onHud(hud) } }
            override fun onGameOver(hud: CosmoHud) { post { playing = false; listener?.onGameOver(hud) } }
            override fun onRecord() { post { listener?.onRecord() } }
            override fun onHaptic(strength: Int) {
                post {
                    if (feedbackEnabled) performHapticFeedback(
                        if (strength == 0) HapticFeedbackConstants.CLOCK_TICK else HapticFeedbackConstants.LONG_PRESS)
                    listener?.onHaptic(strength)
                }
            }
        }
    }

    /** Record à battre : la piste y dresse une arche dorée. */
    fun setBest(distance: Float, score: Int) = queueEvent { stage.game.bestDistance = distance; stage.game.initBestScore(score) }

    fun startGame() {
        playing = true; pointerId = -1
        renderMode = RENDERMODE_CONTINUOUSLY
        queueEvent { stage.start() }
        requestFocus()
    }

    fun showHangar() {
        playing = false
        renderMode = RENDERMODE_CONTINUOUSLY
        queueEvent { stage.enterHangar() }
    }

    fun setShop(open: Boolean) { stage.shop = open }

    /** En pause, l'image se fige et la carte graphique se repose. */
    fun setPaused(paused: Boolean) {
        playing = !paused; pointerId = -1; gestureDone = true
        if (paused) {
            stage.paused = true
            renderMode = RENDERMODE_WHEN_DIRTY; requestRender()
        } else {
            queueEvent { stage.resumeWithCountdown() }
            renderMode = RENDERMODE_CONTINUOUSLY
        }
    }

    fun hostResume() { onResume(); sfx.start(); sfx.resume() }
    fun hostPause() { sfx.pause(); onPause() }
    override fun onDetachedFromWindow() { sfx.release(); super.onDetachedFromWindow() }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (renderScale >= 1f) return
        val bw = (w * renderScale).roundToInt().coerceAtLeast(1)
        val bh = (h * renderScale).roundToInt().coerceAtLeast(1)
        post { if (width == w && height == h) holder.setFixedSize(bw, bh) }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!playing) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointerId = event.getPointerId(0); gestureDone = false
                gesture.down(event.x, event.y, event.eventTime)
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointerId)
                if (index >= 0 && !gestureDone) {
                    // Les points groupés d'un même événement sont rejoués : aucun geste n'est manqué.
                    for (h in 0 until event.historySize) apply(gesture.move(
                        event.getHistoricalX(index, h), event.getHistoricalY(index, h), event.getHistoricalEventTime(h)))
                    apply(gesture.move(event.getX(index), event.getY(index), event.eventTime))
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!gestureDone && pointerId != -1 && event.getPointerId(0) == pointerId) {
                    // Un coup de pouce court et net est un geste ; seul un doigt immobile est un tap (saut).
                    val swipe = gesture.up(event.x, event.y)
                    if (swipe != null) apply(swipe) else if (gesture.isTap) performClick()
                }
                pointerId = -1; parent?.requestDisallowInterceptTouchEvent(false)
            }
            MotionEvent.ACTION_CANCEL -> { pointerId = -1; gestureDone = true }
            // Deux mains : le dernier doigt posé est celui qu'on lit. Un pouce qui tient la tablette, posé
            // sur l'écran, n'empêche donc pas l'autre main de jouer.
            MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                pointerId = event.getPointerId(index); gestureDone = false
                gesture.down(event.getX(index), event.getY(index), event.eventTime)
            }
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == pointerId) {
                if (!gestureDone) {
                    val index = event.actionIndex
                    val swipe = gesture.up(event.getX(index), event.getY(index))
                    if (swipe != null) apply(swipe) else if (gesture.isTap) performClick()
                }
                pointerId = -1; gestureDone = true
            }
        }
        return true
    }

    private fun apply(swipe: CosmoRunGesture.Swipe?) {
        when (swipe) {
            CosmoRunGesture.Swipe.LEFT -> queueEvent { stage.game.moveLeft() }
            CosmoRunGesture.Swipe.RIGHT -> queueEvent { stage.game.moveRight() }
            CosmoRunGesture.Swipe.UP -> queueEvent { stage.game.jump() }
            CosmoRunGesture.Swipe.DOWN -> queueEvent { stage.game.slide() }
            null -> Unit
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (playing) queueEvent { stage.game.jump() }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!playing) return super.onKeyDown(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> apply(CosmoRunGesture.Swipe.LEFT)
            KeyEvent.KEYCODE_DPAD_RIGHT -> apply(CosmoRunGesture.Swipe.RIGHT)
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_SPACE -> apply(CosmoRunGesture.Swipe.UP)
            KeyEvent.KEYCODE_DPAD_DOWN -> apply(CosmoRunGesture.Swipe.DOWN)
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    private class DepthConfig : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            for (depth in intArrayOf(24, 16)) {
                val attributes = intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, depth, EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE)
                val configs = arrayOfNulls<EGLConfig>(1)
                val count = IntArray(1)
                if (egl.eglChooseConfig(display, attributes, configs, 1, count) && count[0] > 0) configs[0]?.let { return it }
            }
            error("OpenGL ES 2 configuration unavailable")
        }
    }
}
