package com.Atom2Universe.app.games.bulles

import android.annotation.SuppressLint
import android.content.Context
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
import com.Atom2Universe.app.games.kit.Celebration
import com.Atom2Universe.app.games.kit.KitPalette
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Le plateau à l'écran : on pose le doigt n'importe où au-dessus du lanceur, la ligne de visée
 * montre le trajet (rebonds compris) et la case d'arrivée, on lâche pour tirer. Une touche sur
 * le bas du plateau échange la bulle en main avec la suivante.
 *
 * La vue ne se redessine que pendant un geste ou une animation : au repos, rien ne tourne.
 */
@SuppressLint("ViewConstructor")
class BullesView(context: Context, private var palette: KitPalette) : View(context) {

    var game: BullesGame? = null
        private set

    /** Après chaque tir posé ou échange : les compteurs ont changé. */
    var onChanged: (() -> Unit)? = null
    /** La partie vient de se finir (gagnée ou perdue). */
    var onFinished: (() -> Unit)? = null
    var sound: BullesSound? = null

    private var painter = BullesPainter(palette)
    private val celebration = Celebration(this)

    // Le plateau dans la vue : taille d'une bulle en pixels, coin haut gauche.
    private var cell = 1f
    private var left = 0f
    private var top = 0f
    private val field = RectF()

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
    private class Faller(var x: Float, var y: Float, val vx: Float, var vy: Float, val kind: Int, var wait: Float)
    private val pops = ArrayList<Pop>()
    private val fallers = ArrayList<Faller>()

    /** Décalage vertical du plateau en cours de rattrapage (plafond qui descend, rangée qui arrive). */
    private var slide = 0f
    private var lastFrame = 0L
    private val random = Random(System.nanoTime())

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val arrow = Path()

    fun load(game: BullesGame) {
        this.game = game
        aiming = false
        guide = null
        flight = null
        pops.clear()
        fallers.clear()
        slide = 0f
        celebration.cancel()
        invalidate()
    }

    /** Plus de partie à montrer (un niveau se prépare) : le plateau reste vide. */
    fun unload() {
        game = null
        aiming = false
        guide = null
        flight = null
        pops.clear()
        fallers.clear()
        slide = 0f
        celebration.cancel()
        invalidate()
    }

    /** Le thème a changé : mêmes bulles, nouvelles couleurs. */
    fun restyle(palette: KitPalette) {
        this.palette = palette
        painter = BullesPainter(palette)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val pad = 6f * resources.displayMetrics.density
        cell = min((w - 2 * pad) / BullesBoard.WIDTH, (h - 2 * pad) / BullesBoard.HEIGHT).coerceAtLeast(1f)
        left = (w - BullesBoard.WIDTH * cell) / 2f
        top = (h - BullesBoard.HEIGHT * cell) / 2f
        field.set(left, top, left + BullesBoard.WIDTH * cell, top + BullesBoard.HEIGHT * cell)
        dash = DashPathEffect(floatArrayOf(0.3f * cell, 0.25f * cell), 0f)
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
    }

    /** La bulle arrive : le tir est joué pour de bon, et ce qu'il a fait part en animation. */
    private fun land(g: BullesGame) {
        flight = null
        val before = g.board.drop
        val outcome = g.fire(flightAngle)
        if (outcome != null) {
            val result = outcome.result
            for (piece in result.popped) pops += Pop(piece.x, piece.y, piece.kind, piece.order * 0.04f)
            val delay = (result.popped.maxOfOrNull { it.order } ?: 0) * 0.04f + 0.05f
            for (piece in result.dropped) {
                fallers += Faller(piece.x, piece.y, (random.nextFloat() - 0.5f) * 3f, -random.nextFloat() * 2f,
                    piece.kind, delay + random.nextFloat() * 0.08f)
            }
            if (result.popped.isEmpty()) {
                sound?.stick()
            } else {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                val steps = min(8, (result.popped.maxOf { it.order } + 1).coerceAtLeast(min(4, result.popped.size)))
                for (step in 0 until steps) postDelayed({ sound?.pop(step) }, (step * 55L))
                if (result.dropped.isNotEmpty()) postDelayed({ sound?.fall() }, (delay * 1000).toLong())
            }
            // Le plateau a déjà bougé dans le modèle : à l'écran, il rattrape en glissant.
            slide -= (g.board.drop - before + outcome.rowsAdded) * BullesBoard.ROW_H
        }
        // On est en plein dessin : les compteurs de l'écran se mettent à jour juste après.
        post { onChanged?.invoke() }
        if (g.status != BullesStatus.PLAYING) {
            if (g.status == BullesStatus.WON) celebration.start(palette, sound = sound?.muted != true) else sound?.lost()
            post { onFinished?.invoke() }
        }
    }

    // ── Le dessin ────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        val g = game ?: return
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L) 0f else (now - lastFrame).coerceAtMost(50L) / 1000f
        lastFrame = now
        step(g, dt)

        val board = g.board
        val corner = 0.35f * cell
        paint.style = Paint.Style.FILL
        paint.color = palette.surface
        canvas.drawRoundRect(field, corner, corner, paint)

        canvas.save()
        canvas.clipRect(field)
        val bounce = celebration.scale
        if (bounce != 1f) canvas.scale(bounce, bounce, field.centerX(), field.centerY())

        // Le plafond descendu : une bande pleine, la grille est accrochée dessous.
        val ceiling = (board.ceilingY + slide) * cell
        if (ceiling > 0.5f) {
            paint.color = palette.raised
            canvas.drawRect(field.left, field.top, field.right, field.top + ceiling, paint)
            line.color = palette.gridBold
            line.strokeWidth = 0.08f * cell
            line.pathEffect = null
            canvas.drawLine(field.left, field.top + ceiling, field.right, field.top + ceiling, line)
        }

        // La ligne du bas : elle se voit mieux quand les bulles s'en approchent.
        val near = board.lowest() >= BullesBoard.LIMIT - 3
        line.color = palette.withAlpha(palette.error, if (near) 0.9f else 0.4f)
        line.strokeWidth = 0.05f * cell
        line.pathEffect = dash
        val limit = field.top + BullesBoard.LIMIT_Y * cell
        canvas.drawLine(field.left + 0.3f * cell, limit, field.right - 0.3f * cell, limit, line)
        line.pathEffect = null

        val radius = cell / 2f
        for (row in 0 until BullesBoard.ROWS) {
            val y = top + (board.y(row) + slide) * cell
            if (y < field.top - radius) continue
            for (col in 0 until board.width(row)) {
                val kind = board[row, col]
                if (kind != BullesBoard.EMPTY) painter.draw(canvas, left + board.x(row, col) * cell, y, radius, kind)
            }
        }

        // Ce qui éclate grossit et s'efface ; ce qui tombe, tombe.
        for (pop in pops) {
            val t = (pop.age / POP_SECONDS).coerceIn(0f, 1f)
            val x = left + pop.x * cell
            val y = top + pop.y * cell
            if (pop.wait > 0f) painter.draw(canvas, x, y, radius, pop.kind)
            else {
                painter.draw(canvas, x, y, radius * (1f + 0.35f * t), pop.kind, 1f - t)
                line.color = palette.withAlpha(painter.color(pop.kind), (1f - t) * 0.8f)
                line.strokeWidth = 0.06f * cell
                canvas.drawCircle(x, y, radius * (0.9f + 0.9f * t), line)
            }
        }
        for (faller in fallers) painter.draw(canvas, left + faller.x * cell, top + faller.y * cell, radius, faller.kind)

        drawGuide(canvas, g)

        flight?.let { shot ->
            val p = pointAt(shot.points, flightAt)
            painter.draw(canvas, left + p[0] * cell, top + p[1] * cell, radius, flightKind)
        }
        drawLauncher(canvas, g)
        canvas.restore()

        line.color = palette.outline
        line.strokeWidth = resources.displayMetrics.density
        canvas.drawRoundRect(field, corner, corner, line)
        celebration.drawOver(canvas, field, palette)

        if (flight != null || pops.isNotEmpty() || fallers.isNotEmpty() || slide != 0f) postInvalidateOnAnimation()
        else lastFrame = 0L
    }

    private var dash: DashPathEffect? = null

    private fun step(g: BullesGame, dt: Float) {
        flight?.let { shot ->
            flightAt += FLIGHT_SPEED * dt
            if (flightAt >= shot.length) land(g)
        }
        if (slide < 0f) slide = (slide + SLIDE_SPEED * dt).coerceAtMost(0f)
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
            if (faller.y > BullesBoard.HEIGHT + 1f) fallIterator.remove()
        }
    }

    /** La visée : des points le long du trajet, et un anneau sur la case où la bulle se posera. */
    private fun drawGuide(canvas: Canvas, g: BullesGame) {
        val shot = guide ?: return
        if (!aiming) return
        val color = painter.color(g.current)
        paint.style = Paint.Style.FILL
        paint.color = palette.withAlpha(palette.ensureContrastOnSurface(color), 0.85f)
        val points = shot.points
        // Le dernier sommet est le centre de la case : les points s'arrêtent au contact.
        var carry = 0.9f
        for (i in 2 until points.size - 2 step 2) {
            val ax = points[i - 2]; val ay = points[i - 1]
            val bx = points[i]; val by = points[i + 1]
            val length = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay))
            var at = carry
            while (at < length) {
                val k = at / length
                canvas.drawCircle(left + (ax + (bx - ax) * k) * cell, top + (ay + (by - ay) * k) * cell, 0.075f * cell, paint)
                at += GUIDE_GAP
            }
            carry = at - length
        }
        val x = left + points[points.size - 2] * cell
        val y = top + (points[points.size - 1]) * cell
        paint.color = palette.withAlpha(color, 0.28f)
        canvas.drawCircle(x, y, 0.44f * cell, paint)
        line.color = palette.withAlpha(palette.ensureContrastOnSurface(color), 0.95f)
        line.strokeWidth = 0.07f * cell
        canvas.drawCircle(x, y, 0.44f * cell, line)
    }

    /** Le lanceur : la bulle en main, la suivante à sa gauche, le stock et le compte à rebours à droite. */
    private fun drawLauncher(canvas: Canvas, g: BullesGame) {
        val x = left + BullesBoard.LAUNCH_X * cell
        val y = top + BullesBoard.LAUNCH_Y * cell
        val playing = g.status == BullesStatus.PLAYING
        paint.style = Paint.Style.FILL
        paint.color = palette.raised
        canvas.drawCircle(x, y, 0.62f * cell, paint)
        if (playing && flight == null && g.stock != 0) painter.draw(canvas, x, y, cell / 2f, g.current)

        // La suivante, plus petite, et les deux flèches de l'échange.
        if (playing && g.hasNext) {
            val nx = x - 2.3f * cell
            painter.draw(canvas, nx, y + 0.1f * cell, 0.34f * cell, g.next)
            line.color = palette.secondary
            line.strokeWidth = 0.06f * cell
            val ax = x - 1.3f * cell
            for (dir in intArrayOf(-1, 1)) {
                val ay = y + 0.1f * cell + dir * 0.14f * cell
                canvas.drawLine(ax - 0.3f * cell, ay, ax + 0.3f * cell, ay, line)
                val tip = ax + dir * 0.3f * cell
                arrow.rewind()
                arrow.moveTo(tip - dir * 0.16f * cell, ay - 0.12f * cell)
                arrow.lineTo(tip, ay)
                arrow.lineTo(tip - dir * 0.16f * cell, ay + 0.12f * cell)
                canvas.drawPath(arrow, line)
            }
        }

        var right = x + 1.15f * cell
        if (g.stock >= 0) {
            text.color = palette.text
            text.textSize = 0.62f * cell
            val label = g.stock.toString()
            canvas.drawText(label, right, y + 0.22f * cell, text)
            right += text.measureText(label) + 0.45f * cell
        }
        // Les tirs qui restent avant que le plateau descende : un chevron, puis un point par tir.
        val countdown = g.countdown()
        if (playing && countdown > 0) {
            line.color = palette.secondary
            line.strokeWidth = 0.07f * cell
            arrow.rewind()
            arrow.moveTo(right - 0.16f * cell, y - 0.08f * cell)
            arrow.lineTo(right, y + 0.1f * cell)
            arrow.lineTo(right + 0.16f * cell, y - 0.08f * cell)
            canvas.drawPath(arrow, line)
            paint.color = palette.secondary
            for (i in 0 until countdown) canvas.drawCircle(right + (0.42f + i * 0.3f) * cell, y, 0.09f * cell, paint)
        }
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

    private fun KitPalette.ensureContrastOnSurface(color: Int) = KitPalette.ensureContrast(color, surface, 2.2)

    override fun onDetachedFromWindow() {
        celebration.cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        /** Diamètres par seconde. */
        const val FLIGHT_SPEED = 30f
        const val SLIDE_SPEED = 4.5f
        const val GRAVITY = 42f
        const val POP_SECONDS = 0.22f
        const val GUIDE_GAP = 0.5f
    }
}
