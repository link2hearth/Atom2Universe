package com.Atom2Universe.app.games.roguelike

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import com.Atom2Universe.app.games.pixel.PxFit
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxPresenter
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxViewport
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * La base des deux écrans du Donjon (carte et combat) : le jeu se dessine dans une petite image
 * dont le petit côté fait [SHORT_SIDE] pixels, agrandie sans lissage. Les doigts sont traduits
 * dans ce repère. Tout tourne sur le fil de l'interface : le Donjon se joue au tour par tour.
 */
internal abstract class DgView(ctx: Context, attrs: AttributeSet?) : View(ctx, attrs) {
    protected val art: DgArt = DgArt.get(ctx)
    protected var screen = PxScreen(SHORT_SIDE, SHORT_SIDE)
    private val view = PxViewport()
    private val presenter = PxPresenter()
    protected val scale get() = view.scale
    /** Secousse de l'image, en pixels du jeu ; elle retombe toute seule. */
    protected var shake = 0f
    private var shakeAt = 0L

    protected val vw get() = screen.w
    protected val vh get() = screen.h
    /** Pixels du jeu par dp : un seuil de geste se pense en dp, quelle que soit la taille de l'écran. */
    protected val dp get() = resources.displayMetrics.density / scale

    /** Un bouton de l'image en cours : reconstruits à chaque dessin, lus au toucher. */
    protected class Btn(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit) {
        fun has(px: Float, py: Float) = px >= x && px < x + w && py >= y && py < y + h
    }
    protected val buttons = ArrayList<Btn>()
    protected fun buttonAt(x: Float, y: Float): Btn? = buttons.lastOrNull { it.has(x, y) }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        FIT.place(w, h, view)
        if (view.w != screen.w) screen = PxScreen(view.w, view.h) else screen.resize(view.h)
        resized()
    }

    /** L'écran virtuel a changé de taille. */
    protected open fun resized() {}

    protected fun vx(px: Float) = (px - view.offX) / scale
    protected fun vy(py: Float) = (py - view.offY) / scale

    protected fun shake(amount: Float) { if (amount > shake) shake = amount; shakeAt = SystemClock.uptimeMillis() }

    /** Pousse l'image du jeu à l'écran. */
    protected fun present(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        var sx = 0; var sy = 0
        if (shake > 0f) {
            val now = SystemClock.uptimeMillis()
            val k = shake * (1f - (now - shakeAt) / 260f)
            if (k <= 0f) shake = 0f else {
                // La secousse saute d'un pixel du jeu entier, jamais d'un demi.
                sx = ((sin(now / 11.0) * k).roundToInt() * scale).toInt()
                sy = ((cos(now / 9.0) * k).roundToInt() * scale).toInt()
            }
        }
        presenter.draw(canvas, screen, view.offX + sx, view.offY + sy, scale)
    }

    // ── Petits outils d'interface communs ────────────────────────────────────────────────────

    /** Un bouton texte de largeur naturelle ; rend sa largeur. [align] : 0 gauche, 1 centré, 2 droite. */
    protected fun textButton(label: String, x: Int, y: Int, face: Int, align: Int = 0, enabled: Boolean = true,
        minWidth: Int = 0, height: Int = 22, action: () -> Unit): Int {
        val s = screen
        val w = maxOf(minWidth, art.width(label) + 16)
        val x0 = when (align) { 1 -> x - w / 2; 2 -> x - w; else -> x }
        art.button(s, x0, y, w, height, face, enabled)
        art.text(s, label, x0 + w / 2, y + (height - 9) / 2, if (enabled) PxPal.WHITE else PxPal.GREY, 1)
        if (enabled) buttons.add(Btn(x0, y, w, height, action))
        return w
    }

    /** Un bouton carré portant une icône de la planche. */
    protected fun iconButton(icon: String, x: Int, y: Int, size: Int = 22, face: Int = PxPal.SLATE, action: () -> Unit) {
        val s = screen
        art.button(s, x, y, size, size, face)
        s.blitC(art.sprite(icon), x + size / 2f, y + size / 2f - 1f)
        buttons.add(Btn(x, y, size, size, action))
    }

    companion object {
        const val SHORT_SIDE = 360
        private val FIT = PxFit.shortSide(SHORT_SIDE)
        val GO = PxPal.of('e')
        val CALM = PxPal.of('3')
        val DANGER = PxPal.of('8')
        val ACTION = PxPal.of('i')
    }
}
