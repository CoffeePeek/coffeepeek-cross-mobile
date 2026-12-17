package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.api.ShopProgram
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoyaltyCompositionTest {
    @Test
    fun guestReadIsAnonymousAndNotCached() = runTest {
        var calls = 0
        client { calls++ }.use { http ->
            val entry = assembleLoyalty(http) { 0L }
            repeat(2) {
                val result = entry.programByShop("test-shop").getOrThrow()
                assertEquals(ShopProgram(PROGRAM_ID, "Test", false, 6, SHOP_ID), result)
            }
        }
        assertEquals(2, calls)
    }

    @Test
    fun campaignOnlyShopDoesNotInheritAnotherPointsRule() = runTest {
        client(payload("Paused", "campaign-shop")).use { http ->
            val entry = assembleLoyalty(http) { 0L }
            val result = entry.programByShop("test-shop").getOrThrow()
            assertEquals(ShopProgram(PROGRAM_ID, "Test", true, null, OTHER_SHOP_ID), result)
        }
    }

    @Test
    fun onlyNotFoundMapsToAbsence() = runTest {
        client("{}", HttpStatusCode.NotFound).use {
            assertNull(assembleLoyalty(it) { 0L }.programByShop("test-shop").getOrThrow())
        }
        client("{}", HttpStatusCode.ServiceUnavailable).use {
            assertTrue(assembleLoyalty(it) { 0L }.programByShop("test-shop").isFailure)
        }
        for (invalid in listOf("{}", payload("Draft"), payload().replace("test-shop", "wrong"))) {
            client(invalid).use {
                assertTrue(assembleLoyalty(it) { 0L }.programByShop("test-shop").isFailure)
            }
        }
    }

    @Test
    fun invalidSlugNeverReachesTransport() = runTest {
        var calls = 0
        client { calls++ }.use {
            val entry = assembleLoyalty(it) { 0L }
            for (slug in listOf("", "a".repeat(101), "../wallet", "?id=1")) {
                assertTrue(entry.programByShop(slug).isFailure)
            }
        }
        assertEquals(0, calls)
    }

    @Test
    fun accountSwitchDropsStaleResponses() = runTest {
        var generation = 0L
        client { generation++ }.use {
            val entry = assembleLoyalty(it) { generation }
            assertFailsWith<CancellationException> { entry.programByShop("test-shop") }
        }
    }

    @Test
    fun cancellationIsNotReturnedAsFailure() = runTest {
        client { throw CancellationException("cancel") }.use {
            val entry = assembleLoyalty(it) { 0L }
            assertFailsWith<CancellationException> { entry.programByShop("test-shop") }
        }
    }

    private fun client(
        body: String = payload(),
        status: HttpStatusCode = HttpStatusCode.OK,
        onRequest: () -> Unit = {},
    ) = HttpClient(MockEngine { request ->
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("https://example.invalid/api/loyalty/programs/by-shop/test-shop", request.url.toString())
        assertNull(request.headers[HttpHeaders.Authorization])
        assertNull(request.headers[HttpHeaders.Cookie])
        onRequest()
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
    }) {
        configureApiTransport("https://example.invalid")
    }
}

private const val PROGRAM_ID = "00000000-0000-0000-0000-000000000001"
private const val SHOP_ID = "00000000-0000-0000-0000-000000000010"
private const val OTHER_SHOP_ID = "00000000-0000-0000-0000-000000000011"

private fun payload(status: String = "Active", stampSlug: String = "test-shop"): String = """
    {"isSuccess":true,"data":{
      "programId":"$PROGRAM_ID","name":"Test","status":"$status",
      "rule":{"threshold":6,"pointIds":["00000000-0000-0000-0000-000000000002"]},
      "points":[
        {"pointId":"00000000-0000-0000-0000-000000000002","shopId":"$SHOP_ID","slug":"$stampSlug"},
        {"pointId":"00000000-0000-0000-0000-000000000003","shopId":"$OTHER_SHOP_ID","slug":"${if (stampSlug == "test-shop") "other" else "test-shop"}"}
      ],
      "campaigns":[{"pointIds":["00000000-0000-0000-0000-000000000003"]}]
    }}
""".trimIndent()
