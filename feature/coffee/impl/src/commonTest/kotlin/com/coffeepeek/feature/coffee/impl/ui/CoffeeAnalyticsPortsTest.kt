package com.coffeepeek.feature.coffee.impl.ui

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.coffee.api.*
import com.coffeepeek.feature.coffee.domain.model.*
import com.coffeepeek.feature.coffee.impl.*
import com.coffeepeek.feature.coffee.impl.ui.compose.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

private class RecordingDetail : CoffeeDetailAnalytics {
    val calls = mutableListOf<String>()
    override fun contentInteracted(section: CoffeeDetailSection, action: CoffeeContentAction) { calls += "$section:$action" }
    override fun roasterOpened() { calls += "roaster" }
    override fun similarOpened() { calls += "similar" }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CoffeeAnalyticsPortsTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    @Test fun detailReportsContentInteractionsAndOnlyForActionableTargets() = runTest(dispatcher) {
        val repository = TestCoffeeRepository().apply {
            detail = { Result.success(detail(coffee("c", listOf("fruit")))) }
            search = { Result.success(page("c", "s")) }
        }
        val analytics = RecordingDetail()
        val model = CoffeeDetailViewModel("c", repository, analytics).also { store.put("d", it) }; runCurrent()
        model.onAction(CoffeeDetailAction.OpenPhotos)
        model.onAction(CoffeeDetailAction.ToggleDescription)
        model.onAction(CoffeeDetailAction.ToggleDescription)
        model.onAction(CoffeeDetailAction.OpenRoaster)
        model.onAction(CoffeeDetailAction.OpenSimilar("unknown"))
        model.onAction(CoffeeDetailAction.OpenSimilar("s"))
        model.onAction(CoffeeDetailAction.Share); runCurrent()
        assertEquals(listOf("Photos:Open", "Description:Open", "Description:Close", "Roaster:Select", "roaster",
            "SimilarCoffees:Select", "similar", "Contacts:Share"), analytics.calls)
    }
}
