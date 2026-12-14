package com.coffeepeek.admin.di.profile

import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.data.LoyaltyCustomerTransport
import org.koin.mp.KoinPlatform

/** Native adapter over the same authenticated and account-fenced client used by Android. */
class IosLoyaltyWallet internal constructor(
    private val customer: LoyaltyCustomerTransport,
    private val isCurrent: () -> Boolean,
) {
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
