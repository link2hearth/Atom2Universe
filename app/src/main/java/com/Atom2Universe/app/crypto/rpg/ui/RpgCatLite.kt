package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Les chats qui n'ont que deux dessins (assis et marche : `nw_petcat…`, `nw_cat…`), 28/11/2026 : comme le chat d'origine
 * ([RpgCat]), ils vivent leur vie dans leur coin de la bande, sans suivre la marche de l'équipe. Avec ce qu'ils ont :
 * ils flânent d'un bout à l'autre et en profondeur, s'arrêtent, s'assoient longtemps, se retournent. Un toucher fait
 * monter un petit cœur. Même coin et mêmes pieds que [RpgCat] : la bande les place de la même façon. Rien d'Android ici.
 */
internal class RpgCatLite {
    /** Les dessins du chat porté (à tenir à jour par la bande). */
    var look: RpgArt.PalLook? = null

    private var x = 0f
    private var z = RpgCat.DEPTH / 2f
    private var left = false
    private var walking = false
    private var t = 0f
    private var span = 1f
    private var x0 = 0f; private var z0 = 0f; private var x1 = 0f; private var z1 = 0f
    private var heart = 0f
    private val rnd = Random(Random.nextInt())

    /** Il ne suit pas l'équipe : il continue ce qu'il fait, et glisse avec le chemin. */
    fun step(dt: Float) {
        t += dt
        if (heart > 0f) heart -= dt
        if (walking) {
            val k = (t / span).coerceAtMost(1f)
            x = x0 + (x1 - x0) * k; z = z0 + (z1 - z0) * k
            if (k >= 1f) { walking = false; rest(.8f, 2.5f) }
        } else if (t >= span) choose()
    }

    /** On l'a touché : il s'arrête, et un petit cœur monte. */
    fun poke() {
        heart = HEART_TIME
        if (walking) { walking = false; rest(1.5f, 3f) }
    }

    private fun choose() {
        val r = rnd.nextInt(100)
        when {
            r < 42 -> walk()
            r < 58 -> { left = !left; rest(1f, 3f) }
            else -> rest(2.5f, 7f)
        }
    }

    private fun rest(min: Float, max: Float) { t = 0f; span = min + rnd.nextFloat() * (max - min) }

    private fun walk() {
        x0 = x; z0 = z
        var to = -XMAX + rnd.nextFloat() * 2f * XMAX
        if (abs(to - x) < 8f) to = if (x > 0f) x - 8f - rnd.nextFloat() * 12f else x + 8f + rnd.nextFloat() * 12f
        x1 = to.coerceIn(-XMAX, XMAX)
        z1 = if (rnd.nextBoolean()) z else rnd.nextFloat() * RpgCat.DEPTH
        left = x1 < x0
        walking = true; t = 0f
        span = max(abs(x1 - x0) / WALK_SPEED, abs(z1 - z0) / DEPTH_SPEED).coerceAtLeast(.3f)
    }

    /** Le chat dans son coin, dont le milieu est en [cx] et le bord de devant en [bottom] ; [shadow] : il a une ombre. */
    fun draw(s: PxScreen, cx: Int, bottom: Int, shadow: Boolean) {
        val l = look ?: return
        val fx = cx + x.roundToInt(); val fy = bottom - z.roundToInt()
        if (shadow) s.shade(fx - 6, fy, 12, 2, PxPal.MAROON, 2)
        val a = if (walking) l.run else l.idle
        val sp = a.at(t, if (walking) 10f else if (a.frames.size <= 2) 3f else 6f)
        if (left) s.blit(sp, fx - (sp.w - 1 - a.ax), fy - a.ay, flipX = true) else a.put(s, sp, fx, fy)
        if (heart > 0f) {
            val k = 1f - heart / HEART_TIME
            if (heart > .25f || (heart * 20).toInt() and 1 == 0) s.blit(RpgCat.HEART, fx - 2, fy - 22 - (k * 8f).roundToInt())
        }
    }

    private companion object {
        const val XMAX = RpgCat.ZONE_W / 2f - 11f
        const val WALK_SPEED = 12f
        const val DEPTH_SPEED = 5f
        const val HEART_TIME = 1.2f
    }
}
