package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Le kit des créatures de Survivor.
 *
 * Une créature est faite de MORCEAUX (des sprites de la planche, au format de PxSheet) posés
 * autour de son centre, et d'une ANIMATION écrite en code : à chaque image, le jeu remet les
 * morceaux à leur place de repos, appelle l'animation, qui les décale, les cache ou les retourne,
 * puis dessine le tout. Aucune image d'animation n'est dessinée à la main, sauf les variantes
 * qu'on échange (bouche ouverte / fermée, aile haute / basse) en cachant l'une des deux.
 *
 * Toute créature est dessinée REGARDANT À DROITE (ou de face). Le jeu la retourne quand elle va
 * vers la gauche : l'animation n'a jamais à s'en soucier.
 *
 * Exemple complet (planche + code) :
 *
 *     @meadow_jelly_body mirror hull=green accent=lime glass=white
 *     ....HHH
 *     ..HHHHH
 *     .HHHHHH
 *     HHHHHHH
 *     HHHHHHH
 *     HHDDDDD
 *
 *     @meadow_jelly_flat mirror hull=green accent=lime glass=white
 *     ...HHHHH
 *     .HHHHHHH
 *     HHHHHHHH
 *     HHDDDDDD
 *
 *     @meadow_jelly_eyes mirror2 flat
 *     60.
 *     60.
 *
 *     look("jelly", 6f, "meadow_jelly_body@0,0", "meadow_jelly_flat@0,1", "meadow_jelly_eyes@0,0") { p, a ->
 *         val hop = abs(sin(a.stride * .22f))         // un bond tous les 14 pixels parcourus
 *         if (hop < .25f) p.hide(0) else p.hide(1)    // écrasée au sol, ronde en l'air
 *         p.lift(hop * 4f)
 *         p.move(2, a.aimX, if (hop < .25f) 1f else -1f + a.aimY)   // les yeux suivent le joueur
 *         if (a.blink()) p.hide(2)
 *     }
 */

/** Ce qu'une créature sait d'elle-même au moment d'être dessinée. Tout est en lecture seule pour l'animation. */
class SvPose {
    /** Secondes écoulées depuis sa naissance. */
    var t = 0f
    /** Pixels parcourus depuis sa naissance : cadence les pattes, les bonds, les ondulations. */
    var stride = 0f
    /** Direction du joueur, unitaire, dans le repère de la créature : [aimX] positif = devant elle, [aimY] positif = vers le bas. */
    var aimX = 1f
    var aimY = 0f
    /** Monte de 0 à 1 pendant qu'une attaque se prépare (charge, tir, explosion) ; 0 le reste du temps. */
    var windup = 0f
    /** Retombe de 1 à 0 juste après l'attaque. */
    var strike = 0f
    /** Retombe de 1 à 0 après un coup reçu. */
    var hurt = 0f
    /** Vie restante, de 1 à 0. */
    var hp = 1f
    /** Boss seulement : l'attaque en cours (0 aucune, 1 ruée ou saut, 2 salve de projectiles, 3 invocation). */
    var mode = 0
    /** Un entier propre à l'individu, pour décaler ses cycles et varier ses détails. */
    var seed = 0

    /** Oscillation de -[amp] à +[amp], [hz] fois par seconde, décalée d'un individu à l'autre. */
    fun bob(hz: Float, amp: Float = 1f): Float = sin((t * hz + (seed and 15) / 16f) * TAU) * amp

    /** Oscillation de -1 à +1 qui avance avec la marche : un cycle tous les [period] pixels parcourus. */
    fun walk(period: Float): Float = sin(stride / period * TAU)

    /** Vrai pendant un bref instant toutes les trois secondes environ : un clignement d'yeux. */
    fun blink(): Boolean = ((t + (seed and 31) * .37f) % 3.1f) < .12f

    companion object { const val TAU = 6.2831855f }
}

/**
 * Le pinceau : ce que l'animation d'une créature a le droit de faire à ses morceaux.
 * Les morceaux se désignent par leur rang dans la liste donnée à [look] (0 = le premier, dessiné dessous).
 * Les distances sont en pixels du jeu, x vers l'avant de la créature, y vers le bas.
 */
class SvPen {
    private val dx = FloatArray(MAX); private val dy = FloatArray(MAX)
    private val hidden = BooleanArray(MAX); private val flipped = BooleanArray(MAX)
    private var allX = 0f; private var allY = 0f
    private var lifted = 0f
    private val dots = FloatArray(MAX_DOTS * 2); private val dotColor = IntArray(MAX_DOTS); private var dotCount = 0

    /** Décale le morceau [i] par rapport à sa place de repos. */
    fun move(i: Int, x: Float, y: Float) { dx[i] += x; dy[i] += y }

    /** Ne dessine pas le morceau [i] cette image (pour échanger deux variantes, ou cligner). */
    fun hide(i: Int) { hidden[i] = true }

    /** Retourne le morceau [i] de gauche à droite. */
    fun flip(i: Int) { flipped[i] = !flipped[i] }

    /** Décale la créature entière (tremblement, recul) ; son ombre suit. */
    fun shift(x: Float, y: Float) { allX += x; allY += y }

    /** Soulève la créature entière de [h] pixels au-dessus de son ombre (bond, vol qui ondule). */
    fun lift(h: Float) { lifted += h }

    /** Pose un pixel d'une couleur de la palette par-dessus la créature (étincelle, larme, reflet), par rapport à son centre. */
    fun dot(x: Float, y: Float, color: Char) {
        if (dotCount >= MAX_DOTS) return
        dots[dotCount * 2] = x; dots[dotCount * 2 + 1] = y; dotColor[dotCount++] = PxPal.of(color)
    }

    // ── Réservé au jeu ───────────────────────────────────────────────────────────────────────

    internal val lift: Float get() = lifted
    internal val shiftX: Float get() = allX
    internal val shiftY: Float get() = allY

    internal fun reset() {
        dx.fill(0f); dy.fill(0f); hidden.fill(false); flipped.fill(false)
        allX = 0f; allY = 0f; lifted = 0f; dotCount = 0
    }

    /** Dessine le corps centré en ([cx], [cy]) ; [mirror] quand la créature regarde à gauche, [flash] pour la peindre d'une seule couleur. */
    internal fun paint(s: PxScreen, body: SvBody, cx: Float, cy: Float, mirror: Boolean, flash: Int) {
        val k = body.scale; val sign = if (mirror) -1f else 1f
        val ox = cx + allX * sign * k; val oy = cy + (allY - lifted) * k
        for (i in body.sprites.indices) {
            if (hidden[i]) continue
            val part = body.look.parts[i]
            s.blitC(body.sprites[i], ox + (part.x + dx[i]) * sign * k, oy + (part.y + dy[i]) * k, flash, mirror != flipped[i])
        }
        if (flash == 0) for (i in 0 until dotCount) {
            val x = (ox + dots[i * 2] * sign * k).roundToInt(); val y = (oy + dots[i * 2 + 1] * k).roundToInt()
            if (k == 1) s.px(x, y, dotColor[i]) else s.rect(x, y, k, k, dotColor[i])
        }
    }

    companion object { const val MAX = 16; const val MAX_DOTS = 12 }
}

/** L'apparence d'une espèce : ses morceaux à leur place de repos, son rayon de collision, son animation. */
class SvLook(val id: String, val radius: Float, val parts: List<Part>, val anim: (SvPen, SvPose) -> Unit) {
    /** Un morceau : le nom du sprite dans la planche, et où poser son centre par rapport au centre de la créature. */
    class Part(val sprite: String, val x: Float, val y: Float)
}

/**
 * Déclare une espèce. [parts] : un texte par morceau, `"nom_du_sprite@x,y"`, du dessous vers le dessus ;
 * x et y placent le centre du sprite par rapport au centre de la créature (entiers, y vers le bas).
 * [radius] : rayon de collision en pixels (à peu près la demi-largeur du corps).
 */
fun look(id: String, radius: Float, vararg parts: String, anim: (p: SvPen, a: SvPose) -> Unit): SvLook {
    require(parts.size <= SvPen.MAX) { "$id : trop de morceaux" }
    return SvLook(id, radius, parts.map { text ->
        val name = text.substringBefore('@'); val at = text.substringAfter('@', "0,0").split(',')
        SvLook.Part(name, at[0].trim().toFloat(), at[1].trim().toFloat())
    }, anim)
}

/** Une espèce prête à dessiner : son apparence et ses sprites, à l'échelle 1 ou 2 (les élites sont doublées). */
class SvBody(val look: SvLook, val sprites: Array<PxSprite>, val scale: Int = 1) {
    val radius = look.radius * scale
    /** Distance du centre au bas de la créature au repos : là où se pose son ombre. */
    val foot: Float = look.parts.indices.maxOf { look.parts[it].y * scale + sprites[it].h / 2f }
    val top: Float = look.parts.indices.minOf { look.parts[it].y * scale - sprites[it].h / 2f }
    val halfWidth: Float = max(radius, look.parts.indices.maxOf { sprites[it].w / 2f } * .7f)
}
