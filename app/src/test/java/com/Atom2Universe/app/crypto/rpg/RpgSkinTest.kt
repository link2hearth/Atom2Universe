package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.ui.RpgArt
import com.Atom2Universe.app.crypto.rpg.ui.RpgBackdrop
import com.Atom2Universe.app.crypto.rpg.ui.RpgDeck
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

    /** Les décors qui ont leur fichier (sans les décors de base des mondes, dessinés par RpgArt.WORLDS). */
    private val FILE_KEYS = RpgSkins.KEYS.filter { RpgSkins.worldOf(it) < 0 }

    private fun art() = RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), piecesSource = read(RpgArt.NEW_PACKS), skinSource = { skinText(it) })

    @Test
    fun `chaque decor trouve tous ses dessins et a son nom`() {
        assertEquals(RpgSkins.KEYS.size, RpgSkins.HOME.size)
        val art = art()
        for (key in FILE_KEYS) {
            val pack = PxPack(skinText(key))
            val look = art.skinLook(RpgState().apply { skins += key; skinNow = key })
            assertNotNull(key, look)
            look!!
            assertEquals(key, look.skin)
            // Une bande calculée (RpgArt.MOUNTAINS) n'a pas de dessin.
            for (l in look.layers) assertTrue("$key : ${l.name}", l.ridge != null || pack.has(l.name))
            // Un élément absent du fichier du décor se prend dans les dessins communs (RpgArt.prop) : c'est le cas du
            // feu de camp ajouté au chargement (RpgArt.SKIN_FIRES), dessiné dans `objets/feux`.
            for (p in look.props) for (n in p.names) assertTrue("$key : $n", pack.has(n) || art.pack.has(n))
        }
        // Les décors de base des cinq autres mondes : celui du monde, dont tous les dessins sont dans les dessins communs.
        for ((i, key) in RpgSkins.WORLD_KEYS.withIndex()) {
            assertEquals(key, i + 1, RpgSkins.worldOf(key))
            assertEquals(key, i + 1, RpgSkins.HOME[RpgSkins.KEYS.indexOf(key)])
            val look = art.skinLook(RpgState().apply { skins += key; skinNow = key })
            assertTrue(key, look === RpgArt.WORLDS[i + 1])
            for (l in look!!.layers) assertTrue("$key : ${l.name}", art.pack.has(l.name))
            for (p in look.props) for (n in p.names) assertTrue("$key : $n", art.pack.has(n))
        }
        // Le caveau du mimic : il ne se gagne pas, mais trouve lui aussi tous ses dessins.
        assertTrue(RpgSkins.VAULT !in RpgSkins.KEYS)
        val vault = art.vaultLook()
        assertNotNull(vault)
        val pack = PxPack(skinText(RpgSkins.VAULT))
        for (l in vault!!.layers) assertTrue(l.name, pack.has(l.name))
        for (p in vault.props) for (n in p.names) assertTrue(n, pack.has(n) || art.pack.has(n))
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
    fun `boules a paysage choix et roulement des decors`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        // Rien de gagné : le décor de la Prairie, et pas de boule à secouer.
        assertNull(RpgRules.skinShown(s))
        assertEquals(-1, engine.shakeGlobe())
        // Une boule donne un décor pas encore gagné, de n'importe quel thème, qui entre dans le roulement ; jamais deux
        // fois le même.
        s.globes = 3
        val won = (0 until 3).map { engine.shakeGlobe() }
        assertEquals(0, s.globes)
        assertEquals(3, won.toSet().size)
        assertTrue(won.all { it in RpgSkins.KEYS.indices })
        assertEquals(RpgSkins.KEYS.size - 3, RpgRules.skinsLeft(s))
        val keys = won.map { RpgSkins.KEYS[it] }
        assertEquals(keys.toSet(), s.skins)
        assertTrue(s.skinTurns.containsAll(keys))
        // Un décor gagné se montre tout de suite ; un décor pas gagné, non.
        assertTrue(engine.showSkin(keys[1]))
        assertEquals(keys[1], RpgRules.skinShown(s))
        assertTrue(!engine.showSkin(RpgSkins.KEYS.first { it !in s.skins }))
        // Le roulement passe au suivant dans l'ordre de la liste, et reboucle sur le décor de la Prairie.
        val order = (listOf(RpgRules.SKIN_WORLD) + RpgSkins.KEYS).filter { it in s.skinTurns }
        assertEquals(order[(order.indexOf(keys[1]) + 1) % order.size], engine.nextSkin())
        // Seul dans le roulement : rien ne change ; le décor décoché n'y revient plus.
        for (k in order) engine.setSkinTurn(k, k == keys[1])
        assertNull(engine.nextSkin())
        engine.setSkinTurn(keys[0], true)
        assertEquals(keys[0], engine.nextSkin())
        // La sauvegarde garde tout, par les clés.
        s.skinTime = 417.5
        val back = RpgCodec.read(RpgCodec.write(s))
        assertEquals(s.skins, back.skins)
        assertEquals(s.skinNow, back.skinNow)
        assertEquals(s.skinTurns, back.skinTurns)
        assertEquals(417.5, back.skinTime, 1e-9)
        // Une clé inconnue (décor retiré) est oubliée sans rien casser.
        val odd = RpgCodec.read(RpgCodec.write(s).replace("skins=", "skins=disparu,"))
        assertEquals(s.skins, odd.skins)
        // Les boules ne tombent plus quand il y en a assez pour tout ce qui reste à gagner.
        s.globes = RpgRules.skinsLeft(s)
        repeat(20_000) { engine.step(.05f) }
        assertEquals(RpgRules.skinsLeft(s), s.globes)
        // La sauvegarde garde les boules.
        s.globes = 2
        assertEquals(2, RpgCodec.read(RpgCodec.write(s)).globes)
    }

    @Test
    fun `un decor du pack se peint sur ses couches sous la bande`() {
        val art = art()
        val backdrop = RpgBackdrop(art)
        for (key in FILE_KEYS) {
            val look = art.skinLook(RpgState().apply { skins += key; skinNow = key })!!
            val w = 438; val h = 76
            val s = PxScreen(w, h)
            for (scroll in floatArrayOf(0f, 777f)) {
                backdrop.draw(s, 0, w, h, h - 12, scroll, 1.3f, 0L, look)
                val deck = backdrop.deck
                // Un décor tout entier à la taille de la bande (le cabaret) se peint comme ceux de base : pas de trou.
                if (deck.count == 0) { assertTrue("$key : bande pleine", (0 until w * h).all { s.buf[it] != 0 }); continue }
                // La bande reste en partie transparente (on voit les couches dessous), le chemin la couvre en bas.
                assertTrue("$key : la bande laisse voir le lointain", (0 until w * (h - 20)).any { s.buf[it] == 0 })
                assertTrue("$key : le chemin", (0 until w).all { s.buf[(h - 4) * w + it] != 0 })
                // Les couches et la bande, l'une sur l'autre, couvrent tout (ciel compris), et pas d'une seule couleur (la
                // forêt de brume, peinte en peu de tons, n'en montre que quelques-unes).
                val out = IntArray(w * h)
                deck.paint(out, w, h, 1)
                RpgDeck.lay(out, w, h, 1, s, 1)
                assertTrue("$key : image pleine", out.all { it != 0 })
                assertTrue("$key : image dessinée", out.toSet().size > 3)
            }
        }
    }

    @Test
    fun `chaque element defile a son plan et se dessine du plus loin au plus pres`() {
        val art = art()
        val looks = FILE_KEYS.map { key -> key to art.skinLook(RpgState().apply { skins += key; skinNow = key })!! } +
            listOfNotNull(art.hordeLook()?.let { "horde" to it }, art.critterLook()?.let { "critters" to it })
        for ((key, look) in looks) {
            // Un arbre du lointain collé à un buisson du chemin ne fait pas groupe avec lui : il défilerait au pas du chemin.
            for (plane in look.planes) for (g in plane.groups) for (m in g.props)
                assertEquals("$key : ${look.props[m].names[0]} au plan ${plane.speed}", plane.speed >= 1f, look.props[m].speed >= 1f)
            // Avant chaque bande, ce qui se dessine va du plus lent au plus rapide ; chacun a sa couche.
            val plan = RpgDeck.Plan(look)
            for (slot in plan.order.indices) {
                val speeds = plan.order[slot].map { c -> if (c >= 0) look.props[c].speed else look.planes[RpgDeck.Plan.planeOf(c)].speed }
                assertEquals("$key : ordre avant $slot", speeds.sorted(), speeds)
                for (seg in plan.orderSeg[slot]) assertTrue("$key : couche $seg", seg <= plan.decks)
            }
        }
    }

    @Test
    fun `les groupes passent tires au sort, jamais trop ni deux fois le meme a l ecran`() {
        val art = art()
        val out = IntArray(32)
        var varied = 0
        for (key in FILE_KEYS) {
            val look = art.skinLook(RpgState().apply { skins += key; skinNow = key })!!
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
        val look = art.skinLook(RpgState().apply { skins += "sous_bois"; skinNow = "sous_bois" })!!
        val back = look.layers[0]
        assertTrue(back.rest > 0)
        val frames = art.layer(look, back.name).frames.size
        assertTrue(frames > back.rest + 1)
        val backdrop = RpgBackdrop(art, Random(5))
        backdrop.advance(look, 0f, 430)
        val picks = (0 until 2000).map { backdrop.tileAt(look, 0, it) }
        val sunny = picks.map { it >= back.rest }
        // Jamais deux soleils sur quatre tuiles qui se suivent (la bande en montre un peu plus de trois).
        for (i in 0 until sunny.size - 3) assertTrue("tuile $i", (i..i + 3).count { sunny[it] } <= 1)
        assertTrue(sunny.any { it } && sunny.count { it } < 2000 / 4)
        assertTrue((0 until back.rest).all { f -> picks.any { it == f } })
        // Une autre partie, un autre tirage.
        val other = RpgBackdrop(art, Random(6)).also { it.advance(look, 0f, 430) }
        assertTrue((0 until 200).any { other.tileAt(look, 0, it) != backdrop.tileAt(look, 0, it) })
    }

    @Test
    fun `le nouveau decor arrive par la droite`() {
        val w = 40; val h = 8
        val s = PxScreen(w, h).apply { clear(1) }; val m = PxScreen(w, h).apply { clear(2) }
        RpgSeam.join(s, m, 20, 4)
        for (y in 0 until h) {
            for (x in 0 until 16) assertEquals(1, s.buf[y * w + x])
            for (x in 24 until w) assertEquals(2, s.buf[y * w + x])
        }
        // Dans la jonction, les deux se mêlent.
        val seam = (0 until h).flatMap { y -> (16 until 24).map { s.buf[y * w + it] } }
        assertTrue(1 in seam && 2 in seam)
        // Encore hors de l'écran à droite : rien ne change.
        val t = PxScreen(w, h).apply { clear(1) }
        RpgSeam.join(t, m, w + 4, 4)
        assertTrue((0 until w * h).all { t.buf[it] == 1 })
    }
}
