package com.Atom2Universe.app.games.coinpusher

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

/** Boîte axée : centre, demi-tailles, couleur (ARGB) et frottement. */
data class CpBox(val cx: Float, val cy: Float, val cz: Float,
                 val hx: Float, val hy: Float, val hz: Float,
                 val color: Int, val friction: Float = .3f, val glow: Float = 0f)

data class CpPusher(val box: CpBox, val ax: Float, val ay: Float, val az: Float,
                    val stroke: Float, val period: Float, val phase: Float = 0f, val spin: Float = 0f)

data class CpCoin(val x: Float, val y: Float, val z: Float,
                  val qx: Float = 0f, val qy: Float = 0f, val qz: Float = 0f, val qw: Float = 1f,
                  val type: Int = 0)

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
        frontZ, halfWidth, CoinDims.KILL_Y, hullSides.toFloat())
}

/** Les machines proposées dans la liste déroulante. [pileAsset] : tas de départ fabriqué au banc. */
// hullSides : 64 = presque rond (les pièces ne tiennent plus debout sur une face), mais trop cher pour un gros tas.
enum class CpMachine(val id: String, val labelRes: Int, val pileAsset: String, val coinRadius: Float, val hullSides: Int) {
    CLASSIC("classic", com.Atom2Universe.app.R.string.coinpusher_machine_classic, "coinpusher/classic_pile.txt", CoinDims.RADIUS, 16),
    BIG_COINS("big", com.Atom2Universe.app.R.string.coinpusher_machine_big, "coinpusher/big_pile.txt", .75f, 64);

    companion object {
        fun from(id: String?) = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

object CpLevels {
    private const val FLOOR = 0xFF1B2A3A.toInt()
    private const val WALL = 0xFF16A3A0.toInt()
    private const val PUSHER = 0xFFC9CED6.toInt()
    private const val BACK = 0xFF27466B.toInt()
    private const val CABINET = 0xFF0F1C2B.toInt()
    private const val LED = 0xFFFFF2C8.toInt()
    private const val RED = 0xFFE5484D.toInt()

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
     * Un plateau, un pousseur. [pile] = tas fabriqué au banc, sinon tas éparpillé.
     * CLASSIC : gros tas en couches ; BIG_COINS : pièces plus larges (même épaisseur), moins nombreuses, presque à plat.
     */
    fun build(machine: CpMachine, seed: Int = Random.nextInt(), pile: List<CpCoin>? = null): CpLevel {
        val r = machine.coinRadius
        val rnd = Random(seed)
        val hw = 8f
        val front = 6f
        val back = -14f
        val wallFace = -7.5f          // face avant du mur fixe au-dessus du pousseur
        val pusherTop = 1.2f
        val pusherFront = -5.5f        // position reculée
        val sideOpenZ = 3.5f           // les côtés s'ouvrent ici : pièces perdues

        val solids = mutableListOf<CpBox>()
        val floorLen = front - back
        solids += CpBox(0f, -.5f, (front + back) / 2, hw + .6f, .5f, floorLen / 2, FLOOR, .28f)
        val wallLen = sideOpenZ - back
        for (s in intArrayOf(-1, 1)) {
            solids += CpBox(s * (hw + .25f), 3f, (sideOpenZ + back) / 2, .25f, 3f, wallLen / 2, WALL, .2f)
        }
        // Mur au-dessus du pousseur : il racle les pièces posées dessus quand il recule.
        val gapTop = pusherTop + .07f
        val wallH = 5.5f - gapTop
        solids += CpBox(0f, gapTop + wallH / 2, (wallFace + back) / 2, hw, wallH / 2, (wallFace - back) / 2, BACK, .2f)

        val pDepth = 8f
        val pusher = CpPusher(
            CpBox(0f, pusherTop / 2 + .003f, pusherFront - pDepth / 2, hw - .04f, pusherTop / 2, pDepth / 2, PUSHER, .45f),
            0f, 0f, 1f, stroke = 4f, period = 3.4f)

        val decor = mutableListOf<CpBox>()
        // Caisson : flancs hauts, fronton, bac de récupération.
        for (s in intArrayOf(-1, 1)) {
            decor += CpBox(s * (hw + 1.1f), 4f, -4f, .6f, 6f, 11f, CABINET)
            decor += CpBox(s * (hw + .52f), 6.05f, (sideOpenZ + back) / 2, .08f, .05f, wallLen / 2, LED, glow = 1f)
            for (k in 0 until 9) {
                val z = back + 1.2f + k * ((sideOpenZ - back - 2.4f) / 8f)
                decor += CpBox(s * (hw + .01f), 5.6f, z, .02f, .12f, .12f, LED, glow = 1f)
            }
        }
        decor += CpBox(0f, 8f, back - .5f, hw + 1.7f, 8f, .5f, CABINET)
        decor += CpBox(0f, 5.65f, wallFace + .02f, hw, .06f, .02f, RED, glow = 1f)
        decor += CpBox(0f, -2.6f, front + 2.2f, hw + 1.7f, .3f, 2.4f, CABINET)

        val coins = mutableListOf<CpCoin>()
        fun type(): Int = when (rnd.nextFloat()) { in 0f..0.5f -> 0; in 0.5f..0.8f -> 1; else -> 2 }
        fun tilt(amount: Float): FloatArray {
            val ax = rnd.nextFloat() * 6.2832f
            val a = (rnd.nextFloat() - .5f) * amount
            val s = sin(a / 2)
            return floatArrayOf(cos(ax) * s, 0f, sin(ax) * s, cos(a / 2))
        }
        // Tas naturel : pièces éparpillées par couches, avec des trous ; plus épais vers le bord avant.
        // Dans une couche, deux pièces ne se chevauchent jamais ; les couches du dessus retombent
        // en biais sur celles du dessous pendant le tassement.
        val thick = CoinDims.HALF_HEIGHT * 2 + .02f
        fun scatter(zFrom: Float, zTo: Float, y0: Float, level: Int, density: (Float) -> Float) {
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
        val z0 = pusherFront + r + .1f
        val z1 = front - r
        if (machine == CpMachine.BIG_COINS) {
            scatter(z0, z1, .01f, 0) { t -> .4f + .3f * t }
            scatter(z0 + 4f, z1, .01f, 1) { t -> .15f * t }
        } else {
            scatter(z0, z1, .01f, 0) { t -> .45f + .4f * t }
            scatter(z0 + 1f, z1, .01f, 1) { t -> .12f + .35f * t }
            scatter(z0 + 4f, z1, .01f, 2) { t -> .2f * t }
        }
        scatter(wallFace + r + .1f, pusherFront - r - .1f, pusherTop + .01f, 0) { .5f }

        return CpLevel(hw, front, back, dropZ = wallFace + .9f, dropY = 2.8f, aimY = pusherTop,
            solids = solids, decor = decor, pushers = listOf(pusher),
            coins = pile ?: coins, settled = pile != null, coinRadius = r, hullSides = machine.hullSides)
    }
}
