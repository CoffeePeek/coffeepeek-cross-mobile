package com.coffeepeek.feature.ownership.impl.ui.compose.model

import com.coffeepeek.feature.ownership.domain.model.*

internal enum class ShelfCommand { Open, Close, Reload, Save, Query, Search, Next, Add, Toggle, Remove }

internal data class OwnerShelfState(
    val shopId: String, val title: String, val original: ShopShelf? = null,
    val items: List<ShopPack> = original?.items.orEmpty(),
    val busy: Boolean = false, val loading: Boolean = false, val problem: OwnershipProblem? = null,
    val saved: Boolean = false, val query: String = "", val page: Int = 0,
    val candidates: List<ShopPack> = emptyList(), val searching: Boolean = false,
    val searchFailed: Boolean = false, val hasNext: Boolean = false,
) {
    val loaded get() = original != null
    val searched get() = page > 0
    val dirty get() = original != null && items.associate { it.key to it.available } != original.items.associate { it.key to it.available }
    val editable get() = loaded && !busy && !loading && problem != OwnershipProblem.Conflict
    val results get() = candidates.filterNot { pack -> items.any { it.key == pack.key } }

    fun edit(action: OwnershipAction.Shelf): OwnerShelfState {
        val updated = when (action.command) {
            ShelfCommand.Add -> {
                val pack = results.firstOrNull { it.key == action.value } ?: return this
                if (items.size >= ShopShelf.LIMIT) return copy(problem = OwnershipProblem.Validation, saved = false)
                items + pack
            }
            ShelfCommand.Toggle -> items.map { if (it.key == action.value) it.copy(available = !it.available) else it }
            ShelfCommand.Remove -> items.filterNot { it.key == action.value }
            else -> return this
        }
        return copy(items = updated, saved = false, problem = null)
    }
}
