package com.coffeepeek.feature.shop.impl.ui.data

/** The app owns timezone/date-picker conversion; shared Compose never uses platform APIs. */
interface ShopCheckInDateFormatter {
    fun label(visitedAtIso: String): String
    fun pickerMillis(visitedAtIso: String): Long?
    fun visitInstant(pickerMillis: Long): String
    fun visitInstant(pickerMillis: Long, referenceIso: String): String = visitInstant(pickerMillis)
    fun nowMillis(): Long
    /** The instant a new check-in starts from: the current moment itself, so a visit made now is not dated to the start of the day. */
    fun nowVisitInstant(): String
}
