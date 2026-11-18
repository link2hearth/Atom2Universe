package com.Atom2Universe.app.games.cosmorun.render

import com.Atom2Universe.app.games.cosmorun.CosmoRunGame
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Combinaison : couleur du tissu, couleur d'accent. */
class CosmoSuit(val body: Int, val accent: Int)

/**
 * Tous les modèles du jeu, fabriqués en code à partir de formes arrondies. À construire sur le fil du
 * dessin (ce sont des tampons de la carte graphique) ; rien n'est gardé en mémoire côté processeur.
 */
internal class CosmoModels {
    companion object {
        val SUITS = arrayOf(
            CosmoSuit(0xF4F7FF, 0x1FC4D6), CosmoSuit(0xFFF3D6, 0xFF8A2A), CosmoSuit(0xEDE4FF, 0x9B5CFF),
            CosmoSuit(0xE6FFF4, 0x1FC97A), CosmoSuit(0xFFE9F0, 0xFF3F7F), CosmoSuit(0x2F3757, 0xFFD23F))
        /** Longueur de référence d'un segment de chenille ; il est étiré à la longueur voulue. */
        const val SEG = 2.3f
        /** Le sol alentour, juste sous le chemin. */
        const val GROUND_Y = -.12f
        const val DECK_PERIOD = 12f
        const val GROUND_PERIOD = 48f
        /** Demi-largeur du chemin, et largeur de la voie qu'un raccourci lui ajoute sur un côté. */
        const val HALF_PATH = 3.5f
        const val SIDE_WIDTH = 2f
        /** Longueur d'un tronçon de haie (étiré à l'affichage). */
        const val HEDGE = 4f
        val WAGON_TINTS = intArrayOf(0x2EC4D6, 0x7BD65A, 0xB58CFF, 0xFF9A5C)
        const val EXPRESS_TINT = 0xFF4366
        val POWER_COLORS = intArrayOf(0xFF4D5E, 0xFF9A2E, 0x5BE37D, 0xFFD23F, 0x4FC3FF)
    }

    private val b = CosmoMeshBuilder()
    private inline fun mesh(block: CosmoMeshBuilder.() -> Unit): CosmoMesh { b.clear(); b.block(); return b.build() }

    lateinit var sky: CosmoMesh
    // Les modèles « à palette » (chemin, bordures, haie, plantes) reçoivent leurs trois couleurs au dessin.
    lateinit var path: CosmoMesh
    lateinit var pathSide: CosmoMesh
    lateinit var edge: CosmoMesh
    lateinit var edgeLong: CosmoMesh
    lateinit var hedge: CosmoMesh
    lateinit var chevron: CosmoMesh
    lateinit var chomper: CosmoMesh
    lateinit var chomperJaw: CosmoMesh
    lateinit var undergrowth: Array<CosmoMesh>
    lateinit var floater: CosmoMesh
    lateinit var ground: CosmoMesh
    lateinit var segPaint: CosmoMesh
    lateinit var segTrim: CosmoMesh
    lateinit var headPaint: CosmoMesh
    lateinit var headSleep: CosmoMesh
    lateinit var headAwake: CosmoMesh
    lateinit var ramp: CosmoMesh
    lateinit var low: CosmoMesh
    lateinit var high: CosmoMesh
    lateinit var atom: CosmoMesh
    lateinit var powers: Array<CosmoMesh>
    lateinit var powerRing: CosmoMesh
    lateinit var shadow: CosmoMesh
    lateinit var glow: CosmoMesh
    lateinit var bubble: CosmoMesh
    lateinit var flame: CosmoMesh
    lateinit var torso: CosmoMesh
    lateinit var head: CosmoMesh
    lateinit var upperArm: CosmoMesh
    lateinit var foreArm: CosmoMesh
    lateinit var thigh: CosmoMesh
    lateinit var shin: CosmoMesh
    lateinit var robot: CosmoMesh
    lateinit var robotArm: CosmoMesh
    lateinit var siren: CosmoMesh
    lateinit var scenery: Array<Array<CosmoMesh>>
    lateinit var lamp: CosmoMesh
    lateinit var arch: CosmoMesh
    lateinit var planet: CosmoMesh
    lateinit var planetRing: CosmoMesh
    lateinit var moon: CosmoMesh
    lateinit var cloud: CosmoMesh
    val particles = CosmoMeshBuilder()
    lateinit var particleMesh: CosmoMesh

    fun build(suit: Int) {
        sky = mesh { quad(-1f, -1f, 0f, 1f, -1f, 0f, 1f, 1f, 0f, -1f, 1f, 0f, 0f, 0f, -1f) }
        buildTrack()
        buildCaterpillar()
        buildObstacles()
        buildPickups()
        buildEffects()
        buildSuit(suit)
        buildRobot()
        buildScenery()
        buildSky()
        particleMesh = CosmoMesh(FloatArray(STRIDE * 6 * 64), dynamic = true)
    }

    // ── Piste ────────────────────────────────────────────────────────────────────────────────────

    private fun buildTrack() {
        // Le chemin : de la terre battue, une trace plus claire et des pierres plates au milieu de chaque
        // voie, de la mousse entre les voies et sur les bords. Palette : terre, pierre, mousse.
        // Le même semis à chaque période, pour que le défilement raccorde.
        path = mesh {
            for (k in -2 until 17) {
                val z0 = k * DECK_PERIOD; val z1 = z0 + DECK_PERIOD
                val random = Random(3)
                weights(if (k and 1 == 0) 1f else .95f, 0f, 0f); slab(-HALF_PATH, HALF_PATH, 0f, z0, z1)
                weights(.3f, 0f, .62f)
                slab(-HALF_PATH, -HALF_PATH + .3f, .012f, z0, z1); slab(HALF_PATH - .3f, HALF_PATH, .012f, z0, z1)
                for (lane in 0 until CosmoRunGame.NUM_LANES) {
                    val x = CosmoRunGame.laneX(lane.toFloat())
                    weights(.7f, .32f, 0f); slab(x - .78f, x + .78f, .012f, z0, z1)
                    pavers(x, z0, random)
                }
                for (x in floatArrayOf(-1.1f, 1.1f)) for (i in 0 until 5) {
                    val z = z0 + 1.2f + i * 2.4f + (random.nextFloat() - .5f)
                    weights(0f, 0f, .8f + random.nextFloat() * .2f)
                    disc(x + (random.nextFloat() - .5f) * .16f, .024f, z, .1f + random.nextFloat() * .07f, .45f + random.nextFloat() * .4f, 8)
                }
            }
        }
        // La voie de côté d'un raccourci, par tronçons d'une période, à droite (retournée pour la gauche).
        pathSide = mesh {
            val x0 = HALF_PATH; val x1 = HALF_PATH + SIDE_WIDTH
            val x = CosmoRunGame.laneX(CosmoRunGame.NUM_LANES.toFloat())
            weights(.92f, .06f, 0f); slab(x0, x1, 0f, 0f, DECK_PERIOD)
            weights(.3f, 0f, .62f); slab(x1 - .3f, x1, .012f, 0f, DECK_PERIOD)
            weights(.7f, .32f, 0f); slab(x - .7f, x + .7f, .012f, 0f, DECK_PERIOD)
            pavers(x, 0f, Random(8))
        }
        // La bordure : un rang de pierres rondes, de la mousse, une petite fleur qui luit.
        // Palette : pierre, lueur, mousse.
        edge = mesh { edgeStones(0f) }
        edgeLong = mesh { for (k in -2 until 17) edgeStones(k * DECK_PERIOD) }
        ground = mesh {
            val periods = 6
            for (p in -1 until periods) {
                val base = p * GROUND_PERIOD
                for (k in 0 until 4) {
                    val z0 = base + k * 12f
                    color(if (k and 1 == 0) 0xFFFFFF else 0xF1F1F1)
                    slab(HALF_PATH - .1f, 150f, GROUND_Y, z0, z0 + 12f); slab(-150f, -HALF_PATH + .1f, GROUND_Y, z0, z0 + 12f)
                }
                // Taches, touffes d'herbe et petites lueurs.
                val random = Random(11)
                repeat(26) {
                    val side = if (random.nextBoolean()) 1f else -1f
                    val x = side * (5.5f + random.nextFloat() * 60f)
                    val z = base + 3f + random.nextFloat() * (GROUND_PERIOD - 6f)
                    val radius = 1.2f + random.nextFloat() * 3.4f
                    color(if (random.nextBoolean()) 0xDADADA else 0xFFFFFF, glow = if (random.nextInt(4) == 0) .25f else 0f)
                    disc(x, GROUND_Y + .02f, z, radius, radius * (.5f + random.nextFloat() * .4f), 14)
                }
                repeat(54) {
                    val side = if (random.nextBoolean()) 1f else -1f
                    val x = side * (6.2f + random.nextFloat() * random.nextFloat() * 30f)
                    val z = base + random.nextFloat() * GROUND_PERIOD
                    color(if (random.nextBoolean()) 0xBDBDBD else 0xD2D2D2)
                    for (blade in 0 until 3) {
                        val a = blade * 2.1f + random.nextFloat()
                        val lean = .1f + random.nextFloat() * .16f; val h = .32f + random.nextFloat() * .4f
                        tube(x, GROUND_Y, z, x + kotlin.math.cos(a) * lean, GROUND_Y + h, z + kotlin.math.sin(a) * lean, .07f, 0f, 4, false)
                    }
                }
                repeat(12) {
                    val side = if (random.nextBoolean()) 1f else -1f
                    val x = side * (6.2f + random.nextFloat() * 16f)
                    color(0xFFFFFF, glow = .7f)
                    ball(x, GROUND_Y + .16f, base + random.nextFloat() * GROUND_PERIOD, .08f, .08f, .08f, 5, 3)
                }
            }
        }
        hedge = mesh {
            // Palette des plantes : feuillage, second ton, fleurs.
            ink(0); ball(0f, .6f, .7f, .4f, .78f, .82f, 9, 6)
            ink(0, .86f); ball(.03f, .68f, 2.05f, .44f, .9f, .8f, 9, 6)
            ink(1); ball(-.03f, .55f, 3.35f, .38f, .72f, .78f, 9, 6)
            ink(2, 1f, .6f)
            for (side in intArrayOf(-1, 1)) {
                ball(side * .36f, .92f, .5f, .1f, .1f, .1f, 5, 3); ball(side * .4f, 1.1f, 2.2f, .11f, .11f, .11f, 5, 3)
                ball(side * .34f, .7f, 3.2f, .1f, .1f, .1f, 5, 3); ball(side * .3f, .5f, 1.4f, .09f, .09f, .09f, 5, 3)
            }
            ball(0f, 1.56f, 2.05f, .12f, .12f, .12f, 5, 3)
        }
        chevron = mesh {
            // Une flèche couchée sur le sol, pointe vers +x.
            color(0xFFFFFF, glow = 1f)
            for (s in intArrayOf(-1, 1))
                quad(-.35f, .035f, s * .5f, -.08f, .035f, s * .5f, .42f, .035f, 0f, .15f, .035f, 0f, 0f, 1f, 0f)
        }
        chomper = mesh { chomperBase() }
        chomperJaw = mesh { chomperJaw() }
    }

    // ── Chenilles et feuilles ───────────────────────────────────────────────────────────────────────

    private fun buildCaterpillar() {
        val top = CosmoRunGame.WAGON_HEIGHT
        // Une chenille géante : une tête et des segments dodus, répétés sur la longueur voulue. Chaque pièce
        // est centrée sur son milieu ; la peau se teinte, le reste (ventre, pattes, visage) garde ses couleurs.
        val depth = SEG * 1.14f
        segPaint = mesh { color(0xFFFFFF); rbox(0f, .24f + (top - .24f) / 2f, 0f, 1.94f, top - .24f, depth, .86f, 5) }
        segTrim = mesh {
            color(0xFFF1C2); rbox(0f, .74f, 0f, 1.99f, 1.04f, SEG * 1.02f, .5f, 4)
            color(0xFFC83D)
            for (side in intArrayOf(-1, 1)) for (end in intArrayOf(-1, 1)) ball(side * .62f, .17f, end * .52f, .27f, .19f, .33f, 10, 6)
            // Taches du dos et des flancs.
            color(0xFFE27A); ball(0f, top - .09f, 0f, .52f, .15f, .62f, 12, 6)
            for (side in intArrayOf(-1, 1)) ball(side * .86f, 1.78f, 0f, .12f, .2f, .22f, 8, 5)
        }
        headPaint = mesh { color(0xFFFFFF); rbox(0f, .2f + (top + .06f - .2f) / 2f, 0f, 2.06f, top + .06f - .2f, depth, 1.0f, 6) }
        // Le visage est sur la face avant (vers le joueur, z negatif).
        fun CosmoMeshBuilder.face() {
            color(0xFFF1C2); rbox(0f, .7f, .1f, 2.02f, .96f, SEG * .9f, .48f, 4)
            color(0xFFC83D)
            for (side in intArrayOf(-1, 1)) ball(side * .62f, .17f, -.3f, .27f, .19f, .33f, 10, 6)
            color(0xFF9DB5); for (side in intArrayOf(-1, 1)) ball(side * .72f, 1.3f, -1.0f, .2f, .15f, .08f, 10, 6)
            for (side in intArrayOf(-1, 1)) {
                color(0x3A4468); tube(side * .42f, 2.45f, -.45f, side * .66f, 3.15f, -.8f, .07f, .055f, 8)
                color(0xFFC83D); ball(side * .68f, 3.22f, -.82f, .17f, segments = 10, rings = 6)
            }
        }
        headSleep = mesh {
            face()
            // Yeux fermes et petit sourire : des arcs.
            color(0x2A3050)
            for (side in intArrayOf(-1, 1)) group { translate(side * .44f, 1.68f, -1.2f); rotateX(90f); torus(0f, 0f, 0f, .2f, .045f, 10, 5, 0f, 180f) }
            group { translate(0f, 1.3f, -1.27f); rotateX(90f); torus(0f, 0f, 0f, .12f, .04f, 8, 5, 0f, 180f) }
        }
        headAwake = mesh {
            face()
            // Grands yeux, sourcils fronces, bouche ouverte : celle-ci ne dort pas.
            for (side in intArrayOf(-1, 1)) {
                color(0xFFFFFF); ball(side * .43f, 1.72f, -1.1f, .27f, .31f, .16f, 12, 8)
                color(0x1B2040); ball(side * .4f, 1.66f, -1.24f, .13f, .15f, .06f, 10, 6)
                color(0xFFFFFF, glow = .8f); ball(side * .4f + .05f, 1.72f, -1.29f, .04f, .04f, .02f, 6, 4)
                color(0x2A3050); group { translate(side * .43f, 2.1f, -1.2f); rotateZ(side * 22f); rbox(0f, 0f, 0f, .44f, .1f, .1f, .04f, 2) }
            }
            color(0x3A1830); ball(0f, 1.2f, -1.25f, .17f, .13f, .06f, 10, 6)
        }
        ramp = mesh {
            // Une grande feuille posée contre la chenille. Longueur 1 (étirée à l'affichage).
            val w = .93f
            color(0x58C85A)
            quad(-w, 0f, 0f, w, 0f, 0f, w, top, 1f, -w, top, 1f, 0f, 1f, -top)
            color(0x3E9E46)
            for (side in intArrayOf(-1, 1))
                tri(side * w, 0f, 0f, side * w, top, 1f, side * w, 0f, 1f, side.toFloat(), 0f, 0f)
            color(0xC8F5A0, glow = .35f)
            for (i in 0 until 4) {
                val u = .12f + i * .22f
                val y0 = top * u + .02f; val y1 = top * (u + .09f) + .02f; val y2 = top * (u + .05f) + .02f
                quad(-.62f, y0, u, 0f, y1, u + .09f, 0f, y1 + .001f + top * .05f, u + .14f, -.62f, y2, u + .05f, 0f, 1f, -top)
                quad(.62f, y0, u, 0f, y1, u + .09f, 0f, y1 + .001f + top * .05f, u + .14f, .62f, y2, u + .05f, 0f, 1f, -top)
            }
            color(0x8FE08A); for (side in intArrayOf(-1, 1))
                quad(side * w, .0f, 0f, side * (w - .1f), 0f, 0f, side * (w - .1f), top + .01f, 1f, side * w, top + .01f, 1f, 0f, 1f, -top)
        }
    }

    private fun buildObstacles() {
        low = mesh {
            // Barrière à sauter : planche rayée entre deux plots lumineux.
            for (side in intArrayOf(-1, 1)) {
                color(0x3A4468); tube(side * .86f, 0f, 0f, side * .86f, .9f, 0f, .09f, .075f)
                color(0x3A4468); rbox(side * .86f, .05f, 0f, .34f, .1f, .5f, .04f, 2)
                color(0xFFD23F, glow = .85f); ball(side * .86f, .96f, 0f, .12f)
            }
            color(0xFF8A2A); rbox(0f, .58f, 0f, 1.74f, .52f, .16f, .07f)
            color(0xFFF7E8)
            for (face in intArrayOf(-1, 1)) for (i in -2..2) group {
                translate(i * .36f, .58f, face * .085f); rotateZ(28f)
                box(0f, 0f, 0f, .13f, .5f, .02f)
            }
        }
        high = mesh {
            // Portique : un large panneau en hauteur, on glisse dessous.
            for (side in intArrayOf(-1, 1)) {
                color(0x3A4468); tube(side * .98f, 0f, 0f, side * .98f, 2.62f, 0f, .09f, .08f)
                color(0x3A4468); rbox(side * .98f, .05f, 0f, .34f, .1f, .5f, .04f, 2)
                color(0xFF4F9A, glow = .85f); ball(side * .98f, 2.7f, 0f, .12f)
            }
            color(0xFF4F8B); rbox(0f, 1.84f, 0f, 2.0f, 1.3f, .2f, .12f)
            color(0xFFFFFF, glow = .6f)
            for (face in intArrayOf(-1, 1)) for (i in 0..1) {
                val y = 2.1f - i * .42f; val z = face * .105f
                quad(-.5f, y, z, 0f, y - .3f, z, 0f, y - .46f, z, -.5f, y - .16f, z, 0f, 0f, face.toFloat())
                quad(.5f, y, z, 0f, y - .3f, z, 0f, y - .46f, z, .5f, y - .16f, z, 0f, 0f, face.toFloat())
            }
        }
    }

    // ── Atomes et bonus ──────────────────────────────────────────────────────────────────────────

    private fun buildPickups() {
        atom = mesh {
            color(0xFFD23F, glow = .45f); ball(0f, 0f, 0f, .2f, segments = 12, rings = 7)
            color(0xFFF2B0, glow = .35f); ball(-.06f, .07f, .1f, .08f, segments = 8, rings = 5)
            color(0x7CF3FF, glow = .7f)
            for (tilt in floatArrayOf(-55f, 55f)) group { rotateZ(tilt); torus(0f, 0f, 0f, .38f, .032f, 18, 5) }
            color(0xFFFFFF, glow = .9f); ball(.38f * .574f, .38f * .819f, 0f, .06f, segments = 6, rings = 4)
            ball(-.38f * .574f, -.38f * .819f, 0f, .06f, segments = 6, rings = 4)
        }
        powerRing = mesh { color(0xFFFFFF, glow = .8f); group { rotateX(90f); torus(0f, 0f, 0f, .62f, .045f, 28, 6) } }
        powers = arrayOf(
            mesh {   // aimant
                group {
                    rotateX(-90f)
                    color(0xFF3D4F); torus(0f, 0f, -.05f, .26f, .1f, 14, 8, 0f, 180f)
                }
                for (side in intArrayOf(-1, 1)) {
                    color(0xFF3D4F); tube(side * .26f, -.05f, 0f, side * .26f, -.2f, 0f, .1f)
                    color(0xF4F7FF); tube(side * .26f, -.2f, 0f, side * .26f, -.36f, 0f, .1f)
                }
            },
            mesh {   // jetpack
                for (side in intArrayOf(-1, 1)) {
                    color(0xE8ECFA); capsule(side * .16f, -.12f, 0f, side * .16f, .26f, 0f, .14f)
                    color(0xFF8A2A); tube(side * .16f, -.2f, 0f, side * .16f, -.34f, 0f, .1f, .15f)
                    color(0xFFD23F, glow = .9f); tube(side * .16f, -.34f, 0f, side * .16f, -.56f, 0f, .1f, 0f)
                }
                color(0x4A5682); rbox(0f, .06f, 0f, .2f, .34f, .16f, .05f, 2)
            },
            mesh {   // super-bottes
                color(0x5BE37D); rbox(-.02f, .08f, 0f, .26f, .42f, .26f, .1f)
                rbox(.1f, -.14f, 0f, .52f, .2f, .28f, .09f)
                color(0xF4F7FF); rbox(.1f, -.26f, 0f, .56f, .08f, .3f, .03f, 2)
                color(0xFFFFFF, glow = .5f)
                for (side in intArrayOf(-1, 1)) group {
                    translate(-.16f, .16f, side * .15f); rotateZ(35f)
                    rbox(-.12f, 0f, 0f, .34f, .12f, .04f, .02f, 2); rbox(-.1f, -.11f, 0f, .26f, .1f, .04f, .02f, 2)
                }
            },
            mesh {   // double score
                color(0xFFD23F, glow = .35f)
                group { translate(-.24f, 0f, 0f); for (a in floatArrayOf(45f, -45f)) group { rotateZ(a); rbox(0f, 0f, 0f, .1f, .44f, .1f, .04f, 2) } }
                val x = .2f
                rbox(x, .3f, 0f, .34f, .1f, .1f, .04f, 2); rbox(x + .13f, .16f, 0f, .1f, .26f, .1f, .04f, 2)
                rbox(x, .02f, 0f, .34f, .1f, .1f, .04f, 2); rbox(x - .13f, -.13f, 0f, .1f, .26f, .1f, .04f, 2)
                rbox(x, -.27f, 0f, .34f, .1f, .1f, .04f, 2)
            },
            mesh {   // bouclier
                color(0x4FC3FF, glow = .35f); ball(0f, 0f, 0f, .3f)
                color(0xFFFFFF, glow = .7f); torus(0f, 0f, 0f, .36f, .035f, 22, 5)
                group { rotateZ(90f); torus(0f, 0f, 0f, .36f, .035f, 22, 5) }
            })
    }

    private fun buildEffects() {
        shadow = mesh { color(0x0B1030, glow = 1f, alpha = .4f); disc(0f, 0f, 0f, 1f, 1f, 22, edge = 0f) }
        glow = mesh {
            // Halo face à la caméra : un disque dressé, opaque au centre.
            color(0xFFFFFF, glow = 1f, alpha = 1f); group { rotateX(-90f); disc(0f, 0f, 0f, 1f, 1f, 18, edge = 0f) }
        }
        bubble = mesh { color(0x9FE8FF, glow = .6f, alpha = .28f); ball(0f, 0f, 0f, 1f, 1f, 1f, 18, 12) }
        flame = mesh {
            color(0xFFE27A, glow = 1f); tube(0f, 0f, 0f, 0f, -.35f, 0f, .08f, .06f, 8, false)
            color(0xFF8A2A, glow = 1f, alpha = .85f); tube(0f, -.02f, 0f, 0f, -1f, 0f, .11f, 0f, 8, false)
        }
    }

    // ── Personnages ──────────────────────────────────────────────────────────────────────────────

    /** L'astronaute, en pièces articulées. Il regarde vers +z ; l'origine de chaque pièce est son articulation. */
    fun buildSuit(index: Int) {
        if (::torso.isInitialized) for (old in arrayOf(torso, head, upperArm, foreArm, thigh, shin)) old.delete()
        val suit = SUITS[index.coerceIn(0, SUITS.size - 1)]
        val body = suit.body; val accent = suit.accent
        torso = mesh {
            color(body); rbox(0f, .28f, 0f, .56f, .58f, .4f, .18f)
            color(accent); rbox(0f, .03f, 0f, .58f, .15f, .42f, .07f, 2)
            color(accent, glow = .35f); ball(0f, .36f, .2f, .085f, .085f, .03f, 10, 6)
            // Le sac dorsal, que la caméra voit pendant toute la course.
            color(accent); rbox(0f, .3f, -.28f, .44f, .48f, .22f, .1f)
            color(body); rbox(0f, .36f, -.4f, .24f, .2f, .04f, .02f, 2)
            color(0x8792B0)
            for (side in intArrayOf(-1, 1)) tube(side * .12f, .1f, -.3f, side * .12f, -.03f, -.3f, .06f, .08f)
            color(0xFFFFFF, glow = .9f); ball(0f, .57f, -.3f, .05f, segments = 8, rings = 5)
        }
        head = mesh {
            color(body); ball(0f, .36f, 0f, .37f, .35f, .37f, 18, 12)
            color(0x152340, glow = .12f); ball(0f, .35f, .14f, .28f, .23f, .27f, 16, 10)
            color(0xFFFFFF, glow = .9f); ball(.1f, .45f, .385f, .05f, .03f, .02f, 6, 4)
            color(accent)
            for (side in intArrayOf(-1, 1)) ball(side * .36f, .36f, 0f, .07f, .12f, .12f, 8, 6)
            group { translate(0f, .36f, 0f); rotateZ(90f); torus(0f, 0f, 0f, .365f, .035f, 16, 5, -100f, 100f) }
            color(0xB8C4DC); tube(.2f, .64f, -.06f, .27f, .88f, -.1f, .018f)
            color(accent, glow = .7f); ball(.27f, .9f, -.1f, .05f, segments = 8, rings = 5)
        }
        upperArm = mesh { color(body); capsule(0f, 0f, 0f, 0f, -.27f, 0f, .1f, .085f) }
        foreArm = mesh {
            color(body); capsule(0f, 0f, 0f, 0f, -.21f, 0f, .082f, .075f)
            color(accent); ball(0f, -.27f, 0f, .105f, segments = 10, rings = 6)
        }
        thigh = mesh { color(body); capsule(0f, 0f, 0f, 0f, -.32f, 0f, .12f, .1f) }
        shin = mesh {
            color(body); capsule(0f, 0f, 0f, 0f, -.24f, 0f, .096f, .09f)
            color(accent); rbox(0f, -.3f, .05f, .21f, .17f, .36f, .075f)
            color(0x242C48); rbox(0f, -.375f, .05f, .22f, .05f, .37f, .02f, 2)
        }
    }

    /** Le gardien : un robot rond qui flotte. Il regarde vers +z, comme le joueur qu'il poursuit. */
    private fun buildRobot() {
        robot = mesh {
            color(0x2A335A); ball(0f, 0f, 0f, .58f, .54f, .58f, 18, 12)
            color(0xFF3D6E); group { torus(0f, -.02f, 0f, .575f, .06f, 24, 6) }
            color(0xF4F7FF); ball(0f, .08f, .36f, .3f, .26f, .28f, 14, 9)
            color(0xFF2A4F, glow = .9f); ball(0f, .08f, .58f, .13f, .13f, .08f, 10, 6)
            color(0x8792B0); tube(0f, -.45f, 0f, 0f, -.72f, 0f, .2f, .3f, 12)
            color(0x8792B0); tube(0f, .5f, 0f, 0f, .64f, 0f, .12f, .1f)
            for (side in intArrayOf(-1, 1)) { color(0x4A5682); ball(side * .6f, .05f, 0f, .14f) }
        }
        robotArm = mesh {
            color(0x4A5682); capsule(0f, 0f, 0f, 0f, 0f, .5f, .07f, .06f)
            color(0xFFD23F)
            for (side in intArrayOf(-1, 1)) capsule(0f, 0f, .52f, side * .12f, 0f, .72f, .045f, .035f)
        }
        siren = mesh { color(0xFFFFFF, glow = 1f); ball(0f, 0f, 0f, .16f, .14f, .16f, 10, 6) }
    }

    // ── Décor ────────────────────────────────────────────────────────────────────────────────────

    private fun buildScenery() {
        // Toutes les plantes sont « à palette » (feuillage, second ton, fleurs) : la même espèce se recolore
        // à chaque pied, selon la zone traversée. Trois jardins de quatre espèces, et un sous-bois commun.
        scenery = arrayOf(
            arrayOf(mesh { lantern() }, mesh { umbrellas() }, mesh { bubbleTree() }, mesh { crosier() }),
            arrayOf(mesh { chomperBase(); group { translate(0f, 2.5f, 1f); rotateX(30f); chomperJaw() } },
                mesh { bottleTree() }, mesh { starBloom() }, mesh { anemone() }),
            arrayOf(mesh { mushrooms() }, mesh { eyeFlower() }, mesh { coral() }, mesh { reeds() }))
        undergrowth = arrayOf(mesh { fern() }, mesh { bush() }, mesh { sprout() })
        lamp = mesh {
            // Une tige qui se penche au-dessus du chemin, une goutte de lumière au bout.
            ink(0, .85f); stalk(0f, 0f, 0f, .15f, 2.7f, 0f, -.85f, 3.2f, 0f, .1f, .055f, 7, 6)
            ink(0); leaf(0f, .1f, 0f, 60f, 30f, 1.0f, .4f); leaf(0f, .1f, 0f, 200f, 24f, .9f, .36f); leaf(0f, .1f, 0f, 310f, 35f, .8f, .34f)
            ink(1); ball(-.85f, 3.12f, 0f, .15f, .11f, .15f, 7, 4)
            ink(2, 1f, .95f); ball(-.87f, 2.86f, 0f, .2f, .26f, .2f, 9, 6)
        }
        arch = mesh {
            // Une arche de lianes par-dessus le chemin, assez large pour la voie d'un raccourci.
            val radius = 6.3f
            for (side in intArrayOf(-1, 1)) {
                ink(0, .85f); stalk(side * (radius + .5f), 0f, 0f, side * (radius + .6f), 2f, 0f, side * radius, 3.6f, 0f, .5f, .32f, 5, 8)
                ink(1); leaf(side * (radius + .3f), .2f, 0f, 90f, 30f, 1.8f, .8f); leaf(side * (radius + .3f), .2f, 0f, 250f, 26f, 1.6f, .7f)
            }
            group { translate(0f, 3.5f, 0f); rotateX(90f); ink(0); torus(0f, 0f, 0f, radius, .3f, 28, 7, 180f, 360f) }
            group { translate(0f, 3.5f, .28f); rotateX(90f); ink(1, .9f); torus(0f, 0f, 0f, radius - .1f, .13f, 28, 5, 180f, 360f) }
            for (i in 1..11) {
                val a = i * 15f * DEG; val x = cos(a) * radius; val y = 3.5f + sin(a) * radius
                ink(1, if (i and 1 == 0) 1f else .85f)
                leaf(x, y, 0f, 90f, 10f, 1.3f, .6f); leaf(x, y, 0f, 270f, 10f, 1.3f, .6f)
                if (i and 1 == 1) {
                    ink(0, .8f); tube(x, y - .25f, 0f, x, y - 1.0f, 0f, .035f, .03f, 4, false)
                    ink(2, 1f, .9f); ball(x, y - 1.15f, 0f, .2f, .26f, .2f, 7, 5)
                }
            }
        }
    }

    private fun buildSky() {
        planet = mesh {
            // Bandes de latitude en deux tons, à teinter selon la zone.
            val rings = 12; val segments = 26
            for (j in 0 until rings) {
                color(if (j % 3 == 1) 0xFFFFFF else if (j % 3 == 2) 0xE3E3E3 else 0xC9C9C9)
                val b0 = -90f + j * 180f / rings; val b1 = b0 + 180f / rings
                group { latitudeBand(b0, b1, segments) }
            }
        }
        planetRing = mesh { color(0xFFFFFF, glow = .8f, alpha = .75f); band(0f, 0f, 0f, 1.35f, 2.1f, 48) }
        moon = mesh {
            color(0xFFFFFF); ball(0f, 0f, 0f, 1f, 1f, 1f, 18, 12)
            color(0xD4D4D4); ball(.3f, .3f, -.86f, .22f, .22f, .08f, 8, 5); ball(-.35f, -.1f, -.88f, .3f, .3f, .08f, 8, 5)
        }
        cloud = mesh {
            color(0xFFFFFF, glow = .8f)
            ball(0f, 0f, 0f, 2.6f, 1.1f, 1.4f, 12, 8); ball(2.2f, -.2f, 0f, 1.8f, .8f, 1.2f, 10, 7)
            ball(-2.3f, -.25f, 0f, 1.6f, .7f, 1.1f, 10, 7); ball(.6f, .6f, 0f, 1.5f, .9f, 1.1f, 10, 7)
        }
        floater = mesh {
            // Une graine-méduse qui flotte haut dans le ciel. Palette des plantes.
            ink(2, 1f, .3f); ball(0f, 0f, 0f, 1.7f, 1.15f, 1.7f, 12, 7)
            ink(1); torus(0f, -.35f, 0f, 1.62f, .16f, 18, 5)
            ink(3, 1f, .8f)
            for (i in 0 until 5) { val a = i * 1.257f; ball(cos(a) * 1.0f, .82f, sin(a) * 1.0f, .2f, .08f, .2f, 6, 3) }
            for (i in 0 until 6) {
                val a = i * 1.047f; val x = cos(a); val z = sin(a); val y = -3.6f - (i % 2) * .8f
                ink(0, .9f); stalk(x * 1.1f, -.6f, z * 1.1f, x * 1.5f, -2.2f, z * 1.5f, x * .9f, y, z * .9f, .09f, .03f, 5, 5)
                ink(2, 1f, .85f); ball(x * .9f, y, z * .9f, .11f, .11f, .11f, 5, 3)
            }
        }
    }
}

/** Une bande de sphère entre deux latitudes (degrés), rayon 1. */
private fun CosmoMeshBuilder.latitudeBand(from: Float, to: Float, segments: Int) {
    val k = (Math.PI / 180.0).toFloat()
    for (i in 0 until segments) {
        val a0 = i * 360f / segments * k; val a1 = (i + 1) * 360f / segments * k
        fun p(a: Float, lat: Float) = floatArrayOf(kotlin.math.cos(lat * k) * kotlin.math.cos(a), kotlin.math.sin(lat * k), kotlin.math.cos(lat * k) * kotlin.math.sin(a))
        val p0 = p(a0, from); val p1 = p(a1, from); val p2 = p(a1, to); val p3 = p(a0, to)
        smooth(p0); smooth(p1); smooth(p2); smooth(p0); smooth(p2); smooth(p3)
    }
}

// ── Chemin ───────────────────────────────────────────────────────────────────────────────────────

private const val DEG = 0.017453292f

/** Quatre pierres plates le long d'une voie, sur une période de chemin. */
private fun CosmoMeshBuilder.pavers(x: Float, z0: Float, random: Random) {
    for (i in 0 until 4) {
        val z = z0 + 1.5f + i * 3f + (random.nextFloat() - .5f) * 1.2f
        weights(0f, .84f + random.nextFloat() * .16f, 0f)
        disc(x + (random.nextFloat() - .5f) * .5f, .024f, z, .36f + random.nextFloat() * .26f, .3f + random.nextFloat() * .22f, 9)
    }
}

/** Une période de bordure, à droite du chemin : pierres rondes, mousse, une petite fleur qui luit. */
private fun CosmoMeshBuilder.edgeStones(z0: Float) {
    val random = Random(17)
    val x = CosmoModels.HALF_PATH + .2f
    var z = z0 + .4f
    while (z < z0 + CosmoModels.DECK_PERIOD - .3f) {
        val r = .16f + random.nextFloat() * .14f
        weights(.78f + random.nextFloat() * .22f, 0f, 0f)
        ball(x + (random.nextFloat() - .5f) * .12f, r * .45f, z, r, r * .75f, r * (1f + random.nextFloat() * .5f), 7, 4)
        z += r * 2f + .25f + random.nextFloat() * .7f
    }
    for (i in 0 until 2) {
        weights(0f, 0f, 1f); ball(x + .12f, .08f, z0 + 2.5f + i * 6f + random.nextFloat(), .3f, .16f, .5f, 7, 4)
    }
    val fz = z0 + 8.2f
    weights(0f, 0f, .8f); tube(x + .1f, 0f, fz, x + .14f, .5f, fz, .03f, .02f, 5, false)
    weights(0f, 1f, 0f, glow = .9f); ball(x + .14f, .56f, fz, .1f, .1f, .1f, 6, 4)
}

// ── Plantes ──────────────────────────────────────────────────────────────────────────────────────

/** Choisit une des trois couleurs de la palette (3 : les trois ensemble, donc du blanc), plus ou moins claire. */
private fun CosmoMeshBuilder.ink(slot: Int, shade: Float = 1f, glow: Float = 0f) = when (slot) {
    0 -> weights(shade, 0f, 0f, glow)
    1 -> weights(0f, shade, 0f, glow)
    2 -> weights(0f, 0f, shade, glow)
    else -> weights(shade, shade, shade, glow)
}

/** Une feuille : un galet allongé qui part de (x, y, z), tourné de [yaw] et relevé de [tilt] degrés. */
private fun CosmoMeshBuilder.leaf(x: Float, y: Float, z: Float, yaw: Float, tilt: Float, length: Float, width: Float) = group {
    translate(x, y, z); rotateY(yaw); rotateZ(tilt)
    ball(length / 2f, 0f, 0f, length / 2f, .07f, width / 2f, 8, 4)
}

/** Lanterne : une tige qui se penche sous le poids d'une cloche lumineuse. */
private fun CosmoMeshBuilder.lantern() {
    ink(0, .85f); stalk(0f, 0f, 0f, -.3f, 4.6f, 0f, 1.7f, 5.3f, 0f, .24f, .1f, 7)
    stalk(0f, 0f, 0f, .2f, 2.6f, .2f, -1.2f, 3.2f, .5f, .16f, .07f, 5)
    for (i in 0 until 5) { ink(0, if (i and 1 == 0) 1f else .88f); leaf(0f, .15f, 0f, i * 72f + 10f, 22f, 2.0f, .85f) }
    ink(1); ball(1.7f, 5.15f, 0f, .34f, .24f, .34f, 8, 5); ball(-1.2f, 3.08f, .5f, .24f, .17f, .24f, 8, 5)
    ink(2, 1f, .65f); ball(1.7f, 4.55f, 0f, .56f, .72f, .56f, 10, 7); ball(-1.2f, 2.66f, .5f, .38f, .5f, .38f, 10, 6)
    ink(3, 1f, .9f); ball(1.7f, 3.86f, 0f, .15f, .15f, .15f, 6, 4); ball(-1.2f, 2.18f, .5f, .1f, .1f, .1f, 6, 4)
}

/** Ombrelles : de grandes feuilles rondes à trois hauteurs, frangées, perlées de rosée. */
private fun CosmoMeshBuilder.umbrellas() {
    for (i in 0 until 3) {
        val a = i * 2.1f + .4f; val d = if (i == 0) 0f else 1.3f
        val x = cos(a) * d; val z = sin(a) * d; val h = 4.6f - i * 1.3f; val rad = 1.9f - i * .3f
        ink(0, .8f); stalk(x * .4f, 0f, z * .4f, x * .5f, h * .6f, z * .5f, x, h, z, .17f, .1f, 5)
        group {
            translate(x, h, z); rotateZ(8f - i * 9f); rotateX(i * 7f - 6f)
            ink(0, if (i == 1) .88f else 1f); ball(0f, 0f, 0f, rad, .13f, rad, 12, 5)
            ink(1); ball(0f, .06f, 0f, rad * .45f, .11f, rad * .45f, 8, 4)
            ink(2, 1f, .7f)
            for (k in 0 until 3) { val b = k * 2.3f + i; ball(cos(b) * rad * .62f, .16f, sin(b) * rad * .62f, .13f, .1f, .13f, 6, 4) }
            ink(1, .8f)
            for (k in 0 until 6) {
                val b = k * 1.047f
                tube(cos(b) * rad * .92f, 0f, sin(b) * rad * .92f, cos(b) * rad * .95f, -.55f, sin(b) * rad * .95f, .05f, 0f, 5, false)
            }
        }
    }
}

/** Arbre à bulles : un tronc tordu et, en guise de feuillage, de grosses bulles qui luisent. */
private fun CosmoMeshBuilder.bubbleTree() {
    ink(0, .82f); stalk(0f, 0f, 0f, 1.0f, 1.8f, 0f, -.2f, 3.6f, .1f, .44f, .26f, 7, 8)
    stalk(-.2f, 3.6f, .1f, -1.0f, 4.1f, .1f, -1.5f, 4.9f, 0f, .2f, .1f, 4, 6)
    stalk(-.2f, 3.6f, .1f, .7f, 4.1f, -.2f, 1.3f, 4.8f, -.3f, .2f, .1f, 4, 6)
    stalk(-.2f, 3.6f, .1f, -.2f, 4.6f, .6f, .1f, 5.4f, .9f, .18f, .09f, 4, 6)
    ink(2, 1f, .3f); ball(-1.6f, 5.7f, 0f, 1.15f, 1.15f, 1.15f, 12, 8); ball(1.45f, 5.5f, -.3f, 1.0f, 1.0f, 1.0f, 11, 7)
    ink(1, 1f, .2f); ball(.1f, 6.4f, .95f, 1.2f, 1.2f, 1.2f, 12, 8); ball(-.3f, 4.8f, -.9f, .7f, .7f, .7f, 9, 6)
    ink(3, 1f, .85f)
    ball(-2.0f, 6.2f, -.6f, .2f, .2f, .12f, 6, 4); ball(1.15f, 5.95f, -.85f, .17f, .17f, .1f, 6, 4); ball(-.25f, 6.95f, .35f, .2f, .2f, .12f, 6, 4)
    group { translate(1.45f, 5.5f, -.3f); rotateZ(22f); ink(0); torus(0f, 0f, 0f, 1.25f, .07f, 18, 4) }
}

/** Une crosse : la tige monte puis s'enroule en spirale autour d'un bourgeon lumineux. */
private fun CosmoMeshBuilder.crosierStem(h: Float) {
    ink(0, .85f); stalk(.3f, 0f, 0f, -.35f, h * .5f, 0f, 0f, h, 0f, .3f, .2f, 6)
    group { translate(1.1f, h, 0f); rotateX(90f); ink(0); torus(0f, 0f, 0f, 1.1f, .2f, 14, 6, 180f, 450f) }
    group { translate(1.1f, h - .5f, 0f); rotateX(90f); ink(1); torus(0f, 0f, 0f, .6f, .14f, 10, 6, 90f, 360f) }
    ink(2, 1f, .7f); ball(1.25f, h - .5f, 0f, .3f, .3f, .3f, 8, 5)
    for (i in 0 until 5) {
        ink(1, if (i and 1 == 0) 1f else .85f)
        leaf(-.05f, .7f + i * .68f, 0f, if (i and 1 == 0) 15f else 195f, 32f, 1.15f - i * .12f, .42f)
    }
}

private fun CosmoMeshBuilder.crosier() {
    crosierStem(4.5f)
    group { translate(-1.0f, 0f, .5f); rotateY(150f); scale(.6f, .6f, .6f); crosierStem(4.2f) }
    for (i in 0 until 3) { ink(0, .9f); leaf(0f, .1f, 0f, i * 120f + 70f, 20f, 1.5f, .6f) }
}

/** La gueule d'une plante carnivore, sans sa mâchoire du haut : pied, tige, mâchoire du bas et dents. */
private fun CosmoMeshBuilder.chomperBase() {
    for (i in 0 until 5) { ink(0, if (i and 1 == 0) 1f else .86f); leaf(0f, .12f, .5f, i * 72f + 20f, 16f, 2.0f, .9f) }
    ink(0, .82f); stalk(0f, 0f, .7f, 0f, 1.5f, 1.5f, 0f, 2.25f, .5f, .46f, .36f, 6, 9)
    ink(0); ball(0f, 2.2f, -.3f, 1.15f, .55f, 1.5f, 12, 7)
    ink(1); ball(0f, 2.42f, -.32f, .96f, .4f, 1.3f, 10, 5)
    ink(3)
    for (i in 0 until 9) {
        val a = (i - 4) * .36f; val x = sin(a) * 1.02f; val z = -.3f - cos(a) * 1.36f
        tube(x, 2.5f, z, x * 1.04f, 2.98f, z - .04f, .1f, 0f, 5, false)
    }
}

/** La mâchoire du haut ; l'origine est sa charnière, à l'arrière de la tête (0, 2,5, 1 sur le pied). */
private fun CosmoMeshBuilder.chomperJaw() {
    ink(0); ball(0f, .3f, -1.3f, 1.18f, .62f, 1.52f, 12, 7)
    ink(1); ball(0f, .1f, -1.32f, .96f, .4f, 1.3f, 10, 5)
    ink(2, 1f, .5f)
    ball(.5f, .84f, -1.0f, .26f, .1f, .3f, 6, 4); ball(-.45f, .82f, -1.6f, .3f, .1f, .34f, 6, 4); ball(.2f, .78f, -2.1f, .22f, .1f, .26f, 6, 4)
    ink(3)
    for (i in 0 until 8) {
        val a = (i - 3.5f) * .38f; val x = sin(a) * 1.02f; val z = -1.3f - cos(a) * 1.36f
        tube(x, 0f, z, x * 1.04f, -.46f, z - .04f, .1f, 0f, 5, false)
    }
    for (side in intArrayOf(-1, 1)) {
        ink(0, .8f); tube(side * .45f, .7f, -.6f, side * .55f, 1.05f, -.45f, .06f, .05f, 5, false)
        ink(2, 1f, .9f); ball(side * .56f, 1.14f, -.44f, .2f, .2f, .2f, 7, 5)
    }
}

/** Arbre-bouteille : un tronc ventru, un plumet de feuilles et des fruits qui luisent. */
private fun CosmoMeshBuilder.bottleTree() {
    ink(0); ball(0f, 1.9f, 0f, 1.35f, 2.1f, 1.35f, 12, 8)
    tube(0f, 3.5f, 0f, 0f, 4.7f, 0f, .52f, .34f, 9)
    ink(0, .8f); torus(0f, 1.1f, 0f, 1.25f, .08f, 16, 4); torus(0f, 2.3f, 0f, 1.32f, .08f, 16, 4); torus(0f, 3.4f, 0f, .8f, .07f, 12, 4)
    for (i in 0 until 7) { ink(1, if (i and 1 == 0) 1f else .86f); leaf(0f, 4.7f, 0f, i * 51.4f, if (i and 1 == 0) 24f else -8f, 2.4f, .7f) }
    ink(2, 1f, .65f)
    for (i in 0 until 4) { val a = i * 1.571f + .5f; ball(cos(a) * .75f, 4.25f, sin(a) * .75f, .24f, .32f, .24f, 7, 5) }
}

/** Étoile : une grande fleur à pétales pointus, tournée vers le ciel. */
private fun CosmoMeshBuilder.starBloom() {
    ink(0, .85f); stalk(0f, 0f, 0f, .6f, 2.2f, 0f, 0f, 3.9f, 0f, .2f, .14f, 6)
    for (i in 0 until 4) { ink(0, if (i and 1 == 0) 1f else .88f); leaf(0f, .2f, 0f, i * 90f + 30f, 28f, 1.7f, .7f) }
    group {
        translate(0f, 3.9f, 0f); rotateZ(-20f)
        for (i in 0 until 7) group {
            rotateY(i * 51.43f); ink(2, if (i and 1 == 0) 1f else .88f, .2f)
            tube(.25f, 0f, 0f, 2.0f, .6f, 0f, .36f, 0f, 6, false)
        }
        ink(1)
        for (i in 0 until 7) group { rotateY(i * 51.43f + 25.7f); tube(.2f, -.05f, 0f, 1.25f, -.3f, 0f, .27f, 0f, 6, false) }
        ink(3, 1f, .85f); ball(0f, .2f, 0f, .42f, .36f, .42f, 8, 6)
        ink(2, 1f, .85f)
        for (i in 0 until 5) {
            val a = i * 1.257f
            tube(0f, .3f, 0f, cos(a) * .5f, 1f, sin(a) * .5f, .04f, .04f, 4, false)
            ball(cos(a) * .5f, 1.02f, sin(a) * .5f, .09f, .09f, .09f, 5, 3)
        }
    }
}

/** Anémone : un bulbe d'où sortent des tentacules, une perle de lumière au bout de chacune. */
private fun CosmoMeshBuilder.anemone() {
    ink(0); ball(0f, 1.0f, 0f, 1.2f, 1.1f, 1.2f, 12, 7)
    ink(0, .8f); torus(0f, .55f, 0f, 1.12f, .1f, 16, 4); torus(0f, 1.45f, 0f, 1.1f, .1f, 16, 4)
    for (i in 0 until 6) {
        val a = (i * 60f + 15f) * DEG; val dx = cos(a); val dz = sin(a); val h = 3.3f + (i % 3) * .75f
        ink(1, if (i and 1 == 0) 1f else .86f)
        stalk(dx * .6f, 1.8f, dz * .6f, dx * 2.6f, 2.5f, dz * 2.6f, dx * 1.5f, h, dz * 1.5f, .2f, .08f, 6)
        ink(2, 1f, .75f); ball(dx * 1.5f, h + .16f, dz * 1.5f, .26f, .26f, .26f, 8, 5)
    }
    ink(1); stalk(0f, 2f, 0f, .4f, 3.6f, 0f, 0f, 5f, 0f, .22f, .1f, 5)
    ink(2, 1f, .75f); ball(0f, 5.25f, 0f, .4f, .4f, .4f, 9, 6)
}

private fun CosmoMeshBuilder.shroom(x: Float, z: Float, h: Float, r: Float) {
    ink(0); tube(x, 0f, z, x, h, z, r * .2f + .08f, r * .14f + .05f, 8, false)
    ink(2, 1f, .25f); ball(x, h, z, r, r * .52f, r, 12, 7)
    ink(3, 1f, .8f)
    for (i in 0 until 5) {
        val a = i * 1.257f + x
        ball(x + cos(a) * r * .58f, h + r * .41f, z + sin(a) * r * .58f, r * .13f, r * .06f, r * .13f, 6, 3)
    }
    ball(x, h + r * .52f, z, r * .16f, r * .05f, r * .16f, 6, 3)
}

/** Champignons géants, à pois lumineux. */
private fun CosmoMeshBuilder.mushrooms() {
    shroom(0f, 0f, 3.6f, 2.3f); shroom(2.0f, .9f, 1.5f, .95f); shroom(-1.6f, -1.0f, 2.2f, 1.25f)
    ink(1, 1f, .6f); ball(1.1f, .25f, -1.2f, .3f, .34f, .3f, 6, 4); ball(-.9f, .2f, 1.1f, .24f, .28f, .24f, 6, 4)
}

/** Fleur-œil : au cœur des pétales, un œil qui regarde passer le coureur. */
private fun CosmoMeshBuilder.eyeFlower() {
    ink(0, .85f); stalk(0f, 0f, 0f, -.6f, 2.6f, 0f, .4f, 4.2f, 0f, .22f, .14f, 6)
    ink(0); leaf(-.2f, 1.2f, 0f, 180f, 22f, 1.6f, .6f); leaf(-.15f, 2.2f, 0f, 20f, 28f, 1.3f, .5f)
    for (i in 0 until 3) { ink(0, .88f); leaf(0f, .12f, 0f, i * 120f + 40f, 18f, 1.5f, .7f) }
    group {
        translate(.45f, 4.3f, 0f); rotateZ(-68f)
        for (i in 0 until 9) group {
            rotateY(i * 40f); rotateZ(14f); ink(2, if (i and 1 == 0) 1f else .86f)
            ball(1.05f, 0f, 0f, .75f, .07f, .3f, 7, 4)
        }
        ink(1); ball(0f, .05f, 0f, .64f, .3f, .64f, 10, 6)
        ink(3); ball(0f, .22f, 0f, .47f, .36f, .47f, 10, 6)
        ink(1, 1f, .4f); ball(0f, .44f, 0f, .27f, .17f, .27f, 8, 5)
        ink(3, .06f); ball(0f, .55f, 0f, .14f, .08f, .14f, 6, 4)
        ink(3, 1f, .9f); ball(.1f, .6f, .08f, .05f, .03f, .05f, 5, 3)
    }
}

private fun CosmoMeshBuilder.coralBranch(x: Float, y: Float, z: Float, angle: Float, lean: Float, length: Float, radius: Float, depth: Int) {
    val ex = x + sin(angle * DEG) * length; val ey = y + cos(angle * DEG) * length; val ez = z + lean * length
    if (depth == 0) ink(2, 1f, .55f) else ink(1, .78f + depth * .07f)
    tube(x, y, z, ex, ey, ez, radius, radius * .72f, 6, false)
    if (depth == 0) { ball(ex, ey, ez, radius * 1.25f, radius * 1.25f, radius * 1.25f, 6, 4); return }
    coralBranch(ex, ey, ez, angle - 27f, lean + .12f, length * .74f, radius * .72f, depth - 1)
    coralBranch(ex, ey, ez, angle + 24f, -lean - .1f, length * .78f, radius * .72f, depth - 1)
}

/** Corail : un éventail de branches qui se divisent, les bouts allumés. */
private fun CosmoMeshBuilder.coral() {
    ink(0); ball(0f, .25f, 0f, 1.1f, .4f, .9f, 8, 4)
    coralBranch(0f, .2f, 0f, 0f, 0f, 1.9f, .34f, 4)
    coralBranch(.9f, .2f, .3f, 24f, .1f, 1.1f, .2f, 2)
}

/** Roseaux à spores : de hautes tiges, et des graines de lumière qui flottent au-dessus. */
private fun CosmoMeshBuilder.reeds() {
    val random = Random(33)
    for (i in 0 until 4) {
        val x = (i - 1.5f) * .5f; val z = (i % 2) * .5f - .25f
        val h = 4f + random.nextFloat() * 1.6f; val tip = x + (i - 1.5f) * .4f
        ink(0, .85f); stalk(x, 0f, z, x, h * .55f, z, tip, h, z, .09f, .06f, 5, 6)
        ink(1, if (i and 1 == 0) 1f else .86f); ball(tip + (i - 1.5f) * .03f, h + .5f, z, .2f, .72f, .2f, 7, 5)
        ink(2, 1f, .85f)
        repeat(3) {
            ball(tip + (random.nextFloat() - .5f) * 1.2f, h + 1.5f + random.nextFloat() * 1.4f, z + (random.nextFloat() - .5f) * 1.2f, .09f, .09f, .09f, 5, 3)
        }
    }
    for (i in 0 until 5) { ink(0, if (i and 1 == 0) 1f else .88f); leaf(0f, .05f, 0f, i * 72f, 62f, 1.9f, .26f) }
}

// ── Sous-bois ────────────────────────────────────────────────────────────────────────────────────

private fun CosmoMeshBuilder.fern() {
    for (i in 0 until 7) group {
        rotateY(i * 51.4f + 8f)
        ink(if (i % 3 == 0) 1 else 0, if (i and 1 == 0) 1f else .86f)
        group { rotateZ(42f); ball(.8f, 0f, 0f, .85f, .06f, .24f, 7, 4) }
        group { translate(1.15f, 1.02f, 0f); rotateZ(-12f); ball(.55f, 0f, 0f, .62f, .05f, .19f, 7, 4) }
    }
    ink(2, 1f, .7f); ball(0f, .3f, 0f, .16f, .2f, .16f, 6, 4)
}

private fun CosmoMeshBuilder.bush() {
    ink(0); ball(0f, .5f, 0f, .7f, .6f, .7f, 9, 6)
    ink(0, .86f); ball(.6f, .38f, .2f, .5f, .45f, .5f, 8, 5)
    ink(1); ball(-.5f, .34f, -.3f, .46f, .4f, .46f, 8, 5)
    ink(2, 1f, .7f)
    ball(.2f, 1.02f, .3f, .1f, .1f, .1f, 5, 3); ball(-.35f, .86f, .25f, .09f, .09f, .09f, 5, 3); ball(.75f, .78f, .3f, .09f, .09f, .09f, 5, 3)
    ball(-.6f, .7f, -.5f, .09f, .09f, .09f, 5, 3); ball(.15f, .95f, -.45f, .1f, .1f, .1f, 5, 3)
}

private fun CosmoMeshBuilder.sprout() {
    ink(0, .9f); stalk(0f, 0f, 0f, 0f, .9f, 0f, .25f, 1.3f, 0f, .09f, .06f, 4, 6)
    group { translate(.55f, 1.3f, 0f); rotateX(90f); ink(0); torus(0f, 0f, 0f, .3f, .06f, 10, 5, 180f, 480f) }
    ink(2, 1f, .8f); ball(.55f, 1.3f, 0f, .13f, .13f, .13f, 6, 4)
    ink(1); leaf(0f, .3f, 0f, 30f, 35f, .9f, .36f); leaf(0f, .3f, 0f, 200f, 30f, .8f, .32f)
}
