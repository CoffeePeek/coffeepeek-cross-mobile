package com.coffeepeek.feature.profile.impl.ui.compose

import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileConnectionCounts
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileStatCards
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileStatDestinations
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.api.OwnProfile
import com.coffeepeek.feature.profile.api.OwnProfileHistory
import com.coffeepeek.feature.profile.api.OwnProfileSlots
import com.coffeepeek.feature.profile.api.ProfileAuthor
import com.coffeepeek.feature.profile.api.ProfileContribution
import com.coffeepeek.feature.profile.api.ProfileSlots
import com.coffeepeek.feature.profile.domain.PublicProfileStats
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileLoadingSkeleton
import com.coffeepeek.feature.profile.impl.ui.compose.component.PublicProfileHeader
import com.coffeepeek.feature.profile.impl.ui.model.OwnProfileState
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Owner presentation when a public profile address has not been configured. */
@Composable
internal fun OwnProfileFallbackScreen(
    state: OwnProfileState, slots: OwnProfileSlots, callbacks: OwnProfileCallbacks,
    actions: @Composable () -> Unit, bottomPadding: Dp, onRetry: () -> Unit,
) {
    var photo by remember(state.profile?.email, state.profile?.avatarUrl) { mutableStateOf<String?>(null) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets(0)) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            OwnProfileFallbackTopBar(state.isLoggedIn, actions)
            when {
                state.isLoading && state.profile == null -> ProfileLoadingSkeleton()
                state.profile != null -> OwnProfileFallbackContent(state, slots, callbacks, bottomPadding, onRetry) { photo = it }
            }
        }
    }
    photo?.let { url -> slots.shared.photoViewer(listOf(url), listOf(url), 0) { photo = null } }
}

@Composable
private fun OwnProfileFallbackTopBar(signedIn: Boolean, actions: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(48.dp), contentAlignment = Alignment.CenterStart) {
        Text(stringResource(Res.string.profile_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (signedIn) Box(Modifier.align(Alignment.CenterEnd)) { actions() }
    }
}

@Composable
private fun OwnProfileFallbackContent(
    state: OwnProfileState, slots: OwnProfileSlots, callbacks: OwnProfileCallbacks,
    bottomPadding: Dp, onRetry: () -> Unit, onPhoto: (String) -> Unit,
) {
    val profile = state.profile ?: return
    slots.history(ProfileAuthor(null, null, profile.userName, profile.avatarUrl)) { history ->
    ProfileContentTabs(
        stateKey = "own:${profile.email}",
        checkIns = {},
        collections = {
            slots.favoritesPreview(callbacks.openShop, callbacks.openRoaster) {}
        },
        shelf = { OwnProfileFallbackShelf(callbacks.editProfile) },
        onOpenCollections = callbacks.openFavorites,
        modifier = Modifier.fillMaxSize(), ownerShelf = slots.shelf, ownerHistory = history, bottomPadding = bottomPadding,
        ownerCollections = slots.collectionsRequest,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) { OwnProfileFallbackHeader(profile, slots, onPhoto) }
            ProfileStatCards(profile.fallbackStats(), favorites = null, destinations = ProfileStatDestinations(
                shops = { callbacks.openContributions(ProfileContribution.Shops) },
                roasters = { callbacks.openContributions(ProfileContribution.Roasters) }))
            Box(Modifier.padding(horizontal = 16.dp)) { history.calendar() }
        }
    }
    }
}

@Composable
private fun OwnProfileFallbackHeader(
    profile: OwnProfile, slots: OwnProfileSlots, onPhoto: (String) -> Unit,
) {
    PublicProfileHeader(
        nickname = profile.userName, avatarUrl = profile.avatarUrl, about = profile.about, image = slots.shared.image,
        stats = profile.fallbackStats(), connections = ProfileConnectionCounts(),
        onAvatarClick = { profile.avatarUrl?.let(onPhoto) },
    )
}

private fun OwnProfile.fallbackStats() = PublicProfileStats(checkInCount, addedShopsCount, addedRoastersCount, followersCount)

@Composable
private fun OwnProfileFallbackShelf(onEditProfile: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.profile_shelf_address_required), color = MaterialTheme.colorScheme.onSurfaceVariant)
        CoffeePeekTextButton(onEditProfile) { Text(stringResource(Res.string.profile_edit)) }
    }
}

@Composable
private fun OwnProfileFallbackPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val shared = ProfileSlots(image = { _, _, _ -> }, photoViewer = { _, _, _, _ -> }, photoPrefetch = { _, _ -> })
    val slots = OwnProfileSlots(shared, favoritesPreview = { _, _, header -> header() },
        history = { _, content -> content(OwnProfileHistory({}, { header -> header() }, 0)) }, loadError = {})
    val callbacks = OwnProfileCallbacks({}, {}, {}, {}, { _, _, _ -> }, {}, {}, {}, {})
    val profile = OwnProfile("CoffeePeek", "preview@example.com", null, null, 0, 0, 0, 0, null)
    OwnProfileFallbackScreen(OwnProfileState(isLoggedIn = true, profile = profile, isLoading = false), slots, callbacks,
        actions = { OwnProfileActions({}, {}, {}, {}) }, bottomPadding = 20.dp, onRetry = {})
}

@Preview @Composable private fun OwnProfileFallbackLightPreview() = OwnProfileFallbackPreview(false)
@Preview @Composable private fun OwnProfileFallbackDarkPreview() = OwnProfileFallbackPreview(true)
