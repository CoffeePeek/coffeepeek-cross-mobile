package com.coffeepeek.admin.di.appupdate

import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.feature.appupdate.impl.UpdatePhase
import com.coffeepeek.feature.appupdate.impl.UpdateStatus
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the native toast draws; keys belong to `NativeAppUpdate.strings`. [message] is already localized and replaces the title. */
data class IosUpdateToastState(
    val titleKey: String,
    val message: String?,
    val actionKey: String?,
    val busy: Boolean,
    val succeeded: Boolean,
    val failed: Boolean,
    val languageTag: String,
)

internal class IosUpdateToast(private val updates: UpdateCoordinator, private val language: LanguagePort) {
    val state: Flow<IosUpdateToastState?> = combine(updates.status, language.observe()) { status, language ->
        status.toToast(language.languageTag)
    }.distinctUntilChanged()

    fun perform() = updates.perform()
    fun close() = updates.close()
}

internal fun UpdateStatus.toToast(languageTag: String): IosUpdateToastState? {
    if (!toastVisible) return null
    val failed = phase == UpdatePhase.CheckFailed || phase == UpdatePhase.DownloadFailed || phase == UpdatePhase.InstallFailed
    return IosUpdateToastState(
        titleKey = phase.titleKey(),
        message = message?.takeIf { failed },
        actionKey = if (failed) "appupdate_retry" else "appupdate_app_store".takeIf { phase == UpdatePhase.Available },
        busy = !failed && phase != UpdatePhase.Available && phase != UpdatePhase.UpToDate,
        succeeded = phase == UpdatePhase.UpToDate,
        failed = failed,
        languageTag = languageTag,
    )
}

/** The App Store owns the download, so every transfer step means the store is being opened. */
private fun UpdatePhase.titleKey() = when (this) {
    UpdatePhase.Idle, UpdatePhase.Checking -> "appupdate_checking"
    UpdatePhase.UpToDate -> "appupdate_up_to_date"
    UpdatePhase.Available -> "appupdate_title_available"
    UpdatePhase.CheckFailed, UpdatePhase.DownloadFailed, UpdatePhase.InstallFailed -> "appupdate_check_failed"
    UpdatePhase.Starting, UpdatePhase.Downloading, UpdatePhase.Verifying, UpdatePhase.Ready, UpdatePhase.Installing -> "appupdate_opening_store"
}
