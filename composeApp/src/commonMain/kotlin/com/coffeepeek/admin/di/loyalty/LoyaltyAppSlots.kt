package com.coffeepeek.admin.di.loyalty

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

internal class LoyaltyAppSlots(
    val wallet: @Composable (signedIn: Boolean) -> Unit = {},
    val register: @Composable () -> Unit = {},
)

internal val LocalLoyaltyAppSlots = staticCompositionLocalOf { LoyaltyAppSlots() }
