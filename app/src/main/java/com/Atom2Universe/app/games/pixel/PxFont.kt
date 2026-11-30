package com.Atom2Universe.app.games.pixel

import com.Atom2Universe.app.util.SecureAssets
import android.content.res.AssetManager
import kotlin.math.max

/**
 * La police du jeu : capitales de 7 pixels de haut, largeur variable. Les lettres accentuées
 * sont composées (lettre + accent posé au-dessus), ce qui couvre tout le français.
 */
class PxFont(source: String) {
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

    companion object {
        const val LINE = 12
        /** La police commune à tous les jeux en pixel art. */
        const val ASSET = "pixel/polices/commune.txt"

        fun load(assets: AssetManager): PxFont = PxFont(SecureAssets.text(assets, ASSET))
    }
}
