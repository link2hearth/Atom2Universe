package com.Atom2Universe.app.games.cosmorun

import com.Atom2Universe.app.games.cosmorun.CosmoRunGame.EntityType
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/**
 * Le catalogue des motifs de piste. Un motif est une petite grille : 3 colonnes = 3 voies, une ligne =
 * une **rangée**, et une rangée dure [ROW_TIME] secondes de course quelle que soit la vitesse.
 * La première ligne est la plus proche du joueur.
 *
 * ```
 * .  vide                a  atome             A  atome en hauteur (il faut sauter)
 * h  barrière (saut)     H  barrière avec un atome au-dessus
 * l  portique (glissade) L  portique avec un atome dessous
 * #  navette à l'arrêt : toit praticable ; @ avec un atome sur le toit ; ^ une barrière ; = un portique
 * /  rampe (juste avant une navette, dans la même voie)
 * P  bonus (un simple atome quand aucun bonus n'est dû)
 * ```
 * Les `#@^=` empilés dans une voie forment UNE navette ; les `/` une rampe.
 * Les navettes qui roulent ne sont pas dans les grilles : c'est le metteur en scène qui les lance.
 */
object CosmoRunPatterns {
    const val ROW_TIME = .16f
    private const val LANES = CosmoRunGame.NUM_LANES

    /** [roofed] : posé sur le toit d'une navette. [lift] : hauteur du centre au-dessus de son appui. */
    class Cell(val lane: Int, val row: Int, val length: Int, val type: EntityType,
               val roofed: Boolean = false, val lift: Float = 0f)

    /**
     * [entry] / [exit] : voies sans navette dans les deux premières / dernières rangées.
     * [exitRoof] : voies où l'on peut finir sur un toit. [sideFree] : le motif se passe encore quand la
     * voie de gauche (bit 0) ou de droite (bit 1) est condamnée par une navette qui roule.
     */
    class Pattern(val name: String, val tier: Int, val weight: Int, val rows: Int, val cells: List<Cell>,
                  val entry: Int, val exit: Int, val exitRoof: Int, val breather: Boolean) {
        val hazardCount get() = cells.count { it.type.hazard }
        val hasPower get() = cells.any { it.type == EntityType.POWER }
        val sideFree: Int by lazy {
            (if (solvable(this, 1, blockedLane = 0)) 1 else 0) or (if (solvable(this, 1, blockedLane = LANES - 1)) 2 else 0)
        }
    }

    private class Def(val name: String, val tier: Int, val weight: Int, val breather: Boolean, val grid: List<String>)
    private val defs = ArrayList<Def>()

    private fun pattern(name: String, tier: Int, weight: Int = 3, breather: Boolean = false, grid: String) {
        defs.add(Def(name, tier, weight, breather, grid.trimIndent().lines().filter { it.isNotBlank() }.map { it.trim() }))
    }

    fun parse(name: String, tier: Int, weight: Int, breather: Boolean, grid: List<String>): Pattern {
        require(grid.all { it.length == LANES }) { "$name : chaque ligne doit avoir $LANES colonnes" }
        val cells = ArrayList<Cell>()
        val rows = grid.size
        for (lane in 0 until LANES) {
            var row = 0
            while (row < rows) {
                when (val ch = grid[row][lane]) {
                    '.' -> row++
                    '#', '@', '^', '=', '/' -> {
                        val ramp = ch == '/'
                        var end = row
                        while (end < rows && grid[end][lane] in "#@^=/" && (grid[end][lane] == '/') == ramp) end++
                        cells.add(Cell(lane, row, end - row, if (ramp) EntityType.RAMP else EntityType.WAGON))
                        if (!ramp) for (r in row until end) when (grid[r][lane]) {
                            '@' -> cells.add(Cell(lane, r, 1, EntityType.ATOM, roofed = true, lift = ATOM_LIFT))
                            '^' -> cells.add(Cell(lane, r, 1, EntityType.LOW, roofed = true))
                            '=' -> cells.add(Cell(lane, r, 1, EntityType.HIGH, roofed = true))
                        }
                        row = end
                    }
                    else -> {
                        when (ch) {
                            'a' -> cells.add(Cell(lane, row, 1, EntityType.ATOM, lift = ATOM_LIFT))
                            'A' -> cells.add(Cell(lane, row, 1, EntityType.ATOM, lift = ATOM_HIGH))
                            'h' -> cells.add(Cell(lane, row, 1, EntityType.LOW))
                            'H' -> {
                                cells.add(Cell(lane, row, 1, EntityType.LOW))
                                cells.add(Cell(lane, row, 1, EntityType.ATOM, lift = ATOM_HIGH))
                            }
                            'l' -> cells.add(Cell(lane, row, 1, EntityType.HIGH))
                            'L' -> {
                                cells.add(Cell(lane, row, 1, EntityType.HIGH))
                                cells.add(Cell(lane, row, 1, EntityType.ATOM, lift = ATOM_LOW))
                            }
                            'P' -> cells.add(Cell(lane, row, 1, EntityType.POWER, lift = 1.05f))
                            else -> error("$name : caractère « $ch » inconnu")
                        }
                        row++
                    }
                }
            }
        }
        var exitRoof = 0
        for (c in cells) if (c.type == EntityType.WAGON && c.row + c.length >= rows - 1) exitRoof = exitRoof or (1 shl c.lane)
        return Pattern(name, tier, weight, rows, cells, openLanes(cells, 0, minOf(2, rows)),
            openLanes(cells, maxOf(rows - 2, 0), rows), exitRoof, breather)
    }

    const val ATOM_LIFT = .95f
    const val ATOM_HIGH = 2.05f
    const val ATOM_LOW = .45f

    private fun openLanes(cells: List<Cell>, from: Int, to: Int): Int {
        var mask = (1 shl LANES) - 1
        for (c in cells) {
            if (!c.type.solid) continue
            if (c.row < to && c.row + c.length > from) mask = mask and (1 shl c.lane).inv()
        }
        return mask
    }

    val all: List<Pattern> by lazy { defs.map { parse(it.name, it.tier, it.weight, it.breather, it.grid) } }
    private val mirrors = HashMap<Pattern, Pattern>()

    /** Le même motif vu dans un miroir : double le catalogue. */
    fun mirror(p: Pattern): Pattern = synchronized(mirrors) {
        mirrors.getOrPut(p) {
            fun flip(mask: Int): Int {
                var out = 0
                for (l in 0 until LANES) if (mask and (1 shl l) != 0) out = out or (1 shl (LANES - 1 - l))
                return out
            }
            Pattern(p.name, p.tier, p.weight, p.rows,
                p.cells.map { Cell(LANES - 1 - it.lane, it.row, it.length, it.type, it.roofed, it.lift) },
                flip(p.entry), flip(p.exit), flip(p.exitRoof), p.breather)
        }
    }

    /**
     * Garde-fou d'écriture : recherche discrétisée en rangées. Un saut dure 4 rangées et franchit une
     * barrière pendant les 3 premières ; une glissade dure 3 rangées ; une voie par rangée au plus, et l'on
     * n'entre pas dans une voie tant que sa navette n'a pas fini de passer ([slack] rangées de marge en plus).
     * [blockedLane] : une voie condamnée d'un bout à l'autre (une navette y roule).
     */
    fun solvable(pattern: Pattern, slack: Int = 0, blockedLane: Int = -1): Boolean {
        val cell = Array(pattern.rows) { arrayOfNulls<MutableList<Cell>>(LANES) }
        for (c in pattern.cells) for (r in c.row until minOf(pattern.rows, c.row + c.length)) {
            val list = cell[r][c.lane] ?: ArrayList<Cell>().also { cell[r][c.lane] = it }
            list.add(c)
        }
        fun has(r: Int, lane: Int, type: EntityType, roofed: Boolean) =
            cell[r][lane]?.any { it.type == type && it.roofed == roofed } == true
        // mode : 0 debout, 1..4 en l'air, 5..7 en glissade
        fun safe(r: Int, lane: Int, level: Int, mode: Int): Boolean {
            val airClear = mode in 1..3
            val sliding = mode in 5..7
            if (level == 0 && has(r, lane, EntityType.WAGON, false)) return false
            if (has(r, lane, EntityType.LOW, level == 1) && !airClear) return false
            if (has(r, lane, EntityType.HIGH, level == 1) && !sliding) return false
            return true
        }
        var states = HashSet<Int>()
        for (lane in 0 until LANES) {
            if (lane == blockedLane) continue
            val onRamp = has(0, lane, EntityType.RAMP, false)
            for (mode in intArrayOf(0, 1, 2, 3, 5, 6, 7))
                if (onRamp || safe(0, lane, 0, mode)) states.add(lane * 100 + (if (onRamp) 10 else 0) + mode)
        }
        val modes = ArrayList<Int>(3)
        for (r in 1 until pattern.rows) {
            val next = HashSet<Int>()
            for (s in states) {
                val lane = s / 100; val level = s / 10 % 10; val mode = s % 10
                modes.clear()
                when (mode) {
                    in 1..3 -> modes.add(mode + 1)
                    5, 6 -> modes.add(mode + 1)
                    else -> { modes.add(0); modes.add(1); modes.add(5) }
                }
                for (dl in -1..1) {
                    val l2 = lane + dl
                    if (l2 !in 0 until LANES || l2 == blockedLane) continue
                    if (dl != 0 && level == 0 && (0..1 + slack).any { back ->
                            r - back >= 0 && has(r - back, l2, EntityType.WAGON, false) }) continue
                    for (m2 in modes) {
                        val ramp = has(r, l2, EntityType.RAMP, false)
                        val support = has(r, l2, EntityType.WAGON, false)
                        val lv = when {
                            ramp -> 1
                            support -> if (level == 1) 1 else continue
                            else -> if (level == 1 && m2 in 1..3) 1 else 0
                        }
                        if (!ramp && !safe(r, l2, lv, m2)) continue
                        next.add(l2 * 100 + lv * 10 + m2)
                    }
                }
            }
            if (next.isEmpty()) return false
            states = next
        }
        return true
    }

    init {
        // ── Respirations : des atomes, parfois un bonus, rien qui blesse ─────────────────────────
        pattern("river", 0, breather = true, weight = 4, grid = """
            .a.
            .a.
            .a.
            a..
            a..
            a..
            .a.
            ..a
            ..a
            ..a
            .a.
        """)
        pattern("gift", 0, breather = true, weight = 2, grid = """
            .a.
            .a.
            .P.
            .a.
            .a.
        """)
        pattern("gift_side", 0, breather = true, weight = 2, grid = """
            .a.
            a..
            a..
            P..
            a..
            .a.
        """)
        pattern("stairs", 0, breather = true, weight = 3, grid = """
            a..
            a..
            a..
            .a.
            .a.
            .a.
            ..a
            ..a
            ..a
        """)
        pattern("arcs", 0, breather = true, weight = 2, grid = """
            .a.
            .A.
            .a.
            ...
            .a.
            .A.
            .a.
        """)

        // ── Palier 1 : une seule idée à la fois ──────────────────────────────────────────────────
        pattern("hop", 1, weight = 4, grid = """
            .a.
            .a.
            hHh
            .a.
            .a.
        """)
        pattern("duck", 1, weight = 4, grid = """
            .a.
            .a.
            lLl
            .a.
            .a.
        """)
        pattern("block_mid", 1, grid = """
            .a.
            a#.
            a#.
            a#.
            a#.
            .a.
        """)
        pattern("corridor", 1, grid = """
            .a.
            #a#
            #a#
            #a#
            #a#
            .a.
        """)
        pattern("side_block", 1, grid = """
            #a.
            #a.
            #a.
            #a.
            .a.
        """)
        pattern("ramp_ride", 1, weight = 4, grid = """
            ./.
            ./.
            ./.
            .@.
            .@.
            .@.
            .@.
            .@.
            ...
        """)
        pattern("choice", 1, grid = """
            .a.
            h#l
            .#.
            .#.
            a.a
        """)

        // ── Palier 2 : deux gestes à la suite ────────────────────────────────────────────────────
        pattern("two_hops", 2, grid = """
            .a.
            hHh
            .a.
            .a.
            .a.
            .a.
            hHh
            .a.
        """)
        pattern("hop_duck", 2, weight = 4, grid = """
            .a.
            hHh
            .a.
            .a.
            .a.
            .a.
            lLl
            .a.
        """)
        pattern("sbend", 2, weight = 4, grid = """
            #a#
            #a#
            #a#
            .a.
            .a.
            a..
            a##
            a##
            a##
            a..
        """)
        pattern("wagon_mix", 2, grid = """
            .a#
            .a#
            hH#
            .a#
            .a#
            .a#
            lL#
            .a#
        """)
        pattern("roof_run", 2, weight = 4, grid = """
            ./.
            ./.
            ./.
            h@h
            .@.
            l@l
            .@.
            h@h
            .@.
            ...
        """)
        pattern("split", 2, grid = """
            .a.
            hLh
            .a.
            .a.
            .a.
            lHl
            .a.
        """)

        // ── Palier 3 : il faut lire deux coups à l'avance ────────────────────────────────────────
        pattern("squeeze", 3, grid = """
            #a#
            #a#
            #H#
            #a#
            #a#
            #a#
            #L#
            #a#
            .a.
        """)
        pattern("wall_gap", 3, weight = 4, grid = """
            ##a
            ##a
            ##a
            ..a
            ..a
            .a.
            a..
            a##
            a##
            a##
        """)
        pattern("roof_hop", 3, grid = """
            /..
            /..
            /..
            @hh
            @..
            @..
            .ll
            ...
            @..
            @hh
            @..
            ...
        """)
        pattern("roof_drop", 3, grid = """
            /.#
            /.#
            /.#
            @h#
            @.#
            @l#
            @.#
            ...
        """)
        pattern("triple", 3, grid = """
            .a.
            hHh
            .a.
            .a.
            .a.
            lLl
            .a.
            .a.
            .a.
            .a.
            hHh
            .a.
        """)

        // ── Palier 4 : enchaînements serrés ──────────────────────────────────────────────────────
        pattern("gauntlet", 4, grid = """
            .a.
            hHh
            .a.
            .a.
            .a.
            lLl
            .a.
            .a.
            .a.
            hHh
            .a.
        """)
        pattern("weave", 4, weight = 4, grid = """
            #a#
            #a#
            #a#
            .a.
            .a.
            a..
            a##
            a##
            a##
            a..
            a..
            .a.
            ##a
            ##a
            ##a
        """)
        pattern("roof_gates", 4, grid = """
            #/#
            #/#
            #/#
            #@#
            #^#
            #@#
            #@#
            #@#
            #=#
            #@#
            ...
        """)
        pattern("pinch", 4, grid = """
            #a.
            #a.
            #H.
            #a.
            .a#
            .a#
            .L#
            .a#
        """)

        // ── Palier 5 : à la limite ───────────────────────────────────────────────────────────────
        pattern("tight_squeeze", 5, grid = """
            #a#
            #a#
            #H#
            #a#
            #a#
            #L#
            #a#
            .a.
        """)
        pattern("switchback", 5, weight = 4, grid = """
            a##
            a##
            a##
            a..
            .a.
            ##a
            ##a
            ##a
            ..a
            .a.
            a##
            a##
            a##
        """)
        pattern("stutter", 5, grid = """
            .a.
            hHh
            .a.
            .a.
            .a.
            hHh
            .a.
            .a.
            .a.
            lLl
            .a.
            .a.
            .a.
            hHh
        """)
    }
}

/**
 * Le metteur en scène : choisit le prochain motif et l'intervalle qui le sépare du précédent. Il alterne
 * respirations et dangers, monte en palier avec la distance, et ne relie deux motifs que si une voie de
 * sortie du premier rejoint une voie d'entrée du second dans l'intervalle.
 */
class CosmoRunDirector(private val random: Random) {
    class Choice(val pattern: CosmoRunPatterns.Pattern, val gapRows: Int)

    private var previous: CosmoRunPatterns.Pattern? = null
    private val recent = ArrayDeque<String>()
    private var dangersSinceBreather = 0
    private var dangersBeforeBreather = 2
    private var started = false

    fun reset() {
        previous = null; recent.clear(); dangersSinceBreather = 0; dangersBeforeBreather = 2; started = false
    }

    /** Le prochain motif sera une respiration. */
    fun rest() { dangersSinceBreather = dangersBeforeBreather }

    /** Palier maximal à cette distance : un de plus tous les 450 m, jusqu'au 5 (à 1 800 m). */
    fun tierAt(distance: Float) = min(5, 1 + (distance / TIER_LENGTH).toInt())

    /**
     * [blockedLane] : voie de côté condamnée par une navette qui roule (-1 sinon) ; le motif choisi se
     * passe sans elle. [powerDue] : un bonus est attendu, la prochaine respiration en porte un.
     * [hard] : le passage qu'un raccourci permet d'éviter : aucune respiration, un palier au-dessus.
     */
    fun next(distance: Float, blockedLane: Int = -1, powerDue: Boolean = false, hard: Boolean = false): Choice {
        val all = CosmoRunPatterns.all
        val prev = previous
        val wantBreather = !hard && (!started || dangersSinceBreather >= dangersBeforeBreather)
        started = true
        val tier = min(5, tierAt(distance) + if (hard) 1 else 0)
        var pool = all.filter { it.breather == wantBreather && it.name !in recent && (wantBreather || it.tier <= tier) }
        if (wantBreather && powerDue && blockedLane < 0) pool.filter { it.hasPower }.takeIf { it.isNotEmpty() }?.let { pool = it }
        // Les motifs du palier courant pèsent le triple des paliers inférieurs.
        var candidates = pool.map { p -> p to (p.weight * if (!p.breather && p.tier >= tier) 3 else 1) }
        var pick: CosmoRunPatterns.Pattern? = null
        var gap = 2
        while (candidates.isNotEmpty() && pick == null) {
            val total = candidates.sumOf { it.second }
            var roll = random.nextInt(total)
            val chosen = candidates.first { roll -= it.second; roll < 0 }
            val first = if (random.nextBoolean()) CosmoRunPatterns.mirror(chosen.first) else chosen.first
            val second = if (first === chosen.first) CosmoRunPatterns.mirror(first) else chosen.first
            for (option in arrayOf(first, second)) {
                if (pick != null || !fits(option, blockedLane)) continue
                val g = gapBetween(prev, option, blockedLane)
                if (g != null) { pick = option; gap = g }
            }
            if (pick == null) candidates = candidates.filter { it !== chosen }
        }
        // Rien ne convient : une respiration au milieu, toujours franchissable.
        val result = pick ?: all.first { it.name == "arcs" }
        if (pick == null) gap = MAX_GAP
        // Passé le dernier palier, la piste ne monte plus : ce sont les respirations qui se raréfient.
        val rarer = ((distance - TIER_LENGTH * 4f) / 1200f).toInt().coerceIn(0, 2)
        if (result.breather) { dangersSinceBreather = 0; dangersBeforeBreather = 2 + random.nextInt(2) + rarer }
        else dangersSinceBreather++
        previous = result
        recent.addLast(result.name); while (recent.size > 2) recent.removeFirst()
        // Au début, de l'air entre les motifs ; il disparaît palier après palier.
        val air = if (result.breather) 0 else (4 - tier).coerceAtLeast(0)
        return Choice(result, if (prev == null) 0 else gap + air)
    }

    private fun fits(p: CosmoRunPatterns.Pattern, blockedLane: Int) = when (blockedLane) {
        -1 -> true
        0 -> p.sideFree and 1 != 0
        else -> p.sideFree and 2 != 0
    }

    /** Rangées vides à laisser entre [a] et [b], ou null si aucune voie de sortie ne rejoint une voie d'entrée. */
    fun gapBetween(a: CosmoRunPatterns.Pattern?, b: CosmoRunPatterns.Pattern, blockedLane: Int = -1): Int? {
        if (a == null) return 0
        val base = when {
            b.breather -> 1
            a.exitRoof != 0 -> 3       // on redescend d'un toit : quelques rangées de sol libre
            else -> 2
        }
        val closed = if (blockedLane >= 0) (1 shl blockedLane).inv() else -1
        val exits = (a.exit or a.exitRoof) and closed
        val entries = b.entry and closed
        var shift = CosmoRunGame.NUM_LANES
        for (x in 0 until CosmoRunGame.NUM_LANES) if (exits and (1 shl x) != 0)
            for (y in 0 until CosmoRunGame.NUM_LANES) if (entries and (1 shl y) != 0) shift = min(shift, abs(x - y))
        if (shift == CosmoRunGame.NUM_LANES) return null
        return maxOf(base, shift + 1)
    }

    companion object {
        const val TIER_LENGTH = 450f
        const val MAX_GAP = 4
    }
}
