package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.BearerSession
import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.core.network.SessionTokens
import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.api.loyaltyQrToken
import com.coffeepeek.feature.loyalty.api.LoyaltyEntry
import com.coffeepeek.feature.loyalty.api.ShopProgram
import io.ktor.http.content.TextContent
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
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

    private val programId = "00000000-0000-0000-0000-000000000001"
    private val requestId = "00000000-0000-0000-0000-000000000002"
    private val membershipId = "00000000-0000-0000-0000-000000000003"
    private val program = ShopProgram(programId, "Coffee", false, 6)

    @Test
    fun membershipRequiresCurrentStampProgramAndKeepsTheRequestIdOnRetry() = runTest {
        var requests = 0
        client("""{"programId":"$programId","membershipId":"$membershipId","progress":2}""") {
            assertEquals(HttpMethod.Post, it.method)
            assertEquals("/api/loyalty/programs/$programId/memberships", it.url.encodedPath)
            assertEquals("""{"requestId":"$requestId"}""", (it.body as TextContent).text)
            requests++
        }.use { http ->
            val customer = transport(http)
            for (p in listOf(null, program.copy(paused = true), program.copy(stampThreshold = null), program.copy(id = "changed"))) {
                assertTrue(customer.join(LoyaltyEntry { Result.success(p) }, "shop", programId, requestId).isFailure)
            }
            repeat(2) { customer.join(LoyaltyEntry { Result.success(program) }, "shop", programId, requestId).getOrThrow() }
        }
        assertEquals(2, requests)
    }

    @Test
    fun switchedOrGuestAccountCannotEnroll() = runTest {
        client("{}") { fail("unexpected enrollment") }.use { http ->
            val customer = transport(http)
            val programs = LoyaltyEntry { account = null; Result.success(program) }
            assertFailsWith<CancellationException> { customer.join(programs, "shop", programId, requestId) }
            assertFailsWith<CancellationException> { transport(http).join(programs, "shop", programId, requestId) }
        }
    }

    @Test
    fun membershipOfAnotherProgramIsNotSuccess() = runTest {
        client("""{"programId":"$requestId","membershipId":"$membershipId"}""").use { http ->
            val result = transport(http).join(LoyaltyEntry { Result.success(program) }, "shop", programId, requestId)
            assertTrue(result.isFailure)
        }
    }

    @Test
    fun inactiveShopIsAnOrdinaryCheckInEvenWithStrictHttpClient() = runTest {
        HttpClient(MockEngine { respond("{}", status = io.ktor.http.HttpStatusCode.NotFound) }) {
            configureApiTransport("https://test.invalid")
            expectSuccess = true
        }.use { http ->
            val response = transport(http).issueCheckIn(requestId, programId).getOrThrow()
            assertEquals("inactive", response.status)
            assertNull(response.token)
        }
    }

    private val checkInCode = "CPCHK1:" + token.lowercase()
    private fun checkInResponse(status: String) =
        """{"checkInAttemptId":"$requestId","coffeeShopId":"$programId","status":"$status",
           "token":"$checkInCode","serverTime":"2026-12-16T12:00:00Z","expiresAt":"2026-12-16T12:02:00Z"}"""

    @Test
    fun checkInIsIssuedWithoutEnrollmentAndStatusNeverRevealsToken() = runTest {
        val paths = mutableListOf<String>()
        client(checkInResponse("pending")) { paths.add(it.url.encodedPath) }.use { http ->
            val api = transport(http)
            val issued = api.issueCheckIn(requestId, programId).getOrThrow()
            assertEquals(checkInCode, issued.token)
            assertFalse(issued.toString().contains(checkInCode))
            assertEquals(120_000L, issued.lifetimeMillis)
            assertNull(api.checkInStatus(requestId, programId).getOrThrow().token)
            assertEquals(listOf("/api/loyalty/checkins", "/api/loyalty/me/checkins/$requestId"), paths)
            assertTrue(api.checkInStatus(membershipId, programId).isFailure)
            assertTrue(api.checkInStatus(requestId, membershipId).isFailure)
        }
    }

    @Test
    fun checkInScanRejectsPaymentAndWrongPoint() = runTest {
        var requests = 0
        client(checkInResponse("credited")) {
            requests++
            assertEquals(HttpMethod.Post, it.method)
            assertEquals("/api/loyalty/work/checkins/scan", it.url.encodedPath)
        }.use { http ->
            val api = transport(http)
            assertTrue(api.scanCheckIn(programId, token).isFailure)
            assertEquals(0, requests)
            assertTrue(api.scanCheckIn(membershipId, checkInCode).isFailure)
            assertEquals("credited", api.scanCheckIn(programId, checkInCode).getOrThrow().status)
        }
    }

    @Test
    fun accountSwitchDropsCheckInResponse() = runTest {
        client(checkInResponse("pending")) { account = null }.use { http ->
            assertFailsWith<CancellationException> { transport(http).issueCheckIn(requestId, programId) }
        }
    }

    private class CheckInAuthSession : BearerSession {
        var current: SessionTokens? = SessionTokens("stale", "refresh")
        var refreshes = 0

        override suspend fun load() = current
        override suspend fun save(tokens: SessionTokens?) { current = tokens }
        override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?): Boolean {
            if (current !== expected) return false
            save(tokens)
            return true
        }
        override suspend fun refresh(refreshToken: String): Result<SessionTokens> {
            assertEquals("refresh", refreshToken)
            refreshes++
            return Result.success(SessionTokens("fresh", "next"))
        }
    }

    @Test
    fun checkInIssueRefreshesExpiredAuthAndRetriesWithSameAttempt() = runTest {
        val session = CheckInAuthSession()
        val attemptBodies = mutableListOf<String>()
        val engine = MockEngine { request ->
            assertEquals("/api/loyalty/checkins", request.url.encodedPath)
            attemptBodies += (request.body as TextContent).text
            if (request.headers[HttpHeaders.Authorization] == "Bearer stale") respond("", HttpStatusCode.Unauthorized)
            else {
                assertEquals("Bearer fresh", request.headers[HttpHeaders.Authorization])
                respond("""{"isSuccess":true,"data":${checkInResponse("pending")}}""", headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        try {
            HttpClientFactory(engine).authenticatedApi("https://test.invalid", session).use {
                assertEquals(checkInCode, transport(it).issueCheckIn(requestId, programId).getOrThrow().token)
            }
        } finally { engine.close() }
        assertEquals(1, session.refreshes)
        assertEquals(2, attemptBodies.size)
        assertEquals(attemptBodies[0], attemptBodies[1])
        assertTrue(attemptBodies[0].contains(requestId))
    }

    @Test
    fun staffScanNeverReplaysWhenAuthenticationIsRejected() = runTest {
        val session = CheckInAuthSession()
        var attempts = 0
        val engine = MockEngine { attempts++; respond("", HttpStatusCode.Unauthorized) }
        try {
            HttpClientFactory(engine).authenticatedApi("https://test.invalid", session).use {
                assertTrue(transport(it).scanCheckIn(programId, checkInCode).isFailure)
            }
        } finally { engine.close() }
        assertEquals(1, attempts)
        assertEquals(0, session.refreshes)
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
