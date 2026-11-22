package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.survivor.SvLook
import com.Atom2Universe.app.games.survivor.SvPen
import com.Atom2Universe.app.games.survivor.SvPose
import com.Atom2Universe.app.games.survivor.look
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * Bêtes et monstres du Donjon, premier lot (planche `assets/pixel/personnages/donjon_ennemis_a.txt`).
 *
 * Chaque créature regarde à droite, posée au sol. Les morceaux sont listés du dessous vers le dessus ;
 * le commentaire au-dessus de chaque créature rappelle leur rang (0 = le premier), que l'animation utilise.
 * Au repos : respiration, queue, clignement. Pendant `windup` : le télégraphe (se ramasser, gronder,
 * lever l'arme, trembler de plus en plus). Pendant `strike` : le coup. Pendant `hurt` : la grimace.
 * En combat `stride` ne bouge pas : la marche (a.walk) ne sert que sur la carte, et reste discrète.
 */
internal object DgFoesA {

    // ── Petits gestes communs (de l'arithmétique seulement : ça tourne à chaque image) ──

    /** Sursaut après un coup reçu : recul, frisson. */
    private fun ouch(p: SvPen, a: SvPose, back: Float = 2f) {
        if (a.hurt > 0f) p.shift(-a.hurt * back + sin(a.t * 80f) * a.hurt * .7f, 0f)
    }

    /** Tremblement qui grandit pendant la préparation d'une attaque. */
    private fun quake(p: SvPen, a: SvPose, k: Float = 1f) {
        if (a.windup > 0f) p.shift(sin(a.t * 75f) * a.windup * a.windup * k, 0f)
    }

    /** Respiration au repos, de 0 à [amp]. */
    private fun breathe(a: SvPose, hz: Float, amp: Float): Float = (a.bob(hz) + 1f) * .5f * amp

    /** Bosse de 0 à 1 puis 0 pendant que [st] retombe de 1 à 0 (le milieu d'un bond). */
    private fun arc(st: Float): Float = st * (1f - st) * 4f

    val looks: List<SvLook> = listOf(

        // ══ Rat ══ 0 queue haute, 1 queue basse, 2-3 pattes loin, 4 corps, 5-6 pattes.
        // Repos : la queue fouette, le museau frémit. Élan : se ramasse, montre les dents. Coup : bond.
        look("rat", 7f, "rat_tail_a@-8,1", "rat_tail_b@-8,4", "rat_foot_far@-3,5", "rat_foot_far@6,5", "rat_body@1,1", "rat_foot@-5,5", "rat_foot@4,5") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Trottine (carte) : les pattes moulinent.
            val s = a.walk(4f)
            p.move(2, s, -max(0f, s)); p.move(6, s, -max(0f, s))
            p.move(3, -s, -max(0f, -s)); p.move(5, -s, -max(0f, -s))
            // Queue qui fouette : deux poses échangées, de plus en plus vite pendant l'élan.
            if (sin(a.t * (3f + w * 16f) + a.seed) > 0f) p.hide(1) else p.hide(0)
            // Recule ramassé pendant l'élan, se détend au coup.
            val bx = -w * 1.5f + st * 2f
            p.move(4, bx, w * .6f)
            p.move(0, bx, 0f); p.move(1, bx, 0f)
            p.lift(arc(st) * 2.5f)
            quake(p, a, .6f)
            // Museau qui frémit, moustaches.
            val sniff = if (sin(a.t * 19f + a.seed) > .2f) 1f else 0f
            p.dot(8f + bx + sniff, 2f, 'o')
            p.dot(9f + bx, 1f, '5'); p.dot(9f + bx + sniff, 3f, '5')
            // Dents pendant l'élan et le coup.
            if (w > .3f || st > 0f) { p.dot(7f + bx, 3f, '6'); p.dot(8f + bx, 3f, '6') }
            if (a.blink() || h > 0f) p.dot(5f + bx, 1f, 'q')
            ouch(p, a, 1.5f)
        },

        // ══ Araignée ══ 0-3 pattes loin, 4-5 pattes arrière, 6 abdomen, 7-8 pattes avant, 9 crochets, 10 tête.
        // Repos : les pattes pianotent une à une, l'abdomen palpite. Élan : se cabre, pattes avant levées,
        // crochets écartés, yeux qui s'allument. Coup : retombe en avant, crochets plantés.
        look("spider", 9f, "spider_f1@6,1", "spider_f2@4,1", "spider_f3@0,1", "spider_f4@-3,0", "spider_l3@-1,0", "spider_l4@-4,0", "spider_abdomen@-5,0", "spider_l1@7,0", "spider_l2@5,1", "spider_fangs@6,4", "spider_head@3,2") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            val k = a.t * (7f + w * 14f) + a.seed
            p.move(0, 0f, -max(0f, sin(k)))
            p.move(1, 0f, -max(0f, sin(k + 4.1f)))
            p.move(2, 0f, -max(0f, sin(k + 1.6f)))
            p.move(3, 0f, -max(0f, sin(k + 5.3f)))
            p.move(4, 0f, -max(0f, sin(k + 3.2f)))
            p.move(5, 0f, -max(0f, sin(k + .8f)))
            p.move(7, 0f, -max(0f, sin(k + 2.4f)))
            p.move(8, 0f, -max(0f, sin(k + 4.9f)))
            // Marche (carte) : les pattes glissent d'avant en arrière.
            val s = a.walk(5f) * .8f
            p.move(0, s, 0f); p.move(2, s, 0f); p.move(5, s, 0f); p.move(8, s, 0f)
            p.move(1, -s, 0f); p.move(3, -s, 0f); p.move(4, -s, 0f); p.move(7, -s, 0f)
            // L'abdomen palpite.
            p.move(6, 0f, -breathe(a, 1.1f, .8f))
            // Élan : l'avant se cabre ; coup : il retombe en avant.
            val rx = w - st * 1f; val ry = -w * 3f + st * 1f
            p.move(7, rx + st * 3f, ry); p.move(8, rx + st * 2f, ry); p.move(0, rx + st * 2f, ry * .7f); p.move(1, rx + st * 2f, ry * .7f)
            p.move(10, st * 2f, -w * 2f + st)
            val spread = w * (1f + max(0f, sin(a.t * 30f)))
            p.move(9, spread + st * 3f, -w * 2f + st * 2f)
            p.move(6, -w, w)
            quake(p, a, .6f)
            // Yeux rouges qui s'allument pendant l'élan.
            val hx = st * 2f; val hy = -w * 2f + st
            if (w > .3f && sin(a.t * 22f) > -.3f) { p.dot(4f + hx, hy, 'b'); p.dot(3f + hx, 1f + hy, 'b'); p.dot(5f + hx, 1f + hy, 'b') }
            if (h > 0f) { p.move(7, -h, -h * 2f); p.move(8, -h, -h * 2f) }
            ouch(p, a, 1.5f)
        },

        // ══ Chauve-souris vampire ══ 0 ailes hautes, 1 ailes basses, 2 corps, 3 tête.
        // Vole en ondulant (6 à 9 pixels), battements échangés. Élan : prend de la hauteur, yeux qui flambent.
        // Coup : piqué vers l'avant, gueule ouverte.
        look("vampire_bat", 7f, "vampire_bat_wingup@0,-2", "vampire_bat_wingdn@0,2", "vampire_bat_body@0,2", "vampire_bat_head@3,-2") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            val f = sin(a.t * (11f + w * 12f) + a.seed)
            if (f > 0f || h > .5f) p.hide(1) else p.hide(0)
            p.lift(7f + a.bob(1.6f, 1.2f) + (if (f > 0f) .8f else 0f) + w * 2f - arc(st) * 4f - h * 2f)
            p.shift(-w * 2f + st * 2f, 0f)
            p.move(3, 0f, if (f > 0f) 0f else 1f)
            quake(p, a, .7f)
            val hy = if (f > 0f) 0f else 1f
            if (w > .3f) { p.dot(1f, -2f + hy, 'b'); p.dot(4f, -2f + hy, 'b') }
            if (st > .3f || h > 0f) { p.dot(2f, hy, '7'); p.dot(3f, hy, '7') }
            ouch(p, a, 2f)
        },

        // ══ Serpent ══ 0 anneaux au sol, 1 bas du cou, 2 haut du cou, 3 tête.
        // Repos : la tête oscille en huit, la langue fourchue sort par moments. Élan : le S se comprime
        // en arrière, tête basse, langue qui vibre. Coup : détente du cou vers l'avant.
        look("snake", 7f, "snake_coil@-1,4", "snake_neck_low@1,1", "snake_neck_high@4,-3", "snake_head@5,-6") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            val sx = sin(a.t * 1.6f + a.seed) * 1.2f
            val sy = sin(a.t * 3.2f + a.seed) * .6f
            val hx = sx - w * 3f + st * 5f
            val hy = sy + w * 1.5f + st - h * 1.5f
            p.move(1, hx * .3f, hy * .3f)
            p.move(2, hx * .65f, hy * .65f)
            p.move(3, hx, hy)
            p.move(0, 0f, -breathe(a, .7f, .6f))
            quake(p, a, .5f)
            // Langue fourchue.
            val flick = sin(a.t * 2.3f + a.seed * .7f) > .55f || (w > .4f && sin(a.t * 25f) > 0f)
            if (flick && st <= .3f) {
                val tx = 9f + hx; val ty = -6f + hy
                p.dot(tx, ty, '8'); p.dot(tx + 1f, ty, '8'); p.dot(tx + 2f, ty - 1f, '8'); p.dot(tx + 2f, ty + 1f, '8')
            }
            // Gueule ouverte au coup, crocs.
            if (st > .3f || h > 0f) { p.dot(8f + hx, -5f + hy, '7'); p.dot(7f + hx, -5f + hy, '6'); p.dot(8f + hx, -4f + hy, '6') }
            // L'œil s'allume pendant l'élan.
            if (w > .5f) p.dot(5f + hx, -7f + hy, 'c')
            ouch(p, a, 1.5f)
        },

        // ══ Scorpion ══ 0 pattes loin, 1 pince loin, 2 doigt loin, 3 queue, 4 dard, 5 corps,
        // 6-7 pattes (deux poses), 8 pince, 9 doigt mobile.
        // Repos : pinces qui claquent, queue qui balance. Élan : pinces levées grandes ouvertes, queue armée,
        // venin au dard. Coup : le dard frappe vers l'avant, les pinces se referment.
        look("scorpion", 10f, "scorpion_legs_far@0,5", "scorpion_pincer_far@6,0", "scorpion_finger_far@9,-2", "scorpion_tail@-5,-3", "scorpion_sting@1,-5", "scorpion_body@-2,3", "scorpion_legs_a@-2,6", "scorpion_legs_b@-2,6", "scorpion_pincer@7,2", "scorpion_finger@10,0") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            val s = a.walk(6f)
            if (s > 0f || (w > .3f && sin(a.t * 30f) > 0f)) p.hide(6) else p.hide(7)
            p.move(0, s * .5f, 0f)
            // Pinces : claquements au repos (décalés entre les deux), grandes ouvertes pendant l'élan.
            val clack1 = if (sin(a.t * 2.6f + a.seed) > .4f) 1f else 0f
            val clack2 = if (sin(a.t * 2.6f + a.seed + 2f) > .4f) 1f else 0f
            val px = -w + st * 3f; val py = -w * 2f + st
            val open = if (st > 0f) 0f else w * 2f
            p.move(8, px, py); p.move(9, px, py - clack1 - open)
            p.move(1, px, py); p.move(2, px, py - clack2 - open)
            // Queue : balance au repos, s'arme pendant l'élan, frappe au coup.
            val sway = sin(a.t * 1.4f + a.seed) * .6f
            p.move(3, -w + st * 2f, sway - w + st)
            p.move(4, -w * 2f + st * 6f + sway * .5f, sway - w * 3f + st * 5f)
            p.move(5, 0f, -breathe(a, .9f, .5f))
            quake(p, a, .6f)
            // Goutte de venin au dard pendant l'élan.
            if (w > .4f) p.dot(1f - w * 2f, -3f - w * 3f + sway, if (sin(a.t * 12f) > 0f) 'f' else 'g')
            if (h > 0f) { p.move(8, -h, 0f); p.move(9, -h, -h * 2f) }
            ouch(p, a, 2f)
        },

        // ══ Loup ══ 0 patte arrière loin, 1 patte avant loin, 2 patte arrière, 3 patte avant,
        // 4 queue, 5 corps, 6 mâchoire, 7 tête.
        // Repos : souffle, queue qui balance, tête qui guette. Élan : se ramasse tête basse, gronde
        // (mâchoire qui vibre, œil rouge, bave). Coup : bond gueule grande ouverte puis claquement.
        look("wolf", 12f, "wolf_hleg_far@-4,5", "wolf_fleg_far@6,5", "wolf_hleg@-7,5", "wolf_fleg@4,5", "wolf_tail@-11,-2", "wolf_body@-1,-2", "wolf_jaw@11,-1", "wolf_head@8,-4") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Trot (carte) : pattes en diagonale.
            val s = a.walk(9f) * 1.2f
            p.move(0, -s, -max(0f, -s)); p.move(3, -s, -max(0f, -s))
            p.move(1, s, -max(0f, s)); p.move(2, s, -max(0f, s))
            // Coup : pattes avant lancées, pattes arrière qui poussent.
            p.move(1, st * 2f, -arc(st) * 2f); p.move(3, st * 2f, -arc(st) * 2f)
            p.move(0, -st, 0f); p.move(2, -st, 0f)
            p.lift(arc(st) * 2f)
            val br = breathe(a, .8f, .9f)
            val by = -br + w * 1.2f
            p.move(5, st, by)
            // Tête : guette, baisse pendant l'élan, se jette en avant au coup, se relève sous la douleur.
            val hx = -w * 1.5f + st * 3f
            val hy = by + w * 2f - h * 2f + sin(a.t * 1.1f + a.seed) * .6f
            p.move(7, hx, hy)
            // Mâchoire : grondement qui vibre, gueule grande ouverte au bond, claquée à la fin.
            var open = 0f
            if (w > .15f) open = w * 1.4f + max(0f, sin(a.t * 38f)) * w
            if (st > .45f) open = 2.5f
            if (h > 0f) open = max(open, h * 2.5f)
            p.move(6, hx - open * .3f, hy + open)
            // Queue : balance au repos, raide et haute pendant l'élan, basse quand il a mal.
            val tw = sin(a.t * 2.4f + a.seed)
            p.move(4, tw * .7f * (1f - w), by + tw * .5f - w * 2f + h * 2f)
            quake(p, a, .9f)
            // Œil : clignement, rouge pendant l'élan.
            val ex = 10f + hx; val ey = -5f + hy
            if (w > .4f || st > 0f) p.dot(ex, ey, '8')
            else if (a.blink()) p.dot(ex, ey, '3')
            // Bave pendant le grondement.
            if (w > .5f && sin(a.t * 9f) > .6f) p.dot(14f + hx, -1f + hy + open, '5')
            ouch(p, a, 2f)
        },

        // ══ Félin ══ 0 patte arrière loin, 1 patte avant loin, 2 bout de queue, 3 queue, 4 patte arrière,
        // 5 patte avant, 6 corps, 7 mâchoire, 8 tête.
        // Repos : tapi, la longue queue ondule. Élan : se tasse encore, l'arrière-train frétille, le bout
        // de la queue fouette. Coup : bond gueule ouverte, pattes avant tendues.
        look("feline", 12f, "feline_hleg_far@-3,6", "feline_fleg_far@8,6", "feline_tail_tip@-12,-6", "feline_tail@-10,-2", "feline_hleg@-6,6", "feline_fleg@6,6", "feline_body@0,0", "feline_jaw@11,5", "feline_head@10,1") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Marche (carte) : pattes en diagonale.
            val s = a.walk(10f)
            p.move(0, -s, -max(0f, -s)); p.move(5, -s, -max(0f, -s))
            p.move(1, s, -max(0f, s)); p.move(4, s, -max(0f, s))
            // Bond : pattes avant tendues, pattes arrière qui poussent.
            p.lift(arc(st) * 5f)
            p.move(1, st * 3f, -st * 2f); p.move(5, st * 3f, -st * 2f)
            p.move(0, -st * 2f, 0f); p.move(4, -st * 2f, 0f)
            // Corps : souffle, se tasse et frétille pendant l'élan.
            val br = breathe(a, .7f, .8f)
            val wiggle = sin(a.t * 18f) * w * .8f
            val by = -br + w * 1.5f
            p.move(6, wiggle + st, by)
            // Tête : basse pendant l'élan, en avant au coup, en arrière quand elle feule.
            val hx = st * 2f - h
            val hy = by + w - h
            p.move(8, hx, hy)
            var open = 0f
            if (st > .3f) open = 2.5f
            if (h > 0f) open = max(open, h * 2f)
            if (w > .6f) open = max(open, (w - .6f) * 4f)
            p.move(7, hx - open * .3f, hy + open)
            // Queue : ondule lentement, le bout fouette pendant l'élan.
            val tw = sin(a.t * 1.6f + a.seed)
            val flick = sin(a.t * (3f + w * 14f) + a.seed) * (1f + w)
            p.move(3, wiggle + tw * .5f, by * .5f)
            p.move(2, wiggle + tw * 1f + flick, by * .5f - abs(flick) * .5f + h * 2f)
            quake(p, a, .5f)
            // Œil : clignement.
            if (a.blink() && w <= 0f) p.dot(10f + hx, hy, 'r')
            ouch(p, a, 2f)
        },

        // ══ Ours ══ 0 bras loin, 1 bras loin levé, 2 jambe loin, 3 jambe, 4 corps, 5 mâchoire, 6 tête,
        // 7 bras, 8 bras levé.
        // Repos : dressé, se balance lourdement, souffle. Élan : lève les deux bras griffus et rugit.
        // Coup : abat les bras en avant.
        look("bear", 13f, "bear_arm_far@-9,0", "bear_armup_far@-10,-9", "bear_leg_far@-4,11", "bear_leg@4,11", "bear_body@0,2", "bear_jaw@7,-5", "bear_head@4,-9", "bear_arm@9,0", "bear_armup@11,-9") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Marche (carte) : se dandine d'une jambe sur l'autre (sans lever les pieds : en combat
            // `stride` reste figé et un pied en l'air y resterait).
            val s = a.walk(14f)
            p.move(2, s * .8f, 0f); p.move(3, -s * .8f, 0f)
            p.shift(sin(a.t * .9f + a.seed) * .6f + s * .5f, 0f)
            val br = breathe(a, .6f, 1f)
            val by = -br
            p.move(4, st * 2f, by)
            // Bras : pendants au repos, levés pendant l'élan, abattus au coup.
            val up = w > .35f
            if (up) { p.hide(0); p.hide(7) } else { p.hide(1); p.hide(8) }
            val sway = sin(a.t * 1.3f + a.seed) * .6f
            if (up) {
                val rise = (1f - w) * 3f
                p.move(1, -sway, rise + by); p.move(8, sway, rise + by)
            } else {
                p.move(0, -sway, by - w * 6f); p.move(7, sway + st * 3f, by - w * 6f - arc(st) * 3f)
                p.move(0, st * 4f, 0f)
            }
            // Tête et gueule : rugit pendant l'élan, mord au coup.
            val hx = st * 2f - h
            val hy = by - w - h
            p.move(6, hx, hy)
            var open = 0f
            if (w > .2f) open = w * 2f + max(0f, sin(a.t * 30f)) * w
            if (st > .4f) open = 2f
            if (h > 0f) open = max(open, h * 2f)
            p.move(5, hx, hy + open)
            quake(p, a, 1f)
            // Yeux : clignement, rouges pendant l'élan.
            if (w > .4f) { p.dot(0f + hx, -10f + hy, '8'); p.dot(7f + hx, -10f + hy, '8') }
            else if (a.blink()) { p.dot(0f + hx, -10f + hy, 'q'); p.dot(7f + hx, -10f + hy, 'q') }
            ouch(p, a, 1.5f)
        },

        // ══ Plante carnivore ══ 0 feuilles au sol, 1 bas de tige, 2 feuille, 3 haut de tige, 4 gosier,
        // 5 mâchoire du bas, 6 tête (mâchoire du haut).
        // Repos : se balance, la gueule bâille doucement. Élan : recule la tête, gueule grande ouverte
        // qui bave. Coup : se détend et claque.
        look("carnivorous_plant", 8f, "carnivorous_plant_base@0,11", "carnivorous_plant_stem_low@0,5", "carnivorous_plant_leaf@-5,4", "carnivorous_plant_stem_high@0,-2", "carnivorous_plant_mouth@3,-7", "carnivorous_plant_jaw@3,-4", "carnivorous_plant_head@3,-10") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            val sw = sin(a.t * 1.2f + a.seed)
            val hx = sw * 2f - w * 3f + st * 5f - h * 2f
            val hy = sin(a.t * 2.4f + a.seed) * .5f + w
            p.move(1, sw * .5f, 0f)
            p.move(2, sw * .5f, sin(a.t * 1.8f + a.seed) * .6f)
            p.move(3, hx * .45f, hy * .4f)
            // Gueule : bâille au repos, grande ouverte pendant l'élan, claquée au coup.
            var open = max(0f, sin(a.t * .9f + a.seed)) * 1.5f
            if (w > 0f) open = max(open, w * 4f)
            if (st > 0f) open = 0f
            if (h > 0f) open = max(open, h * 2.5f)
            p.move(6, hx, hy - open)
            p.move(5, hx, hy + open * .25f)
            p.move(4, hx, hy - open * .4f)
            quake(p, a, .7f)
            // Bave verte pendant l'élan.
            if (w > .4f) {
                val k = (a.t * 2f) % 1f
                p.dot(6f + hx, -5f + hy + k * 4f, 'f')
            }
            ouch(p, a, 1.5f)
        },

        // ══ Troll ══ 0 bras loin, 1 jambe loin, 2 jambe, 3 corps, 4 mâchoire, 5 tête, 6 massue,
        // 7 bras, 8 massue levée, 9 bras levé.
        // Repos : voûté, souffle lourd et lent, la massue traîne. Élan : lève la massue au-dessus de la
        // tête en grognant. Coup : l'abat devant lui, poussière.
        look("troll", 11f, "troll_arm_far@-3,3", "troll_leg_far@-6,13", "troll_leg@0,13", "troll_body@-3,-3", "troll_jaw@6,-1", "troll_head@6,-6", "troll_club@1,9", "troll_arm@0,2", "troll_club_up@-3,-20", "troll_arm_up@0,-9") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Marche (carte) : pas lourds, les jambes glissent l'une devant l'autre (pieds au sol).
            val s = a.walk(16f)
            p.move(1, s, 0f); p.move(2, -s, 0f)
            p.shift(s * .5f, 0f)
            val br = breathe(a, .45f, 1f)
            val by = -br
            p.move(3, -w + st, by)
            val up = w > .3f
            if (up) { p.hide(6); p.hide(7) } else { p.hide(8); p.hide(9) }
            if (up) {
                val rise = (1f - w) * 4f
                p.move(8, -w, rise + by); p.move(9, -w, rise + by)
            } else {
                val ax = sin(a.t * .8f + a.seed) * .5f + st * 3f
                val ay = by * .5f - w * 8f
                p.move(6, ax, ay); p.move(7, ax, ay)
            }
            p.move(0, sin(a.t * .8f + a.seed + 2f) * .5f, by * .5f)
            // Tête : grogne pendant l'élan, se jette en avant au coup.
            val hx = -w + st * 2f - h
            val hy = by - h
            p.move(5, hx, hy)
            var open = 0f
            if (w > .2f) open = w * 1.5f + max(0f, sin(a.t * 26f)) * w * .7f
            if (st > .5f) open = 1.5f
            if (h > 0f) open = max(open, h * 2f)
            p.move(4, hx, hy + open)
            quake(p, a, 1.2f)
            // Poussière au point d'impact.
            if (st > .5f) {
                val d = (1f - st) * 6f
                p.dot(1f + st * 3f - d, 16f - d * .4f, '4'); p.dot(4f + st * 3f + d, 16f - d * .4f, '5')
                p.dot(2f + st * 3f - d * .5f, 15f - d * .6f, '5')
            }
            if (a.blink() || h > 0f) p.dot(5f + hx, -6f + hy, 'e')
            ouch(p, a, 1f)
        },

        // ══ Gobelin ══ 0 bras loin, 1 jambe loin, 2 jambe, 3 corps, 4 tête, 5 poignard, 6 bras.
        // Repos : sautille sur place, ricane par moments. Élan : se tasse, poignard levé en arrière,
        // ricane de plus belle. Coup : bondit et poignarde.
        look("goblin", 6f, "goblin_arm_far@-3,3", "goblin_leg_far@-2,8", "goblin_leg@1,8", "goblin_body@0,2", "goblin_head@0,-5", "goblin_dagger@6,-1", "goblin_arm@4,3") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            val hop = abs(sin(a.t * 3.6f + a.seed)) * (1f - w)
            p.lift(hop * 2f + arc(st) * 3f)
            val s = a.walk(7f)
            p.move(1, s, -hop * .6f); p.move(2, -s, -hop * .6f)
            // Se tasse pendant l'élan.
            val cy = w * 1.5f
            p.move(3, 0f, cy); p.move(0, 0f, cy)
            // Ricane : la tête tressaute, la bouche s'ouvre.
            val laugh = sin(a.t * .9f + a.seed) > .5f || w > .3f
            val shake = if (laugh) sin(a.t * 28f) * .6f else 0f
            val hx = shake + st * 1.5f - h
            val hy = cy + (if (laugh) abs(shake) else 0f)
            p.move(4, hx, hy)
            if (laugh) { p.dot(1f + hx, -2f + hy, '7'); p.dot(2f + hx, -2f + hy, '7') }
            // Poignard : levé en arrière pendant l'élan, planté en avant au coup.
            val dx = -w * 3f + st * 4f; val dy = -w * 3f + cy + st
            p.move(5, dx, dy); p.move(6, dx * .6f, dy * .6f)
            quake(p, a, .5f)
            if (a.blink() || h > 0f) p.dot(1f + hx, -6f + hy, 'e')
            ouch(p, a, 1.5f)
        }
    )
}
