package com.coffeepeek.feature.shop.api

import androidx.compose.runtime.Composable

val LocalCheckInLoyalty = androidx.compose.runtime.staticCompositionLocalOf<@Composable (String, String, Boolean) -> Unit> { { _, _, _ -> } }
val LocalCheckInShopId = androidx.compose.runtime.staticCompositionLocalOf { "" }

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
