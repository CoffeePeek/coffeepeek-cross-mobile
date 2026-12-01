package com.coffeepeek.feature.discovery.data.backend

import kotlinx.serialization.Serializable

@Serializable
internal data class EditorialPageDto<T>(val items: List<T> = emptyList(), val nextCursor: String? = null)

/** List and detail share the published summary; the list omits the detail-only fields. */
@Serializable
internal data class EditorialCollectionDto(
    val id: String,
    val slug: String,
    val canonicalPath: String,
    val title: String,
    val publishedRevisionId: String,
    val description: String? = null,
    val scope: String = "Global",
    val cityId: String? = null,
    val cityName: String? = null,
    val cover: EditorialCoverDto? = null,
    val visibleShopCount: Int = 0,
    val publishedAtUtc: String? = null,
    val items: List<EditorialPlaceDto> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
internal data class EditorialCoverDto(val url: String? = null, val thumbnailUrl: String? = null)

@Serializable
internal data class EditorialPlaceDto(
    val address: AddressDto,
    val name: String,
    val coverPhoto: PhotoDto? = null,
    val rating: Double? = null,
    val checkInCount: Int = 0,
    val isOpen: Boolean? = null,
    val cityName: String? = null,
    val streetAddress: String? = null,
    val note: String? = null,
)

@Serializable
internal data class EditorialErrorDto(val errorCode: String? = null, val message: String? = null)
