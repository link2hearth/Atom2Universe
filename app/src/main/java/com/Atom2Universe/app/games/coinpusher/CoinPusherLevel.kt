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

/** Boîte axée de la physique : centre, demi-tailles et frottement (le dessin est fait par [CpScenery]). */
data class CpBox(val cx: Float, val cy: Float, val cz: Float,
                 val hx: Float, val hy: Float, val hz: Float,
                 val friction: Float = .3f)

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
    /** Mesures de la machine pour le décor (étages, planche, thème). */
    val layout: CpLayout,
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
    /** Gros objets posés au départ ; autant reviennent (lâchés sur le pousseur) quand ils tombent. */
    val items: List<CpItem> = emptyList(),
    /** Où tombe un nouvel objet : hauteur, profondeur, demi-largeur. */
    val itemDropY: Float = 0f,
    val itemDropZ: Float = 0f,
    val itemDropHalfWidth: Float = 0f,
    /** Machine à sous (fente bonus, rouleaux), sinon null. */
    val slot: CpSlotSpec? = null,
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

/** Les machines proposées dans la liste déroulante. [items] : nombre de gros objets sur le plateau. */
// hullSides : 64 = presque rond (les pièces ne tiennent plus debout sur une face).
// halfWidth : demi-largeur du plateau du bas ; chaque étage au-dessus est plus étroit de [CpLevels.CONE_STEP] (en cône).
// slots : machine à sous (fente bonus, rouleaux, piles de jetons et tabourets ; gros objets posés à la main).
enum class CpMachine(val id: String, val labelRes: Int, val coinRadius: Float, val hullSides: Int,
                     val tiers: List<CpTier>, val pachinko: Boolean, val halfWidth: Float = 10.5f, val items: Int = 0,
                     val theme: CpTheme = CpTheme.WOOD, val slots: Boolean = false) {
    BIG_COINS("big", R.string.coinpusher_machine_big, .75f, 64,
        listOf(CpLevels.GROUND), true, items = 2, theme = CpTheme.WOOD),
    SLOTS("slots", R.string.coinpusher_machine_slots, .75f, 64,
        listOf(CpLevels.GROUND), true, halfWidth = 9.5f, theme = CpTheme.CASINO, slots = true),
    TWO_TIERS("two", R.string.coinpusher_machine_two_tiers, .75f, 64,
        listOf(CpLevels.GROUND, CpTier(pusherH = CpLevels.PUSHER_H, stroke = 3.2f, field = 7.5f)), true, theme = CpTheme.STONE),
    THREE_TIERS("three", R.string.coinpusher_machine_three_tiers, .75f, 64,
        listOf(CpLevels.GROUND, CpTier(pusherH = CpLevels.PUSHER_H, stroke = 3.2f, field = 7f),
            CpTier(pusherH = CpLevels.PUSHER_H, stroke = 2.6f, field = 6.5f, split = 2)), true, theme = CpTheme.ROYAL);

    companion object {
        fun from(id: String?) = entries.firstOrNull { it.id == id } ?: BIG_COINS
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
        val pushers = mutableListOf<CpPusher>()

        // Plateau du bas.
        val floorLen = front - back
        solids += CpBox(0f, -.5f, (front + back) / 2, hw + .6f, .5f, floorLen / 2, .28f)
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
            val zEnd = if (i == 0) sideOpenZ else t.edgeZ
            val y1 = if (t === top) wallTop else tiers[i + 1].floorY + 1.2f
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
            sideOpenZ, wallTop, towerTop = if (slot != null) cabTop else wallTop + 1.3f, theme = machine.theme)

        // Tas de départ.
        val coins = mutableListOf<CpCoin>()
        fun type(): Int = when (rnd.nextFloat()) { in 0f..0.5f -> 0; in 0.5f..0.8f -> 1; else -> 2 }
        val thick = CoinDims.HALF_HEIGHT * 2 + .02f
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
            layer(z0, z1, t.floorY, 0, t.hw, 1f)
            layer(z0 + 1.2f, z1 - .6f, t.floorY, 1, t.hw, .55f)
            layer(t.wallFace + r + .1f, t.pusherFront + start - r - .1f, t.pusherTop, 0, t.hw, .8f)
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
        val clearR = r * CoinDims.CHIP_RADIUS_SCALE + r + .1f

        // Rien dans la fente de la planche au départ, rien sous les piles.
        val startCoins = coins.filter { c ->
            board == null || c.z < board.zFace - .05f || c.z > board.zFace + board.gap + .05f || c.y < board.yBottom - r
        }.filter { c -> cleared.none { p -> (c.x - p[0]) * (c.x - p[0]) + (c.z - p[1]) * (c.z - p[1]) < clearR * clearR } } + chips

        // Gros objets sur le tas de l'étage du bas, couchés : un lingot, puis des objets au hasard.
        val itemZ0 = ground.pusherFront + ground.spec.stroke + 1.2f
        val itemZ1 = ground.edgeZ - 1.8f
        val items = if (machine.slots) slotItems else List(machine.items) { k ->
            val kind = if (k == 0) CpItemKind.GOLD_BAR else CpItemKind.LOOSE[1 + rnd.nextInt(CpItemKind.LOOSE.size - 1)]
            val side = if (k % 2 == 0) -1f else 1f
            CpItem(kind, side * (2f + rnd.nextFloat() * (ground.hw - 4.5f)),
                ground.floorY + 2 * thick + kind.halfHeight + .05f,
                itemZ0 + rnd.nextFloat() * (itemZ1 - itemZ0).coerceAtLeast(0f), rnd.nextFloat() * 6.2832f)
        }

        return CpLevel(hw, front, back, dropZ = top.wallFace + .9f, dropY = top.pusherTop + 1.6f, aimY = top.pusherTop,
            solids = solids, layout = layout, pushers = pushers,
            coins = startCoins, settled = true, coinRadius = r, hullSides = machine.hullSides,
            board = board, topY = cabTop, items = items,
            itemDropY = top.pusherTop + 2.6f, itemDropZ = top.pusherFront - 1.2f, itemDropHalfWidth = top.hw - 1.5f,
            slot = slot)
    }
}
