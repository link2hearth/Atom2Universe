package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxGame
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Tous les textes du jeu. Chaque nom correspond à la chaîne Android `sf_<nom en minuscules>`. */
enum class SfText {
    TITLE_TOP, TITLE_BOTTOM, MENU_MISSIONS, MENU_ARCADE, MENU_BEST, SELECT_TITLE, LEVEL_EASY, LEVEL_NORMAL, LEVEL_HARD,
    MISSION_NUMBER, LAUNCH, RESUME, RESTART, QUIT, PAUSED, NEXT, RETRY, MENU, SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF,
    MISSION_1, MISSION_2, MISSION_3, MISSION_4, MISSION_5, MISSION_6, MISSION_7, MISSION_8,
    BRIEF_1, BRIEF_2, BRIEF_3, BRIEF_4, BRIEF_5, BRIEF_6, BRIEF_7, BRIEF_8,
    GOAL_BOSS, GOAL_CONVOY, GOAL_RAID, GOAL_DEFEND, GOAL_RESCUE, GOAL_TIMED,
    HUD_CONVOY, HUD_RAID, HUD_RESCUE, HUD_DEFEND, HUD_TIME,
    BOSS_MID, BOSS_1, BOSS_2, BOSS_3, BOSS_4, BOSS_5, BOSS_6, BOSS_7, BOSS_8,
    WARNING, OBJECTIVE_DONE, AUTO_BOMB, POP_BOMB, POP_LIFE, POP_RESCUED, WEAPON_VULCAN, WEAPON_LASER, WEAPON_HOMING,
    CLEARED, FAILED, FAIL_SHIP, FAIL_OBJECTIVE, FAIL_LINE, FAIL_TIME,
    TALLY_KILLS, TALLY_MEDALS, TALLY_GRAZE, TALLY_CHAIN, TALLY_NOMISS, TALLY_TOTAL, TALLY_NEUTRINOS, RANK, NEW_BEST, NUMBER, PERCENT,
    ARCADE_ZONE, ARCADE_OVER, ARCADE_DONE,
    HELP_TITLE, HELP_MOVE, HELP_CORE, HELP_GRAZE, HELP_POW, HELP_OPTION, HELP_BOMB, HELP_MEDAL,
    LEVEL_CHIP, MENU_HANGAR, SKIN_1, SKIN_2, SKIN_3, SKIN_4, SKIN_5, SKIN_6, SKIN_7, SKIN_8,
    SKIN_9, SKIN_10, SKIN_11, SKIN_12, SKIN_13, HULL_1, HULL_2, HULL_3, HULL_4, HULL_5, HULL_6,
    SHOP_SHIPS, SHOP_COLORS, OPTIONS, FPS, FPS_60, FPS_120, FPS_MAX,
    MISSION_9, MISSION_10, MISSION_11, MISSION_12, BRIEF_9, BRIEF_10, BRIEF_11, BRIEF_12,
    GOAL_SQUADS, GOAL_GOLD, GOAL_CARAVAN, HUD_SQUADS, HUD_GOLD, BOSS_9, BOSS_10, BOSS_11, BOSS_12,
    POP_SQUAD, POP_GOLD, WEAPON_WAVE, WEAPON_SPARK, WEAPON_PRISM, WEAPON_NOVA, WEAPON_BLADE,
    MENU_MODES, MODE_RUSH, MODE_CARAVAN, BRIEF_RUSH, BRIEF_CARAVAN, HELP_SQUAD, HELP_BEAM, SKY, SKY_CLASSIC, SKY_NEBULA,
    HULL_7, HULL_8, HULL_9, HULL_10, HULL_11, HULL_12, SHIPS_STYLE, STYLE_CLASSIC, STYLE_VOID,
    VHULL_1, VHULL_2, VHULL_3, VHULL_4, VHULL_5, VHULL_6, VHULL_7, VHULL_8, VHULL_9, STYLE_VOXEL,
    XHULL_1, XHULL_2, XHULL_3, XHULL_4, XHULL_5, XHULL_6, XHULL_7, XHULL_8, XHULL_9, XHULL_10, XHULL_11, XHULL_12,
    SKIN_14, SKIN_15, SKIN_16, SKIN_17, SKIN_18, SKIN_19, SKIN_20, SKIN_21, SKIN_22, SKIN_23, SKIN_24, SKIN_25, MUSIC_STYLE, MUSIC_CLASSIC, MUSIC_ORIGINAL
}

/** La progression sauvegardée. */
class SfProgress {
    /** Rang obtenu par mission : 0 jamais finie, puis 1 (C) à 4 (S). */
    val rank = IntArray(SfMissions.ALL.size)
    val best = IntArray(SfMissions.ALL.size)
    /** Meilleur score de chaque défi (Boss Rush, Caravane). */
    val modeBest = IntArray(SfMissions.MODES.size)
    var arcadeBest = 0
    var level = SfLevel.NORMAL.ordinal
    var sound = true
    var music = true
    /** Les morceaux : vrai les classiques, faux les originaux. */
    var classic = true
    /** Cristaux ramassés en mission, à dépenser au hangar. */
    var crystals = 0
    var skin = 0
    var hull = 0
    /** Coques possédées, un bit chacune ; la première de chaque collection est offerte. */
    var ownedHulls = GIFT_HULLS
    /** Les dessins des vaisseaux : 0 ceux du pack habituel, 1 la version Void (ennemis, boss et coques du hangar), 2 les coques voxel (ennemis du pack habituel). */
    var style = 0
    /** Cadence d'affichage en mission : 0 pour 60 images par seconde, 1 pour 120, 2 sans limite. */
    var fps = 0
    /** Le fond : 0 la nébuleuse calculée, 1 les nébuleuses peintes là où un décor en a une. */
    var sky = 0
    /** Livrées possédées, un bit chacune ; la première est offerte. */
    var owned = 1
    val cleared: Int get() = rank.count { it > 0 }

    companion object {
        /** Les coques offertes : la première de chaque collection. */
        val GIFT_HULLS: Long = SfArt.FIRST_OF_STYLE.fold(0L) { m, i -> m or (1L shl i) }
    }
}

/** L'hôte Android : sons, musique, sauvegarde, neutrinos. */
interface SfHost : SfOut {
    /** Piste à jouer en boucle (-1 : silence). */
    fun music(track: Int)
    /** L'intensité de la musique, de 0 (calme) à 3 (déluge). */
    fun musicIntensity(level: Int) {}
    fun save(p: SfProgress)
    /** Une mission de campagne est réussie ; rend les neutrinos gagnés. */
    fun missionReward(index: Int, firstTime: Boolean): Int
    /** Une partie d'arcade se termine après [zones] zones franchies ; rend les neutrinos gagnés. */
    fun arcadeReward(zones: Int): Int
    fun audioChanged(p: SfProgress)
    fun exit()
}

/** Le jeu entier : menus, mission en cours, pause, résultats. Dessine dans [screen]. */
class SfApp(private val art: SfArt, private val font: PxFont, private val host: SfHost, val progress: SfProgress, height: Int) : PxGame {
    enum class Mode { TITLE, SELECT, BRIEF, HELP, SHOP, OPTIONS, MODES, PLAY, PAUSE, RESULT, FAILED }

    override val screen = PxScreen(W, height)
    var mode = Mode.TITLE; private set
    var world: SfWorld? = null; private set
    private val h get() = screen.h
    private var clock = 0f
    private var acc = 0f
    private var track = -2
    init { art.painted = progress.sky == 1; art.void = progress.style == SfArt.STYLE_VOID }
    // Tout est tiré au hasard à chaque lancement : le ciel du titre comme celui des missions.
    private var back = SfBackdrop(SfScene.TITLE, W, Random.nextInt(), art)
    private var seed = Random.nextInt(1, 1 shl 20)

    private var selected = 0
    private var arcade = false
    private var arcadeZone = 0
    /** Le défi en cours (0 Boss Rush, 1 Caravane), -1 hors défi. */
    private var special = -1
    /** La liste déroulante ouverte (0 : aucune). */
    private var openMenu = 0
    private var shopTab = 0; private var shopPick = -1
    private var overlay: (() -> Unit)? = null

    init { art.dress(progress.hull, progress.skin) }
    private var modeT = 0f

    // Bilan de fin de mission.
    private var tallyBonus = 0; private var tallyRank = 0; private var tallyNeutrinos = 0; private var tallyBest = false
    private var tallyKills = 0; private var tallyDone = false

    // Doigts.
    private var moveId = -1; private var lastX = 0f; private var lastY = 0f
    private var tapId = -1; private var tapX = 0f; private var tapY = 0f; private var tapT = 0f

    private class Btn(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit)
    private val buttons = ArrayList<Btn>()

    override val shake: Float get() = if (mode == Mode.PLAY) world?.shake ?: 0f else 0f
    /** Vrai tant qu'une mission se joue : l'hôte garde alors l'écran pour lui (pas de geste système). */
    val playing: Boolean get() = mode == Mode.PLAY
    /** Images par seconde utiles : le choix du joueur en mission (0 = sans limite), 30 dans les menus, presque rien en pause. */
    override val frameRate: Int get() = when (mode) {
        Mode.PLAY, Mode.RESULT, Mode.FAILED -> when (progress.fps) { 0 -> 60; 1 -> 120; else -> 0 }
        Mode.PAUSE -> 15
        else -> 30
    }

    override fun resize(width: Int, height: Int) { screen.resize(height); world?.resize(screen.h) }

    // ═══ Boucle ═══════════════════════════════════════════════════════════════════════════════

    /** Avance du temps réel écoulé, par pas fixes, puis redessine. */
    override fun frame(elapsed: Float) {
        acc = min(acc + elapsed, STEP * 6)
        while (acc >= STEP) { acc -= STEP; step(STEP) }
        draw()
    }

    fun step(dt: Float) {
        clock += dt; modeT += dt; tapT += dt
        val w = world
        when (mode) {
            Mode.PLAY -> if (w != null) {
                w.step(dt)
                if (w.status == SfWorld.Status.CLEARED && w.ended > 2.2f) finish(w)
                else if (w.status == SfWorld.Status.FAILED && w.ended > 1.6f) lose(w)
                music(if (w.status != SfWorld.Status.PLAYING) -1 else if (w.script.bossFight) TRACK_BOSS else w.mission.track)
                host.musicIntensity(w.musicLevel)
            }
            Mode.RESULT, Mode.FAILED -> w?.step(dt)
            Mode.PAUSE -> Unit
            // L'accueil respire : une vingtaine de secondes posée, une vingtaine pleine.
            else -> { back.update(dt); music(TRACK_TITLE); host.musicIntensity(if ((clock / 20f).toInt() % 2 == 0) 1 else 2) }
        }
    }

    private fun music(t: Int) { if (t != track) { track = t; host.music(t) } }

    private fun go(m: Mode) { mode = m; modeT = 0f; openMenu = 0; shopPick = -1; moveId = -1; tapId = -1 }

    // ═══ Déroulement ══════════════════════════════════════════════════════════════════════════

    private fun start(index: Int, carry: SfCarry?) {
        selected = index; special = -1
        launch(SfMissions.ALL[index], carry)
    }

    /** Un défi : Boss Rush (on part avec l'arme déjà au niveau 3) ou Caravane. */
    private fun startMode(k: Int) {
        arcade = false; special = k
        val lives = SfLevel.entries[progress.level].lives
        launch(SfMissions.MODES[k], if (k == 0) SfCarry(lives = lives, power = 3) else SfCarry(lives = lives))
    }

    private fun launch(m: SfMission, carry: SfCarry?) {
        world = SfWorld(art, font, host, SfLevel.entries[progress.level], m, h, seed++ * 7919 + m.index, carry)
        tallyDone = false
        host.sfx(Sfx.START)
        go(Mode.PLAY)
    }

    /** Fin d'un défi, gagné ou non : record et neutrinos (une zone pour deux boss, ou par tranche de 150 000 points). */
    private fun endMode(w: SfWorld): Int {
        tallyBest = w.score > progress.modeBest[special]
        progress.modeBest[special] = max(progress.modeBest[special], w.score)
        host.save(progress)
        return host.arcadeReward(if (special == 0) w.bossesDown / 2 else min(5, w.score / 150_000))
    }

    private fun restart() = when {
        special >= 0 -> startMode(special)
        arcade -> { arcadeZone = 0; start(0, SfCarry(lives = SfLevel.entries[progress.level].lives)) }
        else -> start(selected, null)
    }

    private fun leave() { if (arcade || special >= 0) toTitle() else { world = null; go(Mode.SELECT) } }

    private fun finish(w: SfWorld) {
        tallyKills = (w.killRatio * 100).roundToInt()
        tallyBonus = tallyKills * 200 + (if (w.deaths == 0) 20000 else 0) + w.lives * 3000 + w.bombs * 1000
        w.addScore(tallyBonus)
        tallyRank = w.rank()
        val i = w.mission.index
        progress.crystals += w.medals
        if (special >= 0) {
            tallyNeutrinos = endMode(w)
        } else if (arcade) {
            host.save(progress)
            arcadeZone++
            tallyBest = false
            tallyNeutrinos = if (arcadeZone >= SfMissions.ALL.size) endArcade(w) else 0
        } else {
            val first = progress.rank[i] == 0
            tallyBest = w.score > progress.best[i]
            progress.best[i] = max(progress.best[i], w.score); progress.rank[i] = max(progress.rank[i], tallyRank)
            tallyNeutrinos = host.missionReward(i, first)
            host.save(progress)
        }
        music(TRACK_CLEAR)
        go(Mode.RESULT)
    }

    private fun lose(w: SfWorld) {
        tallyNeutrinos = if (special >= 0) endMode(w) else if (arcade) endArcade(w) else 0
        progress.crystals += w.medals
        host.save(progress)
        music(TRACK_FAIL)
        go(Mode.FAILED)
    }

    private fun endArcade(w: SfWorld): Int {
        tallyBest = w.score > progress.arcadeBest
        progress.arcadeBest = max(progress.arcadeBest, w.score)
        host.save(progress)
        return host.arcadeReward(arcadeZone)
    }

    private fun toTitle() { world = null; back = SfBackdrop(SfScene.TITLE, W, Random.nextInt(), art); go(Mode.TITLE) }

    /** Bouton retour du système. */
    fun onBack() {
        when (mode) {
            Mode.TITLE -> host.exit()
            Mode.SELECT, Mode.HELP, Mode.SHOP, Mode.OPTIONS, Mode.MODES -> go(Mode.TITLE)
            Mode.BRIEF -> go(Mode.SELECT)
            Mode.PLAY -> pause()
            Mode.PAUSE -> go(Mode.PLAY)
            Mode.RESULT, Mode.FAILED -> leave()
        }
        host.sfx(Sfx.BACK)
    }

    /** L'application passe en arrière-plan : une mission en cours se met en pause. */
    override fun pause() { if (mode == Mode.PLAY && world?.status == SfWorld.Status.PLAYING) { go(Mode.PAUSE); host.music(-1); track = -2 } }

    // ═══ Doigts ═══════════════════════════════════════════════════════════════════════════════

    override fun pointerDown(id: Int, x: Float, y: Float) {
        val w = world
        if (mode == Mode.PLAY && w != null) {
            if (x > W - 26 && y < 24) { pause(); host.sfx(Sfx.UI); return }
            if (x < 62 && y > 12f && y < 36f) { w.bombAsked = true; return }
            if (moveId == -1) { moveId = id; lastX = x; lastY = y }
            else { tapId = id; tapX = x; tapY = y; tapT = 0f }
        } else { tapId = id; tapX = x; tapY = y; tapT = 0f }
    }

    override fun pointerMove(id: Int, x: Float, y: Float) {
        val w = world ?: return
        if (mode == Mode.PLAY && id == moveId) {
            w.moveX += (x - lastX) * DRAG; w.moveY += (y - lastY) * DRAG
            lastX = x; lastY = y
        }
    }

    override fun pointerUp(id: Int, x: Float, y: Float) {
        if (id == moveId) { moveId = -1; return }
        if (id != tapId) return
        tapId = -1
        if (mode == Mode.PLAY) {
            // Un second doigt qui tapote, n'importe où : la bombe.
            if (tapT < .35f && abs(x - tapX) < 14f && abs(y - tapY) < 14f) world?.bombAsked = true
            return
        }
        if (abs(x - tapX) > 16f || abs(y - tapY) > 16f) return
        // Le dernier bouton dessiné est au-dessus : c'est lui qui prend l'appui (liste déroulante).
        for (b in buttons.asReversed()) if (x >= b.x && x < b.x + b.w && y >= b.y && y < b.y + b.h) { b.action(); return }
    }

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    fun draw() {
        buttons.clear()
        overlay = null
        val s = screen
        when (mode) {
            Mode.SHOP -> drawShop(s)
            Mode.OPTIONS -> drawOptions(s)
            Mode.TITLE -> drawTitle(s)
            Mode.SELECT -> drawSelect(s)
            Mode.BRIEF -> drawBrief(s)
            Mode.HELP -> drawHelp(s)
            Mode.MODES -> drawModes(s)
            Mode.PLAY -> { world?.draw(s); s.text(font, "II", W - 14, 6, PxPal.GREY, 0, 1, PxPal.BLACK) }
            Mode.PAUSE -> { world?.draw(s); drawPause(s) }
            Mode.RESULT -> { world?.draw(s); drawResult(s) }
            Mode.FAILED -> { world?.draw(s); drawFailed(s) }
        }
        // La liste déroulante passe par-dessus tout le reste, et prend les appuis en premier.
        overlay?.invoke()
    }

    private fun t(text: SfText, vararg args: Any) = host.text(text, *args)

    /** Un bouton à sa largeur naturelle. [align] : 0 calé à gauche sur [x], 2 calé à droite. */
    private fun button(s: PxScreen, label: String, x: Int, y: Int, align: Int = 0, primary: Boolean = false, action: () -> Unit): Int {
        val str = font.prepare(label)
        val bw = font.width(str) + 18; val bh = 19
        val x0 = if (align == 2) x - bw else if (align == 1) x - bw / 2 else x
        val face = if (primary) PxPal.ORANGE else PxPal.SLATE
        s.rect(x0, y, bw, bh, PxPal.BLACK)
        s.rect(x0 + 1, y + 1, bw - 2, bh - 2, face)
        s.rect(x0 + 1, y + 1, bw - 2, 1, if (primary) PxPal.CREAM else PxPal.GREY)
        s.rect(x0 + 1, y + 1, 1, bh - 2, if (primary) PxPal.CREAM else PxPal.GREY)
        s.rect(x0 + 1, y + bh - 3, bw - 2, 2, if (primary) PxPal.FLAME else PxPal.NAVY)
        s.rect(x0 + bw - 2, y + 1, 1, bh - 2, if (primary) PxPal.FLAME else PxPal.NAVY)
        s.text(font, str, x0 + 9, y + 5, if (primary) PxPal.BLACK else PxPal.WHITE)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(Sfx.UI); action() })
        return bw
    }

    private fun panel(s: PxScreen, x: Int, y: Int, w: Int, hh: Int) {
        s.rect(x, y, w, hh, PxPal.BLACK); s.rect(x + 1, y + 1, w - 2, hh - 2, PxPal.NAVY)
        s.frame(x + 2, y + 2, w - 4, hh - 4, PxPal.SLATE)
    }

    /** Grand titre à bandes de couleur, comme une borne d'arcade. */
    private fun logo(s: PxScreen, text: String, cx: Int, y: Int, scale: Int, ramp: String) {
        val str = font.prepare(text)
        var x = cx - font.width(str) * scale / 2
        for (ch in str) {
            val g = font.glyph(ch)
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) {
                s.rect(x + gx * scale + scale / 2, y + gy * scale + scale / 2, scale, scale, PxPal.BLACK)
            }
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) {
                s.rect(x + gx * scale, y + gy * scale, scale, scale, PxPal.of(ramp[(gy * ramp.length / g.h).coerceAtMost(ramp.length - 1)]))
                s.rect(x + gx * scale, y + gy * scale, scale, 1, PxPal.WHITE.takeIf { gy == 0 } ?: PxPal.of(ramp[(gy * ramp.length / g.h).coerceAtMost(ramp.length - 1)]))
            }
            x += (g.w + 1) * scale
        }
    }

    private fun drawTitle(s: PxScreen) {
        back.draw(s)
        val top = h / 7
        logo(s, t(SfText.TITLE_TOP), W / 2, top, 7, "ccbbaa9")
        logo(s, t(SfText.TITLE_BOTTOM), W / 2, top + 58, 7, "kkjjiih")
        // Une petite scène : le vaisseau qui monte, deux adversaires qui passent.
        val py = h * .56f + sin(clock * 1.7f) * 5f
        art.drawShip(s, W / 2f, py, 5, clock, sin(clock * .8f) * .6f)
        art.foe("grunt", 0)?.let { s.blitC(it, 70f + sin(clock * .9f) * 26f, h * .40f) }
        art.foe("swoop", 0)?.let { s.blitC(it, 290f + sin(clock * 1.1f + 2f) * 22f, h * .43f) }
        val y = (h * .68f).toInt()
        button(s, t(SfText.MENU_MISSIONS), 40, y, primary = true) { arcade = false; special = -1; go(Mode.SELECT) }
        s.text(font, t(SfText.MISSION_NUMBER, progress.cleared, SfMissions.ALL.size), 40, y + 25, PxPal.GREY)
        button(s, t(SfText.MENU_ARCADE), 40, y + 50) { arcade = true; arcadeZone = 0; start(0, SfCarry(lives = SfLevel.entries[progress.level].lives)) }
        if (progress.arcadeBest > 0) s.text(font, t(SfText.MENU_BEST, progress.arcadeBest), 40, y + 75, PxPal.GREY)
        button(s, t(SfText.MENU_MODES), 40, y + 100) { go(Mode.MODES) }
        button(s, t(SfText.MENU_HANGAR), W - 40, y + 50, align = 2) { go(Mode.SHOP) }
        levelChip(s, W - 40, y)
        button(s, "◀", 12, 12) { host.exit() }
        val bw = button(s, "?", W - 12, 12, align = 2) { go(Mode.HELP) }
        gearButton(s, W - 12 - bw - 6, 12) { go(Mode.OPTIONS) }
    }

    /** La difficulté : un seul bouton qui montre la valeur et déroule la liste sous le doigt. */
    private fun levelChip(s: PxScreen, right: Int, y: Int) =
        dropdown(s, 1, t(SfText.LEVEL_CHIP) + " ", SfLevel.entries.map { t(it.label) }, progress.level, right, y) { progress.level = it; host.save(progress) }

    /** Un choix à plusieurs valeurs : un bouton qui montre la valeur, et sa liste qui passe par-dessus tout. */
    private fun dropdown(s: PxScreen, id: Int, prefix: String, options: List<String>, current: Int, right: Int, y: Int, pick: (Int) -> Unit) {
        button(s, prefix + options[current] + " ▼", right, y, align = 2) { openMenu = if (openMenu == id) 0 else id }
        if (openMenu != id) return
        overlay = {
            val width = options.maxOf { font.width(font.prepare(it)) } + 22
            val x0 = right - width; val y0 = y + 22
            // Un appui à côté referme la liste sans rien toucher d'autre.
            buttons.add(Btn(0, 0, W, h) { openMenu = 0 })
            s.rect(x0 - 2, y0 - 2, width + 4, options.size * 20 + 10, PxPal.BLACK)
            panel(s, x0, y0, width, options.size * 20 + 6)
            for ((i, label) in options.withIndex()) {
                val yy = y0 + 4 + i * 20
                if (i == current) s.rect(x0 + 3, yy, width - 6, 18, PxPal.SLATE)
                s.text(font, label, x0 + 10, yy + 5, if (i == current) PxPal.YELLOW else PxPal.WHITE)
                buttons.add(Btn(x0, yy, width, 20) { pick(i); openMenu = 0; host.sfx(Sfx.UI) })
            }
        }
    }

    /** Le bouton des options : une roue crantée. */
    private fun gearButton(s: PxScreen, right: Int, y: Int, action: () -> Unit) {
        val bw = 21; val bh = 19; val x0 = right - bw
        s.rect(x0, y, bw, bh, PxPal.BLACK)
        s.rect(x0 + 1, y + 1, bw - 2, bh - 2, PxPal.SLATE)
        s.rect(x0 + 1, y + 1, bw - 2, 1, PxPal.GREY); s.rect(x0 + 1, y + 1, 1, bh - 2, PxPal.GREY)
        s.rect(x0 + 1, y + bh - 3, bw - 2, 2, PxPal.NAVY); s.rect(x0 + bw - 2, y + 1, 1, bh - 2, PxPal.NAVY)
        for ((gy, row) in GEAR.withIndex()) for ((gx, c) in row.withIndex()) if (c == '#') s.px(x0 + 5 + gx, y + 4 + gy, PxPal.WHITE)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(Sfx.UI); action() })
    }

    private fun drawOptions(s: PxScreen) {
        back.draw(s)
        button(s, "◀", 12, 12) { go(Mode.TITLE) }
        s.text(font, t(SfText.OPTIONS), W / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        panel(s, 24, 60, W - 48, 196)
        audioButtons(s, W - 40, 74)
        s.text(font, t(SfText.FPS), 40, 130, PxPal.PALE)
        dropdown(s, 2, "", listOf(t(SfText.FPS_60), t(SfText.FPS_120), t(SfText.FPS_MAX)), progress.fps.coerceIn(0, 2), W - 40, 124) { progress.fps = it; host.save(progress) }
        s.text(font, t(SfText.SKY), 40, 160, PxPal.PALE)
        // Le fond derrière les options change aussitôt : on voit ce qu'on choisit.
        dropdown(s, 3, "", listOf(t(SfText.SKY_CLASSIC), t(SfText.SKY_NEBULA)), progress.sky.coerceIn(0, 1), W - 40, 154) {
            progress.sky = it; art.painted = it == 1; back = SfBackdrop(SfScene.TITLE, W, Random.nextInt(), art); host.save(progress)
        }
        s.text(font, t(SfText.SHIPS_STYLE), 40, 190, PxPal.PALE)
        // Changer de style change aussi de coque : celle qu'on portait dans l'autre style reste au hangar.
        dropdown(s, 4, "", listOf(t(SfText.STYLE_CLASSIC), t(SfText.STYLE_VOID), t(SfText.STYLE_VOXEL)), progress.style.coerceIn(0, 2), W - 40, 184) {
            progress.style = it; art.void = it == SfArt.STYLE_VOID
            if (SfArt.HULLS[progress.hull].style != it) progress.hull = SfArt.FIRST_OF_STYLE[it]
            art.dress(progress.hull, progress.skin); host.save(progress)
        }
        s.text(font, t(SfText.MUSIC_STYLE), 40, 220, PxPal.PALE)
        dropdown(s, 5, "", listOf(t(SfText.MUSIC_CLASSIC), t(SfText.MUSIC_ORIGINAL)), if (progress.classic) 0 else 1, W - 40, 214) {
            progress.classic = it == 0; host.save(progress); host.audioChanged(progress)
        }
    }

    private fun unlocked(lock: Int) = when (lock) {
        SfArt.LOCK_CLEAR -> progress.cleared == SfMissions.ALL.size
        SfArt.LOCK_RANK -> progress.rank.all { it >= 3 }
        else -> true
    }

    /** Le hangar : des coques et des livrées, payées en cristaux ramassés en mission. */
    private fun drawShop(s: PxScreen) {
        back.draw(s)
        button(s, "◀", 12, 12) { go(Mode.TITLE) }
        s.text(font, t(SfText.MENU_HANGAR), W / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        val purse = t(SfText.NUMBER, progress.crystals)
        s.text(font, purse, W - 14, 18, PxPal.AQUA, 2, 1, PxPal.BLACK)
        s.blitC(art.medal[0], W - 20f - font.width(font.prepare(purse)), 21f)
        val tabW = button(s, t(SfText.SHOP_SHIPS), 12, 40, primary = shopTab == 0) { shopTab = 0; shopPick = -1 }
        button(s, t(SfText.SHOP_COLORS), 12 + tabW + 6, 40, primary = shopTab == 1) { shopTab = 1; shopPick = -1 }
        val ships = shopTab == 0
        // Ce qui se mérite par un exploit n'apparaît même pas tant que l'exploit n'est pas fait.
        val shown = (0 until if (ships) SfArt.HULLS.size else SfArt.SKINS.size).filter {
            unlocked(if (ships) SfArt.HULLS[it].lock else SfArt.SKINS[it].lock) && (!ships || SfArt.HULLS[it].style == progress.style)
        }
        val top = 66
        if (ships) hullGrid(s, shown, top) else skinGrid(s, SfArt.SKIN_ORDER.filter { it in shown }, top)
    }

    /**
     * Les livrées, en grille de quatre : la coque portée peinte dans chaque livrée, le nom, puis le prix ou la coche.
     * Toucher une livrée possédée la porte ; une autre montre son prix, qui l'achète d'un second appui.
     */
    private fun skinGrid(s: PxScreen, shown: List<Int>, top: Int) {
        val cols = 4; val gap = 4
        val tw = (W - 24 - gap * (cols - 1)) / cols
        val rows = (shown.size + cols - 1) / cols
        val th = min(92, (h - top - 4) / rows - gap)
        for ((k, i) in shown.withIndex()) {
            val x = 12 + (k % cols) * (tw + gap); val y = top + (k / cols) * (th + gap)
            val skin = SfArt.SKINS[i]
            val has = progress.owned shr i and 1 == 1
            val worn = i == progress.skin
            val cx = x + tw / 2
            panel(s, x, y, tw, th)
            if (worn) s.frame(x + 1, y + 1, tw - 2, th - 2, PxPal.YELLOW)
            // Le vaisseau au-dessus du nom, rogné au bord de la tuile s'il est plus grand qu'elle.
            blitIn(s, art.preview(progress.hull, i, clock), cx, y + (th - 22) / 2 + 2, x + 2, y + 2, x + tw - 2, y + th - 22)
            s.text(font, t(skin.name), cx, y + th - 21, if (has) PxPal.WHITE else PxPal.PALE, 1)
            buttons.add(Btn(x, y, tw, th) {
                if (has) { progress.skin = i; art.dress(progress.hull, progress.skin); host.save(progress) } else shopPick = i
                host.sfx(Sfx.UI)
            })
            val by = y + th - 11
            when {
                worn -> check(s, cx, by)
                has -> Unit
                shopPick == i && progress.crystals >= skin.price -> {
                    // Deuxième appui, sur le prix cette fois : l'achat est fait.
                    button(s, t(SfText.NUMBER, skin.price), cx, y + th - 22, align = 1, primary = true) {
                        progress.crystals -= skin.price
                        progress.owned = progress.owned or (1 shl i); progress.skin = i
                        art.dress(progress.hull, progress.skin); shopPick = -1; host.sfx(Sfx.EXTEND); host.save(progress)
                    }
                }
                else -> {
                    val label = t(SfText.NUMBER, skin.price)
                    val lw = font.width(font.prepare(label)) + 10
                    s.blitC(art.medal[0], cx - lw / 2f + 3f, by + 2f)
                    s.text(font, label, cx - lw / 2 + 10, by - 1, if (progress.crystals >= skin.price) PxPal.AQUA else PxPal.STEEL)
                }
            }
        }
    }

    /** Le dessin [sp] centré sur ([cx], [cy]), sans rien poser hors du cadre ([x0], [y0]) – ([x1], [y1]) exclus. */
    private fun blitIn(s: PxScreen, sp: PxSprite, cx: Int, cy: Int, x0: Int, y0: Int, x1: Int, y1: Int) {
        val ox = cx - sp.w / 2; val oy = cy - sp.h / 2
        for (yy in maxOf(y0, oy, 0) until minOf(y1, oy + sp.h, s.h)) for (xx in maxOf(x0, ox, 0) until minOf(x1, ox + sp.w, s.w)) {
            val c = sp.px[(yy - oy) * sp.w + xx - ox]
            if (c != 0) s.px(xx, yy, c)
        }
    }

    /** La coche jaune d'une coque ou d'une livrée portée, centrée en ([cx], [cy]). */
    private fun check(s: PxScreen, cx: Int, cy: Int) {
        s.line(cx - 4, cy, cx - 1, cy + 3, PxPal.YELLOW); s.line(cx - 1, cy + 3, cx + 6, cy - 4, PxPal.YELLOW)
        s.line(cx - 4, cy + 1, cx - 1, cy + 4, PxPal.YELLOW); s.line(cx - 1, cy + 4, cx + 6, cy - 3, PxPal.YELLOW)
    }

    /** Les coques, en grille de trois : l'aperçu dans la livrée portée, le nom, puis le prix ou la coche. */
    private fun hullGrid(s: PxScreen, shown: List<Int>, top: Int) {
        val cols = 3; val gap = 4
        val tw = (W - 24 - gap * (cols - 1)) / cols
        val rows = (shown.size + cols - 1) / cols
        val th = min(92, (h - top - 4) / rows - gap)
        for ((k, i) in shown.withIndex()) {
            val x = 12 + (k % cols) * (tw + gap); val y = top + (k / cols) * (th + gap)
            val hull = SfArt.HULLS[i]
            val has = progress.ownedHulls shr i and 1L == 1L
            val worn = i == progress.hull
            val cx = x + tw / 2
            panel(s, x, y, tw, th)
            if (worn) s.frame(x + 1, y + 1, tw - 2, th - 2, PxPal.YELLOW)
            s.blitC(art.preview(i, progress.skin, clock), cx.toFloat(), y + (th - 22) / 2f + 3f)
            s.text(font, t(hull.name), cx, y + th - 21, if (has) PxPal.WHITE else PxPal.PALE, 1)
            buttons.add(Btn(x, y, tw, th) {
                if (has) { progress.hull = i; art.dress(progress.hull, progress.skin); host.sfx(Sfx.UI); host.save(progress) }
                else { shopPick = i; host.sfx(Sfx.UI) }
            })
            val by = y + th - 11
            when {
                worn -> { s.line(cx - 4, by, cx - 1, by + 3, PxPal.YELLOW); s.line(cx - 1, by + 3, cx + 6, by - 4, PxPal.YELLOW); s.line(cx - 4, by + 1, cx - 1, by + 4, PxPal.YELLOW); s.line(cx - 1, by + 4, cx + 6, by - 3, PxPal.YELLOW) }
                has -> Unit
                shopPick == i && progress.crystals >= hull.price -> {
                    // Deuxième appui, sur le prix cette fois : l'achat est fait.
                    button(s, t(SfText.NUMBER, hull.price), cx, y + th - 22, align = 1, primary = true) {
                        progress.crystals -= hull.price
                        progress.ownedHulls = progress.ownedHulls or (1L shl i); progress.hull = i
                        art.dress(progress.hull, progress.skin); shopPick = -1; host.sfx(Sfx.EXTEND); host.save(progress)
                    }
                }
                else -> {
                    val label = t(SfText.NUMBER, hull.price)
                    val lw = font.width(font.prepare(label)) + 10
                    s.blitC(art.medal[0], cx - lw / 2f + 3f, by + 2f)
                    s.text(font, label, cx - lw / 2 + 10, by - 1, if (progress.crystals >= hull.price) PxPal.AQUA else PxPal.STEEL)
                }
            }
        }
    }

    private fun audioButtons(s: PxScreen, right: Int, y: Int) {
        button(s, t(if (progress.sound) SfText.SOUND_ON else SfText.SOUND_OFF), right, y, align = 2) { progress.sound = !progress.sound; host.save(progress); host.audioChanged(progress) }
        button(s, t(if (progress.music) SfText.MUSIC_ON else SfText.MUSIC_OFF), right, y + 25, align = 2) { progress.music = !progress.music; host.save(progress); host.audioChanged(progress) }
    }

    private fun drawSelect(s: PxScreen) {
        back.draw(s)
        button(s, "◀", 12, 12) { go(Mode.TITLE) }
        s.text(font, t(SfText.SELECT_TITLE), W / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        val rowH = min(58, (h - 60) / SfMissions.ALL.size)
        for ((i, m) in SfMissions.ALL.withIndex()) {
            val y = 46 + i * rowH
            val open = i == 0 || progress.rank[i - 1] > 0
            panel(s, 12, y, W - 24, rowH - 4)
            val mid = y + (rowH - 4) / 2
            s.text(font, (i + 1).toString().padStart(2, '0'), 22, mid - 7, if (open) PxPal.YELLOW else PxPal.STEEL, 0, 2)
            if (!open) { s.text(font, "? ? ?", 56, mid - 3, PxPal.STEEL); continue }
            s.text(font, t(m.title), 56, mid - 9, PxPal.WHITE)
            s.text(font, if (progress.best[i] > 0) t(SfText.NUMBER, progress.best[i]) else "-", 56, mid + 3, PxPal.GREY)
            if (progress.rank[i] > 0) s.text(font, RANKS[progress.rank[i]].toString(), W - 34, mid - 7, RANK_COLORS[progress.rank[i]], 1, 2, PxPal.BLACK)
            buttons.add(Btn(12, y, W - 24, rowH - 4) { selected = i; host.sfx(Sfx.UI); go(Mode.BRIEF) })
        }
    }

    private fun drawBrief(s: PxScreen) {
        back.draw(s)
        val m = SfMissions.ALL[selected]
        button(s, "◀", 12, 12) { go(Mode.SELECT) }
        s.text(font, t(SfText.MISSION_NUMBER, selected + 1, SfMissions.ALL.size), W / 2, 50, PxPal.YELLOW, 1)
        s.text(font, t(m.title), W / 2, 66, PxPal.WHITE, 1, 2, PxPal.BLACK)
        panel(s, 24, 100, W - 48, 150)
        val used = s.paragraph(font, t(m.brief), 36, 114, W - 72, PxPal.PALE)
        s.paragraph(font, t(m.objective.goal, m.quota, m.total, m.total / 60), 36, 114 + used + 10, W - 72, PxPal.AQUA)
        levelChip(s, W - 24, 266)
        button(s, t(SfText.LAUNCH), W - 24, h - 60, align = 2, primary = true) { start(selected, null) }
    }

    /** Les défis : une carte par mode, avec son record ; un appui lance la partie. */
    private fun drawModes(s: PxScreen) {
        back.draw(s)
        button(s, "◀", 12, 12) { go(Mode.TITLE) }
        s.text(font, t(SfText.MENU_MODES), W / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        var y = 52
        for ((k, m) in SfMissions.MODES.withIndex()) {
            val ph = 112
            panel(s, 12, y, W - 24, ph)
            s.text(font, t(m.title), 26, y + 12, PxPal.YELLOW, 0, 2, PxPal.BLACK)
            s.paragraph(font, t(m.brief), 26, y + 36, W - 52, PxPal.PALE)
            if (progress.modeBest[k] > 0) s.text(font, t(SfText.MENU_BEST, progress.modeBest[k]), 26, y + ph - 20, PxPal.GREY)
            button(s, t(SfText.LAUNCH), W - 24, y + ph - 28, align = 2, primary = true) { startMode(k) }
            y += ph + 10
        }
        levelChip(s, W - 24, y + 4)
    }

    private fun drawHelp(s: PxScreen) {
        back.draw(s)
        button(s, "◀", 12, 12) { go(Mode.TITLE) }
        s.text(font, t(SfText.HELP_TITLE), W / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        var y = 46
        val rowH = min(60, (h - y - 4) / 9)
        fun row(icon: PxSprite?, text: SfText) {
            panel(s, 12, y, W - 24, rowH - 4)
            if (icon != null) s.blitC(icon, 36f, y + (rowH - 4) / 2f)
            s.paragraph(font, t(text), 60, y + 7, W - 24 - 60, PxPal.PALE)
            y += rowH
        }
        row(art.ship[1], SfText.HELP_MOVE)
        row(art.orbs[0][0], SfText.HELP_CORE)
        row(art.orbs[2][0], SfText.HELP_GRAZE)
        // Le rayon : sa bande d'annonce, dessinée en petit.
        val by = y; row(null, SfText.HELP_BEAM)
        s.shade(31, by + 6, 11, rowH - 16, PxPal.MAROON, 2); s.rect(30, by + 6, 1, rowH - 16, PxPal.RED); s.rect(42, by + 6, 1, rowH - 16, PxPal.RED)
        row(art.pow[(clock / 1.2f).toInt() % 3], SfText.HELP_POW)
        row(art.gems[(clock / 1.2f).toInt() % SfWorld.WEAPONS], SfText.HELP_SQUAD)
        row(art.itemOption, SfText.HELP_OPTION)
        row(art.itemBomb, SfText.HELP_BOMB)
        row(art.medal[0], SfText.HELP_MEDAL)
    }

    private fun drawPause(s: PxScreen) {
        s.shade(0, 0, W, h, PxPal.BLACK, 2)
        val y = h / 3
        panel(s, 60, y, W - 120, 150)
        s.text(font, t(SfText.PAUSED), W / 2, y + 14, PxPal.WHITE, 1, 2)
        button(s, t(SfText.RESUME), 76, y + 44, primary = true) { go(Mode.PLAY) }
        button(s, t(SfText.RESTART), 76, y + 69) { restart() }
        button(s, t(SfText.QUIT), 76, y + 94) { leave() }
        audioButtons(s, W - 76, y + 94 - 25)
    }

    private fun drawResult(s: PxScreen) {
        val w = world ?: return
        val y0 = h / 6
        panel(s, 30, y0, W - 60, 300)
        val done = arcade && arcadeZone >= SfMissions.ALL.size
        val head = if (special >= 0) w.mission.title else if (done) SfText.ARCADE_DONE else if (arcade) SfText.ARCADE_ZONE else SfText.CLEARED
        s.text(font, t(head, arcadeZone), W / 2, y0 + 14, PxPal.YELLOW, 1, 2, PxPal.BLACK)
        var y = y0 + 50
        var n = 0
        fun line(label: SfText, value: String, color: Int = PxPal.WHITE) {
            // Les lignes tombent une à une, comme un compteur de borne d'arcade.
            if (modeT > .35f + n * .28f) { s.text(font, t(label), 46, y, PxPal.GREY); s.text(font, value, W - 46, y, color, 2) }
            y += 17; n++
        }
        line(SfText.TALLY_KILLS, t(SfText.PERCENT, tallyKills))
        line(SfText.TALLY_MEDALS, t(SfText.NUMBER, w.medals))
        line(SfText.TALLY_GRAZE, t(SfText.NUMBER, w.grazes))
        line(SfText.TALLY_CHAIN, t(SfText.NUMBER, w.bestChain))
        if (w.deaths == 0) line(SfText.TALLY_NOMISS, t(SfText.NUMBER, 20000), PxPal.LIME)
        line(SfText.TALLY_TOTAL, t(SfText.NUMBER, w.score), PxPal.YELLOW)
        if (tallyNeutrinos > 0) line(SfText.TALLY_NEUTRINOS, t(SfText.NUMBER, tallyNeutrinos), PxPal.AQUA)
        val shown = modeT > .35f + n * .28f
        if (shown) {
            if (!tallyDone) { tallyDone = true; host.sfx(Sfx.EXTEND) }
            s.text(font, t(SfText.RANK), W / 2 - 24, y + 18, PxPal.GREY, 2)
            s.text(font, RANKS[tallyRank].toString(), W / 2, y + 6, RANK_COLORS[tallyRank], 0, 4, PxPal.BLACK)
            if (tallyBest && (clock * 3f).toInt() and 1 == 0) s.text(font, t(SfText.NEW_BEST), W / 2, y + 44, PxPal.PINK, 1)
        }
        val by = y0 + 300 - 30
        if (special >= 0) {
            button(s, t(SfText.MENU), 46, by) { toTitle() }
            button(s, t(SfText.RETRY), W - 46, by, align = 2, primary = true) { restart() }
        } else if (arcade) {
            if (done) button(s, t(SfText.MENU), W - 46, by, align = 2, primary = true) { toTitle() }
            else {
                // Quitter l'arcade en cours de route : les zones franchies sont payées.
                button(s, t(SfText.QUIT), 46, by) { endArcade(w); toTitle() }
                button(s, t(SfText.NEXT), W - 46, by, align = 2, primary = true) { start(arcadeZone, w.snapshot()) }
            }
        } else {
            button(s, t(SfText.QUIT), 46, by) { world = null; go(Mode.SELECT) }
            val next = w.mission.index + 1
            if (next < SfMissions.ALL.size) button(s, t(SfText.NEXT), W - 46, by, align = 2, primary = true) { selected = next; world = null; go(Mode.BRIEF) }
            else button(s, t(SfText.RETRY), W - 46, by, align = 2) { start(selected, null) }
        }
    }

    private fun drawFailed(s: PxScreen) {
        val w = world ?: return
        s.shade(0, 0, W, h, PxPal.BLACK, 2)
        val y0 = h / 4
        panel(s, 30, y0, W - 60, 170)
        s.text(font, t(if (arcade || special >= 0) SfText.ARCADE_OVER else SfText.FAILED), W / 2, y0 + 14, PxPal.FLAME, 1, 2, PxPal.BLACK)
        s.paragraph(font, t(w.failReason), 46, y0 + 46, W - 92, PxPal.PALE, 1)
        s.text(font, t(SfText.NUMBER, w.score), W / 2, y0 + 84, PxPal.YELLOW, 1, 2)
        if ((arcade || special >= 0) && tallyBest && (clock * 3f).toInt() and 1 == 0) s.text(font, t(SfText.NEW_BEST), W / 2, y0 + 106, PxPal.PINK, 1)
        if (tallyNeutrinos > 0) s.text(font, t(SfText.TALLY_NEUTRINOS) + "  " + t(SfText.NUMBER, tallyNeutrinos), W / 2, y0 + 120, PxPal.AQUA, 1)
        val by = y0 + 170 - 30
        button(s, t(SfText.MENU), 46, by) { leave() }
        button(s, t(SfText.RETRY), W - 46, by, align = 2, primary = true) { restart() }
    }

    companion object {
        const val W = SfWorld.W
        const val STEP = 1f / 120f
        /** Le vaisseau va un peu plus loin que le doigt : on traverse l'écran sans lever la main. */
        const val DRAG = 1.2f
        const val TRACK_TITLE = 0; const val TRACK_BOSS = 4; const val TRACK_CLEAR = 5; const val TRACK_FAIL = 6
        private const val RANKS = " CBAS"
        private val GEAR = arrayOf("....#.#....", ".#.#####.#.", "..#######..", ".###...###.", "####...####", ".###...###.", "####...####", ".###...###.", "..#######..", ".#.#####.#.", "....#.#....")
        private val RANK_COLORS = intArrayOf(0, PxPal.GREY, PxPal.SKY, PxPal.LIME, PxPal.YELLOW)
    }
}
