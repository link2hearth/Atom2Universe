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
    /** Gros objet (sorte = CpItemKind.ordinal). */
    @JvmStatic external fun addItem(handle: Long, kind: Int, x: Float, y: Float, z: Float,
                                    qx: Float, qy: Float, qz: Float, qw: Float,
                                    vx: Float, vy: Float, vz: Float, awake: Boolean): Int
    @JvmStatic external fun step(handle: Long, dt: Float)
    /** Remplit [out] (direct) et [wonTypes] ; renvoie le nombre de pièces écrites. */
    @JvmStatic external fun read(handle: Long, out: FloatBuffer, wonTypes: IntArray): Int
    @JvmStatic external fun activeCount(handle: Long): Int
}
