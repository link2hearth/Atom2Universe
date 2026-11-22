package com.Atom2Universe.app.crypto.rpg

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.MainClickerActivity
import com.Atom2Universe.app.crypto.rpg.ui.RpgBandView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** La bande Aventure sur la vraie page du clicker : elle se dessine, le sac s'ouvre, une pièce s'équipe et se forge. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h6000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RpgBandTest {

    private fun views(root: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) views(root.getChildAt(i), out)
        return out
    }

    /**
     * Les vues d'une fenêtre, après une mise en page faite à la main sur une grande hauteur : le sac est une liste
     * recyclée, ses cases n'existent qu'une fois mises en page (et on ne fait pas tourner l'horloge simulée).
     */
    private fun tree(dialog: android.app.Dialog): List<View> {
        val decor = dialog.window!!.decorView
        val width = dialog.window!!.attributes.width.takeIf { it > 0 } ?: 400
        decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(6000, View.MeasureSpec.EXACTLY))
        decor.layout(0, 0, width, 6000)
        return views(decor)
    }

    @Test
    fun `la bande tourne et la fiche equipe puis ameliore une piece`() {
        val activity = Robolectric.buildActivity(MainClickerActivity::class.java).create().get()
        val band = activity.findViewById<RpgBandView>(R.id.rpg_band)
        assertEquals(View.VISIBLE, band.visibility)
        val engine = band.engine

        // La bande démarre, se dessine et s'arrête. On ne laisse pas tourner l'horloge simulée : une vue qui
        // redemande une image à chaque image la ferait avancer sans fin (propre au banc de test, pas à l'appli).
        band.layout(0, 0, 1200, 320)
        band.start()
        band.stop()
        band.refresh()
        band.draw(Canvas(Bitmap.createBitmap(1200, 320, Bitmap.Config.ARGB_8888)))

        // De quoi remplir le sac et payer la forge.
        repeat(6000) { engine.step(.05f) }
        engine.events.clear()
        assertTrue(engine.state.bag.isNotEmpty())
        engine.state.gold = 1e9; engine.state.ore = 500
        band.refresh()

        // Un toucher sur le sac (en haut à droite de la bande) ouvre la fiche.
        val now = SystemClock.uptimeMillis()
        band.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1180f, 20f, 0))
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        assertTrue(dialog.isShowing)
        fun all() = tree(dialog)
        fun button(textRes: Int) = all().filterIsInstance<TextView>().firstOrNull { it.text.toString() == activity.getString(textRes) }

        fun tiles() = all().filter { it.hasOnClickListeners() && it.javaClass.simpleName == "RpgTile" }
        val slotNames = activity.resources.getStringArray(R.array.rpg_slots)

        // Une case du sac : la pièce se déplie sous sa rangée, avec Équiper.
        tiles().last().performClick()
        val equip = button(R.string.rpg_equip)
        assertNotNull("bouton Équiper", equip)
        val worn = engine.state.equipped.count { it != null }
        val bag = engine.state.bag.size
        equip!!.performClick()
        assertTrue(engine.state.equipped.count { it != null } > worn || engine.state.bag.size == bag)
        assertTrue("la fiche se referme après l'échange", button(R.string.rpg_equip) == null)

        // Toucher un emplacement ouvre la pièce portée : Améliorer la fait monter d'un niveau.
        val slot = engine.state.equipped.filterNotNull().first().slot
        tiles().first { it.contentDescription == slotNames[slot.ordinal] }.performClick()
        val before = engine.state.forges.sum()
        button(R.string.rpg_upgrade)!!.performClick()
        assertEquals(before + 1, engine.state.forges.sum())
        assertEquals("c'est cet emplacement qui est forgé", 1, engine.state.forges[slot.ordinal])
        // Le sac ne montre plus que les pièces de cet emplacement ; le toucher à nouveau les remontre toutes.
        assertEquals(slotNames.size + engine.state.bag.count { it.slot == slot }, tiles().size)
        tiles().first { it.contentDescription == slotNames[slot.ordinal] }.performClick()
        assertEquals(slotNames.size + engine.state.bag.size, tiles().size)

        // Un appui long coche une pièce ; la barre du bas démonte alors toutes les pièces cochées.
        engine.state.bag.add(com.Atom2Universe.app.crypto.rpg.engine.RpgRules.rollItem(engine.state, 1, false, 0.0,
            com.Atom2Universe.app.crypto.rpg.engine.RpgSlot.BOOTS, com.Atom2Universe.app.crypto.rpg.engine.RpgRarity.COMMON))
        dialog.dismiss()
        band.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1180f, 20f, 0))
        val second = ShadowDialog.getLatestDialog()
        assertTrue(second !== dialog && second.isShowing)
        fun visible(view: View): Boolean {
            var v: View? = view
            while (v != null) { if (v.visibility != View.VISIBLE) return false; v = v.parent as? View }
            return true
        }
        fun shown(textRes: Int) = tree(second).filterIsInstance<TextView>()
            .first { it.text.toString() == activity.getString(textRes) && visible(it) }
        val full = engine.state.bag.size
        tree(second).last { it.hasOnClickListeners() && it.javaClass.simpleName == "RpgTile" }.performLongClick()
        shown(R.string.rpg_dismantle).performClick()
        assertEquals(full - 1, engine.state.bag.size)

        // Les onglets passent d'une page à l'autre sans refermer : sur la carte, toucher un monde ouvert y envoie le héros.
        engine.state.maxFloors[0] = com.Atom2Universe.app.crypto.rpg.engine.RpgWorld.GATE + 1
        fun tab(window: android.app.Dialog, textRes: Int) = tree(window).first { it.contentDescription == activity.getString(textRes) && it.hasOnClickListeners() }
        tab(second, R.string.rpg_worlds_title).performClick()
        fun clickRow(window: android.app.Dialog, text: String) {
            var v: View = tree(window).filterIsInstance<TextView>().first { it.text.toString() == text }
            while (!v.hasOnClickListeners()) v = v.parent as View
            v.performClick()
        }
        val worlds = activity.resources.getStringArray(R.array.rpg_worlds)
        clickRow(second, worlds[1])
        assertEquals(1, engine.state.world)
        assertTrue(!second.isShowing)

        // La carte de la bande, sous le sac dans la colonne de droite, ouvre le panneau sur les mondes : retour à la Prairie.
        band.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1180f, 110f, 0))
        val map = ShadowDialog.getLatestDialog()
        assertTrue(map !== second && map.isShowing)
        clickRow(map, worlds[0])
        assertEquals(0, engine.state.world)
        assertTrue(!map.isShowing)
        engine.travel(1)

        // La taverne, sous la carte : recruter le premier compagnon (celui de la Forêt, une fois ouverte), puis un familier qui grandit seul.
        engine.state.gold = 1e9; engine.state.food = 100
        engine.state.maxFloors[0] = com.Atom2Universe.app.crypto.rpg.engine.RpgWorld.GATE + 1
        engine.state.pets[0] = 1
        band.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1180f, 190f, 0))
        val tavern = ShadowDialog.getLatestDialog()
        assertTrue(tavern !== map && tavern.isShowing)
        fun tavernButton(textRes: Int) = tree(tavern).filterIsInstance<TextView>()
            .first { it.text.toString() == activity.getString(textRes) && it.alpha == 1f }
        tavernButton(R.string.rpg_recruit).performClick()
        assertEquals(1, engine.state.allies[0])
        // Les succès : le héros a un compagnon et un familier, le palier se prend et paie de l'or (plus de neutrinos).
        val wallet = com.Atom2Universe.app.crypto.clicker.NeutrinoRepository(activity)
        val balance = wallet.getBalance()
        tab(tavern, R.string.rpg_feats_title).performClick()
        val claimed = engine.state.feats.sum()
        val gold = engine.state.gold
        tavernButton(R.string.rpg_claim).performClick()
        assertTrue(engine.state.feats.sum() > claimed)
        assertTrue(engine.state.gold > gold)
        assertEquals(balance, wallet.getBalance())
        tavern.dismiss()
        band.refresh()
        band.draw(Canvas(Bitmap.createBitmap(1200, 320, Bitmap.Config.ARGB_8888)))
    }
}
