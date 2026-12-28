package com.coffeepeek.feature.loyalty.impl.ui

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** 14:05:09, the running clock of a live screen. */
fun loyaltyClock(now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String =
    now.toLocalDateTime(zone).let { "${it.time()}:${it.second.two()}" }

/** 14:05 today, otherwise 28.12 14:05. */
fun loyaltyMoment(at: Instant, now: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val moment = at.toLocalDateTime(zone)
    return if (moment.date == now.toLocalDateTime(zone).date) moment.time()
    else "${moment.day.two()}.${moment.month.number.two()} ${moment.time()}"
}

private fun LocalDateTime.time() = "${hour.two()}:${minute.two()}"
private fun Int.two() = toString().padStart(2, '0')
