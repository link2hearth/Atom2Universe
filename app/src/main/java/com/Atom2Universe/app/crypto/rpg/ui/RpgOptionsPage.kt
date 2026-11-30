package com.Atom2Universe.app.crypto.rpg.ui

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.games.pixel.PxRamps
import com.google.android.flexbox.FlexboxLayout

/**
 * L'onglet des options de la bande (29/11/2026, sa demande : un vrai onglet, plus de bulle) : une case par réglage
 * (chiffres des dégâts et du butin, place de la jauge, un seul bouton), les couleurs des coups au toucher en pastilles
 * à cocher, la forme de leur effet en tuiles qui la montrent en direct, une seule choisie (seulement les couleurs et les
 * formes trouvées), la durée d'un décor du roulement (un curseur à crans, 29/11/2026, sa demande), et la descente de
 * dix étages. [onDescend] demande confirmation avant de redescendre.
 */
internal class RpgOptionsPage(private val ui: RpgUi, private val engine: RpgEngine, private val inner: Int,
                              private val changed: () -> Unit, private val onDescend: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val boxes = ArrayList<CheckBox>()
    private val colors = ui.flow()
    private val shapes = ui.flow()
    private val shapesTitle = ui.label(15f, palette.text, bold = true).apply { setText(R.string.rpg_tap_shapes) }
    private val shapeNames: Array<String> = activity.resources.getStringArray(R.array.rpg_tap_shape_names)
    private var shapeKey = ""
    /** Les tuiles des formes trouvées : leur cadre (qui montre la choisie), leur aperçu, leur rang. */
    private val shapeCells = ArrayList<View>()
    private val shapeTiles = ArrayList<RpgShapeTile>()
    /** La forme dont les cadres montrent le choix (-1 : à refaire). */
    private var shownChoice = -1
    private val descend = ui.button("", action = onDescend)
    /** La durée d'un décor du roulement : son titre (avec la valeur) et son curseur, un cran par valeur de [RpgRules.SKIN_MINUTES]. */
    private val skinLabel = ui.label(15f, palette.text, bold = true)
    private val skinBar = SeekBar(activity)
    /** Ce qui change les pastilles (trouvées, cochées, arme portée) : inutile de les refaire si c'est pareil. */
    private var colorKey = ""

    override val view: View = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        val col = ui.column()
        val s = engine.state
        val names = intArrayOf(R.string.rpg_damage_numbers, R.string.rpg_loot_numbers, R.string.rpg_climb_low, R.string.rpg_one_icon)
        for (k in names.indices) {
            val box = CheckBox(activity).apply {
                setText(names[k])
                textSize = 15f * ui.big; setTextColor(palette.text)
                buttonTintList = ColorStateList.valueOf(palette.accent)
                minHeight = ui.px(RpgUi.CHIP)
                setOnCheckedChangeListener { b, on ->
                    if (b.tag != null) return@setOnCheckedChangeListener
                    when (k) {
                        0 -> s.damageText = on
                        1 -> s.lootText = on
                        2 -> s.climbLow = on
                        else -> s.oneIcon = on
                    }
                    changed()
                }
            }
            boxes.add(box)
            col.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        // La durée d'un décor : le titre dit la valeur, le curseur va de cran en cran (20, 40, 60, 90, 120 minutes).
        col.addView(skinLabel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(14f) })
        skinBar.apply {
            max = RpgRules.SKIN_MINUTES.size - 1
            progressTintList = ColorStateList.valueOf(palette.accent)
            thumbTintList = ColorStateList.valueOf(palette.accent)
            contentDescription = activity.getString(R.string.rpg_skin_minutes_desc)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    val minutes = RpgRules.SKIN_MINUTES[progress]
                    skinLabel.text = activity.getString(R.string.rpg_skin_minutes, minutes)
                    if (fromUser && s.skinMinutes != minutes) { s.skinMinutes = minutes; changed() }
                }
                override fun onStartTrackingTouch(bar: SeekBar) {}
                override fun onStopTrackingTouch(bar: SeekBar) {}
            })
        }
        col.addView(skinBar, LinearLayout.LayoutParams(minOf(inner, ui.px(320f)), ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(4f) })
        col.addView(ui.label(15f, palette.text, bold = true).apply { setText(R.string.rpg_tap_colors) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(14f) })
        col.addView(colors, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(4f) })
        // Les formes de l'effet : leur titre n'apparaît qu'avec une deuxième forme trouvée.
        col.addView(shapesTitle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(14f) })
        col.addView(shapes, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(4f) })
        // Redescendre : à gauche, à sa largeur naturelle ; absent à l'étage 1.
        col.addView(descend, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(16f) })
        addView(col)
    }

    override fun refresh() {
        val s = engine.state
        val values = booleanArrayOf(s.damageText, s.lootText, s.climbLow, s.oneIcon)
        // Sans prévenir la partie : remettre une case à sa valeur n'est pas un changement.
        for (k in boxes.indices) if (boxes[k].isChecked != values[k]) {
            val box = boxes[k]
            box.tag = true; box.isChecked = values[k]; box.tag = null
        }
        val at = RpgRules.SKIN_MINUTES.indexOf(s.skinMinutes).coerceAtLeast(0)
        if (skinBar.progress != at) skinBar.progress = at
        skinLabel.text = activity.getString(R.string.rpg_skin_minutes, RpgRules.SKIN_MINUTES[at])
        descend.text = activity.getString(R.string.rpg_descend, RpgRules.DESCEND)
        descend.visibility = if (s.floor > 1) View.VISIBLE else View.GONE
        paintColors()
        paintShapes()
    }

    /** La couleur des aperçus : la première couleur de toucher cochée (celle de l'arme, s'il le faut). */
    private fun previewRamp(): IntArray {
        val s = engine.state
        val k = RpgTapColors.picked(s.tapColors, s.tapOwned)[0]
        return RpgTapColors.RAMPS[k] ?: s.equippedIn(RpgSlot.WEAPON)?.let { ui.art.bladeRamp(it) } ?: PxRamps.STEEL
    }

    /**
     * Les formes de l'effet au toucher : une tuile par forme trouvée, qui la joue en direct sous son nom ; la toucher la
     * choisit (une seule à la fois), son cadre passe à la couleur d'accent.
     */
    private fun paintShapes() {
        val s = engine.state
        val ramp = previewRamp()
        for (tile in shapeTiles) tile.ramp = ramp
        val key = "${s.tapShapesOwned}"
        val chosen = if (s.tapShape == RpgTapShapes.RANDOM) RpgTapShapes.RANDOM else RpgTapShapes.chosen(s.tapShape, s.tapShapesOwned)
        if (key == shapeKey && chosen == shownChoice) return
        shownChoice = chosen
        if (key != shapeKey) {
            shapeKey = key
            shapes.removeAllViews(); shapeCells.clear(); shapeTiles.clear()
            val found = (0 until RpgRules.TAP_SHAPES).filter { s.tapShapesOwned and (1L shl it) != 0L }
            // Rien à choisir tant qu'on n'a que l'éclat de départ.
            val show = if (found.size > 1) View.VISIBLE else View.GONE
            shapesTitle.visibility = show; shapes.visibility = show
            val gap = ui.px(4f)
            val columns = (inner / ui.px(92f)).coerceIn(3, 6)
            val side = inner / columns - 2 * gap
            // En tête, « au hasard » : une forme trouvée tirée à chaque combat (30/11/2026, sa demande).
            for (k in listOf(RpgTapShapes.RANDOM) + found) {
                val tile = RpgShapeTile(activity, k, ramp, PREVIEW_BACK, s.tapShapesOwned)
                val cell = ui.column().apply {
                    setPadding(gap, gap, gap, gap)
                    addView(tile, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                    addView(ui.label(12f, palette.text, bold = true).apply {
                        text = if (k == RpgTapShapes.RANDOM) activity.getString(R.string.rpg_tap_shape_random) else shapeNames.getOrElse(k) { "" }
                        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.CENTER
                        setPadding(0, gap, 0, 0)
                    }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                    tag = k
                    setOnClickListener { if (s.tapShape != k) { s.tapShape = k; changed(); paintShapes() } }
                }
                shapeCells.add(cell); shapeTiles.add(tile)
                shapes.addView(cell, FlexboxLayout.LayoutParams(side, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(gap, gap, gap, gap) })
            }
        }
        for (cell in shapeCells) {
            val on = cell.tag == chosen
            cell.background = if (on) ui.surface(palette.cellHighlight, 12f, palette.accent, 2.5f) else ui.surface(palette.raised, 12f, palette.outline)
        }
    }

    private companion object {
        /** Le fond des aperçus : la nuit, pour que toutes les couleurs ressortent. */
        const val PREVIEW_BACK = 0xFF141826.toInt()
    }

    /** Pendant le combat, une couleur peut tomber d'un toucher, l'étage monter, l'arme changer. */
    override fun tick() = refresh()

    /** Les couleurs des coups au toucher : une pastille par couleur, à cocher ou décocher ; la dernière cochée le reste. */
    private fun paintColors() {
        val s = engine.state
        val weapon = s.equippedIn(RpgSlot.WEAPON)
        val key = "${s.tapOwned}|${s.tapColors}|${weapon?.id}"
        if (key == colorKey) return
        colorKey = key
        colors.removeAllViews()
        val size = ui.px(44f)
        fun params() = FlexboxLayout.LayoutParams(size, size).apply { val m = ui.px(4f); setMargins(m, m, m, m) }
        for (k in RpgTapColors.RAMPS.indices) {
            // Pas encore trouvée : rien à l'écran (29/11/2026, sa demande), la surprise reste entière.
            if (s.tapOwned and (1L shl k) == 0L) continue
            val on = s.tapColors and (1L shl k) != 0L
            // La couleur de l'arme du héros (null), avec son dessin dessus.
            val ramp = RpgTapColors.RAMPS[k] ?: weapon?.let { ui.art.bladeRamp(it) } ?: PxRamps.STEEL
            val cell = FrameLayout(activity).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ramp[5], ramp[3], ramp[1])).apply {
                    cornerRadius = ui.px(12f).toFloat()
                    setStroke(ui.px(if (on) 3f else 1f), if (on) palette.accent else palette.outline)
                }
                alpha = if (on) 1f else .55f
                setOnClickListener {
                    val bits = if (on) s.tapColors and (1L shl k).inv() else s.tapColors or (1L shl k)
                    if (bits and s.tapOwned != 0L) { s.tapColors = bits; changed(); paintColors() }
                }
            }
            if (RpgTapColors.RAMPS[k] == null && weapon != null) cell.addView(RpgPixelView(activity, ui.art.icon(weapon)),
                FrameLayout.LayoutParams(size * 2 / 3, size * 2 / 3, Gravity.CENTER))
            colors.addView(cell, params())
        }
    }
}
