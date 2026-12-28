package com.coffeepeek.feature.shop.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Loyalty of the café whose check-in is open. It fills in the drink through [onDrink] and never submits the check-in. */
typealias CheckInLoyaltySlot = @Composable (shopSlug: String, onDrink: (slug: String) -> Unit) -> Unit

val LocalCheckInLoyalty = staticCompositionLocalOf<CheckInLoyaltySlot> { { _, _ -> } }

/** Editor entry; composition owns account gating and destinations. */
interface ShopCheckInCreateEntry {
    @Composable
    fun Content(
        shopId: String,
        shopSlug: String,
        shopName: String,
        shopAddress: String?,
        onDismiss: () -> Unit,
        onChangeShop: () -> Unit,
        onSubmitted: () -> Unit,
        onGoToFeed: () -> Unit,
        onOpenHistory: () -> Unit,
        shopSelectionIncluded: Boolean = false,
    )
}
