package com.Atom2Universe.app.games.survivor

import kotlin.math.pow
import kotlin.math.roundToInt

/** Tous les textes du jeu. Chaque nom correspond à la chaîne Android `sv_<nom en minuscules>`. */
enum class SvText {
    TITLE, GO, BAG, LOOP, LOOP_RANK, RANK, NUMBER, LEVEL, TIME,
    THEME_1, THEME_2, THEME_3, THEME_4, THEME_5, THEME_6, THEME_7, THEME_8,
    WEAPON_1, WEAPON_2, WEAPON_3, WEAPON_4, WEAPON_5, WEAPON_6,
    PERK_1_1, PERK_1_2, PERK_1_3, PERK_2_1, PERK_2_2, PERK_2_3, PERK_3_1, PERK_3_2, PERK_3_3,
    PERK_4_1, PERK_4_2, PERK_4_3, PERK_5_1, PERK_5_2, PERK_5_3, PERK_6_1, PERK_6_2, PERK_6_3,
    BONUS_1, BONUS_2, BONUS_3, BONUS_4, BONUS_5, BONUS_6, BONUS_7, BONUS_8,
    LOOP_DONE, DEFEATED, KILLS, SHARDS, NEUTRINOS, NEW_WEAPON, NEW_LOOP, NEW_RANK, CONTINUE, RETRY, MENU,
    PAUSED, RESUME, QUIT, SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, OPTIONS, FPS, FPS_60, FPS_120, FPS_MAX,
    HELP_TITLE, HELP_MOVE, HELP_AIM, HELP_DASH, HELP_SPECIAL, HELP_LOOP, HELP_BAG, HELP_IMMUNE, HELP_BONUS,
    WARNING
}

/** Les six natures de dégâts. Chaque boucle en ignore une et en craint une autre. */
enum class SvElement(val color: Char, val dark: Char) {
    IMPACT('c', 'a'), FIRE('a', '8'), FROST('k', 'i'), VOLT('b', 'n'), SHOCK('s', 'q'), TOXIC('f', 'd')
}

/** Une arme du sac : sa nature, son nom, et ce que ses paliers (niveaux 3, 6 et 9) lui apportent. */
class SvWeapon(val index: Int, val element: SvElement, val name: SvText, val perks: Array<SvText>) {
    /** Dégâts de base multipliés par le niveau de l'arme (1 = neuve). */
    fun power(level: Int): Float = GROWTH.pow(level - 1)

    companion object {
        const val GROWTH = 1.16f
        const val PERK_1 = 3; const val PERK_2 = 6; const val PERK_3 = 9

        val ALL = arrayOf(
            SvWeapon(0, SvElement.IMPACT, SvText.WEAPON_1, arrayOf(SvText.PERK_1_1, SvText.PERK_1_2, SvText.PERK_1_3)),
            SvWeapon(1, SvElement.FIRE, SvText.WEAPON_2, arrayOf(SvText.PERK_2_1, SvText.PERK_2_2, SvText.PERK_2_3)),
            SvWeapon(2, SvElement.FROST, SvText.WEAPON_3, arrayOf(SvText.PERK_3_1, SvText.PERK_3_2, SvText.PERK_3_3)),
            SvWeapon(3, SvElement.VOLT, SvText.WEAPON_4, arrayOf(SvText.PERK_4_1, SvText.PERK_4_2, SvText.PERK_4_3)),
            SvWeapon(4, SvElement.SHOCK, SvText.WEAPON_5, arrayOf(SvText.PERK_5_1, SvText.PERK_5_2, SvText.PERK_5_3)),
            SvWeapon(5, SvElement.TOXIC, SvText.WEAPON_6, arrayOf(SvText.PERK_6_1, SvText.PERK_6_2, SvText.PERK_6_3))
        )

        /** Éclats à payer pour passer du niveau [level] au suivant. */
        fun cost(level: Int): Int = ((COST_BASE * COST_GROWTH.pow(level - 1)) / 5f).roundToInt() * 5
        const val COST_BASE = 150f
        const val COST_GROWTH = 1.28f
    }
}

/**
 * Un bonus permanent. Chaque boucle a le sien, dans l'ordre : jouer une boucle fait monter son bonus,
 * de plus en plus lentement, et plus vite aux rangs supérieurs.
 */
enum class SvBonus(val label: SvText) {
    VIGOR(SvText.BONUS_1), LUCK(SvText.BONUS_2), GUARD(SvText.BONUS_3), SWIFT(SvText.BONUS_4),
    HASTE(SvText.BONUS_5), REGEN(SvText.BONUS_6), GREED(SvText.BONUS_7), POWER(SvText.BONUS_8);

    companion object {
        /** Points à réunir pour passer du niveau [level] au suivant. */
        fun cost(level: Int): Int = (COST_BASE * COST_GROWTH.pow(level)).roundToInt()
        const val COST_BASE = 12f
        const val COST_GROWTH = 1.3f

        /** Points gagnés par une partie de [seconds] secondes au rang [rank] : un toutes les 20 secondes, 5 de plus pour la boucle finie. */
        fun points(seconds: Float, cleared: Boolean, rank: Int): Int =
            (((seconds / 20f).toInt().coerceAtMost(15) + if (cleared) 5 else 0) * RANK_GROWTH.pow(rank)).roundToInt()
        const val RANK_GROWTH = 2.5f
    }
}

/** La progression sauvegardée. */
class SvProgress {
    /** Rangs terminés dans chaque boucle : elle se joue du rang 0 au rang `ranks[boucle]`, et la boucle suivante s'ouvre dès le premier. */
    val ranks = IntArray(SvThemes.COUNT)
    /** Le rang choisi dans chaque boucle. */
    val rank = IntArray(SvThemes.COUNT)
    /** Meilleur temps (secondes) au rang le plus haut de chaque boucle, celui qu'il reste à vaincre. */
    val best = FloatArray(SvThemes.COUNT)
    /** La boucle choisie à l'accueil. */
    var selected = 0
    var weapon = 0
    /** Niveau de chaque arme ; 0 tant qu'elle n'est pas dans le sac. */
    val weaponLevel = IntArray(SvWeapon.ALL.size).also { it[0] = 1 }
    /** Niveau du bonus de chaque boucle, et points déjà réunis vers le suivant. */
    val bonus = IntArray(SvBonus.entries.size)
    val bonusPoints = IntArray(SvBonus.entries.size)
    var shards = 0
    var bestKills = 0
    var sound = true
    var music = true
    /** Cadence d'affichage en partie : 0 pour 60 images par seconde, 1 pour 120, 2 sans limite. */
    var fps = 0

    fun owns(weapon: Int) = weaponLevel[weapon] > 0

    /** Nombre de boucles ouvertes : la première, puis une de plus par boucle terminée au moins une fois. */
    val open: Int get() { var n = 1; while (n < ranks.size && ranks[n - 1] > 0) n++; return n }

    /** Verse [points] au bonus [index] ; rend le nombre de niveaux gagnés. */
    fun addBonus(index: Int, points: Int): Int {
        bonusPoints[index] += points
        var gained = 0
        while (bonusPoints[index] >= SvBonus.cost(bonus[index])) { bonusPoints[index] -= SvBonus.cost(bonus[index]); bonus[index]++; gained++ }
        return gained
    }
}

/** Ce que valent le héros et son arme pendant une partie, bonus compris. */
class SvStats(private val p: SvProgress, val weapon: Int = p.weapon) {
    private fun b(x: SvBonus) = p.bonus[x.ordinal]
    val weaponLevel = p.weaponLevel[weapon].coerceAtLeast(1)
    val maxHp = 100f + 10f * b(SvBonus.VIGOR)
    val damage = SvWeapon.ALL[weapon].power(weaponLevel) * (1f + .06f * b(SvBonus.POWER))
    val rate = 1f + (.04f * b(SvBonus.HASTE)).coerceAtMost(1.5f)
    val speed = BASE_SPEED * (1f + (.025f * b(SvBonus.SWIFT)).coerceAtMost(.8f))
    /** Part des dégâts reçus qui passe l'armure : elle baisse sans jamais tomber à zéro. */
    val taken = 1f / (1f + .06f * b(SvBonus.GUARD))
    val regen = .3f * b(SvBonus.REGEN)
    val crit = (.03f * b(SvBonus.LUCK)).coerceAtMost(.6f)
    /** Ce que vaut un coup critique : le double, puis davantage une fois la chance au plafond. */
    val critPower = 2f + .05f * (b(SvBonus.LUCK) - 20).coerceAtLeast(0)
    val magnet = 38f
    val dashCooldown = 2.2f
    val greed = 1f + .06f * b(SvBonus.GREED)
    fun perk(n: Int) = weaponLevel >= when (n) { 1 -> SvWeapon.PERK_1; 2 -> SvWeapon.PERK_2; else -> SvWeapon.PERK_3 }

    companion object { const val BASE_SPEED = 70f }
}

/** Les façons de se battre d'une créature. */
enum class SvAi { WALK, RUN, TANK, CHARGE, SHOOT, BOMB, SPLIT, WEAVE, LEAP, BOSS }

/** Une espèce en jeu : son apparence ([look], l'identifiant du bestiaire) et ses valeurs de combat à la boucle 1. */
class SvKind(val look: String, val ai: SvAi, val hp: Float, val speed: Float, val damage: Float, val shards: Int,
             val mass: Float = 1f, val child: String? = null)

/** Une espèce dans le déroulé d'une boucle : elle se met à apparaître à [from] secondes, avec un poids [weight]. */
class SvSlot(val kind: SvKind, val from: Float, val weight: Float)

/**
 * Une boucle de cinq minutes : son décor, son peuple, ce qu'il ignore et ce qu'il craint.
 * [ground] : quatre couleurs du sol (fond, sombre, clair, détail) ; [pattern] : le motif du sol.
 */
class SvTheme(val id: String, val name: SvText, val ground: IntArray, val pattern: Int, val immune: List<SvElement>, val weak: SvElement?,
              val track: Int, val slots: List<SvSlot>, val elite: SvKind, val swarm: SvKind, val boss: SvKind) {
    /** Ce que valent les dégâts d'une nature contre ce peuple : 0 ignorés, [WEAK] redoutés. */
    fun factor(e: SvElement): Float = if (e in immune) 0f else if (e == weak) WEAK else 1f
    /** Un peuple qui craint une arme est plus coriace : c'est avec elle qu'il faut venir. */
    val tough: Float get() = if (weak != null) TOUGH else 1f
    val kinds: List<SvKind> get() = (slots.map { it.kind } + elite + swarm + boss).distinct()

    companion object { const val WEAK = 2.5f; const val TOUGH = 1.8f }
}

object SvThemes {
    private fun walk(look: String, k: Float = 1f) = SvKind(look, SvAi.WALK, 14f * k, 38f, 9f, 1)
    private fun rush(look: String, k: Float = 1f) = SvKind(look, SvAi.RUN, 7f * k, 68f, 6f, 1, .6f)
    private fun tank(look: String) = SvKind(look, SvAi.TANK, 130f, 21f, 17f, 6, 4f)
    private fun charge(look: String) = SvKind(look, SvAi.CHARGE, 42f, 30f, 15f, 3, 1.6f)
    private fun shoot(look: String) = SvKind(look, SvAi.SHOOT, 30f, 28f, 10f, 3, 1.2f)
    private fun bomb(look: String) = SvKind(look, SvAi.BOMB, 16f, 54f, 22f, 2, .8f)
    private fun split(look: String, child: String) = SvKind(look, SvAi.SPLIT, 46f, 28f, 11f, 2, 1.6f, child)
    private fun weave(look: String, k: Float = 1f) = SvKind(look, SvAi.WEAVE, 10f * k, if (k > 1.5f) 38f else 58f, 8f, if (k > 1.5f) 2 else 1, .7f)
    private fun leap(look: String) = SvKind(look, SvAi.LEAP, 24f, 0f, 13f, 2, 1f)
    private fun boss(look: String) = SvKind(look, SvAi.BOSS, 2600f, 24f, 24f, 160, 40f)
    private fun rgb(vararg c: Int) = IntArray(c.size) { c[it] or (0xFF shl 24) }

    val ALL: List<SvTheme> = run {
        // Prairie gélatineuse.
        val jelly = walk("jelly"); val jellymini = rush("jellymini", .7f); val ladybug = rush("ladybug")
        val stag = tank("stag")
        val meadow = SvTheme("meadow", SvText.THEME_1, rgb(0x3f7a4a, 0x356b42, 0x5a9a58, 0xffd75e), 0, emptyList(), null, 1, listOf(
            SvSlot(jelly, 0f, 5f), SvSlot(ladybug, 20f, 3f), SvSlot(weave("hornet"), 50f, 2.5f), SvSlot(split("jellybig", "jellymini"), 80f, 1.6f),
            SvSlot(shoot("shroom"), 110f, 1.2f), SvSlot(charge("boar"), 150f, 1.2f), SvSlot(stag, 200f, .7f)), stag, jellymini, boss("jellyking"))
        // Crypte.
        val rat = rush("rat", .8f); val zombie = tank("zombie")
        val crypt = SvTheme("crypt", SvText.THEME_2, rgb(0x2a2438, 0x1e1a2b, 0x3a3350, 0x4a5578), 1, listOf(SvElement.IMPACT, SvElement.TOXIC), SvElement.FIRE, 2, listOf(
            SvSlot(walk("skull"), 0f, 5f), SvSlot(rat, 15f, 3f), SvSlot(weave("bat"), 40f, 3f), SvSlot(weave("ghost", 2.6f), 75f, 1.6f),
            SvSlot(bomb("wisp"), 105f, 1.3f), SvSlot(shoot("necro"), 135f, 1.2f), SvSlot(charge("hound"), 165f, 1.2f), SvSlot(zombie, 200f, .7f)),
            zombie, rat, boss("lich"))
        // Fournaise.
        val imp = rush("imp"); val magmamini = rush("magmamini", .7f); val golem = tank("golem")
        val forge = SvTheme("forge", SvText.THEME_3, rgb(0x2b1d1f, 0x1c1214, 0x3d2a28, 0xe8553a), 2, listOf(SvElement.FIRE, SvElement.IMPACT), SvElement.FROST, 3, listOf(
            SvSlot(imp, 0f, 5f), SvSlot(weave("ember"), 25f, 3f), SvSlot(bomb("bombling"), 55f, 1.6f), SvSlot(split("magma", "magmamini"), 85f, 1.6f),
            SvSlot(shoot("spitter"), 115f, 1.3f), SvSlot(charge("salamander"), 150f, 1.3f), SvSlot(golem, 195f, .7f)), golem, magmamini, boss("infernal"))
        // Abysse.
        val piranha = rush("piranha"); val turtle = tank("turtle")
        val abyss = SvTheme("abyss", SvText.THEME_4, rgb(0x1d4f6e, 0x174260, 0x2a6887, 0x6ff0d8), 3, listOf(SvElement.FROST, SvElement.FIRE), SvElement.VOLT, 1, listOf(
            SvSlot(walk("crab", 1.2f), 0f, 4f), SvSlot(piranha, 10f, 4f), SvSlot(weave("jellyfish", 2.2f), 45f, 2f), SvSlot(leap("shrimp"), 75f, 1.6f),
            SvSlot(bomb("puffer"), 105f, 1.4f), SvSlot(shoot("squid"), 135f, 1.3f), SvSlot(charge("eel"), 165f, 1.3f), SvSlot(turtle, 200f, .7f)),
            turtle, piranha, boss("angler"))
        // Forteresse.
        val pebble = rush("pebble", .8f); val knight = tank("knight")
        val keep = SvTheme("keep", SvText.THEME_5, rgb(0x5c6170, 0x4a4f5e, 0x72788a, 0x8a5a34), 1, listOf(SvElement.VOLT, SvElement.FROST), SvElement.SHOCK, 2, listOf(
            SvSlot(walk("squire", 1.2f), 0f, 5f), SvSlot(pebble, 20f, 3f), SvSlot(shoot("archer"), 50f, 1.6f), SvSlot(split("rubble", "pebble"), 80f, 1.6f),
            SvSlot(charge("lancer"), 110f, 1.5f), SvSlot(bomb("keg"), 140f, 1.4f), SvSlot(leap("gargoyle"), 170f, 1.3f), SvSlot(knight, 200f, .8f)),
            knight, pebble, boss("colossus"))
        // Jungle.
        val sprout = rush("sprout", .8f); val treant = tank("treant")
        val jungle = SvTheme("jungle", SvText.THEME_6, rgb(0x1f5a3a, 0x164a30, 0x2f7a45, 0xff9ee0), 4, listOf(SvElement.SHOCK, SvElement.VOLT), SvElement.TOXIC, 3, listOf(
            SvSlot(walk("tarantula", 1.3f), 0f, 4f), SvSlot(sprout, 10f, 4f), SvSlot(weave("mosquito"), 40f, 3f), SvSlot(leap("toad"), 70f, 1.8f),
            SvSlot(bomb("pod"), 100f, 1.4f), SvSlot(shoot("thorn"), 130f, 1.4f), SvSlot(charge("snapper"), 160f, 1.4f), SvSlot(treant, 200f, .8f)),
            treant, sprout, boss("maneater"))
        // Carnaval sucré.
        val sprinkle = rush("sprinkle", .8f); val chocobit = rush("chocobit", .8f); val donut = tank("donut")
        val candy = SvTheme("candy", SvText.THEME_7, rgb(0xd98fb8, 0xcb7fab, 0xe6a8cb, 0x6ff0d8), 5, listOf(SvElement.TOXIC, SvElement.SHOCK), SvElement.IMPACT, 1, listOf(
            SvSlot(walk("gummy", 1.3f), 0f, 4f), SvSlot(sprinkle, 10f, 4f), SvSlot(weave("cotton", 2.4f), 40f, 2f), SvSlot(bomb("popcorn"), 70f, 1.8f),
            SvSlot(split("choco", "chocobit"), 100f, 1.5f), SvSlot(shoot("cupcake"), 125f, 1.4f), SvSlot(charge("jawbreaker"), 155f, 1.4f), SvSlot(donut, 195f, .8f)),
            donut, sprinkle, boss("cakequeen"))
        // Néant.
        val shade = rush("shade"); val hollow = tank("hollow")
        val void = SvTheme("void", SvText.THEME_8, rgb(0x0e0b1a, 0x080612, 0x1a1430, 0xc066e8), 6, emptyList(), null, 2, listOf(
            SvSlot(walk("mote", 1.3f), 0f, 4f), SvSlot(shade, 10f, 4f), SvSlot(weave("eye", 2.4f), 35f, 2f), SvSlot(leap("stalker"), 65f, 1.8f),
            SvSlot(bomb("star"), 95f, 1.6f), SvSlot(shoot("prism"), 120f, 1.5f), SvSlot(charge("maw"), 150f, 1.5f), SvSlot(hollow, 190f, .9f)),
            hollow, shade, boss("watcher"))
        listOf(meadow, crypt, forge, abyss, keep, jungle, candy, void)
    }

    const val COUNT = 8
    fun of(loop: Int): SvTheme = ALL[loop.coerceIn(0, COUNT - 1)]

    /**
     * Ce que multiplient la boucle [loop] et son rang [rank] (« +1 », « +2 »…). Un rang durcit surtout la vie ;
     * la vitesse monte avec les boucles, lentement : au début le héros distance tout le monde, plus tard il doit s'être entraîné.
     */
    fun hp(loop: Int, rank: Int): Float = HP_GROWTH.pow(loop) * HP_RANK.pow(rank)
    fun damage(loop: Int, rank: Int): Float = DAMAGE_GROWTH.pow(loop) * DAMAGE_RANK.pow(rank)
    fun speed(loop: Int, rank: Int): Float = (SPEED_BASE + SPEED_LOOP * loop + SPEED_RANK * rank).coerceAtMost(SPEED_MAX)
    fun shards(loop: Int, rank: Int): Float = SHARD_GROWTH.pow(loop) * SHARD_RANK.pow(rank)
    const val HP_GROWTH = 1.35f
    const val HP_RANK = 2.2f
    const val DAMAGE_GROWTH = 1.2f
    const val DAMAGE_RANK = 1.25f
    const val SPEED_BASE = .85f
    const val SPEED_LOOP = .04f
    const val SPEED_RANK = .04f
    const val SPEED_MAX = 1.8f
    const val SHARD_GROWTH = 1.45f
    const val SHARD_RANK = 2f

    /** Durée d'une boucle, en secondes. */
    const val LENGTH = 300f
}
