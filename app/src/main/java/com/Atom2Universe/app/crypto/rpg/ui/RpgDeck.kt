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

    /**
     * Prépare les couches du plan [plan] pour une bande de [w] × [h] (en pixels de la bande), [planes] : le plan de
     * lumière de chacune. Chaque couche n'est effacée que sur les lignes qu'elle avait reçues.
     */
    fun begin(plan: Plan, planes: IntArray, w: Int, h: Int) {
        val n = plan.decks
        for (i in 0 until n) {
            val k = plan.ks[i]; val cw = w * k; val ch = h * k
            var s = screens.getOrNull(i)
            if (s == null || s.w != cw || s.maxH < ch) {
                s = PxScreen(cw, ch, ch)
                if (i < screens.size) screens[i] = s else screens.add(s)
                depths[i] = null
                top[i] = 0; bottom[i] = 0
            } else {
                // Hors des lignes touchées, la couche est restée vide : rien d'autre à effacer.
                val y0 = top[i].coerceIn(0, s.maxH); val y1 = bottom[i].coerceIn(0, s.maxH)
                if (y1 > y0) java.util.Arrays.fill(s.buf, y0 * cw, y1 * cw, 0)
                far(i, y0, y1)
            }
            s.resize(ch)
            ks[i] = k; plane[i] = planes[i]
            top[i] = ch; bottom[i] = 0
        }
        count = n
    }

    /** Plus aucune couche : le décor n'en a pas (elles seront effacées si un autre en reprend). */
    fun none() {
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
        if (a < top[i]) top[i] = a
        if (b > bottom[i]) bottom[i] = b
    }

    /** Remplit toute la couche [i] de [color] (le ciel, sur la plus lointaine). */
    fun fill(i: Int, color: Int) {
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
    class Plan(look: RpgArt.WorldLook) {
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

        init {
            val kl = ArrayList<Int>(); val sl = ArrayList<Float>()
            fun step(k: Int, speed: Float): Int {
                if (kl.isEmpty() || kl[kl.size - 1] != k) { kl += k; sl += speed } else if (speed > sl[sl.size - 1]) sl[sl.size - 1] = speed
                return kl.size - 1
            }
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
            }
            props(look.layers.size)
            if (portalBefore < 0) { portalBefore = look.layers.size; portalSeg = step(PORTAL_GRAIN, PORTAL_SPEED) }
            if (look.path != null) { pathSeg = step(1, 1f); props(look.layers.size + 1) }
            ks = kl.toIntArray()
            speeds = sl.toFloatArray()
            decks = minOf(MAX, if (ks.isNotEmpty() && ks[ks.size - 1] == 1) ks.size - 1 else ks.size)
            order = Array(slots) { orders[it] ?: IntArray(0) }
            orderSeg = Array(slots) { segs[it] ?: IntArray(0) }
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
