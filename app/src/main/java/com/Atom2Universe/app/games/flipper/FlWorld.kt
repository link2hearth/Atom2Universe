package com.Atom2Universe.app.games.flipper

import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class FlBall(var x: Float, var y: Float) {
    var vx = 0f
    var vy = 0f
    /** La bille tourne sur elle-même (radians par seconde, sens des aiguilles d'une montre) : c'est ce qui la fait rouler. */
    var spin = 0f
    var roll = 0f
    // Où elle était au pas d'avant : l'image glisse de l'un à l'autre, sans à-coup.
    var px = x
    var py = y
    var proll = 0f
    var still = 0f
    /** Ses dernières places, une par pas de jeu, pour la traînée : la plus récente en [trailAt]. */
    val trailX = FloatArray(TRAIL); val trailY = FloatArray(TRAIL)
    var trailAt = 0; var trailN = 0

    fun mark() {
        trailAt = (trailAt + 1) % TRAIL; trailX[trailAt] = x; trailY[trailAt] = y
        if (trailN < TRAIL) trailN++
    }

    companion object { const val TRAIL = 6 }
}

class FlSpark(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Int)

/** Un ennemi. Il tient sa place dans la vague (à [ox], [oy] de son coin) et descend avec elle. */
class FlFoe(val kind: Int, val col: Int, val row: Int, val ox: Float, val oy: Float) {
    var x = 0f
    var y = 0f
    var maxHp = HP[kind]
    var hp = maxHp
    var hitT = 0f
    /** La bille de feu ne le brûle qu'une fois par passage. */
    var burnT = 0f
    /** Une bulle qui encaisse le prochain coup à sa place. */
    var shield = false
    /** Pour un porteur : le bonus qu'il lâche. */
    var bonus = 0
    /** Pour ceux qui agissent : le temps avant la prochaine fois, puis le temps de charge, et le sort chargé. */
    var wait = 0f
    var charge = 0f
    var spell = 0
    /** Il vient de soigner, de protéger, ou d'être soigné : un anneau le montre. */
    var pulse = 0f
    /** Pour le soigneur : où était celui qu'il vient de soigner (un trait les relie un instant). */
    var tx = 0f
    var ty = 0f
    val r: Float get() = RADIUS[kind]

    companion object {
        const val SMALL = 0
        /** Le costaud : trois coups. */
        const val BIG = 1
        /** Le porteur : il lâche un bonus en mourant. */
        const val CARRIER = 2
        // Les lanceurs de sorts. Chacun charge son sort à vue ; touché pendant la charge, il le perd.
        /** Gèle un batteur. */
        const val FREEZER = 3
        /** Raccourcit un batteur. */
        const val SHRINKER = 4
        /** Écarte un batteur : le trou du milieu s'élargit. */
        const val WIDENER = 5
        /** Ouvre une trappe dans une pente. */
        const val DIGGER = 6
        /** Rend un coup au plus blessé. Il charge à vue, comme un sort : touché pendant la charge, il rate. Un seul coup l'abat. */
        const val HEALER = 7
        /** Donne des bulles protectrices à ses voisins. */
        const val GUARD = 8
        /** Le boss, blindé tant que ses deux orbes vivent. */
        const val BOSS = 9
        const val ORB = 10

        val HP = intArrayOf(1, 3, 1, 2, 2, 2, 2, 1, 2, 8, 3)
        val PTS = intArrayOf(10, 30, 15, 25, 25, 25, 25, 25, 25, 500, 40)
        val RADIUS = floatArrayOf(11f, 14f, 11f, 11f, 11f, 11f, 11f, 11f, 11f, 26f, 10f)
        const val CHARGE = 1.5f
    }
}

/** Un sort en route. La bille le détruit en le touchant. */
class FlBolt(var x: Float, var y: Float, val vx: Float, val vy: Float, val spell: Int)

/** Un bonus qui tombe : il se rattrape avec un batteur. */
class FlDrop(var x: Float, var y: Float, val bonus: Int)

/**
 * Une partie : deux batteurs, une bille, et des vagues d'ennemis qui descendent.
 *
 * La bille est le projectile. On perd une vie quand la dernière bille tombe, ou quand un ennemi
 * atteint la ligne du bas (la vague recule alors d'un cran). Certains ennemis jettent des sorts
 * sur les batteurs et la salle, d'autres soutiennent la vague ; toutes les cinq vagues, un boss.
 *
 * Batteurs et bille sont de la vraie mécanique : le batteur est une barre qui tourne ; la bille
 * rebondit sur la vitesse de l'endroit touché, accroche le caoutchouc, roule et prend de l'effet.
 * Rien n'impose sa direction.
 */
class FlWorld(
    val th: Int, private val out: FlOut, seed: Int, val demo: Boolean = false,
    lives: Int = Fl.LIVES,
    /** Faux : une salle vide, sans ennemis, pour les mesures de mécanique. */
    private val waves: Boolean = true,
    /** La première vague de la partie (pour les essais). */
    firstWave: Int = 1,
    /**
     * Contre la montre dans ce monde (-1 : la partie sans fin, d'un monde à l'autre). Les vagues s'enchaînent sans quitter
     * la salle jusqu'à la fin du temps ; il n'y a pas de vies : ce qui en coûterait une coûte du temps, ce qui en
     * donnerait une en rend.
     */
    val trial: Int = -1
) {
    /** La salle du monde en cours : elle change toutes les cinq vagues (voir [FlTable.world]), jamais contre la montre. */
    var table = FlTable(th, waves, worldAt(firstWave)); private set
    val balls = ArrayList<FlBall>()
    private val rnd = Random(seed)

    // ── Batteurs ──
    val pressed = BooleanArray(2)
    val angle = floatArrayOf(Fl.FLIP_REST, PI.toFloat() - Fl.FLIP_REST)
    val prevAngle = floatArrayOf(angle[0], angle[1])
    /** Temps restant de chaque sort, par côté : batteur gelé, raccourci, écarté ; trappe ouverte dans la pente. */
    val frozen = FloatArray(2)
    val shrunk = FloatArray(2)
    val spread = FloatArray(2)
    val hole = FloatArray(2)
    /** Longueur de chaque batteur, et son recul le long de sa pente : ils glissent vers ce que veulent les sorts. */
    val len = floatArrayOf(Fl.FLIP_L, Fl.FLIP_L)
    val off = FloatArray(2)
    private val omega = FloatArray(2)
    private val ca = FloatArray(2)
    private val sa = FloatArray(2)

    fun pivX(i: Int): Float = table.pivotX[i] - (if (i == 0) COS_REST else -COS_REST) * off[i]
    fun pivY(i: Int): Float = table.pivotY - SIN_REST * off[i]

    // ── Ennemis ──
    val foes = ArrayList<FlFoe>()
    val bolts = ArrayList<FlBolt>()
    val drops = ArrayList<FlDrop>()
    var wave = firstWave - 1; private set
    /** La vague se matérialise : tant que ce temps court, elle ne bouge pas et la bille la traverse. */
    var bornT = 0f; private set
    /** Les orbes encore en vie : tant qu'il en reste, le boss est blindé. */
    var orbs = 0; private set
    /** Où la vague apparaît : plus bas dans une salle haute, pour que la bille n'ait pas plus de chemin à faire. */
    private val formTop: Float get() = table.foeTop + (th - Fl.MIN_TH) * .7f
    private var formY = formTop
    /** On vient d'entrer dans un monde : son nom s'affiche le temps qui reste. */
    var worldT = if (waves) 2.4f else 0f; private set
    private var formVy = 0f
    private var sway = 0f
    private var swayV = 0f
    private var swayA = 8f
    private var swayW = .9f
    private var descent = 0f
    private var retreat = 0f
    private var nextT = .8f

    // ── Bonus ──
    /** Bille de feu : elle traverse les ennemis au lieu de rebondir. */
    var fireT = 0f; private set
    /** Une barrière ferme le trou du milieu et renvoie la bille. */
    var wallT = 0f; private set
    val wallY: Float get() = table.pivotY + 46f

    // ── Partie ──
    var score = 0; private set
    var best = 0
    var lives = lives; private set
    var over = false; private set
    var time = 0f; private set
    /** Contre la montre : le temps qui reste. */
    var left = if (trial >= 0) TRIAL_TIME else 0f; private set
    private var serveT = 1.2f

    // ── Ce que l'image montre ──
    val flipT = FloatArray(2)
    var shake = 0f; private set
    var bannerT = 0f; private set
    /** Une vie vient d'être perdue (rouge) ou gagnée (vert). */
    var hurtT = 0f; private set
    var gainT = 0f; private set
    var wallHitT = 0f; private set
    val sparks = ArrayList<FlSpark>()

    /**
     * Les grands effets dessinés en code (games/pixel/PxVfx) : ils vivent ici, avec la partie, et ont leur propre hasard
     * (celui de [rnd] sert aussi au jeu : rien n'y est tiré pour eux). Les règles ne connaissent pas les couleurs : elles
     * posent des événements ([fxKind], voir les FX_), que le dessin traduit en effets.
     */
    val vfx = PxVfx(48)
    val fxKind = IntArray(FX_MAX); val fxX = FloatArray(FX_MAX); val fxY = FloatArray(FX_MAX)
    val fxN = IntArray(FX_MAX); val fxS = FloatArray(FX_MAX)
    val fxX2 = FloatArray(FX_MAX); val fxY2 = FloatArray(FX_MAX)
    var fxCount = 0

    /**
     * Un événement d'effet en ([x], [y]) ; [n] : une couleur d'étincelle, un sort, un bonus, une sorte d'ennemi ou des
     * points ; [size] : un rayon ; ([x2], [y2]) : où il va, pour ce qui file d'un point à un autre.
     */
    private fun effect(kind: Int, x: Float, y: Float, n: Int = 0, size: Float = 0f, x2: Float = x, y2: Float = y) {
        if (fxCount == FX_MAX) return
        fxKind[fxCount] = kind; fxX[fxCount] = x; fxY[fxCount] = y; fxN[fxCount] = n; fxS[fxCount] = size
        fxX2[fxCount] = x2; fxY2[fxCount] = y2; fxCount++
    }

    /**
     * Un arrêt sur image demandé par la partie (un ennemi abattu) : l'hôte cesse de faire avancer le jeu le temps
     * indiqué, puis le remet à zéro. Jamais quand une bille approche des batteurs : rien ne doit retarder un coup.
     */
    var hitstop = 0f

    /** Après la salve des stèles, le temps avant qu'elles se relèvent. */
    private var tombBack = 0f
    private var tickCool = 0f

    // ── Mesures ──
    /** Billes qu'il a fallu décoincer : zéro dans une salle saine. */
    var nudges = 0; private set
    var kills = 0; private set
    /** Billes tombées, vies perdues par la bille, vies perdues par un ennemi arrivé en bas. */
    var lost = 0; private set
    var drains = 0; private set
    var breaches = 0; private set
    var caught = 0; private set
    var curses = 0; private set
    /** Lanternes qui ont foudroyé, salves des stèles. */
    var zaps = 0; private set
    var salvos = 0; private set
    /** Abscisse de la dernière bille perdue. */
    var lostX = -1f; private set

    init { for (i in 0..1) { ca[i] = cos(angle[i]); sa[i] = sin(angle[i]) } }

    // ═══ Commandes ════════════════════════════════════════════════════════════════════════════

    fun press(side: Int) {
        if (pressed[side]) return
        pressed[side] = true
        if (frozen[side] <= 0f) out.sfx(FlSfx.FLIP)
    }

    fun release(side: Int) { pressed[side] = false }

    fun releaseAll() { pressed[0] = false; pressed[1] = false }

    // ═══ Boucle ═══════════════════════════════════════════════════════════════════════════════

    /**
     * L'intensité de la musique, de 0 (calme) à 3 (déluge) : 0 tant qu'aucune bille ne roule ; sinon 1, un cran de plus
     * quand la vague a fait la moitié du chemin vers les batteurs et un autre aux quatre cinquièmes, un face au boss, à
     * plusieurs billes ou avec la bille de feu, et un dans les 30 dernières secondes du contre-la-montre.
     */
    var musicLevel = 0; private set

    private fun stepMusicLevel() {
        if (balls.isEmpty()) { musicLevel = 0; return }
        var deepest = 0f; var boss = false
        for (f in foes) { if (f.y > deepest) deepest = f.y; if (f.kind == FlFoe.BOSS) boss = true }
        val top = formTop
        var level = 1
        if (foes.isNotEmpty()) {
            val way = (deepest - top) / (table.line - top)
            if (way > MUSIC_NEAR) level++
            if (way > MUSIC_CLOSE) level++
        }
        if (boss || balls.size > 1 || fireT > 0f) level++
        if (trial >= 0 && left < MUSIC_LAST) level++
        musicLevel = min(3, level)
    }

    fun step(dt: Float) {
        time += dt
        for (i in 0..1) {
            if (flipT[i] > 0f) flipT[i] -= dt
            prevAngle[i] = angle[i]
            if (frozen[i] > 0f) frozen[i] -= dt
            if (shrunk[i] > 0f) shrunk[i] -= dt
            if (spread[i] > 0f) spread[i] -= dt
            if (hole[i] > 0f) hole[i] -= dt
            table.holes[i].open = hole[i] > 0f
        }
        if (tickCool > 0f) tickCool -= dt
        if (bannerT > 0f) bannerT -= dt
        if (hurtT > 0f) hurtT -= dt
        if (gainT > 0f) gainT -= dt
        if (wallHitT > 0f) wallHitT -= dt
        if (fireT > 0f) fireT -= dt
        if (wallT > 0f) wallT -= dt
        shake = max(0f, shake - dt * 14f)
        elements(dt)
        effects(dt)
        vfx.update(dt)
        for (i in balls.indices) { val b = balls[i]; b.px = b.x; b.py = b.y; b.proll = b.roll }
        stepMusicLevel()
        if (over) return
        if (trial >= 0) { left -= dt; if (left <= 0f) { left = 0f; end(); return } }

        if (waves) formation(dt)
        flyBolts(dt)
        fallDrops(dt)
        if (balls.isEmpty()) {
            serveT -= dt
            if (serveT <= 0f) serve()
        }
        val h = dt / Fl.SUB
        repeat(Fl.SUB) {
            moveFlippers(h)
            moveFacets(h)
            for (i in balls.indices) integrate(balls[i], h)
            if (balls.size > 1) collideBalls()
        }
        bury()
        for (k in balls.indices) balls[k].mark()
        var i = balls.size - 1
        while (i >= 0) {
            val b = balls[i]
            if (b.y > th + 16f) {
                balls.removeAt(i)
                lost++; lostX = b.x
                effect(FX_LOST, b.x, th - 3f)
                // Tant qu'il reste une bille en jeu, en perdre une ne coûte rien.
                if (balls.isEmpty()) { drains++; serveT = .9f; loseLife() } else out.sfx(FlSfx.WALL)
            } else {
                // Une bille de feu laisse une traînée.
                if (fireT > 0f && rnd.nextInt(3) == 0 && sparks.size < 140) sparks.add(FlSpark(b.x, b.y, (rnd.nextFloat() - .5f) * 30f, -20f, .25f, 2))
                // Une bille qui ne bouge plus, sans batteur levé pour la tenir, est coincée : on la secoue.
                if (b.vx * b.vx + b.vy * b.vy < 100f && !pressed[0] && !pressed[1]) {
                    b.still += dt
                    if (b.still > 3f) { b.still = 0f; nudges++; b.vx += (rnd.nextFloat() - .5f) * 260f; b.vy -= 180f }
                } else b.still = 0f
            }
            i--
        }
    }

    /** Une nouvelle bille arrive par une pente et roule jusqu'au batteur, du côté où la trappe est fermée. */
    private fun serve() {
        val side = if (hole[0] > 0f && hole[1] <= 0f) 1 else if (hole[1] > 0f && hole[0] <= 0f) 0 else rnd.nextInt(2)
        // Les deux trappes ouvertes : elle arrive juste après la trappe.
        val along = if (hole[side] > 0f) FlTable.LEFT + FlTable.HOLE_X1 + 12f else 30f
        val x = if (side == 0) along else Fl.W - along
        val b = FlBall(x, table.slopeTop + (along - FlTable.LEFT) * SIN_REST / COS_REST - 42f)
        balls.add(b)
        burst(b.x, b.y, 6, 1)
        out.sfx(FlSfx.LAUNCH)
    }

    private fun add(points: Int) { score += points; if (score > best) best = score }

    private fun loseLife() {
        hurtT = .8f; shake = 6f
        out.sfx(FlSfx.DRAIN)
        if (trial >= 0) { left = max(0f, left - TRIAL_COST); if (left <= 0f) end(); return }
        lives--
        if (lives <= 0) end()
    }

    /** Une vie de plus ; contre la montre, du temps. */
    private fun gainLife(): Boolean {
        if (trial >= 0) left += TRIAL_GAIN else if (lives < Fl.MAX_LIVES) lives++ else return false
        gainT = 1f
        return true
    }

    private fun end() {
        over = true
        balls.clear(); bolts.clear(); drops.clear()
        out.sfx(FlSfx.OVER)
    }

    /** Le monde de la vague [wave] dans cette partie. */
    private fun worldAt(wave: Int): Int = if (trial >= 0) trial else worldOf(wave)

    private fun moveFlippers(h: Float) {
        for (i in 0..1) {
            // Les sorts : le batteur glisse vers sa longueur et sa place du moment.
            val wantLen = if (shrunk[i] > 0f) Fl.FLIP_SHORT else Fl.FLIP_L
            if (len[i] != wantLen) len[i] += (wantLen - len[i]).coerceIn(-90f * h, 90f * h)
            val wantOff = if (spread[i] > 0f) Fl.SPREAD else 0f
            if (off[i] != wantOff) off[i] += (wantOff - off[i]).coerceIn(-70f * h, 70f * h)
            // Gelé, le batteur reste où il est : c'est un mur.
            if (frozen[i] > 0f) { omega[i] = 0f; continue }
            val rest = if (i == 0) Fl.FLIP_REST else PI.toFloat() - Fl.FLIP_REST
            val up = if (i == 0) -Fl.FLIP_UP else PI.toFloat() + Fl.FLIP_UP
            val rising = pressed[i]
            val target = if (rising) up else rest
            val diff = target - angle[i]
            if (diff == 0f) { omega[i] = 0f; continue }
            val way = if (diff > 0f) 1f else -1f
            if (omega[i] * way < 0f) omega[i] = 0f
            omega[i] += way * (if (rising) Fl.FLIP_ACC_UP else Fl.FLIP_ACC_DOWN) * h
            val top = if (rising) Fl.FLIP_W_UP else Fl.FLIP_W_DOWN
            if (omega[i] * way > top) omega[i] = way * top
            val move = omega[i] * h
            // Arrivé en butée, le batteur s'arrête net : ce qu'il portait continue sur sa lancée.
            if (abs(move) >= abs(diff)) { angle[i] = target; omega[i] = 0f } else angle[i] += move
            ca[i] = cos(angle[i]); sa[i] = sin(angle[i])
        }
    }

    /** Un sort touche le côté [side] : [FREEZE], [SHRINK], [WIDEN] sur le batteur, [DIG] sur la pente. */
    fun curse(spell: Int, side: Int) {
        when (spell) {
            FREEZE -> { frozen[side] = Fl.FREEZE; omega[side] = 0f }
            SHRINK -> shrunk[side] = Fl.CURSE
            WIDEN -> spread[side] = Fl.CURSE
            else -> hole[side] = Fl.CURSE
        }
        curses++
        shake = max(shake, 3f)
        if (spell == DIG) { val hs = table.holes[side]; burst((hs.x0 + hs.x1) / 2f, (hs.y0 + hs.y1) / 2f, 12, 6) }
        else for (k in 0..3) { val along = len[side] * (.15f + k * .25f); burst(pivX(side) + ca[side] * along, pivY(side) + sa[side] * along, 3, SPELL_SPARK[spell]) }
        if (spell == DIG) { val hs = table.holes[side]; effect(FX_CURSE, (hs.x0 + hs.x1) / 2f, (hs.y0 + hs.y1) / 2f, spell) }
        else effect(FX_CURSE, pivX(side) + ca[side] * len[side] * .5f, pivY(side) + sa[side] * len[side] * .5f, spell)
        out.sfx(FlSfx.LOCK)
    }

    /** Distance d'un point à la surface d'un batteur. */
    private fun flipDist(x: Float, y: Float, i: Int): Float {
        val px = pivX(i); val py = pivY(i)
        var t = ((x - px) * ca[i] + (y - py) * sa[i]) / len[i]
        if (t < 0f) t = 0f else if (t > 1f) t = 1f
        val dx = x - (px + ca[i] * len[i] * t); val dy = y - (py + sa[i] * len[i] * t)
        return sqrt(dx * dx + dy * dy) - (Fl.FLIP_RB + (Fl.FLIP_RT - Fl.FLIP_RB) * t)
    }

    // ═══ Les vagues ═══════════════════════════════════════════════════════════════════════════

    private fun formation(dt: Float) {
        if (foes.isEmpty()) {
            nextT -= dt
            if (nextT <= 0f) spawnWave()
            return
        }
        when {
            bornT > 0f -> { bornT -= dt; formVy = 0f }
            // Un ennemi a atteint la ligne : toute la vague remonte.
            retreat > 0f -> { val d = min(retreat, 200f * dt); retreat -= d; formY -= d; formVy = -200f }
            else -> { formY += descent * dt; formVy = descent }
        }
        sway = swayA * sin(time * swayW); swayV = swayA * swayW * cos(time * swayW)
        var breach = false
        var o = 0
        for (k in foes.indices) {
            val f = foes[k]
            f.x = FlTable.CENTER + f.ox + sway
            f.y = formY + f.oy
            if (f.hitT > 0f) f.hitT -= dt
            if (f.burnT > 0f) f.burnT -= dt
            if (f.pulse > 0f) f.pulse -= dt
            if (f.hp <= 0) continue
            if (f.kind == FlFoe.ORB) o++
            if (bornT <= 0f) when (f.kind) {
                FlFoe.FREEZER, FlFoe.SHRINKER, FlFoe.WIDENER, FlFoe.DIGGER, FlFoe.BOSS -> cast(f, dt)
                FlFoe.HEALER -> heal(f, dt)
                FlFoe.GUARD -> guard(f, dt)
            }
            if (f.y + f.r >= table.line && retreat <= 0f) breach = true
        }
        orbs = o
        if (breach) {
            breaches++
            retreat = Fl.RETREAT
            loseLife()
        }
    }

    private fun spawnWave() {
        wave++
        if (worldAt(wave) != table.world) enterWorld(worldAt(wave))
        val p = PATTERNS[if (wave <= PATTERNS.size) wave - 1 else PATTERNS.size - LOOP + (wave - PATTERNS.size - 1) % LOOP]
        // Le boss revient toutes les cinq vagues, plus solide à chaque fois.
        val level = (wave + 4) / 5
        var boss = false
        var low = 0f
        for (row in p.indices) for (col in 0 until Fl.COLS) {
            val c = p[row][col]
            val kind = KINDS.indexOf(c).let { if (it >= 0) it else if (c == 'F' || c == 'W') FlFoe.CARRIER else -1 }
            if (kind < 0) continue
            val ox = (col - (Fl.COLS - 1) / 2f) * Fl.COL_DX; val oy = row * Fl.ROW_DY
            val f = FlFoe(kind, col, row, ox, oy)
            f.wait = 5f + rnd.nextFloat() * 4f
            when (kind) {
                FlFoe.CARRIER -> f.bonus = if (c == 'F') FIRE else if (c == 'W') WALL else MULTI
                FlFoe.GUARD -> f.wait = 2.5f
                FlFoe.HEALER -> f.wait = 4f
                FlFoe.BOSS -> {
                    boss = true
                    f.maxHp = min(12, 4 + 2 * level); f.hp = f.maxHp; f.wait = 5f
                    for (s in -1..1 step 2) foes.add(FlFoe(FlFoe.ORB, col, row, ox + s * 40f, oy + 8f).also { it.maxHp = min(5, 1 + level); it.hp = it.maxHp })
                }
            }
            foes.add(f)
            low = max(low, oy + f.r)
        }
        formY = formTop; retreat = 0f
        // Le boss se promène d'un mur à l'autre ; une vague ordinaire se balance à peine.
        swayA = if (boss) 46f else 8f; swayW = if (boss) .7f else .9f
        bornT = 1f; bannerT = 1.8f
        // La vague a un temps donné pour atteindre la ligne, un peu plus long dans une salle haute.
        descent = (table.line - (formTop + low)) / (duration(wave) * (if (boss) 2f else 1f) * (1f + .4f * (th - Fl.MIN_TH) / Fl.MIN_TH))
        formation(0f)
        out.sfx(FlSfx.MISSION)
    }

    /** Le lanceur charge son sort à vue, puis le lâche. Touché pendant la charge, il le perd. */
    private fun cast(f: FlFoe, dt: Float) {
        if (f.charge > 0f) {
            f.charge -= dt
            if (f.charge <= 0f) fire(f)
            return
        }
        f.wait -= dt
        if (f.wait > 0f) return
        // Le boss choisit : gel ou batteur raccourci la première fois, tous les sorts ensuite.
        f.spell = if (f.kind == FlFoe.BOSS) rnd.nextInt(if (wave <= 5) 2 else 4) else f.kind - FlFoe.FREEZER
        if (f.spell == FREEZE && frozen[0] > 0f && frozen[1] > 0f) { f.wait = 1f; return }
        f.charge = FlFoe.CHARGE
        out.sfx(FlSfx.SPIN)
    }

    private fun fire(f: FlFoe) {
        // De préférence, le côté qui n'a pas déjà ce sort.
        val on = when (f.spell) { FREEZE -> frozen; SHRINK -> shrunk; WIDEN -> spread; else -> hole }
        val side = if (on[0] > 0f && on[1] <= 0f) 1 else if (on[1] > 0f && on[0] <= 0f) 0 else rnd.nextInt(2)
        val tx: Float; val ty: Float
        if (f.spell == DIG) { val hs = table.holes[side]; tx = (hs.x0 + hs.x1) / 2f; ty = (hs.y0 + hs.y1) / 2f - 4f }
        else {
            val dir = if (side == 0) 1f else -1f
            tx = pivX(side) + dir * COS_REST * len[side] * .5f; ty = pivY(side) + SIN_REST * len[side] * .5f - 8f
        }
        val dx = tx - f.x; val dy = ty - f.y
        val d = sqrt(dx * dx + dy * dy)
        bolts.add(FlBolt(f.x, f.y + f.r, dx / d * BOLT_V, dy / d * BOLT_V, f.spell))
        f.wait = (if (f.kind == FlFoe.BOSS) 6f else 8f) + rnd.nextFloat() * 4f
        out.sfx(FlSfx.HOLE)
    }

    /** Le soigneur charge à vue, comme un sort, puis rend un coup au plus blessé. Touché pendant la charge, il rate. */
    private fun heal(f: FlFoe, dt: Float) {
        if (f.charge > 0f) {
            f.charge -= dt
            if (f.charge > 0f) return
            val g = wounded() ?: return
            g.hp++; g.pulse = .5f
            f.pulse = .5f; f.tx = g.x; f.ty = g.y
            f.wait = 7f
            burst(g.x, g.y, 6, 4)
            effect(FX_HEAL, g.x, g.y + g.r, size = g.r)
            out.sfx(FlSfx.SAVE)
            return
        }
        f.wait -= dt
        if (f.wait > 0f) return
        if (wounded() == null) { f.wait = .6f; return }
        f.spell = HEAL
        f.charge = FlFoe.CHARGE
        out.sfx(FlSfx.SPIN)
    }

    /** Le plus blessé de la vague (le boss et ses orbes ne se soignent pas). */
    private fun wounded(): FlFoe? {
        var worst: FlFoe? = null
        for (k in foes.indices) {
            val g = foes[k]
            if (g.kind == FlFoe.BOSS || g.kind == FlFoe.ORB || g.hp < 1 || g.hp >= g.maxHp) continue
            if (worst == null || g.maxHp - g.hp > worst.maxHp - worst.hp) worst = g
        }
        return worst
    }

    /** Le protecteur donne une bulle à ses deux plus proches voisins qui n'en ont pas. */
    private fun guard(f: FlFoe, dt: Float) {
        f.wait -= dt
        if (f.wait > 0f) return
        var given = 0
        repeat(2) {
            var near: FlFoe? = null; var best = 110f * 110f
            for (k in foes.indices) {
                val g = foes[k]
                if (g === f || g.hp <= 0 || g.shield || g.kind == FlFoe.GUARD || g.kind == FlFoe.BOSS || g.kind == FlFoe.ORB) continue
                val d2 = (g.x - f.x) * (g.x - f.x) + (g.y - f.y) * (g.y - f.y)
                if (d2 < best) { best = d2; near = g }
            }
            if (near != null) { near.shield = true; near.pulse = .4f; given++ }
        }
        f.wait = if (given > 0) 8f else 1f
        if (given > 0) { f.pulse = .5f; out.sfx(FlSfx.LANE) }
    }

    private fun flyBolts(dt: Float) {
        var i = bolts.size - 1
        while (i >= 0) {
            val q = bolts[i]
            q.x += q.vx * dt; q.y += q.vy * dt
            var gone = q.y > th + 10f
            if (!gone) for (k in balls.indices) {
                val b = balls[k]
                val dx = b.x - q.x; val dy = b.y - q.y
                if (dx * dx + dy * dy < (Fl.R + 7f) * (Fl.R + 7f)) {
                    gone = true
                    add(5); burst(q.x, q.y, 6, SPELL_SPARK[q.spell])
                    effect(FX_BREAK, q.x, q.y, SPELL_SPARK[q.spell])
                    out.sfx(FlSfx.LANE)
                    break
                }
            }
            if (!gone) {
                if (q.spell == DIG) for (s in 0..1) {
                    val hs = table.holes[s]
                    val dx = q.x - (hs.x0 + hs.x1) / 2f; val dy = q.y - (hs.y0 + hs.y1) / 2f
                    if (dx * dx + dy * dy < 100f) { curse(DIG, s); gone = true; break }
                } else for (s in 0..1) if (flipDist(q.x, q.y, s) < 5f) { curse(q.spell, s); gone = true; break }
            }
            if (gone) bolts.removeAt(i)
            i--
        }
    }

    /** Lâche un bonus en ([x], [y]). */
    fun drop(x: Float, y: Float, bonus: Int = MULTI) { drops.add(FlDrop(x, y, bonus)) }

    private fun fallDrops(dt: Float) {
        val k = (table.slopeEndY - table.slopeTop) / (table.slopeEndX - FlTable.LEFT)
        var i = drops.size - 1
        while (i >= 0) {
            val q = drops[i]
            q.y += DROP_V * dt
            // Au-dessus du trou du milieu, il dérive vers le batteur le plus proche : un bonus gagné ne se perd pas.
            val dx = q.x - FlTable.CENTER
            if (abs(dx) < 24f + max(off[0], off[1]) + Fl.FLIP_L - min(len[0], len[1])) q.x += (if (dx >= 0f) 40f else -40f) * dt
            // Tombé sur une pente, il la descend jusqu'au batteur.
            val left = q.x < FlTable.CENTER
            val sx = if (left) q.x else Fl.W - q.x
            if (sx < table.slopeEndX) {
                val ys = table.slopeTop + (sx - FlTable.LEFT) * k - 9f
                if (q.y > ys) { q.y = ys; q.x += (if (left) 70f else -70f) * dt }
            }
            var gone = q.y > th + 12f
            if (!gone) for (s in 0..1) if (flipDist(q.x, q.y, s) < 8f) { grab(q); gone = true; break }
            if (gone) drops.removeAt(i)
            i--
        }
    }

    /** Un bonus rattrapé par un batteur. */
    private fun grab(q: FlDrop) {
        caught++
        add(20)
        burst(q.x, q.y - 6f, 12, 1)
        effect(FX_CATCH, q.x, q.y - 10f, q.bonus)
        shake = max(shake, 3f)
        when (q.bonus) {
            // Deux billes de plus jaillissent du batteur.
            MULTI -> {
                for (k in 0..1) {
                    if (balls.size >= Fl.MAX_BALLS) break
                    val way = k * 2 - 1
                    val b = FlBall(q.x + way * 8f, q.y - 18f)
                    b.vx = way * (110f + rnd.nextFloat() * 60f); b.vy = -700f
                    balls.add(b)
                }
                out.sfx(FlSfx.MULTI)
            }
            FIRE -> { fireT = Fl.FIRE; out.sfx(FlSfx.RAMP) }
            else -> { wallT = Fl.WALL; out.sfx(FlSfx.SAVE) }
        }
    }

    /** Retire les ennemis abattus ; la vague finie, la suivante arrive. */
    private fun bury() {
        if (foes.isEmpty()) return
        var i = foes.size - 1
        while (i >= 0) { if (foes[i].hp <= 0) foes.removeAt(i); i-- }
        if (foes.isNotEmpty()) return
        orbs = 0
        add(50 * wave)
        effect(FX_POINTS, Fl.W / 2f, th * .3f + 34f, 50 * wave)
        nextT = 1.2f
        for (k in bolts.indices) burst(bolts[k].x, bolts[k].y, 4, 3)
        bolts.clear()
        effect(FX_WAVE, Fl.W / 2f, th * .3f)
        out.sfx(FlSfx.DONE)
        // Toutes les deux vagues, une vie de plus.
        if (wave % 2 == 0 && gainLife()) out.sfx(FlSfx.EXTRA)
    }

    // ═══ La bille ═════════════════════════════════════════════════════════════════════════════

    private fun integrate(b: FlBall, h: Float) {
        b.vy += Fl.GRAV * h
        b.x += b.vx * h; b.y += b.vy * h
        b.roll += b.spin * h
        val segs = table.segs
        for (k in segs.indices) if (!segs[k].open) hitSeg(b, segs[k])
        if (bornT <= 0f) for (k in foes.indices) hitFoe(b, foes[k])
        val bp = table.bumpers
        for (k in bp.indices) hitBumper(b, bp[k])
        val sp = table.spinners
        for (k in sp.indices) hitSpinner(b, sp[k])
        val fc = table.facets
        for (k in fc.indices) hitFacet(b, fc[k])
        val pt = table.portals
        for (k in pt.indices) hitPortal(b, pt[k])
        hitFlipper(b, 0); hitFlipper(b, 1)
        // La barrière du milieu renvoie la bille vers le haut.
        if (wallT > 0f && b.vy > 0f && b.y + Fl.R > wallY && b.y < wallY + 8f && b.x > table.slopeEndX && b.x < Fl.W - table.slopeEndX) {
            b.y = wallY - Fl.R
            b.vy = -max(680f, b.vy * .9f); b.vx *= .5f
            wallHitT = .15f
            burst(b.x, wallY, 5, 4)
            out.sfx(FlSfx.SLING)
        }
        val v2 = b.vx * b.vx + b.vy * b.vy
        if (v2 > Fl.VMAX * Fl.VMAX) { val k = Fl.VMAX / sqrt(v2); b.vx *= k; b.vy *= k }
        if (b.spin > 260f) b.spin = 260f else if (b.spin < -260f) b.spin = -260f
    }

    /**
     * Le choc de la bille contre une surface qui se déplace à ([svx], [svy]), de normale ([nx], [ny]).
     * Le rebond rend la part [e] de la vitesse d'approche ; le frottement [mu] freine le glissement et
     * le change en rotation. Rend la vitesse d'approche (0 s'il n'y a pas eu de choc).
     */
    private fun bounce(b: FlBall, nx: Float, ny: Float, svx: Float, svy: Float, e: Float, mu: Float): Float {
        val vn = (b.vx - svx) * nx + (b.vy - svy) * ny
        if (vn >= 0f) return 0f
        val jn = -(1f + if (-vn < 35f) 0f else e) * vn
        b.vx += jn * nx; b.vy += jn * ny
        val tx = -ny; val ty = nx
        val slip = (b.vx - svx) * tx + (b.vy - svy) * ty - b.spin * Fl.R
        var j = slip / 3.5f
        val grip = mu * jn
        if (j > grip) j = grip else if (j < -grip) j = -grip
        b.vx -= j * tx; b.vy -= j * ty
        b.spin += 2.5f * j / Fl.R
        return -vn
    }

    /**
     * Les billes se cognent : même poids, on les écarte chacune de moitié, puis le choc se partage le long de la ligne
     * qui joint leurs centres ; un peu de frottement au contact fait tourner l'une et l'autre en sens contraire.
     */
    private fun collideBalls() {
        val rr = 2f * Fl.R
        for (i in 0 until balls.size - 1) for (j in i + 1 until balls.size) {
            val a = balls[i]; val b = balls[j]
            var nx = a.x - b.x; var ny = a.y - b.y
            val d2 = nx * nx + ny * ny
            if (d2 >= rr * rr || d2 < 1e-8f) continue
            val d = sqrt(d2); nx /= d; ny /= d
            val push = (rr - d) / 2f
            a.x += nx * push; a.y += ny * push; b.x -= nx * push; b.y -= ny * push
            val vn = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny
            if (vn >= 0f) continue
            val jn = -(1f + if (-vn < 35f) 0f else BALL_E) * vn / 2f
            a.vx += jn * nx; a.vy += jn * ny; b.vx -= jn * nx; b.vy -= jn * ny
            // Le frottement : ce qui glisse au point de contact, bridé par la force du choc.
            val tx = -ny; val ty = nx
            val slip = (a.vx - b.vx) * tx + (a.vy - b.vy) * ty - (a.spin + b.spin) * Fl.R
            var jt = slip / 7f
            val grip = BALL_MU * jn
            if (jt > grip) jt = grip else if (jt < -grip) jt = -grip
            a.vx -= jt * tx; a.vy -= jt * ty; b.vx += jt * tx; b.vy += jt * ty
            a.spin += 2.5f * jt / Fl.R; b.spin += 2.5f * jt / Fl.R
            if (-vn > 220f && tickCool <= 0f) {
                out.sfx(FlSfx.WALL); tickCool = .06f
                burst((a.x + b.x) / 2f, (a.y + b.y) / 2f, 3, 1)
            }
        }
    }

    private fun hitSeg(b: FlBall, s: FlSeg) {
        var t = if (s.len2 > 0f) ((b.x - s.x0) * s.dx + (b.y - s.y0) * s.dy) / s.len2 else 0f
        if (t < 0f) t = 0f else if (t > 1f) t = 1f
        val px = s.x0 + s.dx * t; val py = s.y0 + s.dy * t
        var nx = b.x - px; var ny = b.y - py
        val rr = Fl.R + s.r
        val d2 = nx * nx + ny * ny
        if (d2 >= rr * rr || d2 < 1e-8f) return
        val d = sqrt(d2); nx /= d; ny /= d
        b.x = px + nx * rr; b.y = py + ny * rr
        val impact = bounce(b, nx, ny, 0f, 0f, s.e, s.mu)
        if (s.kind == FlSeg.TOMB && impact > 90f) { knock(table.tombs[s.tag]); return }
        if (impact > 260f && tickCool <= 0f) { out.sfx(FlSfx.WALL); tickCool = .06f }
    }

    /** La bille contre une lanterne : elle repart fort, et la lanterne s'allume d'un cran. */
    private fun hitBumper(b: FlBall, p: FlBumper) {
        var nx = b.x - p.x; var ny = b.y - p.y
        val rr = Fl.R + p.r
        val d2 = nx * nx + ny * ny
        if (d2 >= rr * rr || d2 < 1e-8f) return
        val d = sqrt(d2); nx /= d; ny /= d
        b.x = p.x + nx * rr; b.y = p.y + ny * rr
        val impact = bounce(b, nx, ny, 0f, 0f, .6f, .1f)
        if (impact < 40f) return
        val away = b.vx * nx + b.vy * ny
        if (away < BUMPER_KICK) { b.vx += (BUMPER_KICK - away) * nx; b.vy += (BUMPER_KICK - away) * ny }
        p.hitT = .12f
        shake = max(shake, 1.2f)
        if (p.cool > 0f) return
        p.cool = .15f
        add(2)
        if (p.charge < FlTable.CHARGE) p.charge++
        effect(FX_BUMP, p.x + nx * p.r, p.y + ny * p.r, p.charge)
        out.sfx(if (p.charge >= FlTable.CHARGE) FlSfx.BANK else FlSfx.BUMP)
    }

    /** La bille contre une roue qui tourne : la surface l'entraîne de côté, et la roue la repousse. */
    private fun hitSpinner(b: FlBall, w: FlSpinner) {
        var nx = b.x - w.x; var ny = b.y - w.y
        val rr = Fl.R + w.r
        val d2 = nx * nx + ny * ny
        if (d2 >= rr * rr || d2 < 1e-8f) return
        val d = sqrt(d2); nx /= d; ny /= d
        b.x = w.x + nx * rr; b.y = w.y + ny * rr
        // La vitesse de la jante au point touché, dans le sens où la roue tourne.
        val surf = if (w.omega >= 0f) SPIN_SURF else -SPIN_SURF
        val impact = bounce(b, nx, ny, -surf * ny, surf * nx, .5f, .7f)
        if (impact < 40f) return
        val away = b.vx * nx + b.vy * ny
        if (away < SPIN_KICK) { b.vx += (SPIN_KICK - away) * nx; b.vy += (SPIN_KICK - away) * ny }
        if (w.hitT <= 0f) { add(1); effect(FX_SPIN, w.x + nx * w.r, w.y + ny * w.r); out.sfx(FlSfx.SPIN) }
        w.hitT = .12f
    }

    /** Les volets reviennent à leur place comme des ressorts. */
    private fun moveFacets(h: Float) {
        val fc = table.facets
        for (k in fc.indices) {
            val f = fc[k]
            if (f.phi == 0f && f.om == 0f) continue
            f.om += (-FACET_K * f.phi - FACET_C * f.om) * h
            f.phi += f.om * h
            if (f.phi > FACET_MAX) { f.phi = FACET_MAX; f.om = 0f } else if (f.phi < -FACET_MAX) { f.phi = -FACET_MAX; f.om = 0f }
            if (abs(f.phi) < 1e-3f && abs(f.om) < .05f) { f.phi = 0f; f.om = 0f }
        }
    }

    /** La bille contre un volet : il claque vers elle et la renvoie, comme un batteur qui frappe tout seul. */
    private fun hitFacet(b: FlBall, f: FlFacet) {
        val ca = cos(f.angle); val sa = sin(f.angle)
        var t = ((b.x - f.px) * ca + (b.y - f.py) * sa) / f.len
        if (t < 0f) t = 0f else if (t > 1f) t = 1f
        val cx = f.px + ca * f.len * t; val cy = f.py + sa * f.len * t
        var nx = b.x - cx; var ny = b.y - cy
        val rr = Fl.R + FACET_R
        val d2 = nx * nx + ny * ny
        if (d2 >= rr * rr || d2 < 1e-8f) return
        val d = sqrt(d2); nx /= d; ny /= d
        b.x = cx + nx * rr; b.y = cy + ny * rr
        val qx = cx - f.px; val qy = cy - f.py
        val impact = bounce(b, nx, ny, -f.om * qy, f.om * qx, .45f, .3f)
        if (impact < 110f || f.hitT > 0f) return
        // Le sens de rotation qui pousse la surface vers la bille.
        f.om = if (-qy * nx + qx * ny > 0f) FACET_SNAP else -FACET_SNAP
        val away = b.vx * nx + b.vy * ny
        if (away < FACET_KICK) { b.vx += (FACET_KICK - away) * nx; b.vy += (FACET_KICK - away) * ny }
        f.hitT = .2f
        add(2)
        effect(FX_FACET, cx, cy)
        out.sfx(FlSfx.SLING)
    }

    /** La bille entre dans un portail : elle ressort par son jumeau, vers le haut et vers le milieu. */
    private fun hitPortal(b: FlBall, p: FlPortal) {
        if (p.cool > 0f) return
        val dx = b.x - p.x; val dy = b.y - p.y
        if (dx * dx + dy * dy > p.r * p.r) return
        val q = table.portals[p.twin]
        val speed = max(PORTAL_V, sqrt(b.vx * b.vx + b.vy * b.vy))
        b.x = q.x; b.y = q.y; b.px = b.x; b.py = b.y; b.trailN = 0
        b.vx = (if (q.x < FlTable.CENTER) 1f else -1f) * speed * .3f; b.vy = -speed * .95f
        p.cool = .6f; q.cool = .6f; p.flashT = .3f; q.flashT = .3f
        add(5)
        effect(FX_PORTAL, p.x, p.y, 0, p.r, q.x, q.y)
        out.sfx(FlSfx.HOLE)
    }

    /**
     * On passe dans le monde [world] : nouvelle salle. Les billes en jeu sont emportées (ça ne coûte rien) et une
     * nouvelle arrive ; les sorts en cours tombent.
     */
    private fun enterWorld(world: Int) {
        for (k in balls.indices) effect(FX_WARP, balls[k].x, balls[k].y)
        balls.clear(); drops.clear(); bolts.clear()
        table = FlTable(th, true, world)
        for (i in 0..1) { frozen[i] = 0f; shrunk[i] = 0f; spread[i] = 0f; hole[i] = 0f }
        tombBack = 0f
        serveT = 1.6f
        worldT = 2.4f
        out.sfx(FlSfx.SUPER)
    }

    /** Une stèle touchée s'effondre. Toutes tombées : une salve frappe le bas de la vague. */
    private fun knock(t: FlTomb) {
        if (t.down || tombBack > 0f) return
        t.down = true; t.t = 0f
        add(10)
        effect(FX_TOMB, t.x, (t.y0 + t.y1) / 2f, t.side)
        out.sfx(FlSfx.TARGET)
        for (k in table.tombs.indices) if (!table.tombs[k].down) return
        salvo()
    }

    private fun salvo() {
        tombBack = TOMB_BACK
        salvos++
        add(25)
        out.sfx(FlSfx.LANES)
        shake = max(shake, 3f)
        // Le bas de la vague : les ennemis à moins de dix pixels du plus bas.
        var low = -1f
        for (k in foes.indices) { val f = foes[k]; if (f.hp > 0 && f.y > low) low = f.y }
        if (low < 0f || bornT > 0f) { for (t in table.tombs) effect(FX_SALVO, t.x, (t.y0 + t.y1) / 2f, -1); return }
        var k = 0
        for (i in foes.indices) {
            val f = foes[i]
            if (f.hp <= 0 || f.y < low - 10f) continue
            val t = table.tombs[k++ % table.tombs.size]
            effect(FX_SALVO, t.x, (t.y0 + t.y1) / 2f, 0, f.r, f.x, f.y)
            strike(f)
        }
    }

    /** Lanternes chargées qui foudroient, stèles qui se relèvent. */
    private fun elements(dt: Float) {
        for (p in table.bumpers) {
            if (p.hitT > 0f) p.hitT -= dt
            if (p.cool > 0f) p.cool -= dt
            if (p.fireT > 0f) p.fireT -= dt
            if (p.charge < FlTable.CHARGE || over || bornT > 0f) continue
            // Chargée, elle foudroie l'ennemi le plus bas dès qu'il y en a un.
            var target: FlFoe? = null
            for (k in foes.indices) { val f = foes[k]; if (f.hp > 0 && (target == null || f.y > target.y)) target = f }
            val f = target ?: continue
            p.charge = 0; p.fireT = .3f
            zaps++
            effect(FX_ZAP, p.x, p.y - 6f, 0, f.r, f.x, f.y)
            out.sfx(FlSfx.JACKPOT)
            strike(f)
        }
        for (w in table.spinners) {
            w.angle += w.omega * dt
            if (w.hitT > 0f) w.hitT -= dt
            if (w.turns) { w.flipT -= dt; if (w.flipT <= 0f) { w.flipT = FlTable.GEAR_FLIP; w.omega = -w.omega; effect(FX_GEAR, w.x, w.y, size = w.r) } }
        }
        for (f in table.facets) if (f.hitT > 0f) f.hitT -= dt
        for (p in table.portals) { if (p.cool > 0f) p.cool -= dt; if (p.flashT > 0f) p.flashT -= dt }
        if (worldT > 0f) worldT -= dt
        for (t in table.tombs) t.t += dt
        if (tombBack > 0f) {
            tombBack -= dt
            if (tombBack <= 0f) for (t in table.tombs) { t.down = false; t.t = 0f; effect(FX_RISE, t.x, t.y1, t.side) }
        }
    }

    /** Un coup venu d'ailleurs que la bille (lanterne, salve) : il fait sauter une bulle, ne perce pas un blindage. */
    private fun strike(f: FlFoe) {
        if (f.hp <= 0) return
        if (f.charge > 0f) { f.charge = 0f; f.wait = 3f + rnd.nextFloat() * 2f; effect(FX_CANCEL, f.x, f.y, size = f.r) }
        if ((f.kind == FlFoe.BOSS && orbs > 0) || f.shield) {
            f.shield = false; f.hitT = .06f
            effect(FX_GUARD, f.x, f.y + f.r, if (f.kind == FlFoe.BOSS) 1 else 0)
            out.sfx(FlSfx.SLING)
            return
        }
        wound(f, 0f, -1f)
    }

    private fun hitFoe(b: FlBall, f: FlFoe) {
        if (f.hp <= 0) return
        var nx = b.x - f.x; var ny = b.y - f.y
        val rr = Fl.R + f.r
        val d2 = nx * nx + ny * ny
        if (d2 >= rr * rr || d2 < 1e-8f) return
        val d = sqrt(d2); nx /= d; ny /= d
        val armored = f.kind == FlFoe.BOSS && orbs > 0
        // La bille de feu traverse : pas de rebond, la bulle saute et le coup porte quand même.
        if (fireT > 0f && !armored) {
            if (f.burnT > 0f) return
            f.burnT = .3f
            f.shield = false
            if (f.charge > 0f) { f.charge = 0f; f.wait = 3f + rnd.nextFloat() * 2f; effect(FX_CANCEL, f.x, f.y, size = f.r) }
            wound(f, nx, ny)
            return
        }
        b.x = f.x + nx * rr; b.y = f.y + ny * rr
        val impact = bounce(b, nx, ny, swayV, formVy, .6f, .1f)
        if (impact < 40f) return
        // L'ennemi repousse la bille : elle ne s'endort jamais dans la vague.
        val away = b.vx * nx + b.vy * ny
        if (away < Fl.FOE_KICK) { b.vx += (Fl.FOE_KICK - away) * nx; b.vy += (Fl.FOE_KICK - away) * ny }
        shake = max(shake, 1.5f)
        // Touché pendant qu'il charge, un lanceur perd son sort.
        if (f.charge > 0f) { f.charge = 0f; f.wait = 3f + rnd.nextFloat() * 2f; effect(FX_CANCEL, f.x, f.y, size = f.r) }
        if (armored || f.shield) {
            // Le blindage du boss tient tant que ses orbes vivent ; une bulle saute au premier coup.
            f.shield = false
            f.hitT = .06f
            burst(f.x - nx * f.r, f.y - ny * f.r, 5, 3)
            effect(FX_GUARD, f.x + nx * f.r, f.y + ny * f.r, if (armored) 1 else 0)
            out.sfx(if (armored) FlSfx.SLING else FlSfx.LANE)
            return
        }
        wound(f, nx, ny)
    }

    private fun wound(f: FlFoe, nx: Float, ny: Float) {
        f.hp--
        f.hitT = .12f
        if (f.hp > 0) {
            burst(f.x - nx * f.r, f.y - ny * f.r, 4, 0)
            effect(FX_HIT, f.x + nx * f.r, f.y + ny * f.r)
            out.sfx(FlSfx.BUMP)
            return
        }
        kills++
        add(FlFoe.PTS[f.kind])
        val large = f.kind == FlFoe.BIG || f.kind == FlFoe.BOSS
        burst(f.x, f.y, if (f.kind == FlFoe.BOSS) 40 else if (large) 16 else 9, when (f.kind) {
            FlFoe.BIG -> 5
            FlFoe.FREEZER, FlFoe.GUARD, FlFoe.HEALER -> 3
            FlFoe.CARRIER, FlFoe.ORB, FlFoe.WIDENER -> 0
            FlFoe.BOSS -> 2
            FlFoe.DIGGER -> 6
            else -> 4
        })
        if (large) shake = max(shake, 3.5f)
        // Le dessin le fait mourir à sa façon ; le boss part en nova.
        effect(if (f.kind == FlFoe.BOSS) FX_BOSS else FX_KILL, f.x, f.y, f.kind, f.r)
        var near = false
        for (k in balls.indices) if (balls[k].y > table.line) near = true
        if (!near) hitstop = max(hitstop, if (f.kind == FlFoe.BOSS) .14f else if (large) .06f else .04f)
        when (f.kind) {
            FlFoe.CARRIER -> { drop(f.x, f.y, f.bonus); out.sfx(FlSfx.EJECT) }
            FlFoe.ORB -> {
                orbs--; out.sfx(if (orbs <= 0) FlSfx.SUPER else FlSfx.BANK)
                // Le dernier orbe tombé, le blindage du boss vole en éclats.
                if (orbs <= 0) for (k in foes.indices) { val g = foes[k]; if (g.kind == FlFoe.BOSS && g.hp > 0) effect(FX_ARMOR, g.x, g.y, size = g.r) }
            }
            FlFoe.BOSS -> {
                // Le boss tombé, son escorte tombe avec lui ; il laisse un bonus et une vie.
                for (k in foes.indices) { val g = foes[k]; if (g.hp > 0) { g.hp = 0; add(FlFoe.PTS[g.kind]); burst(g.x, g.y, 8, 0) } }
                drop(f.x, f.y, rnd.nextInt(3))
                gainLife()
                shake = 8f
                out.sfx(FlSfx.JACKPOT)
            }
            FlFoe.BIG -> out.sfx(FlSfx.BANK)
            else -> out.sfx(FlSfx.TARGET)
        }
    }

    private fun hitFlipper(b: FlBall, i: Int) {
        val px = pivX(i); val py = pivY(i)
        var t = ((b.x - px) * ca[i] + (b.y - py) * sa[i]) / len[i]
        if (t < 0f) t = 0f else if (t > 1f) t = 1f
        val cx = px + ca[i] * len[i] * t; val cy = py + sa[i] * len[i] * t
        var nx = b.x - cx; var ny = b.y - cy
        val rf = Fl.FLIP_RB + (Fl.FLIP_RT - Fl.FLIP_RB) * t
        val rr = Fl.R + rf
        val d2 = nx * nx + ny * ny
        if (d2 >= rr * rr || d2 < 1e-8f) return
        val d = sqrt(d2); nx /= d; ny /= d
        b.x = cx + nx * rr; b.y = cy + ny * rr
        // La vitesse du batteur à l'endroit touché : c'est elle qui frappe la bille.
        val qx = cx + nx * rf - px; val qy = cy + ny * rf - py
        val impact = bounce(b, nx, ny, -omega[i] * qy, omega[i] * qx, Fl.FLIP_E, Fl.FLIP_MU)
        if (impact > 220f && omega[i] != 0f) {
            flipT[i] = .1f
            shake = max(shake, 1f)
            burst(cx + nx * rf, cy + ny * rf, 3, 2)
        }
    }

    // ═══ Étincelles ═══════════════════════════════════════════════════════════════════════════

    private fun burst(x: Float, y: Float, n: Int, color: Int) {
        repeat(n) {
            if (sparks.size >= 140) return
            val a = rnd.nextFloat() * 6.2832f; val v = 40f + rnd.nextFloat() * 110f
            sparks.add(FlSpark(x, y, cos(a) * v, sin(a) * v, .2f + rnd.nextFloat() * .3f, color))
        }
    }

    private fun effects(dt: Float) {
        var i = sparks.size - 1
        while (i >= 0) {
            val s = sparks[i]
            s.life -= dt; s.x += s.vx * dt; s.y += s.vy * dt; s.vy += 160f * dt
            if (s.life <= 0f) sparks.removeAt(i)
            i--
        }
    }

    companion object {
        const val BOLT_V = 150f
        const val DROP_V = 95f

        /**
         * Les événements d'effets que le dessin traduit : un coup qui blesse, un ennemi abattu ([fxN] : la couleur de
         * ses étincelles, [fxS] : son rayon), le boss abattu, une bulle ou un blindage qui encaisse ([fxN] : 1 pour le
         * blindage), un sort coupé, un soin ([fxS] : le rayon du soigné), un sort qui frappe ([fxN] : le sort), un trait
         * détruit ([fxN] : sa couleur), un bonus rattrapé ([fxN] : le bonus), une vague finie, une bille perdue, le
         * blindage du boss qui tombe.
         */
        const val FX_HIT = 0
        const val FX_KILL = 1
        const val FX_BOSS = 2
        const val FX_GUARD = 3
        const val FX_CANCEL = 4
        const val FX_HEAL = 5
        const val FX_CURSE = 6
        const val FX_BREAK = 7
        const val FX_CATCH = 8
        const val FX_WAVE = 9
        const val FX_LOST = 10
        const val FX_ARMOR = 11
        /** Une lanterne touchée ([fxN] : ses crans) ; une lanterne qui foudroie (vers [fxX2], [fxY2]). */
        const val FX_BUMP = 12
        const val FX_ZAP = 13
        /** Une stèle qui tombe ([fxN] : son côté) ; la salve (d'une stèle vers [fxX2], [fxY2] ; [fxN] -1 : sans cible) ; les stèles relevées. */
        const val FX_TOMB = 14
        const val FX_SALVO = 15
        const val FX_RISE = 16
        /** Des points gagnés d'un coup ([fxN]), qui sautent à l'écran. */
        const val FX_POINTS = 17
        /** Une roue touchée, l'engrenage qui change de sens ([fxS] : son rayon), un volet qui claque, un portail (vers son jumeau en [fxX2], [fxY2]), une bille emportée au changement de monde. */
        const val FX_SPIN = 18
        const val FX_GEAR = 19
        const val FX_FACET = 20
        const val FX_PORTAL = 21
        const val FX_WARP = 22
        /** La roue entraîne la bille à cette vitesse, et la repousse au moins à celle-là. */
        const val SPIN_SURF = 260f
        const val SPIN_KICK = 240f
        /** Les volets : rayon du bras, ressort, amortissement, débattement, vitesse du claquement, et du renvoi. */
        const val FACET_R = 2.5f
        const val FACET_K = 300f
        const val FACET_C = 14f
        const val FACET_MAX = .7f
        const val FACET_SNAP = 9f
        const val FACET_KICK = 340f
        /** La vitesse au moins avec laquelle la bille ressort d'un portail. */
        const val PORTAL_V = 560f

        /** Le monde de la vague [wave] : cinq vagues par monde, puis on recommence à la Crypte. */
        fun worldOf(wave: Int): Int = ((max(1, wave) - 1) / 5) % FlTable.WORLDS
        /** Contre la montre : la durée de la partie, ce que coûte une bille perdue (ou un ennemi arrivé en bas), ce que rend une vague paire ou un boss. */
        const val TRIAL_TIME = 240f
        /** La musique monte d'un cran quand la vague a fait ces parts du chemin, et dans ces dernières secondes du contre-la-montre. */
        const val MUSIC_NEAR = .5f
        const val MUSIC_CLOSE = .8f
        const val MUSIC_LAST = 30f
        const val TRIAL_COST = 10f
        const val TRIAL_GAIN = 10f
        const val FX_MAX = 48
        const val BUMPER_KICK = 380f
        /** Deux billes qui se cognent : ce qu'il reste du choc, et leur frottement. */
        const val BALL_E = .9f
        const val BALL_MU = .1f
        /** Le temps avant que les stèles se relèvent après leur salve. */
        const val TOMB_BACK = 10f
        private val COS_REST = cos(Fl.FLIP_REST)
        private val SIN_REST = sin(Fl.FLIP_REST)

        // Les sorts.
        const val FREEZE = 0
        const val SHRINK = 1
        const val WIDEN = 2
        const val DIG = 3
        /** Ce que charge le soigneur : ce n'est pas un sort en vol, seulement la couleur de son anneau. */
        const val HEAL = 4
        /** La couleur des étincelles de chaque sort. */
        private val SPELL_SPARK = intArrayOf(3, 7, 0, 6)

        // Les bonus.
        const val MULTI = 0
        const val FIRE = 1
        const val WALL = 2

        /** Le temps que met une vague à atteindre la ligne si on ne la touche pas : de plus en plus court. */
        fun duration(wave: Int): Float = max(30f, 70f - 3f * (wave - 1))

        /** La lettre de chaque ennemi dans les vagues, dans l'ordre de [FlFoe] ; F et W sont des porteurs (feu, barrière). */
        private const val KINDS = "aBMGTEDHPK"

        /** Après la dernière vague, les [LOOP] dernières reviennent, toujours plus vite. */
        private const val LOOP = 5

        /**
         * Les vagues, ligne du haut d'abord. a petit, B costaud ; porteurs : M multibille, F bille de feu,
         * W barrière ; sorts : G gel, T batteur raccourci, E batteur écarté, D trappe ; H soigneur,
         * P protecteur ; K boss (ses orbes viennent avec lui).
         */
        val PATTERNS = arrayOf(
            arrayOf("a.a.a.a", ".aaMaa.", "a.a.a.a"),
            arrayOf(".a.G.a.", "aB.a.Ba", ".a.a.a."),
            arrayOf("T.aPa.T", ".a.F.a.", "a.a.a.a"),
            arrayOf("E.aHa.E", "aB.a.Ba", ".a.M.a."),
            arrayOf("...K...", ".......", "..aWa.."),
            arrayOf("D.aGa.D", ".aa.aa.", "a.aMa.a"),
            arrayOf("aB.a.Ba", ".aPFPa.", "a.a.a.a"),
            arrayOf("T.aHa.E", "aB.a.Ba", ".a.W.a.", "a.a.a.a"),
            arrayOf("G.aHa.D", ".BaMaB.", "a.P.P.a", ".a.a.a."),
            arrayOf("...K...", ".......", ".aP.Pa.", "..aFa..")
        )
    }
}
