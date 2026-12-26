package com.coffeepeek.feature.appupdate.impl

import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Joins the check and the installer into one [status], and gives the toast and the Settings row the same actions. */
class UpdateCoordinator(
    private val controller: AppUpdateController,
    private val installer: UpdateInstaller,
    private val environment: AppUpdateEnvironment,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    /** The notice the user closed; it returns once the update moves on to another one. */
    private val closed = MutableStateFlow<Int?>(null)

    val status: StateFlow<UpdateStatus> = combine(controller.state, installer.state, closed) { check, transfer, notice ->
        updateStatus(check, transfer, environment.versionCode, notice)
    }.stateIn(scope, SharingStarted.Eagerly, UpdateStatus())

    val checksEnabled: Boolean get() = controller.checksEnabled

    init {
        scope.launch { status.map { it.phase.notice }.distinctUntilChanged().collectLatest(::noticeChanged) }
        scope.launch {
            installer.state.map { it.openedExternally }.distinctUntilChanged().collect { opened -> if (opened) controller.snooze() }
        }
    }

    private suspend fun noticeChanged(notice: Int) {
        if (closed.value != notice) closed.value = null
        if (notice != UpdatePhase.UpToDate.notice) return
        delay(UP_TO_DATE_MILLIS)
        closed.value = notice
    }

    /** The next step of the current phase; while something runs it only brings the closed toast back. */
    fun perform() {
        if (!checksEnabled) return
        closed.value = null
        when (currentPhase()) {
            UpdatePhase.Idle, UpdatePhase.UpToDate, UpdatePhase.CheckFailed -> controller.check(manual = true)
            UpdatePhase.Available, UpdatePhase.DownloadFailed -> download()
            UpdatePhase.Ready, UpdatePhase.InstallFailed -> installer.install()
            UpdatePhase.Checking, UpdatePhase.Starting, UpdatePhase.Downloading, UpdatePhase.Verifying, UpdatePhase.Installing -> Unit
        }
    }

    /** Closing an offer means "Later" for that version; closing anything else only hides the message, the work goes on. */
    fun close() {
        val phase = currentPhase()
        if (phase == UpdatePhase.Available) controller.dismiss() else closed.value = phase.notice
    }

    private fun currentPhase() = updatePhase(controller.state.value, installer.state.value)

    private fun download() {
        val update = newestUpdate(controller.state.value, installer.state.value)
        if (update != null) installer.download(update) else controller.check(manual = true)
    }

    private companion object {
        const val UP_TO_DATE_MILLIS = 4_000L
    }
}
