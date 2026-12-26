package com.coffeepeek.admin.di.appupdate

import androidx.compose.runtime.Composable
import com.coffeepeek.admin.ui.screen.appupdate.AppUpdateRenderer
import com.coffeepeek.feature.appupdate.api.AndroidUpdateInstaller
import com.coffeepeek.feature.appupdate.api.AppUpdateEntry
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.feature.appupdate.impl.createAppUpdateEntry

/** Android composes the migrated prompt. */
internal class AndroidAppUpdateRenderer(private val entry: AppUpdateEntry) : AppUpdateRenderer {
    @Composable
    override fun Prompt() = entry.Content()
}

internal fun androidAppUpdateRenderer(
    controller: AppUpdateController, coordinator: UpdateCoordinator, installer: AndroidUpdateInstaller,
): AppUpdateRenderer = AndroidAppUpdateRenderer(createAppUpdateEntry(controller, coordinator, installer, AppConfigUpdateEnvironment))
