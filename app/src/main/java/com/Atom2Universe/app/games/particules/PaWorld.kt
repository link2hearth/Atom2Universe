package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.spacefight.SfFont
import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class PaSfx { WALL, PADDLE, MELT, CRACK, METAL, STEAM, PLASMA, CATCH, BONUS, POWER, LOST, LAUNCH, CLEAR, FAIL, UI, BACK, HURT, THUNDER, CRACKLE }

enum class PaText {
    TITLE, WORLD_1, LEVEL, NUMBER, CLEARED, FAILED, SCORE, BEST, MENU, NEXT, RETRY, PAUSED, RESUME, QUIT,
    SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, OPTIONS, FPS, FPS_60, FPS_120, FPS_MAX,
    HELP_TITLE, HELP_SOLID, HELP_LIQUID, HELP_CLOUD, HELP_PLASMA, HELP_CATCH,
    PADDLE, PAD_CLASSIC, PAD_BAR, PAD_DOME, PAD_PYRAMID, PAD_BOWL, PAD_LIQUID, MULT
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

    val COLOR = intArrayOf(SfPal.FLAME, SfPal.CYAN, SfPal.LIME, SfPal.YELLOW, SfPal.PINK)
}

/** Une pièce solide du niveau. */
class PaPiece(val id: Int, val shape: PaShape, val type: Int, val tint: Int) {
    /** Coups de chaleur avant de fondre. */
    var hp = when (type) { PaCode.HARD -> 2; PaCode.METAL -> 3; else -> 1 }
    var alive = true
    /** Délai avant qu'une matière (plasma, lave, acide) puisse l'entamer de nouveau. */
    var heatWait = 0f
    var flash = 0f
    val breakable: Boolean get() = type != PaCode.METAL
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
class PaWorld(val level: PaLevel, private val font: SfFont, private val out: PaOut, seed: Int, paddle: PaPad = PaPad.CLASSIC) {
    enum class Status { PLAYING, CLEARED, FAILED }

    val pieces = ArrayList<PaPiece>()
    val balls = ArrayList<PaBall>()
    val capsules = ArrayList<PaCapsule>()
    val matter = PaMatter(Pa.FW, Pa.FH)
    private val backdrop = PaArt.backdrop(level.world)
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
    private val label by lazy { out.text(PaText.LEVEL, level.world, level.number) }
    private var outX = 0f; private var outY = 0f

    /** Les effets : de l'image seulement, rien qui compte dans la partie. */
    val fx = PaFx()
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
        for ((row, line) in level.rows.withIndex()) for ((col, c) in line.withIndex()) {
            val type = PaCode.type(c)
            if (type < 0) continue
            val box = PaShape.box(col * Pa.BW.toFloat(), Pa.TOP + row * Pa.BH.toFloat(), Pa.BW.toFloat(), Pa.BH.toFloat())
            when (type) {
                PaCode.F_WATER -> matter.fill(box, PaMatter.LIQUID, PaCode.tint(c))
                PaCode.F_GAS -> matter.fill(box, PaMatter.CLOUD, PaCode.tint(c))
                PaCode.F_LAVA -> matter.fill(box, PaMatter.LAVA, PaCode.tint(c))
                PaCode.F_ACID -> matter.fill(box, PaMatter.ACID, PaCode.tint(c))
                PaCode.F_POWDER -> matter.fill(box, PaMatter.POWDER, PaCode.tint(c))
                else -> add(box, type, PaCode.tint(c))
            }
        }
        System.arraycopy(backdrop, 0, base, 0, base.size)
        for (p in pieces) PaArt.paint(base, Pa.FW, Pa.FH, p)
        syncPaddle()
        newBall()
    }

    /** Ajoute une pièce de forme quelconque (les mondes suivants ne seront pas en grille). */
    fun add(shape: PaShape, type: Int, tint: Int): PaPiece {
        val p = PaPiece(pieces.size, shape, type, tint)
        pieces.add(p)
        matter.solid(shape, p.id, isCold = type == PaCode.B_ICE, isProof = type == PaCode.METAL)
        if (p.breakable) left++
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
            if (c.y > Pa.PAD_Y - 2f && c.y < Pa.PAD_Y + 12f && abs(c.x - padX) < padHalf + 7f) { capsules.removeAt(k); bonus(c.type); continue }
            if (c.y > Pa.FH + 10f) { capsules.removeAt(k); continue }
            k++
        }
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
                if (fx.rnd() < .5f) fx.spark(cx + (fx.rnd() - .5f) * 16f, cy + (fx.rnd() - .5f) * 10f, SfPal.WHITE, 1, 70f)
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
        fx.bolt(boltXs, boltYs, n)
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
            else -> fx.spark(b.x, b.y, SfPal.YELLOW, 1, 50f)
        }
    }

    private fun loseBall() {
        lives--
        shake = 5f
        capsules.clear()
        wideT = 0f; shrinkT = 0f
        if (lives <= 0) { status = Status.FAILED; ended = 0f; out.sfx(PaSfx.FAIL) }
        else { out.sfx(PaSfx.LOST); newBall() }
    }

    private fun bonus(type: Int) {
        out.sfx(PaSfx.BONUS)
        score += 50
        when (type) {
            PaCode.WIDE -> wideT = WIDE_TIME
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
            else -> { if (!p.breakable || p.heatWait > 0f) return; p.heatWait = if (source == LAVA) LAVA_HEAT_WAIT else ACID_HEAT_WAIT }
        }
        val reaction = source == PLASMA || source == LAVA || source == ACID
        p.hp--
        p.flash = .09f
        idleT = 0f
        if (p.hp > 0) { score += 10; if (!reaction) out.sfx(PaSfx.CRACK); repaint(p); return }
        // Elle fond : sa matière se libère et se met à couler.
        p.alive = false
        val into = if (source == COLD) PaMatter.ICE else when (p.type) { PaCode.B_LAVA -> PaMatter.LAVA; PaCode.B_ACID -> PaMatter.ACID; PaCode.B_POWDER -> PaMatter.POWDER; else -> PaMatter.LIQUID }
        matter.melt(p.shape, p.id, into, if (source == COLD) PaCode.ICE else p.tint)
        repaint(p)
        out.sfx(PaSfx.MELT)
        val cx = (p.shape.minX + p.shape.maxX) / 2f; val cy = (p.shape.minY + p.shape.maxY) / 2f
        if (p.type == PaCode.MULTI || p.type == PaCode.WIDE) capsules.add(PaCapsule(cx, cy, p.type))
        fx.spark(cx, cy, PaArt.RAMP[p.tint][3], 5, 80f)
        when {
            source == COLD -> repeat(6) { fx.fleck(cx, cy, PaFx.FROST) }
            source == ACID -> fx.flame(cx, cy, 4, 8f, PaFx.ACID)
            reaction -> { fx.flame(cx, cy, 4, 8f); fx.smoke(cx, cy, 1, 6f) }
            p.type == PaCode.B_LAVA -> { fx.flame(cx, cy, 6, 8f); fx.smoke(cx, cy - 4f, 2, 6f) }
            p.type == PaCode.B_POWDER -> fx.smoke(cx, cy, 3, 8f)
        }
        if (reaction) {
            chain++; chainT = CHAIN_TIME; bestChain = max(bestChain, chain)
            boil = min(MULT_MAX - .01f, boil + 1f); boilCalm = 0f
            val mult = boilLevel
            bestBoil = max(bestBoil, mult)
            score += 25 * mult
            if (mult >= 2) popup(cx, cy, mult)
        } else score += 10
        if (p.breakable) left--
        if (left <= 0) {
            status = Status.CLEARED; ended = 0f
            score += lives * 500
            balls.clear(); capsules.clear()
            out.sfx(PaSfx.CLEAR)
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
        for (y in y0..y1) System.arraycopy(backdrop, y * Pa.FW + x0, base, y * Pa.FW + x0, x1 - x0 + 1)
        for (q in pieces) {
            if (!q.alive) continue
            val s = q.shape
            if (s.maxX < x0 || s.minX > x1 + 1 || s.maxY < y0 || s.minY > y1 + 1) continue
            PaArt.paint(base, Pa.FW, Pa.FH, q)
        }
    }

    private fun spark(x: Float, y: Float, color: Int, count: Int) = fx.spark(x, y, color, count)

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    /** Coin haut gauche du terrain dans un écran de [w] × [h]. */
    fun originX(w: Int) = (w - Pa.FW) / 2
    fun originY(h: Int) = Pa.HUD + max(0, (h - Pa.HUD - Pa.FH) / 5)

    fun draw(s: SfScreen) {
        s.clear(SfPal.BLACK)
        if (s.w < Pa.FW) return
        val ox = originX(s.w); val oy = originY(s.h)
        val frame = stepNo / 8
        // Le fond et les pièces, peints d'avance.
        for (y in 0 until Pa.FH) {
            val sy = oy + y
            if (sy < 0 || sy >= s.h) continue
            System.arraycopy(base, y * Pa.FW, s.buf, sy * s.w + ox, Pa.FW)
        }
        for (p in pieces) if (p.alive && p.flash > 0f) flash(s, ox, oy, p)
        drawFurnace(s, ox, oy, frame)
        drawMatter(s, ox, oy, frame)
        for (c in capsules) drawCapsule(s, ox + c.x.roundToInt(), oy + c.y.roundToInt(), c.type, frame)
        for (i in 0..2) { vialFill[i] = vial[i] / VIAL_MAX.toFloat(); vialColor[i] = vialEssence(i).let { if (it < 0) SfPal.SLATE else PaEssence.COLOR[it] } }
        pad.draw(s, ox, oy, vialFill, vialColor, energyFull, wideT > 0f, frame)
        for (b in balls) drawBall(s, ox, oy, b, frame)
        fx.draw(s, ox, oy)
        for (k in 0 until POPUPS) {
            if (popLife[k] <= 0f) continue
            val v = popValue[k]
            val text = multLabels[v] ?: out.text(PaText.MULT, v).also { multLabels[v] = it }
            val rise = ((POPUP_TIME - popLife[k]) * 26f).toInt()
            s.text(font, text, ox + popX[k].toInt(), oy + popY[k].toInt() - 4 - rise, if (v >= 10) SfPal.PINK else if (v >= 5) SfPal.ORANGE else SfPal.YELLOW, 1, if (v >= 5) 2 else 1, SfPal.BLACK)
        }
        // Hors du terrain : le noir, et un liseré le long des murs.
        if (ox > 0) { s.rect(0, Pa.HUD, ox, s.h - Pa.HUD, SfPal.BLACK); s.rect(ox + Pa.FW, Pa.HUD, s.w - ox - Pa.FW, s.h - Pa.HUD, SfPal.BLACK); s.rect(ox - 2, oy, 2, Pa.FH, SfPal.SLATE); s.rect(ox + Pa.FW, oy, 2, Pa.FH, SfPal.SLATE) }
        if (oy + Pa.FH < s.h) s.rect(0, oy + Pa.FH, s.w, s.h - oy - Pa.FH, SfPal.BLACK)
        drawHud(s, ox)
    }

    private fun flash(s: SfScreen, ox: Int, oy: Int, p: PaPiece) {
        val sh = p.shape; val mine = (p.id + 1).toShort()
        val x0 = max(0, floor(sh.minX).toInt()); val x1 = min(Pa.FW - 1, ceil(sh.maxX).toInt())
        val y0 = max(0, floor(sh.minY).toInt()); val y1 = min(Pa.FH - 1, ceil(sh.maxY).toInt())
        for (y in y0..y1) for (x in x0..x1) if (matter.owner[y * Pa.FW + x] == mine) s.px(ox + x, oy + y, SfPal.WHITE)
    }

    /** La fournaise : une ligne de braises tout en bas du terrain, là où finit ce qui tombe. */
    private fun drawFurnace(s: SfScreen, ox: Int, oy: Int, frame: Int) {
        for (r in 0..3) {
            val sy = oy + Pa.FH - 1 - r
            if (sy < 0 || sy >= s.h) continue
            val o = sy * s.w + ox
            for (x in 0 until Pa.FW) {
                val glow = (x * 13 + (frame + r * 3) * 7 + (x / 5) * 11) and 15
                s.buf[o + x] = when (r) {
                    0 -> if (glow < 3) SfPal.YELLOW else if (glow < 9) SfPal.ORANGE else SfPal.FLAME
                    1 -> if (glow < 2) SfPal.ORANGE else if (glow < 8) SfPal.FLAME else SfPal.RED
                    2 -> if (glow < 5) SfPal.RED else SfPal.MAROON
                    else -> if (glow < 3) SfPal.MAROON else continue
                }
            }
        }
    }

    private fun drawMatter(s: SfScreen, ox: Int, oy: Int, frame: Int) {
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
                    PaMatter.ICE -> if ((x * 5 + y * 3) and 7 == 0) SfPal.WHITE else ramp[2]
                    PaMatter.STONE -> if ((x * 3 + y * 7) and 3 == 0) ramp[2] else ramp[1]
                    PaMatter.POWDER -> if ((x * 5 + y * 11) and 3 == 0) ramp[3] else ramp[2]
                    PaMatter.LIQUID -> if (y == 0 || kind[row + x - Pa.FW] != PaMatter.LIQUID) ramp[3] else ramp[2]
                    // La lave luit : une croûte claire en surface, des braises qui passent dessous.
                    PaMatter.LAVA -> if (y == 0 || kind[row + x - Pa.FW] != PaMatter.LAVA) ramp[3] else if (shimmer < 2) ramp[1] else ramp[2]
                    PaMatter.ACID -> if (y == 0 || kind[row + x - Pa.FW] != PaMatter.ACID || shimmer == 0) ramp[3] else ramp[1]
                    PaMatter.CLOUD -> if (y < skyRows && (skyFlash > 0f || (charging && (x * 31 + y * 17 + stepNo * 7) % 67 == 0))) SfPal.WHITE else if (life[row + x] > 0) { if (shimmer == 0) SfPal.PALE else SfPal.WHITE } else if (shimmer < 3) ramp[3] else ramp[2]
                    else -> PaArt.PLASMA[min(6, (life[row + x] + ((x + y + frame) and 3) * 4) / 8)]
                }
            }
        }
    }

    private fun drawCapsule(s: SfScreen, cx: Int, cy: Int, type: Int, frame: Int) {
        val body = if (type == PaCode.MULTI) SfPal.SKY else SfPal.LIME
        val dark = if (type == PaCode.MULTI) SfPal.BLUE else SfPal.GREEN
        s.rect(cx - 6, cy - 4, 12, 8, SfPal.BLACK); s.rect(cx - 7, cy - 3, 14, 6, SfPal.BLACK)
        s.rect(cx - 6, cy - 3, 12, 6, body); s.rect(cx - 6, cy + 1, 12, 2, dark)
        s.rect(cx - 5, cy - 3, 10, 1, if (frame and 1 == 0) SfPal.WHITE else SfPal.CREAM)
        if (type == PaCode.MULTI) { s.rect(cx - 1, cy - 2, 2, 2, SfPal.WHITE); s.rect(cx - 4, cy, 2, 2, SfPal.WHITE); s.rect(cx + 2, cy, 2, 2, SfPal.WHITE) }
        else { s.rect(cx - 4, cy - 1, 8, 2, SfPal.WHITE); s.px(cx - 5, cy - 1, SfPal.WHITE); s.px(cx + 4, cy, SfPal.WHITE) }
    }

    private fun drawBall(s: SfScreen, ox: Int, oy: Int, b: PaBall, frame: Int) {
        val hot = b.charged > 0f
        val a = if (hot) BALL_A[b.power] else SfPal.PALE
        val c2 = if (hot) BALL_B[b.power] else SfPal.GREY
        if (!b.stuck) for (k in b.trailN - 1 downTo 1) s.disc(ox + b.trailX[k], oy + b.trailY[k], if (k < 3) 1.6f else 1f, if (k < 3) (if (hot) a else SfPal.GREY) else if (hot) c2 else SfPal.STEEL)
        val x = ox + b.x; val y = oy + b.y
        s.disc(x, y, Pa.R + 1f, SfPal.BLACK)
        s.disc(x, y, Pa.R, if (hot && frame and 1 == 0) c2 else a)
        s.disc(x - 1f, y - 1f, 1.2f, SfPal.WHITE)
    }

    private fun drawHud(s: SfScreen, ox: Int) {
        s.rect(0, 0, s.w, Pa.HUD, SfPal.BLACK)
        s.rect(0, Pa.HUD - 1, s.w, 1, SfPal.SLATE)
        for (i in 0 until 3) { s.disc(ox + 12f + i * 11f, 11f, 3.4f, if (i < lives) SfPal.PALE else SfPal.SLATE); if (i < lives) s.disc(ox + 11f + i * 11f, 10f, 1.2f, SfPal.WHITE) }
        // Les trois fioles : un goulot, un ventre qui se remplit de la couleur de son essence.
        val full = energyFull && (stepNo / 12) and 1 == 0
        for (i in 0..2) {
            val x = ox + 50 + i * 14
            val glass = if (full) SfPal.WHITE else SfPal.GREY
            s.rect(x + 3, 3, 4, 1, glass); s.rect(x + 3, 4, 1, 3, glass); s.rect(x + 6, 4, 1, 3, glass)
            s.frame(x, 7, 10, 12, glass)
            val level = (10 * vial[i] / VIAL_MAX).coerceIn(0, 10)
            if (level > 0) {
                val color = PaEssence.COLOR[vialEssence(i).coerceAtLeast(0)]
                s.rect(x + 1, 18 - level, 8, level, color)
                s.rect(x + 1, 18 - level, 8, 1, SfPal.WHITE)
            }
        }
        s.text(font, label, ox + Pa.FW / 2, 8, SfPal.YELLOW, 1)
        // L'ébullition, tant qu'elle multiplie quelque chose.
        val k = boilLevel
        if (k >= 2) {
            val text = multLabels[k] ?: out.text(PaText.MULT, k).also { multLabels[k] = it }
            s.text(font, text, ox + Pa.FW - 72, 5, if (k >= 7) SfPal.PINK else if (k >= 4) SfPal.ORANGE else SfPal.YELLOW, 2, 2, SfPal.MAROON)
        }
        s.number(font, min(score, 999999), 6, ox + Pa.FW - 30 - 36, 8, SfPal.WHITE)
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
        private val BALL_A = intArrayOf(SfPal.YELLOW, SfPal.PINK, SfPal.ORANGE, SfPal.CYAN, SfPal.LIME, SfPal.YELLOW)
        private val BALL_B = intArrayOf(SfPal.ORANGE, SfPal.WHITE, SfPal.RED, SfPal.WHITE, SfPal.GREEN, SfPal.CREAM)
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
        /** La palette d'effets de chaque pouvoir de balle. */
        private val FX_OF = intArrayOf(PaFx.FIRE, PaFx.PLASMA, PaFx.FIRE, PaFx.FROST, PaFx.ACID, PaFx.FIRE)
    }
}
