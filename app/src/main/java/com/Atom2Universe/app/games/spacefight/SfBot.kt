package com.Atom2Universe.app.games.spacefight

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Un pilote automatique : il esquive, se place sous sa cible et ramasse ce qui tombe. Il sert aux
 * tests (chaque mission doit pouvoir être finie, objectif compris) et donne une mesure de la
 * difficulté : le nombre de fois où il se fait toucher.
 */
class SfBot(private val period: Float = 0f) {
    private var vx = 0f; private var vy = 0f
    private var wait = 0f

    /** [period] : temps de réaction. À zéro le robot est parfait ; à un quart de seconde, il joue comme une personne. */
    fun act(w: SfWorld, dt: Float) {
        if (!w.alive) return
        wait -= dt
        if (wait > 0f) { w.moveX += vx * dt; w.moveY += vy * dt; return }
        wait = period
        // Où aimerait-il être ? Sous l'ennemi le plus menaçant, ou sur l'objet à ramasser.
        var tx = SfWorld.W / 2f; var ty = w.h - 120f
        var best = 1e9f
        for (e in w.enemies) {
            if (e.dead || e.y < 0f || e.y > w.py - 30f) continue
            // Il vise en avance : le tir met du temps à monter jusqu'à une cible qui file de côté.
            val lead = e.x + e.vx * (w.py - e.y) / 540f
            val weight = (if (e.kind == w.mission.objective.target) -400f else if (e.kind == EKind.CARRIER || e.kind == EKind.LUMEN) -250f else 0f) + abs(lead - w.px) + (w.py - e.y) * .3f
            if (weight < best) { best = weight; tx = lead }
        }
        var want = 1e9f
        for (p in w.pickups) {
            val d = abs(p.x - w.px) + abs(p.y - w.py)
            val urgent = p.type != SfWorld.P_MEDAL
            if ((urgent && d < 420f || d < 90f) && d - (if (urgent) 300f else 0f) < want) { want = d - if (urgent) 300f else 0f; tx = p.x; ty = if (urgent) p.y.coerceIn(60f, w.h - 30f) else ty }
        }
        var choice = 0; var least = 1e9f
        for (c in 0 until DIRS.size / 2) for (speed in SPEEDS) {
            if (c == 0 && speed != SPEEDS[0]) continue
            val cvx = DIRS[c * 2] * speed; val cvy = DIRS[c * 2 + 1] * speed
            var cost = 0f
            for (t in TIMES) {
                val x = (w.px + cvx * minOf(t, .22f)).coerceIn(9f, SfWorld.W - 9f); val y = (w.py + cvy * minOf(t, .22f)).coerceIn(34f, w.h - 16f)
                cost += danger(w, x, y, t)
                if (t == TIMES.last()) cost += (abs(x - tx) + abs(y - ty) * .7f) * .012f
            }
            // Une légère préférence pour continuer tout droit : pas de tremblote.
            cost += (abs(cvx - vx) + abs(cvy - vy)) * .0004f
            if (cost < least) { least = cost; choice = c; vx = cvx; vy = cvy }
        }
        if (choice == 0) { vx = 0f; vy = 0f }
        w.moveX += vx * dt; w.moveY += vy * dt
        if (least > 900f && w.bombs > 0) w.bombAsked = true
    }

    private fun danger(w: SfWorld, x: Float, y: Float, t: Float): Float {
        var cost = 0f
        for (i in 0 until w.bn) {
            val dx = w.bx[i] + w.bvx[i] * t - x; val dy = w.by[i] + w.bvy[i] * t - y
            if (abs(dx) > 30f || abs(dy) > 30f) continue
            val d = sqrt(dx * dx + dy * dy) - SfWorld.B_RADIUS[w.bkind[i]]
            cost += if (d < 5f) 1000f else 26f / (d * d)
        }
        for (e in w.enemies) {
            if (e.dead || e.kind.ground) continue
            val dx = abs(e.x + e.vx * t - x) - e.hw; val dy = abs(e.y + e.vy * t - y) - e.hh
            if (dx < 10f && dy < 10f) cost += 1000f else if (dx < 26f && dy < 40f) cost += 3f
        }
        for (b in w.beams) if (abs(b.x - x) < b.half + 9f && y > b.y) cost += if (b.warn + b.grow < t + .15f) 1000f else 6f
        // Les barrières : la bande entre deux pylônes, quand elle est allumée ou sur le point de l'être.
        for (e in w.enemies) {
            if (e.kind != EKind.PYLON || !e.fenceLive(t + .2f)) continue
            val m = e.mate ?: continue
            val fy = e.y + e.vy * t
            if (x > e.x - 4f && x < m.x + 4f && abs(y - fy) < 9f) cost += 1000f
            else if (x > e.x && x < m.x && abs(y - fy) < 26f) cost += 4f
        }
        return cost
    }

    private companion object {
        val DIRS = floatArrayOf(0f, 0f, 1f, 0f, -1f, 0f, 0f, 1f, 0f, -1f, .7f, .7f, -.7f, .7f, .7f, -.7f, -.7f, -.7f)
        val SPEEDS = floatArrayOf(110f, 260f)
        val TIMES = floatArrayOf(.06f, .14f, .24f, .36f)
    }
}
