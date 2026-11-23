package com.Atom2Universe.app.games.pixel

import kotlin.math.max
import kotlin.math.min

/**
 * Une animation : ses images, toutes de la même taille, et le point des pieds ([ax], [ay]) dans l'image.
 * [restW] × [restH] est la taille du personnage au repos (l'image peut déborder : épée tendue, saut) ;
 * [base], pour une bande de décor, le nombre de lignes entre le bas de l'écran et le bas de l'image.
 */
class PxAnim(val frames: Array<PxSprite>, val ax: Int, val ay: Int, val restW: Int, val restH: Int, val base: Int = 0) {
    val w: Int get() = frames[0].w
    val h: Int get() = frames[0].h

    /** L'image à l'instant [time], en boucle, à [fps] images par seconde. */
    fun at(time: Float, fps: Float): PxSprite { val n = frames.size; return frames[(((time * fps).toInt() % n) + n) % n] }

    /** L'image d'une animation jouée une seule fois : [k] va de 0 à 1. */
    fun once(k: Float): PxSprite = frames[(k.coerceIn(0f, .999f) * frames.size).toInt()]

    /** Pose une de ses images, les pieds en ([x], [foot]). */
    fun put(s: PxScreen, frame: PxSprite, x: Int, foot: Int, flash: Int = 0) = s.blit(frame, x - ax, foot - ay, flash)

    /** La même animation qui regarde de l'autre côté. */
    fun flipped(): PxAnim = PxAnim(Array(frames.size) { i ->
        val f = frames[i]
        val codes = f.codes; val colors = f.colors
        if (codes != null && colors != null) {
            val out = ByteArray(codes.size)
            for (y in 0 until f.h) for (x in 0 until f.w) out[y * f.w + x] = codes[y * f.w + f.w - 1 - x]
            PxSprite.indexed(f.w, f.h, out, colors)
        } else {
            val src = f.px
            val px = IntArray(src.size)
            for (y in 0 until f.h) for (x in 0 until f.w) px[y * f.w + x] = src[y * f.w + f.w - 1 - x]
            PxSprite(f.w, f.h, px)
        }
    }, w - 1 - ax, ay, restW, restH, base)

    /** Une partie de ses images, dans l'ordre donné. */
    fun pick(vararg index: Int): PxAnim = PxAnim(Array(index.size) { frames[index[it]] }, ax, ay, restW, restH, base)
}

/** Repeindre une couleur en passant par teinte, saturation, valeur (chacune de 0 à 1). */
object PxColor {
    /** [fn] reçoit (teinte, saturation, valeur) et les modifie sur place ; l'opacité est gardée. */
    fun hsv(color: Int, fn: (FloatArray) -> Unit): Int {
        val r = (color shr 16 and 255) / 255f; val g = (color shr 8 and 255) / 255f; val b = (color and 255) / 255f
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b)); val d = mx - mn
        val t = FloatArray(3)
        t[2] = mx
        t[1] = if (mx == 0f) 0f else d / mx
        t[0] = when {
            d == 0f -> 0f
            mx == r -> (((g - b) / d) % 6f + 6f) % 6f / 6f
            mx == g -> ((b - r) / d + 2f) / 6f
            else -> ((r - g) / d + 4f) / 6f
        }
        fn(t)
        val h = ((t[0] % 1f) + 1f) % 1f * 6f; val s = t[1].coerceIn(0f, 1f); val v = t[2].coerceIn(0f, 1f)
        val i = h.toInt() % 6; val f = h - h.toInt()
        val p = v * (1f - s); val q = v * (1f - s * f); val u = v * (1f - s * (1f - f))
        val rr: Float; val gg: Float; val bb: Float
        when (i) {
            0 -> { rr = v; gg = u; bb = p }
            1 -> { rr = q; gg = v; bb = p }
            2 -> { rr = p; gg = v; bb = u }
            3 -> { rr = p; gg = q; bb = v }
            4 -> { rr = u; gg = p; bb = v }
            else -> { rr = v; gg = p; bb = q }
        }
        return (color and (0xFF shl 24)) or ((rr * 255f).toInt() shl 16) or ((gg * 255f).toInt() shl 8) or (bb * 255f).toInt()
    }

    /**
     * Une repeinte qui ne touche qu'une matière du dessin : les couleurs franches (saturation au-dessus de [minSat])
     * dont la teinte est à moins de [width] de [from]. Elles prennent la teinte [to], leur saturation est multipliée
     * par [s] et leur valeur par [v] ; tout le reste du dessin garde ses couleurs. À donner à [PxPack.anim] : un seul
     * dessin sert alors pour toutes ses couleurs (la cire d'une bougie change, pas sa flamme).
     */
    fun only(from: Float, width: Float, minSat: Float, to: Float, s: Float = 1f, v: Float = 1f): (Int) -> Int = { color ->
        hsv(color) {
            val d = Math.abs(it[0] - from).let { gap -> if (gap > .5f) 1f - gap else gap }
            if (it[1] > minSat && d < width) { it[0] = to; it[1] *= s; it[2] = (it[2] * v).coerceAtMost(1f) }
        }
    }

    private val palette = IntArray(32) { PxPal.of("0123456789abcdefghijklmnopqrstuv"[it]) }

    /** Les 32 couleurs de [retro] (une copie) : pour tramer vers elles ([PxDither]). */
    val retroPalette: IntArray get() = palette.copyOf()

    /** La couleur la plus proche parmi les 32 de [PxPal] : le rendu « vieille console » des autres jeux. */
    fun retro(color: Int): Int {
        val r = color shr 16 and 255; val g = color shr 8 and 255; val b = color and 255
        var best = 0; var bestD = Int.MAX_VALUE
        for (c in palette) {
            val dr = (c shr 16 and 255) - r; val dg = (c shr 8 and 255) - g; val db = (c and 255) - b
            val d = 2 * dr * dr + 4 * dg * dg + 3 * db * db
            if (d < bestD) { bestD = d; best = c }
        }
        return best
    }
}

/**
 * Une planche de dessins en vraies couleurs, écrite en texte (par exemple `assets/pixel/personnages/aventure_heros_et_monstres.txt`,
 * fabriquée par `tools/rpg/convertir_pack.py`). Contrairement à [PxSheet], chaque dessin apporte sa palette :
 *
 *     @nom images largeur hauteur piedX piedY largeurRepos hauteurRepos base
 *     ~rrggbb rrggbb …      une couleur par lettre de [ALPHABET]
 *                           (« ~~ » : plus de couleurs que de lettres, jusqu'à [MAX_COLORS] ; un pixel = deux lettres)
 *     lignes                « hauteur » lignes par image ; `12a` : douze pixels `a` ; le point est le vide
 *
 * Rien n'est décodé avant d'être demandé : la planche peut être grosse sans rien coûter au démarrage.
 */
class PxPack(private val source: ByteArray) {
    /** La planche écrite en texte (les tests, les planches assemblées à la main). */
    constructor(text: String) : this(text.toByteArray(Charsets.UTF_8))

    /**
     * Un dessin lu une fois : sa taille, ses couleurs telles que dans le fichier ([colors], 0 en tête pour le vide) et
     * ses numéros de couleur, une image par case. Toutes ses variantes de couleur repartent de là : une variante ne
     * coûte qu'une palette.
     */
    private class Shape(
        val count: Int, val w: Int, val h: Int,
        val ax: Int, val ay: Int, val restW: Int, val restH: Int, val base: Int,
        val colors: IntArray, val frames: Array<ByteArray>,
    )

    /** Un dessin et ses zones mis ensemble : un numéro par couple (zone, couleur du fichier). */
    private class ZonedShape(val shape: Shape, val zones: IntArray, val colors: IntArray, val frames: Array<ByteArray>?)

    /** Où commence chaque dessin dans le texte (la position de son `@`) : rien n'est découpé ni copié d'avance. */
    private val index = HashMap<String, Int>()
    private val shapes = HashMap<String, Shape>()
    private val zonedShapes = HashMap<String, ZonedShape>()
    private val cache = HashMap<String, PxAnim>()
    private val plain = HashMap<String, PxAnim>()

    /** Appliquée à toutes les couleurs, après celle du dessin demandé (la variante 32 couleurs). */
    var filter: ((Int) -> Int)? = null
        set(value) { field = value; cache.clear(); plain.clear() }

    init {
        val n = source.size
        var at = 0
        while (at < n) {
            if (source[at] == AT) {
                var e = at + 1
                while (e < n && source[e] != SPACE && source[e] != NL) e++
                index[String(source, at + 1, e - at - 1, Charsets.UTF_8)] = at
            }
            // Au début de la ligne suivante.
            while (at < n && source[at] != NL) at++
            at++
        }
    }

    fun has(name: String): Boolean = name in index

    /** Le dessin [name] tel quel. Rangé à part, sous son seul nom : le demander à chaque image ne fabrique rien. */
    fun anim(name: String): PxAnim = plain.getOrPut(name) { decode(name, null) }

    /** Le dessin [name] repeint par [recolor] ; [key] nomme cette variante, pour ne la fabriquer qu'une fois. */
    fun anim(name: String, key: String, recolor: ((Int) -> Int)?): PxAnim = cache.getOrPut("$name|$key") { decode(name, recolor) }

    /** Le dessin [name] repeint par [recolor], sans le garder : pour une variante qui change souvent (la tenue d'un héros). */
    fun fresh(name: String, recolor: ((Int) -> Int)?): PxAnim = decode(name, recolor)

    /** Le dessin [name] dans les couleurs du fichier, sans [filter] : pour y reconnaître une partie à sa couleur. */
    fun raw(name: String): PxAnim = cache.getOrPut("$name|raw") { decode(name, null, filtered = false) }

    /**
     * Le dessin [name] repeint zone par zone, quand la couleur seule ne dit pas ce qu'est un pixel (la flamme d'une
     * bougie a les mêmes rouges que sa cire). Le dessin `<name>_zones`, de même taille, donne à chaque pixel sa zone :
     * la couleur `00000N` pour la zone N, rien pour la zone 0. [paint] reçoit la zone et la couleur du fichier, et rend
     * la couleur à montrer ; [key] nomme cette variante, pour ne la fabriquer qu'une fois.
     */
    fun zoned(name: String, key: String, paint: (zone: Int, color: Int) -> Int): PxAnim = cache.getOrPut("$name|zoned|$key") {
        val z = zonedShape(name); val s = z.shape
        val f = filter
        val frames = z.frames
        if (frames != null) {
            // Une palette par variante, les numéros sont partagés.
            val pal = IntArray(z.colors.size)
            for (k in 1 until pal.size) pal[k] = paint(z.zones[k], z.colors[k]).let { c -> if (f == null) c else f(c) }
            PxAnim(Array(s.count) { PxSprite.indexed(s.w, s.h, frames[it], pal) }, s.ax, s.ay, s.restW, s.restH, s.base)
        } else {
            // Trop de couples pour un octet : en couleurs dépliées, comme avant.
            val zones = shape(name + "_zones")
            PxAnim(Array(s.count) { i ->
                val from = s.frames[i]; val zone = zones.frames[i]
                PxSprite(s.w, s.h, IntArray(from.size) { p ->
                    val k = from[p].toInt() and 255
                    if (k == 0) 0 else paint(zones.colors[zone[p].toInt() and 255] and 0xFFFFFF, s.colors[k]).let { c -> if (f == null) c else f(c) }
                })
            }, s.ax, s.ay, s.restW, s.restH, s.base)
        }
    }

    private fun zonedShape(name: String): ZonedShape = zonedShapes.getOrPut(name) {
        val s = shape(name); val zs = shape(name + "_zones")
        // Les couples (zone, numéro de couleur), numérotés dans l'ordre où ils apparaissent ; 0 reste le vide.
        val pairs = HashMap<Int, Int>()
        val zoneOf = ArrayList<Int>().apply { add(0) }; val colorOf = ArrayList<Int>().apply { add(0) }
        var fits = true
        val frames = Array(s.count) { i ->
            val from = s.frames[i]; val zone = zs.frames[i]
            val out = ByteArray(from.size)
            if (fits) for (p in from.indices) {
                val k = from[p].toInt() and 255
                if (k == 0) continue
                val zn = zs.colors[zone[p].toInt() and 255] and 0xFFFFFF
                val code = pairs.getOrPut(zn * 256 + k) { zoneOf.add(zn); colorOf.add(s.colors[k]); zoneOf.size - 1 }
                if (code > 255) { fits = false; break }
                out[p] = code.toByte()
            }
            out
        }
        if (fits) ZonedShape(s, zoneOf.toIntArray(), colorOf.toIntArray(), frames)
        else ZonedShape(s, IntArray(0), IntArray(0), null)
    }

    /** La fin de la ligne qui commence en [from]. */
    private fun lineEnd(from: Int): Int {
        var e = from
        while (e < source.size && source[e] != NL) e++
        return e
    }

    private fun text(from: Int, to: Int): String = String(source, from, to - from, Charsets.UTF_8).trim()

    private fun shape(name: String): Shape = shapes.getOrPut(name) {
        val at = index[name] ?: error("Dessin inconnu : $name")
        var end = lineEnd(at)
        val head = text(at, end).split(' ')
        val count = head[1].toInt(); val w = head[2].toInt(); val h = head[3].toInt()
        // La palette : une ligne qui commence par « ~ », une couleur par lettre de l'alphabet (numéros 1, 2, 3…).
        // « ~~ » : plus de couleurs que de lettres (MAX_COLORS au plus) ; chaque pixel s'écrit alors en deux lettres.
        var pos = end + 1
        end = lineEnd(pos)
        val pairs = pos + 1 < end && source[pos + 1] == TILDE
        val hexes = text(pos + (if (pairs) 2 else 1), end).split(' ').filter { it.isNotEmpty() }
        val colors = IntArray(hexes.size + 1)
        // Le rang de chaque lettre dans l'alphabet, plus un (0 : pas une lettre).
        val code = ByteArray(128)
        for (k in ALPHABET.indices) code[ALPHABET[k].code] = (k + 1).toByte()
        for ((k, hex) in hexes.withIndex()) colors[k + 1] = hex.toInt(16) or (0xFF shl 24)
        pos = end + 1
        // Les lignes, lues à même le texte : un nombre annonce une suite de pixels identiques.
        val frames = Array(count) {
            val px = ByteArray(w * h)
            for (y in 0 until h) {
                var o = y * w; var run = 0
                while (pos < source.size) {
                    val ch = source[pos++].toInt()
                    if (ch == 10) break
                    if (ch == 13) continue
                    if (ch in 48..57) { run = run * 10 + (ch - 48); continue }
                    val n = if (run == 0) 1 else run
                    run = 0
                    if (ch != 46) {
                        val c = if (pairs) (code[ch and 127] - 1) * ALPHABET.length + code[source[pos++].toInt() and 127] else code[ch and 127].toInt()
                        java.util.Arrays.fill(px, o, o + n, c.toByte())
                    }
                    o += n
                }
            }
            px
        }
        Shape(count, w, h, head[4].toInt(), head[5].toInt(), head[6].toInt(), head[7].toInt(), head[8].toInt(), colors, frames)
    }

    private fun decode(name: String, recolor: ((Int) -> Int)?, filtered: Boolean = true): PxAnim {
        val s = shape(name)
        val f = if (filtered) filter else null
        val pal = IntArray(s.colors.size)
        for (k in 1 until pal.size) {
            var c = s.colors[k]
            if (recolor != null) c = recolor(c)
            if (f != null) c = f(c)
            pal[k] = c
        }
        return PxAnim(Array(s.count) { PxSprite.indexed(s.w, s.h, s.frames[it], pal) }, s.ax, s.ay, s.restW, s.restH, s.base)
    }

    companion object {
        const val ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#\$%&()*+,-/:<=>?[]^_{|}"
        /** Le plus de couleurs d'un dessin : un pixel tient sur un octet (0 est le vide). */
        const val MAX_COLORS = 255
        private const val TILDE = '~'.code.toByte()
        private const val AT = '@'.code.toByte()
        private const val SPACE = ' '.code.toByte()
        private const val NL = '\n'.code.toByte()
    }
}
