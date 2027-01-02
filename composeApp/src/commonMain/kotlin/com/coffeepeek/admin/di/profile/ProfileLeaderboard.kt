package com.coffeepeek.admin.di.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.feature.authorblocking.api.AuthorVisibility
import com.coffeepeek.feature.profile.api.LeaderboardEntry
import com.coffeepeek.feature.profile.data.createActivityLeaderboardData
import com.coffeepeek.feature.profile.domain.ActivityLeaderboardData
import com.coffeepeek.feature.profile.impl.createLeaderboardEntry
import org.koin.compose.koinInject
import org.koin.dsl.module

internal fun profileLeaderboardModule() = module {
    single<ActivityLeaderboardData> { createActivityLeaderboardData(get<ApiClients>().client) }
    single<LeaderboardEntry> {
        createLeaderboardEntry(get(), get(), AppProfileAuthorVisibility(get<AuthorVisibility>()), profileSlots().image)
    }
}

internal fun openLeaderboard(city: String?) = Navigator.navigate(Navigator.Screen.Leaderboard(city))

@Composable
internal fun LeaderboardRoute(screen: Navigator.Screen.Leaderboard) {
    koinInject<LeaderboardEntry>().Content(screen.city, onBack = Navigator::popBack,
        onOpenUser = { slug, nickname, avatar -> Navigator.navigate(Navigator.Screen.UserProfile(slug, nickname, avatar)) },
        modifier = Modifier)
}
