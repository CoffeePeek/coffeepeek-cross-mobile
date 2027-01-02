package com.coffeepeek.feature.shop.impl.ui.compose.model

import com.coffeepeek.feature.shop.domain.model.ShopDetails
import com.coffeepeek.feature.shop.domain.model.SimilarShop

internal data class ShopDetailState(
    val sessionGeneration: Int = 0,
    val details: ShopDetails? = null,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isLoggedIn: Boolean = false,
    val currentUserId: String? = null,
    val todayDayOfWeek: Int = 0,
    val todayMinuteOfDay: Int? = null,
    val scheduleExpanded: Boolean = false,
    val featuresExpanded: Boolean = false,
    val pendingCheckInVoteId: String? = null,
    val isFavorite: Boolean = false,
    val favoriteAvailable: Boolean = false,
    val selectCollectionsOnFavorite: Boolean = false,
    val isFavoriteLoading: Boolean = false,
    val wantToTryIds: Set<String> = emptySet(),
    val isWantToTryLoading: Boolean = false,
    val priceInfoVisible: Boolean = false,
    val waveInfoVisible: Boolean = false,
    val shelf: com.coffeepeek.feature.shop.domain.model.BranchShelf? = null,
    val similarShops: List<SimilarShop> = emptyList(),
) {
    val isWantToTry: Boolean get() = details?.overview?.id in wantToTryIds
}
