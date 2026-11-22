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

    private fun art() = RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), piecesSource = read(RpgArt.NEW_PACKS))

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
                state.bootsShown = n % 3 == 0
                state.capeShown[who] = n % 4 != 1
                val look = art.hero(state, who)
                assertTrue(look.matches(state))
                // La cape : cachée ou montrée, le héros se rhabille ; son bouton la montre à sa couleur.
                state.capeShown[who] = !state.capeShown[who]
                assertTrue(!look.matches(state))
                state.capeShown[who] = !state.capeShown[who]
                val cape = art.capeIcon(state, who)!!
                assertTrue(cape.w in 4..40 && cape.h in 8..60 && cape.px.any { it != 0 })
                // Elle : bottes montrées, ses cuissardes remplacent la jupe ; le changement la rhabille. Lui ne change pas.
                state.bootsShown = !state.bootsShown
                assertEquals(who == 0, look.matches(state))
                state.bootsShown = !state.bootsShown
                // (Sans rien, elle a sa jupe, plus large que des cuissardes : la comparaison ne vaut qu'en robe.)
                if (who == 0 || !state.bootsShown) assertTrue("habillé, il couvre plus que nu", opaque(look) > bare)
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
        // La sorcière et le Krampus passent sur la couche fine ; le Krampus a une marche inventée (son repos qui se balance).
        assertEquals(2, art.petFine(RpgPet.SCARAB.ordinal))
        assertEquals(2, art.petFine(RpgPet.PENGUIN.ordinal))
        assertEquals(art.petIdle(RpgPet.PENGUIN.ordinal).frames.size * 2, art.pet(RpgPet.PENGUIN.ordinal).frames.size)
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
                // Le bestiaire et la carte : son repos seul, sans tout décoder.
                assertTrue(art.foe(w, foe, floor, rest = true).anim.frames.isNotEmpty())
                assertTrue(art.foe(w, foe, floor, small = true).anim.restH <= 80)
            }
            // Huit places, huit dessins différents (plus les zombies et les succubes qui en ont plusieurs).
            assertTrue("monde $w : ${seen.size}", seen.size >= 8)
        }
        // Les zombies alternent d'un combat à l'autre.
        val zombies = (0..3).map { art.foe(2, RpgFoe.COMMON[4], 1, pick = it).anim.frames[0].px.contentHashCode() }.toSet()
        assertEquals(4, zombies.size)
        // La guerrière passe sur la couche fine, une fois et demie plus grande qu'avant.
        val old = RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS))
        val big = art.foe(0, RpgFoe.KING, 1)
        assertEquals(2, big.fine)
        assertEquals(old.foe(0, RpgFoe.KING, 1).restH * 3 / 2, big.restH)
        // Dans le style actuel, les deux nouveaux ordinaires sont les deux premiers, plus sombres ; tous les mondes en ont.
        for (w in RpgWorld.ALL.indices) for (foe in RpgFoe.COMMON) assertTrue(old.foe(w, foe, 1).anim.frames.isNotEmpty())
        // Le bestiaire : huit noms par monde.
        assertEquals(6, art.ghBeast(RpgRules.EXTRA))
        assertEquals(7, art.ghBeast(RpgRules.EXTRA + 1))
        assertEquals(4, art.ghBeast(4))
        assertEquals(8, art.ghBeast(RpgRules.WORLD_BEASTS))
        assertEquals(5 * 8 + 7, art.ghBeast(RpgRules.EXTRA + 11))
        assertEquals(-1, old.ghBeast(0))
    }
}
