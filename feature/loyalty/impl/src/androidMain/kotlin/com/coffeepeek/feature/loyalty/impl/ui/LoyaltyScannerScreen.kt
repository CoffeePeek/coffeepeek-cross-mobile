package com.coffeepeek.feature.loyalty.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.coffeepeek.core.designsystem.component.CoffeePeekFullScreenDialog
import com.coffeepeek.core.designsystem.component.CoffeePeekImagePlaceholder
import com.coffeepeek.core.designsystem.component.CoffeePeekScaffold
import com.coffeepeek.core.designsystem.component.CoffeePeekTopBar
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.impl.resources.*

@Composable
fun LoyaltyScannerScreen(onRead: (String) -> Unit, onClose: () -> Unit) {
    CoffeePeekFullScreenDialog(onClose) {
        LoyaltyScannerContent(onClose) { modifier -> LoyaltyQrCamera(modifier, onRead) }
    }
}

@Composable
private fun LoyaltyScannerContent(onClose: () -> Unit, camera: @Composable (Modifier) -> Unit) {
    CoffeePeekScaffold(Modifier.fillMaxSize(), topBar = {
        CoffeePeekTopBar(stringResource(Res.string.loyalty_scanner_title), stringResource(Res.string.loyalty_close), onBack = onClose)
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(CoffeePeekDimens.spacing4),
            verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
            Text(stringResource(Res.string.loyalty_scanner_hint), style = MaterialTheme.typography.bodyLarge)
            camera(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(CoffeePeekDimens.cardRadius)))
        }
    }
}

@PreviewLightDark
@Composable
private fun LoyaltyScannerPreview() = CoffeePeekTheme {
    Surface { LoyaltyScannerContent({}) { CoffeePeekImagePlaceholder(it) } }
}
