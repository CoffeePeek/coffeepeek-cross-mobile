package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.api.loyaltyQrToken
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class LoyaltyCustomerTransportTest {
    private val token = "12ABCDEF".repeat(8)
    private var account: Pair<String, Long>? = "member" to 1L
    private fun transport(http: HttpClient) = LoyaltyCustomerTransport(http) { account }

    @Test
    fun walletShowsCardsAndOnlyAvailableRewards() = runTest {
        client("""{"cards":[{"membershipId":"member","programName":"Test","progress":3,
            "canAccrue":true,"rule":{"threshold":6,"eligibleDrinkIds":["coffee"]}}],
            "coupons":[${coupon("Available")},${coupon("Used")}]}""") { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("a=+", request.url.parameters["cursor"])
        }.use {
            val wallet = transport(it).wallet("a=+").getOrThrow()
            assertEquals(3, wallet.cards.single().progress)
            assertEquals("reward", wallet.rewards.single().id)
            assertNull(wallet.nextCursor)
        }
    }

    @Test
    fun issuanceUsesServerLifetimeAndRedactsTheCode() = runTest {
        client("""{"token":"$token","serverTime":"2026-12-14T20:00:00Z","expiresAt":"2026-12-14T20:01:00Z"}""") { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/loyalty/presentations", request.url.encodedPath)
        }.use {
            val qr = transport(it).issue("request", "member", "reward").getOrThrow()
            assertEquals(60_000L, qr.lifetimeMillis)
            assertFalse(qr.toString().contains(token))
        }
    }

    @Test
    fun onlyAuthorizedDrinkRowsAndTheSingleScannedRewardAppear() = runTest {
        client("""{"purpose":"Redeem","pointId":"point","rule":{"threshold":6,"eligibleDrinkIds":["coffee"]},
            "eligibleCoupons":[${coupon("Available")}],
            "registerDrinks":[{"id":"coffee","nameRu":"Эспрессо","nameEn":"Espresso"},{"id":"other","nameRu":"Чай","nameEn":"Tea"}]}""").use {
            val register = transport(it).registerLookup()
            val resolved = register.resolve(token, "point").getOrThrow()
            assertEquals("reward", resolved.rewardId)
            assertEquals(listOf("Эспрессо"), resolved.drinks.map { drink -> drink.name })
            assertTrue(register.resolve(token, "different-point").isFailure)
            assertTrue(register.resolve("https://example.test", "point").isFailure)
        }
        assertNull(loyaltyQrToken("X".repeat(64)))
    }

    @Test
    fun accountChangeDropsInFlightQr() = runTest {
        client("""{"token":"$token","serverTime":"2026-12-14T20:00:00Z","expiresAt":"2026-12-14T20:01:00Z"}""") {
            account = "other" to 2L
        }.use {
            assertFailsWith<CancellationException> { transport(it).issue("request", "member", null) }
        }
    }

    private fun coupon(status: String) =
        """{"couponId":"reward","membershipId":"member","drinkIds":["coffee"],"status":"$status","canPresent":true}"""

    private fun client(data: String, inspect: (HttpRequestData) -> Unit = {}) = HttpClient(MockEngine { request ->
        inspect(request)
        respond("""{"isSuccess":true,"data":$data}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
    }) {
        configureApiTransport("https://test.invalid")
    }
}
