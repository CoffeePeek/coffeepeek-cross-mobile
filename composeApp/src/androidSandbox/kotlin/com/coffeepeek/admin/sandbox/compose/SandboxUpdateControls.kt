package com.coffeepeek.admin.sandbox.compose

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.R
import com.coffeepeek.admin.sandbox.SandboxApplication
import com.coffeepeek.admin.sandbox.SandboxUpdateDelivery
import com.coffeepeek.admin.sandbox.SandboxUpdateInstaller
import com.coffeepeek.admin.sandbox.SandboxViewModel
import com.coffeepeek.admin.sandbox.backend.SandboxUpdatePolicy
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import org.koin.compose.koinInject

/** How the fake download and installation end; the version policy itself is one of the backend scenarios. */
@Composable
internal fun SandboxUpdateDeliveryControls() {
    val installer = koinInject<SandboxUpdateInstaller>()
    val delivery by installer.delivery.collectAsStateWithLifecycle()
    SandboxUpdateDeliveryChips(delivery) { installer.delivery.value = it }
}

/** After a fake installation the installed version counts as current, as it would after a real one. */
@Composable
internal fun SandboxUpdateCompletion(model: SandboxViewModel, application: SandboxApplication) {
    val installer = koinInject<SandboxUpdateInstaller>()
    val updates = koinInject<AppUpdateController>()
    LaunchedEffect(installer, updates) {
        installer.installed.collect {
            application.backend.updatePolicy = SandboxUpdatePolicy.UpToDate
            model.fixtures(SandboxUpdatePolicy.UpToDate, model.state.value.cities)
            updates.check(manual = true)
        }
    }
}

@Composable
private fun SandboxUpdateDeliveryChips(selected: SandboxUpdateDelivery, onSelect: (SandboxUpdateDelivery) -> Unit) {
    Column(Modifier.padding(8.dp)) {
        Text(stringResource(R.string.sandbox_delivery_title), style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SandboxUpdateDelivery.entries.forEach { mode ->
                val label = when (mode) {
                    SandboxUpdateDelivery.Succeeds -> R.string.sandbox_delivery_succeeds
                    SandboxUpdateDelivery.DownloadFails -> R.string.sandbox_delivery_download_fails
                    SandboxUpdateDelivery.InstallFails -> R.string.sandbox_delivery_install_fails
                }
                FilterChip(selected == mode, { onSelect(mode) }, { Text(stringResource(label)) })
            }
        }
    }
}

@PreviewLightDark @Composable private fun SandboxUpdateDeliveryPreview() = CoffeePeekTheme {
    Surface { SandboxUpdateDeliveryChips(SandboxUpdateDelivery.Succeeds) {} }
}
