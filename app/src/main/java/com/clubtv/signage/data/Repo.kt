package com.clubtv.signage.data

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.clubtv.signage.Config
import com.clubtv.signage.Prefs
import com.clubtv.signage.album.AlbumCache
import com.clubtv.signage.album.AlbumId
import com.clubtv.signage.album.MealPhotos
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

/** Where the content stands, for the waiting screen. */
enum class RepoState { STARTING, NOT_CONFIGURED, SOURCES_UNREADABLE, READY }

/**
 * Holds what the screens show and keeps it fresh in the background (SPEC 5.1 "Content refresh", 7.1):
 * the central sources sheet and the sheets it lists are re-read every 5 minutes, albums checked every 30 minutes,
 * and at once when the central sheet adds or removes an album. Last known content is kept on the TV, so the screens
 * keep working when the internet is down.
 */
object Repo {

    private const val TAG = "Repo"
    private const val SHEETS_EVERY_MS = 5 * 60 * 1000L
    private const val ALBUMS_EVERY_MS = 30 * 60 * 1000L
    private const val EVENT_W = 1280
    private const val EVENT_H = 720
    private const val LOGO_SIZE = 400

    private val _config = MutableStateFlow<Config?>(null)
    val config: StateFlow<Config?> = _config

    val state = MutableStateFlow(RepoState.STARTING)
    /** True once every source has been read at least once (or loaded from the TV's copy): an empty screen list is real. */
    val loaded = MutableStateFlow(false)
    val prices = MutableStateFlow<List<PriceCategory>>(emptyList())
    val announcements = MutableStateFlow<List<Announcement>>(emptyList())
    /** Meals available today, with their photo once downloaded (SPEC 4.7). */
    val meals = MutableStateFlow<List<Meal>>(emptyList())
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
        MatchSync.start(app, scope) { _config.value }
    }

    /** Settings were saved: reload them and refresh everything now. */
    fun reload(context: Context) {
        _config.value = Prefs(context.applicationContext).load()
        wake.trySend(Unit)
        MatchSync.settingsChanged()
    }

    private suspend fun run(context: Context) {
        val files = context.filesDir
        val sheetDir = File(files, "sheets").apply { mkdirs() }
        loadCached(files, sheetDir)
        var lastAlbums = 0L
        var lastAlbumSet: List<String?> = emptyList()
        var forced = true
        while (true) {
            val config = _config.value ?: Prefs(context).load()
            val sources = readSources(config, sheetDir)
            if (sources != null) {
                refreshSheets(sources, sheetDir, files)
                val albumSet = sources.photos + sources.sponsors
                val now = System.currentTimeMillis()
                if (forced || albumSet != lastAlbumSet || now - lastAlbums >= ALBUMS_EVERY_MS) {
                    syncAlbums(sources, files)
                    lastAlbums = now
                    lastAlbumSet = albumSet
                }
                loaded.value = true
            }
            forced = withTimeoutOrNull(SHEETS_EVERY_MS) { wake.receive() } != null
        }
    }

    // ------------------------------------------------------------ central sources sheet

    private fun sourcesFile(sheetDir: File, id: String) = File(sheetDir, "sources-$id.csv")

    /** The central sheet, freshly read or its last copy; null (and the state says why) when there is none. */
    private fun readSources(config: Config, sheetDir: File): Sources? {
        val id = config.sourcesSheet
        if (id.isBlank()) {
            state.value = RepoState.NOT_CONFIGURED
            return null
        }
        val cache = sourcesFile(sheetDir, id)
        val csv = fetchSheet(id, cache) ?: cache.takeIf { it.isFile }?.readText()
        sheetDir.listFiles()?.forEach { if (it.name.startsWith("sources-") && it.name != cache.name) it.delete() }
        if (csv == null) {
            state.value = RepoState.SOURCES_UNREADABLE
            return null
        }
        state.value = RepoState.READY
        return Sources.parse(csv)
    }

    private fun loadCached(files: File, sheetDir: File) {
        val config = _config.value ?: return
        if (config.sourcesSheet.isBlank()) return
        val sources = sourcesFile(sheetDir, config.sourcesSheet).takeIf { it.isFile }?.readText()?.let(Sources::parse) ?: return
        state.value = RepoState.READY
        sources.prices?.let { cachedSheet(sheetDir, "prices", it) }?.let { prices.value = Sheets.parsePrices(it) }
        announcements.value = mergeAnnouncements(sources.announcements.map { cachedSheet(sheetDir, "announcements", it) })
        meals.value = withPhotos(mergeMeals(sources.meals.map { cachedSheet(sheetDir, "meals", it) }), files)
        publishPhotos(sources, files)
        publishSponsors(sources, files)
        loaded.value = true
    }

    // ------------------------------------------------------------ content sheets

    private fun sheetFile(sheetDir: File, kind: String, id: String) = File(sheetDir, "$kind-$id.csv")

    private fun cachedSheet(sheetDir: File, kind: String, id: String): String? =
        sheetFile(sheetDir, kind, id).takeIf { it.isFile }?.readText()

    private fun refreshSheets(sources: Sources, sheetDir: File, files: File) {
        val pricesId = sources.prices
        prices.value = pricesId
            ?.let { fetchSheet(it, sheetFile(sheetDir, "prices", it)) ?: cachedSheet(sheetDir, "prices", it) }
            ?.let { Sheets.parsePrices(it) }
            .orEmpty()
        // Several people can each keep their own sheet (SPEC 4.6); a sheet that cannot be read keeps its last copy.
        // Re-filter even without news, so an announcement disappears the day after it ends.
        val csvs = sources.announcements.map { id ->
            fetchSheet(id, sheetFile(sheetDir, "announcements", id)) ?: cachedSheet(sheetDir, "announcements", id)
        }
        announcements.value = mergeAnnouncements(csvs)
        // Meals (SPEC 4.7): several sheets merged, like the announcements; filtered on today's date at every pass.
        val mealCsvs = sources.meals.map { id ->
            fetchSheet(id, sheetFile(sheetDir, "meals", id)) ?: cachedSheet(sheetDir, "meals", id)
        }
        val today = mergeMeals(mealCsvs)
        MealPhotos(File(files, "meals")).sync(today.mapNotNull { it.photoLink }.filter { MealPhotos.normalize(it) != null })
        meals.value = withPhotos(today, files)

        val kept = (listOfNotNull(pricesId?.let { sheetFile(sheetDir, "prices", it) }) +
            sources.announcements.map { sheetFile(sheetDir, "announcements", it) } +
            sources.meals.map { sheetFile(sheetDir, "meals", it) }).map { it.name }.toSet()
        sheetDir.listFiles()?.forEach { if (!it.name.startsWith("sources-") && it.name !in kept) it.delete() }
    }

    private fun mergeAnnouncements(csvs: List<String?>): List<Announcement> =
        csvs.filterNotNull().flatMap { Sheets.parseAnnouncements(it) }.sortedBy { it.start }

    private fun mergeMeals(csvs: List<String?>): List<Meal> = csvs.filterNotNull().flatMap { Sheets.parseMeals(it) }

    /** Each meal with its photo file when it is on the TV. */
    private fun withPhotos(list: List<Meal>, files: File): List<Meal> {
        val store = MealPhotos(File(files, "meals"))
        return list.map { meal -> meal.copy(photo = meal.photoLink?.let(store::file)) }
    }

    private fun fetchSheet(id: String, cache: File): String? = try {
        Sheets.fetch(id).also { cache.writeText(it) }
    } catch (e: IOException) {
        Log.w(TAG, "sheet $id not read", e)
        null
    }

    // ------------------------------------------------------------ albums

    private fun syncAlbums(sources: Sources, files: File) {
        val eventsRoot = File(files, "events")
        for (link in sources.photos) {
            try {
                AlbumCache(eventsRoot, link, EVENT_W, EVENT_H).sync()
            } catch (e: IOException) {
                Log.w(TAG, "album $link not synced", e)
            }
        }
        val eventFolders = sources.photos.map(AlbumId::folderName).toSet()
        eventsRoot.listFiles()?.forEach { if (it.name !in eventFolders) it.deleteRecursively() }
        publishPhotos(sources, files)

        val sponsorsRoot = File(files, "sponsors")
        sources.sponsors?.let { link ->
            try {
                AlbumCache(sponsorsRoot, link, LOGO_SIZE, LOGO_SIZE).sync()
            } catch (e: IOException) {
                Log.w(TAG, "sponsors album not synced", e)
            }
        }
        val sponsorFolder = sources.sponsors?.let(AlbumId::folderName)
        sponsorsRoot.listFiles()?.forEach { if (it.name != sponsorFolder) it.deleteRecursively() }
        publishSponsors(sources, files)
    }

    private fun publishPhotos(sources: Sources, files: File) {
        val root = File(files, "events")
        photos.value = sources.photos.flatMap { link ->
            val album = AlbumCache(root, link, EVENT_W, EVENT_H)
            val title = album.title()
            album.files().map { PhotoRef(it, title) }
        }
    }

    private fun publishSponsors(sources: Sources, files: File) {
        val link = sources.sponsors ?: run {
            sponsors.value = emptyList()
            return
        }
        val album = AlbumCache(File(files, "sponsors"), link, LOGO_SIZE, LOGO_SIZE)
        sponsors.value = album.files().mapNotNull { file ->
            Images.decode(file, LOGO_SIZE, LOGO_SIZE)?.let { Images.trimWhite(it).asImageBitmap() }
        }
    }
}
