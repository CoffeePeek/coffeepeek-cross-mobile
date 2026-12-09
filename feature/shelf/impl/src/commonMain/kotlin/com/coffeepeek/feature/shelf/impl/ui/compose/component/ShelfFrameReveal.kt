package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.animation.core.*
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekReduceMotion
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame

/** Found-object reveal: draw the pouch and folds, then move the dashes while processing. */
@Composable
internal fun ShelfFrameReveal(frame: BagScanFrame, modifier: Modifier = Modifier, dim: Float = 0.45f) {
    val reducedMotion = coffeePeekReduceMotion()
    val progress = remember(frame) { Animatable(0f) }
    LaunchedEffect(frame, reducedMotion) {
        if (reducedMotion) progress.snapTo(1f)
        else progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val phase = if (reducedMotion) 0f else movingFrameDashes()
    ShelfFrameRevealContent(frame, progress.value, modifier, dim, phase)
}

@Composable
private fun movingFrameDashes(): Float {
    val transition = rememberInfiniteTransition(label = "shelf-frame-processing")
    val phase by transition.animateFloat(0f, 24f,
        infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "dash-phase")
    return phase
}

@Composable
private fun ShelfFrameRevealContent(frame: BagScanFrame, progress: Float, modifier: Modifier = Modifier, dim: Float = 0.45f, phase: Float = 0f) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { }) {
        val contour = frame.scanContour(size) ?: return@Canvas
        val outside = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addPath(contour.outline)
        }
        drawPath(outside, Color.Black.copy(alpha = dim * progress))
        val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 10.dp.toPx()), phase.dp.toPx()))
        val outlineProgress = (progress / 0.75f).coerceIn(0f, 1f)
        drawPath(contour.outline.revealed(outlineProgress), color, style = stroke)
        val foldsProgress = ((progress - 0.75f) / 0.25f).coerceIn(0f, 1f)
        drawPath(contour.folds, color.copy(alpha = foldsProgress), style = stroke)
    }
}

private fun Path.revealed(progress: Float): Path {
    if (progress >= 1f) return this
    val measure = PathMeasure().apply { setPath(this@revealed, true) }
    return Path().also { measure.getSegment(0f, measure.length * progress, it, true) }
}

@Composable
private fun ShelfFrameRevealPreview(dark: Boolean, progress: Float = 1f) = CoffeePeekTheme(darkTheme = dark) {
    val frame = BagScanFrame(listOf(0.22f to 0.12f, 0.83f to 0.18f, 0.86f to 0.87f, 0.14f to 0.82f))
    Box(Modifier.size(280.dp, 400.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
        ShelfFrameRevealContent(frame, progress)
    }
}

@Preview @Composable private fun ShelfFrameRevealLightPreview() = ShelfFrameRevealPreview(false)
@Preview @Composable private fun ShelfFrameRevealDarkPreview() = ShelfFrameRevealPreview(true)
@Preview @Composable private fun ShelfFrameRevealDrawingLightPreview() = ShelfFrameRevealPreview(false, 0.6f)
@Preview @Composable private fun ShelfFrameRevealDrawingDarkPreview() = ShelfFrameRevealPreview(true, 0.6f)
