package com.coffeepeek.admin.di.loyalty

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyShopQrViewModel
import com.coffeepeek.feature.loyalty.impl.ui.baristaResult
import com.coffeepeek.feature.loyalty.impl.ui.label
import com.coffeepeek.feature.loyalty.impl.ui.loyaltyClock
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrState
import com.coffeepeek.feature.loyalty.impl.ui.statusText
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The full-screen café QR. Codes are requested only between [shown] and [hidden]. */
class IosLoyaltyShopQr internal constructor(private val model: LoyaltyShopQrViewModel, private val language: LanguagePort) {
    private val store = ViewModelStore().apply { put("native-loyalty-qr", model) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun current(): IosLoyaltyShopQrState = model.state.value.ios(language.current().languageTag)
    fun observe(receive: (IosLoyaltyShopQrState) -> Unit) = IosLoyaltyObservation(scope.launch {
        combine(model.state, language.observe()) { state, language -> state.ios(language.languageTag) }.collect { receive(it) }
    })
    fun shown() = model.onAction(LoyaltyShopQrAction.Shown)
    fun hidden() = model.onAction(LoyaltyShopQrAction.Hidden)
    fun choose(shopId: String) = model.onAction(LoyaltyShopQrAction.Choose(shopId))
    fun close() {
        scope.cancel()
        store.clear()
    }
}

private fun LoyaltyShopQrState.ios(tag: String) = IosLoyaltyShopQrState(shops.map { IosLoyaltyChoice(it.shopId, it.name) },
    selectedShopId, selectedShop?.name.orEmpty(), url, loading, statusText().ios(), problem != null,
    visits.map { IosLoyaltyShownVisit(it.id, baristaResult(it.result, it.progress, it.benefit).ios(),
        "${it.drink.label(tag)} · ${loyaltyClock(it.createdAt)}") })

data class IosLoyaltyShopQrState(val shops: List<IosLoyaltyChoice>, val selectedShopId: String?, val shopName: String,
    val url: String?, val loading: Boolean, val status: IosLoyaltyText, val failed: Boolean, val visits: List<IosLoyaltyShownVisit>)

class IosLoyaltyShownVisit(val id: String, val title: IosLoyaltyText, val detail: String)
