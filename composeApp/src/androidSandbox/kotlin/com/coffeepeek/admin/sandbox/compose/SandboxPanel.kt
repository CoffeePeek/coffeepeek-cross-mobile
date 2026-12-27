package com.coffeepeek.admin.sandbox.compose

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.coffeepeek.R
import com.coffeepeek.admin.sandbox.backend.SandboxFeed
import com.coffeepeek.admin.sandbox.backend.SandboxModes
import com.coffeepeek.core.designsystem.component.CoffeePeekFullScreenDialog
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsDivider
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsRow
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsSection
import com.coffeepeek.core.designsystem.component.CoffeePeekTopBar
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme

/** The Sandbox settings: a list of what can be changed, then one page per setting that explains every choice. */
@Composable
internal fun SandboxPanel(groups: List<SandboxGroup>, onOrdinary: () -> Unit, onPackProbe: () -> Unit, onClose: () -> Unit) {
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    val setting = groups.flatMap { it.settings }.firstOrNull { it.title == opened }
    val back = { if (setting == null) onClose() else opened = null }
    CoffeePeekFullScreenDialog(back, darkSystemBarIcons = MaterialTheme.colorScheme.background.luminance() > .5f) {
        if (setting != null) SandboxChoicePage(setting, back)
        else SandboxPanelList(groups, { opened = it.title }, onOrdinary, onPackProbe, onClose)
    }
}

/** A page of the panel: a title, a way back and an explanation above the content. */
@Composable
internal fun SandboxPanelPage(@StringRes title: Int, @StringRes about: Int, @StringRes backDescription: Int, onBack: () -> Unit, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            CoffeePeekTopBar(stringResource(title), stringResource(backDescription), onBack = onBack, titleMaxLines = 2)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = CoffeePeekDimens.spacing3),
                Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
                Text(stringResource(about), Modifier.padding(horizontal = CoffeePeekDimens.settingsPagePadding),
                    MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                content()
            }
        }
    }
}

@Composable
private fun SandboxPanelList(groups: List<SandboxGroup>, onOpen: (SandboxSetting) -> Unit, onOrdinary: () -> Unit, onPackProbe: () -> Unit, onClose: () -> Unit) =
    SandboxPanelPage(R.string.sandbox_panel_title, R.string.sandbox_panel_about, R.string.sandbox_panel_close, onClose) {
        val changed = groups.flatMap { it.settings }.filter { it.changed }
        if (changed.isNotEmpty()) SandboxChangedSection(changed, onOpen, onOrdinary)
        groups.forEach { group ->
            CoffeePeekSettingsSection(stringResource(group.title)) {
                Column {
                    group.settings.forEachIndexed { index, setting ->
                        if (index > 0) CoffeePeekSettingsDivider()
                        SandboxSettingRow(setting) { onOpen(setting) }
                    }
                    if (group.title == R.string.sandbox_group_tools) {
                        CoffeePeekSettingsDivider()
                        CoffeePeekSettingsRow(CoffeePeekIcons.CropBounds, stringResource(R.string.sandbox_pack_probe_title),
                            stringResource(R.string.sandbox_pack_probe_about), onPackProbe)
                    }
                }
            }
        }
    }

@Composable
private fun SandboxSettingRow(setting: SandboxSetting, onClick: () -> Unit) =
    CoffeePeekSettingsRow(setting.icon, stringResource(setting.title), stringResource(setting.choices[setting.selected].text.title), onClick)

/** The forgotten switch is the usual reason for an odd screen, so the special modes come first with one way back. */
@Composable
private fun SandboxChangedSection(changed: List<SandboxSetting>, onOpen: (SandboxSetting) -> Unit, onOrdinary: () -> Unit) =
    CoffeePeekSettingsSection(stringResource(R.string.sandbox_panel_changed)) {
        Column {
            changed.forEach { setting -> SandboxSettingRow(setting) { onOpen(setting) }; CoffeePeekSettingsDivider() }
            CoffeePeekSettingsRow(CoffeePeekIcons.Retry, stringResource(R.string.sandbox_panel_ordinary), onClick = onOrdinary, showArrow = false)
        }
    }

@PreviewLightDark @Composable private fun SandboxPanelListPreview() = CoffeePeekTheme {
    SandboxPanelList(SandboxPanelState(SandboxModes(feed = SandboxFeed.Failure)).groups(null), {}, {}, {}, {})
}
