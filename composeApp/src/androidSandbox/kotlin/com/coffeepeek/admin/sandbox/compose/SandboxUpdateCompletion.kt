package com.coffeepeek.admin.sandbox.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.coffeepeek.admin.sandbox.SandboxApplication
import com.coffeepeek.admin.sandbox.SandboxUpdateInstaller
import com.coffeepeek.admin.sandbox.SandboxViewModel
import com.coffeepeek.admin.sandbox.backend.SandboxUpdatePolicy
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import org.koin.compose.koinInject

/** After a fake installation the installed version counts as current, as it would after a real one. */
@Composable
internal fun SandboxUpdateCompletion(model: SandboxViewModel, application: SandboxApplication) {
    val installer = koinInject<SandboxUpdateInstaller>()
    val updates = koinInject<AppUpdateController>()
    LaunchedEffect(installer, updates) {
        installer.installed.collect {
            application.backend.updatePolicy = SandboxUpdatePolicy.UpToDate
            model.show(model.state.value.modes.copy(updatePolicy = SandboxUpdatePolicy.UpToDate))
            updates.check(manual = true)
        }
    }
}
