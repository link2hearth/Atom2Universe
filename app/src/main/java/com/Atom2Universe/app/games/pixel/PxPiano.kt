package com.Atom2Universe.app.games.pixel

import com.Atom2Universe.app.util.SecureAssets
import com.Atom2Universe.app.A2UApplication
import com.Atom2Universe.app.midi.sf2.OrchestralSamples
import com.Atom2Universe.app.midi.sf2.Sf2Synthesizer

/**
 * Le piano des jeux : des pièces entières (les deux mains, la pédale, leur vrai tempo), jouées par le lecteur SF2 de
 * l'appli ([Sf2Synthesizer]) sur le piano de la banque maison ([OrchestralSamples]). Les pièces viennent d'un fichier
 * de `assets/pixel/piano`, écrit par le script `piano_export.py` (Documents du projet, musique_classique) :
 * elles s'enchaînent, et la suite boucle.
 *
 * À construire hors du fil audio : la banque se charge au premier appel. [mix] ne vient que du fil audio.
 */
class PxPiano(private val rate: Int, asset: String) {
    /** Une pièce : ses événements (début en échantillons, nature, note, force) et sa fin. */
    private class Piece(val at: IntArray, val kind: ByteArray, val note: ByteArray, val value: ByteArray, val end: Int, val capped: Boolean)

    private val pieces: List<Piece> = parse(SecureAssets.text(A2UApplication.appContext.assets, asset))
    private val synth = Sf2Synthesizer(OrchestralSamples.file, rate, VOICES).apply {
        setChorusEnabled(false)
        setForceSequentialRendering(true)
    }
    private val left = FloatArray(CHUNK)
    private val right = FloatArray(CHUNK)
    @Volatile private var wanted = false
    private var playing = false
    /** Le récital commence par une pièce au hasard, puis les enchaîne dans l'ordre. */
    private var current = if (pieces.isEmpty()) 0 else Math.floorMod(System.nanoTime().toInt(), pieces.size)
    private var cursor = 0
    private var clock = 0

    /** Joue (vrai) ou se tait (faux) ; en reprenant, la pièce continue où elle s'était arrêtée. */
    fun play(on: Boolean) { wanted = on }

    /** Ajoute [count] échantillons de piano à out[at until at + count]. [audible] faux : le piano attend, sans avancer. */
    fun mix(out: FloatArray, at: Int, count: Int, audible: Boolean) {
        if (wanted != playing) {
            playing = wanted
            if (!playing) { synth.controlChange(0, Sf2Synthesizer.CC_SUSTAIN_PEDAL, 0); synth.allNotesOff() }
        }
        if (!playing || !audible || pieces.isEmpty()) return
        var done = 0
        while (done < count) {
            val p = pieces[current]
            while (cursor < p.at.size && p.at[cursor] <= clock) { fire(p, cursor); cursor++ }
            if (clock >= p.end) {
                synth.controlChange(0, Sf2Synthesizer.CC_SUSTAIN_PEDAL, 0); synth.allNotesOff()
                current = (current + 1) % pieces.size; cursor = 0; clock = 0
                continue
            }
            // Les notes tombent au bon échantillon : on ne calcule jamais par-dessus un événement.
            val next = if (cursor < p.at.size) p.at[cursor] else p.end
            val c = minOf(count - done, CHUNK, next - clock).coerceAtLeast(1)
            left.fill(0f, 0, c); right.fill(0f, 0, c)
            synth.render(left, right, c)
            // Une pièce coupée (trop longue) s'éteint en douceur.
            val fadeFrom = p.end - FADE * rate / 1000
            for (k in 0 until c) {
                val t = clock + k
                val g = if (p.capped && t > fadeFrom) (p.end - t).toFloat() / (p.end - fadeFrom) else 1f
                out[at + done + k] += (left[k] + right[k]) * .5f * GAIN * g
            }
            clock += c; done += c
        }
    }

    private fun fire(p: Piece, i: Int) {
        val n = p.note[i].toInt() and 0x7F
        when (p.kind[i].toInt()) {
            ON -> synth.noteOn(0, n, p.value[i].toInt() and 0x7F)
            OFF -> synth.noteOff(0, n)
            else -> synth.controlChange(0, Sf2Synthesizer.CC_SUSTAIN_PEDAL, p.value[i].toInt() and 0x7F)
        }
    }

    private fun parse(text: String): List<Piece> {
        val out = ArrayList<Piece>()
        // (échantillon, ordre, nature, note, valeur) : à la même date, les fins de note passent avant les débuts.
        val events = ArrayList<LongArray>()
        var end = 0
        fun flush() {
            if (events.isEmpty()) return
            events.sortWith(compareBy<LongArray>({ it[0] }, { it[1] }))
            out.add(Piece(IntArray(events.size) { events[it][0].toInt() }, ByteArray(events.size) { events[it][2].toInt().toByte() },
                ByteArray(events.size) { events[it][3].toInt().toByte() }, ByteArray(events.size) { events[it][4].toInt().toByte() },
                end, end >= CAP_MS * rate / 1000))
            events.clear()
        }
        fun samples(ms: String) = ms.toLong() * rate / 1000
        for (line in text.lineSequence()) {
            if (line.isEmpty()) continue
            val f = line.split(' ')
            when (f[0]) {
                "#" -> flush()
                "n" -> {
                    val start = samples(f[1]); val stop = start + samples(f[2])
                    events.add(longArrayOf(start, 1, ON.toLong(), f[3].toLong(), f[4].toLong()))
                    events.add(longArrayOf(stop, 0, OFF.toLong(), f[3].toLong(), 0))
                }
                "p" -> events.add(longArrayOf(samples(f[1]), 2, PEDAL.toLong(), 0, f[2].toLong()))
                "e" -> end = samples(f[1]).toInt()
            }
        }
        flush()
        return out
    }

    private companion object {
        const val CHUNK = 256
        const val VOICES = 48
        const val ON = 0; const val OFF = 1; const val PEDAL = 2
        /** Le niveau du piano dans le mélange du jeu. */
        const val GAIN = .9f
        /** La longueur au-delà de laquelle le script a coupé la pièce (ms), et la durée du fondu de fin (ms). */
        const val CAP_MS = 199_000
        const val FADE = 4_000
    }
}
