package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import java.nio.FloatBuffer
import kotlin.test.*

class MlKitSubjectConfidenceTest {
    @Test fun confidenceRemainsUprightRowMajorAndIndependentOfNativeBuffer() {
        val buffer = FloatBuffer.wrap(floatArrayOf(0f, .1f, .2f, .7f, .8f, 1f))
        buffer.position(4)
        val copied = copySubjectConfidence(buffer, 6)
        buffer.put(0, 1f)
        assertContentEquals(floatArrayOf(0f, .1f, .2f, .7f, .8f, 1f), copied)
        assertEquals(4, buffer.position())
    }

    @Test fun absentOrWrongSizedMasksCannotReachThePipeline() {
        assertFailsWith<BagScanFailure> { copySubjectConfidence(null, 4) }
        assertFailsWith<BagScanFailure> { copySubjectConfidence(FloatBuffer.wrap(floatArrayOf(1f, 0f)), 4) }
        assertFailsWith<BagScanFailure> { copySubjectConfidence(FloatBuffer.wrap(floatArrayOf(1f)), 0) }
    }

    @Test fun malformedConfidenceCannotSilentlyBecomeForeground() {
        for (value in listOf(Float.NaN, Float.POSITIVE_INFINITY, -.1f, 1.1f)) {
            assertFailsWith<BagScanFailure> { copySubjectConfidence(FloatBuffer.wrap(floatArrayOf(value)), 1) }
        }
    }
}
