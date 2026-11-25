package com.Atom2Universe.app.crypto.rpg.ui

/** Fait par tools/pixel/convertir_mattz.py : ne pas modifier à la main. */
internal object RpgMattzTables {
    /** L'image de son coup où il porte (celle où il va le plus loin vers le héros). */
    val HITS = mapOf("mz_goblin" to 3, "mz_satyr" to 7, "mz_harpy" to 5, "mz_lizard" to 3, "mz_centaur" to 4, "mz_orc" to 2, "mz_minotaur" to 3, "mz_cyclops" to 9, "mz_gryphon" to 4, "mz_golem" to 10, "mz_knight" to 4, "mz_knight2" to 4, "mz_werewolf" to 4, "mz_hugeknight" to 6, "mz_dragon" to 9, "mz_demon" to 3, "mz_kobold" to 3, "mz_dwarf" to 3, "mz_wizard" to 4, "mz_pyro" to 8, "mz_witch" to 2, "mz_babydragon" to 2, "mz_imp" to 4, "mz_skeleton" to 2, "mz_skelmage" to 4, "mz_poisonskull" to 14, "mz_eye" to 4, "mz_gargoyle" to 6, "mz_mimic" to 10, "mz_medusa" to 2, "mz_cerberus" to 11, "mz_horseman" to 4)
    /** Ceux qui ont un second coup : l'image où il porte. */
    val HITS2 = mapOf("mz_goblin" to 3, "mz_lizard" to 2, "mz_minotaur" to 2, "mz_cyclops" to 10, "mz_gryphon" to 2, "mz_knight" to 5, "mz_knight2" to 5, "mz_werewolf" to 2, "mz_dragon" to 8, "mz_kobold" to 2, "mz_wizard" to 5, "mz_skeleton" to 2, "mz_gargoyle" to 5, "mz_medusa" to 3)
    /** Ceux qui ont une animation « touché ». */
    val HURT = setOf("mz_goblin", "mz_satyr", "mz_harpy", "mz_lizard", "mz_centaur", "mz_orc", "mz_minotaur", "mz_cyclops", "mz_gryphon", "mz_golem", "mz_knight", "mz_knight2", "mz_werewolf", "mz_hugeknight", "mz_dragon", "mz_demon", "mz_kobold", "mz_dwarf", "mz_wizard", "mz_pyro", "mz_witch", "mz_babydragon", "mz_imp", "mz_skeleton", "mz_skelmage", "mz_poisonskull", "mz_eye", "mz_gargoyle", "mz_mimic", "mz_medusa", "mz_cerberus", "mz_horseman")
}
