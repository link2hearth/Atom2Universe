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
import kotlin.math.roundToInt

/** Pilote du coin pusher 3D : une machine, un pousseur, un tas ; physique Jolt. */
class CoinPusherActivity : ThemedActivity() {

    private lateinit var surface: CoinPusherSurface
    private lateinit var renderer: CoinPusherRenderer
    private lateinit var walletText: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("coin_pusher", Context.MODE_PRIVATE) }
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

        val pile = runCatching { assets.open("coinpusher/classic_pile.txt").bufferedReader().use { it.readText() } }
            .getOrNull()?.let(CpLevels::parsePile)?.takeIf { it.isNotEmpty() }
        val level = CpLevels.classic(pile = pile)
        renderer = CoinPusherRenderer(level, CoinPusherCamera(level))
        renderer.onWon = { types -> handler.post { wallet += types.size; showWallet() } }
        surface = CoinPusherSurface(this, renderer, level)
        surface.dropRequested = { _ ->
            // Appelé sur le thread UI.
            if (wallet > 0) { wallet--; showWallet(); true } else false
        }

        val root = FrameLayout(this)
        root.addView(surface, FrameLayout.LayoutParams(-1, -1))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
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
        }
        bar.addView(walletText)
        bar.addView(android.view.View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val recenter = ImageButton(this).apply {
            setImageResource(R.drawable.ic_ae_zoom_fit)
            setColorFilter(Color.WHITE)
            contentDescription = getString(R.string.coinpusher_recenter)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x8C0B1220.toInt()) }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener { renderer.camera.reset() }
        }
        bar.addView(recenter, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        setContentView(root)
        showWallet()
    }

    private fun showWallet() { walletText.text = getString(R.string.coinpusher_wallet, wallet) }

    override fun onResume() {
        super.onResume()
        surface.onResume()
        handler.postDelayed(refill, REFILL_MS)
    }

    override fun onPause() {
        handler.removeCallbacks(refill)
        surface.onPause()
        prefs.edit().putInt(KEY_WALLET, wallet).apply()
        super.onPause()
    }

    override fun onDestroy() {
        // Le thread GL est en pause (onPause l'attend) : on peut libérer le monde physique ici.
        renderer.release()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val KEY_WALLET = "wallet"
        private const val START_WALLET = 100
        private const val REFILL_CAP = 20
        private const val REFILL_MS = 6000L
    }
}
