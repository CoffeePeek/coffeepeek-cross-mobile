package com.coffeepeek.feature.loyalty.impl.ui

import androidx.lifecycle.viewModelScope
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.loyalty.api.LoyaltyQrLink
import com.coffeepeek.feature.loyalty.api.LoyaltyScans
import com.coffeepeek.feature.loyalty.domain.LoyaltyFailure
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitOffer
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitReceipt
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitRepository
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitStatus
import com.coffeepeek.feature.loyalty.domain.loyaltyFailure
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitEvent
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** The café whose check-in is open; [parseLink] recognises a café's QR. */
class LoyaltyVisitShop(val slug: String, val parseLink: (String) -> LoyaltyQrLink?)

/** The guest's side: scan the café's QR, choose the drink, show the result. One instance per check-in and account. */
class LoyaltyVisitViewModel(
    private val shop: LoyaltyVisitShop,
    private val repository: LoyaltyVisitRepository,
    private val scans: LoyaltyScans,
    private val clock: () -> Instant = Clock.System::now,
    private val newRequestId: () -> String = ::randomRequestId,
) : MviViewModel<LoyaltyVisitState, LoyaltyVisitAction, LoyaltyVisitEvent>(LoyaltyVisitState()) {
    private class Attempt(val requestId: String, val shopId: String, val drinkId: String, val visitToken: String)

    private val mutex = Mutex()
    private var attempt: Attempt? = null
    private var lastCode: String? = null
    private var serverAhead = Duration.ZERO

    init {
        viewModelScope.launch {
            val opened = scans.arrivals.value
            mutex.withLock { load(opened?.codeFor(shop.slug)) }
            scans.arrivals.collect { scan -> if (scan !== opened) scan?.codeFor(shop.slug)?.let { useCode(it) } }
        }
    }

    /** The server's current time. A running clock tells a live screen from a screenshot. */
    fun serverNow(): Instant = clock() + serverAhead

    override suspend fun handleActionInternal(action: LoyaltyVisitAction) {
        when (action) {
            is LoyaltyVisitAction.Scanned -> scanned(action.text)
            is LoyaltyVisitAction.ChooseDrink -> chooseDrink(action.drinkId)
            // A second tap while the first one is being sent must not wait and run afterwards.
            LoyaltyVisitAction.Confirm -> if (currentState.canConfirm) exclusive { confirm() }
            LoyaltyVisitAction.Retry -> exclusive { if (attempt != null) confirm() else load(lastCode) }
        }
    }

    private suspend fun scanned(text: String) {
        val link = shop.parseLink(text)
        when {
            link == null -> updateState { copy(problem = LoyaltyProblem.WrongQr) }
            link.belongsTo(shop.slug) -> useCode(link.code)
            else -> sendEvent(LoyaltyVisitEvent.OpenLink(text))
        }
    }

    private fun chooseDrink(id: String) {
        if (!currentState.canChooseDrink || currentState.offer?.drinks?.none { it.id == id } != false) return
        attempt = null
        updateState { copy(selectedDrinkId = id, problem = null) }
    }

    /** A drink with an unknown outcome is settled first: the new code would only say that the stamp is already there. */
    private suspend fun useCode(code: String) = mutex.withLock {
        if (attempt != null) {
            confirm()
            if (attempt != null || currentState.receipt != null) return@withLock
        }
        load(code)
    }

    private suspend fun load(code: String?) {
        lastCode = code
        updateState { copy(checking = code != null, problem = null) }
        repository.scan(shop.slug, code)
            .fold({ showOffer(code, it) }, { showCheckFailure(code, it.loyaltyFailure().problem) })
    }

    /** A pause is explained only to a guest who has scanned the QR. */
    private fun showOffer(code: String?, found: LoyaltyVisitOffer?) {
        val offer = found?.takeUnless { code == null && it.status == LoyaltyVisitStatus.Paused }
        if (code != null && offer?.status != LoyaltyVisitStatus.Ready) scans.used(shop.slug)
        if (offer != null) serverAhead = offer.serverTime - clock()
        updateState {
            val chosen = selectedDrinkId?.takeIf { id -> offer?.drinks.orEmpty().any { it.id == id } }
            copy(checking = false, offer = offer, selectedDrinkId = chosen ?: offer?.suggestedDrinkId,
                receipt = receipt.takeIf { offer?.status != LoyaltyVisitStatus.Ready })
        }
    }

    /** Without a code nobody asked about loyalty, so a failed background read stays silent. */
    private fun showCheckFailure(code: String?, problem: LoyaltyProblem) =
        updateState { copy(checking = false, problem = problem.takeIf { code != null }) }

    private suspend fun confirm() {
        val state = currentState
        val sent = attempt ?: state.newAttempt() ?: return
        attempt = sent
        updateState { copy(confirming = true, problem = null) }
        repository.confirm(sent.requestId, sent.shopId, sent.drinkId, sent.visitToken)
            .fold({ confirmed(it) }, { rejected(it.loyaltyFailure()) })
    }

    private fun LoyaltyVisitState.newAttempt(): Attempt? {
        val token = offer?.visitToken ?: return null
        return Attempt(newRequestId(), offer.shopId, selectedDrinkId ?: return null, token)
    }

    private suspend fun confirmed(receipt: LoyaltyVisitReceipt) {
        attempt = null
        lastCode = null
        scans.used(shop.slug)
        updateState { LoyaltyVisitState(receipt = receipt) }
        sendEvent(LoyaltyVisitEvent.DrinkConfirmed(receipt.drink.slug))
        viewModelScope.launch { hideWhenOld(receipt) }
    }

    /** Otherwise one free drink could be shown to the barista all day long. */
    private suspend fun hideWhenOld(receipt: LoyaltyVisitReceipt) {
        while (serverNow() - receipt.createdAt < RECEIPT_LIFETIME) delay(RECEIPT_CHECK)
        mutex.withLock {
            if (currentState.receipt?.id != receipt.id) return
            updateState { LoyaltyVisitState() }
            load(null)
        }
    }

    private suspend fun rejected(failure: LoyaltyFailure) {
        if (!failure.undecided) attempt = null
        updateState { copy(confirming = false, undecided = failure.undecided, problem = failure.problem) }
        when (failure.problem) {
            LoyaltyProblem.CodeExpired, LoyaltyProblem.WrongQr -> close(LoyaltyVisitStatus.CodeExpired)
            LoyaltyProblem.PrintedQrOff -> close(LoyaltyVisitStatus.PrintedQrOff)
            LoyaltyProblem.LimitActive -> { close(LoyaltyVisitStatus.LimitActive); load(null) }
            LoyaltyProblem.Paused -> close(LoyaltyVisitStatus.Paused)
            else -> Unit
        }
    }

    private fun close(status: LoyaltyVisitStatus) {
        scans.used(shop.slug)
        updateState { copy(offer = offer?.copy(status = status, visitToken = null), problem = null) }
    }

    private suspend fun exclusive(block: suspend () -> Unit) {
        if (!mutex.tryLock()) return
        try { block() } finally { mutex.unlock() }
    }

    private companion object {
        val RECEIPT_LIFETIME = 10.minutes
        val RECEIPT_CHECK = 5.seconds
    }
}

@OptIn(ExperimentalUuidApi::class)
private fun randomRequestId(): String = Uuid.random().toString()
