package com.Atom2Universe.app.games.pixel

import com.Atom2Universe.app.crypto.rpg.ui.RpgArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les collines de sable (PxHills) : le pied toujours couvert, des tuiles toujours les mêmes, un versement rapide. */
class PxHillsTest {
    private val planes = RpgArt.HILLS.values.flatMap { h -> h.planes.map { it.second } }

    @Test
    fun tilesFitAndRepeat() {
        for (plane in planes) {
            val start = System.nanoTime()
            val m = PxHills(plane)
            m.tile(0, wait = true)
            val poured = System.nanoTime()
            val tiles = (0 until m.count).map { m.tile(it, wait = true)!! }
            println("PxHills : versée en %.0f ms, %.2f ms par tuile, sommet %d px, creux %d px".format((poured - start) / 1e6, (System.nanoTime() - poured) / 1e6 / m.count, plane.height - tiles.minOf { it.top }, plane.height - tiles.maxOf { it.top }))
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

    /** Un aperçu de chaque décor de sable, plans superposés sur le ciel : app/build/apercus/sable_<décor>.ppm. */
    @Test
    fun preview() = RpgArt.HILLS.forEach { (key, hills) ->
        val planes = hills.planes.map { it.second }
        val w = planes.first().period
        val h = planes.maxOf { it.height }
        val img = IntArray(w * h) { 0xFF6CC2D9.toInt() }
        for (plane in planes) {
            val m = PxHills(plane)
            for (t in 0 until w / 64) {
                val tt = m.tile(t, wait = true)!!
                val s = tt.sprite
                val y0 = h - plane.height + tt.top
                for (y in 0 until s.h) for (x in 0 until s.w) {
                    val c = s.px[y * s.w + x]
                    if (c ushr 24 != 0 && y0 + y in 0 until h) img[(y0 + y) * w + t * 64 + x] = c
                }
            }
        }
        val f = java.io.File("build/apercus/sable_$key.ppm").apply { parentFile?.mkdirs() }
        f.outputStream().buffered().use { o ->
            o.write("P6\n$w $h\n255\n".toByteArray())
            for (c in img) { o.write(c shr 16 and 255); o.write(c shr 8 and 255); o.write(c and 255) }
        }
    }
}
