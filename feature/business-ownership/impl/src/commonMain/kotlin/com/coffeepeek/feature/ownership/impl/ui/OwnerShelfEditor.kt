package com.coffeepeek.feature.ownership.impl.ui

import com.coffeepeek.feature.ownership.domain.model.*
import com.coffeepeek.feature.ownership.domain.repository.BusinessOwnershipRepository
import com.coffeepeek.feature.ownership.impl.ui.compose.model.*
import kotlinx.coroutines.*

/** Lives with the ownership view model. Its requests are children of the initiating action. */
internal class OwnerShelfEditor(
    private val repository: BusinessOwnershipRepository,
    private val account: OwnershipAccount,
    private val snapshot: () -> OwnershipState,
    private val render: (OwnerShelfState?) -> Unit,
) {
    private var request: Job? = null
    private var search: Job? = null

    suspend fun handle(action: OwnershipAction.Shelf) {
        val state = snapshot()
        if (state.generation != action.generation || state.account == null || state.account != account.current()) return
        val shop = state.shops.firstOrNull { it.id == action.shopId && it.kind == BusinessKind.CoffeeShop } ?: return
        val shelf = state.shelf
        if (shelf == null) {
            if (action.command == ShelfCommand.Open) fetch(OwnerShelfState(shop.id, shop.name), false)
            return
        }
        if (shelf.shopId != shop.id || shelf.busy) return
        when {
            action.command == ShelfCommand.Close -> close()
            action.command == ShelfCommand.Reload && !shelf.loading -> fetch(OwnerShelfState(shop.id, shop.name), false)
            !shelf.editable -> return
            action.command == ShelfCommand.Save && shelf.dirty -> fetch(shelf, true)
            action.command == ShelfCommand.Query -> query(shelf, action.value)
            action.command == ShelfCommand.Search -> find(shelf, 1)
            action.command == ShelfCommand.Next && shelf.hasNext -> find(shelf, shelf.page + 1)
            else -> render(shelf.edit(action))
        }
    }

    private fun close() {
        request?.cancel()
        search?.cancel()
        render(null)
    }

    private suspend fun fetch(shelf: OwnerShelfState, save: Boolean) {
        request = currentCoroutineContext().job
        search?.cancel()
        val pending = shelf.copy(loading = !save, busy = save, searching = false, problem = null)
        render(pending)
        val result = if (save) repository.shelf.replace(shelf.shopId, checkNotNull(shelf.original).copy(items = shelf.items))
            else repository.shelf.read(shelf.shopId)
        if (!active(shelf)) return
        result.fold(
            onSuccess = { render(OwnerShelfState(shelf.shopId, shelf.title, it, saved = save)) },
            onFailure = { fail(pending, it) },
        )
    }

    private fun fail(shelf: OwnerShelfState, failure: Throwable) {
        if (failure is CancellationException) throw failure
        val problem = (failure as? OwnershipFailure)?.problem ?: OwnershipProblem.Unavailable
        if (problem == OwnershipProblem.SignedOut || problem == OwnershipProblem.NotFound) {
            search?.cancel()
            render(OwnerShelfState(shelf.shopId, shelf.title, problem = problem))
        } else render(shelf.copy(loading = false, busy = false, problem = problem))
    }

    private fun query(shelf: OwnerShelfState, value: String) {
        search?.cancel()
        render(shelf.copy(query = value.take(100), candidates = emptyList(), page = 0,
            hasNext = false, searching = false, searchFailed = false))
    }

    private suspend fun find(shelf: OwnerShelfState, page: Int) {
        if (shelf.searching) return
        search = currentCoroutineContext().job
        render(shelf.copy(searching = true, searchFailed = false))
        val response = repository.shelf.search(shelf.query.trim(), page)
        if (!active(shelf)) return
        val current = snapshot().shelf ?: return
        val result = response.getOrElse {
            if (it is CancellationException) throw it
            if ((it as? OwnershipFailure)?.problem == OwnershipProblem.SignedOut) fail(current, it)
            else render(current.copy(searching = false, searchFailed = true))
            return
        }
        val packs = if (page == 1) result.items else current.candidates + result.items
        render(current.copy(searching = false, page = page, hasNext = result.hasNext,
            candidates = packs.distinctBy { it.key }))
    }

    private suspend fun active(shelf: OwnerShelfState): Boolean {
        currentCoroutineContext().ensureActive()
        val state = snapshot()
        return state.shelf?.shopId == shelf.shopId && state.account != null && state.account == account.current()
    }
}
