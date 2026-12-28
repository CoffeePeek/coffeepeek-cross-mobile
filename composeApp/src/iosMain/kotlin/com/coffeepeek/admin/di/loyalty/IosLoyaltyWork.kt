package com.coffeepeek.admin.di.loyalty

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyWorkViewModel
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyWorkAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyWorkState
import com.coffeepeek.feature.loyalty.impl.ui.text
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/** Invitations and the café QR for Settings and the business tab. Follows the signed-in account by itself. */
class IosLoyaltyWork internal constructor(
    private val sessions: SessionReader, private val models: LoyaltyViewModels, private val language: LanguagePort,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val output = MutableStateFlow(IosLoyaltyWorkState())
    private var opened: Pair<LoyaltyAccount, LoyaltyWorkViewModel>? = null

    init {
        scope.launch {
            sessions.observeSession().map { sessions.loyaltyAccount() }
                .catch { if (it is CancellationException) throw it else emit(null) }
                .distinctUntilChanged().collectLatest(::follow)
        }
    }

    fun current(): IosLoyaltyWorkState = output.value
    fun observe(receive: (IosLoyaltyWorkState) -> Unit) = IosLoyaltyObservation(scope.launch { output.collect { receive(it) } })
    fun refresh() { opened?.second?.onAction(LoyaltyWorkAction.Refresh) }
    fun answer(invitationId: String, accept: Boolean) { opened?.second?.onAction(LoyaltyWorkAction.Answer(invitationId, accept)) }
    fun openQr(): IosLoyaltyShopQr? = opened?.let { IosLoyaltyShopQr(models.shopQr(it.first), language) }
    fun close() = scope.cancel()

    private suspend fun follow(account: LoyaltyAccount?) {
        output.value = IosLoyaltyWorkState()
        if (account == null) return
        val model = models.work()
        val store = ViewModelStore().apply { put("native-loyalty-work", model) }
        opened = account to model
        try {
            model.state.collect { output.value = it.ios() }
        } finally {
            opened = null
            store.clear()
        }
    }
}

private fun LoyaltyWorkState.ios() = IosLoyaltyWorkState(invitations.map { IosLoyaltyChoice(it.id, it.shopName) },
    answeringId != null, worksAsBarista, shops.isNotEmpty(), problem?.text()?.ios())

data class IosLoyaltyWorkState(val invitations: List<IosLoyaltyChoice> = emptyList(), val answering: Boolean = false,
    val worksAsBarista: Boolean = false, val canShowQr: Boolean = false, val problem: IosLoyaltyText? = null)

fun openIosLoyaltyWork(): IosLoyaltyWork = KoinPlatform.getKoin().let { IosLoyaltyWork(it.get(), it.get(), it.get()) }
