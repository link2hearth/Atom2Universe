package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxGame
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** L'hôte Android : sons, musique, sauvegarde, neutrinos. */
interface SvHost : SvOut {
    /** Piste à jouer en boucle (-1 : silence). */
    fun music(track: Int)
    /** L'intensité de la musique, de 0 (calme) à 3 (déluge). */
    fun musicIntensity(level: Int) {}
    fun save(p: SvProgress)
    /** Une boucle est terminée ; rend les neutrinos gagnés. */
    fun loopReward(loop: Int, rank: Int, firstTime: Boolean): Int
    fun audioChanged(p: SvProgress)
    fun exit()
}

/** Le jeu entier : accueil, sac, partie en cours, pause, bilan. Dessine dans [screen]. */
class SvApp(private val art: SvArt, private val font: PxFont, private val host: SvHost, val progress: SvProgress, width: Int, height: Int) : PxGame {
    enum class Mode { HOME, BAG, HELP, OPTIONS, PLAY, PAUSE, RESULT }

    override var screen = PxScreen(width, height); private set
    var mode = Mode.HOME; private set
    var world: SvWorld? = null; private set
    private val w get() = screen.w
    private val h get() = screen.h
    private var clock = 0f
    private var acc = 0f
    private var modeT = 0f
    private var track = -2
    private var seed = (System.nanoTime() and 0xffff).toInt()
    private val rnd = Random(seed)
    private val tiles = HashMap<String, IntArray>()
    private val dimTiles = HashMap<String, IntArray>()
    private val pen = SvPen()
    private val pose = SvPose()

    /** La liste déroulante ouverte (0 : aucune). */
    private var openMenu = 0
    private var overlay: (() -> Unit)? = null
    private class Btn(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit)
    private val buttons = ArrayList<Btn>()

    // Doigts : un stick par moitié d'écran, et les appuis des menus.
    private var moveId = -1; private var moveOX = 0f; private var moveOY = 0f; private var moveX = 0f; private var moveY = 0f
    private var aimId = -1; private var aimOX = 0f; private var aimOY = 0f; private var aimX = 0f; private var aimY = 0f
    private var tapId = -1; private var tapX = 0f; private var tapY = 0f

    // Bilan de fin de partie.
    private var endCleared = false; private var endFirst = false; private var endNeutrinos = 0; private var endWeapon = -1
    private var endLoop = 0; private var endRank = 0; private var endShards = 0; private var endNewLoop = false
    private var endPoints = 0; private var endFrom = 0

    override val shake: Float get() = if (mode == Mode.PLAY) world?.shake ?: 0f else 0f
    /** Vrai tant qu'une partie se joue : l'hôte garde alors l'écran pour lui. */
    val playing: Boolean get() = mode == Mode.PLAY
    /** Images par seconde utiles : le choix du joueur en partie (0 = sans limite), 30 dans les menus. */
    override val frameRate: Int get() = when (mode) {
        Mode.PLAY, Mode.RESULT -> when (progress.fps) { 0 -> 60; 1 -> 120; else -> 0 }
        Mode.PAUSE -> 15
        else -> 30
    }

    override fun resize(width: Int, height: Int) {
        if (width != screen.w) screen = PxScreen(width, height) else screen.resize(height)
        world?.resize(screen.w, screen.h)
    }

    // ═══ Boucle ═══════════════════════════════════════════════════════════════════════════════

    override fun frame(elapsed: Float) {
        acc = min(acc + elapsed, STEP * 6)
        while (acc >= STEP) { acc -= STEP; step(STEP) }
        draw()
    }

    fun step(dt: Float) {
        clock += dt; modeT += dt
        val wd = world
        when (mode) {
            Mode.PLAY -> if (wd != null) {
                feed(wd)
                wd.step(dt)
                if (wd.status == SvWorld.Status.CLEARED && wd.ended > 2.2f) finish(wd)
                else if (wd.status == SvWorld.Status.DEAD && wd.ended > 1.5f) finish(wd)
                music(if (wd.status != SvWorld.Status.PLAYING) -1 else if (wd.boss != null) TRACK_BOSS else wd.theme.track)
                host.musicIntensity(wd.musicLevel)
            }
            Mode.RESULT -> wd?.step(dt)
            Mode.PAUSE -> Unit
            // L'accueil respire : une vingtaine de secondes posée, une vingtaine pleine.
            else -> { music(TRACK_HOME); host.musicIntensity(if ((clock / 20f).toInt() % 2 == 0) 1 else 2) }
        }
    }

    /** Traduit les deux sticks en commandes pour le monde. */
    private fun feed(wd: SvWorld) {
        if (moveId != -1) {
            val dx = moveX - moveOX; val dy = moveY - moveOY
            wd.moveX = (dx / STICK).coerceIn(-1f, 1f); wd.moveY = (dy / STICK).coerceIn(-1f, 1f)
        } else { wd.moveX = 0f; wd.moveY = 0f }
        val ax = aimX - aimOX; val ay = aimY - aimOY; val al = sqrt(ax * ax + ay * ay)
        if (aimId != -1 && al > 6f) { wd.stickAim = true; wd.stickAimX = ax / al; wd.stickAimY = ay / al } else wd.stickAim = false
    }

    private fun music(t: Int) { if (t != track) { track = t; host.music(t) } }

    private fun go(m: Mode) { mode = m; modeT = 0f; openMenu = 0; moveId = -1; aimId = -1; tapId = -1 }

    // ═══ Déroulement ══════════════════════════════════════════════════════════════════════════

    private fun start() {
        val loop = progress.selected.coerceIn(0, progress.open - 1)
        val rank = progress.rank[loop].coerceIn(0, progress.ranks[loop])
        if (!progress.owns(progress.weapon)) progress.weapon = 0
        world = SvWorld(art, font, host, loop, rank, SvStats(progress), seed++ * 7919 + loop, w, h)
        endLoop = loop; endRank = rank
        host.sfx(SvSfx.START)
        go(Mode.PLAY)
    }

    private fun finish(wd: SvWorld) {
        endCleared = wd.status == SvWorld.Status.CLEARED
        endShards = wd.shardsGot
        progress.shards += wd.shardsGot
        progress.bestKills = max(progress.bestKills, wd.kills)
        endFirst = false; endNeutrinos = 0; endWeapon = -1; endNewLoop = false
        // Le rang le plus haut d'une boucle est celui qu'il reste à vaincre : le finir ouvre le suivant.
        val frontier = endRank == progress.ranks[endLoop]
        if (endCleared) {
            endFirst = frontier
            endNeutrinos = host.loopReward(endLoop, endRank, endFirst)
            if (endFirst) {
                progress.ranks[endLoop]++; progress.best[endLoop] = 0f
                if (endRank == 0) {
                    val next = endLoop + 1
                    endNewLoop = next < SvThemes.COUNT
                    if (next < SvWeapon.ALL.size && !progress.owns(next)) { progress.weaponLevel[next] = 1; endWeapon = next }
                }
            }
        } else if (frontier) progress.best[endLoop] = max(progress.best[endLoop], wd.time)
        // Le bonus de la boucle : chaque partie le nourrit, d'autant plus qu'on a tenu longtemps.
        endFrom = progress.bonus[endLoop]
        endPoints = SvBonus.points(wd.time, endCleared, endRank)
        progress.addBonus(endLoop, endPoints)
        host.save(progress)
        music(if (endCleared) TRACK_CLEAR else TRACK_FAIL)
        go(Mode.RESULT)
    }

    private fun toHome() { world = null; go(Mode.HOME) }

    /** Bouton retour du système. */
    fun onBack() {
        when (mode) {
            Mode.HOME -> host.exit()
            Mode.BAG, Mode.HELP, Mode.OPTIONS -> go(Mode.HOME)
            Mode.PLAY -> pause()
            Mode.PAUSE -> go(Mode.PLAY)
            Mode.RESULT -> toHome()
        }
        host.sfx(SvSfx.BACK)
    }

    /** L'application passe en arrière-plan : une partie en cours se met en pause. */
    override fun pause() { if (mode == Mode.PLAY && world?.status == SvWorld.Status.PLAYING) { go(Mode.PAUSE); host.music(-1); track = -2 } }

    // ═══ Doigts ═══════════════════════════════════════════════════════════════════════════════

    private fun dashX() = w - 34f
    private fun dashY() = h * .58f
    private fun specialY() = h * .58f - 58f

    override fun pointerDown(id: Int, x: Float, y: Float) {
        val wd = world
        if (mode == Mode.PLAY && wd != null) {
            if (x > w - 30 && y < 30) { pause(); host.sfx(SvSfx.UI); return }
            if (near(x, y, dashX(), dashY(), 28f)) { wd.dashAsked = true; return }
            if (near(x, y, dashX(), specialY(), 28f)) { wd.specialAsked = true; return }
            if (x < w / 2f) { if (moveId == -1) { moveId = id; moveOX = x; moveOY = y; moveX = x; moveY = y } }
            else if (aimId == -1) { aimId = id; aimOX = x; aimOY = y; aimX = x; aimY = y }
        } else { tapId = id; tapX = x; tapY = y }
    }

    private fun near(x: Float, y: Float, cx: Float, cy: Float, r: Float) = (x - cx) * (x - cx) + (y - cy) * (y - cy) < r * r

    override fun pointerMove(id: Int, x: Float, y: Float) {
        if (mode != Mode.PLAY) return
        if (id == moveId) {
            moveX = x; moveY = y
            // Le stick suit le pouce qui s'éloigne : pas besoin de revenir au centre pour changer de cap.
            val dx = x - moveOX; val dy = y - moveOY; val d = sqrt(dx * dx + dy * dy)
            if (d > STICK * 1.5f) { moveOX = x - dx / d * STICK * 1.5f; moveOY = y - dy / d * STICK * 1.5f }
        } else if (id == aimId) {
            aimX = x; aimY = y
            val dx = x - aimOX; val dy = y - aimOY; val d = sqrt(dx * dx + dy * dy)
            if (d > STICK * 1.5f) { aimOX = x - dx / d * STICK * 1.5f; aimOY = y - dy / d * STICK * 1.5f }
        }
    }

    override fun pointerUp(id: Int, x: Float, y: Float) {
        if (id == moveId) { moveId = -1; return }
        if (id == aimId) { aimId = -1; return }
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
            Mode.BAG -> drawBag(s)
            Mode.HELP -> drawHelp(s)
            Mode.OPTIONS -> drawOptions(s)
            Mode.PLAY -> { world?.draw(s); drawControls(s) }
            Mode.PAUSE -> { world?.draw(s); drawPause(s) }
            Mode.RESULT -> { world?.draw(s); drawResult(s) }
        }
        overlay?.invoke()
    }

    private fun t(text: SvText, vararg args: Any) = host.text(text, *args)
    private fun time(seconds: Float): String { val n = seconds.toInt(); return t(SvText.TIME, n / 60, n % 60) }

    /** Un bouton à sa largeur naturelle. [align] : 0 calé à gauche sur [x], 1 centré, 2 calé à droite. */
    private fun button(s: PxScreen, label: String, x: Int, y: Int, align: Int = 0, primary: Boolean = false, scale: Int = 1, action: () -> Unit): Int {
        val str = font.prepare(label)
        val bw = font.width(str) * scale + 18; val bh = 7 * scale + 12
        val x0 = if (align == 2) x - bw else if (align == 1) x - bw / 2 else x
        face(s, x0, y, bw, bh, primary)
        s.text(font, str, x0 + 9, y + 5, if (primary) PxPal.BLACK else PxPal.WHITE, 0, scale)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(SvSfx.UI); action() })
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

    private fun panel(s: PxScreen, x: Int, y: Int, pw: Int, ph: Int) {
        s.rect(x, y, pw, ph, PxPal.BLACK); s.rect(x + 1, y + 1, pw - 2, ph - 2, PxPal.NAVY)
        s.frame(x + 2, y + 2, pw - 4, ph - 4, PxPal.SLATE)
    }

    /** Un choix à plusieurs valeurs : un bouton qui montre la valeur, et sa liste qui passe par-dessus tout. */
    private fun dropdown(s: PxScreen, id: Int, options: List<String>, current: Int, right: Int, y: Int, pick: (Int) -> Unit) {
        button(s, options[current] + " ▼", right, y, align = 2) { openMenu = if (openMenu == id) 0 else id }
        if (openMenu != id) return
        overlay = {
            val width = options.maxOf { font.width(font.prepare(it)) } + 22
            val x0 = right - width; val y0 = y + 22
            buttons.add(Btn(0, 0, w, h) { openMenu = 0 })
            s.rect(x0 - 2, y0 - 2, width + 4, options.size * 20 + 10, PxPal.BLACK)
            panel(s, x0, y0, width, options.size * 20 + 6)
            for ((i, label) in options.withIndex()) {
                val yy = y0 + 4 + i * 20
                if (i == current) s.rect(x0 + 3, yy, width - 6, 18, PxPal.SLATE)
                s.text(font, label, x0 + 10, yy + 5, if (i == current) PxPal.YELLOW else PxPal.WHITE)
                buttons.add(Btn(x0, yy, width, 20) { pick(i); openMenu = 0; host.sfx(SvSfx.UI) })
            }
        }
    }

    private fun gearButton(s: PxScreen, right: Int, y: Int, action: () -> Unit) {
        val bw = 21; val bh = 19; val x0 = right - bw
        face(s, x0, y, bw, bh, false)
        for ((gy, row) in GEAR.withIndex()) for ((gx, c) in row.withIndex()) if (c == '#') s.px(x0 + 5 + gx, y + 4 + gy, PxPal.WHITE)
        buttons.add(Btn(x0 - 4, y - 6, bw + 8, bh + 12) { host.sfx(SvSfx.UI); action() })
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

    private fun tile(theme: SvTheme) = tiles.getOrPut(theme.id) { art.ground(theme) }

    /** Le sol d'un thème dans un rectangle, qui défile lentement. */
    private fun groundRect(s: PxScreen, tl: IntArray, x0: Int, y0: Int, rw: Int, rh: Int, scroll: Int) {
        val n = SvArt.TILE
        val xa = max(0, x0); val xb = min(w, x0 + rw)
        for (y in max(0, y0) until min(h, y0 + rh)) {
            val row = Math.floorMod(y - y0, n) * n
            for (x in xa until xb) s.buf[y * s.w + x] = tl[row + Math.floorMod(x - x0 + scroll, n)]
        }
    }

    /** Le fond des menus : le sol de la boucle choisie, assombri (de vraies couleurs sombres, pas une trame : elle clignoterait en défilant). */
    private fun backdrop(s: PxScreen) {
        val theme = SvThemes.of(progress.selected)
        groundRect(s, dimTiles.getOrPut(theme.id) { SvArt.dim(tile(theme), .4f) }, 0, 0, w, h, (clock * 6f).toInt())
    }

    /** Une créature vivante dans un menu : elle marche sur place. */
    private fun creature(s: PxScreen, body: SvBody, x: Float, y: Float, salt: Int, mirror: Boolean = false) {
        pose.t = clock + salt; pose.stride = clock * 26f + salt * 7f; pose.aimX = 1f; pose.aimY = 0f
        pose.windup = 0f; pose.strike = 0f; pose.hurt = 0f; pose.hp = 1f; pose.mode = 0; pose.seed = salt
        pen.reset(); body.look.anim(pen, pose)
        SvArt.shadow(s, x, y + body.foot - 1f, body.halfWidth, PxPal.BLACK)
        pen.paint(s, body, x, y, mirror, 0)
    }

    private fun shardCount(s: PxScreen, value: Int, right: Int, y: Int, color: Int = PxPal.AQUA) {
        val label = t(SvText.NUMBER, value)
        s.text(font, label, right, y, color, 2, 1, PxPal.BLACK)
        s.blit(art.shard, right - font.width(font.prepare(label)) - 8, y)
    }

    /** Ce qu'une boucle ignore (barré de rouge) et ce qu'elle craint (étoile). */
    private fun affinities(s: PxScreen, theme: SvTheme, x: Int, y: Int) {
        var cx = x
        for (e in theme.immune) {
            val icon = art.elements[e.ordinal]
            s.blit(icon, cx, y, PxPal.STEEL)
            s.line(cx - 1, y + icon.h, cx + icon.w, y - 1, PxPal.RED); s.line(cx, y + icon.h, cx + icon.w + 1, y - 1, PxPal.RED)
            cx += icon.w + 10
        }
        theme.weak?.let { e ->
            val icon = art.elements[e.ordinal]
            s.blit(icon, cx, y)
            s.text(font, "★", cx + icon.w + 2, y + 1, PxPal.YELLOW, 0, 1, PxPal.BLACK)
        }
    }

    private fun drawHome(s: PxScreen) {
        backdrop(s)
        val tall = h >= 520
        button(s, "◀", 12, 12) { host.exit() }
        val bw = button(s, "?", w - 12, 12, align = 2) { go(Mode.HELP) }
        gearButton(s, w - 12 - bw - 6, 12) { go(Mode.OPTIONS) }
        if (tall) logo(s, t(SvText.TITLE), w / 2, 48, 5, "ccbbaa9")
        progress.selected = progress.selected.coerceIn(0, progress.open - 1)
        val loop = progress.selected
        progress.rank[loop] = progress.rank[loop].coerceIn(0, progress.ranks[loop])
        val rank = progress.rank[loop]
        val theme = SvThemes.of(loop)
        val cw = min(w - 24, 336); val cx = (w - cw) / 2; val cy = if (tall) 104 else 38; val ch = 170
        panel(s, cx, cy, cw, ch)
        s.text(font, if (rank == 0) t(SvText.LOOP, loop + 1) else t(SvText.LOOP_RANK, loop + 1, rank), cx + 12, cy + 10, PxPal.YELLOW)
        s.text(font, t(theme.name), cx + 12, cy + 23, PxPal.WHITE, 0, 2, PxPal.BLACK)
        // Le rang : un seul bouton, qui déroule les rangs ouverts.
        val several = progress.ranks[loop] > 0
        if (several) dropdown(s, 3, (0..progress.ranks[loop]).map { t(SvText.RANK, it) }, rank, cx + cw - 8, cy + 6) { progress.rank[loop] = it; host.save(progress) }
        val markY = if (several) cy + 29 else cy + 10
        if (rank < progress.ranks[loop]) s.text(font, "★", cx + cw - 12, markY, PxPal.YELLOW, 2, 1, PxPal.BLACK)
        else if (progress.best[loop] > 0f) s.text(font, time(progress.best[loop]), cx + cw - 12, markY, PxPal.PALE, 2)
        // La vitrine : le sol de la boucle et quelques-uns de ses habitants.
        val vx = cx + 6; val vy = cy + 44; val vw = cw - 12; val vh = 90
        groundRect(s, tile(theme), vx, vy, vw, vh, (clock * 14f).toInt())
        val boss = art.body(theme.boss.look)
        creature(s, boss, vx + vw - 12f - boss.halfWidth, vy + vh - 8f - boss.foot, 3, true)
        val shown = min(5, theme.slots.size)
        for (i in 0 until shown) {
            val body = art.body(theme.slots[i].kind.look)
            creature(s, body, vx + 22f + i * ((vw - boss.halfWidth * 2f - 50f) / shown), vy + vh - 8f - body.foot - (i % 2) * 22f, i * 5 + 1)
        }
        s.frame(vx - 1, vy - 1, vw + 2, vh + 2, PxPal.BLACK)
        affinities(s, theme, cx + 12, cy + ch - 28)
        // Le bonus que cette boucle entraîne, son niveau, et où en est le suivant.
        val bonus = SvBonus.entries[loop]
        val blabel = t(bonus.label) + "  " + t(SvText.LEVEL, progress.bonus[loop])
        s.text(font, blabel, cx + cw - 12, cy + ch - 27, PxPal.WHITE, 2)
        s.blit(art.bonuses[loop], cx + cw - 12 - font.width(font.prepare(blabel)) - art.bonuses[loop].w - 5, cy + ch - 28)
        s.rect(cx + 6, cy + ch - 12, cw - 12, 5, PxPal.BLACK)
        s.rect(cx + 7, cy + ch - 11, ((cw - 14) * min(1f, progress.bonusPoints[loop] / SvBonus.cost(progress.bonus[loop]).toFloat())).roundToInt(), 3, PxPal.LIME)
        val ay = cy + ch + 8
        if (loop > 0) button(s, "◀", cx, ay) { progress.selected--; host.save(progress) }
        if (loop < progress.open - 1) button(s, "▶", cx + cw, ay, align = 2) { progress.selected++; host.save(progress) }
        shardCount(s, progress.shards, w / 2 + 24, ay + 6)
        // L'arme emportée : un bouton qui la montre et ouvre le sac.
        val by = ay + 34
        val wp = SvWeapon.ALL[progress.weapon]
        val label = t(wp.name) + "  " + t(SvText.LEVEL, progress.weaponLevel[progress.weapon])
        val lw = font.width(font.prepare(label)) + 44
        face(s, cx, by, lw, 31, false)
        s.blitC(art.weaponIcon[wp.index], cx + 15f, by + 15f)
        s.text(font, label, cx + 30, by + 8, PxPal.WHITE)
        val blocked = wp.element in theme.immune
        s.blit(art.elements[wp.element.ordinal], cx + 30, by + 19, if (blocked) PxPal.STEEL else 0)
        if (blocked) { s.line(cx + 29, by + 28, cx + 39, by + 18, PxPal.RED); s.line(cx + 30, by + 28, cx + 40, by + 18, PxPal.RED) }
        else if (theme.weak == wp.element) s.text(font, "★", cx + 42, by + 20, PxPal.YELLOW)
        buttons.add(Btn(cx - 4, by - 4, lw + 8, 39) { host.sfx(SvSfx.UI); go(Mode.BAG) })
        button(s, t(SvText.GO), cx + cw, by + 2, align = 2, primary = true, scale = 2) { start() }
        // Les bonus déjà gagnés, en petites icônes.
        var ix = cx; var iy = by + 46
        for (b in SvBonus.entries) {
            val n = progress.bonus[b.ordinal]; if (n == 0) continue
            if (iy + 12 > h) break
            val icon = art.bonuses[b.ordinal]
            val num = t(SvText.NUMBER, n)
            val step = icon.w + font.width(font.prepare(num)) + 12
            if (ix + step > cx + cw) { ix = cx; iy += 16 }
            s.blit(icon, ix, iy); s.text(font, num, ix + icon.w + 3, iy + 1, PxPal.PALE, 0, 1, PxPal.BLACK)
            ix += step
        }
    }

    /** Le sac : les armes, leur niveau, ce que coûte le suivant. Toucher une arme la prend en main. */
    private fun drawBag(s: PxScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(SvText.BAG), w / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        shardCount(s, progress.shards, w - 14, 18)
        val theme = SvThemes.of(progress.selected)
        val cols = if (w >= 560) 2 else 1
        val rows = SvWeapon.ALL.size / cols
        val top = 44
        val colW = min((w - 24) / cols, 336); val x0 = (w - colW * cols) / 2
        val rowH = min(84, (h - top - 4) / rows)
        for (wp in SvWeapon.ALL) {
            val i = wp.index
            val x = x0 + (i / rows) * colW + 2; val y = top + (i % rows) * rowH
            val pw = colW - 4; val ph = rowH - 4
            val level = progress.weaponLevel[i]
            panel(s, x, y, pw, ph)
            val mid = y + ph / 2
            if (level == 0) {
                // Pas encore dans le sac : la boucle qui la donne.
                s.blitC(art.weaponIcon[i], x + 20f, mid.toFloat(), PxPal.SLATE)
                s.text(font, t(SvText.LOOP, i), x + 40, mid - 3, PxPal.STEEL)
                continue
            }
            val held = progress.weapon == i
            if (held) s.frame(x + 1, y + 1, pw - 2, ph - 2, PxPal.YELLOW)
            s.blitC(art.weaponIcon[i], x + 20f, mid.toFloat())
            s.text(font, t(wp.name), x + 40, y + 8, PxPal.WHITE)
            val nameW = font.width(font.prepare(t(wp.name)))
            s.blit(art.elements[wp.element.ordinal], x + 46 + nameW, y + 7, if (wp.element in theme.immune) PxPal.STEEL else 0)
            if (wp.element in theme.immune) { s.line(x + 45 + nameW, y + 16, x + 55 + nameW, y + 6, PxPal.RED); s.line(x + 46 + nameW, y + 16, x + 56 + nameW, y + 6, PxPal.RED) }
            else if (theme.weak == wp.element) s.text(font, "★", x + 58 + nameW, y + 8, PxPal.YELLOW)
            s.text(font, t(SvText.LEVEL, level), x + 40, y + 21, PxPal.YELLOW)
            // Les trois paliers : allumés une fois atteints, le prochain écrit en clair.
            fun perk(k: Int, yy: Int) {
                val got = level >= PERKS[k]
                s.text(font, t(SvText.NUMBER, PERKS[k]), x + 40, yy, if (got) PxPal.LIME else PxPal.STEEL)
                s.text(font, t(wp.perks[k]), x + 54, yy, if (got) PxPal.PALE else PxPal.STEEL)
            }
            if (ph >= 72) for (k in 0..2) perk(k, y + 35 + k * 12)
            else if (ph >= 48) PERKS.indexOfFirst { level < it }.let { if (it >= 0) perk(it, y + 35) }
            buttons.add(Btn(x, y, pw, ph) { progress.weapon = i; host.sfx(SvSfx.UI); host.save(progress) })
            val cost = SvWeapon.cost(level)
            val can = progress.shards >= cost
            val label = t(SvText.NUMBER, cost)
            val bw = font.width(font.prepare(label)) + 28; val bx = x + pw - 8 - bw; val bY = y + 6
            face(s, bx, bY, bw, 19, can)
            s.blit(art.shard, bx + 6, bY + 6)
            s.text(font, label, bx + 16, bY + 6, if (can) PxPal.BLACK else PxPal.GREY)
            buttons.add(Btn(bx - 4, bY - 4, bw + 8, 27) {
                if (progress.shards >= cost) { progress.shards -= cost; progress.weaponLevel[i]++; host.sfx(SvSfx.BUY); host.save(progress) }
            })
        }
    }

    private fun drawHelp(s: PxScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(SvText.HELP_TITLE), w / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        val cols = if (w >= 560) 2 else 1
        val colW = min((w - 24) / cols, 336); val x0 = (w - colW * cols) / 2
        val rowH = min(64, (h - 50) / (8 / cols))
        var n = 0
        fun row(icon: PxSprite, text: SvText) {
            val x = x0 + (n / (8 / cols)) * colW + 2; val y = 46 + (n % (8 / cols)) * rowH
            panel(s, x, y, colW - 4, rowH - 4)
            s.blitC(icon, x + 20f, y + (rowH - 4) / 2f)
            s.paragraph(font, t(text), x + 40, y + 8, colW - 4 - 48, PxPal.PALE)
            n++
        }
        row(art.hero.sprites[3], SvText.HELP_MOVE)
        row(art.weaponIcon[0], SvText.HELP_AIM)
        row(art.iconDash, SvText.HELP_DASH)
        row(art.elements[progress.weapon.let { SvWeapon.ALL[it].element.ordinal }], SvText.HELP_SPECIAL)
        row(art.heart, SvText.HELP_LOOP)
        row(art.shardBig, SvText.HELP_BAG)
        row(art.elements[SvElement.FIRE.ordinal], SvText.HELP_IMMUNE)
        row(art.bonuses[SvBonus.POWER.ordinal], SvText.HELP_BONUS)
    }

    private fun audioButtons(s: PxScreen, right: Int, y: Int) {
        button(s, t(if (progress.sound) SvText.SOUND_ON else SvText.SOUND_OFF), right, y, align = 2) { progress.sound = !progress.sound; host.save(progress); host.audioChanged(progress) }
        button(s, t(if (progress.music) SvText.MUSIC_ON else SvText.MUSIC_OFF), right, y + 25, align = 2) { progress.music = !progress.music; host.save(progress); host.audioChanged(progress) }
    }

    private fun drawOptions(s: PxScreen) {
        backdrop(s)
        button(s, "◀", 12, 12) { go(Mode.HOME) }
        s.text(font, t(SvText.OPTIONS), w / 2, 14, PxPal.WHITE, 1, 2, PxPal.BLACK)
        val pw = min(w - 48, 312); val x = (w - pw) / 2
        panel(s, x, 60, pw, 136)
        audioButtons(s, x + pw - 16, 74)
        s.text(font, t(SvText.FPS), x + 16, 130, PxPal.PALE)
        dropdown(s, 2, listOf(t(SvText.FPS_60), t(SvText.FPS_120), t(SvText.FPS_MAX)), progress.fps.coerceIn(0, 2), x + pw - 16, 124) { progress.fps = it; host.save(progress) }
        s.text(font, t(SvText.MUSIC_STYLE), x + 16, 160, PxPal.PALE)
        dropdown(s, 3, listOf(t(SvText.MUSIC_CLASSIC), t(SvText.MUSIC_ORIGINAL)), if (progress.classic) 0 else 1, x + pw - 16, 154) {
            progress.classic = it == 0; host.save(progress); host.audioChanged(progress)
        }
    }

    /** Par-dessus la partie : les deux sticks sous les pouces, la ruée et le pouvoir à droite. */
    private fun drawControls(s: PxScreen) {
        val wd = world ?: return
        s.blit(art.sheet["icon_pause"], w - 16, 9)
        if (wd.status != SvWorld.Status.PLAYING) return
        if (moveId != -1) stick(s, moveOX, moveOY, moveX, moveY, PxPal.PALE)
        if (aimId != -1) stick(s, aimOX, aimOY, aimX, aimY, PxPal.of(wd.weapon.element.color))
        // La ruée : le rond se remplit pendant qu'elle se recharge.
        val dx = dashX(); val dy = dashY()
        roundButton(s, dx, dy, 1f - wd.dashWait, PxPal.AQUA)
        s.blitC(art.iconDash, dx, dy, if (wd.dashWait > 0f) PxPal.STEEL else 0)
        // Le pouvoir de l'arme : il se charge en tuant, et clignote une fois prêt.
        val sy = specialY()
        val ready = wd.charge >= 1f
        roundButton(s, dx, sy, wd.charge, if (ready && (clock * 6f).toInt() and 1 == 0) PxPal.WHITE else PxPal.of(wd.weapon.element.color))
        s.blitC(art.elements[wd.weapon.element.ordinal], dx, sy, if (ready) 0 else PxPal.STEEL)
        if (wd.warnT in 0f..3f && (clock * 5f).toInt() and 1 == 0) s.text(font, t(SvText.WARNING), w / 2, h / 4, PxPal.FLAME, 1, 3, PxPal.BLACK)
    }

    private fun stick(s: PxScreen, ox: Float, oy: Float, x: Float, y: Float, color: Int) {
        s.ring(ox, oy, STICK * 1.5f, PxPal.BLACK, true); s.ring(ox, oy, STICK * 1.5f - 1f, color, true)
        s.disc(x, y, 7f, PxPal.BLACK); s.disc(x, y, 6f, color); s.disc(x - 1f, y - 1f, 3f, PxPal.WHITE)
    }

    /** Un bouton rond : un cercle dont le fond monte avec [fill] (0 à 1). */
    private fun roundButton(s: PxScreen, cx: Float, cy: Float, fill: Float, color: Int) {
        val r = 19
        val ix = cx.roundToInt(); val iy = cy.roundToInt()
        val level = iy + r - (2 * r * fill.coerceIn(0f, 1f)).roundToInt()
        for (dy in -r..r) for (dx in -r..r) {
            val d2 = dx * dx + dy * dy
            if (d2 > r * r) continue
            val x = ix + dx; val y = iy + dy
            if (d2 > (r - 2) * (r - 2)) s.px(x, y, if (fill >= 1f) color else PxPal.BLACK)
            else if (y >= level) { if ((x + y) and 1 == 0) s.px(x, y, color) else s.px(x, y, PxPal.NAVY) }
            else s.px(x, y, if ((x + y) and 1 == 0) PxPal.BLACK else PxPal.NAVY)
        }
    }

    private fun drawPause(s: PxScreen) {
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        val pw = min(w - 80, 260); val x = (w - pw) / 2; val y = max(20, h / 2 - 90)
        panel(s, x, y, pw, 150)
        s.text(font, t(SvText.PAUSED), w / 2, y + 14, PxPal.WHITE, 1, 2)
        button(s, t(SvText.RESUME), x + 16, y + 44, primary = true) { go(Mode.PLAY) }
        button(s, t(SvText.QUIT), x + 16, y + 94) { world?.let { finishEarly(it) } }
        audioButtons(s, x + pw - 16, y + 69)
    }

    /** Quitter en cours de route : les éclats ramassés sont gardés, sans bonus ni record. */
    private fun finishEarly(wd: SvWorld) {
        progress.shards += wd.shardsGot
        host.save(progress)
        toHome()
    }

    private fun drawResult(s: PxScreen) {
        val wd = world ?: return
        s.shade(0, 0, w, h, PxPal.BLACK, 2)
        val pw = min(w - 24, 336); val x = (w - pw) / 2
        val ph = min(h - 16, 330); val y0 = (h - ph) / 2
        panel(s, x, y0, pw, ph)
        s.text(font, t(if (endCleared) SvText.LOOP_DONE else SvText.DEFEATED), w / 2, y0 + 12, if (endCleared) PxPal.YELLOW else PxPal.FLAME, 1, 2, PxPal.BLACK)
        var y = y0 + 40
        fun line(label: String, value: String, color: Int = PxPal.WHITE) {
            s.text(font, label, x + 18, y, PxPal.GREY); s.text(font, value, x + pw - 18, y, color, 2); y += 14
        }
        line(if (endRank == 0) t(SvText.LOOP, endLoop + 1) else t(SvText.LOOP_RANK, endLoop + 1, endRank), time(min(wd.time, SvThemes.LENGTH)))
        line(t(SvText.KILLS), t(SvText.NUMBER, wd.kills))
        line(t(SvText.SHARDS), t(SvText.NUMBER, endShards), PxPal.AQUA)
        if (endNeutrinos > 0) line(t(SvText.NEUTRINOS), t(SvText.NUMBER, endNeutrinos), PxPal.LIME)
        if (endFirst) { s.text(font, t(SvText.NEW_RANK, endRank + 1), w / 2, y + 2, PxPal.YELLOW, 1); y += 14 }
        if (endNewLoop) { s.text(font, t(SvText.NEW_LOOP), w / 2, y + 2, PxPal.YELLOW, 1); y += 14 }
        if (endWeapon >= 0) {
            val label = t(SvText.NEW_WEAPON) + "  " + t(SvWeapon.ALL[endWeapon].name)
            s.text(font, label, w / 2 + 10, y + 4, PxPal.CYAN, 1)
            s.blitC(art.weaponIcon[endWeapon], w / 2f - font.width(font.prepare(label)) / 2f - 4f, y + 7f)
            y += 20
        }
        // Le bonus de la boucle : ce que la partie lui a rapporté.
        val bonus = SvBonus.entries[endLoop]
        val b0 = y + 10
        s.rect(x + 12, b0 - 4, pw - 24, 1, PxPal.SLATE)
        s.blitC(SvArt.double(art.bonuses[endLoop]), x + 30f, b0 + 16f)
        s.text(font, t(bonus.label), x + 52, b0 + 4, PxPal.WHITE)
        val now = progress.bonus[endLoop]
        s.text(font, if (now > endFrom) t(SvText.LEVEL, endFrom) + " ▶ " + t(SvText.LEVEL, now) else t(SvText.LEVEL, now), x + 52, b0 + 18,
            if (now > endFrom && (clock * 4f).toInt() and 1 == 0) PxPal.WHITE else PxPal.YELLOW)
        s.text(font, t(SvText.RANK, endPoints), x + pw - 18, b0 + 4, PxPal.LIME, 2)
        // Où en est le niveau suivant : « 8 / 12 », et sur la jauge, en clair, la part gagnée à l'instant.
        val have = progress.bonusPoints[endLoop]; val need = SvBonus.cost(now)
        s.text(font, t(SvText.COUNT, have, need), x + pw - 18, b0 + 18, PxPal.GREY, 2)
        val before = if (now > endFrom) 0 else (have - endPoints).coerceAtLeast(0)
        fun span(points: Int) = ((pw - 34) * min(1f, points / need.toFloat())).roundToInt()
        s.rect(x + 16, b0 + 34, pw - 32, 6, PxPal.BLACK)
        s.rect(x + 17, b0 + 35, span(have), 4, if ((clock * 4f).toInt() and 1 == 0) PxPal.WHITE else PxPal.LIME)
        s.rect(x + 17, b0 + 35, span(before), 4, PxPal.GREEN)
        val by = y0 + ph - 30
        button(s, t(SvText.MENU), x + 16, by) { toHome() }
        button(s, t(if (endCleared) SvText.CONTINUE else SvText.RETRY), x + pw - 16, by, align = 2, primary = true) { if (endCleared) toHome() else { progress.selected = endLoop; start() } }
    }

    companion object {
        const val STEP = 1f / 120f
        /** Course du stick, en pixels du jeu, pour aller à pleine vitesse. */
        const val STICK = 22f
        const val TRACK_HOME = 0; const val TRACK_BOSS = 4; const val TRACK_CLEAR = 5; const val TRACK_FAIL = 6
        private val PERKS = intArrayOf(SvWeapon.PERK_1, SvWeapon.PERK_2, SvWeapon.PERK_3)
        private val GEAR = arrayOf("....#.#....", ".#.#####.#.", "..#######..", ".###...###.", "####...####", ".###...###.", "####...####", ".###...###.", "..#######..", ".#.#####.#.", "....#.#....")
    }
}
