package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class SvSfx { SHOT, FLAME, FROST, ZAP, CANNON, SPORE, HIT, KILL, KILL_BIG, IMMUNE, HURT, DASH, SPECIAL, PICK, HEART, BOOM, WARN, UI, BACK, START, CLEAR, FAIL, BUY, READY, FREEZE }

/** Ce que le jeu demande à son hôte : jouer un son, traduire un texte. */
interface SvOut {
    fun sfx(s: SvSfx)
    fun text(t: SvText, vararg args: Any): String
}

/** Une créature en jeu. */
class SvFoe {
    var id = 0
    lateinit var kind: SvKind
    lateinit var body: SvBody
    var x = 0f; var y = 0f
    /** Vitesse de recul, qui s'éteint vite. */
    var kx = 0f; var ky = 0f
    var hp = 0f; var maxHp = 0f; var damage = 0f; var speed = 0f; var mass = 1f; var shards = 0
    var elite = false; var boss = false; var dead = false
    var t = 0f; var stride = 0f; var face = 1; var seed = 0
    var state = 0; var stateT = 0f; var cooldown = 0f; var mode = 0
    var dirX = 1f; var dirY = 0f; var fromX = 0f; var fromY = 0f; var toX = 0f; var toY = 0f
    var windup = 0f; var strike = 0f; var hurt = 0f; var flash = 0f; var air = 0f
    var burn = 0f; var burnDps = 0f; var poison = 0f; var poisonDps = 0f
    var chill = 0f; var frozen = 0f; var stun = 0f; var flameCd = 0f; var immuneT = 0f
}

/**
 * Une partie : cinq minutes dans une boucle, avec une arme. Le monde ne connaît ni l'écran tactile
 * ni Android : on lui donne des commandes ([moveX], [stickAim], [dashAsked]…) et il avance par [step].
 */
class SvWorld(private val art: SvArt, private val font: PxFont, private val out: SvOut, val loop: Int, val rank: Int,
              val stats: SvStats, seed: Int, w: Int, h: Int) {
    enum class Status { PLAYING, CLEARED, DEAD }

    var w = w; private set
    var h = h; private set
    fun resize(width: Int, height: Int) { w = width; h = height }

    val theme = SvThemes.of(loop)
    val weapon = SvWeapon.ALL[stats.weapon]
    private val rnd = Random(seed)
    var status = Status.PLAYING; private set
    /** Secondes écoulées depuis la fin (victoire ou défaite). */
    var ended = 0f; private set
    var time = 0f; private set
    var kills = 0; private set
    var shardsGot = 0; private set
    var hits = 0; private set
    /** Dégâts reçus selon ce qui les a portés : une case par façon de se battre ([SvAi]), la dernière pour les projectiles. */
    val hurtBy = FloatArray(SvAi.entries.size + 1)
    var bossDown = false; private set
    var shake = 0f; private set
    private var clock = 0f
    private var freeze = 0f
    private var lastStop = 0f

    // ── Le héros ─────────────────────────────────────────────────────────────────────────────
    var px = 0f; private set
    var py = 0f; private set
    var hp = stats.maxHp; private set
    /** Charge du pouvoir spécial, de 0 à 1. */
    var charge = 0f; private set
    var dashCd = 0f; private set
    var aimX = 1f; private set
    var aimY = 0f; private set
    private var invuln = 1f
    private var dashT = 0f; private var dashX = 1f; private var dashY = 0f; private var ghostT = 0f
    private var fireT = .4f; private var recoil = 0f; private var hurtT = 0f
    private var stride = 0f; private var face = 1; private var moving = false
    private var holdT = 0f; private var autoT = 0f; private var target: SvFoe? = null
    private var stormT = 0f; private var stormAcc = 0f; private var miasmaT = 0f; private var flameSfx = 0f
    private val heroPose = SvPose()

    // ── Commandes ────────────────────────────────────────────────────────────────────────────
    /** Stick de gauche, chaque axe de -1 à 1. */
    var moveX = 0f; var moveY = 0f
    /** Stick de droite : vrai tant qu'il est tenu, avec sa direction (unitaire). Lâché, le héros vise seul le plus proche. */
    var stickAim = false; var stickAimX = 1f; var stickAimY = 0f
    var dashAsked = false
    var specialAsked = false

    // ── Ce qui peuple le monde ───────────────────────────────────────────────────────────────
    val foes = ArrayList<SvFoe>(220)
    private val spare = ArrayList<SvFoe>()
    private var nextId = 1
    var boss: SvFoe? = null; private set
    /** Secondes depuis l'annonce du boss (négatif tant qu'il n'est pas annoncé). */
    var warnT = -1f; private set

    private class Shot { var kind = 0; var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var life = 0f; var max = 0f; var damage = 0f
        var radius = 2f; var pierce = 0; var hits = 0; val hit = IntArray(10); var fromX = 0f; var fromY = 0f; var toX = 0f; var toY = 0f }
    class Orb { var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var life = 0f; var damage = 0f; var big = false }
    class Pick { var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var value = 0; var heart = false; var t = 0f; var charge = 0f }
    private class Pool { var x = 0f; var y = 0f; var r = 0f; var life = 0f }
    private class Flame { var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var life = 0f; var max = 0f }
    private class Fx { var kind = 0; var x = 0f; var y = 0f; var x2 = 0f; var y2 = 0f; var r = 0f; var t = 0f; var dur = 0f; var color = 0; var delay = 0f }

    private val shots = ArrayList<Shot>(); private val spareShots = ArrayList<Shot>()
    val orbs = ArrayList<Orb>(); private val spareOrbs = ArrayList<Orb>()
    val picks = ArrayList<Pick>(); private val sparePicks = ArrayList<Pick>()
    private val pools = ArrayList<Pool>()
    private val flames = ArrayList<Flame>(); private val spareFlames = ArrayList<Flame>()
    private val fxs = ArrayList<Fx>(); private val spareFx = ArrayList<Fx>()
    /**
     * Les effets dessinés en code (games/pixel/PxVfx) : explosions, éclairs, éclaboussures des monstres vaincus, et les
     * pouvoirs des armes. Posés dans les coordonnées de l'arène, dessinés décalés de la caméra.
     */
    private val vfx = PxVfx(40)
    /** La tornade de feu ou le nuage de poison d'un pouvoir, qui suit le héros (numéro rendu par [vfx]), ou -1. */
    private var heroFx = -1

    // Particules : de simples carrés qui volent et s'éteignent.
    private val pX = FloatArray(PARTS); private val pY = FloatArray(PARTS); private val pVx = FloatArray(PARTS); private val pVy = FloatArray(PARTS)
    private val pLife = FloatArray(PARTS); private val pColor = IntArray(PARTS); private val pBig = BooleanArray(PARTS); private var pNext = 0

    private val events: List<Pair<Float, Int>> = listOf(45f to EV_RUSH, 90f to EV_ELITE, 105f to EV_RUSH, 135f to EV_RING, 165f to EV_RUSH,
        210f to EV_ELITE, 225f to EV_RUSH, 237f to EV_WARN, 240f to EV_BOSS, 262f to EV_RING, 280f to EV_RUSH)
    private var eventIndex = 0
    private var spawnAcc = 0f
    private var hitSfx = 0f; private var killSfx = 0f; private var pickSfx = 0f; private var immuneSfx = 0f
    private var readySaid = false
    private var shardFlash = 0f

    private val tile = art.ground(theme)
    /** Le même sol dans l'ombre, autour de l'arène. */
    private val tileDark = SvArt.dim(tile, .32f)
    private val props = art.props(theme)
    private val shadowColor = darker(theme.ground[1])
    private val pen = SvPen()
    private val pose = SvPose()
    private val hpMul = SvThemes.hp(loop, rank); private val dmgMul = SvThemes.damage(loop, rank)
    private val speedMul = SvThemes.speed(loop, rank); private val shardMul = SvThemes.shards(loop, rank) * stats.greed
    private var timeText = ""; private var timeShown = -1
    private var shardText = ""; private var shardShown = -1

    private fun darker(c: Int): Int {
        val r = (c shr 16 and 255) * 6 / 10; val g = (c shr 8 and 255) * 6 / 10; val b = (c and 255) * 6 / 10
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    // ═══ Boucle ═══════════════════════════════════════════════════════════════════════════════

    fun step(dt: Float) {
        clock += dt
        shake = max(0f, shake - dt * 28f)
        hitSfx -= dt; killSfx -= dt; pickSfx -= dt; immuneSfx -= dt; flameSfx -= dt
        if (freeze > 0f) { freeze -= dt; return }
        if (status != Status.PLAYING) {
            ended += dt
            stepPicks(dt); stepFx(dt)
            vfx.update(dt)
            return
        }
        time += dt
        if (warnT >= 0f) warnT += dt
        stepHero(dt)
        director(dt)
        stepFoes(dt)
        stepShots(dt)
        stepFlames(dt)
        stepOrbs(dt)
        stepPools(dt)
        stepPicks(dt)
        stepFx(dt)
        vfx.move(heroFx, px, py)
        vfx.update(dt)
        stepMusicLevel(dt)
        if (status == Status.PLAYING && time >= SvThemes.LENGTH) win()
    }

    /**
     * L'intensité de la musique, de 0 (calme) à 3 (déluge), sur le fil de la boucle : 0 les premières secondes, 1 ensuite,
     * 2 passée la première minute et demie ; un cran de plus quelques secondes à chaque événement (ruée, cercle, élite,
     * boss) et quand le héros est cerné ; face au boss à moitié abattu ou le héros presque mort, jamais moins de 2.
     */
    var musicLevel = 0; private set
    private var surgeT = 0f

    private fun stepMusicLevel(dt: Float) {
        if (surgeT > 0f) surgeT -= dt
        var near = 0
        for (f in foes) if (!f.dead) { val dx = f.x - px; val dy = f.y - py; if (dx * dx + dy * dy < MUSIC_NEAR * MUSIC_NEAR) near++ }
        var level = if (time < MUSIC_CALM) 0 else if (time < MUSIC_FULL) 1 else 2
        if (surgeT > 0f) level++
        if (near >= MUSIC_CROWD) level++
        val b = boss
        if (b != null && b.hp < b.maxHp * .5f) level = max(level, 2)
        if (hp < stats.maxHp * LOW_HP) level = max(level, 2)
        musicLevel = min(3, level)
    }

    // ═══ Le héros ═════════════════════════════════════════════════════════════════════════════

    private fun stepHero(dt: Float) {
        val mag = sqrt(moveX * moveX + moveY * moveY)
        moving = mag > .15f
        dashCd -= dt; invuln -= dt; hurtT -= dt
        recoil = max(0f, recoil - dt * 9f)
        if (dashAsked) {
            dashAsked = false
            if (dashCd <= 0f && dashT <= 0f) {
                if (moving) { dashX = moveX / mag; dashY = moveY / mag } else { dashX = aimX; dashY = aimY }
                dashT = DASH_TIME; dashCd = stats.dashCooldown; invuln = max(invuln, DASH_TIME + .14f)
                out.sfx(SvSfx.DASH)
                ring(px, py, 4f, 16f, .18f, PxPal.AQUA)
            }
        }
        if (dashT > 0f) {
            dashT -= dt
            px += dashX * DASH_SPEED * dt; py += dashY * DASH_SPEED * dt
            stride += DASH_SPEED * dt
            ghostT -= dt
            if (ghostT <= 0f) { ghostT = .022f; fx(FX_GHOST, px, py, 0f, .2f, if (face < 0) 1 else 0) }
        } else if (moving) {
            val m = min(1f, mag) * stats.speed
            px += moveX / mag * m * dt; py += moveY / mag * m * dt
            stride += m * dt
        }
        px = px.coerceIn(-ARENA + 6f, ARENA - 6f); py = py.coerceIn(-ARENA + 8f, ARENA - 8f)
        if (stats.regen > 0f) hp = min(stats.maxHp, hp + stats.regen * dt)
        addCharge(dt / 150f)
        shardFlash -= dt

        // Visée : le stick de droite commande ; lâché, le héros vise seul le plus proche.
        var shooting: Boolean
        if (stickAim) { aimX = stickAimX; aimY = stickAimY; holdT = .3f; shooting = true; target = null }
        else {
            holdT -= dt; autoT -= dt
            if (autoT <= 0f) { autoT = .12f; target = nearest(px, py, AUTO_RANGE) }
            val tg = target
            if (tg != null && !tg.dead) {
                val dx = tg.x - px; val dy = tg.y - py; val d = sqrt(dx * dx + dy * dy)
                if (d > .5f) { aimX = dx / d; aimY = dy / d }
                shooting = true
            } else { target = null; shooting = holdT > 0f }
        }
        if (aimX < -.15f) face = -1 else if (aimX > .15f) face = 1
        fireT -= dt
        if (shooting && fireT <= 0f) fire()
        if (specialAsked) { specialAsked = false; if (charge >= 1f) special() }
        if (stormT > 0f) {
            stormT -= dt; stormAcc += dt
            while (stormAcc >= .07f) {
                stormAcc -= .07f
                val f = randomFoe(210f) ?: break
                fx(FX_BOLT, f.x + rnd.nextInt(-14, 15), f.y - 150f, 0f, .12f, PxPal.YELLOW, f.x, f.y)
                ring(f.x, f.y, 2f, 12f, .15f, PxPal.YELLOW)
                hurt(f, 22f * stats.damage, SvElement.VOLT, f.x, f.y - 10f, 20f)
                if (!f.dead && !f.boss) f.stun = max(f.stun, .3f)
                sound(SvSfx.ZAP, 0)
            }
        }
        if (miasmaT > 0f) { miasmaT -= dt; poisonArea(px, py, 64f, dt) }
    }

    private fun addCharge(amount: Float) {
        if (charge >= 1f) return
        charge = min(1f, charge + amount)
        if (charge >= 1f && !readySaid) { readySaid = true; out.sfx(SvSfx.READY) }
    }

    private fun nearest(x: Float, y: Float, range: Float, skip: IntArray? = null, skipN: Int = 0): SvFoe? {
        var best: SvFoe? = null; var bd = range * range
        for (i in foes.indices) {
            val f = foes[i]; if (f.dead) continue
            val dx = f.x - x; val dy = f.y - y; val d = dx * dx + dy * dy
            if (d >= bd) continue
            if (skip != null) { var seen = false; for (k in 0 until skipN) if (skip[k] == f.id) { seen = true; break }; if (seen) continue }
            bd = d; best = f
        }
        return best
    }

    private fun randomFoe(range: Float): SvFoe? {
        if (foes.isEmpty()) return null
        for (k in 0 until 6) {
            val f = foes[rnd.nextInt(foes.size)]
            if (!f.dead && abs(f.x - px) < range && abs(f.y - py) < range) return f
        }
        return null
    }

    fun hurtHero(amount: Float, by: Int = SvAi.entries.size) {
        if (invuln > 0f || status != Status.PLAYING) return
        hp -= amount * stats.taken
        hurtBy[by] += amount * stats.taken
        hits++
        invuln = .6f; hurtT = .35f; shake = max(shake, 6f); stop(.09f, true)
        out.sfx(SvSfx.HURT)
        ring(px, py, 6f, 46f, .25f, PxPal.RED)
        // Le souffle : ce qui collait au héros est repoussé, il a une seconde pour s'en sortir.
        for (i in foes.indices) {
            val f = foes[i]; if (f.dead) continue
            val dx = f.x - px; val dy = f.y - py; val d2 = dx * dx + dy * dy
            if (d2 < 50f * 50f) { val d = sqrt(d2).coerceAtLeast(.1f); f.kx += dx / d * 220f / f.mass; f.ky += dy / d * 220f / f.mass }
        }
        if (hp <= 0f) die()
    }

    private fun die() {
        hp = 0f; status = Status.DEAD; ended = 0f
        shake = 10f; freeze = .3f
        burst(px, py, 26, intArrayOf(PxPal.WHITE, PxPal.SKY, PxPal.PALE), 130f)
        fx(FX_BOOM, px, py, 22f, .6f, 0)
        vfx.nova(px, py, PxVfx.ZAP, 2f)
        out.sfx(SvSfx.FAIL)
    }

    private fun win() {
        status = Status.CLEARED; ended = 0f
        for (i in foes.indices) {
            val f = foes[i]; if (f.dead) continue
            f.dead = true
            fx(FX_POP, f.x, f.y, f.body.radius + 2f, .14f, PxPal.WHITE)
            burst(f.x, f.y, 4, art.tint(f.body), 70f)
        }
        foes.clear(); orbs.clear(); boss = null
        shake = 6f
        ring(px, py, 10f, 260f, .7f, PxPal.WHITE)
        out.sfx(SvSfx.CLEAR)
    }

    /** Arrêt sur image : ce qui donne leur poids aux coups. Jamais deux petits arrêts coup sur coup. */
    private fun stop(seconds: Float, force: Boolean = false) {
        if (!force && clock - lastStop < .14f) return
        lastStop = clock
        freeze = max(freeze, seconds)
    }

    private fun sound(s: SvSfx, channel: Int) {
        when (channel) {
            0 -> { if (hitSfx > 0f) return; hitSfx = .05f }
            1 -> { if (killSfx > 0f) return; killSfx = .045f }
            2 -> { if (pickSfx > 0f) return; pickSfx = .05f }
            3 -> { if (immuneSfx > 0f) return; immuneSfx = .12f }
        }
        out.sfx(s)
    }

    // ═══ Armes ════════════════════════════════════════════════════════════════════════════════

    private fun fire() {
        val d = stats.damage
        val mx = px + aimX * 9f; val my = py + aimY * 9f
        val a = atan2(aimY, aimX)
        var interval = INTERVAL[weapon.index]
        when (weapon.index) {
            0 -> {
                val pierce = if (stats.perk(2)) 1 else 0
                if (stats.perk(3)) for (k in -1..1) shot(SHOT_BULLET, mx, my, a + k * .16f, 270f, .8f, 10f * d, 2.5f, pierce)
                else if (stats.perk(1)) for (k in 0..1) {
                    val o = if (k == 0) -2.5f else 2.5f
                    shot(SHOT_BULLET, mx - aimY * o, my + aimX * o, a, 270f, .8f, 10f * d, 2.5f, pierce)
                } else shot(SHOT_BULLET, mx, my, a, 270f, .8f, 10f * d, 2.5f, pierce)
                recoil = 1f; out.sfx(SvSfx.SHOT)
                spark(mx, my, PxPal.CREAM, 2, 40f)
            }
            1 -> {
                val f = if (spareFlames.isEmpty()) Flame() else spareFlames.removeAt(spareFlames.size - 1)
                val aa = a + (rnd.nextFloat() - .5f) * .5f; val sp = 175f + rnd.nextFloat() * 40f
                f.x = mx; f.y = my; f.vx = cos(aa) * sp; f.vy = sin(aa) * sp
                f.max = if (stats.perk(1)) .64f else .5f; f.life = f.max
                flames.add(f)
                if (flameSfx <= 0f) { flameSfx = .11f; out.sfx(SvSfx.FLAME) }
            }
            2 -> {
                val n = if (stats.perk(1)) 7 else 5
                for (k in 0 until n) {
                    val aa = a + (k - (n - 1) / 2f) * (.7f / (n - 1)) + (rnd.nextFloat() - .5f) * .05f
                    shot(SHOT_SHARD, mx, my, aa, 250f + rnd.nextFloat() * 30f, .55f, 11f * d, 2.5f, 2)
                }
                recoil = 1.6f; out.sfx(SvSfx.FROST)
            }
            3 -> if (!zap(mx, my, d)) interval = .08f else { recoil = .8f; out.sfx(SvSfx.ZAP) }
            4 -> {
                shot(SHOT_BALL, mx, my, a, 230f, .7f, 40f * d, 5f, 0)
                recoil = 2.6f; shake = max(shake, 1.6f); out.sfx(SvSfx.CANNON)
                spark(mx, my, PxPal.PALE, 4, 50f)
            }
            5 -> {
                val tg = target
                val reach = if (tg != null && !tg.dead) sqrt((tg.x - px) * (tg.x - px) + (tg.y - py) * (tg.y - py)).coerceIn(36f, 130f) else 92f
                val s = shot(SHOT_BLOB, mx, my, a, 0f, .42f, 0f, 3f, 0)
                s.fromX = mx; s.fromY = my
                s.toX = px + aimX * reach + (rnd.nextFloat() - .5f) * 10f; s.toY = py + aimY * reach + (rnd.nextFloat() - .5f) * 10f
                recoil = 1.2f; out.sfx(SvSfx.SPORE)
            }
        }
        fireT = interval / stats.rate
    }

    private fun shot(kind: Int, x: Float, y: Float, angle: Float, speed: Float, life: Float, damage: Float, radius: Float, pierce: Int): Shot {
        val s = if (spareShots.isEmpty()) Shot() else spareShots.removeAt(spareShots.size - 1)
        s.kind = kind; s.x = x; s.y = y; s.vx = cos(angle) * speed; s.vy = sin(angle) * speed
        s.life = life; s.max = life; s.damage = damage; s.radius = radius; s.pierce = pierce; s.hits = 0
        shots.add(s)
        return s
    }

    private val chain = IntArray(10)

    /** L'arc : frappe le plus proche dans l'axe de visée, puis rebondit de proche en proche. */
    private fun zap(mx: Float, my: Float, d: Float): Boolean {
        var best: SvFoe? = null; var bd = 150f * 150f
        for (i in foes.indices) {
            val f = foes[i]; if (f.dead) continue
            val dx = f.x - px; val dy = f.y - py; val d2 = dx * dx + dy * dy
            if (d2 >= bd) continue
            val dist = sqrt(d2)
            if (dist > f.body.radius + 12f && (dx * aimX + dy * aimY) / dist < .72f) continue
            bd = d2; best = f
        }
        var f = best ?: return false
        val hops = if (stats.perk(3)) 7 else if (stats.perk(1)) 4 else 2
        var dmg = 19f * d; var fromX = mx; var fromY = my; var n = 0
        while (true) {
            fx(FX_BOLT, fromX, fromY, 0f, .09f, PxPal.YELLOW, f.x, f.y)
            chain[n++] = f.id
            val fx0 = f.x; val fy0 = f.y
            if (hurt(f, dmg, SvElement.VOLT, fromX, fromY, 30f) && !f.dead && !f.boss) f.stun = max(f.stun, if (stats.perk(2)) .5f else .12f)
            if (n > hops) break
            f = nearest(fx0, fy0, 64f, chain, n) ?: break
            fromX = fx0; fromY = fy0; dmg *= .74f
        }
        return true
    }

    private fun special() {
        charge = 0f; readySaid = false
        invuln = max(invuln, .5f); shake = max(shake, 5f); stop(.06f, true)
        out.sfx(SvSfx.SPECIAL)
        ring(px, py, 6f, 150f, .4f, PxPal.of(weapon.element.color))
        for (i in orbs.size - 1 downTo 0) { val o = orbs[i]; spark(o.x, o.y, PxPal.PINK, 2, 30f); spareOrbs.add(o) }
        orbs.clear()
        val d = stats.damage
        // Chaque pouvoir a son effet dessiné en code : un cercle magique, une tornade de feu, une nova de glace, une
        // grande explosion, un nuage de poison qui suit le héros (la tempête, elle, fait tomber ses éclairs).
        vfx.stop(heroFx); heroFx = -1
        when (weapon.index) {
            0 -> vfx.sigil(px, py, PxVfx.GOLD, 1.4f)
            1 -> heroFx = vfx.vortex(px, py, PxRamps.FIRE, 2.4f, 1.1f)
            2 -> vfx.nova(px, py, PxRamps.ICE, 2.6f)
            4 -> vfx.blast(px, py, PxVfx.HOT, 3.4f)
            5 -> heroFx = vfx.poison(px, py, PxRamps.JADE, 3.4f, 6f)
        }
        when (weapon.index) {
            0 -> for (k in 0 until 32) shot(SHOT_BULLET, px, py, k * (2f * PI.toFloat() / 32f), 250f, .9f, 24f * d, 2.5f, 3)
            1 -> {
                for (k in 0 until 40) {
                    val f = if (spareFlames.isEmpty()) Flame() else spareFlames.removeAt(spareFlames.size - 1)
                    val aa = k * (2f * PI.toFloat() / 40f); val sp = 170f + rnd.nextFloat() * 60f
                    f.x = px; f.y = py; f.vx = cos(aa) * sp; f.vy = sin(aa) * sp; f.max = .6f; f.life = .6f
                    flames.add(f)
                }
                area(125f) { f -> if (hurt(f, 36f * d, SvElement.FIRE, px, py, 210f) && !f.dead) { f.burn = 4f; f.burnDps = max(f.burnDps, 21f * d) } }
            }
            2 -> {
                ring(px, py, 6f, 240f, .5f, PxPal.CYAN)
                area(250f) { f -> if (hurt(f, 18f * d, SvElement.FROST, px, py, 0f) && !f.dead) { if (f.boss) f.chill = .7f else f.frozen = 2.8f } }
                out.sfx(SvSfx.FREEZE)
            }
            3 -> stormT = 3.2f
            4 -> {
                shake = 9f
                ring(px, py, 6f, 150f, .3f, PxPal.CREAM); ring(px, py, 4f, 110f, .4f, PxPal.ORANGE)
                area(150f) { f -> if (hurt(f, 75f * d, SvElement.SHOCK, px, py, 320f) && !f.dead && !f.boss) f.stun = 1.6f }
                out.sfx(SvSfx.BOOM)
            }
            5 -> miasmaT = 6f
        }
    }

    private inline fun area(radius: Float, action: (SvFoe) -> Unit) {
        for (i in foes.size - 1 downTo 0) {
            if (i >= foes.size) continue
            val f = foes[i]; if (f.dead) continue
            val dx = f.x - px; val dy = f.y - py; val r = radius + f.body.radius
            if (dx * dx + dy * dy < r * r) action(f)
        }
    }

    private fun poisonArea(x: Float, y: Float, r: Float, dt: Float) {
        val d = stats.damage
        val dps = 14f * d * if (stats.perk(3)) 2f else 1f
        for (i in foes.indices) {
            val f = foes[i]; if (f.dead) continue
            val dx = f.x - x; val dy = f.y - y; val rr = r + f.body.radius
            if (dx * dx + dy * dy > rr * rr) continue
            if (theme.factor(SvElement.TOXIC) == 0f) { immune(f); continue }
            f.poison = 3f; f.poisonDps = max(f.poisonDps, dps)
            if (stats.perk(3) && !f.boss) f.chill = max(f.chill, .35f)
            hurt(f, 10f * d * dt, SvElement.TOXIC, x, y, 0f, true)
        }
    }

    // ═══ Dégâts ═══════════════════════════════════════════════════════════════════════════════

    /** Inflige des dégâts ; rend faux si la créature ignore cette nature. [quiet] : dégâts continus, sans éclair ni recul. */
    private fun hurt(f: SvFoe, amount: Float, e: SvElement, fromX: Float, fromY: Float, knock: Float, quiet: Boolean = false): Boolean {
        if (f.dead) return false
        val k = theme.factor(e)
        if (k == 0f) { if (!quiet) immune(f); return false }
        var dmg = amount * k
        var crit = false
        if (!quiet && stats.crit > 0f && rnd.nextFloat() < stats.crit) { dmg *= stats.critPower; crit = true }
        if (f.frozen > 0f) dmg *= 1.3f
        f.hp -= dmg
        if (!quiet) {
            f.hurt = 1f; f.flash = if (crit) .13f else .07f
            if (knock > 0f) {
                val dx = f.x - fromX; val dy = f.y - fromY; val d = sqrt(dx * dx + dy * dy).coerceAtLeast(.01f)
                f.kx += dx / d * knock / f.mass; f.ky += dy / d * knock / f.mass
            }
            spark(f.x, f.y, PxPal.of(e.color), if (crit) 4 else 1, 60f)
            if (crit) vfx.crit(f.x, f.y, PxVfx.tint(PxPal.of(e.color)), .55f, dir = 0, rays = false)
            sound(SvSfx.HIT, 0)
        }
        if (f.hp <= 0f) kill(f)
        return true
    }

    private fun immune(f: SvFoe) {
        if (f.immuneT > 0f) return
        f.immuneT = .45f
        spark(f.x, f.y, PxPal.GREY, 2, 50f)
        sound(SvSfx.IMMUNE, 3)
    }

    private fun kill(f: SvFoe) {
        f.dead = true; kills++
        val big = f.elite || f.boss || f.body.radius >= 11f
        val tint = art.tint(f.body)
        // Il éclate dans sa couleur : une croix blanche, une couronne déchiquetée, des gouttes.
        vfx.splatter(f.x, f.y, PxVfx.tint(tint[0]), (f.body.radius + 3f) / 9f)
        if (f.boss) vfx.nova(f.x, f.y, PxVfx.VOID, 3f)
        burst(f.x, f.y, if (f.boss) 40 else if (big) 14 else 6, tint, if (big) 110f else 80f)
        val value = (f.shards * shardMul).roundToInt().coerceAtLeast(1)
        // Chaque éclat porte un peu de charge pour le pouvoir de l'arme : il faut aller le chercher.
        val power = CHARGE_PER_SHARD * min(8, f.kind.shards) * if (f.elite) 3f else 1f
        if (f.boss || f.elite) { val n = if (f.boss) 14 else 5; for (k in 0 until n) pick(f.x, f.y, value / n + 1, false, 90f, power / n) }
        else pick(f.x, f.y, value, false, 30f, power)
        if (rnd.nextFloat() < (if (hp < stats.maxHp * .35f) .035f else .012f) || f.elite) pick(f.x, f.y, 0, true, 40f, 0f)
        when {
            f.boss -> { bossDown = true; boss = null; shake = 12f; stop(.35f, true); out.sfx(SvSfx.BOOM)
                for (k in 0 until 7) fx(FX_BOOM, f.x + rnd.nextInt(-22, 23), f.y + rnd.nextInt(-22, 23), 16f + rnd.nextInt(14), .5f, 0, delay = k * .09f)
                for (i in orbs.size - 1 downTo 0) spareOrbs.add(orbs[i]); orbs.clear() }
            f.elite -> { shake = max(shake, 5f); stop(.1f, true); fx(FX_BOOM, f.x, f.y, 20f, .4f, 0); sound(SvSfx.KILL_BIG, 1) }
            big -> { shake = max(shake, 2.5f); stop(.05f); sound(SvSfx.KILL_BIG, 1) }
            else -> { shake = max(shake, 1f); stop(.016f); sound(SvSfx.KILL, 1) }
        }
        val child = f.kind.child
        if (f.kind.ai == SvAi.SPLIT && child != null && foes.size < MAX_FOES) for (k in 0..1) {
            val c = spawn(theme.kinds.firstOrNull { it.look == child } ?: theme.swarm, f.x + if (k == 0) -5f else 5f, f.y, 1)
            c.kx = if (k == 0) -90f else 90f; c.ky = -30f + rnd.nextFloat() * 60f
        }
        // Ce que les paliers d'arme ajoutent à une mort.
        val d = stats.damage
        when (weapon.index) {
            1 -> if (stats.perk(2) && f.burn > 0f) {
                ring(f.x, f.y, 3f, 28f, .2f, PxPal.ORANGE)
                val x = f.x; val y = f.y
                for (i in foes.size - 1 downTo 0) {
                    if (i >= foes.size) continue
                    val o = foes[i]; if (o.dead) continue
                    val dx = o.x - x; val dy = o.y - y; val r = 28f + o.body.radius
                    if (dx * dx + dy * dy < r * r && hurt(o, 10f * d, SvElement.FIRE, x, y, 60f) && !o.dead) { o.burn = 2.5f; o.burnDps = max(o.burnDps, 7f * d) }
                }
            }
            2 -> if (stats.perk(2) && f.frozen > 0f) for (k in 0 until 6) shot(SHOT_SHARD, f.x, f.y, k * 1.047f + f.seed, 200f, .35f, 6f * d, 2.5f, 0)
            5 -> if (stats.perk(2) && f.poison > 0f) pool(f.x, f.y, 17f, 2.4f)
        }
    }

    // ═══ Créatures ════════════════════════════════════════════════════════════════════════════

    private fun spawn(kind: SvKind, x: Float, y: Float, scale: Int): SvFoe {
        val f = if (spare.isEmpty()) SvFoe() else spare.removeAt(spare.size - 1)
        val u = time / SvThemes.LENGTH
        f.id = nextId++; f.kind = kind; f.body = art.body(kind.look, scale)
        f.x = x; f.y = y; f.kx = 0f; f.ky = 0f
        f.elite = scale == 2; f.boss = kind.ai == SvAi.BOSS; f.dead = false
        f.maxHp = kind.hp * hpMul * (if (f.boss) 1f else 1f + HP_RAMP * u) * if (f.elite) 7f else 1f
        f.hp = f.maxHp
        f.damage = kind.damage * dmgMul * (1f + DAMAGE_RAMP * u) * if (f.elite) 1.5f else 1f
        f.speed = kind.speed * speedMul * (1f + SPEED_RAMP * u) * (.92f + rnd.nextFloat() * .16f)
        f.mass = kind.mass * if (f.elite) 3f else 1f
        f.shards = if (f.elite) 30 else kind.shards
        f.t = 0f; f.stride = rnd.nextFloat() * 40f; f.face = if (px < x) -1 else 1; f.seed = rnd.nextInt(1 shl 16)
        f.state = 0; f.stateT = if (kind.ai == SvAi.LEAP) rnd.nextFloat() * .5f else 0f; f.cooldown = 1f + rnd.nextFloat() * 1.5f; f.mode = 0
        f.windup = 0f; f.strike = 0f; f.hurt = 0f; f.flash = 0f; f.air = 0f
        f.burn = 0f; f.burnDps = 0f; f.poison = 0f; f.poisonDps = 0f; f.chill = 0f; f.frozen = 0f; f.stun = 0f; f.flameCd = 0f; f.immuneT = 0f
        foes.add(f)
        return f
    }

    private var edgeX = 0f; private var edgeY = 0f

    /** Pose dans ([edgeX], [edgeY]) un point de l'ombre qui entoure l'arène ; [u] parcourt son tour, de 0 à 4. */
    private fun edge(u: Float, extra: Float = 0f) {
        val k = ((u % 4f) + 4f) % 4f; val f = (k - k.toInt()) * 2f * ARENA - ARENA; val d = ARENA + 22f + extra
        when (k.toInt()) { 0 -> { edgeX = f; edgeY = -d }; 1 -> { edgeX = d; edgeY = f }; 2 -> { edgeX = -f; edgeY = d }; else -> { edgeX = -d; edgeY = -f } }
    }

    /** Un point de l'ombre que l'écran ne montre pas, autant que possible : les créatures arrivent, elles n'apparaissent pas. */
    private fun farEdge(extra: Float = 0f) {
        for (k in 0 until 8) {
            edge(rnd.nextFloat() * 4f, extra)
            if (abs(edgeX - px) > w / 2f + 12f || abs(edgeY - py) > h / 2f + 12f) return
        }
    }

    private fun director(dt: Float) {
        val u = time / SvThemes.LENGTH
        val cap = (CAP_START + CAP_RAMP * u).toInt().coerceAtMost(MAX_FOES - 20)
        spawnAcc += dt * (RATE_START + RATE_RAMP * u * sqrt(sqrt(u)) + .6f * sin(time * .21f))
        while (spawnAcc >= 1f) {
            spawnAcc -= 1f
            if (foes.size >= cap) { recycle(); continue }
            var total = 0f
            for (s in theme.slots) if (s.from <= time) total += weight(s)
            var pickAt = rnd.nextFloat() * total
            var chosen = theme.slots[0]
            for (s in theme.slots) if (s.from <= time) { pickAt -= weight(s); if (pickAt <= 0f) { chosen = s; break } }
            farEdge()
            spawn(chosen.kind, edgeX, edgeY, 1)
        }
        while (eventIndex < events.size && time >= events[eventIndex].first) {
            when (events[eventIndex].second) {
                EV_RUSH -> { val a = rnd.nextFloat() * 4f; val n = 14 + eventIndex * 2
                    for (k in 0 until n) { edge(a + (rnd.nextFloat() - .5f) * .7f, rnd.nextFloat() * 50f); spawn(theme.swarm, edgeX, edgeY, 1) } }
                EV_RING -> { val n = 24; val kind = theme.slots[0].kind
                    for (k in 0 until n) { edge(k * 4f / n); spawn(kind, edgeX, edgeY, 1) } }
                EV_ELITE -> { val n = if (time > 200f) 2 else 1
                    for (k in 0 until n) { farEdge(14f); spawn(theme.elite, edgeX, edgeY, 2) } }
                EV_WARN -> { warnT = 0f; out.sfx(SvSfx.WARN) }
                EV_BOSS -> { farEdge(30f); boss = spawn(theme.boss, edgeX, edgeY, 1).also { it.cooldown = 2f } }
            }
            if (events[eventIndex].second != EV_WARN) surgeT = MUSIC_SURGE
            eventIndex++
        }
    }

    /** Fait revenir par un autre bord la créature ordinaire la plus éloignée du héros, si l'écran ne la montre pas. */
    private fun recycle() {
        var far: SvFoe? = null; var best = 150f * 150f
        for (i in foes.indices) {
            val f = foes[i]; if (f.dead || f.boss || f.elite || f.state != 0) continue
            val dx = f.x - px; val dy = f.y - py
            if (abs(dx) < w / 2f + 16f && abs(dy) < h / 2f + 16f) continue
            val d = dx * dx + dy * dy
            if (d > best) { best = d; far = f }
        }
        val f = far ?: return
        farEdge()
        f.x = edgeX; f.y = edgeY; f.kx = 0f; f.ky = 0f; f.windup = 0f; f.strike = 0f
    }

    /** Une espèce nouvelle venue pèse plus lourd pendant vingt secondes : on la remarque quand elle arrive. */
    private fun weight(s: SvSlot): Float = s.weight * if (time - s.from < 20f && s.from > 0f) 2f else 1f

    private fun stepFoes(dt: Float) {
        val count = foes.size
        for (i in 0 until count) {
            val f = foes[i]; if (f.dead) continue
            f.t += dt
            f.hurt = max(0f, f.hurt - dt * 5f); f.flash -= dt; f.immuneT -= dt; f.flameCd -= dt
            if (f.state != 2 || f.kind.ai != SvAi.CHARGE && f.kind.ai != SvAi.BOSS) f.strike = max(0f, f.strike - dt * 2.4f)
            if (f.burn > 0f) {
                f.burn -= dt; hurt(f, f.burnDps * dt, SvElement.FIRE, f.x, f.y, 0f, true)
                if (rnd.nextFloat() < dt * 9f) particle(f.x + rnd.nextInt(-4, 5), f.y - rnd.nextInt(6), 0f, -30f, .3f, if (rnd.nextBoolean()) PxPal.ORANGE else PxPal.YELLOW, false)
                if (f.burn <= 0f) f.burnDps = 0f
            }
            if (!f.dead && f.poison > 0f) {
                f.poison -= dt; hurt(f, f.poisonDps * dt, SvElement.TOXIC, f.x, f.y, 0f, true)
                if (rnd.nextFloat() < dt * 6f) particle(f.x + rnd.nextInt(-4, 5), f.y - rnd.nextInt(6), 0f, -18f, .4f, PxPal.LIME, false)
                if (f.poison <= 0f) f.poisonDps = 0f
            }
            if (f.dead) continue
            f.chill = max(0f, f.chill - dt * .22f)
            f.x += f.kx * dt; f.y += f.ky * dt
            val damp = max(0f, 1f - dt * 9f); f.kx *= damp; f.ky *= damp
            if (f.frozen > 0f) { f.frozen -= dt; continue }
            if (f.stun > 0f) { f.stun -= dt; continue }
            ai(f, dt)
            f.x = f.x.coerceIn(-ARENA - 80f, ARENA + 80f); f.y = f.y.coerceIn(-ARENA - 80f, ARENA + 80f)
            if (f.dead || f.air > 5f) continue
            val dx = f.x - px; val dy = f.y - py; val r = f.body.radius + HERO_R
            if (dx * dx + dy * dy < r * r) {
                if (dashT > 0f) {
                    // La ruée bouscule : elle ouvre un passage dans la foule.
                    val d = sqrt(dx * dx + dy * dy).coerceAtLeast(.1f)
                    f.kx += dx / d * 260f / f.mass; f.ky += dy / d * 260f / f.mass
                    if (!f.boss) f.stun = max(f.stun, .35f)
                    f.flash = .06f
                } else hurtHero(f.damage, f.kind.ai.ordinal)
            }
        }
        // Les créatures ne s'empilent pas : elles se poussent, les lourdes bougent moins.
        if ((clock * 120f).toInt() and 1 == 0) for (i in 0 until foes.size) {
            val a = foes[i]; if (a.dead || a.air > 5f) continue
            for (j in i + 1 until foes.size) {
                val b = foes[j]; if (b.dead || b.air > 5f) continue
                val dx = b.x - a.x; if (dx > 40f || dx < -40f) continue
                val dy = b.y - a.y; if (dy > 40f || dy < -40f) continue
                val r = (a.body.radius + b.body.radius) * .85f
                val d2 = dx * dx + dy * dy
                if (d2 >= r * r || d2 < .0001f) continue
                val d = sqrt(d2); val push = (r - d) * .5f
                val wa = b.mass / (a.mass + b.mass); val wb = 1f - wa
                a.x -= dx / d * push * wa; a.y -= dy / d * push * wa
                b.x += dx / d * push * wb; b.y += dy / d * push * wb
            }
        }
        for (i in foes.size - 1 downTo 0) if (foes[i].dead) {
            val f = foes[i]
            if (f === target) target = null
            foes[i] = foes[foes.size - 1]; foes.removeAt(foes.size - 1); spare.add(f)
        }
    }

    private fun move(f: SvFoe, vx: Float, vy: Float, speed: Float, dt: Float) {
        val m = sqrt(vx * vx + vy * vy); if (m < .001f) return
        f.x += vx / m * speed * dt; f.y += vy / m * speed * dt
        f.stride += speed * dt
    }

    private fun ai(f: SvFoe, dt: Float) {
        val dx = px - f.x; val dy = py - f.y
        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(.01f)
        val ux = dx / dist; val uy = dy / dist
        val sp = f.speed * (1f - .55f * f.chill)
        if (f.state != 2 || f.kind.ai == SvAi.SHOOT) f.face = if (ux < -.1f) -1 else if (ux > .1f) 1 else f.face
        when (f.kind.ai) {
            SvAi.WALK, SvAi.TANK, SvAi.SPLIT -> move(f, ux, uy, sp, dt)
            SvAi.RUN -> { val s = if (f.seed and 1 == 0) .4f else -.4f; move(f, ux - uy * s, uy + ux * s, sp, dt) }
            SvAi.WEAVE -> { val s = sin(f.t * 3.2f + f.seed) * .95f; move(f, ux - uy * s, uy + ux * s, sp, dt) }
            SvAi.CHARGE -> when (f.state) {
                0 -> { move(f, ux, uy, sp, dt); f.cooldown -= dt; if (dist < 125f && f.cooldown <= 0f) { f.state = 1; f.stateT = 0f } }
                1 -> { f.stateT += dt; f.windup = min(1f, f.stateT / .7f)
                    if (f.stateT >= .7f) { f.state = 2; f.stateT = .55f; f.dirX = ux; f.dirY = uy; f.windup = 0f; f.strike = 1f } }
                else -> { f.stateT -= dt; f.strike = max(0f, f.stateT / .55f)
                    val v = 215f * (.5f + .5f * speedMul) * (1f - .5f * f.chill)
                    f.x += f.dirX * v * dt; f.y += f.dirY * v * dt; f.stride += v * dt
                    if (f.stateT <= 0f) { f.state = 0; f.cooldown = 1.3f } }
            }
            SvAi.SHOOT -> {
                if (dist > 150f) move(f, ux, uy, sp, dt) else if (dist < 90f) move(f, -ux, -uy, sp * .8f, dt)
                else { val s = if (f.seed and 1 == 0) 1f else -1f; move(f, -uy * s, ux * s, sp * .5f, dt) }
                f.cooldown -= dt
                if (f.state == 0) { if (f.cooldown <= 0f && dist < 200f) { f.state = 1; f.stateT = 0f } }
                else { f.stateT += dt; f.windup = min(1f, f.stateT / .6f)
                    if (f.stateT >= .6f) { orb(f.x + ux * f.body.radius, f.y + uy * f.body.radius, ux, uy, 84f, f.damage, false)
                        f.windup = 0f; f.strike = 1f; f.state = 0; f.cooldown = 2.4f + rnd.nextFloat() } }
            }
            SvAi.BOMB -> if (f.state == 0) { move(f, ux, uy, sp, dt); if (dist < 30f) { f.state = 1; f.stateT = 0f } }
            else { f.stateT += dt; f.windup = min(1f, f.stateT / .8f); move(f, ux, uy, sp * .3f, dt)
                if (f.stateT >= .8f) {
                    f.dead = true
                    fx(FX_BOOM, f.x, f.y, 36f, .4f, 0); shake = max(shake, 3f); out.sfx(SvSfx.BOOM)
                    if (dist < 36f + HERO_R) hurtHero(f.damage, SvAi.BOMB.ordinal)
                } }
            SvAi.LEAP -> when (f.state) {
                0 -> { f.stateT -= dt; if (f.stateT <= 0f) { f.state = 1; f.stateT = 0f } }
                1 -> { f.stateT += dt; f.windup = min(1f, f.stateT / .35f)
                    if (f.stateT >= .35f) { f.windup = 0f; f.state = 2; f.stateT = 0f; f.fromX = f.x; f.fromY = f.y
                        val reach = min(dist + 6f, 96f); f.toX = f.x + ux * reach; f.toY = f.y + uy * reach } }
                else -> { f.stateT += dt; val u = min(1f, f.stateT / .5f)
                    f.x = f.fromX + (f.toX - f.fromX) * u; f.y = f.fromY + (f.toY - f.fromY) * u
                    f.air = sin(u * PI.toFloat()) * 16f; f.stride += 60f * dt
                    if (u >= 1f) { f.air = 0f; f.state = 0; f.stateT = .6f / (1f - .5f * f.chill); f.strike = 1f
                        ring(f.x, f.y + f.body.foot - 2f, 2f, f.body.radius + 7f, .16f, PxPal.PALE) } }
            }
            SvAi.BOSS -> bossAi(f, dt, ux, uy, dist, sp)
        }
    }

    private fun bossAi(f: SvFoe, dt: Float, ux: Float, uy: Float, dist: Float, sp: Float) {
        val rage = f.hp < f.maxHp * .5f
        when (f.state) {
            0 -> {
                if (dist > f.body.radius) move(f, ux, uy, sp, dt)
                f.cooldown -= dt
                if (f.strike <= 0f) f.mode = 0
                if (f.cooldown <= 0f) { f.mode = 1 + (f.seed++ % 3 + 3) % 3; f.state = 1; f.stateT = 0f }
            }
            1 -> {
                val dur = if (f.mode == 1) .9f else .75f
                f.stateT += dt; f.windup = min(1f, f.stateT / dur)
                if (f.stateT >= dur) {
                    f.windup = 0f; f.strike = 1f
                    when (f.mode) {
                        1 -> { f.state = 2; f.stateT = .8f; f.dirX = ux; f.dirY = uy; out.sfx(SvSfx.DASH) }
                        2 -> {
                            val n = if (rage) 20 else 14; val a0 = rnd.nextFloat() * 6.283f
                            for (k in 0 until n) { val a = a0 + k * 6.283f / n; orb(f.x, f.y, cos(a), sin(a), 66f, f.damage * .7f, false) }
                            for (k in -1..1) { val a = atan2(uy, ux) + k * .22f; orb(f.x, f.y, cos(a), sin(a), 95f, f.damage, true) }
                            out.sfx(SvSfx.CANNON); f.state = 0; f.cooldown = if (rage) 1.8f else 2.6f
                        }
                        else -> {
                            val n = if (rage) 9 else 6
                            for (k in 0 until n) if (foes.size < MAX_FOES) {
                                val a = k * 6.283f / n; val c = spawn(theme.swarm, f.x + cos(a) * (f.body.radius + 6f), f.y + sin(a) * (f.body.radius + 6f), 1)
                                c.kx = cos(a) * 120f; c.ky = sin(a) * 120f
                            }
                            ring(f.x, f.y, 6f, f.body.radius + 20f, .3f, PxPal.PINK)
                            out.sfx(SvSfx.WARN); f.state = 0; f.cooldown = if (rage) 1.8f else 2.6f
                        }
                    }
                }
            }
            else -> {
                f.stateT -= dt; f.strike = max(0f, f.stateT / .8f)
                val v = if (rage) 200f else 170f
                f.x += f.dirX * v * dt; f.y += f.dirY * v * dt; f.stride += v * dt
                if (f.stateT <= 0f) { f.state = 0; f.cooldown = if (rage) 1.6f else 2.4f }
            }
        }
    }

    private fun orb(x: Float, y: Float, ux: Float, uy: Float, speed: Float, damage: Float, big: Boolean) {
        if (orbs.size >= 120) return
        val o = if (spareOrbs.isEmpty()) Orb() else spareOrbs.removeAt(spareOrbs.size - 1)
        o.x = x; o.y = y; o.vx = ux * speed; o.vy = uy * speed; o.life = 5f; o.damage = damage; o.big = big
        orbs.add(o)
    }

    // ═══ Projectiles, flammes, flaques ════════════════════════════════════════════════════════

    private fun stepShots(dt: Float) {
        for (i in shots.size - 1 downTo 0) {
            if (i >= shots.size) continue
            val s = shots[i]
            s.life -= dt
            var gone = s.life <= 0f
            if (s.kind == SHOT_BLOB) {
                val u = 1f - (s.life / s.max).coerceIn(0f, 1f)
                s.x = s.fromX + (s.toX - s.fromX) * u; s.y = s.fromY + (s.toY - s.fromY) * u
                if (gone) { val r = if (stats.perk(1)) 44f else 34f; pool(s.toX, s.toY, r, 4.2f); spark(s.toX, s.toY, PxPal.LIME, 6, 60f); splash(s.toX, s.toY, r, 26f * stats.damage) }
            } else {
                s.x += s.vx * dt; s.y += s.vy * dt
                for (j in foes.indices) {
                    val f = foes[j]; if (f.dead) continue
                    val dx = f.x - s.x; val r = f.body.radius + s.radius
                    if (dx > r || dx < -r) continue
                    val dy = f.y - f.air - s.y
                    if (dy > r || dy < -r || dx * dx + dy * dy > r * r) continue
                    var seen = false
                    for (k in 0 until s.hits) if (s.hit[k] == f.id) { seen = true; break }
                    if (seen) continue
                    if (s.hits < s.hit.size) s.hit[s.hits++] = f.id
                    when (s.kind) {
                        SHOT_BULLET -> hurt(f, s.damage, SvElement.IMPACT, s.x - s.vx, s.y - s.vy, 75f)
                        SHOT_SHARD -> if (hurt(f, s.damage, SvElement.FROST, s.x - s.vx, s.y - s.vy, 40f) && !f.dead) chill(f, .34f)
                        else -> hurt(f, s.damage, SvElement.SHOCK, s.x - s.vx, s.y - s.vy, 230f)
                    }
                    if (s.pierce <= 0) { gone = true; break }
                    s.pierce--
                }
                if (gone && s.kind == SHOT_BALL) blast(s.x, s.y, if (stats.perk(1)) 60f else 46f, 48f * stats.damage, stats.perk(3))
            }
            if (gone) { shots[i] = shots[shots.size - 1]; shots.removeAt(shots.size - 1); spareShots.add(s) }
        }
    }

    /** L'éclaboussure d'une spore qui tombe : des dégâts de poison immédiats, dans tout le rayon. */
    private fun splash(x: Float, y: Float, radius: Float, damage: Float) {
        ring(x, y, 3f, radius, .18f, PxPal.LIME)
        vfx.splatter(x, y, PxRamps.JADE, radius / 16f)
        for (i in foes.size - 1 downTo 0) {
            if (i >= foes.size) continue
            val f = foes[i]; if (f.dead) continue
            val dx = f.x - x; val dy = f.y - y; val r = radius + f.body.radius
            if (dx * dx + dy * dy < r * r) hurt(f, damage, SvElement.TOXIC, x, y, 40f)
        }
    }

    /** L'explosion du boulet. [cluster] : trois petites explosions la suivent. */
    private fun blast(x: Float, y: Float, radius: Float, damage: Float, cluster: Boolean) {
        fx(FX_BOOM, x, y, radius, .35f, 0); shake = max(shake, 2.6f); sound(SvSfx.BOOM, 1)
        for (i in foes.size - 1 downTo 0) {
            if (i >= foes.size) continue
            val f = foes[i]; if (f.dead) continue
            val dx = f.x - x; val dy = f.y - y; val r = radius + f.body.radius
            if (dx * dx + dy * dy < r * r && hurt(f, damage, SvElement.SHOCK, x, y, 170f) && !f.dead && !f.boss && stats.perk(2)) f.stun = max(f.stun, .6f)
        }
        if (cluster) for (k in 0 until 3) {
            val a = k * 2.094f + rnd.nextFloat()
            fx(FX_BLAST, x + cos(a) * radius * .8f, y + sin(a) * radius * .8f, radius * .6f, 0f, 0, delay = .12f + k * .06f)
        }
    }

    private fun chill(f: SvFoe, amount: Float) {
        if (f.boss) { f.chill = min(.6f, f.chill + amount * .4f); return }
        f.chill += amount * if (f.elite) .5f else 1f
        if (f.chill >= 1f) {
            f.chill = 0f; f.frozen = 1.7f * if (stats.perk(3)) 1.5f else 1f
            vfx.impact(f.x, f.y, PxRamps.ICE, (f.body.radius + 2f) / 8f, dir = 0)
            sound(SvSfx.FREEZE, 1)
        }
    }

    private fun stepFlames(dt: Float) {
        val d = stats.damage
        for (i in flames.size - 1 downTo 0) {
            val fl = flames[i]
            fl.life -= dt
            fl.x += fl.vx * dt; fl.y += fl.vy * dt
            val damp = max(0f, 1f - dt * 2.2f); fl.vx *= damp; fl.vy *= damp
            if (fl.life <= 0f) { flames[i] = flames[flames.size - 1]; flames.removeAt(flames.size - 1); spareFlames.add(fl); continue }
            for (j in foes.indices) {
                val f = foes[j]; if (f.dead || f.flameCd > 0f) continue
                val dx = f.x - fl.x; val r = f.body.radius + 7f
                if (dx > r || dx < -r) continue
                val dy = f.y - fl.y
                if (dy > r || dy < -r || dx * dx + dy * dy > r * r) continue
                f.flameCd = .1f
                if (hurt(f, 6f * d, SvElement.FIRE, px, py, 22f) && !f.dead) { f.burn = 2.5f; f.burnDps = max(f.burnDps, 8f * d * if (stats.perk(3)) 2f else 1f) }
            }
        }
    }

    private fun stepOrbs(dt: Float) {
        for (i in orbs.size - 1 downTo 0) {
            val o = orbs[i]
            o.life -= dt; o.x += o.vx * dt; o.y += o.vy * dt
            val dx = o.x - px; val dy = o.y - py; val r = (if (o.big) 4.5f else 2.5f) + HERO_R
            var gone = o.life <= 0f
            if (!gone && dx * dx + dy * dy < r * r && invuln <= 0f) { hurtHero(o.damage); gone = true }
            // Un coup peut avoir vidé la liste (seconde chance) ou fini la partie.
            if (status != Status.PLAYING || i >= orbs.size) return
            if (gone) { orbs[i] = orbs[orbs.size - 1]; orbs.removeAt(orbs.size - 1); spareOrbs.add(o) }
        }
    }

    private fun pool(x: Float, y: Float, r: Float, life: Float) {
        if (pools.size >= 24) pools.removeAt(0)
        pools.add(Pool().also { it.x = x; it.y = y; it.r = r; it.life = life })
    }

    private fun stepPools(dt: Float) {
        for (i in pools.size - 1 downTo 0) {
            val p = pools[i]
            p.life -= dt
            if (p.life <= 0f) { pools.removeAt(i); continue }
            poisonArea(p.x, p.y, p.r, dt)
        }
    }

    // ═══ Ce qui se ramasse ════════════════════════════════════════════════════════════════════

    private fun pick(x: Float, y: Float, value: Int, heart: Boolean, scatter: Float, charge: Float) {
        if (!heart && picks.size >= 150) {
            // Trop d'éclats au sol : celui-ci grossit un éclat déjà là.
            val p = picks[rnd.nextInt(picks.size)]
            if (!p.heart) { p.value += value; p.charge += charge; return }
        }
        val p = if (sparePicks.isEmpty()) Pick() else sparePicks.removeAt(sparePicks.size - 1)
        val a = rnd.nextFloat() * 6.283f; val s = rnd.nextFloat() * scatter
        p.x = x; p.y = y; p.vx = cos(a) * s; p.vy = sin(a) * s; p.value = value; p.heart = heart; p.t = 0f; p.charge = charge
        picks.add(p)
    }

    private fun stepPicks(dt: Float) {
        val pull = status == Status.CLEARED
        if (status == Status.DEAD) return
        for (i in picks.size - 1 downTo 0) {
            val p = picks[i]
            p.t += dt
            val dx = px - p.x; val dy = py - p.y; val d2 = dx * dx + dy * dy
            if (p.t > .25f && (pull || d2 < stats.magnet * stats.magnet)) {
                val d = sqrt(d2).coerceAtLeast(.1f); val v = if (pull) 420f else 250f
                p.vx = dx / d * v; p.vy = dy / d * v
            } else { val damp = max(0f, 1f - dt * 6f); p.vx *= damp; p.vy *= damp }
            p.x += p.vx * dt; p.y += p.vy * dt
            if (p.t > .25f && d2 < 9f * 9f) {
                if (p.heart) { hp = min(stats.maxHp, hp + stats.maxHp * .22f); out.sfx(SvSfx.HEART); ring(px, py, 3f, 16f, .25f, PxPal.PINK) }
                else { shardsGot += p.value; addCharge(p.charge); shardFlash = .12f; sound(SvSfx.PICK, 2) }
                picks[i] = picks[picks.size - 1]; picks.removeAt(picks.size - 1); sparePicks.add(p)
            }
        }
    }

    // ═══ Effets ═══════════════════════════════════════════════════════════════════════════════

    private fun fx(kind: Int, x: Float, y: Float, r: Float, dur: Float, color: Int, x2: Float = 0f, y2: Float = 0f, delay: Float = 0f) {
        // Les explosions et les éclairs sont dessinés par le générateur d'effets. L'explosion garde son Fx, sans dessin,
        // pour le bruit qu'elle fait quand elle part en retard.
        when (kind) {
            FX_BOOM -> vfx.blast(x, y, PxVfx.HOT, r / 11f, delay)
            FX_BOLT -> { vfx.bolt(x, y, x2, y2, PxVfx.GOLD, .8f, delay); return }
        }
        if (fxs.size >= 160) return
        val e = if (spareFx.isEmpty()) Fx() else spareFx.removeAt(spareFx.size - 1)
        e.kind = kind; e.x = x; e.y = y; e.r = r; e.dur = dur; e.t = 0f; e.color = color; e.x2 = x2; e.y2 = y2; e.delay = delay
        fxs.add(e)
    }

    private fun ring(x: Float, y: Float, r0: Float, r1: Float, dur: Float, color: Int) = fx(FX_RING, x, y, r1, dur, color, r0)

    private fun stepFx(dt: Float) {
        for (i in fxs.size - 1 downTo 0) {
            if (i >= fxs.size) continue
            val e = fxs[i]
            if (e.delay > 0f) {
                e.delay -= dt
                if (e.delay <= 0f) {
                    if (e.kind == FX_BLAST) { e.kind = FX_POP; e.dur = .02f; blast(e.x, e.y, e.r, 12f * stats.damage, false) }
                    else if (e.kind == FX_BOOM) sound(SvSfx.BOOM, 1)
                }
                continue
            }
            e.t += dt
            if (e.t >= e.dur) { fxs[i] = fxs[fxs.size - 1]; fxs.removeAt(fxs.size - 1); spareFx.add(e) }
        }
        for (i in 0 until PARTS) {
            if (pLife[i] <= 0f) continue
            pLife[i] -= dt
            pX[i] += pVx[i] * dt; pY[i] += pVy[i] * dt
            val damp = max(0f, 1f - dt * 4f); pVx[i] *= damp; pVy[i] *= damp
        }
    }

    private fun particle(x: Float, y: Float, vx: Float, vy: Float, life: Float, color: Int, big: Boolean) {
        val i = pNext; pNext = (pNext + 1) % PARTS
        pX[i] = x; pY[i] = y; pVx[i] = vx; pVy[i] = vy; pLife[i] = life; pColor[i] = color; pBig[i] = big
    }

    private fun spark(x: Float, y: Float, color: Int, n: Int, speed: Float) {
        for (k in 0 until n) {
            val a = rnd.nextFloat() * 6.283f; val s = speed * (.5f + rnd.nextFloat())
            particle(x, y, cos(a) * s, sin(a) * s, .12f + rnd.nextFloat() * .14f, color, false)
        }
    }

    private fun burst(x: Float, y: Float, n: Int, colors: IntArray, speed: Float) {
        for (k in 0 until n) {
            val a = rnd.nextFloat() * 6.283f; val s = speed * (.35f + rnd.nextFloat())
            particle(x, y, cos(a) * s, sin(a) * s, .25f + rnd.nextFloat() * .35f, colors[k % colors.size], k % 3 == 0)
        }
    }

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    private var camX = 0; private var camY = 0

    fun draw(s: PxScreen) {
        val reach = ARENA + MARGIN
        camX = if (w >= reach * 2f) -w / 2 else floor(px - w / 2f).toInt().coerceIn(-reach.toInt(), reach.toInt() - w)
        camY = if (h >= reach * 2f) -h / 2 else floor(py - h / 2f).toInt().coerceIn(-reach.toInt(), reach.toInt() - h)
        ground(s)
        // Flaques et nuage de poison, au ras du sol.
        for (i in pools.indices) { val p = pools[i]; puddle(s, p.x - camX, p.y - camY, p.r * min(1f, p.life * 2f), clock + i) }
        if (miasmaT > 0f) puddle(s, px - camX, py - camY, 64f * min(1f, miasmaT * 2f), clock)
        for (i in picks.indices) {
            val p = picks[i]
            val bob = if (((clock * 4f + p.x * .1f).toInt() and 1) == 0) 0f else 1f
            s.blitC(if (p.heart) art.heart else if (p.value >= 8) art.shardBig else art.shard, p.x - camX, p.y - camY - bob)
        }
        // Les créatures du fond d'abord : celle qui est plus bas passe devant.
        sortFoes()
        var heroDrawn = false
        for (i in foes.indices) {
            val f = foes[i]
            if (!heroDrawn && f.y > py) { hero(s); heroDrawn = true }
            foe(s, f)
        }
        if (!heroDrawn) hero(s)
        drawShots(s)
        for (i in flames.indices) {
            val f = flames[i]; val u = f.life / f.max
            val c = if (u > .7f) PxPal.CREAM else if (u > .45f) PxPal.YELLOW else if (u > .22f) PxPal.ORANGE else PxPal.RED
            s.disc(f.x - camX, f.y - camY, 1.5f + (1f - u) * 3.5f, c)
        }
        effects(s)
        val pulse = (clock * 8f).toInt() and 1
        for (i in orbs.indices) { val o = orbs[i]; s.blitC(if (o.big) art.orbsBig[pulse] else art.orbs[pulse], o.x - camX, o.y - camY) }
        hud(s)
    }

    private fun ground(s: PxScreen) {
        // Hors de l'arène, l'ombre : c'est de là que sortent les créatures.
        val ax0 = (-ARENA - camX).toInt(); val ax1 = (ARENA - camX).toInt(); val ay0 = (-ARENA - camY).toInt(); val ay1 = (ARENA - camY).toInt()
        for (y in 0 until h) {
            if (y < ay0 || y >= ay1) { strip(s, tileDark, y, 0, w); continue }
            strip(s, tile, y, max(0, ax0), min(w, ax1))
            if (ax0 > 0) strip(s, tileDark, y, 0, min(w, ax0))
            if (ax1 < w) strip(s, tileDark, y, max(0, ax1), w)
        }
        s.frame(ax0 - 2, ay0 - 2, ax1 - ax0 + 4, ay1 - ay0 + 4, PxPal.BLACK); s.frame(ax0 - 1, ay0 - 1, ax1 - ax0 + 2, ay1 - ay0 + 2, theme.ground[2])
        if (props.isEmpty()) return
        val c0x = Math.floorDiv(camX - 24, CELL); val c1x = Math.floorDiv(camX + w + 24, CELL)
        val c0y = Math.floorDiv(camY - 24, CELL); val c1y = Math.floorDiv(camY + h + 24, CELL)
        for (cy in c0y..c1y) for (cx in c0x..c1x) {
            var hsh = cx * 374761393 + cy * 668265263
            hsh = (hsh xor (hsh ushr 13)) * 1274126177; hsh = (hsh xor (hsh ushr 16)) and 0x7fffffff
            if (hsh % 100 >= 58) continue
            val p = props[(hsh / 100) % props.size]
            val wx = cx * CELL + (hsh / 7) % (CELL - 16) + 8; val wy = cy * CELL + (hsh / 431) % (CELL - 16) + 8
            if (abs(wx) < ARENA - 12 && abs(wy) < ARENA - 12) s.blitC(p, (wx - camX).toFloat(), (wy - camY).toFloat())
        }
    }

    /** Copie dans la ligne [y] de l'écran, de [x0] à [x1], le morceau de dalle qui s'y trouve. */
    private fun strip(s: PxScreen, from: IntArray, y: Int, x0: Int, x1: Int) {
        if (x0 >= x1) return
        val t = AT; val row = Math.floorMod(camY + y, t) * t
        var x = x0; var tx = Math.floorMod(camX + x0, t)
        while (x < x1) { val n = min(t - tx, x1 - x); System.arraycopy(from, row + tx, s.buf, y * s.w + x, n); x += n; tx = 0 }
    }

    private fun puddle(s: PxScreen, cx: Float, cy: Float, r: Float, phase: Float) {
        val ix = cx.roundToInt(); val iy = cy.roundToInt(); val ir = r.toInt()
        val dark = PxPal.of('d'); val mid = PxPal.GREEN
        for (dy in -ir..ir) for (dx in -ir..ir) {
            val d2 = dx * dx + dy * dy
            if (d2 > r * r) continue
            val x = ix + dx; val y = iy + dy
            if (d2 > (r - 1.5f) * (r - 1.5f)) s.px(x, y, mid) else if ((x + y + camX + camY) and 1 == 0) s.px(x, y, dark)
        }
        for (k in 0 until 3) {
            val a = phase * (1.3f + k * .4f) + k * 2.1f
            s.px((cx + cos(a) * r * .5f).roundToInt(), (cy + sin(a * 1.3f) * r * .5f).roundToInt(), PxPal.LIME)
        }
    }

    private fun sortFoes() {
        for (i in 1 until foes.size) {
            val f = foes[i]; var j = i - 1
            while (j >= 0 && foes[j].y > f.y) { foes[j + 1] = foes[j]; j-- }
            foes[j + 1] = f
        }
    }

    private fun foe(s: PxScreen, f: SvFoe) {
        val sx = f.x - camX; val sy = f.y - camY
        val body = f.body
        val margin = body.halfWidth * 1.6f + 20f
        if (sx < -margin || sx > w + margin || sy < -margin - 20f || sy > h + margin) return
        val mirror = f.face < 0
        pose.t = f.t; pose.stride = f.stride; pose.windup = f.windup; pose.strike = f.strike; pose.hurt = f.hurt
        pose.hp = (f.hp / f.maxHp).coerceIn(0f, 1f); pose.mode = f.mode; pose.seed = f.seed
        val dx = px - f.x; val dy = py - f.y; val d = sqrt(dx * dx + dy * dy).coerceAtLeast(.01f)
        pose.aimX = dx / d * if (mirror) -1f else 1f; pose.aimY = dy / d
        pen.reset()
        if (f.frozen <= 0f) body.look.anim(pen, pose)
        if (f.air > 0f) pen.lift(f.air / body.scale)
        val lift = pen.lift * body.scale
        SvArt.shadow(s, sx, sy + body.foot - 1f, body.halfWidth * (1f - min(.5f, lift / 50f)), shadowColor, camX + camY)
        val flash = when {
            f.flash > 0f -> PxPal.WHITE
            f.frozen > 0f -> if (f.frozen < .4f && (clock * 20f).toInt() and 1 == 0) 0 else PxPal.CYAN
            else -> 0
        }
        pen.paint(s, body, sx, sy, mirror, flash)
        val top = sy + body.top - lift
        if (f.elite) { val a = clock * 3f + f.seed; for (k in 0 until 3) s.px((sx + cos(a + k * 2.094f) * (body.radius + 5f)).roundToInt(), (sy + sin(a + k * 2.094f) * (body.radius + 5f) * .5f).roundToInt(), PxPal.YELLOW) }
        if (f.stun > 0f) for (k in 0 until 2) s.px((sx + cos(clock * 9f + k * 3.14f) * 5f).roundToInt(), (top - 3f + sin(clock * 9f + k * 3.14f) * 1.5f).roundToInt(), PxPal.YELLOW)
        if (f.chill > .2f && f.frozen <= 0f) s.px(sx.roundToInt(), (top - 2f).roundToInt(), PxPal.CYAN)
        if (f.immuneT > 0f) {
            // L'arme n'y fait rien : sa nature barrée s'affiche au-dessus de la créature.
            val icon = art.elements[weapon.element.ordinal]
            val ix = (sx - icon.w / 2f).roundToInt(); val iy = (top - icon.h - 3f).roundToInt()
            s.blit(icon, ix, iy, PxPal.GREY)
            s.line(ix - 1, iy + icon.h, ix + icon.w, iy - 1, PxPal.RED); s.line(ix, iy + icon.h, ix + icon.w + 1, iy - 1, PxPal.RED)
        }
    }

    private fun hero(s: PxScreen) {
        if (status == Status.DEAD) return
        val sx = px - camX; val sy = py - camY
        SvArt.shadow(s, sx, sy + art.hero.foot - 1f, 6f, shadowColor, camX + camY)
        if (invuln > 0f && dashT <= 0f && hurtT <= 0f && (clock * 16f).toInt() and 1 == 0 && status == Status.PLAYING) return
        val gun = art.weapons[weapon.index][SvArt.dir16(aimX, aimY)]
        val gx = sx + aimX * (8f - recoil * 2f); val gy = sy + 1f + aimY * (7f - recoil * 2f)
        if (aimY < -.3f) s.blitC(gun, gx, gy)
        heroPose.t = clock; heroPose.stride = stride; heroPose.mode = if (moving || dashT > 0f) 1 else 0; heroPose.hurt = max(0f, hurtT / .35f)
        pen.reset(); art.hero.look.anim(pen, heroPose)
        pen.paint(s, art.hero, sx, sy, face < 0, if (hurtT > .2f) PxPal.WHITE else if (dashT > 0f) PxPal.AQUA else 0)
        if (aimY >= -.3f) s.blitC(gun, gx, gy)
    }

    private fun drawShots(s: PxScreen) {
        for (i in shots.indices) {
            val b = shots[i]; val x = b.x - camX; val y = b.y - camY
            when (b.kind) {
                SHOT_BULLET -> { val m = 1f / 270f
                    s.line((x - b.vx * m * 5f).roundToInt(), (y - b.vy * m * 5f).roundToInt(), x.roundToInt(), y.roundToInt(), PxPal.ORANGE)
                    s.line((x - b.vx * m * 2f).roundToInt(), (y - b.vy * m * 2f).roundToInt(), x.roundToInt(), y.roundToInt(), PxPal.CREAM)
                    s.px(x.roundToInt(), y.roundToInt(), PxPal.WHITE) }
                SHOT_SHARD -> { val ix = x.roundToInt(); val iy = y.roundToInt()
                    s.px(ix, iy - 1, PxPal.CYAN); s.px(ix - 1, iy, PxPal.SKY); s.px(ix + 1, iy, PxPal.SKY); s.px(ix, iy + 1, PxPal.BLUE); s.px(ix, iy, PxPal.WHITE) }
                SHOT_BALL -> { s.disc(x, y, 5f, PxPal.BLACK); s.disc(x, y, 4f, PxPal.of('q')); s.disc(x - 1f, y - 1f, 2f, PxPal.of('r')); s.px((x - 1).roundToInt(), (y - 2).roundToInt(), PxPal.CREAM) }
                else -> { val u = 1f - b.life / b.max; val lift = sin(u * PI.toFloat()) * 18f
                    SvArt.shadow(s, x, y, 3f, shadowColor, camX + camY)
                    s.disc(x, y - lift, 3f, PxPal.BLACK); s.disc(x, y - lift, 2f, PxPal.LIME); s.px(x.roundToInt() - 1, (y - lift).roundToInt() - 1, PxPal.CREAM) }
            }
        }
    }

    private fun effects(s: PxScreen) {
        vfx.draw(s, -camX, -camY)
        for (i in fxs.indices) {
            val e = fxs[i]; if (e.delay > 0f) continue
            val x = e.x - camX; val y = e.y - camY; val u = e.t / e.dur
            when (e.kind) {
                FX_RING -> { val r = e.x2 + (e.r - e.x2) * sqrt(u); s.ring(x, y, r, e.color, u > .6f); if (u < .5f) s.ring(x, y, r - 1f, e.color, true) }
                FX_POP -> s.disc(x, y, e.r * (.7f + .3f * u), e.color)
                FX_GHOST -> { pen.reset(); art.hero.look.anim(pen, heroPose); if (((x + y).toInt() and 1) == 0 || u < .5f) pen.paint(s, art.hero, x, y, e.color == 1, if (u < .5f) PxPal.TEAL else PxPal.DEEP) }
            }
        }
        for (i in 0 until PARTS) {
            if (pLife[i] <= 0f) continue
            val x = (pX[i] - camX).roundToInt(); val y = (pY[i] - camY).roundToInt()
            if (pBig[i] && pLife[i] > .15f) s.rect(x, y, 2, 2, pColor[i]) else s.px(x, y, pColor[i])
        }
    }


    private fun hud(s: PxScreen) {
        // Le temps qu'il reste à tenir : un compte à rebours, rien d'autre (une barre se lirait comme une jauge d'expérience).
        val left = max(0f, SvThemes.LENGTH - time)
        val sec = kotlin.math.ceil(left).toInt()
        if (sec != timeShown) { timeShown = sec; timeText = out.text(SvText.TIME, sec / 60, sec % 60) }
        s.text(font, timeText, w / 2, 8, if (left < 30f) PxPal.YELLOW else PxPal.WHITE, 1, 2, PxPal.BLACK)
        // La vie, en haut à gauche, et une petite jauge sous le héros dès qu'il est blessé.
        val ratio = (hp / stats.maxHp).coerceIn(0f, 1f)
        val barW = 78
        s.rect(9, 9, barW + 4, 9, PxPal.BLACK); s.rect(10, 10, barW + 2, 7, PxPal.NAVY)
        val hc = if (ratio < .3f && (clock * 6f).toInt() and 1 == 0) PxPal.WHITE else if (ratio < .3f) PxPal.RED else PxPal.FLAME
        s.rect(11, 11, (barW * ratio).roundToInt(), 5, hc); s.rect(11, 11, (barW * ratio).roundToInt(), 1, PxPal.ORANGE)
        if (shardsGot != shardShown) { shardShown = shardsGot; shardText = out.text(SvText.NUMBER, shardsGot) }
        s.blit(art.shard, 10, 21, if (shardFlash > 0f) PxPal.WHITE else 0); s.text(font, shardText, 18, 21, if (shardFlash > 0f) PxPal.WHITE else PxPal.AQUA, 0, 1, PxPal.BLACK)
        if (ratio < 1f && status == Status.PLAYING) {
            val x = (px - camX).roundToInt() - 7; val y = (py - camY + art.hero.foot + 3f).roundToInt()
            s.rect(x - 1, y - 1, 16, 4, PxPal.BLACK); s.rect(x, y, (14 * ratio).roundToInt(), 2, if (ratio < .3f) PxPal.RED else PxPal.LIME)
        }
        val b = boss
        if (b != null && !b.dead) {
            val bw = min(220, w - 60); val x = (w - bw) / 2; val y = 28
            s.rect(x - 1, y - 1, bw + 2, 7, PxPal.BLACK); s.rect(x, y, bw, 5, PxPal.MAROON)
            s.rect(x, y, (bw * (b.hp / b.maxHp).coerceIn(0f, 1f)).roundToInt(), 5, PxPal.PINK); s.rect(x, y, (bw * (b.hp / b.maxHp).coerceIn(0f, 1f)).roundToInt(), 1, PxPal.WHITE)
            // Une flèche au bord de l'écran quand il est hors champ.
            val bx = b.x - camX; val by = b.y - camY
            if (bx < 0 || bx > w || by < 0 || by > h) {
                val ax = bx.coerceIn(8f, w - 8f); val ay = by.coerceIn(40f, h - 8f)
                if ((clock * 5f).toInt() and 1 == 0) s.disc(ax, ay, 3f, PxPal.PINK)
                s.ring(ax, ay, 4f, PxPal.BLACK)
            }
        }
        if (hurtT > 0f) { val c = PxPal.RED; s.shade(0, 0, w, 6, c, 2); s.shade(0, h - 6, w, 6, c, 2); s.shade(0, 0, 6, h, c, 2); s.shade(w - 6, 0, 6, h, c, 2) }
        else if (ratio < .3f && status == Status.PLAYING && (clock * 3f).toInt() and 1 == 0) { s.shade(0, 0, w, 3, PxPal.MAROON, 2); s.shade(0, h - 3, w, 3, PxPal.MAROON, 2) }
    }

    /** Ce que la ruée attend encore, de 0 (prête) à 1. */
    val dashWait: Float get() = (dashCd / stats.dashCooldown).coerceIn(0f, 1f)

    companion object {
        const val HERO_R = 4f
        /** Demi-côté de l'arène, et ce que l'écran montre de l'ombre autour. */
        const val ARENA = 300f
        /**
         * La musique : le temps de la boucle où elle passe à 1, puis à 2 ; la durée du cran donné par un événement ; la
         * distance et le nombre d'ennemis qui cernent le héros ; la vie sous laquelle il est en danger.
         */
        const val MUSIC_CALM = 20f; const val MUSIC_FULL = 90f; const val MUSIC_SURGE = 10f
        const val MUSIC_NEAR = 80f; const val MUSIC_CROWD = 12; const val LOW_HP = .3f
        private const val MARGIN = 26f
        const val DASH_TIME = .16f
        const val DASH_SPEED = 520f
        const val AUTO_RANGE = 185f
        /** Part du pouvoir que rend un éclat de la plus petite créature. */
        const val CHARGE_PER_SHARD = .012f
        const val MAX_FOES = 190
        // La montée d'une boucle, du début (u = 0) à la fin (u = 1) : vie des créatures, naissances par seconde, foule permise.
        const val HP_RAMP = 4f
        const val DAMAGE_RAMP = 1.2f
        const val SPEED_RAMP = .4f
        const val RATE_START = 2f
        const val RATE_RAMP = 8f
        const val CAP_START = 60f
        const val CAP_RAMP = 110f
        private const val PARTS = 420
        private const val AT = SvArt.TILE
        private const val CELL = 72
        private val INTERVAL = floatArrayOf(.17f, .05f, .45f, .33f, .72f, .45f)
        private const val SHOT_BULLET = 0; private const val SHOT_SHARD = 1; private const val SHOT_BALL = 2; private const val SHOT_BLOB = 3
        private const val FX_RING = 0; private const val FX_POP = 1; private const val FX_BOOM = 2; private const val FX_BOLT = 3; private const val FX_GHOST = 4; private const val FX_BLAST = 5
        private const val EV_RUSH = 0; private const val EV_RING = 1; private const val EV_ELITE = 2; private const val EV_WARN = 3; private const val EV_BOSS = 4
    }
}
