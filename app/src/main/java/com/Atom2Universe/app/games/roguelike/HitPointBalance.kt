package com.Atom2Universe.app.games.roguelike

import kotlin.math.roundToInt

/**
 * HP pacing only; damage and cadence are unchanged.
 * Halved on 19/11/2026 (owner: fights twice as fast): 1.25 at floor 1, plateau 2 (hero) and 2.5 (enemies).
 */
internal object HitPointBalance {
    const val PLATEAU_FLOOR = 250
    private fun progress(floor: Int) = (floor - 1).coerceIn(0, PLATEAU_FLOOR - 1).toDouble() / (PLATEAU_FLOOR - 1)
    fun playerMultiplier(floor: Int) = 1.25 + 0.75 * progress(floor)
    fun enemyMultiplier(floor: Int) = 1.25 + 1.25 * progress(floor)
    fun playerHp(base: Int, floor: Int) = (base * playerMultiplier(floor)).roundToInt()
    fun enemyHp(base: Int, floor: Int) = (base * enemyMultiplier(floor)).roundToInt()
}
