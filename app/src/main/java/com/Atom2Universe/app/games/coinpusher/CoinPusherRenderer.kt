package com.Atom2Universe.app.games.coinpusher

import android.graphics.Color
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Thread GL : avance la physique à pas fixe (1/120 s), puis dessine l'ombre et la scène.
 * Le thread UI ne fait que déposer des demandes (lâcher de pièces) dans une file.
 */
class CoinPusherRenderer(private val level: CpLevel, val camera: CoinPusherCamera) : GLSurfaceView.Renderer {

    /** Appelé sur le thread GL quand des pièces tombent devant (types des pièces gagnées). */
    var onWon: ((IntArray) -> Unit)? = null

    private val drops = ConcurrentLinkedQueue<Float>()
    fun queueDrop(x: Float) { drops.add(x) }

    private var world = 0L
    private val maxCoins = 1000
    private val header = 4 + level.pushers.size * 4
    private val state: FloatBuffer = ByteBuffer.allocateDirect((header + maxCoins * 8) * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val wonTypes = IntArray(256)
    private var coinCount = 0
    private val rnd = Random(System.nanoTime())

    private var coinProg = 0; private var coinDepthProg = 0
    private var boxProg = 0; private var boxDepthProg = 0
    private var coinVao = 0; private var coinVbo = 0; private var instVbo = 0; private var coinVerts = 0
    private var staticVao = 0; private var staticVerts = 0
    private var glassVao = 0; private var glassVerts = 0
    private val pusherVao = IntArray(level.pushers.size); private val pusherVerts = IntArray(level.pushers.size)
    private var shadowFbo = 0; private var shadowTex = 0
    private val shadowSize = 2048

    private val lightDir = floatArrayOf(-.35f, 1f, .5f).also { v ->
        val l = kotlin.math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); for (i in 0..2) v[i] /= l
    }
    private val lightViewProj = FloatArray(16)

    private var width = 1; private var height = 1
    private var last = 0L
    private var acc = 0f
    private var time = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Contexte neuf (première fois ou perdu) : tout ce qui est GPU est recréé ; le monde physique est gardé.
        coinProg = program(CoinPusherShaders.COIN_VS, CoinPusherShaders.COIN_FS)
        coinDepthProg = program(CoinPusherShaders.COIN_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        boxProg = program(CoinPusherShaders.BOX_VS, CoinPusherShaders.BOX_FS)
        boxDepthProg = program(CoinPusherShaders.BOX_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        buildCoinMesh()
        buildBoxes()
        buildShadow()
        buildLight()
        if (world == 0L) createWorld()
        glEnable(GL_DEPTH_TEST)
        glEnable(GL_CULL_FACE)
        last = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w; height = h
        camera.resize(w, h)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 1f / 60 else ((now - last) / 1e9f).coerceIn(0f, .05f)
        last = now
        time += dt
        simulate(dt)
        camera.update(dt)
        drawShadow()
        drawScene()
    }

    fun release() {
        if (world != 0L) { CoinPusherNative.destroy(world); world = 0L }
    }

    // ---------------- Simulation ----------------

    private fun createWorld() {
        world = CoinPusherNative.create(level.boxesArray(), level.pushersArray(), level.paramsArray(),
            level.boardArray())
        for (c in level.coins) {
            CoinPusherNative.addCoin(world, c.x, c.y, c.z, c.qx, c.qy, c.qz, c.qw, 0f, 0f, 0f, c.type, !level.settled)
        }
        // Un tas éparpillé se tasse avant la première image ; un tas du banc est déjà au repos.
        if (!level.settled) repeat(90) { CoinPusherNative.step(world, STEP) }
        readState()
    }

    private fun simulate(dt: Float) {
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
        acc += dt
        var steps = 0
        while (acc >= STEP && steps < 4) { CoinPusherNative.step(world, STEP); acc -= STEP; steps++ }
        if (steps == 4) acc = 0f
        readState()
    }

    private fun randomType() = when (rnd.nextFloat()) { in 0f..0.5f -> 0; in 0.5f..0.8f -> 1; else -> 2 }

    private fun readState() {
        state.clear()
        coinCount = CoinPusherNative.read(world, state, wonTypes)
        val nWon = state.get(3).toInt()
        if (nWon > 0) onWon?.invoke(wonTypes.copyOf(nWon))
    }

    // ---------------- Ressources GPU ----------------

    private fun buildCoinMesh() {
        val seg = 40
        val r = level.coinRadius; val h = CoinDims.HALF_HEIGHT
        val v = ArrayList<Float>()
        fun add(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) { v += x; v += y; v += z; v += nx; v += ny; v += nz }
        for (i in 0 until seg) {
            val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            // dessus (sens antihoraire vu d'en haut)
            add(0f, h, 0f, 0f, 1f, 0f); add(c1 * r, h, s1 * r, 0f, 1f, 0f); add(c0 * r, h, s0 * r, 0f, 1f, 0f)
            // dessous
            add(0f, -h, 0f, 0f, -1f, 0f); add(c0 * r, -h, s0 * r, 0f, -1f, 0f); add(c1 * r, -h, s1 * r, 0f, -1f, 0f)
            // tranche
            add(c0 * r, -h, s0 * r, c0, 0f, s0); add(c0 * r, h, s0 * r, c0, 0f, s0); add(c1 * r, h, s1 * r, c1, 0f, s1)
            add(c0 * r, -h, s0 * r, c0, 0f, s0); add(c1 * r, h, s1 * r, c1, 0f, s1); add(c1 * r, -h, s1 * r, c1, 0f, s1)
        }
        coinVerts = v.size / 6
        val ids = IntArray(1)
        glGenVertexArrays(1, ids, 0); coinVao = ids[0]
        glBindVertexArray(coinVao)
        glGenBuffers(1, ids, 0); coinVbo = ids[0]
        glBindBuffer(GL_ARRAY_BUFFER, coinVbo)
        val fb = floats(v.toFloatArray())
        glBufferData(GL_ARRAY_BUFFER, fb.capacity() * 4, fb, GL_STATIC_DRAW)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, 24, 12)
        glGenBuffers(1, ids, 0); instVbo = ids[0]
        glBindBuffer(GL_ARRAY_BUFFER, instVbo)
        glBufferData(GL_ARRAY_BUFFER, maxCoins * 32, null, GL_DYNAMIC_DRAW)
        glEnableVertexAttribArray(3); glVertexAttribPointer(3, 3, GL_FLOAT, false, 32, 0); glVertexAttribDivisor(3, 1)
        glEnableVertexAttribArray(4); glVertexAttribPointer(4, 4, GL_FLOAT, false, 32, 12); glVertexAttribDivisor(4, 1)
        glEnableVertexAttribArray(5); glVertexAttribPointer(5, 1, GL_FLOAT, false, 32, 28); glVertexAttribDivisor(5, 1)
        glBindVertexArray(0)
    }

    private fun boxVertices(boxes: List<CpBox>): FloatArray {
        val out = ArrayList<Float>(boxes.size * 36 * 10)
        for (b in boxes) {
            val cr = Color.red(b.color) / 255f; val cg = Color.green(b.color) / 255f; val cb = Color.blue(b.color) / 255f
            val rc = cos(b.rotX); val rs = sin(b.rotX)
            fun quad(p: Array<FloatArray>, n: FloatArray) {
                for (i in intArrayOf(0, 1, 2, 0, 2, 3)) {
                    val q = p[i]
                    val ly = q[1] * b.hy; val lz = q[2] * b.hz
                    out += b.cx + q[0] * b.hx; out += b.cy + ly * rc - lz * rs; out += b.cz + ly * rs + lz * rc
                    out += n[0]; out += n[1] * rc - n[2] * rs; out += n[1] * rs + n[2] * rc
                    out += cr; out += cg; out += cb; out += b.glow
                }
            }
            fun f(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z)
            quad(arrayOf(f(1f, -1f, -1f), f(1f, 1f, -1f), f(1f, 1f, 1f), f(1f, -1f, 1f)), f(1f, 0f, 0f))
            quad(arrayOf(f(-1f, -1f, 1f), f(-1f, 1f, 1f), f(-1f, 1f, -1f), f(-1f, -1f, -1f)), f(-1f, 0f, 0f))
            quad(arrayOf(f(-1f, 1f, -1f), f(-1f, 1f, 1f), f(1f, 1f, 1f), f(1f, 1f, -1f)), f(0f, 1f, 0f))
            quad(arrayOf(f(-1f, -1f, 1f), f(-1f, -1f, -1f), f(1f, -1f, -1f), f(1f, -1f, 1f)), f(0f, -1f, 0f))
            quad(arrayOf(f(-1f, -1f, 1f), f(1f, -1f, 1f), f(1f, 1f, 1f), f(-1f, 1f, 1f)), f(0f, 0f, 1f))
            quad(arrayOf(f(1f, -1f, -1f), f(-1f, -1f, -1f), f(-1f, 1f, -1f), f(1f, 1f, -1f)), f(0f, 0f, -1f))
        }
        return out.toFloatArray()
    }

    private fun boxVao(data: FloatArray): Int {
        val ids = IntArray(1)
        glGenVertexArrays(1, ids, 0); val vao = ids[0]
        glBindVertexArray(vao)
        glGenBuffers(1, ids, 0)
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        val fb = floats(data)
        glBufferData(GL_ARRAY_BUFFER, fb.capacity() * 4, fb, GL_STATIC_DRAW)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 40, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, 40, 12)
        glEnableVertexAttribArray(2); glVertexAttribPointer(2, 4, GL_FLOAT, false, 40, 24)
        glBindVertexArray(0)
        return vao
    }

    private fun buildBoxes() {
        val s = boxVertices(level.solids.filter { !it.hidden } + level.decor)
        staticVao = boxVao(s); staticVerts = s.size / 10
        val g = boxVertices(level.solids.filter { it.hidden })
        glassVerts = g.size / 10
        if (glassVerts > 0) glassVao = boxVao(g)
        level.pushers.forEachIndexed { i, p ->
            // Plaque chromée + liseré lumineux sur l'arête avant.
            val b = p.box
            val trim = CpBox(b.cx, b.cy + b.hy - .03f, b.cz + b.hz + .02f, b.hx, .035f, .03f, 0xFFFFD27A.toInt(), glow = 1f)
            // Rebord incliné (même géométrie que dans coinpusher_core.h).
            val l = CpLevel.LIP_LENGTH; val a = CpLevel.LIP_ANGLE; val th = .07f
            val lip = CpBox(b.cx, b.cy + b.hy + .5f * l * sin(a) - th * cos(a), b.cz + b.hz - .5f * l * cos(a),
                b.hx, th, .5f * l, b.color, rotX = -a)
            val d = boxVertices(listOf(b, trim, lip))
            pusherVao[i] = boxVao(d); pusherVerts[i] = d.size / 10
        }
    }

    private fun buildShadow() {
        val ids = IntArray(1)
        glGenTextures(1, ids, 0); shadowTex = ids[0]
        glBindTexture(GL_TEXTURE_2D, shadowTex)
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_DEPTH_COMPONENT24, shadowSize, shadowSize)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        glGenFramebuffers(1, ids, 0); shadowFbo = ids[0]
        glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadowTex, 0)
        glDrawBuffers(1, intArrayOf(GL_NONE), 0)
        glReadBuffer(GL_NONE)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    private fun buildLight() {
        val cx = 0f; val cy = level.topY * .35f; val cz = (level.frontZ + level.backZ) / 2
        val d = 40f
        val view = FloatArray(16); val proj = FloatArray(16)
        Matrix.setLookAtM(view, 0, cx + lightDir[0] * d, cy + lightDir[1] * d, cz + lightDir[2] * d, cx, cy, cz, 0f, 1f, 0f)
        val half = maxOf(level.halfWidth + 3f, (level.frontZ - level.backZ) / 2 + 2f) + level.topY * .25f
        Matrix.orthoM(proj, 0, -half, half, -half, half, d - 25f, d + 25f)
        Matrix.multiplyMM(lightViewProj, 0, proj, 0, view, 0)
    }

    // ---------------- Dessin ----------------

    private fun uploadInstances() {
        if (coinCount == 0) return
        glBindBuffer(GL_ARRAY_BUFFER, instVbo)
        state.position(header)
        glBufferSubData(GL_ARRAY_BUFFER, 0, coinCount * 32, state)
        state.position(0)
    }

    private fun pusherUniforms(prog: Int, i: Int) {
        val p = level.pushers[i]
        val o = 4 + i * 4
        glUniform3f(glGetUniformLocation(prog, "uOrigin"), p.box.cx, p.box.cy, p.box.cz)
        glUniform3f(glGetUniformLocation(prog, "uOffset"),
            state.get(o) - p.box.cx, state.get(o + 1) - p.box.cy, state.get(o + 2) - p.box.cz)
        glUniform1f(glGetUniformLocation(prog, "uAngle"), state.get(o + 3))
    }

    private fun staticUniforms(prog: Int) {
        glUniform3f(glGetUniformLocation(prog, "uOrigin"), 0f, 0f, 0f)
        glUniform3f(glGetUniformLocation(prog, "uOffset"), 0f, 0f, 0f)
        glUniform1f(glGetUniformLocation(prog, "uAngle"), 0f)
    }

    private fun drawShadow() {
        uploadInstances()
        glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo)
        glViewport(0, 0, shadowSize, shadowSize)
        glClear(GL_DEPTH_BUFFER_BIT)
        glCullFace(GL_FRONT)
        glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(1.5f, 3f)

        glUseProgram(boxDepthProg)
        glUniformMatrix4fv(glGetUniformLocation(boxDepthProg, "uLightViewProj"), 1, false, lightViewProj, 0)
        staticUniforms(boxDepthProg)
        glBindVertexArray(staticVao); glDrawArrays(GL_TRIANGLES, 0, staticVerts)
        for (i in level.pushers.indices) {
            pusherUniforms(boxDepthProg, i)
            glBindVertexArray(pusherVao[i]); glDrawArrays(GL_TRIANGLES, 0, pusherVerts[i])
        }
        glCullFace(GL_BACK)
        glUseProgram(coinDepthProg)
        glUniformMatrix4fv(glGetUniformLocation(coinDepthProg, "uLightViewProj"), 1, false, lightViewProj, 0)
        glBindVertexArray(coinVao)
        if (coinCount > 0) glDrawArraysInstanced(GL_TRIANGLES, 0, coinVerts, coinCount)
        glDisable(GL_POLYGON_OFFSET_FILL)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    private fun commonUniforms(prog: Int) {
        glUniformMatrix4fv(glGetUniformLocation(prog, "uViewProj"), 1, false, camera.viewProj, 0)
        glUniformMatrix4fv(glGetUniformLocation(prog, "uLightViewProj"), 1, false, lightViewProj, 0)
        glUniform3f(glGetUniformLocation(prog, "uEye"), camera.eye[0], camera.eye[1], camera.eye[2])
        glUniform3f(glGetUniformLocation(prog, "uLightDir"), lightDir[0], lightDir[1], lightDir[2])
        glUniform1i(glGetUniformLocation(prog, "uShadowMap"), 0)
        glUniform1f(glGetUniformLocation(prog, "uShadowTexel"), 1f / shadowSize)
    }

    private fun drawScene() {
        glViewport(0, 0, width, height)
        glClearColor(.035f, .045f, .07f, 1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, shadowTex)

        glUseProgram(boxProg)
        commonUniforms(boxProg)
        glUniform1f(glGetUniformLocation(boxProg, "uTime"), time)
        glUniform1f(glGetUniformLocation(boxProg, "uAlpha"), 1f)
        staticUniforms(boxProg)
        glBindVertexArray(staticVao); glDrawArrays(GL_TRIANGLES, 0, staticVerts)
        for (i in level.pushers.indices) {
            pusherUniforms(boxProg, i)
            glBindVertexArray(pusherVao[i]); glDrawArrays(GL_TRIANGLES, 0, pusherVerts[i])
        }

        glUseProgram(coinProg)
        commonUniforms(coinProg)
        glUniform1f(glGetUniformLocation(coinProg, "uRadius"), level.coinRadius)
        glBindVertexArray(coinVao)
        if (coinCount > 0) glDrawArraysInstanced(GL_TRIANGLES, 0, coinVerts, coinCount)

        // Vitre de la planche, transparente, en dernier.
        if (glassVerts > 0) {
            glUseProgram(boxProg)
            glUniform1f(glGetUniformLocation(boxProg, "uAlpha"), .16f)
            staticUniforms(boxProg)
            glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
            glDepthMask(false)
            glBindVertexArray(glassVao); glDrawArrays(GL_TRIANGLES, 0, glassVerts)
            glDepthMask(true); glDisable(GL_BLEND)
        }
        glBindVertexArray(0)
    }

    // ---------------- Outils ----------------

    private fun floats(a: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

    private fun shader(type: Int, src: String): Int {
        val s = glCreateShader(type)
        glShaderSource(s, src); glCompileShader(s)
        val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(TAG, "shader: " + glGetShaderInfoLog(s))
        return s
    }

    private fun program(vs: String, fs: String): Int {
        val p = glCreateProgram()
        glAttachShader(p, shader(GL_VERTEX_SHADER, vs)); glAttachShader(p, shader(GL_FRAGMENT_SHADER, fs))
        glLinkProgram(p)
        val ok = IntArray(1); glGetProgramiv(p, GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(TAG, "program: " + glGetProgramInfoLog(p))
        return p
    }

    companion object {
        private const val TAG = "CoinPusher"
        const val STEP = 1f / 120f
        private const val SIN45 = .70710678f
    }
}
