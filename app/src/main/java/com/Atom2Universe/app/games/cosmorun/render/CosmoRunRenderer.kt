package com.Atom2Universe.app.games.cosmorun.render

import android.opengl.GLES20 as GL
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.Atom2Universe.app.games.cosmorun.CosmoRunGame
import com.Atom2Universe.app.games.cosmorun.CosmoRunGame.EntityType
import com.Atom2Universe.app.games.cosmorun.CosmoRunStage
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Le dessin en 3D : une caméra derrière le coureur, une piste qui plonge vers l'horizon (la courbure est
 * appliquée par la carte graphique), un ciel en dégradé et des couleurs franches. Le repère est celui du
 * jeu : x à droite, y en haut, z devant.
 */
internal class CosmoRunRenderer(private val stage: CosmoRunStage) : GLSurfaceView.Renderer {
    /** Les trois ambiances, qui se succèdent tous les 500 m. */
    private class Zone(val skyTop: Int, val horizon: Int, val ground: Int, val accent: Int, val planet: Int, val shade: Int)
    private val zones = arrayOf(
        Zone(0x2A8FF0, 0xFFDCEB, 0x3ED3C2, 0x7CF3FF, 0xFFA06B, 0x8F97DA),
        Zone(0xFF8748, 0xFFEDC2, 0xF7C47A, 0xFFE066, 0x9274FF, 0xB98CAC),
        Zone(0x4A3CCF, 0xFFBDEE, 0x8A6CE6, 0xFF8FE0, 0x5BE3C8, 0x8B7BDE))

    /** Les huit directions d'un rond (x, y), pour les particules. */
    private val ROUND = FloatArray(16) { i -> if (i and 1 == 0) cos(i / 2 * .7854f) else sin(i / 2 * .7854f) }

    @Volatile var suit = 0
    private var builtSuit = -1
    private val models = CosmoModels()
    private lateinit var scene: CosmoShader
    private lateinit var skyShader: CosmoShader
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val m = FloatArray(16 * 16)
    private var top = 0
    private var width = 1
    private var height = 1
    private var lastNanos = 0L
    private var dt = 0f
    private var camX = 0f
    private var camLift = 0f
    private var shopLift = 0f
    // Ce qui se dessine après le reste, en transparence : ombres puis halos (x, y, z, taille, profondeur ou couleur, opacité).
    private val shadows = FloatArray(6 * 128)
    private var shadowCount = 0
    private val glows = FloatArray(6 * 96)
    private var glowCount = 0
    private val bubbles = FloatArray(4 * 24)
    private var bubbleCount = 0
    private var skyTop = 0; private var horizon = 0; private var ground = 0; private var accent = 0
    private var planetTint = 0; private var shade = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val attributes = arrayOf("aPos", "aNormal", "aColor", "aAlpha")
        scene = CosmoShader(CosmoShader.SCENE_VERTEX, CosmoShader.SCENE_FRAGMENT, attributes)
        skyShader = CosmoShader(CosmoShader.SKY_VERTEX, CosmoShader.SKY_FRAGMENT, attributes)
        builtSuit = suit
        models.build(builtSuit)
        GL.glDisable(GL.GL_CULL_FACE)
        GL.glDepthFunc(GL.GL_LEQUAL)
        for (i in 0..3) GL.glEnableVertexAttribArray(i)
        lastNanos = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = max(1, w); height = max(1, h)
        GL.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1e9f).coerceIn(0f, .1f)
        lastNanos = now
        stage.step(dt)
        if (suit != builtSuit) { builtSuit = suit; models.buildSuit(builtSuit) }
        draw()
    }

    // ── Matrices ─────────────────────────────────────────────────────────────────────────────────

    private fun identity() { top = 0; Matrix.setIdentityM(m, 0) }
    private fun push() { System.arraycopy(m, top, m, top + 16, 16); top += 16 }
    private fun pop() { top -= 16 }
    private fun translate(x: Float, y: Float, z: Float) = Matrix.translateM(m, top, x, y, z)
    private fun scale(x: Float, y: Float, z: Float) = Matrix.scaleM(m, top, x, y, z)
    private fun rotX(deg: Float) { if (deg != 0f) Matrix.rotateM(m, top, deg, 1f, 0f, 0f) }
    private fun rotY(deg: Float) { if (deg != 0f) Matrix.rotateM(m, top, deg, 0f, 1f, 0f) }
    private fun rotZ(deg: Float) { if (deg != 0f) Matrix.rotateM(m, top, deg, 0f, 0f, 1f) }

    /** Dessine avec la matrice courante. [stretch] : étirement en z déjà appliqué (pour corriger les normales). */
    private fun draw(mesh: CosmoMesh, tint: Int = 0xFFFFFF, stretch: Float = 1f) {
        scene.matrix("uM", m, top)
        scene.color("uTint", tint)
        scene.set("uNS", 1f, 1f, 1f / (stretch * stretch))
        mesh.draw()
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        val r = ((a shr 16 and 255) + ((b shr 16 and 255) - (a shr 16 and 255)) * t).toInt()
        val g = ((a shr 8 and 255) + ((b shr 8 and 255) - (a shr 8 and 255)) * t).toInt()
        val bl = ((a and 255) + ((b and 255) - (a and 255)) * t).toInt()
        return (r shl 16) or (g shl 8) or bl
    }

    private fun hash(n: Int): Int {
        var h = n * 374761393 + 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0x7FFFFFFF
    }

    private fun shadow(x: Float, y: Float, z: Float, sx: Float, sz: Float, alpha: Float) {
        if (shadowCount >= shadows.size / 6) return
        val i = shadowCount++ * 6
        shadows[i] = x; shadows[i + 1] = y; shadows[i + 2] = z; shadows[i + 3] = sx; shadows[i + 4] = sz; shadows[i + 5] = alpha
    }

    private fun bubble(x: Float, y: Float, z: Float, size: Float) {
        if (bubbleCount >= bubbles.size / 4) return
        val i = bubbleCount++ * 4
        bubbles[i] = x; bubbles[i + 1] = y; bubbles[i + 2] = z; bubbles[i + 3] = size
    }

    private fun glow(x: Float, y: Float, z: Float, size: Float, color: Int, alpha: Float) {
        if (glowCount >= glows.size / 6) return
        val i = glowCount++ * 6
        glows[i] = x; glows[i + 1] = y; glows[i + 2] = z; glows[i + 3] = size; glows[i + 4] = Float.fromBits(color); glows[i + 5] = alpha
    }

    // ── Image ────────────────────────────────────────────────────────────────────────────────────

    private fun draw() {
        val game = stage.game
        val hangar = stage.hangar
        val clock = stage.clock
        val distance = if (hangar) 70f else game.distance
        shadowCount = 0; glowCount = 0; bubbleCount = 0

        // Ambiance : la zone courante, fondue vers la suivante sur ses derniers mètres.
        val zoneF = distance / CosmoRunGame.ZONE_LENGTH
        val zoneIndex = floor(zoneF).toInt()
        val blend = ((zoneF - zoneIndex - .86f) / .14f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        val a = zones[zoneIndex % zones.size]; val b = zones[(zoneIndex + 1) % zones.size]
        skyTop = mix(a.skyTop, b.skyTop, blend); horizon = mix(a.horizon, b.horizon, blend)
        ground = mix(a.ground, b.ground, blend); accent = mix(a.accent, b.accent, blend)
        planetTint = mix(a.planet, b.planet, blend); shade = mix(a.shade, b.shade, blend)

        // Caméra.
        val px = CosmoRunGame.laneX(game.laneF)
        val ex: Float; val ey: Float; val ez: Float; val tx: Float; val ty: Float; val tz: Float
        val aspect = width.toFloat() / height
        val tanV: Float
        if (hangar) {
            shopLift += ((if (stage.shop) 1f else 0f) - shopLift) * min(1f, dt * 6f)
            ex = sin(clock * .3f) * .9f; ey = 1.55f - .25f * shopLift; ez = -5.4f; tx = 0f; ty = 1.0f - .85f * shopLift; tz = 0f
            tanV = (.36f / aspect).coerceIn(.34f, .62f)
        } else {
            camX += (px * .74f - camX) * min(1f, dt * 9f)
            val lift = if (game.flying || game.landing) game.playerY * .82f
                else game.supportY * .62f + max(0f, game.playerY - game.supportY) * .3f
            camLift += (lift - camLift) * min(1f, dt * 5f)
            val quake = (stage.shake / .3f).coerceAtMost(1.4f) * .14f
            ex = camX + sin(clock * 91f) * quake; ey = 4.3f + camLift + cos(clock * 77f) * quake * .7f
            ez = -7.6f - stage.rush * .5f
            tx = camX * 1.12f; ty = 1.3f + camLift * .93f; tz = 10f
            tanV = ((.47f + stage.rush * .035f) / aspect).coerceIn(.5f, 1.02f)
        }
        Matrix.perspectiveM(proj, 0, Math.toDegrees(2.0 * atan(tanV.toDouble())).toFloat(), aspect, .3f, 1700f)
        // Le monde du jeu a z devant soi : on le retourne pour la convention d'OpenGL.
        Matrix.setLookAtM(view, 0, ex, ey, -ez, tx, ty, -tz, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        Matrix.scaleM(vp, 0, 1f, 1f, -1f)

        GL.glClearColor(0f, 0f, 0f, 1f)
        GL.glDepthMask(true)
        GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)

        // Ciel : un dégradé qui rejoint la couleur de la brume, et une lueur à l'horizon.
        GL.glDisable(GL.GL_DEPTH_TEST)
        GL.glDisable(GL.GL_BLEND)
        val line = tan(atan2(ey - ty, tz - ez)) / tanV
        skyShader.use()
        skyShader.color("uTop", skyTop); skyShader.color("uHorizon", horizon)
        skyShader.color("uSunColor", mix(0xFFFFFF, horizon, .4f))
        skyShader.set("uSunAt", -.34f, line + .06f, aspect)
        skyShader.set("uLine", line - .16f)
        models.sky.draw()

        scene.use()
        scene.matrix("uVP", vp)
        scene.set("uEye", ex, ey, ez)
        scene.set("uSun", -.38f, .78f, -.5f)
        scene.color("uShade", shade)
        scene.color("uRim", mix(0xFFFFFF, horizon, .5f))
        scene.color("uFogColor", horizon)
        scene.color("uFlash", stage.flashColor, (stage.flash * .55f).coerceAtMost(.3f))
        scene.set("uAlpha", 1f)
        GL.glEnable(GL.GL_DEPTH_TEST)

        drawSky(clock)
        // À partir d'ici, la piste se courbe et se fond dans la brume.
        scene.set("uCurve", if (hangar) 0f else sin(distance / 260f) * .00042f, .00042f)
        scene.set("uFog", 55f, 1f / 95f)

        identity(); translate(0f, 0f, -(distance % CosmoModels.GROUND_PERIOD)); draw(models.ground, ground)
        identity(); translate(0f, 0f, -(distance % CosmoModels.DECK_PERIOD)); draw(models.deck); draw(models.deckGlow, accent)
        drawScenery(distance, clock)
        if (!hangar) {
            if (game.bestDistance > 20f) {
                val z = game.bestDistance - distance
                if (z > -10f && z < 170f) { identity(); translate(0f, 0f, z); draw(models.arch, 0xFFD23F) }
            }
            drawEntities(game, clock)
        }
        val blink = !hangar && game.isRunning && game.invincibleTime > 0f && !game.landing && ((clock * 16f).toInt() and 1) == 0
        if (!blink) drawAstronaut(game, px, clock)
        if (!hangar && stage.wardenZ > -7f) drawWarden(px, clock)

        drawTransparent(game, px, clock)
    }

    private fun drawSky(clock: Float) {
        scene.set("uCurve", 0f, 0f)
        scene.set("uFog", 1e7f, 0f)
        identity(); push(); translate(210f, 250f, 900f); rotZ(-16f); rotX(12f)
        push(); scale(120f, 120f, 120f); draw(models.planet, planetTint); pop()
        GL.glEnable(GL.GL_BLEND); GL.glBlendFunc(GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA)
        push(); scale(120f, 120f, 120f); draw(models.planetRing, mix(0xFFFFFF, planetTint, .35f)); pop()
        GL.glDisable(GL.GL_BLEND)
        pop()
        identity(); translate(-250f, 330f, 1000f); scale(34f, 34f, 34f); draw(models.moon, mix(0xFFF6E0, horizon, .2f))
        val cloudTint = mix(0xFFFFFF, horizon, .3f)
        for (i in 0 until 9) {
            val h = hash(i + 40)
            val span = 900f
            val x = ((h % 900) + clock * (3f + h % 5)) % span - span / 2f
            identity(); translate(x, 70f + (h / 7 % 190), 520f + (h / 11 % 300))
            val s = 12f + h / 13 % 16
            scale(s, s, s); draw(models.cloud, cloudTint)
        }
    }

    private fun drawScenery(distance: Float, clock: Float) {
        // Lampadaires au bord de la piste, portails espacés, puis deux rangées de décor de chaque côté.
        var z = floor((distance - 14f) / 24f) * 24f
        while (z < distance + 165f) {
            for (side in intArrayOf(-1, 1)) {
                identity(); translate(side * 3.62f, .26f, z - distance); scale(side.toFloat(), 1f, 1f); draw(models.lamp)
            }
            z += 24f
        }
        z = floor((distance - 14f) / 144f) * 144f + 72f
        while (z < distance + 168f) {
            if (z - distance > -12f) { identity(); translate(0f, 0f, z - distance); draw(models.arch, mix(0xFFFFFF, accent, .45f)) }
            z += 144f
        }
        row(distance, 16f, 9.5f, 15f, .8f, .7f, 0)
        row(distance, 44f, 34f, 46f, 2.4f, 2.2f, 7000)
        // Dirigeables : de temps en temps, haut dans le ciel, sur le côté.
        var slot = floor((distance - 30f) / 210f).toInt()
        while (slot * 210f < distance + 170f) {
            val h = hash(slot + 9000)
            val side = if (h and 1 == 0) -1f else 1f
            identity(); translate(side * (16f + h % 14), 11f + h / 5 % 8 + sin(clock * .7f + slot) * .6f, slot * 210f + 105f - distance)
            rotY(side * 12f); scale(1.5f, 1.5f, 1.5f); draw(models.blimp)
            slot++
        }
    }

    private fun row(distance: Float, step: Float, near: Float, spread: Float, baseScale: Float, scaleSpread: Float, salt: Int) {
        var slot = floor((distance - 24f) / step).toInt()
        while (slot * step < distance + 172f) {
            for (side in 0..1) {
                val h = hash(slot * 2 + side + salt)
                if (h % 6 == 0) continue
                val wz = slot * step + (h % 1000) / 1000f * step * .6f
                val zone = (max(0f, wz) / CosmoRunGame.ZONE_LENGTH).toInt() % 3
                val set = models.scenery[zone]
                identity()
                translate((if (side == 0) -1f else 1f) * (near + (h / 13 % 100) / 100f * spread), CosmoModels.GROUND_Y, wz - distance)
                rotY((h / 3 % 360).toFloat())
                val s = baseScale + (h / 101 % 100) / 100f * scaleSpread
                scale(s, s, s)
                draw(set[h / 7 % set.size])
            }
            slot++
        }
    }

    private fun drawEntities(game: CosmoRunGame, clock: Float) {
        val entities = game.entities
        for (index in entities.indices) {
            val e = entities[index]
            if (e.dead || e.z > 270f) continue
            when (e.type) {
                EntityType.WAGON, EntityType.EXPRESS -> {
                    // Une chenille : la tête devant, puis des segments. Celle qui rampe ondule, celle qui dort respire.
                    val express = e.type == EntityType.EXPRESS
                    val count = max(2, (e.length / CosmoModels.SEG).roundToInt())
                    val spacing = e.length / count
                    val stretch = spacing / CosmoModels.SEG
                    val tint = if (express) CosmoModels.EXPRESS_TINT else CosmoModels.WAGON_TINTS[e.variant % CosmoModels.WAGON_TINTS.size]
                    for (i in 0 until count) {
                        val wave = if (express) sin(clock * 9f - i * 1.2f) * .07f else 0f
                        val breath = if (express) 1f else 1f + sin(clock * 1.6f + i * .7f) * .014f
                        identity(); translate(e.x, e.baseY + wave, e.z + (i + .5f) * spacing); scale(1f, breath, stretch)
                        if (i == 0) {
                            draw(models.headPaint, tint, stretch)
                            draw(if (express) models.headAwake else models.headSleep, 0xFFFFFF, stretch)
                        } else {
                            draw(models.segPaint, if (i and 1 == 0) tint else mix(tint, 0xFFFFFF, .16f), stretch)
                            draw(models.segTrim, 0xFFFFFF, stretch)
                        }
                    }
                    shadow(e.x, e.baseY + .045f, e.zCenter, 1.3f, e.length / 2f + .4f, .5f)
                    if (express && e.z > 0f) glow(e.x, 1.5f, e.z - .2f, 2.6f, 0xFF4366, .3f + .2f * sin(clock * 12f))
                    else if (!express && e.z > -2f && e.z < 90f) {
                        // Bulle de sommeil au bout du nez.
                        val size = .2f + .16f * (sin(clock * 1.6f + e.variant) * .5f + .5f)
                        bubble(e.x + .08f, 1.42f + size * .5f, e.z - .16f - size, size)
                    }
                }
                EntityType.RAMP -> {
                    identity(); translate(e.x, e.baseY, e.z); scale(1f, 1f, e.length); draw(models.ramp, 0xFFFFFF, e.length)
                    shadow(e.x, e.baseY + .045f, e.zCenter, 1.2f, e.length / 2f + .2f, .4f)
                }
                EntityType.LOW -> {
                    identity(); translate(e.x, e.baseY, e.zCenter); draw(models.low)
                    shadow(e.x, e.baseY + .045f, e.zCenter, 1.15f, .6f, .45f)
                }
                EntityType.HIGH -> {
                    identity(); translate(e.x, e.baseY, e.zCenter); draw(models.high)
                    shadow(e.x, e.baseY + .045f, e.zCenter, 1.25f, .6f, .4f)
                }
                EntityType.ATOM -> {
                    if (e.z > 150f) continue
                    identity(); translate(e.x, e.y + if (e.attracting) 0f else sin(clock * 3f + e.z * .25f) * .08f, e.zCenter)
                    rotY(clock * 150f + index * 40f); draw(models.atom)
                }
                EntityType.POWER -> {
                    val kind = e.power.ordinal
                    val y = e.y + sin(clock * 2.6f) * .12f
                    identity(); translate(e.x, y, e.zCenter)
                    push(); rotY(clock * 110f); scale(1.25f, 1.25f, 1.25f); draw(models.powers[kind]); pop()
                    push(); rotY(clock * -60f); draw(models.powerRing, CosmoModels.POWER_COLORS[kind]); pop()
                    glow(e.x, y, e.zCenter, 1.7f, CosmoModels.POWER_COLORS[kind], .5f)
                    shadow(e.x, e.baseY + .045f, e.zCenter, .5f, .5f, .35f)
                }
            }
        }
    }

    private fun drawAstronaut(game: CosmoRunGame, px: Float, clock: Float) {
        var x = px; var y = game.playerY; var z = 0f
        var yaw = 0f; var roll = (game.laneTarget - game.laneF) * -16f; var pitch = 10f; var hip = .70f
        var thighL = 0f; var thighR = 0f; var kneeL = 8f; var kneeR = 8f
        var armL = 0f; var armR = 0f; var elbowL = 78f; var elbowR = 78f; var armOut = 6f; var headPitch = 0f
        val s = stage.stride
        when {
            stage.hangar -> {
                // Au repos, face à la caméra ; un petit salut de temps en temps.
                x = 0f; y = 0f; yaw = 180f + sin(clock * .6f) * 10f; pitch = 0f; roll = sin(clock * 1.1f) * 1.5f
                hip = .70f + sin(clock * 2f) * .012f; kneeL = 4f; kneeR = 4f; armOut = 10f
                armL = 6f + sin(clock * 2f) * 3f; elbowL = 14f
                val w = clock % 7f
                val k = if (w < 1.8f) (min(w, 1.8f - w) * 4f).coerceIn(0f, 1f) else 0f
                armR = 6f + 144f * k; elbowR = 14f + k * (21f + sin(clock * 11f) * 28f)
                headPitch = sin(clock * .8f) * 4f
            }
            game.isGameOver && game.caught -> {
                pitch = 0f; armL = 165f; armR = 165f; elbowL = 15f; elbowR = 15f; armOut = 24f
                kneeL = 12f; kneeR = 12f; roll = sin(clock * 22f) * 2f
            }
            game.isGameOver -> {
                // Renversé en arrière par le choc.
                val k = min(1f, stage.deathTime / .4f); val ease = k * (2f - k)
                pitch = 10f - 100f * ease; hip = .70f - .44f * ease; z = -1.7f * ease
                y += sin(min(1f, stage.deathTime / .55f) * Math.PI.toFloat()) * .55f
                thighL = 35f; thighR = 12f; kneeL = 25f; kneeR = 45f
                armL = 150f; armR = 125f; elbowL = 20f; elbowR = 30f; armOut = 20f; roll = 6f * ease
            }
            game.flying || game.landing -> {
                pitch = if (game.flying) 55f else 25f; y += sin(clock * 5f) * .08f
                thighL = -25f; thighR = -8f; kneeL = 20f; kneeR = 38f
                armL = 165f; armR = 18f; elbowL = 8f; elbowR = 25f
            }
            game.isSliding -> {
                pitch = -72f; hip = .31f; thighL = 12f; thighR = 0f; kneeL = 30f; kneeR = 6f
                armL = -30f; armR = 22f; elbowL = 30f; elbowR = 40f; armOut = 14f
            }
            !game.grounded -> {
                // Jambes repliées à la montée, qui se déplient pour retomber.
                val rise = (game.vy / 9f).coerceIn(-1f, 1f) * .5f + .5f
                pitch = 6f - rise * 6f
                thighL = 20f + 38f * rise; thighR = -5f + 22f * rise; kneeL = 30f + 58f * rise; kneeR = 20f + 40f * rise
                armL = 60f + 85f * rise; armR = -35f; elbowL = 25f; elbowR = 30f; armOut = 12f
            }
            else -> {
                thighL = sin(s) * 46f; thighR = -thighL
                kneeL = 14f + 62f * max(0f, cos(s)); kneeR = 14f + 62f * max(0f, -cos(s))
                armL = -sin(s) * 40f; armR = -armL
                hip = .67f + abs(sin(s)) * .05f
            }
        }
        if (!stage.hangar && game.isRunning && game.sinceStumble < .55f) {
            val k = 1f - game.sinceStumble / .55f
            roll += sin(game.sinceStumble * 26f) * 16f * k; armL += 90f * k; armR -= 60f * k; pitch += 14f * k
        }
        val support = if (stage.hangar) 0f else game.supportY
        val height = (y - support).coerceAtLeast(0f)
        if (!(game.flying || game.landing) || height < 3f)
            shadow(x, support + .05f, z + .05f, (.62f - height * .08f).coerceAtLeast(.3f), (.5f - height * .06f).coerceAtLeast(.25f), .55f)

        identity(); translate(x, y, z); rotY(yaw); scale(.92f, .92f, .92f); rotZ(roll)
        translate(0f, hip, 0f); rotX(pitch)
        for (side in intArrayOf(-1, 1)) {
            push(); translate(side * .15f, 0f, 0f); rotX(-(if (side < 0) thighL else thighR)); draw(models.thigh)
            translate(0f, -.32f, 0f); rotX(if (side < 0) kneeL else kneeR); draw(models.shin); pop()
        }
        translate(0f, .02f, 0f); draw(models.torso)
        push(); translate(0f, .5f, 0f); rotX(headPitch); draw(models.head); pop()
        for (side in intArrayOf(-1, 1)) {
            push(); translate(side * .37f, .44f, 0f); rotZ(side * armOut); rotX(-(if (side < 0) armL else armR)); draw(models.upperArm)
            translate(0f, -.27f, 0f); rotX(-(if (side < 0) elbowL else elbowR)); draw(models.foreArm); pop()
        }
        if (!stage.hangar && (game.flying || game.landing)) for (side in intArrayOf(-1, 1)) {
            push(); translate(side * .12f, -.03f, -.3f); scale(1.3f, 1.1f + sin(clock * 47f + side) * .3f, 1.3f); draw(models.flame); pop()
        }
        if (!stage.hangar && game.magnetTime > 0f) {
            identity(); translate(x, y + .9f, z); rotY(clock * 240f); rotX(18f); scale(1.25f, 1.25f, 1.25f)
            rotX(90f); draw(models.powerRing, CosmoModels.POWER_COLORS[0])
        }
        if (!stage.hangar && game.bootsTime > 0f) glow(x, y + .12f, z - .1f, .7f, CosmoModels.POWER_COLORS[2], .7f)
        if (!stage.hangar && game.doubleTime > 0f) glow(x, y + 2.25f, z, .45f + sin(clock * 9f) * .08f, CosmoModels.POWER_COLORS[3], .8f)
    }

    private fun drawWarden(px: Float, clock: Float) {
        val x = px + stage.wardenX; val y = 1.55f + sin(clock * 4f) * .1f; val z = stage.wardenZ
        identity(); translate(x, y, z); rotX(8f); rotZ(sin(clock * 3f) * 4f)
        draw(models.robot)
        val red = ((clock * 6f).toInt() and 1) == 0
        push(); translate(0f, .72f, 0f); draw(models.siren, if (red) 0xFF2A4F else 0x4FC3FF); pop()
        for (side in intArrayOf(-1, 1)) {
            push(); translate(side * .6f, 0f, .1f); rotX(-(22f + sin(clock * 8f + side) * 18f)); rotY(side * -14f); draw(models.robotArm); pop()
        }
        push(); translate(0f, -.7f, 0f); scale(2.4f, 1f + sin(clock * 41f) * .2f, 2.4f); draw(models.flame); pop()
        glow(x, y + .72f, z, 1.1f, if (red) 0xFF2A4F else 0x4FC3FF, .6f)
        shadow(x, .05f, z, .6f, .6f, .35f)
    }

    private fun drawTransparent(game: CosmoRunGame, px: Float, clock: Float) {
        GL.glEnable(GL.GL_BLEND)
        GL.glBlendFunc(GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA)
        GL.glDepthMask(false)
        for (i in 0 until shadowCount) {
            val k = i * 6
            identity(); translate(shadows[k], shadows[k + 1], shadows[k + 2]); scale(shadows[k + 3], 1f, shadows[k + 4])
            scene.set("uAlpha", shadows[k + 5]); draw(models.shadow)
        }
        scene.set("uAlpha", 1f)
        if (!stage.hangar && game.shield && !game.isGameOver) {
            identity(); translate(px, game.playerY + .85f, 0f); scale(1.25f, 1.3f, 1.25f); rotY(clock * 40f)
            draw(models.bubble, 0xFFFFFF)
        }
        for (i in 0 until bubbleCount) {
            val k = i * 4
            identity(); translate(bubbles[k], bubbles[k + 1], bubbles[k + 2]); scale(bubbles[k + 3], bubbles[k + 3], bubbles[k + 3])
            draw(models.bubble, 0xFFFFFF)
        }
        // Halos et particules : en lumière ajoutée, sans brume (elle les blanchirait).
        GL.glBlendFunc(GL.GL_SRC_ALPHA, GL.GL_ONE)
        scene.color("uFogColor", 0x000000)
        scene.color("uFlash", 0x000000)
        for (i in 0 until glowCount) {
            val k = i * 6
            identity(); translate(glows[k], glows[k + 1], glows[k + 2]); scale(glows[k + 3], glows[k + 3], glows[k + 3])
            scene.set("uAlpha", glows[k + 5]); draw(models.glow, glows[k + 4].toRawBits())
        }
        scene.set("uAlpha", 1f)
        val builder = models.particles
        builder.clear()
        for (p in stage.particles) {
            if (p.life <= 0f) continue
            val alpha = (p.life / p.span).coerceIn(0f, 1f)
            if (p.streak) {
                val w = .035f
                builder.raw(p.x - w, p.y, p.z, p.color, 0f); builder.raw(p.x + w, p.y, p.z, p.color, 0f)
                builder.raw(p.x + w, p.y, p.z + p.size, p.color, alpha * .5f)
                builder.raw(p.x - w, p.y, p.z, p.color, 0f); builder.raw(p.x + w, p.y, p.z + p.size, p.color, alpha * .5f)
                builder.raw(p.x - w, p.y, p.z + p.size, p.color, alpha * .5f)
            } else {
                // Un petit rond au bord fondu (huit quartiers), pas un carré.
                val h = p.size * (.6f + alpha * .6f)
                for (i in 0 until 8) {
                    builder.raw(p.x, p.y, p.z, p.color, alpha)
                    builder.raw(p.x + ROUND[i * 2] * h, p.y + ROUND[i * 2 + 1] * h, p.z, p.color, 0f)
                    builder.raw(p.x + ROUND[(i * 2 + 2) % 16] * h, p.y + ROUND[(i * 2 + 3) % 16] * h, p.z, p.color, 0f)
                }
            }
        }
        if (builder.size > 0) {
            models.particleMesh.update(builder.data, builder.size)
            identity(); draw(models.particleMesh)
        }
        GL.glDepthMask(true)
        GL.glDisable(GL.GL_BLEND)
    }
}
