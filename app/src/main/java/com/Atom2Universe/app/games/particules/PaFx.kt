package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Les effets : étincelles, flammes, fumée, braises, bulles, ondes de choc, éclairs. Rien de tout
 * cela ne compte dans le jeu : c'est de l'image, par-dessus la matière. Chaque effet vit un
 * instant et change de couleur en vieillissant, du plus chaud au plus froid de sa palette.
 */
class PaFx {
    private val x = FloatArray(MAX); private val y = FloatArray(MAX)
    private val vx = FloatArray(MAX); private val vy = FloatArray(MAX)
    private val life = FloatArray(MAX); private val span = FloatArray(MAX)
    private val size = FloatArray(MAX)
    private val kind = ByteArray(MAX); private val pal = ByteArray(MAX)
    private val color = IntArray(MAX)
    private var next = 0
    private var rng = 0x1234567
    private var clock = 0f

    // Les éclairs : une ligne brisée qui reste à l'écran un court instant.
    private val boltX = Array(BOLTS) { FloatArray(BOLT_POINTS) }
    private val boltY = Array(BOLTS) { FloatArray(BOLT_POINTS) }
    private val boltN = IntArray(BOLTS)
    private val boltLife = FloatArray(BOLTS)
    private var boltNext = 0

    fun rnd(): Float { rng = rng * 1103515245 + 12345; return ((rng ushr 8) and 0xffff) / 65536f }

    private fun add(k: Int, px: Float, py: Float, pvx: Float, pvy: Float, time: Float, palette: Int, radius: Float, tint: Int = 0) {
        val i = next; next = (next + 1) % MAX
        kind[i] = k.toByte(); x[i] = px; y[i] = py; vx[i] = pvx; vy[i] = pvy
        life[i] = time; span[i] = time; pal[i] = palette.toByte(); size[i] = radius; color[i] = tint
    }

    /** Des éclats d'une couleur, qui giclent puis retombent. */
    fun spark(px: Float, py: Float, tint: Int, count: Int, speed: Float = 100f) {
        repeat(count) {
            val a = rnd() * 6.2831855f; val v = speed * (.3f + rnd() * .7f)
            add(SPARK, px, py, cos(a) * v, sin(a) * v - 20f, .18f + rnd() * .22f, 0, 1f, tint)
        }
    }

    /** Des flammes qui montent en se refroidissant. [palette] : [FIRE], [ACID], [FROST], [PLASMA]. */
    fun flame(px: Float, py: Float, count: Int, spread: Float = 4f, palette: Int = FIRE, force: Float = 1f) {
        repeat(count) {
            add(FLAME, px + (rnd() - .5f) * spread * 2f, py + (rnd() - .5f) * spread, (rnd() - .5f) * 26f * force, -(30f + rnd() * 70f) * force, .25f + rnd() * .35f, palette, 1f + rnd())
        }
    }

    /** Des bouffées qui montent lentement en grossissant. [palette] : [SMOKE], [STEAM] ou [ACID]. */
    fun smoke(px: Float, py: Float, count: Int, spread: Float = 4f, palette: Int = SMOKE) {
        repeat(count) {
            add(PUFF, px + (rnd() - .5f) * spread * 2f, py + (rnd() - .5f) * spread, (rnd() - .5f) * 14f, -(12f + rnd() * 22f), .7f + rnd() * .9f, palette, 1f + rnd() * 1.6f)
        }
    }

    /** Une braise qui flotte vers le haut en se balançant. */
    fun ember(px: Float, py: Float, palette: Int = FIRE) = add(EMBER, px, py, (rnd() - .5f) * 10f, -(14f + rnd() * 26f), 1f + rnd() * 1.4f, palette, rnd() * 6.28f)

    /** Un flocon ou une goutte qui tombe doucement (balle givrante, balle acide). */
    fun fleck(px: Float, py: Float, palette: Int) = add(FLECK, px + (rnd() - .5f) * 6f, py + (rnd() - .5f) * 6f, (rnd() - .5f) * 16f, 8f + rnd() * 26f, .4f + rnd() * .5f, palette, 1f)

    /** Une onde de choc : un cercle qui grandit jusqu'à [radius]. */
    fun ring(px: Float, py: Float, radius: Float, palette: Int = FIRE) = add(RING, px, py, 0f, 0f, .28f, palette, radius)

    /** Une bulle qui crève à la surface d'un liquide. */
    fun bubble(px: Float, py: Float, palette: Int) = add(BUBBLE, px, py, 0f, -6f, .22f + rnd() * .2f, palette, 1.5f + rnd())

    /** Une explosion entière : onde, flammes, fumée, éclats. [force] 1 pour une explosion ordinaire. */
    fun explosion(px: Float, py: Float, force: Float = 1f, palette: Int = FIRE) {
        ring(px, py, 12f * force, palette)
        if (force > 1.2f) ring(px, py, 20f * force, palette)
        flame(px, py, (10 * force).toInt(), 6f * force, palette, 1.3f)
        smoke(px, py - 2f, (4 * force).toInt(), 6f * force)
        spark(px, py, SfPal.YELLOW, (8 * force).toInt(), 160f)
    }

    /** Un éclair le long des [n] points donnés (x dans [xs], y dans [ys]). */
    fun bolt(xs: FloatArray, ys: FloatArray, n: Int) {
        val b = boltNext; boltNext = (boltNext + 1) % BOLTS
        val m = minOf(n, BOLT_POINTS)
        for (k in 0 until m) { boltX[b][k] = xs[k]; boltY[b][k] = ys[k] }
        boltN[b] = m; boltLife[b] = BOLT_TIME
    }

    fun step(dt: Float) {
        clock += dt
        for (b in 0 until BOLTS) if (boltLife[b] > 0f) boltLife[b] -= dt
        for (i in 0 until MAX) {
            if (life[i] <= 0f) continue
            life[i] -= dt
            when (kind[i].toInt()) {
                SPARK -> vy[i] += 220f * dt
                FLAME -> { vx[i] *= 1f - 2.5f * dt; vy[i] *= 1f - 1.2f * dt }
                PUFF -> { vx[i] *= 1f - 1.5f * dt; vy[i] *= 1f - .6f * dt }
                EMBER -> vx[i] = sin(clock * 5f + size[i]) * 12f
                FLECK -> vy[i] += 60f * dt
            }
            x[i] += vx[i] * dt; y[i] += vy[i] * dt
        }
    }

    fun draw(s: SfScreen, ox: Int, oy: Int) {
        for (i in 0 until MAX) {
            if (life[i] <= 0f) continue
            val px = ox + x[i]; val py = oy + y[i]
            val age = 1f - life[i] / span[i]
            val shades = PALETTES[pal[i].toInt()]
            val c = shades[(age * shades.size).toInt().coerceIn(0, shades.size - 1)]
            when (kind[i].toInt()) {
                SPARK -> s.px(px.toInt(), py.toInt(), color[i])
                FLAME -> if (age < .5f && size[i] > 1.4f) s.rect(px.toInt(), py.toInt(), 2, 2, c) else s.px(px.toInt(), py.toInt(), c)
                PUFF -> s.disc(px, py, size[i] * (.6f + age * .9f), c)
                EMBER -> s.px(px.toInt(), py.toInt(), if ((clock * 12f + size[i]).toInt() and 1 == 0) shades[1] else shades[2])
                FLECK -> s.px(px.toInt(), py.toInt(), c)
                RING -> s.ring(px, py, 2f + size[i] * age, c, age > .6f)
                BUBBLE -> if (age < .7f) s.ring(px, py, size[i], shades[1]) else { s.px((px - size[i] - 1f).toInt(), (py - 1f).toInt(), shades[0]); s.px((px + size[i] + 1f).toInt(), (py - 1f).toInt(), shades[0]); s.px(px.toInt(), (py - size[i] - 1f).toInt(), shades[0]) }
            }
        }
        for (b in 0 until BOLTS) {
            if (boltLife[b] <= 0f) continue
            val fresh = boltLife[b] > BOLT_TIME * .45f
            for (k in 0 until boltN[b] - 1) {
                val x0 = ox + boltX[b][k].roundToInt(); val y0 = oy + boltY[b][k].roundToInt()
                val x1 = ox + boltX[b][k + 1].roundToInt(); val y1 = oy + boltY[b][k + 1].roundToInt()
                if (fresh) { s.line(x0 - 1, y0, x1 - 1, y1, SfPal.CYAN); s.line(x0 + 1, y0, x1 + 1, y1, SfPal.YELLOW) }
                s.line(x0, y0, x1, y1, if (fresh) SfPal.WHITE else SfPal.CYAN)
            }
        }
    }

    companion object {
        const val MAX = 480
        const val BOLTS = 3
        const val BOLT_POINTS = 16
        const val BOLT_TIME = .22f
        private const val SPARK = 0
        private const val FLAME = 1
        private const val PUFF = 2
        private const val EMBER = 3
        private const val FLECK = 4
        private const val RING = 5
        private const val BUBBLE = 6
        /** Les palettes, du plus chaud (jeune) au plus froid (mourant). */
        const val FIRE = 0
        const val ACID = 1
        const val FROST = 2
        const val PLASMA = 3
        const val SMOKE = 4
        const val STEAM = 5
        private val PALETTES = arrayOf(
            intArrayOf(SfPal.WHITE, SfPal.YELLOW, SfPal.ORANGE, SfPal.FLAME, SfPal.RED, SfPal.MAROON),
            intArrayOf(SfPal.CREAM, SfPal.of('g'), SfPal.LIME, SfPal.GREEN, SfPal.of('d')),
            intArrayOf(SfPal.WHITE, SfPal.CYAN, SfPal.SKY, SfPal.BLUE, SfPal.DEEP),
            intArrayOf(SfPal.WHITE, SfPal.PINK, SfPal.VIOLET, SfPal.PURPLE, SfPal.of('l')),
            intArrayOf(SfPal.GREY, SfPal.STEEL, SfPal.STEEL, SfPal.SLATE, SfPal.NAVY),
            intArrayOf(SfPal.WHITE, SfPal.PALE, SfPal.GREY, SfPal.STEEL, SfPal.SLATE)
        )
    }
}
