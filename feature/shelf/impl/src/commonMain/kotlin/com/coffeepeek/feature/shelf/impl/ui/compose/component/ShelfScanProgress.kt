package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import com.coffeepeek.feature.shelf.domain.model.BagScanStage
import com.coffeepeek.feature.shelf.impl.resources.shelf_auto_enhance
import com.coffeepeek.feature.shelf.impl.resources.Res
import com.coffeepeek.feature.shelf.impl.resources.shelf_scan_title
import com.coffeepeek.feature.shelf.impl.resources.shelf_repair_cancel
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The photo and the scanner's stages as they run, so a few seconds do not look like a hang: a sweep while it looks for the
 * bag, then the found [frame] outlined. [onPhotoBounds] tells the screen where the photo is, for the card peeling off it.
 */
@Composable
internal fun ShelfScanProgress(
    photo: ByteArray, stagesDone: Set<BagScanStage>, frame: BagScanFrame?, revealing: Boolean, onPhotoBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier, card: ByteArray? = null, onRevealed: () -> Unit = {}, stages: List<BagScanStage> = BagScanStage.entries, onCancelRepair: (() -> Unit)? = null,
) {
    // The photo takes its own height (at most the room left), and the stages follow right under it, centred as one group.
    Column(modifier.fillMaxSize().padding(CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3, Alignment.CenterVertically)) {
        ShelfPhotoBox(photo, Modifier.fillMaxWidth().weight(1f, fill = false), onBounds = onPhotoBounds) {
            if (frame == null && !revealing) ShelfScanSweep()
            if (frame != null) ShelfFrameReveal(frame)
            if (revealing && card != null) ShelfScanCardReveal(card, frame, onRevealed)
        }
        Text(stringResource(Res.string.shelf_scan_title), Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        ShelfScanStagesRunning(stagesDone, stages = stages)
        if (onCancelRepair != null) ShelfSecondaryButton(stringResource(Res.string.shelf_repair_cancel), onCancelRepair)
    }
}

@Composable
private fun ShelfScanProgressPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    ShelfScanProgress(byteArrayOf(), setOf(BagScanStage.Segmentation, BagScanStage.Front), null, false, {},
        Modifier.background(MaterialTheme.colorScheme.background))
}

@Preview @Composable private fun ShelfScanProgressLightPreview() = ShelfScanProgressPreview(false)
@Preview @Composable private fun ShelfScanProgressDarkPreview() = ShelfScanProgressPreview(true)
