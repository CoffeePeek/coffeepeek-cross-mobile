package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Taking or choosing a photo remains available while automatic preparation runs in the background. */
@Composable
internal fun ShelfScanIntro(onCamera: () -> Unit, onGallery: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        Text(stringResource(Res.string.shelf_scan_intro_title), Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (!enabled) {
            Text(stringResource(Res.string.shelf_scanner_disabled), style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        ShelfScanExample()
        Text(stringResource(Res.string.shelf_scan_intro_body), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        CoffeePeekButton(stringResource(Res.string.shelf_scan_camera), onCamera,
            leadingIcon = { CoffeePeekIcon(CoffeePeekIcons.Camera, null) })
        ShelfSecondaryButton(stringResource(Res.string.shelf_scan_gallery), onGallery)
    }
}

@Composable
private fun ShelfScanIntroPreview(dark: Boolean, enabled: Boolean = true) = CoffeePeekTheme(darkTheme = dark) {
    ShelfScanIntro({}, {}, Modifier.background(MaterialTheme.colorScheme.background), enabled)
}

@Preview @Composable private fun ShelfScanIntroLightPreview() = ShelfScanIntroPreview(false)
@Preview @Composable private fun ShelfScanIntroDarkPreview() = ShelfScanIntroPreview(true)
@Preview @Composable private fun ShelfScanDisabledLightPreview() = ShelfScanIntroPreview(false, false)
@Preview @Composable private fun ShelfScanDisabledDarkPreview() = ShelfScanIntroPreview(true, false)
