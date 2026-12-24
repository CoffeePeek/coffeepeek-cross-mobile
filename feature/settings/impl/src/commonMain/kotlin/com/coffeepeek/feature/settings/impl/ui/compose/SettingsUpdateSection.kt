package com.coffeepeek.feature.settings.impl.ui.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.component.CoffeePeekProgressBar
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsRow
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsSection
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.settings.api.SettingsAppInfo
import com.coffeepeek.feature.settings.domain.UpdateRowState
import com.coffeepeek.feature.settings.domain.UpdateStep
import com.coffeepeek.feature.settings.impl.resources.Res
import com.coffeepeek.feature.settings.impl.resources.settings_loading
import com.coffeepeek.feature.settings.impl.resources.settings_section_update
import com.coffeepeek.feature.settings.impl.resources.settings_update_available
import com.coffeepeek.feature.settings.impl.resources.settings_update_check
import com.coffeepeek.feature.settings.impl.resources.settings_update_check_failed
import com.coffeepeek.feature.settings.impl.resources.settings_update_checking
import com.coffeepeek.feature.settings.impl.resources.settings_update_confirm
import com.coffeepeek.feature.settings.impl.resources.settings_update_download_failed
import com.coffeepeek.feature.settings.impl.resources.settings_update_downloaded
import com.coffeepeek.feature.settings.impl.resources.settings_update_downloading
import com.coffeepeek.feature.settings.impl.resources.settings_update_get
import com.coffeepeek.feature.settings.impl.resources.settings_update_install
import com.coffeepeek.feature.settings.impl.resources.settings_update_install_failed
import com.coffeepeek.feature.settings.impl.resources.settings_update_installing
import com.coffeepeek.feature.settings.impl.resources.settings_update_preparing
import com.coffeepeek.feature.settings.impl.resources.settings_update_ready
import com.coffeepeek.feature.settings.impl.resources.settings_update_retry
import com.coffeepeek.feature.settings.impl.resources.settings_update_up_to_date
import com.coffeepeek.feature.settings.impl.resources.settings_version
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** One row that follows the update: its title is what a tap does now, the second line says where the update stands. */
@Composable
internal fun SettingsUpdateSection(update: UpdateRowState, appInfo: SettingsAppInfo, onUpdate: () -> Unit) {
    if (!appInfo.canCheckForUpdates) return
    CoffeePeekSettingsSection(title = stringResource(Res.string.settings_section_update)) {
        Column {
            val checking = update.step == UpdateStep.Checking
            val running = checking || update.step == UpdateStep.Downloading || update.step == UpdateStep.Installing
            CoffeePeekSettingsRow(
                CoffeePeekIcons.Info,
                stringResource(update.step.title()),
                update.description(appInfo.versionName),
                onUpdate,
                enabled = !checking,
                trailing = if (running) {
                    { CoffeePeekLoader(stringResource(Res.string.settings_loading), size = CoffeePeekDimens.settingsIconSize) }
                } else null,
            )
            if (update.step == UpdateStep.Downloading) update.progress?.let { CoffeePeekProgressBar(it) }
        }
    }
}

private fun UpdateStep.title() = when (this) {
    UpdateStep.Idle, UpdateStep.UpToDate -> Res.string.settings_update_check
    UpdateStep.Checking -> Res.string.settings_update_checking
    UpdateStep.Available -> Res.string.settings_update_get
    UpdateStep.Downloading -> Res.string.settings_update_downloading
    UpdateStep.Ready -> Res.string.settings_update_install
    UpdateStep.Installing -> Res.string.settings_update_installing
    UpdateStep.CheckFailed, UpdateStep.DownloadFailed, UpdateStep.InstallFailed -> Res.string.settings_update_retry
}

@Composable
private fun UpdateRowState.description(version: String): String = when (step) {
    UpdateStep.Idle, UpdateStep.Checking -> stringResource(Res.string.settings_version, version)
    UpdateStep.UpToDate -> stringResource(Res.string.settings_update_up_to_date)
    UpdateStep.Available -> stringResource(Res.string.settings_update_available)
    UpdateStep.Downloading -> progress?.let { stringResource(Res.string.settings_update_downloaded, "${(it * 100).toInt()}%") }
        ?: stringResource(Res.string.settings_update_preparing)
    UpdateStep.Ready -> stringResource(Res.string.settings_update_ready)
    UpdateStep.Installing -> stringResource(Res.string.settings_update_confirm)
    UpdateStep.CheckFailed -> stringResource(Res.string.settings_update_check_failed)
    UpdateStep.DownloadFailed -> stringResource(Res.string.settings_update_download_failed)
    UpdateStep.InstallFailed -> stringResource(Res.string.settings_update_install_failed)
}

@Composable
private fun SettingsUpdatePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface {
        Column(Modifier.padding(vertical = CoffeePeekDimens.spacing4), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
            listOf(UpdateStep.UpToDate, UpdateStep.Available, UpdateStep.Downloading, UpdateStep.Ready, UpdateStep.DownloadFailed).forEach {
                SettingsUpdateSection(UpdateRowState(it, .4f), SettingsAppInfo("1.0", canCheckForUpdates = true), {})
            }
        }
    }
}

@Preview @Composable private fun SettingsUpdateLightPreview() = SettingsUpdatePreview(false)
@Preview @Composable private fun SettingsUpdateDarkPreview() = SettingsUpdatePreview(true)
