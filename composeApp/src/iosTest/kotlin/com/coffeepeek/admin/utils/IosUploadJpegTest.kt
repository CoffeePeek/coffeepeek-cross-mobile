@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.coffeepeek.admin.utils

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageOrientation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IosUploadJpegTest {
    @Test fun aLargeSidewaysPhotoIsUploadedUprightWithinTheAndroidLimits() {
        val sideways = UIImage.imageWithCGImage(solid(4_000.0, 3_000.0).CGImage, 1.0, UIImageOrientation.UIImageOrientationRight)
        val jpeg = assertNotNull(uploadJpeg(sideways))
        assertTrue(jpeg.size <= 4 * 1024 * 1024)
        val uploaded = UIImage(data = jpeg.usePinned { NSData.dataWithBytes(it.addressOf(0), jpeg.size.toULong()) })
        assertEquals(1_920.0 to 2_560.0, uploaded.size.useContents { width to height })
    }

    private fun solid(width: Double, height: Double): UIImage {
        val format = UIGraphicsImageRendererFormat().apply { scale = 1.0 }
        return UIGraphicsImageRenderer(size = CGSizeMake(width, height), format = format).imageWithActions { context ->
            UIColor.orangeColor.setFill()
            context?.fillRect(CGRectMake(0.0, 0.0, width, height))
        }
    }
}
