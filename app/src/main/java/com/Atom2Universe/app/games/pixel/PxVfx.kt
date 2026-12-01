package com.Atom2Universe.app.games.pixel

import kotlin.math.abs
import kotlin.math.atan2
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
    /** Un second point : le bout d'un éclair ; pour un coup de lame, (x) l'angle vers lequel il bombe. */
    private val tx = FloatArray(capacity)
    private val ty = FloatArray(capacity)
    /** Change à chaque effet posé dans la place : un numéro rendu par [vortex] ou [poison] ne vise plus un autre effet. */
    private val gen = IntArray(capacity)
    /** Pour un butin qui file ([collect]) : sa forme ([charm]) et, au-dessus du huitième bit, combien il y en a. */
    private val form = IntArray(capacity)
    private var next = 0x2545F491

    /** Les points d'un éclair en cours de dessin. */
    private val bx = FloatArray(BOLT_PTS); private val by = FloatArray(BOLT_PTS)
    /** Le décalage du dessin en cours ([draw]). */
    private var offX = 0f
    private var offY = 0f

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
     * Un butin qui file vers son compteur : [count] formes de [charm] ([shape] : des pièces, des éclats de roche, des
     * étoiles, des gigots…) jaillissent de ([x], [y]) en éventail vers le haut, chacune un peu après l'autre, puis
     * s'incurvent jusqu'à ([toX], [toY]) en laissant une traînée, et y scintillent en arrivant.
     */
    fun collect(x: Float, y: Float, toX: Float, toY: Float, ramp: IntArray, shape: Int, count: Int = 6, size: Float = 1f, delay: Float = 0f) {
        val n = count.coerceIn(1, COLLECT_MAX)
        val at = spawn(COLLECT, x, y, ramp, size, 1, delay, (n - 1) * COLLECT_GAP + COLLECT_STAGGER + COLLECT_TRIP * 1.3f + COLLECT_FLASH)
        tx[at] = toX; ty[at] = toY; form[at] = shape or (n shl 8)
    }

    /**
     * Un cercle magique : deux anneaux qui se tracent, des runes qui tournent entre eux, une étoile à six branches,
     * des lueurs aspirées vers le centre, puis un éclair quand il se referme.
     */
    fun sigil(x: Float, y: Float, ramp: IntArray, size: Float = 1f, delay: Float = 0f) {
        spawn(SIGIL, x, y, ramp, size, 1, delay, SIGIL_END)
    }

    /**
     * Un coup de lame en croissant, centré en ([x], [y]) : l'arc se trace dans le sens du coup, vif sur son bord, puis
     * s'effrite en braises depuis sa queue. [face] : l'angle (en radians, 0 vers la droite, sens des aiguilles d'une
     * montre) vers lequel il bombe ; [turn] : 1 s'il tourne dans le sens des aiguilles d'une montre, -1 sinon.
     */
    fun slash(x: Float, y: Float, ramp: IntArray, size: Float = 1f, face: Float = 0f, turn: Int = 1, delay: Float = 0f) {
        tx[spawn(SLASH, x, y, ramp, size, if (turn < 0) -1 else 1, delay, SLASH_END)] = face
    }

    /**
     * Un éclair de ([x], [y]) à ([toX], [toY]) : un tronc brisé qui change de forme à chaque image, deux branches,
     * un halo, puis un éclat et des étincelles au bout.
     */
    fun bolt(x: Float, y: Float, toX: Float, toY: Float, ramp: IntArray = ZAP, size: Float = 1f, delay: Float = 0f) {
        val at = spawn(BOLT, x, y, ramp, size, 0, delay, BOLT_END)
        tx[at] = toX; ty[at] = toY
    }

    /** Une nova : un cœur blanc déchiqueté, de longues griffes de lumière, puis un petit tourbillon qui s'éteint. */
    fun nova(x: Float, y: Float, ramp: IntArray = VOID, size: Float = 1f, delay: Float = 0f) {
        spawn(NOVA, x, y, ramp, size, 0, delay, NOVA_END)
    }

    /** Une éclaboussure : une croix blanche, une couronne déchiquetée qui s'élargit, se creuse et sèche, des gouttes. */
    fun splatter(x: Float, y: Float, ramp: IntArray = BLOOD, size: Float = 1f, delay: Float = 0f) {
        spawn(SPLAT, x, y, ramp, size, 0, delay, SPLAT_END)
    }

    /**
     * Une tornade posée au sol en ([x], [y]), qui dure [life] secondes : des filets qui tournent en ellipses empilées,
     * des débris emportés. Rend un numéro pour la déplacer ([move]) ou l'arrêter avant la fin ([stop]).
     */
    fun vortex(x: Float, y: Float, ramp: IntArray, size: Float = 1f, life: Float = 2f): Int =
        handle(spawn(VORTEX, x, y, ramp, size, 0, 0f, max(life, .7f)))

    /**
     * Une flaque de poison en ([x], [y]), qui dure [life] secondes : un nuage tramé qui roule, des bulles qui montent
     * et éclatent, une ellipse en pointillés au sol. Rend un numéro pour la déplacer ([move]) ou l'arrêter ([stop]).
     */
    fun poison(x: Float, y: Float, ramp: IntArray = PxRamps.JADE, size: Float = 1f, life: Float = 3f): Int =
        handle(spawn(POISON, x, y, ramp, size, 0, 0f, max(life, .8f)))

    /**
     * Un feu posé au sol en ([x], [y]), qui dure [life] secondes : des langues de flamme qui montent en se tordant, un
     * cœur clair à la base, des pointes sombres qui se détachent, des braises qui s'envolent. Rend un numéro pour le
     * déplacer ([move]), le grossir ([resize]) ou l'éteindre ([stop]).
     */
    fun flame(x: Float, y: Float, ramp: IntArray = HOT, size: Float = 1f, life: Float = 2f): Int =
        handle(spawn(FLAME, x, y, ramp, size, 0, 0f, max(life, .7f)))

    /**
     * Une météore qui tombe d'en haut à droite et s'écrase en ([x], [y]) : sa traînée de feu, puis une onde aplatie au
     * sol, un dôme de feu, des éclats de pierre et de la poussière.
     */
    fun meteor(x: Float, y: Float, ramp: IntArray = HOT, size: Float = 1f, delay: Float = 0f) {
        spawn(METEOR, x, y, ramp, size, 0, delay, METEOR_END)
    }

    /**
     * Un feu d'artifice : une fusée qui monte en crépitant jusqu'en ([x], [y]), puis une gerbe ronde d'étincelles qui
     * retombent en laissant leur trace et crépitent avant de s'éteindre.
     */
    fun firework(x: Float, y: Float, ramp: IntArray = GOLD, size: Float = 1f, delay: Float = 0f) {
        spawn(FIREWORK, x, y, ramp, size, 0, delay, FIREWORK_END)
    }

    /** Des confettis de toutes les couleurs, lancés en gerbe depuis ([x], [y]), qui retombent en tournoyant. */
    fun confetti(x: Float, y: Float, size: Float = 1f, delay: Float = 0f) {
        spawn(CONFETTI, x, y, RAINBOW, size, 0, delay, CONFETTI_END)
    }

    /**
     * Une volute de fumée qui monte de ([x], [y]) pendant [life] secondes : des bouffées qui s'enroulent, gonflent et
     * s'effilochent en montant ([smoke]). Avec [HOT], une langue de feu qui tourne à la braise. [speed] : plus vite (une
     * flamme) ou plus lentement (une fumée qui traîne). Rend un numéro pour la déplacer ([move]) ou l'arrêter ([stop]).
     */
    fun wisp(x: Float, y: Float, ramp: IntArray = ASH, size: Float = 1f, life: Float = 1.6f, speed: Float = 1f, delay: Float = 0f): Int {
        val k = speed.coerceIn(.3f, 4f)
        val at = spawn(WISP, x, y, ramp, size, 0, delay, max(life, .1f) + SMOKE_CLIMB / k)
        tall[at] = k
        return handle(at)
    }

    /**
     * Des bulles qui montent de ([x], [y]) en se balançant, grossissent et éclatent. [shape] : leur forme ([CIRCLE],
     * [TRIANGLE], [SQUARE], [DIAMOND], [STAR], [HEART], ou [MIXED] : un peu de chaque, sauf le cœur) ; les formes à
     * angles tournent sur elles-mêmes. [count] : combien (seize au plus).
     */
    fun bubbles(x: Float, y: Float, ramp: IntArray = PxRamps.ICE, shape: Int = CIRCLE, size: Float = 1f, count: Int = 8, delay: Float = 0f) {
        val at = spawn(BUBBLES, x, y, ramp, size, 0, delay, BUBBLES_END)
        tx[at] = shape.toFloat(); ty[at] = count.coerceIn(1, BUBBLE_MAX).toFloat()
    }

    /**
     * Des spirales qui ondulent : [arms] bras qui se déroulent depuis ([x], [y]) en tournant, parcourus de vagues qui
     * filent vers leur pointe, puis qui rentrent et s'éteignent en un éclat. [flat] sous 1 les couche vers le sol (vues
     * de trois quarts, autour de quelqu'un) ; [turn] : 1 dans le sens des aiguilles d'une montre, -1 sinon.
     */
    fun spiral(x: Float, y: Float, ramp: IntArray = PxRamps.ARCANE, size: Float = 1f, arms: Int = 3, flat: Float = 1f, turn: Int = 1,
               delay: Float = 0f) {
        val at = spawn(SPIRAL, x, y, ramp, size, if (turn < 0) -1 else 1, delay, SPIRAL_END)
        tx[at] = arms.coerceIn(1, 6).toFloat(); ty[at] = flat.coerceIn(.2f, 1f)
    }

    /** Des ronds dans l'eau : trois ellipses qui s'élargissent au sol autour de ([x], [y]) et s'effacent en pointillés. */
    fun ripple(x: Float, y: Float, ramp: IntArray = PxRamps.ICE, size: Float = 1f, delay: Float = 0f) {
        spawn(RIPPLE, x, y, ramp, size, 0, delay, RIPPLE_END)
    }

    /**
     * Une onde d'oscilloscope de ([x], [y]) à ([toX], [toY]) : une sinusoïde lumineuse qui file d'un point à l'autre,
     * ondule en laissant sa rémanence derrière elle, puis s'éteint ; un éclat au bout.
     */
    fun wave(x: Float, y: Float, toX: Float, toY: Float, ramp: IntArray = PxRamps.TEAL, size: Float = 1f, delay: Float = 0f) {
        val at = spawn(WAVE, x, y, ramp, size, 0, delay, WAVE_END)
        tx[at] = toX; ty[at] = toY
    }

    /**
     * Des os qui s'entrechoquent en ([x], [y]) : deux os filent l'un vers l'autre en tournoyant, se cognent dans un
     * éclat, puis retombent en s'effritant en poussière.
     */
    fun bones(x: Float, y: Float, ramp: IntArray = BONE, size: Float = 1f, delay: Float = 0f) {
        spawn(BONES, x, y, ramp, size, 0, delay, BONES_END)
    }

    /**
     * Des crânes autour de ([x], [y]) : chacun surgit d'un « pouf », claque des dents en montant un peu, puis s'évapore
     * par le bas en volutes. [count] : combien (cinq au plus). Leur os est le plus clair de [ramp], leur contour et leurs
     * orbites ses tons sombres.
     */
    fun skulls(x: Float, y: Float, ramp: IntArray = BONE, size: Float = 1f, count: Int = 3, delay: Float = 0f) {
        val at = spawn(SKULLS, x, y, ramp, size, 0, delay, SKULLS_END)
        tx[at] = count.coerceIn(1, SKULL_MAX).toFloat()
    }

    /** Déplace l'effet de numéro [id] (une tornade, une flaque, une volute) ; rien s'il est fini. */
    fun move(id: Int, x: Float, y: Float) {
        val at = id and 255
        if (at < kind.size && kind[at] != NONE && gen[at] == id ushr 8) { ex[at] = x; ey[at] = y }
    }

    /**
     * Fait s'éteindre l'effet de numéro [id] (une tornade, une flaque) ; rien s'il est fini. Une volute ne lâche plus de
     * bouffée : les dernières finissent de monter.
     */
    fun stop(id: Int) {
        val at = id and 255
        if (at >= kind.size || kind[at] == NONE || gen[at] != id ushr 8) return
        if (kind[at] == WISP) span[at] = min(span[at], max(0f, age[at]) + SMOKE_CLIMB / tall[at])
        else age[at] = max(age[at], span[at] - FADE_OUT)
    }

    /** Change la taille de l'effet de numéro [id] (une tornade qui grossit à chaque coup) ; rien s'il est fini. */
    fun resize(id: Int, sz: Float) {
        if (alive(id)) size[id and 255] = sz
    }

    /** Vrai tant que l'effet de numéro [id] est là (ni fini, ni remplacé par un autre). */
    fun alive(id: Int): Boolean {
        val at = id and 255
        return at < kind.size && kind[at] != NONE && gen[at] == id ushr 8
    }

    private fun handle(at: Int): Int = at or (gen[at] shl 8)

    fun clear() = java.util.Arrays.fill(kind, NONE)

    /** Le nombre de places : les effets se lisent de 0 à [capacity] par [light]. */
    val capacity: Int get() = kind.size

    /**
     * La lumière que jette l'effet de la place [k] tant qu'il brille : x, y, rayon et couleur (0xRRGGBB) dans [out].
     * Rend faux si la place est vide, si l'effet attend son départ ou s'il ne brille plus.
     */
    fun light(k: Int, out: IntArray): Boolean {
        if (kind[k] == NONE || age[k] < 0f) return false
        var t = age[k]
        val flash = when (kind[k]) {
            IMPACT -> IMPACT_FLASH; CRIT -> CRIT_FLASH; BLAST -> BLAST_FLASH; TWINKLE -> TWINKLE_END; SIGIL -> SIGIL_END
            SLASH -> SLASH_FLASH; BOLT -> BOLT_FLASH; NOVA -> NOVA_FLASH; VORTEX, FLAME -> span[k]
            METEOR -> { t -= METEOR_FALL; METEOR_BOOM }
            FIREWORK -> { t -= FIREWORK_RISE; .5f }
            SPIRAL -> SPIRAL_END; WAVE -> WAVE_END
            else -> return false
        }
        if (t < 0f) return false
        val p = t / flash
        if (p >= 1f) return false
        val r = when (kind[k]) {
            IMPACT -> 8f; CRIT -> 11f; BLAST -> 10f; TWINKLE -> 8f; SLASH -> 9f; BOLT -> 12f; NOVA -> 14f; VORTEX, FLAME -> 11f
            METEOR -> 18f; FIREWORK -> 16f; SPIRAL -> 12f; WAVE -> 9f; else -> 14f
        } * size[k]
        val ramp = rampOf[k]!!
        val far = kind[k] == BOLT || kind[k] == WAVE
        out[0] = (if (far) tx[k] else ex[k]).roundToInt(); out[1] = (if (far) ty[k] else ey[k]).roundToInt()
        out[2] = (r * 2.6f * (1f - p * (if (kind[k] == VORTEX || kind[k] == FLAME) 0f else .7f))).toInt()
        out[3] = (if (kind[k] == CRIT) GOLD[4] else ramp[ramp.size - 2]) and 0xFFFFFF
        return true
    }

    fun update(dt: Float) {
        for (i in kind.indices) if (kind[i] != NONE) { age[i] += dt; if (age[i] >= span[i]) kind[i] = NONE }
    }

    /** Vrai s'il reste un effet en cours (ou qui attend son départ). */
    val busy: Boolean get() { for (k in kind) if (k != NONE) return true; return false }

    /**
     * Dessine les effets, décalés de ([dx], [dy]) pixels : pour un jeu qui pose ses effets dans les coordonnées de son
     * monde (une caméra qui suit le héros, un terrain centré sur l'écran).
     */
    fun draw(s: PxScreen, dx: Int = 0, dy: Int = 0) {
        offX = dx.toFloat(); offY = dy.toFloat()
        for (i in kind.indices) {
            if (kind[i] == NONE || age[i] < 0f) continue
            when (kind[i]) {
                IMPACT -> drawImpact(s, i); CRIT -> drawCrit(s, i); BLAST -> drawBlast(s, i)
                PUFF -> drawPuff(s, i); TWINKLE -> drawTwinkle(s, i); SIGIL -> drawSigil(s, i); HEAL -> drawHeal(s, i)
                SLASH -> drawSlash(s, i); BOLT -> drawBolt(s, i); NOVA -> drawNova(s, i); SPLAT -> drawSplatter(s, i)
                VORTEX -> drawVortex(s, i); POISON -> drawPoison(s, i); FLAME -> drawFlame(s, i); METEOR -> drawMeteor(s, i)
                FIREWORK -> drawFirework(s, i); CONFETTI -> drawConfetti(s, i)
                WISP -> drawWisp(s, i); BUBBLES -> drawBubbles(s, i); SPIRAL -> drawSpiral(s, i)
                RIPPLE -> drawRipple(s, i); WAVE -> drawWave(s, i)
                BONES -> drawBones(s, i); SKULLS -> drawSkulls(s, i); COLLECT -> drawCollect(s, i)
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
        tall[at] = 0f; plain[at] = false; tx[at] = 0f; ty[at] = 0f; gen[at] = (gen[at] + 1) and 0xFFFFFF
        return at
    }

    // ── Les effets ────────────────────────────────────────────────────────────────────────────

    private fun drawCollect(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i] ?: return; val sz = size[i]
        val shape = form[i] and 0xFF; val count = form[i] ushr 8
        val x0 = ex[i] + offX; val y0 = ey[i] + offY; val x2 = tx[i] + offX; val y2 = ty[i] + offY
        val n = ramp.size
        for (p in 0 until count) {
            val start = p * COLLECT_GAP + rnd(sd, p) * COLLECT_STAGGER
            val trip = COLLECT_TRIP * (1f + .3f * rnd(sd, p + 20))
            val u = (t - start) / trip
            if (u < 0f) continue
            if (u >= 1f) {
                // Arrivée : un scintillement qui s'éteint, sur le compteur.
                val a = (t - start - trip) / COLLECT_FLASH
                if (a < 1f) charm(s, x2, y2, (1f - a) * 3f * sz + .6f, GLINT, 0f, ramp, if (a > .6f) 2 else if (a > .3f) 1 else 0)
                continue
            }
            // Le point d'appui de sa courbe : là où l'éventail l'envoie, au-dessus du monstre.
            val ang = -PI / 2f + (rnd(sd, p + 40) - .5f) * 2.6f
            val reach = (12f + 12f * rnd(sd, p + 60)) * sz
            val cx = x0 + cos(ang) * reach; val cy = y0 + sin(ang) * reach
            // Vite au départ, un temps suspendu, puis aspirée vers le compteur.
            val b = u * (1.25f - .25f * u) * (.7f + .3f * u)
            for (g in 2 downTo 1) {
                val bb = b - g * .045f
                if (bb <= 0f) continue
                val q = 1f - bb
                val px = (q * q * x0 + 2f * q * bb * cx + bb * bb * x2).roundToInt()
                val py = (q * q * y0 + 2f * q * bb * cy + bb * bb * y2).roundToInt()
                s.px(px, py, ramp[max(0, n - 2 - g)])
            }
            val q = 1f - b
            val px = q * q * x0 + 2f * q * b * cx + b * b * x2
            val py = q * q * y0 + 2f * q * b * cy + b * b * y2
            val grow = if (u < .15f) .55f + 3f * u else 1f - .4f * max(0f, (u - .6f) / .4f)
            charm(s, px, py, 2.4f * sz * grow, shape, spinOf(shape, t * 1.6f, p), ramp)
        }
    }

    private fun drawImpact(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r =8f * sz
        if (t < IMPACT_FLASH) {
            val p = t / IMPACT_FLASH; val q = 1f - p
            val core = r * .5f * sqrt(q)
            val n = rays(sd, 5 + sd % 3, r, 1.1f, .8f, (1.3f * sz + .3f) * q.pow(.6f))
            val head = easeOut(min(1f, p / .3f)) * (1f + .25f * p)
            val tail = max(0f, (p - .2f) / .8f).pow(.8f)
            val ringR = r * (.35f + 1.05f * easeOut(p)); val ringW = 1.4f * sz * q + .4f
            val reach = r * 2.3f
            val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
            for (y in lo(cy - reach)..hiY(s, cy + reach)) {
                val dy = y + .5f - cy; val dy2 = dy * dy; val row = y * sw
                for (x in xa..xb) {
                    val dx = x + .5f - cx
                    val d = sqrt(dx * dx + dy2)
                    var v = if (d < core) (1f - d / core) * 1.7f * q + .3f else 0f
                    val rd = abs(d - ringR)
                    if (rd < ringW) v = max(v, (1f - rd / ringW) * .8f * q * (.6f + .8f * noise(dx * .4f, dy * .4f, sd)))
                    v = max(v, ray(dx, dy, n, head, tail, 1f - .5f * p))
                    put(buf, row + x, x, y, v, ramp, 2)
                }
            }
        }
        sparks(s, cx, cy, t, sd, 6, r * 1.6f, IMPACT_END, dir[i], 140f, ramp, 2)
    }

    private fun drawCrit(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r =11f * sz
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
            val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
            for (y in lo(cy - reach)..hiY(s, cy + reach)) {
                val dy = y + .5f - cy; val dy2 = dy * dy; val ay = abs(dy); val row = y * sw
                for (x in xa..xb) {
                    val dx = x + .5f - cx
                    val ax = abs(dx)
                    val d = sqrt(dx * dx + dy2)
                    // L'or : l'étoile, son cœur, les anneaux.
                    var g = if (d < core) (1f - d / core) * 1.8f else 0f
                    g = max(g, spike(ax, ay, lh, wide)); g = max(g, spike(ay, ax, lv, wide))
                    val u = abs(dx + dy) * .7071f; val w = abs(dx - dy) * .7071f
                    g = max(g, spike(u, w, ld, wide * .6f)); g = max(g, spike(w, u, ld, wide * .6f))
                    val e1 = abs(d - ring1)
                    if (e1 < w1) g = max(g, (1f - e1 / w1) * .9f * q)
                    if (p2 > 0f) { val e2 = abs(d - ring2); if (e2 < w2) g = max(g, (1f - e2 / w2) * .7f * (1f - p2)) }
                    val c = color(x, y, g, GOLD, 1)
                    if (c != 0) buf[row + x] = c
                    else put(buf, row + x, x, y, ray(dx, dy, n, head, tail, 1f - .5f * p), ramp, 2)
                }
            }
        }
        sparks(s, cx, cy, t, sd, 10, r * 1.7f, CRIT_END, dir[i], 140f, ramp, 2)
        sparks(s, cx, cy, t, sd xor 0x5bd1e995, 5, r * 1.3f, CRIT_END * .8f, 0, 100f, GOLD, 2)
    }

    private fun drawBlast(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r =10f * sz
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
            // Le feu ne peut pas dépasser ce que lui donnerait le bruit le plus fort : au-delà, pas de bruit à calculer.
            val bonus = .45f + .35f * q - .55f * p + (if (p < .08f) .8f else 0f)
            val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
            for (y in lo(fy - reach)..hiY(s, cy + reach)) {
                val dy = y + .5f - fy; val dy2 = dy * dy; val row = y * sw
                val ry = y + .5f - cy; val ry2 = ry * ry
                val sdy = y + .5f - sy; val sdy2 = sdy * sdy
                for (x in xa..xb) {
                    val dx = x + .5f - cx
                    val d = sqrt(dx * dx + dy2)
                    // Le feu : chaud au centre, déchiré par le bruit qui monte, puis rongé par les trous qui s'ouvrent.
                    if ((1f - d / fr) * 1.35f + bonus > 0f) {
                        val n = noise(dx * .3f + off, dy * .3f + p * 2.5f, sd) * .65f + noise(dx * .6f + 31f, dy * .6f + p * 4f, sd) * .35f
                        var heat = (1f - d / fr) * 1.35f + (n - .5f) * .9f + .35f * q - .55f * p - max(0f, p - .3f) * 2.2f * (1f - n)
                        if (p < .08f) heat += .8f
                        val c = color(x, y, heat, ramp, 0)
                        if (c != 0) { buf[row + x] = c; continue }
                    }
                    // L'onde de choc, au tout début.
                    if (ps < 1f) {
                        val e = abs(sqrt(dx * dx + ry2) - ringR)
                        if (e < 1.4f) { val cc = color(x, y, (1f - e / 1.4f) * (1f - ps), ramp, 3); if (cc != 0) { buf[row + x] = cc; continue } }
                    }
                    // La fumée, qui monte derrière.
                    if (smoke > 0f) {
                        val sx = x + .5f - cx
                        val ds = sqrt(sx * sx + sdy2)
                        if ((1f - ds / sr) * 1.1f + .45f <= 0f) continue
                        val n2 = noise(sx * .25f + 50f, sdy * .25f + p * 1.5f, sd)
                        put(buf, row + x, x, y, ((1f - ds / sr) * 1.1f + (n2 - .5f) * .9f) * smoke, SMOKE, 0)
                    }
                }
            }
        }
        sparks(s, cx, cy, t, sd, 9, r * 1.5f, BLAST_END, 0, 90f, ramp, 2)
    }

    private fun drawPuff(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r =12f * sz
        val p = min(1f, t / PUFF_END)
        val go = easeOut(p)
        // Les bouffées : chacune part vers le haut ou sur le côté, et gonfle en s'éloignant.
        val n = min(PUFFS, RAYS_MAX)
        for (k in 0 until n) {
            val a = -1.5708f + (rnd(sd, k) - .5f) * 3.4f
            val far = r * (.45f + .6f * rnd(sd, k + 20)) * go
            rc[k] = cx + cos(a) * far; rs[k] = cy + sin(a) * far * .7f - r * .15f * p
            rl[k] = r * (.32f + .22f * rnd(sd, k + 40)) * (.6f + .7f * p)
            // Jusqu'où compte chaque bouffée, au carré (un peu large : le vrai test suit).
            rw[k] = rl[k] * 1.4f * rl[k] * 1.4f * 1.001f + .01f
        }
        val off = (sd and 1023).toFloat()
        val reach = r * 1.9f
        val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
        for (y in lo(cy - reach)..hiY(s, cy + reach * .6f)) {
            val py = y + .5f; val row = y * sw
            for (x in xa..xb) {
                val px = x + .5f
                var f = -1f
                for (k in 0 until n) {
                    val dx = px - rc[k]; val dy = py - rs[k]
                    val q = dx * dx + dy * dy
                    if (q >= rw[k]) continue
                    val d = sqrt(q)
                    if (d < rl[k] * 1.4f) f = max(f, 1f - d / rl[k])
                }
                if (f <= -.4f) continue
                // Même avec le bruit le plus fort, rien ne se verrait.
                if ((f + .35f) * 1.3f - p * 1.05f + .15f <= 0f) continue
                val nz = noise((px - cx) * .35f + off, (py - cy) * .35f - p * 2f, sd)
                // Il s'effiloche : le bruit ronge les bords de plus en plus.
                put(buf, row + x, x, y, (f + (nz - .5f) * .7f) * 1.3f - p * 1.05f + .15f, ramp, 1)
            }
        }
    }

    private fun drawTwinkle(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r =14f * sz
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
        val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
        for (y in lo(cy - reach)..hiY(s, cy + reach)) {
            val py = y + .5f; val row = y * sw
            val ry = py - cy; val ry2 = ry * ry
            for (x in xa..xb) {
                val px = x + .5f
                var v = 0f
                for (k in 0 until n) {
                    val len = rl[k]; if (len <= 0f) continue
                    val ax = abs(px - rc[k]); val ay = abs(py - rs[k])
                    if (ax >= len && ay >= len) continue
                    // Ni la branche couchée ni la branche debout ne passent par ce pixel.
                    val wide = .45f + len * .18f
                    if ((ax >= len || ay >= wide) && (ay >= len || ax >= wide)) continue
                    v = max(v, max(spike(ax, ay, len, wide), spike(ay, ax, len, wide)))
                }
                if (ringK > 0f) {
                    val e = abs(sqrt((px - cx) * (px - cx) + ry2) - ring)
                    if (e < rw) v = max(v, (1f - e / rw) * .8f * ringK)
                }
                put(buf, row + x, x, y, v, ramp, 1)
            }
        }
    }

    private fun drawSigil(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r =22f * sz
        val p = min(1f, t / SIGIL_END)
        // Il se trace, tourne, puis s'efface en laissant un éclair au centre.
        val draw = easeOut(min(1f, p / .25f))
        val fade = 1f - smooth(max(0f, (p - .6f) / .4f))
        val rot = p * 2.4f
        val outer = r * (.6f + .4f * draw); val inner = outer * .7f
        // L'arc déjà tracé : les anneaux se dessinent en tournant, depuis le haut.
        val sweep = draw * TAU
        val reach = r * 1.15f
        val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
        for (y in lo(cy - reach)..hiY(s, cy + reach)) {
            val dy = y + .5f - cy; val dy2 = dy * dy; val row = y * sw
            for (x in xa..xb) {
                val dx = x + .5f - cx
                val d = sqrt(dx * dx + dy2)
                if (d > reach) continue
                // Hors des anneaux et de ce qu'ils enferment, rien : pas d'angle à calculer.
                if (d <= inner - .9f || d >= outer + 1.1f) continue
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
                put(buf, row + x, x, y, v * fade, ramp, 2)
            }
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
            val buf = s.buf; val sw = s.w; val xa = lo(cx - core); val xb = hiX(s, cx + core)
            for (y in lo(cy - core)..hiY(s, cy + core)) {
                val dy = y + .5f - cy; val dy2 = dy * dy; val row = y * sw
                for (x in xa..xb) {
                    val dx = x + .5f - cx
                    put(buf, row + x, x, y, (1f - sqrt(dx * dx + dy2) / core) * 1.6f, ramp, 2)
                }
            }
        }
    }

    private fun drawHeal(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!
        val cx = ex[i] + offX; val feet = ey[i] + offY; val wide = size[i]; val high = tall[i]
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

    private fun drawSlash(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r = 13f * sz
        val face = tx[i]; val turn = dir[i].toFloat()
        if (t < SLASH_FLASH) {
            val p = t / SLASH_FLASH
            // Le croissant : le disque du coup moins un disque un peu plus petit, décalé vers l'arrière. Ses pointes sont
            // à ±ARC de la direction où il bombe ; il se trace de l'une à l'autre, puis s'efface dans le même sens.
            val head = -ARC + 2f * ARC * easeOut(min(1f, p / .35f))
            val tail = -ARC + 2.2f * ARC * max(0f, (p - .3f) / .7f)
            val icx = cx - cos(face) * r * .34f; val icy = cy - sin(face) * r * .34f; val ri = r * .92f
            val off = (sd and 1023).toFloat()
            val reach = r + 1f
            val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
            for (y in lo(cy - reach)..hiY(s, cy + reach)) {
                val py = y + .5f; val dy = py - cy; val dy2 = dy * dy; val iy = py - icy; val iy2 = iy * iy; val row = y * sw
                for (x in xa..xb) {
                    val px = x + .5f
                    val dx = px - cx
                    val dOut = r - sqrt(dx * dx + dy2); if (dOut < 0f) continue
                    val ix = px - icx
                    val dIn = sqrt(ix * ix + iy2) - ri; if (dIn < 0f) continue
                    val del = (((kotlin.math.atan2(dy, dx) - face + PI * 9f) % TAU) - PI) * turn
                    if (del > head || del < tail) continue
                    // Vif sur le bord extérieur et à la pointe qui avance ; rongé par le bruit vers la queue.
                    val edge = dOut / (dOut + dIn + .3f)
                    val nz = noise(px * .3f + off, py * .3f, sd)
                    var v = 1.4f - edge * 1.2f + (nz - .5f) * .55f - p * .5f
                    if (p > .3f) v -= max(0f, tail + .7f - del) * .9f
                    if (head - del < .25f) v += .35f
                    put(buf, row + x, x, y, v, ramp, 0)
                }
            }
        }
        // Des braises arrachées au bord, qui filent vers l'extérieur et retombent.
        for (k in 0 until SLASH_EMBERS) {
            val del = -ARC + 2f * ARC * rnd(sd, k + 200)
            val a = t - (del + ARC) / (2f * ARC) * .35f * SLASH_FLASH
            val life = .25f + .2f * rnd(sd, k + 220)
            if (a <= 0f || a >= life) continue
            val ang = face + del * turn
            val far = r + a * (30f + 30f * rnd(sd, k + 240)) * sz
            val idx = ramp.size - 1 - ((a / life) * 3f).toInt()
            s.px((cx + cos(ang) * far).roundToInt(), (cy + sin(ang) * far + 40f * a * a).roundToInt(), ramp[idx.coerceIn(0, ramp.size - 1)])
        }
    }

    private fun drawBolt(s: PxScreen, i: Int) {
        val t = age[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val x0 = ex[i] + offX; val y0 = ey[i] + offY; val x1 = tx[i] + offX; val y1 = ty[i] + offY
        val p = t / BOLT_FLASH
        // Il change de forme à chaque image (trente fois par seconde) et s'éteint une image sur quatre : il crépite.
        val frame = (t * 30f).toInt()
        if (p < 1f && (frame % 4 != 3 || p < .3f)) {
            val sd = seed[i] + frame * 7919
            jag(sd, x0, y0, x1, y1, BOLT_PTS - 1, .22f)
            // Les branches partent du tronc : leurs départs, gardés avant que le tronc ne soit remplacé.
            val b1x = bx[5]; val b1y = by[5]; val b2x = bx[10]; val b2y = by[10]
            line(s, BOLT_PTS - 1, ramp[n - 1], ramp[n - 2], ramp[n - 4], p < .6f && sz >= 1f, p < .7f)
            val ang = kotlin.math.atan2(y1 - y0, x1 - x0)
            val len = sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0)) * .28f
            jag(sd + 101, b1x, b1y, b1x + cos(ang + .7f) * len, b1y + sin(ang + .7f) * len, 8, .3f)
            line(s, 8, ramp[n - 2], ramp[n - 3], 0, false, true)
            jag(sd + 202, b2x, b2y, b2x + cos(ang - .7f) * len, b2y + sin(ang - .7f) * len, 8, .3f)
            line(s, 8, ramp[n - 2], ramp[n - 3], 0, false, true)
        }
        // Au bout : un éclat, puis des étincelles.
        if (t < .12f) s.disc(x1, y1, (3f * sz * (1f - t / .12f)).coerceAtLeast(1f), ramp[n - 1])
        sparks(s, x1, y1, t, seed[i], 6, 10f * sz, BOLT_END, 0, 120f, ramp, 2)
    }

    /** Trace les [segs] segments de [bx]/[by] : un cœur [core] (ou [dim] s'il pâlit), doublé de [glow] si [halo]. */
    private fun line(s: PxScreen, segs: Int, core: Int, dim: Int, glow: Int, halo: Boolean, bright: Boolean) {
        for (k in 0 until segs) {
            val ax = bx[k].roundToInt(); val ay = by[k].roundToInt(); val zx = bx[k + 1].roundToInt(); val zy = by[k + 1].roundToInt()
            if (halo) { s.line(ax + 1, ay, zx + 1, zy, glow); s.line(ax - 1, ay, zx - 1, zy, glow) }
            s.line(ax, ay, zx, zy, if (bright) core else dim)
        }
    }

    /** Un trait brisé de ([ax], [ay]) à ([zx], [zy]) en [segs] segments (une puissance de deux), rangé dans [bx]/[by]. */
    private fun jag(sd: Int, ax: Float, ay: Float, zx: Float, zy: Float, segs: Int, rough: Float) {
        bx[0] = ax; by[0] = ay; bx[segs] = zx; by[segs] = zy
        val len = max(.01f, sqrt((zx - ax) * (zx - ax) + (zy - ay) * (zy - ay)))
        val nx = -(zy - ay) / len; val ny = (zx - ax) / len
        var step = segs; var amp = len * rough
        while (step > 1) {
            var k = 0
            while (k < segs) {
                val m = k + step / 2
                val off = (rnd(sd, m + step * 31) - .5f) * 2f * amp
                bx[m] = (bx[k] + bx[k + step]) / 2f + nx * off
                by[m] = (by[k] + by[k + step]) / 2f + ny * off
                k += step
            }
            step /= 2; amp *= .55f
        }
    }

    private fun drawNova(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r = 12f * sz
        if (t < NOVA_FLASH) {
            val p = t / NOVA_FLASH; val q = 1f - p
            // Un cœur blanc déchiqueté, et de longues griffes qui jaillissent puis se détachent.
            val core = r * .65f * (.55f + .45f * easeOut(min(1f, p / .3f))) * (1f - .5f * p)
            val m = rays(sd, 9, r, 1.2f, 1.1f, (2.2f * sz + .4f) * q.pow(.5f))
            val head = easeOut(min(1f, p / .25f)) * (1f + .4f * p)
            val tail = max(0f, (p - .3f) / .7f)
            val off = (sd and 1023).toFloat()
            val reach = r * 2.6f
            val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
            for (y in lo(cy - reach)..hiY(s, cy + reach)) {
                val dy = y + .5f - cy; val dy2 = dy * dy; val row = y * sw
                for (x in xa..xb) {
                    val dx = x + .5f - cx
                    val d = sqrt(dx * dx + dy2)
                    var v = 0f
                    if (d < core * 1.5f) v = ((1f - d / core) * 1.7f + (noise(dx * .35f + off, dy * .35f, sd) - .5f) * 1.1f) * q + .2f * q
                    v = max(v, ray(dx, dy, m, head, tail, 1.3f * q + .2f))
                    put(buf, row + x, x, y, v, ramp, 1)
                }
            }
        }
        // Puis il reste un petit tourbillon, deux arcs qui tournent en sens contraires et raccourcissent.
        val after = t - NOVA_FLASH * .6f
        if (after > 0f) {
            val k = after / (span[i] - NOVA_FLASH * .6f)
            for (arc in 0 until 2) {
                val spin = (if (arc == 0) 7f else -5f) * t
                val rad = r * .28f + 1f + arc * 1.5f
                val steps = (rad * 7f).toInt().coerceAtLeast(10)
                for (j in 0 until steps) {
                    val a = j * TAU / steps
                    val rel = ((a - spin) % TAU + TAU) % TAU
                    if (rel > TAU * (.66f - .3f * k)) continue
                    val c = n - 2 - (if (rel > TAU * .4f) 1 else 0) - (if (k > .6f) 1 else 0)
                    s.px((cx + cos(a) * rad).roundToInt(), (cy + sin(a) * rad).roundToInt(), ramp[c.coerceIn(0, n - 1)])
                }
            }
            if (k < .5f) s.px(cx.roundToInt(), cy.roundToInt(), ramp[n - 1])
        }
        sparks(s, cx, cy, t, sd, 10, r * 1.8f, NOVA_FLASH * 1.6f, 0, 40f, ramp, 2)
    }

    private fun drawSplatter(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r = 10f * sz
        if (t < SPLAT_FLASH) {
            val p = t / SPLAT_FLASH; val q = 1f - p
            // Une croix blanche un peu penchée, qui rentre vite.
            val tilt = .785f + (rnd(sd, 3) - .5f) * .6f
            val ca = cos(tilt); val sa = sin(tilt)
            val cross = r * 1.9f * (1f - smooth(max(0f, (p - .15f) / .6f)))
            val crossW = 1.8f * sz * q + .3f
            // La couronne : déchiquetée selon la direction, elle s'élargit, se creuse par le centre et sèche.
            val grow = .6f + .5f * easeOut(min(1f, p / .3f))
            val hole = r * .9f * max(0f, (p - .25f) / .75f)
            val off = (sd and 1023).toFloat()
            val reach = r * 2.1f
            val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
            for (y in lo(cy - reach)..hiY(s, cy + reach)) {
                val dy = y + .5f - cy; val dy2 = dy * dy; val row = y * sw
                for (x in xa..xb) {
                    val dx = x + .5f - cx
                    val d = sqrt(dx * dx + dy2)
                    var v = 0f
                    if (d > hole && d < r * 1.4f) {
                        val jag = noise(dx / (d + .01f) * 2.2f + off, dy / (d + .01f) * 2.2f + off, sd)
                        val edge = r * grow * (.55f + .75f * jag * jag)
                        if (d < edge) {
                            v = (1f - d / edge) * .9f + .35f + (noise(dx * .4f + off, dy * .4f, sd) - .5f) * .6f - p * .7f
                            if (p < .12f) v += .6f
                        }
                    }
                    val u = abs(dx * ca + dy * sa); val w = abs(dy * ca - dx * sa)
                    v = max(v, max(spike(u, w, cross, crossW), spike(w, u, cross, crossW)))
                    put(buf, row + x, x, y, v, ramp, 0)
                }
            }
        }
        sparks(s, cx, cy, t, sd, 8, r * 1.5f, SPLAT_END, 0, 170f, ramp, 1)
    }

    private fun drawVortex(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r = 14f * sz
        val env = min(1f, t / .2f) * min(1f, (span[i] - t) / FADE_OUT)
        // Des filets empilés en ellipses (vus de trois quarts), chacun tournant à sa vitesse : clairs à leur tête,
        // plus sombres derrière la tornade.
        for (k in 0 until VORTEX_RINGS) {
            val rad = r * (.3f + .17f * k) * (.85f + .15f * env)
            val lift = k * 2.2f * sz
            val spin = t * (7f - k * .8f) + rnd(sd, k) * TAU
            val arcLen = TAU * (.55f + .15f * sin(t * 3f + k))
            val steps = (rad * 6f).toInt().coerceAtLeast(12)
            for (j in 0 until steps) {
                val a = j * TAU / steps
                val rel = ((spin - a) % TAU + TAU) % TAU
                if (rel > arcLen) continue
                val v = (.35f + .9f * (1f - rel / arcLen)) * env * (if (sin(a) > 0f) 1f else .6f)
                val x = (cx + cos(a) * rad).roundToInt(); val y = (cy - lift + sin(a) * rad * .45f).roundToInt()
                tone(s, x, y, v, ramp, 1)
            }
        }
        // Des débris emportés, qui montent en tournant.
        if (env > .2f) for (k in 0 until 6) {
            val u = (t * .9f + rnd(sd, k + 50)) % 1f
            val a = t * 5f + rnd(sd, k + 60) * TAU
            val rad = r * (.9f + .3f * u)
            s.px((cx + cos(a) * rad).roundToInt(), (cy - u * r * 1.1f + sin(a) * rad * .45f).roundToInt(), ramp[if (u < .5f) n - 2 else n - 3])
        }
    }

    private fun drawFlame(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY
        val env = min(1f, t / .2f) * min(1f, (span[i] - t) / FADE_OUT)
        val half = 9f * sz * (.6f + .4f * env); val tall = 30f * sz * (.5f + .5f * env)
        val off = (sd and 1023).toFloat()
        // Les flammes : un bruit qui file vers le haut, rongé d'autant plus qu'on monte ; la silhouette se resserre en
        // pointe et ondule de plus en plus vers le haut. Le cœur (clair) est en bas au milieu, les pointes sombres.
        val buf = s.buf; val sw = s.w
        for (y in lo(cy - tall * 1.15f)..hiY(s, cy + 1f)) {
            val h = (cy - (y + .5f)) / tall
            if (h < -.04f) continue
            val hh = max(0f, h)
            val sway = sin(hh * 5f - t * 7f + off) * 2.2f * sz * hh
            val w = half * (1f - hh * .75f).coerceAtLeast(.15f)
            val row = y * sw
            for (x in lo(cx - half - 3f * sz)..hiX(s, cx + half + 3f * sz)) {
                val dx = x + .5f - cx - sway
                val side = 1f - kotlin.math.abs(dx) / w
                if (side <= -.3f) continue
                val nz = noise(dx * .28f + off, (y + t * 55f) * .2f, sd) * .65f + noise(dx * .6f, (y + t * 90f) * .45f, sd + 3) * .35f
                val v = (side * 1.2f + .35f - hh * 1.15f + (nz - .5f) * (.6f + 1.3f * hh)) * env
                put(buf, row + x, x, y, v, ramp, 0)
            }
        }
        // Des braises qui s'envolent en se balançant et clignotent avant de s'éteindre.
        if (env > .2f) for (k in 0 until FLAME_EMBERS) {
            val period = .7f + .5f * rnd(sd, k + 10)
            val u = ((t + rnd(sd, k + 20) * period) % period) / period
            if (u > .8f && ((t * 20f).toInt() + k) % 2 == 0) continue
            val ex0 = cx + (rnd(sd, k + 30) - .5f) * half * 1.4f + sin(t * 4f + k) * 2f * sz
            s.px(ex0.roundToInt(), (cy - tall * (.4f + 1.1f * u)).roundToInt(), ramp[if (u < .4f) n - 1 else n - 2])
        }
    }

    private fun drawPoison(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY; val r = 14f * sz
        val env = min(1f, t / .25f) * min(1f, (span[i] - t) / FADE_OUT)
        val off = (sd and 1023).toFloat()
        // Le nuage : un brouillard qui roule lentement au-dessus de la flaque, tramé pour qu'on voie au travers.
        val ny = cy - r * .3f
        val reach = r * 1.3f
        val buf = s.buf; val sw = s.w; val xa = lo(cx - reach); val xb = hiX(s, cx + reach)
        for (y in lo(ny - reach * .8f)..hiY(s, ny + reach * .6f)) {
            val dy = (y + .5f - ny) / .6f; val dy2 = dy * dy; val row = y * sw
            for (x in xa..xb) {
                val dx = x + .5f - cx
                val e = sqrt(dx * dx + dy2)
                if (e > reach) continue
                val nz = noise(dx * .18f + off + t * .6f, dy * .25f - t * .4f, sd) * .7f + noise(dx * .4f, dy * .4f + t, sd) * .3f
                put(buf, row + x, x, y, ((1f - e / reach) * 1.1f + (nz - .5f) * 1.2f) * env * .75f, ramp, 0)
            }
        }
        // Au sol : une ellipse en pointillés qui tourne.
        if (env > .3f) {
            val steps = (r * 5f).toInt()
            val turn = (t * 12f).toInt()
            for (j in 0 until steps) {
                if ((j + turn) % 3 == 0) continue
                val a = j * TAU / steps
                s.px((cx + cos(a) * r).roundToInt(), (cy + sin(a) * r * .32f).roundToInt(), ramp[n - 3])
            }
        }
        // Des bulles qui montent, grossissent et éclatent.
        if (env > .3f) for (k in 0 until POISON_BUBBLES) {
            val period = .9f + .5f * rnd(sd, k + 10)
            val u = ((t + rnd(sd, k + 20) * period) % period) / period
            val bx0 = cx + (rnd(sd, k + 30) - .5f) * r * 1.4f + sin(t * 3f + k) * 1.5f
            val by0 = cy - u * r * .9f
            val rad = .8f + u * 1.8f * sz
            if (u < .85f) s.ring(bx0, by0, rad, ramp[n - 2])
            else {
                val k2 = ((u - .85f) / .15f * 3f + rad).roundToInt()
                val px = bx0.roundToInt(); val py = by0.roundToInt(); val c = ramp[n - 1]
                s.px(px - k2, py, c); s.px(px + k2, py, c); s.px(px, py - k2, c); s.px(px, py + k2, c)
            }
        }
    }

    private fun drawMeteor(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]
        val gx = ex[i] + offX; val gy = ey[i] + offY
        val sx = gx + 46f * sz; val sy = gy - 80f * sz
        if (t < METEOR_FALL) {
            // Elle tombe de plus en plus vite, sa traînée de feu derrière elle, de plus en plus fine et sombre.
            val k = (t / METEOR_FALL).let { it * it }
            val hx = sx + (gx - sx) * k; val hy = sy + (gy - sy) * k
            val back = sqrt((sx - gx) * (sx - gx) + (sy - gy) * (sy - gy))
            val ux = (sx - gx) / back; val uy = (sy - gy) / back
            val trail = min(back * k, 26f * sz)
            var j = trail
            while (j >= 0f) {
                val f = j / max(1f, trail)
                val wob = (noise(j * .3f, t * 8f, sd) - .5f) * 2f
                stamp(s, hx + ux * j + uy * wob, hy + uy * j - ux * wob, 2.6f * sz * (1f - f) + .3f, 1.4f - f * 1.3f, ramp)
                j -= 1f
            }
            s.disc(hx, hy, 2.2f * sz, SMOKE[0]); s.px((hx - sz).roundToInt(), (hy - sz).roundToInt(), SMOKE[2])
            return
        }
        val tt = t - METEOR_FALL
        val p = min(1f, tt / METEOR_BOOM)
        if (p < 1f) {
            // L'impact : une onde aplatie au sol, un dôme de feu qui retombe, de la poussière.
            val rx = 18f * sz * (.3f + .9f * easeOut(p)); val ringW = 1.3f * (1f - p) + .4f
            val dome = 9f * sz * (.5f + .6f * easeOut(min(1f, p / .4f))) * (1f - .5f * p)
            val dy0 = gy - dome * .4f
            val off = (sd and 1023).toFloat()
            val reach = rx + 3f
            val buf = s.buf; val sw = s.w; val xa = lo(gx - reach); val xb = hiX(s, gx + reach)
            for (y in lo(gy - reach)..hiY(s, gy + reach * .5f)) {
                val ey0 = (y + .5f - gy) / .42f; val ey2 = ey0 * ey0; val row = y * sw
                val ddy = y + .5f - dy0; val ddy2 = ddy * ddy
                for (x in xa..xb) {
                    val dx = x + .5f - gx
                    val e = abs(sqrt(dx * dx + ey2) - rx)
                    var v = if (e < ringW) (1f - e / ringW) * 1.1f * (1f - p) else 0f
                    val dd = sqrt(dx * dx + ddy2)
                    if (dd < dome * 1.3f) v = max(v, (1f - dd / dome) * 1.4f + (noise(dx * .35f + off, (y - dy0) * .35f - p * 3f, sd) - .5f) * .9f - p * .9f + .3f)
                    val c = color(x, y, v, ramp, 0)
                    if (c != 0) { buf[row + x] = c; continue }
                    if (p > .2f) {
                        val dust = (1f - abs(dx) / (rx * 1.1f)) * (1f - abs(ey0) / (rx * .9f)) * 1.3f + (noise(dx * .25f + 40f, ey0 * .25f - p, sd) - .5f) * .8f
                        put(buf, row + x, x, y, dust * min(1f, (p - .2f) * 4f) * (1f - p), SMOKE, 0)
                    }
                }
            }
        }
        // Des éclats de pierre et des braises projetés vers le haut, qui retombent.
        sparks(s, gx, gy, tt, sd, 8, 20f * sz, .7f, UP, 260f, SMOKE, 0)
        sparks(s, gx, gy, tt, sd xor 0x5bd1e995, 7, 16f * sz, .45f, UP, 200f, ramp, 2)
    }

    private fun drawFirework(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY
        if (t < FIREWORK_RISE) {
            // La fusée monte en ralentissant, et sème des étincelles qui tombent derrière elle.
            val u = t / FIREWORK_RISE
            val climb = 50f * sz
            val hy = cy + climb * (1f - easeOut(u))
            val wob = sin(t * 40f + sd) * .6f
            for (j in 0 until 6) s.px((cx + wob * (j and 1)).roundToInt(), (hy + j).roundToInt(), ramp[(n - 1 - j).coerceAtLeast(0)])
            for (k in 0 until 5) {
                val a = (u * 5f + rnd(sd, k + 300)) % 1f
                s.px((cx + (rnd(sd, k + 310) - .5f) * 4f).roundToInt(), (cy + climb * (1f - easeOut(max(0f, u - a * .3f))) + a * 10f).roundToInt(), ramp[n - 3])
            }
            return
        }
        val tt = t - FIREWORK_RISE
        if (tt < .08f) s.disc(cx, cy, 3.5f * sz * (1f - tt / .08f) + .5f, ramp[n - 1])
        // La gerbe : des étincelles en rond, freinées par l'air, qui retombent ; elles laissent une trace, pâlissent,
        // crépitent sur la fin.
        val reach = 22f * sz
        for (k in 0 until FIREWORK_SPARKS) {
            val life = .9f + .4f * rnd(sd, k + 320)
            if (tt >= life) continue
            val a = k * TAU / FIREWORK_SPARKS + (rnd(sd, k + 330) - .5f) * .25f
            val v0 = reach * DRAG * (.75f + .45f * rnd(sd, k + 340))
            val c = cos(a); val sn = sin(a)
            val t0 = max(0f, tt - .06f)
            val d1 = v0 * (1f - exp(-DRAG * tt)) / DRAG; val d0 = v0 * (1f - exp(-DRAG * t0)) / DRAG
            val g = 40f * sz
            val hx = (cx + c * d1).roundToInt(); val hy = (cy + sn * d1 + .5f * g * tt * tt).roundToInt()
            val f = tt / life
            if (f > .75f && ((tt * 30f).toInt() + k) % 2 == 0) continue
            val head = if (f < .15f) n - 1 else if (f < .5f) n - 2 else n - 3
            s.line((cx + c * d0).roundToInt(), (cy + sn * d0 + .5f * g * t0 * t0).roundToInt(), hx, hy, ramp[max(1, head - 2)])
            s.px(hx, hy, ramp[if (f > .75f) n - 1 else head])
        }
    }

    private fun drawConfetti(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val sz = size[i]
        val cx = ex[i] + offX; val cy = ey[i] + offY
        val fade = span[i] - t
        for (k in 0 until CONFETTI_BITS) {
            // Lancé en éventail vers le haut, freiné par l'air, puis il retombe lentement en se balançant.
            val a = -PI / 2f + (rnd(sd, k + 400) - .5f) * 2.6f
            val v0 = (60f + 70f * rnd(sd, k + 410)) * sz
            val up = v0 * (1f - exp(-3f * t)) / 3f
            val fall = 22f * sz * t * t
            val sway = sin(t * (5f + 3f * rnd(sd, k + 420)) + k) * 3f * sz
            val x = (cx + cos(a) * up + sway).roundToInt(); val y = (cy + sin(a) * up + fall).roundToInt()
            if (fade < .4f && (k + (t * 20f).toInt()) % 3 == 0) continue
            // Il tournoie : vu de face, de biais ou par la tranche.
            val c = RAINBOW[k % RAINBOW.size]
            when (((t * (6f + 4f * rnd(sd, k + 430))).toInt() + k) % 3) {
                0 -> { s.px(x, y, c); s.px(x + 1, y, c) }
                1 -> { s.px(x, y, c); s.px(x, y + 1, c) }
                else -> s.px(x, y, c)
            }
        }
    }

    private fun drawWisp(s: PxScreen, i: Int) {
        val k = tall[i]
        smoke(s, ex[i] + offX, ey[i] + offY, age[i], seed[i], rampOf[i]!!, size[i], k, 0f, span[i] - SMOKE_CLIMB / k)
    }

    private fun drawBubbles(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY
        val shape = tx[i].toInt(); val count = ty[i].toInt()
        for (k in 0 until count) {
            // Chacune part à son heure, monte de plus en plus vite en se balançant, et grossit un peu.
            val start = rnd(sd, k + 500) * .3f
            val life = .55f + .55f * rnd(sd, k + 510)
            val u = (t - start) / life
            if (u < 0f || u >= 1f + POP) continue
            val v = min(u, 1f)
            val x = cx + (rnd(sd, k + 520) - .5f) * 22f * sz + sin(v * (5f + 3f * rnd(sd, k + 550)) + k) * 2.2f * sz
            val y = cy + (rnd(sd, k + 530) - .5f) * 6f * sz - (18f + 26f * rnd(sd, k + 540)) * sz * v * (.4f + .6f * v)
            val r = (1f + 2.6f * rnd(sd, k + 560)) * sz * (.6f + .4f * v)
            if (u >= 1f) { pop(s, x, y, r + 1f + (u - 1f) / POP * 2f, ramp[n - 1]); continue }
            // Un mélange tire chaque forme au hasard (une ou deux bulles seulement : jamais toujours le rond).
            val form = if (shape == MIXED) (rnd(sd, k + 590) * 5f).toInt().coerceAtMost(4) else shape
            val spin = (rnd(sd, k + 570) - .5f) * 6f
            // Une bulle a le liseré clair ; un cœur, le liseré sombre autour de son plein.
            val rim = if (form == HEART) ramp[max(0, n - 4)] else ramp[if (v > .7f) n - 3 else n - 2]
            bubble(s, x, y, r, form, rnd(sd, k + 580) * TAU + t * spin, rim, ramp[n - 3], ramp[n - 1])
        }
    }

    private fun drawSpiral(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY
        val arms = tx[i].toInt(); val flat = ty[i]; val turn = dir[i].toFloat()
        val p = min(1f, t / SPIRAL_TIME)
        val open = easeOut(min(1f, p / .4f))
        val close = smooth(max(0f, (p - .6f) / .4f))
        val reach = 16f * sz * (.35f + .65f * open)
        val spin = turn * (t * 4f + p * p * 4f)
        val steps = max(10, (reach * 1.5f).toInt())
        // Les bras se déroulent jusqu'à [tip] de leur longueur, puis rentrent par leur pointe.
        val tip = open * (1f - close)
        val ix = cx.roundToInt(); val iy = cy.roundToInt()
        for (a in 0 until arms) {
            val base = spin + a * TAU / arms
            var x0 = ix; var y0 = iy
            for (j in 1..steps) {
                val u = j.toFloat() / steps
                if (u > tip) break
                // Le bras ondule : une vague qui file vers sa pointe, plus ample au loin.
                val ang = base + turn * u * SPIRAL_TURN
                val rad = u * reach + sin(u * 17f - t * 15f) * 1.4f * sz * u
                val x1 = (cx + cos(ang) * rad).roundToInt(); val y1 = (cy + sin(ang) * rad * flat).roundToInt()
                // Une vague de clarté le parcourt aussi ; il est plus vif près du centre.
                val v = (1.25f - .55f * u) * (.75f + .3f * sin(u * 11f - t * 13f)) * (1f - .4f * close)
                s.line(x0, y0, x1, y1, ramp[(v * (n - 1)).toInt().coerceIn(1, n - 1)])
                x0 = x1; y0 = y1
            }
            if (tip > .05f) s.px(x0, y0, ramp[n - 1])
        }
        // Le cœur, qui bat pendant qu'elle tourne, puis l'éclat quand elle se referme, et des lueurs qui s'échappent.
        if (close < 1f) {
            s.px(ix, iy, ramp[n - 1])
            if ((t * 10f).toInt() and 1 == 0) { s.px(ix - 1, iy, ramp[n - 2]); s.px(ix + 1, iy, ramp[n - 2]) }
        }
        val flash = (p - .82f) / .18f
        if (flash > 0f && flash < 1f) s.disc(cx, cy, 1f + 4f * sz * sin(flash * PI), ramp[n - 1])
        val after = t - SPIRAL_TIME * .9f
        if (after > 0f) sparks(s, cx, cy, after, sd, 8, reach * .9f, SPIRAL_END - SPIRAL_TIME * .9f, 0, 30f, ramp, 2)
    }

    private fun drawRipple(s: PxScreen, i: Int) {
        val t = age[i]; val ramp = rampOf[i]!!; val sz = size[i]
        for (k in 0 until 3) rippleAt(s, ex[i] + offX, ey[i] + offY, (t - k * RIPPLE_GAP) / RIPPLE_LIFE, ramp, sz * (1f - k * .18f))
    }

    private fun drawBones(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY
        val len = 8f * sz
        for (b in 0 until 2) {
            val side = if (b == 0) -1f else 1f
            val spin = side * (9f + 4f * rnd(sd, b + 600))
            val x: Float; val y: Float; var crumble = 0f
            if (t < BONES_CLASH) {
                // Ils filent l'un vers l'autre en tournoyant, de part et d'autre du point.
                val u = easeOut(t / BONES_CLASH)
                x = cx + side * (16f * sz * (1f - u) + 2f * sz); y = cy - 3f * sz * (1f - u) * (1f - u)
            } else {
                // Ils rebondissent, retombent, et s'effritent.
                val d = t - BONES_CLASH
                x = cx + side * (2f * sz + 9f * sz * d); y = cy - 7f * sz * d + 70f * sz * d * d
                crumble = ((d - .12f) / (BONES_END - BONES_CLASH - .3f)).coerceIn(0f, 1f)
            }
            val ang = spin * t + b * 1.3f
            bone(s, x, y, len, ang, ramp, crumble, sd + b * 97)
            // La poussière qui s'en échappe en tombant.
            if (crumble > 0f) for (k in 0 until 6) {
                val start = rnd(sd, 640 + b * 10 + k) * .5f
                val v = crumble - start
                if (v <= 0f || v >= .6f) continue
                val dx = (rnd(sd, 660 + b * 10 + k) - .5f) * len * 1.4f
                s.px((x + dx).roundToInt(), (y + v * 10f * sz).roundToInt(), ramp[if (v < .3f) n - 3 else n - 4])
            }
        }
        // Le choc : un éclat blanc et des étincelles couleur d'os.
        val c = t - BONES_CLASH
        if (c >= 0f && c < .1f) s.disc(cx, cy, (3.5f - c * 20f) * sz, ramp[n - 1])
        if (c >= 0f) sparks(s, cx, cy, c, sd, 7, 9f * sz, .35f, 0, 40f, ramp, 2)
    }

    /** Un os de longueur [len], penché de [ang] : une tige claire, deux nœuds à chaque bout ; [crumble] l'efface pixel par pixel. */
    private fun bone(s: PxScreen, x: Float, y: Float, len: Float, ang: Float, ramp: IntArray, crumble: Float, sd: Int) {
        val n = ramp.size
        val ux = cos(ang); val uy = sin(ang)
        val steps = max(3, len.roundToInt())
        for (j in 0..steps) {
            val u = j.toFloat() / steps - .5f
            val px = x + ux * u * len; val py = y + uy * u * len
            val end = j == 0 || j == steps
            if (crumble > 0f && rnd(sd, j + 700) < crumble * 1.2f) continue
            val ix = px.roundToInt(); val iy = py.roundToInt()
            s.px(ix, iy + 1, ramp[1])
            s.px(ix, iy, ramp[if (end) n - 1 else n - 2])
            if (end) {
                // Les deux nœuds, de part et d'autre de la tige.
                val nx = (-uy * 1.2f).roundToInt(); val ny = (ux * 1.2f).roundToInt()
                s.px(ix + nx, iy + ny, ramp[n - 1]); s.px(ix - nx, iy - ny, ramp[n - 1])
                s.px(ix + nx, iy + ny + 1, ramp[1]); s.px(ix - nx, iy - ny + 1, ramp[1])
            }
        }
    }

    private fun drawSkulls(s: PxScreen, i: Int) {
        val t = age[i]; val sd = seed[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val cx = ex[i] + offX; val cy = ey[i] + offY
        val count = tx[i].toInt()
        val k2 = if (sz >= 1.6f) 2 else 1
        for (k in 0 until count) {
            val start = k * SKULL_GAP
            val u = (t - start) / SKULL_LIFE
            if (u < 0f || u >= 1f) continue
            val bx = cx + (rnd(sd, k + 800) - .5f) * 20f * sz + sin(u * 9f + k) * 1.5f * sz
            val by = cy + (rnd(sd, k + 810) - .5f) * 10f * sz - 9f * sz * u
            // Le « pouf » d'où il surgit : un anneau en pointillés qui s'ouvre, et quelques miettes.
            if (u < .22f) {
                val q = u / .22f
                s.ring(bx, by, (2f + 6f * q) * sz, ramp[n - 2], dotted = true)
                if (q < .5f) s.disc(bx, by, (3f - 4f * q) * sz, ramp[n - 1])
            }
            if (u < .1f) continue
            // Il s'évapore par le bas : chaque rangée disparaît à son tour, et monte en volutes.
            val gone = ((u - .62f) / .38f).coerceIn(0f, 1f)
            val chatter = ((t * 12f).toInt() + k) and 1
            skull(s, bx.roundToInt(), by.roundToInt(), k2, ramp, chatter, gone, sd + k * 31)
            if (gone > 0f) for (w in 0 until 4) {
                val v = gone - w * .12f
                if (v <= 0f) continue
                val wx = bx + (rnd(sd, 840 + k * 8 + w) - .5f) * 6f * k2 + sin(v * 8f + w) * 1.5f
                s.px(wx.roundToInt(), (by - v * 10f * sz).roundToInt(), ramp[if (v < .4f) n - 2 else n - 3])
            }
        }
    }

    /**
     * Un crâne de [SKULL_W] sur [SKULL_H] pixels (fois [k]), centré en ([x], [y]) : contour sombre, os clair, orbites
     * et nez creux ; [jaw] baisse la mâchoire d'un pixel ; [gone] l'efface par le bas.
     */
    private fun skull(s: PxScreen, x: Int, y: Int, k: Int, ramp: IntArray, jaw: Int, gone: Float, sd: Int) {
        val n = ramp.size
        val x0 = x - SKULL_W * k / 2; val y0 = y - SKULL_H * k / 2
        val cut = SKULL_H - (gone * (SKULL_H + 1)).toInt()
        for (pass in 0..1) for (r in 0 until SKULL_H) {
            if (r >= cut) continue
            val row = SKULL[r]
            val dy = if (r >= SKULL_H - 2) jaw else 0
            for (c in 0 until SKULL_W) {
                val ch = row[c]
                if (ch == '.') continue
                // La rangée qui s'évapore en ce moment ne garde que la moitié de ses pixels.
                if (r == cut - 1 && gone > 0f && rnd(sd, r * 8 + c) < .5f) continue
                val px = x0 + c * k; val py = y0 + (r + dy) * k
                if (pass == 0) {
                    // Le contour, tout autour.
                    for (oy in -1..1) for (ox in -1..1) if (ox != 0 || oy != 0) s.rect(px + ox * k, py + oy * k, k, k, ramp[0])
                } else {
                    val col = when (ch) { 'o' -> ramp[1]; 's' -> ramp[n - 3]; else -> ramp[n - 1] }
                    s.rect(px, py, k, k, col)
                }
            }
        }
    }

    private fun drawWave(s: PxScreen, i: Int) {
        val t = age[i]; val ramp = rampOf[i]!!; val sz = size[i]; val n = ramp.size
        val ax = ex[i] + offX; val ay = ey[i] + offY; val zx = tx[i] + offX; val zy = ty[i] + offY
        val len = sqrt((zx - ax) * (zx - ax) + (zy - ay) * (zy - ay))
        if (len < 2f) return
        val ux = (zx - ax) / len; val uy = (zy - ay) / len
        val fade = 1f - smooth(max(0f, (t - WAVE_HOLD) / (WAVE_END - WAVE_HOLD)))
        val amp = 4.5f * sz * (.6f + .4f * fade)
        // La rémanence : la même onde un peu plus tôt, plus sombre, derrière la trace vive et son halo.
        for (g in WAVE_TRAIL downTo 0) {
            val tt = t - g * .035f
            if (tt <= 0f) continue
            val front = min(1f, tt / WAVE_RUN) * len
            if (g == 0 && fade > .3f) {
                waveLine(s, ax, ay, ux, uy, len, front, amp, tt, ramp[max(0, n - 4)], -1)
                waveLine(s, ax, ay, ux, uy, len, front, amp, tt, ramp[max(0, n - 4)], 1)
            }
            waveLine(s, ax, ay, ux, uy, len, front, amp, tt, if (g == 0) ramp[if (fade > .5f) n - 1 else n - 2] else ramp[max(0, n - 2 - g)], 0)
        }
        // Au bout, quand l'onde arrive : un éclat.
        val hit = t - WAVE_RUN
        if (hit > 0f && hit < .12f) s.disc(zx, zy, 1f + 2.5f * sz * (1f - hit / .12f), ramp[n - 1])
    }

    /** L'onde de [drawWave] jusqu'à [front] pixels de son départ, décalée de [dy] pixels (son halo). */
    private fun waveLine(s: PxScreen, ax: Float, ay: Float, ux: Float, uy: Float, len: Float, front: Float, amp: Float, t: Float,
                         c: Int, dy: Int) {
        var x0 = 0; var y0 = 0; var first = true
        var d = 0f
        while (d <= front) {
            // Ses deux bouts restent posés sur la ligne : elle ondule entre eux.
            val env = min(1f, d / 6f) * min(1f, (len - d) / 6f)
            val off = sin(d / WAVE_LEN * TAU - t * 34f) * amp * env
            val x = (ax + ux * d - uy * off).roundToInt(); val y = (ay + uy * d + ux * off).roundToInt() + dy
            if (!first) s.line(x0, y0, x, y, c)
            x0 = x; y0 = y; first = false
            d += 1.5f
        }
    }

    /** Un petit disque d'intensité [v], qui pâlit vers son bord : un morceau de traînée. */
    private fun stamp(s: PxScreen, x: Float, y: Float, rad: Float, v: Float, ramp: IntArray) {
        val ir = ceil(rad).toInt()
        val ix = x.roundToInt(); val iy = y.roundToInt()
        val buf = s.buf; val sw = s.w
        for (dy in max(-ir, -iy)..min(ir, s.h - 1 - iy)) {
            val row = (iy + dy) * sw
            for (dx in max(-ir, -ix)..min(ir, sw - 1 - ix)) {
                val d = sqrt((dx * dx + dy * dy).toFloat())
                if (d <= rad) put(buf, row + ix + dx, ix + dx, iy + dy, v - d / max(rad, .5f) * .45f, ramp, 0)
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
        // Hors de la branche à sa base, elle ne passe pas par là : pas de puissance à calculer.
        if (along >= len || across >= wide) return 0f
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
            val ang = when (bias) {
                0 -> r1 * TAU
                UP -> -PI / 2f + (r1 - .5f) * 2.2f
                else -> (if (bias > 0) 0f else PI) - .35f * bias + (r1 - .5f) * 2.4f
            }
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

    companion object {
        // ── Les tons ──────────────────────────────────────────────────────────────────────────

        /** Pose en ([x], [y]) le ton de [ramp] (à partir du rang [from]) que donne l'intensité [v] ; rien sous le premier. */
        private fun tone(s: PxScreen, x: Int, y: Int, v: Float, ramp: IntArray, from: Int) {
            val c = color(x, y, v, ramp, from)
            if (c != 0) s.px(x, y, c)
        }

        /** Comme [tone], pour un pixel ([x], [y]) déjà dans l'écran, au rang [at] de son tableau [buf]. */
        private fun put(buf: IntArray, at: Int, x: Int, y: Int, v: Float, ramp: IntArray, from: Int) {
            val c = color(x, y, v, ramp, from)
            if (c != 0) buf[at] = c
        }

        private fun color(x: Int, y: Int, v: Float, ramp: IntArray, from: Int): Int {
            if (v <= 0f) return 0
            val n = ramp.size - from
            val i = (v * n + BAYER[(y and 3) * 4 + (x and 3)]).toInt()
            return if (i <= 0) 0 else ramp[from + min(i, n) - 1]
        }

        /**
         * Les bornes d'une boucle par pixel, ramenées à l'écran : la première colonne (ou ligne) depuis [v], la dernière
         * jusqu'à [v]. Rien n'est calculé pour un pixel qui ne se verrait pas.
         */
        private fun lo(v: Float): Int = max(0, floor(v).toInt())
        private fun hiX(s: PxScreen, v: Float): Int = min(s.w - 1, ceil(v).toInt())
        private fun hiY(s: PxScreen, v: Float): Int = min(s.h - 1, ceil(v).toInt())

        private const val NONE = 0
        private const val IMPACT = 1
        private const val CRIT = 2
        private const val BLAST = 3
        private const val PUFF = 4
        private const val TWINKLE = 5
        private const val SIGIL = 6
        private const val HEAL = 7
        private const val SLASH = 8
        private const val BOLT = 9
        private const val NOVA = 10
        private const val SPLAT = 11
        private const val VORTEX = 12
        private const val POISON = 13
        private const val METEOR = 14
        private const val FIREWORK = 15
        private const val CONFETTI = 16
        private const val WISP = 17
        private const val BUBBLES = 18
        private const val SPIRAL = 19
        private const val RIPPLE = 20
        private const val WAVE = 21
        private const val BONES = 22
        private const val SKULLS = 23
        private const val COLLECT = 24
        private const val FLAME = 25
        private const val FLAME_EMBERS = 8
        /** Un butin qui file : au plus tant de formes ; l'écart entre deux départs, plus un peu de hasard ; le temps du voyage, puis du scintillement. */
        private const val COLLECT_MAX = 16
        private const val COLLECT_GAP = .06f
        private const val COLLECT_STAGGER = .05f
        private const val COLLECT_TRIP = .8f
        private const val COLLECT_FLASH = .25f
        private const val BONES_END = 1f
        /** L'instant où les deux os se cognent. */
        private const val BONES_CLASH = .22f
        private const val SKULL_MAX = 5
        private const val SKULL_GAP = .12f
        private const val SKULL_LIFE = .95f
        private const val SKULLS_END = SKULL_LIFE + SKULL_GAP * (SKULL_MAX - 1)
        /** Le dessin d'un crâne : '#' l'os, 's' son ombre, 'o' un creux (orbites, nez, entre les dents), '.' rien. */
        private val SKULL = arrayOf(".###.", "#####", "#o#o#", "##s##", ".s#s.", ".#o#.")
        private const val SKULL_W = 5
        private const val SKULL_H = 6

        /** Les formes des bulles ([bubbles], [bubbleField], [bubble]) ; [MIXED] : un peu de chacune, sauf le cœur. */
        const val CIRCLE = 0
        const val TRIANGLE = 1
        const val SQUARE = 2
        const val DIAMOND = 3
        const val STAR = 4
        const val HEART = 5
        const val MIXED = 6
        /** Les petites formes pleines de [charm], en plus de l'étoile et du cœur : une pièce qui tourne sur elle-même, une feuille, un éclat de roche, une braise, un scintillement. */
        const val COIN = 7
        const val LEAF = 8
        const val SHARD = 9
        const val EMBER = 10
        const val GLINT = 11
        /** Un gigot (des vivres) : la viande dans les tons de la rampe, l'os en blanc cassé ; il culbute avec [charm]'s turn. */
        const val MEAT = 12

        /** Les formes d'une trace d'oscilloscope ([scope]) : sinusoïde, créneaux, dents de scie, battement de cœur. */
        const val WAVE_SINE = 0
        const val WAVE_SQUARE = 1
        const val WAVE_SAW = 2
        const val WAVE_HEART = 3

        /** Combien de rampes [tint] garde. */
        private const val TINTS = 24
        /** Le temps que met une bouffée de fumée à monter tout en haut d'une volute, et combien de bouffées elle a à la fois. */
        private const val SMOKE_CLIMB = 1.8f
        private const val SMOKE_PUFFS = 14
        private const val BUBBLES_END = 1.6f
        private const val BUBBLE_MAX = 16
        /** Le temps d'éclater, en part de la vie d'une bulle. */
        private const val POP = .12f
        /** Une spirale : le temps de sa forme, puis tout l'effet avec ses dernières lueurs ; de combien chaque bras s'enroule. */
        private const val SPIRAL_TIME = 1.1f
        private const val SPIRAL_END = 1.5f
        private const val SPIRAL_TURN = 7.5f
        /** Les ronds dans l'eau : l'écart entre deux, et leur durée. */
        private const val RIPPLE_GAP = .14f
        private const val RIPPLE_LIFE = .6f
        private const val RIPPLE_END = .9f
        /** L'onde : le temps d'aller au bout, de tenir, puis tout l'effet ; ses traces de rémanence ; sa longueur d'onde. */
        private const val WAVE_RUN = .12f
        private const val WAVE_HOLD = .25f
        private const val WAVE_END = .55f
        private const val WAVE_TRAIL = 3
        private const val WAVE_LEN = 13f
        /** L'écart de temps entre deux traces de rémanence d'un oscilloscope. */
        private const val SCOPE_LAG = .05f
        private const val FIREWORK_RISE = .45f
        private const val FIREWORK_END = 1.8f
        private const val FIREWORK_SPARKS = 26
        private const val CONFETTI_END = 2.4f
        private const val CONFETTI_BITS = 36
        /** Le sens « vers le haut » des étincelles (un éventail ouvert vers le ciel). */
        private const val UP = 2
        /** Le temps que met une tornade ou une flaque à s'éteindre. */
        private const val FADE_OUT = .35f
        private const val SLASH_FLASH = .32f
        private const val SLASH_END = .6f
        private const val SLASH_EMBERS = 9
        /** Les pointes d'un croissant, de part et d'autre de sa direction (radians). */
        private const val ARC = 1.98f
        private const val BOLT_FLASH = .16f
        private const val BOLT_END = .34f
        /** Les points du tronc d'un éclair (seize segments, plus un). */
        private const val BOLT_PTS = 17
        private const val NOVA_FLASH = .4f
        private const val NOVA_END = 1.3f
        private const val SPLAT_FLASH = .5f
        private const val SPLAT_END = .7f
        private const val VORTEX_RINGS = 5
        private const val POISON_BUBBLES = 7
        private const val METEOR_FALL = .35f
        private const val METEOR_BOOM = .55f
        private const val METEOR_END = 1.1f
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
        /** L'électricité : du bleu nuit au blanc. */
        val ZAP = ramp(0x0b2d5e, 0x1c5fb8, 0x2e9bf0, 0x5fe0ff, 0xb8f6ff, 0xffffff)
        /** Le vide : violets jusqu'au blanc. */
        val VOID = ramp(0x240e3a, 0x4b1a7a, 0x7b2fbe, 0xc04ae8, 0xf090ff, 0xffffff)
        /** Les couleurs des confettis (ce n'est pas une rampe : une couleur par morceau). */
        val RAINBOW = ramp(0xe8553a, 0xf59a34, 0xffd75e, 0x7bd65a, 0x4aa8ff, 0xc066e8, 0xff9ee0)
        /** Le sang (ou ce qui en tient lieu) : du lie-de-vin au rose pâle. */
        val BLOOD = ramp(0x4a0f24, 0x8c1a3c, 0xc8325a, 0xf0709a, 0xffc4dc, 0xffffff)
        /** L'os : du brun de la terre au blanc ivoire ([bones], [skulls]). */
        val BONE = ramp(0x2a2018, 0x5a4a3a, 0x9a8a70, 0xcfc2a2, 0xefe6cc, 0xfffbef)
        /** L'ombre : du noir au rouge sang, comme des yeux qui luisent dans le noir. */
        val SHADOW = ramp(0x0a0608, 0x1e0c12, 0x4a0f1c, 0x8c1a2a, 0xe0303c, 0xff8a7a)
        /**
         * La fumée claire d'un feu de bois ([smoke], [wisp]) : des gris pâles, pour que la nuit, assombrie avec le décor,
         * elle reste près du ton du ciel au lieu de tourner au noir.
         */
        val ASH = ramp(0x819796, 0xa8b5b2, 0xc7cfcc, 0xe4e8e4)
        /** La brume d'un cimetière ([fog]) : gris-bleu, du creux des nappes à leur cœur. */
        val MIST = ramp(0x2c3e44, 0x3f5a5e, 0x5d7c7c)
        /** Le néon : du violet de nuit au rose vif, puis au blanc. */
        val NEON = ramp(0x2a0f4d, 0x6a1b9a, 0xc2189a, 0xff4fd8, 0xffb3f0, 0xffffff)

        // ── Ce qui se dessine sans place : la brume, les fumées du décor, les bulles, les traces ─────────────

        /**
         * Une volute de fumée qui monte de ([x], [y]) : des bouffées nées l'une après l'autre, qui montent en s'enroulant,
         * gonflent, penchent un peu ([lean] : vers la droite s'il est positif) et s'effilochent, tramées pour qu'on voie
         * au travers. [t] : l'horloge, en secondes ; [speed] : plus vite (une flamme) ou plus lentement. Seules se voient
         * les bouffées nées entre [from] et [until] (une volute qui commence ou qui s'arrête) : sans eux, elle fume sans
         * fin. [strength] : de 0 à 1. Rien n'est gardé : tout se relit dans [t] et [seed].
         * [depth] : le plan de chaque pixel de l'écran (voir [PxLight.apply]) ; la fumée y note [plane], celui de son feu,
         * pour que sa flamme l'éclaire la nuit.
         */
        fun smoke(s: PxScreen, x: Float, y: Float, t: Float, seed: Int, ramp: IntArray = ASH, size: Float = 1f, speed: Float = 1f,
                  from: Float = -1e9f, until: Float = 1e9f, strength: Float = 1f, lean: Float = -.3f, depth: ByteArray? = null, plane: Int = 0) {
            val mark = plane.toByte()
            if (strength <= 0f) return
            val climb = SMOKE_CLIMB / speed
            val gap = climb / SMOKE_PUFFS
            val newest = floor(t / gap).toInt()
            val tall = 28f * size
            val buf = s.buf; val sw = s.w
            // Les plus anciennes d'abord (les plus hautes) : les plus denses, en bas, passent devant.
            for (j in SMOKE_PUFFS - 1 downTo 0) {
                val id = newest - j
                val born = id * gap
                if (born < from || born > until) continue
                val u = (t - born) / climb
                if (u < 0f || u >= 1f) continue
                val r1 = rnd(seed, id); val r2 = rnd(seed, id + 7919)
                val px = x + sin(u * 5.2f + t * 1.6f * speed + r1 * TAU) * (.5f + 3.2f * u) * size + lean * u * u * tall
                val py = y - u * tall - r2 * 1.5f * size
                val rad = (1f + 3.4f * u * (.8f + .4f * r2)) * size
                val v0 = strength * (1f - u) * (1.35f - .3f * u)
                val ir = ceil(rad).toInt(); val ix = px.roundToInt(); val iy = py.roundToInt()
                val inv = 1f / (rad * rad)
                for (yy in max(0, iy - ir)..min(s.h - 1, iy + ir)) {
                    val dy = yy + .5f - py; val dy2 = dy * dy; val row = yy * sw
                    for (xx in max(0, ix - ir)..min(sw - 1, ix + ir)) {
                        val dx = xx + .5f - px
                        val q = (dx * dx + dy2) * inv
                        if (q >= 1f) continue
                        // Elle s'effiloche : le bruit ronge chaque bouffée, d'autant plus qu'elle est loin.
                        val nz = noise(dx * .6f + id * 3.1f, dy * .6f - t * 2f, seed)
                        val c = color(xx, yy, v0 * (1f - q) + (nz - .5f) * .5f, ramp, 0)
                        if (c != 0) { buf[row + xx] = c; if (depth != null) depth[row + xx] = mark }
                    }
                }
            }
        }

        /**
         * Une nappe de brume sur [w] × [h] pixels depuis ([x0], [y0]) : des bancs qui roulent lentement (le bruit glisse
         * avec [time], et de [shift] pixels quand le décor défile), épais en bas, effilochés vers le haut, avec des
         * trouées, tramés pour qu'on voie au travers. [ramp] : ses tons, du plus sombre au plus clair ; [density] : de 0
         * (quelques filets) à 1 (une purée de pois).
         */
        fun fog(s: PxScreen, x0: Int, y0: Int, w: Int, h: Int, time: Float, shift: Float, ramp: IntArray = MIST, density: Float = .7f,
                seed: Int = 0x6d2b79f5) {
            if (h <= 0 || w <= 0) return
            val buf = s.buf; val sw = s.w
            val xa = max(0, x0); val xb = min(sw - 1, x0 + w - 1)
            val gain = density * .35f - .55f
            for (y in max(0, y0)..min(s.h - 1, y0 + h - 1)) {
                val k = (y - y0 + .5f) / h
                val prof = smooth(min(1f, k * 1.5f)) * 2.4f
                val gy = y * .2f; val row = y * sw
                for (x in xa..xb) {
                    val wx = x + shift
                    val n = noise(wx * .042f + time * .06f, gy + time * .02f, seed) * .6f + noise(wx * .11f - time * .2f, gy * 1.8f, seed + 9) * .4f
                    put(buf, row + x, x, y, min(.95f, (n + gain) * prof), ramp, 0)
                }
            }
        }

        /**
         * Un feu follet en ([x], [y]) : une petite flamme pâle qui vacille, la pointe qui ondule. [strength] de 0 à 1 : il
         * naît par son cœur et s'éteint de même (sous 0,3, il ne reste que son cœur). [ramp] : six tons ou plus.
         */
        fun soul(s: PxScreen, x: Int, y: Int, time: Float, seed: Int, ramp: IntArray = PxRamps.TEAL, strength: Float = 1f) {
            if (strength <= 0f) return
            val n = ramp.size
            if (strength < .3f) { s.px(x, y, ramp[n - 2]); return }
            val flick = ((time * 12f).toInt() + seed) and 3
            val sway = (sin(time * 5f + seed) * 1.4f).roundToInt()
            if (strength >= .6f) {
                // Le halo, qui bat ; le bas de la flamme ; sa pointe, qui ondule et s'étire.
                if (flick and 1 == 0) { s.px(x - 2, y, ramp[n - 5]); s.px(x + 2, y, ramp[n - 5]); s.px(x, y + 3, ramp[n - 5]) }
                s.px(x - 1, y + 1, ramp[n - 4]); s.px(x + 1, y + 1, ramp[n - 4]); s.px(x, y + 2, ramp[n - 4])
                s.px(x + sway / 2, y - 2, ramp[n - 3])
                if (flick != 0) s.px(x + sway, y - 3, ramp[n - 4])
                if (flick == 3) s.px(x + sway, y - 4, ramp[n - 5])
            }
            s.px(x - 1, y, ramp[n - 3]); s.px(x + 1, y, ramp[n - 3]); s.px(x, y - 1, ramp[n - 2]); s.px(x, y + 1, ramp[n - 2])
            s.px(x, y, ramp[n - 1])
        }

        /**
         * Une bulle de rayon [r] en ([x], [y]) : un rond, un triangle, un carré, un losange ou une étoile (les quatre
         * derniers tournés de [turn] radians), avec un liseré [rim] et un reflet [shine] ; ou un cœur, plein de [fill].
         */
        fun bubble(s: PxScreen, x: Float, y: Float, r: Float, shape: Int, turn: Float, rim: Int, fill: Int, shine: Int) {
            val ix = x.roundToInt(); val iy = y.roundToInt()
            if (shape == HEART) { heart(s, ix, iy, r, rim, fill, shine); return }
            if (r < 1.5f) { s.px(ix, iy, rim); return }
            if (shape == CIRCLE) {
                val ir = r.roundToInt()
                s.circle(ix, iy, ir, rim)
                if (ir >= 2) s.px(ix - (ir + 1) / 2, iy - (ir + 1) / 2, shine)
                return
            }
            val sides = when (shape) { TRIANGLE -> 3; STAR -> 10; else -> 4 }
            val a0 = turn + when (shape) { TRIANGLE, STAR -> -PI / 2f; SQUARE -> PI / 4f; else -> 0f }
            var lx = 0; var ly = 0
            for (k in 0..sides) {
                val a = a0 + k * TAU / sides
                // L'étoile rentre une pointe sur deux ; le losange est plus haut que large.
                val rr = when {
                    shape == STAR && k and 1 == 1 -> r * .45f
                    shape == DIAMOND -> if (k and 1 == 1) r * 1.25f else r * .75f
                    else -> r
                }
                val vx = (x + cos(a) * rr).roundToInt(); val vy = (y + sin(a) * rr).roundToInt()
                if (k > 0) s.line(lx, ly, vx, vy, rim)
                lx = vx; ly = vy
            }
            s.px((x + cos(a0) * r).roundToInt(), (y + sin(a0) * r).roundToInt(), shine)
        }

        /** Les cœurs, du plus petit au plus grand : o le liseré, f le plein, s le reflet. */
        private val HEARTS = arrayOf(
            arrayOf(".o.o.", "ooooo", ".ooo.", "..o.."),
            arrayOf(".oo.oo.", "osfoffo", "offfffo", ".offfo.", "..ofo..", "...o..."),
            arrayOf(".ooo.ooo.", "osffofffo", "offfffffo", "offfffffo", ".offfffo.", "..offfo..", "...ofo...", "....o...."))

        private fun heart(s: PxScreen, x: Int, y: Int, r: Float, rim: Int, fill: Int, shine: Int) {
            val p = HEARTS[if (r < 2.2f) 0 else if (r < 3.8f) 1 else 2]
            val x0 = x - p[0].length / 2; val y0 = y - p.size / 2
            for (row in p.indices) {
                val line = p[row]
                for (col in line.indices) {
                    val c = when (line[col]) { 'o' -> rim; 'f' -> fill; 's' -> shine; else -> 0 }
                    if (c != 0) s.px(x0 + col, y0 + row, c)
                }
            }
        }

        /** Une bulle qui éclate : quatre éclats à [r] pixels de ([x], [y]). */
        private fun pop(s: PxScreen, x: Float, y: Float, r: Float, c: Int) {
            val ix = x.roundToInt(); val iy = y.roundToInt(); val k = r.roundToInt()
            s.px(ix - k, iy, c); s.px(ix + k, iy, c); s.px(ix, iy - k, c); s.px(ix, iy + k, c)
        }

        /**
         * Des bulles qui montent sans fin sur [w] × [h] pixels depuis ([x0], [y0]) : elles naissent au bas, montent en se
         * balançant, grossissent et éclatent à des hauteurs diverses ; chacune repart d'ailleurs à chaque tour. Leurs
         * colonnes défilent de [shift] pixels avec le décor ; [rise] : plus vite ou plus lentement. [shape] : comme pour
         * [bubbles].
         */
        fun bubbleField(s: PxScreen, x0: Int, y0: Int, w: Int, h: Int, time: Float, shift: Float, ramp: IntArray = PxRamps.ICE,
                        shape: Int = CIRCLE, count: Int = 12, size: Float = 1f, rise: Float = 1f, seed: Int = 0x1b873593) {
            val n = ramp.size
            val wrap = w + 40f
            for (k in 0 until count) {
                val period = (3f + 3f * rnd(seed, k)) / rise
                val f = time / period + rnd(seed, k + 50)
                val lap = floor(f).toInt(); val u = f - lap
                val top = .45f + .55f * hash(k, lap + 77, seed)
                if (u > top + .03f) continue
                val col = hash(k, lap, seed) * wrap
                val x = x0 + ((col - shift) % wrap + wrap) % wrap - 20f + sin(time * (1.4f + rnd(seed, k + 60)) + k) * 1.6f * size
                val y = y0 + h - u * h
                if (u > top) { pop(s, x, y, 2f * size + 1f, ramp[n - 1]); continue }
                val r = (.8f + (1f + 2.2f * hash(k, lap + 31, seed)) * min(1f, u * 3f)) * size
                val form = if (shape == MIXED) (k + lap) % 5 else shape
                bubble(s, x, y, r, form, rnd(seed, k + 90) * TAU + time * (rnd(seed, k + 95) - .5f) * 2f,
                    ramp[if (form == HEART) max(0, n - 4) else n - 2], ramp[n - 3], ramp[n - 1])
            }
        }

        /**
         * Une petite forme pleine de rayon [r] en ([x], [y]), dans les tons de [ramp] : [STAR] (une étoile à cinq branches),
         * [HEART], [COIN] (une pièce vue de face quand [turn] vaut 0, de profil à un quart de tour), [LEAF] et [SHARD]
         * (tournés de [turn] radians), [EMBER] (une braise : un point qui luit), [GLINT] (un scintillement en croix) ; les
         * autres formes de [bubble] en liseré. [dim] : de combien de tons l'assombrir (ce qui passe derrière, ce qui s'éteint).
         */
        fun charm(s: PxScreen, x: Float, y: Float, r: Float, shape: Int, turn: Float, ramp: IntArray, dim: Int = 0) {
            val n = ramp.size
            val top = n - 1 - dim
            val ix = x.roundToInt(); val iy = y.roundToInt()
            when (shape) {
                EMBER -> {
                    s.px(ix, iy, tn(ramp, top - 0))
                    if (r >= 1.4f) { s.px(ix - 1, iy, tn(ramp, top - 2)); s.px(ix + 1, iy, tn(ramp, top - 2)); s.px(ix, iy - 1, tn(ramp, top - 1)); s.px(ix, iy + 1, tn(ramp, top - 2)) }
                }
                GLINT -> {
                    val arm = max(1, r.roundToInt())
                    for (d in 1..arm) {
                        val c = tn(ramp, top - if (d == arm) 3 else if (d * 2 > arm) 2 else 1)
                        s.px(ix - d, iy, c); s.px(ix + d, iy, c); s.px(ix, iy - d, c); s.px(ix, iy + d, c)
                    }
                    if (arm >= 3) { val c = tn(ramp, top - 3); s.px(ix - 1, iy - 1, c); s.px(ix + 1, iy - 1, c); s.px(ix - 1, iy + 1, c); s.px(ix + 1, iy + 1, c) }
                    s.px(ix, iy, tn(ramp, top - 0))
                }
                HEART -> heart(s, ix, iy, r, tn(ramp, top - 3), tn(ramp, top - 1), tn(ramp, top - 0))
                MEAT -> {
                    val pat = if (r < 2.2f) MEAT_SMALL else MEAT_BIG
                    val size = pat.size; val flipX = cos(turn) < 0f; val flipY = sin(turn) < 0f
                    val x0 = ix - size / 2; val y0 = iy - size / 2
                    for (row in 0 until size) for (col in 0 until size) {
                        val ch = pat[if (flipY) size - 1 - row else row][if (flipX) size - 1 - col else col]
                        val c = when (ch) {
                            'o' -> tn(ramp, top - 3); 'm' -> tn(ramp, top - 2); 'l' -> tn(ramp, top - 1)
                            'b' -> BONE_LIGHT; 'g' -> BONE_SHADE; else -> 0
                        }
                        if (c != 0) s.px(x0 + col, y0 + row, c)
                    }
                }
                STAR, COIN, LEAF, SHARD -> {
                    if (r < 1.5f) { s.px(ix, iy, tn(ramp, top - 1)); return }
                    val rx = if (shape == COIN) max(.55f, abs(cos(turn)) * r) else r
                    val ca = cos(turn); val sa = sin(turn)
                    // L'étoile : |cos(2,5 φ)| vaut √((1 + cos 5φ) / 2), et cos 5φ se tire du cosinus de φ (Tchebychev) ; φ est
                    // l'angle du pixel tourné de π/2 − [turn] (sa rotation, une fois) : sans atan2 ni cos par pixel.
                    val rc = sa; val rs = ca
                    val ir = ceil(r + 1f).toInt()
                    for (dyI in -ir..ir) {
                        val yy = iy + dyI
                        if (yy < 0 || yy >= s.h) continue
                        for (dxI in -ir..ir) {
                            val xx = ix + dxI
                            if (xx < 0 || xx >= s.w) continue
                            val dx = xx + .5f - x; val dy = yy + .5f - y
                            // q : 0 au centre, 1 au bord ; lit : vrai sur la face tournée vers la lumière (en haut à gauche).
                            var q: Float; var lit = dx + dy < 0f
                            when (shape) {
                                STAR -> {
                                    val d = sqrt(dx * dx + dy * dy)
                                    val c = if (d > 0f) (dx * rc - dy * rs) / d else 1f
                                    val c2 = c * c
                                    val c5 = c * (16f * c2 * c2 - 20f * c2 + 5f)
                                    val f = sqrt(((1f + c5) * .5f).coerceIn(0f, 1f))
                                    q = d / (r * (.42f + .58f * f * f * f))
                                }
                                COIN -> q = (dx / rx) * (dx / rx) + (dy / r) * (dy / r)
                                LEAF -> {
                                    val u = dx * ca + dy * sa; val v = -dx * sa + dy * ca
                                    val half = .5f * r * (1f - (u / r) * (u / r))
                                    q = if (abs(u) >= r || half <= 0f) 2f else abs(v) / (half + .35f)
                                    lit = v < 0f
                                }
                                else -> {
                                    val u = dx * ca + dy * sa; val v = -dx * sa + dy * ca
                                    q = abs(u) / r + abs(v) / (r * .7f)
                                    lit = u + v < 0f
                                }
                            }
                            if (q > 1f) continue
                            val c = when {
                                q > .72f -> tn(ramp, top - 3)
                                shape == LEAF -> tn(ramp, top - if (lit) 1 else 2)
                                shape == COIN && rx < 1.2f -> tn(ramp, top - 2)
                                q < .3f && shape == STAR -> tn(ramp, top - 0)
                                lit -> tn(ramp, top - 1)
                                else -> tn(ramp, top - 2)
                            }
                            s.buf[yy * s.w + xx] = c
                        }
                    }
                    // Le reflet d'une pièce de face ; la nervure d'une feuille.
                    if (shape == COIN && rx >= 1.4f) s.px((x - rx * .4f).roundToInt(), (y - r * .45f).roundToInt(), tn(ramp, top - 0))
                    if (shape == LEAF && r >= 2.5f) s.px((x - ca * r * .2f).roundToInt(), (y - sa * r * .2f).roundToInt(), tn(ramp, top - 0))
                }
                else -> bubble(s, x, y, r, shape, turn, tn(ramp, top - 1), tn(ramp, top - 2), tn(ramp, top - 0))
            }
        }

        private fun tn(ramp: IntArray, i: Int): Int = ramp[i.coerceIn(0, ramp.size - 1)]

        /** Les gigots de [charm] : o le liseré, m la viande, l son reflet, b l'os, g son ombre. */
        private val MEAT_SMALL = arrayOf(".oo..", "olmo.", ".omo.", "..ob.", "...bb")
        private val MEAT_BIG = arrayOf(".ooo...", "ollmo..", "olmmmo.", ".ommmo.", "..ooob.", "....gbb", ".....b.")
        private const val BONE_LIGHT = 0xFFF2E8D8.toInt()
        private const val BONE_SHADE = 0xFFBFB4A0.toInt()

        /** La façon dont tourne une forme de [charm] au fil du temps : une pièce sur elle-même, une feuille qui virevolte. */
        private fun spinOf(shape: Int, t: Float, k: Int): Float = when (shape) {
            COIN -> t * 4.2f + k * 1.3f
            LEAF -> sin(t * 2.6f + k * 2.1f) * 1.1f + k * .9f
            SHARD -> t * 1.8f + k * 2.4f
            MEAT -> t * 5f + k * 1.9f
            STAR -> t * .9f + k
            else -> 0f
        }

        /**
         * [count] formes de [charm] qui tournent autour de ([cx], [cy]) sur une ellipse de [rx] × [ry] pixels, penchée de
         * [tilt] (pixels de haut par pixel de large) et qui montent et descendent de [bob] : celles de derrière ([front]
         * faux) sont plus petites et plus sombres, à dessiner avant ce qu'elles entourent ; celles de devant, après.
         * [size] : le rayon d'une forme vue de près ; [speed] : en tours par… à peu près quatre secondes.
         */
        fun orbit(s: PxScreen, cx: Float, cy: Float, rx: Float, ry: Float, t: Float, ramp: IntArray, shape: Int, count: Int,
                  front: Boolean, size: Float = 2f, speed: Float = 1f, tilt: Float = 0f, bob: Float = 0f) {
            for (k in 0 until count) {
                val a = t * speed * 1.6f + k * TAU / count
                val sa = sin(a); val ca = cos(a)
                if ((sa >= 0f) != front) continue
                val x = cx + ca * rx
                val y = cy + sa * ry + ca * rx * tilt + sin(t * 2.3f + k * 1.7f) * bob
                charm(s, x, y, size * (.72f + .28f * sa), shape, spinOf(shape, t, k), ramp, if (sa < -.35f) 2 else if (sa < 0f) 1 else 0)
            }
        }

        /**
         * Une tornade de formes de [charm] autour de ([cx], [feet]) : chacune naît au sol, monte en hélice jusqu'à [h]
         * pixels en s'écartant jusqu'à [rx], pâlit et disparaît en haut, puis repart d'en bas. [front] : comme pour [orbit].
         */
        fun whirl(s: PxScreen, cx: Float, feet: Float, rx: Float, h: Float, t: Float, seed: Int, ramp: IntArray, shape: Int,
                  count: Int, front: Boolean, size: Float = 2f, speed: Float = 1f) {
            for (k in 0 until count) {
                val period = (1.9f + .9f * rnd(seed, k)) / speed
                val u = ((t / period + rnd(seed, k + 50)) % 1f + 1f) % 1f
                val a = t * speed * 3.1f + rnd(seed, k + 70) * TAU + u * 4f
                val sa = sin(a)
                if ((sa >= 0f) != front) continue
                val rr = rx * (.35f + .65f * u)
                val x = cx + cos(a) * rr
                val y = feet - u * h + sa * rr * .22f
                val dim = (if (sa < -.35f) 1 else 0) + (if (u > .82f) 2 else if (u > .66f) 1 else 0)
                charm(s, x, y, size * (.78f + .22f * sa), shape, spinOf(shape, t, k), ramp, dim)
            }
        }

        /**
         * [count] formes de [charm] qui montent sans fin d'une bande de [w] pixels de large centrée sur [cx], depuis
         * [feet] jusqu'à [h] pixels plus haut ([fall] : qui tombent plutôt, du haut vers le bas), en se balançant de [sway]
         * et en s'éteignant au bout de leur course. [rise] : plus vite ou plus lentement.
         */
        fun motes(s: PxScreen, cx: Float, feet: Float, w: Float, h: Float, t: Float, seed: Int, ramp: IntArray, shape: Int,
                  count: Int, size: Float = 1f, rise: Float = 1f, sway: Float = 1.5f, fall: Boolean = false) {
            for (k in 0 until count) {
                val period = (1.3f + 1.3f * rnd(seed, k)) / rise
                val f = t / period + rnd(seed, k + 50)
                val lap = floor(f).toInt(); val u = f - lap
                if (u > .94f) continue
                val x = cx + (hash(k, lap, seed) - .5f) * w + sin(t * (2f + rnd(seed, k + 60)) + k) * sway * size
                val y = if (fall) feet - h + u * h else feet - u * h
                val dim = if (u > .78f) 2 else if (u > .55f) 1 else 0
                charm(s, x, y, size * (.75f + .5f * hash(k, lap + 13, seed)), shape, spinOf(shape, t, k), ramp, dim)
            }
        }

        /**
         * Des scintillements qui s'allument et s'éteignent çà et là dans un ovale de [w] × [h] pixels centré sur ([cx],
         * [cy]) : chacun grandit en croix puis rapetisse, et se rallume ailleurs. [size] : la longueur de ses branches au plus fort.
         */
        fun glints(s: PxScreen, cx: Float, cy: Float, w: Float, h: Float, t: Float, seed: Int, ramp: IntArray, count: Int,
                   size: Float = 3f, rate: Float = 1f) {
            for (k in 0 until count) {
                val period = (.9f + .9f * rnd(seed, k)) / rate
                val f = t / period + rnd(seed, k + 50)
                val lap = floor(f).toInt(); val u = f - lap
                if (u > .55f) continue
                val g = sin(u / .55f * PI)
                val a = hash(k, lap, seed) * TAU; val d = sqrt(hash(k, lap + 7, seed))
                charm(s, cx + cos(a) * d * w * .5f, cy + sin(a) * d * h * .5f, .6f + g * size, GLINT, 0f, ramp, if (g < .4f) 2 else if (g < .75f) 1 else 0)
            }
        }

        /**
         * Un tourbillon de fumée au ras du sol autour de ([cx], [feet]) : des bouffées qui tournent sur une ellipse de [rx]
         * pixels de large, montent de [rise] pixels en s'élargissant et s'effilochent. [front] : la moitié de devant (à
         * dessiner après la créature) ou celle de derrière. Rien n'est gardé : tout se relit dans [t] et [seed].
         */
        fun swirl(s: PxScreen, cx: Float, feet: Float, rx: Float, t: Float, seed: Int, ramp: IntArray, front: Boolean,
                  size: Float = 1f, speed: Float = 1f, rise: Float = 7f, puffs: Int = 10, strength: Float = 1f) {
            val buf = s.buf; val sw = s.w
            for (k in 0 until puffs) {
                val life = (1.2f + .6f * rnd(seed, k)) / speed
                val f = t / life + rnd(seed, k + 50)
                val lap = floor(f).toInt(); val u = f - lap
                val a = rnd(seed, k + 31) * TAU + t * 2.6f * speed + u * 1.8f
                val sa = sin(a)
                if ((sa >= 0f) != front) continue
                val rr = rx * (.6f + .4f * u)
                val px = cx + cos(a) * rr
                val py = feet - u * rise * size + sa * rx * .22f
                val rad = (1.3f + 2.3f * u * (.7f + .6f * hash(k, lap, seed))) * size
                val v0 = strength * (1f - u) * (1.3f - .3f * u) * (if (front) 1f else .8f)
                val ir = ceil(rad).toInt(); val ix = px.roundToInt(); val iy = py.roundToInt()
                val inv = 1f / (rad * rad)
                for (yy in max(0, iy - ir)..min(s.h - 1, iy + ir)) {
                    val dy = yy + .5f - py; val dy2 = dy * dy; val row = yy * sw
                    for (xx in max(0, ix - ir)..min(sw - 1, ix + ir)) {
                        val dx = xx + .5f - px
                        val q = (dx * dx + dy2) * inv
                        if (q >= 1f) continue
                        val nz = noise(dx * .6f / size + k * 3.1f, dy * .6f / size - t * 2f, seed)
                        val c = color(xx, yy, v0 * (1f - q) + (nz - .5f) * .5f, ramp, 0)
                        if (c != 0) buf[row + xx] = c
                    }
                }
            }
        }

        /** Un rond dans l'eau en ([x], [y]), où il en est [u] (0 à 1) : une ellipse qui s'élargit, pâlit, finit en pointillés. */
        fun rippleAt(s: PxScreen, x: Float, y: Float, u: Float, ramp: IntArray = PxRamps.ICE, size: Float = 1f) {
            if (u <= 0f || u >= 1f) return
            val n = ramp.size
            val rx = (1.5f + 10f * easeOut(u)) * size
            s.ellipse(x, y, rx, max(1f, rx * .3f), ramp[(n - 1 - (u * 3.5f).toInt()).coerceAtLeast(1)], u > .55f)
        }

        /**
         * La trace d'un oscilloscope sur [w] pixels depuis ([x0], [y0]), sa ligne de repos : [kind] dit sa forme
         * ([WAVE_SINE], [WAVE_SQUARE], [WAVE_SAW], [WAVE_HEART] : un battement de cœur), [amp] sa hauteur, [cycles]
         * combien de périodes tiennent dans la largeur. Elle défile avec [time], de [speed] périodes par seconde ; la
         * trace vive a un halo, et derrière elle sa rémanence, [trail] traces de plus en plus sombres.
         */
        fun scope(s: PxScreen, x0: Int, y0: Int, w: Int, amp: Float, time: Float, ramp: IntArray = PxRamps.TEAL, kind: Int = WAVE_SINE,
                  cycles: Float = 3f, speed: Float = .5f, trail: Int = 3) {
            if (w <= 0) return
            val n = ramp.size
            for (g in min(trail, n - 2) downTo 0) {
                val tt = time - g * SCOPE_LAG
                if (g == 0) {
                    trace(s, x0, y0, w, amp, tt, kind, cycles, speed, ramp[max(0, n - 4)], -1)
                    trace(s, x0, y0, w, amp, tt, kind, cycles, speed, ramp[max(0, n - 4)], 1)
                }
                trace(s, x0, y0, w, amp, tt, kind, cycles, speed, ramp[if (g == 0) n - 1 else max(0, n - 2 - g)], 0)
            }
        }

        /** Une trace de [scope], décalée de [dy] pixels ; ses fronts raides sont tracés debout, pour qu'elle reste d'un seul tenant. */
        private fun trace(s: PxScreen, x0: Int, y0: Int, w: Int, amp: Float, t: Float, kind: Int, cycles: Float, speed: Float, c: Int, dy: Int) {
            var last = Int.MIN_VALUE
            for (x in max(0, x0)..min(s.w - 1, x0 + w - 1)) {
                val ph = (x - x0).toFloat() / w * cycles - t * speed
                val y = (y0 - waveform(kind, ph, t) * amp).roundToInt() + dy
                if (last == Int.MIN_VALUE || abs(y - last) <= 1) s.px(x, y, c)
                else {
                    val step = if (y > last) 1 else -1
                    var yy = last
                    while (yy != y) { yy += step; s.px(x, yy, c) }
                }
                last = y
            }
        }

        /** La forme d'une onde de [scope] à la phase [ph] (en périodes), entre -1 et 1 ; [t] fait respirer la sinusoïde. */
        private fun waveform(kind: Int, ph: Float, t: Float): Float {
            val f = ph - floor(ph)
            return when (kind) {
                WAVE_SQUARE -> max(-1f, min(1f, sin(f * TAU) * 4f))
                WAVE_SAW -> 1f - 2f * f
                // Une petite bosse, la pointe du cœur qui bat (un creux, un grand pic, un creux), puis une bosse plus large.
                WAVE_HEART -> when {
                    f < .08f -> 0f
                    f < .18f -> .2f * sin((f - .08f) / .1f * PI)
                    f < .26f -> 0f
                    f < .29f -> -.25f * (f - .26f) / .03f
                    f < .33f -> -.25f + 1.25f * (f - .29f) / .04f
                    f < .37f -> 1f - 1.45f * (f - .33f) / .04f
                    f < .40f -> -.45f + .45f * (f - .37f) / .03f
                    f < .52f -> 0f
                    f < .70f -> .32f * sin((f - .52f) / .18f * PI)
                    else -> 0f
                }
                else -> sin(f * TAU) * .75f + sin(f * TAU * 3f + t * 1.3f) * .25f
            }
        }

        /** Les rampes déjà faites par [tint] : leurs couleurs, et les rampes, sans rien emballer à chaque coup. */
        private val tintKeys = IntArray(TINTS) { -1 }
        private val tintRamps = arrayOfNulls<IntArray>(TINTS)
        private var tintNext = 0

        /**
         * Une rampe de six tons dans la teinte de [color] (une arme, un élément), du sombre au presque blanc. Une
         * couleur grise donne l'acier ([PxRamps.STEEL]).
         */
        fun tint(color: Int): IntArray {
            val key = color and 0xFFFFFF
            for (k in 0 until TINTS) if (tintKeys[k] == key) return tintRamps[k]!!
            var sat = 0f
            PxColor.hsv(color) { sat = it[1] }
            val out = if (sat < .2f) PxRamps.STEEL else {
                val sv = floatArrayOf(1.1f, .35f, 1f, .55f, .95f, .78f, .8f, .95f, .45f, 1f, .12f, 1f)
                IntArray(6) { k -> PxColor.hsv(color or (0xFF shl 24)) { it[1] = min(1f, sat * sv[k * 2]); it[2] = sv[k * 2 + 1] } }
            }
            tintKeys[tintNext] = key; tintRamps[tintNext] = out
            tintNext = (tintNext + 1) % TINTS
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
