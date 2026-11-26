package com.Atom2Universe.app.crypto.rpg.engine

/**
 * Les huit emplacements d'équipement du héros. [extra] : bonus secondaires en plus de ceux de la rareté
 * (les bijoux en ont toujours un de plus : c'est leur intérêt).
 */
enum class RpgSlot(val stat: RpgStat, val base: Double, val extra: Int = 0) {
    WEAPON(RpgStat.ATTACK, 3.5),
    HELMET(RpgStat.DEFENSE, 2.5),
    ARMOR(RpgStat.HEALTH, 40.0),
    BOOTS(RpgStat.HEALTH, 20.0),
    SHIELD(RpgStat.DEFENSE, 1.5),
    GLOVES(RpgStat.ATTACK, 1.5),
    RING(RpgStat.ATTACK, 1.0, 1),
    AMULET(RpgStat.HEALTH, 15.0, 1);

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * [mult] : stat de base ; [bonuses] : nombre de bonus secondaires ; [ore], [dust] : ce que rend la pièce démontée.
 * Le butin gagne moins d'un demi pour cent par étage : une Légendaire garde des dizaines d'étages d'avance sur
 * une Commune, elle se garde longtemps.
 */
enum class RpgRarity(val mult: Double, val bonuses: Int, val ore: Int, val dust: Int) {
    COMMON(1.0, 0, 1, 1),
    UNCOMMON(1.1, 1, 2, 2),
    RARE(1.2, 2, 4, 4),
    EPIC(1.32, 3, 7, 8),
    LEGENDARY(1.46, 3, 12, 16),
    MYTHIC(1.62, 4, 20, 32);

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
 * défense multiplie la stat ; les autres s'ajoutent) et grandissent avec le niveau de la pièce ([RpgRules.affixScale]).
 *
 * Les affixes en points ([flat], 25/11/2026) s'ajoutent à la stat de base des pièces, avant les pourcentages : leur
 * valeur tirée est une part, en pour cent, de la stat de base d'une pièce de référence du même niveau (l'arme pour
 * l'attaque, l'armure pour la vie, le casque pour la défense : [RpgRules.flatRef]) ; ils grandissent comme elle. Sur un
 * anneau, « Attaque +N » vaut parfois mieux qu'un anneau plus récent sans : c'est ce qui donne des choix.
 *
 * [TAP] : dégâts des touchers sur la bande ; [ORE] : minerai laissé par les monstres. Ils servent à toute l'équipe.
 *
 * [POWER] (25/11/2026) : rare, seulement sur une Légendaire ou une Mythique, en ligne de plus : la force de son
 * pouvoir (des deux sur une Mythique) grandit de cette part. Il ne grandit pas avec le niveau, ne se refond pas, et
 * la refonte ne le donne jamais. Il reste le dernier : les autres se tirent parmi ceux d'avant ([DRAWN]).
 *
 * Le rang est dans les sauvegardes (RpgItem.bonusStats) : les nouveaux viennent toujours à la fin, avant [POWER].
 */
enum class RpgAffix(val low: Double, val high: Double, val stat: RpgStat? = null, val flat: Boolean = false) {
    ATTACK(1.0, 4.0, RpgStat.ATTACK),
    HEALTH(1.0, 4.0, RpgStat.HEALTH),
    DEFENSE(1.0, 4.0, RpgStat.DEFENSE),
    SPEED(1.0, 3.0, RpgStat.SPEED),
    CRIT(0.5, 2.0, RpgStat.CRIT),
    CRIT_DAMAGE(3.0, 10.0, RpgStat.CRIT_DAMAGE),
    LIFESTEAL(0.3, 1.2, RpgStat.LIFESTEAL),
    FIND(4.0, 12.0, RpgStat.FIND),
    GOLD(5.0, 18.0, RpgStat.GOLD),
    ATTACK_POINTS(12.0, 36.0, RpgStat.ATTACK, flat = true),
    HEALTH_POINTS(12.0, 36.0, RpgStat.HEALTH, flat = true),
    DEFENSE_POINTS(12.0, 36.0, RpgStat.DEFENSE, flat = true),
    TAP(5.0, 15.0),
    ORE(5.0, 15.0),
    POWER(20.0, 60.0);

    companion object {
        val ALL = entries.toTypedArray()
        /** Combien de sortes se tirent à la chute et à la refonte : toutes sauf [POWER]. */
        val DRAWN = ALL.size - 1
    }
}

/**
 * Les pouvoirs des pièces Légendaires et Mythiques. [value] : leur force, en points de pourcentage.
 *
 * Un pouvoir ne compte qu'une fois par héros : en porter deux fois le même ne sert à rien, il faut varier. Ceux
 * des deux héros s'ajoutent et servent à toute l'équipe.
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
    DOUBLE(6.0, RpgStat.ATTACK, 0.5),
    /** Bouclier au début de chaque combat, en part de la vie. */
    BARRIER(6.0, RpgStat.DEFENSE, 0.4),
    /** À chaque coup reçu, le monstre prend cette part de l'attaque du héros. */
    THORNS(20.0, RpgStat.DEFENSE, 0.15),
    /** Dégâts en plus sur un monstre sous 30 % de vie. */
    EXECUTE(16.0, RpgStat.ATTACK, 0.15),
    /** Dégâts de toute l'équipe en plus sur les boss (et le mimic). */
    SLAYER(8.0, RpgStat.ATTACK, 0.3),
    /** Pièces en plus lâchées par un boss : 100 % = une pièce sûre, le reste est une chance. */
    GREED(50.0, RpgStat.HEALTH, 0.03),
    /** Une fois par combat, se relève avec cette part de sa vie. */
    PHOENIX(20.0, RpgStat.DEFENSE, 0.4),
    /** Foudre toutes les quatre secondes, en part de l'attaque. */
    STORM(40.0, RpgStat.ATTACK, 0.11),
    /** Marche plus vite entre deux monstres. */
    HASTE(40.0, RpgStat.HEALTH, 0.04),
    /** Dégâts en plus qui montent pendant le combat : pleins au bout de [RpgEngine.FURY_TIME] secondes. */
    FURY(12.0, RpgStat.ATTACK, 0.35),
    /** Les dégâts en trop du coup qui tue passent, pour cette part, au monstre suivant. */
    OVERKILL(50.0, RpgStat.ATTACK, 0.04),
    /** Dégâts en plus tant que la vie est sous la moitié. */
    BERSERK(14.0, RpgStat.ATTACK, 0.2),
    /** Chance d'esquiver un coup. */
    DODGE(5.0, RpgStat.DEFENSE, 0.4),
    /** Vie rendue à chaque monstre battu, en part de la vie. */
    FEAST(6.0, RpgStat.HEALTH, 0.2),
    /** Minerai en plus par monstre battu : 100 % = un minerai sûr, le reste est une chance. */
    PROSPECT(15.0, RpgStat.HEALTH, 0.05),
    /** Expérience en plus. */
    SCHOLAR(5.0, RpgStat.HEALTH, 0.4),
    /** Dégâts en plus pour les compagnons. */
    COMMANDER(12.0, RpgStat.HEALTH, 0.15),
    /** Feu : le monstre brûle dès le premier coup, cette part de l'attaque chaque seconde. */
    BURN(10.0, RpgStat.ATTACK, 0.45, RpgElement.FIRE),
    /** Foudre : un coup critique ajoute cette part de l'attaque. */
    SHOCK(60.0, RpgStat.ATTACK, 0.05, RpgElement.BOLT),
    /** Terre : dégâts reçus en moins. */
    STONE(4.0, RpgStat.DEFENSE, 0.4, RpgElement.EARTH),
    /** Eau : le monstre frappe moins souvent. */
    FROST(6.0, RpgStat.DEFENSE, 0.4, RpgElement.WATER),
    /** Plante : vie rendue chaque seconde de combat, en part de la vie. */
    REGROWTH(0.6, RpgStat.HEALTH, 4.0, RpgElement.PLANT),
    /** Ombre : chance, à chaque monstre battu, que le suivant (pas un boss) arrive avec la moitié de sa vie. */
    HARVEST(8.0, RpgStat.HEALTH, 0.2, RpgElement.SHADOW);

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les mondes où le héros peut partir. Chacun garde son étage, a ses monstres, son décor, son
 * compagnon et son familier. Le boss de l'étage [GATE] d'un monde ouvre le suivant, qui commence là où le
 * précédent s'arrête : son étage 1 vaut l'étage [STEP] + 1 du précédent (la Forêt 1 est la Prairie 101).
 *
 * Chaque monde entraîne une stat du héros, [stat] : l'expérience qu'on y gagne fait monter le niveau de ce
 * monde, et chaque niveau donne [step]. Pour la vie, l'attaque et la défense ce sont des points ([flat]), ajoutés
 * à ceux des pièces : ils comptent beaucoup au début, de moins en moins ensuite. Pour l'or, la trouvaille et le
 * critique, des points de pourcentage. La Prairie endurcit, la Forêt apprend à frapper…
 *
 * Depuis le 22/11 rien ne se multiplie plus : la force du héros vient de son équipement, qui est celui de l'étage,
 * et les monstres sont taillés d'après lui ([RpgRules.foeHp]). Les niveaux ne peuvent plus emballer le jeu.
 */
enum class RpgWorld(val stat: RpgStat, val step: Double) {
    PRAIRIE(RpgStat.HEALTH, 3.0),
    FOREST(RpgStat.ATTACK, 0.3),
    CAVE(RpgStat.DEFENSE, 0.1),
    DESERT(RpgStat.GOLD, 1.0),
    ICE(RpgStat.FIND, 1.0),
    VOLCANO(RpgStat.CRIT, 0.1);

    /** Vrai si ses niveaux donnent des points (vie, attaque, défense), faux si ce sont des points de pourcentage. */
    val flat: Boolean get() = stat == RpgStat.HEALTH || stat == RpgStat.ATTACK || stat == RpgStat.DEFENSE

    companion object {
        val ALL = entries.toTypedArray()
        /** L'étage dont le boss ouvre le monde suivant. */
        const val GATE = 100
        /** Écart de difficulté entre deux mondes, en étages. */
        const val STEP = 100
    }
}

/**
 * Les rôles des monstres d'un monde (chaque monde a les siens, voir les dessins) : équilibré, rapide,
 * costaud, fragile, le boss, puis deux de plus ([BRAWLER], [SKIRMISHER]) pour qu'un monde ait six monstres
 * ordinaires : ils ont les chiffres de [SLIME] et de [WASP] et prennent leur place une fois sur trois dans les vagues
 * (RpgRules.PATTERN), si bien que rien ne change à l'équilibre. Vie, attaque et délai entre deux coups, relatifs à l'étage.
 */
enum class RpgFoe(val hp: Double, val atk: Double, val interval: Float, val boss: Boolean = false) {
    SLIME(1.0, 1.0, 1.5f),
    WASP(0.6, 1.25, 1.0f),
    BOAR(1.5, 1.2, 1.7f),
    SHROOM(1.25, 0.8, 1.6f),
    KING(7.0, 1.7, 1.8f, boss = true),
    BRAWLER(1.0, 1.0, 1.5f),
    SKIRMISHER(0.6, 1.25, 1.0f);

    /** Son rang parmi les monstres ordinaires ([COMMON]), -1 pour le boss. */
    val common: Int get() = COMMON.indexOf(this)

    companion object { val COMMON = arrayOf(SLIME, WASP, BOAR, SHROOM, BRAWLER, SKIRMISHER) }
}

/**
 * Les auras : de temps en temps un monstre ordinaire arrive enveloppé d'une flamme. Il est plus costaud, et laisse
 * un butin à lui : du minerai (flamme rouge), de la poussière d'étoile (bleue), des vivres (verte), ou une belle
 * pièce, parfois Légendaire (dorée, bien plus rare que les autres).
 */
enum class RpgAura {
    NONE, ORE, DUST, FOOD, LOOT;

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Ce qu'évoque le nom d'une pièce (la Lame de Thor : la foudre). Il ne sert qu'à choisir ses sorts ([RpgPower.element]) :
 * pas d'avantage ni de faiblesse face aux monstres (23/11, sa demande : « pas de système à la Pokémon »). Les six
 * œufs des icônes de mondes gardent leur rang ici (RpgArt.zoneIcon).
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

    /** Sans images (tests, banc) : seize dessins partout ; hors de la Prairie, les six éléments à parts égales. */
    object Plain : RpgCatalog {
        override fun size(slot: RpgSlot, world: Int): Int = 16
        override fun skin(item: RpgItem): Int = (((item.id * 2654435761L) ushr 13) and 15L).toInt()
        override fun element(item: RpgItem): Int = if (item.world == 0) 0 else 1 + (((item.id * 2654435761L) ushr 19) % 6L).toInt()
    }
}

/**
 * Les compagnons, recrutés à la taverne : un par monde à partir du deuxième. Tous ceux qu'on a recrutés
 * se battent derrière les deux héros et ne tombent jamais : les monstres ne visent qu'eux. [world] : le monde
 * qu'il faut avoir ouvert pour le recruter ; [interval] : secondes entre deux actions ;
 * [power] : part des dégâts des héros par coup, ou de leur vie par soin ; [melee] : il frappe au contact.
 *
 * La première recrutée soigne (22/11 : la villageoise, la seule qui n'attaque pas) ; les tirs rapides viennent au
 * quatrième monde. Au banc, l'échange ne change pas le rythme de la partie.
 */
enum class RpgAlly(val world: Int, val interval: Float, val power: Double, val heals: Boolean = false, val melee: Boolean = false) {
    PRIEST(1, 3.0f, 0.06, heals = true),
    MAGE(2, 2.5f, 1.0),
    // Ces deux-là frappaient toutes les 0,8 et 0,6 s : leur geste et leurs effets tournaient en boucle (sa remarque du
    // 23/11). Trois fois moins souvent pour le second, deux fois pour le premier, mais d'autant plus fort : mêmes dégâts.
    ARCHER(3, 1.6f, 0.60),
    THIEF(4, 1.8f, 0.60, melee = true),
    BERSERKER(5, 1.8f, 0.90, melee = true);

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les familiers : un par monde, dans l'ordre de [RpgWorld], lâché par un boss de ce monde. Tous ceux qu'on a
 * trouvés suivent le héros et lui donnent leur bonus : [base] points de pourcentage au niveau 1, [step] de plus
 * par niveau.
 */
enum class RpgPet(val stat: RpgStat, val base: Double, val step: Double) {
    SLIMELET(RpgStat.GOLD, 4.0, 4.5),
    FOX(RpgStat.FIND, 4.0, 4.5),
    BAT(RpgStat.LIFESTEAL, 0.4, 0.35),
    SCARAB(RpgStat.CRIT, 0.8, 0.8),
    PENGUIN(RpgStat.HEALTH, 1.5, 3.5),
    DRAGONET(RpgStat.ATTACK, 1.5, 3.5);

    companion object { val ALL = entries.toTypedArray() }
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
    /** Le monde où elle est tombée : chaque monde a ses propres dessins de pièces, c'est lui qui dit lesquels. */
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

    /** Le numéro qu'elle montre : son étage dans son monde (une pièce de la Grotte 20 vaut une Prairie 220). */
    val floor: Int get() = (level - world * RpgWorld.STEP).coerceAtLeast(1)

    /** Sa stat de base, dans un emplacement forgé au niveau [forge] ; [at] : à un autre niveau (ce que donnerait une rune). */
    fun base(forge: Int = 0, at: Int = level): Double = RpgRules.itemBase(slot, at) * rarity.mult * (1.0 + RpgRules.FORGE_STEP * forge)

    /** La sorte de son affixe [i]. */
    fun kind(i: Int): RpgAffix = RpgAffix.ALL[bonusStats[i]]

    /** Ce que son affixe de pouvoir ([RpgAffix.POWER]) ajoute à la force de ses pouvoirs, en fraction (0 : il n'en a pas). */
    fun powerBoost(): Double {
        for (i in bonusStats.indices) if (bonusStats[i] == RpgAffix.POWER.ordinal) return bonusValues[i] / 100.0
        return 0.0
    }

    /**
     * Son affixe [i] : en points de pourcentage la valeur tirée à sa chute ([bonusValues], celle d'une pièce de
     * l'étage 1) grandie selon son niveau ([RpgRules.affixScale]) ; en points pour un affixe [RpgAffix.flat]. Arrondi au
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
    /**
     * La note d'ensemble : c'est elle qui dit si une pièce est « meilleure ». [combat] n'est que la force au
     * combat (dégâts, vie, défense) ; [power] y ajoute l'or, la trouvaille et le vol de vie. Les pouvoirs des pièces n'y comptent pas.
     */
    var power = 0.0
    var combat = 0.0
    /** La force au combat : [combat] et le vol de vie (sans l'or ni la trouvaille). */
    var fight = 0.0
    /** Pour les stats des deux héros réunis ([RpgRules.combine]) : la somme de leurs dégâts par seconde ; négatif pour un héros seul. */
    var dpsSum = -1.0
    /**
     * Chaque pouvoir porté, dans l'ordre de [RpgPower] : 0 aucun, 1 un héros l'a, 2 les deux (il ne compte qu'une fois
     * par héros) ; un peu plus quand la pièce qui le porte a l'affixe de pouvoir ([RpgItem.powerBoost]).
     */
    val powers = DoubleArray(RpgPower.ALL.size)

    /** Force d'un pouvoir, en fraction : 0,2 pour 20 %. */
    fun power(p: RpgPower): Double = powers[p.ordinal] * p.value / 100.0
    fun has(p: RpgPower): Boolean = powers[p.ordinal] > 0.0

    /** Dégâts par seconde, critiques compris. */
    fun dps(): Double = if (dpsSum >= 0.0) dpsSum else attack * speed * (1.0 + crit * (critDamage - 1.0))
}

/** Toute la partie : ce fichier est ce qui se sauvegarde. */
class RpgState {
    var gold = 0.0
    var dust = 0
    /** Niveau de chaque monde (0 au départ) et expérience vers le suivant : c'est la stat que ce monde entraîne. */
    val levels = IntArray(RpgWorld.ALL.size)
    val xps = DoubleArray(RpgWorld.ALL.size)
    /** Le niveau du héros : tout ce qu'il a appris, tous mondes confondus. */
    val level: Int get() = 1 + levels.sum()
    /** Le minerai, qui tombe dans tous les mondes : il forge les emplacements. Les vivres : ils paient les compagnons. */
    var ore = 0
    var food = 0
    /**
     * Les pierres runiques, de la plus modeste à la plus belle ([RpgRules.RUNE_LEVELS] : +5 à +50 niveaux). Rares :
     * un boss, le mimic, le chef des zombies ou un coffre de la boutique en laisse parfois une.
     */
    val runes = IntArray(RpgRules.RUNE_LEVELS.size)
    /** Les parchemins, qui montent le tirage d'un affixe dans sa fourchette ([RpgEngine.useScroll]). */
    var scrolls = 0
    /** Les décors déjà gagnés (chacun sort d'une boule à paysage, dans l'antre) : leurs clés ([RpgSkins.KEYS]). */
    val skins = LinkedHashSet<String>()
    /** Le décor que montre la bande : [RpgRules.SKIN_WORLD] (celui du monde où se bat le héros) ou la clé d'un décor gagné. */
    var skinNow = RpgRules.SKIN_WORLD
    /**
     * Les décors du roulement ([RpgRules.SKIN_WORLD] compris s'il y est) : la bande passe de l'un au suivant tous les
     * [RpgRules.SKIN_TURN] secondes de jeu au moins, au monstre battu suivant ([skinTime] les compte depuis le dernier changement).
     */
    val skinTurns = linkedSetOf(RpgRules.SKIN_WORLD)
    var skinTime = 0.0
    /**
     * Les boules à paysage pas encore secouées, par monde où elles sont tombées : chacune donne, dans l'antre, un décor
     * pas encore gagné de ce monde ([RpgSkins.HOME]).
     */
    val globesIn = IntArray(RpgWorld.ALL.size)
    /** Toutes les boules à secouer, tous mondes confondus. */
    val globes: Int get() = globesIn.sum()
    /** Niveau de forge de chaque emplacement, et sa garantie : points de pourcentage gagnés par les échecs passés. */
    val forges = IntArray(RpgSlot.ALL.size)
    val pities = IntArray(RpgSlot.ALL.size)
    /** Les mêmes pour elle : chacun des deux héros forge ses propres emplacements. */
    val forgesHer = IntArray(RpgSlot.ALL.size)
    val pitiesHer = IntArray(RpgSlot.ALL.size)

    fun forgesOf(who: Int): IntArray = if (who == 0) forges else forgesHer
    fun pitiesOf(who: Int): IntArray = if (who == 0) pities else pitiesHer
    /** Le monde où le héros se bat. Étage et vague ci-dessous sont ceux de ce monde. */
    var world = 0
    val floors = IntArray(RpgWorld.ALL.size) { 1 }
    val waves = IntArray(RpgWorld.ALL.size) { 1 }
    val maxFloors = IntArray(RpgWorld.ALL.size) { 1 }
    val pushings = BooleanArray(RpgWorld.ALL.size) { true }
    val farms = IntArray(RpgWorld.ALL.size)

    var floor: Int get() = floors[world]; set(v) { floors[world] = v }
    var wave: Int get() = waves[world]; set(v) { waves[world] = v }
    var maxFloor: Int get() = maxFloors[world]; set(v) { maxFloors[world] = v }
    /** Faux après une défaite : le héros tourne sur les vagues ordinaires avant de retenter le boss. */
    var pushing: Boolean get() = pushings[world]; set(v) { pushings[world] = v }
    var farmWaves: Int get() = farms[world]; set(v) { farms[world] = v }
    /** L'étage dont le boss a battu le héros (0 : aucun) : tant qu'il y est, le crâne de la bande est rouge. */
    val bossLosts = IntArray(RpgWorld.ALL.size)
    var bossLost: Int get() = bossLosts[world]; set(v) { bossLosts[world] = v }
    /**
     * L'étage en cours commence par un étage bonus de zombies : un cimetière, neuf zombies puis leur chef, un meilleur
     * butin. Il se tire au sort, très rarement, après un monstre ordinaire battu
     * ([RpgRules.BONUS_ANY_FIGHT]), ne compte pas (son chef battu, le même étage se joue pour de bon) et se dissipe à la
     * première défaite.
     */
    val zombies = BooleanArray(RpgWorld.ALL.size)
    var zombie: Boolean get() = zombies[world]; set(v) { zombies[world] = v }
    /**
     * L'étage bonus en cours ([zombie]) est celui des critters (la forêt mystérieuse, leurs douze bêtes puis le roi
     * tortue) plutôt que le cimetière : même tirage, mêmes règles ([RpgRules.CRITTER_SHARE]). Sans effet hors étage bonus.
     */
    val critters = BooleanArray(RpgWorld.ALL.size)
    var critter: Boolean get() = critters[world]; set(v) { critters[world] = v }
    /** L'étage bonus en cours ([zombie]) est le camp de guerre de la horde (gobelins, squelettes, bêtes de guerre, puis le warg) ([RpgRules.HORDE_SHARE]). */
    val hordes = BooleanArray(RpgWorld.ALL.size)
    var horde: Boolean get() = hordes[world]; set(v) { hordes[world] = v }
    /** Les combats de boss livrés au-delà de l'étage [RpgWorld.GATE], gagnés ou perdus : là, les deux boss du monde viennent chacun son tour. */
    val bossTurns = IntArray(RpgWorld.ALL.size)
    var bossTurn: Int get() = bossTurns[world]; set(v) { bossTurns[world] = v }
    /** Vrai si le boss de l'étage [floor] du monde en cours est son second ([RpgRules.secondBoss]). */
    fun secondBoss(floor: Int = this.floor): Boolean = RpgRules.secondBoss(floor, bossTurn)
    /** Niveau et expérience du monde en cours. */
    var worldLevel: Int get() = levels[world]; set(v) { levels[world] = v }
    var xp: Double get() = xps[world]; set(v) { xps[world] = v }

    /** La difficulté réelle d'un étage du monde en cours : les mondes s'empilent de [RpgWorld.STEP] en [RpgWorld.STEP]. */
    fun depth(floor: Int = this.floor): Int = floor + world * RpgWorld.STEP

    /** Un monde s'ouvre quand le boss de l'étage [RpgWorld.GATE] du précédent est tombé. */
    fun unlocked(w: Int): Boolean = w == 0 || maxFloors[w - 1] > RpgWorld.GATE
    /** Les vivres ne servent qu'aux compagnons : ils ne tombent et ne s'affichent qu'une fois le premier à recruter. */
    val foodOpen: Boolean get() = unlocked(RpgAlly.ALL[0].world)
    /** Niveau de chaque compagnon ; 0 : pas encore recruté. Recruté, il se bat avec le héros. */
    val allies = IntArray(RpgAlly.ALL.size)
    /** Niveau de chaque familier ; 0 : pas encore trouvé. Trouvé, il suit le héros. */
    val pets = IntArray(RpgPet.ALL.size)
    /** Les monstres battus dans son monde depuis son dernier niveau (en nombre de monstres, un boss en vaut plusieurs). */
    val petXps = DoubleArray(RpgPet.ALL.size)

    /**
     * Les places choisies par le joueur sur la bande, pour chaque compagnon puis chaque familier (à la suite, dans
     * l'ordre de leurs listes) : [spotBack] pixels derrière les héros, [spotUp] pixels au-dessus du chemin (négatif :
     * plus bas). [spotSet] faux : il garde sa place dans la file. [spotOrder] : l'ordre où ils se dessinent, le
     * dernier déplacé en dernier, par-dessus les autres.
     */
    val spotBack = IntArray(RpgAlly.ALL.size + RpgPet.ALL.size)
    val spotUp = IntArray(spotBack.size)
    val spotSet = BooleanArray(spotBack.size)
    val spotOrder = IntArray(spotBack.size) { it }
    /** De combien de pixels le joueur a déplacé les deux héros sur la bande (négatif : vers la gauche) ; 0 : à leur place. */
    var heroShift = 0
    /**
     * Où passent les deux héros dans [spotOrder] : les [heroAfter] premiers se dessinent avant eux (derrière), les
     * autres après (par-dessus). Toute l'équipe derrière eux tant qu'on n'a déplacé personne par-dessus.
     */
    var heroAfter = spotBack.size

    /**
     * Les héros sont deux, lui (0) et elle (1), chacun avec son équipement ; ils se battent côte à côte et
     * partagent une seule barre de vie. [lead] : celui que le joueur a choisi, qui marche devant.
     */
    val equipped = arrayOfNulls<RpgItem>(RpgSlot.ALL.size)
    val equippedHer = arrayOfNulls<RpgItem>(RpgSlot.ALL.size)
    var lead = 0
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
    /** La lanterne de la villageoise (style « Nouveaux dessins ») : allumée ou rangée. Un toucher sur elle, dans la bande, la bascule. */
    var lantern = true
    /**
     * La robe de chaque familier du style « Nouveaux dessins » (rang dans RpgPet ; la tenue pour la sorcière) : on la
     * choisit à la taverne (RpgArt.coatCount, RpgCoatPicker).
     */
    val petCoat = IntArray(RpgPet.ALL.size)
    /**
     * L'apparence de chaque compagnon du style « Nouveaux dessins » (rang dans RpgAlly ; 0 : son dessin d'origine) :
     * on la choisit à la taverne (RpgArt.allyLookCount, RpgAllyWindow). Seul le magicien en a d'autres pour l'instant.
     */
    val allyLook = IntArray(RpgAlly.ALL.size)
    /**
     * Si chaque compagnon joue son geste d'attaque dans la bande (rang dans RpgAlly) : un toucher sur lui le bascule.
     * Seulement le dessin : ses coups portent toujours.
     */
    val allyActShown = BooleanArray(RpgAlly.ALL.size) { true }
    /**
     * Les compagnons et les familiers cachés de la bande (rang dans RpgAlly, RpgPet), d'un toucher sur l'œil de leur
     * bulle à la taverne : seulement le dessin, leurs coups, leurs soins et leurs bonus comptent toujours.
     */
    val allyHidden = BooleanArray(RpgAlly.ALL.size)
    val petHidden = BooleanArray(RpgPet.ALL.size)
    val bag = ArrayList<RpgItem>()
    /** Rareté jusqu'à laquelle le butin est démonté tout seul ; -1 : jamais. */
    var autoDismantle = -1
    /** Les chiffres des dégâts et des soins, ceux du butin (or, lots) s'affichent sur la bande (Options de la fiche du héros). */
    var damageText = true
    var lootText = true
    /** La jauge de l'étage (œuf du monde, étage, vagues, crâne du boss) en bas à gauche de la bande, au lieu d'en haut au milieu. */
    var climbLow = false
    /** Un seul bouton sur la bande, le sac : la carte, la taverne et l'antre s'ouvrent par les onglets de la fenêtre. */
    var oneIcon = false
    /** Un seul héros sur la bande, celui de devant : l'autre se bat toujours, sans se montrer. */
    var oneHero = false
    /** Les couleurs des coups donnés au toucher, un bit par couleur de RpgTapColors (bit 0 : celle de l'arme). */
    var tapColors = 1L
    var kills = 0L
    /**
     * Le bestiaire : combien de fois chaque monstre a été battu ([RpgRules.beast] donne son rang), et combien de
     * fois il portait une aura. Chaque palier atteint le rend un peu plus facile à battre, pour toujours.
     */
    val slain = LongArray(RpgRules.BEASTS)
    val auraSlain = LongArray(RpgRules.BEASTS)
    /**
     * Les mêmes comptes pour les autres dessins d'une place qui en a plusieurs ([RpgRules.drawings]) : [slain] garde
     * le premier, ceux-ci les suivants, [RpgRules.ALT_STRIDE] cases par monstre (le dessin d en case d - 1).
     */
    val slainAlt = LongArray(RpgRules.BEASTS * RpgRules.ALT_STRIDE)
    val auraSlainAlt = LongArray(RpgRules.BEASTS * RpgRules.ALT_STRIDE)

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
     * Les collections d'objets. Chaque monde a ses dessins de pièces ; une collection, ce sont tous les dessins
     * d'un emplacement dans un monde, trouvés dans une même rareté (« les bottes communes de la Prairie »).
     * [found] : pour chaque monde, emplacement et rareté, les dessins déjà trouvés (un bit par dessin).
     * [complete] : pour chaque emplacement, le nombre de ses collections terminées, tenu à jour par le moteur :
     * chacune renforce la pièce portée à cet emplacement ([RpgRules.collectBonus]).
     */
    val found = Array(RpgWorld.ALL.size) { Array(RpgSlot.ALL.size) { LongArray(RpgRarity.ALL.size) } }
    val complete = IntArray(RpgSlot.ALL.size)
    /** Les places du sac : [RpgRules.BAG_BASE] au début, [RpgRules.BAG_STEP] de plus à chaque monde ouvert. */
    val bagRoom: Int get() = RpgRules.BAG_BASE + RpgRules.BAG_STEP * (RpgWorld.ALL.indices.count { unlocked(it) } - 1)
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

    /** L'équipement du héros [who] : 0 lui, 1 elle. */
    fun gear(who: Int): Array<RpgItem?> = if (who == 0) equipped else equippedHer

    fun equippedIn(slot: RpgSlot, who: Int = 0): RpgItem? = gear(who)[slot.ordinal]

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
 * ressources : [lot] vaut alors [ORE], [DUST] ou [FOOD] et [amount] dit combien, ou [RUNE] : une pierre runique de
 * rang [rune]. [rarity] règle la fête de l'ouverture : celle de la pièce ou de la pierre, Peu commune pour un gros lot.
 */
class RpgChest(val item: RpgItem?, val kept: Boolean, val better: Boolean, val lot: Int, val amount: Int, val rarity: Int, val rune: Int = -1) {
    companion object {
        const val ITEM = 0
        const val ORE = 1
        const val DUST = 2
        const val FOOD = 3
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
    val levels: Int,
    val items: Int,
    /** Meilleure rareté gardée dans le sac, ou -1. */
    val bestRarity: Int,
)

/**
 * Les compteurs de l'onglet Stats du bestiaire (26/11/2026) : seulement regardés, ils ne changent rien au jeu.
 * Ce que la partie compte déjà ailleurs (monstres et boss battus, bestiaire, coffres, record d'étage) n'y est pas.
 */
class RpgTally {
    /** Secondes de jeu à l'écran, et celles comptées pendant l'absence ; par monde, les deux ensemble. */
    var playTime = 0.0
    var awayTime = 0.0
    val worldTime = DoubleArray(RpgWorld.ALL.size)
    /** Les monstres battus depuis que ces compteurs existent : de quoi compter les monstres par heure. */
    var kills = 0L
    /** Touchers sur la bande, et ceux qui ont porté un coup. */
    var taps = 0L
    var tapHits = 0L
    /** Coups des deux héros (sans les touchers), dont les critiques. */
    var strikes = 0L
    var crits = 0L
    /** Tous les dégâts infligés (héros, touchers, compagnons, pouvoirs) et reçus ; le plus gros coup d'un seul tenant. */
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
        put("play", playTime); put("away", awayTime); put("worlds", worldTime.joinToString(";"))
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
                "worlds" -> v.split(';').forEachIndexed { i, x -> if (i < worldTime.size) worldTime[i] = x.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0 }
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
