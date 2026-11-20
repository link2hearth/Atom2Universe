package com.Atom2Universe.app.games.jackpot

/**
 * Un joueur automatique, à trois niveaux :
 *  - 0, le distrait : lanceur au milieu, cadence moyenne, tire sans rien bloquer et encaisse le moindre gain ;
 *  - 1, le joueur ordinaire : suit le clou doré, bloque les colonnes qui servent, encaisse dès que ça vaut le coup ;
 *  - 2, le bon joueur : va aussi chercher les clous bonus, attend un plus gros gain, et gonfle les
 *    colonnes gagnantes avant d'encaisser quand il n'a plus de tirage.
 * [period] est son temps de réaction.
 */
class JpBot(private val skill: Int, private val period: Float = .25f) {
    private var wait = 0f
    private var pumpT = 0f

    fun act(w: JpWorld, dt: Float) {
        wait -= dt
        if (wait > 0f) return
        wait = period
        aim(w)
        if (w.slot != JpWorld.Slot.REST) return
        if (skill == 0) { if (w.canCash && w.potential > 0) w.cash() else if (w.canPull) w.pull() else if (w.canCash) w.cash(); return }
        if (!w.spent) {
            val keep = choose(w)
            for (c in 0 until Jp.COLS) if (keep[c] != w.locked[c]) w.toggleLock(c)
        }
        val goal = if (skill >= 2) 30 else 12
        when {
            // À court de billes : reprendre celles qui sont de côté.
            w.canCash && w.stock < 10 && w.refund > 0 -> { pumpT = 0f; w.cash() }
            w.canCash && w.potential >= goal -> { pumpT = 0f; w.cash() }
            w.canPull -> { pumpT = 0f; w.pull() }
            w.canCash -> {
                // Plus de tirage : le bon joueur gonfle un peu ses colonnes avant d'encaisser.
                pumpT += period
                if (skill < 2 || pumpT > 4f || w.stock < 20) { pumpT = 0f; w.cash() }
            }
        }
    }

    private fun aim(w: JpWorld) {
        w.tick = when (skill) { 0 -> 1f; 1 -> .6f; else -> .4f }
        if (skill == 0) return
        var x = -1f
        // En attente d'encaisser sans tirage : viser une colonne qui gagne.
        if (skill >= 2 && w.canCash && !w.canPull) {
            for (c in 0 until Jp.COLS) for (r in 0 until Jp.ROWS) if (w.winCell[c * Jp.ROWS + r] && w.mult[c] < 6 && x < 0f) x = c * Jp.COLW + Jp.COLW / 2f
        }
        if (x < 0f) {
            // Sinon le clou doré ; le bon joueur lui préfère un bonus plus haut que lui.
            var best = w.goldId
            if (skill >= 2) for (id in w.pegKind.indices) {
                if (w.pegKind[id] <= Jp.K_GOLD) continue
                if (best < 0 || w.pegCy[id] < w.pegCy[best] - 60f) best = id
            }
            if (best >= 0) x = w.pegX[best]
        }
        if (x < 0f) return
        for (i in 0 until w.droppers.size) w.aim(i, x)
    }

    /** Les colonnes à garder : celles du meilleur début de suite, sur la ligne et pour le symbole qui promettent le plus. */
    private fun choose(w: JpWorld): BooleanArray {
        val best = BooleanArray(Jp.COLS); var score = 0
        for (line in Jp.LINES) for (s in Jp.VALUES.indices) {
            var n = 0
            for (c in 0 until Jp.COLS) if (w.symbolAt(c, line[c]) == s) n++
            if (n < 2) continue
            val sc = n * n * Jp.VALUES[s]
            if (sc > score) { score = sc; for (c in 0 until Jp.COLS) best[c] = w.symbolAt(c, line[c]) == s }
        }
        return best
    }
}
