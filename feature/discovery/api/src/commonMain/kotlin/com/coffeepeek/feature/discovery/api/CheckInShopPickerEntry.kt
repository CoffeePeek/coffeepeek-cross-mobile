package com.coffeepeek.feature.discovery.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** What the shop selection leads to. Coffee made at home and a bag for the shelf leave it without a shop. */
class CheckInShopPickerActions(
    val onBack: () -> Unit, val onClose: () -> Unit, val onSelectShop: (String) -> Unit, val onSignIn: () -> Unit,
    val onHome: () -> Unit, val onShelfBag: () -> Unit,
)

/** Destination-owned shop selection. The caller decides navigation and owns the check-in tracker. */
interface CheckInShopPickerEntry {
    @Composable
    fun Content(actions: CheckInShopPickerActions, modifier: Modifier, firstCheckIn: Boolean = false)
}
