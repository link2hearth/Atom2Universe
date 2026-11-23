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
        val px = IntArray(f.px.size)
        for (y in 0 until f.h) for (x in 0 until f.w) px[y * f.w + x] = f.px[y * f.w + f.w - 1 - x]
        PxSprite(f.w, f.h, px)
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
 *     lignes                « hauteur » lignes par image ; `12a` : douze pixels `a` ; le point est le vide
 *
 * Rien n'est décodé avant d'être demandé : la planche peut être grosse sans rien coûter au démarrage.
 */
class PxPack(private val source: String) {
    /** Où commence chaque dessin dans le texte (la position de son `@`) : rien n'est découpé ni copié d'avance. */
    private val index = HashMap<String, Int>()
    private val cache = HashMap<String, PxAnim>()
    private val plain = HashMap<String, PxAnim>()

    /** Appliquée à toutes les couleurs, après celle du dessin demandé (la variante 32 couleurs). */
    var filter: ((Int) -> Int)? = null
        set(value) { field = value; cache.clear(); plain.clear() }

    init {
        var at = if (source.startsWith("@")) 0 else source.indexOf("\n@") + 1
        while (at > 0 || source.startsWith("@")) {
            index[source.substring(at + 1, source.indexOf(' ', at))] = at
            val next = source.indexOf("\n@", at)
            if (next < 0) break
            at = next + 1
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
        val raw = decode(name, null, filtered = false); val zones = decode(name + "_zones", null, filtered = false)
        val f = filter
        PxAnim(Array(raw.frames.size) { i ->
            val from = raw.frames[i].px; val zone = zones.frames[i].px
            PxSprite(raw.w, raw.h, IntArray(from.size) { p ->
                if (from[p] == 0) 0 else paint(zone[p] and 0xFFFFFF, from[p]).let { c -> if (f == null) c else f(c) }
            })
        }, raw.ax, raw.ay, raw.restW, raw.restH, raw.base)
    }

    /** La fin de la ligne qui commence en [from]. */
    private fun lineEnd(from: Int): Int = source.indexOf('\n', from).let { if (it < 0) source.length else it }

    private fun decode(name: String, recolor: ((Int) -> Int)?, filtered: Boolean = true): PxAnim {
        val at = index[name] ?: error("Dessin inconnu : $name")
        var end = lineEnd(at)
        val head = source.substring(at, end).trim().split(' ')
        val count = head[1].toInt(); val w = head[2].toInt(); val h = head[3].toInt()
        // La palette : une ligne qui commence par « ~ », une couleur par lettre de l'alphabet.
        var pos = end + 1
        end = lineEnd(pos)
        val table = IntArray(128)
        var k = 0
        for (hex in source.substring(pos + 1, end).trim().split(' ')) {
            if (hex.isEmpty()) continue
            var c = hex.toInt(16) or (0xFF shl 24)
            if (recolor != null) c = recolor(c)
            if (filtered) filter?.let { c = it(c) }
            table[ALPHABET[k++].code] = c
        }
        pos = end + 1
        // Les lignes, lues à même le texte : un nombre annonce une suite de pixels identiques.
        val frames = Array(count) {
            val px = IntArray(w * h)
            for (y in 0 until h) {
                var o = y * w; var run = 0
                while (pos < source.length) {
                    val ch = source[pos++]
                    if (ch == '\n') break
                    if (ch == '\r') continue
                    if (ch in '0'..'9') { run = run * 10 + (ch - '0'); continue }
                    val n = if (run == 0) 1 else run
                    run = 0
                    if (ch != '.') java.util.Arrays.fill(px, o, o + n, table[ch.code])
                    o += n
                }
            }
            PxSprite(w, h, px)
        }
        return PxAnim(frames, head[4].toInt(), head[5].toInt(), head[6].toInt(), head[7].toInt(), head[8].toInt())
    }

    companion object {
        const val ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#\$%&()*+,-/:<=>?[]^_{|}"
    }
}
