package com.coffeepeek.admin.sandbox.compose

import com.coffeepeek.admin.ui.screen.appupdate.AppUpdateRenderer
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.admin.di.authorblocking.AuthorBlockingRootHost
import com.coffeepeek.admin.di.collections.CollectionsPickerHost
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import com.coffeepeek.admin.sandbox.SandboxState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import org.koin.compose.koinInject
import com.coffeepeek.R
import com.coffeepeek.admin.AppContent
import com.coffeepeek.admin.map.LocalMapStyleOverride
import com.coffeepeek.admin.sandbox.SandboxApplication
import com.coffeepeek.admin.sandbox.SandboxOwner
import com.coffeepeek.admin.sandbox.SandboxUpdateInstaller
import com.coffeepeek.admin.sandbox.SandboxViewModel
import com.coffeepeek.admin.sandbox.sandboxImageBytes
import com.coffeepeek.admin.sandbox.packscan.PackScanProbe
import com.coffeepeek.admin.sandbox.backend.SandboxAuthPolicy
import com.coffeepeek.admin.sandbox.backend.SandboxCities
import com.coffeepeek.admin.sandbox.backend.SandboxContributions
import com.coffeepeek.admin.sandbox.backend.SandboxDiscovery
import com.coffeepeek.admin.sandbox.backend.SandboxFeed
import com.coffeepeek.admin.sandbox.backend.SandboxScenario
import com.coffeepeek.admin.sandbox.backend.SandboxUpdatePolicy
import com.coffeepeek.admin.theme.ThemeManager
import com.coffeepeek.admin.theme.ThemeMode
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.utils.LocalPhotoPickerOverride
import com.coffeepeek.admin.utils.PhotoPickerController
import com.coffeepeek.admin.utils.PickedImage
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme

@Composable internal fun SandboxScreen(model: SandboxViewModel, application: SandboxApplication) {
    val state by model.state.collectAsStateWithLifecycle()
    val updates = koinInject<AppUpdateController>()
    var packProbe by remember { mutableStateOf(false) }
    var staffOpen by rememberSaveable { mutableStateOf(false) }
    SandboxUpdateCompletion(model, application)
    AppContent {
        SandboxStaffScreen(staffOpen, model.staff, model::staffAction) { staffOpen = false }
        SandboxApplicationContent(state.owner) { model.controls(true) }
        if (state.controls) Dialog({ model.controls(false) }) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                    TextButton({
                        model.controls(false)
                        staffOpen = true
                    }) { Text(stringResource(R.string.trial_open)) }
                    SandboxScenarios(state, model, application, updates)
                    SandboxUpdateDeliveryControls()
                    TextButton({ application.sessions.login(); model.refresh(state.scenario) }) { Text(stringResource(R.string.sandbox_login)) }
                    TextButton({ application.sessions.applySession(null); model.refresh(state.scenario) }) { Text(stringResource(R.string.sandbox_guest)) }
                    TextButton({ model.controls(false); packProbe = true }) { Text(stringResource(R.string.sandbox_pack_probe_open)) }
                    TextButton({ model.controls(false) }) { Text(stringResource(R.string.sandbox_close)) }
                }
            }
        }
        if (packProbe) Dialog({ packProbe = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            PackScanProbe(onClose = { packProbe = false })
        }
    }
}

@Composable
private fun SandboxScenarios(
    state: SandboxState,
    model: SandboxViewModel,
    application: SandboxApplication,
    updates: AppUpdateController,
) {
    // A leftover fake transfer would hide the scenario chosen next.
    val installer = koinInject<SandboxUpdateInstaller>()
    SandboxControls(state.scenario, true, { scenario ->
        application.backend.scenario = scenario; model.refresh(scenario)
    }, { populated ->
        application.backend.reset(populated)
        model.refresh(SandboxScenario.Ready, SandboxUpdatePolicy.UpToDate, SandboxCities.Single, SandboxAuthPolicy.Works, SandboxFeed.Single, SandboxContributions.Seeded, SandboxDiscovery.Seeded)
        installer.cancel(); updates.check()
    }, {
        ThemeManager.setTheme(if (ThemeManager.themeMode.value == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK)
    }, state.updatePolicy, { policy ->
        application.backend.updatePolicy = policy; model.refresh(state.scenario, updatePolicy = policy)
        installer.cancel(); updates.check()
    }, state.cities, { cities ->
        application.backend.cities = cities; model.refresh(state.scenario, cities = cities)
    }, state.authPolicy, { policy ->
        application.backend.authPolicy = policy; model.refresh(state.scenario, authPolicy = policy)
    }, state.feed, { feed ->
        application.backend.feed = feed; model.refresh(state.scenario, feed = feed)
    }, state.contributions, { contributions ->
        application.backend.contributions = contributions; model.refresh(state.scenario, contributions = contributions)
    }, state.discovery, { discovery ->
        application.backend.discovery = discovery; model.refresh(state.scenario, discovery = discovery)
    })
}

@Composable
private fun SandboxApplicationContent(owner: SandboxOwner, onControls: () -> Unit) {
    val updateRenderer = koinInject<AppUpdateRenderer>()
    var nextPhoto by remember { mutableIntStateOf(0) }
    CompositionLocalProvider(
        LocalMapStyleOverride provides """{"version":8,"sources":{},"layers":[{"id":"sandbox-background","type":"background","paint":{"background-color":"#716552"}}]}""",
        LocalPhotoPickerOverride provides { limit, deliver ->
            val photo = {
                if (limit > 0) {
                    val variant = nextPhoto++
                    deliver(listOf(PickedImage(sandboxImageBytes(variant), "sandbox-$variant.png", "image/png")))
                }
            }
            PhotoPickerController(photo, photo)
        },
    ) {
        SandboxScreenContent(onControls) {
            key(owner) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { Navigator() }
            }
            CollectionsPickerHost()
            AuthorBlockingRootHost()
            updateRenderer.Prompt()
        }
    }
}

@Composable private fun SandboxScreenContent(onControls: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        SandboxMenuButton(onControls, Modifier.fillMaxSize())
    }
}
@PreviewLightDark @Composable private fun SandboxScreenPreview() = CoffeePeekTheme {
    SandboxScreenContent({}) { Surface(Modifier.fillMaxSize()) {} }
}
