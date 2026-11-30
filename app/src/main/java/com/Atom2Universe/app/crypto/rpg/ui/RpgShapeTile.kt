package com.Atom2Universe.app.crypto.rpg.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxVfx

/**
 * L'aperçu en direct d'une forme d'effet du toucher ([RpgTapShapes]) dans l'onglet des options : un petit écran en
 * pixels où des touchers imaginaires frappent une cible en série (la forme grossit coup après coup, une forme qui dure
 * reste et gonfle), puis une pause, et ça recommence. Dans la couleur [ramp]. Rien ne bouge tant que la tuile n'est
 * pas à l'écran (une vue cachée n'est pas redessinée).
 */
@SuppressLint("ViewConstructor")
internal class RpgShapeTile(context: Context, private val kind: Int, var ramp: IntArray, private val back: Int,
                            private val owned: Long = 0L) : View(context) {
    /** La forme jouée : [kind], ou pour « au hasard » ([RpgTapShapes.RANDOM]) une forme trouvée retirée à chaque série. */
    private var shape = if (kind == RpgTapShapes.RANDOM) RpgTapShapes.roll(owned, -1) else kind
    private val screen = PxScreen(W, H)
    private val vfx = PxVfx(10)
    private val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val src = Rect(0, 0, W, H)
    private val dst = Rect()
    private var clock = 0f
    private var last = 0L
    private var combo = 0
    private var lasting = -1
    /** Vrai quand l'image montre l'écran vide de la pause (rien à redessiner tant qu'aucun effet ne repart). */
    private var idle = false
    /** Chaque tuile part à son heure : elles ne frappent pas toutes en même temps. */
    private val phase = ((kind + 1) * 0.37f) % CYCLE
    /** Le sol : le fond, un peu éclairci. */
    private val ground = androidx.core.graphics.ColorUtils.blendARGB(back, -0x1, .18f)

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = getDefaultSize(suggestedMinimumWidth, widthSpec)
        setMeasuredDimension(w, w * H / W)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        last = 0L
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        // 60 images par seconde suffisent à un aperçu (la tablette en affiche 120) : entre deux, la même image.
        if (last == 0L || now - last >= FRAME_NS) {
            val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f)
            last = now
            step(dt)
            // Pendant la pause, une fois les effets éteints, l'image ne change plus : inutile de la refaire.
            if (vfx.busy || !idle) {
                idle = !vfx.busy
                screen.clear(back)
                // Le sol, pour les formes qui s'y posent (tourbillon, poison, ronds dans l'eau, météore).
                screen.rect(0, FEET + 1, W, 1, ground)
                vfx.draw(screen)
                bitmap.setPixels(screen.buf, 0, W, 0, 0, W, H)
            }
        }
        dst.set(0, 0, width, height)
        canvas.drawBitmap(bitmap, src, dst, paint)
        postInvalidateOnAnimation()
    }

    /** Le temps passe : un toucher imaginaire à chaque [GAP] pendant la série, puis la pause. */
    private fun step(dt: Float) {
        val before = (clock + phase) % CYCLE
        clock += dt
        val now = (clock + phase) % CYCLE
        vfx.update(dt)
        val wrapped = now < before
        if (wrapped) {
            combo = 0
            if (kind == RpgTapShapes.RANDOM) { if (lasting >= 0) { vfx.stop(lasting); lasting = -1 }; shape = RpgTapShapes.roll(owned, shape) }
        }
        val tapsBefore = if (wrapped) -1 else tapsAt(before)
        val tapsNow = tapsAt(now)
        if (tapsNow > tapsBefore) tap()
        // La série est finie : la forme qui dure s'éteint.
        if (now > TAPS * GAP && lasting >= 0) { vfx.stop(lasting); lasting = -1 }
    }

    /** Combien de touchers sont déjà tombés à l'instant [t] du cycle (-1 avant le premier). */
    private fun tapsAt(t: Float): Int = if (t >= TAPS * GAP) TAPS - 1 else (t / GAP).toInt()

    private fun tap() {
        combo++
        val x = MID + (combo % 3 - 1) * 4f
        val y = HIT - (combo % 2) * 4f
        if (!RpgTapShapes.lasting(shape)) { RpgTapShapes.burst(vfx, shape, x, y, MID, FEET.toFloat(), 4f, ramp, combo); return }
        val grow = RpgTapShapes.grow(combo)
        if (lasting >= 0 && vfx.alive(lasting)) vfx.resize(lasting, RpgTapShapes.base(shape) * grow)
        else lasting = RpgTapShapes.start(vfx, shape, MID, FEET.toFloat(), ramp, grow)
    }

    private companion object {
        /** L'écran de l'aperçu, en pixels du jeu : la cible au milieu, ses pieds sur la ligne du sol. */
        const val W = 64
        const val H = 48
        const val MID = 34f
        const val HIT = 26f
        const val FEET = 40
        /** Une série de [TAPS] touchers, un tous les [GAP] secondes, puis la pause jusqu'au bout du [CYCLE]. */
        const val TAPS = 10
        const val GAP = .3f
        const val CYCLE = 4.5f
        const val FRAME_NS = 15_000_000L
    }
}
