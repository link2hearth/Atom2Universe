package com.Atom2Universe.app.games.flipper

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class FlSfx {
    FLIP, BUMP, SLING, WALL, TARGET, BANK, LANE, LANES, SPIN, HOLE, EJECT, LAUNCH, RAMP, DRAIN, SAVE,
    MISSION, DONE, LOCK, MULTI, JACKPOT, SUPER, EXTRA, BONUS, OVER, UI, BACK
}

enum class FlText {
    TITLE, PLAY, BEST, PAUSED, RESUME, QUIT, SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, MUSIC_CLASSIC, MUSIC_ORIGINAL, WAVE, AGAIN,
    // La page d'aide : une ligne par ennemi et par bonus.
    H_BIG, H_CARRIER, H_FREEZER, H_SHRINKER, H_WIDENER, H_DIGGER, H_HEALER, H_GUARD, H_BOSS,
    H_MULTI, H_FIRE, H_WALL, H_LANTERN, H_TOMB, H_PIPS, H_TIP,
    // Le nom de chaque monde, annoncé quand on y entre.
    W_CRYPT, W_FOREST, W_ABYSS, W_FORGE, W_COSMOS,
    // Les modes : la partie sans fin, et contre la montre dans un monde (son nom, sa durée) ; le temps qui reste, ce qu'il gagne ou perd.
    ENDLESS, TRIAL, CLOCK, DELTA, H_TRIAL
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
    const val COL_DX = 40f
    const val ROW_DY = 34f
    const val FOE_TOP = 80f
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
    /** Pour la face d'une stèle : son numéro dans [FlTable.tombs]. */
    var tag = -1

    companion object {
        const val WALL = 0
        /** Une pente qui ramène la bille sur un batteur. */
        const val SLOPE = 1
        /** Sous une pente : le bord de ce qui est plein. */
        const val APRON = 2
        /** Un mur caché dans le plein : il garde dans la salle une bille tombée par une trappe. */
        const val INNER = 3
        /** La face d'une stèle encastrée dans un mur. */
        const val TOMB = 4
    }
}

/**
 * Un bumper rond qui renvoie la bille (lanterne, champignon, bulle, cristal, planète selon le monde). Chaque coup
 * l'allume d'un cran ; au troisième, il foudroie l'ennemi le plus bas de la vague.
 */
class FlBumper(val x: Float, val y: Float, val r: Float) {
    /** Crans allumés, de 0 à [FlTable.CHARGE]. */
    var charge = 0
    /** Il vient d'être touché : il s'écrase et blanchit. */
    var hitT = 0f
    /** Un seul cran par coup, même si la bille le frôle plusieurs pas de suite. */
    var cool = 0f
    /** Il vient de tirer. */
    var fireT = 0f
}

/**
 * Une cible encastrée dans un mur (stèle, souche, coquille, lingot, balise selon le monde). Touchée, elle tombe ;
 * toutes tombées, une salve frappe le bas de la vague, puis elles se relèvent. Tombée ou debout, le mur derrière elle
 * reste le même : rien ne change pour la bille.
 */
class FlTomb(val side: Int, val x: Float, val y0: Float, val y1: Float) {
    var down = false
    /** Depuis quand elle est tombée, ou se relève (pour l'image). */
    var t = 0f
}

/** Une roue qui tourne sur elle-même (roue à aubes, engrenage) : elle entraîne la bille qui la touche. */
class FlSpinner(val x: Float, val y: Float, val r: Float, var omega: Float, val turns: Boolean) {
    var angle = 0f
    var hitT = 0f
    /** Pour une roue qui change de sens : le temps avant de repartir dans l'autre. */
    var flipT = FlTable.GEAR_FLIP
}

/**
 * Un volet qui pivote au mur (une feuille, un miroir) : un bras de [len] depuis ([px], [py]), couché à [rest] (radians,
 * sens des aiguilles d'une montre depuis la droite). Touché, il claque vers la bille et la renvoie, puis revient.
 */
class FlFacet(val px: Float, val py: Float, val len: Float, val rest: Float) {
    var phi = 0f
    var om = 0f
    var hitT = 0f
    val angle: Float get() = rest + phi
}

/** Un portail : la bille qui y entre ressort par son jumeau, vers le haut, sans rien perdre de sa vitesse. */
class FlPortal(val x: Float, val y: Float, val r: Float) {
    var twin = 0
    var cool = 0f
    var flashT = 0f
}

/**
 * La salle : une voûte, deux murs et deux pentes qui descendent jusqu'aux batteurs. Les côtés sont fermés : la bille
 * ne se perd qu'entre les deux batteurs. Chaque monde ([world], voir [CRYPT]…) a sa voûte et ses éléments :
 * - la Crypte : une ogive, trois lanternes ;
 * - le Sous-bois : une souche qui pend au milieu et fait deux poches, un champignon dans chacune, une feuille qui claque
 *   au bas de chaque mur ;
 * - les Abysses : une voûte en festons, une bulle dans deux des poches, une roue à aubes au milieu ;
 * - la Forge : des créneaux, un engrenage au milieu qui change de sens, deux cristaux au-dessus des pentes ;
 * - le Cosmos : un dôme à cinq facettes, une planète sous le sommet, deux miroirs qui pivotent en haut des murs, deux
 *   portails jumeaux au-dessus des pentes.
 * Partout, quatre cibles dans les murs. [elements] faux : une salle vide pour les mesures de mécanique (la voûte de
 * la Crypte, rien d'autre).
 */
class FlTable(val th: Int, elements: Boolean = true, val world: Int = CRYPT) {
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
    /** La voûte, moitié gauche : du haut du mur au milieu, en (x, y) à la suite. */
    val vault: FloatArray = vaultOf(if (elements) world else CRYPT)
    /** Le haut des murs, là où commence la voûte. */
    val wallTop = vault[1]
    /** Où naît la vague (dans une salle de la plus petite hauteur) : sous ce qui pend de la voûte. */
    val foeTop = if (elements) FOE_TOP[world] else Fl.FOE_TOP
    val bumpers: Array<FlBumper>
    val tombs: Array<FlTomb>
    val spinners: Array<FlSpinner>
    val facets: Array<FlFacet>
    val portals: Array<FlPortal>

    init {
        for (side in 0..1) {
            fun m(x: Float) = if (side == 0) x else Fl.W - x
            for (k in 0 until vault.size / 2 - 1) add(m(vault[k * 2]), vault[k * 2 + 1], m(vault[k * 2 + 2]), vault[k * 2 + 3], 1.5f, .45f, FlSeg.WALL)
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
            add(m(LEFT), wallTop, m(LEFT), slopeTop, 1.5f, Fl.WALL_E, FlSeg.WALL)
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

        if (elements) {
            val sideY = slopeTop - 82f
            fun pair(x: Float, y: Float, r: Float = BUMPER_R) = arrayOf(FlBumper(x, y, r), FlBumper(Fl.W - x, y, r))
            bumpers = when (world) {
                // Une lanterne sous la pointe, une au-dessus de chaque pente, assez loin du mur pour que la bille passe.
                CRYPT -> arrayOf(FlBumper(CENTER, APEX_Y + 32f, BUMPER_R), *pair(SIDE_X, sideY))
                FOREST -> pair(93f, 42f)
                ABYSS -> pair(93f, 50f)
                FORGE -> pair(SIDE_X, sideY)
                else -> arrayOf(FlBumper(CENTER, 42f, 13f))
            }
            spinners = when (world) {
                ABYSS -> arrayOf(FlSpinner(CENTER, 58f, 14f, 2.2f, false))
                FORGE -> arrayOf(FlSpinner(CENTER, 72f, 14f, 4f, true))
                else -> emptyArray()
            }
            facets = when (world) {
                // Les feuilles au bas des murs, les miroirs en haut : couchés vers le milieu, la pointe en bas.
                FOREST -> arrayOf(FlFacet(LEFT + 2f, slopeTop - 112f, 34f, .45f), FlFacet(Fl.W - LEFT - 2f, slopeTop - 112f, 34f, PI.toFloat() - .45f))
                COSMOS -> arrayOf(FlFacet(LEFT + 2f, wallTop + 36f, 30f, .5f), FlFacet(Fl.W - LEFT - 2f, wallTop + 36f, 30f, PI.toFloat() - .5f))
                else -> emptyArray()
            }
            portals = if (world == COSMOS) arrayOf(FlPortal(SIDE_X, sideY, 10f).also { it.twin = 1 }, FlPortal(Fl.W - SIDE_X, sideY, 10f).also { it.twin = 0 })
                else emptyArray()
            // Deux cibles dans chaque mur. Chacune est un coin : un toit en pente raide (la bille n'y reste jamais),
            // une face droite (la cible), un dessous qui remonte vers le mur.
            val list = ArrayList<FlTomb>()
            for (side in 0..1) for (k in 0..1) {
                fun m(x: Float) = if (side == 0) x else Fl.W - x
                val y0 = slopeTop - 240f + k * 72f; val y1 = y0 + TOMB_H
                val fx = LEFT + TOMB_D
                add(m(LEFT), y0 - 12f, m(fx), y0, 1.5f, Fl.WALL_E, FlSeg.WALL)
                add(m(fx), y0, m(fx), y1, 2f, Fl.WALL_E, FlSeg.TOMB)
                segs.last().tag = list.size
                add(m(fx), y1, m(LEFT), y1 + 12f, 1.5f, Fl.WALL_E, FlSeg.WALL)
                list.add(FlTomb(side, m(fx), y0, y1))
            }
            tombs = list.toTypedArray()
        } else { bumpers = emptyArray(); tombs = emptyArray(); spinners = emptyArray(); facets = emptyArray(); portals = emptyArray() }
    }

    private fun add(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, e: Float, kind: Int) {
        segs.add(FlSeg(x0, y0, x1, y1, r, e, if (kind == FlSeg.SLOPE) .3f else Fl.WALL_MU, kind))
    }

    companion object {
        const val LEFT = 6f
        const val CENTER = Fl.W / 2f
        const val PIVOT_DX = 76f
        /** La Crypte : le haut des murs, l'arc serré au-dessus de chaque mur, la pointe de l'ogive. */
        const val ARCH_Y = 120f
        const val CORNER_R = 56f
        const val APEX_Y = 6f
        const val SLOPE_R = 2f
        /** La trappe, en pixels depuis le mur. */
        const val HOLE_X0 = 30f
        const val HOLE_X1 = 60f
        /** Les bumpers : leur rayon, leur place près des murs, les crans avant de tirer. */
        const val BUMPER_R = 10f
        const val SIDE_X = 36f
        const val CHARGE = 3
        /** Les cibles des murs : de combien elles en sortent, leur hauteur. */
        const val TOMB_D = 9f
        const val TOMB_H = 22f
        /** L'engrenage de la Forge change de sens toutes les tant de secondes. */
        const val GEAR_FLIP = 5f

        // Les mondes, dans l'ordre où on les traverse (cinq vagues chacun, la dernière avec son boss).
        const val CRYPT = 0
        const val FOREST = 1
        const val ABYSS = 2
        const val FORGE = 3
        const val COSMOS = 4
        const val WORLDS = 5

        private val FOE_TOP = floatArrayOf(Fl.FOE_TOP, 86f, 98f, 104f, 84f)

        /** La moitié gauche de la voûte du monde [world], du haut du mur jusqu'au milieu. */
        fun vaultOf(world: Int): FloatArray {
            val pts = ArrayList<Float>()
            fun p(x: Float, y: Float) { pts.add(x); pts.add(y) }
            val span = CENTER - LEFT
            val half = PI.toFloat() / 2f
            when (world) {
                FOREST -> {
                    // Une poche de chaque côté, puis la souche qui pend au milieu, au bout arrondi.
                    val n = 28
                    for (i in 0..n) {
                        val u = i / n.toFloat()
                        val y = if (u <= .5f) 14f + 106f * (1f - sin(half * u / .5f))
                        else { val q = sin(half * (u - .5f) / .5f); 14f + 48f * q * q }
                        p(LEFT + span * u, y)
                    }
                }
                ABYSS -> {
                    // Un dôme bordé de festons : trois poches par moitié, une pointe entre deux.
                    val n = 48
                    for (i in 0..n) {
                        val u = i / n.toFloat()
                        val dome = 120f - 106f * sin(half * u).pow(.35f)
                        p(LEFT + span * u, dome + 16f * (1f - abs(sin(3f * PI.toFloat() * u))))
                    }
                }
                FORGE -> {
                    // Un quart d'ellipse au-dessus du mur, puis des créneaux aux flancs biseautés.
                    for (i in 0..8) { val a = PI.toFloat() * (1f + .5f * i / 8f); p(44f + 38f * cos(a), 120f + 86f * sin(a)) }
                    var x = 44f
                    while (x < CENTER - 1f) {
                        p(x + 12f, 34f); p(x + 16f, 48f); p(x + 30f, 48f); p(x + 34f, 34f)
                        x += 34f
                    }
                }
                COSMOS -> { p(LEFT, 120f); p(34f, 52f); p(110f, 12f); p(CENTER, 12f) }
                else -> {
                    // L'ogive : un arc serré au-dessus de chaque mur, puis un pan droit jusqu'à la pointe.
                    val cx = LEFT + CORNER_R; val cy = ARCH_Y
                    val vx = CENTER - cx; val vy = APEX_Y - cy
                    val tang = atan2(vy, vx) - acos(CORNER_R / sqrt(vx * vx + vy * vy)) + 2f * PI.toFloat()
                    val n = 10
                    for (i in 0..n) { val a = PI.toFloat() + (tang - PI.toFloat()) * i / n; p(cx + CORNER_R * cos(a), cy + CORNER_R * sin(a)) }
                    p(CENTER, APEX_Y)
                }
            }
            return pts.toFloatArray()
        }
    }
}
