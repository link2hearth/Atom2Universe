package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Les espèces d'ennemis : image, solidité, valeur, et ce qui arrive quand ils meurent ou s'échappent. */
enum class EKind(val sprite: String, val hp: Int, val score: Int, val medals: Int, val boom: Float,
                 val ground: Boolean = false, val counts: Boolean = true, val passive: Boolean = false) {
    GRUNT("grunt", 8, 100, 1, 11f),
    SWOOP("swoop", 8, 120, 1, 11f),
    DIVER("diver", 14, 150, 1, 12f),
    GUNNER("gunner", 45, 300, 2, 16f),
    SPINNER("spinner", 60, 400, 2, 16f),
    TANK("tank", 140, 1200, 5, 26f),
    CARRIER("carrier", 24, 500, 0, 17f, counts = false),
    MINE("mine", 18, 150, 0, 13f) {
        override fun onKill(w: SfWorld, e: SfEnemy) = w.ringOf(e.x, e.y, w.dense(8), 72f, SfWorld.B_GREEN, e.salt * .01f)
    },
    TURRET("turret", 30, 300, 2, 15f, ground = true),
    REACTOR("reactor", 90, 2500, 6, 28f, ground = true, passive = false) {
        override fun onKill(w: SfWorld, e: SfEnemy) { w.objectiveDone++; w.script.objectiveChanged() }
        override fun onEscape(w: SfWorld, e: SfEnemy) { w.objectiveLost++; w.script.objectiveChanged() }
    },
    INVADER_A("invader_a1", 8, 150, 1, 11f),
    INVADER_B("invader_b1", 14, 250, 1, 12f),
    FREIGHTER("freighter", 150, 3000, 8, 34f) {
        override fun onKill(w: SfWorld, e: SfEnemy) { w.objectiveDone++; w.script.objectiveChanged() }
        override fun onEscape(w: SfWorld, e: SfEnemy) { w.objectiveLost++; w.script.objectiveChanged() }
    },
    SNIPER("sniper", 50, 400, 2, 16f),
    ROCK_L("", 40, 200, 1, 22f, counts = false) {
        override fun onKill(w: SfWorld, e: SfEnemy) = split(w, e, ROCK_M)
    },
    ROCK_M("", 16, 100, 0, 14f, counts = false) {
        override fun onKill(w: SfWorld, e: SfEnemy) = split(w, e, ROCK_S)
    },
    ROCK_S("", 7, 50, 1, 8f, counts = false),
    /** La tête d'un serpent : ses anneaux suivent sa trace. */
    SNAKE_HEAD("snake_head", 30, 400, 2, 14f),
    SNAKE("snake", 11, 120, 1, 10f),
    /** Le porte-bouclier : fermé, il arrête tout ce qui monte droit vers lui ; il s'ouvre pour tirer. */
    SHIELDER("shielder", 60, 700, 3, 17f),
    /** Les pylônes vont par deux ; entre eux, une barrière qui s'allume et s'éteint. */
    PYLON("pylon", 36, 450, 2, 14f),
    /** Le semeur traverse le haut de l'écran en lâchant des balles qui flottent, puis tombent. */
    SOWER("sower", 34, 450, 2, 15f),
    /** Le lumen doré ne tire pas ; abattu, il change toutes les balles de l'écran en cristaux. */
    LUMEN("lumen", 45, 5000, 6, 20f, counts = false) {
        override fun onKill(w: SfWorld, e: SfEnemy) {
            w.cancelBullets(true)
            w.pop(e.x, e.y - 16f, w.out.text(SfText.POP_GOLD), PxPal.YELLOW)
            if (w.mission.objective == SfObjective.GOLD) { w.objectiveDone++; w.script.objectiveChanged() }
        }
        override fun onEscape(w: SfWorld, e: SfEnemy) { if (w.mission.objective == SfObjective.GOLD) { w.objectiveLost++; w.script.objectiveChanged() } }
    },
    MIDBOSS("midboss", 450, 8000, 10, 40f),
    BOSS1("boss1", 800, 30000, 0, 44f), BOSS2("boss2", 900, 35000, 0, 44f), BOSS3("boss3", 1000, 40000, 0, 44f),
    BOSS4("boss4", 1050, 45000, 0, 44f), BOSS5("boss5", 1100, 50000, 0, 44f), BOSS6("boss6", 1200, 55000, 0, 44f),
    BOSS7("boss7", 1300, 60000, 0, 44f), BOSS8("boss8", 1800, 100000, 0, 44f),
    BOSS9("boss9", 1400, 70000, 0, 44f), BOSS10("boss10", 1500, 80000, 0, 44f), BOSS11("boss11", 1600, 90000, 0, 44f),
    BOSS12("boss12", 2300, 150000, 0, 48f);

    open fun onKill(w: SfWorld, e: SfEnemy) {}
    open fun onEscape(w: SfWorld, e: SfEnemy) {}

    protected fun split(w: SfWorld, e: SfEnemy, into: EKind) {
        for (side in intArrayOf(-1, 1)) w.spawn(into, e.x + side * 5f, e.y).apply {
            vx = side * (22f + w.rnd.nextFloat() * 34f); vy = e.vy * .7f + 18f + w.rnd.nextFloat() * 30f
        }
    }
}

class SfEnemy(val kind: EKind, private val art: SfArt, var x: Float, var y: Float, val salt: Int) {
    var hp = kind.hp.toFloat()
    var maxHp = hp
    var t = 0f
    var flash = 0f
    var dead = false
    /** Intouchable (entrée en scène d'un boss, changement de palier). */
    var shielded = false
    var move = MV_LINE
    var vx = 0f; var vy = 0f
    var a = 0f; var b = 0f; var c = 0f; var d = 0f
    var phase = 0
    var fireT = .6f + (salt % 100) / 70f
    var drop = 0
    var shooter = false
    var brain: SfBrain? = null
    /** Numéro unique dans la mission, et escadrille d'appartenance (-1 : aucune). */
    var id = 0
    var group = -1
    /** Arme de la gemme que porte l'escadrille, plus un (0 : pas de liseré). */
    var tint = 0
    /** Porte-bouclier : bouclier fermé, et temps avant de l'ouvrir ou de le refermer. */
    var guard = true
    private var guardT = 1.6f + (salt % 50) / 40f
    /** Pylônes : son jumeau, l'état de la barrière et le temps avant qu'elle change. */
    var mate: SfEnemy? = null
    var fenceOn = false
    var fenceT = 0f
    private val frames: Array<PxSprite> = when (kind) {
        EKind.ROCK_L -> arrayOf(art.rocks[0][salt and 1]); EKind.ROCK_M -> arrayOf(art.rocks[1][salt and 1]); EKind.ROCK_S -> arrayOf(art.rocks[2][salt and 1])
        EKind.INVADER_A -> arrayOf(art.sheet["invader_a1"], art.sheet["invader_a2"])
        EKind.INVADER_B -> arrayOf(art.sheet["invader_b1"], art.sheet["invader_b2"])
        EKind.MINE -> art.mine(salt) ?: arrayOf(art.sheet["pod"])
        else -> arrayOf(art.foe(kind.sprite, salt) ?: art.sheet["pod"])
    }
    val sprite get() = frames[0]
    // Les dessins du pack sont plus grands que les nôtres, ailes comprises : leur zone de touche est prise plus serrée.
    val hw = frames[0].w * if (art.isPack(frames[0])) .32f else .42f
    val hh = frames[0].h * if (art.isPack(frames[0])) .30f else .40f
    /** Le canon des chars et des tourelles, tiré du pack : il suit le joueur, en huit directions. */
    private val gun = if (kind == EKind.TANK || kind == EKind.TURRET) art.turret(1 + salt % 3, art.familyColor(salt)) else null

    /** La barrière de ce pylône (le gauche de la paire) est-elle dangereuse dans [ahead] secondes ? */
    fun fenceLive(ahead: Float): Boolean {
        val m = mate ?: return false
        if (c <= 0f || m.dead) return false
        return fenceOn || fenceT < ahead
    }

    fun update(w: SfWorld, dt: Float) {
        val px = w.px; val py = w.py
        when (move) {
            MV_LINE -> { x += vx * dt; y += vy * dt }
            MV_SINE -> { y += vy * dt; x = a + sin(t * c) * b }
            MV_PATH -> {
                val u = t / b
                if (u >= 1f) { w.escape(this); return }
                x = SfPaths.x(a.toInt(), u, c > 0f); y = SfPaths.y(a.toInt(), u) * min(1f, w.h / 600f)
            }
            MV_HOVER -> when (phase) {
                0 -> { x += (a - x) * min(1f, dt * 2.6f); y += (b - y) * min(1f, dt * 2.6f); if (abs(y - b) < 3f) { phase = 1; d = c } }
                1 -> {
                    d -= dt
                    // Le tireur d'élite se fige tant que son rayon est annoncé ou tire : la bande montre où il frappera.
                    if (kind == EKind.SNIPER) { if (w.beams.none { it.owner === this }) x += (px - x).coerceIn(-34f * dt, 34f * dt) }
                    else x = a + sin(t * 1.3f) * 8f
                    if (d <= 0f) phase = 2
                }
                else -> { vy -= 160f * dt; y += vy * dt; if (y < -hh - 12f) { w.escape(this); return } }
            }
            MV_DIVE -> when (phase) {
                0 -> { y += 80f * dt; x += (px - x).coerceIn(-70f * dt, 70f * dt); if (y >= a) { phase = 1; d = .42f } }
                1 -> { d -= dt; flash = if ((d * 20f).toInt() and 1 == 0) .02f else 0f
                    if (d <= 0f) { val n = sqrt((px - x) * (px - x) + (py - y) * (py - y)).coerceAtLeast(1f); vx = (px - x) / n * 300f; vy = (py - y) / n * 300f; phase = 2 } }
                else -> { x += vx * dt; y += vy * dt }
            }
            MV_GROUND -> y += w.back.speed * dt
            MV_SIDE -> { x += vx * dt; y = a + sin(t * 2f) * 7f; if ((vx > 0 && x > SfWorld.W + 30f) || (vx < 0 && x < -30f)) { w.escape(this); return } }
            MV_SEEK -> { val n = sqrt((px - x) * (px - x) + (py - y) * (py - y)).coerceAtLeast(1f); x += (px - x) / n * 26f * dt; y += ((py - y) / n * 26f + 22f) * dt }
            MV_FORM -> { x = w.formation.x(a.toInt()); y = w.formation.y(b.toInt()) }
            MV_BOSS -> brain?.update(w, this, dt)
            MV_FENCE -> { y += vy * dt; x = a + sin(t * .7f) * b }
            MV_LUMEN -> {
                // Il descend se montrer, danse un moment, puis remonte s'il n'a pas été abattu.
                val ox = x
                if (t < c) { y += (b - y) * min(1f, dt * 1.4f); x = (a + sin(t * .8f) * 50f).coerceIn(24f, SfWorld.W - 24f) }
                else { y -= 80f * dt; if (y < -hh - 10f) { w.escape(this); return } }
                vx = (x - ox) / dt
                if (w.rnd.nextInt(5) == 0) w.particle(x + (w.rnd.nextFloat() - .5f) * hw * 2f, y + (w.rnd.nextFloat() - .5f) * hh * 2f, 0f, 22f, .35f, if (w.rnd.nextBoolean()) PxPal.YELLOW else PxPal.CREAM)
            }
        }
        if (y > w.h + hh + 14f || x < -70f || x > SfWorld.W + 70f) { w.escape(this); return }
        if (w.status != SfWorld.Status.PLAYING || y < 6f) return
        val low = y > w.h * .7f
        fireT -= dt
        when (kind) {
            EKind.GRUNT, EKind.SWOOP -> if (shooter && fireT <= 0f && !low) { fireT = 2.5f; w.bullet(x, y + hh, w.aim(x, y), 104f, SfWorld.B_PINK) }
            EKind.GUNNER -> if (phase == 1 && fireT <= 0f) { fireT = 1.3f; w.fan(x, y + hh, w.aim(x, y), w.dense(3), .5f, 112f, SfWorld.B_PINK) }
            EKind.SPINNER -> if (fireT <= 0f) { fireT = 1.55f; w.ringOf(x, y, w.dense(10), 80f, SfWorld.B_ORANGE, t) }
            EKind.TANK -> if (fireT <= 0f && !low) {
                fireT = 2.1f
                w.fan(x, y + hh, w.aim(x, y), w.dense(5), .9f, 92f, SfWorld.B_ORANGE)
                w.after(.35f) { if (!dead) { w.bullet(x - 13f, y + hh, w.aim(x - 13f, y), 170f, SfWorld.B_NEEDLE); w.bullet(x + 13f, y + hh, w.aim(x + 13f, y), 170f, SfWorld.B_NEEDLE) } }
            }
            EKind.TURRET -> if (fireT <= 0f && !low) { fireT = 1.9f; w.bullet(x, y, w.aim(x, y), 150f, SfWorld.B_NEEDLE) }
            EKind.FREIGHTER -> if (fireT <= 0f && !low) { fireT = 2.4f; w.bullet(x, y + hh * .5f, w.aim(x, y), 78f, SfWorld.B_BIG) }
            EKind.SNIPER -> if (phase == 1 && fireT <= 0f) { fireT = 2.9f; w.beam(x, y + hh, 6f, 1f / w.level.speed, .45f, this) }
            EKind.MINE -> if (abs(px - x) < 26f && abs(py - y) < 26f) w.hurt(this, 999f)
            EKind.SNAKE_HEAD -> if (fireT <= 0f && !low) { fireT = 1.9f; w.fan(x, y + hh, w.aim(x, y), w.dense(3), .42f, 100f, SfWorld.B_PINK) }
            EKind.SNAKE -> if (shooter && fireT <= 0f && !low) { fireT = 2.8f + (salt % 7) * .1f; w.bullet(x, y, w.aim(x, y), 84f, SfWorld.B_ORANGE) }
            EKind.SHIELDER -> {
                guardT -= dt
                if (guardT <= 0f) {
                    guard = !guard
                    guardT = if (guard) 2.4f else 1.3f
                    // Il ne s'ouvre que pour tirer : c'est le moment de frapper.
                    if (!guard && !low) { w.fan(x, y + hh, w.aim(x, y), w.dense(5), .7f, 104f, SfWorld.B_PINK); w.ringOf(x, y, w.dense(8), 70f, SfWorld.B_ORANGE, t) }
                }
            }
            EKind.PYLON -> {
                val m = mate
                if (c > 0f && m != null && !m.dead) {
                    fenceT -= dt
                    if (!fenceOn && fenceT in 0f..1.05f && fenceT + dt > 1.05f) w.charged()
                    if (fenceT <= 0f) { fenceOn = !fenceOn; fenceT = if (fenceOn) 1.3f else 1.9f; if (fenceOn) w.out.sfx(Sfx.BEAM) }
                    if (fenceOn && w.alive && abs(py - y) < 2.5f + SfWorld.HIT_R && px > x && px < m.x) w.hitPlayer()
                } else fenceOn = false
                if (fireT <= 0f && !low) { fireT = 2.8f; w.bullet(x, y, w.aim(x, y), 92f, SfWorld.B_PINK) }
            }
            EKind.SOWER -> if (fireT <= 0f) { fireT = .34f; w.bullet(x, y + hh, (PI / 2).toFloat(), 8f, SfWorld.B_VIOLET, accel = 92f) }
            else -> Unit
        }
    }

    fun draw(w: SfWorld, s: PxScreen) {
        // Les envahisseurs battent la mesure de la formation ; la mine tourne sur elle-même.
        val raw = frames[(if (kind == EKind.MINE) (t * 12f).toInt() + salt else w.formation.beat + salt).mod(frames.size)]
        // Une escadrille qui porte une gemme est bordée de la couleur de l'arme.
        val f = if (tint > 0) art.rim(raw, tint - 1) else raw
        val white = if (flash > 0f) PxPal.WHITE else 0
        if (kind == EKind.PYLON) drawFence(w, s)
        // La tourelle du pack n'est qu'un canon ; sur un char, il se pose au milieu de la caisse.
        if (kind == EKind.TURRET && gun != null) { gun.draw(s, x.roundToInt(), y.roundToInt(), w.aim(x, y), white); return }
        s.blitC(f, x, y, white)
        when (kind) {
            EKind.TANK -> gun?.draw(s, x.roundToInt(), y.roundToInt(), w.aim(x, y), white)
            // Le canon de la tourelle suit le joueur : c'est lui qui annonce d'où viendra le tir.
            EKind.TURRET -> {
                val a = w.aim(x, y)
                val ix = x.roundToInt(); val iy = y.roundToInt()
                s.line(ix, iy, ix + (cos(a) * 9f).roundToInt(), iy + (sin(a) * 9f).roundToInt(), PxPal.BLACK)
                s.line(ix + 1, iy, ix + 1 + (cos(a) * 9f).roundToInt(), iy + (sin(a) * 9f).roundToInt(), PxPal.PALE)
            }
            EKind.CARRIER -> if ((t * 5f).toInt() and 1 == 0) s.rect(x.roundToInt() - 1, y.roundToInt() - 1, 3, 3, PxPal.WHITE)
            EKind.SHIELDER -> drawShield(s)
            EKind.LUMEN -> { val r = 13f + ((t * 6f).toInt() and 1); s.ring(x, y, r, PxPal.YELLOW, true); s.ring(x, y, r + 3f, PxPal.CREAM, (t * 3f).toInt() and 1 == 0) }
            else -> Unit
        }
    }

    /** Le bouclier : un arc épais sous l'appareil quand il est fermé, relevé au-dessus quand il tire. */
    private fun drawShield(s: PxScreen) {
        val half = (hw + 4f).toInt()
        val ix = x.roundToInt()
        val base = if (guard) (y + hh + 3f).roundToInt() else (y - hh - 2f).roundToInt()
        for (dx in -half..half) {
            val bend = (dx * dx) / (half * 2.2f)
            val yy = if (guard) base - bend.toInt() else base + bend.toInt()
            val edge = abs(dx) >= half - 1
            s.px(ix + dx, yy, if (guard) (if (edge) PxPal.STEEL else PxPal.WHITE) else PxPal.STEEL)
            s.px(ix + dx, yy + 1, if (guard) PxPal.PALE else PxPal.SLATE)
            if (guard) s.px(ix + dx, yy + 2, PxPal.STEEL)
        }
    }

    /**
     * La barrière, dessinée par le pylône de gauche : un pointillé qui relie la paire, puis l'annonce
     * (bande tramée de rouge entre deux traits pleins), puis le rayon lui-même.
     */
    private fun drawFence(w: SfWorld, s: PxScreen) {
        val m = mate ?: return
        if (c <= 0f || m.dead) return
        val x0 = x.roundToInt() + 5; val x1 = m.x.roundToInt() - 5; val iy = y.roundToInt()
        if (x1 <= x0) return
        when {
            fenceOn -> {
                s.rect(x0, iy - 3, x1 - x0, 7, PxPal.MAROON); s.rect(x0, iy - 2, x1 - x0, 5, PxPal.RED)
                s.rect(x0, iy - 1, x1 - x0, 3, PxPal.YELLOW); s.rect(x0, iy, x1 - x0, 1, PxPal.WHITE)
                var xx = x0 + w.rnd.nextInt(5)
                while (xx < x1) { s.px(xx, iy + if (w.rnd.nextBoolean()) 4 else -4, PxPal.FLAME); xx += 3 + w.rnd.nextInt(5) }
            }
            fenceT < 1.05f -> {
                val late = fenceT < .3f
                s.shade(x0, iy - 3, x1 - x0, 7, if (late) PxPal.RED else PxPal.MAROON, 2)
                val edge = if (late) (if ((w.time * 20f).toInt() and 1 == 0) PxPal.YELLOW else PxPal.WHITE) else if ((w.time * 8f).toInt() and 1 == 0) PxPal.RED else PxPal.FLAME
                s.rect(x0, iy - 4, x1 - x0, 1, edge); s.rect(x0, iy + 4, x1 - x0, 1, edge)
            }
            else -> { var xx = x0; while (xx < x1) { s.px(xx, iy, PxPal.STEEL); xx += 4 } }
        }
    }

    companion object {
        const val MV_LINE = 0; const val MV_SINE = 1; const val MV_PATH = 2; const val MV_HOVER = 3; const val MV_DIVE = 4
        const val MV_GROUND = 5; const val MV_SIDE = 6; const val MV_SEEK = 7; const val MV_FORM = 8; const val MV_BOSS = 9
        const val MV_FENCE = 10; const val MV_LUMEN = 11
    }
}

/**
 * Les trajectoires d'escadrille, à la manière des vieux jeux d'arcade : des courbes lisses passant
 * par quelques points. Chacune existe aussi en miroir.
 */
object SfPaths {
    const val LOOP = 0; const val UTURN = 1; const val CROSS = 2; const val ZIGZAG = 3; const val ARC = 4; const val HOOK = 5
    const val SWIRL = 6; const val SNAKE = 7; const val DROP = 8
    private val PX = arrayOf(
        floatArrayOf(-20f, 110f, 250f, 305f, 235f, 150f, 200f, 300f, 390f),
        floatArrayOf(60f, 68f, 90f, 150f, 212f, 232f, 240f),
        floatArrayOf(-20f, 100f, 200f, 290f, 330f, 300f, 260f),
        floatArrayOf(300f, 80f, 280f, 80f, 280f, 180f, 180f),
        floatArrayOf(-20f, 60f, 140f, 220f, 300f, 380f),
        floatArrayOf(110f, 110f, 130f, 200f, 270f, 250f, 160f, 60f, -30f),
        // Un tourbillon autour du centre, puis la sortie par le haut de l'autre côté.
        floatArrayOf(-20f, 100f, 240f, 300f, 270f, 180f, 90f, 60f, 110f, 250f, 390f),
        // Un long S qui balaie tout l'écran de haut en bas.
        floatArrayOf(40f, 300f, 320f, 60f, 40f, 300f, 320f, 180f),
        // Il plonge au centre, ralentit, et repart sur le côté.
        floatArrayOf(150f, 160f, 180f, 200f, 260f, 330f, 400f)
    )
    private val PY = arrayOf(
        floatArrayOf(50f, 130f, 250f, 370f, 430f, 370f, 240f, 120f, 30f),
        floatArrayOf(-20f, 150f, 300f, 380f, 300f, 150f, -30f),
        floatArrayOf(110f, 150f, 210f, 300f, 420f, 560f, 720f),
        floatArrayOf(-20f, 120f, 240f, 360f, 480f, 640f, 780f),
        floatArrayOf(230f, 170f, 120f, 120f, 170f, 230f),
        floatArrayOf(-20f, 120f, 260f, 330f, 260f, 150f, 110f, 170f, 260f),
        floatArrayOf(80f, 60f, 90f, 180f, 290f, 330f, 290f, 180f, 90f, 60f, 40f),
        floatArrayOf(-20f, 40f, 160f, 220f, 340f, 420f, 560f, 720f),
        floatArrayOf(-20f, 120f, 220f, 270f, 290f, 280f, 250f)
    )

    fun x(id: Int, u: Float, mirror: Boolean): Float { val v = spline(PX[id], u); return if (mirror) SfWorld.W - v else v }
    fun y(id: Int, u: Float): Float = spline(PY[id], u)

    private fun spline(p: FloatArray, u: Float): Float {
        val f = u.coerceIn(0f, .9999f) * (p.size - 1)
        val i = f.toInt(); val t = f - i
        val p0 = p[(i - 1).coerceAtLeast(0)]; val p1 = p[i]; val p2 = p[i + 1]; val p3 = p[(i + 2).coerceAtMost(p.size - 1)]
        return .5f * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t)
    }
}

/**
 * La formation des envahisseurs : un bloc qui va d'un bord à l'autre et descend d'un cran à chaque
 * demi-tour, de plus en plus vite à mesure qu'il se vide. S'il atteint la ligne de défense, c'est perdu.
 */
class SfFormation(private val w: SfWorld) {
    private var active = false
    private var cols = 0; private var rows = 0
    private var offX = 0f; private var offY = 0f; private var dir = 1f
    private var fireT = 1.5f
    private var total = 0
    var beat = 0; private set
    private var beatT = 0f
    val line: Float get() = w.h - 150f
    val alive: Int get() = w.enemies.count { it.move == SfEnemy.MV_FORM && !it.dead }
    val running: Boolean get() = active

    fun start(rows: Int, cols: Int) {
        this.rows = rows; this.cols = cols; offX = 0f; offY = -rows * 26f - 20f; dir = 1f; active = true; total = rows * cols
        for (r in 0 until rows) for (c in 0 until cols) w.spawn(if (r < 2) EKind.INVADER_B else EKind.INVADER_A, 0f, -40f).apply {
            move = SfEnemy.MV_FORM; a = c.toFloat(); b = r.toFloat()
        }
    }

    fun x(col: Int) = (SfWorld.W - (cols - 1) * 30f) / 2f + col * 30f + offX
    fun y(row: Int) = 46f + row * 26f + offY

    fun update(dt: Float) {
        beatT += dt; if (beatT > .45f) { beatT = 0f; beat++ }
        if (!active) return
        val left = alive
        if (left == 0) { active = false; return }
        if (offY < 0f) { offY = min(0f, offY + 70f * dt); return }
        val speed = 16f + 62f * (1f - left.toFloat() / total)
        offX += dir * speed * dt
        var minC = cols; var maxC = -1; var low = 0
        for (e in w.enemies) if (e.move == SfEnemy.MV_FORM && !e.dead) { minC = min(minC, e.a.toInt()); maxC = maxOf(maxC, e.a.toInt()); low = maxOf(low, e.b.toInt()) }
        if ((dir > 0 && x(maxC) > SfWorld.W - 16f) || (dir < 0 && x(minC) < 16f)) { dir = -dir; offY += 9f }
        if (y(low) > line) w.fail(SfText.FAIL_LINE)
        fireT -= dt
        if (fireT <= 0f) {
            fireT = (.95f - .5f * (1f - left.toFloat() / total)) / w.level.density
            // Seul le plus bas d'une colonne tire : comme autrefois, on se cache sous les autres.
            val col = minC + w.rnd.nextInt(maxC - minC + 1)
            val e = w.enemies.filter { it.move == SfEnemy.MV_FORM && !it.dead && it.a.toInt() == col }.maxByOrNull { it.b }
            if (e != null) {
                if (e.kind == EKind.INVADER_B && w.rnd.nextInt(3) == 0) w.fan(e.x, e.y + 8f, PI.toFloat() / 2, 3, .5f, 96f, SfWorld.B_GREEN)
                else w.bullet(e.x, e.y + 8f, PI.toFloat() / 2, 118f, SfWorld.B_GREEN)
            }
        }
    }
}
