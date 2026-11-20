package com.Atom2Universe.app.games.jackpot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Garde-fous de Jackpot : les billes arrivent toujours, la partie finit, bien jouer paie. */
class JackpotTest {

    private val out = object : JpOut {
        override fun sfx(s: JpSfx) {}
        override fun text(t: JpText, vararg args: Any) = t.name + args.joinToString(" ", " ")
    }

    private fun play(skill: Int, seed: Int, limit: Float = 3600f): JpWorld {
        val w = JpWorld(600, out, seed)
        val bot = JpBot(skill)
        while (!w.over && w.time < limit) { bot.act(w, DT); w.step(DT) }
        return w
    }

    /** Joue jusqu'à avoir [n] tirages en réserve, en suivant le clou doré. */
    private fun earnSpins(w: JpWorld, n: Int) {
        while (w.spins < n && w.time < 300f) {
            if (w.goldId >= 0) w.aim(0, w.pegX[w.goldId])
            w.step(DT)
        }
        assertTrue("seulement ${w.spins} tirages après ${w.time} s", w.spins >= n)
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
            repeat(120 * 120) {
                w.aim(0, col * Jp.COLW + Jp.COLW / 2f)
                for (c in 0 until Jp.COLS) if (w.mult[c] > 1) { hits[c] += w.mult[c] - 1; w.mult[c] = 1 }
                w.step(DT)
            }
            assertEquals("arrivées ${hits.joinToString()} en visant $col", col, hits.indices.maxByOrNull { hits[it] })
        }
    }

    @Test
    fun `sans coup de manette le stock ne remonte pas`() {
        val w = JpWorld(600, out, 3)
        while (!w.over && w.time < 600f) w.step(DT)
        assertEquals(0, w.stock)
        assertEquals(0, w.pulls); assertEquals(0, w.totalWon)
        // La partie ne s'arrête pas tant qu'il reste un tirage à jouer ou des billes à reprendre.
        assertEquals(w.spins == 0 && w.refund == 0, w.over)
        assertEquals(w.refund > 0, w.canCash)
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
    fun `un coup de manette coute un tirage et garde les colonnes bloquees`() {
        val w = JpWorld(600, out, 21)
        // Rien à bloquer ni à encaisser tant qu'on n'a pas tiré.
        w.toggleLock(0); assertFalse(w.locked[0]); assertFalse(w.canCash); assertFalse(w.canPull)
        earnSpins(w, 3)
        var spins = w.spins
        w.pull()
        assertEquals(spins - 1, w.spins)
        while (w.slot == JpWorld.Slot.SPIN) w.step(DT)
        val kept = IntArray(Jp.ROWS) { w.symbolAt(1, it) } + IntArray(Jp.ROWS) { w.symbolAt(3, it) }
        w.toggleLock(1); w.toggleLock(3)
        repeat(2) {
            earnSpins(w, 1)
            spins = w.spins
            w.pull()
            assertEquals(spins - 1, w.spins)
            while (w.slot == JpWorld.Slot.SPIN) w.step(DT)
        }
        assertEquals(3, w.pulls)
        for (r in 0 until Jp.ROWS) { assertEquals(kept[r], w.symbolAt(1, r)); assertEquals(kept[Jp.ROWS + r], w.symbolAt(3, r)) }
        // Tout bloquer : la manette ne fait rien et ne coûte rien.
        earnSpins(w, 1)
        for (c in 0 until Jp.COLS) if (!w.locked[c]) w.toggleLock(c)
        val before = w.spins
        w.pull()
        assertEquals(before, w.spins); assertEquals(JpWorld.Slot.REST, w.slot)
    }

    @Test
    fun `encaisser paie ce qui est affiche et remet tout a zero`() {
        // On tire jusqu'à ce qu'un tirage vaille quelque chose : avec assez d'essais, cela arrive toujours.
        var w = JpWorld(600, out, 40)
        var seed = 40
        while (true) {
            earnSpins(w, 1)
            w.pull()
            while (w.slot == JpWorld.Slot.SPIN) w.step(DT)
            w.step(DT)
            if (w.canCash) break
            if (w.time > 250f) w = JpWorld(600, out, ++seed)
        }
        val expected = w.potential; val won = w.totalWon; val score = w.score; val lines = w.lines
        w.cash()
        assertEquals(JpWorld.Slot.PAY, w.slot)
        while (w.slot == JpWorld.Slot.PAY) w.step(DT)
        assertEquals(expected, w.totalWon - won)
        assertTrue(w.score - score >= expected * Jp.PTS_BALL)
        assertTrue(w.lines > lines)
        assertTrue(w.spent); assertFalse(w.canCash)
        assertFalse(w.locked.any { it })
        assertTrue(w.mult.all { it == 1 })
        assertEquals(expected, w.biggest)
    }

    @Test
    fun `le clou dore donne des tirages et revient ailleurs`() {
        val w = JpWorld(600, out, 9)
        repeat(240) { w.step(DT) }
        assertTrue(w.goldId >= 0)
        assertTrue("clou doré trop haut, trop facile", w.pegCy[w.goldId] >= Jp.PEG_TOP + Jp.GEM_TOP)
        earnSpins(w, 4)
        assertTrue(w.golds >= 2)
        // Jamais plus d'un clou doré à la fois, ni trop de bonus.
        repeat(120 * 60) {
            w.step(DT)
            assertTrue(w.pegKind.count { it == Jp.K_GOLD } <= 1)
            assertTrue(w.pegKind.count { it > Jp.K_GOLD } <= Jp.BONUS_MAX)
        }
    }

    @Test
    fun `la jauge donne un tirage toutes les dix billes arrivees en bas`() {
        val w = JpWorld(600, out, 14)
        while (w.landed < 35 && w.time < 200f) w.step(DT)
        assertTrue(w.landed >= 35)
        assertEquals(w.landed / Jp.GAUGE, w.refills)
        assertEquals(w.landed % Jp.GAUGE, w.gauge)
        assertTrue(w.spins >= w.refills)
        // Un seul lanceur, du début à la fin.
        assertEquals(1, w.droppers.size)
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
    fun `les billes gachees sont rendues a l encaissement`() {
        val w = JpWorld(600, out, 6)
        w.tick = Jp.TICK_FAST
        assertFalse(w.canCash)
        // Toutes les colonnes au maximum : chaque bille qui arrive est mise de côté.
        w.mult.fill(Jp.MULT_MAX)
        while (w.landed < 6 && w.time < 20f) { w.mult.fill(Jp.MULT_MAX); w.step(DT) }
        w.feeding = false
        while (w.balls.isNotEmpty()) { w.mult.fill(Jp.MULT_MAX); w.step(DT) }
        assertEquals(w.landed, w.refund)
        // Rien ne s'aligne (aucun tirage n'a été joué), et pourtant on peut encaisser.
        assertTrue(w.spent); assertTrue(w.canCash)
        val stock = w.stock; val due = w.refund; val score = w.score
        w.cash()
        while (w.slot == JpWorld.Slot.PAY) w.step(DT)
        assertEquals(stock + due, w.stock)
        assertEquals(0, w.refund); assertEquals(due, w.refunded)
        assertTrue(w.mult.all { it == 1 }); assertFalse(w.canCash)
        // Reprendre ses billes ne rapporte pas de points.
        assertEquals(score, w.score)
    }

    @Test
    fun `une partie gardee se reprend telle quelle`() {
        val a = play(1, 4, 90f)
        // On laisse retomber les billes et finir les rouleaux : plus rien n'est en l'air.
        a.feeding = false
        while (a.balls.isNotEmpty() || a.slot != JpWorld.Slot.REST || a.feverOn) a.step(DT)
        a.tick = .7f
        val data = a.save()
        val b = JpWorld(600, out, 99)
        assertTrue(b.load(data))
        assertEquals(a.stock, b.stock); assertEquals(a.score, b.score); assertEquals(a.lines, b.lines)
        assertEquals(a.spins, b.spins); assertEquals(a.gauge, b.gauge); assertEquals(a.refund, b.refund)
        assertEquals(a.spent, b.spent); assertEquals(a.doubleNext, b.doubleNext); assertEquals(a.feeding, b.feeding)
        assertEquals(a.tick, b.tick, 1e-3f); assertEquals(a.time, b.time, .11f)
        for (c in 0 until Jp.COLS) {
            assertEquals(a.mult[c], b.mult[c]); assertEquals(a.locked[c], b.locked[c])
            for (r in 0 until Jp.ROWS) assertEquals(a.symbolAt(c, r), b.symbolAt(c, r))
        }
        assertEquals(a.canCash, b.canCash); assertEquals(a.canPull, b.canPull)
        // La partie reprise se garde à l'identique, et continue de se jouer.
        assertEquals(data, b.save())
        b.feeding = true
        val bot = JpBot(1)
        repeat(120 * 20) { bot.act(b, DT); b.step(DT) }
        assertTrue(b.dropped > a.dropped)
        // Un texte qui n'est pas une partie est refusé sans rien abîmer.
        val c = JpWorld(600, out, 5)
        assertFalse(c.load("")); assertFalse(c.load("bonjour")); assertFalse(c.load("1,2,3")); assertFalse(c.load(data.replaceFirst("1,", "9,")))
        assertEquals(Jp.START_STOCK, c.stock)
    }

    @Test
    fun `garder la partie en plein paiement verse tout ce qui etait du`() {
        var seed = 30
        while (true) {
            val a = JpWorld(600, out, seed++)
            val bot = JpBot(1)
            while (a.time < 120f && !(a.slot == JpWorld.Slot.PAY && a.wins.isNotEmpty() && a.payIndex < 0)) { bot.act(a, DT); a.step(DT) }
            if (a.slot != JpWorld.Slot.PAY) continue
            // Rien n'est encore versé : tout le paiement est à venir.
            val due = a.wins.sumOf { it.gain }
            val flying = if (a.feverOn) 0 else a.balls.size
            val b = JpWorld(600, out, 1)
            assertTrue(b.load(a.save()))
            assertEquals(a.stock + flying + due, b.stock)
            assertEquals(a.score + due * Jp.PTS_BALL, b.score)
            assertEquals(a.lines + a.wins.size, b.lines)
            assertTrue(b.spent); assertTrue(b.mult.all { it == 1 }); assertFalse(b.locked.any { it })
            assertEquals(JpWorld.Slot.REST, b.slot)
            // Garder la partie ne l'a pas touchée : le paiement suit son cours.
            assertEquals(JpWorld.Slot.PAY, a.slot)
            return
        }
    }

    @Test
    fun `la reglette de cadence`() {
        assertEquals(Jp.TICK_SLOW, Jp.tickOf(0f), 1e-3f)
        assertEquals(Jp.TICK_FAST, Jp.tickOf(1f), 1e-3f)
        for (i in 0..10) assertEquals(i / 10f, Jp.sliderOf(Jp.tickOf(i / 10f)), 1e-3f)
    }

    private companion object { const val DT = 1f / 120f }
}
