package com.coffeepeek.feature.community.impl

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.community.impl.post.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class PostAuthorLookupTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private fun TestScope.model(account: FakeAccount) = PostViewModel("post",
        FakeRepository().apply { byId = { Result.success(post(slug = "me")) } },
        account, FakeAuthors(), FakeAnalytics(), FakeDrinks()).also { store.put("post", it); runCurrent() }

    @Test fun reloadRetriesFailedAuthorLookupAndRestoresOwnerPermissions() = runTest(dispatcher) {
        var calls = 0
        val account = FakeAccount("one").apply { ownSlug = {
            calls++
            if (calls == 1) Result.failure(IllegalStateException("Offline")) else Result.success("me")
        } }
        val vm = model(account)
        assertNotNull(vm.state.value.post)
        assertTrue(vm.state.value.authorLookupFailed)
        assertFalse(vm.state.value.isOwn)
        vm.onAction(PostAction.Reload); runCurrent()
        assertEquals(2, calls)
        assertEquals("me", vm.state.value.ownAuthorSlug)
        assertTrue(vm.state.value.isOwn)
        assertFalse(vm.state.value.authorLookupFailed)
    }

    @Test fun repeatedReloadDoesNotDuplicateAnInFlightAuthorRequest() = runTest(dispatcher) {
        val answer = CompletableDeferred<Result<String?>>()
        var calls = 0
        val vm = model(FakeAccount("one").apply { ownSlug = { calls++; answer.await() } })
        assertTrue(vm.state.value.isLoadingAuthor)
        vm.onAction(PostAction.Reload); vm.onAction(PostAction.Reload); runCurrent()
        assertEquals(1, calls)
        answer.complete(Result.success("me")); runCurrent()
        assertFalse(vm.state.value.isLoadingAuthor)
        assertTrue(vm.state.value.isOwn)
    }

    @Test fun aLateAuthorResponseCannotReplaceTheNextAccountsPermissions() = runTest(dispatcher) {
        val answer = CompletableDeferred<Result<String?>>()
        val account = FakeAccount("one").apply { ownSlug = {
            if (currentAccountKey() == "one") withContext(NonCancellable) { answer.await() }
            else Result.success("two")
        } }
        val vm = model(account)
        account.switchTo("two"); runCurrent()
        answer.complete(Result.success("me")); runCurrent()
        assertEquals("two", vm.state.value.ownAuthorSlug)
        assertFalse(vm.state.value.isOwn)
    }

    @Test fun aGuestDoesNotRequestAnAuthorIdentity() = runTest(dispatcher) {
        val vm = model(FakeAccount().apply { ownSlug = { error("No guest profile request") } })
        vm.onAction(PostAction.Reload); runCurrent()
        assertFalse(vm.state.value.isLoadingAuthor)
        assertFalse(vm.state.value.authorLookupFailed)
    }
}
