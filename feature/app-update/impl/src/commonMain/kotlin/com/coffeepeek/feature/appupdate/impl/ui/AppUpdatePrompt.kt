package com.coffeepeek.feature.appupdate.impl.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.feature.appupdate.impl.needsPlayFallback

/** An optional update talks through the toast; a required one blocks the app in its own window. */
@Composable
internal fun AppUpdatePrompt(
    controller: AppUpdateController,
    coordinator: UpdateCoordinator,
    installer: UpdateInstaller,
    environment: AppUpdateEnvironment,
    installationEffect: @Composable () -> Unit,
) {
    if (!environment.checksEnabled) return
    installationEffect()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { controller.check() }
    val status by coordinator.status.collectAsState()
    if (status.required) RequiredUpdate(controller, coordinator, installer, environment)
    UpdateToast(status, coordinator::perform, coordinator::close)
}

@Composable
private fun RequiredUpdate(
    controller: AppUpdateController, coordinator: UpdateCoordinator, installer: UpdateInstaller, environment: AppUpdateEnvironment,
) {
    val transfer by installer.state.collectAsState()
    val check by controller.state.collectAsState()
    val visible = if (environment.channel == "play") needsPlayFallback(true, transfer)
        else check.showPrompt || transfer.stage != InstallationStage.Available || transfer.error != null
    if (visible) RequiredUpdateWindow(transfer, coordinator::perform, installer::cancel)
}
