package com.Atom2Universe.app.games.roguelike

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import com.Atom2Universe.app.R
import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.games.spacefight.SfSprite
import com.Atom2Universe.app.games.survivor.SvBody
import com.Atom2Universe.app.games.survivor.SvPose
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * L'écran de combat façon FF / Pokémon : les ennemis à gauche, le héros à droite, les actions
 * en dessous — six boutons (l'attaque à l'arme, le Spécial de l'archétype, quatre reliques).
 * Il mesure les gestes en rythme et les transmet au [Combat] :
 *  - pendant sa propre attaque, un glisser quand le curseur traverse la zone dorée ;
 *  - pendant l'attaque d'un ennemi, une touche au moment où l'anneau se referme.
 * Depuis la refonte du 19/11/2026, tout est dessiné en pixel art dans l'écran virtuel de
 * [DgView] ; les règles et le déroulement des tours n'ont pas changé, seuls les temps morts
 * entre deux actions ont été raccourcis.
 */
internal class CombatView @JvmOverloads constructor(
    ctx: Context, attrs: AttributeSet? = null
) : DgView(ctx, attrs) {

    var onFinished:   (() -> Unit)? = null
    var onOutcomeShown: (() -> Unit)? = null
    var onStrike:     ((crit: Boolean) -> Unit)? = null
    var onEnemyDied:  (() -> Unit)? = null
    var onHeroHit:    (() -> Unit)? = null
    var onParry:      ((perfect: Boolean) -> Unit)? = null

    private var combat: Combat? = null

    companion object {
        private const val INTRO_MS   = 450L
        private const val HIT_MS     = 380L
        private const val STATUS_MS  = 420L
        private const val PAUSE_MS   = 250L
        private const val IMPACT_MS  = 340L
        private const val FLOAT_MS   = 850L

        // Zone de la frappe, en fraction de la barre
        private const val STRIKE_CENTER  = 0.72f

        // Les gestes de reliques. Tous les temps sont
        // allongés par l'aide au timing, comme la barre de frappe.
        /** Aucun geste ne dure plus que ça : passé ce délai, c'est raté. */
        private const val GESTURE_LIMIT_MS = 4000f
        /** Foudre : la jauge est pleine à 3 fois la distance héros → cible dessinée. */
        private const val DRAW_FULL_FACTOR = 3f
        /** Feu : la flamme met ce temps à remplir la jauge (la zone tombe vers 1,1 s) ; un coup de doigt de 30 dp la lance. */
        private const val CHARGE_FILL_MS = 1500f
        private const val CHARGE_FLICK_DP = 30f
        /** Glace : le givre met ce temps à remplir la jauge, doigt immobile à 14 dp près. */
        private const val FREEZE_FILL_MS = 1800f
        private const val FREEZE_STILL_DP = 14f
        /** Poison : une dose, ce que la jauge perd par ms, la durée du geste et son échauffement. */
        private const val DOSE_BUMP = .11f
        private const val DOSE_DRAIN_PER_MS = .00042f
        private const val DOSE_MS = 2400f
        private const val DOSE_WARMUP_MS = 800f
        /** Éclairs errants : un tour de cadran, trois zones, chacune de 120 à 270° plus loin que la précédente. */
        private const val DIAL_TURN_MS = 1600f
        private const val DIAL_FIRST_REACTION_MS = 1000f
        private const val DIAL_MIN_GAP = 120f
        private const val DIAL_MAX_GAP = 270f

        // Couleurs des états du grimoire (celles des éléments sont dans elementColor)
        private val FRACTURED_COLOR = SfPal.of('s')
        private val WEAKENED_COLOR  = SfPal.PALE
        private val BLINDED_COLOR   = SfPal.GREY
        private val MARKED_COLOR    = SfPal.YELLOW
        private val RAGE_COLOR      = SfPal.FLAME
        private val EMPOWERED_COLOR = SfPal.ORANGE
        private val BLEED_COLOR     = SfPal.RED
        private val CHARMED_COLOR   = SfPal.PINK
        private val BARRIER_COLOR   = SfPal.SKY
        private val STONESKIN_COLOR = SfPal.PALE
        private val SLOWED_COLOR    = SfPal.VIOLET
        private val HASTE_COLOR     = SfPal.AQUA
        private val HOURGLASS_COLOR = SfPal.YELLOW
        private val PUPPET_COLOR    = SfPal.AQUA
        private val ROLL_COLOR      = SfPal.LIME

        /** Le côté de l'image de travail où un personnage est dessiné avant d'être fondu dans la scène. */
        private const val STAGE = 240
        private const val STAGE_FOOT = 200
        private const val ORDER_H = 30
        /** Le plus de doubles ou de pantins qu'on place. */
        private const val COMPANIONS = 8
        /** Sous un ennemi : sa barre de vie et une rangée d'états. */
        private const val ENEMY_HUD = 26f
    }

    private enum class Stage { INTRO, CHOOSE, STRIKE_TIMING, PLAYER_APPROACH, PLAYER_HIT, HERO_STATUS, ENEMY_STATUS, ENEMY_PAUSE, ENEMY_WINDUP, ENEMY_IMPACT, END_PANEL }
    private sealed class Action { object Attack : Action(); object Deadly : Action(); data class Cast(val relic: Relic) : Action() }

    private var stage = Stage.INTRO
    val isOutcomeShown: Boolean get() = stage == Stage.END_PANEL
    private var stageStart = 0L
    /** Heure de la mise en pause (appel, Accueil, volet des notifications) ; 0 : le combat s'écoule. */
    private var pausedAt = 0L
    /** L'horloge du combat : elle s'arrête pendant la pause, élan ennemi et barre de frappe compris. */
    private fun now() = if (pausedAt != 0L) pausedAt else SystemClock.uptimeMillis()
    /** Change à chaque étape : ce qui se calcule d'après l'état du combat (barre d'ordre) est refait. */
    private var stateVersion = 0
    private var target = 0
    private var pendingAction: Action? = null
    private var visualAction: Action? = null
    private var strikeTiming = Timing.MISS
    private val approachMs get() = if (visualAction is Action.Cast) 380f else 160f
    /** Vagabond : le geste du premier coup de l'Enchaînement, en attendant celui du second. */
    private var chainFirst: Timing? = null
    private val attackers = ArrayDeque<Int>()
    private var attacker = -1
    private var parry: Timing? = null
    /** Le Sablier : l'élan de cette attaque est plus lent, et les fenêtres de parade plus larges. */
    private var windupScale = 1f
    private fun strikeMs() = CombatTiming.strikeMs(combat?.hero)
    private fun strikeGood() = CombatTiming.strikeGood(combat?.hero)
    private fun strikePerfect() = CombatTiming.strikePerfect(combat?.hero)
    private fun windupMs() = (CombatTiming.windupMs(combat?.hero) * windupScale).toLong()
    /** Les ennemis touchés par la dernière action : ils tremblent, et ceux qui meurent s'effacent. */
    private var hitTargets = emptySet<Int>()
    private var spellTargets = emptyList<Int>()

    private data class Floater(val text: String, val x: Float, val y: Float, val color: Int, val big: Boolean, val start: Long)
    private val floaters = mutableListOf<Floater>()
    private var banner: String? = null
    private var bannerColor = Color.WHITE
    private var bannerStart = 0L

    // ── Géométrie (pixels du jeu) ───────────────────────────────────────────────
    /** Un seuil de geste se pense en dp : c'est le nombre de pixels du jeu par dp. */
    private val density get() = dp
    /** Interligne des textes qui s'envolent, en pixels du jeu. */
    private val sp = .5f

    /** PV, dégâts, soins, or : abrégés au-delà de 100 000 (« 290k »). */
    private fun num(v: Int) = DungeonNumbers.format(context, v)
    /** La boîte de chaque ennemi au repos : ses pieds sont au milieu du bord bas. */
    private val enemyRects = mutableListOf<RectF>()
    private var heroRect = RectF()
    private var sceneTop = ORDER_H
    private var sceneBottom = 0
    /** La ligne d'horizon : le sol commence là. */
    private var floorY = 0
    /** Écran plus large que haut : la scène sur toute la largeur, les boutons en une rangée dessous. */
    private var landscape = false
    private var hintX = 0
    private var hintY = 0
    private var hintRoom = 1
    private var hpBarY = 0
    private var ringX = 0f
    private var ringY = 0f
    private var ringInner = 24f
    /** La mise en scène : les zones de la scène, puis qui se tient où (voir [DgFormation]). */
    private var formation: DgFormation.Stage? = null
    /** La barre de frappe couchée (glisser vers le haut ou le bas) et debout (vers la gauche ou la droite). */
    private var strikeUpright = RectF()
    /** Les pieds au repos des doubles et des pantins (NaN : absent), et de quoi ils sont encore décalés. */
    private val mirrorX = FloatArray(COMPANIONS) { Float.NaN }
    private val mirrorY = FloatArray(COMPANIONS)
    private val puppetX = FloatArray(COMPANIONS) { Float.NaN }
    private val puppetY = FloatArray(COMPANIONS)
    private val mirrorShift = FloatArray(COMPANIONS * 2)
    private val puppetShift = FloatArray(COMPANIONS * 2)
    private val heroShift = FloatArray(2)
    private var allyKey = -1
    private var attackBtn = RectF()
    private val relicBtns = Array(Hero.RELIC_SLOTS) { RectF() }
    private var specialBtn = RectF()
    private var strikeBar = RectF()
    /**
     * Le coût de l'action que le doigt touche (ou qu'on est en train de jouer) : la barre
     * d'ordre montre alors où tomberait le prochain tour du héros. Null : aucune action visée.
     */
    private var previewCost: Double? = null
    private enum class SwipeDirection(val dx: Int, val dy: Int) { UP(0, -1), DOWN(0, 1), LEFT(-1, 0), RIGHT(1, 0) }
    private var swipeDirection = SwipeDirection.UP
    /** Attaque spéciale en deux glissers d'affilée ; [swipeFirst] : note du premier. */
    private var doubleSwipe = false
    private var swipeFirst: Timing? = null
    /** Le geste de la relique qu'on lance ; null, c'est la barre de frappe. */
    private var relicGesture: TouchGesture? = null
    /** Le chemin de l'éclair du dernier dessin, en pixels du jeu, du héros à la cible. */
    private var boltPath = FloatArray(0)
    private var boltCount = 0
    private var boltTiming = Timing.MISS

    private var puppetAttackTargets = emptyList<Int>()
    private var commandedPuppetAttack = false
    private var visualPuppetTarget = -1
    private var brokenMirror = -1
    private var heroHurtImpact = false
    private var puppetHpBeforeImpact = emptyList<Int>()

    // ── Démarrage ───────────────────────────────────────────────────────────────

    @Suppress("UNUSED_PARAMETER")
    fun start(c: Combat, heroSprite: String) {
        combat = c
        puppetAttackTargets = emptyList()
        commandedPuppetAttack = false
        visualPuppetTarget = -1
        brokenMirror = -1
        heroHurtImpact = false
        puppetHpBeforeImpact = emptyList()
        visualAction = null
        spellTargets = emptyList()
        strikeTiming = Timing.MISS
        target = c.aliveIndices().firstOrNull() ?: 0
        attackers.clear(); attacker = -1; parry = null; pendingAction = null; chainFirst = null; hitTargets = emptySet(); previewCost = null
        relicGesture = null; boltCount = 0
        floaters.clear(); banner = null
        particles.clear(); rings.clear()
        heroLook = null
        layoutRects()
        enter(Stage.INTRO)
    }

    private fun enter(s: Stage) {
        val newOutcome = s == Stage.END_PANEL && stage != Stage.END_PANEL
        stage = s
        stageStart = now()
        stateVersion++
        if (newOutcome) onOutcomeShown?.invoke()
        if (s == Stage.STRIKE_TIMING) {
            swipeDirection = SwipeDirection.entries.random()
            val relic = (pendingAction as? Action.Cast)?.relic
            relicGesture = relic?.let { buildRelicGesture(it) }
        } else relicGesture = null
        postInvalidateOnAnimation()
    }

    private fun elapsed() = now() - stageStart

    private fun showBanner(text: String, color: Int) {
        banner = text; bannerColor = color; bannerStart = now()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        updatePause(hasWindowFocus, windowVisibility == VISIBLE)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updatePause(hasWindowFocus(), visibility == VISIBLE)
    }

    /** Fenêtre cachée ou sans la main : le combat s'arrête, puis reprend là où il en était. */
    private fun updatePause(focused: Boolean, visible: Boolean) {
        if (!focused || !visible) {
            if (pausedAt == 0L) pausedAt = SystemClock.uptimeMillis()
            return
        }
        if (pausedAt == 0L) return
        val pause = SystemClock.uptimeMillis() - pausedAt
        pausedAt = 0L
        // Tout ce qui est daté glisse de la durée de la pause
        stageStart += pause
        bannerStart += pause
        lastFrame += pause
        for (i in floaters.indices) floaters[i] = floaters[i].let { it.copy(start = it.start + pause) }
        postInvalidateOnAnimation()
    }

    override fun resized() = layoutRects()

    /** L'échelle d'un ennemi : un chef est plus grand que sa garde. */
    private fun enemyScale(c: Combat, i: Int) = if (c.enemies[i].isBoss) 3 else 2

    private fun enemyBody(c: Combat, i: Int): SvBody = art.body(c.enemies[i].type, enemyScale(c, i))

    private fun layoutRects() {
        val c = combat ?: return
        val w = vw.toFloat(); val h = vh
        landscape = vw > vh
        val m = 4
        val bh = if (landscape) 44 else 46
        val panelH = if (landscape) bh + 2 * m + 28 else 2 * bh + 3 * m + 40
        sceneTop = ORDER_H
        sceneBottom = h - panelH
        // Une scène par type de combat : les ennemis à gauche selon leur nombre, le héros et ses
        // compagnons à droite, et les jauges dans leur zone à elles, où personne ne se tient.
        val st = DgFormation.Stage(vw, sceneTop, sceneBottom, landscape)
        formation = st
        floorY = st.floorY
        val types = c.enemies.map { it.type }
        val bodies = c.enemies.indices.map { enemyBody(c, it) }
        val spots = DgFormation.enemies(st, bodies.map { DgFormation.Size(maxOf(it.halfWidth + 4f, 25f), maxOf(art.height(it), 30f), ENEMY_HUD) },
            c.enemies.indices.firstOrNull { Encounters.isBoss(types, it) })
        enemyRects.clear()
        for (i in c.enemies.indices) {
            val half = maxOf(bodies[i].halfWidth + 4f, 20f)
            enemyRects += RectF(spots[i].x - half, spots[i].y - maxOf(art.height(bodies[i]), 30f), spots[i].x + half, spots[i].y)
        }
        mirrorX.fill(Float.NaN); puppetX.fill(Float.NaN)
        allyKey = -1
        placeAllies(c, false)

        if (landscape) {
            // Une rangée : Attaque, Spécial, puis les quatre reliques.
            val cellW = (w - 7 * m) / 6f
            val top = (h - m - bh).toFloat()
            fun cell(col: Int) = RectF(m + col * (cellW + m), top, m + col * (cellW + m) + cellW, top + bh)
            attackBtn = cell(0)
            specialBtn = cell(1)
            for (i in relicBtns.indices) relicBtns[i] = cell(2 + i)
            hpBarY = sceneBottom + 3
            hintX = vw / 2; hintY = sceneBottom + 16; hintRoom = vw - 2 * m
        } else {
            // Grille 3 × 2 : l'attaque et le Spécial à gauche, les quatre reliques à droite
            val cellW = (w - 4 * m) / 3f
            val row2 = (h - m - bh).toFloat(); val row1 = row2 - m - bh
            fun cell(col: Int, top: Float) = RectF(m + col * (cellW + m), top, m + col * (cellW + m) + cellW, top + bh)
            attackBtn    = cell(0, row1)
            specialBtn   = cell(0, row2)
            relicBtns[0] = cell(1, row1)
            relicBtns[1] = cell(2, row1)
            relicBtns[2] = cell(1, row2)
            relicBtns[3] = cell(2, row2)
            hpBarY = sceneBottom + 3
            hintX = vw / 2; hintY = sceneBottom + 17; hintRoom = vw - 12
        }
        val gx = st.gaugeX; val gy = st.gaugeY
        strikeBar = RectF(gx - st.barAcross / 2f, gy - 7f, gx + st.barAcross / 2f, gy + 7f)
        strikeUpright = RectF(gx - 7f, gy - st.barUpright / 2f, gx + 7f, gy + st.barUpright / 2f)
        ringX = gx; ringY = gy; ringInner = st.ringInner
    }

    /** Un pantin tient sa place tant qu'il vit, et le temps de tomber. */
    private fun puppetPresent(c: Combat, i: Int): Boolean {
        val hp = c.puppetHp[i]
        return hp > 0 || (stage == Stage.ENEMY_IMPACT && hp < puppetHpBeforeImpact.getOrElse(i) { hp })
    }

    /**
     * Range le héros et ses compagnons du moment. Quand leur nombre change (doubles appelés ou
     * brisés, pantin tombé), chacun glisse ([glide]) de son ancienne place à la nouvelle ; un
     * nouveau venu sort du héros.
     */
    private fun placeAllies(c: Combat, glide: Boolean) {
        val st = formation ?: return
        val breaking = stage == Stage.ENEMY_IMPACT && brokenMirror >= 0
        val mirrors = (c.mirrorImages + if (breaking) 1 else 0).coerceIn(0, COMPANIONS)
        val puppets = minOf(c.puppetHp.size, COMPANIONS)
        var key = mirrors
        for (i in 0 until puppets) if (puppetPresent(c, i)) key = key or (256 shl i)
        if (key == allyKey) return
        allyKey = key
        val companions = ArrayList<DgFormation.Size>()
        repeat(mirrors) { companions += DgFormation.Size(15f, 44f, 0f) }
        for (i in 0 until puppets) if (puppetPresent(c, i)) companions += DgFormation.Size(15f, 44f, 8f)
        val spots = DgFormation.allies(st, DgFormation.Size(17f, 54f, 0f), companions)
        val fromX = heroRect.centerX(); val fromY = heroRect.bottom
        val known = glide && !heroRect.isEmpty
        if (known) { heroShift[0] += fromX - spots[0].x; heroShift[1] += fromY - spots[0].y } else heroShift.fill(0f)
        heroRect = RectF(spots[0].x - 16f, spots[0].y - 54f, spots[0].x + 16f, spots[0].y)
        var rank = 1
        fun seat(xs: FloatArray, ys: FloatArray, shift: FloatArray, i: Int, present: Boolean) {
            if (!present) { xs[i] = Float.NaN; return }
            val spot = spots[rank++]
            if (!known) { shift[i * 2] = 0f; shift[i * 2 + 1] = 0f }
            else if (xs[i].isNaN()) { shift[i * 2] = fromX - spot.x; shift[i * 2 + 1] = fromY - spot.y }
            else { shift[i * 2] += xs[i] - spot.x; shift[i * 2 + 1] += ys[i] - spot.y }
            xs[i] = spot.x; ys[i] = spot.y
        }
        for (i in 0 until COMPANIONS) seat(mirrorX, mirrorY, mirrorShift, i, i < mirrors)
        for (i in 0 until COMPANIONS) seat(puppetX, puppetY, puppetShift, i, i < puppets && puppetPresent(c, i))
    }

    // ── Boucle d'animation ──────────────────────────────────────────────────────

    private fun tick() {
        val c = combat ?: return
        val t = elapsed()
        when (stage) {
            Stage.INTRO -> if (t >= INTRO_MS) proceed()
            Stage.STRIKE_TIMING -> {
                val gesture = relicGesture
                if (gesture != null) {
                    gesture.update(t.toFloat())
                    gesture.result?.let { finishRelicGesture(gesture, it) }
                } else if (t >= strikeMs()) resolveStrike(Timing.MISS)
            }
            Stage.PLAYER_APPROACH -> if (t >= approachMs) applyPlayerStrike(strikeTiming)
            Stage.PLAYER_HIT -> if (t >= HIT_MS) afterPlayerAction()
            Stage.HERO_STATUS -> if (t >= STATUS_MS) proceed()
            Stage.ENEMY_STATUS -> if (t >= STATUS_MS) {
                if (c.phase == CombatPhase.VICTORY) enter(Stage.END_PANEL) else nextAttacker()
            }
            Stage.ENEMY_PAUSE -> if (t >= PAUSE_MS) nextAttacker()
            Stage.ENEMY_WINDUP -> {
                val lateLimit = windupMs() + goodWindow() + lateMissWindow()
                val tapped = parry
                if (t >= lateLimit || (tapped != null && t >= windupMs())) resolveEnemyStrike(tapped ?: Timing.MISS)
            }
            Stage.ENEMY_IMPACT -> if (t >= IMPACT_MS) {
                if (c.phase == CombatPhase.DEFEAT) enter(Stage.END_PANEL) else nextAttacker()
            }
            Stage.CHOOSE, Stage.END_PANEL -> {}
        }
    }

    /** En garde (guerrier), les deux fenêtres de parade doublent. */
    private fun guardMult() = if ((combat?.guardTurns ?: 0) > 0) 2 else 1
    private fun goodWindow() = (CombatTiming.parryGood(combat?.hero) * guardMult() * windupScale).toInt()
    private fun perfectWindow() = (CombatTiming.parryPerfect(combat?.hero) * guardMult() * windupScale).toInt()
    /** Laisse le cercle sortir de la zone verte avant de terminer un geste sans appui. */
    private fun lateMissWindow() = (120 * windupScale).toInt()

    // ── Tour du joueur ──────────────────────────────────────────────────────────

    private fun choose(action: Action) {
        val c = combat ?: return
        pendingAction = action
        chainFirst = null
        swipeFirst = null
        // Le Vagabond a déjà ses deux swipes (l'Enchaînement) ; les autres en font deux pour l'attaque spéciale
        doubleSwipe = action == Action.Deadly && c.hero.archetype != Archetype.VAGABOND
        // La barre d'ordre garde l'aperçu pendant le geste
        previewCost = when (action) {
            is Action.Cast -> c.relicCost(action.relic)
            Action.Deadly  -> c.specialCost()
            Action.Attack  -> c.attackCost()
        }
        enter(Stage.STRIKE_TIMING)
    }

    private fun resolveStrike(timing: Timing) {
        visualAction = pendingAction
        commandedPuppetAttack = pendingAction == Action.Attack && combat?.puppetsAttack == true
        spellTargets = when ((pendingAction as? Action.Cast)?.relic?.target) {
            RelicTarget.ALL, RelicTarget.CHAIN -> listOf(target) + (combat?.aliveIndices()?.filter { it != target } ?: emptyList())
            RelicTarget.MISSILES, RelicTarget.SELF -> emptyList()
            else -> listOf(target)
        }
        strikeTiming = timing
        if (pendingAction == Action.Deadly && combat?.hero?.archetype == Archetype.VAGABOND && chainFirst == null) {
            applyPlayerStrike(timing)
            return
        }
        enter(Stage.PLAYER_APPROACH)
    }

    /**
     * Le geste de la relique, s'il en a un autre que la barre de frappe. Les cibles sont des
     * cercles sur les ennemis (55 % de leur largeur) ; la zone de chaque jauge est celle de la
     * barre de frappe, élargie de la même façon par l'aide au timing, et tous les temps sont
     * allongés comme elle.
     */
    private fun buildRelicGesture(relic: Relic): TouchGesture? {
        val c = combat ?: return null
        val enemy = enemyRects[target.coerceIn(0, enemyRects.lastIndex)]
        val ex = enemy.centerX(); val ey = enemy.centerY()
        val reach = enemy.width() * .55f
        val cx = heroRect.centerX(); val cy = heroRect.centerY()
        val self = relic.target == RelicTarget.SELF
        val gx = if (self) cx else ex
        val gy = if (self) cy else ey
        val gr = if (self) heroRect.width() * .55f else reach
        val pace = strikeMs().toFloat() / CombatTiming.STRIKE_MS
        val limit = GESTURE_LIMIT_MS * pace
        return when (RelicGesture.of(relic)) {
            RelicGesture.SWIPE -> null
            // L'éclair part juste devant le héros, côté cible
            RelicGesture.DRAW_BOLT -> {
                val distance = hypot(ex - cx, ey - cy).coerceAtLeast(1f)
                val pull = heroRect.width() * .55f
                val sx = cx + (ex - cx) / distance * pull
                val sy = cy + (ey - cy) / distance * pull
                DrawGesture(sx, sy, targetX = ex, targetY = ey, targetRadius = reach,
                    fullLength = hypot(ex - sx, ey - sy) * DRAW_FULL_FACTOR,
                    center = STRIKE_CENTER, good = strikeGood(), perfect = strikePerfect(),
                    limitMs = limit, step = 5f * density)
            }
            // La jauge se peint sur chaque ennemi que le sort touchera
            RelicGesture.CHARGE -> {
                val struck = if (relic.target == RelicTarget.ONE) listOf(target.coerceIn(0, enemyRects.lastIndex)) else c.aliveIndices()
                val targets = FloatArray(struck.size * 3)
                struck.forEachIndexed { i, index ->
                    val r = enemyRects[index]
                    targets[i * 3] = r.centerX(); targets[i * 3 + 1] = r.centerY(); targets[i * 3 + 2] = r.width() * .55f
                }
                ChargeGesture(cx, cy, targets = targets,
                    fillMs = CHARGE_FILL_MS * pace, flick = CHARGE_FLICK_DP * density, center = STRIKE_CENTER, good = strikeGood(), perfect = strikePerfect(),
                    limitMs = limit)
            }
            RelicGesture.WAVE -> WaveGesture(cx, cy, heroRect.width() * .75f,
                fillMs = CHARGE_FILL_MS * pace, center = STRIKE_CENTER, good = strikeGood(),
                perfect = strikePerfect(), limitMs = limit)
            RelicGesture.HOURGLASS -> HourglassGesture(vw / 2f, (sceneTop + sceneBottom) / 2f,
                radius = min(vw * .3f, (sceneBottom - sceneTop) * .3f), limitMs = limit * 2f)
            RelicGesture.FREEZE -> FreezeGesture(gx, gy, gr, stillRadius = FREEZE_STILL_DP * density,
                fillMs = FREEZE_FILL_MS * pace, center = STRIKE_CENTER, good = strikeGood(), perfect = strikePerfect(),
                limitMs = limit, onHero = self)
            RelicGesture.DOSE -> DoseGesture(gx, gy, gr, bump = DOSE_BUMP, drainPerMs = DOSE_DRAIN_PER_MS / pace,
                durationMs = DOSE_MS * pace, warmupMs = DOSE_WARMUP_MS * pace, center = STRIKE_CENTER, good = strikeGood(),
                perfectShare = .75f, goodShare = .45f, limitMs = limit, onWeapon = relic == Relic.POISONED_BLADES)
            // Au moins une seconde avant l'entrée dans la première zone verte, même avec les bonus de timing.
            RelicGesture.DIAL -> {
                val speed = 360f / (DIAL_TURN_MS * pace)
                val goodMs = strikeGood() * strikeMs()
                val gaps = FloatArray(RelicGesture.dialZones(relic)) { DIAL_MIN_GAP + Random.nextFloat() * (DIAL_MAX_GAP - DIAL_MIN_GAP) }
                gaps[0] = gaps[0].coerceAtLeast((DIAL_FIRST_REACTION_MS + goodMs) * speed)
                DialGesture(gx, gy, gr, gaps = gaps, degPerMs = speed,
                    goodMs = goodMs, perfectMs = strikePerfect() * strikeMs())
            }
        }
    }

    /** Fin du geste : la foudre garde le dessin du doigt pour son éclair, puis le sort part. */
    private fun finishRelicGesture(gesture: TouchGesture, timing: Timing) {
        relicGesture = null
        if (gesture is DrawGesture) {
            boltPath = gesture.traced.copyOf(gesture.tracedCount * 2)
            boltCount = gesture.tracedCount
            boltTiming = timing
        }
        resolveStrike(timing)
    }

    private fun applyPlayerStrike(timing: Timing) {
        val c = combat ?: return
        if (!c.enemies[target].alive) target = c.aliveIndices().first()
        // L'Enchaînement : un geste par coup. Le premier est noté, la barre repart pour le second
        if (pendingAction == Action.Deadly && c.hero.archetype == Archetype.VAGABOND && chainFirst == null) {
            chainFirst = timing
            when (timing) {
                Timing.PERFECT -> showBanner(context.getString(R.string.roguelike_combat_perfect), 0xFFFFD54F.toInt())
                Timing.GOOD    -> showBanner(context.getString(R.string.roguelike_combat_good), 0xFFAED581.toInt())
                Timing.MISS    -> {}
            }
            enter(Stage.STRIKE_TIMING)
            return
        }
        val hits = when (val a = pendingAction) {
            is Action.Cast -> c.castRelic(a.relic, target, timing).hits
            Action.Deadly -> when (c.hero.archetype) {
                Archetype.VAGABOND -> c.chain(target, chainFirst ?: timing, timing)
                Archetype.BARBARIAN -> listOf(c.smash(target, timing))
                else -> listOf(c.deadlyStrike(target, timing))
            }
            else           -> listOf(c.attack(target, timing))
        }
        chainFirst = null
        pendingAction = null
        previewCost = null
        when (timing) {
            Timing.PERFECT -> showBanner(context.getString(R.string.roguelike_combat_perfect), 0xFFFFD54F.toInt())
            Timing.GOOD    -> showBanner(context.getString(R.string.roguelike_combat_good), 0xFFAED581.toInt())
            Timing.MISS    -> {}
        }
        showHits(hits)
    }

    /** Ce que la dernière action a fait à chaque ennemi touché, puis on passe au tour ennemi. */
    private fun showHits(hits: List<HitResult>) {
        puppetAttackTargets = hits.filter { it.echo > 0 || commandedPuppetAttack && it.damage > 0 }.map { it.target }
        spellTargets = hits.map { it.target }
        hitTargets = hits.filter { !it.noDamage && it.damage > 0 }.map { it.target }.toSet()
        floatHits(hits)
        impact(hits, (visualAction as? Action.Cast)?.relic?.element ?: Element.PHYSICAL)
        if (hits.any { !it.noDamage && it.damage > 0 }) onStrike?.invoke(hits.any { it.crit })
        if (hits.any { it.killed }) onEnemyDied?.invoke()
        enter(Stage.PLAYER_HIT)
    }

    /** Les textes d'une touche sur chaque ennemi : dégâts, affinité, réactions, jets. */
    private fun floatHits(hits: List<HitResult>) {
        for (result in hits) {
            val r = enemyRects[result.target]
            if (!result.noDamage) floatText(
                if (result.damage == 0) context.getString(R.string.roguelike_combat_no_damage)
                else if (result.crit) context.getString(R.string.roguelike_combat_crit_damage, num(result.damage))
                else context.getString(R.string.roguelike_combat_damage, num(result.damage)),
                r.centerX(), r.top, if (result.crit) 0xFFFFEB3B.toInt() else Color.WHITE, result.crit,
            )
            var y = r.top + 26f * sp
            if (result.echo > 0) {
                floatText(context.getString(R.string.roguelike_combat_echo, num(result.echo)), r.centerX(), y, PUPPET_COLOR, false)
                y += 22f * sp
            }
            affinityRes(result.affinity)?.let { (res, color) ->
                floatText(context.getString(res), r.centerX(), y, color, false)
                y += 22f * sp
            }
            // Les réactions : c'est comme ça qu'on les découvre
            for (reaction in result.reactions) {
                floatText(context.getString(reaction.labelRes), r.centerX(), y, reaction.color, true)
                y += 26f * sp
            }
            if (result.explosion > 0)
                floatText(context.getString(R.string.roguelike_combat_damage, num(result.explosion)), r.centerX(), r.centerY(),
                    Reaction.EXPLOSION.color, true)
            result.save?.let { floatSave(it, r) }
            if (result.enraged) floatText(context.getString(R.string.roguelike_combat_enraged), r.centerX(), r.bottom, 0xFFFF5252.toInt(), true)
        }
    }

    /** Garde et Image miroir : pas de geste, le tour part tout de suite. */
    private fun useInstantSpecial(c: Combat) {
        commandedPuppetAttack = false
        visualAction = null
        puppetAttackTargets = emptyList()
        when (c.hero.archetype) {
            Archetype.WARRIOR -> { c.guard(); showBanner(context.getString(R.string.roguelike_combat_guard), 0xFFBCAAA4.toInt()) }
            Archetype.MAGE    -> { c.mirrorImage(); showBanner(context.getString(R.string.roguelike_combat_mirror_cast), 0xFFB39DDB.toInt()) }
            Archetype.NECROMANCER -> {
                val cost = c.puppetRecallHpCost
                val hits = c.recallPuppets()
                floatText(context.getString(R.string.roguelike_combat_damage, num(cost)),
                    heroRect.centerX(), heroRect.top, 0xFFEF5350.toInt(), false)
                showBanner(context.getString(R.string.roguelike_combat_puppets), PUPPET_COLOR)
                showHits(hits)
                puppetAttackTargets = hits.map { it.target }
                return
            }
            else -> return
        }
        hitTargets = emptySet()
        enter(Stage.PLAYER_HIT)
    }

    /** La fin du tour du héros (Météore, Régénération) s'affiche, puis la main passe. */
    private fun afterPlayerAction() {
        val c = combat ?: return
        val end = c.lastHeroTurnEnd
        if (end.isEmpty) { proceed(); return }
        hitTargets = end.meteor.map { it.target }.toSet()
        if (end.meteor.isNotEmpty()) {
            showBanner(context.getString(R.string.roguelike_combat_meteor_impact), Relic.METEOR.color or 0xFF303030.toInt())
            floatHits(end.meteor)
            impact(end.meteor, Element.FIRE)
            if (end.meteor.any { it.killed }) onEnemyDied?.invoke()
        }
        if (end.healed > 0)
            floatText(context.getString(R.string.roguelike_combat_heal, num(end.healed)), heroRect.centerX(), heroRect.top, 0xFF81C784.toInt(), false)
        floatTicks(end.ticks)
        enter(Stage.HERO_STATUS)
    }

    /** La main passe à qui la jauge désigne : un ennemi, le héros, ou la fin du combat. */
    private fun proceed() {
        val c = combat ?: return
        when (c.phase) {
            CombatPhase.VICTORY, CombatPhase.DEFEAT -> enter(Stage.END_PANEL)
            CombatPhase.ENEMY_TURN -> beginEnemyTurn()
            CombatPhase.PLAYER_TURN -> {
                attacker = -1
                if (!c.enemies[target].alive) target = c.aliveIndices().firstOrNull() ?: 0
                enter(Stage.CHOOSE)
            }
        }
    }

    // ── Tour des ennemis ────────────────────────────────────────────────────────

    private fun beginEnemyTurn() {
        val c = combat ?: return
        val turn = c.startEnemyTurn()
        attackers.clear(); attackers.addAll(turn.attackers)
        floatTicks(turn.ticks)
        for (stop in turn.stopped) {
            val r = enemyRects[stop.enemy]
            val res = when (stop.element) {
                Element.ICE -> R.string.roguelike_combat_frozen_skip
                Element.PHYSICAL -> R.string.roguelike_combat_feared_skip
                else -> R.string.roguelike_combat_paralyzed_skip
            }
            floatText(context.getString(res), r.centerX(), r.centerY(), elementColor(stop.element), false)
        }
        for (s in turn.saves) floatSave(s.save, enemyRects[s.enemy])
        for (i in turn.enraged)
            floatText(context.getString(R.string.roguelike_combat_enraged), enemyRects[i].centerX(), enemyRects[i].bottom, 0xFFFF5252.toInt(), true)
        when {
            turn.ticks.isNotEmpty() || turn.stopped.isNotEmpty() || turn.saves.isNotEmpty() -> enter(Stage.ENEMY_STATUS)
            turn.attackers.isEmpty() -> enter(Stage.ENEMY_PAUSE)
            else                     -> nextAttacker()
        }
    }

    /** Ce que rongent la brûlure, le poison, l'Aube. */
    private fun floatTicks(ticks: List<DotTick>) {
        for (tick in ticks) {
            val r = enemyRects[tick.enemy]
            floatText(context.getString(R.string.roguelike_combat_damage, num(tick.damage)), r.centerX(), r.top, elementColor(tick.element), false)
            if (tick.killed) onEnemyDied?.invoke()
        }
    }

    /** « Efficace ! », « Peu efficace… », « Immunisé ! » : c'est comme ça qu'on apprend les affinités. */
    private fun affinityRes(a: Affinity): Pair<Int, Int>? = when (a) {
        Affinity.VULNERABLE -> R.string.roguelike_combat_effective to 0xFFFFD54F.toInt()
        Affinity.RESISTANT  -> R.string.roguelike_combat_not_effective to 0xFF90A4AE.toInt()
        Affinity.IMMUNE     -> R.string.roguelike_combat_immune to 0xFF90A4AE.toInt()
        Affinity.NORMAL     -> null
    }

    /** Le jet de sauvegarde à l'écran, façon D&D : « 🎲 14 contre DD 13 ». */
    private fun floatSave(save: SaveRoll, r: RectF) {
        when (save.reason) {
            SaveReason.IMMUNE -> {}
            SaveReason.RAGE   -> floatText(context.getString(R.string.roguelike_combat_save_rage), r.centerX(), r.bottom + 14f * sp, 0xFFB0BEC5.toInt(), false)
            // Le dé reste caché pour l'instant : on ne montre que le résultat.
            // Pour le montrer : R.string.roguelike_combat_save_roll (save.total, save.dc).
            SaveReason.ROLLED -> if (save.saved)
                floatText(context.getString(R.string.roguelike_combat_resisted), r.centerX(), r.centerY(), 0xFFB0BEC5.toInt(), false)
        }
    }

    private fun elementColor(e: Element) = when (e) {
        Element.FIRE      -> 0xFFFF8A65.toInt()
        Element.ICE       -> 0xFF81D4FA.toInt()
        Element.LIGHTNING -> 0xFFFFEE58.toInt()
        Element.POISON    -> 0xFF9CCC65.toInt()
        Element.PHYSICAL  -> 0xFFE0E0E0.toInt()
        Element.HOLY      -> 0xFFFFF59D.toInt()
    }

    private fun nextAttacker() {
        val c = combat ?: return
        if (c.phase == CombatPhase.VICTORY) { enter(Stage.END_PANEL); return }
        val next = attackers.removeFirstOrNull()
        if (next == null) {
            // Le tour de cet ennemi est fini : la jauge dit qui joue ensuite
            c.endEnemyTurn()
            attacker = -1
            proceed()
            return
        }
        attacker = next
        brokenMirror = -1
        puppetHpBeforeImpact = emptyList()
        // Le même pantin que dans throughPuppets intercepte visuellement le coup.
        visualPuppetTarget = c.puppetHp.indexOfFirst { it > 0 }
        heroHurtImpact = false
        parry = null
        windupScale = if (c.hourglassStrikes > 0) Relic.HOURGLASS_SLOW else 1f
        enter(Stage.ENEMY_WINDUP)
    }

    private fun resolveEnemyStrike(timing: Timing) {
        val c = combat ?: return
        puppetHpBeforeImpact = c.puppetHp.toList()
        val strike = c.resolveStrike(attacker, timing)
        heroHurtImpact = strike.damage > 0
        if (heroHurtImpact) heroStruck(timing)
        brokenMirror = if (strike.imageHit) c.mirrorImages else -1
        if (strike.charmed || strike.bledOut) visualPuppetTarget = -1
        val ar = enemyRects[attacker]
        if (strike.bleed > 0) {
            floatText(context.getString(R.string.roguelike_combat_damage, num(strike.bleed)), ar.centerX(), ar.top, BLEED_COLOR, false)
            if (strike.bledOut) { onEnemyDied?.invoke(); enter(Stage.ENEMY_IMPACT); return }
        }
        if (strike.charmed) {
            floatText(context.getString(R.string.roguelike_combat_charmed_strike), ar.centerX(), ar.bottom, CHARMED_COLOR, true)
            strike.charmHit?.let { hit ->
                val r = enemyRects[hit.target]
                floatText(context.getString(R.string.roguelike_combat_damage, num(hit.damage)), r.centerX(), r.top, CHARMED_COLOR, true)
                if (hit.killed) onEnemyDied?.invoke()
            }
            enter(Stage.ENEMY_IMPACT)
            return
        }
        if (strike.thorns > 0) {
            floatText(context.getString(R.string.roguelike_combat_thorns, num(strike.thorns)), ar.centerX(), ar.bottom, STONESKIN_COLOR, false)
            if (strike.thornsKilled) onEnemyDied?.invoke()
        }
        if (strike.absorbed > 0)
            floatText(context.getString(R.string.roguelike_combat_absorbed, num(strike.absorbed)), heroRect.centerX(), heroRect.bottom, BARRIER_COLOR, false)
        if (strike.puppetAbsorbed > 0) {
            val defender = if (visualPuppetTarget >= 0) puppetBounds(visualPuppetTarget) else heroRect
            floatText(context.getString(R.string.roguelike_combat_puppet_absorbed, num(strike.puppetAbsorbed)), defender.centerX(), defender.top, PUPPET_COLOR, false)
        }
        if (strike.recovered)
            floatText(context.getString(R.string.roguelike_combat_counterspell), heroRect.centerX(), heroRect.bottom, 0xFFB39DDB.toInt(), false)
        if (strike.missed) {
            // Le texte dit ce que fait le héros, pas ce que rate le monstre : avec un bouclier
            // ou en guerrier il encaisse sur son armure, sinon il s'écarte
            val hero = c.hero
            val res = if (hero.hasShield || hero.archetype == Archetype.WARRIOR) R.string.roguelike_combat_blocked
                else R.string.roguelike_combat_dodged
            floatText(context.getString(res), heroRect.centerX(), heroRect.top, 0xFFB0BEC5.toInt(), true)
            if (timing != Timing.MISS) onParry?.invoke(timing == Timing.PERFECT)
            enter(Stage.ENEMY_IMPACT)
            return
        }
        if (strike.imageHit) {
            val image = mirrorBounds(brokenMirror)
            floatText(context.getString(R.string.roguelike_combat_image_hit), image.centerX(), image.top, 0xFFB39DDB.toInt(), true)
            enter(Stage.ENEMY_IMPACT)
            return
        }
        if (strike.blocked || strike.dodged) {
            val roll = strike.dodged && c.hero.archetype == Archetype.VAGABOND
            showBanner(context.getString(when { roll -> R.string.roguelike_combat_roll; strike.blocked -> R.string.roguelike_combat_blocked
                else -> R.string.roguelike_combat_dodged }), if (roll) ROLL_COLOR else 0xFFFFD54F.toInt())
            onParry?.invoke(true)
            strike.counter?.let { hit ->
                val r = enemyRects[hit.target]
                floatText(context.getString(R.string.roguelike_combat_counter, num(hit.damage)), r.centerX(), r.top, Color.WHITE, true)
                if (hit.killed) onEnemyDied?.invoke()
            }
            enter(Stage.ENEMY_IMPACT)
            return
        }
        when (timing) {
            Timing.PERFECT -> { showBanner(context.getString(R.string.roguelike_combat_parry_perfect), 0xFFFFD54F.toInt()); onParry?.invoke(true) }
            Timing.GOOD    -> { showBanner(context.getString(R.string.roguelike_combat_parry_good), 0xFF81D4FA.toInt()); onParry?.invoke(false) }
            Timing.MISS    -> { showBanner(context.getString(R.string.roguelike_combat_parry_miss), 0xFFEF5350.toInt()); if (heroHurtImpact) onHeroHit?.invoke() }
        }
        if (strike.damage > 0) floatText(context.getString(R.string.roguelike_combat_damage, num(strike.damage)), heroRect.centerX(), heroRect.top,
            if (timing == Timing.MISS) 0xFFEF5350.toInt() else 0xFFB0BEC5.toInt(), timing == Timing.MISS)
        enter(Stage.ENEMY_IMPACT)
    }

    private fun floatText(text: String, x: Float, y: Float, color: Int, big: Boolean) {
        floaters += Floater(text, x, y, color, big, now())
    }

    // ── Sensations : éclats, ondes, secousses ───────────────────────────────────

    private class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Int, val size: Int, val gravity: Float)
    private val particles = ArrayList<Particle>()
    private class Ring(val x: Float, val y: Float, val color: Int, val start: Long, val reach: Float)
    private val rings = ArrayList<Ring>()

    private fun burst(x: Float, y: Float, colors: IntArray, count: Int, speed: Float, gravity: Float = 180f) {
        repeat(count) { i ->
            val a = Random.nextFloat() * 6.2831855f; val v = speed * (.35f + Random.nextFloat() * .65f)
            particles += Particle(x, y, cos(a) * v, sin(a) * v - speed * .25f, .25f + Random.nextFloat() * .35f,
                colors[i % colors.size], if (i % 3 == 0) 3 else 2, gravity)
        }
    }

    /** Une action vient de toucher : éclats aux couleurs de la cible et de l'élément, onde, secousse. */
    private fun impact(hits: List<HitResult>, element: Element) {
        val c = combat ?: return
        var strongest = 0f
        for (hit in hits) {
            if (hit.noDamage || hit.damage <= 0) continue
            val r = enemyRects.getOrNull(hit.target) ?: continue
            val tint = art.tint(enemyBody(c, hit.target))
            val glow = DgArt.element(element)
            burst(r.centerX(), r.centerY(), intArrayOf(glow, tint[0], SfPal.WHITE, tint[1]), if (hit.crit) 26 else 14, if (hit.crit) 170f else 120f)
            rings += Ring(r.centerX(), r.centerY(), if (hit.crit) SfPal.YELLOW else glow, now(), if (hit.crit) 40f else 26f)
            if (hit.killed) burst(r.centerX(), r.centerY(), tint, 24, 150f)
            strongest = maxOf(strongest, if (hit.crit) 5f else if (hit.killed) 4f else 2.5f)
        }
        if (strongest > 0f) shake(strongest)
    }

    /** Le héros vient d'encaisser. */
    private fun heroStruck(timing: Timing) {
        shake(if (timing == Timing.MISS) 5f else 2f)
        burst(heroRect.centerX(), heroRect.centerY(), intArrayOf(SfPal.RED, SfPal.FLAME, SfPal.WHITE), if (timing == Timing.MISS) 16 else 6, 110f)
    }

    private fun stepParticles(s: SfScreen, dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) { it.remove(); continue }
            p.vy += p.gravity * dt; p.x += p.vx * dt; p.y += p.vy * dt
            s.rect(p.x.roundToInt(), p.y.roundToInt(), p.size, p.size, p.color)
        }
    }

    private fun drawRings(s: SfScreen, time: Long) {
        val it = rings.iterator()
        while (it.hasNext()) {
            val r = it.next()
            val k = (time - r.start) / 260f
            if (k >= 1f) { it.remove(); continue }
            val radius = 6f + r.reach * k
            s.ring(r.x, r.y, radius, r.color); if (k < .6f) s.ring(r.x, r.y, radius - 1.5f, SfPal.WHITE)
        }
    }

    // ── Dessin ──────────────────────────────────────────────────────────────────

    private val clockOrigin = SystemClock.uptimeMillis()
    private var lastFrame = 0L
    private val pose = SvPose()
    private var heroLook: DgArt.HeroLook? = null
    private var portraitLook: DgArt.HeroLook? = null
    private val backdrop = DgBackdrop(art)
    private val stageScreen = SfScreen(STAGE, STAGE)
    private val companionRect = RectF()
    private val destinationRect = RectF()
    private val depthOrder = ArrayList<Pair<Float, () -> Unit>>()

    override fun onDraw(canvas: Canvas) {
        val c = combat ?: return
        if (pausedAt == 0L) tick()
        if (combat == null) return
        val s = screen
        val time = now()
        val dt = if (lastFrame == 0L) 0f else ((time - lastFrame) / 1000f).coerceIn(0f, .05f)
        lastFrame = time
        val t = (time - clockOrigin) / 1000f
        placeAllies(c, true)
        val keep = kotlin.math.exp(-dt * 12f)
        heroShift[0] *= keep; heroShift[1] *= keep
        for (i in mirrorShift.indices) { mirrorShift[i] *= keep; puppetShift[i] *= keep }
        s.clear(SfPal.BLACK)
        backdrop.draw(s, c.backdrop, sceneTop, sceneBottom - sceneTop, floorY - sceneTop, c.visualSeed, t)

        // Les combattants, du fond vers l'avant.
        depthOrder.clear()
        for (i in c.enemies.indices) depthOrder += (enemyRects[i].bottom) to { drawEnemy(s, c, i, t) }
        for (i in c.puppetHp.indices) depthOrder += puppetBounds(i).bottom to { drawPuppet(s, c, i, t) }
        val breaking = stage == Stage.ENEMY_IMPACT && brokenMirror >= 0
        for (i in 0 until c.mirrorImages + if (breaking) 1 else 0) depthOrder += mirrorBounds(i).bottom to { drawMirrorImage(s, c, i, t, breaking) }
        depthOrder += heroRect.bottom + .5f to { drawHero(s, c, t) }
        depthOrder.sortBy { it.first }
        for (actor in depthOrder) actor.second()
        for (i in c.enemies.indices) drawEnemyHud(s, c, i, time)
        drawHeroStatuses(s, c)
        drawSpell(s, c)
        stepParticles(s, dt)
        drawRings(s, time)

        // L'interface : barre d'ordre en haut, vie, consigne et boutons en bas.
        s.rect(0, 0, vw, ORDER_H, SfPal.NAVY); s.rect(0, ORDER_H - 1, vw, 1, SfPal.BLACK)
        drawOrderBar(s, c, time)
        s.rect(0, sceneBottom, vw, vh - sceneBottom, SfPal.NAVY); s.rect(0, sceneBottom, vw, 1, SfPal.BLACK)
        val hero = c.hero
        val ratio = hero.hp.toFloat() / hero.maxHp.coerceAtLeast(1)
        art.bar(s, 4, hpBarY, vw - 8, 11, ratio, if (ratio > .5f) SfPal.GREEN else if (ratio > .25f) SfPal.ORANGE else SfPal.RED)
        art.text(s, context.getString(R.string.roguelike_combat_hp, num(hero.hp), num(hero.maxHp)), vw / 2, hpBarY + 2, SfPal.WHITE, 1)
        drawButtons(s, c)
        drawHint(s, c)
        if (stage == Stage.STRIKE_TIMING) relicGesture?.let { drawGesture(s, it, elapsed().toFloat()) } ?: drawStrikeBar(s)
        if (stage == Stage.ENEMY_WINDUP) drawParryRing(s)
        drawFloaters(s, time)
        drawBanner(s, time)
        if (stage == Stage.INTRO) drawIntro(s)
        if (stage == Stage.END_PANEL) drawEndPanel(s, c, time)
        present(canvas)

        if (isShown && windowVisibility == VISIBLE && pausedAt == 0L) {
            val busy = floaters.isNotEmpty() || banner != null || particles.isNotEmpty() || rings.isNotEmpty() || previewCost != null
            if ((stage == Stage.CHOOSE || stage == Stage.END_PANEL) && !busy) postInvalidateDelayed(40L) else postInvalidateOnAnimation()
        }
    }

    private fun mix(a: Int, b: Int, k: Float): Int {
        val j = 1f - k
        return (0xFF shl 24) or (((a shr 16 and 255) * j + (b shr 16 and 255) * k).toInt() shl 16) or
            (((a shr 8 and 255) * j + (b shr 8 and 255) * k).toInt() shl 8) or ((a and 255) * j + (b and 255) * k).toInt()
    }

    /**
     * Dessine un personnage à part puis le fond dans la scène, les pieds en ([footX], [footY]) :
     * [alpha] le rend translucide, [tintK] le teinte vers [tint] (la glace), et rien ne sort du
     * rectangle de découpe (les portraits de la barre d'ordre).
     */
    private fun staged(s: SfScreen, footX: Float, footY: Float, alpha: Float = 1f, tint: Int = 0, tintK: Float = 0f,
        clipX0: Int = 0, clipY0: Int = 0, clipX1: Int = s.w, clipY1: Int = s.h, draw: (SfScreen, Float, Float) -> Unit) {
        val st = stageScreen
        st.clear(0)
        draw(st, STAGE / 2f, STAGE_FOOT.toFloat())
        val ox = footX.roundToInt() - STAGE / 2; val oy = footY.roundToInt() - STAGE_FOOT
        val x0 = maxOf(0, clipX0 - ox); val x1 = minOf(STAGE, clipX1 - ox)
        for (y in maxOf(0, clipY0 - oy) until minOf(STAGE, clipY1 - oy)) {
            val row = y * STAGE; val out = (oy + y) * s.w + ox
            for (x in x0 until x1) {
                var col = st.buf[row + x]
                if (col == 0) continue
                if (tintK > 0f) col = mix(col, tint, tintK)
                s.buf[out + x] = if (alpha < 1f) mix(s.buf[out + x], col, alpha) else col
            }
        }
    }

    private fun mirrorBounds(index: Int, out: RectF = RectF()) = allyBounds(mirrorX, mirrorY, mirrorShift, index, out)

    private fun puppetBounds(index: Int, out: RectF = RectF()) = allyBounds(puppetX, puppetY, puppetShift, index, out)

    /** La boîte d'un compagnon, là où il est en ce moment ; un absent est rangé dans le héros. */
    private fun allyBounds(xs: FloatArray, ys: FloatArray, shift: FloatArray, index: Int, out: RectF): RectF {
        val seated = index in xs.indices && !xs[index].isNaN()
        val cx = if (seated) xs[index] + shift[index * 2] else heroRect.centerX()
        val fy = if (seated) ys[index] + shift[index * 2 + 1] else heroRect.bottom
        out.set(cx - 14f, fy - 44f, cx + 14f, fy)
        return out
    }

    private fun drawMirrorImage(s: SfScreen, c: Combat, i: Int, t: Float, breaking: Boolean) {
        val bounds = mirrorBounds(i, companionRect)
        val shatter = if (breaking && i == brokenMirror) ((elapsed() / IMPACT_MS.toFloat() - .25f) / .75f).coerceIn(0f, 1f) else 0f
        val look = heroLook?.takeIf { it.matches(c.hero) } ?: art.HeroLook(c.hero, 2).also { heroLook = it }
        val fx = bounds.centerX() + sin(t * 1.9f + i * 1.7f) * 2f; val fy = bounds.bottom - shatter * 10f
        val casting = stage == Stage.PLAYER_APPROACH && visualAction is Action.Cast
        staged(s, fx, fy, alpha = .55f * (1f - shatter), tint = SfPal.VIOLET, tintK = .35f) { st, x, y ->
            art.hero(st, look, x, y, if (casting) DgArt.HeroPose.CAST else DgArt.HeroPose.IDLE, t + i, 0f, true)
        }
        if (shatter > 0f && shatter < .15f) burst(fx, fy - 24f, intArrayOf(SfPal.VIOLET, SfPal.PINK, SfPal.WHITE), 4, 90f)
    }

    private fun drawPuppet(s: SfScreen, c: Combat, i: Int, t: Float) {
        val hp = c.puppetHp[i]
        val hurt = stage == Stage.ENEMY_IMPACT && hp < puppetHpBeforeImpact.getOrElse(i) { hp }
        if (hp <= 0 && !hurt) return
        val bounds = puppetBounds(i, companionRect)
        var fx = bounds.centerX(); var fy = bounds.bottom
        val attacking = commandedPuppetAttack && (stage == Stage.PLAYER_APPROACH || stage == Stage.PLAYER_HIT)
        if (attacking) {
            val destination = enemyRects.getOrNull(target)
            val progress = if (stage == Stage.PLAYER_APPROACH) (elapsed() / approachMs).coerceIn(0f, 1f)
                else (1f - elapsed() / HIT_MS.toFloat()).coerceIn(0f, 1f)
            if (destination != null) { fx += (destination.right + 14f - fx) * progress * .7f; fy += (destination.bottom - fy) * progress * .7f }
        }
        val k = if (hurt) (1f - elapsed() / IMPACT_MS.toFloat()).coerceIn(0f, 1f) else 0f
        if (hurt) fx += sin(elapsed() / 20.0).toFloat() * 3f * k
        val body = art.body("puppet", 2)
        pose.t = t; pose.seed = i * 7 + 3; pose.stride = 0f; pose.windup = 0f; pose.aimX = 1f; pose.aimY = 0f; pose.mode = 0
        pose.strike = if (attacking && stage == Stage.PLAYER_HIT) k else 0f
        pose.hurt = k; pose.hp = hp.toFloat() / c.puppetMaxHp.coerceAtLeast(1)
        val fade = if (hp <= 0) (1f - elapsed() / IMPACT_MS.toFloat()).coerceIn(0f, 1f) else 1f
        art.shadow(s, fx, fy, body.halfWidth)
        if (fade < 1f) staged(s, fx, fy, alpha = fade) { st, x, y -> art.creature(st, body, x, y, pose, true) }
        else art.creature(s, body, fx, fy, pose, true, if (hurt && elapsed() < 70L) SfPal.WHITE else 0)
        if (hp > 0) art.bar(s, bounds.centerX().roundToInt() - 11, bounds.bottom.roundToInt() + 3, 22, 4, pose.hp, PUPPET_COLOR)
        // L'écho des pantins : un trait d'âme file vers la cible.
        if (stage == Stage.PLAYER_HIT && puppetAttackTargets.isNotEmpty() && hp > 0) {
            val destination = enemyRects.getOrNull(puppetAttackTargets[i % puppetAttackTargets.size])
            if (destination != null) {
                val p = (elapsed() / (HIT_MS * .6f)).coerceIn(0f, 1f)
                if (p < 1f) orb(s, fx + (destination.centerX() - fx) * p, fy - 24f + (destination.centerY() - fy + 24f) * p, PUPPET_COLOR, 3f)
            }
        }
    }

    private fun drawEnemy(s: SfScreen, c: Combat, i: Int, t: Float) {
        val e = c.enemies[i]
        val base = enemyRects.getOrNull(i) ?: return
        val struck = (stage == Stage.PLAYER_HIT || stage == Stage.HERO_STATUS) && i in hitTargets
        if (!e.alive && !struck) return
        val body = enemyBody(c, i)
        var fx = base.centerX(); var fy = base.bottom
        pose.t = if (e.frozen) 0f else t
        pose.seed = c.visualSeed * 31 + i * 7; pose.stride = 0f; pose.aimX = 1f; pose.aimY = 0f; pose.mode = 0
        pose.windup = 0f; pose.strike = 0f; pose.hurt = 0f; pose.hp = e.hp.toFloat() / e.maxHp.coerceAtLeast(1)

        // L'attaquant se ramasse pendant son élan, puis bondit sur sa cible.
        if (attacker == i && (stage == Stage.ENEMY_WINDUP || stage == Stage.ENEMY_IMPACT)) {
            val progress = if (stage == Stage.ENEMY_WINDUP) ((elapsed() - windupMs() + 260f) / 260f).coerceIn(0f, 1f)
                else if (brokenMirror >= 0) (1f - (elapsed() / IMPACT_MS.toFloat() - .3f) / .7f).coerceIn(0f, 1f)
                else (1f - elapsed() / IMPACT_MS.toFloat()).coerceIn(0f, 1f)
            val destination = if (visualPuppetTarget >= 0) puppetBounds(visualPuppetTarget, destinationRect)
                else destinationRect.apply { set(heroRect) }
            if (stage == Stage.ENEMY_IMPACT && brokenMirror >= 0) {
                // Le résultat du jet est connu à l'impact : le dernier mouvement révèle le double frappé.
                val mirror = mirrorBounds(brokenMirror, companionRect)
                val redirect = (elapsed() / (IMPACT_MS * .25f)).coerceIn(0f, 1f)
                destination.offset((mirror.left - destination.left) * redirect, (mirror.top - destination.top) * redirect)
            }
            fx += (destination.left - body.halfWidth - 6f - fx) * progress
            fy += (destination.bottom - fy) * progress
            if (stage == Stage.ENEMY_WINDUP) pose.windup = (elapsed().toFloat() / windupMs()).coerceIn(0f, 1f)
            else pose.strike = (1f - elapsed() / IMPACT_MS.toFloat()).coerceIn(0f, 1f)
        }
        // Recul et frisson quand on le touche.
        var flash = 0
        if (struck) {
            val k = (1f - elapsed() / HIT_MS.toFloat()).coerceIn(0f, 1f)
            fx += sin(elapsed() / 18.0).toFloat() * 4f * k - 5f * k
            pose.hurt = k
            if (elapsed() < 70L) flash = SfPal.WHITE
        }
        if (e.alive) art.shadow(s, fx, fy, body.halfWidth)
        val alpha = if (!e.alive) (1f - elapsed().toFloat() / HIT_MS).coerceIn(0f, 1f) else 1f
        if (alpha < 1f || e.frozen) staged(s, fx, fy, alpha = alpha, tint = SfPal.CYAN, tintK = if (e.frozen) .5f else 0f) { st, x, y ->
            art.creature(st, body, x, y, pose, false, flash)
        } else art.creature(s, body, fx, fy, pose, false, flash)

        // Le coup d'arme : un croissant blanc qui balaie la cible.
        val melee = visualAction !is Action.Cast && stage == Stage.PLAYER_HIT
        if (struck && melee && elapsed() < 170L) {
            val k = elapsed() / 170f
            val r = maxOf(18f, art.height(body) * .45f)
            arc(s, base.centerX(), base.centerY(), r, -70f + k * 60f, 110f, SfPal.WHITE, 3)
            arc(s, base.centerX(), base.centerY(), r - 3f, -50f + k * 60f, 70f, SfPal.CREAM, 2)
        }
    }

    /** Un état à dessiner : son icône, son nombre de tours (−1 : aucun), sa teinte. */
    private class Badge(val name: String, val turns: Int, val accent: String?)
    private val badges = ArrayList<Badge>()

    private fun badgeWidth(b: Badge) = if (b.turns <= 0) 13 else 14 + art.width(b.turns.toString())

    /** Les états en rangées centrées sur [cx], d'au plus [room] de large ; [grow] : −1, les rangées suivantes montent. */
    private fun drawBadges(s: SfScreen, cx: Int, top: Int, room: Int, grow: Int = 1) {
        var from = 0; var y = top
        while (from < badges.size) {
            var to = from; var width = 0
            while (to < badges.size && (to == from || width + badgeWidth(badges[to]) <= room)) { width += badgeWidth(badges[to]); to++ }
            var x = (cx - (width - 2) / 2).coerceIn(2, maxOf(2, vw - width))
            for (i in from until to) x += statusIcon(s, x, y, badges[i].name, badges[i].turns, badges[i].accent)
            from = to; y += 12 * grow
        }
    }

    /** La vie et les états d'un ennemi, sous lui ; une flèche au-dessus de la cible. */
    private fun drawEnemyHud(s: SfScreen, c: Combat, i: Int, time: Long) {
        val e = c.enemies[i]
        val base = enemyRects.getOrNull(i) ?: return
        if (!e.alive) return
        val cx = base.centerX().roundToInt(); val y = base.bottom.roundToInt() + 4
        val targeted = target == i && (stage == Stage.CHOOSE || stage == Stage.STRIKE_TIMING)
        art.bar(s, cx - 23, y, 46, 9, e.hp.toFloat() / e.maxHp.coerceAtLeast(1), SfPal.RED, if (targeted) SfPal.YELLOW else SfPal.BLACK)
        art.text(s, num(e.hp), cx, y + 1, SfPal.WHITE, 1)
        if (targeted) {
            val bob = if ((time / 260) % 2 == 0L) 0 else 2
            art.text(s, "▼", cx, base.top.roundToInt() - 12 + bob, SfPal.YELLOW, 1)
        }
        badges.clear()
        fun icon(name: String, turns: Int = -1, accent: String? = null) { badges += Badge(name, turns, accent) }
        if (e.burnTurns > 0) icon("st_burn", e.burnTurns)
        if (e.poisonTurns > 0) icon("st_poison", e.poisonTurns)
        if (e.frozen) icon("st_frozen")
        if (e.paralyzedTurns > 0) icon("st_paralyzed", e.paralyzedTurns)
        if (e.breachedTurns > 0) icon("st_breached", e.breachedTurns)
        if (e.fracturedTurns > 0) icon("st_fractured", e.fracturedTurns)
        if (e.weakenedTurns > 0) icon("st_weakened", e.weakenedTurns)
        if (e.blindedTurns > 0) icon("st_blinded", e.blindedTurns)
        if (e.marked) icon("st_marked")
        if (e.bleedTurns > 0) icon("st_bleeding", e.bleedTurns)
        if (e.charmed) icon("st_charmed")
        if (e.enraged) icon("st_enraged", e.rageTurns)
        if (e.frightened) icon("st_frightened")
        if (e.fragile) icon("st_fragile")
        e.elementMark?.let {
            when (it) {
                Element.FIRE -> icon("st_mark_fire"); Element.ICE -> icon("st_mark_ice"); Element.LIGHTNING -> icon("st_mark_lightning")
                else -> icon("st_rune", accent = DgArt.elementRamp(it))
            }
        }
        if (e.slowed) icon("st_slowed", kotlin.math.ceil(e.slowTime).toInt())
        drawBadges(s, cx, y + 12, 58)
    }

    /** Une icône d'état sur sa pastille, suivie de son nombre de tours ; rend la place prise. */
    private fun statusIcon(s: SfScreen, x: Int, y: Int, name: String, turns: Int, accent: String? = null): Int {
        s.rect(x, y, 11, 11, SfPal.BLACK)
        s.blitC(art.sprite(name, accent = accent), x + 5.5f, y + 5.5f)
        if (turns <= 0) return 13
        val text = turns.toString()
        art.text(s, text, x + 12, y + 2, SfPal.WHITE)
        return 14 + art.width(text)
    }

    /** Les états du héros : une rangée au pied de la scène, juste au-dessus de sa vie, loin des combattants. */
    private fun drawHeroStatuses(s: SfScreen, c: Combat) {
        var alivePuppets = 0
        for (hp in c.puppetHp) if (hp > 0) alivePuppets++
        badges.clear()
        fun icon(name: String, turns: Int = -1) { badges += Badge(name, turns, null) }
        if (c.guardTurns > 0) icon("st_guard", c.guardTurns)
        if (c.mirrorImages > 0) icon("st_images", c.mirrorImages)
        if (c.rollReady) icon("st_roll")
        if (c.puppetHp.isNotEmpty()) icon("st_puppets", alivePuppets)
        if (c.empoweredAttacks > 0) icon("st_empowered", c.empoweredAttacks)
        if (c.poisonedBlades > 0) icon("st_blades", c.poisonedBlades)
        if (c.ambushReady) icon("st_ambush")
        if (c.barrier > 0) icon("st_barrier")
        if (c.stoneskinTurns > 0) icon("st_stoneskin", c.stoneskinTurns)
        if (c.hasteTurns > 0) icon("st_haste", c.hasteTurns)
        if (c.hourglassStrikes > 0) icon("st_hourglass", c.hourglassStrikes)
        if (c.meteorTurns > 0) icon("st_meteor", c.meteorTurns)
        drawBadges(s, vw / 2, sceneBottom - 13, vw - 8, -1)
    }

    private fun drawHero(s: SfScreen, c: Combat, t: Float) {
        val look = heroLook?.takeIf { it.matches(c.hero) } ?: art.HeroLook(c.hero, 2).also { heroLook = it }
        var fx = heroRect.centerX() + heroShift[0]; var fy = heroRect.bottom + heroShift[1]
        val melee = (visualAction == Action.Attack && !commandedPuppetAttack) || visualAction == Action.Deadly
        if (melee && (stage == Stage.PLAYER_APPROACH || stage == Stage.PLAYER_HIT)) {
            val destination = enemyRects.getOrNull(target)
            val progress = if (stage == Stage.PLAYER_APPROACH) (elapsed() / approachMs).coerceIn(0f, 1f)
                else (1f - (elapsed() - 90f) / (HIT_MS - 90f)).coerceIn(0f, 1f)
            if (destination != null) { fx += (destination.right + 18f - fx) * progress; fy += (destination.bottom - fy) * progress }
        }
        val blocking = c.guardTurns > 0 || (stage == Stage.ENEMY_IMPACT && parry != null && parry != Timing.MISS)
        val hurtNow = stage == Stage.ENEMY_IMPACT && !blocking && heroHurtImpact
        val hurt = if (hurtNow) (1f - elapsed() / IMPACT_MS.toFloat()).coerceIn(0f, 1f) else 0f
        if (hurtNow) fx += sin(elapsed() / 18.0).toFloat() * 4f * hurt
        val windup = (stage == Stage.STRIKE_TIMING && pendingAction !is Action.Cast &&
            !(pendingAction == Action.Attack && c.puppetsAttack)) || (stage == Stage.PLAYER_APPROACH && melee)
        val swing = stage == Stage.PLAYER_HIT && melee && elapsed() < 200L
        val casting = (stage == Stage.STRIKE_TIMING && pendingAction is Action.Cast) ||
            (commandedPuppetAttack && (stage == Stage.PLAYER_APPROACH || stage == Stage.PLAYER_HIT)) ||
            ((stage == Stage.PLAYER_APPROACH || stage == Stage.PLAYER_HIT) && visualAction is Action.Cast)
        val heroPose = when {
            swing -> DgArt.HeroPose.SWING
            windup -> DgArt.HeroPose.WINDUP
            casting -> DgArt.HeroPose.CAST
            blocking -> DgArt.HeroPose.BLOCK
            else -> DgArt.HeroPose.IDLE
        }
        val k = when (heroPose) {
            DgArt.HeroPose.SWING -> elapsed() / 200f
            DgArt.HeroPose.WINDUP -> if (stage == Stage.STRIKE_TIMING) (elapsed() / (strikeMs() * STRIKE_CENTER)).coerceIn(0f, 1f) else 1f
            else -> 0f
        }
        art.shadow(s, fx, fy, 12f)
        art.hero(s, look, fx, fy, heroPose, t, 0f, true, k, hurt, if (hurtNow && elapsed() < 70L) SfPal.RED else 0)
        // La garde et la barrière se voient : un arc devant le héros.
        if (c.barrier > 0) arc(s, fx, fy - 26f, 30f, 110f, 140f, BARRIER_COLOR, 2)
    }

    private fun orb(s: SfScreen, x: Float, y: Float, color: Int, r: Float) {
        s.disc(x, y, r + 1f, SfPal.BLACK); s.disc(x, y, r, color); s.disc(x - 1f, y - 1f, r * .45f, DgArt.lighten(color))
    }

    /** Le sort en vol : un orbe et sa traînée du héros vers chaque cible, ou l'éclair tel qu'on l'a dessiné. */
    private fun drawSpell(s: SfScreen, c: Combat) {
        val casting = visualAction as? Action.Cast
        if (casting != null && (stage == Stage.PLAYER_APPROACH || stage == Stage.PLAYER_HIT)) {
            val hit = stage == Stage.PLAYER_HIT
            val progress = (elapsed() / if (hit) HIT_MS.toFloat() else approachMs).coerceIn(0f, 1f)
            val color = DgArt.element(casting.relic.element)
            val hx = heroRect.left - 4f; val hy = heroRect.centerY() - 8f
            if (RelicGesture.of(casting.relic) == RelicGesture.DRAW_BOLT && boltCount >= 2) {
                if (!hit || progress < .55f) {
                    val frame = (elapsed() / 45L).toInt()
                    fun jx(i: Int) = boltPath[i * 2] + if (i == 0) 0f else sin(i * 12.9898f + frame * 7.13f) * 2.5f
                    fun jy(i: Int) = boltPath[i * 2 + 1] + if (i == 0) 0f else cos(i * 4.1414f + frame * 3.71f) * 2.5f
                    val shown = if (hit) boltCount else (2 + (boltCount - 2) * progress).toInt().coerceAtMost(boltCount)
                    for (i in 1 until shown) {
                        val x0 = jx(i - 1).roundToInt(); val y0 = jy(i - 1).roundToInt(); val x1 = jx(i).roundToInt(); val y1 = jy(i).roundToInt()
                        s.line(x0, y0 - 1, x1, y1 - 1, color); s.line(x0, y0 + 1, x1, y1 + 1, color); s.line(x0 - 1, y0, x1 - 1, y1, color)
                        s.line(x0, y0, x1, y1, if (boltTiming == Timing.MISS) SfPal.PALE else SfPal.WHITE)
                    }
                }
            } else if (!hit) {
                if (casting.relic.target == RelicTarget.SELF || spellTargets.isEmpty()) {
                    // Un sort sur soi : des étincelles montent autour du héros.
                    for (i in 0 until 6) {
                        val a = i * 1.047f + progress * 5f
                        orb(s, heroRect.centerX() + cos(a) * 20f, heroRect.bottom - 6f - progress * 44f + sin(a) * 5f, color, 2f)
                    }
                } else for (ti in spellTargets) {
                    val r = enemyRects.getOrNull(ti) ?: continue
                    for (trail in 3 downTo 0) {
                        val p = (progress - trail * .07f).coerceIn(0f, 1f)
                        orb(s, hx + (r.centerX() - hx) * p, hy + (r.centerY() - hy) * p - sin(p * Math.PI.toFloat()) * 26f,
                            color, if (trail == 0) 5f else 3.5f - trail * .7f)
                    }
                }
            }
        }
        // Le Météore tombe du ciel sur chacun.
        if (stage == Stage.HERO_STATUS && c.lastHeroTurnEnd.meteor.isNotEmpty()) {
            val p = (elapsed() / (STATUS_MS * .45f)).coerceIn(0f, 1f)
            if (p < 1f) for (hit in c.lastHeroTurnEnd.meteor) {
                val r = enemyRects.getOrNull(hit.target) ?: continue
                val x = r.centerX() + (1f - p) * 70f; val y = sceneTop - 20f + (r.centerY() - sceneTop + 20f) * p
                orb(s, x + 8f, y - 12f, SfPal.FLAME, 4f); orb(s, x + 4f, y - 6f, SfPal.ORANGE, 6f); orb(s, x, y, SfPal.YELLOW, 8f)
            }
        }
    }

    // ── Barre d'ordre ───────────────────────────────────────────────────────────

    /**
     * La barre d'ordre des tours, façon FFX : à gauche celui qui a la main (cadre doré), puis
     * les tours à venir tels que la jauge les prévoit ([Combat.forecast]). Un ennemi gelé est
     * voilé de glace (il perdra ce tour) ; le Météore a sa case là où il tombe. Quand le doigt
     * vise une action, la case du prochain tour du héros se soulève : c'est là qu'il tomberait.
     */
    private fun drawOrderBar(s: SfScreen, c: Combat, time: Long) {
        val current = when (c.phase) {
            CombatPhase.PLAYER_TURN -> Combat.HERO
            CombatPhase.ENEMY_TURN  -> c.actingEnemy
            else -> return
        }
        val cell = 24; val gap = 3; val afterCurrent = 6
        val count = minOf(12, (vw - 8 - afterCurrent + gap) / (cell + gap))
        if (count < 2) return
        val upcoming = forecast(c, count - 1, previewCost ?: c.attackCost())
        val preview = previewCost != null
        var previewDone = false
        var x = 4
        for (k in 0..upcoming.size) {
            val actor = if (k == 0) current else upcoming[k - 1].actor
            val frozen = if (k == 0) current >= 0 && c.enemies[current].frozen else upcoming[k - 1].frozen
            val lit = preview && k > 0 && actor == Combat.HERO && !previewDone
            var y = 3
            if (lit) { previewDone = true; y -= if ((time / 140) % 2 == 0L) 2 else 0 }
            drawOrderCell(s, c, actor, frozen, x, y, cell, current = k == 0, lit = lit)
            x += cell + gap + if (k == 0) afterCurrent else 0
        }
    }

    // La prévision de la jauge (une dizaine de tours simulés) : refaite à chaque étape, pas à chaque image
    private var forecastSlots = emptyList<TurnSlot>()
    private var forecastCombat: Combat? = null
    private var forecastVersion = -1
    private var forecastCount = -1
    private var forecastCost = 0.0
    private var forecastPhase: CombatPhase? = null
    private var forecastActing = 0
    private var forecastGauge = 0.0

    private fun forecast(c: Combat, count: Int, cost: Double): List<TurnSlot> {
        if (forecastCombat !== c || forecastVersion != stateVersion || forecastCount != count || forecastCost != cost ||
            forecastPhase != c.phase || forecastActing != c.actingEnemy || forecastGauge != c.heroGauge) {
            forecastSlots = c.forecast(count, cost)
            forecastCombat = c; forecastVersion = stateVersion; forecastCount = count; forecastCost = cost
            forecastPhase = c.phase; forecastActing = c.actingEnemy; forecastGauge = c.heroGauge
        }
        return forecastSlots
    }

    private fun drawOrderCell(s: SfScreen, c: Combat, actor: Int, frozen: Boolean, x: Int, y: Int, cell: Int, current: Boolean, lit: Boolean) {
        val frame = if (current || lit) SfPal.YELLOW else if (actor == Combat.HERO) SfPal.PALE else SfPal.STEEL
        s.rect(x, y, cell, cell, SfPal.BLACK); s.rect(x + 1, y + 1, cell - 2, cell - 2, frame)
        s.rect(x + 2, y + 2, cell - 4, cell - 4, if (actor == Combat.HERO) SfPal.of('h') else SfPal.SLATE)
        val inner = cell - 4
        val cx = x + cell / 2f
        when (actor) {
            Combat.METEOR -> s.blitC(art.sprite("st_meteor"), cx, y + cell / 2f)
            Combat.HERO -> {
                val look = portraitLook?.takeIf { it.matches(c.hero) } ?: art.HeroLook(c.hero, 1).also { portraitLook = it }
                staged(s, cx + 2f, y + 2f + 28f, clipX0 = x + 2, clipY0 = y + 2, clipX1 = x + cell - 2, clipY1 = y + cell - 2) { st, px, py ->
                    art.hero(st, look, px, py, DgArt.HeroPose.IDLE, 0f, 0f, true)
                }
            }
            else -> {
                val body = art.body(c.enemies[actor].type, 1)
                val h = art.height(body)
                val foot = if (h >= inner) y + 2f + h + 1f else y + cell - 2f - (inner - h) / 2f
                pose.t = 0f; pose.seed = 0; pose.stride = 0f; pose.windup = 0f; pose.strike = 0f; pose.hurt = 0f; pose.hp = 1f; pose.mode = 0
                staged(s, cx, foot, tint = SfPal.CYAN, tintK = if (frozen) .55f else 0f,
                    clipX0 = x + 2, clipY0 = y + 2, clipX1 = x + cell - 2, clipY1 = y + cell - 2) { st, px, py ->
                    art.creature(st, body, px, py, pose, false)
                }
            }
        }
    }

    // ── Boutons et consigne ─────────────────────────────────────────────────────

    private var attackIcon: SfSprite? = null
    private var attackIconFor: Equipment? = null

    private fun weaponIcon(hero: Hero): SfSprite {
        val weapon = hero.equipped[EquipSlot.WEAPON]
        if (attackIcon == null || attackIconFor !== weapon) {
            attackIconFor = weapon
            val name = weapon?.let { "w_${it.base.name.lowercase()}" } ?: "w_sword"
            attackIcon = if (art.has(name)) art.sheet.rotations16(art.sheet.custom(name, 1))[2] else art.sprite(name)
        }
        return attackIcon!!
    }

    private fun drawButtons(s: SfScreen, c: Combat) {
        val active = stage == Stage.CHOOSE
        val hero = c.hero
        val archetype = hero.archetype
        drawButton(s, attackBtn, context.getString(R.string.roguelike_combat_attack), null, active, DANGER, weaponIcon(hero))
        for ((i, r) in relicBtns.withIndex()) {
            val relic = hero.relicSlots[i]
            when {
                // Pas encore ouvert : l'étage qui l'ouvrira
                i >= hero.unlockedRelicSlots -> drawButton(s, r, context.getString(R.string.roguelike_combat_relic_locked),
                    context.getString(R.string.roguelike_combat_relic_unlock_floor, Hero.RELIC_SLOT_FLOORS[i - 1]), false, 0, art.sprite("icon_lock"))
                relic == null -> drawButton(s, r, context.getString(R.string.roguelike_combat_relic_empty), null, false, 0, null)
                else -> drawButton(s, r, context.getString(relic.labelRes), null, active && c.canCast(relic),
                    DgArt.snap(relic.color), art.relicBig(relic), c.relicCooldowns[relic] ?: 0)
            }
        }
        if (archetype == null) drawButton(s, specialBtn, context.getString(R.string.roguelike_combat_special),
            context.getString(R.string.roguelike_combat_special_locked), false, 0, art.sprite("icon_lock"))
        else {
            val sub = if (hero.specialCooldown == 0 && archetype == Archetype.NECROMANCER)
                context.getString(R.string.roguelike_combat_puppet_hp_cost, num(c.puppetRecallHpCost)) else null
            drawButton(s, specialBtn, context.getString(archetype.specialRes), sub, active && c.canUseSpecial(),
                DgArt.snap(archetype.color), art.sprite("icon_star"), hero.specialCooldown)
        }
    }

    /** Un bouton d'action : son icône à gauche (le nombre de tours de recharge par-dessus), son nom à droite. */
    private fun drawButton(s: SfScreen, r: RectF, label: String, sub: String?, enabled: Boolean, color: Int, icon: SfSprite?, cooldown: Int = 0) {
        val x = r.left.roundToInt(); val y = r.top.roundToInt(); val w = r.width().roundToInt(); val h = r.height().roundToInt()
        art.button(s, x, y, w, h, color, enabled)
        val iconW = if (icon != null) minOf(32, w / 3) else 0
        if (icon != null) {
            s.blitC(icon, x + 2 + iconW / 2f, y + h / 2f - 1f)
            if (!enabled) DgGround.darken(s, x + 2, y + 2, iconW, h - 5, .45f)
            if (cooldown > 0) art.text(s, cooldown.toString(), x + 2 + iconW / 2, y + h / 2 - 8, SfPal.WHITE, 1, 2)
        }
        val room = w - iconW - 6
        val lines = wrapLabel(label, room)
        val ink = if (enabled) SfPal.WHITE else SfPal.GREY
        val textH = lines.size * 11 + if (sub != null) 11 else 0
        var ty = y + (h - 3 - textH) / 2 + 1
        val cx = x + iconW + 3 + room / 2
        for (line in lines) { art.text(s, line, cx, ty, ink, 1); ty += 11 }
        if (sub != null) art.text(s, sub, cx, ty, if (enabled) SfPal.CREAM else SfPal.STEEL, 1)
    }

    /** Coupe un nom sur deux lignes au plus, aux espaces et après les traits d'union. */
    private fun wrapLabel(label: String, room: Int): List<String> {
        val lines = ArrayList<String>()
        var line = ""
        for (word in art.clean(label).replace("-", "- ").split(' ')) {
            if (word.isEmpty()) continue
            val trial = if (line.isEmpty()) word else if (line.endsWith("-")) line + word else "$line $word"
            if (line.isEmpty() || art.width(trial) <= room) line = trial else { lines.add(line); line = word }
        }
        if (line.isNotEmpty()) lines.add(line)
        return lines.take(2)
    }

    private fun drawHint(s: SfScreen, c: Combat) {
        val text: String
        var color = SfPal.PALE
        when (stage) {
            Stage.CHOOSE -> {
                // Les états de la cible, en toutes lettres : c'est là qu'on apprend ce que disent les icônes.
                val e = c.enemies.getOrNull(target)
                val states = if (e != null && e.alive) statusText(e) else ""
                if (states.isNotEmpty()) { text = states; color = SfPal.CREAM } else text = context.getString(R.string.roguelike_combat_hint_choose)
            }
            // Les gestes de reliques se lisent tout seuls : pas de consigne écrite
            Stage.STRIKE_TIMING -> if (relicGesture != null) return else text = context.getString(R.string.roguelike_combat_hint_strike)
            Stage.ENEMY_WINDUP  -> text = context.getString(R.string.roguelike_combat_hint_parry)
            else -> return
        }
        val single = text.replace('\n', ' ')
        if (art.width(single) <= hintRoom) art.text(s, single, hintX, hintY + if (landscape) 0 else 5, color, 1)
        else art.paragraph(s, single, hintX - hintRoom / 2, hintY, hintRoom, color, 1)
    }

    private fun statusText(e: Enemy): String = buildList {
        add(context.getString(e.type.labelRes))
        if (e.burnTurns > 0) add(context.getString(R.string.roguelike_combat_burning, e.burnTurns))
        if (e.poisonTurns > 0) add(context.getString(R.string.roguelike_combat_poisoned, e.poisonTurns))
        if (e.frozen) add(context.getString(R.string.roguelike_combat_frozen))
        if (e.paralyzedTurns > 0) add(context.getString(R.string.roguelike_combat_paralyzed, e.paralyzedTurns))
        if (e.breachedTurns > 0) add(context.getString(R.string.roguelike_combat_breached, e.breachedTurns))
        if (e.fracturedTurns > 0) add(context.getString(R.string.roguelike_combat_fractured, e.fracturedTurns))
        if (e.weakenedTurns > 0) add(context.getString(R.string.roguelike_combat_weakened, e.weakenedTurns))
        if (e.blindedTurns > 0) add(context.getString(R.string.roguelike_combat_blinded, e.blindedTurns))
        if (e.marked) add(context.getString(R.string.roguelike_combat_marked))
        if (e.bleedTurns > 0) add(context.getString(R.string.roguelike_combat_bleeding, e.bleedTurns))
        if (e.charmed) add(context.getString(R.string.roguelike_combat_charmed))
        if (e.enraged) add(context.getString(R.string.roguelike_combat_rage_status, e.rageTurns))
        if (e.frightened) add(context.getString(R.string.roguelike_combat_frightened))
        if (e.fragile) add(context.getString(R.string.roguelike_combat_fragile))
        when (e.elementMark) {
            Element.FIRE -> add(context.getString(R.string.roguelike_combat_mark_fire))
            Element.ICE -> add(context.getString(R.string.roguelike_combat_mark_ice))
            Element.LIGHTNING -> add(context.getString(R.string.roguelike_combat_mark_lightning))
            else -> {}
        }
        if (e.slowed) add(context.getString(R.string.roguelike_combat_slowed, kotlin.math.ceil(e.slowTime).toInt()))
    }.let { if (it.size <= 1) "" else it.joinToString(" • ") }

    // ── Barre de frappe et anneau de parade ─────────────────────────────────────

    private fun drawStrikeBar(s: SfScreen) {
        val horizontal = swipeDirection.dy != 0
        val cx = strikeBar.centerX(); val cy = strikeBar.centerY()
        val length = if (horizontal) strikeBar.width() else strikeUpright.height(); val thick = 14
        val x0 = (if (horizontal) cx - length / 2f else cx - thick / 2f).roundToInt()
        val y0 = (if (horizontal) cy - thick / 2f else cy - length / 2f).roundToInt()
        fun span(from: Float, to: Float, grow: Int, color: Int) {
            val a = (length * from).roundToInt(); val b = (length * to).roundToInt()
            if (horizontal) s.rect(x0 + a, y0 - grow, b - a, thick + grow * 2, color) else s.rect(x0 - grow, y0 + a, thick + grow * 2, b - a, color)
        }
        span(-.012f, 1.012f, 2, SfPal.BLACK)
        span(0f, 1f, 0, SfPal.SLATE)
        span(STRIKE_CENTER - strikeGood(), STRIKE_CENTER + strikeGood(), 0, SfPal.GREEN)
        span(STRIKE_CENTER - strikePerfect(), STRIKE_CENTER + strikePerfect(), 3, SfPal.BLACK)
        span(STRIKE_CENTER - strikePerfect(), STRIKE_CENTER + strikePerfect(), 2, SfPal.RED)
        val p = (elapsed().toFloat() / strikeMs()).coerceIn(0f, 1f)
        span(p - .012f, p + .012f, 6, SfPal.BLACK)
        span(p - .006f, p + .006f, 5, SfPal.WHITE)
        // La flèche du glisser traverse la barre, sur la zone à viser.
        val ax = if (horizontal) x0 + length * STRIKE_CENTER else cx
        val ay = if (horizontal) cy else y0 + length * STRIKE_CENTER
        arrow(s, ax, ay, swipeDirection.dx, swipeDirection.dy, 26, SfPal.LIME)
    }

    /** Une grosse flèche en pixels, centrée, qui pointe dans une des quatre directions. */
    private fun arrow(s: SfScreen, cx: Float, cy: Float, dx: Int, dy: Int, length: Int, color: Int) {
        for (pass in 0..1) {
            val grow = if (pass == 0) 1 else 0; val col = if (pass == 0) SfPal.BLACK else color
            for (i in -length / 2..length / 2) {
                // La hampe, puis la tête qui s'élargit vers l'arrière.
                val head = length / 2 - i
                val half = if (head < 9) head else 2
                val x = cx + dx * i; val y = cy + dy * i
                if (dx != 0) s.rect(x.roundToInt() - grow, (y - half).roundToInt() - grow, 1 + grow * 2, half * 2 + 1 + grow * 2, col)
                else s.rect((x - half).roundToInt() - grow, y.roundToInt() - grow, half * 2 + 1 + grow * 2, 1 + grow * 2, col)
            }
        }
    }

    private fun arc(s: SfScreen, cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, color: Int, thick: Int = 2) {
        if (sweepDeg <= 0f || r <= 0f) return
        val steps = (r * Math.toRadians(sweepDeg.toDouble()) * 1.4).toInt().coerceAtLeast(1)
        for (i in 0..steps) {
            val a = Math.toRadians((startDeg + sweepDeg * i / steps).toDouble())
            val x = cx + cos(a).toFloat() * r; val y = cy + sin(a).toFloat() * r
            if (thick <= 1) s.px(x.roundToInt(), y.roundToInt(), color)
            else s.rect((x - thick / 2f).roundToInt(), (y - thick / 2f).roundToInt(), thick, thick, color)
        }
    }

    /** Geste de parade : toucher quand le cercle qui se referme rejoint le cercle blanc. */
    private fun drawParryRing(s: SfScreen) {
        val cx = ringX; val cy = ringY
        val inner = ringInner
        val p = elapsed().toFloat() / windupMs()
        // Après la cible, le cercle continue de se refermer, sans rayon négatif ni arrêt.
        val radius = inner * if (p <= 1f) 1f + 2.2f * (1f - p) else kotlin.math.exp(-2.2f * (p - 1f))
        // Les bandes montrent les mêmes tolérances que la reconnaissance du geste.
        fun band(window: Int, color: Int) {
            val fraction = window.toFloat() / windupMs()
            val outer = inner * (1f + 2.2f * fraction); val inside = inner * kotlin.math.exp(-2.2f * fraction)
            var r = inside
            while (r <= outer) { s.ring(cx, cy, r, color, dotted = true); r += 2f }
        }
        band(goodWindow(), SfPal.of('e'))
        band(perfectWindow(), SfPal.YELLOW)
        arc(s, cx, cy, inner, 0f, 360f, SfPal.BLACK, 4)
        arc(s, cx, cy, inner, 0f, 360f, SfPal.WHITE, 2)
        val color = when (parry) { Timing.PERFECT -> SfPal.YELLOW; Timing.GOOD -> SfPal.SKY; Timing.MISS -> SfPal.GREY; null -> SfPal.FLAME }
        arc(s, cx, cy, radius, 0f, 360f, SfPal.BLACK, 5)
        arc(s, cx, cy, radius, 0f, 360f, color, 3)
    }

    // ── Gestes de reliques ──────────────────────────────────────────────────────

    /** La couleur de ce qu'on fabrique, selon la jauge : [weak] tant qu'on n'est pas dans la zone. */
    private fun levelColor(level: Float, center: Float, good: Float, perfect: Float, weak: Int): Int = when {
        level > center + good -> SfPal.FLAME
        perfect > 0f && level >= center - perfect -> SfPal.WHITE
        level >= center - good -> SfPal.YELLOW
        else -> weak
    }

    /**
     * La jauge autour d'un viseur de rayon [r] : piste sombre, zone verte, zone dorée (si
     * [perfect] > 0), le remplissage depuis midi, et le trait blanc au milieu de la zone.
     */
    private fun gaugeRing(s: SfScreen, x: Float, y: Float, r: Float, level: Float, center: Float, good: Float, perfect: Float, color: Int) {
        val gr = r + 6f
        fun angle(f: Float) = -90f + 360f * f
        arc(s, x, y, gr, 0f, 360f, SfPal.BLACK, 7)
        arc(s, x, y, gr, 0f, 360f, SfPal.SLATE, 5)
        arc(s, x, y, gr, angle(center - good), 720f * good, SfPal.GREEN, 5)
        if (perfect > 0f) arc(s, x, y, gr, angle(center - perfect), 720f * perfect, SfPal.YELLOW, 5)
        if (level > 0f) arc(s, x, y, gr, -90f, 360f * level.coerceAtMost(1f), color, 2)
        val mid = Math.toRadians(angle(center).toDouble())
        val mx = cos(mid).toFloat(); val my = sin(mid).toFloat()
        s.line((x + mx * (gr - 5f)).roundToInt(), (y + my * (gr - 5f)).roundToInt(), (x + mx * (gr + 5f)).roundToInt(), (y + my * (gr + 5f)).roundToInt(), SfPal.WHITE)
    }

    /** Le cercle du viseur : blanc, ou allumé (jaune, plus épais). */
    private fun reticle(s: SfScreen, x: Float, y: Float, r: Float, lit: Boolean) {
        arc(s, x, y, r, 0f, 360f, SfPal.BLACK, if (lit) 4 else 3)
        arc(s, x, y, r, 0f, 360f, if (lit) SfPal.YELLOW else SfPal.WHITE, if (lit) 2 else 1)
    }

    /** Là où poser le doigt : un cercle blanc qui bat, un point au milieu. */
    private fun beacon(s: SfScreen, x: Float, y: Float, t: Float, dot: Int = SfPal.YELLOW) {
        val beat = 10f + 2f * sin(t / 120f)
        arc(s, x, y, beat, 0f, 360f, SfPal.BLACK, 3); arc(s, x, y, beat, 0f, 360f, SfPal.WHITE, 1)
        s.disc(x, y, 4f, SfPal.BLACK); s.disc(x, y, 3f, dot)
    }

    private fun drawGesture(s: SfScreen, gesture: TouchGesture, t: Float) {
        when (gesture) {
            is DrawGesture -> {
                // L'éclair dessiné crépite et change de couleur avec la jauge.
                val color = levelColor(gesture.gauge, gesture.center, gesture.good, gesture.perfect, SfPal.SKY)
                gaugeRing(s, gesture.targetX, gesture.targetY, gesture.targetRadius, gesture.gauge, gesture.center, gesture.good, gesture.perfect, color)
                reticle(s, gesture.targetX, gesture.targetY, gesture.targetRadius, gesture.onTarget)
                if (!gesture.started) { beacon(s, gesture.startX, gesture.startY, t); return }
                val frame = (t / 55f).toInt()
                val count = gesture.tracedCount
                fun x(i: Int) = gesture.traced[i * 2] + if (i == 0) 0f else sin(i * 12.9898f + frame * 7.13f) * 1.5f
                fun y(i: Int) = gesture.traced[i * 2 + 1] + if (i == 0) 0f else cos(i * 4.1414f + frame * 3.71f) * 1.5f
                for (i in 1..count) {
                    val x0 = x(i - 1).roundToInt(); val y0 = y(i - 1).roundToInt()
                    // Le dernier bout rejoint le doigt, qui a pu bouger depuis le dernier point gardé
                    val x1 = (if (i == count) gesture.fingerX else x(i)).roundToInt(); val y1 = (if (i == count) gesture.fingerY else y(i)).roundToInt()
                    s.line(x0, y0 - 1, x1, y1 - 1, color); s.line(x0, y0 + 1, x1, y1 + 1, color); s.line(x0, y0, x1, y1, SfPal.WHITE)
                }
                s.disc(gesture.fingerX, gesture.fingerY, 4f, color)
            }
            is ChargeGesture -> {
                // La flamme monte sur le héros tant que le doigt tient ; chaque cible porte la jauge.
                val level = gesture.gauge(t)
                val color = levelColor(level, gesture.center, gesture.good, gesture.perfect, SfPal.ORANGE)
                val ready = level >= gesture.center - gesture.good && level <= gesture.center + gesture.good
                for (i in 0 until gesture.targets.size / 3) {
                    val x = gesture.targets[i * 3]; val y = gesture.targets[i * 3 + 1]; val r = gesture.targets[i * 3 + 2]
                    gaugeRing(s, x, y, r, level, gesture.center, gesture.good, gesture.perfect, color)
                    reticle(s, x, y, r, ready)
                }
                if (!gesture.holding) { beacon(s, gesture.heroX, gesture.heroY, t, SfPal.ORANGE); return }
                val wild = level > gesture.center + gesture.good
                val flicker = sin(t / (if (wild) 35f else 70f)) * (if (wild) 2f else 1f)
                val size = 6f + 16f * level.coerceAtMost(1f) + flicker
                s.disc(gesture.heroX, gesture.heroY, size + 1f, SfPal.BLACK)
                s.disc(gesture.heroX, gesture.heroY, size, if (wild) SfPal.RED else SfPal.FLAME)
                s.disc(gesture.heroX, gesture.heroY - size * .15f, size * .66f, if (wild) SfPal.FLAME else SfPal.ORANGE)
                s.disc(gesture.heroX, gesture.heroY - size * .25f, size * .33f, SfPal.CREAM)
                if (ready && gesture.targets.size >= 2) {
                    // La flèche du lancer, du héros vers la (première) cible
                    val dx = gesture.targets[0] - gesture.heroX; val dy = gesture.targets[1] - gesture.heroY
                    val len = hypot(dx, dy).coerceAtLeast(1f)
                    val ux = dx / len; val uy = dy / len
                    for (i in 0 until 5) orb(s, gesture.heroX + ux * (size + 8f + i * 7f), gesture.heroY + uy * (size + 8f + i * 7f), SfPal.YELLOW, if (i == 4) 3.5f else 2f)
                }
            }
            is FreezeGesture -> {
                // Le givre pousse autour du doigt immobile ; quand il bouge, un anneau s'échappe : ça a fondu.
                val level = gesture.gauge(t)
                val color = levelColor(level, gesture.center, gesture.good, gesture.perfect, SfPal.SKY)
                gaugeRing(s, gesture.targetX, gesture.targetY, gesture.targetRadius, level, gesture.center, gesture.good, gesture.perfect, color)
                reticle(s, gesture.targetX, gesture.targetY, gesture.targetRadius, gesture.pressed)
                if (!gesture.pressed) { beacon(s, gesture.targetX, gesture.targetY, t, SfPal.SKY); return }
                val melt = t - gesture.meltedAt
                if (gesture.meltedAt >= 0f && melt in 0f..300f) s.ring(gesture.anchorX, gesture.anchorY, 8f + melt / 12f, SfPal.SKY)
                if (level <= 0f) return
                val x = if (gesture.onHero) gesture.targetX else gesture.anchorX
                val y = if (gesture.onHero) gesture.targetY else gesture.anchorY
                val needles = (level.coerceAtMost(1f) * 12f).toInt()
                for (i in 0 until needles) {
                    val a = i * 2.39996f   // l'angle d'or : les aiguilles se répartissent sans se chevaucher
                    val outer = 9f + 14f * level.coerceAtMost(1f) + (i % 3) * 2f
                    s.line((x + cos(a) * 5f).roundToInt(), (y + sin(a) * 5f).roundToInt(), (x + cos(a) * outer).roundToInt(), (y + sin(a) * outer).roundToInt(), color)
                }
                s.disc(x, y, 4f, SfPal.CYAN); s.disc(x, y, 2f, SfPal.WHITE)
            }
            is DoseGesture -> {
                // La jauge monte à chaque dose et redescend seule ; seule la zone verte compte.
                val level = gesture.gauge(t)
                val inZone = level >= gesture.center - gesture.good && level <= gesture.center + gesture.good
                val color = if (level > gesture.center + gesture.good) SfPal.FLAME else if (inZone) SfPal.WHITE else SfPal.GREY
                gaugeRing(s, gesture.targetX, gesture.targetY, gesture.targetRadius, level, gesture.center, gesture.good, 0f, color)
                reticle(s, gesture.targetX, gesture.targetY, gesture.targetRadius, inZone)
                if (gesture.firstAt < 0f) { beacon(s, gesture.targetX, gesture.targetY, t, SfPal.LIME); return }
                // Le temps compté, qui fond à l'intérieur du viseur
                val counting = (t - gesture.firstAt - gesture.warmupMs) / (gesture.durationMs - gesture.warmupMs)
                arc(s, gesture.targetX, gesture.targetY, gesture.targetRadius - 4f, -90f, 360f * (1f - counting.coerceIn(0f, 1f)),
                    if (counting < 0f) SfPal.GREY else SfPal.WHITE, 2)
                // Les bulles des dernières doses
                for (i in gesture.doseTimes.indices) {
                    val age = t - gesture.doseTimes[i]
                    if (gesture.doseTimes[i] < 0f || age !in 0f..600f) continue
                    val k = age / 600f
                    orb(s, gesture.targetX + sin(i * 2.3f) * gesture.targetRadius * .5f, gesture.targetY - k * 24f, SfPal.LIME, 2f + k * 2f)
                }
            }
            is DialGesture -> {
                // Le cadran : la zone à toucher et l'aiguille qui tourne vers elle.
                val x = gesture.targetX; val y = gesture.targetY
                val gr = gesture.targetRadius + 6f
                arc(s, x, y, gr, 0f, 360f, SfPal.BLACK, 7); arc(s, x, y, gr, 0f, 360f, SfPal.SLATE, 5)
                val needle = gesture.needle(t)
                val playing = gesture.result == null && gesture.zone < gesture.grades.size
                // Deux ou trois petits repères annoncent le nombre de touches, même avant la première.
                for (i in gesture.grades.indices) {
                    val col = when (gesture.grades[i]) { Timing.PERFECT -> SfPal.YELLOW; Timing.GOOD -> SfPal.LIME; Timing.MISS -> SfPal.FLAME; null -> SfPal.PALE }
                    val px = x + (i - (gesture.grades.size - 1) / 2f) * 9f
                    s.disc(px, y + gr + 10f, 3f, SfPal.BLACK); s.disc(px, y + gr + 10f, 2f, col)
                }
                if (playing) {
                    arc(s, x, y, gr, gesture.zoneAngle - gesture.goodDeg, 2f * gesture.goodDeg, SfPal.GREEN, 5)
                    arc(s, x, y, gr, gesture.zoneAngle - gesture.perfectDeg, 2f * gesture.perfectDeg, SfPal.YELLOW, 5)
                }
                // Les marques des zones jouées
                for (i in 0 until gesture.zone) {
                    val a = Math.toRadians(gesture.playedAt[i].toDouble())
                    s.disc(x + cos(a).toFloat() * gr, y + sin(a).toFloat() * gr, 2.5f,
                        when (gesture.grades[i]) { Timing.PERFECT -> SfPal.YELLOW; Timing.GOOD -> SfPal.LIME; else -> SfPal.GREY })
                }
                val inZone = playing && abs(needle - gesture.zoneAngle) <= gesture.goodDeg
                reticle(s, x, y, gesture.targetRadius, inZone)
                if (!playing) return
                // La traînée, derrière l'aiguille
                arc(s, x, y, gr, if (gesture.direction > 0f) needle - 28f else needle, 28f, SfPal.CREAM, 2)
                val a = Math.toRadians(needle.toDouble())
                orb(s, x + cos(a).toFloat() * gr, y + sin(a).toFloat() * gr, if (inZone) SfPal.WHITE else SfPal.YELLOW, 4f)
            }
            is WaveGesture -> {
                // Une onde s'élargit sur le héros ; relâcher dans la zone verte ou dorée du cercle.
                val level = gesture.gauge(t)
                val color = levelColor(level, gesture.center, gesture.good, gesture.perfect, SfPal.ORANGE)
                gaugeRing(s, gesture.heroX, gesture.heroY, gesture.radius, level, gesture.center, gesture.good, gesture.perfect, color)
                if (!gesture.holding) { beacon(s, gesture.heroX, gesture.heroY, t); return }
                val reach = gesture.radius * (level / gesture.center).coerceAtMost(1.4f)
                arc(s, gesture.heroX, gesture.heroY, reach, 0f, 360f, color, 2)
                s.ring(gesture.heroX, gesture.heroY, reach * .65f, color, dotted = true)
            }
            is HourglassGesture -> drawHourglass(s, gesture, t)
        }
    }

    /** Grand sablier à retourner : armature, verre, et le sable qui coule une fois retourné. */
    private fun drawHourglass(s: SfScreen, g: HourglassGesture, t: Float) {
        DgGround.darken(s, 0, sceneTop, vw, sceneBottom - sceneTop, .4f)
        val x = g.centerX; val y = g.centerY; val r = g.radius
        val a = Math.toRadians(g.displayedRotation(t).toDouble())
        val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
        val w = r * .5f; val h = r * .85f
        fun px(u: Float, v: Float) = (x + u * ca - v * sa).roundToInt()
        fun py(u: Float, v: Float) = (y + u * sa + v * ca).roundToInt()
        fun seg(u0: Float, v0: Float, u1: Float, v1: Float, color: Int) {
            s.line(px(u0, v0), py(u0, v0), px(u1, v1), py(u1, v1), color)
            s.line(px(u0, v0) + 1, py(u0, v0), px(u1, v1) + 1, py(u1, v1), color)
        }
        // Le sable : un tas en bas (dans le repère du sablier), qui passe en haut après le retournement.
        val drained = (g.sandTime(t) / 5000f).coerceIn(0f, 1f)
        var v = h * (.45f + .55f * drained)
        while (v < h) { val half = w * (v / h); seg(-half + 2f, v, half - 2f, v, SfPal.YELLOW); v += 1.5f }
        if (g.sandTime(t) > 0f) {
            var u = -h
            while (u < -h + h * .55f * drained) { val half = w * (-u / h); seg(-half + 2f, u, half - 2f, u, SfPal.YELLOW); u += 1.5f }
            for (i in 0 until 8) { val fall = (g.sandTime(t) / 600f + i / 8f) % 1f; s.px(px(0f, h * .4f - fall * h * 1.3f), py(0f, h * .4f - fall * h * 1.3f), SfPal.CREAM) }
        }
        // Le verre et l'armature.
        seg(-w, -h, 0f, 0f, SfPal.CYAN); seg(w, -h, 0f, 0f, SfPal.CYAN); seg(-w, h, 0f, 0f, SfPal.CYAN); seg(w, h, 0f, 0f, SfPal.CYAN)
        for (k in 0..3) { seg(-w - 5f, -h - k, w + 5f, -h - k, SfPal.of('q')); seg(-w - 5f, h + k, w + 5f, h + k, SfPal.of('q')) }
        if (!g.flipped) {
            // Flèche courbe autour du sablier : tourner, dans l'un ou l'autre sens.
            arc(s, x, y, r * 1.15f, -55f, 230f, SfPal.YELLOW, 2)
            beacon(s, x + r * 1.15f, y, t)
        }
    }

    // ── Textes qui s'envolent, bandeau, début et fin ────────────────────────────

    private fun drawFloaters(s: SfScreen, time: Long) {
        floaters.removeAll { time - it.start > FLOAT_MS }
        for (f in floaters) {
            val p = (time - f.start).toFloat() / FLOAT_MS
            // Les dernières images clignotent : le texte s'efface sans fondu.
            if (p > .85f && (time / 40) % 2 == 0L) continue
            val number = f.text.firstOrNull()?.let { it.isDigit() || it == '-' || it == '+' || it == '−' } == true
            var scale = if (number) (if (f.big) 3 else 2) else (if (f.big) 2 else 1)
            while (scale > 1 && art.width(f.text, scale) > vw - 8) scale--
            val half = art.width(f.text, scale) / 2
            // Un petit rebond au départ, puis la montée.
            val pop = if (p < .12f) (1f - p / .12f) * 6f else 0f
            val x = f.x.roundToInt().coerceIn(half + 3, vw - half - 3)
            art.text(s, f.text, x, (f.y - p * 26f + pop).roundToInt() - 4 * scale, DgArt.snap(f.color), 1, scale)
        }
    }

    private fun drawBanner(s: SfScreen, time: Long) {
        val text = banner ?: return
        val age = time - bannerStart
        if (age > FLOAT_MS) { banner = null; return }
        if (age > FLOAT_MS * .85f && (time / 40) % 2 == 0L) return
        art.fit(s, text, vw / 2, sceneTop + 14, vw - 12, DgArt.snap(bannerColor))
    }

    private fun drawIntro(s: SfScreen) {
        val p = (elapsed().toFloat() / INTRO_MS).coerceIn(0f, 1f)
        DgGround.darken(s, 0, 0, vw, vh, .25f + .75f * p)
        val c = combat
        val res = if (c != null && c.ambush) R.string.roguelike_combat_ambush else R.string.roguelike_combat_start
        val text = context.getString(res)
        val scale = if (art.width(text, 3) <= vw - 12) 3 else 2
        art.text(s, text, vw / 2 + ((1f - p) * (1f - p) * -vw * .5f).toInt(), (sceneTop + sceneBottom) / 2 - 12, SfPal.FLAME, 1, scale)
    }

    private fun drawEndPanel(s: SfScreen, c: Combat, time: Long) {
        DgGround.darken(s, 0, 0, vw, vh, .3f)
        val cx = vw / 2; var y = (vh * .26f).toInt()
        if (c.phase == CombatPhase.VICTORY) {
            val r = c.rewards ?: return
            art.fit(s, context.getString(R.string.roguelike_combat_victory), cx, y, vw - 16, SfPal.YELLOW, 3)
            y += 44
            art.fit(s, context.getString(R.string.roguelike_combat_reward_gold, num(r.gold)), cx, y, vw - 16, SfPal.WHITE)
            y += 26
            if (r.equipment.isNotEmpty()) {
                art.text(s, context.resources.getQuantityString(R.plurals.roguelike_combat_reward_items, r.equipment.size, r.equipment.size), cx, y, SfPal.SKY, 1)
                y += 16
                // Le butin, en images.
                val shown = r.equipment.take(6)
                var x = cx - shown.size * 28 + 2
                for (item in shown) {
                    art.panel(s, x, y, 52, 52, DgArt.rarity(item), SfPal.BLACK)
                    s.blitC(art.itemSprite(item, 2), x + 26f, y + 26f)
                    x += 56
                }
            }
        } else art.fit(s, context.getString(R.string.roguelike_death_title), cx, y, vw - 16, SfPal.RED, 3)
        if ((time / 450) % 2 == 0L) art.text(s, context.getString(R.string.roguelike_combat_tap_continue), cx, (vh * .74f).toInt(), SfPal.PALE, 1)
    }

    // ── Toucher ─────────────────────────────────────────────────────────────────

    private var downX = 0f
    private var downY = 0f
    private var gestureConsumed = false
    private var gestureStage: Stage? = null

    private fun recognizeStrike(x: Float, y: Float, time: Long) {
        if (gestureConsumed || gestureStage != Stage.STRIKE_TIMING || stage != Stage.STRIKE_TIMING) return
        if (time < stageStart) return   // point d'avant la barre en cours (historique du toucher)
        val dx = x - downX
        val dy = y - downY
        val length = hypot(dx, dy)
        if (length <= 24f * density) return
        gestureConsumed = true
        val d = abs((time - stageStart).toFloat() / strikeMs() - STRIKE_CENTER)
        val directed = (dx * swipeDirection.dx + dy * swipeDirection.dy) / length >= .72f
        val timing = if (!directed) Timing.MISS else when {
            d <= strikePerfect() -> Timing.PERFECT
            d <= strikeGood() -> Timing.GOOD
            else -> Timing.MISS
        }
        if (doubleSwipe && swipeFirst == null) {
            // Premier glisser noté : la barre repart aussitôt dans une autre direction ; il faut lever le doigt (gestureConsumed reste vrai jusqu'au prochain appui)
            swipeFirst = timing
            enter(Stage.STRIKE_TIMING)
            return
        }
        // Les deux glissers comptent : le moins bon donne la note
        val first = swipeFirst
        swipeFirst = null
        resolveStrike(if (first != null) minOf(first, timing) else timing)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val c = combat ?: return false
        val gesture = relicGesture
        if (gesture != null && stage == Stage.STRIKE_TIMING) {
            relicGestureTouch(gesture, event)
            return true
        }
        val x = vx(event.x); val y = vy(event.y)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = x; downY = y
                gestureConsumed = false
                gestureStage = stage
                if (stage == Stage.CHOOSE) setPreview(previewAt(c, x, y))
                // La parade se joue à l'appui : c'est le geste le plus précis
                if (stage == Stage.ENEMY_WINDUP && parry == null) {
                    gestureConsumed = true
                    val delta = abs(event.eventTime - stageStart - windupMs())
                    parry = when {
                        delta <= perfectWindow() -> Timing.PERFECT
                        delta <= goodWindow()    -> Timing.GOOD
                        else                     -> Timing.MISS   // trop tôt ou trop tard, pas de second essai
                    }
                    when (parry) {
                        Timing.PERFECT -> showBanner(context.getString(R.string.roguelike_combat_parry_perfect), SfPal.YELLOW)
                        Timing.GOOD -> showBanner(context.getString(R.string.roguelike_combat_parry_good), SfPal.SKY)
                        else -> showBanner(context.getString(R.string.roguelike_combat_parry_miss), SfPal.FLAME)
                    }
                    postInvalidateOnAnimation()
                }
            }
            MotionEvent.ACTION_MOVE -> if (!gestureConsumed) {
                for (i in 0 until event.historySize) recognizeStrike(vx(event.getHistoricalX(i)), vy(event.getHistoricalY(i)), event.getHistoricalEventTime(i))
                recognizeStrike(x, y, event.eventTime)
                if (stage == Stage.CHOOSE && gestureStage == stage) setPreview(previewAt(c, x, y))
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                gestureConsumed = true
                setPreview(null)
            }
            MotionEvent.ACTION_UP -> {
                if (stage == Stage.CHOOSE) setPreview(null)
                recognizeStrike(x, y, event.eventTime)
                if (gestureConsumed || gestureStage != stage) return true
                val swipe = hypot(x - downX, y - downY) > 24f * density
                when (stage) {
                    Stage.CHOOSE -> if (!swipe) handleChooseTap(c, downX, downY)
                    Stage.END_PANEL -> if (!swipe) {
                        combat = null
                        onFinished?.invoke()
                    }
                    else -> {}
                }
            }
        }
        return true
    }

    /**
     * Le geste de la relique reçoit tous les doigts, chacun avec son identifiant ; tout ce qui
     * suit ce toucher est ignoré par le reste de l'écran.
     */
    private fun relicGestureTouch(gesture: TouchGesture, event: MotionEvent) {
        fun at(time: Long) = (time - stageStart).toFloat()
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureConsumed = true
                gestureStage = stage
                gesture.down(event.getPointerId(0), vx(event.x), vy(event.y), at(event.eventTime))
            }
            MotionEvent.ACTION_POINTER_DOWN ->
                gesture.down(event.getPointerId(index), vx(event.getX(index)), vy(event.getY(index)), at(event.eventTime))
            MotionEvent.ACTION_MOVE -> {
                for (h in 0 until event.historySize) for (p in 0 until event.pointerCount)
                    gesture.move(event.getPointerId(p), vx(event.getHistoricalX(p, h)), vy(event.getHistoricalY(p, h)), at(event.getHistoricalEventTime(h)))
                for (p in 0 until event.pointerCount)
                    gesture.move(event.getPointerId(p), vx(event.getX(p)), vy(event.getY(p)), at(event.eventTime))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                gesture.up(event.getPointerId(index), vx(event.getX(index)), vy(event.getY(index)), at(event.eventTime))
            MotionEvent.ACTION_CANCEL -> for (p in 0 until event.pointerCount)
                gesture.up(event.getPointerId(p), vx(event.getX(p)), vy(event.getY(p)), at(event.eventTime))
        }
        gesture.result?.let { finishRelicGesture(gesture, it) }
        postInvalidateOnAnimation()
    }

    /** Le coût de l'action sous le doigt, si elle est jouable : c'est l'aperçu de la barre d'ordre. */
    private fun previewAt(c: Combat, x: Float, y: Float): Double? {
        val slot = relicBtns.indexOfFirst { it.contains(x, y) }
        val relic = if (slot >= 0) c.hero.relicSlots[slot] else null
        return when {
            attackBtn.contains(x, y) -> c.attackCost()
            specialBtn.contains(x, y) && c.canUseSpecial() -> c.specialCost()
            relic != null && c.canCast(relic) -> c.relicCost(relic)
            else -> null
        }
    }

    private fun setPreview(cost: Double?) {
        if (cost == previewCost) return
        previewCost = cost
        postInvalidateOnAnimation()
    }

    private fun handleChooseTap(c: Combat, x: Float, y: Float) {
        // Un ennemi se vise en touchant sa silhouette ou sa barre de vie.
        val tappedEnemy = enemyRects.indices.firstOrNull { i ->
            val r = enemyRects[i]
            c.enemies[i].alive && x >= r.left - 6f && x <= r.right + 6f && y >= r.top - 6f && y <= r.bottom + 22f
        } ?: -1
        when {
            tappedEnemy >= 0 -> { target = tappedEnemy; invalidate() }
            attackBtn.contains(x, y) -> choose(Action.Attack)
            specialBtn.contains(x, y) && c.canUseSpecial() ->
                if (c.hero.archetype == Archetype.ROGUE || c.hero.archetype == Archetype.VAGABOND || c.hero.archetype == Archetype.BARBARIAN) choose(Action.Deadly) else useInstantSpecial(c)
            else -> {
                val slot = relicBtns.indexOfFirst { it.contains(x, y) }
                val relic = if (slot >= 0) c.hero.relicSlots[slot] else null
                if (relic != null && c.canCast(relic)) {
                    choose(Action.Cast(relic))
                }
            }
        }
    }
}
