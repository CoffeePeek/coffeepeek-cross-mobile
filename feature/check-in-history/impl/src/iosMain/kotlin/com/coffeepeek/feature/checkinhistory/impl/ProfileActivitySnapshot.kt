package com.coffeepeek.feature.checkinhistory.impl

import com.coffeepeek.core.designsystem.component.coffeePeekStreakSegments
import com.coffeepeek.feature.checkinhistory.api.ProfileHistoryStreak
import com.coffeepeek.feature.checkinhistory.domain.model.HistoryMonth
import com.coffeepeek.feature.checkinhistory.impl.ui.data.historyStreakRange
import com.coffeepeek.feature.checkinhistory.impl.ui.compose.model.CombinedHistoryState
import com.coffeepeek.feature.checkinhistory.impl.ui.data.historyCalendarPhotos
import com.coffeepeek.feature.checkinhistory.impl.ui.data.profileHistoryDates

class ProfileActivitySnapshot internal constructor(state: CombinedHistoryState, expanded: Boolean,
    streak: ProfileHistoryStreak? = null) {
    private val range = streak?.let { historyStreakRange(state.today, it.days, it.checkedInToday) }
    /** 0 hides the streak chip. */
    val streakDays = if (range == null) 0 else streak?.days ?: 0
    /** The streak still needs today's check-in. */
    val streakPending = range != null && streak?.checkedInToday == false
    val year = state.month.year
    val month = state.month.month
    val today = state.today
    val canGoNext = state.canGoNextMonth
    val canGoPrevious = state.month != HistoryMonth(1, 1)
    val loading = state.shopCalendar.isLoading || state.homeCalendar.isLoading
    val failed = state.isCalendarUnavailable || state.shopCalendar.hasError || state.homeCalendar.hasError
    val selected = state.selectedDate
    val days = profileHistoryDates(today, state.month, state.selectedDate, expanded).chunked(7).flatMap { week ->
        val segments = coffeePeekStreakSegments(week.map { it != null && range != null && it in range })
        week.mapIndexed { index, date -> ProfileActivityDay(date, state, segments[index]?.name?.lowercase()) }
    }
}

/** [streakSegment] is "single", "start", "middle", "end" or null, joining streak days within one row. */
class ProfileActivityDay internal constructor(val date: String?, calendar: CombinedHistoryState, val streakSegment: String? = null) {
    val homeCount = date?.let { calendar.homeCalendar.content[it] } ?: 0
    val shopCount = date?.let { calendar.shopCalendar.content[it].orEmpty().size.toLong() } ?: 0L
    val photo = date?.let { historyCalendarPhotos(calendar, it, maxPhotos = 1).firstOrNull()?.url }
    val selected = date != null && calendar.selectedDate == date
    val today = date == calendar.today
    val enabled = date != null && date <= calendar.today
}
