package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.google.android.gms.common.Feature
import com.google.android.gms.common.api.OptionalModuleApi
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstallClient
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor

/** No inference client construction: its initializer downloads missing models even without process(). */
internal class MlKitSubjectModule(private val client: ModuleInstallClient) : SubjectModuleCapability {
    override suspend fun available(): Boolean {
        return try {
            withTimeoutOrNull(10_000) { client.areModulesAvailable(subjectModuleDescriptor).await().areModulesAvailable() }
                ?: throw BagScanFailure(BagScanIssue.ModelDownload)
        } catch (cancelled: CancellationException) {
            currentCoroutineContext().ensureActive()
            throw BagScanFailure(BagScanIssue.ModelDownload)
        }
    }

    override suspend fun prepare(progress: (Long, Long) -> Unit) {
        var listener: InstallStatusListener? = null
        try {
            awaitSubjectModuleDownload(progress, start = { receive ->
                val observer = InstallStatusListener { receive(it.subjectUpdate()) }
                listener = observer
                request(observer)
            }, unregister = { listener?.let { client.unregisterListener(it) } })
            if (!available()) throw BagScanFailure(BagScanIssue.ModelDownload)
        } catch (cancelled: CancellationException) {
            currentCoroutineContext().ensureActive()
            throw BagScanFailure(BagScanIssue.ModelDownload)
        } catch (_: Exception) {
            throw BagScanFailure(BagScanIssue.ModelDownload)
        }
    }

    private suspend fun request(listener: InstallStatusListener): Boolean {
        val context = currentCoroutineContext()
        val request = ModuleInstallRequest.newBuilder().addApi(subjectModuleDescriptor).setListener(listener).build()
        val task = client.installModules(request)
        // Cancellation can beat service acknowledgement/registration. Remove a late registration too.
        task.addOnCompleteListener(subjectTaskExecutor) { if (!context.isActive) client.unregisterListener(listener) }
        return task.await().areModulesAlreadyInstalled()
    }
}

/**
 * Pinned subject SDK 16.0.0-beta1 exposes this exact Feature from getOptionalFeatures().
 * Its public API has no constant; verified against common18.10.0 bytecode and an SDK-contract test.
 * Keep this read-only descriptor instead of constructing a SubjectSegmenter during readiness/preparation.
 */
internal val subjectModuleDescriptor = OptionalModuleApi { arrayOf(Feature("mlkit.segmentation.subject", 1L)) }

private fun ModuleInstallStatusUpdate.subjectUpdate() = SubjectInstallUpdate(
    state = when (installState) {
        STATE_COMPLETED -> SubjectInstallState.Completed
        STATE_FAILED -> SubjectInstallState.Failed
        STATE_CANCELED -> SubjectInstallState.Cancelled
        else -> SubjectInstallState.Pending
    },
    downloaded = progressInfo?.bytesDownloaded ?: 0,
    total = progressInfo?.totalBytesToDownload ?: 0,
)

internal val subjectTaskExecutor = Executor { it.run() }
