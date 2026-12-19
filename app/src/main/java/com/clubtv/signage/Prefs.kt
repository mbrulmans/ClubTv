package com.clubtv.signage

import android.content.Context

/** The sections the TV can rotate through (SPEC 5.1). */
enum class Section { PRICES, MATCHES, RESULTS, ANNOUNCEMENTS, PHOTOS, SPONSORS }

/** Section presets offered in the settings (SPEC 5.1 proposed defaults, plus "everything" for testing). */
enum class Preset(val label: String, val sections: List<Section>) {
    ALL("Tout", Section.entries.toList()),
    BAR("Bar", listOf(Section.PRICES, Section.PHOTOS, Section.SPONSORS)),
    HALL("Hall", listOf(Section.MATCHES, Section.RESULTS, Section.PHOTOS, Section.ANNOUNCEMENTS, Section.SPONSORS)),
}

/** Everything a TV is configured with (SPEC 7). */
data class Config(
    val tvName: String,
    val eventAlbums: List<String>,
    val sponsorsAlbum: String,
    val pricesSheet: String,
    val announcementsSheets: List<String>,
    val preset: Preset,
    val matchDays: Int,
    val sponsorsCorner: Boolean,
)

/** The club's own sources, pre-filled so a fresh install shows something at once. */
private object Defaults {
    val EVENT_ALBUMS = listOf("cFLp8T9qYkMyrXzt5")
    const val SPONSORS_ALBUM = "vTu1capGC8hXM6Ki8"
    const val PRICES_SHEET = "1pbIrf5edc4PB1PlQpZ6kOAw4Cfdddoweu9p1fiLAWdw"
    val ANNOUNCEMENTS_SHEETS = listOf("1A67JQVvxsOFce4fgSUmmypvpSCzKonHee3mxjRSsCes")
}

/** The app's stored settings. */
class Prefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("club_tv", Context.MODE_PRIVATE)

    fun load(): Config = Config(
        tvName = sp.getString(TV_NAME, null) ?: "TV Club-house",
        eventAlbums = if (sp.contains(EVENT_ALBUMS)) {
            list(sp.getString(EVENT_ALBUMS, "")!!)
        } else {
            Defaults.EVENT_ALBUMS
        },
        sponsorsAlbum = sp.getString(SPONSORS_ALBUM, null) ?: Defaults.SPONSORS_ALBUM,
        pricesSheet = sp.getString(PRICES_SHEET, null) ?: Defaults.PRICES_SHEET,
        announcementsSheets = sp.getString(ANNOUNCEMENTS_SHEET, null)?.let(::list) ?: Defaults.ANNOUNCEMENTS_SHEETS,
        preset = sp.getString(PRESET, null)?.let { name -> Preset.entries.firstOrNull { it.name == name } } ?: Preset.ALL,
        matchDays = sp.getInt(MATCH_DAYS, 6),
        sponsorsCorner = sp.getBoolean(SPONSORS_CORNER, true),
    )

    fun save(config: Config) {
        sp.edit()
            .putString(TV_NAME, config.tvName)
            .putString(EVENT_ALBUMS, config.eventAlbums.joinToString(","))
            .putString(SPONSORS_ALBUM, config.sponsorsAlbum)
            .putString(PRICES_SHEET, config.pricesSheet)
            .putString(ANNOUNCEMENTS_SHEET, config.announcementsSheets.joinToString(","))
            .putString(PRESET, config.preset.name)
            .putInt(MATCH_DAYS, config.matchDays)
            .putBoolean(SPONSORS_CORNER, config.sponsorsCorner)
            .apply()
    }

    private fun list(stored: String) = stored.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    private companion object {
        const val TV_NAME = "tv_name"
        const val EVENT_ALBUMS = "event_albums"
        const val SPONSORS_ALBUM = "sponsors_album"
        const val PRICES_SHEET = "prices_sheet"
        const val ANNOUNCEMENTS_SHEET = "announcements_sheet"
        const val PRESET = "preset"
        const val MATCH_DAYS = "match_days"
        const val SPONSORS_CORNER = "sponsors_corner"
    }
}
