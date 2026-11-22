package com.Atom2Universe.app.games.pixel

/**
 * La lumière d'une image déjà peinte, pour tous les jeux en pixel art : une lumière d'ambiance (la nuit, l'orage),
 * et des sources qui la repoussent autour d'elles (un feu, une bougie, une lanterne).
 *
 *     light.clear()                                   // au début de l'image : plus aucune source
 *     … peindre le décor ; pour chaque feu : light.add(x, y, 28, PxLight.FIRE)
 *     light.ambient(.36f, .44f, .72f)                 // la nuit : chaque couleur garde cette part de son rouge, vert, bleu
 *     light.apply(screen, w, h)
 *
 * L'ambiance ne fait qu'assombrir (jamais plus de 1 : rien n'est plus clair qu'en plein jour). Une source rend sa
 * part de lumière, par paliers nets du centre vers le bord, sans jamais dépasser le plein jour non plus : au pied
 * d'un feu on retrouve les vraies couleurs du dessin, un peu plus loin elles tirent vers la couleur de la flamme.
 * En plein jour une source ne change donc rien.
 *
 * Une lanterne portée (une source « du premier plan ») fait autrement : elle rend aux pixels leur clarté, sans les
 * teinter. La nuit un bleu devient bleu nuit ; sous la lanterne il redevient bleu, et plus clair encore dans un décor
 * peint sombre ([boost]). Elle n'éclaire que les pixels marqués dans le masque passé à [apply] : le sol et ce qui s'y
 * tient, jamais le ciel ni les montagnes au loin. Sa force baisse doucement du centre au bord ([glow]).
 */
class PxLight {
    /** L'ambiance en haut de l'image puis à partir de [horizon] (rouge, vert, bleu, de 0 à 1) ; entre les deux, elle glisse. */
    private val amb = floatArrayOf(1f, 1f, 1f, 1f, 1f, 1f)
    private var horizon = 1
    private var count = 0
    private val sx = IntArray(MAX); private val sy = IntArray(MAX); private val sr = IntArray(MAX); private val sc = IntArray(MAX)
    private val sf = BooleanArray(MAX)

    /**
     * Au centre d'une lanterne, de combien les pixels peuvent dépasser les couleurs du dessin, de 0 à 1 : une forêt
     * peinte de nuit s'éclaire au-delà de son dessin. 0 : la lanterne rend au plus les couleurs du dessin.
     */
    var boost = 0f

    /** Oublie les sources de l'image précédente. */
    fun clear() { count = 0 }

    /**
     * Une source en ([x], [y]) qui éclaire jusqu'à [radius] pixels, de la couleur [color]. [front] : une lanterne
     * portée, qui n'éclaire que le premier plan (les pixels marqués dans le masque de [apply]) et rend leur clarté.
     */
    fun add(x: Int, y: Int, radius: Int, color: Int = FIRE, front: Boolean = false) {
        if (count == MAX || radius <= 0) return
        sx[count] = x; sy[count] = y; sr[count] = radius; sc[count] = color; sf[count] = front; count++
    }

    /** La même ambiance partout. */
    fun ambient(r: Float, g: Float, b: Float) = ambient(r, g, b, r, g, b, 1)

    /** Une ambiance qui glisse du haut de l'image ([topR]…) à la ligne [horizon] ([lowR]…), puis reste la même jusqu'en bas. */
    fun ambient(topR: Float, topG: Float, topB: Float, lowR: Float, lowG: Float, lowB: Float, horizon: Int) {
        amb[0] = topR; amb[1] = topG; amb[2] = topB; amb[3] = lowR; amb[4] = lowG; amb[5] = lowB
        this.horizon = horizon.coerceAtLeast(1)
    }

    /**
     * Éclaire les [w] × [h] premiers pixels de [s]. [map], s'il y en a un, reçoit chaque couleur éclairée et rend
     * celle à montrer (ramener l'image à une palette réduite). [front] : le premier plan, un octet par pixel (non nul :
     * il en est), le seul que prennent les lanternes ; sans lui, elles n'éclairent rien. Le vide reste vide.
     */
    fun apply(s: PxScreen, w: Int, h: Int, map: ((Int) -> Int)? = null, front: ByteArray? = null) {
        val buf = s.buf
        // Ce qu'une lanterne rend au centre : le plein jour, et la part de [boost] en plus.
        val top = 256 + (boost * 256f).toInt()
        for (y in 0 until h) {
            val t = (y.toFloat() / horizon).coerceAtMost(1f)
            val r = ((amb[0] + (amb[3] - amb[0]) * t) * 256f).toInt()
            val g = ((amb[1] + (amb[4] - amb[1]) * t) * 256f).toInt()
            val b = ((amb[2] + (amb[5] - amb[2]) * t) * 256f).toInt()
            // Les colonnes où une source peut porter sur cette ligne : ailleurs, l'ambiance seule.
            var from = w; var to = -1
            for (n in 0 until count) {
                val dy = y - sy[n]
                if (dy < -sr[n] || dy > sr[n]) continue
                if (sx[n] - sr[n] < from) from = sx[n] - sr[n]
                if (sx[n] + sr[n] > to) to = sx[n] + sr[n]
            }
            // En plein jour, seuls les pixels qu'une source touche changent.
            val plain = r >= 256 && g >= 256 && b >= 256
            if (plain && from > to) continue
            var i = y * w - 1
            for (x in 0 until w) {
                i++
                val c = buf[i]
                // Le vide reste vide : une bande posée sur sa couche fine n'est peinte qu'en partie.
                if (c == 0) continue
                var pr = r; var pg = g; var pb = b
                if (x in from..to) {
                    // Les feux et les bougies : leur lumière s'ajoute, sans dépasser le plein jour.
                    for (n in 0 until count) {
                        if (sf[n]) continue
                        val k = ring(x - sx[n], y - sy[n], sr[n])
                        if (k == 0) continue
                        val col = sc[n]
                        pr += (col shr 16 and 255) * k shr 2; pg += (col shr 8 and 255) * k shr 2; pb += (col and 255) * k shr 2
                    }
                    if (pr > 256) pr = 256
                    if (pg > 256) pg = 256
                    if (pb > 256) pb = 256
                    // Les lanternes, sur le premier plan : la clarté remonte vers celle du centre, d'autant plus près d'elles.
                    if (front != null && front[i].toInt() != 0) for (n in 0 until count) {
                        if (!sf[n]) continue
                        val f = glow(x - sx[n], y - sy[n], sr[n])
                        if (f == 0) continue
                        val col = sc[n]
                        val tr = top * (col shr 16 and 255) / 255; val tg = top * (col shr 8 and 255) / 255; val tb = top * (col and 255) / 255
                        if (tr > pr) pr += (tr - pr) * f shr 8
                        if (tg > pg) pg += (tg - pg) * f shr 8
                        if (tb > pb) pb += (tb - pb) * f shr 8
                    }
                } else if (plain) continue
                val lr = minOf(255, (c shr 16 and 255) * pr shr 8)
                val lg = minOf(255, (c shr 8 and 255) * pg shr 8)
                val lb = minOf(255, (c and 255) * pb shr 8)
                val lit = (0xFF shl 24) or (lr shl 16) or (lg shl 8) or lb
                buf[i] = if (map == null) lit else map(lit)
            }
        }
    }

    companion object {
        /**
         * La force d'un feu de rayon [r] à ([dx], [dy]) de son centre, de 0 (hors de portée) à 4 : quatre paliers,
         * toute la lumière jusqu'à mi-rayon, puis trois anneaux de plus en plus faibles.
         */
        fun ring(dx: Int, dy: Int, r: Int): Int {
            val d = dx * dx + dy * dy; val rr = r * r
            return if (d >= rr) 0 else 4 - d * 4 / rr
        }

        /**
         * La force d'une lanterne de rayon [r] à ([dx], [dy]) de son centre, de 0 (hors de portée) à 256 : pleine au
         * centre, à moitié vers la moitié du rayon, presque rien au bord ; en [GLOW_STEPS] paliers, comme en pixel art.
         * [PxScreen.lamp] s'en sert aussi.
         */
        fun glow(dx: Int, dy: Int, r: Int): Int {
            val d = dx * dx + dy * dy; val rr = r * r
            if (d >= rr) return 0
            val q = 256 - (d * 256L / rr).toInt()
            val f = q * q shr 8
            return f * GLOW_STEPS / 256 * 256 / GLOW_STEPS
        }

        /** Le plus de sources à la fois. */
        const val MAX = 24
        /** Les paliers de la lumière d'une lanterne, du bord au centre. */
        const val GLOW_STEPS = 8
        /** La lumière d'une flamme : chaude, plus rouge que bleue. */
        const val FIRE = 0xFFC878
        /** La lumière d'une lanterne : presque blanche (un bleu y reste bleu), à peine chaude. */
        const val LANTERN = 0xFFF2E0
    }
}
