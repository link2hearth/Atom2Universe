package com.Atom2Universe.app.games.pixel

import java.util.SplittableRandom
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow

/**
 * Des collines lointaines faites comme un tas de sable qu'un enfant verse à la plage (30/11/2026, sa demande, pour
 * remplacer les collines peintes du grand chêne par des collines tirées d'une graine, qui ne reviennent jamais pareilles).
 *
 * Le seau va et vient au-dessus de la bande : il se pose quelque part, verse en glissant à gauche ou à droite, change
 * parfois de sens, puis repart ailleurs avec une autre quantité. Chaque grain (ou motte de deux ou trois grains) tombe,
 * puis roule vers le côté le plus bas tant que la pente dépasse un seuil tiré à chaque pas : le sable est un peu collant
 * (sa demande : « pas trop fluide, granuleux, pour éviter les pentes droites »), d'où des flancs à ressauts et des
 * épaulements plutôt que des pyramides. Une couleur unie par couche (sa demande : pas de relief ombré).
 *
 * La bande boucle sans raccord sur [Plane.period] pixels de sa couche ; le sable est versé une fois, en fond (une
 * fraction de seconde), puis les tuiles se découpent à la demande. Mesures en pixels de la couche, depuis le bas de la bande.
 */
class PxHills(val plane: Plane) : PxBand {
    /**
     * Une couche de collines : [color] unie, posée sur un socle de [base] pixels, avec en moyenne [mean] pixels de sable
     * par dessus. [slope] : la pente que tient le sable (pixels de haut par colonne de [COL] pixels) ; [session] : les grains
     * d'un versement, en moyenne ; [wander] : la vitesse du seau (colonnes par grain) ; [peak] : la hauteur de sable où
     * l'enfant arrête de verser et va ailleurs (0 : 2,4 fois [mean]). [rows] : la hauteur de la couche.
     * [hidden] : les lignes du bas que la couche de devant cache toujours (son socle) : jamais dessinées ([RpgArt.Hills]
     * le règle) ; à poser avant la première tuile.
     */
    class Plane(
        val seed: Int, val color: Int, val base: Int, val mean: Double, val slope: Double, val session: Int,
        val wander: Double, val peak: Int = 0, override val grain: Int = 4, val rows: Int = 160, val period: Int = 32000,
    ) : PxBand.Spec {
        override val height: Int get() = rows
        override fun build(): PxBand = PxHills(this)
        var hidden = 0
    }

    private val p = plane
    private val cols = p.period / COL
    val count = p.period / PxMountains.TILE
    /**
     * Les tuiles découpées, gardées seulement autour de l'écran : la tuile j dans la case j % [SLOTS] (une tuile se refait
     * en une fraction de milliseconde ; toutes gardées, elles pesaient quelques Mo au bout d'un long trajet). Lues et
     * remplies par le seul fil du dessin.
     */
    private val slotOf = IntArray(SLOTS) { -1 }
    private val slots = arrayOfNulls<PxMountains.Tile>(SLOTS)
    private val started = AtomicBoolean(false)
    @Volatile private var heights: IntArray? = null
    private val colors = intArrayOf(0, p.color)

    override fun tile(i: Int, wait: Boolean): PxMountains.Tile? {
        val j = Math.floorMod(i, count)
        val slot = j % SLOTS
        if (slotOf[slot] == j) return slots[slot]
        val h = heights ?: if (wait) poured() else {
            if (started.compareAndSet(false, true)) POURING.execute { poured() }
            return null
        }
        val made = cut(j, h)
        slotOf[slot] = j; slots[slot] = made
        return made
    }

    @Synchronized
    private fun poured(): IntArray = heights ?: pour().also { heights = it }

    /**
     * La hauteur du relief à l'abscisse [x] de la boucle (en pixels de la couche, depuis le bas de la bande), comme sur
     * ses tuiles ; NaN tant que le sable n'est pas versé.
     */
    fun heightAt(x: Float): Float {
        val h = heights ?: return Float.NaN
        val fx = x - floor(x / p.period) * p.period
        val c = (fx / COL).toInt().coerceIn(0, cols - 1)
        val a = h[c]
        val b = h[(c + 1) % cols]
        return p.base + a + (b - a) * (fx - c * COL) / COL
    }

    /** Le sable versé : la hauteur de chaque colonne de [COL] pixels, sur toute la boucle. */
    private fun pour(): IntArray {
        val n = cols
        val h = IntArray(n)
        val rnd = SplittableRandom(p.seed.toLong() * 7919 + 17)
        var poured = 0L
        val total = (p.mean * n).toLong()
        while (poured < total) {
            var x = rnd.nextDouble() * n
            var v = (rnd.nextDouble() * 2 - 1) * p.wander
            val amount = (p.session * (.25 + rnd.nextDouble().pow(2) * 1.75)).toInt()
            val stop = if (p.peak > 0) p.peak else (p.mean * 2.4).toInt()
            for (k in 0 until amount) {
                // Le seau va et vient.
                x = (x + v) % n
                if (x < 0) x += n
                if (rnd.nextDouble() < .02) v = (rnd.nextDouble() * 2 - 1) * p.wander
                if (rnd.nextDouble() < .004) v = -v
                var i = x.toInt().coerceAtMost(n - 1)
                // Une motte : un grain le plus souvent, parfois deux ou trois collés.
                val g = if (rnd.nextDouble() < .7) 1 else 2 + rnd.nextInt(2)
                while (true) {
                    val hi = h[i]
                    val l = if (i == 0) n - 1 else i - 1
                    val r = if (i == n - 1) 0 else i + 1
                    // Collant : le seuil change à chaque pas.
                    val t = p.slope * (.55 + rnd.nextDouble() * .9)
                    val dl = hi - h[l]
                    val dr = hi - h[r]
                    i = if (dl > t && (dl > dr || (dl == dr && rnd.nextBoolean()))) l else if (dr > t) r else break
                }
                h[i] += g
                poured += g
                // Le tas est assez haut : l'enfant va verser ailleurs.
                if (h[i] >= stop) break
            }
        }
        return h
    }

    /** La tuile [j] : ses colonnes, la hauteur prise entre deux colonnes de sable. */
    private fun cut(j: Int, h: IntArray): PxMountains.Tile {
        val tw = PxMountains.TILE
        val rows = p.rows
        val tops = IntArray(tw)
        for (cx in 0 until tw) {
            val fx = j * tw + cx
            val c = fx / COL
            val a = h[c]
            val b = h[(c + 1) % cols]
            val z = p.base + a + (b - a) * (fx % COL) / COL.toDouble()
            tops[cx] = (rows - z).toInt().coerceIn(0, rows - 1)
        }
        val top = tops.min()
        // Le bas toujours caché par la couche de devant n'est pas gardé (ni dessiné).
        val th = max(1, rows - p.hidden - top)
        val codes = ByteArray(tw * th)
        for (cx in 0 until tw) for (y in max(0, tops[cx] - top) until th) codes[y * tw + cx] = 1
        return PxMountains.Tile(PxSprite.indexed(tw, th, codes, colors), top)
    }

    companion object {
        /** La largeur d'une colonne de sable, en pixels de la couche. */
        const val COL = 4
        /** Les tuiles gardées par couche : bien plus que celles d'un écran. */
        private const val SLOTS = 64
        private val POURING = Executors.newSingleThreadExecutor { r -> Thread(r, "PxHills").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
    }
}
