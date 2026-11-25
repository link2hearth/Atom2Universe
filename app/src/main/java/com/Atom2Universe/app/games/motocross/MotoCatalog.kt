package com.Atom2Universe.app.games.motocross

import com.Atom2Universe.app.R

/** La liste des pistes du jeu, avec leurs temps de médaille. */
internal object MotoCatalog {
    /**
     * [gold] et [silver] : temps à battre, en secondes. Ils sont calés sur le robot
     * (MotoRobotBench), qui roule à peu près un tiers plus vite qu'un bon joueur.
     */
    class Entry(val id: String, val nameRes: Int, val build: () -> MotoTrack, val gold: Float, val silver: Float)

    val tracks = listOf(
        Entry("hills", R.string.motocross_track_hills, MotoTracks::hills, 50f, 65f),
        Entry("yard", R.string.motocross_track_yard, MotoTracks::yard, 35f, 55f),
        Entry("deck", R.string.motocross_track_deck, MotoTracks::doubleDeck, 24f, 32f),
    )

    /** Les numéros des deux courses sans fin, juste après les pistes : la rapide, puis le trial. */
    val ENDLESS: Int get() = tracks.size
    val TRIAL: Int get() = tracks.size + 1

    const val BRONZE = 1
    const val SILVER = 2
    const val GOLD = 3

    /** L'or demande aussi un passage sans chute ; l'argent en tolère trois. */
    fun medal(entry: Entry, seconds: Float, faults: Int): Int = when {
        seconds <= entry.gold && faults == 0 -> GOLD
        seconds <= entry.silver && faults <= 3 -> SILVER
        else -> BRONZE
    }
}
