package com.coffeepeek.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.coffeepeek.core.designsystem.resources.Res
import com.coffeepeek.core.designsystem.resources.coffeepeek_photo_loading
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.reducedMotionDuration
import com.coffeepeek.core.media.ImageUrl
import com.coffeepeek.core.media.LocalImageEnvironment
import com.coffeepeek.core.media.resolveImageData
import com.coffeepeek.core.media.image.FullScreenPhotoPresence
import com.coffeepeek.core.media.image.rememberImageResource
import io.kamel.core.Resource
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val PHOTO_FADE_MS = 220

/** Preview-first image; higher quality waits for visibility and yields to an open gallery.
 * A photo that was not ready at once fades in over a quiet tone; [placeholderContent] is only for a missing or failed photo.
 * [onDecodedSize] reports the displayed source's usable dimensions in pixels; [onFailed] reports that [data] cannot be loaded.
 */
@Composable
fun CoffeePeekImage(
    data: Any, placeholder: DrawableResource? = null, error: DrawableResource? = null,
    contentScale: ContentScale = ContentScale.Crop, modifier: Modifier = Modifier, contentDescription: String? = null,
    alignment: Alignment = Alignment.Center, highQualityData: Any? = null, upgradeDelayMillis: Long = 1_500L, showLoader: Boolean = false,
    onDecodedSize: ((Size) -> Unit)? = null,
    placeholderContent: (@Composable (Modifier) -> Unit)? = null,
    onFailed: (() -> Unit)? = null,
) {
    val base = LocalImageEnvironment.current.apiBaseUrl
    val preview = resolveImageData(data, base)
    val detail = highQualityData?.let { resolveImageData(it, base) }?.takeUnless { it == preview || it is ImageUrl && it.url.isBlank() }
    var visible by remember(preview, detail) { mutableStateOf(false) }
    val result = rememberProgressiveImageResult(preview, detail, upgradeDelayMillis, visible)
    if (onDecodedSize != null) ReportDecodedSize(result, preview, detail, onDecodedSize)
    if (onFailed != null && result is Resource.Failure) ReportFailure(preview, onFailed)
    val observed = modifier.imageVisibility(detail != null && upgradeDelayMillis > 0) { visible = it }
    val missing = preview is ImageUrl && preview.url.isBlank() && result is Resource.Loading
    val settled = missing || result !is Resource.Loading
    val shown = if (placeholder == null) observed.photoAppearance(preview, settled, loadingTone(showLoader)) else observed
    CoffeePeekImageContent(result, missing, placeholder, error, showLoader, contentScale, shown, contentDescription, alignment, placeholderContent)
}

/** Quiet while the photo loads: no brand block flashes before every picture. */
@Composable
private fun loadingTone(loader: Boolean): Color =
    MaterialTheme.colorScheme.surfaceVariant.let { if (loader) it.copy(alpha = 0.3f) else it }

/** Reveals the photo over [tone]; one already in memory is shown at once, and a renewed one does not fade again. */
@Composable
private fun Modifier.photoAppearance(key: Any, settled: Boolean, tone: Color): Modifier {
    val progress = remember(key) { Animatable(if (settled) 1f else 0f) }
    val duration = reducedMotionDuration(PHOTO_FADE_MS)
    LaunchedEffect(progress, settled) { if (settled) progress.animateTo(1f, tween(duration)) }
    return drawBehind { if (progress.value < 1f) drawRect(tone, alpha = 1f - progress.value) }
        .graphicsLayer { alpha = progress.value }
}

@Composable
private fun ReportDecodedSize(result: Resource<Painter>, preview: Any, detail: Any?, onDecodedSize: (Size) -> Unit) {
    val size = (result as? Resource.Success)?.value?.intrinsicSize ?: return
    if (!size.isSpecified || !size.width.isFinite() || !size.height.isFinite() || size.width <= 0f || size.height <= 0f) return
    val callback by rememberUpdatedState(onDecodedSize)
    LaunchedEffect(preview, detail, size) { callback(size) }
}

@Composable
private fun ReportFailure(preview: Any, onFailed: () -> Unit) {
    val callback by rememberUpdatedState(onFailed)
    LaunchedEffect(preview) { callback() }
}

@Composable
private fun rememberProgressiveImageResult(preview: Any, detail: Any?, upgradeDelay: Long, visible: Boolean): Resource<Painter> {
    var ready by remember(preview, detail) { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val foreground = lifecycle.isAtLeast(Lifecycle.State.STARTED)
    val mayUpgrade = detail != null && foreground && (upgradeDelay <= 0 || visible && !FullScreenPhotoPresence.active)
    LaunchedEffect(preview, detail, mayUpgrade, upgradeDelay) {
        if (mayUpgrade && !ready) {
            delay(upgradeDelay.coerceAtLeast(0))
            ready = true
        }
    }
    var detailLoaded by remember(preview, detail) { mutableStateOf(false) }
    var settled by remember(preview, detail) { mutableStateOf(false) }
    val small = rememberImageResource(preview, renewPermission = !detailLoaded)
    SideEffect { if (small is Resource.Success || small is Resource.Failure) settled = true }
    val large = if (detail != null && settled && (ready || upgradeDelay <= 0)) rememberImageResource(detail, mayUpgrade) else null
    SideEffect { detailLoaded = large is Resource.Success }
    return if (large is Resource.Success) large else small
}

@Composable
private fun CoffeePeekImageContent(
    result: Resource<Painter>, missing: Boolean, placeholder: DrawableResource?, error: DrawableResource?, loader: Boolean,
    scale: ContentScale, modifier: Modifier, description: String?, alignment: Alignment,
    placeholderContent: (@Composable (Modifier) -> Unit)?,
) {
    val loading = placeholder?.let { painterResource(it) }
        ?: ColorPainter(loadingTone(loader))
    val painter = when (result) {
        is Resource.Success -> result.value
        is Resource.Failure -> error?.let { painterResource(it) } ?: loading
        is Resource.Loading -> loading
    }
    val content: @Composable () -> Unit = {
        val branded = placeholderContent != null && (missing || result is Resource.Failure && error == null)
        if (branded) placeholderContent(modifier)
        else if (placeholderContent != null && result is Resource.Loading) Image(painter, description, modifier.fillMaxSize())
        else Image(painter, description, modifier, contentScale = scale, alignment = alignment)
    }
    if (loader) Box(contentAlignment = Alignment.Center) {
        content()
        if (result is Resource.Loading) CoffeePeekLoader(stringResource(Res.string.coffeepeek_photo_loading))
    } else content()
}

private fun Modifier.imageVisibility(enabled: Boolean, onVisible: (Boolean) -> Unit): Modifier = if (!enabled) this else
    onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        val total = coordinates.size.width.toDouble() * coordinates.size.height
        onVisible(total > 0 && bounds.width.toDouble() * bounds.height / total >= 0.5)
    }

@Preview @Composable private fun CoffeePeekImageLightPreview() = CoffeePeekTheme(darkTheme = false) {
    CoffeePeekImage(data = "", modifier = Modifier.size(120.dp), contentScale = ContentScale.Fit,
        showLoader = true, onDecodedSize = {})
}
@Preview @Composable private fun CoffeePeekImageDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    CoffeePeekImage(data = "", modifier = Modifier.size(120.dp), contentScale = ContentScale.Fit,
        showLoader = true, onDecodedSize = {})
}
