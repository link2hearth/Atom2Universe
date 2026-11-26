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

    @Test fun voxelHullsLeanAndKeepTheirFlames() {
        val s = PxScreen(SfWorld.W, 200)
        for (h in SfArt.HULLS.indices) {
            if (SfArt.HULLS[h].style != SfArt.STYLE_VOXEL) continue
            art.dress(h, 0)
            // Penché à gauche, à plat, penché à droite : trois images différentes, toutes centrées sur le point de touche.
            val shots = listOf(-1f, 0f, 1f).map { r -> s.clear(0); art.drawShip(s, 180f, 100f, 3, 0f, r); s.buf.copyOf() }
            assertTrue("coque $h ne se penche pas", !shots[0].contentEquals(shots[1]) && !shots[2].contentEquals(shots[1]))
            assertTrue("coque $h vide au point de touche", shots[1][100 * SfWorld.W + 180] != 0)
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
            // Nos anciennes coques sont des dessins de la planche, les coques voxel des images de roulis ; toutes les autres, des dessins de pack.
            when {
                SfArt.HULLS[h].style == SfArt.STYLE_VOXEL -> assertTrue("coque voxel $h livrée $k", art.ship[0].w > 20)
                SfArt.HULLS[h].sprites == null -> assertTrue("coque $h livrée $k", art.isPack(art.ship[0]))
            }
        }
    }
}
