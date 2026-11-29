package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.trebuchet.MoonLight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Le ciel de nuit d'un décor dont le ciel est une couche fine (le grand chêne, 29/11/2026) : les étoiles, la lune et
 * ses phases, les étoiles filantes. Rien ne suit le défilement : ils sont au bout du ciel, seule l'heure les déplace.
 *
 * Ils se posent après la lumière du soir (sinon elle les éteindrait), seulement là où le ciel est resté nu : [mask]
 * compare la couche du ciel juste après son dessin (avant les nuages) à ce qu'elle est devenue ; un nuage ou une colline
 * passe donc devant la lune, pixel par pixel.
 *
 * La lune : une sphère éclairée par la géométrie des phases de Trébuchet ([MoonLight] : le terminateur tombe où il doit,
 * la lumière cendrée au croissant), en cinq tons et ses mers sombres, à la finesse de la couche. Un cycle de [MOON_DAYS]
 * journées du jeu (nouvelle, croissant, quartier, gibbeuse, pleine…) ; elle se lève derrière les collines au soir,
 * passe haut à minuit, se couche à l'aube, orangée près de l'horizon. Son image n'est refaite que si la phase ou sa
 * teinte a bougé.
 */
internal class RpgNightSky {
    private var bare = ByteArray(0)
    private var rows = 0
    private var stride = 0

    /** Note les pixels de [on] restés comme le ciel les avait laissés ([shot], ses [rows] premières lignes) : le ciel nu. */
    fun mask(on: PxScreen, shot: IntArray, rows: Int) {
        val n = rows * on.w
        if (bare.size < n) bare = ByteArray(n)
        val buf = on.buf
        for (i in 0 until n) bare[i] = if (buf[i] == shot[i]) 1 else 0
        this.rows = rows; stride = on.w
    }

    private fun put(on: PxScreen, x: Int, y: Int, c: Int) {
        if (x < 0 || y < 0 || x >= stride || y >= rows) return
        val i = y * stride + x
        if (bare[i].toInt() != 0) on.buf[i] = c
    }

    /**
     * Pose étoiles, lune et étoile filante sur [on] ([k] pixels par pixel du jeu, bande de [w] pixels du jeu, chemin à
     * [ground]) à l'heure [time], au moment [part] de la journée [day] ; [stars] : la part des étoiles (0 le jour, 1 la
     * nuit) ; [field] : le champ d'étoiles de la bande (4 nombres par étoile, voir RpgBackdrop.starField).
     */
    fun draw(on: PxScreen, k: Int, w: Int, ground: Int, time: Float, part: Float, day: Long, stars: Float,
             field: IntArray, fieldRows: Int) {
        val high = (ground * 55 / 100).coerceAtLeast(1)
        val count = (stars * field.size / 4).toInt()
        for (n in 0 until count) {
            val x = field[n * 4]
            if (x >= w) continue
            val y = field[n * 4 + 1] * high / fieldRows
            val tw = field[n * 4 + 3]
            val glow = if (tw == 0) field[n * 4 + 2] else ((sin(time * tw * .01f + n * 2.3f) + 1f) * 1.5f).toInt().coerceIn(0, 2)
            star(on, x * k + k / 2, y * k + k / 2, glow, STAR_TINTS[n % STAR_TINTS.size], k)
        }
        moon(on, k, w, ground, part, day)
        if (stars > .6f) meteor(on, k, w, high, time)
    }

    /** Une étoile : un point terne, un carré pâle, une petite croix brillante (à la finesse de la couche). */
    private fun star(on: PxScreen, x: Int, y: Int, glow: Int, tint: Int, k: Int) {
        when (glow) {
            0 -> put(on, x, y, STAR_DIM)
            1 -> { put(on, x, y, tint); if (k >= 3) { put(on, x + 1, y, tint); put(on, x, y + 1, tint); put(on, x + 1, y + 1, STAR_DIM) } }
            else -> {
                put(on, x, y, WHITE)
                if (k >= 2) { put(on, x - 1, y, tint); put(on, x + 1, y, tint); put(on, x, y - 1, tint); put(on, x, y + 1, tint) }
            }
        }
    }

    // ---- la lune ----------------------------------------------------------------------------------------------------
    private var sprite = IntArray(0)
    private var spriteR = 0
    private var drawnPhase = -1f
    private var drawnWarm = -1

    private fun moon(on: PxScreen, k: Int, w: Int, ground: Int, part: Float, day: Long) {
        val u = (part - MOON_RISE) / (MOON_SET - MOON_RISE)
        if (u <= 0f || u >= 1f) return
        // La phase : 0 nouvelle, ½ pleine ; elle avance doucement au fil des journées du jeu.
        val phase = (((day % MOON_DAYS) + part) / MOON_DAYS).toFloat()
        val arc = sin(PI.toFloat() * u)
        val cx = w * (.88f - .76f * u)
        val cy = ground * (.80f - .66f * arc)
        // Près de l'horizon elle est orangée.
        val warm = ((1f - arc) * 4f).toInt().coerceIn(0, 3)
        val r = (MOON_RADIUS * k).roundToInt().coerceAtLeast(3)
        if (r != spriteR || abs(phase - drawnPhase) > .25f / r / MOON_DAYS * 4f || warm != drawnWarm) paint(r, phase, warm)
        val left = (cx * k).roundToInt() - r; val top = (cy * k).roundToInt() - r
        val size = 2 * r
        for (y in 0 until size) for (x in 0 until size) {
            val c = sprite[y * size + x]
            if (c != 0) put(on, left + x, top + y, c)
        }
    }

    /** L'image de la lune de rayon [r] à la phase [phase] ([warm] : 0 haute et blanche, 3 au ras de l'horizon). */
    private fun paint(r: Int, phase: Float, warm: Int) {
        val size = 2 * r
        if (sprite.size != size * size) sprite = IntArray(size * size)
        val lit = (1f - cos(2f * PI.toFloat() * phase)) / 2f
        val waxing = phase < .5f
        val sx = MoonLight.sunX(lit, waxing); val sz = MoonLight.sunZ(lit)
        val ash = lit < ASH_BELOW
        val t = warm / 3f
        val tones = IntArray(MOON.size) { mix(MOON[it], WARM[it], t * .7f) }
        for (py in 0 until size) for (px in 0 until size) {
            val u = (px + .5f - r) / r; val v = -(py + .5f - r) / r
            val d2 = u * u + v * v
            val i = py * size + px
            if (d2 > 1f) { sprite[i] = 0; continue }
            val inc = MoonLight.incidence(u, v, sx, sz)
            if (inc <= 0f) { sprite[i] = if (ash) EARTHSHINE else 0; continue }
            // Ses mers : des taches plus sombres, à leur place sur la face visible (vue de l'hémisphère nord).
            var albedo = 1f
            for (m in MARIA.indices step 3) {
                val dx = u - MARIA[m]; val dy = v - MARIA[m + 1]
                if (dx * dx + dy * dy < MARIA[m + 2] * MARIA[m + 2]) { albedo = .62f; break }
            }
            val b = MoonLight.brightness(inc, 0f) * albedo * (.86f + .14f * sqrt(1f - d2))
            sprite[i] = tones[(b * (tones.size - .01f)).toInt().coerceIn(0, tones.size - 1)]
        }
        spriteR = r; drawnPhase = phase; drawnWarm = warm
    }

    // ---- les étoiles filantes ---------------------------------------------------------------------------------------
    private val rnd = Random(0x57A2)
    private var last = Float.NaN
    private var shootAt = -1f
    private var sx0 = 0f; private var sy0 = 0f; private var sdx = 0f; private var sdy = 0f; private var slen = 0f

    /** De loin en loin, une étoile filante file en diagonale dans le haut du ciel, sa traîne qui s'éteint. */
    private fun meteor(on: PxScreen, k: Int, w: Int, high: Int, time: Float) {
        val dt = if (last.isNaN()) 0f else (time - last).coerceIn(0f, .1f)
        last = time
        if (shootAt < 0f) {
            if (rnd.nextFloat() < dt / METEOR_EVERY) {
                shootAt = time
                sx0 = w * (.15f + rnd.nextFloat() * .7f); sy0 = high * rnd.nextFloat() * .5f
                val right = rnd.nextBoolean()
                sdx = if (right) 1f else -1f; sdy = .35f + rnd.nextFloat() * .3f
                slen = 10f + rnd.nextFloat() * 10f
            }
            return
        }
        val t = (time - shootAt) / METEOR_TIME
        if (t >= 1f) { shootAt = -1f; return }
        // La tête avance de toute sa course ; la traîne s'allonge puis se resserre.
        val run = METEOR_RUN * t
        val tail = slen * sin(PI.toFloat() * t)
        val hx = sx0 + sdx * run; val hy = sy0 + sdy * run
        val steps = (tail * k).toInt()
        val norm = sqrt(1f + sdy * sdy)
        for (s in 0..steps) {
            val back = s / k.toFloat()
            val x = ((hx - sdx * back / norm) * k).roundToInt(); val y = ((hy - sdy * back / norm) * k).roundToInt()
            val f = s / max(1f, steps.toFloat())
            put(on, x, y, if (f < .15f) WHITE else if (f < .5f) STAR_PALE else STAR_DIM)
        }
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(sh: Int) = ((a shr sh and 255) + ((b shr sh and 255) - (a shr sh and 255)) * t).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private companion object {
        const val WHITE = 0xFFFFFFFF.toInt()
        const val STAR_PALE = 0xFFBFD0FF.toInt()
        const val STAR_DIM = 0xFF8494C0.toInt()
        /** Les étoiles brillantes n'ont pas toutes la même couleur : blanches, bleutées, dorées, rosées. */
        val STAR_TINTS = intArrayOf(0xFFDCE6FF.toInt(), 0xFFBFD0FF.toInt(), 0xFFFFF0C8.toInt(), 0xFFDCE6FF.toInt(), 0xFFFFD8D0.toInt())

        /** La lune : son rayon en pixels du jeu, l'heure où elle se lève et se couche (parts de la journée), son cycle en journées. */
        const val MOON_RADIUS = 4.5f
        const val MOON_RISE = .45f
        const val MOON_SET = .95f
        const val MOON_DAYS = 8L
        /** Ses tons, de l'ombre au plein éclat ; vers l'horizon ils glissent vers [WARM]. */
        val MOON = intArrayOf(0xFF7C8296.toInt(), 0xFFA9ACB8.toInt(), 0xFFCFCEC8.toInt(), 0xFFEAE6D4.toInt(), 0xFFFFFBEA.toInt())
        val WARM = intArrayOf(0xFF9A6A58.toInt(), 0xFFC8865E.toInt(), 0xFFE8A466.toInt(), 0xFFF6C07A.toInt(), 0xFFFFDCA0.toInt())
        /** Sa face de nuit, éclairée par la Terre, ne se voit qu'au croissant (moins de [ASH_BELOW] éclairé). */
        const val EARTHSHINE = 0xFF2C4066.toInt()
        const val ASH_BELOW = .3f
        /** Ses mers, en coordonnées du disque (x à droite, y en haut, rayon 1) : x, y, rayon. */
        val MARIA = floatArrayOf(
            -.25f, .45f, .28f,   // mer des Pluies
            .18f, .38f, .17f,    // mer de la Sérénité
            .30f, .10f, .22f,    // mer de la Tranquillité
            .62f, .30f, .13f,    // mer des Crises
            -.55f, .05f, .30f,   // océan des Tempêtes
            -.30f, -.35f, .16f,  // mer des Nuées
            .35f, -.25f, .12f)   // mer de la Fécondité
        /** Une étoile filante toutes les [METEOR_EVERY] secondes de nuit en moyenne ; elle dure [METEOR_TIME] s, file sur [METEOR_RUN] pixels. */
        const val METEOR_EVERY = 45f
        const val METEOR_TIME = .7f
        const val METEOR_RUN = 34f
    }
}
