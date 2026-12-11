package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekFilterChip
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.feature.shelf.api.ShelfCameraSession
import com.coffeepeek.feature.shelf.api.ShelfCameraStatus
import com.coffeepeek.feature.shelf.impl.resources.*
import kotlinx.coroutines.*

/** A short, bounded sample of the live preview, never a photo upload or an automatic torch change. */
@Composable
internal fun ShelfLowLightHint(session: ShelfCameraSession, modifier: Modifier = Modifier) {
    var dim by remember(session) { mutableStateOf(false) }
    LaunchedEffect(session, session.status, session.torch) {
        dim = false
        if (session.status != ShelfCameraStatus.Ready || !session.torchAvailable || session.torch) return@LaunchedEffect
        var darkFrames = 0
        repeat(5) {
            delay(1500)
            val snapshot = session.snapshot() ?: return@repeat
            darkFrames = if (withContext(Dispatchers.Default) { shelfPreviewIsDim(snapshot) }) darkFrames + 1 else 0
            if (darkFrames >= 2) {
                dim = true
                return@LaunchedEffect
            }
        }
    }
    ShelfLowLightHintContent(dim, { session.setTorch(true) }, modifier)
}

private fun shelfPreviewIsDim(image: ImageBitmap): Boolean {
    val pixels = image.toPixelMap()
    var sum = 0.0
    var count = 0
    for (y in 0 until image.height step (image.height / 16).coerceAtLeast(1)) {
        for (x in 0 until image.width step (image.width / 16).coerceAtLeast(1)) {
            val color = pixels[x, y]
            sum += .2126 * color.red + .7152 * color.green + .0722 * color.blue
            count++
        }
    }
    return count > 0 && sum / count < .18
}

@Composable
private fun ShelfLowLightHintContent(visible: Boolean, enable: () -> Unit, modifier: Modifier = Modifier) {
    if (visible) CoffeePeekFilterChip(stringResource(Res.string.shelf_flash_suggest), false, enable, modifier)
}

@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable private fun FlashLightPreview() = com.coffeepeek.core.designsystem.theme.CoffeePeekTheme(darkTheme = false) {
    ShelfLowLightHintContent(true, {})
}
@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable private fun FlashDarkPreview() = com.coffeepeek.core.designsystem.theme.CoffeePeekTheme(darkTheme = true) {
    ShelfLowLightHintContent(true, {})
}
