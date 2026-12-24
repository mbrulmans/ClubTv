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
    /** What the duration counts, shown in the settings: "par page", "au total"… */
    val unit: String,
) {
    PRICES("Prix du bar", 10, 5, 120, "par page"),
    MEALS("Au menu", 6, 3, 60, "par plat"),
    MATCHES("Prochains matchs", 10, 5, 120, "par page"),
    RESULTS("Résultats", 10, 5, 120, "par page"),
    ANNOUNCEMENTS("Annonces", 15, 5, 120, "par page"),
    PHOTOS("Photos", 60, 10, 600, "au total"),
    SPONSORS("Nos partenaires", 5, 5, 120, "par page"),
    ;

    /** Step of this section's duration setting: 1 s when it is short (meals), else [STEP_SECONDS]. */
    val step: Int get() = if (maxSeconds <= 60) 1 else STEP_SECONDS

    companion object {
        /** Step of the duration setting, changed with the remote's left/right keys (1 s for short durations). */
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
    /** Rows on a page of matches or results (SPEC 4.5), [MATCH_ROWS_MIN] to [MATCH_ROWS_MAX]. */
    val matchRows: Int,
    /** The club as hockey.be names it (e.g. "Namur"): its matches and results are shown (SPEC 4.5); empty = none. */
    val club: String,
    /** Subtitle of the "Prix du bar" screen (SPEC 4.2), e.g. "Hockey Namur · Club-house"; empty = none. */
    val pricesSubtitle: String,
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
        matchRows = sp.getInt(MATCH_ROWS, DEFAULT_MATCH_ROWS).coerceIn(MATCH_ROWS_MIN, MATCH_ROWS_MAX),
        club = if (sp.contains(CLUB)) sp.getString(CLUB, "").orEmpty() else DEFAULT_CLUB,
        pricesSubtitle = if (sp.contains(PRICES_SUBTITLE)) sp.getString(PRICES_SUBTITLE, "").orEmpty() else DEFAULT_PRICES_SUBTITLE,
        sponsorsCorner = sp.getBoolean(SPONSORS_CORNER, true),
        updateRepo = if (sp.contains(UPDATE_REPO)) sp.getString(UPDATE_REPO, "").orEmpty() else DEFAULT_UPDATE_REPO,
    )

    /**
     * The checked sections; a TV set up with v0.2 keeps what its preset showed (Tout, Bar or Hall). Sections added to
     * the app after the TV's settings were last saved (e.g. "Au menu" in 0.3) come checked, so an update shows them.
     */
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
        // Before 0.3 the list of known sections was not saved: it was the six sections of 0.2.
        val known = sp.getString(KNOWN_SECTIONS, null)?.split(',')?.toSet() ?: SECTIONS_OF_0_2
        val added = Section.entries.filter { it.name !in known }
        return (sections + added).ifEmpty { Section.entries.toSet() }
    }

    fun save(config: Config) {
        val edit = sp.edit()
            .putString(TV_NAME, config.tvName)
            .putString(SOURCES_SHEET, config.sourcesSheet)
            .putString(SECTIONS, Section.entries.filter { it in config.sections }.joinToString(",") { it.name })
            .putString(KNOWN_SECTIONS, Section.entries.joinToString(",") { it.name })
            .putInt(MATCH_DAYS, config.matchDays)
            .putInt(MATCH_ROWS, config.matchRows)
            .putString(CLUB, config.club)
            .putString(PRICES_SUBTITLE, config.pricesSubtitle)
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
        const val KNOWN_SECTIONS = "known_sections"
        val SECTIONS_OF_0_2 = setOf("PRICES", "MATCHES", "RESULTS", "ANNOUNCEMENTS", "PHOTOS", "SPONSORS")
        const val DURATION = "duration_"
        const val OLD_PRESET = "preset"
        const val MATCH_DAYS = "match_days"
        const val MATCH_ROWS = "match_rows"
        const val CLUB = "club"
        const val DEFAULT_CLUB = "Namur"
        const val PRICES_SUBTITLE = "prices_subtitle"
        const val SPONSORS_CORNER = "sponsors_corner"
        const val UPDATE_REPO = "update_repo"
        const val DEFAULT_UPDATE_REPO = "mbrulmans/ClubTv"
    }
}

/** Rows on a page of matches or results: default and range of the setting (SPEC 4.5). */
const val DEFAULT_MATCH_ROWS = 8
const val MATCH_ROWS_MIN = 5
const val MATCH_ROWS_MAX = 10

/** Subtitle of the "Prix du bar" screen until it is changed in the settings. */
const val DEFAULT_PRICES_SUBTITLE = "Hockey Namur · Club-house"
