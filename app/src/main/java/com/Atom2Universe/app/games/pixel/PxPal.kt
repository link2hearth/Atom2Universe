package com.Atom2Universe.app.games.pixel

/**
 * La palette commune des jeux en pixel art : 32 couleurs, une lettre chacune. Tout ce qui
 * s'affiche en sort, ce qui donne aux jeux leur unité de vieille console.
 */
object PxPal {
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
        "lime" to "efgc", "stone" to "1234", "mint" to "uvk6", "sun" to "abc6", "sea" to "htuv",
        // Ajouté pour l'idle RPG (rareté Mythique).
        "ruby" to "7889"
    )
}
