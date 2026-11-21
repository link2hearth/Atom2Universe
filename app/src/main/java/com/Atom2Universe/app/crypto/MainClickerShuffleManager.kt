package com.Atom2Universe.app.crypto

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.Atom2Universe.app.crypto.data.MainClickerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom

class MainClickerShuffleManager(
    private val repository: MainClickerRepository
) {

    enum class ReloadReason {
        LOADED,
        UNCHANGED,
        NO_FOLDER,
        NO_IMAGES,
        ERROR
    }

    data class ReloadResult(
        val reason: ReloadReason,
        val imageCount: Int
    )

    private val secureRandom = SecureRandom()
    private val supportedExtensions = setOf(
        "jpg", "jpeg", "png", "webp", "bmp", "gif", "avif", "heic", "heif"
    )

    private var lastFolderUriString: String? = null
    private var imageUris: List<Uri> = emptyList()
    private var shuffledOrder: MutableList<Int> = mutableListOf()
    private var history: MutableList<Int> = mutableListOf()
    private var historyPosition: Int = -1

    fun imageCount(): Int = imageUris.size

    /** Place dans le tour en cours : (image affichée, nombre d'images), 0 tant qu'aucune n'est affichée. */
    fun position(): Pair<Int, Int> = (historyPosition + 1) to imageUris.size

    fun currentUri(): Uri? {
        if (historyPosition !in history.indices) return null
        val index = history[historyPosition]
        return imageUris.getOrNull(index)
    }

    fun nextUri(): Uri? {
        if (imageUris.isEmpty()) return null

        if (historyPosition < history.lastIndex) {
            historyPosition += 1
            return currentUri()
        }

        // Si on a parcouru toutes les images, recommencer un nouveau cycle
        if (history.size >= imageUris.size) {
            startNewCycle()
        }

        val orderIndex = shuffledOrder.getOrNull(history.size) ?: return currentUri()
        history.add(orderIndex)
        historyPosition = history.lastIndex
        return currentUri()
    }

    private fun startNewCycle() {
        // Garder une trace de la dernière image affichée pour éviter de la répéter immédiatement
        val lastShown = history.lastOrNull()

        // Réinitialiser l'historique
        history = mutableListOf()
        historyPosition = -1

        // Créer un nouvel ordre mélangé
        shuffledOrder = imageUris.indices.toMutableList()
        fisherYatesShuffle(shuffledOrder)

        // Éviter que la première image du nouveau cycle soit la même que la dernière du cycle précédent
        if (lastShown != null && shuffledOrder.size > 1 && shuffledOrder.firstOrNull() == lastShown) {
            val swapIndex = 1 + secureRandom.nextInt(shuffledOrder.size - 1)
            val tmp = shuffledOrder[0]
            shuffledOrder[0] = shuffledOrder[swapIndex]
            shuffledOrder[swapIndex] = tmp
        }
    }

    fun previousUri(): Uri? {
        if (imageUris.isEmpty()) return null
        if (historyPosition <= 0) return currentUri()
        historyPosition -= 1
        return currentUri()
    }

    // L'état (listes, position) n'est lu et modifié que sur le fil appelant (UI) ; seuls le
    // parcours du dossier et la base passent sur IO, avec des copies.
    suspend fun reloadFromFolder(
        context: Context,
        folderUri: Uri?,
        force: Boolean
    ): ReloadResult {
        if (folderUri == null) {
            clearState()
            withContext(Dispatchers.IO) { repository.clearState() }
            return ReloadResult(ReloadReason.NO_FOLDER, 0)
        }

        val uriString = folderUri.toString()

        // Liste déjà en mémoire pour ce dossier (retour sur l'écran) : rien à relire.
        if (!force && uriString == lastFolderUriString && imageUris.isNotEmpty()) {
            return ReloadResult(ReloadReason.UNCHANGED, imageUris.size)
        }

        if (!force) {
            val persisted = withContext(Dispatchers.IO) { repository.loadState(uriString) }
            if (persisted != null) {
                applyPersistedState(uriString, persisted)
                val needsPersist =
                    persisted.isDirty ||
                    uriStrings(persisted.shuffledOrderUris) != uriStrings(shuffledOrderUris()) ||
                    uriStrings(persisted.historyUris) != uriStrings(historyUris()) ||
                    persisted.historyPosition != historyPosition
                if (needsPersist) persistFolderData(uriString)
                return ReloadResult(ReloadReason.UNCHANGED, imageUris.size)
            }
        }

        val images = withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, folderUri)
            if (root == null || !root.canRead()) {
                null
            } else {
                val found = mutableListOf<Uri>()
                collectImages(root, found)
                found.distinctBy { it.toString() }.sortedBy { it.toString() }
            }
        }

        if (images == null) {
            clearState()
            lastFolderUriString = uriString
            withContext(Dispatchers.IO) { repository.clearState() }
            return ReloadResult(ReloadReason.ERROR, 0)
        }

        if (images.isEmpty()) {
            clearState()
            lastFolderUriString = uriString
            withContext(Dispatchers.IO) {
                repository.replaceFolderData(
                    folderUriString = uriString,
                    imageUris = emptyList(),
                    shuffledOrderUris = emptyList(),
                    historyUris = emptyList(),
                    historyPosition = -1
                )
            }
            return ReloadResult(ReloadReason.NO_IMAGES, 0)
        }

        imageUris = images
        lastFolderUriString = uriString
        history = mutableListOf()
        historyPosition = -1
        shuffledOrder = mutableListOf()
        reshufflePreservingHistory()

        persistFolderData(uriString)

        return ReloadResult(ReloadReason.LOADED, imageUris.size)
    }

    /** Enregistre une copie de l'état courant (prise sur le fil appelant) en base, sur IO. */
    private suspend fun persistFolderData(folderUriString: String) {
        val images = imageUris
        val order = shuffledOrderUris()
        val historyList = historyUris()
        val position = historyPosition
        withContext(Dispatchers.IO) {
            repository.replaceFolderData(
                folderUriString = folderUriString,
                imageUris = images,
                shuffledOrderUris = order,
                historyUris = historyList,
                historyPosition = position
            )
        }
    }

    suspend fun persistPlaybackState() {
        val folderUriString = lastFolderUriString ?: return
        repository.persistPlayback(
            folderUriString = folderUriString,
            historyUris = historyUris(),
            historyPosition = historyPosition
        )
    }

    /** Ordre de lecture des favoris, gardé d'une ouverture à l'autre : l'ordre, ce qui a été vu, et l'image affichée. */
    data class FavoritesSnapshot(val order: List<String>, val history: List<String>, val current: String?)

    fun favoritesSnapshot() = FavoritesSnapshot(
        shuffledOrderUris().map { it.toString() }, historyUris().map { it.toString() }, currentUri()?.toString())

    /**
     * Charge la liste de favoris. Avec [saved], l'ordre et l'historique reviennent tels qu'ils étaient ; les favoris
     * ajoutés depuis se glissent à la suite dans le désordre, ceux qui n'existent plus disparaissent.
     */
    fun loadFromFavorites(uris: List<Uri>, saved: FavoritesSnapshot? = null) {
        imageUris = uris.distinctBy { it.toString() }
        lastFolderUriString = null
        val index = buildIndexMap()
        history = saved?.history.orEmpty().mapNotNull { index[it] }.distinct().toMutableList()
        historyPosition = saved?.current?.let { index[it] }?.let { history.indexOf(it) }?.takeIf { it >= 0 }
            ?: history.lastIndex
        shuffledOrder = buildShuffleOrder(history, saved?.order.orEmpty().mapNotNull { index[it] })
    }

    suspend fun removeInvalidUri(uri: Uri): Boolean {
        // Sans dossier (liste de favoris), la liste ne vit qu'en mémoire : rien à enregistrer.
        val folderUriString = lastFolderUriString
        val removedIndex = imageUris.indexOfFirst { it.toString() == uri.toString() }
        if (removedIndex < 0) return false

        val currentUriString = currentUri()?.toString()

        imageUris = imageUris.filterIndexed { index, _ -> index != removedIndex }
        if (imageUris.isEmpty()) {
            clearState()
            if (folderUriString != null) withContext(Dispatchers.IO) {
                repository.replaceFolderData(
                    folderUriString = folderUriString,
                    imageUris = emptyList(),
                    shuffledOrderUris = emptyList(),
                    historyUris = emptyList(),
                    historyPosition = -1
                )
            }
            return true
        }

        adjustAfterRemoval(removedIndex)
        restoreHistoryPosition(currentUriString)
        reshufflePreservingHistory()

        if (folderUriString != null) persistFolderData(folderUriString)

        return true
    }

    private fun collectImages(directory: DocumentFile, output: MutableList<Uri>) {
        directory.listFiles().forEach { file ->
            val name = file.name ?: return@forEach
            if (name.startsWith(".")) return@forEach
            when {
                file.isDirectory -> collectImages(file, output)
                file.isFile && isSupportedImage(file) -> output.add(file.uri)
            }
        }
    }

    private fun isSupportedImage(file: DocumentFile): Boolean {
        val mime = file.type
        if (mime != null && mime.startsWith("image/")) return true

        val name = file.name ?: return false
        val extension = name.substringAfterLast('.', "").lowercase()
        return extension in supportedExtensions
    }

    private fun applyPersistedState(
        folderUriString: String,
        persisted: MainClickerRepository.PersistedState
    ) {
        lastFolderUriString = folderUriString
        imageUris = persisted.imageUris.distinctBy { it.toString() }.sortedBy { it.toString() }

        val indexMap = buildIndexMap()
        history = persisted.historyUris
            .mapNotNull { indexMap[it.toString()] }
            .distinct()
            .toMutableList()

        historyPosition = when {
            history.isEmpty() -> -1
            persisted.historyPosition in history.indices -> persisted.historyPosition
            else -> history.lastIndex
        }

        val persistedOrder = persisted.shuffledOrderUris
            .mapNotNull { indexMap[it.toString()] }
            .distinct()

        shuffledOrder = buildShuffleOrder(history, persistedOrder)
    }

    private fun buildIndexMap(): Map<String, Int> {
        return imageUris.mapIndexed { index, uri -> uri.toString() to index }.toMap()
    }

    private fun shuffledOrderUris(): List<Uri> {
        return shuffledOrder.mapNotNull { imageUris.getOrNull(it) }
    }

    private fun historyUris(): List<Uri> {
        return history.mapNotNull { imageUris.getOrNull(it) }
    }

    private fun uriStrings(uris: List<Uri>): List<String> = uris.map { it.toString() }

    private fun adjustAfterRemoval(removedIndex: Int) {
        shuffledOrder = adjustIndexList(shuffledOrder, removedIndex)
        history = adjustIndexList(history, removedIndex)
    }

    private fun adjustIndexList(source: MutableList<Int>, removedIndex: Int): MutableList<Int> {
        val adjusted = mutableListOf<Int>()
        source.forEach { value ->
            when {
                value == removedIndex -> Unit
                value > removedIndex -> adjusted.add(value - 1)
                else -> adjusted.add(value)
            }
        }
        return adjusted
    }

    private fun restoreHistoryPosition(previousCurrentUriString: String?) {
        if (history.isEmpty()) {
            historyPosition = -1
            return
        }

        if (previousCurrentUriString != null) {
            val currentIndex = buildIndexMap()[previousCurrentUriString]
            val newPosition = currentIndex?.let { history.indexOf(it) } ?: -1
            if (newPosition >= 0) {
                historyPosition = newPosition
                return
            }
        }

        historyPosition = history.lastIndex.coerceAtLeast(0)
    }

    private fun reshufflePreservingHistory() {
        shuffledOrder = buildShuffleOrder(history, shuffledOrder)
    }

    private fun buildShuffleOrder(historyIndices: List<Int>, preferredOrder: List<Int>): MutableList<Int> {
        val used = linkedSetOf<Int>()
        val output = mutableListOf<Int>()

        historyIndices.forEach { index ->
            if (index in imageUris.indices && used.add(index)) {
                output.add(index)
            }
        }

        preferredOrder.forEach { index ->
            if (index in imageUris.indices && used.add(index)) {
                output.add(index)
            }
        }

        val missing = imageUris.indices.filter { it !in used }.toMutableList()
        fisherYatesShuffle(missing)
        output.addAll(missing)
        return output
    }

    private fun fisherYatesShuffle(list: MutableList<Int>) {
        for (i in list.lastIndex downTo 1) {
            val swapIndex = secureRandom.nextInt(i + 1)
            if (swapIndex != i) {
                val tmp = list[i]
                list[i] = list[swapIndex]
                list[swapIndex] = tmp
            }
        }
    }

    private fun clearState() {
        imageUris = emptyList()
        shuffledOrder = mutableListOf()
        history = mutableListOf()
        historyPosition = -1
        lastFolderUriString = null
    }
}
