package com.Atom2Universe.app.games.cosmorun.render

import com.Atom2Universe.app.games.cosmorun.CosmoRunGame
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
        const val GROUND_Y = -1.4f
        const val DECK_PERIOD = 12f
        const val GROUND_PERIOD = 48f
        const val HALF_DECK = 3.8f
        val WAGON_TINTS = intArrayOf(0x2EC4D6, 0x7BD65A, 0xB58CFF, 0xFF9A5C)
        const val EXPRESS_TINT = 0xFF4366
        val POWER_COLORS = intArrayOf(0xFF4D5E, 0xFF9A2E, 0x5BE37D, 0xFFD23F, 0x4FC3FF)
    }

    private val b = CosmoMeshBuilder()
    private inline fun mesh(block: CosmoMeshBuilder.() -> Unit): CosmoMesh { b.clear(); b.block(); return b.build() }

    lateinit var sky: CosmoMesh
    lateinit var deck: CosmoMesh
    lateinit var deckGlow: CosmoMesh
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
    lateinit var blimp: CosmoMesh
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
        deck = mesh {
            for (k in -2 until 17) {
                val z0 = k * DECK_PERIOD; val z1 = z0 + DECK_PERIOD
                color(if (k and 1 == 0) 0x5C69A0 else 0x566296); slab(-HALF_DECK, HALF_DECK, 0f, z0, z1)
                for (lane in 0 until CosmoRunGame.NUM_LANES) {
                    val x = CosmoRunGame.laneX(lane.toFloat())
                    color(0x6877B4); slab(x - .86f, x + .86f, .004f, z0, z1)
                    color(0x4A558E)
                    for (i in 0 until 6) { val z = z0 + i * 2f + .6f; slab(x - .8f, x + .8f, .008f, z, z + .26f) }
                    color(0xB9C6F2); slab(x - .6f, x - .5f, .03f, z0, z1); slab(x + .5f, x + .6f, .03f, z0, z1)
                }
                color(0xF2F5FF, glow = .25f)
                for (side in intArrayOf(-1, 1)) for (i in 0 until 3) {
                    val z = z0 + 1f + i * 4f
                    slab(side * 1.1f - .05f, side * 1.1f + .05f, .012f, z, z + 2f)
                }
                for (side in intArrayOf(-1, 1)) {
                    color(0xECEFFA); box(side * 3.62f, .13f, z0 + 6f, .36f, .26f, DECK_PERIOD)
                    // Flanc de la plateforme, jusqu'au sol en contrebas.
                    color(0x39446F)
                    quad(side * HALF_DECK, 0f, z0, side * HALF_DECK, 0f, z1, side * HALF_DECK, GROUND_Y, z1,
                        side * HALF_DECK, GROUND_Y, z0, side.toFloat(), 0f, 0f)
                }
            }
        }
        deckGlow = mesh {
            color(0xFFFFFF, glow = .75f)
            for (k in -2 until 17) for (side in intArrayOf(-1, 1)) {
                val z0 = k * DECK_PERIOD
                slab(side * 3.62f - .08f, side * 3.62f + .08f, .265f, z0 + .4f, z0 + 5.6f)
                slab(side * 3.62f - .08f, side * 3.62f + .08f, .265f, z0 + 6.4f, z0 + 11.6f)
            }
        }
        ground = mesh {
            val periods = 6
            for (p in -1 until periods) {
                val base = p * GROUND_PERIOD
                for (k in 0 until 4) {
                    val z0 = base + k * 12f
                    color(if (k and 1 == 0) 0xFFFFFF else 0xF1F1F1)
                    slab(HALF_DECK, 150f, GROUND_Y, z0, z0 + 12f); slab(-150f, -HALF_DECK, GROUND_Y, z0, z0 + 12f)
                }
                // Taches et cailloux : le même semis à chaque période, pour que le défilement raccorde.
                val random = Random(11)
                repeat(26) {
                    val side = if (random.nextBoolean()) 1f else -1f
                    val x = side * (5.5f + random.nextFloat() * 60f)
                    val z = base + 3f + random.nextFloat() * (GROUND_PERIOD - 6f)
                    val radius = 1.2f + random.nextFloat() * 3.4f
                    color(if (random.nextBoolean()) 0xDADADA else 0xFFFFFF, glow = if (random.nextInt(4) == 0) .25f else 0f)
                    disc(x, GROUND_Y + .02f, z, radius, radius * (.5f + random.nextFloat() * .4f), 14)
                }
            }
        }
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
        val lagoon = arrayOf(
            mesh {   // maison-dôme
                color(0xF7F9FF); tube(0f, 0f, 0f, 0f, 2.4f, 0f, 2.6f, 2.5f, 16)
                color(0xFF6F8F); ball(0f, 2.4f, 0f, 2.7f, 2.1f, 2.7f, 16, 10)
                color(0xFFE27A, glow = .7f); ball(0f, 1.3f, 2.5f, .5f, .5f, .15f, 10, 6); ball(1.9f, 1.3f, 1.7f, .4f, .4f, .2f, 8, 6)
                color(0x2EC4D6); rbox(-1.2f, .9f, 2.3f, .9f, 1.8f, .3f, .3f, 2)
                color(0xF7F9FF); tube(0f, 4.3f, 0f, 0f, 5.6f, 0f, .08f); color(0xFFD23F, glow = .8f); ball(0f, 5.7f, 0f, .25f)
            },
            mesh {   // tour à anneaux
                color(0xEAF0FF); tube(0f, 0f, 0f, 0f, 11f, 0f, 1.3f, .8f, 14)
                color(0x2EC4D6); torus(0f, 5f, 0f, 2.2f, .28f, 22, 6); color(0xFF6F8F); torus(0f, 8f, 0f, 1.7f, .24f, 22, 6)
                color(0x9B7BFF); ball(0f, 12f, 0f, 1.6f, 1.6f, 1.6f, 14, 9)
                color(0xFFE27A, glow = .8f); ball(0f, 13.9f, 0f, .32f)
            },
            mesh {   // arbre à ballons
                color(0x8A6FB8); tube(0f, 0f, 0f, .2f, 4.2f, 0f, .32f, .2f, 8)
                color(0xFF8FB5); ball(.2f, 5.2f, 0f, 1.9f, 1.7f, 1.9f, 12, 8)
                color(0xFFB3CC); ball(-1.2f, 4.4f, .4f, 1.2f, 1.1f, 1.2f, 10, 7); ball(1.4f, 4.3f, -.5f, 1.3f, 1.2f, 1.3f, 10, 7)
            },
            mesh {   // palmier lunaire
                color(0x7A6FA8); tube(0f, 0f, 0f, .5f, 5f, 0f, .28f, .16f, 8)
                color(0x34D6B6)
                for (i in 0 until 6) group {
                    translate(.5f, 5f, 0f); rotateY(i * 60f); rotateZ(-28f)
                    ball(1.2f, 0f, 0f, 1.3f, .14f, .42f, 8, 5)
                }
                color(0xFFD23F, glow = .5f); ball(.5f, 4.8f, .2f, .26f); ball(.3f, 4.7f, -.15f, .22f)
            })
        val dunes = arrayOf(
            mesh {   // arche de roche
                color(0xE8724A); rbox(-2.4f, 2.6f, 0f, 1.7f, 5.4f, 1.9f, .6f)
                rbox(2.5f, 2.2f, 0f, 1.5f, 4.6f, 1.7f, .55f)
                color(0xF08A5D); rbox(0f, 5.4f, 0f, 7.2f, 1.5f, 2.0f, .65f)
                color(0xFFB07C); rbox(.3f, 6.2f, 0f, 4.4f, .5f, 1.7f, .24f, 2)
            },
            mesh {   // cactus
                color(0x24B89A); capsule(0f, 0f, 0f, 0f, 3.6f, 0f, .55f, .5f)
                capsule(0f, 1.6f, 0f, 1.2f, 1.9f, 0f, .3f); capsule(1.2f, 1.9f, 0f, 1.3f, 3.0f, 0f, .3f, .27f)
                capsule(0f, 2.2f, 0f, -1.0f, 2.4f, 0f, .27f); capsule(-1.0f, 2.4f, 0f, -1.05f, 3.2f, 0f, .27f, .24f)
                color(0xFF6F8F, glow = .3f); ball(0f, 4.2f, 0f, .34f); ball(1.3f, 3.35f, 0f, .22f)
            },
            mesh {   // mesa
                color(0xD9643F); rbox(0f, 1.6f, 0f, 6f, 3.4f, 4.6f, .8f)
                color(0xF08A5D); rbox(.4f, 3.9f, 0f, 4.4f, 1.6f, 3.6f, .6f)
                color(0xFFB07C); rbox(.2f, 5.0f, .1f, 3.0f, .7f, 2.6f, .3f, 2)
            },
            mesh {   // dôme des sables
                color(0xFFE8C2); ball(0f, 0f, 0f, 3f, 2.6f, 3f, 16, 10)
                color(0xFF8A2A); torus(0f, 1.2f, 0f, 2.75f, .16f, 24, 6)
                color(0x2EC4D6, glow = .5f); ball(0f, 1.0f, 2.75f, .55f, .7f, .2f, 10, 6)
                color(0xFFE8C2); tube(0f, 2.5f, 0f, 0f, 4.2f, 0f, .1f); color(0xFF3D6E, glow = .8f); ball(0f, 4.3f, 0f, .26f)
            })
        val crystal = arrayOf(
            mesh {   // gerbe de cristaux
                val random = Random(5)
                for (i in 0 until 5) group {
                    translate((i - 2) * .9f, 0f, random.nextFloat() - .5f)
                    rotateZ((i - 2) * -11f + random.nextFloat() * 8f); rotateX(random.nextFloat() * 16f - 8f)
                    val h = 2.6f + random.nextFloat() * 3.4f; val w = .55f + random.nextFloat() * .35f
                    color(if (i % 2 == 0) 0x6FF2FF else 0xFF8FE0, glow = .4f)
                    tube(0f, 0f, 0f, 0f, h, 0f, w, w * .8f, 6, false); tube(0f, h, 0f, 0f, h + w * 1.3f, 0f, w * .8f, 0f, 6, false)
                }
            },
            mesh {   // champignon lumineux
                color(0xEFE6FF); tube(0f, 0f, 0f, 0f, 3.4f, 0f, .5f, .34f, 10)
                color(0xFF6FD8, glow = .3f); ball(0f, 3.4f, 0f, 2.3f, 1.2f, 2.3f, 16, 10)
                color(0xFFFFFF, glow = .8f)
                for (i in 0 until 6) { val a = i * 1.047f; ball(kotlin.math.cos(a) * 1.4f, 4.1f, kotlin.math.sin(a) * 1.4f, .26f, .12f, .26f, 6, 4) }
                color(0x6FF2FF, glow = .6f); ball(1.2f, .6f, .8f, .4f, .5f, .4f); ball(-1.0f, .4f, -.6f, .3f, .36f, .3f)
            },
            mesh {   // aiguille
                color(0x8E7BFF, glow = .25f); tube(0f, 0f, 0f, 0f, 9f, 0f, 1.5f, .1f, 6, false)
                color(0x6FF2FF, glow = .5f); tube(1.6f, 0f, .4f, 1.9f, 4.2f, .5f, .7f, .05f, 6, false)
                color(0xFF8FE0, glow = .5f); tube(-1.5f, 0f, -.3f, -1.9f, 3.2f, -.4f, .6f, .05f, 6, false)
            },
            mesh {   // sphère en lévitation
                color(0x5646B8); tube(0f, 0f, 0f, 0f, 1.2f, 0f, 1.6f, 1.1f, 12)
                color(0xFFD0F5, glow = .55f); ball(0f, 4f, 0f, 1.6f, 1.6f, 1.6f, 16, 10)
                color(0x6FF2FF, glow = .8f); group { translate(0f, 4f, 0f); rotateZ(24f); torus(0f, 0f, 0f, 2.3f, .1f, 26, 5) }
            })
        scenery = arrayOf(lagoon, dunes, crystal)
        lamp = mesh {
            color(0xDDE4FA); tube(0f, 0f, 0f, 0f, 3.1f, 0f, .08f, .06f, 8)
            color(0xDDE4FA); tube(0f, 3.1f, 0f, -.5f, 3.5f, 0f, .06f, .05f, 8)
            color(0xFFFFFF, glow = .95f); ball(-.6f, 3.45f, 0f, .2f, segments = 10, rings = 6)
        }
        arch = mesh {
            // Portail au-dessus de la piste : deux pieds et un grand arc.
            color(0xECEFFA)
            for (side in intArrayOf(-1, 1)) rbox(side * 4.55f, 2.6f, 0f, .6f, 8f, .7f, .25f)
            group { translate(0f, 6.4f, 0f); rotateX(90f); torus(0f, 0f, 0f, 4.55f, .36f, 28, 8, 180f, 360f) }
            color(0xFFFFFF, glow = .85f)
            group { translate(0f, 6.4f, -.3f); rotateX(90f); torus(0f, 0f, 0f, 4.1f, .09f, 28, 5, 180f, 360f) }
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
        blimp = mesh {
            color(0xFF6F8F); ball(0f, 0f, 0f, 1.5f, 1.5f, 3.6f, 14, 10)
            color(0xFFF7E8); ball(0f, 0f, 0f, 1.53f, .5f, 3.63f, 14, 6)
            color(0x4A5682); rbox(0f, -1.7f, 0f, .9f, .6f, 1.9f, .2f, 2)
            color(0xFFD23F); for (side in intArrayOf(-1, 1)) rbox(side * .9f, 0f, -3f, .1f, 1.2f, 1.2f, .04f, 2)
            rbox(0f, .9f, -3f, 1.2f, .1f, 1.2f, .04f, 2)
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
