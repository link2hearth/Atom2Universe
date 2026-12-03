package com.Atom2Universe.app.games.coinpusher

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.util.enableImmersiveMode
import java.io.File
import kotlin.math.roundToInt

/** Pilote du coin pusher 3D : une machine, un pousseur, un tas ; physique Jolt. */
class CoinPusherActivity : ThemedActivity() {

    private lateinit var surface: CoinPusherSurface
    private lateinit var renderer: CoinPusherRenderer
    private lateinit var sim: CoinPusherSim
    private lateinit var walletText: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private var wallet = START_WALLET

    // Porte-monnaie presque vide : une pièce revient de temps en temps.
    private val refill = object : Runnable {
        override fun run() {
            if (wallet < REFILL_CAP) { wallet++; showWallet() }
            handler.postDelayed(this, REFILL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        wallet = prefs.getInt(KEY_WALLET, START_WALLET)

        // Machine choisie au menu (sinon la dernière jouée), retenue pour le menu.
        val machine = CpMachine.from(intent.getStringExtra(EXTRA_MACHINE) ?: prefs.getString(KEY_MACHINE, null))
        prefs.edit().putString(KEY_MACHINE, machine.id).apply()
        val level = CpLevels.build(machine)
        // La physique tourne sur son propre fil ; le dessin lit son dernier état.
        sim = CoinPusherSim(level, File(filesDir, "coinpusher/tas_${machine.id}.bin"),
            pileAsset = { runCatching { assets.open("coinpusher/tas_${machine.id}.bin") }.getOrNull() })
        // Une pièce gagnée = 1, un jeton CHIP_VALUE ; un gros objet rapporte sa valeur.
        sim.onWon = { types ->
            val gain = types.sumOf { t ->
                when {
                    t >= CpItemKind.WON_TYPE_BASE -> CpItemKind.of(t - CpItemKind.WON_TYPE_BASE).value
                    CoinDims.isChip(t) -> CoinDims.chipValue(t)
                    else -> 1
                }
            }
            handler.post { wallet += gain; showWallet() }
        }
        // Machine à sous : une pièce qui sort de la planche par la fente bonus lance les rouleaux ; les gains pleuvent.
        val slot = level.slot
        val reels = slot?.let {
            CoinPusherReels { prize ->
                sim.queueRain(prize.coins, prize.chips)
                if (prize.goldBar) sim.queueItem(CpItemKind.GOLD_BAR)
            }
        }
        renderer = CoinPusherRenderer(level, CoinPusherCamera(level), sim, reels)
        if (slot != null && reels != null) {
            sim.onBoardExit = { xs ->
                val now = CpClock.now()
                val gx = slot.gateX(now)
                for (x in xs) if (kotlin.math.abs(x - gx) < slot.gateHalf) { reels.addSpin(); renderer.gateHitAt = now }
            }
        }
        sim.start()
        surface = CoinPusherSurface(this, renderer, level)
        surface.dropRequested = { x ->
            // Appelé sur le thread UI.
            if (wallet > 0) { wallet--; showWallet(); sim.queueDrop(x) }
        }

        val root = FrameLayout(this)
        root.addView(surface, FrameLayout.LayoutParams(-1, -1))

        // Bannière posée sur la 3D : retour au menu, porte-monnaie, recentrer la vue.
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xA0060A12.toInt(), 0x00060A12))
        }
        bar.addView(roundIcon(R.drawable.ic_arrow_back_24, R.string.coinpusher_back) { finish() },
            LinearLayout.LayoutParams(dp(48), dp(48)))
        walletText = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (resources.configuration.smallestScreenWidthDp >= 600) 24f else 19f)
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setShadowLayer(dp(3).toFloat(), 0f, dp(1).toFloat(), 0xC0000000.toInt())
            compoundDrawablePadding = dp(8)
            val coin = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(0xFFFFE08A.toInt(), 0xFFD9962B.toInt())
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dp(14).toFloat()
                setStroke(dp(2), 0xFF9A6614.toInt())
                setSize(dp(26), dp(26))
            }
            setCompoundDrawablesRelativeWithIntrinsicBounds(coin, null, null, null)
            background = GradientDrawable().apply { setColor(0x8C0B1220.toInt()); cornerRadius = dp(20).toFloat() }
            setPadding(dp(12), dp(6), dp(16), dp(6))
            // Appui long sur le porte-monnaie : +1 000 pièces (pour tester).
            setOnLongClickListener { wallet += 1000; showWallet(); true }
        }
        bar.addView(android.view.View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(walletText)
        bar.addView(roundIcon(R.drawable.ic_ae_zoom_fit, R.string.coinpusher_recenter) { renderer.camera.reset() },
            LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(8) })
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        setContentView(root)
        showWallet()
    }

    private fun roundIcon(icon: Int, label: Int, action: () -> Unit) = ImageButton(this).apply {
        setImageResource(icon)
        setColorFilter(Color.WHITE)
        contentDescription = getString(label)
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x8C0B1220.toInt()) }
        setPadding(dp(11), dp(11), dp(11), dp(11))
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        setOnClickListener { action() }
    }

    private fun showWallet() { walletText.text = getString(R.string.coinpusher_wallet, wallet) }

    override fun onResume() {
        super.onResume()
        surface.onResume()
        sim.resume()
        handler.postDelayed(refill, REFILL_MS)
    }

    override fun onPause() {
        handler.removeCallbacks(refill)
        surface.onPause()
        sim.pause()
        prefs.edit().putInt(KEY_WALLET, wallet).apply()
        super.onPause()
    }

    override fun onDestroy() {
        // Arrête le fil physique et libère le monde (le thread GL est en pause : onPause l'attend).
        sim.stop()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    companion object {
        const val PREFS = "coin_pusher"
        const val EXTRA_MACHINE = "machine"
        const val KEY_WALLET = "wallet"
        const val KEY_MACHINE = "machine"
        const val START_WALLET = 100
        private const val REFILL_CAP = 20
        private const val REFILL_MS = 6000L
    }
}
