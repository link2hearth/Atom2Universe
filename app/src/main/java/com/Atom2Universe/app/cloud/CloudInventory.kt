package com.Atom2Universe.app.cloud

import android.content.Context
import android.util.Log
import com.Atom2Universe.app.R
import com.Atom2Universe.app.cloud.projects.CloudModule
import com.Atom2Universe.app.cloud.projects.CloudProject
import com.Atom2Universe.app.cloud.projects.CloudProjectSync
import com.Atom2Universe.app.music.sync.DeviceIdentity
import com.Atom2Universe.app.music.sync.DriveFileInfo
import com.Atom2Universe.app.music.sync.GoogleDriveAppDataClient
import com.Atom2Universe.app.music.sync.GoogleSignInManager
import com.Atom2Universe.app.notes.sync.NotesSyncManager
import com.Atom2Universe.app.music.sync.model.ListenEventsSyncFile
import com.Atom2Universe.app.stats.sync.StatsSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ce que l'application occupe dans le dossier applicatif Drive, domaine par domaine.
 *
 * Le classement se fait sur le NOM du fichier, parce que c'est la seule chose que
 * Drive nous donne sans télécharger le contenu. Chaque module publie des noms fixes
 * (`games_state.json`, `notes_sync.json`…) ou un préfixe (`a2u_events_`, `usage_sessions_`), donc
 * la correspondance est exacte, pas devinée.
 *
 * Un fichier qu'aucune règle ne reconnaît tombe dans [CloudCategory.UNKNOWN] plutôt
 * que d'être rangé au hasard : mieux vaut une ligne « non reconnu » visible qu'une
 * taille silencieusement attribuée au mauvais domaine.
 */
object CloudInventory {

    private const val TAG = "CloudInventory"

    /** Ancien système de deltas, remplacé par les journaux par appareil. */
    private const val LEGACY_DELTA_PREFIX = "playcounts_device_"

    /**
     * Images d'artistes, un fichier binaire par artiste favori. Plus synchronisées :
     * trop lourdes pour ce qu'elles apportent. Chaque appareil garde les siennes.
     */
    private const val LEGACY_ARTIST_IMAGE_PREFIX = "artist_img_"

    /** L'ancien fichier commun des statistiques, remplacé par un fichier par appareil. */
    private const val LEGACY_STATS_FILE = "usage_sessions.json"

    /** Fichiers de synchronisation musicale, hors journaux et images. */
    private val MUSIC_SYNC_FILES = setOf(
        "sync_manifest.json",
        "favorites.json",
        "lyrics.json",
        "eq_presets.json",
        "playlists_sync.json",
        "album_favorites_sync.json",
        "artist_favorites_sync.json"
    )

    /**
     * L'ancienne sauvegarde complète de l'« appareil principal ». Retirée : la sync
     * transporte déjà tout ce qui comptait. Ces fichiers ne sont plus lus ni écrits.
     */
    private val LEGACY_BACKUP_FILES = setOf(
        "backup_manifest.json",
        "playcounts.json",
        "listen_events.json",
        "album_favorites.json",
        // Index des images d'artistes : parti avec elles.
        "artist_customizations.json",
        "playlists.json",
        "preferences.json",
        "artist_images_index.json"
    )

    /**
     * Les domaines affichés à l'écran. L'ordre de la déclaration est l'ordre
     * d'affichage : le plus gros et le plus parlant d'abord, le résiduel à la fin.
     */
    enum class CloudCategory(
        val labelRes: Int,
        val descRes: Int,
        /** Ce que l'on perd en supprimant ce domaine. Null = suppression interdite. */
        val deleteWarningRes: Int?,
        /**
         * Faut-il taper le mot de confirmation ?
         *
         * Réservé à ce qui se perd vraiment. Exiger le mot pour des fichiers
         * que plus rien ne lit userait le garde-fou jusqu'à ce qu'on le tape
         * sans lire — c'est le contraire du but.
         */
        val requiresTypedConfirm: Boolean = true,
        /** Couleur de la pastille et du segment de barre. */
        val colorRes: Int
    ) {
        LISTENS(
            R.string.cloud_cat_listens,
            R.string.cloud_cat_listens_desc,
            R.string.cloud_cat_listens_warning,
            colorRes = R.color.cloud_cat_listens_color
        ),
        MUSIC(
            R.string.cloud_cat_music,
            R.string.cloud_cat_music_desc,
            R.string.cloud_cat_music_warning,
            colorRes = R.color.cloud_cat_music_color
        ),
        GAMES(
            R.string.cloud_cat_games,
            R.string.cloud_cat_games_desc,
            R.string.cloud_cat_games_warning,
            colorRes = R.color.cloud_cat_games_color
        ),
        READING(
            R.string.cloud_cat_reading,
            R.string.cloud_cat_reading_desc,
            R.string.cloud_cat_reading_warning,
            colorRes = R.color.cloud_cat_reading_color
        ),
        PIXELART(
            R.string.cloud_cat_pixelart,
            R.string.cloud_cat_pixelart_desc,
            R.string.cloud_cat_pixelart_warning,
            colorRes = R.color.cloud_cat_pixelart_color
        ),
        ZOOM(
            R.string.cloud_cat_zoom,
            R.string.cloud_cat_zoom_desc,
            R.string.cloud_cat_zoom_warning,
            colorRes = R.color.cloud_cat_zoom_color
        ),
        CANVAS(
            R.string.cloud_cat_canvas,
            R.string.cloud_cat_canvas_desc,
            R.string.cloud_cat_canvas_warning,
            colorRes = R.color.cloud_cat_canvas_color
        ),
        NOTES(
            R.string.cloud_cat_notes,
            R.string.cloud_cat_notes_desc,
            R.string.cloud_cat_notes_warning,
            colorRes = R.color.cloud_cat_notes_color
        ),
        STATS(
            R.string.cloud_cat_stats,
            R.string.cloud_cat_stats_desc,
            R.string.cloud_cat_stats_warning,
            colorRes = R.color.cloud_cat_stats_color
        ),
        OBSOLETE(
            R.string.cloud_cat_obsolete,
            R.string.cloud_cat_obsolete_desc,
            R.string.cloud_cat_obsolete_warning,
            requiresTypedConfirm = false,
            colorRes = R.color.cloud_cat_obsolete_color
        ),
        UNKNOWN(
            R.string.cloud_cat_unknown,
            R.string.cloud_cat_unknown_desc,
            null,
            colorRes = R.color.cloud_cat_unknown_color
        )
    }

    /** Le poids d'un domaine, et les fichiers qui le composent. */
    data class CategoryUsage(
        val category: CloudCategory,
        val files: List<DriveFileInfo>
    ) {
        val fileCount: Int get() = files.size
        val bytes: Long get() = files.sumOf { it.size }
        val ids: List<String> get() = files.map { it.id }
    }

    /**
     * Le journal d'écoutes d'un appareil.
     *
     * Celui de l'appareil courant est reconnaissable : c'est le seul que cette
     * installation réécrit. Les autres appartiennent à des appareils dont on ne
     * sait rien d'autre que la date de leur dernière publication — c'est ce qui
     * permet de repérer une tablette qu'on n'utilise plus.
     */
    data class DeviceJournal(
        val file: DriveFileInfo,
        val deviceId: String,
        val isThisDevice: Boolean
    )

    /** L'inventaire complet, prêt à afficher. */
    data class Report(
        val categories: List<CategoryUsage>,
        val journals: List<DeviceJournal>,
        /** Les projets créatifs, un par fichier, le plus récent d'abord. */
        val projects: List<CloudProject>
    ) {
        val totalBytes: Long get() = categories.sumOf { it.bytes }
        val fileCount: Int get() = categories.sumOf { it.fileCount }

        fun usageOf(category: CloudCategory): CategoryUsage? =
            categories.firstOrNull { it.category == category }
    }

    /**
     * Interroge Drive et range tout.
     *
     * @return l'inventaire, ou null si l'on n'est pas connecté ou si Drive répond mal.
     */
    suspend fun load(context: Context): Report? = withContext(Dispatchers.IO) {
        val account = GoogleSignInManager(context).getSignedInAccount() ?: return@withContext null
        val client = GoogleDriveAppDataClient(context, account)
        // Une panne n'est pas un cloud vide : l'écran le dit au lieu d'afficher « rien là-haut ».
        val files = client.listFileDetailsChecked() ?: return@withContext null

        val selfDeviceId = DeviceIdentity.getDeviceId(context)

        val grouped = files.groupBy { categorize(it.name) }
        val categories = CloudCategory.entries
            .mapNotNull { cat ->
                val inCat = grouped[cat].orEmpty()
                if (inCat.isEmpty()) null else CategoryUsage(cat, inCat)
            }

        val journals = files
            .filter { it.name.startsWith(ListenEventsSyncFile.FILE_PREFIX) }
            .map { file ->
                val deviceId = file.name
                    .removePrefix(ListenEventsSyncFile.FILE_PREFIX)
                    .removeSuffix(".json")
                DeviceJournal(
                    file = file,
                    deviceId = deviceId,
                    isThisDevice = deviceId == selfDeviceId
                )
            }
            .sortedByDescending { it.file.modifiedTime }

        val projects = files
            .mapNotNull { CloudProjectSync.projectOf(it) }
            .sortedByDescending { it.driveModified }

        Log.d(TAG, "Inventory: ${files.size} file(s) in ${categories.size} category(ies)")
        Report(categories, journals, projects)
    }

    /**
     * Supprime les fichiers passés et renvoie combien l'ont réellement été.
     */
    private suspend fun deleteByIds(context: Context, ids: List<String>): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext 0
        val account = GoogleSignInManager(context).getSignedInAccount() ?: return@withContext 0
        GoogleDriveAppDataClient(context, account).deleteByIds(ids)
    }

    /**
     * Supprime des fichiers connus par leur descripteur. Pour les projets créatifs, ceux de cet
     * appareil oublient en plus qu'ils étaient sur le cloud : sans cela leur pastille mentirait,
     * et ils ne sauraient pas qu'il faut les republier.
     */
    suspend fun delete(context: Context, files: List<DriveFileInfo>): Int {
        val deleted = deleteByIds(context, files.map { it.id })
        if (deleted > 0) CloudProjectSync.forgetFiles(context, files)
        return deleted
    }

    /**
     * À quel domaine appartient ce nom de fichier.
     *
     * Les préfixes passent avant les noms exacts : un nom exact ne doit jamais
     * capturer un fichier qu'un préfixe range ailleurs.
     */
    fun categorize(name: String): CloudCategory = when {
        name.startsWith(ListenEventsSyncFile.FILE_PREFIX) -> CloudCategory.LISTENS
        name.startsWith(LEGACY_DELTA_PREFIX) -> CloudCategory.OBSOLETE
        name.startsWith(LEGACY_ARTIST_IMAGE_PREFIX) -> CloudCategory.OBSOLETE
        name.startsWith(StatsSyncManager.FILE_PREFIX) -> CloudCategory.STATS
        name == "games_state.json" -> CloudCategory.GAMES
        // Sauvegarde de Ma Ferme, jeu retiré de l'appli : à nettoyer sur Drive.
        name == "farm_state.json" -> CloudCategory.OBSOLETE
        name == "reading_progress.json" -> CloudCategory.READING
        name == NotesSyncManager.SYNC_FILE -> CloudCategory.NOTES
        name == LEGACY_STATS_FILE -> CloudCategory.OBSOLETE
        name in LEGACY_BACKUP_FILES -> CloudCategory.OBSOLETE
        name in MUSIC_SYNC_FILES -> CloudCategory.MUSIC
        else -> categorizeProject(name)
    }

    /** Un projet créatif se reconnaît à son préfixe de module ; tout autre nom reste non reconnu. */
    private fun categorizeProject(name: String): CloudCategory = when (CloudModule.ofFile(name)) {
        CloudModule.PIXEL_ART -> CloudCategory.PIXELART
        CloudModule.ZOOM -> CloudCategory.ZOOM
        CloudModule.CANVAS -> CloudCategory.CANVAS
        null -> CloudCategory.UNKNOWN
    }

    /**
     * Taille lisible. On reste sur des multiples de 1024 et une seule décimale :
     * l'écran sert à repérer un domaine qui gonfle, pas à compter les octets.
     */
    fun formatSize(context: Context, bytes: Long): String = when {
        bytes < 1024 -> context.getString(R.string.cloud_size_bytes, bytes)
        bytes < 1024 * 1024 -> context.getString(R.string.cloud_size_kb, bytes / 1024.0)
        else -> context.getString(R.string.cloud_size_mb, bytes / (1024.0 * 1024.0))
    }
}
