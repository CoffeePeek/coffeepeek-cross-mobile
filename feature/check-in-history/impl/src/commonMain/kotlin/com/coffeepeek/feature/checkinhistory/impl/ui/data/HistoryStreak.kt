package com.coffeepeek.feature.checkinhistory.impl.ui.data

/** Inclusive ISO date range of the current streak; ISO dates compare correctly as strings. */
internal data class HistoryStreakRange(val start: String, val end: String) {
    operator fun contains(date: String): Boolean = date in start..end
}

/** A streak not yet extended today still ends yesterday and stays alive until midnight. */
internal fun historyStreakRange(today: String, days: Int, checkedInToday: Boolean): HistoryStreakRange? {
    if (days <= 0) return null
    val end = if (checkedInToday) today else shiftActivityDate(today, -1)
    var start = end
    var left = days - 1
    while (left > 0) {
        val step = minOf(7, left)
        start = shiftActivityDate(start, -step)
        left -= step
    }
    return HistoryStreakRange(start, end)
}
