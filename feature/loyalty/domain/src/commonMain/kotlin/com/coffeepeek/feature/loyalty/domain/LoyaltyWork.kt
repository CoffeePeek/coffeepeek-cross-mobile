package com.coffeepeek.feature.loyalty.domain

import kotlin.time.Duration
import kotlin.time.Instant

enum class LoyaltyWorkRole { Owner, Barista }

/** A café whose QR this person may show. */
data class LoyaltyWorkShop(val shopId: String, val name: String, val role: LoyaltyWorkRole)
data class LoyaltyInvitation(val id: String, val shopName: String, val expiresAt: Instant)

/** The one-minute QR. Durations are counted from [serverTime], so a wrong clock on the phone changes nothing. */
class LoyaltyShopQr(val shopName: String, val url: String, val refreshIn: Duration, val validFor: Duration, val serverTime: Instant) {
    override fun toString() = "LoyaltyShopQr($shopName)"
}

/** A drink a guest has just confirmed with the QR from this phone. Contains nothing about the guest. */
data class LoyaltyShownVisit(
    val id: String,
    val result: LoyaltyVisitResult,
    val drink: LoyaltyDrink,
    val progress: LoyaltyProgress,
    val benefit: LoyaltyBenefit,
    val createdAt: Instant,
)

/** One instance belongs to one signed-in account; an account change cancels its requests. */
interface LoyaltyWorkRepository {
    suspend fun shops(): Result<List<LoyaltyWorkShop>>
    suspend fun invitations(): Result<List<LoyaltyInvitation>>

    /** Returns the invitations that are still waiting. */
    suspend fun answer(invitationId: String, accept: Boolean): Result<List<LoyaltyInvitation>>
    suspend fun shopQr(shopId: String): Result<LoyaltyShopQr>

    /** Newest first, only the last few minutes. */
    suspend fun shownVisits(shopId: String): Result<List<LoyaltyShownVisit>>
}
