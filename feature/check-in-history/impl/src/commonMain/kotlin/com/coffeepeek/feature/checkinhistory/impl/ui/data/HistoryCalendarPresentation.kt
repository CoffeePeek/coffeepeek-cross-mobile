package com.coffeepeek.feature.checkinhistory.impl.ui.data

import com.coffeepeek.feature.checkinhistory.domain.model.HistoryDrink
import com.coffeepeek.feature.checkinhistory.domain.model.HistoryMonth

/** Monday-first presentation grid, with no platform clock or query-bound calculations. */
internal fun historyCalendarCells(month: HistoryMonth): List<Int?> {
    val offsets = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
    val year = if (month.month < 3) month.year - 1 else month.year
    val sundayFirst = (year + year / 4 - year / 100 + year / 400 + offsets[month.month - 1] + 1) % 7
    val leading = (sundayFirst + 6) % 7
    val cells = List(leading) { null } + (1..month.daysInMonth).toList()
    return cells + List((7 - cells.size % 7) % 7) { null }
}

internal fun HistoryDrink?.displayName(language: String): String? = this?.let {
    it.customName?.takeIf(String::isNotBlank) ?: if (language == "en") {
        it.nameEn?.takeIf(String::isNotBlank) ?: it.nameRu?.takeIf(String::isNotBlank)
    } else it.nameRu?.takeIf(String::isNotBlank) ?: it.nameEn?.takeIf(String::isNotBlank)
}

/** The Russian and Belarusian three-form count rule (one, few, many); English labels choose their own form. */
internal fun historyCountForm(count: Int): Int = when {
    count % 100 in 11..14 -> 2
    count % 10 == 1 -> 0
    count % 10 in 2..4 -> 1
    else -> 2
}
