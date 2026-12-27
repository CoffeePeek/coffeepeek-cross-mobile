package com.coffeepeek.admin.sandbox.compose

import android.content.Context
import com.coffeepeek.admin.ui.screen.appupdate.AppUpdateRenderer
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.admin.di.authorblocking.AuthorBlockingRootHost
import com.coffeepeek.admin.di.collections.CollectionsPickerHost
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import org.koin.compose.koinInject
import com.coffeepeek.admin.AppContent
import com.coffeepeek.admin.ProvideAndroidLoyalty
import com.coffeepeek.admin.map.LocalMapStyleOverride
import com.coffeepeek.admin.sandbox.SandboxApplication
import com.coffeepeek.admin.sandbox.SandboxOwner
import com.coffeepeek.admin.sandbox.SandboxSwitches
import com.coffeepeek.admin.sandbox.SandboxUpdateInstaller
import com.coffeepeek.admin.sandbox.SandboxViewModel
import com.coffeepeek.admin.sandbox.sandboxPhoto
import com.coffeepeek.admin.sandbox.sandboxPickedPhotos
import com.coffeepeek.admin.sandbox.backend.SandboxModes
import com.coffeepeek.admin.sandbox.packscan.PackScanProbe
import com.coffeepeek.admin.theme.ThemeManager
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.utils.LocalPhotoPickerOverride
import com.coffeepeek.admin.utils.PhotoPickerController
import com.coffeepeek.admin.utils.PickedImage
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.ownership.api.BusinessOwnershipEntry

@Composable internal fun SandboxScreen(model: SandboxViewModel, application: SandboxApplication) {
    val state by model.state.collectAsStateWithLifecycle()
    var packProbe by remember { mutableStateOf(false) }
    SandboxUpdateCompletion(model, application)
    AppContent {
        SandboxApplicationContent(state.owner, changed = state.modes != SandboxModes()) { model.controls(true) }
        if (state.controls) SandboxPanelHost(state.modes, model, application) { packProbe = true }
        if (packProbe) Dialog({ packProbe = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            PackScanProbe(onClose = { packProbe = false })
        }
    }
}

@Composable
private fun SandboxPanelHost(modes: SandboxModes, model: SandboxViewModel, application: SandboxApplication, onPackProbe: () -> Unit) {
    val updates = koinInject<AppUpdateController>()
    val installer = koinInject<SandboxUpdateInstaller>()
    val business = koinInject<BusinessOwnershipEntry>()
    val switches = remember { SandboxSwitches(application, model, updates, business, installer) }
    val session by application.sessions.observeSession().collectAsStateWithLifecycle(application.sessions.peekSession())
    val delivery by installer.delivery.collectAsStateWithLifecycle()
    val theme by ThemeManager.themeMode.collectAsStateWithLifecycle()
    SandboxPanel(SandboxPanelState(modes, session != null, delivery, theme).groups(switches), switches::ordinary,
        onPackProbe = { model.controls(false); onPackProbe() }, onClose = { model.controls(false) })
}

/** The styles and tiles of the real map, cut to Minsk and read from the APK: Sandbox has no network. */
private fun Context.sandboxMapStyle(dark: Boolean): String =
    assets.open("sandbox-map/${if (dark) "dark" else "light"}.json").bufferedReader().use { it.readText() }

@Composable
private fun SandboxApplicationContent(owner: SandboxOwner, changed: Boolean, onControls: () -> Unit) {
    val updateRenderer = koinInject<AppUpdateRenderer>()
    var nextPhoto by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val mapStyle = remember(dark) { context.sandboxMapStyle(dark) }
    CompositionLocalProvider(
        LocalMapStyleOverride provides mapStyle,
        LocalPhotoPickerOverride provides { limit, deliver ->
            val photo = {
                if (limit > 0) {
                    val name = sandboxPickedPhotos[nextPhoto++ % sandboxPickedPhotos.size]
                    context.sandboxPhoto(name)?.let { deliver(listOf(PickedImage(it, name, "image/jpeg"))) }
                }
            }
            PhotoPickerController(photo, photo)
        },
    ) {
        SandboxScreenContent(changed, onControls) {
            key(owner) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    ProvideAndroidLoyalty(scanner = { onRead, onClose -> SandboxLoyaltyScanner(onRead, onClose) }) { Navigator() }
                }
            }
            CollectionsPickerHost()
            AuthorBlockingRootHost()
            updateRenderer.Prompt()
        }
    }
}

@Composable private fun SandboxScreenContent(changed: Boolean, onControls: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        SandboxMenuButton(changed, onControls, Modifier.fillMaxSize())
    }
}
@PreviewLightDark @Composable private fun SandboxScreenPreview() = CoffeePeekTheme {
    SandboxScreenContent(changed = false, {}) { Surface(Modifier.fillMaxSize()) {} }
}
