package com.coffeepeek.feature.community.impl

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.community.domain.model.PostVisibility
import com.coffeepeek.feature.community.impl.post.*
import com.coffeepeek.feature.community.impl.timeline.MessageKind
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class PostVisibilityTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private fun TestScope.model(repository: FakeRepository, account: FakeAccount = FakeAccount("one")) =
        PostViewModel("post", repository, account, FakeAuthors(), FakeAnalytics(), FakeDrinks())
            .also { store.put("post", it); runCurrent() }

    @Test fun ownerCanHideBothKindsAndConcurrentTapsSendOneRequest() = runTest(dispatcher) {
        for (home in listOf(false, true)) {
            val own = post(slug = "me", home = home)
            val gate = CompletableDeferred<Unit>()
            val requests = mutableListOf<PostVisibility>()
            val repo = FakeRepository().apply {
                byId = { Result.success(own) }
                visibility = { _, visibility -> requests += visibility; gate.await(); Result.success(own.copy(visibility = visibility)) }
            }
            val vm = model(repo)
            vm.onAction(PostAction.ToggleVisibility); vm.onAction(PostAction.ToggleVisibility); runCurrent()
            assertEquals(listOf(PostVisibility.Private), requests)
            assertTrue(vm.state.value.isMutating)
            gate.complete(Unit); runCurrent()
            assertEquals(PostVisibility.Private, vm.state.value.post?.visibility)
            assertFalse(vm.state.value.isMutating)
        }
    }

    @Test fun otherAuthorsPostsCannotBeHidden() = runTest(dispatcher) {
        var requests = 0
        val repo = FakeRepository().apply {
            byId = { Result.success(post()) }
            visibility = { _, _ -> requests++; error("Must not write") }
        }
        val vm = model(repo)
        vm.onAction(PostAction.ToggleVisibility); runCurrent()
        assertEquals(0, requests)
    }

    @Test fun failedVisibilityWriteKeepsThePostAndReleasesTheMenu() = runTest(dispatcher) {
        val own = post(slug = "me")
        val repo = FakeRepository().apply {
            byId = { Result.success(own) }
            visibility = { _, _ -> Result.failure(IllegalStateException("Offline")) }
        }
        val vm = model(repo)
        val events = mutableListOf<PostEvent>()
        backgroundScope.launch { vm.events.collect { events += it } }
        vm.onAction(PostAction.ToggleVisibility); runCurrent()
        assertEquals(own, vm.state.value.post)
        assertFalse(vm.state.value.isMutating)
        assertEquals(MessageKind.VisibilityFailed, assertIs<PostEvent.Message>(events.single()).message.kind)
    }

    @Test fun aLateResponseCannotReplaceAnotherAccountsPost() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val account = FakeAccount("one")
        val own = post(slug = "me")
        val repo = FakeRepository().apply {
            byId = { Result.success(own.copy(note = account.currentAccountKey().orEmpty())) }
            visibility = { _, _ -> withContext(NonCancellable) { gate.await(); Result.success(own.copy(visibility = PostVisibility.Private)) } }
        }
        val vm = model(repo, account)
        vm.onAction(PostAction.ToggleVisibility); runCurrent()
        account.switchTo("two"); runCurrent()
        gate.complete(Unit); runCurrent()
        assertEquals("two", vm.state.value.post?.note)
        assertEquals(PostVisibility.Public, vm.state.value.post?.visibility)
    }
}
