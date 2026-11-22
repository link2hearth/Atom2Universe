package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.crypto.rpg.ui.RpgArt
import com.Atom2Universe.app.crypto.rpg.ui.RpgBackdrop
import com.Atom2Universe.app.crypto.rpg.ui.RpgSeam
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Les décors à débloquer (« skins » de zone) : dessins, noms, choix, alternance, sauvegarde, couche fine. */
class RpgSkinTest {

    private fun read(names: List<String>) = names.joinToString("\n\n") { File("src/main/assets/pixel/$it.txt").readText() }

    private fun skinText(key: String) = File("src/main/assets/pixel/${RpgArt.SKINS_DIR}/$key.txt").readText()

    private fun art() = RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), skinSource = { skinText(it) })

    @Test
    fun `chaque decor trouve tous ses dessins et a son nom`() {
        assertEquals(RpgSkins.KEYS.size, RpgSkins.HOME.size)
        val art = art()
        for (key in RpgSkins.KEYS) {
            val pack = PxPack(skinText(key))
            val look = art.skinLook(RpgState().apply { skins += key; skinPick[0] = key }, 0)
            assertNotNull(key, look)
            look!!
            assertEquals(key, look.skin)
            for (l in look.layers) assertTrue("$key : ${l.name}", pack.has(l.name))
            for (p in look.props) for (n in p.names) assertTrue("$key : $n", pack.has(n))
        }
        // Le caveau du mimic : il ne se gagne pas, mais trouve lui aussi tous ses dessins.
        assertTrue(RpgSkins.VAULT !in RpgSkins.KEYS)
        val vault = art.vaultLook()
        assertNotNull(vault)
        val pack = PxPack(skinText(RpgSkins.VAULT))
        for (l in vault!!.layers) assertTrue(l.name, pack.has(l.name))
        for (p in vault.props) for (n in p.names) assertTrue(n, pack.has(n))
        // L'antre, où s'ouvrent les coffres, a son dragon endormi.
        assertTrue(PxPack(skinText(RpgSkins.LAIR)).has(RpgSkins.LAIR + "_dragon"))
        assertNotNull(art.lairDragon())
        // Un nom par décor, en anglais et en français, dans l'ordre des clés.
        for (lang in listOf("values", "values-fr")) {
            val xml = File("src/main/res/$lang/strings_rpg.xml").readText()
            val array = xml.substringAfter("<string-array name=\"rpg_skins\">").substringBefore("</string-array>")
            assertEquals(lang, RpgSkins.KEYS.size, Regex("<item>").findAll(array).count())
        }
    }

    @Test
    fun `le choix et l alternance des decors`() {
        val s = RpgState()
        // Rien de gagné : le décor de base partout.
        for (w in RpgWorld.ALL.indices) assertNull(RpgRules.skinShown(s, w))
        val prairie = RpgSkins.KEYS.indices.filter { RpgSkins.HOME[it] == 0 }.map { RpgSkins.KEYS[it] }
        assertTrue(prairie.size >= 2)
        s.skins += prairie[0]; s.skins += prairie[1]
        // À tour de rôle : le décor de base, puis chacun, tous les SKIN_TURN monstres.
        val seen = (0 until 3).map { s.kills = it * RpgRules.SKIN_TURN; RpgRules.skinShown(s, 0) }
        assertEquals(listOf(null, prairie[0], prairie[1]), seen)
        // Classique : toujours celui de base ; un décor choisi : toujours lui, même hors de son monde thème.
        s.skinPick[0] = RpgRules.SKIN_CLASSIC
        assertNull(RpgRules.skinShown(s, 0))
        s.skinPick[3] = prairie[1]
        assertEquals(prairie[1], RpgRules.skinShown(s, 3))
        // La sauvegarde garde les décors gagnés et le choix de chaque monde, par leur clé.
        val back = RpgCodec.read(RpgCodec.write(s))
        assertEquals(s.skins, back.skins)
        assertEquals(s.skinPick.toList(), back.skinPick.toList())
        // Une clé inconnue (décor retiré) est oubliée sans rien casser.
        val odd = RpgCodec.read(RpgCodec.write(s).replace("skins=", "skins=disparu,"))
        assertEquals(s.skins, odd.skins)
    }

    @Test
    fun `un decor du pack se peint sur la couche fine sous la bande`() {
        val art = art()
        val backdrop = RpgBackdrop(art)
        for (key in RpgSkins.KEYS) {
            val look = art.skinLook(RpgState().apply { skins += key; skinPick[0] = key }, 0)!!
            val w = 438; val h = 76
            val s = PxScreen(w, h); val back = PxScreen(w * 2, h * 2)
            for (scroll in floatArrayOf(0f, 777f)) {
                backdrop.draw(s, 0, w, h, h - 12, scroll, 1.3f, 0L, look, back)
                // Un décor tout entier à la taille de la bande (le cabaret) se peint comme ceux de base : pas de trou.
                if (!look.fine) { assertTrue("$key : bande pleine", (0 until w * h).all { s.buf[it] != 0 }); continue }
                // La bande reste en partie transparente (on voit la couche fine dessous), le chemin la couvre en bas.
                assertTrue("$key : la bande laisse voir le lointain", (0 until w * (h - 20)).any { s.buf[it] == 0 })
                assertTrue("$key : le chemin", (0 until w).all { s.buf[(h - 4) * w + it] != 0 })
                // La couche fine est peinte partout (ciel compris), et pas d'une seule couleur (la forêt de brume, peinte
                // en peu de tons, n'en montre que quelques-unes).
                val px = back.buf.copyOf(back.w * back.h)
                assertTrue("$key : couche fine pleine", px.all { it != 0 })
                assertTrue("$key : couche fine dessinée", px.toSet().size > 3)
            }
        }
    }

    @Test
    fun `les groupes passent tires au sort, jamais trop ni deux fois le meme a l ecran`() {
        val art = art()
        val out = IntArray(32)
        var varied = 0
        for (key in RpgSkins.KEYS) {
            val look = art.skinLook(RpgState().apply { skins += key; skinPick[0] = key }, 0)!!
            val orders = ArrayList<List<Int>>()
            for (seed in 1..2) {
                val backdrop = RpgBackdrop(art, Random(seed))
                val order = ArrayList<Int>()
                for (w in intArrayOf(430)) {
                    var scroll = 0f
                    while (scroll < 9000f) {
                        backdrop.advance(look, scroll, w)
                        for (pi in look.planes.indices) {
                            val n = backdrop.shown(pi, scroll, w, out)
                            assertTrue("$key : plan $pi, $n groupes à l'écran", n <= look.planes[pi].keep)
                            assertEquals("$key : le même groupe deux fois à l'écran", n, (0 until n).map { out[it] }.toSet().size)
                            if (pi == 0) for (i in 0 until n) if (order.isEmpty() || order.last() != out[i]) order += out[i]
                        }
                        scroll += 3f
                    }
                }
                orders += order
            }
            if (look.planes.any { it.groups.size > it.keep + 1 } && orders[0] != orders[1]) varied++
        }
        // Les décors assez fournis ne repassent pas leurs groupes dans le même ordre d'une partie à l'autre.
        assertTrue("tirages identiques", varied >= 5)
    }

    @Test
    fun `le sous-bois ne montre qu un soleil a la fois, ses plans se retournent de temps en temps`() {
        val art = art()
        val look = art.skinLook(RpgState().apply { skins += "sous_bois"; skinPick[0] = "sous_bois" }, 0)!!
        val back = look.layers[0]
        assertTrue(back.rest > 0)
        val frames = art.layer(look, back.name).frames.size
        assertTrue(frames > back.rest + 1)
        val backdrop = RpgBackdrop(art, Random(5))
        backdrop.advance(look, 0f, 430)
        val picks = (0 until 2000).map { backdrop.tileAt(look, 0, it) }
        val sunny = picks.map { it.first >= back.rest }
        // Jamais deux soleils sur quatre tuiles qui se suivent (la bande en montre un peu plus de trois).
        for (i in 0 until sunny.size - 3) assertTrue("tuile $i", (i..i + 3).count { sunny[it] } <= 1)
        assertTrue(sunny.any { it } && sunny.count { it } < 2000 / 4)
        assertTrue((0 until back.rest).all { f -> picks.any { it.first == f } })
        // Les arbres se retournent, pas toujours.
        val mirrored = (0 until 2000).count { backdrop.tileAt(look, 1, it).second }
        assertTrue(mirrored in 500..1300)
        // Une autre partie, un autre tirage.
        val other = RpgBackdrop(art, Random(6)).also { it.advance(look, 0f, 430) }
        assertTrue((0 until 200).any { other.tileAt(look, 0, it) != backdrop.tileAt(look, 0, it) })
    }

    @Test
    fun `le nouveau decor arrive par la droite, sa couche fine sous lui`() {
        val w = 40; val h = 8
        val s = PxScreen(w, h).apply { clear(1) }; val m = PxScreen(w, h).apply { clear(2) }
        val back = PxScreen(w * 2, h * 2).apply { clear(3) }; val mb = PxScreen(w * 2, h * 2).apply { clear(4) }
        RpgSeam.join(s, m, back, mb, 20, 4)
        for (y in 0 until h) {
            for (x in 0 until 16) assertEquals(1, s.buf[y * w + x])
            for (x in 24 until w) assertEquals(2, s.buf[y * w + x])
            // La couche fine suit la bande pixel pour pixel : sous le nouveau, le lointain nouveau.
            for (x in 0 until w) {
                val now = if (s.buf[y * w + x] == 2) 4 else 3
                for (dy in 0..1) for (dx in 0..1) assertEquals(now, back.buf[(y * 2 + dy) * w * 2 + x * 2 + dx])
            }
        }
        // Dans la jonction, les deux se mêlent.
        val seam = (0 until h).flatMap { y -> (16 until 24).map { s.buf[y * w + it] } }
        assertTrue(1 in seam && 2 in seam)
        // Encore hors de l'écran à droite : rien ne change.
        val t = PxScreen(w, h).apply { clear(1) }
        RpgSeam.join(t, m, null, null, w + 4, 4)
        assertTrue((0 until w * h).all { t.buf[it] == 1 })
    }
}
