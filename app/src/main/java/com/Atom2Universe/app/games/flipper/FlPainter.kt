package com.Atom2Universe.app.games.flipper

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxLayer
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dessine une partie dans l'écran du jeu, décalée de ([ox], [oy]) quand l'écran est plus grand que la salle.
 *
 * Chaque monde a son fond peint une fois (briques de la Crypte, troncs et lianes du Sous-bois, eau et rais de lumière
 * des Abysses, pierres et lave de la Forge, nébuleuse du Cosmos), ses murs, son décor animé (bougies et feux follets,
 * lucioles et feuilles qui tombent, bulles, braises, étoiles qui scintillent), ses bumpers, ses roues, ses volets, ses
 * portails, ses cibles. Les ennemis sont les dessins animés de [art].
 */
class FlPainter(private val font: PxFont, private val art: FlSprites) {
    private var bg = IntArray(0)
    private var bgFor: FlTable? = null
    private var scoreN = -1; private var scoreS = ""
    private var bestN = -1; private var bestS = ""
    private var lastClock = 0f

    /** Les images à poser par-dessus, remplies par [draw] quand on lui demande un mouvement lisse. */
    val layers = Array(2 + Fl.MAX_BALLS * 2) { PxLayer(FlArt.ball) }
    var layerCount = 0; private set

    // Les ennemis abattus finissent leur animation de mort ; les points gagnés sautent là où on les a gagnés.
    private val deadKind = IntArray(DEAD_MAX); private val deadX = FloatArray(DEAD_MAX); private val deadY = FloatArray(DEAD_MAX)
    private val deadT = FloatArray(DEAD_MAX); private val deadDir = IntArray(DEAD_MAX); private val deadWorld = IntArray(DEAD_MAX)
    private var deadN = 0
    private val popX = FloatArray(POP_MAX); private val popY = FloatArray(POP_MAX); private val popT = FloatArray(POP_MAX)
    private val popS = arrayOfNulls<String>(POP_MAX); private val popBig = BooleanArray(POP_MAX)
    private var popN = 0
    private var candleAt = FloatArray(0)

    // ═══ Le fond : la salle, peinte une fois ══════════════════════════════════════════════════

    private fun build(tb: FlTable) {
        val th = tb.th
        val world = tb.world
        val look = LOOKS[world]
        val t = PxScreen(Fl.W, th)
        val field = PxPal.PINK
        t.clear(PxPal.BLACK)
        // Les murs d'abord, d'un trait plein : ils arrêtent le remplissage de la salle.
        for (sg in tb.segs) if (sg.kind != FlSeg.INNER) FlArt.capsule(t, sg.x0, sg.y0, sg.x1, sg.y1, max(sg.r, 1.5f), max(sg.r, 1.5f), PxPal.WHITE)
        flood(t, FlTable.CENTER.toInt(), th / 2, field)
        // Les lueurs : autour des bumpers, des roues, des portails, et des bougies du plein.
        val n = tb.bumpers.size + tb.spinners.size + tb.portals.size + 4
        val glowX = FloatArray(n); val glowY = FloatArray(n); val glowR = FloatArray(n)
        var g = 0
        for (p in tb.bumpers) { glowX[g] = p.x; glowY[g] = p.y - 4f; glowR[g] = 54f; g++ }
        for (p in tb.spinners) { glowX[g] = p.x; glowY[g] = p.y; glowR[g] = 44f; g++ }
        for (p in tb.portals) { glowX[g] = p.x; glowY[g] = p.y; glowR[g] = 40f; g++ }
        val candles = candles(tb)
        for (k in 0 until candles.size / 2) { glowX[g] = candles[k * 2]; glowY[g] = candles[k * 2 + 1] - 22f; glowR[g] = 30f; g++ }
        // Le Cosmos : la nébuleuse de Space Fight, peinte dans une image à part, puis reprise pixel par pixel.
        val sky = if (world == FlTable.COSMOS) art.nebula?.let { nb -> PxScreen(nb.w, th).also { nb.draw(it, 140) } } else null
        val ramp = look.ramp
        for (y in 0 until th) for (x in 0 until Fl.W) {
            val i = y * Fl.W + x
            var glow = 0f
            for (k in 0 until g) {
                val dx = x - glowX[k]; val dy = y - glowY[k]
                val q = 1f - (dx * dx + dy * dy) / (glowR[k] * glowR[k])
                if (q > glow) glow = q
            }
            // Une trame pour passer d'un ton à l'autre sans bandes.
            val dither = ((x and 3) * 4 + (y and 3)) * .0625f - .47f
            if (t.buf[i] != field) {
                // Le plein : de gros blocs presque noirs.
                val row = y / 10; val off = if (row and 1 == 0) 0 else 11
                val joint = y % 10 == 9 || (x + off) % 22 == 21
                t.buf[i] = if (joint) look.joint else if (glow + dither * .4f > .45f) look.pleinLit else look.plein
                continue
            }
            val f = y / th.toFloat()
            t.buf[i] = when (world) {
                FlTable.FOREST -> {
                    // Des troncs et des lianes qui ondulent, un feuillage plus clair en haut.
                    val wave = sin(x * .21f + sin(y * .045f) * 2.2f)
                    val cell = (((x / 3) * 73856093) xor ((y / 3) * 19349663)) ushr 9 and 3
                    var level = 1.3f + wave * .9f + cell * .22f + (1f - f) * .7f + glow * 2.6f + dither * .9f
                    if (f < .3f && sin(x * .33f) * sin(y * .41f) > .35f) level += .9f
                    ramp[level.toInt().coerceIn(0, ramp.size - 1)]
                }
                FlTable.ABYSS -> {
                    // De l'eau plus claire en haut, des reflets qui ondulent, des rais de lumière qui tombent de biais.
                    val caustic = sin(x * .09f + y * .05f + sin(y * .03f) * 3f) * sin(y * .11f - x * .04f)
                    var level = 3.4f - f * 2.6f + caustic * .8f + glow * 2f + dither * .9f
                    if ((x + y * .35f).mod(64f) < 10f) level += 1.1f * (1f - f)
                    ramp[level.toInt().coerceIn(0, ramp.size - 1)]
                }
                FlTable.FORGE -> {
                    // De grosses pierres, et entre elles des fentes de lave, plus vive vers le bas.
                    val row = y / 14; val off = if (row and 1 == 0) 0 else 9
                    val bx = (x + off) / 20
                    val jx = (x + off) % 20; val jy = y % 14
                    if (jy == 13 || jx == 19 || (jy == 12 && jx > 16)) {
                        val heat = f * 3.2f + dither * 1.2f + glow
                        LAVA[heat.toInt().coerceIn(0, LAVA.size - 1)]
                    } else {
                        val hash = (bx * 73856093) xor (row * 19349663)
                        var level = 1f + ((hash ushr 7) and 3) * .3f + f * .6f + glow * 2.6f + dither * .9f
                        if (jy == 0 || jx == 0) level += .7f
                        ramp[level.toInt().coerceIn(0, ramp.size - 1)]
                    }
                }
                FlTable.COSMOS -> sky?.buf?.get(y * sky.w + min(x, sky.w - 1))
                    ?: ramp[(1.2f + (1f - f) * 1.6f + glow * 2f + dither).toInt().coerceIn(0, ramp.size - 1)]
                else -> {
                    // La Crypte : des briques, plus sombres en haut, une ligne de lumière sur le haut de chaque brique.
                    val row = y / 8; val off = if (row and 1 == 0) 0 else 8
                    val bx = (x + off) / 16
                    val joint = y % 8 == 7 || (x + off) % 16 == 15
                    val hash = (bx * 73856093) xor (row * 19349663)
                    var level = .9f + ((hash ushr 7) and 3) * .25f + f * .9f + glow * 2.6f + dither * .9f
                    if (joint) level -= 1.6f else if (y % 8 == 0) level += .6f
                    ramp[level.toInt().coerceIn(0, ramp.size - 1)]
                }
            }
        }
        // Les niches des cibles : un creux sombre derrière chacune.
        for (tm in tb.tombs) {
            val x0 = if (tm.side == 0) FlTable.LEFT.toInt() + 1 else tm.x.toInt()
            val x1 = if (tm.side == 0) tm.x.toInt() else (Fl.W - FlTable.LEFT).toInt() - 1
            t.rect(x0, tm.y0.toInt() - 2, x1 - x0, (tm.y1 - tm.y0).toInt() + 4, look.niche)
        }
        for (sg in tb.segs) {
            if (sg.kind == FlSeg.INNER || sg.kind == FlSeg.TOMB) continue
            val stone = sg.kind == FlSeg.WALL
            val body = if (stone) look.wallBody else look.slopeBody
            val light = if (stone) look.wallLight else look.slopeLight
            val r = max(sg.r, 1.5f)
            FlArt.capsule(t, sg.x0, sg.y0, sg.x1, sg.y1, r + 1f, r + 1f, PxPal.BLACK)
            FlArt.capsule(t, sg.x0, sg.y0, sg.x1, sg.y1, r, r, body)
            FlArt.capsule(t, sg.x0 - .5f, sg.y0 - .5f, sg.x1 - .5f, sg.y1 - .5f, r - 1f, r - 1f, light)
        }
        bg = t.buf.copyOf(Fl.W * th)
        bgFor = tb
    }

    /** Les bougies du plein, sous les pentes de la Crypte : (x, pied) à la suite. */
    private fun candles(tb: FlTable): FloatArray {
        if (tb.bumpers.isEmpty() || tb.world != FlTable.CRYPT) return FloatArray(0)
        val k = (tb.slopeEndY - tb.slopeTop) / (tb.slopeEndX - FlTable.LEFT)
        val out = FloatArray(8)
        for ((n, x) in floatArrayOf(28f, 60f).withIndex()) {
            val foot = tb.slopeTop + (x - FlTable.LEFT) * k + 40f
            out[n * 4] = x; out[n * 4 + 1] = foot; out[n * 4 + 2] = Fl.W - x; out[n * 4 + 3] = foot
        }
        return out
    }

    private fun flood(t: PxScreen, x0: Int, y0: Int, c: Int) {
        val from = t.buf[y0 * t.w + x0]
        if (from == c) return
        val stack = IntArray(t.w * t.h)
        var n = 0
        stack[n++] = y0 * t.w + x0; t.buf[y0 * t.w + x0] = c
        while (n > 0) {
            val i = stack[--n]; val x = i % t.w; val y = i / t.w
            if (x > 0 && t.buf[i - 1] == from) { t.buf[i - 1] = c; stack[n++] = i - 1 }
            if (x < t.w - 1 && t.buf[i + 1] == from) { t.buf[i + 1] = c; stack[n++] = i + 1 }
            if (y > 0 && t.buf[i - t.w] == from) { t.buf[i - t.w] = c; stack[n++] = i - t.w }
            if (y < t.h - 1 && t.buf[i + t.w] == from) { t.buf[i + t.w] = c; stack[n++] = i + t.w }
        }
    }

    // ═══ Les effets ═══════════════════════════════════════════════════════════════════════════

    /** La rampe d'effets qui va avec une couleur d'étincelles du jeu (voir le dessin des étincelles). */
    private fun ramp(code: Int): IntArray = when (code) {
        0 -> PxVfx.GOLD; 1 -> PxRamps.ROSE; 3 -> PxRamps.ICE; 4 -> PxRamps.JADE; 5 -> PxRamps.ARCANE
        6 -> PxRamps.TAN; 7 -> PxRamps.TEAL; else -> PxVfx.HOT
    }

    private fun pop(x: Float, y: Float, points: Int, big: Boolean = false) {
        if (points <= 0) return
        if (popN == POP_MAX) { System.arraycopy(popX, 1, popX, 0, POP_MAX - 1); System.arraycopy(popY, 1, popY, 0, POP_MAX - 1)
            System.arraycopy(popT, 1, popT, 0, POP_MAX - 1); System.arraycopy(popS, 1, popS, 0, POP_MAX - 1)
            System.arraycopy(popBig, 1, popBig, 0, POP_MAX - 1); popN-- }
        popX[popN] = x; popY[popN] = y; popT[popN] = 0f; popS[popN] = points.toString(); popBig[popN] = big; popN++
    }

    private fun die(world: Int, kind: Int, x: Float, y: Float) {
        if (deadN == DEAD_MAX || art.mobs[world][kind].death == null) return
        deadKind[deadN] = kind; deadWorld[deadN] = world; deadX[deadN] = x; deadY[deadN] = y; deadT[deadN] = 0f
        deadDir[deadN] = if (x < FlTable.CENTER - 1f) 1 else 0
        deadN++
    }

    /**
     * Traduit les événements d'effets de la partie en effets dessinés en code : un coup qui blesse fait un éclat, un
     * ennemi abattu joue sa mort et laisse un effet à la façon de son monde (os, spores, bulles, braises, éclats), le
     * boss part en nova et en explosions, un bumper touché crépite, chargé il foudroie, une cible tombe et la salve file
     * vers ses cibles, roues, volets et portails ont leur éclat, chaque sort qui frappe a son effet, un bonus rattrapé
     * aussi, une vague finie tire deux feux d'artifice, une bille perdue part en fumée ; les points gagnés sautent.
     */
    private fun effects(w: FlWorld) {
        val v = w.vfx
        val world = w.table.world
        val look = LOOKS[world]
        for (k in 0 until w.fxCount) {
            val x = w.fxX[k]; val y = w.fxY[k]; val n = w.fxN[k]; val r = w.fxS[k]
            val x2 = w.fxX2[k]; val y2 = w.fxY2[k]
            when (w.fxKind[k]) {
                FlWorld.FX_HIT -> v.impact(x, y, PxVfx.GOLD, .8f, dir = 0)
                FlWorld.FX_KILL -> {
                    die(world, n, x, y)
                    pop(x, y - r - 4f, FlFoe.PTS[n])
                    when {
                        n == FlFoe.CARRIER -> v.twinkle(x, y, PxVfx.GOLD, 1f)
                        n == FlFoe.ORB -> v.blast(x, y, PxVfx.HOT, .8f)
                        world == FlTable.FOREST -> v.puff(x, y, PxRamps.JADE, .8f)
                        world == FlTable.ABYSS -> v.bubbles(x, y, PxRamps.ICE, size = .8f, count = 6)
                        world == FlTable.FORGE -> v.blast(x, y, PxVfx.HOT, .6f)
                        world == FlTable.COSMOS -> v.blast(x, y, PxVfx.ZAP, .7f)
                        n == FlFoe.SMALL || n == FlFoe.GUARD -> v.bones(x, y, PxVfx.BONE, .8f)
                        n == FlFoe.BIG || n == FlFoe.DIGGER -> v.puff(x, y, PxRamps.TAN, .9f)
                        n == FlFoe.FREEZER -> v.impact(x, y, PxRamps.ICE, 1.2f, dir = 0)
                        n == FlFoe.HEALER -> v.twinkle(x, y, PxRamps.ROSE, .9f)
                        else -> v.splatter(x, y, PxVfx.BLOOD, .7f)
                    }
                }
                FlWorld.FX_BOSS -> {
                    die(world, FlFoe.BOSS, x, y)
                    pop(x, y - r - 10f, FlFoe.PTS[FlFoe.BOSS], big = true)
                    v.nova(x, y, look.zap, r / 9f)
                    for (j in 0 until 3) v.blast(x + (j - 1) * r * .6f, y + (j % 2) * 8f, PxVfx.HOT, r / 14f, delay = .15f + j * .18f)
                    if (world == FlTable.CRYPT) v.skulls(x, y - 10f, PxVfx.BONE, 1.2f, 5, delay = .3f)
                    else v.firework(x, y - 20f, look.bump, 1.1f, delay = .3f)
                }
                FlWorld.FX_GUARD -> v.impact(x, y, if (n == 1) PxRamps.ARCANE else PxRamps.ICE, .9f, dir = 0)
                FlWorld.FX_CANCEL -> v.crit(x, y, PxVfx.GOLD, (r + 4f) / 14f, dir = 0, rays = false)
                FlWorld.FX_HEAL -> v.heal(x, y, PxRamps.JADE, r * 2.2f, r * 2.4f)
                FlWorld.FX_CURSE -> when (n) {
                    FlWorld.FREEZE -> v.impact(x, y, PxRamps.ICE, 1.6f, dir = 0)
                    FlWorld.SHRINK -> v.sigil(x, y, PxRamps.TEAL, .6f)
                    FlWorld.WIDEN -> v.puff(x, y, PxRamps.STEEL, .8f)
                    else -> v.puff(x, y, PxRamps.TAN, 1f)
                }
                FlWorld.FX_BREAK -> v.impact(x, y, ramp(n), .9f, dir = 0)
                FlWorld.FX_CATCH -> when (n) {
                    FlWorld.MULTI -> v.twinkle(x, y, PxVfx.GOLD, 1f)
                    FlWorld.FIRE -> v.blast(x, y, PxVfx.HOT, .9f)
                    else -> v.sigil(x, y, PxRamps.JADE, .8f)
                }
                FlWorld.FX_WAVE -> { v.firework(x - 70f, y, PxVfx.GOLD); v.firework(x + 70f, y + 20f, look.bump, delay = .3f) }
                FlWorld.FX_LOST -> v.puff(x, y, PxRamps.STEEL, .6f)
                FlWorld.FX_ARMOR -> { v.impact(x, y, PxRamps.ARCANE, r / 7f, dir = 0); v.sigil(x, y, PxVfx.VOID, r / 18f) }
                FlWorld.FX_BUMP -> {
                    if (world == FlTable.ABYSS) v.bubbles(x, y, PxRamps.ICE, size = .6f, count = 4)
                    else if (world == FlTable.FOREST) v.puff(x, y - 6f, PxRamps.JADE, .5f)
                    v.impact(x, y, look.bump, .6f, dir = 0)
                    if (n >= FlTable.CHARGE) v.twinkle(x, y - 8f, look.zap, .7f)
                }
                FlWorld.FX_ZAP -> {
                    v.bolt(x, y, x2, y2, look.zap, 1.1f)
                    v.impact(x2, y2, look.bump, (r + 6f) / 12f, dir = 0, delay = .08f)
                }
                FlWorld.FX_TOMB -> {
                    v.puff(x, y + 6f, if (world == FlTable.FORGE) PxVfx.HOT else PxRamps.SLATE, .8f)
                    if (world == FlTable.CRYPT) v.bones(x + if (n == 0) 6f else -6f, y, PxVfx.BONE, .5f)
                    else v.twinkle(x + if (n == 0) 6f else -6f, y, look.bump, .5f)
                }
                FlWorld.FX_SALVO -> {
                    val ramp = if (world == FlTable.CRYPT) PxVfx.BONE else look.bump
                    if (n < 0) v.twinkle(x + if (x < FlTable.CENTER) 14f else -14f, y, ramp, .7f)
                    else {
                        v.wave(x, y, x2, y2, ramp, .9f)
                        if (world == FlTable.CRYPT) v.skulls(x2, y2, PxVfx.BONE, .7f, 2, delay = .2f)
                        else v.impact(x2, y2, ramp, 1f, dir = 0, delay = .2f)
                    }
                }
                FlWorld.FX_RISE -> v.twinkle(x, y - 10f, look.bump, .6f)
                FlWorld.FX_POINTS -> pop(x, y, n, big = true)
                FlWorld.FX_SPIN -> v.impact(x, y, if (world == FlTable.FORGE) PxVfx.HOT else PxRamps.ICE, .5f, dir = 0)
                FlWorld.FX_GEAR -> v.impact(x, y, PxVfx.HOT, r / 10f, dir = 0)
                FlWorld.FX_FACET -> v.twinkle(x, y, look.bump, .6f)
                FlWorld.FX_PORTAL -> { v.spiral(x, y, PxRamps.ARCANE, .5f, arms = 3); v.spiral(x2, y2, PxRamps.TEAL, .5f, arms = 3, turn = -1) }
                FlWorld.FX_WARP -> v.spiral(x, y, look.zap, .6f, arms = 4)
            }
        }
        w.fxCount = 0
    }

    // ═══ Une image ════════════════════════════════════════════════════════════════════════════

    /**
     * [blend] : où l'on en est entre le pas de jeu précédent (0) et le dernier (1). [smooth] : la bille
     * et les batteurs ne sont pas dessinés ici mais rendus dans [layers], pour être posés par-dessus
     * à la finesse de l'écran.
     */
    fun draw(s: PxScreen, w: FlWorld, ox: Int, oy: Int, clock: Float, blend: Float = 1f, smooth: Boolean = false) {
        val tb = w.table
        val world = tb.world
        val look = LOOKS[world]
        if (bgFor !== tb) { build(tb); candleAt = candles(tb) }
        val dt = (clock - lastClock).coerceIn(0f, .1f); lastClock = clock
        val th = tb.th
        val top = oy + Fl.HUD
        val fx = ox.toFloat(); val fy = top.toFloat()
        for (y in 0 until th) {
            val yy = top + y
            if (yy < 0 || yy >= s.h) continue
            val x0 = max(0, -ox); val x1 = min(Fl.W, s.w - ox)
            if (x0 < x1) System.arraycopy(bg, y * Fl.W + x0, s.buf, yy * s.w + ox + x0, x1 - x0)
        }
        val blink = (clock * 8f).toInt() and 1 == 0
        val fast = (clock * 16f).toInt() and 1 == 0
        if (tb.bumpers.isNotEmpty()) ambient(s, tb, fx, fy, clock)
        // La ligne à défendre : des tirets, qui rougissent quand un ennemi s'en approche ou la touche.
        var low = 0f
        for (i in w.foes.indices) { val f = w.foes[i]; if (f.y + f.r > low) low = f.y + f.r }
        val alarm = w.hurtT > 0f || (low > tb.line - 46f && w.bornT <= 0f)
        val dash = if (alarm && blink) PxPal.RED else if (alarm) PxPal.MAROON else look.wallBody
        val ly = (fy + tb.line).toInt()
        var dx = 12
        while (dx < Fl.W - 14) { s.rect(ox + dx, ly, 5, 2, dash); dx += 11 }
        // Une trappe ouverte dans une pente : un trou noir aux bords rouges.
        for (side in 0..1) if (w.hole[side] > 0f && (w.hole[side] > 1f || fast)) {
            val hs = tb.holes[side]
            FlArt.capsule(s, fx + hs.x0, fy + hs.y0, fx + hs.x1, fy + hs.y1, 3.5f, 3.5f, PxPal.BLACK)
            FlArt.capsule(s, fx + hs.x0, fy + hs.y0 + 5f, fx + hs.x1, fy + hs.y1 + 5f, 3f, 3f, PxPal.BLACK)
            s.rect((fx + hs.x0).toInt() - 1, (fy + hs.y0).toInt() - 2, 3, 4, if (blink) PxPal.RED else PxPal.FLAME)
            s.rect((fx + hs.x1).toInt() - 1, (fy + hs.y1).toInt() - 2, 3, 4, if (blink) PxPal.RED else PxPal.FLAME)
        }
        // La barrière du milieu.
        if (w.wallT > 0f && (w.wallT > 2f || fast)) {
            val x0 = (fx + tb.slopeEndX).toInt() + 3; val x1 = (fx + Fl.W - tb.slopeEndX).toInt() - 3
            val wy = (fy + w.wallY).toInt()
            s.rect(x0, wy, x1 - x0, 4, PxPal.BLACK)
            s.rect(x0 + 1, wy + 1, x1 - x0 - 2, 2, if (w.wallHitT > 0f) PxPal.WHITE else PxPal.LIME)
            var bx = x0 + 3 + ((clock * 24f).toInt() % 8)
            while (bx < x1 - 3) { s.rect(bx, wy + 1, 2, 1, PxPal.WHITE); bx += 8 }
        }
        for (k in tb.tombs.indices) drawTarget(s, tb.tombs[k], k, world, fx, fy, clock)
        for (p in tb.portals) drawPortal(s, p, fx + p.x, fy + p.y, clock)
        for (p in tb.spinners) drawSpinner(s, p, fx + p.x, fy + p.y, world)
        for (p in tb.facets) drawFacet(s, p, fx, fy, world, clock)
        for (p in tb.bumpers) drawBumper(s, p, fx + p.x, fy + p.y, world, clock)
        // Les ennemis abattus finissent de mourir, sous les vivants.
        var i = 0
        while (i < deadN) {
            val mob = art.mobs[deadWorld[i]][deadKind[i]]
            val look2 = mob.death!![deadDir[i]]
            val life = look2.frames / (mob.fps * 1.4f)
            deadT[i] += dt
            if (deadT[i] >= life) {
                deadN--
                deadKind[i] = deadKind[deadN]; deadWorld[i] = deadWorld[deadN]; deadX[i] = deadX[deadN]; deadY[i] = deadY[deadN]
                deadT[i] = deadT[deadN]; deadDir[i] = deadDir[deadN]
                continue
            }
            look2.put(s, look2.anim.once(deadT[i] / life), fx + deadX[i], fy + deadY[i])
            i++
        }
        val mobs = art.mobs[world]
        for (k in w.foes.indices) {
            val f = w.foes[k]
            if (f.hp <= 0) continue
            // Une vague qui arrive clignote : elle n'est pas encore là.
            if (w.bornT > 0f && !fast) continue
            val x = fx + f.x; val y = fy + f.y
            // Le soigneur vient de soigner : un trait vert le relie un instant à son patient.
            if (f.kind == FlFoe.HEALER && f.pulse > 0f) {
                s.line(x.toInt(), y.toInt(), (fx + f.tx).toInt(), (fy + f.ty).toInt(), if (fast) PxPal.LIME else PxPal.WHITE)
            }
            if (f.charge > 0f) {
                // Le sort se charge : un anneau se resserre sur le lanceur.
                val q = f.charge / FlFoe.CHARGE
                s.ring(x, y, f.r + 3f + 16f * q, if (q < .3f) PxPal.WHITE else FlArt.SPELL_COLOR[f.spell], dotted = !fast)
            }
            if (f.pulse > 0f) s.ring(x, y, f.r + 2f + (.5f - f.pulse) * 30f, if (f.kind == FlFoe.GUARD || f.shield) PxPal.CYAN else PxPal.LIME)
            val mob = mobs[f.kind]
            // Le boss blindé : deux cercles violets tournent autour de lui tant que ses orbes vivent (le cuirassé du
            // Cosmos a son propre bouclier).
            if (f.kind == FlFoe.BOSS && w.orbs > 0 && mob.shield == null) {
                s.ring(x, y, f.r + 4f, if (fast) PxPal.PURPLE else PxPal.VIOLET, dotted = true)
                s.ring(x, y, f.r + 7f, PxPal.PURPLE, dotted = !fast)
            }
            val dir = if (f.kind == FlFoe.BOSS || f.col == 3) 0 else if (f.col < 3) 1 else 0
            val cast = mob.cast
            val flash = if (f.hitT > 0f) PxPal.WHITE else 0
            val phase = clock + f.col * .13f + f.row * .29f
            mob.overlay?.let { o -> val l = o[dir]; l.put(s, l.anim.at(phase, 14f), x, y) }
            if (f.charge > 0f && cast != null) {
                val l = cast[dir]
                l.put(s, l.anim.once(1f - f.charge / FlFoe.CHARGE), x, y, flash)
            } else {
                val l = mob.idle[dir]
                l.put(s, l.anim.at(phase, mob.fps), x, y, flash)
            }
            if (f.kind == FlFoe.BOSS && w.orbs > 0) mob.shield?.let { o -> val l = o[dir]; l.put(s, l.anim.at(clock, 12f), x, y) }
            // Le porteur montre ce qu'il lâchera : une bulle qui flotte au-dessus de lui.
            if (f.kind == FlFoe.CARRIER) s.blitC(FlArt.drops[f.bonus][if (blink) 0 else 1], x, y - f.r - 9f + (if ((clock * 3f).toInt() and 1 == 0) 0f else 1f))
            // Une bulle protectrice.
            if (f.shield) { s.ring(x, y, f.r + 4f, PxPal.CYAN); s.ring(x, y, f.r + 5f, PxPal.SKY, dotted = true); s.px((x - f.r * .6f).toInt(), (y - f.r * .9f).toInt(), PxPal.WHITE) }
            // Sa vie se lit sur lui : une pastille par coup qu'il peut encore prendre. Celles du boss sont au-dessus
            // de sa tête, ternes tant qu'il est blindé.
            if (f.maxHp > 1) {
                if (f.kind == FlFoe.BOSS) pips(s, x, y - 40f, f.maxHp, f.hp, if (w.orbs > 0) PxPal.GREY else PxPal.YELLOW)
                else pips(s, x, y + f.r - 2f, f.maxHp, f.hp, if (f.pulse > 0f && f.kind != FlFoe.GUARD && fast) PxPal.LIME else PxPal.YELLOW)
            }
        }
        for (k in w.bolts.indices) {
            val q = w.bolts[k]
            val trail = FlArt.SPELL_COLOR[q.spell]
            s.rect((fx + q.x - q.vx * .05f).toInt() - 1, (fy + q.y - q.vy * .05f).toInt() - 1, 2, 2, trail)
            s.rect((fx + q.x - q.vx * .09f).toInt(), (fy + q.y - q.vy * .09f).toInt(), 1, 1, trail)
            s.blitC(FlArt.bolts[q.spell], fx + q.x, fy + q.y)
        }
        for (k in w.drops.indices) { val q = w.drops[k]; s.blitC(FlArt.drops[q.bonus][if (blink) 0 else 1], fx + q.x, fy + q.y) }
        for (k in w.sparks.indices) {
            val p = w.sparks[k]
            val young = p.life > .2f
            val c = when (p.color) {
                0 -> if (young) PxPal.YELLOW else PxPal.ORANGE
                1 -> if (young) PxPal.WHITE else PxPal.PINK
                3 -> if (young) PxPal.WHITE else PxPal.CYAN
                4 -> if (young) PxPal.of('g') else PxPal.LIME
                5 -> if (young) PxPal.PINK else PxPal.PURPLE
                6 -> if (young) PxPal.of('s') else PxPal.of('q')
                7 -> if (young) PxPal.AQUA else PxPal.TEAL
                else -> if (young) PxPal.CREAM else PxPal.FLAME
            }
            s.rect((fx + p.x).toInt(), (fy + p.y).toInt(), 2, 2, c)
        }
        effects(w)
        w.vfx.draw(s, ox, top)
        // Les points qui sautent puis s'effacent.
        i = 0
        while (i < popN) {
            popT[i] += dt
            if (popT[i] >= POP_LIFE) {
                popN--
                popX[i] = popX[popN]; popY[i] = popY[popN]; popT[i] = popT[popN]; popS[i] = popS[popN]; popBig[i] = popBig[popN]
                continue
            }
            val q = popT[i] / POP_LIFE
            // Il bondit, retombe un peu, puis clignote avant de disparaître.
            val rise = if (q < .25f) q / .25f * 12f else 12f - (q - .25f) * 4f
            if (q < .8f || fast) {
                val scale = if (popBig[i]) 2 else 1
                s.text(font, popS[i]!!, (fx + popX[i]).toInt(), (fy + popY[i] - rise).toInt(), if (popBig[i]) PxPal.YELLOW else PxPal.CREAM, 1, scale, PxPal.BLACK)
            }
            i++
        }
        layerCount = 0
        val fire = w.fireT > 0f && (w.fireT > 1.5f || fast)
        // La traînée de chaque bille, sous la bille.
        for (k in w.balls.indices) {
            val b = w.balls[k]
            if (b.vx * b.vx + b.vy * b.vy < 220f * 220f) continue
            for (j in 1 until b.trailN) {
                val at = (b.trailAt - j + FlBall.TRAIL) % FlBall.TRAIL
                val rr = 5f - j * .8f
                if (rr < 1f) break
                val c = if (fire) (if (j < 3) PxPal.YELLOW else PxPal.FLAME) else look.trail[min(2, (j - 1) / 2)]
                s.disc(fx + b.trailX[at], fy + b.trailY[at], rr, c)
            }
        }
        for (k in 0..1) {
            val a = w.prevAngle[k] + (w.angle[k] - w.prevAngle[k]) * blend
            val px = fx + w.pivX(k); val py = fy + w.pivY(k)
            val len = w.len[k]
            // Gelé, le batteur est bleu ; il clignote juste avant de se libérer.
            val ice = w.frozen[k] > 0f && (w.frozen[k] > .5f || fast)
            if (smooth) layer(FlArt.flipper(k, len, ice, world), px, py, a, FlArt.FLIP_PX + .5f, FlArt.FLIP_PY + .5f)
            else {
                val tx = px + cos(a) * len; val ty = py + sin(a) * len
                FlArt.capsule(s, px, py, tx, ty, Fl.FLIP_RB + 1f, Fl.FLIP_RT + 1f, PxPal.BLACK)
                FlArt.capsule(s, px, py, tx, ty, Fl.FLIP_RB, Fl.FLIP_RT, if (ice) PxPal.SKY else FlArt.FLIP_BODY[world])
                FlArt.capsule(s, px, py - 1f, tx, ty - 1f, Fl.FLIP_RB - 3f, Fl.FLIP_RT - 2.5f, if (ice) PxPal.WHITE else FlArt.FLIP_TOP[world])
                s.disc(px, py, 2f, PxPal.WHITE)
            }
        }
        for (k in w.balls.indices) {
            val b = w.balls[k]
            val x = fx + b.px + (b.x - b.px) * blend; val y = fy + b.py + (b.y - b.py) * blend
            if (smooth) {
                val half = FlArt.BALL / 2f
                if (fire) layer(FlArt.fireBall, x, y, 0f, half, half)
                else {
                    layer(FlArt.ballBody, x, y, b.proll + (b.roll - b.proll) * blend, half, half)
                    layer(FlArt.ballGloss, x, y, 0f, half, half)
                }
            } else s.blitC(if (fire) FlArt.fireBall else FlArt.ball, x, y)
        }
        hud(s, w, ox, oy, blink)
    }

    // ═══ Le décor qui bouge ═══════════════════════════════════════════════════════════════════

    /**
     * Ce qui vit dans la salle sans compter pour la bille : les bougies et les feux follets de la Crypte, les lucioles
     * et les feuilles du Sous-bois, les bulles des Abysses, les braises de la Forge, les étoiles du Cosmos.
     */
    private fun ambient(s: PxScreen, tb: FlTable, fx: Float, fy: Float, clock: Float) {
        val line = tb.line
        when (tb.world) {
            FlTable.FOREST -> {
                for (k in 0 until 7) {
                    // Les lucioles : elles errent et s'allument par moments.
                    val x = fx + 40f + k * 46f + sin(clock * .7f + k * 1.9f) * 18f
                    val y = fy + line * (.25f + (k % 3) * .22f) + cos(clock * .5f + k * 1.3f) * 22f
                    val on = sin(clock * 2.2f + k * 2.7f)
                    if (on > .2f) {
                        s.px(x.toInt(), y.toInt(), if (on > .7f) PxPal.WHITE else PxPal.LIME)
                        if (on > .6f) s.ring(x, y, 2.5f, PxPal.GREEN, dotted = true)
                    }
                }
                for (k in 0 until 5) {
                    // Les feuilles qui tombent en se balançant.
                    val q = (clock * .06f + k * .23f) % 1f
                    val x = fx + 30f + ((k * 131) % 300) + sin(clock * 1.3f + k) * 14f
                    val y = fy + 20f + q * (line - 20f)
                    val c = if (k and 1 == 0) 0xFF6A8A30.toInt() else 0xFFA07A30.toInt()
                    s.rect(x.toInt(), y.toInt(), 2, 1, c); s.px(x.toInt() + if (sin(clock * 3f + k) > 0f) 2 else -1, y.toInt() + 1, c)
                }
            }
            FlTable.ABYSS -> for (k in 0 until 12) {
                // Des bulles qui montent en dansant.
                val span = line - 30f
                val q = (clock * (.05f + (k % 3) * .015f) + k * .173f) % 1f
                val x = fx + 20f + ((k * 97) % 320) + sin(clock * 2f + k) * 4f
                val y = fy + line - q * span
                val r = 1f + (k % 3) * .7f
                s.ring(x, y, r, if (k and 1 == 0) PxPal.AQUA else PxPal.SKY)
                s.px((x - r * .5f).toInt(), (y - r * .5f).toInt(), PxPal.WHITE)
            }
            FlTable.FORGE -> for (k in 0 until 14) {
                // Des braises qui montent de la lave et s'éteignent en montant.
                val q = (clock * (.09f + (k % 4) * .02f) + k * .137f) % 1f
                val x = fx + 14f + ((k * 113) % 332) + sin(clock * 3f + k * 1.7f) * 6f
                val y = fy + tb.th - 20f - q * tb.th * .85f
                val c = if (q < .3f) PxPal.YELLOW else if (q < .6f) PxPal.ORANGE else if (q < .85f) PxPal.FLAME else PxPal.MAROON
                s.px(x.toInt(), y.toInt(), c)
                if (q < .4f) s.px(x.toInt(), y.toInt() + 1, PxPal.FLAME)
            }
            FlTable.COSMOS -> for (k in 0 until 22) {
                // Des étoiles qui scintillent, chacune à son rythme.
                val x = fx + 8f + ((k * 157 + 31) % 344); val y = fy + 10f + ((k * 89 + 17) % (line - 20f).toInt())
                val on = sin(clock * (1.5f + (k % 5) * .4f) + k * 2.1f)
                if (on < .3f) continue
                val c = if (on > .85f) PxPal.WHITE else PxPal.PALE
                s.px(x.toInt(), y.toInt(), c)
                if (on > .85f) { s.px(x.toInt() - 1, y.toInt(), PxPal.SKY); s.px(x.toInt() + 1, y.toInt(), PxPal.SKY); s.px(x.toInt(), y.toInt() - 1, PxPal.SKY); s.px(x.toInt(), y.toInt() + 1, PxPal.SKY) }
            }
            else -> {
                for (k in 0 until candleAt.size / 2) {
                    art.candle.put(s, art.candle.at(clock + k * .37f, 9f), (fx + candleAt[k * 2]).toInt(), (fy + candleAt[k * 2 + 1]).toInt())
                }
                for (k in 0 until 4) {
                    val bx = SOUL_X[k] + sin(clock * .45f + k * 1.7f) * 12f
                    val by = line * SOUL_Y[k] + cos(clock * .31f + k * 2.3f) * 16f
                    PxVfx.soul(s, (fx + bx).toInt(), (fy + by).toInt(), clock, k * 7, if (k and 1 == 0) PxRamps.ARCANE else PxRamps.TEAL, .9f)
                }
            }
        }
    }

    // ═══ Les éléments de la salle ═════════════════════════════════════════════════════════════

    /**
     * Un bumper : une lanterne (Crypte) ou un brasero (Forge) avec sa flamme, un champignon (Sous-bois), une bulle
     * avec sa perle (Abysses), une planète à anneau (Cosmos). Trois crans sur son ventre s'allument à chaque coup ;
     * prêt à tirer, il s'échauffe.
     */
    private fun drawBumper(s: PxScreen, p: FlBumper, x: Float, y: Float, world: Int, clock: Float) {
        val hit = p.hitT > 0f
        val sink = if (hit) 1f else 0f
        val hot = p.charge >= FlTable.CHARGE - 1
        if (p.fireT > 0f) s.ring(x, y - 2f, p.r + 4f + (.3f - p.fireT) * 40f, LOOKS[world].ring, dotted = true)
        when (world) {
            FlTable.FOREST -> {
                if (hot) s.ring(x, y, p.r + 3f, PxPal.LIME, dotted = (clock * 8f).toInt() and 1 == 0)
                val m = art.mushroom
                m.put(s, m.at(clock + p.x * .01f, 6f), x.roundToInt(), (y + p.r + 3f + sink).roundToInt(), if (hit) PxPal.WHITE else 0)
                if (p.hitT > 0f) { val g = art.gas; g.put(s, g.once(1f - p.hitT / .12f), x.roundToInt(), (y + p.r + 3f).roundToInt()) }
            }
            FlTable.ABYSS -> {
                val wob = sin(clock * 3f + p.x) * .6f
                PxVfx.bubble(s, x, y + sink, p.r + wob, PxVfx.CIRCLE, 0f, if (hit) PxPal.WHITE else PxPal.AQUA,
                    if (hot) 0xFF2A6A8A.toInt() else 0xFF184A6A.toInt(), PxPal.WHITE)
                s.disc(x + 1f, y + 2f + sink, 3f, 0xFFE8E0F0.toInt()); s.px(x.toInt(), (y + 1f + sink).toInt(), PxPal.WHITE)
            }
            FlTable.COSMOS -> {
                // La planète : un globe ombré, des bandes, un anneau penché devant et derrière.
                s.ellipse(x, y + sink, p.r + 7f, 3.5f, 0xFFB89A6A.toInt(), dotted = true)
                s.disc(x, y + sink, p.r + 1f, PxPal.BLACK)
                s.disc(x, y + sink, p.r, if (hit) PxPal.WHITE else 0xFF3A6A9A.toInt())
                s.disc(x - 2f, y - 2f + sink, p.r - 3f, if (hit) PxPal.WHITE else 0xFF5A8ABA.toInt())
                for (b in -1..1) s.rect((x - p.r + 3).toInt(), (y + b * 4 + sink).toInt(), (p.r * 2 - 6).toInt(), 1, 0xFF2A4A70.toInt())
                s.px((x - 5f).toInt(), (y - 6f + sink).toInt(), PxPal.WHITE)
                val rx = p.r + 7f
                for (k in 0..20) {
                    val a = k / 20f * 3.1416f
                    s.px((x + cos(a) * rx).toInt(), (y + sin(a) * 3.5f + sink).toInt(), if (hot) PxPal.YELLOW else 0xFFE0C890.toInt())
                }
            }
            else -> {
                // La lanterne de la Crypte, le brasero de la Forge : un bol de fer rond, sa flamme au-dessus.
                val forge = world == FlTable.FORGE
                s.disc(x, y + sink, p.r + 1f, PxPal.BLACK)
                s.disc(x, y + sink, p.r, if (hit) PxPal.WHITE else if (forge) 0xFF3A2A20.toInt() else IRON)
                s.disc(x, y + sink - 1f, p.r - 2.5f, if (hit) PxPal.PINK else if (forge) 0xFF6A4A30.toInt() else IRON_LIGHT)
                s.disc(x, y + sink - 2f, p.r - 4f, if (forge) 0xFF8A2A10.toInt() else EMBER)
                val flame = if (forge) (if (hot) art.forgeHot else art.forgeFlame) else (if (hot) art.flameHot else art.flame)
                flame.put(s, flame.at(clock + p.x * .01f, if (hot) 14f else 10f), x.roundToInt(), (y + sink + 1f).roundToInt())
            }
        }
        // Les trois crans, sur le bas.
        for (k in 0 until FlTable.CHARGE) {
            val a = (150f - k * 60f) * DEG
            val px = (x + cos(a) * (p.r - 1.5f)).roundToInt(); val py = (y + sink + sin(a) * (p.r - 1.5f)).roundToInt() + if (world == FlTable.FOREST) 4 else 0
            val on = k < p.charge
            s.rect(px - 1, py - 1, 3, 3, PxPal.BLACK)
            s.px(px, py, if (on) PxPal.YELLOW else PxPal.SLATE)
            if (on) { s.px(px - 1, py, PxPal.ORANGE); s.px(px + 1, py, PxPal.ORANGE); s.px(px, py - 1, PxPal.WHITE) }
        }
    }

    /** Une roue : la roue à aubes des Abysses (six pales), l'engrenage de la Forge (dix dents). */
    private fun drawSpinner(s: PxScreen, p: FlSpinner, x: Float, y: Float, world: Int) {
        val forge = world == FlTable.FORGE
        val teeth = if (forge) 10 else 6
        val rim = if (p.hitT > 0f) PxPal.WHITE else if (forge) 0xFFB08A3A.toInt() else 0xFF7A5A3A.toInt()
        for (k in 0 until teeth) {
            val a = p.angle + k * 6.2832f / teeth
            val ca = cos(a); val sa = sin(a)
            if (forge) {
                FlArt.capsule(s, x + ca * (p.r - 2f), y + sa * (p.r - 2f), x + ca * (p.r + 2f), y + sa * (p.r + 2f), 2.6f, 2.2f, PxPal.BLACK)
                FlArt.capsule(s, x + ca * (p.r - 2f), y + sa * (p.r - 2f), x + ca * (p.r + 1.5f), y + sa * (p.r + 1.5f), 1.8f, 1.4f, rim)
            } else {
                FlArt.capsule(s, x, y, x + ca * (p.r + 1f), y + sa * (p.r + 1f), 2.4f, 2.4f, PxPal.BLACK)
                FlArt.capsule(s, x, y, x + ca * p.r, y + sa * p.r, 1.5f, 1.5f, 0xFF4A8A9A.toInt())
            }
        }
        if (forge) {
            s.disc(x, y, p.r - 1f, PxPal.BLACK)
            s.disc(x, y, p.r - 2f, 0xFF4A3E36.toInt())
            s.ring(x, y, p.r - 4f, 0xFF6A5A4A.toInt())
            for (k in 0 until 4) { val a = p.angle + k * 1.5708f; s.px((x + cos(a) * (p.r - 6f)).toInt(), (y + sin(a) * (p.r - 6f)).toInt(), PxPal.BLACK) }
        } else {
            s.ring(x, y, p.r - 1f, PxPal.BLACK); s.ring(x, y, p.r - 2f, rim)
        }
        s.disc(x, y, 3f, PxPal.BLACK); s.disc(x, y, 2f, rim)
    }

    /** Un volet : une feuille au bas des murs du Sous-bois, un miroir en haut des murs du Cosmos. */
    private fun drawFacet(s: PxScreen, p: FlFacet, fx: Float, fy: Float, world: Int, clock: Float) {
        val x0 = fx + p.px; val y0 = fy + p.py
        val ca = cos(p.angle); val sa = sin(p.angle)
        val x1 = x0 + ca * p.len; val y1 = y0 + sa * p.len
        val hit = p.hitT > 0f
        if (world == FlTable.FOREST) {
            FlArt.capsule(s, x0, y0, x1, y1, 4f, 2f, PxPal.BLACK)
            FlArt.capsule(s, x0, y0, x1, y1, 3f, 1f, if (hit) PxPal.LIME else 0xFF3A7A2A.toInt())
            FlArt.capsule(s, x0 - sa * .8f, y0 + ca * .8f - 1f, x1, y1 - 1f, 1.4f, .5f, if (hit) PxPal.WHITE else 0xFF6AB040.toInt())
            s.line(x0.toInt(), y0.toInt(), x1.toInt(), y1.toInt(), 0xFF24501A.toInt())
        } else {
            FlArt.capsule(s, x0, y0, x1, y1, 3.5f, 3.5f, PxPal.BLACK)
            FlArt.capsule(s, x0, y0, x1, y1, 2.5f, 2.5f, if (hit) PxPal.WHITE else 0xFF9AB0C8.toInt())
            // Un reflet qui glisse le long du miroir.
            val q = (clock * .7f + p.px * .01f) % 1f
            s.disc(x0 + ca * p.len * q, y0 + sa * p.len * q - 1f, 1.2f, PxPal.WHITE)
        }
        s.disc(x0, y0, 2.5f, PxPal.BLACK); s.disc(x0, y0, 1.5f, LOOKS[world].wallLight)
    }

    /** Un portail du Cosmos : deux anneaux pointillés qui tournent en sens contraire autour d'un cœur sombre. */
    private fun drawPortal(s: PxScreen, p: FlPortal, x: Float, y: Float, clock: Float) {
        val flash = p.flashT > 0f
        s.disc(x, y, p.r + 1f, if (flash) PxPal.WHITE else 0xFF1A0A30.toInt())
        s.disc(x, y, p.r - 2f, 0xFF06020E.toInt())
        for (k in 0 until 10) {
            val a = clock * 3f + k * .628f
            s.px((x + cos(a) * (p.r + 1f)).roundToInt(), (y + sin(a) * (p.r + 1f)).roundToInt(), if (k and 1 == 0) PxPal.PINK else PxPal.PURPLE)
            val b = -clock * 4f + k * .628f
            s.px((x + cos(b) * (p.r - 3f)).roundToInt(), (y + sin(b) * (p.r - 3f)).roundToInt(), if (p.cool > 0f) PxPal.WHITE else PxPal.CYAN)
        }
        s.px(x.toInt(), y.toInt(), PxPal.VIOLET)
    }

    /**
     * Une cible dans sa niche : la stèle de la Crypte, la souche du Sous-bois, la coquille des Abysses, le cristal de la
     * Forge, la balise du Cosmos. Elle s'enfonce quand elle tombe, remonte quand elle se relève.
     */
    private fun drawTarget(s: PxScreen, tm: FlTomb, index: Int, world: Int, fx: Float, fy: Float, clock: Float) {
        val spr = when (world) {
            FlTable.FOREST -> FlArt.stump
            FlTable.ABYSS -> FlArt.shell
            FlTable.FORGE -> art.crystal
            FlTable.COSMOS -> FlArt.beacons[if (((clock * 2f).toInt() + index) and 1 == 0) 1 else 0]
            else -> art.tombs[(index + tm.side) and 1]
        }
        val shown = if (tm.down) 1f - min(1f, tm.t / .25f) else min(1f, tm.t / .4f)
        val bx = if (tm.side == 0) (fx + tm.x).toInt() - spr.w + 2 else (fx + tm.x).toInt() - 1
        val foot = (fy + tm.y1).toInt() + 1
        if (shown <= 0f) {
            // Tombée : un petit tas de débris au pied de la niche.
            for (k in 0 until 5) s.px(bx + 2 + k * 2, foot - 1 - (k and 1), if (k and 1 == 0) LOOKS[world].wallBody else PxPal.GREY)
            return
        }
        clipped(s, spr, bx, foot - (spr.h * shown).roundToInt(), (spr.h * shown).roundToInt(), tm.side == 1)
    }

    /** Les [rows] lignes du haut de [spr], posées en ([x], [y]) : une cible à moitié sortie du sol. */
    private fun clipped(s: PxScreen, spr: PxSprite, x: Int, y: Int, rows: Int, flip: Boolean) {
        val px = spr.px
        for (r in 0 until min(rows, spr.h)) {
            val yy = y + r
            if (yy < 0 || yy >= s.h) continue
            for (c in 0 until spr.w) {
                val col = px[r * spr.w + (if (flip) spr.w - 1 - c else c)]
                if ((col ushr 24) == 0) continue
                val xx = x + c
                if (xx in 0 until s.w) s.buf[yy * s.w + xx] = col
            }
        }
    }

    /** Un ennemi de la Crypte au repos, pour la page d'aide. */
    fun icon(s: PxScreen, kind: Int, x: Float, y: Float, clock: Float) {
        val mob = art.mobs[FlTable.CRYPT][kind]
        val look = mob.idle[1]
        look.put(s, look.anim.at(clock, mob.fps), x, y)
    }

    /** Une lanterne, pour la page d'aide. */
    fun lanternIcon(s: PxScreen, x: Float, y: Float, clock: Float) {
        val p = FlBumper(0f, 0f, FlTable.BUMPER_R).also { it.charge = ((clock * 1.5f).toInt() % (FlTable.CHARGE + 1)) }
        drawBumper(s, p, x, y + 4f, FlTable.CRYPT, clock)
    }

    /** Une stèle, pour la page d'aide. */
    fun tombIcon(s: PxScreen, x: Float, y: Float) = s.blitC(art.tombs[0], x, y)

    /** La vie d'un ennemi, posée sur lui : [max] pastilles, dont [hp] allumées de la couleur [lit]. */
    private fun pips(s: PxScreen, cx: Float, y: Float, max: Int, hp: Int, lit: Int) {
        val x0 = (cx - (max * 4 - 1) / 2f).roundToInt(); val yy = y.roundToInt()
        s.rect(x0 - 1, yy - 1, max * 4 + 1, 5, PxPal.BLACK)
        for (k in 0 until max) {
            val on = k < hp
            s.rect(x0 + k * 4, yy, 3, 3, if (on) lit else PxPal.SLATE)
            if (on) s.px(x0 + k * 4, yy, PxPal.WHITE)
        }
    }

    private fun layer(sprite: PxSprite, x: Float, y: Float, angle: Float, pivotX: Float, pivotY: Float) {
        if (layerCount >= layers.size) return
        val l = layers[layerCount++]
        l.sprite = sprite; l.x = x; l.y = y; l.angle = angle; l.pivotX = pivotX; l.pivotY = pivotY
    }

    /** En haut : le score à gauche, les vies au milieu, le record à droite derrière son étoile, puis la pause. */
    private fun hud(s: PxScreen, w: FlWorld, ox: Int, oy: Int, blink: Boolean) {
        s.rect(ox, oy, Fl.W, Fl.HUD, PxPal.BLACK)
        s.rect(ox, oy + Fl.HUD - 1, Fl.W, 1, PxPal.SLATE)
        if (w.score != scoreN) { scoreN = w.score; scoreS = scoreN.toString() }
        s.text(font, scoreS, ox + 8, oy + 8, PxPal.YELLOW, 0, 2)
        // Les vies : celle qu'on vient de perdre clignote avant de se vider, celle qu'on gagne clignote avant de se remplir.
        // Contre la montre, le milieu montre le temps qui reste (écrit par l'application, qui a les textes).
        val slots = if (w.trial >= 0) 0 else max(Fl.LIVES, w.lives)
        val x0 = ox + Fl.W / 2 - slots * 6
        for (k in 0 until slots) {
            val full = when {
                k == w.lives && w.hurtT > 0f -> blink
                k == w.lives - 1 && w.gainT > 0f -> blink
                else -> k < w.lives
            }
            s.blit(if (full) FlArt.life else FlArt.lifeGone, x0 + k * 12, oy + 9)
        }
        if (w.best != bestN) { bestN = w.best; bestS = bestN.toString() }
        s.text(font, bestS, ox + Fl.W - 36, oy + 11, PxPal.PALE, 2)
        s.blit(FlArt.star, ox + Fl.W - 40 - font.width(bestS) - 11, oy + 10)
        s.rect(ox + Fl.W - 22, oy + 8, 4, 13, PxPal.GREY); s.rect(ox + Fl.W - 14, oy + 8, 4, 13, PxPal.GREY)
    }

    /**
     * L'allure d'un monde : les tons de son fond (du plus sombre au plus clair), son plein, ses murs et ses pentes, ses
     * traînées de bille, les rampes de ses effets (le coup de bumper, l'éclair qui foudroie) et l'anneau d'un tir.
     */
    private class Look(
        val ramp: IntArray, val plein: Int, val pleinLit: Int, val joint: Int, val niche: Int,
        val wallBody: Int, val wallLight: Int, val slopeBody: Int, val slopeLight: Int,
        val trail: IntArray, val bump: IntArray, val zap: IntArray, val ring: Int,
    )

    companion object {
        private const val DEAD_MAX = 24
        private const val POP_MAX = 12
        private const val POP_LIFE = .9f
        private const val DEG = (Math.PI / 180.0).toFloat()

        private fun c(vararg rgb: Int) = IntArray(rgb.size) { rgb[it] or (0xFF shl 24) }
        private fun c1(rgb: Int) = rgb or (0xFF shl 24)

        private val IRON = c1(0x2C2636)
        private val IRON_LIGHT = c1(0x4A4058)
        private val EMBER = c1(0x3B1640)
        /** La lave entre les pierres de la Forge, de la plus terne (en haut) à la plus vive (en bas). */
        private val LAVA = c(0x3A0E08, 0x5A1408, 0x8A2410, 0xC0401A, 0xE87020)

        private val LOOKS = arrayOf(
            Look(
                c(0x07060C, 0x0E0C17, 0x15121F, 0x1B1728, 0x221D31, 0x2A2340, 0x35294F, 0x43305F, 0x52386F),
                c1(0x0C0A12), c1(0x1E1520), c1(0x040306), c1(0x030205),
                c1(0x5D5270), c1(0x9C90B0), FlArt.BONE_BODY, FlArt.BONE_LIGHT,
                c(0x8E79B8, 0x5B4A80, 0x3A2E55), PxRamps.ARCANE, PxVfx.VOID, PxPal.PINK
            ),
            Look(
                c(0x060B07, 0x0B140C, 0x102012, 0x152A17, 0x1B361C, 0x224222, 0x2C5228, 0x3A6630, 0x4C7A38),
                c1(0x070A06), c1(0x16200E), c1(0x030402), c1(0x020301),
                c1(0x5A3A22), c1(0x9A6A40), c1(0x3A6A2A), c1(0x7AB050),
                c(0xB0D870, 0x6A9A40, 0x3A5A24), PxRamps.JADE, PxRamps.JADE, PxPal.LIME
            ),
            Look(
                c(0x030A16, 0x06122A, 0x0A1A3A, 0x0D2348, 0x112D58, 0x163868, 0x1C4678, 0x245688, 0x2E6A98),
                c1(0x040812), c1(0x0C1830), c1(0x02040A), c1(0x01030A),
                c1(0x6E5A48), c1(0xB8A080), c1(0xC0506A), c1(0xF0A0A8),
                c(0x9AE0F0, 0x4A9AC0, 0x2A5A80), PxRamps.ICE, PxVfx.ZAP, PxPal.AQUA
            ),
            Look(
                c(0x0A0708, 0x140E0E, 0x1C1414, 0x241A18, 0x2C201C, 0x362620, 0x422E24, 0x503628, 0x60402C),
                c1(0x0E0806), c1(0x2A120A), c1(0x050302), c1(0x040202),
                c1(0x3E3A40), c1(0x8A8090), c1(0xA0702A), c1(0xF0C060),
                c(0xFFD070, 0xE88030, 0x9A3A18), PxVfx.HOT, PxVfx.HOT, PxPal.ORANGE
            ),
            Look(
                c(0x02030A, 0x050816, 0x080C22, 0x0C1230, 0x10183E, 0x161E4C, 0x1C265A, 0x243068, 0x2C3A78),
                c1(0x05060E), c1(0x101830), c1(0x020306), c1(0x010206),
                c1(0x5A6A80), c1(0xC8D8F0), c1(0x2A8AA0), c1(0x8AF0FF),
                c(0xC0E8FF, 0x6A9ADA, 0x3A4A9A), PxRamps.TEAL, PxVfx.ZAP, PxPal.CYAN
            ),
        )
        /** Où flottent les feux follets de la Crypte : x, et y en part de la hauteur jusqu'à la ligne. */
        private val SOUL_X = floatArrayOf(70f, 290f, 120f, 248f)
        private val SOUL_Y = floatArrayOf(.32f, .42f, .78f, .7f)
    }
}
