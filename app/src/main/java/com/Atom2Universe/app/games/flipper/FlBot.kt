package com.Atom2Universe.app.games.flipper

import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan
import kotlin.random.Random

/**
 * Un joueur automatique : il lève un batteur quand la bille arrive dessus. Il fait tourner la salle
 * derrière les menus et sert aux mesures. [skill] : 0 distrait (rate des billes), 1 ordinaire, 2 appliqué.
 */
class FlBot(private val skill: Int, seed: Int) {
    private val rnd = Random(seed)
    private val hold = FloatArray(2)
    private val rest = FloatArray(2)
    /** L'endroit du batteur où le robot attend la bille qui roule, tiré au sort à chaque coup. */
    private val want = FloatArray(2) { 20f }

    fun act(w: FlWorld, dt: Float) {
        val slope = tan(Fl.FLIP_REST)
        for (i in 0..1) {
            if (hold[i] > 0f) { hold[i] -= dt; if (hold[i] <= 0f) { w.release(i); rest[i] = .14f }; continue }
            if (rest[i] > 0f) { rest[i] -= dt; continue }
            val dir = if (i == 0) 1f else -1f
            for (k in w.balls.indices) {
                val b = w.balls[k]
                val along = (b.x - w.pivX(i)) * dir
                if (along < min(want[i], w.len[i] - 12f) || along > w.len[i] + 6f) continue
                val gap = w.pivY(i) + slope * along - (b.y + Fl.R + 5f)
                val lead = if (skill == 0) 0f else max(0f, b.vy) * .03f
                if (gap > 5f + lead || gap < -14f) continue
                if (skill == 0 && rnd.nextFloat() < .4f) { rest[i] = .3f; break }
                if (skill == 1 && rnd.nextFloat() < .08f) { rest[i] = .25f; break }
                w.press(i)
                hold[i] = .18f
                want[i] = 10f + rnd.nextFloat() * 46f
                break
            }
        }
    }
}
