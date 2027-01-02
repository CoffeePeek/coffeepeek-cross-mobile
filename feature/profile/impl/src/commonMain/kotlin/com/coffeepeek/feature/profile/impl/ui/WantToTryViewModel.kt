package com.coffeepeek.feature.profile.impl.ui

import androidx.lifecycle.viewModelScope
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.profile.api.ProfileWantToTryPort
import com.coffeepeek.feature.profile.impl.ui.model.WantToTryAction
import com.coffeepeek.feature.profile.impl.ui.model.WantToTryState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** The owner's plan. Rows change only when the list itself does, including after a check-in elsewhere in the app. */
internal class WantToTryViewModel(private val port: ProfileWantToTryPort) :
    MviViewModel<WantToTryState, WantToTryAction, Nothing>(WantToTryState()) {
    init {
        viewModelScope.launch {
            port.observe().catch { if (it is CancellationException) throw it else emit(Result.failure(it)) }.collect { result ->
                updateState { copy(shops = result.getOrNull() ?: shops, isLoading = false) }
            }
        }
    }

    override suspend fun handleActionInternal(action: WantToTryAction) = when (action) {
        WantToTryAction.Open -> {
            updateState { copy(isOpen = true, removeFailed = false) }
            refresh()
        }
        WantToTryAction.Close -> updateState { copy(isOpen = false) }
        WantToTryAction.Retry -> refresh()
        is WantToTryAction.Remove -> remove(action.slug)
    }

    private suspend fun refresh() {
        updateState { copy(isLoading = true) }
        try {
            port.refresh().exceptionOrNull()?.let { if (it is CancellationException) throw it }
        } finally {
            updateState { copy(isLoading = false) }
        }
    }

    private suspend fun remove(slug: String) {
        val shop = currentState.shops?.firstOrNull { it.slug == slug } ?: return
        if (slug in currentState.removing) return
        updateState { copy(removing = removing + slug, removeFailed = false) }
        try {
            val error = port.remove(shop).exceptionOrNull()
            if (error is CancellationException) throw error
            if (error != null) updateState { copy(removeFailed = true) }
        } finally {
            updateState { copy(removing = removing - slug) }
        }
    }
}
