package com.coffeepeek.feature.community.impl

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.community.api.CommunitySavedPosts
import com.coffeepeek.feature.community.domain.model.CommunityFailure
import com.coffeepeek.feature.community.domain.model.CommunityPost
import com.coffeepeek.feature.community.domain.model.FailureKind
import com.coffeepeek.feature.community.domain.model.FeedFilters
import com.coffeepeek.feature.community.domain.model.FeedPage
import com.coffeepeek.feature.community.domain.model.MyPostsPage
import com.coffeepeek.feature.community.impl.timeline.CommunityAction
import com.coffeepeek.feature.community.impl.timeline.CommunityEvent
import com.coffeepeek.feature.community.impl.timeline.CommunityTimeline
import com.coffeepeek.feature.community.impl.timeline.CommunityViewModel
import com.coffeepeek.feature.community.impl.timeline.MessageKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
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
class CommunityDeletionTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @BeforeTest fun prepare() = Dispatchers.setMain(dispatcher)
    @AfterTest fun finish() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun repository(shown: CommunityPost = post("own", slug = "me")): FakeRepository {
        var exists = true
        return FakeRepository().apply {
            feed = { _, _, _ -> Result.success(FeedPage(if (exists) listOf(entry(shown)) else emptyList(), null)) }
            mine = { _, _ -> Result.success(MyPostsPage(if (exists) listOf(shown) else emptyList(), false)) }
            delete = {
                exists = false
                Result.success(Unit)
            }
        }
    }

    private fun TestScope.model(repo: FakeRepository, account: FakeAccount = FakeAccount("one"),
        saved: CommunitySavedPosts = CommunitySavedPosts.None) =
        CommunityViewModel(repo, account, FakeAnalytics(), FakeDrinks(), FakeAuthors(), saved).also {
            store.put("feed", it)
            runCurrent()
        }

    private fun TestScope.events(vm: CommunityViewModel) = mutableListOf<CommunityEvent>().also { events ->
        backgroundScope.launch { vm.events.collect { events += it } }
    }

    private fun TestScope.send(vm: CommunityViewModel, action: CommunityAction) {
        vm.onAction(action)
        runCurrent()
    }

    private fun TestScope.confirm(vm: CommunityViewModel) =
        send(vm, CommunityAction.ConfirmDelete(vm.state.value.deleteConfirmationToken ?: 0))

    private fun TestScope.cancel(vm: CommunityViewModel) =
        send(vm, CommunityAction.CancelDelete(vm.state.value.deleteConfirmationToken ?: 0))

    private fun CommunityViewModel.token() = requireNotNull(state.value.deleteConfirmationToken)

    private fun pagedRepository(posts: MutableList<CommunityPost>) = FakeRepository().apply {
        feed = { _, _, _ -> Result.success(FeedPage(posts.take(20).map(::entry), null)) }
        mine = { page, size ->
            val start = (page - 1) * size
            Result.success(MyPostsPage(posts.drop(start).take(size), posts.size > start + size))
        }
        delete = { id ->
            posts.removeAll { it.id == id }
            Result.success(Unit)
        }
    }

    private fun delayedDelete(gate: CompletableDeferred<Unit>): suspend (String) -> Result<Unit> = {
        withContext(NonCancellable) { gate.await() }
        Result.success(Unit)
    }

    @Test fun aDeleteRequiresConfirmationAndCanBeCancelled() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        confirm(vm)
        send(vm, CommunityAction.RequestDelete("own"))
        assertEquals("own", vm.state.value.deleteConfirmationId)
        assertTrue(repo.deleteRequests.isEmpty())
        cancel(vm)
        confirm(vm)
        assertNull(vm.state.value.deleteConfirmationId)
        assertTrue(repo.deleteRequests.isEmpty())
        assertEquals("own", vm.state.value.items.single().id)
    }

    @Test fun anotherAuthorsPostAndGuestCannotBeDeleted() = runTest(dispatcher) {
        val repo = repository(post("other"))
        for (account in listOf(FakeAccount(), FakeAccount("one"))) {
            val vm = model(repo, account)
            send(vm, CommunityAction.RequestDelete("other"))
            confirm(vm)
            assertNull(vm.state.value.deleteConfirmationId)
            assertNull(vm.state.value.deletingId)
        }
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun successRemovesThePostAndItsTimelineMetadata() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        assertTrue("own" in vm.state.value.publishedAt)
        send(vm, CommunityAction.RequestDelete("own"))
        confirm(vm)
        confirm(vm)
        assertEquals(listOf("own"), repo.deleteRequests)
        assertTrue(vm.state.value.items.isEmpty())
        assertFalse("own" in vm.state.value.publishedAt)
        assertNull(vm.state.value.deletingId)
        assertNull(vm.state.value.deleteConfirmationId)
    }

    @Test fun ownHomeEntryCanBeDeletedFromThePersonalTimeline() = runTest(dispatcher) {
        val repo = repository(post("home", slug = "me", home = true))
        val vm = model(repo)
        send(vm, CommunityAction.SelectTimeline(CommunityTimeline.Mine))
        send(vm, CommunityAction.RequestDelete("home"))
        confirm(vm)
        assertEquals(listOf("home"), repo.deleteRequests)
        assertTrue(vm.state.value.items.isEmpty())
    }

    @Test fun confirmationGuardsTimelineFiltersRefreshAndEdit() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        send(vm, CommunityAction.RequestDelete("own"))
        send(vm, CommunityAction.SelectTimeline(CommunityTimeline.Mine))
        send(vm, CommunityAction.SetFilters(FeedFilters(citySlug = "another")))
        send(vm, CommunityAction.Refresh())
        send(vm, CommunityAction.Edit("own"))
        assertEquals(CommunityTimeline.Public, vm.state.value.timeline)
        assertNull(vm.state.value.filters.citySlug)
        assertNull(vm.state.value.editing)
        assertEquals(1, repo.feedRequests.size)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun pendingDeleteBlocksDuplicateWritesAndConflictingNavigation() = runTest(dispatcher) {
        val gate = CompletableDeferred<Result<Unit>>()
        val repo = repository().apply { delete = { gate.await() } }
        val vm = model(repo)
        send(vm, CommunityAction.RequestDelete("own"))
        val token = vm.token()
        confirm(vm)
        confirm(vm)
        cancel(vm)
        send(vm, CommunityAction.SelectTimeline(CommunityTimeline.Mine))
        send(vm, CommunityAction.ToggleVisibility("own"))
        assertEquals(listOf("own"), repo.deleteRequests)
        assertEquals("own", vm.state.value.deletingId)
        assertEquals(token, vm.state.value.deleteConfirmationToken)
        assertEquals(CommunityTimeline.Public, vm.state.value.timeline)
        gate.complete(Result.success(Unit))
        runCurrent()
    }

    @Test fun aFailureKeepsTheRecordAndShowsItsServerMessage() = runTest(dispatcher) {
        val repo = repository().apply { delete = { Result.failure(CommunityFailure(FailureKind.Other, "Try later")) } }
        val vm = model(repo)
        val events = events(vm)
        send(vm, CommunityAction.RequestDelete("own"))
        confirm(vm)
        assertEquals("own", vm.state.value.items.single().id)
        assertNull(vm.state.value.deletingId)
        val message = assertIs<CommunityEvent.Message>(events.single()).message
        assertEquals(MessageKind.DeleteFailed, message.kind)
        assertEquals("Try later", message.serverMessage)
    }

    @Test fun aCancellationResultReleasesBusyStateWithoutShowingAnError() = runTest(dispatcher) {
        val repo = repository().apply { delete = { Result.failure(CancellationException("Cancelled")) } }
        val vm = model(repo)
        val events = events(vm)
        send(vm, CommunityAction.RequestDelete("own"))
        confirm(vm)
        assertEquals("own", vm.state.value.items.single().id)
        assertNull(vm.state.value.deletingId)
        assertTrue(events.isEmpty())
    }

    @Test fun anAccountChangeRevokesTheConfirmation() = runTest(dispatcher) {
        val repo = repository()
        val account = FakeAccount("one")
        val vm = model(repo, account)
        send(vm, CommunityAction.RequestDelete("own"))
        account.switchTo("two")
        runCurrent()
        confirm(vm)
        assertNull(vm.state.value.deleteConfirmationId)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun aPreviousPostsConfirmationCannotDeleteTheNewTarget() = runTest(dispatcher) {
        val posts = mutableListOf(post("first", slug = "me"), post("second", slug = "me"))
        val repo = pagedRepository(posts)
        val vm = model(repo)
        send(vm, CommunityAction.RequestDelete("first"))
        val previous = vm.token()
        cancel(vm)
        send(vm, CommunityAction.RequestDelete("second"))
        send(vm, CommunityAction.ConfirmDelete(previous))
        send(vm, CommunityAction.CancelDelete(previous))
        assertEquals("second", vm.state.value.deleteConfirmationId)
        assertTrue(repo.deleteRequests.isEmpty())
        confirm(vm)
        assertEquals(listOf("second"), repo.deleteRequests)
        assertEquals(listOf("first"), vm.state.value.items.map { it.id })
    }

    @Test fun aDismissedConfirmationCannotDeleteTheSamePostAfterReopening() = runTest(dispatcher) {
        val repo = repository()
        val vm = model(repo)
        send(vm, CommunityAction.RequestDelete("own"))
        val previous = vm.token()
        cancel(vm)
        send(vm, CommunityAction.RequestDelete("own"))
        assertTrue(previous != vm.token())
        send(vm, CommunityAction.ConfirmDelete(previous))
        send(vm, CommunityAction.CancelDelete(previous))
        assertEquals("own", vm.state.value.deleteConfirmationId)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun anOldAccountsTokenCannotConfirmTheReplacementAccountsDialog() = runTest(dispatcher) {
        val repo = repository()
        val account = FakeAccount("one")
        val vm = model(repo, account)
        send(vm, CommunityAction.RequestDelete("own"))
        val previous = vm.token()
        account.switchTo("two")
        runCurrent()
        send(vm, CommunityAction.RequestDelete("own"))
        assertTrue(previous != vm.token())
        send(vm, CommunityAction.ConfirmDelete(previous))
        send(vm, CommunityAction.CancelDelete(previous))
        assertEquals("own", vm.state.value.deleteConfirmationId)
        assertTrue(repo.deleteRequests.isEmpty())
    }

    @Test fun deletingTheFirstOffsetPageRebasesPagingWithoutSkippingTheNextRecord() = runTest(dispatcher) {
        val posts = (1..23).map { post(it.toString(), slug = "me") }.toMutableList()
        val vm = model(pagedRepository(posts))
        send(vm, CommunityAction.SelectTimeline(CommunityTimeline.Mine))
        assertEquals((1..20).map(Int::toString), vm.state.value.items.map { it.id })
        send(vm, CommunityAction.RequestDelete("1"))
        confirm(vm)
        assertEquals((2..21).map(Int::toString), vm.state.value.items.map { it.id })
        send(vm, CommunityAction.LoadMore())
        assertEquals((2..23).map(Int::toString), vm.state.value.items.map { it.id })
        assertFalse(vm.state.value.hasMore)
    }

    @Test fun aLateDeleteCannotRemoveTheReplacementAccountsTimeline() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val repo = repository().apply { delete = delayedDelete(gate) }
        val account = FakeAccount("one")
        val vm = model(repo, account)
        val events = events(vm)
        send(vm, CommunityAction.RequestDelete("own"))
        confirm(vm)
        account.switchTo("two")
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals("own", vm.state.value.items.single().id)
        assertNull(vm.state.value.deletingId)
        assertTrue(events.isEmpty())
    }
}
