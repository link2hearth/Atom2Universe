package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Le chat, troisième familier du style « Nouveaux dessins » (demande du 23/11/2026) : il vit sa vie dans son coin de
 * la bande, [ZONE_W] pixels de large et [DEPTH] de profondeur, que le joueur déplace avec le reste de l'équipe
 * ([RpgScene.arranging]). Il y fait ce qu'il veut, au hasard : il flâne dans les huit directions, s'arrête, s'assoit,
 * se couche, dort (quatre façons), mange dans sa gamelle, chasse un papillon à coups de patte, fait sa toilette, se
 * gratte, miaule, bâille, fait le beau, boude, regarde le combat. Il feule quand un boss arrive et miaule quand on le
 * touche. Il ne suit pas l'équipe quand elle marche : il continue ce qu'il fait et glisse avec le chemin qui défile.
 *
 * Ses dessins sont ceux de `personnages/chat.txt` ([NAMES], `tools/rpg/convertir_chat.py`), dans la robe choisie à la
 * taverne ([RpgArt.cat]). Toutes ses animations ont les mêmes pieds : on passe de l'une à l'autre sans saut. Rien
 * d'Android ici.
 */
internal class RpgCat(private val art: RpgArt) {
    /** Sa robe (rang dans [RpgArt.CAT_COATS]) : à tenir à jour par la bande. */
    var coat = 0
    /** Où il est dans son coin : [x] depuis le milieu, [z] en profondeur (0 : le bord de devant, [DEPTH] : le fond). */
    private var x = 0f
    private var z = DEPTH / 2f
    /** Où il regarde ([D], [U], [L], [R], [DL], [DR], [UR], [UL]). */
    private var dir = R
    private var posture = STAND

    /** Ce qu'il fait : [act], le dessin [drawing] ; [pose] ≥ 0 : une seule image tenue, sinon l'animation à [fps]. */
    private var act = HOLD
    private var drawing = STAND_POSE
    private var pose = R
    private var fps = 0f
    /** Jouée une seule fois sur toute la durée ([span]), sinon en boucle ; [hold] : l'image où elle s'arrête ensuite. */
    private var once = false
    private var t = 0f
    private var span = 1f
    /** Une marche : d'où il part et où il va. */
    private var x0 = 0f; private var z0 = 0f; private var x1 = 0f; private var z1 = 0f
    /** Ce qui suit l'animation en cours, s'il faut enchaîner (-1 : il choisit). */
    private var then = -1

    /** La gamelle, posée devant son museau pendant qu'il mange. */
    private var bowl = false
    /** Le papillon qu'il chasse : sa place (au-dessus du chemin), où il va, sa couleur, depuis quand il est là. */
    private var fly = false
    private var flyX = 0f; private var flyH = 0f; private var flyToX = 0f; private var flyToH = 0f
    private var flyLeave = false
    private var flyClock = 0f
    private var flyRetarget = 0f
    private var flyLook = 0
    /** Le cœur qui monte quand on le touche, et les « z » de son sommeil. */
    private var heart = 0f
    private var zClock = 0f

    private val rnd = Random(Random.nextInt())
    /** L'équipe marchait à l'image précédente : son arrêt devant un boss le fait feuler. */
    private var wasWalking = false

    // ── Ce qui vient d'ailleurs ──────────────────────────────────────────────────────────────

    /**
     * Il ne suit pas l'équipe : quand elle marche ([walking]), il continue ce qu'il fait et glisse avec le chemin
     * (sa demande du 23/11 : « s'il dort, on ne va pas le faire marcher toutes les dix secondes »). Seule exception :
     * réveillé, quand l'équipe s'arrête devant un boss ([boss]), il le regarde le plus souvent en feulant.
     */
    fun step(dt: Float, walking: Boolean, boss: Boolean) {
        lastDt = dt
        if (wasWalking && !walking && boss && posture != SLEEP && rnd.nextFloat() < HISS_CHANCE) hiss()
        wasWalking = walking
        t += dt
        if (heart > 0f) heart -= dt
        zClock += dt
        if (fly) flutter(dt)
        when (act) {
            WALK -> {
                val k = (t / span).coerceAtMost(1f)
                x = x0 + (x1 - x0) * k; z = z0 + (z1 - z0) * k
                if (k >= 1f) { posture = STAND; hold(STAND_POSE, dir, .4f, 1.4f) }
            }
            HUNT -> hunt()
            else -> if (t >= span) finish()
        }
    }

    /** On l'a touché : il miaule (endormi, il se réveille en bâillant), et un petit cœur monte. */
    fun poke() {
        heart = HEART_TIME
        bowl = false; leave()
        when (posture) {
            SLEEP -> { posture = LOAF; play(YAWN_LOAF, 8f, once = true, then = -1) }
            SIT -> play(MEOW_SIT, 5f, once = true, loops = 2)
            SIT2 -> play(MEOW_SIT2, 5f, once = true, loops = 2)
            LOAF, LIE -> { posture = LOAF; play(MEOW_LOAF, 5f, once = true, loops = 2) }
            else -> { posture = STAND; dir = D; play(MEOW_STAND, 5f, once = true, loops = 2) }
        }
    }

    /** Vrai si le point ([px], [py]) touche le chat, son coin ayant son milieu en [cx] et son bord de devant en [bottom]. */
    fun hit(px: Float, py: Float, cx: Int, bottom: Int): Boolean {
        val fx = cx + x; val fy = bottom - z
        return px >= fx - 11f && px <= fx + 11f && py >= fy - 22f && py <= fy + 4f
    }

    // ── Ce qu'il fait ────────────────────────────────────────────────────────────────────────

    private fun hold(drawing: Int, frame: Int, min: Float, max: Float) {
        act = HOLD; this.drawing = drawing; pose = frame; once = false; t = 0f; span = between(min, max); then = -1
    }

    /** Joue [drawing] à [fps] : une fois ([loops] tours) puis enchaîne sur [then], ou en boucle pendant [min]…[max] secondes. */
    private fun play(drawing: Int, fps: Float, once: Boolean = false, loops: Int = 1, min: Float = 0f, max: Float = 0f, then: Int = -1) {
        act = PLAY; this.drawing = drawing; pose = -1; this.fps = fps; this.once = once; t = 0f; this.then = then
        span = if (once) art.cat(drawing, coat).frames.size * loops / fps else between(min, max)
    }

    /** L'animation est finie : il enchaîne, ou tient la pose de sa posture un instant avant de choisir. */
    private fun finish() {
        bowl = false
        val next = then
        if (act == PLAY && next >= 0) { then = -1; play(next, fps, once = true); return }
        if (act == PLAY) { settle(); return }
        choose()
    }

    /** Après une animation : la pose tenue de sa posture, un court instant. */
    private fun settle() = when (posture) {
        SIT -> hold(SIT_POSE, 0, .6f, 2f)
        SIT2 -> hold(SIT2_POSE, 0, .6f, 2f)
        LOAF -> hold(LOAF_POSE, 0, .8f, 2.5f)
        LIE -> hold(SIT2_POSE, if (dir == L) 2 else 3, .8f, 2.5f)
        SLEEP -> hold(LOAF_POSE, 2, 1f, 2f)
        else -> hold(STAND_POSE, dir, .4f, 1.4f)
    }

    /** Il choisit ce qu'il fait ensuite, au hasard, selon sa posture. */
    private fun choose() {
        val r = rnd.nextInt(100)
        when (posture) {
            STAND -> when {
                r < 30 -> walk()
                r < 44 -> sit()
                r < 51 -> eat()
                r < 58 -> chase()
                r < 64 -> loaf()
                r < 67 -> sit2()
                r < 70 -> lie()
                r < 74 -> front(MEOW_STAND, 5f, 2)
                r < 77 -> front(YAWN_STAND, 8f, 1)
                r < 81 -> front(WASH_STAND, 7f, 2)
                r < 83 -> hiss()
                else -> hold(STAND_POSE, dir, 1f, 2.5f)
            }
            SIT -> when {
                r < 9 -> play(MEOW_SIT, 5f, once = true, loops = 2)
                r < 17 -> play(YAWN_SIT, 8f, once = true)
                r < 28 -> play(WASH_SIT, 7f, once = true, loops = 2 + rnd.nextInt(2))
                r < 36 -> play(if (rnd.nextBoolean()) SCRATCH_L else SCRATCH_R, 12f, once = true, loops = 1 + rnd.nextInt(2))
                r < 41 -> beg()
                r < 44 -> hold(SULK, 0, 1.5f, 3f)
                r < 53 -> hold(SIT_POSE, 3, 2.5f, 6f) // il regarde le combat
                r < 63 -> hold(SIT_POSE, if (rnd.nextBoolean()) 0 else 4 + rnd.nextInt(2), 2f, 5f)
                r < 69 -> sit2()
                r < 78 -> loaf()
                else -> stand()
            }
            SIT2 -> when {
                r < 15 -> play(MEOW_SIT2, 5f, once = true, loops = 2)
                r < 30 -> play(YAWN_SIT2, 8f, once = true)
                r < 50 -> hold(SIT2_POSE, intArrayOf(0, 4, 5)[rnd.nextInt(3)], 2f, 5f)
                r < 65 -> sit()
                else -> stand()
            }
            LOAF -> when {
                r < 12 -> play(MEOW_LOAF, 5f, once = true, loops = 2)
                r < 26 -> play(WASH_LOAF, 7f, once = true, loops = 2)
                r < 46 -> { posture = SLEEP; play(YAWN_LOAF, 8f, once = true) }
                r < 60 -> sleep()
                r < 72 -> hold(LOAF_POSE, rnd.nextInt(2), 2f, 6f)
                r < 80 -> lie()
                else -> stand()
            }
            LIE -> when {
                r < 45 -> sleep()
                r < 65 -> hold(SIT2_POSE, if (dir == L) 2 else 3, 2f, 6f)
                r < 80 -> loaf()
                else -> stand()
            }
            SLEEP -> when {
                r < 60 -> sleep()
                r < 85 -> { posture = LOAF; play(YAWN_LOAF, 8f, once = true) }
                else -> stand()
            }
        }
    }

    /** Il se lève et regarde d'un côté. */
    private fun stand() {
        posture = STAND
        dir = intArrayOf(D, L, R, DL, DR)[rnd.nextInt(5)]
        hold(STAND_POSE, dir, .5f, 1.5f)
    }

    /** Une animation qui se joue de face : il se tourne vers nous d'abord. */
    private fun front(drawing: Int, fps: Float, loops: Int) {
        dir = D
        play(drawing, fps, once = true, loops = loops)
    }

    /** Il va quelque part dans son coin : le plus souvent de côté, parfois vers le fond ou vers nous. */
    private fun walk() {
        x0 = x; z0 = z
        if (rnd.nextInt(4) == 0) {
            // Surtout en profondeur.
            x1 = (x + between(-5f, 5f)).coerceIn(-XMAX, XMAX)
            z1 = if (z < DEPTH / 2f) between(DEPTH * .6f, DEPTH.toFloat()) else between(0f, DEPTH * .4f)
        } else {
            var to = between(-XMAX, XMAX)
            if (abs(to - x) < 8f) to = if (x > 0f) x - between(8f, 20f) else x + between(8f, 20f)
            x1 = to.coerceIn(-XMAX, XMAX)
            z1 = if (rnd.nextBoolean()) z else between(0f, DEPTH.toFloat())
        }
        val dx = x1 - x0; val dz = z1 - z0
        val ax = abs(dx); val az = abs(dz) * 2f
        dir = when {
            az < ax * .45f -> if (dx < 0f) L else R
            ax < az * .45f -> if (dz > 0f) U else D
            dz > 0f -> if (dx < 0f) UL else UR
            else -> if (dx < 0f) DL else DR
        }
        val side = dir == L || dir == R
        act = WALK; drawing = WALK_ANIM + dir; pose = -1; once = false; t = 0f; then = -1
        fps = if (side) 10f else 7f
        span = max(ax / (if (side) WALK_SPEED else WALK_SPEED * .8f), abs(dz) / DEPTH_SPEED).coerceAtLeast(.3f)
    }

    private fun sit() {
        posture = SIT
        val frame = when (dir) { U, UL, UR -> 1; L -> 2; R -> 3; DL -> 4; DR -> 5; else -> 0 }
        hold(SIT_POSE, frame, 1.5f, 4f)
    }

    private fun sit2() {
        posture = SIT2
        val frame = when (dir) { U, UL, UR -> 1; DL -> 4; DR -> 5; else -> 0 }
        hold(SIT2_POSE, frame, 2f, 4f)
    }

    private fun loaf() {
        posture = LOAF
        hold(LOAF_POSE, if (dir == L || dir == DL || dir == UL) 1 else 0, 2f, 5f)
    }

    /** Couché sur le flanc, la tête d'un côté. */
    private fun lie() {
        posture = LIE
        if (dir != L && dir != R) dir = if (rnd.nextBoolean()) L else R
        hold(SIT2_POSE, if (dir == L) 2 else 3, 3f, 7f)
    }

    /** Il dort, d'une des quatre façons du dessin : longtemps, il respire doucement. */
    private fun sleep() {
        posture = SLEEP
        play(SLEEP_ANIM + rnd.nextInt(8), .9f, min = 8f, max = 22f)
    }

    /** Il fait le beau, assis sur ses pattes arrière, puis reste ainsi un instant (sa dernière image tient : voir [draw]). */
    private fun beg() {
        play(BEG, 5f, once = true)
        span = between(1.8f, 3f)
    }

    /** Il mange dans sa gamelle, dans le sens où il regarde ; repu, il fait souvent sa toilette. */
    private fun eat() {
        bowl = true
        play(EAT_ANIM + dir, 7f, min = 3f, max = 6f)
        if (rnd.nextInt(10) < 4) { posture = SIT; then = WASH_SIT }
    }

    /** Il feule vers la droite, le dos rond : vers le monstre. */
    private fun hiss() {
        posture = STAND; dir = R; bowl = false; leave()
        play(HISS_R, 3f, min = 1.6f, max = 2.4f)
    }

    // ── Le papillon ──────────────────────────────────────────────────────────────────────────

    /** Un papillon arrive d'un côté et voltige autour de lui : il le suit des yeux, le poursuit, lui donne des coups de patte. */
    private fun chase() {
        fly = true; flyLeave = false; flyClock = 0f; flyRetarget = 0f
        flyX = if (rnd.nextBoolean()) -ZONE_W / 2f - 6f else ZONE_W / 2f + 6f
        flyH = between(16f, 24f)
        flyLook = rnd.nextInt(FLY_COLORS.size)
        act = HUNT; t = 0f; span = between(7f, 11f); then = -1
        look()
    }

    /** Pendant la chasse : il regarde le papillon, le suit s'il s'éloigne, et le frappe quand il passe à portée. */
    private fun hunt() {
        if (!fly) { settle(); return }
        if (t >= span && !flyLeave) leave()
        val dx = flyX - x
        // Un coup de patte en cours : il le finit.
        if (drawing in PAW_ANIM until PAW_ANIM + 8) {
            if (t - swatAt >= art.cat(drawing, coat).frames.size / SWAT_FPS) look() else return
        }
        if (flyLeave) { look(); return }
        // À portée : un coup de patte, et le papillon s'envole un peu plus haut.
        if (abs(dx) < 10f && flyH < 11f && t - swatAt > 1.1f) {
            dir = when { dx < -4f -> if (z > 2f) L else DL; dx > 4f -> if (z > 2f) R else DR; else -> D }
            drawing = PAW_ANIM + dir; pose = -1; fps = SWAT_FPS; once = false; swatAt = t
            flyToH = between(14f, 22f); flyToX = (flyX + between(-12f, 12f)).coerceIn(-XMAX - 6f, XMAX + 6f)
            return
        }
        // Trop loin : il le suit, sans quitter son coin.
        if (abs(dx) > 14f && abs(flyX) < XMAX + 2f) {
            val step = (if (dx > 0f) 1f else -1f) * WALK_SPEED * 1.3f * lastDt
            x = (x + step).coerceIn(-XMAX, XMAX)
            dir = if (dx > 0f) R else L
            drawing = WALK_ANIM + dir; pose = -1; fps = 12f
            return
        }
        look()
    }

    /** L'instant du dernier coup de patte (dans le temps de la chasse). */
    private var swatAt = -9f
    /** Le pas de temps de la dernière image, pour la poursuite. */
    private var lastDt = 1f / 60f

    /** Il se tourne vers le papillon et le regarde, debout. */
    private fun look() {
        val dx = flyX - x
        dir = when { dx < -6f -> L; dx > 6f -> R; else -> D }
        drawing = STAND_POSE; pose = dir
    }

    /** Le papillon s'en va, en montant, par le côté le plus proche. */
    private fun leave() {
        if (!fly) return
        flyLeave = true
        flyToX = if (flyX < 0f) -ZONE_W / 2f - 30f else ZONE_W / 2f + 30f
        flyToH = 40f
    }

    private fun flutter(dt: Float) {
        flyClock += dt
        flyRetarget -= dt
        if (!flyLeave && flyRetarget <= 0f) {
            flyRetarget = between(.7f, 1.6f)
            // Il descend souvent près du chat, pour se faire attraper.
            flyToX = (x + between(-16f, 16f)).coerceIn(-XMAX - 4f, XMAX + 4f)
            flyToH = if (rnd.nextInt(3) == 0) between(14f, 22f) else between(5f, 11f)
        }
        val speed = if (flyLeave) 26f else 14f
        val dx = flyToX - flyX; val dh = flyToH - flyH
        val d = max(1f, abs(dx) + abs(dh))
        val move = minOf(d, speed * dt)
        flyX += dx / d * move; flyH += dh / d * move
        if (flyLeave && flyH >= 36f) {
            fly = false
            if (act == HUNT) { posture = STAND; hold(STAND_POSE, dir, .5f, 1.2f) }
        }
    }

    // ── Le dessin ────────────────────────────────────────────────────────────────────────────

    /**
     * Le chat dans son coin, dont le milieu est en [cx] et le bord de devant en [bottom] ; [shadow] : il a les pieds
     * près du chemin et y laisse une ombre. [time] : l'horloge de la bande, pour les petits battements.
     */
    fun draw(s: PxScreen, cx: Int, bottom: Int, shadow: Boolean, time: Float) {
        val fx = cx + x.roundToInt(); val fy = bottom - z.roundToInt()
        if (shadow) s.shade(fx - 6, fy, 12, 2, PxPal.MAROON, 2)
        val a = art.cat(drawing, coat)
        val n = a.frames.size
        val sp = when {
            pose >= 0 -> a.frames[pose.coerceAtMost(n - 1)]
            // Faire le beau : la dernière image tient jusqu'au bout.
            once && drawing == BEG -> a.frames[minOf((t * fps).toInt(), n - 1)]
            once -> a.frames[(t * fps).toInt().coerceAtLeast(0) % n]
            // Un coup de patte pendant la chasse : joué une fois depuis son début.
            act == HUNT && drawing >= PAW_ANIM && drawing < PAW_ANIM + 8 -> a.frames[minOf(((t - swatAt) * fps).toInt().coerceAtLeast(0), n - 1)]
            else -> a.at(t, fps)
        }
        // La gamelle : derrière lui s'il mange de dos, devant sinon (son museau y plonge).
        val back = dir == U || dir == UL || dir == UR
        if (bowl && back) bowl(s, fx, fy)
        a.put(s, sp, fx, fy)
        if (bowl && !back) bowl(s, fx, fy)
        if (posture == SLEEP) dozing(s, fx, fy)
        if (heart > 0f) {
            val k = 1f - heart / HEART_TIME
            if (heart > .25f || (heart * 20).toInt() and 1 == 0) s.blit(HEART, fx - 2, fy - 24 - (k * 8f).roundToInt())
        }
        if (fly) {
            val wings = ((time * 9f).toInt() and 1) == 0
            val bob = (sin(time * 7f) * 1.5f).roundToInt()
            s.blit(FLY_FRAMES[flyLook * 2 + if (wings) 0 else 1], cx + flyX.roundToInt() - 2, bottom - flyH.roundToInt() + bob - 2)
        }
    }

    /** La gamelle, juste devant son museau. */
    private fun bowl(s: PxScreen, fx: Int, fy: Int) {
        val (dx, dy) = when (dir) {
            L -> -12 to 0; R -> 12 to 0; DL -> -8 to 2; DR -> 8 to 2; D -> 0 to 3
            UL -> -5 to -6; UR -> 5 to -6; else -> 0 to -7
        }
        s.blit(BOWL, fx + dx - BOWL.w / 2, fy + dy - BOWL.h + 1)
    }

    /** Les « z » qui montent de sa tête quand il dort. */
    private fun dozing(s: PxScreen, fx: Int, fy: Int) {
        for (k in 0..1) {
            val p = ((zClock * .45f + k * .5f) % 1f)
            val zx = fx + 4 + (p * 6f).roundToInt() + (sin((zClock + k) * 3f) * 1f).roundToInt()
            val zy = fy - 14 - (p * 12f).roundToInt()
            if (p < .85f) s.blit(if (p < .4f) Z_SMALL else Z_BIG, zx, zy)
        }
    }

    private fun between(min: Float, max: Float): Float = min + rnd.nextFloat() * (max - min)

    companion object {
        /** Son coin de la bande, en pixels du jeu : sa largeur, sa profondeur (les pieds montent jusque-là au-dessus du bord de devant). */
        const val ZONE_W = 52
        const val DEPTH = 8
        /** Toute la hauteur que prend son coin, chat compris (pour le prendre au doigt). */
        const val ZONE_H = DEPTH + 22
        /** De combien de pixels le bord de devant de son coin descend sous la ligne des pieds de l'équipe. */
        const val BELOW = 3
        /** Jusqu'où ses pieds vont depuis le milieu de son coin. */
        private const val XMAX = ZONE_W / 2f - 11f
        private const val WALK_SPEED = 12f
        private const val DEPTH_SPEED = 5f
        private const val SWAT_FPS = 12f
        private const val HISS_CHANCE = .7f
        private const val HEART_TIME = 1.2f

        // Directions : l'ordre des poses debout du dessin (cat_stand).
        const val D = 0; const val U = 1; const val L = 2; const val R = 3
        const val DL = 4; const val DR = 5; const val UR = 6; const val UL = 7

        // Postures.
        private const val STAND = 0; private const val SIT = 1; private const val SIT2 = 2
        private const val LOAF = 3; private const val LIE = 4; private const val SLEEP = 5

        // Ce qu'il fait.
        private const val HOLD = 0; private const val PLAY = 1; private const val WALK = 2; private const val HUNT = 3

        /** Ses dessins, dans `personnages/chat.txt` (`cat_<nom>`) ; les rangs plus bas s'y réfèrent. */
        val NAMES = arrayOf(
            "sit", "stand", "sit2", "loaf",
            "walk_d", "walk_u", "walk_l", "walk_r", "walk_dl", "walk_dr", "walk_ur", "walk_ul",
            "sleep1_l", "sleep1_r", "sleep2_l", "sleep2_r", "sleep3_l", "sleep3_r", "sleep4_l", "sleep4_r",
            "eat_d", "eat_u", "eat_l", "eat_r", "eat_dl", "eat_dr", "eat_ur", "eat_ul",
            "meow_sit", "meow_stand", "meow_sit2", "meow_loaf",
            "yawn_sit", "yawn_stand", "yawn_sit2", "yawn_loaf",
            "wash_sit", "wash_stand", "wash_loaf",
            "scratch_l", "scratch_r", "hiss_l", "hiss_r", "sulk",
            "paw_d", "paw_u", "paw_l", "paw_r", "paw_dl", "paw_dr", "paw_ur", "paw_ul",
            "beg")
        /** Assis (6 poses), debout (8, une par direction), assis la queue dressée et couché sur le flanc (6), en boule (10). */
        const val SIT_POSE = 0
        const val STAND_POSE = 1
        const val SIT2_POSE = 2
        const val LOAF_POSE = 3
        /** Les marches, les repas et les coups de patte : le rang du premier, plus la direction. */
        const val WALK_ANIM = 4
        const val SLEEP_ANIM = 12
        const val EAT_ANIM = 20
        const val MEOW_SIT = 28; const val MEOW_STAND = 29; const val MEOW_SIT2 = 30; const val MEOW_LOAF = 31
        const val YAWN_SIT = 32; const val YAWN_STAND = 33; const val YAWN_SIT2 = 34; const val YAWN_LOAF = 35
        const val WASH_SIT = 36; const val WASH_STAND = 37; const val WASH_LOAF = 38
        const val SCRATCH_L = 39; const val SCRATCH_R = 40
        const val HISS_L = 41; const val HISS_R = 42
        const val SULK = 43
        const val PAW_ANIM = 44
        const val BEG = 52

        private const val O = 0xFF120E14.toInt()
        private fun sprite(rows: Array<String>, vararg colors: Pair<Char, Int>): PxSprite {
            val w = rows[0].length; val h = rows.size
            val map = colors.toMap()
            return PxSprite(w, h, IntArray(w * h) { i -> map[rows[i / w][i % w]] ?: 0 })
        }

        /** La gamelle : un bol bleu plein de croquettes. */
        private val BOWL = sprite(arrayOf(
            "..kKkKk..",
            ".OkKkKkO.",
            "ObbbbbbbO",
            ".OBBBBBO.",
            "..OOOOO.."),
            'O' to O, 'b' to 0xFF5A8CD8.toInt(), 'B' to 0xFF3A5FA8.toInt(), 'k' to 0xFF8A5A2B.toInt(), 'K' to 0xFFB98048.toInt())

        /** Le cœur qui monte quand on le touche. */
        val HEART = sprite(arrayOf(
            ".O.O.",
            "OpOpO",
            "OpppO",
            ".OpO.",
            "..O.."),
            'O' to O, 'p' to 0xFFF27DA5.toInt())

        private val Z_SMALL = sprite(arrayOf(
            "ww.",
            ".w.",
            ".ww"),
            'w' to 0xFFE8F0FF.toInt())
        private val Z_BIG = sprite(arrayOf(
            "wwww",
            "..w.",
            ".w..",
            "wwww"),
            'w' to 0xFFE8F0FF.toInt())

        /** Les couleurs des papillons (ailes claires, ailes sombres). */
        private val FLY_COLORS = arrayOf(0xFFF6F2E8.toInt() to 0xFFB9B4A8.toInt(), 0xFFF7D44A.toInt() to 0xFFC99A1E.toInt(),
            0xFF7FC4F2.toInt() to 0xFF3E7FC2.toInt(), 0xFFF29BC4.toInt() to 0xFFC0638F.toInt())
        /** Pour chaque couleur : ailes levées, puis ailes à plat. */
        private val FLY_FRAMES = Array(FLY_COLORS.size * 2) { i ->
            val (light, dark) = FLY_COLORS[i / 2]
            if (i % 2 == 0) sprite(arrayOf(
                "w...w",
                "wd.dw",
                ".dOd.",
                "..O.."),
                'w' to light, 'd' to dark, 'O' to O)
            else sprite(arrayOf(
                ".....",
                ".....",
                "wdOdw",
                ".dOd."),
                'w' to light, 'd' to dark, 'O' to O)
        }
    }
}
