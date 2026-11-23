package com.Atom2Universe.app.crypto.rpg.engine

// Écrit par tools/pixel/convertir_gandalf_decors.py : ne pas retoucher à la main.

/** Les décors à débloquer : leur clé (celle de la sauvegarde) et le monde dont ils sont le thème. */
object RpgSkins {
    val KEYS = arrayOf("prairie_ete", "jour", "fete", "cabaret", "plage", "thermes", "hiver", "cour_succubes", "prairie_b", "ferme", "foret_sombre", "foret_brume", "sous_bois", "vieux_chateau", "chateau_gothique", "foret_hantee", "fonds_marins", "ville_brume", "ville_moderne", "dunes", "campement", "col_rocheux", "epaves", "camp_militaire", "montagne_couchant", "montagnes_violettes", "noel", "chaudron", "trone_lilith", "ville_neon", "bureaux", "studio")
    val HOME = intArrayOf(0, 0, 0, 0, 3, 1, 4, 5, 0, 0, 1, 1, 1, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 1, 5)

    /** Le caveau du mimic (il ne se gagne pas) : composé sur [VAULT_W] pixels, calé sur le bord droit de la bande. */
    const val VAULT = "caveau"
    const val VAULT_W = 438

    /** L'antre, où s'ouvrent les coffres : son fichier ne porte que le dragon endormi (`<LAIR>_dragon`). */
    const val LAIR = "antre"

    /** La forêt mystérieuse de l'étage des critters (elle ne se gagne pas). */
    const val CRITTERS = "foret_critters"

    /** Le camp de guerre de l'étage de la horde : celui des décors à débloquer, prêté à l'étage bonus. */
    const val HORDE = "camp_militaire"
}
