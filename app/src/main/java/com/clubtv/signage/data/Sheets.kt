package com.clubtv.signage.data

import com.clubtv.signage.album.MealPhotos
import com.clubtv.signage.net.Http
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Reads the club's published Google Sheets (SPEC 4.2, 4.6 and 4.7).
 * A sheet shared "anyone with the link, viewer" can be exported as CSV without signing in; only the first tab is read.
 * Columns are found by their header name, so maintainers can reorder them or add their own.
 */
object Sheets {

    private const val MAX_BYTES = 2 * 1024 * 1024

    fun exportUrl(id: String) = "https://docs.google.com/spreadsheets/d/$id/export?format=csv"

    /** Downloads the first tab as CSV text. Throws [IOException] when the sheet is missing or not public. */
    fun fetch(id: String): String {
        val text = String(Http.get(exportUrl(id), "text/csv", MAX_BYTES), Charsets.UTF_8).removePrefix("﻿")
        if (text.trimStart().startsWith("<")) throw IOException("the sheet is not shared publicly")
        return text
    }

    /** Accepts a bare sheet ID or a whole sheet link, and returns the ID, or null when it is not one. */
    fun normalizeId(input: String): String? {
        val text = input.trim()
        val fromLink = Regex("/spreadsheets/d/([A-Za-z0-9_-]{20,})").find(text)?.groupValues?.get(1)
        val id = fromLink ?: text
        return if (Regex("^[A-Za-z0-9_-]{20,}$").matches(id)) id else null
    }

    fun parsePrices(csv: String): List<PriceCategory> {
        val (columns, rows) = table(csv) ?: return emptyList()
        val category = columns["category"] ?: return emptyList()
        val item = columns["item"] ?: return emptyList()
        val price = columns["price"] ?: return emptyList()
        val highlight = columns["highlight"]
        val groups = LinkedHashMap<String, MutableList<PriceItem>>()
        for (row in rows) {
            val cat = row.cell(category)
            val name = row.cell(item)
            val value = row.cell(price)
            if (cat.isEmpty() || name.isEmpty() || value.isEmpty()) continue
            groups.getOrPut(cat) { mutableListOf() } += PriceItem(name, formatPrice(value), highlight?.let { row.cell(it) }.orEmpty())
        }
        return groups.map { (name, items) -> PriceCategory(name, items) }
    }

    /** Upcoming announcements only (past events are never shown), in date order. */
    fun parseAnnouncements(csv: String, today: LocalDate = LocalDate.now()): List<Announcement> {
        val (columns, rows) = table(csv) ?: return emptyList()
        val title = columns["title"] ?: return emptyList()
        val start = columns["start date"] ?: return emptyList()
        val end = columns["end date"]
        val description = columns["description"]
        return rows.mapNotNull { row ->
            val text = row.cell(title)
            val from = parseDate(row.cell(start)) ?: return@mapNotNull null
            if (text.isEmpty()) return@mapNotNull null
            val until = end?.let { parseDate(row.cell(it)) }?.takeIf { it > from }
            Announcement(text, from, until, description?.let { row.cell(it) }.orEmpty())
        }.filter { it.lastDay >= today }.sortedBy { it.start }
    }


    /**
     * The meals of a meals sheet (SPEC 4.7), in sheet order. With [today], only the meals available that day; without
     * it, every valid row (for the settings' check). A row needs a name, a price and a readable start date.
     */
    fun parseMeals(csv: String, today: LocalDate? = LocalDate.now()): List<Meal> {
        val (columns, rows) = table(csv) ?: return emptyList()
        val name = columns["name"] ?: return emptyList()
        val price = columns["price"] ?: return emptyList()
        val start = columns["start date"] ?: return emptyList()
        val end = columns["end date"]
        val description = columns["description"]
        val highlight = columns["highlight"]
        val photo = columns["photo"]
        return rows.mapNotNull { row ->
            val title = row.cell(name)
            val value = row.cell(price)
            val from = parseDate(row.cell(start)) ?: return@mapNotNull null
            if (title.isEmpty() || value.isEmpty()) return@mapNotNull null
            Meal(
                name = title,
                description = description?.let { row.cell(it) }.orEmpty(),
                price = formatPrice(value),
                start = from,
                end = end?.let { parseDate(row.cell(it)) }?.takeIf { it > from },
                highlight = highlight?.let { row.cell(it) }.orEmpty(),
                photoLink = photo?.let { row.cell(it) }?.takeIf { it.isNotEmpty() }?.let { MealPhotos.normalize(it) ?: it },
            )
        }.filter { today == null || it.availableOn(today) }
    }
    /** `2,50` or `2.5` becomes `2,50 €`; anything that is not a number is shown as written. */
    fun formatPrice(raw: String): String {
        val cleaned = raw.replace("€", "").replace(' ', ' ').trim()
        val number = cleaned.replace(" ", "").replace(',', '.').toDoubleOrNull() ?: return raw.trim()
        return String.format(Locale.FRANCE, "%.2f €", number)
    }

    private val DATE = DateTimeFormatter.ofPattern("d/M/uuuu")

    private fun parseDate(text: String): LocalDate? = try {
        if (text.isBlank()) null else LocalDate.parse(text.trim(), DATE)
    } catch (e: DateTimeParseException) {
        null
    }

    private fun List<String>.cell(index: Int): String = getOrNull(index)?.trim().orEmpty()

    /** Header names (lower case) to column index, and the data rows. */
    private fun table(csv: String): Pair<Map<String, Int>, List<List<String>>>? {
        val rows = Csv.parse(csv)
        val header = rows.firstOrNull() ?: return null
        val columns = header.withIndex().associate { (i, name) -> name.trim().lowercase(Locale.ROOT) to i }
        return columns to rows.drop(1)
    }
}

/** Minimal RFC 4180 CSV reader: quoted fields, doubled quotes, line breaks inside quotes. */
object Csv {
    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"'); i++
                    } else {
                        quoted = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> quoted = true
                    ',' -> { row += field.toString(); field.clear() }
                    '\r' -> {}
                    '\n' -> { row += field.toString(); field.clear(); rows += row; row = mutableListOf() }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row += field.toString(); rows += row
        }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }
}
