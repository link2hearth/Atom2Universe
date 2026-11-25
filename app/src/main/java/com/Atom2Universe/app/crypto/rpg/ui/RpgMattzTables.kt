package com.Atom2Universe.app.crypto.rpg.ui

/** Fait par tools/pixel/convertir_mattz.py : ne pas modifier à la main. */
internal object RpgMattzTables {
    /** L'image de son coup où il porte (celle où il va le plus loin vers le héros). */
    val HITS = mapOf("mz_goblin" to 3, "mz_satyr" to 7, "mz_harpy" to 5, "mz_lizard" to 3, "mz_centaur" to 4, "mz_orc" to 2, "mz_minotaur" to 3, "mz_cyclops" to 9, "mz_gryphon" to 4, "mz_golem" to 10)
    /** Ceux qui ont un second coup : l'image où il porte. */
    val HITS2 = mapOf("mz_goblin" to 3, "mz_lizard" to 2, "mz_minotaur" to 2, "mz_cyclops" to 10, "mz_gryphon" to 2)
    /** Ceux qui ont une animation « touché ». */
    val HURT = setOf("mz_goblin", "mz_satyr", "mz_harpy", "mz_lizard", "mz_centaur", "mz_orc", "mz_minotaur", "mz_cyclops", "mz_gryphon", "mz_golem")
}
