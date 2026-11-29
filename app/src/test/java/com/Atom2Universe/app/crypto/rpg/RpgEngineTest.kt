package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgAffix
import com.Atom2Universe.app.crypto.rpg.engine.RpgCatalog
import com.Atom2Universe.app.crypto.rpg.engine.RpgChest
import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgElement
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgEvents
import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgPower
import com.Atom2Universe.app.crypto.rpg.engine.RpgRarity
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgStat
import com.Atom2Universe.app.crypto.rpg.engine.RpgStats
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * Garde-fous de l'idle RPG : la forge ne casse rien, le butin suit ses règles, le hors ligne reste en dessous du direct.
 * Depuis le 27/11/2026 : un seul héros (♂/♀ ne change que l'apparence), un seul monde aux étages sans fin, une note
 * fixe pour chaque pièce, des tirages dont la fenêtre monte avec la rareté.
 */
class RpgEngineTest {

    /** Un joueur qui équipe ce qui est meilleur, améliore ce qu'il porte et démonte le reste. */
    private fun play(engine: RpgEngine, seconds: Int, manage: Boolean = true) {
        var t = 0f; var wait = 0f
        while (t < seconds) {
            engine.step(.05f); engine.events.clear(); t += .05f; wait -= .05f
            if (manage && wait <= 0f) {
                wait = 15f
                val s = engine.state
                for (item in s.bag.toList()) if (engine.isBetter(item)) engine.equip(item)
                for (item in s.bag.toList()) engine.dismantle(item)
                var again = true
                while (again) {
                    val target = RpgSlot.ALL.filter { engine.canUpgrade(it) }.minByOrNull { s.forges[it.ordinal] }
                    again = target != null && engine.upgrade(target) != RpgEngine.Forge.REFUSED
                }
            }
        }
    }

    /** Un héros taillé pour la profondeur [depth] : tout son équipement en Mythique de ce niveau. */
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

    /**
     * Un héros qui encaisse tout mais ne frappe presque pas, au combat à l'étage 400 : casque, armure, bottes, bouclier
     * et amulette Mythiques du niveau 3000, sans arme ; un anneau Mythique du niveau 1 portant les lignes [lines].
     */
    private fun tank(vararg lines: Pair<RpgAffix, Double>): RpgEngine {
        val s = RpgState()
        for (slot in listOf(RpgSlot.HELMET, RpgSlot.ARMOR, RpgSlot.BOOTS, RpgSlot.SHIELD, RpgSlot.AMULET))
            s.equipped[slot.ordinal] = RpgItem(s.nextId++, slot, RpgRarity.MYTHIC, 3000, 0, IntArray(0), DoubleArray(0))
        s.equipped[RpgSlot.RING.ordinal] = RpgItem(s.nextId++, RpgSlot.RING, RpgRarity.MYTHIC, 1, 0,
            IntArray(lines.size) { lines[it].first.ordinal }, DoubleArray(lines.size) { lines[it].second })
        s.floor = 400; s.maxFloor = 400
        val engine = RpgEngine(s)
        while (engine.phase != RpgEngine.Phase.FIGHT) engine.step(.05f)
        engine.events.clear()
        return engine
    }

    /** Tape deux fois par pas pendant [seconds] (ou jusqu'à la fin du combat) : les touchers comptés, leurs dégâts, le temps. */
    private fun hammer(engine: RpgEngine, seconds: Float): Triple<Int, Double, Float> {
        var taps = 0; var tapped = 0.0; var t = 0f
        while (t < seconds && engine.phase == RpgEngine.Phase.FIGHT) {
            engine.tap(); engine.tap()
            engine.step(.05f); t += .05f
            for (i in 0 until engine.events.count) if (engine.events.kind[i] == RpgEvents.HERO_HIT && engine.events.flag[i] == RpgEvents.TAP) { taps++; tapped += engine.events.value[i] }
            engine.events.clear()
        }
        return Triple(taps, tapped, t)
    }

    // ── Forge, runes, refonte, parchemins ─────────────────────────────────────────────────────

    @Test
    fun `la forge d'un emplacement ne casse rien et la garantie finit par passer`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val sword = RpgRules.rollItem(state, 10, false, 0.0, RpgSlot.WEAPON, RpgRarity.MYTHIC)
        state.bag.add(sword)
        assertTrue(engine.equip(sword))
        var attempts = 0; var fails = 0
        val k = RpgSlot.WEAPON.ordinal
        while (state.forges[k] < 20 && attempts < 400) {
            state.gold = 1e30; state.ore = 1_000_000.0; state.dust = 1_000_000.0
            val before = state.forges[k]
            when (engine.upgrade(RpgSlot.WEAPON)) {
                RpgEngine.Forge.SUCCESS -> assertEquals(before + 1, state.forges[k])
                RpgEngine.Forge.FAILED -> { fails++; assertEquals(before, state.forges[k]) }
                RpgEngine.Forge.REFUSED -> throw AssertionError("refusé avec des ressources illimitées")
            }
            assertSame(sword, state.equippedIn(RpgSlot.WEAPON))
            attempts++
        }
        assertEquals("la forge n'a pas de plafond", 20, state.forges[k])
        assertTrue("des échecs doivent arriver au-delà de +5", fails > 0)
        // Garantie : après assez d'échecs la chance atteint 100 %.
        assertEquals(100, RpgRules.forgeChance(14, 90))
        assertEquals("seul l'emplacement forgé a bougé", 20, state.forges.sum())
        // Chaque niveau coûte plus que le précédent, mais de moins en moins vite : ça ne s'arrête jamais.
        for (f in 0 until 60) assertTrue(RpgRules.forgeOre(f + 1) > RpgRules.forgeOre(f))
        assertTrue(RpgRules.forgeOre(40).toDouble() / RpgRules.forgeOre(39) < RpgRules.forgeOre(5).toDouble() / RpgRules.forgeOre(4))
    }

    @Test
    fun `une pierre runique monte une piece sans depasser le plus haut etage atteint`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        state.maxFloor = 40
        // Une ligne en pour cent et une en points : seule la seconde suit le niveau.
        val sword = RpgItem(state.nextId++, RpgSlot.WEAPON, RpgRarity.RARE, 1, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal, RpgAffix.ATTACK_POINTS.ordinal), doubleArrayOf(5.0, 20.0))
        state.bag.add(sword)
        val bonuses = sword.bonusValues.copyOf()
        val percent = sword.affix(0); val points = sword.affix(1)
        val base = sword.base(); val note = RpgRules.note(sword)
        // Le potentiel : la note de la pièce montée au plus haut étage atteint.
        assertEquals(RpgRules.note(sword, 40), engine.potential(sword), 1e-9)
        // Sans pierre, rien.
        assertTrue(!engine.canEngrave(sword, 1) && !engine.engrave(sword, 1))
        state.runes[1] = 1; state.runes[3] = 2
        assertTrue(engine.engrave(sword, 1))
        assertEquals("+10 niveaux", 11, sword.level)
        assertEquals("la pierre est dépensée", 0, state.runes[1])
        assertTrue("plus forte qu'avant", sword.base() > base)
        assertTrue("sa note monte", RpgRules.note(sword) > note)
        assertTrue("les bonus tirés à la chute ne changent pas", bonuses.contentEquals(sword.bonusValues))
        // +50 depuis le niveau 11 : arrêtée à l'étage 40, le plus haut atteint.
        assertTrue(engine.engrave(sword, 3))
        assertEquals(40, sword.level)
        assertEquals(1, state.runes[3])
        // Un pourcentage reste ce qu'il était ; les points grandissent comme la stat de base.
        assertEquals(percent, sword.affix(0), 1e-9)
        assertTrue(sword.affix(1) > points)
        assertEquals(Math.round(bonuses[1] * RpgRules.affixGrowth(RpgAffix.ATTACK_POINTS, 40) * 10.0) / 10.0, sword.affix(1), 1e-9)
        assertEquals(RpgRules.note(sword), engine.potential(sword), 1e-9)
        assertTrue("au plafond, la pierre ne sert plus", !engine.canEngrave(sword, 3) && !engine.engrave(sword, 3))
        assertEquals(1, state.runes[3])
        // Le plafond suit le record.
        state.maxFloor = 130
        assertEquals(130, RpgRules.runeCap(state))
        // Les pierres et le niveau gravé sont dans la sauvegarde.
        val again = RpgCodec.read(RpgCodec.write(state))
        assertEquals(1, again.runes[3])
        assertEquals(40, again.bag.single().level)
    }

    @Test
    fun `la forge reste a l'emplacement quand on change de piece`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val old = RpgRules.rollItem(state, 10, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        state.bag.add(old)
        assertTrue(engine.equip(old))
        state.gold = 1e30; state.ore = 1_000_000.0; state.dust = 100_000.0
        repeat(5) { assertEquals(RpgEngine.Forge.SUCCESS, engine.upgrade(RpgSlot.WEAPON)) }
        // Une épée de plus haut étage, une plus basse : la forge de l'emplacement ne compte pas dans la note.
        val better = RpgRules.rollItem(state, 40, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        val worse = RpgRules.rollItem(state, 1, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        state.bag.add(better); state.bag.add(worse)
        assertTrue(engine.isBetter(better))
        assertTrue(!engine.isBetter(worse))
        val before = engine.stats.attack
        assertEquals(1, engine.equipBest())
        assertSame(better, state.equippedIn(RpgSlot.WEAPON))
        assertEquals("la forge n'a pas bougé", 5, state.forges[RpgSlot.WEAPON.ordinal])
        assertTrue("le héros frappe plus fort, forge gardée", engine.stats.attack > before)
        assertEquals("rien d'autre de meilleur dans le sac", 0, engine.equipBest())
        // Un emplacement vide ne se forge pas ; démonter ne rend que le minerai de la rareté.
        assertEquals(RpgEngine.Forge.REFUSED, engine.upgrade(RpgSlot.RING))
        val ore = state.ore
        assertTrue(engine.dismantle(old))
        assertEquals(ore + RpgRules.hauled(RpgRarity.COMMON.ore, old.level), state.ore, 1e-9)
    }

    @Test
    fun `les eclats des pieces demontees paient une piece de la rarete au-dessus`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        // Démonter laisse un éclat de la rareté de la pièce ; une Mythique n'en laisse pas.
        val epic = RpgRules.rollItem(state, 10, false, 0.0, RpgSlot.RING, RpgRarity.EPIC)
        val mythic = RpgRules.rollItem(state, 10, false, 0.0, RpgSlot.RING, RpgRarity.MYTHIC)
        state.bag.add(epic); state.bag.add(mythic)
        assertTrue(engine.dismantle(epic)); assertTrue(engine.dismantle(mythic))
        assertEquals(1, state.shards[RpgRarity.EPIC.ordinal])
        assertEquals(1, state.shards.sum())
        // Six emplacements cochés : le prix de base. Un seul : trois fois plus cher.
        for (i in state.chestAim.indices) state.chestAim[i] = i < 6
        val target = RpgRarity.LEGENDARY.ordinal
        assertEquals(RpgRules.FORGE_COST[target - 1], engine.forgePrice(target))
        for (i in state.chestAim.indices) state.chestAim[i] = i == RpgSlot.BOOTS.ordinal
        assertEquals(RpgRules.FORGE_COST[target - 1] * 3, engine.forgePrice(target))
        // Pas assez d'éclats : rien ne se passe.
        assertNull(engine.forge(target))
        state.shards[RpgRarity.EPIC.ordinal] = engine.forgePrice(target)
        val got = engine.forge(target)
        assertNotNull(got)
        assertEquals(RpgRarity.LEGENDARY, got!!.item!!.rarity)
        assertEquals(RpgSlot.BOOTS, got.item!!.slot)
        assertEquals(0, state.shards[RpgRarity.EPIC.ordinal])
        assertEquals(RpgRules.chestDepth(state), got.item!!.level)
    }

    @Test
    fun `une amelioration refusee ne coute rien`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val helm = RpgRules.rollItem(state, 5, false, 0.0, RpgSlot.HELMET, RpgRarity.RARE)
        state.bag.add(helm)
        assertTrue(engine.equip(helm))
        // La forge ne coûte que du minerai : de l'or ne suffit pas.
        state.gold = 1e9; state.ore = RpgRules.forgeOre(0) - 1
        assertEquals(RpgEngine.Forge.REFUSED, engine.upgrade(RpgSlot.HELMET))
        assertEquals(1e9, state.gold, 0.0)
        assertEquals(RpgRules.forgeOre(0) - 1, state.ore, 1e-9)
        assertEquals(0, state.forges[RpgSlot.HELMET.ordinal])
    }

    @Test
    fun `refondre change un seul bonus et coute de plus en plus cher`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        val ring = RpgRules.rollItem(s, 20, false, 0.0, RpgSlot.RING, RpgRarity.EPIC)
        assertEquals("un bijou a un bonus de plus", RpgRarity.EPIC.bonuses + 1, ring.bonusStats.size)
        s.bag.add(ring)
        assertNull("sans poussière, refusé", engine.reroll(ring, 0))
        val stats = ring.bonusStats.copyOf(); val values = ring.bonusValues.copyOf()
        val first = RpgRules.rerollDust(ring)
        s.dust = first
        // Passer : la poussière est payée, rien ne change.
        val passed = engine.reroll(ring, 1)!!
        assertEquals(0.0, s.dust, 1e-9)
        assertTrue("un autre bonus est proposé", passed.stat != stats[1])
        assertEquals(stats.toList(), ring.bonusStats.toList())
        assertTrue("la refonte suivante coûte plus cher", RpgRules.rerollDust(ring) > first)
        // Garder : le bonus proposé remplace l'ancien.
        s.dust = 1000.0
        val offer = engine.reroll(ring, 1)!!
        assertTrue(engine.keepReforge(ring, offer))
        assertEquals(offer.stat, ring.bonusStats[1]); assertEquals(offer.value, ring.bonusValues[1], 0.0)
        for (i in stats.indices) if (i != 1) { assertEquals(stats[i], ring.bonusStats[i]); assertEquals(values[i], ring.bonusValues[i], 0.0) }
        assertEquals("jamais deux fois le même bonus", ring.bonusStats.size, ring.bonusStats.toSet().size)
        assertNull(engine.reroll(ring, 9))
        // Un tirage au plus haut de sa rareté le reste, sur la nouvelle sorte ; jamais au-delà, même si l'arrondi l'y pousse.
        ring.bonusValues[1] = RpgRules.rollTop(ring.kind(1), ring.rarity)
        val top = engine.reroll(ring, 1)!!
        assertEquals("le plus haut de la rareté est gardé", RpgRules.rollTop(top.kind, ring.rarity), top.value, 0.11)
        assertTrue("jamais au-dessus de la fenêtre de la rareté", top.value <= RpgRules.rollTop(top.kind, ring.rarity) + 1e-9)
    }

    @Test
    fun `un parchemin monte le tirage sans jamais descendre ni depasser la fenetre de sa rarete`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        s.scrolls = 1000
        var used = 0
        for (rarity in listOf(RpgRarity.EPIC, RpgRarity.LEGENDARY, RpgRarity.MYTHIC)) {
            val ring = RpgRules.rollItem(s, 20, false, 0.0, RpgSlot.RING, rarity)
            s.bag.add(ring)
            ring.bonusValues[0] = ring.kind(0).low
            while (engine.canUseScroll(ring, 0)) {
                val before = ring.bonusValues[0]
                assertTrue(engine.useScroll(ring, 0)); used++
                assertTrue("toujours plus haut", ring.bonusValues[0] > before)
                assertTrue("jamais au-delà de la fenêtre", ring.bonusValues[0] <= RpgRules.rollTop(ring.kind(0), rarity))
            }
            assertEquals("plusieurs parchemins mènent au plus haut de la rareté", RpgRules.rollTop(ring.kind(0), rarity), ring.bonusValues[0], 1e-9)
            // Seule une Mythique va jusqu'au maximum de la fourchette.
            assertEquals(rarity == RpgRarity.MYTHIC, ring.bonusValues[0] >= ring.kind(0).high)
        }
        assertEquals(1000 - used, s.scrolls)
        val back = RpgCodec.read(RpgCodec.write(s))
        assertEquals(s.scrolls, back.scrolls)
        assertTrue("sans parchemin, rien", run { s.scrolls = 0; val ring = s.bag[0]; ring.bonusValues[0] = ring.kind(0).low; !engine.canUseScroll(ring, 0) })
    }

    // ── La note et l'équipement ───────────────────────────────────────────────────────────────

    @Test
    fun `la note ne depend que de la piece`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val ring = RpgItem(state.nextId++, RpgSlot.RING, RpgRarity.EPIC, 30, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal, RpgAffix.CRIT.ordinal, RpgAffix.FIND.ordinal, RpgAffix.TAP_RATE.ordinal), doubleArrayOf(5.0, 4.0, 8.0, 0.8))
        state.bag.add(ring)
        val note = RpgRules.note(ring)
        // Ce que porte le héros, la forge de l'emplacement, l'étage et le record ne la changent pas.
        for (slot in RpgSlot.ALL) if (slot != RpgSlot.RING) {
            val item = RpgRules.rollItem(state, 200, true, 0.0, slot, RpgRarity.MYTHIC)
            state.bag.add(item); assertTrue(engine.equip(item))
        }
        state.forges[RpgSlot.RING.ordinal] = 12
        state.floor = 300; state.maxFloor = 300
        engine.refresh()
        assertEquals(note, RpgRules.note(ring), 0.0)
        assertTrue(engine.equip(ring))
        assertEquals(note, RpgRules.note(ring), 0.0)
        assertEquals("la fiche montre la note arrondie", Math.round(note), RpgRules.shownNote(ring))
        assertEquals("la note de l'équipement est la somme des pièces portées",
            state.equipped.sumOf { RpgRules.note(it!!) }, engine.gearNote(), 1e-9)
        // Elle se lit : la rareté, la place dans la fourchette et le niveau la montent.
        fun sword(rarity: RpgRarity, level: Int, kind: RpgAffix, value: Double) =
            RpgItem(0, RpgSlot.WEAPON, rarity, level, 0, intArrayOf(kind.ordinal), doubleArrayOf(value))
        assertTrue(RpgRules.note(sword(RpgRarity.LEGENDARY, 50, RpgAffix.ATTACK, 5.0)) > RpgRules.note(sword(RpgRarity.EPIC, 50, RpgAffix.ATTACK, 5.0)))
        assertTrue(RpgRules.note(sword(RpgRarity.EPIC, 50, RpgAffix.ATTACK, 6.0)) > RpgRules.note(sword(RpgRarity.EPIC, 50, RpgAffix.ATTACK, 5.0)))
        assertTrue(RpgRules.note(sword(RpgRarity.EPIC, 60, RpgAffix.ATTACK, 5.0)) > RpgRules.note(sword(RpgRarity.EPIC, 50, RpgAffix.ATTACK, 5.0)))
        // La trouvaille au maximum compte moins qu'une ligne d'attaque au maximum.
        val bare = RpgRules.note(RpgItem(0, RpgSlot.WEAPON, RpgRarity.EPIC, 50, 0, IntArray(0), DoubleArray(0)))
        val attack = RpgRules.note(sword(RpgRarity.EPIC, 50, RpgAffix.ATTACK, RpgAffix.ATTACK.high)) - bare
        val find = RpgRules.note(sword(RpgRarity.EPIC, 50, RpgAffix.FIND, RpgAffix.FIND.high)) - bare
        assertTrue("trouvaille $find, attaque $attack", find > 0.0 && find < attack)
        // À étage égal, une Légendaire au plus bas de sa fenêtre passe devant une Épique au plus haut de la sienne.
        val kinds = listOf(RpgAffix.ATTACK, RpgAffix.CRIT, RpgAffix.SPEED, RpgAffix.HEALTH)
        fun piece(rarity: RpgRarity, share: Double) = RpgItem(0, RpgSlot.GLOVES, rarity, 80, 0,
            IntArray(rarity.bonuses) { kinds[it].ordinal }, DoubleArray(rarity.bonuses) { RpgRules.bonusAt(kinds[it], share) })
        assertTrue(RpgRules.note(piece(RpgRarity.LEGENDARY, RpgRarity.LEGENDARY.rollLow)) > RpgRules.note(piece(RpgRarity.EPIC, RpgRarity.EPIC.rollHigh)))
    }

    @Test
    fun `la fleche suit la note affichee et respecte les favorites`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        fun sword(value: Double) = RpgItem(state.nextId++, RpgSlot.WEAPON, RpgRarity.RARE, 20, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal, RpgAffix.SPEED.ordinal), doubleArrayOf(value, 3.0))
        val worn = sword(4.0)
        state.bag.add(worn)
        assertTrue("un emplacement vide prend n'importe quelle pièce", engine.isBetter(worn))
        assertTrue(engine.equip(worn))
        val better = sword(6.0); val twin = sword(4.0); val worse = sword(2.0)
        state.bag.addAll(listOf(better, twin, worse))
        assertTrue(RpgRules.shownNote(better) > RpgRules.shownNote(worn))
        assertTrue(engine.isBetter(better))
        assertEquals(RpgRules.shownNote(worn), RpgRules.shownNote(twin))
        assertTrue("à note affichée égale, pas de flèche", !engine.isBetter(twin))
        assertTrue(!engine.isBetter(worse))
        // Une favorite du sac n'est jamais proposée ; une favorite portée n'est jamais remplacée.
        better.favorite = true
        assertTrue(!engine.isBetter(better))
        better.favorite = false; worn.favorite = true
        assertTrue(!engine.isBetter(better))
        assertEquals(0, engine.equipBest())
        assertSame(worn, state.equippedIn(RpgSlot.WEAPON))
    }

    @Test
    fun `equiper le mieux prend la meilleure piece de chaque emplacement`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val weak = RpgRules.rollItem(state, 5, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        val strong = RpgRules.rollItem(state, 30, false, 0.0, RpgSlot.WEAPON, RpgRarity.EPIC)
        val helmet = RpgRules.rollItem(state, 20, false, 0.0, RpgSlot.HELMET, RpgRarity.RARE)
        state.bag.addAll(listOf(weak, strong, helmet))
        val before = engine.stats.power
        assertEquals(2, engine.equipBest())
        assertSame(strong, state.equippedIn(RpgSlot.WEAPON))
        assertSame(helmet, state.equippedIn(RpgSlot.HELMET))
        assertEquals(listOf(weak), state.bag)
        assertTrue(engine.stats.power > before)
        assertEquals("plus rien de mieux dans le sac", 0, engine.equipBest())
    }

    @Test
    fun `equiper le mieux prend la plus haute note, jamais une favorite`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        fun sword(value: Double) = RpgItem(state.nextId++, RpgSlot.WEAPON, RpgRarity.EPIC, 20, 0, intArrayOf(RpgAffix.ATTACK.ordinal), doubleArrayOf(value))
        val low = sword(2.0); val mid = sword(4.0); val top = sword(6.0)
        val star = sword(7.0).also { it.favorite = true }
        val helm = RpgItem(state.nextId++, RpgSlot.HELMET, RpgRarity.COMMON, 1, 0, IntArray(0), DoubleArray(0))
        state.bag.addAll(listOf(low, mid, star, top, helm))
        assertEquals(2, engine.equipBest())
        assertSame(top, state.equippedIn(RpgSlot.WEAPON))
        assertSame(helm, state.equippedIn(RpgSlot.HELMET))
        assertEquals(setOf(low, mid, star), state.bag.toSet())
        assertEquals(0, engine.equipBest())
    }

    @Test
    fun `une favorite reste au sac quoi qu'il arrive`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        // Une arme bien plus forte que celle du départ : sans l'étoile, elle serait proposée.
        val fav = RpgRules.rollItem(s, 60, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        s.bag.add(fav)
        assertTrue(engine.isBetter(fav))
        fav.favorite = true
        assertTrue(!engine.isBetter(fav))
        assertEquals(0, engine.equipBest())
        assertTrue(!engine.dismantle(fav)); assertEquals(0, engine.dismantleAll(listOf(fav)))
        assertTrue(fav in s.bag)
        // La sauvegarde garde l'étoile.
        assertTrue(RpgCodec.read(RpgCodec.write(s)).bag.first { it.id == fav.id }.favorite)
    }

    @Test
    fun `une favorite portee n'est jamais remplacee d'office`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        val worn = RpgRules.rollItem(s, 1, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        s.bag.add(worn); assertTrue(engine.equip(worn))
        worn.favorite = true
        val strong = RpgRules.rollItem(s, 60, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        s.bag.add(strong)
        assertTrue(!engine.isBetter(strong))
        assertEquals(0, engine.equipBest())
        assertSame(worn, s.equipped[RpgSlot.WEAPON.ordinal])
    }

    @Test
    fun `le bouton lui ou elle ne change que l'apparence`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        arm(engine, 80)
        val gear = s.equipped.toList()
        val before = RpgRules.stats(s, RpgStats())
        val tap = engine.tapHit()
        engine.look(1)
        engine.refresh()
        assertEquals(1, s.sex)
        assertEquals("le même équipement", gear, s.equipped.toList())
        assertEquals(before.power, engine.stats.power, 0.0)
        assertEquals(before.hp, engine.stats.hp, 0.0)
        assertEquals(before.attack, engine.stats.attack, 0.0)
        assertEquals(before.defense, engine.stats.defense, 0.0)
        assertEquals(tap, engine.tapHit(), 0.0)
        engine.look(7)
        assertEquals("deux apparences seulement", 1, s.sex)
        assertEquals(1, RpgCodec.read(RpgCodec.write(s)).sex)
        engine.look(0)
        assertEquals(0, s.sex)
    }

    // ── Le butin ──────────────────────────────────────────────────────────────────────────────

    @Test
    fun `chaque rarete a de zero a cinq lignes, une de plus sur l'anneau et l'amulette`() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5), RpgRarity.ALL.map { it.bonuses })
        val s = RpgState()
        for (rarity in RpgRarity.ALL) for (slot in RpgSlot.ALL) repeat(40) {
            val item = RpgRules.rollItem(s, 50, false, 0.0, slot, rarity)
            // La ligne de pouvoir, rare, vient en plus.
            val lines = item.bonusStats.indices.count { item.kind(it) != RpgAffix.POWER }
            val jewel = slot == RpgSlot.RING || slot == RpgSlot.AMULET
            assertEquals("${rarity.name} ${slot.name}", rarity.bonuses + if (jewel) 1 else 0, lines)
            assertEquals("jamais deux fois la même ligne", item.bonusStats.size, item.bonusStats.toSet().size)
        }
    }

    @Test
    fun `les tirages restent dans la fenetre de leur rarete et seule une mythique atteint le maximum`() {
        // Des fenêtres qui montent avec la rareté ; seule la Mythique va jusqu'au bout de la fourchette.
        for (i in 0 until RpgRarity.ALL.size - 1) {
            val a = RpgRarity.ALL[i]; val b = RpgRarity.ALL[i + 1]
            assertTrue(b.rollLow >= a.rollLow && b.rollHigh >= a.rollHigh && a.rollHigh < 1.0)
        }
        assertTrue(RpgRarity.LEGENDARY.rollLow > RpgRarity.COMMON.rollLow && RpgRarity.LEGENDARY.rollHigh > RpgRarity.COMMON.rollHigh)
        assertEquals(1.0, RpgRarity.MYTHIC.rollHigh, 0.0)
        val s = RpgState()
        var maxed = 0
        for (rarity in RpgRarity.ALL) repeat(3000) {
            val item = RpgRules.rollItem(s, 50, true, 0.0, RpgSlot.RING, rarity)
            for (i in item.bonusStats.indices) {
                val kind = item.kind(i); val v = item.bonusValues[i]
                assertTrue("$rarity $kind $v", v >= RpgRules.bonusAt(kind, rarity.rollLow) && v <= RpgRules.rollTop(kind, rarity))
                if (RpgRules.bonusShare(kind, v) >= 1.0) { assertSame("seule une Mythique atteint le maximum", RpgRarity.MYTHIC, rarity); maxed++ }
            }
        }
        assertTrue("des lignes de Mythiques au maximum : $maxed", maxed > 0)
        // Au-dessous de la Mythique, le haut de la fenêtre reste sous le maximum, pour toutes les sortes.
        for (rarity in RpgRarity.ALL) if (rarity != RpgRarity.MYTHIC) for (kind in RpgAffix.ALL) assertTrue("$rarity $kind", RpgRules.rollTop(kind, rarity) < kind.high)
    }

    @Test
    fun `un pourcentage ne grandit pas avec le niveau de la piece, des points si`() {
        val low = RpgItem(1, RpgSlot.RING, RpgRarity.RARE, 1, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal, RpgAffix.CRIT.ordinal, RpgAffix.TAP.ordinal, RpgAffix.ATTACK_POINTS.ordinal, RpgAffix.HEALTH_POINTS.ordinal, RpgAffix.TAP_POINTS.ordinal),
            doubleArrayOf(5.0, 4.0, 20.0, 20.0, 20.0, 20.0))
        for (i in 0..2) {
            assertEquals(low.bonusValues[i], low.affix(i), 1e-9)
            assertEquals("${low.kind(i)} au niveau 301", low.affix(i), low.affix(i, 301), 0.0)
        }
        for (i in 3..5) assertTrue("${low.kind(i)} au niveau 301", low.affix(i, 301) > low.affix(i) * 5)
        // Les points des points de vie se comptent sur sa propre référence, plus grosse que celle de l'attaque.
        assertTrue(low.affix(4) > low.affix(3))
    }

    @Test
    fun `la fenetre de rarete glisse avec l'etage le plus profond atteint`() {
        val state = RpgState()
        fun counts(depth: Int): IntArray {
            val c = IntArray(RpgRarity.ALL.size)
            repeat(100_000) { c[RpgRules.rollRarity(state, depth, false, 0.0).ordinal]++ }
            return c
        }
        val early = counts(1); val late = counts(550)
        for (i in 0 until 4) assertTrue("rareté $i moins fréquente que ${i + 1} au début", early[i] > early[i + 1])
        assertTrue("surtout des Communes au début", early[RpgRarity.COMMON.ordinal] > 60_000)
        assertTrue("peu de Communes à la fin", late[RpgRarity.COMMON.ordinal] < 10_000)
        assertTrue("bien plus d'Épiques à la fin", late[RpgRarity.EPIC.ordinal] > 10 * early[RpgRarity.EPIC.ordinal])
        // Une Légendaire reste possible dès l'étage 1, et elle ne tombe pas en abondance à la fin.
        assertTrue(early[RpgRarity.LEGENDARY.ordinal] > 0)
        assertTrue(late[RpgRarity.LEGENDARY.ordinal] < 3_000)
        assertTrue("la Mythique est possible chez les boss du début", RpgRules.lootShare(1, true, RpgRarity.MYTHIC.ordinal) > 0.0)
        assertTrue(RpgRules.lootShare(100, true, RpgRarity.EPIC.ordinal) > RpgRules.lootShare(100, false, RpgRarity.EPIC.ordinal))
        // La profondeur qui compte est la plus profonde jamais atteinte, et la trouvaille aide au plus deux fois.
        state.maxFloor = 120
        assertEquals(120, RpgRules.luck(state))
        assertTrue(RpgRules.dropChance(50.0) <= RpgRules.DROP_CHANCE * 2.0)
        assertTrue(RpgRules.dropChance(0.5) > RpgRules.DROP_CHANCE)
    }

    @Test
    fun `seules les legendaires et les mythiques portent un pouvoir`() {
        val s = RpgEngine(RpgState()).state
        fun piece(slot: RpgSlot, rarity: RpgRarity) = RpgRules.rollItem(s, 20, false, 0.0, slot, rarity)
        assertTrue(piece(RpgSlot.WEAPON, RpgRarity.LEGENDARY).power >= 0)
        assertTrue("une Épique n'a pas de pouvoir", piece(RpgSlot.RING, RpgRarity.EPIC).power < 0)
    }

    @Test
    fun `le sac plein demonte la piece la moins utile et une meilleure piece n'est pas demontee d'office`() {
        val engine = RpgEngine(RpgState())
        engine.state.autoDismantle = RpgRarity.RARE.ordinal
        play(engine, 1200, manage = false)
        // Le héros est nu : la première pièce de chaque emplacement est forcément meilleure, donc gardée.
        assertTrue("au moins une pièce gardée malgré le démontage automatique", engine.state.bag.isNotEmpty())
        assertTrue("le démontage automatique a rapporté du minerai", engine.state.ore > 0)

        // Sans démontage automatique, tout est gardé jusqu'à ce que le sac soit plein : 50 places, 40 de plus tous les cent étages.
        val hoarder = RpgEngine(RpgState())
        assertEquals(RpgRules.BAG_BASE, hoarder.state.bagRoom)
        // Six heures nu à l'étage 1 (une soixantaine de pièces attendues : trois heures ne suffisaient pas avec toutes les graines).
        play(hoarder, 21_600, manage = false)
        assertTrue("le sac se remplit : ${hoarder.state.bag.size}", hoarder.state.bag.size > 40)
        // Plein, il démonte une pièce à chaque nouvelle pièce : il ne déborde jamais.
        val full = RpgEngine(RpgState())
        full.state.kills = 100
        repeat(RpgRules.BAG_BASE) { full.state.bag.add(RpgRules.rollItem(full.state, 5, false, 0.0, RpgSlot.BOOTS, RpgRarity.COMMON)) }
        val ore = full.state.ore
        play(full, 600, manage = false)
        assertEquals(RpgRules.BAG_BASE, full.state.bag.size)
        assertTrue("le trop-plein est démonté", full.state.ore > ore)
        full.state.maxFloor = 5 * RpgRules.BAG_EVERY + 1
        assertEquals(250, full.state.bagRoom)
        full.state.maxFloor = 5000
        assertEquals("pas plus de cinq agrandissements", 250, full.state.bagRoom)
        // Démonter d'un coup une sélection ne touche que les pièces choisies.
        val keep = hoarder.state.bag.first()
        val gone = hoarder.state.bag.drop(1)
        val dust = hoarder.state.dust
        assertEquals(gone.size, hoarder.dismantleAll(gone))
        assertEquals(listOf(keep), hoarder.state.bag)
        assertTrue(hoarder.state.dust > dust)
    }

    @Test
    fun `le sac plein demonte la piece de plus basse note, jamais une favorite`() {
        val state = RpgState()
        fun boots(level: Int, rarity: RpgRarity) = RpgItem(state.nextId++, RpgSlot.BOOTS, rarity, level, 0, IntArray(0), DoubleArray(0))
        // La plus basse note possible à l'étage 1 (une Commune sans ligne), puis une favorite tout aussi basse.
        val lowest = boots(1, RpgRarity.COMMON)
        val star = boots(1, RpgRarity.COMMON).also { it.favorite = true }
        state.bag.add(lowest); state.bag.add(star)
        // La favorite ne prend pas de place : le sac est plein de ses autres pièces.
        repeat(state.bagRoom - 1) { state.bag.add(boots(300, RpgRarity.MYTHIC)) }
        val engine = RpgEngine(state)
        // Le héros nu bat les monstres de l'étage 1 jusqu'à la première pièce reçue.
        var guard = 0
        while (state.tally.items.sum() == 0L && guard++ < 200_000) { engine.step(.05f); engine.events.clear() }
        assertTrue("une pièce est tombée", state.tally.items.sum() > 0L)
        assertEquals(state.bagRoom, state.bagUsed)
        assertEquals("la favorite en plus", state.bagRoom + 1, state.bag.size)
        assertTrue("la plus basse note est partie", lowest !in state.bag)
        assertTrue("la favorite reste", star in state.bag)
        assertEquals("les meilleures restent", state.bagRoom - 1, state.bag.count { it.rarity == RpgRarity.MYTHIC })
    }

    // ── Progression, combat, touchers ─────────────────────────────────────────────────────────

    @Test
    fun `les chiffres restent petits jusqu'au bout`() {
        // Les étages ne finissent plus : l'étage 600 est déjà loin (les anciens six mondes), l'étage 1000 un an de jeu.
        val boss = RpgRules.foeHp(600, RpgRules.WAVES, RpgFoe.KING)
        assertTrue("vie du boss de l'étage 600 : $boss", boss < 1e9 && boss > 1e3)
        // Toujours plus durs que ce qu'ils lâchent, et de plus en plus : c'est ce qui empêche le jeu de s'emballer.
        for (depth in 1 until 3000) assertTrue(RpgRules.foeOver(depth + 1) > RpgRules.foeOver(depth))
        val far = RpgRules.foeHp(1000, RpgRules.WAVES, RpgFoe.KING)
        assertTrue("vie du boss de l'étage 1000 : $far", far < 1e11)
        val gold = RpgRules.goldFor(1000, RpgFoe.KING)
        assertTrue("or du boss de l'étage 1000 : $gold", gold < 1e8)
        // Une pièce de trente étages plus haut n'écrase pas l'ancienne : une belle rareté se garde.
        val low = RpgItem(1, RpgSlot.WEAPON, RpgRarity.LEGENDARY, 50, 0, IntArray(0), DoubleArray(0))
        val high = RpgItem(2, RpgSlot.WEAPON, RpgRarity.COMMON, 80, 0, IntArray(0), DoubleArray(0))
        assertTrue(low.base() > high.base())
        assertTrue(RpgRules.note(low) > RpgRules.note(high))
    }

    @Test
    fun `un combat ne dure pas plus que la limite et un toucher aide sans faire le travail`() {
        // Un héros qui encaisse tout mais ne frappe presque pas : il ne meurt pas sous les coups, c'est le temps qui l'arrête.
        val engine = tank()
        var fought = 0f; var down = false
        while (!down && fought < 60f) {
            assertTrue(engine.fightLeft() in 0f..1f)
            engine.step(.05f); fought += .05f
            for (i in 0 until engine.events.count) if (engine.events.kind[i] == RpgEvents.HERO_DOWN) down = true
            engine.events.clear()
        }
        assertTrue("il tombe d'épuisement", down)
        assertEquals(RpgRules.FIGHT_LIMIT, fought, .2f)
        assertEquals(RpgEngine.Phase.DOWN, engine.phase)

        // Toucher : au plus tapRate coups par seconde, chacun une part de l'attaque.
        val helped = tank()
        val rate = helped.stats.tapRate
        assertEquals(RpgRules.TAP_RATE, rate, 1e-9)
        val (taps, tapped, t) = hammer(helped, 10f)
        assertTrue("touchers comptés : $taps", taps in (rate * t * 0.8).toInt()..(rate * t).toInt() + 1)
        assertTrue("chacun vaut ce que dit tapHit", tapped / taps in helped.tapHit() * 0.9..helped.tapHit() * 1.1)
        val perSecond = tapped / t
        assertTrue("en s'y mettant on aide", perSecond > 0.0)
        assertTrue("sans faire le travail à la place du héros", perSecond < helped.teamDps())
    }

    @Test
    fun `les trois lignes des touchers montent leurs degats ou leur cadence`() {
        val plain = tank()
        // Les points s'ajoutent à la part de l'attaque ; les pour cent multiplient le tout.
        val points = tank(RpgAffix.TAP_POINTS to 36.0)
        val pts = points.state.equipped[RpgSlot.RING.ordinal]!!.affix(0)
        assertTrue(pts > 0.0)
        assertEquals(plain.tapHit() + pts, points.tapHit(), 1e-9)
        val percent = tank(RpgAffix.TAP to 36.0)
        assertEquals(plain.tapHit() * 1.36, percent.tapHit(), 1e-9)
        assertEquals("le reste du héros ne change pas", plain.stats.attack, percent.stats.attack, 1e-9)
        // La cadence : des touchers en plus par seconde, rien de plus par toucher.
        val fast = tank(RpgAffix.TAP_RATE to 1.2)
        assertEquals(RpgRules.TAP_RATE + 1.2, fast.stats.tapRate, 1e-9)
        assertEquals(plain.tapHit(), fast.tapHit(), 1e-9)
        val slow = hammer(plain, 10f).first
        val quick = hammer(fast, 10f).first
        assertTrue("plus de touchers comptés : $quick contre $slow", quick > slow)
        assertTrue(quick <= (fast.stats.tapRate * 10f).toInt() + 1)
        // Les points des touchers suivent le niveau de la pièce, comme ceux de l'attaque.
        val ring = points.state.equipped[RpgSlot.RING.ordinal]!!
        assertTrue(ring.affix(0, 300) > ring.affix(0))
    }

    @Test
    fun `descendre de dix etages garde le record et ne passe pas sous le premier`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        assertTrue("rien à descendre à l'étage 1", !engine.descend())
        s.floor = 37; s.maxFloor = 37; s.pushing = false
        assertTrue(engine.descend())
        assertEquals(37 - RpgRules.DESCEND, s.floor)
        assertEquals("le record ne bouge pas", 37, s.maxFloor)
        assertEquals(1, s.wave)
        assertTrue("l'équipe remonte ensuite", s.pushing)
        s.floor = 4
        assertTrue(engine.descend())
        assertEquals(1, s.floor)
    }

    @Test
    fun `un heros battu n'est pas puni et retente`() {
        val engine = RpgEngine(RpgState())
        // Sans jamais s'équiper, il finit par tomber : il doit continuer à tuer et à gagner de l'or.
        play(engine, 900, manage = false)
        val kills = engine.state.kills; val gold = engine.state.gold
        play(engine, 300, manage = false)
        assertTrue(engine.state.kills > kills)
        assertTrue(engine.state.gold > gold)
        assertTrue(engine.state.floor >= 1)
    }

    @Test
    fun `le hors ligne rapporte moins que le direct et s'arrete a douze heures`() {
        fun warm() = RpgEngine(RpgState()).also { play(it, 1800) }
        val live = warm(); val gold0 = live.state.gold
        play(live, 7200, manage = false)
        val away = warm()
        val report = away.offline(7200)!!
        assertTrue("hors ligne ${report.gold} contre direct ${live.state.gold - gold0}", report.gold < live.state.gold - gold0)
        assertTrue("le hors ligne rapporte quand même", report.gold > (live.state.gold - gold0) * .25)

        assertNull(warm().offline(30))
        val long = warm().offline(48 * 3600L)!!
        assertEquals(RpgRules.OFFLINE_CAP, long.seconds)
        val capped = warm().offline(RpgRules.OFFLINE_CAP)!!
        assertEquals(capped.kills, long.kills)
    }

    @Test
    fun `la sauvegarde se relit a l'identique`() {
        val engine = RpgEngine(RpgState())
        play(engine, 900)
        play(engine, 120, manage = false)
        engine.look(1)
        engine.state.globes = 2
        engine.state.bag.add(RpgRules.rollItem(engine.state, 9, true, 0.0, RpgSlot.RING, RpgRarity.LEGENDARY).also { it.rerolls = 2 })
        engine.state.bag.add(RpgRules.rollItem(engine.state, 250, true, 0.0, RpgSlot.AMULET, RpgRarity.MYTHIC).also { it.favorite = true })
        engine.refresh()
        engine.state.lastSeen = 1_763_600_000_000L
        engine.state.bagSeen = 5L
        val text = RpgCodec.write(engine.state)
        val back = RpgCodec.read(text)
        assertEquals(text, RpgCodec.write(back))
        assertEquals(engine.stats.power, RpgEngine(back).stats.power, 1e-9)
        assertEquals(engine.state.floor, back.floor); assertEquals(engine.state.maxFloor, back.maxFloor)
        assertEquals(1, back.sex)
        assertEquals(2, back.globes)
        assertEquals(engine.state.forges.toList(), back.forges.toList())
        assertEquals(engine.state.bag.map { RpgRules.note(it) }, back.bag.map { RpgRules.note(it) })
        // Un fichier abîmé ou vide donne une partie neuve, pas un plantage.
        assertEquals(1, RpgCodec.read("n'importe quoi\nE=1,2").floor)
        assertEquals(1, RpgCodec.read(null).floor)
    }

    // ── Pouvoirs ──────────────────────────────────────────────────────────────────────────────

    @Test
    fun `les pouvoirs des legendaires agissent en combat`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        fun wear(slot: RpgSlot, power: RpgPower, rarity: RpgRarity = RpgRarity.LEGENDARY) {
            s.equipped[slot.ordinal] = RpgItem(s.nextId++, slot, rarity, 1, 3, IntArray(0), DoubleArray(0), power = power.ordinal)
            engine.refresh()
        }
        fun count(seconds: Int, kind: Int): Int {
            var n = 0
            repeat(seconds * 20) { engine.step(.05f); for (i in 0 until engine.events.count) if (engine.events.kind[i] == kind) n++; engine.events.clear() }
            return n
        }
        // Le bouclier : une part de la vie au début de chaque combat.
        wear(RpgSlot.SHIELD, RpgPower.BARRIER)
        while (engine.phase != RpgEngine.Phase.FIGHT) engine.step(.05f)
        assertEquals(engine.stats.hp * RpgPower.BARRIER.value / 100.0, engine.barrier, 1e-6)
        // Un pouvoir ne compte qu'une fois : le même sur deux pièces ne donne rien de plus.
        wear(RpgSlot.HELMET, RpgPower.BARRIER)
        assertEquals(RpgPower.BARRIER.value / 100.0, engine.stats.power(RpgPower.BARRIER), 1e-9)
        val twice = engine.stats.power
        s.equipped[RpgSlot.HELMET.ordinal] = RpgItem(s.nextId++, RpgSlot.HELMET, RpgRarity.LEGENDARY, 1, 3, IntArray(0), DoubleArray(0)); engine.refresh()
        assertEquals("la note ne monte pas pour un pouvoir en double", engine.stats.power, twice, 1e-9)
        s.equipped[RpgSlot.HELMET.ordinal] = null; engine.refresh()

        // La foudre et les épines frappent le monstre.
        wear(RpgSlot.WEAPON, RpgPower.STORM)
        wear(RpgSlot.ARMOR, RpgPower.THORNS)
        s.floor = 40
        assertTrue("la foudre tombe", count(60, RpgEvents.STORM) > 0)
        assertTrue("les épines renvoient", count(60, RpgEvents.THORNS) > 0)

        // Courir plus vite vers le monstre suivant.
        val slow = engine.walkTime()
        wear(RpgSlot.BOOTS, RpgPower.HASTE)
        assertTrue(engine.walkTime() < slow)

        // Face à un monstre bien trop fort : il se relève une fois, puis tombe quand même.
        wear(RpgSlot.HELMET, RpgPower.PHOENIX)
        s.floor = 400; s.maxFloor = 400
        assertTrue("il se relève", count(60, RpgEvents.REVIVED) > 0)
        assertTrue("sans pouvoir, pas de second souffle", RpgEngine(RpgState()).stats.power(RpgPower.PHOENIX) == 0.0)
    }

    @Test
    fun `la prescience monte le critique et le cri de guerre les touchers`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        val crit = engine.stats.crit; val tap = engine.tapHit()
        // Sur le casque et le bouclier : ils ne touchent pas à l'attaque, seul le pouvoir change quelque chose.
        s.equipped[RpgSlot.HELMET.ordinal] = RpgItem(s.nextId++, RpgSlot.HELMET, RpgRarity.LEGENDARY, 1, 0, IntArray(0), DoubleArray(0), power = RpgPower.FORESIGHT.ordinal)
        engine.refresh()
        assertTrue(engine.stats.crit > crit)
        assertEquals(0.05 + RpgRules.soft(RpgPower.FORESIGHT.value / 100.0, RpgRules.CRIT_SOFT), engine.stats.crit, 1e-9)
        assertEquals("la prescience ne touche pas aux touchers", tap, engine.tapHit(), 1e-9)
        s.equipped[RpgSlot.SHIELD.ordinal] = RpgItem(s.nextId++, RpgSlot.SHIELD, RpgRarity.LEGENDARY, 1, 0, IntArray(0), DoubleArray(0), power = RpgPower.WARCRY.ordinal)
        engine.refresh()
        assertEquals(tap * (1.0 + RpgPower.WARCRY.value / 100.0), engine.tapHit(), 1e-9)
    }

    @Test
    fun `les nouveaux pouvoirs agissent en combat`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        fun wear(slot: RpgSlot, power: RpgPower) {
            s.equipped[slot.ordinal] = RpgItem(s.nextId++, slot, RpgRarity.LEGENDARY, 1, 3, IntArray(0), DoubleArray(0), power = power.ordinal)
            engine.refresh()
        }
        fun count(seconds: Int, power: RpgPower): Int {
            var n = 0
            repeat(seconds * 20) {
                engine.step(.05f)
                for (i in 0 until engine.events.count) if (engine.events.kind[i] == RpgEvents.POWER && engine.events.flag[i] == power.ordinal) n++
                engine.events.clear()
            }
            return n
        }
        s.floor = 30; s.maxFloor = 30
        wear(RpgSlot.WEAPON, RpgPower.BURN)
        assertTrue("le monstre brûle", count(60, RpgPower.BURN) > 0)
        wear(RpgSlot.SHIELD, RpgPower.DODGE)
        assertTrue("des coups sont esquivés", count(240, RpgPower.DODGE) > 0)
        // Les dégâts en trop et le fauchage entament le monstre suivant, jamais plus que la moitié de sa vie.
        s.floor = 1
        wear(RpgSlot.WEAPON, RpgPower.OVERKILL)
        wear(RpgSlot.ARMOR, RpgPower.HARVEST)
        var cut = 0; var t = 0f
        while (t < 120f) {
            engine.step(.05f); t += .05f
            for (i in 0 until engine.events.count) if (engine.events.kind[i] == RpgEvents.POWER) {
                cut++
                assertTrue(engine.events.value[i] <= engine.foeMaxHp * 0.5 + 1e-9)
            }
            engine.events.clear()
        }
        assertTrue("le monstre suivant arrive entamé", cut > 0)
        wear(RpgSlot.BOOTS, RpgPower.PROSPECT)
        assertEquals(RpgPower.PROSPECT.value / 100.0, engine.stats.power(RpgPower.PROSPECT), 1e-9)
    }

    @Test
    fun `le pouvoir d'une piece est celui de son dessin et de la famille de son emplacement`() {
        val s = RpgState()
        val seen = HashSet<Int>()
        repeat(1200) {
            val slot = RpgSlot.ALL[it % RpgSlot.ALL.size]
            // Des étages de 20 à 420 : tous les dessins tombent partout, de n'importe quelle part du catalogue.
            val floor = 20 + (it % 5) * 100
            val item = RpgRules.rollItem(s, floor, true, 0.0, slot, if (it % 3 == 0) RpgRarity.MYTHIC else RpgRarity.LEGENDARY)
            assertTrue(item.world in RpgWorld.ALL.indices)
            val power = RpgPower.ALL[item.power]
            seen += item.power
            assertEquals("famille de l'emplacement", slot.stat, power.family)
            assertTrue("un sort de feu, de foudre… sur une pièce dont le nom l'évoque", power.element.ordinal == 0 || power.element.ordinal == item.element)
            assertEquals("même dessin, même pouvoir",
                RpgRules.designPower(slot, item.world, RpgCatalog.Plain.skin(item), item.element), item.power)
            if (item.rarity == RpgRarity.MYTHIC) {
                assertTrue("une Mythique a un second pouvoir, différent", item.power2 >= 0 && item.power2 != item.power)
                assertEquals(slot.stat, RpgPower.ALL[item.power2].family)
            } else assertEquals(-1, item.power2)
        }
        assertEquals("tous les pouvoirs sortent", RpgPower.ALL.size, seen.size)
        // Le second pouvoir se relit dans la sauvegarde.
        val mythic = RpgRules.rollItem(s, 120, true, 0.0, RpgSlot.RING, RpgRarity.MYTHIC)
        s.bag.add(mythic)
        val back = RpgCodec.read(RpgCodec.write(s)).bag[0]
        assertEquals(mythic.power, back.power); assertEquals(mythic.power2, back.power2)
    }

    @Test
    fun `le theme du nom d'une piece ne sert qu'a ses sorts, jamais aux degats`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        // Les dessins de la première part du catalogue n'évoquent rien (catalogue sans images) ; ailleurs, le nom choisit les sorts.
        repeat(50) { assertEquals(0, RpgRules.rollItem(state, 10, false, 0.0, world = 0).element) }
        // Trois épées jumelles, de feu, d'eau et sans thème : elles valent exactement pareil.
        fun sword(element: Int) = RpgItem(state.nextId++, RpgSlot.WEAPON, RpgRarity.COMMON, 100, 0, IntArray(0), DoubleArray(0), world = 1).also { it.element = element }
        state.maxFloor = 101; state.floor = 101
        engine.refresh()
        val plain = engine.statsWith(sword(0)).power
        assertEquals(plain, engine.statsWith(sword(RpgElement.FIRE.ordinal)).power, 1e-9)
        assertEquals(plain, engine.statsWith(sword(RpgElement.WATER.ordinal)).power, 1e-9)
        assertEquals(RpgRules.note(sword(0)), RpgRules.note(sword(RpgElement.FIRE.ordinal)), 0.0)
        // Le thème n'est pas dans la sauvegarde : le moteur le redonne aux pièces à la relecture.
        val far = RpgRules.rollItem(state, 120, false, 0.0, RpgSlot.RING, RpgRarity.RARE, world = 3)
        assertTrue(far.element != 0)
        state.bag.add(far)
        assertEquals(far.element, RpgEngine(RpgCodec.read(RpgCodec.write(state))).state.bag.last().element)
    }

    @Test
    fun `les affixes en points s'ajoutent a la stat de base et grandissent comme elle, touchers et minerai servent au heros`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        val bare = RpgRules.stats(s, RpgStats()).let { Triple(it.attack, it.tap, it.ore) }
        val ring = RpgItem(s.nextId++, RpgSlot.RING, RpgRarity.RARE, 1, 0,
            intArrayOf(RpgAffix.ATTACK_POINTS.ordinal, RpgAffix.TAP.ordinal, RpgAffix.ORE.ordinal), doubleArrayOf(20.0, 10.0, 8.0))
        // 20 % de la référence de l'attaque à l'étage 1, arrondi au dixième ; cent étages plus haut, autant que la stat de base a grandi.
        val ref = RpgRules.flatRef(RpgStat.ATTACK)
        assertEquals(Math.round(ref * 20.0 / 100.0 * 10.0) / 10.0, ring.affix(0), 1e-9)
        assertEquals(ref * 20.0 / 100.0 * RpgRules.ITEM_GROWTH.pow(100), ring.affix(0, 101), 0.06)
        assertEquals(10.0, ring.affix(1), 1e-9)
        s.bag.add(ring)
        assertTrue(engine.equip(ring))
        val worn = RpgRules.stats(s, RpgStats())
        assertEquals("les points s'ajoutent à la stat de base", bare.first + ring.base() + ring.affix(0), worn.attack, 1e-9)
        assertEquals(0.10, worn.tap - bare.second, 1e-9)
        assertEquals(0.08, worn.ore - bare.third, 1e-9)
        // La sauvegarde garde la sorte et la valeur des affixes.
        val back = RpgCodec.read(RpgCodec.write(s))
        val again = back.equipped[RpgSlot.RING.ordinal]!!
        assertEquals(ring.bonusStats.toList(), again.bonusStats.toList())
        assertEquals(ring.affix(0), again.affix(0), 1e-9)
    }

    @Test
    fun `l'affixe de pouvoir est rare, renforce le pouvoir de la piece et ne se refond pas`() {
        val s = RpgState()
        // Jamais sur une Épique ; environ une Légendaire sur 10, une Mythique sur 4 ; jamais tiré comme un affixe ordinaire.
        fun boosted(r: RpgRarity) = (1..3000).count { RpgRules.rollItem(s, 50, true, 0.0, RpgSlot.WEAPON, r).powerBoost() > 0.0 }
        assertEquals(0, boosted(RpgRarity.EPIC))
        assertTrue(boosted(RpgRarity.LEGENDARY) in 220..380)
        assertTrue(boosted(RpgRarity.MYTHIC) in 640..860)
        repeat(2000) {
            val item = RpgRules.rollItem(s, 50, true, 0.0, RpgSlot.RING, RpgRarity.MYTHIC)
            val powers = (item.bonusStats.indices).count { i -> item.kind(i) == RpgAffix.POWER }
            assertTrue(powers <= 1)
            if (powers == 1) assertEquals(RpgAffix.POWER, item.kind(item.bonusStats.size - 1))
            assertEquals(RpgRarity.MYTHIC.bonuses + 1 + powers, item.bonusStats.size)
        }
        // Tueur de boss renforcé de moitié ; la pièce la plus forte compte, une seule fois.
        val engine = RpgEngine(RpgState())
        val st = engine.state
        val sword = RpgItem(st.nextId++, RpgSlot.WEAPON, RpgRarity.LEGENDARY, 1, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal, RpgAffix.POWER.ordinal), doubleArrayOf(2.0, 50.0), power = RpgPower.SLAYER.ordinal)
        val gloves = RpgItem(st.nextId++, RpgSlot.GLOVES, RpgRarity.LEGENDARY, 1, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal), doubleArrayOf(2.0), power = RpgPower.SLAYER.ordinal)
        st.bag.add(sword); st.bag.add(gloves)
        assertTrue(engine.equip(sword)); assertTrue(engine.equip(gloves))
        assertEquals(RpgPower.SLAYER.value * 1.5 / 100.0, engine.stats.power(RpgPower.SLAYER), 1e-9)
        assertEquals(50.0, sword.affix(1, 300), 1e-9)
        // Il ne se refond pas ; les autres oui, sans jamais tirer un affixe de pouvoir.
        st.dust = 1_000_000.0
        assertTrue(!engine.canReroll(sword, 1))
        repeat(50) { assertTrue(engine.keepReforge(sword, engine.reroll(sword, 0)!!)); assertTrue(sword.kind(0) != RpgAffix.POWER) }
        assertEquals(RpgAffix.POWER, sword.kind(1))
    }

    // ── Boss, étages bonus, auras, mimic ──────────────────────────────────────────────────────

    /** Fait tourner le moteur jusqu'à la fin du combat en cours (victoire ou défaite). */
    private fun fightOut(engine: RpgEngine): RpgEngine.Phase {
        var guard = 0
        while (engine.phase != RpgEngine.Phase.FIGHT && guard++ < 2000) { engine.step(.05f); engine.events.clear() }
        while (engine.phase == RpgEngine.Phase.FIGHT && guard++ < 20000) { engine.step(.05f); engine.events.clear() }
        return engine.phase
    }

    @Test
    fun `les deux boss de la prairie se relaient tous les dix etages`() {
        for (f in 1..10) assertTrue(!RpgRules.secondBoss(f))
        for (f in 11..20) assertTrue(RpgRules.secondBoss(f))
        for (f in 21..30) assertTrue(!RpgRules.secondBoss(f))
        // Sans fin : au-delà du 100 aussi, l'étage seul décide.
        assertTrue(RpgRules.secondBoss(100) && !RpgRules.secondBoss(101) && RpgRules.secondBoss(115) && !RpgRules.secondBoss(1001))
        assertEquals(RpgRules.secondBoss(150), RpgState().apply { floor = 150 }.secondBoss())
        // Chacun sa place au bestiaire.
        assertTrue(RpgRules.beast(5, RpgRules.WAVES, false) != RpgRules.beast(15, RpgRules.WAVES, false))
        assertEquals(RpgRules.beast(5, RpgRules.WAVES, false), RpgRules.beast(125, RpgRules.WAVES, false))
    }

    @Test
    fun `l'etage de zombies est un bonus, son chef a 0,95 fois la vie d'un boss et ne fait pas monter l'etage`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        arm(engine, 40)
        state.floor = 5; state.maxFloor = 5; state.wave = RpgRules.WAVES; state.zombie = true
        engine.refresh()
        var guard = 0
        while (engine.phase != RpgEngine.Phase.FIGHT && guard++ < 2000) { engine.step(.05f); engine.events.clear() }
        assertTrue(engine.foe.boss)
        assertEquals(RpgRules.foeHp(5, RpgRules.WAVES, engine.foe) * RpgRules.ZOMBIE_BOSS_HP, engine.foeMaxHp, 1e-9)
        assertEquals(RpgEngine.Phase.WIN, fightOut(engine))
        // Le héros reprend la route : le même étage, pour de bon cette fois.
        while (engine.phase == RpgEngine.Phase.WIN && guard++ < 4000) { engine.step(.05f); engine.events.clear() }
        assertEquals(5, state.floor)
        assertEquals(5, state.maxFloor)
        assertEquals(1, state.wave)
        assertTrue(!state.zombie)
        // Son chef laisse toujours une pièce et une pierre runique.
        assertTrue(state.bag.isNotEmpty() || state.equipped.any { it != null })
        assertTrue(state.runes.sum() > 0)
    }

    @Test
    fun `une defaite devant un boss n'ouvre pas d'etage bonus, un monstre ordinaire battu en ouvre un rarement, le tour de zombies finit par son chef`() {
        // Un héros nu au 30e étage : le boss le bat à chaque fois, il reste à l'étage et refait un tour, jamais un
        // étage bonus (depuis le 24/11/2026, une défaite n'en tire plus).
        for (i in 1..300) {
            val state = RpgState()
            state.rng = 0x2545F4914F6CDD1DL * i
            state.floor = 30; state.maxFloor = 30; state.wave = RpgRules.WAVES
            val engine = RpgEngine(state)
            assertEquals(RpgEngine.Phase.DOWN, fightOut(engine))
            var guard = 0
            while (engine.phase == RpgEngine.Phase.DOWN && guard++ < 2000) { engine.step(.05f); engine.events.clear() }
            assertEquals(30, state.floor)
            assertEquals(1, state.wave)
            assertTrue("pas d'étage bonus après une défaite", !state.zombie && !state.critter && !state.horde)
        }
        // Un monstre ordinaire battu fait paraître, très rarement, le portail d'un étage bonus (RpgRules.BONUS_ANY_FIGHT) ;
        // touché, l'étage commence à sa première vague.
        run {
            val state = RpgState()
            val engine = RpgEngine(state)
            arm(engine, 40)
            state.floor = 5; state.maxFloor = 5; state.wave = 1; state.pushing = false
            engine.refresh()
            val fights = 4000
            var bonuses = 0
            for (n in 1..fights) {
                assertEquals(RpgEngine.Phase.WIN, fightOut(engine))
                assertTrue(!engine.foe.boss)
                var guard = 0
                while (engine.phase == RpgEngine.Phase.WIN && guard++ < 4000) { engine.step(.05f); engine.events.clear() }
                assertTrue("le portail attend qu'on le touche", !state.zombie)
                if (engine.portal >= 0f) {
                    assertTrue(engine.enterPortal())
                    assertTrue(state.zombie)
                    assertTrue(engine.portal < 0f)
                    bonuses++
                    assertEquals(1, state.wave)
                    assertEquals(5, state.floor)
                    state.zombie = false; state.critter = false; state.horde = false
                }
                // Jamais jusqu'au boss : seuls les monstres ordinaires comptent ici.
                state.wave = 1; state.pushing = false; state.farmWaves = 0
                engine.refresh()
            }
            val expected = fights * RpgRules.BONUS_ANY_FIGHT
            assertTrue("environ ${expected.toInt()} sur $fights, ici $bonuses", bonuses in 3..(expected * 3).toInt())
        }
        // Le tour de zombies : des zombies, puis leur chef à la place du boss ; battu, l'étage se rejoue pour de bon.
        val state = RpgState()
        val engine = RpgEngine(state)
        arm(engine, 40)
        state.floor = 5; state.maxFloor = 5; state.wave = 1; state.pushing = false; state.zombie = true
        engine.refresh()
        for (wave in 1 until RpgRules.WAVES) {
            assertEquals(RpgEngine.Phase.WIN, fightOut(engine))
            assertTrue(!engine.foe.boss)
        }
        assertEquals(RpgEngine.Phase.WIN, fightOut(engine))
        assertTrue(engine.foe.boss)
        var guard = 0
        while (engine.phase == RpgEngine.Phase.WIN && guard++ < 4000) { engine.step(.05f); engine.events.clear() }
        assertEquals(5, state.floor)
        assertEquals(1, state.wave)
        assertTrue(!state.zombie)
    }

    @Test
    fun `un monstre a aura est plus costaud, laisse son butin, et ne coute rien quand on tombe devant lui`() {
        // Le minerai et la poussière : chaque couleur laisse la ressource de sa flamme.
        for (kind in 1..2) {
            val state = RpgState()
            val engine = RpgEngine(state)
            engine.aura = kind
            engine.step(2f)
            assertEquals(RpgEngine.Phase.FIGHT, engine.phase)
            assertEquals(RpgRules.foeHp(1, 1, engine.foe) * RpgRules.AURA_HP, engine.foeMaxHp, 1e-9)
            val ore = state.ore; val dust = state.dust
            assertEquals(RpgEngine.Phase.WIN, fightOut(engine))
            assertTrue(state.ore - ore >= if (kind == 1) RpgRules.AURA_ORE.toDouble() else 0.0)
            assertEquals(if (kind == 2) RpgRules.AURA_DUST.toDouble() else 0.0, state.dust - dust, 1e-9)
            assertEquals(1L, state.auraSlain.sum() + state.auraSlainAlt.sum())
        }
        // La dorée laisse une pièce à coup sûr.
        val gold = RpgEngine(RpgState())
        gold.state.kills = 100
        gold.aura = 3
        gold.step(2f)
        assertEquals(RpgEngine.Phase.WIN, fightOut(gold))
        assertEquals(1, gold.state.bag.size)
        // Trop fort pour le héros : il tombe, mais ne redescend pas et ne part pas s'entraîner ; le même revient sans aura.
        val weak = RpgEngine(RpgState())
        val s = weak.state
        s.floor = 60; s.maxFloor = 60; s.wave = 4
        weak.aura = 1
        weak.step(2f)
        assertEquals(RpgEngine.Phase.DOWN, fightOut(weak))
        while (weak.phase == RpgEngine.Phase.DOWN) weak.step(.05f)
        assertEquals(60, s.floor); assertEquals(4, s.wave); assertTrue(s.pushing)
        assertEquals(0, weak.aura)
    }

    @Test
    fun `le coffre qui passe cache un mimic, qui paie bien et ne coute rien`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        assertTrue(!engine.catchChest())
        // Le coffre finit par passer ; touché, le combat contre le mimic remplace le monstre en cours.
        var guard = 0
        while (engine.chest < 0f && guard++ < 100_000) engine.step(.05f)
        assertTrue(engine.chest >= 0f)
        assertTrue(engine.catchChest()); assertTrue(!engine.catchChest())
        while (!engine.mimic && guard++ < 100_000) engine.step(.05f)
        assertTrue(engine.mimic)
        val floor = state.floor; val wave = state.wave; val kills = state.kills; val gold = state.gold; val ore = state.ore
        engine.events.clear()
        while (engine.mimic && guard++ < 100_000) { engine.step(.05f); engine.tap() }
        // Battu : de l'or, du minerai, une pièce ; ni l'étage, ni la vague, ni le bestiaire n'ont bougé.
        assertEquals(1L, state.slain[RpgRules.MIMIC])
        assertTrue(state.gold > gold); assertTrue(state.ore >= ore + RpgRules.hauled(RpgRules.MIMIC_ORE, state.floor))
        assertEquals(floor, state.floor); assertEquals(wave, state.wave); assertEquals(kills, state.kills)
        assertEquals(RpgEngine.Phase.WALK, engine.phase)
        assertEquals(1L, RpgCodec.read(RpgCodec.write(state)).slain[RpgRules.MIMIC])
        // Quitter et revenir ne ramène pas le coffre plus vite : l'attente est dans la sauvegarde.
        val back = RpgEngine(RpgCodec.read(RpgCodec.write(state)))
        assertTrue(back.state.chestIn >= RpgRules.MIMIC_MIN - 1f)
        var waited = 0f
        while (waited < RpgRules.MIMIC_MIN - 2f) { back.step(.05f); waited += .05f }
        assertTrue(back.chest < 0f)
        // Trop fort pour le héros : il ne perd rien, pas même son étage.
        while (engine.chest < 0f && guard++ < 200_000) engine.step(.05f)
        state.floor = 400; state.maxFloor = 400
        assertTrue(engine.catchChest())
        while (!engine.mimic && guard++ < 200_000) engine.step(.05f)
        val floor2 = state.floor; val wave2 = state.wave
        while (engine.mimic && guard++ < 200_000) engine.step(.05f)
        assertEquals(1L, state.slain[RpgRules.MIMIC])
        assertEquals(floor2, state.floor); assertEquals(wave2, state.wave)
        assertEquals(engine.stats.hp, engine.heroHp, 1e-9)
    }

    // ── Albums : bestiaire et collections ─────────────────────────────────────────────────────

    @Test
    fun `le bestiaire compte les monstres battus sans les fragiliser`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        play(engine, 300, manage = false)
        assertEquals(state.kills, state.slain.sum() + state.slainAlt.sum())
        assertTrue(RpgRules.beastBoss(RpgRules.MIMIC) && RpgRules.beastBoss(RpgRules.MIMIC - 1) && !RpgRules.beastBoss(RpgRules.MIMIC - 2))
        // Les paliers : 100, 1 000, 10 000… pour un monstre ordinaire, dix fois moins pour un boss.
        val snake = RpgRules.beast(1, 1, false); val boss = RpgRules.beast(1, RpgRules.WAVES, false)
        assertEquals(0, RpgRules.beastTier(snake, 99)); assertEquals(1, RpgRules.beastTier(snake, 100)); assertEquals(3, RpgRules.beastTier(snake, 10_000))
        assertEquals(2, RpgRules.beastTier(boss, 100))
        assertTrue(RpgRules.beast(60, RpgRules.WAVES, false) != boss)
        // Seuls les monstres de la Prairie et ceux des étages bonus viennent, chacun à sa place, sans doublon.
        val seen = HashSet<Int>()
        for (f in intArrayOf(1, 2, 3, 4, 5, 60, 150, 420)) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(f, wave, false)
        for (b in seen) assertTrue("monstre $b de la Prairie", RpgRules.beastWorld(b) == 0)
        for (f in 1..20) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(f, wave, true)
        for (f in 1..20) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(f, wave, true, critter = true)
        for (f in 1..20) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(f, wave, true, horde = true)
        // Tous, sauf le mimic et les monstres des cinq autres anciens mondes (six places et deux ordinaires de plus chacun).
        assertEquals(RpgRules.BEASTS - 1 - (RpgWorld.ALL.size - 1) * (RpgRules.WORLD_BEASTS + 2) - RpgRules.NEWCOMER_PLACES.size, seen.size)
        assertTrue(RpgRules.beastBoss(RpgRules.CRITTER_CHIEF) && !RpgRules.beastBoss(RpgRules.CRITTER))
        assertTrue(RpgRules.beastBoss(RpgRules.HORDE_CHIEF) && !RpgRules.beastBoss(RpgRules.HORDE))
        // Un album seulement : mille serpents battus ne fragilisent pas le suivant.
        val fresh = RpgEngine(RpgState())
        fresh.state.addKills(snake, RpgRules.drawing(snake, fresh.foePick), 1_000)
        fresh.step(2f)
        assertEquals(RpgRules.foeHp(1, 1, fresh.foe), fresh.foeMaxHp, 1e-9)
        // Le bestiaire survit à la sauvegarde.
        state.auraSlain[snake] = 3
        state.addKills(snake, 2, 7); state.addKills(snake, 3, 2, aura = true)
        val back = RpgCodec.read(RpgCodec.write(state))
        assertEquals(state.slain.toList(), back.slain.toList())
        assertEquals(state.auraSlain.toList(), back.auraSlain.toList())
        assertEquals(state.slainAlt.toList(), back.slainAlt.toList())
        assertEquals(state.auraSlainAlt.toList(), back.auraSlainAlt.toList())
        // Chaque dessin a son compte.
        val twin = RpgState()
        twin.addKills(snake, 1, 1_000)
        assertEquals(1_000L, twin.killsOf(snake, 1))
        assertEquals(0L, twin.killsOf(snake, 0))
    }

    @Test
    fun `le bestiaire connait autant de dessins par place que la bande en tire`() {
        for (beast in 0 until RpgRules.BEASTS) {
            val world = RpgRules.beastWorld(beast)
            val n = RpgRules.drawings(beast)
            assertTrue(n in 1..RpgRules.ALT_STRIDE + 1)
            if (world < 0) assertEquals(1, n)
            else assertEquals("monstre $beast", com.Atom2Universe.app.crypto.rpg.ui.RpgArt.casts(world, RpgRules.beastPlace(beast)), n)
        }
    }

    @Test
    fun `une collection terminee se coche sans rien changer aux stats`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val k = RpgSlot.BOOTS.ordinal; val r = RpgRarity.RARE.ordinal
        val boots = RpgItem(state.nextId++, RpgSlot.BOOTS, RpgRarity.RARE, 10, 0, intArrayOf(RpgStat.CRIT.ordinal), doubleArrayOf(1.0))
        state.bag.add(boots)
        assertTrue(engine.equip(boots))
        val hp = engine.stats.hp; val crit = engine.stats.crit; val power = engine.stats.power
        // Ce que le héros possède entre dans les collections dès que l'écran donne son catalogue.
        engine.catalog = engine.catalog
        assertEquals(1, java.lang.Long.bitCount(state.found[0][k][r]))
        assertTrue(!engine.collectionDone(RpgSlot.BOOTS, r))
        // Les dessins d'une seule part du catalogue ne suffisent pas : la collection, ce sont tous les dessins de bottes.
        state.found[0][k][r] = (1L shl engine.catalog.size(RpgSlot.BOOTS, 0)) - 1L
        assertTrue(!engine.collectionDone(RpgSlot.BOOTS, r))
        // Tous les dessins de bottes trouvés en Rare : la collection se coche, et c'est tout.
        for (w in RpgWorld.ALL.indices) state.found[w][k][r] = (1L shl engine.catalog.size(RpgSlot.BOOTS, w)) - 1L
        engine.catalog = engine.catalog
        assertTrue(engine.collectionDone(RpgSlot.BOOTS, r))
        assertEquals(hp, engine.stats.hp, 0.0)
        assertEquals(crit, engine.stats.crit, 0.0)
        assertEquals(power, engine.stats.power, 0.0)
        // Une autre rareté : une autre collection.
        assertEquals(0L, state.found[0][k][RpgRarity.COMMON.ordinal])
        // Tous les dessins tombent dès l'étage 1 (un seul monde) ; les albums survivent à la sauvegarde.
        assertEquals(RpgWorld.ALL.indices.toSet(), List(300) { RpgRules.rollItem(state, 1, false, 0.0).world }.toSet())
        val far = RpgRules.rollItem(state, 250, false, 0.0, RpgSlot.RING, RpgRarity.COMMON, world = 2)
        state.bag.add(far)
        val back = RpgCodec.read(RpgCodec.write(state))
        assertEquals(2, back.bag.last().world)
        assertEquals(state.found[0][k].toList(), back.found[0][k].toList())
        assertTrue(RpgEngine(back).collectionDone(RpgSlot.BOOTS, r))
    }

    @Test
    fun `le demontage automatique n'empeche pas une piece d'entrer dans sa collection`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        state.autoDismantle = RpgRarity.LEGENDARY.ordinal
        // Le héros déjà bien habillé (un héros nu garde presque tout ce qui tombe).
        arm(engine, 40)
        // Un joueur qui ne fait rien : on compte les pièces démontées d'office, par rareté.
        val scrapped = IntArray(RpgRarity.ALL.size)
        var t = 0f
        while (t < 5400f) {
            engine.step(.05f); t += .05f
            // Il équipe ce qui est meilleur (sinon tout le butin l'est), mais ne démonte rien lui-même.
            for (item in state.bag.toList()) if (engine.isBetter(item)) engine.equip(item)
            for (i in 0 until engine.events.count) if (engine.events.kind[i] == RpgEvents.SCRAP) scrapped[engine.events.flag[i]]++
            engine.events.clear()
        }
        assertTrue("pièces démontées d'office : ${scrapped.toList()}", scrapped.sum() >= 5)
        // Chaque rareté démontée a bien des dessins notés dans les collections.
        for (r in scrapped.indices) if (scrapped[r] > 0) {
            var bits = 0
            for (w in state.found) for (row in w) bits += java.lang.Long.bitCount(row[r])
            assertTrue("rareté $r : ${scrapped[r]} démontées, $bits dessins notés", bits > 0)
        }
    }

    // ── L'antre ───────────────────────────────────────────────────────────────────────────────

    @Test
    fun `un coffre de la boutique se paie, et chaque emplacement a sa propre garantie`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        // Sans or, rien.
        assertNull(engine.openChest())
        state.maxFloor = 60
        state.gold = 1e12
        // Seules les bottes cochées (le dernier coché ne se décoche pas) : un coffre ne donne que des bottes, ou un lot
        // de ressources ; jamais dix pièces de suite sans une Épique, ni quarante sans une Légendaire.
        for (slot in RpgSlot.ALL) if (slot != RpgSlot.BOOTS) assertTrue(engine.aimChest(slot, false))
        assertTrue(!engine.aimChest(RpgSlot.BOOTS, false))
        val price = engine.chestPrice()
        var sinceEpic = 0; var sinceLegend = 0
        var lots = 0; var runes = 0; var scrolls = 0
        repeat(800) {
            val before = state.gold
            val ore = state.ore; val dust = state.dust; val stones = state.runes.sum()
            val chest = engine.openChest()!!
            assertEquals(before - price, state.gold, 1e-6)
            val item = chest.item
            if (item != null) {
                assertSame(RpgSlot.BOOTS, item.slot)
                assertEquals("la pièce est du niveau du record", 60, item.level)
                assertEquals(item.rarity.ordinal, chest.rarity)
                sinceEpic = if (chest.rarity >= RpgRarity.EPIC.ordinal) 0 else sinceEpic + 1
                sinceLegend = if (chest.rarity >= RpgRarity.LEGENDARY.ordinal) 0 else sinceLegend + 1
                assertTrue(sinceEpic < RpgRules.CHEST_EPIC)
                assertTrue(sinceLegend < RpgRules.CHEST_LEGEND)
            } else {
                lots++
                when (chest.lot) {
                    RpgChest.ORE -> assertEquals(ore + chest.amount, state.ore, 1e-9)
                    RpgChest.DUST -> assertEquals(dust + chest.amount, state.dust, 1e-9)
                    // Une pierre runique vient seule, avec la couleur de sa rareté.
                    RpgChest.RUNE -> { runes++; assertEquals(stones + 1, state.runes.sum()); assertEquals(RpgRules.runeRarity(chest.rune), chest.rarity) }
                    RpgChest.SCROLL -> { lots--; scrolls++; assertEquals(scrolls, state.scrolls) }
                    else -> throw AssertionError("lot inconnu : ${chest.lot}")
                }
            }
        }
        // La garantie des bottes n'a touché aucun autre emplacement.
        for (slot in RpgSlot.ALL) if (slot != RpgSlot.BOOTS) {
            assertEquals(0, state.chestEpic[slot.ordinal]); assertEquals(0, state.chestLegend[slot.ordinal])
        }
        assertTrue(state.bagUsed <= state.bagRoom)
        // Les ressources sortent de n'importe quel coffre, environ une fois sur quatre.
        assertTrue("lots : $lots", lots in 140..260)
        assertTrue("des pierres runiques parmi les lots", runes > 0)
        // Un parchemin pour deux mille coffres environ (29/11/2026) : presque jamais en 800.
        assertTrue("parchemins très rares : $scrolls", scrolls <= 3)
        assertEquals(800L, state.chests)
        val back = RpgCodec.read(RpgCodec.write(state))
        assertEquals(state.chestAim.toList(), back.chestAim.toList())
        assertEquals(state.chestEpic.toList(), back.chestEpic.toList())
        assertEquals(state.chestLegend.toList(), back.chestLegend.toList())
        assertEquals(state.chests, back.chests)
    }
}
