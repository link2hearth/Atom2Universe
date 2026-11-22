package com.Atom2Universe.app.games.pixel

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Une planche de sprites écrite en texte (par exemple `assets/pixel/vaisseaux/spacefight_dessins.txt`).
 *
 * Deux façons de dessiner cohabitent dans une même image :
 * - les lettres minuscules et les chiffres sont des couleurs de [PxPal], posées telles quelles ;
 * - les capitales sont des **matières**, que la planche ombre elle-même : `H` coque, `D` coque
 *   en creux, `A` coque de la couleur d'accent, `G` verrière, `M` métal, `N` métal sombre,
 *   `K` trait noir. La lumière vient d'en haut : arêtes hautes claires, dessous sombres.
 *
 * En-tête : `@nom [mirror|mirror2] [quad] [flipv] [x2] [rot16] [flat] [hull=steel] [accent=red] [glass=blue]`.
 * `mirror` complète la moitié gauche (colonne centrale commune), `mirror2` sans colonne commune,
 * `quad` complète aussi vers le bas, `flipv` retourne l'image,
 * `x2` double la taille en arrondissant les diagonales, `rot16` produit `nom#0`…`nom#15`
 * (0 = vers le haut, sens horaire), `flat` retire le liseré sombre autour des matières.
 */
class PxSheet(source: String) {
    private val map = HashMap<String, PxSprite>()
    private val sources = HashMap<String, Pair<List<String>, List<String>>>()

    operator fun get(name: String): PxSprite = map[name] ?: error("Sprite inconnu : $name")
    fun find(name: String): PxSprite? = map[name]
    val names: Collection<String> get() = map.keys

    /** Les 16 orientations d'un sprite `rot16`. */
    fun rotations(name: String): Array<PxSprite> = Array(16) { get("$name#$it") }

    /** Une variante recolorée d'une image déjà chargée (élites, équipes). */
    fun tinted(name: String, from: String, to: String): PxSprite {
        val s = get(name)
        val a = PxPal.RAMPS.getValue(from); val b = PxPal.RAMPS.getValue(to)
        return PxSprite(s.w, s.h, IntArray(s.px.size) { i ->
            val k = a.indexOfFirst { PxPal.of(it) == s.px[i] }
            if (k >= 0) PxPal.of(b[k]) else s.px[i]
        })
    }

    /** Le même dessin sous d'autres couleurs de coque, d'accent et de verrière (les livrées du hangar). */
    fun variant(name: String, hull: String, accent: String, glass: String): PxSprite {
        val (words, rows) = sources[name] ?: error("Sprite inconnu : $name")
        return render(words, rows, PxPal.RAMPS.getValue(hull), PxPal.RAMPS.getValue(accent), PxPal.RAMPS.getValue(glass))
    }

    init {
        var header: String? = null
        val rows = ArrayList<String>()
        fun flush() {
            val h = header ?: return
            if (rows.isNotEmpty()) build(h, rows)
            rows.clear(); header = null
        }
        for (line in source.lines()) {
            val l = line.trimEnd()
            when {
                l.startsWith(";") -> Unit
                l.startsWith("@") -> { flush(); header = l.substring(1) }
                l.isEmpty() -> flush()
                else -> rows.add(l)
            }
        }
        flush()
    }

    /**
     * Le même dessin agrandi [scale] fois (1 à 4) **avant** le liseré et l'ombrage, qui restent donc
     * en pixels fins, et sous d'autres couleurs au besoin (null : celles de l'en-tête). Pour un
     * sprite `rot16`, rend l'image pointe en haut : [rotations16] en tire les seize orientations.
     */
    fun custom(name: String, scale: Int = 1, hull: String? = null, accent: String? = null, glass: String? = null): PxSprite {
        val (words, rows) = sources[name] ?: error("Sprite inconnu : $name")
        fun ramp(key: String, wanted: String?, default: String) =
            PxPal.RAMPS[wanted ?: words.firstOrNull { it.startsWith("$key=") }?.substringAfter('=') ?: default] ?: error("$name : dégradé inconnu")
        return render(words, rows, ramp("hull", hull, "steel"), ramp("accent", accent, "red"), ramp("glass", glass, "blue"), scale)
    }

    fun has(name: String): Boolean = name in sources

    /** Les seize orientations d'une image dessinée pointe en haut (0 = vers le haut, sens horaire). */
    fun rotations16(s: PxSprite): Array<PxSprite> = Array(16) { rotate(s, it * (Math.PI / 8).toFloat()) }

    private fun build(header: String, source: List<String>) {
        val words = header.split(' ').filter { it.isNotEmpty() }
        val name = words[0]
        fun opt(key: String, default: String) = words.firstOrNull { it.startsWith("$key=") }?.substringAfter('=') ?: default
        val hull = PxPal.RAMPS[opt("hull", "steel")] ?: error("$name : dégradé inconnu")
        val accent = PxPal.RAMPS[opt("accent", "red")] ?: error("$name : dégradé inconnu")
        val glass = PxPal.RAMPS[opt("glass", "blue")] ?: error("$name : dégradé inconnu")
        sources[name] = words to ArrayList(source)
        val sprite = render(words, source, hull, accent, glass)
        if ("rot16" in words) for (i in 0 until 16) map["$name#$i"] = rotate(sprite, i * (Math.PI / 8).toFloat())
        else map[name] = sprite
    }

    private fun render(words: List<String>, source: List<String>, hull: String, accent: String, glass: String, scale: Int = 1): PxSprite {
        val half = source.maxOf { it.length }
        var grid = source.map { row ->
            val r = row.padEnd(half, '.')
            when {
                "mirror" in words -> r + r.dropLast(1).reversed()
                "mirror2" in words -> r + r.reversed()
                else -> r
            }
        }
        if ("quad" in words) grid = grid + grid.dropLast(1).reversed()
        if ("flipv" in words) grid = grid.reversed()
        if ("x2" in words) grid = scale2x(grid)
        when (scale) { 2 -> grid = scale2x(grid); 3 -> grid = scale3x(grid); 4 -> grid = scale2x(scale2x(grid)) }
        val usesMaterials = grid.any { row -> row.any { it.isUpperCase() } }
        if (usesMaterials && "flat" !in words) grid = outline(grid)
        return shade(grid, hull, accent, glass)
    }

    /** Doublement « EPX » : les escaliers des diagonales sont adoucis, les angles droits gardés. */
    private fun scale2x(g: List<String>): List<String> {
        val h = g.size; val w = g[0].length
        fun at(x: Int, y: Int) = if (x in 0 until w && y in 0 until h) g[y][x] else '.'
        val out = ArrayList<String>()
        for (y in 0 until h) {
            val top = StringBuilder(); val bottom = StringBuilder()
            for (x in 0 until w) {
                val p = at(x, y); val a = at(x, y - 1); val b = at(x + 1, y); val c = at(x - 1, y); val d = at(x, y + 1)
                top.append(if (c == a && c != d && a != b) a else p).append(if (a == b && a != c && b != d) b else p)
                bottom.append(if (d == c && d != b && c != a) c else p).append(if (b == d && b != a && d != c) d else p)
            }
            out.add(top.toString()); out.add(bottom.toString())
        }
        return out
    }

    /** Triplement « Scale3x » : même idée que [scale2x], pour les chefs. */
    private fun scale3x(g: List<String>): List<String> {
        val h = g.size; val w = g[0].length
        fun at(x: Int, y: Int) = if (x in 0 until w && y in 0 until h) g[y][x] else '.'
        val out = ArrayList<String>()
        for (y in 0 until h) {
            val r0 = StringBuilder(); val r1 = StringBuilder(); val r2 = StringBuilder()
            for (x in 0 until w) {
                val a = at(x - 1, y - 1); val b = at(x, y - 1); val c = at(x + 1, y - 1)
                val d = at(x - 1, y); val e = at(x, y); val f = at(x + 1, y)
                val k = at(x - 1, y + 1); val l = at(x, y + 1); val m = at(x + 1, y + 1)
                if (b != l && d != f) {
                    r0.append(if (d == b) d else e).append(if ((d == b && e != c) || (b == f && e != a)) b else e).append(if (b == f) f else e)
                    r1.append(if ((d == b && e != k) || (d == l && e != a)) d else e).append(e).append(if ((b == f && e != m) || (l == f && e != c)) f else e)
                    r2.append(if (d == l) d else e).append(if ((d == l && e != m) || (l == f && e != k)) l else e).append(if (l == f) f else e)
                } else { repeat(3) { r0.append(e); r1.append(e); r2.append(e) } }
            }
            out.add(r0.toString()); out.add(r1.toString()); out.add(r2.toString())
        }
        return out
    }

    /** Liseré noir d'un pixel : le vaisseau se détache aussi sur un sol clair. */
    private fun outline(g: List<String>): List<String> {
        val h = g.size + 2; val w = g[0].length + 2
        fun at(x: Int, y: Int) = if (y in 1 until h - 1 && x in 1 until w - 1) g[y - 1][x - 1] else '.'
        return List(h) { y -> String(CharArray(w) { x ->
            val c = at(x, y)
            if (c != '.') c
            else if (at(x - 1, y) != '.' || at(x + 1, y) != '.' || at(x, y - 1) != '.' || at(x, y + 1) != '.') 'K' else '.'
        }) }
    }

    private fun shade(g: List<String>, hull: String, accent: String, glass: String): PxSprite {
        val h = g.size; val w = g[0].length
        fun at(x: Int, y: Int) = if (x in 0 until w && y in 0 until h) g[y][x] else '.'
        fun solid(x: Int, y: Int) = at(x, y).let { it != '.' && it != 'K' }
        val px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val c = at(x, y)
            px[y * w + x] = when (c) {
                '.' -> 0
                'K' -> PxPal.BLACK
                'H', 'A', 'D' -> {
                    // Ton d'après la silhouette : dessous sombre, arête haute claire, flancs moyens.
                    var tone = when {
                        !solid(x, y + 1) -> 0
                        !solid(x, y - 1) -> 3
                        !solid(x - 1, y) || !solid(x + 1, y) -> 1
                        !solid(x, y + 2) -> 1
                        else -> 2
                    }
                    if (c == 'D') tone = (tone - 1).coerceAtLeast(0)
                    PxPal.of((if (c == 'A') accent else hull)[tone])
                }
                'G' -> PxPal.of(glass[when {
                    at(x, y - 1) != 'G' && at(x - 1, y) != 'G' -> 3
                    at(x, y - 1) != 'G' -> 2
                    at(x, y + 1) != 'G' -> 0
                    else -> 1
                }])
                'M' -> if (at(x, y - 1) != 'M') PxPal.PALE else PxPal.GREY
                'N' -> if (at(x, y - 1) != 'N') PxPal.STEEL else PxPal.SLATE
                else -> PxPal.of(c).also { require(it != 0) { "Lettre de sprite inconnue : $c" } }
            }
        }
        return PxSprite(w, h, px)
    }

    private fun rotate(s: PxSprite, angle: Float): PxSprite {
        val size = ceil(sqrt((s.w * s.w + s.h * s.h).toFloat())).toInt().let { if ((it - s.w) % 2 != 0) it + 1 else it }
        val px = IntArray(size * size)
        val ca = cos(angle); val sa = sin(angle)
        val c = (size - 1) / 2f; val sx = (s.w - 1) / 2f; val sy = (s.h - 1) / 2f
        for (y in 0 until size) for (x in 0 until size) {
            val dx = x - c; val dy = y - c
            val u = floor(dx * ca + dy * sa + sx + .5f).toInt(); val v = floor(-dx * sa + dy * ca + sy + .5f).toInt()
            if (u in 0 until s.w && v in 0 until s.h) px[y * size + x] = s.px[v * s.w + u]
        }
        return PxSprite(size, size, px)
    }
}
