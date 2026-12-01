package com.Atom2Universe.app.games.pixel

/**
 * La lumière d'une image déjà peinte, pour tous les jeux en pixel art : une lumière d'ambiance (la nuit, l'orage),
 * et des sources qui rendent leur clarté aux pixels autour d'elles (un feu, une bougie, une lanterne).
 *
 *     light.clear()                                   // au début de l'image : plus aucune source
 *     … peindre le décor ; pour chaque feu : light.add(x, y, 28, PxLight.FIRE)
 *     light.ambient(.36f, .44f, .72f)                 // la nuit : chaque couleur garde cette part de son rouge, vert, bleu
 *     light.apply(screen, w, h)
 *
 * L'ambiance ne fait qu'assombrir. Une source fait remonter la clarté de chaque pixel vers celle de sa lumière : la
 * nuit un bleu devient bleu nuit, près d'une lanterne il redevient bleu ; près d'un feu, les rouges et les jaunes
 * reviennent plus que les bleus. Sa force baisse doucement du centre au bord ([glow]). Au plus, un pixel retrouve
 * les couleurs du dessin, ou un peu plus dans un décor peint sombre ([boost]). En plein jour une source ne change rien.
 *
 * La profondeur : chaque pixel peut dire à quel plan il appartient (0 : le premier plan, celui des personnages ;
 * 255 : le lointain), et chaque source aussi. Une source éclaire alors selon la distance en trois dimensions : un feu
 * dans la forêt du fond éclaire ses arbres, pas le chemin ; une lanterne portée éclaire le sol, pas les montagnes.
 */
class PxLight {
    /** L'ambiance en haut de l'image puis à partir de [horizon] (rouge, vert, bleu, de 0 à 1) ; entre les deux, elle glisse. */
    private val amb = floatArrayOf(1f, 1f, 1f, 1f, 1f, 1f)
    private var horizon = 1
    private var count = 0
    private val sx = IntArray(MAX); private val sy = IntArray(MAX); private val sr = IntArray(MAX); private val sc = IntArray(MAX)
    private val sd = IntArray(MAX)
    private val sq = IntArray(MAX)
    /** Les sources qui portent sur la ligne en cours. */
    private val row = IntArray(MAX)
    /** Ce que chaque source rend au centre, en rouge, vert et bleu (le même pour tous ses pixels, calculé une fois par image). */
    private val tr = IntArray(MAX); private val tg = IntArray(MAX); private val tb = IntArray(MAX)
    /** Le carré du rayon de chaque source, et de quoi diviser par lui sans division ([glow] à l'identique). */
    private val rr = IntArray(MAX); private val mul = LongArray(MAX); private val shf = IntArray(MAX)
    /** Pour les sources de la ligne en cours : leurs colonnes, de [lo] à [hi], et le carré de leur écart en hauteur. */
    private val lo = IntArray(MAX); private val hi = IntArray(MAX); private val dy2 = IntArray(MAX)

    /**
     * Au centre d'une source, de combien les pixels peuvent dépasser les couleurs du dessin, de 0 à 1 : une forêt
     * peinte de nuit s'éclaire au-delà de son dessin. 0 : une source rend au plus les couleurs du dessin.
     */
    var boost = 0f

    /** Oublie les sources de l'image précédente. */
    fun clear() { count = 0 }

    /**
     * Reprend les sources et le [boost] de [src] pour une image [k] fois plus fine que la sienne : chaque source au même
     * endroit, [k] fois plus loin en pixels, avec un rayon [k] fois plus grand (son ambiance reste à donner).
     */
    fun scaledFrom(src: PxLight, k: Int) {
        count = src.count; boost = src.boost
        for (i in 0 until count) {
            sx[i] = src.sx[i] * k; sy[i] = src.sy[i] * k; sr[i] = src.sr[i] * k; sc[i] = src.sc[i]
            sd[i] = src.sd[i]; sq[i] = src.sq[i] * k
        }
    }

    /**
     * Une source en ([x], [y]) qui éclaire jusqu'à [radius] pixels, de la couleur [color] (0xRRGGBB). [depth] : son
     * plan, de 0 (le premier) à 255 (le lointain), en pixels comme le rayon ; -1 : elle éclaire tous les plans.
     * [deep] : jusqu'où elle porte en profondeur, s'il est moins loin que [radius] (une lanterne qui éclaire large le
     * long du chemin sans atteindre les arbres du fond). [farther] : [deep] peut aussi dépasser [radius] (un feu de camp
     * posé au loin qui éclaire pourtant le chemin et ceux qui y passent).
     */
    fun add(x: Int, y: Int, radius: Int, color: Int = FIRE, depth: Int = -1, deep: Int = radius, farther: Boolean = false) {
        if (count == MAX || radius <= 0) return
        sx[count] = x; sy[count] = y; sr[count] = radius; sc[count] = color; sd[count] = depth
        sq[count] = if (farther) deep.coerceAtLeast(1) else deep.coerceIn(1, radius); count++
    }

    /**
     * Une des sources atteint-elle un pixel du plan [plane] (0 le premier, 255 le lointain) ? Faux : sur ce plan, seule
     * l'ambiance compte (elle peut alors être posée par la carte graphique).
     */
    fun reaches(plane: Int): Boolean {
        for (k in 0 until count) {
            if (sd[k] < 0) return true
            val dz = if (plane > sd[k]) plane - sd[k] else sd[k] - plane
            if (dz < sq[k]) return true
        }
        return false
    }

    /** La même ambiance partout. */
    fun ambient(r: Float, g: Float, b: Float) = ambient(r, g, b, r, g, b, 1)

    /** Une ambiance qui glisse du haut de l'image ([topR]…) à la ligne [horizon] ([lowR]…), puis reste la même jusqu'en bas. */
    fun ambient(topR: Float, topG: Float, topB: Float, lowR: Float, lowG: Float, lowB: Float, horizon: Int) {
        amb[0] = topR; amb[1] = topG; amb[2] = topB; amb[3] = lowR; amb[4] = lowG; amb[5] = lowB
        this.horizon = horizon.coerceAtLeast(1)
    }

    /**
     * Éclaire les [w] × [h] premiers pixels de [s]. Le vide reste vide.
     * [map], s'il y en a un, reçoit chaque couleur éclairée et rend celle à montrer (une palette réduite).
     * [depth] : le plan de chaque pixel (un octet, 0 à 255) ; sans lui, tous sont au plan [flat]. Une unité de plan
     * vaut [dzScale] pixels de cette image (2 sur une couche deux fois plus fine).
     * [emissive] : à partir de ce plan, les pixels qui ont la couleur d'une flamme ou d'une lampe ([emits]) gardent
     * leur clarté, la nuit aussi (une fenêtre allumée, une torche peinte) ; 256 : aucun.
     * [dither], s'il y en a un, remplace [map] : chaque couleur éclairée est ramenée à sa palette en tramant ([PxDither]),
     * pour qu'un dégradé ne fasse pas de marche.
     * [from] : la première ligne à éclairer (au-dessus, rien ne change).
     */
    fun apply(s: PxScreen, w: Int, h: Int, map: ((Int) -> Int)? = null, depth: ByteArray? = null, flat: Int = 255,
              dzScale: Int = 1, emissive: Int = 256, dither: PxDither? = null, from: Int = 0) {
        val buf = s.buf
        // Ce qu'une source rend au centre : le plein jour, et la part de [boost] en plus.
        val top = 256 + (boost * 256f).toInt()
        for (k in 0 until count) {
            val col = sc[k]
            tr[k] = top * (col shr 16 and 255) / 255; tg[k] = top * (col shr 8 and 255) / 255; tb[k] = top * (col and 255) / 255
            // d × 256 / r² par une multiplication et un décalage (Granlund-Montgomery) : le même quotient, exact, pour
            // tout d < r². Au-delà de 23 bits (rayon de près de 3 000 pixels), la vraie division.
            val q = sr[k] * sr[k]; rr[k] = q
            val l = 32 - Integer.numberOfLeadingZeros(maxOf(1, q - 1))
            if (l <= 23) { shf[k] = 2 * l + 8; mul[k] = ((1L shl shf[k]) + q - 1) / q } else shf[k] = -1
        }
        for (y in maxOf(0, from) until h) {
            val t = (y.toFloat() / horizon).coerceAtMost(1f)
            val r = ((amb[0] + (amb[3] - amb[0]) * t) * 256f).toInt()
            val g = ((amb[1] + (amb[4] - amb[1]) * t) * 256f).toInt()
            val b = ((amb[2] + (amb[5] - amb[2]) * t) * 256f).toInt()
            // Les sources qui portent sur cette ligne, et les colonnes qu'elles touchent : ailleurs, l'ambiance seule.
            var from = w; var to = -1; var n = 0; var seen = false
            for (k in 0 until count) {
                val dy = y - sy[k]
                if (dy < -sr[k] || dy > sr[k]) continue
                seen = true
                // Ses colonnes sur cette ligne : celles de son disque (dx² + dy² < r², la profondeur ne fait qu'éloigner).
                val m = rr[k] - dy * dy
                if (m > 0) {
                    var half = kotlin.math.sqrt((m - 1).toDouble()).toInt()
                    while (half * half > m - 1) half--
                    while ((half + 1) * (half + 1) <= m - 1) half++
                    lo[n] = sx[k] - half; hi[n] = sx[k] + half; dy2[n] = dy * dy
                    row[n++] = k
                }
                if (sx[k] - sr[k] < from) from = sx[k] - sr[k]
                if (sx[k] + sr[k] > to) to = sx[k] + sr[k]
            }
            // En plein jour, seuls les pixels qu'une source touche changent.
            val plain = r >= 256 && g >= 256 && b >= 256
            if (plain && !seen) continue
            var i = y * w - 1
            for (x in 0 until w) {
                i++
                val c = buf[i]
                if (c == 0) continue
                val inside = x in from..to
                if (plain && !inside) continue
                var pr = r; var pg = g; var pb = b
                val dp = if (depth == null) flat else depth[i].toInt() and 255
                if (dp >= emissive && emits(c)) { if (pr < 256) pr = 256; if (pg < 256) pg = 256; if (pb < 256) pb = 256 }
                if (inside) for (m in 0 until n) {
                    // Hors de son carré, une source ne porte pas : rien à calculer.
                    if (x < lo[m] || x > hi[m]) continue
                    val k = row[m]
                    val rad = sr[k]
                    val dx = x - sx[k]
                    // Une source qui porte aussi loin en profondeur qu'en largeur (presque toutes) : sans division.
                    val dz = if (sd[k] < 0) 0 else if (sq[k] == rad) (dp - sd[k]) * dzScale else (dp - sd[k]) * dzScale * rad / sq[k]
                    if (dz >= rad || dz <= -rad) continue
                    // [glow], sans appel ni division.
                    val d = dx * dx + dy2[m] + dz * dz
                    val r2 = rr[k]
                    if (d >= r2) continue
                    val qq = 256 - (if (shf[k] >= 0) ((d.toLong() shl 8) * mul[k] ushr shf[k]).toInt() else (d * 256L / r2).toInt())
                    val f = (qq * qq shr 8) * GLOW_STEPS / 256 * 256 / GLOW_STEPS
                    if (f == 0) continue
                    if (tr[k] > pr) pr += (tr[k] - pr) * f shr 8
                    if (tg[k] > pg) pg += (tg[k] - pg) * f shr 8
                    if (tb[k] > pb) pb += (tb[k] - pb) * f shr 8
                }
                val lr = minOf(255, (c shr 16 and 255) * pr shr 8)
                val lg = minOf(255, (c shr 8 and 255) * pg shr 8)
                val lb = minOf(255, (c and 255) * pb shr 8)
                val lit = (0xFF shl 24) or (lr shl 16) or (lg shl 8) or lb
                buf[i] = if (dither != null) dither.at(lit, x, y) else if (map == null) lit else map(lit)
            }
        }
    }

    companion object {
        /**
         * La force d'une source de rayon [r] à ([dx], [dy], [dz]) de son centre, de 0 (hors de portée) à 256 : pleine
         * au centre, à moitié vers la moitié du rayon, presque rien au bord ; en [GLOW_STEPS] paliers, comme en pixel art.
         */
        fun glow(dx: Int, dy: Int, dz: Int, r: Int): Int {
            val d = dx * dx + dy * dy + dz * dz; val rr = r * r
            if (d >= rr) return 0
            // Sur 32 bits tant que le calcul y tient (toujours, aux rayons des jeux) : le même résultat, plus vite.
            val q = 256 - (if (rr < 1 shl 23) (d shl 8) / rr else (d * 256L / rr).toInt())
            val f = q * q shr 8
            return f * GLOW_STEPS / 256 * 256 / GLOW_STEPS
        }

        /**
         * Une couleur de flamme ou de lampe allumée : orange ou jaune, vive, sans bleu. La nuit, un pixel peint de
         * cette couleur dans le lointain d'un décor sombre est une lumière : il garde sa clarté.
         */
        fun emits(c: Int): Boolean {
            val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255
            return r >= 230 && g >= 150 && b <= 110 && r - b >= 140
        }

        /** Le plus de sources à la fois. */
        const val MAX = 32
        /** Les paliers de la lumière d'une source, du bord au centre. */
        const val GLOW_STEPS = 8
        /** La lumière d'une flamme : chaude, plus rouge que bleue. */
        const val FIRE = 0xFFC878
        /** La lumière d'une bougie, d'une lampe à huile : plus douce qu'un feu. */
        const val CANDLE = 0xFFDCA0
        /** La lumière d'une lanterne : presque blanche (un bleu y reste bleu), à peine chaude. */
        const val LANTERN = 0xFFF2E0
    }
}
