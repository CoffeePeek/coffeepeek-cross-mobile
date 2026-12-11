package com.coffeepeek.feature.roaster.data

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.roaster.data.repository.RoasterCatalogStore
import com.coffeepeek.feature.roaster.data.repository.createRoasterRepository
import com.coffeepeek.feature.roaster.domain.model.RoasterShelfBagImage
import com.coffeepeek.feature.roaster.domain.repository.RoasterCoffeeShelfChangedException
import com.coffeepeek.feature.roaster.domain.repository.RoasterRepository
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

private fun bagJson(id: String, image: String, weight: String = "250") =
    """{"id":"$id","slug":"coffee-$id","canonicalPath":"/coffees/coffee-$id","name":"Coffee $id","image":$image,
       "subtitle":"Эфиопия · Мытая","minPrice":32.0,"currency":"BYN","weightGrams":$weight}"""

private val shelfDetail = """{"isSuccess":true,"data":{"address":{"slug":"roast"},"name":"Roast","coffeeShelf":{
  "totalAvailableCount":42,"initialLimit":9,"pageSize":18,"hasMore":true,"updatedAtUtc":"2026-12-09T12:00:00Z","shelfVersion":"v1",
  "items":[${bagJson("a", """{"presentation":"cutout","cutoutUrl":"cut/a.webp","fallbackUrl":"https://m/a.jpg","aspectRatio":0.72}""")},
           ${bagJson("b", """{"presentation":"card","cutoutUrl":null,"fallbackUrl":null}""", weight = "null")},
           ${bagJson("", """{"presentation":"card","fallbackUrl":"https://m/x.jpg"}""")},
           ${bagJson("c", """{"presentation":"cutout","cutoutUrl":null,"fallbackUrl":"https://m/c.jpg"}""")}],
  "previewItems":[${bagJson("d", """{"presentation":"card","fallbackUrl":"https://m/d.jpg"}""")}]}}}"""

private val shelfPage = """{"isSuccess":true,"data":{"items":[${bagJson("e", """{"presentation":"card","fallbackUrl":"https://m/e.jpg"}""")}],
  "previewItems":[],"totalAvailableCount":10,"offset":9,"limit":18,"hasMore":false,"shelfVersion":"v1","updatedAtUtc":null}}"""

class RoasterCoffeeShelfTest {
    @Test fun detailMapsTheShelfCutoutsCardsAndFileUrls() = runTest {
        withRepository(MockEngine { respond(shelfDetail, headers = jsonHeaders) }) { repository ->
            val shelf = repository.getRoaster("roast").getOrThrow().coffeeShelf!!
            assertEquals(Triple(42, true, "v1"), Triple(shelf.totalAvailableCount, shelf.hasMore, shelf.shelfVersion))
            assertEquals(listOf("a", "b", "c"), shelf.items.map { it.id }) // a bag without an id cannot be opened
            assertEquals(4, shelf.nextOffset) // the server offset still counts it; preview bags never count
            assertEquals(RoasterShelfBagImage.Cutout("https://files.example/api/file/cut/a.webp", "https://m/a.jpg", .72f), shelf.items[0].image)
            assertEquals(RoasterShelfBagImage.Card(null), shelf.items[1].image)
            assertEquals(RoasterShelfBagImage.Card("https://m/c.jpg"), shelf.items[2].image) // cutout without a URL shows the photo
            assertEquals(listOf(250, null, 250), shelf.items.map { it.weightGrams })
            assertEquals(Triple("coffee-a", 32.0, "BYN"), Triple(shelf.items[0].slug, shelf.items[0].minPrice, shelf.items[0].currency))
            assertEquals(listOf("d"), shelf.previewItems.map { it.id })
        }
    }

    @Test fun anOlderBackendWithoutAShelfHasNoShelf() = runTest {
        val body = """{"isSuccess":true,"data":{"address":{"slug":"roast"},"name":"Roast"}}"""
        withRepository(MockEngine { respond(body, headers = jsonHeaders) }) { repository ->
            assertNull(repository.getRoaster("roast").getOrThrow().coffeeShelf)
        }
    }

    @Test fun nextPageSendsOffsetLimitAndVersionAndContinuesFromTheServerOffset() = runTest {
        val seen = mutableListOf<Url>()
        withRepository(MockEngine { request -> seen += request.url; respond(shelfPage, headers = jsonHeaders) }) { repository ->
            val page = repository.getRoasterCoffeeShelfPage("with space", 9, 18, "v 1").getOrThrow()
            assertEquals(listOf("e"), page.items.map { it.id })
            assertEquals(10, page.nextOffset)
            assertFalse(page.hasMore)
        }
        val url = seen.single()
        assertEquals("/api/roasters/with%20space/coffees", url.encodedPath)
        assertEquals(listOf("9", "18", "v 1"), listOf("offset", "limit", "shelfVersion").map { url.parameters[it] })
    }

    @Test fun conflictMeansTheShelfChangedOtherErrorsAreOrdinaryFailures() = runTest {
        val error = """{"isSuccess":false,"message":"changed","errorCode":"coffee_shelf_changed"}"""
        withRepository(MockEngine { respond(error, HttpStatusCode.Conflict, jsonHeaders) }) { repository ->
            assertIs<RoasterCoffeeShelfChangedException>(repository.getRoasterCoffeeShelfPage("roast", 9, 18, "old").exceptionOrNull())
        }
        withRepository(MockEngine { respond("""{"isSuccess":false,"message":"no version"}""", HttpStatusCode.BadRequest, jsonHeaders) }) { repository ->
            val failure = repository.getRoasterCoffeeShelfPage("roast", 9, 18, "v1").exceptionOrNull()
            assertTrue(failure != null && failure !is RoasterCoffeeShelfChangedException)
        }
        withRepository(MockEngine { respond("busy", HttpStatusCode.ServiceUnavailable) }) { repository ->
            assertTrue(repository.getRoasterCoffeeShelfPage("roast", 9, 18, "v1").isFailure)
            assertTrue(repository.getRoasterCoffeeShelfPage("roast", 9, 18, " ").isFailure) // never sent without a version
        }
    }

    private suspend fun withRepository(engine: MockEngine, block: suspend (RoasterRepository) -> Unit) {
        val store = object : RoasterCatalogStore {
            override suspend fun read(): String? = null
            override suspend fun write(value: String) = Unit
        }
        val client = HttpClientFactory(engine).api("https://example.invalid")
        try { block(createRoasterRepository(client, "https://files.example", store) { 1_000 }) } finally { client.close(); engine.close() }
    }
}
