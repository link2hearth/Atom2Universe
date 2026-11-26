package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxVfx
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

enum class Sfx { SHOT, HIT, BOOM_S, BOOM_M, BOOM_L, PICK, POWER, MEDAL, GRAZE, BOMB, DIE, WARN, BEAM, UI, START, CLEAR, FAIL, EXTEND, CANCEL, BACK,
    CHARGE, ZAP, SQUAD, NOVA, TINK }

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
class SfWorld(val art: SfArt, private val font: PxFont, val out: SfOut, val level: SfLevel, val mission: SfMission,
              height: Int, seed: Int, carry: SfCarry? = null) {

    enum class Status { PLAYING, CLEARED, FAILED }

    var h = height; private set
    val rnd = Random(seed)
    init { art.faction = SfArt.MISSION_FACTIONS[mission.index % SfArt.MISSION_FACTIONS.size]; art.mission = mission.index }
    val back = SfBackdrop(mission.scene, W, seed, art)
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
    /** Le roulis du vaisseau, de -1 (virage à gauche) à 1 (virage à droite) : il suit la vitesse sur le côté. */
    private var roll = 0f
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
    /** Angle des lames en orbite, et leur temps de repos après avoir tranché une balle. */
    private var bladeA = 0f
    private val bladeCd = FloatArray(6)
    private var chargeT = 0f
    private var zapT = 0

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
    /** Escadrilles abattues jusqu'au dernier appareil. */
    var squads = 0; private set
    /** Boss vaincus (le Boss Rush les compte). */
    var bossesDown = 0; private set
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
    private val sdmg = FloatArray(MAXS); private val stype = IntArray(MAXS); private val sage = FloatArray(MAXS)
    /** Un réglage propre au tir : couleur d'un éclat, arme d'un drone, demi-largeur de départ d'une onde. */
    private val sval = FloatArray(MAXS)
    /** Les deux derniers ennemis traversés par une onde : elle ne frappe chacun qu'une fois. */
    private val shitA = IntArray(MAXS); private val shitB = IntArray(MAXS)
    private var sn = 0

    // ── Balles ennemies ───────────────────────────────────────────────────────────────────────
    val bx = FloatArray(MAXB); val by = FloatArray(MAXB); val bvx = FloatArray(MAXB); val bvy = FloatArray(MAXB)
    private val bturn = FloatArray(MAXB); private val baccel = FloatArray(MAXB); private val bage = FloatArray(MAXB)
    private val bsplit = FloatArray(MAXB); val bkind = IntArray(MAXB); private val bgrazed = BooleanArray(MAXB)
    var bn = 0; private set

    val enemies = ArrayList<SfEnemy>()
    val beams = ArrayList<SfBeam>()
    val pickups = ArrayList<Pickup>()
    /**
     * Les effets dessinés en code (games/pixel/PxVfx) : les explosions, les éclairs de l'arme Étincelle, la nova, la
     * fin d'un boss, les capsules ramassées. Ils passent sous les balles ennemies, qui restent toujours lisibles.
     */
    private val vfx = PxVfx(48)
    private val pops = ArrayList<Pop>()
    private val later = ArrayList<Later>()
    private val rings = ArrayList<Ring>()
    private val groups = ArrayList<Group>()
    private var nextId = 1
    private val partX = FloatArray(MAXP); private val partY = FloatArray(MAXP); private val partVx = FloatArray(MAXP)
    private val partVy = FloatArray(MAXP); private val partT = FloatArray(MAXP); private val partC = IntArray(MAXP); private var pn = 0

    var boss: SfEnemy? = null
    val script = SfScript(this, mission)
    val formation = SfFormation(this)

    class Pickup(val type: Int, var x: Float, var y: Float, var vx: Float, var vy: Float) { var t = 0f; var pull = false; var value = 0 }
    private class Pop(val x: Float, var y: Float, val text: String, val color: Int) { var t = 0f }
    private class Later(var t: Float, val f: () -> Unit)
    /** Un arc électrique entre deux points, le temps d'un éclair. */
    /** Une onde circulaire : explosion de nova, escadrille abattue. */
    private class Ring(val x: Float, val y: Float, val r: Float, val color: Int, val life: Float) { var t = 0f }
    /** Une escadrille : abattue en entier, elle lâche la gemme [gem] (-1 : rien qu'un bonus). */
    class Group(val size: Int, val gem: Int) { var left = size; var broken = false }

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
        chargeT -= dt
        if (bannerT > 0f) { bannerT -= dt; if (bannerT <= 0f) banner = null }
        var i = 0
        while (i < later.size) { val l = later[i]; l.t -= dt; if (l.t <= 0f) { later.removeAt(i); l.f() } else i++ }
        if (status == Status.PLAYING) script.update(dt)
        back.boss(script.bossFight)
        formation.update(dt)
        stepPlayer(dt)
        stepShots(dt)
        stepEnemies(dt)
        stepBullets(dt)
        stepBeams(dt)
        stepPickups(dt)
        stepEffects(dt)
        if (chainT > 0f) { chainT -= dt; if (chainT <= 0f) chain = 0 }
        stepMusicLevel(dt)
    }

    /**
     * L'intensité de la musique, de 0 (calme) à 3 (déluge) : la charge de l'écran (ennemis, et balles à raison de huit
     * pour un ennemi) comparée à celle des trente dernières secondes, pour que chaque mission ait ses creux et ses
     * sommets ; face au boss, jamais moins de 1, ni de 2 une fois qu'il est à moitié abattu. Elle monte aussitôt et retombe en quelques secondes.
     */
    var musicLevel = 0; private set
    private var heat = 0f
    private var usual = 4f

    private fun stepMusicLevel(dt: Float) {
        var foes = 0
        for (e in enemies) if (!e.dead) foes++
        val load = foes + bn / 8f
        heat = max(load, heat - dt * HEAT_FALL)
        usual += (load - usual) * min(1f, dt / HEAT_MEMORY)
        val r = heat / max(usual, HEAT_FLOOR)
        val level = when {
            r >= HEAT_3 -> 3
            r >= HEAT_2 -> 2
            r >= HEAT_1 -> 1
            else -> 0
        }
        val b = boss
        musicLevel = if (!script.bossFight) level else max(level, if (b != null && b.hp < b.maxHp * .5f) 2 else 1)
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
            moveX = 0f; moveY = 0f; bombAsked = false; roll = 0f
            if (status == Status.PLAYING) {
                respawn -= dt
                if (respawn <= 0f) { alive = true; invuln = 2.6f; px = W / 2f; py = h - 80f; optX.fill(px); optY.fill(py) }
            }
            return
        }
        val oldX = px
        px = (px + moveX).coerceIn(9f, W - 9f); py = (py + moveY).coerceIn(44f, h - 16f)
        moveX = 0f; moveY = 0f
        if (dt > 0f) roll += (((px - oldX) / dt / ROLL_SPEED).coerceIn(-1f, 1f) - roll) * min(1f, dt * 9f)
        invuln = max(0f, invuln - dt)
        if (bombT > 0f) stepBomb(dt)
        if (bombAsked) { bombAsked = false; if (status == Status.PLAYING) useBomb(false) }
        for (k in 0 until options) {
            val tx = px + if (k == 0) -22f else 22f; val ty = py + 8f
            optX[k] += (tx - optX[k]) * min(1f, dt * 9f); optY[k] += (ty - optY[k]) * min(1f, dt * 9f)
        }
        if (status != Status.PLAYING) return
        if (weapon == W_BLADE) stepBlades(dt)
        fireT -= dt; missileT -= dt; optionT -= dt
        if (fireT <= 0f) fire()
        if (optionT <= 0f && options > 0) {
            optionT = .13f
            for (k in 0 until options) shot(optX[k], optY[k] - 6f, 0f, -520f, .6f, T_OPTION, weapon.toFloat())
        }
    }

    private fun fire() {
        out.sfx(if (weapon == W_SPARK) Sfx.ZAP else Sfx.SHOT)
        val p = power - 1
        when (weapon) {
            W_VULCAN -> {
                fireT = .1f
                val angles = VULCAN[p]; val d = VULCAN_DMG[p]
                if (power == 1) { shot(px - 4f, py - 10f, 0f, -540f, d, T_VULCAN); shot(px + 4f, py - 10f, 0f, -540f, d, T_VULCAN) }
                else for (a in angles) shot(px + a * .45f, py - 10f, sin(a * RAD) * 540f, -cos(a * RAD) * 540f, d, T_VULCAN)
            }
            W_LASER -> {
                fireT = .08f
                shot(px, py - 14f, 0f, -720f, LASER[p], T_LASER)
                if (power >= 3) { val d = LASER_SIDE[p]; shot(px - 9f, py - 4f, 0f, -720f, d, T_VULCAN); shot(px + 9f, py - 4f, 0f, -720f, d, T_VULCAN) }
            }
            W_HOMING -> {
                fireT = .09f
                shot(px - 3f, py - 10f, 0f, -540f, .4f, T_VULCAN); shot(px + 3f, py - 10f, 0f, -540f, .4f, T_VULCAN)
                if (missileT <= 0f) {
                    missileT = .3f
                    val n = MISSILES[p]
                    for (k in 0 until n) {
                        val side = if (k % 2 == 0) -1f else 1f
                        val a = (28f + (k / 2) * 26f) * RAD * side
                        shot(px + side * 6f, py - 4f, sin(a) * 230f, -cos(a) * 230f, MISSILE_DMG[p], T_MISSILE)
                    }
                }
            }
            W_WAVE -> {
                fireT = .17f
                for (a in WAVE_ARCS[p]) shot(px + a * .3f, py - 12f, sin(a * RAD) * 380f, -cos(a * RAD) * 380f, WAVE_DMG[p], T_WAVE, 3f + power)
            }
            W_SPARK -> { fireT = .11f; zap() }
            W_PRISM -> { fireT = .16f; shot(px, py - 12f, 0f, -600f, 1.4f, T_PRISM) }
            W_NOVA -> {
                fireT = .32f
                for (a in NOVA_ANGLES[p]) shot(px, py - 10f, sin(a * RAD) * 380f, -cos(a * RAD) * 380f, 0f, T_NOVA)
            }
            else -> {
                fireT = .11f
                val n = BLADE_SHOTS[p]
                for (k in 0 until n) shot(px + (k - (n - 1) / 2f) * 5f, py - 10f, 0f, -560f, .7f, T_VULCAN)
            }
        }
    }

    private fun shot(x: Float, y: Float, vx: Float, vy: Float, dmg: Float, type: Int, v: Float = 0f) {
        if (sn >= MAXS) return
        sx[sn] = x; sy[sn] = y; svx[sn] = vx; svy[sn] = vy; sdmg[sn] = dmg; stype[sn] = type; sage[sn] = 0f; sval[sn] = v
        shitA[sn] = 0; shitB[sn] = 0; sn++
    }

    private fun removeShot(i: Int) {
        sn--
        sx[i] = sx[sn]; sy[i] = sy[sn]; svx[i] = svx[sn]; svy[i] = svy[sn]; sdmg[i] = sdmg[sn]; stype[i] = stype[sn]
        sage[i] = sage[sn]; sval[i] = sval[sn]; shitA[i] = shitA[sn]; shitB[i] = shitB[sn]
    }

    /** La foudre : un arc saute sur l'ennemi le plus proche devant, puis de proche en proche. */
    private fun zap() {
        val n = power + 1
        val dmg = 2f + .3f * (power - 1)
        var best: SfEnemy? = null; var bd = 1e9f
        for (e in enemies) {
            if (e.dead || e.y < -e.hh || e.y > py - 8f) continue
            if (abs(e.x - px) > 34f + (py - e.y) * .45f) continue
            val d = (e.x - px) * (e.x - px) + (e.y - py) * (e.y - py)
            if (d < bd) { bd = d; best = e }
        }
        if (best == null) {
            // Personne en vue : deux étincelles droit devant, pour ne jamais tirer à vide.
            shot(px - 3f, py - 10f, 0f, -560f, .6f, T_VULCAN); shot(px + 3f, py - 10f, 0f, -560f, .6f, T_VULCAN)
            return
        }
        var fx = px; var fy = py - 8f
        val hit = ArrayList<SfEnemy>(n)
        var e: SfEnemy = best
        for (k in 0 until n) {
            hit.add(e)
            vfx.bolt(fx, fy, e.x, e.y, PxVfx.ZAP, .8f)
            hurt(e, if (k == 0) dmg else dmg * .8f)
            if ((zapT++ and 3) == 0) spark(e.x, e.y, PxPal.CYAN, 2)
            fx = e.x; fy = e.y
            var next: SfEnemy? = null; var nd = 90f * 90f
            for (o in enemies) {
                if (o.dead || o.y < -o.hh || o in hit) continue
                val d = (o.x - fx) * (o.x - fx) + (o.y - fy) * (o.y - fy)
                if (d < nd) { nd = d; next = o }
            }
            e = next ?: break
        }
    }

    /** Les lames tournent autour du vaisseau : elles taillent les ennemis et tranchent les balles. */
    private fun stepBlades(dt: Float) {
        bladeA += dt * 5.5f
        val n = BLADE_N[power - 1]; val r = BLADE_R[power - 1]
        for (k in 0 until n) {
            val a = bladeA + k * 6.2831855f / n
            val x = px + cos(a) * r; val y = py + sin(a) * r * .9f
            for (q in 0 until enemies.size) {
                val e = enemies[q]
                if (e.dead || e.y < -e.hh) continue
                if (abs(e.x - x) < e.hw + 4f && abs(e.y - y) < e.hh + 4f) { hurt(e, 60f * dt); if (rnd.nextInt(8) == 0) spark(x, y, PxPal.WHITE, 1) }
            }
            bladeCd[k] -= dt
            if (bladeCd[k] > 0f) continue
            var i = 0
            while (i < bn) {
                val dx = bx[i] - x; val dy = by[i] - y; val rr = B_RADIUS[bkind[i]] + 4f
                if (dx * dx + dy * dy < rr * rr) { spark(bx[i], by[i], PxPal.WHITE, 2); removeBullet(i); bladeCd[k] = .28f; addScore(10); out.sfx(Sfx.TINK); break }
                i++
            }
        }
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
            if (dx * dx + dy * dy < r * r) { spark(bx[i], by[i], PxPal.CYAN, 1); removeBullet(i) } else i++
        }
        beams.clear()
        for (k in 0 until enemies.size) { val e = enemies[k]; if (!e.dead && e.y > -10f) { hurt(e, 60f * dt); e.fenceOn = false } }
    }

    /** Touché par un rayon, une barrière ou une balle. */
    fun hitPlayer() = playerHit()

    private fun playerHit() {
        if (!alive || invuln > 0f || status != Status.PLAYING) return
        if (level.autoBomb && useBomb(true)) { say(out.text(SfText.AUTO_BOMB), false, 1.2f); return }
        alive = false; respawn = 1.1f; deaths++; chain = 0
        boom(px, py, 22f); debris(px, py, 26, PxPal.CYAN); debris(px, py, 14, PxPal.WHITE)
        vfx.nova(px, py, PxVfx.ZAP, 1.8f)
        shake = 7f; freeze = .12f
        out.sfx(Sfx.DIE)
        cancelBullets(false)
        power = max(1, power - 1); options = max(0, options - 1)
        bombs = max(bombs, 2)
        lives--
        if (lives < 0) { lives = 0; fail(SfText.FAIL_SHIP) }
    }

    // ═══ Tirs du joueur ═══════════════════════════════════════════════════════════════════════

    private fun waveHalf(i: Int) = min(sval[i] + sage[i] * 46f, 6f + sval[i] * 1.6f)

    private fun stepShots(dt: Float) {
        var i = 0
        while (i < sn) {
            sage[i] += dt
            when (stype[i]) {
                T_MISSILE -> steerMissile(i, dt)
                T_PRISM -> if (sage[i] >= .2f) { val x = sx[i]; val y = sy[i]; removeShot(i); prismBurst(x, y); continue }
                // La nova file droit et éclate au contact, ou d'elle-même au bout de sa course.
                T_NOVA -> if (sage[i] >= 1.25f) { val x = sx[i]; val y = sy[i]; removeShot(i); detonate(x, y); continue }
            }
            sx[i] += svx[i] * dt; sy[i] += svy[i] * dt
            var gone = sy[i] < -16f || sy[i] > h + 16f || sx[i] < -16f || sx[i] > W + 16f
            var struck = false
            if (!gone) {
                val type = stype[i]
                val reach = if (type == T_WAVE) waveHalf(i) else if (type == T_NOVA) 7f else 2f
                for (k in 0 until enemies.size) {
                    val e = enemies[k]
                    if (e.dead || e.y < -e.hh) continue
                    if (abs(sx[i] - e.x) >= e.hw + reach || abs(sy[i] - e.y) >= e.hh + 5f) continue
                    if (type == T_WAVE && (e.id == shitA[i] || e.id == shitB[i])) continue
                    if (type != T_NOVA && blocked(e, i)) { spark(sx[i], sy[i] - 2f, PxPal.PALE, 2); out.sfx(Sfx.TINK); gone = true; break }
                    struck = true
                    when (type) {
                        T_LASER -> {
                            val before = e.hp
                            hurt(e, sdmg[i])
                            // Le laser traverse ce qu'il détruit et garde le reste de sa force.
                            if (e.dead && sdmg[i] > before) sdmg[i] -= before else { gone = true; break }
                        }
                        T_WAVE -> {
                            // L'onde traverse : chaque ennemi la ralentit un peu, aucun ne l'arrête.
                            hurt(e, sdmg[i]); shitB[i] = shitA[i]; shitA[i] = e.id
                            sdmg[i] *= .75f; if (sdmg[i] < .5f) gone = true
                            break
                        }
                        T_PRISM, T_NOVA -> { if (type == T_PRISM) hurt(e, sdmg[i]); gone = true; break }
                        else -> {
                            hurt(e, sdmg[i])
                            if (type != T_MISSILE && (i + kills) % 3 == 0) spark(sx[i], e.y + e.hh * .6f, PxPal.CREAM, 1)
                            gone = true; break
                        }
                    }
                }
            }
            if (gone) {
                val type = stype[i]; val x = sx[i]; val y = sy[i]
                removeShot(i)
                if (struck && type == T_PRISM) prismBurst(x, y)
                if (struck && type == T_NOVA) detonate(x, y)
            } else i++
        }
    }

    /** Un porte-bouclier fermé arrête ce qui monte vers lui ; ce qui arrive de biais passe. */
    private fun blocked(e: SfEnemy, i: Int): Boolean =
        e.kind == EKind.SHIELDER && e.guard && svy[i] < 0f && sy[i] > e.y - 3f && abs(svx[i]) < -svy[i] * .8f

    /** Le prisme se brise en éventail d'éclats aux couleurs de l'arc-en-ciel. */
    private fun prismBurst(x: Float, y: Float) {
        val n = PRISM_N[power - 1]; val spread = PRISM_SPREAD[power - 1] * RAD
        for (k in 0 until n) {
            val a = -spread / 2 + spread * k / (n - 1)
            shot(x, y, sin(a) * 620f, -cos(a) * 620f, PRISM_DMG[power - 1], T_SHARD, (k * 7 / n).toFloat())
        }
        spark(x, y, PxPal.WHITE, 2)
    }

    /** La nova éclate : elle blesse tout ce qui est autour et dissout les balles proches. */
    private fun detonate(x: Float, y: Float) {
        val r = 16f + 3f * power
        val dmg = NOVA_BLAST[power - 1]
        for (k in 0 until enemies.size) {
            val e = enemies[k]
            if (!e.dead && abs(e.x - x) < r + e.hw && abs(e.y - y) < r + e.hh) hurt(e, dmg)
        }
        var i = 0; val rr = r * .9f
        while (i < bn) {
            val dx = bx[i] - x; val dy = by[i] - y
            if (dx * dx + dy * dy < rr * rr) { spark(bx[i], by[i], PxPal.YELLOW, 1); removeBullet(i); addScore(10) } else i++
        }
        rings.add(Ring(x, y, r, PxPal.YELLOW, .22f))
        vfx.nova(x, y, PxVfx.GOLD, r / 16f)
        out.sfx(Sfx.NOVA)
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
        e.id = nextId++
        enemies.add(e)
        if (kind.counts) spawned++
        return e
    }

    /** Une escadrille de [size] appareils ; rend son numéro, à donner à chacun par [join]. */
    fun group(size: Int, gem: Int): Int { groups.add(Group(size, gem)); return groups.size - 1 }

    fun join(e: SfEnemy, g: Int) { e.group = g; val gem = groups[g].gem; if (gem >= 0) e.tint = gem + 1 }

    /** Le serpent : une tête et ses anneaux sur la même trajectoire, à touche-touche. */
    fun serpent(path: Int, n: Int, mirror: Boolean, dur: Float, gem: Int) {
        val g = group(n + 1, gem)
        for (i in 0..n) after(i * .085f) {
            spawn(if (i == 0) EKind.SNAKE_HEAD else EKind.SNAKE, -60f, -60f).apply {
                move = SfEnemy.MV_PATH; a = path.toFloat(); b = dur; c = if (mirror) 1f else 0f; shooter = i == 0 || i % 4 == 0; join(this, g)
            }
        }
    }

    /** Deux pylônes reliés par une barrière qui s'allume et s'éteint en descendant. */
    fun fence(x0: Float, x1: Float, vy: Float = 26f) {
        val l = spawn(EKind.PYLON, x0, -12f).apply { move = SfEnemy.MV_FENCE; a = x0; b = 10f; this.vy = vy; c = 1f; fenceT = 1.9f }
        val r = spawn(EKind.PYLON, x1, -12f).apply { move = SfEnemy.MV_FENCE; a = x1; b = -10f; this.vy = vy }
        l.mate = r; r.mate = l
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
    fun escape(e: SfEnemy) {
        e.dead = true; e.kind.onEscape(this, e)
        if (e.group >= 0) {
            val g = groups[e.group]
            // L'escadrille est rompue : ses survivants perdent leur liseré, la gemme est perdue.
            if (!g.broken) { g.broken = true; for (o in enemies) if (o.group == e.group) o.tint = 0 }
        }
    }

    private fun kill(e: SfEnemy) {
        e.dead = true
        val k = e.kind
        if (k.counts) kills++
        chain++; chainT = CHAIN_TIME; bestChain = max(bestChain, chain)
        addScore(k.score * mult)
        boom(e.x, e.y, k.boom)
        debris(e.x, e.y, (k.boom * .6f).toInt(), PxPal.ORANGE)
        if (k.boom >= 24f) { shake = max(shake, 4f); freeze = .04f; after(.12f) { boom(e.x - 9f, e.y + 5f, k.boom * .6f) }; after(.22f) { boom(e.x + 8f, e.y - 6f, k.boom * .7f) } }
        out.sfx(if (k.boom >= 24f) Sfx.BOOM_L else if (k.boom >= 15f) Sfx.BOOM_M else Sfx.BOOM_S)
        repeat(k.medals) { drop(P_MEDAL, e.x + rnd.nextFloat() * e.hw * 2 - e.hw, e.y + rnd.nextFloat() * e.hh - e.hh / 2) }
        if (e.drop != 0) drop(e.drop, e.x, e.y)
        k.onKill(this, e)
        if (e.group >= 0) {
            val g = groups[e.group]
            g.left--
            if (g.left == 0 && !g.broken) squadDown(g, e)
        }
        if (e === boss) bossDown(e)
    }

    /** Le dernier appareil d'une escadrille complète tombe : bonus, et la gemme qu'elle portait. */
    private fun squadDown(g: Group, e: SfEnemy) {
        squads++
        addScore(g.size * 250 * mult)
        out.sfx(Sfx.SQUAD)
        rings.add(Ring(e.x, e.y, 30f, if (g.gem >= 0) POW_COLORS[g.gem] else PxPal.WHITE, .3f))
        pop(e.x, e.y - 14f, out.text(SfText.POP_SQUAD), if (g.gem >= 0) POW_COLORS[g.gem] else PxPal.WHITE)
        if (g.gem >= 0) drop(P_GEM, e.x, e.y).value = g.gem
        if (mission.objective == SfObjective.SQUADS) { objectiveDone++; script.objectiveChanged() }
    }

    private fun bossDown(e: SfEnemy) {
        boss = null
        bossesDown++
        cancelBullets(true)
        freeze = .25f; shake = 9f; flash = .2f
        for (n in 0 until 14) after(.15f * n) { boom(e.x + rnd.nextFloat() * e.hw * 2 - e.hw, e.y + rnd.nextFloat() * e.hh * 2 - e.hh, 14f + rnd.nextFloat() * 18f); shake = max(shake, 3f); out.sfx(Sfx.BOOM_M) }
        after(2.2f) { boom(e.x, e.y, 60f); vfx.nova(e.x, e.y, PxVfx.VOID, 4.5f); out.sfx(Sfx.BOOM_L); flash = .25f; shake = 10f; repeat(12) { drop(P_MEDAL, e.x + rnd.nextFloat() * 80 - 40, e.y + rnd.nextFloat() * 50 - 25) } }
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
            if (reward && i % 3 == 0 && pickups.size < 90) drop(P_MEDAL, bx[i], by[i]).pull = true else spark(bx[i], by[i], PxPal.CYAN, 1)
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
                val nv = (v + baccel[i] * dt).coerceIn(if (baccel[i] > 0f) 1f else 26f, 330f)
                if (v > .01f) { bvx[i] *= nv / v; bvy[i] *= nv / v }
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
                    spark(px + dx * .5f, py + dy * .5f, PxPal.WHITE, 2)
                    out.sfx(Sfx.GRAZE)
                }
            }
            i++
        }
    }

    private fun charge(amount: Float) {
        if (bombs >= MAX_BOMBS) { gauge = 0f; return }
        gauge += amount
        if (gauge >= 1f) { gauge = 0f; bombs++; out.sfx(Sfx.EXTEND); pop(px, py - 20f, out.text(SfText.POP_BOMB), PxPal.VIOLET) }
    }

    /** Un rayon vertical, annoncé par une bande rouge et un son de charge. */
    fun beam(x: Float, y: Float, half: Float, warn: Float, life: Float, owner: SfEnemy? = null, dx: Float = 0f) {
        beams.add(SfBeam(x, y, half, warn, life, owner, dx))
        charged()
    }

    /** Le son de charge d'un rayon ou d'une barrière ; plusieurs à la fois n'en font qu'un. */
    fun charged() { if (chargeT <= 0f) { chargeT = .25f; out.sfx(Sfx.CHARGE) } }

    private fun stepBeams(dt: Float) {
        var i = 0
        while (i < beams.size) {
            val b = beams[i]
            b.owner?.let { if (it.dead) b.life = 0f else { b.x = it.x + b.dx; b.y = it.y + it.hh } }
            if (b.warn > 0f) { b.warn -= dt; if (b.warn <= 0f) { out.sfx(Sfx.BEAM); shake = max(shake, 2f) } }
            else if (b.grow > 0f) b.grow -= dt
            else {
                b.life -= dt
                if (alive && invuln <= 0f && abs(px - b.x) < b.half + HIT_R && py > b.y) playerHit()
            }
            // Le coup reçu peut avoir vidé la liste (bombe de secours) : on reprend où elle en est.
            if (i >= beams.size || beams[i] !== b) continue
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
            // Une gemme d'arme, non : on la prend exprès, ou on la laisse filer.
            if (alive && (p.pull || (d < 46f && p.type != P_GEM) || status == Status.CLEARED)) {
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
        // Une capsule, une gemme, une vie ou un rescapé ramassés scintillent un instant (pas les médailles, trop nombreuses).
        when (p.type) {
            P_POW, P_GEM -> vfx.twinkle(p.x, p.y, PxVfx.tint(POW_COLORS[if (p.type == P_GEM) p.value else powType(p)]), .8f)
            P_LIFE -> vfx.twinkle(p.x, p.y, PxRamps.JADE, .8f)
            P_POD -> vfx.twinkle(p.x, p.y, PxRamps.TEAL, .8f)
        }
        when (p.type) {
            P_MEDAL -> { medals++; addScore(100 * mult); charge(1f / 110f); out.sfx(Sfx.MEDAL) }
            P_POW -> {
                // Toute capsule renforce l'arme ; sa couleur décide seulement de laquelle on repart avec.
                if (power < 5) power++ else addScore(3000)
                weapon = powType(p)
                pop(p.x, p.y, out.text(WEAPON_NAMES[weapon]), POW_COLORS[weapon]); out.sfx(Sfx.POWER)
            }
            P_GEM -> {
                // La gemme d'une escadrille : une autre arme, ou la même un cran plus forte.
                if (p.value == weapon) { if (power < 5) power++ else addScore(5000) } else weapon = p.value
                pop(p.x, p.y, out.text(WEAPON_NAMES[weapon]), POW_COLORS[weapon]); out.sfx(Sfx.POWER)
            }
            P_BOMB -> { if (bombs < MAX_BOMBS) bombs++ else addScore(3000); out.sfx(Sfx.PICK) }
            P_LIFE -> { lives++; out.sfx(Sfx.EXTEND); pop(p.x, p.y, out.text(SfText.POP_LIFE), PxPal.LIME) }
            P_OPTION -> { if (options < 2) { options++; optX[options - 1] = px; optY[options - 1] = py } else addScore(3000); out.sfx(Sfx.POWER) }
            P_POD -> { objectiveDone++; addScore(1500); out.sfx(Sfx.PICK); pop(p.x, p.y, out.text(SfText.POP_RESCUED), PxPal.AQUA); script.objectiveChanged() }
        }
    }

    /** La capsule d'arme change de couleur toutes les deux secondes et demie : on choisit en attendant. */
    private fun powType(p: Pickup) = ((p.t / 2.5f).toInt() + (p.x.toInt() and 1)) % 3

    fun addScore(points: Int) {
        score += points
        if (score >= nextExtend) { nextExtend += EXTEND_EVERY; lives++; out.sfx(Sfx.EXTEND); pop(px, py - 20f, out.text(SfText.POP_LIFE), PxPal.LIME) }
    }

    // ═══ Effets ═══════════════════════════════════════════════════════════════════════════════

    /** Une explosion de rayon [r] : une boule de feu dessinée en code, qui se ronge et part en fumée. */
    fun boom(x: Float, y: Float, r: Float) = vfx.blast(x, y, PxVfx.HOT, r / 11f)

    fun pop(x: Float, y: Float, text: String, color: Int) { if (pops.size < 10) pops.add(Pop(x, y, text, color)) }

    fun spark(x: Float, y: Float, color: Int, n: Int) = repeat(n) { particle(x, y, (rnd.nextFloat() - .5f) * 90f, (rnd.nextFloat() - .5f) * 90f, .12f + rnd.nextFloat() * .15f, color) }

    fun debris(x: Float, y: Float, n: Int, color: Int) = repeat(n) {
        val a = rnd.nextFloat() * 6.283f; val v = 30f + rnd.nextFloat() * 150f
        particle(x, y, cos(a) * v, sin(a) * v, .25f + rnd.nextFloat() * .45f, if (it % 3 == 0) PxPal.CREAM else color)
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
        vfx.update(dt)
        pops.removeAll { it.t += dt; it.y -= 22f * dt; it.t >= .9f }
        rings.removeAll { it.t += dt; it.t >= it.life }
    }

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    fun draw(s: PxScreen) {
        back.draw(s)
        for (k in 0 until enemies.size) { val e = enemies[k]; if (e.kind.ground) e.draw(this, s) }
        // L'annonce d'un rayon passe sous les ennemis et les balles : elle ne cache rien, mais se voit partout.
        for (b in beams) if (b.warn > 0f) drawBeamWarn(s, b)
        for (k in 0 until pickups.size) drawPickup(s, pickups[k])
        for (k in 0 until enemies.size) { val e = enemies[k]; if (!e.kind.ground) e.draw(this, s) }
        drawShots(s)
        drawPlayer(s)
        vfx.draw(s)
        for (r in rings) drawRing(s, r)
        for (i in 0 until pn) {
            val x = partX[i].roundToInt(); val y = partY[i].roundToInt()
            s.px(x, y, partC[i]); if (partT[i] > .2f) s.px(x + 1, y, partC[i])
        }
        for (b in beams) if (b.warn <= 0f) drawBeam(s, b)
        val frame = ((time * 9f).toInt() and 1)
        for (i in 0 until bn) {
            val k = bkind[i]
            if (k == B_NEEDLE) s.blitC(art.needle[SfArt.dir16(bvx[i], bvy[i])], bx[i], by[i])
            else s.blitC(art.orbs[k][frame], bx[i], by[i])
        }
        if (bombT > 0f) {
            val r = (1.15f - bombT) * 560f
            s.ring(bombX, bombY, r, PxPal.WHITE); s.ring(bombX, bombY, r - 3f, PxPal.CYAN); s.ring(bombX, bombY, r - 7f, PxPal.SKY, true)
        }
        for (p in pops) s.text(font, p.text, p.x.roundToInt(), p.y.roundToInt(), if ((p.t * 16).toInt() and 1 == 0) p.color else PxPal.WHITE, 1, 1, PxPal.BLACK)
        if (flash > 0f) s.shade(0, 0, W, h, PxPal.WHITE, if (flash > .1f) 3 else 1)
        drawHud(s)
    }

    private fun drawShots(s: PxScreen) {
        val frame = (time * 12f).toInt() and 1
        for (i in 0 until sn) {
            val x = sx[i].roundToInt(); val y = sy[i].roundToInt()
            when (stype[i]) {
                T_VULCAN -> s.blitC(art.shotVulcan, sx[i], sy[i])
                T_LASER -> s.blitC(art.shotLaser, sx[i], sy[i])
                T_MISSILE -> s.blitC(art.missile[SfArt.dir16(svx[i], svy[i])], sx[i], sy[i])
                T_WAVE -> {
                    // Un croissant qui s'élargit en montant, plus clair au centre.
                    val half = waveHalf(i).toInt(); val bend = half * 1.7f + 2f
                    for (dx in -half..half) {
                        val yy = y + (dx * dx / bend).toInt()
                        val edge = abs(dx) > half - 2
                        s.px(x + dx, yy, if (edge) PxPal.TEAL else if (abs(dx) < half / 3 + 1) PxPal.WHITE else PxPal.AQUA)
                        s.px(x + dx, yy + 1, if (edge) PxPal.of('t') else PxPal.TEAL)
                    }
                }
                T_PRISM -> s.blitC(art.prismCore[frame], sx[i], sy[i])
                T_SHARD -> { val c = SfArt.RAINBOW_COLORS[sval[i].toInt().coerceIn(0, 6)]; s.px(x, y - 2, PxPal.WHITE); s.rect(x, y - 1, 1, 4, c); s.px(x + 1, y, c) }
                T_NOVA -> s.blitC(art.novaStar[frame], sx[i], sy[i])
                else -> { val c = POW_COLORS[sval[i].toInt().coerceIn(0, WEAPONS - 1)]; s.px(x, y - 2, PxPal.WHITE); s.rect(x, y - 1, 1, 4, c) }
            }
        }
    }

    private fun drawPlayer(s: PxScreen) {
        if (!alive) return
        val blink = invuln > 0f && status == Status.PLAYING && ((time * 14f).toInt() and 1) == 0
        for (k in 0 until options) s.blitC(art.option, optX[k], optY[k])
        if (weapon == W_BLADE && status == Status.PLAYING) drawBlades(s)
        if (blink) return
        val x = px.roundToInt(); val y = py.roundToInt()
        art.drawShip(s, px, py, power, time, roll)
        // Le point vulnérable : tout le reste du vaisseau traverse les balles. Un rond rouge lumineux qui pulse
        // doucement (une respiration par seconde et demie), cerné de noir pour se détacher de n'importe quelle coque ;
        // au plus fort, quatre éclats autour de lui.
        val beat = .5f + .5f * sin(time * 4.2f)
        val step = (beat * 2.99f).toInt()
        s.rect(x - 2, y - 3, 5, 1, PxPal.BLACK); s.rect(x - 2, y + 3, 5, 1, PxPal.BLACK)
        s.rect(x - 3, y - 2, 1, 5, PxPal.BLACK); s.rect(x + 3, y - 2, 1, 5, PxPal.BLACK)
        s.px(x - 2, y - 2, PxPal.BLACK); s.px(x + 2, y - 2, PxPal.BLACK); s.px(x - 2, y + 2, PxPal.BLACK); s.px(x + 2, y + 2, PxPal.BLACK)
        s.rect(x - 1, y - 2, 3, 5, CORE[step]); s.rect(x - 2, y - 1, 5, 3, CORE[step])
        s.rect(x - 1, y - 1, 3, 3, CORE[step + 1])
        s.px(x, y, CORE[if (beat > .5f) 4 else 3])
        if (beat > .75f) { val c = CORE[2]; s.px(x, y - 5, c); s.px(x, y + 5, c); s.px(x - 5, y, c); s.px(x + 5, y, c) }
    }

    /** Chaque lame : un croissant d'acier qui laisse une traînée derrière lui. */
    private fun drawBlades(s: PxScreen) {
        val n = BLADE_N[power - 1]; val r = BLADE_R[power - 1]
        for (k in 0 until n) {
            val a = bladeA + k * 6.2831855f / n
            val dim = bladeCd[k] > .1f
            for (j in -3..2) {
                val q = a + j * .075f
                val c = when { j <= -2 -> PxPal.STEEL; j == -1 -> PxPal.GREY; j == 0 -> if (dim) PxPal.PALE else PxPal.WHITE; else -> PxPal.PALE }
                s.px((px + cos(q) * r).roundToInt(), (py + sin(q) * r * .9f).roundToInt(), c)
                if (j in -1..1) s.px((px + cos(q) * (r - 1.6f)).roundToInt(), (py + sin(q) * (r - 1.6f) * .9f).roundToInt(), if (j == 0) PxPal.CYAN else PxPal.GREY)
            }
        }
    }

    private fun drawPickup(s: PxScreen, p: Pickup) {
        val x = p.x; val y = p.y
        // Tout ce qui se ramasse (hors cristaux) porte quatre équerres blanches qui battent : aucune balle n'en a.
        if (p.type != P_MEDAL) {
            val ix = x.roundToInt(); val iy = y.roundToInt()
            val r = 10 + ((p.t * 3f).toInt() and 1); val c = if ((p.t * 6f).toInt() and 1 == 0) PxPal.WHITE else if (p.type == P_GEM) POW_COLORS[p.value] else PxPal.AQUA
            var q = 0
            while (q < 4) {
                val sx = if (q and 1 == 0) -1 else 1; val sy = if (q < 2) -1 else 1
                s.rect(ix + sx * r - (if (sx > 0) 2 else 0), iy + sy * r, 3, 1, c); s.rect(ix + sx * r, iy + sy * r - (if (sy > 0) 2 else 0), 1, 3, c)
                q++
            }
        }
        when (p.type) {
            P_MEDAL -> s.blitC(art.medal[if ((p.t * 6f).toInt() and 3 == 3) 1 else 0], x, y)
            P_POW -> { val t = powType(p); s.blitC(art.pow[t], x, y + sin(p.t * 5f) * 1.5f, if (p.t % 2.5f > 2.2f) PxPal.WHITE else 0) }
            P_GEM -> s.blitC(art.gems[p.value], x, y + sin(p.t * 4f) * 1.5f, if ((p.t * 5f).toInt() % 6 == 0) PxPal.WHITE else 0)
            P_BOMB -> s.blitC(art.itemBomb, x, y)
            P_LIFE -> s.blitC(art.itemLife, x, y)
            P_OPTION -> s.blitC(art.itemOption, x, y)
            P_POD -> { s.blitC(art.pod, x, y); if ((p.t * 4f).toInt() and 1 == 0) s.ring(x, y, 11f, PxPal.AQUA, true) }
        }
    }

    /**
     * L'annonce d'un rayon. La bande est exactement aussi large que le coup : tramée de rouge sur
     * toute la hauteur (là où est le vaisseau, pas seulement là où naît le rayon), bordée de deux
     * traits pleins qui ne s'éteignent jamais, avec des chevrons qui coulent vers le bas. Elle se
     * remplit à mesure que le tir approche, et vire au jaune dans son dernier tiers de seconde.
     */
    private fun drawBeamWarn(s: PxScreen, b: SfBeam) {
        val x = b.x.roundToInt(); val y0 = b.y.roundToInt().coerceAtLeast(0); val half = b.half.toInt()
        val k = 1f - b.warn / b.warnMax
        val late = b.warn < .3f
        val span = h - y0
        s.shade(x - half, y0, half * 2 + 1, span, if (late) PxPal.RED else PxPal.MAROON, if (late || k > .55f) 2 else 1)
        val edge = if (late) (if ((time * 20f).toInt() and 1 == 0) PxPal.YELLOW else PxPal.WHITE) else if ((time * 8f).toInt() and 1 == 0) PxPal.RED else PxPal.FLAME
        s.rect(x - half - 1, y0, 1, span, edge); s.rect(x + half + 1, y0, 1, span, edge)
        val c = if (late) PxPal.WHITE else PxPal.YELLOW
        val w = min(half - 1, 4)
        var y = y0 + ((time * 140f).toInt() % 22)
        while (y < h) {
            for (j in 0..w) { s.px(x - j, y - j, c); s.px(x + j, y - j, c) }
            y += 22
        }
        // La bouche du rayon se charge.
        s.disc(x.toFloat(), y0 + 3f, 1.5f + k * 4.5f, if (late) PxPal.WHITE else PxPal.YELLOW)
        s.ring(x.toFloat(), y0 + 3f, 3f + k * 7f, PxPal.FLAME, true)
    }

    /** Le rayon lui-même, en couleurs chaudes comme toutes les balles ennemies ; il s'ouvre en un éclair. */
    private fun drawBeam(s: PxScreen, b: SfBeam) {
        val x = b.x.roundToInt(); val y0 = b.y.roundToInt().coerceAtLeast(0); val half = b.half
        val g = if (b.grow > 0f) 1f - b.grow / SfBeam.GROW else 1f
        var hw = (half * (.25f + .75f * g)).toInt().coerceAtLeast(1)
        if (b.life < .1f) hw = (hw / 2).coerceAtLeast(1)
        val span = h - y0
        s.rect(x - hw - 1, y0, hw * 2 + 3, span, PxPal.MAROON)
        s.rect(x - hw, y0, hw * 2 + 1, span, PxPal.RED)
        s.rect(x - hw * 3 / 4, y0, hw * 3 / 2 + 1, span, PxPal.ORANGE)
        s.rect(x - hw / 2, y0, hw + 1, span, PxPal.YELLOW)
        s.rect(x - hw / 4, y0, hw / 2 + 1, span, PxPal.WHITE)
        // Le bord frémit : quelques pixels qui débordent, tirés au hasard à chaque image.
        var y = y0 + rnd.nextInt(6)
        while (y < h) { s.px(x + (if (rnd.nextBoolean()) hw + 2 else -hw - 2), y, PxPal.FLAME); y += 3 + rnd.nextInt(6) }
        s.disc(x.toFloat(), y0 + 2f, hw + 3f, PxPal.YELLOW); s.disc(x.toFloat(), y0 + 2f, hw + 1f, PxPal.WHITE)
    }

    private fun drawRing(s: PxScreen, r: Ring) {
        val u = r.t / r.life
        val rad = r.r * (.35f + .65f * sqrt(u))
        s.ring(r.x, r.y, rad, if (u < .4f) PxPal.WHITE else r.color)
        s.ring(r.x, r.y, rad - 2f, r.color, true)
        if (u < .3f) s.disc(r.x, r.y, rad * .4f, PxPal.CREAM)
    }

    private fun drawHud(s: PxScreen) {
        s.number(font, score, 8, 6, 6, PxPal.WHITE, PxPal.BLACK)
        if (mult > 1) s.text(font, MULT[mult], 60, 18, if (chainT < .7f && (time * 10).toInt() and 1 == 0) PxPal.ORANGE else PxPal.YELLOW, 0, 1, PxPal.BLACK)
        for (k in 0 until min(lives, 6)) s.blit(art.iconLife, W - 30 - k * 9, 6)
        // La ligne d'objectif n'est recomposée que lorsqu'un de ses chiffres change.
        val key = when (mission.objective) {
            SfObjective.TIMED, SfObjective.CARAVAN -> (mission.total - time).toInt()
            SfObjective.DEFEND -> if (formation.running) formation.alive else -2
            else -> objectiveDone
        }
        if (key != hudKey) { hudKey = key; hudText = mission.objective.hud(this) }
        hudText?.let { s.text(font, it, W / 2, 6, PxPal.AQUA, 1, 1, PxPal.BLACK) }
        boss?.let { b ->
            val bw = 200; val x0 = (W - bw) / 2; val y0 = 34
            s.rect(x0 - 1, y0 - 1, bw + 2, 6, PxPal.BLACK)
            s.rect(x0, y0, bw, 4, PxPal.MAROON)
            s.rect(x0, y0, (bw * (b.hp / b.maxHp).coerceIn(0f, 1f)).toInt(), 4, if (b.flash > 0f) PxPal.WHITE else PxPal.FLAME)
            b.brain?.let { br -> for (cut in br.cuts) s.rect(x0 + (bw * cut).toInt(), y0 - 1, 1, 6, PxPal.CREAM) }
        }
        // Tout l'affichage tient en haut : en bas, la main du joueur le cacherait.
        // À gauche sous le score : les bombes en réserve, et la jauge de frôlement qui en prépare une autre.
        for (k in 0 until MAX_BOMBS) if (k < bombs) s.blit(art.iconBomb, 6 + k * 9, 18) else s.rect(8 + k * 9, 21, 3, 2, PxPal.STEEL)
        s.rect(5, 27, 46, 4, PxPal.BLACK); s.rect(6, 28, 44, 2, PxPal.NAVY); s.rect(6, 28, (44 * gauge).toInt(), 2, PxPal.VIOLET)
        // À droite sous les vies : l'icône de l'arme, puis son niveau de 1 à 5, dans sa couleur.
        val wx = W - 6 - 5 * 7
        s.rect(wx - 1, 17, 36, 9, PxPal.BLACK)
        for (k in 0 until 5) s.rect(wx + k * 7, 18, 6, 7, if (k < power) POW_COLORS[weapon] else PxPal.NAVY)
        s.blitC(art.weaponIcons[weapon], wx - 8f, 21.5f)
        banner?.let {
            val blinkOff = bannerWarn && (time * 6f).toInt() and 1 == 0
            if (!blinkOff) s.text(font, it, W / 2, h / 3, if (bannerWarn) PxPal.FLAME else PxPal.WHITE, 1, if (bannerWarn) 2 else 1, PxPal.BLACK)
        }
    }

    companion object {
        const val W = 360
        const val RANK_S = 88f; const val RANK_A = 68f; const val RANK_B = 45f
        const val MAXB = 900; const val MAXS = 240; const val MAXP = 500
        /** Les paliers de la musique (en part de la charge habituelle), sa retombée par seconde, sa mémoire en secondes, la charge habituelle minimale. */
        const val HEAT_1 = .5f; const val HEAT_2 = 1.1f; const val HEAT_3 = 1.7f; const val HEAT_FALL = 2f; const val HEAT_MEMORY = 30f; const val HEAT_FLOOR = 3f
        const val HIT_R = 1.6f
        /** La vitesse sur le côté (pixels par seconde) qui penche le vaisseau au plus fort. */
        private const val ROLL_SPEED = 240f
        /** Le rouge du point vulnérable, du plus sombre au cœur presque blanc. */
        private val CORE = intArrayOf(0xFF8C1022.toInt(), 0xFFD01A30.toInt(), 0xFFFF3348.toInt(), 0xFFFF8A94.toInt(), 0xFFFFE0E3.toInt())
        const val GRAZE_R = 15f
        const val CHAIN_TIME = 2.6f
        const val MAX_BOMBS = 5
        const val EXTEND_EVERY = 400_000
        const val RAD = (PI / 180.0).toFloat()

        // Familles de balles : rose (visée), orange (anneaux), bleu (grosse), vert, violet, aiguille.
        const val B_PINK = 0; const val B_ORANGE = 1; const val B_BIG = 2; const val B_GREEN = 3; const val B_VIOLET = 4; const val B_NEEDLE = 5
        val B_RADIUS = floatArrayOf(2f, 3f, 4.6f, 2f, 3f, 1.8f)

        const val P_MEDAL = 0; const val P_POW = 1; const val P_BOMB = 2; const val P_LIFE = 3; const val P_OPTION = 4; const val P_POD = 5; const val P_GEM = 6

        /** Les huit armes. Les trois premières sortent des capsules ; toutes, des gemmes d'escadrille. */
        const val W_VULCAN = 0; const val W_LASER = 1; const val W_HOMING = 2; const val W_WAVE = 3
        const val W_SPARK = 4; const val W_PRISM = 5; const val W_NOVA = 6; const val W_BLADE = 7
        const val WEAPONS = 8

        // Sortes de tirs du joueur.
        private const val T_VULCAN = 0; private const val T_LASER = 1; private const val T_MISSILE = 2; private const val T_WAVE = 3
        private const val T_PRISM = 4; private const val T_SHARD = 5; private const val T_NOVA = 6; private const val T_OPTION = 7

        private val VULCAN = arrayOf(floatArrayOf(0f), floatArrayOf(-5f, 0f, 5f), floatArrayOf(-8f, -2.5f, 2.5f, 8f),
            floatArrayOf(-13f, -6f, 0f, 6f, 13f), floatArrayOf(-18f, -11f, -5f, 0f, 5f, 11f, 18f))
        // Dégâts par seconde visés, toutes balles au but : environ 20 au niveau 1, 45 au niveau 5.
        private val VULCAN_DMG = floatArrayOf(1f, .85f, .75f, .7f, .62f)
        private val LASER = floatArrayOf(1.6f, 2f, 2f, 2.3f, 2.4f)
        private val LASER_SIDE = floatArrayOf(0f, 0f, .35f, .45f, .6f)
        private val MISSILES = intArrayOf(2, 2, 4, 4, 6)
        private val MISSILE_DMG = floatArrayOf(1.5f, 2.2f, 1.4f, 1.8f, 1.5f)
        private val WAVE_ARCS = arrayOf(floatArrayOf(0f), floatArrayOf(0f), floatArrayOf(-14f, 0f, 14f), floatArrayOf(-14f, 0f, 14f), floatArrayOf(-26f, -12f, 0f, 12f, 26f))
        private val WAVE_DMG = floatArrayOf(3.4f, 4.2f, 2.6f, 3.1f, 2.5f)
        private val PRISM_N = intArrayOf(3, 3, 5, 5, 7)
        private val PRISM_SPREAD = floatArrayOf(18f, 14f, 30f, 24f, 40f)
        private val PRISM_DMG = floatArrayOf(1.1f, 1.45f, 1f, 1.2f, .95f)
        private val NOVA_ANGLES = arrayOf(floatArrayOf(0f), floatArrayOf(0f), floatArrayOf(-7f, 7f), floatArrayOf(-7f, 7f), floatArrayOf(-12f, 0f, 12f))
        private val NOVA_BLAST = floatArrayOf(7.5f, 10f, 6.5f, 8f, 7f)
        private val BLADE_N = intArrayOf(2, 2, 3, 3, 4)
        private val BLADE_R = floatArrayOf(20f, 22f, 22f, 24f, 25f)
        private val BLADE_SHOTS = intArrayOf(2, 3, 3, 4, 4)
        private val MULT = Array(9) { "×$it" }
        val POW_COLORS = intArrayOf(PxPal.ORANGE, PxPal.SKY, PxPal.LIME, PxPal.AQUA, PxPal.CYAN, PxPal.VIOLET, PxPal.YELLOW, PxPal.PALE)
        val WEAPON_NAMES = arrayOf(SfText.WEAPON_VULCAN, SfText.WEAPON_LASER, SfText.WEAPON_HOMING, SfText.WEAPON_WAVE,
            SfText.WEAPON_SPARK, SfText.WEAPON_PRISM, SfText.WEAPON_NOVA, SfText.WEAPON_BLADE)
    }
}

/** Un rayon vertical : il s'annonce par une bande rouge, s'ouvre en un éclair, puis frappe tout ce qui est dessous. */
class SfBeam(var x: Float, var y: Float, val half: Float, var warn: Float, var life: Float, val owner: SfEnemy? = null, val dx: Float = 0f) {
    val warnMax = warn.coerceAtLeast(.01f)
    /** Le temps d'ouverture : le rayon s'élargit sans encore blesser. */
    var grow = GROW
    companion object { const val GROW = .07f }
}
