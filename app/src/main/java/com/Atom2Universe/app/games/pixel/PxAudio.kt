package com.Atom2Universe.app.games.pixel

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log

/** Une puce son : elle remplit des blocs d'échantillons 16 bits mono, sans rien savoir d'Android. */
interface PxChip {
    fun render(out: ShortArray, n: Int)
}

/** La sortie son d'un jeu : un fil qui demande ses échantillons à [chip] et les pousse vers le haut-parleur. */
class PxAudio<C : PxChip>(val chip: C, private val name: String) {
    private var thread: Thread? = null
    @Volatile private var running = false

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, name + "Audio").apply { start() }
    }

    fun stop() {
        running = false
        try { thread?.join(500) } catch (_: InterruptedException) {}
        thread = null
    }

    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(min, BLOCK * 2 * 4))
                .build()
        } catch (e: Exception) { Log.w(TAG, "$name: no audio output", e); return }
        if (track.state != AudioTrack.STATE_INITIALIZED) { track.release(); return }
        val block = ShortArray(BLOCK)
        try {
            track.play()
            while (running) {
                chip.render(block, BLOCK)
                if (track.write(block, 0, BLOCK, AudioTrack.WRITE_BLOCKING) < 0) break
            }
        } catch (e: Exception) { Log.w(TAG, "$name: audio stopped", e) }
        finally { try { track.pause(); track.flush() } catch (_: Exception) {}; track.release() }
    }

    companion object {
        /** Fréquence d'échantillonnage de toutes les puces. */
        const val RATE = 48000
        private const val BLOCK = 256
        private const val TAG = "PxAudio"
    }
}
