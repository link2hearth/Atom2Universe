package com.Atom2Universe.app.games.coinpusher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Gain d'un tirage : pièces et jetons qui pleuvent sur le pousseur, plus un lingot au gros lot. */
data class CpPrize(val coins: Int, val chips: Int, val goldBar: Boolean = false)

/**
 * Rouleaux de la machine à sous : trois rouleaux qui tournent puis s'arrêtent l'un après l'autre.
 * Chaque pièce passée par la fente bonus ajoute un tirage en attente (lampes sous les rouleaux, 5 au plus).
 * Avancé et dessiné sur le thread GL ([update], [draw]) ; [addSpin] peut venir du fil physique.
 */
class CoinPusherReels(private val onPrize: (CpPrize) -> Unit) {

    /** Symboles, du plus courant au plus rare : pièce, cerise, cloche, jeton, 7. */
    private enum class Sym { COIN, CHERRY, BELL, CHIP, SEVEN }

    // Bande de chaque rouleau : 5 pièces, 4 cerises, 3 cloches, 2 jetons, un 7, mélangés (chaque rouleau à sa façon).
    private val strips: Array<Array<Sym>> = Array(3) { k ->
        val list = ArrayList<Sym>()
        Sym.entries.forEachIndexed { i, s -> repeat(5 - i) { list += s } }
        list.shuffle(Random(11 + k * 7))
        list.toTypedArray()
    }
    private val stripLen = strips[0].size

    private val rnd = Random(System.nanoTime())
    private val pos = FloatArray(3) { rnd.nextInt(stripLen).toFloat() }
    private val from = FloatArray(3)
    private val to = FloatArray(3)
    private val stopped = BooleanArray(3) { true }
    /** Instant où chaque rouleau commence à freiner (−1 : il tourne encore à pleine vitesse). */
    private val settleAt = FloatArray(3) { -1f }

    private var pending = 0
    private var spinning = false
    private var t = 0f
    private var wait = 0f
    private var flash = 0f
    private var won = false
    var dirty = true
        private set

    @Synchronized fun addSpin() {
        if (pending < MAX_PENDING) { pending++; dirty = true }
    }

    /** Avance de [dt] secondes ; lance le tirage suivant s'il y en a un en attente. */
    @Synchronized fun update(dt: Float) {
        if (flash > 0f) { flash = max(0f, flash - dt); dirty = true }
        if (!spinning) {
            if (wait > 0f) { wait -= dt; return }
            if (pending > 0) start()
            return
        }
        t += dt
        for (i in 0 until 3) {
            if (stopped[i]) continue
            if (settleAt[i] < 0f) {
                pos[i] += SPEED * dt
                // Les rouleaux s'arrêtent dans l'ordre, chacun un peu après le précédent.
                val ready = t >= STOP_FIRST + i * STOP_GAP && (i == 0 || (settleAt[i - 1] >= 0f && t >= settleAt[i - 1] + STOP_GAP))
                if (ready) {
                    // Freinage sur la distance qui garde la vitesse de rotation : symbole tiré au tour suivant si déjà passé.
                    while (pos[i] > to[i] - BRAKE) to[i] += stripLen
                    // Fenêtre d'une image au plus (le dessin plafonne une image à 0,05 s) : on ne la saute jamais.
                    if (pos[i] >= to[i] - BRAKE - SPEED * .05f) { settleAt[i] = t; from[i] = pos[i] }
                }
            } else {
                // Ralentit jusqu'au symbole tiré (léger dépassement puis retour).
                val u = ((t - settleAt[i]) / SETTLE).coerceIn(0f, 1f)
                val e = 1f - (1f - u) * (1f - u) * (1f - u) + .08f * sin(u * PI.toFloat())
                pos[i] = from[i] + (to[i] - from[i]) * e
                if (u >= 1f) { pos[i] = to[i]; stopped[i] = true }
            }
        }
        dirty = true
        if (stopped.all { it }) {
            spinning = false
            wait = PAUSE
            val prize = evaluate()
            won = prize != null
            if (prize != null) { flash = FLASH; onPrize(prize) }
        }
    }

    private fun start() {
        pending--
        spinning = true
        t = 0f
        won = false
        for (i in 0 until 3) {
            stopped[i] = false
            settleAt[i] = -1f
            pos[i] = pos[i] % stripLen
            // Cible : le symbole tiré (repoussé d'un tour au moment de freiner s'il est déjà passé).
            to[i] = rnd.nextInt(stripLen).toFloat()
        }
    }

    private fun symbolAt(i: Int, p: Float): Sym {
        val k = ((p.roundToInt() % stripLen) + stripLen) % stripLen
        return strips[i][k]
    }

    private fun evaluate(): CpPrize? {
        val a = symbolAt(0, pos[0]); val b = symbolAt(1, pos[1]); val c = symbolAt(2, pos[2])
        if (a == b && b == c) return when (a) {
            Sym.SEVEN -> CpPrize(coins = 40, chips = 8, goldBar = true)
            Sym.CHIP -> CpPrize(coins = 0, chips = 10)
            Sym.BELL -> CpPrize(coins = 25, chips = 0)
            Sym.CHERRY -> CpPrize(coins = 15, chips = 0)
            Sym.COIN -> CpPrize(coins = 10, chips = 0)
        }
        if (a == b || b == c || a == c) return CpPrize(coins = 3, chips = 0)
        return null
    }

    // ---------------- Dessin ----------------

    val bitmap: Bitmap = Bitmap.createBitmap(TEX_W, TEX_H, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val seven = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        textAlign = Paint.Align.CENTER
    }
    private val path = Path()
    private val rect = RectF()

    /** Redessine l'écran dans [bitmap] si quelque chose a changé ; renvoie true si l'image est à renvoyer. */
    @Synchronized fun draw(): Boolean {
        if (!dirty) return false
        dirty = false
        val w = TEX_W.toFloat(); val h = TEX_H.toFloat()
        // Fond : caisson rouge sombre.
        paint.shader = LinearGradient(0f, 0f, 0f, h, 0xFF4A0C14.toInt(), 0xFF1C0408.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        val winTop = 22f; val winBottom = 196f
        val winW = 148f; val gap = (w - 3 * winW) / 4
        for (i in 0 until 3) {
            val x0 = gap + i * (winW + gap)
            rect.set(x0, winTop, x0 + winW, winBottom)
            canvas.save()
            canvas.clipRect(rect)
            paint.shader = LinearGradient(0f, winTop, 0f, winBottom,
                intArrayOf(0xFF9A9AA0.toInt(), 0xFFFFFFFF.toInt(), 0xFF9A9AA0.toInt()), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(rect, paint)
            paint.shader = null
            val cy = (winTop + winBottom) / 2
            val p = pos[i]
            val k0 = floor(p).toInt()
            for (k in k0 - 2..k0 + 2) {
                val y = cy + (p - k) * CELL
                if (y < winTop - CELL / 2 || y > winBottom + CELL / 2) continue
                val s = strips[i][((k % stripLen) + stripLen) % stripLen]
                drawSymbol(s, x0 + winW / 2, y, 42f)
            }
            canvas.restore()
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f; paint.color = 0xFFC4CCD6.toInt()
            canvas.drawRect(rect, paint)
            paint.style = Paint.Style.FILL
        }
        // Ligne de gain : clignote après un gain.
        val lit = flash > 0f && (flash * 6f).toInt() % 2 == 0
        paint.color = if (lit) 0xFFFFE36A.toInt() else 0x80FF4060.toInt()
        val ly = (winTop + winBottom) / 2
        canvas.drawRect(gap - 10f, ly - 2.5f, w - gap + 10f, ly + 2.5f, paint)
        // Tirages en attente.
        for (k in 0 until MAX_PENDING) {
            val x = w / 2 + (k - (MAX_PENDING - 1) / 2f) * 36f
            paint.color = if (k < pending) 0xFFFFD84A.toInt() else 0xFF3A1A20.toInt()
            canvas.drawCircle(x, 226f, 11f, paint)
        }
        // Bordure de lampes, toutes allumées pendant le clignotement du gain.
        for (k in 0 until 16) {
            val x = 16f + k * (w - 32f) / 15f
            paint.color = when {
                lit -> 0xFFFFF2A0.toInt()
                k % 2 == 0 -> 0xFF6CFF8A.toInt()
                else -> 0xFFC060FF.toInt()
            }
            canvas.drawCircle(x, 8f, 4.5f, paint)
            canvas.drawCircle(x, h - 8f, 4.5f, paint)
        }
        return true
    }

    private fun drawSymbol(s: Sym, cx: Float, cy: Float, r: Float) {
        when (s) {
            Sym.COIN -> {
                paint.shader = RadialGradient(cx - r * .3f, cy - r * .3f, r * 1.3f, 0xFFFFE9A0.toInt(), 0xFFC98A1E.toInt(), Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, r * .82f, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * .09f; paint.color = 0xFF9A6614.toInt()
                canvas.drawCircle(cx, cy, r * .6f, paint)
                paint.style = Paint.Style.FILL
                star(cx, cy, r * .38f, 0xFFB57A18.toInt())
            }
            Sym.CHERRY -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * .1f; paint.color = 0xFF3C8A2E.toInt()
                path.reset()
                path.moveTo(cx - r * .38f, cy + r * .2f); path.quadTo(cx - r * .2f, cy - r * .5f, cx + r * .2f, cy - r * .8f)
                path.moveTo(cx + r * .38f, cy + r * .3f); path.quadTo(cx + r * .3f, cy - r * .4f, cx + r * .2f, cy - r * .8f)
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.FILL
                for ((dx, dy) in listOf(-.38f to .42f, .38f to .52f)) {
                    paint.shader = RadialGradient(cx + dx * r - r * .1f, cy + dy * r - r * .12f, r * .45f,
                        0xFFFF6A6A.toInt(), 0xFFA0101A.toInt(), Shader.TileMode.CLAMP)
                    canvas.drawCircle(cx + dx * r, cy + dy * r, r * .34f, paint)
                }
                paint.shader = null
                paint.color = 0xFF4FB040.toInt()
                path.reset()
                path.moveTo(cx + r * .2f, cy - r * .8f); path.quadTo(cx + r * .6f, cy - r * .95f, cx + r * .8f, cy - r * .62f)
                path.quadTo(cx + r * .45f, cy - r * .55f, cx + r * .2f, cy - r * .8f)
                canvas.drawPath(path, paint)
            }
            Sym.BELL -> {
                paint.shader = LinearGradient(cx - r, cy, cx + r, cy, 0xFFFFE27A.toInt(), 0xFFC8901C.toInt(), Shader.TileMode.CLAMP)
                path.reset()
                path.moveTo(cx - r * .78f, cy + r * .5f)
                path.quadTo(cx - r * .5f, cy + r * .3f, cx - r * .5f, cy - r * .1f)
                path.cubicTo(cx - r * .5f, cy - r * .85f, cx + r * .5f, cy - r * .85f, cx + r * .5f, cy - r * .1f)
                path.quadTo(cx + r * .5f, cy + r * .3f, cx + r * .78f, cy + r * .5f)
                path.close()
                canvas.drawPath(path, paint)
                paint.shader = null
                paint.color = 0xFFB57A18.toInt()
                canvas.drawCircle(cx, cy + r * .64f, r * .16f, paint)
                canvas.drawCircle(cx, cy - r * .72f, r * .1f, paint)
            }
            Sym.CHIP -> {
                paint.color = 0xFF7A22A8.toInt()
                canvas.drawCircle(cx, cy, r * .82f, paint)
                paint.color = 0xFFF2F0F6.toInt()
                for (k in 0 until 8) {
                    val a = k * PI.toFloat() / 4
                    canvas.save()
                    canvas.rotate(Math.toDegrees(a.toDouble()).toFloat(), cx, cy)
                    canvas.drawRect(cx + r * .58f, cy - r * .12f, cx + r * .82f, cy + r * .12f, paint)
                    canvas.restore()
                }
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * .07f
                canvas.drawCircle(cx, cy, r * .45f, paint)
                paint.style = Paint.Style.FILL
            }
            Sym.SEVEN -> {
                seven.textSize = r * 2.1f
                val base = cy + r * .72f
                seven.style = Paint.Style.STROKE; seven.strokeWidth = r * .14f; seven.color = 0xFF5A0608.toInt()
                canvas.drawText("7", cx, base, seven)
                seven.style = Paint.Style.FILL
                seven.shader = LinearGradient(0f, cy - r, 0f, cy + r, 0xFFFF5A4A.toInt(), 0xFFB0101A.toInt(), Shader.TileMode.CLAMP)
                canvas.drawText("7", cx, base, seven)
                seven.shader = null
            }
        }
    }

    private fun star(cx: Float, cy: Float, r: Float, color: Int) {
        path.reset()
        for (k in 0 until 10) {
            val a = -PI.toFloat() / 2 + k * PI.toFloat() / 5
            val rr = if (k % 2 == 0) r else r * .45f
            val x = cx + rr * cos(a); val y = cy + rr * sin(a)
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        paint.color = color
        canvas.drawPath(path, paint)
    }

    companion object {
        const val TEX_W = 512
        const val TEX_H = 256
        private const val MAX_PENDING = 5
        private const val CELL = 96f
        private const val SPEED = 16f          // symboles par seconde
        private const val STOP_FIRST = .9f
        private const val STOP_GAP = .45f
        private const val SETTLE = .45f
        /** Distance de freinage (symboles) : un freinage en douceur sur SETTLE qui part à la vitesse SPEED. */
        private const val BRAKE = SPEED * SETTLE / 3f
        private const val PAUSE = .5f
        private const val FLASH = 1.6f
    }
}
