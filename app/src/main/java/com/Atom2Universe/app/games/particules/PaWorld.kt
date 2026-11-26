package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class PaSfx { WALL, PADDLE, MELT, CRACK, METAL, STEAM, PLASMA, CATCH, BONUS, POWER, LOST, LAUNCH, CLEAR, FAIL, UI, BACK, HURT, THUNDER, CRACKLE, BOOM, THUD, SHOT }

enum class PaText {
    TITLE, WORLD, WORLD_1, WORLD_2, WORLD_3, LEVEL, NUMBER, CLEARED, FAILED, SCORE, BEST, MENU, NEXT, RETRY, PAUSED, RESUME, QUIT,
    SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, OPTIONS, FPS, FPS_60, FPS_120, FPS_MAX, MUSIC_STYLE, MUSIC_CLASSIC, MUSIC_ORIGINAL,
    HELP_TITLE, HELP_SOLID, HELP_LIQUID, HELP_CLOUD, HELP_PLASMA, HELP_CATCH,
    PADDLE, PAD_CLASSIC, PAD_BAR, PAD_DOME, PAD_PYRAMID, PAD_BOWL, PAD_LIQUID, MULT, ENDLESS, WAVE
}

/** Ce que le monde demande à l'extérieur : des bruitages et des textes. */
interface PaOut {
    fun sfx(s: PaSfx)
    fun text(t: PaText, vararg args: Any): String
}

/**
 * Les cinq essences que la raquette récolte, selon la couleur de la pluie. Trois fioles pleines
 * de la même essence donnent à la balle le pouvoir de cette essence.
 */
object PaEssence {
    const val FIRE = 0
    const val ICE = 1
    const val ACID = 2
    const val POWDER = 3
    const val PLASMA = 4
    const val COUNT = 5

    // Dans l'ordre de PaArt.TINTS : rouge, feu, or, vert, sarcelle, bleu, violet, rose, blanc, sable,
    // acier, glace, vert acide, soleil, lave, pierre, brun, bonbon.
    private val OF_TINT = intArrayOf(FIRE, FIRE, POWDER, ACID, ICE, ICE, PLASMA, PLASMA, ICE, POWDER, PLASMA, ICE, ACID, POWDER, FIRE, POWDER, POWDER, PLASMA)
    fun of(tint: Int): Int = if (tint in OF_TINT.indices) OF_TINT[tint] else POWDER

    val COLOR = intArrayOf(PxPal.FLAME, PxPal.CYAN, PxPal.LIME, PxPal.YELLOW, PxPal.PINK)
}

/** Une pièce solide du niveau. */
class PaPiece(val id: Int, shape: PaShape, val type: Int, val tint: Int) {
    /** Sa forme du moment. Une pièce immobile partage celle du niveau : ne jamais la déplacer, en prendre une copie d'abord. */
    var shape = shape
    /** Coups de chaleur avant de fondre. */
    var hp = when (type) { PaCode.HARD -> 2; PaCode.METAL -> 3; else -> 1 }
    var alive = true
    /** Délai avant qu'une matière (plasma, lave, acide) puisse l'entamer de nouveau. */
    var heatWait = 0f
    var flash = 0f
    val breakable: Boolean get() = type != PaCode.METAL

    /** Pièce qui bouge : sa forme au repos ([shape] est alors sa forme du moment), et son mouvement. */
    var rest: PaShape? = null
    var motion: PaMotion? = null
    val moves: Boolean get() = rest != null
    /** Là où la pièce est inscrite dans la matière (gauche, haut, droite, bas). */
    val box = IntArray(4)
    /** Bombe : secondes de mèche qu'il reste, ou -1 tant qu'elle n'est pas allumée. */
    var fuse = -1f
    /** Roc décroché : sa vitesse de chute, sa descente depuis [rest], ce qu'il a déjà écrasé. */
    var falling = false
    var fallV = 0f
    var dropped = 0f
    var crushed = 0
    /** Mode Sans fin : la bande qui porte la pièce (-1 : aucune) et sa place dans cette bande. */
    var band = -1
    var slot = 0
    /** Le pixel où la pièce était lors de sa dernière inscription dans la matière. */
    var seat = Int.MIN_VALUE
    /** Sa place le long du ruban en spirale, en pixels de chemin depuis le cœur. */
    var along = 0f
    /** Une bulle décrochée : elle tombe sans rien écraser et sans faire de mal. */
    var loose = false
}

class PaBall {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    /** Posée sur la raquette, en attente du lancer. */
    var stuck = false
    /** Secondes de balle chargée restantes. */
    var charged = 0f
    /** Le pouvoir d'une balle chargée : [PaWorld.P_FIRE] et les suivants. */
    var power = 0
    val trailX = FloatArray(TRAIL); val trailY = FloatArray(TRAIL)
    var trailN = 0
    companion object { const val TRAIL = 6 }
}

class PaCapsule(var x: Float, var y: Float, val type: Int)

/**
 * Une partie : un niveau, une raquette, des balles, et la matière qui change d'état.
 * Ne connaît ni Android ni l'écran réel : le robot de test la joue telle quelle.
 */
class PaWorld(val level: PaLevel, private val font: PxFont, private val out: PaOut, seed: Int, paddle: PaPad = PaPad.CLASSIC) {
    enum class Status { PLAYING, CLEARED, FAILED }

    val pieces = ArrayList<PaPiece>()
    /** Les pièces qui bougent : elles tournent, coulissent, ou tombent. */
    private val movers = ArrayList<PaPiece>()
    val balls = ArrayList<PaBall>()
    val capsules = ArrayList<PaCapsule>()
    val matter = PaMatter(Pa.FW, Pa.FH)
    private val backdrop = PaArt.backdrop(level.world)
    /** Le mode Sans fin : pas de niveau à finir, des bandes de briques qui défilent tant qu'il reste une balle. */
    val endless = level.world == 0
    private val base = IntArray(Pa.FW * Pa.FH)

    var status = Status.PLAYING; private set
    /** Secondes écoulées depuis la fin de la partie. */
    var ended = 0f; private set
    var time = 0f; private set
    var score = 0; private set
    var lives = 3; private set
    /** Briques qu'il reste à faire fondre. */
    var left = 0; private set
    /** Plus longue série de briques fondues par réaction (plasma, lave, acide) : c'est aussi le multiplicateur. */
    var bestChain = 0; private set
    var shake = 0f; private set
    /** Nombre de fois où les fioles pleines ont chargé la balle, dont [triples] fois avec trois fioles pareilles. */
    var powers = 0; private set
    var triples = 0; private set

    /** La raquette, dans la forme choisie par le joueur. */
    val pad = PaPaddle().also { it.kind = paddle }
    val padX: Float get() = pad.x
    val padHalf: Float get() = pad.half
    /** Là où le joueur veut la raquette. */
    var padTarget = Pa.FW / 2f
    private var launchSide = 1f
    private var wideT = 0f
    /** Secondes de raquette rétrécie restantes (l'acide tombé dessus). */
    var shrinkT = 0f; private set
    /**
     * Les trois fioles : la pluie récoltée les remplit l'une après l'autre, et chacune prend la
     * couleur de l'essence qu'elle a le plus reçue. Pleines, elles chargent la balle au prochain
     * rebond sur la raquette : balle de feu, ou balle de l'essence si les trois sont pareilles.
     */
    val vial = IntArray(3)
    private val vialMix = Array(3) { IntArray(PaEssence.COUNT) }
    val energy: Int get() = vial[0] + vial[1] + vial[2]
    val energyFull: Boolean get() = vial[2] >= VIAL_MAX
    private val vialFill = FloatArray(3); private val vialColor = IntArray(3)
    /** L'ébullition : chaque brique fondue par réaction la fait monter, le calme la fait retomber. Elle multiplie la pluie récoltée et les points. */
    private var boil = 0f; private var boilCalm = 0f
    val boilLevel: Int get() = 1 + min(MULT_MAX - 1, boil.toInt())
    var bestBoil = 1; private set

    private var speed = BALL_SPEED
    private var stepNo = 0
    private var rng = seed * 1103515245 + 12345
    private var chain = 0; private var chainT = 0f
    private var idleT = 0f
    private var catchWait = 0f; private var steamWait = 0f; private var plasmaWait = 0f; private var wallWait = 0f; private var hurtWait = 0f

    // Les « ×N » qui s'envolent quand une réaction en chaîne grossit.
    private val popX = FloatArray(POPUPS); private val popY = FloatArray(POPUPS)
    private val popLife = FloatArray(POPUPS); private val popValue = IntArray(POPUPS)
    private var popNext = 0
    private val multLabels = arrayOfNulls<String>(MULT_MAX + 1)
    private val hit = PaHit()
    private val label by lazy { if (endless) out.text(PaText.ENDLESS) else out.text(PaText.LEVEL, level.world, level.number) }

    /** Le bouclier : une barrière sous la raquette, qui renvoie une balle puis s'éteint. */
    var shield = false; private set
    /** Secondes de tir restantes : la raquette tire par ses deux bouts. */
    var laserT = 0f; private set
    private var shotWait = 0f
    private val shotX = FloatArray(SHOTS); private val shotY = FloatArray(SHOTS); private val shotOn = BooleanArray(SHOTS)
    private val shotVX = FloatArray(SHOTS); private val shotVY = FloatArray(SHOTS)
    /** Vrai pour un éclat de cristal, faux pour un trait de la raquette. */
    private val shotFrag = BooleanArray(SHOTS)

    // Les éclats d'une brique ordinaire : ils giclent dans tous les sens, retombent, et ceux que
    // la raquette rattrape remplissent les fioles.
    private val shX = FloatArray(SHARDS); private val shY = FloatArray(SHARDS)
    private val shVX = FloatArray(SHARDS); private val shVY = FloatArray(SHARDS)
    private val shLife = FloatArray(SHARDS); private val shTint = ByteArray(SHARDS)
    private var shNext = 0

    // Mode Sans fin : des vagues qui se suivent. Chacune amène ses pièces à sa façon ([W_BANDS] et
    // les suivantes), et la prochaine arrive quand il n'en reste plus.
    /** Le numéro de la vague en cours (1 pour la première). */
    var wave = 0; private set
    /** La figure de la vague en cours : [W_BANDS], [W_SNAKES], [W_WALL], [W_SPIRAL] ou [W_BUBBLES]. */
    var waveKind = -1; private set
    /** Pour les essais : la figure imposée aux vagues suivantes (-1 : au hasard). */
    var forcedWave = -1
    private var waveT = 0f
    private var waveRest = 0f
    /** Vrai tant que la vague fait encore entrer des pièces. */
    private var feeding = false
    private var banner = 0f
    private var waveText = ""
    // Les files : des pièces qui glissent d'un bord à l'autre, une file sur deux dans l'autre sens.
    private val bandOn = BooleanArray(BANDS)
    private val bandPhase = FloatArray(BANDS)
    private val bandEdge = IntArray(BANDS)
    private val bandSpeed = FloatArray(BANDS)
    private val bandAmp = FloatArray(BANDS)
    private val bandQuota = IntArray(BANDS)
    private val bandRest = arrayOfNulls<PaShape>(BANDS)
    // Le mur qui descend.
    private var descPhase = 0f
    private var descNext = 0
    private var descRows = 0
    private var descRound = false
    private var descRowH = Pa.BH.toFloat()
    private val descPalette = IntArray(4)
    private val orphanList = ArrayList<PaPiece>()
    private var orphanSeen = BooleanArray(0)
    // Le ruban en spirale : son chemin point par point, et ses pièces de la plus avancée à la plus récente.
    private val coil = ArrayList<PaPiece>()
    private var coilX = FloatArray(0)
    private var coilY = FloatArray(0)
    private var coilQuota = 0
    private var coilRun = 0
    private var coilTint = 0
    private val coilRest = PaShape.disc(0f, 0f, 10f)
    private val freeIds = ArrayDeque<Int>()
    private var genRng = seed * 1664525 + 1013904223
    /** Vrai une fois le niveau en place : les pièces ajoutées ensuite sont peintes aussitôt. */
    private var built = false
    private var outX = 0f; private var outY = 0f

    /** Les effets : de l'image seulement, rien qui compte dans la partie. */
    val fx = PaFx()
    /**
     * Les grands effets dessinés en code (games/pixel/PxVfx), par-dessus ceux de [fx] : l'explosion d'une bombe, la
     * foudre, le cristal qui éclate, la capsule attrapée, la balle qui prend son pouvoir, la fin d'un niveau.
     * Posés dans les coordonnées du terrain, dessinés décalés de son origine.
     */
    private val vfx = PxVfx(32)
    private var emitFx = false
    private var crackleWait = 0f

    // L'orage : le nuage amassé en haut du terrain, qui tombe en foudre.
    private var stormWait = 0f
    private var skyFlash = 0f
    /** Nombre de coups de foudre tombés. */
    var storms = 0; private set
    private val boltXs = FloatArray(BOLT_POINTS); private val boltYs = FloatArray(BOLT_POINTS)

    val waiting: Boolean get() = balls.any { it.stuck }
    val stars: Int get() = if (status == Status.CLEARED) lives.coerceIn(1, 3) else 0

    init {
        matter.reseed(seed)
        // Les pièces immobiles sont peintes une fois pour toutes ; celles qui bougent, à chaque image.
        System.arraycopy(backdrop, 0, base, 0, base.size)
        build(level)
        for (p in pieces) if (!p.moves) PaArt.paint(base, Pa.FW, Pa.FH, p)
        built = true
        if (endless) nextWave()
        syncPaddle()
        newBall()
    }

    /** Pose toutes les pièces et la matière d'un niveau : sa grille, puis ses pièces libres dans l'ordre du fichier. */
    private fun build(l: PaLevel) {
        for ((row, line) in l.rows.withIndex()) for ((col, c) in line.withIndex()) {
            if (PaCode.type(c) >= 0) place(PaShape.box(col * Pa.BW.toFloat(), Pa.TOP + row * Pa.BH.toFloat(), Pa.BW.toFloat(), Pa.BH.toFloat()), c)
        }
        for (item in l.items) place(item.shape, item.code, item.motion, item.kind)
    }

    /** Pose ce que dit le caractère [c] d'un niveau dans la forme donnée : une pièce, ou de la matière libre. */
    private fun place(shape: PaShape, c: Char, motion: PaMotion? = null, kind: Int = -1) {
        val tint = PaCode.tint(c)
        when (val type = PaCode.type(c)) {
            PaCode.F_WATER -> matter.fill(shape, PaMatter.LIQUID, tint)
            PaCode.F_GAS -> matter.fill(shape, PaMatter.CLOUD, tint)
            PaCode.F_LAVA -> matter.fill(shape, PaMatter.LAVA, tint)
            PaCode.F_ACID -> matter.fill(shape, PaMatter.ACID, tint)
            PaCode.F_POWDER -> matter.fill(shape, PaMatter.POWDER, tint)
            else -> add(shape, if (kind >= 0) kind else type, tint, motion)
        }
    }

    /** Ajoute une pièce de forme quelconque : brique droite, disque, polygone tourné. */
    fun add(shape: PaShape, type: Int, tint: Int, motion: PaMotion? = null): PaPiece {
        // Une pièce qui bouge garde la forme du niveau comme repos, et en déplace une copie.
        // Sans fin, une place libérée depuis un moment ressert : le nombre de pièces ne grossit pas sans fin.
        val id = if (endless && freeIds.size > 12) freeIds.removeFirst() else pieces.size
        val p = PaPiece(id, if (motion != null) shape.copy() else shape, type, tint)
        if (motion != null) { p.rest = shape; p.motion = motion; movers.add(p) }
        if (id == pieces.size) pieces.add(p) else pieces[id] = p
        matter.solid(p.shape, p.id, isCold = type == PaCode.B_ICE, isProof = type == PaCode.METAL)
        matter.boxOf(p.shape, p.box)
        if (p.breakable) left++
        if (built && !p.moves) PaArt.paint(base, Pa.FW, Pa.FH, p)
        return p
    }

    /** L'essence dominante de la fiole [i], ou -1 si elle est vide. */
    fun vialEssence(i: Int): Int {
        if (vial[i] == 0) return -1
        var best = 0
        for (e in 1 until PaEssence.COUNT) if (vialMix[i][e] > vialMix[i][best]) best = e
        return best
    }

    /** Verse des gouttes d'une essence dans les fioles, la première non pleine d'abord. */
    fun pour(essence: Int, drops: Int) {
        var rest = drops
        for (i in 0..2) {
            if (rest <= 0) break
            val n = min(VIAL_MAX - vial[i], rest)
            if (n <= 0) continue
            vial[i] += n; vialMix[i][essence] += n; rest -= n
        }
    }

    /** Renverse des gouttes : la dernière fiole entamée se vide d'abord. */
    private fun spill(drops: Int) {
        var rest = drops
        for (i in 2 downTo 0) {
            if (rest <= 0) break
            val n = min(vial[i], rest)
            if (n == 0) continue
            val keep = vial[i] - n
            for (e in 0 until PaEssence.COUNT) vialMix[i][e] = vialMix[i][e] * keep / vial[i]
            vial[i] = keep; rest -= n
        }
    }

    private fun pierces(b: PaBall) = b.charged > 0f && b.power <= P_LAVA

    private fun rnd(): Float { rng = rng * 1103515245 + 12345; return ((rng ushr 8) and 0xffff) / 65536f }

    private fun syncPaddle() { pad.build(); matter.padLeft = pad.left; matter.padCols = pad.cols; matter.padTops = pad.tops }

    /** Change de raquette en cours de partie. */
    fun setPaddle(kind: PaPad) { pad.kind = kind; pad.lean = 0f; syncPaddle() }

    /** Là où repose une balle en attente : sur le dessus de la raquette, en son milieu. */
    private fun restY() = pad.topAt(pad.x) - Pa.R - .5f

    private fun newBall() {
        val b = PaBall()
        b.stuck = true
        b.x = padX; b.y = restY()
        balls.add(b)
    }

    /** Lance la balle posée sur la raquette, un peu du côté où la raquette vient de bouger. */
    fun launch() {
        if (status != Status.PLAYING) return
        for (b in balls) if (b.stuck) {
            b.stuck = false
            b.vx = sin(LAUNCH_ANGLE) * launchSide * speed; b.vy = -cos(LAUNCH_ANGLE) * speed
            out.sfx(PaSfx.LAUNCH)
        }
        idleT = 0f
    }

    // ═══ Un pas de simulation ═════════════════════════════════════════════════════════════════

    fun step(dt: Float) {
        stepNo++
        shake = max(0f, shake - dt * 14f)
        catchWait -= dt; steamWait -= dt; plasmaWait -= dt; wallWait -= dt; hurtWait -= dt; crackleWait -= dt
        skyFlash = max(0f, skyFlash - dt)
        if (stepNo % 4 == 0) emitFx = true
        if (stepNo % 40 == 0) fx.ember(fx.rnd() * Pa.FW, Pa.FH - 4f)
        for (k in 0 until POPUPS) if (popLife[k] > 0f) popLife[k] -= dt
        for (p in pieces) { if (p.heatWait > 0f) p.heatWait -= dt; if (p.flash > 0f) p.flash -= dt }
        fx.step(dt)
        vfx.update(dt)
        moveShards(dt)
        if (status != Status.PLAYING) {
            ended += dt
            // La matière finit sa vie toute seule : pluie, vapeur, dernières flammes.
            if (stepNo and 1 == 0) tickMatter()
            return
        }
        time += dt
        speed = BALL_SPEED * (1f + min(time / 150f, .3f))
        if (chainT > 0f) { chainT -= dt; if (chainT <= 0f) chain = 0 }
        boilCalm += dt
        if (boilCalm > BOIL_HOLD) boil = max(0f, boil - dt * BOIL_DECAY)

        // La raquette rejoint le doigt.
        wideT = max(0f, wideT - dt)
        shrinkT = max(0f, shrinkT - dt)
        val wantHalf = (if (wideT > 0f) Pa.PAD_HALF_WIDE else Pa.PAD_HALF) * (if (shrinkT > 0f) SHRINK else 1f)
        pad.half += (wantHalf - pad.half) * min(1f, dt * 10f)
        padTarget = padTarget.coerceIn(pad.half, Pa.FW - pad.half)
        val old = pad.x
        pad.x = (pad.x + Pa.clampAbs(padTarget - pad.x, PAD_SPEED * dt)).coerceIn(pad.half, Pa.FW - pad.half)
        pad.vel = (pad.x - old) / dt
        if (abs(pad.vel) > 20f) launchSide = if (pad.vel > 0f) 1f else -1f
        // La raquette liquide : sa bosse reste en arrière quand on la pousse.
        pad.lean += (-Pa.clampAbs(pad.vel / 700f, 1f) * pad.half * .6f - pad.lean) * min(1f, dt * 9f)
        syncPaddle()
        livePieces(dt)
        if (status != Status.PLAYING) return

        var i = 0
        while (i < balls.size) {
            val b = balls[i]
            if (b.stuck) { b.x = padX; b.y = restY(); i++; continue }
            if (b.charged > 0f) b.charged -= dt
            pushOffPaddle(b)
            moveBall(b, dt)
            if (pierces(b)) burnThrough(b)
            // La dernière brique vient de fondre : la partie est finie, les balles sont rangées.
            if (status != Status.PLAYING) return
            hitHardMatter(b)
            if (b.charged <= 0f) matter.stir(b.x, b.y, Pa.R + 1.5f)
            else when (b.power) {
                P_FIRE -> matter.stir(b.x, b.y, Pa.R + 1.5f, PaMatter.PLASMA)
                P_PLASMA -> matter.stir(b.x, b.y, Pa.R + 4f, PaMatter.PLASMA)
                P_LAVA -> matter.stir(b.x, b.y, Pa.R + 1.5f, PaMatter.LAVA)
                P_FROST -> matter.chill(b.x, b.y, Pa.R + 5f)
                else -> matter.stir(b.x, b.y, Pa.R + 1.5f)
            }
            if (stepNo and 1 == 0) { if (b.trailN < PaBall.TRAIL) b.trailN++; for (k in b.trailN - 1 downTo 1) { b.trailX[k] = b.trailX[k - 1]; b.trailY[k] = b.trailY[k - 1] }; b.trailX[0] = b.x; b.trailY[0] = b.y }
            if (b.charged > 0f && stepNo and 1 == 0) trailFx(b)
            if (b.y - Pa.R > Pa.FH + 6f) { fx.flame(b.x, Pa.FH - 4f, 12, 5f); fx.smoke(b.x, Pa.FH - 6f, 3); balls.removeAt(i); continue }
            i++
        }
        if (status != Status.PLAYING) return
        if (balls.isEmpty()) loseBall()

        // Une balle qui tourne en rond sans rien toucher finit par dévier d'un rien.
        idleT += dt
        if (idleT > IDLE_LIMIT) {
            idleT = 0f
            for (b in balls) if (!b.stuck) { val c = cos(.09f); val s = sin(.09f); val vx = b.vx * c - b.vy * s; b.vy = b.vx * s + b.vy * c; b.vx = vx }
        }

        // Les capsules tombent ; la raquette les attrape.
        var k = 0
        while (k < capsules.size) {
            val c = capsules[k]
            c.y += CAPSULE_SPEED * dt
            if (c.y > Pa.PAD_Y - 2f && c.y < Pa.PAD_Y + 12f && abs(c.x - padX) < padHalf + 7f) {
                capsules.removeAt(k); bonus(c.type); vfx.twinkle(c.x, c.y - 6f, PxVfx.GOLD, .9f); continue
            }
            if (c.y > Pa.FH + 10f) { capsules.removeAt(k); continue }
            k++
        }
        // Le tir : deux traits partent des bouts de la raquette, et chauffent ce qu'ils touchent.
        if (laserT > 0f) {
            laserT -= dt; shotWait -= dt
            if (shotWait <= 0f) {
                shotWait = SHOT_EVERY
                fire(pad.x - pad.half + 3f); fire(pad.x + pad.half - 3f)
                out.sfx(PaSfx.SHOT)
            }
        }
        moveShots(dt)
        if (status != Status.PLAYING) return
        if (stepNo and 1 == 0) tickMatter()
    }

    /** La glace et les gravats en tas renvoient la balle, qui les casse en passant. */
    private fun hitHardMatter(b: PaBall) {
        val hard = matter.bump(b.x, b.y, Pa.R + .5f, hit)
        if (hard == 0) return
        if (hard >= 3 && !pierces(b)) {
            val dot = b.vx * hit.nx + b.vy * hit.ny
            if (dot < 0f) {
                b.vx -= 2f * dot * hit.nx; b.vy -= 2f * dot * hit.ny
                steady(b)
                if (wallWait <= 0f) { out.sfx(PaSfx.CRACK); wallWait = .04f }
            }
        }
        val broken = matter.carve(b.x, b.y, Pa.R + 1.5f)
        if (broken > 0) { score += broken; idleT = 0f }
    }

    private fun tickMatter() {
        matter.steamMade = 0; matter.plasmaMade = 0; matter.stoneMade = 0
        // Les pièces qui ont bougé reprennent leur place dans la matière.
        for (p in movers) {
            if (!p.alive) continue
            // Une brique de bande glisse tout droit : elle ne change de cases qu'en changeant de pixel.
            if (p.band >= 0) { val seat = floor(p.shape.minX + .5f).toInt() * 4096 + floor(p.shape.minY + .5f).toInt(); if (seat == p.seat) continue; p.seat = seat }
            matter.shift(p.shape, p.id, p.box)
        }
        matter.tick()
        for (n in 0 until matter.touchedCount) {
            val id = matter.touched[n]
            val p = pieces.getOrNull(id) ?: continue
            val m = matter.marks[id].toInt()
            if (m and PaMatter.M_PLASMA != 0) heat(p, PLASMA)
            if (m and PaMatter.M_LAVA != 0) heat(p, LAVA)
            if (m and PaMatter.M_ACID != 0) heat(p, ACID)
        }
        matter.clearTouched()
        // Ce qui est tombé sur la raquette : l'eau, la glace et la poudre remplissent les fioles
        // (d'autant plus vite que ça bout), la lave en renverse, l'acide rétrécit la raquette.
        val got = matter.got; val byTint = matter.gotTint
        val lava = got[PaMatter.LAVA.toInt()]; val acid = got[PaMatter.ACID.toInt()]
        val powder = got[PaMatter.POWDER.toInt()]; val ice = got[PaMatter.ICE.toInt()]
        val good = got[PaMatter.LIQUID.toInt()] + powder + ice
        if (good > 0) {
            if (status == Status.PLAYING) {
                val k = boilLevel
                for (t in byTint.indices) if (byTint[t] > 0) pour(PaEssence.of(t), byTint[t] * k)
                if (powder > 0) pour(PaEssence.POWDER, powder * k)
                if (ice > 0) pour(PaEssence.ICE, ice * k)
                score += good * k
            }
            if (catchWait <= 0f) { out.sfx(PaSfx.CATCH); catchWait = .07f }
        }
        got.fill(0); byTint.fill(0)
        if (lava > 0 || acid > 0) {
            if (status == Status.PLAYING) { spill(lava * 3); if (acid > 0) shrinkT = SHRINK_TIME }
            if (hurtWait <= 0f) { out.sfx(PaSfx.HURT); hurtWait = .25f; shake = max(shake, 2f) }
        }
        // Les effets de ce battement : explosions, crépitements, fumées.
        if (matter.plasmaSeen > 0) {
            val cx = matter.plasmaSumX / matter.plasmaSeen.toFloat(); val cy = matter.plasmaSumY / matter.plasmaSeen.toFloat()
            if (matter.plasmaMade > 24 && plasmaWait <= 0f) {
                out.sfx(PaSfx.PLASMA); plasmaWait = .18f; shake = max(shake, 2.5f)
                fx.explosion(cx, cy, min(2f, .8f + matter.plasmaMade / 200f))
            } else {
                if (fx.rnd() < .5f) fx.spark(cx + (fx.rnd() - .5f) * 16f, cy + (fx.rnd() - .5f) * 10f, PxPal.WHITE, 1, 70f)
                if (crackleWait <= 0f) { out.sfx(PaSfx.CRACKLE); crackleWait = .09f + fx.rnd() * .2f }
            }
        }
        if (matter.steamMade > 6 && steamWait <= 0f) { out.sfx(PaSfx.STEAM); steamWait = .22f }
        if (matter.stoneMade > 0 && matter.stoneAt >= 0) fx.smoke((matter.stoneAt % Pa.FW).toFloat(), (matter.stoneAt / Pa.FW).toFloat(), 1, 3f, PaFx.STEAM)
        // La fournaise : ce qui tombe au fond y brûle.
        if (matter.sunk > 0) {
            val n = min(4, 1 + matter.sunk / 6)
            for (k in 0 until n) {
                val sx = matter.sinkX[(matter.sinkN - 1 - k) and 15].toFloat()
                if (matter.sunkLava > 0) fx.flame(sx, Pa.FH - 3f, 2, 3f) else fx.smoke(sx, Pa.FH - 3f, 1, 2f, PaFx.STEAM)
            }
            matter.sunk = 0; matter.sunkLava = 0
        }
        matter.plasmaSeen = 0; matter.plasmaSumX = 0; matter.plasmaSumY = 0; matter.stoneAt = -1
        // L'orage : le nuage monté tout en haut s'y amasse, et finit par tomber en foudre.
        if (status == Status.PLAYING) {
            stormWait -= MATTER_DT
            if (matter.skyCount >= STORM_NEED && stormWait <= 0f) lightning()
        }
    }

    /** La foudre : elle part du nuage d'orage et frappe la pièce qui se trouve dessous (ou la plus proche). */
    private fun lightning() {
        val x0 = matter.skyX.coerceIn(6, Pa.FW - 7)
        var target: PaPiece? = null
        var tx = x0.toFloat(); var ty = 0f
        val at = matter.firstSolidBelow(x0, PaMatter.SKY_BAND)
        if (at >= 0) pieces.getOrNull(matter.owner[at] - 1)?.let { if (it.alive) { target = it; ty = (at / Pa.FW).toFloat() } }
        if (target == null) {
            var best = 1e9f
            for (p in pieces) {
                if (!p.alive || !p.breakable) continue
                val cx = (p.shape.minX + p.shape.maxX) / 2f
                val d = abs(cx - x0)
                if (d < best) { best = d; target = p; tx = cx; ty = p.shape.minY }
            }
        }
        val goal = target ?: return
        matter.drainSky(STORM_NEED, x0)
        val n = BOLT_POINTS
        for (k in 0 until n) {
            val t = k / (n - 1f)
            val sway = if (k == 0 || k == n - 1) 0f else (rnd() - .5f) * 22f
            boltXs[k] = x0 + (tx - x0) * t + sway; boltYs[k] = 4f + (ty - 4f) * t
        }
        // L'éclair qu'on voit est dessiné en code ; celui de [boltXs] reste ce qu'il fait à la matière.
        vfx.bolt(x0.toFloat(), 4f, tx, ty, PxVfx.ZAP, 1.2f)
        for (k in 0 until n - 1) matter.bolt(boltXs[k], boltYs[k], boltXs[k + 1], boltYs[k + 1])
        fx.explosion(tx, ty, 1.3f)
        goal.heatWait = 0f
        heat(goal, PLASMA)
        out.sfx(PaSfx.THUNDER)
        shake = max(shake, 5f); skyFlash = .14f; stormWait = STORM_PAUSE; storms++
    }

    /** La traînée d'une balle chargée, selon son pouvoir. */
    private fun trailFx(b: PaBall) {
        when (b.power) {
            P_FIRE, P_LAVA -> fx.flame(b.x, b.y, 1, 2f, PaFx.FIRE, .5f)
            P_PLASMA -> fx.flame(b.x, b.y, 1, 3f, PaFx.PLASMA, .5f)
            P_FROST -> fx.fleck(b.x, b.y, PaFx.FROST)
            P_ACID -> fx.fleck(b.x, b.y, PaFx.ACID)
            else -> fx.spark(b.x, b.y, PxPal.YELLOW, 1, 50f)
        }
    }

    private fun loseBall() {
        lives--
        shake = 5f
        capsules.clear()
        wideT = 0f; shrinkT = 0f; laserT = 0f
        if (lives <= 0) { status = Status.FAILED; ended = 0f; out.sfx(PaSfx.FAIL) }
        else { out.sfx(PaSfx.LOST); newBall() }
    }

    /** Donne le bonus d'une capsule : [PaCode.MULTI], [PaCode.WIDE], [PaCode.B_SHIELD] ou [PaCode.B_LASER]. */
    fun bonus(type: Int) {
        out.sfx(PaSfx.BONUS)
        score += 50
        when (type) {
            PaCode.WIDE -> wideT = WIDE_TIME
            PaCode.B_SHIELD -> shield = true
            PaCode.B_LASER -> { laserT = LASER_TIME; shotWait = 0f }
            PaCode.MULTI -> {
                val now = balls.filter { !it.stuck }
                for (b in now) for (turn in floatArrayOf(-.45f, .45f)) {
                    if (balls.size >= MAX_BALLS) break
                    val nb = PaBall()
                    val c = cos(turn); val s = sin(turn)
                    nb.x = b.x; nb.y = b.y; nb.vx = b.vx * c - b.vy * s; nb.vy = b.vx * s + b.vy * c
                    nb.charged = b.charged; nb.power = b.power
                    steady(nb)
                    balls.add(nb)
                }
            }
        }
    }

    /** Une balle ne doit jamais voler presque à plat : elle n'en finirait pas. */
    private fun steady(b: PaBall) {
        val len = sqrt(b.vx * b.vx + b.vy * b.vy).coerceAtLeast(1e-4f)
        var dx = b.vx / len; var dy = b.vy / len
        if (abs(dy) < MIN_SLOPE) { dy = if (dy > 0f) MIN_SLOPE else -MIN_SLOPE; dx = (if (dx >= 0f) 1f else -1f) * sqrt(1f - dy * dy) }
        b.vx = dx * speed; b.vy = dy * speed
    }

    // ═══ La balle ═════════════════════════════════════════════════════════════════════════════

    /**
     * La balle avance en ligne droite jusqu'à son premier contact, rebondit sur la normale exacte
     * de ce qu'elle touche (face, coin ou courbe), et continue avec la distance qui lui reste.
     */
    private fun moveBall(b: PaBall, dt: Float) {
        val len = sqrt(b.vx * b.vx + b.vy * b.vy).coerceAtLeast(1e-4f)
        var dx = b.vx / len; var dy = b.vy / len
        var remaining = speed * dt
        var guard = 0
        val piercing = pierces(b)
        while (remaining > 1e-4f && guard++ < 8) {
            var best = remaining; var what = 0; var target: PaPiece? = null
            var nx = 0f; var ny = 0f
            if (dx < 0f) { val t = max(0f, (b.x - Pa.R) / -dx); if (t < best) { best = t; what = 1; nx = 1f; ny = 0f } }
            if (dx > 0f) { val t = max(0f, (Pa.FW - Pa.R - b.x) / dx); if (t < best) { best = t; what = 1; nx = -1f; ny = 0f } }
            if (dy < 0f) { val t = max(0f, (b.y - Pa.R) / -dy); if (t < best) { best = t; what = 1; nx = 0f; ny = 1f } }
            if (shield && dy > 0f && b.y <= SHIELD_Y - Pa.R) { val t = (SHIELD_Y - Pa.R - b.y) / dy; if (t < best) { best = t; what = 4; nx = 0f; ny = -1f } }
            if (pad.sweep(b.x, b.y, dx, dy, Pa.R, best, hit)) { best = hit.t; what = 2; nx = hit.nx; ny = hit.ny }
            for (p in pieces) {
                if (!p.alive || (piercing && p.breakable)) continue
                if (p.shape.sweep(b.x, b.y, dx, dy, Pa.R, best, hit)) { best = hit.t; what = 3; target = p; nx = hit.nx; ny = hit.ny }
            }
            b.x += dx * best; b.y += dy * best; remaining -= best
            if (what == 0) break
            val dot = dx * nx + dy * ny
            dx -= 2f * dot * nx; dy -= 2f * dot * ny
            when (what) {
                1 -> if (wallWait <= 0f) { out.sfx(PaSfx.WALL); wallWait = .04f }
                2 -> { paddleHit(b, dx, dy, ny); dx = outX; dy = outY }
                4 -> {
                    // Le bouclier a servi : il s'éteint.
                    shield = false
                    fx.ring(b.x, SHIELD_Y, 16f, PaFx.FROST); fx.spark(b.x, SHIELD_Y, PxPal.CYAN, 12, 140f)
                    shake = max(shake, 3f)
                    out.sfx(PaSfx.BONUS)
                }
                else -> target?.let { strike(b, it, nx, ny) }
            }
        }
        b.vx = dx * speed; b.vy = dy * speed
        steady(b)
    }

    /** La balle frappe une pièce : elle la chauffe, et une balle chargée y ajoute son pouvoir. */
    private fun strike(b: PaBall, p: PaPiece, nx: Float, ny: Float) {
        spark(b.x - nx * Pa.R, b.y - ny * Pa.R, PaArt.RAMP[p.tint][3], 3)
        when (if (b.charged > 0f) b.power else -1) {
            // Givrante : tout casse net, même le métal, et retombe en glaçons.
            P_FROST -> heat(p, COLD)
            P_ACID -> { heat(p, BALL); matter.splash(b.x, b.y, 9f, PaMatter.ACID, PaCode.LIME); fx.flame(b.x, b.y, 5, 6f, PaFx.ACID) }
            P_BLAST -> { heat(p, BALL); matter.splash(b.x, b.y, 11f, PaMatter.PLASMA, PaMatter.FIRE_TINT.toInt()); shake = max(shake, 2f) }
            else -> heat(p, BALL)
        }
    }

    /**
     * Le rebond sur la raquette. ([dx], [dy]) est la direction après le rebond géométrique, [ny] la
     * normale touchée. La raquette classique décide autrement : sur son dessus, la balle repart
     * selon l'endroit où elle tombe. Les autres laissent parler leur forme, plus un peu d'effet.
     */
    private fun paddleHit(b: PaBall, dx: Float, dy: Float, ny: Float) {
        var x = dx; var y = dy
        val onTop = ny < -.5f
        if (pad.kind == PaPad.CLASSIC && onTop) {
            val a = ((b.x - pad.x) / pad.half).coerceIn(-1f, 1f) * CLASSIC_ANGLE
            x = sin(a); y = -cos(a)
        } else {
            val english = PaPaddle.english(pad.kind)
            x += Pa.clampAbs(pad.vel / speed * english, english * 1.6f)
        }
        var len = sqrt(x * x + y * y).coerceAtLeast(1e-4f)
        x /= len; y /= len
        if (onTop && y > -PADDLE_SLOPE) { y = -PADDLE_SLOPE; x = (if (x >= 0f) 1f else -1f) * sqrt(1f - y * y) }
        len = sqrt(x * x + y * y)
        outX = x / len; outY = y / len
        if (energyFull) {
            // Trois fioles de la même essence : la balle prend son pouvoir. Sinon, une balle de feu.
            val e = vialEssence(0)
            val triple = e >= 0 && vialEssence(1) == e && vialEssence(2) == e
            b.power = if (triple) TRIPLE[e] else P_FIRE
            b.charged = if (triple) POWER_TIME else CHARGE_TIME
            vial.fill(0); for (m in vialMix) m.fill(0)
            powers++
            if (triple) triples++
            out.sfx(PaSfx.POWER)
            shake = max(shake, 3f)
            fx.spark(b.x, b.y, BALL_A[b.power], 14, 150f); fx.ring(b.x, b.y, 18f, FX_OF[b.power]); fx.flame(b.x, b.y, 8, 6f, FX_OF[b.power])
            // Un cercle magique à la couleur du pouvoir, posé sur la raquette.
            vfx.sigil(b.x, b.y - 4f, PxVfx.tint(BALL_A[b.power]), .8f)
        } else out.sfx(PaSfx.PADDLE)
    }

    /** La raquette a pu avancer dans la balle : on la repose à sa surface. */
    private fun pushOffPaddle(b: PaBall) {
        if (!pad.overlap(b.x, b.y, Pa.R, hit)) return
        val ux = hit.nx; val uy = hit.ny
        b.x += ux * hit.t; b.y += uy * hit.t
        val dot = b.vx * ux + b.vy * uy
        if (dot < 0f) {
            val len = sqrt(b.vx * b.vx + b.vy * b.vy).coerceAtLeast(1e-4f)
            paddleHit(b, (b.vx - 2f * dot * ux) / len, (b.vy - 2f * dot * uy) / len, uy)
            b.vx = outX * speed; b.vy = outY * speed
        }
    }

    /** Une balle de plasma traverse les pièces et les chauffe au passage. */
    private fun burnThrough(b: PaBall) {
        for (p in pieces) {
            if (!p.alive || !p.breakable) continue
            val sh = p.shape
            if (b.x < sh.minX - Pa.R || b.x > sh.maxX + Pa.R || b.y < sh.minY - Pa.R || b.y > sh.maxY + Pa.R) continue
            if (sh.depth(b.x, b.y) > -Pa.R) heat(p, PLASMA)
        }
    }

    // ═══ Chaleur ══════════════════════════════════════════════════════════════════════════════

    /**
     * Entame une pièce d'un cran. [source] : [BALL], [PLASMA], [LAVA], [ACID], ou [COLD] (la balle
     * givrante, qui casse tout d'un coup). Seuls le plasma et le froid viennent à bout du métal. Les briques fondues par réaction s'enchaînent : chacune vaut plus
     * que la précédente tant que la série ne s'arrête pas.
     */
    fun heat(p: PaPiece, source: Int) {
        if (!p.alive || status != Status.PLAYING) return
        when (source) {
            BALL -> if (!p.breakable) { p.flash = .06f; out.sfx(PaSfx.METAL); return }
            PLASMA -> { if (p.heatWait > 0f) return; p.heatWait = PLASMA_HEAT_WAIT }
            COLD -> p.hp = 1
            BLAST -> p.heatWait = PLASMA_HEAT_WAIT
            CRUSH -> if (!p.breakable) return
            else -> { if (!p.breakable || p.heatWait > 0f) return; p.heatWait = if (source == LAVA) LAVA_HEAT_WAIT else ACID_HEAT_WAIT }
        }
        if (source != COLD) {
            // Une bombe ne fond pas : sa mèche s'allume. Un roc non plus : il se décroche et tombe.
            if (p.type == PaCode.B_BOMB) {
                if (p.fuse < 0f) { p.fuse = BOMB_FUSE; p.flash = .09f; idleT = 0f; out.sfx(PaSfx.CRACK) }
                return
            }
            if (p.type == PaCode.B_ROCK) { if (!p.falling) drop(p); return }
        }
        val reaction = source == PLASMA || source == LAVA || source == ACID || source == BLAST || source == CRUSH
        p.hp--
        p.flash = .09f
        idleT = 0f
        if (p.hp > 0) { score += 10; if (!reaction) out.sfx(PaSfx.CRACK); repaint(p); return }
        p.alive = false
        val cx = (p.shape.minX + p.shape.maxX) / 2f; val cy = (p.shape.minY + p.shape.maxY) / 2f
        when {
            // La balle givrante change tout en glaçons.
            source == COLD -> matter.melt(p.shape, p.id, PaMatter.ICE, PaCode.ICE)
            // Une brique de matière fond : sa matière se libère et se met à couler.
            p.type == PaCode.B_LAVA -> matter.melt(p.shape, p.id, PaMatter.LAVA, p.tint)
            p.type == PaCode.B_ACID -> matter.melt(p.shape, p.id, PaMatter.ACID, p.tint)
            p.type == PaCode.B_POWDER -> matter.melt(p.shape, p.id, PaMatter.POWDER, p.tint)
            p.type == PaCode.B_ICE -> matter.melt(p.shape, p.id, PaMatter.LIQUID, p.tint)
            p.type == PaCode.B_WATER -> matter.melt(p.shape, p.id, PaMatter.LIQUID, PaCode.ICE)
            else -> {
                // Les autres ne laissent pas de matière : elles éclatent, chacune à sa façon.
                matter.melt(p.shape, p.id, PaMatter.EMPTY, 0)
                when (p.type) {
                    PaCode.B_CRYSTAL -> splinter(cx, cy)
                    PaCode.B_BUBBLE -> { fx.ring(cx, cy, (p.shape.maxX - p.shape.minX) / 2f + 4f, PaFx.STEAM); infect(p) }
                    else -> burst(p)
                }
            }
        }
        repaint(p)
        out.sfx(PaSfx.MELT)
        if (PaCode.drops(p.type)) capsules.add(PaCapsule(cx, cy, p.type))
        fx.spark(cx, cy, PaArt.RAMP[p.tint][3], 5, 80f)
        when {
            source == COLD -> repeat(6) { fx.fleck(cx, cy, PaFx.FROST) }
            source == ACID -> fx.flame(cx, cy, 4, 8f, PaFx.ACID)
            reaction -> { fx.flame(cx, cy, 4, 8f); fx.smoke(cx, cy, 1, 6f) }
            p.type == PaCode.B_LAVA -> { fx.flame(cx, cy, 6, 8f); fx.smoke(cx, cy - 4f, 2, 6f) }
            p.type == PaCode.B_POWDER -> fx.smoke(cx, cy, 3, 8f)
        }
        gone(p, reaction, cx, cy)
    }

    /** Une pièce vient de disparaître : les points, la série, et la fin du niveau si c'était la dernière. */
    private fun gone(p: PaPiece, reaction: Boolean, cx: Float, cy: Float) {
        if (reaction) {
            chain++; chainT = CHAIN_TIME; bestChain = max(bestChain, chain)
            boil = min(MULT_MAX - .01f, boil + 1f); boilCalm = 0f
            val mult = boilLevel
            bestBoil = max(bestBoil, mult)
            score += 25 * mult
            if (mult >= 2) popup(cx, cy, mult)
        } else score += 10
        // Sans fin : rien à finir, et la place de la pièce resservira.
        if (endless) { freeIds.addLast(p.id); return }
        if (p.breakable) left--
        if (left <= 0) {
            status = Status.CLEARED; ended = 0f
            score += lives * 500
            balls.clear(); capsules.clear()
            out.sfx(PaSfx.CLEAR)
            // La fête : des étoiles d'or qui éclatent l'une après l'autre sur le terrain, et des scintillements.
            for (n in 0 until CLEAR_STARS) {
                val x = Pa.FW * (n + 1f) / (CLEAR_STARS + 1f); val y = 150f + (n % 3) * 70f
                vfx.crit(x, y, PxVfx.GOLD, 1.5f, dir = 0, delay = n * .16f)
                vfx.twinkle(x, y + 30f, PxRamps.JADE, 1f, delay = n * .16f + .1f)
            }
        }
    }

    private fun popup(x: Float, y: Float, value: Int) {
        val k = popNext; popNext = (popNext + 1) % POPUPS
        popX[k] = x; popY[k] = y; popLife[k] = POPUP_TIME; popValue[k] = value
    }

    /** Remet le fond sous une pièce, puis redessine ce qui est encore là. */
    private fun repaint(p: PaPiece) {
        val sh = p.shape
        val x0 = max(0, floor(sh.minX).toInt()); val x1 = min(Pa.FW - 1, ceil(sh.maxX).toInt())
        val y0 = max(0, floor(sh.minY).toInt()); val y1 = min(Pa.FH - 1, ceil(sh.maxY).toInt())
        // Une pièce à cheval sur le bord, ou déjà sortie : rien à repeindre au-delà du terrain.
        if (x1 < x0 || y1 < y0) return
        for (y in y0..y1) System.arraycopy(backdrop, y * Pa.FW + x0, base, y * Pa.FW + x0, x1 - x0 + 1)
        for (q in pieces) {
            if (!q.alive || q.moves) continue
            val s = q.shape
            if (s.maxX < x0 || s.minX > x1 + 1 || s.maxY < y0 || s.minY > y1 + 1) continue
            PaArt.paint(base, Pa.FW, Pa.FH, q)
        }
    }

    // ═══ Pièces vivantes ══════════════════════════════════════════════════════════════════════

    /** Les pièces qui tournent ou coulissent, les rocs qui tombent, les bombes dont la mèche brûle. */
    private fun livePieces(dt: Float) {
        if (endless) { stepWaves(dt); if (status != Status.PLAYING) return }
        var n = 0
        while (n < movers.size) {
            val p = movers[n++]
            if (!p.alive) continue
            val rest = p.rest ?: continue
            val m = p.motion
            if (p.band == SPIRAL) {
                // Le ruban en spirale est déjà placé, pièce par pièce, par sa vague.
            } else if (p.band == DESCENT) {
                // Le mur descend ; la pièce qui passe la ligne se décroche et tombe sur la raquette.
                p.shape.setMoved(rest, 0f, 0f, 1f, 0f, 0f, descY(p.slot))
                if (p.shape.maxY > DANGER_Y) drop(p)
            } else if (p.band >= 0) {
                val x = bandX(p.band, p.slot)
                p.shape.setMoved(rest, 0f, 0f, 1f, 0f, x, bandY(p.band, x))
                // Sortie du terrain : elle s'en va sans fondre.
                if (if (bandDir(p.band) > 0) x >= Pa.FW else x <= -Pa.BW) { retire(p, false); continue }
            } else if (p.falling) {
                p.fallV = min(ROCK_SPEED, p.fallV + ROCK_GRAVITY * dt)
                p.dropped += p.fallV * dt
                p.shape.setMoved(rest, 0f, 0f, 1f, 0f, 0f, p.dropped)
                if (stepNo % 10 == 0) fx.smoke((p.shape.minX + p.shape.maxX) / 2f, p.shape.minY, 1, 4f, PaFx.STEAM)
                crush(p)
                if (status != Status.PLAYING) return
                if (!p.alive) continue
            } else if (m != null) {
                if (m.spin) { val a = m.c * time * RAD; p.shape.setMoved(rest, m.a, m.b, cos(a), sin(a), 0f, 0f) }
                else { val f = sin(time * 6.2831855f / m.c); p.shape.setMoved(rest, 0f, 0f, 1f, 0f, m.a * f, m.b * f) }
            }
            // La pièce a pu avancer dans une balle : elle la repousse, et c'est un coup comme un autre.
            var i = 0
            while (i < balls.size) {
                val b = balls[i++]
                if (b.stuck) continue
                pushOffPiece(b, p)
                if (status != Status.PLAYING) return
            }
        }
        for (k in pieces.indices) {
            val p = pieces[k]
            if (p.fuse < 0f || !p.alive) continue
            p.fuse -= dt
            if (p.type == PaCode.B_BOMB) {
                if ((stepNo / 5) and 1 == 0) p.flash = .03f
                if (stepNo % 6 == 0) fx.spark((p.shape.minX + p.shape.maxX) / 2f, p.shape.minY, PxPal.YELLOW, 1, 70f)
            }
            if (p.fuse <= 0f) {
                // Une bombe explose ; une bulle gagnée par sa voisine éclate à son tour.
                if (p.type == PaCode.B_BOMB) explode(p) else { p.fuse = -1f; p.heatWait = 0f; heat(p, BLAST) }
                if (status != Status.PLAYING) return
            }
        }
    }

    private fun pushOffPiece(b: PaBall, p: PaPiece) {
        val sh = p.shape
        if (b.x < sh.minX - Pa.R || b.x > sh.maxX + Pa.R || b.y < sh.minY - Pa.R || b.y > sh.maxY + Pa.R) return
        if (pierces(b) && p.breakable) return
        val d = sh.depth(b.x, b.y, hit)
        if (d <= -Pa.R) return
        val ux = hit.nx; val uy = hit.ny
        b.x = (b.x + ux * (d + Pa.R)).coerceIn(Pa.R, Pa.FW - Pa.R); b.y = max(Pa.R, b.y + uy * (d + Pa.R))
        val dot = b.vx * ux + b.vy * uy
        if (dot >= 0f) return
        b.vx -= 2f * dot * ux; b.vy -= 2f * dot * uy
        steady(b)
        strike(b, p, ux, uy)
    }

    // ═══ Mode Sans fin ════════════════════════════════════════════════════════════════════════

    /** La difficulté : de 0 (première vague) à 3 (à partir de la septième). */
    private val tier: Float get() = min(3f, (wave - 1) / 2f)
    private fun gen(): Float { genRng = genRng * 1103515245 + 12345; return ((genRng ushr 8) and 0xffff) / 65536f }

    /** Les vagues se suivent : chacune amène ses pièces peu à peu, et la suivante arrive quand il n'en reste plus. */
    private fun stepWaves(dt: Float) {
        banner -= dt
        if (waveRest > 0f) { waveRest -= dt; if (waveRest <= 0f) nextWave(); return }
        waveT += dt
        when (waveKind) {
            W_BANDS -> { if (waveT > BANDS_TIME) feeding = false; stepBands(dt) }
            W_SNAKES -> stepBands(dt)
            W_SPIRAL -> stepSpiral(dt)
            else -> stepDescent(dt)
        }
        // Les pièces parties ne restent pas dans la liste de celles qui bougent.
        if (stepNo % 240 == 0) {
            var keep = 0
            for (r in movers.indices) { val m = movers[r]; if (m.alive) movers[keep++] = m }
            while (movers.size > keep) movers.removeAt(movers.size - 1)
        }
        if (stepNo % 20 != 0 || feeding) return
        var open = false
        for (k in pieces.indices) { val p = pieces[k]; if (p.alive && p.breakable) { open = true; break } }
        if (!open || waveT > WAVE_CAP) endWave()
    }

    private fun nextWave() {
        wave++
        waveT = 0f; feeding = true; banner = BANNER_TIME
        waveText = out.text(PaText.WAVE, wave)
        // La première vague est toujours celle des rubans ; ensuite, jamais deux fois la même de suite.
        var kind = if (forcedWave >= 0) forcedWave else if (wave == 1) W_BANDS else -1
        while (kind < 0 || (forcedWave < 0 && kind == waveKind)) kind = (gen() * W_KINDS).toInt().coerceIn(0, W_KINDS - 1)
        waveKind = kind
        val bw = Pa.BW.toFloat(); val bh = Pa.BH.toFloat()
        when (kind) {
            // Trois rubans d'abord, puis quatre, puis cinq : ils entrent par les bords et traversent tout le terrain.
            W_BANDS -> for (b in 0 until min(BANDS, 3 + (wave - 1) / 3)) openBand(b, PaShape.box(0f, BAND_TOP + b * BAND_GAP, bw, bh), BAND_SPEED + BAND_SPEED_STEP * b, Int.MAX_VALUE, 0f)
            W_SNAKES -> for (b in 0 until 3) openBand(b, PaShape.disc(bw / 2f, SNAKE_TOP + b * SNAKE_GAP, 10f), SNAKE_SPEED + 6f * b, 14 + 4 * tier.toInt(), SNAKE_AMP)
            W_SPIRAL -> openSpiral()
            else -> {
                descPhase = 0f; descNext = 0
                descRound = kind == W_BUBBLES
                descRowH = if (descRound) BUBBLE_ROW else bh
                descRows = (if (descRound) 6 else 5) + 2 * tier.toInt()
                // Quatre couleurs de bulles par vague, tirées parmi cinq.
                val skip = (gen() * BUBBLE_TINTS.size).toInt().coerceIn(0, BUBBLE_TINTS.size - 1)
                var n = 0
                for (k in BUBBLE_TINTS.indices) if (k != skip) descPalette[n++] = BUBBLE_TINTS[k]
            }
        }
    }

    /** La vague est finie : ce qui reste (le métal, ou tout si elle a trop duré) s'efface, et un répit commence. */
    private fun endWave() {
        for (k in pieces.indices) { val p = pieces[k]; if (p.alive) retire(p, true) }
        for (b in 0 until BANDS) bandOn[b] = false
        coil.clear()
        score += WAVE_BONUS * wave
        // Toutes les trois vagues, une balle de rechange revient.
        if (wave % 3 == 0 && lives < 3) lives++
        out.sfx(PaSfx.BONUS)
        waveRest = WAVE_REST
    }

    /** Une pièce s'en va sans fondre : elle quitte la matière et le décor, et sa place resservira. */
    private fun retire(p: PaPiece, puff: Boolean) {
        p.alive = false
        matter.erase(p.id, p.box)
        if (!p.moves) repaint(p)
        freeIds.addLast(p.id)
        if (puff) fx.smoke((p.shape.minX + p.shape.maxX) / 2f, (p.shape.minY + p.shape.maxY) / 2f, 2, 6f, PaFx.STEAM)
    }

    /** Inscrit une pièce du mode Sans fin, déjà à sa place, sur une place libre. */
    private fun enlist(shape: PaShape, type: Int, tint: Int): PaPiece? {
        val id = if (freeIds.size > 12) freeIds.removeFirst() else pieces.size
        if (id >= PaMatter.MAX_OWNERS - 1) return null
        val p = PaPiece(id, shape, type, tint)
        if (id == pieces.size) pieces.add(p) else pieces[id] = p
        matter.solid(shape, id, isCold = type == PaCode.B_ICE, isProof = type == PaCode.METAL)
        matter.boxOf(shape, p.box)
        return p
    }

    /** Ce qu'est une nouvelle pièce : plus on avance, plus c'est corsé. Rend -1 pour un trou, si [gaps] le permet. */
    private fun pickType(gaps: Float): Int {
        var r = gen()
        if (r < gaps) return -1
        r = gen()
        if (r < .10f + .06f * tier) return PaCode.HARD
        // Les pièces rares : une sur quatre environ.
        r = gen()
        return when {
            r < .020f -> PaCode.MULTI
            r < .038f -> PaCode.WIDE
            r < .054f -> PaCode.B_SHIELD
            r < .070f -> PaCode.B_LASER
            r < .096f -> PaCode.B_WATER
            r < .118f -> PaCode.B_POWDER
            r < .140f -> PaCode.B_ICE
            r < .162f -> PaCode.B_LAVA
            r < .190f -> PaCode.B_CRYSTAL
            r < .215f && tier >= .5f -> PaCode.B_BOMB
            r < .235f && tier >= 1f -> PaCode.B_ACID
            r < .255f && tier >= 1f -> PaCode.B_ROCK
            r < .285f && tier >= 1.5f -> PaCode.METAL
            else -> PaCode.NORMAL
        }
    }

    /** Pour un ruban de bulles : la pièce rare tirée, ou une bulle si le tirage donne une pièce ordinaire. */
    private fun pickRound(): Int = pickType(0f).let { if (it == PaCode.NORMAL || it == PaCode.HARD || it == PaCode.METAL || it == PaCode.B_ROCK) PaCode.B_BUBBLE else it }

    /** La couleur d'une pièce : celle de son espèce, ou [colour] (un rang parmi les huit couleurs vives) pour une brique ordinaire. */
    private fun tintOf(type: Int, colour: Int): Int = when (type) {
        PaCode.METAL, PaCode.B_BOMB -> PaCode.STEEL
        PaCode.MULTI, PaCode.WIDE, PaCode.B_SHIELD, PaCode.B_LASER -> PaCode.SUN
        PaCode.B_LAVA -> PaCode.T_LAVA
        PaCode.B_ICE -> PaCode.ICE
        PaCode.B_ACID -> PaCode.LIME
        PaCode.B_POWDER, PaCode.B_ROCK -> PaCode.T_STONE
        PaCode.B_WATER -> 5
        PaCode.B_CRYSTAL -> 8
        else -> Math.floorMod(colour, 8)
    }

    // ── Les files : rubans de briques et serpents de disques ──

    private fun bandDir(b: Int) = if (b and 1 == 0) 1 else -1
    /** L'abscisse de la pièce rangée à la place [slot] de la file [b], et sa hauteur à cet endroit (les serpents ondulent). */
    private fun bandX(b: Int, slot: Int) = slot * Pa.BW + bandDir(b) * bandPhase[b]
    private fun bandY(b: Int, x: Float) = if (bandAmp[b] == 0f) 0f else bandAmp[b] * sin(x * SNAKE_WAVE + b * 2f)

    /** Ouvre une file de pièces de la forme [rest] : vide, elle se remplit par son bord d'entrée. */
    private fun openBand(b: Int, rest: PaShape, speed: Float, quota: Int, amp: Float) {
        bandOn[b] = true; bandPhase[b] = 0f; bandRest[b] = rest; bandSpeed[b] = speed; bandQuota[b] = quota; bandAmp[b] = amp
        // Vers la droite, les pièces entrent par la gauche, aux places de plus en plus basses ; vers la gauche, l'inverse.
        bandEdge[b] = if (bandDir(b) > 0) 0 else Pa.FW / Pa.BW - 1
    }

    private fun stepBands(dt: Float) {
        // Une vague qui ne nourrit plus ses files les fait filer, pour vider le terrain.
        val haste = (1f + .25f * tier) * (if (feeding) 1f else 4f)
        var hungry = false
        for (b in 0 until BANDS) {
            if (!bandOn[b]) continue
            bandPhase[b] += bandSpeed[b] * haste * dt
            if (bandDir(b) > 0) while (bandX(b, bandEdge[b]) > -Pa.BW) feed(b, --bandEdge[b])
            else while (bandX(b, bandEdge[b]) < Pa.FW - Pa.BW) feed(b, ++bandEdge[b])
            if (bandQuota[b] > 0) hungry = true
        }
        if (!hungry) feeding = false
    }

    private fun feed(b: Int, slot: Int) {
        if (!feeding || bandQuota[b] <= 0) return
        bandQuota[b]--
        val rest = bandRest[b] ?: return
        // Les rubans de briques ont des trous ; un serpent n'en a pas.
        val type = pickType(if (rest.round) 0f else .12f)
        if (type < 0) return
        val shape = rest.copy()
        val x = bandX(b, slot)
        shape.setMoved(rest, 0f, 0f, 1f, 0f, x, bandY(b, x))
        // La couleur d'une file change toutes les cinq pièces.
        val p = enlist(shape, type, tintOf(type, Math.floorDiv(slot, 5) + b * 3)) ?: return
        p.rest = rest; p.band = b; p.slot = slot
        movers.add(p)
    }

    // ── Ce qui descend : le mur de briques, le plafond de bulles ──

    /** Le haut de la rangée [row]. */
    private fun descY(row: Int) = descPhase - descRowH * (row + 1)

    private fun stepDescent(dt: Float) {
        descPhase += (DESCENT_SPEED + 1.5f * tier) * dt
        while (descNext < descRows && descPhase > descNext * descRowH) {
            val row = descNext++
            // Les bulles sont rangées en quinconce, par paquets de même couleur.
            val shift = if (descRound && row and 1 == 1) Pa.BW / 2f else 0f
            val count = if (shift > 0f) Pa.COLS - 1 else Pa.COLS
            var tint = descPalette[(gen() * 4).toInt().coerceIn(0, 3)]
            for (col in 0 until count) {
                if (descRound && gen() > .55f) tint = descPalette[(gen() * 4).toInt().coerceIn(0, 3)]
                val type = if (descRound) pickRound() else pickType(.22f)
                if (type < 0) continue
                val rest = if (descRound) PaShape.disc(shift + col * Pa.BW + Pa.BW / 2f, descRowH / 2f, BUBBLE_R)
                    else PaShape.box(col * Pa.BW.toFloat(), 0f, Pa.BW.toFloat(), Pa.BH.toFloat())
                val shape = rest.copy()
                shape.setMoved(rest, 0f, 0f, 1f, 0f, 0f, descY(row))
                val p = enlist(shape, type, if (type == PaCode.B_BUBBLE) tint else tintOf(type, row + col / 3)) ?: continue
                p.rest = rest; p.band = DESCENT; p.slot = row
                movers.add(p)
            }
        }
        if (descNext >= descRows) feeding = false
        if (descRound && stepNo % 36 == 0) dropOrphans()
    }

    /** Les bulles qui ne tiennent plus à la rangée du haut, de proche en proche, se décrochent et tombent. */
    private fun dropOrphans() {
        val list = orphanList
        list.clear()
        var top = Int.MIN_VALUE
        for (k in pieces.indices) { val p = pieces[k]; if (p.alive && p.band == DESCENT) { list.add(p); if (p.slot > top) top = p.slot } }
        if (list.size < 2) return
        if (orphanSeen.size < list.size) orphanSeen = BooleanArray(list.size)
        val seen = orphanSeen
        for (i in list.indices) seen[i] = list[i].slot == top
        val reach = (BUBBLE_R * 2f + 6f) * (BUBBLE_R * 2f + 6f)
        var changed = true
        while (changed) {
            changed = false
            for (i in list.indices) {
                if (seen[i]) continue
                val a = list[i].shape
                for (j in list.indices) {
                    if (!seen[j]) continue
                    val b = list[j].shape
                    val dx = a.cx - b.cx; val dy = a.cy - b.cy
                    if (dx * dx + dy * dy < reach) { seen[i] = true; changed = true; break }
                }
            }
        }
        for (i in list.indices) if (!seen[i]) { val p = list[i]; p.loose = true; drop(p) }
        list.clear()
    }

    // ── Le ruban en spirale ──

    /** Trace le chemin de la spirale, un point par pixel, du cœur vers le dehors, et pose son moyeu. */
    private fun openSpiral() {
        val k = SPIRAL_TURN / 6.2831855f
        var n = 0; var theta = 0f; var r = SPIRAL_R0
        while (r < SPIRAL_R1) { n++; theta += 1f / r; r = SPIRAL_R0 + k * theta }
        coilX = FloatArray(n); coilY = FloatArray(n)
        theta = 0f; r = SPIRAL_R0
        for (i in 0 until n) { coilX[i] = SPIRAL_X + r * cos(theta); coilY[i] = SPIRAL_Y + r * sin(theta); theta += 1f / r; r = SPIRAL_R0 + k * theta }
        coil.clear()
        coilQuota = 40 + 12 * tier.toInt(); coilRun = 0
        add(PaShape.disc(SPIRAL_X, SPIRAL_Y, SPIRAL_R0 - 12f), PaCode.METAL, PaCode.STEEL)
    }

    /**
     * Le ruban se déroule depuis le cœur tant qu'il y a de la place : chaque pièce avance jusqu'à
     * buter sur celle d'avant, la première jusqu'au bout du chemin. Un trou dans le ruban se
     * referme tout seul, et le cœur sort une pièce de plus.
     */
    private fun stepSpiral(dt: Float) {
        var keep = 0
        for (r in coil.indices) { val p = coil[r]; if (p.alive && p.band == SPIRAL) coil[keep++] = p }
        while (coil.size > keep) coil.removeAt(coil.size - 1)
        val v = (SPIRAL_SPEED + 6f * tier) * dt
        var limit = coilX.size - 1f
        for (r in coil.indices) {
            val p = coil[r]
            val next = min(limit, p.along + v)
            if (next > p.along) p.along = next
            limit = p.along - SPIRAL_STEP
            val i = p.along.toInt().coerceIn(0, coilX.size - 1)
            p.shape.setMoved(coilRest, 0f, 0f, 1f, 0f, coilX[i], coilY[i])
        }
        if (coilQuota <= 0) { feeding = false; return }
        if (coil.isNotEmpty() && coil[coil.size - 1].along < SPIRAL_STEP) return
        // Les bulles sortent par paquets de deux à quatre de la même couleur.
        if (coilRun <= 0) {
            coilRun = 2 + (gen() * 3f).toInt()
            var tint = coilTint
            while (tint == coilTint) tint = BUBBLE_TINTS[(gen() * BUBBLE_TINTS.size).toInt().coerceIn(0, BUBBLE_TINTS.size - 1)]
            coilTint = tint
        }
        coilRun--; coilQuota--
        val type = pickRound()
        val shape = coilRest.copy()
        shape.setMoved(coilRest, 0f, 0f, 1f, 0f, coilX[0], coilY[0])
        val p = enlist(shape, type, if (type == PaCode.B_BUBBLE) coilTint else tintOf(type, 0)) ?: return
        p.rest = coilRest; p.band = SPIRAL; p.along = 0f
        movers.add(p); coil.add(p)
    }

    // ═══ Le tir ═══════════════════════════════════════════════════════════════════════════════

    private fun shoot(x: Float, y: Float, vx: Float, vy: Float, frag: Boolean) {
        for (k in 0 until SHOTS) if (!shotOn[k]) { shotOn[k] = true; shotX[k] = x; shotY[k] = y; shotVX[k] = vx; shotVY[k] = vy; shotFrag[k] = frag; return }
    }

    private fun fire(x: Float) = shoot(x, pad.topAt(x) - 3f, 0f, -SHOT_SPEED, false)

    /** Les traits de la raquette et les éclats de cristal : ils volent tout droit et entament la première pièce touchée. */
    private fun moveShots(dt: Float) {
        for (k in 0 until SHOTS) {
            if (!shotOn[k]) continue
            shotX[k] += shotVX[k] * dt; shotY[k] += shotVY[k] * dt
            val x = shotX[k]; val y = shotY[k]
            if (y < 0f || y > Pa.FH || x < 0f || x >= Pa.FW) { shotOn[k] = false; continue }
            if (!shotFrag[k]) matter.stir(x, y, 1.5f)
            for (n in pieces.indices) {
                val p = pieces[n]
                val sh = p.shape
                if (!p.alive || x < sh.minX || x > sh.maxX || y < sh.minY || y > sh.maxY || !sh.contains(x, y)) continue
                shotOn[k] = false
                fx.spark(x, y, if (shotFrag[k]) PxPal.WHITE else PxPal.YELLOW, 3, 90f)
                heat(p, if (shotFrag[k]) CRUSH else BALL)
                if (status != Status.PLAYING) return
                break
            }
        }
    }

    // ═══ Les façons d'éclater ═════════════════════════════════════════════════════════════════

    /** Une brique ordinaire éclate : ses éclats giclent dans tous les sens, puis retombent. */
    private fun burst(p: PaPiece) {
        val sh = p.shape
        val bw = sh.maxX - sh.minX; val bh = sh.maxY - sh.minY
        val n = (bw * bh / 28f).toInt().coerceIn(6, 14)
        val cx = (sh.minX + sh.maxX) / 2f; val cy = (sh.minY + sh.maxY) / 2f
        for (k in 0 until n) {
            val i = shNext; shNext = (shNext + 1) % SHARDS
            val a = rnd() * 6.2831855f; val v = 50f + rnd() * 130f
            shX[i] = cx + (rnd() - .5f) * bw * .6f; shY[i] = cy + (rnd() - .5f) * bh * .6f
            shVX[i] = cos(a) * v; shVY[i] = sin(a) * v - 50f
            shLife[i] = SHARD_LIFE; shTint[i] = p.tint.toByte()
        }
    }

    private fun moveShards(dt: Float) {
        for (i in 0 until SHARDS) {
            if (shLife[i] <= 0f) continue
            shLife[i] -= dt
            shVY[i] += SHARD_GRAVITY * dt
            var x = shX[i] + shVX[i] * dt; val y = shY[i] + shVY[i] * dt
            // Ils rebondissent mollement sur les murs et le plafond.
            if (x < 1f) { x = 1f; shVX[i] = -shVX[i] * .6f } else if (x > Pa.FW - 2f) { x = Pa.FW - 2f; shVX[i] = -shVX[i] * .6f }
            if (y < 1f && shVY[i] < 0f) shVY[i] = -shVY[i] * .5f
            shX[i] = x; shY[i] = y
            if (shVY[i] > 0f && y >= Pa.PAD_Y - 8f && y <= Pa.PAD_Y + 8f && abs(x - pad.x) <= pad.half && y >= pad.topAt(x) - 2f) {
                // Rattrapé : il nourrit les fioles, d'autant plus que ça bout.
                shLife[i] = 0f
                if (status == Status.PLAYING) { val k = boilLevel; pour(PaEssence.of(shTint[i].toInt()), SHARD_DROPS * k); score += 5 * k }
                if (catchWait <= 0f) { out.sfx(PaSfx.CATCH); catchWait = .07f }
            } else if (y > Pa.FH - 3f) shLife[i] = 0f
        }
    }

    /** Un cristal vole en huit éclats tranchants, qui partent en étoile. */
    private fun splinter(cx: Float, cy: Float) {
        for (k in 0 until 8) {
            val a = k * .7853982f + .3926991f
            shoot(cx + cos(a) * 5f, cy + sin(a) * 5f, cos(a) * FRAG_SPEED, sin(a) * FRAG_SPEED, true)
        }
        fx.ring(cx, cy, 14f, PaFx.FROST)
        vfx.impact(cx, cy, PxRamps.ICE, 1.6f, dir = 0)
        out.sfx(PaSfx.CRACK)
    }

    /** Une bulle qui éclate emporte, un instant plus tard, ses voisines de la même couleur. */
    private fun infect(p: PaPiece) {
        val a = p.shape
        for (k in pieces.indices) {
            val q = pieces[k]
            if (!q.alive || q.type != PaCode.B_BUBBLE || q.tint != p.tint || q.fuse >= 0f) continue
            val b = q.shape
            val reach = (a.maxX - a.minX + b.maxX - b.minX) / 2f + 6f
            val dx = a.cx - b.cx; val dy = a.cy - b.cy
            if (dx * dx + dy * dy < reach * reach) q.fuse = BUBBLE_FUSE
        }
    }

    /** Un roc touché se décroche : il devient une pièce qui tombe. */
    private fun drop(p: PaPiece) {
        if (!p.moves) movers.add(p)
        p.band = -1
        // Il part de là où il est, et tombe sur sa propre copie : la forme du niveau ne bouge pas.
        p.rest = p.shape.copy(); p.shape = p.shape.copy(); p.motion = null
        p.falling = true; p.fallV = 0f; p.dropped = 0f
        idleT = 0f
        // Il n'est plus peint avec le décor.
        repaint(p)
        out.sfx(PaSfx.CRACK)
        fx.smoke((p.shape.minX + p.shape.maxX) / 2f, p.shape.minY, 3, 8f, PaFx.STEAM)
    }

    /** Le roc qui tombe écrase les pièces qu'il rencontre, puis éclate : au bout de quelques-unes, sur du métal, sur la raquette ou au fond. */
    private fun crush(p: PaPiece) {
        val sh = p.shape
        if (p.loose) {
            // Une bulle décrochée tombe sans rien écraser, et éclate en bas ou sur la raquette, sans mal.
            if (sh.maxY >= Pa.FH - 4f || (sh.maxY >= Pa.PAD_Y - 1f && sh.maxX > pad.x - pad.half && sh.minX < pad.x + pad.half)) {
                p.alive = false
                matter.melt(sh, p.id, PaMatter.EMPTY, 0)
                fx.ring(sh.cx, sh.cy, 12f, PaFx.STEAM)
                score += 40 * boilLevel
                gone(p, true, sh.cx, sh.cy)
            }
            return
        }
        if (sh.maxY >= Pa.FH - 4f) { shatter(p); return }
        if (sh.maxY >= Pa.PAD_Y - 1f && sh.minY < Pa.PAD_Y + 10f && sh.maxX > pad.x - pad.half && sh.minX < pad.x + pad.half) { shatter(p, true); return }
        for (k in pieces.indices) {
            val q = pieces[k]
            if (q === p || !q.alive) continue
            val s2 = q.shape
            if (s2.maxX < sh.minX || s2.minX > sh.maxX || s2.maxY < sh.minY || s2.minY > sh.maxY) continue
            if (!pokes(sh, s2) && !pokes(s2, sh)) continue
            if (!q.breakable) { shatter(p); return }
            // Un autre roc : il part avec lui.
            if (q.type == PaCode.B_ROCK) { if (!q.falling) heat(q, CRUSH); continue }
            heat(q, CRUSH)
            if (status != Status.PLAYING) return
            fx.spark((s2.minX + s2.maxX) / 2f, sh.maxY, PaArt.RAMP[p.tint][3], 4, 110f)
            shake = max(shake, 2f)
            p.fallV *= .45f
            if (++p.crushed >= ROCK_CRUSHES) { shatter(p); return }
        }
    }

    /** Vrai si un point du bord (ou le centre) de [a] est dans [b]. */
    private fun pokes(a: PaShape, b: PaShape): Boolean {
        if (b.contains(a.cx, a.cy)) return true
        if (a.round) { for (k in 0 until 8) if (b.contains(a.cx + a.r * cos(k * .7853982f), a.cy + a.r * sin(k * .7853982f))) return true }
        else for (i in 0 until a.n) {
            val j = (i + 1) % a.n
            if (b.contains(a.xs[i], a.ys[i]) || b.contains((a.xs[i] + a.xs[j]) / 2f, (a.ys[i] + a.ys[j]) / 2f)) return true
        }
        return false
    }

    /** Le roc éclate en gravats, qui retombent comme de la poudre. */
    private fun shatter(p: PaPiece, onPaddle: Boolean = false) {
        p.alive = false
        if (p.type == PaCode.B_ROCK) matter.melt(p.shape, p.id, PaMatter.POWDER, PaCode.T_STONE)
        else {
            // Une brique du mur qui descend : elle ne laisse rien, et fait mal à la raquette.
            matter.erase(p.id, p.box)
            if (onPaddle) { shrinkT = SHRINK_TIME; spill(90); out.sfx(PaSfx.HURT) }
        }
        val cx = (p.shape.minX + p.shape.maxX) / 2f; val cy = (p.shape.minY + p.shape.maxY) / 2f
        fx.smoke(cx, cy, 6, 10f, PaFx.STEAM); fx.spark(cx, cy, PaArt.RAMP[p.tint][3], 10, 150f); fx.ring(cx, cy, 14f, PaFx.SMOKE)
        shake = max(shake, 4f)
        out.sfx(PaSfx.THUD)
        gone(p, p.type == PaCode.B_ROCK, cx, cy)
    }

    /** La bombe explose : son corps part en plasma, et tout ce qui l'entoure est entamé, métal et autres bombes compris. */
    private fun explode(p: PaPiece) {
        p.alive = false; p.fuse = -1f
        val cx = (p.shape.minX + p.shape.maxX) / 2f; val cy = (p.shape.minY + p.shape.maxY) / 2f
        matter.melt(p.shape, p.id, PaMatter.PLASMA, PaMatter.FIRE_TINT.toInt())
        repaint(p)
        matter.splash(cx, cy, BLAST_CORE, PaMatter.PLASMA, PaMatter.FIRE_TINT.toInt())
        fx.explosion(cx, cy, 2f); fx.ring(cx, cy, BLAST_RADIUS, PaFx.FIRE); fx.smoke(cx, cy - 6f, 5, 14f)
        vfx.blast(cx, cy, PxVfx.HOT, 3.2f)
        shake = max(shake, 7f); skyFlash = .08f
        out.sfx(PaSfx.BOOM)
        gone(p, true, cx, cy)
        for (k in pieces.indices) {
            if (status != Status.PLAYING) return
            val q = pieces[k]
            if (!q.alive || q.shape.depth(cx, cy) <= -BLAST_RADIUS) continue
            q.heatWait = 0f
            heat(q, BLAST)
        }
    }

    private fun spark(x: Float, y: Float, color: Int, count: Int) = fx.spark(x, y, color, count)

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    /** Coin haut gauche du terrain dans un écran de [w] × [h]. */
    fun originX(w: Int) = (w - Pa.FW) / 2
    fun originY(h: Int) = Pa.HUD + max(0, (h - Pa.HUD - Pa.FH) / 5)

    fun draw(s: PxScreen) {
        s.clear(PxPal.BLACK)
        if (s.w < Pa.FW) return
        val ox = originX(s.w); val oy = originY(s.h)
        val frame = stepNo / 8
        // Le fond et les pièces, peints d'avance.
        for (y in 0 until Pa.FH) {
            val sy = oy + y
            if (sy < 0 || sy >= s.h) continue
            System.arraycopy(base, y * Pa.FW, s.buf, sy * s.w + ox, Pa.FW)
        }
        for (p in movers) if (p.alive) { if (p.band >= 0 && !p.shape.round) drawBandBrick(s, ox, oy, p) else PaArt.paint(s.buf, s.w, s.h, p, ox, oy) }
        for (p in pieces) if (p.alive && p.flash > 0f) flash(s, ox, oy, p)
        drawFurnace(s, ox, oy, frame)
        if (shield) {
            // Le bouclier : une barrière qui scintille, juste au-dessus des braises.
            val sy = oy + SHIELD_Y.toInt()
            if (sy in 0 until s.h - 1) for (x in 0 until Pa.FW) {
                val glint = (x + frame * 3) % 12
                s.buf[sy * s.w + ox + x] = if (glint < 2) PxPal.WHITE else PxPal.CYAN
                if (glint < 6) s.buf[(sy + 1) * s.w + ox + x] = PxPal.SKY
            }
        }
        drawMatter(s, ox, oy, frame)
        for (k in 0 until SHOTS) if (shotOn[k]) {
            val x = ox + shotX[k].toInt(); val y = oy + shotY[k].toInt()
            if (shotFrag[k]) { s.rect(x - 1, y - 1, 3, 3, PxPal.CYAN); s.rect(x, y, 1, 1, PxPal.WHITE) }
            else { s.rect(x, y, 1, 6, PxPal.YELLOW); s.rect(x, y, 1, 2, PxPal.WHITE) }
        }
        // Les éclats : deux pixels vifs, qui scintillent.
        for (i in 0 until SHARDS) if (shLife[i] > 0f) {
            val ramp = PaArt.RAMP[shTint[i].toInt()]
            s.rect(ox + shX[i].toInt(), oy + shY[i].toInt(), 2, 2, if ((i + frame) and 3 == 0) PxPal.WHITE else ramp[3])
            s.px(ox + shX[i].toInt(), oy + shY[i].toInt() + 1, ramp[2])
        }
        for (c in capsules) drawCapsule(s, ox + c.x.roundToInt(), oy + c.y.roundToInt(), c.type, frame)
        for (i in 0..2) { vialFill[i] = vial[i] / VIAL_MAX.toFloat(); vialColor[i] = vialEssence(i).let { if (it < 0) PxPal.SLATE else PaEssence.COLOR[it] } }
        pad.draw(s, ox, oy, vialFill, vialColor, energyFull, wideT > 0f, frame)
        for (b in balls) drawBall(s, ox, oy, b, frame)
        fx.draw(s, ox, oy)
        vfx.draw(s, ox, oy)
        // Sans fin : le numéro de la vague qui arrive, un instant.
        if (endless && banner > 0f && (banner > .5f || (stepNo / 8) and 1 == 0)) s.text(font, waveText, ox + Pa.FW / 2, oy + 330, PxPal.YELLOW, 1, 3, PxPal.BLACK)
        for (k in 0 until POPUPS) {
            if (popLife[k] <= 0f) continue
            val v = popValue[k]
            val text = multLabels[v] ?: out.text(PaText.MULT, v).also { multLabels[v] = it }
            val rise = ((POPUP_TIME - popLife[k]) * 26f).toInt()
            s.text(font, text, ox + popX[k].toInt(), oy + popY[k].toInt() - 4 - rise, if (v >= 10) PxPal.PINK else if (v >= 5) PxPal.ORANGE else PxPal.YELLOW, 1, if (v >= 5) 2 else 1, PxPal.BLACK)
        }
        // Hors du terrain : le noir, et un liseré le long des murs.
        if (ox > 0) { s.rect(0, Pa.HUD, ox, s.h - Pa.HUD, PxPal.BLACK); s.rect(ox + Pa.FW, Pa.HUD, s.w - ox - Pa.FW, s.h - Pa.HUD, PxPal.BLACK); s.rect(ox - 2, oy, 2, Pa.FH, PxPal.SLATE); s.rect(ox + Pa.FW, oy, 2, Pa.FH, PxPal.SLATE) }
        if (oy + Pa.FH < s.h) s.rect(0, oy + Pa.FH, s.w, s.h - oy - Pa.FH, PxPal.BLACK)
        drawHud(s, ox)
    }

    /** Les briques des bandes sont toutes droites et de la même taille : chacune est peinte une fois par espèce, puis recopiée. */
    private val brickArt = arrayOfNulls<IntArray>(16 * 32 * 4)

    private fun drawBandBrick(s: PxScreen, ox: Int, oy: Int, p: PaPiece) {
        val key = (p.type * 32 + p.tint) * 4 + p.hp.coerceIn(0, 3)
        val img = brickArt[key] ?: IntArray(Pa.BW * Pa.BH).also {
            val model = PaPiece(0, PaShape.box(0f, 0f, Pa.BW.toFloat(), Pa.BH.toFloat()), p.type, p.tint)
            model.hp = p.hp
            PaArt.paint(it, Pa.BW, Pa.BH, model)
            brickArt[key] = it
        }
        val x0 = floor(p.shape.minX + .5f).toInt(); val y0 = oy + floor(p.shape.minY + .5f).toInt()
        val from = max(0, -x0); val to = min(Pa.BW, Pa.FW - x0)
        if (to <= from) return
        for (row in 0 until Pa.BH) {
            val sy = y0 + row
            if (sy < 0 || sy >= s.h) continue
            System.arraycopy(img, row * Pa.BW + from, s.buf, sy * s.w + ox + x0 + from, to - from)
        }
    }

    private fun flash(s: PxScreen, ox: Int, oy: Int, p: PaPiece) {
        val sh = p.shape; val mine = (p.id + 1).toShort()
        val x0 = max(0, floor(sh.minX).toInt()); val x1 = min(Pa.FW - 1, ceil(sh.maxX).toInt())
        val y0 = max(0, floor(sh.minY).toInt()); val y1 = min(Pa.FH - 1, ceil(sh.maxY).toInt())
        for (y in y0..y1) for (x in x0..x1) if (matter.owner[y * Pa.FW + x] == mine) s.px(ox + x, oy + y, PxPal.WHITE)
    }

    /** La fournaise : une ligne de braises tout en bas du terrain, là où finit ce qui tombe. */
    private fun drawFurnace(s: PxScreen, ox: Int, oy: Int, frame: Int) {
        for (r in 0..3) {
            val sy = oy + Pa.FH - 1 - r
            if (sy < 0 || sy >= s.h) continue
            val o = sy * s.w + ox
            for (x in 0 until Pa.FW) {
                val glow = (x * 13 + (frame + r * 3) * 7 + (x / 5) * 11) and 15
                s.buf[o + x] = when (r) {
                    0 -> if (glow < 3) PxPal.YELLOW else if (glow < 9) PxPal.ORANGE else PxPal.FLAME
                    1 -> if (glow < 2) PxPal.ORANGE else if (glow < 8) PxPal.FLAME else PxPal.RED
                    2 -> if (glow < 5) PxPal.RED else PxPal.MAROON
                    else -> if (glow < 3) PxPal.MAROON else continue
                }
            }
        }
    }

    private fun drawMatter(s: PxScreen, ox: Int, oy: Int, frame: Int) {
        val kind = matter.kind; val tint = matter.tint; val life = matter.life
        // De temps en temps, la matière lâche un effet : une bulle, une braise, une fumerolle.
        val emit = emitFx; emitFx = false
        val charging = matter.skyCount > STORM_NEED * 6 / 10
        val skyRows = PaMatter.SKY_BAND * 2
        for (y in 0 until Pa.FH) {
            if (matter.rows[y] == 0) continue
            val sy = oy + y
            if (sy < 0 || sy >= s.h) continue
            val row = y * Pa.FW; val o = sy * s.w + ox
            for (x in 0 until Pa.FW) {
                val k = kind[row + x]
                if (k < PaMatter.ICE) continue
                val ramp = PaArt.RAMP[tint[row + x].toInt()]
                val shimmer = (x * 7 + y * 13 + frame) and 7
                if (emit && (k == PaMatter.LAVA || k == PaMatter.ACID || k == PaMatter.PLASMA)) {
                    val roll = fx.rnd()
                    if (k == PaMatter.PLASMA) { if (roll < .003f) fx.flame(x + .5f, y.toFloat(), 1, 1f, PaFx.FIRE, .6f) }
                    else if (y > 0 && kind[row + x - Pa.FW] == PaMatter.EMPTY) {
                        if (k == PaMatter.LAVA) { if (roll < .0015f) fx.bubble(x + .5f, y - 1f, PaFx.FIRE) else if (roll < .0023f) fx.ember(x + .5f, y - 1f) else if (roll < .0028f) fx.smoke(x + .5f, y - 2f, 1, 1f) }
                        else if (roll < .002f) fx.bubble(x + .5f, y - 1f, PaFx.ACID) else if (roll < .003f) fx.smoke(x + .5f, y - 2f, 1, 1f, PaFx.ACID)
                    }
                }
                s.buf[o + x] = when (k) {
                    PaMatter.ICE -> if ((x * 5 + y * 3) and 7 == 0) PxPal.WHITE else ramp[2]
                    PaMatter.STONE -> if ((x * 3 + y * 7) and 3 == 0) ramp[2] else ramp[1]
                    PaMatter.POWDER -> if ((x * 5 + y * 11) and 3 == 0) ramp[3] else ramp[2]
                    PaMatter.LIQUID -> if (y == 0 || kind[row + x - Pa.FW] != PaMatter.LIQUID) ramp[3] else ramp[2]
                    // La lave luit : une croûte claire en surface, des braises qui passent dessous.
                    PaMatter.LAVA -> if (y == 0 || kind[row + x - Pa.FW] != PaMatter.LAVA) ramp[3] else if (shimmer < 2) ramp[1] else ramp[2]
                    PaMatter.ACID -> if (y == 0 || kind[row + x - Pa.FW] != PaMatter.ACID || shimmer == 0) ramp[3] else ramp[1]
                    PaMatter.CLOUD -> if (y < skyRows && (skyFlash > 0f || (charging && (x * 31 + y * 17 + stepNo * 7) % 67 == 0))) PxPal.WHITE else if (life[row + x] > 0) { if (shimmer == 0) PxPal.PALE else PxPal.WHITE } else if (shimmer < 3) ramp[3] else ramp[2]
                    else -> PaArt.PLASMA[min(6, (life[row + x] + ((x + y + frame) and 3) * 4) / 8)]
                }
            }
        }
    }

    private fun drawCapsule(s: PxScreen, cx: Int, cy: Int, type: Int, frame: Int) {
        val body = when (type) { PaCode.MULTI -> PxPal.SKY; PaCode.WIDE -> PxPal.LIME; PaCode.B_SHIELD -> PxPal.CYAN; else -> PxPal.ORANGE }
        val dark = when (type) { PaCode.MULTI -> PxPal.BLUE; PaCode.WIDE -> PxPal.GREEN; PaCode.B_SHIELD -> PxPal.BLUE; else -> PxPal.RED }
        s.rect(cx - 6, cy - 4, 12, 8, PxPal.BLACK); s.rect(cx - 7, cy - 3, 14, 6, PxPal.BLACK)
        s.rect(cx - 6, cy - 3, 12, 6, body); s.rect(cx - 6, cy + 1, 12, 2, dark)
        s.rect(cx - 5, cy - 3, 10, 1, if (frame and 1 == 0) PxPal.WHITE else PxPal.CREAM)
        when (type) {
            PaCode.MULTI -> { s.rect(cx - 1, cy - 2, 2, 2, PxPal.WHITE); s.rect(cx - 4, cy, 2, 2, PxPal.WHITE); s.rect(cx + 2, cy, 2, 2, PxPal.WHITE) }
            PaCode.WIDE -> { s.rect(cx - 4, cy - 1, 8, 2, PxPal.WHITE); s.px(cx - 5, cy - 1, PxPal.WHITE); s.px(cx + 4, cy, PxPal.WHITE) }
            // Bouclier : une barre. Tir : deux traits.
            PaCode.B_SHIELD -> { s.rect(cx - 4, cy, 8, 2, PxPal.WHITE); s.px(cx - 4, cy - 1, PxPal.WHITE); s.px(cx + 3, cy - 1, PxPal.WHITE) }
            else -> { s.rect(cx - 3, cy - 2, 1, 4, PxPal.WHITE); s.rect(cx + 2, cy - 2, 1, 4, PxPal.WHITE) }
        }
    }

    private fun drawBall(s: PxScreen, ox: Int, oy: Int, b: PaBall, frame: Int) {
        val hot = b.charged > 0f
        val a = if (hot) BALL_A[b.power] else PxPal.PALE
        val c2 = if (hot) BALL_B[b.power] else PxPal.GREY
        if (!b.stuck) for (k in b.trailN - 1 downTo 1) s.disc(ox + b.trailX[k], oy + b.trailY[k], if (k < 3) 1.6f else 1f, if (k < 3) (if (hot) a else PxPal.GREY) else if (hot) c2 else PxPal.STEEL)
        val x = ox + b.x; val y = oy + b.y
        s.disc(x, y, Pa.R + 1f, PxPal.BLACK)
        s.disc(x, y, Pa.R, if (hot && frame and 1 == 0) c2 else a)
        s.disc(x - 1f, y - 1f, 1.2f, PxPal.WHITE)
    }

    private fun drawHud(s: PxScreen, ox: Int) {
        s.rect(0, 0, s.w, Pa.HUD, PxPal.BLACK)
        s.rect(0, Pa.HUD - 1, s.w, 1, PxPal.SLATE)
        for (i in 0 until 3) { s.disc(ox + 12f + i * 11f, 11f, 3.4f, if (i < lives) PxPal.PALE else PxPal.SLATE); if (i < lives) s.disc(ox + 11f + i * 11f, 10f, 1.2f, PxPal.WHITE) }
        // Les trois fioles : un goulot, un ventre qui se remplit de la couleur de son essence.
        val full = energyFull && (stepNo / 12) and 1 == 0
        for (i in 0..2) {
            val x = ox + 50 + i * 14
            val glass = if (full) PxPal.WHITE else PxPal.GREY
            s.rect(x + 3, 3, 4, 1, glass); s.rect(x + 3, 4, 1, 3, glass); s.rect(x + 6, 4, 1, 3, glass)
            s.frame(x, 7, 10, 12, glass)
            val level = (10 * vial[i] / VIAL_MAX).coerceIn(0, 10)
            if (level > 0) {
                val color = PaEssence.COLOR[vialEssence(i).coerceAtLeast(0)]
                s.rect(x + 1, 18 - level, 8, level, color)
                s.rect(x + 1, 18 - level, 8, 1, PxPal.WHITE)
            }
        }
        s.text(font, if (endless) waveText else label, ox + Pa.FW / 2, 8, PxPal.YELLOW, 1)
        // L'ébullition, tant qu'elle multiplie quelque chose.
        val k = boilLevel
        if (k >= 2) {
            val text = multLabels[k] ?: out.text(PaText.MULT, k).also { multLabels[k] = it }
            s.text(font, text, ox + Pa.FW - 72, 5, if (k >= 7) PxPal.PINK else if (k >= 4) PxPal.ORANGE else PxPal.YELLOW, 2, 2, PxPal.MAROON)
        }
        s.number(font, min(score, 999999), 6, ox + Pa.FW - 30 - 36, 8, PxPal.WHITE)
    }

    companion object {
        /** Vitesse de la balle au début du niveau, en pixels par seconde. */
        const val BALL_SPEED = 250f
        const val PAD_SPEED = 1500f
        /** Raquette classique : angle de sortie, en radians, d'une balle tombée tout au bord. */
        const val CLASSIC_ANGLE = 1.05f
        const val LAUNCH_ANGLE = .32f
        /** Pente minimale d'une balle (sinus de l'angle avec l'horizontale). */
        const val MIN_SLOPE = .13f
        const val PADDLE_SLOPE = .3f
        /** Gouttes pour remplir une fiole. */
        const val VIAL_MAX = 200
        const val ENERGY_MAX = VIAL_MAX * 3
        /** Durée d'une balle de feu, et d'une balle née de trois fioles pareilles. */
        const val CHARGE_TIME = 6f
        const val POWER_TIME = 8f
        /** Les pouvoirs d'une balle chargée. Feu, plasma et lave traversent les pièces ; les autres rebondissent. */
        const val P_FIRE = 0
        const val P_PLASMA = 1
        const val P_LAVA = 2
        const val P_FROST = 3
        const val P_ACID = 4
        const val P_BLAST = 5
        /** Le pouvoir donné par trois fioles de chaque essence, dans l'ordre de [PaEssence]. */
        private val TRIPLE = intArrayOf(P_LAVA, P_FROST, P_ACID, P_BLAST, P_PLASMA)
        private val BALL_A = intArrayOf(PxPal.YELLOW, PxPal.PINK, PxPal.ORANGE, PxPal.CYAN, PxPal.LIME, PxPal.YELLOW)
        private val BALL_B = intArrayOf(PxPal.ORANGE, PxPal.WHITE, PxPal.RED, PxPal.WHITE, PxPal.GREEN, PxPal.CREAM)
        /** L'ébullition tient [BOIL_HOLD] secondes sans réaction, puis retombe de [BOIL_DECAY] cran par seconde. */
        const val BOIL_HOLD = 1.5f
        const val BOIL_DECAY = .5f
        const val WIDE_TIME = 15f
        const val MAX_BALLS = 6
        const val CAPSULE_SPEED = 80f
        const val PLASMA_HEAT_WAIT = .25f
        const val LAVA_HEAT_WAIT = .5f
        const val ACID_HEAT_WAIT = .4f
        /** Ce qui entame une pièce. */
        const val BALL = 0
        const val PLASMA = 1
        const val LAVA = 2
        const val ACID = 3
        const val COLD = 4
        /** Le souffle d'une bombe, et le poids d'un roc qui tombe. */
        const val BLAST = 5
        const val CRUSH = 6
        /** Bombe : la mèche, le rayon du souffle, et celui de la boule de plasma au centre. */
        const val BOMB_FUSE = .16f
        const val BLAST_RADIUS = 44f
        const val BLAST_CORE = 13f
        /** Roc : sa chute (pixels par seconde carrée, vitesse limite), et le nombre de pièces qu'il écrase avant d'éclater. */
        const val ROCK_GRAVITY = 520f
        const val ROCK_SPEED = 300f
        const val ROCK_CRUSHES = 4
        private const val RAD = 0.017453292f
        /** Le bouclier : sa hauteur dans le terrain. */
        const val SHIELD_Y = Pa.FH - 12f
        /** Le tir : sa durée, sa cadence, la vitesse des traits, et combien peuvent voler à la fois. */
        const val LASER_TIME = 8f
        const val SHOT_EVERY = .28f
        const val SHOT_SPEED = 430f
        const val SHOTS = 64
        /** Sans fin : les figures des vagues. Toutes amènent leurs pièces peu à peu. */
        const val W_BANDS = 0
        const val W_SNAKES = 1
        const val W_WALL = 2
        const val W_SPIRAL = 3
        const val W_BUBBLES = 4
        const val W_KINDS = 5
        /** Une vague qui traîne est balayée au bout de [WAVE_CAP] secondes ; [WAVE_REST] secondes de répit avant la suivante. */
        const val WAVE_CAP = 120f
        const val WAVE_REST = 1.6f
        const val WAVE_BONUS = 250
        const val BANNER_TIME = 2.2f
        /** Les rubans : cinq au plus, trois à la première vague ; ils entrent par les bords pendant [BANDS_TIME] secondes. */
        const val BANDS = 5
        const val BAND_TOP = 70f
        const val BAND_GAP = 48f
        const val BANDS_TIME = 60f
        /** Vitesse du ruban du haut, en pixels par seconde, et supplément par ruban en dessous. */
        const val BAND_SPEED = 22f
        const val BAND_SPEED_STEP = 3f
        /** Les serpents : trois trains de disques qui ondulent en traversant le terrain. */
        const val SNAKE_TOP = 90f
        const val SNAKE_GAP = 60f
        const val SNAKE_SPEED = 34f
        const val SNAKE_AMP = 20f
        const val SNAKE_WAVE = .045f
        /** Le mur et les bulles qui descendent : leur vitesse, et la ligne où les pièces se décrochent. */
        const val DESCENT = BANDS
        const val DESCENT_SPEED = 7f
        const val DANGER_Y = 400f
        const val BUBBLE_R = 11f
        const val BUBBLE_ROW = 21f
        /** Une bulle gagnée par sa voisine éclate après ce délai : la couleur part en cascade. */
        const val BUBBLE_FUSE = .07f
        private val BUBBLE_TINTS = intArrayOf(0, 2, 3, 5, 6)
        /** La spirale : son cœur, ses rayons, l'écart entre deux tours, le pas entre deux pièces et leur vitesse. */
        const val SPIRAL = BANDS + 1
        const val SPIRAL_X = 180f
        const val SPIRAL_Y = 205f
        const val SPIRAL_R0 = 24f
        const val SPIRAL_R1 = 126f
        const val SPIRAL_TURN = 24f
        const val SPIRAL_STEP = 22f
        const val SPIRAL_SPEED = 30f
        /** Les éclats d'une brique : combien à la fois, leur chute, leur durée, et les gouttes que vaut chacun dans une fiole. */
        const val SHARDS = 320
        const val SHARD_GRAVITY = 300f
        const val SHARD_LIFE = 7f
        const val SHARD_DROPS = 14
        const val FRAG_SPEED = 240f
        /** Délai, en secondes, au-delà duquel une série de réactions retombe à zéro. */
        const val CHAIN_TIME = 1.2f
        /** Le plus grand multiplicateur d'ébullition. */
        const val MULT_MAX = 9
        const val POPUPS = 8
        const val POPUP_TIME = .9f
        /** Raquette touchée par l'acide : sa largeur est multipliée par [SHRINK] pendant [SHRINK_TIME] secondes. */
        const val SHRINK = .65f
        const val SHRINK_TIME = 6f
        const val IDLE_LIMIT = 10f
        /** Durée d'un battement de la matière. */
        const val MATTER_DT = 1f / 60f
        /** Cases de nuage qu'il faut en haut du terrain pour un coup de foudre, et repos entre deux coups. */
        const val STORM_NEED = 450
        const val STORM_PAUSE = 1.2f
        const val BOLT_POINTS = 9
        /** Les étoiles d'or qui éclatent sur le terrain quand un niveau est fini. */
        private const val CLEAR_STARS = 6
        /** La palette d'effets de chaque pouvoir de balle. */
        private val FX_OF = intArrayOf(PaFx.FIRE, PaFx.PLASMA, PaFx.FIRE, PaFx.FROST, PaFx.ACID, PaFx.FIRE)
    }
}
