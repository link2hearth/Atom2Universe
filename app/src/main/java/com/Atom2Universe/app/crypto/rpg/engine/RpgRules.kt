package com.Atom2Universe.app.crypto.rpg.engine

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Toutes les formules et tous les réglages de l'idle RPG, en un seul endroit. */
object RpgRules {
    /** Vagues par étage ; la dernière est le boss. */
    const val WAVES = 25
    /** Ce que le boss, dernière vague, a de vie et d'attaque en plus du premier monstre de l'étage. */
    private const val WAVE_RISE = 0.18
    /**
     * Les monstres ordinaires (pas les boss) ont [COMMON_HP] fois plus de vie et frappent d'autant moins fort : leurs
     * combats durent plus longtemps sans coûter plus de vie au héros (26/11/2026, sa demande : « ils ont vraiment peu
     * de vie […] quitte à droper plus »). Ce qu'ils laissent est multiplié d'autant : or, expérience, minerai, vivres,
     * chance de pièce, boule à paysage, expérience des familiers. Comme la marche entre deux monstres ne s'allonge
     * pas, le butin par minute monte un peu ; les étages, eux, se montent un peu moins vite.
     */
    const val COMMON_HP = 2.0
    /**
     * L'étage bonus ([BONUS_ANY_FIGHT]) ne compte pas : son chef battu, le héros joue l'étage pour de bon, sans que le
     * compteur monte. Ses monstres lâchent [ZOMBIE_DROP] fois plus souvent une pièce, son chef toujours une (tirée
     * comme celle d'un boss) ; il a [ZOMBIE_BOSS_HP] fois la vie du boss de l'étage.
     *
     * Chance qu'un monstre ordinaire battu ouvre aussitôt un étage bonus (sa demande du 24/11/2026 : « après tous les
     * combats, en super rare ») : 0,1 % pour chacun des trois étages bonus, soit 0,3 % en tout.
     */
    const val BONUS_ANY_FIGHT = 0.003
    const val ZOMBIE_DROP = 2.0
    const val ZOMBIE_BOSS_HP = 0.95
    const val MODELS = 5
    /** Les zombies ordinaires sont de [ZOMBIE_KINDS] sortes, qui tournent d'une vague et d'un étage à l'autre ; leur chef est à part. */
    const val ZOMBIE_KINDS = 13
    fun zombieKind(floor: Int, wave: Int): Int = (wave - 1 + floor * 4) % ZOMBIE_KINDS
    /**
     * Un étage bonus sur deux est celui des critters (sa demande du 23/11/2026 : « partagé dans le même pool ») : la
     * forêt mystérieuse, ses [CRITTER_KINDS] bêtes du pack Foozle puis leur chef, le roi tortue. Mêmes règles que le
     * cimetière (butin, chef, pierre runique) ; seuls le décor et les monstres changent.
     */
    const val CRITTER_SHARE = 1.0 / 3
    const val CRITTER_KINDS = 12
    fun critterKind(floor: Int, wave: Int): Int = (wave - 1 + floor * 5) % CRITTER_KINDS
    /**
     * Un étage bonus sur trois est le camp de guerre de la horde (sa demande du 23/11/2026, « comme les zombies et
     * critters ») : ses [HORDE_KINDS] gobelins, squelettes et bêtes de guerre du giga pack, puis leur chef, le warg.
     * Mêmes règles que le cimetière. Le tirage partage l'étage bonus en trois parts égales ([CRITTER_SHARE], [HORDE_SHARE]).
     */
    const val HORDE_SHARE = 1.0 / 3
    const val HORDE_KINDS = 10
    fun hordeKind(floor: Int, wave: Int): Int = (wave - 1 + floor * 3) % HORDE_KINDS

    /**
     * Chance qu'un monstre ordinaire arrive avec une aura, et le poids de chacune dans l'ordre de [RpgAura] (la
     * dorée est rare). Un monstre à aura a [AURA_HP] fois plus de vie, et rapporte d'autant plus d'or et
     * d'expérience : le temps passé sur lui n'est pas perdu. En plus, selon sa couleur : [AURA_ORE] minerais,
     * [AURA_DUST] poussières, [AURA_FOOD] vivres, ou une pièce tirée comme celle d'un boss [AURA_LUCK] étages plus
     * loin ([auraRarity]).
     */
    const val AURA_CHANCE = 0.05
    private val AURA_WEIGHT = doubleArrayOf(0.0, 3.0, 3.0, 3.0, 1.0)
    const val AURA_HP = 2.5
    const val AURA_ORE = 8
    const val AURA_DUST = 6
    const val AURA_FOOD = 8

    /** L'aura du prochain monstre ordinaire : le plus souvent aucune. Sans compagnon à nourrir, pas d'aura verte. */
    fun rollAura(s: RpgState): Int {
        if (s.random() >= AURA_CHANCE) return 0
        var total = 0.0
        for (i in AURA_WEIGHT.indices) if (i != RpgAura.FOOD.ordinal || s.foodOpen) total += AURA_WEIGHT[i]
        var pick = s.random() * total
        for (i in AURA_WEIGHT.indices) {
            if (i == RpgAura.FOOD.ordinal && !s.foodOpen) continue
            pick -= AURA_WEIGHT[i]
            if (pick < 0.0) return i
        }
        return RpgAura.ORE.ordinal
    }

    /** La rareté de la pièce d'un monstre à aura dorée, à la profondeur [depth]. */
    fun auraRarity(s: RpgState, find: Double): RpgRarity = rollRarity(s, luck(s) + AURA_LUCK, true, find)

    // ── Mimic ─────────────────────────────────────────────────────────────────────────────────

    /**
     * De temps en temps un coffre traverse le bas de la bande : le premier après [MIMIC_FIRST] secondes, puis un
     * toutes les [MIMIC_MIN] à [MIMIC_MAX] secondes ; il met [MIMIC_CROSS] secondes à passer. Touché, c'est un
     * mimic : un combat à part, qui ne coûte rien s'il est perdu. Il a [MIMIC_HP] fois la vie du boss de l'étage
     * (c'est le joueur qui le réveille : il est là pour aider de ses touchers) et frappe comme un monstre ordinaire ; battu, il laisse [MIMIC_GOLD] fois l'or de ce boss, du minerai, de
     * la poussière, des vivres et une pièce tirée comme celle d'un boss.
     */
    const val MIMIC_FIRST = 60f
    const val MIMIC_MIN = 240f
    const val MIMIC_MAX = 480f
    const val MIMIC_CROSS = 11f
    /** 1,3 jusqu'au 26/11/2026 ; sa demande : « à 1 fois celle du boss de l'étage ». */
    const val MIMIC_HP = 1.0
    const val MIMIC_GOLD = 6.0
    const val MIMIC_ORE = 10
    const val MIMIC_DUST = 8
    const val MIMIC_FOOD = 8

    // ── Boutique : les coffres ────────────────────────────────────────────────────────────────

    /**
     * Un coffre de la boutique coûte l'or de [CHEST_KILLS] monstres de l'étage le plus haut atteint dans le monde en
     * cours. Il contient [CHEST_LOT] fois sur cent un lot de ressources ([CHEST_ORE] minerais, [CHEST_DUST]
     * poussières, [CHEST_FOOD] vivres ou une pierre runique ; [CHEST_BIG] fois sur cent le lot est triple), sinon une
     * pièce de cet étage pour l'un des emplacements cochés ([RpgState.chestAim]) : il n'y a plus de coffre « au hasard »
     * (25/11/2026), le prix est le même quel que soit le choix.
     *
     * La rareté se tire comme celle d'un boss, à la profondeur de chance ([luck]). Chaque emplacement a sa propre garantie, que le joueur ne voit pas : à
     * chaque pièce de cet emplacement qui n'est pas au moins Épique (Légendaire), les chances de l'être grandissent
     * de [CHEST_RAMP], et la [CHEST_EPIC]e ([CHEST_LEGEND]e) l'est à coup sûr.
     */
    /** 70 jusqu'au 25/11/2026 : les coffres étaient la première source de belles pièces (197 le premier jour). */
    const val CHEST_KILLS = 200.0
    /** Le facteur du prix d'un coffre ([chestPrice]) pour 1, 2… 8 emplacements cochés dans l'antre. */
    val CHEST_AIM_PRICE = doubleArrayOf(3.0, 2.5, 2.0, 1.5, 1.25, 1.0, 0.75, 0.5)
    const val CHEST_LOT = 0.25
    const val CHEST_BIG = 0.2
    const val CHEST_ORE = 15
    const val CHEST_DUST = 10
    const val CHEST_FOOD = 15
    const val CHEST_EPIC = 10
    const val CHEST_LEGEND = 40
    const val CHEST_RAMP = 0.2

    /**
     * Un lot de ressources grandit avec la note de la sauvegarde, comme le prix du coffre : de [FORGE_ORE_SLOW] tous
     * les [DUMMY_FORGE_EVERY] étages de note, le rythme auquel la forge renchérit pour le mannequin. L'or garde ainsi
     * de quoi acheter jusqu'au bout de la partie. [base] : le lot du tout début.
     */
    fun chestLot(s: RpgState, base: Int): Int = Math.round(base * CHEST_LOT_SCALE * FORGE_ORE_SLOW.pow(saveNote(s) / DUMMY_FORGE_EVERY)).toInt()
    const val CHEST_LOT_SCALE = 3.0

    /** La profondeur dont viennent les coffres : l'étage le plus haut atteint dans le monde en cours. */
    fun chestDepth(s: RpgState): Int = s.depth(s.maxFloor)

    /**
     * La note de la sauvegarde, en étages équivalents : l'étage le plus profond atteint (tous mondes ouverts, difficulté
     * comprise), plus [NOTE_LEVELS] par niveau des mondes et [NOTE_FORGE] par niveau de forge des deux héros. Elle
     * grandit avec tout ce que le joueur a bâti, pas seulement avec sa profondeur : le prix d'un coffre la suit.
     */
    fun saveNote(s: RpgState): Double {
        var deepest = 1; var levels = 0L
        for (w in RpgWorld.ALL.indices) {
            if (!s.unlocked(w)) continue
            deepest = max(deepest, s.maxFloors[w] + w * RpgWorld.STEP)
            levels += s.levels[w]
        }
        var forged = 0L
        for (who in 0..1) for (f in s.forgesOf(who)) forged += f
        return deepest + NOTE_LEVELS * levels + NOTE_FORGE * forged
    }
    const val NOTE_LEVELS = 0.1
    const val NOTE_FORGE = 0.5

    /**
     * Le prix d'un coffre. Arrondi à deux chiffres : un prix rond se lit mieux. Il suit le nombre d'emplacements
     * cochés dans l'antre ([CHEST_AIM_PRICE], 25/11/2026, sa demande) : 6 cochés donnent le prix de base.
     */
    fun chestPrice(s: RpgState): Double {
        val aimed = s.chestAim.count { it }.coerceIn(1, CHEST_AIM_PRICE.size)
        val focus = CHEST_AIM_PRICE[aimed - 1]
        val raw = CHEST_KILLS * 4.0 * GOLD_GROWTH.pow(saveNote(s) - 1.0) * RpgFoe.SLIME.hp * focus
        var unit = 1.0
        while (raw / unit >= 100.0) unit *= 10.0
        return Math.round(raw / unit) * unit
    }

    /** La rareté de la pièce d'un coffre pour l'emplacement [slot], garantie comprise ; les compteurs de l'emplacement suivent. */
    fun chestRarity(s: RpgState, slot: Int): RpgRarity {
        val top = RpgRarity.ALL.size - 1
        val epic = RpgRarity.EPIC.ordinal; val legend = RpgRarity.LEGENDARY.ordinal
        val floor = if (s.chestLegend[slot] >= CHEST_LEGEND - 1) legend else if (s.chestEpic[slot] >= CHEST_EPIC - 1) epic else 0
        val depth = luck(s)
        var total = 0.0
        fun weight(i: Int): Double = if (i < floor) 0.0 else lootShare(depth, true, i) *
            (if (i >= legend) 1.0 + CHEST_RAMP * s.chestLegend[slot] else if (i >= epic) 1.0 + CHEST_RAMP * s.chestEpic[slot] else 1.0)
        for (i in 0..top) total += weight(i)
        var pick = s.random() * total
        var rarity = floor
        for (i in 0..top) { pick -= weight(i); if (pick < 0.0) { rarity = i; break } }
        s.chestEpic[slot] = if (rarity >= epic) 0 else min(s.chestEpic[slot] + 1, CHEST_EPIC)
        s.chestLegend[slot] = if (rarity >= legend) 0 else min(s.chestLegend[slot] + 1, CHEST_LEGEND)
        return RpgRarity.ALL[rarity]
    }

    // ── Pierres runiques ──────────────────────────────────────────────────────────────────────

    /**
     * Une pierre runique fait monter le niveau d'une pièce de [RUNE_LEVELS] (de la plus modeste à la plus belle),
     * comme si elle était tombée plus haut, sans jamais dépasser le plus haut étage atteint ([runeCap]). Ses bonus ne
     * changent pas : c'est ce qui permet de garder longtemps une belle pièce.
     *
     * Un boss en laisse une [RUNE_BOSS] fois sur cent, le mimic [RUNE_MIMIC] fois sur cent, le chef des zombies
     * toujours ; un coffre de la boutique sans viser peut en contenir une (un lot sur quatre). Leur rang se tire dans
     * [RUNE_WEIGHT], ou dans [RUNE_RICH] pour le chef des zombies, le mimic et un gros lot de coffre.
     */
    val RUNE_LEVELS = intArrayOf(5, 10, 25, 50)
    const val RUNE_BOSS = 0.06
    const val RUNE_MIMIC = 0.15
    private val RUNE_WEIGHT = doubleArrayOf(60.0, 28.0, 10.0, 2.0)
    private val RUNE_RICH = doubleArrayOf(30.0, 38.0, 24.0, 8.0)

    /**
     * Les parchemins ([RpgEngine.useScroll]) montent le tirage d'un affixe dans sa fourchette. Très rares (26/11, sa
     * demande) : seulement le mimic, [SCROLL_MIMIC] fois sur cent (un toutes les cinquante minutes de jeu environ), et
     * les coffres de l'antre, [SCROLL_CHEST] fois sur cent.
     */
    const val SCROLL_MIMIC = 0.12
    const val SCROLL_CHEST = 0.025

    /**
     * Les décors ([RpgSkins]) se gagnent un par un en secouant une boule à paysage dans l'antre ; la boule, très rare,
     * peut tomber de n'importe quel monstre : [GLOBE_CHANCE] pour un monstre ordinaire, [GLOBE_BOSS] pour un boss (avec
     * l'absence, environ 12 000 monstres par jour, dont un dixième de boss : à peu près trois boules par jour, un bon
     * mois pour tout gagner). Elle ne tombe plus quand les boules gardées suffisent pour tous les décors qui restent.
     * Dans le roulement, la bande garde un décor au moins [SKIN_TURN] secondes (20 minutes), puis passe au suivant
     * au monstre battu d'après.
     */
    const val GLOBE_CHANCE = COMMON_HP / 8000.0
    const val GLOBE_BOSS = 1.0 / 800.0
    const val SKIN_TURN = 20.0 * 60.0
    /** Dans [RpgState.skinNow] et le roulement : le décor du monde où se bat le héros. */
    const val SKIN_WORLD = "-"

    /** Combien de décors restent à gagner. */
    /** Les décors du monde [world] pas encore gagnés : ce que ses boules à paysage peuvent encore donner. */
    fun skinsLeft(s: RpgState, world: Int): Int = RpgSkins.KEYS.indices.count { RpgSkins.HOME[it] == world && RpgSkins.KEYS[it] !in s.skins }

    /** La clé du décor que montre la bande, ou null pour celui du monde. Rien n'est fabriqué : appelé à chaque image. */
    @Suppress("UNUSED_PARAMETER")
    fun skinShown(s: RpgState, world: Int): String? = s.skinNow.takeIf { it != SKIN_WORLD && it in s.skins }

    /** La rareté dont une pierre prend la couleur (cadre, éclat) : Peu commune pour la première, Légendaire pour la dernière. */
    fun runeRarity(rune: Int): Int = rune + 1

    /** Le rang d'une pierre qui tombe. */
    fun rollRune(s: RpgState, rich: Boolean): Int {
        val weights = if (rich) RUNE_RICH else RUNE_WEIGHT
        var pick = s.random() * weights.sum()
        for (i in weights.indices) { pick -= weights[i]; if (pick < 0.0) return i }
        return 0
    }

    /** Le plus haut étage atteint, tous mondes confondus (en profondeur) : aucune pièce n'est gravée plus haut. */
    fun runeCap(s: RpgState): Int {
        var top = 1
        for (w in RpgWorld.ALL.indices) if (s.unlocked(w)) top = max(top, s.maxFloors[w] + w * RpgWorld.STEP)
        return top
    }

    /** Le niveau où une pierre de rang [rune] porterait [item] : jamais plus bas qu'avant, jamais plus haut que [runeCap]. */
    fun engraved(s: RpgState, item: RpgItem, rune: Int): Int = max(item.level, min(runeCap(s), item.level + RUNE_LEVELS[rune]))

    // ── Boss ──────────────────────────────────────────────────────────────────────────────────

    /**
     * Chaque monde a deux boss. Jusqu'à l'étage [RpgWorld.GATE], ils se relaient tous les [BOSS_SPAN] étages : le
     * premier garde les étages 1 à 10, le second 11 à 20, le premier 21 à 30… Au-delà, chacun son tour, à chaque
     * combat de boss, même perdu puis retenté au même étage : [turn] compte ces combats (RpgState.bossTurns).
     */
    const val BOSS_SPAN = 10

    /** Vrai si le boss de l'étage [floor] est le second de son monde ([turn] : voir [BOSS_SPAN]). */
    fun secondBoss(floor: Int, turn: Int): Boolean =
        if (floor <= RpgWorld.GATE) (floor - 1) / BOSS_SPAN % 2 == 1 else turn % 2 == 1

    // ── Collections d'objets, sac ─────────────────────────────────────────────────────────────

    /**
     * Chaque collection terminée (tous les dessins d'un emplacement dans un monde, trouvés dans une même rareté)
     * donne [COLLECT_STEP] pour cent à toutes les stats de la pièce portée à cet emplacement, bonus secondaires
     * compris, pour les deux héros. Réglé au banc : les collections communes d'un monde se finissent en quelques
     * heures, les rares en quelques jours, les autres en semaines ; un emplacement en a trente-six.
     */
    const val COLLECT_STEP = 2.0

    /** Ce que ses collections terminées donnent à la pièce portée à un emplacement, en points de pourcentage. */
    fun collectBonus(s: RpgState, slot: Int): Double = COLLECT_STEP * s.complete[slot]

    /**
     * Le sac : [BAG_BASE] places au début, [BAG_STEP] de plus par monde ouvert ([BAG_BASE] + 5 × [BAG_STEP] au bout).
     * Plein, il démonte tout seul la pièce la moins utile à chaque nouvelle pièce.
     */
    const val BAG_BASE = 50
    const val BAG_STEP = 40

    // ── Bestiaire ─────────────────────────────────────────────────────────────────────────────

    /**
     * Le bestiaire range d'abord six monstres par monde : ses quatre premiers ordinaires, son premier boss et son
     * second ([secondBoss]) ; puis les zombies, leur chef, le mimic ; enfin ([EXTRA]) les deux autres ordinaires de
     * chaque monde ([RpgFoe.BRAWLER], [RpgFoe.SKIRMISHER]), venus après : les rangs déjà comptés ne bougent pas.
     */
    const val WORLD_BEASTS = 6
    /** Le rang du mimic dans le bestiaire : après les monstres des mondes, les zombies et leur chef. */
    val MIMIC = RpgWorld.ALL.size * WORLD_BEASTS + ZOMBIE_KINDS + 1
    /** Le rang du cinquième ordinaire du premier monde ; chaque monde en a deux à la suite. */
    val EXTRA = MIMIC + 1
    /** Le rang du premier critter (après tous les autres : rien ne bouge) ; leur chef, le roi tortue, juste après le dernier. */
    val CRITTER = EXTRA + RpgWorld.ALL.size * 2
    val CRITTER_CHIEF = CRITTER + CRITTER_KINDS
    /** Le rang du premier monstre de la horde, à la suite ; leur chef, le warg, juste après le dernier. */
    val HORDE = CRITTER_CHIEF + 1
    val HORDE_CHIEF = HORDE + HORDE_KINDS
    /** Tous les monstres du bestiaire. */
    val BEASTS = HORDE_CHIEF + 1
    /**
     * Les paliers d'un monstre : [BEAST_GOAL] fois battu, puis dix fois plus à chaque palier, sans fin ([BEAST_BOSS_GOAL]
     * pour un boss ou le mimic, qu'on croise bien moins). Chaque palier donne [BEAST_STEP] pour cent de dégâts contre lui.
     */
    const val BEAST_GOAL = 100L
    const val BEAST_BOSS_GOAL = 10L
    const val BEAST_STEP = 2.0

    /** Le rang, dans le bestiaire, du monstre de la vague [wave] de l'étage [floor] du monde [world] ([turn] : voir [BOSS_SPAN]). */
    fun beast(world: Int, floor: Int, wave: Int, zombie: Boolean, turn: Int = 0, critter: Boolean = false, horde: Boolean = false): Int {
        val boss = wave >= WAVES
        if (zombie && horde) return if (boss) HORDE_CHIEF else HORDE + hordeKind(floor, wave)
        if (zombie && critter) return if (boss) CRITTER_CHIEF else CRITTER + critterKind(floor, wave)
        if (zombie) return RpgWorld.ALL.size * WORLD_BEASTS + if (boss) ZOMBIE_KINDS else zombieKind(floor, wave)
        if (boss) return world * WORLD_BEASTS + if (secondBoss(floor, turn)) 5 else 4
        val c = foeAt(floor, wave).common
        return if (c < 4) world * WORLD_BEASTS + c else EXTRA + world * 2 + c - 4
    }

    fun beastBoss(beast: Int): Boolean = when {
        beast >= HORDE -> beast == HORDE_CHIEF
        beast >= CRITTER -> beast == CRITTER_CHIEF
        beast >= EXTRA -> false
        beast >= RpgWorld.ALL.size * WORLD_BEASTS -> beast >= MIMIC - 1
        else -> beast % WORLD_BEASTS >= 4
    }

    /** Combien de fois il faut l'avoir battu pour le palier [tier] (0 : le premier). */
    fun beastGoal(beast: Int, tier: Int): Long {
        var goal = if (beastBoss(beast)) BEAST_BOSS_GOAL else BEAST_GOAL
        for (i in 0 until min(tier, 15)) goal *= 10L
        return goal
    }

    /** Les paliers atteints par un monstre battu [kills] fois. */
    fun beastTier(beast: Int, kills: Long): Int {
        var tier = 0
        while (tier < 15 && kills >= beastGoal(beast, tier)) tier++
        return tier
    }

    /** Les dégâts en plus contre le dessin [drawing] de ce monstre, en points de pourcentage. */
    fun beastBonus(s: RpgState, beast: Int, drawing: Int): Double = BEAST_STEP * beastTier(beast, s.killsOf(beast, drawing))

    /** La moyenne de ses dessins, qui sortent autant les uns que les autres (le calcul de l'absence). */
    fun beastBonus(s: RpgState, beast: Int): Double {
        val n = drawings(beast)
        var sum = 0.0
        for (d in 0 until n) sum += beastBonus(s, beast, d)
        return sum / n
    }

    /**
     * Les dessins de chaque place d'un monde, dans l'ordre de RpgArt.GH_FOES (quatre ordinaires, les deux boss, les
     * deux autres ordinaires) : chaque combat en tire un ([drawing]), et le bestiaire compte chacun à part.
     */
    private val DRAWINGS = arrayOf(
        intArrayOf(4, 4, 3, 3, 4, 5, 4, 4),  // la Prairie : tout le pack Mattz
        intArrayOf(2, 2, 2, 2, 2, 2, 2, 2),  // la Forêt sombre : les monstres de l'ancienne Prairie en alternance
        intArrayOf(1, 1, 1, 1, 1, 1, 4, 1),  // la Crypte : les quatre zombies
        intArrayOf(1, 1, 1, 1, 1, 1, 1, 1),
        intArrayOf(1, 1, 1, 1, 1, 1, 1, 2),  // la Forteresse : la succube pâle debout ou en vol
        intArrayOf(1, 1, 1, 1, 1, 1, 1, 2))  // les Enfers : la succube ailée debout ou en vol

    /** La place d'écriture des dessins d'un monstre dans [RpgState.slainAlt] : de quoi en ajouter sans rien décaler. */
    const val ALT_STRIDE = 7

    /** La place du monstre [beast] dans son monde (0 à 7, l'ordre de [DRAWINGS]), ou -1 hors des mondes. */
    fun beastPlace(beast: Int): Int = when {
        beast < RpgWorld.ALL.size * WORLD_BEASTS -> beast % WORLD_BEASTS
        beast in EXTRA until CRITTER -> 6 + (beast - EXTRA) % 2
        else -> -1
    }

    /** Le monde du monstre [beast], ou -1 hors des mondes (zombies, critters, horde, mimic). */
    fun beastWorld(beast: Int): Int = when {
        beast < RpgWorld.ALL.size * WORLD_BEASTS -> beast / WORLD_BEASTS
        beast in EXTRA until CRITTER -> (beast - EXTRA) / 2
        else -> -1
    }

    /** Combien de dessins le monstre [beast] a : un seul hors des mondes. */
    fun drawings(beast: Int): Int = beastWorld(beast).let { if (it < 0) 1 else DRAWINGS[it][beastPlace(beast)] }

    /** Le dessin du monstre [beast] pour le tirage [pick] d'un combat (RpgArt.GhCast.castAt fait le même). */
    fun drawing(beast: Int, pick: Int): Int = Math.floorMod(pick, drawings(beast))

    /**
     * Les monstres sont taillés d'après le butin (22/11) : à chaque étage, leur vie suit les dégâts et leur attaque
     * suit l'endurance d'un mannequin ([dummyDps], [dummyGuard]), un héros habillé de pièces de cet étage. Ils sont
     * toujours un peu plus durs que ce qu'ils lâchent ([foeOver]) : une fois de plus tous les [FOE_GAP] étages, et
     * [FOE_OVER] de plus par étage. Cet écart, ce sont la rareté, les bons bonus, la forge, les collections, les
     * niveaux, les compagnons et les familiers qui le comblent, de plus en plus lentement, et les touchers du joueur
     * sur un boss. Rien de tout cela ne grandit aussi vite que l'écart : le jeu cale tout seul, sans mur, et les
     * chiffres restent petits.
     *
     * Réglé au banc (30 profils sur 180 jours, plus un joueur « au maximum » sur un an : toutes les collections
     * finies dès le départ, le bon élément partout, douze heures par jour à dix touchers par seconde). Sans la part
     * [FOE_OVER] ce joueur-là repart en flèche après la profondeur 1000 ; avec un mannequin moins bien habillé
     * (pièces Rares, sans forge ni collections) aussi. Attention à tout pouvoir qui se mesure à l'attaque du monstre
     * (les Épines d'avant) : elle suit l'endurance du héros et grandit plus vite que la vie du monstre.
     */
    /** 150 jusqu'au 25/11/2026 ; 65 avec le nouveau butin (banc : Forêt au jour 5 pour un joueur de 6 h par jour). */
    const val FOE_GAP = 65.0
    const val FOE_OVER = 1.0015
    fun foeOver(depth: Int): Double = (1.0 + (depth - 1) / FOE_GAP) * FOE_OVER.pow(depth - 1)
    /** En plus, leur vie seule prend 1 % tous les dix étages : ce que les collections d'objets donnent aux héros. */
    const val FOE_TOUGH = 0.001
    /** La stat de base d'une pièce, par étage ; ses affixes suivent [AFFIX_GROWTH]. Réglés ensemble au banc (22/11). */
    const val ITEM_GROWTH = 1.0066
    /** L'or suit le prix de la forge. */
    const val GOLD_GROWTH = 1.01
    /**
     * L'expérience d'un monde ne dépend que de l'étage qu'on y a atteint, et elle grimpe vite : monter d'étage est
     * ce qui paie. C'est là que le joueur présent gagne du temps, en aidant le héros à passer les boss. Elle ne
     * s'affiche jamais en chiffres, seulement en barre.
     */
    const val XP_GROWTH = 1.03
    /** Un monde plus lointain paie comme [XP_SHIFT] étages de plus : ses premiers niveaux tombent vite, il rattrape les autres. */
    const val XP_SHIFT = 40
    /**
     * Coût d'un niveau de monde : il grimpe vite jusqu'au niveau [XP_KNEE] (les premiers niveaux d'un monde
     * filent, puis le mur arrive), ensuite au rythme [XP_CURVE].
     */
    const val XP_BASE = 30.0
    const val XP_EARLY = 1.3
    const val XP_KNEE = 20
    const val XP_CURVE = 1.03

    /**
     * Ce que pèsent, dans la note d'ensemble du héros ([RpgStats.power]), les stats qui ne sont pas dans la force
     * de combat : l'or et la trouvaille (exposant) et le vol de vie (exposant). Les pouvoirs n'y comptent pas.
     * Depuis qu'ils sont deux, un bonus d'attaque ou de vie ne sert qu'à celui qui porte la pièce (la moitié de
     * l'équipe) alors que l'or et la trouvaille servent à tous : leur poids est divisé par deux pour qu'un bonus
     * moyen de chaque sorte pèse toujours à peu près pareil.
     */
    const val SCORE_ECONOMY = 0.0625
    const val SCORE_LIFESTEAL = 1.5

    const val HERO_HP = 80.0
    const val HERO_ATK = 8.0
    /** Ce que vaut chacun des deux héros, en part d'un héros seul : la vie et l'attaque de chacun sont multipliées par cela. */
    const val DUO_SHARE = 0.6
    /** La vie de base des monstres (boss, aura et mimic compris) : 28, puis × 1,5 le 23/11/2026 (sa demande). */
    const val FOE_HP = 42.0
    const val FOE_ATK = 5.0
    const val DEF_SCALE = 25.0

    /** Marche entre deux monstres, en secondes ; le héros y reprend [WALK_HEAL] de sa vie. */
    const val WALK_TIME = 1.1f
    const val WALK_HEAL = 0.25
    /**
     * Un toucher sur la bande : un coup en plus, qui vaut cette part des dégâts par seconde de toute l'équipe.
     * Un toucher ne frappe pas plus fort, mais tous ceux d'une main rapide comptent : [TAP_DELAY] ne retient
     * qu'une quinzaine de touchers par seconde, ce qu'aucun doigt ne dépasse. À deux doigts (dix touchers par
     * seconde), l'équipe frappe deux à trois fois plus fort.
     */
    const val TAP_SHARE = 0.16
    const val TAP_DELAY = 0.06f
    /**
     * Un combat ne dure jamais plus longtemps : passé ce délai, le héros est à bout et tombe. Encaisser ne suffit
     * donc pas, il faut aussi frapper assez fort ; et c'est sur un boss, contre la montre, qu'un coup de main
     * du joueur fait la différence.
     */
    const val FIGHT_LIMIT = 30f
    /** Vagues ordinaires enchaînées après une défaite avant de retenter le boss. */
    const val FARM_BEFORE_RETRY = WAVES - 1
    /** Étages redescendus d'un coup par le bouton des options ([RpgEngine.descend]). */
    const val DESCEND = 10

    /**
     * Chance qu'un monstre ordinaire laisse une pièce (25/11/2026 : 0,14 avant, on s'équipait sans regarder) ; un boss
     * en laisse une [BOSS_DROP] fois sur deux. Le mimic et les chefs des étages bonus en laissent toujours une.
     */
    const val DROP_CHANCE = 0.03 * COMMON_HP
    const val BOSS_DROP = 0.5
    /** Chance qu'un monstre ordinaire laisse un minerai, des vivres ; un boss en donne toujours [BOSS_ORE], [BOSS_FOOD]. */
    const val ORE_CHANCE = 0.35 * COMMON_HP
    const val FOOD_CHANCE = 0.35 * COMMON_HP
    const val BOSS_ORE = 5
    const val BOSS_FOOD = 5
    /**
     * La forge appartient à l'emplacement : elle reste quand le héros change de pièce, et vaut pour toute la partie.
     * [FORGE_STEP] de la stat de base par niveau, sans plafond : on forge toute la partie, de plus en plus
     * doucement. Le prix du premier niveau ([FORGE_GOLD], [FORGE_ORE]) est multiplié à chaque niveau
     * ([FORGE_GOLD_GROWTH], [FORGE_ORE_GROWTH]) jusqu'au niveau [FORGE_KNEE] : ceux-là se prennent en quelques
     * jours. Ensuite il ne grimpe plus que de [FORGE_GOLD_SLOW], [FORGE_ORE_SLOW] par niveau : un niveau de temps
     * en temps, sans jamais s'arrêter.
     */
    const val FORGE_STEP = 0.02
    const val FORGE_GOLD = 9.0
    const val FORGE_GOLD_GROWTH = 2.0
    const val FORGE_GOLD_SLOW = 1.5
    const val FORGE_ORE = 6.0
    const val FORGE_ORE_GROWTH = 1.75
    const val FORGE_ORE_SLOW = 1.10
    const val FORGE_KNEE = 12
    /** Jusqu'à ce niveau la forge réussit toujours. */
    const val FORGE_SAFE = 5
    const val PITY_STEP = 10

    /**
     * Force gagnée par un compagnon à chaque niveau (le prêtre, qui soigne, en gagne la moitié : sinon le héros ne
     * tomberait plus). L'entraînement ne coûte que des vivres, [TRAIN_FOOD] fois le carré du niveau (500, 2 000, 4 500, 8 000…), et les vivres
     * laissés grandissent avec la profondeur ([FOOD_GROWTH]) : les niveaux ralentissent sans jamais s'arrêter
     * (sa demande du 23/11 : « une progression lente et qui consomme les gigots tout le long de la partie »).
     */
    const val ALLY_STEP = 0.10
    const val TRAIN_FOOD = 500L
    /** Les vivres laissés par les monstres grandissent avec la profondeur, comme l'or : l'entraînement ne bloque jamais. */
    const val FOOD_GROWTH = 1.008
    /** Le voleur recruté : bonus d'or en points de pourcentage, plus un par niveau. */
    const val THIEF_GOLD = 15.0
    /** L'expérience d'un familier : il grandit en regardant le héros combattre dans son monde. */
    const val PET_KILLS_BASE = 6.0
    const val PET_KILLS_STEP = 0.6
    const val PET_BOSS_KILLS = 3.0
    /** Chance qu'un boss lâche le familier de son monde ; à partir de l'étage [PET_FLOOR] il le donne à coup sûr. */
    const val PET_CHANCE = 0.02
    const val PET_FLOOR = 50
    /** Un compagnon se paie au prix de l'étage [RECRUIT_FLOOR] de son monde. */
    const val RECRUIT_FLOOR = 20

    const val OFFLINE_CAP = 12 * 3600L
    const val OFFLINE_RATE = 0.6
    /** En dessous, pas de résumé au retour. */
    const val OFFLINE_REPORT = 60L

    /** Les rôles des neuf premières vagues ([RpgFoe.COMMON]) ; 4 et 5 ont les chiffres de 0 et 1 (six monstres, même équilibre). */
    private val PATTERN = intArrayOf(0, 4, 1, 0, 3, 2, 5, 3, 2)

    fun itemBase(slot: RpgSlot, level: Int): Double = slot.base * ITEM_GROWTH.pow(level - 1)

    /**
     * Les bonus secondaires d'une pièce grandissent avec son niveau, moins vite que sa stat de base : une pièce tombée
     * plus haut, ou gravée d'une pierre runique, a de meilleurs affixes. La valeur tirée à la chute est celle d'une
     * pièce de l'étage 1 ; elle compte multipliée par [affixScale] (× 1,35 à l'étage 100, × 5 au bout du sixième
     * monde). Une rune +10 fait gagner 3 % aux affixes et 3,5 % à la stat de base, une +50 environ 16 et 19 %.
     */
    const val AFFIX_GROWTH = 1.003
    fun affixScale(level: Int): Double = AFFIX_GROWTH.pow(level - 1)

    /** La stat de base qui sert de référence à un affixe en points : celle de l'arme, de l'armure, du casque. */
    fun flatRef(stat: RpgStat): Double = when (stat) {
        RpgStat.ATTACK -> RpgSlot.WEAPON.base
        RpgStat.HEALTH -> RpgSlot.ARMOR.base
        else -> RpgSlot.HELMET.base
    }

    /** Par quoi se multiplie la valeur tirée d'un affixe [kind] sur une pièce de niveau [level]. */
    fun affixGrowth(kind: RpgAffix, level: Int): Double = when {
        kind == RpgAffix.POWER -> 1.0
        kind.flat -> flatRef(kind.stat!!) * ITEM_GROWTH.pow(level - 1) / 100.0
        else -> affixScale(level)
    }

    /** Chance qu'une Légendaire, une Mythique porte l'affixe de pouvoir ([RpgAffix.POWER]). */
    const val POWER_BOOST_LEGEND = 0.10
    const val POWER_BOOST_MYTHIC = 0.25

    fun foeAt(floor: Int, wave: Int): RpgFoe =
        if (wave >= WAVES) RpgFoe.KING else RpgFoe.COMMON[PATTERN[(wave - 1 + (floor - 1) * 2) % PATTERN.size]]

    /**
     * Le mannequin : un héros habillé de ce qu'on peut avoir de mieux à l'étage [depth]. Ses huit pièces viennent de
     * cet étage, dans la rareté qu'un joueur attentif y porte ([dummyRarity]), avec tous leurs bonus, dont
     * [DUMMY_USEFUL] servent au combat. Ses emplacements sont forgés comme ceux d'un joueur soigneux ([DUMMY_FORGE]
     * niveaux pris pendant les [DUMMY_FULL] premiers étages, puis un tous les [DUMMY_FORGE_EVERY]
     * étages) et ses collections se remplissent avec les mondes : toutes finies au dernier boss. Ni niveaux, ni
     * compagnons, ni familiers : c'est l'écart ([foeOver]) qui les couvre. Mêmes formules que [fighter] : si le
     * butin change, les monstres suivent.
     */
    const val DUMMY_FULL = 100
    /**
     * La rareté qu'il porte (rang dans [RpgRarity], à virgule : 2,5 = entre Rare et Épique), aux profondeurs
     * [DUMMY_RARITY_DEPTHS] : celle d'un joueur attentif d'après la fenêtre de rareté (25/11/2026 ; avant, il était
     * en Mythique dès l'étage [DUMMY_FULL]). Fixe au-delà de la dernière.
     */
    private val DUMMY_RARITY_DEPTHS = intArrayOf(1, 100, 300, 550)
    private val DUMMY_RARITY = doubleArrayOf(1.0, 2.6, 3.5, 4.2)
    fun dummyRarity(depth: Int): Double {
        var k = 0
        while (k < DUMMY_RARITY_DEPTHS.size - 2 && depth > DUMMY_RARITY_DEPTHS[k + 1]) k++
        val t = ((depth - DUMMY_RARITY_DEPTHS[k]).toDouble() / (DUMMY_RARITY_DEPTHS[k + 1] - DUMMY_RARITY_DEPTHS[k])).coerceIn(0.0, 1.0)
        return DUMMY_RARITY[k] + (DUMMY_RARITY[k + 1] - DUMMY_RARITY[k]) * t
    }
    /** Une valeur d'une rareté à virgule : entre celles des deux raretés voisines. */
    private fun between(r: Double, of: (RpgRarity) -> Double): Double {
        val low = r.toInt().coerceIn(0, RpgRarity.ALL.size - 1); val high = (low + 1).coerceAtMost(RpgRarity.ALL.size - 1)
        return of(RpgRarity.ALL[low]) + (of(RpgRarity.ALL[high]) - of(RpgRarity.ALL[low])) * (r - low)
    }
    /** La part de ses affixes qu'un joueur attentif garde utiles (le reste : refontes à venir, compromis). */
    const val DUMMY_USEFUL = 0.9
    const val DUMMY_SETS_FULL = 2.0
    const val DUMMY_FORGE = 12.0
    const val DUMMY_FORGE_EVERY = 40.0
    private val DUMMY_END = (RpgWorld.ALL.size - 1) * RpgWorld.STEP + RpgWorld.GATE
    private val DUMMY_SETS = RpgWorld.ALL.size * RpgRarity.ALL.size
    private val DUMMY_ATK = RpgSlot.ALL.filter { it.stat == RpgStat.ATTACK }.sumOf { it.base }
    private val DUMMY_HP = RpgSlot.ALL.filter { it.stat == RpgStat.HEALTH }.sumOf { it.base }
    private val DUMMY_DEF = RpgSlot.ALL.filter { it.stat == RpgStat.DEFENSE }.sumOf { it.base }
    /** Les sortes d'affixes utiles au combat (six en pourcentage, trois en points) : ce sont celles qu'il garde. */
    private val DUMMY_KINDS = 9.0
    private fun mid(kind: RpgAffix): Double = (kind.low + kind.high) / 2.0

    /** Ce que ses collections donnent à ses pièces (1 : rien). */
    private fun dummySets(depth: Int): Double = 1.0 + COLLECT_STEP * DUMMY_SETS / 100.0 * min(1.0, depth / (DUMMY_SETS_FULL * DUMMY_END))
    /** Par combien se multiplie la stat de base de ses pièces : rareté, forge, collections, étage. */
    private fun dummyGear(depth: Int): Double {
        val t = min(1.0, (depth - 1.0) / DUMMY_FULL)
        val rarity = between(dummyRarity(depth)) { it.mult }
        val forge = 1.0 + FORGE_STEP * (DUMMY_FORGE * t + depth / DUMMY_FORGE_EVERY)
        return rarity * forge * dummySets(depth) * ITEM_GROWTH.pow(depth - 1)
    }
    /** Combien il porte d'affixes de chaque sorte utile au combat ([DUMMY_KINDS]) : un joueur attentif garde et refond pour elles. */
    private fun dummyCount(depth: Int): Double {
        val bonuses = between(dummyRarity(depth)) { it.bonuses.toDouble() }
        return (RpgSlot.ALL.size * bonuses + RpgSlot.ALL.sumOf { it.extra }) * DUMMY_USEFUL / DUMMY_KINDS
    }
    /** Ses bonus en pourcentage de chaque sorte, en fraction, par point de pourcentage tiré. */
    private fun dummyAffix(depth: Int): Double = dummyCount(depth) * affixScale(depth) * dummySets(depth) / 100.0
    /** Ce que ses affixes en points de la sorte [kind] lui ajoutent. */
    private fun dummyFlat(depth: Int, kind: RpgAffix): Double =
        dummyCount(depth) * mid(kind) * affixGrowth(kind, depth) * dummySets(depth)

    /** Les dégâts par seconde du mannequin de l'étage [depth]. */
    fun dummyDps(depth: Int): Double {
        val gear = dummyGear(depth); val a = dummyAffix(depth)
        val crit = 0.05 + soft(a * mid(RpgAffix.CRIT), CRIT_SOFT)
        return (HERO_ATK + DUMMY_ATK * gear + dummyFlat(depth, RpgAffix.ATTACK_POINTS)) * (1.0 + a * mid(RpgAffix.ATTACK)) * (1.0 + a * mid(RpgAffix.SPEED)) *
            (1.0 + crit * (CRIT_BASE - 1.0 + a * mid(RpgAffix.CRIT_DAMAGE)))
    }

    /** Son endurance : sa vie, comptée avec ce que sa défense lui épargne. */
    fun dummyGuard(depth: Int): Double {
        val gear = dummyGear(depth); val a = dummyAffix(depth)
        return (HERO_HP + DUMMY_HP * gear + dummyFlat(depth, RpgAffix.HEALTH_POINTS)) * (1.0 + a * mid(RpgAffix.HEALTH)) *
            (1.0 + (DUMMY_DEF * gear + dummyFlat(depth, RpgAffix.DEFENSE_POINTS)) * (1.0 + a * mid(RpgAffix.DEFENSE)) / DEF_SCALE)
    }

    private val DUMMY_DPS_1 = dummyDps(1)
    private val DUMMY_GUARD_1 = dummyGuard(1)

    fun foeHp(floor: Int, wave: Int, foe: RpgFoe): Double =
        FOE_HP * dummyDps(floor) / DUMMY_DPS_1 * foeOver(floor) * (1.0 + FOE_TOUGH * (floor - 1)) * foe.hp * (1.0 + WAVE_RISE * (wave - 1) / (WAVES - 1)) *
            if (foe.boss) earlyBoss(floor) else COMMON_HP

    /**
     * Les boss des [EARLY_BOSS_FLOORS] premiers étages sont plus faciles (25/11/2026) : le premier n'a que
     * [EARLY_BOSS_START] de sa vie, puis elle remonte jusqu'à l'étage [EARLY_BOSS_FLOORS]. Avec une pièce tous les 30
     * monstres, un héros qui ne touche jamais restait une demi-heure devant le premier.
     */
    const val EARLY_BOSS_FLOORS = 10
    const val EARLY_BOSS_START = 0.55
    fun earlyBoss(floor: Int): Double =
        if (floor >= EARLY_BOSS_FLOORS) 1.0 else EARLY_BOSS_START + (1.0 - EARLY_BOSS_START) * (floor - 1) / (EARLY_BOSS_FLOORS - 1)

    fun foeAttack(floor: Int, wave: Int, foe: RpgFoe): Double =
        FOE_ATK * dummyGuard(floor) / DUMMY_GUARD_1 * foeOver(floor) * foe.atk * (1.0 + WAVE_RISE * (wave - 1) / (WAVES - 1)) /
            if (foe.boss) 1.0 else COMMON_HP

    /**
     * Dégâts reçus : chaque tranche de [DEF_SCALE] points de défense vaut une vie de plus (25 points : moitié
     * moins de dégâts, 50 : trois fois moins…). Rien à voir avec l'attaque du monstre : un point de défense sert
     * autant au sixième monde qu'au premier.
     */
    fun damageTaken(attack: Double, defense: Double): Double = attack / (1.0 + defense / DEF_SCALE)

    /** L'or dépend de la profondeur : à difficulté égale, tous les mondes paient pareil. */
    fun goldFor(depth: Int, foe: RpgFoe): Double = 4.0 * GOLD_GROWTH.pow(depth - 1) * if (foe.boss) 8.0 else foe.hp * COMMON_HP
    /** L'expérience dépend de l'étage dans le monde, pas de la profondeur : chaque monde se monte depuis le début. */
    fun xpFor(world: Int, floor: Int, foe: RpgFoe): Double = 5.0 * XP_GROWTH.pow(floor - 1 + XP_SHIFT * world) * if (foe.boss) 5.0 else foe.hp * COMMON_HP
    /** Expérience pour passer du niveau [level] d'un monde au suivant. */
    fun xpToNext(level: Int): Double = XP_BASE * XP_EARLY.pow(min(level, XP_KNEE)) * XP_CURVE.pow(max(level - XP_KNEE, 0))
    /** Ce que le niveau [level] d'un monde donne à sa stat : des points ([RpgWorld.flat]) ou des points de pourcentage. */
    fun worldBonus(world: RpgWorld, level: Int): Double = world.step * level

    private val pairA = RpgStats()
    private val pairB = RpgStats()

    /**
     * Calcule les stats des deux héros réunis : celles que montre la fiche et qui notent une pièce. [with] remplace
     * la pièce portée par le héros [who] au même emplacement (pour comparer). La forge étant celle de
     * l'emplacement, les deux pièces sont comparées à forge égale.
     */
    fun stats(s: RpgState, out: RpgStats, with: RpgItem? = null, who: Int = 0): RpgStats {
        fighter(s, pairA, 0, if (who == 0) with else null)
        fighter(s, pairB, 1, if (who == 1) with else null)
        return combine(pairA, pairB, out)
    }

    /**
     * Les deux héros réunis : leurs vies s'ajoutent en une seule barre, leurs coups s'ajoutent, l'or, la trouvaille
     * et les pouvoirs de leurs pièces aussi. Le reste (défense, vitesse, critiques, vol de vie) est leur moyenne :
     * au combat chacun garde les siens.
     */
    fun combine(a: RpgStats, b: RpgStats, out: RpgStats): RpgStats {
        out.hp = a.hp + b.hp
        out.attack = a.attack + b.attack
        out.defense = (a.defense + b.defense) / 2.0
        out.speed = (a.speed + b.speed) / 2.0
        out.crit = (a.crit + b.crit) / 2.0
        out.critDamage = (a.critDamage + b.critDamage) / 2.0
        out.lifesteal = (a.lifesteal + b.lifesteal) / 2.0
        out.find = a.find + b.find
        out.gold = a.gold + b.gold
        out.tap = a.tap + b.tap
        out.ore = a.ore + b.ore
        for (i in out.powers.indices) out.powers[i] = a.powers[i] + b.powers[i]
        out.dpsSum = a.dps() + b.dps()
        return score(out)
    }

    /** La note d'ensemble de [out] : le combat, puis ce qui ne se voit pas dans un combat mais fait avancer la partie. */
    private fun score(out: RpgStats): RpgStats {
        out.combat = sqrt(out.dps() * out.hp * (1.0 + out.defense / DEF_SCALE))
        // Les poids sont réglés pour qu'un bonus moyen de chaque sorte pèse à peu près pareil (environ 1 %).
        // Les pouvoirs des pièces n'y entrent pas : ils ne se comparent pas à des stats (sa demande du 24/11/2026).
        out.fight = out.combat * (1.0 + out.lifesteal).pow(SCORE_LIFESTEAL)
        out.power = out.fight * ((1.0 + out.gold) * (1.0 + out.find) * (1.0 + out.ore) * (1.0 + out.tap)).pow(SCORE_ECONOMY)
        return out
    }

    /**
     * Les stats du héros [who] seul (0 lui, 1 elle), d'après son équipement. Chacun vaut [DUO_SHARE] d'un héros
     * d'avant : à deux, tout équipés, ils font un peu mieux que l'ancien héros et sa bretteuse. Les familiers et
     * les niveaux des mondes servent aux deux ; ce qu'ils donnent en or et en trouvaille n'est compté qu'une fois.
     */
    fun fighter(s: RpgState, out: RpgStats, who: Int, with: RpgItem? = null): RpgStats {
        val gear = s.gear(who)
        val once = who == 0
        var hp = HERO_HP; var atk = HERO_ATK; var def = 0.0
        var pAtk = 0.0; var pHp = 0.0; var pDef = 0.0; var pSpeed = 0.0; var pCrit = 0.0
        var pCritDamage = 0.0; var pSteal = 0.0; var pFind = 0.0; var pGold = 0.0; var pTap = 0.0; var pOre = 0.0
        java.util.Arrays.fill(out.powers, 0.0)
        for (slot in RpgSlot.ALL) {
            val item = (if (with != null && with.slot == slot) with else gear[slot.ordinal]) ?: continue
            // Un pouvoir ne compte qu'une fois par héros, quel que soit le nombre de pièces qui le portent : la plus
            // forte (affixe de pouvoir compris) compte.
            val strength = 1.0 + item.powerBoost()
            if (item.power >= 0) out.powers[item.power] = max(out.powers[item.power], strength)
            if (item.power2 >= 0) out.powers[item.power2] = max(out.powers[item.power2], strength)
            // Les collections terminées de l'emplacement renforcent toute la pièce : sa stat de base et ses bonus.
            val set = 1.0 + collectBonus(s, slot.ordinal) / 100.0
            val base = item.base(s.forgesOf(who)[slot.ordinal]) * set
            when (slot.stat) {
                RpgStat.ATTACK -> atk += base
                RpgStat.HEALTH -> hp += base
                else -> def += base
            }
            for (i in item.bonusStats.indices) {
                val v = item.affix(i) * set
                when (item.kind(i)) {
                    RpgAffix.ATTACK -> pAtk += v; RpgAffix.HEALTH -> pHp += v; RpgAffix.DEFENSE -> pDef += v
                    RpgAffix.SPEED -> pSpeed += v; RpgAffix.CRIT -> pCrit += v; RpgAffix.CRIT_DAMAGE -> pCritDamage += v
                    RpgAffix.LIFESTEAL -> pSteal += v; RpgAffix.FIND -> pFind += v; RpgAffix.GOLD -> pGold += v
                    // Les points s'ajoutent à la stat de base, avant les pourcentages.
                    RpgAffix.ATTACK_POINTS -> atk += v; RpgAffix.HEALTH_POINTS -> hp += v; RpgAffix.DEFENSE_POINTS -> def += v
                    RpgAffix.TAP -> pTap += v; RpgAffix.ORE -> pOre += v
                    RpgAffix.POWER -> {}
                }
            }
        }
        // Tous les familiers trouvés, puis le voleur s'il est recruté.
        for (pet in RpgPet.ALL) {
            if (s.pets[pet.ordinal] <= 0) continue
            val v = petBonus(pet, s.pets[pet.ordinal])
            when (pet.stat) {
                RpgStat.ATTACK -> pAtk += v; RpgStat.HEALTH -> pHp += v; RpgStat.DEFENSE -> pDef += v
                RpgStat.SPEED -> pSpeed += v; RpgStat.CRIT -> pCrit += v; RpgStat.CRIT_DAMAGE -> pCritDamage += v
                RpgStat.LIFESTEAL -> pSteal += v; RpgStat.FIND -> if (once) pFind += v; RpgStat.GOLD -> if (once) pGold += v
            }
        }
        if (once && s.allies[RpgAlly.THIEF.ordinal] > 0) pGold += THIEF_GOLD + s.allies[RpgAlly.THIEF.ordinal]
        // Ce que chaque monde a appris au héros : des points de vie, d'attaque et de défense, ajoutés à ceux de ses
        // pièces (rien ne se multiplie), des points de pourcentage pour le reste.
        for (world in RpgWorld.ALL) {
            val v = worldBonus(world, s.levels[world.ordinal])
            when (world.stat) {
                RpgStat.ATTACK -> atk += v; RpgStat.HEALTH -> hp += v; RpgStat.DEFENSE -> def += v
                RpgStat.SPEED -> pSpeed += v; RpgStat.CRIT -> pCrit += v; RpgStat.CRIT_DAMAGE -> pCritDamage += v
                RpgStat.LIFESTEAL -> pSteal += v; RpgStat.FIND -> if (once) pFind += v; RpgStat.GOLD -> if (once) pGold += v
            }
        }
        out.dpsSum = -1.0
        out.hp = hp * (1.0 + pHp / 100.0) * DUO_SHARE
        out.attack = atk * (1.0 + pAtk / 100.0) * DUO_SHARE
        out.defense = def * (1.0 + pDef / 100.0)
        out.speed = 1.0 + pSpeed / 100.0
        // Pas de mur : la chance de critique et le vol de vie montent toujours, de moins en moins vite
        // (jamais au-delà de 5 % + [CRIT_SOFT], de [STEAL_SOFT]). Ce qui s'affiche est ce qui compte.
        out.crit = 0.05 + soft(pCrit / 100.0, CRIT_SOFT)
        out.critDamage = CRIT_BASE + pCritDamage / 100.0
        out.lifesteal = soft(pSteal / 100.0, STEAL_SOFT)
        out.find = pFind / 100.0
        out.gold = pGold / 100.0
        out.tap = pTap / 100.0
        out.ore = pOre / 100.0
        return score(out)
    }

    const val CRIT_SOFT = 0.9
    /** Ce que fait un coup critique avant tout bonus : 150 % des dégâts (200 % jusqu'au 25/11/2026, « c'est trop » au départ). */
    const val CRIT_BASE = 1.5
    const val STEAL_SOFT = 0.4

    /** Un plafond doux : presque [x] tant qu'il est petit, puis de moins en moins, sans jamais atteindre [limit]. */
    fun soft(x: Double, limit: Double): Double = limit * (1.0 - kotlin.math.exp(-x / limit))

    // ── Butin ─────────────────────────────────────────────────────────────────────────────────

    /**
     * La fenêtre de rareté (25/11/2026, sa demande : « beaucoup de communes à la Prairie, plus d'épiques, légendaires
     * et mythiques très loin, sans rendre impossible une légendaire tôt ni en donner en abondance à la fin ») : les
     * chances de chaque rareté, pour mille pièces, aux profondeurs [LOOT_DEPTHS], lissées entre deux (en
     * proportion) et fixes au-delà de la dernière. Toutes les raretés sont possibles partout. La profondeur qui compte
     * est la plus profonde jamais atteinte ([luck]) : revenir à la Prairie donne de belles raretés, avec la force de
     * pièces de la Prairie.
     */
    private val LOOT_DEPTHS = intArrayOf(1, 100, 300, 550)
    private val LOOT_NORMAL = arrayOf(
        doubleArrayOf(700.0, 250.0, 45.0, 5.0, 0.8, 0.04),
        doubleArrayOf(450.0, 350.0, 160.0, 35.0, 4.0, 0.3),
        doubleArrayOf(200.0, 360.0, 300.0, 125.0, 12.0, 1.2),
        doubleArrayOf(60.0, 260.0, 420.0, 245.0, 14.0, 1.5))
    /** Les boss, le mimic, les chefs des étages bonus et les coffres de l'antre : environ un cran plus haut. */
    private val LOOT_BOSS = arrayOf(
        doubleArrayOf(450.0, 350.0, 160.0, 35.0, 4.0, 0.3),
        doubleArrayOf(250.0, 350.0, 270.0, 110.0, 18.0, 2.0),
        doubleArrayOf(80.0, 260.0, 390.0, 230.0, 35.0, 4.0),
        doubleArrayOf(20.0, 160.0, 420.0, 340.0, 55.0, 6.0))
    /** Un monstre à aura dorée tire comme un boss, de cette profondeur plus loin. */
    const val AURA_LUCK = 150

    /** La profondeur qui règle la fenêtre de rareté : la plus profonde atteinte, tous mondes confondus. */
    fun luck(s: RpgState): Int = runeCap(s)

    /** Le poids de la rareté [rarity] à la profondeur [depth], dans la table [table]. */
    private fun lootWeight(table: Array<DoubleArray>, depth: Int, rarity: Int): Double {
        var k = 0
        while (k < LOOT_DEPTHS.size - 2 && depth > LOOT_DEPTHS[k + 1]) k++
        val t = ((depth - LOOT_DEPTHS[k]).toDouble() / (LOOT_DEPTHS[k + 1] - LOOT_DEPTHS[k])).coerceIn(0.0, 1.0)
        return exp(ln(table[k][rarity]) * (1.0 - t) + ln(table[k + 1][rarity]) * t)
    }

    /** La part de la rareté [rarity] à la profondeur [depth], sans trouvaille (pour le mannequin, les tests, le banc). */
    fun lootShare(depth: Int, boss: Boolean, rarity: Int): Double {
        val table = if (boss) LOOT_BOSS else LOOT_NORMAL
        var total = 0.0
        for (i in RpgRarity.ALL.indices) total += lootWeight(table, depth, i)
        return lootWeight(table, depth, rarity) / total
    }

    /**
     * La trouvaille aide toujours, de moins en moins ([FIND_SOFT]) : au plus deux fois plus de pièces, et deux fois
     * plus de chances pour chaque rareté au-dessus de la Commune. Sans ce frein elle dépassait +100 % en fin de partie.
     */
    const val FIND_SOFT = 1.0
    fun findBoost(find: Double): Double = 1.0 + soft(max(0.0, find), FIND_SOFT)

    fun dropChance(find: Double): Double = DROP_CHANCE * findBoost(find)

    /** La rareté d'une pièce tirée à la profondeur de chance [depth] (voir [luck]). */
    fun rollRarity(s: RpgState, depth: Int, boss: Boolean, find: Double): RpgRarity {
        val table = if (boss) LOOT_BOSS else LOOT_NORMAL
        val boost = findBoost(find)
        val d = depth.coerceAtLeast(1)
        var total = 0.0
        for (i in RpgRarity.ALL.indices) total += lootWeight(table, d, i) * if (i > 0) boost else 1.0
        var pick = s.random() * total
        for (i in RpgRarity.ALL.indices) {
            pick -= lootWeight(table, d, i) * if (i > 0) boost else 1.0
            if (pick < 0.0) return RpgRarity.ALL[i]
        }
        return RpgRarity.COMMON
    }

    fun rollItem(s: RpgState, floor: Int, boss: Boolean, find: Double,
                 slot: RpgSlot = RpgSlot.ALL[s.randomInt(RpgSlot.ALL.size)],
                 rarity: RpgRarity = rollRarity(s, luck(s), boss, find), world: Int = s.world,
                 catalog: RpgCatalog = RpgCatalog.Plain): RpgItem {
        val n = rarity.bonuses + slot.extra
        // L'affixe de pouvoir, rare : une ligne de plus, la dernière.
        val boosted = rarity.ordinal >= RpgRarity.LEGENDARY.ordinal &&
            s.random() < if (rarity == RpgRarity.MYTHIC) POWER_BOOST_MYTHIC else POWER_BOOST_LEGEND
        val size = if (boosted) n + 1 else n
        val stats = IntArray(size); val values = DoubleArray(size)
        for (i in 0 until n) {
            var pick: Int
            do { pick = s.randomInt(RpgAffix.DRAWN) } while ((0 until i).any { stats[it] == pick })
            stats[i] = pick
            values[i] = rollBonus(s, RpgAffix.ALL[pick])
        }
        if (boosted) { stats[n] = RpgAffix.POWER.ordinal; values[n] = rollBonus(s, RpgAffix.POWER) }
        val model = ((floor - 1) / 30 + rarity.ordinal / 2).coerceIn(0, MODELS - 1)
        val item = RpgItem(s.nextId++, slot, rarity, floor, model, stats, values, world = world)
        // Son élément et son pouvoir sont ceux de son dessin.
        item.element = catalog.element(item)
        if (rarity.ordinal >= RpgRarity.LEGENDARY.ordinal) {
            // Le nom du dessin dit parfois lequel (la lame de Thor foudroie) ; sinon le dessin en reçoit un pour de bon.
            val named = catalog.power(item)
            item.power = if (named >= 0 && fits(RpgPower.ALL[named], slot, item.element)) named
                else designPower(slot, world, catalog.skin(item), item.element)
            if (rarity == RpgRarity.MYTHIC) item.power2 = rollPower(s, slot, item.element, item.power)
        }
        return item
    }

    /** Les pouvoirs qu'une pièce de l'emplacement [slot] et d'élément [element] peut porter : ceux de sa famille, et celui de son élément s'il en est. */
    private fun fits(p: RpgPower, slot: RpgSlot, element: Int): Boolean =
        p.family == slot.stat && (p.element == RpgElement.NONE || p.element.ordinal == element)

    /**
     * Le pouvoir d'un dessin (emplacement, monde, numéro du dessin dans ce monde) : toujours le même pour le même
     * dessin, si bien qu'une pièce se chasse pour son pouvoir. Quand la famille de l'emplacement a un pouvoir de
     * l'élément de la pièce, l'arme, le casque et l'armure le portent toujours (une épée de feu brûle), et deux
     * dessins sur cinq pour les autres emplacements.
     */
    fun designPower(slot: RpgSlot, world: Int, skin: Int, element: Int): Int {
        val h = ((((slot.ordinal * 31L + world) * 131L + skin + 7L) * 2654435761L) ushr 9) and 0xFFFFFL
        var own = -1; var plain = 0
        for (p in RpgPower.ALL) if (fits(p, slot, element)) { if (p.element == RpgElement.NONE) plain++ else own = p.ordinal }
        if (own >= 0 && (slot == RpgSlot.WEAPON || slot == RpgSlot.HELMET || slot == RpgSlot.ARMOR || h % 5L < 2L)) return own
        var pick = ((h / 5L) % plain).toInt()
        for (p in RpgPower.ALL) if (p.family == slot.stat && p.element == RpgElement.NONE && pick-- == 0) return p.ordinal
        return RpgPower.DOUBLE.ordinal
    }

    /** Le second pouvoir d'une Mythique : un autre que [except], au hasard parmi ceux que la pièce peut porter. */
    fun rollPower(s: RpgState, slot: RpgSlot, element: Int, except: Int): Int {
        var n = 0
        for (p in RpgPower.ALL) if (p.ordinal != except && fits(p, slot, element)) n++
        var pick = s.randomInt(n)
        for (p in RpgPower.ALL) if (p.ordinal != except && fits(p, slot, element) && pick-- == 0) return p.ordinal
        return -1
    }

    /** La valeur d'un bonus secondaire, arrondie au dixième : ce qui s'affiche est exactement ce qui compte. */
    fun rollBonus(s: RpgState, kind: RpgAffix): Double = bonusAt(kind, s.random())

    /** La valeur de [kind] à la place [share] de sa fourchette (0 au plus bas, 1 au plus haut), arrondie au dixième. */
    fun bonusAt(kind: RpgAffix, share: Double): Double = Math.round((kind.low + (kind.high - kind.low) * share) * 10.0) / 10.0

    /** Où tombe la valeur [value] dans la fourchette de [kind] : 0 au plus bas, 1 au plus haut. */
    fun bonusShare(kind: RpgAffix, value: Double): Double = ((value - kind.low) / (kind.high - kind.low)).coerceIn(0.0, 1.0)

    /**
     * La valeur que donne un parchemin à un affixe [kind] qui vaut [value] : tirée ([roll], de 0 à 1) entre sa place
     * actuelle et le maximum, et toujours d'un dixième de plus au moins. En moyenne, chaque parchemin mange la moitié du
     * chemin qui reste.
     */
    fun scrolled(kind: RpgAffix, value: Double, roll: Double): Double {
        val share = bonusShare(kind, value)
        val drawn = bonusAt(kind, share + (1.0 - share) * roll)
        val step = Math.round((value + 0.1) * 10.0) / 10.0
        return maxOf(drawn, step).coerceAtMost(kind.high)
    }

    // ── Compagnons et familiers ───────────────────────────────────────────────────────────────

    fun allyScale(ally: RpgAlly, level: Int): Double = 1.0 + (if (ally.heals) ALLY_STEP / 2 else ALLY_STEP) * (level - 1)

    /** Prix d'un compagnon : une soixantaine de monstres de l'étage [RECRUIT_FLOOR] de son monde. */
    fun recruitGold(ally: RpgAlly): Double = 60.0 / COMMON_HP * goldFor(ally.world * RpgWorld.STEP + RECRUIT_FLOOR, RpgFoe.SLIME)
    fun recruitFood(ally: RpgAlly): Int = 40
    /** Les vivres pour faire passer un compagnon du niveau [level] au suivant : de plus en plus à chaque niveau. */
    fun trainFood(level: Int): Int = min(TRAIN_FOOD * level * level, Int.MAX_VALUE.toLong()).toInt()

    /** [base] vivres, multipliés par la profondeur du monde en cours ; le reste à virgule se tire au sort. */
    fun foodLot(s: RpgState, base: Double): Int {
        val v = base * FOOD_GROWTH.pow(s.depth() - 1)
        val whole = v.toInt()
        return whole + if (s.random() < v - whole) 1 else 0
    }

    /** Bonus d'un familier, en points de pourcentage. */
    fun petBonus(pet: RpgPet, level: Int): Double = pet.base + pet.step * ln(level.coerceAtLeast(1).toDouble())
    /** Monstres battus dans son monde pour que le familier passe du niveau [level] au suivant (un boss en compte [PET_BOSS_KILLS]). */
    fun petKills(level: Int): Double = PET_KILLS_BASE + PET_KILLS_STEP * level
    /** Un familier ne dépasse jamais le niveau de son monde (comme les compagnons) : pour le faire grandir, on y retourne. */
    fun petCap(s: RpgState, pet: Int): Int = max(1, s.levels[pet])

    // ── Forge ─────────────────────────────────────────────────────────────────────────────────

    /** Or et minerai pour faire passer un emplacement du niveau de forge [forge] au suivant (plus de poussière depuis le 22/11 : elle ne sert qu'à la refonte). */
    fun forgeGold(forge: Int): Double =
        Math.round(FORGE_GOLD * FORGE_GOLD_GROWTH.pow(min(forge, FORGE_KNEE)) * FORGE_GOLD_SLOW.pow(max(forge - FORGE_KNEE, 0))).toDouble()
    fun forgeOre(forge: Int): Int =
        min(1e9, FORGE_ORE * FORGE_ORE_GROWTH.pow(min(forge, FORGE_KNEE)) * FORGE_ORE_SLOW.pow(max(forge - FORGE_KNEE, 0))).let { Math.round(it).toInt() }

    /** Chance de réussite en pourcentage, garantie [pity] comprise. */
    fun forgeChance(forge: Int, pity: Int): Int =
        if (forge < FORGE_SAFE) 100 else min(100, max(15, 90 - 8 * (forge - FORGE_SAFE)) + pity)

    /** Poussière pour refondre un bonus : plus chère à chaque refonte de la même pièce. */
    fun rerollDust(item: RpgItem): Int = (3 + 2 * item.rarity.ordinal) * (1 + item.rerolls)
    /** Ce que rend une pièce démontée : le minerai et la poussière de sa rareté. */
    fun dismantleOre(item: RpgItem): Int = item.rarity.ore
    fun dismantleDust(item: RpgItem): Int = item.rarity.dust
}
