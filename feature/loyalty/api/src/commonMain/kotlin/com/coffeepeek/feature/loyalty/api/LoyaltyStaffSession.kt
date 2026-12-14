package com.coffeepeek.feature.loyalty.api

/** Proprietary QR content is only passed to the reservation endpoint, never logged. */
class StaffBasket(
    val pointId: String,
    val presentationToken: String,
    val lines: List<StaffBasketLine>,
    val selectedBenefit: StaffBenefit = StaffBenefit(),
) {
    override fun toString() = "StaffBasket(<redacted>)"
}

data class StaffBasketLine(val lineId: String, val drinkDefinitionId: String, val quantity: Int)
data class StaffBenefit(val kind: String = "None", val lineId: String? = null, val couponId: String? = null)

data class StaffReservation(
    val orderId: String,
    val quoteId: String,
    val quoteRevision: Int,
    val pointId: String,
    val serverTimeMillis: Long,
    val expiresAtMillis: Long,
    val stampsBefore: Int,
    val stampsAfter: Int,
    val freeDrinkCount: Int = 0,
)

/** Only the server's Committed state acknowledges settlement. */
data class StaffOrderResult(
    val status: StaffOrderStatus,
    val reservation: StaffReservation? = null,
    val orderState: String? = null,
    val canConfirm: Boolean = false,
    val canCancel: Boolean = false,
    val canAcknowledge: Boolean = false,
)

enum class StaffOrderStatus {
    Quoted, Observed, InvalidBasket, QuoteUncertain, QuoteRejected, HoldActive,
    RequiresQuote, ReconcileRequired, Busy, HoldExpired,
}

/** Scope to one authenticated login. Confirm only after the cashier records payment externally. */
interface LoyaltyStaffSession {
    suspend fun quote(intent: StaffBasket): StaffOrderResult
    suspend fun retryQuote(): StaffOrderResult
    suspend fun confirmPayment(): StaffOrderResult
    suspend fun cancelUnpaid(): StaffOrderResult
    suspend fun reconcile(): StaffOrderResult

    /** Clear a terminal order only after the cashier has seen its result. */
    suspend fun acknowledgeTerminalOrder(orderId: String): StaffOrderResult
}

/** One staff flow per login, shared by screens; unauthenticated callers receive null. */
fun interface LoyaltyStaffSessionProvider {
    suspend fun open(): LoyaltyStaffSession?
}
