package com.coffeepeek.feature.loyalty.domain

import kotlin.time.Instant

enum class LoyaltyVisitStatus { Ready, ScanRequired, CodeExpired, PrintedQrOff, LimitActive, Paused }
enum class LoyaltyVisitResult { Stamp, Benefit }
enum class LoyaltyBenefitKind { FreeDrink, DrinkDiscount, PermanentDiscount }

/** What the guest gets when the benefit is due. [discountPercent] is set for both kinds of discount. */
data class LoyaltyBenefit(val kind: LoyaltyBenefitKind, val discountPercent: Int?)
data class LoyaltyDrink(val id: String, val slug: String, val nameRu: String, val nameEn: String)

/** [stamps] paid drinks out of [stampsNeeded] before the benefit; [stampsNeeded] is zero for a permanent discount. */
data class LoyaltyProgress(val stamps: Int, val stampsNeeded: Int) {
    /** People count the gift too: six paid drinks and the free one are shown as "of 7". */
    val roundSize: Int get() = if (stampsNeeded == 0) 0 else stampsNeeded + 1
}

/** The guest's card at this café and what the next drink brings. */
data class LoyaltyVisitOffer(
    /** The server's id of the café; the app itself knows only the public address. */
    val shopId: String,
    val shopName: String,
    val status: LoyaltyVisitStatus,
    val progress: LoyaltyProgress,
    val nextResult: LoyaltyVisitResult,
    val benefit: LoyaltyBenefit,
    val drinks: List<LoyaltyDrink>,
    val suggestedDrinkId: String?,
    val visitToken: String?,
    val nextVisitAt: Instant?,
    val serverTime: Instant,
) {
    override fun toString() = "LoyaltyVisitOffer($status)"
}

/** The confirmed drink the guest shows to the barista. */
data class LoyaltyVisitReceipt(
    val id: String,
    val shopName: String,
    val result: LoyaltyVisitResult,
    val drink: LoyaltyDrink,
    val progress: LoyaltyProgress,
    val benefitReady: Boolean,
    val benefit: LoyaltyBenefit,
    val createdAt: Instant,
    val nextVisitAt: Instant?,
)

enum class LoyaltyProblem {
    CodeExpired, WrongQr, PrintedQrOff, LimitActive, Paused, DrinkNotEligible, InvitationUnavailable, NoAccess,
    TooManyRequests, NoConnection, Unavailable,
}

/** [undecided] means the server may have done the work: repeat the same request instead of starting a new one. */
class LoyaltyFailure(val problem: LoyaltyProblem, val undecided: Boolean = false, cause: Throwable? = null) :
    Exception("Loyalty: $problem", cause)

fun Throwable.loyaltyFailure(): LoyaltyFailure = this as? LoyaltyFailure ?: LoyaltyFailure(LoyaltyProblem.Unavailable)

/** One instance belongs to one signed-in account; an account change cancels its requests. */
interface LoyaltyVisitRepository {
    /** Adds nothing. Without [code] it only describes the program; null means the café has none. */
    suspend fun scan(shopSlug: String, code: String?): Result<LoyaltyVisitOffer?>

    /** Repeating the call with the same [requestId] returns the same visit and never adds a second stamp. */
    suspend fun confirm(requestId: String, shopId: String, drinkId: String, visitToken: String): Result<LoyaltyVisitReceipt>
}
