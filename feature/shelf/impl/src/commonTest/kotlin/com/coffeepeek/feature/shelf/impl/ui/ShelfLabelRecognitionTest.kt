package com.coffeepeek.feature.shelf.impl.ui

import com.coffeepeek.feature.shelf.api.ShelfCoffeeSearch
import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ShelfLabelRecognitionTest {
    private var state = ShelfAddState(testCalendar().today(), result = scanResult(PackModerationStatus.Accepted))
    private fun service(scope: CoroutineScope, read: suspend () -> Result<List<String>>): ShelfLabelRecognition {
        val scanner = object : BagScanner by FakeBagScanner() {
            override suspend fun readLabel(photo: ByteArray, frame: BagScanFrame?) = read()
        }
        return ShelfLabelRecognition(scanner, ShelfCoffeeSearch { Result.success(emptyList()) }, scope, { state }, { change -> state = change(state) })
    }
    @Test fun applyingSuggestionsPreservesManualInputAndDoesNotLinkCatalog() = runTest {
        state = state.copy(form = ShelfBagForm(query = "Моё название", roaster = "Мой обжарщик", weightGrams = 500))
        val labels = service(this) { Result.success(listOf("Колумбия Санта Роса", "250 g", "filter", "whole beans")) }
        labels.read()
        runCurrent()
        assertNull(state.label)
        assertEquals("Моё название", state.form.query)
        assertEquals("Мой обжарщик", state.form.roaster)
        assertEquals(500, state.form.weightGrams)
        assertEquals(ShelfGrind.Beans, state.form.grind)
        assertEquals(ShelfRoastPurpose.Filter, state.form.roastPurpose)
        assertNull(state.form.coffee)
        assertNull(state.label)
    }
    @Test fun staleImageNeverPublishesSuggestions() = runTest {
        val gate = CompletableDeferred<Unit>()
        val labels = service(this) { gate.await(); Result.success(listOf("250g")) }
        labels.read()
        runCurrent()
        state = state.copy(result = scanResult(PackModerationStatus.Accepted))
        gate.complete(Unit)
        runCurrent()
        assertNull(state.label)
    }
    @Test fun lateRecognitionDoesNotRefillFieldsEditedDuringRecognition() = runTest {
        val gate = CompletableDeferred<Unit>()
        val labels = service(this) { gate.await(); Result.success(listOf("Колумбия Санта Роса", "250g")) }
        labels.read()
        runCurrent()
        state = state.copy(formRevision = 1, form = state.form.copy(query = "Мой кофе"))
        gate.complete(Unit)
        runCurrent()
        assertEquals("Мой кофе", state.form.query)
        assertNull(state.form.weightGrams)
        assertNull(state.label)
    }

    @Test fun failedRecognitionDoesNotBlockSavingOrEraseForm() = runTest {
        state = state.copy(form = ShelfBagForm(query = "Кофе"))
        val labels = service(this) { Result.failure(IllegalStateException()) }
        labels.read()
        runCurrent()
        assertTrue(state.labelFailed)
        assertFalse(state.readingLabel)
        assertFalse(state.busy)
        assertEquals("Кофе", state.form.query)
    }

    @Test fun staleRecognitionFinishingDuringCatalogueLookupDoesNotClearNewerLabel() = runTest {
        val catalogueGate = CompletableDeferred<Unit>()
        val scanner = object : BagScanner by FakeBagScanner() {
            override suspend fun readLabel(photo: ByteArray, frame: BagScanFrame?) = Result.success(listOf("250g"))
        }
        val coffees = object : ShelfCoffeeSearch {
            override suspend fun search(query: String) = Result.success(emptyList<com.coffeepeek.feature.shelf.api.ShelfCoffeeOption>())
            override suspend fun roasters(query: String): Result<List<String>> {
                catalogueGate.await()
                return Result.success(emptyList())
            }
        }
        val labels = ShelfLabelRecognition(scanner, coffees, this, { state }, { change -> state = change(state) })
        labels.read()
        runCurrent()
        val newerLabel = BagLabel(name = "Новый кофе", roaster = null, weightGrams = null, grind = null, purpose = null)
        state = state.copy(result = scanResult(PackModerationStatus.Accepted), label = newerLabel)
        catalogueGate.complete(Unit)
        runCurrent()
        assertEquals(newerLabel, state.label)
    }
}
