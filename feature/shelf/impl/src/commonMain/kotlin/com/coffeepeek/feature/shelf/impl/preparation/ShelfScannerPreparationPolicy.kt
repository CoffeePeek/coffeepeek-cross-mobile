package com.coffeepeek.feature.shelf.impl.preparation

import com.coffeepeek.feature.shelf.api.ShelfScannerPreparation
import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Segmentation and optional repair are independent: a failed or slow repair never blocks the base capability. */
internal class ShelfScannerPreparationPolicy(private val scanner: BagScanner) : ShelfScannerPreparation {
    override suspend fun prepare() {
        coroutineScope {
            listOf(async { prepareCapability(repair = false) }, async { prepareCapability(repair = true) }).awaitAll()
        }
    }

    private suspend fun prepareCapability(repair: Boolean) {
        for (retryDelay in listOf(0L, 5_000L, 20_000L)) {
            if (retryDelay > 0) delay(retryDelay)
            if (!attempt(repair)) return
        }
    }

    /** True means a transient failure; false means ready, disabled or a non-retryable failure. */
    private suspend fun attempt(repair: Boolean): Boolean {
        return try {
            withTimeoutOrNull(180_000L) {
                if (scanner.readiness(repair) !is BagScannerReadiness.NeedsDownload) return@withTimeoutOrNull false
                scanner.prepare(repair).exceptionOrNull()?.let(::retryable) ?: false
            } ?: true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            retryable(failure)
        }
    }

    private fun retryable(failure: Throwable): Boolean {
        if (failure is CancellationException) throw failure
        if (failure !is BagScanFailure) return true
        return failure.issue in setOf(BagScanIssue.ModelDownload, BagScanIssue.ModelMissing, BagScanIssue.Failed)
    }
}
