package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxScreen
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Garde-fous des vaisseaux du pack : chaque rôle, chaque boss, chaque tourelle et chaque coque trouve son dessin. */
class SfPackTest {
    private val art = SpaceFightTest.art()

    @Test fun everyPeopleHasItsShips() {
        for (style in listOf(false, true)) for (f in SfArt.FACTIONS) {
            art.void = style
            art.faction = f
            for (name in listOf("grunt", "swoop", "diver", "gunner", "sniper", "sower", "tank", "turret", "spinner", "carrier", "shielder",
                "freighter", "midboss") + (1..12).map { "boss$it" }) {
                val s = art.foe(name, 7)
                assertNotNull("$name$f", s)
                assertTrue("$name$f n'est pas un dessin du pack", art.isPack(s!!))
            }
        }
    }

    @Test fun turretsAimEightWays() {
        val s = PxScreen(SfWorld.W, 200)
        for (i in 1..3) {
            val t = art.turret(i, 0)
            assertNotNull(t)
            for (k in 0 until 8) { s.clear(0); t!!.draw(s, 100, 100, k * (Math.PI / 4).toFloat()); assertTrue(s.buf.any { it != 0 }) }
        }
    }

    @Test fun everyHullDressesInEveryLivery() {
        for (h in SfArt.HULLS.indices) for (k in SfArt.SKINS.indices) {
            art.dress(h, k)
            assertTrue(art.ship.all { it.w > 1 })
            // Nos anciennes coques sont des dessins de la planche ; toutes les autres, des dessins de pack.
            if (SfArt.HULLS[h].sprites == null) assertTrue("coque $h livrée $k", art.isPack(art.ship[0]))
        }
    }
}
