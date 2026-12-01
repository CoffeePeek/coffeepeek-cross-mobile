package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Original processing beam; found-object decoration belongs to ShelfFrameReveal. */
@Composable
internal fun ShelfScanSweep(modifier: Modifier = Modifier) {
    val position by rememberInfiniteTransition(label = "processing beam").animateFloat(
        initialValue = -0.2f, targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing)), label = "beam position",
    )
    ShelfScanSweepContent(position, modifier)
}

@Composable
private fun ShelfScanSweepContent(position: Float, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { }) {
        val band = size.height * 0.22f
        val center = position * size.height
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, color.copy(alpha = 0.32f), Color.Transparent),
            startY = center - band, endY = center + band))
        drawLine(color.copy(alpha = 0.8f), Offset(0f, center), Offset(size.width, center), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun ShelfScanSweepPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Box(Modifier.size(280.dp, 400.dp).background(Color(0xFF3A332E))) {
        ShelfScanSweepContent(0.5f)
    }
}

@Preview @Composable private fun ShelfScanSweepLightPreview() = ShelfScanSweepPreview(false)
@Preview @Composable private fun ShelfScanSweepDarkPreview() = ShelfScanSweepPreview(true)
