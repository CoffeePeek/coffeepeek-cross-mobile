package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.BearerSession
import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.core.network.SessionTokens
import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.domain.CouponStatus
import com.coffeepeek.feature.loyalty.domain.PointBinding
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoyaltyAccountReadsTest {
    private var account: Pair<String, Long>? = "member" to 7L
    private var requests = 0

    @Test
    fun walletUsesServerClockAndAnOpaqueCursorWithoutCaching() = runTest {
        client("me/wallet", wallet, cursor = "a=+/&b").use { http ->
            val reads = LoyaltyAccountReads(http) { account }
            repeat(2) {
                val page = reads.page("a=+/&b").getOrThrow()
                assertEquals(1_000L, page.serverTimeMillis)
                assertEquals("next", page.nextCursor)
                val coupon = page.coupons.single()
                assertEquals(CouponStatus.Reserved, coupon.status)
                assertFalse(coupon.mayPresent(page.serverTimeMillis))
            }
        }
        assertEquals(2, requests)
    }

    @Test
    fun noCursorOnFirstPageAndMissingNextCursorEndsPagination() = runTest {
        client("me/wallet", wallet.replace(",\"nextCursor\":\"next\"", "")).use { http ->
            val page = LoyaltyAccountReads(http) { account }.page(null).getOrThrow()
            assertNull(page.nextCursor)
        }
    }

    @Test
    fun workAccessPreservesGrantRevisionAndCapabilities() = runTest {
        client("work/access", points).use { http ->
            val (owner, staff) = LoyaltyAccountReads(http) { account }.currentPoints().getOrThrow()
            assertTrue(owner.permits(PointBinding("biz", "one", null, 2), "manage-staff"))
            val grant = PointBinding("biz", "two", "grant", 3)
            assertTrue(staff.permits(grant, "confirm"))
            assertFalse(staff.permits(grant.copy(grantId = "new"), "confirm"))
            assertFalse(staff.permits(grant, "manage-staff"))
        }
    }

    @Test
    fun invalidRoleBindingAndUnknownCouponStatusFailClosed() = runTest {
        client("work/access", points.replace("\"grant\"", "null")).use { http ->
            assertTrue(LoyaltyAccountReads(http) { account }.currentPoints().isFailure)
        }
        client("me/wallet", wallet.replace("Reserved", "Unknown")).use { http ->
            assertTrue(LoyaltyAccountReads(http) { account }.page(null).isFailure)
        }
    }

    @Test
    fun rejectionMalformedPayloadAndHttpFailureNeverExposeRawData() = runTest {
        for (code in listOf(HttpStatusCode.OK, HttpStatusCode.Unauthorized, HttpStatusCode.ServiceUnavailable)) {
            client("me/wallet", """{"isSuccess":false,"message":"private reason"}""", code).use { http ->
                val failure = LoyaltyAccountReads(http) { account }.page(null).exceptionOrNull()
                assertEquals("Loyalty data unavailable", failure?.message)
                assertNull(failure?.cause)
            }
        }
        client("me/wallet", "private malformed response").use { http ->
            val failure = LoyaltyAccountReads(http) { account }.page(null).exceptionOrNull()
            assertEquals("Loyalty data unavailable", failure?.message)
        }
    }

    @Test
    fun guestAndStaleScopesDoNotSendPrivateRequests() = runTest {
        client("me/wallet", wallet).use { http ->
            val old = LoyaltyAccountReads(http) { account }
            account = null
            assertTrue(LoyaltyAccountReads(http) { account }.page(null).isFailure)
            assertFailsWith<CancellationException> { old.page(null) }
            account = "member" to 8L
            assertFailsWith<CancellationException> { old.page(null) }
        }
        assertEquals(0, requests)
    }

    @Test
    fun switchDuringSuccessOrFailureDropsBothResults() = runTest {
        for (body in listOf(points, "{}")) {
            client("work/access", body) { account = "other" to 1L }.use { http ->
                account = "member" to 7L
                val reads = LoyaltyAccountReads(http) { account }
                assertFailsWith<CancellationException> { reads.currentPoints() }
            }
        }
        assertEquals(2, requests)
    }

    @Test
    fun transportCancellationPropagates() = runTest {
        client("me/wallet", wallet) { throw CancellationException("cancel") }.use { http ->
            assertFailsWith<CancellationException> { LoyaltyAccountReads(http) { account }.page(null) }
        }
    }

    @Test
    fun accountChangedWhileLoadingCredentialsStopsBothRequestsBeforeSend() = runTest {
        val session = object : BearerSession {
            override suspend fun load(): SessionTokens {
                account = "other" to 12L
                return SessionTokens("other-token", null)
            }
            override suspend fun save(tokens: SessionTokens?) = error("Unexpected save")
            override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?) = error("Unexpected replace")
            override suspend fun refresh(refreshToken: String) = error("Unexpected refresh")
        }
        val engine = MockEngine { requests++; respond("{}") }
        HttpClientFactory(engine).authenticatedApi("https://example.invalid", session).use { http ->
            val reads = LoyaltyAccountReads(http) { account }
            assertFailsWith<CancellationException> { reads.page("old-cursor") }
            account = "member" to 7L
            assertFailsWith<CancellationException> { reads.currentPoints() }
            assertEquals(0, requests)
        }
        engine.close()
    }

    private fun client(
        path: String,
        body: String,
        code: HttpStatusCode = HttpStatusCode.OK,
        cursor: String? = null,
        onRequest: () -> Unit = {},
    ) = HttpClient(MockEngine { request ->
        requests++
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("/api/loyalty/$path", request.url.encodedPath)
        assertEquals(cursor, request.url.parameters["cursor"])
        assertEquals("Bearer fake", request.headers[HttpHeaders.Authorization])
        assertEquals("no-cache, no-store", request.headers[HttpHeaders.CacheControl])
        onRequest()
        respond(body, code, headersOf(HttpHeaders.ContentType, "application/json"))
    }) {
        configureApiTransport("https://example.invalid")
        defaultRequest { bearerAuth("fake") }
    }
}

private val wallet = """
    {"isSuccess":true,"data":{"serverTime":"1970-01-01T00:00:01Z","nextCursor":"next","cards":[],
    "coupons":[{"couponId":"c","membershipId":"m","source":"Reward","status":"Reserved",
    "canPresent":false,"expiresAtUtc":"2030-01-01T00:00:00Z"}]}}
""".trimIndent()

private val points = """
    {"isSuccess":true,"data":[
        {"businessId":"biz","pointId":"one","role":"Owner","accessRevision":2,"capabilities":["manage-staff"]},
        {"businessId":"biz","pointId":"two","role":"Staff","grantId":"grant","accessRevision":3,"capabilities":["confirm"]}
    ]}
""".trimIndent()
