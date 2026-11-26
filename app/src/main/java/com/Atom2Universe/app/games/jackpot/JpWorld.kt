package com.Atom2Universe.app.games.jackpot

import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

enum class JpSfx { PEG, DROP, HOLE, GOLD, REEL, SPIN, WIN, BIG, JACKPOT, OVER, UI, BACK, BONUS, BUMP, BURST }

enum class JpText {
    TITLE, PLAY, NEW_GAME, BEST, TIME, MULT, GAIN, TICK, PAUSED, RESUME, RETRY, QUIT, MENU, OVER,
    SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, MUSIC_CLASSIC, MUSIC_ORIGINAL, HELP_TITLE, HELP_DROP, HELP_HOLES, HELP_SPIN, HELP_BONUS, HELP_BUMPER,
    SCORE, STAT_LINES, STAT_BONUS, STAT_TIME, FEVER, HELP_WIN
}

/** Ce que le jeu demande à son hôte : un bruitage, un texte traduit. */
interface JpOut {
    fun sfx(s: JpSfx)
    fun text(t: JpText, vararg args: Any): String
}

/** Les mesures du plateau, en pixels du jeu. Le plateau fait toujours 360 de large. */
object Jp {
    const val W = 360
    /** Le plateau prend la hauteur de l'écran entre ces deux bornes : un écran plus haut a quelques rangs de clous en plus. */
    const val MIN_H = 580
    const val MAX_H = 720
    const val COLS = 5
    const val ROWS = 3
    const val COLW = 72
    const val HUD = 30
    const val DROP_Y = 42f
    const val PEG_TOP = 66f
    const val PEG_DX = 24f
    const val PEG_DY = 28f
    const val BUMP_R = 10f
    const val BALL_R = 3.5f
    const val PEG_R = 2.5f
    const val CELL_W = 68
    const val CELL_H = 30
    const val SLOT_H = ROWS * CELL_H + 10
    const val HOLES_H = 24
    const val CONTROLS = 46
    /** Un clou spécial est plus gros qu'un clou ordinaire : on le voit, et on le touche plus facilement. */
    const val GEM_R = 6f
    /** Le halo d'un clou spécial : une bille qui y entre le touche, sans avoir à le heurter de plein fouet. */
    const val HALO_R = 7f
    /** Dans la bande du bas : l'interrupteur de la distribution, la réglette de cadence, puis les compteurs (tirages, billes de côté). */
    const val FEED_X = 8
    const val FEED_W = 36
    const val SLIDER_X0 = 58
    const val SLIDER_W = 94
    const val SPINS_X = 176

    /** Cadence des lanceurs : de la plus lente à la plus rapide, en secondes entre deux billes. */
    const val TICK_SLOW = 2f
    const val TICK_FAST = .3f
    const val MULT_MAX = 5
    const val SPINS_MAX = 99

    const val START_STOCK = 100
    const val FEVER_TIME = 6f

    /** Le score : tant de points par bille gagnée aux rouleaux, par tirage gagné, par clou bonus, par coup de bumper, par bumper déclenché. */
    const val PTS_BALL = 10
    const val PTS_GOLD = 25
    const val PTS_BONUS = 50
    const val PTS_BUMP = 5
    const val PTS_BURST = 100

    /** Les clous spéciaux. Le doré donne des tirages ; les autres sont des bonus qui passent. */
    const val K_NONE = 0
    const val K_GOLD = 1
    const val K_GREEN = 2
    const val K_BLUE = 3
    const val K_RED = 4
    const val K_VIOLET = 5
    const val K_RAINBOW = 6
    /** Chances de chaque bonus, dans l'ordre vert, bleu, rouge, violet, arc-en-ciel. */
    val BONUS_WEIGHTS = intArrayOf(35, 30, 20, 12, 3)
    const val BONUS_LIFE = 9f
    const val BONUS_MAX = 2
    const val GREEN_BALLS = 5
    const val RAINBOW_TIME = 5f
    /** Les clous spéciaux n'apparaissent pas tout en haut du plateau : ce serait donné. */
    const val GEM_TOP = 50f

    /**
     * Les clous dorés, par étage : en haut ils donnent un tirage, plus bas deux, tout en bas trois.
     * [GOLD_COUNTS] dit combien il y en a à la fois à chaque étage, [GOLD_FLOORS] où finissent les
     * deux premiers étages (en part de la hauteur du plateau).
     */
    val GOLD_COUNTS = intArrayOf(1, 1, 1)
    val GOLD_FLOORS = floatArrayOf(.45f, .78f)
    /** Secondes avant qu'un clou doré touché reparaisse à son étage : plus il vaut, plus il se fait attendre. */
    val GOLD_PAUSES = floatArrayOf(3f, 9f, 18f)
    const val GOLD_LIFE = 15f
    /** Un clou spécial ne paraît jamais sous le lanceur : il faut aller le chercher, à au moins cette distance. */
    const val GEM_AWAY = 90f

    /** Un bumper se charge à chaque bille qu'il renvoie ; plein, un doigt posé dessus lui fait cracher des billes offertes. */
    const val BUMP_CHARGE = 12
    const val BUMP_BALLS = 5
    /** Le doigt n'a pas à viser pile : il touche un bumper chargé dans ce rayon. */
    const val BUMP_TOUCH = 26f

    /**
     * Les alignements, tous bien droits : première case (colonne, rang), sens (colonne, rang), nombre
     * de cases. Trois rangées, cinq colonnes, six diagonales.
     */
    val LINES = arrayOf(
        intArrayOf(0, 0, 1, 0, 5), intArrayOf(0, 1, 1, 0, 5), intArrayOf(0, 2, 1, 0, 5),
        intArrayOf(0, 0, 0, 1, 3), intArrayOf(1, 0, 0, 1, 3), intArrayOf(2, 0, 0, 1, 3), intArrayOf(3, 0, 0, 1, 3), intArrayOf(4, 0, 0, 1, 3),
        intArrayOf(0, 0, 1, 1, 3), intArrayOf(1, 0, 1, 1, 3), intArrayOf(2, 0, 1, 1, 3),
        intArrayOf(0, 2, 1, -1, 3), intArrayOf(1, 2, 1, -1, 3), intArrayOf(2, 2, 1, -1, 3)
    )
    /** Ce que rapporte une suite de 2, 3, 4 ou 5 symboles, en multiple de sa valeur. */
    val LEN_FACTOR = intArrayOf(1, 1, 2, 3)
    /** Les cerises paient dès deux, côte à côte sur une rangée. */
    const val CHERRY = 0

    /**
     * Les sept symboles (cerise, trèfle, losange, cœur, étoile, planète, 7) : leur valeur, et leur
     * nombre sur chaque rouleau. Chaque case d'une suite paie sa valeur fois le multiplicateur de sa
     * colonne ; le tout, divisé par [PAY_DIV] et arrondi au-dessus, fait le gain en billes.
     */
    val VALUES = intArrayOf(1, 1, 2, 2, 3, 5, 10)
    val COUNTS = intArrayOf(6, 10, 7, 4, 3, 1, 1)
    const val PAY_DIV = 3
    /** À partir de combien de billes un tirage est un gros gain, fêté plus longtemps. */
    const val BIG_AT = 12
    /** Et à partir de combien c'est le jackpot : quelques secondes de billes gratuites en plus. */
    const val JACKPOT_AT = 30

    /** Bord gauche d'une colonne de rouleau. */
    fun cellX(c: Int): Int = 4 + c * 71

    /** Position de la réglette (0 lente, 1 rapide) vers une cadence, et retour. L'échelle est géométrique. */
    fun tickOf(u: Float): Float = TICK_SLOW * Math.pow((TICK_FAST / TICK_SLOW).toDouble(), u.coerceIn(0f, 1f).toDouble()).toFloat()
    fun sliderOf(tick: Float): Float = (Math.log((tick / TICK_SLOW).toDouble()) / Math.log((TICK_FAST / TICK_SLOW).toDouble())).toFloat().coerceIn(0f, 1f)
}

class JpBall {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var slow = 0f
    var age = 0f
}

class JpDropper(var x: Float) {
    var target = x
    var timer = 0f
    /** Recul du lanceur juste après un tir, pour le dessin. */
    var recoil = 0f
}

/** Un nombre qui s'envole : gain, multiplicateur. [kind] choisit sa couleur et sa taille. */
class JpPop(val x: Float, val y: Float, val label: String, val kind: Int) { var age = 0f }

/** Une suite gagnante : sa ligne, sa première colonne, sa longueur, son symbole, ce qu'elle rapporte. */
/** Une suite gagnante : sa première case, son sens, sa longueur. */
class JpWin(val c: Int, val r: Int, val dc: Int, val dr: Int, val len: Int, val symbol: Int, val gain: Int)

/**
 * Une étincelle, ou une bille gagnée qui file vers le compteur ([fly]). [tint] est une teinte que
 * le dessin traduit : les règles ne connaissent pas les couleurs.
 */
class JpSpark {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var life = 0f; var span = 1f
    var tint = 0
    var fly = false
    var sx = 0f; var sy = 0f
    var tx = 0f; var ty = 0f
}

/**
 * Une partie. En haut, des billes tombent entre les clous, depuis un lanceur que le joueur
 * déplace : tout son jeu est de viser. Des clous dorés donnent des tirages (un en haut du
 * plateau, deux plus bas, trois tout en bas) ; des clous de couleur passent quelques secondes, ce
 * sont des bonus ; les bumpers se chargent à force de coups, et un doigt posé dessus les fait
 * cracher des billes offertes.
 *
 * En bas, cinq rouleaux qui tournent tout seuls tant qu'il reste un tirage, et paient aussitôt.
 * Une bille qui finit sa chute au-dessus d'un rouleau augmente son multiplicateur ; une colonne
 * qui vient de payer repart de un. Rien ne presse la partie : elle dure tant qu'il reste des
 * billes ou des tirages.
 *
 * Rien ici ne dépend d'Android : la partie se joue aussi bien dans un test.
 */
class JpWorld(height: Int, private val out: JpOut, seed: Int, val demo: Boolean = false) {
    /** Les rouleaux attendent ([REST]), tournent ([SPIN]) ou montrent ce qu'ils viennent de payer ([SHOW]). */
    enum class Slot { REST, SPIN, SHOW }

    // ── Plateau ──────────────────────────────────────────────────────────────────────────────
    val h = height.coerceIn(Jp.MIN_H, Jp.MAX_H)
    val slotTop = h - Jp.CONTROLS - Jp.SLOT_H
    val holesTop = slotTop - Jp.HOLES_H
    private val plan = JpPlan(holesTop)
    /** Les clous : où ils sont en ce moment. Certains glissent ou tournent ([pegMode]). */
    val pegCount = plan.x.size
    val pegX = FloatArray(pegCount)
    val pegY = FloatArray(pegCount)
    private val pegVx = FloatArray(pegCount)
    private val pegVy = FloatArray(pegCount)
    /** [JpPlan.FIXED], [JpPlan.SLIDE] (va-et-vient) ou [JpPlan.ORBIT] (tourne autour d'un moyeu). */
    val pegMode = plan.mode.toIntArray()
    /** Le point d'attache d'un clou : sa place s'il est fixe, le milieu de sa course ou son moyeu sinon. */
    val pegCx = plan.x.toFloatArray()
    val pegCy = plan.y.toFloatArray()
    private val pegAmp = plan.amp.toFloatArray()
    private val pegSpeed = plan.speed.toFloatArray()
    private val pegPhase = plan.phase.toFloatArray()
    val pegFlash = FloatArray(pegCount)
    /** Ce qu'est chaque clou en ce moment ([Jp.K_NONE] pour un clou ordinaire), et le temps qu'il lui reste. */
    val pegKind = IntArray(pegCount)
    val pegLife = FloatArray(pegCount)
    /** Pour un clou doré : le nombre de tirages qu'il donne. */
    val pegPower = IntArray(pegCount)
    /** Les bumpers : de gros champignons de flipper qui renvoient la bille d'un coup sec. */
    val bumpX = plan.bx.toFloatArray()
    val bumpY = plan.by.toFloatArray()
    val bumpFlash = FloatArray(bumpX.size)
    /** La charge de chaque bumper : un cran par bille renvoyée, jusqu'à [Jp.BUMP_CHARGE]. */
    val bumpCharge = IntArray(bumpX.size)
    /** Hauteur des rails où glissent des rangs de clous, pour le dessin. */
    val rails = plan.rails.toFloatArray()

    private val rng = Random(seed)
    /** Les étincelles ont leur propre hasard : elles ne changent rien au déroulement de la partie. */
    private val fxRng = Random(seed + 77)

    /**
     * Les grands effets dessinés en code (games/pixel/PxVfx) : ils vivent ici, avec la partie. Les règles ne connaissent
     * pas les couleurs : elles posent des événements ([fxKind], voir les FX_), que le dessin traduit en effets.
     */
    val vfx = PxVfx(32)
    val fxKind = IntArray(FX_MAX); val fxX = FloatArray(FX_MAX); val fxY = FloatArray(FX_MAX); val fxN = IntArray(FX_MAX)
    var fxCount = 0

    private fun effect(kind: Int, x: Float, y: Float, n: Int = 0) {
        if (fxCount == FX_MAX) return
        fxKind[fxCount] = kind; fxX[fxCount] = x; fxY[fxCount] = y; fxN[fxCount] = n; fxCount++
    }

    // ── État ─────────────────────────────────────────────────────────────────────────────────
    var stock = Jp.START_STOCK; private set
    var time = 0f; private set
    var fever = 0f; private set
    var over = false; private set
    var overT = 0f; private set
    /** Secondes entre deux billes ; le joueur la règle. */
    var tick = 1f
        set(v) { field = v.coerceIn(Jp.TICK_FAST, Jp.TICK_SLOW) }
    /** La distribution des billes : le joueur peut la couper. Coupée, les billes ne tombent que sous son doigt. */
    var feeding = true
    /** Un doigt est posé sur le plateau. */
    var holding = false; private set
    val droppers = ArrayList<JpDropper>().apply { add(JpDropper(Jp.W / 2f)) }
    val balls = ArrayList<JpBall>()
    private val spare = ArrayList<JpBall>()
    val pops = ArrayList<JpPop>()
    val sparks = ArrayList<JpSpark>()
    private val spareSparks = ArrayList<JpSpark>()
    private var pegCool = 0f
    /** Secousse de l'écran, en pixels du jeu ; elle retombe toute seule. */
    var shake = 0f; private set
    /** Le compteur de billes vient de monter : il s'allume un instant. */
    var stockBump = 0f; private set
    /** Le compteur de tirages vient de monter. */
    var spinsBump = 0f; private set

    // Clous spéciaux.
    private val goldWait = FloatArray(Jp.GOLD_COUNTS.size) { .4f + it * .5f }
    private val goldSeen = IntArray(Jp.GOLD_COUNTS.size)
    private var bonusWait = 4f
    /** Le prochain tirage gagnant compte double (clou violet). */
    var doubleNext = false; private set

    // Rouleaux.
    val strips = Array(Jp.COLS) { c -> buildStrip(c) }
    val stop = IntArray(Jp.COLS)
    val reelT = FloatArray(Jp.COLS)
    val reelBump = FloatArray(Jp.COLS)
    val mult = IntArray(Jp.COLS) { 1 }
    val multBump = FloatArray(Jp.COLS)
    var slot = Slot.REST; private set
    var slotT = 0f; private set
    /** Tirages en réserve : les rouleaux en jouent un dès qu'ils sont libres. */
    var spins = 0; private set
    /** Les suites gagnantes du tirage affiché, ses cases, ce qu'il a rapporté et le temps qu'il reste affiché. */
    val wins = ArrayList<JpWin>()
    val winCell = BooleanArray(Jp.COLS * Jp.ROWS)
    var lastGain = 0; private set
    var showTime = 0f; private set

    // Bilan.
    var score = 0; private set
    /** Nombre de lignes payées. */
    var lines = 0; private set
    var totalWon = 0; private set
    /** Le plus gros tirage. */
    var biggest = 0; private set
    /** Tirages joués. */
    var pulls = 0; private set
    var golds = 0; private set
    var bonuses = 0; private set
    var dropped = 0; private set
    var jackpots = 0; private set
    var bumps = 0; private set
    /** Bumpers déclenchés du doigt. */
    var bursts = 0; private set
    var landed = 0; private set
    /** Billes rendues parce qu'elles étaient tombées sur une colonne déjà au maximum. */

    init {
        for (c in 0 until Jp.COLS) stop[c] = rng.nextInt(strips[c].size)
        if (demo) { stock = 9999; tick = .45f }
        movePegs()
    }

    /** La bande de couleur d'un clou, d'après sa hauteur. */
    fun pegBand(id: Int) = ((pegCy[id] - Jp.PEG_TOP) / Jp.PEG_DY).toInt().coerceAtLeast(0)
    /** L'étage d'un clou (0 en haut, 2 tout en bas) : c'est lui qui dit combien de tirages donne un clou doré posé là. */
    fun floorOf(id: Int): Int {
        val f = (pegCy[id] - Jp.PEG_TOP) / (holesTop - 14f - Jp.PEG_TOP)
        return if (f < Jp.GOLD_FLOORS[0]) 0 else if (f < Jp.GOLD_FLOORS[1]) 1 else 2
    }
    fun bumpReady(i: Int) = bumpCharge[i] >= Jp.BUMP_CHARGE

    /** Met chaque clou à sa place du moment, avec sa vitesse : un clou qui bouge pousse la bille. */
    private fun movePegs() {
        for (id in 0 until pegCount) when (pegMode[id]) {
            JpPlan.SLIDE -> {
                val a = pegSpeed[id] * time + pegPhase[id]
                pegX[id] = pegCx[id] + pegAmp[id] * kotlin.math.sin(a); pegY[id] = pegCy[id]
                pegVx[id] = pegAmp[id] * pegSpeed[id] * kotlin.math.cos(a); pegVy[id] = 0f
            }
            JpPlan.ORBIT -> {
                val a = pegSpeed[id] * time + pegPhase[id]
                val c = kotlin.math.cos(a); val s = kotlin.math.sin(a)
                pegX[id] = pegCx[id] + pegAmp[id] * c; pegY[id] = pegCy[id] + pegAmp[id] * s
                pegVx[id] = -pegAmp[id] * pegSpeed[id] * s; pegVy[id] = pegAmp[id] * pegSpeed[id] * c
            }
            else -> { pegX[id] = pegCx[id]; pegY[id] = pegCy[id] }
        }
    }

    private fun buildStrip(c: Int): IntArray {
        val list = ArrayList<Int>()
        for (s in Jp.COUNTS.indices) repeat(Jp.COUNTS[s]) { list.add(s) }
        list.shuffle(Random(4242 + c * 97))
        return list.toIntArray()
    }

    fun symbolAt(c: Int, r: Int): Int { val s = strips[c]; return s[(stop[c] + r) % s.size] }
    /** Position du rouleau en symboles : il descend vers [stop] tant qu'il tourne. */
    fun scroll(c: Int): Float = stop[c] + max(0f, reelT[c]) * REEL_SPEED
    val feverOn: Boolean get() = fever > 0f
    /** Les rouleaux fêtent un gros gain. */
    val bigWin: Boolean get() = slot == Slot.SHOW && lastGain >= Jp.BIG_AT

    // ═══ Ce que fait le joueur ════════════════════════════════════════════════════════════════

    fun aim(index: Int, x: Float) { droppers.getOrNull(index)?.target = x.coerceIn(10f, Jp.W - 10f) }

    /**
     * Un doigt se pose sur le plateau. Distribution coupée, il fait tomber une bille tout de suite
     * (pas plus vite que la cadence la plus rapide), puis les suivantes à la cadence réglée tant qu'il reste posé.
     */
    fun press() {
        holding = true
        if (!feeding) for (i in 0 until droppers.size) if (droppers[i].timer >= Jp.TICK_FAST) droppers[i].timer = tick
    }

    fun release() { holding = false }

    /**
     * Un doigt se pose en ([x], [y]). S'il touche un bumper chargé, celui-ci crache ses billes
     * offertes et se vide ; rend vrai dans ce cas, et le doigt n'a alors rien fait d'autre.
     */
    fun tapBumper(x: Float, y: Float): Boolean {
        for (i in bumpX.indices) {
            if (!bumpReady(i)) continue
            val dx = x - bumpX[i]; val dy = y - bumpY[i]
            if (dx * dx + dy * dy > Jp.BUMP_TOUCH * Jp.BUMP_TOUCH) continue
            bumpCharge[i] = 0
            bumpFlash[i] = .3f
            // Les billes partent en éventail vers le haut, puis retombent chacune de son côté.
            for (k in 0 until Jp.BUMP_BALLS) {
                if (balls.size >= BALLS_MAX) break
                val b = if (spare.isEmpty()) JpBall() else spare.removeAt(spare.size - 1)
                val a = -1.5707964f + (k - (Jp.BUMP_BALLS - 1) / 2f) * .5f
                b.x = bumpX[i] + kotlin.math.cos(a) * (Jp.BUMP_R + Jp.BALL_R + 1f); b.y = bumpY[i] + kotlin.math.sin(a) * (Jp.BUMP_R + Jp.BALL_R + 1f)
                b.vx = kotlin.math.cos(a) * 170f; b.vy = kotlin.math.sin(a) * 170f; b.slow = 0f; b.age = 0f
                balls.add(b)
            }
            bursts++
            score += Jp.PTS_BURST
            burst(bumpX[i], bumpY[i], Jp.K_RAINBOW, 24, 150f)
            effect(FX_BURST, bumpX[i], bumpY[i])
            out.sfx(JpSfx.BURST)
            return true
        }
        return false
    }

    // ═══ Le temps qui passe ═══════════════════════════════════════════════════════════════════

    fun step(dt: Float) {
        var n = pops.size - 1
        while (n >= 0) { val p = pops[n]; p.age += dt; if (p.age > (if (p.kind == 4) POP_LIFE * 1.6f else POP_LIFE)) pops.removeAt(n); n-- }
        stepSparks(dt)
        vfx.update(dt)
        for (i in pegFlash.indices) if (pegFlash[i] > 0f) pegFlash[i] -= dt
        for (i in bumpFlash.indices) if (bumpFlash[i] > 0f) bumpFlash[i] -= dt
        for (c in 0 until Jp.COLS) { if (multBump[c] > 0f) multBump[c] -= dt; if (reelBump[c] > 0f) reelBump[c] -= dt }
        if (stockBump > 0f) stockBump -= dt
        if (spinsBump > 0f) spinsBump -= dt
        if (shake > 0f) shake = max(0f, shake - dt * 14f)
        if (over) { overT += dt; return }
        time += dt
        movePegs()
        pegCool -= dt
        if (fever > 0f) fever -= dt
        stepGems(dt)
        stepDroppers(dt)
        stepBalls(dt)
        stepSlot(dt)
        if (!demo && stock == 0 && balls.isEmpty() && slot == Slot.REST && spins == 0 && fever <= 0f) {
            // Plus rien à lancer ni à tirer : c'est fini.
            over = true; out.sfx(JpSfx.OVER)
        }
    }

    // ── Clous spéciaux ───────────────────────────────────────────────────────────────────────

    private fun stepGems(dt: Float) {
        var bonusCount = 0
        goldSeen.fill(0)
        for (id in pegKind.indices) {
            if (pegKind[id] == Jp.K_NONE) continue
            pegLife[id] -= dt
            // Un clou spécial que personne n'a touché redevient ordinaire ; un doré reparaîtra ailleurs.
            if (pegLife[id] <= 0f) pegKind[id] = Jp.K_NONE
            else if (pegKind[id] == Jp.K_GOLD) goldSeen[pegPower[id] - 1]++ else bonusCount++
        }
        // Chaque étage garde son compte de clous dorés.
        for (f in goldSeen.indices) {
            if (goldSeen[f] >= Jp.GOLD_COUNTS[f]) continue
            goldWait[f] -= dt
            if (goldWait[f] > 0f) continue
            goldWait[f] = Jp.GOLD_PAUSES[f]
            val id = place(Jp.K_GOLD, Jp.GOLD_LIFE, f)
            if (id >= 0) pegPower[id] = f + 1
        }
        bonusWait -= dt
        if (bonusWait <= 0f) {
            bonusWait = 4f + rng.nextFloat() * 3f
            if (bonusCount < Jp.BONUS_MAX) {
                var roll = rng.nextInt(Jp.BONUS_WEIGHTS.sum()); var kind = 0
                while (roll >= Jp.BONUS_WEIGHTS[kind]) { roll -= Jp.BONUS_WEIGHTS[kind]; kind++ }
                place(Jp.K_GREEN + kind, Jp.BONUS_LIFE, -1)
            }
        }
    }

    /** Transforme un clou ordinaire pris au hasard, à l'étage [floor] (ou n'importe où s'il est négatif) ; rend son numéro, ou -1. */
    private fun place(kind: Int, life: Float, floor: Int): Int {
        repeat(60) {
            val id = rng.nextInt(pegCount)
            if (pegKind[id] != Jp.K_NONE || pegCy[id] < Jp.PEG_TOP + Jp.GEM_TOP) return@repeat
            if (floor >= 0 && floorOf(id) != floor) return@repeat
            if (abs(pegX[id] - droppers[0].x) < Jp.GEM_AWAY) return@repeat
            pegKind[id] = kind; pegLife[id] = life
            return id
        }
        return -1
    }

    private fun touch(id: Int, b: JpBall) {
        val kind = pegKind[id]
        val x = pegX[id]; val y = pegY[id]
        pegKind[id] = Jp.K_NONE
        burst(x, y, kind, 16, 110f)
        when (kind) {
            Jp.K_GOLD -> {
                val n = pegPower[id]
                spins = min(Jp.SPINS_MAX, spins + n)
                spinsBump = .3f
                golds++
                score += Jp.PTS_GOLD * n
                pop(x, y - 10f, out.text(JpText.GAIN, n), 3)
                // Autant d'étincelles que de tirages gagnés filent vers leur compteur.
                fly(x, y, n, Jp.SPINS_X + 12f, h - Jp.CONTROLS + 24f, Jp.K_BLUE)
                effect(FX_GOLD, x, y, n)
                out.sfx(JpSfx.GOLD)
                return
            }
            Jp.K_GREEN -> { gain(Jp.GREEN_BALLS); pop(x, y - 10f, out.text(JpText.GAIN, Jp.GREEN_BALLS), 1) }
            Jp.K_BLUE -> for (side in 0..1) {
                // La bille se divise : deux de plus, offertes, qui partent de chaque côté.
                if (balls.size >= BALLS_MAX) break
                val nb = if (spare.isEmpty()) JpBall() else spare.removeAt(spare.size - 1)
                nb.x = b.x + if (side == 0) -4f else 4f; nb.y = b.y - 2f
                nb.vx = if (side == 0) -80f else 80f; nb.vy = -70f; nb.slow = 0f; nb.age = 0f
                balls.add(nb)
            }
            Jp.K_RED -> for (c in 0 until Jp.COLS) if (mult[c] < Jp.MULT_MAX) { mult[c]++; multBump[c] = .3f }
            Jp.K_VIOLET -> { doubleNext = true; pop(x, y - 10f, out.text(JpText.MULT, 2), 5) }
            Jp.K_RAINBOW -> fever = max(fever, Jp.RAINBOW_TIME)
        }
        effect(FX_BONUS, x, y, kind)
        bonuses++
        score += Jp.PTS_BONUS
        out.sfx(JpSfx.BONUS)
    }

    private fun gain(n: Int) {
        if (!demo) stock += n
        stockBump = .25f
    }

    // ── Étincelles ───────────────────────────────────────────────────────────────────────────

    private fun spark(): JpSpark? {
        if (sparks.size >= SPARKS_MAX) return null
        val p = if (spareSparks.isEmpty()) JpSpark() else spareSparks.removeAt(spareSparks.size - 1)
        sparks.add(p)
        return p
    }

    private fun burst(x: Float, y: Float, tint: Int, count: Int, speed: Float) {
        repeat(count) {
            val p = spark() ?: return
            val a = fxRng.nextFloat() * 6.2831855f; val v = speed * (.35f + fxRng.nextFloat() * .65f)
            p.x = x; p.y = y; p.vx = kotlin.math.cos(a) * v; p.vy = kotlin.math.sin(a) * v - 30f
            p.span = .35f + fxRng.nextFloat() * .35f; p.life = p.span; p.tint = tint; p.fly = false
        }
    }

    /** Des étincelles qui filent d'un point vers un autre : par défaut des billes gagnées, vers le compteur en haut à gauche. */
    private fun fly(x: Float, y: Float, count: Int, tx: Float = FLY_X, ty: Float = FLY_Y, tint: Int = Jp.K_GOLD) {
        repeat(count) { i ->
            val p = spark() ?: return
            p.sx = x + (fxRng.nextFloat() - .5f) * 30f; p.sy = y + (fxRng.nextFloat() - .5f) * 12f
            p.x = p.sx; p.y = p.sy; p.vx = (fxRng.nextFloat() - .5f) * 120f; p.vy = 0f
            p.span = .55f + i * .035f + fxRng.nextFloat() * .1f; p.life = p.span; p.tint = tint; p.fly = true; p.tx = tx; p.ty = ty
        }
    }

    private fun stepSparks(dt: Float) {
        var i = sparks.size - 1
        while (i >= 0) {
            val p = sparks[i]
            p.life -= dt
            if (p.life <= 0f) { sparks[i] = sparks[sparks.size - 1]; sparks.removeAt(sparks.size - 1); spareSparks.add(p) }
            else if (p.fly) {
                // Départ lent, arrivée rapide, avec un détour de côté qui se résorbe.
                val u = 1f - p.life / p.span; val e = u * u
                p.x = p.sx + (p.tx - p.sx) * e + p.vx * u * (1f - u)
                p.y = p.sy + (p.ty - p.sy) * e
            } else { p.vy += 260f * dt; p.x += p.vx * dt; p.y += p.vy * dt }
            i--
        }
    }

    // ── Lanceurs et billes ───────────────────────────────────────────────────────────────────

    private fun stepDroppers(dt: Float) {
        for (i in 0 until droppers.size) {
            val d = droppers[i]
            val dx = d.target - d.x; val reach = DROPPER_SPEED * dt
            d.x = if (abs(dx) <= reach) d.target else d.x + if (dx > 0f) reach else -reach
            if (d.recoil > 0f) d.recoil -= dt
            d.timer += dt
            if (d.timer < tick) continue
            if (!(feeding || holding) || (stock <= 0 && fever <= 0f)) { d.timer = tick; continue }
            d.timer = 0f
            if (fever <= 0f && !demo) stock--
            dropped++
            d.recoil = .1f
            val b = if (spare.isEmpty()) JpBall() else spare.removeAt(spare.size - 1)
            b.x = d.x + (rng.nextFloat() - .5f); b.y = Jp.DROP_Y + 9f
            b.vx = (rng.nextFloat() - .5f) * 12f; b.vy = 30f; b.slow = 0f; b.age = 0f
            balls.add(b)
            out.sfx(JpSfx.DROP)
        }
    }

    private fun stepBalls(dt: Float) {
        val hh = dt / SUBSTEPS
        repeat(SUBSTEPS) {
            var i = 0
            while (i < balls.size) {
                val b = balls[i]
                b.age += hh
                b.vy += GRAVITY * hh
                // Les billes sont lourdes : leur élan de côté s'épuise vite, ce qui garde la visée utile.
                b.vx -= b.vx * SIDE_DRAG * hh
                val v2 = b.vx * b.vx + b.vy * b.vy
                if (v2 > MAX_V * MAX_V) { val k = MAX_V / sqrt(v2); b.vx *= k; b.vy *= k }
                b.x += b.vx * hh; b.y += b.vy * hh
                if (b.x < Jp.BALL_R) { b.x = Jp.BALL_R; b.vx = abs(b.vx) * REST }
                if (b.x > Jp.W - Jp.BALL_R) { b.x = Jp.W - Jp.BALL_R; b.vx = -abs(b.vx) * REST }
                if (b.y < Jp.DROP_Y) { b.y = Jp.DROP_Y; b.vy = abs(b.vy) * REST }
                if (b.y < holesTop - 6f) { hitPegs(b); hitBumpers(b) }
                if (b.y > holesTop - 8f) {
                    for (k in 1 until Jp.COLS) {
                        val wx = k * Jp.COLW.toFloat()
                        if (b.y <= holesTop) bounce(b, wx, holesTop.toFloat(), 3f)
                        else if (abs(b.x - wx) < Jp.BALL_R + 1.5f) {
                            if (b.x < wx) { b.x = wx - Jp.BALL_R - 1.5f; b.vx = -abs(b.vx) * REST } else { b.x = wx + Jp.BALL_R + 1.5f; b.vx = abs(b.vx) * REST }
                        }
                    }
                    if (b.y >= holesTop + 14f) { land(b); recycle(i); continue }
                }
                // Une bille qui ne bouge plus est poussée : rien ne reste coincé.
                if (v2 < 60f) { b.slow += hh; if (b.slow > .5f) { b.vx = (rng.nextFloat() - .5f) * 90f; b.vy = -40f; b.slow = 0f } } else b.slow = 0f
                i++
            }
            for (a in 0 until balls.size) for (c in a + 1 until balls.size) collide(balls[a], balls[c])
        }
    }

    private fun recycle(i: Int) {
        val b = balls[i]
        balls[i] = balls[balls.size - 1]
        balls.removeAt(balls.size - 1)
        spare.add(b)
    }

    private fun hitPegs(b: JpBall) {
        for (id in 0 until pegCount) {
            val dy = b.y - pegY[id]
            if (dy > 14f || dy < -14f) continue
            val dx = b.x - pegX[id]
            if (dx > 14f || dx < -14f) continue
            val gem = pegKind[id] != Jp.K_NONE
            if (gem && dx * dx + dy * dy < (Jp.HALO_R + Jp.BALL_R) * (Jp.HALO_R + Jp.BALL_R)) { touch(id, b); continue }
            val hit = bounce(b, pegX[id], pegY[id], if (gem) Jp.GEM_R else Jp.PEG_R, pegVx[id], pegVy[id])
            if (hit < 0f) continue
            if (hit > 0f) pegFlash[id] = .12f
            if (hit > 90f && pegCool <= 0f) {
                pegCool = .045f; out.sfx(JpSfx.PEG)
                // Une étincelle de la couleur du clou.
                burst(pegX[id], pegY[id], ROW_TINT + pegBand(id), 2, 55f)
            }
        }
    }

    /** Un bumper ne rend pas l'élan de la bille : il lui en donne un, toujours le même, droit vers l'extérieur. Chaque coup le charge. */
    private fun hitBumpers(b: JpBall) {
        for (i in bumpX.indices) {
            val dx = b.x - bumpX[i]; val dy = b.y - bumpY[i]; val reach = Jp.BUMP_R + Jp.BALL_R
            val d2 = dx * dx + dy * dy
            if (d2 >= reach * reach) continue
            val d = sqrt(d2)
            val nx = if (d < .001f) 0f else dx / d; val ny = if (d < .001f) -1f else dy / d
            b.x = bumpX[i] + nx * reach; b.y = bumpY[i] + ny * reach
            b.vx = nx * BUMP_KICK + (rng.nextFloat() - .5f) * 60f; b.vy = ny * BUMP_KICK
            bumps++
            score += Jp.PTS_BUMP
            if (bumpCharge[i] < Jp.BUMP_CHARGE) { bumpCharge[i]++; if (bumpCharge[i] == Jp.BUMP_CHARGE) effect(FX_READY, bumpX[i], bumpY[i]) }
            if (bumpFlash[i] <= 0f) { out.sfx(JpSfx.BUMP); burst(b.x, b.y, Jp.K_VIOLET, 5, 90f) }
            bumpFlash[i] = .16f
        }
    }

    /** Rebond sur un obstacle rond ; rend la vitesse du choc (0 pour un simple frôlement), -1 sans contact. */
    private fun bounce(b: JpBall, cx: Float, cy: Float, cr: Float, ovx: Float = 0f, ovy: Float = 0f): Float {
        val dx = b.x - cx; val dy = b.y - cy; val reach = cr + Jp.BALL_R
        val d2 = dx * dx + dy * dy
        if (d2 >= reach * reach) return -1f
        val d = sqrt(d2)
        val nx = if (d < .001f) 0f else dx / d; val ny = if (d < .001f) -1f else dy / d
        b.x = cx + nx * reach; b.y = cy + ny * reach
        // Le choc se juge par rapport à l'obstacle : s'il avance vers la bille, il la pousse.
        val vn = (b.vx - ovx) * nx + (b.vy - ovy) * ny
        if (vn >= 0f) return 0f
        b.vx -= (1f + REST) * vn * nx; b.vy -= (1f + REST) * vn * ny
        // Un rien de hasard : sans lui, une bille posée pile sur un clou hésiterait.
        b.vx += (rng.nextFloat() - .5f) * JITTER
        return -vn
    }

    private fun collide(a: JpBall, b: JpBall) {
        val dx = a.x - b.x; val dy = a.y - b.y
        val d2 = dx * dx + dy * dy; val reach = Jp.BALL_R * 2f
        if (d2 >= reach * reach || d2 < 1e-6f) return
        val d = sqrt(d2); val nx = dx / d; val ny = dy / d
        val push = (reach - d) / 2f
        a.x += nx * push; a.y += ny * push; b.x -= nx * push; b.y -= ny * push
        val rv = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny
        if (rv >= 0f) return
        val imp = -(1f + .5f) * rv / 2f
        a.vx += imp * nx; a.vy += imp * ny; b.vx -= imp * nx; b.vy -= imp * ny
    }

    private fun land(b: JpBall) {
        val c = (b.x / Jp.COLW).toInt().coerceIn(0, Jp.COLS - 1)
        landed++
        // Sur une colonne déjà au maximum, la bille est simplement perdue : elle part en fumée.
        if (mult[c] < Jp.MULT_MAX) { mult[c]++; multBump[c] = .18f } else effect(FX_LOST, b.x, holesTop + 14f)
        out.sfx(JpSfx.HOLE)
    }

    private fun pop(x: Float, y: Float, label: String, kind: Int) {
        if (pops.size >= 24) pops.removeAt(0)
        pops.add(JpPop(x, y, label, kind))
    }

    // ═══ Les rouleaux ═════════════════════════════════════════════════════════════════════════

    private fun stepSlot(dt: Float) {
        slotT += dt
        when (slot) {
            Slot.REST -> {
                // La démonstration de l'accueil s'offre un tirage de temps en temps.
                if (demo && spins == 0 && slotT > 3f) spins = 1
                if (spins > 0 && slotT >= REST_GAP) startSpin()
            }
            Slot.SPIN -> {
                var busy = false
                for (c in 0 until Jp.COLS) if (reelT[c] > 0f) {
                    reelT[c] -= dt
                    if (reelT[c] <= 0f) { reelT[c] = 0f; reelBump[c] = .12f; out.sfx(JpSfx.REEL) } else busy = true
                }
                if (!busy) settle()
            }
            Slot.SHOW -> if (slotT >= showTime) { slot = Slot.REST; slotT = 0f; winCell.fill(false); wins.clear(); lastGain = 0 }
        }
    }

    /** Un tirage : les cinq rouleaux partent, et s'arrêtent l'un après l'autre. */
    private fun startSpin() {
        spins--; pulls++
        winCell.fill(false); wins.clear(); lastGain = 0
        for (c in 0 until Jp.COLS) { stop[c] = rng.nextInt(strips[c].size); reelT[c] = .3f + .08f * c }
        slot = Slot.SPIN; slotT = 0f
        out.sfx(JpSfx.SPIN)
    }

    /** Les rouleaux viennent de s'arrêter : le tirage paie aussitôt. */
    private fun settle() {
        val total = scan()
        lastGain = total
        val jackpot = total >= Jp.JACKPOT_AT
        if (total > 0) {
            if (doubleNext) doubleNext = false
            gain(total)
            totalWon += total
            score += total * Jp.PTS_BALL
            lines += wins.size
            biggest = max(biggest, total)
            for (w in wins) for (k in 0 until w.len)
                fly(Jp.cellX(w.c + k * w.dc) + Jp.CELL_W / 2f, slotTop + 5f + (w.r + k * w.dr) * Jp.CELL_H + Jp.CELL_H / 2f, min(4, 1 + w.gain / (4 * w.len)))
            // Un scintillement au milieu de chaque suite gagnante ; un feu d'artifice pour un gros gain ou un jackpot.
            for (w in wins) {
                val k = w.len / 2
                effect(FX_LINE, Jp.cellX(w.c + k * w.dc) + Jp.CELL_W / 2f, slotTop + 5f + (w.r + k * w.dr) * Jp.CELL_H + Jp.CELL_H / 2f, w.symbol)
            }
            if (jackpot) effect(FX_JACKPOT, Jp.W / 2f, slotTop.toFloat()) else if (total >= Jp.BIG_AT) effect(FX_BIG, Jp.W / 2f, slotTop.toFloat())
            // Une colonne qui vient de payer repart de un.
            for (c in 0 until Jp.COLS) for (r in 0 until Jp.ROWS) if (winCell[c * Jp.ROWS + r]) mult[c] = 1
            val big = total >= Jp.BIG_AT
            pop(Jp.W / 2f, slotTop - (if (big) 44f else 26f), out.text(JpText.GAIN, total), if (big) 4 else 1)
            if (jackpot) { fever = max(fever, Jp.FEVER_TIME); jackpots++; shake = max(shake, 8f); out.sfx(JpSfx.JACKPOT) }
            else if (big) { shake = max(shake, 4f); out.sfx(JpSfx.BIG) }
            else out.sfx(JpSfx.WIN)
        }
        // Le résultat reste affiché : un instant s'il n'y a rien, une seconde s'il paie, davantage pour un gros gain.
        showTime = if (total == 0) SHOW_NONE else if (jackpot) SHOW_JACKPOT else if (total >= Jp.BIG_AT) SHOW_BIG else SHOW_WIN
        slot = Slot.SHOW; slotT = 0f
    }

    /** Relève les suites gagnantes du tirage affiché : range les suites dans [wins], marque leurs cases, rend le gain total. */
    private fun scan(): Int {
        var total = 0
        wins.clear()
        winCell.fill(false)
        val factor = if (doubleNext) 2 else 1
        for (line in Jp.LINES) {
            val c0 = line[0]; val r0 = line[1]; val dc = line[2]; val dr = line[3]; val n = line[4]
            var i = 0
            while (i < n) {
                val s = symbolAt(c0 + i * dc, r0 + i * dr); var e = i + 1
                while (e < n && symbolAt(c0 + e * dc, r0 + e * dr) == s) e++
                val len = e - i
                // Trois de suite ; deux suffisent aux cerises, côte à côte.
                if (len >= (if (s == Jp.CHERRY && dr == 0) 2 else 3)) {
                    var g = 0
                    for (k in i until e) { val c = c0 + k * dc; g += Jp.VALUES[s] * mult[c]; winCell[c * Jp.ROWS + r0 + k * dr] = true }
                    g = (g * Jp.LEN_FACTOR[len - 2] * factor + Jp.PAY_DIV - 1) / Jp.PAY_DIV
                    total += g
                    wins.add(JpWin(c0 + i * dc, r0 + i * dr, dc, dr, len, s, g))
                }
                i = e
            }
        }
        return total
    }

    // ═══ Sauvegarde ═══════════════════════════════════════════════════════════════════════════

    /**
     * La partie en un texte court, pour la reprendre plus tard. Rien n'est changé à la partie en
     * cours ; ce qui est en l'air est soldé dans le texte : les billes qui tombent reviennent au
     * stock, un tirage en train de tourner est rendu. Les clous spéciaux et la fièvre ne sont pas gardés.
     */
    fun save(): String {
        val sb = StringBuilder()
        fun put(v: Int) { if (sb.isNotEmpty()) sb.append(','); sb.append(v) }
        put(SAVE_VERSION); put(stock + if (fever <= 0f) balls.size else 0); put(score); put(lines); put((time * 10f).toInt())
        put(min(Jp.SPINS_MAX, spins + if (slot == Slot.SPIN) 1 else 0))
        put(if (doubleNext) 1 else 0); put(if (feeding) 1 else 0); put((tick * 1000f).toInt())
        for (c in 0 until Jp.COLS) { put(mult[c]); put(stop[c]) }
        for (i in 0 until SAVE_BUMPERS) put(if (i < bumpCharge.size) bumpCharge[i] else 0)
        put(totalWon); put(biggest); put(pulls); put(golds); put(bonuses); put(bumps); put(bursts); put(landed); put(jackpots); put(dropped)
        return sb.toString()
    }

    /** Reprend une partie gardée par [save]. Rend faux, sans rien changer, si le texte n'en est pas une. */
    fun load(data: String): Boolean {
        val v = data.split(',').map { it.toIntOrNull() ?: return false }
        if (v.size != SAVE_SIZE || v[0] != SAVE_VERSION) return false
        var i = 1
        stock = v[i++].coerceAtLeast(0); score = v[i++].coerceAtLeast(0); lines = v[i++]; time = v[i++] / 10f
        spins = v[i++].coerceIn(0, Jp.SPINS_MAX)
        doubleNext = v[i++] != 0; feeding = v[i++] != 0; tick = v[i++] / 1000f
        for (c in 0 until Jp.COLS) { mult[c] = v[i++].coerceIn(1, Jp.MULT_MAX); stop[c] = Math.floorMod(v[i++], strips[c].size); reelT[c] = 0f }
        for (k in 0 until SAVE_BUMPERS) { val charge = v[i++]; if (k < bumpCharge.size) bumpCharge[k] = charge.coerceIn(0, Jp.BUMP_CHARGE) }
        totalWon = v[i++]; biggest = v[i++]; pulls = v[i++]; golds = v[i++]; bonuses = v[i++]; bumps = v[i++]
        bursts = v[i++]; landed = v[i++]; jackpots = v[i++]; dropped = v[i++]
        wins.clear(); winCell.fill(false); lastGain = 0
        slot = Slot.REST; slotT = 0f
        movePegs()
        return true
    }

    companion object {
        /** Le format de [save] : son numéro, le nombre de valeurs qu'il range, et le nombre de bumpers qu'il prévoit. */
        const val SAVE_VERSION = 3
        const val SAVE_BUMPERS = 6
        const val SAVE_SIZE = 35
        const val GRAVITY = 800f
        const val MAX_V = 400f
        const val REST = .2f
        const val JITTER = 10f
        const val SIDE_DRAG = 5f
        const val SUBSTEPS = 2
        const val DROPPER_SPEED = 1400f
        const val BALLS_MAX = 60
        /** L'élan que donne un bumper. */
        const val BUMP_KICK = 230f
        const val SPARKS_MAX = 220
        /**
         * Les événements d'effets que le dessin traduit : un clou doré ([fxN] : ce qu'il donne), un clou bonus ([fxN] :
         * sa sorte), un bumper qui crache ses billes, un bumper qui vient de se charger, une bille perdue, une suite
         * gagnante ([fxN] : son symbole), un gros gain, un jackpot.
         */
        const val FX_GOLD = 0
        const val FX_BONUS = 1
        const val FX_BURST = 2
        const val FX_READY = 3
        const val FX_LOST = 4
        const val FX_LINE = 5
        const val FX_BIG = 6
        const val FX_JACKPOT = 7
        const val FX_MAX = 32
        /** Vitesse des rouleaux, en symboles par seconde. */
        const val REEL_SPEED = 13f
        /** Les rouleaux soufflent ce temps-là entre deux tirages, puis affichent le résultat plus ou moins longtemps selon ce qu'il paie. */
        const val REST_GAP = .12f
        const val SHOW_NONE = .45f
        const val SHOW_WIN = 1f
        const val SHOW_BIG = 2f
        const val SHOW_JACKPOT = 3f
        const val POP_LIFE = .9f
        /** Teinte d'une étincelle de clou ordinaire : ce nombre plus la bande de couleur du clou. */
        const val ROW_TINT = 100
        /** Là où arrivent les billes gagnées : le compteur, en haut à gauche. */
        const val FLY_X = 28f
        const val FLY_Y = 14f
    }
}
