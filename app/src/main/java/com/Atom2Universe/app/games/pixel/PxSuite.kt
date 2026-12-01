package com.Atom2Universe.app.games.pixel

/** Une pièce d'un répertoire : un accord par mesure et ses mesures de mélodie, écrits comme ceux d'un [PxSong]. */
class PxPiece(val chords: String, val lead: List<String>)

/**
 * Un répertoire : des pièces de piano du domaine public, lues dans leur partition, enchaînées en un seul morceau qui
 * boucle sur toute la suite. Les répertoires des jeux sont écrits par un script (voir les fichiers `*Classic.kt`).
 * Joué par [PxMusic] en mode Studio, chaque pièce prend un habillage de [PxKits] (les habillages tournent).
 */
open class PxSuite(val pieces: List<PxPiece>) {
    val chords: String = pieces.joinToString(" ") { it.chords }
    val lead: List<String> = pieces.flatMap { it.lead }

    /** Le rang dans [kits] de chaque mesure : la pièce n prend l'habillage n (en boucle). */
    private fun kitOfBar(kits: List<PxKit>): IntArray {
        val out = IntArray(lead.size)
        var bar = 0
        for ((i, p) in pieces.withIndex()) for (b in p.lead.indices) out[bar++] = i % kits.size
        return out
    }

    /** La première mesure de chaque pièce. */
    private val starts: IntArray = run { var bar = 0; IntArray(pieces.size) { i -> bar.also { bar += pieces[i].lead.size } } }

    /** Le morceau [original] (son tempo, sa basse, sa batterie), joué sur les notes de ce répertoire et ses habillages. */
    fun over(original: PxSong, kits: List<PxKit>) =
        PxSong(original.bpm, original.loop, chords, lead, original.bassStyle, original.drumStyle, original.programs, kits[0], kits, kitOfBar(kits), starts)

    /** Un morceau sans original : son tempo, sa basse et sa batterie ([PxMusic.BASS], [PxMusic.DRUMS]). */
    fun song(bpm: Int, loop: Boolean, bassStyle: Int, drumStyle: Int, kits: List<PxKit>) =
        PxSong(bpm, loop, chords, lead, bassStyle, drumStyle, intArrayOf(80, 46, 38), kits[0], kits, kitOfBar(kits), starts)

    /** Une seule pièce du répertoire, en morceau qui boucle (un niveau de jeu, par exemple). */
    fun single(index: Int, bpm: Int, bassStyle: Int, drumStyle: Int, kits: List<PxKit>): PxSong {
        val p = pieces[index]
        val kit = kits[index % kits.size]
        return PxSong(bpm, true, p.chords, p.lead, bassStyle, drumStyle, intArrayOf(80, 46, 38), kit)
    }
}

/**
 * Les habillages du mode Studio, par ambiance : la mélodie, les arpèges, la basse, la nappe (sons de [com.Atom2Universe.app.studio.dsp.SynthPresets]).
 * Pas de sons de puce : piano électrique, flûte, clarinette, orgue, clavecin, cordes, cuivres.
 */
object PxKits {
    /** Doux : piano électrique, flûte, clarinette, marimba, sur des nappes. */
    val WARM = listOf(PxKit("tines", "kalimba", "sub", "glass_pad"), PxKit("flute", "harpsichord", "pick_bass", "strings"),
        PxKit("clarinet", "tines", "sub", "pad"), PxKit("mallet", "pluck", "pick_bass", "fifth_pad"))
    /** Clair : les mêmes, plus vifs. */
    val BRIGHT = listOf(PxKit("tines", "pluck", "pick_bass", "pad"), PxKit("flute", "kalimba", "pick_bass", "strings"),
        PxKit("mallet", "harpsichord", "bass", "glass_pad"), PxKit("clarinet", "pluck", "pick_bass", "fifth_pad"))
    /** Sombre : orgue, cordes, clavecin. */
    val DARK = listOf(PxKit("organ", "harpsichord", "sub", "drone"), PxKit("strings", "pluck", "bass", "pad"),
        PxKit("clarinet", "tines", "sub", "drone"), PxKit("brass", "harpsichord", "octave_bass", "strings"))
    /** L'action : cuivres, orgue, cordes. */
    val ACTION = listOf(PxKit("brass", "pluck", "bass", "strings"), PxKit("organ", "mallet", "octave_bass", "strings"),
        PxKit("strings", "harpsichord", "pick_bass", "pad"), PxKit("lead", "pluck", "bass", "pad"))
    /** Le salon et le rag : piano électrique, orgue, clarinette, cuivres. */
    val RAG = listOf(PxKit("tines", "pluck", "pick_bass", "pad"), PxKit("organ", "harpsichord", "pick_bass", "strings"),
        PxKit("clarinet", "mallet", "pick_bass", "glass_pad"), PxKit("brass", "pluck", "bass", "pad"))
}
