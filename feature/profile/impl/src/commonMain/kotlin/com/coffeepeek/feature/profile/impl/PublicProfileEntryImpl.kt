package com.coffeepeek.feature.profile.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.core.designsystem.component.CoffeePeekMenuBackdrop
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.api.ProfileCheckInLikes
import com.coffeepeek.feature.profile.api.ProfileAuthorActions
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibility
import com.coffeepeek.feature.profile.api.ProfileSlots
import com.coffeepeek.feature.profile.api.ProfileSnapshotStore
import com.coffeepeek.feature.profile.api.PublicCheckInsPort
import com.coffeepeek.feature.profile.api.PublicProfileEntry
import com.coffeepeek.feature.profile.domain.PublicProfileData
import com.coffeepeek.feature.profile.impl.ui.PublicProfileViewModel
import com.coffeepeek.feature.profile.impl.ui.compose.PublicProfileScreen
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The caller owns destination lifetime (destroy its ViewModelStore on removal), root navigation, sign-in and sharing; the app supplies
 * the account, author visibility, author actions and the previous-rendered pieces ([ProfileSlots]). No network client is created here.
 */
fun createPublicProfileEntry(
    data: PublicProfileData,
    checkIns: PublicCheckInsPort,
    accounts: ProfileAccountPort,
    likes: ProfileCheckInLikes,
    visibility: ProfileAuthorVisibility = ProfileAuthorVisibility.None,
    authorActions: ProfileAuthorActions = ProfileAuthorActions.None,
    slots: ProfileSlots,
    snapshots: ProfileSnapshotStore = ProfileSnapshotStore.None,
): PublicProfileEntry = PublicProfileEntryImpl(data, checkIns, accounts, likes, visibility, authorActions, slots, snapshots)

private class PublicProfileEntryImpl(
    private val data: PublicProfileData,
    private val checkIns: PublicCheckInsPort,
    private val accounts: ProfileAccountPort,
    private val likes: ProfileCheckInLikes,
    private val visibility: ProfileAuthorVisibility,
    private val authorActions: ProfileAuthorActions,
    private val slots: ProfileSlots,
    private val snapshots: ProfileSnapshotStore,
) : PublicProfileEntry {
    @OptIn(ExperimentalUuidApi::class)
    private val instanceKey = Uuid.random().toString()

    @Composable
    override fun Content(
        slug: String, nickname: String?, avatarUrl: String?, onBack: () -> Unit, onOpenShop: (String) -> Unit,
        onOpenRoaster: (String) -> Unit, onLogin: () -> Unit, onOpenUser: (String, String, String?) -> Unit,
        onShare: (String) -> Unit, onOpenLeaderboard: (String?) -> Unit, checkInsOnly: Boolean, modifier: Modifier,
    ) {
        val model = viewModel(key = "public-profile:$instanceKey:$slug") { PublicProfileViewModel(slug, data, checkIns, accounts, likes, visibility, snapshots) }
        CoffeePeekMenuBackdrop(modifier) {
            PublicProfileScreen(slug, nickname, avatarUrl, model, authorActions, slots, onBack, onOpenShop, onOpenRoaster, onLogin, onOpenUser, onShare, onOpenLeaderboard, checkInsOnly = checkInsOnly)
        }
    }
}
