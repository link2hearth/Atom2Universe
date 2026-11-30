package com.Atom2Universe.app.util

import android.content.res.AssetManager
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.InflaterInputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * La lecture des dessins et images protégés (la liste est dans `app/build.gradle.kts`, `protectedAssetPrefixes`).
 *
 * Dans l'APK, ils sont compressés puis chiffrés au build : un fichier commence alors par `A2UE`, suivi de 16 octets
 * d'IV, puis du contenu chiffré (AES/CTR) avec la clé rendue par [nativeKey] (brouillée dans la bibliothèque native
 * `a2u_assetkey`, jamais une chaîne en clair du dex). Un fichier sans cet en-tête est rendu tel quel : la même
 * lecture marche pour un build sans clé ou pour un fichier non protégé.
 *
 * Sur GitHub, ces fichiers sont chiffrés par git-crypt : une copie du dépôt sans la clé n'a que des fichiers qui
 * commencent par `\0GITCRYPT\0`. [readable] le voit, et les jeux concernés se cachent au lieu de planter.
 */
object SecureAssets {
    private val MAGIC = "A2UE".toByteArray()
    private val GIT_CRYPT = byteArrayOf(0) + "GITCRYPT".toByteArray() + byteArrayOf(0)

    private val libraryLoaded = runCatching { System.loadLibrary("a2u_assetkey") }.isSuccess

    private external fun nativeKey(): String

    private val key: SecretKeySpec? by lazy {
        val hex = (if (libraryLoaded) runCatching { nativeKey() }.getOrNull() else null)
            ?.takeIf { it.length == 32 } ?: return@lazy null
        SecretKeySpec(ByteArray(16) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }, "AES")
    }

    /** Le contenu en clair du fichier `assets/<path>`. */
    fun bytes(assets: AssetManager, path: String): ByteArray = decode(assets.open(path).use { it.readBytes() })

    /** Le même contenu, en flux : à la place de `assets.open(path)`. */
    fun open(assets: AssetManager, path: String): InputStream = ByteArrayInputStream(bytes(assets, path))

    /** Le contenu en texte : à la place de `assets.open(path).bufferedReader().use { it.readText() }`. */
    fun text(assets: AssetManager, path: String): String = bytes(assets, path).toString(Charsets.UTF_8)

    /** Vrai si le fichier est là et lisible : ni absent, ni vide, ni resté chiffré par git-crypt. */
    fun readable(assets: AssetManager, path: String): Boolean = runCatching {
        assets.open(path).use { input ->
            val head = ByteArray(GIT_CRYPT.size)
            var read = 0
            while (read < head.size) {
                val n = input.read(head, read, head.size - read)
                if (n < 0) break
                read += n
            }
            read > 0 && !(read == head.size && head.contentEquals(GIT_CRYPT))
        }
    }.getOrDefault(false)

    private fun decode(raw: ByteArray): ByteArray {
        if (raw.size < MAGIC.size + 16 || (0 until MAGIC.size).any { raw[it] != MAGIC[it] }) return raw
        val k = key ?: return raw
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, k, IvParameterSpec(raw, MAGIC.size, 16))
        val packed = cipher.doFinal(raw, MAGIC.size + 16, raw.size - MAGIC.size - 16)
        return InflaterInputStream(ByteArrayInputStream(packed)).use { it.readBytes() }
    }
}
