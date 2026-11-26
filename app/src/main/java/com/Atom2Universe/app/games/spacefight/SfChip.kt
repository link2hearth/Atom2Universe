package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxChip
import com.Atom2Universe.app.games.pixel.PxKits
import com.Atom2Universe.app.games.pixel.PxMusic
import com.Atom2Universe.app.games.pixel.PxNoise
import com.Atom2Universe.app.games.pixel.PxSfx
import com.Atom2Universe.app.games.pixel.PxSong
import com.Atom2Universe.app.games.pixel.PxSound

/**
 * Le son du jeu. La musique passe par [PxMusic] (le moteur SCC du Studio, la puce des jeux de tir sur
 * MSX, et la batterie du Studio), qui suit l'intensité du combat. Les bruitages sont calculés ici, en
 * ondes carrées, triangles et bruit. Aucun fichier son, aucune dépendance Android : l'hôte ne fait que
 * vider [render].
 */
class SfChip(private val rate: Int = PxAudio.RATE) : PxChip {
    @Volatile var soundOn = true
    @Volatile var musicOn = true
    /** Vrai : les morceaux « classiques » ([SfClassic]) ; faux : les morceaux originaux. */
    @Volatile var classic = true

    fun sfx(s: Sfx) = fx.trigger(s.ordinal)
    fun music(track: Int) { tune.play(track); classicTune.play(track) }
    /** L'intensité de la musique, de 0 (calme) à 3 (déluge). */
    fun intensity(level: Int) { tune.intensity(level); classicTune.intensity(level) }

    private val tune = PxMusic(rate, SONGS)
    /** Les morceaux classiques passent par le Studio (piano électrique, flûte, orgue, cordes…), pas par la puce. */
    private val classicTune = PxMusic(rate, CLASSIC, studio = true)
    private val mixBuf = FloatArray(CHUNK)
    private val fx = PxSfx(rate, FX, PxNoise())

    override fun render(out: ShortArray, n: Int) {
        fx.start(soundOn)
        var done = 0
        while (done < n) {
            val count = minOf(n - done, CHUNK)
            mixBuf.fill(0f, 0, count)
            // Musique coupée : le morceau avance sans que les voix soient calculées.
            // Les deux avancent ensemble ; seul celui qu'on écoute est calculé.
            tune.mix(mixBuf, count, musicOn && !classic)
            classicTune.mix(mixBuf, count, musicOn && classic)
            if (soundOn) fx.mix(mixBuf, count)
            for (k in 0 until count) out[done + k] = PxSound.pcm(mixBuf[k])
            done += count
        }
    }

    companion object {
        private const val CHUNK = 256

        private fun bars(vararg b: String) = b.toList()

        /** 0 titre, 1-3 missions, 4 boss, 5 victoire, 6 échec. */
        private val SONGS = listOf(
            PxSong(112, true, "Am F C G Am F Dm E", bars(
                "e5 - - - c5 - - - a4 - - - c5 - e5 -", "f5 - - - c5 - - - a4 - - - c5 - - -",
                "g5 - - - e5 - - - c5 - - - e5 - g5 -", "d5 - - - b4 - - - g4 - - - b4 - - -",
                "a5 - - - e5 - - - c5 - - - e5 - a5 -", "c6 - - - a5 - - - f5 - - - a5 - - -",
                "a5 - - - f5 - - - d5 - - - f5 - a5 -", "g#5 - - - e5 - - - b4 - - - e5 - - -"), 2, 2, intArrayOf(80, 46, 38)),
            PxSong(150, true, "Am F C G Am F G E", bars(
                "a4 - c5 - e5 - - d5 c5 - a4 - c5 - - -", "a4 - c5 - f5 - - e5 c5 - a4 - c5 - - -",
                "g4 - c5 - e5 - - d5 e5 - g5 - e5 - - -", "d5 - - b4 g4 - b4 - d5 - - - b4 - - -",
                "e5 - - e5 d5 - c5 - a4 - c5 - e5 - a5 -", "a5 - - g5 f5 - - e5 f5 - a5 - c6 - - -",
                "b5 - - a5 g5 - - d5 g5 - b5 - d6 - - -", "e6 - - d6 b5 - g#5 - e5 - g#5 - b5 - e6 -"), 0, 0, intArrayOf(81, 6, 38)),
            PxSong(138, true, "Dm Bb F C Dm Bb Gm A", bars(
                "d5 - - - f5 - a5 - - - g5 - f5 - e5 -", "d5 - - - f5 - bb5 - - - a5 - f5 - d5 -",
                "c5 - - - f5 - a5 - - - c6 - a5 - f5 -", "e5 - - - g5 - c6 - - - bb5 - g5 - e5 -",
                "f5 - a5 - d6 - - - c6 - a5 - f5 - a5 -", "bb5 - - - a5 - f5 - d5 - f5 - bb5 - - -",
                "g5 - - - bb5 - d6 - - - bb5 - g5 - - -", "a5 - - - c#6 - e6 - - - c#6 - a5 - - -"), 3, 0, intArrayOf(80, 11, 38)),
            PxSong(160, true, "Em C D B Em C Am B", bars(
                "e5 - g5 - b5 - - a5 g5 - e5 - g5 - b5 -", "e5 - g5 - c6 - - b5 g5 - e5 - g5 - - -",
                "f#5 - a5 - d6 - - c6 a5 - f#5 - a5 - d6 -", "f#5 - - b5 d#6 - - - b5 - f#5 - d#5 - - -",
                "e6 - - d6 b5 - g5 - e5 - g5 - b5 - e6 -", "g6 - - e6 c6 - - g5 c6 - e6 - g6 - - -",
                "a5 - c6 - e6 - - c6 a5 - e5 - a5 - c6 -", "b5 - - - d#6 - f#6 - - - d#6 - b5 - - -"), 1, 3, intArrayOf(81, 6, 39)),
            PxSong(176, true, "Em Em F F Em Em G B", bars(
                "e5 e5 . e5 g5 . e5 . b5 . a5 . g5 . e5 .", "e5 e5 . e5 g5 . b5 . e6 - - . b5 . g5 .",
                "f5 f5 . f5 a5 . f5 . c6 . b5 . a5 . f5 .", "f5 f5 . f5 a5 . c6 . f6 - - . c6 . a5 .",
                "e5 . e6 . d6 . b5 . g5 . b5 . e6 . g6 .", "e6 - d6 - b5 - g5 - e5 - g5 - b5 - e6 -",
                "g5 . b5 . d6 . g6 . d6 . b5 . g5 . d5 .", "f#5 . b5 . d#6 . f#6 - - . d#6 . b5 . f#5 ."), 1, 1, intArrayOf(62, 6, 38)),
            PxSong(140, false, "C F G C", bars(
                "c5 . c5 c5 e5 - g5 - c6 - - - g5 - c6 -", "a5 - - - f5 - a5 - c6 - - - a5 - - -",
                "b5 - - - g5 - b5 - d6 - - - b5 - d6 -", "e6 - - - - - - - c6 - - - - - . ."), 2, 2, intArrayOf(56, 46, 38)),
            PxSong(100, false, "Am E", bars(
                "e5 - - - c5 - - - a4 - - - e4 - - -", "g#4 - - - e4 - - - b3 - - - - - . ."), 2, 2, intArrayOf(80, 46, 38)),
            // 7 : la tempête, rapide et tendue.
            PxSong(168, true, "Dm C Bb A Dm C Bb A", bars(
                "d5 - f5 - a5 - d6 - c6 - a5 - f5 - a5 -", "c5 - e5 - g5 - c6 - bb5 - g5 - e5 - g5 -",
                "bb4 - d5 - f5 - bb5 - a5 - f5 - d5 - f5 -", "a4 - c#5 - e5 - a5 - g5 - e5 - c#5 - e5 -",
                "d6 - - c6 a5 - - g5 f5 - a5 - d6 - f6 -", "e6 - - d6 c6 - - g5 e5 - g5 - c6 - e6 -",
                "f6 - - e6 d6 - - bb5 f5 - bb5 - d6 - f6 -", "e6 - c#6 - a5 - e5 - a5 - c#6 - e6 - a6 -"), 1, 1, intArrayOf(81, 6, 38)),
            // 8 : la ruche, qui bourdonne en mineur.
            PxSong(132, true, "Gm Eb F D Gm Eb Cm D", bars(
                "g4 - bb4 - d5 - g5 - - - f5 - d5 - bb4 -", "eb5 - - - g5 - bb5 - - - g5 - eb5 - - -",
                "f5 - a5 - c6 - - - a5 - f5 - c5 - - -", "d5 - f#5 - a5 - - - d6 - - - a5 - f#5 -",
                "g5 . g5 . bb5 . d6 - - - c6 - bb5 - a5 -", "bb5 - - g5 eb5 - g5 - bb5 - eb6 - - - - -",
                "c6 - - bb5 g5 - eb5 - c5 - eb5 - g5 - c6 -", "d6 - - - a5 - f#5 - d5 - f#5 - a5 - d6 -"), 3, 3, intArrayOf(80, 11, 38))
        )

        /** Les mêmes morceaux (tempo, basse, batterie, sons) sur les notes des répertoires classiques. */
        /** L'ambiance de chaque morceau classique : titre, trois missions, boss, victoire, échec, tempête, ruche. */
        private val MOODS = listOf(PxKits.ACTION, PxKits.ACTION, PxKits.BRIGHT, PxKits.ACTION, PxKits.ACTION, PxKits.BRIGHT, PxKits.WARM, PxKits.DARK, PxKits.DARK)
        private val CLASSIC = SONGS.mapIndexed { i, song -> SfClassic.ALL[i].over(song, MOODS[i]) }

        private fun p(at: Float, wave: Int, f0: Float, f1: Float, dur: Float, vol: Float, duty: Float = .5f) = PxSfx.Part(at, wave, f0, f1, dur, vol, duty)

        /** Dans l'ordre de [Sfx]. */
        private val FX: Array<Array<PxSfx.Part>> = arrayOf(
            /* SHOT */ arrayOf(p(0f, 0, 1150f, 520f, .045f, .045f, .25f)),
            /* HIT */ arrayOf(p(0f, 2, 6000f, 3000f, .03f, .06f)),
            /* BOOM_S */ arrayOf(p(0f, 2, 2400f, 400f, .17f, .2f)),
            /* BOOM_M */ arrayOf(p(0f, 2, 1500f, 160f, .32f, .27f), p(0f, 1, 130f, 45f, .25f, .22f)),
            /* BOOM_L */ arrayOf(p(0f, 2, 1000f, 70f, .75f, .34f), p(0f, 1, 100f, 30f, .6f, .3f), p(.1f, 2, 500f, 60f, .5f, .2f)),
            /* PICK */ arrayOf(p(0f, 0, 660f, 660f, .06f, .14f), p(.06f, 0, 990f, 990f, .09f, .14f)),
            /* POWER */ arrayOf(p(0f, 0, 523f, 523f, .055f, .15f), p(.055f, 0, 659f, 659f, .055f, .15f), p(.11f, 0, 784f, 784f, .055f, .15f), p(.165f, 0, 1047f, 1047f, .14f, .15f)),
            /* MEDAL */ arrayOf(p(0f, 0, 1319f, 1319f, .03f, .07f, .25f), p(.03f, 0, 1760f, 1760f, .05f, .07f, .25f)),
            /* GRAZE */ arrayOf(p(0f, 0, 2600f, 3200f, .018f, .04f, .125f)),
            /* BOMB */ arrayOf(p(0f, 2, 300f, 5000f, .35f, .3f), p(.3f, 2, 4000f, 90f, .8f, .3f), p(0f, 1, 420f, 36f, 1f, .32f)),
            /* DIE */ arrayOf(p(0f, 0, 640f, 55f, .6f, .22f), p(0f, 2, 1800f, 120f, .5f, .26f)),
            /* WARN */ arrayOf(p(0f, 0, 440f, 440f, .16f, .16f), p(.2f, 0, 349f, 349f, .16f, .16f), p(.4f, 0, 440f, 440f, .16f, .16f), p(.6f, 0, 349f, 349f, .16f, .16f), p(.8f, 0, 440f, 440f, .16f, .16f), p(1f, 0, 349f, 349f, .3f, .16f)),
            /* BEAM */ arrayOf(p(0f, 0, 1900f, 1100f, .42f, .14f, .125f), p(0f, 2, 5000f, 2500f, .42f, .08f)),
            /* UI */ arrayOf(p(0f, 0, 880f, 880f, .04f, .12f)),
            /* START */ arrayOf(p(0f, 0, 392f, 392f, .06f, .15f), p(.06f, 0, 523f, 523f, .06f, .15f), p(.12f, 0, 659f, 659f, .06f, .15f), p(.18f, 0, 784f, 784f, .06f, .15f), p(.24f, 0, 1047f, 1047f, .2f, .15f)),
            /* CLEAR */ arrayOf(p(0f, 0, 784f, 784f, .08f, .13f), p(.08f, 0, 1047f, 1047f, .2f, .13f)),
            /* FAIL */ arrayOf(p(0f, 0, 330f, 110f, .7f, .16f)),
            /* EXTEND */ arrayOf(p(0f, 0, 1047f, 1047f, .07f, .15f), p(.07f, 0, 1319f, 1319f, .07f, .15f), p(.14f, 0, 1568f, 1568f, .07f, .15f), p(.21f, 0, 2093f, 2093f, .2f, .15f)),
            /* CANCEL */ arrayOf(p(0f, 0, 1500f, 2800f, .3f, .1f, .25f), p(0f, 2, 8000f, 9000f, .25f, .07f)),
            /* BACK */ arrayOf(p(0f, 0, 440f, 440f, .04f, .12f)),
            // Un rayon se charge : une montée qui dit « attention » avant le coup.
            /* CHARGE */ arrayOf(p(0f, 0, 260f, 1250f, .55f, .085f, .25f), p(0f, 1, 130f, 620f, .55f, .1f)),
            /* ZAP */ arrayOf(p(0f, 2, 7000f, 3200f, .05f, .045f), p(0f, 0, 1900f, 900f, .04f, .025f, .125f)),
            /* SQUAD */ arrayOf(p(0f, 0, 784f, 784f, .05f, .12f), p(.05f, 0, 988f, 988f, .05f, .12f), p(.1f, 0, 1175f, 1175f, .05f, .12f), p(.15f, 0, 1568f, 1568f, .16f, .12f)),
            /* NOVA */ arrayOf(p(0f, 2, 3200f, 300f, .2f, .12f), p(0f, 1, 300f, 80f, .18f, .13f)),
            /* TINK */ arrayOf(p(0f, 0, 2400f, 2300f, .03f, .05f, .125f))
        )

        init { require(FX.size == Sfx.entries.size) }
    }
}
