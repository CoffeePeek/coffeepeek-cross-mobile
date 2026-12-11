package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ShelfScanFrameMappingTest {
    @Test fun rotatedFrontKeepsCornerOrderAndPhotoScale() {
        val points = listOf(0.4f to 0.1f, 0.9f to 0.3f, 0.7f to 0.9f, 0.1f to 0.7f)
        val mapping = assertNotNull(BagScanFrame(points).pouchMapping(Size(200f, 400f)))
        val local = listOf(0f to 0f, 92f to 0f, 92f to 132f, 0f to 132f)
        local.zip(points).forEach { (source, target) ->
            val mapped = mapping(source.first, source.second)
            assertEquals(target.first * 200f, mapped.x, 0.001f)
            assertEquals(target.second * 400f, mapped.y, 0.001f)
        }
    }

    @Test fun foldEndpointsStayOnTheirFoundLeftAndRightEdges() {
        val frame = BagScanFrame(listOf(0.2f to 0.1f, 0.8f to 0.2f, 0.9f to 0.9f, 0.1f to 0.8f))
        val mapping = assertNotNull(frame.pouchMapping(Size(100f, 100f)))
        assertEquals(Offset(15f, 45f), mapping(0f, 66f))
        assertEquals(Offset(85f, 55f), mapping(92f, 66f))
    }

    @Test fun incompleteAndNonFiniteFramesAreNotDecorated() {
        val points = listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)
        assertNull(BagScanFrame(points.take(3)).pouchMapping(Size(100f, 100f)))
        assertNull(BagScanFrame(points.dropLast(1) + (Float.NaN to 1f)).pouchMapping(Size(100f, 100f)))
        assertNull(BagScanFrame(points).pouchMapping(Size.Zero))
    }
}
