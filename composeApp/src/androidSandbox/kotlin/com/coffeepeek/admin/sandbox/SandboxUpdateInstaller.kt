package com.coffeepeek.admin.sandbox

import android.content.Intent
import android.content.IntentSender
import com.coffeepeek.feature.appupdate.api.AndroidUpdateInstaller
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** How the next fake update ends. */
internal enum class SandboxUpdateDelivery { Succeeds, DownloadFails, InstallFails }

/** Plays the steps on a timer. Never binds Play Store, downloads an APK, requests consent or invokes Package Installer. */
internal class SandboxUpdateInstaller(
    private val downloadError: String,
    private val installError: String,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : AndroidUpdateInstaller {
    private val mutableState = MutableStateFlow(InstallationState())
    override val state = mutableState.asStateFlow()
    override var requestConsent: ((IntentSender) -> Unit)? = null
    override var requestInstallation: ((Intent) -> Unit)? = null
    val delivery = MutableStateFlow(SandboxUpdateDelivery.Succeeds)
    private val completed = Channel<Unit>(Channel.CONFLATED)
    /** One signal per finished fake installation; nothing on the device changes. */
    val installed = completed.receiveAsFlow()
    private var work: Job? = null

    override fun download(update: AppUpdate) {
        if (state.value.busy) return
        mutableState.value = InstallationState(update, InstallationStage.Starting, canCancel = true)
        work = scope.launch {
            delay(STEP_MILLIS)
            for (percent in 0..100L step 5) {
                mutableState.value = InstallationState(update, InstallationStage.Downloading, percent, 100, canCancel = true)
                delay(TICK_MILLIS)
                if (percent == 60L && delivery.value == SandboxUpdateDelivery.DownloadFails) {
                    mutableState.value = InstallationState(update, error = downloadError)
                    return@launch
                }
            }
            mutableState.value = InstallationState(update, InstallationStage.Verifying)
            delay(STEP_MILLIS)
            mutableState.value = InstallationState(update, InstallationStage.Ready)
        }
    }

    override fun install() {
        val ready = state.value.takeIf { it.stage == InstallationStage.Ready } ?: return
        mutableState.value = ready.copy(stage = InstallationStage.Installing, error = null)
        work = scope.launch {
            delay(STEP_MILLIS)
            if (delivery.value == SandboxUpdateDelivery.InstallFails) mutableState.value = ready.copy(error = installError)
            else {
                mutableState.value = InstallationState()
                completed.send(Unit)
            }
        }
    }

    override fun cancel() {
        work?.cancel()
        mutableState.value = InstallationState()
    }

    override fun refresh() = Unit
    override fun consentResult(resultCode: Int) = Unit
    override fun installationResult() = Unit

    private companion object {
        const val STEP_MILLIS = 1_500L
        const val TICK_MILLIS = 250L
    }
}
