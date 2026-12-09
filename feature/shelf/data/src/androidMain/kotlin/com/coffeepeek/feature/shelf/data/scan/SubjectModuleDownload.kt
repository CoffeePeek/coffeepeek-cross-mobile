package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

internal enum class SubjectInstallState { Pending, Completed, Failed, Cancelled }

internal data class SubjectInstallUpdate(
    val state: SubjectInstallState,
    val downloaded: Long = 0,
    val total: Long = 0,
)

/** An accepted install request is not an installed module. Completion may arrive before its acknowledgement. */
internal suspend fun awaitSubjectModuleDownload(
    progress: (Long, Long) -> Unit,
    start: suspend ((SubjectInstallUpdate) -> Unit) -> Boolean,
    unregister: () -> Unit,
    timeoutMillis: Long = 180_000,
) {
    val context = currentCoroutineContext()
    val completed = CompletableDeferred<Unit>()
    val receive: (SubjectInstallUpdate) -> Unit = { update ->
        if (context.isActive && !completed.isCompleted) receiveSubjectInstall(update, completed, progress)
    }
    try {
        val installed = withTimeoutOrNull(timeoutMillis) {
            if (!start(receive)) completed.await()
            true
        }
        if (installed != true) throw BagScanFailure(BagScanIssue.ModelDownload)
    } finally {
        completed.cancel()
        unregister()
    }
}

private fun receiveSubjectInstall(update: SubjectInstallUpdate, completed: CompletableDeferred<Unit>, progress: (Long, Long) -> Unit) {
    try {
        progress(update.downloaded.coerceAtLeast(0), update.total.coerceAtLeast(0))
        when (update.state) {
            SubjectInstallState.Completed -> completed.complete(Unit)
            SubjectInstallState.Failed, SubjectInstallState.Cancelled -> completed.completeExceptionally(BagScanFailure(BagScanIssue.ModelDownload))
            SubjectInstallState.Pending -> Unit
        }
    } catch (failure: Exception) {
        completed.completeExceptionally(failure)
    }
}
