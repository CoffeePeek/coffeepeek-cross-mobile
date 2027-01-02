package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

// Settings-style grouped list: footnote header, rounded card, growing 48dp-minimum rows.

private val GroupShape = RoundedCornerShape(CoffeePeekDimens.radiusMd)
private val RowMinHeight = 48.dp
private val RowInset = 16.dp

@Composable
fun CoffeePeekGroupSection(
    title: String? = null,
    trailing: String? = null,
    footer: String? = null,
    prominentTitle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        if (title != null || trailing != null) Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RowInset)
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (title != null) Text(
                text = title.lowercase(),
                style = if (prominentTitle) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                color = if (prominentTitle) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            ) else Spacer(Modifier.weight(1f))
            if (trailing != null) {
                Text(text = trailing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(MaterialTheme.colorScheme.surface),
            content = content,
        )
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = RowInset).padding(top = 6.dp),
            )
        }
    }
}

@Composable
fun CoffeePeekCheckmarkRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = RowMinHeight)
            .padding(horizontal = RowInset, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (checked) {
            CoffeePeekIcon(
                imageVector = CoffeePeekIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Accent-coloured action row, e.g. «Показать все» or «Добавить…». */
@Composable
fun CoffeePeekActionRow(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = RowMinHeight)
            .padding(horizontal = RowInset, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            CoffeePeekIcon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Text(text = label, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun CoffeePeekRowSeparator(modifier: Modifier = Modifier.padding(start = RowInset)) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
    )
}

/** Theme-owned full-size switch thumb; the whole row is the sole accessible toggle target. */
@Composable
fun CoffeePeekSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = RowMinHeight)
            .padding(horizontal = RowInset, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        CoffeePeekSwitch(
            checked = checked,
            onCheckedChange = null, // row handles the toggle
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/** Label + value + iOS UIStepper (− | +). */
@Composable
fun CoffeePeekStepperRow(
    label: String,
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .padding(horizontal = RowInset, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(CoffeePeekDimens.radiusSm))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperHalf("−", decreaseDescription, onDecrease)
            VerticalDivider(
                modifier = Modifier.height(18.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
            )
            StepperHalf("+", increaseDescription, onIncrease)
        }
    }
}

@Composable
private fun StepperHalf(symbol: String, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CoffeePeekGroupedRowsPreviewContent(darkTheme: Boolean) = CoffeePeekTheme(darkTheme = darkTheme) {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CoffeePeekGroupSection("Options") {
                CoffeePeekCheckmarkRow("Selected option", true, {})
                CoffeePeekRowSeparator()
                CoffeePeekActionRow("Action", {})
                CoffeePeekSwitchRow("Notifications", true, {})
                CoffeePeekStepperRow("Quantity", "2", {}, {}, "Decrease", "Increase")
            }
            CoffeePeekGroupSection("Working days", trailing = "7 of 7", prominentTitle = true) {
                CoffeePeekCheckmarkRow("Monday", true, {})
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekGroupedRowsLightPreview() = CoffeePeekGroupedRowsPreviewContent(false)
@Preview @Composable private fun CoffeePeekGroupedRowsDarkPreview() = CoffeePeekGroupedRowsPreviewContent(true)

// Keep the crowded settings-row scenario together to inspect large type and RTL.
@Composable
private fun CoffeePeekGroupedRowsAdaptivePreviewContent(darkTheme: Boolean, direction: LayoutDirection) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalLayoutDirection provides direction,
        LocalDensity provides Density(density.density, fontScale = 2f)) {
        CoffeePeekTheme(darkTheme = darkTheme) {
            Surface {
                Column(Modifier.width(320.dp).verticalScroll(rememberScrollState()).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${direction.name} · fontScale 2.0 · Manrope")
                    CoffeePeekTopBar("A long app title", "Back", onBack = {})
                    CoffeePeekButton("Continue setting up the app", {})
                    CoffeePeekGroupSection("Options") {
                        CoffeePeekStepperRow("Number of servings", "12", {}, {}, "Decrease", "Increase")
                        var checked by remember { mutableStateOf(false) }
                        CoffeePeekSwitchRow("Get notified about changes", checked, { checked = it })
                        CoffeePeekCheckmarkRow("A long choice option label", true, {})
                        CoffeePeekActionRow("Configure options", {})
                    }
                    CoffeePeekSettingsRow(CoffeePeekIcons.Settings, "App appearance settings",
                        description = "System theme", onClick = {})
                    var selection by remember { mutableStateOf("First") }
                    CoffeePeekCapsuleSegmentedControl(listOf("First", "Second"), selection, { it }, { selection = it })
                    CoffeePeekTextField("Name", "Coffee", {}, "Enter a name", errorText = "Check the value")
                    CoffeePeekSearchField("Coffee", {}, "Search", "Clear search")
                }
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekGroupedRowsLargeFontLtrLightPreview() = CoffeePeekGroupedRowsAdaptivePreviewContent(false, LayoutDirection.Ltr)
@Preview @Composable private fun CoffeePeekGroupedRowsLargeFontLtrDarkPreview() = CoffeePeekGroupedRowsAdaptivePreviewContent(true, LayoutDirection.Ltr)
@Preview @Composable private fun CoffeePeekGroupedRowsLargeFontRtlLightPreview() = CoffeePeekGroupedRowsAdaptivePreviewContent(false, LayoutDirection.Rtl)
@Preview @Composable private fun CoffeePeekGroupedRowsLargeFontRtlDarkPreview() = CoffeePeekGroupedRowsAdaptivePreviewContent(true, LayoutDirection.Rtl)
