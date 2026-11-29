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
     * de vie […] quitte à droper plus »). Ce qu'ils laissent est multiplié d'autant : or, minerai, chance de pièce,
     * boule à paysage. Comme la marche entre deux monstres ne s'allonge
     * pas, le butin par minute monte un peu ; les étages, eux, se montent un peu moins vite.
     */
    const val COMMON_HP = 2.0
    /**
     * L'étage bonus ([BONUS_ANY_FIGHT]) ne compte pas : son chef battu, le héros joue l'étage pour de bon, sans que le
     * compteur monte. Son chef laisse toujours une pièce (tirée comme celle d'un boss) ; il a [ZOMBIE_BOSS_HP] fois la
     * vie du boss de l'étage. Chaque étage a sa spécialité (29/11/2026, sa demande) : le cimetière les pierres runiques
     * ([YARD_RUNE] par zombie, toujours une belle chez le chef), la forêt des critters les parchemins ([WOODS_SCROLL] par
     * critter, [WOODS_CHIEF_SCROLL] chez le chef), le camp de la horde les pièces : [ZOMBIE_DROP] fois plus souvent, et une sur
     * [HORDE_AIM] dans le set que vise le camp ([hordeSet]), celle du chef toujours.
     *
     * Chance qu'un monstre ordinaire battu fasse paraître le portail d'un étage bonus (sa demande du 24/11/2026 : « après
     * tous les combats, en super rare ») : 0,1 % pour chacun des trois étages bonus, soit 0,3 % en tout. Depuis le
     * 27/11/2026 (lot 2 des découvertes), l'étage ne s'ouvre plus tout seul : le portail paraît au loin dans le décor,
     * défile avec lui pendant [PORTAL_WALKS] marches (environ une minute de jeu), et le joueur le touche pour y entrer,
     * comme le coffre du mimic. Pas touché, il s'en va, puis repasse après [PORTAL_BACK] marches (sa demande du
     * 28/11/2026 : on ne regarde pas toujours un jeu idle), et ainsi de suite jusqu'à ce qu'il soit touché.
     */
    const val BONUS_ANY_FIGHT = 0.003
    // Au loin, il défile au pas de son plan et traverse la bande en une douzaine de marches ; c'est la bande qui dit quand
    // il est sorti. [PORTAL_WALKS] n'est qu'une limite, au cas où personne ne la regarde.
    const val PORTAL_WALKS = 20f
    const val PORTAL_BACK = 2f
    const val ZOMBIE_DROP = 2.0
    const val YARD_RUNE = 0.03
    const val WOODS_SCROLL = 0.0006
    const val WOODS_CHIEF_SCROLL = 0.02
    const val HORDE_AIM = 0.5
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
     * dorée est rare). Un monstre à aura a [AURA_HP] fois plus de vie, et rapporte d'autant plus d'or : le temps
     * passé sur lui n'est pas perdu. En plus, selon sa couleur : [AURA_ORE] minerais, [AURA_DUST] poussières, ou une
     * pièce tirée comme celle d'un boss [AURA_LUCK] étages plus loin ([auraRarity]).
     */
    const val AURA_CHANCE = 0.05
    private val AURA_WEIGHT = doubleArrayOf(0.0, 3.0, 3.0, 1.0)
    const val AURA_HP = 2.5
    const val AURA_ORE = 8
    const val AURA_DUST = 6

    /** L'aura du prochain monstre ordinaire : le plus souvent aucune. */
    fun rollAura(s: RpgState): Int {
        if (s.random() >= AURA_CHANCE) return 0
        var pick = s.random() * AURA_WEIGHT.sum()
        for (i in AURA_WEIGHT.indices) {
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
     * la poussière et une pièce tirée comme celle d'un boss.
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

    // ── Boutique : les coffres ────────────────────────────────────────────────────────────────

    /**
     * Un coffre de la boutique coûte l'or de [CHEST_KILLS] monstres de l'étage le plus haut atteint. Il contient
     * [CHEST_LOT] fois sur cent un lot de ressources ([CHEST_ORE] minerais, [CHEST_DUST] poussières ou une pierre
     * runique ; [CHEST_BIG] fois sur cent le lot est triple), sinon une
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
    const val CHEST_EPIC = 10
    const val CHEST_LEGEND = 40
    const val CHEST_RAMP = 0.2

    /**
     * Un lot de ressources grandit avec la note de la sauvegarde, comme le prix du coffre : au pas de [haul]. [base] : le lot du tout début.
     */
    fun chestLot(s: RpgState, base: Int): Double = Math.rint(base * CHEST_LOT_SCALE * haul(saveNote(s).toInt()))
    const val CHEST_LOT_SCALE = 3.0

    /** La profondeur dont viennent les coffres : l'étage le plus haut atteint. */
    fun chestDepth(s: RpgState): Int = s.maxFloor

    /**
     * La note de la sauvegarde, en étages équivalents : l'étage le plus haut atteint, plus [NOTE_FORGE] par niveau de
     * forge. Elle grandit avec tout ce que le joueur a bâti, pas seulement avec sa profondeur : le prix d'un coffre la suit.
     */
    fun saveNote(s: RpgState): Double = s.maxFloor + NOTE_FORGE * s.forges.sum()
    const val NOTE_FORGE = 1.0

    /** Ce que coûte de viser : moins d'emplacements cochés dans l'antre, plus c'est cher ([CHEST_AIM_PRICE]). */
    fun aimFocus(s: RpgState): Double = CHEST_AIM_PRICE[s.chestAim.count { it }.coerceIn(1, CHEST_AIM_PRICE.size) - 1]

    /**
     * La forge de l'antre (29/11/2026, sa demande) : des éclats d'une rareté (un par pièce démontée) donnent une pièce
     * de la rareté au-dessus, à coup sûr, pour l'un des emplacements cochés. Son prix de base, pour 6 emplacements
     * cochés, est [FORGE_COST] (rang : la rareté forgée moins un) et suit [aimFocus] comme celui des coffres. Chaque
     * marche coûte plus que ce que le butin donne de lui-même en fin de partie (environ 2 Rares pour une Épique,
     * 17 Épiques pour une Légendaire, 9 Légendaires pour une Mythique) : la forge recycle et vise, elle ne va pas plus
     * vite. Depuis les Communes, une Mythique en demande environ 560 000.
     */
    val FORGE_COST = intArrayOf(10, 10, 15, 25, 15)
    fun forgePrice(s: RpgState, target: Int): Int = kotlin.math.ceil(FORGE_COST[target - 1] * aimFocus(s)).toInt().coerceAtLeast(1)
    /** Le prix le plus bas du façonnage de la rareté [target] (tous les emplacements cochés) : celui des conversions d'éclats. */
    fun forgeBestPrice(target: Int): Int = kotlin.math.ceil(FORGE_COST[target - 1] * CHEST_AIM_PRICE.min()).toInt().coerceAtLeast(1)

    /**
     * Le prix d'un coffre. Arrondi à deux chiffres : un prix rond se lit mieux. Il suit le nombre d'emplacements
     * cochés dans l'antre ([CHEST_AIM_PRICE], 25/11/2026, sa demande) : 6 cochés donnent le prix de base.
     */
    fun chestPrice(s: RpgState): Double {
        val raw = CHEST_KILLS * 4.0 * GOLD_GROWTH.pow(saveNote(s) - 1.0) * RpgFoe.SLIME.hp * aimFocus(s)
        var unit = 1.0
        while (raw / unit >= 100.0) unit *= 10.0
        return Math.round(raw / unit) * unit
    }

    /** Le poids de chaque rareté pour la pièce d'un coffre à l'emplacement [slot], garantie comprise (sans rien tirer). */
    private fun chestWeights(s: RpgState, slot: Int): DoubleArray {
        val epic = RpgRarity.EPIC.ordinal; val legend = RpgRarity.LEGENDARY.ordinal
        val floor = if (s.chestLegend[slot] >= CHEST_LEGEND - 1) legend else if (s.chestEpic[slot] >= CHEST_EPIC - 1) epic else 0
        val depth = luck(s)
        return DoubleArray(RpgRarity.ALL.size) { i -> if (i < floor) 0.0 else lootShare(depth, true, i) *
            (if (i >= legend) 1.0 + CHEST_RAMP * s.chestLegend[slot] else if (i >= epic) 1.0 + CHEST_RAMP * s.chestEpic[slot] else 1.0) }
    }

    /**
     * La chance de chaque rareté pour la pièce du prochain coffre, parmi les emplacements visés (tous si aucun) : les
     * couleurs des cartes de la roulette de l'antre suivent ces chances.
     */
    fun chestShares(s: RpgState): FloatArray {
        val aimed = RpgSlot.ALL.indices.filter { s.chestAim[it] }.ifEmpty { RpgSlot.ALL.indices.toList() }
        val out = FloatArray(RpgRarity.ALL.size)
        for (slot in aimed) {
            val w = chestWeights(s, slot)
            val total = w.sum()
            if (total > 0.0) for (i in w.indices) out[i] += (w[i] / total).toFloat()
        }
        return out
    }

    /** La rareté de la pièce d'un coffre pour l'emplacement [slot], garantie comprise ; les compteurs de l'emplacement suivent. */
    fun chestRarity(s: RpgState, slot: Int): RpgRarity {
        val top = RpgRarity.ALL.size - 1
        val epic = RpgRarity.EPIC.ordinal; val legend = RpgRarity.LEGENDARY.ordinal
        val w = chestWeights(s, slot)
        val floor = w.indexOfFirst { it > 0.0 }.coerceAtLeast(0)
        var pick = s.random() * w.sum()
        var rarity = floor
        for (i in 0..top) { pick -= w[i]; if (pick < 0.0) { rarity = i; break } }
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
     * Un boss en laisse une [RUNE_BOSS] fois sur cent, le mimic [RUNE_MIMIC] fois sur cent, un zombie [YARD_RUNE] fois
     * sur cent, le chef des zombies toujours ; un coffre de la boutique sans viser peut en contenir une (un lot sur
     * quatre). Leur rang se tire dans [RUNE_WEIGHT], ou dans [RUNE_RICH] pour le cimetière, le mimic et un gros lot de coffre.
     */
    val RUNE_LEVELS = intArrayOf(5, 10, 25, 50)
    const val RUNE_BOSS = 0.06
    const val RUNE_MIMIC = 0.15
    private val RUNE_WEIGHT = doubleArrayOf(60.0, 28.0, 10.0, 2.0)
    private val RUNE_RICH = doubleArrayOf(30.0, 38.0, 24.0, 8.0)

    /**
     * Les parchemins ([RpgEngine.useScroll]) montent le tirage d'un affixe dans sa fourchette. Très rares (26/11, sa
     * demande) : le mimic, [SCROLL_MIMIC] fois sur cent, les coffres de l'antre, [SCROLL_CHEST] fois sur cent, et la
     * forêt des critters ([WOODS_SCROLL], [WOODS_CHIEF_SCROLL]). Le 29/11/2026, toutes ces chances divisées par 50 (sa
     * remarque : « j'en ai plein dès le premier jour » ; le chef de la forêt en laissait toujours un, le mimic une fois
     * sur huit) : quelques-uns par semaine de jeu, plus une dizaine par jour.
     */
    const val SCROLL_MIMIC = 0.0024
    const val SCROLL_CHEST = 0.0005

    /**
     * Les décors ([RpgSkins]) se gagnent un par un en secouant une boule à paysage dans l'antre ; la boule, très rare,
     * peut tomber de n'importe quel monstre : [GLOBE_CHANCE] pour un monstre ordinaire, [GLOBE_BOSS] pour un boss (avec
     * l'absence, environ 12 000 monstres par jour, dont un dixième de boss : à peu près trois boules par jour, un bon
     * mois pour tout gagner). Elle ne tombe plus quand les boules gardées suffisent pour tous les décors qui restent.
     * Dans le roulement, la bande garde un décor au moins [RpgState.skinMinutes] minutes (au choix dans les options,
     * parmi [SKIN_MINUTES] ; 20 au départ), puis passe au suivant au monstre battu d'après.
     */
    const val GLOBE_CHANCE = COMMON_HP / 8000.0
    const val GLOBE_BOSS = 1.0 / 800.0
    val SKIN_MINUTES = intArrayOf(20, 40, 60, 90, 120)
    /** Dans [RpgState.skinNow] et le roulement : le décor du départ (celui du monde, une prairie). */
    const val SKIN_WORLD = "-"

    /** Les décors pas encore gagnés : ce que les boules à paysage peuvent encore donner. */
    fun skinsLeft(s: RpgState): Int = RpgSkins.KEYS.count { it !in s.skins }

    /** La clé du décor que montre la bande, ou null pour celui du départ. Rien n'est fabriqué : appelé à chaque image. */
    fun skinShown(s: RpgState): String? = s.skinNow.takeIf { it != SKIN_WORLD && it in s.skins }

    /** La rareté dont une pierre prend la couleur (cadre, éclat) : Peu commune pour la première, Légendaire pour la dernière. */
    fun runeRarity(rune: Int): Int = rune + 1

    /** Le rang d'une pierre qui tombe. */
    fun rollRune(s: RpgState, rich: Boolean): Int {
        val weights = if (rich) RUNE_RICH else RUNE_WEIGHT
        var pick = s.random() * weights.sum()
        for (i in weights.indices) { pick -= weights[i]; if (pick < 0.0) return i }
        return 0
    }

    /** Le plus haut étage atteint : aucune pièce n'est gravée plus haut. */
    fun runeCap(s: RpgState): Int = s.maxFloor

    /** Le niveau où une pierre de rang [rune] porterait [item] : jamais plus bas qu'avant, jamais plus haut que [runeCap]. */
    fun engraved(s: RpgState, item: RpgItem, rune: Int): Int = max(item.level, min(runeCap(s), item.level + RUNE_LEVELS[rune]))

    // ── Boss ──────────────────────────────────────────────────────────────────────────────────

    /**
     * Les boss du monde tiennent deux places : elles se relaient tous les [BOSS_SPAN] étages (la première garde les étages 1 à 10, la
     * second 11 à 20, le premier 21 à 30…).
     */
    const val BOSS_SPAN = 10

    /** Vrai si le boss de l'étage [floor] tient la seconde place des boss. */
    fun secondBoss(floor: Int): Boolean = (floor - 1) / BOSS_SPAN % 2 == 1

    // ── Dessins des pièces, sac ───────────────────────────────────────────────────────────────

    /**
     * La part du catalogue où une pièce prend son dessin (rang dans [RpgWorld]) : une des six, au hasard. Depuis le
     * 27/11/2026 (un seul monde : « on a tout direct ») tous les dessins tombent dès l'étage 1 ; la part ne sert plus
     * qu'à ranger le dessin (son pouvoir, sa case d'album).
     */
    fun designWorld(s: RpgState): Int = s.randomInt(RpgWorld.ALL.size)

    /**
     * Le sac : [BAG_BASE] places au début, [BAG_STEP] de plus tous les [BAG_EVERY] étages atteints, [BAG_STEPS]
     * fois au plus. Plein, il démonte tout seul la pièce de plus basse note à chaque nouvelle pièce.
     */
    const val BAG_EVERY = 100
    const val BAG_BASE = 50
    const val BAG_STEP = 40
    const val BAG_STEPS = 5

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
    /**
     * Les nouveaux venus de son tri du 27/11/2026 (`tools/pixel/convertir_nouveaux_ennemis.py`), rangés comme un
     * septième monde d'envahisseurs ([NEWCOMER_WORLD]) : le squelette (place 0), les cinq Elementals (premier boss, place
     * 4), le roi liche en quatre couleurs (second boss, place 5). Un rang chacun, à la suite : rien ne bouge.
     */
    val NEWCOMERS = HORDE_CHIEF + 1
    val NEWCOMER_PLACES = intArrayOf(0, 4, 5)
    const val NEWCOMER_WORLD = 6
    /** Les mondes de monstres : les six anciens et celui des nouveaux venus. */
    val FOE_WORLDS = RpgWorld.ALL.size + 1
    /** Tous les monstres du bestiaire. */
    val BEASTS = NEWCOMERS + NEWCOMER_PLACES.size
    /**
     * Les paliers d'un monstre, un album seulement (le bonus de dégâts est retiré depuis le 27/11/2026) :
     * [BEAST_GOAL] fois battu, puis dix fois plus à chaque palier, sans fin ([BEAST_BOSS_GOAL] pour un boss ou le
     * mimic, qu'on croise bien moins).
     */
    const val BEAST_GOAL = 100L
    const val BEAST_BOSS_GOAL = 10L

    /**
     * Le rang, dans le bestiaire, du monstre que l'étage [floor] met à la vague [wave] sans les découvertes : un monstre
     * du premier monde, ou d'un étage bonus. En jeu, le dessin découvert de la même place le remplace ([RpgFinds.pool]).
     */
    fun beast(floor: Int, wave: Int, zombie: Boolean, critter: Boolean = false, horde: Boolean = false): Int {
        val boss = wave >= WAVES
        if (zombie && horde) return if (boss) HORDE_CHIEF else HORDE + hordeKind(floor, wave)
        if (zombie && critter) return if (boss) CRITTER_CHIEF else CRITTER + critterKind(floor, wave)
        if (zombie) return RpgWorld.ALL.size * WORLD_BEASTS + if (boss) ZOMBIE_KINDS else zombieKind(floor, wave)
        if (boss) return if (secondBoss(floor)) 5 else 4
        val c = foeAt(floor, wave).common
        return if (c < 4) c else EXTRA + c - 4
    }

    fun beastBoss(beast: Int): Boolean = when {
        beast >= NEWCOMERS -> beastPlace(beast) >= 4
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
        intArrayOf(1, 1, 1, 1, 1, 1, 1, 2),  // les Enfers : la succube ailée debout ou en vol
        intArrayOf(1, 0, 0, 0, 5, 4, 0, 0))  // les nouveaux venus : le squelette, les cinq Elementals, la liche en quatre couleurs

    /** La place d'écriture des dessins d'un monstre dans [RpgState.slainAlt] : de quoi en ajouter sans rien décaler. */
    const val ALT_STRIDE = 7

    /** La place du monstre [beast] dans son monde (0 à 7, l'ordre de [DRAWINGS]), ou -1 hors des mondes. */
    fun beastPlace(beast: Int): Int = when {
        beast >= NEWCOMERS -> NEWCOMER_PLACES[beast - NEWCOMERS]
        beast < RpgWorld.ALL.size * WORLD_BEASTS -> beast % WORLD_BEASTS
        beast in EXTRA until CRITTER -> 6 + (beast - EXTRA) % 2
        else -> -1
    }

    /** Le monde du monstre [beast], ou -1 hors des mondes (zombies, critters, horde, mimic). */
    fun beastWorld(beast: Int): Int = when {
        beast >= NEWCOMERS -> NEWCOMER_WORLD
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
     * suit l'endurance d'un mannequin ([dummyDps], [dummyGuard]), un héros habillé de pièces de cet étage. Depuis le
     * 27/11/2026 rien d'autre que l'équipement ne rend le héros plus fort (plus de niveaux, de collections ni de
     * bestiaire) : le joueur se mesure au mannequin. Les compagnons revenus le soir même ajoutent leur force, et les
     * monstres prennent la même part de vie en plus ([RpgPals.ramp]) : le compte reste juste. [foeOver] garde un
     * petit écart qui grandit avec l'étage ([FOE_GAP], [FOE_OVER]) : ce sont la rareté, les bons tirages, la forge,
     * les pierres runiques et les touchers du joueur qui le comblent. Réglé au banc.
     *
     * [FOE_OVER] : 1,0005 jusqu'au 28/11/2026, 1,0015 avec la forge qui se cumule ([forgeGain]) et le boss rééquilibré
     * ([RpgFoe.KING]) : la première semaine garde son rythme, la suite n'a plus de paliers de plusieurs semaines.
     */
    const val FOE_GAP = 50.0
    const val FOE_OVER = 1.0015
    fun foeOver(depth: Int): Double = (1.0 + (depth - 1) / FOE_GAP) * FOE_OVER.pow(depth - 1)
    /** La stat de base d'une pièce, par étage, et ses affixes en points ([affixGrowth]). */
    const val ITEM_GROWTH = 1.0066
    /** L'or suit le prix de la forge. */
    const val GOLD_GROWTH = 1.01

    /**
     * Tout monte avec la partie (27/11/2026, sa demande) : le minerai et la poussière, gagnés comme dépensés, grandissent
     * à l'étage au pas de l'or ([GOLD_GROWTH]). Combien de fois ceux de l'étage 1 valent ceux de l'étage [depth].
     */
    fun haul(depth: Int): Double = GOLD_GROWTH.pow(max(depth, 1) - 1)
    /** [base] minerais ou poussières de l'étage 1, à l'étage [depth] (jamais moins de 1, sauf pour rien), arrondis. */
    fun hauled(base: Int, depth: Int): Double = if (base <= 0) 0.0 else max(1.0, Math.rint(base * haul(depth)))

    /**
     * Ce que pèsent, dans la note d'ensemble du héros ([RpgStats.power]), les stats qui ne sont pas dans la force
     * de combat : l'or et la trouvaille (exposant) et le vol de vie (exposant). Les pouvoirs n'y comptent pas.
     */
    const val SCORE_ECONOMY = 0.0625
    const val SCORE_LIFESTEAL = 1.5

    const val HERO_HP = 80.0
    const val HERO_ATK = 8.0
    /** La vie de base des monstres (boss, aura et mimic compris) : 28, puis × 1,5 le 23/11/2026 (sa demande). */
    const val FOE_HP = 42.0
    const val FOE_ATK = 7.0
    /** Les points de défense qui valent une vie de plus à l'étage 1 ([defScale]). */
    const val DEF_SCALE = 10.0

    /** Marche entre deux monstres, en secondes ; le héros y reprend [WALK_HEAL] de sa vie. */
    const val WALK_TIME = 1.1f
    const val WALK_HEAL = 0.25
    /**
     * Un toucher sur la bande : un coup en plus, qui vaut [TAP_SHARE] de l'attaque du héros, plus ses points de
     * toucher ([RpgAffix.TAP_POINTS]), le tout grandi de ses pour cent de toucher ([RpgAffix.TAP]). Faible au départ
     * (27/11/2026, sa demande : « on va les réduire de base, pour que le bonus qui le boost soit bien ») : seuls
     * [TAP_RATE] touchers par seconde comptent, chaque ligne de cadence ([RpgAffix.TAP_RATE]) en ajoute, jusqu'à
     * [TAP_RATE_MAX], ce qu'aucun doigt ne dépasse.
     */
    const val TAP_SHARE = 0.15
    const val TAP_RATE = 3.0
    /**
     * Les couleurs des coups au toucher (RpgTapColors) : le blanc au départ, les [TAP_COLORS] - 1 autres à trouver.
     * Chaque toucher qui frappe (pas ceux au-delà de la cadence, ni hors combat) a [TAP_COLOR_CHANCE] d'en donner une
     * nouvelle, cochée tout de suite (28/11/2026, sa demande). 64 couleurs depuis le 29/11/2026 : une par bit d'un Long ;
     * une chance sur 5 000 depuis le même jour (une sur 1 000, c'était trop facile).
     */
    const val TAP_COLORS = 64
    const val TAP_COLOR_CHANCE = 1.0 / 5000
    /** Les formes de l'effet des coups au toucher (RpgTapShapes) : l'éclat au départ, les autres une chance sur 10 000 par toucher. */
    const val TAP_SHAPES = 35
    const val TAP_SHAPE_CHANCE = 1.0 / 10000
    const val TAP_RATE_MAX = 16.0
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
    /** Chance qu'un monstre ordinaire laisse un minerai ; un boss en donne toujours [BOSS_ORE]. */
    const val ORE_CHANCE = 0.35 * COMMON_HP
    const val BOSS_ORE = 5
    /**
     * La forge appartient à l'emplacement : elle reste quand le héros change de pièce, et vaut pour toute la partie.
     * [FORGE_STEP] de la stat de base par niveau, cumulés ([forgeGain]), sans plafond. Elle ne coûte que du minerai (27/11/2026, sa demande :
     * « que l'on continue de farmer doucement ») : c'est elle qui fait encore monter un héros tout en Mythique bien tiré,
     * quand plus aucune pièce ne peut le renforcer. Le premier niveau coûte [FORGE_ORE], chaque niveau [FORGE_GROWTH]
     * fois le précédent (27/11/2026, sa demande : « TOUT doit monter avec la partie ») : le minerai montant de
     * [GOLD_GROWTH] par étage ([haul]), la forge suit la progression ; bloqué à un étage, elle cale avec lui.
     */
    const val FORGE_STEP = 0.02

    /**
     * Par combien la forge de niveau [forge] multiplie la stat de base : [FORGE_STEP] de plus à chaque niveau, cumulés
     * (28/11/2026 ; avant, ajoutés : le niveau 80 ne valait plus que 0,6 % de plus, et un héros bloqué ne remontait plus).
     */
    fun forgeGain(forge: Double): Double = (1.0 + FORGE_STEP).pow(forge)
    fun forgeGain(forge: Int): Double = forgeGain(forge.toDouble())
    const val FORGE_ORE = 200.0
    const val FORGE_GROWTH = 1.07
    /** Jusqu'à ce niveau la forge réussit toujours. */
    const val FORGE_SAFE = 5
    const val PITY_STEP = 10

    const val OFFLINE_CAP = 12 * 3600L
    const val OFFLINE_RATE = 0.6
    /** En dessous, pas de résumé au retour. */
    const val OFFLINE_REPORT = 60L

    /** Les rôles des neuf premières vagues ([RpgFoe.COMMON]) ; 4 et 5 ont les chiffres de 0 et 1 (six monstres, même équilibre). */
    private val PATTERN = intArrayOf(0, 4, 1, 0, 3, 2, 5, 3, 2)

    fun itemBase(slot: RpgSlot, level: Int): Double = slot.base * ITEM_GROWTH.pow(level - 1)

    // ── La note des pièces ────────────────────────────────────────────────────────────────────

    /**
     * La note d'une pièce (27/11/2026, sa demande : « ça ne prend pas en compte la fourchette ») : fixe, elle ne dépend
     * que de la pièce, jamais de ce que porte le héros, si bien qu'elle se lit et se compare d'un coup d'œil. C'est la
     * force de son étage ([ITEM_GROWTH], comme sa stat de base) multipliée par ce qu'elle porte, compté en lignes :
     * sa stat de base vaut [NOTE_BASE] lignes à la rareté Commune et grandit avec la rareté ([RpgRarity.mult]) ; chaque
     * ligne compte selon sa place dans la fourchette (1 au maximum, [RpgAffix.low] / [RpgAffix.high] au minimum),
     * multipliée par son poids ([RpgAffix.weight] : une demi-ligne pour la trouvaille, l'or et le minerai). Les
     * pouvoirs n'y entrent pas (sa demande du 24/11/2026). [level] : à un autre niveau (le potentiel des runes).
     */
    fun note(item: RpgItem, level: Int = item.level): Double {
        var lines = NOTE_BASE * item.rarity.mult
        for (i in item.bonusStats.indices) {
            val kind = item.kind(i)
            lines += kind.weight * item.bonusValues[i] / kind.high
        }
        return NOTE_SCALE * ITEM_GROWTH.pow(level - 1) * lines
    }
    const val NOTE_BASE = 4.0
    const val NOTE_SCALE = 10.0

    /** La note telle que la fiche la montre, arrondie à l'unité : c'est elle qui compare deux pièces. */
    fun shownNote(item: RpgItem): Long = Math.round(note(item))

    /** La stat qui sert de référence à un affixe en points, à l'étage 1 : 1 % de ligne en points vaut 1 % de cela. */
    fun flatRef(stat: RpgStat): Double = when (stat) {
        RpgStat.ATTACK -> 3.5
        RpgStat.HEALTH -> 40.0
        else -> 2.5
    }

    /**
     * Par quoi se multiplie la valeur tirée d'un affixe [kind] sur une pièce de niveau [level]. Depuis le 27/11/2026 un
     * pourcentage ne grandit plus avec le niveau de la pièce (« +5 % d'attaque » vaut pareil à tous les étages ; avant,
     * il prenait × 6 à l'étage 600 et les points valaient deux fois plus qu'un pourcentage au début, deux fois moins à
     * la fin) : seuls la stat de base et les points suivent l'étage, comme une pierre runique.
     */
    fun affixGrowth(kind: RpgAffix, level: Int): Double =
        if (kind.flat) flatRef(kind.stat ?: RpgStat.ATTACK) * ITEM_GROWTH.pow(level - 1) / 100.0 else 1.0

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
     * étages). Mêmes formules que [fighter] : si le butin change, les monstres suivent.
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
    const val DUMMY_FORGE = 12.0
    const val DUMMY_FORGE_EVERY = 40.0
    private val DUMMY_ATK = RpgSlot.ALL.filter { it.stat == RpgStat.ATTACK }.sumOf { it.base }
    private val DUMMY_HP = RpgSlot.ALL.filter { it.stat == RpgStat.HEALTH }.sumOf { it.base }
    private val DUMMY_DEF = RpgSlot.ALL.filter { it.stat == RpgStat.DEFENSE }.sumOf { it.base }
    /** Les sortes d'affixes utiles au combat (six en pourcentage, trois en points) : ce sont celles qu'il garde. */
    private val DUMMY_KINDS = 9.0
    /** Le tirage moyen de [kind] dans la rareté qu'il porte à l'étage [depth] : le milieu de sa fenêtre de tirage ([RpgRarity.rollLow]). */
    private fun mid(kind: RpgAffix, depth: Int): Double =
        kind.low + (kind.high - kind.low) * between(dummyRarity(depth)) { (it.rollLow + it.rollHigh) / 2.0 }

    /** Par combien se multiplie la stat de base de ses pièces : rareté, forge, étage. */
    private fun dummyGear(depth: Int): Double {
        val t = min(1.0, (depth - 1.0) / DUMMY_FULL)
        val rarity = between(dummyRarity(depth)) { it.mult }
        val forge = forgeGain(DUMMY_FORGE * t + depth / DUMMY_FORGE_EVERY)
        return rarity * forge * ITEM_GROWTH.pow(depth - 1)
    }
    /** Combien il porte d'affixes de chaque sorte utile au combat ([DUMMY_KINDS]) : un joueur attentif garde et refond pour elles. */
    private fun dummyCount(depth: Int): Double {
        val bonuses = between(dummyRarity(depth)) { it.bonuses.toDouble() }
        return (RpgSlot.ALL.size * bonuses + RpgSlot.ALL.sumOf { it.extra }) * DUMMY_USEFUL / DUMMY_KINDS
    }
    /** Ses bonus en pourcentage de chaque sorte, en fraction, par point de pourcentage tiré. */
    private fun dummyAffix(depth: Int): Double = dummyCount(depth) / 100.0
    /** Ce que ses affixes en points de la sorte [kind] lui ajoutent. */
    private fun dummyFlat(depth: Int, kind: RpgAffix): Double =
        dummyCount(depth) * mid(kind, depth) * affixGrowth(kind, depth)

    /** Les dégâts par seconde du mannequin de l'étage [depth]. */
    fun dummyDps(depth: Int): Double {
        val gear = dummyGear(depth); val a = dummyAffix(depth)
        val crit = 0.05 + soft(a * mid(RpgAffix.CRIT, depth), CRIT_SOFT)
        return (HERO_ATK + DUMMY_ATK * gear + dummyFlat(depth, RpgAffix.ATTACK_POINTS)) * (1.0 + a * mid(RpgAffix.ATTACK, depth)) * (1.0 + a * mid(RpgAffix.SPEED, depth)) *
            (1.0 + crit * (CRIT_BASE - 1.0 + a * mid(RpgAffix.CRIT_DAMAGE, depth)))
    }

    /** Son endurance : sa vie, comptée avec ce que sa défense lui épargne. */
    fun dummyGuard(depth: Int): Double {
        val gear = dummyGear(depth); val a = dummyAffix(depth)
        return (HERO_HP + DUMMY_HP * gear + dummyFlat(depth, RpgAffix.HEALTH_POINTS)) * (1.0 + a * mid(RpgAffix.HEALTH, depth)) *
            (1.0 + (DUMMY_DEF * gear + dummyFlat(depth, RpgAffix.DEFENSE_POINTS)) * (1.0 + a * mid(RpgAffix.DEFENSE, depth)) / defScale(depth))
    }

    private val DUMMY_DPS_1 = dummyDps(1)
    private val DUMMY_GUARD_1 = dummyGuard(1)

    /** La vie d'un monstre ; les fourchettes des compagnons la rehaussent peu à peu ([RpgPals.ramp]). */
    fun foeHp(floor: Int, wave: Int, foe: RpgFoe): Double =
        FOE_HP * dummyDps(floor) / DUMMY_DPS_1 * foeOver(floor) * foe.hp * (1.0 + WAVE_RISE * (wave - 1) / (WAVES - 1)) *
            RpgPals.ramp(floor) * if (foe.boss) earlyBoss(floor) else COMMON_HP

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
     * Dégâts reçus : chaque tranche de [defScale] points de défense vaut une vie de plus (à l'étage 1, 10 points :
     * moitié moins de dégâts, 20 : trois fois moins…).
     */
    fun damageTaken(attack: Double, defense: Double, floor: Int): Double = attack / (1.0 + defense / defScale(floor))

    /**
     * Les points de défense qui valent une vie de plus à l'étage [floor] (27/11/2026) : ils suivent la défense des pièces
     * de l'étage ([ITEM_GROWTH]), si bien qu'un pour cent de défense compte autant au début qu'à l'étage 600 (avant,
     * avec une échelle fixe, il ne valait presque rien au début).
     */
    fun defScale(floor: Int): Double = DEF_SCALE * ITEM_GROWTH.pow(floor - 1)

    /** L'or dépend de l'étage. */
    fun goldFor(depth: Int, foe: RpgFoe): Double = 4.0 * GOLD_GROWTH.pow(depth - 1) * if (foe.boss) 8.0 else foe.hp * COMMON_HP

    /**
     * Les stats du héros, d'après son équipement : celles que montre la fiche. [with] remplace la pièce portée au même
     * emplacement (pour comparer) ; la forge étant celle de l'emplacement, les deux pièces sont comparées à forge égale.
     */
    fun stats(s: RpgState, out: RpgStats, with: RpgItem? = null): RpgStats = fighter(s, out, with)

    /** La note d'ensemble de [out] : le combat, puis ce qui ne se voit pas dans un combat mais fait avancer la partie. */
    private fun score(out: RpgStats, floor: Int): RpgStats {
        out.combat = sqrt(out.dps() * out.hp * (1.0 + out.defense / defScale(floor)))
        // Les pouvoirs des pièces n'y entrent pas : ils ne se comparent pas à des stats (sa demande du 24/11/2026).
        out.fight = out.combat * (1.0 + out.lifesteal).pow(SCORE_LIFESTEAL)
        out.power = out.fight * ((1.0 + out.gold) * (1.0 + out.find) * (1.0 + out.ore) * (1.0 + out.tap)).pow(SCORE_ECONOMY)
        return out
    }

    /** Les stats du héros : rien d'autre que son équipement et la forge de ses emplacements (27/11/2026). */
    fun fighter(s: RpgState, out: RpgStats, with: RpgItem? = null): RpgStats {
        val gear = s.equipped
        var hp = HERO_HP; var atk = HERO_ATK; var def = 0.0
        var pAtk = 0.0; var pHp = 0.0; var pDef = 0.0; var pSpeed = 0.0; var pCrit = 0.0
        var pCritDamage = 0.0; var pSteal = 0.0; var pFind = 0.0; var pGold = 0.0; var pTap = 0.0; var pOre = 0.0
        var tapPoints = 0.0; var tapRate = TAP_RATE
        java.util.Arrays.fill(out.powers, 0.0)
        for (slot in RpgSlot.ALL) {
            val item = (if (with != null && with.slot == slot) with else gear[slot.ordinal]) ?: continue
            // Un pouvoir ne compte qu'une fois, quel que soit le nombre de pièces qui le portent : la plus forte
            // (affixe de pouvoir compris) compte.
            val strength = 1.0 + item.powerBoost()
            if (item.power >= 0) out.powers[item.power] = max(out.powers[item.power], strength)
            if (item.power2 >= 0) out.powers[item.power2] = max(out.powers[item.power2], strength)
            val base = item.base(s.forges[slot.ordinal])
            when (slot.stat) {
                RpgStat.ATTACK -> atk += base
                RpgStat.HEALTH -> hp += base
                else -> def += base
            }
            for (i in item.bonusStats.indices) {
                val v = item.affix(i)
                when (item.kind(i)) {
                    RpgAffix.ATTACK -> pAtk += v; RpgAffix.HEALTH -> pHp += v; RpgAffix.DEFENSE -> pDef += v
                    RpgAffix.SPEED -> pSpeed += v; RpgAffix.CRIT -> pCrit += v; RpgAffix.CRIT_DAMAGE -> pCritDamage += v
                    RpgAffix.LIFESTEAL -> pSteal += v; RpgAffix.FIND -> pFind += v; RpgAffix.GOLD -> pGold += v
                    // Les points s'ajoutent à la stat de base, avant les pourcentages.
                    RpgAffix.ATTACK_POINTS -> atk += v; RpgAffix.HEALTH_POINTS -> hp += v; RpgAffix.DEFENSE_POINTS -> def += v
                    RpgAffix.TAP -> pTap += v; RpgAffix.ORE -> pOre += v
                    RpgAffix.TAP_POINTS -> tapPoints += v; RpgAffix.TAP_RATE -> tapRate += v
                    RpgAffix.POWER -> {}
                }
            }
        }
        // Les sets complets : un petit bonus de stat, ou un sort (que le combat lance, [RpgEngine]).
        out.spellCount = 0
        activeSets(s, with) { k ->
            val affix = RpgSets.ALL[k].affix
            if (affix == null) { out.spells[out.spellCount++] = k; return@activeSets }
            val v = RpgSets.value(affix)
            when (affix) {
                RpgAffix.ATTACK -> pAtk += v; RpgAffix.HEALTH -> pHp += v; RpgAffix.DEFENSE -> pDef += v
                RpgAffix.SPEED -> pSpeed += v; RpgAffix.CRIT -> pCrit += v; RpgAffix.CRIT_DAMAGE -> pCritDamage += v
                RpgAffix.LIFESTEAL -> pSteal += v; RpgAffix.FIND -> pFind += v; RpgAffix.GOLD -> pGold += v
                RpgAffix.TAP -> pTap += v; RpgAffix.ORE -> pOre += v; RpgAffix.TAP_RATE -> tapRate += v
                else -> {}
            }
        }
        out.hp = hp * (1.0 + pHp / 100.0)
        out.attack = atk * (1.0 + pAtk / 100.0)
        out.defense = def * (1.0 + pDef / 100.0)
        out.speed = 1.0 + pSpeed / 100.0
        // Pas de mur : la chance de critique et le vol de vie montent toujours, de moins en moins vite
        // (jamais au-delà de 5 % + [CRIT_SOFT], de [STEAL_SOFT]). Ce qui s'affiche est ce qui compte.
        out.crit = 0.05 + soft(pCrit / 100.0 + out.power(RpgPower.FORESIGHT), CRIT_SOFT)
        out.critDamage = CRIT_BASE + pCritDamage / 100.0
        out.lifesteal = soft(pSteal / 100.0, STEAL_SOFT)
        // Le chat et le renard (compagnons) : leur part de trouvaille et d'or.
        if (RpgPals.has(s, RpgPalPerk.FIND)) pFind += RpgPals.CAT_FIND
        if (RpgPals.has(s, RpgPalPerk.GOLD)) pGold += RpgPals.FOX_GOLD
        out.find = pFind / 100.0
        out.gold = pGold / 100.0
        out.tap = pTap / 100.0
        out.ore = pOre / 100.0
        out.tapPoints = tapPoints
        out.tapRate = min(tapRate, TAP_RATE_MAX)
        return score(out, s.floor)
    }

    /** Ce qui compose une stat de la fiche, pour sa bulle : le héros seul, la stat de base des pièces, leurs bonus en points, et en pour cent (somme brute). */
    class StatParts { var hero = 0.0; var gear = 0.0; var points = 0.0; var percent = 0.0 }

    /**
     * Le détail d'une stat d'après ce que porte le héros (les mêmes comptes que [fighter]) : [stat] la stat de base des
     * pièces qui compte (attaque, vie ou défense ; null : aucune), [points] et [percent] les bonus qui s'y ajoutent.
     */
    fun statParts(s: RpgState, stat: RpgStat?, points: RpgAffix?, percent: RpgAffix?): StatParts {
        val out = StatParts()
        out.hero = when (stat) { RpgStat.ATTACK -> HERO_ATK; RpgStat.HEALTH -> HERO_HP; else -> 0.0 }
        for (slot in RpgSlot.ALL) {
            val item = s.equipped[slot.ordinal] ?: continue
            if (stat != null && (slot.stat == stat || stat == RpgStat.DEFENSE && slot.stat != RpgStat.ATTACK && slot.stat != RpgStat.HEALTH))
                out.gear += item.base(s.forges[slot.ordinal])
            for (i in item.bonusStats.indices) {
                val kind = item.kind(i)
                if (kind == points) out.points += item.affix(i)
                if (kind == percent) out.percent += item.affix(i)
            }
        }
        // Le bonus des sets complets compte avec ceux des pièces.
        activeSets(s) { k ->
            val affix = RpgSets.ALL[k].affix ?: return@activeSets
            if (affix == percent) out.percent += RpgSets.value(affix)
            if (affix == points) out.points += RpgSets.value(affix)
        }
        return out
    }

    /** La pièce que porte le héros à l'emplacement [slot], ou [with] s'il va là. */
    private fun worn(s: RpgState, slot: RpgSlot, with: RpgItem?): RpgItem? =
        if (with != null && with.slot == slot) with else s.equipped[slot.ordinal]

    /** Combien de pièces du set [set] porte le héros ([with] à la place de celle de son emplacement). */
    fun setCount(s: RpgState, set: Int, with: RpgItem? = null): Int {
        if (set < 0) return 0
        var n = 0
        for (slot in RpgSlot.ALL) if (worn(s, slot, with)?.set == set) n++
        return n
    }

    /** Chaque set dont le héros porte assez de pièces ([RpgSet.need]), une fois. */
    inline fun activeSets(s: RpgState, with: RpgItem? = null, each: (Int) -> Unit) {
        for (slot in RpgSlot.ALL) {
            val k = (if (with != null && with.slot == slot) with else s.equipped[slot.ordinal])?.set ?: continue
            if (k < 0 || firstOf(s, slot, k, with) != slot || setCount(s, k, with) < RpgSets.ALL[k].need) continue
            each(k)
        }
    }

    /** Le premier emplacement où le héros porte une pièce du set [set] (pour ne compter un set qu'une fois). */
    fun firstOf(s: RpgState, until: RpgSlot, set: Int, with: RpgItem?): RpgSlot? {
        for (slot in RpgSlot.ALL) {
            if (worn(s, slot, with)?.set == set) return slot
            if (slot == until) break
        }
        return null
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
                 rarity: RpgRarity = rollRarity(s, luck(s), boss, find), world: Int = designWorld(s),
                 catalog: RpgCatalog = RpgCatalog.Plain, aim: Int = -1): RpgItem {
        // Un set visé ([hordeSet]) : un de ses dessins, plutôt dans un emplacement où le héros n'en porte pas encore.
        val target = if (aim >= 0) aimDesign(s, aim, catalog) else null
        val slot = target?.slot ?: slot
        val world = target?.world ?: world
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
            values[i] = rollBonus(s, RpgAffix.ALL[pick], rarity)
        }
        if (boosted) { stats[n] = RpgAffix.POWER.ordinal; values[n] = rollBonus(s, RpgAffix.POWER, rarity) }
        val model = ((floor - 1) / 30 + rarity.ordinal / 2).coerceIn(0, MODELS - 1)
        val id = if (target != null) aimId(s, target, catalog) else s.nextId++
        val item = RpgItem(id, slot, rarity, floor, model, stats, values, world = world)
        // Son élément et son pouvoir sont ceux de son dessin.
        item.element = catalog.element(item)
        item.set = catalog.set(item)
        if (rarity.ordinal >= RpgRarity.LEGENDARY.ordinal) {
            // Le nom du dessin dit parfois lequel (la lame de Thor foudroie) ; sinon le dessin en reçoit un pour de bon.
            item.power = legendPower(slot, world, catalog.skin(item), item.element, catalog.power(item))
            if (rarity == RpgRarity.MYTHIC) item.power2 = rollPower(s, slot, item.element, item.power)
        }
        return item
    }

    /**
     * Le set que vise le camp de la horde : celui dont le héros porte le plus de pièces sans avoir encore son bonus ;
     * sinon celui dont il porte le plus de pièces ; sinon un set de ses favorites, au hasard ; sinon -1 (rien de visé).
     */
    fun hordeSet(s: RpgState): Int {
        val worn = HashMap<Int, Int>()
        for (item in s.equipped) { val k = item?.set ?: continue; if (k >= 0) worn[k] = (worn[k] ?: 0) + 1 }
        val short = worn.filter { it.value < RpgSets.ALL[it.key].need }
        (short.ifEmpty { worn }).maxByOrNull { it.value }?.let { return it.key }
        val liked = s.bag.filter { it.favorite && it.set >= 0 }.map { it.set }.distinct()
        return if (liked.isEmpty()) -1 else liked[s.randomInt(liked.size)]
    }

    private class Design(val slot: RpgSlot, val world: Int, val skin: Int)

    /** Un dessin du set [set], tiré au hasard, d'abord parmi les emplacements où le héros n'en porte pas ; null s'il n'y en a aucun. */
    private fun aimDesign(s: RpgState, set: Int, catalog: RpgCatalog): Design? {
        val all = ArrayList<Design>()
        for (slot in RpgSlot.ALL) for (world in RpgWorld.ALL.indices)
            for (skin in 0 until catalog.size(slot, world))
                if (catalog.designSet(slot, world, skin) == set) all += Design(slot, world, skin)
        val missing = all.filter { s.equipped[it.slot.ordinal]?.set != set }
        val pool = missing.ifEmpty { all }
        return if (pool.isEmpty()) null else pool[s.randomInt(pool.size)]
    }

    /**
     * Le dessin d'une pièce vient de son identifiant ([RpgCatalog.skin]) : le premier identifiant libre qui donne le
     * dessin [d] (les identifiants sautés ne servent à rien d'autre).
     */
    private fun aimId(s: RpgState, d: Design, catalog: RpgCatalog): Long {
        val none = IntArray(0); val noValue = DoubleArray(0)
        fun skinOf(id: Long) = catalog.skin(RpgItem(id, d.slot, RpgRarity.COMMON, 1, 0, none, noValue, world = d.world))
        var id = s.nextId
        while (id < s.nextId + 100_000 && skinOf(id) != d.skin) id++
        s.nextId = id + 1
        return id
    }

    /**
     * Le pouvoir que porte un dessin en Légendaire ou en Mythique (le premier) : celui que dit son nom ([named], -1 :
     * aucun) s'il lui va, sinon celui du dessin ([designPower]).
     */
    fun legendPower(slot: RpgSlot, world: Int, skin: Int, element: Int, named: Int): Int =
        if (named >= 0 && fits(RpgPower.ALL[named], slot, element)) named else designPower(slot, world, skin, element)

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
    fun rollBonus(s: RpgState, kind: RpgAffix, rarity: RpgRarity): Double =
        bonusAt(kind, rarity.rollLow + (rarity.rollHigh - rarity.rollLow) * s.random())

    /** La valeur de [kind] à la place [share] de sa fourchette (0 au plus bas, 1 au plus haut), arrondie au dixième. */
    fun bonusAt(kind: RpgAffix, share: Double): Double = Math.round((kind.low + (kind.high - kind.low) * share) * 10.0) / 10.0

    /** Où tombe la valeur [value] dans la fourchette de [kind] : 0 au plus bas, 1 au plus haut. */
    fun bonusShare(kind: RpgAffix, value: Double): Double = ((value - kind.low) / (kind.high - kind.low)).coerceIn(0.0, 1.0)

    /**
     * La valeur que donne un parchemin à un affixe [kind] qui vaut [value] : tirée ([roll], de 0 à 1) entre sa place
     * actuelle et le maximum, et toujours d'un dixième de plus au moins. En moyenne, chaque parchemin mange la moitié du
     * chemin qui reste.
     */
    fun scrolled(kind: RpgAffix, value: Double, roll: Double, rarity: RpgRarity): Double {
        val share = bonusShare(kind, value)
        val top = rarity.rollHigh
        val drawn = bonusAt(kind, share + (top - share).coerceAtLeast(0.0) * roll)
        val step = Math.round((value + 0.1) * 10.0) / 10.0
        return maxOf(drawn, step).coerceAtMost(rollTop(kind, rarity))
    }

    /** Le plus haut tirage qu'une pièce de rareté [rarity] peut avoir pour [kind] : le maximum seulement pour une Mythique. */
    fun rollTop(kind: RpgAffix, rarity: RpgRarity): Double = bonusAt(kind, rarity.rollHigh)

    // ── Forge ─────────────────────────────────────────────────────────────────────────────────

    /** Le minerai pour faire passer un emplacement du niveau de forge [forge] au suivant (ni or ni poussière). */
    fun forgeOre(forge: Int): Double =
        Math.rint(FORGE_ORE * FORGE_GROWTH.pow(forge))

    /** Chance de réussite en pourcentage, garantie [pity] comprise. */
    fun forgeChance(forge: Int, pity: Int): Int =
        if (forge < FORGE_SAFE) 100 else min(100, max(15, 90 - 8 * (forge - FORGE_SAFE)) + pity)

    /** Poussière pour refondre un bonus : plus chère à chaque refonte de la même pièce. */
    fun rerollDust(item: RpgItem): Double = hauled((3 + 2 * item.rarity.ordinal) * (1 + item.rerolls), item.level)
    /** Ce que rend une pièce démontée : le minerai et la poussière de sa rareté. */
    fun dismantleOre(item: RpgItem): Double = hauled(item.rarity.ore, item.level)
    fun dismantleDust(item: RpgItem): Double = hauled(item.rarity.dust, item.level)
}
