package com.coffeepeek.feature.community.impl

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.community.api.CommunitySavedPosts
import com.coffeepeek.feature.community.domain.model.CommunityFailure
import com.coffeepeek.feature.community.domain.model.CommunityPost
import com.coffeepeek.feature.community.domain.model.FailureKind
import com.coffeepeek.feature.community.domain.model.FeedPage
import com.coffeepeek.feature.community.domain.model.PostVisibility
import com.coffeepeek.feature.community.impl.post.PostAction
import com.coffeepeek.feature.community.impl.post.PostEvent
import com.coffeepeek.feature.community.impl.post.PostViewModel
import com.coffeepeek.feature.community.impl.timeline.CommunityViewModel
import com.coffeepeek.feature.community.impl.timeline.MessageKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PostDeletionTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @BeforeTest fun prepare() = Dispatchers.setMain(dispatcher)
    @AfterTest fun finish() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun repository(shown: CommunityPost = post("own", slug = "me")) = FakeRepository().apply {
        byId = { Result.success(shown) }
        delete = { Result.success(Unit) }
    }

    private fun TestScope.model(repo: FakeRepository, account: FakeAccount = FakeAccount("one"),
        saved: CommunitySavedPosts = CommunitySavedPosts.None) =
        PostViewModel("own", repo, account, FakeAuthors(), FakeAnalytics(), FakeDrinks(), saved).also {
            store.put("post", it)
            runCurrent()
        }

    private fun TestScope.events(vm: PostViewModel) = mutableListOf<PostEvent>().also { events ->
        backgroundScope.launch { vm.events.collect { events += it } }
    }

    private fun TestScope.send(vm: PostViewModel, action: PostAction) {
        vm.onAction(action)
        runCurrent()
    }

    private fun TestScope.confirm(vm: PostViewModel) =
        send(vm, PostAction.ConfirmDelete(vm.state.value.deleteConfirmationToken ?: 0))

    private fun TestScope.cancel(vm: PostViewModel) =
        send(vm, PostAction.CancelDelete(vm.state.value.deleteConfirmationToken ?: 0))

    private fun PostViewModel.token() = requireNotNull(state.value.deleteConfirmationToken)

    private fun delayedDelete(gate: CompletableDeferred<Unit>): suspend (String) -> Result<Unit> = {
        withContext(NonCancellable) { gate.await() }
        Result.success(Unit)
    }

    @Test fun deletionRequiresConfirmationAndCanBeCancelled() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        confirm(vm)
        assertTrue(repo.deleteRequests.isEmpty())
        send(vm, PostAction.RequestDelete)
        assertTrue(vm.state.value.showDeleteConfirmation)
        cancel(vm)
        confirm(vm)
        assertFalse(vm.state.value.showDeleteConfirmation)
        assertEquals("own", vm.state.value.post?.id)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun aGuestOrAnotherAuthorCannotRequestOrConfirmDeletion() = runTest(dispatcher) {
        val repo = repository(post("own", slug = "other"))
        for (account in listOf(FakeAccount(), FakeAccount("one"))) {
            val vm = model(repo, account)
            send(vm, PostAction.RequestDelete)
            confirm(vm)
            assertFalse(vm.state.value.showDeleteConfirmation)
            assertFalse(vm.state.value.isDeleting)
        }
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun ownPrivateHomePostDeletesAndClosesTheDetailOnce() = runTest(dispatcher) {
        val repo = repository(post("own", slug = "me", home = true).copy(visibility = PostVisibility.Private))
        val vm = model(repo)
        val events = events(vm)
        send(vm, PostAction.RequestDelete)
        confirm(vm)
        confirm(vm)
        assertEquals(listOf("own"), repo.deleteRequests)
        assertNull(vm.state.value.post)
        assertFalse(vm.state.value.isDeleting)
        assertEquals(listOf<PostEvent>(PostEvent.Deleted), events)
    }

    @Test fun aDeletedPostDoesNotReloadBeforeItsBufferedNavigationIsConsumed() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        send(vm, PostAction.RequestDelete)
        confirm(vm)
        assertTrue(vm.state.value.isDeleted)
        send(vm, PostAction.Reload)
        send(vm, PostAction.Retry)
        assertEquals(listOf("own"), repo.postRequests)
        assertNull(vm.state.value.post)
        assertFalse(vm.state.value.isLoading)
        assertEquals(PostEvent.Deleted, vm.events.first())
    }

    @Test fun accountReplacementRevokesABufferedDeletionNavigation() = runTest(dispatcher) {
        val repo = repository()
        val account = FakeAccount("one")
        val vm = model(repo, account)
        send(vm, PostAction.RequestDelete)
        confirm(vm)
        assertTrue(vm.state.value.isDeleted)
        account.switchTo("two")
        runCurrent()
        assertFalse(vm.state.value.isDeleted)
        assertEquals("own", vm.state.value.post?.id)
        assertEquals(2, repo.postRequests.size)
        assertEquals(PostEvent.Deleted, vm.events.first())
    }

    @Test fun pendingDeletionBlocksDuplicateWritesReloadAndDismissal() = runTest(dispatcher) {
        val gate = CompletableDeferred<Result<Unit>>()
        val repo = repository().apply { delete = { gate.await() } }
        val vm = model(repo)
        send(vm, PostAction.RequestDelete)
        val token = vm.token()
        confirm(vm)
        confirm(vm)
        cancel(vm)
        send(vm, PostAction.Reload)
        send(vm, PostAction.Edit)
        assertEquals(listOf("own"), repo.deleteRequests)
        assertEquals(listOf("own"), repo.postRequests)
        assertTrue(vm.state.value.isDeleting)
        assertEquals(token, vm.state.value.deleteConfirmationToken)
        assertNull(vm.state.value.editing)
        gate.complete(Result.success(Unit))
        runCurrent()
    }

    @Test fun confirmationBlocksEditAndReloadWithoutStartingTheDelete() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        send(vm, PostAction.RequestDelete)
        send(vm, PostAction.Reload)
        send(vm, PostAction.Edit)
        assertTrue(vm.state.value.showDeleteConfirmation)
        assertEquals(listOf("own"), repo.postRequests)
        assertNull(vm.state.value.editing)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun failureKeepsTheRecordAndUsesTheServerMessage() = runTest(dispatcher) {
        val repo = repository().apply { delete = { Result.failure(CommunityFailure(FailureKind.Other, "Try later")) } }
        val vm = model(repo)
        val events = events(vm)
        send(vm, PostAction.RequestDelete)
        confirm(vm)
        assertEquals("own", vm.state.value.post?.id)
        assertFalse(vm.state.value.isDeleting)
        val message = assertIs<PostEvent.Message>(events.single()).message
        assertEquals(MessageKind.DeleteFailed, message.kind)
        assertEquals("Try later", message.serverMessage)
    }

    @Test fun cancellationResultKeepsTheRecordWithoutAFailureMessage() = runTest(dispatcher) {
        val repo = repository().apply { delete = { Result.failure(CancellationException("Cancelled")) } }
        val vm = model(repo)
        val events = events(vm)
        send(vm, PostAction.RequestDelete)
        confirm(vm)
        assertEquals("own", vm.state.value.post?.id)
        assertFalse(vm.state.value.isDeleting)
        assertTrue(events.isEmpty())
    }

    @Test fun anOldAccountsLateSuccessCannotDeleteTheReplacementAccountsPost() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val repo = repository().apply { delete = delayedDelete(gate) }
        val account = FakeAccount("one")
        val vm = model(repo, account)
        val events = events(vm)
        send(vm, PostAction.RequestDelete)
        confirm(vm)
        account.switchTo("two")
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals("own", vm.state.value.post?.id)
        assertFalse(vm.state.value.isDeleting)
        assertTrue(events.isEmpty())
    }

    @Test fun accountReplacementRevokesAnUnconfirmedDelete() = runTest(dispatcher) {
        val repo = repository()
        val account = FakeAccount("one")
        val vm = model(repo, account)
        send(vm, PostAction.RequestDelete)
        account.switchTo("two")
        runCurrent()
        confirm(vm)
        assertFalse(vm.state.value.showDeleteConfirmation)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun aDismissedConfirmationCannotConfirmOrCancelItsReplacement() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        send(vm, PostAction.RequestDelete)
        val previous = vm.token()
        cancel(vm)
        send(vm, PostAction.RequestDelete)
        assertTrue(previous != vm.token())
        send(vm, PostAction.ConfirmDelete(previous))
        send(vm, PostAction.CancelDelete(previous))
        assertTrue(vm.state.value.showDeleteConfirmation)
        assertTrue(repo.deleteRequests.isEmpty())
        confirm(vm)
        assertEquals(listOf("own"), repo.deleteRequests)
    }

    @Test fun accountReplacementNeverReusesAConfirmationToken() = runTest(dispatcher) {
        val repo = repository()
        val account = FakeAccount("one")
        val vm = model(repo, account)
        send(vm, PostAction.RequestDelete)
        val previous = vm.token()
        account.switchTo("two")
        runCurrent()
        send(vm, PostAction.RequestDelete)
        assertTrue(previous != vm.token())
        send(vm, PostAction.ConfirmDelete(previous))
        send(vm, PostAction.CancelDelete(previous))
        assertTrue(vm.state.value.showDeleteConfirmation)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun aSuccessfulDetailDeleteRefreshesTheFeedWithoutAPlaceholder() = runTest(dispatcher) {
        var exists = true
        val repo = repository().apply {
            feed = { _, _, _ -> Result.success(FeedPage(if (exists) listOf(entry(post("own", slug = "me"))) else emptyList(), null)) }
            delete = {
                exists = false
                Result.success(Unit)
            }
        }
        val account = FakeAccount("one")
        val saved = createCommunitySavedPosts()
        val feed = CommunityViewModel(repo, account, FakeAnalytics(), FakeDrinks(), FakeAuthors(), saved)
        store.put("feed", feed)
        val vm = model(repo, account, saved)
        assertEquals("own", feed.state.value.items.single().id)
        send(vm, PostAction.RequestDelete)
        confirm(vm)
        assertTrue(feed.state.value.items.isEmpty())
        assertTrue(feed.state.value.visibleConfirmedSaves.isEmpty())
    }
}
