package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Le feu d'artifice d'un niveau fini : des fusées partent du bas du terrain à des moments et des endroits tirés au
 * hasard, montent en sifflant et éclatent en formes variées (pivoine, anneau, saule, crépitements, palmier, double,
 * stroboscope, cœur), de couleurs tirées elles aussi. Plus le niveau finit avec d'étoiles, plus le tir est nourri.
 * Rien ne se répète d'une fois à l'autre : le hasard part de l'horloge.
 */
class PaFireworks(private val out: PaOut) {
    private val x = FloatArray(MAX); private val y = FloatArray(MAX)
    private val vx = FloatArray(MAX); private val vy = FloatArray(MAX)
    private val life = FloatArray(MAX); private val span = FloatArray(MAX)
    private val kind = ByteArray(MAX); private val ramp = ByteArray(MAX); private val shape = ByteArray(MAX)
    private val drag = FloatArray(MAX); private val fall = FloatArray(MAX)
    private val trail = BooleanArray(MAX)
    private var next = 0
    private var rng = System.nanoTime().toInt() or 1
    private var clock = 0f

    private var on = false
    private var stars = 1
    private var wait = 0f
    /** Les fusées d'une salve, chacune avec son retard. */
    private val salvo = FloatArray(6)
    private var popCool = 0f
    private var crackleCool = 0f

    private fun rnd(): Float { rng = rng xor (rng shl 13); rng = rng xor (rng ushr 17); rng = rng xor (rng shl 5); return (rng ushr 8) / 16777216f }
    private fun pick(n: Int) = (rnd() * n).toInt().coerceAtMost(n - 1)

    /** Le spectacle commence ; [stars] de 1 à 3 règle sa générosité. */
    fun start(stars: Int) {
        on = true; this.stars = stars.coerceIn(1, 3); salvo.fill(-1f)
        // Une ouverture : deux ou trois fusées presque ensemble.
        for (k in 0 until 2 + pick(2)) salvo[k] = k * (.08f + rnd() * .12f)
        wait = 1f + rnd() * .5f
    }

    fun stop() { on = false; java.util.Arrays.fill(life, 0f) }

    private fun add(k: Int, px: Float, py: Float, pvx: Float, pvy: Float, time: Float, r: Int, d: Float = 1.2f, g: Float = 70f, tr: Boolean = false, sh: Int = 0): Int {
        val i = next; next = (next + 1) % MAX
        kind[i] = k.toByte(); x[i] = px; y[i] = py; vx[i] = pvx; vy[i] = pvy
        life[i] = time; span[i] = time; ramp[i] = r.toByte(); drag[i] = d; fall[i] = g; trail[i] = tr; shape[i] = sh.toByte()
        return i
    }

    private fun launch() {
        val px = 30f + rnd() * (Pa.FW - 60f)
        // Elle éclate près du sommet de sa montée : la vitesse de départ choisit la hauteur.
        val top = 50f + rnd() * 260f
        val v = sqrt(2f * ROCKET_G * (Pa.FH - top))
        add(ROCKET, px, Pa.FH.toFloat(), (rnd() - .5f) * 40f, -v, 4f, GOLD, 0f, ROCKET_G, sh = pick(SHAPES))
    }

    private fun burst(px: Float, py: Float, form: Int) {
        val a = pick(RAMPS.size)
        var b = pick(RAMPS.size); if (b == a) b = (b + 1) % RAMPS.size
        val v = 70f + rnd() * 50f
        when (form) {
            PEONY -> sphere(px, py, 55 + pick(30), v, a, 1.3f + rnd() * .5f, rnd() < .4f)
            RING -> {
                // Un anneau vu de biais : penché et aplati au hasard.
                val n = 32 + pick(12); val flat = .35f + rnd() * .65f; val tilt = rnd() * 3.1416f
                val ct = cos(tilt); val st = sin(tilt)
                for (k in 0 until n) {
                    val t = k * 6.2832f / n; val ux = cos(t); val uy = sin(t) * flat
                    add(STAR, px, py, (ux * ct - uy * st) * v, (ux * st + uy * ct) * v, 1.2f + rnd() * .3f, a, 1.6f, 50f)
                }
                if (rnd() < .5f) sphere(px, py, 14, v * .3f, b, 1f, false)
            }
            WILLOW -> sphere(px, py, 60 + pick(20), v * .9f, if (rnd() < .7f) GOLD else SILVER, 2.4f + rnd() * .6f, true, d = 2.6f, g = 34f)
            CRACKLE -> sphere(px, py, 40 + pick(16), v, a, 1f + rnd() * .3f, false, sh = 1)
            DOUBLE -> { sphere(px, py, 50, v * 1.1f, a, 1.5f, false); sphere(px, py, 26, v * .5f, b, 1.2f, false) }
            PALM -> {
                val n = 6 + pick(4); val turn = rnd() * 6.2832f
                for (k in 0 until n) {
                    val t = turn + k * 6.2832f / n; val s = v * (1.1f + rnd() * .2f)
                    add(STAR, px, py, cos(t) * s, sin(t) * s - 20f, 1.8f + rnd() * .4f, a, 1.4f, 60f, true)
                }
                sphere(px, py, 20, v * .4f, b, .9f, false)
            }
            STROBE -> sphere(px, py, 50 + pick(20), v, if (rnd() < .5f) SILVER else a, 1.6f + rnd() * .5f, false, sh = 2)
            else -> {
                // Un cœur : la courbe classique, lancée depuis le point d'éclatement.
                val n = 44; val k0 = v / 17f
                for (k in 0 until n) {
                    val t = k * 6.2832f / n
                    val hx = 16f * sin(t) * sin(t) * sin(t)
                    val hy = -(13f * cos(t) - 5f * cos(2 * t) - 2f * cos(3 * t) - cos(4 * t))
                    add(STAR, px, py, hx * k0, hy * k0, 1.4f, if (rnd() < .5f) PINK else RED, 1.8f, 30f)
                }
            }
        }
        // L'éclair de l'éclatement.
        add(FLASH, px, py, 0f, 0f, .09f, a, 0f, 0f)
        if (popCool <= 0f) { out.sfx(PaSfx.POP); popCool = .3f }
    }

    /** Une sphère d'étoiles vue de face : les directions tirées en trois dimensions, le bord un peu plus dense. */
    private fun sphere(px: Float, py: Float, n: Int, v: Float, r: Int, time: Float, tr: Boolean, d: Float = 1.3f, g: Float = 70f, sh: Int = 0) {
        for (k in 0 until n) {
            val z = rnd() * 2f - 1f; val rr = sqrt(1f - z * z); val t = rnd() * 6.2832f
            val s = v * (.92f + rnd() * .16f)
            add(STAR, px, py, cos(t) * rr * s, sin(t) * rr * s, time * (.8f + rnd() * .4f), r, d, g, tr, sh)
        }
    }

    fun step(dt: Float) {
        clock += dt
        if (popCool > 0f) popCool -= dt
        if (crackleCool > 0f) crackleCool -= dt
        if (on) {
            for (k in salvo.indices) if (salvo[k] >= 0f) { salvo[k] -= dt; if (salvo[k] < 0f) { salvo[k] = -1f; launch() } }
            wait -= dt
            if (wait <= 0f) {
                // Parfois une salve, le plus souvent une fusée seule ; plus d'étoiles, plus de fusées.
                if (rnd() < .18f + .07f * stars) { for (k in 0 until 2 + pick(3)) if (salvo[k] < 0f) salvo[k] = k * (.06f + rnd() * .14f) }
                else launch()
                wait = (.25f + rnd() * .75f) / (.7f + .2f * stars)
            }
        }
        for (i in 0 until MAX) {
            if (life[i] <= 0f) continue
            life[i] -= dt
            val k = kind[i].toInt()
            vy[i] += fall[i] * dt
            if (drag[i] > 0f) { val f = 1f - drag[i] * dt; vx[i] *= f; vy[i] *= f }
            x[i] += vx[i] * dt; y[i] += vy[i] * dt
            if (k == ROCKET) {
                // Quelques braises tombent de la queue de la fusée.
                if (rnd() < .5f) add(SPARK, x[i], y[i] + 2f, (rnd() - .5f) * 20f, 20f + rnd() * 30f, .25f + rnd() * .25f, GOLD, 1f, 60f)
                if (vy[i] > -45f) { life[i] = 0f; burst(x[i], y[i], shape[i].toInt()) }
            } else if (k == STAR && shape[i].toInt() == 1 && life[i] <= 0f) {
                // Crépitement : l'étoile finit en petits éclats blancs.
                for (n in 0 until 2) add(SPARK, x[i], y[i], (rnd() - .5f) * 50f, (rnd() - .5f) * 50f, .06f + rnd() * .1f, SILVER, 3f, 0f)
            }
        }
    }

    fun draw(s: PxScreen, ox: Int, oy: Int) {
        val frame = (clock * 60f).toInt()
        for (i in 0 until MAX) {
            if (life[i] <= 0f) continue
            val px = ox + x[i]; val py = oy + y[i]
            val age = 1f - life[i] / span[i]
            val shades = RAMPS[ramp[i].toInt()]
            when (kind[i].toInt()) {
                ROCKET -> {
                    s.line(px.toInt(), py.toInt(), (px - vx[i] * .04f).toInt(), (py - vy[i] * .04f).toInt(), PxPal.ORANGE)
                    s.rect(px.toInt(), py.toInt(), 1, 2, PxPal.WHITE)
                }
                FLASH -> { s.disc(px, py, 7f - age * 4f, shades[1]); s.disc(px, py, 4f - age * 3f, PxPal.WHITE) }
                SPARK -> s.px(px.toInt(), py.toInt(), shades[(age * 3f).toInt().coerceIn(0, 3)])
                else -> {
                    // Stroboscope : l'étoile s'éteint une image sur trois, chacune à son rythme.
                    if (shape[i].toInt() == 2 && age > .3f && (frame + i) % 3 == 0) continue
                    val c = if (age < .08f) PxPal.WHITE else shades[(1 + age * 3f).toInt().coerceIn(1, 3)]
                    if (trail[i]) s.line(px.toInt(), py.toInt(), (px - vx[i] * .07f).toInt(), (py - vy[i] * .07f).toInt(), shades[3])
                    if (age < .35f) s.rect(px.toInt(), py.toInt(), 2, 2, c) else s.px(px.toInt(), py.toInt(), c)
                }
            }
        }
    }

    private companion object {
        const val MAX = 1600
        const val ROCKET_G = 160f
        const val ROCKET = 0; const val STAR = 1; const val SPARK = 2; const val FLASH = 3
        const val PEONY = 0; const val RING = 1; const val WILLOW = 2; const val CRACKLE = 3; const val DOUBLE = 4
        const val PALM = 5; const val STROBE = 6
        /** Le cœur est le dernier rang : plus rare, il n'a qu'une chance sur [SHAPES]. */
        const val SHAPES = 8
        /** Couleurs : du blanc de l'éclat au plus sombre de la fin. */
        val RAMPS = arrayOf(
            intArrayOf(PxPal.WHITE, PxPal.PINK, PxPal.RED, PxPal.MAROON),
            intArrayOf(PxPal.WHITE, PxPal.YELLOW, PxPal.ORANGE, PxPal.FLAME),
            intArrayOf(PxPal.WHITE, PxPal.LIME, PxPal.GREEN, PxPal.of('d')),
            intArrayOf(PxPal.WHITE, PxPal.CYAN, PxPal.BLUE, PxPal.DEEP),
            intArrayOf(PxPal.WHITE, PxPal.PINK, PxPal.VIOLET, PxPal.PURPLE),
            intArrayOf(PxPal.WHITE, PxPal.AQUA, PxPal.SKY, PxPal.BLUE),
            intArrayOf(PxPal.WHITE, PxPal.PALE, PxPal.GREY, PxPal.STEEL)
        )
        const val RED = 0; const val GOLD = 1; const val PINK = 4; const val SILVER = 6
    }
}
