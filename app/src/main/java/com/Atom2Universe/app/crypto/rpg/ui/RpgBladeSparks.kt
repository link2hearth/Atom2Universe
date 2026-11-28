package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxScreen
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ce qui scintille autour de l'épée d'un habit aux dessins intacts (Shaia, le bandit, la chevalière…), selon la
 * rareté de l'arme (sa demande du 28/11/2026) : rien pour une arme usée, de rares reflets pour une commune, des
 * paillettes qui flottent pour une rare, des étincelles qui jaillissent pour une épique, tout cela plus fort pour une
 * légendaire, et une flamme pour une mythique. Le tout dans les couleurs de l'effet de l'arme.
 *
 * Elles naissent sur le bord de la lame ([RpgArt.HeroLook.dots] : les pixels de la zone épée qui touchent le vide).
 * Les places et les tailles se comptent en pixels du dessin ; [grain] (la finesse du dessin par rapport à la bande)
 * règle les distances, pour qu'une étincelle file aussi loin chez Shaia que chez le bandit.
 */
class RpgBladeSparks(private val cap: Int = 220) {
    private val x = FloatArray(cap)
    private val y = FloatArray(cap)
    private val vx = FloatArray(cap)
    private val vy = FloatArray(cap)
    private val age = FloatArray(cap)
    private val life = FloatArray(cap)
    private val size = FloatArray(cap)
    private val kind = IntArray(cap)
    private var n = 0
    private var owed = 0f
    private val rnd = java.util.Random()

    fun clear() { n = 0; owed = 0f }

    /**
     * Avance de [dt] secondes et fait naître celles qui viennent, sur les points [dots] de l'image montrée (comptés depuis
     * ses pieds, posés en ([footX], [footY])). [level] : la rareté de l'arme (0, usée : rien). [busy] : il frappe, elles
     * viennent plus nombreuses ; [walking] : il court, celles qui flottent restent en arrière.
     */
    fun step(dt: Float, level: Int, dots: IntArray?, footX: Float, footY: Float, grain: Float, busy: Boolean, walking: Boolean) {
        val d = dt.coerceIn(0f, .1f)
        val back = if (walking) WALK_DRIFT * grain * d else 0f
        var k = 0
        for (i in 0 until n) {
            age[i] += d
            if (age[i] >= life[i]) continue
            when (kind[i]) {
                SPARK -> { vy[i] += GRAVITY * grain * d; val drag = 1f - 2f * d; vx[i] *= drag; vy[i] *= drag }
                MOTE -> { val drag = 1f - 1.5f * d; vx[i] *= drag; vy[i] *= drag }
                // La flamme ondule en montant.
                FLAME -> { vx[i] = vx[i] * (1f - 3f * d) + (rnd.nextFloat() - .5f) * 40f * grain * d; vy[i] *= 1f - .6f * d }
            }
            x[i] += vx[i] * d - (if (kind[i] == GLINT) 0f else back)
            y[i] += vy[i] * d
            if (k != i) {
                x[k] = x[i]; y[k] = y[i]; vx[k] = vx[i]; vy[k] = vy[i]
                age[k] = age[i]; life[k] = life[i]; size[k] = size[i]; kind[k] = kind[i]
            }
            k++
        }
        n = k
        if (level < 1 || level >= RATE.size || dots == null || dots.isEmpty()) { owed = 0f; return }
        owed += RATE[level] * (if (busy) BUSY else 1f) * d
        while (owed >= 1f) {
            owed -= 1f
            if (n < cap) born(level, dots, footX, footY, grain)
        }
    }

    private fun born(level: Int, dots: IntArray, footX: Float, footY: Float, grain: Float) {
        val mix = MIX[level]
        val r = rnd.nextFloat()
        var kd = when { r < mix[0] -> GLINT; r < mix[1] -> MOTE; r < mix[2] -> SPARK; else -> FLAME }
        var v = dots[rnd.nextInt(dots.size)]
        // La flamme monte du dessus de la lame : sinon elle la couvrirait.
        if (kd == FLAME) {
            var tries = 0
            while (v and 1 == 0 && tries++ < 8) v = dots[rnd.nextInt(dots.size)]
            if (v and 1 == 0) kd = SPARK
        }
        val i = n++
        x[i] = footX + dotX(v) + .5f
        y[i] = footY + dotY(v) + .5f
        age[i] = 0f
        kind[i] = kd
        val a = rnd.nextFloat() * 2f * PI.toFloat()
        when (kd) {
            GLINT -> {
                vx[i] = 0f; vy[i] = 0f
                life[i] = .25f + rnd.nextFloat() * .2f
                size[i] = maxOf(1f, (GLINT_ARM[level] * grain).roundToInt().toFloat())
            }
            MOTE -> {
                val sp = (1.5f + rnd.nextFloat() * 2.5f) * grain
                vx[i] = kotlin.math.cos(a) * sp; vy[i] = sin(a) * sp - 3f * grain
                life[i] = .5f + rnd.nextFloat() * .5f
                size[i] = ceil(grain * .5f)
            }
            SPARK -> {
                val sp = (6f + rnd.nextFloat() * 8f) * grain
                vx[i] = kotlin.math.cos(a) * sp; vy[i] = -kotlin.math.abs(sin(a)) * sp * .8f - 2f * grain
                life[i] = .22f + rnd.nextFloat() * .22f
                size[i] = 1f
            }
            else -> {
                vx[i] = (rnd.nextFloat() - .5f) * 3f * grain
                vy[i] = -(8f + rnd.nextFloat() * 7f) * grain
                life[i] = .28f + rnd.nextFloat() * .22f
                size[i] = (.6f + rnd.nextFloat() * .6f) * grain
            }
        }
    }

    /** Les dessine sur [s], dans les tons de [ramp] (du sombre au presque blanc) : les plus vieilles d'abord, les jeunes par-dessus. */
    fun draw(s: PxScreen, ramp: IntArray) {
        fun tone(k: Int) = ramp[k.coerceIn(0, ramp.size - 1)]
        val top = ramp.size - 1
        for (i in 0 until n) {
            val t = age[i] / life[i]
            val ix = x[i].toInt(); val iy = y[i].toInt()
            when (kind[i]) {
                GLINT -> {
                    // Une petite croix qui s'ouvre puis se referme.
                    val arm = (size[i] * sin(PI.toFloat() * t)).roundToInt()
                    s.px(ix, iy, tone(if (arm > 0) top else top - 1))
                    for (k in 1..arm) {
                        val c = tone(if (k == arm && arm > 1) top - 3 else top - 2)
                        s.px(ix - k, iy, c); s.px(ix + k, iy, c); s.px(ix, iy - k, c); s.px(ix, iy + k, c)
                    }
                }
                MOTE -> {
                    // Elle clignote en s'éteignant.
                    if (t > .6f && ((age[i] * 24f).toInt() + i) % 3 == 0) continue
                    val sz = size[i].toInt().coerceAtLeast(1)
                    s.rect(ix, iy, sz, sz, tone(if (t < .4f) top - 1 else top - 2))
                }
                SPARK -> {
                    val tail = .035f
                    s.line((x[i] - vx[i] * tail).toInt(), (y[i] - vy[i] * tail).toInt(), ix, iy, tone(top - 2))
                    s.px(ix, iy, tone(if (t < .6f) top else top - 1))
                }
                else -> {
                    // La flamme : presque blanche à sa naissance, puis de plus en plus sombre, et elle rapetisse.
                    val c = tone(when { t < .2f -> top; t < .45f -> top - 1; t < .7f -> top - 2; else -> top - 3 })
                    val rr = size[i] * (1f - t * .7f)
                    if (rr < 1f) s.px(ix, iy, c) else s.disc(x[i], y[i], rr, c)
                }
            }
        }
    }

    companion object {
        private const val GLINT = 0
        private const val MOTE = 1
        private const val SPARK = 2
        private const val FLAME = 3
        /** Combien en naissent par seconde, par rareté (usée, commune, rare, épique, légendaire, mythique). */
        private val RATE = floatArrayOf(0f, 3f, 9f, 16f, 28f, 80f)
        /** Plus nombreuses pendant un coup. */
        private const val BUSY = 1.8f
        /** Les parts de reflets, paillettes, étincelles (cumulées) ; le reste : la flamme. */
        private val MIX = arrayOf(
            floatArrayOf(1f, 1f, 1f), floatArrayOf(1f, 1f, 1f), floatArrayOf(.5f, 1f, 1f),
            floatArrayOf(.3f, .8f, 1f), floatArrayOf(.25f, .6f, 1f), floatArrayOf(.04f, .1f, .25f))
        /** La longueur des bras d'un reflet à son plus fort, en pixels de la bande, par rareté. */
        private val GLINT_ARM = floatArrayOf(0f, .6f, .8f, 1f, 1.3f, 1.3f)
        /** En pixels de la bande par seconde (au carré pour la pesanteur). */
        private const val GRAVITY = 30f
        private const val WALK_DRIFT = 14f

        /** Un point du bord de la lame : x et y depuis les pieds, et 1 s'il est sur le dessus (rien au-dessus de lui). */
        fun dot(dx: Int, dy: Int, top: Boolean): Int = (dx shl 16) or ((dy and 0x7FFF) shl 1) or (if (top) 1 else 0)
        fun dotX(v: Int): Int = v shr 16
        fun dotY(v: Int): Int = (v shl 16) shr 17
    }
}
