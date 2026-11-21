package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * La fabrique d'astres du décor : planètes de toutes sortes, stations de combat, galaxies, étoiles
 * et cailloux. Chaque appel tire une forme et des couleurs nouvelles ; tout reste dans la palette
 * du jeu, en tons retenus pour ne jamais se confondre avec les tirs.
 */
class SfSky(seed: Int) {
    private val rnd = Random(seed)
    private val lat = FloatArray(1024) { rnd.nextFloat() }

    // ── Bruit ─────────────────────────────────────────────────────────────────────────────────

    private fun l(a: Int, b: Int) = lat[(a * 73 + b * 151) and 1023]

    private fun n(x: Float, y: Float): Float {
        val fx = floor(x); val fy = floor(y); val ix = fx.toInt(); val iy = fy.toInt()
        val tx = (x - fx).let { it * it * (3 - 2 * it) }; val ty = (y - fy).let { it * it * (3 - 2 * it) }
        val a = l(ix, iy); val b = l(ix + 1, iy); val c = l(ix, iy + 1); val d = l(ix + 1, iy + 1)
        return (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty
    }

    private fun fbm(x: Float, y: Float, cell: Float, salt: Int): Float {
        val ox = salt * 17.3f; val oy = salt * 9.1f
        return n(x / cell + ox, y / cell + oy) * .55f + n(x * 2 / cell + ox, y * 2 / cell + oy) * .3f + n(x * 4 / cell + ox, y * 4 / cell + oy) * .15f
    }

    private fun hash(x: Int, y: Int, salt: Int) = lat[(x * 31 + y * 57 + salt * 13) and 1023]

    private fun bayer(x: Int, y: Int) = (BAYER[(y and 3) * 4 + (x and 3)] + .5f) / 16f

    /** Un ton d'un dégradé d'après une valeur 0..1, tramé aux passages. */
    private fun tone(ramp: String, v: Float, x: Int, y: Int): Int {
        val f = v.coerceIn(0f, .999f) * (ramp.length - 1)
        val i = f.toInt()
        return PxPal.of(ramp[if (f - i > bayer(x, y)) i + 1 else i])
    }

    private fun <T> pick(vararg options: T): T = options[rnd.nextInt(options.size)]

    // ── Planètes ──────────────────────────────────────────────────────────────────────────────

    /** Une planète de rayon [r]. [kind] : [ROCKY], [GAS], [LAVA], [ICE] ou [MOON]. */
    fun planet(kind: Int, r: Int): PxSprite {
        val salt = rnd.nextInt(900)
        val ringed = (kind == GAS && rnd.nextInt(5) < 3) || (kind == ICE && rnd.nextInt(3) == 0) || (kind == ROCKY && rnd.nextInt(6) == 0)
        val outer = if (ringed) r * (1.7f + rnd.nextFloat() * .5f) else 0f
        val half = max(r, ceil(outer).toInt()) + 1
        val size = 2 * half + 1
        val px = IntArray(size * size)
        val tilt = (rnd.nextFloat() - .5f) * 1.1f; val flat = .16f + rnd.nextFloat() * .2f
        val ringRamp = pick("234", "pqr", "hij", "lmn", "tuv")
        // Deux dégradés par planète : mers et terres, bandes claires et sombres…
        val (rampA, rampB) = when (kind) {
            ROCKY -> pick("hijk" to "defg", "hijk" to "pqrs", "tuvk" to "defg", "lmno" to "hijk", "pqrs" to "789a", "1234" to "tdef", "hijk" to "3456")
            GAS -> pick("pqrs" to "qabc", "hijk" to "tuvk", "lmno" to "7mno", "789a" to "pqrs", "tdef" to "defg", "2345" to "hijk", "lmno" to "hijk")
            ICE -> pick("hijk" to "3456", "tuvk" to "3456", "lmno" to "ijk6")
            MOON -> pick("2345" to "", "pqrs" to "", "1234" to "", "lmno" to "", "tdef" to "", "789a" to "")
            else -> pick("0123" to "89a", "0123" to "mno", "0123" to "uvk", "1234" to "89a")
        }
        val bands = 3f + rnd.nextInt(5)
        val spotX = (rnd.nextFloat() - .5f) * .8f; val spotY = (rnd.nextFloat() - .5f) * .8f
        val clouds = rnd.nextInt(4) != 0
        val craters = List(4 + r / 5) { Triple((rnd.nextFloat() - .5f) * 1.7f, (rnd.nextFloat() - .5f) * 1.7f, .06f + rnd.nextFloat() * .16f) }

        if (ringed) ring(px, size, half, r, outer, tilt, flat, ringRamp, salt, false)
        for (dy in -r..r) for (dx in -r..r) {
            val d2 = dx * dx + dy * dy; if (d2 > r * r) continue
            val x = half + dx; val y = half + dy
            val nx = dx.toFloat() / r; val ny = dy.toFloat() / r; val nz = sqrt(max(0f, 1f - nx * nx - ny * ny))
            val lit = ((nx * LX + ny * LY + nz * LZ + .1f) / 1.1f).coerceIn(0f, 1f)
            // Près du bord, la texture se resserre : c'est ce qui donne le volume d'une boule.
            val k = 1f / (.55f + .45f * nz); val u = dx * k; val v = dy * k
            val dark = lit < .05f
            px[y * size + x] = when (kind) {
                ROCKY -> {
                    val h = fbm(u, v, r * .8f, salt)
                    val cloud = clouds && fbm(u + 40f, v * 1.7f, r * .5f, salt + 3) > .62f
                    val cap = abs(ny) > .82f + (h - .5f) * .35f
                    when {
                        dark -> PxPal.BLACK
                        cap || cloud -> tone("3456", lit * .9f, x, y)
                        h > .52f -> tone(rampB, lit * .85f, x, y)
                        else -> tone(rampA, lit * .8f, x, y)
                    }
                }
                GAS -> {
                    val b = ny * bands + (fbm(u, v, r * .9f, salt) - .5f) * 1.5f
                    val i = floor(b + 100f).toInt()
                    val spot = ((nx - spotX) / .3f).let { it * it } + ((ny - spotY) / .13f).let { it * it } < 1f
                    when {
                        dark -> PxPal.BLACK
                        spot -> tone(rampB, lit * .95f, x, y)
                        else -> tone(if (i % 3 == 0) rampB else rampA, lit * (.6f + .14f * (i * 7 % 3)), x, y)
                    }
                }
                ICE -> {
                    val h = fbm(u, v, r * .7f, salt)
                    when {
                        dark -> PxPal.BLACK
                        abs(h - .5f) < .018f -> PxPal.WHITE
                        else -> tone(if (h > .56f) rampB else rampA, lit * .85f, x, y)
                    }
                }
                MOON -> {
                    var m = (fbm(u, v, r * .5f, salt) - .5f) * .3f
                    for ((cx, cy, cr) in craters) {
                        val q = sqrt((nx - cx) * (nx - cx) + (ny - cy) * (ny - cy))
                        if (q < cr) m -= .22f else if (q < cr + .05f && (nx - cx) + (ny - cy) > 0f) m += .2f
                    }
                    if (dark) PxPal.BLACK else tone(rampA, lit * .8f + m, x, y)
                }
                else -> {
                    // Planète de lave : croûte sombre, failles qui luisent même côté nuit.
                    val c = abs(fbm(u, v, r * .6f, salt) - .5f)
                    when {
                        c < .014f -> PxPal.of(rampB[if (dark) 0 else 2])
                        c < .034f && !dark -> PxPal.of(rampB[if (lit > .5f) 1 else 0])
                        dark -> PxPal.BLACK
                        else -> tone(rampA, lit * .75f, x, y)
                    }
                }
            }
        }
        if (ringed) ring(px, size, half, r, outer, tilt, flat, ringRamp, salt, true)
        return PxSprite(size, size, px)
    }

    /** Une planète de même sorte que [planet], mais qui tourne, avec ses nuages, ses anneaux et ses lunes ([SfPlanet]). */
    fun world(kind: Int, r: Int): SfPlanet {
        val ringed = (kind == GAS && rnd.nextInt(5) < 3) || (kind == ICE && rnd.nextInt(3) == 0) || (kind == ROCKY && rnd.nextInt(6) == 0)
        val style = when (kind) {
            GAS -> SfPlanet.gas(rnd); ICE -> SfPlanet.icy(rnd); LAVA -> SfPlanet.lava(rnd); MOON -> SfPlanet.moonStyle(rnd)
            else -> SfPlanet.rocky(rnd)
        }
        val moons = if (r >= 34 && kind != MOON) rnd.nextInt(3) else 0
        return SfPlanet(r, style, rnd, ringed, moons)
    }

    /** Des anneaux tramés : la moitié arrière passe derrière la planète, l'avant devant. */
    private fun ring(px: IntArray, size: Int, half: Int, r: Int, outer: Float, tilt: Float, flat: Float, ramp: String, salt: Int, front: Boolean) {
        val c = cos(tilt); val s = sin(tilt); val inner = r * 1.22f
        for (y in 0 until size) for (x in 0 until size) {
            val dx = (x - half).toFloat(); val dy = (y - half).toFloat()
            val xr = dx * c + dy * s; val yr = -dx * s + dy * c
            val rho = sqrt(xr * xr + (yr / flat) * (yr / flat))
            if (rho < inner || rho > outer) continue
            val isFront = yr > 0f
            if (isFront != front) continue
            if (!front && dx * dx + dy * dy <= r * r) continue
            val band = (rho - inner) / (outer - inner)
            val gap = n(band * 9f + salt, salt * .37f)
            if (gap < .3f || bayer(x, y) > .8f) continue
            px[y * size + x] = tone(ramp, .15f + gap * .8f, x, y)
        }
    }

    // ── Station de combat ─────────────────────────────────────────────────────────────────────

    /** Une lune d'acier : tranchée à l'équateur, grande parabole, hublots. [broken] : il en manque un morceau. */
    fun station(r: Int, broken: Boolean): PxSprite {
        val salt = rnd.nextInt(900)
        val size = 2 * r + 3; val half = r + 1
        val px = IntArray(size * size)
        val ramp = pick("1234", "1234", "2345", "0123")
        val dishX = pick(-.38f, .36f); val dishY = -.4f; val dishR = .25f + rnd.nextFloat() * .06f
        val trench = .05f + rnd.nextFloat() * .06f
        val lamp = pick(PxPal.YELLOW, PxPal.CYAN, PxPal.FLAME)
        for (dy in -r..r) for (dx in -r..r) {
            val d2 = dx * dx + dy * dy; if (d2 > r * r) continue
            val x = half + dx; val y = half + dy
            val nx = dx.toFloat() / r; val ny = dy.toFloat() / r; val nz = sqrt(max(0f, 1f - nx * nx - ny * ny))
            if (broken) {
                val bite = nx * .6f + ny * .8f
                val f = fbm(dx.toFloat(), dy.toFloat(), r * .4f, salt)
                if (bite > .1f && f > .5f) {
                    // Le chantier : il reste la charpente, un quadrillage de poutres.
                    if (f < .6f && (x % 4 == 0 || y % 4 == 0)) px[y * size + x] = PxPal.of(ramp[1])
                    continue
                }
            }
            var lit = ((nx * LX + ny * LY + nz * LZ + .1f) / 1.1f).coerceIn(0f, 1f)
            val q = sqrt((nx - dishX) * (nx - dishX) + (ny - dishY) * (ny - dishY)) / dishR
            val window = hash(x, y, salt) < .035f && y % 3 == 0
            px[y * size + x] = when {
                q < .16f -> PxPal.BLACK
                q < .86f -> tone(ramp, (1f - lit) * .7f, x, y)
                q < 1f -> tone(ramp, lit + .2f, x, y)
                abs(ny - trench) < .035f -> PxPal.of(ramp[0])
                window && lit < .45f -> lamp
                lit < .05f -> PxPal.of(ramp[0])
                else -> {
                    // Plaques : une rangée sur deux un peu plus sombre, joints verticaux décalés.
                    val row = floor((ny + 1f) * 5.5f).toInt()
                    if (row and 1 == 0) lit -= .08f
                    if ((x + row * 5) % 11 == 0) lit -= .12f
                    tone(ramp, lit * .85f, x, y)
                }
            }
        }
        return PxSprite(size, size, px)
    }

    // ── Lointains ─────────────────────────────────────────────────────────────────────────────

    /** Une galaxie spirale vue de biais, toute en trame. */
    fun galaxy(radius: Int): PxSprite {
        val size = 2 * radius + 1
        val px = IntArray(size * size)
        val ramp = pick("lmn", "hij", "tuv", "7mn", "23j")
        val tilt = rnd.nextFloat() * PI.toFloat(); val flat = .35f + rnd.nextFloat() * .4f
        val phase = rnd.nextFloat() * 6f; val twist = if (rnd.nextBoolean()) 7f else -7f
        val c = cos(tilt); val s = sin(tilt)
        for (y in 0 until size) for (x in 0 until size) {
            val dx = (x - radius).toFloat(); val dy = (y - radius).toFloat()
            val xr = dx * c + dy * s; val yr = (-dx * s + dy * c) / flat
            val d = sqrt(xr * xr + yr * yr) / radius; if (d >= 1f) continue
            val arm = .5f + .5f * cos(2f * atan2(yr, xr) + d * twist + phase)
            val dens = (1f - d).pow(1.3f) * (.2f + .8f * arm) + if (d < .2f) .7f else 0f
            if (dens * 1.5f < bayer(x, y) + .12f) continue
            px[y * size + x] = when { d < .1f -> PxPal.CREAM; dens > .7f -> PxPal.of(ramp[2]); dens > .35f -> PxPal.of(ramp[1]); else -> PxPal.of(ramp[0]) }
        }
        return PxSprite(size, size, px)
    }

    /** Une étoile proche : un cœur blanc, un halo tramé et quatre aigrettes. */
    fun star(r: Int): PxSprite {
        val reach = r * 3; val size = 2 * reach + 1
        val px = IntArray(size * size)
        val ramp = pick("hik", "tuv", "lmo", "78a")
        for (y in 0 until size) for (x in 0 until size) {
            val dx = x - reach; val dy = y - reach
            val d = sqrt((dx * dx + dy * dy).toFloat())
            px[y * size + x] = when {
                d < r * .6f -> PxPal.WHITE
                d < r -> PxPal.of(ramp[2])
                d < r * 2.2f && ((1f - (d - r) / (r * 1.2f)).let { it * it }) > bayer(x, y) -> PxPal.of(ramp[if (d < r * 1.5f) 1 else 0])
                (dx == 0 || dy == 0) && (dx + dy) % 2 == 0 -> PxPal.of(ramp[0])
                else -> 0
            }
        }
        return PxSprite(size, size, px)
    }

    /** Un caillou sombre qui dérive au loin. */
    fun rock(radius: Int): PxSprite {
        val lobes = FloatArray(10) { .7f + rnd.nextFloat() * .38f }
        val size = radius * 2 + 3
        val px = IntArray(size * size)
        val c = size / 2f
        val ramp = pick("123", "123", "0pq", "012", "17p")
        for (y in 0 until size) for (x in 0 until size) {
            val dx = x - c; val dy = y - c
            val d = sqrt(dx * dx + dy * dy)
            val u = (atan2(dy, dx) / (2 * PI.toFloat()) + 1f) % 1f * lobes.size
            val i = u.toInt() % lobes.size; val f = u - u.toInt()
            val e = radius * (lobes[i] * (1 - f) + lobes[(i + 1) % lobes.size] * f)
            if (d > e) continue
            val light = .5f - (dx + dy) / (2.2f * radius) + (hash(x / 2, y / 2, radius) - .5f) * .3f
            px[y * size + x] = tone(ramp, light, x, y)
        }
        return PxSprite(size, size, px)
    }

    companion object {
        const val ROCKY = 0; const val GAS = 1; const val LAVA = 2; const val ICE = 3; const val MOON = 4
        // La lumière vient d'en haut à gauche, un peu de face.
        private const val LX = -.56f; private const val LY = -.62f; private const val LZ = .55f
        private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    }
}
