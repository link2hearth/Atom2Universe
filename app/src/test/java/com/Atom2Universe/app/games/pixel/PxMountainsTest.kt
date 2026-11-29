package com.Atom2Universe.app.games.pixel

import com.Atom2Universe.app.crypto.rpg.ui.RpgArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Les montagnes calculées (PxMountains) : le relief jusqu'en bas, sans le ciel vide, des tuiles toujours les mêmes. */
class PxMountainsTest {
    private val planes = RpgArt.MOUNTAINS.getValue("montagne_verte").planes.map { it.second }

    @Test
    fun tilesFitAndCoverTheFoot() {
        for (plane in planes) {
            val m = PxMountains(plane)
            val tiles = (100 until 115).map { m.tile(it, wait = true)!! }
            for (tt in tiles) {
                val t = tt.sprite
                assertEquals(plane.height, tt.top + t.h)
                // Le bas de la couche est toujours du relief (il passe sous le pré), et le ciel vide n'est pas gardé.
                assertTrue(tt.top > 0)
                for (x in 0 until t.w) assertTrue(t.px[(t.h - 1) * t.w + x] ushr 24 != 0)
                assertTrue((0 until t.w).any { t.px[it] ushr 24 != 0 })
            }
            // La même tuile refaite ailleurs est la même : rien ne change d'un passage à l'autre.
            val again = PxMountains(plane).tile(107, wait = true)!!
            assertTrue(again.sprite.px.contentEquals(tiles[7].sprite.px))
        }
    }

    @Test
    fun wholeLoopIsSavedThenReadBack() {
        val dir = kotlin.io.path.createTempDirectory("monts").toFile()
        PxMountains.store = dir
        try {
            val plane = planes[1]
            val start = System.nanoTime()
            val m = PxMountains(plane)
            m.tile(0)
            val deadline = System.currentTimeMillis() + 120_000
            while (dir.listFiles { f -> f.name.endsWith(".bin") }.isNullOrEmpty() && System.currentTimeMillis() < deadline) Thread.sleep(20)
            val file = dir.listFiles { f -> f.name.endsWith(".bin") }!!.single()
            println("PxMountains : boucle de %d tuiles en %.1f s, %d Ko".format(m.count, (System.nanoTime() - start) / 1e9, file.length() / 1024))
            // Relue : toutes ses tuiles sont là presque tout de suite, sans calcul, et les mêmes.
            val again = PxMountains(plane)
            again.tile(0)
            val ready = System.currentTimeMillis() + 5_000
            while (again.tile(m.count - 1) == null && System.currentTimeMillis() < ready) Thread.sleep(5)
            for (j in listOf(0, 7, m.count / 2, m.count - 1))
                assertTrue(again.tile(j)!!.sprite.px.contentEquals(m.tile(j)!!.sprite.px))
        } finally {
            PxMountains.store = null
            dir.deleteRecursively()
        }
    }

    @Test
    fun preview() {
        val n = 28
        val w = PxMountains.TILE * n
        val h = planes[0].height
        val img = IntArray(w * h) { 0x9DD8DE }
        val start = System.nanoTime()
        for (plane in planes) {
            val m = PxMountains(plane)
            for (i in 0 until n) {
                val tt = m.tile(m.count - n / 2 + i, wait = true)!!
                val t = tt.sprite
                for (y in 0 until t.h) for (x in 0 until t.w) {
                    val c = t.px[y * t.w + x]
                    if (c ushr 24 != 0) img[(y + tt.top) * w + i * t.w + x] = c
                }
            }
        }
        val ms = (System.nanoTime() - start) / 1e6 / (n * planes.size)
        println("PxMountains : %.1f ms par tuile".format(ms))
        File("build/apercus").mkdirs()
        val bytes = ByteArray(w * h * 3)
        for (j in img.indices) { bytes[j * 3] = (img[j] shr 16).toByte(); bytes[j * 3 + 1] = (img[j] shr 8).toByte(); bytes[j * 3 + 2] = img[j].toByte() }
        File("build/apercus/montagnes.ppm").outputStream().use { it.write("P6 $w $h 255\n".toByteArray()); it.write(bytes) }
    }
}
