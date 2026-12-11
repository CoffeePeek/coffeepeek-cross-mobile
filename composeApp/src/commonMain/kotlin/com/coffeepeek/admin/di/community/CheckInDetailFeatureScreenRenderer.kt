package com.coffeepeek.admin.di.community

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.admin.ui.screen.community.CheckInDetailScreenRenderer
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.feature.authorblocking.api.AuthorBlockActions
import com.coffeepeek.feature.authorblocking.api.AuthorVisibility
import com.coffeepeek.feature.community.api.CommunityAnalytics
import com.coffeepeek.feature.community.api.ConsumedDrinks
import com.coffeepeek.feature.community.api.CommunityAccount
import com.coffeepeek.feature.community.api.CommunityPostEntry
import com.coffeepeek.feature.community.api.CommunitySavedPosts
import com.coffeepeek.feature.community.domain.repository.CommunityRepository
import com.coffeepeek.feature.community.impl.createCommunityPostEntry

/** Opens shared post links in the migrated entry, with the feed's images, dates and photo viewer. */
internal class FeatureCheckInDetailScreenRenderer(private val entry: CommunityPostEntry) : CheckInDetailScreenRenderer {
    @Composable
    override fun Menu(id: String, onChanged: () -> Unit, initiallyOpen: Boolean) {
        entry.Menu(id, { Navigator.navigate(Navigator.Screen.EditHomeCheckIn(it)) },
            { Navigator.navigate(Navigator.Screen.Auth) }, onChanged, initiallyOpen)
    }

    @Composable
    override fun Content(id: String) {
        entry.Content(
            postId = id,
            onBack = Navigator::popBack,
            onSignIn = { Navigator.navigate(Navigator.Screen.Auth) },
            onOpenAuthor = { slug, name, avatar -> Navigator.navigate(Navigator.Screen.UserProfile(slug, name, avatar)) },
            onOpenShop = { Navigator.navigate(Navigator.Screen.ShopDetail(it)) },
            onEditHome = { Navigator.navigate(Navigator.Screen.EditHomeCheckIn(it)) },
            onOpenCoffee = { Navigator.navigate(Navigator.Screen.CoffeeDetail(it)) },
            modifier = Modifier,
        )
    }
}

internal fun featureCheckInDetailScreenRenderer(
    analytics: CommunityAnalytics, drinks: ConsumedDrinks,
    repository: CommunityRepository, account: CommunityAccount, visibility: AuthorVisibility, blockActions: AuthorBlockActions,
    saved: CommunitySavedPosts,
): CheckInDetailScreenRenderer = FeatureCheckInDetailScreenRenderer(
    createCommunityPostEntry(repository, account, visibility, blockActions, communityHost(), analytics, drinks, saved),
)
