package com.Atom2Universe.app.games.coinpusher

import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

/**
 * Caméra en orbite autour d'un point du plateau.
 * Les gestes modifient des valeurs cibles ; la vue les rejoint en douceur à chaque image,
 * et un geste lâché avec élan continue puis ralentit (inertie).
 * Écrite par le thread UI (gestes) et lue par le thread GL : tout passe par @Synchronized.
 */
class CoinPusherCamera(private val level: CpLevel) {
    private val fovY = 38f

    // Valeurs visées
    private var yawT = 0f
    private var pitchT = DEFAULT_PITCH
    private var zoomT = 1f
    private var txT = 0f
    private var tzT = 0f

    // Valeurs affichées
    private var yaw = 0f
    private var pitch = DEFAULT_PITCH
    private var zoom = 1.25f
    private var tx = 0f
    private var tz = 0f

    // Élan après un geste lâché (radians/s)
    private var yawVel = 0f
    private var pitchVel = 0f
    private var dragging = false

    private var aspect = 1f
    private var fitDistance = 30f

    val view = FloatArray(16)
    val proj = FloatArray(16)
    val viewProj = FloatArray(16)
    val eye = FloatArray(3)
    private val invViewProj = FloatArray(16)

    @Synchronized fun resize(w: Int, h: Int) {
        aspect = w.toFloat() / h.coerceAtLeast(1)
        // Distance qui fait tenir la largeur de la machine, que l'écran soit en hauteur ou en largeur.
        val halfV = Math.toRadians(fovY / 2.0).toFloat()
        val halfH = atan(tan(halfV) * aspect)
        val needW = (level.frontHalfWidth + 2.2f) / tan(halfH)
        // Profondeur et hauteur (étages, planche à clous) vues de biais.
        val needD = (level.frontZ - level.dropZ + 3f + level.topY * .6f) * .5f / tan(halfV)
        fitDistance = maxOf(needW, needD)
    }

    @Synchronized fun reset() {
        yawT = 0f; pitchT = DEFAULT_PITCH; zoomT = 1f; txT = 0f; tzT = 0f
        yawVel = 0f; pitchVel = 0f
    }

    @Synchronized fun beginDrag() { dragging = true; yawVel = 0f; pitchVel = 0f }

    /** Glissé à un doigt : tourner autour (horizontal) et incliner (vertical). dx, dy en fraction d'écran. */
    @Synchronized fun orbit(dx: Float, dy: Float) {
        yawT = (yawT - dx * 2.4f).coerceIn(-MAX_YAW, MAX_YAW)
        pitchT = (pitchT + dy * 1.8f).coerceIn(MIN_PITCH, MAX_PITCH)
    }

    @Synchronized fun endDrag(vxFrac: Float, vyFrac: Float) {
        dragging = false
        yawVel = -vxFrac * 2.4f
        pitchVel = vyFrac * 1.8f
    }

    /** Pincer : facteur > 1 = rapprocher. */
    @Synchronized fun pinch(factor: Float) {
        zoomT = (zoomT / factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    /** Rotation à deux doigts (radians). */
    @Synchronized fun twist(angle: Float) {
        yawT = (yawT - angle).coerceIn(-MAX_YAW, MAX_YAW)
    }

    /** Glissé à deux doigts : déplacer le point regardé, dans le plan du plateau. dx, dy en fraction d'écran. */
    @Synchronized fun pan(dx: Float, dy: Float) {
        val dist = fitDistance * zoom
        val scale = dist * .9f
        val c = cos(yaw); val s = sin(yaw)
        // dy vers le bas = le plateau suit le doigt (on recule le regard).
        val mx = -dx * scale
        val mz = -dy * scale / sin(pitch).coerceAtLeast(.4f)
        txT = (txT + mx * c + mz * s).coerceIn(-level.halfWidth, level.halfWidth)
        tzT = (tzT - mx * s + mz * c).coerceIn(level.dropZ - 2f, level.frontZ + 1f)
    }

    /** Avance d'une image. Renvoie true tant que la vue bouge encore. */
    @Synchronized fun update(dt: Float): Boolean {
        if (!dragging) {
            if (abs(yawVel) > 1e-3f || abs(pitchVel) > 1e-3f) {
                yawT = (yawT + yawVel * dt).coerceIn(-MAX_YAW, MAX_YAW)
                pitchT = (pitchT + pitchVel * dt).coerceIn(MIN_PITCH, MAX_PITCH)
                val damp = exp(-4.5f * dt)
                yawVel *= damp; pitchVel *= damp
            }
        }
        val k = 1f - exp(-16f * dt)
        yaw += (yawT - yaw) * k
        pitch += (pitchT - pitch) * k
        zoom += (zoomT - zoom) * k
        tx += (txT - tx) * k
        tz += (tzT - tz) * k
        build()
        return abs(yawT - yaw) + abs(pitchT - pitch) + abs(zoomT - zoom) + abs(txT - tx) + abs(tzT - tz) > 1e-4f
    }

    private fun build() {
        val dist = fitDistance * zoom
        val cy = .6f + level.topY * .25f
        val cz = tz + (level.frontZ + level.dropZ) * .5f - 1f
        eye[0] = tx + dist * cos(pitch) * sin(yaw)
        eye[1] = cy + dist * sin(pitch)
        eye[2] = cz + dist * cos(pitch) * cos(yaw)
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], tx, cy, cz, 0f, 1f, 0f)
        Matrix.perspectiveM(proj, 0, fovY, aspect, maxOf(.5f, dist * .2f), dist * 3f + 40f)
        Matrix.multiplyMM(viewProj, 0, proj, 0, view, 0)
        Matrix.invertM(invViewProj, 0, viewProj, 0)
    }

    /** Point du plan horizontal y = [planeY] sous l'écran (sx, sy en fraction 0..1), ou null. */
    @Synchronized fun pickOnPlane(sx: Float, sy: Float, planeY: Float): FloatArray? {
        val nx = sx * 2f - 1f
        val ny = 1f - sy * 2f
        val near = unproject(nx, ny, -1f)
        val far = unproject(nx, ny, 1f)
        val dy = far[1] - near[1]
        if (abs(dy) < 1e-5f) return null
        val t = (planeY - near[1]) / dy
        if (t < 0f) return null
        return floatArrayOf(near[0] + (far[0] - near[0]) * t, planeY, near[2] + (far[2] - near[2]) * t)
    }

    /** Point du plan vertical z = [planeZ] sous l'écran (sx, sy en fraction 0..1), ou null. */
    @Synchronized fun pickOnPlaneZ(sx: Float, sy: Float, planeZ: Float): FloatArray? {
        val near = unproject(sx * 2f - 1f, 1f - sy * 2f, -1f)
        val far = unproject(sx * 2f - 1f, 1f - sy * 2f, 1f)
        val dz = far[2] - near[2]
        if (abs(dz) < 1e-5f) return null
        val t = (planeZ - near[2]) / dz
        if (t < 0f) return null
        return floatArrayOf(near[0] + (far[0] - near[0]) * t, near[1] + (far[1] - near[1]) * t, planeZ)
    }

    private fun unproject(x: Float, y: Float, z: Float): FloatArray {
        val v = floatArrayOf(x, y, z, 1f)
        val r = FloatArray(4)
        Matrix.multiplyMV(r, 0, invViewProj, 0, v, 0)
        return floatArrayOf(r[0] / r[3], r[1] / r[3], r[2] / r[3])
    }

    companion object {
        private const val DEFAULT_PITCH = .78f
        private const val MIN_PITCH = .22f
        private const val MAX_PITCH = 1.45f
        private const val MAX_YAW = (PI * .42).toFloat()
        private const val MIN_ZOOM = .35f
        private const val MAX_ZOOM = 1.6f
    }
}
