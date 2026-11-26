package com.Atom2Universe.app.crypto.rpg

import com.Atom2Universe.app.crypto.rpg.engine.RpgAffix
import com.Atom2Universe.app.crypto.rpg.engine.RpgAlly
import com.Atom2Universe.app.crypto.rpg.engine.RpgCatalog
import com.Atom2Universe.app.crypto.rpg.engine.RpgChest
import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgElement
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgEvents
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgPet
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

/** Garde-fous de l'idle RPG : la forge ne casse rien, le butin suit ses règles, le hors ligne reste en dessous du direct. */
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
            state.gold = 1e30; state.ore = 1_000_000; state.dust = 1_000_000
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
        for (f in 0 until 60) assertTrue(RpgRules.forgeOre(f + 1) > RpgRules.forgeOre(f) && RpgRules.forgeGold(f + 1) > RpgRules.forgeGold(f))
        assertTrue(RpgRules.forgeOre(40).toDouble() / RpgRules.forgeOre(39) < RpgRules.forgeOre(5).toDouble() / RpgRules.forgeOre(4))
    }

    @Test
    fun `une pierre runique monte une piece sans depasser le plus haut etage atteint`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        state.maxFloors[0] = 40
        val sword = RpgRules.rollItem(state, 1, false, 0.0, RpgSlot.WEAPON, RpgRarity.RARE)
        state.bag.add(sword)
        val bonuses = sword.bonusValues.copyOf()
        val affixes = DoubleArray(sword.bonusStats.size) { sword.affix(it) }
        val base = sword.base()
        // Sans pierre, rien.
        assertTrue(!engine.canEngrave(sword, 1) && !engine.engrave(sword, 1))
        state.runes[1] = 1; state.runes[3] = 2
        assertTrue(engine.engrave(sword, 1))
        assertEquals("+10 niveaux", 11, sword.level)
        assertEquals("la pierre est dépensée", 0, state.runes[1])
        assertTrue("plus forte qu'avant", sword.base() > base)
        assertTrue("les bonus tirés à la chute ne changent pas", bonuses.contentEquals(sword.bonusValues))
        // +50 depuis le niveau 11 : arrêtée à l'étage 40, le plus haut atteint.
        assertTrue(engine.engrave(sword, 3))
        assertEquals(40, sword.level)
        assertEquals(1, state.runes[3])
        // Les affixes suivent le niveau : chacun au moins aussi fort, à la valeur tirée × la croissance de son niveau.
        assertTrue(RpgRules.affixScale(40) > 1.1)
        for (i in affixes.indices) {
            assertTrue(sword.affix(i) >= affixes[i])
            assertEquals(Math.round(bonuses[i] * RpgRules.affixScale(40) * 10.0) / 10.0, sword.affix(i), 1e-9)
        }
        assertTrue("au plafond, la pierre ne sert plus", !engine.canEngrave(sword, 3) && !engine.engrave(sword, 3))
        assertEquals(1, state.runes[3])
        // Un monde plus loin ouvert : le plafond suit sa profondeur.
        state.maxFloors[0] = RpgWorld.GATE + 1; state.maxFloors[1] = 30
        assertEquals(30 + RpgWorld.STEP, RpgRules.runeCap(state))
        // Les pierres et le niveau gravé sont dans la sauvegarde.
        val again = RpgCodec.read(RpgCodec.write(state))
        assertEquals(1, again.runes[3])
        assertEquals(40, again.bag.single().level)
    }

    @Test
    fun `la forge reste a l'emplacement et deux pieces se comparent a forge egale`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val old = RpgRules.rollItem(state, 10, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        state.bag.add(old)
        assertTrue(engine.equip(old))
        state.gold = 1e30; state.ore = 1_000_000; state.dust = 100_000
        repeat(5) { assertEquals(RpgEngine.Forge.SUCCESS, engine.upgrade(RpgSlot.WEAPON)) }
        // Une épée nettement meilleure : la forge de l'ancienne ne la cache plus.
        val better = RpgRules.rollItem(state, 40, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        val worse = RpgRules.rollItem(state, 8, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        state.bag.add(better); state.bag.add(worse)
        // Pour lui : elle n'a pas d'arme, n'importe quelle épée lui servirait.
        assertTrue("meilleure à forge égale", engine.isBetter(better, 0))
        assertTrue(!engine.isBetter(worse, 0))
        assertTrue("elle, sans arme, y gagnerait", engine.isBetter(worse, 1))
        val before = engine.stats.attack
        assertEquals(1, engine.equipBest(0))
        assertSame(better, state.equippedIn(RpgSlot.WEAPON))
        assertEquals("la forge n'a pas bougé", 5, state.forges[RpgSlot.WEAPON.ordinal])
        assertTrue("le héros frappe plus fort, forge gardée", engine.stats.attack > before)
        assertEquals("rien d'autre de meilleur dans le sac", 0, engine.equipBest(0))
        // La note ne regarde pas que le combat : à combat égal ou meilleur, une pièce qui rapporte bien plus est meilleure.
        val helm = RpgItem(900, RpgSlot.HELMET, RpgRarity.UNCOMMON, 13, 0, intArrayOf(RpgStat.GOLD.ordinal), doubleArrayOf(1.8))
        val rich = RpgItem(901, RpgSlot.HELMET, RpgRarity.RARE, 13, 0, intArrayOf(RpgStat.FIND.ordinal, RpgStat.GOLD.ordinal), doubleArrayOf(4.8, 11.4))
        val poor = RpgItem(902, RpgSlot.HELMET, RpgRarity.UNCOMMON, 13, 0, intArrayOf(RpgStat.GOLD.ordinal), doubleArrayOf(5.0))
        state.equipped[RpgSlot.HELMET.ordinal] = helm; engine.refresh()
        assertTrue("l'or et la trouvaille comptent", engine.isBetter(rich, 0))
        assertTrue("au combat seul elle ne gagne presque rien", engine.statsWith(rich, 0).combat < engine.stats.combat * 1.01)
        assertTrue("un tout petit gain d'or n'est pas une raison de changer", !engine.isBetter(poor, 0))
        // Un emplacement vide ne se forge pas ; démonter ne rend que le minerai de la rareté.
        assertEquals(RpgEngine.Forge.REFUSED, engine.upgrade(RpgSlot.RING))
        val ore = state.ore
        assertTrue(engine.dismantle(old))
        assertEquals(ore + RpgRarity.COMMON.ore, state.ore)
    }

    @Test
    fun `les deux heros ont chacun leur equipement et leur forge`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val k = RpgSlot.WEAPON.ordinal
        val his = RpgRules.rollItem(state, 10, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        val hers = RpgRules.rollItem(state, 10, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        state.bag.add(his); state.bag.add(hers)
        assertTrue(engine.equip(his, 0))
        val alone = engine.stats.attack
        assertTrue("une épée de plus ne lui sert pas, à elle si", !engine.isBetter(hers, 0) && engine.isBetter(hers, 1))
        assertTrue(engine.equip(hers, 1))
        assertSame(his, state.equippedIn(RpgSlot.WEAPON, 0))
        assertSame(hers, state.equippedIn(RpgSlot.WEAPON, 1))
        assertTrue("le sac est commun : il est vide", state.bag.isEmpty())
        assertTrue("à deux ils frappent plus fort", engine.stats.attack > alone)
        assertEquals("une seule barre de vie : la somme des deux", engine.duo[0].hp + engine.duo[1].hp, engine.stats.hp, 1e-9)
        assertEquals(engine.duo[0].dps() + engine.duo[1].dps(), engine.stats.dps(), 1e-9)
        // Chacun sa forge : forger son épée à elle ne touche pas la sienne à lui.
        state.gold = 1e30; state.ore = 1_000_000; state.dust = 100_000
        val before = engine.duo[0].attack
        assertEquals(RpgEngine.Forge.SUCCESS, engine.upgrade(RpgSlot.WEAPON, 1))
        assertEquals(0, state.forges[k]); assertEquals(1, state.forgesHer[k])
        assertEquals(before, engine.duo[0].attack, 1e-9)
        // Celui qu'on choisit marche devant, et tout cela se sauvegarde.
        engine.lead(1)
        val back = RpgCodec.read(RpgCodec.write(state))
        assertEquals(1, back.lead)
        assertEquals(his.id, back.equippedIn(RpgSlot.WEAPON, 0)!!.id)
        assertEquals(hers.id, back.equippedIn(RpgSlot.WEAPON, 1)!!.id)
        assertEquals(1, back.forgesHer[k])
        // Au combat les deux frappent, et le monstre vise l'un puis l'autre.
        val hits = BooleanArray(2); val targets = BooleanArray(2)
        var guard = 0
        while (guard++ < 20000 && !(hits.all { it } && targets.all { it })) {
            engine.step(0.05f)
            for (i in 0 until engine.events.count) when (engine.events.kind[i]) {
                RpgEvents.HERO_HIT -> hits[if (engine.events.flag[i] and RpgEvents.HER != 0) 1 else 0] = true
                RpgEvents.FOE_HIT -> targets[engine.events.flag[i]] = true
            }
            engine.events.clear()
        }
        assertTrue("les deux héros ont frappé", hits.all { it })
        assertTrue("les deux ont été visés", targets.all { it })
    }

    @Test
    fun `une amelioration refusee ne coute rien`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val helm = RpgRules.rollItem(state, 5, false, 0.0, RpgSlot.HELMET, RpgRarity.RARE)
        state.bag.add(helm)
        assertTrue(engine.equip(helm))
        state.gold = 1.0; state.ore = 50
        assertEquals(RpgEngine.Forge.REFUSED, engine.upgrade(RpgSlot.HELMET))
        assertEquals(1.0, state.gold, 0.0)
        assertEquals(50, state.ore)
        assertEquals(0, state.forges[RpgSlot.HELMET.ordinal])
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
        state.maxFloors[0] = 120
        assertEquals(120, RpgRules.luck(state))
        assertTrue(RpgRules.dropChance(50.0) <= RpgRules.DROP_CHANCE * 2.0)
        assertTrue(RpgRules.dropChance(0.5) > RpgRules.DROP_CHANCE)
    }

    @Test
    fun `le sac plein demonte la piece la moins utile et une meilleure piece n'est pas demontee d'office`() {
        val engine = RpgEngine(RpgState())
        engine.state.autoDismantle = RpgRarity.RARE.ordinal
        play(engine, 1200, manage = false)
        // Le héros est nu : la première pièce de chaque emplacement est forcément meilleure, donc gardée.
        assertTrue("au moins une pièce gardée malgré le démontage automatique", engine.state.bag.isNotEmpty())
        assertTrue("le démontage automatique a rapporté du minerai", engine.state.ore > 0)

        // Sans démontage automatique, tout est gardé jusqu'à ce que le sac soit plein : 50 places, 40 de plus par monde ouvert.
        val hoarder = RpgEngine(RpgState())
        assertEquals(RpgRules.BAG_BASE, hoarder.state.bagRoom)
        play(hoarder, 10_800, manage = false)
        assertTrue("le sac se remplit : ${hoarder.state.bag.size}", hoarder.state.bag.size > 40)
        // Plein, il démonte la pièce la moins utile à chaque nouvelle pièce : il ne déborde jamais, et ce qui reste vaut mieux que ce qui part.
        val full = RpgEngine(RpgState())
        full.state.kills = 100
        repeat(RpgRules.BAG_BASE) { full.state.bag.add(RpgRules.rollItem(full.state, 5, false, 0.0, RpgSlot.BOOTS, RpgRarity.COMMON)) }
        val ore = full.state.ore
        play(full, 600, manage = false)
        assertEquals(RpgRules.BAG_BASE, full.state.bag.size)
        assertTrue("le trop-plein est démonté", full.state.ore > ore)
        for (w in RpgWorld.ALL.indices) full.state.maxFloors[w] = RpgWorld.GATE + 1
        assertEquals(250, full.state.bagRoom)
        // Démonter d'un coup une sélection ne touche que les pièces choisies.
        val keep = hoarder.state.bag.first()
        val gone = hoarder.state.bag.drop(1)
        val dust = hoarder.state.dust
        assertEquals(gone.size, hoarder.dismantleAll(gone))
        assertEquals(listOf(keep), hoarder.state.bag)
        assertTrue(hoarder.state.dust > dust)
    }

    @Test
    fun `le debut de partie avance sans mur`() {
        val engine = RpgEngine(RpgState())
        // Nouveau butin (25/11/2026), boss des dix premiers étages adoucis : environ 5 à 15 min, 11 à 24 à 1 h.
        play(engine, 900)
        assertTrue("étage ${engine.state.floor} après 15 min", engine.state.floor >= 3)
        play(engine, 2700)
        assertTrue("étage ${engine.state.floor} après 1 h", engine.state.floor >= 9)
        for (slot in listOf(RpgSlot.WEAPON, RpgSlot.ARMOR)) assertNotNull("emplacement ${slot.name} vide après 1 h", engine.state.equippedIn(slot))
    }

    /** Un héros taillé pour la profondeur [depth] : tout son équipement en Mythique de ce niveau, Prairie et Forêt montées d'autant. */
    private fun arm(engine: RpgEngine, depth: Int) {
        val s = engine.state
        for (slot in RpgSlot.ALL) {
            val item = RpgRules.rollItem(s, depth, true, 0.0, slot, RpgRarity.MYTHIC)
            s.bag.add(item)
            engine.equip(item)
        }
        s.bag.clear()
        s.levels[RpgWorld.PRAIRIE.ordinal] = depth
        s.levels[RpgWorld.FOREST.ordinal] = depth
        engine.refresh()
    }

    @Test
    fun `chaque monde entraine sa stat et l'experience va au monde ou l'on se bat`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        assertEquals("un monde par stat, sans doublon", RpgWorld.ALL.size, RpgWorld.ALL.map { it.stat }.toSet().size)
        play(engine, 300)
        assertTrue("la Prairie a monté", s.levels[0] > 0)
        assertEquals("le niveau du héros est la somme des mondes", 1 + s.levels.sum(), s.level)
        for (w in 1 until RpgWorld.ALL.size) assertEquals("rien appris dans un monde où il n'est pas allé", 0, s.levels[w])

        // La Prairie endurcit, la Forêt apprend à frapper, la Grotte à encaisser : chacune sa stat, et rien d'autre.
        val hp = engine.stats.hp; val attack = engine.stats.attack; val defense = engine.stats.defense
        s.levels[RpgWorld.PRAIRIE.ordinal] += 10; engine.refresh()
        assertTrue(engine.stats.hp > hp)
        assertEquals(attack, engine.stats.attack, 1e-9)
        s.levels[RpgWorld.FOREST.ordinal] += 10; engine.refresh()
        assertTrue(engine.stats.attack > attack)
        s.levels[RpgWorld.CAVE.ordinal] += 10; engine.refresh()
        assertTrue(engine.stats.defense > defense)
        val gold = engine.stats.gold; val find = engine.stats.find; val crit = engine.stats.crit
        s.levels[RpgWorld.DESERT.ordinal] += 10; s.levels[RpgWorld.ICE.ordinal] += 10; s.levels[RpgWorld.VOLCANO.ordinal] += 10; engine.refresh()
        assertTrue(engine.stats.gold > gold && engine.stats.find > find && engine.stats.crit > crit)
        // Des points, pas des multiplicateurs : dix niveaux de plus donnent toujours la même chose.
        val hp10 = engine.stats.hp; val attack10 = engine.stats.attack
        s.levels[RpgWorld.PRAIRIE.ordinal] += 10; s.levels[RpgWorld.FOREST.ordinal] += 10; engine.refresh()
        assertEquals(hp10 - hp, engine.stats.hp - hp10, 1e-6)
        assertEquals(attack10 - attack, engine.stats.attack - attack10, 1e-6)
        s.levels[RpgWorld.PRAIRIE.ordinal] -= 10; s.levels[RpgWorld.FOREST.ordinal] -= 10; engine.refresh()

        // Dans un autre monde, c'est son niveau à lui qui monte.
        s.maxFloors[0] = RpgWorld.GATE + 1
        assertTrue(engine.travel(1))
        arm(engine, RpgWorld.GATE + 10)
        s.levels[1] = 0; s.xps[1] = 0.0
        engine.refresh()
        play(engine, 120, manage = false)
        assertTrue("la Forêt monte", s.levels[1] > 0)
        assertEquals("la Prairie ne bouge pas", RpgWorld.GATE + 10, s.levels[0])
        // Plus on est monté haut dans un monde, plus son expérience vient vite ; un niveau coûte toujours plus que le précédent.
        assertTrue(RpgRules.xpFor(0, 50, com.Atom2Universe.app.crypto.rpg.engine.RpgFoe.SLIME) > RpgRules.xpFor(0, 10, com.Atom2Universe.app.crypto.rpg.engine.RpgFoe.SLIME))
        for (level in 0 until 400) assertTrue(RpgRules.xpToNext(level + 1) > RpgRules.xpToNext(level))
    }

    @Test
    fun `les chiffres restent petits jusqu'au bout du dernier monde`() {
        val end = (RpgWorld.ALL.size - 1) * RpgWorld.STEP + RpgWorld.GATE
        val boss = RpgRules.foeHp(end, RpgRules.WAVES, com.Atom2Universe.app.crypto.rpg.engine.RpgFoe.KING)
        // Depuis le 22/11 les monstres sont taillés d'après le butin de leur étage : le dernier boss a quelques millions de vie.
        assertTrue("vie du dernier boss : $boss", boss < 2e7 && boss > 2e5)
        // Toujours plus durs que ce qu'ils lâchent, et de plus en plus : c'est ce qui empêche le jeu de s'emballer.
        for (depth in 1 until 3000) assertTrue(RpgRules.foeOver(depth + 1) > RpgRules.foeOver(depth))
        // Un an de jeu assidu (profondeur 1000 environ au banc) : des chiffres qui se lisent encore.
        assertTrue(RpgRules.foeHp(1000, RpgRules.WAVES, com.Atom2Universe.app.crypto.rpg.engine.RpgFoe.KING) < 1e10)
        assertTrue(RpgRules.goldFor(end, com.Atom2Universe.app.crypto.rpg.engine.RpgFoe.KING) < 1e6)
        // Une pièce de dix étages plus haut n'écrase pas l'ancienne : une belle rareté se garde.
        val low = RpgItem(1, RpgSlot.WEAPON, RpgRarity.LEGENDARY, 50, 0, IntArray(0), DoubleArray(0))
        val high = RpgItem(2, RpgSlot.WEAPON, RpgRarity.COMMON, 80, 0, IntArray(0), DoubleArray(0))
        assertTrue(low.base() > high.base())
    }

    @Test
    fun `un combat ne dure pas plus que la limite et un toucher aide sans faire le travail`() {
        // Un héros qui encaisse tout mais ne frappe presque pas : il ne meurt pas sous les coups, c'est le temps qui l'arrête.
        fun tank(): RpgEngine {
            val engine = RpgEngine(RpgState())
            engine.state.levels[RpgWorld.PRAIRIE.ordinal] = 20_000
            engine.state.floors[0] = 170; engine.state.maxFloors[0] = 170
            engine.refresh()
            return engine
        }
        val engine = tank()
        while (engine.phase != RpgEngine.Phase.FIGHT) engine.step(.05f)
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

        // Toucher : au plus un coup tous les TAP_DELAY, chacun une part des dégâts de l'équipe.
        val helped = tank()
        while (helped.phase != RpgEngine.Phase.FIGHT) helped.step(.05f)
        var taps = 0; var tapped = 0.0; var t = 0f
        while (t < 10f && helped.phase == RpgEngine.Phase.FIGHT) {
            helped.tap(); helped.tap()
            helped.step(.05f); t += .05f
            for (i in 0 until helped.events.count) if (helped.events.kind[i] == RpgEvents.HERO_HIT && helped.events.flag[i] == RpgEvents.TAP) { taps++; tapped += helped.events.value[i] }
            helped.events.clear()
        }
        assertTrue("touchers comptés : $taps", taps in 40..(10f / RpgRules.TAP_DELAY).toInt() + 1)
        val perSecond = tapped / t
        assertTrue("en s'y mettant on aide bien", perSecond > helped.teamDps() * 1.0)
        assertTrue("sans dépasser le plafond", perSecond < helped.teamDps() * RpgRules.TAP_SHARE / RpgRules.TAP_DELAY * 1.1)
    }

    @Test
    fun `un monde s'ouvre au boss de l'etage cent et garde son etage et son minerai`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        assertTrue(s.unlocked(0))
        assertTrue("la Forêt est fermée au départ", !s.unlocked(1))
        assertTrue("on ne part pas dans un monde fermé", !engine.travel(1))
        play(engine, 1200)
        assertTrue("vingt minutes ne suffisent plus à ouvrir la Forêt (étage ${s.floor})", !s.unlocked(1))
        s.maxFloors[0] = RpgWorld.GATE
        assertTrue("atteindre l'étage 100 ne suffit pas : il faut battre son boss", !s.unlocked(1))
        s.maxFloors[0] = RpgWorld.GATE + 1
        assertTrue(s.unlocked(1))
        assertTrue("le troisième monde attend le boss du deuxième", !s.unlocked(2))

        val prairieFloor = s.floor
        assertTrue(engine.travel(1))
        val prairieWave = s.waves[0]
        assertEquals(1, s.floor)
        assertEquals("la Forêt 1 est la Prairie 101", 1 + RpgWorld.GATE, s.depth())
        arm(engine, RpgWorld.GATE + 10)
        s.autoDismantle = -1
        // Un quart d'heure : une pièce tous les 30 monstres depuis le 25/11/2026.
        play(engine, 900, manage = false)
        assertTrue("le minerai et les vivres tombent dans tous les mondes", s.ore > 0 && s.food > 0)
        assertTrue("le butin de Forêt porte sa profondeur", s.bag.any { it.level > RpgWorld.STEP })

        assertTrue(engine.travel(0))
        assertEquals("la Prairie a gardé son étage", prairieFloor, s.floor)
        assertEquals("et sa vague", prairieWave, s.wave)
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
        assertEquals(0, s.dust)
        assertTrue("un autre bonus est proposé", passed.stat != stats[1])
        assertEquals(stats.toList(), ring.bonusStats.toList())
        assertTrue("la refonte suivante coûte plus cher", RpgRules.rerollDust(ring) > first)
        // Garder : le bonus proposé remplace l'ancien.
        s.dust = 1000
        val offer = engine.reroll(ring, 1)!!
        assertTrue(engine.keepReforge(ring, offer))
        assertEquals(offer.stat, ring.bonusStats[1]); assertEquals(offer.value, ring.bonusValues[1], 0.0)
        for (i in stats.indices) if (i != 1) { assertEquals(stats[i], ring.bonusStats[i]); assertEquals(values[i], ring.bonusValues[i], 0.0) }
        assertEquals("jamais deux fois le même bonus", ring.bonusStats.size, ring.bonusStats.toSet().size)
        assertNull(engine.reroll(ring, 9))
        // Un maximum refondu reste un maximum, sur la nouvelle sorte.
        ring.bonusValues[1] = ring.kind(1).high
        val top = engine.reroll(ring, 1)!!
        assertEquals("le maximum est gardé", top.kind.high, top.value, 1e-9)
    }

    @Test
    fun `un parchemin monte le tirage sans jamais descendre`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        val ring = RpgRules.rollItem(s, 20, false, 0.0, RpgSlot.RING, RpgRarity.EPIC)
        s.bag.add(ring)
        ring.bonusValues[0] = ring.kind(0).low
        assertTrue("sans parchemin, rien", !engine.canUseScroll(ring, 0))
        s.scrolls = 100
        var used = 0
        while (engine.canUseScroll(ring, 0)) {
            val before = ring.bonusValues[0]
            assertTrue(engine.useScroll(ring, 0)); used++
            assertTrue("toujours plus haut", ring.bonusValues[0] > before)
        }
        assertEquals("plusieurs parchemins mènent au maximum", ring.kind(0).high, ring.bonusValues[0], 1e-9)
        assertEquals(100 - used, s.scrolls)
        assertEquals(s.scrolls, RpgCodec.read(RpgCodec.write(s)).scrolls)
    }

    @Test
    fun `seules les legendaires et les mythiques portent un pouvoir`() {
        val s = RpgEngine(RpgState()).state
        fun piece(slot: RpgSlot, rarity: RpgRarity) = RpgRules.rollItem(s, 20, false, 0.0, slot, rarity)
        assertTrue(piece(RpgSlot.WEAPON, RpgRarity.LEGENDARY).power >= 0)
        assertTrue("une Épique n'a pas de pouvoir", piece(RpgSlot.RING, RpgRarity.EPIC).power < 0)
    }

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
        // Le bouclier : une part de la vie au début de chaque combat, moitié plus pour une Mythique.
        wear(RpgSlot.SHIELD, RpgPower.BARRIER)
        while (engine.phase != RpgEngine.Phase.FIGHT) engine.step(.05f)
        assertEquals(engine.stats.hp * RpgPower.BARRIER.value / 100.0, engine.barrier, 1e-6)
        // Un pouvoir ne compte qu'une fois par héros : le même sur deux de ses pièces ne donne rien de plus.
        wear(RpgSlot.HELMET, RpgPower.BARRIER)
        assertEquals(RpgPower.BARRIER.value / 100.0, engine.stats.power(RpgPower.BARRIER), 1e-9)
        val twice = engine.stats.power
        s.equipped[RpgSlot.HELMET.ordinal] = RpgItem(s.nextId++, RpgSlot.HELMET, RpgRarity.LEGENDARY, 1, 3, IntArray(0), DoubleArray(0)); engine.refresh()
        assertEquals("la note ne monte pas pour un pouvoir en double", engine.stats.power, twice, 1e-9)
        s.equipped[RpgSlot.HELMET.ordinal] = null; engine.refresh()
        // Porté aussi par elle, il s'ajoute.
        s.equippedHer[RpgSlot.SHIELD.ordinal] = RpgItem(s.nextId++, RpgSlot.SHIELD, RpgRarity.LEGENDARY, 1, 3, IntArray(0), DoubleArray(0), power = RpgPower.BARRIER.ordinal)
        engine.refresh()
        assertEquals(2 * RpgPower.BARRIER.value / 100.0, engine.stats.power(RpgPower.BARRIER), 1e-9)
        s.equippedHer[RpgSlot.SHIELD.ordinal] = null; engine.refresh()

        // La foudre et les épines frappent le monstre.
        wear(RpgSlot.WEAPON, RpgPower.STORM)
        wear(RpgSlot.ARMOR, RpgPower.THORNS)
        s.floors[0] = 40
        assertTrue("la foudre tombe", count(60, RpgEvents.STORM) > 0)
        assertTrue("les épines renvoient", count(60, RpgEvents.THORNS) > 0)

        // Courir plus vite vers le monstre suivant.
        val slow = engine.walkTime()
        wear(RpgSlot.BOOTS, RpgPower.HASTE)
        assertTrue(engine.walkTime() < slow)

        // Face à un monstre bien trop fort : il se relève une fois, puis tombe quand même.
        wear(RpgSlot.HELMET, RpgPower.PHOENIX)
        s.floors[0] = 400; s.maxFloors[0] = 400
        assertTrue("il se relève", count(60, RpgEvents.REVIVED) > 0)
        assertTrue("sans pouvoir, pas de second souffle", RpgEngine(RpgState()).stats.power(RpgPower.PHOENIX) == 0.0)
    }

    @Test
    fun `les compagnons se recrutent s'entrainent et se battent tous ensemble`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        s.gold = 1e60
        assertEquals("un compagnon par monde à partir du deuxième", RpgWorld.ALL.size - 1, RpgAlly.ALL.size)
        for (a in RpgAlly.ALL) assertEquals(a.ordinal + 1, a.world)
        s.food = 1000
        val first = RpgAlly.ALL[0]
        assertTrue("la première recrutée soigne", first.heals)
        assertTrue("pas de compagnon tant que la Forêt est fermée", !engine.canRecruit(first))
        s.maxFloors[RpgWorld.PRAIRIE.ordinal] = RpgWorld.GATE + 1
        s.food = 0
        assertTrue("il faut des vivres", !engine.canRecruit(first))
        s.ore = 1000
        assertTrue("le minerai ne nourrit personne", !engine.canRecruit(first))
        s.food = 1000
        assertTrue(engine.recruit(first))
        assertEquals("recrutée, elle est là aussitôt", 1, s.allies[first.ordinal])
        assertTrue("déjà recruté", !engine.recruit(first))

        // Un compagnon ne dépasse pas le niveau de son monde : celui d'un autre monde ne compte pas.
        assertTrue(!engine.canTrain(first))
        s.levels[RpgWorld.PRAIRIE.ordinal] = 9
        assertTrue(!engine.canTrain(first))
        s.levels[RpgWorld.FOREST.ordinal] = 4
        assertTrue(engine.train(first))
        assertEquals(2, s.allies[first.ordinal])

        // Chaque monde ouvert amène le sien ; le voleur rapporte de l'or.
        for (w in 0 until RpgWorld.ALL.size - 1) s.maxFloors[w] = RpgWorld.GATE + 1
        val alone = engine.teamDps()
        for (a in RpgAlly.ALL) if (a != first && a != RpgAlly.THIEF) assertTrue(a.name, engine.recruit(a))
        assertTrue("ceux qui frappent se battent aussitôt", engine.teamDps() > alone)
        val gold = engine.stats.gold
        assertTrue(engine.recruit(RpgAlly.THIEF))
        assertTrue(engine.stats.gold > gold)

        // Un combat long : un héros très résistant mais sans arme, à un étage qui tient. Tout le monde agit.
        val armor = RpgRules.rollItem(s, 60, true, 0.0, RpgSlot.ARMOR, RpgRarity.MYTHIC)
        s.bag.add(armor); engine.equip(armor)
        s.floors[0] = 40; s.waves[0] = 1
        val acted = IntArray(RpgAlly.ALL.size)
        repeat(2400) {
            engine.step(.05f)
            for (i in 0 until engine.events.count)
                if (engine.events.kind[i] == RpgEvents.ALLY_HIT || engine.events.kind[i] == RpgEvents.ALLY_HEAL) acted[engine.events.flag[i]]++
            engine.events.clear()
        }
        for (a in RpgAlly.ALL) assertTrue("${a.name} a agi ${acted[a.ordinal]} fois", acted[a.ordinal] > 2)
    }

    @Test
    fun `le boss de l'etage cinquante donne le familier de son monde et tous les familiers comptent`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        arm(engine, RpgRules.PET_FLOOR + 30)
        s.floors[0] = RpgRules.PET_FLOOR; s.waves[0] = RpgRules.WAVES
        var guard = 0
        while (s.pets[RpgPet.SLIMELET.ordinal] == 0 && guard++ < 2400) { engine.step(.05f); engine.events.clear() }
        assertTrue("le Mini-slime est trouvé", s.pets[RpgPet.SLIMELET.ordinal] >= 1)
        val bonus = engine.stats.gold
        assertTrue("trouvé, il donne son bonus sans rien toucher", bonus >= RpgPet.SLIMELET.base / 100.0)
        // Il grandit avec les monstres battus dans son monde, sans rien dépenser, et s'arrête au niveau de son monde.
        s.levels[0] = 30
        val level = s.pets[0]
        engine.addPetXp(0, RpgRules.petKills(level) - .5)
        assertEquals("pas encore assez de monstres", level, s.pets[0])
        engine.addPetXp(0, 1.0)
        assertEquals(level + 1, s.pets[0])
        assertTrue("grandi, il donne plus", engine.stats.gold > bonus)
        engine.addPetXp(0, 1e9)
        assertEquals("il ne dépasse pas son monde", 30, s.pets[0])
        engine.addPetXp(0, 1e9)
        assertEquals(30, s.pets[0])
        // Un deuxième familier s'ajoute au premier, il ne le remplace pas.
        val fed = engine.stats.gold
        val find = engine.stats.find
        s.pets[RpgPet.FOX.ordinal] = 1
        engine.refresh()
        assertTrue(engine.stats.find > find)
        assertEquals(fed, engine.stats.gold, 1e-9)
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
    fun `la sauvegarde se relit a l'identique`() {
        val engine = RpgEngine(RpgState())
        play(engine, 900)
        play(engine, 120, manage = false)
        engine.state.allies[RpgAlly.MAGE.ordinal] = 3
        engine.state.pets[RpgPet.FOX.ordinal] = 2
        engine.state.bag.add(RpgRules.rollItem(engine.state, 9, true, 0.0, RpgSlot.RING, RpgRarity.LEGENDARY).also { it.rerolls = 2 })
        engine.refresh()
        engine.state.lastSeen = 1_763_600_000_000L
        engine.state.bagSeen = 5L
        val text = RpgCodec.write(engine.state)
        val back = RpgCodec.read(text)
        assertEquals(text, RpgCodec.write(back))
        assertEquals(engine.stats.power, RpgEngine(back).stats.power, 1e-9)
        // Un fichier abîmé ou vide donne une partie neuve, pas un plantage.
        assertEquals(1, RpgCodec.read("n'importe quoi\nE=1,2").floor)
        assertEquals(1, RpgCodec.read(null).level)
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
        s.bag.add(worn); assertTrue(engine.equip(worn, 0))
        worn.favorite = true
        val strong = RpgRules.rollItem(s, 60, false, 0.0, RpgSlot.WEAPON, RpgRarity.COMMON)
        s.bag.add(strong)
        assertTrue("pas à sa place à lui", !engine.isBetter(strong, 0))
        assertEquals(0, engine.equipBest(0))
        assertTrue(s.gear(0)[RpgSlot.WEAPON.ordinal] === worn)
    }

    @Test
    fun `de l'or en plus ne rachete pas un combat plus faible`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        val worn = RpgItem(910, RpgSlot.AMULET, RpgRarity.RARE, 20, 0, intArrayOf(RpgStat.ATTACK.ordinal, RpgStat.SPEED.ordinal), doubleArrayOf(3.0, 3.5))
        s.bag.add(worn); assertTrue(engine.equip(worn, 0))
        val gold = RpgItem(911, RpgSlot.AMULET, RpgRarity.RARE, 20, 0, intArrayOf(RpgStat.GOLD.ordinal, RpgStat.FIND.ordinal), doubleArrayOf(30.0, 30.0))
        s.bag.add(gold)
        assertTrue("la note monte", engine.powerWith(gold, 0) > engine.stats.power)
        assertTrue("mais l'équipe frappe moins fort : pas de flèche", !engine.isBetter(gold, 0))
    }

    /** Fait tourner le moteur jusqu'à la fin du combat en cours (victoire ou défaite). */
    private fun fightOut(engine: RpgEngine): RpgEngine.Phase {
        var guard = 0
        while (engine.phase != RpgEngine.Phase.FIGHT && guard++ < 2000) { engine.step(.05f); engine.events.clear() }
        while (engine.phase == RpgEngine.Phase.FIGHT && guard++ < 20000) { engine.step(.05f); engine.events.clear() }
        return engine.phase
    }

    @Test
    fun `partir dans un autre monde juste apres un boss battu garde l'etage gagne`() {
        val state = RpgState()
        state.maxFloors[0] = RpgWorld.GATE + 1
        val engine = RpgEngine(state)
        arm(engine, 40)
        state.floor = 5; state.wave = RpgRules.WAVES
        assertEquals(RpgEngine.Phase.WIN, fightOut(engine))
        assertTrue(engine.foe.boss)
        // Le boss vient de tomber, son butin est donné : le joueur part avant que les héros reprennent la route.
        assertTrue(engine.travel(1))
        assertEquals("l'étage du boss battu est acquis", 6, state.floors[0])
        assertEquals(1, state.waves[0])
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
        // Les héros reprennent la route : le même étage, pour de bon cette fois.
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
        // Un monstre ordinaire battu ouvre, très rarement, un étage bonus (RpgRules.BONUS_ANY_FIGHT, 0,3 %), qui
        // commence à sa première vague.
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
                if (state.zombie) {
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
        // Le tour de zombies : neuf zombies, puis leur chef à la place du boss ; battu, l'étage se rejoue pour de bon.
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
        // Chaque couleur laisse la ressource de sa flamme.
        for (kind in 1..3) {
            val state = RpgState()
            state.maxFloors[0] = RpgWorld.GATE + 1 // le premier compagnon peut être recruté : les vivres tombent
            val engine = RpgEngine(state)
            engine.aura = kind
            engine.step(2f)
            assertEquals(RpgEngine.Phase.FIGHT, engine.phase)
            assertEquals(RpgRules.foeHp(1, 1, engine.foe) * RpgRules.AURA_HP, engine.foeMaxHp, 1e-9)
            val ore = state.ore; val dust = state.dust; val food = state.food
            assertEquals(RpgEngine.Phase.WIN, fightOut(engine))
            assertTrue(state.ore - ore >= if (kind == 1) RpgRules.AURA_ORE else 0)
            assertEquals(if (kind == 2) RpgRules.AURA_DUST else 0, state.dust - dust)
            assertTrue(state.food - food >= if (kind == 3) RpgRules.AURA_FOOD else 0)
            assertEquals(1L, state.auraSlain.sum())
        }
        // La dorée laisse une pièce à coup sûr.
        val gold = RpgEngine(RpgState())
        gold.state.kills = 100
        gold.aura = 4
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
    fun `une collection terminee renforce toute la piece portee a son emplacement`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        val k = RpgSlot.BOOTS.ordinal; val r = RpgRarity.RARE.ordinal
        // Des bottes rares avec un bonus de vie : la collection doit grandir leur stat de base et ce bonus.
        val boots = RpgItem(state.nextId++, RpgSlot.BOOTS, RpgRarity.RARE, 10, 0, intArrayOf(RpgStat.CRIT.ordinal), doubleArrayOf(1.0))
        state.bag.add(boots)
        assertTrue(engine.equip(boots))
        val hp = engine.duo[0].hp; val crit = engine.duo[0].crit
        // Ce que les héros possèdent entre dans les collections dès que l'écran donne son catalogue.
        engine.catalog = engine.catalog
        assertEquals(1, java.lang.Long.bitCount(state.found[0][k][r]))
        assertEquals(0, state.complete[k])
        // Tous les dessins de bottes de la Prairie trouvés en Rare, sauf un : rien encore.
        val size = engine.catalog.size(RpgSlot.BOOTS, 0)
        state.found[0][k][r] = ((1L shl size) - 1L) and (1L shl (engine.catalog.skin(boots) + 1) % size).inv()
        engine.catalog = engine.catalog
        assertEquals(0, state.complete[k])
        assertEquals(hp, engine.duo[0].hp, 1e-9)
        // Le dernier : la collection est terminée, les bottes portées gagnent sur leur stat de base et sur leur bonus.
        state.found[0][k][r] = (1L shl size) - 1L
        engine.catalog = engine.catalog
        assertEquals(1, state.complete[k])
        assertTrue(engine.collectionDone(0, RpgSlot.BOOTS, r))
        assertTrue(engine.duo[0].hp > hp)
        assertTrue(engine.duo[0].crit > crit)
        assertEquals(0.05 + RpgRules.soft(boots.affix(0) * (1.0 + RpgRules.COLLECT_STEP / 100.0) / 100.0, RpgRules.CRIT_SOFT), engine.duo[0].crit, 1e-9)
        // Une autre rareté, un autre monde : d'autres collections.
        assertEquals(0L, state.found[0][k][RpgRarity.COMMON.ordinal]); assertEquals(0L, state.found[1][k][r])
        // Une pièce garde le monde où elle est tombée ; les collections survivent à la sauvegarde.
        state.world = 0
        val far = RpgRules.rollItem(state, 200, false, 0.0, RpgSlot.RING, RpgRarity.COMMON, world = 2)
        state.bag.add(far)
        val back = RpgCodec.read(RpgCodec.write(state))
        assertEquals(2, back.bag.last().world)
        assertEquals(state.found[0][k].toList(), back.found[0][k].toList())
        assertEquals(1, RpgEngine(back).state.complete[k])
    }

    @Test
    fun `le demontage automatique n'empeche pas une piece d'entrer dans sa collection`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        state.autoDismantle = RpgRarity.LEGENDARY.ordinal
        // Les deux héros déjà bien habillés (25/11/2026 : avec une pièce tous les 30 monstres, un héros nu garde presque tout ce qui tombe).
        arm(engine, 40)
        for (slot in RpgSlot.ALL) { val item = RpgRules.rollItem(state, 40, true, 0.0, slot, RpgRarity.MYTHIC); state.bag.add(item); engine.equip(item, 1) }
        state.bag.clear(); engine.refresh()
        // Un joueur qui ne fait rien : on compte les pièces démontées d'office, par rareté (45 minutes : il faut
        // d'abord remplir le sac, plus lentement depuis la vie des monstres × 1,5).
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
        assertTrue(state.gold > gold); assertEquals(ore + RpgRules.MIMIC_ORE, state.ore)
        assertEquals(floor, state.floor); assertEquals(wave, state.wave); assertEquals(kills, state.kills)
        assertEquals(RpgEngine.Phase.WALK, engine.phase)
        assertEquals(1L, RpgCodec.read(RpgCodec.write(state)).slain[RpgRules.MIMIC])
        // Quitter et revenir ne ramène pas le coffre plus vite : l'attente est dans la sauvegarde.
        val back = RpgEngine(RpgCodec.read(RpgCodec.write(state)))
        assertTrue(back.state.chestIn >= RpgRules.MIMIC_MIN - 1f)
        var waited = 0f
        while (waited < RpgRules.MIMIC_MIN - 2f) { back.step(.05f); waited += .05f }
        assertTrue(back.chest < 0f)
        // Trop fort pour les héros : ils ne perdent rien, pas même leur étage.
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

    @Test
    fun `le bestiaire compte les monstres battus et ses paliers les fragilisent`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        play(engine, 300, manage = false)
        assertEquals(state.kills, state.slain.sum() + state.slainAlt.sum())
        assertTrue(RpgRules.beastBoss(RpgRules.MIMIC) && RpgRules.beastBoss(RpgRules.MIMIC - 1) && !RpgRules.beastBoss(RpgRules.MIMIC - 2))
        // Les paliers : 100, 1 000, 10 000… pour un monstre ordinaire, dix fois moins pour un boss.
        val snake = RpgRules.beast(0, 1, 1, false); val boss = RpgRules.beast(0, 1, RpgRules.WAVES, false)
        assertEquals(0, RpgRules.beastTier(snake, 99)); assertEquals(1, RpgRules.beastTier(snake, 100)); assertEquals(3, RpgRules.beastTier(snake, 10_000))
        assertEquals(2, RpgRules.beastTier(boss, 100))
        assertTrue(RpgRules.beast(0, 60, RpgRules.WAVES, false) != boss)
        // Chaque monstre de chaque monde et chaque zombie a sa place, sans doublon.
        val seen = HashSet<Int>()
        for (w in RpgWorld.ALL.indices) for (f in intArrayOf(1, 2, 3, 4, 5, 60)) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(w, f, wave, false)
        for (f in 1..20) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(0, f, wave, true)
        for (f in 1..20) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(0, f, wave, true, critter = true)
        for (f in 1..20) for (wave in 1..RpgRules.WAVES) seen += RpgRules.beast(0, f, wave, true, horde = true)
        assertEquals(RpgRules.BEASTS - 1, seen.size)  // tous, sauf le mimic
        assertTrue(RpgRules.beastBoss(RpgRules.CRITTER_CHIEF) && !RpgRules.beastBoss(RpgRules.CRITTER))
        assertTrue(RpgRules.beastBoss(RpgRules.HORDE_CHIEF) && !RpgRules.beastBoss(RpgRules.HORDE))
        // Deux paliers : 4 % de dégâts en plus, donc autant de vie en moins à abattre.
        val fresh = RpgEngine(RpgState())
        fresh.state.addKills(snake, RpgRules.drawing(snake, fresh.foePick), 1_000)
        fresh.step(2f)
        assertEquals(RpgRules.foeHp(1, 1, fresh.foe) / 1.04, fresh.foeMaxHp, 1e-9)
        // Le bestiaire survit à la sauvegarde.
        state.auraSlain[snake] = 3
        state.addKills(snake, 2, 7); state.addKills(snake, 3, 2, aura = true)
        val back = RpgCodec.read(RpgCodec.write(state))
        assertEquals(state.slain.toList(), back.slain.toList())
        assertEquals(state.auraSlain.toList(), back.auraSlain.toList())
        assertEquals(state.slainAlt.toList(), back.slainAlt.toList())
        assertEquals(state.auraSlainAlt.toList(), back.auraSlainAlt.toList())
        // Chaque dessin a son compte et ses paliers : battre l'un ne fragilise pas l'autre.
        val twin = RpgState()
        twin.addKills(snake, 1, 1_000)
        assertEquals(4.0, RpgRules.beastBonus(twin, snake, 1), 1e-9)
        assertEquals(0.0, RpgRules.beastBonus(twin, snake, 0), 1e-9)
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
    fun `les deux boss se relaient tous les dix etages, puis chacun son tour au-dela du 100`() {
        for (f in 1..10) assertTrue(!RpgRules.secondBoss(f, 0))
        for (f in 11..20) assertTrue(RpgRules.secondBoss(f, 0))
        for (f in 21..30) assertTrue(!RpgRules.secondBoss(f, 1))
        assertTrue(RpgRules.secondBoss(100, 0))
        // Chacun sa place au bestiaire.
        assertTrue(RpgRules.beast(1, 5, RpgRules.WAVES, false) != RpgRules.beast(1, 15, RpgRules.WAVES, false))
        // Au-delà du 100 : un héros sans équipement tombe trois fois devant le boss du même étage, qui change à chaque fois.
        val engine = RpgEngine(RpgState())
        val s = engine.state
        s.floor = 150; s.maxFloor = 150
        val seen = ArrayList<Boolean>()
        var last = engine.phase
        var guard = 0
        while (s.bossTurn < 3 && guard++ < 200_000) {
            // Le tour après une défaite peut être un étage de zombies : ici, seuls les boss du monde comptent.
            if (engine.phase == RpgEngine.Phase.WALK) { s.floor = 150; s.wave = RpgRules.WAVES; s.pushing = true; s.zombie = false }
            engine.step(.05f); engine.events.clear()
            if (last != RpgEngine.Phase.FIGHT && engine.phase == RpgEngine.Phase.FIGHT) { assertTrue(engine.foe.boss); seen += s.secondBoss() }
            last = engine.phase
        }
        assertEquals(150, s.floor)
        assertEquals(listOf(false, true, false), seen)
        assertEquals(s.bossTurns.toList(), RpgCodec.read(RpgCodec.write(s)).bossTurns.toList())
        // En deçà du 100, une défaite ne change pas le tour : c'est l'étage qui décide.
        val low = RpgEngine(RpgState())
        low.state.floor = 50; low.state.maxFloor = 50; low.state.wave = RpgRules.WAVES
        guard = 0
        while (low.phase != RpgEngine.Phase.DOWN && guard++ < 100_000) low.step(.05f)
        while (low.phase == RpgEngine.Phase.DOWN && guard++ < 200_000) low.step(.05f)
        assertEquals(50, low.state.floor)
        assertEquals(0, low.state.bossTurn)
    }

    @Test
    fun `un coffre de la boutique se paie, et chaque emplacement a sa propre garantie`() {
        val state = RpgState()
        val engine = RpgEngine(state)
        // Sans or, rien.
        assertNull(engine.openChest())
        state.maxFloors[0] = 60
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
            val ore = state.ore; val dust = state.dust; val food = state.food; val stones = state.runes.sum()
            val chest = engine.openChest()!!
            assertEquals(before - price, state.gold, 1e-6)
            val item = chest.item
            if (item != null) {
                assertSame(RpgSlot.BOOTS, item.slot)
                assertEquals(60, item.level)
                assertEquals(item.rarity.ordinal, chest.rarity)
                sinceEpic = if (chest.rarity >= RpgRarity.EPIC.ordinal) 0 else sinceEpic + 1
                sinceLegend = if (chest.rarity >= RpgRarity.LEGENDARY.ordinal) 0 else sinceLegend + 1
                assertTrue(sinceEpic < RpgRules.CHEST_EPIC)
                assertTrue(sinceLegend < RpgRules.CHEST_LEGEND)
            } else {
                lots++
                when (chest.lot) {
                    RpgChest.ORE -> assertEquals(ore + chest.amount, state.ore)
                    RpgChest.DUST -> assertEquals(dust + chest.amount, state.dust)
                    // Une pierre runique vient seule, avec la couleur de sa rareté.
                    RpgChest.RUNE -> { runes++; assertEquals(stones + 1, state.runes.sum()); assertEquals(RpgRules.runeRarity(chest.rune), chest.rarity) }
                    RpgChest.SCROLL -> { lots--; scrolls++; assertEquals(scrolls, state.scrolls) }
                    else -> assertEquals(food + chest.amount, state.food)
                }
            }
        }
        // La garantie des bottes n'a touché aucun autre emplacement.
        for (slot in RpgSlot.ALL) if (slot != RpgSlot.BOOTS) {
            assertEquals(0, state.chestEpic[slot.ordinal]); assertEquals(0, state.chestLegend[slot.ordinal])
        }
        assertTrue(state.bag.size <= state.bagRoom)
        // Les ressources sortent de n'importe quel coffre, environ une fois sur quatre.
        assertTrue("lots : $lots", lots in 140..260)
        assertTrue("des pierres runiques parmi les lots", runes > 0)
        assertTrue("quelques parchemins, rares : $scrolls", scrolls in 5..45)
        assertEquals(800L, state.chests)
        val back = RpgCodec.read(RpgCodec.write(state))
        assertEquals(state.chestAim.toList(), back.chestAim.toList())
        assertEquals(state.chestEpic.toList(), back.chestEpic.toList())
        assertEquals(state.chestLegend.toList(), back.chestLegend.toList())
        assertEquals(state.chests, back.chests)
    }

    @Test
    fun `le pouvoir d'une piece est celui de son dessin et de la famille de son emplacement`() {
        val s = RpgState()
        s.world = 1
        val seen = HashSet<Int>()
        repeat(1200) {
            val slot = RpgSlot.ALL[it % RpgSlot.ALL.size]
            s.world = 1 + it % 5
            val item = RpgRules.rollItem(s, 120, true, 0.0, slot, if (it % 3 == 0) RpgRarity.MYTHIC else RpgRarity.LEGENDARY)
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
        // Les pièces de la Prairie n'évoquent rien ; ailleurs, le nom choisit les sorts.
        repeat(50) { assertEquals(0, RpgRules.rollItem(state, 10, false, 0.0).element) }
        // Trois épées jumelles, de feu, d'eau et sans thème : en Forêt, elles valent exactement pareil.
        fun sword(element: Int) = RpgItem(state.nextId++, RpgSlot.WEAPON, RpgRarity.COMMON, 100, 0, IntArray(0), DoubleArray(0), world = 1).also { it.element = element }
        state.maxFloors[0] = 101; state.world = 1
        engine.refresh()
        val plain = engine.powerWith(sword(0), 0)
        assertEquals(plain, engine.powerWith(sword(RpgElement.FIRE.ordinal), 0), 1e-9)
        assertEquals(plain, engine.powerWith(sword(RpgElement.WATER.ordinal), 0), 1e-9)
        // Le thème n'est pas dans la sauvegarde : le moteur le redonne aux pièces à la relecture.
        val far = RpgRules.rollItem(state, 120, false, 0.0, RpgSlot.RING, RpgRarity.RARE, world = 3)
        assertTrue(far.element != 0)
        state.bag.add(far)
        assertEquals(far.element, RpgEngine(RpgCodec.read(RpgCodec.write(state))).state.bag.last().element)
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
        s.floors[0] = 30; s.maxFloors[0] = 30
        wear(RpgSlot.WEAPON, RpgPower.BURN)
        assertTrue("le monstre brûle", count(60, RpgPower.BURN) > 0)
        wear(RpgSlot.SHIELD, RpgPower.DODGE)
        assertTrue("des coups sont esquivés", count(240, RpgPower.DODGE) > 0)
        // Les dégâts en trop et le fauchage entament le monstre suivant, jamais plus que la moitié de sa vie.
        s.floors[0] = 1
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
    fun `les affixes en points s'ajoutent a la stat de base et grandissent comme elle, touchers et minerai servent a l'equipe`() {
        val engine = RpgEngine(RpgState())
        val s = engine.state
        val bare = RpgRules.stats(s, RpgStats()).let { Triple(it.attack, it.tap, it.ore) }
        val ring = RpgItem(s.nextId++, RpgSlot.RING, RpgRarity.RARE, 1, 0,
            intArrayOf(RpgAffix.ATTACK_POINTS.ordinal, RpgAffix.TAP.ordinal, RpgAffix.ORE.ordinal), doubleArrayOf(30.0, 10.0, 8.0))
        // 30 % de l'attaque d'une arme du même niveau, arrondi au dixième ; cent étages plus haut, autant que l'arme a grandi.
        assertEquals(Math.round(RpgSlot.WEAPON.base * 30.0 / 100.0 * 10.0) / 10.0, ring.affix(0), 1e-9)
        assertEquals(RpgSlot.WEAPON.base * 30.0 / 100.0 * RpgRules.ITEM_GROWTH.pow(100), ring.affix(0, 101), 0.06)
        assertEquals(10.0, ring.affix(1), 1e-9)
        s.bag.add(ring)
        assertTrue(engine.equip(ring, 0))
        val worn = RpgRules.stats(s, RpgStats())
        val ringBase = ring.base()
        assertTrue("les points comptent avant les pourcentages", worn.attack > bare.first + (ringBase + ring.affix(0)) * RpgRules.DUO_SHARE * 0.99)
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
        // Tueur de boss renforcé de moitié : 12 % au lieu de 8 %, pour celui qui le porte ; la pièce la plus forte compte.
        val engine = RpgEngine(RpgState())
        val st = engine.state
        val sword = RpgItem(st.nextId++, RpgSlot.WEAPON, RpgRarity.LEGENDARY, 1, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal, RpgAffix.POWER.ordinal), doubleArrayOf(2.0, 50.0), power = RpgPower.SLAYER.ordinal)
        val gloves = RpgItem(st.nextId++, RpgSlot.GLOVES, RpgRarity.LEGENDARY, 1, 0,
            intArrayOf(RpgAffix.ATTACK.ordinal), doubleArrayOf(2.0), power = RpgPower.SLAYER.ordinal)
        st.bag.add(sword); st.bag.add(gloves)
        assertTrue(engine.equip(sword, 0)); assertTrue(engine.equip(gloves, 0))
        assertEquals(RpgPower.SLAYER.value * 1.5 / 100.0, engine.stats.power(RpgPower.SLAYER), 1e-9)
        assertEquals(50.0, sword.affix(1, 300), 1e-9)
        // Il ne se refond pas ; les autres oui, sans jamais tirer un affixe de pouvoir.
        st.dust = 1_000_000
        assertTrue(!engine.canReroll(sword, 1))
        repeat(50) { assertTrue(engine.keepReforge(sword, engine.reroll(sword, 0)!!)); assertTrue(sword.kind(0) != RpgAffix.POWER) }
        assertEquals(RpgAffix.POWER, sword.kind(1))
    }
}
