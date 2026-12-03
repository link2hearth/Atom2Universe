package com.Atom2Universe.app.games.coinpusher

import java.nio.FloatBuffer

/** Pont vers coinpusher_jni.cpp (Jolt Physics). Un monde = un handle, utilisé par un seul thread. */
object CoinPusherNative {
    init { System.loadLibrary("coinpusher") }

    @JvmStatic external fun create(boxes: FloatArray, pushers: FloatArray, params: FloatArray,
                                   board: FloatArray): Long
    @JvmStatic external fun destroy(handle: Long)
    @JvmStatic external fun addCoin(handle: Long, x: Float, y: Float, z: Float,
                                    qx: Float, qy: Float, qz: Float, qw: Float,
                                    vx: Float, vy: Float, vz: Float, type: Int, awake: Boolean): Int
    /** Tour de [n] pièces de [type] empilées, pied en ([x], [y0], [z]), endormie ; rend le nombre posé. */
    @JvmStatic external fun addTower(handle: Long, x: Float, y0: Float, z: Float, n: Int, type: Int): Int
    /** Gros objet (sorte = CpItemKind.ordinal). */
    @JvmStatic external fun addItem(handle: Long, kind: Int, x: Float, y: Float, z: Float,
                                    qx: Float, qy: Float, qz: Float, qw: Float,
                                    vx: Float, vy: Float, vz: Float, awake: Boolean): Int
    @JvmStatic external fun step(handle: Long, dt: Float)
    /** Tas en vrac : pousseurs arrêtés, au plus [maxSteps] pas (arrêt dès que presque tout est figé) ; renvoie les pas faits. */
    @JvmStatic external fun settle(handle: Long, dt: Float, maxSteps: Int): Int
    /** Remplit [out] (direct) et [wonTypes] ; renvoie le nombre de pièces écrites. */
    @JvmStatic external fun read(handle: Long, out: FloatBuffer, wonTypes: IntArray): Int
    /** Poses d'avant le dernier pas, même ordre que [read] (pousseurs ×4, pièces et objets ×7) ; renvoie les pièces écrites. */
    @JvmStatic external fun readPrev(handle: Long, out: FloatBuffer): Int
    /** Pièces libres en mouvement (ni figées ni portées par un pousseur). */
    @JvmStatic external fun activeCount(handle: Long): Int
    @JvmStatic external fun carriedCount(handle: Long): Int
    /** Temps par phase du pas depuis la dernière lecture (9 nombres, remis à zéro) : mesure de débogage. */
    @JvmStatic external fun profile(handle: Long, out: FloatArray)
}
