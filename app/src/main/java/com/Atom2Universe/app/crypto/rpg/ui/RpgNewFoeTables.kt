package com.Atom2Universe.app.crypto.rpg.ui

/** Fait par tools/pixel/convertir_nouveaux_ennemis.py : ne pas modifier à la main. */
internal object RpgNewFoeTables {
    /** L'image de son coup où il porte. */
    val HITS = mapOf("nx_skeleton" to 4, "nx_fire" to 4, "nx_monk" to 4, "nx_metal" to 2, "nx_water" to 3, "nx_wind" to 2, "nx_lich_soul" to 5, "nx_lich_blood" to 5, "nx_lich_ember" to 5, "nx_lich_frost" to 5)
    /** Ceux qui ont un second coup : l'image où il porte. */
    val HITS2 = mapOf("nx_fire" to 12, "nx_monk" to 3, "nx_metal" to 4, "nx_water" to 30, "nx_wind" to 13, "nx_lich_soul" to 6, "nx_lich_blood" to 6, "nx_lich_ember" to 6, "nx_lich_frost" to 6)
    /** Ceux qui ont une animation « touché ». */
    val HURT = setOf("nx_skeleton", "nx_fire", "nx_monk", "nx_metal", "nx_water", "nx_wind", "nx_lich_soul", "nx_lich_blood", "nx_lich_ember", "nx_lich_frost")
}
