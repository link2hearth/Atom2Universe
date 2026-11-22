package com.Atom2Universe.app.crypto.rpg.engine

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Toutes les formules et tous les réglages de l'idle RPG, en un seul endroit. */
object RpgRules {
    /** Vagues par étage ; la dernière est le boss. */
    const val WAVES = 10
    /**
     * Chance qu'un nouvel étage commence par un étage bonus de zombies, qui ne compte pas : son chef battu, le héros
     * joue l'étage pour de bon, sans que le compteur monte. Même chance pour le tour fait sur l'étage après une défaite :
     * bloqué devant un boss, le héros en trouve encore. Ses monstres lâchent [ZOMBIE_DROP] fois plus souvent une
     * pièce, son chef une de plus ; il a [ZOMBIE_BOSS_HP] fois la vie du boss de l'étage. Ses pièces ne sont jamais
     * Mythiques par le tirage habituel ([chiefRarity]) : à la place, une sur [ZOMBIE_MYTHIC] chefs en laisse une, là où
     * la Mythique est ouverte ([maxRarity]).
     */
    const val ZOMBIE_CHANCE = 0.10
    const val ZOMBIE_DROP = 2.0
    const val ZOMBIE_BOSS_HP = 0.95
    const val ZOMBIE_MYTHIC = 0.01
    const val MODELS = 5
    /** Les zombies ordinaires sont de [ZOMBIE_KINDS] sortes, qui tournent d'une vague et d'un étage à l'autre ; leur chef est à part. */
    const val ZOMBIE_KINDS = 13
    fun zombieKind(floor: Int, wave: Int): Int = (wave - 1 + floor * 4) % ZOMBIE_KINDS

    /**
     * Chance qu'un monstre ordinaire arrive avec une aura, et le poids de chacune dans l'ordre de [RpgAura] (la
     * dorée est rare). Un monstre à aura a [AURA_HP] fois plus de vie, et rapporte d'autant plus d'or et
     * d'expérience : le temps passé sur lui n'est pas perdu. En plus, selon sa couleur : [AURA_ORE] minerais,
     * [AURA_DUST] poussières, [AURA_FOOD] vivres, ou une pièce tirée comme celle d'un boss, qui est une fois sur
     * cinq ([AURA_LEGEND]) de la plus belle rareté ouverte à cet étage (Légendaire au plus).
     */
    const val AURA_CHANCE = 0.05
    private val AURA_WEIGHT = doubleArrayOf(0.0, 3.0, 3.0, 3.0, 1.0)
    const val AURA_HP = 2.5
    const val AURA_ORE = 8
    const val AURA_DUST = 6
    const val AURA_FOOD = 8
    const val AURA_LEGEND = 0.2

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
    fun auraRarity(s: RpgState, depth: Int, find: Double): RpgRarity =
        if (s.random() < AURA_LEGEND) RpgRarity.ALL[min(maxRarity(depth), RpgRarity.LEGENDARY.ordinal)] else rollRarity(s, depth, true, find)

    // ── Mimic ─────────────────────────────────────────────────────────────────────────────────

    /**
     * De temps en temps un coffre traverse le bas de la bande : le premier après [MIMIC_FIRST] secondes, puis un
     * toutes les [MIMIC_MIN] à [MIMIC_MAX] secondes ; il met [MIMIC_CROSS] secondes à passer. Touché, c'est un
     * mimic : un combat à part, qui ne coûte rien s'il est perdu. Il a [MIMIC_HP] fois la vie du boss de l'étage
     * (c'est le joueur qui le réveille : il est là pour aider de ses touchers) et frappe comme un monstre ordinaire ; battu, il laisse [MIMIC_GOLD] fois l'or de ce boss, du minerai, de
     * la poussière, des vivres et une pièce tirée comme celle d'un boss.
     */
    const val MIMIC_FIRST = 60f
    const val MIMIC_MIN = 150f
    const val MIMIC_MAX = 270f
    const val MIMIC_CROSS = 11f
    const val MIMIC_HP = 1.3
    const val MIMIC_GOLD = 6.0
    const val MIMIC_ORE = 10
    const val MIMIC_DUST = 8
    const val MIMIC_FOOD = 8

    // ── Boutique : les coffres ────────────────────────────────────────────────────────────────

    /**
     * Un coffre de la boutique coûte l'or de [CHEST_KILLS] monstres de l'étage le plus haut atteint dans le monde en
     * cours (quelques minutes de combat) ; viser un emplacement le multiplie par [CHEST_TARGET]. Sans viser, il
     * contient [CHEST_LOT] fois sur cent un lot de ressources ([CHEST_ORE] minerais, [CHEST_DUST] poussières ou
     * [CHEST_FOOD] vivres ; [CHEST_BIG] fois sur cent le lot est triple), sinon une pièce de cet étage. Visé, c'est
     * toujours une pièce de l'emplacement choisi.
     *
     * La rareté se tire dans [CHEST_WEIGHT]. Chaque emplacement a sa propre garantie, que le joueur ne voit pas : à
     * chaque pièce de cet emplacement qui n'est pas au moins Épique (Légendaire), les chances de l'être grandissent
     * de [CHEST_RAMP], et la [CHEST_EPIC]e ([CHEST_LEGEND]e) l'est à coup sûr.
     */
    const val CHEST_KILLS = 70.0
    const val CHEST_TARGET = 1.5
    const val CHEST_LOT = 0.25
    const val CHEST_BIG = 0.2
    const val CHEST_ORE = 15
    const val CHEST_DUST = 10
    const val CHEST_FOOD = 15
    const val CHEST_EPIC = 10
    const val CHEST_LEGEND = 40
    const val CHEST_RAMP = 0.2
    private val CHEST_WEIGHT = doubleArrayOf(380.0, 320.0, 200.0, 80.0, 18.0, 2.0)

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

    /** Le prix d'un coffre ; [target] : l'emplacement visé, ou négatif. Arrondi à deux chiffres : un prix rond se lit mieux. */
    fun chestPrice(s: RpgState, target: Int = -1): Double {
        val raw = CHEST_KILLS * 4.0 * GOLD_GROWTH.pow(saveNote(s) - 1.0) * RpgFoe.SLIME.hp * if (target >= 0) CHEST_TARGET else 1.0
        var unit = 1.0
        while (raw / unit >= 100.0) unit *= 10.0
        return Math.round(raw / unit) * unit
    }

    /** La rareté de la pièce d'un coffre pour l'emplacement [slot], garantie comprise ; les compteurs de l'emplacement suivent. */
    fun chestRarity(s: RpgState, slot: Int): RpgRarity {
        val top = maxRarity(chestDepth(s))
        val epic = RpgRarity.EPIC.ordinal; val legend = RpgRarity.LEGENDARY.ordinal
        // Une garantie ne donne jamais plus que ce que l'étage sait donner : elle attend alors son heure.
        val floor = if (top >= legend && s.chestLegend[slot] >= CHEST_LEGEND - 1) legend
            else if (top >= epic && s.chestEpic[slot] >= CHEST_EPIC - 1) epic else 0
        var total = 0.0
        fun weight(i: Int): Double = if (i < floor) 0.0 else CHEST_WEIGHT[i] *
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
     * Les décors à débloquer ([RpgSkins]) : chacun a un monde pour thème et se gagne en farmant le monde suivant (ceux
     * des Enfers, aux Enfers). Un monstre en laisse un [SKIN_CHANCE] fois sur cent, un boss [SKIN_BOSS] fois sur cent,
     * tant qu'il en reste à gagner dans ce monde. Dans un monde réglé sur « à tour de rôle », la bande passe d'un décor
     * au suivant tous les [SKIN_TURN] monstres battus (le décor de base compris).
     */
    const val SKIN_CHANCE = 0.002
    const val SKIN_BOSS = 0.05
    const val SKIN_TURN = 40L
    const val SKIN_ALTERNATE = "*"
    const val SKIN_CLASSIC = "-"

    /** Le monde où se gagne le décor [skin] (rang dans [RpgSkins.KEYS]). */
    fun skinSource(skin: Int): Int = min(RpgSkins.HOME[skin] + 1, RpgWorld.ALL.size - 1)

    /** La clé du décor que montre la bande dans le monde [world], ou null pour le décor de base. Rien n'est fabriqué : appelé à chaque image. */
    fun skinShown(s: RpgState, world: Int): String? {
        val pick = s.skinPick[world]
        if (pick == SKIN_CLASSIC) return null
        if (pick != SKIN_ALTERNATE) return if (pick in s.skins) pick else null
        var pool = 0
        for (i in RpgSkins.KEYS.indices) if (RpgSkins.HOME[i] == world && RpgSkins.KEYS[i] in s.skins) pool++
        if (pool == 0) return null
        var turn = ((s.kills / SKIN_TURN) % (pool + 1)).toInt()
        if (turn == 0) return null
        for (i in RpgSkins.KEYS.indices) if (RpgSkins.HOME[i] == world && RpgSkins.KEYS[i] in s.skins && --turn == 0) return RpgSkins.KEYS[i]
        return null
    }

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

    // ── Éléments ──────────────────────────────────────────────────────────────────────────────

    /**
     * Face à un monstre, chaque pièce d'attaque (arme, gants, anneau) dont l'élément bat le sien donne [ELEM_EDGE]
     * de dégâts en plus à celui qui la porte, et en retire [ELEM_EDGE_LOST] si c'est le monstre qui la bat. Chaque
     * autre pièce retire [ELEM_GUARD] des dégâts reçus, ou en ajoute [ELEM_GUARD_LOST]. Tout habillé du bon
     * élément, un héros frappe 15 % plus fort et encaisse 15 % de moins (cinq à six étages d'avance) ; tout
     * habillé du mauvais, il perd moitié moins. Réglé au banc.
     */
    const val ELEM_EDGE = 0.05
    const val ELEM_EDGE_LOST = 0.025
    const val ELEM_GUARD = 0.03
    const val ELEM_GUARD_LOST = 0.015

    /** L'élément des monstres de chaque monde : la Prairie n'en a pas, les éléments commencent au deuxième monde. */
    private val WORLD_ELEMENT = intArrayOf(0, RpgElement.PLANT.ordinal, RpgElement.SHADOW.ordinal,
        RpgElement.EARTH.ordinal, RpgElement.WATER.ordinal, RpgElement.FIRE.ordinal)
    /** Les mondes dont le second boss est une machine : il est de foudre. */
    private val MECHA = booleanArrayOf(false, true, false, false, true, true)

    fun worldElement(world: Int): Int = WORLD_ELEMENT[world]
    /** Vrai si le boss [second] (le second, sinon le premier) du monde [world] est une machine de foudre. */
    fun mechaBoss(world: Int, second: Boolean): Boolean = MECHA[world] && second

    /**
     * Chaque monde a deux boss. Jusqu'à l'étage [RpgWorld.GATE], ils se relaient tous les [BOSS_SPAN] étages : le
     * premier garde les étages 1 à 10, le second 11 à 20, le premier 21 à 30… Au-delà, chacun son tour, à chaque
     * combat de boss, même perdu puis retenté au même étage : [turn] compte ces combats (RpgState.bossTurns).
     */
    const val BOSS_SPAN = 10

    /** Vrai si le boss de l'étage [floor] est le second de son monde ([turn] : voir [BOSS_SPAN]). */
    fun secondBoss(floor: Int, turn: Int): Boolean =
        if (floor <= RpgWorld.GATE) (floor - 1) / BOSS_SPAN % 2 == 1 else turn % 2 == 1

    /** L'élément du monstre de la vague [wave] de l'étage [floor] du monde [world] ; les zombies sont d'ombre. */
    fun foeElement(world: Int, floor: Int, wave: Int, zombie: Boolean, turn: Int = 0): Int =
        if (world == 0) 0 else if (zombie) RpgElement.SHADOW.ordinal
        else if (wave >= WAVES && mechaBoss(world, secondBoss(floor, turn))) RpgElement.BOLT.ordinal else WORLD_ELEMENT[world]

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
    /** Tous les monstres du bestiaire. */
    val BEASTS = EXTRA + RpgWorld.ALL.size * 2
    /**
     * Les paliers d'un monstre : [BEAST_GOAL] fois battu, puis dix fois plus à chaque palier, sans fin ([BEAST_BOSS_GOAL]
     * pour un boss ou le mimic, qu'on croise bien moins). Chaque palier donne [BEAST_STEP] pour cent de dégâts contre lui.
     */
    const val BEAST_GOAL = 100L
    const val BEAST_BOSS_GOAL = 10L
    const val BEAST_STEP = 2.0

    /** Le rang, dans le bestiaire, du monstre de la vague [wave] de l'étage [floor] du monde [world] ([turn] : voir [BOSS_SPAN]). */
    fun beast(world: Int, floor: Int, wave: Int, zombie: Boolean, turn: Int = 0): Int {
        val boss = wave >= WAVES
        if (zombie) return RpgWorld.ALL.size * WORLD_BEASTS + if (boss) ZOMBIE_KINDS else zombieKind(floor, wave)
        if (boss) return world * WORLD_BEASTS + if (secondBoss(floor, turn)) 5 else 4
        val c = foeAt(floor, wave).common
        return if (c < 4) world * WORLD_BEASTS + c else EXTRA + world * 2 + c - 4
    }

    fun beastBoss(beast: Int): Boolean = when {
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

    /** Les dégâts en plus contre ce monstre, en points de pourcentage. */
    fun beastBonus(s: RpgState, beast: Int): Double = BEAST_STEP * beastTier(beast, s.slain[beast])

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
    const val FOE_GAP = 150.0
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
     * de combat : l'or et la trouvaille (exposant), le vol de vie (exposant), et chaque pouvoir porté selon sa
     * force ([RpgPower.worth]) : le même pouvoir porté deux fois par un héros ne monte pas la note.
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
    const val FOE_HP = 28.0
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
    const val FARM_BEFORE_RETRY = 9

    const val DROP_CHANCE = 0.14
    /** Chance qu'un monstre ordinaire laisse un minerai, des vivres ; un boss en donne toujours [BOSS_ORE], [BOSS_FOOD]. */
    const val ORE_CHANCE = 0.35
    const val FOOD_CHANCE = 0.35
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

    /** Force gagnée par un compagnon à chaque niveau, et de combien son entraînement renchérit. */
    const val ALLY_STEP = 0.02
    const val TRAIN_GROWTH = 1.10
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

    private val RARITY_WEIGHT = doubleArrayOf(600.0, 280.0, 90.0, 25.0, 4.5, 0.0)
    private val BOSS_WEIGHT = doubleArrayOf(300.0, 300.0, 200.0, 80.0, 18.0, 3.0)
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

    fun foeAt(floor: Int, wave: Int): RpgFoe =
        if (wave >= WAVES) RpgFoe.KING else RpgFoe.COMMON[PATTERN[(wave - 1 + (floor - 1) * 2) % PATTERN.size]]

    /**
     * Le mannequin : un héros habillé de ce qu'on peut avoir de mieux à l'étage [depth]. Ses huit pièces viennent de
     * cet étage, dans la plus belle rareté ouverte (elle monte en douceur jusqu'à la Mythique à l'étage
     * [DUMMY_FULL]), avec tous leurs bonus, dont [DUMMY_USEFUL] servent au combat. Ses emplacements sont forgés
     * comme ceux d'un joueur soigneux ([DUMMY_FORGE] niveaux vite pris, puis un tous les [DUMMY_FORGE_EVERY]
     * étages) et ses collections se remplissent avec les mondes : toutes finies au dernier boss. Ni niveaux, ni
     * compagnons, ni familiers : c'est l'écart ([foeOver]) qui les couvre. Mêmes formules que [fighter] : si le
     * butin change, les monstres suivent.
     */
    const val DUMMY_FULL = 100
    const val DUMMY_USEFUL = 0.6
    const val DUMMY_SETS_FULL = 2.0
    const val DUMMY_FORGE = 12.0
    const val DUMMY_FORGE_EVERY = 40.0
    private val DUMMY_END = (RpgWorld.ALL.size - 1) * RpgWorld.STEP + RpgWorld.GATE
    private val DUMMY_SETS = RpgWorld.ALL.size * RpgRarity.ALL.size
    private val DUMMY_ATK = RpgSlot.ALL.filter { it.stat == RpgStat.ATTACK }.sumOf { it.base }
    private val DUMMY_HP = RpgSlot.ALL.filter { it.stat == RpgStat.HEALTH }.sumOf { it.base }
    private val DUMMY_DEF = RpgSlot.ALL.filter { it.stat == RpgStat.DEFENSE }.sumOf { it.base }
    private val DUMMY_STATS = 6.0
    private fun mid(stat: RpgStat): Double = (stat.low + stat.high) / 2.0

    /** Ce que ses collections donnent à ses pièces (1 : rien). */
    private fun dummySets(depth: Int): Double = 1.0 + COLLECT_STEP * DUMMY_SETS / 100.0 * min(1.0, depth / (DUMMY_SETS_FULL * DUMMY_END))
    /** Par combien se multiplie la stat de base de ses pièces : rareté, forge, collections, étage. */
    private fun dummyGear(depth: Int): Double {
        val t = min(1.0, (depth - 1.0) / DUMMY_FULL)
        val rarity = RpgRarity.UNCOMMON.mult + (RpgRarity.MYTHIC.mult - RpgRarity.UNCOMMON.mult) * t
        val forge = 1.0 + FORGE_STEP * (DUMMY_FORGE * t + depth / DUMMY_FORGE_EVERY)
        return rarity * forge * dummySets(depth) * ITEM_GROWTH.pow(depth - 1)
    }
    /** Ses bonus de chaque sorte utile au combat, en fraction, par point de pourcentage tiré. */
    private fun dummyAffix(depth: Int): Double {
        val t = min(1.0, (depth - 1.0) / DUMMY_FULL)
        val bonuses = RpgRarity.UNCOMMON.bonuses + (RpgRarity.MYTHIC.bonuses - RpgRarity.UNCOMMON.bonuses) * t
        val count = (RpgSlot.ALL.size * bonuses + RpgSlot.ALL.sumOf { it.extra }) * DUMMY_USEFUL / DUMMY_STATS
        return count * affixScale(depth) * dummySets(depth) / 100.0
    }

    /** Les dégâts par seconde du mannequin de l'étage [depth]. */
    fun dummyDps(depth: Int): Double {
        val gear = dummyGear(depth); val a = dummyAffix(depth)
        val crit = 0.05 + soft(a * mid(RpgStat.CRIT), CRIT_SOFT)
        return (HERO_ATK + DUMMY_ATK * gear) * (1.0 + a * mid(RpgStat.ATTACK)) * (1.0 + a * mid(RpgStat.SPEED)) *
            (1.0 + crit * (1.0 + a * mid(RpgStat.CRIT_DAMAGE)))
    }

    /** Son endurance : sa vie, comptée avec ce que sa défense lui épargne. */
    fun dummyGuard(depth: Int): Double {
        val gear = dummyGear(depth); val a = dummyAffix(depth)
        return (HERO_HP + DUMMY_HP * gear) * (1.0 + a * mid(RpgStat.HEALTH)) *
            (1.0 + DUMMY_DEF * gear * (1.0 + a * mid(RpgStat.DEFENSE)) / DEF_SCALE)
    }

    private val DUMMY_DPS_1 = dummyDps(1)
    private val DUMMY_GUARD_1 = dummyGuard(1)

    fun foeHp(floor: Int, wave: Int, foe: RpgFoe): Double =
        FOE_HP * dummyDps(floor) / DUMMY_DPS_1 * foeOver(floor) * (1.0 + FOE_TOUGH * (floor - 1)) * foe.hp * (1.0 + 0.02 * (wave - 1))

    fun foeAttack(floor: Int, wave: Int, foe: RpgFoe): Double =
        FOE_ATK * dummyGuard(floor) / DUMMY_GUARD_1 * foeOver(floor) * foe.atk * (1.0 + 0.02 * (wave - 1))

    /**
     * Dégâts reçus : chaque tranche de [DEF_SCALE] points de défense vaut une vie de plus (25 points : moitié
     * moins de dégâts, 50 : trois fois moins…). Rien à voir avec l'attaque du monstre : un point de défense sert
     * autant au sixième monde qu'au premier.
     */
    fun damageTaken(attack: Double, defense: Double): Double = attack / (1.0 + defense / DEF_SCALE)

    /** L'or dépend de la profondeur : à difficulté égale, tous les mondes paient pareil. */
    fun goldFor(depth: Int, foe: RpgFoe): Double = 4.0 * GOLD_GROWTH.pow(depth - 1) * if (foe.boss) 8.0 else foe.hp
    /** L'expérience dépend de l'étage dans le monde, pas de la profondeur : chaque monde se monte depuis le début. */
    fun xpFor(world: Int, floor: Int, foe: RpgFoe): Double = 5.0 * XP_GROWTH.pow(floor - 1 + XP_SHIFT * world) * if (foe.boss) 5.0 else foe.hp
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
    fun stats(s: RpgState, out: RpgStats, with: RpgItem? = null, who: Int = 0, elements: Boolean = true): RpgStats {
        fighter(s, pairA, 0, if (who == 0) with else null, elements)
        fighter(s, pairB, 1, if (who == 1) with else null, elements)
        return combine(pairA, pairB, out)
    }

    /** L'élément des monstres ordinaires de l'étage en cours : celui face auquel la fiche et la note comptent les éléments. */
    fun facing(s: RpgState): Int = foeElement(s.world, s.floor, 1, s.zombie)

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
        for (i in out.powers.indices) out.powers[i] = a.powers[i] + b.powers[i]
        for (i in out.strikes.indices) { out.strikes[i] = a.strikes[i] + b.strikes[i]; out.wards[i] = a.wards[i] + b.wards[i] }
        out.dpsSum = a.dps() + b.dps()
        // Les éléments : chacun frappe avec les siens (la part de chacun dans les dégâts), le monstre vise l'un puis l'autre.
        out.edgeNow = if (out.dpsSum > 0.0) (a.dps() * a.edgeNow + b.dps() * b.edgeNow) / out.dpsSum else 1.0
        out.guardNow = (a.guardNow + b.guardNow) / 2.0
        return score(out)
    }

    /** La note d'ensemble de [out] : le combat, puis ce qui ne se voit pas dans un combat mais fait avancer la partie. */
    private fun score(out: RpgStats): RpgStats {
        out.combat = sqrt(out.dps() * out.edgeNow * out.hp / out.guardNow * (1.0 + out.defense / DEF_SCALE))
        // Les poids sont réglés pour qu'un bonus moyen de chaque sorte pèse à peu près pareil (environ 1 %).
        var powers = 0.0
        for (p in RpgPower.ALL) if (out.powers[p.ordinal] > 0.0) powers += p.worth * out.power(p)
        out.power = out.combat * ((1.0 + out.gold) * (1.0 + out.find)).pow(SCORE_ECONOMY) *
            (1.0 + out.lifesteal).pow(SCORE_LIFESTEAL) * (1.0 + powers)
        return out
    }

    /**
     * Les stats du héros [who] seul (0 lui, 1 elle), d'après son équipement. Chacun vaut [DUO_SHARE] d'un héros
     * d'avant : à deux, tout équipés, ils font un peu mieux que l'ancien héros et sa bretteuse. Les familiers et
     * les niveaux des mondes servent aux deux ; ce qu'ils donnent en or et en trouvaille n'est compté qu'une fois.
     */
    fun fighter(s: RpgState, out: RpgStats, who: Int, with: RpgItem? = null, elements: Boolean = true): RpgStats {
        val gear = s.gear(who)
        val once = who == 0
        var hp = HERO_HP; var atk = HERO_ATK; var def = 0.0
        var pAtk = 0.0; var pHp = 0.0; var pDef = 0.0; var pSpeed = 0.0; var pCrit = 0.0
        var pCritDamage = 0.0; var pSteal = 0.0; var pFind = 0.0; var pGold = 0.0
        java.util.Arrays.fill(out.powers, 0.0)
        java.util.Arrays.fill(out.strikes, 0); java.util.Arrays.fill(out.wards, 0)
        for (slot in RpgSlot.ALL) {
            val item = (if (with != null && with.slot == slot) with else gear[slot.ordinal]) ?: continue
            // Un pouvoir ne compte qu'une fois par héros, quel que soit le nombre de pièces qui le portent.
            if (item.power >= 0) out.powers[item.power] = 1.0
            if (item.power2 >= 0) out.powers[item.power2] = 1.0
            if (item.element != 0) { if (slot.stat == RpgStat.ATTACK) out.strikes[item.element]++ else out.wards[item.element]++ }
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
                when (RpgStat.ALL[item.bonusStats[i]]) {
                    RpgStat.ATTACK -> pAtk += v; RpgStat.HEALTH -> pHp += v; RpgStat.DEFENSE -> pDef += v
                    RpgStat.SPEED -> pSpeed += v; RpgStat.CRIT -> pCrit += v; RpgStat.CRIT_DAMAGE -> pCritDamage += v
                    RpgStat.LIFESTEAL -> pSteal += v; RpgStat.FIND -> pFind += v; RpgStat.GOLD -> pGold += v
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
        // [elements] faux : la valeur d'une pièce partout, sans regarder où l'on se bat (le tri du sac plein).
        val foe = if (elements) facing(s) else 0
        out.edgeNow = out.edge(foe); out.guardNow = out.guard(foe)
        out.hp = hp * (1.0 + pHp / 100.0) * DUO_SHARE
        out.attack = atk * (1.0 + pAtk / 100.0) * DUO_SHARE
        out.defense = def * (1.0 + pDef / 100.0)
        out.speed = 1.0 + pSpeed / 100.0
        // Pas de mur : la chance de critique et le vol de vie montent toujours, de moins en moins vite
        // (jamais au-delà de 5 % + [CRIT_SOFT], de [STEAL_SOFT]). Ce qui s'affiche est ce qui compte.
        out.crit = 0.05 + soft(pCrit / 100.0, CRIT_SOFT)
        out.critDamage = 2.0 + pCritDamage / 100.0
        out.lifesteal = soft(pSteal / 100.0, STEAL_SOFT)
        out.find = pFind / 100.0
        out.gold = pGold / 100.0
        return score(out)
    }

    const val CRIT_SOFT = 0.9
    const val STEAL_SOFT = 0.4

    /** Un plafond doux : presque [x] tant qu'il est petit, puis de moins en moins, sans jamais atteindre [limit]. */
    fun soft(x: Double, limit: Double): Double = limit * (1.0 - kotlin.math.exp(-x / limit))

    // ── Butin ─────────────────────────────────────────────────────────────────────────────────

    /** Les belles raretés s'ouvrent avec les étages : Rare à l'étage 5, Épique au 20, Légendaire au 45 ; la Mythique attend le deuxième monde. */
    fun maxRarity(floor: Int): Int = when { floor < 5 -> 1; floor < 20 -> 2; floor < 45 -> 3; floor <= RpgWorld.GATE -> 4; else -> 5 }

    fun dropChance(find: Double): Double = min(0.6, DROP_CHANCE * (1.0 + find))

    fun rollRarity(s: RpgState, floor: Int, boss: Boolean, find: Double, top: Int = maxRarity(floor)): RpgRarity {
        val weights = if (boss) BOSS_WEIGHT else RARITY_WEIGHT
        var total = 0.0
        for (i in 0..top) total += weights[i] * if (i > 0) 1.0 + find else 1.0
        var pick = s.random() * total
        for (i in 0..top) {
            pick -= weights[i] * if (i > 0) 1.0 + find else 1.0
            if (pick < 0.0) return RpgRarity.ALL[i]
        }
        return RpgRarity.COMMON
    }

    /** La rareté d'une pièce du chef des zombies : celle d'un boss, sans la Mythique, qui a son propre tirage ([ZOMBIE_MYTHIC]). */
    fun chiefRarity(s: RpgState, depth: Int, find: Double): RpgRarity =
        rollRarity(s, depth, true, find, min(maxRarity(depth), RpgRarity.LEGENDARY.ordinal))

    /** Vrai si le chef des zombies battu à la profondeur [depth] laisse une Mythique : une fois sur cent, là où elle est ouverte. */
    fun chiefMythic(s: RpgState, depth: Int): Boolean =
        maxRarity(depth) >= RpgRarity.MYTHIC.ordinal && s.random() < ZOMBIE_MYTHIC

    fun rollItem(s: RpgState, floor: Int, boss: Boolean, find: Double,
                 slot: RpgSlot = RpgSlot.ALL[s.randomInt(RpgSlot.ALL.size)],
                 rarity: RpgRarity = rollRarity(s, floor, boss, find), world: Int = s.world,
                 catalog: RpgCatalog = RpgCatalog.Plain): RpgItem {
        val n = rarity.bonuses + slot.extra
        val stats = IntArray(n); val values = DoubleArray(n)
        for (i in 0 until n) {
            var pick: Int
            do { pick = s.randomInt(RpgStat.ALL.size) } while ((0 until i).any { stats[it] == pick })
            val stat = RpgStat.ALL[pick]
            stats[i] = pick
            // Arrondi au dixième : ce qui s'affiche est exactement ce qui compte.
            values[i] = rollBonus(s, stat)
        }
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
    fun rollBonus(s: RpgState, stat: RpgStat): Double = Math.round((stat.low + (stat.high - stat.low) * s.random()) * 10.0) / 10.0

    // ── Succès ────────────────────────────────────────────────────────────────────────────────

    /**
     * Ce que rapporte le palier [tier] de [feat]. Sa valeur se compte en monstres ordinaires ([featWorth]) : c'est
     * l'or d'autant de monstres de l'étage le plus profond atteint, bonus d'or des héros ([goldBonus]) compris, donc
     * ce que le combat rapporte au moment où on le prend : un palier vaut toujours autant de temps de jeu, qu'on le
     * prenne tôt ou tard. Selon le succès s'y ajoute du minerai, des vivres ou de la poussière, à peu près ce qu'en
     * laisseraient ces monstres ([FEAT_ORE], [FEAT_FOOD], [FEAT_DUST] par monstre), et parfois une pierre runique :
     * à l'ouverture d'un monde, à la première pièce de chaque rareté, puis tous les deux paliers de boss.
     *
     * Repères du banc (banc3.sh, 22/11) : avec l'absence, tout joueur bat environ 12 000 monstres par jour. Les
     * paliers du début valent quelques minutes de combat, ceux du premier jour une heure ou deux, ceux qui
     * demandent des semaines un jour ou plus.
     */
    fun featPrize(s: RpgState, feat: RpgFeat, tier: Int, goldBonus: Double): RpgPrize {
        val prize = RpgPrize()
        val worth = featWorth(feat, tier)
        prize.gold = round2(worth * goldFor(runeCap(s), RpgFoe.SLIME) * (1.0 + goldBonus))
        when (feat) {
            RpgFeat.FLOOR, RpgFeat.KILLS, RpgFeat.FORGE -> prize.ore = round2(worth * FEAT_ORE).toInt()
            RpgFeat.WORLDS, RpgFeat.ALLIES -> prize.food = round2(worth * FEAT_FOOD).toInt()
            RpgFeat.LEVEL, RpgFeat.RARITY, RpgFeat.PETS -> prize.dust = round2(worth * FEAT_DUST).toInt()
            RpgFeat.BOSSES -> {}
        }
        val rune = when (feat) {
            RpgFeat.WORLDS -> WORLD_RUNE.getOrElse(tier) { WORLD_RUNE.last() }
            RpgFeat.RARITY -> min(tier, RUNE_LEVELS.size - 1)
            RpgFeat.BOSSES -> if (tier >= 2) min((tier - 2) / 2, RUNE_LEVELS.size - 1) else -1
            else -> -1
        }
        if (rune >= 0) prize.runes[rune]++
        return prize
    }

    /** Ce que vaut un palier, en monstres ordinaires ; au-delà de la liste, [FEAT_MORE] fois le précédent à chaque palier. */
    fun featWorth(feat: RpgFeat, tier: Int): Double {
        val list = FEAT_WORTH[feat.ordinal]
        return if (tier < list.size) list[tier].toDouble() else list.last() * FEAT_MORE.pow(tier - list.size + 1)
    }

    /** Dans l'ordre de [RpgFeat], un nombre par palier de sa liste ([RpgFeat.goals]). */
    private val FEAT_WORTH = arrayOf(
        intArrayOf(100, 150, 300, 600, 1_500, 2_500, 4_000, 6_000),                            // étage 10 … 300
        intArrayOf(2_000, 3_000, 5_000, 8_000, 12_000),                                         // mondes 2 … 6
        intArrayOf(100, 200, 500, 1_200, 2_500, 3_500, 5_000, 6_500, 8_000, 10_000, 12_000),    // niveau 10 … 2 000
        intArrayOf(50, 200, 1_500, 4_000, 7_000, 15_000),                                       // monstres 100 … 1 million
        intArrayOf(100, 300, 1_500, 2_500, 4_000, 6_000, 10_000),                               // boss 10 … 2 500
        intArrayOf(150, 400, 1_500, 3_000),                                                     // Rare … Mythique
        intArrayOf(50, 100, 800, 2_000, 4_000, 7_000, 12_000),                                  // forge +3 … +20
        intArrayOf(1_500, 3_000, 5_000, 8_000, 12_000),                                         // compagnons 1 … 5
        intArrayOf(300, 1_500, 3_000, 5_000, 8_000, 12_000),                                    // familiers 1 … 6
    )
    const val FEAT_MORE = 1.25
    const val FEAT_ORE = 0.5
    const val FEAT_FOOD = 0.4
    const val FEAT_DUST = 0.3
    /** La pierre runique offerte à l'ouverture des mondes 2 à 6 (rang dans [RUNE_LEVELS]). */
    private val WORLD_RUNE = intArrayOf(0, 1, 1, 2, 3)

    /** Arrondi à deux chiffres : une récompense ronde se lit mieux. */
    private fun round2(v: Double): Double {
        if (v < 100.0) return Math.round(v).toDouble()
        var unit = 1.0
        while (v / unit >= 100.0) unit *= 10.0
        return Math.round(v / unit) * unit
    }

    // ── Compagnons et familiers ───────────────────────────────────────────────────────────────

    fun allyScale(level: Int): Double = 1.0 + ALLY_STEP * (level - 1)

    /** Prix d'un compagnon : une soixantaine de monstres de l'étage [RECRUIT_FLOOR] de son monde. */
    fun recruitGold(ally: RpgAlly): Double = 60.0 * goldFor(ally.world * RpgWorld.STEP + RECRUIT_FLOOR, RpgFoe.SLIME)
    fun recruitFood(ally: RpgAlly): Int = 40
    /** Faire passer un compagnon du niveau [level] au suivant. */
    fun trainGold(ally: RpgAlly, level: Int): Double = recruitGold(ally) * 0.5 * TRAIN_GROWTH.pow(level - 1)
    /** Les vivres : de plus en plus à chaque niveau. */
    fun trainFood(level: Int): Int = 10 + 6 * level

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
