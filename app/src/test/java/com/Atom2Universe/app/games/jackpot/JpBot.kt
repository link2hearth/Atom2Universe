package com.Atom2Universe.app.games.jackpot

/**
 * Un joueur automatique, à trois niveaux :
 *  - 0, le distrait : lanceur au milieu, cadence moyenne, il ne vise rien ;
 *  - 1, le joueur ordinaire : il vise le clou doré qui vaut le plus pour l'effort qu'il demande ;
 *  - 2, le bon joueur : il va aussi chercher les clous bonus, joue plus vite et touche les bumpers chargés.
 * [period] est son temps de réaction.
 */
class JpBot(private val skill: Int, private val period: Float = .25f) {
    private var wait = 0f

    fun act(w: JpWorld, dt: Float) {
        wait -= dt
        if (wait > 0f) return
        wait = period
        w.tick = when (skill) { 0 -> 1f; 1 -> .6f; else -> .4f }
        if (skill == 0) return
        if (skill >= 2) for (i in w.bumpX.indices) if (w.bumpReady(i)) { w.tapBumper(w.bumpX[i], w.bumpY[i]); break }
        // La meilleure cible : ce qu'elle rapporte, rapporté à sa profondeur (plus c'est bas, moins la visée est sûre).
        var best = -1; var bestWorth = 0f
        for (id in 0 until w.pegCount) {
            val kind = w.pegKind[id]
            if (kind == Jp.K_NONE) continue
            val value = if (kind == Jp.K_GOLD) w.pegPower[id] * 3f else if (skill >= 2) 2f else 0f
            val worth = value / (1f + (w.pegCy[id] - Jp.PEG_TOP) / 150f)
            if (worth > bestWorth) { bestWorth = worth; best = id }
        }
        if (best >= 0) w.aim(0, w.pegX[best])
    }
}
