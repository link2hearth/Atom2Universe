package com.Atom2Universe.app.games.coinpusher

import android.graphics.Color
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Thread GL : dessine l'ombre et la scène d'après le dernier état publié par le fil physique ([CoinPusherSim]),
 * sans jamais l'attendre. Pièces en trois finesses : proches (rondes), lointaines et ombre (moins de facettes).
 */
class CoinPusherRenderer(private val level: CpLevel, val camera: CoinPusherCamera, private val sim: CoinPusherSim,
                         private val reels: CoinPusherReels? = null) : GLSurfaceView.Renderer {

    /** Instant ([CpClock]) du dernier passage par la fente bonus : elle s'allume un moment. */
    @Volatile var gateHitAt = -10.0

    // Machine à sous : écran des rouleaux (image de [reels]) et fente bonus (dessinée à sa position du moment).
    private var panelProg = 0; private var panelVao = 0; private var panelTex = 0
    private var gateVao = 0; private var gateHitVao = 0; private var gateVerts = 0

    private val maxCoins = CoinPusherSim.MAX_COINS
    private val header get() = sim.header
    private val state get() = sim.state
    private var coinCount = 0

    // Instances triées : proches d'abord, puis lointaines (finesse selon la taille à l'écran).
    private val coinData = FloatArray(maxCoins * 8)
    private val sorted: FloatBuffer = ByteBuffer.allocateDirect(maxCoins * 32).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var nearCount = 0
    private var instancesDirty = true

    private class CoinMesh(val vao: Int, val verts: Int)
    private var coinProg = 0; private var coinDepthProg = 0
    private var itemProg = 0; private var itemDepthProg = 0
    private val itemVao = IntArray(CpItemKind.entries.size); private val itemVerts = IntArray(CpItemKind.entries.size)
    private var boxProg = 0; private var boxDepthProg = 0
    private var instVbo = 0
    private lateinit var nearMesh: CoinMesh
    private lateinit var farMesh: CoinMesh
    private lateinit var shadowMesh: CoinMesh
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
    // Mesure (debug) : images par seconde et pire écart entre deux images.
    private var statFrames = 0; private var statWorst = 0L; private var statSince = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Contexte neuf (première fois ou perdu) : tout ce qui est GPU est recréé ; le monde physique est gardé.
        coinProg = program(CoinPusherShaders.COIN_VS, CoinPusherShaders.COIN_FS)
        coinDepthProg = program(CoinPusherShaders.COIN_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        boxProg = program(CoinPusherShaders.BOX_VS, CoinPusherShaders.BOX_FS)
        boxDepthProg = program(CoinPusherShaders.BOX_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        itemProg = program(CoinPusherShaders.ITEM_VS, CoinPusherShaders.ITEM_FS)
        itemDepthProg = program(CoinPusherShaders.ITEM_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        CpItemKind.entries.forEach { k ->
            val d = CoinPusherItemMeshes.build(k)
            itemVao[k.ordinal] = boxVao(d); itemVerts[k.ordinal] = d.size / 10
        }
        buildCoinMeshes()
        buildBoxes()
        buildShadow()
        buildLight()
        buildSlot()
        instancesDirty = true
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
        if (com.Atom2Universe.app.BuildConfig.DEBUG) {
            if (last != 0L) { statFrames++; statWorst = maxOf(statWorst, now - last) }
            if (statSince == 0L) statSince = now
            if (now - statSince > 5_000_000_000L) {
                Log.d(TAG, "dessin : %d images/s (pire écart %.1f ms), %d pièces dont %d proches".format(
                    (statFrames * 1e9 / (now - statSince)).toInt(), statWorst / 1e6, coinCount, nearCount))
                statFrames = 0; statWorst = 0L; statSince = now
            }
        }
        last = now
        time += dt
        if (sim.acquire()) instancesDirty = true
        camera.update(dt)
        if (reels != null) {
            reels.update(dt)
            if (reels.draw()) {
                glBindTexture(GL_TEXTURE_2D, panelTex)
                GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, reels.bitmap)
            }
        }
        if (instancesDirty) { uploadInstances(); instancesDirty = false }
        drawShadow()
        drawScene()
    }

    // ---------------- Ressources GPU ----------------

    private fun buildCoinMeshes() {
        val ids = IntArray(1)
        glGenBuffers(1, ids, 0); instVbo = ids[0]
        glBindBuffer(GL_ARRAY_BUFFER, instVbo)
        glBufferData(GL_ARRAY_BUFFER, maxCoins * 32, null, GL_DYNAMIC_DRAW)
        nearMesh = coinMesh(36)
        farMesh = coinMesh(16)
        shadowMesh = coinMesh(12)
    }

    /** Pièce à [seg] facettes (dessus, dessous, tranche) ; ses instances sont lues dans instVbo. */
    private fun coinMesh(seg: Int): CoinMesh {
        val r = level.coinRadius; val h = CoinDims.HALF_HEIGHT
        val v = FloatArray(seg * 12 * 6)
        var k = 0
        fun add(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
            v[k++] = x; v[k++] = y; v[k++] = z; v[k++] = nx; v[k++] = ny; v[k++] = nz
        }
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
        val ids = IntArray(1)
        glGenVertexArrays(1, ids, 0); val vao = ids[0]
        glBindVertexArray(vao)
        glGenBuffers(1, ids, 0)
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        val fb = floats(v)
        glBufferData(GL_ARRAY_BUFFER, fb.capacity() * 4, fb, GL_STATIC_DRAW)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, 24, 12)
        glEnableVertexAttribArray(3); glVertexAttribDivisor(3, 1)
        glEnableVertexAttribArray(4); glVertexAttribDivisor(4, 1)
        glEnableVertexAttribArray(5); glVertexAttribDivisor(5, 1)
        instancePointers(0)
        glBindVertexArray(0)
        return CoinMesh(vao, v.size / 6)
    }

    /** Pointe les attributs d'instance du VAO lié sur instVbo, à partir de la pièce n° [first]. */
    private fun instancePointers(first: Int) {
        glBindBuffer(GL_ARRAY_BUFFER, instVbo)
        val o = first * 32
        glVertexAttribPointer(3, 3, GL_FLOAT, false, 32, o)
        glVertexAttribPointer(4, 4, GL_FLOAT, false, 32, o + 12)
        glVertexAttribPointer(5, 1, GL_FLOAT, false, 32, o + 28)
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

    private fun buildSlot() {
        val s = level.slot ?: return
        val r = reels ?: return
        panelProg = program(CoinPusherShaders.PANEL_VS, CoinPusherShaders.PANEL_FS)
        val x0 = -s.panelHalfW; val x1 = s.panelHalfW
        val y0 = s.panelY - s.panelHalfH; val y1 = s.panelY + s.panelHalfH; val z = s.panelZ
        // Deux triangles face au joueur ; v = 0 en haut de l'image.
        val v = floatArrayOf(
            x0, y0, z, 0f, 1f, x1, y0, z, 1f, 1f, x1, y1, z, 1f, 0f,
            x0, y0, z, 0f, 1f, x1, y1, z, 1f, 0f, x0, y1, z, 0f, 0f)
        val ids = IntArray(1)
        glGenVertexArrays(1, ids, 0); panelVao = ids[0]
        glBindVertexArray(panelVao)
        glGenBuffers(1, ids, 0)
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        val fb = floats(v)
        glBufferData(GL_ARRAY_BUFFER, fb.capacity() * 4, fb, GL_STATIC_DRAW)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 20, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 2, GL_FLOAT, false, 20, 12)
        glBindVertexArray(0)
        glGenTextures(1, ids, 0); panelTex = ids[0]
        glBindTexture(GL_TEXTURE_2D, panelTex)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        r.draw()
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, r.bitmap, 0)
        // Fente bonus : barre lumineuse dorée, blanche quand une pièce vient d'y passer.
        val gate = CpBox(0f, s.gateY, s.gateZ, s.gateHalf, .08f, .06f, 0xFFFFC23A.toInt(), glow = 1f)
        val idle = boxVertices(listOf(gate))
        gateVao = boxVao(idle); gateVerts = idle.size / 10
        gateHitVao = boxVao(boxVertices(listOf(gate.copy(color = 0xFFFFFFFF.toInt()))))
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

    /**
     * Envoie les pièces à la carte graphique, proches d'abord : une pièce qui fait moins de [FAR_PIXELS] de rayon
     * à l'écran prend le maillage à 16 facettes (la différence ne se voit pas à cette taille).
     */
    private fun uploadInstances() {
        coinCount = sim.coinCount
        if (coinCount == 0) return
        val st = state
        st.position(header)
        st.get(coinData, 0, coinCount * 8)
        st.position(0)
        // Taille à l'écran : rayon × (hauteur / 2) / tan(champ / 2) / distance ; proj[5] = 1 / tan(champ / 2).
        val k = level.coinRadius * height * .5f * camera.proj[5] / FAR_PIXELS
        val far2 = k * k
        val ex = camera.eye[0]; val ey = camera.eye[1]; val ez = camera.eye[2]
        sorted.clear()
        nearCount = 0
        for (pass in 0..1) {
            for (i in 0 until coinCount) {
                val o = i * 8
                val dx = coinData[o] - ex; val dy = coinData[o + 1] - ey; val dz = coinData[o + 2] - ez
                val near = dx * dx + dy * dy + dz * dz < far2
                if (near == (pass == 0)) sorted.put(coinData, o, 8)
            }
            if (pass == 0) nearCount = sorted.position() / 8
        }
        sorted.position(0)
        glBindBuffer(GL_ARRAY_BUFFER, instVbo)
        glBufferSubData(GL_ARRAY_BUFFER, 0, coinCount * 32, sorted)
        // Les lointaines commencent après les proches.
        glBindVertexArray(farMesh.vao)
        instancePointers(nearCount)
        glBindVertexArray(0)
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
        glBindVertexArray(shadowMesh.vao)
        if (coinCount > 0) glDrawArraysInstanced(GL_TRIANGLES, 0, shadowMesh.verts, coinCount)
        glUseProgram(itemDepthProg)
        glUniformMatrix4fv(glGetUniformLocation(itemDepthProg, "uLightViewProj"), 1, false, lightViewProj, 0)
        drawItems(itemDepthProg)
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
        level.slot?.let { s ->
            if (gateVao == 0) return@let
            val now = CpClock.now()
            glUniform3f(glGetUniformLocation(boxProg, "uOrigin"), 0f, 0f, 0f)
            glUniform3f(glGetUniformLocation(boxProg, "uOffset"), s.gateX(now), 0f, 0f)
            glUniform1f(glGetUniformLocation(boxProg, "uAngle"), 0f)
            glBindVertexArray(if (now - gateHitAt < GATE_FLASH) gateHitVao else gateVao)
            glDrawArrays(GL_TRIANGLES, 0, gateVerts)
        }

        if (panelVao != 0) {
            glUseProgram(panelProg)
            glUniformMatrix4fv(glGetUniformLocation(panelProg, "uViewProj"), 1, false, camera.viewProj, 0)
            glUniform1i(glGetUniformLocation(panelProg, "uTex"), 1)
            glActiveTexture(GL_TEXTURE1)
            glBindTexture(GL_TEXTURE_2D, panelTex)
            glBindVertexArray(panelVao); glDrawArrays(GL_TRIANGLES, 0, 6)
            glActiveTexture(GL_TEXTURE0)
        }

        glUseProgram(coinProg)
        commonUniforms(coinProg)
        glUniform1f(glGetUniformLocation(coinProg, "uRadius"), level.coinRadius)
        if (nearCount > 0) { glBindVertexArray(nearMesh.vao); glDrawArraysInstanced(GL_TRIANGLES, 0, nearMesh.verts, nearCount) }
        if (coinCount > nearCount) { glBindVertexArray(farMesh.vao); glDrawArraysInstanced(GL_TRIANGLES, 0, farMesh.verts, coinCount - nearCount) }

        glUseProgram(itemProg)
        commonUniforms(itemProg)
        drawItems(itemProg)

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

    /** Gros objets de l'état affiché, un appel chacun (position et rotation en uniformes). */
    private fun drawItems(prog: Int) {
        val st = state
        val n = sim.itemCount.coerceIn(0, CoinPusherSim.MAX_ITEMS)
        if (n == 0) return
        val uPos = glGetUniformLocation(prog, "uPos"); val uRot = glGetUniformLocation(prog, "uRot")
        val o0 = sim.itemOffset
        for (i in 0 until n) {
            val o = o0 + i * 8
            val kind = st.get(o + 7).toInt().coerceIn(0, CpItemKind.entries.size - 1)
            glUniform3f(uPos, st.get(o), st.get(o + 1), st.get(o + 2))
            glUniform4f(uRot, st.get(o + 3), st.get(o + 4), st.get(o + 5), st.get(o + 6))
            glBindVertexArray(itemVao[kind]); glDrawArrays(GL_TRIANGLES, 0, itemVerts[kind])
        }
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
        /** En dessous de ce rayon à l'écran (pixels de l'image 3D), une pièce prend le maillage simplifié. */
        private const val FAR_PIXELS = 26f
        /** Durée (s) pendant laquelle la fente bonus reste allumée après un passage. */
        private const val GATE_FLASH = .6
    }
}
