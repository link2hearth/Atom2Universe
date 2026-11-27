package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgFindKind
import com.Atom2Universe.app.crypto.rpg.engine.RpgFinds
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les découvertes : la partie commence petite, le calendrier garantit ses rendez-vous, le tirage reste au hasard. */
class RpgFindsTest {

    private fun prairie(kind: RpgFindKind) = RpgFinds.looks(0, kind)

    @Test
    fun `une partie neuve commence avec trois monstres et un boss de la Prairie`() {
        val s = RpgEngine(RpgState()).state
        assertEquals(listOf(0), s.worldsOpen)
        assertEquals(RpgFinds.START_MONSTERS, s.finds.count { !RpgFinds.isBoss(it) })
        assertEquals(RpgFinds.START_BOSSES, s.finds.count { RpgFinds.isBoss(it) })
        assertTrue("tout vient de la Prairie", s.finds.all { RpgRules.beastWorld(RpgFinds.beastOf(it)) == 0 })
        assertTrue("rien n'attend de révélation au départ", s.findNew.isEmpty() && s.findFresh.isEmpty())
    }

    @Test
    fun `le tirage du depart change d une partie a l autre`() {
        val starts = (1..12).map { seed -> RpgState().also { it.rng = 0x51A7L * seed + 1 }.let { RpgEngine(it).state.finds.toSet() } }.toSet()
        assertTrue("au moins trois départs différents sur douze", starts.size >= 3)
    }

    @Test
    fun `les rendez-vous passes sont garantis et la Prairie s epuise avant l invasion`() {
        val e = RpgEngine(RpgState())
        val s = e.state
        val floor = 160
        s.maxFloor = floor
        e.offline(3600)
        val monsters = (0..200).count { RpgFinds.last(RpgFindKind.MONSTER, it) <= floor }
        val bosses = (0..200).count { RpgFinds.last(RpgFindKind.BOSS, it) <= floor }
        assertEquals(monsters, s.findDone[RpgFindKind.MONSTER.ordinal])
        assertEquals(bosses, s.findDone[RpgFindKind.BOSS.ordinal])
        assertTrue("tous les monstres de la Prairie avant ceux d'un autre monde", prairie(RpgFindKind.MONSTER).all { it in s.finds })
        val prairieLeft = prairie(RpgFindKind.MONSTER).size - RpgFinds.START_MONSTERS
        if (monsters > prairieLeft) assertEquals("un monde a envahi la Prairie", 2, s.worldsOpen.size)
        assertEquals("chaque découverte attend de paraître sur la bande", monsters + bosses, s.findFresh.size)
        assertTrue("rien n'est révélé avant d'avoir été battu", s.findNew.isEmpty())
        for (look in s.findFresh) assertEquals("l'absence ne bat pas une découverte", 0L, s.killsOf(RpgFinds.beastOf(look), RpgFinds.drawingOf(look)))
    }

    @Test
    fun `les monstres de la bande viennent tous des decouvertes`() {
        val e = RpgEngine(RpgState())
        val s = e.state
        repeat(20 * 60 * 20) { e.step(.05f); e.events.clear(); if (e.phase == RpgEngine.Phase.FIGHT && e.foe.boss) e.tap() }
        for (w in 0 until RpgRules.FOE_WORLDS) for (kind in RpgFindKind.ALL) for (look in RpgFinds.looks(w, kind)) {
            if (look !in s.finds) assertEquals("jamais battu sans être découvert", 0L, s.killsOf(RpgFinds.beastOf(look), RpgFinds.drawingOf(look)))
        }
        assertTrue("le héros a bien combattu", s.kills > 50)
    }

    @Test
    fun `une decouverte n est revelee qu apres sa premiere victoire`() {
        val e = RpgEngine(RpgState())
        val s = e.state
        s.maxFloor = 40
        e.offline(60)
        val waiting = s.findFresh.toList()
        assertTrue(waiting.isNotEmpty())
        var guard = 0
        while (s.findFresh.isNotEmpty() && guard++ < 20 * 60 * 120) {
            if (e.phase == RpgEngine.Phase.FIGHT && e.isNewFoe()) assertTrue("ce qui se bat avec « Nouveau ! » attend encore", e.comingLook() in s.findFresh)
            e.step(.05f); e.events.clear(); if (e.phase == RpgEngine.Phase.FIGHT) e.tap()
        }
        for (look in waiting) if (look !in s.findFresh) {
            assertTrue("battue, elle attend sa révélation", look in s.findNew)
            assertTrue(s.killsOf(RpgFinds.beastOf(look), RpgFinds.drawingOf(look)) > 0)
        }
        assertTrue("au moins une découverte a été battue", waiting.any { it in s.findNew })
    }

    @Test
    fun `son tri s applique aux decouvertes`() {
        // Les dessins mis à la poubelle ne se découvrent plus ; les nouveaux venus (squelette, Elementals, liche) oui.
        val all = (0 until RpgRules.FOE_WORLDS).flatMap { w -> RpgFindKind.ALL.flatMap { RpgFinds.looks(w, it) } }
        assertTrue(all.none { RpgFinds.retired(RpgFinds.beastOf(it), RpgFinds.drawingOf(it)) })
        assertEquals(6, (0 until RpgRules.BEASTS).sumOf { b -> if (RpgRules.beastWorld(b) < 0) 0 else (0 until RpgRules.drawings(b)).count { RpgFinds.retired(b, it) } })
        assertEquals(1, RpgFinds.looks(RpgRules.NEWCOMER_WORLD, RpgFindKind.MONSTER).size)
        assertEquals(9, RpgFinds.looks(RpgRules.NEWCOMER_WORLD, RpgFindKind.BOSS).size)
        // Tout finit par se découvrir, nouveaux venus compris.
        val e = RpgEngine(RpgState())
        e.state.maxFloor = 5000
        e.offline(3600)
        assertEquals(all.toSet(), e.state.finds.toSet())
        assertEquals(RpgRules.FOE_WORLDS, e.state.worldsOpen.size)
    }

    @Test
    fun `la sauvegarde garde les decouvertes par leur cle`() {
        val e = RpgEngine(RpgState())
        e.state.maxFloor = 90
        e.offline(3600)
        e.state.findNew += e.state.findFresh.removeAt(0)
        e.state.findNew += e.state.findFresh.removeAt(0)
        e.seenFind(e.state.findNew.first())
        val back = RpgCodec.read(RpgCodec.write(e.state))
        assertEquals(e.state.finds.toList(), back.finds.toList())
        assertEquals(e.state.findNew, back.findNew)
        assertEquals(e.state.findFresh, back.findFresh)
        assertEquals(e.state.findDone.toList(), back.findDone.toList())
        assertEquals(e.state.worldsOpen, back.worldsOpen)
        for (look in back.finds) assertEquals(look, RpgFinds.parse(RpgFinds.key(look)))
    }
}
