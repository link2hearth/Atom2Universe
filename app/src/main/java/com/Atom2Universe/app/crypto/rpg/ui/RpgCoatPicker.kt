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
 * La robe d'un familier (style « Nouveaux dessins »), ouverte d'un toucher sur sa ligne à la taverne : sur le modèle
 * du coiffeur ([RpgHairPicker]), l'animal en grand dans la bulle du haut, dessous ses robes en billes (la sorcière :
 * ses tenues en petit). Un
 * toucher change tout de suite sa robe, à la taverne comme dans la bande : rien à valider. Un toucher hors de la
 * fenêtre, ou le retour, la referme.
 */
internal class RpgCoatPicker(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit) {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art

    /** [pet] : son rang dans RpgPet. */
    fun show(pet: Int) {
        val s = engine.state
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), ui.px(520f))
        val inner = width - 2 * ui.px(14f)
        val names = ui.res.getStringArray(NAMES[pet])
        val count = art.coatCount(pet)
        fun worn(): Int = s.petCoat[pet].coerceIn(0, count - 1)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.surface(palette.surface, 20f, palette.accent, 2f)
            setPadding(ui.px(14f), ui.px(14f), ui.px(14f), ui.px(12f))
        }
        val stage = RpgHairPicker.Stage(activity).apply { background = ui.surface(palette.raised, 16f, palette.outline) }
        root.addView(ui.eyeStage(stage, { s.petHidden[pet] }) { s.petHidden[pet] = !s.petHidden[pet]; onChanged() },
            LinearLayout.LayoutParams(inner, (inner * .55f).toInt()))
        val colors = ui.flow().apply { justifyContent = com.google.android.flexbox.JustifyContent.CENTER }
        root.addView(colors, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(10f) })

        if (pet == RpgArt.GHOST) {
            // Les fantômes : robe = dessin + 8 × teinte.
            val n = RpgArt.GHOST_LOOKS
            twoRows(stage, colors, pet, n, art.ghostTints, R.array.rpg_ghost_looks, R.array.rpg_ghost_tints,
                { look, tint -> look + n * tint }, { it % n }, { it / n }) { _, t -> art.ghostTintRamp(t) }
            show(root, width); return
        }
        if (pet == RpgArt.DOG) {
            // Le chien : robe = couleur + 12 × race ; la bille d'une couleur suit la race portée.
            val n = art.dogColors
            twoRows(stage, colors, pet, art.dogBreeds, n, R.array.rpg_dog_breeds, R.array.rpg_dog_coats,
                { breed, color -> color + n * breed }, { it / n }, { it % n }) { breed, c -> art.dogRamp(breed, c) }
            show(root, width); return
        }

        val swatches = ArrayList<FrameLayout>()
        fun paint() {
            for (i in swatches.indices) {
                val on = i == worn()
                swatches[i].background = if (on) ui.surface(palette.cellHighlight, 40f, palette.accent, 2.5f) else null
                swatches[i].isSelected = on
            }
            stage.anim = art.coatLook(pet, worn())
        }
        // Les tenues de la sorcière se montrent en petit, un peu plus grandes que des billes.
        val side = ui.px(if (art.coatRamp(pet, 0) == null) 72f else 46f)
        // Une seule robe : pas de choix à montrer, seulement l'animal et son œil.
        for (i in 0 until if (count > 1) count else 0) {
            val swatch = FrameLayout(activity).apply {
                contentDescription = names.getOrNull(i)
                addView(RpgPixelView(activity, art.coatRamp(pet, i)?.let { RpgHairPicker.ball(it) } ?: art.coatLook(pet, i).frames[0]), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    val m = ui.px(6f); setMargins(m, m, m, m)
                })
                setOnClickListener {
                    if (worn() == i) return@setOnClickListener
                    s.petCoat[pet] = i
                    art.syncCoats(s.petCoat)
                    paint(); onChanged()
                }
            }
            swatches += swatch
            colors.addView(swatch, com.google.android.flexbox.FlexboxLayout.LayoutParams(side, side).apply {
                val m = ui.px(2f); setMargins(m, m, m, m)
            })
        }
        paint()
        show(root, width)
    }

    /**
     * Les familiers qui ont plusieurs dessins et des couleurs (les fantômes, les races du chien) : leurs [n] dessins
     * (dans la couleur choisie), puis leurs [tintCount] couleurs en billes ([ramp] : celle de la couleur pour un
     * dessin). [coatOf] fait la robe d'un dessin et d'une couleur ; [lookOf] et [tintOf] la défont.
     */
    private fun twoRows(stage: RpgHairPicker.Stage, looksRow: com.google.android.flexbox.FlexboxLayout, pet: Int, n: Int,
                        tintCount: Int, lookNamesId: Int, tintNamesId: Int, coatOf: (Int, Int) -> Int, lookOf: (Int) -> Int,
                        tintOf: (Int) -> Int, ramp: (Int, Int) -> IntArray) {
        val s = engine.state
        val count = art.coatCount(pet)
        fun worn(): Int = s.petCoat[pet].coerceIn(0, count - 1)
        val lookNames = ui.res.getStringArray(lookNamesId)
        val tintNames = ui.res.getStringArray(tintNamesId)
        val tintsRow = ui.flow().apply { justifyContent = com.google.android.flexbox.JustifyContent.CENTER }
        (looksRow.parent as LinearLayout).addView(tintsRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(8f) })

        val looks = ArrayList<FrameLayout>()
        val lookViews = ArrayList<RpgPixelView>()
        val tints = ArrayList<FrameLayout>()
        val tintViews = ArrayList<RpgPixelView>()
        fun choose(coat: Int) {
            if (coat == worn()) return
            s.petCoat[pet] = coat
            art.syncCoats(s.petCoat)
            onChanged()
        }
        fun paint() {
            val look = lookOf(worn())
            val tint = tintOf(worn())
            for (i in looks.indices) {
                looks[i].background = if (i == look) ui.surface(palette.cellHighlight, 40f, palette.accent, 2.5f) else null
                looks[i].isSelected = i == look
                lookViews[i].sprite = art.coatLook(pet, coatOf(i, tint)).frames[0]
            }
            for (i in tints.indices) {
                tints[i].background = if (i == tint) ui.surface(palette.cellHighlight, 40f, palette.accent, 2.5f) else null
                tints[i].isSelected = i == tint
                tintViews[i].sprite = RpgHairPicker.ball(ramp(look, i))
            }
            stage.anim = art.coatLook(pet, worn())
        }
        fun cell(view: RpgPixelView, name: String?, action: () -> Unit) = FrameLayout(activity).apply {
            contentDescription = name
            addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                val m = ui.px(6f); setMargins(m, m, m, m)
            })
            setOnClickListener { action(); paint() }
        }
        val big = ui.px(72f)
        for (i in 0 until n) {
            val view = RpgPixelView(activity, art.coatLook(pet, coatOf(i, 0)).frames[0])
            val cell = cell(view, lookNames.getOrNull(i)) { choose(coatOf(i, tintOf(worn()))) }
            looks += cell; lookViews += view
            looksRow.addView(cell, com.google.android.flexbox.FlexboxLayout.LayoutParams(big, big).apply {
                val m = ui.px(2f); setMargins(m, m, m, m)
            })
        }
        val small = ui.px(46f)
        for (t in 0 until tintCount) {
            val view = RpgPixelView(activity, RpgHairPicker.ball(ramp(0, t)))
            val cell = cell(view, tintNames.getOrNull(t)) { choose(coatOf(lookOf(worn()), t)) }
            tints += cell; tintViews += view
            tintsRow.addView(cell, com.google.android.flexbox.FlexboxLayout.LayoutParams(small, small).apply {
                val m = ui.px(2f); setMargins(m, m, m, m)
            })
        }
        paint()
    }

    private fun show(root: LinearLayout, width: Int) {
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
        /** Les noms des robes de chaque familier (rang dans RpgPet) ; la sorcière et les fantômes : leurs tenues. */
        val NAMES = intArrayOf(R.array.rpg_dog_coats, R.array.rpg_fox_coats, R.array.rpg_cat_coats, R.array.rpg_wisp_coats,
            R.array.rpg_witch_looks, R.array.rpg_ghost_looks)
    }
}
