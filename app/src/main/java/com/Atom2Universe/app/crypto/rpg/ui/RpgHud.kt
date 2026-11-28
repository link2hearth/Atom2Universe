package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxSprite

/**
 * La couche de l'interface de la bande (24/11/2026) : les icônes des packs (boutons, crâne du boss, ressources), les
 * compteurs et l'étage, posés à la finesse de l'écran par-dessus tout le reste ([RpgBandView]). Chaque
 * dessin y est agrandi d'un facteur entier, en pixels de l'écran : ses points restent nets, bien plus fins que ceux de
 * la bande. [RpgScene] la remplit à chaque image, en pixels de l'écran.
 */
class RpgHud {
    /** Pixels de l'écran par pixel de la bande (donné par [RpgBandView]). */
    var px = 6
    var count = 0
        private set
    val sprites = arrayOfNulls<PxSprite>(CAP)
    val xs = IntArray(CAP)
    val ys = IntArray(CAP)
    /**
     * Le facteur d'agrandissement de chaque dessin : un point du dessin fait [ks] pixels de l'écran de côté. Entier
     * pour ce qui reste en place (net) ; un butin qui grandit ou rapetisse en vol passe par toutes les tailles.
     */
    val ks = FloatArray(CAP)

    fun clear() { count = 0 }

    /** Pose [sp] agrandi [k] fois, son coin haut gauche en ([x], [y]) pixels de l'écran. */
    fun put(sp: PxSprite, x: Int, y: Int, k: Float) {
        if (count >= CAP || k <= 0f) return
        sprites[count] = sp; xs[count] = x; ys[count] = y; ks[count] = k
        count++
    }

    fun put(sp: PxSprite, x: Int, y: Int, k: Int) = put(sp, x, y, k.toFloat())

    /** Pose [sp] agrandi [k] fois, centré sur ([cx], [cy]) pixels de l'écran. */
    fun center(sp: PxSprite, cx: Int, cy: Int, k: Float) =
        put(sp, cx - Math.round(sp.w * k / 2f), cy - Math.round(sp.h * k / 2f), k)

    fun center(sp: PxSprite, cx: Int, cy: Int, k: Int) = center(sp, cx, cy, k.toFloat())

    companion object {
        /** Les icônes, le butin qui tombe et les chiffres qui jaillissent (jusqu'à 28 à la fois). */
        const val CAP = 96

        /** Le facteur entier qui donne à [sp] la taille la plus proche de [target] pixels de l'écran (au moins 1). */
        fun fit(sp: PxSprite, target: Int): Int = maxOf(1, Math.round(target.toFloat() / maxOf(sp.w, sp.h)))
    }
}
