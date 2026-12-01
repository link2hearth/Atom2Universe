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
 * Ils se posent après la lumière du soir (sinon elle les éteindrait), seulement là où le ciel est resté nu : [begin],
 * juste après le dessin du ciel (avant les nuages), note chaque pixel qu'ils vont prendre et la couleur du ciel à cet
 * endroit ; [keep], avant la lumière, garde ceux que rien n'a recouverts ; [finish], après elle, les pose. Un nuage ou
 * une colline passe donc devant la lune, pixel par pixel. (Avant le 29/11 au soir : une copie et une comparaison de
 * toute la couche du ciel à chaque image de nuit, quelque 170 000 pixels, pour un millier de pixels posés.)
 *
 * La lune : une sphère éclairée par la géométrie des phases de Trébuchet ([MoonLight] : le terminateur tombe où il doit,
 * la lumière cendrée au croissant), en cinq tons et ses mers sombres, à la finesse de la couche. Un cycle de [MOON_DAYS]
 * journées du jeu (nouvelle, croissant, quartier, gibbeuse, pleine…) ; elle se lève derrière les collines au soir,
 * passe haut à minuit, se couche à l'aube, orangée près de l'horizon. Son image n'est refaite que si la phase ou sa
 * teinte a bougé.
 */
internal class RpgNightSky {
    /** Les pixels à poser : leur place dans la couche, leur couleur, la couleur du ciel nu à cet endroit ; [count] notés. */
    private var at = IntArray(256)
    private var color = IntArray(256)
    private var bare = IntArray(256)
    private var count = 0
    private var rows = 0

    private fun put(on: PxScreen, x: Int, y: Int, c: Int) {
        if (x < 0 || y < 0 || x >= on.w || y >= rows) return
        if (count == at.size) { at = at.copyOf(count * 2); color = color.copyOf(count * 2); bare = bare.copyOf(count * 2) }
        val i = y * on.w + x
        at[count] = i; color[count] = c; bare[count] = on.buf[i]; count++
    }

    /**
     * Sur une couche à elle (couches gardées du décor) : rien d'autre n'y est dessiné, ce qui passe devant est posé
     * par-dessus elle ; [keep] n'a rien à filtrer.
     */
    var alone = false
    private var prevAt = IntArray(0)
    private var prevColor = IntArray(0)
    private var prevCount = -1

    /** Les pixels notés par [begin] sont-ils exactement ceux de l'image d'avant ? (Puis ils deviennent ceux d'avant.) */
    fun same(): Boolean {
        var same = count == prevCount
        if (same) for (j in 0 until count) if (at[j] != prevAt[j] || color[j] != prevColor[j]) { same = false; break }
        if (!same) {
            if (prevAt.size < count) { prevAt = IntArray(at.size); prevColor = IntArray(at.size) }
            System.arraycopy(at, 0, prevAt, 0, count); System.arraycopy(color, 0, prevColor, 0, count)
            prevCount = count
        }
        return same
    }

    /** Oublie l'image d'avant : la prochaine sera posée en entier. */
    fun forget() { prevCount = -1 }

    /** La première et la dernière ligne (exclue) des pixels notés sur une couche de [w] de large ; (0, 0) sans pixel. */
    fun rowsFrom(w: Int): Int { var m = Int.MAX_VALUE; for (j in 0 until count) m = minOf(m, at[j] / w); return if (count == 0) 0 else m }
    fun rowsTo(w: Int): Int { var m = -1; for (j in 0 until count) m = maxOf(m, at[j] / w); return m + 1 }

    /** Avant la lumière : ne garde que les pixels restés comme le ciel les avait laissés (le ciel nu). */
    fun keep(on: PxScreen) {
        if (alone) return
        val buf = on.buf
        var n = 0
        for (j in 0 until count) if (buf[at[j]] == bare[j]) { at[n] = at[j]; color[n] = color[j]; n++ }
        count = n
    }

    /** Après la lumière : les pose (dans l'ordre : la lune devant les étoiles, l'étoile filante devant tout). */
    fun finish(on: PxScreen) {
        val buf = on.buf
        for (j in 0 until count) buf[at[j]] = color[j]
        count = 0
    }

    /**
     * Juste après le dessin du ciel : note étoiles, lune et étoile filante sur [on] ([k] pixels par pixel du jeu, ses
     * [rows] premières lignes, bande de [w] pixels du jeu, chemin à [ground]) à l'heure [time], au moment [part] de la
     * journée [day] ; [stars] : la part des étoiles (0 le jour, 1 la nuit) ; [field] : le champ d'étoiles de la bande (4
     * nombres par étoile, voir RpgBackdrop.starField) ; [whole] : la lune fait sa course sur toute la journée (un décor
     * sans journée, toujours de nuit). Rien n'est encore posé : voir [keep] et [finish].
     */
    fun begin(on: PxScreen, k: Int, w: Int, ground: Int, rows: Int, time: Float, part: Float, day: Long, stars: Float,
              field: IntArray, fieldRows: Int, whole: Boolean = false) {
        count = 0
        this.rows = rows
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
        moon(on, k, w, ground, part, day, whole)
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

    private fun moon(on: PxScreen, k: Int, w: Int, ground: Int, part: Float, day: Long, whole: Boolean) {
        val u = if (whole) part else (part - MOON_RISE) / (MOON_SET - MOON_RISE)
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
        // Fini, ou une horloge revenue en arrière (une scène refaite) : sinon elle resterait figée dans le ciel.
        if (t >= 1f || t < 0f) { shootAt = -1f; return }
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
