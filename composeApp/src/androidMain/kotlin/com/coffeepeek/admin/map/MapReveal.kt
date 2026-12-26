package com.coffeepeek.admin.map

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import com.coffeepeek.core.designsystem.theme.reducedMotionDuration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.maps.MapView

private const val MAP_FADE_MS = 300

/** Without a network the map never finishes drawing; it must not stay covered. */
private const val MAP_REVEAL_TIMEOUT_MS = 2_500L

/** Covers the map until streets and markers are drawn, then reveals them together instead of one after another. */
@Composable
internal fun Modifier.revealWhenRendered(mapView: MapView, styled: Boolean): Modifier {
    val cover = remember(mapView) { Animatable(1f) }
    var drawn by remember(mapView) { mutableStateOf(false) }
    val hasStyle by rememberUpdatedState(styled)
    DisposableEffect(mapView) {
        val listener = MapView.OnDidFinishRenderingFrameListener { fully, _, _ -> if (fully && hasStyle) drawn = true }
        mapView.addOnDidFinishRenderingFrameListener(listener)
        onDispose { mapView.removeOnDidFinishRenderingFrameListener(listener) }
    }
    val duration = reducedMotionDuration(MAP_FADE_MS)
    LaunchedEffect(cover) {
        withTimeoutOrNull(MAP_REVEAL_TIMEOUT_MS) { snapshotFlow { drawn }.first { it } }
        cover.animateTo(0f, tween(duration))
    }
    val color = MaterialTheme.colorScheme.surface
    return drawWithContent {
        drawContent()
        if (cover.value > 0f) drawRect(color, alpha = cover.value)
    }
}
