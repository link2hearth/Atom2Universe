package com.Atom2Universe.app.games.pixel

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Des effets de combat dessinés en code, à la façon des effets « pixelisés » des générateurs de VFX : chaque effet est
 * d'abord une forme lisse, une intensité de 0 à 1 et plus en chaque pixel (un éclat, des rayons, un anneau qui
 * s'élargit, une boule de feu rongée par un bruit), puis cette intensité devient un ton d'une rampe (du plus sombre au
 * plus clair, voir [PxRamps]), avec un tramage ordonné à la frontière entre deux tons. Les étincelles filent, freinées
 * par l'air et tirées par leur poids. Tout se calcule depuis l'âge de l'effet et son tirage : rien n'est gardé d'une
 * image à l'autre, rien n'est créé pendant le jeu.
 *
 *     val vfx = PxVfx()
 *     vfx.impact(x, y, PxVfx.tint(couleurDeLArme))   // un coup
 *     vfx.update(dt); vfx.draw(screen)                // à chaque image
 *
 * `dir` : le sens du coup (1 : vers la droite, -1 : vers la gauche, 0 : tout autour) ; les étincelles partent
 * surtout de ce côté.
 * `delay` : le temps avant que l'effet commence (le sort qui doit d'abord voler jusqu'au monstre).
 */
class PxVfx(capacity: Int = 12) {
    private val kind = IntArray(capacity)
    private val ex = FloatArray(capacity)
    private val ey = FloatArray(capacity)
    /** Négatif tant que l'effet attend son départ. */
    private val age = FloatArray(capacity)
    private val span = FloatArray(capacity)
    private val size = FloatArray(capacity)
    private val seed = IntArray(capacity)
    private val dir = IntArray(capacity)
    private val rampOf = arrayOfNulls<IntArray>(capacity)
    /** Sa hauteur, pour un soin ; pour un critique, vrai s'il n'a pas de rayons (seulement l'étoile). */
    private val tall = FloatArray(capacity)
    private val plain = BooleanArray(capacity)
    private var next = 0x2545F491

    /** Les rayons de l'effet en cours de dessin : direction, longueur, épaisseur. */
    private val rc = FloatArray(RAYS_MAX); private val rs = FloatArray(RAYS_MAX)
    private val rl = FloatArray(RAYS_MAX); private val rw = FloatArray(RAYS_MAX)

    /** Un coup : un éclat blanc, des rayons qui jaillissent puis se détachent, un anneau, des étincelles. */
    fun impact(x: Float, y: Float, ramp: IntArray, size: Float = 1f, dir: Int = 1, delay: Float = 0f) {
        spawn(IMPACT, x, y, ramp, size, dir, delay, IMPACT_END)
    }

    /**
     * Un coup critique : une étoile d'or à quatre branches, deux anneaux, des rayons et des étincelles de [ramp].
     * [rays] faux : sans les rayons tout autour.
     */
    fun crit(x: Float, y: Float, ramp: IntArray, size: Float = 1f, dir: Int = 1, delay: Float = 0f, rays: Boolean = true) {
        plain[spawn(CRIT, x, y, ramp, size, dir, delay, CRIT_END)] = !rays
    }

    /**
     * Un soin, autour de quelqu'un debout en ([x], [feet]), large de [wide] et haut de [high] pixels : une ellipse qui
     * s'élargit au sol, des lueurs qui montent en spirale autour de lui, des traits de lumière et de petites croix.
     */
    fun heal(x: Float, feet: Float, ramp: IntArray, wide: Float, high: Float, delay: Float = 0f) {
        tall[spawn(HEAL, x, feet, ramp, wide, 0, delay, HEAL_END)] = high
    }

    /** Un sort qui éclate : une boule de feu qui gonfle, se ronge et s'éteint en fumée, des braises. */
    fun blast(x: Float, y: Float, ramp: IntArray = HOT, size: Float = 1f, delay: Float = 0f) {
        spawn(BLAST, x, y, ramp, size, 1, delay, BLAST_END)
    }

    /** Un nuage de poussière : des bouffées qui roulent hors du centre, gonflent et s'effilochent. */
    fun puff(x: Float, y: Float, ramp: IntArray, size: Float = 1f, delay: Float = 0f) {
        spawn(PUFF, x, y, ramp, size, 1, delay, PUFF_END)
    }

    /** Des scintillements : de petites étoiles à quatre branches qui s'allument l'une après l'autre autour du centre. */
    fun twinkle(x: Float, y: Float, ramp: IntArray, size: Float = 1f, delay: Float = 0f) {
        spawn(TWINKLE, x, y, ramp, size, 1, delay, TWINKLE_END)
    }

    /**
     * Un cercle magique : deux anneaux qui se tracent, des runes qui tournent entre eux, une étoile à six branches,
     * des lueurs aspirées vers le centre, puis un éclair quand il se referme.
     */
    fun sigil(x: Float, y: Float, ramp: IntArray, size: Float = 1f, delay: Float = 0f) {
        spawn(SIGIL, x, y, ramp, size, 1, delay, SIGIL_END)
    }

    fun clear() = java.util.Arrays.fill(kind, NONE)

    /** Le nombre de places : les effets se lisent de 0 à [capacity] par [light]. */
    val capacity: Int get() = kind.size

    /**
     * La lumière que jette l'effet de la place [k] tant qu'il brille : x, y, rayon et couleur (0xRRGGBB) dans [out].
     * Rend faux si la place est vide, si l'effet attend son départ ou s'il ne brille plus.
     */
    fun light(k: Int, out: IntArray): Boolean {
        if (kind[k] == NONE || kind[k] == PUFF || kind[k] == HEAL || age[k] < 0f) return false
        val flash = when (kind[k]) { IMPACT -> IMPACT_FLASH; CRIT -> CRIT_FLASH; BLAST -> BLAST_FLASH; TWINKLE -> TWINKLE_END; else -> SIGIL_END }
        val p = age[k] / flash
        if (p >= 1f) return false
        val r = when (kind[k]) { IMPACT -> 8f; CRIT -> 11f; BLAST -> 10f; TWINKLE -> 8f; else -> 14f } * size[k]
        val ramp = rampOf[k]!!
        out[0] = ex[k].roundToInt(); out[1] = ey[k].roundToInt()
        out[2] = (r * 2.6f * (1f - p * .7f)).toInt()
        out[3] = (if (kind[k] == CRIT) GOLD[4] else ramp[ramp.size - 2]) and 0xFFFFFF
        return true
    }

    fun update(dt: Float) {
        for (i in kind.indices) if (kind[i] != NONE) { age[i] += dt; if (age[i] >= span[i]) kind[i] = NONE }
    }

    fun draw(s: PxScreen) {
        for (i in kind.indices) {
            if (kind[i] == NONE || age[i] < 0f) continue
            when (kind[i]) {
                IMPACT -> drawImpact(s, i); CRIT -> drawCrit(s, i); BLAST -> drawBlast(s, i)
                PUFF -> drawPuff(s, i); TWINKLE -> drawTwinkle(s, i); SIGIL -> drawSigil(s, i); HEAL -> drawHeal(s, i)
            }
        }
    }

    private fun spawn(k: Int, x: Float, y: Float, ramp: IntArray, sz: Float, d: Int, delay: Float, end: Float): Int {
        var at = 0; var worst = -1f
        for (i in kind.indices) {
            if (kind[i] == NONE) { at = i; break }
            val done = age[i] / span[i]
            if (done > worst) { worst = done; at = i }
        }
        next = next * 1103515245 + 12345
        kind[at] = k; ex[at] = x; ey[at] = y; age[at] = -delay; span[at] = end; size[at] = sz
        seed[at] = next ushr 1; dir[at] = d.coerceIn(-1, 1); rampOf[at] = ramp
        tall[at] = 0f; plain[at] = false
        return at
    }

    // ── Les effets ────────────────────────────────────────────────────────────────────────────

    private fun drawImpact(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i]; val cy = ey[i]; val r = 8f * sz
        if (t < IMPACT_FLASH) {
            val p = t / IMPACT_FLASH; val q = 1f - p
            val core = r * .5f * sqrt(q)
            val n = rays(sd, 5 + sd % 3, r, 1.1f, .8f, (1.3f * sz + .3f) * q.pow(.6f))
            val head = easeOut(min(1f, p / .3f)) * (1f + .25f * p)
            val tail = max(0f, (p - .2f) / .8f).pow(.8f)
            val ringR = r * (.35f + 1.05f * easeOut(p)); val ringW = 1.4f * sz * q + .4f
            val reach = r * 2.3f
            for (y in floor(cy - reach).toInt()..ceil(cy + reach).toInt()) for (x in floor(cx - reach).toInt()..ceil(cx + reach).toInt()) {
                val dx = x + .5f - cx; val dy = y + .5f - cy
                val d = sqrt(dx * dx + dy * dy)
                var v = if (d < core) (1f - d / core) * 1.7f * q + .3f else 0f
                val rd = abs(d - ringR)
                if (rd < ringW) v = max(v, (1f - rd / ringW) * .8f * q * (.6f + .8f * noise(dx * .4f, dy * .4f, sd)))
                v = max(v, ray(dx, dy, n, head, tail, 1f - .5f * p))
                tone(s, x, y, v, ramp, 2)
            }
        }
        sparks(s, cx, cy, t, sd, 6, r * 1.6f, IMPACT_END, dir[i], 140f, ramp, 2)
    }

    private fun drawCrit(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i]; val cy = ey[i]; val r = 11f * sz
        if (t < CRIT_FLASH) {
            val p = t / CRIT_FLASH; val q = 1f - p
            // L'étoile jaillit, tient un instant, puis rentre.
            val k = easeOut(min(1f, p / .12f)) * (1f - smooth(max(0f, (p - .35f) / .65f)))
            val lh = r * 2f * k; val lv = r * 1.3f * k; val ld = r * .75f * k
            val wide = 2.6f * sz * k + .2f
            val core = r * .5f * k
            val ring1 = r * (.4f + 1.6f * easeOut(p)); val w1 = 1.8f * q + .4f
            val p2 = (p - .15f) / .85f
            val ring2 = r * (.3f + 1.1f * easeOut(max(0f, p2))); val w2 = 1.2f * (1f - p2) + .3f
            val n = if (plain[i]) 0 else rays(sd, 8, r * 1.1f, 1f, .9f, (1.2f * sz + .3f) * q.pow(.6f))
            val head = easeOut(min(1f, p / .25f)) * (1f + .3f * p)
            val tail = max(0f, (p - .15f) / .85f).pow(.8f)
            val reach = r * 2.5f
            for (y in floor(cy - reach).toInt()..ceil(cy + reach).toInt()) for (x in floor(cx - reach).toInt()..ceil(cx + reach).toInt()) {
                val dx = x + .5f - cx; val dy = y + .5f - cy
                val ax = abs(dx); val ay = abs(dy)
                val d = sqrt(dx * dx + dy * dy)
                // L'or : l'étoile, son cœur, les anneaux.
                var g = if (d < core) (1f - d / core) * 1.8f else 0f
                g = max(g, spike(ax, ay, lh, wide)); g = max(g, spike(ay, ax, lv, wide))
                val u = abs(dx + dy) * .7071f; val w = abs(dx - dy) * .7071f
                g = max(g, spike(u, w, ld, wide * .6f)); g = max(g, spike(w, u, ld, wide * .6f))
                val e1 = abs(d - ring1)
                if (e1 < w1) g = max(g, (1f - e1 / w1) * .9f * q)
                if (p2 > 0f) { val e2 = abs(d - ring2); if (e2 < w2) g = max(g, (1f - e2 / w2) * .7f * (1f - p2)) }
                val c = color(x, y, g, GOLD, 1)
                if (c != 0) s.px(x, y, c)
                else tone(s, x, y, ray(dx, dy, n, head, tail, 1f - .5f * p), ramp, 2)
            }
        }
        sparks(s, cx, cy, t, sd, 10, r * 1.7f, CRIT_END, dir[i], 140f, ramp, 2)
        sparks(s, cx, cy, t, sd xor 0x5bd1e995, 5, r * 1.3f, CRIT_END * .8f, 0, 100f, GOLD, 2)
    }

    private fun drawBlast(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i]; val cy = ey[i]; val r = 10f * sz
        val p = min(1f, t / BLAST_FLASH); val q = 1f - p
        val fy = cy - r * .35f * p
        val fr = r * (.4f + .75f * easeOut(min(1f, p / .5f)))
        val sr = r * (.55f + .95f * p)
        val sy = cy - r * .35f - r * .6f * p
        val smoke = min(1f, max(0f, (p - .2f) * 3f)) * (1f - min(1f, max(0f, (p - .7f) / .3f)))
        val ps = p / .3f
        val ringR = r * (.6f + 1.3f * ps)
        val off = (sd and 1023).toFloat()
        if (t < BLAST_FLASH) {
            val reach = max(fr, sr) * 1.35f + 2f
            for (y in floor(fy - reach).toInt()..ceil(cy + reach).toInt()) for (x in floor(cx - reach).toInt()..ceil(cx + reach).toInt()) {
                val dx = x + .5f - cx; val dy = y + .5f - fy
                val d = sqrt(dx * dx + dy * dy)
                // Le feu : chaud au centre, déchiré par le bruit qui monte, puis rongé par les trous qui s'ouvrent.
                val n = noise(dx * .3f + off, dy * .3f + p * 2.5f, sd) * .65f + noise(dx * .6f + 31f, dy * .6f + p * 4f, sd) * .35f
                var heat = (1f - d / fr) * 1.35f + (n - .5f) * .9f + .35f * q - .55f * p - max(0f, p - .3f) * 2.2f * (1f - n)
                if (p < .08f) heat += .8f
                val c = color(x, y, heat, ramp, 0)
                if (c != 0) { s.px(x, y, c); continue }
                // L'onde de choc, au tout début.
                if (ps < 1f) {
                    val e = abs(sqrt(dx * dx + (y + .5f - cy) * (y + .5f - cy)) - ringR)
                    if (e < 1.4f) { val cc = color(x, y, (1f - e / 1.4f) * (1f - ps), ramp, 3); if (cc != 0) { s.px(x, y, cc); continue } }
                }
                // La fumée, qui monte derrière.
                if (smoke > 0f) {
                    val sx = x + .5f - cx; val sdy = y + .5f - sy
                    val ds = sqrt(sx * sx + sdy * sdy)
                    val n2 = noise(sx * .25f + 50f, sdy * .25f + p * 1.5f, sd)
                    tone(s, x, y, ((1f - ds / sr) * 1.1f + (n2 - .5f) * .9f) * smoke, SMOKE, 0)
                }
            }
        }
        sparks(s, cx, cy, t, sd, 9, r * 1.5f, BLAST_END, 0, 90f, ramp, 2)
    }

    private fun drawPuff(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i]; val cy = ey[i]; val r = 12f * sz
        val p = min(1f, t / PUFF_END)
        val go = easeOut(p)
        // Les bouffées : chacune part vers le haut ou sur le côté, et gonfle en s'éloignant.
        val n = min(PUFFS, RAYS_MAX)
        for (k in 0 until n) {
            val a = -1.5708f + (rnd(sd, k) - .5f) * 3.4f
            val far = r * (.45f + .6f * rnd(sd, k + 20)) * go
            rc[k] = cx + cos(a) * far; rs[k] = cy + sin(a) * far * .7f - r * .15f * p
            rl[k] = r * (.32f + .22f * rnd(sd, k + 40)) * (.6f + .7f * p)
        }
        val off = (sd and 1023).toFloat()
        val reach = r * 1.9f
        for (y in floor(cy - reach).toInt()..ceil(cy + reach * .6f).toInt()) for (x in floor(cx - reach).toInt()..ceil(cx + reach).toInt()) {
            val px = x + .5f; val py = y + .5f
            var f = -1f
            for (k in 0 until n) {
                val dx = px - rc[k]; val dy = py - rs[k]
                val d = sqrt(dx * dx + dy * dy)
                if (d < rl[k] * 1.4f) f = max(f, 1f - d / rl[k])
            }
            if (f <= -.4f) continue
            val nz = noise((px - cx) * .35f + off, (py - cy) * .35f - p * 2f, sd)
            // Il s'effiloche : le bruit ronge les bords de plus en plus.
            tone(s, x, y, (f + (nz - .5f) * .7f) * 1.3f - p * 1.05f + .15f, ramp, 1)
        }
    }

    private fun drawTwinkle(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i]; val cy = ey[i]; val r = 14f * sz
        val p = min(1f, t / TWINKLE_END)
        // Les étoiles : leur place autour du centre (plutôt au-dessus), leur taille ; chacune s'allume puis s'éteint.
        val n = min(STARS, RAYS_MAX)
        for (k in 0 until n) {
            val a = rnd(sd, k) * TAU; val far = r * (.25f + 1.05f * sqrt(rnd(sd, k + 20)))
            rc[k] = cx + cos(a) * far; rs[k] = cy + sin(a) * far * .8f - r * .2f
            val u = (t - k * STAR_GAP) / STAR_LIFE
            rl[k] = if (u <= 0f || u >= 1f) 0f else sin(u * PI) * (3.5f + 3.5f * rnd(sd, k + 40)) * sz
        }
        val ring = r * (.3f + 1.1f * easeOut(min(1f, p / .4f))); val rw = 1.3f
        val ringK = max(0f, 1f - p / .4f)
        val reach = r * 1.6f + 8f * sz
        for (y in floor(cy - reach).toInt()..ceil(cy + reach).toInt()) for (x in floor(cx - reach).toInt()..ceil(cx + reach).toInt()) {
            val px = x + .5f; val py = y + .5f
            var v = 0f
            for (k in 0 until n) {
                val len = rl[k]; if (len <= 0f) continue
                val ax = abs(px - rc[k]); val ay = abs(py - rs[k])
                if (ax >= len && ay >= len) continue
                val wide = .45f + len * .18f
                v = max(v, max(spike(ax, ay, len, wide), spike(ay, ax, len, wide)))
            }
            if (ringK > 0f) {
                val e = abs(sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy)) - ring)
                if (e < rw) v = max(v, (1f - e / rw) * .8f * ringK)
            }
            tone(s, x, y, v, ramp, 1)
        }
    }

    private fun drawSigil(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i]; val cy = ey[i]; val r = 22f * sz
        val p = min(1f, t / SIGIL_END)
        // Il se trace, tourne, puis s'efface en laissant un éclair au centre.
        val draw = easeOut(min(1f, p / .25f))
        val fade = 1f - smooth(max(0f, (p - .6f) / .4f))
        val rot = p * 2.4f
        val outer = r * (.6f + .4f * draw); val inner = outer * .7f
        // L'arc déjà tracé : les anneaux se dessinent en tournant, depuis le haut.
        val sweep = draw * TAU
        val reach = r * 1.15f
        for (y in floor(cy - reach).toInt()..ceil(cy + reach).toInt()) for (x in floor(cx - reach).toInt()..ceil(cx + reach).toInt()) {
            val dx = x + .5f - cx; val dy = y + .5f - cy
            val d = sqrt(dx * dx + dy * dy)
            if (d > reach) continue
            var ang = kotlin.math.atan2(dx, -dy)
            if (ang < 0f) ang += TAU
            if (ang > sweep) continue
            var v = 0f
            val e1 = abs(d - outer); if (e1 < 1.1f) v = (1f - e1 / 1.1f) * 1.2f
            val e2 = abs(d - inner); if (e2 < .9f) v = max(v, (1f - e2 / .9f))
            // Les runes : de petits traits, deux à deux, qui tournent entre les anneaux.
            if (d > inner + 2f && d < outer - 2f) {
                val cell = ((ang - rot) / TAU * RUNES + RUNES * 8).toInt() % RUNES
                val mid = (cell + .5f) / RUNES * TAU + rot
                val off = abs(((ang - mid + PI * 9f) % TAU) - PI) * d
                val pick = rnd(sd, cell)
                if (off < .7f || (pick > .5f && abs(d - (inner + outer) / 2f) < .7f && off < 2.2f)) v = max(v, .75f)
            }
            tone(s, x, y, v * fade, ramp, 2)
        }
        // L'étoile à six branches, inscrite dans l'anneau du dedans, qui tourne dans l'autre sens.
        if (draw > .6f && fade > .3f) {
            val c = ramp[ramp.size - 2]
            for (j in 0 until 6) {
                val a0 = -rot * 1.3f + j * TAU / 6f; val a1 = a0 + 2f * TAU / 6f
                val rr = inner - 1f
                s.line((cx + sin(a0) * rr).roundToInt(), (cy - cos(a0) * rr).roundToInt(),
                    (cx + sin(a1) * rr).roundToInt(), (cy - cos(a1) * rr).roundToInt(), c)
            }
        }
        // Des lueurs aspirées vers le centre, puis l'éclair quand le cercle se referme.
        for (k in 0 until MOTES) {
            val u = (p - k * .03f) / .55f
            if (u <= 0f || u >= 1f) continue
            val a = rnd(sd, k + 60) * TAU + u * 1.5f
            val far = r * 1.3f * (1f - u * u)
            val far0 = r * 1.3f * (1f - (u - .06f).coerceAtLeast(0f).let { it * it })
            val mx = (cx + sin(a) * far).roundToInt(); val my = (cy - cos(a) * far).roundToInt()
            s.line((cx + sin(a) * far0).roundToInt(), (cy - cos(a) * far0).roundToInt(), mx, my, ramp[ramp.size - 3])
            s.px(mx, my, ramp[ramp.size - 1])
        }
        val flash = (p - .62f) / .3f
        if (flash > 0f && flash < 1f) {
            val core = r * .55f * sin(flash * PI)
            for (y in floor(cy - core).toInt()..ceil(cy + core).toInt()) for (x in floor(cx - core).toInt()..ceil(cx + core).toInt()) {
                val dx = x + .5f - cx; val dy = y + .5f - cy
                tone(s, x, y, (1f - sqrt(dx * dx + dy * dy) / core) * 1.6f, ramp, 2)
            }
        }
    }

    private fun drawHeal(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!
        val cx = ex[i]; val feet = ey[i]; val wide = size[i]; val high = tall[i]
        val p = min(1f, t / HEAL_END)
        val n = ramp.size
        // Au sol : une ellipse qui s'élargit, puis se défait en pointillés.
        if (p < .6f) {
            val q = p / .6f
            val rx = wide * (.35f + .5f * easeOut(q)); val ry = max(1.5f, rx * .28f)
            val steps = (rx * 4f).toInt().coerceAtLeast(12)
            val c = ramp[if (q < .5f) n - 1 else n - 3]
            for (k in 0 until steps) {
                if (q > .5f && k and 1 == 1) continue
                val a = k * TAU / steps
                s.px((cx + cos(a) * rx).roundToInt(), (feet + sin(a) * ry).roundToInt(), c)
            }
        }
        // Des lueurs qui montent en spirale autour du corps : plus claires quand elles passent devant.
        for (k in 0 until HEAL_MOTES) {
            val u = (t - k * .045f) / .55f
            if (u <= 0f || u >= 1f) continue
            val start = rnd(sd, k) * TAU
            val a = start + u * 5f; val u0 = max(0f, u - .08f); val a0 = start + u0 * 5f
            val x = cx + sin(a) * wide * .5f * (1f - .35f * u); val y = feet - 2f - u * high
            val x0 = cx + sin(a0) * wide * .5f * (1f - .35f * u0); val y0 = feet - 2f - u0 * high
            val tone = (if (cos(a) > 0f) n - 1 else n - 3) - (if (u > .75f) 1 else 0)
            s.line(x0.roundToInt(), y0.roundToInt(), x.roundToInt(), y.roundToInt(), ramp[max(1, tone - 2)])
            s.px(x.roundToInt(), y.roundToInt(), ramp[tone])
        }
        // Des traits de lumière qui filent vers le haut.
        for (k in 0 until HEAL_SHAFTS) {
            val u = (t - .1f - k * .07f) / .4f
            if (u <= 0f || u >= 1f) continue
            val x = (cx + (rnd(sd, k + 30) - .5f) * wide).roundToInt()
            val y = (feet - 4f - u * high * .9f).roundToInt()
            val len = ((4f + 4f * rnd(sd, k + 50)) * sin(u * PI)).roundToInt()
            s.line(x, y, x, y + len, ramp[n - 3])
            s.px(x, y, ramp[n - 1])
        }
        // De petites croix qui s'ouvrent, montent un peu et se referment.
        for (k in 0 until HEAL_CROSSES) {
            val u = (t - .15f - k * .1f) / .35f
            if (u <= 0f || u >= 1f) continue
            val x = (cx + (rnd(sd, k + 70) - .5f) * wide * .9f).roundToInt()
            val y = (feet - high * (.25f + .7f * rnd(sd, k + 90)) - u * 4f).roundToInt()
            val arm = if (u < .2f || u > .8f) 0 else if (u < .35f || u > .65f) 1 else 2
            s.px(x, y, ramp[n - 1])
            for (a in 1..arm) {
                val c = if (a == 2) ramp[n - 2] else ramp[n - 1]
                s.px(x - a, y, c); s.px(x + a, y, c); s.px(x, y - a, c); s.px(x, y + a, c)
            }
        }
    }

    // ── Les formes ────────────────────────────────────────────────────────────────────────────

    /**
     * Tire [count] rayons autour du centre, de [r] × ([len] + [spread] × hasard) pixels et d'épaisseur [wide] à leur
     * base ; rend leur nombre.
     */
    private fun rays(sd: Int, count: Int, r: Float, len: Float, spread: Float, wide: Float): Int {
        val n = min(count, RAYS_MAX)
        for (j in 0 until n) {
            val a = j * TAU / n + (rnd(sd, j) - .5f) * .8f
            rc[j] = cos(a); rs[j] = sin(a)
            rl[j] = r * (len + spread * rnd(sd, j + 20))
            rw[j] = wide * (.75f + .5f * rnd(sd, j + 40))
        }
        return n
    }

    /**
     * L'intensité des rayons au point ([dx], [dy]) du centre : chacun va de [tail] à [head] fois sa longueur, épais
     * côté centre et pointu au bout.
     */
    private fun ray(dx: Float, dy: Float, n: Int, head: Float, tail: Float, gain: Float): Float {
        var v = 0f
        for (j in 0 until n) {
            val a = dx * rc[j] + dy * rs[j]
            val from = rl[j] * tail; val to = rl[j] * head
            if (a <= from || a >= to) continue
            val u = (a - from) / (to - from)
            val wa = rw[j] * (1f - u)
            val perp = abs(dy * rc[j] - dx * rs[j])
            if (perp >= wa) continue
            v = max(v, (1f - perp / wa) * (1.25f - .5f * u) * gain)
        }
        return v
    }

    /** Une branche d'étoile le long d'un axe : [along] jusqu'à [len], fine comme une aiguille vers sa pointe. */
    private fun spike(along: Float, across: Float, len: Float, wide: Float): Float {
        if (along >= len) return 0f
        val wa = wide * (1f - along / len).pow(1.7f)
        return if (across < wa) (1f - across / wa) * 1.5f else 0f
    }

    /**
     * [count] étincelles tirées de [sd] : chacune part du centre et file jusqu'à [reach] pixels environ, freinée par
     * l'air, vers le côté [bias] (0 : tout autour), et retombe de [gravity] pixels par seconde². Elle s'éteint avant
     * [life] secondes, en descendant la rampe depuis son ton le plus clair (jamais sous [low]).
     */
    private fun sparks(s: PxScreen, cx: Float, cy: Float, t: Float, sd: Int, count: Int, reach: Float, life: Float,
                       bias: Int, gravity: Float, ramp: IntArray, low: Int) {
        val n = ramp.size - low
        for (k in 0 until count) {
            val r1 = rnd(sd, 100 + k * 3); val r2 = rnd(sd, 101 + k * 3); val r3 = rnd(sd, 102 + k * 3)
            val lk = life * (.45f + .55f * r2)
            if (t >= lk) continue
            val ang = if (bias == 0) r1 * TAU else (if (bias > 0) 0f else PI) - .35f * bias + (r1 - .5f) * 2.4f
            val v0 = reach * DRAG * (.55f + .75f * r3)
            val c = cos(ang); val sn = sin(ang)
            val t0 = max(0f, t - .035f)
            val k1 = v0 * (1f - exp(-DRAG * t)) / DRAG; val k0 = v0 * (1f - exp(-DRAG * t0)) / DRAG
            val hx = (cx + c * k1).roundToInt(); val hy = (cy + sn * k1 + .5f * gravity * t * t).roundToInt()
            val tx = (cx + c * k0).roundToInt(); val ty = (cy + sn * k0 + .5f * gravity * t0 * t0).roundToInt()
            val idx = low + ((1f - t / lk) * n).toInt().coerceIn(0, n - 1)
            s.line(tx, ty, hx, hy, ramp[max(low, idx - 1)])
            s.px(hx, hy, ramp[idx])
        }
    }

    // ── Les tons ──────────────────────────────────────────────────────────────────────────────

    /** Pose en ([x], [y]) le ton de [ramp] (à partir du rang [from]) que donne l'intensité [v] ; rien sous le premier. */
    private fun tone(s: PxScreen, x: Int, y: Int, v: Float, ramp: IntArray, from: Int) {
        val c = color(x, y, v, ramp, from)
        if (c != 0) s.px(x, y, c)
    }

    private fun color(x: Int, y: Int, v: Float, ramp: IntArray, from: Int): Int {
        if (v <= 0f) return 0
        val n = ramp.size - from
        val i = (v * n + BAYER[(y and 3) * 4 + (x and 3)]).toInt()
        return if (i <= 0) 0 else ramp[from + min(i, n) - 1]
    }

    companion object {
        private const val NONE = 0
        private const val IMPACT = 1
        private const val CRIT = 2
        private const val BLAST = 3
        private const val PUFF = 4
        private const val TWINKLE = 5
        private const val SIGIL = 6
        private const val HEAL = 7
        private const val HEAL_END = .95f
        /** Un soin : ses lueurs en spirale, ses traits de lumière, ses croix. */
        private const val HEAL_MOTES = 10
        private const val HEAL_SHAFTS = 5
        private const val HEAL_CROSSES = 4
        private const val PUFF_END = .8f
        private const val TWINKLE_END = 1f
        private const val SIGIL_END = 1.3f
        /** Les bouffées d'un nuage ; les étoiles d'un scintillement, l'écart entre deux et leur durée. */
        private const val PUFFS = 7
        private const val STARS = 9
        private const val STAR_GAP = .07f
        private const val STAR_LIFE = .34f
        /** Les runes d'un cercle magique, et les lueurs qu'il aspire. */
        private const val RUNES = 14
        private const val MOTES = 12
        /** Durée de l'éclat, puis de tout l'effet (ses dernières étincelles comprises), en secondes. */
        private const val IMPACT_FLASH = .2f
        private const val IMPACT_END = .34f
        private const val CRIT_FLASH = .38f
        private const val CRIT_END = .55f
        private const val BLAST_FLASH = .62f
        private const val BLAST_END = .8f
        private const val RAYS_MAX = 12
        /** Le frein de l'air sur les étincelles, par seconde. */
        private const val DRAG = 7f
        private const val TAU = 6.2831855f
        private const val PI = 3.1415927f

        /** Le tramage ordonné 4 × 4, centré sur zéro : la part d'un ton ajoutée ou retirée en chaque pixel. */
        private val BAYER = FloatArray(16).also {
            val m = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
            for (k in 0 until 16) it[k] = (m[k] + .5f) / 16f - .5f
        }

        private fun ramp(vararg rgb: Int): IntArray = IntArray(rgb.size) { rgb[it] or (0xFF shl 24) }

        /** L'or d'un coup critique, jusqu'au blanc. */
        val GOLD = ramp(0x884b2b, 0xbe772b, 0xf79617, 0xf9c22b, 0xfbff86, 0xffffff)
        /** Le feu d'une explosion, du rouge sombre au blanc brûlant. */
        val HOT = ramp(0x6e2727, 0xb33831, 0xea4f36, 0xf79617, 0xf9c22b, 0xfff3b0)
        /** La fumée. */
        val SMOKE = ramp(0x202e37, 0x394a50, 0x577277)

        private val tints = HashMap<Int, IntArray>()

        /**
         * Une rampe de six tons dans la teinte de [color] (une arme, un élément), du sombre au presque blanc. Une
         * couleur grise donne l'acier ([PxRamps.STEEL]).
         */
        fun tint(color: Int): IntArray {
            val key = color and 0xFFFFFF
            tints[key]?.let { return it }
            var sat = 0f
            PxColor.hsv(color) { sat = it[1] }
            val out = if (sat < .2f) PxRamps.STEEL else {
                val sv = floatArrayOf(1.1f, .35f, 1f, .55f, .95f, .78f, .8f, .95f, .45f, 1f, .12f, 1f)
                IntArray(6) { k -> PxColor.hsv(color or (0xFF shl 24)) { it[1] = min(1f, sat * sv[k * 2]); it[2] = sv[k * 2 + 1] } }
            }
            if (tints.size >= 24) tints.clear()
            tints[key] = out
            return out
        }

        private fun easeOut(t: Float): Float { val u = 1f - t; return 1f - u * u * u }
        private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

        private fun hash(x: Int, y: Int, s: Int): Float {
            var h = x * 374761393 + y * 668265263 + s * 1442695041
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            return (h and 0xFFFF) / 65535f
        }

        /** Le hasard [k] d'un effet de tirage [sd], entre 0 et 1. */
        private fun rnd(sd: Int, k: Int): Float = hash(k, 7919, sd)

        /** Un bruit lisse entre 0 et 1, une bosse par unité. */
        private fun noise(x: Float, y: Float, sd: Int): Float {
            val ix = floor(x).toInt(); val iy = floor(y).toInt()
            val fx = x - ix; val fy = y - iy
            val ux = fx * fx * (3f - 2f * fx); val uy = fy * fy * (3f - 2f * fy)
            val a = hash(ix, iy, sd); val b = hash(ix + 1, iy, sd)
            val c = hash(ix, iy + 1, sd); val d = hash(ix + 1, iy + 1, sd)
            val top = a + (b - a) * ux; val low = c + (d - c) * ux
            return top + (low - top) * uy
        }
    }
}
