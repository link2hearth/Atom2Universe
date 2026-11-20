package com.Atom2Universe.app.games.spacefight

import kotlin.math.abs

/** Ce qu'une mission demande, au-delà de survivre. */
enum class SfObjective(val goal: SfText) {
    /** Abattre le vaisseau de tête. */
    BOSS(SfText.GOAL_BOSS),
    /** Détruire assez de cargos avant qu'ils ne passent. */
    CONVOY(SfText.GOAL_CONVOY),
    /** Détruire assez de réacteurs au sol. */
    RAID(SfText.GOAL_RAID),
    /** Empêcher la formation d'atteindre la ligne de défense. */
    DEFEND(SfText.GOAL_DEFEND),
    /** Récupérer assez de capsules de sauvetage. */
    RESCUE(SfText.GOAL_RESCUE),
    /** Tout finir avant la fin du compte à rebours. */
    TIMED(SfText.GOAL_TIMED),
    /** Abattre assez d'escadrilles jusqu'au dernier appareil. */
    SQUADS(SfText.GOAL_SQUADS),
    /** Abattre assez de lumens dorés avant qu'ils ne repartent. */
    GOLD(SfText.GOAL_GOLD),
    /** Tenir jusqu'au bout du temps en marquant le plus de points (Caravane). */
    CARAVAN(SfText.GOAL_CARAVAN);

    /** La ligne d'objectif affichée en haut de l'écran pendant la mission. */
    fun hud(w: SfWorld): String? = when (this) {
        BOSS -> null
        CONVOY -> w.out.text(SfText.HUD_CONVOY, w.objectiveDone, w.mission.quota)
        RAID -> w.out.text(SfText.HUD_RAID, w.objectiveDone, w.mission.quota)
        RESCUE -> w.out.text(SfText.HUD_RESCUE, w.objectiveDone, w.mission.quota)
        DEFEND -> if (w.formation.running) w.out.text(SfText.HUD_DEFEND, w.formation.alive) else null
        SQUADS -> w.out.text(SfText.HUD_SQUADS, w.objectiveDone, w.mission.quota)
        GOLD -> w.out.text(SfText.HUD_GOLD, w.objectiveDone, w.mission.quota)
        TIMED, CARAVAN -> { val left = (w.mission.total - w.time).toInt().coerceAtLeast(0); w.out.text(SfText.HUD_TIME, left / 60, left % 60) }
    }

    val counted: Boolean get() = this == CONVOY || this == RAID || this == RESCUE || this == SQUADS || this == GOLD

    /** L'espèce d'ennemi que l'objectif demande de détruire, s'il y en a une. */
    val target: EKind? get() = when (this) { CONVOY -> EKind.FREIGHTER; RAID -> EKind.REACTOR; GOLD -> EKind.LUMEN; else -> null }
}

/**
 * Une mission : son décor, son objectif ([quota] à atteindre sur [total] occasions, ou [total]
 * secondes pour une mission chronométrée) et le déroulé écrit dans [build].
 */
class SfMission(val index: Int, val title: SfText, val brief: SfText, val scene: SfScene, val objective: SfObjective,
                val quota: Int, val total: Int, val track: Int, val arsenal: IntArray, val build: SfScript.Builder.() -> Unit) {
    /** Part des ennemis qu'un excellent pilote parvient à détruire ici : la référence du rang. */
    val par: Float get() = PAR[index]
    /** La chaîne qu'un excellent pilote parvient à tenir ici. */
    val parChain: Int get() = PAR_CHAIN[index]

    // Mesurées au robot (SpaceFightTest) : le meilleur de ses vols, arrondi un peu au-dessus.
    // Les deux dernières sont celles du Boss Rush et de la Caravane.
    private companion object {
        val PAR = floatArrayOf(.9f, .7f, .85f, .75f, .95f, .85f, .7f, .7f, .55f, .4f, .5f, .4f, .6f, .6f)
        val PAR_CHAIN = intArrayOf(20, 40, 8, 16, 60, 12, 10, 16, 20, 26, 18, 14, 10, 30)
    }
}

/** Le déroulé d'une mission : une suite d'étapes (attendre, faire entrer une vague, boss…). */
class SfScript(private val w: SfWorld, private val m: SfMission) {
    private sealed class Step
    private class Wait(val t: Float) : Step()
    private class Do(val f: () -> Unit) : Step()
    private class Clear(val max: Float) : Step()
    private class Boss(val def: SfBossDef, val mid: Boolean) : Step()
    private class Swarm(val max: Float) : Step()

    private val steps = ArrayList<Step>()
    private var idx = 0
    private var timer = 0f
    private var bossState = 0
    private var bossEnemy: SfEnemy? = null
    /** Vrai pendant le duel final : l'hôte change de musique. */
    var bossFight = false; private set
    val progress: Float get() = idx.toFloat() / steps.size.coerceAtLeast(1)

    init { Builder().apply(m.build) }

    private fun next() { idx++; timer = 0f; bossState = 0 }

    fun objectiveChanged() {
        if (!m.objective.counted) return
        if (w.objectiveLost > m.total - m.quota) w.fail(SfText.FAIL_OBJECTIVE)
        else if (w.objectiveDone == m.quota) w.say(w.out.text(SfText.OBJECTIVE_DONE), false, 2f)
    }

    fun update(dt: Float) {
        if (m.objective == SfObjective.TIMED && w.time > m.total) { w.fail(SfText.FAIL_TIME); return }
        if (m.objective == SfObjective.CARAVAN && w.time >= m.total) { w.win(); return }
        if (idx >= steps.size) {
            if (!m.objective.counted || w.objectiveDone >= m.quota) w.win() else w.fail(SfText.FAIL_OBJECTIVE)
            return
        }
        when (val s = steps[idx]) {
            is Wait -> { timer += dt; if (timer >= s.t) next() }
            is Do -> { s.f(); next() }
            is Clear -> { timer += dt; if (timer >= s.max || (timer > .6f && w.enemies.none { !it.dead && it.kind.counts && !it.kind.ground })) next() }
            is Swarm -> { timer += dt; if (timer >= s.max || (timer > 1f && !w.formation.running)) next() }
            is Boss -> when (bossState) {
                0 -> { if (!s.mid) { w.say(w.out.text(SfText.WARNING), true, 2.6f); bossFight = true }; bossState = 1 }
                1 -> { timer += dt; if (timer >= if (s.mid) .1f else 2.7f) {
                    bossEnemy = w.spawn(s.def.kind, SfWorld.W / 2f, -60f).apply { move = SfEnemy.MV_BOSS; brain = SfBrain(s.def) }
                    w.boss = bossEnemy; bossState = 2 } }
                2 -> if (bossEnemy?.dead != false) { bossState = 3; timer = 0f }
                else -> { timer += dt; if (timer >= if (s.mid) 1.2f else 3.6f) next() }
            }
        }
    }

    /** Le vocabulaire des déroulés de mission. */
    inner class Builder {
        private val W = SfWorld.W.toFloat()
        /** Le hasard de la partie : la Caravane tire ses vagues au sort. */
        val rnd get() = w.rnd
        private var nextGem = 0

        /**
         * La gemme que portera une escadrille : [gem] si elle est donnée, sinon, pour les files d'au
         * moins six appareils, la suivante de l'arsenal de la mission ; -1 pour aucune.
         */
        private fun gemFor(n: Int, gem: Int): Int = when {
            gem != AUTO -> gem
            n < 6 || m.arsenal.isEmpty() -> -1
            else -> m.arsenal[nextGem++ % m.arsenal.size]
        }
        fun wait(t: Float) { steps.add(Wait(t)) }
        fun now(f: () -> Unit) { steps.add(Do(f)) }
        /** Attend que le ciel soit vide (ou [max] secondes). */
        fun clear(max: Float = 8f) { steps.add(Clear(max)) }
        fun swarmDone(max: Float) { steps.add(Swarm(max)) }
        fun boss(def: SfBossDef) { steps.add(Boss(def, false)) }
        fun mid(def: SfBossDef) { steps.add(Boss(def, true)) }
        fun say(t: SfText) = now { w.say(w.out.text(t)) }

        /** Une escadrille en file sur une trajectoire ; un sur [shoot] tire, le dernier porte [drop]. */
        fun squad(kind: EKind, n: Int, path: Int, mirror: Boolean = false, dur: Float = 5.6f, gap: Float = .3f, shoot: Int = 2, drop: Int = 0, gem: Int = AUTO) = now {
            val g = w.group(n, gemFor(n, gem))
            for (i in 0 until n) w.after(i * gap) {
                w.spawn(kind, -60f, -60f).apply { move = SfEnemy.MV_PATH; a = path.toFloat(); b = dur; c = if (mirror) 1f else 0f; shooter = shoot > 0 && i % shoot == 0; if (i == n - 1) this.drop = drop; w.join(this, g) }
            }
        }

        /** Une rangée en V qui descend tout droit. */
        fun line(kind: EKind, n: Int, vy: Float = 62f, x0: Float = 60f, x1: Float = 300f, shoot: Int = 2, gem: Int = NONE) = now {
            val g = w.group(n, gemFor(n, gem))
            for (i in 0 until n) w.spawn(kind, if (n == 1) (x0 + x1) / 2 else x0 + (x1 - x0) * i / (n - 1), -20f - abs(i - (n - 1) / 2f) * 12f).apply { move = SfEnemy.MV_LINE; this.vy = vy; shooter = shoot > 0 && i % shoot == 0; w.join(this, g) }
        }

        /** Une file qui descend en serpentant. */
        fun sine(kind: EKind, n: Int, x: Float, amp: Float = 52f, gap: Float = .36f, vy: Float = 72f, shoot: Int = 3, gem: Int = AUTO) = now {
            val g = w.group(n, gemFor(n, gem))
            for (i in 0 until n) w.after(i * gap) { w.spawn(kind, x, -20f).apply { move = SfEnemy.MV_SINE; a = x; b = amp; c = 2.4f; this.vy = vy; shooter = shoot > 0 && i % shoot == 0; w.join(this, g) } }
        }

        /** Un serpent de [n] anneaux derrière sa tête ; il porte toujours une gemme. */
        fun serpent(path: Int, n: Int = 10, mirror: Boolean = false, dur: Float = 7f, gem: Int = AUTO) = now { w.serpent(path, n, mirror, dur, gemFor(6, gem)) }

        /** Un porte-bouclier qui vient se poster. */
        fun shielder(x: Float, y: Float, hold: Float = 7f, drop: Int = 0) = hover(EKind.SHIELDER, x, y, hold, drop)

        /** Deux pylônes et leur barrière, entre [x0] et [x1]. */
        fun fence(x0: Float, x1: Float, vy: Float = 26f) = now { w.fence(x0, x1, vy) }

        /** Un semeur qui traverse le haut de l'écran. */
        fun sower(fromLeft: Boolean = true, y: Float = 64f) = now {
            w.spawn(EKind.SOWER, if (fromLeft) -26f else W + 26f, y).apply { move = SfEnemy.MV_SIDE; vx = if (fromLeft) 48f else -48f; a = y }
        }

        /** Un lumen doré qui reste [stay] secondes à portée avant de repartir. */
        fun lumen(x: Float, y: Float = 150f, stay: Float = 8f) = now { w.spawn(EKind.LUMEN, x, -30f).apply { move = SfEnemy.MV_LUMEN; a = x; b = y; c = stay } }

        /** Un ennemi qui vient se poster, tire [hold] secondes, puis repart. */
        fun hover(kind: EKind, x: Float, y: Float, hold: Float = 6f, drop: Int = 0) = now {
            w.spawn(kind, x, -34f).apply { move = SfEnemy.MV_HOVER; a = x; b = y; c = hold; this.drop = drop }
        }

        fun divers(n: Int, gap: Float = .5f) = now {
            for (i in 0 until n) w.after(i * gap) { w.spawn(EKind.DIVER, 40f + w.rnd.nextFloat() * (W - 80f), -24f).apply { move = SfEnemy.MV_DIVE; a = 70f + w.rnd.nextFloat() * 60f } }
        }

        /** Le transporteur qui traverse l'écran : l'abattre libère une capsule d'arme (ou [drop]). */
        fun carrier(fromLeft: Boolean = true, y: Float = 74f, drop: Int = SfWorld.P_POW) = now {
            w.spawn(EKind.CARRIER, if (fromLeft) -26f else W + 26f, y).apply { move = SfEnemy.MV_SIDE; vx = if (fromLeft) 46f else -46f; a = y; this.drop = drop }
        }

        fun ground(kind: EKind, x: Float) = now { w.spawn(kind, x, -24f).apply { move = SfEnemy.MV_GROUND } }

        fun mines(n: Int) = now { for (i in 0 until n) w.spawn(EKind.MINE, 30f + w.rnd.nextFloat() * (W - 60f), -20f - i * 34f).apply { move = SfEnemy.MV_SEEK } }

        fun rocks(n: Int, over: Float) = now {
            for (i in 0 until n) w.after(over * i / n) {
                w.spawn(if (w.rnd.nextInt(3) == 0) EKind.ROCK_M else EKind.ROCK_L, 20f + w.rnd.nextFloat() * (W - 40f), -30f).apply { vx = (w.rnd.nextFloat() - .5f) * 44f; vy = 46f + w.rnd.nextFloat() * 46f }
            }
        }

        fun freighter(x: Float) = now { w.spawn(EKind.FREIGHTER, x, -70f).apply { move = SfEnemy.MV_LINE; vy = 23f } }
        fun invaders(rows: Int, cols: Int) = now { w.formation.start(rows, cols) }
        fun pod(x: Float) = now { w.drop(SfWorld.P_POD, x, -10f).apply { vx = 0f; vy = 24f } }
        fun give(type: Int, x: Float = W / 2) = now { w.drop(type, x, -10f).apply { vx = 0f; vy = 30f } }
    }

    companion object {
        /** La gemme d'une escadrille : choisie d'après l'arsenal de la mission, ou aucune. */
        const val AUTO = -2; const val NONE = -1
    }
}

/** La campagne : douze missions, chacune avec son idée ; puis les deux défis. */
object SfMissions {
    private const val POW = SfWorld.P_POW; private const val BOMB = SfWorld.P_BOMB; private const val OPTION = SfWorld.P_OPTION; private const val LIFE = SfWorld.P_LIFE
    private val GRUNT = EKind.GRUNT; private val SWOOP = EKind.SWOOP; private val GUNNER = EKind.GUNNER
    private val SPINNER = EKind.SPINNER; private val TANK = EKind.TANK; private val TURRET = EKind.TURRET
    private val REACTOR = EKind.REACTOR; private val SNIPER = EKind.SNIPER
    private const val VULCAN = SfWorld.W_VULCAN; private const val LASER = SfWorld.W_LASER; private const val HOMING = SfWorld.W_HOMING
    private const val WAVE = SfWorld.W_WAVE; private const val SPARK = SfWorld.W_SPARK; private const val PRISM = SfWorld.W_PRISM
    private const val NOVA = SfWorld.W_NOVA; private const val BLADE = SfWorld.W_BLADE
    private val EVERY = intArrayOf(WAVE, SPARK, PRISM, NOVA, BLADE, LASER, HOMING, VULCAN)

    val ALL: List<SfMission> = listOf(
        // 1 — Premier contact : les bases, un boss simple.
        SfMission(0, SfText.MISSION_1, SfText.BRIEF_1, SfScene.ORBIT, SfObjective.BOSS, 0, 0, 1, intArrayOf(WAVE, VULCAN, LASER)) {
            wait(1.2f); carrier(true)
            wait(1.5f); squad(GRUNT, 6, SfPaths.LOOP, shoot = 0); wait(4f)
            squad(GRUNT, 6, SfPaths.LOOP, mirror = true, shoot = 3); wait(4.5f)
            sine(SWOOP, 5, 110f); wait(2.5f); sine(SWOOP, 5, 250f); wait(4.5f)
            hover(GUNNER, 110f, 110f, 5f); hover(GUNNER, 250f, 110f, 5f); wait(2.5f)
            squad(GRUNT, 5, SfPaths.UTURN); wait(5f)
            divers(3); wait(2f); carrier(false); wait(3f)
            squad(GRUNT, 6, SfPaths.CROSS); squad(GRUNT, 6, SfPaths.CROSS, mirror = true); wait(5.5f)
            hover(SPINNER, 180f, 130f, 6f); wait(2f); divers(4); wait(5f)
            squad(SWOOP, 8, SfPaths.ZIGZAG, dur = 7f); wait(4f)
            hover(GUNNER, 80f, 120f, 5f); hover(GUNNER, 180f, 90f, 5f, drop = BOMB); hover(GUNNER, 280f, 120f, 5f); wait(3f)
            line(GRUNT, 7); wait(4f)
            hover(TANK, 180f, 110f, 8f, drop = POW); wait(3f)
            squad(GRUNT, 6, SfPaths.HOOK, dur = 6.5f); wait(4f); squad(GRUNT, 6, SfPaths.HOOK, mirror = true, dur = 6.5f); wait(5f)
            sine(SWOOP, 6, 180f, amp = 90f); divers(3); wait(5f)
            clear(6f); boss(SfBosses.B1)
        },
        // 2 — La ceinture : des rochers partout, qui se brisent en plus petits.
        SfMission(1, SfText.MISSION_2, SfText.BRIEF_2, SfScene.BELT, SfObjective.BOSS, 0, 0, 2, intArrayOf(NOVA, HOMING, WAVE)) {
            wait(1.2f); carrier(false); rocks(7, 10f)
            wait(4f); squad(GRUNT, 5, SfPaths.ARC, dur = 4.5f); wait(4f)
            squad(GRUNT, 5, SfPaths.ARC, mirror = true, dur = 4.5f); wait(3f)
            rocks(10, 12f); sine(SWOOP, 6, 180f, amp = 90f); wait(5f)
            hover(GUNNER, 90f, 100f, 6f); hover(GUNNER, 270f, 100f, 6f); wait(5f)
            divers(4); rocks(8, 9f); wait(4f); carrier(true, drop = OPTION); wait(3f)
            hover(SPINNER, 110f, 140f, 7f); hover(SPINNER, 250f, 140f, 7f); wait(4f)
            squad(GRUNT, 8, SfPaths.HOOK, dur = 6.5f); wait(4f)
            rocks(14, 13f); hover(TANK, 180f, 110f, 9f, drop = POW); wait(6f)
            squad(SWOOP, 6, SfPaths.CROSS); squad(SWOOP, 6, SfPaths.CROSS, mirror = true); wait(6f)
            divers(5, .4f); lumen(180f, 130f); wait(4f)
            hover(SPINNER, 180f, 120f, 7f); squad(GRUNT, 6, SfPaths.LOOP); wait(4f)
            squad(GRUNT, 6, SfPaths.LOOP, mirror = true); rocks(8, 8f); wait(5f)
            hover(GUNNER, 80f, 110f, 5f); hover(GUNNER, 180f, 90f, 5f); hover(GUNNER, 280f, 110f, 5f); wait(6f)
            clear(7f); boss(SfBosses.B2)
        },
        // 3 — Le convoi : des cargos lents et solides, qu'il faut abattre avant qu'ils passent.
        SfMission(2, SfText.MISSION_3, SfText.BRIEF_3, SfScene.CONVOY, SfObjective.CONVOY, 6, 9, 1, intArrayOf(SPARK, LASER)) {
            wait(1.2f); carrier(true); wait(2f)
            freighter(110f); squad(GRUNT, 5, SfPaths.UTURN, mirror = true); wait(7f)
            freighter(250f); sine(SWOOP, 6, 100f); wait(7f)
            hover(GUNNER, 180f, 100f, 5f); freighter(70f); freighter(290f); wait(4f); divers(3); wait(6f)
            carrier(false); squad(GRUNT, 6, SfPaths.CROSS); wait(5f)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            freighter(180f); hover(SPINNER, 80f, 120f, 7f); hover(SPINNER, 280f, 120f, 7f); wait(8f)
            freighter(90f); freighter(270f); squad(SWOOP, 6, SfPaths.ZIGZAG, dur = 7f); wait(6f)
            carrier(true, drop = BOMB); hover(TANK, 180f, 100f, 9f); wait(7f)
            freighter(130f); freighter(230f); divers(4); wait(9f)
            clear(14f); boss(SfBosses.B3)
        },
        // 4 — Le raid : survol d'une planète, les cibles sont au sol.
        SfMission(3, SfText.MISSION_4, SfText.BRIEF_4, SfScene.SURFACE, SfObjective.RAID, 5, 7, 3, intArrayOf(PRISM, HOMING)) {
            wait(1.2f); carrier(false); ground(TURRET, 90f); wait(1.6f); ground(TURRET, 270f); wait(2f)
            squad(SWOOP, 6, SfPaths.LOOP); wait(3f); ground(REACTOR, 180f); wait(2.5f)
            ground(TURRET, 60f); ground(TURRET, 300f); sine(GRUNT, 6, 180f, amp = 80f); wait(5f)
            ground(REACTOR, 100f); hover(GUNNER, 250f, 110f, 5f); wait(3f); ground(TURRET, 220f); wait(3f)
            squad(GRUNT, 6, SfPaths.CROSS, mirror = true); ground(REACTOR, 260f); wait(3f); carrier(true); ground(TURRET, 140f); wait(3f)
            hover(SNIPER, 100f, 60f, 7f); hover(SNIPER, 260f, 60f, 7f); wait(3f); ground(TURRET, 40f); ground(TURRET, 320f); wait(3f)
            ground(REACTOR, 180f); divers(4); wait(4f)
            ground(TURRET, 110f); ground(TURRET, 250f); hover(TANK, 180f, 110f, 8f, drop = BOMB); wait(4f); ground(REACTOR, 70f); wait(4f)
            squad(SWOOP, 8, SfPaths.ZIGZAG, dur = 7f); ground(REACTOR, 290f); wait(3f); ground(TURRET, 180f); wait(3f)
            ground(REACTOR, 150f); hover(GUNNER, 80f, 100f, 5f); hover(GUNNER, 280f, 100f, 5f); wait(6f)
            squad(GRUNT, 6, SfPaths.HOOK, dur = 6.5f); ground(TURRET, 100f); ground(TURRET, 260f); wait(4f)
            hover(SPINNER, 180f, 120f, 6f); ground(TURRET, 180f); wait(5f); sine(SWOOP, 6, 180f, amp = 90f); wait(6f)
            clear(8f); boss(SfBosses.B4)
        },
        // 5 — L'essaim : un bloc d'envahisseurs qui descend, il ne doit pas atteindre la ligne.
        SfMission(4, SfText.MISSION_5, SfText.BRIEF_5, SfScene.SWARM, SfObjective.DEFEND, 0, 0, 2, intArrayOf(BLADE, WAVE)) {
            wait(1.2f); carrier(true); wait(2f)
            invaders(5, 9); wait(8f); divers(2); wait(8f); carrier(false, y = 60f, drop = OPTION); wait(6f); divers(3)
            swarmDone(40f); wait(1.5f); carrier(true, drop = BOMB)
            squad(GRUNT, 6, SfPaths.ARC, dur = 4.5f); squad(GRUNT, 6, SfPaths.ARC, mirror = true, dur = 4.5f); wait(5f)
            serpent(SfPaths.SWIRL, 10); wait(6f)
            invaders(6, 10); wait(10f); hover(SNIPER, 180f, 30f, 6f); wait(8f); divers(3); wait(6f); carrier(false)
            swarmDone(50f); wait(1f)
            clear(6f); boss(SfBosses.B5)
        },
        // 6 — Le sauvetage : des capsules dérivent dans un champ de mines.
        SfMission(5, SfText.MISSION_6, SfText.BRIEF_6, SfScene.WRECKS, SfObjective.RESCUE, 5, 8, 3, intArrayOf(NOVA, SPARK)) {
            wait(1.2f); carrier(false); mines(4); wait(3f)
            pod(120f); squad(GRUNT, 5, SfPaths.UTURN); wait(5f)
            pod(260f); mines(5); hover(SNIPER, 180f, 50f, 7f); wait(6f)
            pod(60f); squad(SWOOP, 6, SfPaths.CROSS, mirror = true); wait(3f); hover(GUNNER, 250f, 100f, 5f); wait(4f)
            carrier(true, drop = OPTION); pod(300f); mines(6); wait(4f); divers(3); wait(4f)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            pod(180f); hover(SPINNER, 90f, 130f, 7f); hover(SPINNER, 270f, 130f, 7f); wait(6f)
            pod(90f); mines(6); hover(SNIPER, 80f, 50f, 7f); hover(SNIPER, 280f, 50f, 7f); shielder(180f, 110f); wait(6f)
            carrier(false, drop = BOMB); pod(240f); squad(GRUNT, 8, SfPaths.HOOK, dur = 6.5f); wait(5f)
            pod(160f); hover(TANK, 180f, 100f, 9f); mines(4); wait(16f)
            clear(6f); boss(SfBosses.B6)
        },
        // 7 — Le cuirassé : survol de la coque, tout doit sauter avant la fin du compte à rebours.
        SfMission(6, SfText.MISSION_7, SfText.BRIEF_7, SfScene.HULL, SfObjective.TIMED, 0, 270, 3, intArrayOf(PRISM, LASER, BLADE)) {
            wait(1.2f); carrier(true); ground(TURRET, 60f); ground(TURRET, 300f); wait(2f)
            ground(TURRET, 140f); ground(TURRET, 220f); squad(GRUNT, 6, SfPaths.LOOP); wait(4f)
            hover(SNIPER, 90f, 50f, 6f); hover(SNIPER, 270f, 50f, 6f); ground(TURRET, 180f); wait(4f)
            hover(TANK, 110f, 110f, 8f); ground(TURRET, 40f); ground(TURRET, 320f); wait(3f); squad(SWOOP, 6, SfPaths.CROSS, mirror = true); wait(4f)
            carrier(false, drop = OPTION); ground(TURRET, 100f); ground(TURRET, 260f); divers(4); wait(5f)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            ground(TURRET, 70f); ground(TURRET, 180f); ground(TURRET, 290f); hover(SPINNER, 180f, 130f, 7f); wait(4f)
            hover(TANK, 250f, 110f, 8f, drop = BOMB); squad(GRUNT, 8, SfPaths.ZIGZAG, dur = 7f); wait(4f)
            fence(40f, 320f); ground(TURRET, 120f); ground(TURRET, 240f); hover(SNIPER, 180f, 40f, 6f); wait(4f); carrier(true); divers(5, .4f); wait(6f)
            clear(6f); boss(SfBosses.B7)
        },
        // 8 — Le cœur : tout ce qu'on a appris, puis le dernier boss de la flotte.
        SfMission(7, SfText.MISSION_8, SfText.BRIEF_8, SfScene.CORE, SfObjective.BOSS, 0, 0, 3, EVERY) {
            wait(1.2f); carrier(true); carrier(false, y = 100f, drop = OPTION); wait(3f)
            squad(GRUNT, 8, SfPaths.LOOP); squad(GRUNT, 8, SfPaths.LOOP, mirror = true); wait(5f)
            hover(TANK, 100f, 110f, 8f); hover(TANK, 260f, 110f, 8f); wait(3f); divers(4); wait(5f)
            hover(SPINNER, 70f, 140f, 7f); hover(SPINNER, 180f, 100f, 7f); hover(SPINNER, 290f, 140f, 7f); wait(4f)
            squad(SWOOP, 8, SfPaths.ZIGZAG, dur = 7f); mines(5); wait(5f); carrier(true, drop = BOMB)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            hover(SNIPER, 60f, 50f, 7f); hover(SNIPER, 180f, 40f, 7f); hover(SNIPER, 300f, 50f, 7f); squad(GRUNT, 6, SfPaths.HOOK, dur = 6.5f); wait(6f)
            line(GRUNT, 9, vy = 70f, x0 = 30f, x1 = 330f); hover(GUNNER, 110f, 100f, 6f); hover(GUNNER, 250f, 100f, 6f); wait(5f)
            carrier(false, drop = LIFE); divers(6, .35f); hover(TANK, 180f, 100f, 9f, drop = POW); lumen(180f, 150f); wait(8f)
            hover(SPINNER, 110f, 120f, 6f); hover(SPINNER, 250f, 120f, 6f); squad(SWOOP, 8, SfPaths.CROSS); squad(SWOOP, 8, SfPaths.CROSS, mirror = true); wait(6f)
            serpent(SfPaths.SNAKE, 12); shielder(90f, 100f); shielder(270f, 100f); wait(6f)
            mines(6); hover(GUNNER, 180f, 90f, 6f); wait(5f)
            clear(8f); boss(SfBosses.B8)
        },
        // 9 — La tempête ionique : les serpents, les porte-boucliers et les premières barrières.
        SfMission(8, SfText.MISSION_9, SfText.BRIEF_9, SfScene.STORM, SfObjective.BOSS, 0, 0, 7, intArrayOf(SPARK, WAVE, PRISM)) {
            wait(1.2f); carrier(true)
            wait(1.5f); serpent(SfPaths.SNAKE, 10); wait(6f)
            squad(SWOOP, 6, SfPaths.SWIRL, dur = 6.5f); wait(3f); shielder(180f, 110f); wait(5f)
            fence(40f, 320f); wait(3f); divers(3); wait(5f)
            serpent(SfPaths.SWIRL, 12, mirror = true); sine(GRUNT, 6, 90f); wait(6f)
            carrier(false, drop = BOMB); shielder(90f, 100f); shielder(270f, 100f); wait(6f)
            sower(true); wait(2f); squad(GRUNT, 8, SfPaths.LOOP, mirror = true); wait(5f)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            fence(60f, 300f); hover(SNIPER, 180f, 50f, 6f); wait(5f)
            serpent(SfPaths.SNAKE, 14, mirror = true); wait(4f); lumen(180f); wait(5f)
            hover(SPINNER, 110f, 120f, 6f); hover(SPINNER, 250f, 120f, 6f); sower(false); wait(6f)
            squad(SWOOP, 8, SfPaths.ZIGZAG, dur = 7f); shielder(180f, 90f, drop = POW); wait(6f)
            clear(7f); boss(SfBosses.B9)
        },
        // 10 — La ruche : des escadrilles partout ; il faut en abattre assez jusqu'au dernier appareil.
        SfMission(9, SfText.MISSION_10, SfText.BRIEF_10, SfScene.NEST, SfObjective.SQUADS, 5, 99, 8, intArrayOf(NOVA, BLADE, HOMING, WAVE)) {
            wait(1.2f); carrier(true)
            wait(1.2f); squad(GRUNT, 6, SfPaths.LOOP); wait(3.5f); squad(GRUNT, 6, SfPaths.LOOP, mirror = true); wait(4f)
            serpent(SfPaths.SWIRL, 10); wait(5f)
            sine(SWOOP, 6, 100f); sine(SWOOP, 6, 260f); wait(5f)
            sower(true, 60f); sower(false, 90f); wait(3f)
            squad(SWOOP, 7, SfPaths.DROP, dur = 6f); squad(SWOOP, 7, SfPaths.DROP, mirror = true, dur = 6f); wait(6f)
            carrier(false, drop = OPTION); shielder(180f, 100f); wait(4f)
            serpent(SfPaths.SNAKE, 12, mirror = true); wait(6f)
            line(GRUNT, 8, gem = NOVA); wait(4f)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            squad(GRUNT, 8, SfPaths.CROSS); squad(GRUNT, 8, SfPaths.CROSS, mirror = true); wait(6f)
            sower(true); serpent(SfPaths.SWIRL, 14, mirror = true); wait(6f)
            hover(TANK, 180f, 100f, 8f, drop = BOMB); sine(SWOOP, 8, 180f, amp = 100f); wait(6f)
            squad(SWOOP, 6, SfPaths.HOOK, dur = 6.5f); squad(SWOOP, 6, SfPaths.HOOK, mirror = true, dur = 6.5f); wait(5f)
            serpent(SfPaths.SNAKE, 12); lumen(180f); wait(7f)
            clear(7f); boss(SfBosses.B10)
        },
        // 11 — Le portail : des lumens dorés passent dans la mêlée ; en abattre assez avant qu'ils repartent.
        SfMission(10, SfText.MISSION_11, SfText.BRIEF_11, SfScene.GATE, SfObjective.GOLD, 4, 7, 2, intArrayOf(PRISM, LASER, SPARK, NOVA)) {
            wait(1.2f); carrier(true); wait(1.5f)
            squad(GRUNT, 6, SfPaths.ARC, dur = 4.5f); squad(GRUNT, 6, SfPaths.ARC, mirror = true, dur = 4.5f); wait(3f)
            hover(SPINNER, 100f, 120f, 6f); hover(SPINNER, 260f, 120f, 6f); lumen(180f); wait(7f)
            fence(30f, 330f); serpent(SfPaths.SWIRL, 10); wait(6f)
            shielder(110f, 100f); shielder(250f, 100f); lumen(90f, 140f); wait(7f)
            sower(true); sower(false, 90f); squad(SWOOP, 8, SfPaths.ZIGZAG, dur = 7f); wait(5f)
            hover(GUNNER, 80f, 110f, 5f); hover(GUNNER, 280f, 110f, 5f); lumen(270f, 130f); wait(7f)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            carrier(false, drop = BOMB); serpent(SfPaths.SNAKE, 14, mirror = true); hover(TANK, 180f, 100f, 8f); wait(5f); lumen(120f); wait(6f)
            fence(50f, 310f); divers(4); hover(SNIPER, 180f, 50f, 6f); wait(5f)
            hover(SPINNER, 180f, 110f, 7f); squad(GRUNT, 8, SfPaths.LOOP); lumen(240f, 140f); wait(7f)
            squad(SWOOP, 8, SfPaths.CROSS); squad(SWOOP, 8, SfPaths.CROSS, mirror = true); lumen(180f, 100f); wait(7f)
            hover(GUNNER, 180f, 90f, 6f, drop = POW); lumen(100f, 120f); wait(7f)
            clear(7f); boss(SfBosses.B11)
        },
        // 12 — L'abîme : tout ce que la flotte cache, puis l'Œil.
        SfMission(11, SfText.MISSION_12, SfText.BRIEF_12, SfScene.ABYSS, SfObjective.BOSS, 0, 0, 7, EVERY) {
            wait(1.2f); carrier(true); carrier(false, y = 100f, drop = OPTION); wait(3f)
            serpent(SfPaths.SNAKE, 14); serpent(SfPaths.SNAKE, 14, mirror = true); wait(7f)
            shielder(90f, 100f); shielder(270f, 100f); hover(SPINNER, 180f, 130f, 7f); wait(6f)
            fence(30f, 330f); squad(SWOOP, 8, SfPaths.SWIRL, dur = 6.5f); wait(6f)
            sower(true, 60f); sower(false, 96f); hover(TANK, 180f, 100f, 8f, drop = BOMB); wait(6f)
            mid(SfBosses.MID_GUNSHIP); wait(1f)
            lumen(180f); squad(GRUNT, 8, SfPaths.LOOP); squad(GRUNT, 8, SfPaths.LOOP, mirror = true); wait(6f)
            hover(SNIPER, 60f, 50f, 7f); hover(SNIPER, 300f, 50f, 7f); serpent(SfPaths.SWIRL, 12); wait(6f)
            fence(60f, 300f); shielder(180f, 90f); divers(5, .4f); wait(6f)
            carrier(false, drop = LIFE); hover(SPINNER, 110f, 120f, 6f); hover(SPINNER, 250f, 120f, 6f); sine(SWOOP, 8, 180f, amp = 100f); wait(7f)
            mines(6); hover(GUNNER, 180f, 90f, 6f, drop = POW); wait(5f)
            clear(8f); boss(SfBosses.B12)
        }
    )

    /** Le Boss Rush : les douze boss à la suite, une bombe entre chaque. */
    val RUSH = SfMission(12, SfText.MODE_RUSH, SfText.BRIEF_RUSH, SfScene.CORE, SfObjective.BOSS, 0, 0, 3, EVERY) {
        wait(1f); give(OPTION, 120f); give(BOMB, 240f); wait(2.5f)
        for ((i, b) in SfBosses.ALL.withIndex()) {
            boss(b)
            give(BOMB, 140f)
            if (i % 3 == 2) give(POW, 220f)
            if (i == 5) give(LIFE, 180f)
            wait(1.5f)
        }
    }

    /** La Caravane : trois minutes de vagues tirées au sort, pour le score. */
    val CARAVAN = SfMission(13, SfText.MODE_CARAVAN, SfText.BRIEF_CARAVAN, SfScene.GATE, SfObjective.CARAVAN, 0, 180, 8, EVERY) {
        wait(1f); carrier(true)
        var t = 2f; var k = 0
        val paths = intArrayOf(SfPaths.LOOP, SfPaths.UTURN, SfPaths.CROSS, SfPaths.ZIGZAG, SfPaths.ARC, SfPaths.HOOK, SfPaths.SWIRL, SfPaths.DROP)
        while (t < 190f) {
            val m = rnd.nextBoolean()
            when (rnd.nextInt(13)) {
                0, 1 -> squad(if (rnd.nextBoolean()) GRUNT else SWOOP, 6 + rnd.nextInt(3), paths[rnd.nextInt(paths.size)], mirror = m)
                2 -> { squad(GRUNT, 6, SfPaths.CROSS); squad(GRUNT, 6, SfPaths.CROSS, mirror = true) }
                3 -> sine(SWOOP, 6 + rnd.nextInt(3), 70f + rnd.nextFloat() * 220f)
                4 -> serpent(if (m) SfPaths.SNAKE else SfPaths.SWIRL, 10 + rnd.nextInt(5), rnd.nextBoolean())
                5 -> { hover(GUNNER, 90f, 110f, 5f); hover(GUNNER, 270f, 110f, 5f) }
                6 -> hover(SPINNER, 80f + rnd.nextFloat() * 200f, 120f, 6f)
                7 -> shielder(80f + rnd.nextFloat() * 200f, 100f)
                8 -> fence(30f + rnd.nextFloat() * 40f, 290f + rnd.nextFloat() * 40f)
                9 -> sower(m, 60f + rnd.nextFloat() * 40f)
                10 -> divers(4)
                11 -> hover(TANK, 180f, 105f, 7f)
                else -> { hover(SNIPER, 90f, 50f, 6f); hover(SNIPER, 270f, 50f, 6f) }
            }
            if (k % 9 == 8) lumen(80f + rnd.nextFloat() * 200f, 130f)
            if (k % 12 == 11) carrier(rnd.nextBoolean(), drop = if (rnd.nextBoolean()) BOMB else POW)
            val gap = (3.3f - t / 80f).coerceAtLeast(1.5f)
            wait(gap); t += gap; k++
        }
    }

    /** Les défis, dans l'ordre de l'écran : Boss Rush, Caravane. */
    val MODES = listOf(RUSH, CARAVAN)
}
