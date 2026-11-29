package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Un caveau de pierre : un mur, deux torches, des tas d'or, un sol dallé. C'est l'antre, où s'ouvrent les coffres,
 * et la salle du mimic sur la bande quand la salle au trésor ([RpgSkins.VAULT]) n'est pas lue (bancs d'essai).
 * Rien d'Android ici.
 */
internal object RpgVault {
    private const val WALL = 0xFF2A2233.toInt()
    private const val JOINT = 0xFF1A1420.toInt()
    private const val GLOW = 0xFF5A3A2E.toInt()
    private const val FLOOR = 0xFF3E3340.toInt()
    private const val EDGE = 0xFF6A5A66.toInt()

    /**
     * Dessine le caveau sur tout l'écran de [w] × [h] ; [ground] : la ligne du sol ; [time] fait vaciller les torches.
     * [lair] : le dragon de l'antre dort à gauche ; la torche et le tas d'or qu'il cacherait ne sont pas posés.
     * [heaps] : faux, pas de tas d'or (l'antre n'en a plus : son vitrail et son sac, voir [RpgChestScene.lair]).
     */
    fun draw(s: PxScreen, w: Int, h: Int, ground: Int, time: Float, lair: Boolean = false, heaps: Boolean = true) {
        s.rect(0, 0, w, ground, WALL)
        var row = 0
        var y = ground - 9
        while (y > -9) {
            s.rect(0, y + 8, w, 1, JOINT)
            var x = if (row and 1 == 0) 0 else 11
            while (x < w) { s.rect(x, y, 1, 8, JOINT); x += 22 }
            y -= 9; row++
        }
        // Deux torches : une lueur tramée qui vacille, la flamme, son support.
        for (k in (if (lair) 1 else 0)..1) {
            // Dans l'antre, la seule torche est au mur au-dessus du nez du dragon endormi, haut.
            val cx = if (lair) w / 2 - 34 else if (k == 0) w / 4 else w * 3 / 4 - 10
            val cy = if (lair) ground - 58 else ground - 36
            val r = 15 + ((time * 9f).toInt() + k) % 2
            for (dy in -r..r) for (dx in -r..r) {
                val d = dx * dx + dy * dy
                if (d <= r * r / 4) { if ((dx + dy) and 1 == 0) s.px(cx + dx, cy + dy, GLOW) }
                else if (d <= r * r && (dx and 1) == 0 && (dy and 1) == 0) s.px(cx + dx, cy + dy, GLOW)
            }
            s.rect(cx - 1, cy + 2, 3, 7, PxPal.MAROON); s.rect(cx - 2, cy + 1, 5, 2, PxPal.STEEL)
            val f = ((time * 10f).toInt() + k * 2) % 3
            s.rect(cx - 2, cy - 4, 5, 5, PxPal.ORANGE); s.rect(cx - 1, cy - 6 - f % 2, 3, 3, PxPal.ORANGE)
            s.rect(cx - 1, cy - 3, 3, 3, PxPal.YELLOW); s.px(cx - 1 + f, cy - 7, PxPal.YELLOW)
        }
        if (heaps) {
            if (!lair) heap(s, w / 8, 13, ground, time)
            heap(s, w / 2 - 20, 9, ground, time); heap(s, w - 34, 16, ground, time); heap(s, w * 5 / 8, 7, ground, time)
        }
        // Le sol dallé.
        s.rect(0, ground, w, h - ground, FLOOR)
        s.rect(0, ground, w, 1, EDGE)
        var x = 7
        while (x < w) { s.rect(x, ground + 1, 1, h - ground - 1, JOINT); x += 26 }
    }

    /** Un tas d'or au pied du mur, avec un éclat qui s'y promène. */
    private fun heap(s: PxScreen, cx: Int, r: Int, ground: Int, time: Float) {
        // Un dôme : sombre à sa base, des pièces claires semées dessus, un bord éclairé en haut.
        val rows = r * 3 / 5
        for (k in 0 until rows) {
            val half = (r * sqrt(1f - k * k / (rows * rows).toFloat())).roundToInt()
            val y = ground - 1 - k
            s.rect(cx - half, y, half * 2, 1, PxPal.ORANGE)
            var x = cx - half + (k * 3 + r) % 4
            while (x < cx + half - 1) { s.rect(x, y, 2, 1, PxPal.YELLOW); x += 4 }
            s.px(cx - half, y, PxPal.MAROON); s.px(cx + half - 1, y, PxPal.MAROON)
        }
        s.rect(cx - r / 3, ground - rows, r * 2 / 3, 1, PxPal.CREAM)
        val t = (time * 3f).toInt() + r
        s.px(cx - r / 2 + t * 5 % r, ground - 2 - t % (rows - 1), PxPal.WHITE)
    }
}

/**
 * L'ouverture d'un coffre de la boutique, en pixels : le coffre attend sur son estrade, tremble et s'ouvre, puis une
 * roulette en boucle en sort (24/11, sa demande) : des cartes, chacune avec son icône et la couleur de sa rareté,
 * jaillissent du coffre, montent vers le joueur où elles passent en grand, repartent au fond et retombent dans le
 * coffre. La boucle est vue de face, en profondeur (24/11 : sans biais) ; elle tourne très vite, ralentit et s'arrête sur le lot
 * gagné. Les cartes orange et rouges y sont rares, et en voir une ne promet rien : elles n'y sont que pour faire
 * espérer (souvent juste à côté du lot, [build]).
 * Pendant qu'elle tourne, des rayons blancs tournent derrière la carte de devant et montent en rareté jusqu'à celle du
 * lot (24/11, sa demande : [hint]) : on sent venir une belle pièce avant l'arrêt, sans savoir laquelle.
 * Puis le lot se montre comme avant : le faisceau, les étincelles, l'onde, les rayons (pour une épique seulement), la
 * salle qui s'assombrit, les flammes du pack, la pluie d'éclats, et l'effet propre à la rareté ([reveal]).
 * Rien d'Android ici : le banc d'essai s'en sert aussi.
 */
internal class RpgChestScene(private val art: RpgArt, lair: Boolean = true) {
    private val closed = art.mimic("closed").frames[0]
    /** Le couvercle et la caisse du coffre, séparés pour l'ouvrir. */
    private val lid = PxSprite(closed.w, LID, closed.px.copyOfRange(0, closed.w * LID))
    private val body = PxSprite(closed.w, closed.h - LID, closed.px.copyOfRange(closed.w * LID, closed.w * closed.h))
    private val ramps = Array(RpgArt.RARITY.size) { r -> PxPal.RAMPS.getValue(RpgArt.RARITY[r]).let { IntArray(4) { i -> PxPal.of(it[i]) } } }

    private var icon: PxSprite? = null
    private var rarity = 0
    /** Les leurres de la roulette (des dessins de pièces), et la bande de cartes : le dessin (-1 : le lot) et la rareté de chacune. */
    private var decoys: List<PxSprite> = emptyList()
    private var strip = IntArray(0)
    private var stripRarity = IntArray(0)
    /** La carte du lot, dans la bande : la roulette s'arrête quand elle passe devant. */
    private var win = 0
    /** La couche fine, posée par-dessus la scène quand [layered] ; elle porte la roulette et le contenu du coffre. */
    var fine: PxScreen? = null
        private set
    var layered = false
        private set
    /** Le dragon endormi de l'antre (null : pas de fichiers de décors, sur les bancs d'essai). */
    private val dragon = if (lair) art.lairDragon() else null
    /** Le décor de l'antre autour du dragon (giga pack) : le vitrail au mur, l'or, les crânes ; null sur les bancs d'essai. */
    private val window = if (lair) art.lairProp("window")?.frames?.get(0) else null
    /** Le sac fermé posé au sol, à droite de l'estrade. */
    private val sack = if (lair) art.lairProp("sack")?.frames?.get(0) else null
    /**
     * La couche de dessous, deux fois plus fine, posée sous la scène quand [backed] : le caveau agrandi et le dragon
     * couché dessus. La scène reste alors transparente là où elle ne dessine rien.
     */
    var back: PxScreen? = null
        private set
    var backed = false
        private set
    /** Secondes depuis l'achat du coffre montré, et depuis toujours (ce qui bouge sans arrêt). */
    private var time = 0f
    private var clock = 0f
    /** L'effet propre à chaque rareté, dessiné en code, qui part quand le couvercle saute ([reveal]). */
    private val vfx = PxVfx(16)
    private var revealFired = false
    /** Les feux d'artifice qui éclatent encore au-dessus d'une légendaire ou d'une mythique : quand part le prochain, combien sont partis. */
    private var nextBoom = 0f
    private var booms = 0

    /** La boule à paysage secouée (null : c'est un coffre) et l'aperçu du décor qu'elle donne, deux fois plus fin. */
    private var globe: PxAnim? = null
    private var view: PxSprite? = null

    /**
     * Une découverte du bestiaire (null : un coffre ou une boule) : les images du monstre au repos, rognées à leur
     * dessin commun, sa cadence, et si c'est un boss (il éclate en or).
     */
    private var beastFrames: Array<PxSprite>? = null
    private var beastFps = 8f
    private var beastBoss = false
    /**
     * Un compagnon qui sort de son œuf (28/11/2026) : les trois états de la coquille (intacte, fêlée, prête à éclater).
     * L'œuf tombe sur l'estrade, tremble et se fendille au lieu de l'ombre qui monte ; null : une découverte ordinaire.
     */
    private var beastEgg: Array<PxSprite>? = null

    /**
     * Le prix du coffre, écrit dans le décor sous l'estrade (29/11/2026, sa demande : l'interface épurée, la scène
     * sert de bouton) : une pièce d'or et le nombre, en rouge quand l'or manque. Null, ou sans [font] : rien.
     */
    var price: String? = null
    var priceOk = true
    var font: PxFont? = null

    /** Vrai tant que le coffre (ou la boule) n'a pas fini de montrer ce qu'il contient. */
    val busy: Boolean get() = when {
        beastFrames != null -> time < B_END
        globe != null -> time < G_END
        else -> icon != null && time < SHOW_AT + RISE
    }
    /** Vrai dès que la roulette s'est arrêtée sur le lot : l'écran peut dire son nom. */
    val revealed: Boolean get() = when {
        beastFrames != null -> time >= B_BURST
        globe != null -> time >= G_BURST + G_UNFOLD * .6f
        else -> icon != null && time >= SHOW_AT + .1f
    }

    /**
     * Un coffre vient d'être acheté : il contient [icon], de rareté [rarity] (rang dans RpgRarity). [decoys] : des
     * dessins de pièces pour les autres cartes de la roulette (sans eux, le lot y revient partout). [shares] : la part
     * de chaque rareté parmi ces cartes (les vraies chances du coffre ; pour le façonnage, sa seule rareté), sinon
     * [WEIGHTS].
     */
    fun show(icon: PxSprite, rarity: Int, decoys: List<PxSprite> = emptyList(), shares: FloatArray? = null) {
        this.icon = icon; this.rarity = rarity.coerceIn(0, ramps.size - 1); time = 0f; beastFrames = null
        this.decoys = decoys
        weights = shares?.takeIf { w -> w.size == WEIGHTS.size && w.sum() > 0f } ?: WEIGHTS
        build(kotlin.random.Random(System.nanoTime()))
        vfx.clear(); revealFired = false; globe = null; view = null
        nextBoom = BOOM_FIRST; booms = 0
    }

    /**
     * La bande de la roulette : des leurres au hasard, de plus en plus rares (orange et rouge presque jamais), puis le
     * lot. Une fois sur trois, quand le lot n'est pas déjà orange ou rouge, une de ces cartes-là se glisse juste à côté
     * de lui : elle passe tout près de la fenêtre et s'arrête à un cran, pour faire espérer.
     */
    /** La part de chaque rareté parmi les cartes de la roulette en cours ([show]). */
    private var weights = WEIGHTS

    private fun build(rnd: kotlin.random.Random) {
        win = WIN_MIN + rnd.nextInt(WIN_SPREAD)
        val n = win + 4
        strip = IntArray(n) { if (decoys.isEmpty()) -1 else rnd.nextInt(decoys.size) }
        strip[win] = -1
        val w = weights
        val total = w.sum()
        stripRarity = IntArray(n) {
            var x = rnd.nextFloat() * total
            var r = w.indexOfFirst { it > 0f }.coerceAtLeast(0)
            while (r < w.size - 1 && x >= w[r]) { x -= w[r]; r++ }
            // Jamais une rareté sans aucune chance (l'arrondi peut tomber sur le dernier cran).
            while (r > 0 && w[r] <= 0f) r--
            r
        }
        stripRarity[win] = rarity
        // L'orange ou la rouge qui frôle le lot : seulement si elle pouvait vraiment sortir.
        val teases = intArrayOf(4, 5).filter { it < w.size && w[it] > 0f }
        if (rarity < 4 && teases.isNotEmpty() && rnd.nextFloat() < TEASE)
            stripRarity[win + if (rnd.nextBoolean()) 1 else -1] = if (teases.size > 1 && rnd.nextFloat() < .25f) 5 else teases[0]
    }

    /**
     * Une boule à paysage ([globe], dessinée fin) est secouée : elle tombe sur l'estrade, tremble de plus en plus fort
     * sous sa neige, éclate dans un éclair, et le décor gagné ([view], son aperçu deux fois plus fin) se déplie dans
     * un cadre doré, sous la neige qui continue de tomber.
     */
    fun showGlobe(globe: PxAnim, view: PxSprite) {
        icon = null; this.globe = globe; this.view = view; time = 0f; beastFrames = null
        vfx.clear(); revealFired = false
    }

    /**
     * Une découverte du bestiaire (27/11/2026) : l'ombre du monstre monte de l'estrade, tremble de plus en plus fort,
     * éclate, et il apparaît dans ses couleurs, au repos, sous des rayons qui tournent ([boss] : tout en or).
     * [frames] : son repos ; [fps] : sa cadence.
     */
    fun showBeast(frames: Array<PxSprite>, fps: Float, boss: Boolean, egg: Array<PxSprite>? = null) {
        icon = null; globe = null; view = null
        beastFrames = trimmed(frames); beastFps = fps; beastBoss = boss; beastEgg = egg
        time = 0f; vfx.clear(); revealFired = false
    }

    /** Les images rognées à leur rectangle commun (les dessins des packs ont de grandes marges) : il ne bouge pas d'une image à l'autre. */
    private fun trimmed(frames: Array<PxSprite>): Array<PxSprite> {
        var x0 = Int.MAX_VALUE; var y0 = Int.MAX_VALUE; var x1 = -1; var y1 = -1
        for (f in frames) {
            val px = f.px
            for (y in 0 until f.h) for (x in 0 until f.w) if (px[y * f.w + x] ushr 24 != 0) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
            }
        }
        if (x1 < 0) return frames
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        return Array(frames.size) { i ->
            val f = frames[i]; val src = f.px
            PxSprite(w, h, IntArray(w * h) { k ->
                val sx = x0 + k % w; val sy = y0 + k / w
                if (sx < f.w && sy < f.h) src[sy * f.w + sx] else 0
            })
        }
    }

    /** Le joueur ne veut pas attendre : le contenu est tout de suite là. */
    fun skip() {
        if (!busy) return
        // Un toucher pendant que la roulette tourne l'arrête sur le lot ; un second passe le reste.
        time = if (beastFrames != null) B_END else if (globe != null) G_END else if (time < LOCK_AT) LOCK_AT else SHOW_AT + RISE
    }

    /** Les effets de PxVfx sont faits pour les combats, très brefs : ici ils passent au ralenti ([VFX_PACE]), pour qu'on les voie. */
    fun step(dt: Float) { time += dt; clock += dt; vfx.update(dt * VFX_PACE) }

    /**
     * Le couvercle saute : un bouquet d'effets qui grossit avec la rareté (25/11, sa demande : que la scène éclate de
     * formes, de couleurs et de lumière). Commune, de la poussière ; peu commune, des scintillements et des bulles ;
     * rare, un éclat de glace et des losanges ; épique, un cercle magique, des spirales et des étoiles ; légendaire,
     * l'étoile d'or, une boule de feu, des confettis et des feux d'artifice ; mythique, tout cela en rubis, avec une nova
     * et des cœurs. [mouth] : la gueule du coffre ; [top] : où la pièce flotte.
     */
    private fun reveal(cx: Float, mouth: Float, top: Float, foot: Float) {
        val at = mouth - 4f
        val fx = FX[rarity]
        when (rarity) {
            0 -> { vfx.puff(cx, at, PxRamps.STEEL, 1.3f); vfx.twinkle(cx, top, PxRamps.STEEL, .9f, delay = .1f) }
            1 -> {
                vfx.twinkle(cx, top, fx, 1.4f); vfx.ripple(cx, foot, fx, 1.6f)
                vfx.bubbles(cx, at, fx, PxVfx.CIRCLE, 1.1f, 9, delay = .08f)
            }
            2 -> {
                vfx.impact(cx, at, fx, 2.4f, dir = 0); vfx.ripple(cx, foot, fx, 2f)
                vfx.bubbles(cx, at, fx, PxVfx.DIAMOND, 1.2f, 12, delay = .05f); vfx.twinkle(cx, top, fx, 1.6f, delay = .2f)
            }
            3 -> {
                vfx.sigil(cx, top, fx, 1.2f); vfx.spiral(cx, top, fx, 1.7f, arms = 4)
                vfx.impact(cx, at, fx, 2.2f, dir = 0); vfx.bubbles(cx, at, fx, PxVfx.STAR, 1.3f, 14, delay = .1f)
                vfx.twinkle(cx, top, PxRamps.ICE, 1.8f, delay = .35f)
            }
            4 -> {
                vfx.crit(cx, top, fx, 1.9f, dir = 0, rays = false); vfx.blast(cx, at, PxVfx.HOT, 1.7f)
                vfx.spiral(cx, top, PxVfx.HOT, 1.9f, arms = 5, turn = -1, delay = .1f)
                vfx.confetti(cx, at, 1.1f, delay = .12f); vfx.bubbles(cx, at, fx, PxVfx.STAR, 1.4f, 16, delay = .15f)
                vfx.firework(cx - 46f, top - 6f, fx, .85f, delay = .3f); vfx.firework(cx + 48f, top - 10f, PxVfx.HOT, .85f, delay = .55f)
            }
            else -> {
                vfx.blast(cx, at, RUBY, 2.4f); vfx.crit(cx, top, RUBY, 1.7f, dir = 0, delay = .06f, rays = false)
                vfx.nova(cx, top, PxVfx.NEON, 1.6f, delay = .12f); vfx.spiral(cx, top, RUBY, 2.2f, arms = 6, delay = .1f)
                vfx.confetti(cx, at, 1.4f, delay = .1f); vfx.bubbles(cx, at, PxRamps.ROSE, PxVfx.HEART, 1.5f, 16, delay = .15f)
                vfx.firework(cx - 50f, top - 8f, RUBY, .9f, delay = .25f); vfx.firework(cx + 50f, top - 12f, PxVfx.GOLD, .9f, delay = .45f)
                vfx.firework(cx, top - 22f, PxVfx.NEON, .8f, delay = .7f); vfx.twinkle(cx, top, PxVfx.GOLD, 2f, delay = .4f)
            }
        }
    }

    /**
     * Au-dessus d'une légendaire ou d'une mythique, des feux d'artifice continuent d'éclater çà et là pendant
     * [BOOM_UNTIL] secondes, chacun d'une couleur, sans jamais toucher la pièce.
     */
    private fun fireworks(w: Int, ix: Float, out: Float) {
        if (rarity < 4) return
        while (out >= nextBoom && nextBoom < BOOM_UNTIL) {
            val i = booms++
            val side = if (i and 1 == 0) -1f else 1f
            val x = ix + side * (34f + rnd(i, 61) * (w / 2f - 46f))
            val y = 10f + rnd(i, 62) * 26f
            val colors = if (rarity >= 5) BOOM_MYTHIC else BOOM_LEGEND
            vfx.firework(x, y, colors[i % colors.size], .65f + rnd(i, 63) * .3f)
            nextBoom += (if (rarity >= 5) .55f else .8f) + rnd(i, 64) * .35f
        }
    }

    /**
     * La salle s'éclaire de la couleur de ce qui sort du coffre : pendant la roulette, d'une lueur douce à la couleur de
     * la carte qui passe devant ; au lot, d'un éclat qui retombe en une lumière qui respire, plus forte et plus large
     * avec la rareté. Elle se pose sur la couche de dessous (le caveau et le dragon), ou sur la scène sans elle.
     */
    private fun roomLight(s: PxScreen, cx: Int, ground: Int) {
        val k = RpgArt.ZOMBIE_FINE
        val mouth = ground - 2 - 11
        val iy = (mouth * k - REEL_R) / k
        var color = 0; var strength = 0f; var rad = 0f; var y = iy
        val g = globe
        if (g != null) {
            if (time < G_BURST) return
            val u = time - G_BURST
            color = ICE[4]; y = (ground - 2 - g.restH / (2 * k)).toFloat()
            strength = .3f + .05f * sin(clock * 2f) + .9f * (1f - u / .6f).coerceAtLeast(0f); rad = 80f
        } else {
            if (icon == null || time < SPIN_AT) return
            val out = time - SHOW_AT
            if (out < 0f) {
                val front = stripRarity[reelAt(time).roundToInt().coerceIn(0, stripRarity.size - 1)]
                color = FX[front][4]; strength = .2f; rad = 48f
            } else {
                val r = rarity
                color = FX[r][if (r == 0) 3 else 4]
                val burst = (1f - out / LIGHT_BURST).coerceAtLeast(0f)
                strength = .16f + .07f * r + .05f * (1 + r / 2) * sin(clock * 1.8f) + (.3f + .18f * r) * burst * burst
                rad = 46f + 11f * r + 30f * burst
            }
        }
        val under = back
        if (backed && under != null) glow(under, cx * 2f, y * 2f, rad * 2f, color, strength)
        else glow(s, cx.toFloat(), y, rad, color, strength)
    }

    /**
     * Ajoute à [t] la lumière [color] autour de ([cx], [cy]) jusqu'à [rad] pixels : forte au milieu, nulle au bord,
     * par crans tramés (pas de dégradé lisse sur des pixels). Les pixels vides ne sont pas touchés.
     */
    private fun glow(t: PxScreen, cx: Float, cy: Float, rad: Float, color: Int, strength: Float) {
        if (strength <= 0f || rad < 2f) return
        val cr = (color shr 16) and 0xFF; val cg = (color shr 8) and 0xFF; val cb = color and 0xFF
        val x0 = maxOf(0, (cx - rad).toInt()); val x1 = minOf(t.w - 1, (cx + rad).toInt())
        val y0 = maxOf(0, (cy - rad).toInt()); val y1 = minOf(t.h - 1, (cy + rad).toInt())
        val inv = 1f / (rad * rad)
        val buf = t.buf
        for (y in y0..y1) {
            val dy = y + .5f - cy; val dy2 = dy * dy; val row = y * t.w
            for (x in x0..x1) {
                val dx = x + .5f - cx
                val q = (dx * dx + dy2) * inv
                if (q >= 1f) continue
                val at = row + x
                val c = buf[at]
                if (c ushr 24 == 0) continue
                val f = (1f - q) * (1f - q) * strength
                val lv = (f * GLOW_STEPS + BAYER[(y and 3) * 4 + (x and 3)]).toInt()
                if (lv <= 0) continue
                val a = minOf(lv, GLOW_STEPS + 2) * 256 / GLOW_STEPS
                val r = minOf(255, ((c shr 16) and 0xFF) + (cr * a shr 8))
                val gg = minOf(255, ((c shr 8) and 0xFF) + (cg * a shr 8))
                val b = minOf(255, (c and 0xFF) + (cb * a shr 8))
                buf[at] = (c and (0xFF shl 24)) or (r shl 16) or (gg shl 8) or b
            }
        }
    }

    /** Un nombre entre 0 et 1, toujours le même pour le même grain : chaque étincelle garde sa route. */
    private fun rnd(i: Int, salt: Int): Float {
        var x = i * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        return ((x xor (x ushr 16)) and 0xFFFF) / 65536f
    }

    fun draw(s: PxScreen) {
        val w = s.w; val h = s.h
        layered = false
        val ground = h - 14
        val cx = w / 2
        val foot = ground - 2
        RpgVault.draw(s, w, h, ground, clock, dragon != null, heaps = dragon == null)
        backed = false
        dragon?.let { lair(s, it, cx, ground) }
        roomLight(s, cx, ground)
        globe?.let { g -> view?.let { v -> drawGlobe(s, g, v, cx, ground); return } }
        beastFrames?.let { drawBeast(s, it, cx, ground); return }
        val shown = icon
        val r = rarity
        val ramp = ramps[r]
        val out = time - SHOW_AT
        // Pas de voile tramé sur le décor pendant la roulette ni après (25/11, sa demande : il cachait la tête du dragon).
        // L'estrade.
        s.rect(cx - 26, ground - 2, 52, 3, STAND_TOP); s.rect(cx - 26, ground - 2, 52, 1, STAND_EDGE)
        s.rect(cx - 24, ground + 1, 48, 3, STAND_SIDE)
        if (!busy) priceTag(s, cx, ground)
        if (shown == null) {
            chest(s, cx, foot, 0f, 0)
            // Fermé, il attend : un éclat se promène sur sa ferrure.
            val t = (clock * 2f).toInt()
            if (t % 3 == 0) s.px(cx - 10 + t * 7 % 21, foot - 10, PxPal.WHITE)
            return
        }
        val mouth = foot - 11
        val k = RpgArt.ZOMBIE_FINE
        if (time < SHAKE) {
            // Il tremble un instant, sans rien laisser filtrer : c'est la roulette qui fera durer le suspense.
            val beat = (time * 18f).toInt()
            val dx = if (time < SHAKE * .3f) 0 else if (beat and 1 == 0) -1 else 1
            chest(s, cx + dx, foot, 0f, 0)
            return
        }
        val f = fineLayer(w, h)
        val cxF = (cx * k).toFloat()
        val mouthF = (mouth * k).toFloat()
        if (time < SPIN_AT) {
            // Le couvercle saute.
            chest(s, cx, foot, ((time - SHAKE) / OPEN).coerceIn(0f, 1f), INSIDE_GLOW)
            return
        }
        if (out < 0f) {
            // La roulette : le dedans du coffre prend la couleur de la carte qui passe devant.
            val p = reelAt(time)
            val front = stripRarity[p.roundToInt().coerceIn(0, stripRarity.size - 1)]
            hint(s, cx.toFloat(), (mouth * k - REEL_R) / k, ((time - SPIN_AT) / .3f).coerceIn(0f, 1f))
            chest(s, cx, foot, 1f, ramps[front][if (front == 0) 1 else 3])
            s.shade(cx - 13, mouth - 3, 26, 4, ramps[front][2], 1)
            reel(f, p, ((time - LOCK_AT) / LOCK).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }, cxF, mouthF)
            return
        }
        // Le lot, arrêté devant, au milieu : tout ce qui sort du coffre pour lui.
        // Une légendaire ou une mythique secoue le coffre une demi-seconde : une secousse d'une douzaine d'allers-retours
        // par seconde qui s'amortit (avant : 40 par seconde, un tremblement qui filait sur l'écran à 120 Hz).
        val jolt = if (r >= 4 && out < JOLT) (sin(out * 75f) * 1.8f * (1f - out / JOLT)).roundToInt() else 0
        val bob = sin(clock * 2.6f) * 1.5f * (out / RISE).coerceIn(0f, 1f)
        val ix = cx.toFloat() + jolt
        val iy = (mouth * k - REEL_R) / k + bob
        val fx = FX[r]
        // Les rayons de la roulette rentrent dans la carte pendant que le lot se montre.
        if (out < HINT_FADE) hint(s, ix, iy, 1f - out / HINT_FADE)
        beam(s, cx + jolt, mouth, r, ramp, out)
        if (r >= 3) rays(s, ix, iy, r, fx, out)
        // Plus de flammes du pack autour du coffre (25/11, sa demande : deux taches sur les côtés) : une tornade de
        // formes tourne autour de lui, celles de derrière avant lui, celles de devant après.
        if (r >= 4) PxVfx.whirl(s, (cx + jolt).toFloat(), foot.toFloat(), 22f, 34f, clock, 0x51A7 + r, fx, WHIRL[r - 4], 9 + 3 * (r - 4), front = false, size = 1.6f, speed = .45f)
        chest(s, cx + jolt, foot, 1f, ramp[if (r == 0) 1 else 3])
        if (r >= 4) PxVfx.whirl(s, (cx + jolt).toFloat(), foot.toFloat(), 22f, 34f, clock, 0x51A7 + r, fx, WHIRL[r - 4], 9 + 3 * (r - 4), front = true, size = 1.6f, speed = .45f)
        if (!revealFired) { revealFired = true; reveal(ix, mouth.toFloat(), iy, foot.toFloat()) }
        fireworks(w, ix, out)
        sparks(s, cx + jolt, mouth, r, ramp, out)
        // Des formes qui montent sans fin de la gueule du coffre, de plus en plus nombreuses avec la rareté.
        if (r >= 1) PxVfx.motes(s, cx.toFloat(), mouth.toFloat(), 26f, 50f + 8f * r, clock, 0x3C11 + r, fx, MOTE[r], 3 + 3 * r, size = 1.2f + .15f * r, rise = .55f)
        rings(s, ix, iy, r, ramp, out + RISE * .5f)
        // Des formes en orbite autour de la carte : celles de derrière passent sous le disque.
        val orbits = if (r >= 2) 4 + 2 * (r - 2) else 0
        if (orbits > 0) PxVfx.orbit(s, ix, iy, HALO + 9f, 7f, clock, fx, ORBIT[r], orbits, front = false, size = 2.2f, speed = .35f, tilt = -.12f, bob = 1.5f)
        if (r >= 5) PxVfx.orbit(s, ix, iy, HALO + 15f, 11f, -clock * .8f, PxRamps.ROSE, PxVfx.HEART, 5, front = false, size = 2.4f, speed = .35f, tilt = .1f)
        // Un disque sombre derrière la carte, cerclé de sa couleur : elle se lit sur n'importe quel mur.
        s.disc(ix, iy, HALO, HALO_COLOR)
        s.ring(ix, iy, HALO + 1f, ramp[1]); s.ring(ix, iy, HALO + 2f, ramp[2], dotted = r < 2)
        if (orbits > 0) PxVfx.orbit(s, ix, iy, HALO + 9f, 7f, clock, fx, ORBIT[r], orbits, front = true, size = 2.2f, speed = .35f, tilt = -.12f, bob = 1.5f)
        if (r >= 5) PxVfx.orbit(s, ix, iy, HALO + 15f, 11f, -clock * .8f, PxRamps.ROSE, PxVfx.HEART, 5, front = true, size = 2.4f, speed = .35f, tilt = .1f)
        // Les effets du lot passent devant le disque (la carte, sur la couche fine, reste au-dessus de tout).
        vfx.draw(s)
        // Elle s'éclaire de blanc un instant, d'autant plus qu'elle est rare.
        val glare = if (r >= 1 && out < GLARE) (1f - out / GLARE) * (.3f + .14f * r) else 0f
        // Sans sa case : l'icône seule sur le disque (24/11, sa demande).
        card(f, shown, r, ix * k, iy * k, 1f, 1f + glare, f.h.toFloat(), plate = false)
        if (r >= 2) PxVfx.glints(s, ix, iy, 70f + 10f * r, 56f, clock, 0x2B7E15 + r, fx, 2 + 2 * r, size = 3f + .3f * r, rate = .8f)
        // Une pluie de pièces d'or pour une légendaire, et d'éclats de rubis en plus pour une mythique.
        if (r >= 4) PxVfx.motes(s, w / 2f, ground.toFloat(), w.toFloat(), ground.toFloat(), clock, 0x7A3 + r, PxVfx.GOLD, PxVfx.COIN, 8 + 4 * (r - 4), size = 1.8f, rise = .35f, sway = 2f, fall = true)
        if (r >= 5) rain(s, w, ground, ramp)
        flash(s, r, out)
    }

    /**
     * L'éclair blanc du lot, d'autant plus fort qu'il est rare : un instant de blanc plein pour une légendaire ou une
     * mythique, puis un voile blanc tramé qui se retire en trois crans, sur [FLASH] secondes.
     */
    private fun flash(s: PxScreen, r: Int, out: Float) {
        if (r < 3 || out >= FLASH) return
        if (r >= 4 && out < FLASH_FULL) { s.rect(0, 0, s.w, s.h, PxPal.WHITE); return }
        val left = 1f - out / FLASH
        val level = if (r >= 4) (left * 3.6f).toInt() + 1 else (left * 2.4f).toInt() + 1
        s.shade(0, 0, s.w, s.h, PxPal.WHITE, level.coerceIn(1, 3))
    }

    /** Où en est la bande à l'instant [t] : le rang (non entier) de la carte qui passe devant. Vite au départ, puis de plus en plus lent. */
    private fun reelAt(t: Float): Float {
        val x = ((t - SPIN_AT) / SPIN).coerceIn(0f, 1f)
        val e = 1f - (1f - x).let { it * it * it * it }
        return REEL_START + (win - REEL_START) * e
    }

    /**
     * La roulette sur la couche fine [f] : une boucle verticale qui sort de la gueule du coffre ([mouthF]), passe
     * devant (en grand), monte, repart au fond et retombe dedans. Vue de face ([YAW] à 0, sa demande), en perspective. [p] : la carte qui est devant ; [lock] de 0 à 1 : le lot arrêté glisse au milieu, les
     * autres cartes rentrent dans le coffre.
     */
    private fun reel(f: PxScreen, p: Float, lock: Float, cxF: Float, mouthF: Float) {
        val step = 6.2831855f / CARDS
        val sinY = sin(YAW); val cosY = cos(YAW)
        val front = DEPTH / (DEPTH - REEL_R * cosY)
        val cy = mouthF - REEL_R
        val first = maxOf(0, kotlin.math.ceil(p - (1.5f * 3.1416f + step * .6f) / step).toInt())
        val last = minOf(strip.size - 1, kotlin.math.floor(p + (.5f * 3.1416f + step * .6f) / step).toInt())
        val n = (last - first + 1).coerceAtLeast(0)
        if (n == 0) return
        val xs = FloatArray(n); val ys = FloatArray(n); val qs = FloatArray(n); val ls = FloatArray(n); val zs = FloatArray(n)
        val order = arrayOfNulls<Int>(n)
        for (j in 0 until n) {
            val i = first + j
            val a = (p - i) * step
            val z = REEL_R * cos(a); val y = REEL_R * sin(a)
            val zz = z * cosY
            val sc = DEPTH / (DEPTH - zz)
            var x = cxF + z * sinY * sc
            var yy = cy - y * sc
            var q = sc / front
            if (lock > 0f) {
                if (i == win) x += (cxF - x) * lock
                else { x += (cxF - x) * lock; yy += (mouthF + 12f - yy) * lock; q *= 1f - .5f * lock }
            }
            xs[j] = x; ys[j] = yy; qs[j] = q; zs[j] = zz
            // Au fond, les cartes s'assombrissent.
            ls[j] = .38f + .62f * ((zz / (REEL_R * cosY) + 1f) * .5f)
            order[j] = j
        }
        order.sortBy { zs[it!!] }
        for (o in order) {
            val j = o!!
            val i = first + j
            val sp = if (strip[i] < 0) icon ?: continue else decoys[strip[i]]
            // Le lot s'éclaire un instant quand il se fixe.
            val tick = if (i == win && lock > 0f) (1f - lock) * .6f else 0f
            card(f, sp, stripRarity[i], xs[j], ys[j], qs[j], ls[j] + tick, mouthF + 1f)
        }
        // Deux flèches dorées encadrent la place de devant, où la roulette s'arrête.
        if (lock < 1f) {
            val fx = cxF + REEL_R * sinY * front
            val half = CARD / 2f + 5f
            val c = if (lock > 0f && (lock * 10f).toInt() and 1 == 0) PxPal.WHITE else FRAME_GOLD
            for (side in intArrayOf(-1, 1)) for (d in 0 until 5) {
                val x = (fx + side * (half + d)).roundToInt()
                f.rect(x, (cy - d).roundToInt(), 1, d * 2 + 1, c)
            }
        }
    }

    /**
     * Une carte de la roulette, au milieu en ([x], [y]) sur la couche fine : une plaque à la couleur de la rareté [r],
     * l'icône [sp] dessus. [q] : sa taille (1 : devant) ; [light] : sous 1, plus sombre, au-dessus, vers le blanc ;
     * rien n'est dessiné sous la ligne [clip] (la gueule du coffre). [plate] faux : l'icône seule, sans la plaque.
     */
    private fun card(f: PxScreen, sp: PxSprite, r: Int, x: Float, y: Float, q: Float, light: Float, clip: Float, plate: Boolean = true) {
        val ramp = ramps[r]
        val side = (CARD * q).roundToInt()
        if (side < 4) return
        val x0 = (x - side / 2f).roundToInt(); val y0 = (y - side / 2f).roundToInt()
        val maxY = minOf(f.h - 1, clip.toInt())
        val corner = maxOf(1, side / 9)
        val border = maxOf(1, side / 16)
        val edge = tone(ramp[2], light); val inner = tone(ramp[0], light * .55f); val shine = tone(ramp[3], light)
        if (plate) for (dy in 0 until side) {
            val py = y0 + dy
            if (py < 0 || py > maxY) continue
            val cutY = if (dy < corner) corner - dy else if (dy >= side - corner) dy - (side - corner - 1) else 0
            for (dx in cutY until side - cutY) {
                val px = x0 + dx
                if (px !in 0 until f.w) continue
                val rim = dx < border || dx >= side - border || dy < border || dy >= side - border
                f.buf[py * f.w + px] = if (rim) edge else if (dy < border * 2) shine else inner
            }
        }
        // L'icône : un nombre entier de pixels par point quand la carte est devant, pour rester nette.
        val m = maxOf(sp.w, sp.h)
        val unit = maxOf(1, (ICON / m.toFloat()).toInt()) * q
        val iw = (sp.w * unit).roundToInt(); val ih = (sp.h * unit).roundToInt()
        val ix0 = (x - iw / 2f).roundToInt(); val iy0 = (y - ih / 2f).roundToInt()
        val px = sp.px
        for (dy in 0 until ih) {
            val py = iy0 + dy
            if (py < 0 || py > maxY) continue
            val row = minOf(sp.h - 1, (dy / unit).toInt()) * sp.w
            for (dx in 0 until iw) {
                val c = px[row + minOf(sp.w - 1, (dx / unit).toInt())]
                if (c ushr 24 == 0) continue
                val fx = ix0 + dx
                if (fx in 0 until f.w) f.buf[py * f.w + fx] = tone(c, light)
            }
        }
    }

    /** Une couleur assombrie ([l] sous 1) ou éclaircie vers le blanc (au-dessus). */
    private fun tone(c: Int, l: Float): Int {
        if (l == 1f) return c or (0xFF shl 24)
        var r = (c shr 16) and 0xFF; var g = (c shr 8) and 0xFF; var b = c and 0xFF
        if (l < 1f) { r = (r * l).toInt(); g = (g * l).toInt(); b = (b * l).toInt() }
        else { val t = (l - 1f).coerceAtMost(1f); r += ((255 - r) * t).toInt(); g += ((255 - g) * t).toInt(); b += ((255 - b) * t).toInt() }
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** La couche fine, à la taille de la scène, vidée. */
    private fun fineLayer(w: Int, h: Int, k: Int = RpgArt.ZOMBIE_FINE): PxScreen {
        val f = fine?.takeIf { it.w == w * k && it.h == h * k } ?: PxScreen(w * k, h * k, h * k).also { fine = it }
        f.clear(0)
        layered = true
        return f
    }

    /** La boule à paysage, de sa chute à l'aperçu du décor gagné (voir [showGlobe]). Elle se peint sur la couche fine. */
    private fun drawGlobe(s: PxScreen, g: PxAnim, v: PxSprite, cx: Int, ground: Int) {
        val w = s.w; val h = s.h
        val k = RpgArt.ZOMBIE_FINE
        val t = time
        val foot = ground - 2
        // L'estrade, sans coffre.
        s.rect(cx - 26, ground - 2, 52, 3, STAND_TOP); s.rect(cx - 26, ground - 2, 52, 1, STAND_EDGE)
        s.rect(cx - 24, ground + 1, 48, 3, STAND_SIDE)
        val f = fineLayer(w, h)
        val mid = (foot - g.restH / (2 * k)).toFloat()
        if (t < G_BURST) {
            // Pas de voile tramé sur la salle (25/11, sa demande).
            val k2 = ((t - G_DROP) / G_SHAKE).coerceIn(0f, 1f)
            // Elle tombe et rebondit sur l'estrade, puis tremble, de plus en plus fort.
            val drop = (t / G_DROP).coerceIn(0f, 1f)
            val fall = if (drop < 1f) (1f - drop) * (1f - drop) * -70f else 0f
            val bounce = if (t in G_DROP..G_DROP + .18f) -sin((t - G_DROP) / .18f * 3.1416f) * 4f else 0f
            val amp = if (t < G_DROP + .15f) 0f else 1f + 6f * k2 * k2
            val dx = (sin(t * (24f + 30f * k2)) * amp).roundToInt()
            // La neige tourbillonne plus vite à mesure qu'on la secoue.
            val fps = 8f + 34f * k2
            val frame = g.frames[((clock * fps).toInt()) % g.frames.size]
            val glow = if (k2 > .7f && (t * 18f).toInt() % 3 == 0) PxPal.WHITE else 0
            g.put(f, frame, cx * k + dx, (foot * k + fall + bounce).roundToInt(), glow)
            // Des éclats glacés tournent autour d'elle, toujours plus nombreux.
            val n = (k2 * 18f).toInt()
            for (i in 0 until n) {
                val a = clock * (2.2f + rnd(i, 21)) + i * 2.4f
                val r = 16f + rnd(i, 22) * 8f + (1f - k2) * 6f
                s.px((cx + cos(a) * r).roundToInt(), (mid + sin(a) * r * .8f).roundToInt(), ICE[2 + i % 4])
            }
            return
        }
        // L'éclat : un éclair blanc, la boule vole en flocons, puis le décor se déplie depuis son centre.
        if (!revealFired) {
            revealFired = true
            vfx.twinkle(cx.toFloat(), mid, ICE, 1.6f)
            vfx.impact(cx.toFloat(), mid, ICE, 2.4f, dir = 0)
            vfx.bubbles(cx.toFloat(), mid, ICE, PxVfx.STAR, 1.2f, 14)
        }
        val u = t - G_BURST
        val open = (u / G_UNFOLD).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
        // Des rayons pâles tournent derrière le cadre.
        if (open >= 1f) for (i in 0 until 10) {
            val a = i * .6283f + clock * .3f
            val c = cos(a); val si = sin(a)
            s.line(cx, mid.roundToInt(), (cx + c * w).roundToInt(), (mid + si * w).roundToInt(), if (i and 1 == 0) ICE[2] else ICE[1])
        }
        vfx.draw(s)
        // Le cadre : il grandit depuis le milieu de la boule jusqu'à la taille de l'aperçu (ou de la scène, si elle est plus petite).
        val fw = minOf(v.w, f.w - 8); val fh = minOf(v.h, f.h - 8)
        val ww = (fw * open).roundToInt(); val hh = (fh * (.15f + .85f * open)).roundToInt()
        val fcx = cx * k; val fcy = (f.h - 8) / 2 + 4
        if (ww > 2) {
            val x0 = fcx - ww / 2; val y0 = fcy - hh / 2
            f.rect(x0 - 3, y0 - 3, ww + 6, hh + 6, FRAME_DARK)
            f.rect(x0 - 2, y0 - 2, ww + 4, hh + 4, FRAME_GOLD)
            f.rect(x0 - 1, y0 - 1, ww + 2, hh + 2, FRAME_DARK)
            // L'aperçu, rogné au cadre : on en voit le milieu tant qu'il se déplie.
            val sx = (v.w - ww) / 2; val sy = (v.h - hh) / 2
            for (y in 0 until hh) {
                val fy = y0 + y
                if (fy !in 0 until f.h) continue
                val row = (sy + y) * v.w + sx
                for (x in 0 until ww) { val fx = x0 + x; if (fx in 0 until f.w) f.buf[fy * f.w + fx] = v.px[row + x] }
            }
            // Un éclat de lumière glisse sur le cadre doré.
            val glint = ((clock * 60f).toInt() % (2 * (ww + hh))).let { if (it < ww) it else -1 }
            if (glint >= 0) f.rect(x0 + glint, y0 - 2, 3, 1, PxPal.WHITE)
        }
        if (u < G_FLASH) f.rect(0, 0, f.w, f.h, PxPal.WHITE)
        // La neige tombe sur tout, cadre compris.
        snow(f, open)
    }

    /** La découverte du bestiaire, de l'ombre qui tremble au monstre dans ses couleurs (voir [showBeast]). Sur la couche fine. */
    private fun drawBeast(s: PxScreen, frames: Array<PxSprite>, cx: Int, ground: Int) {
        val w = s.w; val h = s.h
        val t = time
        s.rect(cx - 26, ground - 2, 52, 3, STAND_TOP); s.rect(cx - 26, ground - 2, 52, 1, STAND_EDGE)
        s.rect(cx - 24, ground + 1, 48, 3, STAND_SIDE)
        val first = frames[0]
        // À peu près les deux tiers de la scène, le dessin intact : la finesse de la couche (1 à 4) et un agrandissement
        // entier, le couple qui s'en approche le plus sans dépasser (28/11/2026 : un grand dessin, comme le griffon,
        // restait à 1 sur la couche 2, à moitié de la place).
        var k = 4; var z = 1; var best = -1f
        for (g in 1..4) {
            val most = minOf(h * g * 62 / 100 / first.h, w * g * 60 / 100 / first.w)
            if (most >= 1 && most.toFloat() / g > best) { best = most.toFloat() / g; k = g; z = most }
        }
        val f = fineLayer(w, h, k)
        val foot = (ground - 2) * k
        val mid = (ground - 2) - first.h * z / (2f * k)
        val ramp = if (beastBoss || beastEgg != null) PxVfx.GOLD else ICE
        if (t < B_BURST) {
            val rise = (t / B_RISE).coerceIn(0f, 1f)
            val k2 = ((t - B_RISE) / (B_BURST - B_RISE)).coerceIn(0f, 1f)
            val amp = if (t < B_RISE) 0f else 1f + 5f * k2 * k2
            val dx = (sin(t * (22f + 30f * k2)) * amp).roundToInt()
            val shell = beastEgg
            if (shell != null) {
                // L'œuf tombe et rebondit sur l'estrade, puis tremble et se fendille de plus en plus.
                val egg = shell[if (k2 > .7f) 2 else if (k2 > .35f) 1 else 0]
                val ez = maxOf(1, h * k * 30 / 100 / egg.h)
                val fall = if (rise < 1f) ((1f - rise) * (1f - rise) * -60f * k).roundToInt() else 0
                val bounce = if (t in B_RISE..B_RISE + .18f) (-sin((t - B_RISE) / .18f * 3.1416f) * 3f * k).roundToInt() else 0
                put(f, egg, ez, cx * k + dx, foot + fall + bounce, if (k2 > .8f && (t * 18f).toInt() % 3 == 0) PxPal.WHITE else 0)
            } else {
                val sink = ((1f - rise) * (1f - rise) * first.h * z * .5f).roundToInt()
                put(f, first, z, cx * k + dx, foot + sink, SHADOW)
            }
            val n = (k2 * 16f).toInt()
            for (i in 0 until n) {
                val a = clock * (2.2f + rnd(i, 21)) + i * 2.4f
                val r = 18f + rnd(i, 22) * 10f + (1f - k2) * 6f
                s.px((cx + cos(a) * r * 1.3f).roundToInt(), (mid + sin(a) * r * .8f).roundToInt(), ramp[2 + i % 4])
            }
            return
        }
        if (!revealFired) {
            revealFired = true
            vfx.twinkle(cx.toFloat(), mid, ramp, 1.6f)
            vfx.impact(cx.toFloat(), mid, ramp, 2.4f, dir = 0)
            vfx.bubbles(cx.toFloat(), mid, ramp, PxVfx.STAR, 1.2f, 14)
            if (beastBoss) { vfx.firework(cx - 30f, mid - 20f, PxVfx.GOLD, 1.2f, .2f); vfx.firework(cx + 30f, mid - 16f, PxVfx.HOT, 1.2f, .5f) }
        }
        val u = t - B_BURST
        for (i in 0 until 12) {
            val a = i * .5236f + clock * .25f
            s.line(cx, mid.roundToInt(), (cx + cos(a) * w).roundToInt(), (mid + sin(a) * w).roundToInt(), if (i and 1 == 0) ramp[2] else ramp[1])
        }
        vfx.draw(s)
        val frame = frames[((clock * beastFps).toInt()) % frames.size]
        put(f, frame, z, cx * k, foot, if (u < B_FLASH) PxPal.WHITE else 0)
        PxVfx.glints(s, cx.toFloat(), mid, 80f, 56f, clock, 0x2B7E1A, ramp, 6, size = 3f, rate = .8f)
    }

    /** Pose [frame] agrandie [z] fois, centrée en [cx], les pieds en [foot] ; [solid] : tout d'une couleur (l'ombre, l'éclair). */
    private fun put(f: PxScreen, frame: PxSprite, z: Int, cx: Int, foot: Int, solid: Int) {
        val x0 = cx - frame.w * z / 2; val y0 = foot - frame.h * z
        val px = frame.px
        for (y in 0 until frame.h) for (x in 0 until frame.w) {
            val c = px[y * frame.w + x]
            if (c ushr 24 == 0) continue
            f.rect(x0 + x * z, y0 + y * z, z, z, if (solid != 0) solid else c)
        }
    }

    /** Des flocons qui tombent lentement en se balançant, sur la couche fine ; [amount] de 0 à 1. */
    private fun snow(f: PxScreen, amount: Float) {
        val n = (FLAKES * amount).toInt()
        for (i in 0 until n) {
            val a = (clock * (.12f + rnd(i, 31) * .1f) + rnd(i, 32)) % 1f
            val x = (rnd(i, 33) * f.w + sin(clock * 1.3f + i) * 6f).roundToInt()
            val y = (a * f.h).roundToInt()
            val big = i % 3 == 0
            f.rect(x, y, if (big) 2 else 1, if (big) 2 else 1, if (i % 4 == 0) ICE[4] else PxPal.WHITE)
        }
    }

    /**
     * Le caveau passe sur [back], agrandi deux fois, et le dragon s'y couche, deux fois plus fin que la scène : à gauche
     * de l'estrade, le museau tourné vers le coffre, le corps qui sort de l'écran. La scène, vidée, se dessine par-dessus.
     */
    private fun lair(s: PxScreen, d: PxAnim, cx: Int, ground: Int) {
        val w = s.w; val h = s.h
        val b = back?.takeIf { it.w == w * 2 && it.maxH >= h * 2 } ?: PxScreen(w * 2, h * 2, h * 2).also { back = it }
        b.resize(h * 2)
        val bw = w * 2
        // Le vitrail à droite (sans sortir par le haut), à la finesse de la scène : son dessin tel quel.
        window?.let { s.blit(it, (w * WINDOW_X).toInt() - it.w / 2, maxOf(it.h + 1, ground - 18) - it.h) }
        for (y in 0 until h) {
            val row = y * w; val up = y * 2 * bw
            for (x in 0 until w) {
                val c = s.buf[row + x]; val at = up + x * 2
                b.buf[at] = c; b.buf[at + 1] = c; b.buf[at + bw] = c; b.buf[at + bw + 1] = c
            }
        }
        // Le sac au pied du mur, deux fois plus fin.
        val floor = (ground + 1) * 2
        sack?.let { b.blit(it, (w * SACK_X).toInt() * 2 - it.w / 2, floor + 1 - it.h) }
        val sp = d.at(clock, DRAGON_FPS)
        b.blit(sp, (cx - DRAGON_GAP) * 2 - sp.w, (ground + 2) * 2 - sp.h)
        s.clear(0)
        backed = true
    }

    /**
     * Le coffre, les pieds en ([cx], [foot]) ; [open] de 0 (fermé) à 1 : le couvercle bascule vers l'arrière et
     * montre son dedans, la caisse s'éclaire de la couleur [light].
     */
    /**
     * La zone qui ouvre le coffre, en pixels de la scène large de [w] : le coffre, son estrade et le prix dessous
     * (pas tout le décor).
     */
    fun chestZone(x: Float, y: Float, w: Int): Boolean {
        val ground = HEIGHT - 14
        return kotlin.math.abs(x - w / 2) <= CHEST_ZONE && y >= ground - 2 - closed.h - 8
    }

    /** Le lot sorti (sa carte sur son disque, ou le décor de la boule) est-il sous (x, y), en pixels de la scène large de [w] ? */
    fun lotZone(x: Float, y: Float, w: Int): Boolean {
        if (!revealed) return false
        val mouth = HEIGHT - 14 - 2 - 11
        val iy = (mouth * RpgArt.ZOMBIE_FINE - REEL_R) / RpgArt.ZOMBIE_FINE
        val dx = x - w / 2; val dy = y - iy
        return dx * dx + dy * dy <= (HALO + 4f) * (HALO + 4f)
    }

    /** Le prix sous l'estrade, centré : une pièce d'or dessinée en code, puis le nombre, ombré de noir. */
    private fun priceTag(s: PxScreen, cx: Int, ground: Int) {
        val f = font ?: return
        val p = price ?: return
        val tw = f.width(f.prepare(p))
        val x = cx - (COIN_W + 2 + tw) / 2
        val y = ground + 5
        s.disc(x + 3f, y + 3.5f, 3.5f, COIN_DARK); s.disc(x + 3f, y + 3.5f, 2.5f, COIN_MID); s.px(x + 2, y + 2, COIN_LIGHT)
        s.text(f, p, x + COIN_W + 2, y, if (priceOk) PxPal.WHITE else PxPal.RED, shadow = PxPal.BLACK)
    }

    private fun chest(s: PxScreen, cx: Int, foot: Int, open: Float, light: Int) {
        val x = cx - closed.w / 2; val y = foot - closed.h
        if (open <= 0f) { s.blit(closed, x, y); return }
        s.blit(body, x, y + LID)
        if (open < .5f) {
            // Le couvercle se soulève : il s'écrase, vu de plus en plus par la tranche.
            val rows = (LID * (1f - open * 1.4f)).roundToInt().coerceAtLeast(2)
            val lift = (open * 8f).roundToInt()
            for (k in 0 until rows) row(s, lid, k * LID / rows, x, y + LID - rows - lift + k)
            s.rect(x + 2, y + LID - lift, closed.w - 4, lift, INSIDE)
            return
        }
        // Grand ouvert : le dedans du couvercle, dressé derrière la caisse, puis la gueule du coffre et sa lumière.
        val tall = (LID_UP * (open - .5f) * 2f).roundToInt().coerceAtLeast(3)
        val base = y + LID - 4
        s.rect(x + 1, base - tall, closed.w - 2, tall, LID_RIM)
        s.rect(x + 2, base - tall + 1, closed.w - 4, tall - 1, LID_IN)
        s.rect(x + 3, base - tall + 2, closed.w - 6, 1, LID_RIM)
        s.rect(x + 2, base, closed.w - 4, 4, INSIDE)
        s.rect(x + 4, base + 2, closed.w - 8, 2, light)
        s.shade(x + 3, base + 1, closed.w - 6, 1, light, 2)
    }

    /** Une ligne d'un dessin, posée à ([x], [y]). */
    private fun row(s: PxScreen, sp: PxSprite, line: Int, x: Int, y: Int) {
        for (i in 0 until sp.w) { val c = sp.px[line * sp.w + i]; if (c != 0) s.px(x + i, y, c) }
    }

    /**
     * La rareté que les rayons de la roulette annoncent à l'instant [t] : blanc longtemps, puis ils montent d'un cran à
     * chaque seuil de [HINT] sans jamais dépasser le lot ; les derniers crans tombent quand la roulette s'arrête.
     */
    private fun hintLevel(t: Float): Int {
        val x = (t - SPIN_AT) / SPIN
        var l = 0
        while (l < rarity && x >= HINT[l]) l++
        return l
    }

    /**
     * Les poussières discrètes qui tournent derrière la carte de devant ([ix], [iy]) pendant la roulette, à la
     * couleur annoncée par [hintLevel] : elles font comprendre qu'on gagnera mieux que du blanc, pas exactement quoi.
     * [grow] de 0 à 1 : jusqu'où elles vont.
     */
    private fun hint(s: PxScreen, ix: Float, iy: Float, grow: Float) {
        if (grow <= 0f) return
        val l = hintLevel(time)
        // Des paillettes qui tournoient autour de la carte : [HINT_MOTES] blanches, puis à chaque cran autant de la
        // rareté suivante s'ajoutent, une à une, et gardent leur couleur. Pas de traits ni de rebond (24/11, sa demande).
        val start = HALO - 4f
        for (g in 0..l) {
            val c1 = if (g == 0) PxPal.WHITE else ramps[g][3]
            val c2 = if (g == 0) HINT_GREY else ramps[g][2]
            val since = if (g == 0) 9f else time - (SPIN_AT + HINT[g - 1] * SPIN)
            for (j in 0 until HINT_MOTES) {
                val i = g * HINT_MOTES + j
                if (since < rnd(i, 44) * HINT_ARRIVE) continue
                val life = (clock * (.3f + rnd(i, 41) * .2f) + rnd(i, 42)) % 1f
                if (life > .85f) continue
                val a = rnd(i, 43) * 6.2831855f + clock * .25f
                val d = start + life * 22f * grow
                s.px((ix + cos(a) * d).roundToInt(), (iy + sin(a) * d).roundToInt(), if (life < .5f) c1 else c2)
            }
        }
    }

    /** Le faisceau qui monte du coffre : plus large avec la rareté ; il s'éteint vite pour une pièce ordinaire. */
    private fun beam(s: PxScreen, cx: Int, mouth: Int, r: Int, ramp: IntArray, out: Float) {
        if (r < 3 && out > 1.6f) return
        val grow = (out / .15f).coerceIn(0f, 1f)
        val half = ((3 + 2 * r) * grow).roundToInt()
        if (half <= 0) return
        val thin = r < 3 && out > 1.1f
        s.shade(cx - half, 0, half * 2, mouth, ramp[1], if (thin) 1 else 2)
        if (r >= 1 && !thin) s.shade(cx - half / 2, 0, half, mouth, ramp[2], 2)
        if (r >= 4) s.rect(cx - 1, 0, 2, mouth, ramp[3])
    }

    /**
     * Des rayons qui tournent lentement autour de la pièce, à partir d'une épique : de longs rayons dans un sens, de
     * courts dans l'autre, qui jaillissent quand le lot sort ([out]) et respirent ensuite. Une légendaire et une
     * mythique les ont doubles (plus épais). [ramp] : six tons.
     */
    private fun rays(s: PxScreen, ix: Float, iy: Float, r: Int, ramp: IntArray, out: Float) {
        val grow = (out / .35f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }
        if (grow <= 0f) return
        val n = 8 + 4 * (r - 3)
        val thick = r >= 4
        for (layer in 0..1) {
            val long = layer == 0
            val reach = (if (long) 34f + 9f * (r - 3) else 27f + 4f * (r - 3)) * grow + sin(clock * 1.4f + layer) * 2.5f
            val spin = if (long) clock * .22f else -clock * .3f + .26f
            for (i in 0 until n) {
                val a = i * 6.2831855f / n + spin
                val c = cos(a); val si = sin(a)
                val color = ramp[if (long) (if (i and 1 == 0) 3 else 4) else 5]
                val x0 = (ix + c * (HALO + 3f)).roundToInt(); val y0 = (iy + si * (HALO + 3f)).roundToInt()
                val x1 = (ix + c * reach).roundToInt(); val y1 = (iy + si * reach).roundToInt()
                s.line(x0, y0, x1, y1, color)
                if (thick && long) s.line(x0 + 1, y0, x1 + 1, y1, ramp[2])
            }
        }
    }

    /** Les étincelles qui jaillissent du coffre et retombent ; à partir de Légendaire, la fontaine ne s'arrête plus. */
    private fun sparks(s: PxScreen, cx: Int, mouth: Int, r: Int, ramp: IntArray, out: Float) {
        val n = 6 + 9 * r
        val endless = r >= 4
        for (i in 0 until n) {
            val life = .7f + rnd(i, 1) * .8f
            var a = out - rnd(i, 2) * if (endless) life else .2f
            if (a < 0f) continue
            if (endless) a %= life else if (a > life) continue
            val angle = -1.5708f + (rnd(i, 3) - .5f) * (1.3f + .25f * r)
            val speed = 30f + rnd(i, 4) * 38f + 6f * r
            val x = (cx + cos(angle) * speed * a).roundToInt()
            val y = (mouth + sin(angle) * speed * a + 62f * a * a).roundToInt()
            val color = if (i % 5 == 0) PxPal.WHITE else ramp[1 + i % 3]
            if (r >= 3 && i % 4 == 0) s.rect(x, y, 2, 2, color) else s.px(x, y, color)
        }
    }

    /** Les ondes qui partent de la pièce : une seule pour une pièce peu commune, puis elles se répètent. */
    private fun rings(s: PxScreen, ix: Float, iy: Float, r: Int, ramp: IntArray, out: Float) {
        if (r < 1 || out < RISE * .5f) return
        val since = out - RISE * .5f
        val waves = if (r >= 5) 3 else if (r >= 3) 2 else 1
        for (k in 0 until waves) {
            var a = since - k * .22f
            if (a < 0f) continue
            if (r >= 3) a %= 1.4f else if (a > .8f) continue
            if (a > .8f) continue
            val rad = HALO + 3f + a * 46f
            s.ring(ix, iy, rad, ramp[if (a < .4f) 3 else 2], dotted = a > .5f)
        }
    }

    /** Une pluie d'éclats sur toute la salle : pour une Mythique. */
    private fun rain(s: PxScreen, w: Int, ground: Int, ramp: IntArray) {
        for (i in 0 until 26) {
            val a = (clock * (.35f + rnd(i, 11) * .3f) + rnd(i, 12)) % 1f
            val x = (rnd(i, 13) * w).toInt() + (sin(clock * 2f + i) * 2f).roundToInt()
            val y = (a * ground).toInt()
            s.px(x, y, if (i % 3 == 0) PxPal.WHITE else ramp[2 + i % 2]); s.px(x, y - 1, ramp[1])
        }
    }

    companion object {
        /** Hauteur de la scène, en pixels du jeu. */
        const val HEIGHT = 96
        /** Le dragon de l'antre : son museau s'arrête à [DRAGON_GAP] pixels à gauche du coffre ; il respire à [DRAGON_FPS]. */
        private const val DRAGON_GAP = 28
        /** Le milieu du sac de l'antre (en part de la largeur), à droite de l'estrade. */
        private const val SACK_X = .7f
        /** Le milieu du vitrail de l'antre (en part de la largeur), à droite de la torche. */
        private const val WINDOW_X = .86f
        private const val DRAGON_FPS = 5f
        /** Les lignes du dessin du coffre qui font son couvercle ; la hauteur de son dedans, une fois dressé. */
        private const val LID = 9
        private const val LID_UP = 11
        /**
         * Le coffre tremble [SHAKE] secondes et s'ouvre en [OPEN] ; la roulette tourne [SPIN] secondes, le lot se fixe
         * en [LOCK], puis tout ce qui sort pour lui dure [RISE].
         */
        private const val SHAKE = .3f
        private const val OPEN = .16f
        private const val SPIN_AT = SHAKE + OPEN
        private const val SPIN = 3.6f
        private const val LOCK_AT = SPIN_AT + SPIN
        private const val LOCK = .45f
        private const val SHOW_AT = LOCK_AT + LOCK
        private const val RISE = .5f
        /**
         * La roulette, en pixels de la couche fine : [CARDS] cartes sur la boucle, de rayon [REEL_R], vue d'une distance
         * [DEPTH] et tournée de [YAW] (en radians) ; la carte de devant fait [CARD] de côté, son icône au plus [ICON].
         */
        private const val CARDS = 12
        private const val REEL_R = 50f
        private const val DEPTH = 100f
        private const val YAW = 0f
        private const val CARD = 60f
        private const val ICON = 48f
        /**
         * La bande part de [REEL_START] (les premières cartes sont encore dans le coffre) ; le lot est entre la
         * [WIN_MIN]-ième et la [WIN_MIN] + [WIN_SPREAD]-ième carte. [WEIGHTS] : la part de chaque rareté parmi les
         * leurres (orange et rouge presque jamais) ; [TEASE] : la chance qu'une orange ou une rouge frôle le lot.
         */
        private const val REEL_START = -4f
        private const val WIN_MIN = 34
        private const val WIN_SPREAD = 10
        private val WEIGHTS = floatArrayOf(40f, 28f, 18f, 9f, 3f, 1f)
        private const val TEASE = .35f
        /**
         * Les rayons de la roulette : ils passent au vert, bleu, violet, orange puis rouge quand la roulette a fait
         * cette part de son tour ([HINT], sans dépasser le lot) ; le vert tombe tard (blanc long), le violet et au-delà
         * quand elle s'arrête presque. À chaque cran, [HINT_MOTES] paillettes de plus arrivent en [HINT_ARRIVE] s ;
         * elles rentrent en [HINT_FADE] s.
         */
        private val HINT = floatArrayOf(.40f, .52f, .63f, .72f, .80f)
        private const val HINT_MOTES = 12
        private const val HINT_ARRIVE = .3f
        private const val HINT_FADE = .35f
        private const val HINT_GREY = 0xFFC8C8D8.toInt()
        private const val INSIDE_GLOW = 0xFFE8D8B0.toInt()
        /**
         * L'éclair du lot : [FLASH_FULL] s de blanc plein (légendaire, mythique), puis un voile qui se retire jusqu'à
         * [FLASH] s ; la carte reste blanchie [GLARE] s ; une légendaire secoue le coffre [JOLT] s.
         */
        private const val FLASH = .4f
        private const val FLASH_FULL = .05f
        private const val GLARE = .45f
        private const val JOLT = .5f
        /** Les effets de PxVfx tournent à cette part de la vitesse des combats. */
        private const val VFX_PACE = .6f
        /** La salle s'éclaire d'un coup quand le lot sort, puis retombe en [LIGHT_BURST] s à sa lueur qui respire. */
        private const val LIGHT_BURST = 1.1f
        private const val GLOW_STEPS = 4
        private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5).let { m -> FloatArray(16) { (m[it] + .5f) / 16f - .5f } }
        /** Les feux d'artifice de plus d'une légendaire : le premier après [BOOM_FIRST] s, plus aucun après [BOOM_UNTIL] s. */
        private const val BOOM_FIRST = 1.1f
        private const val BOOM_UNTIL = 7f
        /**
         * La boule à paysage : elle tombe en [G_DROP], tremble [G_SHAKE], éclate (éclair de [G_FLASH]) et le décor se
         * déplie en [G_UNFOLD] ; [FLAKES] flocons tombent ensuite.
         */
        private const val G_DROP = .35f
        private const val G_SHAKE = 1.6f
        private const val G_BURST = G_DROP + G_SHAKE
        private const val G_UNFOLD = .55f
        private const val G_END = G_BURST + G_UNFOLD
        private const val G_FLASH = .1f
        private const val FLAKES = 60
        /** La découverte : son ombre monte en [B_RISE] s, tremble jusqu'à [B_BURST] s, éclate (éclair de [B_FLASH] s) ; fini à [B_END]. */
        private const val B_RISE = .45f
        private const val B_BURST = 1.7f
        private const val B_FLASH = .12f
        private const val B_END = B_BURST + .5f
        private const val SHADOW = 0xFF120E18.toInt()
        private val ICE = com.Atom2Universe.app.games.pixel.PxRamps.ICE
        private const val FRAME_GOLD = 0xFFE8B04A.toInt()
        private const val FRAME_DARK = 0xFF3A2410.toInt()
        /** Le rayon du disque sombre derrière la carte du lot. */
        private const val HALO = 22f
        private const val HALO_COLOR = 0xFF14101C.toInt()
        /** Le rubis d'une pièce mythique, jusqu'au blanc rosé. */
        private val RUBY = intArrayOf(0x5a1f2e, 0x8a1f3a, 0xb0303a, 0xe8553a, 0xffa08a, 0xfff0e8).let { IntArray(it.size) { k -> it[k] or (0xFF shl 24) } }
        /** Les six tons des effets de chaque rareté (blanc, vert, bleu, violet, orange, rouge). */
        private val FX = arrayOf(PxRamps.STEEL, PxRamps.JADE, PxRamps.ICE, PxRamps.ARCANE, PxVfx.GOLD, RUBY)
        /** Les formes qui montent du coffre, celles qui tournent autour de la carte, celles de la tornade (orange, rouge). */
        private val MOTE = intArrayOf(PxVfx.GLINT, PxVfx.GLINT, PxVfx.SHARD, PxVfx.STAR, PxVfx.EMBER, PxVfx.STAR)
        private val ORBIT = intArrayOf(PxVfx.GLINT, PxVfx.GLINT, PxVfx.SHARD, PxVfx.STAR, PxVfx.STAR, PxVfx.STAR)
        private val WHIRL = intArrayOf(PxVfx.COIN, PxVfx.EMBER)
        /** Les couleurs des feux d'artifice qui suivent une légendaire, puis une mythique. */
        private val BOOM_LEGEND = arrayOf(PxVfx.GOLD, PxVfx.HOT, PxRamps.ICE, PxVfx.GOLD, PxRamps.JADE)
        private val BOOM_MYTHIC = arrayOf(RUBY, PxVfx.GOLD, PxVfx.NEON, PxRamps.ROSE, PxRamps.ICE, PxVfx.VOID)
        private const val INSIDE = 0xFF2E1B2B.toInt()
        private const val LID_IN = 0xFF5F2525.toInt()
        private const val LID_RIM = 0xFF964234.toInt()
        private const val STAND_TOP = 0xFF7A3A4A.toInt()
        /** La pièce d'or du prix : sa largeur, et ses trois tons (de la rampe or). */
        private const val COIN_W = 7
        /** La demi-largeur de la zone qui ouvre le coffre (l'estrade en a 26). */
        private const val CHEST_ZONE = 32f
        private val COIN_DARK = PxPal.of(PxPal.RAMPS.getValue("gold")[0])
        private val COIN_MID = PxPal.of(PxPal.RAMPS.getValue("gold")[2])
        private val COIN_LIGHT = PxPal.of(PxPal.RAMPS.getValue("gold")[3])
        private const val STAND_EDGE = 0xFFC8905A.toInt()
        private const val STAND_SIDE = 0xFF4A2434.toInt()
    }
}
