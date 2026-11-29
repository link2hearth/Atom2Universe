package com.Atom2Universe.app.games.pixel

import org.junit.Test
import java.io.File

/**
 * Banc d'aperçu des nuages calculés ([PxClouds]) : chaque genre, six tirages, sur un ciel bleu, pour les comparer aux
 * nuages des packs. Sur demande seulement :
 * ./gradlew testDebugUnitTest -PbancsMesure --tests "*PxCloudsApercuTest"
 * Sortie : build/apercu/nuages/nuages.ppm (image brute, sans java.awt sous Android), et l'ordre des genres dans genres.txt
 */
class PxCloudsApercuTest {
    @Test fun planche() {
        val k = 3; val w = 200; val h = 84; val ground = h - 12
        val per = 6
        val names = listOf("cumulus", "bourgeonnant", "strato", "alto", "cirrus", "lenticulaire", "banc", "traine", "champ",
            "lambeaux", "fils", "crochets", "volute", "nappe", "plafond")
        val tw = w * k; val th = h * k
        val W = tw * per; val H = th * PxClouds.KINDS
        val img = IntArray(W * H)
        for (kind in 0 until PxClouds.KINDS) for (i in 0 until per) {
            val s = PxScreen(tw, th, th)
            for (y in 0 until th) {
                val t = y.toFloat() / th
                val c = (0xFF shl 24) or ((70 + 60 * t).toInt() shl 16) or ((150 + 50 * t).toInt() shl 8) or (215 + 25 * t).toInt()
                java.util.Arrays.fill(s.buf, y * tw, (y + 1) * tw, c)
            }
            // Le chemin, pour situer le sol.
            java.util.Arrays.fill(s.buf, ground * k * tw, th * tw, 0xFF5F8A3C.toInt())
            PxClouds(kind * 101 + i * 7 + 1).sample(s, k, w, ground, kind, part = if (i == per - 1) .47f else Float.NaN)
            for (y in 0 until th) System.arraycopy(s.buf, y * tw, img, (kind * th + y) * W + i * tw, tw)
        }
        val out = File("build/apercu/nuages").also { it.mkdirs() }
        val bytes = ByteArray(W * H * 3)
        for (j in img.indices) { val c = img[j]; bytes[3 * j] = (c shr 16).toByte(); bytes[3 * j + 1] = (c shr 8).toByte(); bytes[3 * j + 2] = c.toByte() }
        File(out, "nuages.ppm").outputStream().use { it.write("P6 $W $H 255\n".toByteArray()); it.write(bytes) }
        File(out, "genres.txt").writeText(names.joinToString(", "))
        println("NUAGES -> " + File(out, "nuages.ppm").absolutePath)
    }

    /** Le ciel vivant tel que dans le jeu : 40 minutes à 30 images par seconde, une vue toutes les 4 minutes, le temps par image. */
    @Test fun ciel() {
        val k = 3; val w = 260; val h = 84; val ground = h - 12
        val tw = w * k; val th = h * k
        val shots = 10
        val W = tw * 2; val H = th * (shots / 2)
        val img = IntArray(W * H)
        val clouds = PxClouds(7)
        val s = PxScreen(tw, th, th)
        var spent = 0L; var frames = 0
        var shot = 0
        val dt = 1f / 30f
        var t = 0f
        while (shot < shots) {
            t += dt
            java.util.Arrays.fill(s.buf, 0, tw * th, 0xFF5BA6DC.toInt())
            val part = (t / 2400f * 1.6f) % 1f
            val a = System.nanoTime()
            clouds.draw(s, k, w, ground, t * .5f, t, part)
            spent += System.nanoTime() - a; frames++
            if (t >= (shot + 1) * 240f) {
                java.util.Arrays.fill(s.buf, ground * k * tw, th * tw, 0xFF5F8A3C.toInt())
                for (y in 0 until th) System.arraycopy(s.buf, y * tw, img, ((shot / 2) * th + y) * W + (shot % 2) * tw, tw)
                shot++
            }
        }
        val out = File("build/apercu/nuages").also { it.mkdirs() }
        val bytes = ByteArray(W * H * 3)
        for (j in img.indices) { val c = img[j]; bytes[3 * j] = (c shr 16).toByte(); bytes[3 * j + 1] = (c shr 8).toByte(); bytes[3 * j + 2] = c.toByte() }
        File(out, "ciel.ppm").outputStream().use { it.write("P6 $W $H 255\n".toByteArray()); it.write(bytes) }
        println("CIEL : %.3f ms par image en moyenne".format(spent / 1e6 / frames))
    }
}
