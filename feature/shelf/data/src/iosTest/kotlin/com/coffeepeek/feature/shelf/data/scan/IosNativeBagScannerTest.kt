package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class IosNativeBagScannerTest {
    @Test fun basicPreparationRequiresNoModelSourceOrDownload() = runTest {
        val scanner = scannerWithUnavailableModelSources()
        val expected = if (visionSegmentationAvailable()) BagScannerReadiness.Ready else BagScannerReadiness.Disabled
        assertEquals(expected, scanner.readiness())
        var downloadReported = false
        val result = scanner.prepare { _, _ -> downloadReported = true }
        assertEquals(visionSegmentationAvailable(), result.isSuccess)
        assertFalse(downloadReported)
    }

    @Test fun originalPhotoWorksWithoutModelsOrVisionInference() = runTest {
        val result = scannerWithUnavailableModelSources().scan(photo(), options = BagScanOptions(mode = BagScanMode.Original)).getOrThrow()
        assertEquals(PackModerationStatus.Accepted, result.moderation.status)
        assertEquals(24 to 40, result.cardWidth to result.cardHeight)
        assertEquals("image/jpeg", assertNotNull(result.card).contentType)
    }

    @Test fun manualCropWorksWithoutModelsOrVisionInference() = runTest {
        val frame = BagScanFrame(listOf(.25f to .25f, .75f to .25f, .75f to .75f, .25f to .75f))
        val result = scannerWithUnavailableModelSources().scan(photo(), options = BagScanOptions(BagScanMode.Manual, frame)).getOrThrow()
        assertEquals(PackModerationStatus.Accepted, result.moderation.status)
        assertEquals(12 to 20, result.cardWidth to result.cardHeight)
        assertEquals(frame, result.frame)
    }

    private fun photo(): ByteArray = IosPackImaging.jpeg(PackImage(24, 40, IntArray(24 * 40) { 0xFF98663D.toInt() }), 90)

    private fun scannerWithUnavailableModelSources() = createIosBagScanner(
        IosBagScannerModel("unused-u2net.onnx", 1, "unavailable", "invalid://unused-segmentation"),
        IosBagScannerModel("unused-migan.onnx", 1, "unavailable", "invalid://unused-repair"),
    )
}
