package com.Atom2Universe.app.games.bulles

/**
 * Un joueur automatique, pour vérifier qu'un niveau se gagne et régler stock et étoiles.
 *
 * Il essaie tous les angles, avec la bulle en main et avec la suivante, et garde le tir qui
 * rapporte le plus tout de suite (losanges, bulles qui tombent, bulles éclatées) ; sinon il range
 * sa bulle contre sa couleur, le plus haut possible. Il vise parfaitement mais ne prévoit rien :
 * un humain vise moins bien et prévoit mieux. Ne pas régler un stock sur son taux de réussite.
 */
object BullesRobot {

    class Move(val angle: Float, val swap: Boolean)

    private const val ANGLES = 121

    fun best(game: BullesGame): Move {
        val board = game.board
        val goal = game.level?.goal
        var best = Move(0f, false)
        var bestValue = Float.NEGATIVE_INFINITY
        val tried = HashSet<Int>()
        for (swap in booleanArrayOf(false, true)) {
            if (swap && (!game.hasNext || game.next == game.current)) continue
            val kind = if (swap) game.next else game.current
            tried.clear()
            for (i in 0 until ANGLES) {
                val angle = -BullesBoard.MAX_ANGLE + 2f * BullesBoard.MAX_ANGLE * i / (ANGLES - 1)
                val shot = board.trace(angle) ?: continue
                // Plusieurs angles mènent à la même case : un seul essai par case.
                if (!tried.add(shot.row * BullesBoard.COLS + shot.col)) continue
                val after = board.copy()
                val result = after.place(shot.row, shot.col, kind)
                var value = 0f
                if (result.popped.isNotEmpty()) {
                    val gems = result.dropped.count { it.kind == BullesBoard.GEM }
                    value += gems * 500f
                    value += result.dropped.size * (if (goal == BullesGoal.DROP) 60f else 25f)
                    value += result.popped.size * 10f
                } else {
                    var same = 0
                    board.neighbours(shot.row, shot.col) { r, c -> if (board[r, c] == kind) same++ }
                    value += same * 6f - (shot.row + board.drop) * 1.5f
                }
                if (after.overflow()) value -= 10_000f
                // À valeur égale, un tir sans échange.
                if (swap) value -= 0.1f
                if (value > bestValue) { bestValue = value; best = Move(angle, swap) }
            }
        }
        return best
    }

    /** Joue la partie jusqu'au bout (ou [maxShots] tirs). */
    fun play(game: BullesGame, maxShots: Int = 2000) {
        while (game.status == BullesStatus.PLAYING && game.shots < maxShots) {
            val move = best(game)
            if (move.swap) game.swap()
            game.fire(move.angle) ?: break
        }
    }
}
