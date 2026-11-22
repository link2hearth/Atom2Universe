package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Garde-fous des nébuleuses peintes : chaque donnée se lit à la taille de l'écran, et le fond s'y dessine. */
class SfNebulaTest {
    private val dir = File("src/main/assets/pixel/decors/nebuleuses")

    @Test fun everyNebulaReadsAtScreenSize() {
        val files = dir.listFiles { f -> f.name.endsWith(".bin") }.orEmpty()
        assertTrue("aucune nébuleuse", files.isNotEmpty())
        for (f in files) {
            val n = SfNebula.read(f.readBytes())
            assertNotNull(f.name, n)
            assertEquals(f.name, SfWorld.W, n!!.w)
            assertEquals(f.name, 1024, n.h)
        }
    }

    @Test fun paintedSkyDrawsAndTurnsForTheBoss() {
        val art = SfArt(SpaceFightTest.sheet, { name -> File(dir, "$name.bin").takeIf { it.exists() }?.readBytes() })
        art.painted = true
        val back = SfBackdrop(SfScene.ORBIT, SfWorld.W, 3, art)
        val s = PxScreen(SfWorld.W, 700)
        back.update(.1f); back.draw(s)
        back.boss(true)
        repeat(300) { back.update(1f / 60f) }
        back.draw(s)
        // La nébuleuse seule : en temps normal le voile bleu ; après le fondu du boss, du bordeaux et plus de bleu clair.
        val n = art.nebula("purple_08")!!
        n.colors("01hi", "01lm"); n.draw(s, 0)
        val calm = s.buf.copyOf(SfWorld.W * 700)
        assertTrue(calm.any { it == PxPal.BLUE } && calm.none { it == PxPal.MAROON })
        n.colors("01l", "017", seconds = 2.5f)
        n.update(1f); n.draw(s, 0)
        val half = s.buf.copyOf(SfWorld.W * 700)
        assertTrue("le fondu passe par un mélange", half.any { it == PxPal.BLUE } && half.any { it == PxPal.MAROON })
        n.update(2f); n.draw(s, 0)
        val storm = s.buf.copyOf(SfWorld.W * 700)
        assertTrue(storm.any { it == PxPal.MAROON } && storm.none { it == PxPal.BLUE })
    }
}
