package com.Atom2Universe.app.games.particules

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.games.particules.data.ParticulesDatabase
import com.Atom2Universe.app.games.particules.data.ParticulesMetaEntity
import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxFit
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxView
import com.Atom2Universe.app.util.enableImmersiveMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

/** Particules : l'activité ne fait que relier le jeu ([PaApp]) à Android — écran, son, textes, sauvegarde. */
class ParticulesActivity : ThemedActivity(), PaHost {
    private lateinit var view: PxView<PaApp>
    private val audio = PxAudio(PaChip(), "Particules")
    private lateinit var texts: Array<String>
    /** Le nom de chaque niveau (« monde-numéro ») : la sauvegarde range les étoiles sous ce nom. */
    private lateinit var ids: List<String>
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
        val font = PxFont.load(assets)
        ids = levels.map { "${it.world}-${it.number}" }
        val progress = load(levels.size)
        audioChanged(progress)
        view = PxView(this, "Particules", PxFit.board(Pa.FW, Pa.HUD + Pa.FH))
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

    override fun audioChanged(p: PaProgress) { audio.chip.soundOn = p.sound; audio.chip.musicOn = p.music; audio.chip.classic = p.classic }

    override fun exit() = runOnUiThread { finish() }

    override fun save(p: PaProgress) {
        prefs.edit().putInt("version", VERSION)
            .putString("levels", ids.indices.joinToString(",") { "${ids[it]}:${p.stars[it]}:${p.best[it]}" })
            .putInt("best_chain", p.bestChain).putInt("endless_best", p.endlessBest).putInt("paddle", p.paddle)
            .putBoolean("sound", p.sound).putBoolean("music", p.music).putBoolean("classic", p.classic).putInt("fps", p.fps).apply()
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
        // Étoiles et record de chaque niveau, rangés sous son nom : ajouter des niveaux ne décale rien.
        for (entry in prefs.getString("levels", "")!!.split(',')) {
            val f = entry.split(':')
            val i = if (f.size == 3) ids.indexOf(f[0]) else -1
            if (i < 0) continue
            p.stars[i] = (f[1].toIntOrNull() ?: 0).coerceIn(0, 3)
            p.best[i] = (f[2].toIntOrNull() ?: 0).coerceAtLeast(0)
        }
        p.bestChain = prefs.getInt("best_chain", 0)
        p.endlessBest = prefs.getInt("endless_best", 0).coerceAtLeast(0)
        p.paddle = prefs.getInt("paddle", 0).coerceIn(0, PaPad.entries.size - 1)
        p.sound = prefs.getBoolean("sound", true); p.music = prefs.getBoolean("music", true); p.classic = prefs.getBoolean("classic", true)
        p.fps = prefs.getInt("fps", 0).coerceIn(0, 2)
        return p
    }

    private companion object { const val PREFS = "particules_save"; const val VERSION = 1 }
}
