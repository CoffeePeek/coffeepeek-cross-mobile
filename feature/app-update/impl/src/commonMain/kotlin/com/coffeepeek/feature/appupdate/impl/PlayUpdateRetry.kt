package com.coffeepeek.feature.appupdate.impl

import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

sealed interface PlayUpdateRetryOutcome {
    val canRetry: Boolean
    data class Check(val feedback: UpdateCheckFeedback, override val canRetry: Boolean) : PlayUpdateRetryOutcome
    data class InstallationError(val message: String) : PlayUpdateRetryOutcome {
        override val canRetry: Boolean = true
    }
}

/** A downloaded update only needs its installation repeated; otherwise the retry starts over from the policy check. */
suspend fun retryPlayUpdate(controller: AppUpdateController, installer: UpdateInstaller): PlayUpdateRetryOutcome? {
    if (installer.state.value.stage == InstallationStage.Ready) {
        installer.install()
        return null
    }
    return retryPlayDownload(controller, installer)
}

/** Covers both the backend policy check and Google Play's response. */
private suspend fun retryPlayDownload(controller: AppUpdateController, installer: UpdateInstaller): PlayUpdateRetryOutcome? = try {
    withTimeout(30_000) {
        controller.state.first { !it.checking }
        controller.check(manual = true)
        val policy = controller.state.first { !it.checking }
        if (policy.update == null) {
            PlayUpdateRetryOutcome.Check(policy.feedback ?: UpdateCheckFeedback.CheckFailed, policy.checkFailed)
        } else {
            controller.takeNativePrompt(installer.state.value)?.let(installer::download)
            val transfer = installer.state.first { it.stage != InstallationStage.Starting }
            transfer.error?.let { PlayUpdateRetryOutcome.InstallationError(it) }
        }
    }
} catch (error: Exception) {
    if (error is CancellationException && error !is TimeoutCancellationException) throw error
    PlayUpdateRetryOutcome.Check(UpdateCheckFeedback.CheckFailed, canRetry = true)
}
