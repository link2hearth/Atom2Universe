package com.Atom2Universe.app.games.pixel

import java.util.SplittableRandom
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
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
     * [caps] : les couleurs du haut, du bas vers le sommet (la roche grise puis la neige des montagnes, 01/12/2026) ;
     * sans elles, la couche est unie.
     * [groups] : le sable n'est versé qu'en ce nombre de massifs sur la boucle, chacun large d'environ [groupWidth]
     * colonnes (les grandes montagnes du fond, rares et groupées, 01/12/2026) ; 0 : partout.
     * [shade] : l'ombre, comme sur les montagnes dessinées des packs (01/12/2026, sa demande : « trop aplats ») : la lumière
     * vient de la gauche ; de chaque sommet descend une arête qui serpente un peu, le flanc à sa droite est assombri de
     * cette part (0 : couche unie), avec un ton entre deux le long de l'arête et un filet plus clair juste à sa gauche.
     * [ridge] : la hauteur, en pixels de sable, qu'un sommet doit dépasser ses cols pour avoir son arête.
     * [forest] : une forêt de feuillus vue de loin (01/12/2026, sa demande sur le grand chêne) : la couche est faite de
     * cimes rondes serrées, écartées de [forest] pixels (un diviseur de [period]), éclairées en haut à gauche, les creux
     * entre elles dans l'ombre ; celles du bord dépassent du relief (0 : pas de forêt).
     */
    class Plane(
        val seed: Int, val color: Int, val base: Int, val mean: Double, val slope: Double, val session: Int,
        val wander: Double, val peak: Int = 0, override val grain: Int = 4, val rows: Int = 160, val period: Int = 32000,
        val caps: List<Cap> = emptyList(), val groups: Int = 0, val groupWidth: Int = 0, val shade: Double = 0.0,
        val ridge: Int = 10, val forest: Int = 0,
    ) : PxBand.Spec {
        override val height: Int get() = rows
        override fun build(): PxBand = PxHills(this)
        var hidden = 0
    }

    /**
     * Une couleur qui commence à [at] pixels de sable au-dessus du socle. Sa limite ondule de [wobble] pixels (vagues de
     * [WAVE] colonnes, plus un petit tremblement par colonne) ; [steep] la déplace là où le flanc est raide, en pixels par
     * pente tenue : positif pour la neige (elle ne tient pas sur un flanc raide, la roche perce), négatif pour la roche
     * (l'herbe n'y pousse pas).
     */
    class Cap(val at: Int, val color: Int, val wobble: Double = 10.0, val steep: Double = 0.0)

    private val p = plane
    private val cols = p.period / COL
    val count = p.period / PxBand.TILE
    /**
     * Les tuiles découpées, gardées seulement autour de l'écran : la tuile j dans la case j % [SLOTS] (une tuile se refait
     * en une fraction de milliseconde ; toutes gardées, elles pesaient quelques Mo au bout d'un long trajet). Lues et
     * remplies par le seul fil du dessin ; les tuiles se découpent en fond ([WORK]) et arrivent par [ready]
     * (01/12/2026, sa remarque : un temps de chargement au début ; découpées pendant le dessin, la trentaine de tuiles
     * d'un écran retenait la première image).
     */
    private val slotOf = IntArray(SLOTS) { -1 }
    private val slots = arrayOfNulls<PxBand.Tile>(SLOTS)
    private val ready = ConcurrentLinkedQueue<Pair<Int, PxBand.Tile>>()
    /** Les tuiles demandées au fond et pas encore arrivées (fil du dessin seulement). */
    private val asked = HashSet<Int>()
    /** Les cimes de toute la boucle, tirées une fois avec le sable ([crown]) : x, hauteur, rayon. */
    @Volatile private var crowns: FloatArray? = null
    private val crownCols = if (p.forest > 0) p.period / p.forest else 0
    private val crownRows = if (p.forest > 0) (p.rows / (p.forest * ROW)).toInt() + 2 * CROWN_PAD + 2 else 0
    private val started = AtomicBoolean(false)
    @Volatile private var relief: Relief? = null
    /** Quatre tons par couleur, du clair au sombre : filet de l'arête, flanc au soleil, entre deux, flanc à l'ombre. */
    private val colors = intArrayOf(0) + (listOf(p.color) + p.caps.map { it.color }).flatMap { tones(it, if (p.forest > 0 && p.shade <= 0) FOREST_SHADE else p.shade) }

    /**
     * Le sable versé : [h] la hauteur de chaque colonne ; [rights] le col de droite de chaque sommet (sa colonne), d'où
     * descend en biais le pli qui le sépare du suivant, de [folds] pixels par pixel ; [owner] le sommet dont dépend chaque colonne (-1 : aucun) ;
     * [crests] l'arête de chaque sommet, son abscisse (pixels de la couche, sur la boucle) à chaque hauteur de sable.
     */
    private class Relief(
        val h: IntArray, val owner: IntArray, val crests: Array<FloatArray>, val ends: IntArray = IntArray(0),
        val rights: IntArray = IntArray(0), val folds: FloatArray = FloatArray(0),
    )

    override fun tile(i: Int, wait: Boolean): PxBand.Tile? {
        val j = Math.floorMod(i, count)
        val slot = j % SLOTS
        // Les tuiles découpées en fond depuis la dernière fois.
        while (true) {
            val (k, t) = ready.poll() ?: break
            asked.remove(k)
            slotOf[k % SLOTS] = k; slots[k % SLOTS] = t
        }
        if (slotOf[slot] == j) return slots[slot]
        if (wait) {
            val made = cut(j, relief ?: poured())
            slotOf[slot] = j; slots[slot] = made
            return made
        }
        val r = relief
        if (r == null) {
            if (started.compareAndSet(false, true)) WORK.execute { poured() }
            return null
        }
        if (asked.add(j)) WORK.execute {
            ready.add(j to cut(j, r))
        }
        return null
    }

    @Synchronized
    private fun poured(): Relief = relief ?: run {
        val h = pour()
        if (p.forest > 0) crowns = crownTable()
        if (p.shade > 0) ridges(h) else Relief(h, IntArray(cols) { -1 }, emptyArray())
    }.also { relief = it }

    /**
     * La hauteur du relief à l'abscisse [x] de la boucle (en pixels de la couche, depuis le bas de la bande), comme sur
     * ses tuiles ; NaN tant que le sable n'est pas versé.
     */
    fun heightAt(x: Float): Float {
        val h = relief?.h ?: return Float.NaN
        val fx = x - floor(x / p.period) * p.period
        val c = (fx / COL).toInt().coerceIn(0, cols - 1)
        val a = h[c]
        val b = h[(c + 1) % cols]
        val z = p.base + a + (b - a) * (fx - c * COL) / COL
        return if (p.forest > 0) max(z, crownTop(fx.toInt(), h).toFloat()) else z
    }

    /** La hauteur du sable (socle compris) à l'abscisse [x] de la boucle, en pixels de la couche. */
    private fun sandAt(x: Double, h: IntArray): Double {
        val fx = x - floor(x / p.period) * p.period
        val c = (fx / COL).toInt().coerceIn(0, cols - 1)
        val a = h[c]
        val b = h[(c + 1) % cols]
        return p.base + a + (b - a) * (fx - c * COL) / COL
    }

    /**
     * Les cimes : une par case d'un treillis (rangées décalées d'une demi-case), centre et rayon tirés ; tirées une fois
     * pour toute la boucle, trois nombres par cime (x relatif à sa case, hauteur, rayon).
     */
    private fun crownTable(): FloatArray {
        val s = p.forest.toDouble()
        val r = s * CROWN
        val t = FloatArray(crownRows * crownCols * 3)
        for (ri in 0 until crownRows) {
            val row = ri - CROWN_PAD
            for (q in 0 until crownCols) {
                val k = (ri * crownCols + q) * 3
                t[k] = ((if (row and 1 == 1) s / 2 else 0.0) + (dice(200 + (row and 1023), q) - .5) * .6 * r).toFloat()
                t[k + 1] = (row * s * ROW + s * ROW / 2 + (dice(1300 + (row and 1023), q) - .5) * .5 * r).toFloat()
                t[k + 2] = (r * (.85 + dice(2400 + (row and 1023), q) * .3)).toFloat()
            }
        }
        return t
    }

    /** L'indice dans [crowns] de la cime de la rangée [row], case [col] ; -1 hors du treillis (trop bas ou trop haut). */
    private fun crownAt(row: Int, col: Int): Int {
        val ri = row + CROWN_PAD
        if (ri < 0 || ri >= crownRows) return -1
        return (ri * crownCols + Math.floorMod(col, crownCols)) * 3
    }

    /** Le haut des cimes qui dépassent du sable à l'abscisse [fx] (celles dont le centre est sous le sable). */
    private fun crownTop(fx: Int, h: IntArray): Double {
        val t = crowns ?: return Double.NEGATIVE_INFINITY
        val s = p.forest.toDouble()
        val zs = sandAt(fx.toDouble(), h)
        var best = Double.NEGATIVE_INFINITY
        val r0 = floor((zs - 2 * s) / (s * ROW)).toInt()
        val r1 = floor((zs + s) / (s * ROW)).toInt() + 1
        for (row in r0..r1) {
            val q0 = floor((fx - (if (row and 1 == 1) s / 2 else 0.0)) / s).toInt()
            for (col in q0 - 1..q0 + 1) {
                val k = crownAt(row, col)
                if (k < 0) continue
                val cx = col * s + t[k]
                val cz = t[k + 1].toDouble()
                val cr = t[k + 2].toDouble()
                val dx = fx - cx
                if (abs(dx) >= cr || cz > sandAt(cx, h)) continue
                best = max(best, cz + kotlin.math.sqrt(cr * cr - dx * dx))
            }
        }
        return best
    }

    /**
     * Le ton de la forêt au pixel [fx], à [z] pixels du bas : la cime la plus en avant (la plus basse) qui le couvre,
     * claire en haut à gauche, plus sombre en bas à droite ; entre les cimes, l'ombre.
     */
    private fun forestTone(fx: Int, z: Double): Int {
        val t = crowns ?: return 1
        val s = p.forest.toDouble()
        var front = Double.POSITIVE_INFINITY
        var ux = 0.0
        var uz = 0.0
        val r0 = floor(z / (s * ROW)).toInt()
        for (row in r0 - 1..r0 + 1) {
            val q0 = floor((fx - (if (row and 1 == 1) s / 2 else 0.0)) / s).toInt()
            for (col in q0 - 1..q0 + 1) {
                val k = crownAt(row, col)
                if (k < 0) continue
                val cz = t[k + 1].toDouble()
                if (cz >= front) continue
                val cr = t[k + 2].toDouble()
                val dx = (fx - col * s - t[k]) / cr
                val dz = (z - cz) / cr
                if (dx * dx + dz * dz >= 1) continue
                front = cz; ux = dx; uz = dz
            }
        }
        if (front == Double.POSITIVE_INFINITY) return 3
        // La lumière vient d'en haut, un peu de la gauche : chaque cime a sa calotte claire, son flanc droit plus sombre.
        val light = -ux * .35 + uz * .94
        return when {
            light > .5 -> 0
            ux > .5 || light < -.2 -> 2
            else -> 1
        }
    }

    /** Le sable versé : la hauteur de chaque colonne de [COL] pixels, sur toute la boucle. */
    private fun pour(): IntArray {
        val n = cols
        val h = IntArray(n)
        val rnd = SplittableRandom((p.seed.toLong() * 7919 + 17) xor (PxBand.RUN.toLong() shl 20))
        var poured = 0L
        val total = (p.mean * n).toLong()
        // Les massifs : un centre et une largeur chacun, répartis à peu près régulièrement sur la boucle.
        val centers = DoubleArray(p.groups) { (it + .2 + rnd.nextDouble() * .6) * n / p.groups }
        val widths = DoubleArray(p.groups) { p.groupWidth * (.6 + rnd.nextDouble() * .8) }
        while (poured < total) {
            var x = if (p.groups == 0) rnd.nextDouble() * n else {
                // Plus de sable vers le milieu du massif (somme de deux tirages : un triangle).
                val g = rnd.nextInt(p.groups)
                centers[g] + (rnd.nextDouble() + rnd.nextDouble() - 1) * widths[g] / 2
            }
            x = ((x % n) + n) % n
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
    private fun cut(j: Int, r: Relief): PxBand.Tile {
        val h = r.h
        val tw = PxBand.TILE
        val rows = p.rows
        val tops = IntArray(tw)
        for (cx in 0 until tw) {
            val fx = j * tw + cx
            val c = fx / COL
            val a = h[c]
            val b = h[(c + 1) % cols]
            var z = p.base + a + (b - a) * (fx % COL) / COL.toDouble()
            if (p.forest > 0) z = max(z, crownTop(fx, h))
            tops[cx] = (rows - z).toInt().coerceIn(0, rows - 1)
        }
        val top = tops.min()
        // Le bas toujours caché par la couche de devant n'est pas gardé (ni dessiné).
        val th = max(1, rows - p.hidden - top)
        val codes = ByteArray(tw * th)
        val caps = p.caps
        // Les limites des couleurs du haut, en lignes de la couche, colonne par colonne.
        val lines = Array(caps.size) { k ->
            IntArray(tw) { cx ->
                val fx = j * tw + cx
                val c = fx / COL
                val a = capLine(k, c, h)
                val b = capLine(k, (c + 1) % cols, h)
                (rows - p.base - (a + (b - a) * (fx % COL) / COL.toDouble())).toInt()
            }
        }
        for (cx in 0 until tw) {
            val fx = j * tw + cx
            val own = r.owner[fx / COL]
            for (y in max(0, tops[cx] - top) until th) {
                val peak = if (own >= 0) fold(r, own, fx, rows - p.base - top - y) else -1
                val crest = if (peak >= 0) r.crests[peak] else null
                var zone = 0
                for (k in caps.indices) if (top + y < lines[k][cx]) zone = k + 1
                var tone = 1
                if (p.forest > 0) tone = forestTone(fx, (rows - top - y).toDouble())
                else if (crest != null) {
                    // De quel côté de l'arête : à gauche au soleil, à droite à l'ombre, un ton entre deux le long.
                    val z = (rows - p.base - top - y).coerceIn(0, crest.size - 1)
                    var d = fx - crest[z]
                    if (d > p.period / 2) d -= p.period else if (d < -p.period / 2) d += p.period
                    val odd = (fx + y) and 1 == 1
                    tone = when {
                        d < -LIT -> 1
                        d < 0 -> 0
                        d < BAND -> 2
                        d < BAND + FADE -> if (odd) 3 else 2
                        else -> 3
                    }
                    // Sous la fin de l'arête (au niveau des cols), l'ombre s'efface en biais : un coin qui rentre vers la droite.
                    val below = r.ends[peak] - (rows - p.base - top - y)
                    if (below > 0) {
                        val room = d * WEDGE - below
                        if (room < 0 || (room < 2 && odd)) tone = 1
                    }
                }
                codes[y * tw + cx] = (1 + zone * 4 + tone).toByte()
            }
        }
        return PxBand.Tile(PxSprite.indexed(tw, th, codes, colors), top)
    }

    /**
     * Le sommet dont dépend le pixel [fx] à [z] pixels de sable : sous un col, la limite entre deux sommets n'est pas
     * droite mais un pli qui descend en biais.
     */
    private fun fold(r: Relief, own: Int, fx: Int, z: Int): Int {
        val n = r.crests.size
        val prev = (own - 1 + n) % n
        return when {
            beyond(r, own, fx, z) > 0 -> (own + 1) % n
            beyond(r, prev, fx, z) < 0 -> prev
            else -> own
        }
    }

    /** De combien le pixel [x], à [z] pixels de sable, est à droite du pli qui suit le sommet [k]. */
    private fun beyond(r: Relief, k: Int, x: Int, z: Int): Double {
        val c = r.rights[k]
        val below = r.h[c] - z
        val lean = if (below > 0) below * r.folds[k].toDouble() else 0.0
        var d = x - (c * COL + COL / 2.0 + lean)
        if (d > p.period / 2) d -= p.period else if (d < -p.period / 2) d += p.period
        return d
    }

    /**
     * Les arêtes : les sommets qui dépassent leurs cols d'au moins [Plane.ridge] (les petites bosses fondues dans leur
     * voisin, de la plus petite à la plus grande), puis de chacun une arête qui descend en serpentant un peu, penchée
     * au hasard, sans sortir de ses cols.
     */
    private fun ridges(h: IntArray): Relief {
        val n = cols
        // Les sommets et les creux, en alternance, sur la boucle (le milieu d'un replat).
        val pos = ArrayList<Int>()
        var dir = 0
        var flat = 0
        for (i in 0 until n) {
            val d = h[(i + 1) % n] - h[i]
            if (d == 0) continue
            val s = if (d > 0) 1 else -1
            if (dir != 0 && s != dir) pos += (flat + i) / 2
            flat = i + 1
            dir = s
        }
        val owner = IntArray(n) { -1 }
        if (pos.size % 2 == 1) pos.removeAt(pos.size - 1)
        if (pos.size < 2) return Relief(h, owner, emptyArray())
        // Fondre les plus petites différences (un sommet et un creux voisins) tant qu'elles sont sous le seuil.
        while (pos.size > 2) {
            var best = -1
            var low = Int.MAX_VALUE
            for (k in pos.indices) {
                val d = abs(h[pos[k]] - h[pos[(k + 1) % pos.size]])
                if (d < low) { low = d; best = k }
            }
            if (low >= p.ridge) break
            val second = (best + 1) % pos.size
            if (second > best) { pos.removeAt(second); pos.removeAt(best) } else { pos.removeAt(best); pos.removeAt(second) }
        }
        val crests = ArrayList<FloatArray>()
        val ends = ArrayList<Int>()
        val rights = ArrayList<Int>()
        val folds = ArrayList<Float>()
        for (k in pos.indices) {
            val c = pos[k]
            val l = pos[(k - 1 + pos.size) % pos.size]
            val rr = pos[(k + 1) % pos.size]
            if (h[c] <= h[l] || h[c] <= h[rr]) continue
            val id = crests.size
            // Les colonnes de ce sommet : de son col de gauche à son col de droite.
            var i = l
            while (i != rr) { i = (i + 1) % n; owner[i] = id }
            val left = c - Math.floorMod(c - l, n)
            val right = c + Math.floorMod(rr - c, n)
            val crest = FloatArray(h[c] + 1)
            var x = c * COL + COL / 2.0
            var lean = -.1 + dice(77, c) * .7
            // L'arête s'arrête au niveau du plus haut de ses deux cols, ou plus tôt si elle touche le bord de son sommet.
            var end = max(h[l], h[rr])
            var z = h[c]
            while (z >= 0) {
                crest[z] = Math.floorMod(x.toInt(), p.period).toFloat()
                if (z <= end) break
                lean = (lean + (dice(78 + z, c) - .5) * .16).coerceIn(-.3, .9)
                val nx = x + lean
                if (nx < left * COL || nx > right * COL) { end = z; break }
                x = nx
                z--
            }
            for (zz in 0 until z) crest[zz] = crest[z]
            crests += crest
            ends += end
            rights += rr
            folds += ((dice(79, rr) * 2 - 1) * .6).toFloat()
        }
        return Relief(h, owner, crests.toTypedArray(), ends.toIntArray(), rights.toIntArray(), folds.toFloatArray())
    }

    /** La limite de la couleur du haut [k] à la colonne de sable [c], en pixels de sable au-dessus du socle. */
    private fun capLine(k: Int, c: Int, h: IntArray): Double {
        val cap = p.caps[k]
        // De grandes vagues bouclées sur la bande (cosinus entre deux nœuds tirés), un tremblement par colonne.
        val knots = cols / WAVE
        val n0 = c / WAVE
        val t = (c % WAVE).toDouble() / WAVE
        val s = (1 - cos(t * PI)) / 2
        val v0 = dice(k, n0 % knots)
        val v1 = dice(k, (n0 + 1) % knots)
        val wave = (v0 + (v1 - v0) * s) * 2 - 1
        val shake = (dice(k + 31, c) * 2 - 1) * .25
        // La pente de la colonne, rapportée à celle que tient le sable.
        val d = abs(h[(c + 1) % cols] - h[(c - 1 + cols) % cols]) / 2.0 / p.slope
        return cap.at + (wave + shake) * cap.wobble + cap.steep * min(d, 2.5)
    }

    /** Un nombre entre 0 et 1, toujours le même pour la même couleur [k] et la même case [i]. */
    private fun dice(k: Int, i: Int): Double {
        var x = (p.seed.toLong() xor (PxBand.RUN.toLong() shl 24)) * 0x9E3779B97F4A7C15uL.toLong() + k * 0xBF58476D1CE4E5B9uL.toLong() + i * 0x94D049BB133111EBuL.toLong()
        x = (x xor (x ushr 31)) * 0xD6E8FEB86659FD93uL.toLong()
        x = x xor (x ushr 32)
        return (x ushr 11).toDouble() / (1L shl 53)
    }

    companion object {
        /** La largeur d'une colonne de sable, en pixels de la couche. */
        const val COL = 4
        /** La longueur des vagues des limites de couleur, en colonnes de sable (la boucle en compte un multiple). */
        private const val WAVE = 20
        /** Les tuiles gardées par couche : bien plus que celles d'un écran. */
        private const val SLOTS = 64
        /** Le filet clair à gauche de l'arête, le ton entre deux à sa droite, puis le passage tramé vers l'ombre (pixels de la couche). */
        private const val LIT = 3
        private const val BAND = 6
        private const val FADE = 4
        /** Sous la fin d'une arête, l'ombre descend d'autant de pixels par pixel vers la droite. */
        private const val WEDGE = .6
        /** Les cimes de la forêt : leur rayon (part de l'écart entre deux), l'écart entre deux rangées, l'ombre des creux. */
        private const val CROWN = .78
        private const val ROW = .72
        private const val FOREST_SHADE = .22

        /** Les quatre tons d'une couleur : filet clair, soleil, entre deux, ombre (plus sombre de [shade], un peu bleutée). */
        fun tones(c: Int, shade: Double): List<Int> {
            if (shade <= 0) return listOf(c, c, c, c)
            val r = c shr 16 and 255
            val g = c shr 8 and 255
            val b = c and 255
            fun rgb(rr: Double, gg: Double, bb: Double) =
                (0xFF shl 24) or (rr.toInt().coerceIn(0, 255) shl 16) or (gg.toInt().coerceIn(0, 255) shl 8) or bb.toInt().coerceIn(0, 255)
            val dr = r * (1 - shade * 1.1)
            val dg = g * (1 - shade)
            val db = b * (1 - shade * .65)
            return listOf(rgb(r + (255 - r) * .14, g + (255 - g) * .14, b + (255 - b) * .14), c,
                rgb((r + dr) / 2, (g + dg) / 2, (b + db) / 2), rgb(dr, dg, db))
        }
        /** Les rangées de cimes gardées sous le bas de la couche. */
        private const val CROWN_PAD = 2
        /** Deux fils pour toutes les couches : le sable versé, puis les tuiles découpées, à côté du dessin. */
        private val WORK = Executors.newFixedThreadPool(2) { r -> Thread(r, "PxHills").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
    }
}
