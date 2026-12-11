package com.coffeepeek.feature.shelf.impl.preparation

import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.impl.createShelfScannerPreparation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ShelfScannerPreparationPolicyTest {
    @Test fun constructionDoesNotReadReadinessOrPrepareModels() {
        val scanner = PreparationScanner()
        createShelfScannerPreparation(scanner)
        assertTrue(scanner.checked.isEmpty())
        assertTrue(scanner.prepared.isEmpty())
    }

    @Test fun readyAndDisabledCapabilitiesDoNotDownload() = runTest {
        val scanner = PreparationScanner()
        scanner.read = { if (it) BagScannerReadiness.Disabled else BagScannerReadiness.Ready }
        createShelfScannerPreparation(scanner).prepare()
        assertEquals(setOf(false, true), scanner.checked.toSet())
        assertTrue(scanner.prepared.isEmpty())
    }

    @Test fun baseAndRepairStartIndependentlyAndBothAreAwaited() = runTest {
        val scanner = PreparationScanner()
        val base = CompletableDeferred<Unit>()
        val repair = CompletableDeferred<Unit>()
        scanner.install = { (if (it) repair else base).await(); Result.success(Unit) }
        val job = launch { createShelfScannerPreparation(scanner).prepare() }
        runCurrent()
        assertEquals(setOf(false, true), scanner.prepared.toSet())
        base.complete(Unit)
        runCurrent()
        assertTrue(job.isActive)
        repair.complete(Unit)
        job.join()
    }

    @Test fun transientFailureUsesBoundedExponentialDelaysWithoutRepeatingReadyRepair() = runTest {
        val scanner = baseOnlyScanner()
        val attempts = mutableListOf<Long>()
        scanner.install = { attempts += testScheduler.currentTime; downloadFailure() }
        createShelfScannerPreparation(scanner).prepare()
        assertEquals(listOf(0L, 5_000L, 25_000L), attempts)
        assertEquals(listOf(false, false, false), scanner.prepared)
    }

    @Test fun completedBackgroundWorkIsRecheckedBeforeRetryingDownload() = runTest {
        val scanner = baseOnlyScanner()
        scanner.install = {
            scanner.read = { BagScannerReadiness.Ready }
            downloadFailure()
        }
        createShelfScannerPreparation(scanner).prepare()
        assertEquals(listOf(false), scanner.prepared)
        assertEquals(5_000L, testScheduler.currentTime)
    }

    @Test fun nonTransientFailureDoesNotRetryAndRepairStillCompletes() = runTest {
        val scanner = PreparationScanner()
        scanner.install = { if (it) Result.success(Unit) else Result.failure(BagScanFailure(BagScanIssue.OutOfMemory)) }
        createShelfScannerPreparation(scanner).prepare()
        assertEquals(setOf(false, true), scanner.prepared.toSet())
        assertEquals(2, scanner.prepared.size)
        assertEquals(0L, testScheduler.currentTime)
    }

    @Test fun timeoutCancelsEachAttemptAndStopsAfterThreeAttempts() = runTest {
        val scanner = baseOnlyScanner()
        var cancelled = 0
        scanner.install = { try { awaitCancellation() } finally { cancelled++ } }
        createShelfScannerPreparation(scanner).prepare()
        assertEquals(3, scanner.prepared.size)
        assertEquals(3, cancelled)
        assertEquals(565_000L, testScheduler.currentTime)
    }

    @Test fun rootCancellationStopsBothCapabilitiesWithoutRetry() = runTest {
        val scanner = PreparationScanner()
        var cancelled = 0
        scanner.install = { try { awaitCancellation() } finally { cancelled++ } }
        val job = launch { createShelfScannerPreparation(scanner).prepare() }
        runCurrent()
        job.cancelAndJoin()
        assertEquals(2, cancelled)
        assertEquals(2, scanner.prepared.size)
        assertEquals(0L, testScheduler.currentTime)
    }

    @Test fun resultCancellationIsPreservedInsteadOfRetried() = runTest {
        val scanner = baseOnlyScanner()
        scanner.install = { Result.failure(CancellationException("Cancelled")) }
        assertFailsWith<CancellationException> { createShelfScannerPreparation(scanner).prepare() }
        assertEquals(listOf(false), scanner.prepared)
        assertEquals(0L, testScheduler.currentTime)
    }

    @Test fun readinessFailureIsBoundedAndDoesNotStopTheOtherCapability() = runTest {
        val scanner = PreparationScanner()
        scanner.read = { if (it) BagScannerReadiness.NeedsDownload(10) else error("Temporary service failure") }
        createShelfScannerPreparation(scanner).prepare()
        assertEquals(3, scanner.checked.count { !it })
        assertEquals(listOf(true), scanner.prepared)
    }
}

private fun baseOnlyScanner() = PreparationScanner().apply {
    read = { if (it) BagScannerReadiness.Ready else BagScannerReadiness.NeedsDownload(0) }
}

private fun downloadFailure(): Result<Unit> = Result.failure(BagScanFailure(BagScanIssue.ModelDownload))

private class PreparationScanner : BagScanner {
    val checked = mutableListOf<Boolean>()
    val prepared = mutableListOf<Boolean>()
    var read: suspend (Boolean) -> BagScannerReadiness = { BagScannerReadiness.NeedsDownload(0) }
    var install: suspend (Boolean) -> Result<Unit> = { Result.success(Unit) }

    override suspend fun readiness(repair: Boolean): BagScannerReadiness {
        checked += repair
        return read(repair)
    }

    override suspend fun prepare(repair: Boolean, onProgress: (Long, Long) -> Unit): Result<Unit> {
        prepared += repair
        return install(repair)
    }

    override suspend fun scan(photo: ByteArray, onStage: (BagScanStage) -> Unit, onFront: (BagScanFrame) -> Unit,
        options: BagScanOptions): Result<BagScanResult> = error("Startup must not process a photo")
}
