package com.coffeepeek.feature.contributions.data

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.contributions.data.repository.createContributionsRepository
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChangeShopNavigationTest {
    private var scope: Pair<String, Long>? = "owner" to 1L
    private var route = """{"slug":"shop-one"}"""
    private var detail = """ "submittedByUserId":"owner","shopId":"current-internal-id" """
    private var afterResponse: () -> Unit = {}
    private val paths = mutableListOf<String>()

    private fun request(id: String, address: String) =
        """{"id":"$id","section":"Photos","status":"Approved","createdAtUtc":"2026-11-22T19:25:00Z",$address}"""

    private val client = HttpClientFactory(MockEngine {
        paths += it.url.encodedPath
        val id = it.url.encodedPath.substringAfterLast('/')
        val data = if (id == "mine") {
            val first = request("first", """"shop":$route""")
            val second = request("second", """"shop":{"slug":"shop-two"}""")
            """{"items":[$first,$second],"totalItems":2,"totalPages":1,"currentPage":1}"""
        } else request(id, detail)
        afterResponse()
        respond("""{"isSuccess":true,"data":$data}""", headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
    }).api("https://api.example")
    private val repo = createContributionsRepository(client, client, accountScope = { scope }) { 0 }

    @AfterTest fun close() { client.close() }

    @Test fun ownPhotoEditUsesOnlyItsListAddressAndKeepsItOnReturn() = runBlocking {
        repo.changes(null, 1, 20).getOrThrow()
        assertEquals("shop-one", repo.change("first").getOrThrow().shopSlug)
        assertEquals("shop-two", repo.change("second").getOrThrow().shopSlug)
        assertEquals("shop-one", repo.change("first").getOrThrow().shopSlug)
        assertEquals(listOf("mine", "first", "second", "first"), paths.map { it.substringAfterLast('/') })
        assertTrue(repo.change("unknown").getOrThrow().shopSlug.isEmpty())
    }

    @Test fun publicDetailWinsAndUnavailableOrInternalAddressesDoNotNavigate() = runBlocking {
        repo.changes(null, 1, 20).getOrThrow()
        detail = """"shop":{"slug":"updated"}"""
        assertEquals("updated", repo.change("first").getOrThrow().shopSlug)
        detail = """"submittedByUserId":"owner","shop":null"""
        assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
        for (shop in listOf("null", """{"slug":"../other"}""", """{"slug":"be7fa000-a123-46ca-91b5-75a0a6ed00f1"}""")) {
            detail = """"shop":$shop"""
            assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
        }
    }

    @Test fun refreshRemovesThePreviousRouteWhenTheShopDisappears() = runBlocking {
        repo.changes(null, 1, 20).getOrThrow()
        route = "null"
        repo.changes(null, 1, 20).getOrThrow()
        assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
    }

    @Test fun differentSubmitterLoginOrAccountCannotRecoverAnOldRoute() = runBlocking {
        repo.changes(null, 1, 20).getOrThrow()
        detail = """"submittedByUserId":"other""""
        assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
        scope = "other" to 2L
        assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
        scope = "owner" to 3L
        detail = """"submittedByUserId":"owner""""
        assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
    }

    @Test fun lateAccountResponsesAreNotRememberedOrUsed() = runBlocking {
        afterResponse = { scope = "owner" to 2L }
        repo.changes(null, 1, 20).getOrThrow()
        assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
        repo.changes(null, 1, 20).getOrThrow()
        afterResponse = { scope = null }
        assertTrue(repo.change("first").getOrThrow().shopSlug.isEmpty())
    }
}
