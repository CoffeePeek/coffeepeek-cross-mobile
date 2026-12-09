package com.coffeepeek.feature.shelf.data.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import com.coffeepeek.feature.shelf.data.scan.imaging.Quad
import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/** The scan's image work on Android's Bitmap, Canvas and ImageDecoder. */
internal object AndroidPackImaging : PackImaging {
    override fun decode(photo: ByteArray, maxSide: Int): PackImage = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(photo))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val factor = maxSide.toFloat() / max(info.size.width, info.size.height)
            if (factor < 1f) decoder.setTargetSize((info.size.width * factor).roundToInt(), (info.size.height * factor).roundToInt())
        }.copy(Bitmap.Config.ARGB_8888, false).image()
    } catch (_: java.io.IOException) {
        throw BagScanFailure(BagScanIssue.UnreadablePhoto)
    }

    override fun scaledDown(image: PackImage, maxSide: Int): PackImage {
        val factor = maxSide.toFloat() / max(image.width, image.height)
        if (factor >= 1f) return image
        return Bitmap.createScaledBitmap(image.bitmap(), (image.width * factor).roundToInt(), (image.height * factor).roundToInt(), true).image()
    }

    override fun rectified(image: PackImage, quad: Quad, width: Int, height: Int): PackImage =
        PackImage(width, height, com.coffeepeek.feature.shelf.data.scan.imaging.rectify(
            image.pixels, image.width, image.height, quad, width, height,
        ))

    override fun jpeg(image: PackImage, quality: Int): ByteArray =
        ByteArrayOutputStream().also { image.bitmap().compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
}

private fun Bitmap.image() = PackImage(width, height, IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) })

private fun PackImage.bitmap(): Bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
