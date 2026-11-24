package com.Atom2Universe.app.crypto.rpg.ui

import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine

/**
 * L'onglet des mondes (24/11/2026, sa demande : « un seul Mondes ») : en haut les six mondes, pour choisir celui où
 * le héros se bat ([RpgWorldPage]) ; dessous tous les paysages à cocher pour le roulement de la bande ([RpgSkinPage]).
 * Le décor du monde en cours se coche sur sa tuile, en haut, pas dans les paysages. Une seule page qui défile.
 */
internal class RpgMapPage(ui: RpgUi, engine: RpgEngine, onChanged: () -> Unit, close: () -> Unit, openLair: () -> Unit) : RpgPage {
    /** Un changement d'un côté (une case cochée, « tout cocher ») se voit aussitôt de l'autre. */
    private val changed: () -> Unit = { onChanged(); worlds.mark(); skins.mark() }
    private val worlds: RpgWorldPage = RpgWorldPage(ui, engine, changed, close, turns = true)
    private val skins: RpgSkinPage = RpgSkinPage(ui, engine, changed, openLair, worldTile = false)
    private val column = ui.column().apply {
        addView(worlds.list)
        addView(skins.list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(14f) })
    }
    override val view = ScrollView(ui.activity).apply { addView(column); isVerticalScrollBarEnabled = false }

    override fun refresh() { worlds.refresh(); skins.refresh() }

    override fun tick() { worlds.mark(); skins.tick() }
}
