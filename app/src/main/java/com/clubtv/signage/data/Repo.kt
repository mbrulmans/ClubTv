package com.clubtv.signage.data

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.clubtv.signage.Config
import com.clubtv.signage.Prefs
import com.clubtv.signage.album.AlbumCache
import com.clubtv.signage.ui.Images
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException

/**
 * Holds what the screens show and keeps it fresh in the background (SPEC 5.1 "Content refresh"):
 * sheets re-read every 5 minutes, albums checked every 30 minutes. Last known content is kept on the TV,
 * so the screens keep working when the internet is down.
 */
object Repo {

    private const val TAG = "Repo"
    private const val SHEETS_EVERY_MS = 5 * 60 * 1000L
    private const val ALBUMS_EVERY_MS = 30 * 60 * 1000L

    private val _config = MutableStateFlow<Config?>(null)
    val config: StateFlow<Config?> = _config

    val prices = MutableStateFlow<List<PriceCategory>>(emptyList())
    val announcements = MutableStateFlow<List<Announcement>>(emptyList())
    val photos = MutableStateFlow<List<PhotoRef>>(emptyList())
    val sponsors = MutableStateFlow<List<ImageBitmap>>(emptyList())

    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        _config.value = Prefs(app).load()
        scope.launch { run(app) }
    }

    /** Settings were saved: reload them and refresh everything now. */
    fun reload(context: Context) {
        _config.value = Prefs(context.applicationContext).load()
        wake.trySend(Unit)
    }

    private suspend fun run(context: Context) {
        val files = context.filesDir
        val sheetDir = File(files, "sheets").apply { mkdirs() }
        loadCached(files, sheetDir)
        var lastAlbums = 0L
        var forced = true
        while (true) {
            val config = _config.value ?: Prefs(context).load()
            refreshSheets(config, sheetDir)
            val now = System.currentTimeMillis()
            if (forced || now - lastAlbums >= ALBUMS_EVERY_MS) {
                syncAlbums(config, files)
                lastAlbums = now
            }
            forced = withTimeoutOrNull(SHEETS_EVERY_MS) { wake.receive() } != null
        }
    }

    private fun loadCached(files: File, sheetDir: File) {
        val config = _config.value ?: return
        File(sheetDir, "prices.csv").takeIf { it.isFile }?.let { prices.value = Sheets.parsePrices(it.readText()) }
        announcements.value = mergeAnnouncements(config.announcementsSheets.map { cachedSheet(sheetDir, it) })
        publishPhotos(config, files)
        publishSponsors(config, files)
    }

    private fun refreshSheets(config: Config, sheetDir: File) {
        fetchSheet(config.pricesSheet, File(sheetDir, "prices.csv"))?.let { prices.value = Sheets.parsePrices(it) }
        // Several people can each keep their own sheet (SPEC 4.6); a sheet that cannot be read keeps its last copy.
        // Re-filter even without news, so an announcement disappears the day after it ends.
        val csvs = config.announcementsSheets.map { id -> fetchSheet(id, cachedFile(sheetDir, id)) ?: cachedSheet(sheetDir, id) }
        announcements.value = mergeAnnouncements(csvs)
        val kept = config.announcementsSheets.map { cachedFile(sheetDir, it).name }.toSet()
        sheetDir.listFiles()?.forEach { if (it.name.startsWith("announcements") && it.name !in kept) it.delete() }
    }

    private fun cachedFile(sheetDir: File, id: String) = File(sheetDir, "announcements-$id.csv")

    private fun cachedSheet(sheetDir: File, id: String): String? = cachedFile(sheetDir, id).takeIf { it.isFile }?.readText()

    private fun mergeAnnouncements(csvs: List<String?>): List<Announcement> =
        csvs.filterNotNull().flatMap { Sheets.parseAnnouncements(it) }.sortedBy { it.start }

    private fun fetchSheet(id: String, cache: File): String? {
        if (id.isBlank()) return null
        return try {
            Sheets.fetch(id).also { cache.writeText(it) }
        } catch (e: IOException) {
            Log.w(TAG, "sheet $id not read", e)
            null
        }
    }

    private fun syncAlbums(config: Config, files: File) {
        val eventsRoot = File(files, "events")
        for (id in config.eventAlbums) {
            try {
                AlbumCache(eventsRoot, id, 1280, 720).sync()
            } catch (e: IOException) {
                Log.w(TAG, "album $id not synced", e)
            }
        }
        eventsRoot.listFiles()?.forEach { if (it.name !in config.eventAlbums) it.deleteRecursively() }
        publishPhotos(config, files)

        val sponsorsRoot = File(files, "sponsors")
        if (config.sponsorsAlbum.isNotBlank()) {
            try {
                AlbumCache(sponsorsRoot, config.sponsorsAlbum, 400, 400).sync()
            } catch (e: IOException) {
                Log.w(TAG, "sponsors album not synced", e)
            }
        }
        sponsorsRoot.listFiles()?.forEach { if (it.name != config.sponsorsAlbum) it.deleteRecursively() }
        publishSponsors(config, files)
    }

    private fun publishPhotos(config: Config, files: File) {
        val root = File(files, "events")
        photos.value = config.eventAlbums.flatMap { id ->
            val album = AlbumCache(root, id, 1280, 720)
            val title = album.title()
            album.files().map { PhotoRef(it, title) }
        }
    }

    private fun publishSponsors(config: Config, files: File) {
        if (config.sponsorsAlbum.isBlank()) {
            sponsors.value = emptyList()
            return
        }
        val album = AlbumCache(File(files, "sponsors"), config.sponsorsAlbum, 400, 400)
        sponsors.value = album.files().mapNotNull { file ->
            Images.decode(file, 400, 400)?.let { Images.trimWhite(it).asImageBitmap() }
        }
    }
}
