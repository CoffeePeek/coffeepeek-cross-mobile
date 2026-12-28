package com.coffeepeek.admin.di.loyalty

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.admin.di.attribution.AppAttribution
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitReceipt
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitStatus
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyVisitViewModel
import com.coffeepeek.feature.loyalty.impl.ui.canRetry
import com.coffeepeek.feature.loyalty.impl.ui.claim
import com.coffeepeek.feature.loyalty.impl.ui.explanation
import com.coffeepeek.feature.loyalty.impl.ui.hint
import com.coffeepeek.feature.loyalty.impl.ui.label
import com.coffeepeek.feature.loyalty.impl.ui.loyaltyClock
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitEvent
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitState
import com.coffeepeek.feature.loyalty.impl.ui.nextText
import com.coffeepeek.feature.loyalty.impl.ui.problemText
import com.coffeepeek.feature.loyalty.impl.ui.scanText
import com.coffeepeek.feature.loyalty.impl.ui.title
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/** The loyalty part of one native check-in. It lives exactly as long as the form and its account. */
class IosLoyaltyVisit internal constructor(
    private val model: LoyaltyVisitViewModel, private val language: LanguagePort, private val onDrink: (String) -> Unit,
) {
    private val store = ViewModelStore().apply { put("native-loyalty-visit", model) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init { scope.launch { model.events.collect(::handle) } }

    fun current(): IosLoyaltyVisitState = model.state.value.ios(language.current().languageTag)
    fun observe(receive: (IosLoyaltyVisitState) -> Unit) = IosLoyaltyObservation(scope.launch {
        combine(model.state, language.observe()) { state, language -> state.ios(language.languageTag) }.collect { receive(it) }
    })

    /** Runs on the server's time, so the barista sees that the screen is live. */
    fun clock(): String = loyaltyClock(model.serverNow())
    fun scanned(text: String) = model.onAction(LoyaltyVisitAction.Scanned(text))
    fun chooseDrink(id: String) = model.onAction(LoyaltyVisitAction.ChooseDrink(id))
    fun confirm() = model.onAction(LoyaltyVisitAction.Confirm)
    fun retry() = model.onAction(LoyaltyVisitAction.Retry)

    internal fun close() {
        scope.cancel()
        store.clear()
    }

    private fun handle(event: LoyaltyVisitEvent) = when (event) {
        is LoyaltyVisitEvent.OpenLink -> AppAttribution.open(event.link)
        is LoyaltyVisitEvent.DrinkConfirmed -> onDrink(event.slug)
    }

    private fun LoyaltyVisitState.ios(tag: String): IosLoyaltyVisitState {
        val ready = offer?.status == LoyaltyVisitStatus.Ready
        return IosLoyaltyVisitState(visible, checking, offer?.title()?.ios(),
            offer?.progress?.stamps ?: 0, offer?.progress?.roundSize ?: 0, offer?.explanation(model.serverNow())?.ios(),
            offer?.drinks.orEmpty().takeIf { ready }.orEmpty().map { IosLoyaltyChoice(it.id, it.label(tag)) },
            selectedDrinkId, canChooseDrink, offer?.claim()?.ios()?.takeIf { ready && !undecided }, canConfirm, confirming,
            problemText()?.ios(), scanText()?.ios(), problem != null && canRetry, receipt?.ios(tag))
    }
}

private fun LoyaltyVisitReceipt.ios(tag: String) = IosLoyaltyReceipt(id, title().ios(), drink.label(tag),
    benefit.nextText().ios().takeIf { benefitReady }, progress.stamps,
    if (progress.stamps == 0) 0 else progress.roundSize, hint().ios())

data class IosLoyaltyVisitState(
    val visible: Boolean, val checking: Boolean, val title: IosLoyaltyText?, val stamps: Int, val roundSize: Int,
    val explanation: IosLoyaltyText?, val drinks: List<IosLoyaltyChoice>, val selectedDrinkId: String?,
    val canChooseDrink: Boolean, val claim: IosLoyaltyText?, val canConfirm: Boolean, val confirming: Boolean,
    val problem: IosLoyaltyText?, val scan: IosLoyaltyText?, val canRetry: Boolean, val receipt: IosLoyaltyReceipt?,
)

/** [roundSize] is zero when there is no round to draw: after a treat or with a permanent discount. */
class IosLoyaltyReceipt(val id: String, val title: IosLoyaltyText, val drink: String, val next: IosLoyaltyText?,
    val stamps: Int, val roundSize: Int, val hint: IosLoyaltyText)

internal fun openIosLoyaltyVisit(shopSlug: String, language: LanguagePort, onDrink: (String) -> Unit): IosLoyaltyVisit? {
    val graph = KoinPlatform.getKoin()
    if (shopSlug.isBlank() || graph.get<SessionReader>().loyaltyAccount() == null) return null
    return IosLoyaltyVisit(graph.get<LoyaltyViewModels>().visit(shopSlug), language, onDrink)
}
