package com.Atom2Universe.app.games.cosmorun

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.R
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.crypto.clicker.NeutrinoRepository
import com.Atom2Universe.app.crypto.clicker.NeutrinoRewards
import com.Atom2Universe.app.games.cosmorun.render.CosmoModels
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.util.ImmersiveAlertDialogBuilder
import com.Atom2Universe.app.util.enableImmersiveMode
import com.Atom2Universe.app.util.showGameRules
import kotlin.math.ceil

/** L'écran de Cosmo Run : le menu (hangar), la course, la pause et le bilan, posés sur la scène 3D. */
class CosmoRunActivity : ThemedActivity(), CosmoRunStage.Listener {
    private lateinit var root: FrameLayout
    private lateinit var surface: CosmoRunSurface
    private lateinit var hud: FrameLayout
    private lateinit var overlay: FrameLayout
    private lateinit var scoreText: TextView
    private lateinit var atomsText: TextView
    private lateinit var countdownText: TextView
    private lateinit var banner: TextView
    private lateinit var powerBars: PowerBars
    private val prefs by lazy { getSharedPreferences("cosmo_run_save", MODE_PRIVATE) }
    private val palette by lazy { KitPalette.from(this) }
    private var panel = Panel.HANGAR
    private var settled = true
    private var lastReward = 0
    private var newRecord = false
    private var lastHud = CosmoHud(0, 0, 0f, FloatArray(5), false, 0f)
    private var selectedSuit = 0
    /** Combinaison montrée dans le hangar : la sienne, ou une autre qu'on regarde avant de l'acheter. */
    private var shownSuit = 0
    private var owned = 1
    private var wallet = 0
    private var bestScore = 0
    private var bestDistance = 0f
    private val hideBanner = Runnable { banner.visibility = View.GONE }
    private enum class Panel { HANGAR, SHOP, RUN, PAUSE, RESULTS }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cosmo_run)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        root = findViewById(R.id.cosmo_root)
        surface = findViewById(R.id.cosmo_run_view)
        // Le jeu a été refait : les records de l'ancien ne se comparent plus.
        if (prefs.getInt("version", 0) < SAVE_VERSION) prefs.edit { clear(); putInt("version", SAVE_VERSION) }
        bestScore = prefs.getInt("best_score", 0)
        bestDistance = prefs.getFloat("best_distance", 0f)
        wallet = prefs.getInt("atoms", 0)
        owned = prefs.getInt("suits_owned", 1) or 1
        selectedSuit = prefs.getInt("suit", 0).coerceIn(0, SUIT_NAMES.size - 1)
        if (owned and (1 shl selectedSuit) == 0) selectedSuit = 0
        shownSuit = selectedSuit
        surface.suit = selectedSuit
        surface.setBest(bestDistance, bestScore)
        surface.feedbackEnabled = prefs.getBoolean("haptics", true)
        surface.sfx.enabled = prefs.getBoolean("sound", true)
        surface.listener = this
        buildInterface()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (panel) {
                    Panel.RUN -> showPanel(Panel.PAUSE)
                    Panel.PAUSE -> showPanel(Panel.RUN)
                    Panel.RESULTS, Panel.SHOP -> showPanel(Panel.HANGAR)
                    Panel.HANGAR -> finish()
                }
            }
        })
        showPanel(Panel.HANGAR)
    }

    // ── Petits outils d'interface ────────────────────────────────────────────────────────────────

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    /** Les textes grandissent sur tablette. */
    private val large get() = resources.configuration.smallestScreenWidthDp >= 600
    private fun sp(value: Float) = if (large) value * 1.3f else value

    /** Texte posé directement sur la scène : blanc, avec une ombre pour rester lisible sur le ciel. */
    private fun sceneLabel(size: Float, bold: Boolean = true) = TextView(this).apply {
        textSize = sp(size); setTextColor(Color.WHITE)
        if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setShadowLayer(dp(3).toFloat(), 0f, dp(1).toFloat(), 0xB0101838.toInt())
    }
    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = sp(size); setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private fun rounded(color: Int, radius: Float = 22f, stroke: Int = Color.TRANSPARENT) = GradientDrawable().apply {
        setColor(color); cornerRadius = AppearanceStyle.corner(this@CosmoRunActivity, radius); setStroke(dp(1), stroke)
    }
    private fun button(text: String, primary: Boolean = false, action: () -> Unit) = Button(this).apply {
        this.text = text; isAllCaps = false; textSize = sp(16f)
        minHeight = dp(48); minimumHeight = dp(48); minWidth = dp(96); minimumWidth = dp(96)
        setTextColor(if (primary) palette.onAccent else palette.text)
        background = rounded(if (primary) palette.accent else palette.raised, 24f, if (primary) Color.TRANSPARENT else palette.outline)
        stateListAnimator = null
        setPadding(dp(22), dp(10), dp(22), dp(10))
        setOnClickListener { action() }
    }
    /** Icône ronde posée sur la scène. */
    private fun iconButton(icon: Int, description: Int, action: () -> Unit) = ImageButton(this).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(Color.WHITE)
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x66101838) }
        setPadding(dp(11), dp(11), dp(11), dp(11))
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        contentDescription = getString(description)
        setOnClickListener { action() }
    }
    private fun row(vararg views: View?) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        views.filterNotNull().forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) leftMargin = dp(10) })
        }
    }
    private fun spacer() = View(this)

    private fun buildInterface() {
        hud = FrameLayout(this)
        val scores = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scoreText = sceneLabel(30f)
        atomsText = sceneLabel(17f).withAtom()
        powerBars = PowerBars(this, getString(R.string.cosmo_double_mark))
        scores.addView(scoreText); scores.addView(atomsText)
        scores.addView(powerBars, LinearLayout.LayoutParams(dp(if (large) 150 else 116), -2).apply { topMargin = dp(8) })
        hud.addView(scores, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
        hud.addView(iconButton(R.drawable.ic_pause, R.string.cosmo_pause_title) { showPanel(Panel.PAUSE) },
            FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END))
        banner = sceneLabel(22f).apply { gravity = Gravity.CENTER; visibility = View.GONE }
        hud.addView(banner, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(72) })
        countdownText = sceneLabel(96f).apply { gravity = Gravity.CENTER }
        hud.addView(countdownText, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        root.addView(hud, FrameLayout.LayoutParams(-1, -1))
        overlay = FrameLayout(this)
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        hud.setPadding(dp(16), dp(12), dp(16), dp(12))
        overlay.setPadding(dp(16), dp(12), dp(16), dp(16))
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.systemBars())
            hud.setPadding(dp(16) + safe.left, dp(12) + safe.top, dp(16) + safe.right, dp(12) + safe.bottom)
            overlay.setPadding(dp(16) + safe.left, dp(12) + safe.top, dp(16) + safe.right, dp(16) + safe.bottom)
            insets
        }
    }

    // ── Messages de la scène ─────────────────────────────────────────────────────────────────────

    override fun onHud(hud: CosmoHud) {
        lastHud = hud
        if (panel != Panel.RUN) return
        scoreText.text = getString(R.string.cosmo_number, hud.score)
        atomsText.text = getString(R.string.cosmo_number, hud.atoms)
        powerBars.show(hud.powers, hud.shield)
        countdownText.text = if (hud.countdown > 0f) getString(R.string.cosmo_number, ceil(hud.countdown).toInt()) else ""
    }

    override fun onGameOver(hud: CosmoHud) {
        lastHud = hud
        if (panel == Panel.RUN) { settleRun(); showPanel(Panel.RESULTS) }
    }

    override fun onRecord() {
        if (panel != Panel.RUN) return
        banner.text = getString(R.string.cosmo_new_record)
        banner.visibility = View.VISIBLE
        banner.removeCallbacks(hideBanner); banner.postDelayed(hideBanner, 2400L)
    }

    override fun onHaptic(strength: Int) = Unit

    // ── Panneaux ─────────────────────────────────────────────────────────────────────────────────

    private fun showPanel(next: Panel) {
        val previous = panel
        panel = next
        when (next) {
            Panel.HANGAR -> { shownSuit = selectedSuit; surface.suit = selectedSuit; surface.showHangar() }
            Panel.RUN -> if (previous == Panel.PAUSE) surface.setPaused(false)
            Panel.PAUSE -> surface.setPaused(true)
            Panel.RESULTS, Panel.SHOP -> Unit
        }
        surface.setShop(next == Panel.SHOP)
        hud.visibility = if (next == Panel.RUN) View.VISIBLE else View.GONE
        overlay.removeAllViews()
        overlay.isClickable = next != Panel.RUN
        overlay.setBackgroundColor(if (next == Panel.PAUSE || next == Panel.RESULTS) 0x55101838 else Color.TRANSPARENT)
        when (next) {
            Panel.HANGAR -> buildHangar()
            Panel.SHOP -> buildShop()
            Panel.PAUSE -> buildPause()
            Panel.RESULTS -> buildResults()
            Panel.RUN -> { banner.visibility = View.GONE; onHud(lastHud); surface.requestFocus() }
        }
    }

    private fun atomDot(size: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL; setColor(0xFFFFD23F.toInt()); setStroke(dp(2), 0xFF7CF3FF.toInt())
        setSize(dp(size), dp(size))
    }
    private fun TextView.withAtom(size: Int = 16) = apply {
        setCompoundDrawablesRelativeWithIntrinsicBounds(atomDot(if (large) size + 4 else size), null, null, null)
        compoundDrawablePadding = dp(8)
    }

    /** Le menu : retour en haut à gauche, titre au centre, et en bas la boutique puis le gros bouton Jouer. */
    private fun buildHangar() {
        overlay.addView(iconButton(R.drawable.ic_arrow_back_24, R.string.cosmo_back) { finish() },
            FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.START))
        overlay.addView(row(
            iconButton(R.drawable.ic_settings_24, R.string.cosmo_options) { showOptions() },
            iconButton(R.drawable.ic_info, R.string.kit_rules) { showGameRules(R.string.cosmo_run_hub_title, R.string.cosmo_run_rules) }),
            FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        titles.addView(sceneLabel(40f).apply { text = getString(R.string.cosmo_run_title) })
        if (bestDistance > 0f) titles.addView(sceneLabel(16f).apply { text = getString(R.string.cosmo_best_distance, bestDistance.toInt()) })
        overlay.addView(titles, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(64) })

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        bottom.addView(button(getString(R.string.cosmo_shop_wallet, wallet)) { showPanel(Panel.SHOP) }.withAtom(),
            LinearLayout.LayoutParams(-2, -2))
        bottom.addView(button(getString(R.string.cosmo_play), primary = true) { startRun() }.apply {
            textSize = sp(22f); setPadding(dp(60), dp(12), dp(60), dp(12))
        }, LinearLayout.LayoutParams(-2, dp(if (large) 76 else 62)).apply { topMargin = dp(16) })
        overlay.addView(bottom, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(30) })
    }

    /** La boutique : les combinaisons en tuiles. Toucher une tuile la montre sur le personnage. */
    private fun buildShop() {
        val card = card()
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(label(getString(R.string.cosmo_shop), 24f, palette.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(label(getString(R.string.cosmo_number, wallet), 18f, palette.text, true).withAtom())
        card.addView(head)
        for (r in 0 until 2) {
            val line = LinearLayout(this)
            for (c in 0 until 3) line.addView(suitTile(r * 3 + c), LinearLayout.LayoutParams(0, -2, 1f).apply { if (c > 0) leftMargin = dp(8) })
            card.line(line, if (r == 0) 14 else 8)
        }
        val mine = owned and (1 shl shownSuit) != 0
        val price = SUIT_PRICES[shownSuit]
        val close = button(getString(R.string.cosmo_close)) { showPanel(Panel.HANGAR) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(close, LinearLayout.LayoutParams(-2, -2))
        bar.addView(spacer(), LinearLayout.LayoutParams(0, 1, 1f))
        if (!mine) bar.addView(button(getString(R.string.cosmo_shop_buy, price), primary = wallet >= price) {
            if (wallet >= price) {
                wallet -= price; owned = owned or (1 shl shownSuit); selectedSuit = shownSuit
                save(); showPanel(Panel.SHOP)
            }
        }.withAtom(), LinearLayout.LayoutParams(-2, -2))
        card.line(bar, 18)
        val width = minOf(resources.displayMetrics.widthPixels - dp(32), dp(if (large) 560 else 400))
        overlay.addView(card, FrameLayout.LayoutParams(width, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(18) })
    }

    private fun suitTile(index: Int): View {
        val suit = CosmoModels.SUITS[index]
        val mine = owned and (1 shl index) != 0
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(6), dp(12), dp(6), dp(10))
            background = GradientDrawable().apply {
                setColor(palette.raised); cornerRadius = AppearanceStyle.corner(this@CosmoRunActivity, 18f)
                setStroke(dp(if (index == shownSuit) 3 else 1), if (index == shownSuit) palette.accent else palette.outline)
            }
            isClickable = true
            setOnClickListener {
                shownSuit = index; surface.suit = index
                if (mine) { selectedSuit = index; save() }
                showPanel(Panel.SHOP)
            }
        }
        val swatch = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(suit.body or 0xFF000000.toInt()); setStroke(dp(7), suit.accent or 0xFF000000.toInt())
            }
        }
        val size = dp(if (large) 60 else 46)
        tile.addView(swatch, LinearLayout.LayoutParams(size, size))
        tile.addView(label(getString(SUIT_NAMES[index]), 14f, palette.text, true).apply { gravity = Gravity.CENTER; maxLines = 1 },
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        val status = when {
            index == selectedSuit -> label(getString(R.string.cosmo_suit_worn), 12f, palette.ink, true)
            mine -> label("", 12f, palette.secondary)
            else -> label(getString(R.string.cosmo_number, SUIT_PRICES[index]), 13f,
                if (wallet >= SUIT_PRICES[index]) palette.text else palette.tertiary, true).withAtom(12)
        }
        tile.addView(status, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) })
        return tile
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(palette.surface, 26f, palette.outline)
        setPadding(dp(26), dp(22), dp(26), dp(20))
    }
    private fun LinearLayout.line(view: View, margin: Int = 8) = addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(margin) })
    private fun showCard(card: View) {
        val width = minOf(resources.displayMetrics.widthPixels - dp(40), dp(if (large) 460 else 360))
        overlay.addView(card, FrameLayout.LayoutParams(width, -2, Gravity.CENTER))
    }
    private fun buttons(left: Button, right: Button) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(left, LinearLayout.LayoutParams(-2, -2))
        addView(spacer(), LinearLayout.LayoutParams(0, 1, 1f))
        addView(right, LinearLayout.LayoutParams(-2, -2))
    }

    private fun buildPause() {
        val card = card()
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(label(getString(R.string.cosmo_pause_title), 26f, palette.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_settings_24); imageTintList = ColorStateList.valueOf(palette.secondary)
            background = null; contentDescription = getString(R.string.cosmo_options)
            setOnClickListener { showOptions() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        card.addView(head)
        card.line(label(getString(R.string.cosmo_results_stats, lastHud.distance.toInt(), lastHud.atoms), 15f, palette.secondary), 6)
        card.line(buttons(button(getString(R.string.cosmo_finish)) { settleRun(); showPanel(Panel.RESULTS) },
            button(getString(R.string.cosmo_resume), primary = true) { showPanel(Panel.RUN) }), 22)
        showCard(card)
    }

    private fun buildResults() {
        val card = card()
        if (newRecord) card.addView(label(getString(R.string.cosmo_new_record), 15f, palette.ink, true))
        card.line(label(getString(R.string.cosmo_number, lastHud.score), 44f, palette.text, true), 2)
        card.line(label(getString(R.string.cosmo_results_stats, lastHud.distance.toInt(), lastHud.atoms), 16f, palette.text), 4)
        if (lastReward > 0) card.line(label(getString(R.string.cosmo_results_neutrinos, lastReward), 15f, palette.ink, true), 6)
        card.line(label(getString(R.string.cosmo_results_best, bestScore), 14f, palette.secondary), 10)
        card.line(buttons(button(getString(R.string.cosmo_menu)) { showPanel(Panel.HANGAR) },
            button(getString(R.string.cosmo_again), primary = true) { startRun() }), 22)
        showCard(card)
    }

    // ── Course ───────────────────────────────────────────────────────────────────────────────────

    private fun startRun() {
        settled = false; lastReward = 0; newRecord = false
        lastHud = CosmoHud(0, 0, 0f, FloatArray(5), false, 0f)
        surface.setBest(bestDistance, bestScore)
        showPanel(Panel.RUN)
        surface.startGame()
    }

    /** Fin de course : atomes au porte-monnaie, record, neutrinos. Une seule fois par course. */
    private fun settleRun() {
        if (settled) return
        settled = true
        wallet += lastHud.atoms
        newRecord = lastHud.score > bestScore && bestScore > 0
        bestScore = maxOf(bestScore, lastHud.score)
        bestDistance = maxOf(bestDistance, lastHud.distance)
        lastReward = NeutrinoRewards.perDistance(lastHud.distance)
        if (lastReward > 0) NeutrinoRepository(this).addBalance(lastReward)
        save()
    }

    private fun save() {
        prefs.edit {
            putInt("version", SAVE_VERSION)
            putInt("best_score", bestScore); putFloat("best_distance", bestDistance)
            putInt("atoms", wallet); putInt("suits_owned", owned); putInt("suit", selectedSuit)
        }
    }

    private fun showOptions() {
        ImmersiveAlertDialogBuilder(this)
            .setTitle(R.string.cosmo_options)
            .setPositiveButton(R.string.cosmo_close, null)
            .setNeutralButton(if (surface.feedbackEnabled) R.string.cosmo_haptics_off else R.string.cosmo_haptics_on) { _, _ ->
                surface.feedbackEnabled = !surface.feedbackEnabled
                prefs.edit { putBoolean("haptics", surface.feedbackEnabled) }
            }
            .setNegativeButton(if (surface.sfx.enabled) R.string.cosmo_sound_off else R.string.cosmo_sound_on) { _, _ ->
                surface.sfx.enabled = !surface.sfx.enabled
                prefs.edit { putBoolean("sound", surface.sfx.enabled) }
            }.show()
    }

    override fun onResume() { super.onResume(); surface.hostResume() }
    override fun onPause() {
        if (panel == Panel.RUN) showPanel(Panel.PAUSE)
        save(); surface.hostPause(); super.onPause()
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (panel == Panel.RUN) showPanel(Panel.PAUSE) else showPanel(panel)
    }

    /** Les bonus en cours : une pastille de la couleur du bonus et une jauge qui se vide. */
    private class PowerBars(context: Context, private val doubleMark: String) : View(context) {
        private val powers = FloatArray(5)
        private var shield = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private val rect = RectF()
        private val density = resources.displayMetrics.density
        private val rowHeight = 26f * density

        fun show(values: FloatArray, shieldOn: Boolean) {
            var changed = shield != shieldOn
            for (i in powers.indices) { if (powers[i] != values[i]) changed = true; powers[i] = values[i] }
            shield = shieldOn
            if (changed) { requestLayout(); invalidate() }
        }

        private fun rows() = powers.count { it > 0f } + if (shield) 1 else 0

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (rows() * rowHeight).toInt())

        override fun onDraw(canvas: Canvas) {
            var y = 0f
            for (i in 0 until 5) {
                val value = if (i == 4) (if (shield) 1f else 0f) else powers[i]
                if (value <= 0f) continue
                val color = CosmoRunStage.POWER_COLORS[i] or 0xFF000000.toInt()
                val r = rowHeight * .42f; val cx = r; val cy = y + rowHeight / 2f
                paint.style = Paint.Style.FILL; paint.color = 0x80101838.toInt()
                rect.set(r, cy - r * .42f, width.toFloat(), cy + r * .42f); canvas.drawRoundRect(rect, r, r, paint)
                paint.color = color
                rect.right = r + (width - r) * value.coerceIn(0f, 1f); canvas.drawRoundRect(rect, r, r, paint)
                canvas.drawCircle(cx, cy, r, paint)
                glyph(canvas, i, cx, cy, r * .56f)
                y += rowHeight
            }
        }

        /** Un signe blanc par bonus : aimant, flamme, botte, double, bouclier. */
        private fun glyph(canvas: Canvas, kind: Int, cx: Float, cy: Float, s: Float) {
            paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeWidth = s * .42f
            paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
            path.rewind()
            when (kind) {
                0 -> { rect.set(cx - s * .7f, cy - s * .8f, cx + s * .7f, cy + s * .6f); path.addArc(rect, 180f, 180f)
                    path.moveTo(cx - s * .7f, cy - s * .1f); path.lineTo(cx - s * .7f, cy + s * .8f)
                    path.moveTo(cx + s * .7f, cy - s * .1f); path.lineTo(cx + s * .7f, cy + s * .8f) }
                1 -> { path.moveTo(cx - s * .6f, cy - s * .7f); path.lineTo(cx + s * .6f, cy - s * .7f); path.lineTo(cx, cy + s * .9f); path.close() }
                2 -> { path.moveTo(cx - s * .4f, cy - s * .9f); path.lineTo(cx - s * .4f, cy + s * .6f); path.lineTo(cx + s * .8f, cy + s * .6f) }
                3 -> {
                    paint.style = Paint.Style.FILL; paint.textAlign = Paint.Align.CENTER; paint.textSize = s * 1.7f
                    paint.typeface = Typeface.DEFAULT_BOLD
                    canvas.drawText(doubleMark, cx, cy + s * .6f, paint)
                    return
                }
                else -> path.addCircle(cx, cy, s * .75f, Path.Direction.CW)
            }
            canvas.drawPath(path, paint)
        }
    }

    private companion object {
        const val SAVE_VERSION = 3
        val SUIT_NAMES = intArrayOf(R.string.cosmo_suit_orbit, R.string.cosmo_suit_solar, R.string.cosmo_suit_void,
            R.string.cosmo_suit_mint, R.string.cosmo_suit_berry, R.string.cosmo_suit_midnight)
        val SUIT_PRICES = intArrayOf(0, 300, 700, 1200, 2000, 3500)
    }
}
