package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.roundToInt

/** Four corners refer to the displayed image, excluding its aspect-fit letterboxing. */
@Composable
internal fun ShelfCropEditor(
    photo: ByteArray, frame: BagScanFrame, valid: Boolean, onMove: (Int, Float, Float) -> Unit,
    onApply: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier,
) {
    val image = rememberShelfBitmap(photo)
    Column(modifier.fillMaxSize().padding(CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        Text(stringResource(Res.string.shelf_crop_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(Res.string.shelf_crop_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        ShelfCropPhoto(image, frame, onMove, Modifier.fillMaxWidth().weight(1f))
        if (!valid) Text(stringResource(Res.string.shelf_crop_invalid), color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        CoffeePeekButton(stringResource(Res.string.shelf_crop_apply), onApply, enabled = valid && image != null)
        ShelfSecondaryButton(stringResource(Res.string.shelf_cancel), onCancel)
    }
}

@Composable
private fun ShelfCropPhoto(image: ImageBitmap?, frame: BagScanFrame, onMove: (Int, Float, Float) -> Unit, modifier: Modifier) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(image) { mutableStateOf(1f) }
    var pan by remember(image) { mutableStateOf(Offset.Zero) }
    val inset = with(LocalDensity.current) { 16.dp.toPx() }
    val base = cropPhotoBounds(viewport, image?.width ?: 0, image?.height ?: 0, inset)
    val viewportSize = Size(viewport.width.toFloat(), viewport.height.toFloat())
    val bounds = cropViewportBounds(base, viewportSize, zoom, pan)
    LaunchedEffect(image, viewport.width > 0 && viewport.height > 0) {
        if (image != null && viewport.width > 0 && viewport.height > 0) {
            val focus = initialCropFocus(base, viewportSize, frame.points)
            zoom = focus.first
            pan = focus.second
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, ShelfPhotoShape).onSizeChanged { viewport = it }.clipToBounds().pointerInput(image, viewport) {
        detectTransformGestures { centroid, delta, scale, _ ->
            val next = (zoom * scale).coerceIn(1f, 6f)
            pan = cropZoomPan(pan, viewportSize, centroid, delta, next / zoom)
            zoom = next
        }
    }.pointerInput(image) {
        detectTapGestures(onDoubleTap = {
            zoom = 1f
            pan = Offset.Zero
        })
    }) {
        if (image != null) ShelfCropImage(image, zoom, pan)
        if (image != null && bounds.width > 0 && bounds.height > 0) {
            ShelfCropOutline(frame, bounds)
            frame.points.forEachIndexed { index, point -> ShelfCropHandle(index, point, bounds, onMove) }
        }
    }
}

@Composable
private fun ShelfCropImage(image: ImageBitmap, zoom: Float, pan: Offset) {
    Image(image, stringResource(Res.string.shelf_scan_photo), Modifier.fillMaxSize().padding(16.dp).graphicsLayer {
        scaleX = zoom
        scaleY = zoom
        translationX = pan.x
        translationY = pan.y
    }, contentScale = ContentScale.Fit)
}

private fun cropPhotoBounds(viewport: IntSize, width: Int, height: Int, inset: Float): Rect {
    if (width <= 0 || height <= 0) return Rect.Zero
    val scale = minOf((viewport.width - 2 * inset).coerceAtLeast(0f) / width, (viewport.height - 2 * inset).coerceAtLeast(0f) / height)
    val w = width * scale
    val h = height * scale
    return Rect((viewport.width - w) / 2, (viewport.height - h) / 2, (viewport.width + w) / 2, (viewport.height + h) / 2)
}

@Composable
private fun ShelfCropOutline(frame: BagScanFrame, bounds: Rect) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val path = Path().apply {
            frame.points.forEachIndexed { index, (x, y) ->
                val point = bounds.point(x, y)
                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
            close()
        }
        drawPath(path, color.copy(alpha = 0.1f))
        drawPath(path, color, style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun ShelfCropHandle(index: Int, point: Pair<Float, Float>, bounds: Rect, onMove: (Int, Float, Float) -> Unit) {
    val position by rememberUpdatedState(point)
    val move by rememberUpdatedState(onMove)
    val label = cropCornerLabel(index)
    val directions = listOf(stringResource(Res.string.shelf_crop_left), stringResource(Res.string.shelf_crop_right),
        stringResource(Res.string.shelf_crop_up), stringResource(Res.string.shelf_crop_down))
    val description = stringResource(Res.string.shelf_crop_position, (point.first * 100).roundToInt(), (point.second * 100).roundToInt())
    val center = bounds.point(point.first, point.second)
    val half = with(LocalDensity.current) { 24.dp.toPx() }
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.offset { IntOffset((center.x - half).roundToInt(), (center.y - half).roundToInt()) }.size(48.dp)
        .semantics {
            contentDescription = label
            stateDescription = description
            customActions = cropNudges(directions) { dx, dy -> move(index, position.first + dx, position.second + dy) }
        }.focusable().pointerInput(index, bounds) {
            var dragged = position
            detectDragGestures(onDragStart = { dragged = position }) { change, delta ->
                change.consume()
                dragged = (dragged.first + delta.x / bounds.width).coerceIn(0f, 1f) to
                    (dragged.second + delta.y / bounds.height).coerceIn(0f, 1f)
                move(index, dragged.first, dragged.second)
            }
        }) {
        drawCircle(Color.Black.copy(alpha = 0.7f), 12.dp.toPx())
        drawCircle(color, 9.dp.toPx())
        drawCircle(Color.White, 4.dp.toPx())
    }
}

private fun cropNudges(labels: List<String>, move: (Float, Float) -> Unit): List<CustomAccessibilityAction> =
    listOf(-0.01f to 0f, 0.01f to 0f, 0f to -0.01f, 0f to 0.01f).mapIndexed { index, (x, y) ->
        CustomAccessibilityAction(labels[index]) {
            move(x, y)
            true
        }
    }

private fun Rect.point(x: Float, y: Float) = Offset(left + x * width, top + y * height)

@Composable
private fun cropCornerLabel(index: Int): String = stringResource(when (index) {
    0 -> Res.string.shelf_crop_top_left
    1 -> Res.string.shelf_crop_top_right
    2 -> Res.string.shelf_crop_bottom_right
    else -> Res.string.shelf_crop_bottom_left
})

@Composable
private fun ShelfCropPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    ShelfCropEditor(byteArrayOf(), BagScanFrame(listOf(.08f to .08f, .92f to .08f, .92f to .92f, .08f to .92f)),
        true, { _, _, _ -> }, {}, {})
}

@Preview @Composable private fun ShelfCropLightPreview() = ShelfCropPreview(false)
@Preview @Composable private fun ShelfCropDarkPreview() = ShelfCropPreview(true)

@Composable
private fun ShelfCropHandlesPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    ShelfCropPhoto(remember { ImageBitmap(300, 400) },
        BagScanFrame(listOf(.08f to .08f, .92f to .08f, .92f to .92f, .08f to .92f)),
        { _, _, _ -> }, Modifier.fillMaxWidth().height(400.dp))
}

@Preview @Composable private fun ShelfCropHandlesLightPreview() = ShelfCropHandlesPreview(false)
@Preview @Composable private fun ShelfCropHandlesDarkPreview() = ShelfCropHandlesPreview(true)
