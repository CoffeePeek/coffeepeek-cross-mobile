package com.coffeepeek.feature.profile.impl.ui

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.profile.api.ProfileWantToTryPort
import com.coffeepeek.feature.profile.api.ProfileWantToTryShop
import com.coffeepeek.feature.profile.impl.ui.model.WantToTryAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WantToTryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val first = ProfileWantToTryShop("first", "First", null)
    private val second = ProfileWantToTryShop("second", "Second", null)

    private class Port : ProfileWantToTryPort {
        val answers = MutableSharedFlow<Result<List<ProfileWantToTryShop>>>(replay = 1)
        val removed = mutableListOf<String>()
        var refreshes = 0
        var gate: CompletableDeferred<Result<Unit>>? = null
        override fun observe() = answers
        override suspend fun refresh(): Result<Unit> { refreshes++; return Result.success(Unit) }
        override suspend fun remove(shop: ProfileWantToTryShop): Result<Unit> {
            removed += shop.slug
            return gate?.await() ?: Result.success(Unit)
        }
    }

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private fun model(port: Port) = WantToTryViewModel(port).also { store.put("want-to-try", it) }

    @Test fun unknownListIsNeitherEmptyNorCounted() = runTest(dispatcher) {
        val port = Port()
        val model = model(port)
        runCurrent()
        assertNull(model.state.value.shops)
        assertTrue(model.state.value.isLoading)
        port.answers.emit(Result.failure(IllegalStateException("offline"))); runCurrent()
        assertNull(model.state.value.shops)
        assertFalse(model.state.value.isLoading)
    }

    @Test fun openingRefreshesTheListAndAFailureKeepsTheKnownRows() = runTest(dispatcher) {
        val port = Port()
        val model = model(port)
        port.answers.emit(Result.success(listOf(first, second)))
        model.onAction(WantToTryAction.Open); runCurrent()
        assertTrue(model.state.value.isOpen)
        assertEquals(1, port.refreshes)
        port.answers.emit(Result.failure(IllegalStateException("offline"))); runCurrent()
        assertEquals(listOf(first, second), model.state.value.shops)
    }

    @Test fun removalIsSentOnceAndTheRowLeavesOnlyWithTheList() = runTest(dispatcher) {
        val port = Port().apply { gate = CompletableDeferred() }
        val model = model(port)
        port.answers.emit(Result.success(listOf(first, second))); runCurrent()
        repeat(2) { model.onAction(WantToTryAction.Remove("first")) }
        runCurrent()
        assertEquals(listOf("first"), port.removed)
        assertEquals(setOf("first"), model.state.value.removing)
        assertEquals(2, model.state.value.shops?.size)
        port.answers.emit(Result.success(listOf(second)))
        port.gate?.complete(Result.success(Unit)); runCurrent()
        assertEquals(listOf(second), model.state.value.shops)
        assertTrue(model.state.value.removing.isEmpty())
    }

    @Test fun failedRemovalKeepsTheRowAndSaysSo() = runTest(dispatcher) {
        val port = Port().apply { gate = CompletableDeferred(Result.failure(IllegalStateException("offline"))) }
        val model = model(port)
        port.answers.emit(Result.success(listOf(first))); runCurrent()
        model.onAction(WantToTryAction.Remove("first")); runCurrent()
        assertTrue(model.state.value.removeFailed)
        assertEquals(listOf(first), model.state.value.shops)
    }
}
