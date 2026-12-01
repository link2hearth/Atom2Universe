package com.Atom2Universe.app.games.jackpot

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxGame
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** L'hôte Android : sons, musique, sauvegarde. */
interface JpHost : JpOut {
    /** Piste à jouer (-1 : silence). */
    fun music(track: Int)
    /** Allure de la musique : 1 pour son tempo normal, un peu plus pour la presser. */
    fun tempo(scale: Float)
    fun save(p: JpProgress)
    fun audioChanged(p: JpProgress)
    fun exit()
}

/** Ce que le joueur garde d'une partie à l'autre : ses records et ses réglages. */
class JpProgress {
    var bestScore = 0
    /** La partie en cours, telle que [JpWorld.save] l'écrit ; vide s'il n'y en a pas. */
    var game = ""
    var sound = true
    var music = true
    /** Les morceaux : vrai les classiques, faux les originaux. */
    var classic = true
}

/** Le jeu entier : accueil, aide, partie, pause, bilan. Dessine dans [screen]. */
class JpApp(private val font: PxFont, private val host: JpHost, val progress: JpProgress, width: Int, height: Int) : PxGame {
    enum class Mode { HOME, HELP, PLAY, PAUSE, RESULT }

    override var screen = PxScreen(width, height); private set
    var mode = Mode.HOME; private set
    var world: JpWorld? = null; private set
    private var demo: JpWorld? = null
    private val silent = object : JpOut {
        override fun sfx(s: JpSfx) = Unit
        override fun text(t: JpText, vararg args: Any) = host.text(t, *args)
    }
    private val painter = JpPainter(font, host)
    private val w get() = screen.w
    private val h get() = screen.h
    private var clock = 0f
    private var acc = 0f
    private var track = -2
    private var pace = 0f
    private var danger = false
    private var saveT = 0f
    private var recordAtStart = 0
    private var seed = (System.nanoTime() and 0xffff).toInt()

    private class Btn(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit)
    private val buttons = ArrayList<Btn>()

    // Doigts : en partie, chacun tient un lanceur ou la réglette ; dans les menus, un appui.
    private val holders = IntArray(2) { -1 }
    private var sliderId = -1
    private var tapId = -1; private var tapX = 0f; private var tapY = 0f

    // Bilan.
    private var endScore = 0; private var endBest = false; private var endLines = 0; private var endBonus = 0; private var endTime = 0

    override val shake: Float get() = if (mode == Mode.PLAY) world?.shake ?: 0f else 0f
    /** Images par seconde utiles : 60 en partie, moins dans les menus. */
    override val frameRate: Int get() = when (mode) { Mode.PLAY -> 60; Mode.PAUSE, Mode.RESULT -> 15; else -> 30 }

    private val ox get() = (w - Jp.W) / 2
    private fun oy(wd: JpWorld) = max(0, (h - wd.h) / 2)

    override fun resize(width: Int, height: Int) {
        if (width != screen.w) screen = PxScreen(width, height) else screen.resize(height)
    }

    // ═══ Boucle ═══════════════════════════════════════════════════════════════════════════════

    override fun frame(elapsed: Float) {
        acc = min(acc + elapsed, STEP * 6)
        while (acc >= STEP) { acc -= STEP; step(STEP) }
        draw()
    }

    fun step(dt: Float) {
        clock += dt
        when (mode) {
            Mode.PLAY -> world?.let { wd ->
                wd.step(dt)
                if (!wd.over) {
                    // Le stock presque vide fait passer la musique en mineur ; elle y reste tant qu'il n'est pas bien remonté.
                    danger = if (danger) wd.stock <= 30 else wd.stock <= 12
                    music(if (wd.feverOn) TRACK_FEVER else if (danger) TRACK_DANGER else TRACK_PLAY)
                    // La musique va à l'allure des billes : la réglette de cadence règle aussi son tempo,
                    // de tranquille (billes lentes) à pressé (billes rapides), normal à la cadence de départ.
                    tempo(TEMPO_SLOW + (TEMPO_FAST - TEMPO_SLOW) * (Jp.sliderOf(wd.tick) * 20f).toInt() / 20f)
                    // La partie est gardée régulièrement : même si l'appli est fermée d'un coup, on la retrouve.
                    saveT += dt
                    if (saveT >= AUTOSAVE) keep()
                } else { tempo(1f); music(TRACK_OVER); if (wd.overT > 1.4f) finish(wd) }
            }
            Mode.PAUSE, Mode.RESULT -> Unit
            else -> {
                // Derrière les menus, le lanceur se promène tout seul.
                val d = demoWorld()
                d.aim(0, Jp.W / 2f + 130f * kotlin.math.sin(clock * .7f))
                d.step(dt); music(TRACK_HOME); tempo(1f)
            }
        }
    }

    /** La machine qui tourne toute seule derrière les menus. */
    private fun demoWorld(): JpWorld {
        val d = demo
        if (d != null && d.h == h.coerceIn(Jp.MIN_H, Jp.MAX_H)) return d
        return JpWorld(h, silent, 7, demo = true).also { demo = it }
    }

    private fun music(t: Int) { if (t != track) { track = t; host.music(t) } }
    private fun tempo(scale: Float) { if (scale != pace) { pace = scale; host.tempo(scale) } }

    private fun go(m: Mode) { mode = m; holders.fill(-1); world?.release(); sliderId = -1; tapId = -1 }

    private fun start() {
        val tick = world?.tick
        world = JpWorld(h, host, seed++ * 7919 + 13).also { if (tick != null) it.tick = tick }
        danger = false; recordAtStart = progress.bestScore
        go(Mode.PLAY)
        keep()
    }

    /** Reprend la partie gardée ; s'il n'y en a pas de lisible, en commence une. */
    private fun resume() {
        val wd = JpWorld(h, host, seed++ * 7919 + 13)
        if (!wd.load(progress.game)) { start(); return }
        world = wd
        danger = false; recordAtStart = progress.bestScore; saveT = 0f
        go(Mode.PLAY)
    }

    /** Garde la partie en cours pour pouvoir la reprendre, et le record au passage : une partie peut ne jamais finir. */
    private fun keep() {
        val wd = world ?: return
        saveT = 0f
        progress.bestScore = max(progress.bestScore, wd.score)
        progress.game = if (wd.over) "" else wd.save()
        host.save(progress)
    }

    private fun finish(wd: JpWorld) {
        endScore = wd.score; endLines = wd.lines; endBonus = wd.bonuses; endTime = wd.time.toInt()
        endBest = endScore > recordAtStart
        keep()
        go(Mode.RESULT)
    }

    private fun toHome() { keep(); world = null; go(Mode.HOME) }

    /** Bouton retour du système. */
    fun onBack() {
        when (mode) {
            Mode.HOME -> host.exit()
            Mode.HELP -> go(Mode.HOME)
            Mode.PLAY -> pause()
            Mode.PAUSE -> go(Mode.PLAY)
            Mode.RESULT -> toHome()
        }
        host.sfx(JpSfx.BACK)
    }

    /** L'application passe en arrière-plan : une partie en cours se met en pause. */
    override fun pause() { if (mode == Mode.PLAY && world?.over == false) { go(Mode.PAUSE); keep(); host.music(-1); track = -2 } }

    // ═══ Doigts ═══════════════════════════════════════════════════════════════════════════════

    override fun pointerDown(id: Int, x: Float, y: Float) {
        val wd = world
        if (mode != Mode.PLAY || wd == null) { tapId = id; tapX = x; tapY = y; return }
        val fx = x - ox; val fy = y - oy(wd)
        if (fx > Jp.W - 34 && fy < Jp.HUD + 6) { pause(); host.sfx(JpSfx.UI); return }
        when {
            fy >= wd.h - Jp.CONTROLS -> {
                if (fx < Jp.FEED_X + Jp.FEED_W + 6) { wd.feeding = !wd.feeding; host.sfx(JpSfx.UI) }
                else if (fx < Jp.SPINS_X - 8) { sliderId = id; slide(wd, fx) }
            }
            // Un bumper chargé sous le doigt : il crache ses billes, et le doigt n'a rien fait d'autre.
            wd.tapBumper(fx, fy) -> Unit
            // Partout ailleurs, rouleaux compris, le doigt vise : seule sa position de gauche à droite compte.
            else -> {
                // Le doigt prend le lanceur libre le plus proche.
                var best = -1; var bestD = 1e9f
                for (i in 0 until wd.droppers.size) {
                    if (holders[i] != -1) continue
                    val d = abs(wd.droppers[i].x - fx)
                    if (d < bestD) { bestD = d; best = i }
                }
                if (best >= 0) { holders[best] = id; wd.aim(best, fx); wd.press() }
            }
        }
    }

    private fun slide(wd: JpWorld, fx: Float) { wd.tick = Jp.tickOf((fx - Jp.SLIDER_X0) / Jp.SLIDER_W) }

    override fun pointerMove(id: Int, x: Float, y: Float) {
        val wd = world
        if (mode != Mode.PLAY || wd == null) return
        val fx = x - ox
        if (id == sliderId) { slide(wd, fx); return }
        for (i in holders.indices) if (holders[i] == id) wd.aim(i, fx)
    }

    override fun pointerUp(id: Int, x: Float, y: Float) {
        if (id == sliderId) sliderId = -1
        for (i in holders.indices) if (holders[i] == id) { holders[i] = -1; world?.release() }
        if (id != tapId) return
        tapId = -1
        if (mode == Mode.PLAY) return
        if (abs(x - tapX) > 16f || abs(y - tapY) > 16f) return
        for (b in buttons.asReversed()) if (x >= b.x && x < b.x + b.w && y >= b.y && y < b.y + b.h) { b.action(); return }
    }

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    fun draw() {
        buttons.clear()
        val s = screen
        val wd = world
        // En partie, le plateau recouvre l'écran : le peintre n'efface que les marges.
        if (wd == null || mode == Mode.HOME || mode == Mode.HELP) s.clear(PxPal.BLACK)
        when (mode) {
            Mode.HOME -> drawHome(s)
            Mode.HELP -> drawHelp(s)
            Mode.PLAY -> wd?.let { painter.draw(s, it, ox, oy(it), clock, clearMargins = true) }
            Mode.PAUSE -> { wd?.let { painter.draw(s, it, ox, oy(it), clock, clearMargins = true) }; drawPause(s) }
            Mode.RESULT -> { wd?.let { painter.draw(s, it, ox, oy(it), clock, clearMargins = true) }; drawResult(s) }
        }
    }

    private fun t(text: JpText, vararg args: Any) = host.text(text, *args)
    private fun clockText(seconds: Int) = t(JpText.TIME, seconds / 60, seconds % 60)

    /** Un bouton à sa largeur naturelle. [align] : 0 calé à gauche sur [x], 1 centré, 2 calé à droite. */
    private fun button(s: PxScreen, label: String, x: Int, y: Int, align: Int = 0, primary: Boolean = false, scale: Int = 1, action: () -> Unit): Int {
        val str = font.prepare(label)
        val bw = font.width(str) * scale + 18; val bh = 7 * scale + 12
        val x0 = if (align == 2) x - bw else if (align == 1) x - bw / 2 else x
        val f = if (primary) PxPal.ORANGE else PxPal.SLATE
        s.rect(x0, y, bw, bh, PxPal.BLACK)
        s.rect(x0 + 1, y + 1, bw - 2, bh - 2, f)
        s.rect(x0 + 1, y + 1, bw - 2, 1, if (primary) PxPal.CREAM else PxPal.GREY)
        s.rect(x0 + 1, y + 1, 1, bh - 2, if (primary) PxPal.CREAM else PxPal.GREY)
        s.rect(x0 + 1, y + bh - 3, bw - 2, 2, if (primary) PxPal.FLAME else PxPal.NAVY)
        s.rect(x0 + bw - 2, y + 1, 1, bh - 2, if (primary) PxPal.FLAME else PxPal.NAVY)
        s.text(font, str, x0 + 9, y + 5, if (primary) PxPal.BLACK else PxPal.WHITE, 0, scale)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(JpSfx.UI); action() })
        return bw
    }

    private fun panel(s: PxScreen, x: Int, y: Int, pw: Int, ph: Int, edge: Int = PxPal.SLATE) {
        s.rect(x - 2, y - 2, pw + 4, ph + 4, PxPal.BLACK)
        s.rect(x, y, pw, ph, PxPal.NAVY)
        s.frame(x + 2, y + 2, pw - 4, ph - 4, edge)
    }

    /** Grand titre à bandes de couleur. */
    private fun logo(s: PxScreen, text: String, cx: Int, y: Int, scale: Int, ramp: String) {
        val str = font.prepare(text)
        var x = cx - font.width(str) * scale / 2
        for (ch in str) {
            val g = font.glyph(ch)
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) s.rect(x + gx * scale + scale / 2, y + gy * scale + scale / 2, scale, scale, PxPal.BLACK)
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) {
                s.rect(x + gx * scale, y + gy * scale, scale, scale, PxPal.of(ramp[(gy * ramp.length / g.h).coerceAtMost(ramp.length - 1)]))
                if (gy == 0) s.rect(x + gx * scale, y, scale, 1, PxPal.WHITE)
            }
            x += (g.w + 1) * scale
        }
    }

    private fun backdrop(s: PxScreen) {
        val d = demoWorld()
        painter.draw(s, d, ox, oy(d), clock)
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
    }

    private fun audioButtons(s: PxScreen, right: Int, y: Int) {
        button(s, t(if (progress.sound) JpText.SOUND_ON else JpText.SOUND_OFF), right, y, align = 2) { progress.sound = !progress.sound; host.save(progress); host.audioChanged(progress) }
        button(s, t(if (progress.music) JpText.MUSIC_ON else JpText.MUSIC_OFF), right, y + 25, align = 2) { progress.music = !progress.music; host.save(progress); host.audioChanged(progress) }
    }

    private fun drawHome(s: PxScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { host.exit() }
        button(s, "?", w - 12, 12, align = 2) { go(Mode.HELP) }
        val title = t(JpText.TITLE)
        logo(s, title, w / 2, 70, if (font.width(font.prepare(title)) * 5 <= w - 24) 5 else 4, "ccbbaa9")
        // Trois symboles sous le titre, comme une ligne gagnante.
        for (i in 0 until 3) s.blit(JpArt.symbols[6], w / 2 - 44 + i * 33, 124)
        val pw = min(w - 48, 280); val x = (w - pw) / 2; val y = 176
        panel(s, x, y, pw, 92)
        s.text(font, t(JpText.BEST), x + 16, y + 16, PxPal.GREY)
        s.text(font, progress.bestScore.toString(), x + 16, y + 30, PxPal.YELLOW, 0, 3, PxPal.BLACK)
        if (progress.game.isEmpty()) button(s, t(JpText.PLAY), x + pw - 16, y + 56, align = 2, primary = true, scale = 2) { start() }
        else {
            // Une partie attend : la reprendre d'abord, en recommencer une ensuite.
            button(s, t(JpText.NEW_GAME), x + pw - 16, y + 12, align = 2) { start() }
            button(s, t(JpText.RESUME), x + pw - 16, y + 56, align = 2, primary = true, scale = 2) { resume() }
        }
        audioButtons(s, x + pw, y + 112)
        // Deux valeurs : le bouton montre celle qui joue et passe à l'autre.
        button(s, t(if (progress.classic) JpText.MUSIC_CLASSIC else JpText.MUSIC_ORIGINAL), x + pw, y + 162, align = 2) {
            progress.classic = !progress.classic; host.save(progress); host.audioChanged(progress)
        }
    }

    private fun drawHelp(s: PxScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(JpText.HELP_TITLE), w / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        val pw = min(w - 24, 336); val x = (w - pw) / 2
        val texts = arrayOf(JpText.HELP_DROP, JpText.HELP_HOLES, JpText.HELP_SPIN, JpText.HELP_WIN, JpText.HELP_BONUS, JpText.HELP_BUMPER)
        val rowH = min(92, (h - 50) / texts.size)
        for ((i, text) in texts.withIndex()) {
            val y = 46 + i * rowH
            panel(s, x, y, pw, rowH - 6)
            helpIcon(s, i, x + 24, y + (rowH - 6) / 2)
            s.paragraph(font, t(text), x + 50, y + 9, pw - 60, PxPal.PALE)
        }
    }

    private fun helpIcon(s: PxScreen, i: Int, cx: Int, cy: Int) {
        when (i) {
            0 -> { s.blitC(JpArt.droppers[0], cx.toFloat(), cy - 6f); s.blitC(JpArt.ball, cx.toFloat(), cy + 8f + (clock * 12f).toInt() % 6) }
            1 -> s.text(font, t(JpText.MULT, 2 + (clock * 2f).toInt() % 4), cx, cy - 7, PxPal.YELLOW, 1, 2)
            2 -> { s.ring(cx.toFloat(), cy.toFloat(), 9f + (clock * 4f).toInt() % 2, PxPal.YELLOW, dotted = true); s.blitC(JpArt.gems[0], cx.toFloat(), cy.toFloat()) }
            3 -> { s.blitC(JpArt.symbols[Jp.CHERRY], cx.toFloat(), cy.toFloat()) }
            4 -> { s.blitC(JpArt.gems[1], cx - 8f, cy - 7f); s.blitC(JpArt.gems[2], cx + 8f, cy - 7f); s.blitC(JpArt.gems[3], cx - 8f, cy + 8f); s.blitC(JpArt.gems[4], cx + 8f, cy + 8f) }
            else -> {
                val lit = (clock * 4f).toInt() and 1 == 0
                s.disc(cx.toFloat(), cy.toFloat(), 11f, PxPal.BLACK); s.disc(cx.toFloat(), cy.toFloat(), 10f, if (lit) PxPal.YELLOW else PxPal.PINK)
                s.disc(cx.toFloat(), cy.toFloat(), 7f, PxPal.BLACK); s.disc(cx.toFloat(), cy.toFloat(), 6f, if (lit) PxPal.WHITE else PxPal.PURPLE)
            }
        }
    }

    private fun drawPause(s: PxScreen) {
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        val pw = min(w - 80, 260); val x = (w - pw) / 2; val y = max(20, h / 2 - 80)
        panel(s, x, y, pw, 132)
        s.text(font, t(JpText.PAUSED), w / 2, y + 14, PxPal.WHITE, 1, 2)
        button(s, t(JpText.RESUME), x + 16, y + 44, primary = true) { go(Mode.PLAY) }
        button(s, t(JpText.RETRY), x + 16, y + 69) { start() }
        button(s, t(JpText.QUIT), x + 16, y + 94) { toHome() }
        audioButtons(s, x + pw - 16, y + 69)
    }

    private fun drawResult(s: PxScreen) {
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        val pw = min(w - 40, 300); val x = (w - pw) / 2
        val ph = 190; val y0 = max(Jp.HUD + 8, h / 2 - 130)
        panel(s, x, y0, pw, ph)
        s.text(font, t(JpText.OVER), w / 2, y0 + 14, PxPal.FLAME, 1, 2, PxPal.BLACK)
        val blink = endBest && (clock * 4f).toInt() and 1 == 0
        s.text(font, t(JpText.SCORE), w / 2, y0 + 33, PxPal.GREY, 1)
        s.text(font, endScore.toString(), w / 2, y0 + 44, if (blink) PxPal.WHITE else PxPal.YELLOW, 1, 4, PxPal.BLACK)
        var y = y0 + 92
        fun line(label: String, value: String, color: Int = PxPal.WHITE) {
            s.text(font, label, x + 18, y, PxPal.GREY); s.text(font, value, x + pw - 18, y, color, 2); y += 16
        }
        line(t(JpText.BEST), progress.bestScore.toString(), PxPal.PALE)
        line(t(JpText.STAT_LINES), endLines.toString())
        line(t(JpText.STAT_BONUS), endBonus.toString())
        line(t(JpText.STAT_TIME), clockText(endTime))
        val by = y0 + ph - 30
        button(s, t(JpText.MENU), x + 16, by) { toHome() }
        button(s, t(JpText.RETRY), x + pw - 16, by, align = 2, primary = true) { start() }
    }

    companion object {
        const val STEP = 1f / 120f
        /** Secondes entre deux sauvegardes de la partie en cours. */
        const val AUTOSAVE = 15f
        const val TRACK_HOME = 0; const val TRACK_PLAY = 1; const val TRACK_FEVER = 2; const val TRACK_OVER = 3; const val TRACK_DANGER = 4
        /** Allure de la musique aux deux bouts de la réglette de cadence. */
        const val TEMPO_SLOW = .85f; const val TEMPO_FAST = 1.25f
    }
}
