package com.Atom2Universe.app.games.motocross

import com.Atom2Universe.app.games.motocross.MotoTrack.Look

/**
 * Les pistes, posées à la main. Chaque fonction se lit de gauche à droite, comme la piste.
 *
 * Règles suivies (voir MOTOCROSS_RECHERCHE.md) : une piste garde un seul genre et une seule
 * difficulté ; toute réception est en descente ; un point de passage suit chaque passage dur,
 * sur du plat ; il existe toujours une ligne basse, sans nitro. Le robot (MotoRobotBench) doit
 * finir chaque piste, et repartir de chaque point de passage.
 */
internal object MotoTracks {

    /** Piste fluide : garder l'élan, décoller sur les crêtes, retomber dans les descentes. */
    fun hills(): MotoTrack = MotoBuilder().run {
        flat(8f)
        bump(9f, .8f); flat(3f)
        bump(10f, 1.2f); flat(4f)
        // Première butte : on décolle à la crête et on retombe dans la descente.
        ease(16f, 3f); flat(3f); ease(20f, -4.5f)
        flat(12f); checkpoint(4f)
        whoops(7, 2.8f, .32f); flat(10f)
        table(8f, 9f, 11f, 2f); flat(12f); checkpoint(4f)
        // Double : rouler les deux bosses, ou sauter de l'une à l'autre.
        kicker(7f, 1.7f); curve(4f, -1.7f, -.9f, 0f); flat(3f); ease(4.5f, 1.7f); landing(10f, 1.7f)
        flat(8f)
        // Le grand creux : la moto s'écrase au fond puis s'allège en ressortant.
        ease(22f, -6f); flat(4f); ease(22f, 7.5f); flat(5f); ease(14f, -1.5f)
        flat(12f); checkpoint(4f)
        // Trois dos d'âne : bien lancé, on vole de crête en crête.
        bump(15f, 2.2f); bump(15f, 2.2f); bump(15f, 2.2f); flat(10f)
        tyre(.45f, 4f)
        whoops(5, 3f, .38f); flat(12f); checkpoint(4f)
        // La montée, puis deux marches d'escalier géantes en descente.
        ease(34f, 10f); flat(8f); checkpoint(3f)
        flat(4f); landing(9f, 3.2f); flat(7f); landing(11f, 4.3f); ease(16f, -2.5f); flat(12f)
        // Saut vers le plateau : court, on roule le creux et on grimpe le talus.
        kicker(7f, 1.8f); curve(3.5f, -1.8f, -1f, 0f); flat(1.5f); curve(5f, 3f, 0f, .15f); flat(14f); checkpoint(4f)
        table(9f, 10f, 12f, 2.4f); flat(8f)
        whoops(6, 2.7f, .3f); flat(8f)
        // Final : prise d'élan en descente et grand saut par-dessus le ravin.
        ease(24f, -6f); flat(6f); kicker(11f, 3.2f)
        curve(5f, -3.2f, -1.2f, 0f); flat(7f); ease(6f, 2.2f); landing(16f, 5f)
        flat(16f)
        build()
    }

    /**
     * Piste technique : au pas, un obstacle après l'autre. Elle commence par ce qui se roule,
     * puis demande de lever l'avant, puis de faire monter l'arrière.
     */
    fun yard(): MotoTrack = MotoBuilder().run {
        flat(6f)
        // Ce qui se roule sans y penser.
        log(.13f); flat(5f)
        step(.16f); flat(4f)
        log(.2f); flat(6f)
        step(.28f); flat(6f); checkpoint(2f)
        // Rampe de planches et caisses : on monte, on roule dessus, on saute de l'autre côté.
        wedge(2.4f, .8f); flat(2.4f); block(2.2f, .8f); flat(2.2f)
        flat(7f); checkpoint(2f)
        // Pneus à moitié enterrés : garder un filet de gaz.
        tyre(.3f); flat(2.7f); tyre(.3f); flat(2.7f); tyre(.3f); flat(7f); checkpoint(2f)
        // Le tuyau : lever l'avant juste avant.
        log(.3f, look = Look.PIPE); flat(7f); checkpoint(2f)
        // Bascule.
        flat(3.2f); seesaw(3.2f, .72f); flat(3.2f)
        flat(6f); checkpoint(2f)
        // Escalier, puis le saut du haut de la dernière marche.
        repeat(3) { step(.26f); flat(1.8f) }
        flat(2f); step(-.78f); flat(8f); checkpoint(2f)
        // Deux tonneaux qui traînent : ils roulent quand on les pousse.
        barrel(.28f); flat(2.5f); barrel(.28f); flat(7f)
        // Le conteneur : une rampe trop courte, il faut lever l'avant pour finir de monter.
        wedge(2.2f, .62f); flat(2.2f); block(5.5f, 1.15f, Look.CONTAINER); flat(5.5f)
        flat(8f); checkpoint(2f)
        log(.34f); flat(7f)
        // Le mur de fin.
        step(.5f); flat(8f)
        build()
    }

    /** Deux étages, de la nitro et un looping : la route du haut est la plus rapide. */
    fun doubleDeck(): MotoTrack = MotoBuilder().run {
        flat(10f); nitro(1.1f, 2f)
        flat(12f)
        // Le tremplin lance vers la passerelle ; trop court, on continue en bas.
        kicker(7f, 1.9f)
        deckCurve(Look.STEEL, 5f, 1.4f, 4f, .5f, .35f, 0f, 30f, 0f, 0f, 0f, 10f, -1.9f, 0f, -.4f)
        curve(4f, -1.9f, -1f, 0f); flat(4f)
        whoops(6, 3f, .3f); flat(12f)
        nitro(4.6f, 20f); nitro(4.6f, 10f)
        flat(22f); checkpoint(4f)
        // Le looping ouvert : la tête en bas au sommet, sortie en hauteur par-dessus l'entrée.
        flat(16f); val len = openLoop(6f, .6f, 2.4f, 4f, 3f, 5f, 14f); flat(len + 2f); checkpoint(4f)
        table(8f, 8f, 10f, 2f); flat(10f)
        // Deuxième étage, plus haut : la nitro y mène tout droit.
        nitro(1.1f, 4f)
        kicker(8f, 2.4f)
        deckCurve(Look.STEEL, 5f, 1.5f, 5f, .6f, .3f, 0f, 26f, 0f, 0f, 0f, 12f, -2.4f, 0f, -.4f)
        curve(4f, -2.4f, -1.1f, 0f); flat(5f)
        tyre(.45f); flat(6f); bump(8f, 1f); bump(8f, 1f); flat(10f)
        nitro(5.3f, 22f)
        flat(14f); checkpoint(5f)
        ease(18f, -4f); flat(5f); kicker(10f, 3f); curve(5f, -3f, -1.2f, 0f); flat(6f); ease(6f, 2f); landing(15f, 4.5f)
        flat(16f)
        build()
    }

    val all: List<() -> MotoTrack> = listOf(::hills, ::yard, ::doubleDeck)
}
