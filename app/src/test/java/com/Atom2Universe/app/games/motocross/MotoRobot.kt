package com.Atom2Universe.app.games.motocross

import kotlin.math.abs

/**
 * Un pilote automatique qui cherche à finir une piste, pour prouver qu'elle est faisable.
 *
 * Il ne « sait » pas piloter : tous les dixièmes de seconde, il essaie chaque combinaison de
 * commandes sur une soixantaine de motos en parallèle et garde les plus avancées, en prenant
 * soin de conserver des motos lentes et des motos rapides (un obstacle se passe parfois au pas).
 */
internal class MotoRobot(private val track: MotoTrack, private val width: Int = 72) {

    class Result(val finished: Boolean, val seconds: Float, val reached: Float, val moves: IntArray)

    private val beam = Array(width) { MotoSim(track) }
    private val trial = Array(width * ACTIONS.size) { MotoSim(track) }
    private val progress = FloatArray(trial.size)
    private val alive = BooleanArray(trial.size)
    private val order = arrayOfNulls<Int>(trial.size)
    private val input = MotoSim.Input()

    /** Part du point de passage [from] (à l'arrêt) et vise x ≥ [goalX], roues au sol. */
    fun run(from: Int, goalX: Float, maxSeconds: Float): Result {
        var count = 1
        beam[0].restart()
        beam[0].spawn(track.checkpoints[from])
        val parents = ArrayList<IntArray>()
        val actions = ArrayList<IntArray>()
        var best = Float.NEGATIVE_INFINITY
        var bestAt = 0
        val steps = (maxSeconds / MACRO).toInt()
        val cellCount = HashMap<Int, Int>()
        val seen = HashSet<Long>()
        for (step in 0 until steps) {
            var finisher = -1
            for (b in 0 until count) for (a in ACTIONS.indices) {
                val k = b * ACTIONS.size + a
                val sim = trial[k]
                sim.copyFrom(beam[b])
                apply(ACTIONS[a])
                if (input.nitro && sim.nitroStock == 0) { alive[k] = false; continue }
                var n = 0
                while (n < SUBSTEPS && !sim.crashed) { sim.step(input); n++ }
                alive[k] = !sim.crashed
                progress[k] = sim.progress()
                if (alive[k] && sim.x >= goalX && (sim.rearGrounded || sim.frontGrounded) && finisher < 0) finisher = k
            }
            val total = count * ACTIONS.size
            if (finisher >= 0) {
                parents.add(intArrayOf(finisher / ACTIONS.size)); actions.add(intArrayOf(finisher % ACTIONS.size))
                return Result(true, (step + 1) * MACRO, progress[finisher], path(parents, actions))
            }
            for (k in 0 until total) order[k] = k
            java.util.Arrays.sort(order, 0, total) { p, q -> progress[q!!].compareTo(progress[p!!]) }
            cellCount.clear(); seen.clear()
            val parent = IntArray(width); val action = IntArray(width)
            var kept = 0
            for (rank in 0 until total) {
                val k = order[rank]!!
                if (!alive[k]) continue
                val sim = trial[k]
                // Diversité : pas plus de quelques motos de même allure et de même assiette.
                val speed = sim.vx[0]
                val speedCell = when { speed < -.5f -> 0; speed < 2f -> 1; speed < 5f -> 2; speed < 9f -> 3; speed < 14f -> 4; else -> 5 }
                val tiltCell = ((sim.angle + 3.5f) / .45f).toInt()
                val cell = speedCell * 100 + tiltCell * 2 + (if (sim.rearGrounded || sim.frontGrounded) 1 else 0)
                val inCell = cellCount[cell] ?: 0
                if (inCell >= CELL_CAP) continue
                val key = q(sim.x, .25f) * 1_000_003L xor q(sim.y, .25f) * 10_007L xor q(sim.vx[0], 1.2f) * 101L xor
                    q(sim.vy[0], 1.2f) * 31L xor q(sim.angle, .2f) * 7L xor q(sim.vw[0], 1.2f).toLong() xor (sim.nitroStock * 77_777L)
                if (!seen.add(key)) continue
                cellCount[cell] = inCell + 1
                parent[kept] = k / ACTIONS.size; action[kept] = k % ACTIONS.size
                kept++
                if (kept == width) break
            }
            if (kept == 0) return Result(false, step * MACRO, best, path(parents, actions))
            // Les nouvelles motos remplacent les anciennes.
            for (i in 0 until kept) order[i] = parent[i] * ACTIONS.size + action[i]
            for (i in 0 until kept) beam[i].copyFrom(trial[order[i]!!])
            count = kept
            parents.add(parent.copyOf(kept)); actions.add(action.copyOf(kept))
            val lead = progress[order[0]!!]
            if (lead > best + .05f) { best = lead; bestAt = step }
            if (step - bestAt > STUCK_STEPS) return Result(false, step * MACRO, best, path(parents, actions))
        }
        return Result(false, steps * MACRO, best, path(parents, actions))
    }

    private fun q(v: Float, grain: Float): Long = Math.round(v / grain).toLong()

    private fun apply(code: Int) {
        input.throttle = code and 1 != 0
        input.brake = code and 2 != 0
        input.lean = when { code and 4 != 0 -> -1; code and 8 != 0 -> 1; else -> 0 }
        input.nitro = code and 16 != 0
    }

    /** Remonte de la meilleure moto finale jusqu'au départ. */
    private fun path(parents: List<IntArray>, actions: List<IntArray>): IntArray {
        val out = IntArray(parents.size)
        var index = 0
        for (step in parents.indices.reversed()) {
            out[step] = ACTIONS[actions[step][index]]
            index = parents[step][index]
        }
        return out
    }

    /** Rejoue une suite de commandes et rend la moto obtenue. */
    fun replay(from: Int, moves: IntArray, onStep: ((MotoSim) -> Unit)? = null): MotoSim {
        val sim = beam[0]
        sim.restart(); sim.spawn(track.checkpoints[from])
        for (move in moves) {
            apply(move)
            var n = 0
            while (n < SUBSTEPS && !sim.crashed) { sim.step(input); n++; if (n % 8 == 0) onStep?.invoke(sim) }
        }
        return sim
    }

    companion object {
        const val MACRO = .1f
        private const val SUBSTEPS = 48
        private const val CELL_CAP = 5
        private const val STUCK_STEPS = 80
        /** Bits : 1 gaz, 2 frein, 4 arrière, 8 avant, 16 nitro. */
        val ACTIONS = intArrayOf(1, 1 or 4, 1 or 8, 0, 4, 8, 2, 2 or 4, 2 or 8, 1 or 16)

        fun describe(move: Int): String = buildString {
            append(if (move and 1 != 0) 'G' else if (move and 2 != 0) 'F' else '-')
            append(if (move and 4 != 0) '<' else if (move and 8 != 0) '>' else '.')
            if (move and 16 != 0) append('N')
        }
    }
}
