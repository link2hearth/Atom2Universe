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
 * un bruit large. Le même jour, d'après tous les nuages de nos packs (craftpix, Clouds, GandalfHardcore, Mattz, les fonds
 * nature, summer et city…), neuf genres de plus : banc à l'horizon, cumulus à traîne, champ de petits nuages, lambeaux
 * pommelés, fils parallèles, queues de cheval en crochets, volute, nappe d'altitude et plafond d'un ciel couvert ; les
 * bourgeonnants deviennent parfois des montagnes de nuages. Les fils courbes sont des traits épais ([Cloud.lx]).
 * Banc d'aperçu : PxCloudsApercuTest. Leurs couleurs suivent l'heure ([draw] `part` : blanc le jour, dorés l'après-midi, dessous orange et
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
        // Un trait plutôt qu'une boule : la moitié du segment (0 : une boule), le long duquel la boule s'étire.
        val lx = FloatArray(MAX_BLOBS); val ly = FloatArray(MAX_BLOBS)
        val phase = FloatArray(MAX_BLOBS); val delay = FloatArray(MAX_BLOBS)
        var top = 1f
        /** Jusqu'où il peut s'étendre de part et d'autre de son pied, en pixels du jeu, au pire (dispersé, étiré, penché). */
        var reach = 0f
        var noiseX = 0; var noiseY = 0
        // Son grain : bords rongés ([rough] fois le bruit), taches de lumière ([mottle]), tons plus sombres ([dark] crans).
        var rough = 1f; var mottle = 1f; var dark = 0
        // Son image : des numéros de ton (0 : rien, 1 à 5), [pw] × [ph] pixels de la couche, coin haut gauche à ([ox], [oy]) de son pied.
        var pix = ByteArray(0); var pw = 0; var ph = 0; var ox = 0; var oy = 0; var k = 0
        /** Change à chaque fois que son image est refaite ([paint]) : l'empreinte du ciel ([print]) le suit. */
        var version = 0
        val total get() = form + life + fade
    }

    private var clouds: Array<Cloud> = emptyArray()
    private var span = 0f
    /** La hauteur du ciel au-dessus du chemin, en pixels du jeu (le haut de l'écran) : le plafond s'y accroche. */
    private var sky = 72
    private var last = Float.NaN
    private var turn = 0
    private var paintClock = 0f
    private val weights = FloatArray(KINDS)
    private var field = FloatArray(0)
    private var shine = FloatArray(0)
    private val xs = FloatArray(MAX_BLOBS); private val ys = FloatArray(MAX_BLOBS)
    private val ax = FloatArray(MAX_BLOBS); private val ay = FloatArray(MAX_BLOBS)
    private val sx0 = FloatArray(MAX_BLOBS); private val sy0 = FloatArray(MAX_BLOBS)
    private val tones = IntArray(5)

    /**
     * Le relief des collines derrière lesquelles passent les nuages (30/11/2026, sa demande : « si un nuage passe devant un
     * pic de la couche du fond, celle-ci déforme un peu la forme du nuage ») : la hauteur au-dessus du chemin, en pixels
     * du jeu, à l'abscisse donnée sur l'écran ; null : pas de relief. Les boules du bas qui descendraient dans le relief
     * remontent (un peu, jamais plus de [SNAG] pixels) et s'aplatissent : le pic s'enfonce dans le dessous du nuage.
     */
    var terrain: ((Float) -> Float)? = null

    /**
     * Pose le ciel sur [s] ([k] pixels de [s] par pixel du jeu), sur une bande large de [w] pixels du jeu dont le chemin
     * commence à la ligne [ground] ; [shift] : le défilement du lointain ; [time] : l'heure en secondes ; [part] : le
     * moment de la journée (0 à 1, comme RpgBackdrop.DAY ; NaN : toujours le plein jour).
     */
    fun draw(s: PxScreen, k: Int, w: Int, ground: Int, shift: Float, time: Float, part: Float = Float.NaN) {
        drawnTop = s.h; drawnBottom = 0
        lastK = k; lastGround = ground; lastShift = shift
        val dt = if (last.isNaN()) 0f else (time - last).coerceIn(0f, .1f)
        last = time
        sky = ground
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
            // Les nuages hauts vont plus vite ; le vent fort hâte leur fin. Sa place reste dans la boucle du ciel (une
            // place qui grandirait sans fin perdrait sa précision au bout de quelques heures : le nuage se figerait).
            c.x = ((c.x + wind * DRIFT * dt * (.55f + c.alt / 50f)) % span + span) % span
            val strong = abs(wind)
            c.age += dt * (if (c.age > c.form + c.life) 1f + strong * .08f else 1f)
            if (c.age >= c.total) {
                c.live = false; c.pw = 0; alive--
                if (alive < shown) { shape(c); alive++ }
            }
        }
        palette(part)
        // Hors de l'écran, un nuage n'est ni calculé ni posé : son image sera refaite dès qu'il y revient. Ceux qui
        // n'ont pas d'image à jour (nouveaux, revenus, autre finesse) sont calculés tout de suite ; les autres, un à la
        // fois et chacun à son tour, au plus [PAINTS] fois par seconde (leurs boules bougent sur des dizaines de
        // secondes : à 120 images par seconde, en refaire un par image ne se voyait pas et coûtait quatre fois plus).
        for (c in clouds) {
            if (!c.live) continue
            if (!seen(c, w, shift)) { c.pw = 0; c.k = 0; continue }
            if (c.k != k) paint(c, k, time, shift, w)
        }
        paintClock += dt
        if (paintClock >= 1f / PAINTS) {
            paintClock = min(paintClock - 1f / PAINTS, 1f / PAINTS)
            var tries = clouds.size
            while (tries-- > 0) {
                turn = (turn + 1) % clouds.size
                val c = clouds[turn]
                if (c.live && c.k == k) { paint(c, k, time, shift, w); break }
            }
        }
        // L'empreinte de ce qui va être posé : les mêmes nuages aux mêmes places, mêmes images et mêmes tons, donnent
        // la même. Avec [later], rien n'est posé ici : [blitAll] le fera, si l'empreinte a changé.
        var h = -3750763034362895579L
        fun mix(v: Int) { h = (h xor v.toLong()) * 1099511628211L }
        for (t in tones) mix(t)
        for ((n, c) in clouds.withIndex()) {
            if (!c.live || c.pw == 0) continue
            val left = (along(c, shift) * k).roundToInt() + c.ox
            val top = ((ground - c.alt) * k).roundToInt() + c.oy
            if (left >= s.w || left + c.pw <= 0 || top >= s.h || top + c.ph <= 0) continue
            mix(n); mix(left); mix(top); mix(c.version)
        }
        print = h
        if (!later) blitAll(s)
    }

    /** Ne pas poser les nuages dans [draw] : l'appelant compare [print] à celle d'avant, puis appelle [blitAll]. */
    var later = false
    /** L'empreinte de ce que le dernier [draw] a à poser. */
    var print = 0L
        private set
    private var lastK = 1; private var lastGround = 0; private var lastShift = 0f

    /** Pose les nuages calculés au dernier [draw] sur [s] (et note leurs lignes : [drawnTop], [drawnBottom]). */
    fun blitAll(s: PxScreen) {
        drawnTop = s.h; drawnBottom = 0
        for (c in clouds) if (c.live) blit(s, c, lastK, lastGround, lastShift)
    }

    /** Où est le pied du nuage [c] dans la bande, en pixels du jeu depuis son bord gauche (de -[MARGIN] à w + [MARGIN]). */
    private fun along(c: Cloud, shift: Float) = ((c.x - shift) % span + span) % span - MARGIN

    /** Le nuage [c] touche-t-il l'écran (à [CLIP] pixels près) ? Sa portée ([Cloud.reach]) borne tout ce qu'il peut couvrir. */
    private fun seen(c: Cloud, w: Int, shift: Float): Boolean {
        val a = along(c, shift)
        return a + c.reach > -CLIP && a - c.reach < w + CLIP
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

    /** Le genre d'un nuage qui naît, selon le vent et la couverture du ciel (les très grands, un seul à la fois). */
    private fun pickKind(): Int {
        val v = abs(windTo)
        var banks = 0; var decks = 0
        for (o in clouds) if (o.live) { if (o.kind == BANK) banks++; if (o.kind == DECK) decks++ }
        val wts = weights
        wts[CUMULUS] = 5f
        wts[CONGESTUS] = if (v < 1.5f) 2f else .3f
        wts[STRATO] = 2f + v * .4f
        wts[ALTO] = 2f
        wts[CIRRUS] = 1f + v * .8f
        wts[LENTICULAR] = if (v > 3f) 1f else 0f
        wts[BANK] = if (banks == 0) 1.2f else 0f
        wts[TAIL] = 1.2f + v * .3f
        wts[FIELD] = 1.5f
        wts[FRACTUS] = 1.2f + v * .3f
        wts[STREAKS] = .8f + v * .4f
        wts[HOOKS] = if (v > 1.5f) 1f else .3f
        wts[VOLUTE] = .25f
        wts[SHEET] = .5f + coverTo
        wts[DECK] = if (decks == 0 && coverTo > .8f) 2f else 0f
        if (only >= 0) return only
        var r = rnd.nextFloat() * wts.sum()
        for (i in wts.indices) { r -= wts[i]; if (r < 0f) return i }
        return CUMULUS
    }

    /** Pour les aperçus : le genre de tous les nuages qui naissent (-1 : au hasard). */
    internal var only = -1

    /**
     * Pour les aperçus : un seul nuage du genre [kind], au milieu de la bande, au milieu de sa vie, posé sur [s] (voir [draw]).
     * Rien ne bouge : ni vent, ni couverture.
     */
    internal fun sample(s: PxScreen, k: Int, w: Int, ground: Int, kind: Int, time: Float = 0f, part: Float = Float.NaN) {
        span = (w + 2 * MARGIN).toFloat()
        sky = ground
        clouds = arrayOf(Cloud())
        only = kind
        val c = clouds[0]
        shape(c)
        c.x = MARGIN + w / 2f
        c.age = c.form + c.life * .5f
        palette(part)
        paint(c, k, time, 0f, w)
        blit(s, c, k, ground, 0f)
    }

    /**
     * Pour le garde-fou (PxCloudsTest) : un nuage du genre [kind], peint à plusieurs âges sous le vent le plus fort, sans
     * découpe, deux tirages ; rend la plus grande portée ([Cloud.reach]) et le plus que son image l'ait dépassée (négatif :
     * jamais), en pixels du jeu.
     */
    internal fun probe(kind: Int, k: Int): FloatArray {
        val w = 4000
        span = (w + 2 * MARGIN).toFloat()
        sky = 200
        clouds = arrayOf(Cloud())
        only = kind
        val c = clouds[0]
        var most = 0f; var over = -Float.MAX_VALUE
        for (v in floatArrayOf(-6.5f, 6.5f)) {
            wind = v; windTo = v
            shape(c)
            c.x = MARGIN + w / 2f
            var far = 0f
            for (u in floatArrayOf(.02f, .3f, .5f, .9f, .97f)) for (q in floatArrayOf(.05f, .4f, .8f)) {
                c.age = when { u < .3f -> c.form * q; u < .9f -> c.form + c.life * q; else -> c.form + c.life + c.fade * q }
                paint(c, k, u * 997f + q * 131f, 0f, w)
                if (c.pw == 0) continue
                far = max(far, max(abs(c.ox.toFloat()), abs((c.ox + c.pw).toFloat())) / k)
            }
            most = max(most, c.reach); over = max(over, far - c.reach)
        }
        return floatArrayOf(most, over)
    }

    /** Un nouveau nuage : son genre, sa forme, sa vie, sa place (loin des autres). */
    private fun shape(c: Cloud) {
        c.kind = pickKind()
        var n = 0
        fun blob(x: Float, y: Float, rx: Float, ry: Float = rx) {
            if (n == MAX_BLOBS) return
            c.bx[n] = x; c.by[n] = y; c.rx[n] = rx; c.ry[n] = ry; c.lx[n] = 0f; c.ly[n] = 0f; n++
        }
        // Un trait épais de ([x0], [y0]) à ([x1], [y1]), de rayon [r] (les fils courbes, les volutes).
        fun stroke(x0: Float, y0: Float, x1: Float, y1: Float, r: Float) {
            if (n == MAX_BLOBS) return
            blob((x0 + x1) / 2f, (y0 + y1) / 2f, r)
            c.lx[n - 1] = (x1 - x0) / 2f; c.ly[n - 1] = (y1 - y0) / 2f
        }
        val f = rnd.nextFloat()
        // Son grain (voir [paint]) : bords rongés, taches de lumière, sombre.
        c.rough = 1f; c.mottle = 1f; c.dark = 0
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
                // Des tours qui montent : une base large, puis des étages de boules de plus en plus étroits et petits (une
                // pyramide bourgeonnante). Une fois sur trois, une montagne de nuages (les tours géantes des packs) : plus
                // large, plus haute, avec une tour plus petite à son flanc.
                val huge = rnd.nextFloat() < .35f
                val wide = if (huge) 64f + f * 30f else 34f + f * 22f
                val feet = if (huge) 7 else 5
                for (i in 0 until feet) {
                    val r = 7f + rnd.nextFloat() * 3f
                    blob((i / (feet - 1f) - .5f) * wide * .85f, -r * .6f, r * 1.3f, r)
                }
                fun tower(cx: Float, base: Float, high: Float, r0: Float) {
                    val tiers = 6
                    val tilt = (rnd.nextFloat() - .5f) * base * .3f
                    for (j in 1..tiers) {
                        val t = j / tiers.toFloat()
                        val across = base * (.8f * (1f - t) + .15f)
                        val m = 1 + ((1f - t) * 3.2f).toInt()
                        for (u in 0 until m) {
                            val r = r0 * (1f - .45f * t) * (.85f + rnd.nextFloat() * .3f)
                            val x = cx + tilt * t + (if (m == 1) 0f else (u / (m - 1f) - .5f) * across) + (rnd.nextFloat() - .5f) * 4f
                            blob(x, -4f - t * high + r * .7f, r)
                        }
                    }
                }
                if (huge) {
                    tower((rnd.nextFloat() - .5f) * wide * .2f, wide * .75f, 44f + rnd.nextFloat() * 10f, 16f)
                    tower((if (rnd.nextBoolean()) 1f else -1f) * wide * .38f, wide * .3f, 20f + rnd.nextFloat() * 8f, 10f)
                } else tower((rnd.nextFloat() - .5f) * 6f, wide * .8f, 26f + rnd.nextFloat() * 12f, 12f)
                c.alt = (if (huge) 4f else 12f) + rnd.nextFloat() * 8f
            }
            BANK -> {
                // Un banc à l'horizon : un mur de nuages bourgeonnants, des tours et des creux, son pied derrière les collines.
                val wide = 200f + f * 120f
                val humps = 2 + rnd.nextInt(3)
                val hx = FloatArray(humps) { (rnd.nextFloat() - .5f) * wide * .85f }
                val hh = FloatArray(humps) { 10f + rnd.nextFloat() * 24f }
                val hw = FloatArray(humps) { 14f + rnd.nextFloat() * 24f }
                fun height(x: Float): Float {
                    var top = 12f
                    for (j in 0 until humps) { val d = (x - hx[j]) / hw[j]; top += hh[j] * kotlin.math.exp(-d * d) }
                    return top
                }
                // Le pied : une rangée serrée de boules larges.
                val feet = 16
                for (i in 0 until feet) {
                    val r = 9f + rnd.nextFloat() * 3f
                    blob((i + .5f) / feet * wide - wide / 2f + (rnd.nextFloat() - .5f) * 4f, -r * .5f, wide / feet * 1.25f, r)
                }
                // Le dessus : des boules empilées jusqu'au relief, plus petites en haut.
                val cols = 15
                for (i in 0 until cols) {
                    val x = (i + .5f) / cols * wide - wide / 2f + (rnd.nextFloat() - .5f) * 6f
                    val top = height(x) + (rnd.nextFloat() - .5f) * 4f
                    var r = 7.5f + rnd.nextFloat() * 2.5f + top * .1f
                    var y = -top + r * .8f
                    while (y < -10f && n < MAX_BLOBS) {
                        blob(x + (rnd.nextFloat() - .5f) * 6f, y, r * 1.15f, r)
                        y += r * .9f; r = min(12f, r * 1.12f)
                    }
                }
                c.alt = 1f + rnd.nextFloat() * 5f
                c.mottle = 1.2f
            }
            TAIL -> {
                // Un cumulus qui traîne une longue queue plate derrière lui, à l'opposé du vent.
                val dir = if (windTo < 0f) 1f else -1f
                val wide = 26f + f * 16f
                val main = 5
                for (i in 0 until main) {
                    val t = (i + .5f) / main
                    val dome = 1f - (2f * t - 1f) * (2f * t - 1f)
                    val r = 5f + rnd.nextFloat() * 2f + dome * (4f + rnd.nextFloat() * 5f)
                    blob((t - .5f) * wide, -r * .55f - dome * (1f + rnd.nextFloat() * 4f), r)
                }
                val len = 50f + rnd.nextFloat() * 60f
                val m = 9
                for (i in 0 until m) {
                    val t = (i + .5f) / m
                    val r = 6.5f - 4f * t + rnd.nextFloat() * 1.5f
                    blob(dir * (wide * .4f + t * len), -r * .55f - rnd.nextFloat() * 1.5f, r * 1.6f, r * .62f)
                }
                c.alt = 16f + rnd.nextFloat() * 12f
            }
            FIELD -> {
                // Un champ de petits nuages épars : des grappes de deux ou trois boules, à différentes hauteurs.
                val wide = 100f + f * 60f
                val tall = 14f + rnd.nextFloat() * 12f
                val groups = 9 + rnd.nextInt(6)
                for (g in 0 until groups) {
                    val s = 2f + rnd.nextFloat() * rnd.nextFloat() * 4.5f
                    val cx = (rnd.nextFloat() - .5f) * wide; val cy = -s - rnd.nextFloat() * tall
                    blob(cx, cy, s * 1.4f, s)
                    blob(cx - s * 1.3f, cy + s * .3f, s * .85f, s * .65f)
                    if (s > 2.8f) blob(cx + s * 1.2f, cy + s * .25f, s * .9f, s * .7f)
                }
                c.alt = 22f + rnd.nextFloat() * 16f
            }
            FRACTUS -> {
                // Des lambeaux déchiquetés, parfois en biais : des boules en désordre, des bords très rongés, pommelés.
                val wide = 60f + f * 60f
                val tall = 10f + rnd.nextFloat() * 8f
                val slant = (rnd.nextFloat() - .5f) * .4f
                val m = 15 + rnd.nextInt(8)
                for (i in 0 until m) {
                    val x = (rnd.nextFloat() - .5f) * wide
                    val r = 4f + rnd.nextFloat() * 5f
                    val ry = r * .75f
                    blob(x, min(-ry, -tall + (rnd.nextFloat() - .5f) * tall + x * slant), r * 1.4f, ry)
                }
                c.alt = 20f + rnd.nextFloat() * 20f
                c.rough = 2.1f; c.mottle = 1.6f
            }
            STREAKS -> {
                // Des fils parallèles, très fins, aux bouts effilés (cirrostratus).
                val wide = 70f + f * 70f
                val rows = 3 + rnd.nextInt(4)
                var y = -1f
                for (row in 0 until rows) {
                    val len = wide * (.35f + rnd.nextFloat() * .65f)
                    val x0 = (rnd.nextFloat() - .5f) * (wide - len)
                    val pieces = 2 + rnd.nextInt(3)
                    for (j in 0 until pieces)
                        blob(x0 + ((j + .5f) / pieces - .5f) * len + (rnd.nextFloat() - .5f) * 4f, y + (rnd.nextFloat() - .5f) * .8f,
                            len / pieces * (.6f + rnd.nextFloat() * .3f), .55f + rnd.nextFloat() * .45f)
                    y -= 2f + rnd.nextFloat() * 2.5f
                }
                c.alt = 38f + rnd.nextFloat() * 12f
                c.rough = .6f
            }
            HOOKS -> {
                // Des queues de cheval : des fils qui filent à l'horizontale, puis remontent en crochet à leur bout, en
                // arcs serrés les uns dans les autres. Le crochet va devant, du côté où souffle le vent, la traîne suit
                // (29/11, sa remarque sur les croissants de la Prairie : à l'envers, « on dirait qu'il recule »).
                val dir = if (windTo < 0f) -1f else 1f
                val strands = 3 + rnd.nextInt(3)
                for (sd in 0 until strands) {
                    val rr = 5f + sd * 2.4f + rnd.nextFloat() * 1.2f
                    val cx = sd * 2.6f
                    val base = -1f - sd * .4f
                    val len = 20f + rnd.nextFloat() * 30f
                    val th0 = .5f + rnd.nextFloat() * .3f
                    stroke(dir * (cx - len), base, dir * (cx - len * .4f), base, .32f)
                    stroke(dir * (cx - len * .4f), base, dir * cx, base, .5f)
                    val sweep = 1.8f + rnd.nextFloat() * .8f
                    val pts = 6
                    var px = cx; var py = base
                    for (i in 1..pts) {
                        val t = i / pts.toFloat()
                        val a = t * sweep
                        val qx = cx + rr * kotlin.math.sin(a); val qy = base - rr + rr * kotlin.math.cos(a)
                        stroke(dir * px, py, dir * qx, qy, th0 * (1f - .55f * t) + .25f)
                        px = qx; py = qy
                    }
                }
                c.alt = 36f + rnd.nextFloat() * 10f
                c.rough = .5f
            }
            VOLUTE -> {
                // Une volute : un croissant épais et bourgeonnant qui s'enroule en spirale, quelques flocons au creux ; son
                // dos bombé devant, du côté où souffle le vent.
                val dir = if (windTo < 0f) -1f else 1f
                val rr = 12f + f * 5f
                val m = 11
                val a0 = -2.2f; val a1 = 2.3f
                var px = 0f; var py = 0f
                for (i in 0..m) {
                    val t = i / m.toFloat()
                    val a = a0 + (a1 - a0) * t
                    val rad = rr * (1f - .35f * t)
                    val qx = rad * kotlin.math.cos(a); val qy = -rr * 1.4f - rad * 1.4f * kotlin.math.sin(a)
                    val r = 1.2f + 3.6f * kotlin.math.sin(Math.PI.toFloat() * (.1f + .8f * t))
                    if (i > 0) {
                        stroke(dir * px, py, dir * qx, qy, r)
                        // Des bosses sur le dehors du croissant.
                        if (i % 2 == 0) blob(dir * qx * (1f + r * .9f / rad), -rr * 1.4f + (qy + rr * 1.4f) * (1f + r * .9f / rad), r * .8f)
                    }
                    px = qx; py = qy
                }
                repeat(3 + rnd.nextInt(3)) {
                    val s = 1.4f + rnd.nextFloat() * 2f
                    blob(dir * (-rr * .15f + (rnd.nextFloat() - .5f) * rr * .6f), -rr * (.8f + rnd.nextFloat() * 1.2f), s * 1.4f, s)
                }
                c.alt = 8f + rnd.nextFloat() * 8f
            }
            SHEET -> {
                // Une nappe d'altitude : de larges boules plates, et dessous une rangée de petits moutons.
                val wide = 150f + f * 100f
                val m = 14
                for (i in 0 until m)
                    blob((i + .5f) / m * wide - wide / 2f + (rnd.nextFloat() - .5f) * 10f, -7f - rnd.nextFloat() * 3f,
                        12f + rnd.nextFloat() * 8f, 3.5f + rnd.nextFloat() * 2.5f)
                val small = 20
                for (i in 0 until small) {
                    val r = 1.6f + rnd.nextFloat() * 1.6f
                    blob((rnd.nextFloat() - .5f) * wide * .9f, -r * .8f - rnd.nextFloat() * 1.5f, r * 1.4f, r)
                }
                c.alt = 28f + rnd.nextFloat() * 12f
                c.rough = 1.6f
            }
            DECK -> {
                // Un ciel couvert : un plafond qui déborde du haut du ciel, son bord du bas bosselé, quelques trous.
                val wide = 260f + f * 120f
                val bulk = 14
                for (i in 0 until bulk)
                    blob((i + .5f) / bulk * wide - wide / 2f + (rnd.nextFloat() - .5f) * 8f, -32f - rnd.nextFloat() * 10f,
                        wide / bulk * 1.6f, 20f + rnd.nextFloat() * 4f)
                val bumps = 30
                for (i in 0 until bumps) {
                    val r = 6f + rnd.nextFloat() * 5f
                    blob((i + .5f) / bumps * wide - wide / 2f + (rnd.nextFloat() - .5f) * 5f, -r - rnd.nextFloat() * 14f, r * 1.25f, r)
                }
                c.alt = max(28f, sky - 24f - rnd.nextFloat() * 12f)
                c.mottle = 1.3f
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
                // Un sur deux pommelé, comme les nuages pâles du pack « background ».
                if (rnd.nextBoolean()) c.mottle = 1.8f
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
            top = max(top, -(c.by[i] - c.ry[i] - abs(c.ly[i])))
        }
        c.top = top
        // Les tours montent : leurs boules naissent du bas vers le haut (et fondent du haut vers le bas), sinon des boules
        // flotteraient seules au-dessus du banc pendant qu'il se forme.
        if (c.kind == CONGESTUS || c.kind == BANK) for (i in 0 until n)
            c.delay[i] = ((-c.by[i] / top) * .8f + rnd.nextFloat() * .2f).coerceIn(0f, 1f) * (1f - RAMP)
        val slow = when (c.kind) { CIRRUS, ALTO, STREAKS, HOOKS, SHEET -> 1.4f; BANK, DECK -> 1.6f; else -> 1f }
        c.form = (32f + rnd.nextFloat() * 20f) * slow
        c.life = (45f + rnd.nextFloat() * 60f) * (if (c.kind == BANK || c.kind == DECK) 2f else 1f)
        c.fade = (32f + rnd.nextFloat() * 20f) * slow
        // Un cumulus sur deux gonfle au fil de sa vie (jusqu'à un tiers de plus) ; les autres restent ou se tassent un peu.
        val puffy = c.kind == CUMULUS || c.kind == CONGESTUS || c.kind == BANK || c.kind == TAIL
        c.grow = if (puffy && rnd.nextBoolean()) .15f + rnd.nextFloat() * .2f else -.08f + rnd.nextFloat() * .12f
        // Sa portée, boule par boule, au pire de ce que fait [paint] : dispersé ([spreadMax]), étiré par le vent le plus
        // fort (les fils de glace bien plus), gonflé et respirant (taille × 1,06), penché (ses boules écartées aussi),
        // ondulant (2 pixels), plus le pixel de bord de son image.
        val sp = spreadMax(c.kind)
        val st = if (c.kind == CIRRUS || c.kind == STREAKS) 1.55f else 1.1f
        val big = (1f + max(c.grow, 0f)) * 1.06f
        val tilt = if (c.kind == DECK) 0f else .4f * sp
        var reach = 0f
        for (i in 0 until n)
            reach = max(reach, abs(c.bx[i]) * sp * st + (c.rx[i] * big + abs(c.lx[i]) * big * sp) * st +
                (abs(c.by[i]) + abs(c.ly[i])) * tilt)
        c.reach = reach + 3f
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
    private fun paint(c: Cloud, k: Int, time: Float, shift: Float, w: Int) {
        c.version++
        val a = c.age
        // Sa taille et son étalement selon l'âge : il se forme (chaque boule arrive à son tour), vit (et gonfle peut-être),
        // puis se disperse (les boules s'écartent et fondent chacune à son tour).
        val form = (a / c.form).coerceIn(0f, 1f)
        val fade = ((a - c.form - c.life) / c.fade).coerceIn(0f, 1f)
        val lived = ((a - c.form) / c.life).coerceIn(0f, 1f)
        val swell = 1f + c.grow * (lived * lived * (3f - 2f * lived))
        val spread = if (wide(c.kind)) 1f + .1f * (1f - form) + .25f * fade else 1f + .25f * (1f - form) + .7f * fade
        // Le vent : il penche le nuage (le haut part devant), l'étire s'il est de glace, le fait onduler un peu plus
        // (plus ample, jamais plus vite). Penché et étiré d'après le vent établi : les rafales ne le font pas battre.
        val v = wind
        // Un plafond ne penche pas.
        val lean = if (c.kind == DECK) 0f else (v * .07f).coerceIn(-.4f, .4f)
        val wispy = c.kind == CIRRUS || c.kind == STREAKS || c.kind == HOOKS
        val stretch = if (c.kind == CIRRUS || c.kind == STREAKS) 1f + abs(v) * .08f else 1f + abs(v) * .015f
        val sway = .8f + abs(v + gust) * .15f
        val n = c.n
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        val rising = c.kind == CONGESTUS || c.kind == BANK
        val relief = terrain
        val foot = along(c, shift)
        for (i in 0 until n) {
            val p = c.phase[i]
            val gone = if (rising) 1f - RAMP - c.delay[i] else c.delay[i]
            val born = ((form - c.delay[i]) / RAMP).coerceIn(0f, 1f)
            val left = 1f - ((fade - gone) / RAMP).coerceIn(0f, 1f)
            // Une tour : ses boules montent du pied en grossissant (et s'y tassent en fondant), toujours collées les unes
            // aux autres (leur taille suit la racine de leur âge, plus vite que leur montée) : jamais de boule seule en l'air.
            val grown = if (rising) kotlin.math.sqrt(born * left) else born * left
            val q = swell * grown * (1f + .06f * sin(time * SLOW * .45f + p * 2.1f)) * k
            ax[i] = c.rx[i] * q * stretch; ay[i] = c.ry[i] * q
            if (ax[i] < 1f || ay[i] < 1f) { ax[i] = 0f; continue }
            val climb = if (rising) .3f + .7f * min(born, left) else 1f
            // Une tour qui se disperse s'étale sur les côtés, sans soulever ses boules.
            val by = c.by[i] * (if (rising) 1f else spread) * climb + .6f * sway * sin(time * SLOW * .27f + p * 1.3f)
            xs[i] = (c.bx[i] * spread * stretch - by * lean + 1.1f * sway * sin(time * SLOW * .35f + p)) * k
            ys[i] = by * k
            if (relief != null) {
                // La boule descendrait dans le relief : elle remonte et s'aplatit, d'autant plus qu'elle y entre.
                val bottom = c.alt - (ys[i] + ay[i]) / k
                val over = relief(foot + xs[i] / k) + 1f - bottom
                if (over > 0f) {
                    val lift = SNAG * (1f - kotlin.math.exp(-over / SNAG))
                    ys[i] -= lift * k
                    ay[i] *= 1f - .3f * lift / SNAG
                    ax[i] *= 1f + .15f * lift / SNAG
                }
            }
            sx0[i] = c.lx[i] * swell * spread * stretch * k; sy0[i] = c.ly[i] * swell * spread * k
            val ex = ax[i] + abs(sx0[i]); val ey = ay[i] + abs(sy0[i])
            x0 = min(x0, xs[i] - ex); x1 = max(x1, xs[i] + ex); y0 = min(y0, ys[i] - ey); y1 = max(y1, ys[i] + ey)
        }
        c.k = k
        // Rien au-dessus du haut de l'écran (le plafond y déborde) ni loin de ses bords (les bancs et les plafonds sont
        // plus larges que lui) : pas calculé. Il bouge de moins de [CLIP] pixels avant d'être refait.
        y0 = max(y0, -(sky - c.alt) * k - 2f)
        val at = along(c, shift)
        x0 = max(x0, (-at - CLIP) * k); x1 = min(x1, (w - at + CLIP) * k)
        if (x0 > x1 || y0 > y1) { c.pw = 0; c.ph = 0; return }
        val ox = floor(x0).toInt(); val oy = floor(y0).toInt()
        val pw = x1.toInt() - ox + 2
        val ph = min(y1.toInt() - oy + 2, -oy + (FLAT * k).toInt() + 1).coerceAtLeast(1)
        if (field.size < pw * ph) { field = FloatArray(pw * ph); shine = FloatArray(pw * ph) }
        java.util.Arrays.fill(field, 0, pw * ph, 0f); java.util.Arrays.fill(shine, 0, pw * ph, 0f)
        for (i in 0 until n) {
            val rx = ax[i]; val ry = ay[i]
            if (rx == 0f) continue
            val cx = xs[i] - ox; val cy = ys[i] - oy
            val ex = rx + abs(sx0[i]); val ey = ry + abs(sy0[i])
            val ya = max(0, (cy - ey).toInt()); val yb = min(ph - 1, (cy + ey).toInt() + 1)
            val xa = max(0, (cx - ex).toInt()); val xb = min(pw - 1, (cx + ex).toInt() + 1)
            val ix = 1f / (rx * rx); val iy = 1f / (ry * ry); val iry = 1f / ry; val irx = 1f / rx
            if (sx0[i] != 0f || sy0[i] != 0f) {
                // Un trait : la distance au segment, mesurée dans la boule ramenée à un rond.
                val ux = sx0[i] * irx; val uy = sy0[i] * iry
                val iu = 1f / (ux * ux + uy * uy)
                for (y in ya..yb) {
                    val w0 = (y - cy) * iry
                    val row = y * pw
                    for (x in xa..xb) {
                        val u0 = (x - cx) * irx
                        val t = ((u0 * ux + w0 * uy) * iu).coerceIn(-1f, 1f)
                        val u = u0 - t * ux; val w1 = w0 - t * uy
                        val d = u * u + w1 * w1
                        if (d >= 1f) continue
                        val m = (1f - d) * (1f - d)
                        field[row + x] += m
                        shine[row + x] += m * (-w1 - .25f * u)
                    }
                }
                continue
            }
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
        // Le genre fait le grain : les fils de glace ont un bruit filé (étiré en largeur), des tons clairs seulement ;
        // les lambeaux, des bords très rongés ; les pommelés, des taches de lumière ; le plafond, des tons plus sombres.
        val sx = if (wispy) step * (if (c.kind == HOOKS) .6f else .25f) else step
        val lo = if (wispy) 1 else 0
        val hi = 4 - c.dark
        val cut = if (wispy) .12f else .18f
        val rough = .35f * c.rough
        val mottle = .45f * c.mottle
        for (y in 0 until ph) {
            val ly = y + oy  // par rapport à la base, vers le bas
            val flat = if (ly <= 0) 1f else 1f - ly / (FLAT * k)
            val hgt = (-ly / topK).coerceIn(0f, 1f)
            val ny = (c.noiseY + ly * step * .75f).toInt() and NOISE_MASK
            val row = y * pw
            val nrow = ny * NOISE
            for (x in 0 until pw) {
                val f = field[row + x]
                val v2 = f * flat
                if (v2 <= 0f) { pix[row + x] = 0; continue }
                val nx = (c.noiseX + (x + ox) * sx).toInt() and NOISE_MASK
                val nz = NOISE_TABLE[nrow + nx] - .5f
                val edge = v2 + nz * rough
                if (edge < cut) { pix[row + x] = 0; continue }
                val light = shine[row + x] / f * .5f + .5f
                val thick = min(1f, v2 / .9f)
                val t = .22f * thick + .46f * light + .32f * hgt + nz * mottle
                var tone = (t * 5.2f).toInt().minus(c.dark).coerceIn(lo, hi)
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

    /** Les lignes de l'écran où le dernier [draw] a posé des nuages : de [drawnTop] à [drawnBottom] (exclue). */
    var drawnTop = 0
        private set
    var drawnBottom = 0
        private set

    private fun blit(s: PxScreen, c: Cloud, k: Int, ground: Int, shift: Float) {
        if (c.pw == 0) return
        val left = (along(c, shift) * k).roundToInt() + c.ox
        val top = ((ground - c.alt) * k).roundToInt() + c.oy
        val xa = max(0, -left); val xb = min(c.pw, s.w - left)
        val ya = max(0, -top); val yb = min(c.ph, s.h - top)
        val buf = s.buf; val pix = c.pix; val tones = tones
        if (yb > ya && xb > xa) { drawnTop = min(drawnTop, top + ya); drawnBottom = max(drawnBottom, top + yb) }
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
        /** Les genres venus des packs (29/11 : « que chaque forme de nos packs puisse être générée »). */
        const val BANK = 6
        const val TAIL = 7
        const val FIELD = 8
        const val FRACTUS = 9
        const val STREAKS = 10
        const val HOOKS = 11
        const val VOLUTE = 12
        const val SHEET = 13
        const val DECK = 14
        const val KINDS = 15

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

        private const val MAX_BLOBS = 64
        /** De combien un pic peut remonter une boule d'un nuage qui passe devant lui, au plus, en pixels du jeu ([terrain]). */
        private const val SNAG = 5f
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
        /** Au moins la plus grande portée d'un nuage ([Cloud.reach], vérifiée par PxCloudsTest) : sinon un grand nuage qui
         * sort à gauche disparaîtrait d'un coup en revenant à droite. */
        const val MARGIN = 320
        /** Hors de l'écran, à tant de pixels du jeu près, rien n'est calculé ([seen], [paint]). */
        private const val CLIP = 16f
        /** Combien de nuages refaits par seconde, au plus (sans compter ceux qui n'ont pas d'image à jour). */
        private const val PAINTS = 30f

        /** Les très larges, qui se dispersent moins (sinon ils dépasseraient [MARGIN]). */
        private fun wide(kind: Int) = kind == BANK || kind == DECK || kind == SHEET
        private fun spreadMax(kind: Int) = if (wide(kind)) 1.25f else 1.7f
        /** Sous sa base, le nuage s'éteint sur tant de pixels du jeu (une base plate). */
        private const val FLAT = 2.5f
        /** Le bruit des bords et des aplats : une table qui se répète, [NOISE_RES] cases par pixel du jeu. */
        private const val NOISE_RES = 4
        private const val NOISE = 256
        private const val NOISE_MASK = NOISE - 1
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
