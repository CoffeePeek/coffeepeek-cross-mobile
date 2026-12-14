package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.BearerSession
import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.core.network.SessionTokens
import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.api.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*

class StaffOrderSessionTest {
    @Test
    fun lostQuoteAndDecisionUseSameBasketThenReadExactOrderWithoutAnotherPayment() = runTest {
        val fake = Till()
        val provider = fake.provider()
        fake.http.use {
            val session = provider.open()!!
            assertEquals(StaffOrderStatus.QuoteUncertain, session.quote(basket()).status)
            assertEquals(StaffOrderStatus.QuoteUncertain, session.quote(basket(quantity = 3)).status)
            assertEquals(StaffOrderStatus.QuoteUncertain, session.reconcile().status)
            val quote = session.retryQuote()
            assertEquals(StaffOrderStatus.Quoted, quote.status)
            assertEquals(3, quote.reservation?.stampsAfter)
            assertTrue(quote.canConfirm)
            assertTrue(quote.canCancel)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.confirmPayment().status)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.confirmPayment().status)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.cancelUnpaid().status)
            val reconciled = session.reconcile()
            assertEquals("Committed", reconciled.orderState)
            assertTrue(reconciled.canAcknowledge)
            assertFalse(reconciled.canConfirm)
            assertEquals(StaffOrderStatus.HoldActive, session.quote(basket()).status)
        }
        fake.verifyLostPayment()
    }

    @Test
    fun nextCustomerRequiresExplicitAcknowledgementOfTheExactTerminalOrder() = runTest {
        val fake = Till(loseQuote = false)
        fake.http.use {
            val session = fake.provider().open()!!
            assertEquals(StaffOrderStatus.Quoted, session.quote(basket()).status)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.confirmPayment().status)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.acknowledgeTerminalOrder(ORDER).status)
            assertEquals(StaffOrderStatus.HoldActive, session.quote(basket()).status)
            val reconciled = session.reconcile()
            assertEquals("Committed", reconciled.orderState)
            assertTrue(reconciled.canAcknowledge)
            assertFalse(reconciled.canConfirm)
            assertEquals(StaffOrderStatus.HoldActive, session.acknowledgeTerminalOrder(QUOTE).status)
            assertEquals("Committed", session.acknowledgeTerminalOrder(ORDER).orderState)
            assertEquals(StaffOrderStatus.Quoted, session.quote(basket(token = "b".repeat(64))).status)
        }
        assertEquals(1, fake.calls.count { it.path.endsWith("/confirm") })
        assertNotEquals(fake.calls.first().body!!["clientOrderId"], fake.calls.last().body!!["clientOrderId"])
    }

    @Test
    fun cancelVerifiesReleaseBeforeNewIdsAndSelectsExactBenefitFields() = runTest {
        val fake = Till(loseQuote = false, loseConfirm = false)
        fake.http.use {
            val session = fake.provider().open()!!
            val coupon = basket(benefit = StaffBenefit("ExistingCoupon", LINE, COUPON))
            assertEquals(StaffOrderStatus.Quoted, session.quote(coupon).status)
            assertEquals(StaffOrderStatus.HoldActive, session.quote(basket()).status)
            assertEquals("Cancelled", session.cancelUnpaid().orderState)
            val reward = basket(benefit = StaffBenefit("EarnedReward", LINE), token = "b".repeat(64))
            assertEquals(StaffOrderStatus.Quoted, session.quote(reward).status)
        }
        fake.verifyCancelAndReplace()
    }

    @Test
    fun accountChangeDropsPrivateResultAndProviderReusesOnlyOneActiveLogin() = runTest {
        val fake = Till(loseQuote = false)
        fake.http.use {
            val provider = fake.provider()
            val old = provider.open()!!
            assertSame(old, provider.open())
            fake.afterRequest = { fake.account = "other" to 2L }
            assertFailsWith<CancellationException> { old.quote(basket()) }
            assertFailsWith<CancellationException> { old.retryQuote() }
            assertNotSame(old, provider.open())
            fake.account = null
            assertNull(provider.open())
        }
        assertEquals(1, fake.calls.size)
    }

    @Test
    fun cancellationOfInFlightDecisionCannotEnableNewPayment() = runTest {
        val fake = Till(loseQuote = false, loseConfirm = false)
        val entered = CompletableDeferred<Unit>()
        fake.http.use {
            val session = fake.provider().open()!!
            assertEquals(StaffOrderStatus.Quoted, session.quote(basket()).status)
            fake.beforeConfirm = { entered.complete(Unit); CompletableDeferred<Unit>().await() }
            val decision = async { session.confirmPayment() }
            entered.await()
            assertEquals(StaffOrderStatus.Busy, session.confirmPayment().status)
            decision.cancel()
            assertFailsWith<CancellationException> { decision.await() }
            assertEquals(StaffOrderStatus.ReconcileRequired, session.confirmPayment().status)
            assertEquals("Reserved", session.reconcile().orderState)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.confirmPayment().status)
        }
        assertEquals(1, fake.calls.count { it.path.endsWith("/confirm") })
    }

    @Test
    fun invalidInputAndExpiredQuoteNeverConfirm() = runTest {
        val fake = Till(loseQuote = false, expired = true)
        fake.http.use {
            val session = fake.provider().open()!!
            assertEquals(StaffOrderStatus.InvalidBasket, session.quote(basket(quantity = 300)).status)
            assertEquals(StaffOrderStatus.InvalidBasket, session.quote(basket(benefit = StaffBenefit("None", LINE))).status)
            assertEquals(StaffOrderStatus.InvalidBasket, session.quote(basket(token = "bad")).status)
            assertEquals(StaffOrderStatus.HoldExpired, session.quote(basket()).status)
            assertEquals(StaffOrderStatus.HoldExpired, session.confirmPayment().status)
        }
        assertEquals(1, fake.calls.size)
    }

    @Test
    fun wrongOrderOrUnknownDecisionDoesNotUnlockPayment() = runTest {
        val fake = Till(loseQuote = false, loseConfirm = false, outcomeId = id(44))
        fake.http.use {
            val session = fake.provider().open()!!
            assertEquals(StaffOrderStatus.Quoted, session.quote(basket()).status)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.confirmPayment().status)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.reconcile().status)
            assertEquals(StaffOrderStatus.ReconcileRequired, session.confirmPayment().status)
        }
        assertEquals(1, fake.calls.count { it.path.endsWith("/confirm") })
    }

    @Test
    fun unauthorizedPostsDoNotReplayWithRefreshedCredentials() = runTest {
        var refreshes = 0
        val session = object : BearerSession {
            override suspend fun load() = SessionTokens("fake", "refresh-fake")
            override suspend fun save(tokens: SessionTokens?) = error("Unexpected save")
            override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?) = true
            override suspend fun refresh(refreshToken: String): Result<SessionTokens> {
                refreshes++
                return Result.success(SessionTokens("other", "other"))
            }
        }
        MockEngine { respond("{}", HttpStatusCode.Unauthorized) }.use { engine ->
            HttpClientFactory(engine).authenticatedApi(ORIGIN, session).use { client ->
                val staff = staffProvider(client, { "member" to 8L }, { id(19) }).open()!!
                assertEquals(StaffOrderStatus.QuoteRejected, staff.quote(basket()).status)
            }
        }
        assertEquals(0, refreshes)
    }
}

private data class Call(val method: String, val path: String, val body: JsonObject?)

private class Till(
    private var loseQuote: Boolean = true,
    private var loseConfirm: Boolean = true,
    private val expired: Boolean = false,
    private val outcomeId: String = ORDER,
) {
    var account: Pair<String, Long>? = "cashier" to 1L
    var beforeConfirm: suspend () -> Unit = {}
    var afterRequest: () -> Unit = {}
    private var state = "Reserved"
    private var nextId = 20
    val calls = mutableListOf<Call>()
    val http = HttpClient(MockEngine { request ->
        val call = record(request)
        afterRequest()
        when {
            call.path.endsWith("/quotes") -> respond(quote(request), headers = JSON_HEADERS)
            call.path.endsWith("/confirm") -> {
                beforeConfirm()
                respond(confirm(request), headers = JSON_HEADERS)
            }
            call.path.endsWith("/cancel") -> {
                state = "Cancelled"
                respond(outcome(), headers = JSON_HEADERS)
            }
            else -> respond(outcome(), headers = JSON_HEADERS)
        }
    }) {
        configureApiTransport(ORIGIN)
        defaultRequest { bearerAuth("fake") }
    }

    fun provider() = staffProvider(http, { account }) { id(++nextId) }

    fun verifyLostPayment() {
        val order = "/api/loyalty/work/orders/$ORDER"
        assertEquals(listOf("$order/confirm", order), calls.drop(2).map(Call::path))
        val first = calls.first().body!!
        assertEquals(first, calls[1].body)
        assertEquals(setOf("clientOrderId", "requestId", "pointId", "presentationToken", "lines", "selectedBenefit"), first.keys)
        assertEquals(id(21), first["requestId"]!!.jsonPrimitive.content)
        assertEquals(id(22), first["clientOrderId"]!!.jsonPrimitive.content)
        assertEquals(buildJsonObject { put("kind", "None") }, first["selectedBenefit"])
        val confirm = calls[2]
        assertEquals("POST", confirm.method)
        assertEquals<JsonElement?>(Json.parseToJsonElement("""{"requestId":"${id(23)}","quoteId":"$QUOTE","quoteRevision":2,"paymentConfirmed":true}"""), confirm.body)
        assertEquals("GET", calls.last().method)
        assertNull(calls.last().body)
    }

    fun verifyCancelAndReplace() {
        val (old, cancel, replacement) = calls
        assertEquals("/api/loyalty/work/orders/$ORDER/cancel", cancel.path)
        assertEquals<JsonElement?>(Json.parseToJsonElement("""{"requestId":"${id(23)}","quoteRevision":2}"""), cancel.body)
        assertNotEquals(old.body!!["clientOrderId"], replacement.body!!["clientOrderId"])
        assertNotEquals(old.body["requestId"], replacement.body["requestId"])
        assertEquals(setOf("kind", "lineId", "couponId"), old.body["selectedBenefit"]!!.jsonObject.keys)
        assertEquals(setOf("kind", "lineId"), replacement.body["selectedBenefit"]!!.jsonObject.keys)
    }

    private fun record(request: HttpRequestData): Call {
        assertEquals("Bearer fake", request.headers[HttpHeaders.Authorization])
        assertEquals("no-cache, no-store", request.headers[HttpHeaders.CacheControl])
        assertTrue(request.url.encodedPath.startsWith("/api/loyalty/work/orders/"))
        if (request.method == HttpMethod.Post) {
            assertEquals(ContentType.Application.Json, request.body.contentType?.withoutParameters())
        }
        val payload = (request.body as? TextContent)?.text?.let { Json.parseToJsonElement(it).jsonObject }
        return Call(request.method.value, request.url.encodedPath, payload).also(calls::add)
    }

    private fun quote(req: HttpRequestData): String {
        if (loseQuote) {
            loseQuote = false
            throw HttpRequestTimeoutException(req)
        }
        state = "Reserved"
        val deadline = if (expired) "2027-01-01T10:00:00Z" else "2027-01-01T10:05:00Z"
        return """{"isSuccess":true,"data":{"orderId":"$ORDER","quoteId":"$QUOTE","quoteRevision":2,"state":"Reserved","pointId":"$POINT","serverTime":"2027-01-01T10:00:00Z","expiresAt":"$deadline","stampsBefore":1,"stampsAfter":3,"cycles":[],"issuedRewardPreview":[]}}"""
    }

    private fun confirm(req: HttpRequestData): String {
        state = "Committed"
        if (loseConfirm) {
            loseConfirm = false
            throw HttpRequestTimeoutException(req)
        }
        return outcome()
    }

    private fun outcome() = """{"isSuccess":true,"data":{"orderId":"$outcomeId","state":"$state","serverTime":"2027-01-01T10:00:02Z","expiresAt":"2027-01-01T10:05:00Z","ledgerOperationIds":[],"issuedCoupons":[]}}"""
}

private const val ORIGIN = "https://example.invalid"
private val JSON_HEADERS = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
private val ORDER = id(1)
private val QUOTE = id(2)
private val POINT = id(3)
private val LINE = id(4)
private val COUPON = id(5)

private fun id(n: Int) = "92170000-0000-4000-8000-${n.toString().padStart(12, '0')}"
private fun basket(quantity: Int = 2, benefit: StaffBenefit = StaffBenefit(), token: String = "a".repeat(64)) =
    StaffBasket(POINT, token, listOf(StaffBasketLine(LINE, id(6), quantity)), benefit)
