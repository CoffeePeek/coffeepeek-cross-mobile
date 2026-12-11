package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** A static framing aid; it neither detects a bag nor consumes focus taps. */
@Composable
internal fun ShelfCameraGuide(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.clearAndSetSemantics { }) {
        val stroke = 3.dp.toPx()
        val contour = shelfScanContour(size, stroke) ?: return@Canvas
        val style = Stroke(stroke, cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 10.dp.toPx())))
        drawPath(contour.outline, color, style = style)
        drawPath(contour.folds, color, style = style)
    }
}

@Composable
private fun ShelfCameraGuidePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Box(Modifier.size(280.dp, 400.dp).background(Color(0xFF3A332E))) {
        ShelfCameraGuide(Modifier.fillMaxSize())
    }
}

@Preview @Composable private fun ShelfCameraGuideLightPreview() = ShelfCameraGuidePreview(false)
@Preview @Composable private fun ShelfCameraGuideDarkPreview() = ShelfCameraGuidePreview(true)
