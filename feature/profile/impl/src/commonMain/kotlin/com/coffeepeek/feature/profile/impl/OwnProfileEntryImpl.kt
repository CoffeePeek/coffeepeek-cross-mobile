package com.coffeepeek.feature.profile.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.feature.profile.api.OwnProfileEntry
import com.coffeepeek.feature.profile.api.OwnProfileSlots
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.api.ProfileCheckInLikes
import com.coffeepeek.feature.profile.api.ProfileAuthorActions
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibility
import com.coffeepeek.feature.profile.api.ProfileContribution
import com.coffeepeek.feature.profile.api.ProfileSignOutPort
import com.coffeepeek.feature.profile.api.ProfileWantToTryPort
import com.coffeepeek.feature.profile.api.ProfileSnapshotStore
import com.coffeepeek.feature.profile.api.PublicCheckInsPort
import com.coffeepeek.feature.profile.domain.PublicProfileData
import com.coffeepeek.feature.profile.impl.ui.OwnProfileViewModel
import com.coffeepeek.feature.profile.impl.ui.PublicProfileViewModel
import com.coffeepeek.feature.profile.impl.ui.WantToTryViewModel
import com.coffeepeek.feature.profile.impl.ui.compose.GuestProfileScreen
import com.coffeepeek.feature.profile.impl.ui.compose.OwnProfileScreen
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The Profile tab. Caller owns the tab's ViewModel-store lifetime, navigation, sign-in and the floating bar clearance; the app supplies
 * the account, sign-out, author visibility and actions, and the previous-rendered pieces ([OwnProfileSlots]).
 */
fun createOwnProfileEntry(
    data: PublicProfileData,
    checkIns: PublicCheckInsPort,
    accounts: ProfileAccountPort,
    likes: ProfileCheckInLikes,
    signOut: ProfileSignOutPort,
    wantToTry: ProfileWantToTryPort,
    visibility: ProfileAuthorVisibility = ProfileAuthorVisibility.None,
    authorActions: ProfileAuthorActions = ProfileAuthorActions.None,
    slots: OwnProfileSlots,
    snapshots: ProfileSnapshotStore = ProfileSnapshotStore.None,
): OwnProfileEntry {
    return OwnProfileEntryImpl(data, checkIns, accounts, likes, signOut, wantToTry, visibility, authorActions, slots, snapshots)
}

private class OwnProfileEntryImpl(
    private val data: PublicProfileData,
    private val checkIns: PublicCheckInsPort,
    private val accounts: ProfileAccountPort,
    private val likes: ProfileCheckInLikes,
    private val signOut: ProfileSignOutPort,
    private val wantToTry: ProfileWantToTryPort,
    private val visibility: ProfileAuthorVisibility,
    private val authorActions: ProfileAuthorActions,
    private val slots: OwnProfileSlots,
    private val snapshots: ProfileSnapshotStore,
) : OwnProfileEntry {
    @OptIn(ExperimentalUuidApi::class)
    private val instanceKey = Uuid.random().toString()

    @Composable
    override fun GuestContent(bottomClearance: Dp, accountPrompt: @Composable () -> Unit) =
        GuestProfileScreen(bottomClearance, accountPrompt)

    @Composable
    override fun Content(
        onEditProfile: () -> Unit, onOpenShop: (String) -> Unit, onOpenRoaster: (String) -> Unit, onLogin: () -> Unit,
        onOpenUser: (String, String, String?) -> Unit, onOpenFavorites: () -> Unit,
        onOpenContributions: (ProfileContribution) -> Unit, onOpenBlockedAuthors: () -> Unit,
        onOpenLeaderboard: (String?) -> Unit, modifier: Modifier, bottomClearance: Dp,
    ) {
        val model = viewModel(key = "own-profile:$instanceKey") { OwnProfileViewModel(accounts, signOut) }
        OwnProfileScreen(
            vm = model,
            publicModel = { slug -> viewModel(key = "own-public:$instanceKey:$slug") { PublicProfileViewModel(slug, data, checkIns, accounts, likes, visibility, snapshots, includeCheckIns = false) } },
            wantToTryModel = { slug -> viewModel(key = "own-want-to-try:$instanceKey:$slug") { WantToTryViewModel(wantToTry) } },
            authorActions = authorActions, slots = slots, bottomClearance = bottomClearance,
            onEditProfile = onEditProfile, onOpenShop = onOpenShop, onOpenRoaster = onOpenRoaster, onLogin = onLogin,
            onOpenUser = onOpenUser, onOpenFavorites = onOpenFavorites,
            onOpenContributions = onOpenContributions,
            onOpenBlockedAuthors = onOpenBlockedAuthors, onOpenLeaderboard = onOpenLeaderboard,
        )
    }
}
