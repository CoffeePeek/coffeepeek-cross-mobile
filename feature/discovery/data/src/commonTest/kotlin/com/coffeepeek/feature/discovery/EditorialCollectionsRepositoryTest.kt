package com.coffeepeek.feature.discovery

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.discovery.data.repository.createEditorialCollectionsRepository
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailure
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailureKind
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionScope
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorialCollectionsRepositoryTest {
    private val requests = mutableListOf<HttpRequestData>()
    private val clients = mutableListOf<HttpClient>()
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private var reply: (HttpRequestData) -> Pair<HttpStatusCode, String> = { ok("""{"items":[]}""") }

    @AfterTest fun closeClients() {
        clients.forEach(HttpClient::close)
    }

    private fun repository(baseUrl: String = "https://api.example"): EditorialCollectionsRepository {
        val client = HttpClientFactory(MockEngine { request ->
            requests += request
            val (status, body) = reply(request)
            respond(body, status, json)
        }).api(baseUrl).also(clients::add)
        return createEditorialCollectionsRepository(client, baseUrl)
    }

    private fun ok(data: String) = HttpStatusCode.OK to """{"isSuccess":true,"data":$data}"""

    private fun summary(slug: String = "filter", extra: String = "") = """
        {"id":"collection-$slug","slug":"$slug","canonicalPath":"/picks/$slug",
         "title":"$slug","publishedRevisionId":"published-$slug"$extra}
    """.trimIndent()

    private fun place(slug: String = "cafe", extra: String = "") = """
        {"shopId":"internal-$slug","address":{"slug":"$slug","canonicalPath":"/coffee-shops/$slug","revision":1},
         "name":"$slug"$extra}
    """.trimIndent()

    private fun detail(extra: String) = summary(extra = ",\"items\":[$extra]")

    @Test fun feedIncludesSelectedCityGlobalAndLocaleWithOneUncachedPublicGet() = runBlocking {
        reply = { ok("""{"items":[${summary()}],"nextCursor":"cursor +/= opaque"}""") }
        val page = repository().collections("minsk", "be").getOrThrow()
        val request = requests.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("/api/v1/editorial-collections", request.url.encodedPath)
        assertEquals("minsk", request.url.parameters["citySlug"])
        assertEquals("true", request.url.parameters["includeGlobal"])
        assertEquals("be", request.url.parameters["locale"])
        assertEquals("2", request.url.parameters["limit"])
        assertNull(request.url.parameters["cursor"])
        assertNull(request.headers[HttpHeaders.Authorization])
        assertTrue(request.headers[HttpHeaders.CacheControl].orEmpty().contains("no-store"))
        assertEquals("cursor +/= opaque", page.nextCursor)
    }

    @Test fun noCityRequestsOnlyGlobalScopeWithoutGeolocationOrPersonalFilters() = runBlocking {
        repository().collections(null, "ru").getOrThrow()
        val query = requests.single().url.parameters
        assertEquals(setOf("locale", "limit", "includeGlobal"), query.names())
        assertNull(query["citySlug"])
        assertNull(query["origin"])
        assertNull(query["favoritesOnly"])
    }

    @Test fun catalogForwardsOpaqueCursorAndPreservesServerOrder() = runBlocking {
        reply = { ok("""{"items":[${summary("second")},${summary("first")}],"nextCursor":"next-page"}""") }
        val page = repository().collections("brest", "ru", "opaque +/=: cursor", 20).getOrThrow()
        assertEquals("opaque +/=: cursor", requests.single().url.parameters["cursor"])
        assertEquals("20", requests.single().url.parameters["limit"])
        assertEquals(listOf("second", "first"), page.items.map { it.slug })
        assertEquals("next-page", page.nextCursor)
    }

    @Test fun detailMapsCurrentCardsAndNullableOpeningWithoutAdditionalRequests() = runBlocking {
        val metadata = """, "rating":4.7,"checkInCount":12,"streetAddress":"Street 1","cityName":"Minsk","note":"Filter here" """
        reply = { ok(detail(place(extra = metadata))) }
        val value = repository().detail("filter", "ru").getOrThrow()
        val item = value.items.single()
        assertEquals("cafe", item.shop.id)
        assertEquals(4.7, item.shop.rating)
        assertEquals(12, item.shop.checkInCount)
        assertEquals("Street 1", item.shop.address)
        assertEquals("Minsk", item.cityName)
        assertEquals("Filter here", item.note)
        assertNull(item.isOpen)
        assertFalse(item.shop.isFavorite)
        assertEquals("/api/v1/editorial-collections/filter", requests.single().url.encodedPath)
    }

    @Test fun explicitClosedAndOpenRemainDifferentFromUnknownStatus() = runBlocking {
        reply = { ok(detail(listOf(place("unknown"), place("closed", ",\"isOpen\":false"), place("open", ",\"isOpen\":true")).joinToString())) }
        val items = repository().detail("filter", "ru").getOrThrow().items
        assertEquals(listOf(null, false, true), items.map { it.isOpen })
        assertEquals(listOf(false, false, true), items.map { it.shop.isOpen })
    }

    @Test fun relativeCoverUsesApiOriginAndSourceIsNotExposedByPublicModel() = runBlocking {
        val cover = """, "scope":"City","cityId":"city-id","cityName":"Minsk",
            "cover":{"url":"/api/v1/editorial-collections/filter/cover/photo?variant=card","thumbnailUrl":"/thumb.jpg","sourceUrl":"/private-source"}"""
        reply = { ok("""{"items":[${summary(extra = cover)}]}""") }
        val item = repository("https://api.example/base").collections("minsk", "ru").getOrThrow().items.single()
        assertEquals(EditorialCollectionScope.City, item.scope)
        assertEquals("Minsk", item.cityName)
        assertEquals("https://api.example/api/v1/editorial-collections/filter/cover/photo?variant=card", item.coverUrl)
        assertEquals("https://api.example/thumb.jpg", item.thumbnailUrl)
    }

    @Test fun invalidPhotoVariantFallsBackToSafeFullSizePhoto() = runBlocking {
        val photo = """, "coverPhoto":{"urls":{"card":"javascript:bad()"},"fullUrl":"https://images.example/full.jpg"}"""
        reply = { ok(detail(place(extra = photo))) }
        assertEquals("https://images.example/full.jpg", repository().detail("filter", "ru").getOrThrow().items.single().shop.photoUrl)
    }

    @Test fun credentialAndProtocolRelativeImageUrlsAreRejected() = runBlocking {
        val cover = """, "cover":{"url":"https://name:secret@images.example/card.jpg","thumbnailUrl":"//images.example/thumbnail.jpg"}"""
        reply = { ok("""{"items":[${summary(extra = cover)}]}""") }
        val item = repository().collections(null, "ru").getOrThrow().items.single()
        assertNull(item.coverUrl)
        assertNull(item.thumbnailUrl)
    }

    @Test fun unrootedAndMalformedAbsoluteImagePathsNeverBecomeLocalhostRequests() = runBlocking {
        for (value in listOf("media/photo.jpg", "https:/missing-host.jpg", "https://", "http://?photo")) {
            val cover = """, "cover":{"url":"$value","thumbnailUrl":"$value"}"""
            reply = { ok("""{"items":[${summary(extra = cover)}]}""") }
            val item = repository().collections(null, "ru").getOrThrow().items.single()
            assertNull(item.coverUrl)
            assertNull(item.thumbnailUrl)
        }
    }

    @Test fun itemPageForwardsLocaleAndCursorWithoutSortingOrEnrichment() = runBlocking {
        reply = { ok("""{"items":[${place("second")},${place("first")}],"nextCursor":"after"}""") }
        val page = repository().items("filter", "be", "opaque +/=: cursor", 10).getOrThrow()
        val request = requests.single()
        assertEquals("/api/v1/editorial-collections/filter/items", request.url.encodedPath)
        assertEquals("be", request.url.parameters["locale"])
        assertEquals("opaque +/=: cursor", request.url.parameters["cursor"])
        assertEquals("10", request.url.parameters["limit"])
        assertEquals(listOf("second", "first"), page.items.map { it.shop.id })
        assertEquals("after", page.nextCursor)
    }

    @Test fun missingOrHiddenDetailIsUnavailable() = runBlocking {
        reply = { HttpStatusCode.NotFound to """{"isSuccess":false,"message":"Not found"}""" }
        val failure = repository().detail("filter", "ru").exceptionOrNull() as EditorialCollectionFailure
        assertEquals(EditorialCollectionFailureKind.Unavailable, failure.kind)
    }

    @Test fun invalidCursorHasOwnFailureKindSoTheOwnerCanReloadTheNewRevision() = runBlocking {
        reply = { HttpStatusCode.BadRequest to """{"isSuccess":false,"errorCode":"INVALID_CURSOR"}""" }
        val failure = repository().items("filter", "ru", "old-revision").exceptionOrNull() as EditorialCollectionFailure
        assertEquals(EditorialCollectionFailureKind.InvalidCursor, failure.kind)
    }

    @Test fun anInvalidEnvelopeOrHttpFailureIsNeverAConfirmedEmptyResult() = runBlocking {
        reply = { HttpStatusCode.OK to """{"isSuccess":false,"data":{"items":[]}}""" }
        assertTrue(repository().collections(null, "ru").isFailure)
        reply = { HttpStatusCode.ServiceUnavailable to "temporarily unavailable" }
        assertTrue(repository().collections(null, "ru").isFailure)
        reply = { HttpStatusCode.OK to """{"isSuccess":true,"data":null}""" }
        assertTrue(repository().collections(null, "ru").isFailure)
    }

    @Test fun cancellationEscapesEveryRepositoryBoundary(): Unit = runBlocking {
        reply = { throw CancellationException("cancelled") }
        val repository = repository()
        assertFailsWith<CancellationException> { repository.collections("minsk", "ru") }
        assertFailsWith<CancellationException> { repository.detail("filter", "ru") }
        assertFailsWith<CancellationException> { repository.items("filter", "ru", "cursor") }
    }

    @Test fun malformedCollectionIdentityIsRejectedBeforeNetworkAndMismatchedResponsesFail() = runBlocking {
        val repository = repository()
        assertTrue(repository.detail("../admin", "ru").isFailure)
        assertTrue(repository.collections("city?token=secret", "ru").isFailure)
        assertTrue(repository.detail("filter", "ru", 0).isFailure)
        assertTrue(repository.detail("filter", "en").isFailure)
        assertTrue(requests.isEmpty())
        reply = { ok(summary("other")) }
        assertTrue(repository.detail("filter", "ru").isFailure)
    }

    @Test fun missingVariantFallsBackToFullPhotoAndInvalidRatingsAreNotDisplayed(): Unit = runBlocking {
        val image = """, "rating":7,"checkInCount":-1,"coverPhoto":{"fullUrl":"/media/fallback.jpg"}"""
        reply = { ok(detail(place(extra = image))) }
        val item = repository().detail("filter", "ru").getOrThrow().items.single().shop
        assertEquals("https://api.example/media/fallback.jpg", item.photoUrl)
        assertNull(item.rating)
        assertEquals(0, item.checkInCount)
        assertNotNull(item.id)
    }
}
