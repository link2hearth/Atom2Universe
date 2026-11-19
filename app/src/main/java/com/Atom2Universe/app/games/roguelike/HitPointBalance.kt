package com.Atom2Universe.app.games.roguelike

import kotlin.math.roundToInt

/**
 * HP pacing only; damage and cadence are unchanged.
 * Halved on 19/11/2026 (owner: fights twice as fast), then halved again the same day
 * (owner: "still twice too long"): 0.625 at floor 1, plateau 1 (hero) and 1.25 (enemies).
 */
internal object HitPointBalance {
    const val PLATEAU_FLOOR = 250
    const val START = 0.625
    const val PLAYER_PLATEAU = 1.0
    const val ENEMY_PLATEAU = 1.25
    private fun progress(floor: Int) = (floor - 1).coerceIn(0, PLATEAU_FLOOR - 1).toDouble() / (PLATEAU_FLOOR - 1)
    fun playerMultiplier(floor: Int) = START + (PLAYER_PLATEAU - START) * progress(floor)
    fun enemyMultiplier(floor: Int) = START + (ENEMY_PLATEAU - START) * progress(floor)
    fun playerHp(base: Int, floor: Int) = (base * playerMultiplier(floor)).roundToInt()
    fun enemyHp(base: Int, floor: Int) = (base * enemyMultiplier(floor)).roundToInt()
}
