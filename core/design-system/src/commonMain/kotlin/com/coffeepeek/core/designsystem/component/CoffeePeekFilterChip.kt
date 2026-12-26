package com.coffeepeek.core.designsystem.component


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.icons.CoffeePeekMapIcon
import com.coffeepeek.core.designsystem.icons.coffeePeekMapIconPainter
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.CoffeePeekTokens
import com.coffeepeek.core.designsystem.theme.coffeePeekSecondaryAccent
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * A glass filter pill with a tinted selected state and checkbox accessibility semantics.
 * The 44.dp visual sits inside a 48.dp touch target; both can grow with the label.
 */
@Composable
fun CoffeePeekFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    leadingPainter: Painter? = null,
    enabled: Boolean = true,
    maxLines: Int = 1,
) {
    val leading = leadingPainter ?: leadingIcon?.let { coffeePeekIconPainter(it) }
    val trailing = trailingIcon?.let { coffeePeekIconPainter(it) }
    if (enabled && maxLines == 1 && CoffeePeekNativeFilterChip(label, selected, onClick, modifier, leading, trailing)) return
    CoffeePeekGlassFilterChip(label, selected, onClick, modifier, leading, trailing, enabled, maxLines)
}

@Composable
private fun CoffeePeekGlassFilterChip(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier,
    leadingIcon: Painter?, trailingIcon: Painter?,
    enabled: Boolean, maxLines: Int,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val colors = MaterialTheme.colorScheme
    val foreground = if (selected) colors.onPrimary else colors.onSurface
    Box(modifier.heightIn(min = CoffeePeekDimens.glassControlSize)
        .alpha(if (enabled) 1f else 0.5f)
        .coffeePeekGlassPress(pressed, enabled)
        .toggleable(selected, interactions, indication = null, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() }),
        contentAlignment = Alignment.Center) {
        Box(Modifier.padding(vertical = 2.dp).heightIn(min = CoffeePeekTokens.touchTarget),
            contentAlignment = Alignment.Center) {
            CoffeePeekNativeControlBackground(Modifier.matchParentSize(), prominent = selected,
                tint = if (selected) colors.primary else null, pressed = pressed)
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (leadingIcon != null) CoffeePeekIcon(leadingIcon, null, Modifier.size(18.dp),
                    tint = if (selected) foreground else colors.coffeePeekSecondaryAccent)
                Text(label, color = foreground, style = MaterialTheme.typography.labelMedium, maxLines = maxLines)
                if (trailingIcon != null) CoffeePeekIcon(trailingIcon, null, Modifier.size(16.dp), tint = foreground)
            }
        }
    }
}

@Composable
private fun FilterChipPreviewContent(darkTheme: Boolean) = CoffeePeekTheme(darkTheme = darkTheme) {
    androidx.compose.material3.Surface {
        Column {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoffeePeekFilterChip("Open", selected = false, onClick = {}, leadingIcon = CoffeePeekIcons.Time)
                CoffeePeekFilterChip("New", selected = true, onClick = {}, leadingIcon = CoffeePeekIcons.Sparkle)
                CoffeePeekFilterChip("Nearby", selected = false, onClick = {}, leadingIcon = CoffeePeekIcons.Distance)
            }
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoffeePeekFilterChip("Specialty", false, {}, leadingPainter = coffeePeekMapIconPainter(CoffeePeekMapIcon.Specialty))
                CoffeePeekFilterChip("Coffee shop", true, {}, leadingPainter = coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop))
                CoffeePeekFilterChip("Cafe", false, {}, leadingPainter = coffeePeekMapIconPainter(CoffeePeekMapIcon.Cafe))
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekFilterChipLightPreview() = FilterChipPreviewContent(darkTheme = false)
@Preview @Composable private fun CoffeePeekFilterChipDarkPreview() = FilterChipPreviewContent(darkTheme = true)
