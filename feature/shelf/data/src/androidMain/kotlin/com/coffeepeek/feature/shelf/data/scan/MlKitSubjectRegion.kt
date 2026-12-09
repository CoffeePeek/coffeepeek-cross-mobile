package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import java.nio.FloatBuffer

/** ML Kit per-object masks have their own dimensions and origin, unlike its full foreground mask. */
internal fun copySubjectRegion(
    buffer: FloatBuffer?, left: Int, top: Int, width: Int, height: Int, imageWidth: Int, imageHeight: Int,
): FloatArray {
    if (imageWidth <= 0 || imageHeight <= 0 || imageWidth.toLong() * imageHeight > Int.MAX_VALUE ||
        left < 0 || top < 0 || width <= 0 || height <= 0 ||
        left.toLong() + width > imageWidth || top.toLong() + height > imageHeight) {
        throw BagScanFailure(BagScanIssue.Failed)
    }
    val source = copySubjectConfidence(buffer, width * height)
    return try {
        val full = FloatArray(imageWidth * imageHeight)
        for (row in 0 until height) source.copyInto(full, (top + row) * imageWidth + left, row * width, (row + 1) * width)
        full
    } catch (_: OutOfMemoryError) {
        throw BagScanFailure(BagScanIssue.OutOfMemory)
    }
}
