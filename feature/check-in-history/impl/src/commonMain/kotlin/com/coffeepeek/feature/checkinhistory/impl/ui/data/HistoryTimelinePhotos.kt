package com.coffeepeek.feature.checkinhistory.impl.ui.data

import com.coffeepeek.feature.checkinhistory.domain.model.HomeHistoryEntry
import com.coffeepeek.feature.checkinhistory.domain.model.PersonalCheckIn
import com.coffeepeek.core.designsystem.component.CoffeePeekPhotoStripSources

internal fun PersonalCheckIn.timelinePhotos() = CoffeePeekPhotoStripSources(photoUrls, photoThumbnailUrls, photoDetailUrls)

internal fun HomeHistoryEntry.timelinePhotos() = CoffeePeekPhotoStripSources(
    photos.map { it.url }, photos.map { it.thumbnailUrl ?: it.url }, photos.map { it.detailUrl ?: it.url },
)

/** A hidden bag stays hidden; an absent or not-yet-generated thumbnail uses its issued original. */
internal fun HomeHistoryEntry.timelineBagPhoto(): String? = shelfBagCard?.let {
    it.thumbnailUrl?.takeIf(String::isNotBlank) ?: it.url.takeIf(String::isNotBlank)
}
