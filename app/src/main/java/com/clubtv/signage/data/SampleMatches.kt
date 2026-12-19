package com.clubtv.signage.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Invented matches and results, until the federation requests are documented (SPEC 4.5, Q9).
 * Generated around today's date so the screens always look current.
 */
object SampleMatches {

    private val CLUB = Team("Hockey Namur", 0xFF7C0215, "HN", isClub = true)
    private val OPPONENTS = listOf(
        Team("Adversaire A", 0xFF2F5D8C, "AA", false),
        Team("Adversaire B", 0xFF3E7A4F, "AB", false),
        Team("Adversaire C", 0xFFB4691F, "AC", false),
        Team("Adversaire D", 0xFF5B4B8A, "AD", false),
        Team("Adversaire E", 0xFF2C7A7B, "AE", false),
        Team("Adversaire F", 0xFF8C3B5E, "AF", false),
    )

    private val SATURDAY = listOf("10:00" to "U12 Garçons", "11:30" to "U14 Filles", "14:00" to "Dames 1", "16:00" to "Messieurs 1")
    private val SUNDAY = listOf("09:30" to "U10 Mixte", "12:00" to "Messieurs 2", "15:00" to "Dames 2")
    private val WEDNESDAY = listOf("14:00" to "U8 Mixte", "16:30" to "U16 Garçons")

    /** Matches from today over the next [days] days. */
    fun schedule(days: Int, today: LocalDate = LocalDate.now()): List<Match> =
        (0 until days).flatMap { gamesOn(today.plusDays(it.toLong()), played = false) }

    /** Results of the last [days] days, most recent first. */
    fun results(days: Int, today: LocalDate = LocalDate.now()): List<Match> =
        (1..days).flatMap { gamesOn(today.minusDays(it.toLong()), played = true) }

    private fun gamesOn(date: LocalDate, played: Boolean): List<Match> {
        val slots = when (date.dayOfWeek) {
            DayOfWeek.SATURDAY -> SATURDAY
            DayOfWeek.SUNDAY -> SUNDAY
            DayOfWeek.WEDNESDAY -> WEDNESDAY
            else -> emptyList()
        }
        val seed = date.toEpochDay().toInt()
        return slots.mapIndexed { i, (time, division) ->
            val opponent = OPPONENTS[Math.floorMod(seed + i * 5, OPPONENTS.size)]
            val atHome = Math.floorMod(seed + i, 3) != 0
            val (h, m) = time.split(':').map { it.toInt() }
            val home = if (atHome) CLUB else opponent
            val away = if (atHome) opponent else CLUB
            val field = if (atHome) "Terrain ${1 + Math.floorMod(seed + i, 2)}" else "Extérieur"
            Match(
                at = date.atTime(LocalTime.of(h, m)),
                division = division,
                home = home,
                away = away,
                field = field,
                homeScore = if (played) Math.floorMod(seed * 7 + i * 3, 6) else null,
                awayScore = if (played) Math.floorMod(seed * 3 + i * 5, 4) else null,
            )
        }
    }
}
