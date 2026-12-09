package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.data.scan.imaging.Quad
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import kotlin.test.*

class PackLabelImageTest {
    @Test fun labelReadsSelectedAreaOfOriginalAtHigherResolutionThanTheCard() {
        val imaging = LabelImaging()
        packLabelImage(imaging, byteArrayOf(1), BagScanFrame(listOf(.2f to .3f, .8f to .3f, .8f to .9f, .2f to .9f)))
        assertEquals(2400, imaging.decodeLimit)
        val quad = assertNotNull(imaging.quad)
        assertEquals(20.0, quad.x(0), .00001)
        assertEquals(60.0, quad.y(0), .00001)
        assertEquals(80.0, quad.x(2), .00001)
        assertEquals(180.0, quad.y(2), .00001)
    }
    @Test fun originalPhotoPathDoesNotInventACrop() {
        val imaging = LabelImaging()
        packLabelImage(imaging, byteArrayOf(1), null)
        assertNull(imaging.quad)
        assertEquals(1800, imaging.scaleLimit)
    }
}

private class LabelImaging : PackImaging {
    var decodeLimit = 0
    var scaleLimit = 0
    var quad: Quad? = null
    override fun decode(photo: ByteArray, maxSide: Int): PackImage {
        decodeLimit = maxSide
        return PackImage(100, 200, IntArray(20_000))
    }
    override fun scaledDown(image: PackImage, maxSide: Int): PackImage {
        scaleLimit = maxSide
        return image
    }
    override fun rectified(image: PackImage, quad: Quad, width: Int, height: Int): PackImage {
        this.quad = quad
        return PackImage(width, height, IntArray(width * height))
    }
    override fun jpeg(image: PackImage, quality: Int) = error("OCR never encodes or uploads a new card")
}
