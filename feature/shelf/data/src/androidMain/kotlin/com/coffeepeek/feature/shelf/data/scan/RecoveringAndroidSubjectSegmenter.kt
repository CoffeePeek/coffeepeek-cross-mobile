package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Installed GMS modules can still fail at inference; retain the local engine for that application lifetime. */
internal class RecoveringAndroidSubjectSegmenter(
    private val native: () -> AndroidSubjectSegmenter?,
    private val fallback: AndroidSubjectSegmenter,
    private val onFailure: (String, Exception) -> Unit = { _, _ -> },
) : AndroidSubjectSegmenter {
    @Volatile private var useFallback = false

    override suspend fun readiness(): BagScannerReadiness = usingSubject("readiness") { it.readiness() }

    override suspend fun prepare(progress: (Long, Long) -> Unit) {
        usingSubject("prepare") { it.prepare(progress) }
    }

    override suspend fun probability(image: PackImage): FloatArray = usingSubject("inference") {
        it.probability(image).checkedSubjectMask(image)
    }

    override suspend fun subjects(image: PackImage): List<FloatArray> = usingSubject("inference") {
        it.subjects(image).checkedSubjectMasks(image)
    }

    private suspend fun <T> usingSubject(stage: String, operation: suspend (AndroidSubjectSegmenter) -> T): T {
        currentCoroutineContext().ensureActive()
        if (useFallback) return operation(fallback)
        try {
            val preferred = native()
            if (preferred != null) return operation(preferred)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            currentCoroutineContext().ensureActive()
            if (failure is BagScanFailure && failure.issue == BagScanIssue.OutOfMemory) throw failure
            useFallback = true
            onFailure(stage, failure)
        }
        return operation(fallback)
    }
}
