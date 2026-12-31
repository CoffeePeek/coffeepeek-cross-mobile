package com.coffeepeek.feature.favorites.data.repository

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.favorites.domain.model.WantToTryShop
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WantToTryListTest {
    private val requests = mutableListOf<String>()
    private val planned = mutableListOf("one", "two")
    private var status = HttpStatusCode.OK
    private val client = HttpClientFactory(MockEngine { request ->
        requests += "${request.method.value} ${request.url.encodedPath}"
        val slug = request.url.encodedPath.substringAfterLast('/')
        when (request.method) {
            HttpMethod.Put -> { planned.add(0, slug); respond("", HttpStatusCode.NoContent) }
            HttpMethod.Delete -> { planned -= slug; respond("", HttpStatusCode.NoContent) }
            else -> respond(rows(), status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
    }).api("https://api.example")

    private fun rows() = planned.joinToString(",", """{"isSuccess":true,"data":[""", "]}") {
        """{"kind":"coffee_shop","createdAtUtc":"2026-12-31T10:00:00Z","name":"Shop $it","coverPhoto":null,""" +
            """"address":{"slug":"$it","canonicalPath":"/coffee-shops/$it","revision":1,"isAlias":false}}"""
    }

    @Test fun readsNewestFirstAndWritesBySlugAloneWithoutTouchingFavorites() = runBlocking {
        val list = createWantToTryList(client, FavoriteSessions())
        assertEquals(listOf("one", "two"), list.observe().first().getOrThrow().map { it.slug })
        list.set(WantToTryShop("three", "Shop three"), wanted = true).getOrThrow()
        assertEquals(listOf("three", "one", "two"), list.observe().first().getOrThrow().map { it.slug })
        list.set(WantToTryShop("one"), wanted = false).getOrThrow()
        assertEquals(listOf("three", "two"), list.observe().first().getOrThrow().map { it.slug })
        assertEquals(listOf("GET /api/v1/want-to-try", "PUT /api/v1/want-to-try/three", "DELETE /api/v1/want-to-try/one"), requests)
        client.close()
    }

    @Test fun refreshDropsTheShopTheServerRemovedAfterACheckIn() = runBlocking {
        val list = createWantToTryList(client, FavoriteSessions())
        list.set(WantToTryShop("three", "Shop three"), wanted = true).getOrThrow()
        planned -= "three"
        list.refresh().getOrThrow()
        assertEquals(listOf("one", "two"), list.observe().first().getOrThrow().map { it.slug })
        assertEquals(setOf("one", "two"), list.observeSlugs().first { it.getOrThrow().isNotEmpty() }.getOrThrow())
        client.close()
    }

    @Test fun aVisitedShopLeavesAtOnceWithoutARequest() = runBlocking {
        val list = createWantToTryList(client, FavoriteSessions())
        list.refresh().getOrThrow()
        requests.clear()
        list.markVisited("one")
        assertEquals(listOf("two"), list.observe().first().getOrThrow().map { it.slug })
        assertTrue(requests.isEmpty())
        client.close()
    }

    @Test fun aServerWithoutTheListIsAFailureAndNotAnEmptyPlan() = runBlocking {
        status = HttpStatusCode.NotFound
        val list = createWantToTryList(client, FavoriteSessions())
        assertTrue(list.observe().first().isFailure)
        client.close()
    }
}
