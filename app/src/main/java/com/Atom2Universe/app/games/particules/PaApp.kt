package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.spacefight.SfFont
import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** L'hôte Android : sons, musique, sauvegarde. */
interface PaHost : PaOut {
    /** Piste à jouer (-1 : silence). */
    fun music(track: Int)
    fun save(p: PaProgress)
    fun audioChanged(p: PaProgress)
    fun exit()
}

/** Ce que le joueur a acquis : étoiles et meilleur score de chaque niveau, réglages. */
class PaProgress(val levels: Int) {
    val stars = IntArray(levels)
    val best = IntArray(levels)
    var bestChain = 0
    var sound = true
    var music = true
    /** Cadence d'affichage en partie : 0 pour 60 images par seconde, 1 pour 120, 2 sans limite. */
    var fps = 0
    /** La raquette choisie : un rang de [PaPad]. */
    var paddle = 0

    /** Un niveau s'ouvre quand le précédent est fini. */
    fun open(level: Int) = level == 0 || stars[level - 1] > 0
    val cleared: Int get() = stars.count { it > 0 }
    val total: Int get() = best.sum()
}

/** Le jeu entier : accueil, partie, pause, bilan. Dessine dans [screen]. */
class PaApp(private val levels: List<PaLevel>, private val font: SfFont, private val host: PaHost, val progress: PaProgress, width: Int, height: Int) {
    enum class Mode { HOME, HELP, OPTIONS, PLAY, PAUSE, RESULT }

    var screen = SfScreen(width, height); private set
    var mode = Mode.HOME; private set
    var world: PaWorld? = null; private set
    private val w get() = screen.w
    private val h get() = screen.h
    private var clock = 0f
    private var acc = 0f
    private var track = -2
    private var seed = (System.nanoTime() and 0xffff).toInt()
    private var current = 0
    private var menuBg = IntArray(0); private var menuBgW = 0; private var menuBgH = 0

    private var openMenu = 0
    private var overlay: (() -> Unit)? = null
    private class Btn(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit)
    private val buttons = ArrayList<Btn>()

    // Doigts : un seul guide la raquette, où qu'il se pose ; les menus prennent les appuis.
    private var dragId = -1; private var dragX = 0f
    private var tapId = -1; private var tapX = 0f; private var tapY = 0f

    // Bilan.
    private var endStars = 0; private var endScore = 0; private var endBest = false

    val shake: Float get() = if (mode == Mode.PLAY) world?.shake ?: 0f else 0f
    /** Images par seconde utiles : le choix du joueur en partie (0 = sans limite), 30 dans les menus. */
    val frameRate: Int get() = when (mode) {
        Mode.PLAY, Mode.RESULT -> when (progress.fps) { 0 -> 60; 1 -> 120; else -> 0 }
        Mode.PAUSE -> 15
        else -> 30
    }

    fun resize(width: Int, height: Int) {
        if (width != screen.w) screen = SfScreen(width, height) else screen.resize(height)
    }

    // ═══ Boucle ═══════════════════════════════════════════════════════════════════════════════

    fun frame(elapsed: Float) {
        acc = min(acc + elapsed, STEP * 6)
        while (acc >= STEP) { acc -= STEP; step(STEP) }
        draw()
    }

    fun step(dt: Float) {
        clock += dt
        val wd = world
        when (mode) {
            Mode.PLAY -> if (wd != null) {
                wd.step(dt)
                if (wd.status == PaWorld.Status.CLEARED && wd.ended > 1.8f) finish(wd)
                else if (wd.status == PaWorld.Status.FAILED && wd.ended > 1.1f) finish(wd)
                else music(if (wd.status == PaWorld.Status.PLAYING) TRACK_PLAY else -1)
            }
            Mode.RESULT -> wd?.step(dt)
            Mode.PAUSE -> Unit
            else -> music(TRACK_HOME)
        }
    }

    private fun music(t: Int) { if (t != track) { track = t; host.music(t) } }

    private fun go(m: Mode) { mode = m; openMenu = 0; dragId = -1; tapId = -1 }

    private fun start(level: Int) {
        current = level.coerceIn(0, levels.size - 1)
        world = PaWorld(levels[current], font, host, seed++ * 7919 + current, PaPad.entries[progress.paddle.coerceIn(0, PaPad.entries.size - 1)])
        go(Mode.PLAY)
    }

    private fun finish(wd: PaWorld) {
        endStars = wd.stars; endScore = wd.score
        endBest = endStars > 0 && wd.score > progress.best[current]
        if (endStars > 0) {
            progress.stars[current] = max(progress.stars[current], endStars)
            progress.best[current] = max(progress.best[current], wd.score)
        }
        progress.bestChain = max(progress.bestChain, wd.bestChain)
        host.save(progress)
        music(if (endStars > 0) TRACK_CLEAR else TRACK_FAIL)
        go(Mode.RESULT)
    }

    private fun toHome() { world = null; go(Mode.HOME) }

    /** Bouton retour du système. */
    fun onBack() {
        when (mode) {
            Mode.HOME -> host.exit()
            Mode.HELP, Mode.OPTIONS -> go(Mode.HOME)
            Mode.PLAY -> pause()
            Mode.PAUSE -> go(Mode.PLAY)
            Mode.RESULT -> toHome()
        }
        host.sfx(PaSfx.BACK)
    }

    /** L'application passe en arrière-plan : une partie en cours se met en pause. */
    fun pause() { if (mode == Mode.PLAY && world?.status == PaWorld.Status.PLAYING) { go(Mode.PAUSE); host.music(-1); track = -2 } }

    // ═══ Doigts ═══════════════════════════════════════════════════════════════════════════════

    fun pointerDown(id: Int, x: Float, y: Float) {
        if (mode == Mode.PLAY) {
            if (x > w - 34 && y < Pa.HUD + 8) { pause(); host.sfx(PaSfx.UI); return }
            if (dragId == -1) { dragId = id; dragX = x }
        } else { tapId = id; tapX = x; tapY = y }
    }

    fun pointerMove(id: Int, x: Float, y: Float) {
        if (mode != Mode.PLAY || id != dragId) return
        world?.let { it.padTarget += (x - dragX) * DRAG_GAIN }
        dragX = x
    }

    fun pointerUp(id: Int, x: Float, y: Float) {
        if (id == dragId) {
            dragId = -1
            // Lâcher le doigt lance la balle qui attend sur la raquette.
            if (mode == Mode.PLAY) world?.let { if (it.waiting) it.launch() }
            return
        }
        if (id != tapId) return
        tapId = -1
        if (mode == Mode.PLAY) return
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
            Mode.HOME -> drawHome(s)
            Mode.HELP -> drawHelp(s)
            Mode.OPTIONS -> drawOptions(s)
            Mode.PLAY -> { world?.draw(s); pauseIcon(s) }
            Mode.PAUSE -> { world?.draw(s); drawPause(s) }
            Mode.RESULT -> { world?.draw(s); drawResult(s) }
        }
        overlay?.invoke()
    }

    private fun t(text: PaText, vararg args: Any) = host.text(text, *args)

    private fun pauseIcon(s: SfScreen) {
        s.rect(w - 20, 7, 3, 9, SfPal.PALE); s.rect(w - 14, 7, 3, 9, SfPal.PALE)
    }

    /** Un bouton à sa largeur naturelle. [align] : 0 calé à gauche sur [x], 1 centré, 2 calé à droite. */
    private fun button(s: SfScreen, label: String, x: Int, y: Int, align: Int = 0, primary: Boolean = false, scale: Int = 1, action: () -> Unit): Int {
        val str = font.prepare(label)
        val bw = font.width(str) * scale + 18; val bh = 7 * scale + 12
        val x0 = if (align == 2) x - bw else if (align == 1) x - bw / 2 else x
        face(s, x0, y, bw, bh, primary)
        s.text(font, str, x0 + 9, y + 5, if (primary) SfPal.BLACK else SfPal.WHITE, 0, scale)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(PaSfx.UI); action() })
        return bw
    }

    private fun face(s: SfScreen, x0: Int, y: Int, bw: Int, bh: Int, primary: Boolean) {
        val f = if (primary) SfPal.ORANGE else SfPal.SLATE
        s.rect(x0, y, bw, bh, SfPal.BLACK)
        s.rect(x0 + 1, y + 1, bw - 2, bh - 2, f)
        s.rect(x0 + 1, y + 1, bw - 2, 1, if (primary) SfPal.CREAM else SfPal.GREY)
        s.rect(x0 + 1, y + 1, 1, bh - 2, if (primary) SfPal.CREAM else SfPal.GREY)
        s.rect(x0 + 1, y + bh - 3, bw - 2, 2, if (primary) SfPal.FLAME else SfPal.NAVY)
        s.rect(x0 + bw - 2, y + 1, 1, bh - 2, if (primary) SfPal.FLAME else SfPal.NAVY)
    }

    private fun panel(s: SfScreen, x: Int, y: Int, pw: Int, ph: Int, edge: Int = SfPal.SLATE) {
        s.rect(x, y, pw, ph, SfPal.BLACK); s.rect(x + 1, y + 1, pw - 2, ph - 2, SfPal.NAVY)
        s.frame(x + 2, y + 2, pw - 4, ph - 4, edge)
    }

    /** Un choix à plusieurs valeurs : un bouton qui montre la valeur, et sa liste qui passe par-dessus tout. */
    private fun dropdown(s: SfScreen, id: Int, options: List<String>, current: Int, right: Int, y: Int, icon: ((Int, Int, Int) -> Unit)? = null, pick: (Int) -> Unit) {
        button(s, options[current] + " ▼", right, y, align = 2) { openMenu = if (openMenu == id) 0 else id }
        if (openMenu != id) return
        overlay = {
            val lead = if (icon != null) 42 else 0
            val width = options.maxOf { font.width(font.prepare(it)) } + 22 + lead
            val x0 = right - width; val y0 = y + 22
            buttons.add(Btn(0, 0, w, h) { openMenu = 0 })
            s.rect(x0 - 2, y0 - 2, width + 4, options.size * 20 + 10, SfPal.BLACK)
            panel(s, x0, y0, width, options.size * 20 + 6)
            for ((i, label) in options.withIndex()) {
                val yy = y0 + 4 + i * 20
                if (i == current) s.rect(x0 + 3, yy, width - 6, 18, SfPal.SLATE)
                icon?.invoke(i, x0 + 26, yy + 5)
                s.text(font, label, x0 + 10 + lead, yy + 5, if (i == current) SfPal.YELLOW else SfPal.WHITE)
                buttons.add(Btn(x0, yy, width, 20) { pick(i); openMenu = 0; host.sfx(PaSfx.UI) })
            }
        }
    }

    private fun gearButton(s: SfScreen, right: Int, y: Int, action: () -> Unit) {
        val bw = 21; val bh = 19; val x0 = right - bw
        face(s, x0, y, bw, bh, false)
        for ((gy, row) in GEAR.withIndex()) for ((gx, c) in row.withIndex()) if (c == '#') s.px(x0 + 5 + gx, y + 4 + gy, SfPal.WHITE)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(PaSfx.UI); action() })
    }

    /** Grand titre à bandes de couleur. */
    private fun logo(s: SfScreen, text: String, cx: Int, y: Int, scale: Int, ramp: String) {
        val str = font.prepare(text)
        var x = cx - font.width(str) * scale / 2
        for (ch in str) {
            val g = font.glyph(ch)
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) s.rect(x + gx * scale + scale / 2, y + gy * scale + scale / 2, scale, scale, SfPal.BLACK)
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) {
                val c = SfPal.of(ramp[(gy * ramp.length / g.h).coerceAtMost(ramp.length - 1)])
                s.rect(x + gx * scale, y + gy * scale, scale, scale, c)
                if (gy == 0) s.rect(x + gx * scale, y, scale, 1, SfPal.WHITE)
            }
            x += (g.w + 1) * scale
        }
    }

    /** Le fond des menus : le carrelage du monde carré. */
    private fun backdrop(s: SfScreen) {
        if (menuBgW != w || menuBgH != h) { menuBg = PaArt.tiles(w, h); menuBgW = w; menuBgH = h }
        System.arraycopy(menuBg, 0, s.buf, 0, w * h)
    }

    /** Trois étoiles : pleines pour celles gagnées, éteintes pour les autres. */
    private fun starRow(s: SfScreen, got: Int, x: Int, y: Int, scale: Int = 1) {
        val step = (font.glyph('★').w + 2) * scale
        for (i in 0 until 3) s.text(font, "★", x + i * step, y, if (i < got) SfPal.YELLOW else SfPal.SLATE, 0, scale, if (i < got) SfPal.BLACK else 0)
    }

    private fun starRowWidth(scale: Int) = ((font.glyph('★').w + 2) * 3 - 2) * scale

    private fun drawHome(s: SfScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { host.exit() }
        val bw = button(s, "?", w - 12, 12, align = 2) { go(Mode.HELP) }
        gearButton(s, w - 12 - bw - 6, 12) { go(Mode.OPTIONS) }
        val tall = h >= 520
        if (tall) logo(s, t(PaText.TITLE), w / 2, 52, if (font.width(font.prepare(t(PaText.TITLE))) * 5 <= w - 24) 5 else 4, "kkjjiih")
        // Le monde et ses niveaux : une tuile par niveau, avec son dessin en miniature.
        val cols = 3; val tw = 104; val th = 92; val gap = 8
        val gw = cols * tw + (cols - 1) * gap
        val gx = (w - gw) / 2
        // La raquette se choisit d'abord, au-dessus des niveaux.
        val py = if (tall) HOME_TOP else 38
        var gy = py + 28
        s.text(font, t(PaText.WORLD_1), gx, gy, SfPal.WHITE, 0, 2, SfPal.BLACK)
        gy += HOME_GRID - 28
        for ((i, level) in levels.withIndex()) {
            val x = gx + (i % cols) * (tw + gap); val y = gy + (i / cols) * (th + gap)
            if (y + th > h) break
            val open = progress.open(i)
            panel(s, x, y, tw, th, if (open) SfPal.STEEL else SfPal.SLATE)
            s.text(font, t(PaText.LEVEL, level.world, level.number), x + 8, y + th - 15, if (open) SfPal.WHITE else SfPal.STEEL)
            if (!open) continue
            thumbnail(s, level, x + 7, y + 8)
            starRow(s, progress.stars[i], x + tw - 8 - starRowWidth(1), y + th - 15)
            buttons.add(Btn(x, y, tw, th) { host.sfx(PaSfx.UI); start(i) })
        }
        paddleChoice(s, gx, gx + gw, py)
    }

    /** Le choix de la raquette : sa silhouette, et un bouton qui déroule les six formes. */
    private fun paddleChoice(s: SfScreen, left: Int, right: Int, y: Int) {
        val kinds = PaPad.entries
        progress.paddle = progress.paddle.coerceIn(0, kinds.size - 1)
        s.text(font, t(PaText.PADDLE), left, y + 6, SfPal.PALE, 0, 1, SfPal.BLACK)
        PaPaddle.icon(s, kinds[progress.paddle], left + font.width(font.prepare(t(PaText.PADDLE))) + 26, y + 5)
        dropdown(s, 5, kinds.map { t(it.label) }, progress.paddle, right, y, icon = { i, x, yy -> PaPaddle.icon(s, kinds[i], x, yy) }) {
            progress.paddle = it; host.save(progress); world?.setPaddle(kinds[it])
        }
    }

    /** Le niveau en petit : une brique = 6 × 3 pixels. */
    private fun thumbnail(s: SfScreen, level: PaLevel, x: Int, y: Int) {
        s.rect(x, y, Pa.COLS * 6, 60, SfPal.BLACK)
        for ((r, row) in level.rows.withIndex()) {
            if (r * 3 + 3 > 60) break
            for ((c, ch) in row.withIndex()) {
                val type = PaCode.type(ch)
                if (type < 0) continue
                val ramp = PaArt.RAMP[PaCode.tint(ch)]
                val color = when (type) { PaCode.HARD -> ramp[1]; else -> ramp[2] }
                s.rect(x + c * 6, y + 3 + r * 3, 5, 2, color)
            }
        }
    }

    private fun drawHelp(s: SfScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(PaText.HELP_TITLE), w / 2, 14, SfPal.WHITE, 1, 2, SfPal.BLACK)
        val pw = min(w - 24, 336); val x = (w - pw) / 2
        val rowH = min(72, (h - 50) / 5)
        val texts = arrayOf(PaText.HELP_SOLID, PaText.HELP_LIQUID, PaText.HELP_CLOUD, PaText.HELP_PLASMA, PaText.HELP_CATCH)
        for ((i, text) in texts.withIndex()) {
            val y = 46 + i * rowH
            panel(s, x, y, pw, rowH - 4)
            helpIcon(s, i, x + 22, y + (rowH - 4) / 2)
            s.paragraph(font, t(text), x + 46, y + 9, pw - 56, SfPal.PALE)
        }
    }

    /** Les quatre états de la matière, puis la raquette, en pictogrammes. */
    private fun helpIcon(s: SfScreen, i: Int, cx: Int, cy: Int) {
        val blink = (clock * 5f).toInt()
        when (i) {
            0 -> { val r = PaArt.RAMP[0]; s.rect(cx - 12, cy - 6, 24, 12, r[0]); s.rect(cx - 11, cy - 5, 22, 10, r[2]); s.rect(cx - 11, cy - 5, 22, 1, r[3]); s.rect(cx - 11, cy - 5, 1, 10, r[3]); s.rect(cx - 11, cy + 4, 22, 1, r[1]); s.rect(cx + 10, cy - 5, 1, 10, r[1]) }
            1 -> { val r = PaArt.RAMP[PaCode.ICE]; for (k in 0 until 9) { val x = cx - 10 + (k * 7) % 21; val y = cy - 8 + (k * 5 + blink) % 16; s.rect(x, y, 1, 2, r[3]) }; s.rect(cx - 12, cy + 8, 24, 2, r[2]); s.rect(cx - 12, cy + 8, 24, 1, r[3]) }
            2 -> { val r = PaArt.RAMP[PaCode.LIME]; s.disc(cx - 5f, cy + 1f, 5f, r[2]); s.disc(cx + 4f, cy - 1f, 6f, r[3]); s.disc(cx + 1f, cy + 3f, 5f, r[2]); s.disc(cx - 1f, cy - 3f, 4f, r[3]) }
            3 -> for (k in 0 until 26) { val a = k * 2.4f + blink; val d = (k % 5) * 2.2f; s.px(cx + (kotlin.math.cos(a) * d).toInt(), cy + (kotlin.math.sin(a) * d).toInt(), PaArt.PLASMA[(k + blink) % PaArt.PLASMA.size]) }
            else -> { s.rect(cx - 12, cy + 2, 24, 5, SfPal.BLACK); s.rect(cx - 11, cy + 3, 22, 3, SfPal.GREY); s.rect(cx - 9, cy + 1, 18, 1, SfPal.WHITE); s.rect(cx - 11, cy + 5, 12, 1, SfPal.ORANGE); val r = PaArt.RAMP[PaCode.ICE]; for (k in 0 until 4) s.rect(cx - 8 + k * 5, cy - 9 + (k * 3 + blink) % 8, 1, 2, r[3]) }
        }
    }

    private fun audioButtons(s: SfScreen, right: Int, y: Int) {
        button(s, t(if (progress.sound) PaText.SOUND_ON else PaText.SOUND_OFF), right, y, align = 2) { progress.sound = !progress.sound; host.save(progress); host.audioChanged(progress) }
        button(s, t(if (progress.music) PaText.MUSIC_ON else PaText.MUSIC_OFF), right, y + 25, align = 2) { progress.music = !progress.music; host.save(progress); host.audioChanged(progress) }
    }

    private fun drawOptions(s: SfScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(PaText.OPTIONS), w / 2, 14, SfPal.WHITE, 1, 2, SfPal.BLACK)
        val pw = min(w - 48, 312); val x = (w - pw) / 2
        panel(s, x, 60, pw, 106)
        audioButtons(s, x + pw - 16, 74)
        s.text(font, t(PaText.FPS), x + 16, 130, SfPal.PALE)
        dropdown(s, 2, listOf(t(PaText.FPS_60), t(PaText.FPS_120), t(PaText.FPS_MAX)), progress.fps.coerceIn(0, 2), x + pw - 16, 124) { progress.fps = it; host.save(progress) }
    }

    private fun drawPause(s: SfScreen) {
        s.shade(0, 0, w, h, SfPal.BLACK, 2)
        val pw = min(w - 80, 260); val x = (w - pw) / 2; val y = max(20, h / 2 - 90)
        panel(s, x, y, pw, 180)
        s.text(font, t(PaText.PAUSED), w / 2, y + 14, SfPal.WHITE, 1, 2)
        paddleChoice(s, x + 16, x + pw - 16, y + 144)
        button(s, t(PaText.RESUME), x + 16, y + 44, primary = true) { go(Mode.PLAY) }
        button(s, t(PaText.RETRY), x + 16, y + 69) { start(current) }
        button(s, t(PaText.QUIT), x + 16, y + 94) { toHome() }
        audioButtons(s, x + pw - 16, y + 69)
    }

    private fun drawResult(s: SfScreen) {
        val won = endStars > 0
        val pw = min(w - 40, 300); val x = (w - pw) / 2
        val ph = 170; val y0 = max(Pa.HUD + 8, h / 2 - 120)
        s.rect(x - 2, y0 - 2, pw + 4, ph + 4, SfPal.BLACK)
        panel(s, x, y0, pw, ph)
        s.text(font, t(if (won) PaText.CLEARED else PaText.FAILED), w / 2, y0 + 14, if (won) SfPal.YELLOW else SfPal.FLAME, 1, 2, SfPal.BLACK)
        starRow(s, endStars, w / 2 - starRowWidth(3) / 2, y0 + 44, 3)
        var y = y0 + 84
        fun line(label: String, value: String, color: Int = SfPal.WHITE) {
            s.text(font, label, x + 18, y, SfPal.GREY); s.text(font, value, x + pw - 18, y, color, 2); y += 14
        }
        line(t(PaText.SCORE), t(PaText.NUMBER, endScore), if (endBest && (clock * 4f).toInt() and 1 == 0) SfPal.YELLOW else SfPal.WHITE)
        line(t(PaText.BEST), t(PaText.NUMBER, progress.best[current]), SfPal.PALE)
        val by = y0 + ph - 30
        button(s, t(PaText.MENU), x + 16, by) { toHome() }
        val next = current + 1
        if (won && next < levels.size) button(s, t(PaText.NEXT), x + pw - 16, by, align = 2, primary = true) { start(next) }
        else button(s, t(PaText.RETRY), x + pw - 16, by, align = 2, primary = !won) { start(current) }
    }

    companion object {
        const val STEP = 1f / 120f
        /** La raquette va un peu plus loin que le doigt : on traverse l'écran sans lever la main. */
        const val DRAG_GAIN = 1.3f
        /** Accueil : de la ligne de la raquette au haut de la première tuile de niveau. */
        const val HOME_GRID = 50
        /** Accueil, écran haut : la ligne de la raquette, sous le titre. */
        const val HOME_TOP = 98
        const val TRACK_HOME = 0; const val TRACK_PLAY = 1; const val TRACK_CLEAR = 2; const val TRACK_FAIL = 3
        private val GEAR = arrayOf("....#.#....", ".#.#####.#.", "..#######..", ".###...###.", "####...####", ".###...###.", "####...####", ".###...###.", "..#######..", ".#.#####.#.", "....#.#....")
    }
}
