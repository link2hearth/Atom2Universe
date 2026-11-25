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
import kotlin.math.sqrt

/** Les images du jeu. Toutes sont calculées : aucune planche à charger. */
object FlArt {
    private fun make(w: Int, h: Int, outline: Boolean = true, paint: (PxScreen) -> Unit): PxSprite {
        val s = PxScreen(w, h)
        paint(s)
        val px = s.buf.copyOf(w * h)
        if (outline) {
            // Un liseré noir autour de la forme : elle se détache de n'importe quel fond.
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

    /** Une boule ombrée, la lumière venant d'en haut à gauche. [ramp] va du sombre au clair. */
    private fun globe(s: PxScreen, cx: Float, cy: Float, r: Float, ramp: String) {
        for (y in 0 until s.h) for (x in 0 until s.w) {
            val dx = x - cx; val dy = y - cy
            if (dx * dx + dy * dy > r * r) continue
            val light = -(dx + dy) / (2f * r)
            s.px(x, y, PxPal.of(ramp[when { light > .36f -> 3; light > .02f -> 2; light > -.36f -> 1; else -> 0 }]))
        }
        s.px((cx - r * .42f).roundToInt(), (cy - r * .42f).roundToInt(), PxPal.WHITE)
    }

    const val BALL = 17

    /** L'os des batteurs et des pentes de la crypte. */
    val BONE_BODY = 0xFFB8A888.toInt()
    val BONE_LIGHT = 0xFFEFE6CC.toInt()

    /** La bille telle qu'on la pose dans l'image du jeu, quand elle n'a pas besoin de tourner. */
    val ball = make(BALL, BALL) { s -> globe(s, 8f, 8f, 6.5f, "3456") }

    /**
     * La bille en deux couches, pour qu'on la voie rouler : un corps marqué de deux bandes, qui tourne,
     * et par-dessus un reflet et une ombre qui ne tournent pas, la lumière venant toujours du même côté.
     */
    val ballBody = make(BALL, BALL) { s ->
        s.disc(8f, 8f, 6.5f, PxPal.PALE)
        for (y in 0 until BALL) for (x in 0 until BALL) {
            val dx = x - 8f; val dy = y - 8f
            if (dx * dx + dy * dy > 42.25f) continue
            if (dy > 2.2f || dy < -3.4f) s.px(x, y, PxPal.GREY)
            if (dx > -1f && dx < 1f && dy > -3.4f && dy < 2.2f) s.px(x, y, PxPal.STEEL)
        }
    }
    val ballGloss = make(BALL, BALL, outline = false) { s ->
        for (y in 0 until BALL) for (x in 0 until BALL) {
            val dx = x - 8f; val dy = y - 8f
            val d2 = dx * dx + dy * dy
            if (d2 > 42.25f) continue
            // Ombre en bas à droite, un pixel sur deux : le corps reste lisible dessous.
            if (dx + dy > 5.5f && (x + y) and 1 == 0) s.px(x, y, PxPal.SLATE)
        }
        s.rect(5, 4, 2, 2, PxPal.WHITE); s.px(4, 6, PxPal.WHITE)
    }

    // ═══ Ennemis ══════════════════════════════════════════════════════════════════════════════

    private fun eyes(s: PxScreen, cx: Int, y: Int, gap: Int) {
        s.rect(cx - gap - 2, y, 3, 4, PxPal.WHITE); s.rect(cx + gap, y, 3, 4, PxPal.WHITE)
        s.rect(cx - gap - 1, y + 2, 2, 2, PxPal.BLACK); s.rect(cx + gap, y + 2, 2, 2, PxPal.BLACK)
    }

    /** Le petit : une boule verte à antennes, qui gigote des pattes. */
    private fun small(frame: Int) = make(25, 23) { s ->
        val out = if (frame == 0) 0 else 2
        s.rect(7 - out, 18, 3, 3, PxPal.GREEN); s.rect(15 + out, 18, 3, 3, PxPal.GREEN)
        for (k in 0..2) { s.px(8 - k, 3 - k, PxPal.LIME); s.px(16 + k, 3 - k, PxPal.LIME) }
        s.px(5, 0, PxPal.YELLOW); s.px(19, 0, PxPal.YELLOW)
        globe(s, 12f, 11f, 9f, "defg")
        eyes(s, 12, 8, 2)
        s.rect(11, 15, 3, 1, PxPal.of('d'))
    }
    val smalls = arrayOf(small(0), small(1))

    /** Le costaud : violet, cornu, un seul œil. Il se fissure à chaque coup reçu. */
    private fun big(wounds: Int) = make(31, 31) { s ->
        for (k in 0..5) { s.rect(3 + k, 1 + k, 3, 1, PxPal.CREAM); s.rect(25 - k, 1 + k, 3, 1, PxPal.CREAM) }
        globe(s, 15f, 16f, 13f, "lmno")
        s.rect(8, 8, 15, 2, PxPal.of('l'))
        s.disc(15f, 14f, 4.5f, PxPal.WHITE)
        s.disc(15f, 15f, 2.2f, PxPal.BLACK); s.px(14, 13, PxPal.WHITE)
        s.rect(10, 22, 11, 3, PxPal.BLACK)
        for (k in 0..4) s.px(11 + k * 2, 22, PxPal.WHITE)
        if (wounds >= 1) { s.line(24, 8, 21, 12, PxPal.BLACK); s.line(21, 12, 23, 15, PxPal.BLACK); s.line(21, 12, 19, 12, PxPal.BLACK) }
        if (wounds >= 2) { s.line(5, 17, 9, 19, PxPal.BLACK); s.line(9, 19, 7, 23, PxPal.BLACK); s.line(9, 19, 11, 20, PxPal.BLACK); s.line(17, 4, 16, 8, PxPal.BLACK) }
    }
    val bigs = arrayOf(big(0), big(1), big(2))

    /** Le givreur : un cristal de glace. [lit] : il charge son sort. */
    private fun freezer(lit: Boolean) = make(25, 27) { s ->
        val ramp = if (lit) "jk66" else "ijk6"
        for (y in 0 until 27) for (x in 0 until 25) {
            val dx = x - 12f; val dy = y - 13f
            if (abs(dx) / 10.5f + abs(dy) / 12.5f > 1f) continue
            val light = -(dx + dy) / 22f
            s.px(x, y, PxPal.of(ramp[when { light > .28f -> 3; light > 0f -> 2; light > -.28f -> 1; else -> 0 }]))
        }
        s.line(12, 2, 12, 7, PxPal.WHITE); s.line(4, 13, 7, 13, PxPal.of(ramp[3]))
        s.rect(8, 11, 3, 3, PxPal.WHITE); s.rect(14, 11, 3, 3, PxPal.WHITE)
        s.rect(9, 12, 2, 2, PxPal.BLACK); s.rect(14, 12, 2, 2, PxPal.BLACK)
        s.rect(10, 17, 5, 1, PxPal.DEEP)
    }
    val freezers = arrayOf(freezer(false), freezer(true))

    private fun bolt(core: Int, mid: Int, rim: Int) = make(11, 11) { s ->
        for (y in 0 until 11) for (x in 0 until 11) {
            val d = abs(x - 5) + abs(y - 5)
            if (d <= 4) s.px(x, y, if (d <= 1) core else if (d <= 3) mid else rim)
        }
    }

    /** Le sort en vol : givre, batteur raccourci, batteur écarté, trappe. */
    val bolts = arrayOf(
        bolt(PxPal.WHITE, PxPal.CYAN, PxPal.SKY), bolt(PxPal.WHITE, PxPal.AQUA, PxPal.TEAL),
        bolt(PxPal.CREAM, PxPal.ORANGE, PxPal.RED), bolt(PxPal.of('s'), PxPal.of('r'), PxPal.of('q'))
    )
    /** La couleur de l'anneau qui se resserre sur un lanceur, selon son sort (le dernier : le soin), et celle de la traînée du sort. */
    val SPELL_COLOR = intArrayOf(PxPal.CYAN, PxPal.AQUA, PxPal.ORANGE, PxPal.of('r'), PxPal.LIME)

    /** Un bonus qui tombe : une bulle, et dedans ce qu'il donne. [bonus] : multibille, bille de feu, barrière. */
    private fun drop(bonus: Int, rim: Int) = make(17, 17) { s ->
        s.disc(8f, 8f, 7f, rim)
        when (bonus) {
            0 -> {
                s.disc(8f, 8f, 5.6f, PxPal.BLUE); s.disc(8f, 8f, 5f, PxPal.CYAN)
                s.disc(6f, 9f, 2f, PxPal.WHITE); s.disc(10.5f, 7f, 2f, PxPal.WHITE)
                s.px(6, 10, PxPal.GREY); s.px(11, 8, PxPal.GREY)
            }
            1 -> {
                s.disc(8f, 8f, 5.6f, PxPal.MAROON); s.disc(8f, 8f, 5f, PxPal.RED)
                s.disc(8f, 10f, 3f, PxPal.ORANGE); s.rect(7, 4, 3, 4, PxPal.ORANGE); s.px(8, 3, PxPal.ORANGE)
                s.disc(8f, 10f, 1.6f, PxPal.YELLOW); s.px(8, 7, PxPal.YELLOW)
            }
            else -> {
                s.disc(8f, 8f, 5.6f, PxPal.of('d')); s.disc(8f, 8f, 5f, PxPal.GREEN)
                s.rect(4, 9, 9, 2, PxPal.WHITE); s.rect(7, 5, 3, 3, PxPal.of('g')); s.px(8, 4, PxPal.of('g'))
            }
        }
    }
    val drops = Array(3) { b -> arrayOf(drop(b, PxPal.WHITE), drop(b, PxPal.YELLOW)) }

    /** La bille de feu. */
    val fireBall = make(BALL, BALL) { s -> globe(s, 8f, 8f, 6.5f, "89ab") }

    /** Une vie, dans le bandeau du haut : pleine, puis vide. */
    val life = make(11, 11) { s -> globe(s, 5f, 5f, 4f, "3456") }
    val lifeGone = make(11, 11, outline = false) { s -> s.ring(5f, 5f, 4f, PxPal.SLATE) }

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
        s.disc(7f, 7f, 2f, PxPal.WHITE); s.px(7, 7, PxPal.GREY)
    }

    private val flipperCache = HashMap<Int, PxSprite>()

    /**
     * Le batteur couché vers la droite, long de [len] : celui de gauche ([side] 0) ou celui de droite
     * (retourné, pour que le reflet reste dessus), pris dans la glace ou non, dans la matière du monde [world]
     * (os, bois, corail, laiton, chrome).
     */
    fun flipper(side: Int, len: Float, iced: Boolean, world: Int = FlTable.CRYPT): PxSprite {
        val l = len.roundToInt().coerceIn(20, Fl.FLIP_L.toInt())
        return flipperCache.getOrPut(((l * FlTable.WORLDS + world) * 2 + side) * 2 + if (iced) 1 else 0) {
            if (iced) flipper(side == 1, l.toFloat(), PxPal.SKY, PxPal.WHITE, PxPal.BLUE)
            else flipper(side == 1, l.toFloat(), FLIP_BODY[world], FLIP_TOP[world], FLIP_UNDER[world])
        }
    }

    /** La matière des batteurs de chaque monde : le corps, le reflet dessus, l'ombre dessous. */
    val FLIP_BODY = intArrayOf(BONE_BODY, 0xFF8A5A34.toInt(), 0xFFD8686A.toInt(), 0xFFB07A2A.toInt(), 0xFF8AA0B8.toInt())
    val FLIP_TOP = intArrayOf(BONE_LIGHT, 0xFFC99560.toInt(), 0xFFFFC0A8.toInt(), 0xFFF2C860.toInt(), 0xFFEAF4FF.toInt())
    val FLIP_UNDER = intArrayOf(PxPal.of('r'), 0xFF4A2E1A.toInt(), 0xFF8A3040.toInt(), 0xFF5A3A10.toInt(), 0xFF3A4A60.toInt())

    // ═══ Les cibles des murs (celles de la Crypte sont des stèles du pack, celles de la Forge des cristaux) ═════════

    /** Une souche du Sous-bois : un tronc court, ses cernes sur le dessus, une pousse. */
    val stump = make(14, 22) { s ->
        s.rect(2, 6, 10, 15, 0xFF5A3820.toInt())
        for (y in 6 until 21) { s.px(4, y, 0xFF7A5030.toInt()); s.px(8, y, 0xFF7A5030.toInt()); if (y and 3 == 0) s.px(10, y, 0xFF3A2414.toInt()) }
        s.ellipse(7f, 6f, 5f, 2.2f, 0xFFC09060.toInt())
        s.ellipse(7f, 6f, 3f, 1.2f, 0xFF8A6038.toInt())
        s.px(7, 6, 0xFFC09060.toInt())
        s.rect(1, 20, 12, 2, 0xFF3A2414.toInt())
        s.line(10, 4, 11, 0, PxPal.GREEN); s.px(12, 0, PxPal.LIME); s.px(10, 1, PxPal.LIME)
    }

    /** Une coquille des Abysses, dressée : un éventail strié, rose et crème. */
    val shell = make(14, 20) { s ->
        for (y in 0 until 20) for (x in 0 until 14) {
            val dx = x - 6.5f; val dy = y - 15f
            if (dy > 2f || dx * dx + dy * dy > 15f * 15f * .3f) continue
            val rib = ((kotlin.math.atan2(dx, -dy) + 1.6f) * 3.2f).toInt() and 1
            s.px(x, y, if (rib == 0) 0xFFF2C8B0.toInt() else 0xFFD88A90.toInt())
        }
        s.rect(4, 17, 6, 3, 0xFFB06070.toInt()); s.rect(5, 16, 4, 1, 0xFFF2C8B0.toInt())
        s.px(4, 4, PxPal.WHITE)
    }

    /** Une balise du Cosmos : une plaque de métal et sa lampe, allumée ou éteinte. */
    private fun beacon(on: Boolean) = make(12, 22) { s ->
        s.rect(1, 3, 10, 18, 0xFF3A4A60.toInt())
        s.rect(2, 4, 8, 16, 0xFF5A6E88.toInt())
        for (y in 8..18 step 3) s.rect(3, y, 6, 1, 0xFF2A3446.toInt())
        s.rect(4, 0, 4, 4, if (on) PxPal.CYAN else 0xFF2A3446.toInt())
        if (on) s.px(5, 1, PxPal.WHITE)
    }
    val beacons = arrayOf(beacon(false), beacon(true))

    val star = make(9, 9) { s ->
        s.rect(4, 0, 1, 9, PxPal.YELLOW); s.rect(0, 4, 9, 1, PxPal.YELLOW); s.rect(3, 3, 3, 3, PxPal.CREAM)
        s.px(2, 2, PxPal.ORANGE); s.px(6, 2, PxPal.ORANGE); s.px(2, 6, PxPal.ORANGE); s.px(6, 6, PxPal.ORANGE)
    }

    /** Un trait épais aux bouts ronds, dont le rayon peut changer d'un bout à l'autre. */
    fun capsule(s: PxScreen, x0: Float, y0: Float, x1: Float, y1: Float, r0: Float, r1: Float, c: Int) {
        val dx = x1 - x0; val dy = y1 - y0
        val n = max(1, (sqrt(dx * dx + dy * dy) * 1.5f).toInt())
        for (i in 0..n) { val t = i / n.toFloat(); s.disc(x0 + dx * t, y0 + dy * t, r0 + (r1 - r0) * t, c) }
    }
}
