package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyShopQr
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkRepository
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkShop
import com.coffeepeek.feature.loyalty.domain.loyaltyFailure
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopChoice
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

/** The barista's side: a QR that changes every minute and the result of each scan. One instance per account. */
class LoyaltyShopQrViewModel(
    private val repository: LoyaltyWorkRepository,
    private val choice: LoyaltyShopChoice,
    private val time: TimeSource = TimeSource.Monotonic,
) : MviViewModel<LoyaltyShopQrState, LoyaltyShopQrAction, Nothing>(LoyaltyShopQrState()) {
    private var presentation: Job? = null

    override suspend fun handleActionInternal(action: LoyaltyShopQrAction) {
        if (action is LoyaltyShopQrAction.Choose && !choose(action.shopId)) return
        presentation?.cancel()
        presentation = null
        updateState { copy(url = null, problem = null) }
        if (action == LoyaltyShopQrAction.Hidden) return
        presentation = currentCoroutineContext().job
        if (action is LoyaltyShopQrAction.Choose) choice.save(action.shopId)
        present()
    }

    private fun choose(shopId: String): Boolean {
        if (shopId == currentState.selectedShopId || currentState.shops.none { it.shopId == shopId }) return false
        updateState { copy(selectedShopId = shopId, visits = emptyList()) }
        return true
    }

    private suspend fun present() {
        val shopId = selectShop() ?: return
        val openedAt = CompletableDeferred<Instant>()
        coroutineScope {
            val results = launch { showResults(shopId, openedAt.await()) }
            keepFresh(shopId) { openedAt.complete(it.serverTime) }
            results.cancel()
        }
    }

    private suspend fun selectShop(): String? {
        val shops = loadShops()
        val remembered = currentState.selectedShopId ?: choice.load()
        val selected = shops.firstOrNull { it.shopId == remembered } ?: shops.firstOrNull()
        updateState {
            copy(shops = shops, selectedShopId = selected?.shopId,
                problem = LoyaltyProblem.NoAccess.takeIf { selected == null })
        }
        return selected?.shopId
    }

    private suspend fun loadShops(): List<LoyaltyWorkShop> {
        while (true) {
            repository.shops().fold({ return it }) { failure ->
                updateState { copy(problem = failure.loyaltyFailure().problem) }
            }
            delay(RETRY)
        }
    }

    /** Ends only when the server says that this person may no longer show the QR. */
    private suspend fun keepFresh(shopId: String, onCode: (LoyaltyShopQr) -> Unit) {
        var validUntil = time.markNow()
        while (true) {
            val asked = time.markNow()
            val next = repository.shopQr(shopId).fold({ qr ->
                onCode(qr)
                // Counted from the request, not from the answer: a slow network must not prolong the code.
                validUntil = asked + qr.validFor
                updateState { copy(url = qr.url, problem = null) }
                qr.refreshIn
            }, { failure ->
                val problem = failure.loyaltyFailure().problem
                updateState { copy(problem = problem, url = url.takeIf { problem != LoyaltyProblem.NoAccess }) }
                if (problem == LoyaltyProblem.NoAccess) return
                RETRY
            })
            waitOrExpire(next, -validUntil.elapsedNow())
        }
    }

    private suspend fun waitOrExpire(wait: Duration, valid: Duration) {
        if (valid > wait) return delay(wait)
        delay(valid.coerceAtLeast(Duration.ZERO))
        updateState { copy(url = null) }
        delay(wait - valid.coerceAtLeast(Duration.ZERO))
    }

    private suspend fun showResults(shopId: String, openedAt: Instant) {
        while (true) {
            delay(RESULT_POLL)
            repository.shownVisits(shopId).onSuccess { recent ->
                updateState { copy(visits = recent.filter { it.createdAt >= openedAt }.take(VISIBLE_RESULTS)) }
            }
        }
    }

    private companion object {
        /** The server allows ten codes and sixty reads a minute. */
        val RETRY = 7.seconds
        val RESULT_POLL = 3.seconds
        const val VISIBLE_RESULTS = 3
    }
}
