package com.Atom2Universe.app.games.flipper

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class FlSfx {
    FLIP, BUMP, SLING, WALL, TARGET, BANK, LANE, LANES, SPIN, HOLE, EJECT, LAUNCH, RAMP, DRAIN, SAVE,
    MISSION, DONE, LOCK, MULTI, JACKPOT, SUPER, EXTRA, BONUS, OVER, UI, BACK
}

enum class FlText {
    TITLE, PLAY, BEST, PAUSED, RESUME, QUIT, SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, WAVE, AGAIN,
    // La page d'aide : une ligne par ennemi et par bonus.
    H_BIG, H_CARRIER, H_FREEZER, H_SHRINKER, H_WIDENER, H_DIGGER, H_HEALER, H_GUARD, H_BOSS,
    H_MULTI, H_FIRE, H_WALL, H_PIPS, H_TIP
}

/** Ce que le jeu demande à son hôte : un bruitage, un texte traduit. */
interface FlOut {
    fun sfx(s: FlSfx)
    fun text(t: FlText, vararg args: Any): String
}

/** Les mesures du jeu, en pixels du jeu. La salle fait toujours 360 de large ; sa hauteur suit l'écran. */
object Fl {
    const val W = 360
    const val HUD = 30
    const val MIN_TH = 554
    const val MAX_TH = 760
    const val MIN_H = HUD + MIN_TH

    /** Rayon de la bille. */
    const val R = 6.5f
    const val GRAV = 800f
    const val VMAX = 1250f
    /** Pas de calcul par pas de jeu : bille et batteur ne se rapprochent jamais de plus de trois pixels d'un coup. */
    const val SUB = 8

    // Batteurs : longueur, rayons au pivot et au bout, angles (repos sous l'horizontale, levé au-dessus).
    const val FLIP_L = 66f
    const val FLIP_RB = 6f
    const val FLIP_RT = 4f
    const val FLIP_REST = .5f
    const val FLIP_UP = .45f
    /** Le batteur atteint sa pleine vitesse en quelques millièmes de seconde, puis la garde jusqu'à sa butée. */
    const val FLIP_W_UP = 16f
    const val FLIP_ACC_UP = 3000f
    const val FLIP_W_DOWN = 14f
    const val FLIP_ACC_DOWN = 900f
    /** Ce que le caoutchouc du batteur rend de la vitesse, et combien il accroche la bille. */
    const val FLIP_E = .3f
    const val FLIP_MU = .5f

    const val WALL_E = .5f
    const val WALL_MU = .2f

    // Ennemis : ils arrivent rangés en colonnes et en lignes, et repoussent la bille qui les touche.
    const val COLS = 7
    const val COL_DX = 44f
    const val ROW_DY = 34f
    const val FOE_TOP = 66f
    const val FOE_KICK = 340f
    /** Quand un ennemi atteint la ligne, toute la vague recule d'autant. */
    const val RETREAT = 120f
    const val LIVES = 3
    const val MAX_LIVES = 5
    const val MAX_BALLS = 4
    /** Durée du gel d'un batteur, et des autres sorts (batteur raccourci, écarté, trappe ouverte). */
    const val FREEZE = 2f
    const val CURSE = 5f
    /** Longueur d'un batteur raccourci, et recul d'un batteur écarté le long de sa pente. */
    const val FLIP_SHORT = 48f
    const val SPREAD = 16f
    /** Durée de la bille de feu et de la barrière du milieu. */
    const val FIRE = 8f
    const val WALL = 10f
}

/**
 * Un morceau de décor solide : un trait épais de [r], aux bouts arrondis. [e] : ce qu'il rend de la
 * vitesse de la bille ; [mu] : combien il l'accroche, ce qui la fait rouler au lieu de glisser.
 */
class FlSeg(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val r: Float, val e: Float, val mu: Float, val kind: Int) {
    val dx = x1 - x0
    val dy = y1 - y0
    val len2 = dx * dx + dy * dy
    /** Ouvert, le morceau n'arrête plus la bille : c'est une trappe. */
    var open = false

    companion object {
        const val WALL = 0
        /** Une pente qui ramène la bille sur un batteur. */
        const val SLOPE = 1
        /** Sous une pente : le bord de ce qui est plein. */
        const val APRON = 2
        /** Un mur caché dans le plein : il garde dans la salle une bille tombée par une trappe. */
        const val INNER = 3
    }
}

/**
 * La salle : une voûte, deux murs et deux pentes qui descendent jusqu'aux batteurs. Les côtés sont
 * fermés : la bille ne se perd qu'entre les deux batteurs.
 */
class FlTable(val th: Int) {
    val segs = ArrayList<FlSeg>()
    val b = th.toFloat()
    val pivotX = floatArrayOf(CENTER - PIVOT_DX, CENTER + PIVOT_DX)
    val pivotY = b - 70f
    /** Le haut des pentes, là où elles quittent les murs, et le bout de la pente gauche. */
    val slopeTop: Float
    val slopeEndX: Float
    val slopeEndY: Float
    /** La ligne que les ennemis ne doivent pas atteindre. */
    val line: Float
    /** Dans chaque pente, le morceau qu'un sort peut ouvrir en trappe. */
    val holes: Array<FlSeg>

    init {
        // La voûte : une demi-ellipse d'un mur à l'autre.
        var px = LEFT; var py = ARCH_Y
        val n = 32
        for (i in 1..n) {
            val t = PI.toFloat() * i / n
            val x = CENTER - (CENTER - LEFT) * cos(t); val y = ARCH_Y - ARCH_RY * sin(t)
            add(px, py, x, y, 1.5f, .45f, FlSeg.WALL)
            px = x; py = y
        }
        // Les pentes prolongent exactement le dessus des batteurs au repos : la bille y roule sans sauter.
        val ca = cos(Fl.FLIP_REST); val sa = sin(Fl.FLIP_REST)
        val lift = Fl.FLIP_RB - SLOPE_R
        val ex = pivotX[0] + sa * lift - ca * 7f; val ey = pivotY - ca * lift - sa * 7f
        slopeTop = ey - (ex - LEFT) * sa / ca
        slopeEndX = ex; slopeEndY = ey
        line = slopeTop - 50f
        val trap = ArrayList<FlSeg>()
        for (side in 0..1) {
            fun m(x: Float) = if (side == 0) x else Fl.W - x
            add(m(LEFT), ARCH_Y, m(LEFT), slopeTop, 1.5f, Fl.WALL_E, FlSeg.WALL)
            // La pente est en trois morceaux alignés ; celui du milieu peut s'ouvrir.
            val k = (ey - slopeTop) / (ex - LEFT)
            val h0 = LEFT + HOLE_X0; val h1 = LEFT + HOLE_X1
            add(m(LEFT), slopeTop, m(h0), slopeTop + HOLE_X0 * k, SLOPE_R, .3f, FlSeg.SLOPE)
            add(m(h0), slopeTop + HOLE_X0 * k, m(h1), slopeTop + HOLE_X1 * k, SLOPE_R, .3f, FlSeg.SLOPE)
            trap.add(segs.last())
            add(m(h1), slopeTop + HOLE_X1 * k, m(ex), ey, SLOPE_R, .3f, FlSeg.SLOPE)
            add(m(ex), ey, m(ex), b + 24f, SLOPE_R, .3f, FlSeg.APRON)
            add(m(LEFT), slopeTop, m(LEFT), b + 24f, 1.5f, .3f, FlSeg.INNER)
        }
        holes = trap.toTypedArray()
    }

    private fun add(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, e: Float, kind: Int) {
        segs.add(FlSeg(x0, y0, x1, y1, r, e, if (kind == FlSeg.SLOPE) .3f else Fl.WALL_MU, kind))
    }

    companion object {
        const val LEFT = 6f
        const val CENTER = Fl.W / 2f
        const val PIVOT_DX = 76f
        const val ARCH_RY = 100f
        const val ARCH_Y = 110f
        const val SLOPE_R = 2f
        /** La trappe, en pixels depuis le mur. */
        const val HOLE_X0 = 30f
        const val HOLE_X1 = 60f

        /** Hauteur de la voûte à l'aplomb de [x]. */
        fun archY(x: Float): Float {
            val u = ((x - CENTER) / (CENTER - LEFT)).coerceIn(-1f, 1f)
            return ARCH_Y - ARCH_RY * sqrt(1f - u * u)
        }
    }
}
