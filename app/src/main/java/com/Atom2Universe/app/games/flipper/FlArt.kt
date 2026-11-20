package com.Atom2Universe.app.games.flipper

import com.Atom2Universe.app.games.spacefight.SfFont
import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.games.spacefight.SfSprite
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Les images du jeu. Toutes sont calculées : aucune planche à charger. */
object FlArt {
    private fun make(w: Int, h: Int, outline: Boolean = true, paint: (SfScreen) -> Unit): SfSprite {
        val s = SfScreen(w, h)
        paint(s)
        val px = s.buf.copyOf(w * h)
        if (outline) {
            // Un liseré noir autour de la forme : elle se détache de n'importe quel fond.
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

    /** Une boule ombrée, la lumière venant d'en haut à gauche. [ramp] va du sombre au clair. */
    private fun globe(s: SfScreen, cx: Float, cy: Float, r: Float, ramp: String) {
        for (y in 0 until s.h) for (x in 0 until s.w) {
            val dx = x - cx; val dy = y - cy
            if (dx * dx + dy * dy > r * r) continue
            val light = -(dx + dy) / (2f * r)
            s.px(x, y, SfPal.of(ramp[when { light > .36f -> 3; light > .02f -> 2; light > -.36f -> 1; else -> 0 }]))
        }
        s.px((cx - r * .42f).roundToInt(), (cy - r * .42f).roundToInt(), SfPal.WHITE)
    }

    const val BALL = 17

    /** La bille telle qu'on la pose dans l'image du jeu, quand elle n'a pas besoin de tourner. */
    val ball = make(BALL, BALL) { s -> globe(s, 8f, 8f, 6.5f, "3456") }

    /**
     * La bille en deux couches, pour qu'on la voie rouler : un corps marqué de deux bandes, qui tourne,
     * et par-dessus un reflet et une ombre qui ne tournent pas, la lumière venant toujours du même côté.
     */
    val ballBody = make(BALL, BALL) { s ->
        s.disc(8f, 8f, 6.5f, SfPal.PALE)
        for (y in 0 until BALL) for (x in 0 until BALL) {
            val dx = x - 8f; val dy = y - 8f
            if (dx * dx + dy * dy > 42.25f) continue
            if (dy > 2.2f || dy < -3.4f) s.px(x, y, SfPal.GREY)
            if (dx > -1f && dx < 1f && dy > -3.4f && dy < 2.2f) s.px(x, y, SfPal.STEEL)
        }
    }
    val ballGloss = make(BALL, BALL, outline = false) { s ->
        for (y in 0 until BALL) for (x in 0 until BALL) {
            val dx = x - 8f; val dy = y - 8f
            val d2 = dx * dx + dy * dy
            if (d2 > 42.25f) continue
            // Ombre en bas à droite, un pixel sur deux : le corps reste lisible dessous.
            if (dx + dy > 5.5f && (x + y) and 1 == 0) s.px(x, y, SfPal.SLATE)
        }
        s.rect(5, 4, 2, 2, SfPal.WHITE); s.px(4, 6, SfPal.WHITE)
    }

    // ═══ Ennemis ══════════════════════════════════════════════════════════════════════════════

    private fun eyes(s: SfScreen, cx: Int, y: Int, gap: Int) {
        s.rect(cx - gap - 2, y, 3, 4, SfPal.WHITE); s.rect(cx + gap, y, 3, 4, SfPal.WHITE)
        s.rect(cx - gap - 1, y + 2, 2, 2, SfPal.BLACK); s.rect(cx + gap, y + 2, 2, 2, SfPal.BLACK)
    }

    /** Le petit : une boule verte à antennes, qui gigote des pattes. */
    private fun small(frame: Int) = make(25, 23) { s ->
        val out = if (frame == 0) 0 else 2
        s.rect(7 - out, 18, 3, 3, SfPal.GREEN); s.rect(15 + out, 18, 3, 3, SfPal.GREEN)
        for (k in 0..2) { s.px(8 - k, 3 - k, SfPal.LIME); s.px(16 + k, 3 - k, SfPal.LIME) }
        s.px(5, 0, SfPal.YELLOW); s.px(19, 0, SfPal.YELLOW)
        globe(s, 12f, 11f, 9f, "defg")
        eyes(s, 12, 8, 2)
        s.rect(11, 15, 3, 1, SfPal.of('d'))
    }
    val smalls = arrayOf(small(0), small(1))

    /** Le costaud : violet, cornu, un seul œil. Il se fissure à chaque coup reçu. */
    private fun big(wounds: Int) = make(31, 31) { s ->
        for (k in 0..5) { s.rect(3 + k, 1 + k, 3, 1, SfPal.CREAM); s.rect(25 - k, 1 + k, 3, 1, SfPal.CREAM) }
        globe(s, 15f, 16f, 13f, "lmno")
        s.rect(8, 8, 15, 2, SfPal.of('l'))
        s.disc(15f, 14f, 4.5f, SfPal.WHITE)
        s.disc(15f, 15f, 2.2f, SfPal.BLACK); s.px(14, 13, SfPal.WHITE)
        s.rect(10, 22, 11, 3, SfPal.BLACK)
        for (k in 0..4) s.px(11 + k * 2, 22, SfPal.WHITE)
        if (wounds >= 1) { s.line(24, 8, 21, 12, SfPal.BLACK); s.line(21, 12, 23, 15, SfPal.BLACK); s.line(21, 12, 19, 12, SfPal.BLACK) }
        if (wounds >= 2) { s.line(5, 17, 9, 19, SfPal.BLACK); s.line(9, 19, 7, 23, SfPal.BLACK); s.line(9, 19, 11, 20, SfPal.BLACK); s.line(17, 4, 16, 8, SfPal.BLACK) }
    }
    val bigs = arrayOf(big(0), big(1), big(2))

    /** Le porteur : doré, il tient son bonus sous lui (multibille, bille de feu, barrière). Le centre de son corps est 4 pixels au-dessus du centre de l'image. */
    private fun carrier(bonus: Int, frame: Int) = make(25, 31) { s ->
        s.line(8, 18, 9, 22, SfPal.ORANGE); s.line(16, 18, 15, 22, SfPal.ORANGE)
        globe(s, 12f, 11f, 9f, "qabc")
        eyes(s, 12, 8, 2)
        val y = 24f + frame
        s.disc(12f, y, 4.6f, if (bonus == 0) SfPal.BLUE else if (bonus == 1) SfPal.MAROON else SfPal.of('d'))
        s.disc(12f, y, 3.6f, if (bonus == 0) SfPal.CYAN else if (bonus == 1) SfPal.RED else SfPal.GREEN)
        when (bonus) {
            0 -> { s.rect(10, 23 + frame, 2, 2, SfPal.WHITE); s.rect(13, 24 + frame, 2, 2, SfPal.WHITE) }
            1 -> { s.rect(11, 22 + frame, 3, 4, SfPal.YELLOW); s.px(12, 21 + frame, SfPal.ORANGE) }
            else -> s.rect(9, 24 + frame, 7, 2, SfPal.WHITE)
        }
    }
    val carriers = Array(3) { b -> arrayOf(carrier(b, 0), carrier(b, 1)) }

    /** Le givreur : un cristal de glace. [lit] : il charge son sort. */
    private fun freezer(lit: Boolean) = make(25, 27) { s ->
        val ramp = if (lit) "jk66" else "ijk6"
        for (y in 0 until 27) for (x in 0 until 25) {
            val dx = x - 12f; val dy = y - 13f
            if (abs(dx) / 10.5f + abs(dy) / 12.5f > 1f) continue
            val light = -(dx + dy) / 22f
            s.px(x, y, SfPal.of(ramp[when { light > .28f -> 3; light > 0f -> 2; light > -.28f -> 1; else -> 0 }]))
        }
        s.line(12, 2, 12, 7, SfPal.WHITE); s.line(4, 13, 7, 13, SfPal.of(ramp[3]))
        s.rect(8, 11, 3, 3, SfPal.WHITE); s.rect(14, 11, 3, 3, SfPal.WHITE)
        s.rect(9, 12, 2, 2, SfPal.BLACK); s.rect(14, 12, 2, 2, SfPal.BLACK)
        s.rect(10, 17, 5, 1, SfPal.DEEP)
    }
    val freezers = arrayOf(freezer(false), freezer(true))

    /** Une forme pleine ombrée, la lumière venant d'en haut à gauche. */
    private fun solid(s: SfScreen, cx: Float, cy: Float, size: Float, ramp: String, inside: (Float, Float) -> Boolean) {
        for (y in 0 until s.h) for (x in 0 until s.w) {
            val dx = x - cx; val dy = y - cy
            if (!inside(dx, dy)) continue
            val light = -(dx + dy) / (2f * size)
            s.px(x, y, SfPal.of(ramp[when { light > .3f -> 3; light > 0f -> 2; light > -.3f -> 1; else -> 0 }]))
        }
    }

    /** Le rétrécisseur : un triangle sarcelle, pointe en bas. */
    private fun shrinker(lit: Boolean) = make(27, 25) { s ->
        solid(s, 13f, 10f, 11f, if (lit) "uvk6" else "tuvk") { dx, dy -> dy >= -9f && dy <= 12f && abs(dx) <= (12f - dy) * .55f + 1f }
        eyes(s, 13, 5, 2)
        s.rect(12, 12, 3, 1, SfPal.of('t')); s.px(13, 16, SfPal.WHITE)
    }
    val shrinkers = arrayOf(shrinker(false), shrinker(true))

    /** L'écarteur : large et rouge, deux cornes qui pointent vers les murs. */
    private fun widener(lit: Boolean) = make(33, 21) { s ->
        for (k in 0..3) { s.rect(1 + k, 10 - k, 1, 1 + k * 2, SfPal.CREAM); s.rect(31 - k, 10 - k, 1, 1 + k * 2, SfPal.CREAM) }
        solid(s, 16f, 10f, 10f, if (lit) "9abc" else "789a") { dx, dy -> dx * dx / 132f + dy * dy / 64f <= 1f }
        eyes(s, 16, 6, 3)
        s.rect(13, 14, 7, 1, SfPal.MAROON)
    }
    val wideners = arrayOf(widener(false), widener(true))

    /** Le foreur : brun, une foreuse sous le ventre. Le centre de son corps est 3 pixels au-dessus du centre de l'image. */
    private fun digger(lit: Boolean) = make(25, 29) { s ->
        for (y in 18..26) { val half = (27 - y) / 2; s.rect(12 - half, y, half * 2 + 1, 1, if (y and 1 == 0) SfPal.PALE else SfPal.GREY) }
        globe(s, 12f, 11f, 9f, if (lit) "rsc6" else "pqrs")
        eyes(s, 12, 7, 2)
        s.rect(10, 14, 5, 1, SfPal.of('p'))
    }
    val diggers = arrayOf(digger(false), digger(true))

    /** Le soigneur : blanc, un cœur rose sur le ventre et une auréole. */
    val healer = make(25, 25) { s ->
        s.rect(8, 0, 9, 1, SfPal.YELLOW); s.px(7, 1, SfPal.YELLOW); s.px(17, 1, SfPal.YELLOW); s.rect(8, 2, 9, 1, SfPal.ORANGE)
        globe(s, 12f, 13f, 9f, "3456")
        eyes(s, 12, 8, 2)
        s.rect(9, 14, 3, 2, SfPal.PINK); s.rect(13, 14, 3, 2, SfPal.PINK); s.rect(9, 15, 7, 2, SfPal.PINK)
        s.rect(10, 17, 5, 1, SfPal.PINK); s.rect(11, 18, 3, 1, SfPal.PINK); s.px(12, 19, SfPal.PINK)
        s.px(10, 14, SfPal.WHITE)
    }

    /** Le protecteur : un heaume d'acier à visière. */
    val guard = make(25, 27) { s ->
        s.rect(11, 0, 3, 4, SfPal.BLUE); s.rect(10, 1, 5, 2, SfPal.SKY)
        solid(s, 12f, 14f, 11f, "2345") { dx, dy -> abs(dx) <= 9.5f && dy >= -10f && dy <= 10f && abs(dx) + abs(dy) <= 16f }
        s.rect(5, 11, 15, 4, SfPal.BLACK)
        s.rect(8, 12, 2, 2, SfPal.CYAN); s.rect(15, 12, 2, 2, SfPal.CYAN)
        s.rect(12, 16, 1, 6, SfPal.SLATE)
    }

    /** Le boss : rouge, couronné. Blindé, son œil est fermé ; ses orbes tombés, il s'ouvre. */
    private fun boss(open: Boolean) = make(61, 63) { s ->
        for (t in 0..2) { val cx = 30 + (t - 1) * 14; for (k in 0..4) s.rect(cx - k, 1 + k * 2, k * 2 + 1, 2, SfPal.YELLOW); s.px(cx, 1, SfPal.WHITE) }
        s.rect(14, 10, 33, 3, SfPal.ORANGE)
        globe(s, 30f, 34f, 26f, "789a")
        if (open) {
            s.disc(30f, 30f, 10f, SfPal.WHITE); s.disc(30f, 31f, 5f, SfPal.BLACK); s.rect(27, 27, 2, 2, SfPal.WHITE)
        } else {
            s.disc(30f, 30f, 10f, SfPal.MAROON); s.rect(20, 30, 21, 2, SfPal.BLACK)
            for (k in 0..4) s.px(22 + k * 4, 32, SfPal.BLACK)
        }
        s.rect(17, 46, 27, 5, SfPal.BLACK)
        for (k in 0..6) { s.rect(18 + k * 4, 46, 2, 2, SfPal.WHITE); s.rect(20 + k * 4, 49, 2, 2, SfPal.WHITE) }
        s.rect(12, 19, 12, 2, SfPal.MAROON); s.rect(37, 19, 12, 2, SfPal.MAROON)
    }
    val bosses = arrayOf(boss(false), boss(true))

    /** Une orbe du boss. */
    val orb = make(23, 23) { s ->
        globe(s, 11f, 11f, 10f, "abc6")
        s.disc(11f, 11f, 4f, SfPal.FLAME); s.disc(11f, 11f, 2f, SfPal.MAROON)
    }

    private fun bolt(core: Int, mid: Int, rim: Int) = make(11, 11) { s ->
        for (y in 0 until 11) for (x in 0 until 11) {
            val d = abs(x - 5) + abs(y - 5)
            if (d <= 4) s.px(x, y, if (d <= 1) core else if (d <= 3) mid else rim)
        }
    }

    /** Le sort en vol : givre, batteur raccourci, batteur écarté, trappe. */
    val bolts = arrayOf(
        bolt(SfPal.WHITE, SfPal.CYAN, SfPal.SKY), bolt(SfPal.WHITE, SfPal.AQUA, SfPal.TEAL),
        bolt(SfPal.CREAM, SfPal.ORANGE, SfPal.RED), bolt(SfPal.of('s'), SfPal.of('r'), SfPal.of('q'))
    )
    /** La couleur de l'anneau qui se resserre sur un lanceur, selon son sort (le dernier : le soin), et celle de la traînée du sort. */
    val SPELL_COLOR = intArrayOf(SfPal.CYAN, SfPal.AQUA, SfPal.ORANGE, SfPal.of('r'), SfPal.LIME)

    /** Un bonus qui tombe : une bulle, et dedans ce qu'il donne. [bonus] : multibille, bille de feu, barrière. */
    private fun drop(bonus: Int, rim: Int) = make(17, 17) { s ->
        s.disc(8f, 8f, 7f, rim)
        when (bonus) {
            0 -> {
                s.disc(8f, 8f, 5.6f, SfPal.BLUE); s.disc(8f, 8f, 5f, SfPal.CYAN)
                s.disc(6f, 9f, 2f, SfPal.WHITE); s.disc(10.5f, 7f, 2f, SfPal.WHITE)
                s.px(6, 10, SfPal.GREY); s.px(11, 8, SfPal.GREY)
            }
            1 -> {
                s.disc(8f, 8f, 5.6f, SfPal.MAROON); s.disc(8f, 8f, 5f, SfPal.RED)
                s.disc(8f, 10f, 3f, SfPal.ORANGE); s.rect(7, 4, 3, 4, SfPal.ORANGE); s.px(8, 3, SfPal.ORANGE)
                s.disc(8f, 10f, 1.6f, SfPal.YELLOW); s.px(8, 7, SfPal.YELLOW)
            }
            else -> {
                s.disc(8f, 8f, 5.6f, SfPal.of('d')); s.disc(8f, 8f, 5f, SfPal.GREEN)
                s.rect(4, 9, 9, 2, SfPal.WHITE); s.rect(7, 5, 3, 3, SfPal.of('g')); s.px(8, 4, SfPal.of('g'))
            }
        }
    }
    val drops = Array(3) { b -> arrayOf(drop(b, SfPal.WHITE), drop(b, SfPal.YELLOW)) }

    /** La bille de feu. */
    val fireBall = make(BALL, BALL) { s -> globe(s, 8f, 8f, 6.5f, "89ab") }

    /** Une vie, dans le bandeau du haut : pleine, puis vide. */
    val life = make(11, 11) { s -> globe(s, 5f, 5f, 4f, "3456") }
    val lifeGone = make(11, 11, outline = false) { s -> s.ring(5f, 5f, 4f, SfPal.SLATE) }

    // ═══ Batteurs ═════════════════════════════════════════════════════════════════════════════

    /** Largeur et hauteur de l'image d'un batteur, et la place de son pivot dedans. */
    const val FLIP_W = 80
    const val FLIP_H = 15
    const val FLIP_PX = 7
    const val FLIP_PY = 7

    private fun flipper(flip: Boolean, len: Float, body: Int, top: Int, under: Int) = make(FLIP_W, FLIP_H) { s ->
        capsule(s, 7f, 7f, 7f + len, 7f, Fl.FLIP_RB, Fl.FLIP_RT, body)
        capsule(s, 7f, if (flip) 8.5f else 5.5f, 7f + len, if (flip) 8f else 6f, Fl.FLIP_RB - 3.2f, Fl.FLIP_RT - 2.6f, top)
        capsule(s, 7f, if (flip) 4f else 10f, 7f + len, if (flip) 4.5f else 9.5f, 1.2f, .6f, under)
        s.disc(7f, 7f, 2f, SfPal.WHITE); s.px(7, 7, SfPal.GREY)
    }

    private val flipperCache = HashMap<Int, SfSprite>()

    /**
     * Le batteur couché vers la droite, long de [len] : celui de gauche ([side] 0) ou celui de droite
     * (retourné, pour que le reflet reste dessus), pris dans la glace ou non.
     */
    fun flipper(side: Int, len: Float, iced: Boolean): SfSprite {
        val l = len.roundToInt().coerceIn(20, Fl.FLIP_L.toInt())
        return flipperCache.getOrPut(l * 4 + side * 2 + if (iced) 1 else 0) {
            if (iced) flipper(side == 1, l.toFloat(), SfPal.SKY, SfPal.WHITE, SfPal.BLUE)
            else flipper(side == 1, l.toFloat(), SfPal.ORANGE, SfPal.YELLOW, SfPal.FLAME)
        }
    }

    val star = make(9, 9) { s ->
        s.rect(4, 0, 1, 9, SfPal.YELLOW); s.rect(0, 4, 9, 1, SfPal.YELLOW); s.rect(3, 3, 3, 3, SfPal.CREAM)
        s.px(2, 2, SfPal.ORANGE); s.px(6, 2, SfPal.ORANGE); s.px(2, 6, SfPal.ORANGE); s.px(6, 6, SfPal.ORANGE)
    }

    /** Un trait épais aux bouts ronds, dont le rayon peut changer d'un bout à l'autre. */
    fun capsule(s: SfScreen, x0: Float, y0: Float, x1: Float, y1: Float, r0: Float, r1: Float, c: Int) {
        val dx = x1 - x0; val dy = y1 - y0
        val n = max(1, (sqrt(dx * dx + dy * dy) * 1.5f).toInt())
        for (i in 0..n) { val t = i / n.toFloat(); s.disc(x0 + dx * t, y0 + dy * t, r0 + (r1 - r0) * t, c) }
    }
}

/**
 * Une image posée par-dessus celle du jeu, à la précision du pixel de l'écran et non du pixel du jeu :
 * la bille et les batteurs glissent ainsi sans marches d'escalier. ([x], [y]) est le point du jeu où
 * se place le point ([pivotX], [pivotY]) de l'image, tournée de [angle] radians.
 */
class FlLayer {
    var sprite: SfSprite = FlArt.ball
    var x = 0f
    var y = 0f
    var angle = 0f
    var pivotX = 0f
    var pivotY = 0f
}

/** Dessine une partie dans l'écran du jeu, décalée de ([ox], [oy]) quand l'écran est plus grand que la salle. */
class FlPainter(private val font: SfFont) {
    private var bg = IntArray(0)
    private var bgFor: FlTable? = null
    private var scoreN = -1; private var scoreS = ""
    private var bestN = -1; private var bestS = ""

    /** Les images à poser par-dessus, remplies par [draw] quand on lui demande un mouvement lisse. */
    val layers = Array(2 + Fl.MAX_BALLS * 2) { FlLayer() }
    var layerCount = 0; private set

    // ═══ Le fond : la salle, peinte une fois ══════════════════════════════════════════════════

    private fun build(tb: FlTable) {
        val th = tb.th
        val t = SfScreen(Fl.W, th)
        val edge = SfPal.WHITE; val field = SfPal.PINK
        t.clear(SfPal.BLACK)
        // Les murs d'abord, d'un trait plein : ils arrêtent le remplissage de la salle.
        for (sg in tb.segs) if (sg.kind != FlSeg.INNER) FlArt.capsule(t, sg.x0, sg.y0, sg.x1, sg.y1, max(sg.r, 1.5f), max(sg.r, 1.5f), edge)
        flood(t, FlTable.CENTER.toInt(), th / 2, field)
        // La salle : violet en haut, bleu nuit au milieu, bleu profond en bas, semée d'étoiles. Dehors, du plein.
        val violet = SfPal.of('l'); val night = SfPal.NAVY; val deep = SfPal.DEEP
        for (y in 0 until th) for (x in 0 until Fl.W) {
            val i = y * Fl.W + x
            if (t.buf[i] != field) { t.buf[i] = if ((x / 4 + y / 4) and 1 == 0) SfPal.BLACK else SfPal.NAVY; continue }
            val f = y / th.toFloat()
            val dither = (x + y) and 1 == 0
            var c = when {
                f < .2f -> violet
                f < .3f -> if (dither) violet else night
                f < .62f -> night
                f < .74f -> if (dither) night else deep
                else -> deep
            }
            val hash = (x * 73856093) xor (y * 19349663)
            if ((hash ushr 4) % 211 == 0) c = if ((hash ushr 12) and 3 == 0) SfPal.PALE else SfPal.STEEL
            t.buf[i] = c
        }
        for (sg in tb.segs) {
            if (sg.kind == FlSeg.INNER) continue
            val body = if (sg.kind == FlSeg.WALL) SfPal.STEEL else SfPal.BLUE
            val light = if (sg.kind == FlSeg.WALL) SfPal.PALE else SfPal.CYAN
            val r = max(sg.r, 1.5f)
            FlArt.capsule(t, sg.x0, sg.y0, sg.x1, sg.y1, r + 1f, r + 1f, SfPal.BLACK)
            FlArt.capsule(t, sg.x0, sg.y0, sg.x1, sg.y1, r, r, body)
            FlArt.capsule(t, sg.x0 - .5f, sg.y0 - .5f, sg.x1 - .5f, sg.y1 - .5f, r - 1f, r - 1f, light)
        }
        bg = t.buf.copyOf(Fl.W * th)
        bgFor = tb
    }

    private fun flood(t: SfScreen, x0: Int, y0: Int, c: Int) {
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

    // ═══ Une image ════════════════════════════════════════════════════════════════════════════

    /**
     * [blend] : où l'on en est entre le pas de jeu précédent (0) et le dernier (1). [smooth] : la bille
     * et les batteurs ne sont pas dessinés ici mais rendus dans [layers], pour être posés par-dessus
     * à la finesse de l'écran.
     */
    fun draw(s: SfScreen, w: FlWorld, ox: Int, oy: Int, clock: Float, blend: Float = 1f, smooth: Boolean = false) {
        val tb = w.table
        if (bgFor !== tb) build(tb)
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
        // La ligne à défendre : des tirets, qui rougissent quand un ennemi s'en approche ou la touche.
        var low = 0f
        for (i in w.foes.indices) { val f = w.foes[i]; if (f.y + f.r > low) low = f.y + f.r }
        val alarm = w.hurtT > 0f || (low > tb.line - 46f && w.bornT <= 0f)
        val dash = if (alarm && blink) SfPal.RED else if (alarm) SfPal.MAROON else SfPal.STEEL
        val ly = (fy + tb.line).toInt()
        var dx = 12
        while (dx < Fl.W - 14) { s.rect(ox + dx, ly, 5, 2, dash); dx += 11 }
        // Une trappe ouverte dans une pente : un trou noir aux bords rouges.
        for (side in 0..1) if (w.hole[side] > 0f && (w.hole[side] > 1f || fast)) {
            val hs = tb.holes[side]
            FlArt.capsule(s, fx + hs.x0, fy + hs.y0, fx + hs.x1, fy + hs.y1, 3.5f, 3.5f, SfPal.BLACK)
            FlArt.capsule(s, fx + hs.x0, fy + hs.y0 + 5f, fx + hs.x1, fy + hs.y1 + 5f, 3f, 3f, SfPal.BLACK)
            s.rect((fx + hs.x0).toInt() - 1, (fy + hs.y0).toInt() - 2, 3, 4, if (blink) SfPal.RED else SfPal.FLAME)
            s.rect((fx + hs.x1).toInt() - 1, (fy + hs.y1).toInt() - 2, 3, 4, if (blink) SfPal.RED else SfPal.FLAME)
        }
        // La barrière du milieu.
        if (w.wallT > 0f && (w.wallT > 2f || fast)) {
            val x0 = (fx + tb.slopeEndX).toInt() + 3; val x1 = (fx + Fl.W - tb.slopeEndX).toInt() - 3
            val wy = (fy + w.wallY).toInt()
            s.rect(x0, wy, x1 - x0, 4, SfPal.BLACK)
            s.rect(x0 + 1, wy + 1, x1 - x0 - 2, 2, if (w.wallHitT > 0f) SfPal.WHITE else SfPal.LIME)
            var bx = x0 + 3 + ((clock * 24f).toInt() % 8)
            while (bx < x1 - 3) { s.rect(bx, wy + 1, 2, 1, SfPal.WHITE); bx += 8 }
        }
        for (i in w.foes.indices) {
            val f = w.foes[i]
            if (f.hp <= 0) continue
            // Une vague qui arrive clignote : elle n'est pas encore là.
            if (w.bornT > 0f && !fast) continue
            val step = ((clock * 2.5f).toInt() + f.col + f.row) and 1
            val lit = if (f.charge > 0f && fast) 1 else 0
            val sprite = when (f.kind) {
                FlFoe.BIG -> FlArt.bigs[(f.maxHp - f.hp).coerceIn(0, 2)]
                FlFoe.CARRIER -> FlArt.carriers[f.bonus][step]
                FlFoe.FREEZER -> FlArt.freezers[lit]
                FlFoe.SHRINKER -> FlArt.shrinkers[lit]
                FlFoe.WIDENER -> FlArt.wideners[lit]
                FlFoe.DIGGER -> FlArt.diggers[lit]
                FlFoe.HEALER -> FlArt.healer
                FlFoe.GUARD -> FlArt.guard
                FlFoe.BOSS -> FlArt.bosses[if (w.orbs > 0) 0 else 1]
                FlFoe.ORB -> FlArt.orb
                else -> FlArt.smalls[step]
            }
            val x = fx + f.x; val y = fy + f.y
            // Le soigneur vient de soigner : un trait vert le relie un instant à son patient.
            if (f.kind == FlFoe.HEALER && f.pulse > 0f) {
                s.line(x.toInt(), y.toInt(), (fx + f.tx).toInt(), (fy + f.ty).toInt(), if (fast) SfPal.LIME else SfPal.WHITE)
            }
            if (f.charge > 0f) {
                // Le sort se charge : un anneau se resserre sur le lanceur.
                val k = f.charge / FlFoe.CHARGE
                s.ring(x, y, f.r + 3f + 16f * k, if (k < .3f) SfPal.WHITE else FlArt.SPELL_COLOR[f.spell], dotted = !fast)
            }
            if (f.pulse > 0f) s.ring(x, y, f.r + 2f + (.5f - f.pulse) * 30f, if (f.kind == FlFoe.GUARD || f.shield) SfPal.CYAN else SfPal.LIME)
            val dy = when (f.kind) { FlFoe.CARRIER -> 4f; FlFoe.DIGGER -> 3f; FlFoe.BOSS -> -3f; else -> 0f }
            s.blitC(sprite, x, y + dy, if (f.hitT > 0f) SfPal.WHITE else 0)
            // Une bulle protectrice.
            if (f.shield) { s.ring(x, y, f.r + 4f, SfPal.CYAN); s.ring(x, y, f.r + 5f, SfPal.SKY, dotted = true); s.px((x - f.r * .6f).toInt(), (y - f.r * .9f).toInt(), SfPal.WHITE) }
            // Sa vie se lit sur lui : une pastille par coup qu'il peut encore prendre. Celles du boss sont sur sa
            // couronne, ternes tant qu'il est blindé.
            if (f.maxHp > 1) {
                if (f.kind == FlFoe.BOSS) pips(s, x, y - 26f, f.maxHp, f.hp, if (w.orbs > 0) SfPal.GREY else SfPal.YELLOW)
                else pips(s, x, y + f.r - 5f, f.maxHp, f.hp, if (f.pulse > 0f && f.kind != FlFoe.GUARD && fast) SfPal.LIME else SfPal.YELLOW)
            }
        }
        for (i in w.bolts.indices) {
            val q = w.bolts[i]
            val trail = FlArt.SPELL_COLOR[q.spell]
            s.rect((fx + q.x - q.vx * .05f).toInt() - 1, (fy + q.y - q.vy * .05f).toInt() - 1, 2, 2, trail)
            s.rect((fx + q.x - q.vx * .09f).toInt(), (fy + q.y - q.vy * .09f).toInt(), 1, 1, trail)
            s.blitC(FlArt.bolts[q.spell], fx + q.x, fy + q.y)
        }
        for (i in w.drops.indices) { val q = w.drops[i]; s.blitC(FlArt.drops[q.bonus][if (blink) 0 else 1], fx + q.x, fy + q.y) }
        for (i in w.sparks.indices) {
            val p = w.sparks[i]
            val young = p.life > .2f
            val c = when (p.color) {
                0 -> if (young) SfPal.YELLOW else SfPal.ORANGE
                1 -> if (young) SfPal.WHITE else SfPal.PINK
                3 -> if (young) SfPal.WHITE else SfPal.CYAN
                4 -> if (young) SfPal.of('g') else SfPal.LIME
                5 -> if (young) SfPal.PINK else SfPal.PURPLE
                6 -> if (young) SfPal.of('s') else SfPal.of('q')
                7 -> if (young) SfPal.AQUA else SfPal.TEAL
                else -> if (young) SfPal.CREAM else SfPal.FLAME
            }
            s.rect((fx + p.x).toInt(), (fy + p.y).toInt(), 2, 2, c)
        }
        layerCount = 0
        for (i in 0..1) {
            val a = w.prevAngle[i] + (w.angle[i] - w.prevAngle[i]) * blend
            val px = fx + w.pivX(i); val py = fy + w.pivY(i)
            val len = w.len[i]
            // Gelé, le batteur est bleu ; il clignote juste avant de se libérer.
            val ice = w.frozen[i] > 0f && (w.frozen[i] > .5f || fast)
            if (smooth) layer(FlArt.flipper(i, len, ice), px, py, a, FlArt.FLIP_PX + .5f, FlArt.FLIP_PY + .5f)
            else {
                val tx = px + cos(a) * len; val ty = py + sin(a) * len
                FlArt.capsule(s, px, py, tx, ty, Fl.FLIP_RB + 1f, Fl.FLIP_RT + 1f, SfPal.BLACK)
                FlArt.capsule(s, px, py, tx, ty, Fl.FLIP_RB, Fl.FLIP_RT, if (ice) SfPal.SKY else SfPal.ORANGE)
                FlArt.capsule(s, px, py - 1f, tx, ty - 1f, Fl.FLIP_RB - 3f, Fl.FLIP_RT - 2.5f, if (ice) SfPal.WHITE else SfPal.YELLOW)
                s.disc(px, py, 2f, SfPal.WHITE)
            }
        }
        val fire = w.fireT > 0f && (w.fireT > 1.5f || fast)
        for (i in w.balls.indices) {
            val b = w.balls[i]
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

    /** La vie d'un ennemi, posée sur lui : [max] pastilles, dont [hp] allumées de la couleur [lit]. */
    private fun pips(s: SfScreen, cx: Float, y: Float, max: Int, hp: Int, lit: Int) {
        val x0 = (cx - (max * 4 - 1) / 2f).roundToInt(); val yy = y.roundToInt()
        s.rect(x0 - 1, yy - 1, max * 4 + 1, 5, SfPal.BLACK)
        for (k in 0 until max) {
            val on = k < hp
            s.rect(x0 + k * 4, yy, 3, 3, if (on) lit else SfPal.SLATE)
            if (on) s.px(x0 + k * 4, yy, SfPal.WHITE)
        }
    }

    private fun layer(sprite: SfSprite, x: Float, y: Float, angle: Float, pivotX: Float, pivotY: Float) {
        if (layerCount >= layers.size) return
        val l = layers[layerCount++]
        l.sprite = sprite; l.x = x; l.y = y; l.angle = angle; l.pivotX = pivotX; l.pivotY = pivotY
    }

    /** En haut : le score à gauche, les vies au milieu, le record à droite derrière son étoile, puis la pause. */
    private fun hud(s: SfScreen, w: FlWorld, ox: Int, oy: Int, blink: Boolean) {
        s.rect(ox, oy, Fl.W, Fl.HUD, SfPal.BLACK)
        s.rect(ox, oy + Fl.HUD - 1, Fl.W, 1, SfPal.SLATE)
        if (w.score != scoreN) { scoreN = w.score; scoreS = scoreN.toString() }
        s.text(font, scoreS, ox + 8, oy + 8, SfPal.YELLOW, 0, 2)
        // Les vies : celle qu'on vient de perdre clignote avant de se vider, celle qu'on gagne clignote avant de se remplir.
        val slots = max(Fl.LIVES, w.lives)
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
        s.text(font, bestS, ox + Fl.W - 36, oy + 11, SfPal.PALE, 2)
        s.blit(FlArt.star, ox + Fl.W - 40 - font.width(bestS) - 11, oy + 10)
        s.rect(ox + Fl.W - 22, oy + 8, 4, 13, SfPal.GREY); s.rect(ox + Fl.W - 14, oy + 8, 4, 13, SfPal.GREY)
    }
}
