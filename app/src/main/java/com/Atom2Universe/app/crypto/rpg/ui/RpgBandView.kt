package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.util.SecureAssets
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.MainClickerPreferences
import com.Atom2Universe.app.crypto.rpg.engine.RpgCodec
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgReport
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxLibrary
import com.Atom2Universe.app.games.pixel.PxPresenter
import com.Atom2Universe.app.games.pixel.PxSprite
import java.io.File
import java.util.concurrent.Executors

/**
 * La partie d'idle RPG en cours : une seule pour toute l'appli, chargée à la première demande et
 * sauvegardée dans un petit fichier texte. Tout se fait sur le fil de l'interface, sauf l'écriture du fichier.
 */
object RpgGame {
    @Volatile private var engine: RpgEngine? = null
    @Volatile private var art: RpgArt? = null
    private val writer = Executors.newSingleThreadExecutor()

    private fun file(context: Context) = File(File(context.filesDir, "rpg").apply { mkdirs() }, "save.txt")

    @Synchronized
    fun engine(context: Context): RpgEngine = engine ?: run {
        val f = file(context.applicationContext)
        val text = try { if (f.exists()) f.readText() else null } catch (_: java.io.IOException) { null }
        // Le moteur apprend de l'écran quels dessins a chaque monde : c'est ce que comptent les collections.
        // Une partie neuve tire son hasard de l'horloge, et le numéro de sa première pièce : le dessin d'une pièce
        // vient de son numéro, et sans cela chaque partie offrirait les mêmes premières pièces (les deux mêmes épées…).
        val state = RpgCodec.read(text).also {
            if (!text.isNullOrEmpty()) return@also
            val seed = (System.nanoTime() xor System.currentTimeMillis().shl(20)).let { s -> if (s == 0L) 1L else s }
            it.rng = seed
            it.nextId = 1L + (seed ushr 1) % 1_000_000_000L
        }
        RpgEngine(state).also { e ->
            engine = e
            art(context.applicationContext).let { a -> if (e.catalog !== a.catalog) e.catalog = a.catalog }
        }
    }

    /** Les dessins et la partie sont déjà en mémoire : la bande peut se monter tout de suite. */
    val loaded: Boolean get() = engine != null && art != null

    /**
     * Lit les dessins et la partie sur un fil de fond (près de deux secondes : la page ne se fige pas), puis rappelle
     * [done] sur le fil de l'interface. Rien n'est lu au lancement de l'appli : seulement quand la bande s'allume.
     */
    fun load(context: Context, done: () -> Unit) {
        val app = context.applicationContext
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        Thread({ runCatching { engine(app) }; main.post(done) }, "rpg-load").start()
    }

    /**
     * La page du clicker se ferme : la partie est écrite, puis les dessins, la partie et les aperçus des décors sont
     * lâchés. L'Aventure ne garde rien en mémoire quand elle n'est pas ouverte ; elle relira tout à son retour.
     */
    @Synchronized
    fun release(context: Context) {
        save(context)
        engine = null
        art = null
        RpgSkinThumbs.release()
    }

    @Synchronized
    fun art(context: Context): RpgArt = art ?: run {
        fun read(names: List<String>) = names.joinToString("\n\n") { name ->
            SecureAssets.text(context.assets, "${PxLibrary.ROOT}/$name.txt") }
        val app = context.applicationContext
        // Les montagnes calculées une fois sont gardées ici (refaites si le cache est vidé).
        com.Atom2Universe.app.games.pixel.PxMountains.store = java.io.File(app.cacheDir, "montagnes")
        RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), {
            SecureAssets.text(app.assets, "${PxLibrary.ROOT}/${RpgArt.ZOMBIE_PACK}.txt")
        }, read(RpgArt.NEW_PACKS), { key ->
            // Un décor à débloquer : son fichier n'est lu que quand la bande le montre.
            runCatching { SecureAssets.text(app.assets, "${PxLibrary.ROOT}/${RpgArt.SKINS_DIR}/$key.txt") }.getOrNull()
        }, {
            SecureAssets.text(app.assets, "${PxLibrary.ROOT}/${RpgArt.CRITTER_PACK}.txt")
        }, {
            SecureAssets.text(app.assets, "${PxLibrary.ROOT}/${RpgArt.HORDE_PACK}.txt")
        }, { names ->
            names.joinToString("\n\n") { name ->
                SecureAssets.text(app.assets, "${PxLibrary.ROOT}/$name.txt") }
        }).also { a ->
            art = a
            // Des dessins relus (couleurs, style) : le moteur prend leur catalogue, l'ancien jeu de planches est libéré.
            engine?.let { e -> if (e.catalog !== a.catalog) e.catalog = a.catalog }
        }
    }

    /** Le réglage des couleurs a changé : les dessins seront relus à la prochaine demande. */
    @Synchronized
    fun reloadArt() { art = null }

    /**
     * Efface la partie (ligne « Aventure » de la remise à zéro, dans les statistiques) : le fichier part après les
     * écritures déjà en route, et la prochaine demande repart d'une partie neuve. Une bande déjà ouverte la reprend à
     * son prochain départ ([RpgBandView.start]) ; l'ancienne partie n'est plus jamais écrite.
     */
    @Synchronized
    fun reset(context: Context) {
        engine = null
        val target = file(context.applicationContext)
        try {
            writer.submit { target.delete(); File(target.parentFile, target.name + ".tmp").delete() }.get()
        } catch (_: Exception) { }
    }

    fun format(context: Context): RpgFormat =
        RpgFormat(context.resources.getStringArray(R.array.rpg_suffixes), context.getString(R.string.rpg_decimal).firstOrNull() ?: '.')

    /** À l'ouverture de la bande : ce que le héros a fait depuis la dernière fois, ou null. */
    fun resume(context: Context): RpgReport? {
        val e = engine(context)
        val now = System.currentTimeMillis()
        val last = e.state.lastSeen
        e.state.lastSeen = now
        val report = if (last <= 0L || now <= last) null else e.offline((now - last) / 1000L)
        // Écrite tout de suite : une appli tuée avant sa première sauvegarde (réinstallation, arrêt forcé)
        // recompterait sinon la même absence, et ses gains, au départ suivant.
        save(context)
        return report
    }

    fun save(context: Context) {
        val e = engine ?: return
        e.state.lastSeen = System.currentTimeMillis()
        val text = RpgCodec.write(e.state)
        val target = file(context.applicationContext)
        writer.execute {
            try {
                val tmp = File(target.parentFile, target.name + ".tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(target)) { target.writeText(text); tmp.delete() }
            } catch (_: java.io.IOException) { }
        }
    }
}

/**
 * La bande de combat de la page du clicker. Elle fait avancer le jeu tant qu'elle tourne ([start] / [stop]) ;
 * arrêtée, le héros continue par formule et le résumé s'affiche au retour.
 */
class RpgBandView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs), Choreographer.FrameCallback {

    private val presenter = PxPresenter()
    /** Les deux couches d'un monstre dessiné plus fin que la bande (voir [RpgScene.fine]). */
    private val finePresenter = PxPresenter()
    /** La couche d'un héros dessiné plus fin que la bande (Shaia), sous celle du monstre ([RpgScene.heroFine]). */
    private val heroPresenter = PxPresenter()
    /** La couche de l'équipe ([RpgScene.crew]) : les compagnons plus petits que leur dessin. */
    private val crewPresenter = PxPresenter()
    private val topPresenter = PxPresenter()
    /** Le médaillon d'une belle pièce présentée, devant tout le combat ([RpgScene.over]). */
    private val overPresenter = PxPresenter()
    /** Les couches du décor sous la bande, chacune à sa finesse ([RpgScene.deckShown]). */
    private val deckPresenters = ArrayList<PxPresenter>()
    /** La partie montrée : celle de [RpgGame], reprise à chaque départ si elle a été remise à zéro entre-temps. */
    lateinit var engine: RpgEngine
        private set
    /** La scène, montée quand les dessins sont lus ([RpgGame.load]) ; avant, la bande reste vide. */
    private lateinit var scene: RpgScene
    private val ready: Boolean get() = ::scene.isInitialized
    private var loading = false
    private var scale = 4
    /**
     * Les dessins de la couche de l'interface ([RpgScene.hud]) mis en images : gardés tant qu'ils servent, lâchés à
     * l'image où ils ne servent plus (un compteur qui change en fait un nouveau).
     */
    private val hudBitmaps = java.util.IdentityHashMap<PxSprite, Bitmap>()
    private val hudUsed = java.util.IdentityHashMap<PxSprite, Boolean>()
    private val hudRect = RectF()
    private val hudPaint = Paint().apply { isFilterBitmap = false }
    private var running = false
    private var lastFrame = 0L
    private var lastSave = 0L

    /** Le joueur a touché le sac, la carte des décors ou le coffre de la boutique. */
    var onOpenBag: (() -> Unit)? = null
    var onOpenMap: (() -> Unit)? = null
    var onOpenShop: (() -> Unit)? = null

    init {
        val radius = 10f * resources.displayMetrics.density
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
        clipToOutline = true
    }

    fun start() {
        if (running) return
        running = true
        if (!ready) {
            // Les dessins ne sont pas encore lus : la bande les attend sans figer la page, puis démarre.
            if (RpgGame.loaded) { engine = RpgGame.engine(context); rebuild() }
            else {
                if (!loading) {
                    loading = true
                    RpgGame.load(context) {
                        loading = false
                        if (!isAttachedToWindow || ready) return@load
                        engine = RpgGame.engine(context); rebuild()
                        if (running) { running = false; start() }
                    }
                }
                return
            }
        }
        // La partie a été remise à zéro ailleurs (statistiques) : la bande reprend la nouvelle.
        RpgGame.engine(context).let { if (it !== engine) { engine = it; scene.report = null; rebuild() } }
        RpgGame.resume(context)?.let { report ->
            scene.report = report
            val minutes = report.seconds / 60
            scene.reportClock = if (minutes >= 60) context.getString(R.string.rpg_clock_hours, minutes / 60, minutes % 60)
            else context.getString(R.string.rpg_clock_minutes, minutes)
        }
        scene.refreshBag()
        lastFrame = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        if (!running) return
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
        if (ready) RpgGame.save(context)
    }

    /** Les couleurs ont changé dans les réglages : la bande relit ses dessins et se redessine. */
    fun reloadArt() {
        RpgGame.reloadArt()
        if (ready) rebuild()
    }

    /** Monte la scène, ou la refait (nouveaux dessins ou nouvelle partie) en gardant le résumé en cours. */
    private fun rebuild() {
        val old = if (ready) scene else null
        scene = RpgScene(RpgGame.art(context), PxFont.load(context.assets), engine, RpgGame.format(context))
        if (old != null) { scene.report = old.report; scene.reportClock = old.reportClock; scene.arranging = old.arranging }
        scene.goldOnly = MainClickerPreferences.isRpgGoldOnly(context)
        scene.rarityNames = resources.getStringArray(R.array.rpg_rarities)
        scene.newWord = resources.getString(R.string.rpg_new_foe)
        scene.hud.px = scale
        if (width > 0 && height > 0) { scene.resize((width + scale - 1) / scale, (height + scale - 1) / scale); scene.frame(0f) }
        invalidate()
    }

    /** Le joueur range son équipe (bouton Réorganiser de la taverne) : la bande passe en mode rangement. */
    fun arrange() { if (!ready) return; scene.arranging = true; if (!running) { scene.frame(0f); invalidate() } }

    /** Un toucher ailleurs sur la page du clicker (la bande Aventure seule) : un coup de main au combat. */
    fun helpTap() { if (ready) scene.helpTap() }

    /** Le sac ou l'équipement a changé dans la fiche. */
    fun refresh() { if (!ready) return; scene.refreshBag(); if (!running) { scene.frame(0f); invalidate() } }

    override fun doFrame(nanos: Long) {
        if (!running || !ready) return
        Choreographer.getInstance().postFrameCallback(this)
        // Soixante images par seconde au plus, même sur un écran à 120 Hz.
        if (lastFrame != 0L && nanos - lastFrame < 15_000_000L) return
        val dt = if (lastFrame == 0L) 0f else ((nanos - lastFrame) / 1e9f).coerceAtMost(.05f)
        lastFrame = nanos
        scene.frame(dt)
        invalidate()
        if (lastSave == 0L) lastSave = nanos
        if (nanos - lastSave > 30_000_000_000L) { lastSave = nanos; RpgGame.save(context) }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        scale = (h / GAME_HEIGHT).coerceAtLeast(1)
        if (!ready) return
        scene.hud.px = scale
        scene.resize((w + scale - 1) / scale, (h + scale - 1) / scale)
        scene.frame(0f)
    }

    override fun onDraw(canvas: Canvas) {
        if (!ready) return
        val coming = scene.deckComing
        var n = 0
        scene.deckShown?.let { n = drawDeck(canvas, it, 0, if (coming != null) scene.deckCut else Int.MAX_VALUE, n) }
        if (coming != null) drawDeck(canvas, coming, scene.deckCut, Int.MAX_VALUE, n)
        presenter.draw(canvas, scene.screen, 0, 0, scale.toFloat())
        if (scene.layered) {
            drawFigures(canvas)
            if (scene.heroFined) scene.heroFine?.let { rows(canvas, heroPresenter, it, scale.toFloat() * scene.screen.w / it.w) }
            scene.fine?.let { rows(canvas, finePresenter, it, scale.toFloat() * scene.screen.w / it.w) }
            scene.top?.let { rows(canvas, topPresenter, it, scale.toFloat()) }
        }
        if (scene.overed) scene.over?.let { rows(canvas, overPresenter, it, scale.toFloat() * scene.screen.w / it.w) }
        drawHud(canvas)
    }

    /** Les dessins tels quels des figures mis en images : gardés tant qu'ils servent. */
    private val figureBitmaps = java.util.IdentityHashMap<PxSprite, Bitmap>()
    private val figureUsed = java.util.IdentityHashMap<PxSprite, Boolean>()
    private val figureRect = RectF()
    /** Un présentateur par rang de figure (dessin éclairé ou couche) : il garde ses pixels d'une image à l'autre. */
    private val figurePresenters = ArrayList<PxPresenter>()

    /** L'équipe, le héros, le chat ([RpgScene.figures]) : posés par la carte graphique, dans leur ordre. */
    private fun drawFigures(canvas: Canvas) {
        figureUsed.clear()
        val q = scale.toFloat()
        for (n in 0 until scene.figureCount) {
            val f = scene.figures[n]
            while (figurePresenters.size <= n) figurePresenters += PxPresenter()
            val layer = f.layer
            if (layer != null) { rows(canvas, figurePresenters[n], layer, scale.toFloat()); continue }
            val img = f.img
            val left = Math.round(f.x * q); val top = Math.round(f.y * q)
            if (img != null) {
                figurePresenters[n].drawPart(canvas, img, 0, 0, img.w, img.h, left, top, f.unit * q, upload = f.fresh)
                continue
            }
            val sp = f.sp ?: continue
            val bmp = figureBitmaps.getOrPut(sp) { Bitmap.createBitmap(sp.px, sp.w, sp.h, Bitmap.Config.ARGB_8888) }
            figureUsed[sp] = true
            figureRect.set(left.toFloat(), top.toFloat(), Math.round((f.x + sp.w * f.unit) * q).toFloat(),
                Math.round((f.y + sp.h * f.unit) * q).toFloat())
            if (f.flip) {
                canvas.save(); canvas.scale(-1f, 1f, figureRect.centerX(), 0f)
                canvas.drawBitmap(bmp, null, figureRect, hudPaint)
                canvas.restore()
            } else canvas.drawBitmap(bmp, null, figureRect, hudPaint)
        }
        if (figureBitmaps.size > figureUsed.size) figureBitmaps.keys.retainAll(figureUsed.keys)
    }

    /** Pose la couche [s] par [p], seulement sur ses lignes qui ont reçu quelque chose ([RpgScene.rowsFrom]). */
    private fun rows(canvas: Canvas, p: PxPresenter, s: com.Atom2Universe.app.games.pixel.PxScreen, k: Float) {
        p.drawPart(canvas, s, 0, scene.rowsFrom(s), s.w, scene.rowsTo(s), 0, 0, k)
    }

    /**
     * Pose les couches de [deck] qui ont reçu quelque chose, du fond vers le devant, entre les colonnes [from] et [to]
     * de la bande (un décor qui arrive), chacune seulement sur ses lignes reçues ; [n] : le premier présentateur libre.
     * Rend le suivant.
     */
    private fun drawDeck(canvas: Canvas, deck: RpgDeck, from: Int, to: Int, n: Int): Int {
        if (deck.cached) { drawKept(canvas, deck); return n }
        var next = n
        for (i in 0 until deck.count) {
            if (!deck.used(i)) continue
            val s = deck.screen(i); val k = deck.k(i)
            val x0 = (from.coerceAtLeast(0).toLong() * k).coerceAtMost(s.w.toLong()).toInt()
            val x1 = (to.toLong() * k).coerceIn(0L, s.w.toLong()).toInt()
            if (x1 <= x0) continue
            val p = deckPresenters.getOrNull(next) ?: PxPresenter().also { deckPresenters += it }
            p.drawPart(canvas, s, x0, deck.top[i], x1, deck.bottom[i], 0, 0, scale.toFloat() / k)
            next++
        }
        return next
    }

    /** Les présentateurs des couches gardées ([RpgDeck.cached]) : un par couche, qui garde ses pixels d'une image à l'autre. */
    private val keptPresenters = ArrayList<PxPresenter>()
    private var ambient: android.graphics.Shader? = null
    private var ambientKey = 0L
    private var ambientLow = 0

    /**
     * Pose les couches gardées d'un décor ([RpgDeck.cached]) : chacune n'est renvoyée à la carte graphique que si elle a
     * changé ; la nuit, celles que rien n'éclaire de près sont assombries par la carte graphique ([RpgDeck.gpuLit]).
     */
    private fun drawKept(canvas: Canvas, deck: RpgDeck) {
        for (i in 0 until deck.count) {
            if (!deck.used(i)) continue
            val s = deck.screen(i); val k = deck.k(i)
            while (keptPresenters.size <= i) keptPresenters += PxPresenter()
            val p = keptPresenters[i]
            p.drawPart(canvas, s, 0, deck.top[i], s.w, deck.bottom[i], 0, 0, scale.toFloat() / k,
                upload = deck.changed(i), light = if (deck.gpuLit[i]) ambientShader(deck) else null)
        }
    }

    /** L'ambiance de la nuit du décor, en dégradé du haut de la bande à son horizon : refaite quand elle change. */
    private fun ambientShader(deck: RpgDeck): android.graphics.Shader {
        val y = (deck.ambientHorizon * scale).toFloat()
        val key = (deck.ambientTop.toLong() shl 32) or (deck.ambientHorizon.toLong() * scale and 0xFFFFFFFFL)
        val old = ambient
        if (old != null && key == ambientKey && deck.ambientLow == ambientLow) return old
        ambientKey = key; ambientLow = deck.ambientLow
        return android.graphics.LinearGradient(0f, 0f, 0f, y, deck.ambientTop, deck.ambientLow, android.graphics.Shader.TileMode.CLAMP)
            .also { ambient = it }
    }

    /** La couche de l'interface, par-dessus tout, à la finesse de l'écran : chaque dessin agrandi d'un facteur entier. */
    private fun drawHud(canvas: Canvas) {
        val hud = scene.hud
        hudUsed.clear()
        for (i in 0 until hud.count) {
            val sp = hud.sprites[i] ?: continue
            val bitmap = hudBitmaps.getOrPut(sp) { Bitmap.createBitmap(sp.px, sp.w, sp.h, Bitmap.Config.ARGB_8888) }
            hudUsed[sp] = true
            val k = hud.ks[i]
            hudRect.set(hud.xs[i].toFloat(), hud.ys[i].toFloat(), hud.xs[i] + sp.w * k, hud.ys[i] + sp.h * k)
            canvas.drawBitmap(bitmap, null, hudRect, hudPaint)
        }
        if (hudBitmaps.size > hudUsed.size) hudBitmaps.keys.retainAll(hudUsed.keys)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!ready) return true
        // L'équipe se range : un seul doigt, qui prend un compagnon, le tire et le pose ; la coche valide.
        if (scene.arranging && scene.report == null) {
            val x = event.x / scale; val y = event.y / scale
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (scene.tap(x, y) == RpgScene.DONE) RpgGame.save(context)
                    else if (scene.grab(x, y)) parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> scene.drag(x, y)
                // Rien n'est écrit quand le doigt n'avait pris personne.
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (scene.drop()) RpgGame.save(context)
            }
            if (!running) { scene.frame(0f); invalidate() }
            return true
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                val before = scene.goldOnly
                when (scene.tap(event.getX(i) / scale, event.getY(i) / scale)) {
                    RpgScene.BAG -> onOpenBag?.invoke()
                    RpgScene.MAP -> onOpenMap?.invoke()
                    RpgScene.SHOP -> onOpenShop?.invoke()
                }
                // Le bouton invisible du coin haut gauche : on retient le choix.
                if (scene.goldOnly != before) {
                    MainClickerPreferences.setRpgGoldOnly(context, scene.goldOnly)
                    if (!running) { scene.frame(0f); invalidate() }
                }
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        stop()
        presenter.release(); finePresenter.release(); heroPresenter.release(); crewPresenter.release(); topPresenter.release(); overPresenter.release()
        for (p in deckPresenters) p.release()
        for (p in keptPresenters) p.release()
        for (p in figurePresenters) p.release()
        super.onDetachedFromWindow()
    }

    companion object {
        /** Hauteur visée de la bande, en pixels du jeu : l'agrandissement reste entier. */
        private const val GAME_HEIGHT = 76

        /** La largeur, en pixels de l'écran, de la colonne de boutons d'une bande haute de [height] pixels. */
        fun buttonsWidth(height: Int): Int = (height / GAME_HEIGHT).coerceAtLeast(1) * RpgScene.BUTTONS
    }
}
