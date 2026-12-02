package com.Atom2Universe.app.games.kit

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.util.ImmersiveSpinner

/**
 * Un réglage à plusieurs valeurs (taille, difficulté, niveau) : un seul bouton qui montre le choix
 * et déroule les autres sous le doigt, aux couleurs du thème. Jamais une rangée de pastilles.
 */
object KitDropdown {

    /**
     * [selected] dit le choix en cours (pour le mettre en valeur dans la liste) ; [onPick] reçoit
     * un autre choix. Pour remettre le bouton sur le choix en cours : `setSelection(i, false)`.
     * [icon] : une petite image devant chaque choix (la robe d'un chat), ou rien.
     * [size] : la taille du texte du bouton (en sp ; la liste déroulée prend un point de plus).
     * [arrow] : le bouton porte une flèche vers le bas au bout de son texte, et son texte passe en gras.
     * [restyle] : retouche chaque choix après sa mise en forme (sa police, sa couleur), dans la liste déroulée
     * (dernier argument vrai) comme sur le bouton.
     */
    fun create(activity: Activity, palette: KitPalette, labels: List<String>, selected: () -> Int,
               icon: ((Int) -> android.graphics.drawable.Drawable?)? = null, size: Float = 14f, arrow: Boolean = false,
               restyle: ((Int, TextView, Boolean) -> Unit)? = null,
               onPick: (Int) -> Unit): Spinner {
        val dp = activity.resources.displayMetrics.density
        val spinner = ImmersiveSpinner(activity)
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = AppearanceStyle.corner(activity, 16f)
            setColor(color)
            setStroke(dp.toInt().coerceAtLeast(1), palette.outline)
        }
        spinner.background = shape(palette.raised)
        spinner.setPopupBackgroundDrawable(shape(palette.surface))
        spinner.setPadding(0, 0, 0, 0)
        val pointer = if (!arrow) null else Arrow(palette.secondary).apply { val a = (size * .8f * dp).toInt(); setBounds(0, 0, a, a) }
        spinner.adapter = object : ArrayAdapter<String>(activity, 0, labels) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                label(position, convertView, dropDown = false)
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
                label(position, convertView, dropDown = true)
            private fun label(position: Int, convertView: View?, dropDown: Boolean): View =
                ((convertView as? TextView) ?: TextView(context)).apply {
                    text = getItem(position)
                    textSize = if (dropDown) size + 1f else size
                    typeface = if (arrow && !dropDown) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
                    maxLines = 1
                    gravity = Gravity.CENTER_VERTICAL
                    setTextColor(if (dropDown && position == selected()) palette.ink else palette.text)
                    val h = ((if (dropDown) 20 else 14) * dp).toInt()
                    // Avec une image, la ligne est déjà haute : moins de marge.
                    val v = (when { dropDown && icon != null -> 6; dropDown -> 12; icon != null -> 3; arrow -> 9; else -> 6 } * dp).toInt()
                    setPadding(h, v, if (pointer != null && !dropDown) (10 * dp).toInt() else h, v)
                    val end = if (dropDown) null else pointer
                    if (icon != null || end != null) {
                        setCompoundDrawablesRelative(icon?.invoke(position), null, end, null)
                        compoundDrawablePadding = (8 * dp).toInt()
                    }
                    restyle?.invoke(position, this, dropDown)
                }
        }
        // Android mesure la liste déroulée avec les lignes du bouton, plus petites et moins larges que les siennes :
        // les choix longs y étaient coupés (02/12). Elle prend la largeur de son choix le plus long, au moins celle du bouton,
        // plus la marge intérieure de la liste (environ 8 dp de chaque côté sur la tablette), d'où les 12 dp ajoutés par bord.
        val adapter = spinner.adapter
        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val widest = ((0 until adapter.count).maxOfOrNull { i ->
            adapter.getDropDownView(i, null, spinner).apply { measure(unspecified, unspecified) }.measuredWidth
        } ?: 0) + (24 * dp).toInt()
        val limit = activity.resources.displayMetrics.widthPixels - (16 * dp).toInt()
        spinner.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            spinner.dropDownWidth = maxOf(widest.coerceAtMost(limit), v.width)
        }
        spinner.setSelection(selected(), false)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position != selected()) onPick(position)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        return spinner
    }

    /** La petite flèche vers le bas d'un bouton qui déroule une liste. */
    private class Arrow(color: Int) : android.graphics.drawable.Drawable() {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        private val path = android.graphics.Path()
        override fun draw(canvas: android.graphics.Canvas) {
            val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat()
            path.reset()
            path.moveTo(b.left + w * .1f, b.top + h * .3f)
            path.lineTo(b.left + w * .9f, b.top + h * .3f)
            path.lineTo(b.left + w * .5f, b.top + h * .78f)
            path.close()
            canvas.drawPath(path, paint)
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(filter: android.graphics.ColorFilter?) { paint.colorFilter = filter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }
}
