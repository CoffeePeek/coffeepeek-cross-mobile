package com.coffeepeek.core.designsystem.component

import com.coffeepeek.core.designsystem.component.CoffeePeekStreakSegment.End
import com.coffeepeek.core.designsystem.component.CoffeePeekStreakSegment.Middle
import com.coffeepeek.core.designsystem.component.CoffeePeekStreakSegment.Single
import com.coffeepeek.core.designsystem.component.CoffeePeekStreakSegment.Start
import kotlin.test.Test
import kotlin.test.assertEquals

class CoffeePeekStreakTest {
    @Test fun adjacentDaysJoinIntoOneBandAndLoneDaysStandAlone() {
        val flags = listOf(true, true, true, false, true, false, true)
        assertEquals(listOf(Start, Middle, End, null, Single, null, Single), coffeePeekStreakSegments(flags))
    }
}
