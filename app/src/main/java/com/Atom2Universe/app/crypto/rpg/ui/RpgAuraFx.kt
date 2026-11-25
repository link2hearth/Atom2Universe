package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgAura
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxVfx

/**
 * Ce qui entoure un monstre à aura, dessiné en code ([PxVfx]) : un effet par butin, qui annonce ce qu'il laisse.
 * - minerai (braise) : un tourbillon de fumée rougeoyante aux pieds, des éclats de roche qui tournent, des braises qui montent ;
 * - poussière d'étoile (bleue) : une ronde d'étoiles à mi-corps, des scintillements, une poussière qui tombe ;
 * - vivres (verte) : une tornade de feuilles, des cœurs et du pollen qui montent ;
 * - belle pièce (dorée) : une ronde de pièces d'or qui tournent sur elles-mêmes, une poussière d'or aux pieds, des paillettes.
 *
 * À dessiner deux fois : [front] faux avant le monstre (ce qui passe derrière lui), vrai après. ([cx], [foot]) : le
 * milieu de ses pieds, en pixels de la couche [s] ; [w] × [h] : sa taille au repos en pixels de la bande (pas de sa couche) ; [k] : pixels
 * de la couche par pixel de la bande. Rien n'est gardé ni créé : tout se relit dans l'horloge [t].
 */
internal object RpgAuraFx {
    fun draw(s: PxScreen, kind: Int, cx: Float, foot: Float, w: Int, h: Int, k: Int, t: Float, front: Boolean) {
        val z = k.toFloat()
        // Serré autour de lui : jamais plus large qu'un monstre ordinaire et un peu, pour ne pas mordre sur l'équipe.
        val ww = minOf(w, MAX_W).toFloat(); val hh = minOf(h, MAX_H).toFloat()
        val rx = (ww * .45f + 2f) * z
        val body = foot - hh * .5f * z
        when (RpgAura.ALL[kind]) {
            RpgAura.ORE -> {
                PxVfx.swirl(s, cx, foot, rx, t, 0x51ED27, EMBER_SMOKE, front, size = .8f * z, rise = 4f, puffs = 8, strength = .75f)
                PxVfx.orbit(s, cx, foot - hh * .3f * z, rx * .9f, 2f * z, t, ROCK, PxVfx.SHARD, 3, front, size = 2f * z, speed = .55f, bob = z)
                if (front) PxVfx.motes(s, cx, foot - 2f * z, ww * .8f * z, hh * z, t, 0x0E9B11, PxVfx.HOT, PxVfx.EMBER, 7, size = 1.5f * z, rise = .9f, sway = 1f)
            }
            RpgAura.DUST -> {
                PxVfx.orbit(s, cx, foot - hh * .55f * z, rx, 3f * z, t, STARRY, PxVfx.STAR, 5, front, size = 2.4f * z, speed = .8f, tilt = .15f)
                if (front) {
                    PxVfx.glints(s, cx, body, ww * 1.05f * z, hh * z, t, 0x2B7E15, STARRY, 4, size = 2.5f * z)
                    PxVfx.motes(s, cx, foot, ww * .9f * z, hh * z, t, 0x6A09E6, STARRY, PxVfx.GLINT, 4, size = 1.2f * z, rise = .7f, sway = 1f, fall = true)
                }
            }
            RpgAura.FOOD -> {
                PxVfx.whirl(s, cx, foot, rx, hh * .9f * z, t, 0x3C6EF3, LEAVES, PxVfx.LEAF, 6, front, size = 2.4f * z, speed = .8f)
                if (front) {
                    PxVfx.motes(s, cx, foot - hh * .3f * z, ww * .6f * z, hh * .9f * z, t, 0x1F83D9, HEARTS, PxVfx.HEART, 2, size = 2.6f * z, rise = .55f, sway = 1.2f)
                    PxVfx.motes(s, cx, foot, ww * .8f * z, hh * z, t, 0x5BE0CD, POLLEN, PxVfx.EMBER, 4, size = 1.5f * z, rise = .7f, sway = 1f)
                }
            }
            RpgAura.LOOT -> {
                PxVfx.swirl(s, cx, foot, rx, t, 0x7137449, GOLD_DUST, front, size = .7f * z, rise = 3f, puffs = 7, strength = .7f)
                PxVfx.orbit(s, cx, foot - hh * .45f * z, rx, 3f * z, t, COINS, PxVfx.COIN, 4, front, size = 2.3f * z, speed = .9f, tilt = -.1f, bob = .7f * z)
                if (front) PxVfx.glints(s, cx, body, ww * 1.05f * z, hh * z, t, 0x5A827999, COINS, 4, size = 2.5f * z, rate = 1.2f)
            }
            RpgAura.NONE -> {}
        }
    }

    /** La taille, en pixels de la bande, au-delà de laquelle l'effet ne grandit plus avec le monstre. */
    private const val MAX_W = 32
    private const val MAX_H = 40

    private fun ramp(vararg rgb: Int): IntArray = IntArray(rgb.size) { rgb[it] or (0xFF shl 24) }

    /** Du sombre au clair (aussi pour le butin qui file vers les compteurs, dans RpgScene) : la fumée d'une forge, la roche, le ciel étoilé, les feuilles, les cœurs, le pollen, l'or. */
    private val EMBER_SMOKE = ramp(0x8A3A22, 0xC4542A, 0xF07A3A, 0xFFB060)
    val ROCK = ramp(0x2A1C18, 0x4E342A, 0x7A5440, 0xA8785A, 0xFFB070)
    val STARRY = ramp(0x1F2A6E, 0x2F4FC4, 0x3F9BFF, 0x9FD8FF, 0xFFFFFF)
    private val LEAVES = ramp(0x19332D, 0x25562E, 0x468232, 0x75A743, 0xD0DA91)
    private val HEARTS = ramp(0x5A1A30, 0xA82850, 0xE8406A, 0xFF8AA8, 0xFFD0DC)
    private val POLLEN = ramp(0x468232, 0x91DB69, 0xCDDF6C, 0xFBFF86)
    private val GOLD_DUST = ramp(0xB4801E, 0xE8B030, 0xFFD860, 0xFFF0A0)
    val COINS = ramp(0x7A4410, 0xC47A10, 0xFFC62E, 0xFFF6B8, 0xFFFFFF)
    /** La viande d'un gigot (l'os, lui, est fixé par PxVfx). */
    val MEAT = ramp(0x3A1A0C, 0x6E3418, 0xB0602C, 0xE09A5A, 0xF6C890)
}
