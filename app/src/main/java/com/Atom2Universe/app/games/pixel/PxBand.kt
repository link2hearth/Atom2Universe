package com.Atom2Universe.app.games.pixel

/**
 * Une bande de décor calculée, qui ne se répète jamais : les montagnes ([PxMountains]), les collines de sable
 * ([PxHills]). Elle se pose tuile après tuile, [PxMountains.TILE] colonnes chacune.
 */
interface PxBand {
    /** La tuile [i] ; null tant qu'elle se calcule en fond, sauf si [wait] (les aperçus). */
    fun tile(i: Int, wait: Boolean = false): PxMountains.Tile?

    /** Les réglages d'une bande : ils servent aussi de clé pour ne la calculer qu'une fois. */
    interface Spec {
        /** Sa finesse ([grain] pixels de sa couche par pixel de la bande) et sa hauteur, en pixels de sa couche. */
        val grain: Int
        val height: Int
        fun build(): PxBand
    }

    companion object {
        /**
         * Le tirage de ce lancement de l'appli (01/12/2026, sa demande : que les collines, montagnes et nuages changent
         * à chaque redémarrage et d'un joueur à l'autre) : mêlé aux graines des réglages. Pendant une même partie, tout
         * reste stable (le même relief quand on revient sur un décor).
         */
        val RUN: Int = java.util.SplittableRandom().nextInt()
    }
}
