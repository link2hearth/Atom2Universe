package com.Atom2Universe.app.crypto.rpg.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import java.io.File
import kotlin.random.Random

/**
 * Les aperçus des décors : chaque paysage peint une fois comme dans la bande (en plein jour, sans personne), sa couche
 * fine comprise, deux fois plus fin que la bande. Peindre un décor demande de lire son fichier : c'est fait une seule
 * fois, petit à petit (un aperçu par image, sur le fil de l'écran), puis gardé sur le disque jusqu'à la prochaine
 * installation de l'appli. Les derniers servis restent en mémoire.
 *
 * Une clé est celle d'un décor ([RpgSkins.KEYS]) ou [world] (le décor de base d'un monde).
 */
internal class RpgSkinThumbs private constructor(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val memory = LruCache<String, Bitmap>(KEPT)
    private val waiting = LinkedHashMap<String, MutableList<(Bitmap) -> Unit>>()
    private var running = false
    private val dir: File by lazy {
        // Un dossier par version installée : les aperçus d'une version d'avant (décors retouchés) partent.
        val stamp = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        val root = app.cacheDir
        root.listFiles()?.forEach { if (it.name.startsWith(PREFIX) && it.name != PREFIX + stamp) it.deleteRecursively() }
        File(root, PREFIX + stamp).also { it.mkdirs() }
    }

    /** L'aperçu de [key] s'il est déjà prêt (mémoire ou disque) ; sinon null, et [ready] sera rappelé quand il le sera. */
    fun get(key: String, ready: (Bitmap) -> Unit): Bitmap? {
        memory.get(key)?.let { return it }
        val file = File(dir, "$key.png")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })
                ?.let { memory.put(key, it); return it }
        }
        waiting.getOrPut(key) { ArrayList() }.add(ready)
        if (!running) { running = true; main.post(::next) }
        return null
    }

    /** L'aperçu de [key] tout de suite (peint maintenant s'il le faut), en pixels : la scène de l'antre le montre. */
    fun sprite(key: String): PxSprite {
        val b = get(key) {} ?: paint(key).also { waiting.remove(key) }
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return PxSprite(b.width, b.height, px)
    }

    /** Peint les aperçus demandés, un par image, pour que la page reste fluide pendant ce temps. */
    private fun next() {
        val key = waiting.keys.firstOrNull()
        if (key == null) { running = false; return }
        val start = SystemClock.uptimeMillis()
        val made = memory.get(key) ?: paint(key)
        waiting.remove(key)?.forEach { it(made) }
        main.postDelayed(::next, (SystemClock.uptimeMillis() - start).coerceIn(8L, 40L))
    }

    private fun paint(key: String): Bitmap {
        val art = RpgGame.art(app)
        val skin = RpgSkins.KEYS.indexOf(key)
        // Le décor de base d'un monde se peint comme lui (avec sa météo) : pas de décor à part.
        val look = if (skin >= 0 && RpgSkins.worldOf(key) < 0) art.skinLookOf(key) else null
        val home = if (skin >= 0) RpgSkins.HOME[skin] else key.removePrefix(WORLD).toIntOrNull() ?: 0
        val s = PxScreen(W, H, H)
        // Toujours le même tirage pour le même décor : son aperçu ne change pas d'une fois à l'autre.
        val backdrop = RpgBackdrop(art, Random(key.hashCode())).apply { patient = true }
        art.loosely { backdrop.draw(s, home, W, H, H - 12, SCROLL, 0f, 0L, look) }
        // Deux fois plus fin : les couches du décor sous la bande, puis la bande agrandie par-dessus là où elle peint.
        val w2 = W * 2; val h2 = H * 2
        val out = IntArray(w2 * h2)
        backdrop.deck.paint(out, w2, h2, 2)
        for (y in 0 until H) for (x in 0 until W) {
            val c = s.buf[y * W + x]
            if (c ushr 24 == 0) continue
            val at = y * 2 * w2 + x * 2
            out[at] = c; out[at + 1] = c; out[at + w2] = c; out[at + w2 + 1] = c
        }
        for (i in out.indices) out[i] = out[i] or (0xFF shl 24)
        val b = Bitmap.createBitmap(out, w2, h2, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.RGB_565, false)
        memory.put(key, b)
        runCatching { File(dir, "$key.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return b
    }

    companion object {
        /** La taille d'un aperçu, en pixels de la bande (sa hauteur est celle de la bande) ; l'image fait le double. */
        const val W = 152
        const val H = 76
        /** Où commence le défilement du décor dans l'aperçu. */
        private const val SCROLL = 40f
        private const val KEPT = 40
        private const val PREFIX = "rpg_paysages_"
        /** La clé de l'aperçu du décor de base du monde [world]. */
        private const val WORLD = "monde_"
        fun world(world: Int) = WORLD + world

        private var shared: RpgSkinThumbs? = null

        /** L'Aventure se ferme : les aperçus gardés en mémoire partent (ceux du disque restent). */
        fun release() { shared = null }
        fun of(context: Context): RpgSkinThumbs = shared ?: RpgSkinThumbs(context).also { shared = it }
    }
}
