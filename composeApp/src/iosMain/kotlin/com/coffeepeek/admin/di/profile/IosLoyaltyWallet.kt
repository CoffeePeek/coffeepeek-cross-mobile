package com.coffeepeek.admin.di.profile

import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.admin.di.loyalty.loyaltyAccount
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.data.LoyaltyCustomerTransport
import com.coffeepeek.feature.loyalty.api.*
import com.coffeepeek.feature.loyalty.domain.WorkAccessRepository
import kotlin.uuid.Uuid
import org.koin.mp.KoinPlatform

/** Native adapter over the same authenticated and account-fenced client used by Android. */
class IosLoyaltyWallet internal constructor(
    private val customer: LoyaltyCustomerTransport,
    private val isCurrent: () -> Boolean,
) {
    suspend fun issueCheckIn(attemptId: String, shopId: String): IosLoyaltyCheckIn? =
        if (isCurrent()) customer.issueCheckIn(attemptId, shopId).getOrNull()?.ios()?.takeIf { isCurrent() } else null

    suspend fun checkInStatus(attemptId: String, shopId: String): IosLoyaltyCheckIn? =
        if (isCurrent()) customer.checkInStatus(attemptId, shopId).getOrNull()?.ios()?.takeIf { isCurrent() } else null

    fun isActive(): Boolean = isCurrent()
    suspend fun load(cursor: String?): IosLoyaltyWalletSnapshot? {
        if (!isCurrent()) return null
        val wallet = customer.wallet(cursor).getOrNull() ?: return null
        if (!isCurrent()) return null
        return IosLoyaltyWalletSnapshot(
            wallet.cards.map { IosLoyaltyCard(it.membershipId, it.name, it.progress, it.threshold, it.canAccrue) },
            wallet.rewards.map { IosLoyaltyReward(it.id, it.membershipId) },
            wallet.nextCursor,
        )
    }

    suspend fun issue(requestId: String, membershipId: String, rewardId: String?): IosLoyaltyQr? {
        if (!isCurrent()) return null
        val qr = customer.issue(requestId, membershipId, rewardId).getOrNull() ?: return null
        return if (isCurrent()) IosLoyaltyQr(qr.token, qr.lifetimeMillis) else null
    }
}

class IosLoyaltyCheckIn(val status: String, val token: String?, val lifetimeMillis: Long) {
    override fun toString() = "IosLoyaltyCheckIn(status=$status)"
}

private fun LoyaltyCheckIn.ios() = IosLoyaltyCheckIn(status, token, lifetimeMillis)

fun openIosCheckInWallet(): IosLoyaltyWallet? {
    val sessions = KoinPlatform.getKoin().get<SessionReader>()
    val owner = sessions.loyaltyAccount() ?: return null
    return makeIosLoyaltyWallet { owner == sessions.loyaltyAccount() }
}

data class IosLoyaltyCard(
    val membershipId: String,
    val name: String,
    val progress: Int,
    val threshold: Int,
    val canAccrue: Boolean,
)

data class IosLoyaltyReward(val id: String, val membershipId: String)

data class IosLoyaltyWalletSnapshot(
    val cards: List<IosLoyaltyCard>,
    val rewards: List<IosLoyaltyReward>,
    val nextCursor: String?,
)

class IosLoyaltyQr(val token: String, val lifetimeMillis: Long) {
    override fun toString() = "IosLoyaltyQr(<redacted>)"
}

internal fun makeIosLoyaltyWallet(isCurrent: () -> Boolean): IosLoyaltyWallet? {
    if (!isCurrent()) return null
    val graph = KoinPlatform.getKoin()
    val sessions = graph.get<SessionReader>()
    fun identity() = sessions.peekSession()
        ?.takeIf(sessions::isActiveSession)?.userId?.takeIf(String::isNotBlank)
        ?.let { it to sessions.accountGeneration() }
    if (identity() == null) return null
    return IosLoyaltyWallet(LoyaltyCustomerTransport(graph.get<ApiClients>().client, ::identity), isCurrent)
}

class IosLoyaltyRegister internal constructor(
    private val customer: LoyaltyCustomerTransport,
    private val access: WorkAccessRepository,
    private val orders: LoyaltyStaffSession,
    private val isCurrent: () -> Boolean,
) {
    private var guest: Triple<String, String, LoyaltyGuestAtRegister>? = null

    suspend fun points(): List<IosLoyaltyPoint> =
        if (!isCurrent()) emptyList() else access.currentPoints().getOrNull().orEmpty()
            .filter { isCurrent() && "quote" in it.capabilities && "confirm" in it.capabilities }
            .map { IosLoyaltyPoint(it.binding.pointId, it.displayName.orEmpty(), it.shopId) }

    suspend fun scanCheckIn(shopId: String, token: String): IosLoyaltyCheckIn? {
        guest = null
        if (!isCurrent()) return null
        return customer.scanCheckIn(shopId, token).getOrNull()?.ios()?.takeIf { isCurrent() }
    }

    suspend fun scan(token: String, pointId: String): List<IosLoyaltyOrderDrink> {
        guest = null
        if (!isCurrent() || loyaltyQrToken(token) == null) return emptyList()
        val result = customer.registerLookup().resolve(token, pointId).getOrNull() ?: return emptyList()
        if (!isCurrent()) return emptyList()
        guest = Triple(pointId, token, result)
        return result.drinks.map { IosLoyaltyOrderDrink(it.id, it.name, it.id in result.rewardDrinkIds) }
    }

    @OptIn(kotlin.uuid.ExperimentalUuidApi::class)
    suspend fun quote(drinkId: String, quantity: Int): IosLoyaltyOrderState? {
        val (point, token, lookup) = guest ?: return null
        if (!isCurrent() || quantity !in 1..20 || lookup.drinks.none { it.id == drinkId }) return null
        val line = StaffBasketLine(Uuid.random().toString(), drinkId, quantity)
        val reward = lookup.rewardId
        if (reward != null && drinkId !in lookup.rewardDrinkIds) return null
        val benefit = if (reward == null) StaffBenefit() else StaffBenefit("ExistingCoupon", line.lineId, reward)
        return perform { orders.quote(StaffBasket(point, token, listOf(line), benefit)) }
    }

    suspend fun retryQuote() = perform { orders.retryQuote() }
    suspend fun confirmPayment() = perform { orders.confirmPayment() }
    suspend fun cancelUnpaid() = perform { orders.cancelUnpaid() }
    suspend fun reconcile() = perform { orders.reconcile() }
    suspend fun acknowledge(orderId: String): IosLoyaltyOrderState? {
        guest = null
        return perform { orders.acknowledgeTerminalOrder(orderId) }
    }

    private suspend fun perform(action: suspend () -> StaffOrderResult): IosLoyaltyOrderState? {
        if (!isCurrent()) return null
        val result = action()
        if (!isCurrent()) return null
        return IosLoyaltyOrderState(
            result.status.name, result.orderState, result.reservation?.orderId,
            result.reservation?.stampsAfter, result.reservation?.freeDrinkCount ?: 0,
            result.canConfirm, result.canCancel, result.canAcknowledge,
        )
    }
}

data class IosLoyaltyPoint(val id: String, val name: String, val shopId: String? = null)
data class IosLoyaltyOrderDrink(val id: String, val name: String, val rewardEligible: Boolean)
data class IosLoyaltyOrderState(
    val status: String,
    val orderState: String?,
    val orderId: String?,
    val stampsAfter: Int?,
    val freeDrinkCount: Int,
    val canConfirm: Boolean,
    val canCancel: Boolean,
    val canAcknowledge: Boolean,
)

suspend fun openIosLoyaltyRegister(): IosLoyaltyRegister? {
    val graph = KoinPlatform.getKoin()
    val sessions = graph.get<SessionReader>()
    fun identity() = sessions.peekSession()
        ?.takeIf(sessions::isActiveSession)?.userId?.takeIf(String::isNotBlank)
        ?.let { it to sessions.accountGeneration() }
    val owner = identity() ?: return null
    val orders = graph.get<LoyaltyStaffSessionProvider>().open() ?: return null
    if (identity() != owner) return null
    return IosLoyaltyRegister(
        LoyaltyCustomerTransport(graph.get<ApiClients>().client, ::identity), graph.get(), orders,
    ) { identity() == owner }
}

data class IosLoyaltyProgram(val id: String, val name: String, val threshold: Int, val shopId: String? = null)

suspend fun findIosLoyaltyProgram(slug: String): IosLoyaltyProgram? {
    val graph = KoinPlatform.getKoin()
    val program = graph.get<LoyaltyEntry>().programByShop(slug).getOrNull() ?: return null
    val threshold = program.stampThreshold ?: return null
    return if (program.paused) null else IosLoyaltyProgram(program.id, program.name, threshold, program.shopId)
}

enum class IosLoyaltyJoinResult { Joined, RequiresLogin, Failed }

suspend fun joinIosLoyaltyProgram(slug: String, programId: String, requestId: String): IosLoyaltyJoinResult {
    val graph = KoinPlatform.getKoin()
    val sessions = graph.get<SessionReader>()
    val owner = sessions.loyaltyAccount() ?: return IosLoyaltyJoinResult.RequiresLogin
    val customer = LoyaltyCustomerTransport(graph.get<ApiClients>().client, sessions::loyaltyAccount)
    if (owner != sessions.loyaltyAccount()) return IosLoyaltyJoinResult.Failed
    val result = customer.join(graph.get(), slug, programId, requestId)
    return if (result.isSuccess && owner == sessions.loyaltyAccount()) IosLoyaltyJoinResult.Joined
    else IosLoyaltyJoinResult.Failed
}
