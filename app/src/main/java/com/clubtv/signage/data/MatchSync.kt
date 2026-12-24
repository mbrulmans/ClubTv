package com.clubtv.signage.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.clubtv.signage.Config
import com.clubtv.signage.net.Http
import com.clubtv.signage.ui.Club
import com.clubtv.signage.ui.Images
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Keeps the club's matches and results from hockey.be (SPEC 4.5), outdoor and indoor.
 *
 * Each season is read for the days the screens can show (the last N days to the next N days, N = the match window), at
 * the times [MatchRefresh] chooses. The last answer of each season is kept on the TV, so the screens keep their matches
 * when hockey.be or the internet is down, and a restart does not read again. Club logos are downloaded once.
 * Whether a match goes to the schedule or the results is decided when showing it: no score yet = schedule.
 */
object MatchSync {

    private const val TAG = "MatchSync"
    /** Logos are kept at about their original size (≈ 200 px); the screen shrinks them to the exact size it needs. */
    private const val LOGO_PX = 256
    private const val MAX_LOGO_BYTES = 512 * 1024
    private val LONGEST_WAIT: Duration = Duration.ofHours(6)
    private val SHORTEST_WAIT: Duration = Duration.ofMinutes(1)

    private val _matches = MutableStateFlow<List<Match>>(emptyList())
    /** The club's matches of the window, both seasons, played or not, in no particular order. */
    val matches: StateFlow<List<Match>> = _matches

    private val _updated = MutableStateFlow<LocalDateTime?>(null)
    /** When the matches were last read (the older of the two seasons); null when never. */
    val updated: StateFlow<LocalDateTime?> = _updated

    private val wake = Channel<Unit>(Channel.CONFLATED)
    /** Decoded logos by address; only used from the sync coroutine. */
    private val logos = HashMap<String, ImageBitmap?>()

    fun start(context: Context, scope: CoroutineScope, config: () -> Config?) {
        scope.launch { run(context.applicationContext, config) }
    }

    /** The settings changed: read again at once if the club or the window changed, else keep the plan. */
    fun settingsChanged() {
        wake.trySend(Unit)
    }

    // ------------------------------------------------------------ state kept per season

    private class SeasonState(
        val key: String,
        val lastSuccess: LocalDateTime?,
        val lastAttempt: LocalDateTime?,
        val failures: Int,
    )

    private fun SharedPreferences.state(s: Federation.Season, key: String): SeasonState {
        val sameKey = getString("${s.name}_key", null) == key
        fun time(name: String) = getLong("${s.name}_$name", 0L).takeIf { it > 0 }
            ?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), Federation.ZONE) }
        // A cached answer for another club or window does not count: read again at once.
        return SeasonState(
            key = key,
            lastSuccess = if (sameKey) time("ok") else null,
            lastAttempt = if (sameKey) time("tried") else null,
            failures = if (sameKey) getInt("${s.name}_fails", 0) else 0,
        )
    }

    private fun now() = LocalDateTime.now(Federation.ZONE)
    private fun LocalDateTime.millis() = atZone(Federation.ZONE).toInstant().toEpochMilli()

    // ------------------------------------------------------------ loop

    private suspend fun run(context: Context, config: () -> Config?) {
        val dir = File(context.filesDir, "matches").apply { mkdirs() }
        val logoDir = File(context.filesDir, "logos").apply { mkdirs() }
        val sp = context.getSharedPreferences("matches", Context.MODE_PRIVATE)
        var shownKey: String? = null
        while (true) {
            val cfg = config()
            val club = cfg?.club?.trim().orEmpty()
            if (cfg == null || club.isEmpty()) {
                _matches.value = emptyList()
                _updated.value = null
                shownKey = null
                wake.receive()
                continue
            }
            val key = "${ProgramParser.normalize(club)}|${cfg.matchDays}"
            val file = { s: Federation.Season -> File(dir, "${s.name}.html") }
            val parsed = { s: Federation.Season ->
                if (sp.getString("${s.name}_key", null) == key) {
                    file(s).takeIf { it.isFile }?.readText()?.let { ProgramParser.parse(it, club) }.orEmpty()
                } else {
                    emptyList()
                }
            }
            // At start, or for a new club: show what the TV has before reading anything.
            if (shownKey != key) {
                publish(Federation.Season.entries.flatMap(parsed), club, logoDir, sp, key)
                shownKey = key
            }

            var changed = false
            var nextRead = now() + LONGEST_WAIT
            for (season in Federation.Season.entries) {
                val st = sp.state(season, key)
                val pending = parsed(season).filter { !it.played }.map { it.at }
                var due = MatchRefresh.next(now(), st.lastSuccess, st.failures, st.lastAttempt, pending)
                if (due <= now()) {
                    read(season, club, cfg.matchDays, file(season), sp, st)
                    changed = true
                    val after = sp.state(season, key)
                    due = MatchRefresh.next(
                        now(), after.lastSuccess, after.failures, after.lastAttempt,
                        parsed(season).filter { !it.played }.map { it.at },
                    )
                }
                if (due < nextRead) nextRead = due
            }
            if (changed) publish(Federation.Season.entries.flatMap(parsed), club, logoDir, sp, key)

            val wait = Duration.between(now(), nextRead).coerceIn(SHORTEST_WAIT, LONGEST_WAIT)
            Log.i(TAG, "next read at $nextRead")
            withTimeoutOrNull(wait.toMillis()) { wake.receive() }
        }
    }

    private fun Duration.coerceIn(min: Duration, max: Duration) = if (this < min) min else if (this > max) max else this

    /** One season, the window around today; the answer replaces the TV's copy only when it is a real matches table. */
    private fun read(season: Federation.Season, club: String, days: Int, file: File, sp: SharedPreferences, st: SeasonState) {
        val today = LocalDate.now(Federation.ZONE)
        val type = programType(season, club, sp, today)
        val edit = sp.edit().putString("${season.name}_key", st.key).putLong("${season.name}_tried", now().millis())
        try {
            val html = Federation.fetchProgram(type, club, today.minusDays(days.toLong()), today.plusDays(days + 1L))
            if (!Federation.looksLikeProgram(html)) throw IOException("not a matches table")
            file.writeText(html)
            edit.putLong("${season.name}_ok", now().millis()).putInt("${season.name}_fails", 0)
            Log.i(TAG, "$season read: ${ProgramParser.parse(html, club).size} matches")
        } catch (e: IOException) {
            Log.w(TAG, "$season not read", e)
            edit.putInt("${season.name}_fails", st.failures + 1)
            // The season number may have changed: look it up again at the next read.
            if (e is Http.StatusException) edit.remove("${season.name}_typeDay")
        }
        edit.apply()
    }

    /** The season's `programType`, looked up on its page once a day; the last known (or default) when it cannot be. */
    private fun programType(season: Federation.Season, club: String, sp: SharedPreferences, today: LocalDate): Int {
        val known = sp.getInt("${season.name}_type", season.defaultType)
        if (sp.getString("${season.name}_typeDay", null) == today.toString()) return known
        val found = try {
            Federation.readProgramType(season, club)
        } catch (e: IOException) {
            Log.w(TAG, "$season page not read", e)
            return known
        }
        sp.edit().putInt("${season.name}_type", found ?: known).putString("${season.name}_typeDay", today.toString()).apply()
        return found ?: known
    }

    // ------------------------------------------------------------ to the screens

    private fun publish(list: List<FedMatch>, club: String, logoDir: File, sp: SharedPreferences, key: String) {
        val wanted = ProgramParser.normalize(club)
        list.flatMap { listOfNotNull(it.home.logo, it.away.logo) }.distinct().forEach { loadLogo(it, logoDir) }
        _matches.value = list.distinctBy { listOf(it.at, it.home.team, it.away.team) }.map { m ->
            Match(
                at = m.at,
                division = m.poule,
                home = team(m.home, wanted),
                away = team(m.away, wanted),
                field = m.city,
                homeScore = m.homeScore,
                awayScore = m.awayScore,
            )
        }
        _updated.value = Federation.Season.entries.mapNotNull { sp.state(it, key).lastSuccess }.minOrNull()
    }

    private fun team(t: FedTeam, wanted: String): Team {
        val isClub = ProgramParser.isClub(t, wanted)
        val name = t.club ?: t.team
        return Team(
            name = t.team,
            color = if (isClub) Club.base.toArgb().toLong() and 0xFFFFFFFFL else PALETTE[Math.floorMod(name.hashCode(), PALETTE.size)],
            initials = initials(name),
            isClub = isClub,
            logo = t.logo?.let { logos[it] },
        )
    }

    /** Downloaded once into [logoDir], then decoded once per run. A logo that cannot be read shows the initials. */
    private fun loadLogo(url: String, logoDir: File) {
        if (logos[url] != null) return
        val file = File(logoDir, sha1(url))
        if (!file.isFile) {
            try {
                val bytes = Http.get(url, "image/png,image/*", MAX_LOGO_BYTES)
                File(logoDir, file.name + ".part").apply { writeBytes(bytes) }.renameTo(file)
            } catch (e: IOException) {
                Log.w(TAG, "logo $url not downloaded", e)
                return
            }
        }
        logos[url] = Images.decode(file, LOGO_PX, LOGO_PX)?.asImageBitmap()
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    /** "Louvain-La-Neuve" → "LL", "Namur" → "NA". */
    fun initials(name: String): String {
        val words = name.split(' ', '-').filter { it.isNotBlank() && it.first().isLetterOrDigit() }
        val letters = if (words.size >= 2) "${words[0].first()}${words[1].first()}" else name.filter { it.isLetterOrDigit() }.take(2)
        return letters.uppercase()
    }

    private val PALETTE = listOf(0xFF2F5D8C, 0xFF3E7A4F, 0xFFB4691F, 0xFF5B4B8A, 0xFF2C7A7B, 0xFF8C3B5E)
}
