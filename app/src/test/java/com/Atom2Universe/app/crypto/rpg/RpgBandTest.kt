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
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RpgBandTest {

    private fun views(root: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) views(root.getChildAt(i), out)
        return out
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
        fun all() = views(dialog.window!!.decorView)
        fun button(textRes: Int) = all().filterIsInstance<TextView>().firstOrNull { it.text.toString() == activity.getString(textRes) }

        // Une case du sac : la fiche de la pièce apparaît, avec Équiper.
        val bagTile = all().filter { it.hasOnClickListeners() && it.javaClass.simpleName == "RpgTile" }.last()
        bagTile.performClick()
        val equip = button(R.string.rpg_equip)
        assertNotNull("bouton Équiper", equip)
        val worn = engine.state.equipped.count { it != null }
        val bag = engine.state.bag.size
        equip!!.performClick()
        assertTrue(engine.state.equipped.count { it != null } > worn || engine.state.bag.size == bag)

        // La pièce qu'on vient d'équiper reste choisie : Améliorer la fait monter d'un niveau.
        val before = engine.state.equipped.filterNotNull().sumOf { it.forge }
        button(R.string.rpg_upgrade)!!.performClick()
        assertEquals(before + 1, engine.state.equipped.filterNotNull().sumOf { it.forge })
        dialog.dismiss()

        // La carte, à gauche du sac : toucher un monde ouvert y envoie le héros.
        engine.state.maxFloors[0] = 11
        band.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1090f, 20f, 0))
        val map = ShadowDialog.getLatestDialog()
        assertTrue(map !== dialog && map.isShowing)
        val rows = views(map.window!!.decorView).filter { it.hasOnClickListeners() }
        assertEquals("un seul autre monde ouvert : la Forêt", 1, rows.size)
        rows[0].performClick()
        assertEquals(1, engine.state.world)
        assertTrue(!map.isShowing)

        // La taverne, à gauche de la carte : recruter l'archère, puis nourrir un familier.
        engine.state.gold = 1e9; engine.state.ores[1] = 100; engine.state.ores[0] = 100
        engine.state.pets[0] = 1
        band.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1000f, 20f, 0))
        val tavern = ShadowDialog.getLatestDialog()
        assertTrue(tavern !== map && tavern.isShowing)
        fun tavernButton(textRes: Int) = views(tavern.window!!.decorView).filterIsInstance<TextView>()
            .first { it.text.toString() == activity.getString(textRes) && it.alpha == 1f }
        tavernButton(R.string.rpg_recruit).performClick()
        assertEquals(1, engine.state.allies[0])
        assertEquals(0, engine.state.team[0])
        tavernButton(R.string.rpg_feed).performClick()
        assertEquals(2, engine.state.pets[0])
        tavernButton(R.string.rpg_follow).performClick()
        assertEquals(0, engine.state.pet)
        tavern.dismiss()
        band.refresh()
        band.draw(Canvas(Bitmap.createBitmap(1200, 320, Bitmap.Config.ARGB_8888)))
    }
}
