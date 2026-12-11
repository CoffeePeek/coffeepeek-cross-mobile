package com.coffeepeek.feature.homecheckin.data.mapper

import com.coffeepeek.feature.homecheckin.data.backend.HomeDto
import com.coffeepeek.feature.homecheckin.data.backend.HomePhotoDto
import com.coffeepeek.feature.homecheckin.data.backend.HomePhotoVariantDto
import kotlin.test.*

class HomePreparationBagPhotoTest {
    private val original = "/api/v1/check-ins/home/photos/bag?signature=issued"
    private val entry = HomeDto("home", "2026-12-07T08:00:00Z", "2026-12-07")

    @Test fun bagUsesReadyThumbEvenWhenGalleryFeedVariantIsAbsent() {
        val thumb = HomePhotoVariantDto("thumb", "image/png", "/bag-thumb?signature=thumb", 96, 128, 42)
        val photo = entry.copy(shelfBagPhoto = HomePhotoDto("bag", original, variants = listOf(thumb)))
            .toDomain("https://api.example").shelfBagPhoto
        assertEquals("https://api.example/bag-thumb?signature=thumb", photo?.thumbnailUrl)
        assertEquals("https://api.example$original", photo?.url)
    }

    @Test fun pendingBagVariantsUseTheProtectedCopyAndDoNotAlterGalleryRules() {
        val photo = HomePhotoDto("bag", original, variants = emptyList())
        val mapped = entry.copy(shelfBagPhoto = photo, photos = listOf(photo.copy(id = "gallery")))
            .toDomain("https://api.example")
        assertEquals("https://api.example$original", mapped.shelfBagPhoto?.thumbnailUrl)
        assertEquals("", mapped.photos.single().thumbnailUrl)
    }

    @Test fun anAbsentBagNeverBorrowsAnUnrelatedGalleryPhoto() {
        val mapped = entry.copy(photos = listOf(HomePhotoDto("gallery", original))).toDomain("https://api.example")
        assertNull(mapped.shelfBagPhoto)
    }
}
