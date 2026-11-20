package com.Atom2Universe.app.games.jackpot

/**
 * Le plan du plateau : où sont les clous, lesquels bougent, où sont les bumpers. Il se lit de haut
 * en bas, comme la bille le traverse :
 *  - deux rangs clairsemés, qui laissent la visée décider ;
 *  - trois bumpers en triangle, entourés de clous en arc ;
 *  - deux moulins qui tournent en sens contraire, de part et d'autre d'un losange ;
 *  - un rang de clous qui glisse d'un bord à l'autre ;
 *  - sur un écran haut, un deuxième étage de bumpers et un rang qui glisse à contretemps ;
 *  - enfin des rangs réguliers, en quinconce, qui répartissent les billes au-dessus des rouleaux.
 *
 * Tout est symétrique : ce qui est posé à gauche l'est aussi à droite.
 */
class JpPlan(holesTop: Int) {
    val x = ArrayList<Float>()
    val y = ArrayList<Float>()
    val mode = ArrayList<Int>()
    /** Demi-course d'un clou qui glisse, ou rayon de celui qui tourne. */
    val amp = ArrayList<Float>()
    /** Vitesse, en radians par seconde ; le signe donne le sens. */
    val speed = ArrayList<Float>()
    val phase = ArrayList<Float>()
    val bx = ArrayList<Float>()
    val by = ArrayList<Float>()
    val rails = ArrayList<Float>()

    private fun add(px: Float, py: Float, m: Int, a: Float, s: Float, p: Float) { x.add(px); y.add(py); mode.add(m); amp.add(a); speed.add(s); phase.add(p) }
    private fun peg(px: Float, py: Float) = add(px, py, FIXED, 0f, 0f, 0f)
    /** Un clou et son reflet de l'autre côté. */
    private fun pair(px: Float, py: Float) { peg(px, py); peg(Jp.W - px, py) }
    private fun bumper(px: Float, py: Float) { bx.add(px); by.add(py) }

    /** Un rang de huit clous qui va et vient ensemble. */
    private fun slider(py: Float, s: Float, p: Float) {
        rails.add(py)
        for (k in 0 until 8) add(30f + k * 43f, py, SLIDE, 14f, s, p)
    }

    /** Un moulin : un moyeu fixe et quatre clous qui tournent autour. */
    private fun mill(cx: Float, cy: Float, s: Float) {
        peg(cx, cy)
        for (k in 0 until 4) add(cx, cy, ORBIT, 15f, s, k * 1.5707964f)
    }

    init {
        val end = holesTop - 14f
        var top = Jp.PEG_TOP
        // L'entrée : deux rangs clairsemés.
        for (k in 0..10) peg(20f + k * 32f, top)
        for (k in 0..9) peg(36f + k * 32f, top + 26f)
        // Les bumpers.
        top += 62f
        bumper(90f, top + 8f); bumper(Jp.W - 90f, top + 8f); bumper(Jp.W / 2f, top + 30f)
        pair(14f, top); pair(30f, top + 20f); pair(14f, top + 40f)
        pair(135f, top - 2f); peg(Jp.W / 2f, top - 8f)
        pair(66f, top + 34f); pair(90f, top + 40f); pair(114f, top + 34f)
        pair(146f, top + 44f)
        // Les moulins.
        top += 78f
        mill(108f, top + 4f, 1.6f); mill(Jp.W - 108f, top + 4f, -1.6f)
        peg(Jp.W / 2f, top - 6f); pair(168f, top + 8f); peg(Jp.W / 2f, top + 22f)
        pair(14f, top - 8f); pair(38f, top + 6f); pair(14f, top + 20f)
        pair(60f, top + 28f); pair(144f, top + 28f)
        // Le rang qui glisse.
        top += 50f
        slider(top, 1.3f, 0f)
        top += 26f
        // Sur un écran haut : un deuxième étage, à contretemps.
        while (end - top > 190f) {
            bumper(126f, top + 14f); bumper(Jp.W - 126f, top + 14f)
            pair(36f, top + 8f); peg(Jp.W / 2f, top + 2f); pair(72f, top + 34f); peg(Jp.W / 2f, top + 34f)
            pair(14f, top + 28f)
            slider(top + 60f, -1.1f, 1.5f)
            top += 86f
        }
        // La sortie : des rangs réguliers en quinconce.
        var row = 0
        while (top <= end) {
            val even = row and 1 == 0
            for (k in 0 until if (even) 15 else 14) peg((if (even) 12f else 24f) + k * Jp.PEG_DX, top)
            top += Jp.PEG_DY; row++
        }
    }

    companion object {
        const val FIXED = 0
        const val SLIDE = 1
        const val ORBIT = 2
    }
}
