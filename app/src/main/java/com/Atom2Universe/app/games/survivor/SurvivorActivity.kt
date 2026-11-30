package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.util.SecureAssets
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.crypto.clicker.NeutrinoRepository
import com.Atom2Universe.app.crypto.clicker.NeutrinoRewards
import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.pixel.PxFit
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxView
import com.Atom2Universe.app.util.enableImmersiveMode
import java.util.Locale

/** Survivor : l'activité ne fait que relier le jeu ([SvApp]) à Android — écran, son, textes, sauvegarde. */
class SurvivorActivity : ThemedActivity(), SvHost {
    private lateinit var view: PxView<SvApp>
    private val audio = PxAudio(SvChip(), "Survivor")
    private lateinit var texts: Array<String>
    private lateinit var locale: Locale
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        locale = resources.configuration.locales[0]
        texts = Array(SvText.entries.size) { i ->
            val id = resources.getIdentifier("sv_" + SvText.entries[i].name.lowercase(Locale.ROOT), "string", packageName)
            if (id != 0) resources.getString(id) else SvText.entries[i].name
        }
        val art = SvArt.load { name -> SecureAssets.text(assets, name) }
        val font = PxFont.load(assets)
        val progress = load()
        audioChanged(progress)
        view = PxView(this, "Survivor", PxFit.shortSide(360))
        view.attach { width, height -> SvApp(art, font, this, progress, width, height) }
        setContentView(view)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = view.send { it.onBack() }
        })
    }

    override fun onResume() { super.onResume(); audio.start(); view.hostResume() }
    override fun onPause() { super.onPause(); view.hostPause(); audio.stop() }

    // ── SvHost : appelé depuis le fil du jeu ─────────────────────────────────────────────────

    override fun sfx(s: SvSfx) = audio.chip.sfx(s)
    override fun music(track: Int) = audio.chip.music(track)
    override fun musicIntensity(level: Int) = audio.chip.intensity(level)

    override fun text(t: SvText, vararg args: Any): String {
        val template = texts[t.ordinal]
        return if (args.isEmpty() && '%' !in template) template else try { String.format(locale, template, *args) } catch (_: Exception) { template }
    }

    override fun audioChanged(p: SvProgress) { audio.chip.soundOn = p.sound; audio.chip.musicOn = p.music; audio.chip.classic = p.classic }

    override fun loopReward(loop: Int, rank: Int, firstTime: Boolean): Int {
        val n = NeutrinoRewards.survivor(loop, rank, firstTime)
        if (n > 0) NeutrinoRepository(this).addBalance(n)
        return n
    }

    override fun exit() = runOnUiThread { finish() }

    override fun save(p: SvProgress) {
        prefs.edit().putInt("version", VERSION)
            // Les deux clés lues par l'écran des statistiques et la synchronisation.
            .putInt("loops", p.ranks.sum()).putInt("best_kills", p.bestKills)
            .putString("ranks", p.ranks.joinToString(",")).putString("rank", p.rank.joinToString(","))
            .putString("best", p.best.joinToString(",") { it.toInt().toString() }).putInt("selected", p.selected)
            .putInt("weapon", p.weapon).putString("weapon_levels", p.weaponLevel.joinToString(","))
            .putString("bonus", p.bonus.joinToString(",")).putString("bonus_points", p.bonusPoints.joinToString(","))
            .putInt("shards", p.shards)
            .putBoolean("sound", p.sound).putBoolean("music", p.music).putBoolean("classic", p.classic).putInt("fps", p.fps).apply()
    }

    private fun load(): SvProgress {
        val p = SvProgress()
        // Une version d'avant rangeait autre chose au même endroit : on repart de zéro.
        if (prefs.getInt("version", 0) != VERSION) { prefs.edit().clear().putInt("version", VERSION).apply(); return p }
        fun ints(key: String, into: IntArray) = prefs.getString(key, "")!!.split(',').forEachIndexed { i, v -> if (i < into.size) v.toIntOrNull()?.let { into[i] = it.coerceAtLeast(0) } }
        ints("ranks", p.ranks); ints("rank", p.rank); ints("bonus", p.bonus); ints("bonus_points", p.bonusPoints)
        val best = IntArray(p.best.size); ints("best", best); for (i in best.indices) p.best[i] = best[i].toFloat()
        p.bestKills = prefs.getInt("best_kills", 0)
        p.selected = prefs.getInt("selected", 0).coerceIn(0, p.open - 1)
        ints("weapon_levels", p.weaponLevel); p.weaponLevel[0] = p.weaponLevel[0].coerceAtLeast(1)
        p.weapon = prefs.getInt("weapon", 0).coerceIn(0, SvWeapon.ALL.size - 1).let { if (p.owns(it)) it else 0 }
        p.shards = prefs.getInt("shards", 0)
        p.sound = prefs.getBoolean("sound", true); p.music = prefs.getBoolean("music", true); p.classic = prefs.getBoolean("classic", true)
        p.fps = prefs.getInt("fps", 0).coerceIn(0, 2)
        return p
    }

    private companion object { const val PREFS = "survivor_save"; const val VERSION = 11 }
}
