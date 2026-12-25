package com.coffeepeek.admin.di.discovery

import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.di.shop.CheckInFlowHandoff
import com.coffeepeek.admin.ui.Navigator

/** One selection/close per live destination; disposed or replaced callbacks cannot change navigation. */
internal class CheckInShopPickerNavigation(
    private val isCurrent: () -> Boolean,
    private val open: (Navigator.Screen) -> Unit,
    private val dismiss: () -> Unit,
    private val openHome: () -> Unit = {},
) {
    private var ended = false

    fun select(slug: String) {
        if (ended || !isCurrent() || slug.isBlank()) return
        ended = true
        CheckInFlowHandoff.continueToShop()
        open(Navigator.Screen.ShopCheckInEditorFromPicker(slug))
    }

    /** The home form opens above the picker and takes the creation intent with it. */
    fun home() { if (!ended && isCurrent()) openHome() }

    /** Back in the picker without a saved check-in: choosing a shop from here is a new intent. */
    fun homeDismissed() { if (!ended && isCurrent()) CheckInFlowHandoff.enterShopPicker(CheckInSource.Global) }

    fun homeSaved() {
        if (ended || !isCurrent()) return
        ended = true
        dismiss()
    }

    /** A bag for the shelf is not a check-in, so the creation intent ends here. */
    fun shelfBag() {
        if (ended || !isCurrent()) return
        ended = true
        CheckInFlowHandoff.take()?.cancel("shelf_bag")
        open(Navigator.Screen.ShelfAddBag)
    }

    fun close(back: Boolean) {
        if (ended || !isCurrent()) return
        ended = true
        if (back) CheckInFlowHandoff.cancelFromBack() else CheckInFlowHandoff.take()?.cancel("close")
        dismiss()
    }

    fun dispose() { ended = true }
}
