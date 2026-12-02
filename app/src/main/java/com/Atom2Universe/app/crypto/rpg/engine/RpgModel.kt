package com.Atom2Universe.app.crypto.rpg.engine

/**
 * Les huit emplacements d'équipement du héros. [base] : la stat de base d'une pièce Commune de l'étage 1 ; [extra] : ses lignes en plus.
 * Depuis le 27/11/2026 chaque emplacement compte autant pour le héros (avant, la stat de base de l'arme valait
 * quatorze lignes et celle de l'anneau deux : aucune note ne pouvait être juste pour les deux) ; les totaux d'attaque,
 * de vie et de défense sont réglés pour qu'une stat de base vaille à peu près autant de lignes partout ([RpgRules.NOTE_BASE]).
 */
enum class RpgSlot(val stat: RpgStat, val base: Double, val extra: Int = 0) {
    WEAPON(RpgStat.ATTACK, 1.65),
    HELMET(RpgStat.DEFENSE, 2.4),
    ARMOR(RpgStat.HEALTH, 26.0),
    BOOTS(RpgStat.HEALTH, 26.0),
    SHIELD(RpgStat.DEFENSE, 2.4),
    GLOVES(RpgStat.ATTACK, 1.65),
    RING(RpgStat.ATTACK, 1.65, 1),
    AMULET(RpgStat.HEALTH, 26.0, 1);

    companion object {
        val ALL = entries.toTypedArray()
        /** L'ordre des cases à l'écran (28/11/2026, sa demande) ; [ALL] garde celui de la sauvegarde. */
        val SHOWN = arrayOf(WEAPON, SHIELD, HELMET, ARMOR, GLOVES, BOOTS, RING, AMULET)
    }
}

/**
 * [mult] : stat de base ; [bonuses] : nombre de bonus secondaires ; [ore], [dust] : ce que rend la pièce démontée.
 *
 * Depuis le 27/11/2026 (sa demande : « qu'un Légendaire fasse plaisir en début de partie, et qu'en partie avancée ce
 * soit un Mythique aux bons affixes bien tirés ») chaque rareté se sent : une ligne de plus à chaque cran, une stat de
 * base bien plus forte, et des lignes tirées plus haut dans leur fourchette, entre [rollLow] et [rollHigh] (0 au
 * minimum de la fourchette, 1 au maximum) : seule une Mythique peut tirer le maximum, la pastille arc-en-ciel.
 */
enum class RpgRarity(val mult: Double, val bonuses: Int, val ore: Int, val dust: Int, val rollLow: Double, val rollHigh: Double) {
    COMMON(1.0, 0, 1, 1, 0.0, 0.45),
    UNCOMMON(1.2, 1, 2, 2, 0.0, 0.45),
    RARE(1.4, 2, 4, 4, 0.1, 0.6),
    EPIC(1.65, 3, 7, 8, 0.2, 0.75),
    LEGENDARY(1.95, 4, 12, 16, 0.35, 0.9),
    MYTHIC(2.3, 5, 20, 32, 0.5, 1.0);

    companion object { val ALL = entries.toTypedArray() }
}

/** Les stats du héros. */
enum class RpgStat {
    ATTACK,
    HEALTH,
    DEFENSE,
    SPEED,
    CRIT,
    CRIT_DAMAGE,
    LIFESTEAL,
    FIND,
    GOLD;

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les bonus secondaires des pièces (les affixes). [low]…[high] : fourchette de la valeur tirée à la chute.
 *
 * Les neuf premiers, dans l'ordre de [RpgStat], sont des points de pourcentage (un bonus d'attaque, de vie ou de
 * défense multiplie la stat ; les autres s'ajoutent). Ils ne grandissent pas avec le niveau de la pièce.
 *
 * Les affixes en points ([flat], 25/11/2026) s'ajoutent à la stat de base des pièces, avant les pourcentages : leur
 * valeur tirée est une part, en pour cent, de la stat de base d'une pièce de référence du même niveau (l'arme pour
 * l'attaque, l'armure pour la vie, le casque pour la défense : [RpgRules.flatRef]) ; ils grandissent comme elle. Sur un
 * anneau, « Attaque +N » vaut parfois mieux qu'un anneau plus récent sans : c'est ce qui donne des choix.
 *
 * Les touchers du joueur sur la bande (27/11/2026, sa demande : « en 3 affixes différents, du flat, du % et de la
 * vitesse ») : [TAP] en pour cent, [TAP_POINTS] en points (une part, comme l'attaque en points, de l'arme de son
 * niveau), [TAP_RATE] des touchers par seconde de plus (la cadence la plus rapide qui compte, [RpgRules.TAP_RATE] au
 * départ ; il ne grandit pas avec le niveau). [ORE] : minerai laissé par les monstres.
 *
 * [weight] : ce que la ligne compte dans la note d'une pièce ([RpgRules.note]) : une ligne entière pour le combat et
 * les touchers, une demi-ligne pour ce qui ne fait qu'enrichir (trouvaille, or, minerai), rien pour [POWER].
 *
 * [POWER] (25/11/2026) : rare, seulement sur une Légendaire ou une Mythique, en ligne de plus : la force de son
 * pouvoir (des deux sur une Mythique) grandit de cette part. Il ne grandit pas avec le niveau, ne se refond pas, et
 * la refonte ne le donne jamais. Il reste le dernier : les autres se tirent parmi ceux d'avant ([DRAWN]).
 *
 * Le rang est dans les sauvegardes (RpgItem.bonusStats) : les nouveaux viennent toujours à la fin, avant [POWER].
 */
enum class RpgAffix(val low: Double, val high: Double, val stat: RpgStat? = null, val flat: Boolean = false, val weight: Double = 1.0) {
    ATTACK(2.0, 7.0, RpgStat.ATTACK),
    HEALTH(2.0, 7.0, RpgStat.HEALTH),
    DEFENSE(3.0, 12.0, RpgStat.DEFENSE),
    SPEED(1.5, 6.0, RpgStat.SPEED),
    CRIT(1.5, 6.0, RpgStat.CRIT),
    CRIT_DAMAGE(10.0, 40.0, RpgStat.CRIT_DAMAGE),
    LIFESTEAL(0.4, 1.6, RpgStat.LIFESTEAL),
    FIND(4.0, 12.0, RpgStat.FIND, weight = 0.5),
    GOLD(5.0, 18.0, RpgStat.GOLD, weight = 0.5),
    ATTACK_POINTS(10.0, 30.0, RpgStat.ATTACK, flat = true),
    HEALTH_POINTS(11.0, 33.0, RpgStat.HEALTH, flat = true),
    DEFENSE_POINTS(16.0, 48.0, RpgStat.DEFENSE, flat = true),
    TAP(12.0, 36.0),
    TAP_POINTS(12.0, 36.0, flat = true),
    TAP_RATE(0.4, 1.2),
    ORE(5.0, 15.0, weight = 0.5),
    POWER(20.0, 60.0, weight = 0.0);

    companion object {
        val ALL = entries.toTypedArray()
        /** Combien de sortes se tirent à la chute et à la refonte : toutes sauf [POWER]. */
        val DRAWN = ALL.size - 1
    }
}

/**
 * Les pouvoirs des pièces Légendaires et Mythiques. [value] : leur force, en points de pourcentage.
 *
 * Un pouvoir ne compte qu'une fois : en porter deux fois le même ne sert à rien, il faut varier.
 *
 * [family] : les emplacements où il peut sortir, ceux dont la stat de base est celle-là (attaque : arme, gants,
 * anneau ; défense : casque, bouclier ; vie : armure, bottes, amulette). [element] : un sort de feu, de foudre…
 * ne sort que sur une pièce dont le nom l'évoque (la Lame de Thor foudroie). [worth] : ce qu'il pèse dans la note d'une pièce, par unité de force
 * (0,5 : 10 % de force valent 5 % de note).
 *
 * Le pouvoir d'une pièce est celui de son dessin ([RpgRules.designPower]) : la même épée a toujours le même.
 * Une Mythique en a un second, tiré au hasard dans sa famille.
 *
 * Les neuf premiers gardent leur rang : il est dans les sauvegardes.
 */
enum class RpgPower(val value: Double, val family: RpgStat, val worth: Double, val element: RpgElement = RpgElement.NONE) {
    /** Chance de frapper deux fois. */
    DOUBLE(20.0, RpgStat.ATTACK, 0.5),
    /** Bouclier au début de chaque combat, en part de la vie. */
    BARRIER(16.0, RpgStat.DEFENSE, 0.4),
    /** À chaque coup reçu, le monstre prend cette part de l'attaque du héros. */
    THORNS(45.0, RpgStat.DEFENSE, 0.15),
    /** Dégâts en plus sur un monstre sous 30 % de vie. */
    EXECUTE(60.0, RpgStat.ATTACK, 0.15),
    /** Dégâts de toute l'équipe en plus sur les boss (et le mimic). */
    SLAYER(20.0, RpgStat.ATTACK, 0.3),
    /** Pièces en plus lâchées par un boss : 100 % = une pièce sûre, le reste est une chance. */
    GREED(100.0, RpgStat.HEALTH, 0.03),
    /** Une fois par combat, se relève avec cette part de sa vie. */
    PHOENIX(30.0, RpgStat.DEFENSE, 0.4),
    /** Foudre toutes les quatre secondes, en part de l'attaque. */
    STORM(100.0, RpgStat.ATTACK, 0.11),
    /** Marche plus vite entre deux monstres. */
    HASTE(60.0, RpgStat.HEALTH, 0.04),
    /** Dégâts en plus qui montent pendant le combat : pleins au bout de [RpgEngine.FURY_TIME] secondes. */
    FURY(25.0, RpgStat.ATTACK, 0.35),
    /** Les dégâts en trop du coup qui tue passent, pour cette part, au monstre suivant. */
    OVERKILL(100.0, RpgStat.ATTACK, 0.04),
    /** Dégâts en plus tant que la vie est sous la moitié. */
    BERSERK(60.0, RpgStat.ATTACK, 0.2),
    /** Chance d'esquiver un coup. */
    DODGE(16.0, RpgStat.DEFENSE, 0.4),
    /** Vie rendue à chaque monstre battu, en part de la vie. */
    FEAST(16.0, RpgStat.HEALTH, 0.2),
    /** Minerai en plus par monstre battu : 100 % = un minerai sûr, le reste est une chance. */
    PROSPECT(60.0, RpgStat.HEALTH, 0.05),
    /** Clairvoyance : chance de critique en plus (à la place de l'expérience, partie avec les niveaux le 27/11/2026). */
    FORESIGHT(20.0, RpgStat.HEALTH, 0.4),
    /** Cri de guerre : dégâts des touchers du joueur en plus (à la place des compagnons, partis le 27/11/2026). */
    WARCRY(60.0, RpgStat.HEALTH, 0.15),
    /** Feu : le monstre brûle dès le premier coup, cette part de l'attaque chaque seconde. */
    BURN(25.0, RpgStat.ATTACK, 0.45, RpgElement.FIRE),
    /** Foudre : un coup critique ajoute cette part de l'attaque. */
    SHOCK(150.0, RpgStat.ATTACK, 0.05, RpgElement.BOLT),
    /** Terre : dégâts reçus en moins. */
    STONE(16.0, RpgStat.DEFENSE, 0.4, RpgElement.EARTH),
    /** Eau : le monstre frappe moins souvent. */
    FROST(18.0, RpgStat.DEFENSE, 0.4, RpgElement.WATER),
    /** Plante : vie rendue chaque seconde de combat, en part de la vie. */
    REGROWTH(0.9, RpgStat.HEALTH, 4.0, RpgElement.PLANT),
    /** Ombre : chance, à chaque monstre battu, que le suivant (pas un boss) arrive avec la moitié de sa vie. */
    HARVEST(25.0, RpgStat.HEALTH, 0.2, RpgElement.SHADOW);

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les six anciens mondes. Depuis la refonte du 27/11/2026 (sa demande : « on reste sur un seul ») le héros ne se bat
 * plus que dans un monde, le premier (PRAIRIE : « Monde » à l'écran), sur des étages sans fin ; les monstres des autres
 * viennent l'envahir au fil des découvertes ([RpgFinds]). Les mondes rangent aussi des dessins : les six parts du
 * catalogue des pièces (une pièce prend la sienne au hasard, [RpgRules.designWorld]), les thèmes des décors
 * ([RpgSkins.HOME]) et les icônes.
 */
enum class RpgWorld {
    PRAIRIE, FOREST, CAVE, DESERT, ICE, VOLCANO;

    companion object {
        val ALL = entries.toTypedArray()
    }
}

/**
 * Les rôles des monstres d'un monde (chaque monde a les siens, voir les dessins) : équilibré, rapide,
 * costaud, fragile, le boss, puis deux de plus ([BRAWLER], [SKIRMISHER]) pour qu'un monde ait six monstres
 * ordinaires : ils ont les chiffres de [SLIME] et de [WASP] et prennent leur place une fois sur trois dans les vagues
 * (RpgRules.PATTERN), si bien que rien ne change à l'équilibre. Vie, attaque et délai entre deux coups, relatifs à l'étage.
 *
 * Le boss (28/11/2026, sa demande : « lisse la progression ») : 4 de vie et 3 d'attaque (7 et 1,7 avant). Avant, seul le
 * temps manquait contre lui (le combat de 30 s) : la vie et la défense du héros, la moitié de sa forge, ne servaient à
 * rien pour passer un étage, et le héros restait des semaines devant le même boss. Il faut maintenant frapper et tenir.
 */
enum class RpgFoe(val hp: Double, val atk: Double, val interval: Float, val boss: Boolean = false) {
    SLIME(1.0, 1.0, 1.5f),
    WASP(0.6, 1.25, 1.0f),
    BOAR(1.5, 1.2, 1.7f),
    SHROOM(1.25, 0.8, 1.6f),
    KING(4.0, 3.0, 1.8f, boss = true),
    BRAWLER(1.0, 1.0, 1.5f),
    SKIRMISHER(0.6, 1.25, 1.0f);

    /** Son rang parmi les monstres ordinaires ([COMMON]), -1 pour le boss. */
    val common: Int get() = COMMON.indexOf(this)

    companion object { val COMMON = arrayOf(SLIME, WASP, BOAR, SHROOM, BRAWLER, SKIRMISHER) }
}

/**
 * Les auras : de temps en temps un monstre ordinaire arrive enveloppé d'une flamme. Il est plus costaud, et laisse
 * un butin à lui : du minerai (flamme rouge), de la poussière d'étoile (bleue), ou une belle pièce, parfois
 * Légendaire (dorée, bien plus rare que les autres). La verte (les vivres des compagnons) est partie avec eux.
 */
enum class RpgAura {
    NONE, ORE, DUST, LOOT;

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Ce qu'évoque le nom d'une pièce (la Lame de Thor : la foudre). Il ne sert qu'à choisir ses sorts ([RpgPower.element]) :
 * pas d'avantage ni de faiblesse face aux monstres (23/11, sa demande : « pas de système à la Pokémon »).
 */
enum class RpgElement {
    NONE, FIRE, PLANT, WATER, BOLT, SHADOW, EARTH;

    companion object {
        val ALL = entries.toTypedArray()
    }
}

/**
 * Le catalogue des dessins de pièces : chaque monde a les siens pour chaque emplacement. C'est l'écran qui le
 * connaît (il dépend des planches d'images) et qui le donne au moteur ([RpgEngine.catalog]).
 */
interface RpgCatalog {
    /** Combien de dessins différents a l'emplacement [slot] dans le monde [world]. */
    fun size(slot: RpgSlot, world: Int): Int
    /** Lequel porte cette pièce, de 0 à [size] - 1 : tiré de son identifiant, donc fixé à sa chute. */
    fun skin(item: RpgItem): Int
    /** Ce qu'évoque le nom du dessin de cette pièce (rang dans [RpgElement], 0 : rien) : il choisit ses sorts. */
    fun element(item: RpgItem): Int
    /** Le pouvoir que le nom de son dessin impose à cette pièce (rang dans [RpgPower]), ou -1 : le jeu choisit ([RpgRules.designPower]). */
    fun power(item: RpgItem): Int = -1
    /** Le set du dessin de cette pièce (rang dans [RpgSets.ALL]), ou -1. */
    fun set(item: RpgItem): Int = -1
    /** Le set du dessin [skin] de la part [world] pour l'emplacement [slot] (rang dans [RpgSets.ALL]), ou -1. */
    fun designSet(slot: RpgSlot, world: Int, skin: Int): Int = -1

    /** Sans images (tests, banc) : seize dessins par part du catalogue ; hors de la première part, les six éléments à parts égales. */
    object Plain : RpgCatalog {
        override fun size(slot: RpgSlot, world: Int): Int = 16
        override fun skin(item: RpgItem): Int = (((item.id * 2654435761L) ushr 13) and 15L).toInt()
        override fun element(item: RpgItem): Int = if (item.world == 0) 0 else 1 + (((item.id * 2654435761L) ushr 19) % 6L).toInt()
    }
}

/**
 * Une pièce d'équipement. Tout ce qui la décrit est tiré une fois, à sa chute. La forge n'est pas à elle : elle
 * appartient à l'emplacement ([RpgState.forges]) et reste quand le héros change de pièce.
 */
class RpgItem(
    val id: Long,
    val slot: RpgSlot,
    val rarity: RpgRarity,
    /**
     * Étage où elle est tombée (en profondeur) : c'est lui qui fait sa force. Une pierre runique le fait monter
     * ([RpgEngine.engrave]), jamais plus haut que le plus haut étage atteint ([RpgRules.runeCap]).
     */
    var level: Int,
    /** Son dessin (0 à [RpgRules.MODELS] - 1). */
    val model: Int,
    /** Ses affixes (rangs dans [RpgAffix]) et leurs valeurs tirées à la chute. */
    val bonusStats: IntArray,
    val bonusValues: DoubleArray,
    /** Son pouvoir (numéro dans [RpgPower]), ou -1 : seules les Légendaires et les Mythiques en ont un. */
    var power: Int = -1,
    /** Nombre de refontes déjà faites : chacune coûte plus cher que la précédente. */
    var rerolls: Int = 0,
    /** La part du catalogue d'où vient son dessin ([RpgRules.designWorld], au hasard) : avec [RpgCatalog.skin], elle dit lequel. */
    val world: Int = 0,
    /**
     * Favorite : jamais démontée ni fondue, jamais proposée (ni flèche, ni « Équiper le mieux ») ; portée, rien ne
     * vient la remplacer d'office.
     */
    var favorite: Boolean = false,
    /** Le second pouvoir d'une Mythique, ou -1. */
    var power2: Int = -1,
) {
    /**
     * Ce qu'évoque son nom (rang dans [RpgElement], 0 : rien), pour ses sorts. Il vient du nom de son dessin, que seul le catalogue connaît
     * ([RpgCatalog.element]) : il n'est pas sauvé, le moteur le redonne à chaque pièce ([RpgEngine.catalog]).
     */
    var element: Int = 0

    /** Son set (rang dans [RpgSets.ALL], -1 : aucun) : comme [element], il vient de son dessin ([RpgCatalog.set]) et n'est pas sauvé. */
    var set: Int = -1

    /** Sa stat de base, dans un emplacement forgé au niveau [forge] ; [at] : à un autre niveau (ce que donnerait une rune). */
    fun base(forge: Int = 0, at: Int = level): Double = RpgRules.itemBase(slot, at) * rarity.mult * RpgRules.forgeGain(forge)

    /** La sorte de son affixe [i]. */
    fun kind(i: Int): RpgAffix = RpgAffix.ALL[bonusStats[i]]

    /** Ce que son affixe de pouvoir ([RpgAffix.POWER]) ajoute à la force de ses pouvoirs, en fraction (0 : il n'en a pas). */
    fun powerBoost(): Double {
        for (i in bonusStats.indices) if (bonusStats[i] == RpgAffix.POWER.ordinal) return bonusValues[i] / 100.0
        return 0.0
    }

    /**
     * Son affixe [i] : en points de pourcentage la valeur tirée à sa chute ([bonusValues], celle d'une pièce de
     * l'étage 1) grandie selon son niveau ([RpgRules.affixGrowth]) ; en points pour un affixe [RpgAffix.flat]. Arrondi au
     * dixième : ce qui s'affiche est ce qui compte. [at] : à un autre niveau.
     */
    fun affix(i: Int, at: Int = level): Double = Math.round(bonusValues[i] * RpgRules.affixGrowth(kind(i), at) * 10.0) / 10.0
}

/** Les stats du héros, équipement compris. Les pourcentages sont des fractions (0,05 = 5 %). */
class RpgStats {
    var hp = 0.0
    var attack = 0.0
    var defense = 0.0
    /** Coups par seconde. */
    var speed = 1.0
    var crit = 0.0
    /** Multiplicateur d'un coup critique. */
    var critDamage = RpgRules.CRIT_BASE
    var lifesteal = 0.0
    var find = 0.0
    var gold = 0.0
    /** Dégâts des touchers et minerai en plus, en fraction (affixes [RpgAffix.TAP], [RpgAffix.ORE]). */
    var tap = 0.0
    var ore = 0.0
    /** Les touchers : leurs dégâts en points ([RpgAffix.TAP_POINTS]), et combien comptent au plus par seconde ([RpgAffix.TAP_RATE]). */
    var tapPoints = 0.0
    var tapRate = RpgRules.TAP_RATE
    /**
     * La note d'ensemble : c'est elle qui dit si une pièce est « meilleure ». [combat] n'est que la force au
     * combat (dégâts, vie, défense) ; [power] y ajoute l'or, la trouvaille et le vol de vie. Les pouvoirs des pièces n'y comptent pas.
     */
    var power = 0.0
    var combat = 0.0
    /** La force au combat : [combat] et le vol de vie (sans l'or ni la trouvaille). */
    var fight = 0.0
    /**
     * Chaque pouvoir porté, dans l'ordre de [RpgPower] : 0 aucun, 1 porté (il ne compte qu'une fois) ; un peu plus
     * quand la pièce qui le porte a l'affixe de pouvoir ([RpgItem.powerBoost]).
     */
    val powers = DoubleArray(RpgPower.ALL.size)
    /** Les sets complets dont le sort agit (rangs dans [RpgSets.ALL]) : les [spellCount] premiers. */
    val spells = IntArray(RpgSlot.ALL.size)
    var spellCount = 0

    /** Force d'un pouvoir, en fraction : 0,2 pour 20 %. */
    fun power(p: RpgPower): Double = powers[p.ordinal] * p.value / 100.0
    fun has(p: RpgPower): Boolean = powers[p.ordinal] > 0.0

    /** Dégâts par seconde, critiques compris. */
    fun dps(): Double = attack * speed * (1.0 + crit * (critDamage - 1.0))
}

/** Toute la partie : ce fichier est ce qui se sauvegarde. */
class RpgState {
    var gold = 0.0
    /** Poussière et minerai montent avec la partie ([RpgRules.haul]), sans limite, comme l'or (un idle : ça monte haut). */
    var dust = 0.0
    /** Le minerai : il forge les emplacements. */
    var ore = 0.0
    /**
     * Les pierres runiques, de la plus modeste à la plus belle ([RpgRules.RUNE_LEVELS] : +5 à +50 niveaux). Rares :
     * un boss, le mimic, les zombies du cimetière ou un coffre de la boutique en laisse parfois une.
     */
    val runes = IntArray(RpgRules.RUNE_LEVELS.size)
    /** Les parchemins, qui montent le tirage d'un affixe dans sa fourchette ([RpgEngine.useScroll]). */
    var scrolls = 0
    /**
     * Les éclats, un par pièce démontée, rangés par rareté (de la Commune à la Légendaire : une Mythique n'en donne
     * pas) : ils paient la forge de l'antre ([RpgEngine.forge]).
     */
    val shards = IntArray(RpgRarity.ALL.size - 1)
    /** Les décors déjà gagnés (chacun sort d'une boule à paysage, dans l'antre) : leurs clés ([RpgSkins.KEYS]). */
    val skins = LinkedHashSet<String>()
    /** Le décor que montre la bande : [RpgRules.SKIN_WORLD] (celui du départ) ou la clé d'un décor gagné. */
    var skinNow = RpgRules.SKIN_WORLD
    /**
     * Les décors du roulement ([RpgRules.SKIN_WORLD] compris s'il y est) : la bande passe de l'un au suivant tous les
     * [skinMinutes] minutes de jeu au moins, au monstre battu suivant ([skinTime] les compte depuis le dernier changement).
     */
    val skinTurns = linkedSetOf(RpgRules.SKIN_WORLD)
    var skinTime = 0.0
    /** Combien de minutes la bande garde un décor du roulement : une des valeurs de [RpgRules.SKIN_MINUTES] (options). */
    var skinMinutes = 20
    /**
     * Les boules à paysage pas encore secouées : chacune donne, dans l'antre, un décor pas encore gagné, au hasard
     * parmi tous ([RpgSkins]).
     */
    var globes = 0
    /** Niveau de forge de chaque emplacement, et sa garantie : points de pourcentage gagnés par les échecs passés. */
    val forges = IntArray(RpgSlot.ALL.size)
    val pities = IntArray(RpgSlot.ALL.size)
    /**
     * Le seul monde où l'on se bat (depuis le 27/11/2026) : ses étages n'ont pas de fin. [floor] est
     * aussi la profondeur : c'est lui qui fait la force des monstres et des pièces.
     */
    var floor = 1
    var wave = 1
    var maxFloor = 1
    /** Faux après une défaite : le héros tourne sur les vagues ordinaires avant de retenter le boss. */
    var pushing = true
    var farmWaves = 0
    /** L'étage dont le boss a battu le héros (0 : aucun) : tant qu'il y est, le crâne de la bande est rouge. */
    var bossLost = 0
    /**
     * L'étage en cours commence par un étage bonus (le cimetière des zombies, sauf [critter] ou [horde]) : ses monstres
     * puis leur chef, un meilleur butin. On y entre en touchant le portail qui paraît, très rarement, après un monstre
     * ordinaire battu ([RpgRules.BONUS_ANY_FIGHT]) ; il ne compte pas (son chef battu, le même étage se joue pour de bon)
     * et se dissipe à la première défaite.
     */
    var zombie = false
    /**
     * L'étage bonus en cours ([zombie]) est celui des critters (la forêt mystérieuse, leurs douze bêtes puis le roi
     * tortue) plutôt que le cimetière : même tirage, mêmes règles ([RpgRules.CRITTER_SHARE]). Sans effet hors étage bonus.
     */
    var critter = false
    /** L'étage bonus en cours ([zombie]) est le camp de guerre de la horde (gobelins, squelettes, bêtes de guerre, puis le warg) ([RpgRules.HORDE_SHARE]). */
    var horde = false
    /** Vrai si le boss de l'étage [floor] tient la seconde place des boss ([RpgRules.secondBoss]). */
    fun secondBoss(floor: Int = this.floor): Boolean = RpgRules.secondBoss(floor)

    /**
     * Un seul héros, un seul équipement (27/11/2026) : le bouton ♂/♀ ne change que son apparence, [sex] (0 lui,
     * 1 elle). Les réglages d'apparence ci-dessous gardent une case pour chacun.
     */
    val equipped = arrayOfNulls<RpgItem>(RpgSlot.ALL.size)
    var sex = 0
    /**
     * L'habit de lui (0) et d'elle (1) : 0 en pièces de personnage ; 1 le dessin d'avant (le chevalier à cape, la
     * bretteuse) ; 2, lui seulement, le chevalier du pack FreeKnight. On le choisit chez le coiffeur.
     */
    val heroSkin = IntArray(2)
    /** Pour lui (0) et elle (1) : le casque porté se voit sur la tête, sinon ses cheveux. */
    val helmShown = booleanArrayOf(true, true)
    /**
     * Pour elle (style « Nouveaux dessins »), le bas : 0 sa jupe longue, 1 ses bottes portées en cuissardes (comme un
     * pantalon ; sans bottes, la jupe longue), 2 sa jupe courte et bouffante.
     */
    var legs = 0
    /** Pour lui (0) et elle (1), style « Nouveaux dessins » : la cape que donne l'armure portée se voit, ou non. */
    val capeShown = booleanArrayOf(true, true)
    /**
     * Pour lui (0) et elle (1), style « Nouveaux dessins » : la coupe de cheveux (calque `m_hair<n>` / `f_hair<n>`)
     * et sa teinte (rang dans RpgPieceTables.HAIR_RAMPS), choisies sur la fiche du héros. Au départ, celles qu'ils
     * avaient avant le choix : lui roux, elle brune.
     */
    val hair = intArrayOf(0, 2)
    val hairColor = intArrayOf(3, 1)
    val bag = ArrayList<RpgItem>()
    /** Rareté jusqu'à laquelle le butin est démonté tout seul ; -1 : jamais. */
    var autoDismantle = -1
    /**
     * Paliers débloqués du démontage automatique, pour de bon : 1 = jusqu'à Épique (le héros a porté une fois du
     * Légendaire ou mieux à chaque emplacement), 2 = jusqu'à Légendaire (du Mythique partout) ; 0 : ni l'un ni l'autre.
     */
    var dismantleTier = 0
    /** Les chiffres des dégâts et des soins, ceux du butin (or, lots) s'affichent sur la bande (Options de la fiche du héros). */
    var damageText = true
    var lootText = true
    /** La jauge de l'étage (œuf du monde, étage, vagues, crâne du boss) en bas à gauche de la bande, au lieu d'en haut au milieu. */
    var climbLow = false
    /** Un seul bouton sur la bande, le sac : les décors et l'antre s'ouvrent par les onglets de la fenêtre. */
    var oneIcon = false
    /** Les couleurs des coups donnés au toucher, un bit par couleur de RpgTapColors (bit 0 : le blanc de départ). */
    var tapColors = 1L
    /** Les couleurs de toucher trouvées (le blanc dès le départ ; les autres tombent des touchers, [RpgRules.TAP_COLOR_CHANCE]). */
    var tapOwned = 1L
    /** La forme de l'effet des coups au toucher, une seule à la fois (son rang dans RpgTapShapes ; 0 : l'éclat de départ). */
    var tapShape = 0
    /** Les formes trouvées, un bit par forme (l'éclat dès le départ ; les autres tombent des touchers, [RpgRules.TAP_SHAPE_CHANCE]). */
    var tapShapesOwned = 1L
    var kills = 0L
    /**
     * Le bestiaire : combien de fois chaque monstre a été battu ([RpgRules.beast] donne son rang), et combien de
     * fois il portait une aura. Un album seulement : ses paliers ne donnent rien.
     */
    val slain = LongArray(RpgRules.BEASTS)
    val auraSlain = LongArray(RpgRules.BEASTS)
    /**
     * Les mêmes comptes pour les autres dessins d'une place qui en a plusieurs ([RpgRules.drawings]) : [slain] garde
     * le premier, ceux-ci les suivants, [RpgRules.ALT_STRIDE] cases par monstre (le dessin d en case d - 1).
     */
    val slainAlt = LongArray(RpgRules.BEASTS * RpgRules.ALT_STRIDE)
    val auraSlainAlt = LongArray(RpgRules.BEASTS * RpgRules.ALT_STRIDE)

    /**
     * Les découvertes ([RpgFinds]) : les dessins de monstres et de boss découverts, dans l'ordre ([RpgFinds.look]) ;
     * ceux qui n'ont pas encore été battus ([findFresh] : « Nouveau ! » sur la bande) ; ceux battus que le bestiaire
     * n'a pas encore révélés ([findNew]) ; combien de rendez-vous de chaque sorte ont eu lieu ([findDone]) ; les mondes
     * ouverts, dans l'ordre (celui du héros d'abord, puis les envahisseurs).
     */
    val finds = LinkedHashSet<Int>()
    val findNew = ArrayList<Int>()
    val findFresh = ArrayList<Int>()
    val findDone = IntArray(RpgFindKind.ALL.size)
    val worldsOpen = ArrayList<Int>()

    /**
     * Les compagnons ([RpgPals]) : ceux qu'on a (leurs clés), leurs apparences trouvées, celle que chacun porte (choisie à la
     * taverne), celles pas encore montrées à la taverne ([palNew]), le nombre de rendez-vous passés. [eggs] : les œufs
     * tombés pas encore ouverts ; chacun, à la taverne, donne un compagnon pas encore trouvé, au hasard (comme la boule
     * à paysage pour les décors).
     */
    val pals = LinkedHashSet<String>()
    val palSkins = LinkedHashSet<String>()
    val palWear = HashMap<String, String>()
    val palNew = LinkedHashSet<String>()
    var palDone = 0
    var eggs = 0
    /** Les compagnons cachés de la bande (l'œil de la taverne) : ils se battent quand même. */
    val palHidden = LinkedHashSet<String>()
    /**
     * Où le joueur a posé chaque compagnon (Réarranger, à la taverne) : [derrière le héros, au-dessus du chemin], en
     * pixels de la bande. L'ordre est celui du dessin : le dernier déplacé passe devant. Absent : sa place dans la file.
     */
    val palSpots = LinkedHashMap<String, IntArray>()
    /** Les [heroAfter] premiers de [palSpots] se dessinent derrière le héros, les autres devant (le dernier touché passe devant). */
    var heroAfter = 0
    /** De combien le joueur a déplacé le héros sur la bande (Réarranger) ; 0 : à sa place. */
    var heroShift = 0
    /** La lanterne de la villageoise, allumée ou non (un toucher sur elle, dans la bande). */
    var lantern = true
    /** Les compagnons dont le geste d'attaque est caché (un toucher sur eux) : ils restent au repos, leurs coups portent. */
    val palQuiet = LinkedHashSet<String>()

    /** Combien de fois le dessin [drawing] du monstre [beast] a été battu (sous une aura : [aura]). */
    fun killsOf(beast: Int, drawing: Int, aura: Boolean = false): Long =
        if (drawing == 0) (if (aura) auraSlain else slain)[beast]
        else (if (aura) auraSlainAlt else slainAlt)[beast * RpgRules.ALT_STRIDE + drawing - 1]

    /** Compte [n] victoires de plus contre le dessin [drawing] du monstre [beast] (sous une aura : [aura]). */
    fun addKills(beast: Int, drawing: Int, n: Long, aura: Boolean = false) {
        if (drawing == 0) (if (aura) auraSlain else slain)[beast] += n
        else (if (aura) auraSlainAlt else slainAlt)[beast * RpgRules.ALT_STRIDE + drawing - 1] += n
    }
    /**
     * Les collections d'objets, un album seulement (leur bonus est retiré depuis le 27/11/2026). Une collection, ce
     * sont tous les dessins d'un emplacement, trouvés dans une même rareté. [found] : pour chaque part du catalogue
     * ([RpgItem.world]), emplacement et rareté, les dessins déjà trouvés (un bit par dessin).
     */
    val found = Array(RpgWorld.ALL.size) { Array(RpgSlot.ALL.size) { LongArray(RpgRarity.ALL.size) } }
    /** Les places du sac : [RpgRules.BAG_BASE] au début, [RpgRules.BAG_STEP] de plus tous les [RpgRules.BAG_EVERY] étages atteints. */
    /** Les places prises dans le sac : les favorites n'en prennent pas (28/11/2026, sa demande), elles s'ajoutent au-delà de [bagRoom]. */
    val bagUsed: Int get() = bag.count { !it.favorite }
    val bagRoom: Int get() = RpgRules.BAG_BASE + RpgRules.BAG_STEP * ((maxFloor - 1) / RpgRules.BAG_EVERY).coerceAtMost(RpgRules.BAG_STEPS)
    /**
     * Les coffres de la boutique : pour chaque emplacement, combien de pièces de coffre de suite n'ont pas été au
     * moins Épiques, au moins Légendaires ([RpgRules.chestRarity] s'en sert pour sa garantie, que le joueur ne voit
     * pas). [chests] : combien de coffres ouverts en tout.
     */
    val chestEpic = IntArray(RpgSlot.ALL.size)
    /**
     * Les emplacements cochés dans l'antre (25/11/2026, sa demande : les coffres ne donnent plus que des pièces visées) :
     * la pièce d'un coffre est pour l'un d'eux, au hasard. Toujours au moins un.
     */
    val chestAim = BooleanArray(RpgSlot.ALL.size) { true }
    val chestLegend = IntArray(RpgSlot.ALL.size)
    var chests = 0L
    /** Secondes de jeu avant le prochain coffre baladeur (le mimic) : gardées d'une séance à l'autre. */
    var chestIn = RpgRules.MIMIC_FIRST
    /** Boss battus et plus belle rareté obtenue. */
    var bossKills = 0L
    var bestRarity = 0
    var nextId = 1L
    /** La plus récente pièce déjà vue dans le sac : celles d'après seules font clignoter la flèche de la bande. */
    var bagSeen = 0L
    var rng = 0x2545F4914F6CDD1DL
    /** Dernier instant où la partie a tourné (millisecondes d'horloge), 0 : jamais. */
    var lastSeen = 0L
    /** Les compteurs de l'onglet Stats du bestiaire. */
    val tally = RpgTally()

    fun equippedIn(slot: RpgSlot): RpgItem? = equipped[slot.ordinal]

    /** Hasard reproductible, gardé dans la sauvegarde : un nombre dans [0, 1). */
    fun random(): Double {
        var x = rng
        x = x xor (x shl 13); x = x xor (x ushr 7); x = x xor (x shl 17)
        rng = x
        return (x ushr 11).toDouble() / (1L shl 53).toDouble()
    }

    fun randomInt(bound: Int): Int = (random() * bound).toInt().coerceIn(0, bound - 1)
}

/**
 * Ce qu'un coffre de la boutique contenait. Une pièce ([item], gardée dans le sac ou non : [kept]), ou un lot de
 * ressources : [lot] vaut alors [ORE] ou [DUST] et [amount] dit combien, ou [RUNE] : une pierre runique de
 * rang [rune]. [rarity] règle la fête de l'ouverture : celle de la pièce ou de la pierre, Peu commune pour un gros lot.
 */
class RpgChest(val item: RpgItem?, val kept: Boolean, val better: Boolean, val lot: Int, val amount: Double, val rarity: Int, val rune: Int = -1) {
    companion object {
        const val ITEM = 0
        const val ORE = 1
        const val DUST = 2
        const val RUNE = 4
        /** Un parchemin ([RpgState.scrolls]). */
        const val SCROLL = 5
    }
}

/** Le bonus que propose une refonte pour l'affixe [index] : sa sorte ([stat], rang dans [RpgAffix.ALL]) et sa valeur. */
class RpgReforge(val index: Int, val stat: Int, val value: Double) {
    val kind: RpgAffix get() = RpgAffix.ALL[stat]
}

/** Ce que le héros a fait pendant l'absence du joueur. */
class RpgReport(
    val seconds: Long,
    val kills: Long,
    val gold: Double,
    val floors: Int,
    val items: Int,
    /** Meilleure rareté gardée dans le sac, ou -1. */
    val bestRarity: Int,
)

/**
 * Les compteurs de l'onglet Stats du bestiaire (26/11/2026) : seulement regardés, ils ne changent rien au jeu.
 * Ce que la partie compte déjà ailleurs (monstres et boss battus, bestiaire, coffres, record d'étage) n'y est pas.
 */
class RpgTally {
    /** Secondes de jeu à l'écran, et celles comptées pendant l'absence. */
    var playTime = 0.0
    var awayTime = 0.0
    /** Les monstres battus depuis que ces compteurs existent : de quoi compter les monstres par heure. */
    var kills = 0L
    /** Touchers sur la bande, et ceux qui ont porté un coup. */
    var taps = 0L
    var tapHits = 0L
    /** Coups du héros (sans les touchers), dont les critiques. */
    var strikes = 0L
    var crits = 0L
    /** Tous les dégâts infligés (héros, touchers, pouvoirs) et reçus ; le plus gros coup d'un seul tenant. */
    var damage = 0.0
    var hurt = 0.0
    var bestHit = 0.0
    /** Défaites, dont face à un boss ; coffres baladeurs attrapés. */
    var downs = 0L
    var bossDowns = 0L
    var mimics = 0L
    /** Les étages bonus rencontrés, par sorte : [YARD] le cimetière, [WOODS] le bois des critters, [CAMP] le camp de la horde. */
    val bonusMet = LongArray(3)
    /** Les pièces obtenues (tombées ou sorties d'un coffre), par rareté ; celles démontées. */
    val items = LongArray(RpgRarity.ALL.size)
    var scrapped = 0L
    /** Or gagné sur les monstres ; pierres runiques et parchemins trouvés. */
    var gold = 0.0
    var runes = 0L
    var scrolls = 0L
    /** Forges réussies et ratées, refontes, runes gravées. */
    var forged = 0L
    var forgeFails = 0L
    var rerolls = 0L
    var engraved = 0L

    companion object {
        const val YARD = 0
        const val WOODS = 1
        const val CAMP = 2
    }

    /** Une ligne de sauvegarde : « clé:valeur » séparés par des virgules ; une clé inconnue est ignorée à la lecture. */
    fun write(): String = buildString {
        fun put(key: String, v: Any) { if (isNotEmpty()) append(','); append(key).append(':').append(v) }
        put("play", playTime); put("away", awayTime)
        put("kills", kills); put("taps", taps); put("tapHits", tapHits); put("strikes", strikes); put("crits", crits)
        put("damage", damage); put("hurt", hurt); put("bestHit", bestHit)
        put("downs", downs); put("bossDowns", bossDowns); put("bonusMet", bonusMet.joinToString(";")); put("mimics", mimics)
        put("items", items.joinToString(";")); put("scrapped", scrapped)
        put("gold", gold); put("runes", runes); put("scrolls", scrolls)
        put("forged", forged); put("forgeFails", forgeFails); put("rerolls", rerolls); put("engraved", engraved)
    }

    fun read(line: String) {
        for (pair in line.split(',')) {
            val cut = pair.indexOf(':')
            if (cut <= 0) continue
            val v = pair.substring(cut + 1)
            fun long() = v.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            fun double() = v.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
            when (pair.substring(0, cut)) {
                "play" -> playTime = double(); "away" -> awayTime = double()
                "kills" -> kills = long(); "taps" -> taps = long(); "tapHits" -> tapHits = long(); "strikes" -> strikes = long(); "crits" -> crits = long()
                "damage" -> damage = double(); "hurt" -> hurt = double(); "bestHit" -> bestHit = double()
                "downs" -> downs = long(); "bossDowns" -> bossDowns = long(); "bonusMet" -> v.split(';').forEachIndexed { i, x -> if (i < bonusMet.size) bonusMet[i] = x.toLongOrNull()?.coerceAtLeast(0L) ?: 0L }; "mimics" -> mimics = long()
                "items" -> v.split(';').forEachIndexed { i, x -> if (i < items.size) items[i] = x.toLongOrNull()?.coerceAtLeast(0L) ?: 0L }
                "scrapped" -> scrapped = long()
                "gold" -> gold = double(); "runes" -> runes = long(); "scrolls" -> scrolls = long()
                "forged" -> forged = long(); "forgeFails" -> forgeFails = long(); "rerolls" -> rerolls = long(); "engraved" -> engraved = long()
            }
        }
    }
}
