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

/**
 * Everything a TV is configured with (SPEC 7). The data sources themselves are listed in the central sources sheet
 * (SPEC 7.1); only its ID is kept here. Empty until entered on first launch.
 */
data class Config(
    val tvName: String,
    val sourcesSheet: String,
    val preset: Preset,
    val matchDays: Int,
    val sponsorsCorner: Boolean,
    /** GitHub repository the app updates itself from (SPEC 11), `owner/repo`; empty = no updates. */
    val updateRepo: String,
)

/** The app's stored settings. */
class Prefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("club_tv", Context.MODE_PRIVATE)

    fun load(): Config = Config(
        tvName = sp.getString(TV_NAME, null) ?: "TV Club-house",
        sourcesSheet = sp.getString(SOURCES_SHEET, null).orEmpty(),
        preset = sp.getString(PRESET, null)?.let { name -> Preset.entries.firstOrNull { it.name == name } } ?: Preset.ALL,
        matchDays = sp.getInt(MATCH_DAYS, 6),
        sponsorsCorner = sp.getBoolean(SPONSORS_CORNER, true),
        updateRepo = if (sp.contains(UPDATE_REPO)) sp.getString(UPDATE_REPO, "").orEmpty() else DEFAULT_UPDATE_REPO,
    )

    fun save(config: Config) {
        sp.edit()
            .putString(TV_NAME, config.tvName)
            .putString(SOURCES_SHEET, config.sourcesSheet)
            .putString(PRESET, config.preset.name)
            .putInt(MATCH_DAYS, config.matchDays)
            .putBoolean(SPONSORS_CORNER, config.sponsorsCorner)
            .putString(UPDATE_REPO, config.updateRepo)
            // Settings of version 0.1, replaced by the central sources sheet.
            .remove("event_albums").remove("sponsors_album").remove("prices_sheet").remove("announcements_sheet")
            .apply()
    }

    private companion object {
        const val TV_NAME = "tv_name"
        const val SOURCES_SHEET = "sources_sheet"
        const val PRESET = "preset"
        const val MATCH_DAYS = "match_days"
        const val SPONSORS_CORNER = "sponsors_corner"
        const val UPDATE_REPO = "update_repo"
        const val DEFAULT_UPDATE_REPO = "mbrulmans/ClubTv"
    }
}
