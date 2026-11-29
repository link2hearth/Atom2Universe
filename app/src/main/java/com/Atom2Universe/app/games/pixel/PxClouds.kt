package com.Atom2Universe.app.games.pixel

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Un ciel vivant, calculé en direct (29/11/2026, d'après les nuages du fond « Grand chêne ») : des nuages de plusieurs
 * genres réels (cumulus, cumulus bourgeonnants, stratocumulus, altocumulus « moutons », cirrus, lenticulaires), chacun une
 * grappe de boules douces (rondes ou étirées) qui ondulent, ramenée à cinq tons en aplats nets, aux contours rongés par
 * un bruit large. Leurs couleurs suivent l'heure ([draw] `part` : blanc le jour, dorés l'après-midi, dessous orange et
 * rose au couchant, mauves au crépuscule, gris bleu la nuit, roses à l'aube).
 *
 * Le vent change de lui-même (calme, brise, vent fort, rafales ; rarement de sens) : il pousse les nuages (les hauts plus
 * vite), les penche, les fait onduler plus, hâte leur fin, et choisit les genres qui naissent (cirrus et lenticulaires
 * par vent fort, bourgeonnants par calme). La couverture du ciel change aussi : un ciel presque nu, puis chargé.
 * Un nuage se forme boule après boule, vit (en gonflant parfois), puis se disperse en morceaux qui fondent.
 *
 * Coût : chaque nuage garde son image (des numéros de ton, la couleur n'est mise qu'à la pose) ; un seul est recalculé
 * par appel, chacun à son tour ; rien n'est alloué image par image. Coordonnées en pixels du jeu ; [draw] pose sur un
 * écran [k] fois plus fin (la couche du ciel), à sa finesse.
 */
class PxClouds(seed: Int) {
    private val rnd = Random(seed)

    /** Le vent du moment, en pixels du jeu par seconde (négatif : vers la gauche) : d'autres effets peuvent le suivre. */
    var wind = -1.1f
        private set
    private var windTo = -1.1f
    private var windAt = 0f
    private var gust = 0f
    private var cover = .6f
    private var coverTo = .6f
    private var coverAt = 0f

    private class Cloud {
        var kind = CUMULUS
        var live = false
        var x = 0f; var alt = 0f; var age = 0f; var form = 0f; var life = 0f; var fade = 0f; var grow = 0f
        var n = 0
        val bx = FloatArray(MAX_BLOBS); val by = FloatArray(MAX_BLOBS)
        val rx = FloatArray(MAX_BLOBS); val ry = FloatArray(MAX_BLOBS)
        val phase = FloatArray(MAX_BLOBS); val delay = FloatArray(MAX_BLOBS)
        var top = 1f
        var noiseX = 0; var noiseY = 0
        // Son image : des numéros de ton (0 : rien, 1 à 5), [pw] × [ph] pixels de la couche, coin haut gauche à ([ox], [oy]) de son pied.
        var pix = ByteArray(0); var pw = 0; var ph = 0; var ox = 0; var oy = 0; var k = 0
        val total get() = form + life + fade
    }

    private var clouds: Array<Cloud> = emptyArray()
    private var span = 0f
    private var last = Float.NaN
    private var turn = 0
    private var field = FloatArray(0)
    private var shine = FloatArray(0)
    private val xs = FloatArray(MAX_BLOBS); private val ys = FloatArray(MAX_BLOBS)
    private val ax = FloatArray(MAX_BLOBS); private val ay = FloatArray(MAX_BLOBS)
    private val tones = IntArray(5)

    /**
     * Pose le ciel sur [s] ([k] pixels de [s] par pixel du jeu), sur une bande large de [w] pixels du jeu dont le chemin
     * commence à la ligne [ground] ; [shift] : le défilement du lointain ; [time] : l'heure en secondes ; [part] : le
     * moment de la journée (0 à 1, comme RpgBackdrop.DAY ; NaN : toujours le plein jour).
     */
    fun draw(s: PxScreen, k: Int, w: Int, ground: Int, shift: Float, time: Float, part: Float = Float.NaN) {
        val dt = if (last.isNaN()) 0f else (time - last).coerceIn(0f, .1f)
        last = time
        val want = (max(w, 200) + 2 * MARGIN).toFloat()
        if (clouds.isEmpty() || want != span) start(want)
        weather(dt, time)
        val shown = (cover * clouds.size + .5f).toInt()
        var alive = 0
        for (c in clouds) if (c.live) alive++
        for (c in clouds) {
            if (!c.live) {
                // Un ciel qui se charge : un nuage de plus se forme, de temps en temps.
                if (alive < shown && rnd.nextFloat() < dt * .25f) { shape(c); alive++ }
                continue
            }
            // Les nuages hauts vont plus vite ; le vent fort hâte leur fin.
            c.x += wind * DRIFT * dt * (.55f + c.alt / 50f)
            val strong = abs(wind)
            c.age += dt * (if (c.age > c.form + c.life) 1f + strong * .08f else 1f)
            if (c.age >= c.total) {
                c.live = false; c.pw = 0; alive--
                if (alive < shown) { shape(c); alive++ }
            }
        }
        palette(part)
        // Un nuage recalculé par appel, chacun à son tour ; ceux qui n'ont pas encore d'image tout de suite.
        for (c in clouds) if (c.live && c.k != k) paint(c, k, time)
        var tries = clouds.size
        while (tries-- > 0) {
            turn = (turn + 1) % clouds.size
            if (clouds[turn].live) { paint(clouds[turn], k, time); break }
        }
        for (c in clouds) if (c.live) blit(s, c, k, ground, shift)
    }

    /** Le vent et la couverture du ciel : chacun vise une valeur tirée au sort, la change de loin en loin, y glisse doucement. */
    private fun weather(dt: Float, time: Float) {
        windAt -= dt
        if (windAt <= 0f) {
            windAt = 40f + rnd.nextFloat() * 80f
            val r = rnd.nextFloat()
            val speed = when {
                r < .15f -> .2f + rnd.nextFloat() * .4f   // calme
                r < .70f -> .8f + rnd.nextFloat() * 1.2f  // brise
                r < .92f -> 2.2f + rnd.nextFloat() * 1.8f // vent fort
                else -> 4.5f + rnd.nextFloat() * 2f       // coup de vent
            }
            // Le plus souvent vers la gauche ; une fois sur sept, l'autre sens.
            windTo = if (rnd.nextFloat() < .14f) speed else -speed
        }
        // Les rafales : par vent fort, la vitesse bat doucement.
        gust = abs(windTo) * .18f * (sin(time * .11f) * .6f + sin(time * .29f + 1f) * .4f)
        wind += (windTo - wind) * min(1f, dt / 12f)
        coverAt -= dt
        if (coverAt <= 0f) {
            coverAt = 70f + rnd.nextFloat() * 120f
            val r = rnd.nextFloat()
            coverTo = when { r < .15f -> .15f; r < .75f -> .45f + rnd.nextFloat() * .3f; else -> .85f + rnd.nextFloat() * .15f }
        }
        cover += (coverTo - cover) * min(1f, dt / 30f)
    }

    private fun start(L: Float) {
        span = L
        val count = max(3, (L / SPACING).roundToInt())
        clouds = Array(count) { Cloud() }
        val shown = (cover * count + .5f).toInt()
        for ((i, c) in clouds.withIndex()) {
            if (i >= shown) continue
            shape(c)
            c.x = (i + rnd.nextFloat() * .6f) * L / shown
            c.age = c.form + rnd.nextFloat() * (c.life + c.fade * .5f)
        }
    }

    /** Le genre d'un nuage qui naît, selon le vent. */
    private fun pickKind(): Int {
        val v = abs(windTo)
        // Poids : cumulus, bourgeonnant, strato, alto, cirrus, lenticulaire.
        val wts = floatArrayOf(5f, if (v < 1.5f) 2f else .3f, 2f + v * .4f, 2f, 1f + v * .8f, if (v > 3f) 1f else 0f)
        var r = rnd.nextFloat() * wts.sum()
        for (i in wts.indices) { r -= wts[i]; if (r < 0f) return i }
        return CUMULUS
    }

    /** Un nouveau nuage : son genre, sa forme, sa vie, sa place (loin des autres). */
    private fun shape(c: Cloud) {
        c.kind = pickKind()
        var n = 0
        fun blob(x: Float, y: Float, rx: Float, ry: Float = rx) {
            if (n == MAX_BLOBS) return
            c.bx[n] = x; c.by[n] = y; c.rx[n] = rx; c.ry[n] = ry; n++
        }
        val f = rnd.nextFloat()
        when (c.kind) {
            CUMULUS -> {
                val wide = 42f + f * 50f
                val main = 6 + rnd.nextInt(4)
                for (i in 0 until main) {
                    val t = (i + .5f) / main
                    val dome = 1f - (2f * t - 1f) * (2f * t - 1f)
                    val r = 6f + rnd.nextFloat() * 3f + dome * (3f + rnd.nextFloat() * 8f) * wide / 80f
                    blob((t - .5f) * wide * .85f + (rnd.nextFloat() - .5f) * 6f, -r * .55f - dome * (1f + rnd.nextFloat() * 6f), r)
                }
                repeat(rnd.nextInt(3)) {
                    val j = rnd.nextInt(main)
                    blob(c.bx[j] + (rnd.nextFloat() - .5f) * c.rx[j], c.by[j] - c.rx[j] * .7f, c.rx[j] * (.55f + rnd.nextFloat() * .25f))
                }
                c.alt = 18f + rnd.nextFloat() * 16f
            }
            CONGESTUS -> {
                // Des tours qui montent : une base large, puis des boules empilées, de plus en plus petites.
                val wide = 34f + f * 26f
                for (i in 0 until 4) blob((i / 3f - .5f) * wide * .8f, -5f, 7f + rnd.nextFloat() * 3f)
                var y = -10f; var r = 10f + rnd.nextFloat() * 3f; var x = (rnd.nextFloat() - .5f) * 6f
                while (n < MAX_BLOBS - 2 && r > 4.5f) {
                    blob(x, y, r)
                    blob(x + (rnd.nextFloat() - .5f) * r * 1.4f, y + r * .3f, r * (.6f + rnd.nextFloat() * .3f))
                    y -= r * (.7f + rnd.nextFloat() * .2f); r *= .8f + rnd.nextFloat() * .08f; x += (rnd.nextFloat() - .5f) * 5f
                }
                c.alt = 14f + rnd.nextFloat() * 8f
            }
            STRATO -> {
                // Une longue nappe basse et bosselée : des boules aplaties côte à côte.
                val wide = 110f + f * 80f
                val m = 9 + rnd.nextInt(5)
                for (i in 0 until m) {
                    val r = 7f + rnd.nextFloat() * 5f
                    blob((i + .5f) / m * wide - wide / 2f + (rnd.nextFloat() - .5f) * 8f, -r * .35f - rnd.nextFloat() * 2f, r * 1.4f, r * .7f)
                }
                c.alt = 12f + rnd.nextFloat() * 10f
            }
            ALTO -> {
                // Les moutons : un champ de petites boules, en rangées qui ondulent.
                val wide = 70f + f * 60f
                val rows = 2 + rnd.nextInt(2)
                val per = (MAX_BLOBS / rows).coerceAtMost(7)
                for (row in 0 until rows) for (i in 0 until per) {
                    if (rnd.nextFloat() < .2f) continue
                    val r = 3f + rnd.nextFloat() * 2.5f
                    blob((i + .5f) / per * wide - wide / 2f + row * 5f + (rnd.nextFloat() - .5f) * 5f,
                        -row * 6f - rnd.nextFloat() * 2f, r * 1.25f, r)
                }
                c.alt = 36f + rnd.nextFloat() * 8f
            }
            CIRRUS -> {
                // Des fils de glace : de longues boules très plates, en éventail.
                val wide = 60f + f * 70f
                val m = 5 + rnd.nextInt(5)
                for (i in 0 until m) {
                    val rx = 9f + rnd.nextFloat() * 14f
                    blob((rnd.nextFloat() - .5f) * wide, -rnd.nextFloat() * 10f, rx, 1.2f + rnd.nextFloat() * 1.6f)
                }
                c.alt = 40f + rnd.nextFloat() * 12f
            }
            else -> {
                // Lenticulaire : des lentilles lisses empilées, au-dessus des montagnes par vent fort.
                val rx = 28f + f * 18f
                val layers = 2 + rnd.nextInt(2)
                for (i in 0 until layers) {
                    val q = 1f - i * .18f
                    blob(i * 2f, -i * 5f - 3f, rx * q, 4f + rnd.nextFloat())
                    blob(i * 2f - rx * .35f * q, -i * 5f - 2.5f, rx * .55f * q, 3.5f)
                    blob(i * 2f + rx * .35f * q, -i * 5f - 2.5f, rx * .55f * q, 3.5f)
                }
                c.alt = 34f + rnd.nextFloat() * 8f
            }
        }
        c.n = n
        var top = 1f
        for (i in 0 until n) {
            c.phase[i] = rnd.nextFloat() * 6.28f
            c.delay[i] = rnd.nextFloat() * (1f - RAMP)
            top = max(top, -(c.by[i] - c.ry[i]))
        }
        c.top = top
        val slow = if (c.kind == CIRRUS || c.kind == ALTO) 1.4f else 1f
        c.form = (32f + rnd.nextFloat() * 20f) * slow
        c.life = 45f + rnd.nextFloat() * 60f
        c.fade = (32f + rnd.nextFloat() * 20f) * slow
        // Un cumulus sur deux gonfle au fil de sa vie (jusqu'à un tiers de plus) ; les autres restent ou se tassent un peu.
        c.grow = if (c.kind <= CONGESTUS && rnd.nextBoolean()) .15f + rnd.nextFloat() * .2f else -.08f + rnd.nextFloat() * .12f
        c.noiseX = rnd.nextInt(NOISE); c.noiseY = rnd.nextInt(NOISE)
        c.age = 0f; c.live = true; c.k = 0
        // Sa place : la plus loin des autres nuages vivants, parmi quelques essais.
        var best = 0f; var bestD = -1f
        repeat(6) {
            val x = rnd.nextFloat() * span
            var d = Float.MAX_VALUE
            for (o in clouds) if (o !== c && o.live) d = min(d, abs(((x - o.x) % span + span * 1.5f) % span - span / 2f))
            if (d > bestD) { bestD = d; best = x }
        }
        c.x = best
    }

    /** L'image du nuage [c] à l'heure [time], à la finesse [k] : des numéros de ton. */
    private fun paint(c: Cloud, k: Int, time: Float) {
        val a = c.age
        // Sa taille et son étalement selon l'âge : il se forme (chaque boule arrive à son tour), vit (et gonfle peut-être),
        // puis se disperse (les boules s'écartent et fondent chacune à son tour).
        val form = (a / c.form).coerceIn(0f, 1f)
        val fade = ((a - c.form - c.life) / c.fade).coerceIn(0f, 1f)
        val lived = ((a - c.form) / c.life).coerceIn(0f, 1f)
        val swell = 1f + c.grow * (lived * lived * (3f - 2f * lived))
        val spread = 1f + .25f * (1f - form) + .7f * fade
        // Le vent : il penche le nuage (le haut part devant), l'étire s'il est de glace, le fait onduler un peu plus
        // (plus ample, jamais plus vite). Penché et étiré d'après le vent établi : les rafales ne le font pas battre.
        val v = wind
        val lean = (v * .07f).coerceIn(-.4f, .4f)
        val stretch = if (c.kind == CIRRUS) 1f + abs(v) * .08f else 1f + abs(v) * .015f
        val sway = .8f + abs(v + gust) * .15f
        val n = c.n
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (i in 0 until n) {
            val p = c.phase[i]
            val grown = ((form - c.delay[i]) / RAMP).coerceIn(0f, 1f) *
                (1f - ((fade - c.delay[i]) / RAMP).coerceIn(0f, 1f))
            val q = swell * grown * (1f + .06f * sin(time * SLOW * .45f + p * 2.1f)) * k
            ax[i] = c.rx[i] * q * stretch; ay[i] = c.ry[i] * q
            if (ax[i] < 1f || ay[i] < 1f) { ax[i] = 0f; continue }
            val by = c.by[i] * spread + .6f * sway * sin(time * SLOW * .27f + p * 1.3f)
            xs[i] = (c.bx[i] * spread * stretch - by * lean + 1.1f * sway * sin(time * SLOW * .35f + p)) * k
            ys[i] = by * k
            x0 = min(x0, xs[i] - ax[i]); x1 = max(x1, xs[i] + ax[i]); y0 = min(y0, ys[i] - ay[i]); y1 = max(y1, ys[i] + ay[i])
        }
        c.k = k
        if (x0 > x1) { c.pw = 0; c.ph = 0; return }
        val ox = floor(x0).toInt(); val oy = floor(y0).toInt()
        val pw = x1.toInt() - ox + 2
        val ph = min(y1.toInt() - oy + 2, -oy + (FLAT * k).toInt() + 1).coerceAtLeast(1)
        if (field.size < pw * ph) { field = FloatArray(pw * ph); shine = FloatArray(pw * ph) }
        java.util.Arrays.fill(field, 0, pw * ph, 0f); java.util.Arrays.fill(shine, 0, pw * ph, 0f)
        for (i in 0 until n) {
            val rx = ax[i]; val ry = ay[i]
            if (rx == 0f) continue
            val cx = xs[i] - ox; val cy = ys[i] - oy
            val ya = max(0, (cy - ry).toInt()); val yb = min(ph - 1, (cy + ry).toInt() + 1)
            val xa = max(0, (cx - rx).toInt()); val xb = min(pw - 1, (cx + rx).toInt() + 1)
            val ix = 1f / (rx * rx); val iy = 1f / (ry * ry); val iry = 1f / ry; val irx = 1f / rx
            for (y in ya..yb) {
                val dy = y - cy
                val dyy = dy * dy * iy
                if (dyy >= 1f) continue
                val lit = -dy * iry
                val row = y * pw
                for (x in xa..xb) {
                    val dx = x - cx
                    val d = dx * dx * ix + dyy
                    if (d >= 1f) continue
                    val m = (1f - d) * (1f - d)
                    field[row + x] += m
                    // La lumière : le haut de chaque boule plus clair, un peu le côté gauche.
                    shine[row + x] += m * (lit - .25f * dx * irx)
                }
            }
        }
        if (c.pix.size < pw * ph) c.pix = ByteArray(pw * ph)
        val pix = c.pix
        val topK = c.top * swell * spread * k
        val step = NOISE_RES.toFloat() / k
        // Le genre fait le grain : les cirrus ont un bruit filé (étiré en largeur), des tons clairs seulement.
        val wispy = c.kind == CIRRUS
        val sx = if (wispy) step * .25f else step
        val lo = if (wispy) 1 else 0
        val hi = 4
        val cut = if (wispy) .12f else .18f
        for (y in 0 until ph) {
            val ly = y + oy  // par rapport à la base, vers le bas
            val flat = if (ly <= 0) 1f else 1f - ly / (FLAT * k)
            val hgt = (-ly / topK).coerceIn(0f, 1f)
            val ny = (((c.noiseY + ly * step * .75f).toInt() % NOISE) + NOISE) % NOISE
            val row = y * pw
            val nrow = ny * NOISE
            for (x in 0 until pw) {
                val f = field[row + x]
                val v2 = f * flat
                if (v2 <= 0f) { pix[row + x] = 0; continue }
                val nx = (((c.noiseX + (x + ox) * sx).toInt() % NOISE) + NOISE) % NOISE
                val nz = NOISE_TABLE[nrow + nx] - .5f
                val edge = v2 + nz * .35f
                if (edge < cut) { pix[row + x] = 0; continue }
                val light = shine[row + x] / f * .5f + .5f
                val thick = min(1f, v2 / .9f)
                val t = .22f * thick + .46f * light + .32f * hgt + nz * .45f
                var tone = (t * 5.2f).toInt().coerceIn(lo, hi)
                if (edge < cut + .1f) tone = min(tone, lo + 1)
                pix[row + x] = (tone + 1).toByte()
            }
        }
        c.pw = pw; c.ph = ph; c.ox = ox; c.oy = oy
    }

    /** Les cinq tons du moment [part] de la journée, glissés entre ceux de [HOURS]. */
    private fun palette(part: Float) {
        if (part.isNaN()) { for (i in 0 until 5) tones[i] = HOURS[1 + i]; return }
        var row = 0
        while (row + 2 * HOUR_ROW <= HOURS.size && part >= HOURS[row + HOUR_ROW].toFloat() / 1000f) row += HOUR_ROW
        val a = HOURS[row] / 1000f; val b = HOURS[row + HOUR_ROW] / 1000f
        val t = ((part - a) / (b - a)).coerceIn(0f, 1f)
        for (i in 0 until 5) tones[i] = mix(HOURS[row + 1 + i], HOURS[row + HOUR_ROW + 1 + i], t)
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(sh: Int) = ((a shr sh and 255) + ((b shr sh and 255) - (a shr sh and 255)) * t).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun blit(s: PxScreen, c: Cloud, k: Int, ground: Int, shift: Float) {
        if (c.pw == 0) return
        val along = ((c.x - shift) % span + span) % span - MARGIN
        val left = (along * k).roundToInt() + c.ox
        val top = ((ground - c.alt) * k).roundToInt() + c.oy
        val xa = max(0, -left); val xb = min(c.pw, s.w - left)
        val ya = max(0, -top); val yb = min(c.ph, s.h - top)
        val buf = s.buf; val pix = c.pix; val tones = tones
        for (y in ya until yb) {
            val src = y * c.pw; val dst = (top + y) * s.w + left
            for (x in xa until xb) { val p = pix[src + x].toInt(); if (p != 0) buf[dst + x] = tones[p - 1] }
        }
    }

    companion object {
        const val CUMULUS = 0
        const val CONGESTUS = 1
        const val STRATO = 2
        const val ALTO = 3
        const val CIRRUS = 4
        const val LENTICULAR = 5

        /**
         * Les couleurs des nuages au fil de la journée (les heures de RpgBackdrop.DAY, en millièmes) : par ligne, l'heure
         * puis les cinq tons, du bord et du dessous au dessus. Le jour : ceux du fond « Grand chêne ». Au couchant le
         * soleil est sous les nuages : le dessous flambe, le dessus reste mauve. La nuit, la lumière du décor les assombrit encore.
         */
        private val HOURS = intArrayOf(
            0, 0xFF4FB8D7.toInt(), 0xFF79CCDC.toInt(), 0xFFBDE0E6.toInt(), 0xFFE3EFF3.toInt(), 0xFFF7F8FA.toInt(),
            300, 0xFF4FB8D7.toInt(), 0xFF79CCDC.toInt(), 0xFFBDE0E6.toInt(), 0xFFE3EFF3.toInt(), 0xFFF7F8FA.toInt(),
            380, 0xFF8FAEC4.toInt(), 0xFFC9BFAE.toInt(), 0xFFEBD3AE.toInt(), 0xFFF8E6C6.toInt(), 0xFFFFF5DE.toInt(),
            450, 0xFFE8704A.toInt(), 0xFFF49A5A.toInt(), 0xFFF6B98A.toInt(), 0xFFD9A6B8.toInt(), 0xFFB8A2C8.toInt(),
            520, 0xFF8A4A78.toInt(), 0xFFB45C7C.toInt(), 0xFFC9768C.toInt(), 0xFF8E6E9E.toInt(), 0xFF6E6090.toInt(),
            580, 0xFF3E5878.toInt(), 0xFF56708E.toInt(), 0xFF7088A4.toInt(), 0xFF8AA0B8.toInt(), 0xFF9AAEC4.toInt(),
            840, 0xFF3E5878.toInt(), 0xFF56708E.toInt(), 0xFF7088A4.toInt(), 0xFF8AA0B8.toInt(), 0xFF9AAEC4.toInt(),
            900, 0xFFD87A92.toInt(), 0xFFF0A0A6.toInt(), 0xFFF8C4B6.toInt(), 0xFFFCDEC8.toInt(), 0xFFFFF0DC.toInt(),
            970, 0xFF4FB8D7.toInt(), 0xFF79CCDC.toInt(), 0xFFBDE0E6.toInt(), 0xFFE3EFF3.toInt(), 0xFFF7F8FA.toInt(),
            1000, 0xFF4FB8D7.toInt(), 0xFF79CCDC.toInt(), 0xFFBDE0E6.toInt(), 0xFFE3EFF3.toInt(), 0xFFF7F8FA.toInt())
        private const val HOUR_ROW = 6

        private const val MAX_BLOBS = 16
        /** L'allure des ondulations des boules (1 : la première version, trop vive : sa remarque du 29/11). */
        private const val SLOW = .3f
        /** La part du vent qui pousse les nuages (1 : la première version, deux fois trop vite : sa remarque du 29/11). */
        private const val DRIFT = .5f
        /**
         * La part de sa naissance (de sa fin) que met chaque boule à venir (à fondre) : les boules arrivent l'une après
         * l'autre, chacune sur des dizaines de secondes (sa remarque du 29/11 : en quelques secondes, c'était trop vite).
         */
        private const val RAMP = .65f
        /** Un nuage au plus par tant de pixels de large ; ils sortent de [MARGIN] pixels de chaque côté avant de revenir. */
        private const val SPACING = 120f
        private const val MARGIN = 120
        /** Sous sa base, le nuage s'éteint sur tant de pixels du jeu (une base plate). */
        private const val FLAT = 2.5f
        /** Le bruit des bords et des aplats : une table qui se répète, [NOISE_RES] cases par pixel du jeu. */
        private const val NOISE_RES = 4
        private const val NOISE = 256
        private val NOISE_TABLE: FloatArray by lazy { noiseTable() }

        /** Deux octaves de bruit de valeur qui se répètent sur la table : de grandes taches (4 pixels du jeu), de plus petites (2). */
        private fun noiseTable(): FloatArray {
            val out = FloatArray(NOISE * NOISE)
            fun octave(cell: Int, weight: Float, salt: Int) {
                val cells = NOISE / cell
                val g = FloatArray(cells * cells) { i -> hash(i, salt) }
                for (y in 0 until NOISE) {
                    val gy = y / cell; val fy = (y % cell).toFloat() / cell; val sy = fy * fy * (3f - 2f * fy)
                    for (x in 0 until NOISE) {
                        val gx = x / cell; val fx = (x % cell).toFloat() / cell; val sx = fx * fx * (3f - 2f * fx)
                        val x1 = (gx + 1) % cells; val y1 = (gy + 1) % cells
                        val a = g[gy * cells + gx]; val b = g[gy * cells + x1]
                        val c = g[y1 * cells + gx]; val d = g[y1 * cells + x1]
                        val top = a + (b - a) * sx; val bot = c + (d - c) * sx
                        out[y * NOISE + x] += (top + (bot - top) * sy) * weight
                    }
                }
            }
            octave(4 * NOISE_RES, .75f, 11)
            octave(2 * NOISE_RES, .25f, 29)
            return out
        }

        private fun hash(i: Int, salt: Int): Float {
            var h = i * 374761393 + salt * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
        }
    }
}
