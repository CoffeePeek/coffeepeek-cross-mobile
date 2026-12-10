package com.coffeepeek.feature.roaster.domain.model

data class RoasterDetails(
    val id: String,
    val address: RoasterAddress,
    val name: String,
    val about: String?,
    val location: RoasterLocation?,
    val contact: RoasterContact?,
    val photos: List<RoasterPhoto>,
    val shops: List<RoasterShop>,
    /** Null when the server does not send a shelf (older backend): the section is not shown. */
    val coffeeShelf: RoasterCoffeeShelf? = null,
)

data class RoasterLocation(val address: String, val latitude: Double?, val longitude: Double?)

data class RoasterContact(val instagramLink: String?, val siteLink: String?)

data class RoasterPhoto(val id: String, val url: String, val sortIndex: Int)

data class RoasterShop(val slug: String, val name: String, val photoUrl: String?, val address: RoasterAddress)

/**
 * Available coffees in the server's order. [items] is what is loaded so far, [previewItems] the next bags shown
 * blurred; they are never counted as loaded. [nextOffset] is where the next page starts; [shelfVersion] pins it.
 */
data class RoasterCoffeeShelf(
    val totalAvailableCount: Int,
    val hasMore: Boolean,
    val shelfVersion: String,
    val items: List<RoasterShelfBag>,
    val previewItems: List<RoasterShelfBag>,
    val nextOffset: Int,
)

/** [minPrice], [currency] and [weightGrams] describe one available offer. */
data class RoasterShelfBag(
    val id: String,
    val slug: String,
    val name: String,
    val subtitle: String?,
    val image: RoasterShelfBagImage,
    val minPrice: Double,
    val currency: String,
    val weightGrams: Int?,
)

sealed interface RoasterShelfBagImage {
    /** A transparent bag drawn straight on the shelf; [fallbackUrl] replaces it when it cannot be loaded. */
    data class Cutout(val url: String, val fallbackUrl: String?, val aspectRatio: Float?) : RoasterShelfBagImage
    /** The original photo in a rounded card, or a placeholder when [url] is null. */
    data class Card(val url: String?) : RoasterShelfBagImage
}
