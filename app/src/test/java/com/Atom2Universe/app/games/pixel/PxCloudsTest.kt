package com.Atom2Universe.app.games.pixel

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Garde-fou des nuages calculés ([PxClouds]) : la portée annoncée de chaque nuage borne bien son image (sinon il serait
 * coupé net en entrant dans l'écran), et ne dépasse jamais la marge de la boucle du ciel (sinon un grand nuage qui sort
 * à gauche disparaîtrait d'un coup en revenant à droite).
 */
class PxCloudsTest {
    @Test fun porteeBorneLImage() {
        for (kind in 0 until PxClouds.KINDS) for (seed in 1..12) {
            val (reach, over) = PxClouds(kind * 1000 + seed).probe(kind, 3).let { it[0] to it[1] }
            assertTrue("genre $kind, tirage $seed : image au-delà de sa portée de $over pixels", over <= 0f)
            assertTrue("genre $kind, tirage $seed : portée $reach > marge ${PxClouds.MARGIN}", reach <= PxClouds.MARGIN)
        }
    }
}
