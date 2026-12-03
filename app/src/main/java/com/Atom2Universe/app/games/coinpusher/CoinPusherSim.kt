package com.Atom2Universe.app.games.coinpusher

import android.os.Process
import android.util.Log
import com.Atom2Universe.app.BuildConfig
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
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
 * Fil de la physique : avance le monde Jolt à pas fixe (1/60 s) au rythme de l'horloge, à côté du dessin.
 * Le dessin ne l'attend jamais : il prend le dernier état publié ([acquire]) et glisse des poses d'avant le
 * dernier pas ([prevState]) aux nouvelles, selon l'heure de l'état ([frameTime]) : un pas de retard, sans à-coups.
 * Si un pas coûte trop cher, le retard est plafonné : la partie ralentit un instant au lieu de saccader.
 */
class CoinPusherSim(private val level: CpLevel, private val pileFile: File? = null,
                    /** Tas déjà calculé sur le PC (assets/coinpusher/tas_<machine>.bin), repris s'il correspond à cette machine. */
                    private val pileAsset: (() -> java.io.InputStream?)? = null) {

    /** Appelé sur le fil physique quand des pièces tombent devant (types des pièces gagnées). */
    @Volatile var onWon: ((IntArray) -> Unit)? = null

    /** Appelé sur le fil physique avec le x des pièces sorties de la planche par le bas (fente bonus). */
    @Volatile var onBoardExit: ((FloatArray) -> Unit)? = null

    private val drops = ConcurrentLinkedQueue<Float>()
    fun queueDrop(x: Float) { drops.add(x) }

    // Gains de la machine à sous : pièces (type -1 = au hasard) et jetons qui tombent un par un sur le pousseur.
    private val rain = ConcurrentLinkedQueue<Int>()
    private val bonusItems = ConcurrentLinkedQueue<CpItemKind>()
    fun queueRain(coins: Int, chips: Int) {
        // Mélangés : les jetons tombent au milieu des pièces.
        val list = List(coins) { -1 } + List(chips) { CoinDims.CHIP_TYPE }
        list.shuffled().forEach { rain.add(it) }
    }
    fun queueItem(kind: CpItemKind) { bonusItems.add(kind) }

    /**
     * En-tête de l'état : [n, gagnées, perdues, nTypes, (x, y, z, angle) par pousseur] puis 8 flottants par pièce,
     * puis [nObjets] et 8 flottants par objet (x, y, z, qx, qy, qz, qw, sorte).
     */
    val header = 4 + level.pushers.size * 4

    // Triple tampon : le fil physique écrit dans [back], le publie dans [ready] ; le dessin le reprend dans [front].
    private class Frame(cap: Int, prevCap: Int) {
        val buf: FloatBuffer = ByteBuffer.allocateDirect(cap * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        /** Poses d'avant le dernier pas (CoinPusherNative.readPrev). */
        val prev: FloatBuffer = ByteBuffer.allocateDirect(prevCap * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        var count = 0
        /** Heure (System.nanoTime) à laquelle correspond l'état : celle de l'horloge moins le retard du fil physique. */
        var time = 0L
    }
    private val cap = header + MAX_COINS * 8 + 1 + MAX_ITEMS * 8 + 1 + MAX_EXITS
    private val prevCap = level.pushers.size * 4 + MAX_COINS * 7 + MAX_ITEMS * 7
    private var back = Frame(cap, prevCap)
    private var ready = Frame(cap, prevCap)
    private var front = Frame(cap, prevCap)
    private var fresh = false
    private val swap = Any()

    /** État affiché : à lire sur le fil du dessin, après [acquire]. */
    val state: FloatBuffer get() = front.buf
    val coinCount: Int get() = front.count
    /** Objets de l'état affiché (rangés après les pièces). */
    val itemCount: Int get() = front.buf.get(header + front.count * 8).toInt()
    val itemOffset: Int get() = header + front.count * 8 + 1
    /** Poses d'avant le dernier pas de l'état affiché : pousseurs ×4, puis pièces et objets ×7 (x, y, z, qx, qy, qz, qw). */
    val prevState: FloatBuffer get() = front.prev
    /** Heure de l'état affiché (System.nanoTime) : les poses d'avant datent d'un pas plus tôt ([STEP]). */
    val frameTime: Long get() = front.time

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
        val prof = FloatArray(9)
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
            addRain(now)
            while (acc >= STEP) {
                val t0 = System.nanoTime()
                CoinPusherNative.step(world, STEP)
                val ns = System.nanoTime() - t0
                statSteps++; statNs += ns; if (ns > statWorst) statWorst = ns
                acc -= STEP
            }
            publish(now - (acc * 1e9).toLong())
            respawnItems(now)
            if (BuildConfig.DEBUG && now - statSince > 5_000_000_000L) {
                Log.d(TAG, "physique : %.2f ms/pas (pire %.1f), %d pas/s, %d pièces, %d libres, %d portées".format(
                    statNs / 1e6 / statSteps, statWorst / 1e6, (statSteps * 1e9 / (now - statSince)).toInt(),
                    back.count, CoinPusherNative.activeCount(world), CoinPusherNative.carriedCount(world)))
                CoinPusherNative.profile(world, prof)
                val n = prof[7].coerceAtLeast(1f)
                Log.d(TAG, ("détail ms/pas : poses+pousseurs %.2f, réveils %.2f, planche %.2f, JOLT %.2f, gel %.2f, " +
                    "piles+filet+bornes %.2f, tombées %.2f | %.0f corps actifs Jolt").format(
                    prof[0] / n, prof[1] / n, prof[2] / n, prof[3] / n, prof[4] / n, prof[5] / n, prof[6] / n, prof[8] / n))
                statSteps = 0; statNs = 0L; statWorst = 0L; statSince = now
            }
        }
    }

    private fun createWorld() {
        world = CoinPusherNative.create(level.boxesArray(), level.pushersArray(), level.paramsArray(), level.boardArray())
        // Tas en vrac déjà tassé une fois pour cette machine (même forme) : repris tel quel, retourné gauche-droite au hasard.
        if (!level.settled && loadPile()) { publish(System.nanoTime()); return }
        for (c in level.coins) {
            CoinPusherNative.addCoin(world, c.x, c.y, c.z, c.qx, c.qy, c.qz, c.qw, 0f, 0f, 0f, c.type, !level.settled)
        }
        for (t in level.towers) CoinPusherNative.addTower(world, t.x, t.y0, t.z, t.n, t.type)
        for (it in level.items) {
            CoinPusherNative.addItem(world, it.kind.ordinal, it.x, it.y, it.z,
                0f, sin(it.yaw / 2), 0f, cos(it.yaw / 2), 0f, 0f, 0f, true)
        }
        // Un tas en vrac se tasse avant la première image (une seule fois : il est enregistré) ; un tas posé à la main
        // est déjà au repos.
        if (!level.settled) {
            val t0 = System.nanoTime()
            val n = CoinPusherNative.settle(world, STEP, SETTLE_MAX_STEPS)
            if (BuildConfig.DEBUG) Log.d(TAG, "tas tassé en %d pas, %d ms".format(n, (System.nanoTime() - t0) / 1_000_000))
            savePile()
        }
        publish(System.nanoTime())
    }

    /** Empreinte de la machine : un tas enregistré ne sert que pour la même forme et le même tas de départ. */
    private fun pileKey(): Int = pileKeyOf(level)

    /** Fichier : version, empreinte, pièces (x, y, z, qx, qy, qz, qw, type), objets (x, y, z, qx, qy, qz, qw, sorte). */
    private fun savePile() {
        val file = pileFile ?: return
        val f = back
        f.buf.clear()
        val n = CoinPusherNative.read(world, f.buf, wonTypes)
        val itemsAt = header + n * 8
        val nItems = f.buf.get(itemsAt).toInt()
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            DataOutputStream(tmp.outputStream().buffered()).use { out ->
                out.writeInt(PILE_VERSION); out.writeInt(pileKey())
                out.writeInt(n)
                for (i in 0 until n * 8) out.writeFloat(f.buf.get(header + i))
                out.writeInt(nItems)
                for (i in 0 until nItems * 8) out.writeFloat(f.buf.get(itemsAt + 1 + i))
            }
            tmp.renameTo(file)
        }
    }

    /** Pose le tas enregistré (endormi), retourné gauche-droite une fois sur deux. Faux s'il n'y en a pas pour cette forme. */
    private fun loadPile(): Boolean {
        val stream = pileFile?.takeIf { it.isFile }?.inputStream() ?: pileAsset?.invoke() ?: return false
        // Lu en entier d'abord : un fichier abîmé ne pose rien (le tas est alors refait).
        val read = runCatching {
            DataInputStream(stream.buffered()).use { inp ->
                if (inp.readInt() != PILE_VERSION || inp.readInt() != pileKey()) return@runCatching null
                val coins = FloatArray(inp.readInt() * 8) { inp.readFloat() }
                val items = FloatArray(inp.readInt() * 8) { inp.readFloat() }
                coins to items
            }
        }.getOrNull() ?: return false
        // Miroir x -> -x : la rotation garde sa composante x et inverse ses composantes y et z.
        val m = if (rnd.nextBoolean()) -1f else 1f
        val (coins, items) = read
        for (o in coins.indices step 8) {
            CoinPusherNative.addCoin(world, m * coins[o], coins[o + 1], coins[o + 2], coins[o + 3], m * coins[o + 4],
                m * coins[o + 5], coins[o + 6], 0f, 0f, 0f, coins[o + 7].toInt(), false)
        }
        for (o in items.indices step 8) {
            CoinPusherNative.addItem(world, items[o + 7].toInt(), m * items[o], items[o + 1], items[o + 2], items[o + 3],
                m * items[o + 4], m * items[o + 5], items[o + 6], 0f, 0f, 0f, false)
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "tas enregistré repris : %d pièces%s".format(coins.size / 8, if (m < 0) ", retourné" else ""))
        return true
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

    /** Gains en pluie : une pièce ou un jeton tous les RAIN_NS, lâché au hasard au-dessus du pousseur. */
    private var nextRain = 0L
    private fun addRain(now: Long) {
        val s = level.slot ?: return
        bonusItems.poll()?.let { dropItem(it) }
        if (now < nextRain) return
        val type = rain.poll() ?: return
        nextRain = now + RAIN_NS
        val a = rnd.nextFloat() * 2 * PI.toFloat()
        val tilt = (rnd.nextFloat() - .5f) * .6f
        val h = sin(tilt / 2)
        CoinPusherNative.addCoin(world, (rnd.nextFloat() * 2 - 1) * s.rainHalfWidth, s.rainY,
            s.rainZ0 + rnd.nextFloat() * (s.rainZ1 - s.rainZ0),
            cos(a) * h, 0f, sin(a) * h, cos(tilt / 2), 0f, -2f, 0f,
            if (type < 0) randomType() else type, true)
    }

    private fun dropItem(kind: CpItemKind) {
        val yaw = rnd.nextFloat() * 2 * PI.toFloat()
        CoinPusherNative.addItem(world, kind.ordinal,
            (rnd.nextFloat() * 2 - 1) * level.itemDropHalfWidth, level.itemDropY, level.itemDropZ,
            0f, sin(yaw / 2), 0f, cos(yaw / 2), 0f, -2f, 0f, true)
    }

    /** Un objet tombé revient quelques secondes plus tard, lâché sur le pousseur du haut. */
    private var respawnAt = 0L
    private var lastItems = 0
    private fun respawnItems(now: Long) {
        if (lastItems >= level.items.size) { respawnAt = 0L; return }
        if (respawnAt == 0L) { respawnAt = now + ITEM_RESPAWN_NS; return }
        if (now < respawnAt) return
        respawnAt = 0L
        dropItem(CpItemKind.LOOSE[rnd.nextInt(CpItemKind.LOOSE.size)])
    }

    private fun randomType() = when (rnd.nextFloat()) { in 0f..0.5f -> 0; in 0.5f..0.8f -> 1; else -> 2 }

    private fun publish(stateTime: Long) {
        val f = back
        f.buf.clear()
        f.count = CoinPusherNative.read(world, f.buf, wonTypes)
        f.prev.clear()
        CoinPusherNative.readPrev(world, f.prev)
        f.time = stateTime
        lastItems = f.buf.get(header + f.count * 8).toInt()
        val nWon = f.buf.get(3).toInt()
        if (nWon > 0) onWon?.invoke(wonTypes.copyOf(nWon))
        val exitsAt = header + f.count * 8 + 1 + lastItems * 8
        val nExits = f.buf.get(exitsAt).toInt()
        if (nExits > 0) onBoardExit?.invoke(FloatArray(nExits) { f.buf.get(exitsAt + 1 + it) })
        synchronized(swap) {
            back = ready; ready = f
            fresh = true
        }
    }

    companion object {
        private const val TAG = "CoinPusher"
        /** 60 pas/s (03/12 ; 120 avant) : au banc, −61 % de calcul avec 6 sous-pas (coinpusher_core.h). */
        const val STEP = 1f / 60f
        /** Autant de pièces et d'objets que coinpusher_core.h (MAX_COINS, MAX_ITEMS). */
        const val MAX_COINS = 6000
        const val MAX_ITEMS = 8
        /** Sorties de planche par lecture (MAX_EXITS de coinpusher_core.h). */
        const val MAX_EXITS = 16
        private const val ITEM_RESPAWN_NS = 5_000_000_000L
        /** Pluie de gains : 12 pièces par seconde (peu de pièces éveillées à la fois). */
        private const val RAIN_NS = 83_000_000L
        /** Retard rattrapé au plus (2 pas, 1/30 s) : au-delà, la partie ralentit au lieu de saccader. */
        private const val MAX_BACKLOG = 2.0 * STEP
        private const val SIN45 = .70710678f
        /** Tassement du tas en vrac au départ : 5 s de physique au plus (il s'arrête dès que tout est figé). */
        private const val SETTLE_MAX_STEPS = 480   // 8 s à 60 pas/s
        /** Format du tas enregistré (à changer si la façon de fabriquer le tas en vrac change). */
        const val PILE_VERSION = 1

        /** Empreinte de la machine : un tas enregistré ne sert que pour la même forme et le même tas de départ. */
        fun pileKeyOf(level: CpLevel): Int {
            val shape = level.boxesArray() + level.pushersArray() + level.paramsArray() + level.boardArray() +
                floatArrayOf(level.coins.size.toFloat(), level.items.size.toFloat(), level.towers.size.toFloat(), PILE_VERSION.toFloat()) +
                FloatArray(level.coins.size) { level.coins[it].y } +
                FloatArray(level.towers.size * 3) { val t = level.towers[it / 3]; when (it % 3) { 0 -> t.x; 1 -> t.z; else -> t.n.toFloat() } }
            return shape.contentHashCode()
        }
    }
}
