package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.survivor.SvLook
import com.Atom2Universe.app.games.survivor.SvPen
import com.Atom2Universe.app.games.survivor.SvPose
import com.Atom2Universe.app.games.survivor.look
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/** Morts-vivants, pirates, démons et extraterrestres du Donjon, second lot. */
internal object DgFoesB {

    // ── Petits gestes communs (de l'arithmétique seulement : ça tourne à chaque image) ──

    /** Sursaut après un coup : recul et frisson. */
    private fun ouch(p: SvPen, a: SvPose, back: Float = 2f) {
        if (a.hurt > 0f) p.shift(-a.hurt * back + sin(a.t * 80f) * a.hurt * .7f, -a.hurt)
    }

    /** Tremblement qui grandit pendant la préparation d'une attaque. */
    private fun quake(p: SvPen, a: SvPose, k: Float = 1f) {
        if (a.windup > 0f) p.shift(sin(a.t * 75f) * a.windup * k, 0f)
    }

    /** Respiration au repos, de 0 à [amp]. */
    private fun breathe(a: SvPose, hz: Float, amp: Float): Float = (a.bob(hz) + 1f) * .5f * amp

    /** Deux jambes qui alternent pendant la marche (n'agit que si la créature avance). */
    private fun stride(p: SvPen, a: SvPose, back: Int, front: Int, period: Float, amp: Float) {
        val s = a.walk(period)
        p.move(back, -s * amp, -max(0f, -s) * amp)
        p.move(front, s * amp, -max(0f, s) * amp)
    }

    val looks: List<SvLook> = listOf(

        // ══ Squelette ════════════════════════════════════════════════════════════════════
        // 0 bouclier, 1 jambe arrière, 2 cage, 3 jambe avant, 4 crâne, 5 mâchoire,
        // 6 bras levé, 7 épée droite, 8 épée abattue, 9 bras au repos.
        look("skeleton", 7f, "skeleton_shield@-5,2", "skeleton_leg@-2,9", "skeleton_ribs@0,1", "skeleton_leg@1,9", "skeleton_skull@1,-9", "skeleton_jaw@2,-4", "skeleton_armup@5,-3", "skeleton_sword@7,-1", "skeleton_slash@12,3", "skeleton_arm@6,2") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            stride(p, a, 1, 3, 9f, 1.5f)
            val br = breathe(a, .8f, .7f)
            // Le haut du corps respire, les os se disloquent un peu sous un coup.
            p.move(2, 0f, -br * .5f - h)
            val sx = -h * 2f; val sy = -br - h * 3f
            p.move(4, sx, sy)
            val clack = max(0f, sin(a.t * (6f + 22f * w) + a.seed)) * (1f + w) + h * 2f
            p.move(5, sx * .5f, sy + clack)
            p.move(0, -h * 2f, -br * .5f + h)
            if (w > .15f) {
                // Élan : bras levé, épée au-dessus du crâne, recul sur la jambe arrière.
                p.hide(9); p.hide(8)
                p.move(6, 0f, -br)
                p.move(7, 0f, -9f - br - w)
                p.shift(-w * 1.5f, 0f)
                quake(p, a, .7f)
            } else if (st > 0f) {
                // Le coup : l'épée s'abat à l'horizontale, le corps plonge en avant.
                p.hide(6); p.hide(7)
                p.move(8, 0f, -br * .5f)
                p.move(9, 0f, -br * .5f)
                p.shift(st * 1.5f, st)
            } else {
                p.hide(6); p.hide(8)
                p.move(7, h * 2f, -br * .5f - h)
                p.move(9, h * 2f, -br * .5f - h)
            }
            // Les yeux : braises qui brûlent plus fort pendant l'élan, éteintes sous le coup.
            val eye = if (h > .3f) '0' else if (w > .15f && sin(a.t * 30f) > 0f) 'b' else '9'
            p.dot(0f + sx, -9f + sy, eye); p.dot(4f + sx, -9f + sy, eye)
            ouch(p, a, 1.5f)
        },

        // ══ Zombie ═══════════════════════════════════════════════════════════════════════
        // 0 bras arrière, 1 jambe arrière, 2 torse, 3 jambe avant, 4 tête, 5 bras avant.
        look("zombie", 7f, "zombie_arm_far@6,1", "zombie_leg@-3,9", "zombie_torso@-2,2", "zombie_leg@0,9", "zombie_head@4,-5", "zombie_arm@5,2") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Démarche traînante : la jambe avant avance, la jambe arrière glisse sans se lever.
            val s = a.walk(14f)
            p.move(3, s * 1.5f, -max(0f, s) * 1.5f)
            p.move(1, -abs(s) * 1.5f, 0f)
            p.lift(max(0f, s) * .7f)
            val sway = sin(a.t * 1.3f + a.seed) * .8f
            val br = breathe(a, .6f, .6f)
            // Tête penchée qui dodeline ; elle part en arrière sous un coup.
            var hx = sway * .7f - h * 2f; var hy = max(0f, -s) + br * .5f - h
            p.move(2, sway * .3f, br * .3f)
            val armY = sin(a.t * 2.2f + a.seed) * .7f
            if (w > 0f) {
                // Élan : bras qui se lèvent, recul, gémissement (bouche grande ouverte).
                p.move(5, -w, -3f * w + armY); p.move(0, -w, -3.5f * w - armY)
                hx -= w; hy -= w
                p.shift(-w * 1.5f, 0f)
                quake(p, a, .6f)
                p.dot(4f + hx, -2f + hy, '0'); p.dot(6f + hx, -2f + hy, '0'); p.dot(5f + hx, -1f + hy, '7')
            } else if (st > 0f) {
                // Les bras s'abattent sur la proie.
                p.move(5, st * 2f, st * 2f); p.move(0, st * 2f, st * 1.5f)
                hx += st; hy += st
                p.shift(st * 1.5f, 0f)
            } else {
                p.move(5, sway * .5f, armY); p.move(0, sway * .5f, -armY)
            }
            p.move(4, hx, hy)
            ouch(p, a, 1.5f)
        },

        // ══ Vampire ══════════════════════════════════════════════════════════════════════
        // 0-1 cape (deux plis qui alternent), 2 jambes, 3 corps, 4 tête, 5 bras au repos,
        // 6 bras levé griffes ouvertes, 7 bras tendu qui griffe.
        look("vampire", 8f, "vampire_cape_a@-3,2", "vampire_cape_b@-3,2", "vampire_legs@0,10", "vampire_body@0,2", "vampire_head@2,-8", "vampire_arm@0,2", "vampire_armup@5,-5", "vampire_claw@6,1") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            val br = breathe(a, .7f, .6f)
            // La cape ondule : deux plis qui alternent, un peu plus vite pendant l'élan.
            if (sin(a.t * (3f + 8f * w) + a.seed) > 0f) p.hide(1) else p.hide(0)
            val flare = -w * 1.5f + st * .5f
            p.move(0, flare, -br * .3f); p.move(1, flare, -br * .3f)
            p.move(3, 0f, -br * .4f)
            p.move(4, -h * 1.5f, -br * .6f - h)
            p.lift(abs(a.walk(12f)) * .8f)
            if (w > .15f) {
                // Élan : se cabre, griffe levée, les yeux s'allument.
                p.hide(5); p.hide(7)
                p.move(6, 0f, -br * .4f - w)
                p.shift(-w * 1.5f, 0f)
                quake(p, a, .5f)
                if (sin(a.t * 24f) > 0f) { p.dot(3f - h * 1.5f, -8f - br * .6f, 'b') }
            } else if (st > 0f) {
                // La griffe fend l'air vers l'avant.
                p.hide(5); p.hide(6)
                p.move(7, st, -br * .4f)
                p.shift(st * 2f, 0f)
                p.dot(14f + st * 2f, -2f, '6'); p.dot(15f + st * 2f, 0f, '6')
            } else {
                p.hide(6); p.hide(7)
                p.move(5, sin(a.t * 1.1f + a.seed) * .5f, -br * .4f)
                if (a.blink() && h <= 0f) { p.dot(3f, -8f - br * .6f, '4'); p.dot(4f, -8f - br * .6f, '4') }
            }
            ouch(p, a, 1.5f)
        },

        // ══ Démon ════════════════════════════════════════════════════════════════════════
        // 0-1 aile (haute / basse), 2 queue, 3 jambe arrière, 4 corps, 5 jambe avant, 6 tête,
        // 7 trident dressé, 8 trident pointé, 9 bras.
        look("demon", 10f, "demon_wingup@-7,-7", "demon_wingdn@-7,-7", "demon_tail@-8,5", "demon_leg@-2,11", "demon_body@0,2", "demon_leg@2,11", "demon_head@3,-9", "demon_trident@10,0", "demon_thrust@8,3", "demon_arm@6,1") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            stride(p, a, 3, 5, 10f, 1.5f)
            val br = breathe(a, 1f, .7f)
            // Petites ailes de cuir : battement lent au repos, frénétique pendant l'élan.
            val flap = sin(a.t * (4f + 14f * w) + a.seed)
            if (flap > 0f) p.hide(1) else p.hide(0)
            p.move(0, 0f, -br * .5f); p.move(1, 0f, -br * .5f)
            // Queue fourchue qui fouette.
            val lash = sin(a.t * 2.6f + a.seed * .7f)
            p.move(2, lash * .8f, -abs(lash) * 1.2f)
            p.move(4, 0f, -br * .4f)
            p.move(6, -h * 1.5f, -br * .7f - h)
            if (w > 0f) {
                // Élan : trident brandi, le démon se cabre et les braises jaillissent.
                p.hide(8)
                p.move(7, -w, -4f * w - br * .4f)
                p.move(9, -w * .5f, -3f * w - br * .4f)
                p.move(6, -w, -w)
                p.shift(-w * 2f, 0f)
                quake(p, a, .8f)
                if (sin(a.t * 26f) > 0f) { p.dot(3f - w, -10f - br * .7f - w, '6'); p.dot(4f - w, -10f - br * .7f - w, '6') }
            } else if (st > 0f) {
                // Le coup : trident pointé droit devant.
                p.hide(7)
                p.move(8, st * 2f, 0f)
                p.move(9, st * 1.5f, 1f)
                p.shift(st * 2.5f, 0f)
            } else {
                p.hide(8)
                p.move(7, 0f, -br * .4f)
                p.move(9, 0f, -br * .4f)
            }
            // Braises qui montent autour de lui.
            for (k in 0 until 3) {
                val f = (a.t * (.7f + k * .23f) + k * .37f + (a.seed and 7) * .11f) % 1f
                p.dot(-8f + k * 7f + sin(f * 7f + k) * 1.5f, 8f - f * 24f, if (f < .5f) 'b' else 'a')
            }
            ouch(p, a, 1.5f)
        },

        // ══ Matelot pirate ═══════════════════════════════════════════════════════════════
        // 0 nœud du bandana, 1 jambe arrière, 2 torse, 3 jambe avant, 4 tête,
        // 5 bras levé, 6 sabre, 7 sabre abattu, 8 bras.
        look("pirate", 7f, "pirate_knot@-4,-8", "pirate_leg@-2,9", "pirate_torso@0,2", "pirate_leg@1,9", "pirate_head@2,-7", "pirate_armup@5,-3", "pirate_cutlass@9,-1", "pirate_slash@12,3", "pirate_arm@7,1") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            stride(p, a, 1, 3, 9f, 1.5f)
            // Il se dandine d'un pied sur l'autre, comme sur un pont qui roule.
            val roll = sin(a.t * 1.8f + a.seed)
            val br = breathe(a, .9f, .6f)
            p.move(2, 0f, -br * .4f)
            p.move(4, roll * .4f - h * 1.5f, -br * .7f - h)
            // Les pans du bandana flottent au vent.
            p.move(0, -abs(sin(a.t * 5f + a.seed)) * 1.2f - h * 1.5f, sin(a.t * 3.7f) * .6f - br * .7f - h)
            if (w > .15f) {
                p.hide(7); p.hide(8)
                p.move(5, 0f, -br * .4f)
                p.move(6, -1f, -9f - br * .4f - w)
                p.shift(-w * 1.5f, 0f)
                quake(p, a, .6f)
            } else if (st > 0f) {
                p.hide(5); p.hide(6)
                p.shift(st * 2f, st * .5f)
            } else {
                p.hide(5); p.hide(7)
                p.move(6, roll * .3f, -br * .4f)
                p.move(8, roll * .3f, -br * .4f)
            }
            if (a.blink() && h <= 0f) { p.dot(4f + roll * .4f, -7f - br * .7f, 's'); p.dot(5f + roll * .4f, -7f - br * .7f, 's') }
            ouch(p, a, 1.5f)
        },

        // ══ Brute pirate ═════════════════════════════════════════════════════════════════
        // 0 ancre dans le dos, 1 jambe arrière, 2 corps, 3 jambe avant, 4 tête,
        // 5 ancre abattue, 6 bras qui l'abat, 7 bras au repos.
        look("pirate_brute", 10f, "pirate_brute_anchor@-5,-6", "pirate_brute_leg@-3,11", "pirate_brute_body@-1,2", "pirate_brute_leg@2,11", "pirate_brute_head@4,-7", "pirate_brute_slam@10,7", "pirate_brute_armslam@6,1", "pirate_brute_arm@4,2") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            stride(p, a, 1, 3, 12f, 1.5f)
            // Grosse respiration : le torse se gonfle, la tête et l'ancre suivent.
            val br = breathe(a, .55f, 1f)
            p.move(2, 0f, -br * .5f)
            p.move(4, -h * 1.5f, -br - h)
            if (w > 0f) {
                // Élan : l'ancre monte au-dessus de l'épaule, il se penche en arrière.
                p.hide(5); p.hide(6)
                p.move(0, -2f * w, -br - 4f * w)
                p.move(7, -w, -br - w)
                p.move(4, -w, 0f)
                p.shift(-w * 2f, 0f)
                quake(p, a, 1f)
            } else if (st > 0f) {
                // L'ancre s'abat devant lui ; le sol vole en éclats.
                p.hide(0); p.hide(7)
                p.move(4, st, st)
                p.shift(st * 2f, 0f)
                val d = 1f - st
                p.dot(14f + d * 4f, 13f - d * 3f, 's'); p.dot(19f + d * 3f, 12f - d * 4f, 'r'); p.dot(16f + d * 5f, 11f - d * 5f, 's')
            } else {
                p.hide(5); p.hide(6)
                p.move(0, 0f, -br)
                p.move(7, 0f, -br * .5f)
            }
            if (a.blink() && h <= 0f) { p.dot(4f, -8f - br, 's'); p.dot(7f, -8f - br, 's') }
            ouch(p, a, 1f)
        },

        // ══ Capitaine pirate ═════════════════════════════════════════════════════════════
        // 0 jambe arrière, 1 jambe avant, 2 manteau, 3 tête, 4 tricorne, 5 bras au crochet,
        // 6 bras levé, 7 sabre, 8 sabre abattu, 9 bras au sabre.
        look("pirate_captain", 8f, "pirate_captain_leg@0,11", "pirate_captain_leg@2,11", "pirate_captain_coat@0,4", "pirate_captain_head@3,-5", "pirate_captain_hat@2,-12", "pirate_captain_hook@5,5", "pirate_captain_armup@4,-3", "pirate_captain_sabre@8,-2", "pirate_captain_slash@11,2", "pirate_captain_arm@6,1") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            stride(p, a, 0, 1, 10f, 1.2f)
            val br = breathe(a, .7f, .6f)
            p.move(2, 0f, -br * .4f)
            // La tête et le chapeau : le chapeau suit avec un peu de retard, il saute sous un coup.
            val nod = sin(a.t * 1.2f + a.seed) * .5f
            p.move(3, nod * .4f - h * 1.5f, -br * .7f - h)
            p.move(4, nod * .6f - h * 2.5f, -br * .7f - h * 3f)
            // Le crochet menace en petits cercles.
            p.move(5, sin(a.t * 2.3f) * .6f, -br * .4f + sin(a.t * 2.3f + 1.5f) * .6f)
            if (w > .15f) {
                p.hide(8); p.hide(9)
                p.move(6, 0f, -br * .4f)
                p.move(7, -1f, -8f - br * .4f - w)
                p.move(5, w, -w)
                p.shift(-w * 1.5f, 0f)
                quake(p, a, .6f)
            } else if (st > 0f) {
                p.hide(6); p.hide(7)
                p.shift(st * 2f, st * .5f)
            } else {
                p.hide(6); p.hide(8)
                p.move(7, 0f, -br * .4f)
                p.move(9, 0f, -br * .4f)
            }
            if (a.blink() && h <= 0f) {
                val by = -7f - br * .7f
                p.dot(2f + nod * .4f, by, 's'); p.dot(5f + nod * .4f, by, 's'); p.dot(6f + nod * .4f, by, 's')
            }
            ouch(p, a, 1.5f)
        },

        // ══ Éclaireur extraterrestre ═════════════════════════════════════════════════════
        // 0 jambe arrière, 1 corps, 2 jambe avant, 3 bras au pistolet, 4 grosse tête.
        look("alien_scout", 6f, "alien_scout_leg@0,8", "alien_scout_body@0,2", "alien_scout_leg@2,8", "alien_scout_arm@5,2", "alien_scout_head@0,-6") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            stride(p, a, 0, 2, 6f, 1.2f)
            p.lift(abs(a.walk(6f)) * .6f)
            val br = breathe(a, 1.1f, .6f)
            // La grosse tête dodeline sur son cou trop fin.
            val tilt = sin(a.t * 1.7f + a.seed) * .6f
            p.move(4, tilt - h * 1.5f, -br - h)
            p.move(1, 0f, -br * .4f)
            if (w > 0f) {
                // Il vise : le bras se lève un peu, la bouche du pistolet se charge.
                p.move(3, -w * .5f, -w - br * .4f)
                quake(p, a, .4f)
                val glow = if (sin(a.t * (12f + 30f * w)) > 0f) 'g' else 'f'
                p.dot(8f - w * .5f, 1f - w - br * .4f, glow)
                if (w > .5f) p.dot(9f - w * .5f, 1f - w - br * .4f, 'c')
            } else if (st > 0f) {
                // Le tir : recul et éclair vert.
                p.move(3, -st * 1.5f, -st)
                p.shift(-st * 1.5f, 0f)
                for (k in 0 until 4) p.dot(9f + k * 2f + (1f - st) * 6f, 1f - st, if (k % 2 == 0) 'f' else 'g')
            } else {
                p.move(3, 0f, -br * .4f)
            }
            ouch(p, a, 1.5f)
        },

        // ══ Rampant extraterrestre ═══════════════════════════════════════════════════════
        // 0-2 pattes du côté caché, 3 carapace, 4 tête, 5-6 mandibules, 7-9 pattes du côté visible.
        look("alien_crawler", 11f, "alien_crawler_legfar@-8,4", "alien_crawler_legfar@-1,4", "alien_crawler_legfar@6,4", "alien_crawler_shell@-3,-2", "alien_crawler_head@8,-1", "alien_crawler_jawup@12,0", "alien_crawler_jawdn@12,2", "alien_crawler_leg@-11,4", "alien_crawler_leg@-4,4", "alien_crawler_leg@3,4") { p, a ->
            // Les pattes de derrière sont tournées vers l'arrière.
            p.flip(0); p.flip(7)
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Six pattes en vague : chacune se lève à son tour (marche), frémit au repos.
            for (k in 0 until 6) {
                val i = if (k < 3) k else k + 4
                val ph = a.stride * .5f + k * 1.05f + (if (k < 3) 3.1f else 0f)
                val step = sin(ph)
                val twitch = sin(a.t * 9f + k * 2.3f + a.seed) * .3f
                p.move(i, step * 1.2f - h * (if (k % 2 == 0) 1f else -1f), -max(0f, step) * 1.5f + twitch)
            }
            val br = breathe(a, 1.3f, .5f)
            p.move(3, 0f, -br)
            // Mandibules qui claquent : vite pendant l'élan, grande ouverture au moment de mordre.
            val click = max(0f, sin(a.t * (5f + 25f * w) + a.seed)) * (.6f + w)
            val rear = w * 2f
            p.move(4, w * .5f, -br * .5f - rear)
            p.move(5, w * .5f, -br * .5f - rear - click - st * 1.5f + h)
            p.move(6, w * .5f, -br * .5f - rear + click + st * 1.5f - h)
            p.move(3, 0f, -w)
            if (w > 0f) {
                p.shift(-w * 2f, 0f)
                quake(p, a, .7f)
            }
            if (st > 0f) p.shift(st * 3f, 0f)
            // Yeux qui pulsent.
            if (sin(a.t * 3f + a.seed) > .7f || w > .4f) { p.dot(8f + w * .5f, -2f - br * .5f - rear, 'c') }
            ouch(p, a, 1.5f)
        },

        // ══ Flotteur extraterrestre ══════════════════════════════════════════════════════
        // 0-3 tentacules, 4 cloche-cerveau, 5 œil unique.
        look("alien_floater", 9f, "alien_floater_tentacle_a@-6,5", "alien_floater_tentacle_b@-2,5", "alien_floater_tentacle_a@2,5", "alien_floater_tentacle_b@6,5", "alien_floater_bell@0,-6", "alien_floater_eye@2,-4") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Il flotte : la cloche se contracte et se relâche, les tentacules ondulent en décalé.
            val pulse = sin(a.t * 2.2f + a.seed)
            p.lift(7.5f + a.bob(.8f, 1.5f) + max(0f, pulse) * .7f)
            for (i in 0 until 4) {
                val k = sin(a.t * 3f + i * 1.3f + a.seed)
                val up = max(0f, pulse) * 1.2f + w * 2.5f
                p.move(i, k * .9f - w * (1.5f - i * .5f) + st * (i + 1) * 1.2f, -up + abs(k) * .5f - st * i * .8f)
            }
            p.move(4, 0f, -max(0f, pulse) * .5f + w * .5f)
            // L'œil suit la cible ; il s'illumine pendant l'élan.
            val ex = a.aimX * .6f; val ey = a.aimY * .6f - max(0f, pulse) * .5f + w * .5f
            p.move(5, ex - 1f, ey)
            if (w > 0f) {
                quake(p, a, .5f)
                if (sin(a.t * (16f + 30f * w)) > 0f) { p.dot(2f + ex, -5f + ey, 'b'); p.dot(3f + ex, -4f + ey, 'b') }
                p.dot(-6f + sin(a.t * 9f) * 6f, -14f - w * 2f, 'v')
            }
            if (st > 0f) {
                p.shift(st * 2f, 0f)
                p.dot(9f + (1f - st) * 5f, -4f, 'v'); p.dot(11f + (1f - st) * 7f, -3f, 'k')
            }
            if ((a.blink() && w <= 0f) || h > .4f) {
                p.hide(5)
                p.dot(0f, -4f, '0'); p.dot(1f, -4f, '0'); p.dot(2f, -4f, '0'); p.dot(3f, -4f, '0')
            }
            ouch(p, a, 1.5f)
        },

        // ══ Pantin du nécromancien (allié du héros) ══════════════════════════════════════
        // 0 bras arrière, 1 jambe arrière, 2 capuche, 3 robe au talisman, 4 jambe avant,
        // 5 masque d'os, 6 bras avant.
        look("puppet", 6f, "puppet_arm@-4,3", "puppet_leg@-1,8", "puppet_hood@0,-5", "puppet_robe@0,3", "puppet_leg@2,8", "puppet_mask@2,-4", "puppet_arm@4,3") { p, a ->
            val w = a.windup; val st = a.strike; val h = a.hurt
            // Il flotte, tenu par des fils invisibles : les membres ballottent mollement.
            val bob = a.bob(.9f, 1f)
            p.lift(3f + bob)
            val sw = sin(a.t * 2.1f + a.seed)
            val sw2 = sin(a.t * 2.1f + a.seed + 1.7f)
            p.move(0, sw * .8f - h * 1.5f, -abs(sw) * .5f)
            p.move(6, sw2 * .8f + h * 1.5f, -abs(sw2) * .5f)
            p.move(1, sw2 * .6f, 0f); p.move(4, sw * .6f, 0f)
            // La tête penche d'un côté puis de l'autre, par à-coups de marionnette.
            val tilt = if (sin(a.t * .9f + a.seed) > 0f) .5f else -.5f
            p.move(2, tilt, 0f); p.move(5, tilt, -h)
            if (w > 0f) {
                // Élan : les bras se lèvent d'un coup sec, le talisman et les yeux s'embrasent.
                val jerk = if (w > .3f) 1f else w / .3f
                p.move(0, 0f, -3f * jerk); p.move(6, 0f, -3f * jerk)
                p.lift(w * 1.5f)
                quake(p, a, .4f)
                val c = if (sin(a.t * 30f) > 0f) '6' else 'k'
                p.dot(0f, 2f, c); p.dot(tilt, -5f, c); p.dot(3f + tilt, -5f, c)
            } else if (st > 0f) {
                // Le coup : le bras avant fouette vers l'avant.
                p.move(6, st * 3f, -st * 2f)
                p.shift(st * 2f, 0f)
            }
            // Une étincelle turquoise monte du talisman.
            val f = (a.t * .8f + (a.seed and 7) * .13f) % 1f
            p.dot(sin(f * 8f + a.seed) * 1.5f, 2f - f * 10f, if (f < .6f) 'v' else 'u')
            ouch(p, a, 1.5f)
        }
    )
}
