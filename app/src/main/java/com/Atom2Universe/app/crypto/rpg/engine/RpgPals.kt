package com.Atom2Universe.app.crypto.rpg.engine

import kotlin.math.max
import kotlin.math.min

/**
 * Ce que fait un compagnon au combat : [HEAL] soigne le héros, les autres frappent le monstre (au contact, de loin, d'un
 * sort, ou en petite bête). Tous valent à peu près autant ([RpgPals.SHARE]) : le rôle change le geste, pas la force.
 */
enum class RpgPalRole { HEAL, MELEE, SHOOT, SPELL, PET }

/**
 * Ce qu'apporte une bête au lieu de frapper (sa demande du 28/11/2026) : [FIND], plus de pièces trouvées (le chat) ;
 * [GOLD], plus d'or (le renard) ; [BOOST], des compagnons plus forts (le chien) ; [LIGHT], personne ne s'assombrit la
 * nuit ni dans un décor sombre, le décor si (le feu follet). [NONE] : il se bat.
 */
enum class RpgPalPerk { NONE, FIND, GOLD, BOOST, LIGHT }

/**
 * Un compagnon du catalogue (lots 3 et 4 des découvertes, 27/11/2026). [key] : son nom fixe, gardé par la sauvegarde ;
 * [skins] : ses apparences (le début du nom de leurs dessins, `gc_lady`, `dg_golden`, `cat`…), la première trouvée au
 * hasard le fait venir, les autres se découvrent ensuite ; [egg] : c'est une bête (tous sortent maintenant d'un œuf à
 * ouvrir à la taverne, le 28/11/2026).
 */
class RpgPal(val key: String, val role: RpgPalRole, val skins: Array<String>, val egg: Boolean, val perk: RpgPalPerk = RpgPalPerk.NONE)

/**
 * Les compagnons : compagnons et familiers réunis (sa précision du 27/11), d'après son tri des personnages
 * (`aventure_tri_personnages\choix_personnages.json`, les 57 lignes « compagnon », groupées en apparences).
 *
 * - **Quand** : un rendez-vous par compagnon du catalogue, dans une fourchette d'étages ([first], [last]) ; il peut
 *   venir à chaque monstre battu dans la fourchette ([CHANCE]), il est garanti à sa fin. **Lequel** : au hasard parmi
 *   ceux qu'on n'a pas.
 * - **Sa force** : [SHARE] des dégâts par seconde du héros (le soigneur rend autant en vie), sans niveau : elle suit
 *   l'équipement. Tous ceux qu'on a se battent ensemble.
 * - **L'un compense l'autre** (son exemple) : pendant chaque fourchette, les monstres prennent peu à peu [RAMP] de vie
 *   ([ramp]). Trouvé tôt, c'est un bond ; trouvé à la fin, il compense juste.
 * - Ajouter un compagnon au catalogue ajoute un rendez-vous à la fin : rien ne bouge pour ceux d'avant.
 */
object RpgPals {
    private fun pal(key: String, role: RpgPalRole, vararg skins: String, egg: Boolean = false, perk: RpgPalPerk = RpgPalPerk.NONE) =
        RpgPal(key, role, arrayOf(*skins), egg, perk)

    val ALL: Array<RpgPal> = arrayOf(
        // Une seule apparence : sa lanterne (le dessin « gc_ladylit ») s'allume et s'éteint d'un toucher dans la bande.
        pal("lady", RpgPalRole.HEAL, "gc_lady"),
        pal("warrior", RpgPalRole.MELEE, "gc_warrior"),
        pal("maid", RpgPalRole.MELEE, "gc_maid"),
        pal("wizard", RpgPalRole.SPELL, "gc_wizard", "gc_wizardblue", "gc_wizardbrown", "gc_wizardgreen", "gc_wizardpurple",
            "gc_wizardred", "gc_wizardwhite", "gc_wizardyellow"),
        pal("cultist", RpgPalRole.SPELL, "gc_cult1", "gc_cult2", "gc_cult3", "gc_cult4"),
        pal("archer", RpgPalRole.SHOOT, "gc_archer"),
        pal("cowboy", RpgPalRole.SHOOT, "gc_cowboy1", "gc_cowboy2", "gc_cowboy3", "gc_cowboy4", "gc_cowboy5", "gc_cowboy6"),
        pal("dog", RpgPalRole.PET, "gc_dog", "dg_golden", "dg_akita", "dg_dane", "dg_schnauzer", "dg_bernard", "dg_husky",
            *coats("gc_dog", "dg_golden", "dg_akita", "dg_dane", "dg_schnauzer", "dg_bernard", "dg_husky"), egg = true, perk = RpgPalPerk.BOOST),
        pal("fox", RpgPalRole.PET, "gc_fox", *coats("gc_fox"), egg = true, perk = RpgPalPerk.GOLD),
        pal("cat", RpgPalRole.PET, "cat", "nw_petcat1", "nw_petcat2", "nw_petcat3", "nw_petcat4", "nw_petcat5", "nw_petcat6",
            "nw_cat1", "nw_cat2",
            // Les robes du chat d'origine (toutes ses animations), reprises d'avant la refonte (28/11/2026).
            "cat_coat1", "cat_coat2", "cat_coat3", "cat_coat4", "cat_coat5", "cat_coat6", "cat_coat7", "cat_coat8",
            "cat_coat9", "cat_coat10", egg = true, perk = RpgPalPerk.FIND),
        // Les neuf autres couleurs du feu follet d'avant la refonte (28/11/2026), à la suite.
        pal("wisp", RpgPalRole.PET, "gc_wisp", "lg_wisp", "wisp_coat1", "wisp_coat2", "wisp_coat3", "wisp_coat4", "wisp_coat5",
            "wisp_coat6", "wisp_coat7", "wisp_coat8", "wisp_coat9", egg = true, perk = RpgPalPerk.LIGHT),
        pal("ghost", RpgPalRole.PET, "gc_ghost1", "gc_ghost2", "gc_ghost3", "gc_ghost4", "gc_ghost5", "gc_ghost6", "gc_ghost7",
            "gc_ghost8", "lg_ghost", egg = true),
        pal("krampus", RpgPalRole.MELEE, "gc_krampus", egg = true),
        // La série du 27/11 au soir (`tools/pixel/convertir_compagnons_nouveaux.py`) : à la suite, rien ne bouge avant.
        pal("mage", RpgPalRole.SPELL, "nw_wizard"),
        pal("bat", RpgPalRole.PET, "nw_bat", egg = true),
        pal("fairy", RpgPalRole.SHOOT, "nw_fairy1", "nw_fairy2", "nw_fairy3"),
    )

    /**
     * Les robes d'avant la refonte (28/11/2026) : pour chaque dessin, les robes 1 à [COATS] - 1, en clés « dessin~robe »
     * (`gc_fox~3`) ; la robe 0 est le dessin lui-même. Les couleurs sont dans RpgArt.
     */
    const val COATS = 12
    private fun coats(vararg looks: String): Array<String> = looks.flatMap { l -> (1 until COATS).map { "$l~$it" } }.toTypedArray()

    fun index(key: String): Int = ALL.indexOfFirst { it.key == key }
    fun of(key: String): RpgPal? = ALL.firstOrNull { it.key == key }
    fun ofSkin(skin: String): RpgPal? = ALL.firstOrNull { skin in it.skins }

    /** Les fourchettes des premiers rendez-vous (du plan : compagnons et familiers réunis), puis une tous les [LATER_EVERY] étages. */
    private val WINDOWS = intArrayOf(25, 60, 50, 100, 110, 150, 150, 220, 200, 250, 260, 340, 300, 360, 380, 460, 420, 480)
    const val LATER_EVERY = 80
    const val LATER_SPAN = 60

    fun first(k: Int): Int = if (2 * k < WINDOWS.size) WINDOWS[2 * k] else WINDOWS[WINDOWS.size - 1] + 20 + (k - WINDOWS.size / 2) * LATER_EVERY
    fun last(k: Int): Int = if (2 * k + 1 < WINDOWS.size) WINDOWS[2 * k + 1] else first(k) + LATER_SPAN

    /** Chance, à chaque monstre battu dans la fourchette, que le rendez-vous vienne avant sa fin. */
    const val CHANCE = 1.0 / 700
    /** La vie gagnée par les monstres sur chaque fourchette, peu à peu. */
    const val RAMP = 0.08
    /** La force d'un compagnon : cette part des dégâts par seconde du héros. */
    const val SHARE = 0.10
    /** Le soigneur rend cette part de la vie du héros à chaque soin. */
    const val HEAL_SHARE = 0.05
    /** Le chat : tant de points de trouvaille en plus ; le renard : tant de points d'or (comme un affixe, en %). */
    const val CAT_FIND = 25.0
    const val FOX_GOLD = 25.0
    /** Le chien : les compagnons frappent et soignent d'autant plus. */
    const val DOG_BOOST = 0.5

    /** Vrai si un compagnon qu'on a apporte [perk]. */
    fun has(s: RpgState, perk: RpgPalPerk): Boolean = ALL.any { it.perk == perk && it.key in s.pals }

    /** Ce que valent les coups et les soins des compagnons, le chien compris. */
    fun boost(s: RpgState): Double = if (has(s, RpgPalPerk.BOOST)) 1.0 + DOG_BOOST else 1.0

    /** À chaque boss battu, la chance qu'une autre apparence d'un compagnon qu'on a se montre. */
    const val SKIN_CHANCE = 0.08

    /** Secondes entre deux actions. */
    fun interval(role: RpgPalRole): Float = when (role) {
        RpgPalRole.HEAL -> 3f; RpgPalRole.MELEE -> 1.8f; RpgPalRole.SHOOT -> 1.6f; RpgPalRole.SPELL -> 2.5f; RpgPalRole.PET -> 1.4f
    }

    /** Combien de fois la vie des monstres de l'étage [depth] est rehaussée par les fourchettes des compagnons. */
    fun ramp(depth: Int): Double {
        var m = 1.0
        for (k in ALL.indices) {
            val f = first(k); val l = last(k)
            if (depth <= f) continue
            m *= 1.0 + RAMP * min(1.0, (depth - f).toDouble() / max(1, l - f))
        }
        return m
    }

    /** Les compagnons qu'il reste à trouver. */
    fun left(s: RpgState): List<RpgPal> = ALL.filter { it.key !in s.pals }

    /** Les apparences qu'il reste à trouver pour les compagnons qu'on a. */
    fun skinsLeft(s: RpgState): List<String> = ALL.filter { it.key in s.pals }.flatMap { p -> p.skins.filter { it !in s.palSkins } }
}
