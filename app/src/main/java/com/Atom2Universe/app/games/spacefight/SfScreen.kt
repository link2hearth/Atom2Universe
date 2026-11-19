package com.Atom2Universe.app.games.spacefight

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * La palette du jeu : 32 couleurs, une lettre chacune. Tout ce qui s'affiche en sort, ce qui
 * donne au jeu son unité de vieille console.
 */
object SfPal {
    private const val KEYS = "0123456789abcdefghijklmnopqrstuv"
    private val VALUES = intArrayOf(
        0x0b0b14, 0x1c1c2e, 0x2e3350, 0x4a5578, 0x7b89a8, 0xb8c4d8, 0xf4f4f4, // 0-6 : du noir au blanc
        0x5a1f2e, 0xb0303a, 0xe8553a, 0xf59a34, 0xffd75e, 0xfff3b0,           // 7-c : rouges, orange, jaunes
        0x1f4d3a, 0x2f8f4e, 0x7bd65a, 0xc8f58a,                               // d-g : verts
        0x173a6b, 0x2867c4, 0x4aa8ff, 0x9be0ff,                               // h-k : bleus
        0x3b1f5e, 0x7a3fb8, 0xc066e8, 0xff9ee0,                               // l-o : violets, rose
        0x4a2f1e, 0x8a5a34, 0xc89058, 0xe8c898,                               // p-s : bruns, sable
        0x0f5e63, 0x1fa8a0, 0x6ff0d8                                          // t-v : sarcelles
    )
    private val table = IntArray(128).also { t -> KEYS.forEachIndexed { i, c -> t[c.code] = VALUES[i] or (0xFF shl 24) } }

    /** Couleur opaque d'une lettre de palette ; 0 (transparent) pour toute autre lettre. */
    fun of(c: Char): Int = if (c.code < 128) table[c.code] else 0
    fun known(c: Char) = of(c) != 0

    val BLACK = of('0'); val NAVY = of('1'); val SLATE = of('2'); val STEEL = of('3'); val GREY = of('4')
    val PALE = of('5'); val WHITE = of('6'); val MAROON = of('7'); val RED = of('8'); val FLAME = of('9')
    val ORANGE = of('a'); val YELLOW = of('b'); val CREAM = of('c'); val GREEN = of('e'); val LIME = of('f')
    val DEEP = of('h'); val BLUE = of('i'); val SKY = of('j'); val CYAN = of('k'); val PURPLE = of('m')
    val VIOLET = of('n'); val PINK = of('o'); val TEAL = of('u'); val AQUA = of('v')

    /** Dégradés à quatre tons, du plus sombre au plus clair, pour l'ombrage des coques. */
    val RAMPS = mapOf(
        "steel" to "2345", "red" to "789a", "green" to "defg", "blue" to "hijk", "purple" to "lmno",
        "brown" to "pqrs", "teal" to "tuvk", "gold" to "qabc", "white" to "3456", "dark" to "0123",
        "fire" to "89ab", "rose" to "7mno", "ice" to "ijk6", "moss" to "tdef",
        // Ajoutés pour Survivor.
        "sand" to "qrsc", "bone" to "rsc6", "void" to "01lm", "lava" to "78ab", "candy" to "mno6",
        "lime" to "efgc", "stone" to "1234", "mint" to "uvk6", "sun" to "abc6", "sea" to "htuv"
    )
}

/** Une image en pixels : couleurs ARGB, 0 pour le vide. */
class SfSprite(val w: Int, val h: Int, val px: IntArray)

/**
 * L'écran du jeu : un tableau de pixels de basse définition. Tout y est dessiné point par
 * point, puis l'image entière est agrandie d'un facteur entier vers l'écran réel.
 */
class SfScreen(val w: Int, h: Int) {
    var h: Int = h
        private set
    val buf = IntArray(w * MAX_H)

    fun resize(height: Int) { h = height.coerceIn(1, MAX_H) }

    fun clear(color: Int) = java.util.Arrays.fill(buf, 0, w * h, color)

    fun px(x: Int, y: Int, c: Int) { if (x in 0 until w && y in 0 until h) buf[y * w + x] = c }

    fun rect(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
        val x0 = max(0, x); val x1 = min(w, x + rw); if (x0 >= x1) return
        for (yy in max(0, y) until min(h, y + rh)) java.util.Arrays.fill(buf, yy * w + x0, yy * w + x1, c)
    }

    fun frame(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
        rect(x, y, rw, 1, c); rect(x, y + rh - 1, rw, 1, c); rect(x, y, 1, rh, c); rect(x + rw - 1, y, 1, rh, c)
    }

    /** Assombrit une zone un pixel sur deux (ou trois sur quatre) : le fondu des vieilles consoles. */
    fun shade(x: Int, y: Int, rw: Int, rh: Int, c: Int, level: Int = 2) {
        for (yy in max(0, y) until min(h, y + rh)) for (xx in max(0, x) until min(w, x + rw)) {
            val on = when (level) { 1 -> (xx and 1 == 0) && (yy and 1 == 0); 2 -> (xx + yy) and 1 == 0
                3 -> !((xx and 1 == 0) && (yy and 1 == 0)); else -> true }
            if (on) buf[yy * w + xx] = c
        }
    }

    fun blit(s: SfSprite, x: Int, y: Int, flash: Int = 0, flipX: Boolean = false) {
        val x0 = max(0, x); val x1 = min(w, x + s.w); val y0 = max(0, y); val y1 = min(h, y + s.h)
        if (x0 >= x1 || y0 >= y1) return
        if (flash == 0 && !flipX) {
            // Le cas de presque tous les dessins : une boucle nue, sans test par pixel autre que le vide.
            val src = s.px
            for (yy in y0 until y1) {
                var i = (yy - y) * s.w + (x0 - x); var o = yy * w + x0
                val end = o + (x1 - x0)
                while (o < end) { val c = src[i++]; if (c != 0) buf[o] = c; o++ }
            }
            return
        }
        for (yy in y0 until y1) {
            val row = (yy - y) * s.w; val out = yy * w
            for (xx in x0 until x1) {
                val c = s.px[row + if (flipX) s.w - 1 - (xx - x) else xx - x]
                if (c != 0) buf[out + xx] = if (flash != 0) flash else c
            }
        }
    }

    /** Centré sur un point du jeu (coordonnées flottantes, arrondies au pixel). */
    fun blitC(s: SfSprite, cx: Float, cy: Float, flash: Int = 0, flipX: Boolean = false) =
        blit(s, (cx - s.w / 2f).roundToInt(), (cy - s.h / 2f).roundToInt(), flash, flipX)

    fun disc(cx: Float, cy: Float, r: Float, c: Int) {
        val ix = cx.roundToInt(); val iy = cy.roundToInt(); val ir = r.toInt(); val r2 = r * r
        for (dy in -ir..ir) {
            val yy = iy + dy; if (yy < 0 || yy >= h) continue
            var half = 0
            while ((half + 1) * (half + 1) + dy * dy <= r2) half++
            val x0 = max(0, ix - half); val x1 = min(w, ix + half + 1)
            if (x0 < x1) java.util.Arrays.fill(buf, yy * w + x0, yy * w + x1, c)
        }
    }

    fun ring(cx: Float, cy: Float, r: Float, c: Int, dotted: Boolean = false) {
        val n = max(8, (r * 6.3f).toInt())
        for (i in 0 until n) {
            if (dotted && i % 2 == 1) continue
            val a = i * 6.2831855f / n
            px((cx + cos(a) * r).roundToInt(), (cy + sin(a) * r).roundToInt(), c)
        }
    }

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
        var x = x0; var y = y0
        val dx = abs(x1 - x0); val dy = -abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        while (true) {
            px(x, y, c)
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 >= dy) { err += dy; x += sx }
            if (e2 <= dx) { err += dx; y += sy }
        }
    }

    // ── Texte ─────────────────────────────────────────────────────────────────────────────────

    /** Écrit en capitales, à l'échelle voulue. [align] : 0 gauche, 1 centré sur [x], 2 droite. */
    fun text(font: SfFont, s: String, x: Int, y: Int, c: Int, align: Int = 0, scale: Int = 1, shadow: Int = 0) {
        val str = font.prepare(s)
        var cx = when (align) { 1 -> x - font.width(str) * scale / 2; 2 -> x - font.width(str) * scale; else -> x }
        for (ch in str) {
            val g = font.glyph(ch)
            if (shadow != 0) glyph(g, cx + scale, y + scale, shadow, scale)
            glyph(g, cx, y, c, scale)
            cx += (g.w + 1) * scale
        }
    }

    /** Un nombre sur [digits] chiffres, sans fabriquer de texte : pour ce qui se redessine à chaque image. */
    fun number(font: SfFont, value: Int, digits: Int, x: Int, y: Int, c: Int, shadow: Int = 0) {
        var div = 1; repeat(digits - 1) { div *= 10 }
        var cx = x
        for (i in 0 until digits) {
            val g = font.digit((value / div) % 10)
            if (shadow != 0) glyph(g, cx + 1, y + 1, shadow, 1)
            glyph(g, cx, y, c, 1)
            cx += g.w + 1; div /= 10
        }
    }

    private fun glyph(g: SfFont.Glyph, x: Int, y: Int, c: Int, scale: Int) {
        for (gy in 0 until g.h) for (gx in 0 until g.w) {
            if (!g.bits[gy * g.w + gx]) continue
            if (scale == 1) px(x + gx, y + gy + g.dy, c) else rect(x + gx * scale, y + (gy + g.dy) * scale, scale, scale, c)
        }
    }

    /** Texte sur plusieurs lignes, coupé aux espaces ; rend la hauteur occupée. */
    fun paragraph(font: SfFont, s: String, x: Int, y: Int, width: Int, c: Int, align: Int = 0, shadow: Int = 0): Int {
        var yy = y
        for (line in font.wrap(s, width)) {
            text(font, line, if (align == 1) x + width / 2 else x, yy, c, align, 1, shadow)
            yy += SfFont.LINE
        }
        return yy - y
    }

    companion object { const val MAX_H = 800 }
}

/**
 * La police du jeu : capitales de 7 pixels de haut, largeur variable. Les lettres accentuées
 * sont composées (lettre + accent posé au-dessus), ce qui couvre tout le français.
 */
class SfFont(source: String) {
    class Glyph(val w: Int, val h: Int, val dy: Int, val bits: BooleanArray)

    private val glyphs = HashMap<Char, Glyph>()
    private val fallback: Glyph

    init {
        val raw = HashMap<String, List<String>>()
        var name: String? = null
        val rows = ArrayList<String>()
        fun flush() { name?.let { raw[it] = rows.toList() }; rows.clear() }
        for (line in source.lines()) {
            val l = line.trimEnd()
            if (l.startsWith("@")) { flush(); name = l.substring(1) } else if (l.isNotEmpty() && name != null) rows.add(l)
        }
        flush()
        fun make(rows: List<String>, dy: Int = 0): Glyph {
            val w = rows.maxOf { it.length }
            return Glyph(w, rows.size, dy, BooleanArray(w * rows.size) { i -> rows[i / w].getOrElse(i % w) { '.' } == '#' })
        }
        for ((key, r) in raw) if (key.length == 1) glyphs[key[0]] = make(r)
        glyphs[' '] = Glyph(3, 1, 0, BooleanArray(3))
        fallback = glyphs['?'] ?: glyphs.getValue(' ')
        // Accents : trois rangées au-dessus de la lettre (ou deux dessous pour la cédille).
        fun compose(target: Char, base: Char, accent: String) {
            val b = glyphs[base] ?: return
            val a = raw[accent] ?: return
            val below = accent == "cedilla"
            val aw = a.maxOf { it.length }
            val w = max(b.w, aw); val top = if (below) 0 else 3; val h = b.h + 3 + if (below) 0 else 0
            val bits = BooleanArray(w * (b.h + 3))
            val bx = (w - b.w) / 2; val ax = (w - aw) / 2
            for (y in 0 until b.h) for (x in 0 until b.w) if (b.bits[y * b.w + x]) bits[(y + top) * w + x + bx] = true
            for (y in a.indices) for (x in a[y].indices) if (a[y][x] == '#') bits[((if (below) b.h else 0) + y) * w + x + ax] = true
            glyphs[target] = Glyph(w, h, if (below) 0 else -3, bits)
        }
        for ((t, b) in listOf('É' to 'E', 'Í' to 'I', 'Ó' to 'O', 'Ú' to 'U', 'Á' to 'A')) compose(t, b, "acute")
        for ((t, b) in listOf('È' to 'E', 'À' to 'A', 'Ù' to 'U')) compose(t, b, "grave")
        for ((t, b) in listOf('Ê' to 'E', 'Â' to 'A', 'Û' to 'U', 'Ô' to 'O', 'Î' to 'I')) compose(t, b, "circumflex")
        for ((t, b) in listOf('Ë' to 'E', 'Ï' to 'I', 'Ü' to 'U', 'Ö' to 'O')) compose(t, b, "diaeresis")
        compose('Ç', 'C', "cedilla")
    }

    fun glyph(c: Char): Glyph = glyphs[c] ?: fallback
    private val digits by lazy { Array(10) { glyph('0' + it) } }
    fun digit(d: Int): Glyph = digits[d.coerceIn(0, 9)]
    // Les mêmes textes reviennent à chaque image : on ne les remet en capitales qu'une fois.
    private val prepared = HashMap<String, String>()
    fun has(c: Char): Boolean = c in glyphs

    /** Capitales et signes typographiques ramenés à ce que la police sait dessiner. */
    fun prepare(s: String): String {
        prepared[s]?.let { return it }
        val out = prepareRaw(s)
        if (prepared.size > 400) prepared.clear()
        prepared[s] = out
        return out
    }

    private fun prepareRaw(s: String): String = buildString(s.length) {
        for (c in s.uppercase()) append(when (c) { '’', '‘' -> '\''; '“', '”' -> '"'; ' ', ' ' -> ' '; '–', '—' -> '-'; else -> c })
    }

    fun width(prepared: String): Int { var n = 0; for (c in prepared) n += glyph(c).w + 1; return max(0, n - 1) }

    fun wrap(s: String, width: Int): List<String> {
        val out = ArrayList<String>()
        for (para in prepare(s).split('\n')) {
            var line = ""
            for (word in para.split(' ')) {
                val trial = if (line.isEmpty()) word else "$line $word"
                if (width(trial) <= width || line.isEmpty()) line = trial else { out.add(line); line = word }
            }
            out.add(line)
        }
        return out
    }

    companion object { const val LINE = 12 }
}
