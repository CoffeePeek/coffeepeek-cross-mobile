package com.coffeepeek.feature.appupdate.impl

import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState

/** Where the update stands for the user. [notice] groups steps that one message stays on screen for. */
enum class UpdatePhase(internal val notice: Int) {
    Idle(0),
    Checking(1),
    UpToDate(2),
    Available(3),
    Starting(4),
    Downloading(4),
    Verifying(4),
    Ready(5),
    Installing(6),
    CheckFailed(7),
    DownloadFailed(8),
    InstallFailed(9),
}

/** The one description of the update that both the toast and the Settings row render. */
data class UpdateStatus(
    val phase: UpdatePhase = UpdatePhase.Idle,
    /** 0..1 while downloading, or null when the size is unknown. */
    val progress: Float? = null,
    /** The installer's explanation of a failed download or installation. */
    val message: String? = null,
    /** A required update blocks the app in its own window, so it never shows the toast. */
    val required: Boolean = false,
    val toastVisible: Boolean = false,
)

/** The newest known update: a finished check outranks what an earlier download was started for. */
internal fun newestUpdate(check: UpdateUiState, transfer: InstallationState): AppUpdate? = check.update ?: transfer.update

internal fun updatePhase(check: UpdateUiState, transfer: InstallationState): UpdatePhase = when {
    transfer.busy || transfer.stage == InstallationStage.Ready -> transferPhase(transfer)
    check.checking && check.manual -> UpdatePhase.Checking
    transfer.error != null -> UpdatePhase.DownloadFailed
    check.update != null -> UpdatePhase.Available
    check.feedback == UpdateCheckFeedback.CheckFailed -> UpdatePhase.CheckFailed
    check.feedback == UpdateCheckFeedback.UpToDate -> UpdatePhase.UpToDate
    else -> UpdatePhase.Idle
}

private fun transferPhase(transfer: InstallationState): UpdatePhase = when (transfer.stage) {
    InstallationStage.Available -> UpdatePhase.Available
    InstallationStage.Starting -> UpdatePhase.Starting
    InstallationStage.Downloading -> UpdatePhase.Downloading
    InstallationStage.Verifying -> UpdatePhase.Verifying
    InstallationStage.Ready -> if (transfer.error == null) UpdatePhase.Ready else UpdatePhase.InstallFailed
    InstallationStage.Installing -> UpdatePhase.Installing
}

internal fun updateStatus(check: UpdateUiState, transfer: InstallationState, currentVersion: Long?, closedNotice: Int?): UpdateStatus {
    val phase = updatePhase(check, transfer)
    val required = currentVersion != null && newestUpdate(check, transfer)?.isRequired(currentVersion) == true
    val wanted = phase != UpdatePhase.Idle && (phase != UpdatePhase.Available || check.showPrompt)
    return UpdateStatus(
        phase = phase,
        progress = transfer.progress.takeIf { phase == UpdatePhase.Downloading },
        message = transfer.error,
        required = required,
        toastVisible = wanted && !required && phase.notice != closedNotice,
    )
}
