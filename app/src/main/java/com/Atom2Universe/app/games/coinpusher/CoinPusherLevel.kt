package com.Atom2Universe.app.games.coinpusher

import com.Atom2Universe.app.R
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Unités : une pièce classique fait 1 de diamètre (rayon 0.5), soit environ 40 fois la taille réelle.
 * Axe Z vers le joueur : les pièces gagnées tombent devant (z > frontZ), X = largeur, Y = haut.
 */
object CoinDims {
    const val RADIUS = .5f
    const val HALF_HEIGHT = .075f
    const val GRAVITY = 390f
    const val KILL_Y = -4f
}

/** Boîte axée : centre, demi-tailles, couleur (ARGB) et frottement. [hidden] : physique seule (vitre). */
data class CpBox(val cx: Float, val cy: Float, val cz: Float,
                 val hx: Float, val hy: Float, val hz: Float,
                 val color: Int, val friction: Float = .3f, val glow: Float = 0f, val hidden: Boolean = false,
                 /** Rotation autour de X (radians), pour le dessin seulement. */
                 val rotX: Float = 0f)

data class CpPusher(val box: CpBox, val ax: Float, val ay: Float, val az: Float,
                    val stroke: Float, val period: Float, val phase: Float = 0f, val spin: Float = 0f)

data class CpCoin(val x: Float, val y: Float, val z: Float,
                  val qx: Float = 0f, val qy: Float = 0f, val qz: Float = 0f, val qw: Float = 1f,
                  val type: Int = 0)

/**
 * Planche vitrée au-dessus du pousseur du haut : la pièce y descend sur la tranche, entre le fond ([zFace])
 * et une vitre, puis sort par le bas sur le pousseur. Les pièces n'y dorment jamais.
 */
data class CpBoard(val halfWidth: Float, val yBottom: Float, val yTop: Float, val zFace: Float, val gap: Float,
                   val entryY: Float, val gravityFactor: Float = 1f) {
    val zMid get() = zFace + gap / 2
}

class CpLevel(
    val halfWidth: Float,
    val frontZ: Float,
    val backZ: Float,
    val dropZ: Float,
    val dropY: Float,
    val aimY: Float,
    /** Boîtes qui ont une physique. */
    val solids: List<CpBox>,
    /** Boîtes seulement dessinées (caisson, éclairages). */
    val decor: List<CpBox>,
    val pushers: List<CpPusher>,
    val coins: List<CpCoin>,
    /** Tas déjà au repos (fabriqué au banc) : les pièces démarrent endormies, sans tassement. */
    val settled: Boolean = false,
    /** Rayon des pièces de cette machine (épaisseur commune : CoinDims.HALF_HEIGHT). */
    val coinRadius: Float = CoinDims.RADIUS,
    /** Côtés du prisme qui sert de forme physique (plus = plus rond, plus cher). */
    val hullSides: Int = 16,
    val board: CpBoard? = null,
    /** Point le plus haut de la machine (cadrage de la caméra). */
    val topY: Float = 6f,
) {
    fun boxesArray(): FloatArray = FloatArray(solids.size * 7).also { a ->
        solids.forEachIndexed { i, b ->
            val o = i * 7
            a[o] = b.cx; a[o + 1] = b.cy; a[o + 2] = b.cz
            a[o + 3] = b.hx; a[o + 4] = b.hy; a[o + 5] = b.hz; a[o + 6] = b.friction
        }
    }

    fun pushersArray(): FloatArray = FloatArray(pushers.size * 14).also { a ->
        pushers.forEachIndexed { i, p ->
            val o = i * 14; val b = p.box
            a[o] = b.cx; a[o + 1] = b.cy; a[o + 2] = b.cz
            a[o + 3] = b.hx; a[o + 4] = b.hy; a[o + 5] = b.hz
            a[o + 6] = p.ax; a[o + 7] = p.ay; a[o + 8] = p.az
            a[o + 9] = p.stroke; a[o + 10] = p.period; a[o + 11] = p.phase; a[o + 12] = p.spin
            a[o + 13] = b.friction
        }
    }

    fun paramsArray() = floatArrayOf(CoinDims.GRAVITY, coinRadius, CoinDims.HALF_HEIGHT,
        frontZ, halfWidth, CoinDims.KILL_Y, hullSides.toFloat(), LIP_LENGTH, LIP_ANGLE)

    companion object {
        /** Rebord à l'avant du dessus des pousseurs : plaque qui monte vers le bord et retient les pièces. */
        const val LIP_LENGTH = .6f
        const val LIP_ANGLE = .21f
        /** Pousseurs un peu glissants. */
        const val PUSHER_FRICTION = .2f
    }

    /** Zone de la planche pour la physique : x0 x1 y0 y1 z0 z1 facteur de pesanteur (vide si pas de planche). */
    fun boardArray(): FloatArray = board?.let { b ->
        floatArrayOf(-b.halfWidth, b.halfWidth, b.yBottom, b.yTop + 1f, b.zFace - .05f, b.zFace + b.gap + .05f, b.gravityFactor)
    } ?: FloatArray(0)
}

/**
 * Un étage : pousseur de hauteur [pusherH] qui avance de [stroke] (tous en même temps, [CpLevels.PERIOD]), devant lui un plateau
 * de [field] de profondeur (pousseur reculé). [split] = pousseur coupé en N morceaux en décalé.
 */
data class CpTier(val pusherH: Float, val stroke: Float, val field: Float, val split: Int = 1)

/** Les machines proposées dans la liste déroulante. [pileAsset] : tas de départ fabriqué au banc. */
// hullSides : 64 = presque rond (les pièces ne tiennent plus debout sur une face), mais trop cher pour un gros tas.
// halfWidth : demi-largeur du plateau du bas ; chaque étage au-dessus est plus étroit de [CpLevels.CONE_STEP] (en cône).
enum class CpMachine(val id: String, val labelRes: Int, val pileAsset: String?, val coinRadius: Float, val hullSides: Int,
                     val tiers: List<CpTier>, val pachinko: Boolean, val halfWidth: Float = 10.5f) {
    CLASSIC("classic", R.string.coinpusher_machine_classic, "coinpusher/classic_pile.txt", CoinDims.RADIUS, 16,
        listOf(CpLevels.GROUND), false, halfWidth = 8f),
    BIG_COINS("big", R.string.coinpusher_machine_big, null, .75f, 64,
        listOf(CpLevels.GROUND), true),
    TWO_TIERS("two", R.string.coinpusher_machine_two_tiers, null, .75f, 64,
        listOf(CpLevels.GROUND, CpTier(pusherH = CpLevels.PUSHER_H, stroke = 3.2f, field = 7.5f)), true),
    THREE_TIERS("three", R.string.coinpusher_machine_three_tiers, null, .75f, 64,
        listOf(CpLevels.GROUND, CpTier(pusherH = CpLevels.PUSHER_H, stroke = 3.2f, field = 7f),
            CpTier(pusherH = CpLevels.PUSHER_H, stroke = 2.6f, field = 6.5f, split = 2)), true);

    companion object {
        fun from(id: String?) = entries.firstOrNull { it.id == id } ?: BIG_COINS
    }
}

object CpLevels {
    private const val FLOOR = 0xFF1B2A3A.toInt()
    private const val SHELF = 0xFF223B55.toInt()
    private const val WALL = 0xFF16A3A0.toInt()
    private const val PUSHER = 0xFFC9CED6.toInt()
    private const val BACK = 0xFF27466B.toInt()
    private const val BOARD = 0xFF1A2E4A.toInt()
    private const val CABINET = 0xFF0F1C2B.toInt()
    private const val LED = 0xFFFFF2C8.toInt()
    private const val RED = 0xFFE5484D.toInt()
    private const val CHROME = 0xFFB8C2CF.toInt()
    private const val GLASS = 0xFFCFE8FF.toInt()

    /** Étage du bas, commun à toutes les machines (le tas big_pile.txt du banc a été fait dessus). */
    /** Chaque étage est plus étroit que celui du dessous de 2 × CONE_STEP. */
    const val CONE_STEP = 1.5f

    /** Hauteur du pousseur du bas quand le tas de la Classique a été fait. */
    private const val PILE_PUSHER_H = 1.2f

    /** Hauteur de tous les pousseurs : celle des marches entre étages (une pièce debout + 0,2). */
    const val PUSHER_H = 1.7f

    /** Aller-retour des pousseurs (s) : tous synchronisés. */
    const val PERIOD = 4.6f

    /**
     * Avance du pousseur au temps 0 pour un décalage [phase] (même formule que pusherOffset dans coinpusher_core.h,
     * part « en triangle » 0,8 ; le coup sec des bouts ne tombe pas sur les décalages utilisés).
     */
    fun startOffset(stroke: Float, phase: Float): Float {
        val f = phase - kotlin.math.floor(phase)
        val smooth = .5f * (1f - cos(phase * 2f * Math.PI.toFloat()))
        val tri = 1f - kotlin.math.abs(1f - 2f * f)
        return stroke * (smooth + (tri - smooth) * .8f)
    }

    val GROUND = CpTier(pusherH = PUSHER_H, stroke = 4f, field = 11.5f)

    /**
     * Tas « joué » fabriqué par le banc natif (coinpusher_bench … pile) : une ligne par pièce,
     * x y z qx qy qz qw type. Fabriqué avec le pousseur reculé, comme au lancement.
     */
    fun parsePile(text: String): List<CpCoin> = text.lineSequence().mapNotNull { line ->
        val f = line.trim().split(' ').filter { it.isNotEmpty() }
        if (f.size < 8) null
        else CpCoin(f[0].toFloat(), f[1].toFloat(), f[2].toFloat(), f[3].toFloat(), f[4].toFloat(),
            f[5].toFloat(), f[6].toFloat(), f[7].toInt())
    }.toList()

    /**
     * Étages empilés vers l'arrière : chaque étage est une marche plus haute, posée au-dessus du pousseur
     * de l'étage d'en dessous (elle racle les pièces posées sur lui) ; les pièces poussées du bord d'un étage
     * tombent sur le pousseur de l'étage du dessous. Le plateau du bas donne sur le bac (pièces gagnées).
     * [pile] = tas fabriqué au banc (étage du bas seulement), sinon tas éparpillé.
     */
    fun build(machine: CpMachine, seed: Int = Random.nextInt(), pile: List<CpCoin>? = null, withTowers: Boolean = true): CpLevel {
        val r = machine.coinRadius
        val rnd = Random(seed)
        val hw = machine.halfWidth
        val front = 6f
        val sideOpenZ = 3.5f           // les côtés s'ouvrent ici : pièces perdues
        // Marche entre deux étages : chaque chute de pièce fait au moins la hauteur d'une pièce debout.
        val shelfThick = 2 * r + .2f
        val behindWall = 3.5f          // du mur racleur au pousseur reculé : là où tombent les pièces

        // Géométrie de chaque étage.
        class T(val spec: CpTier, val floorY: Float, val edgeZ: Float, val pusherFront: Float, val wallFace: Float, val hw: Float) {
            val pusherTop get() = floorY + spec.pusherH
            val depth get() = spec.stroke + behindWall + 2f
        }
        val tiers = ArrayList<T>()
        machine.tiers.forEachIndexed { i, spec ->
            val prev = tiers.lastOrNull()
            val floorY = if (prev == null) 0f else prev.pusherTop + .07f + shelfThick
            val edge = prev?.wallFace ?: front
            val pf = if (prev == null) -5.5f else edge - spec.field
            tiers += T(spec, floorY, edge, pf, pf - behindWall, hw - i * CONE_STEP)
        }
        val top = tiers.last()
        val back = minOf(tiers.minOf { it.pusherFront - it.depth } - .4f, top.wallFace - 4f)

        // Planche vitrée au-dessus du pousseur du haut : la pièce y descend sur la tranche, entre le fond et la vitre.
        val board: CpBoard? = if (machine.pachinko) {
            // Fente un peu plus large qu'une pièce : celle qui arrive en bas a la place de basculer pour sortir.
            val gap = CoinDims.HALF_HEIGHT * 2 + .25f
            // Bas de la vitre un poil plus bas qu'une pièce debout sur le pousseur.
            val yBottom = top.pusherTop + 2 * r - .08f
            val yTop = yBottom + 2 * r + 2.2f
            CpBoard(top.hw, yBottom, yTop, top.wallFace, gap, entryY = yTop - r - .15f)
        } else null

        val wallTop = board?.let { it.yTop + .5f } ?: (top.pusherTop + 4.3f)
        val solids = mutableListOf<CpBox>()
        val decor = mutableListOf<CpBox>()
        val pushers = mutableListOf<CpPusher>()

        // Plateau du bas.
        val floorLen = front - back
        solids += CpBox(0f, -.5f, (front + back) / 2, hw + .6f, .5f, floorLen / 2, FLOOR, .28f)
        // Marches des étages : du dessus du pousseur de l'étage d'en dessous jusqu'au plateau de l'étage.
        for (i in 1 until tiers.size) {
            val t = tiers[i]; val below = tiers[i - 1]
            // Sans jeu au-dessus du pousseur (la marche descend un peu dans son dessus : ils ne se touchent pas
            // dans la physique) : une pièce plaquée contre la marche n'a plus de fente où coincer son bord et sauter.
            val y0 = below.pusherTop - .03f
            // Aussi large que l'étage du dessous : elle racle tout son pousseur.
            solids += CpBox(0f, (y0 + t.floorY) / 2, (t.edgeZ + back) / 2, below.hw, (t.floorY - y0) / 2, (t.edgeZ - back) / 2, SHELF, .28f)
            decor += CpBox(0f, t.floorY - .12f, t.edgeZ + .02f, below.hw, .05f, .02f, LED, glow = 1f)
        }
        // Mur au-dessus du pousseur du haut (fond de la planche) : il racle les pièces posées dessus.
        val gapTop = top.pusherTop - .03f
        solids += CpBox(0f, (gapTop + wallTop) / 2, (top.wallFace + back) / 2, top.hw, (wallTop - gapTop) / 2,
            (top.wallFace - back) / 2, if (board != null) BOARD else BACK, .2f)
        // Flancs de chaque étage : celui du bas s'ouvre vers l'avant (pièces perdues), ceux du dessus vont jusqu'au bord.
        val wallLen = sideOpenZ - back
        tiers.forEachIndexed { i, t ->
            val zEnd = if (i == 0) sideOpenZ else t.edgeZ
            val y1 = if (t === top) wallTop else tiers[i + 1].floorY + 1.2f
            for (s in intArrayOf(-1, 1)) {
                solids += CpBox(s * (t.hw + .25f), (t.floorY + y1) / 2, (zEnd + back) / 2, .25f, (y1 - t.floorY) / 2, (zEnd - back) / 2, WALL, .2f)
            }
        }

        // Pousseurs, décalés d'une fraction de tour par étage : les étages ne poussent pas leur tas au même
        // instant (la physique de toutes les pièces poussées en même temps débordait le temps d'une image).
        tiers.forEachIndexed { i, t ->
            val phase = i.toFloat() / tiers.size
            val n = t.spec.split
            val w = 2 * (t.hw - .04f) / n
            for (k in 0 until n) {
                val cx = -t.hw + .04f + w * (k + .5f)
                pushers += CpPusher(
                    CpBox(cx, t.floorY + t.spec.pusherH / 2 + .003f, t.pusherFront - t.depth / 2,
                        w / 2 - (if (n > 1) .02f else 0f), t.spec.pusherH / 2, t.depth / 2, PUSHER, CpLevel.PUSHER_FRICTION),
                    0f, 0f, 1f, stroke = t.spec.stroke, period = PERIOD, phase = phase)
            }
        }

        // Planche : vitre (dessinée transparente), couvercle, cadre.
        if (board != null) {
            val bw = board.halfWidth
            val gz = board.zFace + board.gap
            solids += CpBox(0f, (board.yBottom + wallTop) / 2, gz + .05f, bw, (wallTop - board.yBottom) / 2, .05f,
                GLASS, 0f, hidden = true)
            solids += CpBox(0f, wallTop + .1f, board.zFace + board.gap / 2 + .05f, bw, .1f, board.gap / 2 + .1f, CHROME, .2f)
            decor += CpBox(0f, board.yBottom - .06f, gz + .1f, bw, .06f, .06f, CHROME)
            for (s in intArrayOf(-1, 1)) {
                decor += CpBox(s * (bw - .06f), (board.yBottom + wallTop) / 2, gz + .1f, .06f, (wallTop - board.yBottom) / 2, .06f, CHROME)
            }
            // Rangée de lampes en haut de la planche.
            for (k in 0 until 11) {
                val x = -bw + 1f + k * (2 * bw - 2f) / 10f
                decor += CpBox(x, wallTop - .35f, board.zFace + .01f, .14f, .14f, .02f, if (k % 2 == 0) RED else LED, glow = 1f)
            }
        }

        // Caisson : flancs hauts, fronton, bac de récupération.
        val cabTop = wallTop + .8f
        val groundWallTop = if (tiers.size > 1) tiers[1].floorY + 1.2f else wallTop
        for (s in intArrayOf(-1, 1)) {
            decor += CpBox(s * (hw + 1.1f), cabTop / 2 - 1f, (front + back) / 2 - 1f, .6f, cabTop / 2 + 1f, (front - back) / 2 + 1f, CABINET)
            decor += CpBox(s * (hw + .52f), groundWallTop + .05f, (sideOpenZ + back) / 2, .08f, .05f, wallLen / 2, LED, glow = 1f)
            for (k in 0 until 9) {
                val z = back + 1.2f + k * ((sideOpenZ - back - 2.4f) / 8f)
                decor += CpBox(s * (hw + .01f), groundWallTop - .4f, z, .02f, .12f, .12f, LED, glow = 1f)
            }
        }
        decor += CpBox(0f, cabTop / 2, back - .5f, hw + 1.7f, cabTop / 2 + 1f, .5f, CABINET)
        if (board == null) decor += CpBox(0f, wallTop - .15f, top.wallFace + .02f, top.hw, .06f, .02f, RED, glow = 1f)
        decor += CpBox(0f, -2.6f, front + 2.2f, hw + 1.7f, .3f, 2.4f, CABINET)

        // Tas de départ.
        val coins = mutableListOf<CpCoin>()
        fun type(): Int = when (rnd.nextFloat()) { in 0f..0.5f -> 0; in 0.5f..0.8f -> 1; else -> 2 }
        fun tilt(amount: Float): FloatArray {
            val ax = rnd.nextFloat() * 6.2832f
            val a = (rnd.nextFloat() - .5f) * amount
            val s = sin(a / 2)
            return floatArrayOf(cos(ax) * s, 0f, sin(ax) * s, cos(a / 2))
        }
        // Pièces éparpillées par couches, avec des trous ; dans une couche, deux pièces ne se chevauchent jamais.
        val thick = CoinDims.HALF_HEIGHT * 2 + .02f
        fun scatter(zFrom: Float, zTo: Float, y0: Float, level: Int, hw: Float, density: (Float) -> Float) {
            if (zTo <= zFrom) return
            val placed = ArrayList<FloatArray>()
            val margin = r + .05f
            val minD2 = (2 * r + .02f) * (2 * r + .02f)
            val area = (2 * hw - 2 * margin) * (zTo - zFrom)
            val tries = (area * 3 / (r * r * 4)).toInt()
            repeat(tries) {
                val x = -hw + margin + rnd.nextFloat() * (2 * hw - 2 * margin)
                val z = zFrom + rnd.nextFloat() * (zTo - zFrom)
                if (rnd.nextFloat() > density((z - zFrom) / (zTo - zFrom))) return@repeat
                if (placed.any { (it[0] - x) * (it[0] - x) + (it[1] - z) * (it[1] - z) < minD2 }) return@repeat
                placed += floatArrayOf(x, z)
                val q = tilt(.12f)
                coins += CpCoin(x, y0 + CoinDims.HALF_HEIGHT + level * thick, z, q[0], q[1], q[2], q[3], type())
            }
        }
        // Remplissage à la main : couche serrée en nid d'abeille, pièces bien à plat (stables, posées endormies).
        // La couche du dessus se pose dans les creux de celle du dessous.
        fun layer(zFrom: Float, zTo: Float, y0: Float, level: Int, hw: Float, keep: Float) {
            val pitch = 2 * r + .03f
            val dz = pitch * .866f
            val xOff = if (level % 2 == 1) pitch / 2 else 0f
            val zOff = if (level % 2 == 1) dz / 3 else 0f
            var row = 0
            var z = zFrom + zOff
            while (z <= zTo) {
                var x = -hw + r + .05f + xOff + (if (row % 2 == 1) pitch / 2 else 0f)
                while (x <= hw - r - .05f) {
                    if (rnd.nextFloat() < keep)
                        coins += CpCoin(x + (rnd.nextFloat() - .5f) * .02f, y0 + CoinDims.HALF_HEIGHT + .001f + level * (thick - .018f),
                            z, type = type())
                    x += pitch
                }
                z += dz; row++
            }
        }
        tiers.forEachIndexed { i, t ->
            // Le pousseur de cet étage démarre déjà avancé de « start » (décalage par étage).
            val start = startOffset(t.spec.stroke, i.toFloat() / tiers.size)
            val z0 = t.pusherFront + start + r + .1f
            val z1 = t.edgeZ - r
            if (r > .6f) {
                layer(z0, z1, t.floorY, 0, t.hw, 1f)
                layer(z0 + 1.2f, z1 - .6f, t.floorY, 1, t.hw, .55f)
                layer(t.wallFace + r + .1f, t.pusherFront + start - r - .1f, t.pusherTop, 0, t.hw, .8f)
                return@forEachIndexed
            }
            // Classique (un seul étage, petites pièces) : tas éparpillé, remplacé par son tas du banc.
            scatter(z0, z1, t.floorY + .01f, 0, t.hw) { u -> .45f + .4f * u }
            scatter(z0 + 1f, z1, t.floorY + .01f, 1, t.hw) { u -> .12f + .35f * u }
            scatter(z0 + 4f, z1, t.floorY + .01f, 2, t.hw) { u -> .2f * u }
            scatter(t.wallFace + r + .1f, t.pusherFront - r - .1f, t.pusherTop + .01f, 0, t.hw) { if (r > .6f) .7f else .5f }
        }
        // Tas « joué » fait au banc sur la machine actuelle. Celui de la Classique date d'un pousseur
        // de 1.2 de haut : les pièces posées dessus montent avec lui.
        val lift = if (machine == CpMachine.CLASSIC) GROUND.pusherH - PILE_PUSHER_H else 0f
        val fromPile = pile?.map { if (lift != 0f && it.z < tiers[0].pusherFront && it.y > .6f) it.copy(y = it.y + lift) else it }
        // Rien dans la fente de la planche au départ.
        val baseCoins = (fromPile ?: coins).filter { c ->
            board == null || c.z < board.zFace - .05f || c.z > board.zFace + board.gap + .05f || c.y < board.yBottom - r
        }

        // Tours de vraies pièces séparées (comme dans les vraies machines) : elles tiennent par le poids et
        // le frottement, et glissent en bloc quand le pousseur frotte leur base. Les pièces du tas qui
        // occupent leur place sont retirées. Machines à grandes pièces seulement.
        val startCoins = if (r < .6f || !withTowers) baseCoins else {
            val towers = ArrayList<FloatArray>()   // x, z, nombre, étage
            fun row(i: Int, z: Float, count: Int, nMin: Int, nMax: Int, shift: Float = 0f) {
                val t = tiers[i]
                if (z > t.edgeZ - r - .4f) return
                val span = t.hw - r - .8f
                for (k in 0 until count) {
                    val x = if (count == 1) 0f else -span + 2 * span * (k + .5f + shift) / count
                    towers += floatArrayOf(x + (rnd.nextFloat() - .5f) * .4f, z, (nMin + rnd.nextInt(nMax - nMin + 1)).toFloat(), i.toFloat())
                }
            }
            tiers.forEachIndexed { i, t ->
                // Juste au-delà de la course (secousse comprise) : ce sont les pièces poussées qui frottent leur base.
                // Dans la course, le bord du pousseur coupait la tour à sa hauteur et projetait les pièces.
                val reach = t.pusherFront + t.spec.stroke + .14f + r + .35f
                if (i == 0) {
                    row(0, reach, 4, 22, 30)
                    row(0, reach + 2.6f, 3, 8, 14, .5f)
                } else row(i, reach, if (t.hw > 8.5f) 4 else 3, 14, 22)
            }
            val kept = baseCoins.filter { c ->
                towers.none { tw ->
                    val t = tiers[tw[3].toInt()]
                    val dx = c.x - tw[0]; val dz = c.z - tw[1]
                    dx * dx + dz * dz < (2 * r + .05f) * (2 * r + .05f) &&
                        c.y > t.floorY - .2f && c.y < t.floorY + tw[2] * 2 * CoinDims.HALF_HEIGHT + 1f
                }
            }
            val stacked = towers.flatMap { tw ->
                val t = tiers[tw[3].toInt()]
                val type = type()
                List(tw[2].toInt()) { k ->
                    CpCoin(tw[0], t.floorY + CoinDims.HALF_HEIGHT + .001f + k * 2 * CoinDims.HALF_HEIGHT * 1.0005f, tw[1], type = type)
                }
            }
            kept + stacked
        }

        return CpLevel(hw, front, back, dropZ = top.wallFace + .9f, dropY = top.pusherTop + 1.6f, aimY = top.pusherTop,
            solids = solids, decor = decor, pushers = pushers,
            coins = startCoins, settled = fromPile != null || r > .6f, coinRadius = r, hullSides = machine.hullSides,
            board = board, topY = cabTop)
    }
}
