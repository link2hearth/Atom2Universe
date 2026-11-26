package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxChip
import com.Atom2Universe.app.games.pixel.PxKits
import com.Atom2Universe.app.games.pixel.PxMusic
import com.Atom2Universe.app.games.pixel.PxSound

/**
 * La musique « classique » du donjon : les répertoires de [DgClassic], joués par [PxMusic] avec les sons du Studio,
 * dans une sortie son à elle ([PxAudio]). La musique originale du donjon reste celle de [DungeonProceduralMusic].
 */
internal class DgChip(rate: Int = PxAudio.RATE) : PxChip {
    private val tune = PxMusic(rate, SONGS, studio = true)
    private val mixBuf = FloatArray(CHUNK)

    /** Le morceau à jouer (voir [track]), -1 pour le silence. Une exploration est calme, un combat pousse. */
    fun music(track: Int) {
        tune.play(track)
        tune.intensity(if (track in BATTLE_FIRST until VICTORY) 2 else 1)
    }

    override fun render(out: ShortArray, n: Int) {
        var done = 0
        while (done < n) {
            val count = minOf(n - done, CHUNK)
            mixBuf.fill(0f, 0, count)
            tune.mix(mixBuf, count, true)
            for (k in 0 until count) out[done + k] = PxSound.pcm(mixBuf[k])
            done += count
        }
    }

    companion object {
        private const val CHUNK = 256
        private const val BATTLE_FIRST = 6
        const val VICTORY = 10
        const val DEFEAT = 11

        /** Le morceau d'une scène : l'exploration de chaque région, ou son combat (les refuges se battent comme dehors). */
        fun track(region: DungeonSoundtrack.Region, mode: DungeonProceduralMusic.Mode): Int = when (mode) {
            DungeonProceduralMusic.Mode.EXPLORE -> region.ordinal
            DungeonProceduralMusic.Mode.BATTLE -> BATTLE_FIRST + when (region) {
                DungeonSoundtrack.Region.OUTDOOR, DungeonSoundtrack.Region.HAVEN -> 0
                DungeonSoundtrack.Region.CAVERN, DungeonSoundtrack.Region.CRYPT -> 1
                DungeonSoundtrack.Region.PIRATE -> 2
                DungeonSoundtrack.Region.SPACE -> 3
            }
            DungeonProceduralMusic.Mode.VICTORY -> VICTORY
            DungeonProceduralMusic.Mode.DEFEAT -> DEFEAT
            DungeonProceduralMusic.Mode.SILENT -> -1
        }

        /** Aux numéros de [track] : dehors, caverne, crypte, pirates, refuges, vaisseau, puis les quatre combats, la victoire, la défaite. */
        private val SONGS = listOf(
            DgClassic.Outdoor.song(120, true, 0, 0, PxKits.BRIGHT),
            DgClassic.Cavern.song(108, true, 2, 2, PxKits.DARK),
            DgClassic.Crypt.song(100, true, 2, 2, PxKits.DARK),
            DgClassic.Pirate.song(126, true, 3, 3, PxKits.RAG),
            DgClassic.Haven.song(104, true, 2, 2, PxKits.WARM),
            DgClassic.Space.song(112, true, 4, 5, PxKits.WARM),
            DgClassic.Skirmish.song(156, true, 1, 1, PxKits.ACTION),
            DgClassic.Depths.song(150, true, 3, 5, PxKits.DARK),
            DgClassic.Boarding.song(160, true, 3, 3, PxKits.ACTION),
            DgClassic.Pursuit.song(168, true, 1, 1, PxKits.ACTION),
            DgClassic.Victory.song(140, false, 2, 2, PxKits.BRIGHT),
            DgClassic.Defeat.song(96, false, 2, 2, PxKits.WARM)
        )
    }
}
