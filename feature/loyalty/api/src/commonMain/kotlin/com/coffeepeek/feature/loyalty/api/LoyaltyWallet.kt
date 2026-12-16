package com.coffeepeek.feature.loyalty.api

data class LoyaltyCard(val membershipId: String, val name: String, val progress: Int, val threshold: Int, val canAccrue: Boolean)
data class LoyaltyReward(val id: String, val membershipId: String, val drinkIds: Set<String>)
data class LoyaltyWalletSnapshot(val cards: List<LoyaltyCard>, val rewards: List<LoyaltyReward>, val nextCursor: String?)
data class LoyaltyDrink(val id: String, val name: String)
data class LoyaltyGuestAtRegister(val drinks: List<LoyaltyDrink>, val rewardId: String?, val rewardDrinkIds: Set<String>)

class LoyaltyQr(val token: String, val lifetimeMillis: Long) {
    override fun toString() = "LoyaltyQr(<redacted>)"
}

fun interface LoyaltyEnrollment {
    suspend fun join(programs: LoyaltyEntry, slug: String, programId: String, requestId: String): Result<Unit>
}

interface LoyaltyGuestWallet {
    suspend fun wallet(cursor: String?): Result<LoyaltyWalletSnapshot>
    suspend fun issue(requestId: String, membershipId: String, rewardId: String?): Result<LoyaltyQr>
}

fun interface LoyaltyRegisterLookup {
    suspend fun resolve(token: String, pointId: String): Result<LoyaltyGuestAtRegister>
}

/** Only Codes issued by CoffeePeek are forwarded; arbitrary scanned URLs are never opened. */
fun loyaltyQrToken(value: String): String? =
    value.takeIf { it.length == 64 && it.all { char -> char in '0'..'9' || char in 'a'..'f' || char in 'A'..'F' } }

/** A check-in is independent of payment and coupon presentations. */
interface LoyaltyCheckIns {
    suspend fun issueCheckIn(attemptId: String, shopId: String): Result<LoyaltyCheckIn>
    suspend fun checkInStatus(attemptId: String, shopId: String): Result<LoyaltyCheckIn>
    suspend fun scanCheckIn(shopId: String, token: String): Result<LoyaltyCheckIn>
}

class LoyaltyCheckIn(val status: String, val token: String?, val lifetimeMillis: Long) {
    override fun toString() = "LoyaltyCheckIn(status=$status)"
}

fun checkInQrToken(value: String): String? =
    value.takeIf { it.length == 71 && it.startsWith("CPCHK1:") &&
        it.drop(7).all { c -> c in '0'..'9' || c in 'a'..'f' } }
