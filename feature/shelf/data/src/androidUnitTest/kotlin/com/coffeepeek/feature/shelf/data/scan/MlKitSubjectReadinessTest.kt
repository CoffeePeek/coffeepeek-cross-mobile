package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness
import com.google.mlkit.common.sdkinternal.OptionalModuleUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class MlKitSubjectReadinessTest {
    private val module = FakeSubjectModuleCapability()
    private var created = 0
    private val segmenter = MlKitPackSubjectSegmenter(module) {
        created++
        error("Inference client created")
    }

    @Test fun constructionAndReadinessNeverConstructAnInferenceClient() = runTest {
        assertEquals(0, module.checked)
        assertEquals(0, created)
        assertEquals(BagScannerReadiness.NeedsDownload(0), segmenter.readiness())
        module.installed = true
        assertEquals(BagScannerReadiness.Ready, segmenter.readiness())
        assertEquals(2, module.checked)
        assertEquals(0, created)
    }

    @Test fun explicitPreparationOnlyRequestsTheModuleCapability() = runTest {
        val progress = mutableListOf<Pair<Long, Long>>()
        segmenter.prepare { done, total -> progress += done to total }
        assertEquals(1, module.prepared)
        assertEquals(listOf(10L to 10L), progress)
        assertEquals(0, created)
    }

    @Test fun unavailableModuleDoesNotReachAutoDownloadingClientConstructor() = runTest {
        val failure = assertFailsWith<BagScanFailure> { segmenter.probability(PackImage(1, 1, intArrayOf(0))) }
        assertEquals(BagScanIssue.ModelMissing, failure.issue)
        assertEquals(0, created)
        assertEquals(0, module.prepared)
    }

    @Test fun inferenceConstructionIsAfterConfirmedAvailability() = runTest {
        module.installed = true
        assertFailsWith<IllegalStateException> { segmenter.probability(PackImage(1, 1, intArrayOf(0))) }
        assertEquals(1, module.checked)
        assertEquals(1, created)
        assertEquals(0, module.prepared)
    }

    @Test fun availabilityFailureAndCancellationCannotTriggerClientConstruction() = runTest {
        for (error in listOf(IllegalStateException("Failed"), CancellationException("Cancelled"))) {
            module.failure = error
            assertFails { segmenter.readiness() }
            assertFails { segmenter.probability(PackImage(1, 1, intArrayOf(0))) }
        }
        assertEquals(0, created)
    }

    @Test fun readOnlyDescriptorMatchesThePinnedSdkFeature() {
        // Test-only SDK internals protect this external compatibility contract; production uses public types only.
        val expected = OptionalModuleUtils.FEATURE_SUBJECT_SEGMENTATION
        val actual = subjectModuleDescriptor.optionalFeatures.single()
        assertEquals(expected.name, actual.name)
        assertEquals(expected.version, actual.version)
    }
}

private class FakeSubjectModuleCapability : SubjectModuleCapability {
    var installed = false
    var checked = 0
    var prepared = 0
    var failure: Exception? = null
    override suspend fun available(): Boolean {
        failure?.let { throw it }
        checked++
        return installed
    }
    override suspend fun prepare(progress: (Long, Long) -> Unit) {
        prepared++
        installed = true
        progress(10, 10)
    }
}
