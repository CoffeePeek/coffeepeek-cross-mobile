package com.coffeepeek.feature.shelf.data.scan

import kotlin.test.*

class PackExposureTest {
    @Test fun globallyDimPhotoIsLiftedWithoutReplacingItsDetailOrGeometry() {
        val pixels = IntArray(400) { if (it % 2 == 0) 0xff302010.toInt() else 0xff604020.toInt() }
        val result = normalizePackExposure(PackImage(20, 20, pixels))
        assertEquals(20, result.width)
        assertEquals(20, result.height)
        assertTrue((result.pixels[0] shr 16 and 255) > 48)
        assertTrue((result.pixels[1] shr 16 and 255) > (result.pixels[0] shr 16 and 255))
        assertContentEquals(pixels, IntArray(400) { if (it % 2 == 0) 0xff302010.toInt() else 0xff604020.toInt() })
    }
    @Test fun darkPackagingWithBrightPrintingIsNotMistakenForUnderexposure() {
        val image = PackImage(20, 20, IntArray(400) { if (it % 4 == 0) 0xffeeeeee.toInt() else 0xff101010.toInt() })
        assertSame(image, normalizePackExposure(image))
    }
    @Test fun correctlyExposedPhotoIsLeftUnchanged() {
        val image = PackImage(20, 20, IntArray(400) { 0xffae8855.toInt() })
        assertSame(image, normalizePackExposure(image))
    }
}
