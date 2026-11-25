package com.Atom2Universe.app.games.flipper

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxGame
import com.Atom2Universe.app.games.pixel.PxLayer
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** L'hôte Android : sons, musique, vibration, sauvegarde. */
interface FlHost : FlOut {
    /** Piste à jouer (-1 : silence). */
    fun music(track: Int)
    /** Un petit coup dans les doigts, quand un batteur part. */
    fun buzz()
    fun save(p: FlProgress)
    fun audioChanged(p: FlProgress)
    fun exit()
}

/** Ce que le joueur garde d'une partie à l'autre : son record et ses réglages. */
class FlProgress {
    var best = 0
    var sound = true
    var music = true
}

/** Le jeu entier : accueil, aide, partie, pause, fin. Dessine dans [screen]. */
class FlApp(private val font: PxFont, art: FlSprites, private val host: FlHost, val progress: FlProgress, width: Int, height: Int) : PxGame {
    enum class Mode { HOME, HELP, PLAY, PAUSE, OVER }

    override var screen = PxScreen(width, height); private set
    var mode = Mode.HOME; private set
    var world: FlWorld? = null; private set
    private var demo: FlWorld? = null
    private var demoBot = FlBot(1, 3)
    private val silent = object : FlOut {
        override fun sfx(s: FlSfx) = Unit
        override fun text(t: FlText, vararg args: Any) = host.text(t, *args)
    }
    private val painter = FlPainter(font, art)
    /** Un arrêt sur image est en cours : l'image reste sur le dernier pas, sans glisser. */
    private var frozen = false
    private val w get() = screen.w
    private val h get() = screen.h
    private var clock = 0f
    private var acc = 0f
    private var track = -2
    private var overT = 0f
    private var waveN = -1; private var waveS = ""
    private var seed = (System.nanoTime() and 0xffff).toInt()

    private class Btn(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit)
    private val buttons = ArrayList<Btn>()

    // Doigts : en partie, chacun tient le batteur de son côté de l'écran ; dans les menus, un appui.
    private val fingerId = IntArray(8) { -1 }
    private val fingerSide = IntArray(8)
    private var tapId = -1; private var tapX = 0f; private var tapY = 0f

    override val shake: Float get() = if (mode == Mode.PLAY) world?.shake ?: 0f else 0f
    /** Images par seconde utiles. En partie, autant que l'écran en donne : un batteur doit répondre tout de suite. */
    override val frameRate: Int get() = when (mode) { Mode.PLAY -> 120; Mode.PAUSE -> 15; else -> 30 }

    /** Les images à poser par-dessus celle du jeu, à la finesse de l'écran (vide hors partie). */
    override val layerCount: Int get() = if (mode == Mode.PLAY) painter.layerCount else 0
    override fun layer(i: Int): PxLayer = painter.layers[i]

    private val ox get() = (w - Fl.W) / 2
    private val tableH get() = (h - Fl.HUD).coerceIn(Fl.MIN_TH, Fl.MAX_TH)
    private fun oy(wd: FlWorld) = max(0, (h - Fl.HUD - wd.th) / 2)

    override fun resize(width: Int, height: Int) {
        if (width != screen.w) screen = PxScreen(width, height) else screen.resize(height)
    }

    // ═══ Boucle ═══════════════════════════════════════════════════════════════════════════════

    override fun frame(elapsed: Float) {
        acc = min(acc + elapsed, STEP * 6)
        while (acc >= STEP) { acc -= STEP; step(STEP) }
        draw(acc / STEP)
    }

    fun step(dt: Float) {
        clock += dt
        when (mode) {
            Mode.PLAY -> world?.let { wd ->
                // Un ennemi abattu fige la partie un instant (jamais quand une bille arrive sur les batteurs).
                frozen = wd.hitstop > 0f
                if (frozen) wd.hitstop -= dt else wd.step(dt)
                music(TRACK_PLAY)
                if (wd.best > progress.best) progress.best = wd.best
                // Partie finie : on laisse retomber les étincelles avant d'afficher le score.
                if (wd.over) { overT += dt; if (overT > 1.1f) { host.save(progress); go(Mode.OVER) } }
            }
            Mode.PAUSE -> Unit
            Mode.OVER -> { world?.step(dt); music(TRACK_OVER) }
            Mode.HOME, Mode.HELP -> {
                // Derrière l'accueil, une partie se joue toute seule, et recommence quand elle est perdue.
                val d = demoWorld()
                demoBot.act(d, dt); d.step(dt)
                music(TRACK_HOME)
            }
        }
    }

    private fun demoWorld(): FlWorld {
        val d = demo
        if (d != null && d.th == tableH && !d.over) return d
        demoBot = FlBot(1, 3)
        return FlWorld(tableH, silent, 7, demo = true).also { demo = it }
    }

    private fun music(t: Int) { if (t != track) { track = t; host.music(t) } }

    private fun go(m: Mode) { mode = m; fingerId.fill(-1); world?.releaseAll(); tapId = -1 }

    private fun start() {
        world = FlWorld(tableH, host, seed++ * 7919 + 13).also { it.best = progress.best }
        overT = 0f
        go(Mode.PLAY)
    }

    private fun toHome() { host.save(progress); world = null; go(Mode.HOME) }

    /** Bouton retour du système. */
    fun onBack() {
        when (mode) {
            Mode.HOME -> host.exit()
            Mode.HELP -> go(Mode.HOME)
            Mode.PLAY -> pause()
            Mode.PAUSE -> go(Mode.PLAY)
            Mode.OVER -> toHome()
        }
        host.sfx(FlSfx.BACK)
    }

    /** L'application passe en arrière-plan : une partie en cours se met en pause. */
    override fun pause() { if (mode == Mode.PLAY) { go(Mode.PAUSE); host.save(progress); host.music(-1); track = -2 } }

    // ═══ Doigts ═══════════════════════════════════════════════════════════════════════════════

    override fun pointerDown(id: Int, x: Float, y: Float) {
        val wd = world
        if (mode != Mode.PLAY || wd == null) { tapId = id; tapX = x; tapY = y; return }
        if (x - ox > Fl.W - 34 && y - oy(wd) < Fl.HUD + 6) { pause(); host.sfx(FlSfx.UI); return }
        // Partout ailleurs, seule compte la moitié de l'écran touchée.
        val side = if (x < w / 2f) 0 else 1
        for (k in fingerId.indices) if (fingerId[k] == -1) { fingerId[k] = id; fingerSide[k] = side; break }
        if (!wd.pressed[side]) host.buzz()
        wd.press(side)
    }

    override fun pointerMove(id: Int, x: Float, y: Float) = Unit

    override fun pointerUp(id: Int, x: Float, y: Float) {
        for (k in fingerId.indices) if (fingerId[k] == id) {
            fingerId[k] = -1
            val side = fingerSide[k]
            // Le batteur ne retombe que si plus aucun doigt ne le tient.
            var held = false
            for (j in fingerId.indices) if (fingerId[j] != -1 && fingerSide[j] == side) held = true
            if (!held) world?.release(side)
        }
        if (id != tapId) return
        tapId = -1
        if (mode == Mode.PLAY) return
        if (abs(x - tapX) > 16f || abs(y - tapY) > 16f) return
        for (b in buttons.asReversed()) if (x >= b.x && x < b.x + b.w && y >= b.y && y < b.y + b.h) { b.action(); return }
    }

    // ═══ Dessin ═══════════════════════════════════════════════════════════════════════════════

    /** [blend] : la part du pas de jeu en cours déjà écoulée, pour que l'image glisse entre deux pas. */
    fun draw(blend: Float = 1f) {
        buttons.clear()
        val s = screen
        s.clear(PxPal.BLACK)
        when (mode) {
            Mode.HOME -> drawHome(s)
            Mode.HELP -> drawHelp(s)
            Mode.PLAY -> world?.let { painter.draw(s, it, ox, oy(it), clock, if (frozen) 1f else blend, smooth); drawBanner(s, it) }
            Mode.PAUSE -> { world?.let { painter.draw(s, it, ox, oy(it), clock) }; drawPause(s) }
            Mode.OVER -> { world?.let { painter.draw(s, it, ox, oy(it), clock); drawOver(s, it) } }
        }
    }

    /** Faux pour un hôte qui ne sait pas poser d'images par-dessus (le banc d'essai) : tout est alors dessiné dans [screen]. */
    var smooth = true

    private fun t(text: FlText, vararg args: Any) = host.text(text, *args)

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
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(FlSfx.UI); action() })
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

    private fun audioButtons(s: PxScreen, right: Int, y: Int) {
        button(s, t(if (progress.sound) FlText.SOUND_ON else FlText.SOUND_OFF), right, y, align = 2) { progress.sound = !progress.sound; host.save(progress); host.audioChanged(progress) }
        button(s, t(if (progress.music) FlText.MUSIC_ON else FlText.MUSIC_OFF), right, y + 25, align = 2) { progress.music = !progress.music; host.save(progress); host.audioChanged(progress) }
    }

    private fun drawHome(s: PxScreen) {
        val d = demoWorld()
        painter.draw(s, d, ox, oy(d), clock)
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        button(s, "◀", 12, 12) { host.exit() }
        button(s, "?", w - 12, 12, align = 2) { go(Mode.HELP) }
        val title = t(FlText.TITLE)
        logo(s, title, w / 2, 76, if (font.width(font.prepare(title)) * 6 <= w - 24) 6 else 5, "kkjjiih")
        val pw = min(w - 48, 280); val x = (w - pw) / 2; val y = 176
        panel(s, x, y, pw, 92)
        s.text(font, t(FlText.BEST), x + 16, y + 16, PxPal.GREY)
        s.text(font, progress.best.toString(), x + 16, y + 30, PxPal.YELLOW, 0, 3, PxPal.BLACK)
        button(s, t(FlText.PLAY), x + pw - 16, y + 56, align = 2, primary = true, scale = 2) { start() }
        audioButtons(s, x + pw, y + 112)
    }

    /** L'aide : chaque ennemi et chaque bonus, avec ce qu'il fait. */
    private fun drawHelp(s: PxScreen) {
        val d = demoWorld()
        painter.draw(s, d, ox, oy(d), clock)
        s.shade(0, 0, w, h, PxPal.BLACK, 3)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        val step = (clock * 2.5f).toInt() and 1
        val x = max(14, (w - 330) / 2); val tw = min(w - 28, 330) - 44
        var y = 46
        val gap = ((h - 46 - 76) / HELP.size).coerceIn(26, 36)
        for ((k, text) in HELP.withIndex()) {
            when {
                k < 9 -> painter.icon(s, HELP_FOE[k], x + 16f, y + 6f, clock)
                k < 12 -> s.blitC(FlArt.drops[k - 9][step], x + 16f, y + 6f)
                k == 12 -> painter.lanternIcon(s, x + 16f, y + 6f, clock)
                else -> painter.tombIcon(s, x + 16f, y + 6f)
            }
            val lines = font.wrap(t(text), tw)
            s.paragraph(font, t(text), x + 44, y + 6 - lines.size * PxFont.LINE / 2 + 1, tw, if (k >= 9) PxPal.CREAM else PxPal.WHITE, 0, PxPal.BLACK)
            y += gap
        }
        y += 2 + s.paragraph(font, t(FlText.H_PIPS), x, y + 2, tw + 44, PxPal.YELLOW, 0, PxPal.BLACK) + 4
        s.paragraph(font, t(FlText.H_TIP), x, y, tw + 44, PxPal.SKY, 0, PxPal.BLACK)
    }

    private fun drawPause(s: PxScreen) {
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        val pw = min(w - 80, 260); val x = (w - pw) / 2; val y = max(20, h / 2 - 70)
        panel(s, x, y, pw, 108)
        s.text(font, t(FlText.PAUSED), w / 2, y + 14, PxPal.WHITE, 1, 2)
        button(s, t(FlText.RESUME), x + 16, y + 44, primary = true) { go(Mode.PLAY) }
        button(s, t(FlText.QUIT), x + 16, y + 69) { toHome() }
        audioButtons(s, x + pw - 16, y + 44)
    }

    /** Le numéro de la vague qui arrive, au-dessus de la ligne à défendre. */
    private fun drawBanner(s: PxScreen, wd: FlWorld) {
        // En entrant dans un monde, son nom, au-dessus du numéro de la vague.
        if (wd.worldT > 0f && !wd.over && (wd.worldT > .4f || (clock * 16f).toInt() and 1 == 1)) {
            s.text(font, t(WORLD_NAMES[wd.table.world]), w / 2, oy(wd) + Fl.HUD + wd.table.line.toInt() - 80, PxPal.YELLOW, 1, 3, PxPal.BLACK)
        }
        if (wd.bannerT <= 0f || wd.over) return
        if (wd.bannerT < .4f && (clock * 16f).toInt() and 1 == 0) return
        if (wd.wave != waveN) { waveN = wd.wave; waveS = t(FlText.WAVE, waveN) }
        s.text(font, waveS, w / 2, oy(wd) + Fl.HUD + wd.table.line.toInt() - 44, PxPal.WHITE, 1, 2, PxPal.BLACK)
    }

    private fun drawOver(s: PxScreen, wd: FlWorld) {
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        val pw = min(w - 80, 240); val x = (w - pw) / 2; val y = max(20, h / 2 - 80)
        panel(s, x, y, pw, 128)
        val record = wd.score > 0 && wd.score >= progress.best
        s.text(font, wd.score.toString(), w / 2, y + 16, if (record) PxPal.YELLOW else PxPal.WHITE, 1, 4, PxPal.BLACK)
        val best = progress.best.toString()
        val bw = font.width(best) + 13
        if (!record || (clock * 4f).toInt() and 1 == 0) s.blit(FlArt.star, w / 2 - bw / 2, y + 58)
        s.text(font, best, w / 2 - bw / 2 + 13, y + 59, PxPal.PALE)
        button(s, t(FlText.AGAIN), x + 16, y + 88, primary = true) { start() }
        button(s, t(FlText.QUIT), x + pw - 16, y + 88, align = 2) { toHome() }
    }

    companion object {
        const val STEP = 1f / 120f
        const val TRACK_HOME = 0; const val TRACK_PLAY = 1; const val TRACK_OVER = 3
        private val HELP = arrayOf(
            FlText.H_BIG, FlText.H_CARRIER, FlText.H_FREEZER, FlText.H_SHRINKER, FlText.H_WIDENER, FlText.H_DIGGER,
            FlText.H_HEALER, FlText.H_GUARD, FlText.H_BOSS, FlText.H_MULTI, FlText.H_FIRE, FlText.H_WALL, FlText.H_LANTERN, FlText.H_TOMB
        )
        private val WORLD_NAMES = arrayOf(FlText.W_CRYPT, FlText.W_FOREST, FlText.W_ABYSS, FlText.W_FORGE, FlText.W_COSMOS)
        /** Le dessin de chaque ligne d'ennemi de l'aide (le boss est montré par une de ses orbes). */
        private val HELP_FOE = intArrayOf(
            FlFoe.BIG, FlFoe.CARRIER, FlFoe.FREEZER, FlFoe.SHRINKER, FlFoe.WIDENER, FlFoe.DIGGER, FlFoe.HEALER, FlFoe.GUARD, FlFoe.ORB
        )
    }
}
