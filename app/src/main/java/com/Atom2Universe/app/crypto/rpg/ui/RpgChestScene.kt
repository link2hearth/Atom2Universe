package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxAnim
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
 * L'ouverture d'un coffre de la boutique, en pixels : le coffre attend sur son estrade, tremble, s'ouvre, et ce
 * qu'il contenait monte dans un faisceau de lumière. Plus c'est rare, plus il y en a : le coffre tremble plus
 * longtemps et laisse filtrer la couleur de la rareté ; à l'ouverture viennent les étincelles, puis l'onde, les
 * rayons (pour une épique seulement), la salle qui s'assombrit, les flammes du pack, et pour finir une pluie d'éclats.
 * À l'ouverture part aussi l'effet propre à la rareté ([reveal]).
 * Rien d'Android ici : le banc d'essai s'en sert aussi.
 */
internal class RpgChestScene(private val art: RpgArt) {
    private val closed = art.mimic("closed").frames[0]
    /** Le couvercle et la caisse du coffre, séparés pour l'ouvrir. */
    private val lid = PxSprite(closed.w, LID, closed.px.copyOfRange(0, closed.w * LID))
    private val body = PxSprite(closed.w, closed.h - LID, closed.px.copyOfRange(closed.w * LID, closed.w * closed.h))
    private val ramps = Array(RpgArt.RARITY.size) { r -> PxPal.RAMPS.getValue(RpgArt.RARITY[r]).let { IntArray(4) { i -> PxPal.of(it[i]) } } }

    private var icon: PxSprite? = null
    private var rarity = 0
    /** Le contenu est dessiné [RpgArt.ZOMBIE_FINE] fois plus fin que la scène (une pierre runique) : il se pose sur [fine]. */
    private var fineIcon = false
    /** La couche fine, posée par-dessus la scène quand [layered] ; elle ne porte que le contenu du coffre. */
    var fine: PxScreen? = null
        private set
    var layered = false
        private set
    /** Le dragon endormi de l'antre (null : pas de fichiers de décors, sur les bancs d'essai). */
    private val dragon = art.lairDragon()
    /** Le décor de l'antre autour du dragon (giga pack) : le vitrail au mur, l'or, les crânes ; null sur les bancs d'essai. */
    private val window = art.lairProp("window")?.frames?.get(0)
    /** Le sac fermé posé au sol, à droite de l'estrade. */
    private val sack = art.lairProp("sack")?.frames?.get(0)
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
    private val vfx = PxVfx(4)
    private var revealFired = false

    /** La boule à paysage secouée (null : c'est un coffre) et l'aperçu du décor qu'elle donne, deux fois plus fin. */
    private var globe: PxAnim? = null
    private var view: PxSprite? = null

    /** Vrai tant que le coffre (ou la boule) n'a pas fini de montrer ce qu'il contient. */
    val busy: Boolean get() = if (globe != null) time < G_END else icon != null && time < shake() + OPEN + RISE
    /** Vrai dès que le contenu est sorti du coffre : l'écran peut dire son nom. */
    val revealed: Boolean get() = if (globe != null) time >= G_BURST + G_UNFOLD * .6f else icon != null && time >= shake() + OPEN + RISE * .6f

    private fun shake(): Float = SHAKE + SHAKE_MORE * rarity

    /** Un coffre vient d'être acheté : il contient [icon], de rareté [rarity] (rang dans RpgRarity) ; [fine] : dessin fin. */
    fun show(icon: PxSprite, rarity: Int, fine: Boolean = false) {
        this.icon = icon; this.rarity = rarity.coerceIn(0, ramps.size - 1); time = 0f; fineIcon = fine
        vfx.clear(); revealFired = false; globe = null; view = null
    }

    /**
     * Une boule à paysage ([globe], dessinée fin) est secouée : elle tombe sur l'estrade, tremble de plus en plus fort
     * sous sa neige, éclate dans un éclair, et le décor gagné ([view], son aperçu deux fois plus fin) se déplie dans
     * un cadre doré, sous la neige qui continue de tomber.
     */
    fun showGlobe(globe: PxAnim, view: PxSprite) {
        icon = null; this.globe = globe; this.view = view; time = 0f
        vfx.clear(); revealFired = false
    }

    /** Le joueur ne veut pas attendre : le contenu est tout de suite là. */
    fun skip() { if (busy) time = if (globe != null) G_END else shake() + OPEN + RISE }

    fun step(dt: Float) { time += dt; clock += dt; vfx.update(dt) }

    /**
     * Le couvercle saute : un effet différent pour chaque rareté. Commune, un nuage de poussière ; peu commune, des
     * scintillements ; rare, des éclats de glace ; épique, un cercle magique autour de la pièce ; légendaire, une étoile
     * d'or ; mythique, une explosion de rubis sous l'étoile. [mouth] : la gueule du coffre ; [top] : où la pièce flotte.
     */
    private fun reveal(cx: Float, mouth: Float, top: Float) {
        val at = mouth - 4f
        when (rarity) {
            0 -> vfx.puff(cx, at, PxRamps.STEEL, 1.1f)
            1 -> vfx.twinkle(cx, at - 8f, PxRamps.JADE, 1.1f)
            2 -> vfx.impact(cx, at, PxRamps.ICE, 2.2f, dir = 0)
            3 -> vfx.sigil(cx, top, PxRamps.ARCANE)
            4 -> vfx.crit(cx, at, PxRamps.FIRE, 1.6f, dir = 0, rays = false)
            else -> { vfx.blast(cx, at, RUBY, 2.2f); vfx.crit(cx, at, RUBY, 1.3f, dir = 0, delay = .06f, rays = false) }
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
        globe?.let { g -> view?.let { v -> drawGlobe(s, g, v, cx, ground); return } }
        val shown = icon
        val r = rarity
        val ramp = ramps[r]
        val u = time - shake()
        // Une belle pièce : la salle s'assombrit pour la laisser briller.
        if (shown != null && r >= 3) s.shade(0, 0, w, h, VEIL, if (u < 0f) 1 else 2)
        // L'estrade.
        s.rect(cx - 26, ground - 2, 52, 3, STAND_TOP); s.rect(cx - 26, ground - 2, 52, 1, STAND_EDGE)
        s.rect(cx - 24, ground + 1, 48, 3, STAND_SIDE)
        if (shown == null) {
            chest(s, cx, foot, 0f, 0)
            // Fermé, il attend : un éclat se promène sur sa ferrure.
            val t = (clock * 2f).toInt()
            if (t % 3 == 0) s.px(cx - 10 + t * 7 % 21, foot - 10, PxPal.WHITE)
            return
        }
        val mouth = foot - 11
        if (u < 0f) {
            // Il tremble, de plus en plus fort, et la couleur de ce qu'il cache filtre sous le couvercle.
            val k = time / shake()
            val amp = if (k < .25f) 0 else if (r >= 3 && k > .6f) 2 else 1
            val beat = (time * 28f).toInt()
            val dx = if (amp == 0) 0 else if (beat and 1 == 0) -amp else amp
            val dy = if (amp > 0 && beat % 5 == 0) -1 else 0
            if (r >= 4 && k > .4f) flame(s, 0, cx + dx, foot + 3)
            chest(s, cx + dx, foot + dy, 0f, 0)
            if (r >= 1 && k > .3f && beat % 3 != 0) {
                s.rect(cx + dx - 11, mouth + dy, 22, 1, ramp[2])
                if (r >= 2) s.shade(cx + dx - 13, mouth + dy - 1, 26, 3, ramp[3], 1)
            }
            if (r >= 3) for (i in 0 until 4 + 4 * (r - 3)) {
                // Des éclats s'échappent déjà.
                val a = ((time * 1.8f + rnd(i, 7)) % 1f)
                s.px(cx + ((rnd(i, 8) - .5f) * 30f).roundToInt(), mouth - (a * (14f + 10f * rnd(i, 9))).roundToInt(), ramp[2 + i % 2])
            }
            return
        }
        // Ouvert. L'éclair de l'ouverture, puis tout ce qui en sort.
        val open = (u / OPEN).coerceIn(0f, 1f)
        val out = u - OPEN
        val jolt = if (r >= 4 && u < .3f) (if ((u * 40f).toInt() and 1 == 0) -1 else 1) else 0
        val top = FLOAT_Y.coerceAtMost(mouth - 20f)
        val rise = (out / RISE).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
        val bob = if (out > RISE) sin(clock * 2.6f) * 1.5f else 0f
        val ix = cx.toFloat() + jolt
        val iy = mouth + (top - mouth) * rise + bob
        if (out >= 0f) {
            beam(s, cx + jolt, mouth, r, ramp, out)
            if (r == 3) rays(s, ix, iy, r, ramp, rise)
        }
        if (r >= 4) flame(s, 0, cx + jolt, foot + 3)
        if (r >= 5) { flame(s, 1, cx - 44, foot + 2); flame(s, 2, cx + 44, foot + 2) }
        chest(s, cx + jolt, foot, open, ramp[if (r == 0) 1 else 3])
        if (!revealFired) { revealFired = true; reveal(cx.toFloat(), mouth.toFloat(), top) }
        vfx.draw(s)
        if (out >= 0f) {
            sparks(s, cx + jolt, mouth, r, ramp, out)
            rings(s, ix, iy, r, ramp, out)
            // Un disque sombre derrière la pièce, cerclé de sa couleur : elle se lit sur n'importe quel mur.
            if (rise > .5f) {
                s.disc(ix, iy, HALO, HALO_COLOR)
                s.ring(ix, iy, HALO + 1f, ramp[1]); s.ring(ix, iy, HALO + 2f, ramp[2], dotted = r < 2)
            }
            val glare = if (r >= 2 && out < RISE * .5f) PxPal.WHITE else 0
            if (fineIcon) {
                val k = RpgArt.ZOMBIE_FINE
                val f = fine?.takeIf { it.w == w * k && it.h == h * k } ?: PxScreen(w * k, h * k, h * k).also { fine = it }
                f.clear(0)
                f.blitC(shown, ix * k, iy * k, glare)
                layered = true
            } else s.blitC(shown, ix, iy, glare)
            if (r >= 3 && rise >= 1f) art.glow(RpgArt.AURA_SPARKLE, r, 46, 46).let { it.put(s, it.at(clock, 10f), ix.roundToInt(), iy.roundToInt() + 23) }
            if (r >= 5) rain(s, w, ground, ramp)
        }
        if (r >= 3 && u < FLASH) { if (r >= 4 && u < FLASH * .4f) s.rect(0, 0, w, h, PxPal.WHITE) else s.shade(0, 0, w, h, PxPal.WHITE, 2) }
    }

    /** La couche fine, à la taille de la scène, vidée. */
    private fun fineLayer(w: Int, h: Int): PxScreen {
        val k = RpgArt.ZOMBIE_FINE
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
            // La salle s'assombrit peu à peu : la boule y brille seule.
            val k2 = ((t - G_DROP) / G_SHAKE).coerceIn(0f, 1f)
            if (k2 > .2f) s.shade(0, 0, w, h, VEIL, if (k2 < .6f) 1 else 2)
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
        s.shade(0, 0, w, h, VEIL, 2)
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
        for (y in 0 until h) {
            val row = y * w; val up = y * 2 * bw
            for (x in 0 until w) {
                val c = s.buf[row + x]; val at = up + x * 2
                b.buf[at] = c; b.buf[at + 1] = c; b.buf[at + bw] = c; b.buf[at + bw + 1] = c
            }
        }
        // Le vitrail à droite (sans sortir par le haut) et le sac au pied du mur, à leur taille.
        val floor = (ground + 1) * 2
        window?.let { b.blit(it, (w * WINDOW_X).toInt() * 2 - it.w / 2, maxOf(it.h + 2, (ground - 18) * 2) - it.h) }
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

    /** Des rayons qui tournent autour de la pièce (une épique : au-delà, l'étoile d'or les remplace). */
    private fun rays(s: PxScreen, ix: Float, iy: Float, r: Int, ramp: IntArray, rise: Float) {
        if (rise < 1f) return
        val n = 6 + 2 * (r - 3)
        val reach = 26f + 6f * (r - 3) + sin(clock * 3f) * 3f
        for (i in 0 until n) {
            val a = i * 6.2831855f / n + clock * .45f
            val c = cos(a); val si = sin(a)
            s.line((ix + c * (HALO + 4f)).roundToInt(), (iy + si * (HALO + 4f)).roundToInt(),
                (ix + c * reach).roundToInt(), (iy + si * reach).roundToInt(), ramp[if (i and 1 == 0) 2 else 3])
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

    /** Une flamme du pack à la couleur de la rareté, les pieds en ([x], [foot]). */
    private fun flame(s: PxScreen, shape: Int, x: Int, foot: Int) {
        val a = art.glow(shape, rarity, closed.w, closed.h)
        a.put(s, a.at(clock, RpgArt.AURA_FPS[shape]), x, foot)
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
        /** Le coffre tremble [SHAKE] secondes, [SHAKE_MORE] de plus par rareté ; il s'ouvre en [OPEN], le contenu monte en [RISE]. */
        private const val SHAKE = .45f
        private const val SHAKE_MORE = .16f
        private const val OPEN = .16f
        private const val RISE = .5f
        private const val FLASH = .12f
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
        private val ICE = com.Atom2Universe.app.games.pixel.PxRamps.ICE
        private const val FRAME_GOLD = 0xFFE8B04A.toInt()
        private const val FRAME_DARK = 0xFF3A2410.toInt()
        /** Où flotte la pièce sortie du coffre (son milieu), et le rayon du disque sombre derrière elle. */
        private const val FLOAT_Y = 27f
        private const val HALO = 17f
        private const val HALO_COLOR = 0xFF14101C.toInt()
        private const val VEIL = 0xFF100C18.toInt()
        /** Le rubis d'une pièce mythique, jusqu'au blanc rosé. */
        private val RUBY = intArrayOf(0x5a1f2e, 0x8a1f3a, 0xb0303a, 0xe8553a, 0xffa08a, 0xfff0e8).let { IntArray(it.size) { k -> it[k] or (0xFF shl 24) } }
        private const val INSIDE = 0xFF2E1B2B.toInt()
        private const val LID_IN = 0xFF5F2525.toInt()
        private const val LID_RIM = 0xFF964234.toInt()
        private const val STAND_TOP = 0xFF7A3A4A.toInt()
        private const val STAND_EDGE = 0xFFC8905A.toInt()
        private const val STAND_SIDE = 0xFF4A2434.toInt()
    }
}
