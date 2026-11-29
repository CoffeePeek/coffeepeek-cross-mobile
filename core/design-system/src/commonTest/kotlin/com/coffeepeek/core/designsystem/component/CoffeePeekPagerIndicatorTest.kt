package com.coffeepeek.core.designsystem.component

import kotlin.test.*

class CoffeePeekPagerIndicatorTest {
    @Test fun finiteCarouselCanSelectBothEndsWithoutWrappingOutsideItsPages() {
        for (current in 0..3) for (selected in 0..3) {
            assertEquals(selected, coffeePeekNearestIndicatorPage(current, selected, 4, 4))
        }
    }

    @Test fun loopingOnboardingChoosesNearestOccurrenceAndRespectsEndBounds() {
        assertEquals(9, coffeePeekNearestIndicatorPage(10, 4, 5, Int.MAX_VALUE))
        assertEquals(11, coffeePeekNearestIndicatorPage(10, 1, 5, Int.MAX_VALUE))
        for (current in listOf(0, Int.MAX_VALUE - 1)) for (selected in 0..4) {
            val page = coffeePeekNearestIndicatorPage(current, selected, 5, Int.MAX_VALUE)
            assertTrue(page in 0 until Int.MAX_VALUE)
            assertEquals(selected, page % 5)
        }
    }
}
