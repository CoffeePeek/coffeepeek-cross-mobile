package com.coffeepeek.feature.discovery.data.mapper

import com.coffeepeek.feature.discovery.data.backend.EditorialCollectionDto
import com.coffeepeek.feature.discovery.data.backend.EditorialPlaceDto
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionDetail
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionPlace
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionScope
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionSummary
import com.coffeepeek.feature.discovery.domain.model.ShopSummary

internal fun EditorialCollectionDto.toEditorialSummary(urls: EditorialMediaUrls): EditorialCollectionSummary {
    require(canonicalPath == "/picks/$slug" && publishedRevisionId.isNotBlank() && id.isNotBlank())
    val kind = EditorialCollectionScope.valueOf(scope)
    return EditorialCollectionSummary(
        id, slug, canonicalPath, title, publishedRevisionId, description,
        kind, cityId, cityName, urls.resolve(cover?.url), urls.resolve(cover?.thumbnailUrl),
        visibleShopCount.coerceAtLeast(0), publishedAtUtc,
    )
}

internal fun EditorialCollectionDto.toEditorialDetail(urls: EditorialMediaUrls) = EditorialCollectionDetail(
    toEditorialSummary(urls), items.map { it.toEditorialPlace(urls) }, nextCursor?.takeIf(String::isNotBlank),
)

internal fun EditorialPlaceDto.toEditorialPlace(urls: EditorialMediaUrls): EditorialCollectionPlace {
    require(address.slug.isNotBlank())
    val photo = urls.resolve(coverPhoto?.urls?.card) ?: urls.resolve(coverPhoto?.fullUrl)
    val shop = ShopSummary(
        id = address.slug, title = name, rating = rating?.takeIf { it.isFinite() && it > 0 && it <= 5 },
        checkInCount = checkInCount.coerceAtLeast(0), address = streetAddress,
        photoUrl = photo, isOpen = isOpen == true,
    )
    return EditorialCollectionPlace(shop, cityName, note, isOpen)
}
