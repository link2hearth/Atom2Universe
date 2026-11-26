package com.Atom2Universe.app.games.jackpot

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxFit
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxView
import com.Atom2Universe.app.util.enableImmersiveMode
import java.util.Locale

/** Jackpot : l'activité ne fait que relier le jeu ([JpApp]) à Android — écran, son, textes, sauvegarde. */
class JackpotActivity : ThemedActivity(), JpHost {
    private lateinit var view: PxView<JpApp>
    private val audio = PxAudio(JpChip(), "Jackpot")
    private lateinit var texts: Array<String>
    private lateinit var locale: Locale
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        locale = resources.configuration.locales[0]
        texts = Array(JpText.entries.size) { i ->
            val id = resources.getIdentifier("jp_" + JpText.entries[i].name.lowercase(Locale.ROOT), "string", packageName)
            if (id != 0) resources.getString(id) else JpText.entries[i].name
        }
        val font = PxFont.load(assets)
        val progress = load()
        audioChanged(progress)
        view = PxView(this, "Jackpot", PxFit.board(Jp.W, Jp.MIN_H))
        view.attach { width, height -> JpApp(font, this, progress, width, height) }
        setContentView(view)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = view.send { it.onBack() }
        })
    }

    override fun onResume() { super.onResume(); audio.start(); view.hostResume() }
    override fun onPause() { super.onPause(); view.hostPause(); audio.stop() }

    // ── JpHost : appelé depuis le fil du jeu ─────────────────────────────────────────────────

    override fun sfx(s: JpSfx) = audio.chip.sfx(s)
    override fun music(track: Int) = audio.chip.music(track)
    override fun tempo(scale: Float) = audio.chip.tempo(scale)

    override fun text(t: JpText, vararg args: Any): String {
        val template = texts[t.ordinal]
        return if (args.isEmpty() && '%' !in template) template else try { String.format(locale, template, *args) } catch (_: Exception) { template }
    }

    override fun audioChanged(p: JpProgress) { audio.chip.soundOn = p.sound; audio.chip.musicOn = p.music; audio.chip.classic = p.classic }

    override fun exit() = runOnUiThread { finish() }

    override fun save(p: JpProgress) {
        prefs.edit().putInt("best_score", p.bestScore).putString("game", p.game)
            .putBoolean("sound", p.sound).putBoolean("music", p.music).putBoolean("classic", p.classic).apply()
    }

    private fun load(): JpProgress = JpProgress().also { p ->
        p.bestScore = prefs.getInt("best_score", 0); p.game = prefs.getString("game", "") ?: ""
        p.sound = prefs.getBoolean("sound", true); p.music = prefs.getBoolean("music", true); p.classic = prefs.getBoolean("classic", true)
    }

    private companion object { const val PREFS = "jackpot_save" }
}
