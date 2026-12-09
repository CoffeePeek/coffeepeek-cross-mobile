package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import kotlinx.cinterop.*
import kotlinx.coroutines.CancellationException
import platform.CoreVideo.*
import kotlin.test.*

@OptIn(ExperimentalForeignApi::class)
class VisionPackSubjectSegmenterTest {
    @Test fun maskKeepsTopLeftRowsAndSkipsPadding() = withMask(floatArrayOf(.1f, .2f, .3f, 99f, .7f, .8f, .9f, 99f)) { mask ->
        assertContentEquals(floatArrayOf(.1f, .2f, .3f, .7f, .8f, .9f), visionMaskProbability(mask, 3, 2))
    }

    @Test fun maskHasFiniteNormalizedConfidence() = withMask(floatArrayOf(-1f, .5f, 2f, 99f, Float.NaN, Float.POSITIVE_INFINITY, 1f, 99f)) { mask ->
        assertContentEquals(floatArrayOf(0f, .5f, 1f, 0f, 0f, 1f), visionMaskProbability(mask, 3, 2))
    }

    @Test fun unexpectedResolutionIsRejectedBeforeReadingPixels() = withMask(FloatArray(8)) { mask ->
        val failure = assertFailsWith<BagScanFailure> { visionMaskProbability(mask, 2, 3) }
        assertEquals(BagScanIssue.Failed, failure.issue)
    }

    @Test fun instanceLabelsAreNotMisreadAsFloatConfidence() = withMask(FloatArray(8), kCVPixelFormatType_OneComponent8) { mask ->
        val failure = assertFailsWith<BagScanFailure> { visionMaskProbability(mask, 3, 2) }
        assertEquals(BagScanIssue.Failed, failure.issue)
    }

    @Test fun cancellationDuringCopyIsRethrownAndTheBufferRemainsUsable() = withMask(FloatArray(8)) { mask ->
        var rows = 0
        assertFailsWith<CancellationException> {
            visionMaskProbability(mask, 3, 2) { if (++rows == 2) throw CancellationException("cancelled") }
        }
        assertEquals(2, rows)
        assertContentEquals(FloatArray(6), visionMaskProbability(mask, 3, 2))
    }
}

/** A deliberately padded 3 x 2 mask, pinned until the pixel buffer has been released. */
@OptIn(ExperimentalForeignApi::class)
private fun withMask(values: FloatArray, format: UInt = kCVPixelFormatType_OneComponent32Float, use: (CVPixelBufferRef) -> Unit) {
    values.usePinned { pixels ->
        memScoped {
            val output = alloc<CVPixelBufferRefVar>()
            assertEquals(kCVReturnSuccess, CVPixelBufferCreateWithBytes(null, 3u, 2u, format, pixels.addressOf(0), 16u, null, null, null, output.ptr))
            val buffer = assertNotNull(output.value)
            try {
                use(buffer)
            } finally {
                CVPixelBufferRelease(buffer)
            }
        }
    }
}
