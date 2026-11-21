package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxScreen
import org.junit.Assert.assertTrue
import org.junit.Test

/** Garde-fous des planètes qui tournent : chaque sorte se dessine, tourne, se coupe au bord de l'écran, et se calcule vite. */
class SfPlanetTest {
    private val w = SfWorld.W

    @Test fun everyKindDrawsAndTurns() {
        val sky = SfSky(5)
        for (kind in intArrayOf(SfSky.ROCKY, SfSky.GAS, SfSky.ICE, SfSky.LAVA, SfSky.MOON)) repeat(4) {
            val p = sky.world(kind, 40)
            val s = PxScreen(w, 400)
            s.clear(0); p.draw(s, w / 2, 200)
            val before = s.buf.copyOf(w * 400)
            assertTrue("sorte $kind : disque incomplet", before.count { it != 0 } > Math.PI * 40 * 40 * .9)
            repeat(180) { p.update(1f / 60f) }
            s.clear(0); p.draw(s, w / 2, 200)
            val moved = (0 until w * 400).count { s.buf[it] != before[it] }
            assertTrue("sorte $kind : rien n'a tourné ($moved)", moved > 40)
        }
    }

    @Test fun drawsAcrossScreenEdges() {
        val sky = SfSky(9)
        val s = PxScreen(w, 300)
        repeat(6) {
            val p = sky.world(SfSky.GAS, 50)
            for ((x, y) in listOf(-60 to -40, w + 30 to 150, w / 2 to 330, 10 to 290)) p.draw(s, x, y)
        }
    }

    @Test fun oneOrTwoPlanetsAlwaysInView() {
        for (scene in SfScene.entries.filter { !it.ground }) {
            val back = SfBackdrop(scene, w, 42)
            val s = PxScreen(w, 600)
            var samples = 0; var empty = 0; var most = 0; var sum = 0
            // Cinq minutes de défilement ; la planète suivante se calcule à côté, en temps réel : on lui en laisse un peu.
            for (step in 0 until 300 * 60) {
                back.update(1f / 60f)
                if (step % 30 == 0) {
                    back.draw(s); Thread.sleep(1)
                    if (step > 30 * 60) { val n = back.planetsInView(600); samples++; sum += n; if (n == 0) empty++; most = maxOf(most, n) }
                }
            }
            println("$scene : ${"%.2f".format(sum.toFloat() / samples)} planète(s) à l'écran en moyenne, jamais plus de $most, aucune ${100 * empty / samples} % du temps")
            assertTrue(most <= 2)
            assertTrue("$scene : trop souvent vide", empty < samples / 8)
        }
    }

    @Test fun bigPlanetBuildsQuickly() {
        val sky = SfSky(3)
        sky.world(SfSky.ROCKY, 40)
        val t0 = System.nanoTime()
        repeat(3) { sky.world(SfSky.ROCKY, 96) }
        val ms = (System.nanoTime() - t0) / 3_000_000
        println("planète de rayon 96 : $ms ms")
        assertTrue("trop lent : $ms ms", ms < 400)
    }
}
