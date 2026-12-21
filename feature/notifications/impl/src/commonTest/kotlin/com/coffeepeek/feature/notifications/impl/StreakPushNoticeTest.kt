package com.coffeepeek.feature.notifications.impl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StreakPushNoticeTest {
    private val payload = mapOf("type" to "check_in_streak", "userId" to "user", "day" to "2026-12-21",
        "days" to "3", "deadline" to "1797897600", "stage" to "3", "title" to "3 days in a row", "body" to "Until midnight")

    @Test fun serverPhaseAndDeadlineArePreserved() {
        val notice = assertNotNull(StreakPushNotice.parse(payload))
        assertEquals(3, notice.days)
        assertEquals(StreakPushStage.LastHour, notice.stage)
        assertEquals(1797897600L, notice.deadlineSeconds)
    }

    @Test fun rejectsMalformedOrUnrelatedPushes() {
        assertNull(StreakPushNotice.parse(payload + ("type" to "general")))
        assertNull(StreakPushNotice.parse(payload + ("stage" to "8")))
        assertNull(StreakPushNotice.parse(payload + ("deadline" to Long.MAX_VALUE.toString())))
        assertNull(StreakPushNotice.parse(payload + ("days" to "0")))
        assertNull(StreakPushNotice.parse(payload - "userId"))
    }

    @Test fun cancellationCanCarryZeroDays() {
        val notice = assertNotNull(StreakPushNotice.parse(payload + mapOf("stage" to "5", "days" to "0")))
        assertEquals(StreakPushStage.Cancel, notice.stage)
    }
}
