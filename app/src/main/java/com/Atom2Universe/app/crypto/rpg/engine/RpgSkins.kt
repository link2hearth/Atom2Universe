package com.Atom2Universe.app.crypto.rpg.engine

// Écrit par tools/pixel/convertir_gandalf_decors.py : ne pas retoucher à la main.

/** Les décors à débloquer : leur clé (celle de la sauvegarde) et le monde dont ils sont le thème. */
object RpgSkins {
    /**
     * Les décors de base des cinq autres mondes (Forêt, Grotte, Désert, Glace, Volcan), à la fin de [KEYS] (déclarés avant elle) : ils se
     * gagnent aussi dans les boules, mais n'ont pas de fichier, leur dessin est celui du monde (RpgArt.WORLDS).
     */
    val WORLD_KEYS = arrayOf("monde_foret", "monde_grotte", "monde_desert", "monde_glace", "monde_volcan")

    /** Le monde dont [key] est le décor de base (1 à 5), ou -1 pour un décor à fichier. */
    fun worldOf(key: String): Int = WORLD_KEYS.indexOf(key).let { if (it < 0) -1 else it + 1 }

    val KEYS = arrayOf("prairie_ete", "jour", "fete", "cabaret", "plage", "thermes", "hiver", "cour_succubes", "prairie_b", "ferme", "foret_sombre", "foret_brume", "sous_bois", "vieux_chateau", "chateau_gothique", "foret_hantee", "fonds_marins", "ville_brume", "ville_moderne", "dunes", "campement", "col_rocheux", "epaves", "camp_militaire", "montagne_couchant", "montagnes_violettes", "noel", "chaudron", "trone_lilith", "ville_neon", "bureaux", "studio", "ville_nuit", "ville_rose", "ville_bleue", "ville_rouge", "ville_jour", "ville_violette", "ville_nuages", "ville_turquoise", "grand_chene", "collines", "pic_enneige", "bosquets", "grands_nuages", "montagne_nuit", "rochers_dresses", "falaises", "colline_fleurie", "prairie_ciel", "orage_lointain", "sapins_bleus", "montagne_verte", "allee_bouleaux", "plaine", "cumulus", "lac_montagne", "dunes_roses", "foret_lune", "cascades", "grotte_bleue", "grotte_grise", "grotte_violette", "grotte_rouge", "apres_midi", "falaise_mer", "mont_vert", "lune_rousse", "canyon", "deux_lunes", "aube_rouge", "foret_profonde", "montagnes_grises", "rue_halloween", "ecole_abandonnee", "tetes_de_pierre", "bois_vivant", "foret_automne", "cimetiere_automne", "pied_du_chateau", "salle_du_trone", "cachot", "cuisines", "egouts", "bord_de_mer", "champ_de_mais", "village_japonais", "bourg_jour", "bourg_nuit", "bourg_neige", "rue_de_la_ville", "ville_morte", "ville_cyber", "gare_frontiere", "oasis", "village_gele", "ville_fantome", "village_foret", "quartier_des_mages", "arbres_geants", "foret_noire", "antre_sorciere", "monts_nuages", *WORLD_KEYS)
    val HOME = intArrayOf(0, 0, 0, 0, 3, 1, 4, 5, 0, 0, 1, 1, 1, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 1, 5, 2, 5, 4, 3, 0, 5, 4, 1, 0, 0, 4, 1, 0, 4, 3, 3, 0, 0, 3, 1, 0, 1, 0, 3, 4, 3, 1, 2, 2, 2, 2, 5, 4, 3, 0, 4, 3, 4, 5, 1, 4, 1, 0, 3, 1, 1, 5, 0, 0, 2, 0, 2, 3, 0, 4, 0, 2, 4, 0, 5, 5, 3, 3, 4, 5, 1, 5, 1, 5, 5, 0, 1, 2, 3, 4, 5)

    /** Le caveau du mimic (il ne se gagne pas) : composé sur [VAULT_W] pixels, calé sur le bord droit de la bande. */
    const val VAULT = "caveau"
    const val VAULT_W = 438

    /** L'antre, où s'ouvrent les coffres : son fichier ne porte que le dragon endormi (`<LAIR>_dragon`). */
    const val LAIR = "antre"

    /** La forêt mystérieuse de l'étage des critters (elle ne se gagne pas). */
    const val CRITTERS = "foret_critters"

    /** Le camp de guerre de l'étage de la horde (il ne se gagne pas). */
    const val HORDE = "camp_horde"
}
