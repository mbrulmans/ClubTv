package com.clubtv.signage

import android.content.Context

/**
 * The sections the TV can rotate through (SPEC 5.1), in their display order, with the label shown in the settings
 * and the duration setting: seconds per page, or the section's total time for photos (SPEC 5.1 "Duration per section").
 */
enum class Section(
    val label: String,
    val defaultSeconds: Int,
    val minSeconds: Int,
    val maxSeconds: Int,
    val perPage: Boolean,
) {
    PRICES("Prix du bar", 10, 5, 120, true),
    MATCHES("Prochains matchs", 10, 5, 120, true),
    RESULTS("Résultats", 10, 5, 120, true),
    ANNOUNCEMENTS("Annonces", 15, 5, 120, true),
    PHOTOS("Photos", 60, 10, 600, false),
    SPONSORS("Nos partenaires", 5, 5, 120, true),
    ;

    companion object {
        /** Step of the duration setting, changed with the remote's left/right keys. */
        const val STEP_SECONDS = 5
    }
}

/**
 * Everything a TV is configured with (SPEC 7). The data sources themselves are listed in the central sources sheet
 * (SPEC 7.1); only its ID is kept here. Empty until entered on first launch.
 */
data class Config(
    val tvName: String,
    val sourcesSheet: String,
    /** Sections shown on this TV (one checkbox each in the settings); never empty. */
    val sections: Set<Section>,
    /** Duration setting of each section, in seconds (see [Section]); kept for unchecked sections too. */
    val durations: Map<Section, Int>,
    val matchDays: Int,
    val sponsorsCorner: Boolean,
    /** GitHub repository the app updates itself from (SPEC 11), `owner/repo`; empty = no updates. */
    val updateRepo: String,
) {
    fun seconds(section: Section): Int = durations[section] ?: section.defaultSeconds
    fun millis(section: Section): Long = seconds(section) * 1000L
}

/** The app's stored settings. */
class Prefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("club_tv", Context.MODE_PRIVATE)

    fun load(): Config = Config(
        tvName = sp.getString(TV_NAME, null) ?: "TV Club-house",
        sourcesSheet = sp.getString(SOURCES_SHEET, null).orEmpty(),
        sections = loadSections(),
        durations = Section.entries.associateWith { s ->
            sp.getInt(DURATION + s.name, s.defaultSeconds).coerceIn(s.minSeconds, s.maxSeconds)
        },
        matchDays = sp.getInt(MATCH_DAYS, 6),
        sponsorsCorner = sp.getBoolean(SPONSORS_CORNER, true),
        updateRepo = if (sp.contains(UPDATE_REPO)) sp.getString(UPDATE_REPO, "").orEmpty() else DEFAULT_UPDATE_REPO,
    )

    /** The checked sections; a TV set up with v0.2 keeps what its preset showed (Tout, Bar or Hall). */
    private fun loadSections(): Set<Section> {
        val stored = sp.getString(SECTIONS, null)
        val sections = if (stored != null) {
            stored.split(',').mapNotNull { name -> Section.entries.firstOrNull { it.name == name } }.toSet()
        } else {
            when (sp.getString(OLD_PRESET, null)) {
                "BAR" -> setOf(Section.PRICES, Section.PHOTOS, Section.SPONSORS)
                "HALL" -> setOf(Section.MATCHES, Section.RESULTS, Section.ANNOUNCEMENTS, Section.PHOTOS, Section.SPONSORS)
                else -> Section.entries.toSet()
            }
        }
        return sections.ifEmpty { Section.entries.toSet() }
    }

    fun save(config: Config) {
        val edit = sp.edit()
            .putString(TV_NAME, config.tvName)
            .putString(SOURCES_SHEET, config.sourcesSheet)
            .putString(SECTIONS, Section.entries.filter { it in config.sections }.joinToString(",") { it.name })
            .putInt(MATCH_DAYS, config.matchDays)
            .putBoolean(SPONSORS_CORNER, config.sponsorsCorner)
            .putString(UPDATE_REPO, config.updateRepo)
            // Replaced settings: the preset of version 0.2, the sources of version 0.1 (now in the central sheet).
            .remove(OLD_PRESET)
            .remove("event_albums").remove("sponsors_album").remove("prices_sheet").remove("announcements_sheet")
        Section.entries.forEach { edit.putInt(DURATION + it.name, config.seconds(it)) }
        edit.apply()
    }

    private companion object {
        const val TV_NAME = "tv_name"
        const val SOURCES_SHEET = "sources_sheet"
        const val SECTIONS = "sections"
        const val DURATION = "duration_"
        const val OLD_PRESET = "preset"
        const val MATCH_DAYS = "match_days"
        const val SPONSORS_CORNER = "sponsors_corner"
        const val UPDATE_REPO = "update_repo"
        const val DEFAULT_UPDATE_REPO = "mbrulmans/ClubTv"
    }
}
