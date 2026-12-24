package com.clubtv.signage

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.clubtv.signage.data.Repo
import com.clubtv.signage.data.RepoState
import com.clubtv.signage.update.Updater
import com.clubtv.signage.data.MatchSync
import com.clubtv.signage.ui.AnnouncementsSection
import com.clubtv.signage.ui.Club
import com.clubtv.signage.ui.DesignCanvas
import com.clubtv.signage.ui.MealsSection
import com.clubtv.signage.ui.Fonts
import com.clubtv.signage.ui.Framed
import com.clubtv.signage.ui.MatchesSection
import com.clubtv.signage.ui.PhotoCursor
import com.clubtv.signage.ui.PhotosSection
import com.clubtv.signage.ui.PricesSection
import com.clubtv.signage.ui.SponsorsSection
import com.clubtv.signage.ui.Ticker
import com.clubtv.signage.ui.WaitingScreen
import com.clubtv.signage.ui.dateRange
import com.clubtv.signage.ui.dateText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The signage screen: rotates through the sections chosen for this TV (SPEC 5.1).
 * Remote: hold OK to open the settings (SPEC 7); left / right jump to the previous / next section.
 */
class MainActivity : ComponentActivity() {

    private val nav = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    private var settingsOpened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        Fonts.init(this)
        Repo.start(this)
        Updater.start(this)
        window.setBackgroundDrawable(ColorDrawable(Club.Background.toArgb()))
        setContent { DesignCanvas { SignageApp(nav) } }
        // First launch (SPEC 11): nothing works before the central sources sheet is entered.
        if (savedInstanceState == null && Prefs(this).load().sourcesSheet.isBlank()) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    if (event.repeatCount == 0) settingsOpened = false
                    if (!settingsOpened && (event.isLongPress || event.eventTime - event.downTime >= LONG_PRESS_MS)) {
                        settingsOpened = true
                        startActivity(Intent(this, SettingsActivity::class.java))
                    }
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    nav.tryEmit(if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1)
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private companion object {
        const val LONG_PRESS_MS = 800L
    }
}

private const val SPONSOR_CORNER_MS = 8_000L
/**
 * Matches older than this show the date of their data: hockey.be could not be read. Reads pause at night, so a normal
 * gap can reach about 12 h (MatchRefresh).
 */
private const val STALE_HOURS = 16L

@Composable
private fun SignageApp(nav: SharedFlow<Int>) {
    val config by Repo.config.collectAsState()
    val prices by Repo.prices.collectAsState()
    val announcements by Repo.announcements.collectAsState()
    val meals by Repo.meals.collectAsState()
    val photos by Repo.photos.collectAsState()
    val sponsors by Repo.sponsors.collectAsState()
    val state by Repo.state.collectAsState()
    val loaded by Repo.loaded.collectAsState()
    val allMatches by MatchSync.matches.collectAsState()
    val matchesUpdated by MatchSync.updated.collectAsState()

    val cfg = config ?: run {
        WaitingScreen("Démarrage…")
        return
    }
    if (state == RepoState.NOT_CONFIGURED) {
        WaitingScreen("Maintenez OK pour indiquer la feuille centrale des sources")
        return
    }
    val today = LocalDate.now()
    val days = cfg.matchDays
    // A match without a score is in the schedule (from today, today's matches until their score is in); with a score,
    // in the results (SPEC 4.5). A past match never scored (cancelled, score not entered) is in neither.
    // Sorting: schedule soonest first; results newest first, also within a day (latest match on top).
    val schedule = remember(allMatches, days, today) {
        allMatches.filter { it.homeScore == null && it.at.toLocalDate() >= today && it.at.toLocalDate() < today.plusDays(days.toLong()) }
            .sortedBy { it.at }
    }
    val results = remember(allMatches, days, today) {
        allMatches.filter { it.homeScore != null && it.at.toLocalDate() > today.minusDays(days.toLong()) && it.at.toLocalDate() <= today }
            .sortedByDescending { it.at }
    }
    // The matches shown can be old when hockey.be cannot be read (SPEC 4.5): then say since when.
    val stale = matchesUpdated?.takeIf { it.isBefore(LocalDateTime.now().minusHours(STALE_HOURS)) }
        ?.let { " · données du " + it.format(DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.FRENCH)) }.orEmpty()

    val available = Section.entries.filter { it in cfg.sections }.filter { section ->
        when (section) {
            Section.PRICES -> prices.isNotEmpty()
            Section.MEALS -> meals.isNotEmpty()
            Section.MATCHES -> schedule.isNotEmpty()
            Section.RESULTS -> results.isNotEmpty()
            Section.ANNOUNCEMENTS -> announcements.isNotEmpty()
            Section.PHOTOS -> photos.isNotEmpty()
            Section.SPONSORS -> sponsors.isNotEmpty()
        }
    }
    val availableNow by rememberUpdatedState(available)

    var current by remember { mutableStateOf<Section?>(null) }
    var token by remember { mutableIntStateOf(0) }
    val advance: (Int) -> Unit = { step ->
        val list = availableNow
        if (list.isEmpty()) {
            current = null
        } else {
            val i = list.indexOf(current)
            current = list[if (i < 0) 0 else Math.floorMod(i + step, list.size)]
        }
        token++
    }
    LaunchedEffect(Unit) { nav.collect { advance(it) } }
    LaunchedEffect(available) {
        if (current == null || current !in available) advance(0)
    }

    // Sponsor logo in the top-right corner, changing every 8 s across all sections (SPEC 4.4).
    var sponsorIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SPONSOR_CORNER_MS)
            sponsorIndex++
        }
    }
    val sponsor = if (cfg.sponsorsCorner && sponsors.isNotEmpty()) sponsors[sponsorIndex % sponsors.size] else null

    // Bottom scrolling line (content still open, Q20): announcements, or results on the announcements screen.
    // Announcements carry no label: they are not always events to come (a promotion, a message).
    val upcoming = announcements.takeIf { it.isNotEmpty() }
        ?.let { list -> Ticker(null, list.map { "${it.title} · ${it.dateText(today)}" }) }
    val latest = results.takeIf { it.isNotEmpty() }?.let { list ->
        Ticker("Résultats", list.take(8).map { "${it.division} · ${it.home.name} ${it.homeScore}–${it.awayScore} ${it.away.name}" })
    }

    val cursor = remember { PhotoCursor() }
    val section = current ?: run {
        WaitingScreen(
            when {
                state == RepoState.NOT_CONFIGURED -> "Maintenez OK pour indiquer la feuille centrale des sources"
                state == RepoState.SOURCES_UNREADABLE -> "Feuille centrale des sources illisible · maintenez OK pour la vérifier"
                // Everything was read, yet none of the checked screens has content (e.g. only "Au menu" checked and no
                // meal today): say so, rather than "loading" forever.
                state == RepoState.READY && loaded -> "Rien à afficher pour les écrans cochés · maintenez OK pour les réglages"
                else -> "Chargement du contenu…"
            },
        )
        return
    }
    key(token) {
        val onDone = { advance(1) }
        when (section) {
            Section.PHOTOS -> PhotosSection(photos, cursor, cfg.millis(Section.PHOTOS), sponsor, schedule.nextTicker() ?: upcoming, onDone)
            Section.PRICES -> Framed("Prix du bar", "Hockey Namur · Club-house", sponsor, upcoming ?: latest) {
                PricesSection(prices, cfg.millis(Section.PRICES), onDone)
            }
            Section.MEALS -> Framed("Au menu", "Disponible aujourd’hui au club-house", sponsor, upcoming ?: latest) {
                MealsSection(meals, stepMs = cfg.millis(Section.MEALS), onDone = onDone)
            }
            Section.MATCHES -> Framed(
                "Prochains matchs",
                dateRange(today, today.plusDays(days - 1L)) + " · $days jours" + stale,
                sponsor,
                upcoming ?: latest,
            ) { MatchesSection(schedule, results = false, rows = cfg.matchRows, pageMs = cfg.millis(Section.MATCHES), onDone = onDone) }
            Section.RESULTS -> Framed(
                "Résultats",
                dateRange(today.minusDays(days - 1L), today) + " · $days derniers jours" + stale,
                sponsor,
                upcoming ?: latest,
            ) { MatchesSection(results, results = true, rows = cfg.matchRows, pageMs = cfg.millis(Section.RESULTS), onDone = onDone) }
            Section.ANNOUNCEMENTS -> Framed("Annonces", "La vie du club · à ne pas manquer", sponsor, latest ?: upcoming) {
                AnnouncementsSection(announcements, cfg.millis(Section.ANNOUNCEMENTS), onDone)
            }
            Section.SPONSORS -> Framed("Nos partenaires", "Merci pour votre soutien", null, upcoming ?: latest) {
                SponsorsSection(sponsors, cfg.millis(Section.SPONSORS), onDone)
            }
        }
    }
}

/** The next matches as a scrolling line, shown over the photos. */
private fun List<com.clubtv.signage.data.Match>.nextTicker(): Ticker? = takeIf { it.isNotEmpty() }?.let { list ->
    val fmt = java.time.format.DateTimeFormatter.ofPattern("EEEE HH:mm", java.util.Locale.FRENCH)
    Ticker("Prochains matchs", list.take(8).map { "${it.division} · ${it.at.format(fmt)} · ${it.home.name} – ${it.away.name} · ${it.field}" })
}
