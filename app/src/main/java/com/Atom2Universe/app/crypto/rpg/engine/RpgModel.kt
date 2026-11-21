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

/**
 * Les stats du héros. [low]…[high] : fourchette d'un bonus secondaire, en points de pourcentage
 * (un bonus d'attaque, de vie ou de défense multiplie la stat ; les autres s'ajoutent). De petits chiffres :
 * à 2 % par étage, un point de pourcentage compte.
 */
enum class RpgStat(val low: Double, val high: Double) {
    ATTACK(1.0, 3.0),
    HEALTH(1.0, 3.0),
    DEFENSE(1.0, 3.0),
    SPEED(1.0, 2.5),
    CRIT(0.5, 1.5),
    CRIT_DAMAGE(3.0, 8.0),
    LIFESTEAL(0.3, 1.0),
    FIND(4.0, 10.0),
    GOLD(5.0, 15.0);

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les pouvoirs des pièces Légendaires et Mythiques. [value] : leur force en points de pourcentage pour une
 * Légendaire (une Mythique fait moitié plus) ; ceux de plusieurs pièces s'ajoutent.
 */
enum class RpgPower(val value: Double) {
    /** Chance de frapper deux fois. */
    DOUBLE(6.0),
    /** Bouclier au début de chaque combat, en part de la vie. */
    BARRIER(6.0),
    /** Part des dégâts reçus renvoyée au monstre. */
    THORNS(10.0),
    /** Dégâts en plus sur un monstre sous 30 % de vie. */
    EXECUTE(16.0),
    /** Dégâts en plus sur les boss. */
    SLAYER(8.0),
    /** Chance qu'un boss lâche une pièce de plus. */
    GREED(50.0),
    /** Une fois par combat, se relève avec cette part de sa vie. */
    PHOENIX(20.0),
    /** Foudre toutes les quatre secondes, en part de l'attaque. */
    STORM(40.0),
    /** Marche plus vite entre deux monstres. */
    HASTE(40.0);

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les mondes où le héros peut partir. Chacun garde son étage, a ses monstres, son décor, son
 * compagnon et son familier. Le boss de l'étage [GATE] d'un monde ouvre le suivant, qui commence là où le
 * précédent en est à son étage [STEP] : ses premiers étages sont une promenade, puis le mur revient.
 *
 * Chaque monde entraîne une stat du héros, [stat] : l'expérience qu'on y gagne fait monter le niveau de ce
 * monde, et chaque niveau donne [step] pour cent : en se cumulant pour la vie et l'attaque ([compound] : chaque
 * niveau multiplie), en s'ajoutant pour le reste. La Prairie endurcit, la Forêt apprend à frapper… Quand un monde
 * cale, c'est un autre qui débloque la suite : ils valent tous la peine d'être montés.
 *
 * Réglé au banc : ce que donnent les niveaux doit rester en dessous de ce que les monstres gagnent par étage,
 * sinon le jeu s'emballe. C'est pourquoi les derniers mondes entraînent l'or, la trouvaille et un peu de
 * critique plutôt qu'une stat de combat de plus.
 */
enum class RpgWorld(val stat: RpgStat, val step: Double, val compound: Boolean = false) {
    PRAIRIE(RpgStat.HEALTH, 0.8, compound = true),
    FOREST(RpgStat.ATTACK, 1.1, compound = true),
    CAVE(RpgStat.DEFENSE, 0.6),
    DESERT(RpgStat.GOLD, 1.0),
    ICE(RpgStat.FIND, 1.0),
    VOLCANO(RpgStat.CRIT, 0.1);

    companion object {
        val ALL = entries.toTypedArray()
        /** L'étage dont le boss ouvre le monde suivant. */
        const val GATE = 100
        /** Écart de difficulté entre deux mondes, en étages. */
        const val STEP = 90
    }
}

/**
 * Les cinq rôles des monstres d'un monde (chaque monde a les siens, voir les dessins) : équilibré, rapide,
 * costaud, fragile, et le boss. Vie, attaque et délai entre deux coups, relatifs à l'étage.
 */
enum class RpgFoe(val hp: Double, val atk: Double, val interval: Float, val boss: Boolean = false) {
    SLIME(1.0, 1.0, 1.5f),
    WASP(0.6, 1.25, 1.0f),
    BOAR(1.5, 1.2, 1.7f),
    SHROOM(1.25, 0.8, 1.6f),
    KING(7.0, 1.7, 1.8f, boss = true);

    companion object { val COMMON = arrayOf(SLIME, WASP, BOAR, SHROOM) }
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
 * Le catalogue des dessins de pièces : chaque monde a les siens pour chaque emplacement. C'est l'écran qui le
 * connaît (il dépend des planches d'images) et qui le donne au moteur ([RpgEngine.catalog]).
 */
interface RpgCatalog {
    /** Combien de dessins différents a l'emplacement [slot] dans le monde [world]. */
    fun size(slot: RpgSlot, world: Int): Int
    /** Lequel porte cette pièce, de 0 à [size] - 1 : tiré de son identifiant, donc fixé à sa chute. */
    fun skin(item: RpgItem): Int

    /** Sans images (tests, banc) : seize dessins partout. */
    object Plain : RpgCatalog {
        override fun size(slot: RpgSlot, world: Int): Int = 16
        override fun skin(item: RpgItem): Int = (((item.id * 2654435761L) ushr 13) and 15L).toInt()
    }
}

/**
 * Les compagnons, recrutés à la taverne : un par monde à partir du deuxième. Tous ceux qu'on a recrutés
 * se battent derrière les deux héros et ne tombent jamais : les monstres ne visent qu'eux. [world] : le monde
 * qu'il faut avoir ouvert pour le recruter ; [interval] : secondes entre deux actions ;
 * [power] : part des dégâts des héros par coup, ou de leur vie par soin ; [melee] : il frappe au contact.
 */
enum class RpgAlly(val world: Int, val interval: Float, val power: Double, val heals: Boolean = false, val melee: Boolean = false) {
    ARCHER(1, 0.8f, 0.30),
    MAGE(2, 2.5f, 1.0),
    PRIEST(3, 3.0f, 0.06, heals = true),
    THIEF(4, 0.6f, 0.20, melee = true),
    BERSERKER(5, 1.8f, 0.90, melee = true);

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les familiers : un par monde, dans l'ordre de [RpgWorld], lâché par un boss de ce monde. Tous ceux qu'on a
 * trouvés suivent le héros et lui donnent leur bonus : [base] points de pourcentage au niveau 1, [step] de plus
 * par niveau.
 */
enum class RpgPet(val stat: RpgStat, val base: Double, val step: Double) {
    SLIMELET(RpgStat.GOLD, 6.0, 1.0),
    FOX(RpgStat.FIND, 6.0, 1.0),
    BAT(RpgStat.LIFESTEAL, 0.5, 0.05),
    SCARAB(RpgStat.CRIT, 1.0, 0.1),
    PENGUIN(RpgStat.HEALTH, 2.0, 0.3),
    DRAGONET(RpgStat.ATTACK, 2.0, 0.3);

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
    val bonusStats: IntArray,
    val bonusValues: DoubleArray,
    /** Son pouvoir (numéro dans [RpgPower]), ou -1 : seules les Légendaires et les Mythiques en ont un. */
    val power: Int = -1,
    /** Nombre de refontes déjà faites : chacune coûte plus cher que la précédente. */
    var rerolls: Int = 0,
    /** Le monde où elle est tombée : chaque monde a ses propres dessins de pièces, c'est lui qui dit lesquels. */
    val world: Int = 0,
    /** Favorite : jamais démontée ni fondue, jamais proposée (ni flèche, ni « Équiper le mieux ») ; elle reste au sac. */
    var favorite: Boolean = false,
) {

    /** Force de son pouvoir : 1 pour une Légendaire, 1,5 pour une Mythique. */
    fun powerStrength(): Double = if (power < 0) 0.0 else if (rarity == RpgRarity.MYTHIC) 1.5 else 1.0

    /** Sa stat de base, dans un emplacement forgé au niveau [forge] ; [at] : à un autre niveau (ce que donnerait une rune). */
    fun base(forge: Int = 0, at: Int = level): Double = RpgRules.itemBase(slot, at) * rarity.mult * (1.0 + RpgRules.FORGE_STEP * forge)

    /**
     * Son bonus secondaire [i], en points de pourcentage : la valeur tirée à sa chute ([bonusValues], celle d'une pièce
     * de l'étage 1) grandie selon son niveau ([RpgRules.affixScale]), arrondie au dixième : ce qui s'affiche est ce qui
     * compte. [at] : à un autre niveau.
     */
    fun affix(i: Int, at: Int = level): Double = Math.round(bonusValues[i] * RpgRules.affixScale(at) * 10.0) / 10.0

    fun bonus(stat: RpgStat): Double {
        var total = 0.0
        for (i in bonusStats.indices) if (bonusStats[i] == stat.ordinal) total += affix(i)
        return total
    }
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
    var critDamage = 2.0
    var lifesteal = 0.0
    var find = 0.0
    var gold = 0.0
    /**
     * La note d'ensemble : c'est elle qui dit si une pièce est « meilleure ». [combat] n'est que la force au
     * combat (dégâts, vie, défense) ; [power] y ajoute l'or, la trouvaille, le vol de vie et les pouvoirs.
     */
    var power = 0.0
    var combat = 0.0
    /** Pour les stats des deux héros réunis ([RpgRules.combine]) : la somme de leurs dégâts par seconde ; négatif pour un héros seul. */
    var dpsSum = -1.0
    /** Force de chaque pouvoir porté (0 : aucun), dans l'ordre de [RpgPower]. */
    val powers = DoubleArray(RpgPower.ALL.size)

    /** Force d'un pouvoir, en fraction : 0,2 pour 20 %. */
    fun power(p: RpgPower): Double = powers[p.ordinal] * p.value / 100.0

    /** Dégâts par seconde, critiques compris. */
    fun dps(): Double = if (dpsSum >= 0.0) dpsSum else attack * speed * (1.0 + crit * (critDamage - 1.0))
}

/**
 * Les succès : chacun suit un chiffre de la partie ([RpgEngine.featValue]) et a plusieurs paliers, [goals].
 * Un palier atteint se réclame une fois ; ce qu'il rapporte (des neutrinos du clicker) est fixé hors du moteur.
 * [RARITY] compte en raretés (2 : Rare … 5 : Mythique), [FORGE] en niveaux de forge de l'emplacement le plus forgé.
 */
enum class RpgFeat(vararg val goals: Int) {
    FLOOR(10, 25, 50, 75, 100, 125, 150, 200),
    WORLDS(2, 3, 4, 5, 6),
    LEVEL(10, 25, 50, 100, 150, 200, 300, 400),
    KILLS(100, 1_000, 10_000, 50_000, 200_000, 1_000_000),
    BOSSES(10, 50, 100, 250, 500, 1_000),
    RARITY(2, 3, 4, 5),
    FORGE(3, 5, 8, 10, 12, 15),
    FUSIONS(1, 5, 20, 50),
    ALLIES(1, 2, 3, 4, 5),
    PETS(1, 2, 3, 4, 5, 6);

    companion object { val ALL = entries.toTypedArray() }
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
    /**
     * L'étage en cours est un étage de zombies : un cimetière, neuf zombies puis leur chef, un meilleur butin. Il se
     * tire au sort à chaque nouvel étage ([RpgRules.ZOMBIE_CHANCE]) et se dissipe à la première défaite.
     */
    val zombies = BooleanArray(RpgWorld.ALL.size)
    var zombie: Boolean get() = zombies[world]; set(v) { zombies[world] = v }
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
     * Les héros sont deux, lui (0) et elle (1), chacun avec son équipement ; ils se battent côte à côte et
     * partagent une seule barre de vie. [lead] : celui que le joueur a choisi, qui marche devant.
     */
    val equipped = arrayOfNulls<RpgItem>(RpgSlot.ALL.size)
    val equippedHer = arrayOfNulls<RpgItem>(RpgSlot.ALL.size)
    var lead = 0
    /** L'habit de lui : 0 le chevalier à cape, 1 le chevalier du pack FreeKnight. On en change sur sa fiche. */
    var heroSkin = 0
    val bag = ArrayList<RpgItem>()
    /** Rareté jusqu'à laquelle le butin est démonté tout seul ; -1 : jamais. */
    var autoDismantle = -1
    var kills = 0L
    /**
     * Le bestiaire : combien de fois chaque monstre a été battu ([RpgRules.beast] donne son rang), et combien de
     * fois il portait une aura. Chaque palier atteint le rend un peu plus facile à battre, pour toujours.
     */
    val slain = LongArray(RpgRules.BEASTS)
    val auraSlain = LongArray(RpgRules.BEASTS)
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
    val chestLegend = IntArray(RpgSlot.ALL.size)
    var chests = 0L
    /** Secondes de jeu avant le prochain coffre baladeur (le mimic) : gardées d'une séance à l'autre. */
    var chestIn = RpgRules.MIMIC_FIRST
    /** Pour les succès : boss battus, fusions faites et plus belle rareté obtenue. */
    var bossKills = 0L
    var fusions = 0
    var bestRarity = 0
    /** Paliers déjà réclamés de chaque succès, dans l'ordre de [RpgFeat]. */
    val feats = IntArray(RpgFeat.ALL.size)
    /** Étages atteints pour la première fois dont la récompense n'a pas encore été versée ([RpgEngine.takeNewFloors]). */
    var newFloors = 0
    var nextId = 1L
    /** La plus récente pièce déjà vue dans le sac : celles d'après seules font clignoter la flèche de la bande. */
    var bagSeen = 0L
    var rng = 0x2545F4914F6CDD1DL
    /** Dernier instant où la partie a tourné (millisecondes d'horloge), 0 : jamais. */
    var lastSeen = 0L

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
    }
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
