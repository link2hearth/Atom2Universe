package com.Atom2Universe.app.games.cosmorun

import com.Atom2Universe.app.games.cosmorun.CosmoRunGame.Entity
import com.Atom2Universe.app.games.cosmorun.CosmoRunGame.EntityType
import com.Atom2Universe.app.games.cosmorun.CosmoRunGame.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Les règles une par une, sur des pistes construites à la main. */
class CosmoRunGameTest {
    private fun newGame(): Pair<CosmoRunGame, MutableList<Event>> {
        val game = CosmoRunGame(Random(1))
        val events = ArrayList<Event>()
        game.onEvent = { e, _ -> events.add(e) }
        game.expressEnabled = false
        game.start()
        game.entities.clear()
        return game to events
    }

    private fun CosmoRunGame.run(seconds: Float) {
        repeat((seconds * 120).toInt()) { update(1f / 120f) }
    }

    private fun power(kind: CosmoRunGame.Power, z: Float) =
        Entity(EntityType.POWER, 1, z, .5f, 0f, 1.05f, kind.ordinal)

    @Test fun aHeadOnShuttleEndsTheRun() {
        val (game, events) = newGame()
        game.entities += Entity(EntityType.WAGON, 1, 8f, 20f)
        game.run(1f)
        assertTrue(Event.CRASH in events)
        assertTrue(game.isGameOver)
        assertFalse(game.caught)
    }

    @Test fun theBubbleTakesOneHitAndPushesThePlayerAside() {
        val (game, events) = newGame()
        game.entities += power(CosmoRunGame.Power.SHIELD, 4f)
        game.entities += Entity(EntityType.WAGON, 1, 14f, 30f)
        game.run(2f)
        assertTrue(Event.SHIELD_BREAK in events)
        assertFalse("la bulle a encaissé le choc", game.isGameOver)
        assertFalse(game.shield)
        assertTrue("poussé hors de la navette", game.laneTarget != 1)
    }

    @Test fun scrapingAShuttleStumblesAndASecondTimeIsCaught() {
        val (game, events) = newGame()
        game.entities += Entity(EntityType.WAGON, 2, -8f, 200f)
        game.moveRight()
        game.run(.6f)
        assertEquals(listOf(Event.STUMBLE), events.filter { it == Event.STUMBLE || it == Event.CRASH || it == Event.CAUGHT })
        assertEquals("renvoyé sur sa voie", 1, game.laneTarget)
        assertTrue(game.wardenTime > 0f)
        game.run(1f)
        game.moveRight()
        game.run(.6f)
        assertTrue(Event.CAUGHT in events)
        assertTrue(game.isGameOver && game.caught)
    }

    @Test fun theWardenLeavesAfterAWhile() {
        val (game, events) = newGame()
        game.entities += Entity(EntityType.WAGON, 2, -8f, 400f)
        game.moveRight()
        game.run(CosmoRunGame.WARDEN_TIME + 1f)
        assertEquals(0f, game.wardenTime, 0f)
        game.moveRight()
        game.run(.6f)
        assertFalse("un nouvel accrochage, longtemps après, ne termine pas la course", game.isGameOver)
        assertEquals(2, events.count { it == Event.STUMBLE })
    }

    @Test fun hurdlesAreJumpedAndGatesAreSlidUnder() {
        val (game, events) = newGame()
        game.entities += Entity(EntityType.LOW, 1, 9f, .5f)
        game.run(.42f); game.jump(); game.run(1f)
        game.entities += Entity(EntityType.HIGH, 1, 9f, .4f)
        game.run(.45f); game.slide(); game.run(1f)
        assertFalse("$events", game.isGameOver)
        assertFalse(Event.STUMBLE in events)
    }

    @Test fun runningIntoAHurdleOrAGateEndsTheRun() {
        for (type in arrayOf(EntityType.LOW, EntityType.HIGH)) {
            val (game, events) = newGame()
            game.entities += Entity(type, 1, 9f, .5f)
            game.run(1f)
            assertTrue("$type", Event.CRASH in events)
        }
    }

    @Test fun aRampLeadsOntoTheRoof() {
        val (game, _) = newGame()
        game.entities += Entity(EntityType.RAMP, 1, 6f, 7f)
        game.entities += Entity(EntityType.WAGON, 1, 13f, 30f)
        game.run(1.2f)
        assertFalse(game.isGameOver)
        assertTrue(game.onRoof)
        assertEquals(CosmoRunGame.WAGON_HEIGHT, game.playerY, .01f)
    }

    @Test fun theJetpackFliesOverEverythingAndLandsSafely() {
        val (game, events) = newGame()
        game.entities += power(CosmoRunGame.Power.JETPACK, 4f)
        for (i in 0 until 12) game.entities += Entity(EntityType.WAGON, 1, 30f + i * 20f, 12f)
        game.run(3f)
        assertTrue(game.flying)
        assertTrue("on vole haut", game.playerY > 5f)
        assertTrue("des atomes attendent en l'air", game.atomsCollected > 5)
        // Jusqu'à l'atterrissage : pendant tout le vol et la descente, rien ne touche le joueur.
        var steps = 0
        while ((game.flying || game.landing) && steps++ < 120 * 20) game.update(1f / 120f)
        assertFalse(game.flying || game.landing)
        assertTrue(game.grounded)
        assertFalse("$events", game.isGameOver)
        assertTrue("un instant de répit après l'atterrissage", game.invincibleTime > .5f)
    }

    @Test fun superBootsReachTheRoofs() {
        val (game, _) = newGame()
        game.entities += power(CosmoRunGame.Power.BOOTS, 4f)
        game.entities += Entity(EntityType.WAGON, 1, 24f, 40f)
        game.run(.9f); game.jump(); game.run(1.3f)
        assertFalse(game.isGameOver)
        assertTrue(game.onRoof)
    }

    @Test fun aLongRunWithRandomSwipesNeverBreaks() {
        // Fumée : des gestes au hasard pendant dix minutes de jeu, relances comprises. Rien ne doit lever
        // d'exception, et la piste doit toujours exister devant le joueur.
        val game = CosmoRunGame(Random(5))
        val random = Random(9)
        game.start()
        var farthest = 0f
        repeat(120 * 600) {
            if (game.isGameOver) game.start()
            when (random.nextInt(90)) { 0 -> game.moveLeft(); 1 -> game.moveRight(); 2, 3 -> game.jump(); 4 -> game.slide() }
            game.update(1f / 120f)
            farthest = maxOf(farthest, game.distance)
            assertTrue(game.entities.size < 400)
        }
        assertTrue("au moins un passage au-delà de 300 m : $farthest", farthest > 300f)
    }
}
