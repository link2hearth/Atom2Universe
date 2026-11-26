package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxChip
import com.Atom2Universe.app.games.pixel.PxKit
import com.Atom2Universe.app.games.pixel.PxKits
import com.Atom2Universe.app.games.pixel.PxMusic
import com.Atom2Universe.app.games.pixel.PxNoise
import com.Atom2Universe.app.games.pixel.PxSfx
import com.Atom2Universe.app.games.pixel.PxSong
import com.Atom2Universe.app.games.pixel.PxSound

/**
 * Le son de Survivor. La musique passe par [PxMusic] en mode Studio (le synthé, la batterie, la réverbération et
 * l'écho du Studio, la pompe sur la grosse caisse), qui suit l'intensité de la partie ; chaque boucle a son morceau.
 * Les bruitages sont calculés ici. Aucun fichier son : l'hôte ne fait que vider [render].
 */
class SvChip(private val rate: Int = PxAudio.RATE) : PxChip {
    @Volatile var soundOn = true
    @Volatile var musicOn = true
    /** Vrai : les morceaux « classiques » ([SvClassic]) ; faux : les morceaux originaux. */
    var classic = true
        set(v) { field = v; tune.library(if (v) CLASSIC else SONGS) }

    fun sfx(s: SvSfx) = fx.trigger(s.ordinal)
    fun music(track: Int) = tune.play(track)
    /** L'intensité de la musique, de 0 (calme) à 3 (déluge). */
    fun intensity(level: Int) = tune.intensity(level)

    private val tune = PxMusic(rate, CLASSIC, studio = true)
    private val mixBuf = FloatArray(CHUNK)
    private val fx = PxSfx(rate, FX, PxNoise())

    override fun render(out: ShortArray, n: Int) {
        fx.start(soundOn)
        var done = 0
        while (done < n) {
            val count = minOf(n - done, CHUNK)
            mixBuf.fill(0f, 0, count)
            // Musique coupée : le morceau avance sans que les voix soient calculées.
            tune.mix(mixBuf, count, musicOn)
            if (soundOn) fx.mix(mixBuf, count)
            for (k in 0 until count) out[done + k] = PxSound.pcm(mixBuf[k])
            done += count
        }
    }

    companion object {
        const val TRACKS = 12
        private const val CHUNK = 256

        private fun bars(vararg b: String) = b.toList()

        /** 0 accueil, 1 à 3 et 7 à 11 boucles, 4 boss, 5 victoire, 6 défaite. */
        private val SONGS = listOf(
            PxSong(104, true, "Dm Bb F C Dm Bb Gm A", bars(
                "d5 - - - f5 - - - a5 - - - f5 - d5 -", "d5 - - - f5 - - - bb5 - - - f5 - - -",
                "c5 - - - f5 - - - a5 - - - c6 - a5 -", "g5 - - - e5 - - - c5 - - - e5 - - -",
                "a5 - - - f5 - - - d5 - - - f5 - a5 -", "bb5 - - - g5 - - - d5 - - - g5 - - -",
                "g5 - - - bb5 - - - d6 - - - bb5 - g5 -", "a5 - - - c#6 - - - e6 - - - - - - -"), 2, 5, intArrayOf(80, 46, 38), PxKit("bell", "pluck", "sub", "glass_pad")),
            PxSong(144, true, "C G Am F C G F G", bars(
                "e5 - g5 - c6 - - b5 g5 - e5 - g5 - - -", "d5 - g5 - b5 - - a5 g5 - d5 - g5 - - -",
                "e5 - a5 - c6 - - b5 a5 - e5 - a5 - c6 -", "f5 - a5 - c6 - - a5 f5 - c5 - f5 - - -",
                "g5 - - g5 e5 - c5 - e5 - g5 - c6 - e6 -", "d6 - - b5 g5 - - d5 g5 - b5 - d6 - - -",
                "c6 - - a5 f5 - - c5 f5 - a5 - c6 - - -", "b5 - - g5 d5 - g5 - b5 - d6 - g6 - - -"), 4, 4, intArrayOf(81, 6, 38), PxKit("lead", "kalimba", "pick_bass", "pad")),
            PxSong(132, true, "Em C Am B Em C D B", bars(
                "e5 - - - g5 - b5 - - - a5 - g5 - f#5 -", "e5 - - - g5 - c6 - - - b5 - g5 - e5 -",
                "a5 - - - c6 - e6 - - - c6 - a5 - e5 -", "f#5 - - - b5 - d#6 - - - b5 - f#5 - - -",
                "g5 - b5 - e6 - - - d6 - b5 - g5 - b5 -", "c6 - - - b5 - g5 - e5 - g5 - c6 - - -",
                "d6 - - - a5 - f#5 - d5 - f#5 - a5 - d6 -", "b5 - - - d#6 - f#6 - - - d#6 - b5 - - -"), 3, 5, intArrayOf(80, 11, 38), PxKit("bell", "arp", "sub", "drone")),
            PxSong(156, true, "Am Am F G Am Am Dm E", bars(
                "a4 a4 . a4 c5 . e5 . a5 . g5 . e5 . c5 .", "a4 a4 . a4 c5 . e5 . a5 - - . e5 . c5 .",
                "f4 f4 . f4 a4 . c5 . f5 . e5 . c5 . a4 .", "g4 g4 . g4 b4 . d5 . g5 - - . d5 . b4 .",
                "a5 . e5 . c6 . a5 . e5 . a5 . c6 . e6 .", "e6 - d6 - c6 - a5 - e5 - a5 - c6 - e6 -",
                "d5 . f5 . a5 . d6 . a5 . f5 . d5 . a4 .", "e5 . g#5 . b5 . e6 - - . b5 . g#5 . e5 ."), 1, 4, intArrayOf(81, 6, 39), PxKit("brass", "acid", "octave_bass", "strings")),
            PxSong(172, true, "Dm Dm Eb Eb Dm Dm F A", bars(
                "d5 d5 . d5 f5 . d5 . a5 . g5 . f5 . d5 .", "d5 d5 . d5 f5 . a5 . d6 - - . a5 . f5 .",
                "eb5 eb5 . eb5 g5 . eb5 . bb5 . a5 . g5 . eb5 .", "eb5 eb5 . eb5 g5 . bb5 . eb6 - - . bb5 . g5 .",
                "d5 . d6 . c6 . a5 . f5 . a5 . d6 . f6 .", "d6 - c6 - a5 - f5 - d5 - f5 - a5 - d6 -",
                "f5 . a5 . c6 . f6 . c6 . a5 . f5 . c5 .", "e5 . a5 . c#6 . e6 - - . c#6 . a5 . e5 ."), 1, 1, intArrayOf(62, 6, 38), PxKit("lead", "acid", "wobble", "strings")),
            PxSong(140, false, "F G C C", bars(
                "f5 . a5 . c6 - a5 - c6 - - - f6 - - -", "g5 . b5 . d6 - b5 - d6 - - - g6 - - -",
                "c6 . e6 . g6 - e6 - g6 - - - c7 - - -", "c7 - - - - - - - g6 - - - c6 - . ."), 2, 2, intArrayOf(56, 46, 38), PxKit("bell", "pluck", "bass", "pad")),
            PxSong(96, false, "Dm A", bars(
                "f5 - - - d5 - - - a4 - - - f4 - - -", "e4 - - - c#4 - - - a3 - - - - - . ."), 2, 2, intArrayOf(80, 46, 38), PxKit("tines", "pluck", "sub", "pad")),
            // 7 : les Abysses, de longues notes qui ondulent en sol mineur.
            PxSong(108, true, "Gm Eb Bb F Gm Eb Cm D", bars(
                "d5 - - - g5 - - - bb5 - - - a5 - g5 -", "g5 - - - - - - - eb5 - - - bb4 - - -",
                "f5 - - - d5 - - - bb4 - - - d5 - f5 -", "a5 - - - - - - - c6 - - - a5 - - -",
                "bb5 - - - a5 - g5 - d5 - - - g5 - - -", "g5 - - - f5 - eb5 - bb4 - - - eb5 - - -",
                "c5 - eb5 - g5 - - - c6 - - - bb5 - g5 -", "f#5 - - - a5 - - - d6 - - - . . . ."), 2, 5, intArrayOf(11, 46, 33),
                PxKit("tines", "kalimba", "sub", "glass_pad")),
            // 8 : le Donjon, une marche héroïque en si bémol.
            PxSong(126, true, "Bb F Gm Eb Bb F Eb F", bars(
                "bb4 - - bb4 d5 - - - f5 - - - bb5 - - -", "a5 - - - g5 - f5 - c5 - - - f5 - - -",
                "g5 - - g5 bb5 - - - d6 - - - bb5 - g5 -", "eb5 - - - g5 - bb5 - - - g5 - eb5 - - -",
                "f5 - - f5 bb5 - - - d6 - - - f6 - - -", "f6 - - - eb6 - d6 - c6 - - - a5 - - -",
                "bb5 - - - g5 - eb5 - g5 - - - bb5 - - -", "c6 - - - a5 - - - f5 - - - . . . ."), 0, 0, intArrayOf(56, 46, 38),
                PxKit("brass", "harpsichord", "bass", "strings")),
            // 9 : la Jungle, des percussions qui sautillent en ré dorien.
            PxSong(138, true, "Dm G Dm G Am G F Am", bars(
                "d5 . f5 . . a5 . f5 g5 . . a5 . c6 . a5", "b5 . . g5 . d5 . g5 b5 . d6 . b5 . g5 .",
                "a5 . . f5 . d5 . f5 a5 . c6 . d6 - - .", "d6 . b5 . g5 . b5 . d6 . . b5 g5 - - .",
                "e5 . e5 . a5 . c6 . e6 . . c6 a5 . e5 .", "d5 . d5 . g5 . b5 . d6 . . b5 g5 . d5 .",
                "c5 . f5 . a5 . c6 . a5 . f5 . c6 . a5 .", "a5 . e5 . c5 . e5 . a5 - - - . . . ."), 3, 3, intArrayOf(12, 11, 38),
                PxKit("mallet", "kalimba", "pick_bass", "fifth_pad")),
            // 10 : les Bonbons, une ritournelle qui rebondit en fa.
            PxSong(150, true, "F Dm Bb C F Dm Gm C", bars(
                "c5 - f5 - a5 - f5 - c6 - - - a5 - - -", "d5 - f5 - a5 - d6 - c6 - a5 - f5 - - -",
                "bb5 - a5 - g5 - f5 - d5 - f5 - bb5 - - -", "c6 - - - g5 - e5 - g5 - - - c6 - - -",
                "f6 - - - c6 - a5 - c6 - - - f6 - - -", "e6 - d6 - a5 - f5 - a5 - d6 - f6 - - -",
                "g6 - f6 - d6 - bb5 - g5 - bb5 - d6 - - -", "e6 - - - g6 - - - c6 - - - . . . ."), 4, 4, intArrayOf(10, 8, 33),
                PxKit("arcade", "bell", "octave_bass", "glass_pad")),
            // 11 : le Néant, étrange et suspendu en si mineur.
            PxSong(120, true, "Bm C Bm C G F# Em F#", bars(
                "b4 - - - c5 - - - b4 - - - f#5 - - -", "e5 - - - - - - - g5 - - - e5 - c5 -",
                "d5 - - - c#5 - - - b4 - d5 - f#5 - - -", "g5 - - - e5 - - - c6 - - - b5 - - -",
                "b5 - - - d6 - - - g5 - - - b5 - - -", "a#5 - - - f#5 - - - c#6 - - - a#5 - - -",
                "g5 - - - e5 - - - b5 - - - g5 - e5 -", "f#5 - - - - - - - c#5 - - - . . . ."), 2, 5, intArrayOf(74, 6, 38),
                PxKit("bell", "arp", "wobble", "drone"))
        )

        /** Les mêmes morceaux (tempo, basse, batterie, sons) sur les notes des répertoires classiques. */
        /** L'ambiance de chaque morceau classique : accueil, Prairie, Crypte, Forge, boss, victoire, défaite, Abysses, Donjon, Jungle, Bonbons, Néant. */
        private val MOODS = listOf(PxKits.WARM, PxKits.BRIGHT, PxKits.DARK, PxKits.DARK, PxKits.ACTION, PxKits.BRIGHT, PxKits.WARM, PxKits.WARM, PxKits.ACTION, PxKits.BRIGHT, PxKits.RAG, PxKits.DARK)
        private val CLASSIC = SONGS.mapIndexed { i, song -> SvClassic.ALL[i].over(song, MOODS[i]) }

        private fun p(at: Float, wave: Int, f0: Float, f1: Float, dur: Float, vol: Float, duty: Float = .5f) = PxSfx.Part(at, wave, f0, f1, dur, vol, duty)

        /** Dans l'ordre de [SvSfx]. */
        private val FX: Array<Array<PxSfx.Part>> = arrayOf(
            /* SHOT */ arrayOf(p(0f, 0, 980f, 420f, .04f, .04f, .25f)),
            /* FLAME */ arrayOf(p(0f, 2, 1900f, 900f, .1f, .035f)),
            /* FROST */ arrayOf(p(0f, 0, 2200f, 1400f, .05f, .05f, .125f), p(0f, 2, 7000f, 4000f, .06f, .04f)),
            /* ZAP */ arrayOf(p(0f, 0, 1700f, 320f, .07f, .06f, .25f), p(0f, 2, 9000f, 6000f, .05f, .03f)),
            /* CANNON */ arrayOf(p(0f, 1, 170f, 50f, .22f, .26f), p(0f, 2, 1200f, 200f, .18f, .16f)),
            /* SPORE */ arrayOf(p(0f, 0, 300f, 540f, .09f, .07f)),
            /* HIT */ arrayOf(p(0f, 2, 5200f, 2500f, .025f, .05f)),
            /* KILL */ arrayOf(p(0f, 2, 2500f, 500f, .09f, .13f), p(0f, 0, 520f, 220f, .07f, .06f)),
            /* KILL_BIG */ arrayOf(p(0f, 2, 1500f, 160f, .28f, .24f), p(0f, 1, 130f, 45f, .24f, .22f)),
            /* IMMUNE */ arrayOf(p(0f, 0, 2400f, 2400f, .025f, .05f, .125f), p(.03f, 0, 1800f, 1800f, .03f, .05f, .125f)),
            /* HURT */ arrayOf(p(0f, 0, 430f, 110f, .22f, .2f), p(0f, 2, 1800f, 300f, .18f, .2f)),
            /* DASH */ arrayOf(p(0f, 2, 700f, 5200f, .11f, .09f)),
            /* SPECIAL */ arrayOf(p(0f, 2, 300f, 5000f, .3f, .22f), p(0f, 1, 420f, 40f, .7f, .28f), p(0f, 0, 523f, 1047f, .25f, .1f)),
            /* PICK */ arrayOf(p(0f, 0, 1319f, 1319f, .025f, .05f, .25f), p(.025f, 0, 1760f, 1760f, .04f, .05f, .25f)),
            /* HEART */ arrayOf(p(0f, 0, 660f, 660f, .06f, .12f), p(.06f, 0, 990f, 990f, .09f, .12f)),
            /* BOOM */ arrayOf(p(0f, 2, 1500f, 160f, .32f, .27f), p(0f, 1, 130f, 45f, .25f, .22f)),
            /* WARN */ arrayOf(p(0f, 0, 440f, 440f, .16f, .16f), p(.2f, 0, 349f, 349f, .16f, .16f), p(.4f, 0, 440f, 440f, .16f, .16f), p(.6f, 0, 349f, 349f, .16f, .16f), p(.8f, 0, 440f, 440f, .16f, .16f), p(1f, 0, 349f, 349f, .3f, .16f)),
            /* UI */ arrayOf(p(0f, 0, 880f, 880f, .04f, .12f)),
            /* BACK */ arrayOf(p(0f, 0, 440f, 440f, .04f, .12f)),
            /* START */ arrayOf(p(0f, 0, 392f, 392f, .06f, .15f), p(.06f, 0, 523f, 523f, .06f, .15f), p(.12f, 0, 659f, 659f, .06f, .15f), p(.18f, 0, 784f, 784f, .06f, .15f), p(.24f, 0, 1047f, 1047f, .2f, .15f)),
            /* CLEAR */ arrayOf(p(0f, 0, 784f, 784f, .08f, .13f), p(.08f, 0, 1047f, 1047f, .2f, .13f)),
            /* FAIL */ arrayOf(p(0f, 0, 330f, 110f, .7f, .16f)),
            /* BUY */ arrayOf(p(0f, 0, 1047f, 1047f, .06f, .14f), p(.06f, 0, 1319f, 1319f, .06f, .14f), p(.12f, 0, 1568f, 1568f, .12f, .14f)),
            /* READY */ arrayOf(p(0f, 0, 784f, 784f, .07f, .12f), p(.07f, 0, 1568f, 1568f, .14f, .12f)),
            /* FREEZE */ arrayOf(p(0f, 0, 3000f, 1500f, .12f, .07f, .125f), p(0f, 2, 8000f, 9000f, .1f, .05f))
        )

        init { require(FX.size == SvSfx.entries.size) }
    }
}
