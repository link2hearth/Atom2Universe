package com.Atom2Universe.app.games.decor3d

import android.opengl.GLES30
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Maillages colorés (venus de Toybox Racers), partagés par le billard et le golf. */
internal data class MeshLayer(val firstVertex: Int, var vertexCount: Int, val priority: Int)

internal class ColoredMesh private constructor(
    // Copie processeur relâchée dès le téléversement : le GPU garde la sienne.
    private var vertexBuffer: java.nio.FloatBuffer?,
    val vertexCount: Int,
    private val layers: List<MeshLayer>
) {
    private var vao = 0
    private var vbo = 0
    private val mvp = FloatArray(16)
    // La plupart des maillages n'ont qu'une couche sans décalage : rien à régler à chaque dessin.
    private val needsPolygonOffset = layers.any { it.priority > 0 }

    fun upload() {
        val vertexBuffer = vertexBuffer ?: return
        val handles = IntArray(1)
        GLES30.glGenVertexArrays(1, handles, 0)
        vao = handles[0]
        GLES30.glGenBuffers(1, handles, 0)
        vbo = handles[0]
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            vertexBuffer.capacity() * Float.SIZE_BYTES,
            vertexBuffer,
            GLES30.GL_STATIC_DRAW
        )
        val stride = FLOATS_PER_VERTEX * Float.SIZE_BYTES
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * Float.SIZE_BYTES)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, stride, 6 * Float.SIZE_BYTES)
        GLES30.glBindVertexArray(0)
        this.vertexBuffer = null
    }

    /** Chaque jeu dessine avec son propre shader : il donne ses emplacements de matrices. */
    fun draw(viewProjection: FloatArray, model: FloatArray, mvpLocation: Int, modelLocation: Int) {
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, model, 0)
        GLES30.glUniformMatrix4fv(mvpLocation, 1, false, mvp, 0)
        GLES30.glUniformMatrix4fv(modelLocation, 1, false, model, 0)
        GLES30.glBindVertexArray(vao)
        if (!needsPolygonOffset) {
            for (layer in layers) GLES30.glDrawArrays(GLES30.GL_TRIANGLES, layer.firstVertex, layer.vertexCount)
            return
        }
        try {
            for (layer in layers) {
                if (layer.priority > 0) {
                    GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
                    GLES30.glPolygonOffset(-1f, -4f * layer.priority)
                } else {
                    GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
                }
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, layer.firstVertex, layer.vertexCount)
            }
        } finally {
            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glPolygonOffset(0f, 0f)
        }
    }

    fun destroy() {
        if (vbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
        if (vao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        vbo = 0
        vao = 0
    }

    companion object {
        private const val FLOATS_PER_VERTEX = 10

        fun from(values: FloatArray, layers: List<MeshLayer> = listOf(MeshLayer(0, values.size / FLOATS_PER_VERTEX, 0))): ColoredMesh {
            val buffer = ByteBuffer.allocateDirect(values.size * Float.SIZE_BYTES)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply { put(values); position(0) }
            return ColoredMesh(buffer, values.size / FLOATS_PER_VERTEX, layers)
        }
    }
}

internal class MeshBuilder(surfacePriorityStart: Int = 1) {
    // Tableau primitif qui grandit : une ArrayList<Float> mettait chaque nombre en boîte.
    private var values = FloatArray(INITIAL_FLOATS)
    private var size = 0
    private var placement: DecorPlacement? = null
    private var priority = 0
    private var nextSurfacePriority = surfacePriorityStart.coerceAtLeast(1)
    private val layerRuns = ArrayList<MeshLayer>()

    /** Each overlay gets a stable layer in construction order (also stable after loading). */
    fun surface(build: () -> Unit) {
        val previous = priority
        priority = nextSurfacePriority++
        try { build() } finally { priority = previous }
    }

    fun placed(value: DecorPlacement, build: () -> Unit) {
        check(placement == null) { "Nested decor transforms are not supported" }
        placement = value
        try { build() } finally { placement = null }
    }

    fun triangle(a: Vec3, b: Vec3, c: Vec3, color: FloatArray) {
        coloredTriangle(a, b, c, color, color, color)
    }

    fun coloredTriangle(a: Vec3, b: Vec3, c: Vec3, colorA: FloatArray, colorB: FloatArray, colorC: FloatArray) {
        val previous = layerRuns.lastOrNull()
        if (previous != null && previous.priority == priority) {
            previous.vertexCount += 3
        } else {
            layerRuns += MeshLayer(size / 10, 3, priority)
        }
        val normal = cross(b - a, c - a).normalized()
        vertex(a, normal, colorA)
        vertex(b, normal, colorB)
        vertex(c, normal, colorC)
    }

    fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, color: FloatArray) {
        triangle(a, b, c, color)
        triangle(a, c, d, color)
    }

    fun box(centerX: Float, centerY: Float, centerZ: Float, sizeX: Float, sizeY: Float, sizeZ: Float, color: FloatArray) {
        val left = centerX - sizeX * 0.5f
        val right = centerX + sizeX * 0.5f
        val bottom = centerY - sizeY * 0.5f
        val top = centerY + sizeY * 0.5f
        val back = centerZ - sizeZ * 0.5f
        val front = centerZ + sizeZ * 0.5f
        val lbb = Vec3(left, bottom, back)
        val rbb = Vec3(right, bottom, back)
        val ltb = Vec3(left, top, back)
        val rtb = Vec3(right, top, back)
        val lbf = Vec3(left, bottom, front)
        val rbf = Vec3(right, bottom, front)
        val ltf = Vec3(left, top, front)
        val rtf = Vec3(right, top, front)
        quad(lbf, rbf, rtf, ltf, color)
        quad(rbb, lbb, ltb, rtb, color)
        quad(rbf, rbb, rtb, rtf, color)
        quad(lbb, lbf, ltf, ltb, color)
        quad(ltf, rtf, rtb, ltb, color)
        quad(lbb, rbb, rbf, lbf, color)
    }

    /** Cylindre facetté dont l'axe suit X, pratique pour les roues. */
    fun cylinderX(centerX: Float, centerY: Float, centerZ: Float, length: Float, radius: Float, sides: Int, color: FloatArray) {
        val x0 = centerX - length * 0.5f
        val x1 = centerX + length * 0.5f
        repeat(sides) { side ->
            val angle0 = side.toFloat() / sides * 2f * PI.toFloat()
            val angle1 = (side + 1).toFloat() / sides * 2f * PI.toFloat()
            val y0 = centerY + cos(angle0) * radius
            val z0 = centerZ + sin(angle0) * radius
            val y1 = centerY + cos(angle1) * radius
            val z1 = centerZ + sin(angle1) * radius
            quad(Vec3(x0, y0, z0), Vec3(x0, y1, z1), Vec3(x1, y1, z1), Vec3(x1, y0, z0), color)
            triangle(Vec3(x0, centerY, centerZ), Vec3(x0, y1, z1), Vec3(x0, y0, z0), color)
            triangle(Vec3(x1, centerY, centerZ), Vec3(x1, y0, z0), Vec3(x1, y1, z1), color)
        }
    }

    /** Cylindre facetté vertical pour les cheminées, poignées et petits piliers. */
    fun cylinderY(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        height: Float,
        radius: Float,
        sides: Int,
        color: FloatArray
    ) {
        val bottom = centerY - height * 0.5f
        val top = centerY + height * 0.5f
        repeat(sides) { side ->
            val angle0 = side.toFloat() / sides * 2f * PI.toFloat()
            val angle1 = (side + 1).toFloat() / sides * 2f * PI.toFloat()
            val x0 = centerX + cos(angle0) * radius
            val z0 = centerZ + sin(angle0) * radius
            val x1 = centerX + cos(angle1) * radius
            val z1 = centerZ + sin(angle1) * radius
            quad(Vec3(x0, bottom, z0), Vec3(x0, top, z0), Vec3(x1, top, z1), Vec3(x1, bottom, z1), color)
            triangle(Vec3(centerX, top, centerZ), Vec3(x1, top, z1), Vec3(x0, top, z0), color)
            triangle(Vec3(centerX, bottom, centerZ), Vec3(x0, bottom, z0), Vec3(x1, bottom, z1), color)
        }
    }

    fun coneY(
        centerX: Float,
        bottomY: Float,
        centerZ: Float,
        height: Float,
        radius: Float,
        sides: Int,
        color: FloatArray
    ) {
        val apex = Vec3(centerX, bottomY + height, centerZ)
        repeat(sides) { side ->
            val angle0 = side.toFloat() / sides * 2f * PI.toFloat()
            val angle1 = (side + 1).toFloat() / sides * 2f * PI.toFloat()
            val base0 = Vec3(centerX + cos(angle0) * radius, bottomY, centerZ + sin(angle0) * radius)
            val base1 = Vec3(centerX + cos(angle1) * radius, bottomY, centerZ + sin(angle1) * radius)
            triangle(apex, base1, base0, color)
            triangle(Vec3(centerX, bottomY, centerZ), base0, base1, color)
        }
    }

    /** Ellipsoïde volontairement peu facetté : rond et mignon, mais très léger. */
    fun lowPolyEllipsoid(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        radiusX: Float,
        radiusY: Float,
        radiusZ: Float,
        rings: Int,
        sides: Int,
        color: FloatArray
    ) {
        fun point(ring: Int, side: Int): Vec3 {
            val latitude = ring.toFloat() / rings * PI.toFloat()
            val longitude = side.toFloat() / sides * 2f * PI.toFloat()
            return Vec3(
                centerX + sin(latitude) * cos(longitude) * radiusX,
                centerY + cos(latitude) * radiusY,
                centerZ + sin(latitude) * sin(longitude) * radiusZ
            )
        }
        repeat(rings) { ring ->
            repeat(sides) { side ->
                quad(
                    point(ring, side),
                    point(ring, side + 1),
                    point(ring + 1, side + 1),
                    point(ring + 1, side),
                    color
                )
            }
        }
    }

    fun build(): ColoredMesh {
        // Batch by layer without changing the vertex format used by every existing mesh.
        val sorted = FloatArray(size)
        val layers = ArrayList<MeshLayer>()
        var offset = 0
        for ((priority, runs) in layerRuns.groupBy { it.priority }.toSortedMap()) {
            val start = offset
            for (run in runs) {
                val count = run.vertexCount * 10
                System.arraycopy(values, run.firstVertex * 10, sorted, offset, count)
                offset += count
            }
            layers += MeshLayer(start / 10, (offset - start) / 10, priority)
        }
        return ColoredMesh.from(sorted, layers)
    }

    private fun vertex(position: Vec3, normal: Vec3, color: FloatArray) {
        if (size + 10 > values.size) values = values.copyOf(values.size * 2)
        val v = values
        var i = size
        val p = placement
        if (p == null) {
            v[i++] = position.x; v[i++] = position.y; v[i++] = position.z
            v[i++] = normal.x; v[i++] = normal.y; v[i++] = normal.z
        } else {
            v[i++] = p.x + p.rotatedX(position.x, position.z) * p.scale
            v[i++] = p.y + position.y * p.scale
            v[i++] = p.z + p.rotatedZ(position.x, position.z) * p.scale
            v[i++] = p.rotatedX(normal.x, normal.z)
            v[i++] = normal.y
            v[i++] = p.rotatedZ(normal.x, normal.z)
        }
        v[i++] = color[0]; v[i++] = color[1]; v[i++] = color[2]; v[i++] = color.getOrElse(3) { 1f }
        size = i
    }

    private fun cross(a: Vec3, b: Vec3) = Vec3(
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x
    )

    private companion object {
        const val INITIAL_FLOATS = 4096
    }
}
