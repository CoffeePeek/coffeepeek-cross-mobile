package com.coffeepeek.feature.homecheckin.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The create menu: a check-in in a coffee shop, one at home, or a bag for the shelf. The app owns the sheet and the routes. */
interface CheckInCreatePickerEntry {
    @Composable
    fun Content(shops: CheckInCreateShops, actions: CheckInCreateActions, modifier: Modifier)
}

/** Every choice starts its flow at once. */
class CheckInCreateActions(
    val onSelectShop: (id: String) -> Unit,
    val onOtherShop: () -> Unit,
    val onHome: () -> Unit,
    val onShelfBag: () -> Unit,
)

/** Coffee shops offered right in the menu; without them the menu leads to the full choice. */
data class CheckInCreateShops(
    val origin: CheckInCreateShopsOrigin = CheckInCreateShopsOrigin.Recent,
    val items: List<CheckInCreateShop> = emptyList(),
)

enum class CheckInCreateShopsOrigin { Recent, Nearby }

data class CheckInCreateShop(val id: String, val title: String, val distance: String? = null)
