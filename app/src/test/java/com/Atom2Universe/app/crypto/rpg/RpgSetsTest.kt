package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgAffix
import com.Atom2Universe.app.crypto.rpg.engine.RpgCatalog
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgEvents
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSets
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgSpell
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Garde-fous des sets (28/11/2026) : un seul palier, un bonus de stat à 2 pièces, un sort à 3, compté une fois. */
class RpgSetsTest {

    private fun set(key: String) = RpgSets.ALL.indexOfFirst { it.key == key }.also { assertTrue(key, it >= 0) }

    /** Un héros vêtu d'une Commune à chaque emplacement ; les [count] premières du set [k]. */
    private fun dressed(k: Int, count: Int): RpgState {
        val s = RpgState()
        for ((n, slot) in RpgSlot.ALL.withIndex()) {
            val item = RpgRules.rollItem(s, 1, true, 0.0, slot, RpgRarity.COMMON)
            item.set = if (n < count) k else -1
            s.equipped[slot.ordinal] = item
        }
        return s
    }

    private fun attack(s: RpgState): Double = RpgRules.stats(s, RpgStats()).attack

    @Test
    fun ordinarySetGivesItsBonusFromTwoPieces() {
        val k = set("foret_chasseur")
        assertEquals(RpgAffix.ATTACK, RpgSets.ALL[k].affix)
        val s = dressed(k, 1)
        val base = attack(s)
        // Les mêmes pièces, la seconde passée dans le set : l'attaque monte de 6 points de pourcentage.
        s.equipped[RpgSlot.ALL[1].ordinal]!!.set = k
        val more = attack(s)
        assertTrue("bonus attendu : $base -> $more", more > base * 1.04 && more < base * 1.08)
        s.equipped[RpgSlot.ALL[1].ordinal]!!.set = -1
        assertEquals(base, attack(s), 1e-9)
    }

    @Test
    fun godSetCastsItsSpellWithThreePiecesOnly() {
        val k = set("volcan_anubis")
        assertEquals(RpgSpell.HIT, RpgSets.ALL[k].spell)
        assertEquals(3, RpgSets.ALL[k].need)
        assertEquals(0, RpgRules.stats(dressed(k, 2), RpgStats()).spellCount)
        val s = dressed(k, 3)
        val st = RpgRules.stats(s, RpgStats())
        assertEquals(1, st.spellCount)
        assertEquals(k, st.spells[0])
        // Le sort part en combat. Le moteur redonne leur set aux pièces d'après le catalogue : celui-ci garde le leur.
        val marks = s.equipped.filterNotNull().associate { it.id to it.set }
        val engine = RpgEngine(s)
        engine.catalog = object : RpgCatalog by RpgCatalog.Plain {
            override fun set(item: RpgItem): Int = marks[item.id] ?: -1
        }
        var casts = 0
        var t = 0f
        while (t < 30f) {
            engine.step(.05f); t += .05f
            val e = engine.events
            for (i in 0 until e.count) if (e.kind[i] == RpgEvents.SPELL && e.flag[i] == k) casts++
            e.clear()
        }
        assertTrue("le sort d'Anubis doit partir : $casts", casts >= 3)
    }

    @Test
    fun everySetCanBeCompleted() {
        for (set in RpgSets.ALL) {
            assertTrue(set.key, set.size >= set.need)
            assertTrue(set.key, (set.affix == null) != (set.spell == null))
            if (set.affix != null) assertEquals(set.key, 2, set.need) else assertEquals(set.key, 3, set.need)
        }
    }
}
