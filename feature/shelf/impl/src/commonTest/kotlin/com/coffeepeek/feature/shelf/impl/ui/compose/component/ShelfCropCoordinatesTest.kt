package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.ui.geometry.*
import kotlin.test.*

class ShelfCropCoordinatesTest {
    private val viewport = Size(400f, 700f)
    private val photo = Rect(16f, 74f, 384f, 626f)

    @Test fun initialFocusMakesSmallOffCentrePackLargeAndCentredWithoutChangingCorners() {
        val corners = listOf(.3f to .5f, .7f to .5f, .7f to .8f, .3f to .8f)
        val (zoom, pan) = initialCropFocus(photo, viewport, corners)
        assertTrue(zoom > 1f)
        val fitted = cropViewportBounds(photo, viewport, zoom, pan)
        assertEquals(200f, fitted.left + .5f * fitted.width, .001f)
        assertEquals(350f, fitted.top + .65f * fitted.height, .001f)
    }

    @Test fun noZoomDoesNotMoveThePhotographOrItsOutline() {
        assertEquals(photo, cropViewportBounds(photo, viewport, 1f, Offset.Zero))
    }
    @Test fun pinchKeepsTheSameSourcePointUnderTheFingers() {
        val centroid = Offset(120f, 280f)
        val pan = cropZoomPan(Offset.Zero, viewport, centroid, Offset.Zero, 2f)
        val zoomed = cropViewportBounds(photo, viewport, 2f, pan)
        assertEquals((centroid.x - photo.left) / photo.width, (centroid.x - zoomed.left) / zoomed.width, .00001f)
        assertEquals((centroid.y - photo.top) / photo.height, (centroid.y - zoomed.top) / zoomed.height, .00001f)
    }
    @Test fun panningChangesOnlyViewportCoordinatesNeverTheSavedNormalizedCorners() {
        val first = cropViewportBounds(photo, viewport, 3f, Offset.Zero)
        val second = cropViewportBounds(photo, viewport, 3f, Offset(37f, -23f))
        val normalized = Offset(.25f, .8f)
        val displayed = Offset(first.left + normalized.x * first.width, first.top + normalized.y * first.height)
        val draggedView = displayed + Offset(37f, -23f)
        assertEquals(normalized.x, (draggedView.x - second.left) / second.width, .00001f)
        assertEquals(normalized.y, (draggedView.y - second.top) / second.height, .00001f)
    }
}
