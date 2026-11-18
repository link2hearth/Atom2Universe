package com.Atom2Universe.app.games.bulles

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.Atom2Universe.app.AppearanceStyle
import com.Atom2Universe.app.R
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.crypto.clicker.NeutrinoRepository
import com.Atom2Universe.app.crypto.clicker.NeutrinoRewards
import com.Atom2Universe.app.games.kit.KitDropdown
import com.Atom2Universe.app.games.kit.KitPalette
import com.Atom2Universe.app.util.FitRow
import com.Atom2Universe.app.util.ImmersiveBottomSheetDialog
import com.Atom2Universe.app.util.Landscape
import com.Atom2Universe.app.util.enableImmersiveMode
import com.Atom2Universe.app.util.showGameRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Les bulles à viser. Deux façons de jouer, choisies par un seul bouton déroulant :
 * - **Aventure** : des niveaux faits main, chacun avec un but et un stock de bulles ; les étoiles
 *   récompensent les tirs économisés. Ni vies ni attente : on rejoue tout de suite. Après le
 *   dernier, l'aventure continue sans fin : [BullesGenerator] fabrique chaque niveau d'après son
 *   numéro, en arrière-plan, et son réglage est gardé dans les préférences `bulles_levels`.
 * - **Arcade** : sans fin, le plateau descend, on joue pour le score.
 *
 * L'écran est construit en code ; quand la tablette tourne, les mêmes vues sont redisposées et
 * la partie continue.
 */
class BullesActivity : ThemedActivity() {

    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }
    /** Les réglages des niveaux fabriqués, à part de la progression (ils se refont à l'identique). */
    private val made by lazy { getSharedPreferences(PREFS_MADE, MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var palette: KitPalette
    private val sound by lazy { BullesSound(this) }

    private lateinit var board: BullesView
    private lateinit var band: View
    private lateinit var modeSpinner: Spinner
    private lateinit var levelButton: TextView
    private lateinit var goalText: TextView
    private lateinit var scoreText: TextView
    private lateinit var bestText: TextView
    private lateinit var stars: BullesStars
    private lateinit var soundButton: ImageButton
    private lateinit var endCard: LinearLayout
    private lateinit var frame: FrameLayout
    private lateinit var loading: ProgressBar

    /** 0 = aventure, 1 = arcade. */
    private var mode = 0
    private var levelNumber = 1
    private lateinit var game: BullesGame
    /** Le niveau sans fin en cours de fabrication pour être joué, et celui préparé d'avance. */
    private var makeJob: Job? = null
    private var prepareJob: Job? = null
    private var preparing = 0
    /** Arcade : neutrinos déjà versés pour la partie en cours, et record à battre à son début. */
    private var arcadePaid = 0
    private var arcadeBestBefore = 0

    private val big get() = resources.configuration.smallestScreenWidthDp >= 600
    private fun dp(value: Float) = (value * resources.displayMetrics.density + .5f).toInt()
    private fun sp(value: Float) = if (big) value * 1.25f else value

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        palette = KitPalette.from(this)
        enableImmersiveMode()
        sound.muted = prefs.getBoolean(KEY_MUTED, false)

        mode = prefs.getInt(KEY_MODE, 0).coerceIn(0, 1)
        levelNumber = prefs.getInt(KEY_LEVEL, 1).coerceAtLeast(1)
        if (!playable(levelNumber)) levelNumber = 1

        board = BullesView(this, palette).also {
            it.sound = sound
            it.onChanged = { refresh() }
            it.onFinished = { onFinished() }
        }
        buildViews()
        arrange()
        start()
    }

    override fun onStart() {
        super.onStart()
        sound.start()
    }

    override fun onStop() {
        settleArcade()
        sound.release()
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        arrange()
    }

    // ── Les vues ─────────────────────────────────────────────────────────────

    private fun label(size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(size))
        setTextColor(color)
        maxLines = 1
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun icon(drawable: Int, description: Int, tint: Int, onClick: () -> Unit) = ImageButton(this).apply {
        setImageResource(drawable)
        imageTintList = ColorStateList.valueOf(tint)
        contentDescription = getString(description)
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
        setBackgroundResource(ripple.resourceId)
        setOnClickListener { onClick() }
    }

    private fun chip(color: Int) = GradientDrawable().apply {
        cornerRadius = AppearanceStyle.corner(this@BullesActivity, 16f)
        setColor(color)
        setStroke(dp(1f), palette.outline)
    }

    /** Un bouton à sa largeur naturelle ; [main] = l'action attendue, en couleur du thème. */
    private fun button(textRes: Int, main: Boolean, onClick: () -> Unit) = TextView(this).apply {
        setText(textRes)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(16f))
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(if (main) palette.onAccent else palette.text)
        background = chip(if (main) palette.accent else palette.raised)
        setPadding(dp(20f), dp(10f), dp(20f), dp(10f))
        setOnClickListener { onClick() }
    }

    private fun buildViews() {
        // La bande du haut : retour, titre, puis les actions en icônes.
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
        }
        val side = dp(44f)
        row.addView(icon(R.drawable.ic_app_back, R.string.bulles_back, palette.secondary) { finish() }, side, side)
        row.addView(label(18f, palette.text).apply { setText(R.string.bulles_title); setPadding(dp(8f), 0, 0, 0) })
        row.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f))
        row.addView(icon(R.drawable.ic_restart, R.string.bulles_restart, palette.text) { start() }, side, side)
        soundButton = icon(R.drawable.ic_volume_up_24, R.string.bulles_sound, palette.text) {
            sound.muted = !sound.muted
            prefs.edit { putBoolean(KEY_MUTED, sound.muted) }
            showSound()
        }
        row.addView(soundButton, side, side)
        row.addView(icon(R.drawable.ic_info, R.string.kit_rules, palette.accent) {
            showGameRules(R.string.bulles_title, R.string.bulles_rules)
        }, side, side)
        band = FitRow(this).apply { addView(row, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
        showSound()

        modeSpinner = KitDropdown.create(this, palette,
            listOf(getString(R.string.bulles_mode_adventure), getString(R.string.bulles_mode_arcade)), { mode }) { pick ->
            settleArcade()
            mode = pick
            prefs.edit { putInt(KEY_MODE, mode) }
            start()
        }
        levelButton = label(14f, palette.text).apply {
            // Même taille que le bouton déroulant voisin, qui ne grossit pas sur tablette.
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = chip(palette.raised)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
            setOnClickListener { showLevelPicker() }
        }
        goalText = label(16f, palette.text, bold = true)
        scoreText = label(15f, palette.secondary)
        bestText = label(15f, palette.accent)
        stars = BullesStars(this, dp(if (big) 26f else 20f), palette.gridLine)
        endCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            isClickable = true
            setPadding(dp(24f), dp(18f), dp(24f), dp(18f))
            background = GradientDrawable().apply {
                cornerRadius = AppearanceStyle.corner(this@BullesActivity, 20f)
                setColor(palette.surface)
                setStroke(dp(1.5f), palette.gridBold)
            }
            elevation = dp(8f).toFloat()
        }
        frame = FrameLayout(this)
        frame.addView(board, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        frame.addView(endCard, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        loading = ProgressBar(this).apply {
            visibility = View.GONE
            indeterminateTintList = ColorStateList.valueOf(palette.accent)
        }
        frame.addView(loading, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun showSound() {
        soundButton.setImageResource(if (sound.muted) R.drawable.ic_volume_off else R.drawable.ic_volume_up_24)
        soundButton.alpha = if (sound.muted) 0.55f else 1f
    }

    /**
     * Debout : la bande, les réglages, les compteurs, puis le plateau. Couché : le plateau au
     * milieu, les réglages à gauche et les compteurs à droite.
     */
    private fun arrange() {
        for (view in listOf(band, modeSpinner, levelButton, goalText, scoreText, bestText, stars, frame)) Landscape.detach(view)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }
        root.addView(band, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, wrap))
        val chipHeight = dp(40f)
        if (Landscape.isLandscape(this)) {
            val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val column = dp((resources.configuration.screenWidthDp * 0.22f).coerceIn(130f, 220f))
            val leftColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12f), dp(4f), dp(4f), dp(4f))
            }
            leftColumn.addView(modeSpinner, LinearLayout.LayoutParams(wrap, chipHeight))
            leftColumn.addView(levelButton, LinearLayout.LayoutParams(wrap, chipHeight).apply { topMargin = dp(8f) })
            leftColumn.addView(goalText, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(14f) })
            val rightColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                setPadding(dp(4f), dp(4f), dp(12f), dp(4f))
            }
            rightColumn.addView(stars, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(6f) })
            rightColumn.addView(scoreText, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(10f) })
            rightColumn.addView(bestText, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(6f) })
            body.addView(leftColumn, LinearLayout.LayoutParams(column, ViewGroup.LayoutParams.MATCH_PARENT))
            body.addView(frame, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            body.addView(rightColumn, LinearLayout.LayoutParams(column, ViewGroup.LayoutParams.MATCH_PARENT))
            root.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        } else {
            val settings = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16f), 0, dp(16f), dp(4f))
            }
            settings.addView(modeSpinner, LinearLayout.LayoutParams(wrap, chipHeight))
            settings.addView(levelButton, LinearLayout.LayoutParams(wrap, chipHeight).apply { marginStart = dp(8f) })
            settings.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f))
            settings.addView(stars)
            settings.addView(bestText)
            root.addView(FitRow(this).apply { addView(settings, ViewGroup.LayoutParams.MATCH_PARENT, wrap) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, wrap))
            val counters = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18f), dp(4f), dp(18f), dp(2f))
            }
            counters.addView(goalText, LinearLayout.LayoutParams(0, wrap, 1f))
            counters.addView(scoreText)
            root.addView(counters, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, wrap))
            root.addView(frame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        setContentView(root)
    }

    // ── La partie ────────────────────────────────────────────────────────────

    private fun starsOf(n: Int) = prefs.getInt(KEY_STARS + n, 0)

    /** Le plus loin des niveaux gagnés (noté à chaque victoire ; sinon relu parmi les niveaux faits main). */
    private fun lastWon(): Int = prefs.getInt(KEY_LAST_WON, -1).takeIf { it >= 0 }
        ?: ((BullesLevels.all.size downTo 1).firstOrNull { starsOf(it) > 0 } ?: 0)

    /** Un niveau s'ouvre s'il est gagné ou s'il suit de près le plus loin des niveaux gagnés. */
    private fun playable(n: Int) = n >= 1 && n <= lastWon() + LOOKAHEAD

    /** Le niveau [n] s'il est prêt : fait main, ou fabriqué et déjà réglé. */
    private fun levelOrNull(n: Int): BullesLevel? {
        if (n <= BullesLevels.all.size) return BullesLevels.all[n - 1]
        val parts = made.getString(madeKey(n), null)?.split(':') ?: return null
        val variant = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val par = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return BullesGenerator.rebuild(n, variant, par)
    }

    private fun madeKey(n: Int) = "v${BullesGenerator.VERSION}_$n"

    /** Fabrique et règle le niveau sans fin [n] sur un fil à part, puis garde son réglage. */
    private suspend fun make(n: Int): BullesLevel {
        val result = withContext(Dispatchers.Default) {
            val context = currentCoroutineContext()
            BullesGenerator.make(n) { context.ensureActive() }
        }
        made.edit { putString(madeKey(n), "${result.variant}:${result.level.par}") }
        return result.level
    }

    /** Prépare d'avance le niveau [n], pour que « Suivant » soit immédiat. */
    private fun prepare(n: Int) {
        if (levelOrNull(n) != null || (preparing == n && prepareJob?.isActive == true)) return
        prepareJob?.cancel()
        preparing = n
        prepareJob = lifecycleScope.launch { make(n) }
    }

    /** Lance (ou relance) la partie du mode choisi. */
    private fun start() {
        handler.removeCallbacksAndMessages(null)
        settleArcade()
        makeJob?.cancel()
        endCard.visibility = View.GONE
        loading.visibility = View.GONE
        val adventure = mode == 0
        levelButton.visibility = if (adventure) View.VISIBLE else View.GONE
        stars.visibility = if (adventure) View.VISIBLE else View.GONE
        bestText.visibility = if (adventure) View.GONE else View.VISIBLE
        levelButton.text = getString(R.string.bulles_level, levelNumber)
        if (!adventure) {
            begin(BullesGame.arcade())
            return
        }
        val n = levelNumber
        val level = levelOrNull(n)
        if (level != null) {
            begin(BullesGame.adventure(level))
            return
        }
        // Un niveau sans fin pas encore réglé : le robot le joue d'abord, le temps d'un instant.
        board.unload()
        goalText.text = ""
        scoreText.text = ""
        stars.lit = 0
        loading.visibility = View.VISIBLE
        makeJob = lifecycleScope.launch {
            // Il est peut-être déjà en route : on l'attend plutôt que d'en lancer un second.
            if (preparing == n) prepareJob?.join()
            val ready = levelOrNull(n) ?: make(n)
            loading.visibility = View.GONE
            begin(BullesGame.adventure(ready))
        }
    }

    private fun begin(fresh: BullesGame) {
        arcadePaid = 0
        arcadeBestBefore = prefs.getInt(KEY_ARCADE_BEST, 0)
        game = fresh
        board.load(fresh)
        refresh()
        if (!fresh.arcade) prepare(levelNumber + 1)
    }

    private fun openLevel(n: Int) {
        levelNumber = n
        prefs.edit { putInt(KEY_LEVEL, n) }
        start()
    }

    private fun refresh() {
        val level = game.level
        goalText.text = if (level == null) getString(R.string.bulles_score, game.score) else when (level.goal) {
            BullesGoal.CLEAR -> getString(R.string.bulles_goal_clear, game.remaining())
            BullesGoal.GEMS -> getString(R.string.bulles_goal_gems, game.freed, game.gems)
            BullesGoal.DROP -> getString(R.string.bulles_goal_drop, game.fallen.coerceAtMost(level.target), level.target)
        }
        scoreText.text = if (level != null) getString(R.string.bulles_score, game.score) else ""
        // Les étoiles encore à portée : elles s'éteignent à mesure que les tirs partent.
        stars.lit = if (level == null) 0 else if (game.status == BullesStatus.WON) game.stars() else game.stars(game.shots + 1)
        bestText.text = getString(R.string.bulles_best, maxOf(prefs.getInt(KEY_ARCADE_BEST, 0), if (game.arcade) game.score else 0))
    }

    /**
     * Compte la partie d'arcade où elle en est (finie, quittée, ou appli mise de côté) : le record,
     * et les neutrinos gagnés depuis le dernier compte. Rend vrai si le record de départ est battu.
     */
    private fun settleArcade(): Boolean {
        if (!::game.isInitialized || !game.arcade || board.game !== game) return false
        if (game.score > prefs.getInt(KEY_ARCADE_BEST, 0)) prefs.edit { putInt(KEY_ARCADE_BEST, game.score) }
        val reward = NeutrinoRewards.bullesArcade(game.score) - arcadePaid
        if (reward > 0) {
            NeutrinoRepository(this).addBalance(reward)
            arcadePaid += reward
        }
        return game.score > arcadeBestBefore
    }

    private fun onFinished() {
        refresh()
        var record = false
        val level = game.level
        if (level == null) {
            record = settleArcade()
        } else if (game.status == BullesStatus.WON) {
            val n = level.number
            val firstTime = starsOf(n) == 0
            val furthest = maxOf(lastWon(), n)
            prefs.edit {
                putInt(KEY_LAST_WON, furthest)
                putInt(KEY_STARS + n, maxOf(starsOf(n), game.stars()))
                putInt(KEY_BEST + n, maxOf(prefs.getInt(KEY_BEST + n, 0), game.score))
            }
            NeutrinoRepository(this).addBalance(NeutrinoRewards.bulles(n, firstTime))
        }
        // La fiche arrive après les dernières bulles qui tombent.
        handler.postDelayed({ showEnd(record) }, END_DELAY_MS)
    }

    /** La fiche de fin, par-dessus le plateau : Rejouer à gauche, Suivant à droite. */
    private fun showEnd(record: Boolean) {
        val level = game.level
        val won = game.status == BullesStatus.WON
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        endCard.removeAllViews()
        endCard.addView(label(24f, palette.text, bold = true).apply {
            setText(when {
                won -> R.string.bulles_won
                level == null -> if (record) R.string.bulles_new_best else R.string.bulles_over
                else -> R.string.bulles_lost
            })
        }, LinearLayout.LayoutParams(wrap, wrap))
        if (won) {
            endCard.addView(BullesStars(this, dp(if (big) 44f else 34f), palette.gridLine).apply { lit = game.stars() },
                LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(10f) })
        }
        if (won || level == null) {
            endCard.addView(label(17f, palette.secondary).apply { text = getString(R.string.bulles_score, game.score) },
                LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(8f) })
        }
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val next = won && level != null
        buttons.addView(button(R.string.bulles_replay, main = !next) { start() })
        if (next) {
            buttons.addView(button(R.string.bulles_next, main = true) { openLevel(levelNumber + 1) },
                LinearLayout.LayoutParams(wrap, wrap).apply { marginStart = dp(14f) })
        }
        endCard.addView(buttons, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(16f) })
        endCard.alpha = 0f
        endCard.visibility = View.VISIBLE
        endCard.animate().alpha(1f).setDuration(180L).start()
    }

    // ── Choix du niveau ──────────────────────────────────────────────────────

    private class LevelTile(val root: LinearLayout, val number: TextView, val stars: BullesStars) : RecyclerView.ViewHolder(root)

    /**
     * Les niveaux en tuiles, avec leurs étoiles ; estompée = pas encore ouverte. La liste va
     * jusqu'aux niveaux ouverts d'avance, aussi loin que soit le joueur, et s'ouvre sur le niveau en cours.
     */
    private fun showLevelPicker() {
        val sheet = ImmersiveBottomSheetDialog(this)
        val tile = dp(if (big) 76f else 62f)
        val gap = dp(if (big) 6f else 4f)
        // Une feuille du bas ne dépasse pas 640 dp de large, même sur tablette.
        val usable = minOf(resources.displayMetrics.widthPixels, dp(640f)) - dp(40f)
        val columns = (usable / (tile + 2 * gap)).coerceIn(3, 8)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val count = maxOf(BullesLevels.all.size, lastWon() + LOOKAHEAD)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(18f), dp(20f), dp(20f))
            setBackgroundColor(palette.surface)
        }
        root.addView(label(21f, palette.text, bold = true).apply { setText(R.string.bulles_levels) })
        val list = RecyclerView(this)
        val grid = GridLayoutManager(this, columns)
        list.layoutManager = grid
        list.adapter = object : RecyclerView.Adapter<LevelTile>() {
            override fun getItemCount() = count

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LevelTile {
                val cell = LinearLayout(this@BullesActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = RecyclerView.LayoutParams(tile, tile).apply { setMargins(gap, gap, gap, gap) }
                }
                val number = label(18f, palette.text)
                val stars = BullesStars(this@BullesActivity, dp(if (big) 15f else 12f), palette.gridLine)
                cell.addView(number, LinearLayout.LayoutParams(wrap, wrap))
                cell.addView(stars, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(3f) })
                return LevelTile(cell, number, stars)
            }

            override fun onBindViewHolder(holder: LevelTile, position: Int) {
                val n = position + 1
                val open = playable(n)
                val current = n == levelNumber && mode == 0
                holder.number.text = n.toString()
                holder.number.typeface = if (current) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                holder.stars.lit = starsOf(n)
                holder.root.background = GradientDrawable().apply {
                    cornerRadius = AppearanceStyle.corner(this@BullesActivity, 12f)
                    setColor(if (starsOf(n) > 0) palette.blend(palette.raised, palette.accent, .28f) else palette.raised)
                    if (current) setStroke(dp(2.5f), palette.text) else setStroke(dp(1f), palette.outline)
                }
                holder.root.alpha = if (open) 1f else .32f
                holder.root.setOnClickListener(if (open) View.OnClickListener { sheet.dismiss(); openLevel(n) } else null)
                holder.root.isClickable = open
            }
        }
        // Le niveau en cours au milieu de la liste, pas tout en haut.
        grid.scrollToPositionWithOffset((levelNumber - 1).coerceIn(0, count - 1), tile * 2)
        root.addView(list, LinearLayout.LayoutParams(columns * (tile + 2 * gap), wrap).apply {
            topMargin = dp(12f)
            gravity = Gravity.CENTER_HORIZONTAL
        })
        sheet.setContentView(root)
        sheet.setOnShowListener {
            sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)?.let {
                it.setBackgroundColor(palette.surface)
                BottomSheetBehavior.from(it).apply {
                    state = BottomSheetBehavior.STATE_EXPANDED
                    skipCollapsed = true
                }
            }
        }
        sheet.show()
    }

    private companion object {
        const val PREFS = "bulles_save"
        const val PREFS_MADE = "bulles_levels"
        const val KEY_LAST_WON = "last_won"
        const val KEY_MODE = "mode"
        const val KEY_LEVEL = "level"
        const val KEY_MUTED = "muted"
        const val KEY_STARS = "stars_"
        const val KEY_BEST = "best_"
        const val KEY_ARCADE_BEST = "arcade_best"
        /** Niveaux pas encore gagnés qu'on peut ouvrir d'avance, pour ne jamais rester bloqué. */
        const val LOOKAHEAD = 3
        const val END_DELAY_MS = 750L
    }
}
