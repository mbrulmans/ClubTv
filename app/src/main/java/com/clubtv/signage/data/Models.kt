package com.clubtv.signage.data

import androidx.compose.ui.graphics.ImageBitmap
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

data class PriceItem(val name: String, val price: String, val highlight: String)

data class PriceCategory(val name: String, val items: List<PriceItem>)

/** One announcement: a single date when [end] is null, else a period (SPEC 4.6). */
data class Announcement(val title: String, val start: LocalDate, val end: LocalDate?, val description: String) {
    val lastDay: LocalDate get() = end ?: start
}

/** A team; without a [logo], its [initials] are shown on a disc of [color]. */
data class Team(
    val name: String,
    val color: Long,
    val initials: String,
    val isClub: Boolean,
    val logo: ImageBitmap? = null,
)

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

/**
 * A meal of the meals sheet (SPEC 4.7), available from [start] to [end] included ([end] null = that single day).
 * [photoLink] is a canonical Google Photos link (see [com.clubtv.signage.album.MealPhotos]), or null; [photo] is the
 * picture once it is on the TV.
 */
data class Meal(
    val name: String,
    val description: String,
    val price: String,
    val start: LocalDate,
    val end: LocalDate?,
    val highlight: String,
    val photoLink: String?,
    val photo: File? = null,
) {
    val lastDay: LocalDate get() = end ?: start
    fun availableOn(day: LocalDate): Boolean = day >= start && day <= lastDay
}
