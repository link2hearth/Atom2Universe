package com.Atom2Universe.app.crypto.rpg.engine

import kotlin.math.max

/**
 * Les sortes de découvertes du calendrier : les monstres et les boss (27/11/2026). Les étages bonus (le portail) et les
 * compagnons (l'œuf, le voyageur : [RpgPals]) ont leur propre rendez-vous ; les décors viennent des boules à paysage.
 * Une sorte de plus ici : son tirage dans [RpgFinds.draw], sa révélation à l'écran.
 */
enum class RpgFindKind {
    MONSTER, BOSS;

    companion object { val ALL = entries.toTypedArray() }
}

/**
 * Les découvertes (27/11/2026, sa demande : « que le jeu donne une surprise rare régulièrement »). La partie commence
 * petite : trois monstres et un boss du monde du héros ([start]). Ensuite un **calendrier** fixe seulement des rendez-vous :
 * une sorte et une fourchette d'étages ([first], [last]). Dans la fourchette, chaque monstre battu a une petite chance
 * de l'amener ([chance]) ; au bout, il est garanti. Ce qui sort est **tiré au hasard** parmi ce qui reste à découvrir
 * de cette sorte (sa règle : « que le jeu dise à ce moment-là on loot un compagnon, mais pas ce compagnon »).
 *
 * Les monstres : d'abord ceux du monde du héros (le premier, « Monde » à l'écran) ; quand il n'en reste plus, un autre
 * monde, tiré au hasard, l'envahit, et ses monstres arrivent à leur tour. Les boss : ceux de tous les mondes déjà ouverts.
 *
 * Un dessin de monstre (un « look ») tient en un nombre : son rang au bestiaire et son dessin ([look]). La sauvegarde
 * l'écrit par sa clé ([key]) : les rangs du bestiaire ne bougent jamais (les nouveaux monstres viennent à la suite),
 * une mise à jour qui ajoute des monstres ne décale rien.
 */
object RpgFinds {
    fun look(beast: Int, drawing: Int): Int = beast * RpgRules.ALT_STRIDE + drawing
    fun beastOf(look: Int): Int = look / RpgRules.ALT_STRIDE
    fun drawingOf(look: Int): Int = look % RpgRules.ALT_STRIDE

    /** La clé d'un dessin dans la sauvegarde : « m<rang>.<dessin> ». */
    fun key(look: Int): String = "m${beastOf(look)}.${drawingOf(look)}"

    /** Le dessin d'une clé de la sauvegarde, ou -1 si elle ne désigne plus rien. */
    fun parse(key: String): Int {
        if (!key.startsWith("m")) return -1
        val beast = key.substring(1).substringBefore('.').toIntOrNull() ?: return -1
        val drawing = key.substringAfter('.', "").toIntOrNull() ?: return -1
        if (beast !in 0 until RpgRules.BEASTS || RpgRules.beastWorld(beast) < 0) return -1
        if (drawing !in 0 until RpgRules.drawings(beast)) return -1
        return look(beast, drawing)
    }

    /** Les places d'un monde (l'ordre de RpgArt.GH_FOES) : six ordinaires, deux boss. */
    private val COMMON_PLACES = intArrayOf(0, 1, 2, 3, 6, 7)
    private val BOSS_PLACES = intArrayOf(4, 5)

    /** Le rang au bestiaire de la place [place] (0 à 7) du monde [world] ; -1 si ce monde n'a personne à cette place. */
    fun beastAt(world: Int, place: Int): Int = when {
        world == RpgRules.NEWCOMER_WORLD -> RpgRules.NEWCOMER_PLACES.indexOf(place).let { if (it < 0) -1 else RpgRules.NEWCOMERS + it }
        place < 6 -> world * RpgRules.WORLD_BEASTS + place
        else -> RpgRules.EXTRA + world * 2 + place - 6
    }

    /** La place des monstres ordinaires de la sorte [common] ([RpgFoe.common], 0 à 5). */
    fun placeOf(common: Int): Int = COMMON_PLACES[common.coerceIn(0, COMMON_PLACES.size - 1)]

    fun isBoss(look: Int): Boolean = RpgRules.beastPlace(beastOf(look)) in BOSS_PLACES
    fun kindOf(look: Int): RpgFindKind = if (isBoss(look)) RpgFindKind.BOSS else RpgFindKind.MONSTER

    /** Tous les dessins de la sorte [kind] du monde [world], dans l'ordre du bestiaire (sans ceux mis à la poubelle). */
    fun looks(world: Int, kind: RpgFindKind): List<Int> {
        val out = ArrayList<Int>()
        for (place in if (kind == RpgFindKind.BOSS) BOSS_PLACES else COMMON_PLACES) {
            val beast = beastAt(world, place)
            if (beast < 0) continue
            for (d in 0 until RpgRules.drawings(beast)) if (!retired(beast, d)) out += look(beast, d)
        }
        return out
    }

    /**
     * Les dessins qu'il a mis à la poubelle dans son tri du 27/11/2026 (`aventure_tri_personnages\choix_personnages.json`) :
     * monde, place, dessin. Ils ne se découvrent plus et quittent le bestiaire. Le mimic du Désert, la momie géante,
     * la succube humaine dénudée, la succube pâle (debout et en vol), la succube ailée en vol.
     */
    private val RETIRED: Set<Int> = listOf(intArrayOf(3, 2, 0), intArrayOf(3, 4, 0), intArrayOf(4, 6, 0),
        intArrayOf(4, 7, 0), intArrayOf(4, 7, 1), intArrayOf(5, 7, 1)).map { look(beastAt(it[0], it[1]), it[2]) }.toSet()

    fun retired(beast: Int, drawing: Int): Boolean = look(beast, drawing) in RETIRED

    /** Ceux qui restent à découvrir. */
    fun missing(s: RpgState, world: Int, kind: RpgFindKind): List<Int> = looks(world, kind).filter { it !in s.finds }

    // ── Le calendrier ─────────────────────────────────────────────────────────────────────────

    /**
     * Le rendez-vous [k] (0 : le premier) de la sorte [kind] est garanti à cet étage : un nouveau monstre tous les
     * [MONSTER_EVERY] étages à partir de l'étage [MONSTER_FIRST], un nouveau boss tous les [BOSS_EVERY] à partir de
     * [BOSS_FIRST]. Réglé au banc (compteur de découvertes par jour).
     */
    fun last(kind: RpgFindKind, k: Int): Int = when (kind) {
        RpgFindKind.MONSTER -> MONSTER_FIRST + MONSTER_EVERY * k
        RpgFindKind.BOSS -> BOSS_FIRST + BOSS_EVERY * k
    }

    /** L'étage où sa fourchette s'ouvre. */
    fun first(kind: RpgFindKind, k: Int): Int = max(1, last(kind, k) - span(kind) + 1)

    private fun span(kind: RpgFindKind): Int = if (kind == RpgFindKind.BOSS) BOSS_SPAN else MONSTER_SPAN

    /** La chance, à chaque monstre battu dans la fourchette : en moyenne le rendez-vous tombe vers son milieu. */
    fun chance(kind: RpgFindKind): Double = 2.0 / (RpgRules.WAVES * span(kind))

    const val MONSTER_FIRST = 3
    const val MONSTER_EVERY = 8
    const val MONSTER_SPAN = 6
    const val BOSS_FIRST = 10
    const val BOSS_EVERY = 25
    const val BOSS_SPAN = 12
    /** Ce que la partie montre d'emblée : des monstres ordinaires et un boss du monde du héros, tirés au hasard. */
    const val START_MONSTERS = 3
    const val START_BOSSES = 1

    // ── Le tirage ─────────────────────────────────────────────────────────────────────────────

    /** Une partie neuve : le monde du héros ouvert, ses premiers monstres et son premier boss tirés au hasard. */
    fun start(s: RpgState) {
        s.finds.clear(); s.findNew.clear(); s.findFresh.clear(); s.findDone.fill(0); s.worldsOpen.clear()
        s.worldsOpen += 0
        repeat(START_MONSTERS) { missing(s, 0, RpgFindKind.MONSTER).let { if (it.isNotEmpty()) s.finds += it[s.randomInt(it.size)] } }
        repeat(START_BOSSES) { missing(s, 0, RpgFindKind.BOSS).let { if (it.isNotEmpty()) s.finds += it[s.randomInt(it.size)] } }
    }

    /** Reste-t-il de quoi découvrir pour un rendez-vous de la sorte [kind], maintenant ? */
    fun left(s: RpgState, kind: RpgFindKind): Boolean = when (kind) {
        RpgFindKind.MONSTER -> s.worldsOpen.size < RpgRules.FOE_WORLDS || missing(s, s.worldsOpen.last(), kind).isNotEmpty()
        RpgFindKind.BOSS -> s.worldsOpen.any { missing(s, it, kind).isNotEmpty() }
    }

    /**
     * Ce qu'amène un rendez-vous de la sorte [kind], tiré au hasard ; -1 s'il n'y a rien. Un monstre vient du dernier
     * monde ouvert ; quand celui-ci n'en a plus, un autre monde, tiré au hasard, s'ouvre (l'invasion).
     */
    fun draw(s: RpgState, kind: RpgFindKind): Int {
        if (kind == RpgFindKind.BOSS) {
            val pool = s.worldsOpen.flatMap { missing(s, it, kind) }
            return if (pool.isEmpty()) -1 else pool[s.randomInt(pool.size)]
        }
        var pool = if (s.worldsOpen.isEmpty()) emptyList() else missing(s, s.worldsOpen.last(), kind)
        if (pool.isEmpty()) {
            val closed = (0 until RpgRules.FOE_WORLDS).filter { it !in s.worldsOpen }
            if (closed.isEmpty()) return -1
            val world = closed[s.randomInt(closed.size)]
            s.worldsOpen += world
            pool = missing(s, world, kind)
        }
        return if (pool.isEmpty()) -1 else pool[s.randomInt(pool.size)]
    }

    /**
     * Les dessins déjà découverts qui peuvent venir à une vague : un boss, ou un monstre ordinaire de la place
     * [place] (n'importe lequel si aucun de cette place n'est encore découvert). [battled] : seulement ceux déjà
     * battus une fois (l'absence garde la première victoire d'une découverte pour la bande), tant qu'il y en a.
     */
    fun pool(s: RpgState, boss: Boolean, place: Int, battled: Boolean = false): List<Int> {
        val all = s.finds.filter { isBoss(it) == boss }
        val kind = if (battled) all.filter { it !in s.findFresh }.ifEmpty { all } else all
        if (boss) return kind
        return kind.filter { RpgRules.beastPlace(beastOf(it)) == place }.ifEmpty { kind }
    }

    /** Le premier dessin découvert de son monde (hors celui du héros) : c'est lui qui annonce l'invasion. */
    fun opensWorld(s: RpgState, look: Int): Boolean {
        val world = RpgRules.beastWorld(beastOf(look))
        return world > 0 && s.finds.firstOrNull { RpgRules.beastWorld(beastOf(it)) == world } == look
    }
}
