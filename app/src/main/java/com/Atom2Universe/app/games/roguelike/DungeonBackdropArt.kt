package com.Atom2Universe.app.games.roguelike

/** Le lieu d'un combat : il choisit le fond ([DgBackdrop]), la musique et une partie du bestiaire. */
enum class DungeonBackdrop(val outdoor: Boolean = false, val jungle: Boolean = false, val night: Boolean = false) {
    DUNGEON, INN, MEADOW_DAY(true), MEADOW_NIGHT(true, night = true),
    JUNGLE_DAY(true, jungle = true), JUNGLE_NIGHT(true, jungle = true, night = true),
    WHEAT_DAY(true), WHEAT_NIGHT(true, night = true),
    BATTLEFIELD_DAY(true), BATTLEFIELD_NIGHT(true, night = true),
    CEMETERY_DAY(true), CEMETERY_NIGHT(true, night = true), CRYPT, LIBRARY, MINE,
    MONASTERY_DAY(true), MONASTERY_NIGHT(true, night = true), SPACESHIP,
    PIRATE_DECK_DAY(true), PIRATE_DECK_NIGHT(true, night = true), CAPTAIN_CABIN
}
