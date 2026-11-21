package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Les décors : chacun donne son ambiance et ses couleurs à une mission. */
enum class SfScene(val ground: Boolean) {
    ORBIT(false), BELT(false), CONVOY(false), SURFACE(true), SWARM(false), WRECKS(false), HULL(true), CORE(false), TITLE(false),
    STORM(false), NEST(false), GATE(false), ABYSS(false)
}

/**
 * Le fond qui défile. Une grande bande (nébuleuse tramée, terrain ou coque) est calculée une fois
 * puis recopiée ligne à ligne ; les étoiles passent devant sur trois plans de vitesses différentes.
 * Avec les nébuleuses peintes ([SfArt.painted]), un décor qui en a une la prend à la place de la bande calculée.
 */
class SfBackdrop(val scene: SfScene, private val w: Int, seed: Int, art: SfArt? = null) {
    private val painted = PAINTED[scene]
    private val nebula = painted?.let { p -> art?.nebula(p.file)?.takeIf { it.w == w && it.h == TILE }?.also { it.colors(p.veil, p.accent) } }
    private var bossMood = false
    private val tile = IntArray(if (nebula != null) 0 else w * TILE)
    private var scroll = 0f
    /** Vitesse du sol, en pixels par seconde : les cibles au sol descendent à la même allure. */
    val speed: Float = if (scene.ground) 42f else 9f
    private val rnd = Random(seed)
    private val starX = IntArray(STARS) { rnd.nextInt(w) }
    private val starY = FloatArray(STARS) { rnd.nextFloat() * FIELD }
    private val starLayer = IntArray(STARS) { if (it % 6 == 0) 2 else if (it % 3 == 0) 1 else 0 }
    private val lattice = FloatArray(4096) { rnd.nextFloat() }
    // Les astres sont des objets à part : chacun passe à son allure, les plus petits (lointains) derrière.
    // Un astre est une image fixe ou une planète qui tourne ; [hw] et [hh] sont ses demi-dimensions.
    // [drift] : une planète qui tourne, de passage (elle ne revient pas).
    private class Body(val sprite: PxSprite?, val planet: SfPlanet?, val hw: Int, val hh: Int, var x: Float, var y: Float, val vx: Float, val vy: Float, val gap: Float,
                       val drift: Boolean = false)
    private val bodies = ArrayList<Body>()
    // Les planètes qui tournent ne reviennent pas : chacune est tirée au hasard, arrive du haut à n'importe quelle
    // abscisse et sort par le bas ; il y en a une ou deux à l'écran en permanence. La suivante se calcule à
    // l'avance, à côté du jeu, pour ne jamais le faire attendre.
    private var driftKinds: IntArray? = null
    private var nextPlanet: Future<SfPlanet>? = null
    private var lastDrift: Body? = null
    private var driftGap = 0f
    /** Hauteur de l'écran, connue au premier dessin : une planète est partie quand elle l'a quittée. */
    private var viewH = FIELD
    // Étoiles filantes : un trait bref, de temps en temps, parfois en pluie.
    private val shootX = FloatArray(6); private val shootY = FloatArray(6); private val shootT = FloatArray(6)
    private var shootWait = 4f + rnd.nextFloat() * 6f
    // La tempête : de loin en loin, un éclair lointain zèbre le fond, en gris pour ne jamais passer pour un tir.
    private val boltX = IntArray(9); private val boltY = IntArray(9)
    private var boltT = 0f; private var boltWait = 2f + rnd.nextFloat() * 3f

    init { paint(seed) }

    /** Le duel final : la nébuleuse peinte vire lentement à ses couleurs d'orage, puis les garde. */
    fun boss(on: Boolean) {
        if (on == bossMood) return
        bossMood = on
        val p = painted ?: return
        nebula?.colors(if (on) p.bossVeil else p.veil, if (on) p.bossAccent else p.accent, seconds = 2.5f)
    }

    fun update(dt: Float) {
        nebula?.update(dt)
        scroll = (scroll + speed * dt) % TILE
        var k = 0
        while (k < bodies.size) {
            val b = bodies[k]
            b.x += b.vx * dt; b.y += b.vy * dt
            b.planet?.update(dt)
            if (b.drift && b.y - b.hh > viewH) { bodies.removeAt(k); continue }
            if (b.y - b.hh > FIELD) { b.y = -b.hh - rnd.nextFloat() * b.gap; b.x = place(b.hw) }
            k++
        }
        stepDrift()
        if (!scene.ground) {
            shootWait -= dt
            if (shootWait <= 0f) {
                shootWait = 5f + rnd.nextFloat() * 12f
                val n = if (rnd.nextInt(4) == 0) 4 + rnd.nextInt(3) else 1
                for (i in 0 until n) { shootX[i] = rnd.nextFloat() * (w + 200f); shootY[i] = -rnd.nextFloat() * 160f; shootT[i] = 1.4f + i * .12f }
            }
            for (i in shootT.indices) if (shootT[i] > 0f) { shootT[i] -= dt; if (shootT[i] < 1.4f) { shootX[i] -= 190f * dt; shootY[i] += 330f * dt } }
        }
        if (scene == SfScene.STORM) {
            boltT -= dt; boltWait -= dt
            if (boltWait <= 0f) {
                boltWait = 2.5f + rnd.nextFloat() * 4f; boltT = .22f
                var x = rnd.nextInt(w); var y = -10
                for (k in boltX.indices) { boltX[k] = x; boltY[k] = y; x += rnd.nextInt(41) - 20; y += 30 + rnd.nextInt(40) }
            }
        }
        if (!scene.ground) for (i in 0 until STARS) {
            starY[i] += dt * STAR_SPEED[starLayer[i]]
            if (starY[i] >= FIELD) { starY[i] -= FIELD; starX[i] = rnd.nextInt(w) }
        }
    }

    fun draw(s: PxScreen) {
        viewH = s.h.toFloat()
        // La bande et l'écran ont la même largeur : deux copies de bloc suffisent, de part et d'autre du raccord.
        val top = (TILE - scroll.toInt()) % TILE
        if (nebula != null) nebula.draw(s, top) else {
            val first = minOf(s.h, TILE - top)
            System.arraycopy(tile, top * w, s.buf, 0, first * w)
            if (first < s.h) System.arraycopy(tile, 0, s.buf, first * w, (s.h - first) * w)
        }
        if (scene.ground) return
        stars(s, false)
        if (scene == SfScene.STORM && boltT > 0f) {
            val c = if (boltT > .15f) PxPal.GREY else PxPal.STEEL
            for (k in 0 until boltX.size - 1) { s.line(boltX[k], boltY[k], boltX[k + 1], boltY[k + 1], c); s.line(boltX[k] + 1, boltY[k], boltX[k + 1] + 1, boltY[k + 1], PxPal.SLATE) }
        }
        for (k in 0 until bodies.size) {
            val b = bodies[k]
            if (b.y - b.hh >= s.h || b.y + b.hh <= 0) continue
            if (b.planet != null) b.planet.draw(s, b.x.roundToInt(), b.y.roundToInt()) else s.blitC(b.sprite!!, b.x, b.y)
        }
        for (i in shootT.indices) if (shootT[i] > 0f && shootT[i] < 1.4f) {
            val x = shootX[i].toInt(); val y = shootY[i].toInt()
            for (k in 0 until 9) s.px(x + k * 4 / 7, y - k, if (k < 2) PxPal.WHITE else if (k < 5) PxPal.PALE else PxPal.STEEL)
        }
        stars(s, true)
    }

    /** Les étoiles lointaines passent derrière les astres, la poussière proche devant. */
    private fun stars(s: PxScreen, near: Boolean) {
        for (i in 0 until STARS) {
            val layer = starLayer[i]
            if ((layer == 2) != near) continue
            val y = starY[i].toInt(); if (y >= s.h) continue
            s.px(starX[i], y, STAR_COLOR[layer])
            if (layer == 2 && i % 12 == 0) { s.px(starX[i] - 1, y, PxPal.STEEL); s.px(starX[i] + 1, y, PxPal.STEEL); s.px(starX[i], y - 1, PxPal.STEEL); s.px(starX[i], y + 1, PxPal.STEEL) }
        }
    }

    // ── Bruit périodique : la bande se raccorde à elle-même en haut et en bas ─────────────────

    private fun lat(ix: Int, iy: Int, period: Int, salt: Int): Float {
        val y = ((iy % period) + period) % period
        return lattice[((ix * 73 + y * 151 + salt * 37) and 0x7fffffff) % lattice.size]
    }

    private fun noise(x: Float, y: Float, cell: Int, salt: Int): Float {
        val fx = x / cell; val fy = y / cell
        val ix = fx.toInt(); val iy = fy.toInt()
        val tx = (fx - ix).let { it * it * (3 - 2 * it) }; val ty = (fy - iy).let { it * it * (3 - 2 * it) }
        val period = TILE / cell
        val a = lat(ix, iy, period, salt); val b = lat(ix + 1, iy, period, salt)
        val c = lat(ix, iy + 1, period, salt); val d = lat(ix + 1, iy + 1, period, salt)
        return (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty
    }

    private fun fbm(x: Int, y: Int, salt: Int, big: Int = 128): Float =
        noise(x.toFloat(), y.toFloat(), big, salt) * .5f + noise(x.toFloat(), y.toFloat(), big / 2, salt + 1) * .27f +
            noise(x.toFloat(), y.toFloat(), big / 4, salt + 2) * .15f + noise(x.toFloat(), y.toFloat(), big / 8, salt + 3) * .08f

    private fun bayer(x: Int, y: Int) = (BAYER[(y and 3) * 4 + (x and 3)] + .5f) / 16f

    /** Choisit un ton dans un dégradé d'après une valeur 0..1, avec trame aux passages. */
    private fun ramp(colors: String, v: Float, x: Int, y: Int): Int {
        val f = (v.coerceIn(0f, .999f)) * (colors.length - 1)
        val i = f.toInt()
        return PxPal.of(colors[if (f - i > bayer(x, y)) i + 1 else i])
    }

    private fun paint(seed: Int) {
        if (nebula == null) when (scene) {
            SfScene.SURFACE -> surface()
            SfScene.HULL -> hull(seed)
            SfScene.ORBIT, SfScene.TITLE -> nebula("001h", .52f, 2.6f)
            SfScene.BELT -> { nebula("001p", .5f, 2.4f); dust("pq2") }
            SfScene.CONVOY -> nebula("001t", .5f, 2.8f)
            SfScene.SWARM -> nebula("00dt", .48f, 2.2f)
            SfScene.WRECKS -> { nebula("01lm", .46f, 2.4f); dust("23l") }
            SfScene.CORE -> { nebula("0077", .44f, 2.6f); grid() }
            SfScene.STORM -> { nebula("011h", .46f, 2.6f); dust("12h") }
            SfScene.NEST -> { nebula("01p7", .45f, 2.3f); dust("7p1") }
            SfScene.GATE -> { nebula("001t", .5f, 2.5f); grid(PxPal.of('t'), 64) }
            SfScene.ABYSS -> { nebula("001l", .42f, 2.2f); dust("l12") }
        }
        if (!scene.ground) populate(SfSky(seed * 31 + scene.ordinal))
    }

    /** Peuple le ciel : un grand astre visible d'entrée, puis d'autres qui se relaient tout au long de la mission. */
    private fun populate(sky: SfSky) {
        fun size(r: Int) = (r * (.8f + rnd.nextFloat() * .4f)).toInt()
        fun put(sprite: PxSprite?, planet: SfPlanet?, first: Boolean) {
            // La vitesse (la profondeur) suit la taille de l'astre lui-même, sans ses anneaux ni ses lunes.
            val big = planet?.let { it.r * 2 } ?: sprite!!.h
            val hw = planet?.reach ?: (sprite!!.w / 2); val hh = planet?.reach ?: (sprite!!.h / 2)
            val vy = when { big > 110 -> 7.5f; big > 60 -> 5.5f; else -> 3.6f }
            val gap = 250f + rnd.nextFloat() * 500f
            val y = if (first) 110f + rnd.nextFloat() * 160f else FIELD - rnd.nextFloat() * (FIELD + hh * 2 + gap) - 260f
            val x = if (first) (if (rnd.nextBoolean()) 60f + rnd.nextFloat() * 40f else w - 60f - rnd.nextFloat() * 40f) else place(hw)
            bodies.add(Body(sprite, planet, hw, hh, x, y, 0f, vy, gap))
        }
        fun add(sprite: PxSprite, first: Boolean = false) = put(sprite, null, first)
        fun add(planet: SfPlanet, first: Boolean = false) = put(null, planet, first)
        fun rocks(n: Int) = repeat(n) {
            val sp = sky.rock(3 + rnd.nextInt(if (it % 4 == 0) 14 else 6))
            bodies.add(Body(sp, null, sp.w / 2, sp.h / 2, rnd.nextFloat() * w, rnd.nextFloat() * FIELD, (rnd.nextFloat() - .5f) * 14f, 12f + rnd.nextFloat() * 26f, 60f + rnd.nextFloat() * 240f))
        }
        when (scene) {
            SfScene.ORBIT, SfScene.TITLE -> {
                // Pilote des planètes qui tournent : ici seulement pour l'instant. La première est déjà là.
                driftKinds = ORBIT_KINDS
                val kind = ORBIT_KINDS[rnd.nextInt(ORBIT_KINDS.size)]
                launchDrift(SfSky(rnd.nextInt()).world(kind, driftRadius(kind)), FIELD * (.15f + rnd.nextFloat() * .3f))
                add(sky.galaxy(size(34))); add(sky.star(5)); rocks(2)
            }
            SfScene.BELT -> {
                add(sky.planet(SfSky.GAS, size(66)), true); add(sky.planet(SfSky.MOON, size(22))); add(sky.planet(SfSky.MOON, size(12)))
                add(sky.planet(SfSky.ICE, size(30))); add(sky.galaxy(size(30))); rocks(10)
            }
            SfScene.CONVOY -> {
                add(sky.station(size(60), false), true); add(sky.planet(SfSky.ICE, size(40))); add(sky.planet(SfSky.ROCKY, size(28)))
                add(sky.planet(SfSky.MOON, size(14))); add(sky.planet(SfSky.GAS, size(50))); add(sky.galaxy(size(36))); add(sky.star(6)); rocks(2)
            }
            SfScene.SWARM -> {
                add(sky.planet(SfSky.LAVA, size(58)), true); add(sky.planet(SfSky.GAS, size(38))); add(sky.planet(SfSky.MOON, size(18)))
                add(sky.planet(SfSky.ROCKY, size(46))); add(sky.star(7)); add(sky.galaxy(size(40))); rocks(4)
            }
            SfScene.WRECKS -> {
                add(sky.station(size(68), true), true); add(sky.planet(SfSky.MOON, size(32))); add(sky.planet(SfSky.ICE, size(22)))
                add(sky.station(size(26), true)); add(sky.planet(SfSky.GAS, size(44))); add(sky.star(5)); rocks(9)
            }
            else -> {
                add(sky.star(13), true); add(sky.planet(SfSky.LAVA, size(42))); add(sky.station(size(36), true))
                add(sky.planet(SfSky.GAS, size(62))); add(sky.galaxy(size(44))); add(sky.planet(SfSky.MOON, size(20))); rocks(3)
            }
        }
        bodies.sortBy { it.vy }
    }

    private fun stepDrift() {
        if (driftKinds == null) return
        val next = nextPlanet ?: run { orderPlanet(); return }
        if (!next.isDone) return
        // De la place : rien à l'écran, ou une seule planète, entrée tout entière depuis un moment.
        val count = bodies.count { it.drift }
        val last = lastDrift
        if (count >= 2 || (count == 1 && last != null && last.y - last.hh < driftGap)) return
        nextPlanet = null
        val p = try { next.get() } catch (_: Exception) { null }
        if (p != null) launchDrift(p, -p.reachY - 2f)
        orderPlanet()
    }

    private fun orderPlanet() {
        val kinds = driftKinds ?: return
        val kind = kinds[rnd.nextInt(kinds.size)]; val r = driftRadius(kind); val seed = rnd.nextInt()
        nextPlanet = POOL.submit(Callable { SfSky(seed).world(kind, r) })
    }

    /** Un rayon pour une sorte d'astre ; les petits sont plus fréquents que les géants. */
    private fun driftRadius(kind: Int): Int {
        val (lo, hi) = when (kind) { SfSky.MOON -> 9 to 24; SfSky.GAS -> 30 to 84; SfSky.ICE -> 16 to 46; SfSky.LAVA -> 18 to 52; else -> 20 to 82 }
        return lo + ((hi - lo) * rnd.nextFloat().let { it * sqrt(it) }).toInt()
    }

    private fun launchDrift(p: SfPlanet, y: Float) {
        // Les gros passent plus vite : ils sont plus près.
        val b = Body(null, p, p.reach, p.reachY, rnd.nextFloat() * w, y, 0f, 3.5f + p.r * .05f, 0f, drift = true)
        val at = bodies.indexOfFirst { it.vy > b.vy }
        bodies.add(if (at < 0) bodies.size else at, b)
        lastDrift = b; driftGap = 20f + rnd.nextFloat() * 160f
    }

    /** Combien de planètes qui tournent se voient sur un écran de hauteur [h]. */
    internal fun planetsInView(h: Int) = bodies.count { it.drift && it.y - it.planet!!.r < h && it.y + it.planet.r > 0 }

    /** Une abscisse pour un astre qui entre : les gros débordent volontiers du cadre. */
    private fun place(hw: Int): Float = if (hw * 2 > 90) rnd.nextFloat() * w else 24f + rnd.nextFloat() * (w - 48f)

    private fun nebula(colors: String, floor: Float, gain: Float) {
        for (y in 0 until TILE) for (x in 0 until w) {
            val v = (fbm(x, y, 3) - floor) * gain
            tile[y * w + x] = if (v <= 0f) PxPal.of(colors[0]) else ramp(colors, v, x, y)
        }
    }

    private fun dust(colors: String) {
        val r = Random(41)
        repeat(140) {
            val x = r.nextInt(w); val y = r.nextInt(TILE); val size = 1 + r.nextInt(3)
            for (dy in 0 until size) for (dx in 0 until size + r.nextInt(2))
                if (x + dx < w) tile[((y + dy) % TILE) * w + x + dx] = PxPal.of(colors[if (dy == 0) 1 else 0].takeIf { size > 1 } ?: colors[2])
        }
    }

    private fun grid(color: Int = PxPal.MAROON, step: Int = 32) {
        for (y in 0 until TILE) for (x in 0 until w) {
            if ((y % step == 0 || x % step == 12) && (x + y) % 2 == 0) tile[y * w + x] = color
        }
    }

    private fun surface() {
        for (y in 0 until TILE) for (x in 0 until w) {
            val h = fbm(x, y, 11) + (bayer(x, y) - .5f) * .035f
            val slope = fbm(x - 1, y - 1, 11) - fbm(x + 1, y + 1, 11)
            val c = when {
                h < .36f -> 'h'
                h < .43f -> 'i'
                h < .445f -> 'k'
                h < .49f -> if (slope > .004f) 'r' else 's'
                h < .60f -> if (slope > .006f) 'd' else if (slope < -.006f) 'f' else 'e'
                h < .68f -> if (slope > .004f) 't' else 'd'
                else -> if (slope > .006f) '2' else if (slope < -.006f) '4' else '3'
            }
            tile[y * w + x] = PxPal.of(c)
        }
    }

    /** La coque d'un cuirassé : plaques biseautées, tranchées sombres, grilles et feux. */
    private fun hull(seed: Int) {
        val r = Random(seed)
        val p = 32
        for (y in 0 until TILE) for (x in 0 until w) tile[y * w + x] = PxPal.SLATE
        for (py in 0 until TILE / p) for (px in 0..w / p) {
            val x0 = px * p - 8; val y0 = py * p
            val kind = r.nextInt(10)
            val base = when { kind < 2 -> PxPal.NAVY; kind < 5 -> PxPal.STEEL; else -> PxPal.SLATE }
            for (y in 0 until p) for (x in 0 until p) {
                val gx = x0 + x; if (gx !in 0 until w) continue
                val c = when {
                    x == 0 || y == 0 -> PxPal.BLACK
                    x == 1 || y == 1 -> if (base == PxPal.NAVY) PxPal.SLATE else PxPal.GREY
                    x == p - 1 || y == p - 1 -> PxPal.NAVY
                    kind == 5 && y in 8..23 && x in 6..25 && y % 3 == 0 -> PxPal.NAVY
                    kind == 6 && (x == 6 || x == 25) && (y == 6 || y == 25) -> PxPal.PALE
                    kind == 7 && x in 13..18 && y in 13..18 -> if (x == 13 || y == 13) PxPal.FLAME else PxPal.MAROON
                    else -> base
                }
                tile[(y0 + y) * w + gx] = c
            }
        }
        // Deux tranchées longitudinales, comme une colonne vertébrale.
        for (y in 0 until TILE) for (x in intArrayOf(86, 262)) for (dx in 0 until 12)
            tile[y * w + x + dx] = if (dx == 0 || dx == 11) PxPal.BLACK else if (y % 16 < 2) PxPal.STEEL else PxPal.NAVY
    }

    /** Une nébuleuse peinte et ses dégradés (lettres de [PxPal]) : en temps normal, puis pendant le duel final. */
    private class Painted(val file: String, val veil: String, val accent: String, val bossVeil: String, val bossAccent: String)

    private companion object {
        /** Les sortes de planètes de passage en orbite : surtout des telluriques, quelques géantes et lunes. */
        val ORBIT_KINDS = intArrayOf(SfSky.ROCKY, SfSky.ROCKY, SfSky.ROCKY, SfSky.GAS, SfSky.GAS, SfSky.ICE, SfSky.MOON, SfSky.MOON, SfSky.LAVA)
        /** Un seul fil, à part, pour calculer la planète suivante pendant que le jeu tourne. */
        val POOL: ExecutorService by lazy {
            Executors.newSingleThreadExecutor { r -> Thread(r, "SpaceFight-planetes").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 2 } }
        }
        /** Les décors qui ont leur nébuleuse peinte ; les autres gardent la leur, calculée. */
        val ORBIT_SKY = Painted("purple_08", "01hi", "01lm", "01l", "017")
        val PAINTED = mapOf(SfScene.ORBIT to ORBIT_SKY, SfScene.TITLE to ORBIT_SKY)
        const val TILE = 1024
        const val STARS = 110
        const val FIELD = 820f
        val STAR_SPEED = floatArrayOf(14f, 30f, 62f)
        val STAR_COLOR = intArrayOf(PxPal.STEEL, PxPal.GREY, PxPal.WHITE)
        val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    }
}
