package com.coffeepeek.feature.community.impl

import com.coffeepeek.feature.community.api.CommunitySavedPosts
import com.coffeepeek.feature.community.domain.model.FeedPage
import com.coffeepeek.feature.community.impl.post.PostAction
import com.coffeepeek.feature.community.impl.timeline.CommunityAction
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class NativeCommunitySessionTest {
    private val dispatcher = StandardTestDispatcher()
    private val feeds = mutableListOf<NativeCommunityFeedSession>()
    private val posts = mutableListOf<NativeCommunityPostSession>()

    @BeforeTest fun before() = Dispatchers.setMain(dispatcher)
    @AfterTest fun after() {
        feeds.forEach { it.close() }
        posts.forEach { it.close() }
        Dispatchers.resetMain()
    }

    private fun feed(repository: FakeRepository = FakeRepository(), account: FakeAccount = FakeAccount("one"),
        saved: CommunitySavedPosts = CommunitySavedPosts.None) =
        NativeCommunityFeedSession(repository, account, FakeAnalytics(), FakeDrinks(), FakeAuthors(), saved).also(feeds::add)

    private fun detail(repository: FakeRepository, saved: CommunitySavedPosts = CommunitySavedPosts.None) = NativeCommunityPostSession(
        "post", repository, FakeAccount("one"), FakeAuthors(), FakeAnalytics(), FakeDrinks(),
        saved,
    ).also(posts::add)

    private fun deletableRepository(): FakeRepository {
        var exists = true
        return FakeRepository().apply {
            byId = { Result.success(post(slug = "me")) }
            feed = { _, _, _ ->
                Result.success(FeedPage(if (exists) listOf(entry(post(slug = "me"))) else emptyList(), null))
            }
            delete = {
                exists = false
                Result.success(Unit)
            }
        }
    }

    @Test fun deletingInNativeDetailInvalidatesTheExistingFeedOnce() = runTest(dispatcher) {
        val saved = createCommunitySavedPosts()
        val repository = deletableRepository()
        val feed = feed(repository, saved = saved)
        val detail = detail(repository, saved)
        runCurrent()
        assertEquals("post", feed.model.state.value.items.single().id)
        val initial = repository.feedRequests.size
        detail.perform(PostAction.RequestDelete)
        runCurrent()
        detail.perform(PostAction.ConfirmDelete(requireNotNull(detail.model.state.value.deleteConfirmationToken)))
        runCurrent()
        assertTrue(detail.model.state.value.isDeleted)
        assertTrue(feed.model.state.value.items.isEmpty())
        assertEquals(initial + 1, repository.feedRequests.size)
        feed.resumed()
        runCurrent()
        assertEquals(initial + 1, repository.feedRequests.size)
    }

    @Test fun failedNativeDetailDeletionKeepsTheFeedWithoutInvalidation() = runTest(dispatcher) {
        val saved = createCommunitySavedPosts()
        val repository = deletableRepository().apply { delete = { Result.failure(IllegalStateException("offline")) } }
        val feed = feed(repository, saved = saved)
        val detail = detail(repository, saved)
        runCurrent()
        val initial = repository.feedRequests.size
        detail.perform(PostAction.RequestDelete)
        runCurrent()
        detail.perform(PostAction.ConfirmDelete(requireNotNull(detail.model.state.value.deleteConfirmationToken)))
        runCurrent()
        assertFalse(detail.model.state.value.isDeleted)
        assertEquals("post", feed.model.state.value.items.single().id)
        assertEquals(initial, repository.feedRequests.size)
    }

    @Test fun feedOnlyRefreshesOnceAfterTheExternalHomeEditorReturns() = runTest(dispatcher) {
        val repository = FakeRepository()
        val session = feed(repository)
        runCurrent()
        val initial = repository.feedRequests.size
        session.resumed()
        runCurrent()
        assertEquals(initial, repository.feedRequests.size)
        session.homeEditorOpened()
        session.resumed()
        session.resumed()
        runCurrent()
        assertEquals(initial + 1, repository.feedRequests.size)
    }

    @Test fun feedCloseCancelsItsRequestAndRejectsLaterActionsAndAccountChanges() = runTest(dispatcher) {
        var cancelled = false
        val repository = FakeRepository().apply {
            feed = { _, _, _ -> try { awaitCancellation() } finally { cancelled = true } }
        }
        val account = FakeAccount("one")
        val session = feed(repository, account)
        runCurrent()
        session.close()
        session.close()
        session.perform(CommunityAction.Refresh())
        session.homeEditorOpened()
        session.resumed()
        account.switchTo("two")
        runCurrent()
        assertTrue(cancelled)
        assertEquals(1, repository.feedRequests.size)
    }

    @Test fun sameAccountEmissionKeepsFeedStateAndReplacementUsesExistingEpochRules() = runTest(dispatcher) {
        val account = FakeAccount("one")
        val repository = FakeRepository().apply { feed = { _, _, _ -> Result.success(FeedPage(listOf(entry(post())), null)) } }
        val session = feed(repository, account)
        runCurrent()
        val initial = session.model.state.value
        account.switchTo("one")
        runCurrent()
        assertEquals(initial, session.model.state.value)
        account.switchTo("two")
        runCurrent()
        assertEquals(initial.accountEpoch + 1, session.model.state.value.accountEpoch)
    }

    @Test fun postReloadsOnResumeButNotWhileItsDraftOwnsInteraction() = runTest(dispatcher) {
        val repository = FakeRepository().apply { byId = { Result.success(post(slug = "me")) } }
        val session = detail(repository)
        runCurrent()
        val initial = repository.postRequests.size
        session.resumed()
        runCurrent()
        assertEquals(initial + 1, repository.postRequests.size)
        session.perform(PostAction.Edit)
        runCurrent()
        session.resumed()
        runCurrent()
        assertEquals(initial + 1, repository.postRequests.size)
        assertNotNull(session.model.state.value.editing)
    }

    @Test fun postCloseCancelsPendingReadAndRejectsResume() = runTest(dispatcher) {
        var cancelled = false
        val repository = FakeRepository().apply {
            byId = { try { awaitCancellation() } finally { cancelled = true } }
        }
        val session = detail(repository)
        runCurrent()
        session.close()
        session.close()
        session.resumed()
        session.perform(PostAction.Retry)
        runCurrent()
        assertTrue(cancelled)
        assertEquals(listOf("post"), repository.postRequests)
    }
}
