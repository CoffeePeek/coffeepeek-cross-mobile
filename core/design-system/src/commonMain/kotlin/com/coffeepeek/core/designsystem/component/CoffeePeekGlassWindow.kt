package com.coffeepeek.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.modifier.coffeePeekLiquidGlass
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekReduceMotion
import kotlinx.coroutines.withContext
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * A small glass card over the dimmed screen. It pops in and settles with a slight tilt; with reduced motion it only fades.
 * Back and a tap outside close it. The glass shows the nearest [CoffeePeekMenuBackdrop].
 */
@Composable
fun CoffeePeekGlassWindow(visible: Boolean, title: String, dismissLabel: String, onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    val progress = remember { Animatable(0f) }
    val reduceMotion = coffeePeekReduceMotion()
    LaunchedEffect(visible, reduceMotion) {
        val target = if (visible) 1f else 0f
        if (reduceMotion) withContext(PlainFade) { progress.animateTo(target, tween(150)) }
        else progress.animateTo(target, if (visible) spring(0.68f, Spring.StiffnessMediumLow) else tween(170))
    }
    val shown by remember { derivedStateOf { progress.value > 0f } }
    if (!visible && !shown) return
    CoffeePeekFullScreenDialog(onDismiss, darkSystemBarIcons = MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(interactionSource = null, indication = null, onClickLabel = dismissLabel, onClick = onDismiss))
            CoffeePeekGlassWindowCard(Modifier.safeDrawingPadding().padding(CoffeePeekDimens.spacing6)
                .glassWindowMotion(reduceMotion) { progress.value }.semantics { paneTitle = title }, content)
        }
    }
}

/** The system scale is zero here and would make the fade a jump. */
private object PlainFade : MotionDurationScale { override val scaleFactor = 1f }

private fun Modifier.glassWindowMotion(reduceMotion: Boolean, progress: () -> Float): Modifier = graphicsLayer {
    val value = progress()
    // Solid early on, or the page would show through the text while the card still grows.
    alpha = (if (reduceMotion) value else value * 2.5f).coerceIn(0f, 1f)
    rotationZ = if (reduceMotion) WINDOW_TILT else WINDOW_TILT * value + 5f * (1f - value)
    scaleX = if (reduceMotion) 1f else 0.78f + 0.22f * value
    scaleY = scaleX
}

private const val WINDOW_TILT = -3f

@Composable
private fun CoffeePeekGlassWindowCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.widthIn(max = 340.dp).fillMaxWidth()
        .coffeePeekLiquidGlass(RoundedCornerShape(CoffeePeekDimens.cardRadius), LocalCoffeePeekMenuBackdrop.current, shadowElevation = 16.dp)
        .pointerInput(Unit) { detectTapGestures {} }
        .verticalScroll(rememberScrollState())
        .padding(horizontal = CoffeePeekDimens.spacing6, vertical = CoffeePeekDimens.spacing8),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3),
        content = content)
}

@Composable
private fun CoffeePeekGlassWindowPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) {
        CoffeePeekGlassWindowCard(Modifier.padding(32.dp).glassWindowMotion(false) { 1f }) {
            Text("CoffeePeek", style = MaterialTheme.typography.headlineSmall)
            Text("A short explanation on two lines", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Preview @Composable private fun CoffeePeekGlassWindowLightPreview() = CoffeePeekGlassWindowPreview(false)
@Preview @Composable private fun CoffeePeekGlassWindowDarkPreview() = CoffeePeekGlassWindowPreview(true)
