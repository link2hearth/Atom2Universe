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
        game.shortcutEnabled = false
        game.start()
        game.entities.clear()
        return game to events
    }

    private fun CosmoRunGame.runUntil(metres: Float) {
        var steps = 0
        while (distance < metres && isRunning && steps++ < 120 * 60) update(1f / 120f)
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

    @Test fun aSecondJumpInTheAirGoesHigherAndOnlyOnce() {
        val (game, events) = newGame()
        game.jump()
        var single = 0f
        repeat(40) { game.update(1f / 120f); single = maxOf(single, game.playerY) }
        game.jump()
        game.jump()   // un troisième saut n'existe pas : celui-ci attend le sol
        var double = 0f
        var steps = 0
        while (!game.grounded && steps++ < 600) { game.update(1f / 120f); double = maxOf(double, game.playerY) }
        assertEquals(1, events.count { it == Event.AIR_JUMP })
        assertTrue("le double saut monte plus haut : $single puis $double", double > single + .8f)
        assertTrue("assez pour le dos d'une chenille", double > CosmoRunGame.WAGON_HEIGHT)
        // Une fois au sol, le double saut est de nouveau là.
        game.run(.3f); game.jump(); game.run(.2f); game.jump()
        assertEquals(2, events.count { it == Event.AIR_JUMP })
    }

    @Test fun aDoubleJumpLandsOnACaterpillarsBack() {
        val (game, _) = newGame()
        game.entities += Entity(EntityType.WAGON, 1, 12f, 40f)
        game.run(.2f); game.jump(); game.run(.32f); game.jump()
        var steps = 0
        while (!game.grounded && steps++ < 600) game.update(1f / 120f)
        assertFalse(game.isGameOver)
        assertTrue(game.onRoof)
    }

    @Test fun theShortcutOpensOnlyAtItsTwoGaps() {
        val (game, events) = newGame()
        game.moveRight(); game.moveRight()
        assertEquals("sans raccourci, pas de quatrième voie", 2, game.laneTarget)
        game.placeShortcut(1, 30f, 38f, 120f, 132f)
        game.moveRight()
        assertEquals("la haie est fermée avant l'entrée", 2, game.laneTarget)
        game.runUntil(32f); game.moveRight()
        assertEquals(3, game.laneTarget)
        assertTrue(Event.SHORTCUT in events && game.inShortcut)
        game.moveRight()
        assertEquals("rien au-delà", 3, game.laneTarget)
        game.runUntil(70f); game.moveLeft()
        assertEquals("la haie est fermée entre les deux ouvertures", 3, game.laneTarget)
        game.runUntil(124f); game.moveLeft()
        assertEquals(2, game.laneTarget)
        game.run(1f)
        assertFalse("$events", game.isGameOver)
    }

    @Test fun missingTheWayOutOfTheShortcutEndsTheRun() {
        val (game, events) = newGame()
        game.moveRight(); game.moveRight()
        game.placeShortcut(1, 10f, 20f, 60f, 70f)
        game.runUntil(12f); game.moveRight()
        game.runUntil(90f)
        assertTrue(Event.CRASH in events)
        assertEquals(EntityType.WALL, game.crashType)
    }

    @Test fun theShortcutIsEmptyAndItsGapsOpenOntoAFreeLane() {
        // La piste telle qu'elle est posée, sur 6 km : à chaque raccourci, la voie d'à côté est libre devant
        // les deux ouvertures (et un peu après la sortie), et le raccourci ne contient que sa plante du bout.
        val game = CosmoRunGame(Random(4))
        game.ghost = true
        game.start()
        val seen = HashSet<CosmoRunGame.Shortcut>()
        var exitsChecked = 0
        var steps = 0
        while (game.distance < 6000f && steps++ < 120 * 600) {
            game.update(1f / 120f)
            if (steps % 6 != 0) continue
            val sc = game.shortcut ?: continue
            seen += sc
            val beside = if (sc.side < 0) 0 else CosmoRunGame.NUM_LANES - 1
            // Une demi-rangée de marge de chaque côté (la piste en laisse une entière).
            val row = CosmoRunGame.baseSpeed(game.distance) * CosmoRunPatterns.ROW_TIME * .5f
            for (e in game.entities) {
                if (e.dead) continue
                val from = game.distance + e.z; val to = from + e.length
                if (e.lane == sc.lane) assertEquals("le raccourci est vide", EntityType.WALL, e.type)
                if (e.lane != beside || !e.type.blocking) continue
                assertFalse("${e.source} devant l'entrée", to > sc.from - row && from < sc.entryEnd + row)
                assertFalse("${e.source} devant la sortie", to > sc.exitFrom - row && from < sc.to + 3f * row)
            }
            if (sc.to < Float.MAX_VALUE && game.distance > sc.exitFrom) exitsChecked++
            assertTrue("le passage évité est long", sc.to == Float.MAX_VALUE || sc.exitFrom - sc.entryEnd > 60f)
        }
        assertTrue("plusieurs raccourcis en 6 km : ${seen.size}", seen.size >= 5)
        assertTrue(exitsChecked > 0)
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
        assertTrue("au moins un passage au-delà de 200 m : $farthest", farthest > 200f)
    }
}
