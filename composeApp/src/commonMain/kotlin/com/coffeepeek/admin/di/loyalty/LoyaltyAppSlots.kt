package com.coffeepeek.admin.di.loyalty

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Loyalty in the business sections. Empty for guests and on iOS, where Swift draws its own screens. */
internal class LoyaltyAppSlots(
    /** Settings: invitations and the QR of the cafés where this person is a barista. */
    val work: @Composable () -> Unit = {},
    /** Business tab: the QR of the owner's cafés. */
    val ownerQr: @Composable () -> Unit = {},
)

internal val LocalLoyaltyAppSlots = staticCompositionLocalOf { LoyaltyAppSlots() }
