package com.Atom2Universe.app.games.jackpot

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

enum class JpSfx { PEG, DROP, HOLE, GOLD, REEL, LOCK, SPIN, WIN, BIG, JACKPOT, OVER, UI, BACK, REFILL, BONUS, CASH, BUMP }

enum class JpText {
    TITLE, PLAY, NEW_GAME, BEST, TIME, MULT, GAIN, TICK, PULL, CASH, PAUSED, RESUME, RETRY, QUIT, MENU, OVER,
    SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, HELP_TITLE, HELP_DROP, HELP_HOLES, HELP_SPIN, HELP_HOLD, HELP_BONUS,
    SCORE, STAT_LINES, STAT_BONUS, STAT_TIME, FEVER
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
    const val HALO_R = 13f
    /** Dans la bande du bas : l'interrupteur de la distribution, la réglette de cadence, puis les deux boutons (tirer, encaisser). */
    const val FEED_X = 8
    const val FEED_W = 36
    const val SLIDER_X0 = 58
    const val SLIDER_W = 94
    const val PULL_X = 166
    const val PULL_W = 84
    const val BTN_X = 262
    const val BTN_W = 86

    /** Cadence des lanceurs : de la plus lente à la plus rapide, en secondes entre deux billes. */
    const val TICK_SLOW = 2f
    const val TICK_FAST = .3f
    const val MULT_MAX = 5
    const val SPINS_MAX = 30

    const val START_STOCK = 100
    /** La jauge de la manette : tant de billes arrivées en bas donnent un tirage. */
    const val GAUGE = 10
    const val FEVER_TIME = 8f

    /** Le score : tant de points par bille encaissée, par clou spécial touché, par coup de bumper. */
    const val PTS_BALL = 10
    const val PTS_GOLD = 25
    const val PTS_BONUS = 50
    const val PTS_BUMP = 5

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
    const val GOLD_LIFE = 15f
    const val BONUS_LIFE = 9f
    const val BONUS_MAX = 2
    const val GREEN_BALLS = 10
    const val RAINBOW_TIME = 5f
    /** Les clous spéciaux n'apparaissent pas tout en haut du plateau : ce serait donné. */
    const val GEM_TOP = 50f

    /** Les cinq lignes gagnantes : le rang lu dans chaque colonne. */
    val LINES = arrayOf(intArrayOf(0, 0, 0, 0, 0), intArrayOf(1, 1, 1, 1, 1), intArrayOf(2, 2, 2, 2, 2), intArrayOf(0, 1, 2, 1, 0), intArrayOf(2, 1, 0, 1, 2))
    /** Ce que rapporte une suite de 3, 4 ou 5 symboles, en multiple de sa valeur. */
    val LEN_FACTOR = intArrayOf(1, 2, 3)

    /** Les sept symboles : leur valeur et leur nombre sur chaque rouleau de vingt. */
    val VALUES = intArrayOf(1, 1, 1, 2, 2, 3, 5)
    val COUNTS = intArrayOf(4, 4, 3, 3, 2, 2, 2)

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
class JpWin(val line: Int, val from: Int, val len: Int, val symbol: Int, val gain: Int)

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
 * Une partie. En haut, des billes tombent toutes seules entre les clous, depuis un lanceur que le
 * joueur déplace. Un clou doré se promène : le toucher donne des tirages. Des clous de couleur
 * passent quelques secondes : ce sont des bonus. En bas, cinq rouleaux : une bille qui finit sa
 * chute au-dessus d'un rouleau augmente son multiplicateur.
 *
 * La machine garde son tirage : on bloque les colonnes qu'on veut, chaque coup de manette coûte un
 * tirage et relance les autres, autant de fois qu'on veut. Encaisser paie ce qui est affiché et
 * remet tout à zéro. Rien ne presse la partie : elle dure tant qu'il reste des billes, des tirages
 * ou de quoi encaisser.
 *
 * Rien ici ne dépend d'Android : la partie se joue aussi bien dans un test.
 */
class JpWorld(height: Int, private val out: JpOut, seed: Int, val demo: Boolean = false) {
    /** Les rouleaux attendent ([REST]), tournent ([SPIN]) ou paient ([PAY]). */
    enum class Slot { REST, SPIN, PAY }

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
    /** Les bumpers : de gros champignons de flipper qui renvoient la bille d'un coup sec. */
    val bumpX = plan.bx.toFloatArray()
    val bumpY = plan.by.toFloatArray()
    val bumpFlash = FloatArray(bumpX.size)
    /** Hauteur des rails où glissent des rangs de clous, pour le dessin. */
    val rails = plan.rails.toFloatArray()

    private val rng = Random(seed)
    /** Les étincelles ont leur propre hasard : elles ne changent rien au déroulement de la partie. */
    private val fxRng = Random(seed + 77)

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

    // Clous spéciaux.
    var goldId = -1; private set
    private var goldWait = .6f
    private var bonusWait = 4f
    /** Le prochain encaissement compte double (clou violet). */
    var doubleNext = false; private set

    // Rouleaux.
    val strips = Array(Jp.COLS) { c -> buildStrip(c) }
    val stop = IntArray(Jp.COLS)
    val reelT = FloatArray(Jp.COLS)
    val reelBump = FloatArray(Jp.COLS)
    val locked = BooleanArray(Jp.COLS)
    val mult = IntArray(Jp.COLS) { 1 }
    val multBump = FloatArray(Jp.COLS)
    var slot = Slot.REST; private set
    var slotT = 0f; private set
    /** Tirages en réserve : chaque coup de manette en coûte un. */
    var spins = 0; private set
    /** La jauge de la manette : chaque bille arrivée en bas la remplit d'un cran ; pleine, elle donne un tirage. */
    var gauge = 0; private set
    var gaugeBump = 0f; private set
    /**
     * Les billes mises de côté : celles qui sont arrivées au-dessus d'un rouleau déjà à son
     * multiplicateur maximum, et n'ont donc servi à rien. Le prochain encaissement les rend.
     */
    var refund = 0; private set
    /** Le tirage affiché a déjà été encaissé (ou la partie commence) : il ne vaut plus rien, rien ne se bloque. */
    var spent = true; private set
    val wins = ArrayList<JpWin>()
    var payIndex = -1; private set
    var payT = 0f; private set
    /** Cases qui gagnent : toutes tant qu'on choisit, celles de la suite en cours au paiement. */
    val winCell = BooleanArray(Jp.COLS * Jp.ROWS)
    /** Ce que rapporterait l'encaissement maintenant, multiplicateurs compris. */
    var potential = 0; private set

    // Bilan.
    var score = 0; private set
    /** Nombre de lignes encaissées. */
    var lines = 0; private set
    var totalWon = 0; private set
    /** Le plus gros encaissement. */
    var biggest = 0; private set
    var pulls = 0; private set
    var cashes = 0; private set
    var golds = 0; private set
    var bonuses = 0; private set
    var dropped = 0; private set
    var jackpots = 0; private set
    var bumps = 0; private set
    /** Billes arrivées en bas, et tirages que la jauge a donnés. */
    var landed = 0; private set
    var refills = 0; private set
    /** Billes rendues par les encaissements. */
    var refunded = 0; private set
    private var cashTotal = 0

    init {
        for (c in 0 until Jp.COLS) stop[c] = rng.nextInt(strips[c].size)
        if (demo) { stock = 9999; tick = .45f }
        movePegs()
    }

    /** Tirages offerts par le clou doré : deux quand il est posé sur un clou qui bouge. */
    fun goldReward(id: Int) = if (pegMode[id] != JpPlan.FIXED) 2 else 1
    /** La bande de couleur d'un clou, d'après sa hauteur. */
    fun pegBand(id: Int) = ((pegCy[id] - Jp.PEG_TOP) / Jp.PEG_DY).toInt().coerceAtLeast(0)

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
    /** On peut tirer la manette : il reste un tirage et au moins une colonne libre. */
    val canPull: Boolean get() = slot == Slot.REST && spins > 0 && (spent || locked.any { !it })
    /** Il y a de quoi encaisser : un tirage qui gagne, ou des billes mises de côté à reprendre. */
    val canCash: Boolean get() = slot == Slot.REST && ((!spent && potential > 0) || refund > 0)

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

    /** Bloque ou libère une colonne du tirage affiché. */
    fun toggleLock(c: Int) {
        if (slot != Slot.REST || spent || c !in 0 until Jp.COLS) return
        locked[c] = !locked[c]
        out.sfx(JpSfx.LOCK)
    }

    /** Un coup de manette : coûte un tirage et relance les colonnes libres. */
    fun pull() {
        if (!canPull) return
        if (spent) locked.fill(false)
        var k = 0
        for (c in 0 until Jp.COLS) if (!locked[c]) { stop[c] = rng.nextInt(strips[c].size); reelT[c] = .35f + .12f * k++ }
        spins--; pulls++
        spent = false
        slot = Slot.SPIN; slotT = 0f; potential = 0
        winCell.fill(false)
        out.sfx(JpSfx.SPIN)
    }

    /** Encaisse ce qui est affiché, puis remet tout à zéro : multiplicateurs, blocages, tirage. */
    fun cash() {
        if (!canCash) return
        // Un tirage déjà encaissé ne paie plus : il ne reste alors que les billes mises de côté.
        if (spent) { wins.clear(); potential = 0 } else potential = scan(true)
        cashTotal = potential + refund
        winCell.fill(false); locked.fill(false)
        slot = Slot.PAY; slotT = 0f; payT = 0f; payIndex = -1
        cashes++
        biggest = max(biggest, potential)
        if (doubleNext && potential > 0) doubleNext = false
        if (refund > 0) {
            // Les billes mises de côté reviennent tout de suite, depuis les cases où elles étaient tombées.
            gain(refund)
            fly(Jp.W / 2f, holesTop + 12f, min(10, refund))
            refunded += refund
            refund = 0
        }
        pop(Jp.W / 2f, slotTop - 44f, out.text(JpText.GAIN, cashTotal), 4)
        shake = max(shake, if (cashTotal >= 150) 7f else if (cashTotal >= 40) 4f else 0f)
        out.sfx(JpSfx.CASH)
    }

    // ═══ Le temps qui passe ═══════════════════════════════════════════════════════════════════

    fun step(dt: Float) {
        var n = pops.size - 1
        while (n >= 0) { val p = pops[n]; p.age += dt; if (p.age > (if (p.kind == 4) POP_LIFE * 1.6f else POP_LIFE)) pops.removeAt(n); n-- }
        stepSparks(dt)
        for (i in pegFlash.indices) if (pegFlash[i] > 0f) pegFlash[i] -= dt
        for (i in bumpFlash.indices) if (bumpFlash[i] > 0f) bumpFlash[i] -= dt
        for (c in 0 until Jp.COLS) { if (multBump[c] > 0f) multBump[c] -= dt; if (reelBump[c] > 0f) reelBump[c] -= dt }
        if (stockBump > 0f) stockBump -= dt
        if (gaugeBump > 0f) gaugeBump -= dt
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
        // Plus rien à lancer, plus rien à tirer ni à encaisser : c'est fini.
        if (!demo && stock == 0 && balls.isEmpty() && slot == Slot.REST && spins == 0 && !canCash && fever <= 0f) { over = true; out.sfx(JpSfx.OVER) }
    }

    // ── Clous spéciaux ───────────────────────────────────────────────────────────────────────

    private fun stepGems(dt: Float) {
        var bonusCount = 0
        for (id in pegKind.indices) {
            if (pegKind[id] == Jp.K_NONE) continue
            pegLife[id] -= dt
            // Un clou spécial que personne n'a touché redevient ordinaire ; le doré repart ailleurs.
            if (pegLife[id] <= 0f) { if (id == goldId) { goldId = -1; goldWait = .2f }; pegKind[id] = Jp.K_NONE }
            else if (pegKind[id] != Jp.K_GOLD) bonusCount++
        }
        if (goldId < 0) { goldWait -= dt; if (goldWait <= 0f) { goldId = place(Jp.K_GOLD, Jp.GOLD_LIFE) } }
        bonusWait -= dt
        if (bonusWait <= 0f) {
            bonusWait = 4f + rng.nextFloat() * 3f
            if (bonusCount < Jp.BONUS_MAX) {
                var roll = rng.nextInt(Jp.BONUS_WEIGHTS.sum()); var kind = 0
                while (roll >= Jp.BONUS_WEIGHTS[kind]) { roll -= Jp.BONUS_WEIGHTS[kind]; kind++ }
                place(Jp.K_GREEN + kind, Jp.BONUS_LIFE)
            }
        }
    }

    /** Transforme un clou ordinaire pris au hasard ; rend son numéro, ou -1 si aucun n'était libre. */
    private fun place(kind: Int, life: Float): Int {
        val mobile = rng.nextInt(3) == 0
        repeat(40) {
            val id = rng.nextInt(pegCount)
            // Le doré aime les clous qui bougent : une fois sur trois, il n'en veut pas d'autre.
            if (kind == Jp.K_GOLD && mobile && pegMode[id] == JpPlan.FIXED) return@repeat
            if (pegKind[id] == Jp.K_NONE && pegCy[id] >= Jp.PEG_TOP + Jp.GEM_TOP) { pegKind[id] = kind; pegLife[id] = life; return id }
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
                val n = goldReward(id)
                spins = min(Jp.SPINS_MAX, spins + n)
                golds++
                score += Jp.PTS_GOLD
                goldId = -1; goldWait = GOLD_PAUSE
                pop(x, y - 10f, out.text(JpText.GAIN, n), 3)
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
            if (gem) { touch(id, b); continue }
            if (hit > 0f) pegFlash[id] = .12f
            if (hit > 90f && pegCool <= 0f) {
                pegCool = .045f; out.sfx(JpSfx.PEG)
                // Une étincelle de la couleur du clou.
                burst(pegX[id], pegY[id], ROW_TINT + pegBand(id), 2, 55f)
            }
        }
    }

    /** Un bumper ne rend pas l'élan de la bille : il lui en donne un, toujours le même, droit vers l'extérieur. */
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
        if (mult[c] < Jp.MULT_MAX) { mult[c]++; multBump[c] = .18f }
        else {
            // Colonne déjà au maximum : la bille est mise de côté, et file vers le bouton qui la rendra.
            refund++
            fly(c * Jp.COLW + Jp.COLW / 2f, holesTop + 12f, 1, Jp.BTN_X + Jp.BTN_W / 2f, h - Jp.CONTROLS + 23f)
        }
        out.sfx(JpSfx.HOLE)
        // Chaque bille arrivée compte pour la jauge : une étincelle file de la case vers la manette.
        landed++
        fly(c * Jp.COLW + Jp.COLW / 2f, holesTop + 12f, 1, Jp.PULL_X + Jp.PULL_W / 2f, h - Jp.CONTROLS + 28f, Jp.K_BLUE)
        if (++gauge >= Jp.GAUGE) {
            gauge = 0
            spins = min(Jp.SPINS_MAX, spins + 1)
            refills++
            gaugeBump = .4f
            out.sfx(JpSfx.REFILL)
        }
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
                if (!spent) potential = scan(false)
                // La démonstration de l'accueil joue toute seule.
                if (demo) {
                    if (spins == 0 && slotT > 3f) spins = 1
                    if (canCash && slotT > 1.2f) cash() else if (canPull && slotT > .8f) pull()
                }
            }
            Slot.SPIN -> {
                var busy = false
                for (c in 0 until Jp.COLS) if (reelT[c] > 0f) {
                    reelT[c] -= dt
                    if (reelT[c] <= 0f) { reelT[c] = 0f; reelBump[c] = .12f; out.sfx(JpSfx.REEL) } else busy = true
                }
                if (!busy) { slot = Slot.REST; slotT = 0f; potential = scan(false) }
            }
            Slot.PAY -> {
                payT += dt
                val idx = (payT / WIN_SHOW).toInt()
                if (idx < wins.size) { if (idx != payIndex) { payIndex = idx; award(wins[idx]) } }
                else if (payT >= wins.size * WIN_SHOW + .3f) endPay()
            }
        }
    }

    /** Relève les suites gagnantes. Marque leurs cases, et les range dans [wins] si [collect]. */
    private fun scan(collect: Boolean): Int {
        var total = 0
        if (collect) wins.clear()
        winCell.fill(false)
        val factor = if (doubleNext) 2 else 1
        for (li in Jp.LINES.indices) {
            val line = Jp.LINES[li]
            var c = 0
            while (c < Jp.COLS) {
                val s = symbolAt(c, line[c]); var e = c
                while (e + 1 < Jp.COLS && symbolAt(e + 1, line[e + 1]) == s) e++
                val len = e - c + 1
                if (len >= 3) {
                    var g = 0
                    for (k in c..e) { g += Jp.VALUES[s] * mult[k]; winCell[k * Jp.ROWS + line[k]] = true }
                    g *= Jp.LEN_FACTOR[len - 3] * factor
                    total += g
                    if (collect) wins.add(JpWin(li, c, len, s, g))
                }
                c = e + 1
            }
        }
        return total
    }

    private fun award(w: JpWin) {
        gain(w.gain)
        totalWon += w.gain
        score += w.gain * Jp.PTS_BALL
        lines++
        winCell.fill(false)
        val line = Jp.LINES[w.line]
        for (k in w.from until w.from + w.len) {
            winCell[k * Jp.ROWS + line[k]] = true
            fly(Jp.cellX(k) + Jp.CELL_W / 2f, slotTop + 5f + line[k] * Jp.CELL_H + Jp.CELL_H / 2f, min(6, 1 + w.gain / (4 * w.len)))
        }
        val mid = w.from + w.len / 2
        pop(Jp.cellX(mid) + Jp.CELL_W / 2f, slotTop - 2f + line[mid] * Jp.CELL_H, out.text(JpText.GAIN, w.gain), 1)
        if (w.len == Jp.COLS) { fever = max(fever, Jp.FEVER_TIME); jackpots++; shake = max(shake, 8f); out.sfx(JpSfx.JACKPOT) }
        else out.sfx(if (w.gain >= 30) JpSfx.BIG else JpSfx.WIN)
    }

    private fun endPay() {
        mult.fill(1); locked.fill(false); winCell.fill(false); wins.clear()
        slot = Slot.REST; slotT = 0f; payIndex = -1; potential = 0
        spent = true
    }

    // ═══ Sauvegarde ═══════════════════════════════════════════════════════════════════════════

    /**
     * La partie en un texte court, pour la reprendre plus tard. Rien n'est changé à la partie en
     * cours ; ce qui est en l'air est soldé dans le texte : les billes qui tombent reviennent au
     * stock, un paiement en cours est versé en entier. Les clous spéciaux et la fièvre ne sont pas gardés.
     */
    fun save(): String {
        var stockNow = stock + if (fever <= 0f) balls.size else 0
        var scoreNow = score; var linesNow = lines; var wonNow = totalWon
        val paying = slot == Slot.PAY
        if (paying) for (i in payIndex + 1 until wins.size) { val g = wins[i].gain; stockNow += g; wonNow += g; scoreNow += g * Jp.PTS_BALL; linesNow++ }
        val sb = StringBuilder()
        fun put(v: Int) { if (sb.isNotEmpty()) sb.append(','); sb.append(v) }
        put(SAVE_VERSION); put(stockNow); put(scoreNow); put(linesNow); put((time * 10f).toInt()); put(spins); put(gauge); put(refund)
        put(if (spent || paying) 1 else 0); put(if (doubleNext) 1 else 0); put(if (feeding) 1 else 0); put((tick * 1000f).toInt())
        // Un paiement en cours aura remis les multiplicateurs à un et libéré les colonnes.
        for (c in 0 until Jp.COLS) { put(if (paying) 1 else mult[c]); put(stop[c]); put(if (!paying && locked[c]) 1 else 0) }
        put(wonNow); put(biggest); put(pulls); put(cashes); put(golds); put(bonuses); put(bumps); put(landed); put(refills); put(refunded); put(jackpots); put(dropped)
        return sb.toString()
    }

    /** Reprend une partie gardée par [save]. Rend faux, sans rien changer, si le texte n'en est pas une. */
    fun load(data: String): Boolean {
        val v = data.split(',').map { it.toIntOrNull() ?: return false }
        if (v.size != SAVE_SIZE || v[0] != SAVE_VERSION) return false
        var i = 1
        stock = v[i++].coerceAtLeast(0); score = v[i++].coerceAtLeast(0); lines = v[i++]; time = v[i++] / 10f
        spins = v[i++].coerceIn(0, Jp.SPINS_MAX); gauge = v[i++].coerceIn(0, Jp.GAUGE - 1); refund = v[i++].coerceAtLeast(0)
        spent = v[i++] != 0; doubleNext = v[i++] != 0; feeding = v[i++] != 0; tick = v[i++] / 1000f
        for (c in 0 until Jp.COLS) { mult[c] = v[i++].coerceIn(1, Jp.MULT_MAX); stop[c] = Math.floorMod(v[i++], strips[c].size); locked[c] = v[i++] != 0 && !spent }
        totalWon = v[i++]; biggest = v[i++]; pulls = v[i++]; cashes = v[i++]; golds = v[i++]; bonuses = v[i++]
        bumps = v[i++]; landed = v[i++]; refills = v[i++]; refunded = v[i++]; jackpots = v[i++]; dropped = v[i++]
        for (c in 0 until Jp.COLS) reelT[c] = 0f
        wins.clear(); payIndex = -1
        slot = Slot.REST; slotT = 0f
        potential = if (spent) 0 else scan(false)
        if (spent) winCell.fill(false)
        movePegs()
        return true
    }

    companion object {
        /** Le format de [save] : son numéro, et le nombre de valeurs qu'il range. */
        const val SAVE_VERSION = 1
        const val SAVE_SIZE = 39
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
        /** Après une touche, le clou doré se fait attendre un instant. */
        const val GOLD_PAUSE = 1.2f
        const val SPARKS_MAX = 220
        /** Vitesse des rouleaux, en symboles par seconde. */
        const val REEL_SPEED = 13f
        const val WIN_SHOW = .4f
        const val POP_LIFE = .9f
        /** Teinte d'une étincelle de clou ordinaire : ce nombre plus le rang du clou. */
        const val ROW_TINT = 100
        /** Là où arrivent les billes gagnées : le compteur, en haut à gauche. */
        const val FLY_X = 28f
        const val FLY_Y = 14f
    }
}
