package com.Atom2Universe.app.crypto

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.isVisible
import com.Atom2Universe.app.R

private const val HOLD_MS = 2500L

/**
 * The one widget that drives every picture of the clicker page (own images, favorites, Civitai, Wallhaven).
 * The sort button names the library: a tap flips Top / Recent on a site, a long press lists all libraries.
 */
internal class CivitaiWidget(private val card: View, navigate: (Int) -> Unit,
                            save: () -> Unit, reject: () -> Unit, add: () -> Unit, sort: () -> Unit,
                            undo: () -> Unit = {}, sorter: () -> Unit = {},
                            favorite: () -> Unit = {}, choose: (View) -> Unit = {}) {
    private val sortButton = card.findViewById<TextView>(R.id.civitai_sort)
    private val count = card.findViewById<TextView>(R.id.civitai_count)
    private val accept = card.findViewById<ImageButton>(R.id.civitai_accept)
    private val cross = card.findViewById<ImageButton>(R.id.civitai_reject)
    private val back = card.findViewById<ImageButton>(R.id.civitai_back)
    private val next = card.findViewById<ImageButton>(R.id.civitai_next)
    private val star = card.findViewById<ImageButton>(R.id.civitai_favorite)
    private var undoing = false
    private var held = false
    private var holdTimer: Runnable? = null
    private var remote = false

    init {
        accept.setOnClickListener { save() }
        cross.setOnClickListener { reject() }
        star.setOnClickListener { favorite() }
        back.setOnClickListener { if (undoing) undo() else navigate(-1) }
        next.setOnClickListener { navigate(1) }
        // Pressing the counter for 2.5 s opens the sorting gallery; it grows while the press lasts.
        // A slide is a move of the widget: the card takes the touch over and the press is cancelled.
        // Both only make sense on a site: the other libraries have nothing to download or sort.
        count.setOnClickListener { if (held) held = false else if (remote) add() }
        count.setOnTouchListener { view, event ->
            if (!remote) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    held = false
                    holdTimer?.let(view::removeCallbacks)
                    holdTimer = Runnable {
                        held = true
                        view.animate().cancel()
                        view.scaleX = 1f
                        view.scaleY = 1f
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        sorter()
                    }.also { view.postDelayed(it, HOLD_MS) }
                    view.animate().scaleX(1.3f).scaleY(1.3f).setDuration(HOLD_MS).setInterpolator(LinearInterpolator()).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    holdTimer?.let(view::removeCallbacks)
                    holdTimer = null
                    if (!held) view.animate().scaleX(1f).scaleY(1f).setDuration(120).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
                }
            }
            false
        }
        sortButton.setOnClickListener { if (remote) sort() else choose(sortButton) }
        sortButton.setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            choose(it)
            true
        }
        val normal = accept.imageTintList?.defaultColor ?: count.currentTextColor
        accept.imageTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()), intArrayOf(Color.rgb(46, 184, 108), normal))
        star.imageTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()), intArrayOf(Color.rgb(255, 193, 7), normal))
        card.keepFloatingWidgetOnScreenOnResize()
    }

    /** [label] is null while no picture is on screen; [saved] and [undo] only exist on a site. */
    fun render(visible: Boolean, label: String?, position: CivitaiSlideshow.Position, batch: Int?, saved: Boolean, busy: Boolean,
               transparency: Int, source: ClickerBackgroundSource = ClickerBackgroundSource.RECENT,
               batchTotal: Int = source.batchSize, undo: Boolean = false, favorite: Boolean = false) {
        card.isVisible = visible
        if (!visible) return
        remote = source.site != null
        card.alpha = 1f - transparency / 100f
        sortButton.setText(when {
            source == ClickerBackgroundSource.FOLDER -> R.string.clicker_source_folder
            source == ClickerBackgroundSource.FAVORITES -> R.string.clicker_source_favorites
            source.weekly -> R.string.civitai_sort_top
            else -> R.string.civitai_sort_recent
        })
        accept.isVisible = remote
        cross.isVisible = remote
        count.contentDescription = if (remote) card.context.getString(R.string.civitai_add_batch, source.batchSize) else null
        val index = card.context.getString(R.string.civitai_position, position.current, position.total)
        count.text = if (batch == null) index else card.context.getString(R.string.civitai_loading_batch, index, batch, batchTotal)
        accept.isSelected = saved
        accept.contentDescription = card.context.getString(if (saved) R.string.civitai_unvalidate else R.string.clicker_civitai_save)
        accept.isEnabled = label != null && !busy
        cross.isEnabled = label != null && !busy
        star.isSelected = favorite
        star.setImageResource(if (favorite) R.drawable.ic_star_filled_24 else R.drawable.ic_star_outline_24)
        star.contentDescription = card.context.getString(
            if (favorite) R.string.crypto_image_remove_favorite else R.string.crypto_image_add_favorite)
        star.isEnabled = label != null && !busy
        if (undo != undoing) {
            undoing = undo
            back.setImageResource(if (undo) R.drawable.ic_undo else R.drawable.ic_arrow_back)
            back.contentDescription = card.context.getString(if (undo) R.string.civitai_undo else R.string.crypto_image_previous)
        }
        back.isEnabled = (label != null || undo) && !busy
        next.isEnabled = !busy
        for (v in listOf(cross, back, next, accept, star)) v.alpha = if (v.isEnabled || v.isSelected) 1f else .45f
    }
}
