package com.Atom2Universe.app.games.bulles

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.ColorUtils
import com.Atom2Universe.app.R
import com.Atom2Universe.app.games.kit.Celebration
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Le plateau à l'écran : on pose le doigt n'importe où au-dessus du lanceur, la ligne de visée
 * montre le trajet (rebonds compris) et la case d'arrivée, on lâche pour tirer. Une touche sur
 * le bas du plateau échange la bulle en main avec la suivante.
 *
 * Le plateau est une vitre posée sur le ciel ; les bulles sont des petites bêtes ([BullesPainter]),
 * dessinées une fois par taille dans des images puis recopiées. La vue ne se redessine que pendant
 * un geste ou une animation : au repos, seules quelques bêtes clignent des yeux de temps en temps.
 */
@SuppressLint("ViewConstructor")
class BullesView(context: Context, private val skin: BullesSkin) : View(context) {

    var game: BullesGame? = null
        private set

    /** Après chaque tir posé ou échange : les compteurs ont changé. */
    var onChanged: (() -> Unit)? = null
    /** La partie vient de se finir (gagnée ou perdue). */
    var onFinished: (() -> Unit)? = null
    var sound: BullesSound? = null

    /** La fiche de fin est posée dessus : le plateau s'assombrit un peu. */
    var dimmed = false
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    private val painter = BullesPainter()
    private val celebration = Celebration(this)

    // Le plateau dans la vue : taille d'une bulle en pixels, coin haut gauche.
    private var cell = 1f
    private var left = 0f
    private var top = 0f
    private val field = RectF()
    private val clip = Path()

    private var aiming = false
    private var aimAngle = 0f
    private var guide: BullesBoard.Shot? = null
    private var downX = 0f
    private var downY = 0f
    private var moved = false

    private var flight: BullesBoard.Shot? = null
    private var flightAngle = 0f
    private var flightKind = 0
    private var flightAt = 0f

    private class Pop(val x: Float, val y: Float, val kind: Int, var wait: Float, var age: Float = 0f)
    private class Faller(var x: Float, var y: Float, val vx: Float, var vy: Float, val kind: Int, var wait: Float,
                         val spin: Float, var turn: Float = 0f)
    private class Gain(val x: Float, val y: Float, val label: String, var age: Float = 0f)
    private val pops = ArrayList<Pop>()
    private val fallers = ArrayList<Faller>()
    private val gains = ArrayList<Gain>()

    /** La bulle qui vient de se poser sans rien éclater : elle rebondit sur place un instant. */
    private var bumpCell = -1
    private var bumpAge = 0f
    /** La bulle en main qui arrive : elle grossit en un instant. */
    private var handAge = 1f

    /** Décalage vertical du plateau en cours de rattrapage (plafond qui descend, rangée qui arrive). */
    private var slide = 0f
    private var lastFrame = 0L
    private val random = Random(System.nanoTime())

    /** Les images des bulles à la taille du plateau : une par sorte et par expression. */
    private val sprites = arrayOfNulls<Bitmap>((BullesBoard.COLORS + 1) * BullesPainter.MOODS)
    private val blinking = HashSet<Int>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val image = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val arrow = Path()
    private val box = RectF()
    private var dots: DashPathEffect? = null

    fun load(game: BullesGame) {
        clear()
        this.game = game
        handAge = 0f
        lastFrame = 0L
        invalidate()
    }

    /** Plus de partie à montrer (un niveau se prépare) : le plateau reste vide. */
    fun unload() {
        clear()
        game = null
        invalidate()
    }

    private fun clear() {
        aiming = false
        guide = null
        flight = null
        pops.clear()
        fallers.clear()
        gains.clear()
        blinking.clear()
        bumpCell = -1
        slide = 0f
        dimmed = false
        celebration.cancel()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val pad = 8f * resources.displayMetrics.density
        cell = min((w - 2 * pad) / BullesBoard.WIDTH, (h - 2 * pad) / BullesBoard.HEIGHT).coerceAtLeast(1f)
        left = (w - BullesBoard.WIDTH * cell) / 2f
        top = (h - BullesBoard.HEIGHT * cell) / 2f
        field.set(left, top, left + BullesBoard.WIDTH * cell, top + BullesBoard.HEIGHT * cell)
        clip.rewind()
        clip.addRoundRect(field, CORNER * cell, CORNER * cell, Path.Direction.CW)
        dots = DashPathEffect(floatArrayOf(0.01f * cell, 0.36f * cell), 0f)
        for (i in sprites.indices) {
            sprites[i]?.recycle()
            sprites[i] = null
        }
    }

    // ── Les images des bulles ────────────────────────────────────────────────

    private fun sprite(kind: Int, mood: Int): Bitmap {
        val index = kind * BullesPainter.MOODS + mood
        sprites[index]?.let { return it }
        val size = ceil(cell * BullesPainter.REACH).toInt().coerceAtLeast(2)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        painter.draw(Canvas(bitmap), size / 2f, size / 2f, cell / 2f, kind, mood = mood)
        sprites[index] = bitmap
        return bitmap
    }

    /** Une bulle du plateau, de la taille d'une case fois [scale]. */
    private fun bubble(canvas: Canvas, x: Float, y: Float, kind: Int, mood: Int = BullesPainter.OPEN,
                       alpha: Float = 1f, scale: Float = 1f, turn: Float = 0f) {
        val bitmap = sprite(kind, mood)
        val half = bitmap.width / 2f
        image.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        val changed = scale != 1f || turn != 0f
        if (changed) {
            canvas.save()
            if (turn != 0f) canvas.rotate(turn, x, y)
            if (scale != 1f) canvas.scale(scale, scale, x, y)
        }
        canvas.drawBitmap(bitmap, x - half, y - half, image)
        if (changed) canvas.restore()
    }

    // ── Les clignements ──────────────────────────────────────────────────────

    private val blinkOn = Runnable {
        val g = game
        if (g != null && isShown && g.status == BullesStatus.PLAYING && flight == null && pops.isEmpty()) {
            val filled = g.board.cells.indices.filter { g.board.cells[it] in 0 until BullesBoard.COLORS }
            if (filled.isNotEmpty()) {
                repeat(min(filled.size, 1 + random.nextInt(3))) { blinking += filled[random.nextInt(filled.size)] }
                invalidate()
            }
        }
        postDelayed(blinkOff, 150L)
    }
    private val blinkOff: Runnable = Runnable {
        if (blinking.isNotEmpty()) {
            blinking.clear()
            invalidate()
        }
        postDelayed(blinkOn, 1600L + random.nextInt(2600))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        postDelayed(blinkOn, 2000L)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(blinkOn)
        removeCallbacks(blinkOff)
        celebration.cancel()
        super.onDetachedFromWindow()
    }

    // ── Le geste ─────────────────────────────────────────────────────────────

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val g = game ?: return false
        if (g.status != BullesStatus.PLAYING || flight != null) {
            if (aiming) { aiming = false; guide = null; invalidate() }
            return true
        }
        val fx = (event.x - left) / cell
        val fy = (event.y - top) / cell
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = fx; downY = fy; moved = false
                aim(g, fx, fy)
            }
            MotionEvent.ACTION_MOVE -> {
                if ((fx - downX) * (fx - downX) + (fy - downY) * (fy - downY) > 0.16f) moved = true
                aim(g, fx, fy)
            }
            MotionEvent.ACTION_UP -> {
                if (aiming) shoot(g)
                else if (!moved && g.swap()) {
                    sound?.swap()
                    handAge = 0f
                    lastFrame = 0L
                    onChanged?.invoke()
                }
                aiming = false
                guide = null
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                aiming = false
                guide = null
                invalidate()
            }
        }
        return true
    }

    /** Le doigt au-dessus du lanceur vise ; plus bas, il ne vise plus (lâcher là annule le tir). */
    private fun aim(g: BullesGame, fx: Float, fy: Float) {
        val up = BullesBoard.LAUNCH_Y - fy
        if (up < 0.7f) {
            aiming = false
            guide = null
        } else {
            aimAngle = atan2(fx - BullesBoard.LAUNCH_X, up).coerceIn(-BullesBoard.MAX_ANGLE, BullesBoard.MAX_ANGLE)
            guide = g.trace(aimAngle)
            aiming = guide != null
        }
        invalidate()
    }

    private fun shoot(g: BullesGame) {
        val shot = g.trace(aimAngle) ?: return
        flight = shot
        flightAngle = aimAngle
        flightKind = g.current
        flightAt = 0f
        lastFrame = 0L
        blinking.clear()
    }

    /** La bulle arrive : le tir est joué pour de bon, et ce qu'il a fait part en animation. */
    private fun land(g: BullesGame) {
        val shot = flight
        flight = null
        val before = g.board.drop
        val scoreBefore = g.score
        val outcome = g.fire(flightAngle)
        if (outcome != null) {
            val result = outcome.result
            for (piece in result.popped) pops += Pop(piece.x, piece.y, piece.kind, piece.order * 0.04f)
            val delay = (result.popped.maxOfOrNull { it.order } ?: 0) * 0.04f + 0.05f
            for (piece in result.dropped) {
                fallers += Faller(piece.x, piece.y, (random.nextFloat() - 0.5f) * 3f, -random.nextFloat() * 2f,
                    piece.kind, delay + random.nextFloat() * 0.08f, (random.nextFloat() - 0.5f) * 420f)
            }
            val moved = g.board.drop - before + outcome.rowsAdded
            if (result.popped.isEmpty()) {
                sound?.stick()
                if (moved == 0) {
                    bumpCell = outcome.shot.row * BullesBoard.COLS + outcome.shot.col
                    bumpAge = 0f
                }
            } else {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                val steps = min(8, (result.popped.maxOf { it.order } + 1).coerceAtLeast(min(4, result.popped.size)))
                for (step in 0 until steps) postDelayed({ sound?.pop(step) }, (step * 55L))
                if (result.dropped.isNotEmpty()) postDelayed({ sound?.fall() }, (delay * 1000).toLong())
                val gained = g.score - scoreBefore
                if (gained > 0 && shot != null) {
                    val points = shot.points
                    gains += Gain(points[points.size - 2], points[points.size - 1],
                        context.getString(R.string.bulles_gain, gained))
                }
            }
            // Le plateau a déjà bougé dans le modèle : à l'écran, il rattrape en glissant.
            slide -= moved * BullesBoard.ROW_H
        }
        handAge = 0f
        // On est en plein dessin : les compteurs de l'écran se mettent à jour juste après.
        post { onChanged?.invoke() }
        if (g.status != BullesStatus.PLAYING) {
            if (g.status == BullesStatus.WON) celebration.start(skin.palette, sound = sound?.muted != true) else sound?.lost()
            post { onFinished?.invoke() }
        }
    }

    // ── Le dessin ────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        val density = resources.displayMetrics.density
        val corner = CORNER * cell
        paint.style = Paint.Style.FILL
        paint.color = skin.glass
        canvas.drawRoundRect(field, corner, corner, paint)
        val g = game
        if (g == null) {
            drawEdge(canvas, corner, density)
            return
        }
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L) 0f else (now - lastFrame).coerceAtMost(50L) / 1000f
        lastFrame = now
        step(g, dt)

        val board = g.board
        canvas.save()
        canvas.clipPath(clip)
        val bounce = celebration.scale
        if (bounce != 1f) canvas.scale(bounce, bounce, field.centerX(), field.centerY())

        // Le plafond descendu : un banc de nuages, la grille est accrochée dessous.
        val ceiling = (board.ceilingY + slide) * cell
        if (ceiling > 0.5f) {
            paint.color = skin.cloud
            canvas.drawRect(field.left, field.top, field.right, field.top + ceiling - 0.2f * cell, paint)
            var x = field.left + 0.25f * cell
            while (x < field.right + 0.5f * cell) {
                canvas.drawCircle(x, field.top + ceiling - 0.32f * cell, 0.4f * cell, paint)
                x += 0.62f * cell
            }
        }

        // La ligne du bas, en pointillés ronds : elle se voit mieux quand les bulles s'en approchent.
        val near = board.lowest() >= BullesBoard.LIMIT - 3
        line.color = ColorUtils.setAlphaComponent(skin.accent, if (near) 235 else 110)
        line.strokeWidth = (if (near) 0.13f else 0.1f) * cell
        line.pathEffect = dots
        val limit = field.top + BullesBoard.LIMIT_Y * cell
        canvas.drawLine(field.left + 0.3f * cell, limit, field.right - 0.3f * cell, limit, line)
        line.pathEffect = null

        for (row in 0 until BullesBoard.ROWS) {
            val y = top + (board.y(row) + slide) * cell
            if (y < field.top - cell) continue
            for (col in 0 until board.width(row)) {
                val kind = board[row, col]
                if (kind == BullesBoard.EMPTY) continue
                val index = row * BullesBoard.COLS + col
                val scale = if (index == bumpCell) 1f + 0.16f * sin(PI * bumpAge / BUMP_SECONDS).toFloat() else 1f
                val mood = if (index in blinking && kind != BullesBoard.GEM) BullesPainter.BLINK else BullesPainter.OPEN
                bubble(canvas, left + board.x(row, col) * cell, y, kind, mood, scale = scale)
            }
        }

        // Ce qui éclate rit, grossit et s'efface en étincelles ; ce qui tombe, tombe en tournant.
        val radius = cell / 2f
        for (pop in pops) {
            val t = (pop.age / POP_SECONDS).coerceIn(0f, 1f)
            val x = left + pop.x * cell
            val y = top + pop.y * cell
            if (pop.wait > 0f) bubble(canvas, x, y, pop.kind)
            else {
                bubble(canvas, x, y, pop.kind, BullesPainter.HAPPY, 1f - t * t, 1f + 0.4f * t)
                line.color = ColorUtils.setAlphaComponent(painter.light(pop.kind), ((1f - t) * 230).toInt())
                line.strokeWidth = 0.07f * cell
                canvas.drawCircle(x, y, radius * (0.9f + 0.9f * t), line)
                paint.color = ColorUtils.setAlphaComponent(painter.color(pop.kind), ((1f - t) * 255).toInt())
                for (i in 0 until 6) {
                    val angle = i * PI / 3 + pop.x
                    val reach = radius * (0.7f + 1.3f * t)
                    canvas.drawCircle(x + (cos(angle) * reach).toFloat(), y + (sin(angle) * reach).toFloat(),
                        0.09f * cell * (1f - t * 0.6f), paint)
                }
            }
        }
        for (faller in fallers) {
            bubble(canvas, left + faller.x * cell, top + faller.y * cell, faller.kind,
                if (faller.wait > 0f) BullesPainter.OPEN else BullesPainter.HAPPY, turn = faller.turn)
        }

        drawGuide(canvas, g)

        flight?.let { shot ->
            val p = pointAt(shot.points, flightAt)
            bubble(canvas, left + p[0] * cell, top + p[1] * cell, flightKind)
        }
        drawLauncher(canvas, g)
        drawGains(canvas)
        if (dimmed) canvas.drawColor(if (skin.night) 0x66140F2E else 0x4D4B3F66)
        canvas.restore()

        drawEdge(canvas, corner, density)
        celebration.drawOver(canvas, field, skin.palette)

        if (flight != null || pops.isNotEmpty() || fallers.isNotEmpty() || gains.isNotEmpty() || slide != 0f ||
            bumpCell >= 0 || handAge < 1f) postInvalidateOnAnimation()
        else lastFrame = 0L
    }

    private fun drawEdge(canvas: Canvas, corner: Float, density: Float) {
        line.pathEffect = null
        line.color = skin.glassEdge
        line.strokeWidth = 2.5f * density
        canvas.drawRoundRect(field, corner, corner, line)
    }

    private fun step(g: BullesGame, dt: Float) {
        flight?.let { shot ->
            flightAt += FLIGHT_SPEED * dt
            if (flightAt >= shot.length) land(g)
        }
        if (slide < 0f) slide = (slide + SLIDE_SPEED * dt).coerceAtMost(0f)
        if (handAge < 1f) handAge = (handAge + dt / HAND_SECONDS).coerceAtMost(1f)
        if (bumpCell >= 0) {
            bumpAge += dt
            if (bumpAge >= BUMP_SECONDS) bumpCell = -1
        }
        val popIterator = pops.iterator()
        while (popIterator.hasNext()) {
            val pop = popIterator.next()
            if (pop.wait > 0f) pop.wait -= dt else pop.age += dt
            if (pop.age >= POP_SECONDS) popIterator.remove()
        }
        val fallIterator = fallers.iterator()
        while (fallIterator.hasNext()) {
            val faller = fallIterator.next()
            if (faller.wait > 0f) { faller.wait -= dt; continue }
            faller.vy += GRAVITY * dt
            faller.x += faller.vx * dt
            faller.y += faller.vy * dt
            faller.turn += faller.spin * dt
            if (faller.y > BullesBoard.HEIGHT + 1f) fallIterator.remove()
        }
        val gainIterator = gains.iterator()
        while (gainIterator.hasNext()) {
            val gain = gainIterator.next()
            gain.age += dt
            if (gain.age >= GAIN_SECONDS) gainIterator.remove()
        }
    }

    /** La visée : des points le long du trajet, et la bulle en transparence sur la case où elle se posera. */
    private fun drawGuide(canvas: Canvas, g: BullesGame) {
        val shot = guide ?: return
        if (!aiming) return
        val color = if (skin.night) painter.light(g.current) else painter.deep(g.current)
        paint.style = Paint.Style.FILL
        val points = shot.points
        // Le dernier sommet est le centre de la case : les points s'arrêtent au contact.
        var carry = 0.9f
        var count = 0
        for (i in 2 until points.size - 2 step 2) {
            val ax = points[i - 2]; val ay = points[i - 1]
            val bx = points[i]; val by = points[i + 1]
            val length = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay))
            var at = carry
            while (at < length) {
                val k = at / length
                val x = left + (ax + (bx - ax) * k) * cell
                val y = top + (ay + (by - ay) * k) * cell
                val size = (if (count % 2 == 0) 0.1f else 0.07f) * cell
                paint.color = 0xE6FFFFFF.toInt()
                canvas.drawCircle(x, y, size + 0.03f * cell, paint)
                paint.color = color
                canvas.drawCircle(x, y, size, paint)
                at += GUIDE_GAP
                count++
            }
            carry = at - length
        }
        val x = left + points[points.size - 2] * cell
        val y = top + (points[points.size - 1]) * cell
        bubble(canvas, x, y, g.current, alpha = 0.45f)
        line.color = color
        line.strokeWidth = 0.07f * cell
        canvas.drawCircle(x, y, 0.47f * cell, line)
    }

    /**
     * Le lanceur : la bulle en main, blottie dans un nuage ; la suivante à sa gauche ; le stock et
     * le compte à rebours à droite.
     */
    private fun drawLauncher(canvas: Canvas, g: BullesGame) {
        val x = left + BullesBoard.LAUNCH_X * cell
        val y = top + BullesBoard.LAUNCH_Y * cell
        val playing = g.status == BullesStatus.PLAYING
        paint.style = Paint.Style.FILL
        paint.color = skin.cloud
        BullesSkin.cloud(canvas, x, y + 0.98f * cell, 2.7f * cell, paint)
        if (playing && flight == null && g.stock != 0) {
            val t = handAge
            bubble(canvas, x, y, g.current, scale = 0.6f + 0.4f * t + 0.12f * sin(PI * t).toFloat())
        }

        // La suivante, plus petite, sur son petit nuage, et les deux flèches de l'échange.
        if (playing && g.hasNext) {
            val nx = x - 2.45f * cell
            paint.color = skin.cloud
            BullesSkin.cloud(canvas, nx, y + 0.72f * cell, 1.5f * cell, paint)
            bubble(canvas, nx, y + 0.12f * cell, g.next, scale = 0.68f)
            line.color = skin.soft
            line.strokeWidth = 0.07f * cell
            val ax = x - 1.38f * cell
            for (dir in intArrayOf(-1, 1)) {
                val ay = y + 0.12f * cell + dir * 0.15f * cell
                canvas.drawLine(ax - 0.28f * cell, ay, ax + 0.28f * cell, ay, line)
                val tip = ax + dir * 0.28f * cell
                arrow.rewind()
                arrow.moveTo(tip - dir * 0.15f * cell, ay - 0.12f * cell)
                arrow.lineTo(tip, ay)
                arrow.lineTo(tip - dir * 0.15f * cell, ay + 0.12f * cell)
                canvas.drawPath(arrow, line)
            }
        }

        var right = x + 1.2f * cell
        if (g.stock >= 0) {
            // Le stock, dans une pastille.
            text.textSize = 0.52f * cell
            val label = g.stock.toString()
            val width = maxOf(text.measureText(label) + 0.5f * cell, 1.05f * cell)
            box.set(right, y - 0.28f * cell, right + width, y + 0.5f * cell)
            paint.color = skin.card
            canvas.drawRoundRect(box, 0.39f * cell, 0.39f * cell, paint)
            line.color = skin.outline
            line.strokeWidth = 0.04f * cell
            canvas.drawRoundRect(box, 0.39f * cell, 0.39f * cell, line)
            text.color = if (g.stock <= 3 && playing) skin.accent else skin.ink
            canvas.drawText(label, box.centerX(), box.centerY() + 0.18f * cell, text)
            right = box.right + 0.42f * cell
        }
        // Les tirs qui restent avant que le plateau descende : un chevron, puis un point par tir.
        val countdown = g.countdown()
        if (playing && countdown > 0) {
            val cy = y + 0.11f * cell
            line.color = skin.soft
            line.strokeWidth = 0.08f * cell
            arrow.rewind()
            arrow.moveTo(right - 0.16f * cell, cy - 0.09f * cell)
            arrow.lineTo(right, cy + 0.09f * cell)
            arrow.lineTo(right + 0.16f * cell, cy - 0.09f * cell)
            canvas.drawPath(arrow, line)
            paint.color = if (countdown == 1) skin.accent else skin.soft
            for (i in 0 until countdown) canvas.drawCircle(right + (0.44f + i * 0.3f) * cell, cy, 0.095f * cell, paint)
        }
    }

    /** Les points gagnés par le tir, qui montent en s'effaçant. */
    private fun drawGains(canvas: Canvas) {
        for (gain in gains) {
            val t = (gain.age / GAIN_SECONDS).coerceIn(0f, 1f)
            val alpha = ((1f - t * t) * 255).toInt()
            val grow = min(1f, t * 6f)
            text.textSize = 0.62f * cell * (0.5f + 0.5f * grow)
            val x = (left + gain.x * cell).coerceIn(field.left + cell, field.right - cell)
            val y = top + (gain.y - 0.3f - 1.1f * t) * cell
            text.style = Paint.Style.STROKE
            text.strokeWidth = 0.12f * cell
            text.strokeJoin = Paint.Join.ROUND
            text.color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), alpha)
            canvas.drawText(gain.label, x, y, text)
            text.style = Paint.Style.FILL
            text.color = ColorUtils.setAlphaComponent(skin.accentDeep, alpha)
            canvas.drawText(gain.label, x, y, text)
        }
        text.style = Paint.Style.FILL
    }

    private val point = FloatArray(2)

    /** Le point à la distance [at] le long du trajet. */
    private fun pointAt(points: FloatArray, at: Float): FloatArray {
        var remaining = at.coerceAtLeast(0f)
        for (i in 2 until points.size step 2) {
            val ax = points[i - 2]; val ay = points[i - 1]
            val bx = points[i]; val by = points[i + 1]
            val length = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay))
            if (remaining <= length && length > 0f) {
                val k = remaining / length
                point[0] = ax + (bx - ax) * k
                point[1] = ay + (by - ay) * k
                return point
            }
            remaining -= length
        }
        point[0] = points[points.size - 2]
        point[1] = points[points.size - 1]
        return point
    }

    private companion object {
        /** Diamètres par seconde. */
        const val FLIGHT_SPEED = 30f
        const val SLIDE_SPEED = 4.5f
        const val GRAVITY = 42f
        const val POP_SECONDS = 0.26f
        const val GUIDE_GAP = 0.5f
        const val BUMP_SECONDS = 0.2f
        const val HAND_SECONDS = 0.22f
        const val GAIN_SECONDS = 0.95f
        /** Arrondi des coins de la vitre, en diamètres de bulle. */
        const val CORNER = 0.55f
    }
}
