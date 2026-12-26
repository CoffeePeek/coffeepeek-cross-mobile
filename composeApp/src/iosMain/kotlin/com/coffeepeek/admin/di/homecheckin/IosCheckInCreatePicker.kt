package com.coffeepeek.admin.di.homecheckin

import com.coffeepeek.feature.homecheckin.api.CheckInCreateShops
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShopsOrigin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The native create menu over the one shared flow; every choice after the first is ignored by the flow. */
class IosCheckInCreatePicker internal constructor(val languageTag: String, private val flow: GlobalCheckInFlow,
    private val scope: CoroutineScope, private val onVisibility: (Boolean) -> Unit,
) {
    fun currentShops() = flow.shops.value.toNative()
    fun observeShops(receive: (IosCheckInCreateShops) -> Unit) =
        IosHomeCheckInObservation(scope.launch { flow.shops.collect { receive(it.toNative()) } })
    fun dismiss() = flow.cancel(GlobalCheckInDestination.Picker)
    fun chooseShop(id: String) = flow.shop(id)
    fun chooseOtherShop() = flow.shop()
    fun chooseHome() = flow.home()
    fun chooseShelfBag() = flow.shelfBag()
    fun visibilityChanged(visible: Boolean) = onVisibility(visible)
}

/** [hintKey] explains the shops: visited recently, the nearest ones, or none known yet. */
data class IosCheckInCreateShops(val hintKey: String, val items: List<IosCheckInCreateShop>)
data class IosCheckInCreateShop(val id: String, val title: String, val distance: String?)

private fun CheckInCreateShops.toNative() = IosCheckInCreateShops(when {
    items.isEmpty() -> "shop.hint"
    origin == CheckInCreateShopsOrigin.Recent -> "shop.recent"
    else -> "shop.nearby"
}, items.map { IosCheckInCreateShop(it.id, it.title, it.distance) })
