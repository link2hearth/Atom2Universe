package com.Atom2Universe.app.games.particules

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.games.particules.data.ParticulesDatabase
import com.Atom2Universe.app.games.particules.data.ParticulesMetaEntity
import com.Atom2Universe.app.games.spacefight.SfFont
import com.Atom2Universe.app.util.enableImmersiveMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

/** Particules : l'activité ne fait que relier le jeu ([PaApp]) à Android — écran, son, textes, sauvegarde. */
class ParticulesActivity : ThemedActivity(), PaHost {
    private lateinit var view: ParticulesView
    private val audio = PaAudio()
    private lateinit var texts: Array<String>
    private lateinit var locale: Locale
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        locale = resources.configuration.locales[0]
        texts = Array(PaText.entries.size) { i ->
            val id = resources.getIdentifier("pa_" + PaText.entries[i].name.lowercase(Locale.ROOT), "string", packageName)
            if (id != 0) resources.getString(id) else PaText.entries[i].name
        }
        val levels = PaLevels.parse(assets.open("particules/levels.txt").bufferedReader().use { it.readText() })
        // La police est celle de Space Fight : les jeux en pixel art partagent le même moteur d'image.
        val font = SfFont(assets.open("spacefight/font.txt").bufferedReader().use { it.readText() })
        val progress = load(levels.size)
        audioChanged(progress)
        view = ParticulesView(this)
        view.attach { width, height -> PaApp(levels, font, this, progress, width, height) }
        setContentView(view)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = view.send { it.onBack() }
        })
    }

    override fun onResume() { super.onResume(); audio.start(); view.hostResume() }
    override fun onPause() { super.onPause(); view.hostPause(); audio.stop() }

    // ── PaHost : appelé depuis le fil du jeu ─────────────────────────────────────────────────

    override fun sfx(s: PaSfx) = audio.chip.sfx(s)
    override fun music(track: Int) = audio.chip.music(track)

    override fun text(t: PaText, vararg args: Any): String {
        val template = texts[t.ordinal]
        return if (args.isEmpty() && '%' !in template) template else try { String.format(locale, template, *args) } catch (_: Exception) { template }
    }

    override fun audioChanged(p: PaProgress) { audio.chip.soundOn = p.sound; audio.chip.musicOn = p.music }

    override fun exit() = runOnUiThread { finish() }

    override fun save(p: PaProgress) {
        prefs.edit().putInt("version", VERSION)
            .putString("stars", p.stars.joinToString(",")).putString("best", p.best.joinToString(","))
            .putInt("best_chain", p.bestChain).putInt("paddle", p.paddle)
            .putBoolean("sound", p.sound).putBoolean("music", p.music).putInt("fps", p.fps).apply()
        record(p.total.toLong(), p.cleared, p.bestChain)
    }

    /** Les records lus par l'écran des statistiques et la synchronisation vivent dans la base du jeu. */
    private fun record(total: Long, cleared: Int, chain: Int) = runOnUiThread {
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = ParticulesDatabase.getInstance(applicationContext).metaDao()
            val current = dao.getMeta() ?: ParticulesMetaEntity()
            val next = current.copy(highScore = max(current.highScore, total), highestLevel = max(current.highestLevel, cleared), bestCombo = max(current.bestCombo, chain))
            if (next != current) dao.upsert(next)
        }
    }

    private fun load(levels: Int): PaProgress {
        val p = PaProgress(levels)
        // Une version d'avant rangeait autre chose au même endroit : on repart de zéro.
        if (prefs.getInt("version", 0) != VERSION) { prefs.edit().clear().putInt("version", VERSION).apply(); return p }
        fun ints(key: String, into: IntArray) = prefs.getString(key, "")!!.split(',').forEachIndexed { i, v -> if (i < into.size) v.toIntOrNull()?.let { into[i] = it.coerceAtLeast(0) } }
        ints("stars", p.stars); ints("best", p.best)
        for (i in p.stars.indices) p.stars[i] = p.stars[i].coerceAtMost(3)
        p.bestChain = prefs.getInt("best_chain", 0)
        p.paddle = prefs.getInt("paddle", 0).coerceIn(0, PaPad.entries.size - 1)
        p.sound = prefs.getBoolean("sound", true); p.music = prefs.getBoolean("music", true)
        p.fps = prefs.getInt("fps", 0).coerceIn(0, 2)
        return p
    }

    private companion object { const val PREFS = "particules_save"; const val VERSION = 1 }
}
