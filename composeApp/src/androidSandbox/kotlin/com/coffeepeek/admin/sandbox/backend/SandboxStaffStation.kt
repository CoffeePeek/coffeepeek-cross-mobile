package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.feature.loyalty.api.StaffOrderResult
import com.coffeepeek.feature.loyalty.api.StaffOrderStatus
import com.coffeepeek.feature.loyalty.domain.OrderState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

/** Session lives above the dialog. Dropped submissions cannot race or replace a pending decision. */
internal class SandboxStaffStation(private val now: () -> Long) {
    private val current = MutableStateFlow(StaffTrial())
    private val lock = Mutex()
    private var till: SandboxStaffTill? = null
    val state = current.asStateFlow()
    val calls: List<String> get() = till?.paths.orEmpty().toList()

    suspend fun dispatch(shown: StaffTrial, action: TrialAction) {
        if (!lock.tryLock()) return
        try {
            if (shown !== current.value) return
            current.value = when {
                action == TrialAction.Quote && shown.step == TrialStep.Basket -> reserve(shown)
                action == TrialAction.Retry && shown.step == TrialStep.RetryQuote -> reserve(shown)
                action == TrialAction.ReadOriginal && shown.step == TrialStep.Unknown -> resolve(shown, action)
                shown.step == TrialStep.Reserved && action in decisions -> resolve(shown, action)
                action == TrialAction.NextGuest && shown.receipt in finished -> nextGuest(shown)
                else -> shown.edit(action)
            }
        } finally {
            lock.unlock()
        }
    }

    private suspend fun reserve(shown: StaffTrial): StaffTrial {
        val server = till ?: SandboxStaffTill(shown, now).also { till = it }
        server.prepareGuest(shown)
        val session = checkNotNull(server.sessions.open())
        val result = if (shown.step == TrialStep.RetryQuote) session.retryQuote() else session.quote(shown.intent())
        val hold = result.reservation
        if (result.status == StaffOrderStatus.QuoteUncertain) return shown.copy(step = TrialStep.RetryQuote)
        if (hold == null || result.status != StaffOrderStatus.Quoted) return shown.review()
        val preview = server.preview(hold.orderId).copy(progress = hold.stampsAfter, paidDrinks = shown.count - hold.freeDrinkCount)
        return shown.copy(step = TrialStep.Reserved, quote = preview)
    }

    private suspend fun nextGuest(shown: StaffTrial): StaffTrial {
        val result = checkNotNull(till).acknowledge()
        if (result.status != StaffOrderStatus.Observed || result.orderState != shown.receipt?.name) return shown
        return StaffTrial(number = shown.number + 1)
    }

    private suspend fun resolve(shown: StaffTrial, action: TrialAction): StaffTrial {
        val server = checkNotNull(till)
        val session = checkNotNull(server.sessions.open())
        server.dropReply = shown.dropReply
        val result = when (action) {
            TrialAction.ReadOriginal -> session.reconcile()
            TrialAction.ConfirmPaid -> session.confirmPayment()
            else -> session.cancelUnpaid()
        }
        return shown.observed(result)
    }

    private fun StaffTrial.observed(result: StaffOrderResult): StaffTrial {
        if (result.status == StaffOrderStatus.HoldExpired) return review()
        if (result.status != StaffOrderStatus.Observed) return copy(step = TrialStep.Unknown)
        val status = OrderState.entries.firstOrNull { it.name == result.orderState }
        if (status == null || status == OrderState.Reserved) return copy(step = TrialStep.Unknown)
        return copy(step = TrialStep.Receipt, receipt = status)
    }

    private fun StaffTrial.review() = copy(step = TrialStep.Receipt, receipt = OrderState.ReviewRequired)

    fun close() {
        till?.close()
        till = null
    }

    private companion object {
        val decisions = setOf(TrialAction.ConfirmPaid, TrialAction.CancelUnpaid)
        val finished = setOf(OrderState.Committed, OrderState.Cancelled, OrderState.Expired)
    }
}
