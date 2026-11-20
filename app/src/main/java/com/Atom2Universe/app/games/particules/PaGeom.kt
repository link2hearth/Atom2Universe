package com.Atom2Universe.app.games.particules

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Le résultat d'un lancer : la distance parcourue avant de toucher, et la normale de ce qui est touché. */
class PaHit {
    var t = 0f
    var nx = 0f
    var ny = 0f
    /** Vrai si c'est un coin qui a été touché, et non une face. */
    var corner = false
}

/**
 * Une forme pleine du jeu : un disque ou un polygone convexe, posé comme on veut.
 *
 * Les rebonds sont exacts. La balle est un disque qui glisse en ligne droite ; [sweep] dit où ce
 * disque touche la forme pour la première fois, et sur quoi : une face (normale de la face) ou un
 * coin (normale qui part du coin vers le centre de la balle). Aucune approximation par boîte.
 */
class PaShape private constructor(val round: Boolean, cx: Float, cy: Float, val r: Float, val xs: FloatArray, val ys: FloatArray) {
    var cx = cx; private set
    var cy = cy; private set
    val n = xs.size
    /** Normales sortantes des faces : la face i va du sommet i au sommet i + 1. */
    val nx = FloatArray(n)
    val ny = FloatArray(n)
    var minX = 0f; private set
    var maxX = 0f; private set
    var minY = 0f; private set
    var maxY = 0f; private set

    init {
        bound()
        if (!round) {
            for (i in 0 until n) {
                val j = (i + 1) % n
                val ex = xs[j] - xs[i]; val ey = ys[j] - ys[i]
                val len = sqrt(ex * ex + ey * ey).coerceAtLeast(1e-6f)
                var ax = ey / len; var ay = -ex / len
                // La normale doit tourner le dos au centre de la forme.
                if ((xs[i] - cx) * ax + (ys[i] - cy) * ay < 0f) { ax = -ax; ay = -ay }
                nx[i] = ax; ny[i] = ay
            }
        }
    }

    private fun bound() {
        if (round) { minX = cx - r; maxX = cx + r; minY = cy - r; maxY = cy + r }
        else { minX = xs.min(); maxX = xs.max(); minY = ys.min(); maxY = ys.max() }
    }

    fun copy() = PaShape(round, cx, cy, r, xs.copyOf(), ys.copyOf())

    /**
     * Devient la forme [from] déplacée : tournée (cosinus [c], sinus [s]) autour du point
     * ([px], [py]), puis glissée de ([tx], [ty]). [from] doit être de la même espèce (une copie).
     */
    fun setMoved(from: PaShape, px: Float, py: Float, c: Float, s: Float, tx: Float, ty: Float) {
        cx = px + (from.cx - px) * c - (from.cy - py) * s + tx
        cy = py + (from.cx - px) * s + (from.cy - py) * c + ty
        for (i in 0 until n) {
            val ax = from.xs[i] - px; val ay = from.ys[i] - py
            xs[i] = px + ax * c - ay * s + tx; ys[i] = py + ax * s + ay * c + ty
            nx[i] = from.nx[i] * c - from.ny[i] * s; ny[i] = from.nx[i] * s + from.ny[i] * c
        }
        bound()
    }

    /**
     * Profondeur du point dans la forme : positive dedans, négative dehors. Range dans [out] la
     * normale de la face la plus proche (pour l'ombrage et pour repousser).
     */
    fun depth(px: Float, py: Float, out: PaHit? = null): Float {
        if (round) {
            val mx = px - cx; val my = py - cy
            val d = sqrt(mx * mx + my * my)
            if (out != null) { if (d > 1e-5f) { out.nx = mx / d; out.ny = my / d } else { out.nx = 0f; out.ny = -1f } }
            return r - d
        }
        var worst = -1e9f; var k = 0
        for (i in 0 until n) {
            val sep = (px - xs[i]) * nx[i] + (py - ys[i]) * ny[i]
            if (sep > worst) { worst = sep; k = i }
        }
        if (out != null) { out.nx = nx[k]; out.ny = ny[k] }
        return -worst
    }

    fun contains(px: Float, py: Float) = depth(px, py) >= 0f

    /**
     * Un disque de rayon [radius] part de ([px], [py]) dans la direction unitaire ([dx], [dy]).
     * S'il touche la forme avant [maxT], rend vrai et remplit [hit].
     */
    fun sweep(px: Float, py: Float, dx: Float, dy: Float, radius: Float, maxT: Float, hit: PaHit): Boolean {
        val pad = radius + maxT
        if (px < minX - pad || px > maxX + pad || py < minY - pad || py > maxY + pad) return false
        var best = maxT
        var found = false
        if (round) {
            val t = paRayDisc(px - cx, py - cy, dx, dy, r + radius)
            if (t < best) {
                val qx = px + dx * t - cx; val qy = py + dy * t - cy
                val len = sqrt(qx * qx + qy * qy).coerceAtLeast(1e-6f)
                hit.t = t; hit.nx = qx / len; hit.ny = qy / len; hit.corner = false
                return true
            }
            return false
        }
        // Les faces, reculées du rayon de la balle.
        for (i in 0 until n) {
            val denom = dx * nx[i] + dy * ny[i]
            if (denom > -1e-6f) continue
            val dist = (px - xs[i]) * nx[i] + (py - ys[i]) * ny[i] - radius
            if (dist < -radius) continue
            val t = if (dist <= 0f) 0f else dist / -denom
            if (t >= best) continue
            val j = (i + 1) % n
            val ex = xs[j] - xs[i]; val ey = ys[j] - ys[i]
            val s = (px + dx * t - xs[i]) * ex + (py + dy * t - ys[i]) * ey
            if (s < 0f || s > ex * ex + ey * ey) continue
            best = t; found = true
            hit.nx = nx[i]; hit.ny = ny[i]; hit.corner = false
        }
        // Les coins : un cercle du rayon de la balle autour de chaque sommet.
        for (i in 0 until n) {
            val t = paRayDisc(px - xs[i], py - ys[i], dx, dy, radius)
            if (t >= best) continue
            val qx = px + dx * t - xs[i]; val qy = py + dy * t - ys[i]
            val len = sqrt(qx * qx + qy * qy)
            if (len < 1e-5f) continue
            best = t; found = true
            hit.nx = qx / len; hit.ny = qy / len; hit.corner = true
        }
        if (found) hit.t = best
        return found
    }

    companion object {
        fun disc(cx: Float, cy: Float, r: Float) = PaShape(true, cx, cy, r, FloatArray(0), FloatArray(0))

        fun poly(xs: FloatArray, ys: FloatArray): PaShape {
            require(xs.size == ys.size && xs.size >= 3)
            return PaShape(false, xs.average().toFloat(), ys.average().toFloat(), 0f, xs, ys)
        }

        fun box(x: Float, y: Float, w: Float, h: Float) =
            poly(floatArrayOf(x, x + w, x + w, x), floatArrayOf(y, y, y + h, y + h))

        /** Un rectangle de demi-côtés [hw] × [hh] autour de son centre, tourné de [angle] radians. */
        fun turned(cx: Float, cy: Float, hw: Float, hh: Float, angle: Float): PaShape {
            val c = cos(angle); val s = sin(angle)
            val lx = floatArrayOf(-hw, hw, hw, -hw); val ly = floatArrayOf(-hh, -hh, hh, hh)
            return poly(FloatArray(4) { cx + lx[it] * c - ly[it] * s }, FloatArray(4) { cy + lx[it] * s + ly[it] * c })
        }

        /** Un polygone régulier (triangle, hexagone…) ; [angle] 0 met un sommet vers la droite. */
        fun regular(cx: Float, cy: Float, radius: Float, sides: Int, angle: Float): PaShape =
            poly(FloatArray(sides) { cx + radius * cos(angle + it * 6.2831855f / sides) }, FloatArray(sides) { cy + radius * sin(angle + it * 6.2831855f / sides) })
    }
}

/**
 * Un point part de ([mx], [my]) (mesuré depuis le centre d'un disque de rayon [radius]) dans la
 * direction unitaire ([dx], [dy]). Rend la distance jusqu'au bord du disque, 0 s'il est déjà
 * dedans et s'enfonce, [PA_NEVER] s'il s'éloigne ou passe à côté.
 */
fun paRayDisc(mx: Float, my: Float, dx: Float, dy: Float, radius: Float): Float {
    val b = mx * dx + my * dy
    if (b >= 0f) return PA_NEVER
    val c = mx * mx + my * my - radius * radius
    if (c <= 0f) return 0f
    val disc = b * b - c
    if (disc < 0f) return PA_NEVER
    return max(0f, -b - sqrt(disc))
}

const val PA_NEVER = 1e9f

/** Les mesures du terrain, en pixels du jeu. */
object Pa {
    const val FW = 360
    const val FH = 560
    /** Hauteur du bandeau au-dessus du terrain. */
    const val HUD = 24
    /** Rayon de la balle. */
    const val R = 3f
    /** Hauteur du sommet de la raquette. */
    const val PAD_Y = 524f
    const val PAD_HALF = 28f
    const val PAD_HALF_WIDE = 42f
    /** Épaisseur du socle de la raquette, sous l'arc. */
    const val PAD_BASE = 4f
    /** Grille du monde carré. */
    const val COLS = 15
    const val BW = 24
    const val BH = 12
    const val TOP = 36
    const val MAX_ROWS = 24

    fun clampAbs(v: Float, limit: Float) = min(limit, max(-limit, v))
    fun close(a: Float, b: Float, eps: Float = 1e-3f) = abs(a - b) <= eps
}
