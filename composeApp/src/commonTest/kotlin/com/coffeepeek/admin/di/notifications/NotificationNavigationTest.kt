package com.coffeepeek.admin.di.notifications

import com.coffeepeek.admin.analytics.AnalyticsConsent
import com.coffeepeek.admin.analytics.MemoryConsent
import com.coffeepeek.admin.analytics.RecordingTransport
import com.coffeepeek.admin.analytics.analytics
import com.coffeepeek.admin.ui.NativeRootNavigationModel
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.contributions.data.repository.createContributionsRepository
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import com.coffeepeek.admin.ui.screen.contributions.ContributionKind
import com.coffeepeek.feature.contributions.domain.model.*
import com.coffeepeek.feature.contributions.domain.repository.ContributionsRepository
import com.coffeepeek.feature.notifications.api.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationNavigationTest {
    @Test fun measuresPushAndInboxResultsWithoutNotificationIds() = runTest {
        val sdk = RecordingTransport()
        val service = analytics(MemoryConsent(AnalyticsConsent.Accepted), sdk)
        service.setForeground(true)
        service.syncIdentity("alice")
        val feature = Feature().apply { target = { NotificationDestination.CheckIn("private-post") } }
        val navigation = NotificationNavigation(feature, Contributions(), { "alice" }, {}, {}, { service })
        assertTrue(navigation.open("private-notice", "alice", 4, NotificationOpenSource.Push))
        feature.target = { null }
        assertTrue(navigation.open("private-notice", "alice", 4))
        feature.target = { error("private error text") }
        assertFalse(navigation.open("private-notice", "alice", 4))
        assertFalse(navigation.open("stale-notice", "bob", 4, NotificationOpenSource.Push))
        runCurrent()
        val events = sdk.events.filter { it.first == "notification_opened" }.map { it.second }
        assertEquals(listOf<Any?>("push", "inbox", "inbox"), events.map { it["open_source"] })
        assertEquals(listOf<Any?>("opened", "fallback", "failed"), events.map { it["open_outcome"] })
        assertEquals(listOf<Any?>("check_in", "unknown", "unknown"), events.map { it["destination_type"] })
        assertTrue(events.none { "private" in it.toString() })
    }

    @Test fun historyNotificationRequestsAllCheckInsWithoutRestoringCollectionsOrADateFilter() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.CheckIns } }
        var historyRequests = 0
        val navigation = NotificationNavigation(feature, Contributions(), { "alice" }, { destination ->
            openNotificationDestination(destination, { historyRequests++ }, { error("must use the profile intent") })
        }, { error("unexpected") })
        assertTrue(navigation.open("notice", "alice", 4))
        assertEquals(1, historyRequests)
    }

    @Test fun postNotificationPreservesItsDetailLinkWithoutResettingProfile() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.CheckIn("post") } }
        val opened = mutableListOf<Navigator.Screen>()
        val navigation = NotificationNavigation(feature, Contributions(), { "alice" }, { destination ->
            openNotificationDestination(destination, { error("must not reset profile") }, opened::add)
        }, { error("unexpected") })
        assertTrue(navigation.open("notice", "alice", 4))
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.CheckInDetail("post")), opened)
    }

    @Test fun checkInHistoryNotificationOpensTheUnifiedProfile() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.CheckIns } }
        val opened = mutableListOf<Navigator.Screen>()
        val navigation = NotificationNavigation(feature, Contributions(), { "alice" }, opened::add, { error("unexpected") })
        assertTrue(navigation.open("notice", "alice", 4))
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ProfileTab), opened)
        assertEquals(listOf("notice"), feature.reads)
    }

    @Test fun individualCheckInNotificationStillOpensItsDetail() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.CheckIn("post") } }
        val opened = mutableListOf<Navigator.Screen>()
        val navigation = NotificationNavigation(feature, Contributions(), { "alice" }, opened::add, { error("unexpected") })
        assertTrue(navigation.open("notice", "alice", 4))
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.CheckInDetail("post")), opened)
    }

    @Test fun correctionOpensTheCurrentShopInsteadOfTheRequestAsChosenByTheUser() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.ShopChange("change") } }
        val contributions = Contributions()
        val opened = mutableListOf<Navigator.Screen>()
        val navigation = NotificationNavigation(feature, contributions, { "alice" }, opened::add, { error("unexpected") })
        assertTrue(navigation.open("notice", "alice", 4))
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopDetail("current-cafe")), opened)
        assertEquals(listOf("change"), contributions.changeIds)
        assertEquals(listOf("notice"), feature.reads)
    }

    @Test fun coldPhotoModerationOpensTheOwnedRequestWhenOnlyInternalShopIdIsAvailable() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.ShopChange("edit-1") } }
        val model = NativeRootNavigationModel(true)
        val root = model.actual
        photoChangeClient().use { http ->
            val repository = createContributionsRepository(http, http, { "alice" to 4L }) { 0 }
            val navigation = NotificationNavigation(feature, repository, { "alice" }, {
                model.confirm(model.planLink(it))
            }, { fail("unexpected notification error") })
            assertTrue(navigation.open("notice", "alice", 4))
        }
        val top = model.actual.stacks[model.actual.selected].last().screen
        assertEquals(Navigator.Screen.ShopChangeRequestDetail("edit-1"), top)
        assertEquals(listOf("notice"), feature.reads)
        model.confirm(model.plan(Navigator.NavEvent.PopBack))
        assertEquals(root, model.actual)
    }

    @Test fun failedOrMismatchedEditNeverOpensPrivateDetail() = runTest {
        for (body in listOf("""{"isSuccess":false}""", photoChange("other"))) {
            val feature = Feature().apply { target = { NotificationDestination.ShopChange("edit-1") } }
            var errors = 0
            photoChangeClient(body).use { http ->
                val repository = createContributionsRepository(http, http, { "alice" to 4L }) { 0 }
                val navigation = NotificationNavigation(feature, repository, { "alice" }, { fail("private route") }, { errors++ })
                assertFalse(navigation.open("notice", "alice", 4))
            }
            assertEquals(1, errors)
            assertTrue(feature.reads.isEmpty())
        }
    }

    @Test fun reLoginDuringEditLookupDropsTheOldRequestAndReadReceipt() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.ShopChange("edit-1") } }
        val client = photoChangeClient {
            feature.mutable.value = NotificationInboxState(accountId = "alice", generation = 5)
        }
        client.use { http ->
            val repository = createContributionsRepository(http, http, { "alice" to feature.state.value.generation }) { 0 }
            val navigation = NotificationNavigation(feature, repository, { "alice" }, { fail("stale route") }, { fail("stale error") })
            assertFalse(navigation.open("notice", "alice", 4))
        }
        assertTrue(feature.reads.isEmpty())
    }

    private fun photoChange(id: String) = """
        {"isSuccess":true,"data":{"id":"$id","section":"Photos","status":"Approved",
        "createdAtUtc":"2026-11-22T19:25:00Z","submittedByUserId":"alice","shopId":"private-shop-id"}}
    """.trimIndent()

    private fun photoChangeClient(body: String = photoChange("edit-1"), beforeReply: () -> Unit = {}) =
        HttpClientFactory(MockEngine {
            assertEquals("/api/ShopChangeRequests/edit-1", it.url.encodedPath)
            beforeReply()
            respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }).api("https://example.invalid")

    @Test fun approvedSubmissionFindsItsPublishedSlugOnTheNextPage() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.ShopSubmission("submission") } }
        val contributions = Contributions().apply { pages = { _, page ->
            Result.success(Paged(if (page == 1) emptyList() else listOf(submission("published-cafe")), 101, 2, page))
        } }
        val opened = mutableListOf<Navigator.Screen>()
        val navigation = NotificationNavigation(feature, contributions, { "alice" }, opened::add, { error("unexpected") })
        assertTrue(navigation.open("notice", "alice", 4))
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopDetail("published-cafe")), opened)
        assertEquals(listOf(ModerationStatus.Approved to 1, ModerationStatus.Approved to 2), contributions.pageCalls)
    }

    @Test fun anUnpublishedSubmissionOpensTheOwnersSubmissionsInsteadOfInventingAPublicShop() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.ShopSubmission("submission") } }
        val contributions = Contributions().apply { pages = { status, page ->
            Result.success(Paged(if (status == ModerationStatus.Rejected) listOf(submission(null)) else emptyList(), 1, 1, page))
        } }
        val opened = mutableListOf<Navigator.Screen>()
        val navigation = NotificationNavigation(feature, contributions, { "alice" }, opened::add, { error("unexpected") })
        assertTrue(navigation.open("notice", "alice", 4))
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.MyContributions(ContributionKind.Shops.name)), opened)
    }

    @Test fun lateDestinationIsDiscardedAfterAccountReplacement() = runTest {
        val release = CompletableDeferred<Unit>()
        val feature = Feature().apply { target = {
            release.await()
            NotificationDestination.Shop("alice-cafe")
        } }
        val opened = mutableListOf<Navigator.Screen>()
        var user = "alice"
        var errors = 0
        val navigation = NotificationNavigation(feature, Contributions(), { user }, opened::add, { errors++ })
        val result = async { navigation.open("notice", "alice", 4) }
        runCurrent()
        user = "bob"
        feature.mutable.value = NotificationInboxState(accountId = "bob", generation = 5)
        release.complete(Unit)
        assertFalse(result.await())
        assertTrue(opened.isEmpty())
        assertTrue(feature.reads.isEmpty())
        assertEquals(0, errors)
    }

    @Test fun aSessionChangeDuringPaginationStopsBeforeReadingTheNextAccountsPage() = runTest {
        val feature = Feature().apply { target = { NotificationDestination.ShopSubmission("submission") } }
        var user = "alice"
        val contributions = Contributions().apply { pages = { _, _ ->
            user = "bob"
            Result.success(Paged(emptyList(), 200, 2, 1))
        } }
        val navigation = NotificationNavigation(feature, contributions, { user }, { error("must not navigate") }, { error("stale error") })
        assertFalse(navigation.open("notice", "alice", 4))
        assertEquals(1, contributions.pageCalls.size)
        assertTrue(feature.reads.isEmpty())
    }

    @Test fun failureKeepsTheTargetClosedAndCancellationIsRethrown() = runTest {
        val feature = Feature().apply { target = { error("offline") } }
        var errors = 0
        val navigation = NotificationNavigation(feature, Contributions(), { "alice" }, { error("must not navigate") }, { errors++ })
        assertFalse(navigation.open("notice", "alice", 4))
        assertEquals(1, errors)
        feature.target = { throw CancellationException("cancelled") }
        assertFailsWith<CancellationException> { navigation.open("notice", "alice", 4) }
        assertEquals(1, errors)
        assertTrue(feature.reads.isEmpty())
    }

    private class Feature : NotificationFeature {
        override fun refreshNewsletterPreference() = Unit
        override fun setNewsletterEnabled(enabled: Boolean, revision: String) = Unit

        val mutable = MutableStateFlow(NotificationInboxState(accountId = "alice", generation = 4))
        override val state = mutable
        var target: suspend (String) -> NotificationDestination? = { NotificationDestination.Shop("current-cafe") }
        val reads = mutableListOf<String>()
        override suspend fun destination(notificationId: String) = target(notificationId)
        override fun markRead(id: String) { reads += id }
        override fun refresh() = Unit
        override fun loadMore() = Unit
        override fun setPushEnabled(enabled: Boolean) = Unit
        override fun markAllRead() = Unit
        override fun foreground() = Unit
        override fun onCheckInCreated() = Unit
        override fun onInboxOpened() = Unit
        override suspend fun beforeLogout() = Unit
    }

    private class Contributions : ContributionsRepository {
        val changeIds = mutableListOf<String>()
        val pageCalls = mutableListOf<Pair<ModerationStatus, Int>>()
        var pages: suspend (ModerationStatus, Int) -> Result<Paged<ShopSubmission>> = { _, page -> Result.success(Paged(emptyList(), 0, 1, page)) }
        override suspend fun shops(status: ModerationStatus, page: Int, pageSize: Int): Result<Paged<ShopSubmission>> {
            pageCalls += status to page
            return pages(status, page)
        }
        override suspend fun change(id: String): Result<ChangeRequest> {
            changeIds += id
            return Result.success(ChangeRequest(id, "current-cafe", ChangeSection.Description, ChangePayload(),
                ModerationStatus.Approved, null, "2026-10-25T10:00:00Z", null))
        }
        override suspend fun roasters(status: ModerationStatus, page: Int, pageSize: Int): Result<Paged<RoasterSubmission>> = error("unused")
        override suspend fun changes(status: ModerationStatus?, page: Int, pageSize: Int, shopSlug: String?, section: ChangeSection?): Result<Paged<ChangeRequest>> = error("unused")
        override suspend fun submitShop(shop: NewShop): Result<Unit> = error("unused")
        override suspend fun submitRoaster(roaster: NewRoaster): Result<RoasterSubmitted> = error("unused")
        override suspend fun submitChange(draft: ChangeDraft): Result<ChangeRequest> = error("unused")
        override suspend fun editChange(id: String, draft: ChangeDraft): Result<ChangeRequest> = error("unused")
    }

    companion object {
        private fun submission(slug: String?) = ShopSubmission("submission", "Cafe", null, ModerationStatus.Approved, null, slug)
    }
}
