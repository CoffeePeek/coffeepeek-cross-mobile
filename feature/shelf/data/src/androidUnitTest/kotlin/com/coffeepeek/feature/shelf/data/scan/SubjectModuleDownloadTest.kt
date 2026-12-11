package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class SubjectModuleDownloadTest {
    @Test fun acknowledgementDoesNotCompleteInstallation() = runTest {
        lateinit var receive: (SubjectInstallUpdate) -> Unit
        var unregistered = false
        val progress = mutableListOf<Pair<Long, Long>>()
        val pending = async {
            awaitSubjectModuleDownload({ done, total -> progress += done to total },
                start = { receive = it; false }, unregister = { unregistered = true })
        }
        runCurrent()
        receive(SubjectInstallUpdate(SubjectInstallState.Pending, 6, 10))
        runCurrent()
        assertFalse(pending.isCompleted)
        assertEquals(6L to 10L, progress.single())
        receive(SubjectInstallUpdate(SubjectInstallState.Completed, 10, 10))
        pending.await()
        assertTrue(unregistered)
    }

    @Test fun completionBeforeAcknowledgementIsRetained() = runTest {
        var unregistered = false
        awaitSubjectModuleDownload({ _, _ -> }, start = {
            it(SubjectInstallUpdate(SubjectInstallState.Completed))
            false
        }, unregister = { unregistered = true })
        assertTrue(unregistered)
    }

    @Test fun alreadyInstalledDoesNotWaitForAnEvent() = runTest {
        var unregistered = false
        awaitSubjectModuleDownload({ _, _ -> }, start = { true }, unregister = { unregistered = true })
        assertTrue(unregistered)
    }

    @Test fun cancellationDetachesListenerAndDropsLateEvents() = runTest {
        lateinit var receive: (SubjectInstallUpdate) -> Unit
        var unregistered = false
        var progress = 0
        val pending = async {
            awaitSubjectModuleDownload({ _, _ -> progress++ }, start = { receive = it; false },
                unregister = { unregistered = true })
        }
        runCurrent()
        pending.cancel()
        runCurrent()
        receive(SubjectInstallUpdate(SubjectInstallState.Completed, 10, 10))
        assertTrue(pending.isCancelled)
        assertTrue(unregistered)
        assertEquals(0, progress)
    }

    @Test fun timeoutIsRetryableAndDetachesListener() = runTest {
        var unregistered = false
        val failure = assertFailsWith<BagScanFailure> {
            awaitSubjectModuleDownload({ _, _ -> }, start = { false },
                unregister = { unregistered = true }, timeoutMillis = 100)
        }
        assertEquals(BagScanIssue.ModelDownload, failure.issue)
        assertTrue(unregistered)
    }

    @Test fun timeoutAlsoCoversUnacknowledgedRequest() = runTest {
        val never = CompletableDeferred<Boolean>()
        var unregistered = false
        val failure = assertFailsWith<BagScanFailure> {
            awaitSubjectModuleDownload({ _, _ -> }, start = { never.await() },
                unregister = { unregistered = true }, timeoutMillis = 100)
        }
        assertEquals(BagScanIssue.ModelDownload, failure.issue)
        assertTrue(unregistered)
    }

    @Test fun serviceFailureAndCancellationAreRetryableFailures() = runTest {
        for (state in listOf(SubjectInstallState.Failed, SubjectInstallState.Cancelled)) {
            var unregistered = false
            val failure = assertFailsWith<BagScanFailure> {
                awaitSubjectModuleDownload({ _, _ -> }, start = { it(SubjectInstallUpdate(state)); false },
                    unregister = { unregistered = true })
            }
            assertEquals(BagScanIssue.ModelDownload, failure.issue)
            assertTrue(unregistered)
        }
    }
}
