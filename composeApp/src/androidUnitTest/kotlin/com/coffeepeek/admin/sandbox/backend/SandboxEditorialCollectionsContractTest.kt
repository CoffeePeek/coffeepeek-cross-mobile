package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.feature.discovery.data.repository.createEditorialCollectionsRepository
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailure
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailureKind
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionScope
import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.test.*

/** Exercises the production repository against the app's mock-only Sandbox transport. */
class SandboxEditorialCollectionsContractTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun repository(client: ApiClients) =
        createEditorialCollectionsRepository(client.plainClient, SandboxBackend.BASE_URL)

    private suspend fun saved(client: ApiClients) = client.client.get(SandboxSavedCollectionsBackend.ROOT) {
        header(SandboxSavedCollectionsBackend.OWNER, "sandbox")
    }.body<JsonObject>()

    @Test fun feedIncludesTheSelectedCityAndGlobalDocumentsInEditorialOrder() = runTest {
        withSandboxFixture(temporary) { _, client ->
            assertIs<MockEngine>(client.plainClient.engine)
            val page = repository(client).collections("minsk", "ru").getOrThrow()
            assertEquals(listOf("sandbox-filter", "sandbox-breakfast"), page.items.map { it.slug })
            assertEquals(listOf(EditorialCollectionScope.City, EditorialCollectionScope.Global), page.items.map { it.scope })
            assertEquals("За фильтром", page.items.first().title)
            assertEquals(2, page.items.first().visibleShopCount)
            assertNotNull(page.nextCursor)
            val response = client.plainClient.get(SandboxEditorialCollectionsBackend.ROOT)
            assertEquals("no-store", response.headers[HttpHeaders.CacheControl])
            assertNull(response.headers["X-CoffeePeek-Membership-Changed"])
        }
    }

    @Test fun globalCatalogDoesNotAcquireADeviceCityAndCityOnlyRequestsStayScoped() = runTest {
        withSandboxFixture(temporary) { _, client ->
            val repository = repository(client)
            val global = repository.collections(null, "ru", limit = 20).getOrThrow()
            assertEquals(listOf("sandbox-breakfast", "sandbox-routes"), global.items.map { it.slug })
            assertTrue(global.items.all { it.scope == EditorialCollectionScope.Global && it.cityId == null })
            assertEquals(global.items, repository.collections("brest", "ru", limit = 20).getOrThrow().items)
            val city = client.plainClient.get(SandboxEditorialCollectionsBackend.ROOT) {
                parameter("citySlug", "minsk")
                parameter("includeGlobal", false)
                parameter("limit", 20)
            }.body<JsonObject>().getValue("data").jsonObject.getValue("items").jsonArray
            assertEquals(2, city.size)
            assertTrue(repository.collections("unknown-city", "ru").isFailure)
        }
    }

    @Test fun opaqueCatalogCursorPreservesOrderAndRejectsAnotherFilterContext() = runTest {
        withSandboxFixture(temporary) { _, client ->
            val repository = repository(client)
            val first = repository.collections("minsk", "ru").getOrThrow()
            val cursor = assertNotNull(first.nextCursor)
            assertTrue(first.items.none { it.slug == cursor || it.id == cursor })
            val next = repository.collections("minsk", "ru", cursor).getOrThrow()
            assertEquals(listOf("sandbox-work", "sandbox-routes"), next.items.map { it.slug })
            assertNull(next.nextCursor)
            val wrongCity = repository.collections("brest", "ru", cursor).exceptionOrNull()
            assertEquals(EditorialCollectionFailureKind.InvalidCursor, assertIs<EditorialCollectionFailure>(wrongCity).kind)
            val wrongLocale = repository.collections("minsk", "be", cursor).exceptionOrNull()
            assertEquals(EditorialCollectionFailureKind.InvalidCursor, assertIs<EditorialCollectionFailure>(wrongLocale).kind)
        }
    }

    @Test fun detailAndItemPagesContainCurrentShopCardsAndEditorialNotes() = runTest {
        withSandboxFixture(temporary) { _, client ->
            val repository = repository(client)
            val detail = repository.detail("sandbox-filter", "ru", 1).getOrThrow()
            assertEquals(2, detail.summary.visibleShopCount)
            val cafe = detail.items.single()
            assertEquals("sandbox-cafe", cafe.shop.id)
            assertEquals(4.7, cafe.shop.rating)
            assertEquals(12, cafe.shop.checkInCount)
            assertEquals("Советуем попробовать фильтр", cafe.note)
            assertEquals(true, cafe.isOpen)
            assertFalse(cafe.shop.isFavorite)
            val next = repository.items("sandbox-filter", "ru", assertNotNull(detail.nextCursor)).getOrThrow()
            assertEquals("sandbox-lab", next.items.single().shop.id)
            assertNull(next.items.single().isOpen)
            assertNull(next.nextCursor)
        }
    }

    @Test fun belarusianDocumentsUseLocalizedTitlesNotesAndRussianFallback() = runTest {
        withSandboxFixture(temporary) { _, client ->
            val repository = repository(client)
            val detail = repository.detail("sandbox-filter", "be").getOrThrow()
            assertEquals("Па фільтр", detail.summary.title)
            assertEquals("Раім паспрабаваць фільтр", detail.items.first().note)
            val global = repository.collections(null, "be").getOrThrow()
            assertEquals(listOf("На сняданак", "Кофейные маршруты"), global.items.map { it.title })
        }
    }

    @Test fun publishingANewRevisionRejectsOldItemCursorsAndFreshReadsUseTheNewOrder() = runTest {
        withSandboxFixture(temporary) { backend, client ->
            val repository = repository(client)
            val old = repository.detail("sandbox-filter", "ru", 1).getOrThrow()
            backend.editorial = SandboxEditorialCollections.UpdatedRevision
            val failure = repository.items("sandbox-filter", "ru", assertNotNull(old.nextCursor)).exceptionOrNull()
            assertEquals(EditorialCollectionFailureKind.InvalidCursor, assertIs<EditorialCollectionFailure>(failure).kind)
            val current = repository.detail("sandbox-filter", "ru", 1).getOrThrow()
            assertNotEquals(old.summary.publishedRevisionId, current.summary.publishedRevisionId)
            assertEquals("sandbox-lab", current.items.single().shop.id)
            assertEquals("Обновлённый выбор редакции", current.items.single().note)
            val next = repository.items("sandbox-filter", "ru", assertNotNull(current.nextCursor)).getOrThrow()
            assertEquals("sandbox-cafe", next.items.single().shop.id)
        }
    }

    @Test fun hiddenAndEmptyStatesDoNotBecomePersonalListsAndResetRestoresFixtures() = runTest {
        withSandboxFixture(temporary) { backend, client ->
            val repository = repository(client)
            val lists = saved(client)
            val favorites = client.client.get("/api/v1/favorites").body<JsonObject>()
            backend.editorial = SandboxEditorialCollections.Hidden
            assertTrue(repository.collections("minsk", "ru", limit = 20).getOrThrow().items.none { it.slug == "sandbox-filter" })
            val unavailable = repository.detail("sandbox-filter", "ru").exceptionOrNull()
            assertEquals(EditorialCollectionFailureKind.Unavailable, assertIs<EditorialCollectionFailure>(unavailable).kind)
            backend.editorial = SandboxEditorialCollections.Empty
            assertTrue(repository.collections("minsk", "ru").getOrThrow().items.isEmpty())
            assertEquals(lists, saved(client))
            assertEquals(favorites, client.client.get("/api/v1/favorites").body<JsonObject>())
            backend.reset(populated = true)
            assertEquals(SandboxEditorialCollections.Seeded, backend.editorial)
            assertEquals("sandbox-filter", repository.collections("minsk", "ru").getOrThrow().items.first().slug)
        }
    }

    @Test fun publicCoversAndCardsUseExistingLocalPixelsAndWritesStayUnsupported() = runTest {
        withSandboxFixture(temporary) { backend, client ->
            val detail = repository(client).detail("sandbox-filter", "ru").getOrThrow()
            val cover = assertNotNull(detail.summary.coverUrl)
            assertEquals(SandboxBackend.BASE_URL + SandboxCity.photoUrl("drink-v60.jpg"), cover)
            assertContentEquals(byteArrayOf(1, 2, 3), client.imageClient.get(cover).body<ByteArray>())
            assertContentEquals(byteArrayOf(1, 2, 3), backend.photo(assertNotNull(detail.items.first().shop.photoUrl)))
            assertNull(backend.photo("https://example.org/media/sample"))
            assertEquals(HttpStatusCode.MethodNotAllowed, client.plainClient.post(SandboxEditorialCollectionsBackend.ROOT).status)
            backend.reset(populated = false)
            assertTrue(repository(client).collections(null, "ru").getOrThrow().items.isEmpty())
        }
    }

    @Test fun globalSandboxFailuresRemainFailuresAndNeverUseALiveTransport() = runTest {
        withSandboxFixture(temporary) { backend, client ->
            val repository = repository(client)
            backend.scenario = SandboxScenario.Offline
            assertTrue(repository.collections("minsk", "ru").isFailure)
            backend.scenario = SandboxScenario.ServerError
            assertTrue(repository.detail("sandbox-filter", "ru").isFailure)
            backend.scenario = SandboxScenario.Ready
            assertEquals(HttpStatusCode.Forbidden, client.plainClient.get("https://example.org/api/v1/editorial-collections").status)
        }
    }
}
