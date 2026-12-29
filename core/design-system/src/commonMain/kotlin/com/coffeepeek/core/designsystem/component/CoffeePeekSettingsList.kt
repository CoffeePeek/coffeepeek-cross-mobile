package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun CoffeePeekSettingsSection(
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.padding(horizontal = CoffeePeekDimens.settingsPagePadding)) {
        Text(
            text = title.lowercase(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing3),
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing3).padding(top = CoffeePeekDimens.spacing1),
            )
        }
        Spacer(Modifier.height(CoffeePeekDimens.spacing2))
        Card(
            shape = RoundedCornerShape(CoffeePeekDimens.cardRadius),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            content()
        }
    }
}

@Composable
fun CoffeePeekSettingsRow(
    icon: ImageVector,
    label: String,
    description: String? = null,
    onClick: () -> Unit,
    showArrow: Boolean = true,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconColors: CoffeePeekIconBadgeColors = CoffeePeekIconBadgePalette.Cyan,
    role: Role = Role.Button,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = role, onClick = onClick)
            .padding(
                horizontal = CoffeePeekDimens.settingsRowPaddingH,
                vertical = CoffeePeekDimens.settingsRowPaddingV,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoffeePeekIconBadge(icon = icon, colors = iconColors)
        Spacer(Modifier.width(CoffeePeekDimens.spacing3))
        CoffeePeekSettingsRowText(label, description, Modifier.weight(1f))
        Spacer(Modifier.width(CoffeePeekDimens.spacing2))
        if (trailing != null) {
            trailing()
        } else if (showArrow) {
            CoffeePeekIcon(
                imageVector = CoffeePeekIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(CoffeePeekDimens.settingsIconSize).scale(
                    scaleX = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f,
                    scaleY = 1f,
                ),
            )
        }
    }
}

@Composable
private fun CoffeePeekSettingsRowText(label: String, description: String?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        if (!description.isNullOrBlank()) {
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CoffeePeekSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
        thickness = 1.dp,
    )
}

@Composable
private fun CoffeePeekSettingsListPreviewContent(darkTheme: Boolean) = CoffeePeekTheme(darkTheme = darkTheme) {
    Surface {
        CoffeePeekSettingsSection("General") {
            CoffeePeekSettingsRow(CoffeePeekIcons.Settings, "Appearance", onClick = {})
            CoffeePeekSettingsDivider()
            CoffeePeekSettingsRow(CoffeePeekIcons.Notifications, "Notifications", description = "Push unavailable on this device", onClick = {}, enabled = false)
        }
    }
}

@Preview @Composable private fun CoffeePeekSettingsListLightPreview() = CoffeePeekSettingsListPreviewContent(false)
@Preview @Composable private fun CoffeePeekSettingsListDarkPreview() = CoffeePeekSettingsListPreviewContent(true)

@Composable
private fun CoffeePeekSettingsLargeTextPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
        Surface(Modifier.width(320.dp)) {
            CoffeePeekSettingsSection("Settings") {
                CoffeePeekSettingsRow(CoffeePeekIcons.Settings, "App appearance",
                    description = "Choose a light, dark, or system theme", onClick = {})
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekSettingsLargeLightPreview() = CoffeePeekSettingsLargeTextPreview(false)
@Preview @Composable private fun CoffeePeekSettingsLargeDarkPreview() = CoffeePeekSettingsLargeTextPreview(true)

@Composable
private fun CoffeePeekSettingsSwitchRolePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface {
        CoffeePeekSettingsSection("Settings") {
            listOf(false, true).forEach { checked ->
                CoffeePeekSettingsRow(CoffeePeekIcons.Notifications, "Notifications", "App notification preference", {},
                    modifier = Modifier.semantics { toggleableState = ToggleableState(checked) }, role = Role.Switch,
                    trailing = { CoffeePeekSwitch(checked, null, Modifier.clearAndSetSemantics { }) })
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekSettingsSwitchRoleLightPreview() = CoffeePeekSettingsSwitchRolePreview(false)
@Preview @Composable private fun CoffeePeekSettingsSwitchRoleDarkPreview() = CoffeePeekSettingsSwitchRolePreview(true)
