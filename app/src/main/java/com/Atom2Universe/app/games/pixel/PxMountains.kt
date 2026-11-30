package com.Atom2Universe.app.games.pixel

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReferenceArray
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Une chaîne de montagnes calculée, qui ne se répète jamais (29/11/2026, sa demande : la « Montagne verte » de
 * l'Aventure revenait vite, en miroir ; « que ça ait l'air dessiné à la main, pas une forme arrondie sans logique »).
 *
 * Un vrai relief, vu de face : des sommets tirés au sort par cases le long de la chaîne, chacun un cône aux flancs creusés
 * (un flanc raide, l'autre en longue épaule), parcouru d'arêtes qui rayonnent du sommet et de ravines entre elles ;
 * certains s'étirent en crêtes à plusieurs pointes ; deux sommets proches se rejoignent par un col ; des contreforts bas
 * courent partout. Chaque colonne est un rayon lancé du devant vers le fond ([render]) : ce qui est devant cache ce qui
 * est derrière, comme sur un vrai paysage. La lumière vient de la gauche : chaque point prend l'un des quatre tons de sa
 * matière (herbe, roche sur les pentes raides et en altitude, forêt sombre au pied), en aplats ; les pixels isolés sont
 * ensuite repris par leurs voisins ([clean]), comme un dessin nettoyé à la main. Couleurs prises à la montagne du pack
 * craftpix « summer5 ».
 *
 * Coût (sa remarque du 29/11 : les tuiles venaient une à une, lentement, et le calcul était trop lourd) : la chaîne est
 * cyclique, elle boucle sans raccord sur [Plane.period] unités (8 000 pixels de la bande : sommets tirés par cases
 * modulo leur nombre, bruits périodiques). Toute la bande est calculée une seule fois, en fond, puis gardée dans un
 * fichier ([store]) : ensuite elle se relit d'un coup, sans aucun calcul. Tant qu'elle n'est pas prête, les tuiles
 * montrées passent devant ([THREADS] fils), celle qui manque n'est pas posée. Le relief n'est calculé que sur une grille
 * (une colonne par unité, [DEPTHS] profondeurs) ; rayons et lumière lisent la grille, interpolée. Chaque tuile ne garde
 * que ses lignes de relief ([Tile.top]), en couleurs numérotées.
 *
 * Les mesures de [Plane] sont en unités du relief : deux par pixel de la bande. La tuile est dessinée à la finesse
 * [Plane.grain] ([Plane.grain] / 2 pixels par unité) : 4, celle des fonds peints, pour un trait fin.
 */
class PxMountains(val plane: Plane) : PxBand {
    /**
     * Un plan de montagnes. [d0]..[d1] : sa profondeur ; [dref] : la profondeur où une hauteur se voit telle quelle ;
     * [cam] : la hauteur de l'œil. Les sommets : [hmin]..[hmax] de haut, [rmin]..[rmax] de rayon, un ou deux par [cell]
     * unités. [spurs] : la force des arêtes et ravines ; [grit] : le grain fin de la silhouette ([grit], 0 : lisse) ; [foot] : la hauteur des
     * contreforts (part de [hmin]). [light] : les seuils des quatre tons ; [pal] : l'herbe (clair à sombre), [rock] et
     * [forest] (null : aucune). [rows] : la hauteur de la couche, [horizon] : la ligne où le relief nu touche l'œil
     * (en unités, comme le reste).
     */
    class Plane(
        val seed: Int, override val grain: Int, val rows: Int, val horizon: Int,
        val d0: Double, val d1: Double, val dref: Double, val cam: Double,
        val hmin: Double, val hmax: Double, val rmin: Double, val rmax: Double, val cell: Double,
        val pal: IntArray, val rock: IntArray? = null, val forest: IntArray? = null,
        val spurs: Double = 1.0, val grit: Double = .06, val foot: Double = .55,
        val light: DoubleArray = doubleArrayOf(.8, .62, .45),
        /** La longueur de la boucle, en unités : 16 000, soit 8 000 pixels de la bande. */
        val period: Double = 16000.0,
    ) : PxBand.Spec {
        /** La hauteur de la couche en pixels de sa finesse. */
        override val height: Int get() = rows * grain / 2
        override fun build(): PxBand = PxMountains(this)

        /** Tous ses réglages : le nom de son fichier ([store]) change avec eux. */
        internal fun signature(): String = listOf(FORMAT, seed, grain, rows, horizon, d0, d1, dref, cam, hmin, hmax, rmin,
            rmax, cell, pal.toList(), rock?.toList(), forest?.toList(), spurs, grit, foot, light.toList(), period,
            TILE, DEPTHS).joinToString("|")
    }

    /** Une tuile : son dessin, dont la première ligne est la ligne [top] de la couche (au-dessus : le ciel nu). */
    class Tile(val sprite: PxSprite, val top: Int)

    private class Peak(val x: Double, val d: Double, val h: Double, val r: Double, val skew: Double, val spurs: Int,
                       val id: Int, val stretch: Double) {
        /** Jusqu'où il porte, à gauche et à droite (le flanc en épaule va plus loin). */
        val left = x - r * stretch / (1 + skew)
        val right = x + r * stretch / (1 - skew)
    }

    private val p = plane
    /** Pixels de la tuile par unité du relief. */
    private val scale = p.grain / 2.0
    private val peaks = ConcurrentHashMap<Int, Array<Peak>>()
    /** Les cases des sommets sur une boucle, et leur largeur (la boucle en compte un nombre entier). */
    private val cells = max(1, (p.period / p.cell).roundToInt())
    private val cellW = p.period / cells
    /** Les cases à regarder de chaque côté : le sommet le plus étiré, en épaule, porte jusque-là. */
    private val reach = ceil(p.rmax * sqrt(STRETCH) * STRETCH / (1 - SKEW) / cellW).toInt() + 1
    /** Les tuiles de la boucle. */
    val count = (p.period * scale).roundToInt() / TILE
    private val tiles = AtomicReferenceArray<Tile?>(count)
    private val pending: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    private val started = AtomicBoolean(false)
    /** Les couleurs, numérotées : 0 le vide, puis l'herbe, la roche, la forêt. */
    private val colors = intArrayOf(0) + p.pal + (p.rock ?: IntArray(0)) + (p.forest ?: IntArray(0))
    private val rockAt = 1 + p.pal.size
    private val forestAt = rockAt + (p.rock?.size ?: 0)

    /**
     * La tuile [i] (les colonnes `i * TILE` à `(i + 1) * TILE - 1`). [wait] : la calculer tout de suite si elle n'est
     * pas prête (les aperçus) ; sinon null, et elle se calcule en fond.
     */
    override fun tile(i: Int, wait: Boolean): Tile? {
        val j = Math.floorMod(i, count)
        tiles[j]?.let { return it }
        // Sans dossier où la garder (les bancs d'essai), la boucle entière n'est pas calculée : seulement les tuiles demandées.
        val dir = store
        if (dir != null && started.compareAndSet(false, true)) STRIP.execute { whole(dir) }
        if (wait) return make(j)
        if (pending.add(j)) WORKERS.execute {
            try { make(j) } finally { pending.remove(j) }
        }
        return null
    }

    /** Toute la boucle : relue de son fichier, ou calculée une fois (après les tuiles montrées) puis enregistrée. */
    private fun whole(dir: File) {
        val file = File(dir, "monts_%08x.bin".format(p.signature().hashCode()))
        if (runCatching { load(file) }.getOrDefault(false)) return
        for (j in 0 until count) if (tiles[j] == null) make(j)
        runCatching { save(file) }
    }

    private fun load(file: File): Boolean {
        if (!file.exists()) return false
        val read = arrayOfNulls<Tile>(count)
        DataInputStream(file.inputStream().buffered()).use { inp ->
            if (inp.readInt() != count) return false
            for (j in 0 until count) {
                val top = inp.readInt(); val h = inp.readInt()
                val codes = ByteArray(TILE * h)
                inp.readFully(codes)
                read[j] = Tile(PxSprite.indexed(TILE, h, codes, colors), top)
            }
        }
        for (j in 0 until count) if (tiles[j] == null) tiles.set(j, read[j])
        return true
    }

    private fun save(file: File) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        DataOutputStream(tmp.outputStream().buffered()).use { out ->
            out.writeInt(count)
            for (j in 0 until count) {
                val t = tiles[j]!!
                out.writeInt(t.top); out.writeInt(t.sprite.h)
                out.write(t.sprite.codes!!)
            }
        }
        if (!tmp.renameTo(file)) tmp.delete()
    }

    private fun make(i: Int): Tile {
        tiles[i]?.let { return it }
        val w = TILE + 2 * MARGIN
        val h = p.height
        val codes = ByteArray(w * h)
        render(i * TILE - MARGIN, w, h, codes)
        clean(codes, w, h)
        // Seules les lignes où il y a du relief.
        var top = h
        for (y in 0 until h) {
            var any = false
            for (x in MARGIN until MARGIN + TILE) if (codes[y * w + x].toInt() != 0) { any = true; break }
            if (any) { top = y; break }
        }
        top = min(top, h - 1)
        val out = ByteArray(TILE * (h - top))
        for (y in top until h) System.arraycopy(codes, y * w + MARGIN, out, (y - top) * TILE, TILE)
        val made = Tile(PxSprite.indexed(TILE, h - top, out, colors), top)
        return if (tiles.compareAndSet(i, null, made)) made else tiles[i]!!
    }

    /** Les sommets de la case [c] : ceux de sa case sur la boucle, à sa place. */
    private fun peaksOf(c: Int): Array<Peak> = peaks.getOrPut(c) {
        val s = p.seed
        val cw = Math.floorMod(c, cells)
        val n = if (h32(cw, 1, s) < .45) 2 else 1
        Array(n) { i ->
            val big = h32(cw, 30 + i, s).pow(2.4)
            val r = p.rmin + (p.rmax - p.rmin) * (.4 * big + .6 * h32(cw, 40 + i, s))
            // Une crête : le sommet étiré le long de la chaîne, à plusieurs pointes.
            val stretch = 1 + (STRETCH - 1) * max(0.0, h32(cw, 70 + i, s) - .45) / .55
            Peak((c + h32(cw, 10 + i, s)) * cellW, p.d0 + (p.d1 - p.d0) * (.42 + .16 * h32(cw, 20 + i, s)),
                p.hmin + (p.hmax - p.hmin) * big, r * sqrt(stretch), (h32(cw, 50 + i, s) - .5) * 2 * SKEW,
                6 + (h32(cw, 60 + i, s) * 5).toInt(), cw * 7 + i, stretch)
        }
    }

    /**
     * Le grain fin du relief en ([x], [d]) au-dessus de [z] : des ressauts et des dents de roche, plus marqués vers les
     * sommets. Il découpe la silhouette sans toucher la lumière (qui le rendait tacheté).
     */
    private fun grit(x: Double, d: Double, z: Double): Double =
        if (z <= 0 || p.grit <= 0) 0.0 else (loop(x, d, .19, p.seed + 91, 2) - .5) * z * p.grit * (.4 + z / p.hmax)

    /**
     * Un bruit doux à la fréquence [freq] (par unité) qui boucle sur [Plane.period] en x : chaque octave a un nombre
     * entier de mailles sur la boucle.
     */
    private fun loop(x: Double, d: Double, freq: Double, s: Int, oct: Int): Double {
        var t = 0.0; var amp = 1.0; var f = freq; var norm = 0.0
        for (o in 0 until oct) {
            val cellsX = max(1, (p.period * f).roundToInt())
            val k = cellsX / p.period
            t += vnoise(x * k, d * k, s + o, cellsX) * amp; norm += amp; amp *= .5; f *= 2
        }
        return t / norm
    }

    /** La hauteur du relief en ([x], [d]), en unités. */
    private fun z(x: Double, d: Double): Double {
        val c0 = floor(x / cellW).toInt()
        var best = 0.0
        for (c in c0 - reach..c0 + reach) for (k in peaksOf(c)) {
            if (x <= k.left || x >= k.right) continue
            var dx = x - k.x
            val dd = (d - k.d) * 1.25
            dx *= if (dx < 0) 1 + k.skew else 1 - k.skew
            var crest = 1.0
            if (k.stretch > 1.05) {
                dx /= k.stretch
                crest = .78 + .22 * fbm((x - k.x) / k.r * 5, k.id.toDouble(), p.seed + 5, 2) * 1.6
            }
            val r = hypot(dx, dd) / k.r
            if (r >= 1) continue
            // Les arêtes qui partent du sommet : un bruit en angle, les ravines plus creuses en descendant.
            val a = atan2(dd, dx) / (2 * Math.PI) * k.spurs
            val spur = 1 - abs(2 * fbm(a, r * 1.4, p.seed + k.id, 3) - 1)
            val t = 1 - r
            var zz = k.h * crest * t.pow(1.6)
            zz -= k.h * .3 * p.spurs * (1 - spur) * min(1.0, r * 2.5) * t * 1.6
            if (zz > best) {
                // Union douce : deux sommets proches se rejoignent par un col.
                best = if (best == 0.0) zz
                else max(zz, best) + .15 * min(zz, best) * max(0.0, 1 - abs(zz - best) / (.25 * k.h))
            }
        }
        val t = (d - p.d0) / (p.d1 - p.d0)
        val base = p.hmin * p.foot * loop(x, d, .006, p.seed + 31, 2) * min(1.0, t * 4)
        best = max(best, base) + .2 * min(best, base)
        if (best > 0 && p.grit > 0) best += (loop(x, d, .06, p.seed + 77, 3) - .5) * best * .06
        return best
    }

    /**
     * Les colonnes [fx0] à [fx0] + [w] - 1 (en pixels de la tuile) : la grille du relief, puis un rayon par colonne,
     * du devant vers le fond ; chaque ligne prend le ton du point du relief qu'elle voit.
     */
    private fun render(fx0: Int, w: Int, h: Int, out: ByteArray) {
        val nd = DEPTHS
        val step = (p.d1 - p.d0) / nd
        // La grille : une colonne par unité, deux de plus de chaque côté pour les pentes.
        val gx0 = floor(fx0 / scale).toInt() - 2
        val gx1 = ceil((fx0 + w) / scale).toInt() + 3
        val gw = gx1 - gx0 + 1
        val zs = Array(gw) { c -> DoubleArray(nd + 1) { j -> z((gx0 + c).toDouble(), p.d0 + j * step) } }
        // La silhouette : le relief et son grain fin ; la lumière ne lit que [zs].
        val sil = Array(gw) { c -> DoubleArray(nd + 1) { j -> zs[c][j] + grit((gx0 + c).toDouble(), p.d0 + j * step, zs[c][j]) } }
        val forestN = if (p.forest != null) Array(gw) { c -> DoubleArray(nd + 1) { j -> loop((gx0 + c).toDouble(), p.d0 + j * step, .012, p.seed + 13, 2) } } else null
        val rockN = if (p.rock != null) Array(gw) { c -> DoubleArray(nd + 1) { j -> loop((gx0 + c).toDouble(), p.d0 + j * step, .04, p.seed + 9, 2) } } else null
        val l = p.light
        for (cx in 0 until w) {
            val xb = (fx0 + cx) / scale
            val ci = floor(xb).toInt() - gx0
            val f = xb - floor(xb)
            var ymin = h
            var pj = 0.0
            var py = h.toDouble()
            for (j in 0..nd) {
                val zz = sil[ci][j] + (sil[ci + 1][j] - sil[ci][j]) * f
                val d = p.d0 + j * step
                val y = (p.horizon - (zz - p.cam) * p.dref / d) * scale
                if (y < ymin) {
                    val top = max(0, ceil(y).toInt())
                    for (yy in min(ymin, h) - 1 downTo top) {
                        // La profondeur où le rayon de cette ligne touche le relief, entre les deux pas.
                        val t = if (py != y) ((py - yy) / (py - y)).coerceIn(0.0, 1.0) else 1.0
                        val jf = pj + (j - pj) * t
                        out[yy * w + cx] = tone(zs, forestN, rockN, ci, f, jf, step, l).toByte()
                    }
                    ymin = top
                    if (ymin == 0) break
                }
                pj = j.toDouble(); py = y
            }
        }
    }

    /** Le ton du point (colonne [ci] + [f], profondeur [jf] de la grille) : sa matière, puis sa lumière. */
    private fun tone(zs: Array<DoubleArray>, forestN: Array<DoubleArray>?, rockN: Array<DoubleArray>?, ci: Int, f: Double,
                     jf: Double, step: Double, l: DoubleArray): Int {
        val j = min(jf.toInt(), DEPTHS - 1)
        val g = jf - j
        val z = lerp2(zs, ci, f, j, g)
        // Les pentes, sur deux unités de chaque côté en largeur et un pas de chaque côté en profondeur.
        val ja = max(0, j - 1); val jb = min(DEPTHS, j + 2)
        val gx = (lerp2(zs, ci + 2, f, j, g) - lerp2(zs, ci - 2, f, j, g)) / 4
        val gd = (lerp2(zs, ci, f, jb - 1, g) - lerp2(zs, ci, f, ja, g)) / ((jb - 1 - ja) * step)
        val slope = hypot(gx, gd)
        // La lumière : de la gauche, un peu de face, d'en haut.
        val nl = (gx * .75 + gd * .45 + .5) / sqrt(1 + slope * slope) / LIGHT_NORM
        val alt = z / p.hmax
        if (forestN != null && alt < .22 && slope < 1.0 && lerp2(forestN, ci, f, j, g) > .62 - 2 * (.22 - alt))
            return forestAt + if (nl > l[1]) 0 else 1
        val base = if (rockN != null && slope > 1.25 - .6 * alt + (lerp2(rockN, ci, f, j, g) - .5) * .5) rockAt else 1
        return base + if (nl > l[0]) 0 else if (nl > l[1]) 1 else if (nl > l[2]) 2 else 3
    }

    companion object {
        /** La largeur d'une tuile, et les colonnes calculées en plus de chaque côté pour que [clean] se raccorde. */
        const val TILE = 64
        private const val MARGIN = 2
        internal const val DEPTHS = 160
        /** L'étirement des crêtes et la dissymétrie des flancs, au plus. */
        private const val STRETCH = 2.4
        private const val SKEW = .5
        /** La version du calcul : la changer refait les fichiers des boucles. */
        internal const val FORMAT = 2
        /** Le dossier des boucles déjà calculées (null : rien n'est enregistré, les bancs d'essai). */
        @Volatile var store: File? = null
        private const val THREADS = 3
        private val LIGHT_NORM = sqrt(.75 * .75 + .45 * .45 + .5 * .5)
        /** Quelques fils pour toutes les chaînes : le calcul passe à côté de l'image, sans la retenir. */
        private val WORKERS = Executors.newFixedThreadPool(THREADS) { r -> Thread(r, "PxMountains").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
        /** Le calcul des boucles entières : une à la fois, sur un fil lent. */
        private val STRIP = Executors.newSingleThreadExecutor { r -> Thread(r, "PxMountainsStrip").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }

        /** La grille [a] en (colonne [c] + [f], profondeur [j] + [g]). */
        private fun lerp2(a: Array<DoubleArray>, c: Int, f: Double, j: Int, g: Double): Double {
            val c0 = a[c]; val c1 = a[c + 1]
            val top = c0[j] + (c1[j] - c0[j]) * f
            val j1 = min(j + 1, c0.size - 1)
            val bot = c0[j1] + (c1[j1] - c0[j1]) * f
            return top + (bot - top) * g
        }

        private fun h32(x: Int, y: Int, s: Int): Double {
            var n = x * 374761393 + y * 668265263 + s * 1442695041
            n = (n xor (n ushr 13)) * 1274126177
            return ((n xor (n ushr 16)) and 0xFFFFFF) / 16777215.0
        }

        /** Un bruit doux ; [wrap] > 0 : il boucle tous les [wrap] en x. */
        private fun vnoise(x: Double, y: Double, s: Int, wrap: Int = 0): Double {
            val xf = floor(x); val yf = floor(y)
            var xi = xf.toInt(); val yi = yf.toInt()
            var xj = xi + 1
            if (wrap > 0) { xi = Math.floorMod(xi, wrap); xj = Math.floorMod(xj, wrap) }
            var fx = x - xf; var fy = y - yf
            fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy)
            val a = h32(xi, yi, s); val b = h32(xj, yi, s); val c = h32(xi, yi + 1, s); val d = h32(xj, yi + 1, s)
            return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy
        }

        private fun fbm(x: Double, y: Double, s: Int, oct: Int): Double {
            var t = 0.0; var amp = 1.0; var f = 1.0; var norm = 0.0
            for (o in 0 until oct) {
                t += vnoise(x * f, y * f, s + o) * amp; norm += amp; amp *= .5; f *= 2.01
            }
            return t / norm
        }

        /** Les pixels isolés prennent le ton de la majorité de leurs quatre voisins (deux passes). */
        private fun clean(px: ByteArray, w: Int, h: Int) {
            val src = ByteArray(px.size)
            val nb = ByteArray(4)
            repeat(2) {
                System.arraycopy(px, 0, src, 0, px.size)
                for (y in 1 until h - 1) for (x in 1 until w - 1) {
                    val c = src[y * w + x]
                    nb[0] = src[y * w + x - 1]; nb[1] = src[y * w + x + 1]; nb[2] = src[(y - 1) * w + x]; nb[3] = src[(y + 1) * w + x]
                    if (nb.count { it == c } > 1) continue
                    var best = c; var most = 1
                    for (v in nb) { val n = nb.count { it == v }; if (n > most) { most = n; best = v } }
                    if (most >= 2) px[y * w + x] = best
                }
            }
        }
    }
}
