package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxScreen

/**
 * La jonction entre deux décors de la bande, quand le nouveau arrive par la droite : à gauche de la colonne [cut]
 * l'ancien, à droite le nouveau, et entre les deux une trame ordonnée (Bayer 4 × 4) sur `seam` pixels de chaque
 * côté, où le nouveau gagne peu à peu. Rien d'Android ici.
 */
internal object RpgSeam {
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    /** Vrai si le pixel ([x], [y]) de la bande montre le nouveau décor. */
    fun takesNew(x: Int, y: Int, cut: Int, seam: Int): Boolean {
        val d = x - (cut - seam)
        if (d < 0) return false
        if (d >= 2 * seam) return true
        return BAYER[(y and 3) * 4 + (x and 3)] < d * 16 / (2 * seam)
    }

    /**
     * Pose la bande du nouveau décor [m] sur la bande [s] là où elle l'emporte. Les couches de chacun sous la bande
     * ([RpgDeck]) se partagent l'écran à la colonne [cut] (voir [RpgScene.deckCut]).
     */
    fun join(s: PxScreen, m: PxScreen, cut: Int, seam: Int) {
        val w = s.w; val h = s.h
        val x0 = (cut - seam).coerceAtLeast(0)
        if (x0 >= w) return
        for (y in 0 until h) {
            val row = y * w
            for (x in x0 until w) if (takesNew(x, y, cut, seam)) s.buf[row + x] = m.buf[row + x]
        }
    }
}
