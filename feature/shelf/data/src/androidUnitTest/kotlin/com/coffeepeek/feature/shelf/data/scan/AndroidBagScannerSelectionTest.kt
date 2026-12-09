package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.*

class AndroidBagScannerSelectionTest {
    private val directory = Files.createTempDirectory("shelf-segmentation").toFile()
    private val fetched = mutableListOf<String>()
    private val native = FakeAndroidSubjectSegmenter()
    private val models = BagScannerModels(directory, model("u2net", 10), model("migan", 20))

    @AfterTest fun cleanUp() { directory.deleteRecursively() }

    @Test fun graphResolutionDoesNotResolveContextModelsOrNativeClients() {
        createAndroidBagScanner({ error("Factory accessed Android Context") }, model("segmenter", 10), model("repair", 20))
        AndroidBagScanner(store = { error("Files accessed during graph resolution") },
            native = { error("GMS accessed during graph resolution") })
    }

    @Test fun gmsPreparationUsesOnlyNativeModuleAndDoesNotFetchOnnxModels() = runTest {
        val scanner = AndroidBagScanner({ models }, { native })
        assertEquals(BagScannerReadiness.NeedsDownload(0), scanner.readiness())
        scanner.prepare { _, _ -> }.getOrThrow()
        assertEquals(BagScannerReadiness.Ready, scanner.readiness())
        assertEquals(1, native.prepared)
        assertTrue(fetched.isEmpty())
    }

    @Test fun noGmsFallbackRequiresExplicitPreparation() = runTest {
        val scanner = AndroidBagScanner({ models }, { null })
        assertEquals(BagScannerReadiness.NeedsDownload(10), scanner.readiness())
        assertTrue(fetched.isEmpty())
        scanner.prepare { _, _ -> }.getOrThrow()
        assertEquals(listOf("u2net"), fetched)
        assertEquals(BagScannerReadiness.Ready, scanner.readiness())
    }

    @Test fun aReadyNativeModuleIsNotPreparedAgainByAnotherCaller() = runTest {
        val scanner = AndroidBagScanner({ models }, { native })
        scanner.prepare().getOrThrow()
        scanner.prepare().getOrThrow()
        assertEquals(1, native.prepared)
        assertTrue(fetched.isEmpty())
    }

    @Test fun sandboxNeverQueriesOrDownloadsGoogleModules() = runTest {
        val scanner = AndroidBagScanner({ models }, { error("Sandbox touched GMS") }, preferPlatformSegmenter = false)
        assertEquals(BagScannerReadiness.NeedsDownload(10), scanner.readiness())
        scanner.prepare { _, _ -> }.getOrThrow()
        assertEquals(listOf("u2net"), fetched)
    }

    @Test fun optionalRepairDoesNotPrepareNativeSegmentationOrFallback() = runTest {
        val scanner = AndroidBagScanner({ models }, { error("Repair queried GMS") })
        assertEquals(BagScannerReadiness.NeedsDownload(20), scanner.readiness(repair = true))
        scanner.prepare(repair = true) { _, _ -> }.getOrThrow()
        assertEquals(listOf("migan"), fetched)
    }

    @Test fun failedNativePreparationAutomaticallyPreparesTheLocalScanner() = runTest {
        native.failure = IllegalStateException("Unavailable service")
        val scanner = AndroidBagScanner({ models }, { native })
        scanner.prepare { _, _ -> }.getOrThrow()
        assertEquals(listOf("u2net"), fetched)
        assertEquals(BagScannerReadiness.Ready, scanner.readiness())
    }

    @Test fun nativeCancellationIsNotConvertedIntoAnErrorOrFallback() = runTest {
        native.failure = CancellationException("Cancelled")
        val scanner = AndroidBagScanner({ models }, { native })
        assertFailsWith<CancellationException> { scanner.prepare { _, _ -> } }
        assertTrue(fetched.isEmpty())
    }

    private fun model(name: String, size: Int): BagScannerModel {
        val bytes = ByteArray(size) { 1 }
        val checksum = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return BagScannerModel(name, size.toLong(), checksum, BagScannerModelSource { _, file, progress ->
            fetched += name
            file.writeBytes(bytes)
            progress(size.toLong())
        })
    }
}

private class FakeAndroidSubjectSegmenter : AndroidSubjectSegmenter {
    var prepared = 0
    var failure: Exception? = null
    override suspend fun readiness() = if (prepared == 0) BagScannerReadiness.NeedsDownload(0) else BagScannerReadiness.Ready
    override suspend fun prepare(progress: (Long, Long) -> Unit) {
        failure?.let { throw it }
        prepared++
        progress(10, 10)
    }
    override suspend fun probability(image: PackImage): FloatArray = error("No inference in readiness tests")
}
