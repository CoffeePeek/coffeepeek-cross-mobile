package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class RecoveringAndroidSubjectSegmenterTest {
    private val image = PackImage(2, 2, IntArray(4))
    private val native = RecoverySubject()
    private val fallback = RecoverySubject()
    private val failures = mutableListOf<String>()
    private val segmenter = RecoveringAndroidSubjectSegmenter({ native }, fallback) { stage, _ -> failures += stage }

    @Test fun recoveringAdapterForwardsIndividualObjectsWithoutMergingOrCallingTheAggregatePath() = runTest {
        val first = floatArrayOf(1f,0f,0f,0f)
        val second = floatArrayOf(0f,0f,0f,1f)
        val instances = object : AndroidSubjectSegmenter by native {
            override suspend fun probability(image: PackImage): FloatArray = error("Aggregate path")
            override suspend fun subjects(image: PackImage) = listOf(first, second)
        }
        val recovering = RecoveringAndroidSubjectSegmenter({ instances }, fallback)
        val result = recovering.subjects(image)
        assertEquals(2, result.size)
        assertSame(first, result[0])
        assertSame(second, result[1])
        assertEquals(0, fallback.scanned)
    }

    @Test fun healthyNativeNeverReadsDownloadsOrRunsTheFallback() = runTest {
        assertEquals(BagScannerReadiness.Ready, segmenter.readiness())
        segmenter.prepare { _, _ -> }
        assertContentEquals(native.mask, segmenter.probability(image))
        assertEquals(0, fallback.checked + fallback.prepared + fallback.scanned)
        assertTrue(failures.isEmpty())
    }

    @Test fun installedButUnusableNativeEngineFallsBackAndStaysOnLocalUntilRestart() = runTest {
        native.failure = IllegalStateException("Cannot initialize runtime")
        assertContentEquals(fallback.mask, segmenter.probability(image))
        native.failure = null
        segmenter.readiness()
        segmenter.prepare { _, _ -> }
        segmenter.probability(image)
        assertEquals(1, native.scanned)
        assertEquals(0, native.checked + native.prepared)
        assertEquals(2, fallback.scanned)
        assertEquals(listOf("inference"), failures)
    }

    @Test fun missingFallbackRequestsPreparationInsteadOfRepeatingNativeFailure() = runTest {
        native.failure = IllegalStateException("Runtime failed")
        fallback.missing = true
        val error = assertFailsWith<BagScanFailure> { segmenter.probability(image) }
        assertEquals(BagScanIssue.ModelMissing, error.issue)
        assertEquals(BagScannerReadiness.NeedsDownload(10), segmenter.readiness())
        segmenter.prepare { _, _ -> }
        assertContentEquals(fallback.mask, segmenter.probability(image))
        assertEquals(1, native.scanned)
        assertEquals(1, fallback.prepared)
    }

    @Test fun malformedNativeMaskUsesLocalInsteadOfFailingTheWholePhoto() = runTest {
        native.mask = floatArrayOf(1f)
        assertContentEquals(fallback.mask, segmenter.probability(image))
        assertEquals(listOf("inference"), failures)
    }

    @Test fun readinessAndClientConstructionFailuresCanUseTheLocalScanner() = runTest {
        native.failure = IllegalStateException("Service failed")
        fallback.missing = true
        assertEquals(BagScannerReadiness.NeedsDownload(10), segmenter.readiness())
        val brokenFactory = RecoveringAndroidSubjectSegmenter({ error("Factory failed") }, fallback)
        assertEquals(BagScannerReadiness.NeedsDownload(10), brokenFactory.readiness())
        assertEquals(listOf("readiness"), failures)
    }

    @Test fun cancellationAndMemoryFailuresNeverDownloadOrInvokeTheFallback() = runTest {
        for (error in listOf(CancellationException("Cancelled"), BagScanFailure(BagScanIssue.OutOfMemory))) {
            native.failure = error
            assertSame(error, assertFails { segmenter.probability(image) })
        }
        assertEquals(0, fallback.checked + fallback.prepared + fallback.scanned)
        assertTrue(failures.isEmpty())
    }

    @Test fun rawOutOfMemoryIsPreserved() = runTest {
        val exhausted = object : AndroidSubjectSegmenter by native {
            override suspend fun probability(image: PackImage): FloatArray = throw OutOfMemoryError()
        }
        val recovering = RecoveringAndroidSubjectSegmenter({ exhausted }, fallback)
        assertFailsWith<OutOfMemoryError> { recovering.probability(image) }
        assertEquals(0, fallback.checked + fallback.prepared + fallback.scanned)
    }

    @Test fun localFailureIsNotRetriedOrReportedAsANativeFailure() = runTest {
        fallback.failure = IllegalStateException("Local file unavailable")
        val localOnly = RecoveringAndroidSubjectSegmenter({ null }, fallback) { stage, _ -> failures += stage }
        assertSame(fallback.failure, assertFailsWith<IllegalStateException> { localOnly.probability(image) })
        assertEquals(1, fallback.scanned)
        assertTrue(failures.isEmpty())
    }
}

private class RecoverySubject : AndroidSubjectSegmenter {
    var checked = 0
    var prepared = 0
    var scanned = 0
    var missing = false
    var failure: Exception? = null
    var mask = floatArrayOf(0f, .8f, .9f, 0f)

    override suspend fun readiness(): BagScannerReadiness {
        checked++
        failure?.let { throw it }
        return if (missing) BagScannerReadiness.NeedsDownload(10) else BagScannerReadiness.Ready
    }

    override suspend fun prepare(progress: (Long, Long) -> Unit) {
        prepared++
        failure?.let { throw it }
        missing = false
        progress(10, 10)
    }

    override suspend fun probability(image: PackImage): FloatArray {
        scanned++
        failure?.let { throw it }
        if (missing) throw BagScanFailure(BagScanIssue.ModelMissing)
        return mask
    }
}
