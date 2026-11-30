package com.Atom2Universe.app.games.pixel

import com.Atom2Universe.app.crypto.rpg.ui.RpgArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les collines de sable (PxHills) : le pied toujours couvert, des tuiles toujours les mêmes, un versement rapide. */
class PxHillsTest {
    private val planes = RpgArt.HILLS.getValue("grand_chene").planes.map { it.second }

    @Test
    fun tilesFitAndRepeat() {
        for (plane in planes) {
            val start = System.nanoTime()
            val m = PxHills(plane)
            val tiles = (0 until m.count).map { m.tile(it, wait = true)!! }
            println("PxHills : couche versée et découpée en %.0f ms, sommet %d px, creux %d px".format((System.nanoTime() - start) / 1e6, plane.height - tiles.minOf { it.top }, plane.height - tiles.maxOf { it.top }))
            // Le relief lu par les nuages est celui des tuiles.
            val t3 = tiles[3]
            assertEquals((plane.height - t3.top).toFloat(), (0 until 64).maxOf { m.heightAt((3 * 64 + it).toFloat()) }, 1.01f)
            for (tt in tiles) {
                val t = tt.sprite
                // Le bas toujours caché par la couche de devant n'est pas gardé.
                assertEquals(plane.height - plane.hidden, tt.top + t.h)
                assertTrue(tt.top > 0)
                for (x in 0 until t.w) assertTrue(t.px[(t.h - 1) * t.w + x] ushr 24 != 0)
            }
            // La même graine verse le même sable : rien ne change d'un passage à l'autre.
            val again = PxHills(plane).tile(7, wait = true)!!
            assertTrue(again.sprite.px.contentEquals(tiles[7].sprite.px))
        }
    }
}
