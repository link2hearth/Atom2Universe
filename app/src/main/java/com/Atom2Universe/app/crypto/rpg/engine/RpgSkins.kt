package com.Atom2Universe.app.crypto.rpg.engine

// Écrit par tools/pixel/convertir_gandalf_decors.py : ne pas retoucher à la main.

/** Les décors à débloquer : leur clé (celle de la sauvegarde) et le monde dont ils sont le thème. */
object RpgSkins {
    val KEYS = arrayOf("prairie_ete", "jour", "fete", "cabaret", "plage", "thermes", "hiver", "cour_succubes")
    val HOME = intArrayOf(0, 0, 0, 0, 3, 1, 4, 5)

    /** Le caveau du mimic (il ne se gagne pas) : composé sur [VAULT_W] pixels, calé sur le bord droit de la bande. */
    const val VAULT = "caveau"
    const val VAULT_W = 438

    /** L'antre, où s'ouvrent les coffres : son fichier ne porte que le dragon endormi (`<LAIR>_dragon`). */
    const val LAIR = "antre"
}
