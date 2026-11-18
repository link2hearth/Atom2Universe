package com.Atom2Universe.app.games.cosmorun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Les motifs sont écrits à la main : ce test garantit qu'aucun n'est injouable. */
class CosmoRunTrackTest {
    @Test fun catalogueIsWellFormed() {
        val all = CosmoRunPatterns.all
        assertTrue(all.size >= 25)
        assertEquals("noms uniques", all.size, all.map { it.name }.toSet().size)
        for (p in all) {
            assertTrue("${p.name} : rangées", p.rows in 3..24)
            assertTrue("${p.name} : palier", p.tier in 0..5)
            assertTrue("${p.name} : sortie impossible", p.exit != 0 || p.exitRoof != 0)
            if (p.breather) assertEquals("${p.name} : une respiration ne blesse pas", 0, p.hazardCount)
        }
        for (tier in 1..5) assertTrue("palier $tier vide", all.any { it.tier == tier && !it.breather })
        assertTrue("aucune respiration", all.count { it.breather } >= 3)
        assertTrue("aucun bonus", all.any { it.hasPower })
    }

    @Test fun everyPatternAndItsMirrorIsSolvable() {
        for (p in CosmoRunPatterns.all) {
            // Jusqu'au palier 3, une rangée de marge : le joueur n'a pas à être parfait. Au-delà, c'est serré.
            val slack = if (p.tier <= 3) 1 else 0
            assertTrue("${p.name} est injouable (marge $slack)", CosmoRunPatterns.solvable(p, slack))
            assertTrue("${p.name} (miroir) est injouable", CosmoRunPatterns.solvable(CosmoRunPatterns.mirror(p), slack))
        }
    }

    @Test fun theSolverRejectsWhatCannotBePassed() {
        fun parse(vararg rows: String) = CosmoRunPatterns.parse("essai", 1, 1, false, rows.toList())
        assertFalse("un mur de navettes", CosmoRunPatterns.solvable(parse("...", "###", "...")))
        assertTrue("des barrières se sautent", CosmoRunPatterns.solvable(parse("...", "hhh", "...")))
        assertFalse("barrière puis portique collés", CosmoRunPatterns.solvable(parse("...", "hhh", "lll", "...")))
        assertTrue("la rampe mène au toit", CosmoRunPatterns.solvable(parse("#/#", "#/#", "###", "###", "...")))
        val corridor = parse("#.#", "#.#", "...")
        assertTrue(CosmoRunPatterns.solvable(corridor, blockedLane = 0))
        assertFalse("la seule voie libre est condamnée", CosmoRunPatterns.solvable(parse("##.", "##.", "..."), blockedLane = 2))
    }

    @Test fun enoughPatternsRemainWhenASideLaneIsClosed() {
        // Quand une navette roule sur une voie de côté, il doit rester de quoi jouer à chaque palier.
        for (bit in intArrayOf(1, 2)) {
            val usable = CosmoRunPatterns.all.filter {
                it.sideFree and bit != 0 || CosmoRunPatterns.mirror(it).sideFree and bit != 0
            }
            assertTrue("respirations", usable.count { it.breather } >= 2)
            for (tier in 1..5) assertTrue("palier $tier, voie $bit", usable.count { !it.breather && it.tier <= tier } >= 4)
        }
    }

    @Test fun directorAlwaysFindsAJunction() {
        for (blocked in intArrayOf(-1, 0, 2)) {
            val director = CosmoRunDirector(Random(3))
            var distance = 0f
            var previous: CosmoRunPatterns.Pattern? = null
            repeat(4000) {
                val choice = director.next(distance, blocked, powerDue = it % 9 == 0)
                if (previous != null) assertTrue("jonction sans issue (voie $blocked)",
                    director.gapBetween(previous, choice.pattern, blocked) != null || choice.pattern.name == "arcs")
                if (blocked >= 0) assertTrue("${choice.pattern.name} demande la voie condamnée",
                    choice.pattern.sideFree and (if (blocked == 0) 1 else 2) != 0 || choice.pattern.name == "arcs")
                previous = choice.pattern
                distance += 40f
                if (distance > 5000f) distance = 0f
            }
        }
    }
}
