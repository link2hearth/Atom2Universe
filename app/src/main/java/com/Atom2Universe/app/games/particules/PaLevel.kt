package com.Atom2Universe.app.games.particules

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Un niveau dessiné à la main (`assets/particules/levels.txt`).
 *
 * Monde carré : une grille de [Pa.COLS] colonnes, un caractère par brique.
 * - `.` vide ;
 * - une minuscule : brique de cette couleur (`r` rouge, `o` feu, `y` or, `g` vert, `t` sarcelle,
 *   `b` bleu, `p` violet, `k` rose, `w` blanc, `s` sable) ; la même en capitale : brique dure,
 *   qu'il faut chauffer deux fois ;
 * - `#` métal : la balle n'y peut rien, seul le plasma le fait fondre ;
 * - `1` brique qui lâche des balles, `2` brique qui élargit la raquette, `3` brique qui donne un
 *   bouclier (il rattrape une balle sous la raquette), `4` brique qui arme la raquette (elle tire) ;
 * - `^` brique de lave, `*` brique de glace (froide), `&` brique d'acide, `:` brique de poudre ;
 * - `a` brique d'eau ; `c` cristal : il vole en éclats tranchants, qui entament ce qu'ils touchent ;
 * - `x` bombe : touchée, elle explose et entame tout ce qui l'entoure, métal compris ;
 * - `v` roc : touché, il ne fond pas, il se décroche et tombe en écrasant ce qu'il rencontre ;
 * - matière déjà là : `~` eau, `%` gaz, `=` lave, `!` acide, `,` poudre.
 * Les lignes qui commencent par `;` sont des notes ; `@monde-niveau` ouvre un niveau.
 *
 * Mondes rond et à facettes : des pièces posées librement, une ligne par pose, en pixels du
 * terrain ([Pa.FW] de large, y vers le bas) et en degrés (0 vers la droite, 90 vers le bas).
 * Une ligne dit où poser, puis quoi :
 * - où : `at x y` · `row x y dx dy n` (n pièces, de proche en proche) · `ring cx cy rayon n départ`
 *   (n pièces en cercle) · `arc cx cy rayon n de à` (n pièces le long d'un arc) ·
 *   `spiral cx cy rayon0 rayon1 n départ tours` (n pièces en spirale, du rayon0 au rayon1) ;
 * - quoi : `disc rayon c` · `poly rayon côtés angle c` (polygone régulier, un sommet vers l'angle)
 *   · `bar largeur hauteur angle c` (rectangle tourné) ; `c` est un caractère de la grille ;
 *   · `bubble rayon c` : une bulle de la couleur `c`, qui emporte ses voisines de même couleur.
 * Sur un cercle, un arc ou une spirale, chaque pièce est tournée comme sa place : elle regarde
 * vers le dehors. Le mot `mirror` en tête de ligne pose aussi le reflet de chaque pièce de l'autre
 * côté du terrain.
 * La matière libre (`~ % = ! ,`) ne remplit que le vide : l'écrire après les pièces qui la tiennent.
 * Une pose peut bouger, en ajoutant en fin de ligne `spin cx cy vitesse` (ses pièces tournent
 * autour du point, en degrés par seconde) ou `slide dx dy période` (elles vont et viennent de
 * part et d'autre de leur place, une fois toutes les [période] secondes).
 */
class PaLevel(val world: Int, val number: Int, val rows: List<String>, val items: List<PaItem> = emptyList()) {
    /** Briques à faire fondre pour finir le niveau. */
    val goal: Int get() = rows.sumOf { row -> row.count { PaCode.breakable(PaCode.type(it)) } } + items.count { PaCode.breakable(PaCode.type(it.code)) }
}

/** Une pièce (ou une matière) posée librement : sa forme, son caractère de grille, et son mouvement s'il y en a un. */
class PaItem(val shape: PaShape, val code: Char, val motion: PaMotion? = null, val kind: Int = -1)

/**
 * Le mouvement d'une pièce. [spin] : elle tourne autour de ([a], [b]) à [c] degrés par seconde.
 * Sinon elle va et vient de ([a], [b]) de part et d'autre de sa place, en [c] secondes.
 */
class PaMotion(val spin: Boolean, val a: Float, val b: Float, val c: Float) {
    /** Le même mouvement, vu dans un miroir. */
    fun mirrored() = if (spin) PaMotion(true, Pa.FW - a, b, -c) else PaMotion(false, -a, b, c)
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
    const val B_BOMB = 9
    const val B_ROCK = 10
    const val B_SHIELD = 11
    const val B_LASER = 12
    const val B_WATER = 13
    const val B_BUBBLE = 14
    const val B_CRYSTAL = 15
    /** Matière libre déjà en place au début du niveau. */
    const val F_WATER = 20
    const val F_GAS = 21
    const val F_LAVA = 22
    const val F_ACID = 23
    const val F_POWDER = 24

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
        c == '3' -> B_SHIELD
        c == '4' -> B_LASER
        c == '^' -> B_LAVA
        c == '*' -> B_ICE
        c == '&' -> B_ACID
        c == ':' -> B_POWDER
        c == 'x' -> B_BOMB
        c == 'v' -> B_ROCK
        c == 'a' -> B_WATER
        c == 'c' -> B_CRYSTAL
        c == '~' -> F_WATER
        c == '%' -> F_GAS
        c == '=' -> F_LAVA
        c == '!' -> F_ACID
        c == ',' -> F_POWDER
        c in COLORS -> NORMAL
        c.lowercaseChar() in COLORS -> HARD
        else -> -1
    }

    fun isBrick(type: Int) = type in NORMAL..B_CRYSTAL
    /** Une brique de matière : en fondant, elle se répand (les autres éclatent sans rien laisser). */
    fun pours(type: Int) = type == B_LAVA || type == B_ICE || type == B_ACID || type == B_POWDER || type == B_WATER
    /** Une brique qui lâche une capsule de bonus en fondant. */
    fun drops(type: Int) = type == MULTI || type == WIDE || type == B_SHIELD || type == B_LASER
    /** Une brique qu'il faut faire fondre pour finir le niveau (tout sauf le métal). */
    fun breakable(type: Int) = isBrick(type) && type != METAL

    /** L'indice de couleur ([PaArt.TINTS]) d'une case. */
    fun tint(c: Char): Int = when (c) {
        '#' -> STEEL
        '1', '2', '3', '4' -> SUN
        '~', '*' -> ICE
        '%' -> T_CANDY
        '^', '=' -> T_LAVA
        '&', '!' -> LIME
        ':', ',', 'v' -> T_STONE
        'x' -> STEEL
        'a' -> 5
        'c' -> 8
        else -> COLORS.indexOf(c.lowercaseChar()).coerceAtLeast(0)
    }

    fun known(c: Char) = c == '.' || type(c) >= 0
}

object PaLevels {
    fun parse(source: String): List<PaLevel> {
        val out = ArrayList<PaLevel>()
        var world = 0; var number = 0
        val rows = ArrayList<String>()
        val items = ArrayList<PaItem>()
        fun flush() {
            if (world > 0) {
                require(rows.isNotEmpty() || items.isNotEmpty()) { "Niveau $world-$number vide" }
                out.add(PaLevel(world, number, rows.toList(), items.toList()))
            }
            rows.clear(); items.clear()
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
            if (' ' in line) {
                try { place(line, items) } catch (e: Exception) { throw IllegalArgumentException("Niveau $world-$number : ligne illisible : $line", e) }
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

    /** Lit une ligne de pose libre : où (`at`, `row`, `ring`, `arc`), puis quoi (`disc`, `poly`, `bar`). */
    private fun place(line: String, into: MutableList<PaItem>) {
        val t = line.split(' ').filter { it.isNotEmpty() }
        var k = 0
        fun num() = t[k++].toFloat()
        val mirrored = t[0] == "mirror"
        if (mirrored) k++
        // Les places : x, y, et l'angle dont la pièce y est tournée.
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>(); val turns = ArrayList<Float>()
        fun spot(x: Float, y: Float, turn: Float) { xs.add(x); ys.add(y); turns.add(turn) }
        when (t[k++]) {
            "at" -> spot(num(), num(), 0f)
            "row" -> { val x = num(); val y = num(); val dx = num(); val dy = num(); val n = num().toInt(); for (i in 0 until n) spot(x + dx * i, y + dy * i, 0f) }
            "ring" -> {
                val cx = num(); val cy = num(); val radius = num(); val n = num().toInt(); val start = num()
                for (i in 0 until n) { val a = start + i * 360f / n; spot(cx + radius * cos(a * RAD), cy + radius * sin(a * RAD), a) }
            }
            "arc" -> {
                val cx = num(); val cy = num(); val radius = num(); val n = num().toInt(); val from = num(); val to = num()
                for (i in 0 until n) { val a = if (n > 1) from + (to - from) * i / (n - 1) else from; spot(cx + radius * cos(a * RAD), cy + radius * sin(a * RAD), a) }
            }
            "spiral" -> {
                val cx = num(); val cy = num(); val r0 = num(); val r1 = num(); val n = num().toInt(); val start = num(); val loops = num()
                for (i in 0 until n) {
                    val f = if (n > 1) i / (n - 1f) else 0f
                    val a = start + 360f * loops * f; val radius = r0 + (r1 - r0) * f
                    spot(cx + radius * cos(a * RAD), cy + radius * sin(a * RAD), a)
                }
            }
            else -> throw IllegalArgumentException("où ?")
        }
        // La forme, à sa place ; [flip] : vue dans un miroir (l'angle a devient 180 - a).
        fun dir(angle: Float, flip: Boolean) = (if (flip) 180f - angle else angle) * RAD
        var kind = -1
        val build: (Float, Float, Float, Boolean) -> PaShape = when (t[k++]) {
            "disc" -> { val r = num(); { x, y, _, _ -> PaShape.disc(x, y, r) } }
            "bubble" -> { val r = num(); kind = PaCode.B_BUBBLE; { x, y, _, _ -> PaShape.disc(x, y, r) } }
            "poly" -> { val r = num(); val sides = num().toInt(); val angle = num(); { x, y, turn, flip -> PaShape.regular(x, y, r, sides, dir(angle + turn, flip)) } }
            "bar" -> { val bw = num(); val bh = num(); val angle = num(); { x, y, turn, flip -> PaShape.turned(x, y, bw / 2f, bh / 2f, dir(angle + turn, flip)) } }
            else -> throw IllegalArgumentException("quoi ?")
        }
        val code = t[k++].single()
        // Le mouvement, s'il y en a un.
        val motion = if (k == t.size) null else when (t[k++]) {
            "spin" -> PaMotion(true, num(), num(), num())
            "slide" -> PaMotion(false, num(), num(), num())
            else -> throw IllegalArgumentException("quel mouvement ?")
        }
        require(k == t.size && PaCode.type(code) >= 0 && (motion == null || PaCode.isBrick(PaCode.type(code))))
        for (i in xs.indices) {
            into.add(PaItem(build(xs[i], ys[i], turns[i], false), code, motion, kind))
            if (mirrored && abs(xs[i] - Pa.FW / 2f) > .5f) into.add(PaItem(build(Pa.FW - xs[i], ys[i], turns[i], true), code, motion?.mirrored(), kind))
        }
    }

    private const val RAD = 0.017453292f
}
