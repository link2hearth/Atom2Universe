package com.Atom2Universe.app.games.flipper

import android.content.Context
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxFit
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxView
import com.Atom2Universe.app.util.enableImmersiveMode
import java.util.Locale

/** Flipper : l'activité ne fait que relier le jeu ([FlApp]) à Android — écran, son, vibration, textes, sauvegarde. */
class FlipperActivity : ThemedActivity(), FlHost {
    private lateinit var view: PxView<FlApp>
    private val audio = PxAudio(FlChip(), "Flipper")
    private lateinit var texts: Array<String>
    private lateinit var locale: Locale
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        locale = resources.configuration.locales[0]
        texts = Array(FlText.entries.size) { i ->
            val id = resources.getIdentifier("fl_" + FlText.entries[i].name.lowercase(Locale.ROOT), "string", packageName)
            if (id != 0) resources.getString(id) else FlText.entries[i].name
        }
        val font = PxFont.load(assets)
        val progress = load()
        audioChanged(progress)
        view = PxView(this, "Flipper", PxFit.board(Fl.W, Fl.MIN_H))
        val art = FlSprites(assets)
        view.attach { width, height -> FlApp(font, art, this, progress, width, height) }
        setContentView(view)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = view.send { it.onBack() }
        })
    }

    override fun onResume() { super.onResume(); audio.start(); view.hostResume() }
    override fun onPause() { super.onPause(); view.hostPause(); audio.stop() }

    // ── FlHost : appelé depuis le fil du jeu ─────────────────────────────────────────────────

    override fun sfx(s: FlSfx) = audio.chip.sfx(s)
    override fun music(track: Int) = audio.chip.music(track)
    override fun musicIntensity(level: Int) = audio.chip.intensity(level)

    override fun buzz() { view.post { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } }

    override fun text(t: FlText, vararg args: Any): String {
        val template = texts[t.ordinal]
        return if (args.isEmpty() && '%' !in template) template else try { String.format(locale, template, *args) } catch (_: Exception) { template }
    }

    override fun audioChanged(p: FlProgress) { audio.chip.soundOn = p.sound; audio.chip.musicOn = p.music; audio.chip.classic = p.classic }

    override fun exit() = runOnUiThread { finish() }

    override fun save(p: FlProgress) {
        val e = prefs.edit().putInt("best", p.best).putInt("mode", p.mode).putBoolean("sound", p.sound).putBoolean("music", p.music).putBoolean("classic", p.classic)
        for (k in p.trialBest.indices) e.putInt("trial_best_$k", p.trialBest[k])
        e.apply()
    }

    private fun load(): FlProgress = FlProgress().also { p ->
        p.best = prefs.getInt("best", 0)
        p.mode = prefs.getInt("mode", -1).coerceIn(-1, FlTable.WORLDS - 1)
        for (k in p.trialBest.indices) p.trialBest[k] = prefs.getInt("trial_best_$k", 0)
        p.sound = prefs.getBoolean("sound", true); p.music = prefs.getBoolean("music", true); p.classic = prefs.getBoolean("classic", true)
    }

    private companion object { const val PREFS = "flipper_save" }
}
