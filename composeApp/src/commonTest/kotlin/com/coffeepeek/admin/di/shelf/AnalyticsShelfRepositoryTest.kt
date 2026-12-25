package com.coffeepeek.admin.di.shelf

import com.coffeepeek.feature.shelf.domain.model.ShelfBag
import com.coffeepeek.feature.shelf.domain.model.ShelfBagCard
import com.coffeepeek.feature.shelf.domain.model.ShelfBagDetails
import com.coffeepeek.feature.shelf.domain.model.ShelfBagStatus
import com.coffeepeek.feature.shelf.domain.repository.ShelfRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AnalyticsShelfRepositoryTest {
    private val actions = mutableListOf<String>()

    @Test fun confirmedChangesAreReportedByKindOnly() = runTest {
        val shelf = AnalyticsShelfRepository(FixedShelf(Result.success(bag)), actions::add)
        shelf.add(ShelfBagDetails(), null)
        shelf.finish("private-id", rating = 5, buyAgain = true)
        shelf.restore("private-id")
        shelf.delete("private-id")
        assertEquals(listOf("bag_added", "bag_finished", "bag_restored", "bag_deleted"), actions)
    }

    @Test fun readsMovesAndRefusedChangesAreNotReported() = runTest {
        val refused = AnalyticsShelfRepository(FixedShelf(Result.failure(IllegalStateException())), actions::add)
        refused.add(ShelfBagDetails(), null)
        refused.finish("id", null, null)
        refused.restore("id")
        refused.delete("id")
        val shelf = AnalyticsShelfRepository(FixedShelf(Result.success(bag)), actions::add)
        shelf.refresh()
        shelf.move("id", 1)
        assertEquals(emptyList(), actions)
    }

    private val bag = ShelfBag(id = "private-id", status = ShelfBagStatus.OnShelf, position = 0, photo = null, coffeeProductId = null,
        coffeeProductSlug = null, name = "Private", roasterName = null, weightGrams = null, grind = null, roastedOn = null,
        addedAtUtc = "2026-01-01T00:00:00Z", finishedAtUtc = null, rating = null, buyAgain = null)

    private class FixedShelf(private val result: Result<ShelfBag>) : ShelfRepository {
        override val shelf = flowOf<List<ShelfBag>?>(null)
        override suspend fun refresh() = result.map { listOf(it) }
        override suspend fun archive(page: Int, pageSize: Int, query: String?) = error("unused")
        override suspend fun add(details: ShelfBagDetails, card: ShelfBagCard?) = result
        override suspend fun update(id: String, details: ShelfBagDetails, card: ShelfBagCard?) = result
        override suspend fun move(id: String, toIndex: Int) = result.map { }
        override suspend fun finish(id: String, rating: Int?, buyAgain: Boolean?) = result
        override suspend fun restore(id: String, position: Int?) = result
        override suspend fun delete(id: String) = result.map { }
    }
}
