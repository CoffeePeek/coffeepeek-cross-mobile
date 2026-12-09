package com.coffeepeek.feature.shelf.data.scan

/** Lift only globally underexposed photos; a dark package with bright printing is left alone. No generated detail. */
internal fun normalizePackExposure(image: PackImage): PackImage {
    val samples = image.pixels.indices.step((image.pixels.size / 4096).coerceAtLeast(1)).map {
        val pixel = image.pixels[it]
        ((pixel shr 16 and 255) * 0.2126 + (pixel shr 8 and 255) * 0.7152 + (pixel and 255) * 0.0722)
    }.sorted()
    if (samples.isEmpty()) return image
    val median = samples[samples.size / 2]
    if (median >= 70 || samples[(samples.lastIndex * .95).toInt()] >= 160) return image
    val gain = (90 / median.coerceAtLeast(25.0)).coerceIn(1.0, 1.7)
    val pixels = image.pixels.map { color ->
        val red = ((color shr 16 and 255) * gain).toInt().coerceAtMost(255)
        val green = ((color shr 8 and 255) * gain).toInt().coerceAtMost(255)
        val blue = ((color and 255) * gain).toInt().coerceAtMost(255)
        (color and -0x1000000) or (red shl 16) or (green shl 8) or blue
    }.toIntArray()
    return PackImage(image.width, image.height, pixels)
}
