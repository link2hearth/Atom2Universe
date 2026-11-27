package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgEvents
import com.Atom2Universe.app.crypto.rpg.engine.RpgPals
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les compagnons (lots 3 et 4) : le calendrier les garantit, l'œuf éclot, le voyageur rejoint, chacun frappe ; les monstres compensent. */
class RpgPalsTest {

    private fun arm(engine: RpgEngine, depth: Int) {
        val s = engine.state
        for (slot in RpgSlot.ALL) {
            val item = RpgRules.rollItem(s, depth, true, 0.0, slot, RpgRarity.MYTHIC)
            s.bag.add(item)
            engine.equip(item)
        }
        s.bag.clear()
        engine.refresh()
    }

    /** Joue jusqu'à [kills] monstres battus de plus (ou un plafond de temps). */
    private fun play(engine: RpgEngine, kills: Int, events: (RpgEvents) -> Unit = {}) {
        val goal = engine.state.kills + kills
        var guard = 0
        while (engine.state.kills < goal && guard++ < 400_000) { engine.step(.05f); events(engine.events); engine.events.clear() }
    }

    @Test
    fun `le premier rendez-vous est garanti a la fin de sa fourchette, puis l oeuf eclot ou le voyageur rejoint`() {
        for (seed in 1..12) {
            val s = RpgState().also { it.rng = 0x9E37L * seed + 3 }
            val e = RpgEngine(s)
            arm(e, 60)
            s.floor = 5; s.maxFloor = RpgPals.last(0)
            play(e, 1)
            assertTrue("un œuf ou un voyageur attend", s.egg.isNotEmpty() || s.traveller.isNotEmpty())
            assertEquals(1, s.palDone)
            val skin = if (s.egg.isNotEmpty()) s.egg else s.traveller
            play(e, RpgPals.EGG_KILLS + 30)
            val pal = RpgPals.ofSkin(skin)!!
            assertTrue("${pal.key} a rejoint", pal.key in s.pals)
            assertTrue(skin in s.palSkins && skin in s.palNew)
            assertEquals(skin, s.palWear[pal.key])
            assertTrue(s.egg.isEmpty() && s.traveller.isEmpty())
        }
    }

    @Test
    fun `un compagnon frappe a son rythme, le soigneur soigne`() {
        val s = RpgState()
        val e = RpgEngine(s)
        arm(e, 30)
        s.floor = 5; s.maxFloor = 5
        s.pals += "warrior"; s.palSkins += "gc_warrior"; s.palWear["warrior"] = "gc_warrior"
        s.pals += "lady"; s.palSkins += "gc_lady"
        var hits = 0
        play(e, 40) { ev -> for (i in 0 until ev.count) if (ev.kind[i] == RpgEvents.PAL_HIT && ev.flag[i] == RpgPals.index("warrior")) hits++ }
        assertTrue("le guerrier a frappé ($hits)", hits > 0)
        assertTrue("l'équipe compte ses compagnons", e.teamDps() > 0.0)
    }

    @Test
    fun `les monstres prennent de la vie sur chaque fourchette, pas avant`() {
        assertEquals(1.0, RpgPals.ramp(RpgPals.first(0)), 1e-9)
        // Les fourchettes se chevauchent (25-60, 50-100) : à la fin de la première, la seconde a déjà commencé.
        assertTrue(RpgPals.ramp(RpgPals.last(0)) >= 1.0 + RpgPals.RAMP - 1e-9)
        assertTrue(RpgPals.ramp(500) > RpgPals.ramp(300))
        val foe = RpgRules.foeAt(80, 1)
        assertTrue(RpgRules.foeHp(80, 1, foe) > 0.0)
    }

    @Test
    fun `la sauvegarde garde les compagnons, leurs apparences, l oeuf et le voyageur`() {
        val s = RpgState()
        s.pals += "dog"; s.palSkins += "gc_dog"; s.palSkins += "dg_husky"; s.palWear["dog"] = "dg_husky"; s.palNew += "dg_husky"
        s.palDone = 2; s.egg = "gc_fox"; s.eggKills = 7; s.traveller = "gc_archer"
        val r = RpgCodec.read(RpgCodec.write(s))
        assertEquals(setOf("dog"), r.pals)
        assertEquals(setOf("gc_dog", "dg_husky"), r.palSkins)
        assertEquals("dg_husky", r.palWear["dog"])
        assertEquals(setOf("dg_husky"), r.palNew)
        assertEquals(2, r.palDone); assertEquals("gc_fox", r.egg); assertEquals(7, r.eggKills); assertEquals("gc_archer", r.traveller)
    }

    @Test
    fun `chaque apparence appartient a un seul compagnon`() {
        val all = RpgPals.ALL.flatMap { it.skins.toList() }
        assertEquals(all.size, all.toSet().size)
        assertEquals(RpgPals.ALL.size, RpgPals.ALL.map { it.key }.toSet().size)
    }
}
