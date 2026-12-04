package com.Atom2Universe.app.games.coinpusher

import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.TimeZone
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Thread GL : dessine l'ombre et la scène d'après le dernier état publié par le fil physique ([CoinPusherSim]),
 * sans jamais l'attendre. Pièces en trois finesses : proches (rondes), lointaines et ombre (moins de facettes).
 * Le décor (caisson, salle, vitres, lampes, projecteurs) vient de [CpScenery].
 */
class CoinPusherRenderer(private val level: CpLevel, val camera: CoinPusherCamera, private val sim: CoinPusherSim,
                         private val reels: CoinPusherReels? = null) : GLSurfaceView.Renderer {

    /** Instant ([CpClock]) du dernier passage par la fente bonus : elle s'allume un moment. */
    @Volatile var gateHitAt = -10.0

    private val scenery = CpScenery.build(level)
    private val theme = scenery.theme

    // Machine à sous : écran des rouleaux (image de [reels]) et fente bonus (dessinée à sa position du moment).
    private var panelProg = 0; private var panelVao = 0; private var panelTex = 0
    private var gate: Draw? = null; private var gateHit: Draw? = null

    private val maxCoins = CoinPusherSim.MAX_COINS
    private val header get() = sim.header
    private val state get() = sim.state
    private var coinCount = 0

    // Instances triées : proches d'abord, puis lointaines (finesse selon la taille à l'écran).
    private val coinData = FloatArray(maxCoins * 8)
    /** Poses d'avant le dernier pas de la physique (7 flottants par pièce), pour glisser de l'une à l'autre. */
    private val prevData = FloatArray(maxCoins * 7)
    /** Avancée entre les poses d'avant et celles du dernier pas (0 à 1) : la physique (60 pas/s) et l'écran ne
     *  tombent pas en même temps, l'image montre l'état d'il y a un pas, glissé au bon moment. */
    private var blend = 1f
    private val sorted: FloatBuffer = ByteBuffer.allocateDirect(maxCoins * 32).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var nearCount = 0
    private var instancesDirty = true

    private class CoinMesh(val vao: Int, val verts: Int)
    private class Draw(val vao: Int, val verts: Int)
    private var coinProg = 0; private var coinDepthProg = 0
    private var itemProg = 0; private var itemDepthProg = 0
    private var sceneProg = 0; private var sceneDepthProg = 0; private var beamProg = 0; private var lampProg = 0
    private val itemVao = IntArray(CpItemKind.entries.size); private val itemVerts = IntArray(CpItemKind.entries.size)
    private var instVbo = 0
    private lateinit var nearMesh: CoinMesh
    private lateinit var farMesh: CoinMesh
    private lateinit var shadowMesh: CoinMesh
    private lateinit var machine: Draw
    private lateinit var room: Draw
    private var glass: Draw? = null
    private var beams: Draw? = null
    private val gearDraws = ArrayList<Draw>()
    private val pusherDraws = arrayOfNulls<Draw>(level.pushers.size)
    private var lampVao = 0
    private var shadowFbo = 0; private var shadowTex = 0
    private val shadowSize = 2048

    private val lightDir = floatArrayOf(-.35f, 1f, .5f).also { v ->
        val l = kotlin.math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); for (i in 0..2) v[i] /= l
    }
    private val lightViewProj = FloatArray(16)
    private val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val model = FloatArray(16)
    private val keyCol = rgb(theme.key); private val ambTop = rgb(theme.ambTop); private val ambBottom = rgb(theme.ambBottom)
    private val accent = rgb(theme.lampA)
    private val hands = FloatArray(2)
    private val tzOffset = TimeZone.getDefault().rawOffset.toLong()

    private var width = 1; private var height = 1
    private var noiseTex = 0
    private var last = 0L
    private var time = 0f
    // Mesure (debug) : images par seconde et pire écart entre deux images.
    private var statFrames = 0; private var statWorst = 0L; private var statSince = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Contexte neuf (première fois ou perdu) : tout ce qui est GPU est recréé ; le monde physique est gardé.
        coinProg = program(CoinPusherShaders.COIN_VS, CoinPusherShaders.COIN_FS)
        coinDepthProg = program(CoinPusherShaders.COIN_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        sceneProg = program(CoinPusherShaders.SCENE_VS, CoinPusherShaders.SCENE_FS)
        sceneDepthProg = program(CoinPusherShaders.SCENE_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        beamProg = program(CoinPusherShaders.SCENE_VS, CoinPusherShaders.BEAM_FS)
        lampProg = program(CoinPusherShaders.LAMP_VS, CoinPusherShaders.LAMP_FS)
        itemProg = program(CoinPusherShaders.ITEM_VS, CoinPusherShaders.ITEM_FS)
        itemDepthProg = program(CoinPusherShaders.ITEM_DEPTH_VS, CoinPusherShaders.DEPTH_FS)
        CpItemKind.entries.forEach { k ->
            val d = CoinPusherItemMeshes.build(k)
            itemVao[k.ordinal] = itemMeshVao(d); itemVerts[k.ordinal] = d.size / 10
        }
        buildCoinMeshes()
        buildScenery()
        buildShadow()
        buildNoise()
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
        val b = ((now - sim.frameTime) / 1e9f / CoinPusherSim.STEP).coerceIn(0f, 1f)
        if (b != blend) { blend = b; instancesDirty = true }
        camera.update(dt)
        if (reels != null) {
            reels.update(dt)
            if (reels.draw()) {
                glBindTexture(GL_TEXTURE_2D, panelTex)
                GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, reels.bitmap)
            }
        }
        if (theme.artMat == CpMat.CLOCK) {
            // Aiguilles à l'heure locale (minutes continues).
            val ms = System.currentTimeMillis() + tzOffset
            val min = (ms % 3_600_000L) / 3_600_000.0
            val hour = (ms % 43_200_000L) / 43_200_000.0
            hands[0] = (hour * 2 * PI).toFloat(); hands[1] = (min * 2 * PI).toFloat()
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

    /** Maillage d'objet (x y z, normale, couleur, matière : 10 nombres par sommet). */
    private fun itemMeshVao(data: FloatArray): Int {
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

    /** Maillage du décor ([CpMesh], 11 nombres par sommet). */
    private fun sceneDraw(mesh: CpMesh): Draw {
        val data = mesh.array()
        val ids = IntArray(1)
        glGenVertexArrays(1, ids, 0); val vao = ids[0]
        glBindVertexArray(vao)
        glGenBuffers(1, ids, 0)
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        val fb = floats(data)
        glBufferData(GL_ARRAY_BUFFER, fb.capacity() * 4, fb, GL_STATIC_DRAW)
        val st = CpMesh.STRIDE * 4
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, st, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, st, 12)
        glEnableVertexAttribArray(2); glVertexAttribPointer(2, 4, GL_FLOAT, false, st, 24)
        glEnableVertexAttribArray(3); glVertexAttribPointer(3, 1, GL_FLOAT, false, st, 40)
        glBindVertexArray(0)
        return Draw(vao, mesh.verts)
    }

    private fun buildScenery() {
        machine = sceneDraw(scenery.machine)
        room = sceneDraw(scenery.room)
        glass = if (scenery.glass.verts > 0) sceneDraw(scenery.glass) else null
        beams = if (scenery.beams.verts > 0) sceneDraw(scenery.beams) else null
        gearDraws.clear()
        scenery.gears.forEach { gearDraws += sceneDraw(it.mesh) }
        level.pushers.forEachIndexed { i, p ->
            val b = p.box
            if (p.spin != 0f) {
                // Plateau tournant (Le manège) : secteurs de deux couleurs, couronne dorée, lampes sur le bord, moyeu.
                val m = CpMesh()
                val top = b.cy + b.hy + .004f
                val seg = 72; val sectors = 12
                m.cylinderY(b.cx, b.cy - b.hy, top, b.cz, b.hx, seg, theme.trim, theme.trimMat)
                val up = floatArrayOf(0f, 1f, 0f)
                val rIn = b.hx - .22f
                for (k in 0 until seg) {
                    val a0 = (k * 2 * PI / seg).toFloat(); val a1 = ((k + 1) * 2 * PI / seg).toFloat()
                    val col = if ((k * sectors / seg) % 2 == 0) theme.cabinet else theme.pusher
                    fun at(rr: Float, a: Float, y: Float = top + .002f) = floatArrayOf(b.cx + rr * cos(a), y, b.cz + rr * sin(a))
                    m.triN(floatArrayOf(b.cx, top + .002f, b.cz), up, at(rIn, a0), up, at(rIn, a1), up, col, CpMat.PAINT)
                    m.quad(at(rIn, a0), at(b.hx, a0), at(b.hx, a1), at(rIn, a1), up, theme.trim, theme.trimMat)
                    // Une lampe sur deux secteurs.
                    if (k % (seg / (2 * sectors)) == 0) {
                        val am = (a0 + a1) / 2; val rm = (rIn + b.hx) / 2; val w = .06f
                        m.quad(at(rm - w, am - w / rm, top + .006f), at(rm + w, am - w / rm, top + .006f),
                            at(rm + w, am + w / rm, top + .006f), at(rm - w, am + w / rm, top + .006f), up, theme.strip, CpMat.PAINT, glow = 1f)
                    }
                }
                m.cylinderY(b.cx, top, top + .05f, b.cz, .45f, 24, theme.trim, theme.trimMat)
                pusherDraws[i] = sceneDraw(m)
                return@forEachIndexed
            }
            // Plaque brossée, face avant chromée, liseré lumineux sur l'arête avant, rebord incliné.
            val m = CpMesh()
            m.box(b.cx, b.cy, b.cz, b.hx, b.hy, b.hz, theme.pusher, CpMat.BRUSHED)
            m.box(b.cx, b.cy - .04f, b.cz + b.hz + .012f, b.hx - .03f, b.hy - .1f, .012f, theme.trim, theme.trimMat)
            m.box(b.cx, b.cy + b.hy - .03f, b.cz + b.hz + .02f, b.hx, .035f, .03f, theme.strip, CpMat.PAINT, glow = 1f)
            // Rebord incliné (même géométrie que dans coinpusher_core.h).
            val l = CpLevel.LIP_LENGTH; val a = CpLevel.LIP_ANGLE; val th = .07f
            m.box(b.cx, b.cy + b.hy + .5f * l * sin(a) - th * cos(a), b.cz + b.hz - .5f * l * cos(a),
                b.hx, th, .5f * l, theme.pusher, CpMat.BRUSHED, rotX = -a)
            pusherDraws[i] = sceneDraw(m)
        }
        // Petites lampes : un carré (deux triangles) répété pour chaque lampe.
        val ids = IntArray(2)
        glGenVertexArrays(1, ids, 0); lampVao = ids[0]
        glBindVertexArray(lampVao)
        glGenBuffers(2, ids, 0)
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        val corners = floats(floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f))
        glBufferData(GL_ARRAY_BUFFER, corners.capacity() * 4, corners, GL_STATIC_DRAW)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 2, GL_FLOAT, false, 8, 0)
        glBindBuffer(GL_ARRAY_BUFFER, ids[1])
        val lamps = floats(scenery.lamps.data.copyOf(scenery.lamps.count * 8))
        glBufferData(GL_ARRAY_BUFFER, maxOf(4, lamps.capacity() * 4), lamps, GL_STATIC_DRAW)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, 32, 0); glVertexAttribDivisor(1, 1)
        glEnableVertexAttribArray(2); glVertexAttribPointer(2, 3, GL_FLOAT, false, 32, 12); glVertexAttribDivisor(2, 1)
        glEnableVertexAttribArray(3); glVertexAttribPointer(3, 2, GL_FLOAT, false, 32, 24); glVertexAttribDivisor(3, 1)
        glBindVertexArray(0)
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
        val idle = CpMesh().apply { box(0f, s.gateY, s.gateZ, s.gateHalf, .08f, .06f, 0xFFFFC23A.toInt(), CpMat.PAINT, glow = 1f) }
        val hit = CpMesh().apply { box(0f, s.gateY, s.gateZ, s.gateHalf, .08f, .06f, 0xFFFFFFFF.toInt(), CpMat.PAINT, glow = 1f) }
        gate = sceneDraw(idle); gateHit = sceneDraw(hit)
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
        val half = maxOf(level.frontHalfWidth + 3f, (level.frontZ - level.backZ) / 2 + 2f) + level.topY * .25f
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
        if (blend < 1f) blendCoins()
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

    /**
     * Pièces : de la pose d'avant le dernier pas à la nouvelle, selon [blend] (position en ligne droite, rotation par
     * quaternion normalisé). Une pièce qui a sauté trop loin en un pas (filet, nouvelle pièce) est montée telle quelle.
     */
    private fun blendCoins() {
        val pv = sim.prevState
        pv.position(level.pushers.size * 4)
        pv.get(prevData, 0, coinCount * 7)
        pv.position(0)
        val t = blend
        for (i in 0 until coinCount) {
            val o = i * 8; val p = i * 7
            val dx = coinData[o] - prevData[p]; val dy = coinData[o + 1] - prevData[p + 1]; val dz = coinData[o + 2] - prevData[p + 2]
            if (dx * dx + dy * dy + dz * dz > TELEPORT2) continue
            coinData[o] = prevData[p] + dx * t
            coinData[o + 1] = prevData[p + 1] + dy * t
            coinData[o + 2] = prevData[p + 2] + dz * t
            blendQuat(coinData, o + 3, prevData, p + 3, t)
        }
    }

    /** Quaternion de [dst] (à l'indice [d]) ← mélange de celui de [src] (indice [s]) vers lui-même, part [t]. */
    private fun blendQuat(dst: FloatArray, d: Int, src: FloatArray, s: Int, t: Float) {
        val ax = src[s]; val ay = src[s + 1]; val az = src[s + 2]; val aw = src[s + 3]
        var bx = dst[d]; var by = dst[d + 1]; var bz = dst[d + 2]; var bw = dst[d + 3]
        if (ax * bx + ay * by + az * bz + aw * bw < 0f) { bx = -bx; by = -by; bz = -bz; bw = -bw }
        val x = ax + (bx - ax) * t; val y = ay + (by - ay) * t; val z = az + (bz - az) * t; val w = aw + (bw - aw) * t
        val n = sqrt(x * x + y * y + z * z + w * w)
        if (n < 1e-6f) return
        dst[d] = x / n; dst[d + 1] = y / n; dst[d + 2] = z / n; dst[d + 3] = w / n
    }

    /** Matrice du pousseur n° [i] : décalage et rotation autour de Y (autour de son centre) publiés par la physique. */
    private fun pusherModel(i: Int): FloatArray {
        val b = level.pushers[i].box
        val o = 4 + i * 4
        val pv = sim.prevState
        val q = i * 4
        val t = blend
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, pv.get(q) + (state.get(o) - pv.get(q)) * t,
            pv.get(q + 1) + (state.get(o + 1) - pv.get(q + 1)) * t, pv.get(q + 2) + (state.get(o + 2) - pv.get(q + 2)) * t)
        val angle = pv.get(q + 3) + (state.get(o + 3) - pv.get(q + 3)) * t
        Matrix.rotateM(model, 0, Math.toDegrees(angle.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.translateM(model, 0, -b.cx, -b.cy, -b.cz)
        return model
    }

    private fun gearModel(g: CpGear): FloatArray {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, g.x, g.y, g.z)
        Matrix.rotateM(model, 0, Math.toDegrees(g.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.rotateM(model, 0, Math.toDegrees((g.speed * time).toDouble()).toFloat(), 0f, 0f, 1f)
        return model
    }

    private fun draw(prog: Int, d: Draw?, m: FloatArray = identity) {
        if (d == null || d.verts == 0) return
        glUniformMatrix4fv(glGetUniformLocation(prog, "uModel"), 1, false, m, 0)
        glBindVertexArray(d.vao); glDrawArrays(GL_TRIANGLES, 0, d.verts)
    }

    private fun drawShadow() {
        glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo)
        glViewport(0, 0, shadowSize, shadowSize)
        glClear(GL_DEPTH_BUFFER_BIT)
        glDisable(GL_CULL_FACE)
        glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(1.5f, 3f)

        glUseProgram(sceneDepthProg)
        glUniformMatrix4fv(glGetUniformLocation(sceneDepthProg, "uLightViewProj"), 1, false, lightViewProj, 0)
        draw(sceneDepthProg, machine)
        for (i in level.pushers.indices) draw(sceneDepthProg, pusherDraws[i], pusherModel(i))
        glEnable(GL_CULL_FACE)
        glCullFace(GL_BACK)
        glUseProgram(coinDepthProg)
        glUniformMatrix4fv(glGetUniformLocation(coinDepthProg, "uLightViewProj"), 1, false, lightViewProj, 0)
        glUniform2f(glGetUniformLocation(coinDepthProg, "uChip"), level.chipRadiusScale, level.chipHeightScale)
        glBindVertexArray(shadowMesh.vao)
        if (coinCount > 0) glDrawArraysInstanced(GL_TRIANGLES, 0, shadowMesh.verts, coinCount)
        glUseProgram(itemDepthProg)
        glUniformMatrix4fv(glGetUniformLocation(itemDepthProg, "uLightViewProj"), 1, false, lightViewProj, 0)
        drawItems(itemDepthProg)
        glDisable(GL_POLYGON_OFFSET_FILL)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    /** Image de hasard 256 x 256 (une valeur par case, répétée) : les motifs du décor la lisent au lieu de recalculer. */
    private fun buildNoise() {
        val n = 256
        val rnd = java.util.Random(1234)
        val bb = java.nio.ByteBuffer.allocateDirect(n * n)
        repeat(n * n) { bb.put(rnd.nextInt(256).toByte()) }
        bb.position(0)
        val ids = IntArray(1)
        glGenTextures(1, ids, 0); noiseTex = ids[0]
        glBindTexture(GL_TEXTURE_2D, noiseTex)
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, n, n, 0, GL_RED, GL_UNSIGNED_BYTE, bb)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT)
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4)
    }

    /** Caméra, lumières (principale, ambiance, projecteurs), ombre et taille de l'image pour la vignette. */
    private fun lightUniforms(prog: Int) {
        fun loc(n: String) = glGetUniformLocation(prog, n)
        glUniformMatrix4fv(loc("uViewProj"), 1, false, camera.viewProj, 0)
        glUniformMatrix4fv(loc("uLightViewProj"), 1, false, lightViewProj, 0)
        glUniform3f(loc("uEye"), camera.eye[0], camera.eye[1], camera.eye[2])
        glUniform3f(loc("uLightDir"), lightDir[0], lightDir[1], lightDir[2])
        glUniform3fv(loc("uKeyCol"), 1, keyCol, 0)
        glUniform3fv(loc("uAmbTop"), 1, ambTop, 0)
        glUniform3fv(loc("uAmbBottom"), 1, ambBottom, 0)
        glUniform3fv(loc("uAccent"), 1, accent, 0)
        glUniform3fv(loc("uSpotPos"), 4, scenery.spotPos, 0)
        glUniform4fv(loc("uSpotDir"), 4, scenery.spotDir, 0)
        glUniform3fv(loc("uSpotCol"), 4, scenery.spotCol, 0)
        glUniform4fv(loc("uPool"), 1, scenery.pool, 0)
        glUniform2f(loc("uView"), width.toFloat(), height.toFloat())
        glUniform1i(loc("uShadowMap"), 0)
        glUniform1f(loc("uShadowTexel"), 1f / shadowSize)
        glUniform1i(loc("uNoise"), 2)
        glUniform1f(loc("uSpotOn"), 0f)
    }

    private fun drawScene() {
        glViewport(0, 0, width, height)
        glClearColor(.02f, .02f, .025f, 1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glActiveTexture(GL_TEXTURE2)
        glBindTexture(GL_TEXTURE_2D, noiseTex)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, shadowTex)

        // Opaques de l'avant vers le fond : pièces, objets, pousseurs, caisson, puis la salle (les pixels cachés
        // ne sont pas calculés).
        glUseProgram(coinProg)
        lightUniforms(coinProg)
        glUniform1f(glGetUniformLocation(coinProg, "uRadius"), level.coinRadius)
        glUniform2f(glGetUniformLocation(coinProg, "uChip"), level.chipRadiusScale, level.chipHeightScale)
        if (nearCount > 0) { glBindVertexArray(nearMesh.vao); glDrawArraysInstanced(GL_TRIANGLES, 0, nearMesh.verts, nearCount) }
        if (coinCount > nearCount) { glBindVertexArray(farMesh.vao); glDrawArraysInstanced(GL_TRIANGLES, 0, farMesh.verts, coinCount - nearCount) }

        glUseProgram(itemProg)
        lightUniforms(itemProg)
        drawItems(itemProg)

        glUseProgram(sceneProg)
        lightUniforms(sceneProg)
        glUniform1f(glGetUniformLocation(sceneProg, "uTime"), time)
        glUniform1f(glGetUniformLocation(sceneProg, "uAlpha"), 1f)
        glUniform3fv(glGetUniformLocation(sceneProg, "uArtCenter"), 1, scenery.artCenter, 0)
        glUniform1f(glGetUniformLocation(sceneProg, "uArtRadius"), scenery.artRadius)
        glUniform2fv(glGetUniformLocation(sceneProg, "uHands"), 1, hands, 0)
        for (i in level.pushers.indices) draw(sceneProg, pusherDraws[i], pusherModel(i))
        level.slot?.let { s ->
            val now = CpClock.now()
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, s.gateX(now), 0f, 0f)
            draw(sceneProg, if (now - gateHitAt < GATE_FLASH) gateHit else gate, model)
        }
        draw(sceneProg, machine)
        // Engrenages et salle : seuls à recevoir les projecteurs.
        glUniform1f(glGetUniformLocation(sceneProg, "uSpotOn"), 1f)
        scenery.gears.forEachIndexed { i, g -> draw(sceneProg, gearDraws[i], gearModel(g)) }
        draw(sceneProg, room)
        glUniform1f(glGetUniformLocation(sceneProg, "uSpotOn"), 0f)

        if (panelVao != 0) {
            glUseProgram(panelProg)
            glUniformMatrix4fv(glGetUniformLocation(panelProg, "uViewProj"), 1, false, camera.viewProj, 0)
            glUniform1i(glGetUniformLocation(panelProg, "uTex"), 1)
            glActiveTexture(GL_TEXTURE1)
            glBindTexture(GL_TEXTURE_2D, panelTex)
            glBindVertexArray(panelVao); glDrawArrays(GL_TRIANGLES, 0, 6)
            glActiveTexture(GL_TEXTURE0)
        }

        // Transparents et lumières, en dernier, sans écrire la profondeur.
        glDepthMask(false)
        glDisable(GL_CULL_FACE)
        glEnable(GL_BLEND)
        if (glass != null) {
            glUseProgram(sceneProg)
            glUniform1f(glGetUniformLocation(sceneProg, "uAlpha"), .14f)
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
            draw(sceneProg, glass)
        }
        glBlendFunc(GL_ONE, GL_ONE)
        if (beams != null) {
            glUseProgram(beamProg)
            glUniformMatrix4fv(glGetUniformLocation(beamProg, "uViewProj"), 1, false, camera.viewProj, 0)
            glUniform3f(glGetUniformLocation(beamProg, "uEye"), camera.eye[0], camera.eye[1], camera.eye[2])
            glUniform1f(glGetUniformLocation(beamProg, "uBeam"), .09f)
            draw(beamProg, beams)
        }
        if (scenery.lamps.count > 0) {
            glUseProgram(lampProg)
            val v = camera.view
            glUniformMatrix4fv(glGetUniformLocation(lampProg, "uViewProj"), 1, false, camera.viewProj, 0)
            glUniform3f(glGetUniformLocation(lampProg, "uEye"), camera.eye[0], camera.eye[1], camera.eye[2])
            glUniform3f(glGetUniformLocation(lampProg, "uCamRight"), v[0], v[4], v[8])
            glUniform3f(glGetUniformLocation(lampProg, "uCamUp"), v[1], v[5], v[9])
            glUniform1f(glGetUniformLocation(lampProg, "uTime"), time)
            glBindVertexArray(lampVao)
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, scenery.lamps.count)
        }
        glDisable(GL_BLEND)
        glEnable(GL_CULL_FACE)
        glDepthMask(true)
        glBindVertexArray(0)
    }

    private val itemCur = FloatArray(7)
    private val itemPrev = FloatArray(7)

    /** Gros objets de l'état affiché, un appel chacun (position et rotation en uniformes). */
    private fun drawItems(prog: Int) {
        val st = state
        val n = sim.itemCount.coerceIn(0, CoinPusherSim.MAX_ITEMS)
        if (n == 0) return
        val uPos = glGetUniformLocation(prog, "uPos"); val uRot = glGetUniformLocation(prog, "uRot")
        val o0 = sim.itemOffset
        val pv = sim.prevState
        val p0 = level.pushers.size * 4 + sim.coinCount * 7
        for (i in 0 until n) {
            val o = o0 + i * 8
            val kind = st.get(o + 7).toInt().coerceIn(0, CpItemKind.entries.size - 1)
            for (k in 0 until 7) { itemCur[k] = st.get(o + k); itemPrev[k] = pv.get(p0 + i * 7 + k) }
            val dx = itemCur[0] - itemPrev[0]; val dy = itemCur[1] - itemPrev[1]; val dz = itemCur[2] - itemPrev[2]
            if (blend < 1f && dx * dx + dy * dy + dz * dz <= TELEPORT2) {
                for (k in 0..2) itemCur[k] = itemPrev[k] + (itemCur[k] - itemPrev[k]) * blend
                blendQuat(itemCur, 3, itemPrev, 3, blend)
            }
            glUniform3f(uPos, itemCur[0], itemCur[1], itemCur[2])
            glUniform4f(uRot, itemCur[3], itemCur[4], itemCur[5], itemCur[6])
            glBindVertexArray(itemVao[kind]); glDrawArrays(GL_TRIANGLES, 0, itemVerts[kind])
        }
    }

    // ---------------- Outils ----------------

    private fun rgb(c: Int) = floatArrayOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)

    private fun floats(a: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(maxOf(4, a.size * 4)).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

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
        /** Au-delà de ce déplacement (au carré) en un pas, pas de glissement : la pièce a été replacée d'un coup. */
        private const val TELEPORT2 = 1f
    }
}
