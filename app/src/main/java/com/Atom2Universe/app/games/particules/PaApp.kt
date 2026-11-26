package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxGame
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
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
    /** Le meilleur score du mode Sans fin. */
    var endlessBest = 0
    var sound = true
    var music = true
    /** Les morceaux : vrai les classiques, faux les originaux. */
    var classic = true
    /** Cadence d'affichage en partie : 0 pour 60 images par seconde, 1 pour 120, 2 sans limite. */
    var fps = 0
    /** La raquette choisie : un rang de [PaPad]. */
    var paddle = 0

    val cleared: Int get() = stars.count { it > 0 }
    val total: Int get() = best.sum()
}

/** Le jeu entier : accueil, partie, pause, bilan. Dessine dans [screen]. */
class PaApp(private val levels: List<PaLevel>, private val font: PxFont, private val host: PaHost, val progress: PaProgress, width: Int, height: Int) : PxGame {
    enum class Mode { HOME, HELP, OPTIONS, PLAY, PAUSE, RESULT }

    override var screen = PxScreen(width, height); private set
    var mode = Mode.HOME; private set
    var world: PaWorld? = null; private set
    private val w get() = screen.w
    private val h get() = screen.h
    private var clock = 0f
    private var acc = 0f
    private var track = -2
    private var seed = (System.nanoTime() and 0xffff).toInt()
    private var current = 0
    private var menuBg = IntArray(0); private var menuBgW = 0; private var menuBgH = 0; private var menuBgWorld = 0

    /** Les mondes, dans l'ordre du fichier, et celui que l'accueil montre. */
    /** Les mondes, puis le mode Sans fin (le « monde » 0), qui se choisit au même endroit. */
    private val worlds = levels.map { it.world }.distinct() + 0
    private var shown = 0
    private val thumbs = arrayOfNulls<IntArray>(levels.size)

    init {
        // L'accueil s'ouvre sur le monde du premier niveau qui reste à finir.
        val todo = levels.indices.firstOrNull { open(it) && progress.stars[it] == 0 } ?: 0
        shown = worlds.indexOf(levels[todo].world).coerceAtLeast(0)
    }

    /** Chaque monde est ouvert d'emblée ; dans un monde, un niveau s'ouvre quand le précédent est fini. */
    private fun open(level: Int) = level == 0 || levels[level].world != levels[level - 1].world || progress.stars[level - 1] > 0

    private fun worldName(world: Int) = t(when (world) { 0 -> PaText.ENDLESS; 1 -> PaText.WORLD_1; 2 -> PaText.WORLD_2; else -> PaText.WORLD_3 })

    // La grille des niveaux défile sous le doigt : son décalage, son élan, et jusqu'où elle peut aller.
    private var scroll = 0f
    private var scrollVel = 0f
    private var scrollMax = 0f
    private var scrolling = false
    private var gridTop = 0
    private var lastY = 0f; private var lastMove = 0f
    /** Vrai tant que la grille doit encore se placer sur le premier niveau à finir. */
    private var focus = true

    private var openMenu = 0
    private var overlay: (() -> Unit)? = null
    private class Btn(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit)
    private val buttons = ArrayList<Btn>()

    // Doigts : un seul guide la raquette, où qu'il se pose ; les menus prennent les appuis.
    private var dragId = -1; private var dragX = 0f
    private var tapId = -1; private var tapX = 0f; private var tapY = 0f

    // Bilan.
    private var endStars = 0; private var endScore = 0; private var endBest = false

    override val shake: Float get() = if (mode == Mode.PLAY) world?.shake ?: 0f else 0f
    /** Images par seconde utiles : le choix du joueur en partie (0 = sans limite), 30 dans les menus. */
    override val frameRate: Int get() = when (mode) {
        Mode.PLAY, Mode.RESULT -> when (progress.fps) { 0 -> 60; 1 -> 120; else -> 0 }
        Mode.PAUSE -> 15
        else -> 30
    }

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
        val wd = world
        when (mode) {
            Mode.PLAY -> if (wd != null) {
                wd.step(dt)
                if (wd.status == PaWorld.Status.CLEARED && wd.ended > 1.8f) finish(wd)
                else if (wd.status == PaWorld.Status.FAILED && wd.ended > 1.1f) finish(wd)
                else music(if (wd.status != PaWorld.Status.PLAYING) -1
                    // En musique classique, chaque niveau a sa pièce ; le Sans fin garde son répertoire.
                    else if (progress.classic && !wd.endless) PaChip.LEVEL_TRACK + current
                    else TRACK_WORLD + wd.level.world.coerceIn(0, 3))
            }
            Mode.RESULT -> wd?.step(dt)
            Mode.PAUSE -> Unit
            else -> music(TRACK_HOME)
        }
        // L'élan de la grille, une fois le doigt levé.
        if (mode == Mode.HOME && !scrolling && abs(scrollVel) > 4f) {
            scroll = (scroll + scrollVel * dt).coerceIn(0f, scrollMax)
            scrollVel *= 1f - min(1f, 4f * dt)
            if (scroll <= 0f || scroll >= scrollMax) scrollVel = 0f
        }
    }

    private fun music(t: Int) { if (t != track) { track = t; host.music(t) } }

    private fun go(m: Mode) { mode = m; openMenu = 0; dragId = -1; tapId = -1 }

    /** Lance un niveau, ou le mode Sans fin si [level] vaut [ENDLESS]. */
    private fun start(level: Int) {
        val pad = PaPad.entries[progress.paddle.coerceIn(0, PaPad.entries.size - 1)]
        if (level < 0) {
            current = ENDLESS
            shown = worlds.size - 1
            world = PaWorld(ENDLESS_LEVEL, font, host, seed++ * 7919, pad)
        } else {
            current = level.coerceIn(0, levels.size - 1)
            shown = worlds.indexOf(levels[current].world).coerceAtLeast(0)
            world = PaWorld(levels[current], font, host, seed++ * 7919 + current, pad)
        }
        go(Mode.PLAY)
    }

    private fun finish(wd: PaWorld) {
        if (wd.endless) {
            endStars = 0; endScore = wd.score
            endBest = wd.score > progress.endlessBest
            progress.endlessBest = max(progress.endlessBest, wd.score)
            progress.bestChain = max(progress.bestChain, wd.bestChain)
            host.save(progress)
            music(if (endBest) TRACK_CLEAR else TRACK_FAIL)
            go(Mode.RESULT)
            return
        }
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

    private fun toHome() { world = null; focus = true; go(Mode.HOME) }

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
    override fun pause() { if (mode == Mode.PLAY && world?.status == PaWorld.Status.PLAYING) { go(Mode.PAUSE); host.music(-1); track = -2 } }

    // ═══ Doigts ═══════════════════════════════════════════════════════════════════════════════

    override fun pointerDown(id: Int, x: Float, y: Float) {
        if (mode == Mode.PLAY) {
            if (x > w - 34 && y < Pa.HUD + 8) { pause(); host.sfx(PaSfx.UI); return }
            if (dragId == -1) { dragId = id; dragX = x }
        } else { tapId = id; tapX = x; tapY = y; scrolling = false; scrollVel = 0f }
    }

    override fun pointerMove(id: Int, x: Float, y: Float) {
        if (mode == Mode.HOME) {
            // Glisser dans la grille la fait défiler ; un appui sans glisser reste un appui.
            if (id != tapId || openMenu != 0) return
            if (!scrolling && abs(y - tapY) > 8f && tapY >= gridTop) { scrolling = true; lastY = y; lastMove = clock }
            if (scrolling) {
                val d = lastY - y
                scroll = (scroll + d).coerceIn(0f, scrollMax)
                scrollVel = d / max(.004f, clock - lastMove)
                lastY = y; lastMove = clock
            }
            return
        }
        if (mode != Mode.PLAY || id != dragId) return
        world?.let { it.padTarget += (x - dragX) * DRAG_GAIN }
        dragX = x
    }

    override fun pointerUp(id: Int, x: Float, y: Float) {
        if (id == dragId) {
            dragId = -1
            // Lâcher le doigt lance la balle qui attend sur la raquette.
            if (mode == Mode.PLAY) world?.let { if (it.waiting) it.launch() }
            return
        }
        if (id != tapId) return
        tapId = -1
        if (scrolling) { scrolling = false; return }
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

    private fun pauseIcon(s: PxScreen) {
        s.rect(w - 20, 7, 3, 9, PxPal.PALE); s.rect(w - 14, 7, 3, 9, PxPal.PALE)
    }

    /** Un bouton à sa largeur naturelle. [align] : 0 calé à gauche sur [x], 1 centré, 2 calé à droite. */
    private fun button(s: PxScreen, label: String, x: Int, y: Int, align: Int = 0, primary: Boolean = false, scale: Int = 1, action: () -> Unit): Int {
        val str = font.prepare(label)
        val bw = font.width(str) * scale + 18; val bh = 7 * scale + 12
        val x0 = if (align == 2) x - bw else if (align == 1) x - bw / 2 else x
        face(s, x0, y, bw, bh, primary)
        s.text(font, str, x0 + 9, y + 5, if (primary) PxPal.BLACK else PxPal.WHITE, 0, scale)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(PaSfx.UI); action() })
        return bw
    }

    private fun face(s: PxScreen, x0: Int, y: Int, bw: Int, bh: Int, primary: Boolean) {
        val f = if (primary) PxPal.ORANGE else PxPal.SLATE
        s.rect(x0, y, bw, bh, PxPal.BLACK)
        s.rect(x0 + 1, y + 1, bw - 2, bh - 2, f)
        s.rect(x0 + 1, y + 1, bw - 2, 1, if (primary) PxPal.CREAM else PxPal.GREY)
        s.rect(x0 + 1, y + 1, 1, bh - 2, if (primary) PxPal.CREAM else PxPal.GREY)
        s.rect(x0 + 1, y + bh - 3, bw - 2, 2, if (primary) PxPal.FLAME else PxPal.NAVY)
        s.rect(x0 + bw - 2, y + 1, 1, bh - 2, if (primary) PxPal.FLAME else PxPal.NAVY)
    }

    private fun panel(s: PxScreen, x: Int, y: Int, pw: Int, ph: Int, edge: Int = PxPal.SLATE) {
        s.rect(x, y, pw, ph, PxPal.BLACK); s.rect(x + 1, y + 1, pw - 2, ph - 2, PxPal.NAVY)
        s.frame(x + 2, y + 2, pw - 4, ph - 4, edge)
    }

    /** Un choix à plusieurs valeurs : un bouton qui montre la valeur, et sa liste qui passe par-dessus tout. */
    private fun dropdown(s: PxScreen, id: Int, options: List<String>, current: Int, right: Int, y: Int, icon: ((Int, Int, Int) -> Unit)? = null, pick: (Int) -> Unit) {
        button(s, options[current] + " ▼", right, y, align = 2) { openMenu = if (openMenu == id) 0 else id }
        if (openMenu != id) return
        overlay = {
            val lead = if (icon != null) 42 else 0
            val width = options.maxOf { font.width(font.prepare(it)) } + 22 + lead
            val x0 = right - width; val y0 = y + 22
            buttons.add(Btn(0, 0, w, h) { openMenu = 0 })
            s.rect(x0 - 2, y0 - 2, width + 4, options.size * 20 + 10, PxPal.BLACK)
            panel(s, x0, y0, width, options.size * 20 + 6)
            for ((i, label) in options.withIndex()) {
                val yy = y0 + 4 + i * 20
                if (i == current) s.rect(x0 + 3, yy, width - 6, 18, PxPal.SLATE)
                icon?.invoke(i, x0 + 26, yy + 5)
                s.text(font, label, x0 + 10 + lead, yy + 5, if (i == current) PxPal.YELLOW else PxPal.WHITE)
                buttons.add(Btn(x0, yy, width, 20) { pick(i); openMenu = 0; host.sfx(PaSfx.UI) })
            }
        }
    }

    private fun gearButton(s: PxScreen, right: Int, y: Int, action: () -> Unit) {
        val bw = 21; val bh = 19; val x0 = right - bw
        face(s, x0, y, bw, bh, false)
        for ((gy, row) in GEAR.withIndex()) for ((gx, c) in row.withIndex()) if (c == '#') s.px(x0 + 5 + gx, y + 4 + gy, PxPal.WHITE)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(PaSfx.UI); action() })
    }

    /** Grand titre à bandes de couleur. */
    private fun logo(s: PxScreen, text: String, cx: Int, y: Int, scale: Int, ramp: String) {
        val str = font.prepare(text)
        var x = cx - font.width(str) * scale / 2
        for (ch in str) {
            val g = font.glyph(ch)
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) s.rect(x + gx * scale + scale / 2, y + gy * scale + scale / 2, scale, scale, PxPal.BLACK)
            for (gy in 0 until g.h) for (gx in 0 until g.w) if (g.bits[gy * g.w + gx]) {
                val c = PxPal.of(ramp[(gy * ramp.length / g.h).coerceAtMost(ramp.length - 1)])
                s.rect(x + gx * scale, y + gy * scale, scale, scale, c)
                if (gy == 0) s.rect(x + gx * scale, y, scale, 1, PxPal.WHITE)
            }
            x += (g.w + 1) * scale
        }
    }

    /** Le fond des menus : celui du monde que l'accueil montre. */
    private fun backdrop(s: PxScreen) {
        val world = worlds[shown]
        if (menuBgW != w || menuBgH != h || menuBgWorld != world) { menuBg = PaArt.backdrop(world, w, h); menuBgW = w; menuBgH = h; menuBgWorld = world }
        System.arraycopy(menuBg, 0, s.buf, 0, w * h)
    }

    /** Trois étoiles : pleines pour celles gagnées, éteintes pour les autres. */
    private fun starRow(s: PxScreen, got: Int, x: Int, y: Int, scale: Int = 1) {
        val step = (font.glyph('★').w + 2) * scale
        for (i in 0 until 3) s.text(font, "★", x + i * step, y, if (i < got) PxPal.YELLOW else PxPal.SLATE, 0, scale, if (i < got) PxPal.BLACK else 0)
    }

    private fun starRowWidth(scale: Int) = ((font.glyph('★').w + 2) * 3 - 2) * scale

    private fun drawHome(s: PxScreen) {
        backdrop(s)
        val tall = h >= 520
        // Le monde et ses niveaux : une tuile par niveau, avec son dessin en miniature.
        val cols = 3; val tw = 104; val th = 92; val gap = 8
        val gw = cols * tw + (cols - 1) * gap
        val gx = (w - gw) / 2
        // La raquette se choisit d'abord, au-dessus des niveaux ; puis le monde ; dessous, ses niveaux.
        val py = if (tall) HOME_TOP else 38
        val gy = py + HOME_GRID
        gridTop = gy
        val world = worlds[shown]
        val count = levels.count { it.world == world }
        // La grille défile : elle est dessinée d'abord, et l'en-tête est reposé par-dessus ce qui dépasse.
        scrollMax = max(0f, ((count + cols - 1) / cols * (th + gap) + 4 - (h - gy)).toFloat())
        if (focus) {
            // À l'ouverture, la grille se place sur le premier niveau qui reste à finir.
            focus = false
            var k = -1; var todo = 0
            for ((i, level) in levels.withIndex()) { if (level.world != world) continue; k++; if (open(i) && progress.stars[i] == 0) { todo = k; break } }
            scroll = ((todo / cols - 1) * (th + gap)).toFloat()
        }
        scroll = scroll.coerceIn(0f, scrollMax)
        val off = scroll.toInt()
        if (world == 0) endlessTile(s, gx, gy, gw)
        var k = -1
        for ((i, level) in levels.withIndex()) {
            if (level.world != world) continue
            k++
            val x = gx + (k % cols) * (tw + gap); val y = gy + (k / cols) * (th + gap) - off
            if (y + th <= gy || y >= h) continue
            val open = open(i)
            panel(s, x, y, tw, th, if (open) PxPal.STEEL else PxPal.SLATE)
            s.text(font, t(PaText.LEVEL, level.world, level.number), x + 8, y + th - 15, if (open) PxPal.WHITE else PxPal.STEEL)
            if (!open) continue
            thumbnail(s, i, x + 7, y + 8)
            starRow(s, progress.stars[i], x + tw - 8 - starRowWidth(1), y + th - 15)
            // Seule la partie visible de la tuile prend l'appui.
            val top = max(y, gy)
            buttons.add(Btn(x, top, tw, y + th - top) { host.sfx(PaSfx.UI); start(i) })
        }
        // Un repère de défilement, le long de la grille.
        if (scrollMax > 0f) {
            val track = h - gy - 8; val bar = max(16, (track * (h - gy) / (h - gy + scrollMax)).toInt())
            s.rect(gx + gw + 3, gy + 4, 2, track, PxPal.NAVY)
            s.rect(gx + gw + 3, gy + 4 + ((track - bar) * scroll / scrollMax).toInt(), 2, bar, PxPal.STEEL)
        }
        // L'en-tête, reposé par-dessus les tuiles qui remontent.
        System.arraycopy(menuBg, 0, s.buf, 0, w * min(gy, h))
        button(s, "◀", 12, 12) { host.exit() }
        val bw = button(s, "?", w - 12, 12, align = 2) { go(Mode.HELP) }
        gearButton(s, w - 12 - bw - 6, 12) { go(Mode.OPTIONS) }
        if (tall) logo(s, t(PaText.TITLE), w / 2, 52, if (font.width(font.prepare(t(PaText.TITLE))) * 5 <= w - 24) 5 else 4, "kkjjiih")
        s.text(font, t(PaText.WORLD), gx, py + 31, PxPal.PALE, 0, 1, PxPal.BLACK)
        dropdown(s, 6, worlds.map { worldName(it) }, shown, gx + gw, py + 25) { shown = it; scroll = 0f; scrollVel = 0f; focus = true }
        paddleChoice(s, gx, gx + gw, py)
    }

    /** Le mode Sans fin : une seule tuile, avec le record, et la partie au bout du doigt. */
    private fun endlessTile(s: PxScreen, x: Int, y: Int, tw: Int) {
        val th = 92
        panel(s, x, y, tw, th, PxPal.STEEL)
        // Trois bandes en miniature, qui défilent comme dans le jeu.
        val slide = (clock * 10f).toInt()
        for (b in 0..2) {
            val by = y + 12 + b * 16
            for (px in 0 until tw - 20) {
                val u = Math.floorMod(if (b == 1) px + slide * (b + 2) / 2 else px - slide * (b + 2) / 2, 12 * 8)
                if (u % 12 == 0) continue
                val ramp = PaArt.RAMP[Math.floorMod(u / 12 + b * 3, 8)]
                s.rect(x + 10 + px, by, 1, 6, ramp[2]); s.px(x + 10 + px, by, ramp[3]); s.px(x + 10 + px, by + 5, ramp[1])
            }
        }
        s.text(font, t(PaText.BEST), x + 10, y + th - 22, PxPal.GREY)
        s.text(font, t(PaText.NUMBER, progress.endlessBest), x + 10 + font.width(font.prepare(t(PaText.BEST))) + 8, y + th - 22, PxPal.WHITE)
        button(s, "▶", x + tw - 10, y + th - 28, align = 2, primary = true) { start(ENDLESS) }
        buttons.add(Btn(x, y, tw, th) { host.sfx(PaSfx.UI); start(ENDLESS) })
    }

    /** Le choix de la raquette : sa silhouette, et un bouton qui déroule les six formes. */
    private fun paddleChoice(s: PxScreen, left: Int, right: Int, y: Int) {
        val kinds = PaPad.entries
        progress.paddle = progress.paddle.coerceIn(0, kinds.size - 1)
        s.text(font, t(PaText.PADDLE), left, y + 6, PxPal.PALE, 0, 1, PxPal.BLACK)
        PaPaddle.icon(s, kinds[progress.paddle], left + font.width(font.prepare(t(PaText.PADDLE))) + 26, y + 5)
        dropdown(s, 5, kinds.map { t(it.label) }, progress.paddle, right, y, icon = { i, x, yy -> PaPaddle.icon(s, kinds[i], x, yy) }) {
            progress.paddle = it; host.save(progress); world?.setPaddle(kinds[it])
        }
    }

    /** Le niveau en petit, au quart : dessiné une fois, puis recopié. */
    private fun thumbnail(s: PxScreen, level: Int, x: Int, y: Int) {
        val img = thumbs[level] ?: thumb(levels[level]).also { thumbs[level] = it }
        for (r in 0 until THUMB_H) if (y + r in 0 until s.h) System.arraycopy(img, r * THUMB_W, s.buf, (y + r) * s.w + x, THUMB_W)
    }

    private fun thumb(level: PaLevel): IntArray {
        val img = IntArray(THUMB_W * THUMB_H) { PxPal.BLACK }
        fun color(ch: Char): Int { val ramp = PaArt.RAMP[PaCode.tint(ch)]; return if (PaCode.type(ch) == PaCode.HARD) ramp[1] else ramp[2] }
        // La grille : une brique = 6 × 3 pixels, avec son joint.
        for ((r, row) in level.rows.withIndex()) {
            if (r * 3 + 6 > THUMB_H) break
            for ((c, ch) in row.withIndex()) {
                if (PaCode.type(ch) < 0) continue
                for (py in 0..1) for (px in 0..4) img[(3 + r * 3 + py) * THUMB_W + c * 6 + px] = color(ch)
            }
        }
        // Les pièces posées librement, au cinquième (elles descendent plus bas que la grille) :
        // chaque pixel de la vignette regarde le milieu de son carré de terrain.
        val q = 5f; val ox = ((THUMB_W - Pa.FW / q) / 2f).toInt()
        for (item in level.items) {
            val sh = item.shape; val c = color(item.code)
            val x0 = (sh.minX / q).toInt().coerceAtLeast(0); val x1 = (sh.maxX / q).toInt().coerceAtMost(THUMB_W - 1 - 2 * ox)
            val y0 = ((sh.minY - THUMB_TOP) / q).toInt().coerceAtLeast(0); val y1 = ((sh.maxY - THUMB_TOP) / q).toInt().coerceAtMost(THUMB_H - 1)
            for (py in y0..y1) for (px in x0..x1) if (sh.depth((px + .5f) * q, THUMB_TOP + (py + .5f) * q) >= -1f) img[py * THUMB_W + ox + px] = c
        }
        return img
    }

    private fun drawHelp(s: PxScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(PaText.HELP_TITLE), w / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        val pw = min(w - 24, 336); val x = (w - pw) / 2
        val rowH = min(72, (h - 50) / 5)
        val texts = arrayOf(PaText.HELP_SOLID, PaText.HELP_LIQUID, PaText.HELP_CLOUD, PaText.HELP_PLASMA, PaText.HELP_CATCH)
        for ((i, text) in texts.withIndex()) {
            val y = 46 + i * rowH
            panel(s, x, y, pw, rowH - 4)
            helpIcon(s, i, x + 22, y + (rowH - 4) / 2)
            s.paragraph(font, t(text), x + 46, y + 9, pw - 56, PxPal.PALE)
        }
    }

    /** Les quatre états de la matière, puis la raquette, en pictogrammes. */
    private fun helpIcon(s: PxScreen, i: Int, cx: Int, cy: Int) {
        val blink = (clock * 5f).toInt()
        when (i) {
            0 -> { val r = PaArt.RAMP[0]; s.rect(cx - 12, cy - 6, 24, 12, r[0]); s.rect(cx - 11, cy - 5, 22, 10, r[2]); s.rect(cx - 11, cy - 5, 22, 1, r[3]); s.rect(cx - 11, cy - 5, 1, 10, r[3]); s.rect(cx - 11, cy + 4, 22, 1, r[1]); s.rect(cx + 10, cy - 5, 1, 10, r[1]) }
            1 -> { val r = PaArt.RAMP[PaCode.ICE]; for (k in 0 until 9) { val x = cx - 10 + (k * 7) % 21; val y = cy - 8 + (k * 5 + blink) % 16; s.rect(x, y, 1, 2, r[3]) }; s.rect(cx - 12, cy + 8, 24, 2, r[2]); s.rect(cx - 12, cy + 8, 24, 1, r[3]) }
            2 -> { val r = PaArt.RAMP[PaCode.LIME]; s.disc(cx - 5f, cy + 1f, 5f, r[2]); s.disc(cx + 4f, cy - 1f, 6f, r[3]); s.disc(cx + 1f, cy + 3f, 5f, r[2]); s.disc(cx - 1f, cy - 3f, 4f, r[3]) }
            3 -> for (k in 0 until 26) { val a = k * 2.4f + blink; val d = (k % 5) * 2.2f; s.px(cx + (kotlin.math.cos(a) * d).toInt(), cy + (kotlin.math.sin(a) * d).toInt(), PaArt.PLASMA[(k + blink) % PaArt.PLASMA.size]) }
            else -> { s.rect(cx - 12, cy + 2, 24, 5, PxPal.BLACK); s.rect(cx - 11, cy + 3, 22, 3, PxPal.GREY); s.rect(cx - 9, cy + 1, 18, 1, PxPal.WHITE); s.rect(cx - 11, cy + 5, 12, 1, PxPal.ORANGE); val r = PaArt.RAMP[PaCode.ICE]; for (k in 0 until 4) s.rect(cx - 8 + k * 5, cy - 9 + (k * 3 + blink) % 8, 1, 2, r[3]) }
        }
    }

    private fun audioButtons(s: PxScreen, right: Int, y: Int) {
        button(s, t(if (progress.sound) PaText.SOUND_ON else PaText.SOUND_OFF), right, y, align = 2) { progress.sound = !progress.sound; host.save(progress); host.audioChanged(progress) }
        button(s, t(if (progress.music) PaText.MUSIC_ON else PaText.MUSIC_OFF), right, y + 25, align = 2) { progress.music = !progress.music; host.save(progress); host.audioChanged(progress) }
    }

    private fun drawOptions(s: PxScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(PaText.OPTIONS), w / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        val pw = min(w - 48, 312); val x = (w - pw) / 2
        panel(s, x, 60, pw, 136)
        audioButtons(s, x + pw - 16, 74)
        s.text(font, t(PaText.FPS), x + 16, 130, PxPal.PALE)
        dropdown(s, 2, listOf(t(PaText.FPS_60), t(PaText.FPS_120), t(PaText.FPS_MAX)), progress.fps.coerceIn(0, 2), x + pw - 16, 124) { progress.fps = it; host.save(progress) }
        s.text(font, t(PaText.MUSIC_STYLE), x + 16, 160, PxPal.PALE)
        dropdown(s, 3, listOf(t(PaText.MUSIC_CLASSIC), t(PaText.MUSIC_ORIGINAL)), if (progress.classic) 0 else 1, x + pw - 16, 154) {
            progress.classic = it == 0; host.save(progress); host.audioChanged(progress)
        }
    }

    private fun drawPause(s: PxScreen) {
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        val pw = min(w - 80, 260); val x = (w - pw) / 2; val y = max(20, h / 2 - 90)
        panel(s, x, y, pw, 180)
        s.text(font, t(PaText.PAUSED), w / 2, y + 14, PxPal.WHITE, 1, 2)
        paddleChoice(s, x + 16, x + pw - 16, y + 144)
        button(s, t(PaText.RESUME), x + 16, y + 44, primary = true) { go(Mode.PLAY) }
        button(s, t(PaText.RETRY), x + 16, y + 69) { start(current) }
        button(s, t(PaText.QUIT), x + 16, y + 94) { toHome() }
        audioButtons(s, x + pw - 16, y + 69)
    }

    private fun drawResult(s: PxScreen) {
        val won = endStars > 0
        val endless = current == ENDLESS
        val pw = min(w - 40, 300); val x = (w - pw) / 2
        val ph = 170; val y0 = max(Pa.HUD + 8, h / 2 - 120)
        s.rect(x - 2, y0 - 2, pw + 4, ph + 4, PxPal.BLACK)
        panel(s, x, y0, pw, ph)
        s.text(font, t(if (endless) PaText.ENDLESS else if (won) PaText.CLEARED else PaText.FAILED), w / 2, y0 + 14, if (won || endless) PxPal.YELLOW else PxPal.FLAME, 1, 2, PxPal.BLACK)
        if (!endless) starRow(s, endStars, w / 2 - starRowWidth(3) / 2, y0 + 44, 3)
        var y = if (endless) y0 + 60 else y0 + 84
        fun line(label: String, value: String, color: Int = PxPal.WHITE) {
            s.text(font, label, x + 18, y, PxPal.GREY); s.text(font, value, x + pw - 18, y, color, 2); y += 14
        }
        line(t(PaText.SCORE), t(PaText.NUMBER, endScore), if (endBest && (clock * 4f).toInt() and 1 == 0) PxPal.YELLOW else PxPal.WHITE)
        line(t(PaText.BEST), t(PaText.NUMBER, if (endless) progress.endlessBest else progress.best[current]), PxPal.PALE)
        val by = y0 + ph - 30
        button(s, t(PaText.MENU), x + 16, by) { toHome() }
        val next = current + 1
        if (endless) button(s, t(PaText.RETRY), x + pw - 16, by, align = 2, primary = true) { start(ENDLESS) }
        else if (won && next < levels.size) button(s, t(PaText.NEXT), x + pw - 16, by, align = 2, primary = true) { start(next) }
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
        /** Le mode Sans fin, à la place d'un rang de niveau. */
        const val ENDLESS = -1
        val ENDLESS_LEVEL = PaLevel(0, 0, emptyList())
        /** La vignette d'un niveau : le haut du terrain au quart. */
        private const val THUMB_W = 90
        private const val THUMB_H = 60
        private const val THUMB_TOP = 24
        /** Les morceaux de [PaChip] : accueil, niveau fini, partie perdue, puis un thème par monde (0 Sans fin, 1 Carré, 2 Rond, 3 Facettes). */
        const val TRACK_HOME = 0; const val TRACK_CLEAR = 1; const val TRACK_FAIL = 2; const val TRACK_WORLD = 3
        private val GEAR = arrayOf("....#.#....", ".#.#####.#.", "..#######..", ".###...###.", "####...####", ".###...###.", "####...####", ".###...###.", "..#######..", ".#.#####.#.", "....#.#....")
    }
}
