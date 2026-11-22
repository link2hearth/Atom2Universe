package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.crypto.rpg.ui.RpgArt
import com.Atom2Universe.app.crypto.rpg.ui.RpgBackdrop
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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
                // La couche fine est peinte partout (ciel compris), et pas d'une seule couleur.
                val px = back.buf.copyOf(back.w * back.h)
                assertTrue("$key : couche fine pleine", px.all { it != 0 })
                assertTrue("$key : couche fine dessinée", px.toSet().size > 8)
            }
        }
    }
}
