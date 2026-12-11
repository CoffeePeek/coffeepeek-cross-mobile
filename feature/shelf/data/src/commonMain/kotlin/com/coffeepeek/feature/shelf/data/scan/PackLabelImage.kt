package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.data.scan.imaging.Quad
import com.coffeepeek.feature.shelf.data.scan.imaging.outputSize
import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.usecase.isValidBagScanFrame

/** OCR uses original photographed pixels at higher resolution than the shelf thumbnail, never generated detail. */
internal fun packLabelImage(imaging: PackImaging, photo: ByteArray, frame: BagScanFrame?): PackImage {
    val source = imaging.decode(photo, 2400)
    if (frame == null) return imaging.scaledDown(source, 1800)
    if (!isValidBagScanFrame(frame)) throw BagScanFailure(BagScanIssue.InvalidFrame)
    val quad = Quad(DoubleArray(8) { i ->
        if (i % 2 == 0) frame.points[i / 2].first * source.width.toDouble()
        else frame.points[i / 2].second * source.height.toDouble()
    })
    val (width, height) = quad.outputSize(1800)
    return imaging.rectified(source, quad, width, height)
}
