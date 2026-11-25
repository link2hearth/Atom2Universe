package com.Atom2Universe.app.games.motocross

import android.content.Context
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.crypto.clicker.NeutrinoRepository
import com.Atom2Universe.app.crypto.clicker.NeutrinoRewards
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.util.enableImmersiveMode
import com.Atom2Universe.app.util.showGameRules

/** L'écran du motocross : la piste et ses boutons sont dans [MotocrossView], ici le bandeau. */
class MotocrossActivity : ThemedActivity() {

    private lateinit var gameView: MotocrossView
    private lateinit var trackPicker: Spinner
    private val trackLabels = ArrayList<String>()
    private var resumed = false
    private val prefs by lazy { getSharedPreferences("motocross_save", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        setContentView(R.layout.activity_motocross)
        // L'écran reste allumé pendant une course seulement (MotocrossView.keepScreenOn).

        gameView = findViewById(R.id.motocross_view)
        val tvRun = findViewById<TextView>(R.id.motocross_hud_run)

        // Le texte n'est réécrit que s'il change : un TextView relance la mise en page.
        var last: MotocrossView.Stats? = null
        gameView.onStats = { stats ->
            if (stats != last) {
                last = stats
                tvRun.text = if (stats.endless) {
                    val hearts = getString(R.string.motocross_life_on).repeat(stats.lives) +
                        getString(R.string.motocross_life_off).repeat(MotoEndless.LIVES - stats.lives)
                    getString(R.string.motocross_endless_summary, stats.meters, hearts)
                } else getString(R.string.motocross_run_summary, stats.tenths / 600, stats.tenths / 10 % 60, stats.tenths % 10, stats.faults)
            }
        }

        val neutrinos = NeutrinoRepository(this)
        gameView.onFinish = { index, seconds, faults ->
            val entry = MotoCatalog.tracks[index]
            val medal = MotoCatalog.medal(entry, seconds, faults)
            val before = prefs.getInt("medal_${entry.id}", 0)
            val tenths = (seconds * 10f).toInt()
            val bestTime = prefs.getInt("time_${entry.id}", Int.MAX_VALUE)
            prefs.edit().putInt("medal_${entry.id}", maxOf(before, medal)).putInt("time_${entry.id}", minOf(bestTime, tenths)).apply()
            neutrinos.addBalance(NeutrinoRewards.motocross(before == 0, medal - before))
            refreshLabels()
            medal
        }
        gameView.onEndlessOver = { index, meters ->
            val trial = index == MotoCatalog.TRIAL
            val key = bestKey(trial)
            val before = prefs.getInt(key, 0)
            if (meters > before) prefs.edit().putInt(key, meters).apply()
            neutrinos.addBalance(NeutrinoRewards.motocrossEndless(meters, trial))
            refreshLabels()
            before
        }
        gameView.onTrackChanged = { index -> trackPicker.setSelection(index, false) }

        // Le choix de la piste : un seul bouton, qui déroule la liste avec les médailles gagnées.
        refreshLabels()
        trackPicker = KitDropdown.create(this, KitPalette.from(this), trackLabels, { gameView.trackIndex }) { pick ->
            gameView.loadTrack(pick)
        }
        findViewById<FrameLayout>(R.id.motocross_track_slot).addView(trackPicker)

        findViewById<ImageButton>(R.id.motocross_btn_back).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.motocross_btn_restart).setOnClickListener { gameView.retry() }
        findViewById<ImageButton>(R.id.motocross_btn_restart).setOnLongClickListener { gameView.restartTrack(); true }
        // La fenêtre de règles prend le focus : le jeu se met en pause tout seul (voir onWindowFocusChanged).
        findViewById<ImageButton>(R.id.motocross_btn_info).setOnClickListener {
            showGameRules(R.string.motocross_title, R.string.motocross_rules)
        }
    }

    /** « Les Collines ★★☆ » : le nom de chaque piste suivi de ses médailles. */
    private fun refreshLabels() {
        val on = getString(R.string.motocross_medal_on)
        val off = getString(R.string.motocross_medal_off)
        trackLabels.clear()
        for (entry in MotoCatalog.tracks) {
            val medal = prefs.getInt("medal_${entry.id}", 0)
            trackLabels.add(getString(R.string.motocross_track_label, getString(entry.nameRes), on.repeat(medal) + off.repeat(3 - medal)))
        }
        // Les deux courses sans fin, avec leur record.
        for (trial in listOf(false, true)) {
            val best = prefs.getInt(bestKey(trial), 0)
            val name = getString(if (trial) R.string.motocross_track_trial else R.string.motocross_track_endless)
            trackLabels.add(getString(R.string.motocross_track_label, name, if (best > 0) getString(R.string.motocross_meters, best) else ""))
        }
        if (::trackPicker.isInitialized) (trackPicker.adapter as? ArrayAdapter<*>)?.notifyDataSetChanged()
    }

    private fun bestKey(trial: Boolean) = if (trial) "trial_best" else "endless_best"

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (::gameView.isInitialized) {
            if (hasFocus && resumed) gameView.resume() else gameView.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        gameView.resume()
    }

    override fun onPause() {
        resumed = false
        super.onPause()
        gameView.pause()
    }
}
