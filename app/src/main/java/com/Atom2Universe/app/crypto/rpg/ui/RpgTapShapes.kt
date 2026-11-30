package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.random.Random

/**
 * Les formes de l'effet des coups au toucher (29/11/2026, sa demande), toutes dessinées par [PxVfx] : la première,
 * l'éclat, est là dès le départ ; les autres tombent des touchers ([RpgRules.TAP_SHAPE_CHANCE]). Une seule à la fois
 * (sa demande : au choix, pas cumulables). Une forme ponctuelle repart à chaque coup, et grossit pendant une série de
 * touchers. Une forme qui dure ([lasting] : tourbillon, flammes, fumée, poison) reste sur le monstre tant que la série
 * dure et grossit à chaque coup, au lieu de repartir à chaque toucher.
 * La choisie dans `tapShape`, les trouvées en bits dans `tapShapesOwned` : une forme ajoutée va au bout, jamais au milieu.
 * Leurs noms : `rpg_tap_shape_names`, dans le même ordre.
 */
internal object RpgTapShapes {
    const val SPARK = 0
    private const val HEARTS = 1; private const val STARS = 2; private const val SQUARES = 3; private const val TRIANGLES = 4
    private const val DIAMONDS = 5; private const val BUBBLES = 6; private const val MEDLEY = 7
    private const val CONFETTI = 8; private const val FLAMES = 9; private const val FIREBALL = 10; private const val DUST = 11
    private const val SMOKE = 12; private const val WHIRL = 13; private const val SPIRAL = 14; private const val SPARKLES = 15
    private const val BIG_STAR = 16; private const val SIGIL = 17; private const val LIGHTNING = 18; private const val NOVA = 19
    private const val SPLASH = 20; private const val METEOR = 21; private const val FIREWORK = 22; private const val RIPPLES = 23
    private const val WAVE = 24; private const val BONES = 25; private const val SKULLS = 26; private const val CRESCENT = 27
    private const val POISON = 28; private const val LEAVES = 29; private const val SHARDS = 30; private const val EMBERS = 31
    private const val COINS = 32; private const val GLINTS = 33; private const val DRUMSTICKS = 34
    private const val COUNT = 35

    init { check(COUNT == RpgRules.TAP_SHAPES) }

    /** Vrai pour une forme qui dure toute la série et grossit à chaque coup. */
    fun lasting(k: Int): Boolean = k == WHIRL || k == FLAMES || k == SMOKE || k == POISON

    /** Vrai pour une forme posée au bas de la bande plutôt qu'aux pieds du monstre (30/11/2026, sa demande : les flammes flottaient). */
    fun onFloor(k: Int): Boolean = k == FLAMES

    /** Le choix « au hasard » (30/11/2026, sa demande) : une forme trouvée tirée à chaque combat, dans `tapShape`. */
    const val RANDOM = -1

    /** La forme choisie [shape] si elle est trouvée parmi [owned], sinon l'éclat ; au hasard, [rolled] (celle du combat). */
    fun chosen(shape: Int, owned: Long, rolled: Int = SPARK): Int {
        val k = if (shape == RANDOM) rolled else shape
        return if (k in 0 until COUNT && owned and (1L shl k) != 0L) k else SPARK
    }

    /** Une forme tirée au sort parmi les trouvées [owned], autre que [last] quand il y en a d'autres. */
    fun roll(owned: Long, last: Int): Int {
        val found = (0 until COUNT).filter { owned and (1L shl it) != 0L && it != last }
        return if (found.isEmpty()) last.coerceAtLeast(SPARK) else found[Random.nextInt(found.size)]
    }

    /** L'agrandissement après [combo] coups de suite : de 1 au premier à 2,5 au trente et unième. */
    fun grow(combo: Int): Float = 1f + (combo - 1).coerceIn(0, 30) * .05f

    /** La taille d'une forme qui dure, au premier coup de la série. */
    fun base(k: Int): Float = if (k == SMOKE) .55f else .45f

    /**
     * Pose la forme qui dure [k] aux pieds du monstre ([x], [feet]), pour [life] secondes (toute la série : la scène
     * l'arrête quand les touchers cessent). Rend son numéro ([PxVfx.move], [PxVfx.resize], [PxVfx.stop]).
     */
    fun start(vfx: PxVfx, k: Int, x: Float, feet: Float, ramp: IntArray, grow: Float, life: Float = 3600f): Int {
        val sz = base(k) * grow
        return when (k) {
            WHIRL -> vfx.vortex(x, feet, ramp, sz, life)
            FLAMES -> vfx.flame(x, feet, ramp, sz, life)
            SMOKE -> vfx.wisp(x, feet, ramp, sz, life, speed = .8f)
            else -> vfx.poison(x, feet, ramp, sz, life)
        }
    }

    /**
     * La forme ponctuelle [k] d'un coup en ([x], [y]) sur le monstre, dont les pieds sont en ([midX], [feet]), donné
     * depuis le héros en [fromX] ; [combo] : le rang du coup dans la série (plus gros, plus nombreux).
     */
    fun burst(vfx: PxVfx, k: Int, x: Float, y: Float, midX: Float, feet: Float, fromX: Float, ramp: IntArray, combo: Int) {
        val g = grow(combo)
        // Une seule forme par coup, deux en longue série (29/11/2026, sa demande : plus de gerbes), mais plus grosse.
        val many = if (combo >= 12) 2 else 1
        fun bubbles(shape: Int) = vfx.bubbles(x, y, ramp, shape, 1.1f * g, many)
        fun fly(shape: Int) = vfx.collect(x, y, x + 18f, y - 30f, ramp, shape, many, .9f * g)
        when (k) {
            HEARTS -> bubbles(PxVfx.HEART)
            STARS -> bubbles(PxVfx.STAR)
            SQUARES -> bubbles(PxVfx.SQUARE)
            TRIANGLES -> bubbles(PxVfx.TRIANGLE)
            DIAMONDS -> bubbles(PxVfx.DIAMOND)
            BUBBLES -> bubbles(PxVfx.CIRCLE)
            MEDLEY -> bubbles(PxVfx.MIXED)
            CONFETTI -> vfx.confetti(x, y, .5f * g)
            FIREBALL -> vfx.blast(x, y, ramp, .45f * g)
            DUST -> vfx.puff(x, y, ramp, .6f * g)
            SPIRAL -> vfx.spiral(x, y, ramp, .45f * g, turn = if (Random.nextBoolean()) 1 else -1)
            SPARKLES -> vfx.twinkle(x, y, ramp, .7f * g)
            BIG_STAR -> vfx.crit(x, y, ramp, .5f * g, rays = false)
            SIGIL -> vfx.sigil(x, y, ramp, .4f * g)
            // Il tombe du haut de la bande (y = 0) sur le point touché, un peu de biais au hasard (29/11/2026, sa demande).
            LIGHTNING -> vfx.bolt(x + (Random.nextFloat() - .5f) * 60f, 0f, x, y, ramp, .6f * g)
            NOVA -> vfx.nova(x, y, ramp, .45f * g)
            SPLASH -> vfx.splatter(x, y, ramp, .5f * g)
            METEOR -> vfx.meteor(x, feet, ramp, .35f * g)
            FIREWORK -> vfx.firework(x, y - 6f, ramp, .45f * g)
            RIPPLES -> vfx.ripple(midX, feet, ramp, .5f * g)
            WAVE -> vfx.wave(fromX + 10f, y, x, y, ramp, .6f * g)
            BONES -> vfx.bones(x, y, ramp, .5f * g)
            SKULLS -> vfx.skulls(x, y, ramp, .45f * g, (1 + combo / 8).coerceAtMost(5))
            CRESCENT -> vfx.slash(x, y, ramp, .55f * g, Random.nextFloat() * 6.283f, if (Random.nextBoolean()) 1 else -1)
            LEAVES -> fly(PxVfx.LEAF)
            SHARDS -> fly(PxVfx.SHARD)
            EMBERS -> fly(PxVfx.EMBER)
            COINS -> fly(PxVfx.COIN)
            GLINTS -> fly(PxVfx.GLINT)
            DRUMSTICKS -> fly(PxVfx.MEAT)
            else -> vfx.impact(x, y, ramp, .7f * g)
        }
    }
}
