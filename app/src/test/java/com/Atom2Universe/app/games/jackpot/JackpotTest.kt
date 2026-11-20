package com.Atom2Universe.app.games.jackpot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Garde-fous de Jackpot : les billes arrivent toujours, les rouleaux paient ce qu'ils doivent, la partie se reprend. */
class JackpotTest {

    private val out = object : JpOut {
        override fun sfx(s: JpSfx) {}
        override fun text(t: JpText, vararg args: Any) = t.name + args.joinToString(" ", " ")
    }

    private fun play(skill: Int, seed: Int, limit: Float): JpWorld {
        val w = JpWorld(600, out, seed)
        val bot = JpBot(skill)
        while (!w.over && w.time < limit) { bot.act(w, DT); w.step(DT) }
        return w
    }

    @Test
    fun `aucune bille ne reste coincee`() {
        for (height in intArrayOf(Jp.MIN_H, 600, Jp.MAX_H)) {
            val w = JpWorld(height, out, 5, demo = true)
            w.tick = Jp.TICK_FAST
            var oldest = 0f; var most = 0
            repeat(120 * 90) { i ->
                // Le lanceur balaie toute la largeur, bords compris.
                w.aim(0, 10f + (i % 2400) / 2400f * (Jp.W - 20f))
                w.step(DT)
                for (b in w.balls) oldest = maxOf(oldest, b.age)
                most = maxOf(most, w.balls.size)
            }
            assertTrue("bille en l'air depuis $oldest s (hauteur $height)", oldest < 12f)
            assertTrue("$most billes en l'air (hauteur $height)", most <= JpWorld.BALLS_MAX)
        }
    }

    @Test
    fun `viser une colonne y envoie le plus de billes`() {
        for (col in 0 until Jp.COLS) {
            val w = JpWorld(600, out, 11 + col, demo = true)
            val hits = IntArray(Jp.COLS)
            w.tick = .5f
            repeat(120 * 300) {
                w.aim(0, col * Jp.COLW + Jp.COLW / 2f)
                for (c in 0 until Jp.COLS) if (w.mult[c] > 1) { hits[c] += w.mult[c] - 1; w.mult[c] = 1 }
                w.step(DT)
            }
            assertEquals("arrivées ${hits.joinToString()} en visant $col", col, hits.indices.maxByOrNull { hits[it] })
        }
    }

    @Test
    fun `les rouleaux tournent tout seuls et paient aussitot`() {
        val w = JpWorld(600, out, 3)
        val bot = JpBot(1)
        var was = w.slot
        var stock = 0; var score = 0; var lines = 0; var won = 0; var dropped = 0
        var tirages = 0; var paid = 0
        while (w.time < 240f && !w.over) {
            stock = w.stock; score = w.score; lines = w.lines; won = w.totalWon; dropped = w.dropped
            val green = w.bonuses; val gold = w.golds; val bumps = w.bumps
            bot.act(w, DT); w.step(DT)
            if (w.slot == JpWorld.Slot.SHOW && was == JpWorld.Slot.SPIN) {
                tirages++
                val gain = w.lastGain
                assertEquals(gain, w.wins.sumOf { it.gain })
                assertEquals(gain, w.totalWon - won)
                assertEquals(w.wins.size, w.lines - lines)
                // Rien d'autre n'a bougé le compteur pendant ce pas : il a pris le gain, rien de plus.
                // (Pendant une fièvre les billes lancées sont offertes : le compte ne se fait pas pareil, on le saute.)
                if (w.bonuses == green && w.golds == gold && w.bumps == bumps && !w.feverOn) {
                    assertEquals(stock + gain - (w.dropped - dropped), w.stock)
                    assertEquals(score + gain * Jp.PTS_BALL, w.score)
                }
                if (gain > 0) {
                    paid++
                    // Une colonne qui vient de payer repart de un ; il faut trois cases pour gagner, deux pour les cerises côte à côte.
                    for (c in 0 until Jp.COLS) for (r in 0 until Jp.ROWS) if (w.winCell[c * Jp.ROWS + r]) assertEquals(1, w.mult[c])
                    assertTrue(w.winCell.count { it } >= 2)
                    for (win in w.wins) assertTrue(win.len >= (if (win.symbol == Jp.CHERRY && win.dr == 0) 2 else 3) && win.gain >= 1)
                } else assertTrue(w.wins.isEmpty())
            }
            was = w.slot
        }
        assertTrue("seulement $tirages tirages en quatre minutes", tirages >= 40)
        assertEquals(tirages, w.pulls - if (w.slot == JpWorld.Slot.SPIN) 1 else 0)
        // Environ trois tirages sur dix ne paient rien : ni presque tous, ni presque aucun.
        assertTrue("$paid tirages gagnants sur $tirages", paid * 100 / tirages in 50..85)
    }

    @Test
    fun `les clous dores valent un, deux ou trois tirages selon leur etage`() {
        val w = JpWorld(600, out, 9)
        w.feeding = false
        val seen = BooleanArray(3)
        repeat(120 * 30) {
            w.step(DT)
            val count = IntArray(3)
            for (id in 0 until w.pegCount) {
                if (w.pegKind[id] != Jp.K_GOLD) continue
                // Un clou doré donne ce que vaut son étage, et n'est jamais tout en haut du plateau.
                assertEquals(w.floorOf(id) + 1, w.pegPower[id])
                assertTrue(w.pegCy[id] >= Jp.PEG_TOP + Jp.GEM_TOP)
                count[w.pegPower[id] - 1]++; seen[w.pegPower[id] - 1] = true
            }
            for (f in 0 until 3) assertTrue(count[f] <= Jp.GOLD_COUNTS[f])
            assertTrue(w.pegKind.count { it > Jp.K_GOLD } <= Jp.BONUS_MAX)
        }
        assertTrue("étages vus : ${seen.joinToString()}", seen.all { it })
        // Plus un clou doré est bas, plus son étage est haut en numéro.
        val low = (0 until w.pegCount).maxByOrNull { w.pegCy[it] }!!; val high = (0 until w.pegCount).minByOrNull { w.pegCy[it] }!!
        assertEquals(2, w.floorOf(low)); assertEquals(0, w.floorOf(high))
    }

    @Test
    fun `toucher un clou dore donne ses tirages`() {
        val w = JpWorld(600, out, 17)
        w.tick = Jp.TICK_FAST
        var owed = 0; var golds = 0
        while (w.golds < 6 && w.time < 240f) {
            // On vise le clou doré le plus haut, et on relève ce que vaut chaque clou touché.
            var target = -1
            val before = IntArray(w.pegCount) { if (w.pegKind[it] == Jp.K_GOLD) w.pegPower[it] else 0 }
            for (id in 0 until w.pegCount) if (before[id] > 0 && (target < 0 || w.pegCy[id] < w.pegCy[target])) target = id
            if (target >= 0) w.aim(0, w.pegX[target])
            w.step(DT)
            if (w.golds > golds) for (id in 0 until w.pegCount) if (before[id] > 0 && w.pegKind[id] != Jp.K_GOLD && w.pegLife[id] > 0f) owed += before[id]
            golds = w.golds
        }
        assertTrue("seulement ${w.golds} clous dorés touchés", w.golds >= 6)
        // Tous les tirages gagnés ont été joués, tournent, ou attendent leur tour.
        assertEquals(owed, w.pulls + w.spins)
    }

    @Test
    fun `un bumper charge crache ses billes sous le doigt`() {
        val w = JpWorld(600, out, 2, demo = true)
        w.tick = Jp.TICK_FAST
        // Rien à déclencher tant qu'aucun n'est chargé.
        assertFalse(w.tapBumper(w.bumpX[0], w.bumpY[0]))
        while (!w.bumpReady(0) && w.time < 240f) { w.aim(0, w.bumpX[0]); w.step(DT) }
        assertTrue("charge ${w.bumpCharge[0]} après ${w.time} s", w.bumpReady(0))
        assertEquals(Jp.BUMP_CHARGE, w.bumpCharge[0])
        // Un doigt posé loin de lui ne le déclenche pas ; dessus, si.
        assertFalse(w.tapBumper(w.bumpX[0], w.bumpY[0] + 3 * Jp.BUMP_TOUCH))
        val balls = w.balls.size; val score = w.score
        assertTrue(w.tapBumper(w.bumpX[0] + 6f, w.bumpY[0] - 6f))
        assertEquals(balls + Jp.BUMP_BALLS, w.balls.size)
        assertEquals(0, w.bumpCharge[0]); assertEquals(1, w.bursts)
        assertEquals(score + Jp.PTS_BURST, w.score)
        assertFalse(w.tapBumper(w.bumpX[0], w.bumpY[0]))
    }

    @Test
    fun `distribution coupee, le doigt fait tomber les billes`() {
        val w = JpWorld(600, out, 2)
        w.tick = 1f; w.feeding = false
        repeat(600) { w.step(DT) }
        assertEquals(0, w.dropped)
        // Un appui : une bille tout de suite. Rester appuyé : les suivantes à la cadence réglée.
        w.press(); w.step(DT)
        assertEquals(1, w.dropped)
        repeat(239) { w.step(DT) }
        assertTrue("${w.dropped} billes en deux secondes", w.dropped in 2..3)
        // Relâcher : plus rien ne tombe.
        val n = w.dropped
        w.release(); repeat(600) { w.step(DT) }
        assertEquals(n, w.dropped)
        // Des appuis très rapprochés ne dépassent pas la cadence la plus rapide.
        repeat(120) { w.press(); w.step(DT); w.release() }
        assertTrue("${w.dropped - n} billes en une seconde", w.dropped - n <= 4)
        // Distribution remise : le doigt ne change plus rien.
        w.feeding = true
        val m = w.dropped
        repeat(360) { w.step(DT) }
        assertTrue(w.dropped - m in 2..4)
    }

    @Test
    fun `une bille est toujours consommee et la partie finit a sec`() {
        val w = JpWorld(600, out, 6)
        w.tick = Jp.TICK_FAST
        // Toutes les colonnes au maximum : les billes qui arrivent en bas sont perdues, rien ne revient.
        while (w.pulls == 0 && w.landed < 12 && w.time < 30f) {
            w.mult.fill(Jp.MULT_MAX); w.step(DT)
            if (w.bonuses == 0 && w.bursts == 0) assertEquals(Jp.START_STOCK - w.dropped, w.stock)
        }
        // À sec et sans tirage, la partie est finie.
        val b = JpWorld(600, out, 1)
        assertTrue(b.load(save(stock = 0, spins = 0)))
        b.step(DT)
        assertTrue(b.over)
        // Avec un tirage en réserve, elle continue : les rouleaux vont le jouer.
        val c = JpWorld(600, out, 1)
        assertTrue(c.load(save(stock = 0, spins = 1)))
        repeat(60) { c.step(DT) }
        assertFalse(c.over); assertEquals(1, c.pulls)
    }

    @Test
    fun `les clous speciaux paraissent loin du lanceur`() {
        val w = JpWorld(600, out, 4)
        w.feeding = false
        val seen = BooleanArray(w.pegCount)
        var count = 0
        for (x in floatArrayOf(40f, 180f, 320f)) {
            w.aim(0, x)
            // Le temps que le lanceur arrive et que les clous d'avant s'éteignent.
            repeat(120 * 20) { w.step(DT) }
            seen.fill(true)
            repeat(120 * 60) {
                w.step(DT)
                for (id in 0 until w.pegCount) {
                    val on = w.pegKind[id] != Jp.K_NONE
                    if (on && !seen[id]) { count++; assertTrue("clou à ${w.pegX[id]} pour un lanceur à $x", kotlin.math.abs(w.pegX[id] - x) >= Jp.GEM_AWAY - 30f) }
                    seen[id] = on
                }
            }
        }
        assertTrue("$count clous parus", count > 20)
    }

    @Test
    fun `sans viser la partie ne dure pas`() {
        for (seed in 1..5) {
            val w = JpWorld(600, out, seed)
            val bot = JpBot(0)
            while (!w.over && w.time < 300f) { bot.act(w, DT); w.step(DT) }
            assertTrue("encore en vie après ${w.time} s (graine $seed)", w.over)
            val v = JpWorld(600, out, seed)
            val aimer = JpBot(1)
            while (!v.over && v.time < 300f) { aimer.act(v, DT); v.step(DT) }
            assertFalse("le joueur qui vise a perdu en ${v.time} s (graine $seed)", v.over)
        }
    }

    /** Une partie gardée, écrite à la main : un monde neuf dont on change le stock et les tirages. */
    private fun save(stock: Int, spins: Int): String {
        val v = JpWorld(600, out, 1).save().split(',').toMutableList()
        v[1] = stock.toString(); v[5] = spins.toString()
        return v.joinToString(",")
    }

    @Test
    fun `bien jouer rapporte plus`() {
        var naive = 0; var good = 0
        for (seed in 1..8) {
            // Cinq minutes de jeu chacun : rien ne met fin à la partie tant qu'il reste des billes.
            naive += play(0, seed, 300f).score; good += play(1, seed, 300f).score
        }
        assertTrue("distrait ${naive / 8} points, ordinaire ${good / 8} points", good > naive * 1.3f)
    }

    @Test
    fun `une partie gardee se reprend telle quelle`() {
        val a = play(2, 4, 90f)
        // On laisse retomber les billes et finir les rouleaux : plus rien n'est en l'air.
        a.feeding = false
        while (a.balls.isNotEmpty() || a.slot != JpWorld.Slot.REST || a.feverOn || a.spins > 0) a.step(DT)
        a.tick = .7f
        val data = a.save()
        assertEquals(JpWorld.SAVE_SIZE, data.split(',').size)
        val b = JpWorld(600, out, 99)
        assertTrue(b.load(data))
        assertEquals(a.stock, b.stock); assertEquals(a.score, b.score); assertEquals(a.lines, b.lines)
        assertEquals(a.spins, b.spins)
        assertEquals(a.doubleNext, b.doubleNext); assertEquals(a.feeding, b.feeding)
        assertEquals(a.tick, b.tick, 1e-3f); assertEquals(a.time, b.time, .11f)
        for (c in 0 until Jp.COLS) {
            assertEquals(a.mult[c], b.mult[c])
            for (r in 0 until Jp.ROWS) assertEquals(a.symbolAt(c, r), b.symbolAt(c, r))
        }
        for (i in a.bumpCharge.indices) assertEquals(a.bumpCharge[i], b.bumpCharge[i])
        // La partie reprise se garde à l'identique, et continue de se jouer.
        assertEquals(data, b.save())
        b.feeding = true
        val bot = JpBot(1)
        repeat(120 * 20) { bot.act(b, DT); b.step(DT) }
        assertTrue(b.dropped > a.dropped)
        // Un texte qui n'est pas une partie est refusé sans rien abîmer.
        val c = JpWorld(600, out, 5)
        assertFalse(c.load("")); assertFalse(c.load("bonjour")); assertFalse(c.load("1,2,3")); assertFalse(c.load("9" + data.substring(data.indexOf(','))))
        assertEquals(Jp.START_STOCK, c.stock)
    }

    @Test
    fun `garder la partie rend le tirage en train de tourner et les billes en l air`() {
        val a = JpWorld(600, out, 12)
        val bot = JpBot(1)
        while (a.time < 240f && !(a.slot == JpWorld.Slot.SPIN && a.balls.isNotEmpty() && !a.feverOn)) { bot.act(a, DT); a.step(DT) }
        assertEquals(JpWorld.Slot.SPIN, a.slot)
        val b = JpWorld(600, out, 1)
        assertTrue(b.load(a.save()))
        assertEquals(a.spins + 1, b.spins)
        assertEquals(a.stock + a.balls.size, b.stock)
        assertEquals(JpWorld.Slot.REST, b.slot)
        // Garder la partie ne l'a pas touchée : les rouleaux tournent toujours.
        assertEquals(JpWorld.Slot.SPIN, a.slot)
    }

    @Test
    fun `la reglette de cadence`() {
        assertEquals(Jp.TICK_SLOW, Jp.tickOf(0f), 1e-3f)
        assertEquals(Jp.TICK_FAST, Jp.tickOf(1f), 1e-3f)
        for (i in 0..10) assertEquals(i / 10f, Jp.sliderOf(Jp.tickOf(i / 10f)), 1e-3f)
    }

    private companion object { const val DT = 1f / 120f }
}
