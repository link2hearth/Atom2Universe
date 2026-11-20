package com.Atom2Universe.app.games.flipper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.games.spacefight.SfSprite
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.locks.LockSupport
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * L'écran du jeu. Le jeu se dessine dans une petite image, que cette vue agrandit sans lissage.
 * La table fait 360 pixels de large et au moins 584 de haut : l'agrandissement est le plus
 * grand qui la montre en entier, debout comme couché. La partie tourne sur son propre fil ; les
 * doigts lui parviennent par une file.
 */
class FlipperView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    SurfaceView(context, attrs), SurfaceHolder.Callback, Runnable {

    private var app: FlApp? = null
    private var makeApp: ((Int, Int) -> FlApp)? = null
    private val events = ConcurrentLinkedQueue<FloatArray>()
    private val pending = ConcurrentLinkedQueue<(FlApp) -> Unit>()
    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile private var resumed = false
    @Volatile private var surfaceReady = false
    private var hardware = true
    private var scale = 1f
    private var offX = 0
    private var offY = 0
    private var bitmap: Bitmap? = null
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }
    private val src = Rect(); private val dst = Rect()
    private var frameNanos = 8_333_333L

    init { holder.addCallback(this); isFocusable = true }

    /** [factory] construit le jeu une fois la taille de l'écran virtuel connue. */
    fun attach(factory: (Int, Int) -> FlApp) { makeApp = factory }

    fun send(action: (FlApp) -> Unit) { pending.add(action); events.add(floatArrayOf(-1f)) }

    fun hostResume() { resumed = true; startLoop() }
    fun hostPause() {
        resumed = false; running = false
        try { thread?.join(600) } catch (_: InterruptedException) {}
        thread = null
        app?.pause()
    }

    override fun surfaceCreated(holder: SurfaceHolder) { surfaceReady = true; startLoop() }
    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false; running = false
        try { thread?.join(600) } catch (_: InterruptedException) {}
        thread = null
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        // La table doit tenir tout entière ; à partir de 2, on reste sur un facteur entier.
        val raw = minOf(width / Fl.W.toFloat(), height / Fl.MIN_H.toFloat())
        scale = if (raw >= 2f) floor(raw) else raw.coerceAtLeast(1f)
        val vw = (width / scale).toInt().coerceIn(1, MAX_W); val vh = (height / scale).toInt().coerceIn(1, SfScreen.MAX_H)
        offX = ((width - vw * scale) / 2).toInt(); offY = ((height - vh * scale) / 2).toInt()
        frameNanos = (1_000_000_000.0 / (display?.refreshRate ?: 60f).coerceIn(30f, 144f)).toLong()
        send { it.resize(vw, vh) }
        if (app == null) app = makeApp?.invoke(vw, vh)
    }

    private fun startLoop() {
        if (!resumed || !surfaceReady || thread?.isAlive == true) return
        running = true
        thread = Thread(this, "Flipper").apply { start() }
    }

    override fun run() {
        var last = System.nanoTime()
        while (running) {
            val start = System.nanoTime()
            val game = app
            if (game == null) { LockSupport.parkNanos(8_000_000L); last = start; continue }
            drain(game)
            game.frame(((start - last) / 1e9f).coerceIn(0f, .05f))
            last = start
            present(game)
            // Jamais plus vite que nécessaire : c'est ce qui garde l'appareil froid, même sur un écran à 120 Hz.
            val rate = game.frameRate
            val left = (if (rate == 0) 0L else maxOf(frameNanos, 1_000_000_000L / rate)) - (System.nanoTime() - start)
            if (left > 200_000L) LockSupport.parkNanos(left - 150_000L)
        }
    }

    private fun drain(game: FlApp) {
        while (true) {
            val e = events.poll() ?: break
            when (e[0].toInt()) {
                -1 -> pending.poll()?.invoke(game)
                0 -> game.pointerDown(e[1].toInt(), e[2], e[3])
                1 -> game.pointerMove(e[1].toInt(), e[2], e[3])
                2 -> game.pointerUp(e[1].toInt(), e[2], e[3])
            }
        }
    }

    private fun present(game: FlApp) {
        val s = game.screen
        var bmp = bitmap
        if (bmp == null || bmp.height != s.h || bmp.width != s.w) { bmp?.recycle(); bmp = Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888); bitmap = bmp }
        bmp!!.setPixels(s.buf, 0, s.w, 0, 0, s.w, s.h)
        val canvas = lock() ?: return
        try {
            canvas.drawColor(Color.BLACK)
            // La secousse se compte en pixels du jeu : l'image saute d'un cran entier, jamais d'un demi.
            val k = game.shake
            val sx = if (k > 0f) ((Math.sin(System.nanoTime() / 1.1e7) * k * .5f).roundToInt() * scale).toInt() else 0
            val sy = if (k > 0f) ((Math.cos(System.nanoTime() / 0.9e7) * k * .5f).roundToInt() * scale).toInt() else 0
            src.set(0, 0, s.w, s.h)
            dst.set(offX + sx, offY + sy, offX + sx + (s.w * scale).roundToInt(), offY + sy + (s.h * scale).roundToInt())
            canvas.drawBitmap(bmp, src, dst, paint)
            // La bille et les batteurs, posés par-dessus à la finesse de l'écran : ils glissent et tournent
            // sans les marches d'escalier qu'aurait un objet calé sur les gros pixels du jeu.
            for (i in 0 until game.layerCount) {
                val l = game.layers[i]
                canvas.save()
                canvas.translate(dst.left + (l.x + .5f) * scale, dst.top + (l.y + .5f) * scale)
                canvas.rotate(Math.toDegrees(l.angle.toDouble()).toFloat())
                canvas.scale(scale, scale)
                canvas.drawBitmap(layerBitmap(l.sprite), -l.pivotX, -l.pivotY, paint)
                canvas.restore()
            }
        } finally { holder.unlockCanvasAndPost(canvas) }
    }

    private val layerBitmaps = HashMap<SfSprite, Bitmap>()

    private fun layerBitmap(s: SfSprite): Bitmap = layerBitmaps.getOrPut(s) {
        Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888).also { it.setPixels(s.px, 0, s.w, 0, 0, s.w, s.h) }
    }

    /** Canevas matériel si la surface l'accepte ; un refus vaut pour toujours. */
    private fun lock(): Canvas? {
        if (hardware) try { return holder.lockHardwareCanvas() } catch (_: Throwable) { hardware = false }
        return try { holder.lockCanvas() } catch (_: Throwable) { null }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        fun vx(i: Int) = (event.getX(i) - offX) / scale
        fun vy(i: Int) = (event.getY(i) - offY) / scale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                events.add(floatArrayOf(0f, event.getPointerId(i).toFloat(), vx(i), vy(i)))
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) events.add(floatArrayOf(1f, event.getPointerId(i).toFloat(), vx(i), vy(i)))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = event.actionIndex
                events.add(floatArrayOf(2f, event.getPointerId(i).toFloat(), vx(i), vy(i)))
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
            MotionEvent.ACTION_CANCEL -> for (i in 0 until event.pointerCount) events.add(floatArrayOf(2f, event.getPointerId(i).toFloat(), -999f, -999f))
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    private companion object { const val MAX_W = 1300 }
}

/** La sortie son : un fil qui demande ses échantillons à [FlChip] et les pousse vers le haut-parleur. */
class FlAudio {
    val chip = FlChip(RATE)
    private var thread: Thread? = null
    @Volatile private var running = false

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "FlipperAudio").apply { start() }
    }

    fun stop() {
        running = false
        try { thread?.join(500) } catch (_: InterruptedException) {}
        thread = null
    }

    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(min, BLOCK * 2 * 4))
                .build()
        } catch (e: Exception) { Log.w("FlipperAudio", "No audio output", e); return }
        if (track.state != AudioTrack.STATE_INITIALIZED) { track.release(); return }
        val block = ShortArray(BLOCK)
        try {
            track.play()
            while (running) {
                chip.render(block, BLOCK)
                if (track.write(block, 0, BLOCK, AudioTrack.WRITE_BLOCKING) < 0) break
            }
        } catch (e: Exception) { Log.w("FlipperAudio", "Audio stopped", e) }
        finally { try { track.pause(); track.flush() } catch (_: Exception) {}; track.release() }
    }

    private companion object { const val RATE = 48000; const val BLOCK = 256 }
}
