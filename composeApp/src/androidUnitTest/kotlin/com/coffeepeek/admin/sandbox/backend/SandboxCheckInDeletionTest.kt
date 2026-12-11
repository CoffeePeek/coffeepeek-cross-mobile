package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.feature.checkinhistory.data.repository.createCheckInHistoryRepository
import com.coffeepeek.feature.community.data.repository.createCommunityRepository
import com.coffeepeek.feature.community.domain.model.CommunityFailure
import com.coffeepeek.feature.community.domain.model.FailureKind
import com.coffeepeek.feature.homecheckin.data.repository.createHomePreparationRepository
import com.coffeepeek.feature.homecheckin.domain.model.HomePreparationDateRange
import com.coffeepeek.feature.homecheckin.domain.model.HomePreparationFailure
import com.coffeepeek.feature.homecheckin.domain.model.HomePreparationInput
import com.coffeepeek.feature.homecheckin.domain.model.HomePreparationIssue
import com.coffeepeek.feature.shop.data.repository.createShopDetailsRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Executes the shared delete contract against the in-memory server used by manual Sandbox review. */
class SandboxCheckInDeletionTest {
    @get:Rule val temporary = TemporaryFolder()
    private val range = HomePreparationDateRange("2026-10-18", "2026-10-18")

    private fun posts(client: HttpClient) = createCommunityRepository(client, SandboxBackend.BASE_URL)
    private fun history(client: HttpClient) = createCheckInHistoryRepository(client, SandboxBackend.BASE_URL)

    @Test fun ownShopDeletionRemovesFeedHistoryDetailAndShopVisits() = runTest {
        withSandboxFixture(temporary) { _, clients ->
            val posts = posts(clients.client)
            val history = history(clients.client)
            val id = history.page(1, 20).getOrThrow().items.single().id
            assertTrue(posts.feed(20).getOrThrow().entries.any { it.post.id == id })
            posts.delete(id).getOrThrow()
            assertTrue(history.page(1, 20).getOrThrow().items.isEmpty())
            assertTrue(posts.feed(20).getOrThrow().entries.none { it.post.id == id })
            val shop = createShopDetailsRepository(clients.client, SandboxBackend.BASE_URL) { 0 }
                .getDetails("sandbox-cafe").getOrThrow()
            assertTrue(shop.userCheckIns.isEmpty())
            assertTrue(shop.checkIns.none { it.id == id })
            assertEquals(FailureKind.NotFound, assertIs<CommunityFailure>(posts.postById(id).exceptionOrNull()).kind)
            assertEquals(FailureKind.NotFound, assertIs<CommunityFailure>(posts.delete(id).exceptionOrNull()).kind)
        }
    }

    @Test fun genericHomeDeletionRemovesTheSameRecordFromPendingFeedHistoryCalendarAndDetail() = runTest {
        withSandboxFixture(temporary) { _, clients ->
            val home = createHomePreparationRepository(clients.client, clients.uploadClient, SandboxBackend.BASE_URL)
            val id = home.create(HomePreparationInput("2026-10-18T10:00:00Z", customBeanName = "Sandbox Bean",
                text = "Delete this local home check-in")).getOrThrow().id
            assertTrue(id in pendingFeedIds(clients.client))
            assertEquals(3, home.calendar(range).getOrThrow().single().brewCount)
            posts(clients.client).delete(id).getOrThrow()
            assertTrue(id !in pendingFeedIds(clients.client))
            assertEquals(2, home.calendar(range).getOrThrow().single().brewCount)
            assertTrue(home.page(1, 20, null).getOrThrow().items.none { it.id == id })
            assertEquals(HomePreparationIssue.NotFound, assertIs<HomePreparationFailure>(home.detail(id).exceptionOrNull()).issue)
            assertEquals(FailureKind.NotFound, assertIs<CommunityFailure>(posts(clients.client).postById(id).exceptionOrNull()).kind)
        }
    }

    @Test fun foreignGeneratedAndMissingCheckInsReturnNotFoundAndRemainIntact() = runTest {
        withSandboxFixture(temporary) { backend, clients ->
            backend.feed = SandboxFeed.Paged
            val posts = posts(clients.client)
            val before = posts.feed(100).getOrThrow().entries.map { it.post.id }
            for (id in listOf(SandboxApplicationBackend.FRIEND_VISIT_ID, "sandbox-feed-1", "missing")) {
                assertEquals(FailureKind.NotFound, assertIs<CommunityFailure>(posts.delete(id).exceptionOrNull()).kind)
            }
            assertEquals(before, posts.feed(100).getOrThrow().entries.map { it.post.id })
            assertEquals(SandboxApplicationBackend.FRIEND_VISIT_ID, posts.postById(SandboxApplicationBackend.FRIEND_VISIT_ID).getOrThrow().id)
            assertEquals("sandbox-feed-1", posts.postById("sandbox-feed-1").getOrThrow().id)
        }
    }

    @Test fun failedOrOfflineDeletesPreserveShopAndHomeRows() = runTest {
        withSandboxFixture(temporary) { backend, clients ->
            val posts = posts(clients.client)
            val shop = history(clients.client).page(1, 20).getOrThrow().items.single().id
            val home = createHomePreparationRepository(clients.client, clients.uploadClient, SandboxBackend.BASE_URL)
            val preparation = home.page(1, 20, null).getOrThrow().items.first().id
            for (scenario in listOf(SandboxScenario.SaveError, SandboxScenario.Offline)) {
                backend.scenario = scenario
                assertTrue(posts.delete(shop).isFailure)
                assertTrue(posts.delete(preparation).isFailure)
                backend.scenario = SandboxScenario.Ready
                assertEquals(shop, posts.postById(shop).getOrThrow().id)
                assertEquals(preparation, home.detail(preparation).getOrThrow().id)
            }
        }
    }

    private suspend fun pendingFeedIds(client: HttpClient): List<String> {
        val response = client.get("/api/v1/feed") {
            parameter("includeOwnPending", true)
            header(SandboxSavedCollectionsBackend.OWNER, "sandbox")
        }
        val data = Json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("data").jsonObject
        return data.getValue("items").jsonArray.map { it.jsonObject.getValue("checkIn").jsonObject.getValue("id").jsonPrimitive.content }
    }
}
