package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxVfx

/**
 * Les couleurs des coups donnés au toucher (options de la bande) : le joueur coche autant de couleurs trouvées qu'il
 * veut, et les coups passent de l'une à l'autre, dans l'ordre. La première, le blanc, est là dès le départ ; les autres
 * tombent des touchers ([RpgRules.TAP_COLOR_CHANCE]). La deuxième (null) est la couleur de l'arme du héros.
 * Les cochées sont gardées en bits dans [com.Atom2Universe.app.crypto.rpg.engine.RpgState.tapColors], les trouvées
 * dans `tapOwned`.
 */
internal object RpgTapColors {
    private val WHITE = intArrayOf(0x5a6475, 0x8b93a6, 0xb9c0cc, 0xdde1e8, 0xffffff, 0xffffff).map { it or (0xFF shl 24) }.toIntArray()

    val RAMPS: List<IntArray?> = listOf(
        WHITE, null, PxVfx.GOLD, PxRamps.FIRE, PxRamps.RED, PxRamps.ROSE, PxRamps.COPPER, PxRamps.AMBER, PxRamps.JADE,
        PxRamps.GREEN, PxRamps.TEAL, PxRamps.ICE, PxRamps.NAVY, PxRamps.ARCANE, PxRamps.VIOLET, PxRamps.TAN,
    )

    init { check(RAMPS.size == RpgRules.TAP_COLORS) }

    /** Les rangs cochés dans [bits] parmi les trouvés [owned] ; le blanc seul si rien n'est coché. */
    fun picked(bits: Long, owned: Long): IntArray =
        RAMPS.indices.filter { (bits and owned) and (1L shl it) != 0L }.ifEmpty { listOf(0) }.toIntArray()
}
