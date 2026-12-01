package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxScreen

/**
 * Les couches d'un décor sous la bande ([RpgScene.screen]), du fond vers le devant, chacune à sa finesse : [k] pixels
 * de la couche par pixel de la bande. Un dessin y est posé tel quel, pixel pour pixel : sa taille à l'écran vient de
 * la finesse de sa couche ([RpgArt.Prop.grain]), jamais d'un agrandissement ni d'une réduction.
 *
 * Il n'y a pas une couche par élément : les éléments et les bandes qui se suivent en profondeur à la même finesse
 * partagent la leur ([Plan]). Une couche ne garde que les lignes où quelque chose a été posé à cette image ([top],
 * [bottom]) : seules elles sont effacées à l'image suivante, éclairées et montrées ; une couche où rien n'est passé
 * ne coûte rien.
 */
class RpgDeck {
    /** Combien de couches servent au décor en cours. */
    var count = 0
        private set
    private val screens = ArrayList<PxScreen>()
    private val ks = IntArray(MAX)
    /**
     * Le plan de chaque couche pour la lumière (0 : le premier plan, 255 : le lointain), celui de son élément le plus
     * proche : pour ses pixels qui n'ont pas noté le leur ([depth]).
     */
    val plane = IntArray(MAX)
    /** Le plan de chaque pixel de chaque couche, quand l'image peut être éclairée (voir [RpgBackdrop]) : 255 là où rien n'est posé. */
    private val depths = arrayOfNulls<ByteArray>(MAX)

    /** Le plan de chaque pixel de la couche [i] (fait à la première demande). */
    fun depth(i: Int): ByteArray {
        val s = screens[i]
        return depths[i]?.takeIf { it.size >= s.w * s.maxH } ?: ByteArray(s.w * s.maxH).also { it.fill(-1); depths[i] = it }
    }

    private fun far(i: Int, y0: Int, y1: Int) {
        val d = depths[i] ?: return
        val w = screens[i].w
        if (y1 > y0) java.util.Arrays.fill(d, y0 * w, minOf(d.size, y1 * w), (-1).toByte())
    }
    /** Les lignes où quelque chose a été posé à cette image, de [top] à [bottom] (exclue), en pixels de la couche. */
    val top = IntArray(MAX)
    val bottom = IntArray(MAX)

    fun screen(i: Int): PxScreen = screens[i]
    fun k(i: Int): Int = ks[i]
    fun used(i: Int): Boolean = bottom[i] > top[i]

    // ── Couches gardées d'une image à l'autre ([cached]) ─────────────────────────────────────────────────────────────
    //
    // Un décor dont chaque couche ne porte qu'un plan ([Plan.split]) : ce qui y est posé ([defer]) n'est pas dessiné
    // tout de suite mais noté. À la fin du décor ([finish]), une couche qui a reçu exactement les mêmes dessins aux mêmes
    // places qu'à l'image d'avant garde ses pixels : ni effacée, ni redessinée, ni renvoyée à la carte graphique
    // ([changed]). Une couche où l'on dessine autrement (nuages, étoiles, fumée : [direct]) est refaite à chaque image,
    // comme avant. Les pixels gardés ne sont jamais éclairés par le processeur : la nuit est posée par la carte
    // graphique ([gpuLit]) ; une couche qu'une lumière atteint est éclairée ici puis refaite à l'image suivante ([spoil]).

    /** Les couches sont gardées d'une image à l'autre (voir plus haut) ; faux : effacées et refaites à chaque image. */
    var cached = false
        private set
    private val live = BooleanArray(MAX)
    private val valid = BooleanArray(MAX)
    private val changedAt = BooleanArray(MAX)
    /** La couche [i] est éclairée par la carte graphique (l'ambiance de la nuit, voir [RpgBackdrop.ambientTop]). */
    val gpuLit = BooleanArray(MAX)
    /** La couche [i] ne prend pas la lumière (les étoiles et la lune, posées après elle). */
    val unlit = BooleanArray(MAX)
    /**
     * L'ambiance que la carte graphique pose sur les couches [gpuLit] : la couleur du haut de l'image, celle de
     * l'horizon et au-dessous (chaque pixel en garde cette part de son rouge, de son vert, de son bleu), et la ligne de
     * l'horizon en pixels de la bande ; entre les deux, elle glisse.
     */
    var ambientTop = -1
    var ambientLow = -1
    var ambientHorizon = 1
    private var cmds = Array(MAX) { Commands() }
    private var olds = Array(MAX) { Commands() }
    /** Les lignes annoncées à cette image ([touch]) hors des dessins notés. */
    private val ft = IntArray(MAX)
    private val fb = IntArray(MAX)

    /** Les dessins notés d'une couche pour une image : dessin, place, retourné ; et la couleur qui la remplit (0 : aucune). */
    private class Commands {
        var sprites = arrayOfNulls<com.Atom2Universe.app.games.pixel.PxSprite>(16)
        var xs = IntArray(16); var ys = IntArray(16); var flips = BooleanArray(16)
        var n = 0
        var fill = 0
        var t = 0; var b = 0

        fun add(sp: com.Atom2Universe.app.games.pixel.PxSprite, x: Int, y: Int, flip: Boolean) {
            if (n == xs.size) { sprites = sprites.copyOf(n * 2); xs = xs.copyOf(n * 2); ys = ys.copyOf(n * 2); flips = flips.copyOf(n * 2) }
            sprites[n] = sp; xs[n] = x; ys[n] = y; flips[n] = flip; n++
        }

        fun same(o: Commands): Boolean {
            if (n != o.n || fill != o.fill || t != o.t || b != o.b) return false
            for (j in 0 until n) if (sprites[j] !== o.sprites[j] || xs[j] != o.xs[j] || ys[j] != o.ys[j] || flips[j] != o.flips[j]) return false
            return true
        }

        fun clear() { java.util.Arrays.fill(sprites, 0, n, null); n = 0; fill = 0; t = 0; b = 0 }
    }

    /** La couche [i] a changé à cette image : ses lignes sont à renvoyer à la carte graphique. */
    fun changed(i: Int): Boolean = !cached || changedAt[i]

    /** La couche [i] est dessinée directement à cette image ([direct]) : ce qu'on y pose l'est tout de suite. */
    fun isLive(i: Int): Boolean = !cached || live[i]

    /** Note [sp] en ([x], [y]) sur la couche gardée [i], posé à la fin du décor ([finish]). */
    fun defer(i: Int, sp: com.Atom2Universe.app.games.pixel.PxSprite, x: Int, y: Int, flip: Boolean) = cmds[i].add(sp, x, y, flip)

    /**
     * On va dessiner directement sur la couche [i] (nuages, étoiles, fumée…) : elle est effacée et reçoit tout de suite
     * ce qui y était noté ; elle sera refaite à l'image suivante.
     */
    fun direct(i: Int) {
        if (!cached || live[i]) return
        live[i] = true
        held[i] = false
        realize(i)
        intact[i] = true
    }

    /** Efface la couche gardée [i] (ses lignes d'avant) puis y pose ce qui est noté pour cette image. */
    private fun realize(i: Int) {
        val s = screens[i]; val c = cmds[i]
        if (c.fill != 0) { s.clear(c.fill); top[i] = 0; bottom[i] = s.h }
        else {
            val y0 = top[i].coerceIn(0, s.maxH); val y1 = bottom[i].coerceIn(0, s.maxH)
            if (y1 > y0) java.util.Arrays.fill(s.buf, y0 * s.w, y1 * s.w, 0)
            top[i] = s.h; bottom[i] = 0
        }
        if (ft[i] < fb[i]) { if (ft[i] < top[i]) top[i] = ft[i]; if (fb[i] > bottom[i]) bottom[i] = fb[i] }
        for (j in 0 until c.n) {
            val sp = c.sprites[j]!!
            s.blit(sp, c.xs[j], c.ys[j], flipX = c.flips[j])
            val a = maxOf(0, c.ys[j]); val b = minOf(s.h, c.ys[j] + sp.h)
            if (b > a) { if (a < top[i]) top[i] = a; if (b > bottom[i]) bottom[i] = b }
        }
        valid[i] = false
        changedAt[i] = true
    }

    /**
     * Fin du décor : chaque couche gardée qui n'a pas été dessinée directement reçoit ce qui y est noté, sauf si c'est
     * exactement ce qu'elle porte déjà.
     */
    fun finish() {
        if (!cached) return
        for (i in 0 until count) {
            val c = cmds[i]
            c.t = ft[i]; c.b = fb[i]
            if (live[i]) { valid[i] = false; continue }
            if (held[i]) { valid[i] = false; changedAt[i] = false; continue }
            if (valid[i] && c.same(olds[i])) { changedAt[i] = false; continue }
            realize(i)
            valid[i] = true
            intact[i] = true
        }
    }

    /** La couche [i] vient d'être éclairée ici (une lumière l'atteint) : ses pixels ne sont plus ceux des dessins. */
    fun spoil(i: Int) { valid[i] = false; changedAt[i] = true; intact[i] = false }

    /**
     * Les pixels de la couche [i] sont exactement ceux qu'on y a dessinés à la dernière image (pas éclairés ici) : on
     * peut la garder telle quelle ([hold]).
     */
    fun intact(i: Int): Boolean = cached && intact[i]
    private val intact = BooleanArray(MAX)
    private var lastPlan: Plan? = null
    private val held = BooleanArray(MAX)

    /**
     * La couche [i], dessinée directement d'habitude (nuages, étoiles), recevrait exactement la même chose qu'à l'image
     * d'avant : elle garde ses pixels et ses lignes, et n'est pas renvoyée à la carte graphique.
     */
    fun hold(i: Int) { if (cached && intact[i]) held[i] = true }

    /**
     * Prépare les couches du plan [plan] pour une bande de [w] × [h] (en pixels de la bande), [planes] : le plan de
     * lumière de chacune. Chaque couche n'est effacée que sur les lignes qu'elle avait reçues.
     */
    fun begin(plan: Plan, planes: IntArray, w: Int, h: Int, keep: Boolean = false) {
        val n = plan.decks
        cached = keep
        // Un autre plan (un autre décor) : rien de ce que portent les couches n'est à garder.
        if (plan !== lastPlan) { lastPlan = plan; for (i in 0 until MAX) { valid[i] = false; intact[i] = false } }
        for (i in 0 until n) {
            val k = plan.ks[i]; val cw = w * k; val ch = h * k
            var s = screens.getOrNull(i)
            val fresh = s == null || s.w != cw || s.maxH < ch
            if (fresh) {
                s = PxScreen(cw, ch, ch)
                if (i < screens.size) screens[i] = s else screens.add(s)
                depths[i] = null
                top[i] = 0; bottom[i] = 0
            }
            val sc = s!!
            gpuLit[i] = false
            unlit[i] = plan.unlit.getOrElse(i) { false }
            if (keep) {
                // Rien n'est effacé ici : à la fin du décor ([finish]) on saura si la couche a changé.
                if (fresh || ks[i] != k || sc.h != ch) valid[i] = false
                val t = olds[i]; olds[i] = cmds[i]; cmds[i] = t; cmds[i].clear()
                live[i] = false; changedAt[i] = false; held[i] = false
                if (fresh || sc.h != ch) intact[i] = false
                ft[i] = ch; fb[i] = 0
                sc.resize(ch)
                ks[i] = k; plane[i] = planes[i]
                continue
            }
            valid[i] = false; intact[i] = false
            if (!fresh) {
                // Hors des lignes touchées, la couche est restée vide : rien d'autre à effacer.
                val y0 = top[i].coerceIn(0, sc.maxH); val y1 = bottom[i].coerceIn(0, sc.maxH)
                if (y1 > y0) java.util.Arrays.fill(sc.buf, y0 * cw, y1 * cw, 0)
                far(i, y0, y1)
            }
            sc.resize(ch)
            ks[i] = k; plane[i] = planes[i]
            top[i] = ch; bottom[i] = 0
        }
        // Les couches d'un plan d'avant qui ne servent plus : elles seront refaites si elles reviennent.
        for (i in n until MAX) { valid[i] = false; intact[i] = false }
        count = n
    }

    /** Plus aucune couche : le décor n'en a pas (elles seront effacées si un autre en reprend). */
    fun none() {
        cached = false
        for (i in 0 until MAX) { valid[i] = false; intact[i] = false }
        for (i in 0 until count) if (bottom[i] > top[i]) {
            val s = screens[i]
            java.util.Arrays.fill(s.buf, top[i] * s.w, bottom[i] * s.w, 0)
            far(i, top[i], bottom[i])
        }
        for (i in 0 until count) { top[i] = 0; bottom[i] = 0 }
        count = 0
    }

    /** Note que les lignes [y0] à [y1] (exclue) de la couche [i] ont reçu quelque chose. */
    fun touch(i: Int, y0: Int, y1: Int) {
        val h = screens[i].h
        val a = maxOf(0, y0); val b = minOf(h, y1)
        if (b <= a) return
        if (cached) { if (a < ft[i]) ft[i] = a; if (b > fb[i]) fb[i] = b; if (!live[i]) return }
        if (a < top[i]) top[i] = a
        if (b > bottom[i]) bottom[i] = b
    }

    /** Remplit toute la couche [i] de [color] (le ciel, sur la plus lointaine). */
    fun fill(i: Int, color: Int) {
        if (cached && !live[i]) { cmds[i].fill = color; return }
        val s = screens[i]
        s.clear(color)
        far(i, 0, s.h)
        top[i] = 0; bottom[i] = s.h
    }

    /**
     * Pose les couches, du fond vers le devant, sur l'image [out] de [ow] × [oh] à [ko] pixels par pixel de la bande :
     * pour les images fixes (les aperçus des décors), qui n'ont qu'une image. Une couche plus fine
     * que [out] y est échantillonnée.
     */
    fun paint(out: IntArray, ow: Int, oh: Int, ko: Int) {
        for (i in 0 until count) if (used(i)) lay(out, ow, oh, ko, screens[i], ks[i])
    }

    /** Un plan des couches d'un décor, et la couche de chacun de ses éléments, dans l'ordre où [RpgBackdrop] les dessine. */
    class Plan(look: RpgArt.WorldLook, val split: Boolean = false) {
        /** La finesse de chaque couche, du fond vers le devant ; la dernière, si elle est à la finesse de la bande, est la bande. */
        val ks: IntArray
        /** La vitesse de l'élément le plus proche de chaque couche (celle de son plan de lumière). */
        val speeds: FloatArray
        /** Combien de couches sous la bande. */
        val decks: Int
        /** La couche de chaque bande du décor. */
        val layerSeg = IntArray(look.layers.size) { -1 }
        /**
         * Ce qui se dessine juste avant chaque bande (puis après la dernière, puis devant le chemin), du plus lent au plus
         * rapide, c'est-à-dire du plus loin au plus près, quelle que soit sa sorte : un élément posé à sa place
         * ([RpgArt.Prop.at] ; le code est son rang), ou les éléments d'une finesse d'un plan tiré au sort (code
         * [planeCode]). Sans ce tri, les arbres du lointain passaient devant les buissons du chemin.
         */
        val order: Array<IntArray>
        /** La couche de chaque entrée de [order]. */
        val orderSeg: Array<IntArray>
        var pathSeg = -1
            private set
        /**
         * Le portail d'un étage bonus ([RpgBackdrop.portal]) : sa couche, à la finesse [PORTAL_GRAIN] et au plan de
         * [PORTAL_SPEED], et la bande avant laquelle il se dessine (la première, après celle du fond, qui défile plus vite que lui ; le nombre de
         * bandes s'il n'y en a pas). Elle ne coûte rien tant qu'aucun portail ne passe.
         */
        var portalSeg = -1
            private set
        var portalBefore = -1
            private set
        /**
         * Avec [split] (couches gardées d'une image à l'autre), les couches à part : celle des étoiles et de la lune, juste
         * après le ciel, et celle des nuages calculés, juste après leur bande ; -1 sans elles.
         */
        var starSeg = -1
            private set
        var cloudSeg = -1
            private set
        /** Les couches qui ne prennent pas la lumière (celle des étoiles). */
        val unlit: BooleanArray

        init {
            val kl = ArrayList<Int>(); val sl = ArrayList<Float>()
            var own = false
            // Avec [split], un plan par couche (pour les couches plus fines que la bande) : chacune ne fait que glisser
            // quand le décor défile, et une couche qui ne bouge pas peut garder ses pixels.
            fun step(k: Int, speed: Float): Int {
                if (kl.isEmpty() || kl[kl.size - 1] != k || own || (split && k > 1 && sl[sl.size - 1] != speed)) { kl += k; sl += speed }
                else if (speed > sl[sl.size - 1]) sl[sl.size - 1] = speed
                own = false
                return kl.size - 1
            }
            fun alone(k: Int): Int { kl += k; sl += 0f; own = true; return kl.size - 1 }
            val live = look.skin?.let { RpgArt.LIVE_SKIES[it] }
            var stars = -1
            val slots = look.layers.size + 2
            val orders = arrayOfNulls<IntArray>(slots)
            val segs = arrayOfNulls<IntArray>(slots)
            fun props(i: Int) {
                // (code, vitesse, finesse) ; seuls les éléments qui ont leurs places : ceux des plans viennent avec leur plan.
                val codes = ArrayList<Int>(); val sp = ArrayList<Float>(); val gr = ArrayList<Int>()
                for (pn in look.props.indices) {
                    val p = look.props[pn]
                    if (p.before == i && p.at.isNotEmpty()) { codes += pn; sp += p.speed; gr += p.grain }
                }
                for (pi in look.planes.indices) {
                    val found = LinkedHashSet<Int>()
                    for (g in look.planes[pi].groups) for (m in g.props) {
                        val p = look.props[m]
                        if (p.before == i) found += p.grain
                    }
                    for (g in found) { codes += planeCode(pi, g); sp += look.planes[pi].speed; gr += g }
                }
                // Tri stable : à vitesse égale, l'ordre du décor.
                val by = codes.indices.sortedBy { sp[it] }
                orders[i] = IntArray(by.size) { codes[by[it]] }
                segs[i] = IntArray(by.size) { step(gr[by[it]], sp[by[it]]) }
            }
            for (i in look.layers.indices) {
                props(i)
                // Au loin : avant la première bande qui défile plus vite que lui, jamais derrière celle du fond (dans une
                // salle fermée comme le cabaret, c'est le mur, qui le cachait).
                if (portalBefore < 0 && i > 0 && look.layers[i].speed > PORTAL_SPEED) { portalBefore = i; portalSeg = step(PORTAL_GRAIN, PORTAL_SPEED) }
                layerSeg[i] = step(look.layers[i].grain, look.layers[i].speed)
                if (split && live != null && look.layers[i].grain > 1) {
                    if (i == 0 && (live.cycle || live.moon)) { starSeg = alone(look.layers[0].grain); stars = starSeg }
                    if (live.clouds && i == live.after) cloudSeg = alone(look.layers[i].grain)
                }
            }
            props(look.layers.size)
            if (portalBefore < 0) { portalBefore = look.layers.size; portalSeg = step(PORTAL_GRAIN, PORTAL_SPEED) }
            if (look.path != null) { pathSeg = step(1, 1f); props(look.layers.size + 1) }
            ks = kl.toIntArray()
            speeds = sl.toFloatArray()
            decks = minOf(MAX, if (ks.isNotEmpty() && ks[ks.size - 1] == 1) ks.size - 1 else ks.size)
            order = Array(slots) { orders[it] ?: IntArray(0) }
            orderSeg = Array(slots) { segs[it] ?: IntArray(0) }
            unlit = BooleanArray(ks.size) { it == stars }
        }

        companion object {
            /** Le code d'une entrée de [order] pour les éléments de finesse [grain] du plan [pi] : toujours négatif. */
            fun planeCode(pi: Int, grain: Int) = -1 - (pi * GRAINS + grain)
            fun planeOf(code: Int) = (-1 - code) / GRAINS
            fun grainOf(code: Int) = (-1 - code) % GRAINS
            private const val GRAINS = 16
        }
    }

    companion object {
        /**
         * Au plus tant de couches sous la bande. Une couche ne coûte que les lignes qu'elle reçoit : la limite n'est là que
         * pour les tableaux ; aucun décor n'en demande plus de huit.
         */
        const val MAX = 16
        /**
         * Le portail d'un étage bonus : deux fois plus fin que la bande (son dessin intact), au loin, au plan des lointains
         * (sa demande du 28/11/2026, après deux essais : il défile exactement au pas de ce plan, ses pieds cachés derrière
         * ce qui est plus près).
         */
        const val PORTAL_GRAIN = 2
        const val PORTAL_SPEED = .3f

        /** Pose [s] ([k] pixels par pixel de la bande) sur [out] ([ko] pixels par pixel de la bande), là où elle peint. */
        fun lay(out: IntArray, ow: Int, oh: Int, ko: Int, s: PxScreen, k: Int) {
            for (y in 0 until oh) {
                val sy = y * k / ko
                if (sy >= s.h) break
                val row = sy * s.w; val o = y * ow
                for (x in 0 until ow) {
                    val sx = x * k / ko
                    if (sx >= s.w) break
                    val c = s.buf[row + sx]
                    if (c ushr 24 != 0) out[o + x] = c
                }
            }
        }
    }
}
