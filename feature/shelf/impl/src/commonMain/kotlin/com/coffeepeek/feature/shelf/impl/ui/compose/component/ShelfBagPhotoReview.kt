package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.domain.model.BagScanMode
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import com.coffeepeek.feature.shelf.impl.ui.compose.previewToday
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** A large, reversible comparison: switching the preview never changes what will be saved. */
@Composable
internal fun ShelfBagPhotoReview(state: ShelfAddState, onAction: (ShelfAddAction) -> Unit, onRetake: () -> Unit, onBounds: (Rect) -> Unit) {
    var source by remember(state.result) { mutableStateOf(false) }
    var expanded by remember(state.photo) { mutableStateOf(false) }
    val bytes = if (source) state.photo?.bytes else state.result?.card?.bytes
    val expand = stringResource(Res.string.shelf_photo_expand)
    Text(stringResource(Res.string.shelf_photo_review), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (bytes != null) ShelfPhotoBox(bytes, Modifier.fillMaxWidth().height(300.dp)
                .clickable(role = Role.Button, onClickLabel = expand) { expanded = true }, onBounds = onBounds) {
                ShelfReviewIcon(CoffeePeekIcons.Camera, stringResource(Res.string.shelf_retake_camera), onRetake,
                    !state.busy, Modifier.align(Alignment.BottomEnd).padding(8.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShelfReviewIcon(CoffeePeekIcons.Copy, stringResource(if (source) Res.string.shelf_processed else Res.string.shelf_original),
                { source = !source }, !state.busy)
            ShelfReviewIcon(CoffeePeekIcons.Polygon, stringResource(Res.string.shelf_crop_edit),
                { onAction(ShelfAddAction.EditBounds) }, !state.busy)

        }
    }
    if (source && state.scanOptions.mode != BagScanMode.Original)
        CoffeePeekTextButton({ onAction(ShelfAddAction.UseOriginal) }, enabled = !state.busy) {
            Text(stringResource(Res.string.shelf_use_original))
        }
    Text(stringResource(if (source) Res.string.shelf_original else Res.string.shelf_processed),
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (expanded) ShelfPhotoReviewDialog(state, source, { source = it }) { expanded = false }
}

@Composable
private fun ShelfReviewIcon(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    CoffeePeekIconButton(onClick, modifier.size(48.dp), enabled = enabled, contentDescription = label) {
        CoffeePeekIcon(icon, null, Modifier.size(24.dp))
    }
}

@Composable
private fun ShelfPhotoComparisonChoice(source: Boolean, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        CoffeePeekFilterChip(stringResource(Res.string.shelf_processed), !source, { onChange(false) })
        CoffeePeekFilterChip(stringResource(Res.string.shelf_original), source, { onChange(true) })
    }
}

@Composable
private fun ShelfPhotoReviewDialog(state: ShelfAddState, source: Boolean, onSource: (Boolean) -> Unit, onClose: () -> Unit) {
    CoffeePeekFullScreenDialog(onDismiss = onClose) {
        CoffeePeekScaffold(topBar = {
            CoffeePeekTopBar(stringResource(Res.string.shelf_photo_review), stringResource(Res.string.shelf_add_close), onBack = onClose)
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(CoffeePeekDimens.spacing4),
                verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
                ShelfPhotoComparisonChoice(source, onSource)
                val bytes = if (source) state.photo?.bytes else state.result?.card?.bytes
                if (bytes != null) ShelfScanPhoto(bytes, null, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun ShelfPhotoReviewPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Column { ShelfBagPhotoReview(ShelfAddState(previewToday), {}, {}, {}) }
}

@Preview @Composable private fun ShelfPhotoReviewLightPreview() = ShelfPhotoReviewPreview(false)
@Preview @Composable private fun ShelfPhotoReviewDarkPreview() = ShelfPhotoReviewPreview(true)
