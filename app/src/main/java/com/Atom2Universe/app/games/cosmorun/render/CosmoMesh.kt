package com.Atom2Universe.app.games.cosmorun.render

import android.opengl.GLES20 as GL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Position, normale, couleur, part de lumière propre, opacité : 11 flottants par sommet. */
internal const val STRIDE = 11

/** Un tampon de sommets sur la carte graphique. [dynamic] : réécrit à chaque image (particules). */
internal class CosmoMesh(vertices: FloatArray, size: Int = vertices.size, private val dynamic: Boolean = false) {
    private var buffer = 0
    var count = size / STRIDE
        private set
    private var capacity = size
    private var scratch: FloatBuffer? = null

    init {
        val ids = IntArray(1)
        GL.glGenBuffers(1, ids, 0)
        buffer = ids[0]
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, buffer)
        GL.glBufferData(GL.GL_ARRAY_BUFFER, size * 4, wrap(vertices, size), if (dynamic) GL.GL_DYNAMIC_DRAW else GL.GL_STATIC_DRAW)
    }

    private fun wrap(vertices: FloatArray, size: Int): FloatBuffer {
        var b = scratch
        if (b == null || b.capacity() < size) {
            b = ByteBuffer.allocateDirect(maxOf(size, 16) * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            if (dynamic) scratch = b
        }
        b!!.clear(); b.put(vertices, 0, size).position(0)
        return b
    }

    fun update(vertices: FloatArray, size: Int) {
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, buffer)
        if (size > capacity) {
            capacity = size
            GL.glBufferData(GL.GL_ARRAY_BUFFER, size * 4, wrap(vertices, size), GL.GL_DYNAMIC_DRAW)
        } else if (size > 0) GL.glBufferSubData(GL.GL_ARRAY_BUFFER, 0, size * 4, wrap(vertices, size))
        count = size / STRIDE
    }

    fun delete() {
        if (buffer != 0) GL.glDeleteBuffers(1, intArrayOf(buffer), 0)
        buffer = 0; count = 0
    }

    fun draw() {
        if (count == 0) return
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, buffer)
        GL.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, STRIDE * 4, 0)
        GL.glVertexAttribPointer(1, 3, GL.GL_FLOAT, false, STRIDE * 4, 12)
        GL.glVertexAttribPointer(2, 4, GL.GL_FLOAT, false, STRIDE * 4, 24)
        GL.glVertexAttribPointer(3, 1, GL.GL_FLOAT, false, STRIDE * 4, 40)
        GL.glDrawArrays(GL.GL_TRIANGLES, 0, count)
    }
}

/**
 * Fabrique de modèles en formes simples et arrondies. Une transformation courante (pile) s'applique à tout
 * ce qui est émis ; la couleur, la lumière propre ([glow], 0 = éclairé, 1 = couleur pure) et l'opacité sont
 * des réglages courants.
 */
internal class CosmoMeshBuilder {
    var data = FloatArray(32768)
        private set
    var size = 0
        private set
    private var r = 1f; private var g = 1f; private var b = 1f
    var glow = 0f
    var alpha = 1f
    // Transformation : a = matrice 3×3 en lignes, t = translation ; cof = cofacteurs (pour les normales).
    private var a = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    private var t = floatArrayOf(0f, 0f, 0f)
    private val cof = FloatArray(9)
    private var cofDirty = true
    private val stack = ArrayList<FloatArray>()

    fun clear() { size = 0; a = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f); t = floatArrayOf(0f, 0f, 0f); cofDirty = true; stack.clear(); glow = 0f; alpha = 1f }
    fun build() = CosmoMesh(data, size)

    fun color(rgb: Int, glow: Float = 0f, alpha: Float = 1f): CosmoMeshBuilder {
        r = (rgb shr 16 and 255) / 255f; g = (rgb shr 8 and 255) / 255f; b = (rgb and 255) / 255f
        this.glow = glow; this.alpha = alpha
        return this
    }

    /**
     * Pour un modèle « à palette » : au lieu d'une couleur, la part de chacune des trois couleurs que le
     * dessin fournira (tige, second ton, fleur...). Le même modèle se recolore ainsi à volonté.
     */
    fun weights(w0: Float, w1: Float, w2: Float, glow: Float = 0f): CosmoMeshBuilder {
        r = w0; g = w1; b = w2
        this.glow = glow; this.alpha = 1f
        return this
    }

    fun push() { stack.add(a.copyOf()); stack.add(t.copyOf()) }
    fun pop() { t = stack.removeAt(stack.size - 1); a = stack.removeAt(stack.size - 1); cofDirty = true }
    inline fun group(block: () -> Unit) { push(); block(); pop() }

    fun translate(x: Float, y: Float, z: Float) {
        t[0] += a[0] * x + a[1] * y + a[2] * z
        t[1] += a[3] * x + a[4] * y + a[5] * z
        t[2] += a[6] * x + a[7] * y + a[8] * z
    }
    fun scale(x: Float, y: Float, z: Float) {
        for (row in 0..2) { a[row * 3] *= x; a[row * 3 + 1] *= y; a[row * 3 + 2] *= z }
        cofDirty = true
    }
    private fun mul(m: FloatArray) {
        val out = FloatArray(9)
        for (i in 0..2) for (j in 0..2) out[i * 3 + j] = a[i * 3] * m[j] + a[i * 3 + 1] * m[3 + j] + a[i * 3 + 2] * m[6 + j]
        a = out; cofDirty = true
    }
    fun rotateX(deg: Float) { val c = cos(rad(deg)); val s = sin(rad(deg)); mul(floatArrayOf(1f, 0f, 0f, 0f, c, -s, 0f, s, c)) }
    fun rotateY(deg: Float) { val c = cos(rad(deg)); val s = sin(rad(deg)); mul(floatArrayOf(c, 0f, s, 0f, 1f, 0f, -s, 0f, c)) }
    fun rotateZ(deg: Float) { val c = cos(rad(deg)); val s = sin(rad(deg)); mul(floatArrayOf(c, -s, 0f, s, c, 0f, 0f, 0f, 1f)) }
    private fun rad(deg: Float) = deg * (PI.toFloat() / 180f)

    private fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, alphaScale: Float = 1f) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        if (cofDirty) {
            cof[0] = a[4] * a[8] - a[5] * a[7]; cof[1] = a[5] * a[6] - a[3] * a[8]; cof[2] = a[3] * a[7] - a[4] * a[6]
            cof[3] = a[2] * a[7] - a[1] * a[8]; cof[4] = a[0] * a[8] - a[2] * a[6]; cof[5] = a[1] * a[6] - a[0] * a[7]
            cof[6] = a[1] * a[5] - a[2] * a[4]; cof[7] = a[2] * a[3] - a[0] * a[5]; cof[8] = a[0] * a[4] - a[1] * a[3]
            cofDirty = false
        }
        data[size++] = a[0] * x + a[1] * y + a[2] * z + t[0]
        data[size++] = a[3] * x + a[4] * y + a[5] * z + t[1]
        data[size++] = a[6] * x + a[7] * y + a[8] * z + t[2]
        val mx = cof[0] * nx + cof[1] * ny + cof[2] * nz
        val my = cof[3] * nx + cof[4] * ny + cof[5] * nz
        val mz = cof[6] * nx + cof[7] * ny + cof[8] * nz
        val l = sqrt(mx * mx + my * my + mz * mz).coerceAtLeast(1e-6f)
        data[size++] = mx / l; data[size++] = my / l; data[size++] = mz / l
        data[size++] = r; data[size++] = g; data[size++] = b; data[size++] = glow
        data[size++] = alpha * alphaScale
    }

    /** Point d'une sphère de rayon 1 : sa normale est sa position. */
    fun smooth(p: FloatArray) = vertex(p[0], p[1], p[2], p[0], p[1], p[2])

    /** Quadrilatère plan (a, b, c, d dans l'ordre du tour), normale donnée. */
    fun quad(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float,
             dx: Float, dy: Float, dz: Float, nx: Float, ny: Float, nz: Float) {
        vertex(ax, ay, az, nx, ny, nz); vertex(bx, by, bz, nx, ny, nz); vertex(cx, cy, cz, nx, ny, nz)
        vertex(ax, ay, az, nx, ny, nz); vertex(cx, cy, cz, nx, ny, nz); vertex(dx, dy, dz, nx, ny, nz)
    }

    fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float,
            nx: Float, ny: Float, nz: Float) {
        vertex(ax, ay, az, nx, ny, nz); vertex(bx, by, bz, nx, ny, nz); vertex(cx, cy, cz, nx, ny, nz)
    }

    /** Dessus d'une dalle : un rectangle horizontal tourné vers le haut. */
    fun slab(x0: Float, x1: Float, y: Float, z0: Float, z1: Float) =
        quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, 0f, 1f, 0f)

    /** Boîte à arêtes vives, centrée. */
    fun box(cx: Float, cy: Float, cz: Float, w: Float, h: Float, d: Float) {
        val x0 = cx - w / 2; val x1 = cx + w / 2; val y0 = cy - h / 2; val y1 = cy + h / 2; val z0 = cz - d / 2; val z1 = cz + d / 2
        quad(x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0f, 0f, -1f)
        quad(x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0f, 0f, 1f)
        quad(x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1f, 0f, 0f)
        quad(x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1f, 0f, 0f)
        quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0f, 1f, 0f)
        quad(x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0f, -1f, 0f)
    }

    /**
     * Boîte aux arêtes et aux coins arrondis : une sphère dont chaque huitième est écarté vers son coin.
     * [radius] vaut pour les trois axes ; [radiusZ] permet un arrondi différent en profondeur.
     */
    fun rbox(cx: Float, cy: Float, cz: Float, w: Float, h: Float, d: Float, radius: Float, steps: Int = 3,
             radiusZ: Float = radius) {
        val rx = minOf(radius, w / 2f); val ry = minOf(radius, h / 2f); val rz = minOf(radiusZ, d / 2f)
        val hx = w / 2f - rx; val hy = h / 2f - ry; val hz = d / 2f - rz
        val cols = 4 * (steps + 1)
        val rows = 2 * (steps + 1)
        val px = FloatArray(cols * rows); val py = FloatArray(cols * rows); val pz = FloatArray(cols * rows)
        val nx = FloatArray(cols * rows); val ny = FloatArray(cols * rows); val nz = FloatArray(cols * rows)
        for (row in 0 until rows) {
            val half = row / (steps + 1)                       // 0 : bas, 1 : haut
            val k = row % (steps + 1)
            val lat = (-90f + half * 90f + k * 90f / steps) * (PI.toFloat() / 180f)
            val sy = if (half == 0) -1f else 1f
            for (col in 0 until cols) {
                val quarter = col / (steps + 1)
                val j = col % (steps + 1)
                val lon = (quarter * 90f + j * 90f / steps) * (PI.toFloat() / 180f)
                val sx = if (quarter == 0 || quarter == 3) 1f else -1f
                val sz = if (quarter < 2) 1f else -1f
                val i = row * cols + col
                val ux = cos(lat) * cos(lon); val uy = sin(lat); val uz = cos(lat) * sin(lon)
                nx[i] = ux; ny[i] = uy; nz[i] = uz
                px[i] = cx + sx * hx + ux * rx; py[i] = cy + sy * hy + uy * ry; pz[i] = cz + sz * hz + uz * rz
            }
        }
        for (row in 0 until rows - 1) for (col in 0 until cols) {
            val i0 = row * cols + col; val i1 = row * cols + (col + 1) % cols
            val i2 = (row + 1) * cols + (col + 1) % cols; val i3 = (row + 1) * cols + col
            vertex(px[i0], py[i0], pz[i0], nx[i0], ny[i0], nz[i0]); vertex(px[i1], py[i1], pz[i1], nx[i1], ny[i1], nz[i1])
            vertex(px[i2], py[i2], pz[i2], nx[i2], ny[i2], nz[i2])
            vertex(px[i0], py[i0], pz[i0], nx[i0], ny[i0], nz[i0]); vertex(px[i2], py[i2], pz[i2], nx[i2], ny[i2], nz[i2])
            vertex(px[i3], py[i3], pz[i3], nx[i3], ny[i3], nz[i3])
        }
        // Les deux faces que les pôles ne couvrent pas.
        slab(cx - hx, cx + hx, cy + h / 2f, cz - hz, cz + hz)
        quad(cx - hx, cy - h / 2f, cz + hz, cx + hx, cy - h / 2f, cz + hz, cx + hx, cy - h / 2f, cz - hz,
            cx - hx, cy - h / 2f, cz - hz, 0f, -1f, 0f)
    }

    /** Ellipsoïde lisse. */
    fun ball(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float = rx, rz: Float = rx, segments: Int = 14, rings: Int = 9) {
        group {
            translate(cx, cy, cz); scale(rx, ry, rz)
            for (j in 0 until rings) for (i in 0 until segments) {
                val a0 = i * 2f * PI.toFloat() / segments; val a1 = (i + 1) * 2f * PI.toFloat() / segments
                val b0 = -PI.toFloat() / 2 + j * PI.toFloat() / rings; val b1 = -PI.toFloat() / 2 + (j + 1) * PI.toFloat() / rings
                unit(a0, b0); unit(a1, b0); unit(a1, b1)
                unit(a0, b0); unit(a1, b1); unit(a0, b1)
            }
        }
    }
    private fun unit(lon: Float, lat: Float) {
        val x = cos(lat) * cos(lon); val y = sin(lat); val z = cos(lat) * sin(lon)
        vertex(x, y, z, x, y, z)
    }

    /** Tube lisse entre deux points, de rayon [r0] à [r1] ; [caps] ferme les bouts par un disque. */
    fun tube(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, r0: Float, r1: Float = r0,
             sides: Int = 10, caps: Boolean = true) {
        val dx = bx - ax; val dy = by - ay; val dz = bz - az
        val length = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        val wx = dx / length; val wy = dy / length; val wz = dz / length
        // Deux axes perpendiculaires au tube.
        var ux = -wz; var uy = 0f; var uz = wx
        val ul = sqrt(ux * ux + uz * uz)
        if (ul < 1e-4f) { ux = 1f; uy = 0f; uz = 0f } else { ux /= ul; uz /= ul }
        val vx = wy * uz - wz * uy; val vy = wz * ux - wx * uz; val vz = wx * uy - wy * ux
        val slope = (r0 - r1) / length
        for (i in 0 until sides) {
            val t0 = i * 2f * PI.toFloat() / sides; val t1 = (i + 1) * 2f * PI.toFloat() / sides
            val c0 = cos(t0); val s0 = sin(t0); val c1 = cos(t1); val s1 = sin(t1)
            val n0x = ux * c0 + vx * s0 + wx * slope; val n0y = uy * c0 + vy * s0 + wy * slope; val n0z = uz * c0 + vz * s0 + wz * slope
            val n1x = ux * c1 + vx * s1 + wx * slope; val n1y = uy * c1 + vy * s1 + wy * slope; val n1z = uz * c1 + vz * s1 + wz * slope
            val p0x = ux * c0 + vx * s0; val p0y = uy * c0 + vy * s0; val p0z = uz * c0 + vz * s0
            val p1x = ux * c1 + vx * s1; val p1y = uy * c1 + vy * s1; val p1z = uz * c1 + vz * s1
            vertex(ax + p0x * r0, ay + p0y * r0, az + p0z * r0, n0x, n0y, n0z)
            vertex(ax + p1x * r0, ay + p1y * r0, az + p1z * r0, n1x, n1y, n1z)
            vertex(bx + p1x * r1, by + p1y * r1, bz + p1z * r1, n1x, n1y, n1z)
            vertex(ax + p0x * r0, ay + p0y * r0, az + p0z * r0, n0x, n0y, n0z)
            vertex(bx + p1x * r1, by + p1y * r1, bz + p1z * r1, n1x, n1y, n1z)
            vertex(bx + p0x * r1, by + p0y * r1, bz + p0z * r1, n0x, n0y, n0z)
            if (caps) {
                if (r0 > 0f) tri(ax, ay, az, ax + p1x * r0, ay + p1y * r0, az + p1z * r0, ax + p0x * r0, ay + p0y * r0, az + p0z * r0, -wx, -wy, -wz)
                if (r1 > 0f) tri(bx, by, bz, bx + p0x * r1, by + p0y * r1, bz + p0z * r1, bx + p1x * r1, by + p1y * r1, bz + p1z * r1, wx, wy, wz)
            }
        }
    }

    /** Tige courbe : des tubes le long d'une courbe (départ a, point d'attraction c, arrivée b), de [r0] à [r1]. */
    fun stalk(ax: Float, ay: Float, az: Float, cx: Float, cy: Float, cz: Float, bx: Float, by: Float, bz: Float,
              r0: Float, r1: Float = r0, steps: Int = 6, sides: Int = 7) {
        var px = ax; var py = ay; var pz = az
        for (i in 1..steps) {
            val t = i / steps.toFloat(); val u = 1f - t
            val x = u * u * ax + 2f * u * t * cx + t * t * bx
            val y = u * u * ay + 2f * u * t * cy + t * t * by
            val z = u * u * az + 2f * u * t * cz + t * t * bz
            tube(px, py, pz, x, y, z, r0 + (r1 - r0) * (i - 1) / steps, r0 + (r1 - r0) * i / steps, sides, caps = false)
            px = x; py = y; pz = z
        }
    }

    /** Membre arrondi : un tube et une boule à chaque bout. */
    fun capsule(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, r0: Float, r1: Float = r0) {
        tube(ax, ay, az, bx, by, bz, r0, r1, 10, caps = false)
        ball(ax, ay, az, r0, segments = 10, rings = 6); ball(bx, by, bz, r1, segments = 10, rings = 6)
    }

    /** Anneau (ou arc d'anneau, en degrés) couché dans le plan horizontal, d'axe vertical. */
    fun torus(cx: Float, cy: Float, cz: Float, major: Float, minor: Float, segments: Int = 20, sides: Int = 6,
              from: Float = 0f, to: Float = 360f) {
        for (i in 0 until segments) {
            val a0 = (from + (to - from) * i / segments) * (PI.toFloat() / 180f)
            val a1 = (from + (to - from) * (i + 1) / segments) * (PI.toFloat() / 180f)
            for (j in 0 until sides) {
                val b0 = j * 2f * PI.toFloat() / sides; val b1 = (j + 1) * 2f * PI.toFloat() / sides
                ringPoint(cx, cy, cz, major, minor, a0, b0); ringPoint(cx, cy, cz, major, minor, a1, b0); ringPoint(cx, cy, cz, major, minor, a1, b1)
                ringPoint(cx, cy, cz, major, minor, a0, b0); ringPoint(cx, cy, cz, major, minor, a1, b1); ringPoint(cx, cy, cz, major, minor, a0, b1)
            }
        }
    }
    private fun ringPoint(cx: Float, cy: Float, cz: Float, major: Float, minor: Float, a: Float, b: Float) {
        val nx = cos(b) * cos(a); val ny = sin(b); val nz = cos(b) * sin(a)
        vertex(cx + cos(a) * major + nx * minor, cy + ny * minor, cz + sin(a) * major + nz * minor, nx, ny, nz)
    }

    /** Disque horizontal ; l'opacité passe de [alpha] au centre à [edge] × alpha au bord (ombres, halos). */
    fun disc(cx: Float, cy: Float, cz: Float, rx: Float, rz: Float = rx, segments: Int = 20, edge: Float = 1f) {
        for (i in 0 until segments) {
            val a0 = i * 2f * PI.toFloat() / segments; val a1 = (i + 1) * 2f * PI.toFloat() / segments
            vertex(cx, cy, cz, 0f, 1f, 0f)
            vertex(cx + cos(a1) * rx, cy, cz + sin(a1) * rz, 0f, 1f, 0f, edge)
            vertex(cx + cos(a0) * rx, cy, cz + sin(a0) * rz, 0f, 1f, 0f, edge)
        }
    }

    /** Anneau plat horizontal, opaque au milieu de sa largeur et transparent sur ses bords. */
    fun band(cx: Float, cy: Float, cz: Float, inner: Float, outer: Float, segments: Int = 40) {
        val mid = (inner + outer) / 2f
        for (i in 0 until segments) {
            val a0 = i * 2f * PI.toFloat() / segments; val a1 = (i + 1) * 2f * PI.toFloat() / segments
            for (part in 0..1) {
                val r0 = if (part == 0) inner else mid; val r1 = if (part == 0) mid else outer
                val e0 = if (part == 0) 0f else 1f; val e1 = if (part == 0) 1f else 0f
                vertex(cx + cos(a0) * r0, cy, cz + sin(a0) * r0, 0f, 1f, 0f, e0)
                vertex(cx + cos(a1) * r0, cy, cz + sin(a1) * r0, 0f, 1f, 0f, e0)
                vertex(cx + cos(a1) * r1, cy, cz + sin(a1) * r1, 0f, 1f, 0f, e1)
                vertex(cx + cos(a0) * r0, cy, cz + sin(a0) * r0, 0f, 1f, 0f, e0)
                vertex(cx + cos(a1) * r1, cy, cz + sin(a1) * r1, 0f, 1f, 0f, e1)
                vertex(cx + cos(a0) * r1, cy, cz + sin(a0) * r1, 0f, 1f, 0f, e1)
            }
        }
    }

    /** Sommet brut, sans transformation : pour les particules réécrites à chaque image. */
    fun raw(x: Float, y: Float, z: Float, rgb: Int, alpha: Float) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        data[size++] = x; data[size++] = y; data[size++] = z
        data[size++] = 0f; data[size++] = 1f; data[size++] = 0f
        data[size++] = (rgb shr 16 and 255) / 255f; data[size++] = (rgb shr 8 and 255) / 255f; data[size++] = (rgb and 255) / 255f
        data[size++] = 1f; data[size++] = alpha
    }
}

/** Un programme de dessin et ses réglages, retrouvés par nom une seule fois. */
internal class CosmoShader(vertex: String, fragment: String, attributes: Array<String>) {
    val id: Int
    private val locations = HashMap<String, Int>()

    init {
        fun compile(type: Int, source: String): Int {
            val shader = GL.glCreateShader(type)
            GL.glShaderSource(shader, source)
            GL.glCompileShader(shader)
            val ok = IntArray(1)
            GL.glGetShaderiv(shader, GL.GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "Shader : " + GL.glGetShaderInfoLog(shader) }
            return shader
        }
        id = GL.glCreateProgram()
        GL.glAttachShader(id, compile(GL.GL_VERTEX_SHADER, vertex))
        GL.glAttachShader(id, compile(GL.GL_FRAGMENT_SHADER, fragment))
        attributes.forEachIndexed { i, name -> GL.glBindAttribLocation(id, i, name) }
        GL.glLinkProgram(id)
        val ok = IntArray(1)
        GL.glGetProgramiv(id, GL.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "Programme : " + GL.glGetProgramInfoLog(id) }
    }

    fun uniform(name: String) = locations.getOrPut(name) { GL.glGetUniformLocation(id, name) }
    fun use() = GL.glUseProgram(id)
    fun set(name: String, x: Float) = GL.glUniform1f(uniform(name), x)
    fun set(name: String, x: Float, y: Float) = GL.glUniform2f(uniform(name), x, y)
    fun set(name: String, x: Float, y: Float, z: Float) = GL.glUniform3f(uniform(name), x, y, z)
    fun color(name: String, rgb: Int, scale: Float = 1f) =
        GL.glUniform3f(uniform(name), (rgb shr 16 and 255) / 255f * scale, (rgb shr 8 and 255) / 255f * scale, (rgb and 255) / 255f * scale)
    fun matrix(name: String, m: FloatArray, offset: Int = 0) = GL.glUniformMatrix4fv(uniform(name), 1, false, m, offset)

    private val pal = FloatArray(9)
    /** Une teinte : chaque couleur du modèle est multipliée par [rgb]. */
    fun tint(name: String, rgb: Int) {
        pal.fill(0f)
        pal[0] = (rgb shr 16 and 255) / 255f; pal[4] = (rgb shr 8 and 255) / 255f; pal[8] = (rgb and 255) / 255f
        GL.glUniformMatrix3fv(uniform(name), 1, false, pal, 0)
    }
    /** Une palette : les trois parts d'un modèle « à palette » deviennent ces trois couleurs. */
    fun palette(name: String, c0: Int, c1: Int, c2: Int) {
        column(0, c0); column(3, c1); column(6, c2)
        GL.glUniformMatrix3fv(uniform(name), 1, false, pal, 0)
    }
    private fun column(i: Int, c: Int) {
        pal[i] = (c shr 16 and 255) / 255f; pal[i + 1] = (c shr 8 and 255) / 255f; pal[i + 2] = (c and 255) / 255f
    }

    companion object {
        const val SCENE_VERTEX = """
            uniform mat4 uVP; uniform mat4 uM;
            uniform vec3 uNS; uniform vec2 uCurve; uniform vec3 uEye; uniform vec2 uFog; uniform mat3 uPal;
            attribute vec3 aPos; attribute vec3 aNormal; attribute vec4 aColor; attribute float aAlpha;
            varying vec3 vN; varying vec4 vColor; varying float vFog; varying vec3 vView; varying float vAlpha;
            void main() {
                vec4 w = uM * vec4(aPos, 1.0);
                float d = max(w.z, 0.0);
                w.x += uCurve.x * d * d;
                w.y -= uCurve.y * d * d;
                vN = mat3(uM[0].xyz, uM[1].xyz, uM[2].xyz) * (aNormal * uNS);
                vView = normalize(uEye - w.xyz);
                vColor = vec4(min(uPal * aColor.rgb, vec3(1.0)), aColor.a); vAlpha = aAlpha;
                vFog = clamp((w.z - uFog.x) * uFog.y, 0.0, 1.0);
                gl_Position = uVP * w;
            }"""
        const val SCENE_FRAGMENT = """
            precision mediump float;
            uniform vec3 uSun; uniform vec3 uShade; uniform vec3 uFogColor;
            uniform vec3 uRim; uniform float uAlpha; uniform vec3 uFlash;
            varying vec3 vN; varying vec4 vColor; varying float vFog; varying vec3 vView; varying float vAlpha;
            void main() {
                vec3 n = normalize(vN);
                float lit = smoothstep(-0.25, 0.5, dot(n, uSun));
                vec3 base = vColor.rgb;
                vec3 shaded = base * mix(uShade, vec3(1.0), lit) * (0.88 + 0.12 * n.y);
                float rim = 1.0 - max(dot(n, normalize(vView)), 0.0);
                shaded += uRim * rim * rim * rim * 0.25;
                vec3 c = mix(shaded, base, vColor.a) + uFlash;
                gl_FragColor = vec4(mix(c, uFogColor, vFog), vAlpha * uAlpha);
            }"""
        const val SKY_VERTEX = """
            attribute vec3 aPos; varying vec2 vUv;
            void main() { vUv = aPos.xy; gl_Position = vec4(aPos.xy, 0.9999, 1.0); }"""
        const val SKY_FRAGMENT = """
            precision mediump float;
            uniform vec3 uTop; uniform vec3 uHorizon; uniform vec3 uSunColor; uniform vec3 uSunAt; uniform float uLine;
            varying vec2 vUv;
            void main() {
                float t = clamp((vUv.y - uLine) * 0.85, 0.0, 1.0);
                vec3 c = mix(uHorizon, uTop, sqrt(t));
                vec2 d = (vUv - uSunAt.xy) * vec2(uSunAt.z, 1.0);
                float glow = clamp(1.0 - length(d) * 0.9, 0.0, 1.0);
                c += uSunColor * (glow * glow * glow * 0.6);
                gl_FragColor = vec4(c, 1.0);
            }"""
    }
}
