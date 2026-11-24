package com.Atom2Universe.app.crypto.rpg.ui

import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine

/**
 * L'onglet des mondes (24/11/2026, sa demande : « un seul Mondes ») : en haut les six mondes, pour choisir celui où
 * le héros se bat ([RpgWorldPage]) ; dessous tous les paysages à cocher pour le roulement de la bande ([RpgSkinPage]).
 * Une seule page qui défile.
 */
internal class RpgMapPage(ui: RpgUi, engine: RpgEngine, onChanged: () -> Unit, close: () -> Unit, openLair: () -> Unit) : RpgPage {
    private val worlds = RpgWorldPage(ui, engine, onChanged, close)
    private val skins = RpgSkinPage(ui, engine, onChanged, openLair)
    private val column = ui.column().apply {
        addView(worlds.list)
        addView(skins.list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.px(14f) })
    }
    override val view = ScrollView(ui.activity).apply { addView(column); isVerticalScrollBarEnabled = false }

    override fun refresh() { worlds.refresh(); skins.refresh() }

    override fun tick() { worlds.tick(); skins.tick() }
}
