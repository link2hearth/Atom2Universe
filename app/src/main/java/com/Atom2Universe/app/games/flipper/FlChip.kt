package com.Atom2Universe.app.games.flipper

import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxChip
import com.Atom2Universe.app.games.pixel.PxKits
import com.Atom2Universe.app.games.pixel.PxMusic
import com.Atom2Universe.app.games.pixel.PxNoise
import com.Atom2Universe.app.games.pixel.PxSfx
import com.Atom2Universe.app.games.pixel.PxSong
import com.Atom2Universe.app.games.pixel.PxSound

/**
 * Le son du flipper. La musique passe par [PxMusic] (le moteur SCC et la batterie du Studio), qui suit
 * l'intensité de la partie. Les bruitages sont calculés ici, en ondes carrées, triangles et bruit. Aucun
 * fichier son, aucune dépendance Android : l'hôte ne fait que vider [render].
 */
class FlChip(private val rate: Int = PxAudio.RATE) : PxChip {
    @Volatile var soundOn = true
    @Volatile var musicOn = true
    /** Vrai : les morceaux « classiques » ([FlClassic]) ; faux : les morceaux originaux. */
    @Volatile var classic = true

    fun sfx(s: FlSfx) = fx.trigger(s.ordinal)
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

        /** 0 accueil, 1 Sous-bois, 2 multibille, 3 fin de partie, 4 Crypte, 5 Abysses, 6 Forge, 7 Cosmos. */
        private val SONGS = listOf(
            PxSong(104, true, "C Am F G C Am Dm G", bars(
                "e5 - - - g5 - - - c6 - - - g5 - e5 -", "e5 - - - a5 - - - c6 - - - a5 - - -",
                "f5 - - - a5 - - - c6 - - - a5 - f5 -", "d5 - - - g5 - - - b5 - - - g5 - - -",
                "g5 - - - c6 - - - e6 - - - c6 - g5 -", "a5 - - - c6 - - - e6 - - - c6 - - -",
                "f5 - - - a5 - - - d6 - - - a5 - f5 -", "g5 - - - b5 - - - d6 - - - - - . ."), 2, 2, intArrayOf(80, 46, 38)),
            PxSong(132, true, "C G Am Em F C Dm G C G Am Em F G C C", bars(
                "e5 - g5 - c6 - g5 - e5 - g5 - c6 - - -", "d5 - g5 - b5 - g5 - d5 - g5 - b5 - - -",
                "c5 - e5 - a5 - e5 - c5 - e5 - a5 - g5 -", "g5 - - - e5 - - - b4 - - - e5 - - -",
                "f5 - a5 - c6 - a5 - f5 - a5 - c6 - d6 -", "e6 - - - c6 - - - g5 - - - c6 - - -",
                "d5 - f5 - a5 - d6 - - - c6 - a5 - f5 -", "g5 - - - b5 - - - d6 - - - b5 - g5 -",
                "c6 - c6 - e6 - c6 - g5 - - - e5 - g5 -", "b5 - b5 - d6 - b5 - g5 - - - d5 - g5 -",
                "a5 - a5 - c6 - a5 - e5 - - - c5 - e5 -", "g5 - e5 - b4 - e5 - g5 - b5 - g5 - e5 -",
                "a5 - - g5 f5 - - e5 f5 - a5 - c6 - - -", "b5 - - a5 g5 - - f#5 g5 - b5 - d6 - - -",
                "e6 - d6 - c6 - g5 - e5 - g5 - c6 - e6 -", "c6 - - - - - - - g5 - - - c6 - . ."), 0, 0, intArrayOf(73, 46, 38)),
            PxSong(168, true, "Am Am F G Am Am F E", bars(
                "a5 . a5 . c6 . a5 . e5 . a5 . c6 . e6 .", "a5 . c6 . e6 . c6 . a5 . e5 . a5 . c6 .",
                "f5 . a5 . c6 . a5 . f5 . a5 . c6 . f6 .", "g5 . b5 . d6 . b5 . g5 . b5 . d6 . g6 .",
                "e6 - d6 - c6 - a5 - e5 - a5 - c6 - e6 -", "a6 - - - e6 - - - c6 - - - a5 - - -",
                "f6 - e6 - c6 - a5 - f5 - a5 - c6 - f6 -", "e6 . g#5 . b5 . e6 . g#6 - - . e6 . b5 ."), 1, 1, intArrayOf(62, 6, 39)),
            PxSong(100, false, "Am E", bars(
                "e5 - - - c5 - - - a4 - - - e4 - - -", "g#4 - - - e4 - - - b3 - - - - - . ."), 2, 2, intArrayOf(80, 46, 38)),
            // 4 : la Crypte, une marche à l'orgue en ré mineur.
            PxSong(120, true, "Dm Gm Bb A Dm Gm A Dm", bars(
                "d5 - - - a4 - - - d5 - e5 - f5 - - -", "g5 - - - f5 - e5 - d5 - - - bb4 - - -",
                "f5 - - - d5 - - - bb4 - c5 - d5 - - -", "e5 - - - c#5 - - - a4 - - - . . . .",
                "a5 - - - f5 - - - d5 - f5 - a5 - - -", "bb5 - - - a5 - g5 - f5 - - - d5 - - -",
                "e5 - f5 - g5 - - - f5 - e5 - c#5 - - -", "d5 - - - - - - - a4 - - - d5 - . ."), 0, 0, intArrayOf(19, 11, 38)),
            // 5 : les Abysses, de longues notes qui ondulent.
            PxSong(104, true, "Em C D Bm Em C Am B", bars(
                "b4 - - - e5 - - - g5 - - - f#5 - e5 -", "e5 - - - - - - - g5 - - - c6 - - -",
                "a5 - - - f#5 - - - d5 - - - f#5 - a5 -", "b5 - - - - - - - f#5 - - - d5 - - -",
                "g5 - - - b5 - - - e6 - - - d6 - b5 -", "c6 - - - b5 - - - g5 - - - e5 - - -",
                "a5 - - - c6 - - - e5 - - - a5 - - -", "f#5 - - - d#5 - - - b4 - - - . . . ."), 2, 2, intArrayOf(11, 46, 33)),
            // 6 : la Forge, des coups de marteau en do mineur.
            PxSong(152, true, "Cm Cm Ab Bb Cm Cm Ab G", bars(
                "c5 . c5 . eb5 . c5 . g5 - - . f5 . eb5 .", "c5 . c5 . eb5 . g5 . c6 - - . bb5 . g5 .",
                "ab5 - - . g5 . f5 . eb5 - - . c5 . eb5 .", "f5 - - . eb5 . d5 . bb4 - - . d5 . f5 .",
                "g5 . g5 . c6 . g5 . eb6 - - . d6 . c6 .", "bb5 - g5 - eb5 - g5 - bb5 - c6 - d6 - - -",
                "eb6 - - . d6 . c6 . ab5 - - . g5 . f5 .", "g5 - - . b5 . d6 . g6 - - - . . . ."), 3, 3, intArrayOf(62, 81, 39)),
            // 7 : le Cosmos, des sauts d'étoile en mi majeur.
            PxSong(160, true, "E C#m A B E C#m F#m B", bars(
                "e5 - b5 - g#5 - e5 - b5 - - - g#5 - e6 -", "e6 - c#6 - g#5 - e5 - c#6 - - - g#5 - e5 -",
                "a5 - c#6 - e6 - - - c#6 - a5 - e5 - c#6 -", "d#6 - - - b5 - f#5 - d#5 - f#5 - b5 - - -",
                "g#5 - b5 - e6 - g#6 - - - f#6 - e6 - b5 -", "c#6 - e6 - g#6 - - - e6 - c#6 - g#5 - - -",
                "f#5 - a5 - c#6 - f#6 - - - e6 - c#6 - a5 -", "b5 - - - d#6 - - - f#6 - - - . . . ."), 1, 1, intArrayOf(80, 6, 38))
        )

        /** Le morceau de chaque monde, dans l'ordre de [FlTable] (Crypte, Sous-bois, Abysses, Forge, Cosmos). */
        val WORLD_TRACKS = intArrayOf(4, 1, 5, 6, 7)

        /** Les mêmes morceaux (tempo, basse, batterie, sons) sur les notes des répertoires classiques. */
        /** L'ambiance de chaque morceau classique : accueil, Sous-bois, multibille, fin, Crypte, Abysses, Forge, Cosmos. */
        private val MOODS = listOf(PxKits.BRIGHT, PxKits.BRIGHT, PxKits.RAG, PxKits.WARM, PxKits.DARK, PxKits.WARM, PxKits.DARK, PxKits.BRIGHT)
        private val CLASSIC = SONGS.mapIndexed { i, song -> FlClassic.ALL[i].over(song, MOODS[i]) }

        private fun p(at: Float, wave: Int, f0: Float, f1: Float, dur: Float, vol: Float, duty: Float = .5f) = PxSfx.Part(at, wave, f0, f1, dur, vol, duty)

        /** Dans l'ordre de [FlSfx]. */
        private val FX: Array<Array<PxSfx.Part>> = arrayOf(
            /* FLIP */ arrayOf(p(0f, 2, 2400f, 900f, .03f, .09f), p(0f, 1, 180f, 90f, .04f, .14f)),
            /* BUMP */ arrayOf(p(0f, 0, 220f, 660f, .05f, .15f), p(0f, 2, 3000f, 1500f, .04f, .09f)),
            /* SLING */ arrayOf(p(0f, 0, 520f, 260f, .05f, .13f), p(0f, 2, 2200f, 1200f, .03f, .08f)),
            /* WALL */ arrayOf(p(0f, 2, 5000f, 2500f, .02f, .05f)),
            /* TARGET */ arrayOf(p(0f, 0, 880f, 440f, .06f, .14f), p(0f, 2, 2000f, 800f, .05f, .09f)),
            /* BANK */ arrayOf(p(0f, 0, 523f, 523f, .06f, .14f), p(.06f, 0, 659f, 659f, .06f, .14f), p(.12f, 0, 784f, 784f, .06f, .14f), p(.18f, 0, 1047f, 1047f, .16f, .14f)),
            /* LANE */ arrayOf(p(0f, 0, 988f, 988f, .05f, .12f), p(.05f, 0, 1319f, 1319f, .08f, .12f)),
            /* LANES */ arrayOf(p(0f, 0, 784f, 784f, .05f, .13f), p(.05f, 0, 988f, 988f, .05f, .13f), p(.1f, 0, 1175f, 1175f, .05f, .13f), p(.15f, 0, 1568f, 1568f, .18f, .13f)),
            /* SPIN */ arrayOf(p(0f, 0, 1568f, 1568f, .025f, .06f, .25f)),
            /* HOLE */ arrayOf(p(0f, 1, 300f, 80f, .25f, .24f), p(0f, 0, 400f, 200f, .2f, .07f)),
            /* EJECT */ arrayOf(p(0f, 2, 800f, 3000f, .08f, .13f), p(0f, 1, 120f, 240f, .08f, .2f)),
            /* LAUNCH */ arrayOf(p(0f, 2, 400f, 2600f, .22f, .13f), p(0f, 1, 90f, 220f, .2f, .18f)),
            /* RAMP */ arrayOf(p(0f, 0, 300f, 1200f, .3f, .08f, .25f), p(0f, 2, 1500f, 4000f, .3f, .05f)),
            /* DRAIN */ arrayOf(p(0f, 0, 440f, 110f, .5f, .15f), p(.1f, 1, 220f, 55f, .5f, .2f)),
            /* SAVE */ arrayOf(p(0f, 0, 660f, 660f, .07f, .13f), p(.07f, 0, 880f, 880f, .07f, .13f), p(.14f, 0, 1320f, 1320f, .14f, .13f)),
            /* MISSION */ arrayOf(p(0f, 0, 392f, 392f, .06f, .14f), p(.06f, 0, 523f, 523f, .06f, .14f), p(.12f, 0, 659f, 659f, .06f, .14f), p(.18f, 0, 784f, 784f, .06f, .14f), p(.24f, 0, 1047f, 1047f, .22f, .14f)),
            /* DONE */ arrayOf(p(0f, 0, 784f, 784f, .07f, .14f), p(.07f, 0, 988f, 988f, .07f, .14f), p(.14f, 0, 1175f, 1175f, .07f, .14f), p(.21f, 0, 1568f, 1568f, .3f, .14f), p(.21f, 1, 392f, 392f, .3f, .14f)),
            /* LOCK */ arrayOf(p(0f, 0, 330f, 330f, .08f, .14f), p(.08f, 0, 440f, 440f, .08f, .14f), p(.16f, 2, 1200f, 300f, .12f, .12f)),
            /* MULTI */ arrayOf(p(0f, 0, 300f, 1500f, .4f, .14f), p(.4f, 0, 300f, 1500f, .4f, .14f), p(.8f, 0, 300f, 1800f, .5f, .14f), p(0f, 2, 600f, 4000f, 1.3f, .06f)),
            /* JACKPOT */ arrayOf(p(0f, 0, 1047f, 1047f, .06f, .15f), p(.06f, 0, 1319f, 1319f, .06f, .15f), p(.12f, 0, 1568f, 1568f, .06f, .15f), p(.18f, 0, 2093f, 2093f, .3f, .15f), p(0f, 2, 4000f, 800f, .3f, .08f)),
            /* SUPER */ arrayOf(p(0f, 0, 523f, 523f, .07f, .15f), p(.07f, 0, 784f, 784f, .07f, .15f), p(.14f, 0, 1047f, 1047f, .07f, .15f), p(.21f, 0, 1568f, 1568f, .07f, .15f), p(.28f, 0, 2093f, 2093f, .5f, .15f), p(0f, 2, 300f, 6000f, .8f, .1f)),
            /* EXTRA */ arrayOf(p(0f, 0, 1047f, 1047f, .07f, .15f), p(.07f, 0, 1319f, 1319f, .07f, .15f), p(.14f, 0, 1568f, 1568f, .07f, .15f), p(.21f, 0, 2093f, 2093f, .2f, .15f), p(.41f, 0, 2637f, 2637f, .3f, .15f)),
            /* BONUS */ arrayOf(p(0f, 0, 784f, 784f, .06f, .12f), p(.06f, 0, 988f, 988f, .06f, .12f), p(.12f, 0, 1175f, 1175f, .12f, .12f)),
            /* OVER */ arrayOf(p(0f, 0, 330f, 110f, .7f, .16f)),
            /* UI */ arrayOf(p(0f, 0, 880f, 880f, .04f, .12f)),
            /* BACK */ arrayOf(p(0f, 0, 440f, 440f, .04f, .12f))
        )

        init { require(FX.size == FlSfx.entries.size) }
    }
}
