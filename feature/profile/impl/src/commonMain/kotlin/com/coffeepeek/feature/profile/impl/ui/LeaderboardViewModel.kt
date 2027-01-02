package com.coffeepeek.feature.profile.impl.ui

import androidx.lifecycle.viewModelScope
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibility
import com.coffeepeek.feature.profile.domain.ActivityLeaderboardData
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardAction
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardState
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** One request at a time: a new city, period or account cancels the previous one, so a late answer never lands in another list. */
internal class LeaderboardViewModel(
    city: String?,
    private val data: ActivityLeaderboardData,
    accounts: ProfileAccountPort,
    visibility: ProfileAuthorVisibility = ProfileAuthorVisibility.None,
) : MviViewModel<LeaderboardState, LeaderboardAction, Nothing>(
    LeaderboardState(city?.trim()?.takeIf(String::isNotEmpty), visibility = visibility.current())) {
    private var request: Job? = null

    init {
        viewModelScope.launch {
            combine(accounts.observeActiveAccount(), accounts.observeCacheScope(), ::Pair).distinctUntilChanged().collect { load() }
        }
        viewModelScope.launch { visibility.observe().collect { updateState { copy(visibility = it) } } }
    }

    override suspend fun handleActionInternal(action: LeaderboardAction) {
        val before = currentState
        when (action) {
            is LeaderboardAction.SelectCity -> updateState { copy(inCity = action.inCity && city != null) }
            is LeaderboardAction.SelectPeriod -> updateState { copy(period = action.period) }
            LeaderboardAction.Retry -> if (!before.failed) return
        }
        if (currentState != before || action == LeaderboardAction.Retry) load()
    }

    private fun load() {
        request?.cancel()
        updateState { copy(board = null, failed = false) }
        val wanted = currentState
        request = viewModelScope.launch {
            val result = data.load(wanted.period, wanted.city.takeIf { wanted.inCity })
            ensureActive()
            updateState { copy(board = result.getOrNull(), failed = result.isFailure) }
        }
    }
}
