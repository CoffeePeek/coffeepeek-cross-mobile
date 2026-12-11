package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.coffeepeek.core.designsystem.theme.coffeePeekReduceMotion
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import kotlin.math.roundToInt

/** Photo-local reveal: normalized source corners never pass through window or root offsets. */
@Composable
internal fun ShelfScanCardReveal(card: ByteArray, frame: BagScanFrame?, onDone: () -> Unit) {
    val image = rememberShelfBitmap(card)
    val alpha = remember(card) { Animatable(0f) }
    val done by rememberUpdatedState(onDone)
    val reduceMotion = coffeePeekReduceMotion()
    LaunchedEffect(card, image, reduceMotion) {
        if (image == null) return@LaunchedEffect
        alpha.animateTo(1f, tween(if (reduceMotion) 0 else 600))
        done()
    }
    if (image != null && frame != null) ShelfScanRevealLayer(image, frame, alpha.value)
}

@Composable
private fun ShelfScanRevealLayer(image: androidx.compose.ui.graphics.ImageBitmap, frame: BagScanFrame, alpha: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val left = frame.points.minOf { it.first } * size.width
        val top = frame.points.minOf { it.second } * size.height
        val width = (frame.points.maxOf { it.first } * size.width - left).roundToInt().coerceAtLeast(1)
        val height = (frame.points.maxOf { it.second } * size.height - top).roundToInt().coerceAtLeast(1)
        drawImage(image, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(width, height), alpha = alpha)
    }
}

@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable private fun RevealLightPreview() = com.coffeepeek.core.designsystem.theme.CoffeePeekTheme(darkTheme = false) {
    ShelfScanRevealLayer(remember { androidx.compose.ui.graphics.ImageBitmap(300, 400) }, previewFrame(), .7f)
}
@org.jetbrains.compose.ui.tooling.preview.Preview
@Composable private fun RevealDarkPreview() = com.coffeepeek.core.designsystem.theme.CoffeePeekTheme(darkTheme = true) {
    ShelfScanRevealLayer(remember { androidx.compose.ui.graphics.ImageBitmap(300, 400) }, previewFrame(), .7f)
}
private fun previewFrame() = BagScanFrame(listOf(.2f to .2f, .8f to .2f, .8f to .8f, .2f to .8f))
