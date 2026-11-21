package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Une planète qui tourne, comme en 3D. Sa surface est une carte (longitude × latitude) qui défile sur une sphère
 * vue de biais, l'axe penché vers nous ; par-dessus tourne une couche de nuages un peu plus vite, dont les plus
 * épais débordent du disque ; autour, des anneaux de cailloux et des lunes en orbite passent derrière puis devant.
 *
 * Tout se calcule une fois, à la création : la carte, et pour chaque pixel du disque l'endroit de la carte qu'il
 * montre et sa lumière. À chaque image il ne reste qu'à lire la carte avec un décalage. Chaque matière a trois
 * tons de la palette (nuit, ombre, jour) : la planète reste dans les couleurs du jeu, et une graine en donne une
 * nouvelle à chaque fois.
 */
class SfPlanet(val r: Int, private val style: Style, rnd: Random, ringed: Boolean = false, moonCount: Int = 0) {

    /** Une sorte de planète : ses matières (trois lettres de [PxPal] chacune : nuit, ombre, jour) et son climat. */
    class Style(
        val kind: Int,
        val ramps: List<String>,
        /** Part de la surface sous la mer (planètes telluriques). */
        val sea: Float = .6f,
        /** Latitude (0 à l'équateur, 1 au pôle) où commencent les calottes ; au-delà de 1, pas de calotte. */
        val ice: Float = 2f,
        /** Les tons des nuages (nuit, ombre, jour) ; null sans nuages. */
        val clouds: String? = null,
        /** Part du ciel couverte de nuages. */
        val cover: Float = .35f,
    )

    // ── L'axe : penché vers nous de [open], tourné dans le plan de l'écran de [roll] ──────────────────
    // Repère : X vers la droite, Y vers le haut, Z vers nous. A est l'axe, E1 et E2 l'équateur.
    private val open = if (ringed) .08f + rnd.nextFloat() * .38f else .15f + rnd.nextFloat() * .45f
    private val roll = (rnd.nextFloat() - .5f) * if (rnd.nextInt(4) == 0) 1.9f else .7f
    private val co = cos(open); private val so = sin(open); private val cr = cos(roll); private val sr = sin(roll)
    private val ax = -co * sr; private val ay = co * cr; private val az = so
    private val e1x = cr; private val e1y = sr
    private val e2x = so * sr; private val e2y = -so * cr; private val e2z = co

    // ── La carte ──────────────────────────────────────────────────────────────────────────────────────
    private val tw = max(16, (2 * PI * r).roundToInt())
    private val th = max(8, (PI * r).roundToInt())
    private val tex = ByteArray(tw * th)
    private val colors = IntArray(style.ramps.size * 3) { PxPal.of(style.ramps[it / 3][it % 3]) }
    /** Vitesse de chaque latitude : les géantes gazeuses ne tournent pas d'un bloc. */
    private val rowSpeed = FloatArray(th) { 1f }
    private val rowShift = IntArray(th)
    private val period = 18f + r * .3f
    private var spin = rnd.nextDouble() * tw

    // ── Les nuages : une seconde carte, sur une sphère un peu plus grande ─────────────────────────────
    private val rc = if (style.clouds != null) (r * 1.1f).toInt() + 1 else r
    private val ctw = max(16, (2 * PI * rc).roundToInt())
    private val cth = max(8, (PI * rc).roundToInt())
    private val cloud: ByteArray? = if (style.clouds != null) ByteArray(ctw * cth) else null
    private val cloudColors = IntArray(3) { PxPal.of((style.clouds ?: "000")[it]) }
    private var cloudSpin = rnd.nextDouble() * ctw

    // ── Ce que montre chaque pixel du carré qui entoure le disque ─────────────────────────────────────
    private val side = 2 * rc + 1
    private val sIdx = IntArray(side * side) { -1 }      // début de la ligne de la carte, -1 hors du disque
    private val sLon = IntArray(side * side)
    private val sShade = ByteArray(side * side)
    private val cIdx = if (cloud != null) IntArray(side * side) { -1 } else null
    private val cLon = if (cloud != null) IntArray(side * side) else null
    private val cRow = if (cloud != null) IntArray(side * side) else null
    private val cShade = if (cloud != null) ByteArray(side * side) else null
    private val cThr = if (cloud != null) IntArray(side * side) else null
    private val sRow = IntArray(side * side)

    // ── Anneaux : des cailloux sur des orbites, plus rapides à l'intérieur ─────────────────────────────
    private val ringR: FloatArray; private val ringA: FloatArray; private val ringW: FloatArray
    private val ringC: IntArray; private val ringS: ByteArray
    private val ringOuter: Float

    // ── Lunes ─────────────────────────────────────────────────────────────────────────────────────────
    private class Moon(val body: SfPlanet, val a: Float, val co: Float, val so: Float, val cr: Float, val sr: Float, var phase: Float, val w: Float) {
        var x = 0f; var y = 0f; var z = 0f
    }
    private val moons = ArrayList<Moon>()

    /** Demi-largeur et demi-hauteur de tout ce qui se dessine autour du centre (anneaux et lunes compris). */
    val reach: Int
    val reachY: Int

    init {
        val seed = rnd.nextInt()
        when (style.kind) {
            GAS -> paintGas(seed, rnd)
            MOON -> paintMoon(seed, rnd)
            else -> paintLand(seed, rnd)
        }
        if (cloud != null) paintClouds(seed + 13)
        mapPixels()

        if (ringed) {
            val ri = r * (1.22f + rnd.nextFloat() * .15f)
            ringOuter = r * (1.85f + rnd.nextFloat() * .55f)
            // Deux ou trois bandes séparées par des vides, chacune avec ses couleurs.
            val bands = 2 + rnd.nextInt(2)
            val edges = FloatArray(bands * 2)
            val span = (ringOuter - ri) / bands
            for (b in 0 until bands) { edges[b * 2] = ri + b * span + span * (if (b == 0) 0f else .06f + rnd.nextFloat() * .12f); edges[b * 2 + 1] = ri + (b + 1) * span }
            val palettes = List(bands) { RING_PALETTES[rnd.nextInt(RING_PALETTES.size)] }
            val n = (PI.toFloat() * (ringOuter * ringOuter - ri * ri) * (.03f + rnd.nextFloat() * .02f)).toInt().coerceIn(40, 1400)
            ringR = FloatArray(n); ringA = FloatArray(n); ringW = FloatArray(n); ringC = IntArray(n); ringS = ByteArray(n)
            for (k in 0 until n) {
                val b = rnd.nextInt(bands)
                val rad = edges[b * 2] + rnd.nextFloat() * (edges[b * 2 + 1] - edges[b * 2])
                ringR[k] = rad; ringA[k] = rnd.nextFloat() * 2f * PI.toFloat()
                ringW[k] = .32f * (r / rad).let { it * sqrt(it) }
                ringC[k] = PxPal.of(palettes[b][rnd.nextInt(palettes[b].length)])
                ringS[k] = (if (rnd.nextInt(10) < 7) 1 else if (rnd.nextInt(5) > 0) 2 else 3).toByte()
            }
        } else {
            ringOuter = 0f
            ringR = FloatArray(0); ringA = ringR; ringW = ringR; ringC = IntArray(0); ringS = ByteArray(0)
        }

        var far = max(rc.toFloat(), ringOuter)
        // Une orbite vue de biais est une ellipse : sa demi-hauteur dépend de l'inclinaison et de la rotation.
        var farY = max(rc.toFloat(), ringOuter * sqrt(sr * sr + so * so * cr * cr))
        for (m in 0 until moonCount) {
            val mr = (2 + rnd.nextFloat() * max(2f, r * .16f)).toInt()
            val a = (if (ringed) ringOuter + 5f else r * 1.45f) + mr + rnd.nextFloat() * r * .7f + m * r * .35f
            // Près du plan des anneaux (ou de l'équateur), à peine incliné.
            val mo = open + (rnd.nextFloat() - .5f) * .25f; val mroll = roll + (rnd.nextFloat() - .5f) * .2f
            moons.add(Moon(SfPlanet(mr, moonStyle(rnd), rnd), a, cos(mo), sin(mo), cos(mroll), sin(mroll),
                rnd.nextFloat() * 2f * PI.toFloat(), .5f * (r / a).let { it * sqrt(it) }))
            far = max(far, a + mr)
            farY = max(farY, a * sqrt(sin(mroll) * sin(mroll) + sin(mo) * sin(mo) * cos(mroll) * cos(mroll)) + mr)
        }
        reach = far.toInt() + 3
        reachY = farY.toInt() + 3
    }

    fun update(dt: Float) {
        spin += dt * tw / period
        cloudSpin += dt * ctw / (period * .72f)
        for (k in ringA.indices) ringA[k] += ringW[k] * dt
        for (m in moons) { m.phase += m.w * dt; m.body.update(dt) }
    }

    /** Dessine la planète centrée en ([cx], [cy]) : ce qui passe derrière, la sphère, puis ce qui passe devant. */
    fun draw(s: PxScreen, cx: Int, cy: Int) {
        for (m in moons) {
            val x = m.a * cos(m.phase); val zl = m.a * sin(m.phase)
            val y = -zl * m.so
            m.x = x * m.cr - y * m.sr; m.y = x * m.sr + y * m.cr; m.z = zl * m.co
            if (m.z < 0f) m.body.draw(s, cx + m.x.roundToInt(), cy - m.y.roundToInt())
        }
        ring(s, cx, cy, false)
        sphere(s, cx, cy)
        ring(s, cx, cy, true)
        for (m in moons) if (m.z >= 0f) m.body.draw(s, cx + m.x.roundToInt(), cy - m.y.roundToInt())
    }

    private fun sphere(s: PxScreen, cx: Int, cy: Int) {
        for (row in 0 until th) rowShift[row] = ((spin * rowSpeed[row]) % tw).toInt()
        val cShift = (cloudSpin % ctw).toInt()
        val buf = s.buf; val sw = s.w; val sh = s.h
        val x0 = cx - rc; val y0 = cy - rc
        val cl = cloud
        for (j in 0 until side) {
            val sy = y0 + j; if (sy < 0 || sy >= sh) continue
            val line = j * side; val out = sy * sw
            for (i in 0 until side) {
                val sx = x0 + i; if (sx < 0 || sx >= sw) continue
                val k = line + i
                var c = 0
                val idx = sIdx[k]
                if (idx >= 0) {
                    var col = sLon[k] + rowShift[sRow[k]]; if (col >= tw) col -= tw
                    c = colors[tex[idx + col] * 3 + sShade[k]]
                }
                if (cl != null) {
                    val ci = cIdx!![k]
                    if (ci >= 0) {
                        var col = cLon!![k] + cShift; if (col >= ctw) col -= ctw
                        val d = cl[ci + col].toInt() and 0xff
                        val t = cThr!![k]
                        if (d > t) {
                            // Le bord d'un nuage prend le ton d'ombre : les nuages ont du relief.
                            val sh0 = cShade!![k].toInt()
                            c = cloudColors[if (d < t + 22 && sh0 > 0) sh0 - 1 else sh0]
                        }
                    }
                }
                if (c != 0) buf[out + sx] = c
            }
        }
    }

    private fun ring(s: PxScreen, cx: Int, cy: Int, front: Boolean) {
        for (k in ringR.indices) {
            val a = ringA[k]; val rad = ringR[k]
            val x = rad * cos(a); val zl = rad * sin(a)
            val z = zl * co
            if ((z >= 0f) != front) continue
            val y = -zl * so
            val sx = cx + (x * cr - y * sr).roundToInt(); val sy = cy - (x * sr + y * cr).roundToInt()
            val size = ringS[k].toInt()
            if (size == 1) s.px(sx, sy, ringC[k]) else s.rect(sx, sy, size, size, ringC[k])
        }
    }

    // ── Ce que montre chaque pixel ────────────────────────────────────────────────────────────────────

    private fun mapPixels() {
        val rr = (r + .45f) * (r + .45f); val rrc = (rc + .45f) * (rc + .45f)
        for (j in 0 until side) for (i in 0 until side) {
            val dx = (i - rc).toFloat(); val dy = (j - rc).toFloat()
            val d2 = dx * dx + dy * dy
            val k = j * side + i
            if (d2 <= rr) {
                val row = locate(dx / r, dy / r, tw, th)
                sRow[k] = row shr 16; sIdx[k] = (row shr 16) * tw; sLon[k] = row and 0xffff
                sShade[k] = shade(dx / r, dy / r, i, j).toByte()
            }
            if (cIdx != null && d2 <= rrc) {
                val row = locate(dx / rc, dy / rc, ctw, cth)
                cRow!![k] = row shr 16; cIdx[k] = (row shr 16) * ctw; cLon!![k] = row and 0xffff
                cShade!![k] = shade(dx / rc, dy / rc, i, j).toByte()
                // Sur le disque, tout nuage se voit ; au-delà du bord, seuls les plus épais montent assez haut.
                val d = sqrt(d2)
                cThr!![k] = if (d <= r + .45f) 128 else (128 + (d - r) / (rc + .45f - r) * 118).toInt()
            }
        }
    }

    /** La ligne (×65536) et la colonne de la carte que montre le point ([nx], [ny]) du disque (y vers le bas). */
    private fun locate(nx: Float, ny: Float, w: Int, h: Int): Int {
        val nz = sqrt(max(0f, 1f - nx * nx - ny * ny)); val uy = -ny
        val lat = asin((nx * ax + uy * ay + nz * az).coerceIn(-1f, 1f))
        val lon = atan2(nx * e1x + uy * e1y, nx * e2x + uy * e2y + nz * e2z)
        val row = ((lat / PI.toFloat() + .5f) * h).toInt().coerceIn(0, h - 1)
        val col = (((lon / (2f * PI.toFloat())) + 1f) % 1f * w).toInt().coerceIn(0, w - 1)
        return (row shl 16) or col
    }

    /** Le ton (0 nuit, 1 ombre, 2 jour) d'un point du disque ; la lumière vient d'en haut à gauche. */
    private fun shade(nx: Float, ny: Float, x: Int, y: Int): Int {
        val nz = sqrt(max(0f, 1f - nx * nx - ny * ny))
        val lit = ((nx * LX + ny * LY + nz * LZ + .1f) / 1.1f).coerceIn(0f, 1f) + (BAYER[(y and 3) * 4 + (x and 3)] / 16f - .47f) * .09f
        return if (lit < .15f) 0 else if (lit < .44f) 1 else 2
    }

    // ── Les cartes ────────────────────────────────────────────────────────────────────────────────────

    /** Les matières d'une planète tellurique, dans l'ordre de [Style.ramps]. */
    private fun paintLand(seed: Int, rnd: Random) {
        val n = Noise(seed); val m = Noise(seed + 7)
        val oct = if (r > 60) 5 else if (r > 24) 4 else 3
        val f = 1.6f + rnd.nextFloat() * .9f
        val hgt = field(tw, th) { x, y, z -> n.fbm(x * f, y * f, z * f, oct) }
        val wet = field(tw, th) { x, y, z -> m.fbm(x * 2.2f + 5f, y * 2.2f, z * 2.2f, 3) }
        val q = quantile(hgt, style.sea); val top = quantile(hgt, .995f)
        for (row in 0 until th) {
            val lat = abs((row + .5f) / th - .5f) * 2f
            for (col in 0 until tw) {
                val k = row * tw + col
                val h = hgt[k]; val w = wet[k]
                tex[k] = when {
                    lat > style.ice + (h - q) * .8f + (w - .5f) * .25f -> ICE
                    h < q - .06f -> DEEP
                    h < q - .018f -> SEA
                    h < q -> SHALLOW
                    h < q + .009f -> BEACH
                    else -> {
                        val t = (h - q) / max(.01f, top - q)
                        when { t > .8f -> PEAK; t > .58f -> HILLS; w > .55f -> FOREST; w > .42f -> GRASS; else -> DRY }
                    }
                }.toByte()
            }
        }
    }

    /** Des bandes qui ondulent, une tempête, et des latitudes qui ne tournent pas à la même vitesse. */
    private fun paintGas(seed: Int, rnd: Random) {
        val n = Noise(seed)
        val bands = 5 + rnd.nextInt(7)
        val turb = .5f + rnd.nextFloat() * 1.1f
        val kinds = style.ramps.size - 1
        val order = IntArray(bands + 2).also { o -> for (b in o.indices) { var v: Int; do { v = rnd.nextInt(kinds) } while (b > 0 && v == o[b - 1]); o[b] = v } }
        val wave = field(tw, th) { x, y, z -> n.fbm(x * 2f, y * 2f, z * 2f, 3) }
        val spotRow = (th * (.3f + rnd.nextFloat() * .4f)).toInt(); val spotCol = rnd.nextInt(tw)
        val spotW = tw * (.04f + rnd.nextFloat() * .05f); val spotH = th * (.04f + rnd.nextFloat() * .04f)
        val stormy = rnd.nextInt(3) > 0
        for (row in 0 until th) {
            val lat = (row + .5f) / th
            rowSpeed[row] = 1f + .14f * sin(lat * bands * 1.7f)
            for (col in 0 until tw) {
                val k = row * tw + col
                val b = (lat * bands + (wave[k] - .5f) * turb * 2f).toInt().coerceIn(0, order.size - 1)
                var dc = abs(col - spotCol).toFloat(); if (dc > tw / 2) dc = tw - dc
                val e = (dc / spotW).let { it * it } + ((row - spotRow) / spotH).let { it * it }
                tex[k] = (if (stormy && e < 1f) kinds else order[b]).toByte()
            }
        }
    }

    /** Une lune : deux terrains et des cratères au rebord clair. */
    private fun paintMoon(seed: Int, rnd: Random) {
        val n = Noise(seed)
        val hgt = field(tw, th) { x, y, z -> n.fbm(x * 2.4f, y * 2.4f, z * 2.4f, 3) }
        val q = quantile(hgt, .45f)
        val craters = List(4 + r / 3) { FloatArray(4).also { c ->
            val u = rnd.nextFloat() * 2f - 1f; val t = rnd.nextFloat() * 2f * PI.toFloat(); val s = sqrt(1f - u * u)
            c[0] = s * cos(t); c[1] = u; c[2] = s * sin(t); c[3] = .12f + rnd.nextFloat() * .25f
        } }
        for (row in 0 until th) {
            val lat = ((row + .5f) / th - .5f) * PI.toFloat(); val cl = cos(lat); val sl = sin(lat)
            for (col in 0 until tw) {
                val lon = (col + .5f) / tw * 2f * PI.toFloat()
                val x = cl * cos(lon); val z = cl * sin(lon)
                var mat = if (hgt[row * tw + col] < q) 0 else 1
                for (c in craters) {
                    val d = sqrt((x - c[0]) * (x - c[0]) + (sl - c[1]) * (sl - c[1]) + (z - c[2]) * (z - c[2]))
                    if (d < c[3]) { mat = 0; break } else if (d < c[3] * 1.22f) mat = 2
                }
                tex[row * tw + col] = mat.toByte()
            }
        }
    }

    private fun paintClouds(seed: Int) {
        val n = Noise(seed)
        val oct = if (r > 60) 4 else 3
        // Écrasés en latitude : les nuages s'étirent le long des parallèles.
        val v = field(ctw, cth) { x, y, z -> n.fbm(x * 2.4f, y * 4.4f, z * 2.4f, oct) }
        val q = quantile(v, 1f - style.cover)
        val out = cloud!!
        for (k in v.indices) out[k] = (128 + (v[k] - q) * 1100f).toInt().coerceIn(0, 255).toByte()
    }

    /** Un champ sur la sphère, calculé à demi-définition puis agrandi (sans couture en longitude). */
    private fun field(w: Int, h: Int, f: (Float, Float, Float) -> Float): FloatArray {
        val hw = max(8, w / 2); val hh = max(4, h / 2)
        val small = FloatArray(hw * hh)
        for (j in 0 until hh) {
            val lat = ((j + .5f) / hh - .5f) * PI.toFloat(); val cl = cos(lat); val sl = sin(lat)
            for (i in 0 until hw) { val lon = (i + .5f) / hw * 2f * PI.toFloat(); small[j * hw + i] = f(cl * cos(lon), sl, cl * sin(lon)) }
        }
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = ((y + .5f) / h * hh - .5f).coerceIn(0f, hh - 1f); val j0 = fy.toInt(); val j1 = min(j0 + 1, hh - 1); val ty = fy - j0
            for (x in 0 until w) {
                var fx = (x + .5f) / w * hw - .5f; if (fx < 0f) fx += hw
                val i0 = fx.toInt() % hw; val i1 = (i0 + 1) % hw; val tx = fx - fx.toInt()
                val a = small[j0 * hw + i0] + (small[j0 * hw + i1] - small[j0 * hw + i0]) * tx
                val b = small[j1 * hw + i0] + (small[j1 * hw + i1] - small[j1 * hw + i0]) * tx
                out[y * w + x] = a + (b - a) * ty
            }
        }
        return out
    }

    private fun quantile(v: FloatArray, q: Float): Float {
        val step = max(1, v.size / 4000)
        val sample = FloatArray(v.size / step) { v[it * step] }.also { it.sort() }
        return sample[(q.coerceIn(0f, 1f) * (sample.size - 1)).toInt()]
    }

    /** Bruit de valeurs en trois dimensions : la carte se raccorde partout, pôles compris. */
    private class Noise(private val salt: Int) {
        private fun h(x: Int, y: Int, z: Int): Float {
            var k = x * 374761393 + y * 668265263 + z * 1440662683 + salt * 1274126177
            k = (k xor (k ushr 13)) * 1274126177
            k = k xor (k ushr 16)
            return (k and 0xffffff) / 16777215f
        }

        fun at(x: Float, y: Float, z: Float): Float {
            val fx = floor(x); val fy = floor(y); val fz = floor(z)
            val ix = fx.toInt(); val iy = fy.toInt(); val iz = fz.toInt()
            val tx = (x - fx).let { it * it * (3 - 2 * it) }; val ty = (y - fy).let { it * it * (3 - 2 * it) }; val tz = (z - fz).let { it * it * (3 - 2 * it) }
            fun lx(y0: Int, z0: Int): Float { val a = h(ix, y0, z0); return a + (h(ix + 1, y0, z0) - a) * tx }
            val a = lx(iy, iz); val b = lx(iy + 1, iz); val c = lx(iy, iz + 1); val d = lx(iy + 1, iz + 1)
            val ab = a + (b - a) * ty; val cd = c + (d - c) * ty
            return ab + (cd - ab) * tz
        }

        fun fbm(x: Float, y: Float, z: Float, oct: Int): Float {
            var amp = .5f; var f = 1f; var sum = 0f; var norm = 0f
            for (o in 0 until oct) { sum += amp * at(x * f + o * 17.3f, y * f + o * 9.7f, z * f + o * 5.1f); norm += amp; amp *= .5f; f *= 2.03f }
            return sum / norm
        }
    }

    companion object {
        const val LAND = 0; const val GAS = 1; const val MOON = 2
        // Les matières d'une planète tellurique, dans l'ordre de ses dégradés.
        private const val DEEP = 0; private const val SEA = 1; private const val SHALLOW = 2; private const val BEACH = 3
        private const val DRY = 4; private const val GRASS = 5; private const val FOREST = 6; private const val HILLS = 7
        private const val PEAK = 8; private const val ICE = 9
        private const val LX = -.56f; private const val LY = -.62f; private const val LZ = .55f
        private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
        private val RING_PALETTES = listOf("8os", "cbs", "ijk", "jk6", "lmo", "tuv", "qrs", "345", "o6k", "rsc")

        /** Profond, mer, haut-fond, plage, sec, prairie, forêt, collines, sommets, glace. */
        private fun land(vararg r: String) = r.toList()

        /** Une planète tellurique : terre, océan, jungle, désert ou monde étrange. */
        fun rocky(rnd: Random): Style = when (rnd.nextInt(6)) {
            0, 1 -> Style(LAND, land("1hh", "1hi", "hij", "qrs", "pqr", "def", "dde", "234", "345", "35k"),
                sea = .55f + rnd.nextFloat() * .15f, ice = .72f + rnd.nextFloat() * .15f, clouds = "256", cover = .3f + rnd.nextFloat() * .15f)
            2 -> Style(LAND, land("1hh", "1hi", "hij", "rsc", "def", "def", "dde", "dde", "234", "35k"),
                sea = .78f + rnd.nextFloat() * .1f, ice = .8f, clouds = "256", cover = .4f)
            3 -> Style(LAND, land("1tt", "ttu", "tuv", "qrs", "pqr", "qrs", "7pq", "7pq", "rsc", "35k"),
                sea = .06f + rnd.nextFloat() * .1f, ice = .9f, clouds = if (rnd.nextBoolean()) "2rs" else null, cover = .15f)
            4 -> Style(LAND, land("0ll", "llm", "lmn", "uvk", "tuv", "dtu", "1td", "7mn", "mno", "no6"),
                sea = .5f + rnd.nextFloat() * .15f, ice = .8f, clouds = "2no", cover = .3f)
            else -> Style(LAND, land("1hi", "hij", "ijk", "35k", "def", "def", "dde", "pqr", "345", "35k"),
                sea = .4f + rnd.nextFloat() * .15f, ice = .82f, clouds = "256", cover = .45f)
        }

        fun icy(rnd: Random) = Style(LAND, land("1hi", "hij", "ijk", "35k", "35k", "456", "45k", "345", "456", "456"),
            sea = .3f + rnd.nextFloat() * .2f, ice = .45f + rnd.nextFloat() * .2f, clouds = "256", cover = .25f)

        /** Mers de lave qui luisent même la nuit, croûte sombre, fumées. */
        fun lava(rnd: Random) = Style(LAND, land("89a", "9ab", "abc", "789", "012", "012", "123", "123", "234", "012"),
            sea = .3f + rnd.nextFloat() * .15f, clouds = if (rnd.nextBoolean()) "123" else null, cover = .2f)

        /** Une géante gazeuse : ses bandes, et en dernier le ton de sa tempête. */
        fun gas(rnd: Random): Style = Style(GAS, when (rnd.nextInt(6)) {
            0 -> listOf("pqr", "qrs", "rsc", "7pq", "789")
            1 -> listOf("hij", "ijk", "jk6", "1hi", "k56")
            2 -> listOf("lmn", "mno", "no6", "0lm", "789")
            3 -> listOf("tuv", "uvk", "vk6", "dtu", "abc")
            4 -> listOf("789", "89a", "9ab", "abc", "c56")
            else -> listOf("234", "345", "456", "123", "89a")
        })

        fun moonStyle(rnd: Random) = Style(MOON, when (rnd.nextInt(4)) {
            0 -> listOf("012", "123", "234")
            1 -> listOf("123", "234", "345")
            2 -> listOf("0pq", "pqr", "qrs")
            else -> listOf("123", "234", "35k")
        })
    }
}
