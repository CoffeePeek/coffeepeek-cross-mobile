package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class PackSubjectMaskTest {
    private val image = PackImage(2, 2, IntArray(4))

    @Test fun normalizedConfidenceValuesKeepTheirPixelOrder() {
        val values = floatArrayOf(0f, .25f, .75f, 1f)
        assertSame(values, values.checkedSubjectMask(image))
    }

    @Test fun invalidConfidenceOrBufferSizeIsRejected() {
        val masks = listOf(
            floatArrayOf(0f, 1f),
            floatArrayOf(0f, 0f, 0f, 0f, 0f),
            floatArrayOf(Float.NaN, 0f, 0f, 0f),
            floatArrayOf(Float.POSITIVE_INFINITY, 0f, 0f, 0f),
            floatArrayOf(-.1f, 0f, 0f, 0f),
            floatArrayOf(1.1f, 0f, 0f, 0f),
        )
        masks.forEach { values -> assertFailsWith<BagScanFailure> { values.checkedSubjectMask(image) } }
    }
}
