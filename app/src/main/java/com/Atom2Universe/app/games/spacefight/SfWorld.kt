package com.Atom2Universe.app.games.spacefight

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class Sfx { SHOT, HIT, BOOM_S, BOOM_M, BOOM_L, PICK, POWER, MEDAL, GRAZE, BOMB, DIE, WARN, BEAM, UI, START, CLEAR, FAIL, EXTEND, CANCEL, BACK }

/** Ce que le jeu demande à son hôte : jouer un son, traduire un texte. */
interface SfOut {
    fun sfx(s: Sfx)
    fun text(t: SfText, vararg args: Any): String
}

/** Les trois niveaux de difficulté : vitesse et densité des balles, vies, bombe de secours. */
enum class SfLevel(val speed: Float, val density: Float, val lives: Int, val autoBomb: Boolean, val label: SfText) {
    EASY(.82f, .7f, 4, true, SfText.LEVEL_EASY),
    NORMAL(1f, 1f, 3, true, SfText.LEVEL_NORMAL),
    HARD(1.18f, 1.3f, 3, false, SfText.LEVEL_HARD)
}

/** Ce qui passe d'une mission à la suivante en mode arcade. */
class SfCarry(var score: Int = 0, var lives: Int = 3, var bombs: Int = 3, var weapon: Int = 0, var power: Int = 1,
              var options: Int = 0, var nextExtend: Int = SfWorld.EXTEND_EVERY)

/**
 * Une mission en cours : le vaisseau, les ennemis, les tirs et tout ce qui se passe à l'écran.
 * Aucune dépendance Android ; le temps avance par pas fixes, donc une même graine rejoue la même partie.
 */
class SfWorld(val art: SfArt, private val font: SfFont, val out: SfOut, val level: SfLevel, val mission: SfMission,
              height: Int, seed: Int, carry: SfCarry? = null) {

    enum class Status { PLAYING, CLEARED, FAILED }

    var h = height; private set
    val rnd = Random(seed)
    init { art.faction = SfArt.MISSION_FACTIONS[mission.index % SfArt.MISSION_FACTIONS.size] }
    val back = SfBackdrop(mission.scene, W, seed)
    var time = 0f; private set
    var status = Status.PLAYING; private set
    /** Temps écoulé depuis la fin (victoire ou échec) : l'écran de résultat attend qu'il ait couru. */
    var ended = 0f; private set
    var failReason = SfText.FAIL_SHIP; private set

    // ── Commandes, déposées par l'hôte et consommées à chaque pas ────────────────────────────
    var moveX = 0f; var moveY = 0f
    var bombAsked = false

    // ── Le vaisseau ───────────────────────────────────────────────────────────────────────────
    var px = W / 2f; var py = height - 80f
    var alive = true; private set
    private var respawn = 0f
    var invuln = 2f; private set
    var lives = carry?.lives ?: level.lives
    var bombs = carry?.bombs ?: 3
    var weapon = carry?.weapon ?: 0
    var power = carry?.power ?: 1
    var options = carry?.options ?: 0
    var gauge = 0f; private set
    private var fireT = 0f; private var missileT = 0f; private var optionT = 0f
    private val optX = FloatArray(2) { px }; private val optY = FloatArray(2) { py }
    private var bombT = 0f; private var bombX = 0f; private var bombY = 0f
    private var nextExtend = carry?.nextExtend ?: EXTEND_EVERY

    // ── Score ─────────────────────────────────────────────────────────────────────────────────
    var score = carry?.score ?: 0; private set
    val startScore = score
    var chain = 0; private set
    private var chainT = 0f
    var bestChain = 0; private set
    var kills = 0; private set
    var spawned = 0
    var medals = 0; private set
    var grazes = 0; private set
    var deaths = 0; private set
    var bombsUsed = 0; private set
    /** Bombes parties toutes seules pour sauver le vaisseau. */
    var rescues = 0; private set
    val mult: Int get() = min(8, 1 + chain / 6)

    /** Part des ennemis détruits, de 0 à 1. */
    val killRatio: Float get() = if (spawned == 0) 1f else kills.toFloat() / spawned

    /**
     * Les points de rang, sur 100. Jusqu'à 50 pour les ennemis détruits et 18 pour la plus longue
     * chaîne, tous deux mesurés contre la référence de la mission ; 32 pour être resté intact, moins
     * 14 par vaisseau perdu et 4 par bombe de secours. La difficulté choisie n'y change rien.
     */
    fun rankPoints(): Float = min(1f, killRatio / mission.par) * 50f + min(1f, bestChain.toFloat() / mission.parChain) * 18f +
        max(0f, 32f - deaths * 14f - rescues * 4f)

    /** Le rang : 1 (C) à 4 (S). */
    fun rank(): Int { val p = rankPoints(); return when { p >= RANK_S -> 4; p >= RANK_A -> 3; p >= RANK_B -> 2; else -> 1 } }

    // ── Objectif de mission ───────────────────────────────────────────────────────────────────
    var objectiveDone = 0
    var objectiveLost = 0

    // ── Effets ────────────────────────────────────────────────────────────────────────────────
    var shake = 0f; private set
    private var freeze = 0f
    private var flash = 0f
    var banner: String? = null; private set
    private var bannerT = 0f
    private var bannerWarn = false
    private var hudKey = Int.MIN_VALUE; private var hudText: String? = null

    // ── Tirs du joueur ────────────────────────────────────────────────────────────────────────
    private val sx = FloatArray(MAXS); private val sy = FloatArray(MAXS); private val svx = FloatArray(MAXS); private val svy = FloatArray(MAXS)
    private val sdmg = FloatArray(MAXS); private val stype = IntArray(MAXS); private var sn = 0

    // ── Balles ennemies ───────────────────────────────────────────────────────────────────────
    val bx = FloatArray(MAXB); val by = FloatArray(MAXB); val bvx = FloatArray(MAXB); val bvy = FloatArray(MAXB)
    private val bturn = FloatArray(MAXB); private val baccel = FloatArray(MAXB); private val bage = FloatArray(MAXB)
    private val bsplit = FloatArray(MAXB); val bkind = IntArray(MAXB); private val bgrazed = BooleanArray(MAXB)
    var bn = 0; private set

    val enemies = ArrayList<SfEnemy>()
    val beams = ArrayList<SfBeam>()
    val pickups = ArrayList<Pickup>()
    private val booms = ArrayList<Boom>()
    private val pops = ArrayList<Pop>()
    private val later = ArrayList<Later>()
    private val partX = FloatArray(MAXP); private val partY = FloatArray(MAXP); private val partVx = FloatArray(MAXP)
    private val partVy = FloatArray(MAXP); private val partT = FloatArray(MAXP); private val partC = IntArray(MAXP); private var pn = 0

    var boss: SfEnemy? = null
    val script = SfScript(this, mission)
    val formation = SfFormation(this)

    class Pickup(val type: Int, var x: Float, var y: Float, var vx: Float, var vy: Float) { var t = 0f; var pull = false }
    private class Boom(val x: Float, val y: Float, val r: Float, val life: Float) { var t = 0f }
    private class Pop(val x: Float, var y: Float, val text: String, val color: Int) { var t = 0f }
    private class Later(var t: Float, val f: () -> Unit)

    fun resize(height: Int) { h = height; py = py.coerceAtMost(h - 18f) }

    fun snapshot() = SfCarry(score, lives, bombs, weapon, power, options, nextExtend)

    // ═══ Un pas de temps ══════════════════════════════════════════════════════════════════════

    fun step(dt: Float) {
        if (freeze > 0f) { freeze -= dt; moveX = 0f; moveY = 0f; return }
        time += dt
        if (status != Status.PLAYING) ended += dt
        back.update(dt)
        shake = max(0f, shake - dt * 14f)
        flash = max(0f, flash - dt)
        if (bannerT > 0f) { bannerT -= dt; if (bannerT <= 0f) banner = null }
        var i = 0
        while (i < later.size) { val l = later[i]; l.t -= dt; if (l.t <= 0f) { later.removeAt(i); l.f() } else i++ }
        if (status == Status.PLAYING) script.update(dt)
        formation.update(dt)
        stepPlayer(dt)
        stepShots(dt)
        stepEnemies(dt)
        stepBullets(dt)
        stepBeams(dt)
        stepPickups(dt)
        stepEffects(dt)
        if (chainT > 0f) { chainT -= dt; if (chainT <= 0f) chain = 0 }
    }

    fun after(delay: Float, f: () -> Unit) { later.add(Later(delay, f)) }

    fun say(text: String, warn: Boolean = false, seconds: Float = 2.4f) {
        banner = text; bannerT = seconds; bannerWarn = warn
        if (warn) out.sfx(Sfx.WARN)
    }

    fun win() {
        if (status != Status.PLAYING) return
        status = Status.CLEARED; invuln = 99f
        cancelBullets(true)
        out.sfx(Sfx.CLEAR)
    }

    fun fail(reason: SfText) {
        if (status != Status.PLAYING) return
        status = Status.FAILED; failReason = reason
        out.sfx(Sfx.FAIL)
    }

    // ═══ Le joueur ════════════════════════════════════════════════════════════════════════════

    private fun stepPlayer(dt: Float) {
        if (!alive) {
            moveX = 0f; moveY = 0f; bombAsked = false
            if (status == Status.PLAYING) {
                respawn -= dt
                if (respawn <= 0f) { alive = true; invuln = 2.6f; px = W / 2f; py = h - 80f; optX.fill(px); optY.fill(py) }
            }
            return
        }
        px = (px + moveX).coerceIn(9f, W - 9f); py = (py + moveY).coerceIn(44f, h - 16f)
        moveX = 0f; moveY = 0f
        invuln = max(0f, invuln - dt)
        if (bombT > 0f) stepBomb(dt)
        if (bombAsked) { bombAsked = false; if (status == Status.PLAYING) useBomb(false) }
        for (k in 0 until options) {
            val tx = px + if (k == 0) -22f else 22f; val ty = py + 8f
            optX[k] += (tx - optX[k]) * min(1f, dt * 9f); optY[k] += (ty - optY[k]) * min(1f, dt * 9f)
        }
        if (status != Status.PLAYING) return
        fireT -= dt; missileT -= dt; optionT -= dt
        if (fireT <= 0f) fire()
        if (optionT <= 0f && options > 0) {
            optionT = .13f
            for (k in 0 until options) shot(optX[k], optY[k] - 6f, 0f, -520f, .6f, 0)
        }
    }

    private fun fire() {
        out.sfx(Sfx.SHOT)
        when (weapon) {
            0 -> {
                fireT = .1f
                val angles = VULCAN[power - 1]; val d = VULCAN_DMG[power - 1]
                if (power == 1) { shot(px - 4f, py - 10f, 0f, -540f, d, 0); shot(px + 4f, py - 10f, 0f, -540f, d, 0) }
                else for (a in angles) shot(px + a * .45f, py - 10f, sin(a * RAD) * 540f, -cos(a * RAD) * 540f, d, 0)
            }
            1 -> {
                fireT = .08f
                shot(px, py - 14f, 0f, -720f, LASER[power - 1], 1)
                if (power >= 3) { val d = LASER_SIDE[power - 1]; shot(px - 9f, py - 4f, 0f, -720f, d, 0); shot(px + 9f, py - 4f, 0f, -720f, d, 0) }
            }
            else -> {
                fireT = .09f
                shot(px - 3f, py - 10f, 0f, -540f, .4f, 0); shot(px + 3f, py - 10f, 0f, -540f, .4f, 0)
                if (missileT <= 0f) {
                    missileT = .3f
                    val n = MISSILES[power - 1]
                    for (k in 0 until n) {
                        val side = if (k % 2 == 0) -1f else 1f
                        val a = (28f + (k / 2) * 26f) * RAD * side
                        shot(px + side * 6f, py - 4f, sin(a) * 230f, -cos(a) * 230f, MISSILE_DMG[power - 1], 2)
                    }
                }
            }
        }
    }

    private fun shot(x: Float, y: Float, vx: Float, vy: Float, dmg: Float, type: Int) {
        if (sn >= MAXS) return
        sx[sn] = x; sy[sn] = y; svx[sn] = vx; svy[sn] = vy; sdmg[sn] = dmg; stype[sn] = type; sn++
    }

    /** La bombe : une onde efface les balles, blesse tout l'écran et protège quelques secondes. */
    private fun useBomb(auto: Boolean): Boolean {
        if (bombs <= 0 || bombT > 0f) return false
        bombs--; bombsUsed++; if (auto) rescues++
        bombT = if (auto) .8f else 1.15f; bombX = px; bombY = py
        invuln = max(invuln, if (auto) 1.8f else 2.6f)
        flash = .12f; shake = 5f
        out.sfx(Sfx.BOMB)
        // Par indice : un ennemi qui meurt peut en faire naître d'autres (rochers), ajoutés en fin de liste.
        for (k in 0 until enemies.size) { val e = enemies[k]; if (!e.dead && e.y > -10f) hurt(e, if (auto) 40f else 70f) }
        return true
    }

    private fun stepBomb(dt: Float) {
        bombT -= dt
        val r = (1.15f - bombT) * 560f
        var i = 0
        while (i < bn) {
            val dx = bx[i] - bombX; val dy = by[i] - bombY
            if (dx * dx + dy * dy < r * r) { spark(bx[i], by[i], SfPal.CYAN, 1); removeBullet(i) } else i++
        }
        beams.clear()
        for (k in 0 until enemies.size) { val e = enemies[k]; if (!e.dead && e.y > -10f) hurt(e, 60f * dt) }
    }

    private fun playerHit() {
        if (!alive || invuln > 0f || status != Status.PLAYING) return
        if (level.autoBomb && useBomb(true)) { say(out.text(SfText.AUTO_BOMB), false, 1.2f); return }
        alive = false; respawn = 1.1f; deaths++; chain = 0
        boom(px, py, 22f); debris(px, py, 26, SfPal.CYAN); debris(px, py, 14, SfPal.WHITE)
        shake = 7f; freeze = .12f
        out.sfx(Sfx.DIE)
        cancelBullets(false)
        power = max(1, power - 1); options = max(0, options - 1)
        bombs = max(bombs, 2)
        lives--
        if (lives < 0) { lives = 0; fail(SfText.FAIL_SHIP) }
    }

    // ═══ Tirs du joueur ═══════════════════════════════════════════════════════════════════════

    private fun stepShots(dt: Float) {
        var i = 0
        while (i < sn) {
            if (stype[i] == 2) steerMissile(i, dt)
            sx[i] += svx[i] * dt; sy[i] += svy[i] * dt
            var gone = sy[i] < -16f || sy[i] > h + 16f || sx[i] < -16f || sx[i] > W + 16f
            if (!gone) for (k in 0 until enemies.size) {
                val e = enemies[k]
                if (e.dead || e.y < -e.hh) continue
                if (abs(sx[i] - e.x) < e.hw + 2f && abs(sy[i] - e.y) < e.hh + 5f) {
                    val before = e.hp
                    hurt(e, sdmg[i])
                    if (stype[i] != 2 && (i + kills) % 3 == 0) spark(sx[i], e.y + e.hh * .6f, SfPal.CREAM, 1)
                    // Le laser traverse ce qu'il détruit et garde le reste de sa force.
                    if (stype[i] == 1 && e.dead && sdmg[i] > before) sdmg[i] -= before else { gone = true; break }
                }
            }
            if (gone) { sn--; sx[i] = sx[sn]; sy[i] = sy[sn]; svx[i] = svx[sn]; svy[i] = svy[sn]; sdmg[i] = sdmg[sn]; stype[i] = stype[sn] } else i++
        }
    }

    private fun steerMissile(i: Int, dt: Float) {
        var best: SfEnemy? = null; var bd = 1e9f
        for (e in enemies) {
            if (e.dead || e.y < 0f || e.kind.passive) continue
            val d = (e.x - sx[i]) * (e.x - sx[i]) + (e.y - sy[i]) * (e.y - sy[i])
            if (d < bd) { bd = d; best = e }
        }
        val speed = min(430f, sqrt(svx[i] * svx[i] + svy[i] * svy[i]) + 420f * dt)
        var a = atan2(svy[i], svx[i])
        if (best != null) {
            var diff = atan2(best.y - sy[i], best.x - sx[i]) - a
            while (diff > PI) diff -= (2 * PI).toFloat(); while (diff < -PI) diff += (2 * PI).toFloat()
            a += diff.coerceIn(-7.5f * dt, 7.5f * dt)
        }
        svx[i] = cos(a) * speed; svy[i] = sin(a) * speed
    }

    // ═══ Ennemis ══════════════════════════════════════════════════════════════════════════════

    fun spawn(kind: EKind, x: Float, y: Float): SfEnemy {
        val e = SfEnemy(kind, art, x, y, rnd.nextInt(1000))
        enemies.add(e)
        if (kind.counts) spawned++
        return e
    }

    private fun stepEnemies(dt: Float) {
        var i = 0
        while (i < enemies.size) {
            val e = enemies[i]
            if (!e.dead) {
                e.t += dt; e.flash = max(0f, e.flash - dt)
                e.update(this, dt)
                if (!e.dead && alive && invuln <= 0f && !e.kind.ground &&
                    abs(e.x - px) < e.hw * .7f + 2f && abs(e.y - py) < e.hh * .7f + 2f) { hurt(e, 40f); playerHit() }
            }
            if (e.dead) enemies.removeAt(i) else i++
        }
    }

    fun hurt(e: SfEnemy, dmg: Float) {
        if (e.dead || e.shielded) return
        e.hp -= dmg; e.flash = .05f
        if (e.hp <= 0f) kill(e)
    }

    /** Un ennemi qui sort de l'écran sans avoir été détruit. */
    fun escape(e: SfEnemy) { e.dead = true; e.kind.onEscape(this, e) }

    private fun kill(e: SfEnemy) {
        e.dead = true
        val k = e.kind
        if (k.counts) kills++
        chain++; chainT = CHAIN_TIME; bestChain = max(bestChain, chain)
        addScore(k.score * mult)
        boom(e.x, e.y, k.boom)
        debris(e.x, e.y, (k.boom * .6f).toInt(), SfPal.ORANGE)
        if (k.boom >= 24f) { shake = max(shake, 4f); freeze = .04f; after(.12f) { boom(e.x - 9f, e.y + 5f, k.boom * .6f) }; after(.22f) { boom(e.x + 8f, e.y - 6f, k.boom * .7f) } }
        out.sfx(if (k.boom >= 24f) Sfx.BOOM_L else if (k.boom >= 15f) Sfx.BOOM_M else Sfx.BOOM_S)
        repeat(k.medals) { drop(P_MEDAL, e.x + rnd.nextFloat() * e.hw * 2 - e.hw, e.y + rnd.nextFloat() * e.hh - e.hh / 2) }
        if (e.drop != 0) drop(e.drop, e.x, e.y)
        k.onKill(this, e)
        if (e === boss) bossDown(e)
    }

    private fun bossDown(e: SfEnemy) {
        boss = null
        cancelBullets(true)
        freeze = .25f; shake = 9f; flash = .2f
        for (n in 0 until 14) after(.15f * n) { boom(e.x + rnd.nextFloat() * e.hw * 2 - e.hw, e.y + rnd.nextFloat() * e.hh * 2 - e.hh, 14f + rnd.nextFloat() * 18f); shake = max(shake, 3f); out.sfx(Sfx.BOOM_M) }
        after(2.2f) { boom(e.x, e.y, 60f); out.sfx(Sfx.BOOM_L); flash = .25f; shake = 10f; repeat(12) { drop(P_MEDAL, e.x + rnd.nextFloat() * 80 - 40, e.y + rnd.nextFloat() * 50 - 25) } }
    }

    // ═══ Balles ennemies ══════════════════════════════════════════════════════════════════════

    /** Une balle. [angle] en radians (0 à droite, π/2 vers le bas) ; la vitesse suit la difficulté. */
    fun bullet(x: Float, y: Float, angle: Float, speed: Float, kind: Int, turn: Float = 0f, accel: Float = 0f, split: Float = 0f) {
        if (bn >= MAXB || status != Status.PLAYING) return
        val v = speed * level.speed
        bx[bn] = x; by[bn] = y; bvx[bn] = cos(angle) * v; bvy[bn] = sin(angle) * v
        bturn[bn] = turn; baccel[bn] = accel * level.speed; bage[bn] = 0f; bsplit[bn] = split; bkind[bn] = kind; bgrazed[bn] = false
        bn++
    }

    fun aim(x: Float, y: Float): Float = atan2(py - y, px - x)

    /** Nombre de balles d'un motif, ajusté à la difficulté. */
    fun dense(n: Int): Int = max(1, (n * level.density).roundToInt())

    fun fan(x: Float, y: Float, center: Float, n: Int, spread: Float, speed: Float, kind: Int) {
        if (n <= 1) { bullet(x, y, center, speed, kind); return }
        for (k in 0 until n) bullet(x, y, center - spread / 2 + spread * k / (n - 1), speed, kind)
    }

    fun ringOf(x: Float, y: Float, n: Int, speed: Float, kind: Int, offset: Float = 0f, turn: Float = 0f, accel: Float = 0f) {
        for (k in 0 until n) bullet(x, y, offset + k * 2 * PI.toFloat() / n, speed, kind, turn, accel)
    }

    private fun removeBullet(i: Int) {
        bn--
        bx[i] = bx[bn]; by[i] = by[bn]; bvx[i] = bvx[bn]; bvy[i] = bvy[bn]; bturn[i] = bturn[bn]; baccel[i] = baccel[bn]
        bage[i] = bage[bn]; bsplit[i] = bsplit[bn]; bkind[i] = bkind[bn]; bgrazed[i] = bgrazed[bn]
    }

    /** Efface toutes les balles ; [reward] les change en médailles (boss vaincu, palier franchi). */
    fun cancelBullets(reward: Boolean) {
        for (i in 0 until bn) {
            if (reward && i % 3 == 0 && pickups.size < 90) drop(P_MEDAL, bx[i], by[i]).pull = true else spark(bx[i], by[i], SfPal.CYAN, 1)
        }
        bn = 0; beams.clear()
        if (reward) out.sfx(Sfx.CANCEL)
    }

    private fun stepBullets(dt: Float) {
        var i = 0
        while (i < bn) {
            bage[i] += dt
            if (bturn[i] != 0f && bage[i] < 1.6f) {
                val a = bturn[i] * dt; val c = cos(a); val s = sin(a)
                val vx = bvx[i] * c - bvy[i] * s; bvy[i] = bvx[i] * s + bvy[i] * c; bvx[i] = vx
            }
            if (baccel[i] != 0f) {
                val v = sqrt(bvx[i] * bvx[i] + bvy[i] * bvy[i])
                val nv = (v + baccel[i] * dt).coerceIn(26f, 330f)
                if (v > 1f) { bvx[i] *= nv / v; bvy[i] *= nv / v }
            }
            bx[i] += bvx[i] * dt; by[i] += bvy[i] * dt
            if (bsplit[i] > 0f && bage[i] >= bsplit[i]) {
                val x = bx[i]; val y = by[i]
                removeBullet(i); boom(x, y, 7f)
                ringOf(x, y, dense(10), 78f, B_PINK, rnd.nextFloat())
                continue
            }
            if (bx[i] < -14f || bx[i] > W + 14f || by[i] < -14f || by[i] > h + 14f) { removeBullet(i); continue }
            if (alive) {
                val dx = bx[i] - px; val dy = by[i] - py; val d2 = dx * dx + dy * dy
                val r = B_RADIUS[bkind[i]] + HIT_R
                if (d2 < r * r) { if (invuln <= 0f) { removeBullet(i); playerHit(); continue } }
                else if (!bgrazed[i] && d2 < GRAZE_R * GRAZE_R && invuln <= 0f) {
                    bgrazed[i] = true; grazes++
                    addScore(20 * mult); charge(1f / 36f)
                    spark(px + dx * .5f, py + dy * .5f, SfPal.WHITE, 2)
                    out.sfx(Sfx.GRAZE)
                }
            }
            i++
        }
    }

    private fun charge(amount: Float) {
        if (bombs >= MAX_BOMBS) { gauge = 0f; return }
        gauge += amount
        if (gauge >= 1f) { gauge = 0f; bombs++; out.sfx(Sfx.EXTEND); pop(px, py - 20f, out.text(SfText.POP_BOMB), SfPal.VIOLET) }
    }

    private fun stepBeams(dt: Float) {
        var i = 0
        while (i < beams.size) {
            val b = beams[i]
            b.owner?.let { if (it.dead) b.life = 0f else { b.x = it.x + b.dx; b.y = it.y + it.hh } }
            if (b.warn > 0f) { b.warn -= dt; if (b.warn <= 0f) { out.sfx(Sfx.BEAM); shake = max(shake, 2f) } }
            else {
                b.life -= dt
                if (alive && invuln <= 0f && abs(px - b.x) < b.half + HIT_R && py > b.y) playerHit()
            }
            if (b.life <= 0f) beams.removeAt(i) else i++
        }
    }

    // ═══ Objets ═══════════════════════════════════════════════════════════════════════════════

    fun drop(type: Int, x: Float, y: Float): Pickup {
        val p = Pickup(type, x.coerceIn(10f, W - 10f), y, (rnd.nextFloat() - .5f) * 40f, if (type == P_MEDAL) -50f - rnd.nextFloat() * 40f else -30f)
        pickups.add(p); return p
    }

    private fun stepPickups(dt: Float) {
        var i = 0
        while (i < pickups.size) {
            val p = pickups[i]
            p.t += dt
            val dx = px - p.x; val dy = py - p.y; val d = sqrt(dx * dx + dy * dy)
            // Les médailles viennent d'elles-mêmes quand on passe près, ou toutes à la fin d'une mission.
            if (alive && (p.pull || d < 46f || status == Status.CLEARED)) {
                p.pull = true
                val v = 330f / max(d, 1f)
                p.x += dx * v * dt; p.y += dy * v * dt
            } else {
                p.vy = min(p.vy + 110f * dt, if (p.type == P_MEDAL) 62f else 38f)
                p.vx *= 1f - 1.5f * dt
                p.x += p.vx * dt; p.y += p.vy * dt
                if (p.x < 8f || p.x > W - 8f) p.vx = -p.vx
            }
            var gone = false
            if (alive && d < 13f) { collect(p); gone = true }
            else if (p.y > h + 12f) { gone = true; if (p.type == P_POD) { objectiveLost++; script.objectiveChanged() } }
            if (gone) pickups.removeAt(i) else i++
        }
    }

    private fun collect(p: Pickup) {
        when (p.type) {
            P_MEDAL -> { medals++; addScore(100 * mult); charge(1f / 110f); out.sfx(Sfx.MEDAL) }
            P_POW -> {
                // Toute capsule renforce l'arme ; sa couleur décide seulement de laquelle on repart avec.
                if (power < 5) power++ else addScore(3000)
                weapon = powType(p)
                pop(p.x, p.y, out.text(WEAPON_NAMES[weapon]), POW_COLORS[weapon]); out.sfx(Sfx.POWER)
            }
            P_BOMB -> { if (bombs < MAX_BOMBS) bombs++ else addScore(3000); out.sfx(Sfx.PICK) }
            P_LIFE -> { lives++; out.sfx(Sfx.EXTEND); pop(p.x, p.y, out.text(SfText.POP_LIFE), SfPal.LIME) }
            P_OPTION -> { if (options < 2) { options++; optX[options - 1] = px; optY[options - 1] = py } else addScore(3000); out.sfx(Sfx.POWER) }
            P_POD -> { objectiveDone++; addScore(1500); out.sfx(Sfx.PICK); pop(p.x, p.y, out.text(SfText.POP_RESCUED), SfPal.AQUA); script.objectiveChanged() }
        }
    }

    /** La capsule d'arme change de couleur toutes les deux secondes et demie : on choisit en attendant. */
    private fun powType(p: Pickup) = ((p.t / 2.5f).toInt() + (p.x.toInt() and 1)) % 3

    fun addScore(points: Int) {
        score += points
        if (score >= nextExtend) { nextExtend += EXTEND_EVERY; lives++; out.sfx(Sfx.EXTEND); pop(px, py - 20f, out.text(SfText.POP_LIFE), SfPal.LIME) }
    }

    // ═══ Effets ═══════════════════════════════════════════════════════════════════════════════

    fun boom(x: Float, y: Float, r: Float) { if (booms.size < 60) booms.add(Boom(x, y, r, .28f + r * .012f)) }

    fun pop(x: Float, y: Float, text: String, color: Int) { if (pops.size < 10) pops.add(Pop(x, y, text, color)) }

    fun spark(x: Float, y: Float, color: Int, n: Int) = repeat(n) { particle(x, y, (rnd.nextFloat() - .5f) * 90f, (rnd.nextFloat() - .5f) * 90f, .12f + rnd.nextFloat() * .15f, color) }

    fun debris(x: Float, y: Float, n: Int, color: Int) = repeat(n) {
        val a = rnd.nextFloat() * 6.283f; val v = 30f + rnd.nextFloat() * 150f
        particle(x, y, cos(a) * v, sin(a) * v, .25f + rnd.nextFloat() * .45f, if (it % 3 == 0) SfPal.CREAM else color)
    }

    fun particle(x: Float, y: Float, vx: Float, vy: Float, life: Float, color: Int) {
        if (pn >= MAXP) return
        partX[pn] = x; partY[pn] = y; partVx[pn] = vx; partVy[pn] = vy; partT[pn] = life; partC[pn] = color; pn++
    }

    private fun stepEffects(dt: Float) {
        var i = 0
        while (i < pn) {
            partT[i] -= dt
            if (partT[i] <= 0f) { pn--; partX[i] = partX[pn]; partY[i] = partY[pn]; partVx[i] = partVx[pn]; partVy[i] = partVy[pn]; partT[i] = partT[pn]; partC[i] = partC[pn] }
            else { partX[i] += partVx[i] * dt; partY[i] += partVy[i] * dt; partVx[i] *= 1f - 2.2f * dt; partVy[i] *= 1f - 2.2f * dt; i++ }
        }
        booms.removeAll { it.t += dt; it.t >= it.life }
        pops.removeAll { it.t += dt; it.y -= 22f * dt; it.t >= .9f }
    }

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    fun draw(s: SfScreen) {
        back.draw(s)
        for (k in 0 until enemies.size) { val e = enemies[k]; if (e.kind.ground) e.draw(this, s) }
        for (k in 0 until pickups.size) drawPickup(s, pickups[k])
        for (k in 0 until enemies.size) { val e = enemies[k]; if (!e.kind.ground) e.draw(this, s) }
        for (i in 0 until sn) when (stype[i]) {
            0 -> s.blitC(art.shotVulcan, sx[i], sy[i])
            1 -> s.blitC(art.shotLaser, sx[i], sy[i])
            else -> s.blitC(art.missile[SfArt.dir16(svx[i], svy[i])], sx[i], sy[i])
        }
        drawPlayer(s)
        for (k in 0 until booms.size) { val b = booms[k]; SfArt.explosion(s, b.x, b.y, b.r, b.t / b.life) }
        for (i in 0 until pn) {
            val x = partX[i].roundToInt(); val y = partY[i].roundToInt()
            s.px(x, y, partC[i]); if (partT[i] > .2f) s.px(x + 1, y, partC[i])
        }
        for (b in beams) drawBeam(s, b)
        val frame = ((time * 9f).toInt() and 1)
        for (i in 0 until bn) {
            val k = bkind[i]
            if (k == B_NEEDLE) s.blitC(art.needle[SfArt.dir16(bvx[i], bvy[i])], bx[i], by[i])
            else s.blitC(art.orbs[k][frame], bx[i], by[i])
        }
        if (bombT > 0f) {
            val r = (1.15f - bombT) * 560f
            s.ring(bombX, bombY, r, SfPal.WHITE); s.ring(bombX, bombY, r - 3f, SfPal.CYAN); s.ring(bombX, bombY, r - 7f, SfPal.SKY, true)
        }
        for (p in pops) s.text(font, p.text, p.x.roundToInt(), p.y.roundToInt(), if ((p.t * 16).toInt() and 1 == 0) p.color else SfPal.WHITE, 1, 1, SfPal.BLACK)
        if (flash > 0f) s.shade(0, 0, W, h, SfPal.WHITE, if (flash > .1f) 3 else 1)
        drawHud(s)
    }

    private fun drawPlayer(s: SfScreen) {
        if (!alive) return
        val blink = invuln > 0f && status == Status.PLAYING && ((time * 14f).toInt() and 1) == 0
        for (k in 0 until options) s.blitC(art.option, optX[k], optY[k])
        if (blink) return
        val x = px.roundToInt(); val y = py.roundToInt()
        val f = art.flame[(time * 30f).toInt() and 1]
        val ship = art.shipAt(power, time)
        val fy = y + (ship.h + 1) / 2 - 1
        s.blit(f, x - 5, fy); s.blit(f, x + 3, fy)
        // Les nacelles des plus gros niveaux ont leurs propres réacteurs.
        val o = art.pods(power)
        if (o > 0) { val g = art.flame[(time * 30f).toInt() + 1 and 1]; s.blit(g, x - o - 1, fy + 1); s.blit(g, x + o - 1, fy + 1) }
        s.blitC(ship, px, py)
        // Le point vulnérable : tout le reste du vaisseau traverse les balles.
        val core = if ((time * 8f).toInt() and 1 == 0) SfPal.WHITE else SfPal.PINK
        s.rect(x - 1, y - 1, 3, 3, SfPal.RED); s.px(x, y, core)
    }

    private fun drawPickup(s: SfScreen, p: Pickup) {
        val x = p.x; val y = p.y
        // Tout ce qui se ramasse (hors cristaux) porte quatre équerres blanches qui battent : aucune balle n'en a.
        if (p.type != P_MEDAL) {
            val ix = x.roundToInt(); val iy = y.roundToInt()
            val r = 10 + ((p.t * 3f).toInt() and 1); val c = if ((p.t * 6f).toInt() and 1 == 0) SfPal.WHITE else SfPal.AQUA
            var q = 0
            while (q < 4) {
                val sx = if (q and 1 == 0) -1 else 1; val sy = if (q < 2) -1 else 1
                s.rect(ix + sx * r - (if (sx > 0) 2 else 0), iy + sy * r, 3, 1, c); s.rect(ix + sx * r, iy + sy * r - (if (sy > 0) 2 else 0), 1, 3, c)
                q++
            }
        }
        when (p.type) {
            P_MEDAL -> s.blitC(art.medal[if ((p.t * 6f).toInt() and 3 == 3) 1 else 0], x, y)
            P_POW -> { val t = powType(p); s.blitC(art.pow[t], x, y + sin(p.t * 5f) * 1.5f, if (p.t % 2.5f > 2.2f) SfPal.WHITE else 0) }
            P_BOMB -> s.blitC(art.itemBomb, x, y)
            P_LIFE -> s.blitC(art.itemLife, x, y)
            P_OPTION -> s.blitC(art.itemOption, x, y)
            P_POD -> { s.blitC(art.pod, x, y); if ((p.t * 4f).toInt() and 1 == 0) s.ring(x, y, 11f, SfPal.AQUA, true) }
        }
    }

    private fun drawBeam(s: SfScreen, b: SfBeam) {
        val x = b.x.roundToInt(); val y0 = b.y.roundToInt().coerceAtLeast(0); val half = b.half.toInt()
        if (b.warn > 0f) {
            // Annonce : un trait pointillé qui clignote de plus en plus vite.
            if ((b.warn * (if (b.warn < .3f) 24f else 10f)).toInt() and 1 == 0)
                for (y in y0 until h step 4) { s.px(x - half, y, SfPal.RED); s.px(x + half, y, SfPal.RED); if (y % 16 == 0) s.px(x, y, SfPal.MAROON) }
        } else {
            val thin = b.life < .1f
            val hw = if (thin) half / 2 else half
            s.rect(x - hw, y0, hw * 2 + 1, h - y0, SfPal.SKY)
            s.rect(x - hw + 1, y0, hw * 2 - 1, h - y0, SfPal.CYAN)
            s.rect(x - hw / 2, y0, hw + 1, h - y0, SfPal.WHITE)
        }
    }

    private fun drawHud(s: SfScreen) {
        s.number(font, score, 8, 6, 6, SfPal.WHITE, SfPal.BLACK)
        if (mult > 1) s.text(font, MULT[mult], 60, 18, if (chainT < .7f && (time * 10).toInt() and 1 == 0) SfPal.ORANGE else SfPal.YELLOW, 0, 1, SfPal.BLACK)
        for (k in 0 until min(lives, 6)) s.blit(art.iconLife, W - 30 - k * 9, 6)
        // La ligne d'objectif n'est recomposée que lorsqu'un de ses chiffres change.
        val key = when (mission.objective) {
            SfObjective.TIMED -> (mission.total - time).toInt()
            SfObjective.DEFEND -> if (formation.running) formation.alive else -2
            else -> objectiveDone
        }
        if (key != hudKey) { hudKey = key; hudText = mission.objective.hud(this) }
        hudText?.let { s.text(font, it, W / 2, 6, SfPal.AQUA, 1, 1, SfPal.BLACK) }
        boss?.let { b ->
            val bw = 200; val x0 = (W - bw) / 2; val y0 = 34
            s.rect(x0 - 1, y0 - 1, bw + 2, 6, SfPal.BLACK)
            s.rect(x0, y0, bw, 4, SfPal.MAROON)
            s.rect(x0, y0, (bw * (b.hp / b.maxHp).coerceIn(0f, 1f)).toInt(), 4, if (b.flash > 0f) SfPal.WHITE else SfPal.FLAME)
            b.brain?.let { br -> for (cut in br.cuts) s.rect(x0 + (bw * cut).toInt(), y0 - 1, 1, 6, SfPal.CREAM) }
        }
        // Tout l'affichage tient en haut : en bas, la main du joueur le cacherait.
        // À gauche sous le score : les bombes en réserve, et la jauge de frôlement qui en prépare une autre.
        for (k in 0 until MAX_BOMBS) if (k < bombs) s.blit(art.iconBomb, 6 + k * 9, 18) else s.rect(8 + k * 9, 21, 3, 2, SfPal.STEEL)
        s.rect(5, 27, 46, 4, SfPal.BLACK); s.rect(6, 28, 44, 2, SfPal.NAVY); s.rect(6, 28, (44 * gauge).toInt(), 2, SfPal.VIOLET)
        // À droite sous les vies : le niveau de l'arme, de 1 à 5, dans sa couleur.
        val wx = W - 6 - 5 * 7
        s.rect(wx - 1, 17, 36, 9, SfPal.BLACK)
        for (k in 0 until 5) s.rect(wx + k * 7, 18, 6, 7, if (k < power) POW_COLORS[weapon] else SfPal.NAVY)
        banner?.let {
            val blinkOff = bannerWarn && (time * 6f).toInt() and 1 == 0
            if (!blinkOff) s.text(font, it, W / 2, h / 3, if (bannerWarn) SfPal.FLAME else SfPal.WHITE, 1, if (bannerWarn) 2 else 1, SfPal.BLACK)
        }
    }

    companion object {
        const val W = 360
        const val RANK_S = 88f; const val RANK_A = 68f; const val RANK_B = 45f
        const val MAXB = 900; const val MAXS = 200; const val MAXP = 500
        const val HIT_R = 1.6f
        const val GRAZE_R = 15f
        const val CHAIN_TIME = 2.6f
        const val MAX_BOMBS = 5
        const val EXTEND_EVERY = 400_000
        const val RAD = (PI / 180.0).toFloat()

        // Familles de balles : rose (visée), orange (anneaux), bleu (grosse), vert, violet, aiguille.
        const val B_PINK = 0; const val B_ORANGE = 1; const val B_BIG = 2; const val B_GREEN = 3; const val B_VIOLET = 4; const val B_NEEDLE = 5
        val B_RADIUS = floatArrayOf(2f, 3f, 4.6f, 2f, 3f, 1.8f)

        const val P_MEDAL = 0; const val P_POW = 1; const val P_BOMB = 2; const val P_LIFE = 3; const val P_OPTION = 4; const val P_POD = 5

        private val VULCAN = arrayOf(floatArrayOf(0f), floatArrayOf(-5f, 0f, 5f), floatArrayOf(-8f, -2.5f, 2.5f, 8f),
            floatArrayOf(-13f, -6f, 0f, 6f, 13f), floatArrayOf(-18f, -11f, -5f, 0f, 5f, 11f, 18f))
        // Dégâts par seconde visés, toutes balles au but : environ 20 au niveau 1, 45 au niveau 5.
        private val VULCAN_DMG = floatArrayOf(1f, .85f, .75f, .7f, .62f)
        private val LASER = floatArrayOf(1.6f, 2f, 2f, 2.3f, 2.4f)
        private val LASER_SIDE = floatArrayOf(0f, 0f, .35f, .45f, .6f)
        private val MISSILES = intArrayOf(2, 2, 4, 4, 6)
        private val MISSILE_DMG = floatArrayOf(1.5f, 2.2f, 1.4f, 1.8f, 1.5f)
        private val MULT = Array(9) { "×$it" }
        val POW_COLORS = intArrayOf(SfPal.ORANGE, SfPal.SKY, SfPal.LIME)
        val WEAPON_NAMES = arrayOf(SfText.WEAPON_VULCAN, SfText.WEAPON_LASER, SfText.WEAPON_HOMING)
    }
}

/** Un rayon vertical : il s'annonce par un pointillé, puis frappe tout ce qui est dessous. */
class SfBeam(var x: Float, var y: Float, val half: Float, var warn: Float, var life: Float, val owner: SfEnemy? = null, val dx: Float = 0f)
