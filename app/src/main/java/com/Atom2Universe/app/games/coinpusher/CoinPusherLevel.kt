package com.Atom2Universe.app.games.coinpusher

import com.Atom2Universe.app.R
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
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
    /** Jeton : pièce de ce type, plus large et plus épaisse (mêmes valeurs que CHIP_* dans coinpusher_core.h). */
    const val CHIP_TYPE = 3
    const val CHIP_RADIUS_SCALE = 1.2f
    const val CHIP_HEIGHT_SCALE = 1.25f
    /** Un jeton tombé dans le bac vaut autant de pièces. */
    const val CHIP_VALUE = 5
}

/**
 * Machine à sous : fente bonus qui va et vient au bas de la planche vitrée (une pièce qui sort par elle lance
 * les rouleaux), écran des rouleaux au-dessus de la planche, et zone où tombent les gains (dessus du pousseur).
 */
data class CpSlotSpec(
    val gateY: Float, val gateZ: Float, val gateRange: Float, val gateHalf: Float, val gatePeriod: Float,
    val panelY: Float, val panelZ: Float, val panelHalfW: Float, val panelHalfH: Float,
    val rainY: Float, val rainZ0: Float, val rainZ1: Float, val rainHalfWidth: Float,
) {
    /** Centre de la fente à [t] secondes (horloge commune : [CpClock]). */
    fun gateX(t: Double): Float = gateRange * sin(2.0 * Math.PI * t / gatePeriod).toFloat()
}

/** Horloge partagée par la physique (sorties de planche) et le dessin (fente bonus). */
object CpClock {
    private val t0 = System.nanoTime()
    fun now(): Double = (System.nanoTime() - t0) / 1e9
}

/**
 * Boîte fixe de la physique : centre, demi-tailles, frottement, tournée de [yaw] autour de Y puis penchée de [roll]
 * autour de son propre axe Z (le dessin est fait par [CpScenery]).
 */
data class CpBox(val cx: Float, val cy: Float, val cz: Float,
                 val hx: Float, val hy: Float, val hz: Float,
                 val friction: Float = .3f, val yaw: Float = 0f, val roll: Float = 0f)

/**
 * Côtés en pente (table 1 étage, 03/12) : vu de dessus, le plateau s'évase du bout de course du pousseur
 * ([zReach], demi-largeur [hw]) jusqu'au bord avant ([front], demi-largeur hw + [flare]). Les côtés sont des pentes
 * penchées de [lean] vers l'extérieur, montant jusqu'à [height] : une pièce poussée contre elles remonte et retombe
 * au lieu de frotter contre un mur droit. Le long de la course du pousseur ([zTower] → [zReach]), un muret droit
 * jusqu'au-dessus du pousseur ([lowWall]), puis la pente. Derrière [zTower] : les tours de la planche (murs droits).
 */
class CpSlopes(val hw: Float, val flare: Float, val zReach: Float, val front: Float, val zTower: Float,
               val sideOpenZ: Float, val lean: Float, val height: Float, val lowWall: Float) {
    fun halfWidthAt(z: Float) = if (z <= zReach) hw else hw + flare * (z - zReach) / (front - zReach)
    val frontHalfWidth get() = hw + flare
    /** Recul vers l'extérieur de la pente pour monter de [dy]. */
    fun run(dy: Float) = dy * tan(lean)
}

data class CpPusher(val box: CpBox, val ax: Float, val ay: Float, val az: Float,
                    val stroke: Float, val period: Float, val phase: Float = 0f, val spin: Float = 0f)

data class CpCoin(val x: Float, val y: Float, val z: Float,
                  val qx: Float = 0f, val qy: Float = 0f, val qz: Float = 0f, val qw: Float = 1f,
                  val type: Int = 0)

/**
 * Tour de [n] pièces de [type] (CoinDims.CHIP_TYPE = jetons), pied posé en ([x], [y0], [z]) : pièces séparées
 * empilées tout droit, endormies (voir addTower et wakeStacks dans coinpusher_core.h).
 */
data class CpTower(val x: Float, val y0: Float, val z: Float, val n: Int, val type: Int)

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
    /** Mesures de la machine pour le décor (étages, planche, thème). */
    val layout: CpLayout,
    val pushers: List<CpPusher>,
    val coins: List<CpCoin>,
    /** Tas déjà au repos (posé à la main) : les pièces démarrent endormies ; sinon tas en vrac, tassé au départ. */
    val settled: Boolean = false,
    /** Rayon des pièces de cette machine (épaisseur commune : CoinDims.HALF_HEIGHT). */
    val coinRadius: Float = CoinDims.RADIUS,
    /** Côtés du prisme qui sert de forme physique (plus = plus rond, plus cher). */
    val hullSides: Int = 16,
    val board: CpBoard? = null,
    /** Point le plus haut de la machine (cadrage de la caméra). */
    val topY: Float = 6f,
    /** Gros objets posés au départ ; autant reviennent (lâchés sur le pousseur) quand ils tombent. */
    val items: List<CpItem> = emptyList(),
    /** Tours de pièces empilées posées au départ. */
    val towers: List<CpTower> = emptyList(),
    /** Où tombe un nouvel objet : hauteur, profondeur, demi-largeur. */
    val itemDropY: Float = 0f,
    val itemDropZ: Float = 0f,
    val itemDropHalfWidth: Float = 0f,
    /** Machine à sous (fente bonus, rouleaux), sinon null. */
    val slot: CpSlotSpec? = null,
    /** Demi-largeur du bord avant (pièces gagnées entre -x et x) : plus large que [halfWidth] si le plateau s'évase. */
    val frontHalfWidth: Float = halfWidth,
) {
    fun boxesArray(): FloatArray = FloatArray(solids.size * BOX_STRIDE).also { a ->
        solids.forEachIndexed { i, b ->
            val o = i * BOX_STRIDE
            a[o] = b.cx; a[o + 1] = b.cy; a[o + 2] = b.cz
            a[o + 3] = b.hx; a[o + 4] = b.hy; a[o + 5] = b.hz; a[o + 6] = b.friction
            a[o + 7] = b.yaw; a[o + 8] = b.roll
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
        frontZ, frontHalfWidth, CoinDims.KILL_Y, hullSides.toFloat(), LIP_LENGTH, LIP_ANGLE)

    companion object {
        /** Nombres par boîte dans [boxesArray] (même valeur que BOX_STRIDE dans coinpusher_core.h). */
        const val BOX_STRIDE = 9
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

/** Les machines proposées dans la liste déroulante. [items] : nombre de gros objets sur le plateau. */
// hullSides : 64 = presque rond (les pièces ne tiennent plus debout sur une face).
// halfWidth : demi-largeur du plateau du bas ; chaque étage au-dessus est plus étroit de [CpLevels.CONE_STEP] (en cône).
// slots : machine à sous (fente bonus, rouleaux, piles de jetons et tabourets ; gros objets posés à la main).
// frontWidth : largeur du bord avant / largeur du pousseur (un seul étage) ; au-delà de 1, le plateau s'évase vers
// l'avant et ses côtés sont en pente.
// heap : couches de pièces en vrac sur le plateau du bas, tassées par la physique au départ (0 = couches à plat).
// towers : plateau presque vide, quelques tours de pièces et de jetons à faire tomber (vu dans son jeu Steam).
enum class CpMachine(val id: String, val labelRes: Int, val coinRadius: Float, val hullSides: Int,
                     val tiers: List<CpTier>, val pachinko: Boolean, val halfWidth: Float = 10.5f, val items: Int = 0,
                     val theme: CpTheme = CpTheme.WOOD, val slots: Boolean = false, val frontWidth: Float = 1f,
                     val heap: Int = 0, val towers: Boolean = false) {
    ONE_TIER("one", R.string.coinpusher_machine_one_tier, .75f, 64,
        listOf(CpLevels.GROUND.copy(field = 15f)), true, items = 2, theme = CpTheme.WOOD, frontWidth = 1.5f, heap = 2),
    TOWERS("towers", R.string.coinpusher_machine_towers, .75f, 64,
        listOf(CpLevels.GROUND.copy(field = 15f)), true, theme = CpTheme.CASINO, frontWidth = 1.5f, towers = true),
    SLOTS("slots", R.string.coinpusher_machine_slots, .75f, 64,
        listOf(CpLevels.GROUND), true, halfWidth = 9.5f, theme = CpTheme.CASINO, slots = true),
    TWO_TIERS("two", R.string.coinpusher_machine_two_tiers, .75f, 64,
        listOf(CpLevels.GROUND, CpTier(pusherH = CpLevels.PUSHER_H, stroke = 3.2f, field = 7.5f)), true, theme = CpTheme.STONE),
    THREE_TIERS("three", R.string.coinpusher_machine_three_tiers, .75f, 64,
        listOf(CpLevels.GROUND, CpTier(pusherH = CpLevels.PUSHER_H, stroke = 3.2f, field = 7f),
            CpTier(pusherH = CpLevels.PUSHER_H, stroke = 2.6f, field = 6.5f, split = 2)), true, theme = CpTheme.ROYAL);

    companion object {
        fun from(id: String?) = entries.firstOrNull { it.id == id } ?: ONE_TIER
    }
}

object CpLevels {
    /** Chaque étage est plus étroit que celui du dessous de 2 × CONE_STEP. */
    const val CONE_STEP = 1.5f

    /** Hauteur de tous les pousseurs : celle des marches entre étages (une pièce debout + 0,2). */
    const val PUSHER_H = 1.7f

    /** Aller-retour des pousseurs (s), décalés d'un étage à l'autre. */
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
     * Étages empilés vers l'arrière : chaque étage est une marche plus haute, posée au-dessus du pousseur
     * de l'étage d'en dessous (elle racle les pièces posées sur lui) ; les pièces poussées du bord d'un étage
     * tombent sur le pousseur de l'étage du dessous. Le plateau du bas donne sur le bac (pièces gagnées).
     */
    fun build(machine: CpMachine, seed: Int = Random.nextInt()): CpLevel {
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
            val pf = edge - spec.field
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
        val pushers = mutableListOf<CpPusher>()

        // Côtés en pente (un seul étage) : du bout de course du pousseur jusqu'au bord, en s'évasant.
        val slopes = if (machine.frontWidth > 1f && tiers.size == 1) {
            val g = tiers[0]
            CpSlopes(hw, hw * (machine.frontWidth - 1f), zReach = g.pusherFront + g.spec.stroke, front = front, zTower = g.wallFace + 3.4f,
                sideOpenZ = sideOpenZ, lean = SLOPE_LEAN, height = SLOPE_HEIGHT, lowWall = g.pusherTop + .15f)
        } else null
        val frontHw = slopes?.frontHalfWidth ?: hw

        // Plateau du bas.
        val floorLen = front - back
        solids += CpBox(0f, -.5f, (front + back) / 2, frontHw + .6f, .5f, floorLen / 2, .28f)
        // Marches des étages : du dessus du pousseur de l'étage d'en dessous jusqu'au plateau de l'étage.
        for (i in 1 until tiers.size) {
            val t = tiers[i]; val below = tiers[i - 1]
            // Sans jeu au-dessus du pousseur (la marche descend un peu dans son dessus : ils ne se touchent pas
            // dans la physique) : une pièce plaquée contre la marche n'a plus de fente où coincer son bord et sauter.
            val y0 = below.pusherTop - .03f
            // Aussi large que l'étage du dessous : elle racle tout son pousseur.
            solids += CpBox(0f, (y0 + t.floorY) / 2, (t.edgeZ + back) / 2, below.hw, (t.floorY - y0) / 2, (t.edgeZ - back) / 2, .28f)
        }
        // Mur au-dessus du pousseur du haut (fond de la planche) : il racle les pièces posées dessus.
        val gapTop = top.pusherTop - .03f
        solids += CpBox(0f, (gapTop + wallTop) / 2, (top.wallFace + back) / 2, top.hw, (wallTop - gapTop) / 2,
            (top.wallFace - back) / 2, .2f)
        // Flancs de chaque étage : celui du bas s'ouvre vers l'avant (pièces perdues), ceux du dessus vont jusqu'au bord.
        // (Dessinés en vitre au-dessus de rebords bas : voir CpScenery.)
        tiers.forEachIndexed { i, t ->
            val y1 = if (t === top) wallTop else tiers[i + 1].floorY + 1.2f
            if (slopes != null) {
                // Murs droits derrière (tours de la planche), muret + pente le long de la course, pente évasée devant.
                val sl = slopes
                for (s in intArrayOf(-1, 1)) {
                    solids += CpBox(s * (hw + .25f), y1 / 2, (sl.zTower + back) / 2, .25f, y1 / 2, (sl.zTower - back) / 2, .2f)
                    solids += CpBox(s * (hw + .25f), sl.lowWall / 2, (sl.zTower + sl.zReach) / 2, .25f, sl.lowWall / 2,
                        (sl.zReach - sl.zTower) / 2, .2f)
                    solids += slopePanel(s, s * hw, sl.zTower, s * hw, sl.zReach, sl.lowWall, sl.height - sl.lowWall, .05f)
                    solids += slopePanel(s, s * hw, sl.zReach, s * sl.halfWidthAt(sl.sideOpenZ), sl.sideOpenZ, 0f, sl.height, .3f)
                }
                return@forEachIndexed
            }
            val zEnd = if (i == 0) sideOpenZ else t.edgeZ
            for (s in intArrayOf(-1, 1)) {
                solids += CpBox(s * (t.hw + .25f), (t.floorY + y1) / 2, (zEnd + back) / 2, .25f, (y1 - t.floorY) / 2, (zEnd - back) / 2, .2f)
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
                        w / 2 - (if (n > 1) .02f else 0f), t.spec.pusherH / 2, t.depth / 2, CpLevel.PUSHER_FRICTION),
                    0f, 0f, 1f, stroke = t.spec.stroke, period = PERIOD, phase = phase)
            }
        }

        // Planche : vitre (physique seule, dessinée par le décor), couvercle.
        if (board != null) {
            val bw = board.halfWidth
            val gz = board.zFace + board.gap
            solids += CpBox(0f, (board.yBottom + wallTop) / 2, gz + .05f, bw, (wallTop - board.yBottom) / 2, .05f, 0f)
            solids += CpBox(0f, wallTop + .1f, board.zFace + board.gap / 2 + .05f, bw, .1f, board.gap / 2 + .1f, .2f)
        }

        // Machine à sous : écran des rouleaux sur un fronton au-dessus de la planche, fente bonus au bas de la vitre.
        val slot: CpSlotSpec? = if (machine.slots && board != null) {
            val gz = board.zFace + board.gap
            val panelHalfH = 1.7f
            CpSlotSpec(
                gateY = board.yBottom - .06f, gateZ = gz + .17f, gateRange = board.halfWidth - 1.4f, gateHalf = 1f,
                gatePeriod = 4.5f,
                panelY = wallTop + .55f + panelHalfH, panelZ = gz + .2f, panelHalfW = 3.4f, panelHalfH = panelHalfH,
                rainY = top.pusherTop + 1.4f, rainZ0 = top.wallFace + .9f, rainZ1 = top.pusherFront - .9f,
                rainHalfWidth = top.hw - 1f)
        } else null

        // Haut de la machine (cadrage de la caméra) et des tours qui encadrent la planche.
        val cabTop = slot?.let { it.panelY + it.panelHalfH + 1.1f } ?: (wallTop + .8f)
        val layout = CpLayout(
            tiers.map { CpTierGeo(it.floorY, it.edgeZ, it.pusherFront, it.wallFace, it.hw, it.pusherTop) },
            sideOpenZ, wallTop, towerTop = if (slot != null) cabTop else wallTop + 1.3f, theme = machine.theme, slopes = slopes)

        // Tas de départ.
        val coins = mutableListOf<CpCoin>()
        fun type(): Int = when (rnd.nextFloat()) { in 0f..0.5f -> 0; in 0.5f..0.8f -> 1; else -> 2 }
        val thick = CoinDims.HALF_HEIGHT * 2 + .02f
        // Remplissage à la main : couche serrée en nid d'abeille, pièces bien à plat (stables, posées endormies).
        // La couche du dessus se pose dans les creux de celle du dessous.
        fun layer(zFrom: Float, zTo: Float, y0: Float, level: Int, hw: Float, keep: Float, widthAt: ((Float) -> Float)? = null) {
            val pitch = 2 * r + .03f
            val dz = pitch * .866f
            val xOff = if (level % 2 == 1) pitch / 2 else 0f
            val zOff = if (level % 2 == 1) dz / 3 else 0f
            var row = 0
            var z = zFrom + zOff
            while (z <= zTo) {
                val rowHw = widthAt?.invoke(z) ?: hw
                var x = -rowHw + r + .05f + xOff + (if (row % 2 == 1) pitch / 2 else 0f)
                while (x <= rowHw - r - .05f) {
                    if (rnd.nextFloat() < keep)
                        coins += CpCoin(x + (rnd.nextFloat() - .5f) * .02f, y0 + CoinDims.HALF_HEIGHT + .001f + level * (thick - .018f),
                            z, type = type())
                    x += pitch
                }
                z += dz; row++
            }
        }
        // En vrac : couches espacées de pièces penchées au hasard (sans se toucher), lâchées ensemble ; la physique
        // les tasse avant la première image, pousseurs arrêtés : elles retombent les unes sur les autres, entremêlées.
        val tiltMax = .7f      // 40 degrés
        val heapStep = 2 * r * sin(tiltMax) + thick * cos(tiltMax) + .1f
        fun jumble(zFrom: Float, zTo: Float, y0: Float, layers: Int, hw: Float, widthAt: ((Float) -> Float)?) {
            val pitch = 2 * r + .12f
            val dz = pitch * .866f
            for (level in 0 until layers) {
                val y = y0 + heapStep / 2 + level * heapStep
                var row = 0
                var z = zFrom + (if (level % 2 == 1) dz / 2 else 0f)
                while (z <= zTo) {
                    val rowHw = widthAt?.invoke(z) ?: hw
                    var x = -rowHw + r + .1f + (if ((row + level) % 2 == 1) pitch / 2 else 0f)
                    while (x <= rowHw - r - .1f) {
                        val a = rnd.nextFloat() * 6.2832f
                        val tilt = rnd.nextFloat() * tiltMax
                        val s = sin(tilt / 2)
                        coins += CpCoin(x + (rnd.nextFloat() - .5f) * .04f, y, z + (rnd.nextFloat() - .5f) * .04f,
                            cos(a) * s, 0f, sin(a) * s, cos(tilt / 2), type = type())
                        x += pitch
                    }
                    z += dz; row++
                }
            }
        }
        val heap = machine.heap
        tiers.forEachIndexed { i, t ->
            // Le pousseur de cet étage démarre déjà avancé de « start » (décalage par étage).
            val start = startOffset(t.spec.stroke, i.toFloat() / tiers.size)
            val z0 = t.pusherFront + start + r + .1f
            val z1 = t.edgeZ - r
            val widthAt = if (i == 0 && slopes != null) { z: Float -> slopes.halfWidthAt(minOf(z, slopes.sideOpenZ)) } else null
            if (i == 0 && heap > 0) jumble(z0, z1 - .2f, t.floorY, heap, t.hw, widthAt)
            else if (machine.towers) layer(z0, z1, t.floorY, 0, t.hw, .15f, widthAt)   // quelques pièces éparses
            else {
                layer(z0, z1, t.floorY, 0, t.hw, 1f, widthAt)
                layer(z0 + 1.2f, z1 - .6f, t.floorY, 1, t.hw, .55f, widthAt)
            }
            layer(t.wallFace + r + .1f, t.pusherFront + start - r - .1f, t.pusherTop, 0, t.hw, if (machine.towers) .5f else .8f)
        }
        val ground = tiers[0]

        // Machine à sous : piles de jetons sur le plateau et sur le pousseur, tabourets dorés coiffés de jetons.
        // Le tas est dégagé autour de chaque pile et de chaque tabouret (posés sur le fond, sans chevauchement).
        val chips = mutableListOf<CpCoin>()
        val cleared = mutableListOf<FloatArray>()
        val slotItems = mutableListOf<CpItem>()
        if (machine.slots) {
            val hh = CoinDims.HALF_HEIGHT * CoinDims.CHIP_HEIGHT_SCALE
            fun stack(x: Float, z: Float, baseY: Float, n: Int, clear: Boolean = true) {
                if (clear) cleared += floatArrayOf(x, z)
                for (k in 0 until n)
                    chips += CpCoin(x, baseY + hh + .001f + k * 2 * hh * 1.0005f, z, type = CoinDims.CHIP_TYPE)
            }
            val y0 = ground.floorY
            stack(-6.6f, .8f, y0, 7); stack(0f, 0f, y0, 9); stack(6.6f, .8f, y0, 7)
            stack(-2.4f, 4.2f, y0, 6); stack(2.4f, 4.2f, y0, 6)
            val stoolH = CpItemKind.STOOL.halfHeight
            for (s in intArrayOf(-1, 1)) {
                val x = s * 4.6f; val z = 2f
                cleared += floatArrayOf(x, z)
                slotItems += CpItem(CpItemKind.STOOL, x, y0 + stoolH + .01f, z)
                stack(x, z, y0 + 2 * stoolH + .015f, 5, clear = false)
            }
            slotItems += CpItem(CpItemKind.GOLD_BAR, 0f, y0 + 2 * thick + CpItemKind.GOLD_BAR.halfHeight + .05f, 2.3f)
            // Sur le pousseur : trois petites piles qui avancent avec lui.
            val pz = (top.wallFace + top.pusherFront) / 2
            for (x in floatArrayOf(-3.2f, 0f, 3.2f)) stack(x, pz, top.pusherTop + .003f, 4)
        }
        // Table des tours : grandes tours de jetons seules, grappes de petites piles serrées, une rangée devant ;
        // un gros jeton posé en couronne sur la plus haute.
        val towers = mutableListOf<CpTower>()
        if (machine.towers) {
            val y0 = ground.floorY
            fun tower(x: Float, z: Float, n: Int, chip: Boolean, type: Int = type()) {
                cleared += floatArrayOf(x, z)
                towers += CpTower(x, y0 + .001f, z, n, if (chip) CoinDims.CHIP_TYPE else type)
            }
            // Grappe : une pile au centre et six autour, qui se touchent presque.
            fun cluster(x: Float, z: Float, n: Int) {
                val d = 2 * r + .02f
                val ty = type()
                tower(x, z, n, false, ty)
                for (k in 0 until 6) {
                    val a = k * PI.toFloat() / 3
                    tower(x + d * cos(a), z + d * sin(a), n, false, ty)
                }
            }
            val crownZ = ground.pusherFront + ground.spec.stroke + 3.8f
            tower(0f, crownZ, 20, true)
            val crownHh = CoinDims.HALF_HEIGHT * CoinDims.CHIP_HEIGHT_SCALE
            slotItems += CpItem(CpItemKind.CASINO_CHIP, 0f, y0 + 20 * 2 * crownHh * 1.0005f + CpItemKind.CASINO_CHIP.halfHeight + .006f, crownZ)
            for (s in intArrayOf(-1, 1)) {
                tower(s * 5f, crownZ - 1f, 14, true)
                cluster(s * 3.8f, crownZ + 3f, 5)
                tower(s * 8f, crownZ + 1.7f, 12, false)
            }
            for (x in floatArrayOf(-1.7f, 0f, 1.7f)) tower(x, crownZ + 5.6f, 8, false)
        }
        val clearR = r * CoinDims.CHIP_RADIUS_SCALE + r + .1f

        // Rien dans la fente de la planche au départ, rien sous les piles.
        val startCoins = coins.filter { c ->
            board == null || c.z < board.zFace - .05f || c.z > board.zFace + board.gap + .05f || c.y < board.yBottom - r
        }.filter { c -> cleared.none { p -> (c.x - p[0]) * (c.x - p[0]) + (c.z - p[1]) * (c.z - p[1]) < clearR * clearR } } + chips

        // Gros objets sur le tas de l'étage du bas, couchés : un lingot, puis des objets au hasard (tas en vrac :
        // lâchés au-dessus, ils tombent dessus pendant le tassement).
        val itemBase = if (heap > 0) ground.floorY + heap * heapStep + .2f else ground.floorY + 2 * thick + .05f
        val itemZ0 = ground.pusherFront + ground.spec.stroke + 1.2f
        val itemZ1 = ground.edgeZ - 1.8f
        val items = if (machine.slots || machine.towers) slotItems else List(machine.items) { k ->
            val kind = if (k == 0) CpItemKind.GOLD_BAR else CpItemKind.LOOSE[1 + rnd.nextInt(CpItemKind.LOOSE.size - 1)]
            val side = if (k % 2 == 0) -1f else 1f
            CpItem(kind, side * (2f + rnd.nextFloat() * (ground.hw - 4.5f)),
                itemBase + kind.halfHeight,
                itemZ0 + rnd.nextFloat() * (itemZ1 - itemZ0).coerceAtLeast(0f), rnd.nextFloat() * 6.2832f)
        }

        return CpLevel(hw, front, back, dropZ = top.wallFace + .9f, dropY = top.pusherTop + 1.6f, aimY = top.pusherTop,
            solids = solids, layout = layout, pushers = pushers,
            coins = startCoins, settled = heap == 0, coinRadius = r, hullSides = machine.hullSides,
            board = board, topY = cabTop, items = items, towers = towers,
            itemDropY = top.pusherTop + 2.6f, itemDropZ = top.pusherFront - 1.2f, itemDropHalfWidth = top.hw - 1.5f,
            slot = slot, frontHalfWidth = frontHw)
    }

    /** Pente de côté vue de face : inclinaison et hauteur (au-dessus du plateau). */
    const val SLOPE_LEAN = .61f    // 35 degrés depuis la verticale
    const val SLOPE_HEIGHT = 2.8f

    /**
     * Panneau en pente du côté [s] (-1 gauche, 1 droite) : son bas intérieur suit la ligne ([ax], [az]) → ([bx], [bz])
     * à la hauteur [y0], il monte de [rise] en penchant vers l'extérieur ; [under] le prolonge sous [y0] (sans jour).
     */
    private fun slopePanel(s: Int, ax: Float, az: Float, bx: Float, bz: Float, y0: Float, rise: Float, under: Float): CpBox {
        val thick = .3f
        val slant = rise / cos(SLOPE_LEAN)
        val dx = bx - ax; val dz = bz - az
        val len = sqrt(dx * dx + dz * dz)
        val yaw = atan2(dx, dz)
        val sL = sin(SLOPE_LEAN); val cL = cos(SLOPE_LEAN); val cY = cos(yaw); val sY = sin(yaw)
        // Vers le haut de la pente, et normale vers l'extérieur (même repère que Jolt : lacet puis roulis).
        val ux = s * sL * cY; val uy = cL; val uz = -s * sL * sY
        val nx = s * cL * cY; val ny = -sL; val nz = -s * cL * sY
        val along = (slant - under) / 2
        return CpBox((ax + bx) / 2 + ux * along + nx * thick / 2, y0 + uy * along + ny * thick / 2,
            (az + bz) / 2 + uz * along + nz * thick / 2, thick / 2, (slant + under) / 2, len / 2, .2f, yaw, -s * SLOPE_LEAN)
    }
}
