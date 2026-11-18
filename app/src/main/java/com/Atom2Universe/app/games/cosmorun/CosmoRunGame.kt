package com.Atom2Universe.app.games.cosmorun

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Simulation en mètres, indépendante du rendu et d'Android. Toutes les mutations se font sur un seul fil
 * (celui du dessin).
 *
 * Trois voies, plus une quatrième de temps en temps sur un côté ([Shortcut]). Le monde est fait de boîtes :
 * chaque objet occupe une voie, un intervalle en z (son bord avant [Entity.z], sa [Entity.length]) et un
 * intervalle de hauteur. Le joueur reste en z = 0 ; il saute (deux fois de suite s'il le veut), glisse et
 * court sur le dos des chenilles, où l'on monte par une feuille ou d'un double saut.
 *
 * Un accrochage (flanc d'une navette, barrière effleurée) fait trébucher et rapproche le gardien ; un
 * second avant qu'il ne reparte, ou un choc de face, termine la course.
 */
class CosmoRunGame(private val random: Random = Random.Default) {
    companion object {
        const val NUM_LANES = 3
        const val LANE_WIDTH = 2.2f
        const val MIN_SPEED = 15f
        const val MAX_SPEED = 30f
        /** La piste existe jusqu'à cette avance, en mètres. */
        const val HORIZON = 165f
        const val GRAVITY = 34f
        const val JUMP_SPEED = 10.9f
        const val BOOTS_JUMP_SPEED = 15.8f
        /** Le second saut, en l'air : un peu moins fort que le premier, mais il suffit pour le dos d'une chenille. */
        const val AIR_JUMP_SPEED = 9.4f
        /** Raccourci : rangées pendant lesquelles la haie est ouverte, à l'entrée puis à la sortie. */
        const val SHORTCUT_ENTRY_ROWS = 3
        const val SHORTCUT_EXIT_ROWS = 4
        /** Longueur minimale, en rangées, du passage difficile que le raccourci évite. */
        const val SHORTCUT_ROWS = 30
        const val DIVE_SPEED = 26f
        const val SLIDE_TIME = .52f
        const val LANE_TIME = .11f
        const val COYOTE_TIME = .08f
        const val JUMP_BUFFER = .12f
        const val STAND_HEIGHT = 1.7f
        const val SLIDE_HEIGHT = .75f
        const val PLAYER_HALF = .3f
        const val WAGON_HEIGHT = 2.6f
        /** Dénivelé qu'on gravit sans sauter : une rampe, jamais un mur. */
        const val STEP = .35f
        private const val HALF_HAZARD = .95f
        /** Tolérance en faveur du joueur : on frôle sans être touché. */
        private const val FORGIVE = .15f
        /** Demi-largeur du sol sous les pieds : pas de trou entre deux toits voisins. */
        private const val SUPPORT_HALF = 1.15f
        /** Une barrière touchée du bout du pied fait trébucher au lieu d'arrêter la course. */
        private const val CLIP = .45f
        const val WARDEN_TIME = 6f
        const val HIT_GRACE = .5f
        const val SHIELD_GRACE = .8f
        const val STUMBLE_SLOW = .9f
        const val MAGNET_TIME = 10f
        const val JET_TIME = 7f
        const val BOOTS_TIME = 10f
        const val DOUBLE_TIME = 12f
        const val FLY_HEIGHT = 6.4f
        /** Une navette qui roule vient vers le joueur : elle avance [EXPRESS_K] fois plus vite que la piste. */
        const val EXPRESS_K = 1.5f
        /** Avance (dans le repère de la piste) à laquelle une navette qui roule entre en scène. */
        const val EXPRESS_SPAWN = 100f
        const val ZONE_LENGTH = 500
        fun laneX(lane: Float) = (lane - 1f) * LANE_WIDTH
        /** La course accélère vite au début, puis de moins en moins : 20 m/s à 500 m, 24 à 1 000 m, 28 à 2 000 m. */
        fun baseSpeed(distance: Float) =
            MIN_SPEED + (MAX_SPEED - MIN_SPEED) * (1f - kotlin.math.exp(-distance.coerceAtLeast(0f) / 1100f))
    }

    enum class EntityType(val depth: Float, val yMin: Float, val yMax: Float,
                          val hazard: Boolean = false, val solid: Boolean = false) {
        WAGON(0f, 0f, WAGON_HEIGHT, solid = true),
        EXPRESS(0f, 0f, WAGON_HEIGHT, solid = true),
        RAMP(0f, 0f, WAGON_HEIGHT, solid = true),
        /** La plante qui ferme le bout d'un raccourci : on ne passe ni dessus ni au travers. */
        WALL(0f, 0f, 9f, solid = true),
        /** Barrière : se saute. */
        LOW(.5f, 0f, .95f, hazard = true),
        /** Portique : on glisse dessous. */
        HIGH(.4f, 1.15f, 2.5f, hazard = true),
        ATOM(.4f, 0f, 0f), POWER(.5f, 0f, 0f);
        val blocking get() = hazard || solid
        val pickup get() = !blocking
    }
    enum class Power { MAGNET, JETPACK, BOOTS, DOUBLE, SHIELD }
    enum class Event { ATOM, POWER, POWER_END, SHIELD_BREAK, STUMBLE, CRASH, CAUGHT, SMASH,
        JUMP, AIR_JUMP, LAND, SLIDE, LANE, SHORTCUT, RECORD, ZONE, EXPRESS }

    /**
     * Un raccourci : une quatrième voie, sur un côté, le temps d'un passage difficile. Elle est vide (ni
     * obstacle ni atome) et une haie la sépare de la piste : on n'y entre que par une ouverture étroite
     * ([from]..[entryEnd]), on n'en sort que par une autre ([exitFrom]..[to]), et une plante la ferme au
     * bout. Toutes les distances se mesurent le long de la piste, comme [distance].
     */
    class Shortcut(val side: Int, val start: Float, val from: Float, val entryEnd: Float) {
        var exitFrom = Float.MAX_VALUE; internal set
        var to = Float.MAX_VALUE; internal set
        /** Jusqu'où la voie est posée : elle s'allonge tant que le passage difficile n'est pas fini. */
        var end = entryEnd; internal set
        val lane get() = if (side < 0) -1 else NUM_LANES
        fun entryOpen(distance: Float) = distance in from..entryEnd
        fun open(distance: Float) = entryOpen(distance) || distance in exitFrom..to
    }

    class Entity(val type: EntityType, val lane: Int, var z: Float, val length: Float,
                 val baseY: Float = 0f, lift: Float = 0f, val variant: Int = 0) {
        var x = laneX(lane.toFloat())
        /** Hauteur du centre (objets à ramasser). */
        var y = baseY + lift
        var attracting = false
        var dead = false
        /** Navette qui roule : son klaxon a retenti. */
        var warned = false
        /** Nom du motif d'où vient l'objet (diagnostic). */
        var source = ""
        val zCenter get() = z + length / 2f
        val top get() = baseY + type.yMax
        val power get() = Power.entries[variant % Power.entries.size]
        /** Hauteur du dessus praticable à la distance [zAhead] du bord avant. */
        fun topAt(zAhead: Float): Float = when (type) {
            EntityType.RAMP -> baseY + WAGON_HEIGHT * (zAhead / length).coerceIn(0f, 1f)
            else -> top
        }
    }

    val entities = ArrayList<Entity>(260)
    var onEvent: ((Event, Int) -> Unit)? = null
    var laneTarget = 1; private set
    var laneF = 1f; private set
    /** Hauteur des pieds. */
    var playerY = 0f; private set
    var vy = 0f; private set
    var grounded = true; private set
    var slideTime = 0f; private set
    val isSliding get() = slideTime > 0f
    val isJumping get() = !grounded
    val playerHeight get() = if (isSliding) SLIDE_HEIGHT else STAND_HEIGHT
    /** Hauteur de ce qui porte le joueur (sol ou toit) : pour l'ombre et la caméra. */
    var supportY = 0f; private set
    var distance = 0f; private set
    var speed = MIN_SPEED; private set
    var atomsCollected = 0; private set
    var shield = false; private set
    var magnetTime = 0f; private set
    var flyTime = 0f; private set
    var bootsTime = 0f; private set
    var doubleTime = 0f; private set
    /** Après le vol : on redescend, intouchable, jusqu'au sol. */
    var landing = false; private set
    var wardenTime = 0f; private set
    var invincibleTime = 0f; private set
    /** Temps écoulé depuis le dernier trébuchement (pour l'animation). */
    var sinceStumble = 99f; private set
    var isRunning = false; private set
    var isGameOver = false; private set
    var caught = false; private set
    var bestScore = 0; private set
    var crashType = EntityType.WAGON; private set
    var lastHitSource = ""; private set
    /** Distance du record : la piste y dresse une arche. */
    var bestDistance = 0f
    private var recordPassed = false
    val zone get() = distance.toInt() / ZONE_LENGTH
    val score get() = scoreF.toInt()
    val flying get() = flyTime > 0f
    val onRoof get() = grounded && playerY > STEP
    /** Le second saut a servi : il revient en touchant le sol. */
    var airJumped = false; private set
    /** Temps écoulé depuis le second saut (pour la pirouette). */
    var sinceAirJump = 99f; private set
    var shortcut: Shortcut? = null; private set
    val inShortcut get() = laneTarget !in 0 until NUM_LANES

    private val director = CosmoRunDirector(random)
    private var scoreF = 0f
    private var slowTime = 0f
    private var coyote = 0f
    private var jumpBuffer = 0f
    private var diving = false
    private var scrapeLock = 0f
    private var frontier = 0f
    private var lastPowerAt = 0f
    private var nextPowerGap = 0f
    private var lastPower = -1
    private var expressLane = -1
    private var expressFrom = 0f
    private var expressLength = 0f
    private var expressPending = false
    private var reservedUntil = 0f
    private var nextExpressAt = 0f
    private var flightRequested = false
    private var shortcutBuilding = false
    private var shortcutRows = 0
    private var nextShortcutAt = 0f
    /** Pour les tests : aucune navette qui roule. */
    var expressEnabled = true
    /** Pour les tests : aucun raccourci. */
    var shortcutEnabled = true
    /** Pour les tests : rien ne touche le joueur, pour dérouler la piste telle qu'elle est posée. */
    internal var ghost = false

    /** Pour les tests : un raccourci posé à la main. */
    internal fun placeShortcut(side: Int, from: Float, entryEnd: Float, exitFrom: Float, to: Float) {
        val sc = Shortcut(side, from - 5f, from, entryEnd)
        sc.exitFrom = exitFrom; sc.to = to; sc.end = to + 3f
        shortcut = sc
        entities.add(Entity(EntityType.WALL, sc.lane, sc.end - distance, 3f))
    }

    fun initBestScore(saved: Int) { bestScore = maxOf(bestScore, saved) }

    fun start() {
        entities.clear()
        laneTarget = 1; laneF = 1f
        playerY = 0f; vy = 0f; grounded = true; slideTime = 0f; coyote = 0f; jumpBuffer = 0f; diving = false
        supportY = 0f; airJumped = false; sinceAirJump = 99f
        distance = 0f; speed = MIN_SPEED; atomsCollected = 0; scoreF = 0f
        recordPassed = bestDistance <= 0f
        shield = false; magnetTime = 0f; flyTime = 0f; bootsTime = 0f; doubleTime = 0f; landing = false
        wardenTime = 0f; invincibleTime = 0f; sinceStumble = 99f
        slowTime = 0f; scrapeLock = 0f
        director.reset()
        frontier = 34f
        lastPowerAt = -160f; nextPowerGap = 300f; lastPower = -1
        expressLane = -1; expressPending = false; reservedUntil = 0f; nextExpressAt = 520f + random.nextFloat() * 150f
        shortcut = null; shortcutBuilding = false; shortcutRows = 0; nextShortcutAt = 330f + random.nextFloat() * 110f
        isRunning = true; isGameOver = false; caught = false
        spawnAhead()
    }

    /** Le menu : personne ne court, la piste est vide. */
    fun enterHangar() {
        start()
        isRunning = false
        entities.clear()
        shortcut = null; shortcutBuilding = false
    }

    fun moveLeft() = changeLane(-1)
    fun moveRight() = changeLane(1)
    private fun changeLane(direction: Int) {
        if (!isRunning) return
        val next = laneTarget + direction
        val main = 0 until NUM_LANES
        val sc = shortcut
        val allowed = when {
            // Dans le raccourci : on ne revient vers la piste que par une ouverture de la haie.
            laneTarget !in main -> sc != null && next in main && sc.open(distance)
            next in main -> true
            // Vers le raccourci : seulement par son entrée, et les pieds sur terre.
            else -> sc != null && next == sc.lane && !flying && !landing && sc.entryOpen(distance)
        }
        // Un geste impossible ne fait rien.
        if (!allowed) return
        val entering = next !in main
        laneTarget = next
        onEvent?.invoke(if (entering) Event.SHORTCUT else Event.LANE, next)
    }

    fun jump() {
        if (!isRunning || flying) return
        when {
            grounded || coyote > 0f -> startJump()
            !landing && !airJumped -> airJump()
            else -> jumpBuffer = JUMP_BUFFER
        }
    }

    /** Le double saut : une seconde impulsion en l'air, une seule fois avant de retoucher le sol. */
    private fun airJump() {
        vy = AIR_JUMP_SPEED
        airJumped = true; diving = false; sinceAirJump = 0f; jumpBuffer = 0f
        onEvent?.invoke(Event.AIR_JUMP, laneTarget)
    }

    fun slide() {
        if (!isRunning || flying) return
        if (grounded) {
            if (!isSliding) onEvent?.invoke(Event.SLIDE, laneTarget)
            slideTime = SLIDE_TIME
        } else if (!landing) {
            // Plongeon : chute rapide, puis glissade à l'atterrissage.
            vy = min(vy, -DIVE_SPEED); diving = true
        }
    }

    private fun startJump() {
        vy = if (bootsTime > 0f) BOOTS_JUMP_SPEED else JUMP_SPEED
        grounded = false; slideTime = 0f; coyote = 0f; jumpBuffer = 0f; airJumped = false
        onEvent?.invoke(Event.JUMP, laneTarget)
    }

    fun update(dt: Float) {
        if (!isRunning || !dt.isFinite() || dt <= 0f) return
        // Sous-pas bornés : même une image lente ne traverse pas un obstacle sans collision.
        var remaining = dt.coerceAtMost(.25f)
        while (remaining > 0f && isRunning) {
            val step = min(remaining, 1f / 120f)
            tick(step)
            remaining -= step
        }
    }

    private fun tick(dt: Float) {
        val oldZone = zone
        val base = baseSpeed(distance)
        val target = base * (if (flying) 1.25f else 1f) * (if (slowTime > 0f) .72f else 1f)
        speed += (target - speed) * min(1f, dt * 4f)
        val travelled = speed * dt
        distance += travelled
        scoreF += travelled * if (doubleTime > 0f) 2f else 1f
        if (!recordPassed && distance >= bestDistance) { recordPassed = true; onEvent?.invoke(Event.RECORD, 0) }
        if (zone != oldZone) onEvent?.invoke(Event.ZONE, zone)

        magnetTime = expire(magnetTime, dt, Power.MAGNET)
        bootsTime = expire(bootsTime, dt, Power.BOOTS)
        doubleTime = expire(doubleTime, dt, Power.DOUBLE)
        invincibleTime = max(0f, invincibleTime - dt)
        slowTime = max(0f, slowTime - dt)
        scrapeLock = max(0f, scrapeLock - dt)
        wardenTime = max(0f, wardenTime - dt)
        sinceStumble += dt
        sinceAirJump += dt
        val sc = shortcut
        // Hors de la piste sans raccourci sous les pieds (son bout est dépassé) : on y revient.
        if (inShortcut && (sc == null || distance > sc.end + 3.5f)) laneTarget = laneTarget.coerceIn(0, NUM_LANES - 1)
        if (sc != null && distance > sc.end + 40f) shortcut = null
        laneF += (laneTarget - laneF).coerceIn(-dt / LANE_TIME, dt / LANE_TIME)
        vertical(dt)

        if (expressPending && expressFrom - distance <= EXPRESS_SPAWN) {
            expressPending = false
            entities.add(Entity(EntityType.EXPRESS, expressLane, (expressFrom - distance) * EXPRESS_K,
                expressLength * EXPRESS_K, variant = random.nextInt(4)).also { it.source = "express" })
        }
        if (!moveEntities(travelled, dt)) return
        spawnAhead()
    }

    private fun expire(time: Float, dt: Float, power: Power): Float {
        if (time <= 0f) return 0f
        val left = max(0f, time - dt)
        if (left == 0f) onEvent?.invoke(Event.POWER_END, power.ordinal)
        return left
    }

    /** Sol sous le joueur : le plus haut dessus praticable qu'il a les pieds assez haut pour gravir. */
    private fun groundHeight(): Float {
        var ground = 0f
        val px = laneX(laneF)
        for (e in entities) {
            if (!e.type.solid || e.dead) continue
            if (abs(px - e.x) >= SUPPORT_HALF) continue
            if (e.z > 0f || e.z + e.length < 0f) continue
            val top = e.topAt(-e.z)
            if (playerY >= top - STEP && top > ground) ground = top
        }
        return ground
    }

    private fun vertical(dt: Float) {
        jumpBuffer = max(0f, jumpBuffer - dt)
        val wasSliding = slideTime > 0f
        slideTime = max(0f, slideTime - dt)
        // Une glissade dure tant qu'un portique est au-dessus ; on n'en déclenche jamais une toute seule.
        if (wasSliding && slideTime <= 0f && grounded && underGate()) slideTime = .02f
        val ground = groundHeight()
        supportY = ground
        if (flying) {
            flyTime = max(0f, flyTime - dt)
            playerY += (FLY_HEIGHT - playerY) * min(1f, dt * 3.5f)
            vy = 0f; grounded = false
            if (flyTime == 0f) { landing = true; onEvent?.invoke(Event.POWER_END, Power.JETPACK.ordinal) }
            return
        }
        if (grounded) {
            if (ground < playerY - .02f) {
                // Le dessus s'arrête : on tombe, avec un court instant pour sauter quand même.
                grounded = false; vy = 0f; coyote = COYOTE_TIME
            } else playerY = ground
            if (grounded && jumpBuffer > 0f) startJump()
        }
        if (!grounded) {
            coyote = max(0f, coyote - dt)
            vy -= GRAVITY * dt * if (landing) .55f else 1f
            playerY += vy * dt
            if (playerY <= ground && vy <= 0f) {
                playerY = ground; vy = 0f; grounded = true; airJumped = false
                onEvent?.invoke(Event.LAND, if (diving) 1 else 0)
                if (landing) { landing = false; invincibleTime = max(invincibleTime, 1f) }
                if (diving) { diving = false; slideTime = SLIDE_TIME }
                if (jumpBuffer > 0f) startJump()
            }
        }
    }

    private fun underGate(): Boolean {
        val px = laneX(laneF)
        for (e in entities) {
            if (e.type != EntityType.HIGH || e.dead) continue
            if (abs(e.baseY - supportY) > .5f) continue
            if (abs(px - e.x) < HALF_HAZARD + PLAYER_HALF - FORGIVE && e.z < .3f && e.z + e.length > -.3f) return true
        }
        return false
    }

    /** Faux si la partie vient de se terminer. */
    private fun moveEntities(travelled: Float, dt: Float): Boolean {
        val px = laneX(laneF)
        val bodyTop = playerY + playerHeight
        val untouchable = flying || landing || ghost
        var removeAny = false
        for (e in entities) {
            if (e.dead) continue
            val previousZ = e.z
            e.z -= travelled * if (e.type == EntityType.EXPRESS) EXPRESS_K else 1f
            val length = e.length
            if (e.z + length < -14f) { e.dead = true; removeAny = true; continue }
            if (e.type == EntityType.EXPRESS && !e.warned && e.z < speed * 3.2f) {
                e.warned = true; onEvent?.invoke(Event.EXPRESS, e.lane)
            }
            if (e.type.pickup) {
                if (collectPickup(e, px, bodyTop, dt)) { e.dead = true; removeAny = true }
                continue
            }
            if (untouchable) continue
            val overlapsZ = e.z < .3f && e.z + length > -.3f
            val overlapsX = abs(px - e.x) < HALF_HAZARD + PLAYER_HALF - FORGIVE
            if (!overlapsZ || !overlapsX) continue
            if (e.type.solid) {
                val top = e.topAt(.3f - e.z)
                if (playerY >= top - STEP) continue
                // De côté, en changeant de voie : on rebondit et on trébuche. De face : la course s'arrête.
                val sideways = previousZ < .3f && abs(laneF - laneTarget) > .001f
                if (sideways) {
                    if (scrapeLock <= 0f) { bounce(e, px); if (invincibleTime <= 0f && !stumble(e)) return false }
                    continue
                }
                if (invincibleTime > 0f || scrapeLock > 0f) { pushOut(e); continue }
                if (!crash(e)) return false
                pushOut(e)
            } else {
                val top = e.top
                val bottom = e.baseY + e.type.yMin
                if (playerY >= top || bodyTop <= bottom) continue
                if (invincibleTime > 0f) continue
                val clipped = e.type == EntityType.LOW && playerY > top - CLIP
                val alive = if (clipped) stumble(e) else crash(e)
                if (!alive) return false
                smash(e); removeAny = true
            }
        }
        if (removeAny) entities.removeAll { it.dead }
        // Le vol sème ses atomes : jamais pendant qu'on parcourt la liste.
        if (flightRequested) { flightRequested = false; startFlight() }
        return true
    }

    /** Renvoie le joueur du côté d'où il vient, jamais vers la navette qu'il frôle. */
    private fun bounce(e: Entity, px: Float) {
        laneTarget = (e.lane + if (px < e.x) -1 else 1).coerceIn(0, NUM_LANES - 1)
        scrapeLock = .3f
    }

    private fun smash(e: Entity) {
        e.dead = true
        onEvent?.invoke(Event.SMASH, e.lane)
    }

    /** Sort le joueur d'une navette sans le punir davantage : jamais laissé à l'intérieur. */
    private fun pushOut(e: Entity) {
        val free = freeNeighbour(e)
        if (free < 0) { smash(e); return }
        if (laneTarget != free) laneTarget = free
        scrapeLock = max(scrapeLock, .35f)
    }

    private fun freeNeighbour(e: Entity): Int {
        var best = -1
        var bestDistance = Float.MAX_VALUE
        for (lane in intArrayOf(e.lane - 1, e.lane + 1)) {
            if (lane !in 0 until NUM_LANES) continue
            // Libre sur tout ce qu'on parcourt pendant le changement de voie et la protection qui suit.
            val reach = speed * (LANE_TIME + .45f) + 1f
            if (entities.any { !it.dead && it.type.solid && it.lane == lane && it.z < reach && it.z + it.length > -1.2f }) continue
            val d = abs(lane - laneF)
            if (d < bestDistance) { bestDistance = d; best = lane }
        }
        return best
    }

    /** Un accrochage. Faux s'il termine la course (le gardien était déjà là). */
    private fun stumble(e: Entity): Boolean {
        lastHitSource = e.source
        if (shield) { breakShield(e); return true }
        if (wardenTime > 0f) { end(e, caughtByWarden = true); return false }
        wardenTime = WARDEN_TIME; invincibleTime = HIT_GRACE; slowTime = STUMBLE_SLOW; sinceStumble = 0f
        onEvent?.invoke(Event.STUMBLE, e.lane)
        return true
    }

    /** Un choc de face. Faux s'il termine la course (pas de bouclier). */
    private fun crash(e: Entity): Boolean {
        lastHitSource = e.source
        if (shield) { breakShield(e); return true }
        end(e, caughtByWarden = false)
        return false
    }

    private fun breakShield(e: Entity) {
        shield = false; invincibleTime = SHIELD_GRACE
        onEvent?.invoke(Event.SHIELD_BREAK, e.lane)
    }

    private fun end(e: Entity, caughtByWarden: Boolean) {
        crashType = e.type; caught = caughtByWarden
        isRunning = false; isGameOver = true
        bestScore = maxOf(bestScore, score)
        onEvent?.invoke(if (caughtByWarden) Event.CAUGHT else Event.CRASH, e.lane)
    }

    private fun collectPickup(e: Entity, px: Float, bodyTop: Float, dt: Float): Boolean {
        if (e.type == EntityType.ATOM && magnetTime > 0f && e.z in -1f..14f && abs(e.y - playerY - .9f) < 4f) e.attracting = true
        if (e.attracting) {
            // L'aimant déplace réellement l'atome vers le torse ; il compte à son arrivée.
            val dx = px - e.x
            val dy = playerY + .9f - (if (isSliding) .4f else 0f) - e.y
            val dz = -e.zCenter
            val length = sqrt(dx * dx + dy * dy + dz * dz)
            val step = 40f * dt
            val fraction = if (length > 0f) (step / length).coerceAtMost(1f) else 1f
            e.x += dx * fraction; e.y += dy * fraction; e.z += dz * fraction
            if (length <= step + .2f) { collect(e); return true }
            return false
        }
        if (abs(e.zCenter) > .5f || abs(px - e.x) > .85f) return false
        if (e.y < playerY - .25f || e.y > bodyTop + .25f) return false
        collect(e)
        return true
    }

    private fun collect(e: Entity) {
        if (e.type == EntityType.ATOM) {
            atomsCollected++
            scoreF += if (doubleTime > 0f) 20f else 10f
            onEvent?.invoke(Event.ATOM, atomsCollected)
            return
        }
        val power = e.power
        when (power) {
            Power.MAGNET -> magnetTime = MAGNET_TIME
            Power.JETPACK -> flightRequested = true
            Power.BOOTS -> bootsTime = BOOTS_TIME
            Power.DOUBLE -> doubleTime = DOUBLE_TIME
            Power.SHIELD -> shield = true
        }
        onEvent?.invoke(Event.POWER, power.ordinal)
    }

    /** Le jetpack : on s'envole au-dessus de la piste, où une traînée d'atomes attend. */
    private fun startFlight() {
        flyTime = JET_TIME; landing = false; grounded = false; slideTime = 0f; diving = false
        val reach = baseSpeed(distance) * 1.25f * JET_TIME - 22f
        var lane = laneTarget.coerceIn(0, NUM_LANES - 1)
        var z = 24f
        var run = 0
        while (z < reach) {
            entities.add(Entity(EntityType.ATOM, lane, z, EntityType.ATOM.depth, FLY_HEIGHT, 1f))
            z += 3.2f
            if (++run >= 7) {
                run = 0; z += 5f
                lane = when (lane) { 0 -> 1; NUM_LANES - 1 -> NUM_LANES - 2; else -> if (random.nextBoolean()) lane - 1 else lane + 1 }
            }
        }
    }

    private fun spawnAhead() {
        while (frontier - distance < HORIZON) placeNext()
    }

    private fun placeNext() {
        var rowLength = baseSpeed(frontier) * CosmoRunPatterns.ROW_TIME
        if (expressLane >= 0 && !expressPending && frontier > reservedUntil) expressLane = -1
        if (shortcutEnabled && shortcut == null && expressLane < 0 && frontier >= nextShortcutAt) {
            openShortcut(rowLength)
            rowLength = baseSpeed(frontier) * CosmoRunPatterns.ROW_TIME
        }
        val hard = shortcutBuilding
        if (expressEnabled && expressLane < 0 && !hard && frontier >= nextExpressAt) {
            // Une navette qui roule condamne une voie de côté : la piste se joue sur les deux autres tant
            // qu'elle passe, et sa voie reste vide derrière elle (elle la traverserait à l'écran).
            expressLane = if (random.nextBoolean()) 0 else NUM_LANES - 1
            expressFrom = frontier + 5f * rowLength
            expressLength = (9 + random.nextInt(8)) * rowLength
            reservedUntil = expressFrom + expressLength + (EXPRESS_K - 1f) * (EXPRESS_SPAWN + expressLength)
            expressPending = true
            val tier = director.tierAt(frontier)
            nextExpressAt = reservedUntil + 120f + random.nextFloat() * (420f - tier * 60f)
        }
        val powerDue = frontier - lastPowerAt >= nextPowerGap
        val choice = director.next(frontier, expressLane, powerDue, hard)
        frontier += choice.gapRows * rowLength
        val origin = frontier - distance
        for (cell in choice.pattern.cells) {
            if (cell.lane == expressLane) continue
            val z = origin + cell.row * rowLength
            val baseY = if (cell.roofed) WAGON_HEIGHT else 0f
            val length = if (cell.type.solid) cell.length * rowLength else cell.type.depth
            var type = cell.type
            var variant = random.nextInt(4)
            if (type == EntityType.POWER) {
                if (powerDue) {
                    var kind = random.nextInt(Power.entries.size)
                    if (kind == lastPower || (kind == Power.SHIELD.ordinal && shield)) kind = (kind + 1) % Power.entries.size
                    variant = kind; lastPower = kind
                    lastPowerAt = frontier; nextPowerGap = 260f + random.nextFloat() * 180f
                } else type = EntityType.ATOM
            }
            val lift = if (type == EntityType.ATOM && cell.type == EntityType.POWER) CosmoRunPatterns.ATOM_LIFT else cell.lift
            entities.add(Entity(type, cell.lane, z, length, baseY, lift, variant).also { it.source = choice.pattern.name })
        }
        frontier += choice.pattern.rows * rowLength
        if (hard) {
            shortcutRows += choice.gapRows + choice.pattern.rows
            shortcut?.end = frontier
            if (shortcutRows >= SHORTCUT_ROWS) closeShortcut()
        }
    }

    /**
     * Ouvre un raccourci sur un côté : quelques rangées de piste libre, pendant lesquelles la haie est
     * ouverte, puis le passage difficile commence (voir [closeShortcut] pour la fin).
     */
    private fun openShortcut(rowLength: Float) {
        val from = frontier + 2f * rowLength
        val sc = Shortcut(if (random.nextBoolean()) -1 else 1, frontier, from, from + SHORTCUT_ENTRY_ROWS * rowLength)
        frontier = sc.entryEnd + rowLength
        sc.end = frontier
        shortcut = sc
        shortcutBuilding = true; shortcutRows = 0
    }

    /** Le passage difficile est posé : la sortie s'ouvre sur une piste libre, puis une plante ferme la voie. */
    private fun closeShortcut() {
        val sc = shortcut ?: return
        val rowLength = baseSpeed(frontier) * CosmoRunPatterns.ROW_TIME
        sc.exitFrom = frontier + rowLength
        sc.to = sc.exitFrom + SHORTCUT_EXIT_ROWS * rowLength
        sc.end = sc.to + rowLength
        entities.add(Entity(EntityType.WALL, sc.lane, sc.end - distance, 3f).also { it.source = "raccourci" })
        frontier = sc.end + rowLength
        shortcutBuilding = false
        // Qui sort au dernier moment retombe sur une respiration, jamais sur un obstacle.
        director.rest()
        nextShortcutAt = frontier + 380f + random.nextFloat() * 320f
    }
}
