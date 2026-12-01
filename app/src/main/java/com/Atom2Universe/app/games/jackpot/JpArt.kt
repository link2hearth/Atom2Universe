package com.Atom2Universe.app.games.jackpot

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Les images du jeu. Toutes sont calculées : aucune planche à charger. */
object JpArt {
    const val SYM = 22

    private fun make(w: Int, h: Int, outline: Boolean = true, paint: (PxScreen) -> Unit): PxSprite {
        val s = PxScreen(w, h)
        paint(s)
        val px = s.buf.copyOf(w * h)
        if (outline) {
            val src = px.copyOf()
            for (y in 0 until h) for (x in 0 until w) {
                if (src[y * w + x] != 0) continue
                val near = (x > 0 && src[y * w + x - 1] != 0) || (x < w - 1 && src[y * w + x + 1] != 0) ||
                    (y > 0 && src[(y - 1) * w + x] != 0) || (y < h - 1 && src[(y + 1) * w + x] != 0)
                if (near) px[y * w + x] = PxPal.BLACK
            }
        }
        return PxSprite(w, h, px)
    }

    /** Remplit une forme en l'ombrant : la lumière vient d'en haut à gauche. [ramp] va du sombre au clair. */
    private fun shape(s: PxScreen, cx: Float, cy: Float, r: Float, ramp: String, inside: (Float, Float) -> Boolean) {
        for (y in 0 until s.h) for (x in 0 until s.w) {
            val dx = x - cx; val dy = y - cy
            if (!inside(dx, dy)) continue
            val light = -(dx + dy) / (2f * r)
            val i = when { light > .36f -> 3; light > .02f -> 2; light > -.36f -> 1; else -> 0 }
            s.px(x, y, PxPal.of(ramp[i]))
        }
    }

    private fun globe(s: PxScreen, cx: Float, cy: Float, r: Float, ramp: String) {
        shape(s, cx, cy, r, ramp) { dx, dy -> dx * dx + dy * dy <= r * r }
        s.px((cx - r * .42f).roundToInt(), (cy - r * .42f).roundToInt(), PxPal.WHITE)
    }

    /** Rayon du bord d'une étoile à cinq branches dans la direction [a]. */
    private fun starEdge(a: Float, outer: Float, inner: Float): Float {
        val sector = (2 * PI / 5).toFloat()
        var t = (a + PI.toFloat() / 2f) % sector
        if (t < 0f) t += sector
        if (t > sector / 2f) t = sector - t
        val half = sector / 2f
        return outer * inner * sin(half) / (outer * sin(t) + inner * sin(half - t))
    }

    private val SEVEN = arrayOf(
        "##############", "##############", "##############", "###.......####", "###......####.", "........####..", ".......####...",
        "......####....", ".....####.....", ".....####.....", "....####......", "....####......", "....####......", "....####......"
    )

    /** Les sept symboles des rouleaux, du plus courant au plus précieux. */
    val symbols: Array<PxSprite> = arrayOf(
        make(SYM, SYM) { s ->
            // Deux cerises au bout de leurs queues, et une feuille.
            s.line(6, 11, 11, 3, PxPal.GREEN); s.line(15, 11, 11, 3, PxPal.GREEN); s.line(7, 11, 12, 3, PxPal.of('d'))
            shape(s, 14.5f, 3.5f, 3f, "defg") { dx, dy -> abs(dx) <= 3f && abs(dy) <= 1.6f - abs(dx) * .4f }
            globe(s, 5.5f, 14.5f, 4.6f, "789a"); globe(s, 15.5f, 14.5f, 4.6f, "789a")
        },
        make(SYM, SYM) { s ->
            s.rect(10, 12, 2, 8, PxPal.of('d'))
            globe(s, 10.5f, 6f, 4.6f, "defg"); globe(s, 5.5f, 12.5f, 4.6f, "defg"); globe(s, 15.5f, 12.5f, 4.6f, "defg")
        },
        make(SYM, SYM) { s ->
            shape(s, 10.5f, 10.5f, 9f, "89ab") { dx, dy -> abs(dx) + abs(dy) <= 9.5f }
            shape(s, 10.5f, 10.5f, 4f, "abcc") { dx, dy -> abs(dx) + abs(dy) <= 4f }
        },
        make(SYM, SYM) { s ->
            shape(s, 10.5f, 10.5f, 9f, "mno6") { dx, dy ->
                val l = (dx + 4.3f) * (dx + 4.3f) + (dy + 3f) * (dy + 3f) <= 25f
                val r = (dx - 4.3f) * (dx - 4.3f) + (dy + 3f) * (dy + 3f) <= 25f
                l || r || (dy >= -2f && dy <= 8.5f && abs(dx) <= (8.5f - dy) * .92f)
            }
        },
        make(SYM, SYM) { s ->
            shape(s, 10.5f, 11f, 9f, "abc6") { dx, dy -> sqrt(dx * dx + dy * dy) <= starEdge(atan2(dy, dx), 10f, 4.4f) }
        },
        make(SYM, SYM) { s ->
            // Une planète et son anneau : l'arrière de l'anneau passe derrière le globe.
            fun ring(front: Boolean) {
                for (i in 0 until 80) {
                    val a = i * 2f * PI.toFloat() / 80f
                    if ((sin(a) > 0f) != front) continue
                    val x = (10.5f + cos(a) * 10f).roundToInt(); val y = (10.5f + sin(a) * 3.2f - cos(a) * 2f).roundToInt()
                    s.px(x, y, PxPal.of('o')); s.px(x, y + 1, PxPal.of('n'))
                }
            }
            ring(false); globe(s, 10.5f, 10.5f, 6.5f, "tuvk"); ring(true)
        },
        make(SYM, SYM) { s ->
            for ((y, row) in SEVEN.withIndex()) for ((x, c) in row.withIndex()) if (c == '#')
                s.px(x + 4, y + 4, PxPal.of(when { y == 0 -> 'b'; y < 5 -> '9'; y < 10 -> '8'; else -> '7' }))
        }
    )

    /** Teinte dominante de chaque symbole, pour les effets. */
    val symbolTint = intArrayOf(PxPal.RED, PxPal.LIME, PxPal.ORANGE, PxPal.PINK, PxPal.YELLOW, PxPal.AQUA, PxPal.FLAME)

    private fun marble(dark: Char, mid: Char, light: Char): PxSprite = make(7, 7, outline = false) { s ->
        for (y in 0 until 7) for (x in 0 until 7) {
            val dx = x - 3; val dy = y - 3; val d2 = dx * dx + dy * dy
            if (d2 > 10) continue
            s.px(x, y, PxPal.of(when { d2 >= 8 -> dark; dx + dy <= -2 -> light; else -> mid }))
        }
    }

    val ball = marble('3', '5', '6')
    val ballGold = marble('a', 'b', 'c')

    private fun pegSprite(dark: Char, mid: Char, light: Char): PxSprite = make(5, 5, outline = false) { s ->
        for (y in 0 until 5) for (x in 0 until 5) {
            val dx = x - 2; val dy = y - 2; val d2 = dx * dx + dy * dy
            if (d2 > 5) continue
            s.px(x, y, PxPal.of(when { dx == -1 && dy == -1 -> light; d2 >= 4 -> dark; else -> mid }))
        }
    }

    /** Les clous ordinaires : une couleur par rang, en arc-en-ciel qui descend. */
    private val ROW_RAMPS = arrayOf("89b", "9ac", "abc", "efg", "uvk", "ijk", "mno", "no6")
    val rowPegs = Array(ROW_RAMPS.size) { pegSprite(ROW_RAMPS[it][0], ROW_RAMPS[it][1], ROW_RAMPS[it][2]) }
    val rowTint = IntArray(ROW_RAMPS.size) { PxPal.of(ROW_RAMPS[it][1]) }
    val peg = rowPegs[1]
    val pegLit = pegSprite('c', '6', '6')
    /** Les clous des moulins sont en acier : on voit d'un coup d'œil qu'ils ne sont pas comme les autres. */
    val pegSteel = pegSprite('3', '5', '6')

    /** Les clous spéciaux, dans l'ordre de [Jp.K_GOLD] à [Jp.K_VIOLET] ; l'arc-en-ciel les fait défiler. */
    val gems = arrayOf("abc6", "defg", "hijk", "789a", "lmno").map { ramp -> make(15, 15) { s -> globe(s, 7f, 7f, 6f, ramp) } }.toTypedArray()
    val gemTint = intArrayOf(PxPal.YELLOW, PxPal.LIME, PxPal.SKY, PxPal.FLAME, PxPal.VIOLET)

    private fun dropper(accent: Char, dark: Char): PxSprite = make(19, 16) { s ->
        s.rect(1, 1, 17, 3, PxPal.PALE); s.rect(1, 1, 17, 1, PxPal.WHITE)
        s.rect(2, 4, 15, 5, PxPal.GREY); s.rect(2, 4, 1, 5, PxPal.PALE); s.rect(16, 4, 1, 5, PxPal.STEEL)
        s.rect(2, 6, 15, 2, PxPal.of(accent))
        s.rect(5, 9, 9, 3, PxPal.STEEL); s.rect(5, 9, 1, 3, PxPal.GREY)
        s.rect(7, 12, 5, 3, PxPal.of(accent)); s.rect(7, 14, 5, 1, PxPal.of(dark))
    }

    val droppers = arrayOf(dropper('a', '9'), dropper('v', 'u'))

    /** Un rouleau miniature, pour le compteur de tirages. */
    val reelIcon = make(13, 13) { s ->
        s.rect(1, 1, 11, 11, PxPal.WHITE); s.rect(1, 1, 11, 2, PxPal.PALE); s.rect(1, 10, 11, 2, PxPal.PALE)
        s.rect(4, 4, 5, 2, PxPal.RED); s.rect(7, 6, 2, 2, PxPal.RED); s.rect(6, 8, 2, 2, PxPal.RED)
    }

    fun blitClip(s: PxScreen, sp: PxSprite, x: Int, y: Int, y0: Int, y1: Int) {
        val ya = max(max(y, y0), 0); val yb = min(min(y + sp.h, y1), s.h)
        val xa = max(x, 0); val xb = min(x + sp.w, s.w)
        if (xa >= xb) return
        for (yy in ya until yb) {
            var i = (yy - y) * sp.w + (xa - x); var o = yy * s.w + xa
            val end = o + (xb - xa)
            while (o < end) { val c = sp.px[i++]; if (c != 0) s.buf[o] = c; o++ }
        }
    }
}

/** Dessine une partie dans l'écran du jeu, décalée de ([ox], [oy]) quand l'écran est plus grand que le plateau. */
class JpPainter(private val font: PxFont, private val out: JpOut) {
    private var bg = IntArray(0)
    private var bgFor: JpWorld? = null
    private val multLabel = Array(Jp.MULT_MAX + 1) { out.text(JpText.MULT, it) }
    private val feverLabel = out.text(JpText.FEVER)
    private val plus = Array(4) { out.text(JpText.GAIN, it) }
    private val timesTwo = out.text(JpText.MULT, 2)
    private var stockN = -1; private var stockS = ""
    private var spinsN = -1; private var spinsS = ""
    private var scoreN = -1; private var scoreS = ""
    private var tickN = -1; private var tickS = ""
    /** Les couleurs des feux d'artifice d'un gros gain ou d'un jackpot, l'un après l'autre. */
    private val showRamps = arrayOf(PxVfx.GOLD, PxRamps.ARCANE, PxRamps.ICE, PxRamps.JADE, PxRamps.ROSE, PxRamps.TEAL)

    /**
     * Traduit les événements d'effets de la partie en effets dessinés en code, chacun dans ses couleurs : un clou doré
     * scintille (une étoile d'or s'il donne deux ou trois tirages), chaque clou bonus a le sien, un bumper qui crache ses
     * billes lance des confettis, une bille perdue part en fumée, une suite gagnante scintille de la couleur de son
     * symbole, un gros gain tire trois feux d'artifice et un jackpot six, avec des confettis.
     */
    private fun effects(w: JpWorld) {
        val v = w.vfx
        for (k in 0 until w.fxCount) {
            val x = w.fxX[k]; val y = w.fxY[k]; val n = w.fxN[k]
            when (w.fxKind[k]) {
                JpWorld.FX_GOLD -> when {
                    n >= 3 -> { v.crit(x, y, PxVfx.GOLD, 1.1f, dir = 0, rays = false); v.twinkle(x, y, PxVfx.GOLD, .8f) }
                    n == 2 -> v.crit(x, y, PxVfx.GOLD, .8f, dir = 0, rays = false)
                    else -> v.twinkle(x, y, PxVfx.GOLD, .7f)
                }
                JpWorld.FX_BONUS -> when (n) {
                    Jp.K_GREEN -> v.twinkle(x, y, PxRamps.JADE, .9f)
                    Jp.K_BLUE -> v.impact(x, y, PxRamps.ICE, 1.3f, dir = 0)
                    Jp.K_RED -> v.blast(x, y, PxVfx.HOT, .9f)
                    Jp.K_VIOLET -> v.sigil(x, y, PxRamps.ARCANE, .7f)
                    Jp.K_RAINBOW -> { v.confetti(x, y); v.twinkle(x, y, PxRamps.ARCANE, 1f) }
                }
                JpWorld.FX_BURST -> { v.impact(x, y, PxVfx.GOLD, 1.6f, dir = 0); v.confetti(x, y, .7f) }
                JpWorld.FX_READY -> v.twinkle(x, y, PxVfx.GOLD, .6f)
                JpWorld.FX_LOST -> v.puff(x, y, PxRamps.STEEL, .45f)
                JpWorld.FX_LINE -> v.twinkle(x, y, PxVfx.tint(JpArt.symbolTint[n.coerceIn(0, JpArt.symbolTint.size - 1)]), .9f)
                JpWorld.FX_BIG -> for (j in 0 until 3) v.firework(Jp.W * (j + 1) / 4f, y - 70f - (j % 2) * 30f, showRamps[j], 1f, j * .25f)
                JpWorld.FX_JACKPOT -> {
                    for (j in 0 until 6) v.firework(Jp.W * (j + 1) / 7f, y - 60f - (j % 3) * 35f, showRamps[j], 1.2f, j * .3f)
                    v.confetti(Jp.W * .3f, y - 10f, 1.2f); v.confetti(Jp.W * .7f, y - 10f, 1.2f, .4f)
                }
            }
        }
        w.fxCount = 0
    }

    private fun buildBg(w: JpWorld) {
        val t = PxScreen(Jp.W, w.h)
        t.clear(PxPal.NAVY)
        // Le fond passe du bleu nuit, en haut, au violet, en bas, par trames.
        val top = Jp.HUD; val span = w.holesTop - top; val band = span / 6
        t.shade(0, top, Jp.W, band, PxPal.DEEP, 2); t.shade(0, top + band, Jp.W, band, PxPal.DEEP, 1)
        t.shade(0, w.holesTop - 2 * band, Jp.W, band, PxPal.of('l'), 1); t.shade(0, w.holesTop - band, Jp.W, band, PxPal.of('l'), 2)
        for (y in Jp.HUD until w.holesTop step 8) for (x in ((y / 8) and 1) * 8 + 3 until Jp.W step 16) t.px(x, y + 3, PxPal.STEEL)
        t.rect(0, 0, Jp.W, Jp.HUD, PxPal.BLACK); t.rect(0, Jp.HUD - 1, Jp.W, 1, PxPal.SLATE)
        t.rect(0, Jp.DROP_Y.toInt() - 8, Jp.W, 2, PxPal.SLATE); t.rect(0, Jp.DROP_Y.toInt() - 8, Jp.W, 1, PxPal.STEEL)
        // Les rails des rangs qui glissent.
        for (ry in w.rails) { t.rect(6, ry.toInt(), Jp.W - 12, 1, PxPal.STEEL); t.rect(6, ry.toInt() + 1, Jp.W - 12, 1, PxPal.BLACK) }
        // Les cinq cases d'arrivée, une par rouleau.
        t.rect(0, w.holesTop, Jp.W, Jp.HOLES_H, PxPal.BLACK)
        for (k in 0..Jp.COLS) {
            val x = (k * Jp.COLW).coerceIn(1, Jp.W - 2)
            t.rect(x - 1, w.holesTop, 3, Jp.HOLES_H, PxPal.GREY); t.rect(x - 1, w.holesTop, 1, Jp.HOLES_H, PxPal.PALE)
            if (k in 1 until Jp.COLS) { t.disc(x.toFloat(), w.holesTop.toFloat(), 3f, PxPal.GREY); t.px(x - 1, w.holesTop - 1, PxPal.WHITE) }
        }
        // Le coffre des rouleaux.
        val y = w.slotTop
        t.rect(0, y, Jp.W, Jp.SLOT_H, PxPal.ORANGE); t.rect(0, y, Jp.W, 1, PxPal.CREAM); t.rect(0, y + Jp.SLOT_H - 1, Jp.W, 1, PxPal.of('p'))
        t.rect(2, y + 2, Jp.W - 4, Jp.SLOT_H - 4, PxPal.of('q'))
        for (c in 0 until Jp.COLS) t.rect(Jp.cellX(c) - 1, y + 4, Jp.CELL_W + 2, Jp.ROWS * Jp.CELL_H + 2, PxPal.BLACK)
        t.rect(0, w.h - Jp.CONTROLS, Jp.W, Jp.CONTROLS, PxPal.BLACK); t.rect(0, w.h - Jp.CONTROLS, Jp.W, 1, PxPal.SLATE)
        bg = t.buf.copyOf(Jp.W * w.h)
        bgFor = w
    }

    private fun rainbow(clock: Float, shift: Int = 0) = RAINBOW[Math.floorMod((clock * 10f).toInt() + shift, RAINBOW.size)]

    /** La couleur d'une étincelle, d'après la teinte que les règles lui ont donnée. */
    private fun tint(t: Int, clock: Float, salt: Int): Int = when {
        t >= JpWorld.ROW_TINT -> JpArt.rowTint[(t - JpWorld.ROW_TINT) % JpArt.rowTint.size]
        t == Jp.K_RAINBOW -> rainbow(clock, salt)
        t in 1..5 -> JpArt.gemTint[t - 1]
        else -> PxPal.WHITE
    }

    fun draw(s: PxScreen, w: JpWorld, ox: Int, oy: Int, clock: Float, clearMargins: Boolean = false) {
        if (bgFor !== w) buildBg(w)
        val dx0 = max(0, ox); val sx0 = dx0 - ox; val n = min(Jp.W - sx0, s.w - dx0)
        if (n > 0) for (y in 0 until w.h) { val yy = y + oy; if (yy in 0 until s.h) System.arraycopy(bg, y * Jp.W + sx0, s.buf, yy * s.w + dx0, n) }
        // Le fond recouvre le plateau : seules les marges autour sont effacées.
        if (clearMargins) {
            val top = max(0, oy); val bottom = min(s.h, oy + w.h)
            s.rect(0, 0, s.w, top, PxPal.BLACK); s.rect(0, bottom, s.w, s.h - bottom, PxPal.BLACK)
            s.rect(0, top, dx0, bottom - top, PxPal.BLACK); s.rect(dx0 + max(n, 0), top, s.w, bottom - top, PxPal.BLACK)
        }
        // Les bras des moulins d'abord, sous leurs clous.
        for (id in 0 until w.pegCount) if (w.pegMode[id] == JpPlan.ORBIT) {
            val hx = ox + w.pegCx[id].roundToInt(); val hy = oy + w.pegCy[id].roundToInt()
            s.line(hx, hy, ox + w.pegX[id].roundToInt(), oy + w.pegY[id].roundToInt(), PxPal.GREY)
            s.disc(hx.toFloat(), hy.toFloat(), 3.5f, PxPal.STEEL)
        }
        for (id in 0 until w.pegCount) {
            val x = ox + w.pegX[id]; val y = oy + w.pegY[id]
            if (w.pegKind[id] != Jp.K_NONE) gem(s, w, id, x, y, clock)
            else s.blitC(if (w.pegFlash[id] > 0f) JpArt.pegLit else if (w.pegMode[id] == JpPlan.ORBIT) JpArt.pegSteel else JpArt.rowPegs[w.pegBand(id) % JpArt.rowPegs.size], x, y)
        }
        for (i in w.bumpX.indices) bumper(s, w, i, ox + w.bumpX[i], oy + w.bumpY[i], clock)
        for (i in 0 until w.droppers.size) {
            val d = w.droppers[i]
            s.blitC(JpArt.droppers[i % 2], ox + d.x, oy + Jp.DROP_Y - 3f - if (d.recoil > 0f) 2f else 0f)
            // Distribution coupée : un bouchon rouge ferme le lanceur.
            if (!w.feeding && !w.holding) { s.rect(ox + d.x.roundToInt() - 4, oy + Jp.DROP_Y.toInt() + 5, 8, 3, PxPal.BLACK); s.rect(ox + d.x.roundToInt() - 3, oy + Jp.DROP_Y.toInt() + 5, 6, 2, PxPal.RED) }
        }
        // Les billes, chacune avec sa traînée.
        val marble = if (w.feverOn) JpArt.ballGold else JpArt.ball
        val trailA = if (w.feverOn) PxPal.ORANGE else PxPal.GREY; val trailB = if (w.feverOn) PxPal.FLAME else PxPal.STEEL
        for (i in 0 until w.balls.size) {
            val b = w.balls[i]
            s.px((ox + b.x - b.vx * .05f).roundToInt(), (oy + b.y - b.vy * .05f).roundToInt(), trailB)
            s.rect((ox + b.x - b.vx * .028f).roundToInt() - 1, (oy + b.y - b.vy * .028f).roundToInt() - 1, 2, 2, trailA)
            s.blitC(marble, ox + b.x, oy + b.y)
        }
        holes(s, w, ox, oy)
        reels(s, w, ox, oy, clock)
        lamps(s, w, ox, oy, clock)
        if (w.bigWin) flames(s, w, ox, oy, clock)
        effects(w)
        w.vfx.draw(s, ox, oy)
        if (!w.demo) { controls(s, w, ox, oy, clock); hud(s, w, ox, oy, clock) }
        for (i in 0 until w.sparks.size) {
            val p = w.sparks[i]
            if (p.fly && p.tint == Jp.K_GOLD) { s.blitC(JpArt.ballGold, ox + p.x, oy + p.y); continue }
            if (p.fly) { s.rect(ox + p.x.toInt() - 1, oy + p.y.toInt() - 1, 3, 3, PxPal.CYAN); s.px(ox + p.x.toInt(), oy + p.y.toInt(), PxPal.WHITE); continue }
            val c = tint(p.tint, clock, i)
            if (p.life > p.span * .45f) s.rect(ox + p.x.toInt(), oy + p.y.toInt(), 2, 2, c) else s.px(ox + p.x.toInt(), oy + p.y.toInt(), c)
        }
        for (i in 0 until w.pops.size) {
            val p = w.pops[i]
            val c = when (p.kind) { 1 -> PxPal.LIME; 3 -> PxPal.YELLOW; 4 -> rainbow(clock); 5 -> PxPal.PINK; else -> PxPal.YELLOW }
            val scale = when (p.kind) { 0 -> 1; 4 -> 4; else -> 2 }
            s.text(font, p.label, ox + p.x.toInt(), oy + (p.y - p.age * (if (p.kind == 4) 14f else 20f)).toInt(), c, 1, scale, PxPal.BLACK)
        }
        if (w.demo) return
        val ty = oy + Jp.PEG_TOP.toInt() + 24
        if (w.feverOn) {
            val c = rainbow(clock)
            s.frame(ox, oy + Jp.HUD, Jp.W, w.holesTop - Jp.HUD, c); s.frame(ox + 1, oy + Jp.HUD + 1, Jp.W - 2, w.holesTop - Jp.HUD - 2, c)
            s.text(font, feverLabel, ox + Jp.W / 2, ty, c, 1, 3, PxPal.BLACK)
        }
    }

    /** Un clou spécial : une grosse bille de couleur dans un halo qui bat ; elle clignote avant de s'éteindre. */
    private fun gem(s: PxScreen, w: JpWorld, id: Int, x: Float, y: Float, clock: Float) {
        val kind = w.pegKind[id]
        if (w.pegLife[id] < 2f && (clock * 9f).toInt() and 1 == 0) { s.blitC(JpArt.pegLit, x, y); return }
        val color = if (kind == Jp.K_RAINBOW) rainbow(clock) else JpArt.gemTint[kind - 1]
        val pulse = sin(clock * 7f + id)
        // Le halo montre la zone qui compte : une bille qui y entre touche le clou.
        s.ring(x, y, Jp.HALO_R + pulse, color, dotted = true)
        s.blitC(if (kind == Jp.K_RAINBOW) JpArt.gems[Math.floorMod((clock * 10f).toInt(), JpArt.gems.size)] else JpArt.gems[kind - 1], x, y)
        if (kind != Jp.K_GOLD) return
        // Le doré scintille en croix. Plus il est bas, plus il donne de tirages : il l'affiche, et prend un halo de plus par tirage.
        val power = w.pegPower[id]
        val arm = 9 + (pulse * 2f).roundToInt(); val ix = x.roundToInt(); val iy = y.roundToInt()
        s.rect(ix - arm, iy, 3, 1, PxPal.CREAM); s.rect(ix + arm - 2, iy, 3, 1, PxPal.CREAM)
        s.rect(ix, iy - arm, 1, 3, PxPal.CREAM); s.rect(ix, iy + arm - 2, 1, 3, PxPal.CREAM)
        if (power >= 2) s.ring(x, y, Jp.HALO_R + 4f - pulse, PxPal.ORANGE, dotted = true)
        if (power >= 3) s.ring(x, y, Jp.HALO_R + 7f + pulse, rainbow(clock, id), dotted = true)
        if (power >= 2) s.text(font, plus[power], ix, iy - 28, if (power >= 3) rainbow(clock) else PxPal.YELLOW, 1, power - 1, PxPal.BLACK)
    }

    /**
     * Un bumper de flipper : une couronne, un chapeau, une étoile. Il s'allume et gonfle quand il
     * frappe ; sa couronne se remplit à mesure qu'il se charge, et il clignote en arc-en-ciel une
     * fois plein, pour dire qu'on peut le toucher.
     */
    private fun bumper(s: PxScreen, w: JpWorld, i: Int, x: Float, y: Float, clock: Float) {
        val lit = w.bumpFlash[i] > 0f; val ready = w.bumpReady(i)
        val base = if (i % 2 == 0) PxPal.PINK else PxPal.AQUA
        val ring = if (lit) PxPal.WHITE else if (ready) rainbow(clock, i * 2) else base
        val cap = if (lit) PxPal.YELLOW else if (ready && (clock * 6f).toInt() and 1 == 0) PxPal.YELLOW else if (i % 2 == 0) PxPal.PURPLE else PxPal.TEAL
        val grow = if (lit) 2f else if (ready) 1f + sin(clock * 9f) else 0f
        s.disc(x, y, Jp.BUMP_R + 1f + grow, PxPal.BLACK)
        s.disc(x, y, Jp.BUMP_R + grow, ring)
        s.disc(x, y, 7f, PxPal.BLACK); s.disc(x, y, 6f, cap)
        s.disc(x - 2f, y - 2f, 2f, if (lit) PxPal.WHITE else ring)
        val ix = x.roundToInt(); val iy = y.roundToInt()
        s.rect(ix - 1, iy + 1, 3, 1, PxPal.YELLOW); s.rect(ix, iy, 1, 3, PxPal.YELLOW)
        // La charge : des points autour de la couronne, allumés un à un.
        for (k in 0 until Jp.BUMP_CHARGE) {
            val a = -1.5707964f + k * 6.2831855f / Jp.BUMP_CHARGE
            val px = (x + cos(a) * (Jp.BUMP_R + 5f)).roundToInt(); val py = (y + sin(a) * (Jp.BUMP_R + 5f)).roundToInt()
            s.rect(px - 1, py - 1, 2, 2, if (k < w.bumpCharge[i]) (if (ready) rainbow(clock, k) else PxPal.YELLOW) else PxPal.SLATE)
        }
    }

    private fun holes(s: PxScreen, w: JpWorld, ox: Int, oy: Int) {
        for (c in 0 until Jp.COLS) {
            val m = w.mult[c]
            val color = if (w.multBump[c] > 0f) PxPal.WHITE else when { m >= Jp.MULT_MAX -> PxPal.FLAME; m >= 4 -> PxPal.ORANGE; m >= 3 -> PxPal.YELLOW; m >= 2 -> PxPal.WHITE; else -> PxPal.STEEL }
            s.text(font, multLabel[m], ox + c * Jp.COLW + Jp.COLW / 2, oy + w.holesTop + 6 - if (w.multBump[c] > 0f) 2 else 0, color, 1, 2)
        }
    }

    private fun reels(s: PxScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        val top = oy + w.slotTop + 5; val tall = Jp.ROWS * Jp.CELL_H
        val showing = w.slot == JpWorld.Slot.SHOW
        val blink = (clock * 8f).toInt() and 1 == 0
        for (c in 0 until Jp.COLS) {
            val x0 = ox + Jp.cellX(c)
            s.rect(x0, top, Jp.CELL_W, tall, PxPal.WHITE)
            if (showing) for (r in 0 until Jp.ROWS) if (w.winCell[c * Jp.ROWS + r])
                s.rect(x0, top + r * Jp.CELL_H, Jp.CELL_W, Jp.CELL_H, if (blink) PxPal.YELLOW else PxPal.CREAM)
        }
        // Un trait par suite gagnante, de la couleur de son symbole.
        if (showing) for (i in 0 until w.wins.size) {
            val win = w.wins[i]
            val xa = ox + Jp.cellX(win.c) + Jp.CELL_W / 2; val ya = top + win.r * Jp.CELL_H + Jp.CELL_H / 2
            val xb = ox + Jp.cellX(win.c + (win.len - 1) * win.dc) + Jp.CELL_W / 2; val yb = top + (win.r + (win.len - 1) * win.dr) * Jp.CELL_H + Jp.CELL_H / 2
            // Trois pixels d'épaisseur, en travers du trait.
            for (t in -1..1) if (win.dc == 0) s.line(xa + t, ya, xb + t, yb, JpArt.symbolTint[win.symbol]) else s.line(xa, ya + t, xb, yb + t, JpArt.symbolTint[win.symbol])
        }
        for (c in 0 until Jp.COLS) {
            val x0 = ox + Jp.cellX(c)
            val sc = w.scroll(c); val base = floor(sc).toInt(); val frac = sc - base
            val bump = if (w.reelT[c] <= 0f && w.reelBump[c] > 0f) 2 else 0
            val strip = w.strips[c]
            for (i in -1..Jp.ROWS) {
                val sym = strip[Math.floorMod(base + i, strip.size)]
                JpArt.blitClip(s, JpArt.symbols[sym], x0 + (Jp.CELL_W - JpArt.SYM) / 2, top + ((i - frac) * Jp.CELL_H).roundToInt() + (Jp.CELL_H - JpArt.SYM) / 2 + bump, top, top + tall)
            }
            // Le haut et le bas s'assombrissent : le rouleau est un cylindre.
            s.shade(x0, top, Jp.CELL_W, 4, PxPal.PALE, 2); s.shade(x0, top + tall - 4, Jp.CELL_W, 4, PxPal.PALE, 2)
            s.rect(x0, top, Jp.CELL_W, 1, PxPal.GREY); s.rect(x0, top + tall - 1, Jp.CELL_W, 1, PxPal.GREY)
        }
    }

    /** Un gros gain : des flammes arc-en-ciel montent du coffre et lèchent les cases d'arrivée, tant que le résultat reste affiché. */
    private fun flames(s: PxScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        // Elles montent vite, puis retombent sur la fin.
        val u = (w.slotT / w.showTime).coerceIn(0f, 1f)
        val force = if (u < .15f) u / .15f else if (u > .7f) (1f - u) / .3f else 1f
        val base = oy + w.slotTop + 2
        for (x in 0 until Jp.W step 2) {
            val tall = (force * (9f + 11f * abs(sin(x * .23f + clock * 11f)) + 7f * sin(x * .061f - clock * 6f) + 5f * sin(x * .9f + clock * 17f))).toInt()
            if (tall <= 0) continue
            val c = rainbow(clock, x / 14)
            s.rect(ox + x, base - tall, 2, tall, c)
            // Le cœur de la flamme est blanc, sa pointe s'effiloche.
            if (tall > 8) s.rect(ox + x, base - tall / 3, 2, tall / 3, PxPal.WHITE)
            if (tall > 4 && (x / 2 + (clock * 20f).toInt()) % 3 == 0) s.px(ox + x, base - tall - 2, c)
        }
        val c = rainbow(clock)
        s.frame(ox, oy + w.slotTop, Jp.W, Jp.SLOT_H, c); s.frame(ox + 1, oy + w.slotTop + 1, Jp.W - 2, Jp.SLOT_H - 2, c)
    }

    /** La guirlande du coffre : elle court doucement, s'emballe quand les rouleaux tournent, et s'affole sur un gain. */
    private fun lamps(s: PxScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        val y0 = oy + w.slotTop + 1; val y1 = oy + w.slotTop + Jp.SLOT_H - 3
        val paying = w.slot == JpWorld.Slot.SHOW && w.lastGain > 0; val hot = w.slot == JpWorld.Slot.SPIN
        val phase = (clock * (if (paying) 16f else if (hot) 9f else 3f)).toInt()
        val dark = PxPal.of('p')
        for (i in 0 until 36) {
            val x = ox + 4 + i * 10
            for (side in 0..1) {
                val k = if (side == 0) i + phase else i - phase
                val on = if (paying) k and 1 == 0 else Math.floorMod(k, 3) == 0
                val c = if (!on) dark else if (paying) RAINBOW[Math.floorMod(k, RAINBOW.size)] else if (hot) PxPal.CREAM else PxPal.YELLOW
                s.rect(x, if (side == 0) y0 else y1, 2, 2, c)
            }
        }
    }

    private fun controls(s: PxScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        val top = oy + w.h - Jp.CONTROLS
        // La cadence : une réglette, lente à gauche, rapide à droite.
        val ty = top + 30; val x0 = ox + Jp.SLIDER_X0
        // L'interrupteur de la distribution : vert et poussé à droite quand les billes tombent.
        val fx = ox + Jp.FEED_X + 2; val fy = top + 16
        s.rect(fx, fy, 32, 16, PxPal.BLACK)
        s.rect(fx + 1, fy + 1, 30, 14, if (w.feeding) PxPal.GREEN else PxPal.SLATE)
        s.rect(fx + 1, fy + 1, 30, 1, if (w.feeding) PxPal.LIME else PxPal.STEEL)
        val knob = if (w.feeding) fx + 17 else fx + 2
        s.rect(knob, fy + 2, 13, 12, PxPal.BLACK); s.rect(knob + 1, fy + 3, 11, 10, if (w.feeding) PxPal.WHITE else PxPal.GREY)
        s.rect(knob + 1, fy + 11, 11, 2, if (w.feeding) PxPal.PALE else PxPal.STEEL)
        s.blit(JpArt.droppers[0], fx + 7, top + 1)
        s.rect(x0, ty - 1, Jp.SLIDER_W, 3, PxPal.SLATE); s.rect(x0, ty - 1, Jp.SLIDER_W, 1, PxPal.STEEL)
        for (k in 0..4) s.rect(x0 + k * (Jp.SLIDER_W - 1) / 4, ty - 4, 1, 9, PxPal.SLATE)
        val kx = x0 + (Jp.sliderOf(w.tick) * Jp.SLIDER_W).roundToInt()
        s.rect(kx - 5, ty - 8, 11, 17, PxPal.BLACK); s.rect(kx - 4, ty - 7, 9, 15, PxPal.ORANGE)
        s.rect(kx - 4, ty - 7, 9, 1, PxPal.CREAM); s.rect(kx - 4, ty - 7, 1, 15, PxPal.CREAM); s.rect(kx - 4, ty + 6, 9, 2, PxPal.FLAME)
        val tenth = (w.tick * 10f).roundToInt()
        if (tenth != tickN) { tickN = tenth; tickS = out.text(JpText.TICK, tenth / 10f) }
        s.text(font, tickS, x0 + Jp.SLIDER_W / 2, top + 6, PxPal.PALE, 1)
        // Les tirages en réserve : les rouleaux les jouent tout seuls, un par un.
        val sx = ox + Jp.SPINS_X; val cy = top + 14
        s.rect(sx, top + 8, 172, 30, PxPal.BLACK); s.rect(sx + 1, top + 9, 170, 28, PxPal.NAVY); s.frame(sx + 2, top + 10, 168, 26, if (w.spinsBump > 0f) PxPal.YELLOW else PxPal.SLATE)
        s.blit(JpArt.reelIcon, sx + 8, cy + 3)
        if (w.spins != spinsN) { spinsN = w.spins; spinsS = w.spins.toString() }
        s.text(font, spinsS, sx + 164, cy + 2 - if (w.spinsBump > .15f) 1 else 0, if (w.spinsBump > 0f) PxPal.WHITE else if (w.spins > 0) PxPal.YELLOW else PxPal.STEEL, 2, 2)
        // Le clou violet a doublé le prochain gain : une étiquette le rappelle, au-dessus des rouleaux.
        if (w.doubleNext) {
            val tw = font.width(font.prepare(timesTwo)) * 2 + 8
            s.rect(ox + Jp.W - tw - 4, top - Jp.SLOT_H - 16, tw, 18, PxPal.BLACK); s.rect(ox + Jp.W - tw - 3, top - Jp.SLOT_H - 15, tw - 2, 16, PxPal.PURPLE)
            s.text(font, timesTwo, ox + Jp.W - tw, top - Jp.SLOT_H - 13, PxPal.WHITE, 0, 2)
        }
    }

    private fun hud(s: PxScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        s.blit(if (w.feverOn || w.stockBump > 0f) JpArt.ballGold else JpArt.ball, ox + 8, oy + 11)
        if (w.stock != stockN) { stockN = w.stock; stockS = w.stock.toString() }
        val low = w.stock <= 10 && !w.feverOn
        val color = if (w.stockBump > 0f) PxPal.LIME else if (low && (clock * 4f).toInt() and 1 == 0) PxPal.FLAME else PxPal.WHITE
        s.text(font, stockS, ox + 20, oy + 8 - if (w.stockBump > .12f) 1 else 0, color, 0, 2)
        if (w.score != scoreN) { scoreN = w.score; scoreS = w.score.toString() }
        // Le score, au milieu du bandeau : c'est lui le but de la partie.
        s.text(font, scoreS, ox + Jp.W / 2, oy + 8, PxPal.YELLOW, 1, 2)
        s.rect(ox + Jp.W - 19, oy + 9, 3, 11, PxPal.PALE); s.rect(ox + Jp.W - 13, oy + 9, 3, 11, PxPal.PALE)
    }

    private companion object {
        val RAINBOW = intArrayOf(PxPal.YELLOW, PxPal.ORANGE, PxPal.PINK, PxPal.CYAN, PxPal.LIME, PxPal.WHITE)
    }
}
