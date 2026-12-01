package com.Atom2Universe.app.crypto

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.TextView
import android.graphics.BitmapFactory
import com.google.android.material.slider.Slider
import kotlin.math.roundToInt
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.app.Dialog
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.widget.SwitchCompat
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.Atom2Universe.app.R
import com.Atom2Universe.app.gallery.GalleryActivity
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.crypto.data.MainClickerDatabase
import com.Atom2Universe.app.news.NewsFetchInterval
import com.Atom2Universe.app.news.NewsWidgetView
import com.Atom2Universe.app.crypto.data.MainClickerRepository
import com.Atom2Universe.app.util.enableImmersiveMode
import com.Atom2Universe.app.util.updateSystemBarsVisibility
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import android.provider.DocumentsContract
import androidx.appcompat.app.AlertDialog
import androidx.documentfile.provider.DocumentFile
import com.Atom2Universe.app.util.ImmersiveBottomSheetDialog as BottomSheetDialog
import com.google.android.material.switchmaterial.SwitchMaterial
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.repeatOnLifecycle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.util.TypedValue
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.Atom2Universe.app.crypto.clicker.ClickerBannerView
import com.Atom2Universe.app.crypto.clicker.AtomShopUpgrade
import com.Atom2Universe.app.crypto.clicker.ClickerGameState
import com.Atom2Universe.app.crypto.clicker.ClickerViewModel
import com.Atom2Universe.app.crypto.clicker.NeutrinoRewards
import androidx.core.content.edit
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible

class MainClickerActivity : ThemedActivity(), com.Atom2Universe.app.util.SystemBarsPreferenceOwner {
    private val uiPalette by lazy { com.Atom2Universe.app.games.kit.KitPalette.from(this) }
    override val showStatusBar: Boolean get() = MainClickerPreferences.isStatusBarVisible(this)
    override val showNavigationBar: Boolean get() = MainClickerPreferences.isNavBarVisible(this)

    companion object {
        private const val CIVITAI_UNDO_MS = 10_000L
        private val SLIDESHOW_STEPS = intArrayOf(0, 1, 2, 3, 4, 5, 10, 15, 30, 45, 60)
        private const val CRYPTO_WIDGET_BASE_URL = "https://api.binance.com"
        private const val BTC_ENDPOINT_USD = "/api/v3/ticker/price?symbol=BTCUSDT"
        private const val ETH_ENDPOINT_USD = "/api/v3/ticker/price?symbol=ETHUSDT"
        private const val BTC_ENDPOINT_EUR = "/api/v3/ticker/price?symbol=BTCEUR"
        private const val ETH_ENDPOINT_EUR = "/api/v3/ticker/price?symbol=ETHEUR"
        private const val EURUSD_URL = "https://api.frankfurter.app/latest?from=EUR&to=USD"
        private const val EURUSD_REFRESH_MS = 60 * 60 * 1000L // 1 heure
        /** Durée d'une image des atomes de crit (~30 i/s). */
        private const val CRIT_ATOM_FRAME_MS = 30L
        // Un seul client pour toutes les instances de l'écran (pool de connexions et fils partagés).
        private val httpClient: OkHttpClient by lazy { OkHttpClient() }
    }

    private var useEurCurrency = false
    private var comparisonWindow = CryptoComparisonWindow.LAST_UPDATE
    private val btcEndpoint get() = if (useEurCurrency) BTC_ENDPOINT_EUR else BTC_ENDPOINT_USD
    private val ethEndpoint get() = if (useEurCurrency) ETH_ENDPOINT_EUR else ETH_ENDPOINT_USD
    private val btcSymbol get() = if (useEurCurrency) "BTCEUR" else "BTCUSDT"
    private val ethSymbol get() = if (useEurCurrency) "ETHEUR" else "ETHUSDT"

    private var refreshInterval: MainClickerRefreshInterval = MainClickerRefreshInterval.ONE_MIN

    private val backgroundRepository: MainClickerRepository by lazy {
        val database = MainClickerDatabase.getInstance(applicationContext)
        MainClickerRepository.getInstance(database)
    }
    private val shuffleManager by lazy { MainClickerShuffleManager(backgroundRepository) }

    private val civitai by lazy { CivitaiSlideshow(applicationContext, httpClient) }
    private val redVisibilityListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == CivitaiSlideshow.RED_VISIBLE) {
            if (syncBackgroundSource() && clickerInForeground) reloadBackground(force = false)
        }
    }
    private var backgroundSource = ClickerBackgroundSource.FOLDER
    private val usingCivitai get() = backgroundSource.site != null
    private var backgroundReloadJob: Job? = null
    private var civitaiImageJob: Job? = null
    private var civitaiBatchJob: Job? = null
    private var civitaiActionJob: Job? = null
    private var civitaiUndoJob: Job? = null
    private var civitaiDirection = 1
    private var positionJob: Job? = null
    private var initialProgress: Int? = null
    private var batchProgress: Int? = null
    @Volatile private var batchStopRequested = false
    private var civitaiPosition = CivitaiSlideshow.Position()
    private lateinit var civitaiWidget: CivitaiWidget
    private lateinit var widgetPlaces: FloatingWidgetPlaces
    private var clickerInForeground = false
    private var pictureAwaitingPermission: String? = null
    private val picturePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val file = pictureAwaitingPermission?.let { java.io.File(it) }
        pictureAwaitingPermission = null
        if (granted && file != null) saveCivitaiPicture(file)
    }

    // Result of the sorting gallery: ids to copy and ids to drop from the rotation, applied once the clicker is back in front.
    private class CivitaiSorting(val save: List<String>, val reject: List<String>)
    private var pendingSorting: CivitaiSorting? = null
    private val civitaiSorter = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            pendingSorting = CivitaiSorting(
                data.getStringArrayExtra(GalleryActivity.RESULT_SAVE).orEmpty().toList(),
                data.getStringArrayExtra(GalleryActivity.RESULT_REJECT).orEmpty().toList())
        }
    }

    private var bannerExpanded = false
    private lateinit var bannerControls: List<View>
    private lateinit var bannerTapZone: View
    private val hideBannerRunnable = Runnable { setBannerExpanded(false) }
    private val bannerHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private lateinit var cryptoWidgetView: CryptoWidgetView
    private lateinit var backgroundImageView: BottomCropImageView
    private lateinit var starfieldView: StarfieldView
    private lateinit var earthMoonWidgetView: EarthMoonWidgetView
    private lateinit var chessWidgetView: ChessWidgetView
    private lateinit var draughtsWidgetView: DraughtsWidgetView
    private lateinit var sudokuWidgetView: SudokuWidgetView
    private lateinit var game2048WidgetView: Game2048WidgetView
    private lateinit var cryptoToggle: SwitchCompat
    private lateinit var earthToggle: SwitchCompat
    private lateinit var chessToggle: SwitchCompat
    private lateinit var draughtsToggle: SwitchCompat
    private lateinit var sudokuToggle: SwitchCompat
    private lateinit var game2048Toggle: SwitchCompat
        private lateinit var newsWidgetView: NewsWidgetView
        private lateinit var newsToggle: SwitchCompat
    private lateinit var solitaireWidgetView: SolitaireWidgetView
    private lateinit var solitaireToggle: SwitchCompat
    private lateinit var blackjackWidgetView: BlackjackWidgetView
    private lateinit var blackjackToggle: SwitchCompat
    private lateinit var colorStackWidgetView: ColorStackWidgetView
    private lateinit var colorStackToggle: SwitchCompat
    private lateinit var pipeTapWidgetView: PipeTapWidgetView
    private lateinit var pipeTapToggle: SwitchCompat
    private lateinit var theLineWidgetView: TheLineWidgetView
    private lateinit var theLineToggle: SwitchCompat
    private lateinit var musicPlayerWidgetView: com.Atom2Universe.app.music.MusicPlayerWidgetView
    private lateinit var musicToggle: SwitchCompat
    private lateinit var floatingWebWidget: FloatingWebWidget
    private lateinit var clickerBannerView: ClickerBannerView
    private lateinit var clickerToggle: SwitchCompat
    /** La place de la bande Aventure : la bande elle-même, ou son ViewStub resté caché sans les dessins pixel. */
    private lateinit var rpgBandView: View
    private var rpgBand: com.Atom2Universe.app.crypto.rpg.ui.RpgBandView? = null
    private lateinit var rpgToggle: SwitchCompat
    private val clickerSoundEngine = com.Atom2Universe.app.crypto.clicker.ClickerSoundEngine()
    private lateinit var atomSpringView: com.Atom2Universe.app.crypto.clicker.AtomSpringView
    private val clickerViewModel: ClickerViewModel by lazy {
        ViewModelProvider(this)[ClickerViewModel::class.java]
    }

    /** La génération de restauration cloud que la partie en mémoire connaît déjà. */
    private var seenRestoreGeneration = 0L

    /** Dernier solde transmis au Blackjack (affichage seul) : -1 = jamais transmis. */
    private var lastBlackjackNeutrinos = -1

    /** Atome de crit : un seul moteur de dessin partagé par toutes les popups. */
    private val critAtomRenderer by lazy { com.Atom2Universe.app.crypto.clicker.AnimatedAtomRenderer() }

    // Formatage du shop : créé une fois, pas à chaque état publié.
    private val shopNumberFormat by lazy { java.text.NumberFormat.getNumberInstance(java.util.Locale.getDefault()) }
    private var shopHasHadBigBang = false

    private lateinit var bannerViewCache: Map<String, Pair<View, View>>

    private val widgetLabelRes = mapOf(
        "earth" to R.string.crypto_banner_toggle_earth_label,
        "chess" to R.string.crypto_banner_toggle_chess_label,
        "draughts" to R.string.crypto_banner_toggle_draughts_label,
        "sudoku" to R.string.crypto_banner_toggle_sudoku_label,
        "2048" to R.string.crypto_banner_toggle_2048_label,
        "crypto" to R.string.crypto_banner_toggle_crypto_label,
        "news" to R.string.crypto_banner_toggle_news_label,
        "solitaire" to R.string.crypto_banner_toggle_solitaire_label,
        "blackjack" to R.string.crypto_banner_toggle_blackjack_label,
        "color_stack" to R.string.crypto_banner_toggle_color_stack_label,
        "clicker" to R.string.crypto_banner_toggle_clicker_label,
        "music" to R.string.crypto_banner_toggle_music_label,
        "pipetap" to R.string.crypto_banner_toggle_pipetap_label,
        "the_line" to R.string.crypto_banner_toggle_the_line_label,
        "rpg" to R.string.crypto_banner_toggle_rpg_label,
    )

    private val widgetBannerVisibleGetter: Map<String, () -> Boolean> by lazy {
        mapOf(
            "earth" to { MainClickerPreferences.isBannerToggleEarthVisible(this) },
            "chess" to { MainClickerPreferences.isBannerToggleChessVisible(this) },
            "draughts" to { MainClickerPreferences.isBannerToggleDraughtsVisible(this) },
            "sudoku" to { MainClickerPreferences.isBannerToggleSudokuVisible(this) },
            "2048" to { MainClickerPreferences.isBannerToggle2048Visible(this) },
            "crypto" to { MainClickerPreferences.isBannerToggleCryptoVisible(this) },
            "news" to { MainClickerPreferences.isBannerToggleNewsVisible(this) },
            "solitaire" to { MainClickerPreferences.isBannerToggleSolitaireVisible(this) },
            "blackjack" to { MainClickerPreferences.isBannerToggleBlackjackVisible(this) },
            "color_stack" to { MainClickerPreferences.isBannerToggleColorStackVisible(this) },
            "clicker" to { MainClickerPreferences.isBannerToggleClickerVisible(this) },
            "music" to { MainClickerPreferences.isBannerToggleMusicVisible(this) },
            "pipetap" to { MainClickerPreferences.isBannerTogglePipeTapVisible(this) },
            "the_line" to { MainClickerPreferences.isBannerToggleTheLineVisible(this) },
            "rpg" to { com.Atom2Universe.app.games.pixel.PxLibrary.present && MainClickerPreferences.isBannerToggleRpgVisible(this) },
        )
    }

    private val widgetBannerVisibleSetter: Map<String, (Boolean) -> Unit> by lazy {
        mapOf(
            "earth" to { v -> MainClickerPreferences.setBannerToggleEarthVisible(this, v) },
            "chess" to { v -> MainClickerPreferences.setBannerToggleChessVisible(this, v) },
            "draughts" to { v -> MainClickerPreferences.setBannerToggleDraughtsVisible(this, v) },
            "sudoku" to { v -> MainClickerPreferences.setBannerToggleSudokuVisible(this, v) },
            "2048" to { v -> MainClickerPreferences.setBannerToggle2048Visible(this, v) },
            "crypto" to { v -> MainClickerPreferences.setBannerToggleCryptoVisible(this, v) },
            "news" to { v -> MainClickerPreferences.setBannerToggleNewsVisible(this, v) },
            "solitaire" to { v -> MainClickerPreferences.setBannerToggleSolitaireVisible(this, v) },
            "blackjack" to { v -> MainClickerPreferences.setBannerToggleBlackjackVisible(this, v) },
            "color_stack" to { v -> MainClickerPreferences.setBannerToggleColorStackVisible(this, v) },
            "clicker" to { v -> MainClickerPreferences.setBannerToggleClickerVisible(this, v) },
            "music" to { v -> MainClickerPreferences.setBannerToggleMusicVisible(this, v) },
            "pipetap" to { v -> MainClickerPreferences.setBannerTogglePipeTapVisible(this, v) },
            "the_line" to { v -> MainClickerPreferences.setBannerToggleTheLineVisible(this, v) },
            "rpg" to { v -> MainClickerPreferences.setBannerToggleRpgVisible(this, v) },
        )
    }

    private var shopDialog: Dialog? = null
    private var shopGodFingerLevelView: TextView? = null
    private var shopGodFingerPriceView: TextView? = null
    private var shopGodFingerBuyBtn: Button? = null
    private var shopStarCoreLevelView: TextView? = null
    private var shopStarCorePriceView: TextView? = null
    private var shopStarCoreBuyBtn: Button? = null

    // Critique dans le shop
    private var shopCritSection: View? = null
    private var shopQuarkBalance: TextView? = null
    private var shopGamowLevelView: TextView? = null
    private var shopGamowEffectView: TextView? = null
    private var shopGamowCostView: TextView? = null
    private var shopGamowBuyBtn: Button? = null
    private var shopFermiLevelView: TextView? = null
    private var shopFermiEffectView: TextView? = null
    private var shopFermiCostView: TextView? = null
    private var shopFermiBuyBtn: Button? = null

    // Neutrinos dans le shop
    private var shopNeutrinoBalance: TextView? = null
    private var shopNeutrinoTicketEffectView: TextView? = null
    private var shopNeutrinoTicketCostView: TextView? = null
    private var shopNeutrinoTicketBuyBtn: Button? = null
    private var shopApcToApsLevelView: TextView? = null
    private var shopApcToApsEffectView: TextView? = null
    private var shopApcToApsCostView: TextView? = null
    private var shopApcToApsBuyBtn: Button? = null
    private var shopApsToApcLevelView: TextView? = null
    private var shopApsToApcEffectView: TextView? = null
    private var shopApsToApcCostView: TextView? = null
    private var shopApsToApcBuyBtn: Button? = null
    // Stats dans le shop
    private var shopStatLifetime: TextView? = null
    private var shopStatAllTimeTotal: TextView? = null
    private var shopStatAllTimeRow: View? = null
    private var shopStatAllTimeDividerTop: View? = null
    private var shopStatAllTimeDividerBottom: View? = null
    private var shopStatApc: TextView? = null
    private var shopStatAps: TextView? = null
    private var bdApcShopBaseRow: View? = null
    private var bdApcShopBase: TextView? = null
    private var bdApcElemFlatRow: View? = null
    private var bdApcElemFlat: TextView? = null
    private var bdApcElemMultRow: View? = null
    private var bdApcElemMult: TextView? = null
    private var bdApcFusionMultRow: View? = null
    private var bdApcFusionMult: TextView? = null
    private var bdApcConvRow: View? = null
    private var bdApcConv: TextView? = null
    private var bdApcFactoryMultRow: View? = null
    private var bdApcFactoryMult: TextView? = null
    private var bdApcFrenzyMultRow: View? = null
    private var bdApcFrenzyMult: TextView? = null
    private var bdApsShopBaseRow: View? = null
    private var bdApsShopBase: TextView? = null
    private var bdApsElemFlatRow: View? = null
    private var bdApsElemFlat: TextView? = null
    private var bdApsElemMultRow: View? = null
    private var bdApsElemMult: TextView? = null
    private var bdApsFusionMultRow: View? = null
    private var bdApsFusionMult: TextView? = null
    private var bdApsConvRow: View? = null
    private var bdApsConv: TextView? = null
    private var bdApsFactoryMultRow: View? = null
    private var bdApsFactoryMult: TextView? = null
    private var bdApsFrenzyMultRow: View? = null
    private var bdApsFrenzyMult: TextView? = null
    private var shopStatTotalClicks: TextView? = null
    private var shopStatFrenzies: TextView? = null
    private var shopStatMaxApcClicks: TextView? = null
    private var shopStatMaxCps: TextView? = null
    private var shopStatPlayTime: TextView? = null
    private var shopStatProdApc: TextView? = null
    private var shopStatProdAps: TextView? = null
    private var shopProdBar: LinearLayout? = null

    // Stats jeux dans le shop

    // Usines dans le shop
    private val shopFactoryCountViews  = mutableMapOf<com.Atom2Universe.app.crypto.clicker.FactoryType, TextView>()
    private val shopFactoryEffectViews = mutableMapOf<com.Atom2Universe.app.crypto.clicker.FactoryType, TextView>()
    private val shopFactoryPriceViews  = mutableMapOf<com.Atom2Universe.app.crypto.clicker.FactoryType, TextView>()
    private val shopFactoryBuyBtns     = mutableMapOf<com.Atom2Universe.app.crypto.clicker.FactoryType, Button>()

    // Collections de raretés dans le shop
    private var shopCollectionsProgress: TextView? = null
    private var shopRarityCollectionsContainer: LinearLayout? = null

    // Succès dans le shop
    private var shopAchievementProgress: TextView? = null
    private var shopAchievementsContainer: LinearLayout? = null

    // Toast succès débloqué
    private lateinit var achievementToastContainer: View
    private var achievementToastJob: Job? = null

    private val clickerStatsRepo by lazy { com.Atom2Universe.app.crypto.clicker.ClickerStatsRepository(this) }
    private val periodicStore by lazy { com.Atom2Universe.app.periodic.PeriodicCollectionStore(this) }
    private val fusionStore by lazy { com.Atom2Universe.app.crypto.fusion.FusionStore(this) }

    private var refreshJob: Job? = null
    private var backgroundJob: Job? = null
    private var backgroundDelaySegmentMs: Long = 0L
    private var backgroundDelaySegmentStartedAt: Long = 0L
    private var astronomyJob: Job? = null
    private var eurUsdJob: Job? = null
    private var activeBtcCall: Call? = null
    private var activeEthCall: Call? = null

    private var btcPriceUsd: Double? = null
    private var previousBtcPriceUsd: Double? = null
    private var ethPriceUsd: Double? = null
    private var previousEthPriceUsd: Double? = null
    private var eurUsdRate: Double? = null
    private var previousEurUsdRate: Double? = null
    private var isLoading = false

    // Cache klines : le prix de référence historique + timestamp du dernier fetch
    private var btcKlineRef: Double? = null
    private var ethKlineRef: Double? = null
    private var lastKlineRefFetchMs: Long = 0L

    private fun klineRefStale(): Boolean {
        if (!comparisonWindow.usesKlines) return false
        val ttlMs = if (comparisonWindow.klineInterval == "1h") 3_600_000L else 60_000L
        return System.currentTimeMillis() - lastKlineRefFetchMs >= ttlMs
    }

    private fun invalidateKlineCache() {
        btcKlineRef = null
        ethKlineRef = null
        lastKlineRefFetchMs = 0L
    }

    private var backgroundFolderUri: Uri? = null
    private var slideshowIntervalMs: Long = 60_000L
    private var settingsDialogFolderView: TextView? = null
    private var lastReloadReason: MainClickerShuffleManager.ReloadReason = MainClickerShuffleManager.ReloadReason.NO_FOLDER
    private var backgroundRequestToken = 0
    private var displayedBackgroundUri: Uri? = null
    private var backgroundDisplayEnabled = true
    private var keepScreenOnEnabled = false
    private var widgetOpacityPercent = 100
    private var statusBarVisible = false
    private var navBarVisible = false

    private val openFolderLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data ?: return@registerForActivityResult
            persistFolderPermission(uri, result.data?.flags ?: 0)
            MainClickerPreferences.setFolderUri(this, uri)
            settingsDialogFolderView?.let { updateFolderValueView(it, uri) }
            reloadBackground(force = true)
            showToast(getString(R.string.crypto_background_folder_saved))
        }

    private var pendingExportSite: CivitaiSite? = null
    private val exportFolderLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val site = pendingExportSite ?: return@registerForActivityResult
            pendingExportSite = null
            val uri = result.data?.data ?: return@registerForActivityResult
            persistFolderPermission(uri, result.data?.flags ?: 0)
            if (contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission && it.isWritePermission }) {
                civitai.setFolder(site, uri)
            } else showToast(getString(R.string.civitai_folder_error))
        }

    private val openAtomFolderLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data ?: return@registerForActivityResult
            persistFolderPermission(uri, result.data?.flags ?: 0)
            MainClickerPreferences.setCustomAtomFolderUri(this, uri)
            applyCustomAtomFolder(uri)
        }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backgroundSource = civitai.source
        pendingExportSite = CivitaiSite.entries.find { it.name == savedInstanceState?.getString("pending_export_site") }
        pictureAwaitingPermission = savedInstanceState?.getString("pending_civitai_save")
        seenRestoreGeneration = com.Atom2Universe.app.crypto.sync.GamesSyncManager.restoreGeneration(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (floatingWebWidget.isVisible) {
                    if (floatingWebWidget.canGoBack()) floatingWebWidget.goBack()
                    else floatingWebWidget.dismiss()
                    return
                }
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        })
        statusBarVisible = MainClickerPreferences.isStatusBarVisible(this)
        navBarVisible = MainClickerPreferences.isNavBarVisible(this)
        refreshInterval = MainClickerPreferences.getRefreshInterval(this)
        applySystemBarsPreference()
        setContentView(R.layout.activity_main_clicker)
        enableImmersiveMode()

        cryptoWidgetView = findViewById(R.id.crypto_widget)
        cryptoWidgetView.onDoubleTap = { openCryptoChart(CryptoChartActivity.ASSET_BTC) }
        backgroundImageView = findViewById(R.id.main_clicker_background_image)
        starfieldView = findViewById(R.id.main_clicker_starfield)
        earthMoonWidgetView = findViewById(R.id.earth_moon_widget)
        chessWidgetView = findViewById(R.id.chess_widget)
        draughtsWidgetView = findViewById(R.id.draughts_widget)
        sudokuWidgetView = findViewById(R.id.sudoku_widget)
        game2048WidgetView = findViewById(R.id.game2048_widget)
        cryptoToggle = findViewById(R.id.main_clicker_crypto_toggle)
        earthToggle = findViewById(R.id.main_clicker_earth_toggle)
        chessToggle = findViewById(R.id.main_clicker_chess_toggle)
        draughtsToggle = findViewById(R.id.main_clicker_draughts_toggle)
        sudokuToggle = findViewById(R.id.main_clicker_sudoku_toggle)
        game2048Toggle = findViewById(R.id.main_clicker_2048_toggle)
        newsWidgetView = findViewById(R.id.news_widget)
        civitaiWidget = CivitaiWidget(findViewById(R.id.civitai_widget),
            navigate = { if (it > 0) showNextBackgroundImage(notifyIfMissing = usingCivitai)
                         else showPreviousBackgroundImage(notifyIfMissing = usingCivitai) },
            save = { currentCivitaiFile()?.let(::saveCivitaiPicture) },
            reject = { currentCivitaiFile()?.let(::discardCivitaiPicture) },
            add = ::addCivitaiBatch,
            sort = ::toggleCivitaiSort,
            undo = ::undoCivitaiHide,
            sorter = ::openCivitaiSorter,
            favorite = ::toggleImageFavorite,
            choose = ::showSourceChooser)
        findViewById<View>(R.id.image_widget_corner).setOnClickListener { toggleImageWidget() }
        lifecycleScope.launch { civitai.removeOldTrash() }
        migrateOldFavorites()
        newsToggle = findViewById(R.id.main_clicker_news_toggle)
        solitaireWidgetView = findViewById(R.id.solitaire_widget)
        solitaireToggle = findViewById(R.id.main_clicker_solitaire_toggle)
        blackjackWidgetView = findViewById(R.id.blackjack_widget)
        blackjackToggle = findViewById(R.id.main_clicker_blackjack_toggle)
        colorStackWidgetView = findViewById(R.id.color_stack_widget)
        colorStackToggle = findViewById(R.id.main_clicker_color_stack_toggle)
        floatingWebWidget = findViewById(R.id.floating_web_widget)

        val backButton = findViewById<ImageButton>(R.id.main_clicker_back_button)
        val settingsBtn = findViewById<ImageButton>(R.id.main_clicker_settings_button)
        val togglesContainer = findViewById<View>(R.id.main_clicker_toggles)
        val topBanner = findViewById<View>(R.id.main_clicker_top_banner)
        bannerControls = listOf(backButton, settingsBtn, togglesContainer, topBanner)

        backButton.setOnClickListener { finish() }
        settingsBtn.setOnClickListener { showSettingsDialog() }

        bannerTapZone = findViewById(R.id.main_clicker_banner_tap_zone)
        bannerTapZone.setOnClickListener { setBannerExpanded(true) }

        cryptoToggle.isChecked = MainClickerPreferences.isCryptoWidgetEnabled(this)
        cryptoWidgetView.visibility = if (cryptoToggle.isChecked) View.VISIBLE else View.GONE
        cryptoToggle.setOnCheckedChangeListener { _, isChecked -> onCryptoToggleChanged(isChecked) }

        earthToggle.isChecked = MainClickerPreferences.isEarthWidgetEnabled(this)
        earthToggle.setOnCheckedChangeListener { _, isChecked -> onEarthToggleChanged(isChecked) }

        chessToggle.isChecked = MainClickerPreferences.isChessWidgetEnabled(this)
        chessWidgetView.visibility = if (chessToggle.isChecked) View.VISIBLE else View.GONE
        chessToggle.setOnCheckedChangeListener { _, isChecked -> onChessToggleChanged(isChecked) }

        draughtsToggle.isChecked = MainClickerPreferences.isDraughtsWidgetEnabled(this)
        draughtsWidgetView.visibility = if (draughtsToggle.isChecked) View.VISIBLE else View.GONE
        draughtsToggle.setOnCheckedChangeListener { _, isChecked -> onDraughtsToggleChanged(isChecked) }

        sudokuToggle.isChecked = MainClickerPreferences.isSudokuWidgetEnabled(this)
        sudokuWidgetView.visibility = if (sudokuToggle.isChecked) View.VISIBLE else View.GONE
        sudokuToggle.setOnCheckedChangeListener { _, isChecked -> onSudokuToggleChanged(isChecked) }

        game2048Toggle.isChecked = MainClickerPreferences.isGame2048WidgetEnabled(this)
        game2048WidgetView.visibility = if (game2048Toggle.isChecked) View.VISIBLE else View.GONE
        game2048Toggle.setOnCheckedChangeListener { _, isChecked -> onGame2048ToggleChanged(isChecked) }

        newsToggle.isChecked = MainClickerPreferences.isNewsWidgetEnabled(this)
        // Avant setToggleEnabled : le premier fetch doit déjà être armé sur la bonne fréquence.
        newsWidgetView.setFetchIntervalMs(MainClickerPreferences.getNewsFetchInterval(this).intervalMs)
        newsWidgetView.setToggleEnabled(newsToggle.isChecked)
        newsToggle.setOnCheckedChangeListener { _, isChecked -> onNewsToggleChanged(isChecked) }
        newsWidgetView.onOpenUrl = { url -> floatingWebWidget.load(url) }

        solitaireToggle.isChecked = MainClickerPreferences.isSolitaireWidgetEnabled(this)
        solitaireWidgetView.visibility = if (solitaireToggle.isChecked) View.VISIBLE else View.GONE
        solitaireToggle.setOnCheckedChangeListener { _, isChecked -> onSolitaireToggleChanged(isChecked) }

        blackjackToggle.isChecked = MainClickerPreferences.isBlackjackWidgetEnabled(this)
        blackjackWidgetView.visibility = if (blackjackToggle.isChecked) View.VISIBLE else View.GONE
        blackjackToggle.setOnCheckedChangeListener { _, isChecked -> onBlackjackToggleChanged(isChecked) }

        colorStackToggle.isChecked = MainClickerPreferences.isColorStackWidgetEnabled(this)
        colorStackWidgetView.visibility = if (colorStackToggle.isChecked) View.VISIBLE else View.GONE
        colorStackToggle.setOnCheckedChangeListener { _, isChecked -> onColorStackToggleChanged(isChecked) }

        musicPlayerWidgetView = findViewById(R.id.music_player_widget)
        musicToggle = findViewById(R.id.main_clicker_music_toggle)
        musicToggle.isChecked = MainClickerPreferences.isMusicWidgetEnabled(this)
        musicPlayerWidgetView.visibility = if (musicToggle.isChecked) View.VISIBLE else View.GONE
        musicToggle.setOnCheckedChangeListener { _, isChecked -> onMusicToggleChanged(isChecked) }

        atomSpringView = findViewById(R.id.atom_spring_view)
        atomSpringView.setLowAnimation(MainClickerPreferences.isAtomLowAnimation(this))
        atomSpringView.setBiggerImage(MainClickerPreferences.isAtomBiggerImage(this))
        MainClickerPreferences.getCustomAtomFolderUri(this)?.let { applyCustomAtomFolder(it) }
        atomSpringView.setAtomIndex(MainClickerPreferences.getAtomSpringIndex(this))
        atomSpringView.visibility = if (MainClickerPreferences.isAtomSpringEnabled(this)) View.VISIBLE else View.GONE

        clickerBannerView = findViewById(R.id.clicker_banner)
        clickerBannerView.onShopClick = { showShopDialog() }
        clickerBannerView.onGachaClick = {
            startActivity(Intent(this, com.Atom2Universe.app.crypto.gacha.GachaActivity::class.java))
        }
        clickerBannerView.onFusionClick = {
            startActivity(Intent(this, com.Atom2Universe.app.crypto.fusion.FusionActivity::class.java))
        }
        clickerBannerView.onAtomsClick = {
            val atomVisualActive = clickerToggle.isChecked && MainClickerPreferences.isAtomSpringEnabled(this)
            if (atomVisualActive) {
                val newIndex = atomSpringView.cycleToNext()
                MainClickerPreferences.setAtomSpringIndex(this, newIndex)
            }
        }
        clickerBannerView.onAtomsLongClick = {
            val enabled = !MainClickerPreferences.isAtomSpringEnabled(this)
            MainClickerPreferences.setAtomSpringEnabled(this, enabled)
            atomSpringView.visibility = if (clickerToggle.isChecked && enabled) View.VISIBLE else View.GONE
        }
        clickerToggle = findViewById(R.id.main_clicker_clicker_toggle)
        clickerToggle.isChecked = MainClickerPreferences.isClickerEnabled(this)
        clickerBannerView.visibility = if (clickerToggle.isChecked) View.VISIBLE else View.GONE
        atomSpringView.visibility = if (clickerToggle.isChecked && MainClickerPreferences.isAtomSpringEnabled(this)) View.VISIBLE else View.GONE
        pipeTapWidgetView = findViewById(R.id.pipetap_widget)
        pipeTapToggle = findViewById(R.id.main_clicker_pipetap_toggle)
        pipeTapToggle.isChecked = MainClickerPreferences.isPipeTapWidgetEnabled(this)
        pipeTapWidgetView.visibility = if (pipeTapToggle.isChecked) View.VISIBLE else View.GONE
        pipeTapWidgetView.applyBackgroundOpacity(MainClickerPreferences.getPipeTapWidgetOpacityPercent(this))
        pipeTapToggle.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setPipeTapWidgetEnabled(this, isChecked)
            pipeTapWidgetView.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (isChecked) pipeTapWidgetView.reload()
        }
        theLineWidgetView = findViewById(R.id.the_line_widget)
        theLineToggle = findViewById(R.id.main_clicker_the_line_toggle)
        theLineToggle.isChecked = MainClickerPreferences.isTheLineWidgetEnabled(this)
        theLineWidgetView.visibility = if (theLineToggle.isChecked) View.VISIBLE else View.GONE
        theLineWidgetView.applyBackgroundOpacity(MainClickerPreferences.getTheLineWidgetOpacityPercent(this))
        theLineToggle.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setTheLineWidgetEnabled(this, isChecked)
            theLineWidgetView.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (isChecked) theLineWidgetView.reload()
        }

        // Idle RPG « Aventure » : une bande de combat, sous celle du clicker ou en bas de l'écran.
        // Sans les dessins de assets/pixel/ (copie du dépôt sans la clé git-crypt), la bande n'est jamais posée.
        rpgBandView = findViewById(R.id.rpg_band)
        if (com.Atom2Universe.app.games.pixel.PxLibrary.present) {
            val band = (rpgBandView as android.view.ViewStub).inflate() as com.Atom2Universe.app.crypto.rpg.ui.RpgBandView
            rpgBand = band
            rpgBandView = band
            // Sac, carte et chope ouvrent le même panneau, chacun sur son onglet.
            fun openRpgPanel(tab: Int) =
                com.Atom2Universe.app.crypto.rpg.ui.RpgPanel(this, band.engine, band) { band.refresh() }.show(tab)
            band.onOpenBag = { openRpgPanel(com.Atom2Universe.app.crypto.rpg.ui.RpgPanel.HERO) }
            band.onOpenMap = { openRpgPanel(com.Atom2Universe.app.crypto.rpg.ui.RpgPanel.SKINS) }
            band.onOpenShop = { openRpgPanel(com.Atom2Universe.app.crypto.rpg.ui.RpgPanel.SHOP) }
        }
        rpgBandView.alpha = MainClickerPreferences.getRpgOpacityPercent(this) / 100f
        applyRpgBandPlace()
        rpgToggle = findViewById(R.id.main_clicker_rpg_toggle)
        rpgToggle.isChecked = rpgBand != null && MainClickerPreferences.isRpgEnabled(this)
        rpgBandView.visibility = if (rpgToggle.isChecked) View.VISIBLE else View.GONE
        applyBannerTapZone()
        rpgToggle.setOnCheckedChangeListener { _, isChecked ->
            val band = rpgBand ?: return@setOnCheckedChangeListener
            MainClickerPreferences.setRpgEnabled(this, isChecked)
            band.visibility = if (isChecked) View.VISIBLE else View.GONE
            if (isChecked) band.start() else band.stop()
            applyBannerTapZone()
        }

        widgetPlaces = FloatingWidgetPlaces(this).apply {
            add("crypto", cryptoWidgetView)
            add("earth", earthMoonWidgetView)
            add("chess", chessWidgetView)
            add("draughts", draughtsWidgetView)
            add("sudoku", sudokuWidgetView)
            add("game2048", game2048WidgetView)
            add("solitaire", solitaireWidgetView)
            add("blackjack", blackjackWidgetView)
            add("color_stack", colorStackWidgetView)
            add("music", musicPlayerWidgetView)
            add("pipetap", pipeTapWidgetView)
            add("the_line", theLineWidgetView)
            // Le widget d'actualités se cache aussi quand il n'a rien à montrer.
            add("news", newsWidgetView) { MainClickerPreferences.isNewsWidgetEnabled(this@MainClickerActivity) }
            add("civitai", findViewById(R.id.civitai_widget)) { true }
            findViewById<View>(android.R.id.content).viewTreeObserver.addOnGlobalLayoutListener(onLayout)
        }

        val refit = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> applyImageFit() }
        clickerBannerView.addOnLayoutChangeListener(refit)
        rpgBandView.addOnLayoutChangeListener(refit)

        bannerViewCache = mapOf(
            "earth" to Pair(findViewById(R.id.main_clicker_label_earth), earthToggle),
            "chess" to Pair(findViewById(R.id.main_clicker_label_chess), chessToggle),
            "draughts" to Pair(findViewById(R.id.main_clicker_label_draughts), draughtsToggle),
            "sudoku" to Pair(findViewById(R.id.main_clicker_label_sudoku), sudokuToggle),
            "2048" to Pair(findViewById(R.id.main_clicker_label_2048), game2048Toggle),
            "crypto" to Pair(findViewById(R.id.main_clicker_label_crypto), cryptoToggle),
            "news" to Pair(findViewById(R.id.main_clicker_label_news), newsToggle),
            "solitaire" to Pair(findViewById(R.id.main_clicker_label_solitaire), solitaireToggle),
            "blackjack" to Pair(findViewById(R.id.main_clicker_label_blackjack), blackjackToggle),
            "color_stack" to Pair(findViewById(R.id.main_clicker_label_color_stack), colorStackToggle),
            "clicker" to Pair(findViewById(R.id.main_clicker_label_clicker), clickerToggle),
            "music" to Pair(findViewById(R.id.main_clicker_label_music), musicToggle),
            "pipetap" to Pair(findViewById(R.id.main_clicker_label_pipetap), pipeTapToggle),
            "the_line" to Pair(findViewById(R.id.main_clicker_label_the_line), theLineToggle),
            "rpg" to Pair(findViewById(R.id.main_clicker_label_rpg), rpgToggle),
        )

        clickerBannerView.applyOpacity(MainClickerPreferences.getClickerOpacityPercent(this))
        clickerBannerView.post {
            clickerBannerView.applySize(MainClickerPreferences.getClickerHeightDp(this))
        }
        com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber.mantissaFractionDigits =
            MainClickerPreferences.getClickerDecimalDigits(this)
        com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber.useAlphaFormat =
            MainClickerPreferences.isClickerAlphaFormat(this)
        clickerToggle.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setClickerEnabled(this, isChecked)
            clickerBannerView.visibility = if (isChecked) View.VISIBLE else View.GONE
            applyBannerTapZone()
            atomSpringView.visibility = if (isChecked && MainClickerPreferences.isAtomSpringEnabled(this)) View.VISIBLE else View.GONE
            if (isChecked) clickerViewModel.startGameLoop() else clickerViewModel.stopGameLoop()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                clickerViewModel.state.collect { state ->
                    if (clickerBannerView.visibility == View.VISIBLE) {
                        clickerBannerView.update(state)
                        clickerBannerView.setShopAffordable(computeShopPlusAffordable(state))
                    }
                    if (shopDialog?.isShowing == true) {
                        updateShopViews(state)
                    }
                    if (blackjackWidgetView.visibility == View.VISIBLE && state.neutrinos != lastBlackjackNeutrinos) {
                        lastBlackjackNeutrinos = state.neutrinos
                        blackjackWidgetView.setNeutrinoBalance(state.neutrinos)
                    }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                clickerViewModel.frenzyUiState.collect { frenzyState ->
                    if (clickerBannerView.visibility == View.VISIBLE) {
                        clickerBannerView.bindFrenzy(frenzyState)
                    }
                }
            }
        }

        achievementToastContainer = findViewById(R.id.achievement_toast_container)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                clickerViewModel.achievementUnlocked.collect { achievement ->
                    showAchievementToast(achievement)
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                clickerViewModel.critHit.collect {
                    if (clickerBannerView.visibility == View.VISIBLE) {
                        spawnCritAtom(lastCritTouchX, lastCritTouchY)
                    }
                    clickerSoundEngine.playCritClick()
                }
            }
        }

        setupOpacityLongPress()
        setBannerExpanded(false)

        cryptoWidgetView.updatePrices(null, null, null, null)
        cryptoWidgetView.showLoading()
        reloadPreferences()
        CivitaiSlideshow.preferences(this).registerOnSharedPreferenceChangeListener(redVisibilityListener)
    }

    override fun onStart() {
        super.onStart()
        applyKeepScreenOnPreference()
        val restoreGeneration = com.Atom2Universe.app.crypto.sync.GamesSyncManager.restoreGeneration(this)
        if (restoreGeneration != seenRestoreGeneration) {
            // Une partie a été restaurée depuis l'écran Cloud pendant que le clicker était
            // en arrière-plan. onStop() a déjà sauvegardé l'ancienne partie AVANT la
            // restauration : on relit donc le disque, et seulement ensuite on relance la
            // boucle — sinon sa sauvegarde automatique écraserait la partie restaurée.
            seenRestoreGeneration = restoreGeneration
            lifecycleScope.launch {
                clickerViewModel.reloadFromDisk()
                if (clickerToggle.isChecked) clickerViewModel.startGameLoop()
            }
        } else if (clickerToggle.isChecked) {
            clickerViewModel.startGameLoop()
        }
        if (rpgToggle.isChecked) rpgBand?.start()
        startRefreshLoop()
        if (MainClickerPreferences.isEarthWidgetEnabled(this)) startAstronomyLoop()
        startEurUsdLoop()
        if (bannerExpanded) scheduleHideBanner()
    }

    override fun onResume() {
        super.onResume()
        clickerInForeground = true
        val resetFlags   = getSharedPreferences("pending_reset_flags", MODE_PRIVATE)
        val resetStats   = resetFlags.getBoolean("reset_stats",   false)
        val resetClicker = resetFlags.getBoolean("reset_clicker", false)
        val resetBigBang = resetFlags.getBoolean("reset_big_bang", false)
        if (resetStats || resetClicker) {
            resetFlags.edit { remove("reset_stats"); remove("reset_clicker") }
            clickerViewModel.applyPendingReset(resetStats, resetClicker)
        }
        if (resetBigBang) {
            resetFlags.edit { remove("reset_big_bang") }
            clickerViewModel.applyBigBangReset()
        }
        clickerViewModel.resumeOfflineGains()
        clickerViewModel.refreshElementBonuses()
        clickerViewModel.refreshFusionBonuses()
        clickerViewModel.refreshFusionAvailability()
        clickerBannerView.refreshDrawMultiplier()
        clickerViewModel.awardGachaTickets()
        clickerViewModel.refreshNeutrinoBalance()
        reloadPreferences()
        val sorting = pendingSorting
        pendingSorting = null
        if (sorting != null) applyCivitaiSorting(sorting) else reloadBackground(force = false)
        if (MainClickerPreferences.isChessWidgetEnabled(this)) {
            chessWidgetView.reload()
        }
        if (MainClickerPreferences.isDraughtsWidgetEnabled(this)) {
            draughtsWidgetView.reload()
        }
        if (MainClickerPreferences.isSudokuWidgetEnabled(this)) {
            sudokuWidgetView.reload(lifecycleScope)
        }
        if (MainClickerPreferences.isGame2048WidgetEnabled(this)) {
            game2048WidgetView.reload()
        }
        if (MainClickerPreferences.isSolitaireWidgetEnabled(this)) {
            solitaireWidgetView.reload(lifecycleScope)
        }
        if (MainClickerPreferences.isColorStackWidgetEnabled(this)) {
            colorStackWidgetView.reload()
        }
        if (MainClickerPreferences.isTheLineWidgetEnabled(this)) {
            theLineWidgetView.reload()
        }
        if (MainClickerPreferences.isBlackjackWidgetEnabled(this)) {
            blackjackWidgetView.reload()
        }
        floatingWebWidget.onResume()
        clickerSoundEngine.start()
        clickerSoundEngine.muted = !MainClickerPreferences.isClickerSoundEnabled(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pending_export_site", pendingExportSite?.name)
        outState.putString("pending_civitai_save", pictureAwaitingPermission)
    }

    override fun onPause() {
        clickerInForeground = false
        sourcePopup?.dismiss()
        cancelCivitaiBatch()
        if (usingCivitai) {
            stopBackgroundLoop()
            civitaiImageJob?.cancel()
        }
        clickerSoundEngine.stop()
        floatingWebWidget.onPause()
        colorStackWidgetView.cancelTimer()
        widgetPlaces.save()
        super.onPause()
    }

    override fun onDestroy() {
        CivitaiSlideshow.preferences(this).unregisterOnSharedPreferenceChangeListener(redVisibilityListener)
        floatingWebWidget.onDestroy()
        // La page se ferme pour de bon : l'Aventure écrit sa partie et lâche ses dessins (rien ne reste en mémoire).
        if (isFinishing && rpgBand != null) com.Atom2Universe.app.crypto.rpg.ui.RpgGame.release(this)
        super.onDestroy()
    }


    override fun onStop() {
        bannerHandler.removeCallbacks(hideBannerRunnable)
        clickerViewModel.stopGameLoop()
        clickerViewModel.save()
        rpgBand?.stop()
        stopBackgroundLoop()
        stopRefreshLoop()
        stopAstronomyLoop()
        stopEurUsdLoop()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        cryptoWidgetView.keepScreenOn = false
        backgroundImageView.keepScreenOn = false
        super.onStop()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (bannerExpanded && ev.actionMasked == MotionEvent.ACTION_DOWN) scheduleHideBanner()
        return super.dispatchTouchEvent(ev)
    }

    private var lastCritTouchX = 0f
    private var lastCritTouchY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Appelé seulement si aucune vue enfant n'a consommé l'event.
        // L'Aventure seule (sans le clicker) : un toucher n'importe où sur la page donne un coup de main au combat.
        if (clickerBannerView.visibility != View.VISIBLE && rpgBandView.visibility == View.VISIBLE &&
            (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN)) {
            rpgBand?.helpTap()
        }
        if (clickerBannerView.visibility == View.VISIBLE) {
            // Chaque nouveau doigt posé = 1 clic. On retourne true pour continuer
            // à recevoir ACTION_POINTER_DOWN (multi-touch).
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN,
                MotionEvent.ACTION_POINTER_DOWN -> {
                    val idx = event.actionIndex
                    lastCritTouchX = event.getX(idx)
                    lastCritTouchY = event.getY(idx)
                    clickerViewModel.registerClick()
                    clickerBannerView.onClickRegistered()
                    if (atomSpringView.visibility == View.VISIBLE) atomSpringView.registerClick()
                    clickerSoundEngine.playClick()
                }
            }
            return true
        }
        return super.onTouchEvent(event)
    }

    // ── Shop du clicker ───────────────────────────────────────────────────────

    /**
     * Fenêtre récapitulant les récompenses en neutrinos de chaque jeu.
     * Le contenu est généré à partir de [NeutrinoRewards.summary] : modifier un
     * montant dans NeutrinoRewards met à jour cet affichage automatiquement.
     */
    private fun showNeutrinoRewardsDialog() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val accent = TypedValue().also { theme.resolveAttribute(R.attr.a2uMidiAccent, it, true) }.data
        val mono = android.graphics.Typeface.MONOSPACE

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        for (entry in NeutrinoRewards.summary(this)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(7), 0, dp(7))
            }
            val left = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            left.addView(TextView(this).apply {
                text = getString(entry.titleRes)
                setTextColor(uiPalette.text)
                textSize = 14f
                typeface = mono
            })
            left.addView(TextView(this).apply {
                text = getString(entry.noteRes)
                setTextColor(uiPalette.tertiary)
                textSize = 11f
                typeface = mono
            })
            val value = TextView(this).apply {
                text = entry.value
                setTextColor(accent)
                textSize = 14f
                typeface = mono
                gravity = Gravity.END
                setPadding(dp(12), 0, 0, 0)
            }
            row.addView(left)
            row.addView(value)
            container.addView(row)
        }

        val scroll = ScrollView(this).apply { addView(container) }

        com.Atom2Universe.app.util.ImmersiveAlertDialogBuilder(this)
            .setTitle(R.string.neutrino_info_title)
            .setView(scroll)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showShopDialog() {
        if (shopDialog?.isShowing == true) return
        clickerViewModel.refreshNeutrinoBalance()
        shopHasHadBigBang = clickerViewModel.getBigBangCount() > 0
        val view = layoutInflater.inflate(R.layout.view_clicker_shop, null)

        shopGodFingerLevelView  = view.findViewById(R.id.shop_god_finger_level)
        shopGodFingerPriceView  = view.findViewById(R.id.shop_god_finger_price)
        bindShopQuantity(view.findViewById(R.id.shop_god_finger_mult), AtomShopUpgrade.GOD_FINGER)
        bindShopPlusToggle(view.findViewById(R.id.shop_god_finger_plus), AtomShopUpgrade.GOD_FINGER)
        shopStarCoreLevelView   = view.findViewById(R.id.shop_star_core_level)
        shopStarCorePriceView   = view.findViewById(R.id.shop_star_core_price)
        bindShopQuantity(view.findViewById(R.id.shop_star_core_mult), AtomShopUpgrade.STAR_CORE)
        bindShopPlusToggle(view.findViewById(R.id.shop_star_core_plus), AtomShopUpgrade.STAR_CORE)
        view.findViewById<SwitchCompat>(R.id.shop_auto_buy).apply {
            visibility = if (shopHasHadBigBang) View.VISIBLE else View.GONE
            isChecked = clickerViewModel.shopAutoBuyEnabled
            setOnCheckedChangeListener { _, enabled -> clickerViewModel.shopAutoBuyEnabled = enabled }
        }
        shopCritSection         = view.findViewById(R.id.shop_crit_section)
        shopQuarkBalance        = view.findViewById(R.id.shop_quark_balance)
        shopGamowLevelView      = view.findViewById(R.id.shop_gamow_level)
        shopGamowEffectView     = view.findViewById(R.id.shop_gamow_effect)
        shopGamowCostView       = view.findViewById(R.id.shop_gamow_cost)
        shopGamowBuyBtn         = view.findViewById(R.id.shop_gamow_buy)
        shopFermiLevelView      = view.findViewById(R.id.shop_fermi_level)
        shopFermiEffectView     = view.findViewById(R.id.shop_fermi_effect)
        shopFermiCostView       = view.findViewById(R.id.shop_fermi_cost)
        shopFermiBuyBtn         = view.findViewById(R.id.shop_fermi_buy)
        shopNeutrinoBalance     = view.findViewById(R.id.shop_neutrino_balance)
        view.findViewById<View>(R.id.shop_neutrino_info)?.setOnClickListener { showNeutrinoRewardsDialog() }
        shopNeutrinoTicketEffectView = view.findViewById(R.id.shop_neutrino_ticket_effect)
        shopNeutrinoTicketCostView   = view.findViewById(R.id.shop_neutrino_ticket_cost)
        shopNeutrinoTicketBuyBtn     = view.findViewById(R.id.shop_neutrino_ticket_buy)
        shopNeutrinoTicketBuyBtn?.setOnClickListener { clickerViewModel.buyNeutrinoTicket() }
        shopApcToApsLevelView   = view.findViewById(R.id.shop_apc_to_aps_level)
        shopApcToApsEffectView  = view.findViewById(R.id.shop_apc_to_aps_effect)
        shopApcToApsCostView    = view.findViewById(R.id.shop_apc_to_aps_cost)
        shopApsToApcLevelView   = view.findViewById(R.id.shop_aps_to_apc_level)
        shopApsToApcEffectView  = view.findViewById(R.id.shop_aps_to_apc_effect)
        shopApsToApcCostView    = view.findViewById(R.id.shop_aps_to_apc_cost)
        shopStatLifetime            = view.findViewById(R.id.shop_stat_lifetime)
        shopStatAllTimeTotal        = view.findViewById(R.id.shop_stat_all_time_total)
        shopStatAllTimeRow          = view.findViewById(R.id.shop_stat_all_time_row)
        shopStatAllTimeDividerTop   = view.findViewById(R.id.shop_stat_all_time_divider_top)
        shopStatAllTimeDividerBottom = view.findViewById(R.id.shop_stat_all_time_divider_bottom)
        shopStatApc            = view.findViewById(R.id.shop_stat_apc)
        shopStatAps            = view.findViewById(R.id.shop_stat_aps)
        bdApcShopBaseRow       = view.findViewById(R.id.bd_apc_shop_base_row)
        bdApcShopBase          = view.findViewById(R.id.bd_apc_shop_base)
        bdApcElemFlatRow       = view.findViewById(R.id.bd_apc_elem_flat_row)
        bdApcElemFlat          = view.findViewById(R.id.bd_apc_elem_flat)
        bdApcElemMultRow       = view.findViewById(R.id.bd_apc_elem_mult_row)
        bdApcElemMult          = view.findViewById(R.id.bd_apc_elem_mult)
        bdApcFusionMultRow     = view.findViewById(R.id.bd_apc_fusion_mult_row)
        bdApcFusionMult        = view.findViewById(R.id.bd_apc_fusion_mult)
        bdApcConvRow           = view.findViewById(R.id.bd_apc_conv_row)
        bdApcConv              = view.findViewById(R.id.bd_apc_conv)
        bdApcFactoryMultRow    = view.findViewById(R.id.bd_apc_factory_mult_row)
        bdApcFactoryMult       = view.findViewById(R.id.bd_apc_factory_mult)
        bdApcFrenzyMultRow     = view.findViewById(R.id.bd_apc_frenzy_mult_row)
        bdApcFrenzyMult        = view.findViewById(R.id.bd_apc_frenzy_mult)
        bdApsShopBaseRow       = view.findViewById(R.id.bd_aps_shop_base_row)
        bdApsShopBase          = view.findViewById(R.id.bd_aps_shop_base)
        bdApsElemFlatRow       = view.findViewById(R.id.bd_aps_elem_flat_row)
        bdApsElemFlat          = view.findViewById(R.id.bd_aps_elem_flat)
        bdApsElemMultRow       = view.findViewById(R.id.bd_aps_elem_mult_row)
        bdApsElemMult          = view.findViewById(R.id.bd_aps_elem_mult)
        bdApsFusionMultRow     = view.findViewById(R.id.bd_aps_fusion_mult_row)
        bdApsFusionMult        = view.findViewById(R.id.bd_aps_fusion_mult)
        bdApsConvRow           = view.findViewById(R.id.bd_aps_conv_row)
        bdApsConv              = view.findViewById(R.id.bd_aps_conv)
        bdApsFactoryMultRow    = view.findViewById(R.id.bd_aps_factory_mult_row)
        bdApsFactoryMult       = view.findViewById(R.id.bd_aps_factory_mult)
        bdApsFrenzyMultRow     = view.findViewById(R.id.bd_aps_frenzy_mult_row)
        bdApsFrenzyMult        = view.findViewById(R.id.bd_aps_frenzy_mult)
        shopStatTotalClicks    = view.findViewById(R.id.shop_stat_total_clicks)
        shopStatFrenzies       = view.findViewById(R.id.shop_stat_frenzies)
        shopStatMaxApcClicks   = view.findViewById(R.id.shop_stat_max_apc_clicks)
        shopStatMaxCps         = view.findViewById(R.id.shop_stat_max_cps)
        shopStatPlayTime       = view.findViewById(R.id.shop_stat_play_time)
        shopStatProdApc        = view.findViewById(R.id.shop_stat_prod_apc)
        shopStatProdAps        = view.findViewById(R.id.shop_stat_prod_aps)
        shopProdBar            = view.findViewById(R.id.shop_prod_bar)
        shopCollectionsProgress        = view.findViewById(R.id.shop_collections_progress)
        shopRarityCollectionsContainer = view.findViewById(R.id.shop_rarity_collections_container)
        buildRarityCollectionsShopItems()
        shopAchievementProgress   = view.findViewById(R.id.shop_achievement_progress)
        shopAchievementsContainer = view.findViewById(R.id.shop_achievements_container)
        buildAchievementShopItems()
        buildFactoryShopItems(view.findViewById(R.id.shop_factories_container))

        shopGodFingerBuyBtn = view.findViewById(R.id.shop_god_finger_buy)
        shopGodFingerBuyBtn?.setOnClickListener {
            clickerViewModel.buyUpgrade(AtomShopUpgrade.GOD_FINGER)
        }
        shopStarCoreBuyBtn = view.findViewById(R.id.shop_star_core_buy)
        shopStarCoreBuyBtn?.setOnClickListener {
            clickerViewModel.buyUpgrade(AtomShopUpgrade.STAR_CORE)
        }
        shopApcToApsBuyBtn = view.findViewById(R.id.shop_apc_to_aps_buy)
        shopApcToApsBuyBtn?.setOnClickListener {
            clickerViewModel.buyApcToAps()
        }
        shopApsToApcBuyBtn = view.findViewById(R.id.shop_aps_to_apc_buy)
        shopApsToApcBuyBtn?.setOnClickListener {
            clickerViewModel.buyApsToApc()
        }
        shopGamowBuyBtn?.setOnClickListener { clickerViewModel.buyCritChance() }
        shopFermiBuyBtn?.setOnClickListener  { clickerViewModel.buyCritDamage() }
        updateShopViews(clickerViewModel.state.value)

        val dialog = com.Atom2Universe.app.util.ImmersiveDialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setGravity(Gravity.CENTER)
        dialog.setContentView(view)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            (resources.displayMetrics.heightPixels * 0.80).toInt()
        )
        dialog.setOnDismissListener {
            shopGodFingerLevelView = null
            shopGodFingerPriceView = null
            shopGodFingerBuyBtn    = null
            shopStarCoreLevelView  = null
            shopStarCorePriceView  = null
            shopStarCoreBuyBtn     = null
            shopCritSection        = null
            shopQuarkBalance       = null
            shopGamowLevelView     = null
            shopGamowEffectView    = null
            shopGamowCostView      = null
            shopGamowBuyBtn        = null
            shopFermiLevelView     = null
            shopFermiEffectView    = null
            shopFermiCostView      = null
            shopFermiBuyBtn        = null
            shopNeutrinoBalance    = null
            shopNeutrinoTicketEffectView = null
            shopNeutrinoTicketCostView   = null
            shopNeutrinoTicketBuyBtn     = null
            shopApcToApsLevelView  = null
            shopApcToApsEffectView = null
            shopApcToApsCostView   = null
            shopApcToApsBuyBtn     = null
            shopApsToApcLevelView  = null
            shopApsToApcEffectView = null
            shopApsToApcCostView   = null
            shopApsToApcBuyBtn     = null
            shopStatLifetime             = null
            shopStatAllTimeTotal         = null
            shopStatAllTimeRow           = null
            shopStatAllTimeDividerTop    = null
            shopStatAllTimeDividerBottom = null
            shopStatApc            = null
            shopStatAps            = null
            bdApcShopBaseRow = null; bdApcShopBase = null
            bdApcElemFlatRow = null; bdApcElemFlat = null
            bdApcElemMultRow = null; bdApcElemMult = null
            bdApcFusionMultRow = null; bdApcFusionMult = null
            bdApcConvRow = null; bdApcConv = null
            bdApcFactoryMultRow = null; bdApcFactoryMult = null
            bdApcFrenzyMultRow = null; bdApcFrenzyMult = null
            bdApsShopBaseRow = null; bdApsShopBase = null
            bdApsElemFlatRow = null; bdApsElemFlat = null
            bdApsElemMultRow = null; bdApsElemMult = null
            bdApsFusionMultRow = null; bdApsFusionMult = null
            bdApsConvRow = null; bdApsConv = null
            bdApsFactoryMultRow = null; bdApsFactoryMult = null
            bdApsFrenzyMultRow = null; bdApsFrenzyMult = null
            shopStatTotalClicks    = null
            shopStatFrenzies       = null
            shopStatMaxApcClicks   = null
            shopStatMaxCps         = null
            shopStatPlayTime       = null
            shopStatProdApc        = null
            shopStatProdAps        = null
            shopProdBar            = null
            shopCollectionsProgress        = null
            shopRarityCollectionsContainer = null
            shopAchievementProgress        = null
            shopAchievementsContainer      = null
            shopFactoryCountViews.clear()
            shopFactoryEffectViews.clear()
            shopFactoryPriceViews.clear()
            shopFactoryBuyBtns.clear()
            shopDialog = null
        }
        shopDialog = dialog
        dialog.show()
        com.Atom2Universe.app.audio.AudioStyle.styleDialog(dialog)
    }

    // ── Popup atome sur clic critique ─────────────────────────────────────────

    private fun spawnCritAtom(x: Float, y: Float) {
        val variant = kotlin.random.Random.nextInt(com.Atom2Universe.app.crypto.clicker.AnimatedAtomRenderer.VARIANT_COUNT)
        val density  = resources.displayMetrics.density
        val sizePx   = (56 * density).toInt()
        val rootView = findViewById<ViewGroup>(android.R.id.content)
        val floorY   = rootView.height.toFloat() - sizePx

        val img = object : View(this) {
            private val started = android.os.SystemClock.uptimeMillis()
            override fun onDraw(canvas: android.graphics.Canvas) {
                critAtomRenderer.draw(canvas, width / 2f, height / 2f, width.toFloat(), variant,
                    (android.os.SystemClock.uptimeMillis() - started) / 1000f)
                // Le dessin de l'atome (petit) suit ~30 i/s ; le vol, porté par translation/rotation,
                // reste fluide à chaque image.
                if (isShown && windowVisibility == VISIBLE) postInvalidateDelayed(CRIT_ATOM_FRAME_MS)
            }
        }
        img.layoutParams = ViewGroup.LayoutParams(sizePx, sizePx)
        img.translationX = x - sizePx / 2f
        img.translationY = y - sizePx / 2f
        img.scaleX = 0f
        img.scaleY = 0f
        img.alpha  = 1f
        rootView.addView(img)

        // Physique
        val gravity     = 900f * density
        val bounceCoeff = 0.65f
        val initialVY   = -650f * density
        val initialVX   = ((Math.random() - 0.5) * 400 * density).toFloat()

        val leftX  = 0f
        val rightX = rootView.width.toFloat() - sizePx

        var posX  = x - sizePx / 2f
        var posY  = y - sizePx / 2f
        var velX  = initialVX
        var velY  = initialVY
        var angle = (Math.random() * 360).toFloat()
        var velAngle = (initialVX / density) * 0.04f
        var lastMs = -1L
        val startMs = System.currentTimeMillis()
        val totalMs = 5000L
        val fadeMs  = 4000L

        // Phase 1 : pop-in overshoot rapide
        img.animate()
            .scaleX(1.35f).scaleY(1.35f)
            .setDuration(90)
            .setInterpolator(android.view.animation.OvershootInterpolator(4f))
            .withEndAction {
                img.animate()
                    .scaleX(1f).scaleY(1f)
                    .setDuration(90)
                    .withEndAction {
                        // Phase 2 : boucle physique
                        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                            duration = totalMs
                            addUpdateListener {
                                val nowMs = System.currentTimeMillis()
                                if (lastMs < 0L) { lastMs = nowMs; return@addUpdateListener }
                                val dt = ((nowMs - lastMs) / 1000.0).toFloat().coerceAtMost(0.05f)
                                lastMs = nowMs

                                velY += gravity * dt
                                posX += velX * dt
                                posY += velY * dt

                                // Sol
                                if (posY >= floorY) {
                                    posY = floorY
                                    velY = -velY * bounceCoeff
                                    velX *= 0.95f
                                    velAngle *= 0.7f
                                    if (kotlin.math.abs(velY) < 30f * density) velY = 0f
                                }
                                // Plafond
                                if (posY <= 0f) {
                                    posY = 0f
                                    velY = -velY * bounceCoeff
                                }
                                // Mur gauche
                                if (posX <= leftX) {
                                    posX = leftX
                                    velX = -velX * bounceCoeff
                                }
                                // Mur droit
                                if (posX >= rightX) {
                                    posX = rightX
                                    velX = -velX * bounceCoeff
                                }

                                angle += velAngle * dt * 60f
                                img.translationX = posX
                                img.translationY = posY
                                img.rotation = angle

                                val elapsed = nowMs - startMs
                                if (elapsed > fadeMs) {
                                    img.alpha = 1f - (elapsed - fadeMs).toFloat() / (totalMs - fadeMs)
                                }
                            }
                            addListener(object : android.animation.AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: android.animation.Animator) {
                                    rootView.removeView(img)
                                }
                            })
                            start()
                        }
                    }.start()
            }.start()
    }

    private fun showAchievementToast(achievement: com.Atom2Universe.app.crypto.clicker.ClickerAchievement) {
        achievementToastJob?.cancel()
        val toast = achievementToastContainer
        toast.animate().cancel()

        toast.findViewById<TextView>(R.id.achievement_toast_name)?.text = getString(achievement.nameRes)
        toast.findViewById<TextView>(R.id.achievement_toast_flavor)?.text = getString(achievement.flavorRes)
        toast.findViewById<TextView>(R.id.achievement_toast_target)?.text = achievement.targetText

        toast.visibility = View.VISIBLE
        toast.alpha = 0f
        toast.translationY = -200f
        toast.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(350)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()

        achievementToastJob = lifecycleScope.launch {
            delay(3_500L)
            toast.animate()
                .alpha(0f)
                .translationY(-120f)
                .setDuration(300)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .withEndAction { toast.visibility = View.INVISIBLE }
                .start()
        }
    }

    private fun buildFactoryShopItems(container: LinearLayout) {
        shopFactoryCountViews.clear()
        shopFactoryEffectViews.clear()
        shopFactoryPriceViews.clear()
        shopFactoryBuyBtns.clear()
        container.removeAllViews()

        val dp      = resources.displayMetrics.density
        val dp1     = dp.toInt()
        val dp6     = (6 * dp).toInt()
        val dp8     = (8 * dp).toInt()
        val dp14    = (14 * dp).toInt()
        val dp28    = (28 * dp).toInt()
        val dp36    = (36 * dp).toInt()

        val compact = resources.configuration.screenWidthDp < 600
        for ((index, upgrade) in AtomShopUpgrade.factories.withIndex()) {
            val type = requireNotNull(upgrade.factory)
            if (index > 0) {
                val isPairBoundary = index % 2 == 0
                val sep = View(this)
                sep.setBackgroundColor(if (isPairBoundary) (0x2D3748 or 0xFF000000.toInt()) else (0x1E293B or 0xFF000000.toInt()))
                val sepP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp1)
                sepP.topMargin    = if (isPairBoundary) dp8 else 0
                sepP.bottomMargin = if (isPairBoundary) dp14 else dp8
                container.addView(sep, sepP)
            }

            val row = LinearLayout(this)
            row.orientation = if (compact) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            row.gravity     = Gravity.CENTER_VERTICAL
            val rowP = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            rowP.bottomMargin = if (index % 2 == 0) dp6 else dp14
            row.layoutParams = rowP

            // Sur téléphone, garder toute la largeur pour le nom et l'effet de l'usine.
            val details = if (compact) LinearLayout(this).also {
                it.gravity = Gravity.CENTER_VERTICAL
                row.addView(it, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            } else row
            val controls = if (compact) LinearLayout(this).also {
                it.gravity = Gravity.END or Gravity.CENTER_VERTICAL
                row.addView(it, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            } else row

            val icon = TextView(this)
            icon.text     = factoryIcon(type)
            icon.textSize = 22f
            icon.gravity  = Gravity.CENTER
            icon.layoutParams = LinearLayout.LayoutParams(dp28, LinearLayout.LayoutParams.WRAP_CONTENT)
            details.addView(icon)

            val textCol = LinearLayout(this)
            textCol.orientation = LinearLayout.VERTICAL
            textCol.setPadding(dp8, 0, 0, 0)
            textCol.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val nameRow = LinearLayout(this)
            nameRow.orientation = LinearLayout.HORIZONTAL
            nameRow.gravity = Gravity.CENTER_VERTICAL

            val nameView = TextView(this)
            nameView.text     = getString(factoryNameRes(type))
            nameView.setTextColor(uiPalette.text)
            nameView.textSize = 16f
            nameView.typeface = android.graphics.Typeface.MONOSPACE
            nameRow.addView(nameView)

            val countView = TextView(this)
            countView.setTextColor(uiPalette.secondary)
            countView.textSize = 13f
            countView.typeface = android.graphics.Typeface.MONOSPACE
            countView.setPadding(dp8, 0, 0, 0)
            shopFactoryCountViews[type] = countView
            nameRow.addView(countView)

            textCol.addView(nameRow)

            val effectView = TextView(this)
            effectView.text     = ""
            effectView.setTextColor(uiPalette.secondary)
            effectView.textSize = 12f
            effectView.typeface = android.graphics.Typeface.MONOSPACE
            shopFactoryEffectViews[type] = effectView
            textCol.addView(effectView)

            details.addView(textCol)

            val plusView = TextView(this)
            plusView.text     = "+"
            plusView.textSize = 18f
            plusView.gravity  = Gravity.CENTER
            plusView.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            plusView.layoutParams = LinearLayout.LayoutParams((32 * dp).toInt(), (32 * dp).toInt())
            val plusValue = android.util.TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, plusValue, true)
            plusView.setBackgroundResource(plusValue.resourceId)
            plusView.contentDescription = getString(R.string.clicker_shop_plus_toggle_desc)
            bindShopPlusToggle(plusView, upgrade)
            controls.addView(plusView)

            val priceView = TextView(this)
            priceView.text     = "—"
            priceView.setTextColor(uiPalette.secondary)
            priceView.textSize = 15f
            priceView.typeface = android.graphics.Typeface.MONOSPACE
            priceView.setPadding(0, 0, dp6, 0)
            shopFactoryPriceViews[type] = priceView
            controls.addView(priceView)

            val quantityButton = layoutInflater.inflate(R.layout.button_clicker_shop_quantity, controls, false) as Button
            bindShopQuantity(quantityButton, upgrade)
            controls.addView(quantityButton)

            val buyBtn = Button(this)
            buyBtn.text     = getString(R.string.clicker_shop_buy)
            buyBtn.textSize = 13f
            buyBtn.setTextColor(uiPalette.onAccent)
            buyBtn.setPadding(dp14, 0, dp14, 0)
            buyBtn.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp36)
            buyBtn.backgroundTintList = android.content.res.ColorStateList.valueOf(uiPalette.accent)
            buyBtn.setOnClickListener { clickerViewModel.buyUpgrade(upgrade) }
            shopFactoryBuyBtns[type] = buyBtn
            controls.addView(buyBtn)

            container.addView(row)
        }
    }

    private fun factoryIcon(type: com.Atom2Universe.app.crypto.clicker.FactoryType) = when (type) {
        com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_ACCELERATOR -> "⚡"
        com.Atom2Universe.app.crypto.clicker.FactoryType.FUSION_REACTOR     -> "♨"
        com.Atom2Universe.app.crypto.clicker.FactoryType.HADRON_COLLIDER    -> "⊕"
        com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_INJECTOR    -> "⇑"
        com.Atom2Universe.app.crypto.clicker.FactoryType.PLASMA_CATALYST    -> "≈"
        com.Atom2Universe.app.crypto.clicker.FactoryType.SYNCHROTRON        -> "↺"
    }

    private fun factoryNameRes(type: com.Atom2Universe.app.crypto.clicker.FactoryType) = when (type) {
        com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_ACCELERATOR -> R.string.clicker_factory_proton_accel_name
        com.Atom2Universe.app.crypto.clicker.FactoryType.FUSION_REACTOR     -> R.string.clicker_factory_fusion_reactor_name
        com.Atom2Universe.app.crypto.clicker.FactoryType.HADRON_COLLIDER    -> R.string.clicker_factory_hadron_collider_name
        com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_INJECTOR    -> R.string.clicker_factory_proton_injector_name
        com.Atom2Universe.app.crypto.clicker.FactoryType.PLASMA_CATALYST    -> R.string.clicker_factory_plasma_catalyst_name
        com.Atom2Universe.app.crypto.clicker.FactoryType.SYNCHROTRON        -> R.string.clicker_factory_synchrotron_name
    }

    private fun factoryButtonColor(type: com.Atom2Universe.app.crypto.clicker.FactoryType) = when (type) {
        com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_ACCELERATOR -> 0xFFD97706.toInt()
        com.Atom2Universe.app.crypto.clicker.FactoryType.FUSION_REACTOR     -> 0xFF1D4ED8.toInt()
        com.Atom2Universe.app.crypto.clicker.FactoryType.HADRON_COLLIDER    -> 0xFF7C3AED.toInt()
        com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_INJECTOR    -> 0xFF92400E.toInt()
        com.Atom2Universe.app.crypto.clicker.FactoryType.PLASMA_CATALYST    -> 0xFF1E3A8A.toInt()
        com.Atom2Universe.app.crypto.clicker.FactoryType.SYNCHROTRON        -> 0xFF4C1D95.toInt()
    }

    private fun factoryEffectText(
        type: com.Atom2Universe.app.crypto.clicker.FactoryType,
        counts: Map<com.Atom2Universe.app.crypto.clicker.FactoryType, Int>
    ): String {
        val count = counts[type] ?: 0
        return when (type) {
            com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_ACCELERATOR ->
                getString(R.string.clicker_factory_effect_apc, count * 10)
            com.Atom2Universe.app.crypto.clicker.FactoryType.FUSION_REACTOR ->
                getString(R.string.clicker_factory_effect_aps, count * 10)
            com.Atom2Universe.app.crypto.clicker.FactoryType.HADRON_COLLIDER ->
                getString(R.string.clicker_factory_effect_mixed, count * 15, count * 5)
            com.Atom2Universe.app.crypto.clicker.FactoryType.PROTON_INJECTOR,
            com.Atom2Universe.app.crypto.clicker.FactoryType.PLASMA_CATALYST,
            com.Atom2Universe.app.crypto.clicker.FactoryType.SYNCHROTRON ->
                String.format(java.util.Locale.getDefault(), "×%.2f", 1.0 + count * 0.20)
        }
    }

    private fun buildRarityCollectionsShopItems() {
        val container = shopRarityCollectionsContainer ?: return
        container.removeAllViews()

        val dp = resources.displayMetrics.density
        val dp1  = dp.toInt()
        val dp8  = (dp * 8).toInt()
        val dp12 = (dp * 12).toInt()

        val rarities = com.Atom2Universe.app.crypto.gacha.GachaRarity.entries
        var completedCount = 0
        var previousComplete = true

        for ((index, rarity) in rarities.withIndex()) {
            val atomicNumbers = com.Atom2Universe.app.crypto.gacha.atomicNumbersOf(rarity)
            val total  = atomicNumbers.size
            // hasEverObtained : la progression reste acquise même si les copies sont
            // consommées par une fusion (cf. completedRarityCount).
            val owned  = atomicNumbers.count { periodicStore.hasEverObtained(it) }
            val isComplete = owned == total
            val isLocked   = !previousComplete

            // Séparateur
            val divider = View(this)
            divider.setBackgroundColor(uiPalette.outline)
            val divParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp1)
            divParams.topMargin    = dp8
            divParams.bottomMargin = dp8
            container.addView(divider, divParams)

            // Ligne
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL

            // Icône
            val icon = TextView(this)
            icon.text     = if (isLocked) "🔒" else if (isComplete) "✅" else "○"
            icon.textSize = 18f
            icon.setPadding(0, 0, dp12, 0)
            row.addView(icon)

            // Texte (nom + bonus)
            val textBlock = LinearLayout(this)
            textBlock.orientation = LinearLayout.VERTICAL
            textBlock.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val nameView = TextView(this)
            nameView.text      = getString(rarity.nameRes)
            nameView.textSize  = 13f
            nameView.setTextColor(if (isLocked) uiPalette.tertiary else rarity.color)
            nameView.typeface  = android.graphics.Typeface.MONOSPACE
            textBlock.addView(nameView)

            val bonusView = TextView(this)
            bonusView.text = when {
                isLocked  -> getString(R.string.clicker_collection_locked_hint, getString(rarities[index - 1].nameRes))
                index == 0                  -> getString(R.string.clicker_collection_frenzy_unlock)
                index == rarities.size - 1  -> getString(R.string.clicker_collection_frenzy_max)
                else -> getString(R.string.clicker_collection_frenzy_chance, index + 1)
            }
            bonusView.textSize = 11f
            bonusView.setTextColor(if (isLocked) uiPalette.outline else uiPalette.secondary)
            bonusView.typeface = android.graphics.Typeface.MONOSPACE
            textBlock.addView(bonusView)

            row.addView(textBlock)

            // Progression
            val progressView = TextView(this)
            progressView.text = "$owned/$total"
            progressView.textSize = 11f
            progressView.setTextColor(when {
                isLocked   -> uiPalette.outline
                isComplete -> 0xFF22C55E.toInt()
                else       -> uiPalette.secondary
            })
            progressView.typeface = android.graphics.Typeface.MONOSPACE
            progressView.setPadding(dp8, 0, 0, 0)
            row.addView(progressView)

            container.addView(row)

            if (isComplete) completedCount++
            previousComplete = isComplete
        }

        shopCollectionsProgress?.text = "$completedCount/${rarities.size}"
    }

    private fun buildAchievementShopItems() {
        val container = shopAchievementsContainer ?: return
        container.removeAllViews()
        val unlockedIds = clickerViewModel.getUnlockedAchievementIds()
        val all = com.Atom2Universe.app.crypto.clicker.ClickerAchievements.all
        val unlockedCount = all.count { it.id in unlockedIds }
        shopAchievementProgress?.text = "$unlockedCount/${all.size}"

        val dp1 = resources.displayMetrics.density.toInt()
        val dp8 = dp1 * 8
        val dp12 = dp1 * 12

        for (achievement in all) {
            val unlocked = achievement.id in unlockedIds

            // Séparateur
            val divider = View(this)
            divider.setBackgroundColor(uiPalette.outline)
            val divParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp1)
            divParams.topMargin = dp8
            divParams.bottomMargin = dp8
            container.addView(divider, divParams)

            // Ligne principale
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL

            val icon = TextView(this)
            icon.text = if (unlocked) "🏆" else "🔒"
            icon.textSize = 18f
            icon.setPadding(0, 0, dp12, 0)
            row.addView(icon)

            val textBlock = LinearLayout(this)
            textBlock.orientation = LinearLayout.VERTICAL
            val blockParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            textBlock.layoutParams = blockParams

            val nameView = TextView(this)
            nameView.text = getString(achievement.nameRes)
            nameView.textSize = 13f
            nameView.setTextColor(if (unlocked) uiPalette.text else uiPalette.tertiary)
            nameView.typeface = android.graphics.Typeface.MONOSPACE
            textBlock.addView(nameView)

            val flavorView = TextView(this)
            flavorView.text = getString(achievement.flavorRes)
            flavorView.textSize = 11f
            flavorView.setTextColor(if (unlocked) uiPalette.secondary else uiPalette.tertiary)
            flavorView.typeface = android.graphics.Typeface.MONOSPACE
            textBlock.addView(flavorView)

            row.addView(textBlock)

            val targetView = TextView(this)
            targetView.text = achievement.targetText
            targetView.textSize = 11f
            targetView.setTextColor(if (unlocked) 0xFFF59E0B.toInt() else uiPalette.tertiary)
            targetView.typeface = android.graphics.Typeface.MONOSPACE
            targetView.setPadding(dp8, 0, 0, 0)
            row.addView(targetView)

            container.addView(row)
        }
    }

    /**
     * Lie un toggle "+" d'amélioration : sa couleur reflète l'état sauvegardé, et un appui
     * bascule la préférence puis réévalue le badge "$+" du bandeau.
     */
    private fun bindShopPlusToggle(toggle: TextView, upgrade: AtomShopUpgrade) {
        applyShopPlusToggleColor(toggle, clickerViewModel.isShopPlusEnabled(upgrade))
        toggle.setOnClickListener {
            val next = !clickerViewModel.isShopPlusEnabled(upgrade)
            clickerViewModel.setShopPlusEnabled(upgrade, next)
            applyShopPlusToggleColor(toggle, next)
            refreshShopPlusBadge()
        }
    }

    private fun bindShopQuantity(button: Button, upgrade: AtomShopUpgrade) {
        fun showQuantity() {
            button.text = getString(R.string.clicker_shop_quantity, clickerViewModel.shopQuantity(upgrade))
        }
        showQuantity()
        button.setOnClickListener {
            clickerViewModel.cycleShopQuantity(upgrade)
            showQuantity()
            updateShopViews(clickerViewModel.state.value)
            refreshShopPlusBadge()
        }
    }

    private fun applyShopPlusToggleColor(toggle: TextView, enabled: Boolean) {
        toggle.isSelected = enabled
        toggle.setTextColor(if (enabled) 0xFF22C55E.toInt() else uiPalette.tertiary)
        toggle.alpha = if (enabled) 1f else 0.5f
    }

    private fun refreshShopPlusBadge() {
        if (clickerBannerView.visibility != View.VISIBLE) return
        clickerBannerView.setShopAffordable(computeShopPlusAffordable(clickerViewModel.state.value))
    }

    /**
     * Vrai si au moins une amélioration en atomes dont le toggle "+" est activé est achetable
     * (doigt créateur, cœur d'étoile, usines). Pilote le badge "$+" du bandeau.
     */
    private fun computeShopPlusAffordable(state: ClickerGameState): Boolean =
        AtomShopUpgrade.entries.any { upgrade ->
            clickerViewModel.isShopPlusEnabled(upgrade) &&
                clickerViewModel.shopCost(upgrade, state)?.let { state.atoms >= it } == true
        }

    private fun showShopPrice(upgrade: AtomShopUpgrade, state: ClickerGameState, price: TextView?, buy: Button?) {
        val cost = clickerViewModel.shopCost(upgrade, state)
        price.setTextIfChanged(cost?.toString() ?: getString(R.string.clicker_shop_max))
        styleShopPurchase(buy, cost != null && state.atoms >= cost)
    }

    private fun styleShopPurchase(button: Button?, affordable: Boolean) {
        button ?: return
        // Le shop est réécrit 10 fois/s : on ne retouche le bouton que si son état change.
        if (button.tag == affordable) return
        button.tag = affordable
        button.backgroundTintList = android.content.res.ColorStateList.valueOf(if (affordable) uiPalette.accent else uiPalette.raised)
        button.setTextColor(if (affordable) uiPalette.onAccent else uiPalette.secondary)
    }

    /** Évite la mise en page qu'un setText relance même quand le texte n'a pas changé. */
    private fun TextView?.setTextIfChanged(text: CharSequence) {
        if (this != null && !android.text.TextUtils.equals(this.text, text)) this.text = text
    }

    private fun updateShopViews(state: ClickerGameState) {
        val fmt = shopNumberFormat

        shopGodFingerLevelView.setTextIfChanged(getString(R.string.clicker_shop_level, state.godFingerLevel))
        showShopPrice(AtomShopUpgrade.GOD_FINGER, state, shopGodFingerPriceView, shopGodFingerBuyBtn)

        shopStarCoreLevelView.setTextIfChanged(getString(R.string.clicker_shop_level, state.starCoreLevel))
        showShopPrice(AtomShopUpgrade.STAR_CORE, state, shopStarCorePriceView, shopStarCoreBuyBtn)

        val neutrinoTicketCost = clickerViewModel.neutrinoTicketCost()
        shopNeutrinoTicketEffectView.setTextIfChanged("$neutrinoTicketCost ⚛ → 1 🎟")
        shopNeutrinoTicketCostView.setTextIfChanged("$neutrinoTicketCost ⚛")
        styleShopPurchase(shopNeutrinoTicketBuyBtn, state.neutrinos >= neutrinoTicketCost)

        val apcToApsCost = clickerViewModel.apcToApsCost()
        shopNeutrinoBalance.setTextIfChanged(state.neutrinos.toString())
        shopApcToApsLevelView.setTextIfChanged(getString(R.string.clicker_shop_level, state.apcToApsLevel))
        shopApcToApsEffectView.setTextIfChanged(getString(R.string.clicker_shop_apc_to_aps_effect, state.apcToApsLevel))
        shopApcToApsCostView.setTextIfChanged("$apcToApsCost ⚛")
        styleShopPurchase(shopApcToApsBuyBtn, state.neutrinos >= apcToApsCost)

        val apsToApcCost = clickerViewModel.apsToApcCost()
        shopApsToApcLevelView.setTextIfChanged(getString(R.string.clicker_shop_level, state.apsToApcLevel))
        shopApsToApcEffectView.setTextIfChanged(getString(R.string.clicker_shop_aps_to_apc_effect, state.apsToApcLevel))
        shopApsToApcCostView.setTextIfChanged("$apsToApcCost ⚛")
        styleShopPurchase(shopApsToApcBuyBtn, state.neutrinos >= apsToApcCost)

        shopCritSection?.visibility = if (state.critUnlocked) View.VISIBLE else View.GONE
        if (state.critUnlocked) {
            val gamowCost = clickerViewModel.critChanceCost()
            val fermiCost = clickerViewModel.critDamageCost()
            val critChancePct = (1 + state.critChanceLevel).toString()
            val critMultVal   = String.format(java.util.Locale.getDefault(), "%.1f", 1.5 + state.critDamageLevel * 0.1)
            shopQuarkBalance.setTextIfChanged(state.quarks.toString())
            val critChanceMaxed = clickerViewModel.critChanceMaxed()
            shopGamowLevelView.setTextIfChanged(getString(R.string.clicker_shop_level, state.critChanceLevel))
            shopGamowEffectView.setTextIfChanged(getString(R.string.clicker_crit_chance_effect, critChancePct))
            shopGamowCostView.setTextIfChanged(if (critChanceMaxed) getString(R.string.clicker_shop_max) else "$gamowCost ☢")
            shopGamowBuyBtn?.isEnabled = !critChanceMaxed
            styleShopPurchase(shopGamowBuyBtn, !critChanceMaxed && state.quarks >= gamowCost)
            val critDamageMaxed = clickerViewModel.critDamageMaxed()
            shopFermiLevelView.setTextIfChanged(getString(R.string.clicker_shop_level, state.critDamageLevel))
            shopFermiEffectView.setTextIfChanged(getString(R.string.clicker_crit_damage_effect, critMultVal))
            shopFermiCostView.setTextIfChanged(if (critDamageMaxed) getString(R.string.clicker_shop_max) else "$fermiCost ☢")
            shopFermiBuyBtn?.isEnabled = !critDamageMaxed
            styleShopPurchase(shopFermiBuyBtn, !critDamageMaxed && state.quarks >= fermiCost)
        }

        shopStatLifetime.setTextIfChanged(state.lifetime.toString())
        val allTimeVisibility = if (shopHasHadBigBang) android.view.View.VISIBLE else android.view.View.GONE
        shopStatAllTimeRow?.visibility           = allTimeVisibility
        shopStatAllTimeDividerTop?.visibility    = allTimeVisibility
        shopStatAllTimeDividerBottom?.visibility = allTimeVisibility
        if (shopHasHadBigBang) shopStatAllTimeTotal.setTextIfChanged(state.allTimeTotalAtoms.add(state.lifetime).toString())
        shopStatApc.setTextIfChanged(state.perClick.toString())
        shopStatAps.setTextIfChanged(state.perSecond.toString())
        updateProductionBreakdown(state.breakdown)

        val stats = clickerViewModel.getStatsSnapshot()
        shopStatTotalClicks.setTextIfChanged(fmt.format(stats.totalClicks))
        shopStatFrenzies.setTextIfChanged("${stats.apcFrenzyCount} / ${stats.apsFrenzyCount}")
        shopStatMaxApcClicks.setTextIfChanged(if (stats.maxClicksPerApcFrenzy > 0) "${stats.maxClicksPerApcFrenzy}" else "—")
        shopStatMaxCps.setTextIfChanged(
            if (stats.maxCps > 0) getString(R.string.clicker_rate_per_second, stats.maxCps.toInt()) else "—")
        shopStatPlayTime.setTextIfChanged(formatShopPlayTime(stats.totalPlayTimeMs))

        updateProductionBar(stats)

        for (upgrade in AtomShopUpgrade.factories) {
            val type = requireNotNull(upgrade.factory)
            val count = state.factoryCounts[type] ?: 0
            shopFactoryCountViews[type].setTextIfChanged(getString(R.string.clicker_shop_quantity, count))
            shopFactoryEffectViews[type].setTextIfChanged(factoryEffectText(type, state.factoryCounts))
            showShopPrice(upgrade, state, shopFactoryPriceViews[type], shopFactoryBuyBtns[type])
        }
    }

    private fun snapToStep(value: Int, step: Int = 5): Float =
        (Math.round(value.toFloat() / step) * step).toFloat().coerceIn(0f, 100f)

    private fun formatGameStat(played: Int, won: Int): String =
        if (played == 0) "—" else "$won / $played"

    private fun updateProductionBreakdown(bd: com.Atom2Universe.app.crypto.clicker.ProductionBreakdown) {
        val gone    = android.view.View.GONE
        val visible = android.view.View.VISIBLE

        bdApcShopBase.setTextIfChanged(bd.apcShopBase.toString())

        val apcFlatVisible = bd.apcElemFlat > 0
        bdApcElemFlatRow?.visibility = if (apcFlatVisible) visible else gone
        if (apcFlatVisible) bdApcElemFlat.setTextIfChanged("+${com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber(bd.apcElemFlat.toDouble())}")

        val apcElemVisible = bd.apcElemMult > 0.0
        bdApcElemMultRow?.visibility = if (apcElemVisible) visible else gone
        if (apcElemVisible) bdApcElemMult.setTextIfChanged(formatBdMult(bd.apcElemMult))

        val apcFusionVisible = bd.apcFusionMult > 0.0
        bdApcFusionMultRow?.visibility = if (apcFusionVisible) visible else gone
        if (apcFusionVisible) bdApcFusionMult.setTextIfChanged(formatBdPct(bd.apcFusionMult))

        val apcConvVisible = !bd.apcConvFromAps.isZero()
        bdApcConvRow?.visibility = if (apcConvVisible) visible else gone
        if (apcConvVisible) bdApcConv.setTextIfChanged("+${bd.apcConvFromAps}")

        val apcFactoryVisible = bd.apcFactoryMult > 0.0
        bdApcFactoryMultRow?.visibility = if (apcFactoryVisible) visible else gone
        if (apcFactoryVisible) bdApcFactoryMult.setTextIfChanged(formatBdPct(bd.apcFactoryMult))

        val apcFrenzyVisible = bd.apcFrenzyMult > 1.0
        bdApcFrenzyMultRow?.visibility = if (apcFrenzyVisible) visible else gone
        if (apcFrenzyVisible) bdApcFrenzyMult.setTextIfChanged("×${"%.1f".format(bd.apcFrenzyMult)}")

        bdApsShopBase.setTextIfChanged(if (bd.apsShopBase.isZero()) "0" else bd.apsShopBase.toString())

        val apsFlatVisible = bd.apsElemFlat > 0
        bdApsElemFlatRow?.visibility = if (apsFlatVisible) visible else gone
        if (apsFlatVisible) bdApsElemFlat.setTextIfChanged("+${com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber(bd.apsElemFlat.toDouble())}")

        val apsElemVisible = bd.apsElemMult > 0.0
        bdApsElemMultRow?.visibility = if (apsElemVisible) visible else gone
        if (apsElemVisible) bdApsElemMult.setTextIfChanged(formatBdMult(bd.apsElemMult))

        val apsFusionVisible = bd.apsFusionMult > 0.0
        bdApsFusionMultRow?.visibility = if (apsFusionVisible) visible else gone
        if (apsFusionVisible) bdApsFusionMult.setTextIfChanged(formatBdPct(bd.apsFusionMult))

        val apsConvVisible = !bd.apsConvFromApc.isZero()
        bdApsConvRow?.visibility = if (apsConvVisible) visible else gone
        if (apsConvVisible) bdApsConv.setTextIfChanged("+${bd.apsConvFromApc}")

        val apsFactoryVisible = bd.apsFactoryMult > 0.0
        bdApsFactoryMultRow?.visibility = if (apsFactoryVisible) visible else gone
        if (apsFactoryVisible) bdApsFactoryMult.setTextIfChanged(formatBdPct(bd.apsFactoryMult))

        val apsFrenzyVisible = bd.apsFrenzyMult > 1.0
        bdApsFrenzyMultRow?.visibility = if (apsFrenzyVisible) visible else gone
        if (apsFrenzyVisible) bdApsFrenzyMult.setTextIfChanged("×${"%.1f".format(bd.apsFrenzyMult)}")
    }

    private fun formatBdPct(ratio: Double): String {
        val pct = ratio * 100.0
        return when {
            pct >= 1_000_000.0 -> "+${"%.0f".format(pct / 1_000_000)}M%"
            pct >= 1_000.0     -> "+${"%.0f".format(pct / 1_000)}k%"
            pct >= 100.0       -> "+${"%.0f".format(pct)}%"
            else               -> "+${"%.1f".format(pct)}%"
        }
    }

    // Bonus élément gacha : affiché en multiplicateur (base 1), pas en %.
    private fun formatBdMult(ratio: Double): String = "×${"%.2f".format(1.0 + ratio)}"

    private fun formatElemBonus(flat: Long, mult: Double): String {
        val parts = mutableListOf<String>()
        if (flat > 0) parts.add("+$flat flat")
        if (mult > 0.0) parts.add("×${"%.2f".format(1.0 + mult)}")
        return if (parts.isEmpty()) "—" else parts.joinToString("  ")
    }

    private fun formatShopPlayTime(ms: Long): String {
        if (ms <= 0L) return "—"
        val totalSec = ms / 1000L
        val hours    = totalSec / 3600
        val minutes  = (totalSec % 3600) / 60
        val secs     = totalSec % 60
        return when {
            hours > 0   -> getString(R.string.clicker_duration_h_min, hours, minutes)
            minutes > 0 -> getString(R.string.clicker_duration_min_s, minutes, secs)
            else        -> getString(R.string.clicker_duration_s, secs)
        }
    }

    private fun updateProductionBar(stats: com.Atom2Universe.app.crypto.clicker.ClickerStats) {
        fun pct(a: com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber,
                b: com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber): Pair<Double, Double> {
            val total = a.add(b)
            if (total.isZero()) return 50.0 to 50.0
            val ap = a.divide(total).toNumber() * 100.0
            return ap to (100.0 - ap)
        }
        fun fmtPct(v: Double, hasData: Boolean) = if (!hasData) "—" else "${"%.1f".format(v)} %"
        fun applyBar(bar: LinearLayout?, wA: Float, wB: Float) {
            bar ?: return
            val vA = bar.getChildAt(0)
            val vB = bar.getChildAt(1)
            val lpA = vA.layoutParams as LinearLayout.LayoutParams
            val lpB = vB.layoutParams as LinearLayout.LayoutParams
            if (lpA.weight == wA && lpB.weight == wB) return
            lpA.weight = wA
            lpB.weight = wB
            vA.layoutParams = lpA
            vB.layoutParams = lpB
        }

        val (prodApcPct, prodApsPct) = pct(stats.lifetimeApcAtoms, stats.lifetimeApsAtoms)
        val hasProd = !stats.lifetimeApcAtoms.add(stats.lifetimeApsAtoms).isZero()
        shopStatProdApc.setTextIfChanged(fmtPct(prodApcPct, hasProd))
        shopStatProdAps.setTextIfChanged(fmtPct(prodApsPct, hasProd))
        applyBar(shopProdBar,
            if (hasProd) prodApcPct.toFloat().coerceIn(0f, 100f) else 1f,
            if (hasProd) prodApsPct.toFloat().coerceIn(0f, 100f) else 1f)

    }

    // Cours (et taux EUR/USD) téléchargés seulement quand le widget crypto est affiché.
    private fun startRefreshLoop() {
        if (!MainClickerPreferences.isCryptoWidgetEnabled(this)) return
        if (refreshJob?.isActive == true) return
        refreshJob = lifecycleScope.launch {
            while (isActive) {
                fetchCryptoPrices()
                delay(refreshInterval.intervalMs)
            }
        }
    }

    private fun stopRefreshLoop() {
        refreshJob?.cancel()
        refreshJob = null
        activeBtcCall?.cancel()
        activeEthCall?.cancel()
        activeBtcCall = null
        activeEthCall = null
        isLoading = false
    }

    private fun setBannerExpanded(expanded: Boolean) {
        bannerExpanded = expanded
        bannerHandler.removeCallbacks(hideBannerRunnable)
        val vis = if (expanded) View.VISIBLE else View.GONE
        bannerControls.forEach { it.visibility = vis }
        // Tap zone cliquable seulement quand la bannière est fermée
        bannerTapZone.isClickable = !expanded
        bannerTapZone.isFocusable = !expanded
        if (expanded) {
            applyBannerTogglesVisibility()
            scheduleHideBanner()
        }
    }

    private fun scheduleHideBanner() {
        bannerHandler.removeCallbacks(hideBannerRunnable)
        bannerHandler.postDelayed(hideBannerRunnable, 5_000L)
    }

    private fun applyBannerTogglesVisibility() {
        val container = findViewById<LinearLayout>(R.id.main_clicker_toggles_container)
        val order = MainClickerPreferences.getBannerToggleOrder(this)
        container.removeAllViews()
        for (key in order) {
            if (widgetBannerVisibleGetter[key]?.invoke() != true) continue
            val (label, switch) = bannerViewCache[key] ?: continue
            container.addView(label)
            container.addView(switch)
        }
    }

    private fun reloadPreferences() {
        applyBannerTogglesVisibility()
        keepScreenOnEnabled = MainClickerPreferences.isKeepScreenOnEnabled(this)
        backgroundDisplayEnabled = MainClickerPreferences.isBackgroundDisplayEnabled(this)
        applyBackgroundDisplayPreference()
        widgetOpacityPercent = MainClickerPreferences.getWidgetOpacityPercent(this)
        cryptoWidgetView.applyBackgroundOpacity(widgetOpacityPercent)
        applyCryptoWidgetMinimal(MainClickerPreferences.isCryptoWidgetMinimal(this))
        comparisonWindow = CryptoComparisonWindow.fromIndex(
            MainClickerPreferences.getCryptoComparisonWindowIndex(this))

        val newEur = MainClickerPreferences.isCryptoWidgetEur(this)
        if (newEur != useEurCurrency) applyEurCurrency(newEur) else cryptoWidgetView.setCurrencyEur(newEur)

        val eurUsdEnabled = MainClickerPreferences.isCryptoEurUsdEnabled(this)
        cryptoWidgetView.setEurUsdEnabled(eurUsdEnabled)
        cryptoWidgetView.updateEurUsdRate(eurUsdRate, previousEurUsdRate)
        if (eurUsdEnabled) startEurUsdLoop() else stopEurUsdLoop()
        earthMoonWidgetView.alpha = MainClickerPreferences.getEarthWidgetOpacityPercent(this) / 100f
        chessWidgetView.alpha = MainClickerPreferences.getChessWidgetOpacityPercent(this) / 100f
        draughtsWidgetView.alpha = MainClickerPreferences.getDraughtsWidgetOpacityPercent(this) / 100f
        sudokuWidgetView.applyBackgroundOpacity(MainClickerPreferences.getSudokuWidgetOpacityPercent(this))
        sudokuWidgetView.applyNumbersOpacity(MainClickerPreferences.getSudokuNumbersOpacityPercent(this))
        game2048WidgetView.applyBackgroundOpacity(MainClickerPreferences.getGame2048WidgetOpacityPercent(this))
        newsWidgetView.applyBackgroundOpacity(MainClickerPreferences.getNewsWidgetOpacityPercent(this))
        newsWidgetView.setFetchIntervalMs(MainClickerPreferences.getNewsFetchInterval(this).intervalMs)
        solitaireWidgetView.applyBackgroundOpacity(MainClickerPreferences.getSolitaireWidgetOpacityPercent(this))
        blackjackWidgetView.applyBackgroundOpacity(MainClickerPreferences.getBlackjackWidgetOpacityPercent(this))
        colorStackWidgetView.applyBackgroundOpacity(MainClickerPreferences.getColorStackWidgetOpacityPercent(this))
        musicPlayerWidgetView.applyBackgroundOpacity(MainClickerPreferences.getMusicWidgetOpacityPercent(this))
        applyImageFit()
        applyKeepScreenOnPreference()

        val newStatusBarVisible = MainClickerPreferences.isStatusBarVisible(this)
        val newNavBarVisible = MainClickerPreferences.isNavBarVisible(this)
        if (newStatusBarVisible != statusBarVisible || newNavBarVisible != navBarVisible) {
            statusBarVisible = newStatusBarVisible
            navBarVisible = newNavBarVisible
            applySystemBarsPreference()
        }

        val newRefreshInterval = MainClickerPreferences.getRefreshInterval(this)
        if (newRefreshInterval != refreshInterval) {
            refreshInterval = newRefreshInterval
            stopRefreshLoop()
            startRefreshLoop()
        }

        val cryptoWidgetEnabled = MainClickerPreferences.isCryptoWidgetEnabled(this)
        if (cryptoToggle.isChecked != cryptoWidgetEnabled) {
            cryptoToggle.setOnCheckedChangeListener(null)
            cryptoToggle.isChecked = cryptoWidgetEnabled
            cryptoToggle.setOnCheckedChangeListener { _, isChecked -> onCryptoToggleChanged(isChecked) }
        }
        cryptoWidgetView.visibility = if (cryptoWidgetEnabled) View.VISIBLE else View.GONE

        val game2048WidgetEnabled = MainClickerPreferences.isGame2048WidgetEnabled(this)
        if (game2048Toggle.isChecked != game2048WidgetEnabled) {
            game2048Toggle.setOnCheckedChangeListener(null)
            game2048Toggle.isChecked = game2048WidgetEnabled
            game2048Toggle.setOnCheckedChangeListener { _, isChecked -> onGame2048ToggleChanged(isChecked) }
        }
        game2048WidgetView.visibility = if (game2048WidgetEnabled) View.VISIBLE else View.GONE

        val newsWidgetEnabled = MainClickerPreferences.isNewsWidgetEnabled(this)
        if (newsToggle.isChecked != newsWidgetEnabled) {
            newsToggle.setOnCheckedChangeListener(null)
            newsToggle.isChecked = newsWidgetEnabled
            newsToggle.setOnCheckedChangeListener { _, isChecked -> onNewsToggleChanged(isChecked) }
        }
        newsWidgetView.setToggleEnabled(newsWidgetEnabled)

        val solitaireWidgetEnabled = MainClickerPreferences.isSolitaireWidgetEnabled(this)
        if (solitaireToggle.isChecked != solitaireWidgetEnabled) {
            solitaireToggle.setOnCheckedChangeListener(null)
            solitaireToggle.isChecked = solitaireWidgetEnabled
            solitaireToggle.setOnCheckedChangeListener { _, isChecked -> onSolitaireToggleChanged(isChecked) }
        }
        solitaireWidgetView.visibility = if (solitaireWidgetEnabled) View.VISIBLE else View.GONE

        val blackjackWidgetEnabled = MainClickerPreferences.isBlackjackWidgetEnabled(this)
        if (blackjackToggle.isChecked != blackjackWidgetEnabled) {
            blackjackToggle.setOnCheckedChangeListener(null)
            blackjackToggle.isChecked = blackjackWidgetEnabled
            blackjackToggle.setOnCheckedChangeListener { _, isChecked -> onBlackjackToggleChanged(isChecked) }
        }
        blackjackWidgetView.visibility = if (blackjackWidgetEnabled) View.VISIBLE else View.GONE

        val colorStackWidgetEnabled = MainClickerPreferences.isColorStackWidgetEnabled(this)
        if (colorStackToggle.isChecked != colorStackWidgetEnabled) {
            colorStackToggle.setOnCheckedChangeListener(null)
            colorStackToggle.isChecked = colorStackWidgetEnabled
            colorStackToggle.setOnCheckedChangeListener { _, isChecked -> onColorStackToggleChanged(isChecked) }
        }
        colorStackWidgetView.visibility = if (colorStackWidgetEnabled) View.VISIBLE else View.GONE

        val theLineWidgetEnabled = MainClickerPreferences.isTheLineWidgetEnabled(this)
        if (theLineToggle.isChecked != theLineWidgetEnabled) {
            theLineToggle.setOnCheckedChangeListener(null)
            theLineToggle.isChecked = theLineWidgetEnabled
            theLineToggle.setOnCheckedChangeListener { _, isChecked ->
                MainClickerPreferences.setTheLineWidgetEnabled(this, isChecked)
                theLineWidgetView.visibility = if (isChecked) View.VISIBLE else View.GONE
                if (isChecked) theLineWidgetView.reload()
            }
        }
        theLineWidgetView.visibility = if (theLineWidgetEnabled) View.VISIBLE else View.GONE

        val musicWidgetEnabled = MainClickerPreferences.isMusicWidgetEnabled(this)
        if (musicToggle.isChecked != musicWidgetEnabled) {
            musicToggle.setOnCheckedChangeListener(null)
            musicToggle.isChecked = musicWidgetEnabled
            musicToggle.setOnCheckedChangeListener { _, isChecked -> onMusicToggleChanged(isChecked) }
        }
        musicPlayerWidgetView.visibility = if (musicWidgetEnabled) View.VISIBLE else View.GONE

        val earthWidgetEnabled = MainClickerPreferences.isEarthWidgetEnabled(this)
        if (earthToggle.isChecked != earthWidgetEnabled) {
            earthToggle.setOnCheckedChangeListener(null)
            earthToggle.isChecked = earthWidgetEnabled
            earthToggle.setOnCheckedChangeListener { _, isChecked -> onEarthToggleChanged(isChecked) }
        }
        earthMoonWidgetView.visibility = if (earthWidgetEnabled) View.VISIBLE else View.GONE
        earthMoonWidgetView.setEarthOnlyMode(MainClickerPreferences.isEarthOnlyMode(this))
        earthMoonWidgetView.setShowClouds(MainClickerPreferences.isEarthShowClouds(this))
        earthMoonWidgetView.setShowTerminator(MainClickerPreferences.isEarthShowTerminator(this))
        val fixedLocIndex = MainClickerPreferences.getEarthFixedLocationIndex(this)
        val fixedPreset = EarthMoonCanvasView.LOCATION_PRESETS.getOrElse(fixedLocIndex) { EarthMoonCanvasView.LOCATION_PRESETS[0] }
        earthMoonWidgetView.setFixedLocation(fixedPreset.latDeg, fixedPreset.lonDeg, fixedPreset.nameRes)
        if (earthWidgetEnabled) startAstronomyLoop() else stopAstronomyLoop()
    }

    private fun applyBackgroundDisplayPreference() {
        backgroundImageView.visibility = if (backgroundDisplayEnabled) View.VISIBLE else View.INVISIBLE
        starfieldView.visibility = if (backgroundDisplayEnabled) View.GONE else View.VISIBLE
        updateCivitaiWidget()
        if (backgroundDisplayEnabled) {
            updateAutoBackgroundLoop()
        } else {
            stopBackgroundLoop()
            civitaiImageJob?.cancel()
            cancelCivitaiBatch()
        }
    }

    private fun applyKeepScreenOnPreference() {
        if (keepScreenOnEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        cryptoWidgetView.keepScreenOn = keepScreenOnEnabled
        backgroundImageView.keepScreenOn = keepScreenOnEnabled
    }

    private fun applySystemBarsPreference() {
        updateSystemBarsVisibility()
    }

    private fun syncBackgroundSource(): Boolean {
        val selected = civitai.source
        if (selected == backgroundSource) return false
        stopBackgroundLoop()
        civitaiImageJob?.cancel()
        backgroundReloadJob?.cancel()
        cancelCivitaiBatch()
        endCivitaiUndo()
        positionJob?.cancel()
        civitaiPosition = CivitaiSlideshow.Position()
        clearDisplayedBackground()
        backgroundSource = selected
        resetSlideshowCountdown()
        return true
    }

    // The pool changed: stop what is running, drop the picture on screen and start again with the new orientation.
    private fun applyCivitaiOrientation() {
        if (!usingCivitai) return
        stopBackgroundLoop()
        civitaiImageJob?.cancel()
        backgroundReloadJob?.cancel()
        cancelCivitaiBatch()
        endCivitaiUndo()
        positionJob?.cancel()
        civitaiPosition = CivitaiSlideshow.Position()
        clearDisplayedBackground()
        resetSlideshowCountdown()
        reloadBackground(force = false)
    }

    // ── Ordre des favoris, gardé d'une ouverture du clicker à l'autre ────────────

    private fun readFavoritesState(): MainClickerShuffleManager.FavoritesSnapshot? = runCatching {
        val json = org.json.JSONObject(CivitaiSlideshow.preferences(this).getString("favorites_state", null) ?: return null)
        fun list(key: String) = json.getJSONArray(key).let { a -> List(a.length()) { a.getString(it) } }
        MainClickerShuffleManager.FavoritesSnapshot(list("order"), list("history"), json.optString("current").takeIf { it.isNotEmpty() })
    }.getOrNull()

    private fun saveFavoritesState() {
        val snapshot = shuffleManager.favoritesSnapshot()
        lifecycleScope.launch(Dispatchers.IO) {
            val json = org.json.JSONObject()
                .put("order", org.json.JSONArray(snapshot.order))
                .put("history", org.json.JSONArray(snapshot.history))
                .put("current", snapshot.current.orEmpty())
            CivitaiSlideshow.preferences(this@MainClickerActivity).edit { putString("favorites_state", json.toString()) }
        }
    }

    // ── Widget d'images : une seule commande pour toutes les bibliothèques ────

    private val gallery by lazy { com.Atom2Universe.app.gallery.GalleryLibrary.get(applicationContext) }
    private var favoriteJob: Job? = null
    private var favoriteChecked: Uri? = null
    private var favoriteState = false
    private var sourcePopup: android.widget.PopupWindow? = null
    private var centerImageWidgetPending = false

    // Dès que le widget est à l'écran, il revient au centre (sa place est ensuite mémorisée comme d'habitude).
    private fun centerImageWidgetIfPending() {
        if (!centerImageWidgetPending) return
        val card = findViewById<View>(R.id.civitai_widget)
        if (!card.isVisible) return
        centerImageWidgetPending = false
        card.translationX = 0f
        card.translationY = 0f
        card.doOnLayout {
            val parent = card.parent as? View ?: return@doOnLayout
            card.translationX = parent.width / 2f - (card.left + card.width / 2f)
            card.translationY = parent.height / 2f - (card.top + card.height / 2f)
        }
    }

    // Le coin bas droite de la page ouvre et ferme le widget, quel que soit l'écran affiché.
    private fun toggleImageWidget() {
        civitai.widgetOpen = !civitai.widgetOpen
        if (!civitai.widgetOpen) sourcePopup?.dismiss()
        updateCivitaiWidget()
    }

    // L'étoile : l'image entre dans la liste de favoris de la galerie (ou en sort), toutes bibliothèques confondues.
    private fun toggleImageFavorite() {
        val uri = displayedBackgroundUri ?: return
        if (favoriteJob?.isActive == true) return
        favoriteJob = lifecycleScope.launch {
            val now = withContext(Dispatchers.IO) {
                runCatching { gallery.toggleFavorite(uri) }
                    .getOrElse { runCatching { gallery.isFavorite(uri) }.getOrDefault(false) }
            }
            if (displayedBackgroundUri == uri) favoriteState = now
            if (backgroundSource == ClickerBackgroundSource.FAVORITES) {
                val list = withContext(Dispatchers.IO) { gallery.favoriteUris() }
                shuffleManager.loadFromFavorites(list, shuffleManager.favoritesSnapshot())
                saveFavoritesState()
            }
            updateCivitaiWidget()
        }
    }

    // Les anciens favoris du clicker (liste à part) rejoignent ceux de la galerie, une seule fois.
    private fun migrateOldFavorites() {
        val prefs = CivitaiSlideshow.preferences(this)
        lifecycleScope.launch(Dispatchers.IO) {
            if (!prefs.getBoolean("old_favorites_imported", false)) {
                runCatching {
                    gallery.importFavorites(backgroundRepository.getAllFavoriteUris())
                    prefs.edit { putBoolean("old_favorites_imported", true) }
                }
            }
            runCatching { gallery.purgeFavoriteCopies() }
        }
    }

    private fun selectImageSource(wanted: ClickerBackgroundSource) {
        if (wanted == backgroundSource) return
        civitai.source = wanted
        if (syncBackgroundSource()) reloadBackground(force = false)
    }

    // Appui long sur le bouton de tri : la liste de toutes les bibliothèques, en bulle sous (ou sur) le bouton.
    private fun showSourceChooser(anchor: View) {
        sourcePopup?.dismiss()
        lifecycleScope.launch {
            val hasFavorites = withContext(Dispatchers.IO) { runCatching { gallery.favoriteCount() }.getOrDefault(0) } > 0
            val density = resources.displayMetrics.density
            fun dp(v: Int) = (v * density).toInt()
            fun attr(attribute: Int) = TypedValue().also { theme.resolveAttribute(attribute, it, true) }
            val list = LinearLayout(this@MainClickerActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(4), dp(4), dp(4), dp(4))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(attr(R.attr.a2uSurfaceColor).data)
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), attr(R.attr.a2uOutlineColor).data)
                }
            }
            val popup = android.widget.PopupWindow(list, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
            popup.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
            popup.elevation = dp(8).toFloat()
            val weekly = civitai.weeklySort
            fun choice(label: Int, target: ClickerBackgroundSource, enabled: Boolean = true, onLongPress: (() -> Unit)? = null) {
                val current = if (target.site != null) backgroundSource.site == target.site else backgroundSource == target
                list.addView(TextView(this@MainClickerActivity).apply {
                    setText(label)
                    textSize = 16f
                    minHeight = dp(48)
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setPadding(dp(16), 0, dp(16), 0)
                    setTextColor(if (current) attr(android.R.attr.colorAccent).data else attr(R.attr.a2uTextColor).data)
                    if (current) setTypeface(typeface, android.graphics.Typeface.BOLD)
                    alpha = if (enabled) 1f else .45f
                    setBackgroundResource(attr(android.R.attr.selectableItemBackground).resourceId)
                    setOnClickListener {
                        if (!enabled) return@setOnClickListener
                        popup.dismiss()
                        selectImageSource(target)
                    }
                    if (onLongPress != null) setOnLongClickListener {
                        popup.dismiss()
                        onLongPress()
                        true
                    }
                })
            }
            choice(R.string.clicker_source_folder, ClickerBackgroundSource.FOLDER)
            choice(R.string.clicker_site_standard, ClickerBackgroundSource.feed(CivitaiSite.STANDARD, weekly))
            // Un appui long sur civitai.red le cache de nouveau, comme le mot secret.
            if (civitai.redVisible) choice(R.string.clicker_site_red, ClickerBackgroundSource.feed(CivitaiSite.RED, weekly),
                onLongPress = { CivitaiSlideshow.hideRed(this@MainClickerActivity) })
            choice(R.string.clicker_site_wallhaven, ClickerBackgroundSource.feed(CivitaiSite.WALLHAVEN, weekly))
            choice(R.string.clicker_source_favorites, ClickerBackgroundSource.FAVORITES, enabled = hasFavorites)
            popup.setOnDismissListener { if (sourcePopup === popup) sourcePopup = null }
            if (!anchor.isAttachedToWindow || !civitai.widgetOpen) return@launch
            list.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val screen = resources.displayMetrics
            val where = IntArray(2).also(anchor::getLocationOnScreen)
            val below = where[1] + anchor.height + list.measuredHeight <= screen.heightPixels
            val y = if (below) where[1] + anchor.height else where[1] - list.measuredHeight
            val x = where[0].coerceIn(0, (screen.widthPixels - list.measuredWidth).coerceAtLeast(0))
            sourcePopup = popup
            popup.showAtLocation(anchor, android.view.Gravity.NO_GRAVITY, x, y.coerceAtLeast(0))
        }
    }

    // ── Placement de l'image : en bas, centrée, ou entière entre les bandes de jeu ─────────

    private fun setupImageFitSpinner(spinner: android.widget.Spinner) {
        val choices = listOf(ImageFit.BOTTOM to R.string.crypto_image_fit_bottom, ImageFit.CENTER to R.string.crypto_image_fit_center,
            ImageFit.FREE to R.string.crypto_image_fit_free)
        val adapter = android.widget.ArrayAdapter(this, R.layout.item_spinner_selected, choices.map { getString(it.second) })
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown)
        spinner.adapter = adapter
        spinner.setSelection(choices.indexOfFirst { it.first == MainClickerPreferences.getImageFit(this) })
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                val fit = choices[position].first
                if (fit == MainClickerPreferences.getImageFit(this@MainClickerActivity)) return
                MainClickerPreferences.setImageFit(this@MainClickerActivity, fit)
                applyImageFit()
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
    }

    // En mode « entière », l'image évite les bandes : le clicker en haut, l'Aventure en haut ou en bas.
    private fun applyImageFit() {
        val fit = MainClickerPreferences.getImageFit(this)
        var top = 0
        var bottom = 0
        if (fit == ImageFit.FREE) {
            val gap = (6 * resources.displayMetrics.density).toInt()
            if (clickerBannerView.visibility == View.VISIBLE) top = maxOf(top, clickerBannerView.bottom)
            if (rpgBandView.visibility == View.VISIBLE) {
                if (MainClickerPreferences.isRpgAtBottom(this)) bottom = backgroundImageView.height - rpgBandView.top + gap
                else top = maxOf(top, rpgBandView.bottom + gap)
            }
        }
        backgroundImageView.setFit(fit, top, bottom)
    }

    private fun toggleCivitaiSort() {
        val site = backgroundSource.site ?: return
        civitai.source = ClickerBackgroundSource.feed(site, !backgroundSource.weekly)
        if (syncBackgroundSource()) reloadBackground(force = false)
    }

    private fun reloadBackground(force: Boolean) {
        backgroundReloadJob?.cancel()
        backgroundFolderUri = MainClickerPreferences.getFolderUri(this)
        slideshowIntervalMs = MainClickerPreferences.getSlideshowMinutes(this) * 60_000L

        updateCivitaiWidget()
        if (usingCivitai) {
            if (currentCivitaiFile()?.let { !it.isFile || !civitai.allowed(it) } == true) clearDisplayedBackground()
            if (displayedBackgroundUri == null) {
                showCivitaiImage(0, notifyIfMissing = true)
            } else {
                refreshCivitaiPosition()
                completeInitialCivitaiBatch()
                startBackgroundLoop()
            }
            return
        }
        if (backgroundSource == ClickerBackgroundSource.FAVORITES) {
            backgroundReloadJob = lifecycleScope.launch {
                val favorites = withContext(Dispatchers.IO) { gallery.favoriteUris() }
                if (favorites.isEmpty()) {
                    // Plus aucun favori : retour à mes images, sans bruit.
                    civitai.source = ClickerBackgroundSource.FOLDER
                    if (syncBackgroundSource()) reloadBackground(force)
                    return@launch
                }
                shuffleManager.loadFromFavorites(favorites, readFavoritesState())
                saveFavoritesState()
                if (displayedBackgroundUri == null) {
                    // Rouvrir le clicker reprend l'image où elle en était, dans le même ordre.
                    val resume = shuffleManager.currentUri()
                    if (resume != null) setBackgroundImage(resume) else showNextBackgroundImage(notifyIfMissing = false)
                } else {
                    updateCivitaiWidget()
                    startBackgroundLoop()
                }
            }
            return
        }

        backgroundReloadJob = lifecycleScope.launch {
            val folder = backgroundFolderUri
            val result = shuffleManager.reloadFromFolder(this@MainClickerActivity, folder, force || civitai.folderNeedsRefresh(folder))
            if (result.reason == MainClickerShuffleManager.ReloadReason.LOADED) civitai.folderRefreshed(folder)
            lastReloadReason = result.reason

            when (result.reason) {
                MainClickerShuffleManager.ReloadReason.LOADED -> {
                    showNextBackgroundImage(notifyIfMissing = false)
                    if (force) {
                        showToast(getString(R.string.crypto_background_loaded_toast, result.imageCount))
                    }
                }

                MainClickerShuffleManager.ReloadReason.UNCHANGED -> {
                    val currentUri = shuffleManager.currentUri()
                    if (currentUri == null) {
                        showNextBackgroundImage(notifyIfMissing = false)
                    } else {
                        if (force || backgroundImageView.drawable == null) {
                            setBackgroundImage(
                                uri = currentUri,
                                advanceOnFailure = true
                            )
                        }
                        updateAutoBackgroundLoop()
                    }
                }

                MainClickerShuffleManager.ReloadReason.NO_FOLDER -> {
                    backgroundImageView.setImageDrawable(null)
                    updateAutoBackgroundLoop()
                    if (force) {
                        showToast(getString(R.string.crypto_background_missing_folder_toast))
                    }
                }

                MainClickerShuffleManager.ReloadReason.NO_IMAGES -> {
                    backgroundImageView.setImageDrawable(null)
                    updateAutoBackgroundLoop()
                    if (force) {
                        showToast(getString(R.string.crypto_background_no_images_toast))
                    }
                }

                MainClickerShuffleManager.ReloadReason.ERROR -> {
                    backgroundImageView.setImageDrawable(null)
                    updateAutoBackgroundLoop()
                    if (force) {
                        showToast(getString(R.string.crypto_background_load_error_toast))
                    }
                }
            }
        }
    }

    private fun updateAutoBackgroundLoop() {
        stopBackgroundLoop()
        startBackgroundLoop()
    }

    private fun startBackgroundLoop() {
        if (!backgroundDisplayEnabled) return
        if (slideshowIntervalMs <= 0L) return
        if (!clickerInForeground) return
        if (!usingCivitai && shuffleManager.imageCount() == 0) return
        if (backgroundJob?.isActive == true) return

        val storedRemaining = MainClickerPreferences.getSlideshowRemainingMs(this)
        val initialDelay = if (storedRemaining >= 0L) storedRemaining.coerceIn(0L, slideshowIntervalMs) else slideshowIntervalMs
        markBackgroundDelaySegment(initialDelay)

        backgroundJob = lifecycleScope.launch {
            delay(initialDelay)
            while (isActive) {
                showNextBackgroundImage(notifyIfMissing = false)
                delay(slideshowIntervalMs)
            }
        }
    }

    private fun stopBackgroundLoop() {
        if (backgroundJob?.isActive == true) {
            val elapsed = (android.os.SystemClock.elapsedRealtime() - backgroundDelaySegmentStartedAt).coerceAtLeast(0L)
            val remaining = (backgroundDelaySegmentMs - elapsed).coerceAtLeast(0L)
            MainClickerPreferences.setSlideshowRemainingMs(this, remaining)
        }
        backgroundJob?.cancel()
        backgroundJob = null
    }

    /** Enregistre le point de départ du compte à rebours en cours, pour pouvoir calculer le temps restant si on met en pause. */
    private fun markBackgroundDelaySegment(delayMs: Long) {
        backgroundDelaySegmentMs = delayMs
        backgroundDelaySegmentStartedAt = android.os.SystemClock.elapsedRealtime()
    }

    /** Repart sur un intervalle complet après un changement d'image (auto ou manuel). */
    private fun resetSlideshowCountdown() {
        MainClickerPreferences.setSlideshowRemainingMs(this, slideshowIntervalMs)
        markBackgroundDelaySegment(slideshowIntervalMs)
    }

    private fun restartSlideshowCountdown() {
        stopBackgroundLoop()
        resetSlideshowCountdown()
        startBackgroundLoop()
    }

    private fun showNextBackgroundImage(notifyIfMissing: Boolean) {
        if (usingCivitai) {
            showCivitaiImage(1, notifyIfMissing)
            return
        }
        val nextUri = shuffleManager.nextUri()
        if (nextUri == null) {
            if (notifyIfMissing) {
                notifyMissingBackgroundSource()
            }
            updateAutoBackgroundLoop()
            return
        }
        setBackgroundImage(
            uri = nextUri,
            advanceOnFailure = true
        )
    }

    private fun showPreviousBackgroundImage(notifyIfMissing: Boolean) {
        if (usingCivitai) {
            showCivitaiImage(-1, notifyIfMissing)
            return
        }
        val previousUri = shuffleManager.previousUri()
        if (previousUri == null) {
            if (notifyIfMissing) {
                notifyMissingBackgroundSource()
            }
            updateAutoBackgroundLoop()
            return
        }
        setBackgroundImage(
            uri = previousUri,
            advanceOnFailure = true
        )
    }

    private fun clearDisplayedBackground() {
        ++backgroundRequestToken
        displayedBackgroundUri = null
        backgroundImageView.setImageDrawable(null)
        updateCivitaiWidget()
    }

    private fun showCivitaiImage(direction: Int, notifyIfMissing: Boolean, targetId: String? = null) {
        if (!usingCivitai || !backgroundDisplayEnabled || !clickerInForeground || civitaiImageJob?.isActive == true ||
            (direction != 0 && civitaiActionJob?.isActive == true)) return
        stopBackgroundLoop()
        val source = backgroundSource
        if (direction != 0) civitaiDirection = direction
        val currentId = targetId ?: displayedBackgroundUri?.lastPathSegment?.substringBeforeLast('.')
        civitaiImageJob = lifecycleScope.launch {
            val file = civitai.select(source, direction, currentId)
            val uri = file?.let { Uri.fromFile(it) }
            val bitmap = if (uri != null && uri != displayedBackgroundUri) decodeBackgroundBitmap(uri) else null
            if (file != null && uri != null && file.isFile && civitai.allowed(file) && (uri == displayedBackgroundUri || bitmap != null)) {
                if (bitmap != null) backgroundImageView.setImageBitmap(bitmap)
                displayedBackgroundUri = uri
                civitai.remember(source, file)
                if (direction == 0 || currentId == null) completeInitialCivitaiBatch()
            } else {
                if (file != null && bitmap == null && file.isFile && civitai.allowed(file)) civitai.rejectUnreadable(file)
                if (notifyIfMissing) showToast(getString(R.string.clicker_civitai_unavailable))
            }
            refreshCivitaiPosition()
            restartSlideshowCountdown()
        }
        civitaiImageJob?.invokeOnCompletion { runOnUiThread { updateCivitaiWidget() } }
        updateCivitaiWidget()
    }

    private fun currentCivitaiFile(): java.io.File? =
        if (usingCivitai) displayedBackgroundUri?.path?.let { java.io.File(it) } else null

    private fun civitaiLabel(file: java.io.File): String = civitai.title(file)
        ?: getString(R.string.civitai_date_id, civitai.date(file), civitai.displayId(file))

    private fun updateCivitaiWidget() {
        if (!::civitaiWidget.isInitialized) return
        val shown = displayedBackgroundUri
        if (shown != favoriteChecked) {
            favoriteChecked = shown
            favoriteState = false
            if (shown != null) lifecycleScope.launch {
                val favorite = withContext(Dispatchers.IO) { runCatching { gallery.isFavorite(shown) }.getOrDefault(false) }
                if (displayedBackgroundUri == shown) {
                    favoriteState = favorite
                    updateCivitaiWidget()
                }
            }
        }
        val file = currentCivitaiFile()
        val local = !usingCivitai
        val position = if (local) shuffleManager.position().let { CivitaiSlideshow.Position(it.first, it.second) } else civitaiPosition
        civitaiWidget.render(civitai.widgetOpen && backgroundDisplayEnabled,
            if (local) (if (shown != null) "" else null) else file?.let(::civitaiLabel),
            position, batchProgress ?: initialProgress, file?.let(civitai::saved) == true,
            civitaiImageJob?.isActive == true || civitaiActionJob?.isActive == true,
            civitai.transparency, backgroundSource,
            if (batchProgress != null) backgroundSource.batchSize else backgroundSource.pageSize,
            civitaiUndoJob?.isActive == true, favoriteState)
        centerImageWidgetIfPending()
    }

    private fun refreshCivitaiPosition() {
        positionJob?.cancel()
        if (!usingCivitai) return
        val source = backgroundSource
        val displayed = currentCivitaiFile()
        positionJob = lifecycleScope.launch {
            val position = civitai.position(source, displayed)
            if (backgroundSource == source && displayed == currentCivitaiFile()) {
                civitaiPosition = position
                updateCivitaiWidget()
            }
        }
    }

    private fun completeInitialCivitaiBatch() {
        val source = backgroundSource
        if (!usingCivitai || !backgroundDisplayEnabled || !clickerInForeground || civitaiBatchJob?.isActive == true ||
            !civitai.needsInitialBatch(source)) return
        civitaiBatchJob = lifecycleScope.launch {
            val job = coroutineContext[Job]
            civitai.completeInitialBatch(source) { done ->
                runOnUiThread {
                    if (job?.isActive == true && backgroundSource == source) {
                        initialProgress = done
                        refreshCivitaiPosition()
                        updateCivitaiWidget()
                    }
                }
            }
            initialProgress = null
            refreshCivitaiPosition()
            updateCivitaiWidget()
        }
    }

    private fun addCivitaiBatch() {
        if (batchProgress != null) {
            batchStopRequested = true
            return
        }
        if (!usingCivitai || !backgroundDisplayEnabled || !clickerInForeground || civitaiBatchJob?.isActive == true ||
            civitaiImageJob?.isActive == true || civitaiActionJob?.isActive == true) return
        val source = backgroundSource
        batchStopRequested = false
        batchProgress = 0
        updateCivitaiWidget()
        civitaiBatchJob = lifecycleScope.launch {
            val added = civitai.addBatch(source, stop = { batchStopRequested }) { done ->
                runOnUiThread {
                    if (backgroundSource == source && batchProgress != null) {
                        batchProgress = done
                        refreshCivitaiPosition()
                        updateCivitaiWidget()
                    }
                }
            }
            batchProgress = null
            refreshCivitaiPosition()
            if (currentCivitaiFile() == null && added > 0) showCivitaiImage(0, notifyIfMissing = false)
            if (added < source.batchSize && !batchStopRequested) showToast(getString(R.string.civitai_partial_batch, added, source.batchSize))
            updateCivitaiWidget()
        }
    }

    private fun cancelCivitaiBatch() {
        civitaiBatchJob?.cancel()
        initialProgress = null
        batchProgress = null
        updateCivitaiWidget()
    }


    private fun notifyMissingBackgroundSource() {
        val messageRes = when (lastReloadReason) {
            MainClickerShuffleManager.ReloadReason.NO_FOLDER -> R.string.crypto_background_missing_folder_toast
            MainClickerShuffleManager.ReloadReason.NO_IMAGES -> R.string.crypto_background_no_images_toast
            MainClickerShuffleManager.ReloadReason.ERROR -> R.string.crypto_background_load_error_toast
            else -> R.string.crypto_background_missing_folder_toast
        }
        showToast(getString(messageRes))
    }

    private fun setBackgroundImage(
        uri: Uri,
        advanceOnFailure: Boolean = true
    ) {
        stopBackgroundLoop()
        val requestToken = ++backgroundRequestToken
        lifecycleScope.launch {
            val bitmap = decodeBackgroundBitmap(uri)
            if (requestToken != backgroundRequestToken) return@launch
            if (bitmap != null) {
                backgroundImageView.setImageBitmap(bitmap)
                displayedBackgroundUri = uri
                restartSlideshowCountdown()
                shuffleManager.persistPlaybackState()
                if (backgroundSource == ClickerBackgroundSource.FAVORITES) saveFavoritesState()
                updateCivitaiWidget()
            } else {
                handleBackgroundDecodeFailure(uri, advanceOnFailure, requestToken)
            }
        }
    }

    private fun handleBackgroundDecodeFailure(
        uri: Uri,
        advanceOnFailure: Boolean,
        requestToken: Int
    ) {
        if (!advanceOnFailure) {
            showToast(getString(R.string.crypto_background_load_error_toast))
            return
        }

        lifecycleScope.launch {
            val removed = shuffleManager.removeInvalidUri(uri)
            if (requestToken != backgroundRequestToken) return@launch

            if (!removed) {
                showToast(getString(R.string.crypto_background_load_error_toast))
                return@launch
            }

            if (shuffleManager.imageCount() == 0) {
                if (backgroundSource == ClickerBackgroundSource.FAVORITES) {
                    selectImageSource(ClickerBackgroundSource.FOLDER)
                    return@launch
                }
                backgroundImageView.setImageDrawable(null)
                updateAutoBackgroundLoop()
                notifyMissingBackgroundSource()
                return@launch
            }

            showNextBackgroundImage(notifyIfMissing = false)
        }
    }

    private suspend fun decodeBackgroundBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val metrics = resources.displayMetrics
            val targetWidth = metrics.widthPixels.coerceAtLeast(1)
            val targetHeight = metrics.heightPixels.coerceAtLeast(1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeWithImageDecoder(uri, targetWidth, targetHeight)
            } else {
                decodeWithBitmapFactory(uri, targetWidth, targetHeight)
            }
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(uri: Uri, targetWidth: Int, targetHeight: Int): Bitmap {
        val source = ImageDecoder.createSource(contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val sampleSize = calculateSampleSize(info.size.width, info.size.height, targetWidth, targetHeight)
            decoder.setTargetSampleSize(sampleSize)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
        }
    }

    private fun decodeWithBitmapFactory(uri: Uri, targetWidth: Int, targetHeight: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val width = boundsOptions.outWidth
        val height = boundsOptions.outHeight
        if (width <= 0 || height <= 0) return null

        val sampleSize = calculateSampleSize(width, height, targetWidth, targetHeight)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun calculateSampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
        val safeTargetWidth = targetWidth.coerceAtLeast(1)
        val safeTargetHeight = targetHeight.coerceAtLeast(1)
        val widthRatio = ceil(width.toDouble() / safeTargetWidth.toDouble()).toInt()
        val heightRatio = ceil(height.toDouble() / safeTargetHeight.toDouble()).toInt()
        return max(widthRatio, heightRatio).coerceAtLeast(1)
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private suspend fun fetchCryptoPrices() {
        if (isLoading) return
        isLoading = true
        cryptoWidgetView.showLoading()

        val controllerBtc = activeBtcCall
        val controllerEth = activeEthCall
        controllerBtc?.cancel()
        controllerEth?.cancel()

        try {
            val window = comparisonWindow
            val fetchKlines = window.usesKlines && klineRefStale()
            val (btcPrice, ethPrice, freshBtcRef, freshEthRef) = withContext(Dispatchers.IO) {
                val btcDeferred = async { fetchCryptoWidgetPrice(btcEndpoint) }
                val ethDeferred = async { fetchCryptoWidgetPrice(ethEndpoint) }
                val btcRefDeferred = if (fetchKlines) async { fetchKlineOpenPrice(btcSymbol, window) } else null
                val ethRefDeferred = if (fetchKlines) async { fetchKlineOpenPrice(ethSymbol, window) } else null
                FourDoubles(btcDeferred.await(), ethDeferred.await(), btcRefDeferred?.await(), ethRefDeferred?.await())
            }

            if (fetchKlines) {
                btcKlineRef = freshBtcRef
                ethKlineRef = freshEthRef
                lastKlineRefFetchMs = System.currentTimeMillis()
            }

            val prevBtc = if (window.usesKlines) btcKlineRef else btcPriceUsd?.takeIf { it.isFinite() }
            val prevEth = if (window.usesKlines) ethKlineRef else ethPriceUsd?.takeIf { it.isFinite() }

            previousBtcPriceUsd = prevBtc
            previousEthPriceUsd = prevEth
            btcPriceUsd = btcPrice
            ethPriceUsd = ethPrice

            cryptoWidgetView.updatePrices(btcPriceUsd, previousBtcPriceUsd, ethPriceUsd, previousEthPriceUsd)
            cryptoWidgetView.clearStatus()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            cryptoWidgetView.showError()
        } finally {
            activeBtcCall = null
            activeEthCall = null
            isLoading = false
        }
    }

    private data class FourDoubles(val a: Double, val b: Double, val c: Double?, val d: Double?)

    private suspend fun fetchKlineOpenPrice(symbol: String, window: CryptoComparisonWindow): Double? {
        val url = "$CRYPTO_WIDGET_BASE_URL/api/v3/klines?symbol=$symbol&interval=${window.klineInterval}&limit=${window.klineLimit}"
        val request = Request.Builder().url(url).build()
        val response = httpClient.newCall(request).await()
        if (!response.isSuccessful) { response.close(); return null }
        val body = response.body?.string().orEmpty()
        response.close()
        return runCatching {
            org.json.JSONArray(body).getJSONArray(0).getString(1).toDoubleOrNull()
        }.getOrNull()
    }

    private suspend fun fetchCryptoWidgetPrice(endpoint: String): Double {
        val url = buildCryptoWidgetUrl(endpoint)
        val request = Request.Builder().url(url).build()
        val call = httpClient.newCall(request)
        if (endpoint == btcEndpoint) {
            activeBtcCall = call
        } else if (endpoint == ethEndpoint) {
            activeEthCall = call
        }

        val response = call.await()
        if (!response.isSuccessful) {
            response.close()
            throw IOException("HTTP ${response.code}")
        }
        val body = response.body?.string().orEmpty()
        response.close()

        val price = JSONObject(body).optString("price").toDoubleOrNull()
        return price?.takeIf { it.isFinite() } ?: throw IllegalStateException("Invalid price payload")
    }

    private fun buildCryptoWidgetUrl(endpoint: String): String {
        val normalized = endpoint.trim()
        if (normalized.startsWith("http://", ignoreCase = true) || normalized.startsWith("https://", ignoreCase = true)) {
            return normalized
        }
        val base = CRYPTO_WIDGET_BASE_URL.trimEnd('/')
        if (normalized.isEmpty()) {
            return base
        }
        return if (normalized.startsWith('/')) {
            base + normalized
        } else {
            "$base/$normalized"
        }
    }

    private fun onCryptoToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setCryptoWidgetEnabled(this, enabled)
        cryptoWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) {
            startRefreshLoop()
            startEurUsdLoop()
        } else {
            stopRefreshLoop()
            stopEurUsdLoop()
        }
    }

    private fun openCryptoChart(asset: String) {
        val intent = Intent(this, CryptoChartActivity::class.java).apply {
            putExtra(CryptoChartActivity.EXTRA_EUR, useEurCurrency)
            putExtra(CryptoChartActivity.EXTRA_ASSET, asset)
        }
        startActivity(intent)
    }

    private fun onEarthToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setEarthWidgetEnabled(this, enabled)
        earthMoonWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) startAstronomyLoop() else stopAstronomyLoop()
    }

    private fun onChessToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setChessWidgetEnabled(this, enabled)
        chessWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) chessWidgetView.reload()
    }

    private fun onDraughtsToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setDraughtsWidgetEnabled(this, enabled)
        draughtsWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) draughtsWidgetView.reload()
    }

    private fun onSudokuToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setSudokuWidgetEnabled(this, enabled)
        sudokuWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) sudokuWidgetView.reload(lifecycleScope)
    }

    private fun onGame2048ToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setGame2048WidgetEnabled(this, enabled)
        game2048WidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) game2048WidgetView.reload()
    }

    private fun onNewsToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setNewsWidgetEnabled(this, enabled)
        newsWidgetView.setToggleEnabled(enabled)
        if (enabled) newsWidgetView.refresh()
    }

    private fun onSolitaireToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setSolitaireWidgetEnabled(this, enabled)
        solitaireWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) solitaireWidgetView.reload(lifecycleScope)
    }

    private fun onBlackjackToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setBlackjackWidgetEnabled(this, enabled)
        blackjackWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) blackjackWidgetView.reload()
    }

    private fun onColorStackToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setColorStackWidgetEnabled(this, enabled)
        colorStackWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
        if (enabled) colorStackWidgetView.reload()
    }

    private fun onMusicToggleChanged(enabled: Boolean) {
        MainClickerPreferences.setMusicWidgetEnabled(this, enabled)
        musicPlayerWidgetView.visibility = if (enabled) View.VISIBLE else View.GONE
    }

    private fun startAstronomyLoop() {
        if (astronomyJob?.isActive == true) return
        astronomyJob = lifecycleScope.launch {
            while (isActive) {
                val snap = withContext(Dispatchers.Default) {
                    AstronomyCalculator.compute(System.currentTimeMillis())
                }
                earthMoonWidgetView.updateSnapshot(snap)
                delay(10 * 60 * 1000L)  // mise à jour toutes les 10 minutes
            }
        }
    }

    private fun stopAstronomyLoop() {
        astronomyJob?.cancel()
        astronomyJob = null
    }

    private fun startEurUsdLoop() {
        if (!MainClickerPreferences.isCryptoWidgetEnabled(this) ||
            !MainClickerPreferences.isCryptoEurUsdEnabled(this)) return
        if (eurUsdJob?.isActive == true) return
        eurUsdJob = lifecycleScope.launch {
            while (isActive) {
                fetchEurUsdRate()
                delay(EURUSD_REFRESH_MS)
            }
        }
    }

    private fun stopEurUsdLoop() {
        eurUsdJob?.cancel()
        eurUsdJob = null
    }

    private suspend fun fetchEurUsdRate() {
        try {
            val rate = withContext(Dispatchers.IO) {
                val request = Request.Builder().url(EURUSD_URL).build()
                val response = httpClient.newCall(request).await()
                if (!response.isSuccessful) { response.close(); return@withContext null }
                val body = response.body?.string().orEmpty()
                response.close()
                JSONObject(body).optJSONObject("rates")?.optString("USD")?.toDoubleOrNull()
            }
            previousEurUsdRate = eurUsdRate?.takeIf { it.isFinite() }
            eurUsdRate = rate
            cryptoWidgetView.updateEurUsdRate(eurUsdRate, previousEurUsdRate)
        } catch (_: CancellationException) {
            throw CancellationException()
        } catch (_: Exception) {
            // silencieux : le taux garde sa dernière valeur connue
        }
    }

    // ── Popups d'opacité sur long-press des labels de la bannière ────────────

    private fun setupOpacityLongPress() {
        findViewById<TextView>(R.id.main_clicker_label_earth).setOnClickListener { anchor ->
            showEarthWidgetPopup(anchor)
        }
        findViewById<TextView>(R.id.main_clicker_label_chess).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_chess_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getChessWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setChessWidgetOpacityPercent(this, it) },
                applyValue1 = { chessWidgetView.alpha = it / 100f }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_draughts).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_draughts_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getDraughtsWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setDraughtsWidgetOpacityPercent(this, it) },
                applyValue1 = { draughtsWidgetView.alpha = it / 100f }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_sudoku).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_sudoku_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getSudokuWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setSudokuWidgetOpacityPercent(this, it) },
                applyValue1 = { sudokuWidgetView.applyBackgroundOpacity(it) },
                label2 = getString(R.string.crypto_sudoku_numbers_opacity_label),
                getValue2 = { MainClickerPreferences.getSudokuNumbersOpacityPercent(this) },
                setValue2 = { MainClickerPreferences.setSudokuNumbersOpacityPercent(this, it) },
                applyValue2 = { sudokuWidgetView.applyNumbersOpacity(it) }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_2048).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_game2048_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getGame2048WidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setGame2048WidgetOpacityPercent(this, it) },
                applyValue1 = { game2048WidgetView.applyBackgroundOpacity(it) }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_crypto).setOnClickListener { anchor ->
            showCryptoWidgetPopup(anchor)
        }
        findViewById<TextView>(R.id.main_clicker_label_news).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_news_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getNewsWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setNewsWidgetOpacityPercent(this, it) },
                applyValue1 = { newsWidgetView.applyBackgroundOpacity(it) },
                label3 = getString(R.string.crypto_refresh_interval_section),
                labels3 = NewsFetchInterval.entries.map { it.shortLabel },
                getValue3 = { MainClickerPreferences.getNewsFetchIntervalIndex(this) },
                setValue3 = { MainClickerPreferences.setNewsFetchIntervalIndex(this, it) },
                applyValue3 = {
                    newsWidgetView.setFetchIntervalMs(NewsFetchInterval.fromIndex(it).intervalMs)
                }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_solitaire).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_solitaire_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getSolitaireWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setSolitaireWidgetOpacityPercent(this, it) },
                applyValue1 = { solitaireWidgetView.applyBackgroundOpacity(it) }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_blackjack).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_blackjack_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getBlackjackWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setBlackjackWidgetOpacityPercent(this, it) },
                applyValue1 = { blackjackWidgetView.applyBackgroundOpacity(it) }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_color_stack).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_color_stack_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getColorStackWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setColorStackWidgetOpacityPercent(this, it) },
                applyValue1 = { colorStackWidgetView.applyBackgroundOpacity(it) }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_clicker).setOnClickListener { anchor ->
            showClickerPopup(anchor)
        }
        findViewById<TextView>(R.id.main_clicker_label_rpg).setOnClickListener { anchor ->
            showRpgPopup(anchor)
        }
        findViewById<TextView>(R.id.main_clicker_label_music).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_music_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getMusicWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setMusicWidgetOpacityPercent(this, it) },
                applyValue1 = { musicPlayerWidgetView.applyBackgroundOpacity(it) }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_pipetap).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_pipetap_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getPipeTapWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setPipeTapWidgetOpacityPercent(this, it) },
                applyValue1 = { pipeTapWidgetView.applyBackgroundOpacity(it) }
            )
        }
        findViewById<TextView>(R.id.main_clicker_label_the_line).setOnClickListener { anchor ->
            showOpacityPopup(
                anchor = anchor,
                label1 = getString(R.string.crypto_the_line_widget_opacity_label),
                getValue1 = { MainClickerPreferences.getTheLineWidgetOpacityPercent(this) },
                setValue1 = { MainClickerPreferences.setTheLineWidgetOpacityPercent(this, it) },
                applyValue1 = { theLineWidgetView.applyBackgroundOpacity(it) }
            )
        }
    }

    /** Place et taille de la bande Aventure : sous la bande du clicker, ou collée en bas de l'écran. */
    private fun applyRpgBandPlace() {
        val lp = rpgBandView.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        val unset = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
        if (MainClickerPreferences.isRpgAtBottom(this)) {
            lp.topToBottom = unset
            lp.bottomToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        } else {
            lp.bottomToBottom = unset
            lp.topToBottom = R.id.rpg_band_top
        }
        lp.height = (MainClickerPreferences.getRpgHeightDp(this) * resources.displayMetrics.density).roundToInt()
        rpgBandView.layoutParams = lp
        applyBannerTapZone()
    }

    /**
     * La zone de tap du haut de page rouvre la bannière. Quand la bande Aventure est collée tout en haut (bannière
     * repliée, pas de clicker au-dessus), la zone s'arrête avant sa colonne de boutons : le sac, la carte, la
     * taverne et les succès restent à portée de doigt.
     */
    private fun applyBannerTapZone() {
        // Le clicker et l'Aventure viennent d'apparaître ou de disparaître : la zone libre de l'image change.
        backgroundImageView.post { applyImageFit() }
        val lp = bannerTapZone.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        val bandOnTop = rpgBandView.visibility == View.VISIBLE && clickerBannerView.visibility != View.VISIBLE &&
            !MainClickerPreferences.isRpgAtBottom(this)
        val bandLp = rpgBandView.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        val margin = if (bandOnTop) bandLp.marginEnd + com.Atom2Universe.app.crypto.rpg.ui.RpgBandView.buttonsWidth(bandLp.height) else 0
        if (lp.marginEnd == margin) return
        lp.marginEnd = margin
        bannerTapZone.layoutParams = lp
    }

    private fun showRpgPopup(anchor: View) {
        val popupView = layoutInflater.inflate(R.layout.popup_opacity_sliders, null)
        val val1 = popupView.findViewById<TextView>(R.id.popup_value_1)
        val slider1 = popupView.findViewById<Slider>(R.id.popup_slider_1)
        popupView.findViewById<TextView>(R.id.popup_label_1).text = getString(R.string.rpg_band_opacity)
        val opacity = MainClickerPreferences.getRpgOpacityPercent(this)
        slider1.value = opacity.toFloat()
        val1.text = getString(R.string.crypto_widget_opacity_value, opacity)
        slider1.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val pct = value.roundToInt()
            MainClickerPreferences.setRpgOpacityPercent(this, pct)
            rpgBandView.alpha = pct / 100f
            val1.text = getString(R.string.crypto_widget_opacity_value, pct)
        }

        popupView.findViewById<View>(R.id.popup_slider2_container).visibility = View.VISIBLE
        val val2 = popupView.findViewById<TextView>(R.id.popup_value_2)
        val slider2 = popupView.findViewById<Slider>(R.id.popup_slider_2)
        slider2.visibility = View.VISIBLE
        slider2.valueFrom = MainClickerPreferences.RPG_HEIGHT_MIN.toFloat()
        slider2.valueTo = MainClickerPreferences.RPG_HEIGHT_MAX.toFloat()
        slider2.stepSize = 8f
        popupView.findViewById<TextView>(R.id.popup_label_2).text = getString(R.string.rpg_band_height)
        val height = MainClickerPreferences.getRpgHeightDp(this)
        slider2.value = height.toFloat()
        val2.text = getString(R.string.atom_banner_height_value, height)
        slider2.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val dp = value.roundToInt()
            MainClickerPreferences.setRpgHeightDp(this, dp)
            applyRpgBandPlace()
            val2.text = getString(R.string.atom_banner_height_value, dp)
        }

        popupView.findViewById<View>(R.id.popup_toggle_container).visibility = View.VISIBLE
        popupView.findViewById<TextView>(R.id.popup_toggle_label).text = getString(R.string.rpg_band_bottom)
        val bottomSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_toggle_switch)
        bottomSwitch.isChecked = MainClickerPreferences.isRpgAtBottom(this)
        bottomSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setRpgAtBottom(this, isChecked)
            applyRpgBandPlace()
        }

        val popup = com.Atom2Universe.app.util.ImmersivePopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        )
        popup.isOutsideTouchable = true
        popup.elevation = 16f
        // La bulle se pose sous la bande quand celle-ci est en haut, pour voir la bande pendant les réglages ; elle la
        // suit quand sa taille ou sa place change.
        fun spot(): IntArray {
            val a = IntArray(2).also { anchor.getLocationOnScreen(it) }
            var y = a[1] + anchor.height + 4
            if (rpgBandView.visibility == View.VISIBLE && !MainClickerPreferences.isRpgAtBottom(this)) {
                val b = IntArray(2).also { rpgBandView.getLocationOnScreen(it) }
                y = maxOf(y, b[1] + rpgBandView.height + (8 * resources.displayMetrics.density).roundToInt())
            }
            return intArrayOf(a[0], y)
        }
        val follow = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (popup.isShowing) spot().let { popup.update(it[0], it[1], -1, -1) }
        }
        rpgBandView.addOnLayoutChangeListener(follow)
        popup.setOnDismissListener { rpgBandView.removeOnLayoutChangeListener(follow) }
        spot().let { popup.showAtLocation(anchor, android.view.Gravity.NO_GRAVITY, it[0], it[1]) }
    }

    private fun showClickerPopup(anchor: View) {
        val popupView = layoutInflater.inflate(R.layout.popup_opacity_sliders, null)

        val lbl1 = popupView.findViewById<TextView>(R.id.popup_label_1)
        val val1 = popupView.findViewById<TextView>(R.id.popup_value_1)
        val slider1 = popupView.findViewById<Slider>(R.id.popup_slider_1)
        val container2 = popupView.findViewById<View>(R.id.popup_slider2_container)
        val lbl2 = popupView.findViewById<TextView>(R.id.popup_label_2)
        val val2 = popupView.findViewById<TextView>(R.id.popup_value_2)
        val slider2 = popupView.findViewById<Slider>(R.id.popup_slider_2)
        val container3 = popupView.findViewById<View>(R.id.popup_slider3_container)
        val lbl3 = popupView.findViewById<TextView>(R.id.popup_label_3)
        val val3 = popupView.findViewById<TextView>(R.id.popup_value_3)
        val slider3 = popupView.findViewById<Slider>(R.id.popup_slider_3)

        // Slider opacité (0–100)
        lbl1.text = getString(R.string.crypto_label_banner_opacity)
        val currentOpacity = MainClickerPreferences.getClickerOpacityPercent(this)
        slider1.value = currentOpacity.toFloat()
        val1.text = getString(R.string.crypto_widget_opacity_value, currentOpacity)
        slider1.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val pct = value.roundToInt()
            MainClickerPreferences.setClickerOpacityPercent(this, pct)
            clickerBannerView.applyOpacity(pct)
            val1.text = getString(R.string.crypto_widget_opacity_value, pct)
        }

        // Slider taille (36–200 dp)
        container2.visibility = View.VISIBLE
        slider2.visibility = View.VISIBLE
        slider2.valueFrom = 36f
        slider2.valueTo = 200f
        slider2.stepSize = 4f
        lbl2.text = getString(R.string.atom_banner_height)
        val currentHeight = MainClickerPreferences.getClickerHeightDp(this)
        slider2.value = currentHeight.toFloat()
        val2.text = getString(R.string.atom_banner_height_value, currentHeight)
        slider2.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val dp = value.roundToInt()
            MainClickerPreferences.setClickerHeightDp(this, dp)
            clickerBannerView.applySize(dp)
            val2.text = getString(R.string.atom_banner_height_value, dp)
        }

        // Slider décimales (0–5)
        container3.visibility = View.VISIBLE
        slider3.visibility = View.VISIBLE
        lbl3.text = getString(R.string.crypto_label_decimals)
        val currentDigits = MainClickerPreferences.getClickerDecimalDigits(this)
        slider3.value = currentDigits.toFloat()
        val3.text = "$currentDigits"
        slider3.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val d = value.roundToInt()
            MainClickerPreferences.setClickerDecimalDigits(this, d)
            com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber.mantissaFractionDigits = d
            val3.text = "$d"
        }

        // Toggle format alphabétique (1.23a)
        val toggle4Container = popupView.findViewById<View>(R.id.popup_toggle4_container)
        val toggle4Label = popupView.findViewById<TextView>(R.id.popup_toggle4_label)
        val toggle4Switch = popupView.findViewById<SwitchCompat>(R.id.popup_toggle4_switch)
        toggle4Container.visibility = View.VISIBLE
        toggle4Label.text = getString(R.string.crypto_label_alpha_format)
        toggle4Switch.isChecked = MainClickerPreferences.isClickerAlphaFormat(this)
        toggle4Switch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setClickerAlphaFormat(this, isChecked)
            com.Atom2Universe.app.crypto.clicker.engine.LayeredNumber.useAlphaFormat = isChecked
        }

        // Toggle atome animé
        val toggleContainer = popupView.findViewById<View>(R.id.popup_toggle_container)
        val toggleLabel = popupView.findViewById<TextView>(R.id.popup_toggle_label)
        val toggleSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_toggle_switch)
        toggleContainer.visibility = View.VISIBLE
        toggleLabel.text = getString(R.string.atom_animated)
        toggleSwitch.isChecked = MainClickerPreferences.isAtomSpringEnabled(this)
        toggleSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setAtomSpringEnabled(this, isChecked)
            atomSpringView.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        // Toggle animation réduite
        val toggle2Container = popupView.findViewById<View>(R.id.popup_toggle2_container)
        val toggle2Label = popupView.findViewById<TextView>(R.id.popup_toggle2_label)
        val toggle2Switch = popupView.findViewById<SwitchCompat>(R.id.popup_toggle2_switch)
        toggle2Container.visibility = View.VISIBLE
        toggle2Label.text = getString(R.string.atom_low_animation)
        toggle2Switch.isChecked = MainClickerPreferences.isAtomLowAnimation(this)
        toggle2Switch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setAtomLowAnimation(this, isChecked)
            atomSpringView.setLowAnimation(isChecked)
        }

        // Toggle image agrandie
        val toggle3Container = popupView.findViewById<View>(R.id.popup_toggle3_container)
        val toggle3Label = popupView.findViewById<TextView>(R.id.popup_toggle3_label)
        val toggle3Switch = popupView.findViewById<SwitchCompat>(R.id.popup_toggle3_switch)
        toggle3Container.visibility = View.VISIBLE
        toggle3Label.text = getString(R.string.atom_bigger_image)
        toggle3Switch.isChecked = MainClickerPreferences.isAtomBiggerImage(this)
        toggle3Switch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setAtomBiggerImage(this, isChecked)
            atomSpringView.setBiggerImage(isChecked)
        }

        // Bouton sélection dossier images personnalisées pour l'atome
        val folderRow = popupView.findViewById<View>(R.id.popup_folder_row)
        val folderBtn = popupView.findViewById<Button>(R.id.popup_folder_btn)
        val folderResetBtn = popupView.findViewById<Button>(R.id.popup_folder_reset_btn)
        folderRow.visibility = View.VISIBLE
        val hasCustomFolder = MainClickerPreferences.getCustomAtomFolderUri(this) != null
        folderBtn.text = getString(
            if (hasCustomFolder) R.string.atom_custom_folder_change else R.string.atom_custom_folder_pick
        )
        folderResetBtn.text = getString(R.string.atom_custom_folder_reset)
        folderResetBtn.visibility = if (hasCustomFolder) View.VISIBLE else View.GONE
        folderBtn.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            openAtomFolderLauncher.launch(intent)
        }
        folderResetBtn.setOnClickListener {
            MainClickerPreferences.setCustomAtomFolderUri(this, null)
            atomSpringView.setCustomImageUris(emptyList())
            folderBtn.text = getString(R.string.atom_custom_folder_pick)
            folderResetBtn.visibility = View.GONE
        }

        val popup = com.Atom2Universe.app.util.ImmersivePopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        )
        popup.isOutsideTouchable = true
        popup.elevation = 16f
        popup.showAsDropDown(anchor, 0, 4)
    }

    // ── Dossier d'images ──────────────────────────────────────────────────────

    private fun openFolderPicker(currentFolder: Uri?, forExport: Boolean = false) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && currentFolder != null) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, currentFolder)
            }
        }
        if (forExport) exportFolderLauncher.launch(intent) else openFolderLauncher.launch(intent)
    }

    private fun persistFolderPermission(uri: Uri, flags: Int) {
        val persistedFlags = flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        if (persistedFlags == 0) return
        try {
            contentResolver.takePersistableUriPermission(uri, persistedFlags)
        } catch (_: SecurityException) {}
    }

    private fun updateFolderValueView(textView: TextView, folderUri: Uri?) {
        if (folderUri == null) {
            textView.text = getString(R.string.crypto_background_no_folder)
            return
        }
        lifecycleScope.launch {
            val displayName = withContext(Dispatchers.IO) { resolveFolderName(folderUri) }
            textView.text = getString(R.string.crypto_background_folder_selected, displayName)
        }
    }

    private fun resolveFolderName(uri: Uri): String {
        val documentFile = DocumentFile.fromTreeUri(this, uri)
        val name = documentFile?.name
        if (!name.isNullOrBlank()) return name
        val lastSegment = uri.lastPathSegment.orEmpty()
        return lastSegment.substringAfterLast(":").substringAfterLast("/").ifBlank { uri.toString() }
    }

    private fun uriToDisplayPath(uri: Uri): String {
        val lastSegment = uri.lastPathSegment ?: return uri.toString()
        // ExternalStorage URIs: "primary:DCIM/Camera/image.jpg"
        val path = if (lastSegment.contains(':')) lastSegment.substringAfter(':') else lastSegment
        return path
    }

    private fun applyCustomAtomFolder(folderUri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            val uris = listImageUrisFromFolder(folderUri)
            withContext(Dispatchers.Main) {
                atomSpringView.setCustomImageUris(uris)
            }
        }
    }

    private fun listImageUrisFromFolder(folderUri: Uri): List<Uri> {
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(folderUri)
            val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(folderUri, treeDocId)
            val uris = mutableListOf<Uri>()
            contentResolver.query(
                childUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val mime = cursor.getString(mimeCol) ?: continue
                    if (mime.startsWith("image/")) {
                        val docId = cursor.getString(idCol)
                        uris.add(DocumentsContract.buildDocumentUriUsingTree(folderUri, docId))
                    }
                }
            }
            uris.sortedBy { it.lastPathSegment }
        } catch (_: Exception) { emptyList() }
    }

    private fun saveCivitaiPicture(file: java.io.File) {
        if (civitaiActionJob?.isActive == true || file != currentCivitaiFile()) return
        val site = backgroundSource.site ?: return
        val checked = civitai.saved(file)
        if (!checked && civitai.exportFolder == null && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            pictureAwaitingPermission = file.absolutePath
            picturePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        civitaiActionJob = lifecycleScope.launch {
            val success = if (checked) civitai.unvalidate(file) else civitai.save(file, site)
            if (!success) showToast(getString(R.string.floating_web_image_error_save))
        }
        civitaiActionJob?.invokeOnCompletion { runOnUiThread { updateCivitaiWidget() } }
        updateCivitaiWidget()
    }

    private fun discardCivitaiPicture(file: java.io.File) {
        if (civitaiActionJob?.isActive == true || file != currentCivitaiFile()) return
        val source = backgroundSource
        stopBackgroundLoop()
        civitaiImageJob?.cancel()
        var removed = false
        civitaiActionJob = lifecycleScope.launch { removed = civitai.hide(file) }
        civitaiActionJob?.invokeOnCompletion { error ->
            runOnUiThread {
                if (error == null && source == backgroundSource && file == currentCivitaiFile()) {
                    if (removed) {
                        startCivitaiUndo()
                        clearDisplayedBackground()
                        // Hiding leaves the list on the image before the hidden one: going backward, that is the next to show.
                        showCivitaiImage(if (civitaiDirection < 0) 0 else 1, notifyIfMissing = true)
                    } else {
                        showToast(getString(R.string.civitai_trash_error))
                        startBackgroundLoop()
                    }
                    refreshCivitaiPosition()
                }
                updateCivitaiWidget()
            }
        }
        updateCivitaiWidget()
    }

    // Long press on the counter: the images of the current list open in a gallery where they are checked or crossed.
    private fun openCivitaiSorter() {
        if (!usingCivitai || !backgroundDisplayEnabled || !clickerInForeground || civitaiActionJob?.isActive == true) return
        val source = backgroundSource
        lifecycleScope.launch {
            val files = civitai.sortList(source)
            if (files.isEmpty() || source != backgroundSource) {
                showToast(getString(R.string.clicker_civitai_unavailable))
                return@launch
            }
            civitaiSorter.launch(Intent(this@MainClickerActivity, GalleryActivity::class.java)
                .putExtra(GalleryActivity.EXTRA_PATHS, files.map { it.absolutePath }.toTypedArray())
                .putExtra(GalleryActivity.EXTRA_SAVED, files.filter(civitai::saved).map { it.nameWithoutExtension }.toTypedArray()))
        }
    }

    // Validation of the sorting gallery: the copies are made first, then the crossed images leave the rotation.
    private fun applyCivitaiSorting(sorting: CivitaiSorting) {
        val site = backgroundSource.site
        stopBackgroundLoop()
        civitaiImageJob?.cancel()
        endCivitaiUndo()
        var failed = 0
        civitaiActionJob = lifecycleScope.launch {
            if (site != null) for (id in sorting.save) {
                val file = civitai.cached(id) ?: continue
                if (!civitai.save(file, site)) failed++
            }
            civitai.discard(sorting.reject.mapNotNull(civitai::cached))
        }
        civitaiActionJob?.invokeOnCompletion {
            runOnUiThread {
                if (failed > 0) showToast(getString(R.string.floating_web_image_error_save))
                reloadBackground(force = false)
            }
        }
        updateCivitaiWidget()
    }

    private fun startCivitaiUndo() {
        civitaiUndoJob?.cancel()
        civitaiUndoJob = lifecycleScope.launch {
            delay(CIVITAI_UNDO_MS)
            civitai.confirmHide()
        }
        civitaiUndoJob?.invokeOnCompletion { runOnUiThread { updateCivitaiWidget() } }
    }

    private fun endCivitaiUndo() {
        if (civitaiUndoJob?.isActive != true) return
        civitaiUndoJob?.cancel()
        lifecycleScope.launch { civitai.confirmHide() }
    }

    private fun undoCivitaiHide() {
        if (civitaiUndoJob?.isActive != true || civitaiActionJob?.isActive == true) return
        civitaiUndoJob?.cancel()
        val source = backgroundSource
        stopBackgroundLoop()
        civitaiImageJob?.cancel()
        var restored: java.io.File? = null
        civitaiActionJob = lifecycleScope.launch { restored = civitai.undoHide() }
        civitaiActionJob?.invokeOnCompletion { error ->
            runOnUiThread {
                val file = restored
                if (error == null && file != null && source == backgroundSource) {
                    showCivitaiImage(0, notifyIfMissing = false, targetId = file.nameWithoutExtension)
                } else {
                    startBackgroundLoop()
                }
                updateCivitaiWidget()
            }
        }
        updateCivitaiWidget()
    }

    // ── Dialog Réglages ───────────────────────────────────────────────────────

    private fun showSettingsDialog() {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.dialog_crypto_settings, null)

        val folderView = view.findViewById<TextView>(R.id.settings_folder_value)
        settingsDialogFolderView = folderView
        updateFolderValueView(folderView, MainClickerPreferences.getFolderUri(this))

        view.findViewById<View>(R.id.settings_choose_folder_btn).setOnClickListener {
            dialog.dismiss()
            openFolderPicker(MainClickerPreferences.getFolderUri(this))
        }

        fun setupSwitch(id: Int, getter: () -> Boolean, setter: (Boolean) -> Unit, onChanged: (() -> Unit)? = null) {
            val sw = view.findViewById<SwitchMaterial>(id)
            sw.isChecked = getter()
            sw.setOnCheckedChangeListener { _, isChecked -> setter(isChecked); onChanged?.invoke() }
        }

        setupSwitch(R.id.settings_background_enabled,
            { MainClickerPreferences.isBackgroundDisplayEnabled(this) },
            { MainClickerPreferences.setBackgroundDisplayEnabled(this, it) },
            {
                backgroundDisplayEnabled = MainClickerPreferences.isBackgroundDisplayEnabled(this)
                // Le bouton du fond d'écran ramène aussi le widget des images au centre : une porte de secours s'il est perdu.
                centerImageWidgetPending = true
                applyBackgroundDisplayPreference()
                if (usingCivitai && backgroundDisplayEnabled) reloadBackground(force = false)
            }
        )

        val currentImageNameView = view.findViewById<TextView>(R.id.settings_current_image_name)
        val currentUri = if (usingCivitai) null else shuffleManager.currentUri()
        if (currentUri != null) {
            val displayPath = uriToDisplayPath(currentUri)
            if (displayPath.isNotBlank()) {
                currentImageNameView.text = displayPath
                currentImageNameView.visibility = View.VISIBLE
            }
        }

        val slideshowValueView = view.findViewById<TextView>(R.id.settings_slideshow_value)
        val slideshowSlider = view.findViewById<Slider>(R.id.settings_slideshow_slider)
        val currentMinutes = MainClickerPreferences.getSlideshowMinutes(this)
        slideshowSlider.value = minutesToSliderIndex(currentMinutes).toFloat()
        slideshowValueView.text = slideshowDurationLabel(currentMinutes)
        slideshowSlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val minutes = sliderIndexToMinutes(value.toInt())
            MainClickerPreferences.setSlideshowMinutes(this, minutes)
            slideshowIntervalMs = minutes * 60_000L
            slideshowValueView.text = slideshowDurationLabel(minutes)
            updateAutoBackgroundLoop()
        }

        setupImageFitSpinner(view.findViewById(R.id.settings_image_fit))

        val destinationValue = view.findViewById<TextView>(R.id.civitai_destination_value)
        val resetDestination = view.findViewById<View>(R.id.civitai_default_destination)
        fun updateDestination() {
            val uri = civitai.exportFolder
            destinationValue.text = if (uri == null) getString(R.string.civitai_pictures_path)
                                    else DocumentsContract.getTreeDocumentId(uri)
            resetDestination.isVisible = uri != null
        }
        updateDestination()
        view.findViewById<View>(R.id.civitai_choose_destination).setOnClickListener {
            dialog.dismiss()
            pendingExportSite = backgroundSource.site
            openFolderPicker(civitai.exportFolder, forExport = true)
        }
        resetDestination.setOnClickListener {
            civitai.exportFolder = null
            updateDestination()
        }
        val transparencySlider = view.findViewById<Slider>(R.id.civitai_transparency_slider)
        val transparencyValue = view.findViewById<TextView>(R.id.civitai_transparency_value)
        transparencySlider.value = civitai.transparency.toFloat()
        transparencyValue.text = getString(R.string.civitai_transparency_value, civitai.transparency)
        transparencySlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                civitai.transparency = value.toInt()
                transparencyValue.text = getString(R.string.civitai_transparency_value, value.toInt())
                updateCivitaiWidget()
            }
        }
        val orientationButton = view.findViewById<TextView>(R.id.civitai_orientation)
        fun updateOrientationLabel() {
            orientationButton.text = getString(R.string.civitai_orientation, getString(when (civitai.orientation) {
                ImageOrientation.ALL -> R.string.civitai_orientation_all
                ImageOrientation.PORTRAIT -> R.string.civitai_orientation_portrait
                ImageOrientation.LANDSCAPE -> R.string.civitai_orientation_landscape
            }))
        }
        updateOrientationLabel()
        orientationButton.setOnClickListener {
            civitai.orientation = civitai.orientation.next()
            updateOrientationLabel()
            applyCivitaiOrientation()
        }
        val ownImages = backgroundSource == ClickerBackgroundSource.FOLDER
        updateDestination()
        orientationButton.isVisible = usingCivitai
        view.findViewById<View>(R.id.civitai_destination_controls).isVisible = usingCivitai
        view.findViewById<View>(R.id.settings_choose_folder_btn).isVisible = ownImages
        folderView.isVisible = ownImages
        currentImageNameView.isVisible = ownImages && currentImageNameView.text.isNotEmpty()

        setupSwitch(R.id.settings_clicker_sound_enabled,
            { MainClickerPreferences.isClickerSoundEnabled(this) },
            { enabled -> MainClickerPreferences.setClickerSoundEnabled(this, enabled); clickerSoundEngine.muted = !enabled }
        )
        setupSwitch(R.id.settings_keep_screen_on,
            { MainClickerPreferences.isKeepScreenOnEnabled(this) },
            { MainClickerPreferences.setKeepScreenOnEnabled(this, it) },
            { keepScreenOnEnabled = MainClickerPreferences.isKeepScreenOnEnabled(this); applyKeepScreenOnPreference() }
        )
        setupSwitch(R.id.settings_status_bar,
            { MainClickerPreferences.isStatusBarVisible(this) },
            { MainClickerPreferences.setStatusBarVisible(this, it) },
            { statusBarVisible = MainClickerPreferences.isStatusBarVisible(this); applySystemBarsPreference() }
        )
        setupSwitch(R.id.settings_nav_bar,
            { MainClickerPreferences.isNavBarVisible(this) },
            { MainClickerPreferences.setNavBarVisible(this, it) },
            { navBarVisible = MainClickerPreferences.isNavBarVisible(this); applySystemBarsPreference() }
        )
        val bannerList = view.findViewById<RecyclerView>(R.id.settings_banner_list)
        val bannerGrid = GridLayoutManager(this, 1)
        bannerList.layoutManager = bannerGrid
        val minColumnWidth = (190 * resources.displayMetrics.density * resources.configuration.fontScale.coerceAtLeast(1f)).toInt()
        bannerList.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val columns = ((right - left) / minColumnWidth).coerceAtLeast(1)
            if (columns != bannerGrid.spanCount) bannerGrid.spanCount = columns
        }
        val bannerItems = MainClickerPreferences.getBannerToggleOrder(this).mapNotNull { key ->
            if (key == "rpg" && !com.Atom2Universe.app.games.pixel.PxLibrary.present) return@mapNotNull null
            val labelRes = widgetLabelRes[key] ?: return@mapNotNull null
            val visible = widgetBannerVisibleGetter[key]?.invoke() ?: true
            BannerToggleItem(key, labelRes, visible)
        }.toMutableList()
        val bannerAdapter = BannerToggleAdapter(bannerItems)
        val touchHelper = ItemTouchHelper(BannerDragCallback(bannerAdapter))
        bannerAdapter.startDrag = { touchHelper.startDrag(it) }
        bannerList.adapter = bannerAdapter
        touchHelper.attachToRecyclerView(bannerList)

        dialog.setOnDismissListener {
            settingsDialogFolderView = null
        }
        dialog.setContentView(view)
        dialog.show()
    }

    private fun slideshowDurationLabel(minutes: Int): String = when (minutes) {
        0 -> getString(R.string.crypto_slideshow_duration_off)
        60 -> getString(R.string.crypto_slideshow_duration_1h)
        else -> getString(R.string.crypto_slideshow_duration_value, minutes)
    }

    private fun minutesToSliderIndex(minutes: Int): Int =
        SLIDESHOW_STEPS.indexOfFirst { it >= minutes }.takeIf { it >= 0 } ?: (SLIDESHOW_STEPS.size - 1)

    private fun sliderIndexToMinutes(index: Int): Int =
        SLIDESHOW_STEPS.getOrElse(index) { SLIDESHOW_STEPS.last() }

    // ── Popup widget Crypto (long-press label) ────────────────────────────────

    private fun showCryptoWidgetPopup(anchor: View) {
        val popupView = layoutInflater.inflate(R.layout.popup_crypto_widget, null)

        val opacityValue = popupView.findViewById<TextView>(R.id.popup_crypto_opacity_value)
        val opacitySlider = popupView.findViewById<Slider>(R.id.popup_crypto_opacity_slider)
        val currentOpacity = MainClickerPreferences.getWidgetOpacityPercent(this)
        opacitySlider.value = currentOpacity.toFloat()
        opacityValue.text = getString(R.string.crypto_widget_opacity_value, currentOpacity)
        opacitySlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val pct = value.roundToInt()
            MainClickerPreferences.setWidgetOpacityPercent(this, pct)
            cryptoWidgetView.applyBackgroundOpacity(pct)
            opacityValue.text = getString(R.string.crypto_widget_opacity_value, pct)
        }

        val refreshValue = popupView.findViewById<TextView>(R.id.popup_crypto_refresh_value)
        val refreshSlider = popupView.findViewById<Slider>(R.id.popup_crypto_refresh_slider)
        val currentInterval = MainClickerPreferences.getRefreshInterval(this)
        refreshSlider.value = currentInterval.ordinal.toFloat()
        refreshValue.text = refreshIntervalShortLabel(currentInterval)
        refreshSlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val interval = MainClickerRefreshInterval.fromIndex(value.toInt())
            MainClickerPreferences.setRefreshInterval(this, interval)
            if (interval != refreshInterval) {
                refreshInterval = interval
                stopRefreshLoop()
                startRefreshLoop()
            }
            refreshValue.text = refreshIntervalShortLabel(interval)
        }

        val minimalSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_crypto_minimal_switch)
        minimalSwitch.isChecked = MainClickerPreferences.isCryptoWidgetMinimal(this)
        minimalSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setCryptoWidgetMinimal(this, isChecked)
            applyCryptoWidgetMinimal(isChecked)
        }

        val eurSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_crypto_eur_switch)
        eurSwitch.isChecked = MainClickerPreferences.isCryptoWidgetEur(this)
        eurSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setCryptoWidgetEur(this, isChecked)
            applyEurCurrency(isChecked)
        }

        val comparisonValue = popupView.findViewById<TextView>(R.id.popup_crypto_comparison_value)
        val comparisonSlider = popupView.findViewById<Slider>(R.id.popup_crypto_comparison_slider)
        val currentWindowIndex = MainClickerPreferences.getCryptoComparisonWindowIndex(this)
        comparisonSlider.value = currentWindowIndex.toFloat()
        comparisonValue.text = CryptoComparisonWindow.fromIndex(currentWindowIndex).label
        comparisonSlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val idx = value.toInt()
            MainClickerPreferences.setCryptoComparisonWindowIndex(this, idx)
            comparisonWindow = CryptoComparisonWindow.fromIndex(idx)
            invalidateKlineCache()
            comparisonValue.text = comparisonWindow.label
        }

        val eurUsdSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_crypto_eurusd_switch)
        eurUsdSwitch.isChecked = MainClickerPreferences.isCryptoEurUsdEnabled(this)
        eurUsdSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setCryptoEurUsdEnabled(this, isChecked)
            cryptoWidgetView.setEurUsdEnabled(isChecked)
            if (isChecked) {
                // La boucle télécharge le taux dès son démarrage.
                startEurUsdLoop()
            } else {
                stopEurUsdLoop()
            }
        }

        val popup = com.Atom2Universe.app.util.ImmersivePopupWindow(popupView, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        popup.isOutsideTouchable = true
        popup.elevation = 16f
        popup.showAsDropDown(anchor, 0, 4)
    }

    private fun applyCryptoWidgetMinimal(minimal: Boolean) {
        cryptoWidgetView.setMinimalMode(minimal)
        cryptoWidgetView.updatePrices(btcPriceUsd, previousBtcPriceUsd, ethPriceUsd, previousEthPriceUsd)
    }

    private fun applyEurCurrency(isEur: Boolean) {
        useEurCurrency = isEur
        cryptoWidgetView.setCurrencyEur(isEur)
        invalidateKlineCache()
        btcPriceUsd = null
        previousBtcPriceUsd = null
        ethPriceUsd = null
        previousEthPriceUsd = null
        cryptoWidgetView.updatePrices(null, null, null, null)
        stopRefreshLoop()
        startRefreshLoop()
    }

    private fun refreshIntervalShortLabel(interval: MainClickerRefreshInterval): String = when (interval) {
        MainClickerRefreshInterval.FIVE_SEC -> getString(R.string.clicker_duration_s, 5)
        MainClickerRefreshInterval.TEN_SEC -> getString(R.string.clicker_duration_s, 10)
        MainClickerRefreshInterval.THIRTY_SEC -> getString(R.string.clicker_duration_s, 30)
        MainClickerRefreshInterval.ONE_MIN -> getString(R.string.clicker_duration_min, 1)
        MainClickerRefreshInterval.TWO_MIN -> getString(R.string.clicker_duration_min, 2)
        MainClickerRefreshInterval.FIVE_MIN -> getString(R.string.clicker_duration_min, 5)
    }

    // ── Popup widget Terre-Lune (long-press label) ────────────────────────────

    private fun showEarthWidgetPopup(anchor: View) {
        val popupView = layoutInflater.inflate(R.layout.popup_earth_widget, null)

        val opacityValue = popupView.findViewById<TextView>(R.id.popup_earth_opacity_value)
        val opacitySlider = popupView.findViewById<Slider>(R.id.popup_earth_opacity_slider)
        val currentOpacity = MainClickerPreferences.getEarthWidgetOpacityPercent(this)
        opacitySlider.value = currentOpacity.toFloat()
        opacityValue.text = getString(R.string.crypto_widget_opacity_value, currentOpacity)
        opacitySlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val pct = value.roundToInt()
            MainClickerPreferences.setEarthWidgetOpacityPercent(this, pct)
            earthMoonWidgetView.alpha = pct / 100f
            opacityValue.text = getString(R.string.crypto_widget_opacity_value, pct)
        }

        val onlyModeSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_earth_only_mode)
        onlyModeSwitch.isChecked = MainClickerPreferences.isEarthOnlyMode(this)
        onlyModeSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setEarthOnlyMode(this, isChecked)
            earthMoonWidgetView.setEarthOnlyMode(isChecked)
        }

        val cloudsSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_earth_clouds)
        cloudsSwitch.isChecked = MainClickerPreferences.isEarthShowClouds(this)
        cloudsSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setEarthShowClouds(this, isChecked)
            earthMoonWidgetView.setShowClouds(isChecked)
        }

        val terminatorSwitch = popupView.findViewById<SwitchCompat>(R.id.popup_earth_terminator)
        terminatorSwitch.isChecked = MainClickerPreferences.isEarthShowTerminator(this)
        terminatorSwitch.setOnCheckedChangeListener { _, isChecked ->
            MainClickerPreferences.setEarthShowTerminator(this, isChecked)
            earthMoonWidgetView.setShowTerminator(isChecked)
        }

        val popup = com.Atom2Universe.app.util.ImmersivePopupWindow(popupView, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        popup.isOutsideTouchable = true
        popup.elevation = 16f
        popup.showAsDropDown(anchor, 0, 4)
    }

    private fun showOpacityPopup(
        anchor: View,
        label1: String,
        getValue1: () -> Int,
        setValue1: (Int) -> Unit,
        applyValue1: (Int) -> Unit,
        label2: String? = null,
        getValue2: (() -> Int)? = null,
        setValue2: ((Int) -> Unit)? = null,
        applyValue2: ((Int) -> Unit)? = null,
        label3: String? = null,
        labels3: List<String>? = null,
        getValue3: (() -> Int)? = null,
        setValue3: ((Int) -> Unit)? = null,
        applyValue3: ((Int) -> Unit)? = null
    ) {
        val popupView = layoutInflater.inflate(R.layout.popup_opacity_sliders, null)

        val lbl1 = popupView.findViewById<TextView>(R.id.popup_label_1)
        val val1 = popupView.findViewById<TextView>(R.id.popup_value_1)
        val slider1 = popupView.findViewById<Slider>(R.id.popup_slider_1)
        val container2 = popupView.findViewById<View>(R.id.popup_slider2_container)
        val lbl2 = popupView.findViewById<TextView>(R.id.popup_label_2)
        val val2 = popupView.findViewById<TextView>(R.id.popup_value_2)
        val slider2 = popupView.findViewById<Slider>(R.id.popup_slider_2)
        val container3 = popupView.findViewById<View>(R.id.popup_slider3_container)
        val lbl3 = popupView.findViewById<TextView>(R.id.popup_label_3)
        val val3 = popupView.findViewById<TextView>(R.id.popup_value_3)
        val slider3 = popupView.findViewById<Slider>(R.id.popup_slider_3)

        lbl1.text = label1
        val current1 = getValue1()
        slider1.value = current1.toFloat()
        val1.text = getString(R.string.crypto_widget_opacity_value, current1)
        slider1.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val pct = value.roundToInt()
            setValue1(pct)
            applyValue1(pct)
            val1.text = getString(R.string.crypto_widget_opacity_value, pct)
        }

        if (label2 != null && getValue2 != null && setValue2 != null && applyValue2 != null) {
            container2.visibility = View.VISIBLE
            slider2.visibility = View.VISIBLE
            lbl2.text = label2
            val current2 = getValue2()
            slider2.value = current2.toFloat()
            val2.text = getString(R.string.crypto_widget_opacity_value, current2)
            slider2.addOnChangeListener { _, value, fromUser ->
                if (!fromUser) return@addOnChangeListener
                val pct = value.roundToInt()
                setValue2(pct)
                applyValue2(pct)
                val2.text = getString(R.string.crypto_widget_opacity_value, pct)
            }
        }

        // Slider 3 : paliers nommés (fréquence de mise à jour du widget News…).
        // La plage se déduit de labels3, et la valeur stockée est l'index du palier.
        if (label3 != null && labels3 != null && labels3.isNotEmpty() &&
            getValue3 != null && setValue3 != null && applyValue3 != null
        ) {
            val lastIndex = labels3.size - 1
            container3.visibility = View.VISIBLE
            slider3.visibility = View.VISIBLE
            slider3.valueFrom = 0f
            slider3.valueTo = lastIndex.toFloat()
            slider3.stepSize = 1f
            lbl3.text = label3
            val current3 = getValue3().coerceIn(0, lastIndex)
            slider3.value = current3.toFloat()
            val3.text = labels3[current3]
            slider3.addOnChangeListener { _, value, fromUser ->
                if (!fromUser) return@addOnChangeListener
                val idx = value.roundToInt().coerceIn(0, lastIndex)
                setValue3(idx)
                applyValue3(idx)
                val3.text = labels3[idx]
            }
        }

        val popup = com.Atom2Universe.app.util.ImmersivePopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        )
        popup.isOutsideTouchable = true
        popup.elevation = 16f
        popup.showAsDropDown(anchor, 0, 4)
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isCancelled) return
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                // Appel annulé entre-temps : la réponse ne sera jamais lue, on la ferme.
                continuation.resume(response) { _, unread, _ -> unread.close() }
            }
        })
        continuation.invokeOnCancellation {
            try {
                cancel()
            } catch (error: Throwable) {
                // Ignore cancellation failures.
            }
        }
    }

    // ── Drag-and-drop pour les toggles de bannière ────────────────────────────

    private data class BannerToggleItem(val key: String, val labelRes: Int, var visible: Boolean)

    private inner class BannerToggleAdapter(
        private val items: MutableList<BannerToggleItem>
    ) : RecyclerView.Adapter<BannerToggleAdapter.VH>() {

        var startDrag: ((RecyclerView.ViewHolder) -> Unit)? = null

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val dragHandle: ImageView = v.findViewById(R.id.banner_item_drag_handle)
            val label: TextView = v.findViewById(R.id.banner_item_label)
            val switch: SwitchMaterial = v.findViewById(R.id.banner_item_switch)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(layoutInflater.inflate(R.layout.item_banner_toggle, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.label.setText(item.labelRes)
            holder.switch.setOnCheckedChangeListener(null)
            holder.switch.isChecked = item.visible
            holder.switch.setOnCheckedChangeListener { _, isChecked ->
                item.visible = isChecked
                widgetBannerVisibleSetter[item.key]?.invoke(isChecked)
                applyBannerTogglesVisibility()
            }
            holder.dragHandle.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) startDrag?.invoke(holder)
                false
            }
        }

        override fun getItemCount() = items.size

        fun onItemMoved(from: Int, to: Int) {
            val moved = items.removeAt(from)
            items.add(to, moved)
            notifyItemMoved(from, to)
            MainClickerPreferences.setBannerToggleOrder(this@MainClickerActivity, items.map { it.key })
            applyBannerTogglesVisibility()
        }
    }

    private inner class BannerDragCallback(
        private val adapter: BannerToggleAdapter
    ) : ItemTouchHelper.Callback() {

        override fun getMovementFlags(rv: RecyclerView, vh: RecyclerView.ViewHolder) =
            makeMovementFlags(ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT, 0)

        override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
            adapter.onItemMoved(vh.bindingAdapterPosition, target.bindingAdapterPosition)
            return true
        }

        override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {}

        override fun isLongPressDragEnabled() = false
    }
}
