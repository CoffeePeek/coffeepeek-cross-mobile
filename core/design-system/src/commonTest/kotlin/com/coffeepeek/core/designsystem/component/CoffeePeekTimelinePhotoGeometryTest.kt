package com.coffeepeek.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoffeePeekTimelinePhotoGeometryTest {
    @Test fun missingOrInvalidGeometryUsesTheSamePortraitFrameAsAnUnmeasuredPhoto() {
        listOf(null, 0f, -1f, Float.NaN, Float.POSITIVE_INFINITY).forEach { ratio ->
            assertNull(coffeePeekTimelinePhotoAspectRatio(ratio))
            assertEquals(0.75f, coffeePeekTimelinePhotoFrameRatio(ratio))
        }
    }

    @Test fun knownPhotoShapesKeepTheirFrameAndTheExistingTallPhotoCropLimit() {
        assertEquals(0.75f, coffeePeekTimelinePhotoFrameRatio(0.75f))
        assertEquals(1f, coffeePeekTimelinePhotoFrameRatio(1f))
        assertEquals(16f / 9f, coffeePeekTimelinePhotoFrameRatio(16f / 9f))
        assertEquals(0.5f, coffeePeekTimelinePhotoAspectRatio(0.5f))
        assertEquals(0.75f, coffeePeekTimelinePhotoFrameRatio(0.5f))
        assertEquals(16f, coffeePeekTimelinePhotoFrameRatio(20f))
    }
}
