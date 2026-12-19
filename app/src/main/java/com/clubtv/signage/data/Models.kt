package com.clubtv.signage.data

import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

data class PriceItem(val name: String, val price: String, val highlight: String)

data class PriceCategory(val name: String, val items: List<PriceItem>)

/** One announcement: a single date when [end] is null, else a period (SPEC 4.6). */
data class Announcement(val title: String, val start: LocalDate, val end: LocalDate?, val description: String) {
    val lastDay: LocalDate get() = end ?: start
}

data class Team(val name: String, val color: Long, val initials: String, val isClub: Boolean)

/** A match; [homeScore] and [awayScore] are set once it has been played. */
data class Match(
    val at: LocalDateTime,
    val division: String,
    val home: Team,
    val away: Team,
    val field: String,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
)

/** A downloaded event photo and the album it comes from. */
data class PhotoRef(val file: File, val albumTitle: String?)
