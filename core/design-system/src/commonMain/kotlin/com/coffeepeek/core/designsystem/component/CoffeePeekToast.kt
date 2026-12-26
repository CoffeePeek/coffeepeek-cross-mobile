package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.Res
import com.coffeepeek.core.designsystem.resources.coffeepeek_viewer_close
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekSecondaryAccent
import com.coffeepeek.core.designsystem.theme.coffeePeekStatusForeground
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

enum class CoffeePeekToastTone { Neutral, Success, Error }

/**
 * A compact message for the top of the screen that does not take focus. [message] is announced when it changes;
 * [detail] and [progress] are not, so a running percentage stays silent. A null [icon] shows the loader.
 */
@Composable
fun CoffeePeekToast(
    message: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    icon: ImageVector? = null,
    tone: CoffeePeekToastTone = CoffeePeekToastTone.Neutral,
    progress: Float? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Surface(
        modifier = modifier.widthIn(max = 560.dp).fillMaxWidth(),
        shape = RoundedCornerShape(CoffeePeekDimens.toastRadius),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 8.dp,
    ) {
        Column {
            Row(
                Modifier.heightIn(min = 56.dp).padding(start = CoffeePeekDimens.toastPadding, end = CoffeePeekDimens.spacing1),
                horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToastLeading(icon, tone)
                ToastText(message, detail, Modifier.weight(1f))
                if (actionLabel != null) ToastAction(actionLabel, onAction)
                CoffeePeekPlainIconButton(onClose) {
                    CoffeePeekIcon(CoffeePeekIcons.Close, stringResource(Res.string.coffeepeek_viewer_close),
                        Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (progress != null) CoffeePeekProgressBar(progress)
        }
    }
}

@Composable
private fun ToastLeading(icon: ImageVector?, tone: CoffeePeekToastTone) {
    val colors = MaterialTheme.colorScheme
    if (icon == null) {
        CoffeePeekLoader(size = 24.dp, color = colors.coffeePeekSecondaryAccent)
        return
    }
    CoffeePeekIcon(icon, null, Modifier.size(24.dp), when (tone) {
        CoffeePeekToastTone.Neutral -> colors.coffeePeekSecondaryAccent
        CoffeePeekToastTone.Success -> colors.coffeePeekStatusForeground(isOpen = true)
        CoffeePeekToastTone.Error -> colors.error
    })
}

@Composable
private fun ToastText(message: String, detail: String?, modifier: Modifier) {
    Column(modifier.padding(vertical = CoffeePeekDimens.spacing2)) {
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ToastAction(label: String, onAction: () -> Unit) {
    CoffeePeekFilledButton(onAction, useGlass = false, elevation = null) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun CoffeePeekToastPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(CoffeePeekDimens.spacing4), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            CoffeePeekToast("Checking for updates…", {})
            CoffeePeekToast("You have the latest version", {}, icon = CoffeePeekIcons.CheckCircle, tone = CoffeePeekToastTone.Success)
            CoffeePeekToast("Downloading update", {}, detail = "Downloaded 40%", progress = .4f)
            CoffeePeekToast("Couldn’t install the update. Try again.", {}, icon = CoffeePeekIcons.Error,
                tone = CoffeePeekToastTone.Error, actionLabel = "Retry")
        }
    }
}

@Preview @Composable private fun CoffeePeekToastLightPreview() = CoffeePeekToastPreview(false)
@Preview @Composable private fun CoffeePeekToastDarkPreview() = CoffeePeekToastPreview(true)
