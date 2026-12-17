package com.coffeepeek.admin.di.loyalty

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

internal class LoyaltyAppSlots(
    val walletAvailable: Boolean = false,
    val walletSheet: @Composable (opened: Boolean, onDismiss: () -> Unit) -> Unit = { _, _ -> },
    val register: @Composable () -> Unit = {},
)

internal val LocalLoyaltyAppSlots = staticCompositionLocalOf { LoyaltyAppSlots() }
