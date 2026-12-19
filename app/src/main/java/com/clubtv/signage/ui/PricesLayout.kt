package com.clubtv.signage.ui

import com.clubtv.signage.data.PriceCategory
import com.clubtv.signage.data.PriceItem
import kotlin.math.floor

/** A category heading and the items under it, as placed in one column. */
data class PriceBlock(val title: String, val items: List<PriceItem>)

/**
 * Splits the price list into pages of [columns] columns (SPEC 4.2): categories side by side, a category is moved
 * to the next column rather than cut, unless it is too long for a column on its own; then it continues in the next
 * column with "(suite)" after its name. All sizes in design dp.
 */
object PricesLayout {

    const val COLUMN_HEIGHT = 488f
    const val HEADING = 45f
    const val ROW = 36f
    const val BLOCK_GAP = 20f

    fun pages(categories: List<PriceCategory>, columns: Int = 4): List<List<List<PriceBlock>>> {
        val pages = mutableListOf<List<List<PriceBlock>>>()
        var page = mutableListOf<List<PriceBlock>>()
        var column = mutableListOf<PriceBlock>()
        var used = 0f

        fun closeColumn() {
            if (column.isEmpty()) return
            page += column
            column = mutableListOf()
            used = 0f
            if (page.size == columns) {
                pages += page
                page = mutableListOf()
            }
        }

        val emptyColumnRows = floor((COLUMN_HEIGHT - HEADING) / ROW).toInt()
        for (category in categories) {
            var remaining = category.items
            var first = true
            while (remaining.isNotEmpty()) {
                val gap = if (column.isEmpty()) 0f else BLOCK_GAP
                val fit = floor((COLUMN_HEIGHT - used - gap - HEADING) / ROW).toInt().coerceAtLeast(0)
                val title = if (first) category.name else "${category.name} (suite)"
                when {
                    remaining.size <= fit -> {
                        column += PriceBlock(title, remaining)
                        used += gap + HEADING + remaining.size * ROW
                        remaining = emptyList()
                    }
                    remaining.size <= emptyColumnRows || fit < 2 -> closeColumn()
                    else -> {
                        column += PriceBlock(title, remaining.take(fit))
                        remaining = remaining.drop(fit)
                        first = false
                        closeColumn()
                    }
                }
            }
        }
        closeColumn()
        if (page.isNotEmpty()) pages += page
        return pages
    }
}
