package com.Atom2Universe.app.games.flipper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Garde-fous : la bille ne se coince pas, ne traverse rien, se laisse tenir et frapper ; les vagues, les vies, le gel et la multibille tiennent leurs règles. */
class FlipperTest {

    private val out = object : FlOut {
        override fun sfx(s: FlSfx) {}
        override fun text(t: FlText, vararg args: Any) = t.name
    }

    /** Une salle sans ennemis ni bille : la mécanique seule. */
    private fun empty(th: Int = Fl.MIN_TH): FlWorld { val w = FlWorld(th, out, 1, lives = 99, waves = false); w.balls.clear(); return w }

    /** Une bille tenue sur le batteur gauche levé, qu'on relâche, puis qu'on frappe quand elle a roulé [along] pixels. */
    private fun rolled(along: Float): FlWorld {
        val w = empty()
        w.press(0); repeat(30) { w.step(DT) }
        w.balls.add(FlBall(w.table.pivotX[0] + 16f, w.table.pivotY - 26f))
        repeat(150) { w.step(DT) }
        w.release(0)
        var t = 0
        while (t < 400 && w.balls.isNotEmpty() && w.balls[0].x - w.table.pivotX[0] < along) { w.step(DT); t++ }
        w.press(0)
        return w
    }

    @Test
    fun `aucune bille ne se coince ni ne sort de la salle`() {
        for (th in intArrayOf(Fl.MIN_TH, 650, Fl.MAX_TH)) for (seed in 1..3) {
            val w = FlWorld(th, out, seed, lives = 999)
            val bot = FlBot(0, seed)
            var fastest = 0f
            repeat(120 * 240) {
                bot.act(w, DT); w.step(DT)
                for (b in w.balls) {
                    assertTrue("bille sortie de la salle en (${b.x}, ${b.y}), hauteur $th", b.x > 0f && b.x < Fl.W && b.y > -5f)
                    fastest = maxOf(fastest, sqrt(b.vx * b.vx + b.vy * b.vy))
                }
            }
            assertEquals("billes coincées (hauteur $th, tirage $seed)", 0, w.nudges)
            assertTrue("bille à $fastest px/s", fastest <= Fl.VMAX + 1f)
        }
    }

    @Test
    fun `une bille lancee fort ne traverse pas un batteur qui frappe`() {
        val rnd = Random(4)
        repeat(300) {
            val w = empty()
            val side = it and 1
            val dir = if (side == 0) 1f else -1f
            w.balls.add(FlBall(w.table.pivotX[side] + dir * (8f + rnd.nextFloat() * 56f), w.table.pivotY - 160f).also { b -> b.vy = 500f + rnd.nextFloat() * 700f })
            val flipAt = rnd.nextInt(24)
            var above = true
            repeat(60) { n ->
                if (n == flipAt) w.press(side)
                w.step(DT)
                val b = w.balls.firstOrNull() ?: return@repeat
                // De quel côté du batteur est la bille, et à quelle hauteur de sa longueur ?
                val ca = cos(w.angle[side]); val sa = sin(w.angle[side])
                val rx = b.x - w.table.pivotX[side]; val ry = b.y - w.table.pivotY
                val t = (rx * ca + ry * sa) / Fl.FLIP_L
                val over = (rx * sa - ry * ca) * dir
                // Elle ne peut passer dessous qu'en contournant le bout : jamais en plein milieu.
                if (above && over < 0f) assertTrue("bille passée à travers le batteur (à $t de sa longueur)", t < .02f || t > .98f)
                above = over >= 0f
            }
        }
    }

    @Test
    fun `un batteur leve tient la bille`() {
        for (dx in intArrayOf(10, 30, 50)) for (vy in intArrayOf(0, 300, 600)) {
            val w = empty()
            w.press(0); repeat(30) { w.step(DT) }
            w.balls.add(FlBall(w.table.pivotX[0] + dx, w.table.pivotY - 120f).also { it.vy = vy.toFloat() })
            repeat(120 * 5) { w.step(DT) }
            assertEquals("bille perdue (lâchée à $dx px, vitesse $vy)", 1, w.balls.size)
            val b = w.balls[0]
            assertTrue("bille pas au repos : ${sqrt(b.vx * b.vx + b.vy * b.vy)} px/s", b.vx * b.vx + b.vy * b.vy < 100f)
            assertTrue("bille pas contre le pivot : x=${b.x}", b.x - w.table.pivotX[0] < 14f)
        }
    }

    @Test
    fun `frappee au milieu la bille monte droit, au bout elle traverse`() {
        // Au milieu du batteur : presque à la verticale, et jusqu'en haut de la salle.
        val mid = rolled(28f)
        var top = 9999f
        var angle = 0f
        repeat(240) { n ->
            mid.step(DT)
            val b = mid.balls.firstOrNull() ?: return@repeat
            if (n == 8) angle = Math.toDegrees(atan2(b.vx.toDouble(), -b.vy.toDouble())).toFloat()
            top = minOf(top, b.y)
        }
        assertTrue("tir du milieu à $angle degrés", angle > -12f && angle < 12f)
        assertTrue("tir du milieu monté seulement à y=$top", top < FlTable.ARCH_Y + 140f)
        // Au bout : nettement vers l'autre côté.
        val tip = rolled(56f)
        var cross = 0f
        repeat(9) { tip.step(DT) }
        tip.balls.firstOrNull()?.let { cross = Math.toDegrees(atan2(it.vx.toDouble(), -it.vy.toDouble())).toFloat() }
        assertTrue("tir du bout à $cross degrés", cross > 18f)
    }

    @Test
    fun `la bille roule sur les pentes au lieu de glisser`() {
        val w = empty()
        w.balls.add(FlBall(30f, w.table.slopeTop - 20f))
        val b = w.balls[0]
        var t = 0
        while (t < 600 && b.x < w.table.pivotX[0] - 12f) { w.step(DT); t++ }
        val speed = sqrt(b.vx * b.vx + b.vy * b.vy)
        // Une bille qui roule tourne à la vitesse de son avance : sa rotation fois son rayon vaut sa vitesse.
        assertTrue("rotation ${b.spin * Fl.R} pour une vitesse $speed", b.spin * Fl.R > speed * .85f && b.spin * Fl.R < speed * 1.15f)
    }

    @Test
    fun `un joueur ordinaire passe des vagues, et la partie finit`() {
        var waves = 0
        for (seed in 1..4) {
            val w = FlWorld(Fl.MIN_TH, out, seed)
            val bot = FlBot(1, seed * 5)
            var t = 0
            while (!w.over && t < 120 * 1500) { bot.act(w, DT); w.step(DT); t++ }
            assertTrue("partie sans fin (vague ${w.wave} après 25 minutes)", w.over)
            assertEquals(0, w.lives)
            assertTrue("record ${w.best} sous le score ${w.score}", w.best >= w.score)
            waves += w.wave
        }
        assertTrue("$waves vagues en quatre parties", waves >= 8)
    }

    @Test
    fun `les lanternes foudroient, les steles tirent leur salve, et la bille ne se coince pas`() {
        var zaps = 0; var salvos = 0; var nudges = 0; var minutes = 0f
        for (seed in 1..4) {
            val w = FlWorld(Fl.MIN_TH + seed * 50, out, seed, lives = 99)
            val bot = FlBot(2, seed * 3)
            repeat(120 * 240) { bot.act(w, DT); w.step(DT); w.hitstop = 0f }
            for (b in w.balls) assertTrue("bille hors de la salle (${b.x}, ${b.y})", b.x > 0f && b.x < Fl.W && b.y > 0f)
            zaps += w.zaps; salvos += w.salvos; nudges += w.nudges; minutes += 4f
        }
        println("lanternes $zaps, salves $salvos, décoincées $nudges en $minutes minutes")
        assertTrue("$zaps coups de lanterne en $minutes minutes", zaps >= 8)
        assertTrue("$salvos salves en $minutes minutes", salvos >= 1)
        assertTrue("$nudges billes décoincées en $minutes minutes", nudges <= minutes)
    }

    @Test
    fun `chaque monde se joue sans coincer la bille, et on passe au suivant`() {
        val names = arrayOf("Crypte", "Sous-bois", "Abysses", "Forge", "Cosmos")
        for (world in 0 until FlTable.WORLDS) {
            var zaps = 0; var nudges = 0; var reached = 0
            for (seed in 1..3) {
                val w = FlWorld(Fl.MIN_TH + seed * 60, out, seed * 11 + world, lives = 99, firstWave = world * 5 + 1)
                assertEquals(world, w.table.world)
                val bot = FlBot(2, seed * 7)
                repeat(120 * 180) {
                    bot.act(w, DT); w.step(DT); w.hitstop = 0f
                    for (b in w.balls) assertTrue("${names[world]} : bille hors de la salle (${b.x}, ${b.y})", b.x > 0f && b.x < Fl.W && b.y > -20f)
                }
                zaps += w.zaps; nudges += w.nudges; reached = max(reached, w.wave)
            }
            println("${names[world]} : lanternes $zaps, décoincées $nudges, vague atteinte $reached en 9 minutes")
            assertTrue("${names[world]} : $nudges billes décoincées en 9 minutes", nudges <= 9)
            assertTrue("${names[world]} : $zaps coups de bumper", zaps >= 3)
        }
        // Passé la cinquième vague, la salle change de monde.
        val w = FlWorld(Fl.MIN_TH, out, 5, lives = 99, firstWave = 5)
        val bot = FlBot(2, 5)
        var t = 0
        while (w.wave < 6 && t < 120 * 600) { bot.act(w, DT); w.step(DT); t++ }
        assertTrue("boss de la Crypte jamais battu en 10 minutes", w.wave >= 6)
        assertEquals(FlTable.FOREST, w.table.world)
    }

    @Test
    fun `deux billes se cognent au lieu de se traverser`() {
        val w = empty()
        val a = FlBall(140f, 200f).also { it.vx = 300f }
        val b = FlBall(220f, 200f).also { it.vx = -300f }
        w.balls.add(a); w.balls.add(b)
        repeat(36) { w.step(DT) }
        assertTrue("les billes se sont traversées : ${a.x}, ${b.x}", a.x < b.x)
        assertTrue("la bille de gauche n'est pas repartie : ${a.vx}", a.vx < -200f)
        assertTrue("la bille de droite n'est pas repartie : ${b.vx}", b.vx > 200f)
        // Le choc ne crée pas d'élan : à peine moins de vitesse qu'avant.
        assertTrue("choc trop fort : ${a.vx}, ${b.vx}", -a.vx <= 300f && b.vx <= 300f)
    }

    @Test
    fun `contre la montre, les vagues s'enchainent dans un seul monde jusqu'a la fin du temps`() {
        val names = arrayOf("Crypte", "Sous-bois", "Abysses", "Forge", "Cosmos")
        for (world in 0 until FlTable.WORLDS) {
            val waves = IntArray(3); val scores = IntArray(3)
            for (seed in 1..3) {
                val w = FlWorld(Fl.MIN_TH + seed * 60, out, seed * 13 + world, trial = world)
                val bot = FlBot(2, seed * 5)
                var t = 0
                while (!w.over && t < 120 * 600) {
                    bot.act(w, DT); w.step(DT); w.hitstop = 0f; t++
                    assertEquals(world, w.table.world)
                    for (i in w.balls.indices) for (j in i + 1 until w.balls.size) {
                        val dx = w.balls[i].x - w.balls[j].x; val dy = w.balls[i].y - w.balls[j].y
                        assertTrue("${names[world]} : deux billes l'une dans l'autre", dx * dx + dy * dy > (2 * Fl.R - 3f) * (2 * Fl.R - 3f))
                    }
                }
                assertTrue("${names[world]} : la partie ne finit pas", w.over)
                assertTrue("${names[world]} : partie de ${t / 120} s", t / 120 >= FlWorld.TRIAL_TIME.toInt() - 60)
                assertEquals(Fl.LIVES, w.lives)
                waves[seed - 1] = w.wave; scores[seed - 1] = w.score
            }
            println("${names[world]} contre la montre : vagues ${waves.toList()}, scores ${scores.toList()}")
        }
        // Sans personne aux batteurs, chaque bille perdue coûte du temps : la partie finit bien avant.
        val w = FlWorld(Fl.MIN_TH, out, 3, trial = FlTable.CRYPT)
        var t = 0
        while (!w.over && t < 120 * 600) { w.step(DT); w.hitstop = 0f; t++ }
        println("contre la montre sans joueur : ${t / 120} s, ${w.drains} billes perdues")
        assertTrue("sans joueur, la partie dure ${t / 120} s", t / 120 < FlWorld.TRIAL_TIME - 30f)
    }

    @Test
    fun `un ennemi arrive a la ligne coute une vie et la vague recule`() {
        // Personne ne joue et la bille est tenue hors jeu : la vague descend jusqu'à la ligne.
        val w = FlWorld(Fl.MIN_TH, out, 2, lives = 2)
        var t = 0
        while (w.breaches == 0 && t < 120 * 120) {
            w.balls.clear(); w.balls.add(FlBall(180f, 20f).also { it.vy = -800f })
            w.step(DT); t++
        }
        assertEquals("la vague n'a jamais atteint la ligne", 1, w.breaches)
        assertEquals(1, w.lives)
        assertTrue("la vague met ${t / 120} s à descendre", t / 120 in 55..85)
        repeat(120) { w.balls.clear(); w.balls.add(FlBall(180f, 20f).also { it.vy = -800f }); w.step(DT) }
        for (f in w.foes) assertTrue("ennemi resté sur la ligne", f.y + f.r < w.table.line - Fl.RETREAT * .8f)
    }

    @Test
    fun `un batteur gele ne repond plus, puis repart`() {
        val w = empty()
        w.curse(FlWorld.FREEZE, 0)
        w.press(0)
        repeat(60) { w.step(DT) }
        assertEquals("le batteur gelé a bougé", Fl.FLIP_REST, w.angle[0], 0f)
        repeat((Fl.FREEZE * 120).toInt()) { w.step(DT) }
        assertEquals("le batteur dégelé n'est pas reparti", -Fl.FLIP_UP, w.angle[0], 1e-4f)
        // L'autre n'a jamais été gêné.
        w.press(1); repeat(30) { w.step(DT) }
        assertTrue(w.angle[1] > Math.PI.toFloat())
    }

    @Test
    fun `un bonus rattrape par un batteur donne deux billes`() {
        // Lâché au-dessus d'un batteur, d'une pente (il la descend) ou du trou du milieu (il dérive) : toujours rattrapé.
        for (x in floatArrayOf(130f, 40f, Fl.W - 40f, FlTable.CENTER, FlTable.CENTER - 9f)) {
            val w = empty()
            w.balls.add(FlBall(180f, 300f))
            w.drop(x, 300f)
            var t = 0
            while (w.caught == 0 && t < 120 * 8) { w.step(DT); t++ }
            assertEquals("bonus lâché en x=$x jamais rattrapé", 1, w.caught)
            assertTrue("pas de bille en plus", w.balls.size >= 2)
        }
    }

    @Test
    fun `la bille abat les ennemis et le porteur lache son bonus`() {
        val w = FlWorld(Fl.MIN_TH, out, 3, lives = 99)
        repeat(260) { w.step(DT) }
        val carrier = w.foes.first { it.kind == FlFoe.CARRIER }
        w.balls.clear()
        w.balls.add(FlBall(carrier.x, carrier.y + 60f).also { it.vy = -600f })
        val before = w.foes.size
        repeat(30) { w.step(DT) }
        assertTrue("aucun ennemi abattu", w.foes.size < before)
        assertTrue("le porteur n'a pas lâché son bonus", w.drops.size == 1 || w.caught == 1)
        assertTrue(w.score > 0)
    }

    /** Une partie qui commence à la vague [wave], arrivée et prête, sans bille en jeu. */
    private fun atWave(wave: Int): FlWorld {
        val w = FlWorld(Fl.MIN_TH, out, 3, lives = 99, firstWave = wave)
        repeat(260) { w.step(DT) }
        w.balls.clear()
        return w
    }

    /** Lance une bille droit vers [f], par en dessous, à la vitesse [v], et laisse passer une demi-seconde. */
    private fun shoot(w: FlWorld, f: FlFoe, v: Float, from: Float = 60f) {
        w.balls.clear()
        w.balls.add(FlBall(f.x, f.y + from).also { it.vy = -v })
        repeat(40) { w.step(DT) }
    }

    @Test
    fun `un batteur raccourci ou ecarte revient a sa place`() {
        val w = empty()
        w.curse(FlWorld.SHRINK, 0)
        w.curse(FlWorld.WIDEN, 1)
        repeat(120) { w.step(DT) }
        assertEquals(Fl.FLIP_SHORT, w.len[0], .01f)
        assertEquals(Fl.FLIP_L, w.len[1], 0f)
        assertEquals("le batteur écarté n'a pas reculé vers le mur", w.table.pivotX[1] + Fl.SPREAD * kotlin.math.cos(Fl.FLIP_REST), w.pivX(1), .01f)
        assertEquals(w.table.pivotX[0], w.pivX(0), 0f)
        repeat((Fl.CURSE * 120).toInt()) { w.step(DT) }
        assertEquals(Fl.FLIP_L, w.len[0], .01f)
        assertEquals(w.table.pivotX[1], w.pivX(1), .01f)
    }

    @Test
    fun `une trappe ouverte avale la bille qui roule sur la pente, puis se referme`() {
        val w = empty()
        w.curse(FlWorld.DIG, 0)
        w.balls.add(FlBall(20f, w.table.slopeTop - 20f))
        var t = 0
        while (w.balls.isNotEmpty() && t < 360) { w.step(DT); t++ }
        assertTrue("la bille n'est pas tombée dans la trappe", w.balls.isEmpty())
        assertTrue("bille sortie de la salle en x=${w.lostX}", w.lostX > 0f && w.lostX < w.table.slopeEndX)
        assertEquals(98, w.lives)
        // La trappe refermée, la pente porte de nouveau la bille jusqu'au batteur.
        repeat((Fl.CURSE * 120).toInt()) { w.balls.clear(); w.balls.add(FlBall(180f, 100f)); w.step(DT) }
        w.balls.clear()
        val b = FlBall(20f, w.table.slopeTop - 20f)
        w.balls.add(b)
        t = 0
        while (t < 600 && b.x < w.table.pivotX[0]) { w.step(DT); t++ }
        assertTrue("la bille n'a pas atteint le batteur", b.x >= w.table.pivotX[0] && w.balls.size == 1)
    }

    @Test
    fun `une bulle encaisse un coup, pas deux`() {
        val w = atWave(1)
        val f = w.foes.first { it.kind == FlFoe.SMALL && it.row == 2 }
        f.shield = true
        shoot(w, f, 600f)
        assertTrue("la bulle n'a pas sauté", !f.shield)
        assertEquals("l'ennemi protégé a été blessé", 1, f.hp)
        shoot(w, f, 600f)
        assertEquals(0, f.hp)
    }

    @Test
    fun `le protecteur donne des bulles et le soigneur soigne`() {
        val guarded = atWave(3)
        repeat(120 * 4) { guarded.balls.clear(); guarded.balls.add(FlBall(180f, 20f)); guarded.step(DT) }
        assertEquals("bulles données en quatre secondes", 2, guarded.foes.count { it.shield })
        val healed = atWave(4)
        val big = healed.foes.first { it.kind == FlFoe.BIG }
        big.hp = 1
        repeat(120 * 8) { healed.balls.clear(); healed.balls.add(FlBall(180f, 20f)); healed.step(DT) }
        assertEquals("le soigneur rend un coup à la fois", 2, big.hp)
        // Touché pendant qu'il charge, il rate son soin ; et un seul coup l'abat.
        val cut = atWave(4)
        val hurt = cut.foes.first { it.kind == FlFoe.BIG }
        val healer = cut.foes.first { it.kind == FlFoe.HEALER }
        hurt.hp = 1
        var t = 0
        while (healer.charge <= 0f && t < 120 * 8) { cut.balls.clear(); cut.balls.add(FlBall(180f, 20f)); cut.step(DT); t++ }
        assertTrue("le soigneur n'a jamais chargé", healer.charge > 0f)
        cut.foes.removeAll { it !== healer && it !== hurt && it.col == healer.col }
        shoot(cut, healer, 700f)
        assertEquals(0, healer.hp)
        assertEquals("soigné malgré le coup", 1, hurt.hp)
    }

    @Test
    fun `la bille de feu traverse les ennemis`() {
        val w = atWave(1)
        val low = w.foes.first { it.col == 0 && it.row == 2 }
        // Sans feu, la bille rebondit sur le premier ennemi et n'en abat qu'un.
        shoot(w, low, 700f)
        assertEquals(1, w.kills)
        val fiery = atWave(1)
        fiery.balls.add(FlBall(180f, 300f))
        fiery.drop(130f, fiery.table.pivotY - 40f, FlWorld.FIRE)
        repeat(120) { fiery.step(DT) }
        assertTrue("bille de feu pas allumée", fiery.fireT > 0f)
        shoot(fiery, fiery.foes.first { it.col == 0 && it.row == 2 }, 700f)
        assertEquals("la bille de feu devait traverser la colonne", 2, fiery.kills)
    }

    @Test
    fun `la barriere du milieu renvoie la bille`() {
        val w = empty()
        w.balls.add(FlBall(180f, 100f))
        w.drop(130f, w.table.pivotY - 40f, FlWorld.WALL)
        repeat(60) { w.step(DT) }
        assertTrue(w.wallT > 0f)
        w.balls.clear()
        val b = FlBall(FlTable.CENTER, w.table.pivotY - 100f)
        w.balls.add(b)
        var top = 9999f
        repeat(240) { w.step(DT); if (b.vy < 0f) top = minOf(top, b.y) }
        assertEquals("bille perdue malgré la barrière", 1, w.balls.size)
        assertTrue("la bille n'est pas remontée au-dessus des batteurs (y=$top)", top < w.table.pivotY - 60f)
    }

    @Test
    fun `le boss est blinde tant que ses orbes vivent, puis sa chute vide la vague`() {
        val w = FlWorld(Fl.MIN_TH, out, 3, firstWave = 5)
        repeat(200) { w.step(DT) }
        val boss = w.foes.first { it.kind == FlFoe.BOSS }
        assertEquals(2, w.orbs)
        shoot(w, boss, 700f, from = 80f)
        assertEquals("le boss blindé a été blessé", boss.maxHp, boss.hp)
        for (f in w.foes) if (f.kind == FlFoe.ORB) f.hp = 0
        repeat(3) { w.step(DT) }
        assertEquals(0, w.orbs)
        var n = 0
        while (boss.hp > 0 && n < 40) { shoot(w, boss, 700f, from = 80f); n++ }
        assertEquals("le boss ne tombe pas", 0, boss.hp)
        repeat(3) { w.step(DT) }
        assertTrue("l'escorte a survécu au boss", w.foes.isEmpty())
        assertEquals("pas de vie gagnée", Fl.LIVES + 1, w.lives)
        assertTrue("le boss n’a pas laissé de bonus", w.drops.isNotEmpty())
    }

    @Test
    fun `la musique ne sature pas, a toutes les intensites`() {
        val chip = FlChip(48000)
        val block = ShortArray(480)
        for (track in 0..7) for (level in 0..3) {
            chip.music(-1); repeat(300) { chip.render(block, block.size) }
            chip.intensity(level); chip.music(track)
            var peak = 0
            repeat(48000 * 180 / block.size) { chip.render(block, block.size); for (v in block) peak = maxOf(peak, abs(v.toInt())) }
            println("Piste $track intensité $level : crête ${peak * 100 / 30000} %")
            assertTrue("Piste $track intensité $level : la musique seule passe dans le limiteur", peak <= 30000 * 85 / 100)
            assertTrue("Piste $track muette", peak > 2000)
        }
    }

    @Test
    fun `la musique suit la partie`() {
        for (seed in 1..3) {
            val w = FlWorld(Fl.MIN_TH, out, seed)
            val bot = FlBot(1, seed * 5)
            val time = FloatArray(4)
            var t = 0
            while (!w.over && t < 120 * 1500) { bot.act(w, DT); w.step(DT); w.hitstop = 0f; time[w.musicLevel] += DT; t++ }
            val total = time.sum()
            println("Partie $seed (${t / 120} s, vague ${w.wave}) : " + time.indices.joinToString("  ") { "$it : ${(time[it] * 100 / total).toInt()} %" })
            assertTrue("partie $seed toujours chargée", time[0] + time[1] > total * .1f)
            assertTrue("partie $seed toujours calme", time[2] + time[3] > total * .1f)
        }
    }

    private companion object { const val DT = 1f / 120f }
}
