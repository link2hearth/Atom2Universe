package com.Atom2Universe.app.games.bulles

import kotlin.random.Random

/** Le but d'un niveau : tout vider, faire tomber les losanges, ou faire tomber un nombre de bulles. */
enum class BullesGoal { CLEAR, GEMS, DROP }

enum class BullesStatus { PLAYING, WON, LOST }

/**
 * Une partie : le plateau, la bulle en main et la suivante, et les règles autour.
 *
 * - **Niveau** ([level] non nul) : un but, un stock de bulles compté, parfois un plafond qui descend.
 * - **Arcade** ([level] nul) : pas de stock, une rangée neuve arrive par le haut tous les quelques
 *   tirs, on joue pour le score jusqu'à ce qu'une bulle passe la ligne du bas.
 *
 * Le jeu ne donne que des couleurs encore présentes au plateau, et la bulle en main s'échange
 * avec la suivante : une bulle n'est jamais inutile par malchance.
 */
class BullesGame private constructor(val level: BullesLevel?, seed: Long) {

    /** Ce qu'un tir a fait, pour l'écran : le trajet, les bulles parties, ce qui a bougé ensuite. */
    class Outcome(
        val shot: BullesBoard.Shot,
        val kind: Int,
        val result: BullesBoard.Result,
        val ceilingMoved: Boolean,
        val rowsAdded: Int,
    )

    val board = BullesBoard()
    private val random = Random(seed)

    val arcade get() = level == null
    var status = BullesStatus.PLAYING
        private set
    var current = 0
        private set
    var next = 0
        private set

    /** Bulles qui restent à tirer, celle en main comprise ; -1 en arcade (sans limite). */
    var stock = level?.stock ?: -1
        private set
    var score = 0
        private set
    var shots = 0
        private set

    /** Losanges tombés, sur [gems] au départ. */
    var freed = 0
        private set
    val gems: Int

    /** Bulles tombées depuis le début (pour le but « faire tomber »). */
    var fallen = 0
        private set

    /** Arcade : rangées arrivées depuis le début, et tirs avant la prochaine. */
    var rowsPushed = 0
        private set
    var untilRow = 0
        private set

    private val levelColors: Int

    init {
        if (level != null) {
            board.load(level.rows)
            levelColors = board.present().count { it }.coerceAtLeast(1)
        } else {
            levelColors = ARCADE_START_COLORS
            repeat(ARCADE_START_ROWS) { board.pushRow(randomRow(ARCADE_START_COLORS)) }
            untilRow = rowEvery()
        }
        gems = board.gems()
        current = draw()
        next = draw()
    }

    val hasNext get() = stock != 1 && status == BullesStatus.PLAYING

    /** Échange la bulle en main avec la suivante. */
    fun swap(): Boolean {
        if (!hasNext || current == next) return false
        val kind = current
        current = next
        next = kind
        return true
    }

    /** Les étoiles gagnées si le niveau se terminait après [used] tirs. */
    fun stars(used: Int = shots): Int {
        val l = level ?: return 0
        return when {
            used <= l.three -> 3
            used <= l.two -> 2
            else -> 1
        }
    }

    /** Tirs qui restent avant que le plateau descende (plafond ou rangée neuve) ; 0 s'il ne descend pas. */
    fun countdown(): Int {
        val l = level ?: return untilRow
        val every = if (l.dropEvery > 0) l.dropEvery else l.rowEvery
        return if (every > 0) every - shots % every else 0
    }

    /** Ce qui reste à faire pour le but du niveau (bulles à vider, losanges ou bulles à faire tomber). */
    fun remaining(): Int {
        val l = level ?: return 0
        return when (l.goal) {
            BullesGoal.CLEAR -> board.count()
            BullesGoal.GEMS -> gems - freed
            BullesGoal.DROP -> (l.target - fallen).coerceAtLeast(0)
        }
    }

    fun trace(angle: Float): BullesBoard.Shot? = if (status == BullesStatus.PLAYING) board.trace(angle) else null

    /** Tire la bulle en main. `null` si la partie est finie ou si le tir n'a nulle part où aller. */
    fun fire(angle: Float): Outcome? {
        if (status != BullesStatus.PLAYING) return null
        val shot = board.trace(angle) ?: return null
        val kind = current
        val result = board.place(shot.row, shot.col, kind)
        shots++
        if (stock > 0) stock--
        score += result.popped.size * POINTS_POP + result.dropped.size * POINTS_DROP
        freed += result.dropped.count { it.kind == BullesBoard.GEM }
        fallen += result.dropped.size

        var ceilingMoved = false
        var rowsAdded = 0
        if (level != null) {
            val won = when (level.goal) {
                BullesGoal.CLEAR -> board.count() == 0
                BullesGoal.GEMS -> freed >= gems
                BullesGoal.DROP -> fallen >= level.target
            }
            if (won) {
                status = BullesStatus.WON
                score += stock * POINTS_SPARE
            } else {
                if (level.dropEvery > 0 && shots % level.dropEvery == 0) {
                    board.drop++
                    ceilingMoved = true
                }
                // Un niveau à rangées ne se vide jamais : il en arrive d'autres.
                if (level.rowEvery > 0) {
                    rowsAdded = if (board.colored() == 0) REFILL_ROWS else if (shots % level.rowEvery == 0) 1 else 0
                    repeat(rowsAdded) { board.pushRow(randomRow(levelColors)) }
                }
                if (board.overflow() || stock == 0 || board.colored() == 0) status = BullesStatus.LOST
            }
        } else {
            if (board.colored() == 0) {
                score += POINTS_EMPTY
                rowsAdded = REFILL_ROWS
            } else if (--untilRow <= 0) {
                rowsAdded = 1
            }
            repeat(rowsAdded) {
                board.pushRow(randomRow(arcadeColors()))
                rowsPushed++
            }
            if (rowsAdded > 0) untilRow = rowEvery()
            if (board.overflow()) status = BullesStatus.LOST
        }

        current = next
        next = draw()
        val present = board.present()
        if (present.any { it }) {
            if (!present[current]) current = draw()
            if (!present[next]) next = draw()
        }
        return Outcome(shot, kind, result, ceilingMoved, rowsAdded)
    }

    /** Une couleur au hasard parmi celles du plateau. */
    private fun draw(): Int {
        val present = board.present()
        val count = present.count { it }
        if (count == 0) return random.nextInt(levelColors)
        var pick = random.nextInt(count)
        for (kind in present.indices) if (present[kind] && pick-- == 0) return kind
        return 0
    }

    // ── Arcade ───────────────────────────────────────────────────────────────

    /** Combien de couleurs dans les rangées qui arrivent : de plus en plus. */
    private fun arcadeColors() = when {
        rowsPushed < 8 -> ARCADE_START_COLORS
        rowsPushed < 24 -> ARCADE_START_COLORS + 1
        else -> BullesBoard.COLORS
    }

    /** Tirs entre deux rangées : de moins en moins. */
    private fun rowEvery() = (ARCADE_ROW_EVERY - rowsPushed / 10).coerceAtLeast(ARCADE_ROW_EVERY_MIN)

    /** Une rangée au hasard, où une bulle reprend souvent la couleur de sa voisine : des groupes à viser. */
    private fun randomRow(colors: Int): IntArray {
        val row = IntArray(BullesBoard.COLS)
        for (c in row.indices) {
            row[c] = if (c > 0 && random.nextFloat() < 0.4f) row[c - 1] else random.nextInt(colors)
        }
        return row
    }

    companion object {
        const val POINTS_POP = 10
        const val POINTS_DROP = 20
        /** Par bulle gardée en stock à la fin d'un niveau. */
        const val POINTS_SPARE = 50
        /** Arcade : plateau entièrement vidé. */
        const val POINTS_EMPTY = 300

        private const val ARCADE_START_ROWS = 6
        private const val ARCADE_START_COLORS = 4
        private const val ARCADE_ROW_EVERY = 7
        private const val ARCADE_ROW_EVERY_MIN = 3
        /** Plateau vidé là où des rangées arrivent : il en revient plusieurs d'un coup. */
        private const val REFILL_ROWS = 4

        fun adventure(level: BullesLevel, seed: Long = System.nanoTime()) = BullesGame(level, seed)
        fun arcade(seed: Long = System.nanoTime()) = BullesGame(null, seed)
    }
}
