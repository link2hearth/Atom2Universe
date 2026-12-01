package com.Atom2Universe.app.games.coinpusher

import android.os.Process
import android.util.Log
import com.Atom2Universe.app.BuildConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.locks.LockSupport
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fil de la physique : avance le monde Jolt à pas fixe (1/120 s) au rythme de l'horloge, à côté du dessin.
 * Le dessin ne l'attend jamais : il prend le dernier état publié ([acquire]).
 * Si un pas coûte trop cher, le retard est plafonné : la partie ralentit un instant au lieu de saccader.
 */
class CoinPusherSim(private val level: CpLevel) {

    /** Appelé sur le fil physique quand des pièces tombent devant (types des pièces gagnées). */
    @Volatile var onWon: ((IntArray) -> Unit)? = null

    private val drops = ConcurrentLinkedQueue<Float>()
    fun queueDrop(x: Float) { drops.add(x) }

    /** En-tête de l'état : [n, gagnées, perdues, nTypes, (x, y, z, angle) par pousseur] puis 8 flottants par pièce. */
    val header = 4 + level.pushers.size * 4

    // Triple tampon : le fil physique écrit dans [back], le publie dans [ready] ; le dessin le reprend dans [front].
    private class Frame(cap: Int) {
        val buf: FloatBuffer = ByteBuffer.allocateDirect(cap * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        var count = 0
    }
    private val cap = header + MAX_COINS * 8
    private var back = Frame(cap)
    private var ready = Frame(cap)
    private var front = Frame(cap)
    private var fresh = false
    private val swap = Any()

    /** État affiché : à lire sur le fil du dessin, après [acquire]. */
    val state: FloatBuffer get() = front.buf
    val coinCount: Int get() = front.count

    /** Reprend le dernier état publié (s'il y en a un nouveau). Fil du dessin. */
    fun acquire(): Boolean {
        synchronized(swap) {
            if (!fresh) return false
            val t = front; front = ready; ready = t
            fresh = false
        }
        return true
    }

    private var world = 0L
    private val wonTypes = IntArray(256)
    private val rnd = Random(System.nanoTime())
    private val pauseLock = Object()
    @Volatile private var running = false
    @Volatile private var paused = false
    private var thread: Thread? = null

    fun start() {
        if (thread != null) return
        running = true
        thread = Thread({ loop() }, "CoinPusherSim").also { it.start() }
    }

    fun pause() { paused = true }
    fun resume() { synchronized(pauseLock) { paused = false; pauseLock.notifyAll() } }

    /** Arrête le fil et libère le monde physique. */
    fun stop() {
        running = false
        resume()
        thread?.join()
        thread = null
        if (world != 0L) { CoinPusherNative.destroy(world); world = 0L }
    }

    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY)
        if (world == 0L) createWorld()
        var last = System.nanoTime()
        var acc = 0.0
        // Mesure (debug) : coût moyen et pire pas, pas par seconde.
        var statSteps = 0; var statNs = 0L; var statWorst = 0L; var statSince = last
        while (running) {
            if (paused) {
                synchronized(pauseLock) { while (paused && running) pauseLock.wait() }
                last = System.nanoTime()
                acc = 0.0
                continue
            }
            val now = System.nanoTime()
            acc += (now - last) / 1e9
            last = now
            if (acc > MAX_BACKLOG) acc = MAX_BACKLOG
            if (acc < STEP) {
                LockSupport.parkNanos(((STEP - acc) * 1e9).toLong())
                continue
            }
            addDrops()
            while (acc >= STEP) {
                val t0 = System.nanoTime()
                CoinPusherNative.step(world, STEP)
                val ns = System.nanoTime() - t0
                statSteps++; statNs += ns; if (ns > statWorst) statWorst = ns
                acc -= STEP
            }
            publish()
            if (BuildConfig.DEBUG && now - statSince > 5_000_000_000L) {
                Log.d(TAG, "physique : %.2f ms/pas (pire %.1f), %d pas/s, %d pièces, %d actives".format(
                    statNs / 1e6 / statSteps, statWorst / 1e6, (statSteps * 1e9 / (now - statSince)).toInt(),
                    back.count, CoinPusherNative.activeCount(world)))
                statSteps = 0; statNs = 0L; statWorst = 0L; statSince = now
            }
        }
    }

    private fun createWorld() {
        world = CoinPusherNative.create(level.boxesArray(), level.pushersArray(), level.paramsArray(), level.boardArray())
        for (c in level.coins) {
            CoinPusherNative.addCoin(world, c.x, c.y, c.z, c.qx, c.qy, c.qz, c.qw, 0f, 0f, 0f, c.type, !level.settled)
        }
        // Un tas éparpillé se tasse avant la première image ; un tas du banc est déjà au repos.
        if (!level.settled) repeat(90) { CoinPusherNative.step(world, STEP) }
        publish()
    }

    private fun addDrops() {
        while (true) {
            val x = drops.poll() ?: break
            val b = level.board
            if (b != null) {
                // Planche vitrée : la pièce entre en haut, sur la tranche (face vers le joueur).
                val lim = b.halfWidth - level.coinRadius - .1f
                val roll = (rnd.nextFloat() - .5f) * .3f
                CoinPusherNative.addCoin(world, x.coerceIn(-lim, lim), b.entryY, b.zMid,
                    SIN45 * cos(roll), SIN45 * sin(roll), SIN45 * sin(roll), SIN45 * cos(roll),
                    (rnd.nextFloat() - .5f) * .8f, -1f, 0f, randomType(), true)
                continue
            }
            val a = rnd.nextFloat() * 2 * PI.toFloat()
            val tilt = (rnd.nextFloat() - .5f) * .5f
            val s = sin(tilt / 2)
            CoinPusherNative.addCoin(world,
                x.coerceIn(-level.halfWidth + level.coinRadius + .05f, level.halfWidth - level.coinRadius - .05f), level.dropY,
                level.dropZ + (rnd.nextFloat() - .5f) * .3f,
                cos(a) * s, 0f, sin(a) * s, cos(tilt / 2),
                0f, -3f, .4f, randomType(), true)
        }
    }

    private fun randomType() = when (rnd.nextFloat()) { in 0f..0.5f -> 0; in 0.5f..0.8f -> 1; else -> 2 }

    private fun publish() {
        val f = back
        f.buf.clear()
        f.count = CoinPusherNative.read(world, f.buf, wonTypes)
        val nWon = f.buf.get(3).toInt()
        if (nWon > 0) onWon?.invoke(wonTypes.copyOf(nWon))
        synchronized(swap) {
            back = ready; ready = f
            fresh = true
        }
    }

    companion object {
        private const val TAG = "CoinPusher"
        const val STEP = 1f / 120f
        /** Autant de pièces que coinpusher_core.h (MAX_COINS). */
        const val MAX_COINS = 6000
        /** Retard rattrapé au plus (4 pas) : au-delà, la partie ralentit au lieu de saccader. */
        private const val MAX_BACKLOG = 4.0 * STEP
        private const val SIN45 = .70710678f
    }
}
