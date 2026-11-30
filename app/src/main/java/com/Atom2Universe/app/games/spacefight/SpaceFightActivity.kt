package com.Atom2Universe.app.games.spacefight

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
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxView
import com.Atom2Universe.app.util.enableImmersiveMode
import java.util.Locale

/** Space Fight : l'activité ne fait que relier le jeu ([SfApp]) à Android — écran, son, textes, sauvegarde. */
class SpaceFightActivity : ThemedActivity(), SfHost {
    private lateinit var view: PxView<SfApp>
    private val audio = PxAudio(SfChip(), "SpaceFight")
    private lateinit var texts: Array<String>
    private lateinit var locale: Locale
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        locale = resources.configuration.locales[0]
        texts = Array(SfText.entries.size) { i ->
            val id = resources.getIdentifier("sf_" + SfText.entries[i].name.lowercase(Locale.ROOT), "string", packageName)
            if (id != 0) resources.getString(id) else SfText.entries[i].name
        }
        fun text(path: String) = SecureAssets.text(assets, path)
        val sheet = PxSheet(text("pixel/vaisseaux/spacefight_dessins.txt"))
        val ships = PxPack(text("pixel/vaisseaux/vaisseaux.txt")); val zones = PxPack(text("pixel/vaisseaux/vaisseaux_zones.txt"))
        val font = PxFont.load(assets)
        val progress = load()
        audioChanged(progress)
        view = PxView(this, "SpaceFight", PxFit.column(SfApp.W, 480))
        view.attach { _, height -> SfApp(SfArt(sheet, { name -> runCatching { SecureAssets.bytes(assets, "pixel/decors/nebuleuses/$name.bin") }.getOrNull() }, ships, zones,
            { runCatching { PxPack(text("pixel/vaisseaux/void.txt")) to PxPack(text("pixel/vaisseaux/void_zones.txt")) }.getOrNull() },
            { runCatching { PxPack(text("pixel/vaisseaux/voxels.txt")) to PxPack(text("pixel/vaisseaux/voxels_zones.txt")) }.getOrNull() }), font, this, progress, height) }
        setContentView(view)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = view.send { it.onBack() }
        })
    }

    override fun onResume() { super.onResume(); audio.start(); view.hostResume() }
    override fun onPause() { super.onPause(); view.hostPause(); audio.stop() }

    // ── SfHost : appelé depuis le fil du jeu ─────────────────────────────────────────────────

    override fun sfx(s: Sfx) = audio.chip.sfx(s)
    override fun music(track: Int) = audio.chip.music(track)
    override fun musicIntensity(level: Int) = audio.chip.intensity(level)

    override fun text(t: SfText, vararg args: Any): String {
        val template = texts[t.ordinal]
        return if (args.isEmpty() && '%' !in template) template else try { String.format(locale, template, *args) } catch (_: Exception) { template }
    }

    override fun audioChanged(p: SfProgress) { audio.chip.soundOn = p.sound; audio.chip.musicOn = p.music; audio.chip.classic = p.classic }

    override fun missionReward(index: Int, firstTime: Boolean): Int {
        val n = NeutrinoRewards.spaceFight(index, firstTime)
        NeutrinoRepository(this).addBalance(n)
        return n
    }

    override fun arcadeReward(zones: Int): Int {
        val n = NeutrinoRewards.spaceFightArcade(zones)
        if (n > 0) NeutrinoRepository(this).addBalance(n)
        return n
    }

    override fun exit() = runOnUiThread { finish() }

    override fun save(p: SfProgress) {
        prefs.edit().putInt("version", VERSION)
            .putString("rank", p.rank.joinToString(",")).putString("best", p.best.joinToString(",")).putString("mode_best", p.modeBest.joinToString(","))
            // Les deux clés lues par l'écran des statistiques et la synchronisation.
            .putInt("best_score", p.arcadeBest).putInt("best_wave", p.cleared)
            .putInt("crystals", p.crystals).putInt("skin", p.skin).putInt("owned", p.owned)
            .putInt("hull", p.hull).putInt("owned_hulls", p.ownedHulls.toInt()).putInt("owned_hulls_hi", (p.ownedHulls ushr 32).toInt()).putInt("fps", p.fps).putInt("sky", p.sky).putInt("style", p.style)
            .putInt("level", p.level).putBoolean("sound", p.sound).putBoolean("music", p.music).putBoolean("classic", p.classic).apply()
    }

    private fun load(): SfProgress {
        val p = SfProgress()
        // L'ancien jeu rangeait ses records au même endroit : ils ne valent rien pour celui-ci.
        if (prefs.getInt("version", 0) != VERSION) { prefs.edit().clear().putInt("version", VERSION).apply(); return p }
        fun ints(key: String, into: IntArray) = prefs.getString(key, "")!!.split(',').forEachIndexed { i, v -> if (i < into.size) into[i] = v.toIntOrNull() ?: 0 }
        ints("rank", p.rank); ints("best", p.best); ints("mode_best", p.modeBest)
        p.arcadeBest = prefs.getInt("best_score", 0)
        p.level = prefs.getInt("level", SfLevel.NORMAL.ordinal).coerceIn(0, SfLevel.entries.size - 1)
        p.crystals = prefs.getInt("crystals", 0); p.owned = prefs.getInt("owned", 1) or 1
        p.skin = prefs.getInt("skin", 0).coerceIn(0, SfArt.SKINS.size - 1)
        p.hull = prefs.getInt("hull", 0).coerceIn(0, SfArt.HULLS.size - 1); p.ownedHulls = (prefs.getInt("owned_hulls", 0).toLong() and 0xFFFFFFFFL) or (prefs.getInt("owned_hulls_hi", 0).toLong() shl 32) or SfProgress.GIFT_HULLS
        p.style = prefs.getInt("style", 0).coerceIn(0, 2)
        p.fps = prefs.getInt("fps", 0).coerceIn(0, 2); p.sky = prefs.getInt("sky", 0).coerceIn(0, 1)
        p.sound = prefs.getBoolean("sound", true); p.music = prefs.getBoolean("music", true); p.classic = prefs.getBoolean("classic", true)
        return p
    }

    private companion object { const val PREFS = "stars_war_save"; const val VERSION = 2 }
}
