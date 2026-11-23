package com.Atom2Universe.app.crypto.rpg.ui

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
    private var engine: RpgEngine? = null
    private var art: RpgArt? = null
    private val writer = Executors.newSingleThreadExecutor()

    private fun file(context: Context) = File(File(context.filesDir, "rpg").apply { mkdirs() }, "save.txt")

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

    fun art(context: Context): RpgArt = art ?: run {
        fun read(names: List<String>) = names.joinToString("\n\n") { name ->
            context.assets.open("${PxLibrary.ROOT}/$name.txt").bufferedReader().use { it.readText() } }
        val app = context.applicationContext
        RpgArt(read(RpgArt.SHEETS), read(RpgArt.PACKS), MainClickerPreferences.isRpgRetro(context), {
            app.assets.open("${PxLibrary.ROOT}/${RpgArt.ZOMBIE_PACK}.txt").bufferedReader().use { it.readText() }
        }, if (MainClickerPreferences.isRpgNewLook(context)) read(RpgArt.NEW_PACKS) else null, { key ->
            // Un décor à débloquer : son fichier n'est lu que quand la bande le montre.
            runCatching { app.assets.open("${PxLibrary.ROOT}/${RpgArt.SKINS_DIR}/$key.txt").bufferedReader().use { it.readText() } }.getOrNull()
        }, {
            app.assets.open("${PxLibrary.ROOT}/${RpgArt.CRITTER_PACK}.txt").bufferedReader().use { it.readText() }
        }, {
            app.assets.open("${PxLibrary.ROOT}/${RpgArt.HORDE_PACK}.txt").bufferedReader().use { it.readText() }
        }).also { a ->
            art = a
            // Des dessins relus (couleurs, style) : le moteur prend leur catalogue, l'ancien jeu de planches est libéré.
            engine?.let { e -> if (e.catalog !== a.catalog) e.catalog = a.catalog }
        }
    }

    /** Le réglage des couleurs a changé : les dessins seront relus à la prochaine demande. */
    fun reloadArt() { art = null }

    /**
     * Efface la partie (ligne « Aventure » de la remise à zéro, dans les statistiques) : le fichier part après les
     * écritures déjà en route, et la prochaine demande repart d'une partie neuve. Une bande déjà ouverte la reprend à
     * son prochain départ ([RpgBandView.start]) ; l'ancienne partie n'est plus jamais écrite.
     */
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
    /** La couche de l'équipe, entre la bande et celle du monstre ([RpgScene.crew]). */
    private val crewPresenter = PxPresenter()
    private val topPresenter = PxPresenter()
    /** Le lointain d'un décor à débloquer, deux fois plus fin, sous la bande ([RpgScene.back]). */
    private val backPresenter = PxPresenter()
    /** La partie montrée : celle de [RpgGame], reprise à chaque départ si elle a été remise à zéro entre-temps. */
    var engine: RpgEngine = RpgGame.engine(context)
        private set
    private var scene = RpgScene(RpgGame.art(context), PxFont.load(context.assets), engine, RpgGame.format(context))
    private var scale = 4
    /** L'œuf du monde en haut de la bande ([RpgScene.zoneIcon]), gardé en image tant qu'on reste dans ce monde. */
    private var eggSprite: PxSprite? = null
    private var eggBitmap: Bitmap? = null
    private val eggRect = RectF()
    private val eggPaint = Paint()
    private var running = false
    private var lastFrame = 0L
    private var lastSave = 0L

    /** Le joueur a touché le sac, la carte des mondes, la chope de la taverne ou la coupe des succès. */
    var onOpenBag: (() -> Unit)? = null
    var onOpenMap: (() -> Unit)? = null
    var onOpenTeam: (() -> Unit)? = null
    var onOpenFeats: (() -> Unit)? = null

    /** Le joueur range son équipe : compagnons et familiers se tirent au doigt, jusqu'à la coche de la bande. */
    fun arrange() { scene.arranging = true; redraw() }

    private fun redraw() { if (!running) { scene.frame(0f); invalidate() } }

    init {
        scene.goldOnly = MainClickerPreferences.isRpgGoldOnly(context)
        val radius = 10f * resources.displayMetrics.density
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
        clipToOutline = true
    }

    fun start() {
        if (running) return
        running = true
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
        scene.drop()
        if (!running) return
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
        RpgGame.save(context)
    }

    /** Les couleurs ont changé dans les réglages : la bande relit ses dessins et se redessine. */
    fun reloadArt() {
        RpgGame.reloadArt()
        rebuild()
    }

    /** Refait la scène (nouveaux dessins ou nouvelle partie) en gardant le résumé et le rangement en cours. */
    private fun rebuild() {
        val report = scene.report; val clock = scene.reportClock
        val arranging = scene.arranging
        scene = RpgScene(RpgGame.art(context), PxFont.load(context.assets), engine, RpgGame.format(context))
        scene.report = report; scene.reportClock = clock
        scene.arranging = arranging
        scene.goldOnly = MainClickerPreferences.isRpgGoldOnly(context)
        if (width > 0 && height > 0) { scene.resize((width + scale - 1) / scale, (height + scale - 1) / scale); scene.frame(0f) }
        invalidate()
    }

    /** Un toucher ailleurs sur la page du clicker (la bande Aventure seule) : un coup de main au combat. */
    fun helpTap() = scene.helpTap()

    /** Le sac ou l'équipement a changé dans la fiche. */
    fun refresh() { scene.refreshBag(); if (!running) { scene.frame(0f); invalidate() } }

    override fun doFrame(nanos: Long) {
        if (!running) return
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
        scene.resize((w + scale - 1) / scale, (h + scale - 1) / scale)
        scene.frame(0f)
    }

    override fun onDraw(canvas: Canvas) {
        if (scene.backed) scene.back?.let { backPresenter.draw(canvas, it, 0, 0, scale.toFloat() * scene.screen.w / it.w) }
        presenter.draw(canvas, scene.screen, 0, 0, scale.toFloat())
        if (scene.layered) {
            if (scene.crewed) scene.crew?.let { crewPresenter.draw(canvas, it, 0, 0, scale.toFloat() * scene.screen.w / it.w) }
            scene.fine?.let { finePresenter.draw(canvas, it, 0, 0, scale.toFloat() * scene.screen.w / it.w) }
            scene.top?.let { topPresenter.draw(canvas, it, 0, 0, scale.toFloat()) }
        }
        scene.zoneIcon?.let { egg -> drawEgg(canvas, egg) }
    }

    /**
     * L'œuf du monde, à la finesse de l'écran, dans sa case de la bande (son trait noir y est déjà). Il garde ses
     * points entiers quand il tient en taille réelle ou plus ; plus petit, il est réduit en douceur, sans perdre de ligne.
     */
    private fun drawEgg(canvas: Canvas, egg: PxSprite) {
        val bitmap = eggBitmap?.takeIf { eggSprite === egg } ?: Bitmap.createBitmap(egg.px, egg.w, egg.h, Bitmap.Config.ARGB_8888)
            .also { eggBitmap = it; eggSprite = egg }
        val boxW = RpgScene.ZONE_W * scale.toFloat(); val boxH = RpgScene.ZONE_H * scale.toFloat()
        val exact = minOf(boxW / egg.w, boxH / egg.h)
        val k = if (exact >= 1f) kotlin.math.floor(exact) else exact
        eggPaint.isFilterBitmap = k < 1f
        val ew = egg.w * k; val eh = egg.h * k
        val left = kotlin.math.round(scene.zoneX * scale + (boxW - ew) / 2f); val top = kotlin.math.round(scene.zoneY * scale + (boxH - eh) / 2f)
        eggRect.set(left, top, left + ew, top + eh)
        canvas.drawBitmap(bitmap, null, eggRect, eggPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // L'équipe se range : un seul doigt, qui prend un personnage, le tire et le pose ; la coche valide.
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
            redraw()
            return true
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                val before = scene.goldOnly
                when (scene.tap(event.getX(i) / scale, event.getY(i) / scale)) {
                    RpgScene.BAG -> onOpenBag?.invoke()
                    RpgScene.MAP -> onOpenMap?.invoke()
                    RpgScene.TEAM -> onOpenTeam?.invoke()
                    RpgScene.FEATS -> onOpenFeats?.invoke()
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
        presenter.release(); finePresenter.release(); crewPresenter.release(); topPresenter.release(); backPresenter.release()
        super.onDetachedFromWindow()
    }

    companion object {
        /** Hauteur visée de la bande, en pixels du jeu : l'agrandissement reste entier. */
        private const val GAME_HEIGHT = 76

        /** La largeur, en pixels de l'écran, de la colonne de boutons d'une bande haute de [height] pixels. */
        fun buttonsWidth(height: Int): Int = (height / GAME_HEIGHT).coerceAtLeast(1) * RpgScene.BUTTONS
    }
}
