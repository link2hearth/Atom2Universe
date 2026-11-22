package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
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

    private fun art() = RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), piecesSource = read(listOf(RpgArt.PIECES_PACK)))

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
                val look = art.hero(state, who)
                assertTrue(look.matches(state))
                assertTrue("habillé, il couvre plus que nu", opaque(look) > bare)
                assertEquals(6, look.slash.frames.size)
                assertEquals(4, look.hurt.frames.size)
                assertEquals(7, look.fall!!.frames.size)
                assertTrue(look.ownTrail)
                // Trois coups qui tournent : le coup du pack, le retour, le coup sauté.
                assertTrue(look.slashOf(0) !== look.slashOf(1) && look.slashOf(1) !== look.slashOf(2) && look.slashOf(3) === look.slashOf(0))
            }
        }
    }
}
