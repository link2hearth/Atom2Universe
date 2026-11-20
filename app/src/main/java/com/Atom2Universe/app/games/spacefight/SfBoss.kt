package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxPal
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Une attaque de boss : un motif de balles tenu [dur] secondes, une salve toutes les [iv] secondes.
 * [with] ajoute un second motif joué en même temps.
 */
class SfAtk(val kind: Int, val dur: Float, val iv: Float, val n: Int = 8, val speed: Float = 90f,
            val bullet: Int = SfWorld.B_ORANGE, val p: Float = 0f, val rest: Float = .9f, val with: SfAtk? = null)

/** Un palier : il commence quand la vie du boss passe sous [from] (1 = pleine). */
class SfPhase(val from: Float, val move: Int, vararg val atks: SfAtk)

class SfBossDef(val kind: EKind, val name: SfText, val y: Float, vararg val phases: SfPhase)

/** Le cerveau d'un boss : entrée en scène, paliers de vie, déplacements et enchaînement des attaques. */
class SfBrain(private val def: SfBossDef) {
    /** Fractions de vie où le boss change de palier : graduations de sa barre. */
    val cuts: FloatArray = def.phases.drop(1).map { it.from }.toFloatArray()
    private var intro = true
    private var phase = 0
    private var atk = 0
    private var atkT = 0f
    private var rest = 1f
    private var tt = 0f
    private val emitT = FloatArray(2); private val shots = IntArray(2); private val ang = FloatArray(2)
    private var gapX = 180f

    fun update(w: SfWorld, e: SfEnemy, dt: Float) {
        if (intro) {
            e.shielded = true
            e.y += 64f * dt
            if (e.y >= def.y) { e.y = def.y; intro = false; e.shielded = false; w.say(w.out.text(def.name), false, 2.2f) }
            return
        }
        tt += dt
        val target = def.phases.indexOfLast { e.hp / e.maxHp <= it.from }.coerceAtLeast(0)
        if (target != phase) {
            phase = target; atk = 0; atkT = 0f; rest = 1.5f; emitT.fill(0f); shots.fill(0)
            w.cancelBullets(true)
            w.boom(e.x - e.hw * .5f, e.y, 22f); w.boom(e.x + e.hw * .5f, e.y, 22f); w.debris(e.x, e.y, 30, PxPal.ORANGE)
            w.out.sfx(Sfx.BOOM_L)
        }
        val ph = def.phases[phase]
        val cx = SfWorld.W / 2f
        when (ph.move) {
            SWAY -> { e.x += (cx + sin(tt * .7f) * 92f - e.x) * min(1f, dt * 3f); e.y += (def.y - e.y) * min(1f, dt * 2f) }
            STILL -> { e.x += (cx - e.x) * min(1f, dt * 1.5f); e.y += (def.y - e.y) * min(1f, dt * 2f) }
            TRACK -> { e.x = (e.x + (w.px - e.x).coerceIn(-46f * dt, 46f * dt)).coerceIn(70f, SfWorld.W - 70f); e.y += (def.y - e.y) * min(1f, dt * 2f) }
            EIGHT -> { e.x += (cx + sin(tt * .8f) * 100f - e.x) * min(1f, dt * 3f); e.y += (def.y + sin(tt * 1.6f) * 26f - e.y) * min(1f, dt * 3f) }
            WIDE -> { e.x += (cx + sin(tt * 1.15f) * 120f - e.x) * min(1f, dt * 3f); e.y += (def.y + 14f - e.y) * min(1f, dt * 2f) }
        }
        if (rest > 0f) { rest -= dt; return }
        val a = ph.atks[atk]
        atkT += dt
        run(w, e, a, 0, dt)
        a.with?.let { run(w, e, it, 1, dt) }
        if (atkT >= a.dur) { atk = (atk + 1) % ph.atks.size; atkT = 0f; rest = a.rest; emitT.fill(0f); shots.fill(0) }
    }

    private fun run(w: SfWorld, e: SfEnemy, a: SfAtk, slot: Int, dt: Float) {
        emitT[slot] -= dt
        if (emitT[slot] > 0f) return
        emitT[slot] += max(a.iv, .03f)
        emit(w, e, a, slot)
        shots[slot]++
    }

    private fun emit(w: SfWorld, e: SfEnemy, a: SfAtk, slot: Int) {
        val k = shots[slot]
        val cy = e.y + e.hh * .45f
        val side = if (k and 1 == 0) -1f else 1f
        val mx = e.x + side * e.hw * .62f; val my = e.y + e.hh * .25f
        val down = (PI / 2).toFloat()
        when (a.kind) {
            RING -> { val n = w.dense(a.n); w.ringOf(e.x, cy, n, a.speed, a.bullet, k * PI.toFloat() / n + a.p * k) }
            AIMRING -> w.ringOf(e.x, cy, w.dense(a.n), a.speed, a.bullet, w.aim(e.x, cy))
            SPIRAL -> { ang[slot] += a.p; w.ringOf(e.x, cy, a.n, a.speed, a.bullet, ang[slot]) }
            FAN -> w.fan(mx, my, w.aim(mx, my), w.dense(a.n), a.p, a.speed, a.bullet)
            STREAM -> w.bullet(mx, my, w.aim(mx, my) + sin(atkT * 3.1f) * a.p, a.speed, a.bullet)
            RAIN -> repeat(w.dense(a.n)) { w.bullet(14f + w.rnd.nextFloat() * (SfWorld.W - 28f), e.y - e.hh, down + (w.rnd.nextFloat() - .5f) * a.p, a.speed * (.8f + w.rnd.nextFloat() * .4f), a.bullet) }
            WALL -> {
                // Un mur percé d'une porte ; la porte ne s'éloigne jamais trop de la précédente.
                gapX = (gapX + (w.rnd.nextFloat() - .5f) * 2f * a.p).coerceIn(50f, SfWorld.W - 50f)
                val half = 30f / min(1.15f, w.level.density.coerceAtLeast(.85f))
                var x = 8f
                while (x < SfWorld.W) { if (abs(x - gapX) > half) w.bullet(x, e.y + e.hh, down, a.speed, a.bullet); x += 17f }
            }
            BEAM -> for (i in 0 until a.n) {
                val x = if (i == 0) w.px else 24f + w.rnd.nextFloat() * (SfWorld.W - 48f)
                w.beam(x, 0f, 8f, 1.1f / w.level.speed, .45f)
            }
            // La cage : deux rayons de part et d'autre du vaisseau ; on reste entre eux, ou on sort vite.
            CAGE -> for (side in intArrayOf(-1, 1)) w.beam((w.px + side * a.p).coerceIn(12f, SfWorld.W - 12f), 0f, 7f, 1.15f / w.level.speed, .5f)
            // Le rideau : des balles semées en haut, qui flottent un instant puis tombent de plus en plus vite.
            CURTAIN -> repeat(w.dense(a.n)) { w.bullet(14f + w.rnd.nextFloat() * (SfWorld.W - 28f), e.y - e.hh * .2f + w.rnd.nextFloat() * 30f, down, 8f, a.bullet, accel = a.speed) }
            // Les pétales : un anneau qui s'ouvre vite, freine et reste suspendu en tournant.
            PETAL -> { ang[slot] += a.p; w.ringOf(e.x, cy, w.dense(a.n), a.speed, a.bullet, ang[slot], turn = .35f, accel = -a.speed * 1.1f) }
            FLOWER -> {
                ang[slot] += a.p
                w.ringOf(e.x, cy, a.n, a.speed, a.bullet, ang[slot], turn = .55f)
                w.ringOf(e.x, cy, a.n, a.speed * .82f, SfWorld.B_VIOLET, -ang[slot], turn = -.55f)
            }
            CROSS -> { ang[slot] += a.p; w.ringOf(e.x, cy, a.n, a.speed * .55f, a.bullet, ang[slot], accel = 60f) }
            BURST -> w.bullet(mx, my, w.aim(mx, my) + (w.rnd.nextFloat() - .5f) * a.p, a.speed, SfWorld.B_BIG, split = .95f)
            SWEEP -> w.fan(e.x, cy, down + sin(atkT * 1.7f) * 1.05f, w.dense(a.n), a.p, a.speed, a.bullet)
            MINIONS -> if (k == 0) when (a.bullet) {
                0 -> for (i in 0 until a.n) w.after(i * .25f) { w.spawn(EKind.GRUNT, 0f, -30f).apply { move = SfEnemy.MV_PATH; this.a = SfPaths.UTURN.toFloat(); b = 5f; c = (i and 1).toFloat(); shooter = i % 2 == 0 } }
                1 -> for (i in 0 until a.n) w.spawn(EKind.MINE, 40f + (SfWorld.W - 80f) * i / max(1, a.n - 1), e.y + 10f).apply { move = SfEnemy.MV_SEEK }
                2 -> for (i in 0 until a.n) w.after(i * .5f) { w.spawn(EKind.DIVER, if (i and 1 == 0) 60f else SfWorld.W - 60f, -24f).apply { move = SfEnemy.MV_DIVE; this.a = 90f } }
                3 -> w.serpent(SfPaths.SWIRL, a.n, w.rnd.nextBoolean(), 7f, -1)
                4 -> w.fence(30f + w.rnd.nextFloat() * 30f, SfWorld.W - 30f - w.rnd.nextFloat() * 30f)
                5 -> for (i in 0 until a.n) w.spawn(EKind.SHIELDER, 60f + (SfWorld.W - 120f) * i / max(1, a.n - 1), -30f).apply { move = SfEnemy.MV_HOVER; this.a = x; b = e.y + 70f; c = 7f }
                else -> for (i in 0 until a.n) w.spawn(EKind.SOWER, if (i and 1 == 0) -26f else SfWorld.W + 26f, 60f + i * 22f).apply { move = SfEnemy.MV_SIDE; vx = if (i and 1 == 0) 50f else -50f; this.a = y }
            }
        }
    }

    companion object {
        const val RING = 0; const val SPIRAL = 1; const val FAN = 2; const val STREAM = 3; const val RAIN = 4; const val WALL = 5
        const val BEAM = 6; const val FLOWER = 7; const val MINIONS = 8; const val CROSS = 9; const val BURST = 10; const val SWEEP = 11
        const val AIMRING = 12; const val CAGE = 13; const val CURTAIN = 14; const val PETAL = 15
        const val SWAY = 0; const val STILL = 1; const val TRACK = 2; const val EIGHT = 3; const val WIDE = 4
    }
}

/** Les boss du jeu. Chacun a ses motifs ; les paliers resserrent la danse à mesure qu'il faiblit. */
object SfBosses {
    private const val PINK = SfWorld.B_PINK; private const val ORANGE = SfWorld.B_ORANGE; private const val BIG = SfWorld.B_BIG
    private const val GREEN = SfWorld.B_GREEN; private const val VIOLET = SfWorld.B_VIOLET; private const val NEEDLE = SfWorld.B_NEEDLE
    private fun atk(kind: Int, dur: Float, iv: Float, n: Int = 8, speed: Float = 90f, bullet: Int = ORANGE, p: Float = 0f, rest: Float = .9f, with: SfAtk? = null) =
        SfAtk(kind, dur, iv, n, speed, bullet, p, rest, with)

    val MID_GUNSHIP = SfBossDef(EKind.MIDBOSS, SfText.BOSS_MID, 96f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.FAN, 3f, .7f, 3, 108f, PINK, .5f), atk(SfBrain.RING, 2.4f, .8f, 10, 76f)),
        SfPhase(.45f, SfBrain.WIDE, atk(SfBrain.SWEEP, 3.5f, .22f, 2, 104f, PINK, .16f), atk(SfBrain.AIMRING, 2.4f, .7f, 12, 84f)))

    // La Vigie : trois paliers. Elle appelle une escadrille au deuxième, puis se déchaîne au dernier.
    val B1 = SfBossDef(EKind.BOSS1, SfText.BOSS_1, 104f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.FAN, 3.6f, .85f, 5, 104f, PINK, .8f), atk(SfBrain.RING, 3f, .8f, 12, 74f)),
        SfPhase(.64f, SfBrain.SWAY, atk(SfBrain.MINIONS, .6f, 9f, 6, bullet = 0, rest = .2f), atk(SfBrain.SWEEP, 4.5f, .2f, 2, 110f, PINK, .14f),
            atk(SfBrain.RING, 3.2f, .7f, 14, 80f)),
        SfPhase(.3f, SfBrain.WIDE, atk(SfBrain.AIMRING, 3.4f, .55f, 14, 88f, ORANGE, with = atk(SfBrain.STREAM, 3.4f, .16f, 1, 150f, NEEDLE, .3f), rest = .6f),
            atk(SfBrain.MINIONS, .6f, 9f, 3, bullet = 2, rest = .2f), atk(SfBrain.SWEEP, 3.6f, .15f, 3, 116f, PINK, .3f, rest = .6f)))

    val B2 = SfBossDef(EKind.BOSS2, SfText.BOSS_2, 104f,
        SfPhase(1f, SfBrain.TRACK, atk(SfBrain.BURST, 4f, 1f, 1, 92f, BIG, .5f), atk(SfBrain.RAIN, 3.5f, .16f, 1, 96f, ORANGE, .5f)),
        SfPhase(.62f, SfBrain.STILL, atk(SfBrain.SPIRAL, 5.5f, .13f, 3, 84f, ORANGE, .21f), atk(SfBrain.FAN, 3f, .7f, 5, 110f, PINK, .9f)),
        SfPhase(.3f, SfBrain.SWAY, atk(SfBrain.MINIONS, .6f, 9f, 5, bullet = 1, rest = .4f), atk(SfBrain.CROSS, 5f, .15f, 4, 96f, ORANGE, .12f, with = atk(SfBrain.BURST, 5f, 1.5f, 1, 86f, BIG, .4f))))

    val B3 = SfBossDef(EKind.BOSS3, SfText.BOSS_3, 104f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.STREAM, 4f, .1f, 1, 160f, NEEDLE, .34f), atk(SfBrain.FAN, 3.2f, .8f, 7, 92f, ORANGE, 1.3f)),
        SfPhase(.6f, SfBrain.STILL, atk(SfBrain.WALL, 6f, 1.05f, 1, 62f, ORANGE, 62f), atk(SfBrain.AIMRING, 3f, .6f, 14, 88f, PINK)),
        SfPhase(.3f, SfBrain.EIGHT, atk(SfBrain.FLOWER, 6f, .2f, 4, 82f, ORANGE, .17f), atk(SfBrain.STREAM, 3f, .09f, 1, 170f, NEEDLE, .3f)))

    val B4 = SfBossDef(EKind.BOSS4, SfText.BOSS_4, 108f,
        SfPhase(1f, SfBrain.STILL, atk(SfBrain.BEAM, 3.6f, 1.2f, 2), atk(SfBrain.RING, 3.6f, .7f, 14, 76f, with = atk(SfBrain.BEAM, 3.6f, 1.8f, 1))),
        SfPhase(.62f, SfBrain.SWAY, atk(SfBrain.SPIRAL, 6f, .12f, 4, 86f, ORANGE, .16f, with = atk(SfBrain.BEAM, 6f, 2f, 1)), atk(SfBrain.FAN, 3f, .6f, 5, 112f, PINK, .8f)),
        SfPhase(.3f, SfBrain.TRACK, atk(SfBrain.WALL, 5f, .95f, 1, 68f, ORANGE, 70f, with = atk(SfBrain.STREAM, 5f, .3f, 1, 150f, NEEDLE, .2f)), atk(SfBrain.BEAM, 3f, .8f, 3)))

    val B5 = SfBossDef(EKind.BOSS5, SfText.BOSS_5, 104f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.MINIONS, .6f, 9f, 6, bullet = 0, rest = .3f), atk(SfBrain.RAIN, 4.5f, .13f, 1, 92f, GREEN, .7f), atk(SfBrain.FAN, 3f, .7f, 5, 104f, PINK, .9f)),
        SfPhase(.62f, SfBrain.EIGHT, atk(SfBrain.FLOWER, 6f, .19f, 5, 80f, GREEN, .15f), atk(SfBrain.MINIONS, .6f, 9f, 4, bullet = 2, rest = 1.5f)),
        SfPhase(.3f, SfBrain.WIDE, atk(SfBrain.SWEEP, 5f, .16f, 3, 108f, GREEN, .3f, with = atk(SfBrain.RING, 5f, 1.1f, 16, 70f)), atk(SfBrain.AIMRING, 3f, .5f, 16, 92f, PINK)))

    val B6 = SfBossDef(EKind.BOSS6, SfText.BOSS_6, 104f,
        SfPhase(1f, SfBrain.TRACK, atk(SfBrain.BURST, 4f, .7f, 1, 96f, BIG, .9f), atk(SfBrain.SPIRAL, 4f, .1f, 2, 92f, VIOLET, .26f)),
        SfPhase(.64f, SfBrain.EIGHT, atk(SfBrain.CROSS, 6f, .12f, 5, 100f, VIOLET, .1f), atk(SfBrain.FAN, 3f, .5f, 3, 124f, NEEDLE, .34f, with = atk(SfBrain.RING, 3f, 1f, 12, 70f))),
        SfPhase(.32f, SfBrain.SWAY, atk(SfBrain.FLOWER, 7f, .17f, 5, 84f, ORANGE, .19f, with = atk(SfBrain.BEAM, 7f, 2.2f, 1)), atk(SfBrain.BURST, 3f, .5f, 1, 100f, BIG, 1.2f)))

    val B7 = SfBossDef(EKind.BOSS7, SfText.BOSS_7, 108f,
        SfPhase(1f, SfBrain.STILL, atk(SfBrain.BEAM, 4f, 1f, 3, with = atk(SfBrain.FAN, 4f, .9f, 5, 100f, PINK, .9f)), atk(SfBrain.STREAM, 3.5f, .08f, 1, 172f, NEEDLE, .5f)),
        SfPhase(.66f, SfBrain.SWAY, atk(SfBrain.WALL, 6f, .9f, 1, 70f, ORANGE, 76f, with = atk(SfBrain.STREAM, 6f, .34f, 1, 150f, NEEDLE, .2f)), atk(SfBrain.RING, 3.4f, .5f, 16, 86f, with = atk(SfBrain.BEAM, 3.4f, 1.6f, 1))),
        SfPhase(.33f, SfBrain.WIDE, atk(SfBrain.SPIRAL, 7f, .1f, 5, 90f, ORANGE, .13f, with = atk(SfBrain.FAN, 7f, 1.4f, 3, 126f, NEEDLE, .3f)), atk(SfBrain.BEAM, 2.6f, .6f, 3)))

    val B8 = SfBossDef(EKind.BOSS8, SfText.BOSS_8, 110f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.RING, 4f, .6f, 16, 80f, with = atk(SfBrain.FAN, 4f, 1f, 5, 110f, PINK, .8f)), atk(SfBrain.SWEEP, 4f, .16f, 3, 110f, PINK, .25f)),
        SfPhase(.75f, SfBrain.STILL, atk(SfBrain.SPIRAL, 6f, .1f, 4, 88f, ORANGE, .19f, with = atk(SfBrain.BEAM, 6f, 1.7f, 2)), atk(SfBrain.BURST, 3.4f, .55f, 1, 96f, BIG, 1.2f)),
        SfPhase(.5f, SfBrain.EIGHT, atk(SfBrain.FLOWER, 6.5f, .16f, 5, 84f, ORANGE, .17f), atk(SfBrain.WALL, 5f, .85f, 1, 72f, GREEN, 80f, with = atk(SfBrain.STREAM, 5f, .3f, 1, 156f, NEEDLE, .2f))),
        SfPhase(.24f, SfBrain.WIDE, atk(SfBrain.CROSS, 6f, .1f, 6, 104f, VIOLET, .09f, with = atk(SfBrain.AIMRING, 6f, 1.2f, 14, 78f, PINK)), atk(SfBrain.BEAM, 2.4f, .8f, 2, with = atk(SfBrain.RING, 2.4f, .7f, 16, 84f))))

    // Le Tisseur : il tend des cages de rayons et sème des rideaux de balles.
    val B9 = SfBossDef(EKind.BOSS9, SfText.BOSS_9, 104f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.CAGE, 4f, 1.9f, 1, p = 44f, with = atk(SfBrain.STREAM, 4f, .2f, 1, 140f, NEEDLE, .25f)), atk(SfBrain.RING, 3f, .7f, 14, 78f)),
        SfPhase(.66f, SfBrain.STILL, atk(SfBrain.CURTAIN, 5f, .45f, 5, 85f, VIOLET), atk(SfBrain.MINIONS, .6f, 9f, 9, bullet = 3, rest = .4f), atk(SfBrain.AIMRING, 3f, .6f, 14, 86f, PINK)),
        SfPhase(.33f, SfBrain.WIDE, atk(SfBrain.FLOWER, 6f, .2f, 4, 80f, ORANGE, .17f, with = atk(SfBrain.CAGE, 6f, 2.4f, 1, p = 52f)), atk(SfBrain.SWEEP, 3.5f, .17f, 3, 108f, PINK, .3f)))

    // La Reine de la ruche : elle pond des serpents et des semeurs, et ses pétales restent en l'air.
    val B10 = SfBossDef(EKind.BOSS10, SfText.BOSS_10, 104f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.MINIONS, .6f, 9f, 10, bullet = 3, rest = .3f), atk(SfBrain.PETAL, 4f, .9f, 12, 120f, ORANGE, .2f), atk(SfBrain.FAN, 3f, .7f, 5, 108f, PINK, .9f)),
        SfPhase(.62f, SfBrain.EIGHT, atk(SfBrain.SPIRAL, 5f, .13f, 3, 86f, GREEN, .2f, with = atk(SfBrain.CURTAIN, 5f, .7f, 4, 80f, VIOLET)), atk(SfBrain.MINIONS, .6f, 9f, 2, bullet = 6, rest = 1f)),
        SfPhase(.3f, SfBrain.STILL, atk(SfBrain.FLOWER, 6f, .18f, 5, 82f, GREEN, .16f), atk(SfBrain.MINIONS, .6f, 9f, 2, bullet = 5, rest = .5f), atk(SfBrain.BURST, 3.4f, .6f, 1, 96f, BIG, 1f, with = atk(SfBrain.PETAL, 3.4f, 1.1f, 14, 130f, PINK, .3f))))

    // Le Gardien du portail : des murs, des barrières et des cages, de plus en plus serrés.
    val B11 = SfBossDef(EKind.BOSS11, SfText.BOSS_11, 106f,
        SfPhase(1f, SfBrain.TRACK, atk(SfBrain.WALL, 5f, 1f, 1, 64f, ORANGE, 64f), atk(SfBrain.RING, 3.4f, .65f, 16, 80f, with = atk(SfBrain.CAGE, 3.4f, 1.7f, 1, p = 48f))),
        SfPhase(.64f, SfBrain.SWAY, atk(SfBrain.MINIONS, .6f, 9f, 1, bullet = 4, rest = .4f), atk(SfBrain.SPIRAL, 5.5f, .12f, 4, 88f, ORANGE, .17f, with = atk(SfBrain.STREAM, 5.5f, .3f, 1, 150f, NEEDLE, .2f)), atk(SfBrain.BEAM, 3f, 1f, 2)),
        SfPhase(.3f, SfBrain.WIDE, atk(SfBrain.CROSS, 6f, .12f, 5, 100f, VIOLET, .1f, with = atk(SfBrain.CAGE, 6f, 2.2f, 1, p = 56f)), atk(SfBrain.PETAL, 3.5f, .7f, 16, 130f, ORANGE, .25f)))

    // L'Œil de l'Abîme : cinq paliers, tout ce que la flotte sait faire.
    val B12 = SfBossDef(EKind.BOSS12, SfText.BOSS_12, 112f,
        SfPhase(1f, SfBrain.SWAY, atk(SfBrain.RING, 4f, .6f, 16, 80f, with = atk(SfBrain.FAN, 4f, 1f, 5, 110f, PINK, .8f)), atk(SfBrain.CAGE, 3.6f, 1.6f, 1, p = 46f, with = atk(SfBrain.STREAM, 3.6f, .22f, 1, 150f, NEEDLE, .25f))),
        SfPhase(.8f, SfBrain.STILL, atk(SfBrain.SPIRAL, 6f, .1f, 4, 88f, ORANGE, .19f, with = atk(SfBrain.CURTAIN, 6f, .9f, 4, 80f, VIOLET)), atk(SfBrain.MINIONS, .6f, 9f, 9, bullet = 3, rest = .4f)),
        SfPhase(.6f, SfBrain.EIGHT, atk(SfBrain.FLOWER, 6.5f, .16f, 5, 84f, ORANGE, .17f), atk(SfBrain.WALL, 5f, .9f, 1, 70f, GREEN, 78f, with = atk(SfBrain.STREAM, 5f, .3f, 1, 156f, NEEDLE, .2f))),
        SfPhase(.4f, SfBrain.WIDE, atk(SfBrain.PETAL, 4f, .8f, 16, 130f, PINK, .25f, with = atk(SfBrain.BEAM, 4f, 1.6f, 1)), atk(SfBrain.MINIONS, .6f, 9f, 1, bullet = 4, rest = .3f), atk(SfBrain.BURST, 3.4f, .55f, 1, 96f, BIG, 1.2f)),
        SfPhase(.2f, SfBrain.STILL, atk(SfBrain.CROSS, 6f, .1f, 6, 104f, VIOLET, .09f, with = atk(SfBrain.AIMRING, 6f, 1.2f, 14, 78f, PINK)), atk(SfBrain.CAGE, 4f, 1.5f, 1, p = 50f, with = atk(SfBrain.CURTAIN, 4f, .8f, 4, 85f, ORANGE))))

    /** Tous les boss, dans l'ordre de la campagne : le Boss Rush les enchaîne. */
    val ALL = listOf(B1, B2, B3, B4, B5, B6, B7, B8, B9, B10, B11, B12)
}
