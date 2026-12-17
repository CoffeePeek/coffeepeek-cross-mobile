package com.coffeepeek.feature.shop.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Optional extra content for the selected shop; membership is owned by the host feature. */
val LocalShopMembership = staticCompositionLocalOf<@Composable (slug: String) -> Unit> { {} }

/** Navigation lifecycle belongs to the caller. Generations must increase within an entry lifetime. */
interface ShopDetailEntry {
    @Composable
    fun Content(
        shopId: String,
        sessionGeneration: Int,
        formatCheckInDate: (String) -> String,
        formatMenuDate: (String) -> String,
        formatDistance: (latitude: Double, longitude: Double) -> String?,
        onEffect: (ShopDetailEffect) -> Unit,
        refreshGeneration: Long,
        openCheckIn: Boolean = false,
    )
}
