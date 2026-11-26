package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgPet
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.crypto.rpg.ui.RpgArt
import com.Atom2Universe.app.crypto.rpg.ui.RpgCat
import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Le style « Nouveaux dessins » : les deux héros s'habillent en pièces de personnage avec toutes sortes de pièces
 * (tous les mondes, donc tous les casques et toutes les armures de la table), casque montré ou caché.
 */
class RpgPiecesTest {

    private fun read(names: List<String>) = names.joinToString("\n\n") { File("src/main/assets/pixel/$it.txt").readText() }

    private fun art() = RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), piecesSource = read(RpgArt.NEW_PACKS),
        shaiaSource = { read(RpgArt.SHAIA_PACKS) })

    private fun item(id: Long, slot: RpgSlot, world: Int) =
        RpgItem(id, slot, RpgRarity.ALL[(id % RpgRarity.ALL.size).toInt()], 1, 0, IntArray(0), DoubleArray(0), world = world)

    private fun opaque(look: RpgArt.HeroLook): Int = look.idle.frames[0].px.count { it != 0 }

    @Test
    fun `les deux heros s habillent avec toutes sortes de pieces`() {
        val art = art()
        val state = RpgState()
        for (who in 0..1) {
            val gear = if (who == 0) state.equipped else state.equippedHer
            val bare = opaque(art.hero(state, who))
            assertTrue("le héros nu se dessine", bare > 100)
            for (world in RpgWorld.ALL.indices) for (n in 1..6) {
                val id = world * 1000L + n * 37L
                for (slot in arrayOf(RpgSlot.WEAPON, RpgSlot.HELMET, RpgSlot.ARMOR, RpgSlot.BOOTS, RpgSlot.SHIELD, RpgSlot.GLOVES))
                    gear[slot.ordinal] = item(id + slot.ordinal, slot, world)
                state.helmShown[who] = n % 2 == 0
                state.legs = n % 3
                state.capeShown[who] = n % 4 != 1
                val look = art.hero(state, who)
                assertTrue(look.matches(state))
                // La cape : cachée ou montrée, le héros se rhabille ; son bouton la montre à sa couleur.
                state.capeShown[who] = !state.capeShown[who]
                assertTrue(!look.matches(state))
                state.capeShown[who] = !state.capeShown[who]
                val cape = art.capeIcon(state, who)!!
                assertTrue(cape.w in 4..40 && cape.h in 8..60 && cape.px.any { it != 0 })
                // Elle : jupe longue, cuissardes ou jupe courte ; chaque changement la rhabille. Lui ne change pas.
                val legs = state.legs
                for (other in 1..2) {
                    state.legs = (legs + other) % 3
                    assertEquals(who == 0, look.matches(state))
                }
                state.legs = legs
                // (Sans rien, elle a sa jupe longue, plus large que des cuissardes : la comparaison ne vaut qu'en robe longue.)
                if (who == 0 || state.legs == 0) assertTrue("habillé, il couvre plus que nu", opaque(look) > bare)
                assertEquals(6, look.slash.frames.size)
                assertEquals(4, look.hurt.frames.size)
                assertEquals(7, look.fall!!.frames.size)
                assertTrue(look.ownTrail)
                // Trois coups qui tournent : le coup du pack, le retour, le coup sauté.
                assertTrue(look.slashOf(0) !== look.slashOf(1) && look.slashOf(1) !== look.slashOf(2) && look.slashOf(3) === look.slashOf(0))
            }
        }
    }

    @Test
    fun `chaque coupe de cheveux se porte dans chaque teinte`() {
        val art = art()
        val state = RpgState()
        for (who in 0..1) {
            assertTrue(art.hairCount(who) >= 7)
            val side = art.hairBust(state, who, 0, 0).w
            for (style in 0 until art.hairCount(who)) {
                val shades = HashSet<Int>()
                for (tint in 0 until art.hairColors) {
                    state.hair[who] = style; state.hairColor[who] = tint
                    val look = art.hero(state, who)
                    assertTrue(look.matches(state))
                    // Une autre teinte rhabille le héros.
                    state.hairColor[who] = (tint + 1) % art.hairColors
                    assertTrue(!look.matches(state))
                    val bust = art.hairBust(state, who, style, tint)
                    assertEquals("tous les bustes d'un héros ont le même cadre", side, bust.w)
                    assertTrue(bust.px.count { it != 0 } > 60)
                    shades += bust.px.toList().hashCode()
                }
                assertEquals("chaque teinte change la coupe $style de $who", art.hairColors, shades.size)
            }
        }
    }

    @Test
    fun `les six familiers du pack tiennent dans la bande`() {
        val art = art()
        for (p in RpgPet.ALL.indices) {
            assertTrue("familier $p", art.petIdle(p).frames.isNotEmpty() && art.pet(p).frames.isNotEmpty())
            // Au-dessus du chemin (12 pixels sous lui), sa tête reste dans la bande de 76 pixels.
            assertTrue("familier $p trop grand : ${art.petH(p)} + ${art.petLift(p)}", art.petH(p) + art.petLift(p) <= 62)
            // Sur la couche quatre fois plus fine (face au crâne de feu), le même dessin, deux fois plus grand.
            val on = art.petOn(p, false, 4)
            assertEquals(art.petIdle(p).frames[0].w * 4 / art.petFine(p), on.frames[0].w)
        }
        // La sorcière et les fantômes (à la place du Krampus, 23/11) passent sur la couche fine ; les fantômes ont leur
        // vraie marche, distincte de leur repos.
        assertEquals(2, art.petFine(RpgPet.PENGUIN.ordinal))
        assertEquals(RpgPet.DRAGONET.ordinal, RpgArt.GHOST)
        assertEquals(2, art.petFine(RpgArt.GHOST))
        assertTrue(art.pet(RpgArt.GHOST) !== art.petIdle(RpgArt.GHOST))
        // Le chat est le troisième, à la taille de la bande.
        assertEquals(RpgPet.BAT.ordinal, RpgArt.CAT)
        assertEquals(1, art.petFine(RpgArt.CAT))
    }

    @Test
    fun `les familiers ont leur repos et leur marche dans toutes leurs robes`() {
        val art = art()
        val chosen = IntArray(RpgPet.ALL.size)
        // Le chien fauve, le renard roux et le feu follet bleu : la couleur principale disparaît dans les autres robes.
        val base = mapOf(RpgArt.DOG to 0x966544, RpgArt.FOX to 0xfc6a22, RpgArt.WISP to 0x00d6ff)
        for (pet in RpgPet.ALL.indices) {
            if (pet == RpgArt.CAT) continue
            for (coat in 0 until art.coatCount(pet)) {
                chosen[pet] = coat
                art.syncCoats(chosen)
                val idle = art.petIdle(pet); val run = art.pet(pet)
                assertTrue("$pet robe $coat", idle.frames.isNotEmpty() && run.frames.isNotEmpty())
                assertTrue("$pet robe $coat", art.coatLook(pet, coat).frames.isNotEmpty())
                val main = base[pet]?.let { it or (0xFF shl 24) } ?: continue
                if (coat > 0) assertTrue("$pet robe $coat", run.frames.all { f -> f.px.none { it == main } })
                // Le golden retriever (race 1) : son roux disparaît dans les autres couleurs.
                if (pet == RpgArt.DOG && coat / art.dogColors == 1 && coat % art.dogColors > 0)
                    assertTrue("chien robe $coat", run.frames.all { f -> f.px.none { it == (0x945d25 or (0xFF shl 24)) } })
            }
        }
        // Les huit fantômes au choix (rpg_ghost_looks).
        assertEquals(8 * art.ghostTints, art.coatCount(RpgArt.GHOST))
        assertEquals(3, art.coatCount(RpgArt.WITCH))
        // Le chien : 7 races (l'origine et les 6 du Pet Dogs Pack) × 12 couleurs.
        assertEquals(7 * 12, art.coatCount(RpgArt.DOG))
    }

    @Test
    fun `le chat a tous ses dessins dans toutes ses robes et vit sa vie sans sortir de son coin`() {
        val art = art()
        val grey = RpgArt.CAT_COATS[0].main or (0xFF shl 24)
        for (coat in RpgArt.CAT_COATS.indices) {
            art.syncCoats(IntArray(RpgPet.ALL.size).also { it[RpgArt.CAT] = coat })
            for (id in RpgCat.NAMES.indices) assertTrue("cat_${RpgCat.NAMES[id]}", art.cat(id).frames.isNotEmpty())
            // La robe repeint le pelage du chat gris : plus aucun pixel de ce gris dans les autres robes.
            val px = art.cat(RpgCat.WALK_ANIM + RpgCat.R).frames[0].px
            if (coat > 0) assertTrue("robe $coat", px.none { it == grey })
        }
        // Dix minutes de bande : l'équipe marche une seconde sur cinq, un boss de temps en temps, on le touche parfois.
        val cat = RpgCat(art)
        val screen = PxScreen(240, 76, 76)
        val random = java.util.Random(7)
        var walking = false
        var clock = 0f
        repeat(36_000) { k ->
            val dt = 1f / 60f
            clock += dt
            if (clock > (if (walking) 1.1f else 2f + random.nextFloat() * 8f)) { walking = !walking; clock = 0f }
            cat.step(dt, walking, random.nextInt(4) == 0)
            if (k % 900 == 0) cat.poke()
            screen.clear(0)
            cat.draw(screen, 120, 66, true, k * dt)
            // Ni son corps ni son papillon ne sortent de son coin de plus de quelques pixels.
            for (y in 0 until 76) for (x in 0 until 240) if (screen.buf[y * 240 + x] != 0)
                assertTrue("pixel en $x hors du coin", x in 120 - RpgCat.ZONE_W / 2 - 40..120 + RpgCat.ZONE_W / 2 + 40)
        }
    }

    @Test
    fun `les six mondes ont leurs huit monstres du pack`() {
        val art = art()
        for (w in RpgWorld.ALL.indices) {
            val seen = HashSet<Int>()
            for (foe in RpgFoe.COMMON + RpgFoe.KING) for (floor in intArrayOf(1, 51)) for (pick in 0..3) {
                val look = art.foe(w, foe, floor, pick = pick)
                val acts = look.acts!!
                assertTrue("monde $w, $foe", look.anim.restH > 8 && acts.walk.frames.isNotEmpty() && acts.attacks[0].frames.isNotEmpty() && acts.deaths[0].frames.isNotEmpty())
                assertTrue(acts.hits.all { it in 0f..1f })
                // Il tient dans la bande (76 pixels), une fois ramené à ses pixels de bande.
                assertTrue("monde $w, $foe trop grand : ${look.restH}", look.restH + look.lift <= 80)
                seen += look.anim.frames[0].px.contentHashCode()
                // La carte : son repos seul, sans tout décoder.
                assertTrue(art.foe(w, foe, floor, small = true).anim.restH <= 80)
            }
            // Huit places, huit dessins différents (plus les zombies et les succubes qui en ont plusieurs).
            assertTrue("monde $w : ${seen.size}", seen.size >= 8)
        }
        // Le bestiaire : chaque dessin de chaque monstre bouge au repos, et deux dessins d'une même place diffèrent.
        val full = RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), { read(listOf(RpgArt.ZOMBIE_PACK)) }, read(RpgArt.NEW_PACKS),
            critterSource = { read(listOf(RpgArt.CRITTER_PACK)) }, hordeSource = { read(listOf(RpgArt.HORDE_PACK)) })
        for (b in 0 until RpgRules.BEASTS) {
            val drawn = HashSet<Int>()
            for (d in 0 until RpgRules.drawings(b)) {
                val idle = full.beastIdle(b, d).anim
                assertTrue("monstre $b, dessin $d", idle.frames.isNotEmpty())
                drawn += idle.frames[0].px.contentHashCode()
            }
            assertEquals("monstre $b", RpgRules.drawings(b), drawn.size)
        }
        // Les zombies alternent d'un combat à l'autre.
        val zombies = (0..3).map { art.foe(2, RpgFoe.COMMON[4], 1, pick = it).anim.frames[0].px.contentHashCode() }.toSet()
        assertEquals(4, zombies.size)
        // La guerrière (Forêt sombre, un combat sur deux avec l'araignée) passe sur la couche fine.
        assertEquals(2, art.foe(1, RpgFoe.KING, 1, pick = 1).fine)
        assertEquals(1, art.foe(1, RpgFoe.KING, 1, pick = 0).fine)
        // La Prairie du pack Mattz : ordinaires aux trois quarts, boss à leur taille, chacun avec un second dessin.
        assertEquals(4, art.foe(0, RpgFoe.COMMON[0], 1).fine)
        val bosses = (0..1).map { art.foe(0, RpgFoe.KING, 1, pick = it).anim.frames[0].px.contentHashCode() }.toSet()
        assertEquals(2, bosses.size)
        // Le bestiaire : huit noms par monde.
        assertEquals(6, art.ghBeast(RpgRules.EXTRA))
        assertEquals(7, art.ghBeast(RpgRules.EXTRA + 1))
        assertEquals(4, art.ghBeast(4))
        assertEquals(8, art.ghBeast(RpgRules.WORLD_BEASTS))
        assertEquals(5 * 8 + 7, art.ghBeast(RpgRules.EXTRA + 11))
    }

    @Test
    fun `les habits d avant des heros`() {
        val art = art()
        val s = RpgState()
        // Lui : le chevalier à cape ou celui du pack FreeKnight ; elle : la bretteuse ou Shaia. Chacun le sien, sans toucher l'autre.
        for ((who, skin) in listOf(0 to RpgArt.SKIN_KNIGHT, 0 to RpgArt.SKIN_FREE_KNIGHT, 1 to RpgArt.SKIN_KNIGHT, 1 to RpgArt.SKIN_SHAIA)) {
            val other = 1 - who
            val before = art.hero(s, other).idle.frames[0].px.contentHashCode()
            s.heroSkin[who] = skin
            val look = art.hero(s, who)
            assertTrue(look.idle.frames.isNotEmpty() && look.run.frames.isNotEmpty() && look.slash.frames.isNotEmpty() && look.hurt.frames.isNotEmpty())
            assertTrue(look.matches(s))
            assertEquals(before, art.hero(s, other).idle.frames[0].px.contentHashCode())
            s.heroSkin[who] = 0
        }
        // Une valeur trop grande revient au dernier habit de chacun.
        s.heroSkin[1] = 9
        assertTrue(art.hero(s, 1).idle.frames.isNotEmpty())
    }

    @Test
    fun `Shaia a toutes ses animations, ses zones, et suit son equipement`() {
        val art = art()
        val s = RpgState()
        s.heroSkin[1] = RpgArt.SKIN_SHAIA
        val nue = art.hero(s, 1)
        assertEquals(RpgArt.SHAIA_GRAIN, nue.grain, 0f)
        // Les quatre coups classiques et toutes les spéciales se décodent ; la parade, la relevée, le charme aussi.
        val coups = HashSet<PxAnim>()
        for (n in 0 until 400) coups += nue.slashOf(n, .5f)
        assertEquals(RpgArt.SHAIA_SLASHES.size + RpgArt.SHAIA_SPECIALS.size, coups.size)
        for (a in listOf(nue.guard, nue.rise, nue.charm, nue.fall)) assertTrue(a != null && a.frames.isNotEmpty())
        // Sans spéciales, seuls les classiques sortent.
        val classiques = (0 until 200).map { nue.slashOf(it, 0f) }.toSet()
        assertEquals(RpgArt.SHAIA_SLASHES.size, classiques.size)
        // Une armure change son maillot, mais pas sa peau.
        s.equippedHer[RpgSlot.ARMOR.ordinal] = item(7, RpgSlot.ARMOR, 2)
        val vetue = art.hero(s, 1)
        assertTrue(!vetue.matches(RpgState().also { it.heroSkin[1] = RpgArt.SKIN_SHAIA }))
        val avant = nue.idle.frames[0].px; val apres = vetue.idle.frames[0].px
        assertTrue(avant.indices.any { avant[it] != apres[it] })
        val peau = 0xFFF9CCB5.toInt()
        assertTrue(avant.indices.filter { avant[it] == peau }.all { apres[it] == peau })
    }
}
