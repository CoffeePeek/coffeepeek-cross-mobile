package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.loyalty.api.*
import com.coffeepeek.feature.loyalty.domain.OrderOutcome
import com.coffeepeek.feature.loyalty.domain.OrderState
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource
import kotlin.uuid.Uuid

fun createLoyaltyStaffSessionProvider(
    client: HttpClient,
    currentAccount: () -> Pair<String, Long>?,
): LoyaltyStaffSessionProvider = staffProvider(client, currentAccount) { Uuid.random().toString() }

internal fun staffProvider(
    client: HttpClient,
    currentAccount: () -> Pair<String, Long>?,
    createId: () -> String,
): LoyaltyStaffSessionProvider {
    val lock = Mutex()
    var active: Pair<Pair<String, Long>, LoyaltyStaffSession>? = null
    return LoyaltyStaffSessionProvider {
        lock.withLock {
            val owner = currentAccount()
            if (owner == null || owner.first.isBlank()) {
                active = null
                return@withLock null
            }
            active?.takeIf { it.first == owner }?.second ?: run {
                val authorized = { owner == currentAccount() }
                StaffOrderSession(StaffOrderWire(client, authorized), authorized, createId).also { active = owner to it }
            }
        }
    }
}

private data class StaffDecision(val requestId: String, val paid: Boolean)

private class StaffOrderSession(
    private val wire: StaffOrderWire,
    private val authorized: () -> Boolean,
    private val createId: () -> String,
) : LoyaltyStaffSession {
    private val lock = Mutex()
    private var pendingQuote: HoldAttempt? = null
    private var reservation: StaffReservation? = null
    private var shownAt = TimeSource.Monotonic.markNow()
    private var observed: OrderState? = null
    private var decision: StaffDecision? = null

    override suspend fun quote(intent: StaffBasket) = serialized {
        if (pendingQuote != null) return@serialized reply(StaffOrderStatus.QuoteUncertain)
        if (reservation != null && !released()) return@serialized reply(StaffOrderStatus.HoldActive)
        val snapshot = StaffBasket(intent.pointId, intent.presentationToken, intent.lines.toList(), intent.selectedBenefit)
        if (!snapshot.valid()) return@serialized reply(StaffOrderStatus.InvalidBasket)
        clearReservation()
        val attempt = snapshot.toAttempt(createId(), createId())
        pendingQuote = attempt
        requestQuote(attempt, wasRetried = false)
    }

    override suspend fun retryQuote() = serialized {
        val attempt = pendingQuote ?: return@serialized reply(StaffOrderStatus.RequiresQuote)
        requestQuote(attempt, wasRetried = true)
    }

    override suspend fun confirmPayment() = serialized { decide(true) }
    override suspend fun cancelUnpaid() = serialized { decide(false) }

    override suspend fun reconcile() = serialized {
        val hold = reservation ?: return@serialized reply(
            if (pendingQuote != null) StaffOrderStatus.QuoteUncertain else StaffOrderStatus.RequiresQuote,
        )
        observe(requestResult { wire.read(hold.orderId) }.getOrNull())
    }

    override suspend fun acknowledgeTerminalOrder(orderId: String) = serialized {
        val hold = reservation ?: return@serialized reply(
            if (pendingQuote != null) StaffOrderStatus.QuoteUncertain else StaffOrderStatus.RequiresQuote,
        )
        if (orderId != hold.orderId) return@serialized reply(StaffOrderStatus.HoldActive)
        val terminal = observed == OrderState.Committed || released()
        if (!terminal) return@serialized reply(StaffOrderStatus.ReconcileRequired)
        val acknowledged = reply(StaffOrderStatus.Observed)
        clearReservation()
        acknowledged
    }

    private suspend fun requestQuote(attempt: HoldAttempt, wasRetried: Boolean): StaffOrderResult {
        val result = requestResult { wire.quote(attempt) }
        ensureOwner()
        val hold = result.getOrNull()
        if (hold == null) {
            if (!wasRetried && result.exceptionOrNull().isDefinitivelyRejected()) {
                pendingQuote = null
                return reply(StaffOrderStatus.QuoteRejected)
            }
            return reply(StaffOrderStatus.QuoteUncertain)
        }
        pendingQuote = null
        reservation = hold
        shownAt = TimeSource.Monotonic.markNow()
        observed = OrderState.Reserved
        return reply(if (expired(hold)) StaffOrderStatus.HoldExpired else StaffOrderStatus.Quoted)
    }

    private suspend fun decide(paid: Boolean): StaffOrderResult {
        val hold = reservation ?: return reply(StaffOrderStatus.RequiresQuote)
        if (decision != null || observed != OrderState.Reserved) return reply(StaffOrderStatus.ReconcileRequired)
        if (paid && expired(hold)) return reply(StaffOrderStatus.HoldExpired)
        val attempt = StaffDecision(createId(), paid)
        decision = attempt
        return observe(requestResult { wire.decide(hold, attempt.requestId, attempt.paid) }.getOrNull())
    }

    private suspend fun observe(outcome: OrderOutcome?): StaffOrderResult {
        ensureOwner()
        if (outcome == null) return reply(StaffOrderStatus.ReconcileRequired)
        observed = outcome.state
        return reply(StaffOrderStatus.Observed)
    }

    private suspend fun serialized(block: suspend () -> StaffOrderResult): StaffOrderResult {
        ensureOwner()
        if (!lock.tryLock()) return StaffOrderResult(StaffOrderStatus.Busy)
        return try {
            ensureOwner()
            block()
        } finally {
            lock.unlock()
        }
    }

    private suspend fun ensureOwner() {
        currentCoroutineContext().ensureActive()
        if (!authorized()) throw CancellationException("Session changed")
    }

    private fun expired(hold: StaffReservation) =
        shownAt.elapsedNow().inWholeMilliseconds >= hold.expiresAtMillis - hold.serverTimeMillis

    private fun released() = decision?.paid != true && observed in setOf(OrderState.Cancelled, OrderState.Expired)

    private fun clearReservation() {
        reservation = null
        observed = null
        decision = null
    }

    private fun reply(status: StaffOrderStatus): StaffOrderResult {
        val hold = reservation
        val mayDecide = hold != null && decision == null && observed == OrderState.Reserved &&
            status in setOf(StaffOrderStatus.Quoted, StaffOrderStatus.Observed, StaffOrderStatus.HoldExpired)
        val mayAcknowledge = status == StaffOrderStatus.Observed && (observed == OrderState.Committed || released())
        return StaffOrderResult(status, hold, observed?.name, canConfirm = mayDecide && hold?.let { !expired(it) } == true,
            canCancel = mayDecide, canAcknowledge = mayAcknowledge)
    }
}

private fun Throwable?.isDefinitivelyRejected(): Boolean {
    val status = when (this) {
        is OrderHttpFailure -> status
        is ResponseException -> response.status.value
        else -> null
    }
    return status in setOf(400, 401, 403, 404, 429)
}
