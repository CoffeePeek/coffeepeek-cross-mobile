package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.modifier.LocalCoffeePeekGlassHazeState
import com.coffeepeek.core.designsystem.modifier.coffeePeekLiquidGlass
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import dev.chrisbanes.haze.HazeState
import org.jetbrains.compose.ui.tooling.preview.Preview

val CoffeePeekShelfLedgeHeight = 26.dp
/** How far the ledge rises in front of the bags standing on it. */
val CoffeePeekShelfLedgeOverlap = 10.dp
private val CoffeePeekShelfLedgeShape = RoundedCornerShape(10.dp)

/** A decorative glass rail in front of a row of bags, shared by the user's shelf and roaster coffee shelves. */
@Composable
fun CoffeePeekShelfLedge(modifier: Modifier = Modifier, hazeState: HazeState? = LocalCoffeePeekGlassHazeState.current) {
    val fastener = MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.fillMaxWidth().height(CoffeePeekShelfLedgeHeight)
        .coffeePeekLiquidGlass(CoffeePeekShelfLedgeShape, hazeState)
        .shelfGlassFasteners(fastener).clearAndSetSemantics { })
}

private fun Modifier.shelfGlassFasteners(color: Color): Modifier = drawWithCache {
    val radius = 3.5.dp.toPx()
    val inset = 14.dp.toPx()
    onDrawWithContent {
        drawContent()
        drawShelfFastener(Offset(inset, size.height / 2), radius, color)
        drawShelfFastener(Offset(size.width - inset, size.height / 2), radius, color)
    }
}

private fun DrawScope.drawShelfFastener(center: Offset, radius: Float, color: Color) {
    drawCircle(Color.Black.copy(alpha = .12f), radius + .5.dp.toPx(), center + Offset(0f, 1.dp.toPx()))
    drawCircle(Brush.linearGradient(listOf(Color.White.copy(alpha = .9f), color.copy(alpha = .7f)),
        center - Offset(radius, radius), center + Offset(radius, radius)), radius, center)
    val slot = Offset(radius * .5f, -radius * .5f)
    drawLine(color.copy(alpha = .8f), center - slot, center + slot, .75.dp.toPx())
}

@Composable
private fun CoffeePeekShelfLedgePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Box(Modifier.background(MaterialTheme.colorScheme.background).padding(CoffeePeekDimens.spacing4)) { CoffeePeekShelfLedge() }
}

@Preview @Composable private fun CoffeePeekShelfLedgeLightPreview() = CoffeePeekShelfLedgePreview(false)
@Preview @Composable private fun CoffeePeekShelfLedgeDarkPreview() = CoffeePeekShelfLedgePreview(true)
