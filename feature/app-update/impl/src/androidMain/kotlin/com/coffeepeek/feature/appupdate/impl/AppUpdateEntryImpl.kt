package com.coffeepeek.feature.appupdate.impl

import androidx.compose.runtime.Composable
import com.coffeepeek.feature.appupdate.api.AndroidUpdateInstaller
import com.coffeepeek.feature.appupdate.api.AppUpdateEntry
import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.impl.ui.AppUpdatePrompt
import com.coffeepeek.feature.appupdate.impl.ui.UpdateInstallationEffect

/** The root update prompt with the platform side of the installer (Play/APK launchers and the required Play flow). */
fun createAppUpdateEntry(
    controller: AppUpdateController,
    coordinator: UpdateCoordinator,
    installer: AndroidUpdateInstaller,
    environment: AppUpdateEnvironment,
): AppUpdateEntry = object : AppUpdateEntry {
    @Composable
    override fun Content() = AppUpdatePrompt(controller, coordinator, installer, environment) {
        UpdateInstallationEffect(installer, controller, coordinator, environment)
    }
}
