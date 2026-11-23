package com.Atom2Universe.app.crypto.rpg.ui

import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.util.ImmersiveDialog

/**
 * L'apparence d'un compagnon (style « Nouveaux dessins »), ouverte d'un toucher sur sa ligne à la taverne : comme la
 * robe des familiers ([RpgCoatPicker]), le compagnon en grand dans la bulle du haut, dessous ses apparences en petit.
 * Un toucher la change tout de suite, à la taverne comme dans la bande : rien à valider. Un toucher hors de la
 * fenêtre, ou le retour, la referme.
 */
internal class RpgLookPicker(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art

    /** [ally] : son rang dans RpgAlly. */
    fun show(ally: Int) {
        val s = engine.state
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), ui.px(520f))
        val inner = width - 2 * ui.px(14f)
        val names = NAMES.getOrNull(ally)?.takeIf { it != 0 }?.let { ui.res.getStringArray(it) } ?: emptyArray()
        val count = art.allyLookCount(ally)
        fun worn(): Int = s.allyLook[ally].coerceIn(0, count - 1)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.surface(palette.surface, 20f, palette.accent, 2f)
            setPadding(ui.px(14f), ui.px(14f), ui.px(14f), ui.px(12f))
        }
        val stage = RpgHairPicker.Stage(activity).apply { background = ui.surface(palette.raised, 16f, palette.outline) }
        root.addView(stage, LinearLayout.LayoutParams(inner, (inner * .55f).toInt()))
        val looks = ui.flow().apply { justifyContent = com.google.android.flexbox.JustifyContent.CENTER }
        root.addView(looks, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(10f) })

        val cells = ArrayList<FrameLayout>()
        fun paint() {
            for (i in cells.indices) {
                val on = i == worn()
                cells[i].background = if (on) ui.surface(palette.cellHighlight, 40f, palette.accent, 2.5f) else null
                cells[i].isSelected = on
            }
            stage.anim = art.allyLookIdle(ally, worn())
        }
        val side = ui.px(52f)
        for (i in 0 until count) {
            val cell = FrameLayout(activity).apply {
                contentDescription = names.getOrNull(i)
                addView(RpgPixelView(activity, art.allyLookIdle(ally, i).frames[0]), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    val m = ui.px(5f); setMargins(m, m, m, m)
                })
                setOnClickListener {
                    if (worn() == i) return@setOnClickListener
                    s.allyLook[ally] = i
                    art.syncAllyLooks(s.allyLook)
                    paint(); onChanged()
                }
            }
            cells += cell
            looks.addView(cell, com.google.android.flexbox.FlexboxLayout.LayoutParams(side, side).apply {
                val m = ui.px(2f); setMargins(m, m, m, m)
            })
        }
        paint()

        val dialog = ImmersiveDialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        // Pas de voile sombre, comme le coiffeur : la taverne et le combat restent visibles autour.
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.show()
    }

    private companion object {
        /** Les noms des apparences de chaque compagnon (rang dans RpgAlly) ; 0 : il n'en a pas. */
        val NAMES = intArrayOf(0, 0, 0, R.array.rpg_wizard_looks, R.array.rpg_archer_looks)
    }
}
