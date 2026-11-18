package com.Atom2Universe.app.games.cosmorun

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Ce que l'écran affiche par-dessus la course. Fabriqué sur le fil du dessin, lu sur le fil de l'interface. */
class CosmoHud(
    val score: Int, val atoms: Int, val distance: Float,
    /** Part restante de chaque bonus à durée, de 0 à 1, dans l'ordre de [CosmoRunGame.Power]. */
    val powers: FloatArray,
    val shield: Boolean,
    /** Décompte avant la reprise après une pause, en secondes (0 = on court). */
    val countdown: Float,
)

/**
 * La scène : la partie, plus tout ce qui la met en valeur sans changer les règles (secousses, éclats,
 * poussière, gardien, sons). Vit sur le fil du dessin ; l'écran n'en reçoit que des messages.
 */
class CosmoRunStage(private val sfx: CosmoRunSfx) {
    interface Listener {
        fun onHud(hud: CosmoHud)
        fun onGameOver(hud: CosmoHud)
        fun onRecord()
        /** 0 : léger (bonus), 1 : choc. */
        fun onHaptic(strength: Int)
    }

    class Particle {
        var x = 0f; var y = 0f; var z = 0f; var vx = 0f; var vy = 0f; var vz = 0f
        var life = 0f; var span = 1f; var size = .1f; var color = 0
        /** Trait de vitesse : un ruban couché dans le sens de la course. */
        var streak = false
        var gravity = 0f
    }

    val game = CosmoRunGame()
    var listener: Listener? = null
    /** Menu : personne ne court, le personnage fait face à la caméra. */
    var hangar = true; private set
    @Volatile var paused = false
    /** La boutique est ouverte en bas de l'écran : la caméra remonte le personnage pour qu'on le voie en entier. */
    @Volatile var shop = false
    var clock = 0f; private set
    /** Phase de la foulée, en radians. */
    var stride = 0f; private set
    var shake = 0f; private set
    var flash = 0f; private set
    var flashColor = 0xFFFFFF; private set
    /** Temps écoulé depuis la fin de la course (animation de chute), 0 tant qu'on court. */
    var deathTime = 0f; private set
    /** Position du gardien par rapport au joueur : il s'approche quand on trébuche. */
    var wardenZ = -12f; private set
    var wardenX = -1.2f; private set
    var countdown = 0f; private set
    /** Élan de la caméra : part de la vitesse au-delà du minimum, lissée. */
    var rush = 0f; private set
    val particles = Array(160) { Particle() }
    private var particleIndex = 0
    private val random = Random(7)
    private var hitStop = 0f
    private var hudTimer = 0f
    private var notified = false
    private var atomStreak = 0
    private var sinceAtom = 9f
    private var intro = 0f
    private var streakTimer = 0f
    private var dustTimer = 0f

    init {
        game.onEvent = { event, value -> onEvent(event, value) }
        game.enterHangar()
    }

    fun start() {
        hangar = false; paused = false; notified = false
        shake = 0f; flash = 0f; deathTime = 0f; hitStop = 0f; countdown = 0f
        atomStreak = 0; sinceAtom = 9f; intro = 1.6f; wardenZ = -3.6f; rush = 0f
        particles.forEach { it.life = 0f }
        game.start()
        publish()
    }

    fun enterHangar() {
        hangar = true; paused = false; deathTime = 0f; shake = 0f; flash = 0f; countdown = 0f; wardenZ = -12f
        particles.forEach { it.life = 0f }
        game.enterHangar()
    }

    /** Reprise après une pause : trois secondes pour reposer le doigt. */
    fun resumeWithCountdown() { paused = false; if (game.isRunning) countdown = 3f }

    fun hud() = CosmoHud(game.score, game.atomsCollected, game.distance, floatArrayOf(
        game.magnetTime / CosmoRunGame.MAGNET_TIME, game.flyTime / CosmoRunGame.JET_TIME,
        game.bootsTime / CosmoRunGame.BOOTS_TIME, game.doubleTime / CosmoRunGame.DOUBLE_TIME, 0f),
        game.shield, countdown)

    private fun publish() { listener?.onHud(hud()) }

    fun step(dt: Float) {
        val running = game.isRunning && !paused
        sfx.setHum(running && countdown <= 0f, (game.speed - CosmoRunGame.MIN_SPEED) / (CosmoRunGame.MAX_SPEED * 1.25f - CosmoRunGame.MIN_SPEED))
        // La musique s'étoffe avec la distance : batterie à 150 m, basse à 450 m, mélodie à 900 m.
        sfx.setMusic(running, when { game.distance > 900f -> 40; game.distance > 450f -> 25; game.distance > 150f -> 12; else -> 0 }, dt)
        if (paused) return
        clock += dt
        if (hangar) return
        flash = max(0f, flash - dt)
        shake = max(0f, shake - dt)
        sinceAtom += dt
        if (hitStop > 0f) hitStop = max(0f, hitStop - dt)
        else if (countdown > 0f) { countdown = max(0f, countdown - dt); if (countdown == 0f) publish() }
        else game.update(dt)

        if (game.isRunning && hitStop <= 0f && countdown <= 0f) {
            stride += dt * (13f + game.speed * .36f)
            intro = max(0f, intro - dt)
            ambient(dt)
        }
        if (game.isGameOver) deathTime += dt
        val target = (game.speed - CosmoRunGame.MIN_SPEED) / (CosmoRunGame.MAX_SPEED - CosmoRunGame.MIN_SPEED) + if (game.flying) .5f else 0f
        rush += (target.coerceIn(0f, 1.5f) - rush) * min(1f, dt * 2f)

        // Le gardien : sur les talons après un accrochage et au départ, loin derrière sinon.
        val near = game.wardenTime > 0f || intro > 0f || game.caught
        val goal = when { game.caught -> -1.0f; game.wardenTime > 0f -> -2.3f - (1f - game.wardenTime / CosmoRunGame.WARDEN_TIME) * 1.2f; intro > 0f -> -3.6f; else -> -12f }
        wardenZ += (goal - wardenZ) * min(1f, dt * if (near) 5f else 1.6f)
        val side = if (game.laneTarget <= 0) 1.15f else -1.15f
        wardenX += ((if (game.caught) 0f else side) - wardenX) * min(1f, dt * 3f)

        val travelled = if (game.isRunning && hitStop <= 0f && countdown <= 0f) game.speed * dt else 0f
        for (p in particles) if (p.life > 0f) {
            p.life -= dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt - if (p.streak) 0f else travelled * .85f
            p.vy -= p.gravity * dt
            if (p.y < .03f && p.gravity > 0f) { p.y = .03f; p.vy = -p.vy * .35f }
        }
        hudTimer += dt
        if (hudTimer >= .1f) { hudTimer = 0f; if (!game.isGameOver) publish() }
        if (game.isGameOver && !notified && deathTime > 1.5f) { notified = true; listener?.onGameOver(hud()) }
    }

    /** Traits de vitesse sur les côtés, poussière sous les pieds, flammes du jetpack. */
    private fun ambient(dt: Float) {
        val fast = ((game.speed - 19f) / 10f).coerceIn(0f, 1.2f)
        streakTimer -= dt
        if (fast > 0f && streakTimer <= 0f) {
            streakTimer = .05f / fast.coerceAtLeast(.25f)
            val p = next()
            val side = if (random.nextBoolean()) 1f else -1f
            p.x = side * (4.6f + random.nextFloat() * 5f); p.y = .3f + random.nextFloat() * 3.4f; p.z = 60f + random.nextFloat() * 30f
            p.vx = 0f; p.vy = 0f; p.vz = -game.speed * 2.2f
            p.life = .9f; p.span = .9f; p.size = 2.5f + fast * 4f; p.color = 0xFFFFFF; p.streak = true; p.gravity = 0f
        }
        dustTimer -= dt
        val px = CosmoRunGame.laneX(game.laneF)
        if (dustTimer <= 0f && game.grounded && (game.isSliding || fast > .2f)) {
            dustTimer = if (game.isSliding) .025f else .07f
            emit(1, px + (random.nextFloat() - .5f) * .5f, game.playerY + .08f, -.2f, 0xF4F7FF, 1.2f, .16f, .32f, 0f)
        }
        if (game.flying && dustTimer <= 0f) {
            dustTimer = .02f
            emit(2, px, game.playerY + .7f, -.5f, 0xFFB74A, 1.6f, .2f, .35f, 0f)
        }
    }

    private fun next(): Particle = particles[particleIndex++ % particles.size].also { it.streak = false }

    private fun emit(count: Int, x: Float, y: Float, z: Float, color: Int, speed: Float, size: Float, life: Float, gravity: Float) {
        repeat(count) {
            val p = next()
            val a = random.nextFloat() * 6.283f
            val up = random.nextFloat()
            p.x = x; p.y = y; p.z = z
            p.vx = cos(a) * speed * (.4f + random.nextFloat() * .6f)
            p.vy = (.2f + up) * speed
            p.vz = sin(a) * speed * .5f
            p.life = life * (.6f + random.nextFloat() * .4f); p.span = p.life
            p.size = size * (.6f + random.nextFloat() * .6f); p.color = color; p.gravity = gravity
        }
    }

    private fun burst(color: Int, count: Int, speed: Float = 5f) {
        emit(count, CosmoRunGame.laneX(game.laneF), game.playerY + .9f, .1f, color, speed, .2f, .6f, 9f)
    }

    private fun onEvent(event: CosmoRunGame.Event, value: Int) {
        when (event) {
            CosmoRunGame.Event.ATOM -> {
                if (sinceAtom > .7f) atomStreak = 0
                sinceAtom = 0f
                emit(3, CosmoRunGame.laneX(game.laneF), game.playerY + 1f, .2f, 0xFFE27A, 2.6f, .13f, .35f, 0f)
                sfx.play(CosmoSound.ATOM, .75f, CosmoRunSynth.LADDER[atomStreak++ % CosmoRunSynth.LADDER.size], 20L)
            }
            CosmoRunGame.Event.POWER -> {
                burst(POWER_COLORS[value], 26, 6f); flash = .22f; flashColor = POWER_COLORS[value]
                when (CosmoRunGame.Power.entries[value]) {
                    CosmoRunGame.Power.MAGNET -> sfx.play(CosmoSound.MAGNET)
                    CosmoRunGame.Power.JETPACK -> { sfx.play(CosmoSound.OVERDRIVE); sfx.play(CosmoSound.JET, .8f) }
                    CosmoRunGame.Power.BOOTS -> sfx.play(CosmoSound.SHIELD_GET, 1f, 1.3f)
                    CosmoRunGame.Power.DOUBLE -> sfx.play(CosmoSound.MISSION)
                    CosmoRunGame.Power.SHIELD -> sfx.play(CosmoSound.SHIELD_GET)
                }
                listener?.onHaptic(0)
            }
            CosmoRunGame.Event.POWER_END -> sfx.play(CosmoSound.GRAZE, .6f)
            CosmoRunGame.Event.SHIELD_BREAK -> {
                flash = .3f; flashColor = 0x7CF3FF; burst(0x9FE8FF, 30, 7f); shake = .2f; hitStop = .05f
                sfx.play(CosmoSound.SHIELD_BREAK); listener?.onHaptic(1)
            }
            CosmoRunGame.Event.STUMBLE -> {
                flash = .4f; flashColor = 0xFF527D; burst(0xFFFFFF, 18); shake = .32f; hitStop = .06f
                sfx.play(CosmoSound.STUMBLE); sfx.play(CosmoSound.WARDEN, .5f); listener?.onHaptic(1)
            }
            CosmoRunGame.Event.CRASH, CosmoRunGame.Event.CAUGHT -> {
                flash = .5f; flashColor = 0xFF527D; burst(0xFFFFFF, 34, 8f); burst(0xFFD23F, 16, 6f); shake = .5f; hitStop = .1f
                sfx.play(CosmoSound.STUMBLE); sfx.play(CosmoSound.GAME_OVER, .8f); listener?.onHaptic(1)
                publish()
            }
            CosmoRunGame.Event.SMASH -> { burst(0xFF8A2A, 14, 7f); sfx.play(CosmoSound.SMASH, .7f, cooldownMs = 40L) }
            CosmoRunGame.Event.JUMP -> sfx.play(CosmoSound.JUMP, .7f, if (game.bootsTime > 0f) 1.25f else 1f, 60L)
            CosmoRunGame.Event.AIR_JUMP -> {
                // Un petit nuage sous les pieds, et le saut une note plus haut.
                emit(9, CosmoRunGame.laneX(game.laneF), game.playerY + .05f, 0f, 0xFFFFFF, 2.6f, .2f, .32f, 0f)
                emit(4, CosmoRunGame.laneX(game.laneF), game.playerY + .05f, 0f, 0x7CF3FF, 1.8f, .14f, .4f, 0f)
                sfx.play(CosmoSound.JUMP, .7f, 1.45f)
            }
            CosmoRunGame.Event.SHORTCUT -> {
                burst(0x9DFFB0, 14, 4f)
                sfx.play(CosmoSound.LANE, .6f); sfx.play(CosmoSound.SECTOR, .5f, 1.3f)
                listener?.onHaptic(0)
            }
            CosmoRunGame.Event.LAND -> {
                emit(6, CosmoRunGame.laneX(game.laneF), game.playerY + .06f, 0f, 0xF4F7FF, 2.2f, .2f, .35f, 0f)
                sfx.play(CosmoSound.LAND, if (value == 1) .8f else .45f, cooldownMs = 60L)
            }
            CosmoRunGame.Event.SLIDE -> sfx.play(CosmoSound.SLIDE, .6f, cooldownMs = 120L)
            CosmoRunGame.Event.LANE -> sfx.play(CosmoSound.LANE, .5f, cooldownMs = 40L)
            CosmoRunGame.Event.RECORD -> {
                burst(0xFFD23F, 40, 8f); flash = .2f; flashColor = 0xFFD23F
                sfx.play(CosmoSound.MISSION, .9f, 1.15f); listener?.onRecord()
            }
            CosmoRunGame.Event.ZONE -> sfx.play(CosmoSound.SECTOR, .8f)
            CosmoRunGame.Event.EXPRESS -> sfx.play(CosmoSound.HORN, .8f, cooldownMs = 400L)
        }
    }

    companion object {
        val POWER_COLORS = intArrayOf(0xFF4D5E, 0xFF9A2E, 0x5BE37D, 0xFFD23F, 0x4FC3FF)
    }
}
