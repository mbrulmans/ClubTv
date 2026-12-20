package com.clubtv.signage.data

import com.clubtv.signage.album.AlbumId
import java.text.Normalizer
import java.util.Locale

/** The kinds of source the central sheet can list (SPEC 7.1). */
enum class SourceType(val label: String) {
    PRICES("Prix"), ANNOUNCEMENTS("Annonces"), PHOTOS("Photos"), SPONSORS("Sponsors"), MEALS("Repas"),
}

/**
 * One row of the central sources sheet. [target] is the sheet ID or the canonical album link, or null when the row
 * cannot be used; [problem] then says why, in French for the settings screen.
 */
data class SourceRow(val line: Int, val type: SourceType?, val link: String, val target: String?, val problem: String?)

/** What the central sources sheet says: where the prices, announcements, photos, sponsors and meals are. */
data class Sources(val rows: List<SourceRow>) {

    private fun targets(type: SourceType) = rows.filter { it.type == type }.mapNotNull { it.target }.distinct()

    /** One prices sheet and one sponsors album: the first usable row wins. */
    val prices: String? get() = targets(SourceType.PRICES).firstOrNull()
    val sponsors: String? get() = targets(SourceType.SPONSORS).firstOrNull()

    /** Any number of announcements sheets, event albums and meals sheets, merged. */
    val announcements: List<String> get() = targets(SourceType.ANNOUNCEMENTS)
    val photos: List<String> get() = targets(SourceType.PHOTOS)
    val meals: List<String> get() = targets(SourceType.MEALS)

    companion object {

        /** Reads the central sheet: columns `type` and `link` (found by header name), `note` and others ignored. */
        fun parse(csv: String): Sources {
            val rows = Csv.parse(csv)
            val header = rows.firstOrNull()?.map { it.trim().lowercase(Locale.ROOT) } ?: return Sources(emptyList())
            val type = header.indexOf("type")
            val link = header.indexOf("link")
            if (type < 0 || link < 0) return Sources(emptyList())
            return Sources(rows.drop(1).mapIndexedNotNull { i, row ->
                val kind = row.getOrNull(type)?.trim().orEmpty()
                val url = row.getOrNull(link)?.trim().orEmpty()
                if (kind.isEmpty() && url.isEmpty()) return@mapIndexedNotNull null
                read(i + 2, kind, url)
            })
        }

        private fun read(line: Int, kind: String, url: String): SourceRow {
            val type = typeOf(kind) ?: return SourceRow(line, null, url, null, "type inconnu « $kind »")
            if (url.isEmpty()) return SourceRow(line, type, url, null, "lien manquant")
            return when (type) {
                SourceType.PRICES, SourceType.ANNOUNCEMENTS, SourceType.MEALS -> {
                    val id = Sheets.normalizeId(url)
                    SourceRow(line, type, url, id, if (id == null) "lien de feuille Google non reconnu" else null)
                }
                SourceType.PHOTOS, SourceType.SPONSORS ->
                    SourceRow(line, type, url, AlbumId.normalize(url), AlbumId.problem(url))
            }
        }

        /** Case and accents ignored; English and French words, singular or plural. */
        private fun typeOf(kind: String): SourceType? {
            val word = Normalizer.normalize(kind.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}"), "").removeSuffix("s")
            return when (word) {
                "price", "prix" -> SourceType.PRICES
                "announcement", "annonce" -> SourceType.ANNOUNCEMENTS
                "photo" -> SourceType.PHOTOS
                "sponsor" -> SourceType.SPONSORS
                "meal", "repa", "menu" -> SourceType.MEALS
                else -> null
            }
        }
    }
}
