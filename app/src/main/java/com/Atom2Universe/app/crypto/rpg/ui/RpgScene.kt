package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgAlly
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgEvents
import com.Atom2Universe.app.crypto.rpg.engine.RpgFeat
import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgPet
import com.Atom2Universe.app.crypto.rpg.engine.RpgPower
import com.Atom2Universe.app.crypto.rpg.engine.RpgReport
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.roundToInt
import kotlin.math.sin

/** Les nombres courts de l'idle RPG : 950, 1,2k, 34M… puis aa, ab… Les suffixes et la virgule viennent des textes de l'appli. */
class RpgFormat(private val suffixes: Array<String>, private val decimal: Char) {
    fun short(value: Double): String {
        if (value < 1000.0) return value.toLong().coerceAtLeast(0L).toString()
        var v = value; var k = -1
        while (v >= 1000.0) { v /= 1000.0; k++ }
        // Après les suffixes nommés, des lettres : aa, ab, ac… (de quoi dépasser tout ce que le jeu peut compter).
        val suffix = if (k < suffixes.size) suffixes[k] else {
            val n = (k - suffixes.size).coerceAtMost(26 * 26 - 1)
            "" + ('a' + n / 26) + ('a' + n % 26)
        }
        if (v >= 100.0) return v.toInt().toString() + suffix
        val tenths = (v * 10.0).toInt()
        return if (tenths % 10 == 0 || v >= 10.0) (tenths / 10).toString() + suffix
        else (tenths / 10).toString() + decimal + (tenths % 10) + suffix
    }

    fun short(value: Int): String = short(value.toDouble())
}

/**
 * La bande de combat : avance le jeu d'une image et le peint dans un [PxScreen]. Rien d'Android ici,
 * le banc d'essai en tire aussi ses images. Tout se passe sur une seule file.
 */
class RpgScene(private val art: RpgArt, private val font: PxFont, val engine: RpgEngine, private val format: RpgFormat) {
    var screen = PxScreen(240, 84)
        private set
    private var w = 240
    private var h = 84
    private var ground = 72
    private var heroX = 60
    private var look = art.hero(engine.state)
    private var time = 0f
    private var scroll = 0f

    private class Fx { var life = 0f; var span = 1f; var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
        var text = ""; var color = 0; var scale = 1; var sprite: PxSprite? = null; var gravity = 0f }
    private val fx = Array(28) { Fx() }
    private var flashColor = 0
    private var flashLife = 0f
    private var floorBanner = 0f
    private var levelGlow = 0f
    private var tapSpark = 0f
    private var bolt = 0f
    private var hasBetter = false
    private var newWorld = false
    private var teamNews = false
    private var featNews = false
    private var newsClock = 0f

    /** Le résumé du retour, montré jusqu'au premier toucher ; [reportClock] est la durée déjà mise en mots. */
    var report: RpgReport? = null
    var reportClock = ""

    private val scenery = RpgBackdrop(art)

    init { refreshBag() }

    fun resize(width: Int, height: Int) {
        if (width != w) screen = PxScreen(width, height) else screen.resize(height)
        w = width; h = height
        ground = h - 12
        layout()
    }

    /** Où se tient chaque compagnon et chaque familier (le milieu de ses pieds), dans l'ordre de leurs listes. */
    private val allyX = IntArray(RpgAlly.ALL.size)
    private val petX = IntArray(RpgPet.ALL.size)

    /**
     * Le héros se bat un peu avant le milieu de la bande, et son équipe se répartit derrière lui sur toute la
     * place libre : ceux qui frappent au contact près de lui, les tireurs et la prêtresse plus loin. Les familiers
     * qui trottent se glissent entre deux compagnons, ceux qui volent planent au-dessus des premiers rangs.
     */
    private fun layout() {
        val st = engine.state
        heroX = (w * 0.46f).roundToInt().coerceIn(40, maxOf(40, w - 80))
        val front = heroX - 24
        val room = (front - 12).coerceAtLeast(16)
        var allies = 0; var walkers = 0
        for (a in st.allies) if (a > 0) allies++
        for (p in st.pets.indices) if (st.pets[p] > 0 && RpgArt.PET_LIFT[p] == 0) walkers++
        val gap = if (allies == 0) 0 else minOf(MAX_GAP, room / allies)
        var i = 0
        for (a in LINE) if (st.allies[a] > 0) { allyX[a] = front - i * gap; i++ }
        val petGap = if (walkers == 0) 0 else minOf(MAX_GAP, room / walkers)
        var walking = 0; var flying = 0
        for (p in st.pets.indices) {
            if (st.pets[p] <= 0) continue
            if (RpgArt.PET_LIFT[p] > 0) { petX[p] = front - 6 - flying * 26; flying++ }
            else { petX[p] = front - maxOf(petGap, 14) / 2 - walking * petGap; walking++ }
        }
    }

    /** À rappeler quand le sac ou l'équipement a changé hors de la bande (fiches). */
    fun refreshBag() {
        val st = engine.state
        hasBetter = st.bag.any { engine.isBetter(it) }
        // Un monde ouvert où il n'a encore rien fait : la carte le signale.
        newWorld = st.maxFloors.indices.any { it != st.world && st.unlocked(it) && st.maxFloors[it] == 1 }
        teamNews = RpgAlly.ALL.any { engine.canRecruit(it) }
        featNews = RpgFeat.ALL.any { engine.canClaim(it) }
        if (!look.matches(engine.state)) look = art.hero(engine.state)
    }

    /** Un toucher, en pixels du jeu. Rend [BAG], [MAP], [TEAM] ou [FEATS] s'il vise un bouton : c'est alors à l'écran d'ouvrir la fiche. */
    fun tap(x: Float, y: Float): Int {
        if (report != null) { report = null; return 0 }
        // Les quatre boutons du coin : la zone de toucher déborde un peu de leur image, pour le doigt.
        if (y <= 26 && x >= w - 21) return BAG
        if (y <= 26 && x >= w - 36) return MAP
        if (y <= 26 && x >= w - 54) return TEAM
        if (y <= 26 && x >= w - 73) return FEATS
        engine.tap()
        tapSpark = .12f
        return 0
    }

    fun frame(dt: Float) {
        time += dt
        engine.step(dt)
        layout()
        newsClock -= dt
        if (newsClock <= 0f) {
            newsClock = 1.5f
            teamNews = RpgAlly.ALL.any { engine.canRecruit(it) }
            featNews = RpgFeat.ALL.any { engine.canClaim(it) }
        }
        if (engine.phase == RpgEngine.Phase.WALK) scroll += dt * SPEED
        consume()
        for (f in fx) if (f.life > 0f) { f.life -= dt; f.x += f.vx * dt; f.y += f.vy * dt; f.vy += f.gravity * dt }
        if (flashLife > 0f) flashLife -= dt
        if (floorBanner > 0f) floorBanner -= dt
        if (levelGlow > 0f) levelGlow -= dt
        if (tapSpark > 0f) tapSpark -= dt
        if (bolt > 0f) bolt -= dt
        draw()
    }

    // ── Ce qui vient de se passer ─────────────────────────────────────────────────────────────

    private fun spawn(): Fx { var best = fx[0]; for (f in fx) { if (f.life <= 0f) return f; if (f.life < best.life) best = f }; return best }

    private fun text(s: String, x: Float, y: Float, color: Int, scale: Int = 1, span: Float = .7f) {
        val f = spawn()
        f.life = span; f.span = span; f.x = x; f.y = y; f.vx = 0f; f.vy = -22f; f.gravity = 0f
        f.text = s; f.color = color; f.scale = scale; f.sprite = null
    }

    private fun fly(sprite: PxSprite, x: Float, y: Float, toX: Float, toY: Float, span: Float = .7f, gravity: Float = 260f) {
        val f = spawn()
        f.life = span; f.span = span; f.x = x; f.y = y; f.gravity = gravity
        f.vx = (toX - x) / span; f.vy = (toY - y) / span - f.gravity * span / 2f
        f.text = ""; f.sprite = sprite
    }

    private fun consume() {
        val e = engine.events
        val foeTop = ground - foeSprite().h.toFloat()
        val foeMid = fightX() + foeSprite().w / 2f
        for (i in 0 until e.count) when (e.kind[i]) {
            RpgEvents.HERO_HIT -> {
                val jitter = ((i * 7 + (time * 60).toInt()) % 9 - 4).toFloat()
                when (e.flag[i]) {
                    RpgEvents.CRIT -> text(format.short(e.value[i]) + "!", foeMid + jitter, foeTop - 22f, PxPal.YELLOW, 2, .8f)
                    RpgEvents.TAP -> text(format.short(e.value[i]), foeMid + jitter - 8f, foeTop - 12f, PxPal.CYAN)
                    else -> text(format.short(e.value[i]), foeMid + jitter, foeTop - 16f, PxPal.WHITE)
                }
            }
            RpgEvents.FOE_HIT -> text(format.short(e.value[i]), heroX.toFloat(), ground - 52f, PxPal.FLAME)
            RpgEvents.KILL -> text("+" + format.short(e.value[i]), foeMid, foeTop + 2f, PxPal.YELLOW, 1, 1f)
            RpgEvents.LOOT -> {
                val item = engine.state.bag.lastOrNull()
                if (item != null) fly(art.icon(item), foeMid, foeTop, w - 12f, 8f, .9f)
                if (e.flag[i] >= 2) { flashColor = RpgArt.rarityColor(e.flag[i]); flashLife = 1.2f }
                if (e.value[i] > 0.0) hasBetter = true
            }
            RpgEvents.SCRAP -> fly(art.ore(engine.state.world), foeMid, foeTop, w - 80f, 16f, .6f)
            RpgEvents.LEVEL_UP -> { levelGlow = 1f; refreshBag() }
            RpgEvents.FLOOR_UP -> {
                floorBanner = 1.6f
                // Un étage jamais atteint : son neutrino s'envole vers le clicker.
                if (e.flag[i] == 1) fly(art.sprite("neutrino", 2), w / 2f, h / 2f + 6f, w / 2f, -10f, 1.1f, 0f)
            }
            RpgEvents.WORLD_OPEN -> { newWorld = true; flashColor = PxPal.YELLOW; flashLife = 2f }
            RpgEvents.ALLY_HIT -> {
                val ally = e.flag[i]
                val slot = ally % 3
                val x = allyX[ally] + 10f
                // La flèche ou le sort part du compagnon ; le voleur, lui, frappe au contact.
                if (ally == RpgAlly.ARCHER.ordinal) fly(art.sprite("arrow"), x, ground - 18f, foeMid, foeTop + 8f, .12f, 0f)
                else if (ally == RpgAlly.MAGE.ordinal) fly(art.sprite("fireball", 2), x, ground - 30f, foeMid, foeTop + 8f, .2f, 0f)
                text(format.short(e.value[i]), foeMid + 6f + slot * 5, foeTop - 6f - slot * 6, if (ally == RpgAlly.MAGE.ordinal) PxPal.PINK else PxPal.LIME)
            }
            RpgEvents.ALLY_HEAL -> {
                text("+" + format.short(e.value[i]), heroX.toFloat(), ground - 54f, PxPal.LIME)
                for (k in 0 until 3) fly(art.sprite("plus"), heroX - 7f + k * 7, ground - 22f - k % 2 * 6, heroX - 7f + k * 7, ground - 44f, .6f, 0f)
            }
            RpgEvents.PET_FOUND -> { flashColor = PxPal.LIME; flashLife = 2f; teamNews = true }
            RpgEvents.STORM -> { bolt = .22f; text(format.short(e.value[i]), foeMid - 6f, foeTop - 24f, PxPal.YELLOW, 1, .8f) }
            RpgEvents.THORNS -> text(format.short(e.value[i]), foeMid - 10f, foeTop - 4f, PxPal.ORANGE)
            RpgEvents.REVIVED -> { levelGlow = 1f; flashColor = PxPal.YELLOW; flashLife = .8f }
        }
        e.clear()
    }

    // ── Dessin ────────────────────────────────────────────────────────────────────────────────

    private fun foeNow(): RpgFoe =
        if (engine.phase == RpgEngine.Phase.WALK) RpgRules.foeAt(engine.state.floor, engine.state.wave) else engine.foe

    private fun foeSprite(): PxSprite =
        art.foe(engine.state.world, foeNow(), engine.state.floor)[if ((time * 2.6f).toInt() and 1 == 0) 0 else 1]
    private fun fightX(): Int = heroX + 20

    private fun draw() {
        val s = screen
        scenery.draw(s, engine.state.world, w, h, ground, scroll, time)
        val phase = engine.phase
        // Le monstre.
        val foe = foeNow()
        val sprite = foeSprite()
        var fxPos = fightX().toFloat()
        var visible = true
        var flash = 0
        when (phase) {
            RpgEngine.Phase.WALK -> {
                val k = (engine.phaseTime / engine.walkTime()).coerceIn(0f, 1f)
                fxPos += (1f - k) * (1f - k) * (w - fightX() + 12)
            }
            RpgEngine.Phase.FIGHT, RpgEngine.Phase.DOWN -> {
                if (engine.sinceFoeStrike < .12f) fxPos -= 4f
                if (engine.sinceHeroStrike < .07f) { flash = PxPal.WHITE; fxPos += 2f }
            }
            RpgEngine.Phase.WIN -> {
                val k = engine.phaseTime / RpgEngine.WIN_TIME
                if (k < .3f) flash = PxPal.WHITE else visible = false
                s.explosion(fxPos + sprite.w / 2f, ground - sprite.h / 2f, sprite.w * .55f, k)
            }
        }
        val world = RpgArt.WORLDS[engine.state.world]
        val frames = art.foe(engine.state.world, foe, engine.state.floor)
        val height = world.lift[foe.ordinal]
        // Un monstre qui vole ondule ; un monstre dessiné une seule fois sautille.
        val lift = if (height > 0) height + (sin(time * 5f) * 2f).roundToInt()
            else if (frames[0] === frames[1] && (time * 2.6f).toInt() and 1 == 1) 1 else 0
        val foeY = ground + 1 - sprite.h - lift
        if (visible) {
            if (height == 0) s.shade(fxPos.roundToInt() + 2, ground + 1, sprite.w - 4, 2, PxPal.MAROON, 2)
            s.blit(sprite, fxPos.roundToInt(), foeY, flash)
            if (phase == RpgEngine.Phase.FIGHT || phase == RpgEngine.Phase.DOWN)
                bar(s, fxPos.roundToInt() + 1, foeY - 5, sprite.w - 2, (engine.foeHp / engine.foeMaxHp).toFloat(), PxPal.RED)
        }
        if (bolt > 0f && visible) {
            // La foudre du pouvoir Tempête : un éclair du ciel jusqu'au monstre.
            val zap = art.sprite("bolt", 2)
            var y = foeY - zap.h + 4
            while (y > -zap.h) { s.blit(zap, (fxPos + sprite.w / 2f - zap.w / 2f).roundToInt() + if ((y / zap.h) and 1 == 0) 0 else 3, y); y -= zap.h - 2 }
        }
        team(s, phase)
        hero(s, phase)
        // Effets : nombres qui sautent, butin qui vole vers le sac.
        for (f in fx) if (f.life > 0f) {
            val sp = f.sprite
            if (sp != null) s.blitC(sp, f.x, f.y)
            else if (f.life > f.span * .25f || (f.life * 30).toInt() and 1 == 0)
                s.text(font, f.text, f.x.roundToInt(), f.y.roundToInt(), f.color, 1, f.scale, PxPal.BLACK)
        }
        hud(s)
        if (flashLife > 0f && (flashLife * 8).toInt() and 1 == 0) { s.frame(0, 0, w, h, flashColor); s.frame(1, 1, w - 2, h - 2, flashColor) }
        if (floorBanner > 0f) {
            val label = engine.state.floor.toString()
            val bw = font.width(label) * 2 + 22
            val x = w / 2 - bw / 2; val y = h / 2 - 12
            s.rect(x - 2, y - 2, bw + 4, 20, PxPal.BLACK); s.rect(x - 1, y - 1, bw + 2, 18, PxPal.NAVY)
            s.blit(art.sprite("stairs", 2), x + 1, y + 1)
            s.text(font, label, x + 18, y + 1, PxPal.YELLOW, 0, 2, PxPal.BLACK)
        }
        report?.let { summary(s, it) }
    }

    /** Toute l'équipe derrière le héros : les compagnons recrutés, puis les familiers trouvés. */
    private fun team(s: PxScreen, phase: RpgEngine.Phase) {
        val st = engine.state
        val walking = phase == RpgEngine.Phase.WALK
        val step = (time * 8f).toInt() and 3
        // Du fond vers le héros : le plus proche se dessine en dernier, par-dessus.
        for (k in LINE.indices.reversed()) {
            val a = LINE[k]
            if (st.allies[a] <= 0) continue
            val frames = art.ally(a)
            val acting = phase == RpgEngine.Phase.FIGHT && engine.sinceAlly[a] < .22f
            val sp = if (acting) frames[2] else if (walking && (step + k) and 3 >= 2) frames[1] else frames[0]
            var x = allyX[a]
            if (acting && RpgAlly.ALL[a].melee) x += 5
            // Un compagnon en robe n'a qu'une image de marche : il se dandine.
            val bob = if (walking && frames[0] === frames[1] && (step + k) and 1 == 1) 1 else 0
            s.shade(x - 7, ground + 1, 14, 2, PxPal.MAROON, 2)
            s.blit(sp, x - frames[0].w / 2, ground + 1 - sp.h - bob)
        }
        for (p in st.pets.indices) {
            if (st.pets[p] <= 0) continue
            val frames = art.pet(p)
            val lift = RpgArt.PET_LIFT[p]
            val sp = frames[if ((time * 4f).toInt() + p and 1 == 0) 0 else 1]
            val x = petX[p]
            val up = if (lift > 0) lift + (sin(time * 4f + p) * 2f).roundToInt() else if (walking && (step + p) and 1 == 1) 1 else 0
            if (lift == 0) s.shade(x - 6, ground + 1, 12, 2, PxPal.MAROON, 2)
            s.blit(sp, x - sp.w / 2, ground + 1 - sp.h - up)
        }
    }

    private fun hero(s: PxScreen, phase: RpgEngine.Phase) {
        val strike = engine.sinceHeroStrike
        var x = heroX
        var flash = 0
        if (phase == RpgEngine.Phase.FIGHT) {
            if (strike < .15f) x += 3
            if (engine.sinceFoeStrike < .1f) { flash = PxPal.WHITE; x -= 2 }
        }
        if (levelGlow > .7f && (levelGlow * 20).toInt() and 1 == 0) flash = PxPal.YELLOW
        if (phase == RpgEngine.Phase.DOWN) {
            // À terre : il clignote avant de se relever.
            if (engine.phaseTime < RpgEngine.DOWN_TIME - .5f || (engine.phaseTime * 12).toInt() and 1 == 0)
                HeroPainter.draw(s, look, x, ground, 2, 0, 5, 0, 0, 0, down = true)
        } else {
            val walking = phase == RpgEngine.Phase.WALK
            val step = (time * 8f).toInt() and 3
            val legs = if (walking) WALK[step] else 0
            val bob = if (walking && step and 1 == 1) 1 else 0
            var weapon = 1; var hx = 0; var hy = 0
            if (phase == RpgEngine.Phase.FIGHT) when {
                strike < .05f -> { weapon = 3; hx = 3 }
                strike < .11f -> { weapon = 5; hx = 5; hy = 3 }
                strike < .2f -> { weapon = 6; hx = 4; hy = 5 }
                strike < .28f -> { weapon = 3; hx = 2; hy = 1 }
            }
            s.shade(x - 8, ground + 1, 16, 2, PxPal.MAROON, 2)
            HeroPainter.draw(s, look, x, ground, legs, bob, weapon, hx, hy, flash)
            if (phase == RpgEngine.Phase.FIGHT && strike < .1f) {
                // Le coup : un croissant blanc devant le héros.
                val cx = x + 23; val cy = ground - 16
                s.line(cx - 2, cy - 9, cx + 3, cy - 3, PxPal.WHITE); s.line(cx + 3, cy - 3, cx + 3, cy + 4, PxPal.WHITE)
                s.line(cx + 3, cy + 4, cx - 2, cy + 9, PxPal.CREAM)
            }
        }
        if (phase != RpgEngine.Phase.DOWN) bar(s, x - 11, ground - 42, 22, (engine.heroHp / engine.stats.hp).toFloat(), PxPal.GREEN)
        // Le bouclier du pouvoir Barrière : une bulle autour du héros, et sa jauge sur la barre de vie.
        if (phase == RpgEngine.Phase.FIGHT && engine.barrier > 0.0) {
            s.ring(x.toFloat(), ground - 18f, 21f, PxPal.CYAN, dotted = (time * 6f).toInt() and 1 == 0)
            val full = engine.stats.hp * engine.stats.power(RpgPower.BARRIER)
            if (full > 0.0) s.rect(x - 11, ground - 44, (22 * (engine.barrier / full)).toInt().coerceIn(1, 22), 1, PxPal.CYAN)
        }
        if (levelGlow > 0f) {
            val y = ground - 52 - ((1f - levelGlow) * 10f).roundToInt()
            s.blit(art.sprite("level"), x - 12, y)
            s.text(font, engine.state.level.toString(), x - 5, y - 1, PxPal.YELLOW, 0, 1, PxPal.BLACK)
        }
        if (tapSpark > 0f) {
            val cx = fightX() + 6; val cy = ground - 12
            s.line(cx - 4, cy, cx + 4, cy, PxPal.CYAN); s.line(cx, cy - 4, cx, cy + 4, PxPal.CYAN)
        }
    }

    private fun bar(s: PxScreen, x: Int, y: Int, width: Int, ratio: Float, color: Int) {
        s.rect(x - 1, y - 1, width + 2, 4, PxPal.BLACK)
        s.rect(x, y, width, 2, PxPal.SLATE)
        s.rect(x, y, (width * ratio.coerceIn(0f, 1f)).roundToInt(), 2, color)
    }

    private fun hud(s: PxScreen) {
        val st = engine.state
        // À gauche : l'étage, puis les vagues jusqu'au boss.
        s.blit(art.sprite("stairs"), 3, 3)
        s.text(font, st.floor.toString(), 14, 3, PxPal.WHITE, 0, 1, PxPal.BLACK)
        for (i in 1 until RpgRules.WAVES) {
            val x = 3 + (i - 1) * 4
            s.rect(x, 14, 3, 3, PxPal.BLACK)
            s.rect(x, 14, 2, 2, if (i < st.wave) PxPal.YELLOW else if (i == st.wave) PxPal.WHITE else PxPal.STEEL)
        }
        val skullX = 3 + (RpgRules.WAVES - 1) * 4 + 1
        val boss = st.wave >= RpgRules.WAVES
        if (st.pushing || (time * 2f).toInt() and 1 == 0) s.blit(art.sprite("skull"), skullX, 11, if (boss && (time * 6f).toInt() and 1 == 0) PxPal.RED else 0)
        // Niveau du héros et son expérience, sous les vagues.
        s.blit(art.sprite("level"), 3, 21)
        s.text(font, st.level.toString(), 11, 20, PxPal.CREAM, 0, 1, PxPal.BLACK)
        val lw = font.width(st.level.toString())
        s.rect(13 + lw, 22, 26, 3, PxPal.BLACK)
        s.rect(13 + lw, 22, (26 * (st.xp / RpgRules.xpToNext(st.level))).toInt().coerceIn(0, 26), 2, PxPal.CYAN)
        // À droite : le sac et la carte des mondes, puis l'or, le minerai du monde et la poussière.
        val bag = art.sprite("bag", 2)
        s.blit(bag, w - 3 - bag.w, 2)
        if (hasBetter && (time * 3f).toInt() and 1 == 0) s.blit(art.sprite("up"), w - 9, 12)
        val map = art.sprite("map", 1)
        val mapX = w - 8 - bag.w - map.w
        s.blit(map, mapX, 5, if (newWorld && (time * 3f).toInt() and 1 == 0) PxPal.YELLOW else 0)
        val mug = art.sprite("mug", 2)
        val mugX = mapX - 4 - mug.w
        s.blit(mug, mugX, 2, if (teamNews && (time * 3f).toInt() and 1 == 0) PxPal.YELLOW else 0)
        // La coupe des succès : elle clignote quand un palier est à prendre.
        val cup = art.sprite("trophy", 2)
        val cupX = mugX - 4 - cup.w
        s.blit(cup, cupX, 2, if (featNews && (time * 3f).toInt() and 1 == 0) PxPal.WHITE else 0)
        val right = cupX - 4
        resource(s, art.sprite("coin"), format.short(st.gold), right, 3)
        val used = resource(s, art.sprite("dust"), format.short(st.dust), right, 13)
        resource(s, art.ore(st.world), format.short(st.ore), right - used - 4, 13)
    }

    /** Écrit une ressource calée à droite sur [right] ; rend la largeur occupée. */
    private fun resource(s: PxScreen, sp: PxSprite, value: String, right: Int, y: Int): Int {
        val tw = font.width(font.prepare(value))
        s.text(font, value, right, y, PxPal.WHITE, 2, 1, PxPal.BLACK)
        s.blit(sp, right - tw - sp.w - 2, y - 1)
        return tw + sp.w + 2
    }

    private fun summary(s: PxScreen, r: RpgReport) {
        val pw = 150.coerceAtMost(w - 8); val ph = 44.coerceAtMost(h - 4)
        val x = (w - pw) / 2; val y = (h - ph) / 2
        s.rect(x - 1, y - 1, pw + 2, ph + 2, PxPal.BLACK)
        s.rect(x, y, pw, ph, PxPal.NAVY)
        s.frame(x, y, pw, ph, PxPal.STEEL)
        var cx = x + 8; var cy = y + 6
        fun cell(icon: String, text: String, color: Int = PxPal.WHITE) {
            val sp = art.sprite(icon)
            s.blit(sp, cx, cy)
            s.text(font, text, cx + sp.w + 3, cy, color, 0, 1, PxPal.BLACK)
            cx += pw / 2 - 4
            if (cx > x + pw - 30) { cx = x + 8; cy += 12 }
        }
        cell("clock", reportClock, PxPal.CREAM)
        cell("skull", format.short(r.kills.toDouble()))
        cell("coin", "+" + format.short(r.gold), PxPal.YELLOW)
        cell("bag", "+" + r.items, if (r.bestRarity >= 0) RpgArt.rarityColor(r.bestRarity) else PxPal.WHITE)
        if (r.floors > 0) cell("stairs", "+" + r.floors)
        if (r.levels > 0) cell("level", "+" + r.levels, PxPal.CYAN)
    }

    companion object {
        /** Ce que rend [tap] quand le toucher vise un bouton de la bande. */
        const val BAG = 1
        const val MAP = 2
        const val TEAM = 3
        const val FEATS = 4
        /** Écart le plus large entre deux membres de l'équipe, en pixels du jeu ; ils se serrent si la bande est étroite. */
        private const val MAX_GAP = 30
        /** Les compagnons du plus proche du héros au plus éloigné : ceux qui frappent au contact, puis les autres. */
        private val LINE = intArrayOf(RpgAlly.SQUIRE.ordinal, RpgAlly.BERSERKER.ordinal, RpgAlly.THIEF.ordinal,
            RpgAlly.ARCHER.ordinal, RpgAlly.MAGE.ordinal, RpgAlly.PRIEST.ordinal)
        private const val SPEED = 80f
        private val WALK = intArrayOf(1, 2, 3, 2)
    }
}

/**
 * Le décor d'un monde : ciel, reliefs, arbres, chemin, météo. La bande le fait défiler ; la carte des mondes
 * en tire une image fixe pour chacune de ses tuiles.
 */
class RpgBackdrop(private val art: RpgArt) {
    private val far = IntArray(256) { (9 + 6 * sin(it * 6.2831855f / 256f * 2f) + 4 * sin(it * 6.2831855f / 256f * 5f + 1f)).roundToInt() }
    private val near = IntArray(256) { (5 + 3 * sin(it * 6.2831855f / 256f * 3f + 2f) + 2 * sin(it * 6.2831855f / 256f * 7f)).roundToInt() }
    private val trees = intArrayOf(20, 0, 95, 1, 150, 2, 215, 1, 262, 3, 330, 0, 410, 1, 470, 2)
    private val props = intArrayOf(8, 0, 40, 4, 66, 1, 90, 5, 121, 3, 150, 4, 170, 2, 205, 0, 236, 5, 260, 4, 298, 1, 331, 3, 360, 5, 392, 2, 430, 4, 470, 0, 500, 5)

    /** Peint le monde [world] sur [w] × [h] pixels, le sol à [ground] ; [scroll] le fait défiler, [time] anime la météo. */
    fun draw(s: PxScreen, world: Int, w: Int, h: Int, ground: Int, scroll: Float, time: Float) {
        val look = RpgArt.WORLDS[world]
        val horizon = ground
        val low = PxPal.of(look.skyLow)
        s.rect(0, 0, w, horizon, PxPal.of(look.skyTop))
        val band = (horizon * .44f).toInt()
        s.shade(0, band, w, 3, low, 2)
        s.rect(0, band + 3, w, horizon - band - 3, low)
        if (look.sun) s.disc(w * .62f, band - 4f, 7f, PxPal.CREAM)
        if (look.clouds) {
            val cloud = art.sprite("cloud", 2)
            for (i in 0 until 3) {
                val span = w + 80
                val x = ((i * 137 + 30 - (scroll * .08f + time * 2f)).toInt() % span + span) % span - 40
                s.blit(cloud, x, 6 + i * 9 % 16)
            }
        }
        val a = (scroll * .15f).toInt(); val b = (scroll * .35f).toInt()
        val farColor = PxPal.of(look.far); val nearColor = PxPal.of(look.near)
        if (look.landmark != RpgArt.NONE) landmark(s, look.landmark, horizon, w, scroll, time)
        for (x in 0 until w) {
            val hf = far[(x + a) and 255] + 8
            s.rect(x, horizon - hf, 1, hf, farColor)
            // La glace a des sommets blancs.
            if (look.weather == RpgArt.SNOW && hf > 16) s.rect(x, horizon - hf, 1, hf - 16, PxPal.WHITE)
            val hn = near[(x + b) and 255] + 2
            s.rect(x, horizon - hn, 1, hn, nearColor)
            // La grotte a un plafond : les mêmes reliefs, pendus.
            if (look.ceiling) { s.rect(x, 0, 1, far[(x + a + 90) and 255] / 2 + 3, farColor); s.rect(x, 0, 1, near[(x + b + 40) and 255] / 2, nearColor) }
        }
        val period = 512
        val t = (scroll * .55f).toInt()
        var i = 0
        while (i < trees.size) {
            val sp = art.sprite(look.trees[trees[i + 1] % look.trees.size], 2)
            var x = ((trees[i] - t) % period + period) % period - 40
            while (x < w) { s.blit(sp, x, horizon + 1 - sp.h); x += period }
            i += 2
        }
        // Le chemin.
        val dark = PxPal.of(look.pathDark)
        s.rect(0, ground, w, 1, PxPal.of(look.edge))
        s.rect(0, ground + 1, w, h - ground - 1, PxPal.of(look.path))
        s.rect(0, h - 3, w, 3, dark)
        val g = scroll.toInt()
        i = 0
        while (i < props.size) {
            val name = look.props[props[i + 1] % look.props.size]
            val sp = art.sprite(name, if (name in BIG_PROPS) 2 else 1)
            var x = ((props[i] - g) % period + period) % period - 30
            while (x < w) { s.blit(sp, x, ground + 1 - sp.h); x += period }
            i += 2
        }
        for (k in 0 until 14) {
            val x = ((k * 53 + 11 - g) % w + w) % w
            s.px(x, ground + 4 + k * 5 % 6, dark); s.px(x + 1, ground + 4 + k * 5 % 6, dark)
        }
        when (look.weather) {
            RpgArt.SNOW -> for (k in 0 until 26) {
                val x = ((k * 37 + time * (6f + k % 3 * 5f) + scroll * .2f).toInt() % w + w) % w
                val y = (k * 53 + (time * (12f + k % 5 * 4f)).toInt()) % horizon
                s.px(w - 1 - x, y, PxPal.WHITE)
            }
            RpgArt.EMBERS -> for (k in 0 until 18) {
                val x = ((k * 41 - scroll * .3f + sin(time * 2f + k) * 3f).toInt() % w + w) % w
                val y = horizon - 1 - (k * 29 + (time * (9f + k % 4 * 5f)).toInt()) % horizon
                s.px(x, y, if (k % 3 == 0) PxPal.YELLOW else PxPal.ORANGE)
            }
        }
    }

    /** Un grand repère au loin, qui glisse à peine : la pyramide du Désert, le volcan. */
    private fun landmark(s: PxScreen, kind: Int, horizon: Int, w: Int, scroll: Float, time: Float) {
        val span = w + 160
        val cx = (((w * .7f).toInt() - (scroll * .06f).toInt()) % span + span) % span - 80
        if (kind == RpgArt.PYRAMID) {
            val size = 26
            for (dy in 0 until size) {
                s.rect(cx - dy, horizon - 8 - size + dy, dy, 1, PxPal.of('r'))
                s.rect(cx, horizon - 8 - size + dy, dy, 1, PxPal.of('s'))
            }
        } else {
            val size = 34
            for (dy in 0 until size) {
                val half = 5 + dy
                s.rect(cx - half, horizon - 8 - size + dy, half * 2, 1, PxPal.BLACK)
                if (dy < 12) s.rect(cx - 2 + dy % 3, horizon - 8 - size + dy, 3, 1, if (dy < 5) PxPal.YELLOW else PxPal.ORANGE)
            }
            val puff = (time * 3f).toInt() % 6
            s.disc(cx + 2f + puff, horizon - 12f - size - puff * 2, 3f + puff * .4f, PxPal.SLATE)
            s.disc(cx - 3f, horizon - 10f - size, 3f, PxPal.STEEL)
        }
    }

    private companion object {
        /** Les éléments de décor dessinés petit, à doubler ; les autres (fleurs, herbes) restent à leur taille. */
        private val BIG_PROPS = setOf("bush", "rock", "stump", "stalagmite", "crystal", "saguaro", "lavarock", "drift")
    }
}

/** Assemble le héros : jambes, torse, tête, puis l'arme et la main qui la tient. */
object HeroPainter {
    /**
     * ([x], [ground]) : entre ses pieds, sur le sol. [legs] : 0 debout, 1 à 3 la marche. [weapon] : orientation
     * de l'arme (0 = pointe en haut, sens horaire). ([handX], [handY]) déplace la main qui frappe.
     */
    fun draw(s: PxScreen, look: RpgArt.HeroLook, x: Int, ground: Int, legs: Int, bob: Int, weapon: Int,
             handX: Int, handY: Int, flash: Int, down: Boolean = false) {
        if (down) {
            // À terre : le héros est assis, tête basse, l'arme posée devant lui.
            val l = look.legs[2]
            s.blit(l, x - l.w / 2, ground + 1 - l.h, flash)
            s.blit(look.body, x - look.body.w / 2 - 1, ground - 6 - look.body.h + 6, flash)
            s.blit(look.head, x - look.head.w / 2 + 2, ground - 16 - look.head.h + 8, flash)
            look.weapon?.let { s.blitC(it[4], x + 16f, ground - 2f, flash) }
            return
        }
        val l = look.legs[legs]
        s.blit(l, x - 9, ground + 1 - l.h, flash)
        val bodyTop = ground - 9 - look.body.h + 3 + bob
        s.blit(look.body, x - look.body.w / 2, bodyTop, flash)
        val headBottom = bodyTop + 4
        s.blit(look.head, x - look.head.w / 2 + 1, headBottom - look.head.h, flash)
        // Le bouclier, tenu de l'autre bras, devant le torse.
        look.shield?.let { s.blit(it, x - 10, bodyTop + 5, flash) }
        val hx = x + 8 + handX; val hy = bodyTop + 9 + handY
        // Le bras : de l'épaule à la main, de la couleur du torse.
        val ax = x + 3; val ay = bodyTop + 6
        if (flash == 0) {
            for (d in ARM) s.line(ax + d[0], ay + d[1], hx + d[0], hy + d[1], PxPal.BLACK)
            s.line(ax, ay, hx, hy, look.sleeve); s.line(ax, ay + 1, hx, hy + 1, look.sleeve)
        }
        look.weapon?.let { s.blitC(it[weapon], hx.toFloat(), hy.toFloat(), flash) }
        s.blit(look.hand, hx - 2, hy - 2, flash)
    }

    private val ARM = arrayOf(intArrayOf(0, -1), intArrayOf(0, 2), intArrayOf(-1, 0), intArrayOf(1, 1))

    /** Le héros debout, seul sur fond transparent : pour sa fiche. */
    fun portrait(look: RpgArt.HeroLook): PxSprite {
        val s = PxScreen(48, 64)
        s.clear(0)
        draw(s, look, 20, 60, 0, 0, 1, 0, 0, 0)
        return PxSprite(48, 64, s.buf.copyOf(48 * 64))
    }
}
