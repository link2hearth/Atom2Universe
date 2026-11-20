package com.Atom2Universe.app.games.particules

import com.Atom2Universe.app.games.spacefight.SfFont
import com.Atom2Universe.app.games.spacefight.SfScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Un joueur automatique : il met la raquette là où la balle va retomber, en visant chaque fois
 * un autre endroit de l'arc pour varier les angles. [period] est son temps de réaction et
 * [error] son imprécision en pixels : à zéro, c'est un joueur parfait.
 */
class PaBot(private val period: Float = 0f, private val error: Float = 0f, seed: Int = 1) {
    private var rng = seed * 7919 + 17
    private var offset = 0f
    private var tracked: PaBall? = null
    private var wait = 0f

    private fun rnd(): Float { rng = rng * 1103515245 + 12345; return ((rng ushr 8) and 0xffff) / 65536f }

    fun act(w: PaWorld, dt: Float) {
        if (w.waiting) { w.launch(); return }
        wait -= dt
        if (wait > 0f) return
        wait = period
        var best: PaBall? = null; var bestT = 1e9f
        for (b in w.balls) {
            if (b.vy <= 0f) continue
            val t = (Pa.PAD_Y - b.y) / b.vy
            if (t >= 0f && t < bestT) { bestT = t; best = b }
        }
        if (best == null) { tracked = null; w.balls.maxByOrNull { it.y }?.let { w.padTarget = it.x }; return }
        // Là où elle arrivera, murs compris.
        val lo = Pa.R; val span = Pa.FW - 2 * Pa.R
        var u = (best.x + best.vx * bestT - lo) % (2 * span)
        if (u < 0f) u += 2 * span
        val x = lo + if (u > span) 2 * span - u else u
        if (best !== tracked) { tracked = best; offset = (rnd() * 2f - 1f) * w.padHalf * .75f + (rnd() * 2f - 1f) * error }
        w.padTarget = x - offset
    }
}

/** Garde-fous de Particules : rebonds exacts, matière qui se tient, niveaux finissables. */
class ParticulesTest {

    companion object {
        val font by lazy { SfFont(File("src/main/assets/spacefight/font.txt").readText()) }
        val levels by lazy { PaLevels.parse(File("src/main/assets/particules/levels.txt").readText()) }
        val out = object : PaOut {
            override fun sfx(s: PaSfx) {}
            override fun text(t: PaText, vararg args: Any) = t.name + args.joinToString(" ", " ")
        }
        const val DT = 1f / 120f

        fun play(level: Int, seed: Int, period: Float = 0f, error: Float = 0f, limit: Float = 480f, paddle: PaPad = PaPad.CLASSIC): PaWorld {
            val w = PaWorld(levels[level], font, out, seed, paddle)
            val bot = PaBot(period, error, seed)
            while (w.status == PaWorld.Status.PLAYING && w.time < limit) { bot.act(w, DT); w.step(DT) }
            return w
        }
    }

    private fun near(a: Float, b: Float, eps: Float = 1e-3f) = assertTrue("$a au lieu de $b", abs(a - b) <= eps)

    @Test
    fun `une face renvoie la balle a angle egal`() {
        val brick = PaShape.box(100f, 100f, 24f, 12f)
        val hit = PaHit()
        assertTrue(brick.sweep(112f, 200f, 0f, -1f, Pa.R, 500f, hit))
        near(hit.t, 200f - 112f - Pa.R); near(hit.nx, 0f); near(hit.ny, 1f); assertFalse(hit.corner)
        // En biais : la composante le long de la face est gardée, l'autre s'inverse.
        val dx = .6f; val dy = -.8f
        assertTrue(brick.sweep(80f, 160f, dx, dy, Pa.R, 500f, hit))
        val dot = dx * hit.nx + dy * hit.ny
        near(dx - 2f * dot * hit.nx, .6f); near(dy - 2f * dot * hit.ny, .8f)
    }

    @Test
    fun `une face a 45 degres devie la balle d un quart de tour`() {
        val diamond = PaShape.turned(100f, 100f, 20f, 20f, (Math.PI / 4).toFloat())
        val hit = PaHit()
        // La balle monte tout droit sous la facette de droite.
        assertTrue(diamond.sweep(112f, 200f, 0f, -1f, Pa.R, 500f, hit))
        assertFalse(hit.corner)
        near(hit.nx, .7071f); near(hit.ny, .7071f)
        val dot = -hit.ny
        near(0f - 2f * dot * hit.nx, 1f); near(-1f - 2f * dot * hit.ny, 0f)
    }

    @Test
    fun `un coin renvoie la balle selon son vrai angle`() {
        val brick = PaShape.box(100f, 100f, 24f, 12f)
        val hit = PaHit()
        // Droit sur le coin bas gauche, en diagonale : la balle repart d'où elle vient.
        val d = .70710677f
        assertTrue(brick.sweep(100f - 20f * d, 112f + 20f * d, d, -d, Pa.R, 500f, hit))
        assertTrue(hit.corner)
        near(hit.t, 20f - Pa.R); near(hit.nx, -d); near(hit.ny, d)
        // Un rien à côté du coin : la normale tourne, la balle ne repart ni droit ni à plat.
        assertTrue(brick.sweep(98.5f, 140f, 0f, -1f, Pa.R, 500f, hit))
        assertTrue(hit.corner)
        assertTrue(hit.nx < -.3f && hit.ny > .3f)
    }

    @Test
    fun `un disque renvoie la balle selon sa courbe`() {
        val disc = PaShape.disc(100f, 100f, 10f)
        val hit = PaHit()
        assertTrue(disc.sweep(106.5f, 200f, 0f, -1f, Pa.R, 500f, hit))
        near(hit.nx, .5f); near(hit.ny, sqrt(.75f))
        assertFalse(disc.sweep(114f, 200f, 0f, -1f, Pa.R, 500f, hit))
    }

    @Test
    fun `chaque raquette dirige la balle a sa facon`() {
        val hit = PaHit()
        fun pad(kind: PaPad, lean: Float = 0f) = PaPaddle().also { it.kind = kind; it.x = 180f; it.lean = lean; it.build() }
        // Barre : un miroir, où qu'on tombe.
        assertTrue(pad(PaPad.BAR).sweep(195f, 400f, 0f, 1f, Pa.R, 500f, hit))
        near(hit.nx, 0f); near(hit.ny, -1f); near(hit.t, Pa.PAD_Y - 400f - Pa.R)
        // Pyramide : toit plat au milieu, pente nette sur les côtés.
        val pyramid = pad(PaPad.PYRAMID)
        assertTrue(pyramid.sweep(180f, 400f, 0f, 1f, Pa.R, 500f, hit)); near(hit.ny, -1f)
        assertTrue(pyramid.sweep(200f, 400f, 0f, 1f, Pa.R, 500f, hit)); assertTrue("pente ${hit.nx}", hit.nx > .3f && hit.nx < .45f)
        // Dôme : la normale s'écarte du milieu ; cuvette : elle y ramène.
        assertTrue(pad(PaPad.DOME).sweep(200f, 400f, 0f, 1f, Pa.R, 500f, hit)); assertTrue(hit.nx > .1f)
        assertTrue(pad(PaPad.BOWL).sweep(200f, 400f, 0f, 1f, Pa.R, 500f, hit)); assertTrue(hit.nx < -.1f)
        // Liquide : poussée vers la droite, sa bosse reste à gauche et la balle part à droite.
        assertTrue(pad(PaPad.LIQUID, -12f).sweep(185f, 400f, 0f, 1f, Pa.R, 500f, hit)); assertTrue(hit.nx > .05f)
        // Une balle passée sous la raquette n'est pas rattrapée par en dessous.
        for (kind in PaPad.entries) assertFalse(pad(kind).sweep(180f, Pa.PAD_Y + 30f, .6f, .8f, Pa.R, 500f, hit))
    }

    @Test
    fun `le niveau se finit avec chaque raquette`() {
        for (kind in PaPad.entries) {
            val w = play(0, 2, limit = 600f, paddle = kind)
            println("Raquette $kind, robot parfait, niveau 1-1 : ${w.status} en ${w.time.toInt()} s, ${w.stars} étoiles")
            assertEquals("raquette $kind", PaWorld.Status.CLEARED, w.status)
        }
    }

    @Test
    fun `une balle tres rapide ne traverse pas une piece mince`() {
        val wall = PaShape.box(0f, 100f, 360f, 2f)
        val hit = PaHit()
        // 4000 pixels par seconde, soit 33 pixels par pas : seize fois l'épaisseur du mur.
        assertTrue(wall.sweep(50f, 120f, .28f, -.96f, Pa.R, 4000f * DT, hit))
        near(hit.ny, 1f)
    }

    @Test
    fun `les pieces posees librement se lisent`() {
        val l = PaLevels.parse(listOf("@2-1", "ring 100 100 50 4 0 disc 5 r", "row 10 20 30 0 3 bar 20 8 90 #", "at 50 50 poly 10 3 -90 ~").joinToString("\n")).single()
        assertEquals(8, l.items.size)
        assertEquals(4, l.goal)
        near(150f, l.items[0].shape.cx); near(100f, l.items[1].shape.cx, .01f); near(150f, l.items[1].shape.cy, .01f)
        // Une barre tournée d'un quart de tour est plus haute que large ; un triangle à -90 pointe vers le haut.
        val bar = l.items[4].shape
        assertTrue(bar.maxY - bar.minY > bar.maxX - bar.minX)
        near(40f, l.items[7].shape.minY, .01f)
        // Dans une partie : quatre disques et trois barres de métal, et de l'eau à la place du triangle.
        val w = PaWorld(l, font, out, 1)
        assertEquals(7, w.pieces.size)
        assertEquals(4, w.left)
        assertTrue(w.matter.count[PaMatter.LIQUID.toInt()] > 20)
    }

    private fun level(vararg lines: String) = PaLevels.parse(lines.joinToString("\n")).single()

    @Test
    fun `une piece qui tourne emporte ses cases`() {
        val w = PaWorld(level("@2-1", "at 230 150 disc 10 r spin 180 150 90", "mirror at 60 60 disc 9 b slide 0 20 2"), font, out, 1)
        val p = w.pieces[0]
        // Un quart de tour en une seconde : de la droite du pivot au-dessous.
        repeat(120) { w.step(DT) }
        near(180f, p.shape.cx, .7f); near(200f, p.shape.cy, .7f)
        assertEquals(PaMatter.SOLID, w.matter.kind[200 * Pa.FW + 180])
        assertEquals(PaMatter.EMPTY, w.matter.kind[150 * Pa.FW + 230])
        // Le va-et-vient : au bout d'une demi-seconde (un quart de période), la pièce est au plus bas, et son reflet aussi.
        val w2 = PaWorld(level("@2-1", "mirror at 60 60 disc 9 b slide 0 20 2"), font, out, 1)
        repeat(60) { w2.step(DT) }
        near(80f, w2.pieces[0].shape.cy, .5f); near(80f, w2.pieces[1].shape.cy, .5f); near(300f, w2.pieces[1].shape.cx, .01f)
    }

    @Test
    fun `une bombe souffle ses voisines et un roc ecrase ce qui est dessous`() {
        val w = PaWorld(level("@3-1", "at 180 100 disc 9 x", "ring 180 100 26 8 0 disc 8 r", "at 60 300 disc 9 b"), font, out, 1)
        assertEquals(10, w.left)
        w.heat(w.pieces[0], PaWorld.BALL)
        // La mèche brûle un instant : rien n'a encore sauté.
        repeat(6) { w.step(DT) }
        assertEquals(10, w.left)
        repeat(60) { w.step(DT) }
        assertEquals(1, w.left)
        assertTrue(w.bestChain >= 8)

        val r = PaWorld(level("@3-1", "at 100 80 disc 10 v", "row 100 140 0 30 3 disc 10 r", "at 300 300 disc 9 b"), font, out, 1)
        val rock = r.pieces[0]
        r.heat(rock, PaWorld.BALL)
        assertTrue(rock.alive && rock.falling)
        repeat(30) { r.step(DT) }
        assertTrue(rock.shape.cy > 82f)
        repeat(480) { r.step(DT) }
        // Il a écrasé les trois pièces sous lui, puis a fini en gravats au fond.
        assertFalse(rock.alive)
        assertEquals(1, r.left)
    }

    @Test
    fun `le bouclier rattrape une balle et le tir chauffe les briques`() {
        val w = PaWorld(levels[0], font, out, 1)
        w.bonus(PaCode.B_SHIELD)
        assertTrue(w.shield)
        // Une balle qui tombe loin de la raquette : le bouclier la renvoie, puis s'éteint.
        val b = w.balls[0]
        b.stuck = false; b.x = 300f; b.y = 500f; b.vx = 0f; b.vy = 250f
        w.padTarget = 40f
        repeat(120) { w.step(DT) }
        assertFalse(w.shield)
        assertEquals(3, w.lives)
        assertEquals(1, w.balls.size)

        val z = PaWorld(levels[0], font, out, 1)
        val before = z.left
        z.bonus(PaCode.B_LASER)
        repeat(360) { z.step(DT) }
        assertTrue(z.left < before)
    }

    @Test
    fun `le mode sans fin enchaine des vagues sans grossir`() {
        val w = PaWorld(PaApp.ENDLESS_LEVEL, font, out, 5)
        assertTrue(w.endless)
        // La première vague : des rubans, qui entrent par les bords d'un terrain vide.
        assertEquals(1, w.wave)
        assertEquals(PaWorld.W_BANDS, w.waveKind)
        assertEquals(0, w.pieces.count { it.alive })
        repeat(360) { w.step(DT) }
        assertTrue(w.pieces.count { it.alive } >= 6)
        assertTrue(w.pieces.all { it.band in 0..2 })
        // Celui du milieu va à contresens des deux autres.
        val first = w.pieces.first { it.alive && it.band == 0 }; val other = w.pieces.first { it.alive && it.band == 1 }
        val x0 = first.shape.minX; val x1 = other.shape.minX
        repeat(60) { w.step(DT) }
        assertTrue(first.shape.minX > x0 + 5f && other.shape.minX < x1 - 5f)
        val bot = PaBot(seed = 5)
        val seen = HashSet<Int>()
        var most = 0
        while (w.status == PaWorld.Status.PLAYING && w.time < 300f) {
            bot.act(w, DT); w.step(DT)
            seen.add(w.waveKind)
            if (w.time.toInt() % 10 == 0) most = maxOf(most, w.pieces.count { it.alive })
        }
        println("Sans fin, robot parfait : ${w.status} après ${w.time.toInt()} s, vague ${w.wave}, figures vues $seen, ${w.score} points, ${w.lives} balles, ébullition ×${w.bestBoil}, foudre ${w.storms} fois, balle chargée ${w.powers} fois, ${w.pieces.size} places de pièces, au plus $most pièces à la fois")
        // Les places resservent : le nombre de pièces reste borné, et les vagues se sont suivies.
        assertTrue(w.pieces.size < 600)
        if (w.status == PaWorld.Status.PLAYING) assertTrue(w.wave >= 3)
        w.draw(SfScreen(360, 600))
    }

    @Test
    fun `chaque figure du mode sans fin arrive puis s en va`() {
        for (kind in 0 until PaWorld.W_KINDS) {
            val w = PaWorld(PaApp.ENDLESS_LEVEL, font, out, 7 + kind)
            w.forcedWave = kind
            // Personne ne joue la première vague (des rubans) : elle passe, puis laisse la place à la figure demandée.
            val bot = PaBot(seed = 3)
            var arrived = 0; var most = 0
            while (w.status == PaWorld.Status.PLAYING && w.time < 420f && w.wave < 4) {
                if (w.wave >= 2) bot.act(w, DT)
                w.step(DT)
                if (w.wave == 2) { if (arrived == 0) { arrived = 1; assertEquals(kind, w.waveKind) }; most = maxOf(most, w.pieces.count { it.alive && it.breakable }) }
                if (w.time.toInt() % 20 == 0) w.draw(SfScreen(360, 600))
            }
            println("Sans fin, figure $kind : ${w.status} après ${w.time.toInt()} s, vague ${w.wave}, jusqu'à $most pièces à fondre, ${w.lives} balles, ${w.score} points")
            assertTrue("figure $kind : rien n'est arrivé", most >= 8)
            if (w.status == PaWorld.Status.PLAYING) assertTrue("figure $kind ne s'en va pas", w.wave >= 3)
        }
    }

    @Test
    fun `chaque piece eclate a sa facon`() {
        // Une brique ordinaire ne laisse pas de matière ; une brique d'eau se répand.
        val w = PaWorld(level("@1-1", "at 100 100 bar 24 12 0 r", "at 200 100 bar 24 12 0 a", "at 300 300 disc 9 b"), font, out, 1)
        w.heat(w.pieces[0], PaWorld.BALL)
        assertEquals(0, w.matter.count[PaMatter.LIQUID.toInt()])
        w.heat(w.pieces[1], PaWorld.BALL)
        assertTrue(w.matter.count[PaMatter.LIQUID.toInt()] > 100)
        // Les éclats d'une brique tombée juste au-dessus de la raquette remplissent les fioles.
        val v = PaWorld(level("@1-1", "at 180 480 bar 24 12 0 r", "at 300 100 disc 9 b"), font, out, 1)
        v.heat(v.pieces[0], PaWorld.BALL)
        repeat(240) { v.step(DT) }
        assertTrue(v.energy > 0)
        // Un cristal vole en éclats, qui cassent ses voisines.
        val c = PaWorld(level("@3-1", "at 180 150 poly 12 4 0 c", "ring 180 150 40 8 22.5 disc 9 r", "at 40 300 disc 9 b"), font, out, 1)
        assertEquals(10, c.left)
        c.heat(c.pieces[0], PaWorld.BALL)
        repeat(60) { c.step(DT) }
        assertEquals(1, c.left)
        // Une bulle emporte ses voisines de la même couleur, pas les autres.
        val u = PaWorld(level("@2-1", "row 100 100 22 0 4 bubble 10 r", "row 188 100 22 0 2 bubble 10 b", "at 40 300 disc 9 g"), font, out, 1)
        assertEquals(7, u.left)
        u.heat(u.pieces[0], PaWorld.BALL)
        repeat(90) { u.step(DT) }
        assertEquals(3, u.left)
    }

    @Test
    fun `les niveaux sont bien formes`() {
        assertEquals(60, levels.size)
        assertEquals(listOf(24, 18, 18), (1..3).map { world -> levels.count { it.world == world } })
        for (l in levels) {
            assertTrue("Niveau ${l.world}-${l.number} sans brique", l.goal > 10)
            val w = PaWorld(l, font, out, 1)
            assertEquals(l.goal, w.left)
            // Les briques laissent la place de passer au-dessus de la raquette.
            assertTrue(w.pieces.maxOf { it.shape.maxY } < Pa.PAD_Y - 150f)
            assertTrue("Niveau ${l.world}-${l.number} sort du terrain", w.pieces.all { it.shape.minX >= 0f && it.shape.maxX <= Pa.FW && it.shape.minY >= 30f })
            // Tant que la balle attend, rien ne fond tout seul.
            repeat(360) { w.step(DT) }
            assertEquals("Niveau ${l.world}-${l.number} fond tout seul", l.goal, w.left)
            // Les pièces qui bougent restent sur le terrain, au-dessus de la raquette.
            assertTrue("Niveau ${l.world}-${l.number} : une pièce sort du terrain", w.pieces.all { it.shape.minX >= -.5f && it.shape.maxX <= Pa.FW + .5f && it.shape.maxY < Pa.PAD_Y - 120f })
            // Hors de la grille, pas de pièce minuscule : elles sont trop dures à viser.
            for (item in l.items) if (PaCode.breakable(PaCode.type(item.code))) {
                val sh = item.shape
                assertTrue("Niveau ${l.world}-${l.number} : pièce trop petite", if (sh.round) sh.r >= 7f else maxOf(sh.maxX - sh.minX, sh.maxY - sh.minY) >= 16f)
            }
        }
    }

    @Test
    fun `la balle garde sa vitesse et reste sur le terrain`() {
        val w = PaWorld(levels[0], font, out, 3)
        val bot = PaBot(seed = 3)
        while (w.status == PaWorld.Status.PLAYING && w.time < 40f) {
            bot.act(w, DT); w.step(DT)
            val speed = PaWorld.BALL_SPEED * (1f + minOf(w.time / 150f, .3f))
            for (b in w.balls) {
                if (b.stuck) continue
                near(sqrt(b.vx * b.vx + b.vy * b.vy), speed, .05f)
                assertTrue("balle sortie : ${b.x}, ${b.y}", b.x >= Pa.R - .01f && b.x <= Pa.FW - Pa.R + .01f && b.y >= Pa.R - .01f)
                // Jamais dans une pièce encore solide.
                for (p in w.pieces) if (p.alive && b.charged <= 0f) assertTrue("balle dans une pièce", p.shape.depth(b.x, b.y) < 1f)
            }
        }
        assertEquals(3, w.lives)
    }

    @Test
    fun `une cuve et une poche gardent leur matiere`() {
        val tank = PaWorld(levels[1], font, out, 1)
        val liquid = tank.matter.count[PaMatter.LIQUID.toInt()]
        assertTrue(liquid > 2000)
        repeat(600) { tank.step(DT) }
        assertEquals(liquid, tank.matter.count[PaMatter.LIQUID.toInt()])
        val powder = PaWorld(levels[2], font, out, 1)
        val gas = powder.matter.count[PaMatter.CLOUD.toInt()]
        assertTrue(gas > 4000)
        repeat(600) { powder.step(DT) }
        assertEquals(gas, powder.matter.count[PaMatter.CLOUD.toInt()])
    }

    @Test
    fun `les matieres reagissent entre elles`() {
        val hit = PaHit()
        fun count(m: PaMatter, k: Byte) = m.count[k.toInt()]
        // Une cuve de métal : de l'eau au fond, de la lave versée dessus.
        val tank = PaMatter(Pa.FW, Pa.FH)
        tank.solid(PaShape.box(100f, 300f, 100f, 10f), 0, isProof = true)
        tank.solid(PaShape.box(100f, 240f, 4f, 60f), 1, isProof = true)
        tank.solid(PaShape.box(196f, 240f, 4f, 60f), 2, isProof = true)
        tank.fill(PaShape.box(104f, 280f, 92f, 20f), PaMatter.LIQUID, PaCode.ICE)
        tank.fill(PaShape.box(120f, 200f, 60f, 20f), PaMatter.LAVA, PaCode.T_LAVA)
        val lava = count(tank, PaMatter.LAVA)
        var steam = 0
        repeat(400) { tank.tick(); steam += tank.steamMade; tank.steamMade = 0 }
        println("Lave sur eau : ${count(tank, PaMatter.STONE)} gravats, $steam cases de vapeur, reste ${count(tank, PaMatter.LAVA)} de lave sur $lava")
        assertTrue(count(tank, PaMatter.STONE) > lava / 2)
        assertTrue(steam > lava / 2)
        assertEquals("le métal ne craint pas la lave", 0, tank.touchedCount)

        // Un tas de poudre : une étincelle le consume en entier.
        val pile = PaMatter(Pa.FW, Pa.FH)
        pile.solid(PaShape.box(40f, 300f, 220f, 10f), 0)
        pile.fill(PaShape.box(120f, 270f, 60f, 30f), PaMatter.POWDER, PaCode.T_STONE)
        repeat(60) { pile.tick() }
        val powder = count(pile, PaMatter.POWDER)
        assertEquals("la poudre ne s'étale pas", 1800, powder)
        pile.stir(150f, 285f, 4f)
        var touched = false
        repeat(240) { pile.tick(); if (pile.marks[0].toInt() and PaMatter.M_PLASMA != 0) touched = true }
        assertTrue("reste ${count(pile, PaMatter.POWDER)} de poudre", count(pile, PaMatter.POWDER) < powder / 20)
        assertTrue("le plasma de la poudre doit chauffer la pièce qui la porte", touched)

        // De l'eau sur une pièce froide : elle gèle, et la glace renvoie la balle.
        val floe = PaMatter(Pa.FW, Pa.FH)
        floe.solid(PaShape.box(100f, 300f, 100f, 12f), 0, isCold = true)
        floe.solid(PaShape.box(96f, 270f, 4f, 42f), 1); floe.solid(PaShape.box(200f, 270f, 4f, 42f), 2)
        floe.fill(PaShape.box(100f, 290f, 100f, 10f), PaMatter.LIQUID, PaCode.ICE)
        repeat(600) { floe.tick() }
        println("Eau sur glace : ${count(floe, PaMatter.ICE)} cases gelées sur 1000")
        assertTrue(count(floe, PaMatter.ICE) > 900)
        assertTrue(floe.bump(150f, 288f, 3.5f, hit) >= 3)
        assertTrue("normale ${hit.nx}, ${hit.ny}", hit.ny < -.9f)
        assertTrue(floe.carve(150f, 288f, 4.5f) > 0)
        // Du nuage sous une pièce froide retombe en pluie.
        val roof = PaMatter(Pa.FW, Pa.FH)
        roof.solid(PaShape.box(100f, 100f, 100f, 12f), 0, isCold = true)
        roof.fill(PaShape.box(120f, 112f, 60f, 6f), PaMatter.CLOUD, PaCode.T_CANDY)
        repeat(200) { roof.tick() }
        assertTrue(count(roof, PaMatter.CLOUD) < 100)

        // L'acide entame la pièce qui le porte et s'y consume.
        val vat = PaMatter(Pa.FW, Pa.FH)
        vat.solid(PaShape.box(100f, 300f, 100f, 12f), 0)
        vat.fill(PaShape.box(120f, 290f, 40f, 10f), PaMatter.ACID, PaCode.LIME)
        vat.tick()
        assertTrue(vat.marks[0].toInt() and PaMatter.M_ACID != 0)
        repeat(600) { vat.tick() }
        assertTrue("reste ${count(vat, PaMatter.ACID)} d'acide", count(vat, PaMatter.ACID) < 40)
    }

    @Test
    fun `trois fioles pareilles donnent leur pouvoir a la balle`() {
        fun untilCharged(w: PaWorld): PaBall? {
            val bot = PaBot(seed = 4)
            while (w.status == PaWorld.Status.PLAYING && w.time < 40f) {
                bot.act(w, DT); w.step(DT)
                w.balls.firstOrNull { it.charged > 0f }?.let { return it }
            }
            return null
        }
        // Fioles dépareillées : chacune prend la couleur de ce qu'elle a le plus reçu, et la balle prend feu.
        val mixed = PaWorld(levels[0], font, out, 1)
        mixed.pour(PaEssence.ICE, 150); mixed.pour(PaEssence.FIRE, 100)
        assertEquals(PaEssence.ICE, mixed.vialEssence(0)); assertEquals(PaEssence.FIRE, mixed.vialEssence(1)); assertEquals(-1, mixed.vialEssence(2))
        assertFalse(mixed.energyFull)
        mixed.pour(PaEssence.FIRE, 400)
        assertTrue(mixed.energyFull)
        assertEquals(PaWorld.ENERGY_MAX, mixed.energy)
        assertEquals(PaWorld.P_FIRE, untilCharged(mixed)!!.power)
        assertEquals(1, mixed.powers); assertEquals(0, mixed.triples)
        assertFalse(mixed.energyFull)
        // Trois fioles de glace : une balle givrante, qui casse tout net et fait pleuvoir des glaçons.
        val frost = PaWorld(levels[0], font, out, 1)
        frost.pour(PaEssence.ICE, 600)
        val ball = untilCharged(frost)!!
        assertEquals(PaWorld.P_FROST, ball.power); assertEquals(1, frost.triples)
        val bot = PaBot(seed = 4)
        var ice = 0
        repeat(900) { bot.act(frost, DT); frost.step(DT); ice = maxOf(ice, frost.matter.count[PaMatter.ICE.toInt()]) }
        assertTrue("la balle givrante doit laisser de la glace", ice > 50)
        // Chaque essence a son pouvoir.
        for ((essence, power) in listOf(PaEssence.FIRE to PaWorld.P_LAVA, PaEssence.ACID to PaWorld.P_ACID, PaEssence.POWDER to PaWorld.P_BLAST, PaEssence.PLASMA to PaWorld.P_PLASMA)) {
            val w = PaWorld(levels[0], font, out, 1)
            w.pour(essence, 600)
            assertEquals(power, untilCharged(w)!!.power)
            val player = PaBot(seed = 4)
            repeat(1200) { player.act(w, DT); w.step(DT) }
        }
    }

    @Test
    fun `rien ne se perd, ni en haut ni en bas`() {
        // En bas, la fournaise : de l'eau qui y tombe repart en partie en vapeur.
        val low = PaWorld(levels[0], font, out, 1)
        low.matter.fill(PaShape.box(20f, Pa.FH - 30f, 40f, 6f), PaMatter.LIQUID, PaCode.ICE)
        repeat(90) { low.step(DT) }
        val steam = low.matter.count[PaMatter.CLOUD.toInt()]
        assertTrue("vapeur née de la fournaise : $steam", steam in 60..180)
        assertEquals(0, low.matter.count[PaMatter.LIQUID.toInt()])
        // En haut, l'orage : assez de nuage amassé sous le plafond, et la foudre fait fondre une brique.
        val high = PaWorld(levels[0], font, out, 1)
        val bricks = high.left
        high.matter.fill(PaShape.box(100f, 0f, 160f, 4f), PaMatter.CLOUD, PaCode.T_CANDY)
        repeat(60) { high.step(DT) }
        assertEquals(1, high.storms)
        assertTrue("briques fondues par la foudre : ${bricks - high.left}", bricks - high.left in 1..4)
        assertTrue("le nuage doit se vider : ${high.matter.count[PaMatter.CLOUD.toInt()]}", high.matter.count[PaMatter.CLOUD.toInt()] < 400)
        // Trop peu de nuage : pas de foudre.
        val calm = PaWorld(levels[0], font, out, 1)
        calm.matter.fill(PaShape.box(100f, 0f, 100f, 2f), PaMatter.CLOUD, PaCode.T_CANDY)
        repeat(240) { calm.step(DT) }
        assertEquals(0, calm.storms)
    }

    @Test
    fun `la lave et l acide font mal a la raquette`() {
        val w = PaWorld(levels[0], font, out, 1)
        // Une flaque de lave juste au-dessus de la raquette, puis une d'acide.
        w.matter.fill(PaShape.box(170f, Pa.PAD_Y - 30f, 20f, 6f), PaMatter.LIQUID, PaCode.ICE)
        repeat(60) { w.step(DT) }
        val charged = w.energy
        assertTrue(charged > 50)
        w.matter.fill(PaShape.box(170f, Pa.PAD_Y - 30f, 20f, 4f), PaMatter.LAVA, PaCode.T_LAVA)
        repeat(90) { w.step(DT) }
        assertTrue("la lave doit vider la réserve : ${w.energy} au lieu de $charged", w.energy < charged)
        assertEquals(0f, w.shrinkT, 0f)
        w.matter.fill(PaShape.box(170f, Pa.PAD_Y - 30f, 20f, 4f), PaMatter.ACID, PaCode.LIME)
        repeat(90) { w.step(DT) }
        assertTrue(w.shrinkT > 0f)
        assertTrue("raquette de ${w.padHalf}", w.padHalf < Pa.PAD_HALF - 5f)
    }

    @Test
    fun `une etincelle dans une poche de gaz fait fondre ses murs`() {
        val w = PaWorld(levels[2], font, out, 1)
        val before = w.left
        // La première poche : colonnes 2 à 4, lignes 2 et 3.
        w.matter.stir(3.5f * Pa.BW, Pa.TOP + 3f * Pa.BH, 4f)
        repeat(360) { w.step(DT) }
        println("Poudrière : ${before - w.left} briques fondues par une étincelle, série de ${w.bestChain}, reste ${w.matter.count[PaMatter.CLOUD.toInt()]} cases de nuage")
        assertTrue("seulement ${before - w.left} briques fondues", before - w.left >= 8)
        assertTrue(w.bestChain >= 4)
    }

    @Test
    fun `chaque niveau se finit`() {
        // Une seule partie par niveau : ce test doit rester court (il tourne à chaque vérification).
        for (level in levels.indices) for (seed in 1..1) {
            val w = play(level, seed)
            println("Niveau ${levels[level].world}-${levels[level].number} graine $seed, robot parfait : ${w.status} en ${w.time.toInt()} s, ${w.stars} étoiles, ${w.score} points, série ${w.bestChain}, ébullition ×${w.bestBoil}, foudre ${w.storms} fois, balle chargée ${w.powers} fois dont ${w.triples} avec trois fioles pareilles")
            assertEquals("niveau ${levels[level].world}-${levels[level].number} graine $seed, reste " + w.pieces.filter { it.alive && it.breakable }.joinToString { "${it.type}@${it.shape.cx.toInt()},${it.shape.cy.toInt()}" } + ", gravats ${w.matter.count[PaMatter.STONE.toInt()]}, glace ${w.matter.count[PaMatter.ICE.toInt()]}", PaWorld.Status.CLEARED, w.status)
        }
        // Un joueur ordinaire : un quart de seconde de réaction, dix pixels d'imprécision. Un niveau sur quatre, pour la mesure.
        for (level in levels.indices) {
            if (levels[level].number % 4 != 0) continue
            val runs = (1..1).map { play(level, it, period = .12f, error = 12f) }
            println("Niveau ${levels[level].world}-${levels[level].number}, joueur ordinaire : ${runs.count { it.status == PaWorld.Status.CLEARED }}/1 finis, étoiles ${runs.map { it.stars }}, temps ${runs.map { it.time.toInt() }}, balle chargée ${runs.map { it.powers }} dont triples ${runs.map { it.triples }}, ébullition ${runs.map { it.bestBoil }}")
        }
    }

    @Test
    fun `tous les ecrans se dessinent`() {
        val host = object : PaHost {
            override fun sfx(s: PaSfx) {}
            override fun text(t: PaText, vararg args: Any) = t.name + args.joinToString(" ", " ")
            override fun music(track: Int) {}
            override fun save(p: PaProgress) {}
            override fun audioChanged(p: PaProgress) {}
            override fun exit() {}
        }
        for ((sw, sh) in listOf(360 to 600, 360 to 800, 1000 to 600, 400 to 584)) {
            val app = PaApp(levels, font, host, PaProgress(levels.size), sw, sh)
            app.frame(.016f)
            // Appui sur la première tuile de niveau.
            val gx = (sw - 328) / 2 + 52f; val gy = PaApp.HOME_TOP + PaApp.HOME_GRID + 46f
            app.pointerDown(1, gx, gy); app.pointerUp(1, gx, gy)
            assertEquals(PaApp.Mode.PLAY, app.mode)
            // Glisser, lâcher : la balle part.
            app.pointerDown(1, 100f, 400f); app.pointerMove(1, 160f, 400f); app.pointerUp(1, 160f, 400f)
            repeat(240) { app.frame(.016f) }
            assertFalse(app.world!!.waiting)
            app.onBack(); assertEquals(PaApp.Mode.PAUSE, app.mode); app.frame(.016f)
            app.onBack(); assertEquals(PaApp.Mode.PLAY, app.mode)
            // Sans personne à la raquette, la partie se perd et le bilan s'affiche.
            repeat(4000) { if (it % 50 == 0) { app.pointerDown(1, 5f, 400f); app.pointerUp(1, 5f, 400f) }; if (app.mode == PaApp.Mode.PLAY) app.frame(.05f) }
            assertEquals(PaApp.Mode.RESULT, app.mode)
            app.onBack(); assertEquals(PaApp.Mode.HOME, app.mode); app.frame(.016f)
        }
        // L'accueil s'ouvre sur le monde du premier niveau à finir : chaque monde se dessine.
        for (done in 1..2) {
            val p = PaProgress(levels.size)
            for (i in levels.indices) if (levels[i].world <= done) p.stars[i] = 3
            PaApp(levels, font, host, p, 360, 600).frame(.016f)
        }
        // Le monde seul, dans un écran nu.
        val w = play(2, 2, limit = 30f)
        w.draw(SfScreen(360, 600))
    }
}
