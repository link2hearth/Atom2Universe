package com.Atom2Universe.app.games.survivor

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Créatures et décors des thèmes Prairie, Crypte, Fournaise et Abysse. */
object SvFoesA {

    // ── Petits gestes communs (de l'arithmétique seulement : ça tourne pour chaque créature à chaque image) ──

    /** Sursaut après un coup : recul, frisson, petit saut. */
    private fun ouch(p: SvPen, a: SvPose, back: Float = 2f) {
        if (a.hurt > 0f) p.shift(-a.hurt * back + sin(a.t * 80f) * a.hurt * .7f, -a.hurt)
    }

    /** Tremblement qui grandit pendant la préparation d'une attaque. */
    private fun quake(p: SvPen, a: SvPose, k: Float = 1f) {
        if (a.windup > 0f) p.shift(sin(a.t * 75f) * a.windup * k, 0f)
    }

    /** Point d'alerte qui clignote de plus en plus vite pendant la préparation. */
    private fun alarm(p: SvPen, a: SvPose, x: Float, y: Float, c: Char) {
        if (a.windup > .05f && sin(a.t * (14f + a.windup * 36f)) > -.2f) p.dot(x, y, c)
    }

    /** Respiration au repos, de 0 à [amp] : jamais sous l'ombre. */
    private fun breathe(a: SvPose, hz: Float, amp: Float): Float = (a.bob(hz) + 1f) * .5f * amp

    /** Bulle ou étincelle qui monte puis renaît, décalée par individu. */
    private fun rise(p: SvPen, a: SvPose, x: Float, y: Float, h: Float, speed: Float, c: Char) {
        val k = ((a.t * speed + (a.seed and 7) * .37f) % 1f)
        p.dot(x + sin(k * 9f + a.seed) * 1f, y - k * h, c)
    }

    val looks: List<SvLook> = listOf(

        // ══ Prairie ══════════════════════════════════════════════════════════════════════

        // Gelée verte : bondit, s'écrase au sol, les yeux suivent le joueur.
        look("jelly", 6f, "meadow_jelly_body@0,0", "meadow_jelly_flat@0,1", "meadow_jelly_eyes@1,0") { p, a ->
            val hop = abs(sin(a.stride * .2f))
            val low = hop < .3f || a.hurt > .5f
            if (low) p.hide(0) else p.hide(1)
            p.lift(hop * 4f + breathe(a, 1.3f, .6f))
            val ex = a.aimX; val ey = (if (low) 2f else 0f) + a.aimY
            p.move(2, ex, ey)
            if (a.blink() || a.hurt > 0f) {
                p.hide(2)
                p.dot(-2f + ex, ey, '0'); p.dot(-1f + ex, ey, '0'); p.dot(2f + ex, ey, '0'); p.dot(3f + ex, ey, '0')
            }
            p.dot(1f + ex, 2f + ey, '0')
            if (!low) { p.dot(-4f, 0f, 'g'); p.dot(-3f, -1f, 'g') }
            ouch(p, a)
        },

        // Grosse gelée rose : bonds lourds, tremblote ; se coupe en deux gouttelettes.
        look("jellybig", 9f, "meadow_jellybig_body@0,0", "meadow_jellybig_flat@0,1", "meadow_jellybig_eyes@1,-1") { p, a ->
            val hop = abs(sin(a.stride * .13f))
            val low = hop < .3f || a.hurt > .5f
            if (low) p.hide(0) else p.hide(1)
            p.lift(hop * 3f + breathe(a, 1f, .8f))
            p.shift(sin(a.t * 7f + a.stride * .3f) * .4f, 0f)
            val ex = a.aimX; val ey = (if (low) 3f else 0f) + a.aimY
            p.move(2, ex, ey)
            if (a.blink() || a.hurt > 0f) {
                p.hide(2)
                p.dot(-2f + ex, -1f + ey, '0'); p.dot(-1f + ex, -1f + ey, '0'); p.dot(3f + ex, -1f + ey, '0'); p.dot(4f + ex, -1f + ey, '0')
            }
            p.dot(1f + ex, 2f + ey, '7'); p.dot(2f + ex, 2f + ey, '7')
            if (!low) { p.dot(-5f, -3f, '6'); p.dot(-6f, -2f, '6') }
            ouch(p, a)
        },

        // Gouttelette rose : petits bonds pressés.
        look("jellymini", 3f, "meadow_jellymini_body@0,0") { p, a ->
            val hop = abs(sin(a.stride * .35f))
            p.lift(hop * 3f + breathe(a, 2f, .5f))
            val ex = a.aimX * .6f
            if (!a.blink() && a.hurt <= 0f) { p.dot(-1f + ex, 0f, '0'); p.dot(1f + ex, 0f, '0') }
            ouch(p, a, 1.5f)
        },

        // Coccinelle : trois pattes qui trottent, tête qui dodeline, antennes.
        look("ladybug", 5f, "meadow_ladybug_leg@-3,5", "meadow_ladybug_leg@0,5", "meadow_ladybug_leg@3,5", "meadow_ladybug_shell@-1,0", "meadow_ladybug_head@5,1") { p, a ->
            val s = a.walk(5f)
            val up = max(0f, s); val dn = max(0f, -s)
            p.move(0, s, -up); p.move(1, -s, -dn); p.move(2, s, -up)
            p.lift(abs(s) * .6f + breathe(a, 2f, .4f))
            val hy = s * .5f
            p.move(4, 0f, hy)
            p.dot(7f, -3f + hy, '0'); p.dot(8f, -4f + hy, '0')
            if (a.blink()) p.dot(5f, hy, '2')
            ouch(p, a)
        },

        // Frelon : ailes qui battent, vol qui flotte, abdomen qui pompe.
        look("hornet", 5f, "meadow_hornet_tail@-3,0", "meadow_hornet_head@3,-1", "meadow_hornet_wingdn@-3,-3", "meadow_hornet_wingup@-2,-5") { p, a ->
            if (sin(a.t * 45f) > 0f) p.hide(2) else p.hide(3)
            p.lift(5f + a.bob(2.2f, 1.5f))
            val pump = sin(a.t * 6f + a.seed) * .7f
            p.move(0, 0f, pump)
            p.dot(-8f, pump, '0')
            p.dot(0f, 2f + pump * .5f, '0'); p.dot(2f, 2f, '0')
            ouch(p, a)
        },

        // Champignon : se dandine, gonfle son chapeau en tremblant, puis crache ses spores.
        look("shroom", 8f, "meadow_shroom_stem@0,4", "meadow_shroom_face@0,4", "meadow_shroom_cap@0,-3", "meadow_shroom_puff@0,-4") { p, a ->
            val w = a.windup; val st = a.strike
            val hop = abs(a.walk(12f))
            p.lift(hop * 1.5f + breathe(a, 1f, .4f))
            if (w > .35f || st > .5f) p.hide(2) else p.hide(3)
            val sway = sin(a.t * 1.6f + a.seed) * .8f * (1f - w)
            p.move(2, sway, -hop * .5f)
            p.move(3, sway, -w * 1.5f - st * 2f)
            quake(p, a, 1.2f)
            if (w > .2f) {
                p.dot(-6f, -10f - w * 2f, if (sin(a.t * 20f) > 0f) 'g' else 'b')
                p.dot(5f, -11f - w * 2f, if (sin(a.t * 17f) > 0f) 'b' else 'g')
                p.dot(-2f, 2f, 'c'); p.dot(2f, 2f, 'c')
            }
            alarm(p, a, 0f, -12f - w * 2f, 'b')
            if (st > 0f) {
                p.shift(-st * 2f, 0f)
                p.dot(9f + (1f - st) * 6f, -5f, 'g'); p.dot(10f + (1f - st) * 8f, -8f, 'b'); p.dot(8f + (1f - st) * 7f, -2f, 'g')
            }
            if (a.blink()) { p.dot(-2f, 2f, 'c'); p.dot(2f, 2f, 'c'); p.dot(-2f, 3f, 'c'); p.dot(2f, 3f, 'c') }
            ouch(p, a)
        },

        // Sanglier : trot en diagonale ; gratte le sol tête basse, œil rouge, puis fonce au galop.
        look("boar", 9f, "meadow_boar_leg@-7,5", "meadow_boar_leg@-4,5", "meadow_boar_leg@1,5", "meadow_boar_leg@4,5", "meadow_boar_body@-2,0", "meadow_boar_head@7,-1") { p, a ->
            val w = a.windup; val run = a.strike
            val s = a.walk(if (run > 0f) 5f else 8f)
            val up = max(0f, s) * 1.5f; val dn = max(0f, -s) * 1.5f
            p.move(0, s * 1.5f, -up); p.move(3, s * 1.5f, -up)
            p.move(1, -s * 1.5f, -dn); p.move(2, -s * 1.5f, -dn)
            p.lift(abs(s) * .6f + breathe(a, 1.2f, .5f))
            if (w > 0f) {
                val scr = sin(a.t * 22f)
                p.move(3, scr * 2f * w, -abs(scr) * 2f * w)
                p.move(5, w, 2f * w); p.move(4, 0f, w)
                if (scr < -.5f) { p.dot(1f, 8f, 's'); p.dot(-1f, 7f, 'r') }
                if (sin(a.t * 9f) > .3f) p.dot(12f + w, 1f + 2f * w, '5')
                alarm(p, a, 6f + w, -2f + 2f * w, '8')
                quake(p, a, .8f)
            }
            if (run > 0f) {
                p.move(5, run, 1.5f * run)
                p.move(0, -2f * run, 0f); p.move(1, -2f * run, 0f); p.move(2, 2f * run, 0f); p.move(3, 2f * run, 0f)
                p.dot(-11f - (1f - run) * 4f, 5f, 's'); p.dot(-13f - (1f - run) * 5f, 3f, 'r')
            }
            ouch(p, a)
        },

        // Lucane : trois pattes lentes, mandibules qui s'ouvrent et se ferment.
        look("stag", 12f, "meadow_stag_leg@-6,5", "meadow_stag_leg@-1,5", "meadow_stag_leg@4,5", "meadow_stag_shell@-2,0", "meadow_stag_head@8,1", "meadow_stag_jawup@14,-1", "meadow_stag_jawdn@14,4") { p, a ->
            val s = a.walk(11f)
            p.move(0, s, -max(0f, s)); p.move(1, -s, -max(0f, -s)); p.move(2, s, -max(0f, s))
            p.lift(abs(s) * .4f + breathe(a, .8f, .6f))
            val open = (sin(a.t * 2.2f + a.seed) + 1f) * .6f + a.hurt * 2f
            val hy = s * .3f
            p.move(4, 0f, hy)
            p.move(5, 0f, hy - open); p.move(6, 0f, hy + open)
            ouch(p, a, 1f)
        },

        // Roi gelée : 1 s'écrase puis saute, 2 gonfle et crache, 3 tangue et fait monter des bulles.
        look("jellyking", 28f, "meadow_jellyking_body@0,0", "meadow_jellyking_flat@0,4", "meadow_jellyking_shine@-16,-8", "meadow_jellyking_crown@0,-20", "meadow_jellyking_eyes@2,-3", "meadow_jellyking_angry@2,-3", "meadow_jellyking_shut@2,-1", "meadow_jellyking_mouth@2,4", "meadow_jellyking_maw@2,5") { p, a ->
            val w = a.windup; val st = a.strike
            val hop = abs(sin(a.stride * .05f))
            val squash = (a.mode == 1 && (w > .2f || st > .5f)) || a.hurt > .6f || (a.mode == 0 && hop < .15f)
            if (squash) p.hide(0) else p.hide(1)
            val d = if (squash) 6f else 0f
            p.lift(hop * 5f + breathe(a, .7f, 1.5f))
            p.shift(sin(a.t * 5f) * .5f, 0f)
            val angry = a.hp < .5f
            if (angry) { p.hide(4); p.shift(sin(a.t * 40f) * .5f, 0f) } else p.hide(5)
            val ex = a.aimX * 2f; val ey = d + a.aimY * 1.5f
            p.move(4, ex, ey); p.move(5, ex, ey); p.move(6, ex, ey)
            if (a.blink() || a.hurt > 0f) { p.hide(4); p.hide(5) } else p.hide(6)
            val open = (a.mode == 2 && (w > .3f || st > 0f)) || a.hurt > .5f
            if (open) p.hide(7) else p.hide(8)
            p.move(7, ex * .5f, d); p.move(8, ex * .5f, d + (if (a.mode == 2) w * 2f else 0f))
            p.move(2, 0f, d)
            var cy = if (squash) 8f else 0f
            var cx = if (angry) 2f else 0f
            when (a.mode) {
                1 -> { quake(p, a, 2f); cy -= st * 6f; alarm(p, a, 0f, -26f + cy, 'c') }
                2 -> { quake(p, a, 1f); alarm(p, a, 2f + ex * .5f, 4f + d, 'c'); if (st > 0f) p.shift(-st * 3f, 0f) }
                3 -> {
                    p.shift(sin(a.t * 9f) * 2f * w, 0f); cx += sin(a.t * 9f) * 2f * w
                    rise(p, a, -14f, 10f, 26f, .7f, 'g'); rise(p, a, 12f, 12f, 28f, .9f, '6')
                    rise(p, a, -4f, 14f, 30f, 1.1f, 'f'); rise(p, a, 20f, 8f, 22f, .8f, 'g')
                    alarm(p, a, 0f, -26f + cy, 'c')
                }
            }
            p.move(3, cx, cy - hop * 1.5f)
            ouch(p, a, 3f)
        },

        // ══ Crypte ═══════════════════════════════════════════════════════════════════════

        // Crâne : sautille en claquant de la mâchoire, lueur sarcelle au fond des orbites.
        look("skull", 5f, "crypt_skull_jaw@0,4", "crypt_skull_head@0,-1", "crypt_skull_glow@0,0") { p, a ->
            val hop = abs(sin(a.stride * .25f))
            p.lift(hop * 3f + breathe(a, 1.5f, .5f))
            val clack = max(0f, sin(a.t * 9f + a.seed)) * 1.5f + hop * 1f
            p.move(0, 0f, clack + a.hurt * 2f)
            if (sin(a.t * 13f + a.seed) > .85f || a.hurt > 0f) p.hide(2)
            ouch(p, a)
        },

        // Rat : trottine très vite, la queue ondule, le museau frémit.
        look("rat", 4f, "crypt_rat_body@0,0") { p, a ->
            val s = a.walk(3.5f)
            p.lift(abs(s) * 1f)
            val tw = sin(a.t * 8f + a.stride * .4f)
            p.dot(-5f, 1f, 'o'); p.dot(-6f, 1f + tw * .6f, 'o'); p.dot(-7f, tw, 'o')
            if (sin(a.t * 20f + a.seed) > .3f) p.dot(5f, 0f, 'o')
            ouch(p, a, 1.5f)
        },

        // Chauve-souris : battements rapides, vol qui ondule, crocs.
        look("bat", 5f, "crypt_bat_wingup@0,-2", "crypt_bat_wingdn@0,1", "crypt_bat_body@0,0") { p, a ->
            val f = sin(a.t * 16f + a.seed)
            if (f > 0f || a.hurt > .5f) p.hide(1) else p.hide(0)
            p.lift(6f + a.bob(2.5f, 1.5f) + (if (f > 0f) 1f else 0f) - a.hurt * 2f)
            p.dot(-1f, 2f, '6'); p.dot(1f, 2f, '6')
            ouch(p, a)
        },

        // Spectre : lent, le drapé ondule, les yeux suivent le joueur.
        look("ghost", 9f, "crypt_ghost_a@0,0", "crypt_ghost_b@0,0", "crypt_ghost_eyes@1,-1") { p, a ->
            if (sin(a.t * 4f + a.stride * .15f) > 0f) p.hide(0) else p.hide(1)
            p.lift(4f + a.bob(.7f, 2f))
            val ex = a.aimX; val ey = a.aimY
            p.move(2, ex, ey)
            if (a.blink() || a.hurt > 0f) {
                p.hide(2)
                p.dot(-2f + ex, -2f + ey, '0'); p.dot(-1f + ex, -2f + ey, '0'); p.dot(3f + ex, -2f + ey, '0'); p.dot(4f + ex, -2f + ey, '0')
                if (a.hurt > 0f) { p.dot(1f + ex, ey, '0'); p.dot(1f + ex, 1f + ey, '0') }
            }
            val wave = sin(a.t * 3f + a.seed)
            p.dot(-10f, 1f + wave, '5'); p.dot(10f, 1f - wave, '5')
            ouch(p, a, 2.5f)
        },

        // Mort-vivant : une jambe avance, l'autre traîne ; tête qui ballotte, bras tendus qui oscillent.
        look("zombie", 12f, "crypt_zombie_arm@6,-1", "crypt_zombie_leg@-2,8", "crypt_zombie_torso@0,0", "crypt_zombie_leg@2,8", "crypt_zombie_head@2,-9", "crypt_zombie_arm@8,-3") { p, a ->
            val s = a.walk(16f)
            val up = max(0f, s)
            p.move(3, s * 2f, -up * 1.5f)
            p.move(1, -1f - abs(s) * 1.5f, 0f)
            p.lift(up + breathe(a, .6f, .5f))
            p.move(4, sin(a.t * 1.7f + a.seed) * .8f - a.hurt * 2f, max(0f, -s))
            p.move(5, sin(a.t * 2f) * .8f, sin(a.t * 2.4f) * .8f - up * .5f)
            p.move(0, sin(a.t * 2f + 2f) * .8f, sin(a.t * 2.4f + 2f) * .8f)
            ouch(p, a, 1f)
        },

        // Feu follet : flamme qui vacille ; avant d'exploser, enfle par saccades et tremble.
        look("wisp", 5f, "crypt_wisp_a@0,0", "crypt_wisp_b@0,0", "crypt_wisp_big@0,-1") { p, a ->
            val w = a.windup
            val swell = w > .3f && (w > .75f || sin(a.t * (10f + 40f * w)) > 0f)
            if (swell) { p.hide(0); p.hide(1) } else { p.hide(2); if (sin(a.t * 11f + a.seed) > 0f) p.hide(0) else p.hide(1) }
            p.lift(3f + a.bob(1.4f, 1f))
            quake(p, a, 2f)
            if (swell) { p.dot(-1f, 0f, '0'); p.dot(1f, 0f, '0') } else { p.dot(-1f, 1f, '0'); p.dot(1f, 1f, '0') }
            rise(p, a, 0f, -5f, 5f, 1.3f, 'v')
            alarm(p, a, 0f, -9f, '6')
            ouch(p, a)
        },

        // Nécromant : glisse sous sa robe ; lève son bâton dont l'orbe clignote, puis le pointe pour tirer.
        look("necro", 8f, "crypt_necro_robe@0,0", "crypt_necro_staff@8,0") { p, a ->
            val w = a.windup; val st = a.strike
            p.lift(abs(a.walk(9f)) + breathe(a, 1f, .6f))
            p.move(1, 2f * st, -4f * w - 2f * st + sin(a.t * 1.5f) * .5f)
            quake(p, a, .6f)
            alarm(p, a, 8f + 2f * st, -4f - 4f * w, 'b')
            if (w > 0f || st > 0f) { p.dot(-1f, -1f, '6'); p.dot(1f, -1f, '6') }
            else if (a.blink()) { p.dot(-1f, -1f, '0'); p.dot(1f, -1f, '0') }
            p.shift(-st * 1.5f, 0f)
            ouch(p, a)
        },

        // Chien d'os : trot, queue qui frétille ; tête basse et gueule ouverte avant de charger.
        look("hound", 9f, "crypt_hound_leg@-6,5", "crypt_hound_leg@-3,5", "crypt_hound_leg@2,5", "crypt_hound_leg@5,5", "crypt_hound_tail@-9,-3", "crypt_hound_ribs@-1,0", "crypt_hound_jaw@8,2", "crypt_hound_head@8,-2") { p, a ->
            val w = a.windup; val st = a.strike
            val s = a.walk(if (st > 0f) 5f else 7f)
            val up = max(0f, s) * 1.5f; val dn = max(0f, -s) * 1.5f
            p.move(0, s * 1.5f, -up); p.move(2, s * 1.5f, -up)
            p.move(1, -s * 1.5f, -dn); p.move(3, -s * 1.5f, -dn)
            p.lift(abs(s) * .6f + breathe(a, 1.4f, .4f))
            p.move(4, 0f, sin(a.t * 9f) - 2f * w)
            if (w > 0f) {
                p.move(7, w, 1.5f * w); p.move(6, w, 3.5f * w); p.move(5, 0f, w)
                alarm(p, a, 6f + w, -2f + 1.5f * w, '6')
                quake(p, a, .8f)
            }
            if (st > 0f) {
                p.move(0, -2f * st, 0f); p.move(1, -2f * st, 0f); p.move(2, 2f * st, 0f); p.move(3, 2f * st, 0f)
                p.move(6, 0f, 2f * st)
            }
            p.move(6, 0f, a.hurt * 2f)
            ouch(p, a)
        },

        // Liche : flotte, mains détachées qui tournent ; 1 ruée, 2 mains levées puis salve, 3 bras écartés.
        look("lich", 27f, "crypt_lich_robe@0,6", "crypt_lich_hand@-22,0", "crypt_lich_skull@0,-14", "crypt_lich_crack@0,-15", "crypt_lich_crown@0,-24", "crypt_lich_hand@22,0") { p, a ->
            val w = a.windup; val st = a.strike
            p.flip(1)
            p.lift(5f + a.bob(.5f, 2f))
            val c = cos(a.t * 1.3f) * 2f; val s = sin(a.t * 1.3f) * 2f
            var lx = c; var ly = s; var rx = -c; var ry = -s
            var hx = 0f; var hy = 0f
            when (a.mode) {
                1 -> {
                    lx -= 4f * w; rx -= 4f * w; hx += 2f * w; hy += w
                    lx += 6f * st; rx += 6f * st; p.shift(3f * st, 0f)
                }
                2 -> {
                    ly -= 12f * w; ry -= 12f * w; lx += 6f * w; rx -= 6f * w
                    rx += 6f * st; lx += 4f * st
                    alarm(p, a, -22f + lx, ly - 2f, 'v'); alarm(p, a, 22f + rx, ry - 2f, 'v')
                }
                3 -> {
                    lx -= 6f * w; rx += 6f * w; ly -= 4f * w; ry -= 4f * w
                    val r = 30f; val o = a.t * 2f
                    p.dot(cos(o) * r, sin(o) * r * .5f, 'v'); p.dot(cos(o + 2.1f) * r, sin(o + 2.1f) * r * .5f, 'v'); p.dot(cos(o + 4.2f) * r, sin(o + 4.2f) * r * .5f, 'k')
                }
            }
            p.move(1, lx, ly); p.move(5, rx, ry)
            p.move(2, hx, hy); p.move(3, hx, hy); p.move(4, hx, hy - a.hurt * 2f)
            if (a.hp >= .5f) p.hide(3) else p.shift(sin(a.t * 40f) * .5f, 0f)
            alarm(p, a, -5f + hx, -15f + hy, '6'); alarm(p, a, 4f + hx, -15f + hy, '6')
            quake(p, a, 1.5f)
            ouch(p, a, 3f)
        },

        // ══ Fournaise ════════════════════════════════════════════════════════════════════

        // Diablotin : galope sur deux pattes, fourche qui ballotte, queue en pointe.
        look("imp", 5f, "forge_imp_leg@-2,5", "forge_imp_leg@2,5", "forge_imp_body@0,0", "forge_imp_fork@7,1") { p, a ->
            val s = a.walk(4f)
            p.move(0, 0f, -max(0f, s) * 1.5f); p.move(1, 0f, -max(0f, -s) * 1.5f)
            p.lift(abs(s) * 1.2f + breathe(a, 2f, .4f))
            p.move(3, s * .5f, sin(a.stride * .5f))
            val tw = sin(a.t * 6f + a.seed)
            p.dot(-6f, 2f, '8'); p.dot(-7f, 1f + tw * .5f, '8'); p.dot(-8f, tw, '7')
            ouch(p, a)
        },

        // Boule de lave : roule (la croûte se retourne), fissures qui pulsent, braise qui s'envole.
        look("magma", 9f, "forge_magma_body@0,0", "forge_magma_glow@0,-2", "forge_magma_eyes@1,1") { p, a ->
            if (a.walk(16f) > 0f) { p.flip(0); p.flip(1) }
            p.lift(abs(a.walk(8f)) * 1.2f + breathe(a, 1f, .6f))
            if (sin(a.t * 3.5f + a.seed) < -.2f && a.hurt <= 0f) p.hide(1)
            p.move(2, a.aimX, a.aimY)
            if (a.blink()) p.hide(2)
            rise(p, a, 0f, -9f, 6f, .9f, 'a')
            ouch(p, a)
        },

        // Goutte de lave : bondit vite, laisse des braises derrière elle.
        look("magmamini", 3f, "forge_magmamini_body@0,0") { p, a ->
            p.lift(abs(a.walk(4f)) * 2f + breathe(a, 2.5f, .4f))
            val ex = a.aimX * .5f
            if (!a.blink()) { p.dot(-1f + ex, 0f, '0'); p.dot(1f + ex, 0f, '0') }
            p.dot(-4f, 2f, if (sin(a.t * 10f) > 0f) 'a' else '9')
            ouch(p, a, 1.5f)
        },

        // Esprit de flamme : vacille entre deux formes, flotte, crache des étincelles.
        look("ember", 5f, "forge_ember_a@0,0", "forge_ember_b@0,0") { p, a ->
            val a0 = sin(a.t * 12f + a.seed) > 0f
            if (a0) p.hide(1) else p.hide(0)
            p.lift(4f + a.bob(1.8f, 1.5f))
            p.shift(sin(a.t * 3f + a.seed) * .6f, 0f)
            if (!a.blink()) { if (a0) { p.dot(-1f, 2f, '0'); p.dot(1f, 2f, '0') } else { p.dot(-2f, 2f, '0'); p.dot(0f, 2f, '0') } }
            rise(p, a, 0f, -6f, 6f, 1.5f, 'b')
            ouch(p, a)
        },

        // Salamandre : queue en trois morceaux qui ondule, puis fouette ; crête qui crépite avant la ruée.
        look("salamander", 9f, "forge_salamander_tail3@-15,1", "forge_salamander_tail2@-12,1", "forge_salamander_tail1@-9,0", "forge_salamander_leg@-5,4", "forge_salamander_leg@3,4", "forge_salamander_crest@-1,-4", "forge_salamander_body@0,0", "forge_salamander_head@8,-1", "forge_salamander_leg@-3,4", "forge_salamander_leg@5,4") { p, a ->
            val w = a.windup; val st = a.strike
            val s = a.walk(6f)
            val up = max(0f, s); val dn = max(0f, -s)
            p.move(3, s, -up); p.move(9, s, -up); p.move(4, -s, -dn); p.move(8, -s, -dn)
            val whip = if (w > 0f) a.t * 18f else a.stride * .3f + a.t
            val amp = (1f + 2f * w) * (1f - st)
            p.move(2, 0f, sin(whip) * .6f * amp)
            p.move(1, -st, sin(whip - 1f) * 1.3f * amp)
            p.move(0, -2f * st, sin(whip - 2f) * 2f * amp)
            p.move(7, w, -s * .3f + w)
            if (w > 0f && sin(a.t * (10f + 30f * w)) > 0f) p.hide(5)
            alarm(p, a, 13f + w, w, 'b')
            quake(p, a, .7f)
            p.lift(breathe(a, 1.5f, .4f))
            ouch(p, a)
        },

        // Fleur de lave : sautille sur son rocher ; pétales qui frémissent et cœur qui s'ouvre avant de cracher.
        look("spitter", 8f, "forge_spitter_base@0,9", "forge_spitter_petals@0,0", "forge_spitter_maw@0,0", "forge_spitter_open@0,0") { p, a ->
            val w = a.windup; val st = a.strike
            p.lift(abs(a.walk(10f)) * 1.5f + breathe(a, 1f, .4f))
            val sx = sin(a.t * 1.5f + a.seed) * .7f
            val sy = -st * 1.5f
            p.move(1, sx, sy); p.move(2, sx, sy); p.move(3, sx, sy)
            if (w > .3f || st > .2f) p.hide(2) else p.hide(3)
            if (w > 0f && sin(a.t * (6f + 30f * w)) > 0f) p.flip(1)
            quake(p, a, 1.2f)
            alarm(p, a, sx, sy, '6')
            if (w > .2f) { p.dot(-5f, 6f + w * 3f, 'b'); p.dot(4f, 7f + w * 2f, 'a') }
            if (!a.blink()) { p.dot(-2f + sx, -4f + sy, '0'); p.dot(2f + sx, -4f + sy, '0') }
            p.shift(-st * 1.5f, 0f)
            ouch(p, a)
        },

        // Golem : pas lourds, bras qui balancent, cœur de lave qui bat.
        look("golem", 13f, "forge_golem_leg@-4,9", "forge_golem_leg@4,9", "forge_golem_arm@-11,1", "forge_golem_torso@0,0", "forge_golem_head@0,-8", "forge_golem_core@1,1", "forge_golem_arm@11,1") { p, a ->
            val s = a.walk(18f)
            p.move(0, 0f, -max(0f, s) * 2f); p.move(1, 0f, -max(0f, -s) * 2f)
            p.lift(abs(s) * .8f + breathe(a, .6f, .5f))
            p.move(2, 0f, s * 1.5f); p.move(6, 0f, -s * 1.5f)
            p.move(4, -a.hurt * 2f, abs(s) * .5f)
            if (sin(a.t * 2.5f + a.seed) < 0f && a.hurt <= 0f) p.hide(5)
            ouch(p, a, 1f)
        },

        // Bombe sur pattes : se dandine, mèche qui crépite ; rougit par éclairs de plus en plus rapides avant d'exploser.
        look("bombling", 5f, "forge_bombling_foot@-3,5", "forge_bombling_foot@3,5", "forge_bombling_body@0,0", "forge_bombling_hot@0,0", "forge_bombling_eyes@1,0", "forge_bombling_cap@0,-6", "forge_bombling_fuse@1,-9") { p, a ->
            val w = a.windup
            val s = a.walk(5f)
            p.move(0, s, -max(0f, s) * 1.5f); p.move(1, -s, -max(0f, -s) * 1.5f)
            p.lift(abs(s) * .8f + breathe(a, 2f, .4f))
            if (!(w > 0f && sin(a.t * (8f + 50f * w)) > 0f)) p.hide(3)
            p.move(4, a.aimX * .6f, a.aimY * .5f)
            if (a.blink()) p.hide(4)
            quake(p, a, 2f)
            val sp = sin(a.t * 30f)
            p.dot(2f, -11f, if (sp > 0f) 'b' else 'a')
            if (sp > .3f || w > 0f) p.dot(3f, -12f, 'c')
            if (w > .5f) { p.dot(1f, -12f, '6'); p.dot(3f, -10f, 'b') }
            ouch(p, a)
        },

        // Démon : ailes lentes ; 1 tête baissée puis ruée, 2 gueule de feu ouverte, 3 bras levés ; fissures sous la moitié de sa vie.
        look("infernal", 28f, "forge_infernal_wing@-24,-10", "forge_infernal_wing@24,-10", "forge_infernal_arm@-22,4", "forge_infernal_arm@22,4", "forge_infernal_torso@0,4", "forge_infernal_crack@0,2", "forge_infernal_head@0,-16", "forge_infernal_maw@0,-10") { p, a ->
            val w = a.windup; val st = a.strike
            p.flip(1); p.flip(2)
            val s = a.walk(20f)
            p.lift(abs(s) + breathe(a, .6f, 1.5f))
            var wy = sin(a.t * 2f) * 2f; var ay = 0f; var hy = 0f
            when (a.mode) {
                1 -> { wy -= 4f * w; hy += 3f * w; p.shift(3f * st - 2f * w, 0f) }
                2 -> { ay -= 3f * w; if (st > 0f) p.shift(-2f * st, 0f) }
                3 -> {
                    ay -= 9f * w; wy -= 3f * w
                    alarm(p, a, -22f, 2f + ay, 'b'); alarm(p, a, 22f, 2f + ay, 'b')
                }
            }
            p.move(0, 0f, wy); p.move(1, 0f, wy)
            p.move(2, 0f, ay + s); p.move(3, 0f, ay - s)
            p.move(6, 0f, hy); p.move(7, 0f, hy)
            if (!((a.mode == 2 && w > .25f) || st > .3f)) p.hide(7)
            if (a.hp >= .5f) p.hide(5) else p.shift(sin(a.t * 45f) * .6f, 0f)
            alarm(p, a, -6f, -15f + hy, 'c'); alarm(p, a, 4f, -15f + hy, 'c')
            quake(p, a, 1.5f)
            ouch(p, a, 3f)
        },

        // ══ Abysse ═══════════════════════════════════════════════════════════════════════

        // Piranha : queue qui bat, mâchoire qui claque sans arrêt, bulle qui s'échappe.
        look("piranha", 5f, "abyss_piranha_tail@-9,0", "abyss_piranha_jaw@2,4", "abyss_piranha_body@0,-1") { p, a ->
            val s = a.walk(5f)
            p.move(0, 0f, s * 1.2f)
            p.lift(2f + a.bob(2f, .7f) + abs(s) * .4f)
            p.move(1, 0f, (max(0f, sin(a.t * 10f + a.seed)) + a.hurt) * 1.5f)
            rise(p, a, 7f, -3f, 8f, .6f, 'k')
            ouch(p, a, 1.5f)
        },

        // Crabe : pattes qui pianotent, pinces qui claquent, yeux sur pédoncules.
        look("crab", 7f, "abyss_crab_legs@-5,4", "abyss_crab_legs@5,4", "abyss_crab_claw@-7,-3", "abyss_crab_claw@8,-3", "abyss_crab_clawopen@-7,-3", "abyss_crab_clawopen@8,-3", "abyss_crab_body@0,0", "abyss_crab_eyes@0,-4") { p, a ->
            p.flip(0); p.flip(2); p.flip(4)
            val s = a.walk(4f)
            p.move(0, 0f, -max(0f, s)); p.move(1, 0f, -max(0f, -s))
            p.lift(abs(s) * .6f + breathe(a, 1.5f, .3f))
            if (sin(a.t * 3f + a.seed) > .5f || a.hurt > 0f) { p.hide(2); p.hide(3) } else { p.hide(4); p.hide(5) }
            val cy = sin(a.t * 2f + a.seed) * .8f - a.hurt * 2f
            p.move(2, 0f, cy); p.move(4, 0f, cy); p.move(3, 0f, -cy - a.hurt * 4f); p.move(5, 0f, -cy - a.hurt * 4f)
            p.move(7, 0f, sin(a.t * 4f) * .6f + a.hurt * 2f)
            ouch(p, a)
        },

        // Méduse : l'ombrelle pulse et la fait monter, tentacules qui ondulent en retard.
        look("jellyfish", 8f, "abyss_jellyfish_tent@-5,6", "abyss_jellyfish_tent@-2,7", "abyss_jellyfish_tent@1,7", "abyss_jellyfish_tent@4,6", "abyss_jellyfish_bell@0,0", "abyss_jellyfish_tall@0,-1", "abyss_jellyfish_eyes@0,0") { p, a ->
            val ph = sin(a.t * 3f + a.seed)
            if (ph > 0f) p.hide(4) else p.hide(5)
            p.lift(4f + ph * 1.5f + a.bob(.4f, 1f))
            val c = -ph * .8f - a.hurt * 2f
            p.move(0, sin(a.t * 4f) * 1f + max(0f, ph), c)
            p.move(1, sin(a.t * 4f + 1.5f) * 1f, c - .5f)
            p.move(2, sin(a.t * 4f + 3f) * 1f, c - .5f)
            p.move(3, sin(a.t * 4f + 4.5f) * 1f - max(0f, ph), c)
            p.move(6, a.aimX * .6f, if (ph > 0f) -1f else 0f)
            if (a.blink() || a.hurt > 0f) p.hide(6)
            if (sin(a.t * 5f + a.seed) > .9f) p.dot(-3f, -2f, '6')
            ouch(p, a)
        },

        // Poisson-globe : nage en frétillant ; enfle et hérisse ses piquants par à-coups avant d'éclater.
        look("puffer", 5f, "abyss_puffer_fin@-6,0", "abyss_puffer_body@0,0", "abyss_puffer_puff@0,0", "abyss_puffer_eye@2,-1") { p, a ->
            val w = a.windup
            val big = w > .25f && (w > .6f || sin(a.t * 40f) > 0f)
            if (big) { p.hide(1); p.move(0, -2f, 0f); p.move(3, 1f, -1f) } else p.hide(2)
            p.lift(3f + a.bob(1.5f, 1f))
            p.move(0, 0f, sin(a.t * 12f) * .8f)
            quake(p, a, 1.5f)
            alarm(p, a, if (big) 4f else 3f, 2f, '8')
            p.dot(if (big) 7f else 5f, if (big) 0f else 1f, '7')
            if (a.blink()) p.hide(3)
            ouch(p, a)
        },

        // Calmar : bras qui ondulent, jets par saccades ; se contracte avant de cracher, puis recule.
        look("squid", 8f, "abyss_squid_arms_a@0,6", "abyss_squid_arms_b@0,6", "abyss_squid_mantle@0,-1", "abyss_squid_eyes@0,3") { p, a ->
            val w = a.windup; val st = a.strike
            if (st <= .3f) { if (sin(a.t * 4f + a.stride * .2f) > 0f) p.hide(0) else p.hide(1) }
            p.lift(3f + abs(sin(a.t * 2f + a.seed)) * 1.5f)
            p.move(2, 0f, 1.5f * w - st * 2f); p.move(3, 0f, .8f * w)
            p.move(0, 0f, -1.5f * w + st); p.move(1, 0f, -1.5f * w + st)
            quake(p, a, 1f)
            alarm(p, a, 0f, -3f + 1.5f * w, '6')
            p.shift(-st * 2f, 0f)
            if (a.blink() || a.hurt > 0f) p.hide(3)
            ouch(p, a)
        },

        // Murène : anneaux qui ondulent en vague ; se ramasse gueule ouverte, puis file tout droit.
        look("eel", 8f, "abyss_eel_tail@-16,0", "abyss_eel_segs@-13,0", "abyss_eel_segs@-10,0", "abyss_eel_seg@-6,0", "abyss_eel_seg@-2,0", "abyss_eel_head@6,0", "abyss_eel_maw@6,0") { p, a ->
            val w = a.windup; val st = a.strike
            val ph = a.stride * .25f + a.t * 2f
            val amp = (1f - w * .7f) * (1f - st * .8f)
            p.move(4, w - st, sin(ph - .8f) * amp)
            p.move(3, 2f * w - 2f * st, sin(ph - 1.6f) * 1.5f * amp)
            p.move(2, 3f * w - 3f * st, sin(ph - 2.4f) * 2f * amp)
            p.move(1, 4f * w - 4f * st, sin(ph - 3.2f) * 2.2f * amp)
            p.move(0, 5f * w - 5f * st, sin(ph - 4f) * 2.5f * amp)
            val hx = -w + st; val hy = sin(ph) * .6f * amp - 1.5f * w
            p.move(5, hx, hy); p.move(6, hx, hy)
            if (w > .4f || st > .2f) p.hide(5) else p.hide(6)
            alarm(p, a, 6f + hx, -1f + hy, 'b')
            quake(p, a, .6f)
            ouch(p, a)
        },

        // Tortue : rame de ses nageoires, tête qui sort et rentre (et se cache quand on la frappe).
        look("turtle", 13f, "abyss_turtle_flip@-8,5", "abyss_turtle_shell@0,-1", "abyss_turtle_head@13,1", "abyss_turtle_flip@8,5") { p, a ->
            p.flip(0)
            val s = a.walk(14f)
            p.move(3, s * 1.5f, -abs(s) * .5f); p.move(0, -s * 1.5f, -abs(s) * .5f)
            p.lift(abs(s) * .5f + breathe(a, .7f, .6f))
            val hx = sin(a.t * 1.5f + a.seed) * .8f + max(0f, s) * .6f - a.hurt * 4f
            p.move(2, hx, 0f)
            if (a.blink() || a.hurt > 0f) p.dot(14f + hx, 0f, 's')
            ouch(p, a, 1f)
        },

        // Crevette-mante : se ramasse en boule en tremblant, se détend d'un coup de poing, s'écrase en retombant.
        look("shrimp", 5f, "abyss_shrimp_fan@-7,2", "abyss_shrimp_body@0,0", "abyss_shrimp_curl@1,0", "abyss_shrimp_claw@5,3", "abyss_shrimp_eye@5,-3") { p, a ->
            val w = a.windup; val st = a.strike
            if (w > .15f || st > .6f) { p.hide(1); p.move(0, 3f, -1f); p.move(4, -1f, 0f); p.move(3, -2f, -1f) } else p.hide(2)
            quake(p, a, 1.2f)
            p.move(3, 3f * st, -st)
            p.move(0, -st * 1.5f, a.walk(4f) * .5f)
            p.lift(breathe(a, 1.6f, .6f))
            p.move(4, 0f, sin(a.t * 5f + a.seed) * .5f)
            alarm(p, a, 8f, 2f, 'b')
            ouch(p, a)
        },

        // Baudroie : lanterne qui pend et clignote ; 1 gueule béante puis ruée, 2 lanterne qui flashe puis salve, 3 lanterne qui tournoie.
        look("angler", 27f, "abyss_angler_mouth@17,10", "abyss_angler_tail@-28,1", "abyss_angler_jaw@16,13", "abyss_angler_body@0,0", "abyss_angler_squint@11,-4", "abyss_angler_stalk@11,-17", "abyss_angler_lamp@19,-15") { p, a ->
            val w = a.windup; val st = a.strike
            p.lift(6f + a.bob(.5f, 2f))
            p.move(1, 0f, sin(a.t * 3f) * 2f)
            var gape = max(0f, sin(a.t * .8f)) * 1.5f
            var lx = sin(a.t * 2f) * 1.5f; var ly = abs(cos(a.t * 2f))
            when (a.mode) {
                1 -> { gape += 7f * w + 8f * st; p.shift(-3f * w + 4f * st, 0f) }
                2 -> { gape += 3f * w + 5f * st; if (st > 0f) p.shift(-2f * st, 0f) }
                3 -> {
                    lx += cos(a.t * 6f) * 3f * w; ly += sin(a.t * 6f) * 2f * w
                    rise(p, a, -10f, 12f, 30f, .8f, 'k'); rise(p, a, 20f, 14f, 30f, 1.1f, 'v'); rise(p, a, 0f, 16f, 34f, .6f, 'k')
                }
            }
            gape = min(gape, 12f)
            p.move(2, 0f, gape); p.move(0, 0f, gape * .5f)
            p.move(6, lx, ly)
            if (sin(a.t * 3f + a.seed) > .93f && w <= 0f) p.hide(6)
            alarm(p, a, 19f + lx, -16f + ly, '8')
            if (a.hp >= .5f && a.hurt <= 0f) p.hide(4) else if (a.hp < .5f) p.shift(sin(a.t * 40f) * .6f, 0f)
            quake(p, a, 1.5f)
            ouch(p, a, 3f)
        }
    )

    /** Le décor posé au sol de chaque thème : des noms de sprites de la planche. */
    val props: Map<String, List<String>> = mapOf(
        "meadow" to listOf("meadow_prop_daisy", "meadow_prop_tuft", "meadow_prop_pebbles", "meadow_prop_clover", "meadow_prop_bells"),
        "crypt" to listOf("crypt_prop_bone", "crypt_prop_tomb", "crypt_prop_web", "crypt_prop_slab", "crypt_prop_cross"),
        "forge" to listOf("forge_prop_crack", "forge_prop_ash", "forge_prop_shard", "forge_prop_vent", "forge_prop_coal"),
        "abyss" to listOf("abyss_prop_coral", "abyss_prop_shell", "abyss_prop_weed", "abyss_prop_star", "abyss_prop_rocks")
    )
}
