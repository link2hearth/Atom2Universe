package com.Atom2Universe.app.games.coinpusher

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Tas dessinés (04/12, d'après les 118 parties de Coin Pusher Casino lues dans ses fichiers) : une même forme de
 * machine revient avec des tas différents. Chaque surface (plateau d'un étage, dessus d'un pousseur) reçoit un lit
 * de pièces, et des piles de pièces dessinent une figure (anneau, cœur, étoile…). Les piles dorment jusqu'à ce
 * qu'une pièce les touche. Rien n'est posé là où un pousseur étiré ou le mur qui racle un pousseur atteindrait.
 */

/** Lit de pièces d'une surface : rien, une à trois couches à plat, ou deux ou trois couches en vrac (tassées au départ). */
enum class CpBed(val flat: Int, val heap: Int) {
    NONE(0, 0), FLAT(1, 0), FLAT2(2, 0), FLAT3(3, 0), HEAP2(0, 2), HEAP3(0, 3)
}

/** Figures de piles. Points en « pas » (un pas = une pile et un rien d'air), x vers la droite, z vers le joueur. */
enum class CpMotif {
    RING, TARGET, CROSS, SALTIRE, HEART, STAR, DIAMOND, PYRAMID, ARROW, SPIRAL, SMILEY, ATOM, SEVENS,
    ROWS, DOTS, WAVE, CHEVRONS, CROWN, COLUMNS;

    /** Points (x, z, facteur de hauteur) pour une figure de taille [s] (en pas : rayon, demi-largeur…). */
    fun points(s: Float): List<FloatArray> {
        val pts = ArrayList<FloatArray>()
        fun add(x: Float, z: Float, h: Float = 1f) { pts += floatArrayOf(x, z, h) }
        // Pièces le long d'un tracé, une tous les pas (au plus près), sommets compris.
        fun trace(path: List<FloatArray>, closed: Boolean, h: Float = 1f) {
            val segs = if (closed) path.indices.map { path[it] to path[(it + 1) % path.size] }
                else (0 until path.size - 1).map { path[it] to path[it + 1] }
            for ((a, b) in segs) {
                val len = hypot(b[0] - a[0], b[1] - a[1])
                // Une pile au plus tous les 0,975 pas (deux piles voisines ne se touchent pas encore).
                val n = max(1, floor(len / .975f).toInt())
                for (k in 0 until n) add(a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n, h)
            }
            if (!closed) path.last().let { add(it[0], it[1], h) }
        }
        // Courbe donnée point par point (fine) : rééchantillonnée tous les pas le long de sa longueur.
        fun curve(xs: FloatArray, zs: FloatArray, h: Float = 1f) {
            var acc = 1f
            for (i in xs.indices) {
                if (i > 0) acc += hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1])
                if (acc >= 1f) { add(xs[i], zs[i], h); acc = 0f }
            }
        }
        fun circle(r: Float, cx: Float = 0f, cz: Float = 0f, h: Float = 1f) {
            val n = max(6, floor(2 * PI * r).toInt())
            for (k in 0 until n) { val a = 2 * PI * k / n; add(cx + r * cos(a).toFloat(), cz + r * sin(a).toFloat(), h) }
        }
        fun pt(x: Float, z: Float) = floatArrayOf(x, z)
        when (this) {
            RING -> circle(s)
            TARGET -> { circle(s); if (s >= 3.2f) circle(s - 1.6f, h = 1.2f); add(0f, 0f, 1.8f) }
            CROSS -> { add(0f, 0f, 1.5f); for (k in 1..s.roundToInt()) { add(k.toFloat(), 0f); add(-k.toFloat(), 0f); add(0f, k.toFloat()); add(0f, -k.toFloat()) } }
            SALTIRE -> { add(0f, 0f, 1.5f); for (k in 1..s.roundToInt()) for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1)) add(sx * k * .75f, sz * k * .75f) }
            HEART -> {
                // Pointe vers le joueur, lobes au fond.
                val n = 400
                val k = s / 17f
                curve(FloatArray(n) { val t = 2 * PI * it / n; (16 * sin(t).let { it * it * it } * k).toFloat() },
                    FloatArray(n) { val t = 2 * PI * it / n; (-(13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) * k).toFloat() })
                add(0f, -s * .05f, 1.6f)
            }
            STAR -> {
                val v = (0 until 10).map { i -> val r = if (i % 2 == 0) s else s * .45f; val a = -PI / 2 + PI * i / 5; pt(r * cos(a).toFloat(), r * sin(a).toFloat()) }
                trace(v, true); add(0f, 0f, 1.6f)
            }
            DIAMOND -> { trace(listOf(pt(0f, -s), pt(s * .8f, 0f), pt(0f, s), pt(-s * .8f, 0f)), true); add(0f, 0f, 1.5f) }
            PYRAMID -> {
                // Triangle plein, pointe au fond ; les piles montent vers la pointe.
                val rows = max(2, s.roundToInt())
                for (j in 0 until rows) for (i in 0..j) add((i - j / 2f), -rows * .43f + j * .87f, 1f + (rows - 1 - j) * .25f)
            }
            ARROW -> {
                // Flèche vers le joueur : tige puis pointe.
                for (k in 0..s.roundToInt()) add(0f, -s + k)
                for (k in 1..max(2, (s * .6f).roundToInt())) { add(-k * .8f, s - k * .8f); add(k * .8f, s - k * .8f) }
            }
            SPIRAL -> {
                val n = 600; val turns = s / 1.15f
                curve(FloatArray(n) { val t = 2 * PI * turns * it / n; (1.15f * t / (2 * PI) * cos(t)).toFloat() },
                    FloatArray(n) { val t = 2 * PI * turns * it / n; (1.15f * t / (2 * PI) * sin(t)).toFloat() })
            }
            SMILEY -> {
                circle(s)
                add(-s * .38f, -s * .3f, 1.5f); add(s * .38f, -s * .3f, 1.5f)
                val m = s * .55f; val n = max(3, floor(PI * .6 * m).toInt())
                for (k in 0..n) { val a = PI * .2 + PI * .6 * k / n; add(m * cos(a).toFloat(), m * sin(a).toFloat() + s * .05f) }
            }
            ATOM -> {
                // Noyau (une pile haute, six autour) et deux orbites larges qui se croisent : [s] = demi-largeur.
                add(0f, 0f, 1.6f)
                for (k in 0 until 6) add(1.05f * cos(PI * k / 3).toFloat(), 1.05f * sin(PI * k / 3).toFloat(), 1.3f)
                for (phi in doubleArrayOf(-.33, .33)) {
                    val n = 600; val b = s * .3f
                    curve(FloatArray(n) { val t = 2 * PI * it / n; (s * cos(t) * cos(phi) - b * sin(t) * sin(phi)).toFloat() },
                        FloatArray(n) { val t = 2 * PI * it / n; (s * cos(t) * sin(phi) + b * sin(t) * cos(phi)).toFloat() })
                }
            }
            SEVENS -> {
                // « 777 », chiffres de 3 × 5 pas.
                val seven = listOf("###", "..#", ".#.", ".#.", ".#.")
                for (d in -1..1) for ((j, line) in seven.withIndex()) for ((i, ch) in line.withIndex())
                    if (ch == '#') add(d * 4.2f + (i - 1) * 1.05f, (j - 2) * 1.05f)
            }
            ROWS -> {
                // Rangées serrées sur toute la largeur (coupées par les bords), [s] rangées.
                val n = max(1, s.roundToInt())
                for (j in 0 until n) { var x = -40f + (j % 2) * .5f; while (x <= 40f) { add(x, (j - (n - 1) / 2f) * 2f); x += 1.05f } }
            }
            DOTS -> {
                // Damier de piles espacées sur toute la surface.
                for (j in -20..20) { var x = -40f + (if (j % 2 != 0) 1.25f else 0f); while (x <= 40f) { add(x, j * 1.8f); x += 2.5f } }
            }
            WAVE -> {
                val n = 1200
                curve(FloatArray(n) { -40f + 80f * it / n }, FloatArray(n) { (s * sin((-40f + 80f * it / n) / 2.2f)) })
            }
            CHEVRONS -> {
                // Chevrons qui pointent vers le joueur, côte à côte.
                for (c in -5..5) for (k in 0..3) { add(c * 4.6f - k * .8f, k * .8f - 1.2f); if (k > 0) add(c * 4.6f + k * .8f, k * .8f - 1.2f) }
            }
            CROWN -> {
                val w = s
                var x = -w; while (x <= w + .01f) { add(x, s * .5f); x += 1.05f }
                for (p in intArrayOf(-2, -1, 0, 1, 2)) {
                    val px = p * w / 2; val tall = if (p == 0) 3 else if (abs(p) == 2) 2 else 1
                    for (k in 1..tall) add(px, s * .5f - k * 1.05f, 1f + k * .25f)
                }
            }
            COLUMNS -> {
                // Colonnes de piles dans le sens de la poussée, toutes les [s] pas.
                var x = -40f + s / 2; while (x <= 40f) { for (j in -12..12) add(x, j * 1.05f); x += s }
            }
        }
        // Deux points trop proches (croisements, bouts de tracés) : un seul.
        val out = ArrayList<FloatArray>()
        for (p in pts) if (out.none { (it[0] - p[0]) * (it[0] - p[0]) + (it[1] - p[1]) * (it[1] - p[1]) < .9f * .9f }) out += p
        return out
    }
}

/**
 * Figure de piles posée sur une surface : plateau de l'étage [tier] (0 = celui du bas) ou dessus de son pousseur
 * ([deck]). Centre en ([u], [v]) : u de -1 (gauche) à 1 (droite), v de 0 (fond de la zone libre) à 1 (devant).
 * [n] pièces par pile (fois le facteur de hauteur du point), de type [type] (0 or, 1 argent, 2 cuivre, ou un jeton).
 */
class CpFig(val motif: CpMotif, val size: Float, val tier: Int = 0, val deck: Boolean = false,
            val u: Float = 0f, val v: Float = .5f, val n: Int = 6, val type: Int = 0)

/**
 * Un tas de départ : lit du plateau du bas, des plateaux du haut, du dessus des pousseurs ; type des pièces des lits
 * (-1 = mélange) ; figures ; nombre de gros objets posés sur le plateau du bas.
 */
class CpPattern(val ground: CpBed = CpBed.FLAT2, val upper: CpBed = CpBed.FLAT2, val decks: CpBed = CpBed.FLAT,
                val bedType: Int = -1, val figs: List<CpFig> = emptyList(), val items: Int = 2)

/**
 * Les tas des tables dessinées (une même forme de machine revient avec plusieurs d'entre eux). Les piles se dressent sur
 * le lit (à plat) ; pas de figure sur un lit en vrac, qui s'étale en se posant.
 */
object CpPatterns {
    private const val GOLD = 0
    private const val SILVER = 1
    private const val COPPER = 2

    // Un étage, côtés en pente.
    val RINGS = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.RING, 2f, u = -.55f, v = .45f, n = 10), CpFig(CpMotif.RING, 2f, u = .55f, v = .45f, n = 10),
        CpFig(CpMotif.ROWS, 1f, deck = true, n = 7, type = COPPER)))
    val HEART = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.HEART, 3.3f, v = .5f, n = 11, type = COPPER),
        CpFig(CpMotif.DOTS, 0f, deck = true, n = 8, type = GOLD)))
    val SEVENS = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = COPPER, figs = listOf(
        CpFig(CpMotif.SEVENS, 0f, v = .5f, n = 10, type = GOLD),
        CpFig(CpMotif.ROWS, 1f, deck = true, n = 6, type = CoinDims.CHIP_GREEN)), items = 1)
    val STAR = CpPattern(CpBed.FLAT3, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.STAR, 2.9f, v = .52f, n = 10, type = GOLD),
        CpFig(CpMotif.ROWS, 1f, deck = true, n = 6, type = SILVER)))

    // Grande table.
    val ATOM = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.ATOM, 7.2f, v = .5f, n = 9, type = GOLD),
        CpFig(CpMotif.ROWS, 1f, deck = true, n = 7, type = COPPER)), items = 3)
    val SMILEY = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.SMILEY, 2.7f, v = .5f, n = 10, type = GOLD),
        CpFig(CpMotif.RING, 1.2f, u = -.8f, v = .45f, n = 7, type = COPPER), CpFig(CpMotif.RING, 1.2f, u = .8f, v = .45f, n = 7, type = COPPER)), items = 3)
    val PYRAMID = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = COPPER, figs = listOf(
        CpFig(CpMotif.PYRAMID, 6f, v = .5f, n = 7, type = GOLD),
        CpFig(CpMotif.DOTS, 0f, deck = true, n = 6, type = CoinDims.CHIP_TEAL)), items = 3)

    // Deux étages.
    val GOLD_RUSH = CpPattern(CpBed.HEAP3, upper = CpBed.HEAP2, decks = CpBed.FLAT2, bedType = GOLD, figs = listOf(
        CpFig(CpMotif.ROWS, 1f, tier = 0, deck = true, n = 8, type = SILVER),
        CpFig(CpMotif.ROWS, 1f, tier = 1, deck = true, n = 8, type = COPPER)))
    val DIAMONDS = CpPattern(CpBed.FLAT2, upper = CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.DIAMOND, 1.6f, u = -.62f, n = 9, type = GOLD), CpFig(CpMotif.DIAMOND, 1.6f, n = 9, type = COPPER),
        CpFig(CpMotif.DIAMOND, 1.6f, u = .62f, n = 9, type = GOLD),
        CpFig(CpMotif.DOTS, 0f, tier = 1, n = 7, type = GOLD)))
    val CHEVRONS = CpPattern(CpBed.FLAT2, upper = CpBed.FLAT2, decks = CpBed.FLAT2, bedType = COPPER, figs = listOf(
        CpFig(CpMotif.CHEVRONS, 0f, v = .5f, n = 9, type = GOLD),
        CpFig(CpMotif.ROWS, 1f, tier = 1, n = 7, type = SILVER),
        CpFig(CpMotif.ROWS, 1f, tier = 1, deck = true, n = 7, type = GOLD)))

    // Trois étages.
    val STAIRCASE = CpPattern(CpBed.FLAT2, upper = CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.ROWS, 1f, tier = 0, deck = true, n = 6, type = GOLD),
        CpFig(CpMotif.ROWS, 1f, tier = 1, deck = true, n = 8, type = COPPER),
        CpFig(CpMotif.ROWS, 1f, tier = 2, deck = true, n = 10, type = GOLD),
        CpFig(CpMotif.CROWN, 3f, v = .5f, n = 8, type = GOLD)))
    val CASCADE = CpPattern(CpBed.HEAP3, upper = CpBed.FLAT2, decks = CpBed.FLAT2, bedType = -1, figs = listOf(
        CpFig(CpMotif.WAVE, .8f, tier = 1, n = 8, type = GOLD),
        CpFig(CpMotif.DOTS, 0f, tier = 2, n = 9, type = COPPER),
        CpFig(CpMotif.ROWS, 1f, tier = 2, deck = true, n = 8, type = SILVER)))

    // Manège : la figure tourne avec le plateau.
    val WINDMILL = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.CROSS, 2f, v = .5f, n = 10, type = GOLD),
        CpFig(CpMotif.ROWS, 1f, deck = true, n = 7, type = COPPER)))
    val BIG_WHEEL = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = COPPER, figs = listOf(
        CpFig(CpMotif.TARGET, 2f, v = .5f, n = 9, type = GOLD),
        CpFig(CpMotif.ROWS, 1f, deck = true, n = 7, type = SILVER)))

    // Couloirs : une cible (rond de piles et une haute au milieu) dans chaque couloir.
    val ALLEYS = CpPattern(CpBed.FLAT2, decks = CpBed.FLAT2, bedType = SILVER, figs = listOf(
        CpFig(CpMotif.TARGET, 1f, u = -.75f, v = .45f, n = 9, type = GOLD), CpFig(CpMotif.TARGET, 1f, u = -.25f, v = .45f, n = 9, type = COPPER),
        CpFig(CpMotif.TARGET, 1f, u = .25f, v = .45f, n = 9, type = GOLD), CpFig(CpMotif.TARGET, 1f, u = .75f, v = .45f, n = 9, type = COPPER),
        CpFig(CpMotif.ROWS, 1f, deck = true, n = 7, type = GOLD)))
}

/** Petit utilitaire : distance au carré. */
internal fun d2(ax: Float, az: Float, bx: Float, bz: Float) = (ax - bx) * (ax - bx) + (az - bz) * (az - bz)

/** Rayon de la pièce de ce type (jetons plus larges). */
internal fun stackRadius(type: Int, r: Float, chipScale: Float) = if (CoinDims.isChip(type)) r * chipScale else r
