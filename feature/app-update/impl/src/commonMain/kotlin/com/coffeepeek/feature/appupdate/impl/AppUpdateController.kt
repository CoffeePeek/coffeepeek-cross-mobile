package com.coffeepeek.feature.appupdate.impl

import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UpdateCheckFeedback { CheckFailed, UpToDate }

data class UpdateUiState(
    val update: AppUpdate? = null,
    val showPrompt: Boolean = false,
    val checking: Boolean = false,
    val feedback: UpdateCheckFeedback? = null,
    /** The user asked for this check, also while it is still running. */
    val manual: Boolean = false,
    val checkFailed: Boolean = false,
)

fun needsPlayFallback(required: Boolean, transfer: InstallationState): Boolean = required &&
    (transfer.error != null || (transfer.stage != InstallationStage.Available && transfer.stage != InstallationStage.Starting))

/** Process-wide update coordinator: the root prompt, the Settings row and the Play flow share one instance. A manual check is shown for at least [minimumManualCheckMillis], so a fast answer is not a flash. */
class AppUpdateController(
    private val repository: AppUpdateRepository,
    private val environment: AppUpdateEnvironment,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val minimumManualCheckMillis: Long = 0,
) {
    private val currentVersion: Long? get() = environment.versionCode
    private val mutableState = MutableStateFlow(UpdateUiState())
    val state = mutableState.asStateFlow()
    private var dismissed: Long? = null
    private var snoozed: Long? = null
    private var manualHold: Job? = null

    val checksEnabled: Boolean get() = environment.checksEnabled

    fun check(manual: Boolean = false) {
        if (!checksEnabled) {
            mutableState.value = UpdateUiState(manual = manual)
            return
        }
        val running = mutableState.value.checking
        if (manual && !(running && mutableState.value.manual)) manualHold = scope.launch { delay(minimumManualCheckMillis) }
        if (running) {
            // The user joins the automatic check that is already under way.
            if (manual) mutableState.update { it.copy(manual = true) }
            return
        }
        mutableState.update { it.copy(checking = true, feedback = null, checkFailed = false, manual = manual) }
        scope.launch { finishCheck() }
    }

    private suspend fun finishCheck() {
        val policy = try {
            if (currentVersion != null) repository.fetch() else null
        } catch (error: Exception) {
            if (error is CancellationException && error !is TimeoutCancellationException) throw error
            null
        }
        val required = if (policy == null) knownRequiredUpdate() else null
        if (checksEnabled && policy != null) dismissed = dismissed ?: dismissedVersion()
        manualHold?.join()
        mutableState.update { if (policy == null) failedState(required, it) else checkedState(policy, it.manual) }
    }

    private suspend fun dismissedVersion(): Long? = try {
        repository.dismissedVersion()
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        null
    }

    private fun checkedState(policy: AppUpdate, manual: Boolean): UpdateUiState {
        if (!checksEnabled) return UpdateUiState(manual = manual)
        val current = currentVersion
        val available = policy.takeIf { current != null && it.isAvailable(current) }
        val prompt = available?.shouldPrompt(current!!, dismissed, manual) == true
        return UpdateUiState(
            update = available,
            showPrompt = prompt && (manual || available.isRequired(current!!) || snoozed != available.versionCode),
            manual = manual,
            feedback = if (manual && available == null) UpdateCheckFeedback.UpToDate else null,
        )
    }

    /**
     * A failed check must not lift a required update: going offline would otherwise unlock an unsupported version.
     * A failed automatic check also keeps the offer the user already sees.
     */
    private fun failedState(required: AppUpdate?, previous: UpdateUiState): UpdateUiState {
        val manual = previous.manual
        if (!checksEnabled) return UpdateUiState(manual = manual)
        if (!manual && required == null) return previous.copy(checking = false)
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

    /** A required update opens Google Play's own full-screen flow by itself; an optional one waits for the user's tap. */
    fun takeNativePrompt(transfer: InstallationState): AppUpdate? {
        if (!checksEnabled) return null
        val pending = mutableState.value
        val update = pending.update?.takeIf { pending.showPrompt && it.isRequired(currentVersion ?: return null) } ?: return null
        mutableState.update { it.copy(showPrompt = false) }
        return update.takeIf { transfer.stage == InstallationStage.Available && (transfer.error == null || pending.manual) }
    }

    /** The store has the update now: stay quiet about this version until the next launch or a manual check. */
    fun snooze() {
        val update = optionalUpdate() ?: return
        snoozed = update.versionCode
        mutableState.update { it.copy(showPrompt = false) }
    }

    private fun optionalUpdate(): AppUpdate? {
        if (!checksEnabled) return null
        val current = currentVersion ?: return null
        return mutableState.value.update?.takeUnless { it.isRequired(current) }
    }

    fun dismiss() {
        val update = optionalUpdate() ?: return
        dismissed = update.versionCode
        mutableState.update { it.copy(showPrompt = false) }
        scope.launch {
            try { repository.dismiss(update.versionCode) } catch (error: Exception) {
                if (error is CancellationException) throw error
            }
        }
    }
}
