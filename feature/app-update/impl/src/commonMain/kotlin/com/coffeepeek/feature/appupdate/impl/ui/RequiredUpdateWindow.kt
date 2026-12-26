package com.coffeepeek.feature.appupdate.impl.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.coffeepeek.core.designsystem.component.CoffeePeekFilledButton
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.component.CoffeePeekOutlinedButton
import com.coffeepeek.core.designsystem.component.coffeePeekIconPainter
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.icons.CoffeePeekMapIcon
import com.coffeepeek.core.designsystem.icons.coffeePeekMapIconPainter
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import com.coffeepeek.feature.appupdate.impl.resources.Res
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_downloading
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_downloading_percent
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_installing
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_ready
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_required
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_starting
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_body_verifying
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_cancel
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_download
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_install
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_retry
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_downloading
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_installing
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_ready
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_required
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_starting
import com.coffeepeek.feature.appupdate.impl.resources.appupdate_title_verifying
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Blocks an unsupported version: it cannot be closed, only the update itself moves it forward. */
@Composable
internal fun RequiredUpdateWindow(transfer: InstallationState, onUpdate: () -> Unit, onCancel: () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), contentAlignment = Alignment.TopCenter) {
            RequiredUpdateCard(transfer, onUpdate, onCancel, Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
private fun RequiredUpdateCard(transfer: InstallationState, onUpdate: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.widthIn(max = 560.dp).fillMaxWidth(),
        shape = RoundedCornerShape(CoffeePeekDimens.cardRadius),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                UpdateStatusIcon(transfer)
                UpdateDescription(transfer, Modifier.weight(1f))
            }
            transfer.error?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            RequiredUpdateAction(transfer, onUpdate, onCancel)
        }
    }
}

@Composable
private fun UpdateDescription(transfer: InstallationState, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(transfer.stage.title()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        val percent = transfer.progress?.takeIf { transfer.stage == InstallationStage.Downloading }
        Text(
            if (percent != null) stringResource(Res.string.appupdate_body_downloading_percent, "${(percent * 100).toInt()}%")
            else stringResource(transfer.stage.body()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun InstallationStage.title() = when (this) {
    InstallationStage.Available -> Res.string.appupdate_title_required
    InstallationStage.Starting -> Res.string.appupdate_title_starting
    InstallationStage.Downloading -> Res.string.appupdate_title_downloading
    InstallationStage.Verifying -> Res.string.appupdate_title_verifying
    InstallationStage.Ready -> Res.string.appupdate_title_ready
    InstallationStage.Installing -> Res.string.appupdate_title_installing
}

private fun InstallationStage.body() = when (this) {
    InstallationStage.Available -> Res.string.appupdate_body_required
    InstallationStage.Starting -> Res.string.appupdate_body_starting
    InstallationStage.Downloading -> Res.string.appupdate_body_downloading
    InstallationStage.Verifying -> Res.string.appupdate_body_verifying
    InstallationStage.Ready -> Res.string.appupdate_body_ready
    InstallationStage.Installing -> Res.string.appupdate_body_installing
}

@Composable
private fun RequiredUpdateAction(transfer: InstallationState, onUpdate: () -> Unit, onCancel: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = CoffeePeekDimens.buttonHeight)
    val shape = RoundedCornerShape(CoffeePeekDimens.buttonRadius)
    if (transfer.busy) {
        if (transfer.canCancel) CoffeePeekOutlinedButton(
            onClick = onCancel, modifier = modifier, shape = shape, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) { Text(stringResource(Res.string.appupdate_cancel), color = MaterialTheme.colorScheme.onSurface) }
        return
    }
    val label = when {
        transfer.stage == InstallationStage.Ready -> Res.string.appupdate_install
        transfer.error != null -> Res.string.appupdate_retry
        else -> Res.string.appupdate_download
    }
    CoffeePeekFilledButton(onClick = onUpdate, modifier = modifier, shape = shape) {
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

@Composable
private fun UpdateStatusIcon(transfer: InstallationState) {
    val tint = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier.size(52.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (transfer.busy) {
            CoffeePeekLoader(size = 36.dp, color = tint, strokeWidth = 4.dp,
                progress = transfer.progress.takeIf { transfer.stage == InstallationStage.Downloading })
        } else CoffeePeekIcon(
            painter = if (transfer.stage == InstallationStage.Ready) coffeePeekIconPainter(CoffeePeekIcons.Check)
                else coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun RequiredUpdatePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RequiredUpdateCard(InstallationState(), {}, {})
        RequiredUpdateCard(InstallationState(stage = InstallationStage.Downloading, downloadedBytes = 40, totalBytes = 100, canCancel = true), {}, {})
        RequiredUpdateCard(InstallationState(stage = InstallationStage.Ready), {}, {})
    }
}

@Preview @Composable private fun RequiredUpdateLightPreview() = RequiredUpdatePreview(false)
@Preview @Composable private fun RequiredUpdateDarkPreview() = RequiredUpdatePreview(true)
