package com.Atom2Universe.app.games.cosmorun

import kotlin.math.abs

/**
 * Transforme un doigt qui glisse en gestes. Fonction pure de (x, y) : testable sans appareil.
 *
 * Règle des runners : **un geste par contact**. Le premier déplacement franc décide, puis plus rien ne part
 * tant que le doigt n'est pas levé, quelle que soit la suite du trajet : une courbe, une dérive, une
 * hésitation ou un relâchement lent ne peuvent jamais fabriquer un geste de plus.
 * Seule exception : un demi-tour franc (sens opposé, deux fois le seuil, mesuré depuis le point le plus
 * lointain atteint) relance un geste, pour passer vite de gauche à droite sans lever le doigt.
 */
class CosmoRunGesture(private val threshold: Float) {
    enum class Swipe { LEFT, RIGHT, UP, DOWN }

    private var anchorX = 0f
    private var anchorY = 0f
    private var last: Swipe? = null

    /** Vrai dès qu'un geste est parti depuis le dernier [down]. */
    var fired = false
        private set

    private var startX = 0f
    private var startY = 0f
    private var reach = 0f

    // Le pouce roule en se posant : ses premiers millimètres partent souvent de travers. La direction se
    // mesure donc depuis le point où le doigt a vraiment commencé à glisser, pas depuis le contact.
    private var settled = false
    private var fromX = 0f
    private var fromY = 0f

    private var startTime = 0L
    private var downX = 0f
    private var downY = 0f

    fun down(x: Float, y: Float, timeMs: Long = 0L) {
        anchorX = x; anchorY = y; startX = x; startY = y; reach = 0f; last = null; fired = false
        settled = false; fromX = x; fromY = y; startTime = timeMs; downX = x; downY = y
    }

    /** Direction du glissement : depuis la sortie de la zone de pose si le doigt s'en est assez éloigné. */
    private fun heading(x: Float, y: Float, out: FloatArray) {
        val dx = x - fromX; val dy = y - fromY
        if (settled && maxOf(abs(dx), abs(dy)) >= threshold * SETTLE) { out[0] = dx; out[1] = dy }
        else { out[0] = x - startX; out[1] = y - startY }
    }
    private val vector = FloatArray(2)

    /**
     * Le doigt se lève. Un geste court mais net (au moins [SHORT] du seuil) part quand même : un coup de pouce
     * rapide ne doit pas être pris pour un tap. Rend le geste, ou null.
     */
    fun up(x: Float, y: Float): Swipe? {
        if (fired) return null
        if (maxOf(abs(x - startX), abs(y - startY)) < threshold * SHORT) return null
        heading(x, y, vector)
        val dx = vector[0]; val dy = vector[1]
        val major = maxOf(abs(dx), abs(dy)); val minor = minOf(abs(dx), abs(dy))
        if (major < minor * AXIS_RATIO) return null
        return fire(if (abs(dx) >= abs(dy)) (if (dx > 0) Swipe.RIGHT else Swipe.LEFT) else (if (dy > 0) Swipe.DOWN else Swipe.UP), x, y)
    }

    /** Vrai si le doigt est resté quasi immobile depuis [down] : un vrai tap (saut). */
    val isTap get() = !fired && reach < threshold * SHORT

    fun move(x: Float, y: Float, timeMs: Long = 0L): Swipe? {
        reach = maxOf(reach, abs(x - downX), abs(y - downY))
        val previous = last
        if (previous == null) {
            // Un doigt posé qui dérive lentement (un pouce qui tient la tablette) n'est pas un geste :
            // tant qu'il n'a pas franchi le seuil en un quart de seconde, le départ le suit.
            if (timeMs - startTime > SLOW_MS && maxOf(abs(x - startX), abs(y - startY)) < threshold) {
                startX = x; startY = y; startTime = timeMs; settled = false; fromX = x; fromY = y
            }
            val travel = maxOf(abs(x - startX), abs(y - startY))
            if (!settled && travel >= threshold * SETTLE) { settled = true; fromX = x; fromY = y }
            if (travel < threshold) return null
            heading(x, y, vector)
            val dx = vector[0]; val dy = vector[1]
            val major = maxOf(abs(dx), abs(dy)); val minor = minOf(abs(dx), abs(dy))
            // De travers : on attend que l'un des axes l'emporte nettement, sans attendre indéfiniment.
            if (major < minor * CLEAR_RATIO && travel < threshold * PATIENCE) return null
            return fire(if (abs(dx) >= abs(dy)) (if (dx > 0) Swipe.RIGHT else Swipe.LEFT) else (if (dy > 0) Swipe.DOWN else Swipe.UP), x, y)
        }
        // Après un geste : l'ancre suit le doigt dans le sens du geste, pour mesurer un demi-tour depuis l'extrême.
        when (previous) {
            Swipe.RIGHT -> if (x > anchorX) anchorX = x
            Swipe.LEFT -> if (x < anchorX) anchorX = x
            Swipe.DOWN -> if (y > anchorY) anchorY = y
            Swipe.UP -> if (y < anchorY) anchorY = y
        }
        val back = when (previous) {
            Swipe.RIGHT -> anchorX - x
            Swipe.LEFT -> x - anchorX
            Swipe.DOWN -> anchorY - y
            Swipe.UP -> y - anchorY
        }
        val drift = when (previous) {
            Swipe.RIGHT, Swipe.LEFT -> abs(y - anchorY)
            else -> abs(x - anchorX)
        }
        // Le retour doit être net et surtout franc dans son axe : une dérive de côté n'en est pas un.
        if (back < threshold * REVERSAL || back < drift * AXIS_RATIO) return null
        return fire(opposite(previous), x, y)
    }

    private fun opposite(s: Swipe) = when (s) {
        Swipe.LEFT -> Swipe.RIGHT; Swipe.RIGHT -> Swipe.LEFT; Swipe.UP -> Swipe.DOWN; Swipe.DOWN -> Swipe.UP
    }

    private fun fire(swipe: Swipe, x: Float, y: Float): Swipe {
        anchorX = x; anchorY = y; last = swipe; fired = true
        return swipe
    }

    private companion object {
        /** Un axe doit dépasser l'autre de 40 % pour décider. */
        const val AXIS_RATIO = 1.4f
        /** Pour partir dès le seuil, un axe doit valoir le double de l'autre (moins de 27° d'écart). */
        const val CLEAR_RATIO = 2f
        /** Jusqu'à 2,5 fois le seuil, on attend un axe dominant ; au-delà, le plus grand gagne. */
        const val PATIENCE = 2.5f
        /** Part du seuil que le doigt parcourt en se posant, et qu'on ne lit pas. */
        const val SETTLE = .3f
        const val SLOW_MS = 250L
        const val REVERSAL = 2f
        /** Part du seuil au-delà de laquelle un mouvement n'est plus un tap. */
        const val SHORT = .45f
    }
}
