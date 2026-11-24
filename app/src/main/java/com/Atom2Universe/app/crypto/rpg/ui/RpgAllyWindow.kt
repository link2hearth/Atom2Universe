package com.Atom2Universe.app.crypto.rpg.ui

import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgAlly
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.util.ImmersiveDialog

/**
 * La fiche d'un compagnon recruté, ouverte d'un toucher sur sa ligne à la taverne (comme la robe des familiers,
 * [RpgCoatPicker]) : le compagnon en grand dans la bulle du haut, son nom et son niveau, ce qu'il fait maintenant et
 * au niveau suivant, l'entraînement ; dessous, ses apparences quand il en a plusieurs (style « Nouveaux dessins »).
 * Un toucher hors de la fenêtre, ou le retour, la referme.
 */
internal class RpgAllyWindow(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val format = ui.format
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT

    /** [index] : son rang dans RpgAlly. */
    fun show(index: Int) {
        val s = engine.state
        val ally = RpgAlly.ALL[index]
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), ui.px(520f))
        val inner = width - 2 * ui.px(14f)
        val count = art.allyLookCount(index)
        fun worn(): Int = s.allyLook[index].coerceIn(0, count - 1)
        fun idle() = if (count > 1) art.allyLookIdle(index, worn()) else art.ally(index).idle

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.surface(palette.surface, 20f, palette.accent, 2f)
            setPadding(ui.px(14f), ui.px(14f), ui.px(14f), ui.px(12f))
        }
        val stage = RpgHairPicker.Stage(activity).apply { background = ui.surface(palette.raised, 16f, palette.outline) }
        root.addView(ui.eyeStage(stage, { s.allyHidden[index] }) { s.allyHidden[index] = !s.allyHidden[index]; onChanged() },
            LinearLayout.LayoutParams(inner, (inner * .55f).toInt()))

        val names = ui.res.getStringArray(R.array.rpg_allies)
        val title = ui.row(Gravity.BOTTOM)
        val name = ui.label(17f, palette.text, bold = true).apply { text = names[index] }
        val rank = ui.label(14f, palette.secondary).apply { setPadding(ui.px(10f), 0, 0, 0) }
        title.addView(name); title.addView(rank)
        root.addView(title, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = ui.px(10f) })

        // Les chiffres : une ligne par effet, la valeur actuelle puis celle du niveau suivant.
        val table = ui.column()
        root.addView(table, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = ui.px(6f) })
        val actions = ui.row(Gravity.CENTER_VERTICAL or Gravity.END)
        root.addView(actions, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = ui.px(8f) })

        fun line(label: String, now: String, next: String?) {
            val r = ui.row()
            r.addView(ui.label(14f, palette.secondary).apply { text = label }, LinearLayout.LayoutParams(0, wrap, 1f))
            r.addView(ui.label(14f, palette.text, bold = true).apply { text = now })
            if (next != null) r.addView(ui.label(14f, palette.accent).apply {
                text = activity.getString(R.string.rpg_ally_next, next); setPadding(ui.px(10f), 0, 0, 0)
            })
            table.addView(r, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = ui.px(3f) })
        }

        val roles = ui.res.getStringArray(R.array.rpg_ally_roles)
        /** L'instant du recrutement : « Entraîner » vient à la place de « Recruter », un double toucher ne paie pas les deux. */
        var recruitedAt = 0L
        fun fillStats() {
            val hired = s.allies[index] > 0
            // Pas encore recruté : ce qu'il fera au niveau 1, sans « niveau suivant ».
            val level = s.allies[index].coerceAtLeast(1)
            val cap = s.levels[ally.world]
            val grows = hired && level < cap
            rank.text = if (hired) activity.getString(R.string.rpg_ally_level, level, cap) else roles[index]
            table.removeAllViews()
            val nextLevel = level + 1
            if (ally.heals) {
                line(activity.getString(R.string.rpg_ally_heal), format.short(engine.allyHeal(ally, level)),
                    if (grows) format.short(engine.allyHeal(ally, nextLevel)) else null)
            } else {
                line(activity.getString(R.string.rpg_ally_hit), format.short(engine.allyHit(ally, level)),
                    if (grows) format.short(engine.allyHit(ally, nextLevel)) else null)
                line(activity.getString(R.string.rpg_ally_dps), format.short(engine.allyHit(ally, level) / ally.interval),
                    if (grows) format.short(engine.allyHit(ally, nextLevel) / ally.interval) else null)
            }
            line(activity.getString(R.string.rpg_ally_every), activity.getString(R.string.rpg_ally_seconds,
                java.text.NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(ally.interval)), null)
            if (ally == RpgAlly.THIEF)
                line(activity.getString(R.string.rpg_ally_gold), activity.getString(R.string.rpg_ally_percent, format.short(RpgRules.THIEF_GOLD + level)),
                    if (grows) activity.getString(R.string.rpg_ally_percent, format.short(RpgRules.THIEF_GOLD + nextLevel)) else null)

            actions.removeAllViews()
            if (!hired) {
                ui.price(actions, art.sprite("coin"), format.short(RpgRules.recruitGold(ally)), s.gold >= RpgRules.recruitGold(ally))
                ui.price(actions, art.food(), format.short(RpgRules.recruitFood(ally).toDouble()), s.food >= RpgRules.recruitFood(ally))
                ui.add(actions, ui.button(activity.getString(R.string.rpg_recruit), true, engine.canRecruit(ally), 14f, 14f) {
                    if (engine.recruit(ally)) { recruitedAt = android.os.SystemClock.uptimeMillis(); fillStats(); onChanged() }
                }, 8f)
            } else if (grows) {
                val cost = RpgRules.trainFood(level)
                ui.price(actions, art.food(), format.short(cost.toDouble()), s.food >= cost)
                ui.add(actions, ui.button(activity.getString(R.string.rpg_train), true, engine.canTrain(ally), 14f, 14f) {
                    if (android.os.SystemClock.uptimeMillis() - recruitedAt >= DOUBLE_TAP && engine.train(ally)) { fillStats(); onChanged() }
                }, 8f)
            }
        }
        fillStats()

        if (count > 1) {
            val looks = ui.flow().apply { justifyContent = com.google.android.flexbox.JustifyContent.CENTER }
            root.addView(looks, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = ui.px(10f) })
            val lookNames = LOOK_NAMES.getOrNull(index)?.takeIf { it != 0 }?.let { ui.res.getStringArray(it) } ?: emptyArray()
            val cells = ArrayList<FrameLayout>()
            fun paint() {
                for (i in cells.indices) {
                    val on = i == worn()
                    cells[i].background = if (on) ui.surface(palette.cellHighlight, 40f, palette.accent, 2.5f) else null
                    cells[i].isSelected = on
                }
                stage.anim = idle()
            }
            val side = ui.px(52f)
            for (i in 0 until count) {
                val cell = FrameLayout(activity).apply {
                    contentDescription = lookNames.getOrNull(i)
                    addView(RpgPixelView(activity, art.allyLookIdle(index, i).frames[0]), FrameLayout.LayoutParams(fill, fill).apply {
                        val m = ui.px(5f); setMargins(m, m, m, m)
                    })
                    setOnClickListener {
                        if (worn() == i) return@setOnClickListener
                        s.allyLook[index] = i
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
        } else stage.anim = idle()

        val dialog = ImmersiveDialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.setLayout(width, wrap)
        // Pas de voile sombre, comme le coiffeur : la taverne et le combat restent visibles autour.
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.show()
    }

    private companion object {
        /** Les noms des apparences de chaque compagnon (rang dans RpgAlly) ; 0 : il n'en a pas. */
        val LOOK_NAMES = intArrayOf(0, 0, 0, R.array.rpg_wizard_looks, R.array.rpg_archer_looks)
        /** Millisecondes après un recrutement pendant lesquelles « Entraîner », venu à la même place, ne répond pas. */
        const val DOUBLE_TAP = 400L
    }
}
