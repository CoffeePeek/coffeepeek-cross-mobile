package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.domain.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LoyaltyBackendTest {
    private var account: Pair<String, Long>? = "guest" to 1L

    @Test fun scanReadsTheCardAndSendsTheCodeOnlyInTheBody() = runTest {
        val offer = visits(PREVIEW) { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://example.invalid/api/loyalty/visits/scan", request.url.toString())
            assertEquals("""{"shopSlug":"marks","code":"secret"}""", (request.body as TextContent).text)
            assertEquals("no-cache, no-store", request.headers[HttpHeaders.CacheControl])
        }.scan("marks", "secret").getOrThrow()!!
        assertEquals(SHOP, offer.shopId)
        assertEquals(LoyaltyVisitStatus.Ready, offer.status)
        assertEquals(LoyaltyProgress(3, 6), offer.progress)
        assertEquals(7, offer.progress.roundSize)
        assertEquals("Латте", offer.drinks.single().nameEn)
        assertEquals("latte", offer.suggestedDrinkId)
        assertFalse(offer.toString().contains("token"))
    }

    @Test fun aCafeWithoutAProgramIsNotAnError() = runTest {
        assertNull(visits("{}", HttpStatusCode.NotFound).scan("marks", null).getOrThrow())
    }

    @Test fun anAnswerAboutAnotherCafeIsRefused() = runTest {
        assertTrue(visits(VISIT).confirm("r1", "another", "latte", "token").isFailure)
        assertTrue(visits(PREVIEW.replace("\"visitToken\":\"token\",", "")).scan("marks", "secret").isFailure)
    }

    @Test fun confirmationReadsTheReceipt() = runTest {
        val receipt = visits(VISIT) { request ->
            assertEquals("/api/loyalty/visits", request.url.encodedPath)
            assertEquals("""{"requestId":"r1","shopId":"$SHOP","drinkId":"latte","visitToken":"token"}""", (request.body as TextContent).text)
        }.confirm("r1", SHOP, "latte", "token").getOrThrow()
        assertEquals(LoyaltyVisitResult.Benefit, receipt.result)
        assertEquals(LoyaltyBenefit(LoyaltyBenefitKind.DrinkDiscount, 50), receipt.benefit)
        assertEquals(Instant.parse("2026-12-27T13:00:00Z"), receipt.nextVisitAt)
    }

    @Test fun refusalsKeepTheirReason() = runTest {
        val reasons = mapOf("QR_EXPIRED" to LoyaltyProblem.CodeExpired, "STAMP_LIMIT" to LoyaltyProblem.LimitActive,
            "PRINTED_QR_OFF" to LoyaltyProblem.PrintedQrOff, "PROGRAM_PAUSED" to LoyaltyProblem.Paused,
            "DRINK_NOT_ELIGIBLE" to LoyaltyProblem.DrinkNotEligible, "INVALID_QR" to LoyaltyProblem.WrongQr,
            "SOMETHING_NEW" to LoyaltyProblem.Unavailable)
        for ((code, problem) in reasons) {
            val failure = failure(visits(refusal(code), HttpStatusCode.Conflict).confirm("r", SHOP, "latte", "token"))
            assertEquals(problem, failure.problem)
            assertFalse(failure.undecided)
        }
        assertEquals(LoyaltyProblem.TooManyRequests,
            failure(visits(refusal("RATE_LIMITED"), HttpStatusCode.TooManyRequests).scan("marks", null)).problem)
    }

    @Test fun aLostAnswerIsUndecided() = runTest {
        val lost = failure(visits("") { throw IOException("offline") }.confirm("r", SHOP, "latte", "token"))
        assertEquals(LoyaltyProblem.NoConnection, lost.problem)
        assertTrue(lost.undecided)
        assertTrue(failure(visits("{}", HttpStatusCode.BadGateway).confirm("r", SHOP, "latte", "token")).undecided)
        assertTrue(failure(visits("""{"isSuccess":true,"data":{}}""").confirm("r", SHOP, "latte", "token")).undecided)
    }

    @Test fun aReplacedAccountNeverGetsTheAnswer() = runTest {
        assertFailsWith<CancellationException> { visits(PREVIEW) { account = "other" to 2L }.scan("marks", null) }
        account = null
        assertFailsWith<CancellationException> { visits(PREVIEW) { fail("No request without an account") }.scan("marks", null) }
    }

    @Test fun phoneCodeLifetimesDoNotDependOnThePhoneClock() = runTest {
        val qr = work("""{"shopId":"$SHOP","shopName":"Marks","url":"https://coffeepeek.by/coffee-shops/marks?checkin=1&qr=secret",
            "refreshAtUtc":"2026-12-27T10:01:00Z","expiresAtUtc":"2026-12-27T10:01:30Z","serverTime":"2026-12-27T10:00:00Z"}""") {
            assertEquals("/api/loyalty/work/shops/$SHOP/qr", it.url.encodedPath)
        }.shopQr(SHOP).getOrThrow()
        assertEquals(60.seconds, qr.refreshIn)
        assertEquals(90.seconds, qr.validFor)
        assertFalse(qr.toString().contains("secret"))
    }

    @Test fun workShowsCafesInvitationsAndResults() = runTest {
        val shops = work("""[{"businessId":"b","pointId":"p","shopId":"$SHOP","role":"Owner","grantId":null,"accessRevision":1,"capabilities":[],"displayName":"Marks"},
            {"businessId":"b","pointId":"q","shopId":"s2","role":"Staff","grantId":"g","accessRevision":1,"capabilities":["scan"],"displayName":null}]""")
            .shops().getOrThrow()
        assertEquals(listOf(LoyaltyWorkRole.Owner, LoyaltyWorkRole.Barista), shops.map { it.role })
        val left = work("""[{"invitationId":"i2","shopId":"$SHOP","shopName":"Marks","expiresAtUtc":"2027-01-03T10:00:00Z"}]""") {
            assertEquals("/api/loyalty/work/invitations/i1/accept", it.url.encodedPath)
        }.answer("i1", accept = true).getOrThrow()
        assertEquals("i2", left.single().id)
        val visit = work("""[{"visitId":"v","result":"Stamp","drink":$DRINK,"stamps":4,"stampsNeeded":6,"benefitKind":"FreeDrink","discountPercent":null,"createdAtUtc":"2026-12-27T10:00:05.123456Z"}]""")
            .shownVisits(SHOP).getOrThrow().single()
        assertEquals(LoyaltyProgress(4, 6), visit.progress)
    }

    @Test fun aWithdrawnBaristaLosesTheQr() = runTest {
        assertEquals(LoyaltyProblem.NoAccess, failure(work("{}", HttpStatusCode.NotFound).shopQr(SHOP)).problem)
        assertEquals(LoyaltyProblem.InvitationUnavailable,
            failure(work(refusal("INVITATION_UNAVAILABLE"), HttpStatusCode.Conflict).answer("i", true)).problem)
    }

    private fun failure(result: Result<*>) = assertIs<LoyaltyFailure>(result.exceptionOrNull())
    private fun refusal(code: String) = """{"isSuccess":false,"message":"No","errorCode":"$code"}"""
    private fun visits(data: String, status: HttpStatusCode = HttpStatusCode.OK, check: (HttpRequestData) -> Unit = {}) =
        createLoyaltyVisitRepository(client(data, status, check)) { account }
    private fun work(data: String, status: HttpStatusCode = HttpStatusCode.OK, check: (HttpRequestData) -> Unit = {}) =
        createLoyaltyWorkRepository(client(data, status, check)) { account }

    private fun client(data: String, status: HttpStatusCode, check: (HttpRequestData) -> Unit) = HttpClient(MockEngine { request ->
        check(request)
        val body = if (status == HttpStatusCode.OK && "isSuccess" !in data) """{"isSuccess":true,"data":$data}""" else data
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
    }) { configureApiTransport("https://example.invalid") }

    private companion object {
        const val SHOP = "00000000-0000-0000-0000-000000000010"
        const val DRINK = """{"drinkId":"latte","slug":"latte","nameRu":"Латте","nameEn":""}"""
        const val PREVIEW = """{"shopId":"$SHOP","shopName":"Marks","programName":"Marks","status":"Ready","stamps":3,"stampsNeeded":6,
            "nextResult":"Stamp","benefitKind":"FreeDrink","discountPercent":null,"drinks":[$DRINK],"suggestedDrinkId":"latte",
            "visitToken":"token","visitTokenExpiresAtUtc":"2026-12-27T10:15:00Z","nextVisitAtUtc":null,"serverTime":"2026-12-27T10:00:00Z"}"""
        const val VISIT = """{"visitId":"v1","shopId":"$SHOP","shopName":"Marks","result":"Benefit","drink":$DRINK,"stamps":0,"stampsNeeded":6,
            "benefitReady":false,"benefitKind":"DrinkDiscount","discountPercent":50,"createdAtUtc":"2026-12-27T10:00:00Z","nextVisitAtUtc":"2026-12-27T13:00:00Z"}"""
    }
}
