package com.Atom2Universe.app.games.jackpot

import com.Atom2Universe.app.games.spacefight.SfFont
import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.games.spacefight.SfSprite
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

    private fun make(w: Int, h: Int, outline: Boolean = true, paint: (SfScreen) -> Unit): SfSprite {
        val s = SfScreen(w, h)
        paint(s)
        val px = s.buf.copyOf(w * h)
        if (outline) {
            val src = px.copyOf()
            for (y in 0 until h) for (x in 0 until w) {
                if (src[y * w + x] != 0) continue
                val near = (x > 0 && src[y * w + x - 1] != 0) || (x < w - 1 && src[y * w + x + 1] != 0) ||
                    (y > 0 && src[(y - 1) * w + x] != 0) || (y < h - 1 && src[(y + 1) * w + x] != 0)
                if (near) px[y * w + x] = SfPal.BLACK
            }
        }
        return SfSprite(w, h, px)
    }

    /** Remplit une forme en l'ombrant : la lumière vient d'en haut à gauche. [ramp] va du sombre au clair. */
    private fun shape(s: SfScreen, cx: Float, cy: Float, r: Float, ramp: String, inside: (Float, Float) -> Boolean) {
        for (y in 0 until s.h) for (x in 0 until s.w) {
            val dx = x - cx; val dy = y - cy
            if (!inside(dx, dy)) continue
            val light = -(dx + dy) / (2f * r)
            val i = when { light > .36f -> 3; light > .02f -> 2; light > -.36f -> 1; else -> 0 }
            s.px(x, y, SfPal.of(ramp[i]))
        }
    }

    private fun globe(s: SfScreen, cx: Float, cy: Float, r: Float, ramp: String) {
        shape(s, cx, cy, r, ramp) { dx, dy -> dx * dx + dy * dy <= r * r }
        s.px((cx - r * .42f).roundToInt(), (cy - r * .42f).roundToInt(), SfPal.WHITE)
    }

    private fun rows(rows: Array<String>, colors: (Int, Char) -> Int, pad: Int = 1): SfSprite {
        val w = rows.maxOf { it.length } + pad * 2; val h = rows.size + pad * 2
        return make(w, h) { s -> for ((y, row) in rows.withIndex()) for ((x, c) in row.withIndex()) if (c != '.') s.px(x + pad, y + pad, colors(y, c)) }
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
    val symbols: Array<SfSprite> = arrayOf(
        make(SYM, SYM) { s -> globe(s, 10.5f, 10.5f, 8f, "hijk") },
        make(SYM, SYM) { s ->
            s.rect(10, 12, 2, 8, SfPal.of('d'))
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
                    s.px(x, y, SfPal.of('o')); s.px(x, y + 1, SfPal.of('n'))
                }
            }
            ring(false); globe(s, 10.5f, 10.5f, 6.5f, "tuvk"); ring(true)
        },
        make(SYM, SYM) { s ->
            for ((y, row) in SEVEN.withIndex()) for ((x, c) in row.withIndex()) if (c == '#')
                s.px(x + 4, y + 4, SfPal.of(when { y == 0 -> 'b'; y < 5 -> '9'; y < 10 -> '8'; else -> '7' }))
        }
    )

    /** Teinte dominante de chaque symbole, pour les effets. */
    val symbolTint = intArrayOf(SfPal.SKY, SfPal.LIME, SfPal.ORANGE, SfPal.PINK, SfPal.YELLOW, SfPal.AQUA, SfPal.RED)

    private fun marble(dark: Char, mid: Char, light: Char): SfSprite = make(7, 7, outline = false) { s ->
        for (y in 0 until 7) for (x in 0 until 7) {
            val dx = x - 3; val dy = y - 3; val d2 = dx * dx + dy * dy
            if (d2 > 10) continue
            s.px(x, y, SfPal.of(when { d2 >= 8 -> dark; dx + dy <= -2 -> light; else -> mid }))
        }
    }

    val ball = marble('3', '5', '6')
    val ballGold = marble('a', 'b', 'c')

    private fun pegSprite(dark: Char, mid: Char, light: Char): SfSprite = make(5, 5, outline = false) { s ->
        for (y in 0 until 5) for (x in 0 until 5) {
            val dx = x - 2; val dy = y - 2; val d2 = dx * dx + dy * dy
            if (d2 > 5) continue
            s.px(x, y, SfPal.of(when { dx == -1 && dy == -1 -> light; d2 >= 4 -> dark; else -> mid }))
        }
    }

    /** Les clous ordinaires : une couleur par rang, en arc-en-ciel qui descend. */
    private val ROW_RAMPS = arrayOf("89b", "9ac", "abc", "efg", "uvk", "ijk", "mno", "no6")
    val rowPegs = Array(ROW_RAMPS.size) { pegSprite(ROW_RAMPS[it][0], ROW_RAMPS[it][1], ROW_RAMPS[it][2]) }
    val rowTint = IntArray(ROW_RAMPS.size) { SfPal.of(ROW_RAMPS[it][1]) }
    val peg = rowPegs[1]
    val pegLit = pegSprite('c', '6', '6')
    /** Les clous des moulins sont en acier : on voit d'un coup d'œil qu'ils ne sont pas comme les autres. */
    val pegSteel = pegSprite('3', '5', '6')

    /** Les clous spéciaux, dans l'ordre de [Jp.K_GOLD] à [Jp.K_VIOLET] ; l'arc-en-ciel les fait défiler. */
    val gems = arrayOf("abc6", "defg", "hijk", "789a", "lmno").map { ramp -> make(15, 15) { s -> globe(s, 7f, 7f, 6f, ramp) } }.toTypedArray()
    val gemTint = intArrayOf(SfPal.YELLOW, SfPal.LIME, SfPal.SKY, SfPal.FLAME, SfPal.VIOLET)

    private fun dropper(accent: Char, dark: Char): SfSprite = make(19, 16) { s ->
        s.rect(1, 1, 17, 3, SfPal.PALE); s.rect(1, 1, 17, 1, SfPal.WHITE)
        s.rect(2, 4, 15, 5, SfPal.GREY); s.rect(2, 4, 1, 5, SfPal.PALE); s.rect(16, 4, 1, 5, SfPal.STEEL)
        s.rect(2, 6, 15, 2, SfPal.of(accent))
        s.rect(5, 9, 9, 3, SfPal.STEEL); s.rect(5, 9, 1, 3, SfPal.GREY)
        s.rect(7, 12, 5, 3, SfPal.of(accent)); s.rect(7, 14, 5, 1, SfPal.of(dark))
    }

    val droppers = arrayOf(dropper('a', '9'), dropper('v', 'u'))

    val lock = rows(arrayOf("..#####..", ".##...##.", ".##...##.", "#########", "#########", "####.####", "####.####", "#########"),
        { y, _ -> if (y < 3) SfPal.PALE else if (y == 3) SfPal.CREAM else SfPal.YELLOW })

    /** Un rouleau miniature, pour le compteur de tirages. */
    val reelIcon = make(13, 13) { s ->
        s.rect(1, 1, 11, 11, SfPal.WHITE); s.rect(1, 1, 11, 2, SfPal.PALE); s.rect(1, 10, 11, 2, SfPal.PALE)
        s.rect(4, 4, 5, 2, SfPal.RED); s.rect(7, 6, 2, 2, SfPal.RED); s.rect(6, 8, 2, 2, SfPal.RED)
    }

    fun blitClip(s: SfScreen, sp: SfSprite, x: Int, y: Int, y0: Int, y1: Int) {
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
class JpPainter(private val font: SfFont, private val out: JpOut) {
    private var bg = IntArray(0)
    private var bgFor: JpWorld? = null
    private val multLabel = Array(Jp.MULT_MAX + 1) { out.text(JpText.MULT, it) }
    private val pullLabel = out.text(JpText.PULL)
    private val cashLabel = out.text(JpText.CASH)
    private val feverLabel = out.text(JpText.FEVER)
    private val plusTwo = out.text(JpText.GAIN, 2)
    private val timesTwo = out.text(JpText.MULT, 2)
    private var stockN = -1; private var stockS = ""
    private var spinsN = -1; private var spinsS = ""
    private var potN = -1; private var potS = ""
    private var scoreN = -1; private var scoreS = ""
    private var tickN = -1; private var tickS = ""

    private fun buildBg(w: JpWorld) {
        val t = SfScreen(Jp.W, w.h)
        t.clear(SfPal.NAVY)
        // Le fond passe du bleu nuit, en haut, au violet, en bas, par trames.
        val top = Jp.HUD; val span = w.holesTop - top; val band = span / 6
        t.shade(0, top, Jp.W, band, SfPal.DEEP, 2); t.shade(0, top + band, Jp.W, band, SfPal.DEEP, 1)
        t.shade(0, w.holesTop - 2 * band, Jp.W, band, SfPal.of('l'), 1); t.shade(0, w.holesTop - band, Jp.W, band, SfPal.of('l'), 2)
        for (y in Jp.HUD until w.holesTop step 8) for (x in ((y / 8) and 1) * 8 + 3 until Jp.W step 16) t.px(x, y + 3, SfPal.STEEL)
        t.rect(0, 0, Jp.W, Jp.HUD, SfPal.BLACK); t.rect(0, Jp.HUD - 1, Jp.W, 1, SfPal.SLATE)
        t.rect(0, Jp.DROP_Y.toInt() - 8, Jp.W, 2, SfPal.SLATE); t.rect(0, Jp.DROP_Y.toInt() - 8, Jp.W, 1, SfPal.STEEL)
        // Les rails des rangs qui glissent.
        for (ry in w.rails) { t.rect(6, ry.toInt(), Jp.W - 12, 1, SfPal.STEEL); t.rect(6, ry.toInt() + 1, Jp.W - 12, 1, SfPal.BLACK) }
        // Les cinq cases d'arrivée, une par rouleau.
        t.rect(0, w.holesTop, Jp.W, Jp.HOLES_H, SfPal.BLACK)
        for (k in 0..Jp.COLS) {
            val x = (k * Jp.COLW).coerceIn(1, Jp.W - 2)
            t.rect(x - 1, w.holesTop, 3, Jp.HOLES_H, SfPal.GREY); t.rect(x - 1, w.holesTop, 1, Jp.HOLES_H, SfPal.PALE)
            if (k in 1 until Jp.COLS) { t.disc(x.toFloat(), w.holesTop.toFloat(), 3f, SfPal.GREY); t.px(x - 1, w.holesTop - 1, SfPal.WHITE) }
        }
        // Le coffre des rouleaux.
        val y = w.slotTop
        t.rect(0, y, Jp.W, Jp.SLOT_H, SfPal.ORANGE); t.rect(0, y, Jp.W, 1, SfPal.CREAM); t.rect(0, y + Jp.SLOT_H - 1, Jp.W, 1, SfPal.of('p'))
        t.rect(2, y + 2, Jp.W - 4, Jp.SLOT_H - 4, SfPal.of('q'))
        for (c in 0 until Jp.COLS) t.rect(Jp.cellX(c) - 1, y + 4, Jp.CELL_W + 2, Jp.ROWS * Jp.CELL_H + 2, SfPal.BLACK)
        t.rect(0, w.h - Jp.CONTROLS, Jp.W, Jp.CONTROLS, SfPal.BLACK); t.rect(0, w.h - Jp.CONTROLS, Jp.W, 1, SfPal.SLATE)
        bg = t.buf.copyOf(Jp.W * w.h)
        bgFor = w
    }

    private fun rainbow(clock: Float, shift: Int = 0) = RAINBOW[Math.floorMod((clock * 10f).toInt() + shift, RAINBOW.size)]

    /** La couleur d'une étincelle, d'après la teinte que les règles lui ont donnée. */
    private fun tint(t: Int, clock: Float, salt: Int): Int = when {
        t >= JpWorld.ROW_TINT -> JpArt.rowTint[(t - JpWorld.ROW_TINT) % JpArt.rowTint.size]
        t == Jp.K_RAINBOW -> rainbow(clock, salt)
        t in 1..5 -> JpArt.gemTint[t - 1]
        else -> SfPal.WHITE
    }

    fun draw(s: SfScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        if (bgFor !== w) buildBg(w)
        val dx0 = max(0, ox); val sx0 = dx0 - ox; val n = min(Jp.W - sx0, s.w - dx0)
        if (n > 0) for (y in 0 until w.h) { val yy = y + oy; if (yy in 0 until s.h) System.arraycopy(bg, y * Jp.W + sx0, s.buf, yy * s.w + dx0, n) }
        // Les bras des moulins d'abord, sous leurs clous.
        for (id in 0 until w.pegCount) if (w.pegMode[id] == JpPlan.ORBIT) {
            val hx = ox + w.pegCx[id].roundToInt(); val hy = oy + w.pegCy[id].roundToInt()
            s.line(hx, hy, ox + w.pegX[id].roundToInt(), oy + w.pegY[id].roundToInt(), SfPal.GREY)
            s.disc(hx.toFloat(), hy.toFloat(), 3.5f, SfPal.STEEL)
        }
        for (id in 0 until w.pegCount) {
            val x = ox + w.pegX[id]; val y = oy + w.pegY[id]
            if (w.pegKind[id] != Jp.K_NONE) gem(s, w, id, x, y, clock)
            else s.blitC(if (w.pegFlash[id] > 0f) JpArt.pegLit else if (w.pegMode[id] == JpPlan.ORBIT) JpArt.pegSteel else JpArt.rowPegs[w.pegBand(id) % JpArt.rowPegs.size], x, y)
        }
        for (i in w.bumpX.indices) bumper(s, ox + w.bumpX[i], oy + w.bumpY[i], w.bumpFlash[i] > 0f, i)
        for (i in 0 until w.droppers.size) {
            val d = w.droppers[i]
            s.blitC(JpArt.droppers[i % 2], ox + d.x, oy + Jp.DROP_Y - 3f - if (d.recoil > 0f) 2f else 0f)
            // Distribution coupée : un bouchon rouge ferme le lanceur.
            if (!w.feeding && !w.holding) { s.rect(ox + d.x.roundToInt() - 4, oy + Jp.DROP_Y.toInt() + 5, 8, 3, SfPal.BLACK); s.rect(ox + d.x.roundToInt() - 3, oy + Jp.DROP_Y.toInt() + 5, 6, 2, SfPal.RED) }
        }
        // Les billes, chacune avec sa traînée.
        val marble = if (w.feverOn) JpArt.ballGold else JpArt.ball
        val trailA = if (w.feverOn) SfPal.ORANGE else SfPal.GREY; val trailB = if (w.feverOn) SfPal.FLAME else SfPal.STEEL
        for (i in 0 until w.balls.size) {
            val b = w.balls[i]
            s.px((ox + b.x - b.vx * .05f).roundToInt(), (oy + b.y - b.vy * .05f).roundToInt(), trailB)
            s.rect((ox + b.x - b.vx * .028f).roundToInt() - 1, (oy + b.y - b.vy * .028f).roundToInt() - 1, 2, 2, trailA)
            s.blitC(marble, ox + b.x, oy + b.y)
        }
        holes(s, w, ox, oy)
        reels(s, w, ox, oy, clock)
        lamps(s, w, ox, oy, clock)
        if (!w.demo) { controls(s, w, ox, oy, clock); hud(s, w, ox, oy, clock) }
        for (i in 0 until w.sparks.size) {
            val p = w.sparks[i]
            if (p.fly && p.tint == Jp.K_GOLD) { s.blitC(JpArt.ballGold, ox + p.x, oy + p.y); continue }
            if (p.fly) { s.rect(ox + p.x.toInt() - 1, oy + p.y.toInt() - 1, 3, 3, SfPal.CYAN); s.px(ox + p.x.toInt(), oy + p.y.toInt(), SfPal.WHITE); continue }
            val c = tint(p.tint, clock, i)
            if (p.life > p.span * .45f) s.rect(ox + p.x.toInt(), oy + p.y.toInt(), 2, 2, c) else s.px(ox + p.x.toInt(), oy + p.y.toInt(), c)
        }
        for (i in 0 until w.pops.size) {
            val p = w.pops[i]
            val c = when (p.kind) { 1 -> SfPal.LIME; 3 -> SfPal.YELLOW; 4 -> rainbow(clock); 5 -> SfPal.PINK; else -> SfPal.YELLOW }
            val scale = when (p.kind) { 0 -> 1; 4 -> 4; else -> 2 }
            s.text(font, p.label, ox + p.x.toInt(), oy + (p.y - p.age * (if (p.kind == 4) 14f else 20f)).toInt(), c, 1, scale, SfPal.BLACK)
        }
        if (w.demo) return
        val ty = oy + Jp.PEG_TOP.toInt() + 24
        if (w.feverOn) {
            val c = rainbow(clock)
            s.frame(ox, oy + Jp.HUD, Jp.W, w.holesTop - Jp.HUD, c); s.frame(ox + 1, oy + Jp.HUD + 1, Jp.W - 2, w.holesTop - Jp.HUD - 2, c)
            s.text(font, feverLabel, ox + Jp.W / 2, ty, c, 1, 3, SfPal.BLACK)
        }
    }

    /** Un clou spécial : une grosse bille de couleur dans un halo qui bat ; elle clignote avant de s'éteindre. */
    private fun gem(s: SfScreen, w: JpWorld, id: Int, x: Float, y: Float, clock: Float) {
        val kind = w.pegKind[id]
        if (w.pegLife[id] < 2f && (clock * 9f).toInt() and 1 == 0) { s.blitC(JpArt.pegLit, x, y); return }
        val color = if (kind == Jp.K_RAINBOW) rainbow(clock) else JpArt.gemTint[kind - 1]
        val pulse = sin(clock * 7f + id)
        // Le halo montre la zone qui compte : une bille qui y entre touche le clou.
        s.ring(x, y, Jp.HALO_R + pulse, color, dotted = true)
        s.blitC(if (kind == Jp.K_RAINBOW) JpArt.gems[Math.floorMod((clock * 10f).toInt(), JpArt.gems.size)] else JpArt.gems[kind - 1], x, y)
        if (kind != Jp.K_GOLD) return
        // Le doré scintille en croix ; dans la moitié basse il vaut deux tirages, et il l'affiche.
        val arm = 9 + (pulse * 2f).roundToInt(); val ix = x.roundToInt(); val iy = y.roundToInt()
        s.rect(ix - arm, iy, 3, 1, SfPal.CREAM); s.rect(ix + arm - 2, iy, 3, 1, SfPal.CREAM)
        s.rect(ix, iy - arm, 1, 3, SfPal.CREAM); s.rect(ix, iy + arm - 2, 1, 3, SfPal.CREAM)
        if (w.goldReward(id) > 1) s.text(font, plusTwo, ix, iy - 25, SfPal.YELLOW, 1, 1, SfPal.BLACK)
    }

    /** Un bumper de flipper : une couronne, un chapeau, une étoile ; il s'allume et gonfle quand il frappe. */
    private fun bumper(s: SfScreen, x: Float, y: Float, lit: Boolean, index: Int) {
        val ring = if (lit) SfPal.WHITE else if (index % 2 == 0) SfPal.PINK else SfPal.AQUA
        val cap = if (lit) SfPal.YELLOW else if (index % 2 == 0) SfPal.PURPLE else SfPal.TEAL
        s.disc(x, y, Jp.BUMP_R + if (lit) 3f else 1f, SfPal.BLACK)
        s.disc(x, y, Jp.BUMP_R + if (lit) 2f else 0f, ring)
        s.disc(x, y, 7f, SfPal.BLACK); s.disc(x, y, 6f, cap)
        s.disc(x - 2f, y - 2f, 2f, if (lit) SfPal.WHITE else ring)
        val ix = x.roundToInt(); val iy = y.roundToInt()
        s.rect(ix - 1, iy + 1, 3, 1, SfPal.YELLOW); s.rect(ix, iy, 1, 3, SfPal.YELLOW)
    }

    private fun holes(s: SfScreen, w: JpWorld, ox: Int, oy: Int) {
        for (c in 0 until Jp.COLS) {
            val m = w.mult[c]
            val color = if (w.multBump[c] > 0f) SfPal.WHITE else when { m >= Jp.MULT_MAX -> SfPal.FLAME; m >= 4 -> SfPal.ORANGE; m >= 3 -> SfPal.YELLOW; m >= 2 -> SfPal.WHITE; else -> SfPal.STEEL }
            s.text(font, multLabel[m], ox + c * Jp.COLW + Jp.COLW / 2, oy + w.holesTop + 6 - if (w.multBump[c] > 0f) 2 else 0, color, 1, 2)
        }
    }

    private fun reels(s: SfScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        val top = oy + w.slotTop + 5; val tall = Jp.ROWS * Jp.CELL_H
        val paying = w.slot == JpWorld.Slot.PAY
        val choosing = w.slot == JpWorld.Slot.REST && !w.spent
        val blink = (clock * 8f).toInt() and 1 == 0
        for (c in 0 until Jp.COLS) {
            val x0 = ox + Jp.cellX(c)
            s.rect(x0, top, Jp.CELL_W, tall, SfPal.WHITE)
            if (w.reelT[c] <= 0f) for (r in 0 until Jp.ROWS) if (w.winCell[c * Jp.ROWS + r])
                s.rect(x0, top + r * Jp.CELL_H, Jp.CELL_W, Jp.CELL_H, if (paying && blink) SfPal.YELLOW else SfPal.CREAM)
        }
        // Le trait de la suite qu'on est en train de payer.
        if (paying && w.payIndex in 0 until w.wins.size) {
            val win = w.wins[w.payIndex]; val line = Jp.LINES[win.line]
            for (k in win.from until win.from + win.len - 1) {
                val xa = ox + Jp.cellX(k) + Jp.CELL_W / 2; val ya = top + line[k] * Jp.CELL_H + Jp.CELL_H / 2
                val xb = ox + Jp.cellX(k + 1) + Jp.CELL_W / 2; val yb = top + line[k + 1] * Jp.CELL_H + Jp.CELL_H / 2
                for (t in -1..1) s.line(xa, ya + t, xb, yb + t, JpArt.symbolTint[win.symbol])
            }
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
            s.shade(x0, top, Jp.CELL_W, 4, SfPal.PALE, 2); s.shade(x0, top + tall - 4, Jp.CELL_W, 4, SfPal.PALE, 2)
            s.rect(x0, top, Jp.CELL_W, 1, SfPal.GREY); s.rect(x0, top + tall - 1, Jp.CELL_W, 1, SfPal.GREY)
            // Un tirage déjà encaissé s'éteint : il ne vaut plus rien tant qu'on n'a pas retiré.
            if (w.spent && w.slot == JpWorld.Slot.REST) s.shade(x0, top, Jp.CELL_W, tall, SfPal.GREY, 2)
            if (w.locked[c]) {
                s.frame(x0 - 1, top - 1, Jp.CELL_W + 2, tall + 2, SfPal.CYAN); s.frame(x0, top, Jp.CELL_W, tall, SfPal.SKY)
                s.blit(JpArt.lock, x0 + Jp.CELL_W / 2 - JpArt.lock.w / 2, top - 5)
            } else if (choosing && (clock * 3f).toInt() and 1 == 0) {
                // Une colonne qu'on peut bloquer le montre par ses coins.
                s.rect(x0, top, 8, 2, SfPal.YELLOW); s.rect(x0 + Jp.CELL_W - 8, top, 8, 2, SfPal.YELLOW)
                s.rect(x0, top + tall - 2, 8, 2, SfPal.YELLOW); s.rect(x0 + Jp.CELL_W - 8, top + tall - 2, 8, 2, SfPal.YELLOW)
                s.rect(x0, top, 2, 8, SfPal.YELLOW); s.rect(x0 + Jp.CELL_W - 2, top, 2, 8, SfPal.YELLOW)
                s.rect(x0, top + tall - 8, 2, 8, SfPal.YELLOW); s.rect(x0 + Jp.CELL_W - 2, top + tall - 8, 2, 8, SfPal.YELLOW)
            }
        }
    }

    /** La guirlande du coffre : elle court doucement, s'emballe quand il y a de quoi encaisser, et s'affole au paiement. */
    private fun lamps(s: SfScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        val y0 = oy + w.slotTop + 1; val y1 = oy + w.slotTop + Jp.SLOT_H - 3
        val paying = w.slot == JpWorld.Slot.PAY; val hot = w.canCash
        val phase = (clock * (if (paying) 16f else if (hot) 9f else 3f)).toInt()
        val dark = SfPal.of('p')
        for (i in 0 until 36) {
            val x = ox + 4 + i * 10
            for (side in 0..1) {
                val k = if (side == 0) i + phase else i - phase
                val on = if (paying) k and 1 == 0 else Math.floorMod(k, 3) == 0
                val c = if (!on) dark else if (paying) RAINBOW[Math.floorMod(k, RAINBOW.size)] else if (hot) SfPal.CREAM else SfPal.YELLOW
                s.rect(x, if (side == 0) y0 else y1, 2, 2, c)
            }
        }
    }

    private fun face(s: SfScreen, x: Int, y: Int, bw: Int, bh: Int, body: Int, light: Int, dark: Int) {
        s.rect(x, y, bw, bh, SfPal.BLACK); s.rect(x + 1, y + 1, bw - 2, bh - 2, body)
        s.rect(x + 1, y + 1, bw - 2, 1, light); s.rect(x + 1, y + 1, 1, bh - 2, light)
        s.rect(x + 1, y + bh - 3, bw - 2, 2, dark); s.rect(x + bw - 2, y + 1, 1, bh - 2, dark)
    }

    private fun controls(s: SfScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        val top = oy + w.h - Jp.CONTROLS
        // La cadence : une réglette, lente à gauche, rapide à droite.
        val ty = top + 30; val x0 = ox + Jp.SLIDER_X0
        // L'interrupteur de la distribution : vert et poussé à droite quand les billes tombent.
        val fx = ox + Jp.FEED_X + 2; val fy = top + 16
        s.rect(fx, fy, 32, 16, SfPal.BLACK)
        s.rect(fx + 1, fy + 1, 30, 14, if (w.feeding) SfPal.GREEN else SfPal.SLATE)
        s.rect(fx + 1, fy + 1, 30, 1, if (w.feeding) SfPal.LIME else SfPal.STEEL)
        val knob = if (w.feeding) fx + 17 else fx + 2
        s.rect(knob, fy + 2, 13, 12, SfPal.BLACK); s.rect(knob + 1, fy + 3, 11, 10, if (w.feeding) SfPal.WHITE else SfPal.GREY)
        s.rect(knob + 1, fy + 11, 11, 2, if (w.feeding) SfPal.PALE else SfPal.STEEL)
        s.blit(JpArt.droppers[0], fx + 7, top + 1)
        s.rect(x0, ty - 1, Jp.SLIDER_W, 3, SfPal.SLATE); s.rect(x0, ty - 1, Jp.SLIDER_W, 1, SfPal.STEEL)
        for (k in 0..4) s.rect(x0 + k * (Jp.SLIDER_W - 1) / 4, ty - 4, 1, 9, SfPal.SLATE)
        val kx = x0 + (Jp.sliderOf(w.tick) * Jp.SLIDER_W).roundToInt()
        s.rect(kx - 5, ty - 8, 11, 17, SfPal.BLACK); s.rect(kx - 4, ty - 7, 9, 15, SfPal.ORANGE)
        s.rect(kx - 4, ty - 7, 9, 1, SfPal.CREAM); s.rect(kx - 4, ty - 7, 1, 15, SfPal.CREAM); s.rect(kx - 4, ty + 6, 9, 2, SfPal.FLAME)
        val tenth = (w.tick * 10f).roundToInt()
        if (tenth != tickN) { tickN = tenth; tickS = out.text(JpText.TICK, tenth / 10f) }
        s.text(font, tickS, x0 + Jp.SLIDER_W / 2, top + 6, SfPal.PALE, 1)
        // La manette : elle porte le nombre de tirages en réserve.
        val by = top + 10
        val px = ox + Jp.PULL_X; val pull = w.canPull
        if (pull) face(s, px, by, Jp.PULL_W, 26, SfPal.SKY, SfPal.CYAN, SfPal.BLUE) else face(s, px, by, Jp.PULL_W, 26, SfPal.SLATE, SfPal.STEEL, SfPal.NAVY)
        s.text(font, pullLabel, px + 8, by + 6, if (pull) SfPal.BLACK else SfPal.STEEL)
        if (w.spins != spinsN) { spinsN = w.spins; spinsS = w.spins.toString() }
        s.text(font, spinsS, px + Jp.PULL_W - 8, by + 3, if (pull) SfPal.BLACK else if (w.spins > 0) SfPal.YELLOW else SfPal.STEEL, 2, 2)
        // Sa jauge : dix billes arrivées en bas, et un tirage de plus.
        val gw = Jp.PULL_W - 10
        s.rect(px + 4, by + 18, gw + 2, 5, SfPal.BLACK)
        s.rect(px + 5, by + 19, gw * w.gauge / Jp.GAUGE, 3, SfPal.YELLOW)
        if (w.gaugeBump > 0f && (clock * 12f).toInt() and 1 == 0) s.rect(px + 5, by + 19, gw, 3, SfPal.WHITE)
        for (k in 1 until Jp.GAUGE) s.rect(px + 5 + gw * k / Jp.GAUGE, by + 19, 1, 3, SfPal.BLACK)
        // Encaisser : il affiche ce qu'on toucherait maintenant.
        val bx = ox + Jp.BTN_X; val cash = w.canCash
        if (cash) face(s, bx, by, Jp.BTN_W, 26, if ((clock * 5f).toInt() and 1 == 0) SfPal.LIME else SfPal.of('g'), SfPal.WHITE, SfPal.GREEN)
        else face(s, bx, by, Jp.BTN_W, 26, SfPal.SLATE, SfPal.STEEL, SfPal.NAVY)
        if (cash) {
            // Ce qu'on toucherait : le tirage, plus les billes mises de côté.
            val due = w.potential + w.refund
            if (due != potN) { potN = due; potS = out.text(JpText.GAIN, due) }
            s.text(font, cashLabel, bx + Jp.BTN_W / 2, by + 4, SfPal.BLACK, 1)
            s.text(font, potS, bx + Jp.BTN_W / 2, by + 14, SfPal.BLACK, 1)
        } else s.text(font, cashLabel, bx + Jp.BTN_W / 2, by + 9, SfPal.STEEL, 1)
        // Le clou violet a doublé le prochain encaissement : une étiquette le rappelle.
        if (w.doubleNext) {
            val tw = font.width(font.prepare(timesTwo)) + 6
            s.rect(bx + Jp.BTN_W - tw, by - 7, tw, 11, SfPal.BLACK); s.rect(bx + Jp.BTN_W - tw + 1, by - 6, tw - 2, 9, SfPal.PURPLE)
            s.text(font, timesTwo, bx + Jp.BTN_W - tw + 3, by - 5, SfPal.WHITE)
        }
    }

    private fun hud(s: SfScreen, w: JpWorld, ox: Int, oy: Int, clock: Float) {
        s.blit(if (w.feverOn || w.stockBump > 0f) JpArt.ballGold else JpArt.ball, ox + 8, oy + 11)
        if (w.stock != stockN) { stockN = w.stock; stockS = w.stock.toString() }
        val low = w.stock <= 10 && !w.feverOn
        val color = if (w.stockBump > 0f) SfPal.LIME else if (low && (clock * 4f).toInt() and 1 == 0) SfPal.FLAME else SfPal.WHITE
        s.text(font, stockS, ox + 20, oy + 8 - if (w.stockBump > .12f) 1 else 0, color, 0, 2)
        if (w.score != scoreN) { scoreN = w.score; scoreS = w.score.toString() }
        // Le score, au milieu du bandeau : c'est lui le but de la partie.
        s.text(font, scoreS, ox + Jp.W / 2, oy + 8, SfPal.YELLOW, 1, 2)
        s.rect(ox + Jp.W - 19, oy + 9, 3, 11, SfPal.PALE); s.rect(ox + Jp.W - 13, oy + 9, 3, 11, SfPal.PALE)
    }

    private companion object {
        val RAINBOW = intArrayOf(SfPal.YELLOW, SfPal.ORANGE, SfPal.PINK, SfPal.CYAN, SfPal.LIME, SfPal.WHITE)
    }
}
