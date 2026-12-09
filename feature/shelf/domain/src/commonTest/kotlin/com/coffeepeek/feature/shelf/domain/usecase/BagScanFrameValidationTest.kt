package com.coffeepeek.feature.shelf.domain.usecase

import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BagScanFrameValidationTest {
    @Test fun anUprightOrSkewedClockwiseFrameIsValid() {
        assertTrue(valid(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f))
        assertTrue(valid(.2f to .1f, .8f to .2f, .9f to .9f, .1f to .8f))
    }

    @Test fun crossedReversedOrDegenerateFramesAreInvalid() {
        assertFalse(valid(0f to 0f, 1f to 1f, 1f to 0f, 0f to 1f))
        assertFalse(valid(0f to 0f, 0f to 1f, 1f to 1f, 1f to 0f))
        assertFalse(valid(.5f to .5f, .51f to .5f, .51f to .51f, .5f to .51f))
    }

    @Test fun nonFiniteOrOutsideCoordinatesAreInvalid() {
        assertFalse(valid(Float.NaN to 0f, 1f to 0f, 1f to 1f, 0f to 1f))
        assertFalse(valid(-.1f to 0f, 1f to 0f, 1f to 1f, 0f to 1f))
        assertFalse(valid(0f to 0f, 1f to 0f, 1f to 1f))
    }

    private fun valid(vararg points: Pair<Float, Float>) = isValidBagScanFrame(BagScanFrame(points.toList()))
}
