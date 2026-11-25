package com.Atom2Universe.app.games.motocross

import com.Atom2Universe.app.games.motocross.MotoTrack.Look

/**
 * Un passage posé à la main, que le générateur enchaîne avec d'autres. Il part du plat et finit
 * sur du plat, sans point de passage au début ni à la fin : c'est le générateur qui les pose.
 *
 * [level] : 1 se roule, 2 demande de doser, 3 demande de la technique ou de l'élan.
 * [technical] : petits obstacles qui se passent au pas (rebords, rondins, caisses). Ils ne sortent
 * que dans le trial, jamais dans la course rapide (voir [MotoEndless]).
 * [build] reçoit une intensité k entre 0 et 1 : à 0 le passage est dans sa version douce,
 * à 1 dans sa version dure. Le robot vérifie les deux bouts (MotoPassagesBench).
 */
internal class MotoPassage(val id: String, val level: Int, val technical: Boolean = false,
                            val build: MotoBuilder.(Float) -> Unit)

internal object MotoPassages {

    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k

    val all: List<MotoPassage> = listOf(
        // ── Niveau 1 : ce qui se roule ─────────────────────────────────────────
        MotoPassage("bumps", 1) { k ->
            bump(9f, lerp(.6f, 1f, k)); flat(3f)
            bump(10f, lerp(.9f, 1.5f, k)); flat(3f)
            bump(9f, lerp(.6f, 1.2f, k))
        },
        MotoPassage("whoops", 1) { k ->
            whoops(lerp(5f, 8f, k).toInt(), 2.8f, lerp(.26f, .36f, k))
        },
        MotoPassage("table", 1) { k ->
            flat(4f); table(8f, lerp(7f, 10f, k), 11f, lerp(1.6f, 2.4f, k))
        },
        MotoPassage("bits", 1, technical = true) { k ->
            log(.13f); flat(5f)
            step(lerp(.12f, .2f, k)); flat(4f)
            log(lerp(.16f, .24f, k)); flat(6f)
            step(lerp(.2f, .3f, k))
        },
        // On décolle à la crête et on retombe dans la descente.
        MotoPassage("crest", 1) { k ->
            ease(16f, lerp(2.4f, 3.4f, k)); flat(3f); ease(20f, -lerp(3.5f, 5f, k))
        },

        // ── Niveau 2 : doser les gaz ───────────────────────────────────────────
        // Double : rouler les deux bosses, ou sauter de l'une à l'autre.
        MotoPassage("double", 2) { k ->
            val h = lerp(1.4f, 2f, k)
            flat(6f); kicker(7f, h); curve(4f, -h, -.9f, 0f); flat(lerp(2f, 4f, k)); ease(4.5f, h); landing(10f, h)
        },
        // Le grand creux : la moto s'écrase au fond puis s'allège en ressortant.
        MotoPassage("dip", 2) { k ->
            val d = lerp(4f, 6.5f, k)
            ease(22f, -d); flat(4f); ease(22f, d + 1.5f); flat(5f); ease(14f, -1.5f)
        },
        // Dos d'âne : bien lancé, on vole de crête en crête.
        MotoPassage("rollers", 2) { k ->
            repeat(lerp(2f, 4f, k).toInt()) { bump(15f, lerp(1.8f, 2.4f, k)) }
        },
        // Pneus à moitié enterrés : garder un filet de gaz.
        MotoPassage("tyres", 2, technical = true) { k ->
            repeat(lerp(3f, 5f, k).toInt()) { tyre(lerp(.26f, .34f, k)); flat(2.7f) }
        },
        // Rampe de planches et caisse : on monte, on roule dessus, on saute de l'autre côté.
        MotoPassage("crate", 2, technical = true) { _ ->
            wedge(2.4f, .8f); flat(2.4f); block(2.2f, .8f); flat(2.2f)
        },
        // Le tuyau : lever l'avant juste avant.
        MotoPassage("pipe", 2, technical = true) { k ->
            log(lerp(.26f, .34f, k), look = Look.PIPE)
        },
        MotoPassage("seesaw", 2, technical = true) { _ ->
            flat(3.2f); seesaw(3.2f, .72f); flat(3.2f)
        },
        // Escalier, puis le saut du haut de la dernière marche.
        MotoPassage("stairs", 2, technical = true) { k ->
            val s = lerp(.2f, .28f, k)
            repeat(3) { step(s); flat(1.8f) }
            flat(2f); step(-3f * s)
        },
        // La montée, puis deux marches d'escalier géantes en descente.
        MotoPassage("climb", 2) { k ->
            val h = lerp(7f, 10f, k)
            ease(34f, h); flat(8f)
            flat(4f); landing(9f, h * .32f); flat(7f); landing(11f, h * .43f); ease(16f, -h * .25f)
        },
        // Le tremplin lance vers la passerelle ; trop court, on continue en bas.
        MotoPassage("deck", 2) { _ ->
            flat(14f); kicker(7f, 1.9f)
            deckCurve(Look.STEEL, 5f, 1.4f, 4f, .5f, .35f, 0f, 30f, 0f, 0f, 0f, 10f, -1.9f, 0f, -.4f)
            curve(4f, -1.9f, -1f, 0f); flat(4f)
            whoops(6, 3f, .3f)
            // Du relief qui roule sous la fin de la passerelle : le passage suivant ne doit pas passer dessous.
            whoops(8, 3f, .3f)
        },

        // ── Niveau 3 : de la technique ou de l'élan ────────────────────────────
        // Le conteneur : une rampe trop courte, il faut lever l'avant pour finir de monter.
        MotoPassage("container", 3, technical = true) { _ ->
            wedge(2.2f, .62f); flat(2.2f); block(5.5f, 1.15f, Look.CONTAINER); flat(5.5f)
        },
        MotoPassage("wall", 3, technical = true) { k ->
            log(lerp(.3f, .36f, k)); flat(7f)
            step(lerp(.42f, .5f, k))
        },
        // Prise d'élan en descente et grand saut par-dessus le ravin.
        MotoPassage("ravine", 3) { k ->
            val h = lerp(2.6f, 3.2f, k)
            ease(24f, -6f); flat(6f); kicker(11f, h)
            curve(5f, -h, -1.2f, 0f); flat(lerp(5f, 7f, k)); ease(6f, 2.2f); landing(16f, 5f)
        },
        // Deuxième étage, plus haut : la nitro y mène tout droit.
        MotoPassage("highDeck", 3) { _ ->
            flat(6f); nitro(1.1f, 4f)
            flat(6f); kicker(8f, 2.4f)
            deckCurve(Look.STEEL, 5f, 1.5f, 5f, .6f, .3f, 0f, 26f, 0f, 0f, 0f, 12f, -2.4f, 0f, -.4f)
            curve(4f, -2.4f, -1.1f, 0f); flat(5f)
            flat(4f); bump(8f, 1f); bump(8f, 1f)
            whoops(7, 3f, .3f)
        },

        // ── Grandes bosses et altitude (course rapide) ─────────────────────────
        // Triple : tremplin, bosse au milieu, réception ; bien lancé on saute les trois d'un coup.
        MotoPassage("triple", 2) { k ->
            val h = lerp(1.5f, 2.1f, k)
            flat(6f); kicker(7f, h); curve(4f, -h, -.9f, 0f); flat(2.5f)
            ease(4f, h); ease(4f, -h); flat(2.5f)
            ease(4.5f, h); landing(10f, h)
        },
        // Marche montante : on saute sur un plateau plus haut, et l'on y reste (on monte).
        MotoPassage("stepUp", 2) { k ->
            val h = lerp(2f, 2.8f, k)
            flat(6f); kicker(8f, 1.8f); curve(3f, -.8f, -.9f, 0f); flat(2f)
            ease(5f, h - 1f); flat(7f)
        },
        // Marche descendante : du bord du plateau, grand vol vers une réception en contrebas (on descend).
        MotoPassage("stepDown", 2) { k ->
            val h = lerp(3f, 4.2f, k)
            flat(5f); kicker(5f, .8f)
            curve(5f, -1.4f, -1.2f, 0f); flat(4f); ease(4f, .6f); landing(16f, h)
        },
        // Longue montée en collines : on gagne de la hauteur sans couper l'élan.
        MotoPassage("ascent", 2) { k ->
            val h = lerp(8f, 12f, k)
            repeat(3) { ease(14f, h / 3f); bump(8f, .8f) }
        },
        // Dos de chameau : deux grandes bosses, on vole de la crête de l'une à la descente de l'autre.
        MotoPassage("camel", 2) { k ->
            val h = lerp(2.6f, 3.6f, k)
            bump(26f, h); bump(26f, h)
        },
        // Vagues qui grandissent : chaque crête lance un peu plus haut.
        MotoPassage("waves", 2) { k ->
            val s = lerp(.8f, 1.15f, k)
            bump(12f, 1f * s); bump(14f, 1.6f * s); bump(16f, 2.2f * s); bump(18f, 2.8f * s)
        },
        // Escalier de tables : chaque saut pose la moto sur un plateau plus haut, puis la grande descente.
        MotoPassage("tablesUp", 3) { k ->
            val h = lerp(1.5f, 1.9f, k)
            flat(6f)
            repeat(3) { kicker(7f, h); flat(7f) }
            flat(3f)
        },
        // Tremplin de saut à ski : longue descente, petit bord, et un vol qui suit toute la pente.
        MotoPassage("skiJump", 3) { k ->
            ease(30f, -6f); flat(4f); kicker(6f, 1.2f)
            curve(4f, -1.2f, -1f, 0f); landing(lerp(24f, 32f, k), lerp(8f, 12f, k))
        },
        // Le sommet : une longue montée, et du haut on saute dans toute la descente.
        MotoPassage("summit", 3) { k ->
            val h = lerp(10f, 15f, k)
            ease(40f, h); flat(6f); kicker(6f, 1.2f)
            curve(4f, -1.2f, -1f, 0f); landing(lerp(30f, 40f, k), h)
        },

        // Demi-lune : la rampe se relève presque à la verticale et envoie la moto très haut ;
        // on retombe sur une passerelle incurvée qui passe par-dessus le vide et redescend au sol.
        MotoPassage("skyRamp", 3) { k ->
            val r = lerp(4.2f, 4.8f, k)
            flat(24f)
            val base = y
            quarter(r, 70f)
            val lip = y - base
            step(-lip)
            deckCurve(Look.STEEL, 5f, lip + 7.5f, 6f, -1f, 0f, -.35f, 16f, -(lip + 6.5f), -.6f, 0f)
            ease(14f, -2f); flat(14f)
        },

        // Looping ouvert : la tête en bas au sommet, on ressort plus haut sur une passerelle qui
        // repasse au-dessus de l'entrée, puis on redescend.
        MotoPassage("openLoop", 3) { k ->
            flat(4f); ease(22f, -4f); flat(10f)
            val len = openLoop(6f, lerp(.4f, 1.2f, k), 2.4f, 4f, 3f, 6f, 16f)
            flat(len + 2f)
            ease(16f, 4f)
        },

        // Looping ouvert, puis la passerelle finit en tremplin : grand vol vers la descente d'en face.
        MotoPassage("loopJump", 3) { k ->
            flat(24f)
            val len = openLoop(6f, .8f, 2.4f, 4f, 3f, lerp(3f, 5f, k), 0f, kick = 1.2f)
            flat(len + 4f)
            ease(8f, 3f); landing(22f, 3f)
        },

        // ── Trial : nouveaux obstacles ─────────────────────────────────────────
        // Pierrier : des cailloux de tailles mêlées, à passer sans s'arrêter.
        MotoPassage("rocks", 2, technical = true) { k ->
            val s = lerp(.8f, 1.1f, k)
            for ((r, gap) in listOf(.2f to 1.7f, .28f to 1.4f, .18f to 1.9f, .3f to 1.6f, .22f to 1.5f)) {
                boulder(r * s); flat(gap)
            }
        },
        // Rondins de plus en plus gros.
        MotoPassage("logs", 1, technical = true) { k ->
            log(.15f); flat(3.2f); log(lerp(.2f, .24f, k)); flat(3.2f); log(lerp(.26f, .32f, k))
        },
        // Le saut d'un talus : on monte en douceur et la terre s'arrête net.
        MotoPassage("dropOff", 2, technical = true) { k ->
            val h = lerp(1f, 1.6f, k)
            ease(10f, h); flat(3f); step(-h); flat(2f)
        },
        // Tas de rondins : deux au sol, un par-dessus.
        MotoPassage("logPile", 3, technical = true) { _ ->
            log(.24f); flat(.46f); log(.24f); disc(.24f, -.23f, .12f + .42f, Look.LOG); flat(2f)
        },
        // Caisses en escalier, puis le saut du haut de la pile.
        MotoPassage("crateSteps", 3, technical = true) { k ->
            val s = lerp(.3f, .36f, k)
            block(4.8f, s); flat(1.6f)
            block(3.2f, s, up = s); flat(1.6f)
            block(1.6f, s, up = 2f * s); flat(1.6f)
            flat(2f)
        },
        // Deux caisses et un trou entre elles : passer d'un bond sans y laisser la roue avant.
        MotoPassage("gap", 3, technical = true) { k ->
            wedge(2.2f, .7f); flat(2.2f); block(2.6f, .7f); flat(2.6f)
            flat(lerp(.8f, 1.1f, k)); block(2.6f, .7f); flat(2.6f); flat(2f)
        },
        // Deux bascules à la suite.
        MotoPassage("seesaws", 3, technical = true) { _ ->
            flat(3.2f); seesaw(3.2f, .72f); flat(3.2f)
            flat(3.4f); seesaw(3.2f, .72f); flat(3.2f)
        },
        // Montée à corniches : une pente coupée de petits rebords.
        MotoPassage("ledges", 3, technical = true) { k ->
            val s = lerp(.16f, .22f, k)
            repeat(4) { line(2.2f, .42f); step(s) }
            flat(3f); landing(7f, 4f * (.42f + s))
        },
        // Pile de pneus : deux au sol, un par-dessus.
        MotoPassage("tyreStack", 3, technical = true) { _ ->
            tyre(.26f); flat(.54f); tyre(.26f); disc(.26f, -.27f, .026f + .46f, Look.TYRE); flat(2f)
        },
        // Un petit rondin devant un gros : la roue avant prend appui sur le petit.
        MotoPassage("logPair", 2, technical = true) { k ->
            log(.18f); flat(.5f); log(lerp(.3f, .36f, k)); flat(4f)
        },
        // Dalle de béton inclinée, puis la marche pour en redescendre.
        MotoPassage("slab", 2, technical = true) { k ->
            val h = lerp(1f, 1.4f, k)
            shape(Look.CONCRETE, 0f, 0f, 3f, h, 3f, 0f)
            flat(5f)
        },
        // Deux tuyaux plus rapprochés que les roues : il faut un tempo.
        MotoPassage("doublePipe", 3, technical = true) { _ ->
            log(.3f, look = Look.PIPE); flat(1.5f); log(.3f, look = Look.PIPE); flat(4f)
        },
        // Un pneu de tracteur géant.
        MotoPassage("bigTyre", 3, technical = true) { k ->
            tyre(lerp(.48f, .56f, k)); flat(4f)
        },
        // Un conteneur, une caisse posée dessus : de l'altitude au pas.
        MotoPassage("containers", 3, technical = true) { _ ->
            wedge(2.2f, .62f); flat(2.2f); block(4f, 1.15f, Look.CONTAINER); flat(1.7f)
            block(2.3f, .55f, up = 1.15f); flat(2.3f)
            wedge(3f, -1.7f); flat(3f); flat(2f)
        },
        // Rochers en marches irrégulières.
        MotoPassage("rockSteps", 3, technical = true) { k ->
            val s = lerp(.85f, 1.1f, k)
            shape(Look.ROCK, 0f, 0f, 0f, .38f * s, 1.3f, .46f * s, 2f, .42f * s, 2f, 0f)
            flat(2f)
            shape(Look.ROCK, 0f, 0f, 0f, .78f * s, 1.1f, .84f * s, 1.8f, .62f * s, 2.8f, 0f)
            flat(2.8f); flat(2f)
        },
    )
}
