package com.Atom2Universe.app.games.bulles

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Les sons des bulles : un « ploc » par bulle qui éclate, de plus en plus aigu dans une même
 * salve, un choc sourd quand une bulle se colle, un glissé quand une grappe tombe.
 *
 * Tout est synthétisé (aucun fichier livré) : un WAV par son, écrit une fois dans le cache puis
 * chargé par SoundPool, sur un fil à part.
 */
class BullesSound(private val context: Context) {

    var muted = false

    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private val loaded = HashSet<Int>()

    @Synchronized fun start() {
        if (pool != null) return
        val sounds = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
        pool = sounds
        sounds.setOnLoadCompleteListener { source, id, status ->
            synchronized(this) { if (source === pool && status == 0) loaded.add(id) }
        }
        Thread({
            try {
                val names = (0 until POPS).map { "pop$it" } + listOf("stick", "fall", "swap", "lost")
                val files = names.map { it to cached(it) }
                synchronized(this) {
                    if (pool === sounds) for ((name, file) in files) ids[name] = sounds.load(file.path, 1)
                }
            } catch (e: Exception) {
                Log.w("BullesSound", "Cannot prepare sounds", e)
            }
        }, "BullesAudio").start()
    }

    @Synchronized fun release() {
        pool?.release()
        pool = null
        ids.clear()
        loaded.clear()
    }

    /** La [step]-ième bulle d'une salve : chaque pas monte d'une note. */
    fun pop(step: Int) = play("pop${step.coerceIn(0, POPS - 1)}", 0.7f)
    fun stick() = play("stick", 0.55f)
    fun fall() = play("fall", 0.6f)
    fun swap() = play("swap", 0.4f)
    fun lost() = play("lost", 0.6f)

    @Synchronized private fun play(name: String, volume: Float) {
        if (muted) return
        val p = pool ?: return
        val id = ids[name] ?: return
        if (id !in loaded) return
        p.play(id, volume, volume, 1, 0, 1f)
    }

    // ── Synthèse ──────────────────────────────────────────────────────────────

    private fun cached(name: String): File {
        val file = File(context.cacheDir, "bulles_v${VERSION}_$name.wav")
        if (file.isFile && file.length() > 44) return file
        val temp = File.createTempFile("bulles_", ".wav", context.cacheDir)
        try {
            FileOutputStream(temp).use { it.write(wav(render(name))) }
            check(temp.renameTo(file)) { "Cannot cache $name" }
        } finally {
            temp.delete()
        }
        return file
    }

    private fun render(name: String): FloatArray = when {
        name.startsWith("pop") -> {
            val note = SCALE[name.removePrefix("pop").toInt()]
            glide(523.25f * 2f.pow(note / 12f), 1.25f, 0.11f, 0.03f, 0.6f)
        }
        name == "stick" -> glide(190f, 0.7f, 0.07f, 0.02f, 0.7f)
        name == "fall" -> glide(620f, 0.35f, 0.32f, 0.12f, 0.5f)
        name == "swap" -> glide(880f, 1.1f, 0.04f, 0.012f, 0.4f)
        else -> glide(330f, 0.5f, 0.5f, 0.2f, 0.5f)
    }

    /** Une note brève dont la hauteur glisse de [from] à [from] × [ratio], avec un peu d'octave. */
    private fun glide(from: Float, ratio: Float, seconds: Float, decay: Float, gain: Float): FloatArray {
        val n = (seconds * RATE).toInt()
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / RATE
            val frequency = from * ratio.pow(t / seconds)
            phase += 2.0 * PI * frequency / RATE
            val envelope = min(1f, t / 0.003f) * exp(-t / decay) * min(1f, (seconds - t) / 0.004f)
            out[i] = gain * envelope * (sin(phase) + 0.25 * sin(2.0 * phase)).toFloat()
        }
        return out
    }

    private fun wav(samples: FloatArray): ByteArray {
        val data = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val v = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt()
            data[2 * i] = (v and 0xFF).toByte()
            data[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
        }
        val out = ByteArrayOutputStream()
        fun int(v: Int) { for (k in 0 until 4) out.write((v shr (8 * k)) and 0xFF) }
        fun short(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
        out.write("RIFF".toByteArray()); int(36 + data.size); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); int(16); short(1); short(1); int(RATE); int(RATE * 2); short(2); short(16)
        out.write("data".toByteArray()); int(data.size); out.write(data)
        return out.toByteArray()
    }

    private companion object {
        const val VERSION = 1
        const val RATE = 44_100
        const val POPS = 8
        /** Gamme pentatonique majeure, en demi-tons : une salve monte sans jamais sonner faux. */
        val SCALE = intArrayOf(0, 2, 4, 7, 9, 12, 14, 16)
    }
}
