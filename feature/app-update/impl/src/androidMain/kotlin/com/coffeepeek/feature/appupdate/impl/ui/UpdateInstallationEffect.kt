package com.coffeepeek.feature.appupdate.impl.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.coffeepeek.feature.appupdate.api.AndroidUpdateInstaller
import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.feature.appupdate.impl.UpdatePhase

@Composable
internal fun UpdateInstallationEffect(
    installer: AndroidUpdateInstaller,
    controller: AppUpdateController,
    coordinator: UpdateCoordinator,
    environment: AppUpdateEnvironment,
) {
    UpdateLaunchers(installer, controller)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { installer.refresh() }
    if (environment.channel != "apk") RequiredPlayUpdate(installer, controller, coordinator)
}

/** A required Play update starts and installs by itself; the window appears only when Google Play cannot finish it. */
@Composable
private fun RequiredPlayUpdate(installer: AndroidUpdateInstaller, controller: AppUpdateController, coordinator: UpdateCoordinator) {
    val check by controller.state.collectAsState()
    val status by coordinator.status.collectAsState()
    LaunchedEffect(check.showPrompt) { controller.takeNativePrompt(installer.state.value)?.let(installer::download) }
    LaunchedEffect(status.required, status.phase) { if (status.required && status.phase == UpdatePhase.Ready) installer.install() }
}

/** Connects the installer to the system screens it needs. Declining Google Play's confirmation is the user's "Later". */
@Composable
private fun UpdateLaunchers(installer: AndroidUpdateInstaller, controller: AppUpdateController) {
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        installer.consentResult(it.resultCode)
        if (it.resultCode == Activity.RESULT_CANCELED) controller.dismiss()
    }
    val installation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        installer.installationResult()
    }
    DisposableEffect(installer, consent, installation) {
        installer.requestConsent = { consent.launch(IntentSenderRequest.Builder(it).build()) }
        installer.requestInstallation = { installation.launch(it) }
        onDispose {
            installer.requestConsent = null
            installer.requestInstallation = null
        }
    }
}
