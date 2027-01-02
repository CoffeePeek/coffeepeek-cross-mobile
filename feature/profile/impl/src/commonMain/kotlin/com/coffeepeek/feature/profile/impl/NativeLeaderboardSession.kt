package com.coffeepeek.feature.profile.impl

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibility
import com.coffeepeek.feature.profile.domain.ActivityLeaderboardData
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.profile.domain.LeaderboardPerson
import com.coffeepeek.feature.profile.impl.ui.LeaderboardViewModel
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardAction
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardState
import kotlinx.coroutines.flow.map

/** [people] is null while the list loads and after a failure. */
data class NativeLeaderboardSnapshot(val city: String?, val inCity: Boolean, val period: LeaderboardPeriod,
    val people: List<LeaderboardPerson>?, val mySlug: String?, val pinnedMe: LeaderboardPerson?, val failed: Boolean)

/** Presentation adapter only: the caller owns navigation and the lifetime. */
class NativeLeaderboardSession internal constructor(private val model: LeaderboardViewModel, private val dispose: () -> Unit) {
    val state = model.state.map { it.snapshot() }
    fun current() = model.state.value.snapshot()
    fun selectCity(inCity: Boolean) = model.onAction(LeaderboardAction.SelectCity(inCity))
    fun selectPeriod(period: LeaderboardPeriod) = model.onAction(LeaderboardAction.SelectPeriod(period))
    fun retry() = model.onAction(LeaderboardAction.Retry)
    fun close() = dispose()
}

fun createNativeLeaderboardSession(city: String?, data: ActivityLeaderboardData, accounts: ProfileAccountPort,
    visibility: ProfileAuthorVisibility): NativeLeaderboardSession {
    val model = LeaderboardViewModel(city, data, accounts, visibility)
    val store = ViewModelStore().apply { put("leaderboard", model) }
    return NativeLeaderboardSession(model, store::clear)
}

private fun LeaderboardState.snapshot() = NativeLeaderboardSnapshot(city, inCity, period, people, mySlug, pinnedMe, failed)
