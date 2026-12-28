package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.data.createLoyaltyVisitRepository
import com.coffeepeek.feature.loyalty.data.createLoyaltyWorkRepository
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitResult
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitStatus
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkRole
import com.coffeepeek.feature.loyalty.domain.loyaltyFailure
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The loyalty fixture, read through the feature's own client. */
class SandboxLoyaltyBackendTest {
    private var now = Instant.parse("2027-01-10T09:00:00Z")
    private val backend = SandboxLoyaltyBackend { now }
    private val client = HttpClient(MockEngine { request ->
        val body = request.body.toByteArray().decodeToString()
        val input = if (body.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(body).jsonObject
        val (status, answer) = checkNotNull(backend.handle(request.url.encodedPath.lowercase(), request.method, input))
        respond(answer.toString(), status, headersOf(HttpHeaders.ContentType, "application/json"))
    }) { configureApiTransport("https://sandbox.invalid") }
    private val visits = createLoyaltyVisitRepository(client) { "guest" to 0L }
    private val work = createLoyaltyWorkRepository(client) { "guest" to 0L }

    @Test fun stampThenGiftThenANewRound() = runTest {
        val first = checkNotNull(visits.scan(SandboxLoyaltyBackend.CAFE, SandboxLoyaltyBackend.PHONE).getOrThrow())
        assertEquals(5, first.progress.stamps)
        assertEquals(7, first.progress.roundSize)
        val stamp = visits.confirm("one", first.shopId, "flat-white", checkNotNull(first.visitToken)).getOrThrow()
        assertEquals(LoyaltyVisitResult.Stamp to true, stamp.result to stamp.benefitReady)
        assertEquals(stamp, visits.confirm("one", first.shopId, "flat-white", "sandbox-visit").getOrThrow())
        assertEquals(LoyaltyVisitStatus.LimitActive, visits.scan(SandboxLoyaltyBackend.CAFE, "phone").getOrThrow()?.status)
        assertEquals(LoyaltyProblem.LimitActive,
            visits.confirm("two", first.shopId, "filter", "sandbox-visit").exceptionOrNull()?.loyaltyFailure()?.problem)
        now = now.plusSeconds(61)
        val gift = visits.confirm("three", first.shopId, "filter", "sandbox-visit").getOrThrow()
        assertEquals(LoyaltyVisitResult.Benefit to 0, gift.result to gift.progress.stamps)
    }

    @Test fun codeDecidesWhatTheGuestSees() = runTest {
        assertEquals(LoyaltyVisitStatus.ScanRequired, visits.scan(SandboxLoyaltyBackend.CAFE, null).getOrThrow()?.status)
        assertEquals(LoyaltyVisitStatus.CodeExpired,
            visits.scan(SandboxLoyaltyBackend.CAFE, SandboxLoyaltyBackend.EXPIRED).getOrThrow()?.status)
        assertNull(visits.scan("sandbox-lab", null).getOrThrow())
    }

    @Test fun acceptedInvitationOpensTheSecondCafe() = runTest {
        assertEquals(listOf(LoyaltyWorkRole.Owner), work.shops().getOrThrow().map { it.role })
        val invitation = work.invitations().getOrThrow().single()
        assertEquals(emptyList(), work.answer(invitation.id, accept = true).getOrThrow())
        assertEquals(listOf(LoyaltyWorkRole.Owner, LoyaltyWorkRole.Barista), work.shops().getOrThrow().map { it.role })
        assertEquals(LoyaltyProblem.InvitationUnavailable,
            work.answer(invitation.id, accept = true).exceptionOrNull()?.loyaltyFailure()?.problem)
    }

    @Test fun guestsAppearAfterTheQrIsShown() = runTest {
        val shop = work.shops().getOrThrow().single().shopId
        assertEquals(emptyList(), work.shownVisits(shop).getOrThrow())
        assertEquals(60, work.shopQr(shop).getOrThrow().refreshIn.inWholeSeconds)
        now = now.plusSeconds(25)
        assertEquals(listOf(LoyaltyVisitResult.Benefit, LoyaltyVisitResult.Stamp), work.shownVisits(shop).getOrThrow().map { it.result })
    }
}
