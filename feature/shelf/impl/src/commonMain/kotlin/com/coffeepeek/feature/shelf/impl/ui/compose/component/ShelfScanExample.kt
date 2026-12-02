package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** A deliberately drawn explanation of the photo becoming a cropped card on a shelf, not a sample scan. */
@Composable
internal fun ShelfScanExample(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val background = MaterialTheme.colorScheme.surfaceVariant
    val label = stringResource(Res.string.shelf_scan_example_accessibility)
    Column(modifier.fillMaxWidth().background(background, RoundedCornerShape(CoffeePeekDimens.cardRadius))
        .padding(CoffeePeekDimens.spacing3).clearAndSetSemantics { contentDescription = label }) {
        Canvas(Modifier.fillMaxWidth().height(164.dp)) { drawExample(accent, ink, surface) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.shelf_scan_example_before), Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium)
            Text(stringResource(Res.string.shelf_scan_example_after), Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun DrawScope.drawExample(accent: Color, ink: Color, surface: Color) {
    val unit = minOf(size.width / 300f, size.height / 164f)
    val left = size.width * 0.25f
    val right = size.width * 0.75f
    drawPhotoFrame(left, unit, ink)
    drawPouchAt(Offset(left, 80 * unit), unit * 0.84f, -7f, accent, ink, surface)
    drawConversionArrow((left + right) / 2f, unit, accent)
    drawShelfRail(right, unit, ink)
    drawPouchAt(Offset(right, 78 * unit), unit, 0f, accent, ink, surface)
}

private fun DrawScope.drawPhotoFrame(center: Float, unit: Float, ink: Color) {
    val origin = Offset(center - 54 * unit, 8 * unit)
    val frame = Size(108 * unit, 140 * unit)
    drawRoundRect(ink.copy(alpha = 0.025f), origin, frame, CornerRadius(14 * unit))
    drawRoundRect(ink.copy(alpha = 0.24f), origin, frame, CornerRadius(14 * unit), style = Stroke(1.2f * unit))
}

private fun DrawScope.drawPouchAt(center: Offset, unit: Float, angle: Float, accent: Color, ink: Color, surface: Color) = withTransform({
    translate(center.x, center.y)
    rotate(angle, Offset.Zero)
    scale(unit, unit, Offset.Zero)
    translate(-46f, -66f)
}) { drawShelfScanPack(accent, ink, surface) }

private fun DrawScope.drawConversionArrow(center: Float, unit: Float, accent: Color) {
    val left = center - 13 * unit
    val right = center + 12 * unit
    val y = 77 * unit
    drawLine(accent, Offset(left, y), Offset(right, y), 2.5f * unit, StrokeCap.Round)
    drawLine(accent, Offset(right - 5 * unit, y - 5 * unit), Offset(right, y), 2.5f * unit, StrokeCap.Round)
    drawLine(accent, Offset(right - 5 * unit, y + 5 * unit), Offset(right, y), 2.5f * unit, StrokeCap.Round)
}

private fun DrawScope.drawShelfRail(center: Float, unit: Float, ink: Color) {
    drawLine(ink.copy(alpha = 0.24f), Offset(center - 50 * unit, 138 * unit),
        Offset(center + 50 * unit, 138 * unit), 1.5f * unit, StrokeCap.Round)
}

@Composable
private fun ShelfScanExamplePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) { ShelfScanExample() }

@Preview @Composable private fun ShelfScanExampleLightPreview() = ShelfScanExamplePreview(false)
@Preview @Composable private fun ShelfScanExampleDarkPreview() = ShelfScanExamplePreview(true)

@Composable
private fun ShelfScanExampleCompactPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
        ShelfScanExample(Modifier.width(288.dp))
    }
}

@Preview @Composable private fun ShelfScanExampleCompactLightPreview() = ShelfScanExampleCompactPreview(false)
@Preview @Composable private fun ShelfScanExampleCompactDarkPreview() = ShelfScanExampleCompactPreview(true)
