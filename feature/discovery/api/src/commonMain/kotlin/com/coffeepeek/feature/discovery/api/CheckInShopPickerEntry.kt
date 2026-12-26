package com.coffeepeek.feature.discovery.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Destination-owned shop selection. The caller decides navigation and owns the check-in tracker.
 * A shop chosen on the map comes with its place there; given back as [Content]'s `returnTo`, it reopens the map on that shop.
 */
interface CheckInShopPickerEntry {
    @Composable
    fun Content(onBack: () -> Unit, onClose: () -> Unit, onSelectShop: (String, MapFocus?) -> Unit,
        onSignIn: () -> Unit, modifier: Modifier, returnTo: MapFocus? = null)
}
