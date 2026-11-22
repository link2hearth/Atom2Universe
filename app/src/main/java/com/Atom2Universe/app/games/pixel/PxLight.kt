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
 */
class PxLight {
    /** L'ambiance en haut de l'image puis à partir de [horizon] (rouge, vert, bleu, de 0 à 1) ; entre les deux, elle glisse. */
    private val amb = floatArrayOf(1f, 1f, 1f, 1f, 1f, 1f)
    private var horizon = 1
    private var count = 0
    private val sx = IntArray(MAX); private val sy = IntArray(MAX); private val sr = IntArray(MAX); private val sc = IntArray(MAX)

    /** Oublie les sources de l'image précédente. */
    fun clear() { count = 0 }

    /** Une source en ([x], [y]) qui éclaire jusqu'à [radius] pixels, de la couleur [color]. */
    fun add(x: Int, y: Int, radius: Int, color: Int = FIRE) {
        if (count == MAX || radius <= 0) return
        sx[count] = x; sy[count] = y; sr[count] = radius; sc[count] = color; count++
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
     * celle à montrer (ramener l'image à une palette réduite).
     */
    fun apply(s: PxScreen, w: Int, h: Int, map: ((Int) -> Int)? = null) {
        val buf = s.buf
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
            var i = y * w
            for (x in 0 until w) {
                var pr = r; var pg = g; var pb = b
                if (x in from..to) {
                    for (n in 0 until count) {
                        val dx = x - sx[n]; val dy = y - sy[n]
                        val d = dx * dx + dy * dy; val rr = sr[n] * sr[n]
                        if (d >= rr) continue
                        // Quatre paliers : toute la lumière jusqu'à mi-rayon, puis trois anneaux de plus en plus faibles.
                        val k = 4 - d * 4 / rr
                        val c = sc[n]
                        pr += (c shr 16 and 255) * k shr 2; pg += (c shr 8 and 255) * k shr 2; pb += (c and 255) * k shr 2
                    }
                    if (pr > 256) pr = 256
                    if (pg > 256) pg = 256
                    if (pb > 256) pb = 256
                }
                val c = buf[i]
                val lit = (0xFF shl 24) or ((c shr 16 and 255) * pr shr 8 shl 16) or ((c shr 8 and 255) * pg shr 8 shl 8) or ((c and 255) * pb shr 8)
                buf[i++] = if (map == null) lit else map(lit)
            }
        }
    }

    companion object {
        /** Le plus de sources à la fois. */
        const val MAX = 24
        /** La lumière d'une flamme : chaude, plus rouge que bleue. */
        const val FIRE = 0xFFC878
    }
}
