package com.Atom2Universe.app.games.bulles

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Les niveaux sans fin de l'Aventure : après les niveaux faits main, chaque numéro donne toujours
 * le même plateau, fabriqué d'après lui seul. Pas plus dur d'un numéro à l'autre, mais varié :
 * une silhouette, une façon de la colorier, et un but qui tourne par groupes de cinq (tout vider,
 * losanges, plafond qui descend, faire tomber, grand plateau).
 *
 * Le robot ([BullesRobot]) joue ensuite le plateau sur plusieurs tirages : il prouve qu'il se
 * gagne et donne son [BullesLevel.par]. Un plateau trop court, trop long ou qu'il rate est refait.
 * Aucune classe Android : la fabrique tourne aussi dans les tests.
 */
object BullesGenerator {

    /** À augmenter dès que la fabrication change : les réglages gardés par l'écran en dépendent. */
    const val VERSION = 1

    /** Un niveau fabriqué, et la variante retenue (pour le refaire à l'identique sans le robot). */
    class Made(val level: BullesLevel, val variant: Int)

    private const val ATTEMPTS = 10
    private const val SEEDS = 15
    /** Variante de secours : un plateau simple, gardé quel que soit son réglage. */
    private const val EASY = 255
    /** Au-delà, une partie du robot compte comme perdue. */
    private const val MAX_SHOTS = 90
    /** Plus de bulles d'une même couleur d'un seul tenant, et le plateau part en un tir. */
    private const val MAX_GROUP = 14

    /** Les tirs du robot entre lesquels un niveau est gardé : ni expédié, ni interminable. */
    private fun range(level: BullesLevel): IntRange = when {
        level.goal == BullesGoal.GEMS -> 4..16
        level.goal == BullesGoal.DROP -> 6..20
        else -> 5..20
    }

    /**
     * Fabrique le niveau [number] et le règle. Un plateau trop vite fini est refait autrement ; un
     * plateau trop long, ou que le robot rate, est refait plus léger. [check] est appelé souvent :
     * il peut interrompre (annulation).
     */
    fun make(number: Int, check: () -> Unit = {}): Made {
        var lighten = 0
        for (attempt in 0 until ATTEMPTS) {
            val variant = attempt + 16 * lighten
            val draft = draft(number, variant)
            if (blocky(draft)) continue
            val wanted = range(draft)
            val par = measure(draft, check, quitBelow = wanted.first)
            when {
                par == null || par > wanted.last -> lighten = (lighten + 1).coerceAtMost(3)
                par >= wanted.first -> return Made(draft.withPar(par), variant)
            }
        }
        val easy = draft(number, EASY)
        return Made(easy.withPar(measure(easy, check) ?: 8), EASY)
    }

    /** Le même niveau qu'a rendu [make], sans rejouer le robot. */
    fun rebuild(number: Int, variant: Int, par: Int): BullesLevel = draft(number, variant).withPar(par)

    /**
     * Le nombre de tirs du robot pour ce plateau : sa médiane sur plusieurs tirages, relevée si
     * besoin pour que le stock ([BullesLevel.stock]) couvre quatre de ses parties sur cinq.
     * `null` s'il perd trop souvent. Avec [quitBelow], rend 0 sans finir dès que les premières
     * parties montrent un plateau plus court que cela.
     */
    fun measure(level: BullesLevel, check: () -> Unit = {}, quitBelow: Int = 0): Int? {
        val open = level.withPar(250)
        val needed = ArrayList<Int>(SEEDS)
        for (seed in 1L..SEEDS) {
            val game = BullesGame.adventure(open, level.number * 31L + seed)
            while (game.status == BullesStatus.PLAYING && game.shots < MAX_SHOTS) {
                check()
                val move = BullesRobot.best(game)
                if (move.swap) game.swap()
                game.fire(move.angle) ?: break
            }
            if (game.status == BullesStatus.WON) needed += game.shots
            if (seed == 5L && needed.size == 5 && needed.max() < quitBelow) return 0
            if (seed - needed.size > 2) return null
        }
        needed.sort()
        val median = needed[needed.size / 2]
        val most = needed[(needed.size * 4 / 5).coerceAtMost(needed.size - 1)]
        return maxOf(median, (most - 3) / 2)
    }

    /** Vrai si une couleur occupe d'un seul tenant plus de [MAX_GROUP] cases. */
    private fun blocky(level: BullesLevel): Boolean {
        val board = BullesBoard().apply { load(level.rows) }
        val seen = BooleanArray(board.cells.size)
        val queue = ArrayDeque<Int>()
        for (start in board.cells.indices) {
            val kind = board.cells[start]
            if (seen[start] || kind !in 0 until BullesBoard.COLORS) continue
            var size = 0
            seen[start] = true
            queue += start
            while (queue.isNotEmpty()) {
                val cell = queue.removeFirst()
                size++
                board.neighbours(cell / BullesBoard.COLS, cell % BullesBoard.COLS) { r, c ->
                    val n = r * BullesBoard.COLS + c
                    if (!seen[n] && board.cells[n] == kind) { seen[n] = true; queue += n }
                }
            }
            if (size > MAX_GROUP) return true
        }
        return false
    }

    // ── Le plateau ───────────────────────────────────────────────────────────

    private class Shape(val inside: (x: Float, row: Int, t: Float, d: Float) -> Boolean)

    /** Les silhouettes : [t] va de 0 (plafond) à 1 (dernière rangée), [d] = écart au milieu. */
    private val SHAPES = listOf(
        Shape { _, _, _, _ -> true },                                              // plein
        Shape { _, _, t, d -> d <= 4.6f - t * 3.2f },                              // entonnoir
        Shape { _, _, t, d -> d <= 1.3f + abs(t - 0.5f) * 6.6f },                  // sablier
        Shape { _, row, _, d -> row < 2 || d >= 2.4f },                            // deux piliers
        Shape { _, row, _, d -> row < 2 || d < 0.9f || d >= 3.4f },                // trois piliers
        Shape { _, row, t, d -> row < 1 || abs(d - 2.5f) <= 2.3f - t * 1.9f },     // deux grappes
        Shape { _, row, _, d -> !(row % 2 == 1 && d.toInt() % 2 == 1) },           // ajouré
        Shape { x, row, _, _ -> x <= 10.2f - row * 1.1f },                         // escalier
        Shape { _, _, t, d -> d <= 0.8f + (1f - abs(t - 0.5f) * 2f) * 3.8f },      // losange
        Shape { _, row, t, d -> row < 1 || abs(d - 2.3f) <= 0.6f + t * 1.6f },     // deux cloches
    )

    private const val PAINTS = 6

    private fun draft(number: Int, variant: Int): BullesLevel {
        val easy = variant == EASY
        val lighten = if (easy) 0 else variant / 16
        val random = Random(number * 7919L + (variant % 16) * 104_729L + lighten * 1_299_709L + 13L)
        val kind = Math.floorMod(number, 5)
        val goal = when (kind) {
            1 -> BullesGoal.GEMS
            3 -> BullesGoal.DROP
            else -> BullesGoal.CLEAR
        }
        val ceiling = kind == 2
        var colours = when (random.nextInt(6)) { 0 -> 4; 5 -> 6; else -> 5 } - lighten
        if (goal == BullesGoal.DROP || ceiling) colours = colours.coerceAtMost(5)
        colours = if (easy) 4 else colours.coerceIn(3, BullesBoard.COLORS)
        var rows = when (kind) {
            0 -> 5 + random.nextInt(3)
            1 -> 5 + random.nextInt(2)
            2 -> 4 + random.nextInt(3)
            3 -> 5 + random.nextInt(2)
            else -> 7 + random.nextInt(3)
        } - lighten
        rows = if (easy) 5 else rows.coerceAtLeast(4)

        val shape = SHAPES[if (easy) 0 else random.nextInt(SHAPES.size)]
        val mirror = random.nextBoolean()
        val board = BullesBoard()
        for (row in 0 until rows) for (col in 0 until board.width(row)) {
            var x = board.x(row, col)
            if (mirror) x = BullesBoard.WIDTH - x
            val t = if (rows > 1) row.toFloat() / (rows - 1) else 0f
            if (shape.inside(x, row, t, abs(x - BullesBoard.WIDTH / 2f))) board[row, col] = 0
        }
        prune(board)
        if (board.count() < 14) for (row in 0 until rows) for (col in 0 until board.width(row)) board[row, col] = 0

        paint(board, random, colours, if (easy) 0 else random.nextInt(PAINTS))

        if (goal == BullesGoal.GEMS) hang(board, random, 3 + random.nextInt(4))
        val count = board.count()
        return BullesLevel(
            number = number,
            goal = if (goal == BullesGoal.GEMS && board.gems() == 0) BullesGoal.CLEAR else goal,
            par = 12,
            rows = export(board),
            target = if (goal == BullesGoal.DROP) (count / 2).coerceIn(12, 18) else 0,
            dropEvery = if (ceiling) 6 + random.nextInt(3) else 0,
            rowEvery = if (goal == BullesGoal.DROP) 5 + random.nextInt(2) else 0,
        )
    }

    /** Retire ce qui ne tient pas au plafond de proche en proche. */
    private fun prune(board: BullesBoard) {
        val held = HashSet<Int>()
        val queue = ArrayDeque<Int>()
        for (col in 0 until board.width(0)) if (board[0, col] != BullesBoard.EMPTY) { held += col; queue += col }
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            board.neighbours(cell / BullesBoard.COLS, cell % BullesBoard.COLS) { r, c ->
                if (board[r, c] != BullesBoard.EMPTY && held.add(r * BullesBoard.COLS + c)) queue += r * BullesBoard.COLS + c
            }
        }
        for (cell in board.cells.indices) if (board.cells[cell] != BullesBoard.EMPTY && cell !in held) board.cells[cell] = BullesBoard.EMPTY
    }

    /** Colorie les cases occupées, d'une des [PAINTS] façons, avec les couleurs dans un ordre au hasard. */
    private fun paint(board: BullesBoard, random: Random, colours: Int, style: Int) {
        val order = (0 until BullesBoard.COLORS).shuffled(random).take(colours)
        val wide = 2 + random.nextInt(2)
        val lean = if (random.nextBoolean()) 0.5f else -0.5f
        val symmetric = random.nextBoolean()
        val tall = 1 + random.nextInt(2)
        for (row in 0 until BullesBoard.ROWS) for (col in 0 until board.width(row)) {
            if (board[row, col] == BullesBoard.EMPTY) continue
            val x = board.x(row, col)
            val d = abs(x - BullesBoard.WIDTH / 2f)
            val index = when (style) {
                0 -> ((if (symmetric) d + 0.5f else x) / wide).toInt()                     // bandes debout
                1 -> row / tall                                                             // bandes couchées
                2 -> (sqrt((x - 5f) * (x - 5f) + (row * BullesBoard.ROW_H + 0.5f).let { it * it }) / 1.35f).toInt() // anneaux
                3 -> ((x + row * lean + 20f) / wide).toInt()                                // rayures penchées
                4 -> ((x / 2f).toInt() + row * (1 + tall))                                  // paires décalées
                else -> -1                                                                  // taches
            }
            board[row, col] = if (index >= 0) order[index % colours] else patch(board, random, order, row, col, symmetric)
        }
    }

    /** Une tache : la couleur d'une voisine déjà coloriée, souvent ; sinon une couleur au hasard. */
    private fun patch(board: BullesBoard, random: Random, order: List<Int>, row: Int, col: Int, symmetric: Boolean): Int {
        // Moitié droite d'un plateau symétrique : la couleur de la case en miroir.
        val twin = board.width(row) - 1 - col
        if (symmetric && twin < col) return board[row, twin]
        if (random.nextFloat() < 0.62f) {
            val around = ArrayList<Int>(3)
            if (col > 0 && board[row, col - 1] in order) around += board[row, col - 1]
            if (row > 0) {
                val first = if (board.wide(row)) col - 1 else col
                for (c in first..first + 1) if (c in 0 until board.width(row - 1) && board[row - 1, c] in order) around += board[row - 1, c]
            }
            // La case vaut encore 0 (occupée, pas coloriée) : seules les voisines déjà passées comptent.
            if (around.isNotEmpty()) return around[random.nextInt(around.size)]
        }
        return order[random.nextInt(order.size)]
    }

    /** Suspend des losanges sous les bulles qui n'ont rien en dessous, les plus basses d'abord. */
    private fun hang(board: BullesBoard, random: Random, wanted: Int) {
        val spots = ArrayList<Int>()
        for (row in BullesBoard.LIMIT - 5 downTo 0) {
            val line = ArrayList<Int>()
            for (col in 0 until board.width(row)) {
                if (board[row, col] !in 0 until BullesBoard.COLORS) continue
                // Les deux cases sous celle-ci, dans la rangée suivante.
                val first = if (board.wide(row)) col - 1 else col
                val below = (first..first + 1).filter { it in 0 until board.width(row + 1) }
                if (below.isNotEmpty() && below.all { board[row + 1, it] == BullesBoard.EMPTY }) {
                    line += (row + 1) * BullesBoard.COLS + below[random.nextInt(below.size)]
                }
            }
            spots += line.shuffled(random)
        }
        var hung = 0
        for (spot in spots) {
            if (hung >= wanted) break
            if (board.cells[spot] != BullesBoard.EMPTY) continue
            board.cells[spot] = BullesBoard.GEM
            hung++
        }
    }

    private fun export(board: BullesBoard): List<String> {
        val last = board.lowest()
        return (0..last).map { row ->
            String(CharArray(board.width(row)) { col ->
                when (val kind = board[row, col]) {
                    BullesBoard.EMPTY -> '.'
                    BullesBoard.GEM -> '*'
                    else -> 'a' + kind
                }
            })
        }
    }
}
