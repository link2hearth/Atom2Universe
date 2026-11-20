package com.Atom2Universe.app.games.particules

/**
 * Un niveau dessiné à la main (`assets/particules/levels.txt`).
 *
 * Monde carré : une grille de [Pa.COLS] colonnes, un caractère par brique.
 * - `.` vide ;
 * - une minuscule : brique de cette couleur (`r` rouge, `o` feu, `y` or, `g` vert, `t` sarcelle,
 *   `b` bleu, `p` violet, `k` rose, `w` blanc, `s` sable) ; la même en capitale : brique dure,
 *   qu'il faut chauffer deux fois ;
 * - `#` métal : la balle n'y peut rien, seul le plasma le fait fondre ;
 * - `1` brique qui lâche des balles, `2` brique qui élargit la raquette ;
 * - `^` brique de lave, `*` brique de glace (froide), `&` brique d'acide, `:` brique de poudre ;
 * - matière déjà là : `~` eau, `%` gaz, `=` lave, `!` acide, `,` poudre.
 * Les lignes qui commencent par `;` sont des notes ; `@monde-niveau` ouvre un niveau.
 */
class PaLevel(val world: Int, val number: Int, val rows: List<String>) {
    /** Briques à faire fondre pour finir le niveau. */
    val goal: Int get() = rows.sumOf { row -> row.count { PaCode.breakable(PaCode.type(it)) } }
}

/** Ce que veut dire un caractère de niveau. */
object PaCode {
    const val NORMAL = 0
    const val HARD = 1
    const val METAL = 2
    const val MULTI = 3
    const val WIDE = 4
    const val B_LAVA = 5
    const val B_ICE = 6
    const val B_ACID = 7
    const val B_POWDER = 8
    /** Matière libre déjà en place au début du niveau. */
    const val F_WATER = 10
    const val F_GAS = 11
    const val F_LAVA = 12
    const val F_ACID = 13
    const val F_POWDER = 14

    private const val COLORS = "roygtbpkws"
    // Indices de couleur, dans l'ordre de PaArt.TINTS.
    const val STEEL = 10
    const val ICE = 11
    const val LIME = 12
    const val SUN = 13
    const val T_LAVA = 14
    const val T_STONE = 15
    const val T_BROWN = 16
    const val T_CANDY = 17

    /** Le genre de case, ou -1 pour le vide. */
    fun type(c: Char): Int = when {
        c == '#' -> METAL
        c == '1' -> MULTI
        c == '2' -> WIDE
        c == '^' -> B_LAVA
        c == '*' -> B_ICE
        c == '&' -> B_ACID
        c == ':' -> B_POWDER
        c == '~' -> F_WATER
        c == '%' -> F_GAS
        c == '=' -> F_LAVA
        c == '!' -> F_ACID
        c == ',' -> F_POWDER
        c in COLORS -> NORMAL
        c.lowercaseChar() in COLORS -> HARD
        else -> -1
    }

    fun isBrick(type: Int) = type in NORMAL..B_POWDER
    /** Une brique qu'il faut faire fondre pour finir le niveau (tout sauf le métal). */
    fun breakable(type: Int) = isBrick(type) && type != METAL

    /** L'indice de couleur ([PaArt.TINTS]) d'une case. */
    fun tint(c: Char): Int = when (c) {
        '#' -> STEEL
        '1', '2' -> SUN
        '~', '*' -> ICE
        '%' -> T_CANDY
        '^', '=' -> T_LAVA
        '&', '!' -> LIME
        ':', ',' -> T_STONE
        else -> COLORS.indexOf(c.lowercaseChar()).coerceAtLeast(0)
    }

    fun known(c: Char) = c == '.' || type(c) >= 0
}

object PaLevels {
    fun parse(source: String): List<PaLevel> {
        val out = ArrayList<PaLevel>()
        var world = 0; var number = 0
        val rows = ArrayList<String>()
        fun flush() {
            if (world > 0) {
                require(rows.isNotEmpty()) { "Niveau $world-$number vide" }
                out.add(PaLevel(world, number, rows.toList()))
            }
            rows.clear()
        }
        for (raw in source.lines()) {
            val line = raw.trimEnd()
            if (line.isEmpty() || line.startsWith(";")) continue
            if (line.startsWith("@")) {
                flush()
                val parts = line.substring(1).trim().split('-')
                world = parts[0].toInt(); number = parts[1].toInt()
                continue
            }
            require(line.length == Pa.COLS) { "Niveau $world-$number : ligne de ${line.length} cases au lieu de ${Pa.COLS} : $line" }
            require(line.all { PaCode.known(it) }) { "Niveau $world-$number : caractère inconnu dans $line" }
            rows.add(line)
            require(rows.size <= Pa.MAX_ROWS) { "Niveau $world-$number : trop de lignes" }
        }
        flush()
        return out
    }
}
