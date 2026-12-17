package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.authorizeWhile
import com.coffeepeek.core.network.disableAuthorizationReplay
import com.coffeepeek.core.network.envelopeData
import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.loyalty.api.*
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.*
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlin.time.Instant

class LoyaltyCustomerTransport(
    private val http: HttpClient,
    private val currentAccount: () -> Pair<String, Long>?,
) : LoyaltyGuestWallet, LoyaltyEnrollment, LoyaltyCheckIns {
    private val owner = currentAccount()

    private fun HttpRequestBuilder.checkInHeaders(allowRefresh: Boolean = true) {
        authorizeWhile { owner != null && owner == currentAccount() }
        if (!allowRefresh) disableAuthorizationReplay()
        header(HttpHeaders.CacheControl, "no-cache, no-store")
    }

    override suspend fun issueCheckIn(attemptId: String, shopId: String) = read {
        require(attemptId.validId() && shopId.validId())
        val response = http.post("/api/loyalty/checkins") {
            expectSuccess = false // A missing active program is an ordinary check-in.
            checkInHeaders()
            contentType(ContentType.Application.Json)
            setBody(mapOf("checkInAttemptId" to attemptId, "coffeeShopId" to shopId))
        }
        if (response.status == HttpStatusCode.NotFound) LoyaltyCheckIn("inactive", null, 0)
        else response.payload<CheckInWire>().checked(shopId, attemptId, issuing = true)
    }

    override suspend fun checkInStatus(attemptId: String, shopId: String) = read {
        require(attemptId.validId() && shopId.validId())
        http.get("/api/loyalty/me/checkins/$attemptId") {
            checkInHeaders()
        }.payload<CheckInWire>().checked(shopId, attemptId)
    }

    override suspend fun scanCheckIn(shopId: String, token: String) = read {
        require(shopId.validId() && checkInQrToken(token) != null)
        http.post("/api/loyalty/work/checkins/scan") {
            checkInHeaders(allowRefresh = false)
            contentType(ContentType.Application.Json)
            setBody(mapOf("coffeeShopId" to shopId, "token" to token))
        }.payload<CheckInWire>().checked(shopId, null).also { check(it.status == "credited") }
    }

    override suspend fun join(
        programs: LoyaltyEntry, slug: String, programId: String, requestId: String,
    ): Result<Unit> = read {
        require(programId.validId() && requestId.validId())
        val current = programs.programByShop(slug).getOrThrow()
        check(current != null && current.id == programId && !current.paused && current.stampThreshold != null)
        if (owner != currentAccount()) throw CancellationException("Loyalty account changed")
        val response = http.post("/api/loyalty/programs/$programId/memberships") {
            authorizeWhile { owner == currentAccount() }
            contentType(ContentType.Application.Json)
            setBody(mapOf("requestId" to requestId))
        }.payload<MembershipWire>()
        check(response.programId.equals(programId, ignoreCase = true) && response.membershipId.validId())
    }

    override suspend fun wallet(cursor: String?) = read {
        http.get("/api/loyalty/me/wallet") {
            authorizeWhile { owner == currentAccount() }
            header(HttpHeaders.CacheControl, "no-cache, no-store")
            if (cursor != null) parameter("cursor", cursor)
        }.payload<CardsWire>().let { response ->
            LoyaltyWalletSnapshot(
                response.cards.map { LoyaltyCard(it.membershipId, it.programName, it.progress, it.rule.threshold, it.canAccrue) },
                response.coupons.filter { it.canPresent && it.status == "Available" }.map { it.reward() },
                response.nextCursor,
            )
        }
    }

    override suspend fun issue(requestId: String, membershipId: String, rewardId: String?) = read {
        http.post("/api/loyalty/presentations") {
            authorizeWhile { owner == currentAccount() }
            contentType(ContentType.Application.Json)
            setBody(IssueWire(requestId, membershipId, if (rewardId == null) "Accrual" else "Redeem", rewardId))
        }.payload<QrWire>().let {
            val duration = (Instant.parse(it.expiresAt) - Instant.parse(it.serverTime)).inWholeMilliseconds
            LoyaltyQr(requireNotNull(loyaltyQrToken(it.token)), duration.also { millis -> require(millis in 1..300_000) })
        }
    }

    fun registerLookup(): LoyaltyRegisterLookup = LoyaltyRegisterLookup { token, point ->
        read {
            requireNotNull(loyaltyQrToken(token))
            val resolved = http.post("/api/loyalty/work/presentations/resolve") {
                authorizeWhile { owner == currentAccount() }
                contentType(ContentType.Application.Json)
                setBody(ResolveWire(token, point))
            }.payload<ResolvedWire>()
            check(resolved.pointId == point)
            // Redemption codes are tied to one coupon; never pick a coupon from an ambiguous response.
            val reward = if (resolved.purpose == "Redeem")
                resolved.eligibleCoupons.single { it.canPresent && it.status == "Available" } else null
            val allowed = resolved.rule.eligibleDrinkIds + resolved.nextRule?.eligibleDrinkIds.orEmpty() +
                reward?.drinkIds.orEmpty()
            val drinks = resolved.registerDrinks.map { LoyaltyDrink(it.id, it.nameRu.ifBlank { it.nameEn }) }
                .filter { it.id in allowed && it.name.isNotBlank() }
            check(drinks.isNotEmpty())
            LoyaltyGuestAtRegister(drinks, reward?.couponId, reward?.drinkIds.orEmpty())
        }
    }

    private suspend fun <T> read(operation: suspend () -> T): Result<T> {
        if (owner == null || owner != currentAccount()) throw CancellationException("Loyalty account changed")
        val result = requestResult(operation)
        if (owner != currentAccount()) throw CancellationException("Loyalty account changed")
        return if (result.isSuccess) result else Result.failure(IllegalStateException("Loyalty request unavailable"))
    }
}

private suspend inline fun <reified T> HttpResponse.payload(): T {
    check(status == HttpStatusCode.OK)
    return envelopeData<T> { IllegalStateException("Loyalty response rejected") }
}

@Serializable private data class MembershipWire(val membershipId: String, val programId: String)
@Serializable private data class CardsWire(val cards: List<CardWire>, val coupons: List<RewardWire>, val nextCursor: String? = null)
@Serializable private data class CardWire(
    val membershipId: String, val programName: String, val progress: Int, val rule: RuleWire, val canAccrue: Boolean,
)
@Serializable private data class RuleWire(val threshold: Int, val eligibleDrinkIds: Set<String>)
@Serializable private data class RewardWire(
    val couponId: String, val membershipId: String, val drinkIds: Set<String>, val status: String, val canPresent: Boolean,
) {
    fun reward() = LoyaltyReward(couponId, membershipId, drinkIds)
}
@Serializable private class IssueWire(val requestId: String, val membershipId: String, val purpose: String, val couponId: String?)
@Serializable private class ResolveWire(val token: String, val pointId: String)
@Serializable private class QrWire(val token: String, val serverTime: String, val expiresAt: String)
@Serializable private data class ResolvedWire(
    val pointId: String, val purpose: String, val rule: RuleWire, val nextRule: RuleWire? = null,
    val eligibleCoupons: List<RewardWire>, val registerDrinks: List<DrinkWire> = emptyList(),
)
@Serializable private data class DrinkWire(val id: String, val nameRu: String, val nameEn: String)

@Serializable
private class CheckInWire(
    val checkInAttemptId: String,
    val coffeeShopId: String,
    val token: String? = null,
    val serverTime: String,
    val expiresAt: String,
    val status: String,
) {
    fun checked(shop: String, attempt: String?, issuing: Boolean = false): LoyaltyCheckIn {
        check(coffeeShopId.equals(shop, ignoreCase = true) && checkInAttemptId.validId())
        check(attempt == null || attempt.equals(checkInAttemptId, ignoreCase = true))
        check(status in setOf("pending", "expired", "credited"))
        if (status != "pending") return LoyaltyCheckIn(status, null, 0)
        val ttl = (Instant.parse(expiresAt) - Instant.parse(serverTime)).inWholeMilliseconds
        if (ttl <= 0) return LoyaltyCheckIn("expired", null, 0)
        val code = if (issuing) requireNotNull(token?.let(::checkInQrToken)) else null
        return LoyaltyCheckIn(status, code, ttl)
    }
}
