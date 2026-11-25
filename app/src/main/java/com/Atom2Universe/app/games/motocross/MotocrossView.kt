package com.Atom2Universe.app.games.motocross

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import com.Atom2Universe.app.R
import com.Atom2Universe.app.games.motocross.MotoTrack.Look
import kotlin.math.*

/**
 * Simulation, dessin et commandes sur le thread UI : entrées, pause et reprises sont atomiques.
 * Les quatre gros boutons sont dessinés dans la terre, sous la piste, et se tiennent au doigt.
 */
class MotocrossView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs), Choreographer.FrameCallback {

    /** [meters] et [lives] ne servent qu'à la course sans fin. */
    data class Stats(val tenths: Int, val faults: Int, val endless: Boolean, val meters: Int, val lives: Int)
    var onStats: ((Stats) -> Unit)? = null
    /** Piste terminée : numéro de piste, secondes, chutes. Rend la médaille obtenue. */
    var onFinish: ((Int, Float, Int) -> Int)? = null
    /** Course sans fin terminée : numéro de la course, mètres parcourus. Rend le record d'avant. */
    var onEndlessOver: ((Int, Int) -> Int)? = null
    var onTrackChanged: ((Int) -> Unit)? = null

    private val prefs = context.getSharedPreferences("motocross_save", Context.MODE_PRIVATE)
    /** Les pistes du catalogue, puis les deux courses sans fin ([MotoCatalog.ENDLESS], [MotoCatalog.TRIAL]). */
    var trackIndex = prefs.getInt("track", 0).coerceIn(0, MotoCatalog.TRIAL); private set
    val endless get() = trackIndex >= MotoCatalog.ENDLESS
    private val trial get() = trackIndex == MotoCatalog.TRIAL
    // Une course sans fin interrompue reprend sur la même piste ; sinon on en tire une neuve.
    private var endlessSeed = prefs.getLong("endless_seed", 0L)
        .takeIf { it != 0L && endless && prefs.getInt("run_track", -1) == trackIndex } ?: freshSeed()
    private var track = if (endless) MotoEndless.build(endlessSeed, trial) else MotoCatalog.tracks[trackIndex].build()
    private var sim = MotoSim(track)
    // Les deux moitiés de chaque looping, tracées une fois.
    private var loopArcs = arcsOf(track)
    private val input = MotoSim.Input()
    private val pose = MotoPose()
    private val bikeArt = MotocrossArt()
    private var checkpoint = 0
    private var elapsed = 0f
    private var faults = 0
    private var started = false
    private var finished = false
    private var medal = 0
    /** Course sans fin : le plus loin atteint, et le record d'avant (pour l'écran de fin). */
    private var far = 0f
    private var bestBefore = 0
    private var crashAge = 0f
    private var running = false
    // Rappel d'image posté ; il s'arrête une fois l'arrivée figée.
    private var looping = false
    private var lastFrame = 0L
    private var accumulator = 0f
    private var hudClock = 0f
    private var clock = 0f
    private var camX = 0f
    private var camY = 0f
    private var zoom = 1f
    private var shake = 0f
    private var seenLandings = 0
    private var seenFlips = 0
    private var flipNotice = 0f
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val rect = RectF()
    private var sky: Shader? = null
    private val dp = resources.displayMetrics.density
    private val finishedTitle = context.getString(R.string.motocross_finished)
    private val overTitle = context.getString(R.string.motocross_endless_over)
    private val flipTitle = context.getString(R.string.motocross_flip)
    private var summary = ""
    private var recordLine = ""

    // Commandes : 0/1 pencher arrière/avant, 2 frein, 3 gaz, 4 nitro.
    private val buttons = Array(5) { RectF() }
    private val held = BooleanArray(5)
    private val pointers = IntArray(12) { -1 }
    private var buttonSize = 0f
    private var groundLine = 0f
    private var baseScale = 1f

    // Poussière et mottes : un petit lot de grains recyclés, sans allocation.
    private val grainX = FloatArray(GRAINS); private val grainY = FloatArray(GRAINS)
    private val grainVx = FloatArray(GRAINS); private val grainVy = FloatArray(GRAINS)
    private val grainLife = FloatArray(GRAINS); private val grainSize = FloatArray(GRAINS)
    private val grainClod = BooleanArray(GRAINS)
    private var grainNext = 0
    private var roostClock = 0f

    init {
        isFocusable = true
        isClickable = true
        contentDescription = context.getString(R.string.motocross_surface_description)
        // Une course interrompue reprend à son dernier point de passage.
        if (prefs.getInt("run_track", -1) == trackIndex) {
            checkpoint = prefs.getInt("run_checkpoint", 0).coerceIn(0, track.checkpoints.lastIndex)
            elapsed = prefs.getFloat("run_time", 0f)
            faults = prefs.getInt("run_faults", 0)
            far = prefs.getFloat("run_far", 0f)
            started = elapsed > 0f
        }
        sim.spawn(track.checkpoints[checkpoint])
        snapCamera()
    }

    private fun arcsOf(track: MotoTrack) = Array(track.loops.size * 2) {
        if (it % 2 == 0) MotoTrack.arc(track.loops[it / 2], -90f, 135f) else MotoTrack.arc(track.loops[it / 2], 45f, 270f)
    }

    fun clearControls() {
        held.fill(false); pointers.fill(-1)
        input.throttle = false; input.brake = false; input.lean = 0; input.nitro = false
    }

    fun resume() {
        if (running) return
        running = true; accumulator = 0f
        wake()
        reportStats()
    }

    fun pause() {
        running = false; looping = false
        Choreographer.getInstance().removeFrameCallback(this)
        clearControls()
        save()
        updateKeepAwake()
    }

    private fun wake() {
        if (running && !looping) {
            looping = true; lastFrame = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
        updateKeepAwake()
    }

    private fun updateKeepAwake() { keepScreenOn = running && !finished }

    override fun onDetachedFromWindow() { pause(); super.onDetachedFromWindow() }

    private fun freshSeed(): Long = (System.nanoTime() xor 0x5DEECE66DL) or 1L

    /** Retour au dernier point de passage. Hors chute, cela compte comme une chute. */
    fun retry() {
        if (finished) { restartTrack(); return }
        if (!sim.crashed) {
            faults++
            if (endless && faults >= MotoEndless.LIVES) { endRun(); invalidate(); wake(); return }
        }
        respawn()
    }

    private fun respawn() {
        sim.spawn(track.checkpoints[checkpoint])
        clearControls(); crashAge = 0f; accumulator = 0f
        snapCamera(); save(); reportStats(); invalidate(); wake()
    }

    /** Recommence la piste ; la course sans fin repart sur une piste neuve. */
    fun restartTrack() {
        if (endless) {
            endlessSeed = freshSeed()
            setTrack(MotoEndless.build(endlessSeed, trial))
        }
        checkpoint = 0; elapsed = 0f; faults = 0; started = false; finished = false; medal = 0; far = 0f
        sim.restart()
        clearControls(); crashAge = 0f; accumulator = 0f
        snapCamera(); save(); reportStats(); invalidate(); wake()
    }

    fun loadTrack(index: Int) {
        trackIndex = index.coerceIn(0, MotoCatalog.TRIAL)
        if (!endless) setTrack(MotoCatalog.tracks[trackIndex].build())
        restartTrack()
    }

    private fun setTrack(next: MotoTrack) {
        track = next
        sim = MotoSim(next)
        loopArcs = arcsOf(next)
    }

    private fun snapCamera() {
        pose.read(sim)
        camX = sim.x + 3.5f; camY = sim.y + .6f; zoom = 1f; shake = 0f
        seenLandings = sim.landings; seenFlips = sim.flips; flipNotice = 0f
        grainLife.fill(0f)
        ViewCompat.setStateDescription(this, if (finished) endTitle() else null)
    }

    private fun endTitle() = if (endless) overTitle else finishedTitle

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) { looping = false; return }
        // Dessin plafonné à ~60 i/s : l'image sautée reporte son temps sur la suivante.
        if (lastFrame != 0L && frameTimeNanos - lastFrame < MIN_FRAME_NANOS) {
            Choreographer.getInstance().postFrameCallback(this); return
        }
        val dt = if (lastFrame == 0L) 0f else ((frameTimeNanos - lastFrame) / 1e9f).coerceIn(0f, .05f)
        lastFrame = frameTimeNanos
        accumulator = min(accumulator + dt, .05f)
        clock += dt
        if (sim.crashed || finished) crashAge += dt
        while (accumulator >= MotoSim.H) {
            val wasCrashed = sim.crashed
            if (finished) { input.throttle = false; input.brake = true; input.lean = 0; input.nitro = false }
            if (!started && (input.throttle || input.brake || input.lean != 0)) started = true
            if (started && !finished && !sim.crashed) elapsed += MotoSim.H
            sim.step(input)
            if (sim.crashed && !wasCrashed && !finished) {
                faults++; crashAge = 0f; clearControls(); shake = 1f
                if (endless && faults >= MotoEndless.LIVES) endRun() else save()
            } else if (!sim.crashed && !finished) updateProgress()
            accumulator -= MotoSim.H
        }
        // Après une chute, la moto repart seule du dernier point de passage.
        if (sim.crashed && !finished && crashAge > CRASH_SECONDS) respawn()
        pose.read(sim)
        updateEffects(dt)
        updateCamera(dt)
        hudClock += dt
        if (hudClock >= .1f) { hudClock = 0f; reportStats() }
        invalidate()
        if (finished && crashAge > SETTLE_SECONDS) { looping = false; reportStats() }
        else Choreographer.getInstance().postFrameCallback(this)
    }

    private fun updateProgress() {
        val grounded = sim.rearGrounded || sim.frontGrounded
        // On valide un point de passage sur ses roues, jamais en le survolant.
        val next = checkpoint + 1
        if (next < track.checkpoints.size && sim.x >= track.checkpoints[next].x && grounded &&
            abs(sim.y - track.checkpoints[next].y) < 3f) {
            checkpoint = next; save()
        }
        if (sim.x > far) far = sim.x
        if (endless) {
            if (sim.x >= track.finish.x && grounded) endRun()
            return
        }
        if (sim.x >= track.finish.x && grounded) {
            finished = true; crashAge = 0f; clearControls()
            medal = onFinish?.invoke(trackIndex, elapsed, faults) ?: 0
            val tenths = (elapsed * 10f).toInt()
            summary = context.getString(R.string.motocross_run_summary, tenths / 600, tenths / 10 % 60, tenths % 10, faults)
            prefs.edit().remove("run_track").apply()
            reportStats(); updateKeepAwake()
            ViewCompat.setStateDescription(this, finishedTitle)
        }
    }

    /** Fin de la course sans fin : plus de vie, ou (en théorie) le bout de la piste. */
    private fun endRun() {
        finished = true; crashAge = 0f; clearControls()
        val meters = far.toInt()
        bestBefore = onEndlessOver?.invoke(trackIndex, meters) ?: 0
        summary = context.getString(R.string.motocross_meters, meters)
        recordLine = if (meters > bestBefore) context.getString(R.string.motocross_endless_record)
        else context.getString(R.string.motocross_endless_best, bestBefore)
        prefs.edit().remove("run_track").apply()
        reportStats(); updateKeepAwake()
        ViewCompat.setStateDescription(this, overTitle)
    }

    private fun updateCamera(dt: Float) {
        val smooth = 1f - exp(-4.5f * dt)
        // Devant un looping (rond ou ouvert), la caméra cadre tout le looping.
        val loop = track.loops.firstOrNull { abs(sim.x - it.cx) < it.r + 7f }?.let { MotoTrack.Loop(it.cx, it.cy, it.r) }
            ?: track.rides.firstOrNull { sim.x > it.entryX - 7f && sim.x < it.wallX + 3f }?.let { MotoTrack.Loop(it.frameX, it.frameY, it.frameR) }
        val vx = sim.vx[MotoSim.CHASSIS]
        val lookAhead = (3f + vx * .24f).coerceIn(-3f, 8.5f)
        val targetX = loop?.let { it.cx + (sim.x - it.cx) * .35f } ?: (sim.x + lookAhead)
        camX += (targetX - camX) * smooth
        val ground = track.groundY(sim.x)
        val ahead = track.groundY((sim.x + 9f).coerceAtMost(track.maxX))
        val targetY = loop?.let { it.cy - it.r * .35f } ?: (sim.y + .6f + ((ahead - ground) * .25f).coerceIn(-2.5f, 2.5f))
        camY += (targetY - camY) * (1f - exp(-3.5f * dt))
        val altitude = (sim.y - ground - 1f).coerceAtLeast(0f)
        // Devant un looping, on recule assez pour le voir en entier au-dessus du sol.
        val targetZoom = loop?.let { (groundLine / baseScale / (it.r * 2f + 2.5f)).coerceIn(.45f, 1f) }
            ?: (1f - (sim.speed / 26f).coerceIn(0f, 1f) * .26f - altitude * .02f).coerceIn(.6f, 1f)
        zoom += (targetZoom - zoom) * (1f - exp(-2.5f * dt))
        shake *= exp(-7f * dt)
        flipNotice = max(0f, flipNotice - dt)
    }

    private fun grain(x: Float, y: Float, vx: Float, vy: Float, size: Float, clod: Boolean) {
        val i = grainNext; grainNext = (grainNext + 1) % GRAINS
        grainX[i] = x; grainY[i] = y; grainVx[i] = vx; grainVy[i] = vy
        grainSize[i] = size; grainClod[i] = clod; grainLife[i] = 1f
    }

    private fun updateEffects(dt: Float) {
        for (i in 0 until GRAINS) if (grainLife[i] > 0f) {
            grainLife[i] -= dt * (if (grainClod[i]) 1.3f else 1.9f)
            grainX[i] += grainVx[i] * dt; grainY[i] += grainVy[i] * dt
            grainVy[i] -= (if (grainClod[i]) 11f else 2.5f) * dt
        }
        // La roue arrière projette de la terre quand elle pousse ou qu'elle patine.
        roostClock -= dt
        val slip = abs(sim.rearSlip)
        if (roostClock <= 0f && sim.rearGrounded && !sim.crashed && (slip > 1f || (input.throttle && sim.speed > 2f))) {
            roostClock = if (slip > 1f) .018f else .045f
            val power = 2f + min(slip, 8f) * .5f + sim.speed * .12f
            val a = noise(clock * 91f); val b = noise(clock * 57f + 3f)
            val gx = pose.rearX - .12f; val gy = pose.rearY - MotoSim.WHEEL_R + .06f
            grain(gx, gy, -power * (.5f + a), power * (.35f + b * .9f), .05f + b * .06f, true)
            if (a > .5f) grain(gx, gy, -power * .4f * a, .6f + b, .16f + a * .12f, false)
        }
        // Réception : nuage de poussière sous les roues, et l'écran encaisse le choc.
        if (sim.landings != seenLandings) {
            seenLandings = sim.landings
            val hit = (sim.landingSpeed / 9f).coerceIn(0f, 1f)
            if (hit > .15f) {
                shake = max(shake, hit * .8f)
                val count = (4 + hit * 8f).toInt()
                for (k in 0 until count) {
                    val side = if (k % 2 == 0) pose.rearX else pose.frontX
                    val base = (if (k % 2 == 0) pose.rearY else pose.frontY) - MotoSim.WHEEL_R + .05f
                    val a = noise(k * 7.3f + clock); val b = noise(k * 3.1f + clock * 2f)
                    grain(side, base, (a - .5f) * 6f * hit, .5f + b * 2.2f * hit, .18f + a * .2f, false)
                }
            }
        }
        if (sim.flips != seenFlips) { seenFlips = sim.flips; flipNotice = 1.4f }
    }

    private fun noise(v: Float): Float { val s = sin(v) * 43758.547f; return s - floor(s) }
    private fun rnd(i: Int, salt: Int): Float = noise(i * 12.9898f + salt * 78.233f)

    private fun reportStats() {
        onStats?.invoke(Stats((elapsed * 10f).toInt(), faults, endless, far.toInt(), (MotoEndless.LIVES - faults).coerceAtLeast(0)))
    }

    private fun save() {
        if (finished) return
        prefs.edit().putInt("track", trackIndex).putInt("run_track", trackIndex)
            .putInt("run_checkpoint", checkpoint).putFloat("run_time", elapsed).putInt("run_faults", faults)
            .putFloat("run_far", far).putLong("endless_seed", endlessSeed).apply()
    }

    // ── Commandes au doigt ──────────────────────────────────────────────────

    private fun buttonAt(x: Float, y: Float): Int {
        val pad = buttonSize * .14f
        for (b in buttons.indices) {
            if (b == 4 && sim.nitroStock == 0) continue
            val r = buttons[b]
            if (x >= r.left - pad && x <= r.right + pad && y >= r.top - pad && y <= r.bottom + pad) return b
        }
        return -1
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // Après une chute ou à l'arrivée, un doigt posé n'importe où suffit.
                if (finished || sim.crashed) { performClick(); return true }
                val index = event.actionIndex
                val id = event.getPointerId(index)
                if (id < pointers.size) pointers[id] = buttonAt(event.getX(index), event.getY(index))
            }
            MotionEvent.ACTION_MOVE -> for (index in 0 until event.pointerCount) {
                val id = event.getPointerId(index)
                // Un doigt peut glisser d'un bouton à son voisin sans se relever, et un doigt
                // resté posé pendant une chute reprend son bouton dès le nouveau départ.
                if (id < pointers.size) {
                    val over = buttonAt(event.getX(index), event.getY(index))
                    if (over >= 0) pointers[id] = over
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(event.actionIndex)
                if (id < pointers.size) pointers[id] = -1
            }
            MotionEvent.ACTION_CANCEL -> pointers.fill(-1)
        }
        if (finished || sim.crashed) return true
        held.fill(false)
        for (b in pointers) if (b >= 0) held[b] = true
        input.lean = if (held[0] && !held[1]) -1 else if (held[1] && !held[0]) 1 else 0
        input.brake = held[2]; input.throttle = held[3]; input.nitro = held[4]
        return true
    }

    /** Repartir tout de suite après une chute ; après l'arrivée, piste suivante (ou course sans fin neuve). */
    override fun performClick(): Boolean {
        super.performClick()
        if (finished) {
            if (crashAge > .6f) {
                if (endless) restartTrack()
                else { loadTrack((trackIndex + 1) % MotoCatalog.tracks.size); onTrackChanged?.invoke(trackIndex) }
            }
        } else if (sim.crashed && crashAge > .25f) respawn()
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        sky = LinearGradient(0f, 0f, 0f, h.toFloat(),
            intArrayOf(Color.rgb(28, 52, 84), Color.rgb(92, 140, 166), Color.rgb(236, 200, 150)),
            floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
        // Sur tablette, les boutons font deux fois la taille d'un bouton de téléphone.
        val big = min(w, h) >= 600 * dp
        buttonSize = (if (big) 132f else 76f) * dp
        val margin = (if (big) 22f else 12f) * dp
        val gap = (if (big) 16f else 10f) * dp
        val top = h - margin - buttonSize
        buttons[0].set(margin, top, margin + buttonSize, top + buttonSize)
        buttons[1].set(margin + buttonSize + gap, top, margin + 2f * buttonSize + gap, top + buttonSize)
        buttons[3].set(w - margin - buttonSize, top, w - margin, top + buttonSize)
        buttons[2].set(w - margin - 2f * buttonSize - gap, top, w - margin - buttonSize - gap, top + buttonSize)
        val small = buttonSize * .78f
        buttons[4].set(w - margin - small, top - gap - small, w - margin, top - gap)
        // La piste passe au-dessus des boutons : ils restent dans la terre.
        groundLine = (h - margin - buttonSize * 1.55f).coerceIn(h * .5f, h * .76f)
        baseScale = min(w / 22f, h / 11f).coerceAtLeast(1f)
    }

    // ── Dessin ──────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawSky(canvas)
        val scale = baseScale * zoom
        val anchorY = groundLine - 1.15f * scale
        val left = camX - width / (2f * scale) - 2f
        val right = camX + width / (2f * scale) + 2f
        val bottom = camY - (height - anchorY) / scale - 1f
        canvas.save()
        val jolt = shake * 9f * dp
        canvas.translate(width * .5f + sin(clock * 83f) * jolt, anchorY + cos(clock * 71f) * jolt)
        canvas.scale(scale, -scale)
        canvas.translate(-camX, -camY)
        drawBehind(canvas, left, right)
        drawGround(canvas, left, right, bottom)
        drawObjects(canvas, left, right)
        drawMarkers(canvas, left, right)
        drawShadow(canvas)
        drawGrains(canvas)
        if (sim.nitroTime > 0f) drawFlame(canvas)
        bikeArt.draw(canvas, pose)
        canvas.restore()
        drawSpeedLines(canvas)
        drawControls(canvas)
        drawHud(canvas, scale, anchorY)
    }

    private fun fill(color: Int) { ink.style = Paint.Style.FILL; ink.color = color; ink.shader = null }
    private fun stroke(color: Int, thickness: Float) {
        ink.style = Paint.Style.STROKE; ink.color = color; ink.strokeWidth = thickness; ink.shader = null
    }
    private fun line(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, thickness: Float) {
        stroke(color, thickness); canvas.drawLine(x1, y1, x2, y2, ink)
    }
    private fun circle(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        fill(color); canvas.drawCircle(x, y, radius, ink)
    }
    private fun trace(points: FloatArray, close: Boolean) {
        path.rewind()
        var i = 0
        while (i < points.size) { if (i == 0) path.moveTo(points[i], points[i + 1]) else path.lineTo(points[i], points[i + 1]); i += 2 }
        if (close) path.close()
    }

    /** Ciel, soleil, nuages, puis trois plans de relief qui défilent à des vitesses différentes. */
    private fun drawSky(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        fill(Color.rgb(34, 59, 78)); ink.shader = sky
        canvas.drawRect(0f, 0f, w, h, ink); ink.shader = null
        val sun = min(w, h) * .07f
        circle(canvas, w * .76f, h * .2f, sun * 2.2f, Color.argb(22, 255, 226, 174))
        circle(canvas, w * .76f, h * .2f, sun * 1.5f, Color.argb(34, 255, 226, 174))
        circle(canvas, w * .76f, h * .2f, sun, Color.rgb(252, 226, 176))
        val cloudStride = 260f * dp
        val cloudShift = camX * 1.2f * dp + clock * 4f * dp
        val firstCloud = floor(cloudShift / cloudStride).toInt() - 1
        fill(Color.argb(46, 255, 255, 255))
        for (i in firstCloud..firstCloud + ceil(w / cloudStride).toInt() + 2) {
            val cx = i * cloudStride - cloudShift + rnd(i, 1) * 120f * dp
            val cy = h * (.08f + rnd(i, 2) * .22f)
            val s = (34f + rnd(i, 3) * 30f) * dp
            canvas.drawOval(cx - s * 2f, cy - s * .5f, cx + s * 2f, cy + s * .5f, ink)
            canvas.drawOval(cx - s * 1.1f, cy - s * 1.05f, cx + s * .7f, cy + s * .3f, ink)
            canvas.drawOval(cx + s * .1f, cy - s * .8f, cx + s * 1.5f, cy + s * .35f, ink)
        }
        val lift = (camY * 1.5f * dp).coerceIn(-h * .08f, h * .12f)
        // Montagnes lointaines, sommets enneigés.
        var stride = 190f * dp
        var shift = camX * 1.6f * dp
        var first = floor(shift / stride).toInt() - 1
        val farBase = groundLine - h * .10f + lift * .3f
        path.rewind(); path.moveTo(-stride, h)
        for (i in first..first + ceil(w / stride).toInt() + 3) {
            val px = i * stride - shift
            path.lineTo(px - stride * .5f, farBase)
            path.lineTo(px, farBase - h * (.16f + rnd(i, 4) * .17f))
        }
        path.lineTo(w + stride, farBase); path.lineTo(w + stride, h); path.close()
        fill(MOUNTAIN); canvas.drawPath(path, ink)
        fill(Color.argb(150, 236, 242, 246))
        for (i in first..first + ceil(w / stride).toInt() + 3) {
            val px = i * stride - shift
            val peak = h * (.16f + rnd(i, 4) * .17f)
            val cap = peak * .26f
            path.rewind(); path.moveTo(px, farBase - peak)
            path.lineTo(px - stride * .5f * .26f, farBase - peak + cap)
            path.lineTo(px - stride * .04f, farBase - peak + cap * .7f)
            path.lineTo(px + stride * .07f, farBase - peak + cap * 1.05f)
            path.lineTo(px + stride * .5f * .26f, farBase - peak + cap); path.close()
            canvas.drawPath(path, ink)
        }
        // Deux rangées de collines boisées.
        for (layer in 0..1) {
            stride = (150f - layer * 30f) * dp
            shift = camX * (3.6f + layer * 3.4f) * dp
            first = floor(shift / stride).toInt() - 1
            val base = groundLine - h * (.03f - layer * .03f) + lift * (.6f + layer * .4f)
            val amp = h * (.075f - layer * .015f)
            path.rewind(); path.moveTo(-stride, h)
            var prevX = 0f; var prevY = 0f
            for (i in first..first + ceil(w / stride).toInt() + 3) {
                val px = i * stride - shift
                val py = base - amp * (.3f + rnd(i, 7 + layer))
                if (i == first) path.lineTo(px, py) else path.quadTo(prevX + stride * .5f, (prevY + py) * .5f - amp * .3f, px, py)
                prevX = px; prevY = py
            }
            path.lineTo(w + stride, h); path.close()
            fill(HILLS[layer]); canvas.drawPath(path, ink)
            // Sapins sur la crête.
            fill(PINES[layer])
            val treeStride = stride / 3f
            val firstTree = floor(shift / treeStride).toInt() - 1
            for (i in firstTree..firstTree + ceil(w / treeStride).toInt() + 3) {
                if (rnd(i, 11 + layer) < .35f) continue
                val px = i * treeStride - shift + rnd(i, 12) * treeStride * .5f
                val k = floor((px + shift) / stride).toInt()
                val t = (px + shift) / stride - k
                val y0 = base - amp * (.3f + rnd(k, 7 + layer)); val y1 = base - amp * (.3f + rnd(k + 1, 7 + layer))
                val py = y0 + (y1 - y0) * t - amp * .3f * 2f * t * (1f - t) + 4f * dp
                val th = (20f + rnd(i, 13) * 18f) * dp * (1f + layer * .35f)
                path.rewind(); path.moveTo(px - th * .28f, py); path.lineTo(px, py - th); path.lineTo(px + th * .28f, py); path.close()
                canvas.drawPath(path, ink)
            }
        }
    }

    /** Ce qui passe derrière le sol : arbres, fanions, clôture, piliers, objets à moitié enterrés. */
    private fun drawBehind(canvas: Canvas, left: Float, right: Float) {
        for (i in floor(left / 9f).toInt()..ceil(right / 9f).toInt()) {
            val x = i * 9f + rnd(i, 21) * 5f
            if (x < track.minX || x > track.maxX || rnd(i, 22) < .25f) continue
            val ground = track.groundY(x)
            val h = 3.2f + rnd(i, 23) * 2.6f
            line(canvas, x, ground - .4f, x, ground + h * .4f, Color.rgb(74, 56, 44), .2f)
            for (tier in 0..2) {
                val base = ground + h * (.2f + tier * .24f)
                val half = h * (.3f - tier * .07f)
                fill(if (tier == 1) Color.rgb(46, 92, 86) else Color.rgb(38, 78, 76))
                path.rewind(); path.moveTo(x - half, base); path.lineTo(x, base + h * .42f); path.lineTo(x + half, base); path.close()
                canvas.drawPath(path, ink)
            }
        }
        // Clôture de piquets et de corde le long des portions roulantes.
        var prevX = Float.NaN; var prevY = 0f
        for (i in floor(left / 2.4f).toInt()..ceil(right / 2.4f).toInt()) {
            val x = i * 2.4f + .7f
            if (x < track.minX + 1f || x > track.maxX - 1f) { prevX = Float.NaN; continue }
            val ground = track.groundY(x)
            if (abs(track.groundY(x + .4f) - track.groundY(x - .4f)) > .5f) { prevX = Float.NaN; continue }
            line(canvas, x, ground - .2f, x, ground + .95f, FENCE, .09f)
            if (!prevX.isNaN()) {
                line(canvas, prevX, prevY + .85f, x, ground + .85f, FENCE_ROPE, .035f)
                line(canvas, prevX, prevY + .5f, x, ground + .5f, FENCE_ROPE, .035f)
            }
            prevX = x; prevY = ground
        }
        // Fanions.
        for (i in floor(left / 34f).toInt()..ceil(right / 34f).toInt()) {
            val x = i * 34f + 17f
            if (x < track.minX + 8f || x > track.finish.x - 6f) continue
            val ground = track.groundY(x)
            line(canvas, x, ground - .2f, x, ground + 4.4f, Color.rgb(196, 206, 214), .08f)
            val wave = sin(clock * 5f + i) * .18f
            fill(PENNANTS[Math.floorMod(i, PENNANTS.size)])
            path.rewind(); path.moveTo(x, ground + 4.4f); path.lineTo(x + 1.5f, ground + 4.05f + wave)
            path.lineTo(x, ground + 3.6f); path.close(); canvas.drawPath(path, ink)
        }
        val pillar = Color.rgb(74, 98, 112)
        for (deck in track.decks) {
            val pts = deck.points
            if (pts[pts.size - 2] < left || pts[0] > right) continue
            var next = pts[0] + .6f
            var i = 0
            while (i + 3 < pts.size) {
                if (pts[i] >= next) {
                    val floor = track.groundY(pts[i])
                    line(canvas, pts[i], floor - .3f, pts[i], pts[i + 1] - .2f, DARK, .30f)
                    line(canvas, pts[i], floor - .3f, pts[i], pts[i + 1] - .2f, pillar, .22f)
                    next = pts[i] + 5f
                }
                i += 2
            }
        }
        for (loop in track.loops) {
            if (loop.cx + loop.r < left || loop.cx - loop.r > right) continue
            for (side in -1..1 step 2) {
                val x = loop.cx + side * (loop.r + .5f)
                line(canvas, x, loop.cy - loop.r - .3f, x, loop.cy + .6f, DARK, .30f)
                line(canvas, x, loop.cy - loop.r - .3f, x, loop.cy + .6f, pillar, .22f)
                line(canvas, x, loop.cy + .6f, loop.cx + side * loop.r * .72f, loop.cy + loop.r * .7f, pillar, .16f)
                line(canvas, x, loop.cy - loop.r * .4f, loop.cx + side * loop.r * .96f, loop.cy - loop.r * .2f, pillar, .16f)
            }
        }
        for (ride in track.rides) {
            if (ride.endX < left || ride.leftX - 2f > right) continue
            // Piliers sous la passerelle de sortie et sous le sommet du looping.
            val pts = ride.exit
            var next = ride.leftX + 3f
            var i = 0
            while (i + 1 < pts.size) {
                if (pts[i] >= next && pts[i + 1] > track.groundY(pts[i]) + .8f) {
                    val floor = track.groundY(pts[i])
                    line(canvas, pts[i], floor - .3f, pts[i], pts[i + 1] - .2f, DARK, .30f)
                    line(canvas, pts[i], floor - .3f, pts[i], pts[i + 1] - .2f, pillar, .22f)
                    next = pts[i] + 4.5f
                }
                i += 2
            }
            val floor = ride.groundY
            for (x in floatArrayOf(ride.leftX - .5f, ride.wallX + .5f)) {
                line(canvas, x, floor - .3f, x, ride.topY + .4f, DARK, .30f)
                line(canvas, x, floor - .3f, x, ride.topY + .4f, pillar, .22f)
            }
            line(canvas, ride.leftX - .5f, ride.topY + .4f, ride.wallX + .5f, ride.topY + .4f, pillar, .16f)
        }
        for (disc in track.discs) if (disc.x + disc.r > left && disc.x - disc.r < right) drawDisc(canvas, disc.x, disc.y, disc.r, 0f, disc.look)
        for (s in track.seesaws) {
            if (s.x + s.half < left || s.x - s.half > right) continue
            val floor = track.groundY(s.x)
            fill(DARK)
            path.rewind(); path.moveTo(s.x - .55f, floor - .1f); path.lineTo(s.x, s.y - MotoTrack.Seesaw.THICK + .06f)
            path.lineTo(s.x + .55f, floor - .1f); path.close(); canvas.drawPath(path, ink)
            fill(STEEL)
            path.rewind(); path.moveTo(s.x - .44f, floor - .1f); path.lineTo(s.x, s.y - MotoTrack.Seesaw.THICK - .04f)
            path.lineTo(s.x + .44f, floor - .1f); path.close(); canvas.drawPath(path, ink)
        }
    }

    private fun groundIndex(x: Float): Int {
        val g = track.ground
        var lo = 0
        var hi = g.size / 2 - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (g[mid * 2] <= x) lo = mid else hi = mid - 1
        }
        return lo
    }

    private fun drawGround(canvas: Canvas, left: Float, right: Float, bottom: Float) {
        val g = track.ground
        val first = groundIndex(left)
        val last = min(g.size / 2 - 1, groundIndex(right) + 1)
        path.rewind(); path.moveTo(g[first * 2], bottom)
        for (i in first..last) path.lineTo(g[i * 2], g[i * 2 + 1])
        path.lineTo(g[last * 2], bottom); path.close()
        fill(EARTH); canvas.drawPath(path, ink)
        // Strates et cailloux pris dans la terre : la même piste garde le même aspect.
        for (depth in 1..5) {
            path.rewind()
            for (i in first..last) {
                val x = g[i * 2]
                val y = g[i * 2 + 1] - .35f - depth * .8f + sin(x * .6f + depth * 1.7f) * .12f
                if (i == first) path.moveTo(x, y) else path.lineTo(x, y)
            }
            stroke(if (depth % 2 == 0) STRATA_LIGHT else STRATA_DARK, .11f); canvas.drawPath(path, ink)
        }
        for (i in floor(left / 1.7f).toInt()..ceil(right / 1.7f).toInt()) {
            if (rnd(i, 31) < .45f) continue
            val x = i * 1.7f + rnd(i, 32)
            if (x < track.minX || x > track.maxX) continue
            val y = track.groundY(x) - .7f - rnd(i, 33) * 3.6f
            val s = .1f + rnd(i, 34) * .2f
            fill(if (rnd(i, 35) > .5f) STONE else STONE_DARK)
            canvas.drawOval(x - s * 1.3f, y - s * .75f, x + s * 1.3f, y + s * .75f, ink)
            fill(STONE_LIGHT); canvas.drawOval(x - s * .9f, y + s * .05f, x + s * .2f, y + s * .5f, ink)
        }
        // Couche de terre battue sous la surface, puis le liseré clair de la piste.
        path.rewind()
        for (i in first..last) if (i == first) path.moveTo(g[i * 2], g[i * 2 + 1]) else path.lineTo(g[i * 2], g[i * 2 + 1])
        canvas.save(); canvas.translate(0f, -.2f)
        stroke(TOPSOIL, .36f); canvas.drawPath(path, ink)
        canvas.restore()
        stroke(DARK, .19f); canvas.drawPath(path, ink)
        stroke(TRACK, .13f); canvas.drawPath(path, ink)
        stroke(TRACK_LIGHT, .035f); canvas.drawPath(path, ink)
    }

    private fun drawObjects(canvas: Canvas, left: Float, right: Float) {
        for (poly in track.polys) {
            val p = poly.points
            var lo = p[0]; var hi = p[0]; var top = p[1]; var low = p[1]
            var i = 2
            while (i < p.size) { lo = min(lo, p[i]); hi = max(hi, p[i]); top = max(top, p[i + 1]); low = min(low, p[i + 1]); i += 2 }
            if (hi < left || lo > right) continue
            trace(p, true)
            fill(when (poly.look) {
                Look.CONTAINER -> Color.rgb(46, 110, 136)
                Look.ROCK, Look.CONCRETE -> Color.rgb(131, 143, 142)
                Look.STEEL -> STEEL
                Look.WOOD -> Color.rgb(196, 146, 88)
                else -> Color.rgb(184, 130, 74)
            })
            canvas.drawPath(path, ink)
            canvas.save(); canvas.clipPath(path)
            when (poly.look) {
                Look.CONTAINER -> {
                    var x = lo + .22f
                    while (x < hi) { line(canvas, x, low, x, top, Color.rgb(34, 88, 112), .09f); line(canvas, x + .12f, low, x + .12f, top, Color.rgb(72, 138, 162), .04f); x += .44f }
                    fill(Color.argb(60, 0, 0, 0)); canvas.drawRect(lo, low, hi, low + .22f, ink)
                    fill(Color.rgb(72, 138, 162)); canvas.drawRect(lo, top - .12f, hi, top, ink)
                    line(canvas, hi - .3f, low + .1f, hi - .3f, top - .15f, STEEL, .05f)
                    line(canvas, hi - .6f, low + .1f, hi - .6f, top - .15f, STEEL, .05f)
                }
                Look.CRATE -> {
                    var x = lo
                    while (x < hi - .1f) {
                        val w = min(top - low, hi - x).coerceAtLeast(.4f).coerceAtMost(hi - x)
                        // Une caisse : planches, cadre et croisillon.
                        var y = low + .2f
                        while (y < top) { line(canvas, x, y, x + w, y, Color.rgb(150, 102, 56), .025f); y += .2f }
                        line(canvas, x + .06f, low + .06f, x + w - .06f, top - .06f, Color.rgb(140, 94, 50), .1f)
                        stroke(Color.rgb(140, 94, 50), .13f); canvas.drawRect(x + .065f, low + .065f, x + w - .065f, top - .065f, ink)
                        stroke(DARK, .05f); canvas.drawRect(x, low, x + w, top, ink)
                        x += w
                    }
                    fill(Color.argb(46, 255, 255, 255)); canvas.drawRect(lo, top - .07f, hi, top, ink)
                }
                Look.WOOD -> {
                    // Rampe en planches : lattes en travers et jambes de force.
                    var x = lo + .3f
                    while (x < hi) { line(canvas, x, low, x, top, Color.rgb(160, 112, 64), .04f); x += .3f }
                    line(canvas, lo, low, hi, low, Color.rgb(140, 94, 50), .12f)
                }
                else -> {
                    line(canvas, lo, top - .1f, hi, top - .1f, Color.argb(60, 255, 255, 255), .08f)
                }
            }
            canvas.restore()
            stroke(DARK, .07f); canvas.drawPath(path, ink)
        }
        for (deck in track.decks) {
            val p = deck.points
            if (p[p.size - 2] < left || p[0] > right) continue
            // Poutre en treillis : membrure basse et diagonales sous le tablier.
            var lastX = p[0]; var lastY = p[1]; var down = true
            var i = 2
            while (i + 1 < p.size) {
                if (p[i] - lastX >= 1.1f) {
                    if (down) line(canvas, lastX, lastY - .1f, p[i], p[i + 1] - .62f, GIRDER, .07f)
                    else line(canvas, lastX, lastY - .62f, p[i], p[i + 1] - .1f, GIRDER, .07f)
                    down = !down; lastX = p[i]; lastY = p[i + 1]
                }
                i += 2
            }
            trace(p, false)
            canvas.save(); canvas.translate(0f, -.62f)
            stroke(GIRDER, .09f); canvas.drawPath(path, ink)
            canvas.restore()
            stroke(DARK, .34f); canvas.drawPath(path, ink)
            stroke(STEEL, .24f); canvas.drawPath(path, ink)
            stroke(WHITE, .05f); canvas.drawPath(path, ink)
        }
        for ((id, loop) in track.loops.withIndex()) {
            if (loop.cx + loop.r < left || loop.cx - loop.r > right) continue
            // La moitié que la moto suit est dessinée par-dessus l'autre.
            val active = sim.loopPhase[id]
            for (pass in 0..1) {
                val half = if (pass == 0) 1 - active else active
                trace(loopArcs[id * 2 + half], false)
                stroke(DARK, .5f); canvas.drawPath(path, ink)
                stroke(if (half == 0) STEEL else LOOP_BACK, .34f); canvas.drawPath(path, ink)
                stroke(WHITE, .05f); canvas.drawPath(path, ink)
            }
        }
        for ((j, ride) in track.rides.withIndex()) {
            if (ride.endX < left || ride.leftX - 2f > right) continue
            // Comme les loopings ronds : la moitié que la moto suit passe par-dessus l'autre.
            val active = sim.loopPhase[track.loops.size + j]
            for (pass in 0..1) {
                val half = if (pass == 0) 1 - active else active
                trace(if (half == 0) ride.entry else ride.exit, false)
                stroke(DARK, .5f); canvas.drawPath(path, ink)
                stroke(if (half == active) STEEL else LOOP_BACK, .34f); canvas.drawPath(path, ink)
                stroke(WHITE, .05f); canvas.drawPath(path, ink)
            }
        }
        for ((i, s) in track.seesaws.withIndex()) {
            if (s.x + s.half < left || s.x - s.half > right) continue
            val thick = MotoTrack.Seesaw.THICK
            canvas.save(); canvas.translate(s.x, s.y)
            canvas.rotate(Math.toDegrees(sim.seesawAngle(i).toDouble()).toFloat())
            fill(Color.rgb(196, 146, 88)); canvas.drawRect(-s.half, -thick, s.half, 0f, ink)
            line(canvas, -s.half, -thick * .5f, s.half, -thick * .5f, Color.rgb(160, 112, 64), .025f)
            stroke(DARK, .06f); canvas.drawRect(-s.half, -thick, s.half, 0f, ink)
            circle(canvas, 0f, -thick / 2f, .11f, DARK); circle(canvas, 0f, -thick / 2f, .05f, STEEL)
            canvas.restore()
        }
        for ((i, prop) in track.props.withIndex()) {
            val x = sim.propX(i)
            if (x + prop.r > left && x - prop.r < right) drawDisc(canvas, x, sim.propY(i), prop.r, sim.propAngle(i), prop.look)
        }
    }

    private fun drawDisc(canvas: Canvas, x: Float, y: Float, r: Float, angle: Float, look: Look) {
        when (look) {
            Look.PIPE -> {
                circle(canvas, x, y, r, Color.rgb(156, 164, 166))
                circle(canvas, x, y, r * .76f, Color.rgb(40, 50, 58))
                stroke(Color.rgb(196, 204, 206), .05f); canvas.drawCircle(x, y, r * .88f, ink)
                stroke(DARK, .06f); canvas.drawCircle(x, y, r, ink)
            }
            Look.TYRE -> {
                circle(canvas, x, y, r, Color.rgb(26, 30, 36))
                for (k in 0 until 14) {
                    val a = k * PI.toFloat() / 7f
                    line(canvas, x + cos(a) * r * .86f, y + sin(a) * r * .86f, x + cos(a + .12f) * r, y + sin(a + .12f) * r, Color.rgb(58, 64, 72), .07f)
                }
                circle(canvas, x, y, r * .5f, EARTH_DEEP)
                stroke(Color.rgb(70, 76, 84), .05f); canvas.drawCircle(x, y, r * .62f, ink)
            }
            Look.BOULDER -> {
                circle(canvas, x, y, r, Color.rgb(120, 128, 130))
                circle(canvas, x - r * .25f, y + r * .25f, r * .5f, Color.rgb(146, 154, 156))
                stroke(DARK, .06f); canvas.drawCircle(x, y, r, ink)
            }
            Look.BARREL -> {
                circle(canvas, x, y, r, Color.rgb(196, 80, 62))
                stroke(Color.rgb(232, 122, 96), .06f); canvas.drawCircle(x, y, r * .78f, ink)
                stroke(Color.rgb(150, 54, 44), .05f); canvas.drawCircle(x, y, r * .5f, ink)
                line(canvas, x - cos(angle) * r * .3f, y - sin(angle) * r * .3f, x + cos(angle) * r * .3f, y + sin(angle) * r * .3f, DARK, .07f)
                stroke(DARK, .06f); canvas.drawCircle(x, y, r, ink)
            }
            else -> {
                // Rondin vu en bout : écorce, bois clair, cernes et une fente.
                circle(canvas, x, y, r, Color.rgb(96, 66, 44))
                circle(canvas, x, y, r * .84f, Color.rgb(212, 168, 110))
                stroke(Color.rgb(168, 122, 74), .03f)
                canvas.drawCircle(x, y, r * .6f, ink); canvas.drawCircle(x, y, r * .36f, ink); canvas.drawCircle(x, y, r * .14f, ink)
                line(canvas, x, y, x + r * .5f, y + r * .55f, Color.rgb(150, 104, 62), .03f)
                stroke(DARK, .05f); canvas.drawCircle(x, y, r, ink)
            }
        }
    }

    private fun drawMarkers(canvas: Canvas, left: Float, right: Float) {
        for (index in 1 until track.checkpoints.size) {
            val spot = track.checkpoints[index]
            if (spot.x < left || spot.x > right) continue
            val passed = index <= checkpoint
            val color = if (passed) MINT else Color.rgb(228, 236, 238)
            line(canvas, spot.x, spot.y, spot.x, spot.y + 2.5f, DARK, .14f)
            line(canvas, spot.x, spot.y, spot.x, spot.y + 2.5f, Color.rgb(196, 206, 214), .08f)
            val wave = sin(clock * 6f + index) * .1f
            path.rewind(); path.moveTo(spot.x, spot.y + 2.5f); path.lineTo(spot.x + .55f, spot.y + 2.42f + wave)
            path.lineTo(spot.x + 1.1f, spot.y + 2.3f - wave); path.lineTo(spot.x + 1.1f, spot.y + 1.7f - wave)
            path.lineTo(spot.x + .55f, spot.y + 1.82f + wave); path.lineTo(spot.x, spot.y + 1.9f); path.close()
            fill(color); canvas.drawPath(path, ink)
            stroke(DARK, .05f); canvas.drawPath(path, ink)
        }
        // Portique de départ et d'arrivée : deux poteaux et une banderole à damier.
        for (gate in 0..1) {
            val gx = if (gate == 0) -1.6f else track.finish.x
            val gy = if (gate == 0) track.checkpoints[0].y else track.finish.y
            if (gx < left - 4f || gx > right + 4f) continue
            for (post in 0..1) {
                val x = gx + post * 3.2f
                line(canvas, x, gy, x, gy + 4.6f, DARK, .22f)
                line(canvas, x, gy, x, gy + 4.6f, if (gate == 0) STEEL else GOLD, .14f)
            }
            fill(DARK); canvas.drawRect(gx - .1f, gy + 3.7f, gx + 3.3f, gy + 4.7f, ink)
            for (row in 0..1) for (col in 0..7) {
                fill(if ((row + col) % 2 == 0) WHITE else if (gate == 0) Color.rgb(58, 74, 92) else DARK)
                canvas.drawRect(gx + col * .4f, gy + 3.8f + row * .4f, gx + (col + 1) * .4f, gy + 4.2f + row * .4f, ink)
            }
        }
        for ((i, p) in track.pickups.withIndex()) {
            if (sim.picked[i] || p.x < left || p.x > right) continue
            val y = p.y + sin(clock * 3f + i) * .12f
            circle(canvas, p.x, y, .62f, Color.argb(36, 255, 226, 120))
            circle(canvas, p.x, y, .46f, Color.argb(56, 255, 226, 120))
            fill(DARK); canvas.drawRoundRect(p.x - .25f, y - .39f, p.x + .25f, y + .31f, .1f, .1f, ink)
            fill(Color.rgb(54, 122, 204)); canvas.drawRoundRect(p.x - .2f, y - .34f, p.x + .2f, y + .26f, .08f, .08f, ink)
            fill(Color.rgb(108, 170, 236)); canvas.drawRect(p.x - .15f, y - .28f, p.x - .08f, y + .2f, ink)
            fill(STEEL); canvas.drawRect(p.x - .08f, y + .26f, p.x + .08f, y + .4f, ink)
            bolt(canvas, p.x + .02f, y - .04f, .19f, 1f, GOLD)
        }
    }

    /** Petit éclair : la marque de la nitro. [up] vaut -1 quand l'axe Y pointe vers le bas. */
    private fun bolt(canvas: Canvas, x: Float, y: Float, s: Float, up: Float, color: Int) {
        fill(color)
        path.rewind(); path.moveTo(x + s * .25f, y + s * up); path.lineTo(x - s * .6f, y - s * .1f * up); path.lineTo(x - s * .05f, y - s * .1f * up)
        path.lineTo(x - s * .25f, y - s * up); path.lineTo(x + s * .6f, y + s * .15f * up); path.lineTo(x + s * .05f, y + s * .15f * up); path.close()
        canvas.drawPath(path, ink)
    }

    private fun drawShadow(canvas: Canvas) {
        val ground = track.groundY(pose.x)
        val gap = (pose.rearY - MotoSim.WHEEL_R - ground).coerceAtLeast(0f)
        if (gap > 7f) return
        val spread = 1.1f + gap * .12f
        fill(Color.argb((90f / (1f + gap * .7f)).toInt(), 0, 0, 0))
        canvas.drawOval(pose.x - spread, ground - .09f, pose.x + spread, ground + .05f, ink)
    }

    private fun drawGrains(canvas: Canvas) {
        for (i in 0 until GRAINS) if (grainLife[i] > 0f) {
            if (grainClod[i]) circle(canvas, grainX[i], grainY[i], grainSize[i], Color.argb((min(1f, grainLife[i] * 2f) * 255).toInt(), 96, 72, 52))
            else circle(canvas, grainX[i], grainY[i], grainSize[i] * (1.6f - grainLife[i] * .6f), Color.argb((grainLife[i] * 90).toInt(), 222, 190, 140))
        }
    }

    private fun drawFlame(canvas: Canvas) {
        val ca = cos(pose.angle); val sa = sin(pose.angle)
        val bx = pose.x - ca * .74f - sa * .26f; val by = pose.y - sa * .74f + ca * .26f
        val length = 1.3f + .35f * sin(clock * 60f)
        line(canvas, bx, by, bx - ca * length, by - sa * length, Color.argb(120, 246, 110, 60), .34f)
        line(canvas, bx, by, bx - ca * length * .8f, by - sa * length * .8f, Color.argb(220, 246, 160, 88), .22f)
        line(canvas, bx, by, bx - ca * length * .5f, by - sa * length * .5f, Color.rgb(255, 240, 190), .1f)
    }

    /** À grande vitesse, des traits filent dans le ciel. */
    private fun drawSpeedLines(canvas: Canvas) {
        val rush = ((sim.speed - 15f) / 9f).coerceIn(0f, 1f) + (if (sim.nitroTime > 0f) .6f else 0f)
        if (rush <= 0f || finished) return
        val alpha = (rush.coerceAtMost(1f) * 70f).toInt()
        for (k in 0 until 9) {
            val span = width + 300f * dp
            val x = span - ((clock * (900f + k * 140f) * dp + k * 517f * dp) % span)
            val y = groundLine * (.08f + rnd(k, 41) * .8f)
            val len = (60f + rnd(k, 42) * 120f) * dp * rush
            line(canvas, x, y, x + len, y, Color.argb(alpha, 255, 255, 255), 2f * dp)
        }
    }

    private fun drawControls(canvas: Canvas) {
        if (finished) return
        val round = buttonSize * .24f
        for (b in buttons.indices) {
            if (b == 4 && sim.nitroStock == 0) continue
            val r = buttons[b]
            val on = held[b]
            val tint = when (b) { 3 -> MINT; 2 -> ORANGE; 4 -> GOLD; else -> WHITE }
            fill(if (on) Color.argb(215, Color.red(tint) / 3, Color.green(tint) / 3, Color.blue(tint) / 3) else Color.argb(150, 16, 22, 30))
            canvas.drawRoundRect(r, round, round, ink)
            stroke(if (on) tint else Color.argb(190, Color.red(tint), Color.green(tint), Color.blue(tint)), 3f * dp)
            canvas.drawRoundRect(r, round, round, ink)
            val cx = r.centerX(); val cy = r.centerY(); val s = r.width()
            val mark = if (on) tint else Color.argb(235, 240, 244, 244)
            when (b) {
                0, 1 -> {
                    // Flèche tournante : dans quel sens la moto bascule.
                    canvas.save(); if (b == 1) canvas.scale(-1f, 1f, cx, cy)
                    val a = s * .24f
                    stroke(mark, s * .075f)
                    rect.set(cx - a, cy - a, cx + a, cy + a)
                    canvas.drawArc(rect, -30f, -250f, false, ink)
                    val tx = cx + cos(Math.toRadians(80.0)).toFloat() * a; val ty = cy + sin(Math.toRadians(80.0)).toFloat() * a
                    fill(mark)
                    path.rewind(); path.moveTo(tx + s * .15f, ty - s * .015f); path.lineTo(tx - s * .05f, ty - s * .13f); path.lineTo(tx - s * .04f, ty + s * .12f); path.close()
                    canvas.drawPath(path, ink)
                    canvas.restore()
                }
                2 -> { fill(mark); canvas.drawRoundRect(cx - s * .17f, cy - s * .17f, cx + s * .17f, cy + s * .17f, s * .04f, s * .04f, ink) }
                3 -> {
                    fill(mark)
                    path.rewind(); path.moveTo(cx - s * .15f, cy - s * .21f); path.lineTo(cx + s * .23f, cy); path.lineTo(cx - s * .15f, cy + s * .21f); path.close()
                    canvas.drawPath(path, ink)
                }
                else -> {
                    bolt(canvas, cx, cy - s * .06f, s * .26f, -1f, mark)
                    // Autant de points que de coups de nitro en réserve.
                    for (k in 0 until sim.nitroStock) circle(canvas, cx + (k - (sim.nitroStock - 1) / 2f) * s * .17f, cy + s * .33f, s * .05f, mark)
                }
            }
        }
    }

    private fun drawHud(canvas: Canvas, scale: Float, anchorY: Float) {
        val margin = 16f * dp
        val barWidth = width - margin * 2f
        // La course sans fin n'a pas de barre : on ne voit pas son bout.
        if (!endless) {
            fill(Color.argb(130, 13, 24, 36))
            canvas.drawRoundRect(margin, 10f * dp, width - margin, 16f * dp, 3f * dp, 3f * dp, ink)
            fill(MINT)
            val progress = (sim.x / track.finish.x).coerceIn(0f, 1f)
            canvas.drawRoundRect(margin, 10f * dp, margin + barWidth * progress, 16f * dp, 3f * dp, 3f * dp, ink)
            for (index in 1 until track.checkpoints.size) {
                val x = margin + barWidth * track.checkpoints[index].x / track.finish.x
                fill(if (index <= checkpoint) MINT else WHITE)
                canvas.drawRect(x - dp, 7f * dp, x + dp, 19f * dp, ink)
            }
        }
        val big = min(width, height) >= 600 * dp
        val unit = (if (big) 1.6f else 1f) * dp
        if (flipNotice > 0f && !finished) {
            // « Salto ! » s'envole au-dessus de la moto : une nitro vient d'être gagnée.
            val rise = (1.4f - flipNotice) * 40f * unit
            val sx = width * .5f + (pose.x - camX) * scale
            val sy = anchorY - (pose.y + 2f - camY) * scale - rise
            textPaint.textSize = 26f * unit
            textPaint.color = Color.argb((flipNotice.coerceAtMost(1f) * 255).toInt(), 242, 195, 108)
            canvas.drawText(flipTitle, sx, sy, textPaint)
        }
        if (!finished) return
        val fade = (crashAge / .4f).coerceIn(0f, 1f)
        fill(Color.argb((170 * fade).toInt(), 10, 20, 32))
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), ink)
        textPaint.color = MINT; textPaint.textSize = 30f * unit
        canvas.drawText(endTitle(), width / 2f, height * .34f, textPaint)
        textPaint.color = WHITE; textPaint.textSize = 19f * unit
        canvas.drawText(summary, width / 2f, height * .34f + 36f * unit, textPaint)
        if (endless) {
            textPaint.color = GOLD
            canvas.drawText(recordLine, width / 2f, height * .34f + 70f * unit, textPaint)
            return
        }
        // Trois médailles : bronze à l'arrivée, argent et or au chrono.
        val cy = height * .34f + 84f * unit
        for (m in 1..3) {
            val cx = width / 2f + (m - 2) * 50f * unit
            val got = medal >= m
            fill(if (got) MEDALS[m - 1] else Color.argb(90, 235, 242, 242))
            canvas.drawCircle(cx, cy, 17f * unit, ink)
            if (got) { stroke(Color.argb(150, 255, 255, 255), 2f * unit); canvas.drawCircle(cx, cy, 11f * unit, ink) }
        }
    }

    private companion object {
        const val MIN_FRAME_NANOS = 15_000_000L
        const val SETTLE_SECONDS = 2.5f
        const val CRASH_SECONDS = 1.3f
        const val GRAINS = 72
        val MOUNTAIN = Color.rgb(104, 134, 158)
        val HILLS = intArrayOf(Color.rgb(64, 104, 112), Color.rgb(44, 82, 88))
        val PINES = intArrayOf(Color.rgb(52, 90, 98), Color.rgb(34, 68, 74))
        val EARTH = Color.rgb(74, 56, 46)
        val EARTH_DEEP = Color.rgb(50, 38, 34)
        val STRATA_DARK = Color.rgb(62, 46, 38)
        val STRATA_LIGHT = Color.rgb(92, 70, 54)
        val STONE = Color.rgb(112, 104, 98)
        val STONE_DARK = Color.rgb(90, 82, 78)
        val STONE_LIGHT = Color.rgb(140, 132, 124)
        val TOPSOIL = Color.rgb(122, 88, 58)
        val TRACK = Color.rgb(198, 150, 92)
        val TRACK_LIGHT = Color.rgb(240, 204, 140)
        val FENCE = Color.rgb(132, 104, 76)
        val FENCE_ROPE = Color.rgb(214, 200, 170)
        val GIRDER = Color.rgb(96, 122, 138)
        val LOOP_BACK = Color.rgb(116, 150, 166)
        val DARK = Color.rgb(17, 27, 39)
        val WHITE = Color.rgb(235, 242, 242)
        val STEEL = Color.rgb(151, 174, 187)
        val MINT = Color.rgb(101, 225, 194)
        val GOLD = Color.rgb(242, 195, 108)
        val ORANGE = Color.rgb(246, 147, 88)
        val PENNANTS = intArrayOf(Color.rgb(246, 147, 88), Color.rgb(101, 225, 194), Color.rgb(235, 242, 242))
        val MEDALS = intArrayOf(Color.rgb(196, 128, 84), Color.rgb(196, 206, 214), Color.rgb(246, 200, 92))
    }
}
