package com.Atom2Universe.app.games.survivor

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Créatures et décors des thèmes Forteresse, Jungle, Carnaval sucré et Néant. */
object SvFoesB {

    // ── Petits outils d'animation (calcul pur, rien n'est gardé d'une image à l'autre) ──────────

    /** Deux pattes [i] et [j] qui alternent : celle qui avance se lève. */
    private fun legs(p: SvPen, i: Int, j: Int, w: Float, amp: Float) {
        p.move(i, w * amp, -max(0f, w) * amp)
        p.move(j, -w * amp, -max(0f, -w) * amp)
    }

    /** Décale d'un coup les morceaux [from] à [to]. */
    private fun group(p: SvPen, from: Int, to: Int, x: Float, y: Float) {
        var k = from
        while (k <= to) { p.move(k, x, y); k++ }
    }

    /** Tremblement rapide, d'amplitude [amp]. */
    private fun shake(a: SvPose, amp: Float): Float = sin(a.t * 71f + a.seed) * amp

    /** Vrai une demi-période sur deux : clignotement à [hz] radians par seconde. */
    private fun flash(a: SvPose, hz: Float): Boolean = sin(a.t * hz) > 0f

    /** Sursaut commun après un coup : recul vers l'arrière. */
    private fun recoil(p: SvPen, a: SvPose, amp: Float) {
        if (a.hurt > 0f) p.shift(-a.hurt * amp + shake(a, a.hurt * .6f), -a.hurt * .5f)
    }

    val looks: List<SvLook> = listOf(

        // ══ Forteresse ════════════════════════════════════════════════════════════════════

        // Écuyer : casque trop grand qui ballotte, petite épée qui se balance.
        look("squire", 5f, "keep_squire_leg@-1,4", "keep_squire_leg@2,4", "keep_squire_body@0,0", "keep_squire_helm@0,-5", "keep_squire_sword@5,-1") { p, a ->
            val w = a.walk(9f)
            legs(p, 0, 1, w, 1.2f)
            group(p, 2, 4, 0f, -abs(w) * .8f + a.bob(1.5f, .4f))
            p.move(3, 0f, -abs(a.walk(4.5f)) * .6f - a.hurt * 2f)   // le casque cogne
            p.move(4, a.strike * 2f, w * .8f)
            recoil(p, a, 2f)
        },

        // Lancier : baisse la lance, se ramasse et tremble, puis fonce penché.
        look("lancer", 7f, "keep_lancer_leg@-2,6", "keep_lancer_leg@2,6", "keep_lancer_body@0,1", "keep_lancer_head@0,-6", "keep_lancer_lance_up@5,-3", "keep_lancer_lance_down@9,1") { p, a ->
            val c = a.windup; val r = a.strike
            if (c > .3f || r > 0f) p.hide(4) else p.hide(5)
            val w = a.walk(if (r > 0f) 6f else 10f)
            legs(p, 0, 1, w, 1.3f)
            val y = -abs(w) * .7f + c * 2f + a.bob(1.2f, .4f)
            group(p, 2, 5, r * 1.5f + shake(a, c), y)
            p.move(3, c + r * 1.5f, c * .5f)
            if (c > .3f && flash(a, 20f + c * 30f)) p.dot(17f, 1f + y, 'b')
            recoil(p, a, 2f)
        },

        // Archer : bande l'arc en reculant, la flèche apparaît, recul au tir.
        look("archer", 6f, "keep_archer_leg@-2,6", "keep_archer_leg@1,6", "keep_archer_body@0,0", "keep_archer_bow@6,1", "keep_archer_bow_drawn@5,1", "keep_archer_arrow@5,1") { p, a ->
            val d = a.windup
            if (d > .15f) p.hide(3) else { p.hide(4); p.hide(5) }
            val w = a.walk(10f)
            legs(p, 0, 1, w, 1f)
            group(p, 2, 5, -d - a.strike * 2f, -abs(w) * .6f + a.bob(1.3f, .4f))
            p.move(5, -d * 1.5f, 0f)
            if (d > .6f && flash(a, 30f)) p.dot(10f - d, 1f, '9')
            p.shift(-a.strike * 2f, 0f)
            recoil(p, a, 2f)
        },

        // Chevalier : pas lourds, bouclier qui se balance et frappe, épée levée.
        look("knight", 11f, "keep_knight_leg@-4,9", "keep_knight_leg@4,9", "keep_knight_sword@-8,-4", "keep_knight_body@0,2", "keep_knight_head@1,-7", "keep_knight_shield@9,3") { p, a ->
            val w = a.walk(16f)
            legs(p, 0, 1, w, 1.4f)
            group(p, 2, 5, 0f, -abs(w) * .8f + a.bob(.8f, .5f))
            p.move(5, w * .5f + a.strike * 3f + a.windup * 2f, -a.hurt * 2f)
            p.move(2, a.windup * 2f, -w * .5f - a.windup * 2f)
            recoil(p, a, 1.5f)
        },

        // Gargouille : se ramasse en tremblant, yeux qui s'allument, ailes levées pour bondir.
        look("gargoyle", 7f, "keep_gargoyle_wings@0,-2", "keep_gargoyle_wingsup@0,-4", "keep_gargoyle_body@0,0") { p, a ->
            val c = a.windup; val s = a.strike
            if (c > .5f || s > .3f || a.bob(.5f) > .9f) p.hide(0) else p.hide(1)
            val w = a.walk(12f)
            val y = -abs(w) * 1.2f + c * 2.5f + s * 1.5f + a.bob(1f, .3f)
            group(p, 0, 2, shake(a, c * .8f), y)
            p.move(1, 0f, -s * 1.5f)
            if (c > .2f && flash(a, 16f + c * 30f)) { p.dot(-2f, y - 1f, 'b'); p.dot(2f, y - 1f, 'b') }
            recoil(p, a, 2f)
        },

        // Golem d'éboulis : roule d'un pied sur l'autre, poings flottants, se disloque au coup.
        look("rubble", 8f, "keep_rubble_fist@-8,2", "keep_rubble_body@0,1", "keep_rubble_head@0,-6", "keep_rubble_fist@8,2") { p, a ->
            val r = a.walk(14f)
            val b = a.bob(1f, .6f)
            p.move(1, r * .6f, -abs(r) * .6f)
            p.move(2, r * 1.1f, -abs(r) * .8f + b - a.hurt * 3f)
            p.move(0, -r * 1.5f - a.hurt * 2f, b * 1.5f)
            p.move(3, r * 1.5f + a.hurt * 2f, -b * 1.5f)
            recoil(p, a, 1.5f)
        },

        // Caillou : trottine vite sur deux points de pattes.
        look("pebble", 3f, "keep_pebble@0,0") { p, a ->
            val w = a.walk(4f)
            p.lift(abs(w) * .8f)
            p.dot(-1f + w, 3f, '0'); p.dot(1f - w, 3f, '0')
            recoil(p, a, 2f)
        },

        // Tonneau de poudre : se dandine, la mèche crépite, gonfle et clignote avant d'éclater.
        look("keg", 5f, "keep_keg_body@0,0", "keep_keg_puff@0,0", "keep_keg_fuse@1,-5") { p, a ->
            val s = a.windup
            if (s > .4f && flash(a, 10f + s * 30f)) p.hide(0) else p.hide(1)
            val w = a.walk(6f)
            val y = -abs(w) + a.bob(1.6f, .3f)
            group(p, 0, 2, 0f, y)
            p.move(2, 0f, -s)
            p.shift(shake(a, s * 1.2f), 0f)
            p.dot(-2f + w, 5f, '0'); p.dot(2f - w, 5f, '0')
            if (flash(a, 40f)) p.dot(1.5f, y - 7f - s, 'b') else p.dot(.5f, y - 6.5f - s, '9')
            if (s > .2f) { p.dot(2.5f + shake(a, 1f), y - 8f - s, 'c'); p.dot(-.5f, y - 8f + shake(a, 1f), 'a') }
            recoil(p, a, 2f)
        },

        // Colosse : pas lourds, 1 se ramasse poings en avant, 2 bras écartés et cœur qui luit, 3 bras levés.
        look("colossus", 26f, "keep_colossus_leg@-9,15", "keep_colossus_leg@9,15", "keep_colossus_body@0,0", "keep_colossus_head@0,-18", "keep_colossus_head_hurt@0,-18", "keep_colossus_arm@-24,1", "keep_colossus_arm@24,1") { p, a ->
            val w = a.walk(22f)
            legs(p, 0, 1, w, 2f)
            if (a.hp < .5f) p.hide(3) else p.hide(4)
            val c = a.windup
            var y = -abs(w) * 1.5f + a.bob(.6f, 1f)
            var lx = 0f; var ly = w * 2f; var rx = 0f; var ry = -w * 2f
            var hy = 0f
            when (a.mode) {
                1 -> {
                    y += c * 4f; lx += c * 6f; rx += c * 6f; ly -= c * 2f; ry -= c * 2f
                    p.shift(shake(a, c * 1.5f) + a.strike * 3f, 0f)
                    if (c > .3f && flash(a, 30f)) { p.dot(-4f, y - 18f, '9'); p.dot(4f, y - 18f, '9') }
                }
                2 -> {
                    lx -= c * 4f; rx += c * 4f; ly -= c * 3f; ry -= c * 3f
                    p.shift(-a.strike * 2f, 0f)
                    val g = if (flash(a, 12f + c * 40f)) 'c' else 'b'
                    if (c > .1f) { p.dot(-1f, y - 2f, g); p.dot(0f, y - 2f, g); p.dot(-1f, y - 1f, g); p.dot(0f, y - 1f, g) }
                    if (c > .5f) { p.dot(-4f, y - 4f - c * 3f, '6'); p.dot(3f, y - 4f - c * 3f, '6') }
                }
                3 -> {
                    ly -= c * 14f; ry -= c * 14f; lx += c * 3f; rx -= c * 3f; hy -= c * 2f
                    if (c > .3f && flash(a, 18f)) { p.dot(-21f, y - 14f * c - 10f, 'b'); p.dot(21f, y - 14f * c - 10f, 'b') }
                }
            }
            group(p, 2, 4, 0f, y)
            p.move(3, 0f, hy); p.move(4, 0f, hy)
            p.move(5, lx, y + ly); p.move(6, rx, y + ry)
            if (a.hp < .5f) {
                p.shift(shake(a, .4f), 0f)
                if (flash(a, 7f)) p.dot(-6f, y - 22f, '4')
            }
            recoil(p, a, 2f)
        },

        // ══ Jungle ════════════════════════════════════════════════════════════════════════

        // Pousse : trottine en sautillant, ses deux feuilles battent à contretemps.
        look("sprout", 3f, "jungle_sprout_leaves@0,-4", "jungle_sprout_body@0,0") { p, a ->
            val w = a.walk(5f)
            p.lift(abs(w))
            p.move(0, -w * .5f, abs(w) * .8f - a.hurt)
            p.dot(-1f + w, 3f, 'd'); p.dot(1f - w, 3f, 'd')
            recoil(p, a, 2f)
        },

        // Mygale : deux jeux de pattes qui alternent, corps qui tangue.
        look("tarantula", 6f, "jungle_tarantula_legs_a@0,0", "jungle_tarantula_legs_b@0,0", "jungle_tarantula_body@0,0") { p, a ->
            val w = a.walk(6f)
            p.move(0, w * .6f, w - a.hurt)
            p.move(1, -w * .6f, -w - a.hurt)
            p.move(2, 0f, -abs(w) * .5f + a.bob(2f, .3f))
            recoil(p, a, 2f)
        },

        // Crapaud : petits sauts, se ramasse en gonflant sa gorge qui clignote, s'écrase à l'atterrissage.
        look("toad", 5f, "jungle_toad_sit@0,0", "jungle_toad_jump@0,0") { p, a ->
            val c = a.windup; val s = a.strike
            val hop = if (c > 0f || s > 0f) 0f else max(0f, a.walk(12f))
            if (hop > .3f) p.hide(0) else p.hide(1)
            p.lift(hop * 3f)
            val y = c * 1.5f + s
            p.move(0, shake(a, c * .6f), y); p.move(1, 0f, y)
            if (c > .15f) {
                val g = if (flash(a, 14f + c * 30f)) 'o' else 'n'
                p.dot(3f, 2f + y, g); p.dot(2f, 2f + y, g); if (c > .5f) p.dot(3f, 3f + y, g)
            }
            recoil(p, a, 2f)
        },

        // Moustique : ailes qui vibrent, vol ondulant, pattes qui pendent et balancent.
        look("mosquito", 5f, "jungle_mosquito_legs@-1,4", "jungle_mosquito_body@0,0", "jungle_mosquito_wing_up@-2,-4", "jungle_mosquito_wing_down@-2,-2") { p, a ->
            if (flash(a, 70f)) p.hide(3) else p.hide(2)
            val b = a.bob(1.3f, 1.5f)
            p.lift(5f + b)
            p.move(0, -b * .4f, abs(b) * .3f)
            p.move(1, 0f, a.walk(20f) * .4f)
            recoil(p, a, 2f)
        },

        // Plante carnivore : recule la tête gueule grande ouverte, tremble, puis se jette en claquant.
        look("snapper", 7f, "jungle_snapper_root@-2,8", "jungle_snapper_root@2,8", "jungle_snapper_stem@0,4", "jungle_snapper_head@1,-3", "jungle_snapper_open@1,-4") { p, a ->
            val c = a.windup; val s = a.strike
            if (c > .25f || (s > 0f && flash(a, 25f))) p.hide(3) else p.hide(4)
            val w = a.walk(9f)
            legs(p, 0, 1, w, 1f)
            val sway = a.bob(1f, .6f) + shake(a, c * .8f)
            val hx = sway - c * 2.5f + s * 3f; val hy = -abs(w) * .5f - c
            p.move(2, hx * .4f, hy * .5f)
            p.move(3, hx, hy); p.move(4, hx, hy)
            if (c > .5f && flash(a, 30f)) p.dot(2f + hx, -3f + hy, 'b')
            recoil(p, a, 2f)
        },

        // Cactus-fleur : sautille, s'accroupit pendant que sa fleur s'ouvre et s'allume, recul au tir.
        look("thorn", 6f, "jungle_thorn_body@0,0", "jungle_thorn_bud@0,-7", "jungle_thorn_flower@0,-8") { p, a ->
            val c = a.windup; val s = a.strike
            if (c > .3f || s > .2f) p.hide(1) else p.hide(2)
            val w = a.walk(10f)
            p.lift(abs(w) * 1.5f)
            p.move(0, 0f, c * .8f)
            p.move(1, 0f, a.bob(1.4f, .5f)); p.move(2, s * 1.5f, -c * 1.5f + s)
            p.shift(shake(a, c * .6f) - s * 2f, 0f)
            if (c > .5f) p.dot(0f, -8f - c * 1.5f, if (flash(a, 30f)) '6' else 'b')
            recoil(p, a, 2f)
        },

        // Arbre marcheur : lourdes racines, feuillage qui ploie en retard, branche qui balaie.
        look("treant", 11f, "jungle_treant_root@-3,12", "jungle_treant_root@3,12", "jungle_treant_trunk@0,4", "jungle_treant_branch@8,1", "jungle_treant_canopy@0,-7") { p, a ->
            val w = a.walk(18f)
            legs(p, 0, 1, w, 1.5f)
            group(p, 2, 4, 0f, -abs(w) + a.bob(.7f, .4f))
            p.move(4, w + shake(a, a.hurt * 1.5f), a.bob(.7f, .5f))
            p.move(3, -w * 1.5f + a.strike * 3f, w * .5f - a.windup * 3f)
            if (a.hurt > 0f) p.dot(-6f + a.hurt * 2f, -2f + (1f - a.hurt) * 9f, 'f')
            recoil(p, a, 1.5f)
        },

        // Cosse : se dandine ; enfle, clignote et lâche des spores qui tournent avant d'éclater.
        look("pod", 5f, "jungle_pod_body@0,0", "jungle_pod_puff@0,-1") { p, a ->
            val s = a.windup
            if (s > .35f && flash(a, 8f + s * 30f)) p.hide(0) else p.hide(1)
            val w = a.walk(7f)
            p.move(0, 0f, -abs(w)); p.move(1, 0f, -abs(w))
            p.shift(shake(a, s), 0f)
            p.dot(-2f + w, 5f, 'd'); p.dot(2f - w, 5f, 'd')
            if (s > .1f) {
                val r = 6f + s * 2f; val t = a.t * 3f
                p.dot(cos(t) * r, sin(t) * r - 1f, 'g'); p.dot(cos(t + 2.1f) * r, sin(t + 2.1f) * r - 1f, 'o')
                p.dot(cos(t + 4.2f) * r, sin(t + 4.2f) * r - 1f, 'g')
            }
            recoil(p, a, 2f)
        },

        // Fleur géante : lianes qui ondulent, yeux qui suivent ; 1 recule puis se jette, 2 gueule ouverte qui luit, 3 lianes levées.
        look("maneater", 26f, "jungle_maneater_vine@-30,-4", "jungle_maneater_vine@30,-4", "jungle_maneater_leaves@0,16", "jungle_maneater_head@0,-6", "jungle_maneater_head_hurt@0,-6", "jungle_maneater_mouth@0,-3", "jungle_maneater_maw@0,-2", "jungle_maneater_eye@-6,-13", "jungle_maneater_eye@6,-13", "jungle_maneater_eye_shut@-6,-13", "jungle_maneater_eye_shut@6,-13") { p, a ->
            val c = a.windup; val m = a.mode; val weak = a.hp < .5f
            if (weak) p.hide(3) else p.hide(4)
            if ((m == 1 && c > .3f) || (m == 2 && c > .4f) || a.strike > .3f) p.hide(5) else p.hide(6)
            if (a.blink() || a.hurt > .4f || (weak && flash(a, 3f))) { p.hide(7); p.hide(8) } else { p.hide(9); p.hide(10) }
            val w = a.walk(26f)
            var hx = w; var hy = -abs(w) * 1.5f + a.bob(.5f, 1f) + (if (weak) 2f else 0f)
            var vy = 0f; var vw = 1f
            when (m) {
                1 -> { hx += -c * 3f + a.strike * 4f + shake(a, c); hy += c * 2f; vy -= c * 6f }
                2 -> {
                    hy -= c * 2f; p.shift(-a.strike * 2f, 0f)
                    if (c > .4f) { val g = if (flash(a, 20f + c * 30f)) 'b' else 'c'; p.dot(hx - 1f, hy - 2f, g); p.dot(hx, hy - 2f, g); p.dot(hx - 1f, hy - 1f, g) }
                }
                3 -> {
                    vy -= c * 10f; vw = 1f + c
                    if (c > .3f && flash(a, 16f)) { p.dot(-30f, -18f - c * 10f, 'f'); p.dot(30f, -18f - c * 10f, 'f') }
                }
            }
            val whip = if (m == 3) shake(a, c * 1.5f) else 0f
            p.move(0, sin(a.t * 2f) * 2f * vw + whip, cos(a.t * 1.7f) * 3f * vw + vy)
            p.move(1, -sin(a.t * 2.2f) * 2f * vw - whip, cos(a.t * 1.9f + 1f) * 3f * vw + vy)
            p.move(2, hx * .3f, 0f)
            group(p, 3, 10, hx, hy)
            group(p, 7, 10, a.aimX, a.aimY)
            if (weak) p.shift(shake(a, .4f), 0f)
            recoil(p, a, 2f)
        },

        // ══ Carnaval sucré ════════════════════════════════════════════════════════════════

        // Ourson gélifié : se dandine, la tête molle ballotte en retard.
        look("gummy", 5f, "candy_gummy_body@0,2", "candy_gummy_head@0,-4") { p, a ->
            val w = a.walk(8f)
            p.move(0, w * .4f, -abs(w) * .6f)
            p.move(1, -w * .8f, -abs(w) * .9f + a.bob(1.4f, .4f) - a.hurt * 1.5f)
            recoil(p, a, 2f)
        },

        // Vermicelle : file en sautillant sur deux points de pattes.
        look("sprinkle", 3f, "candy_sprinkle@0,0") { p, a ->
            val w = a.walk(3.5f)
            p.lift(abs(w) * .7f)
            p.dot(-2f + w, 3f, '0'); p.dot(2f - w, 3f, '0')
            recoil(p, a, 2f)
        },

        // Barbe à papa : flotte en ondulant, laisse des filaments, cligne des yeux.
        look("cotton", 8f, "candy_cotton_body@0,0", "candy_cotton_eyes@1,0", "candy_cotton_blush@1,2") { p, a ->
            val b = a.bob(.9f, 2f); val sway = a.walk(16f)
            p.lift(6f + b)
            p.move(0, sway * .5f, 0f)
            group(p, 1, 2, sway * .8f + a.aimX * .5f, b * .2f + a.aimY * .5f)
            if (a.blink() || a.hurt > .3f) p.hide(1)
            p.dot(-10f + sin(a.t * 3f), 2f, 'o'); p.dot(-11f, 4f + sin(a.t * 2.3f), '6')
            recoil(p, a, 2f)
        },

        // Donut : roule lourdement, ses vermicelles tournent avec lui, les yeux suivent.
        look("donut", 12f, "candy_donut_body@0,0", "candy_donut_eyes@0,-6", "candy_donut_mouth@0,6") { p, a ->
            val w = a.walk(20f)
            val y = -abs(w) + a.bob(.7f, .4f) + a.windup * 2f
            group(p, 0, 2, a.strike * 2f, y)
            p.move(1, a.aimX * .7f, a.aimY * .7f)
            if (a.blink() || a.hurt > .4f) p.hide(1)
            val roll = a.stride / 9f
            var k = 0
            while (k < 5) {
                val t = roll + k * 1.2566f
                p.dot(cos(t) * 9f, sin(t) * 8.5f + y, when (k) { 0 -> 'k'; 1 -> 'b'; 2 -> '6'; 3 -> 'f'; else -> 'j' })
                k++
            }
            recoil(p, a, 1f)
        },

        // Cupcake : sautille ; la crème s'écrase, la cerise tremble et brille, puis part (recul).
        look("cupcake", 6f, "candy_cupcake_cup@0,4", "candy_cupcake_top@0,-3", "candy_cupcake_cherry@1,-9") { p, a ->
            val c = a.windup; val s = a.strike
            val w = a.walk(9f)
            p.lift(abs(w) * 1.2f)
            p.move(0, 0f, c * .5f)
            p.move(1, 0f, c * 1.5f - s * 1.5f)
            p.move(2, shake(a, c * .8f), c)
            if (s > .05f) p.hide(2)
            if (c > .5f && flash(a, 25f)) p.dot(1f, -10f + c, '6')
            p.shift(-s * 2f, 0f)
            recoil(p, a, 2f)
        },

        // Grain de maïs : sautille ; chauffe, rougit, tremble et fume avant d'éclater.
        look("popcorn", 4f, "candy_popcorn_body@0,0", "candy_popcorn_hot@0,-1") { p, a ->
            val s = a.windup
            if (s > .3f && flash(a, 8f + s * 35f)) p.hide(0) else p.hide(1)
            val w = a.walk(5f)
            p.lift(abs(w))
            p.shift(shake(a, s * 1.3f), 0f)
            p.dot(-1.5f + w, 5f, 'q'); p.dot(1.5f - w, 5f, 'q')
            if (s > .1f) { p.dot(-1f + sin(a.t * 5f), -6f - s * 3f, '5'); p.dot(2f, -7f - s * 2f + sin(a.t * 4f), '6') }
            recoil(p, a, 2f)
        },

        // Boule rayée : roule (rayures qui défilent), ouvre grand la bouche en tremblant, puis fonce.
        look("jawbreaker", 7f, "candy_jawbreaker_a@0,0", "candy_jawbreaker_b@0,0", "candy_jawbreaker_eyes@2,-3", "candy_jawbreaker_shut@2,3", "candy_jawbreaker_open@2,3") { p, a ->
            val c = a.windup; val s = a.strike
            if (((a.stride / 3f).toInt() and 1) == 0) p.hide(1) else p.hide(0)
            if (c > .3f || s > 0f) p.hide(3) else p.hide(4)
            p.lift(abs(a.walk(8f)) * .6f)
            group(p, 0, 4, shake(a, c), c)
            p.move(2, 0f, -c)
            if (c > .5f && flash(a, 30f)) p.dot(2f, 4f + c, 'b')
            recoil(p, a, 2f)
        },

        // Tablette de chocolat : marche raide en se balançant sur ses deux petites pattes.
        look("choco", 6f, "candy_choco_leg@-2,8", "candy_choco_leg@2,8", "candy_choco_body@0,0") { p, a ->
            val w = a.walk(9f)
            legs(p, 0, 1, w, 1.2f)
            p.move(2, w * .4f + shake(a, a.hurt), -abs(w) * .8f + a.bob(1.2f, .3f))
            recoil(p, a, 2f)
        },

        // Carré de chocolat : file en sautillant.
        look("chocobit", 3f, "candy_chocobit@0,0") { p, a ->
            val w = a.walk(4f)
            p.lift(abs(w) * .8f)
            p.dot(-1.5f + w, 3f, 'p'); p.dot(1.5f - w, 3f, 'p')
            recoil(p, a, 2f)
        },

        // Reine gâteau : étages qui ballottent ; 1 s'écrase puis se jette, 2 bougies qui flambent, 3 couronne qui s'élève.
        look("cakequeen", 26f, "candy_cakequeen_bottom@0,12", "candy_cakequeen_middle@0,0", "candy_cakequeen_top@0,-11", "candy_cakequeen_candles@0,-19", "candy_cakequeen_crown@0,-20", "candy_cakequeen_eye@-7,-1", "candy_cakequeen_eye@7,-1", "candy_cakequeen_eye_shut@-7,-1", "candy_cakequeen_eye_shut@7,-1", "candy_cakequeen_mouth@0,4", "candy_cakequeen_open@0,4") { p, a ->
            val w = a.walk(24f); val c = a.windup; val s = a.strike; val weak = a.hp < .5f
            val bob = a.bob(.6f, .8f)
            val by = -abs(w) * 1.5f
            var mx = w * .9f; var my = by + bob * .5f
            var tx = w * 1.5f; var ty = by + bob
            var cx = w * 2f; var cy = by + bob * 1.3f
            var open = false; var flame = 1f
            when (a.mode) {
                1 -> {
                    my += c * 2f; ty += c * 4f; cy += c * 5f
                    mx += s * 2f; tx += s * 3f; cx += s * 4f
                    p.shift(shake(a, c * 1.2f), 0f); open = c > .3f
                }
                2 -> { ty -= c * 2f; cy -= c * 3f; open = c > .3f; flame = 1f + c * 2f; p.shift(-s * 2f, 0f) }
                3 -> {
                    cy -= c * 8f; open = c > .6f
                    if (c > .2f && flash(a, 14f)) { p.dot(cx - 7f, cy - 22f, 'b'); p.dot(cx + 7f, cy - 22f, 'b'); p.dot(cx, cy - 26f, '6') }
                }
            }
            if (weak) { cx += 3f; cy += 2f; p.shift(shake(a, .4f), 0f) }
            p.move(0, 0f, by); p.move(1, mx, my); p.move(2, tx, ty); p.move(3, tx, ty); p.move(4, cx, cy)
            group(p, 5, 10, mx, my)
            group(p, 5, 8, a.aimX * .6f, a.aimY * .6f)
            if (a.blink() || a.hurt > .4f || (weak && flash(a, 3f))) { p.hide(5); p.hide(6) } else { p.hide(7); p.hide(8) }
            if (open || s > .3f) p.hide(9) else p.hide(10)
            val f = if (flash(a, 23f)) 'b' else 'a'
            p.dot(tx - 12f, ty - 22f, f); p.dot(tx + 12f, ty - 22f, f)
            if (flame > 1.5f) { p.dot(tx - 12f, ty - 23f, '9'); p.dot(tx + 12f, ty - 23f, '9'); p.dot(tx - 12f, ty - 24f, 'c'); p.dot(tx + 12f, ty - 24f, 'c') }
            recoil(p, a, 2f)
        },

        // ══ Néant ═════════════════════════════════════════════════════════════════════════

        // Ombre : file en flottant, la traîne ondule et laisse des lueurs.
        look("shade", 5f, "void_shade_a@0,0", "void_shade_b@0,0") { p, a ->
            if (flash(a, 18f)) p.hide(1) else p.hide(0)
            val b = a.bob(2f, .8f)
            p.lift(2f + b)
            p.dot(-7f, a.bob(3f, 1f), 'u'); p.dot(-9f, 1f - b * .5f, 'l')
            recoil(p, a, 2f)
        },

        // Fragment : bascule d'une face sur l'autre en avançant, tressaute, cœur qui pulse.
        look("mote", 5f, "void_mote_a@0,0", "void_mote_b@0,0") { p, a ->
            val ph = a.stride / 5f
            if ((ph.toInt() and 1) == 0) p.hide(1) else p.hide(0)
            p.lift(abs(sin(ph * 3.1416f)) * 2f)
            if (a.bob(.7f) > .8f) p.shift(shake(a, .8f), 0f)
            if (flash(a, 9f)) p.dot(0f, 0f, '6')
            recoil(p, a, 2f)
        },

        // Œil flottant : filaments qui ondulent, pupille qui suit le joueur, paupière qui se ferme.
        look("eye", 7f, "void_eye_tendrils_a@0,8", "void_eye_tendrils_b@0,8", "void_eye_ball@0,0", "void_eye_iris@0,0", "void_eye_lid@0,-3") { p, a ->
            if (flash(a, 6f)) p.hide(1) else p.hide(0)
            p.lift(6f + a.bob(.8f, 2f))
            p.move(0, a.bob(1.5f, .6f), 0f); p.move(1, -a.bob(1.5f, .6f), 0f)
            p.move(3, a.aimX * 3f, a.aimY * 3f)
            if (a.blink() || a.hurt > .3f) p.hide(3) else p.hide(4)
            recoil(p, a, 2f)
        },

        // Gueule : recule en ouvrant grand, la gorge s'allume, puis fonce en claquant des dents.
        look("maw", 6f, "void_maw_leg@-2,6", "void_maw_leg@2,6", "void_maw_shut@0,0", "void_maw_open@0,0") { p, a ->
            val c = a.windup; val s = a.strike
            if (c > .25f || (s > 0f && flash(a, 22f))) p.hide(2) else p.hide(3)
            val w = a.walk(if (s > 0f) 5f else 8f)
            legs(p, 0, 1, w, 1.5f)
            val y = -abs(w) * .8f + c * 2f + a.bob(1.1f, .4f)
            group(p, 2, 3, -c * 1.5f + s * 2f + shake(a, c), y)
            if (c > .5f && flash(a, 30f)) p.dot(2f - c * 1.5f, y, 'k')
            recoil(p, a, 2f)
        },

        // Cristal : flotte, deux éclats tournent de plus en plus vite et serrés, le cœur s'allume.
        look("prism", 6f, "void_prism_body@0,0", "void_prism_chip@-7,0", "void_prism_chip@7,0") { p, a ->
            val c = a.windup; val s = a.strike
            p.lift(5f + a.bob(.7f, 1.5f))
            val spin = a.t * 2f + c * c * 9f
            val r = 7f - c * 3f + s * 4f
            p.move(1, cos(spin) * r + 7f, sin(spin) * r * .5f)
            p.move(2, -cos(spin) * r - 7f, -sin(spin) * r * .5f)
            if (c > .2f) {
                val g = if (flash(a, 15f + c * 40f)) '6' else 'k'
                p.dot(0f, 0f, g); p.dot(0f, -1f, g)
                if (c > .6f) { p.dot(-1f, 0f, g); p.dot(1f, 0f, g) }
            }
            p.shift(shake(a, c * .5f) - s * 2f, 0f)
            recoil(p, a, 2f)
        },

        // Géant sans visage : pas lents, longs bras qui pendent et balancent, tête qui penche.
        look("hollow", 10f, "void_hollow_leg@-3,10", "void_hollow_leg@3,10", "void_hollow_arm@-8,3", "void_hollow_body@0,1", "void_hollow_head@0,-8", "void_hollow_arm@8,3") { p, a ->
            val w = a.walk(18f)
            legs(p, 0, 1, w, 1.5f)
            group(p, 2, 5, 0f, -abs(w) * .8f + a.bob(.5f, .5f))
            p.move(2, -w * 1.5f, abs(w) * .5f)
            p.move(5, w * 1.5f + a.strike * 3f, -a.windup * 4f)
            p.move(4, a.bob(.3f, .8f) + shake(a, a.hurt * 1.5f), 0f)
            recoil(p, a, 1f)
        },

        // Étoile : sautille en scintillant ; s'effondre sur elle-même en clignotant, l'éclat se resserre.
        look("star", 5f, "void_star_big@0,0", "void_star_small@0,0") { p, a ->
            val s = a.windup
            if (s > .2f && flash(a, 8f + s * 40f)) p.hide(0) else p.hide(1)
            p.lift(1f + abs(a.walk(6f)) * 1.5f)
            p.shift(shake(a, s * .8f), 0f)
            val r = 6f - s * 4f
            if (flash(a, 11f) || s > .2f) { p.dot(r, 0f, '6'); p.dot(-r, 0f, '6'); p.dot(0f, r, 'k'); p.dot(0f, -r, 'k') }
            recoil(p, a, 2f)
        },

        // Rôdeur : grandes enjambées, se ramasse sur ses longues pattes, yeux qui s'allument, s'écrase en retombant.
        look("stalker", 5f, "void_stalker_leg@-2,5", "void_stalker_leg@2,5", "void_stalker_body@0,-3") { p, a ->
            val c = a.windup; val s = a.strike
            val w = a.walk(14f)
            legs(p, 0, 1, w, 2f)
            val crouch = c * 3f + s * 2f
            val y = -abs(w) + crouch + a.bob(.9f, .4f)
            p.move(2, shake(a, c * .6f), y)
            p.move(0, -c * 1.5f, crouch * .5f); p.move(1, c * 1.5f, crouch * .5f)
            if (c > .3f && flash(a, 20f + c * 30f)) { p.dot(2f, -4f + y, 'k'); p.dot(4f, -4f + y, 'k') }
            recoil(p, a, 2f)
        },

        // Guetteur : orbe flottant, six éclats en orbite ; 1 éclats resserrés et tremblement, 2 orbite rapide et iris qui luit, 3 petits yeux grands ouverts.
        look("watcher", 26f, "void_watcher_shard@30,0", "void_watcher_shard@15,16", "void_watcher_shard@-15,16", "void_watcher_shard@-30,0", "void_watcher_shard@-15,-16", "void_watcher_shard@15,-16", "void_watcher_orb@0,0", "void_watcher_orb_hurt@0,0", "void_watcher_eye@0,0", "void_watcher_iris@0,0", "void_watcher_small_eye@-9,-10", "void_watcher_small_eye@9,-10", "void_watcher_small_eye@-10,9", "void_watcher_small_eye@10,9") { p, a ->
            val c = a.windup; val m = a.mode; val weak = a.hp < .5f
            if (weak) p.hide(6) else p.hide(7)
            p.lift(4f + a.bob(.5f, 2f))
            var spin = a.t * .8f; var rx = 30f; var ry = 19f
            when (m) {
                1 -> {
                    rx -= c * 14f; ry -= c * 9f
                    p.shift(shake(a, c * 1.5f) + a.strike * 3f, 0f)
                    if (c > .3f && flash(a, 30f)) p.dot(a.aimX * 3f, a.aimY * 3f, '8')
                }
                2 -> {
                    rx += c * 4f; spin += c * c * 8f
                    p.shift(-a.strike * 2f, 0f)
                    if (c > .2f) { val g = if (flash(a, 20f + c * 30f)) '6' else 'k'; p.dot(a.aimX * 3f, a.aimY * 3f, g); p.dot(a.aimX * 3f + 1f, a.aimY * 3f, g) }
                }
                3 -> { ry += c * 6f; spin -= c * c * 5f }
            }
            if (weak) { rx += sin(a.t * 9f) * 2f; p.shift(shake(a, .5f), 0f) }
            var k = 0
            while (k < 6) {
                val base = k * 1.0472f; val ang = spin + base
                p.move(k, rx * cos(ang) - 30f * cos(base), ry * sin(ang) - 19f * sin(base))
                if (m != 3 && sin(a.t * 2f + k * 1.6f) > .85f && k < 4) p.hide(10 + k)
                k++
            }
            if (m == 3 && c > .2f && flash(a, 12f)) { p.dot(-9f, -13f, 'k'); p.dot(9f, -13f, 'k'); p.dot(-10f, 12f, 'k'); p.dot(10f, 12f, 'k') }
            p.move(9, a.aimX * 3f, a.aimY * 3f)
            if (a.hurt > .4f) p.hide(9)
            recoil(p, a, 2f)
        },
    )

    /** Le décor posé au sol de chaque thème : des noms de sprites de la planche. */
    val props: Map<String, List<String>> = mapOf(
        "keep" to listOf("keep_prop_flag", "keep_prop_slab", "keep_prop_bricks", "keep_prop_arrow", "keep_prop_helm"),
        "jungle" to listOf("jungle_prop_fern", "jungle_prop_flower", "jungle_prop_stump", "jungle_prop_stone", "jungle_prop_leaf"),
        "candy" to listOf("candy_prop_cane", "candy_prop_lolly", "candy_prop_sprinkles", "candy_prop_cookie", "candy_prop_splat"),
        "void" to listOf("void_prop_rune", "void_prop_crack", "void_prop_shards", "void_prop_pillar", "void_prop_glyph"),
    )
}
