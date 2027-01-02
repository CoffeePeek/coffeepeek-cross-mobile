package com.coffeepeek.feature.shop.impl.ui.compose.model

import com.coffeepeek.feature.shop.api.ShopDetailContext

internal data class ShopDetailEventEnvelope(val event: ShopDetailEvent, val sessionGeneration: Int)

internal sealed interface ShopDetailEvent {
    data class BlockAuthor(val author: com.coffeepeek.feature.shop.api.ShopCheckInAuthor) : ShopDetailEvent
    data object Back : ShopDetailEvent
    data class OpenMenuGallery(val shopId: String) : ShopDetailEvent
    data object SignIn : ShopDetailEvent
    data class FavoriteRequiresSignIn(val shopId: String, val desired: Boolean) : ShopDetailEvent
    data class SelectFavoriteCollections(val shopId: String) : ShopDetailEvent
    data object Register : ShopDetailEvent
    data object VoteFailed : ShopDetailEvent
    data object FavoriteFailed : ShopDetailEvent
    data object WantToTryFailed : ShopDetailEvent
    data class CreateCheckIn(val shop: ShopDetailContext) : ShopDetailEvent
    data class ReportShop(val shop: ShopDetailContext) : ShopDetailEvent
    data class OpenCheckIns(val shopId: String) : ShopDetailEvent
    data class ReportCheckIn(val checkInId: String) : ShopDetailEvent
    data class OpenAuthor(val slug: String, val nickname: String, val avatarUrl: String?) : ShopDetailEvent
    data class FavoriteChanged(val shopId: String, val isFavorite: Boolean) : ShopDetailEvent
    data class OpenMap(val latitude: Double, val longitude: Double, val title: String) : ShopDetailEvent
    data class OpenRoute(val latitude: Double, val longitude: Double) : ShopDetailEvent
    data class ShareShop(val canonicalPath: String, val title: String) : ShopDetailEvent
    data class SuggestChange(val shop: ShopDetailContext) : ShopDetailEvent
    sealed interface Destination : ShopDetailEvent
    data class OpenPhoto(val urls: List<String>, val index: Int, val originals: List<String> = urls) : Destination
    data class OpenRoaster(val id: String) : Destination
    data class OpenCoffee(val id: String) : Destination
    data class OpenSimilarShop(val slug: String) : Destination
    data class OpenLink(val target: String) : Destination
    data class CopyPhone(val number: String) : Destination
}
