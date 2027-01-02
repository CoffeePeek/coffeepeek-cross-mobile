package com.coffeepeek.feature.profile.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.core.designsystem.component.CoffeePeekMenuBackdrop
import com.coffeepeek.feature.profile.api.LeaderboardEntry
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibility
import com.coffeepeek.feature.profile.api.ProfileImage
import com.coffeepeek.feature.profile.domain.ActivityLeaderboardData
import com.coffeepeek.feature.profile.impl.ui.LeaderboardViewModel
import com.coffeepeek.feature.profile.impl.ui.compose.LeaderboardScreen

/** The caller owns the destination lifetime and navigation; [image] is the app's picture loader. */
fun createLeaderboardEntry(data: ActivityLeaderboardData, accounts: ProfileAccountPort, visibility: ProfileAuthorVisibility,
    image: ProfileImage): LeaderboardEntry = LeaderboardEntryImpl(data, accounts, visibility, image)

private class LeaderboardEntryImpl(private val data: ActivityLeaderboardData, private val accounts: ProfileAccountPort,
    private val visibility: ProfileAuthorVisibility, private val image: ProfileImage) : LeaderboardEntry {
    @Composable
    override fun Content(city: String?, onBack: () -> Unit, onOpenUser: (String, String, String?) -> Unit, modifier: Modifier) {
        val model = viewModel(key = "leaderboard:${city.orEmpty()}") { LeaderboardViewModel(city, data, accounts, visibility) }
        CoffeePeekMenuBackdrop(modifier) { LeaderboardScreen(model, image, onBack, onOpenUser) }
    }
}
