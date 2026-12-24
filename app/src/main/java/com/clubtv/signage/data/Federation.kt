package com.clubtv.signage.data

import com.clubtv.signage.net.Http
import java.net.URLEncoder
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * The Belgian hockey federation's competition programme, as hockey.be shows it (SPEC 4.5, Appendix A).
 *
 * hockey.be renders the matches on its own server (from Sportlink); the browser never calls Sportlink. The lightest
 * request is the one behind the "Télécharger aperçu" (print) button: it answers only the table of matches, every match
 * in one answer (no paging), and takes the same search and date filters as the programme page.
 */
object Federation {

    /** Outdoor and indoor are two separate programmes; [defaultType] is the 2026-27 `programType`, used until read. */
    enum class Season(val page: String, val defaultType: Int) {
        OUTDOOR("program-outdoor", 3015),
        INDOOR("program-indoor", 3019),
    }

    private const val BASE = "https://www.hockey.be/fr"
    private const val MAX_PAGE_BYTES = 2 * 1024 * 1024
    private const val MAX_DATA_BYTES = 8 * 1024 * 1024

    /** Match times on hockey.be are Belgian local time. */
    val ZONE: ZoneId = ZoneId.of("Europe/Brussels")

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun pageUrl(season: Season, search: String) = "$BASE/competition-overview/${season.page}/?period=&search=${enc(search)}"

    /** Matches of [search] from the start of [from] to the end of [to] (both included). */
    fun dataUrl(type: Int, search: String, from: LocalDate, to: LocalDate): String {
        val start = from.atStartOfDay(ZONE).toEpochSecond()
        val end = to.plusDays(1).atStartOfDay(ZONE).toEpochSecond() - 1
        return "$BASE/competition/download-program-data?programType=$type&search=${enc(search)}&period=$start+-+$end"
    }

    /**
     * The season's current `programType`, read from the download link of its programme page; null when the page has
     * none. It changes with each season, so the app never relies on a fixed value.
     */
    fun readProgramType(season: Season, search: String): Int? {
        val html = String(Http.get(pageUrl(season, search), "text/html", MAX_PAGE_BYTES), Charsets.UTF_8)
        return programTypeIn(html)
    }

    fun programTypeIn(html: String): Int? =
        Regex("download-program\\?programType=(\\d+)").find(html)?.groupValues?.get(1)?.toIntOrNull()

    /** The table of matches (HTML); throws [java.io.IOException] when hockey.be cannot be read. */
    fun fetchProgram(type: Int, search: String, from: LocalDate, to: LocalDate): String =
        String(Http.get(dataUrl(type, search, from, to), "text/html", MAX_DATA_BYTES), Charsets.UTF_8)

    /**
     * True when the answer is the matches table, or the short "Aucun résultat trouvé" fragment when there is no match:
     * both are bare fragments ending with a footer. A full `<html>` page is an error or a Cloudflare challenge.
     */
    fun looksLikeProgram(html: String): Boolean =
        !html.contains("<html", ignoreCase = true) && (html.contains("competitionProgram") || html.contains("<footer"))
}

/** One side of a federation match: the club (null when hockey.be gives none), the team, the club logo address. */
data class FedTeam(val club: String?, val team: String, val logo: String?)

/** One row of the federation's programme; the scores are null until the match has been played and entered. */
data class FedMatch(
    val at: LocalDateTime,
    val poule: String,
    val home: FedTeam,
    val away: FedTeam,
    val address: String,
    val city: String,
    val homeScore: Int?,
    val awayScore: Int?,
) {
    val played: Boolean get() = homeScore != null && awayScore != null
}

/**
 * Reads the matches table of [Federation.fetchProgram].
 *
 * Each match is a `<tr>` of 7 cells: date ("28 nov. 2026"), time ("10:00"), poule ("Reg. 3 E"), home side, result
 * ("3-3", empty until played), away side, address ("street<br>postcode city"). A side holds the club name
 * (`text-lg` div, sometimes missing), the team name (`<span>`) and the club logo (`<picture>`, sometimes missing).
 */
object ProgramParser {

    private val ROW = Regex("(?s)<tr class=\"border-b[^\"]*\">(.*?)</tr>")
    private val CELL = Regex("(?s)<td[^>]*>(.*?)</td>")
    private val CLUB = Regex("(?s)text-lg\">(.*?)</div>")
    private val TEAM = Regex("(?s)<span>(.*?)</span>")
    private val WEBP = Regex("(?s)<source type=\"image/webp\" srcset=\"([^\"]+)\"")
    private val IMG = Regex("(?s)<img [^>]*src=\"([^\"]+)\"")
    private val SCORE = Regex("^(\\d+)\\s*-\\s*(\\d+)")
    private val DATE = Regex("^(\\d{1,2})\\s+([^\\s]+)\\s+(\\d{4})$")
    private val TIME = Regex("^(\\d{1,2}):(\\d{2})$")

    /** French month abbreviations as hockey.be writes them ("janv.", "févr.", "mars"…), accents and dots removed. */
    private val MONTHS = mapOf(
        "janv" to 1, "jan" to 1, "fevr" to 2, "fev" to 2, "mars" to 3, "avr" to 4, "mai" to 5, "juin" to 6,
        "juil" to 7, "aout" to 8, "sept" to 9, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
    )

    /** Every match of the table in which [club] plays (the search also finds other clubs' matches at its venue). */
    fun parse(html: String, club: String): List<FedMatch> {
        val wanted = normalize(club)
        return ROW.findAll(html).mapNotNull { parseRow(it.groupValues[1]) }
            .filter { m -> isClub(m.home, wanted) || isClub(m.away, wanted) }
            .toList()
    }

    fun isClub(team: FedTeam, normalizedClub: String): Boolean {
        if (normalizedClub.isEmpty()) return false
        team.club?.let { return normalize(it) == normalizedClub }
        // No club name: the team name starts with it ("Namur M-1").
        return normalize(team.team).startsWith("$normalizedClub ")
    }

    private fun parseRow(row: String): FedMatch? {
        val cells = CELL.findAll(row).map { it.groupValues[1] }.toList()
        if (cells.size < 7) return null
        val date = parseDate(text(cells[0])) ?: return null
        val time = parseTime(text(cells[1]))
        val score = SCORE.find(text(cells[4]))
        val lines = cells[6].split(Regex("(?i)<br\\s*/?>")).map(::text).filter { it.isNotEmpty() }
        return FedMatch(
            at = date.atTime(time),
            poule = text(cells[2]),
            home = side(cells[3]) ?: return null,
            away = side(cells[5]) ?: return null,
            address = lines.joinToString(", "),
            city = cityOf(lines.lastOrNull().orEmpty()),
            homeScore = score?.groupValues?.get(1)?.toIntOrNull(),
            awayScore = score?.groupValues?.get(2)?.toIntOrNull(),
        )
    }

    private fun side(cell: String): FedTeam? {
        val club = CLUB.find(cell)?.groupValues?.get(1)?.let(::text)?.ifEmpty { null }
        val team = TEAM.find(cell)?.groupValues?.get(1)?.let(::text)?.ifEmpty { null } ?: club ?: return null
        return FedTeam(club, team, logoOf(cell))
    }

    /**
     * The original logo (lossless PNG, about 200 px, 40 kB): the app shrinks it itself to the exact screen size, which
     * keeps it sharp. The 96 px WebP of the srcset (lossy) is only used when there is no plain image.
     */
    private fun logoOf(cell: String): String? {
        IMG.find(cell)?.groupValues?.get(1)?.let { return decode(it) }
        return WEBP.find(cell)?.groupValues?.get(1)?.let { srcset ->
            val candidates = srcset.split(',').map { it.trim().split(Regex("\\s+")) }.filter { it.isNotEmpty() }
            decode((candidates.firstOrNull { it.getOrNull(1) == "96w" } ?: candidates.last())[0])
        }
    }

    fun parseDate(s: String): LocalDate? {
        val m = DATE.find(s.trim()) ?: return null
        val month = MONTHS[normalize(m.groupValues[2]).trimEnd('.')] ?: return null
        return runCatching { LocalDate.of(m.groupValues[3].toInt(), month, m.groupValues[1].toInt()) }.getOrNull()
    }

    private fun parseTime(s: String): LocalTime {
        val m = TIME.find(s.trim()) ?: return LocalTime.MIDNIGHT
        return runCatching { LocalTime.of(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }.getOrDefault(LocalTime.MIDNIGHT)
    }

    /** "5002 Saint-servais" → "Saint-Servais". */
    fun cityOf(line: String): String {
        val name = line.replace(Regex("^\\d{4}\\s+"), "").trim()
        return name.split(' ').joinToString(" ") { word ->
            word.split('-').joinToString("-") { part -> part.replaceFirstChar { it.titlecase(Locale.FRENCH) } }
        }
    }

    /** Tags removed, entities decoded, spaces collapsed. */
    fun text(html: String): String = decode(html.replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim()

    private fun decode(s: String): String = s
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value }
        .replace(Regex("&#x([0-9a-fA-F]+);")) { m -> m.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value }
        .replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&amp;", "&")

    /** Lower case, accents removed, spaces collapsed: "  Namur " and "namur" are the same club. */
    fun normalize(s: String): String =
        Normalizer.normalize(s.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "").replace(Regex("\\s+"), " ")
}
