package com.coffeepeek.feature.appupdate.impl

import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class UpdateCheckFeedback { CheckFailed, UpToDate }

data class UpdateUiState(
    val update: AppUpdate? = null,
    val showPrompt: Boolean = false,
    val checking: Boolean = false,
    val feedback: UpdateCheckFeedback? = null,
    val manual: Boolean = false,
    val checkFailed: Boolean = false,
)

fun needsPlayFallback(required: Boolean, transfer: InstallationState): Boolean = required &&
    (transfer.error != null || (transfer.stage != InstallationStage.Available && transfer.stage != InstallationStage.Starting))

/** Process-wide update coordinator: the root prompt, the Settings row and the Play flow share one instance. */
class AppUpdateController(
    private val repository: AppUpdateRepository,
    private val environment: AppUpdateEnvironment,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val currentVersion: Long? get() = environment.versionCode
    private val mutableState = MutableStateFlow(UpdateUiState())
    val state = mutableState.asStateFlow()
    private var dismissed: Long? = null

    /** An automatic check started the native flow and the user has seen nothing of it yet, so its failure stays silent. */
    var startedSilently: Boolean = false
        private set

    val checksEnabled: Boolean get() = environment.checksEnabled

    fun check(manual: Boolean = false) {
        if (!checksEnabled) {
            mutableState.value = UpdateUiState(manual = manual)
            return
        }
        if (mutableState.value.checking) return
        mutableState.value = mutableState.value.copy(checking = true, feedback = null)
        scope.launch {
            try {
                mutableState.value = checkedState(manual)
            } catch (error: Exception) {
                if (error is CancellationException && error !is TimeoutCancellationException) throw error
                mutableState.value = failedState(manual)
            }
        }
    }

    private suspend fun checkedState(manual: Boolean): UpdateUiState {
        val current = currentVersion
        val policy = if (current != null) repository.fetch() else null
        if (!checksEnabled) return UpdateUiState(manual = manual)
        if (policy == null) return failedState(manual)
        dismissed = dismissed ?: repository.dismissedVersion()
        val available = policy.takeIf { current != null && it.isAvailable(current) }
        return UpdateUiState(
            update = available,
            showPrompt = available?.shouldPrompt(current!!, dismissed, manual) == true,
            manual = manual,
            feedback = if (manual && available == null) UpdateCheckFeedback.UpToDate else null,
        )
    }

    /** A failed check must not lift a required update: going offline would otherwise unlock an unsupported version. */
    private suspend fun failedState(manual: Boolean): UpdateUiState {
        val required = knownRequiredUpdate()
        return UpdateUiState(
            update = required,
            showPrompt = required != null,
            manual = manual,
            checkFailed = manual,
            feedback = if (manual) UpdateCheckFeedback.CheckFailed else null,
        )
    }

    private suspend fun knownRequiredUpdate(): AppUpdate? {
        val current = currentVersion ?: return null
        val known = mutableState.value.update ?: try {
            repository.lastKnown()
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            null
        }
        return known?.takeIf { checksEnabled && it.isRequired(current) }
    }

    fun takeNativePrompt(transfer: InstallationState): AppUpdate? {
        if (!checksEnabled) return null
        val pending = mutableState.value
        if (!pending.showPrompt) return null
        mutableState.value = pending.copy(showPrompt = false)
        val update = pending.update?.takeIf {
            transfer.stage == InstallationStage.Available && (transfer.error == null || pending.manual)
        }
        if (pending.manual) startedSilently = false else if (update != null) startedSilently = true
        return update
    }

    /** The store's own confirmation is on screen: from here on a failure concerns the user. */
    fun nativePromptShown() {
        startedSilently = false
    }

    fun dismiss() {
        if (!checksEnabled) return
        val update = mutableState.value.update ?: return
        if (update.isRequired(currentVersion ?: return)) return
        dismissed = update.versionCode
        mutableState.value = mutableState.value.copy(showPrompt = false)
        scope.launch {
            try { repository.dismiss(update.versionCode) } catch (error: Exception) {
                if (error is CancellationException) throw error
            }
        }
    }

}
