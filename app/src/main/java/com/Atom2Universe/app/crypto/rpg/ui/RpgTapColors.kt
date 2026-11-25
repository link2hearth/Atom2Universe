package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxVfx

/**
 * Les couleurs au choix des coups donnés au toucher (options de la bande) : le joueur en coche autant qu'il veut,
 * et les coups passent de l'une à l'autre, dans l'ordre. La première (null) est la couleur de l'arme du héros.
 * Le choix est gardé en bits dans [com.Atom2Universe.app.crypto.rpg.engine.RpgState.tapColors].
 */
internal object RpgTapColors {
    val RAMPS: List<IntArray?> = listOf(
        null, PxVfx.GOLD, PxRamps.FIRE, PxRamps.RED, PxRamps.ROSE, PxRamps.COPPER, PxRamps.AMBER, PxRamps.JADE,
        PxRamps.GREEN, PxRamps.TEAL, PxRamps.ICE, PxRamps.NAVY, PxRamps.ARCANE, PxRamps.VIOLET, PxRamps.SILVER, PxRamps.TAN,
    )

    /** Les rangs cochés dans [bits] ; l'arme seule si rien n'est coché. */
    fun picked(bits: Long): IntArray = RAMPS.indices.filter { bits and (1L shl it) != 0L }.ifEmpty { listOf(0) }.toIntArray()
}
