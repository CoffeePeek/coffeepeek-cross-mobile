package com.coffeepeek.feature.profile.impl.ui.compose

import androidx.compose.foundation.layout.Box
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileConnectionCounts
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileStatCards
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileStatDestinations
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekFilledButton
import com.coffeepeek.core.designsystem.component.CoffeePeekDestructiveConfirmationSheet
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.feature.profile.api.ProfileAuthor
import com.coffeepeek.feature.profile.api.ProfileAuthorActions
import com.coffeepeek.feature.profile.api.ProfileContribution
import com.coffeepeek.feature.profile.api.ProfileSlots
import com.coffeepeek.feature.profile.domain.PublicProfile
import com.coffeepeek.feature.profile.domain.PublicProfileConnectionKind
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.ui.compose.component.InlineProfileError
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileCheckInCalendar
import com.coffeepeek.feature.profile.impl.ui.compose.component.ProfileLoadingSkeleton
import com.coffeepeek.feature.profile.impl.ui.compose.component.PublicProfileHeader
import com.coffeepeek.feature.profile.impl.ui.model.PublicProfileAction
import com.coffeepeek.feature.profile.impl.ui.model.PublicProfileError
import com.coffeepeek.feature.profile.impl.ui.model.PublicProfileState

@Composable
internal fun PublicProfileBody(state: PublicProfileState, visibilityPending: Boolean, viewingOwn: Boolean,
    authorActions: ProfileAuthorActions, slots: ProfileSlots, callbacks: PublicProfileCallbacks, own: OwnProfileExtras?) {
    val profile = state.profile
    val canFollow = !viewingOwn && !visibilityPending && profile?.isBlockedByViewer == false &&
        !state.isLoading && !state.isFollowLoading
    var confirmUnfollow by remember(profile?.authorId, profile?.slug, state.isSignedIn, state.isFollowing, canFollow) {
        mutableStateOf(false)
    }
    val onFollow: () -> Unit = {
        if (canFollow) {
            if (state.isFollowing) confirmUnfollow = true
            else callbacks.onAction(PublicProfileAction.ToggleFollow)
        }
    }
    when {
        profile == null -> PublicProfileUnavailable(state, visibilityPending) { callbacks.onAction(PublicProfileAction.Refresh) }
        profile.isBlockedByViewer -> PublicProfileBlocked(profile, authorActions)
        else -> PublicProfileLoadedContent(state, profile, viewingOwn, authorActions, slots, callbacks, own, onFollow)
    }
    if (confirmUnfollow && canFollow && state.isFollowing && profile != null) {
        CoffeePeekDestructiveConfirmationSheet(
            title = stringResource(Res.string.profile_unfollow_confirm_title, profile.nickname.trimStart('@')),
            message = stringResource(Res.string.profile_unfollow_confirm_message),
            confirmLabel = stringResource(Res.string.profile_unfollow),
            cancelLabel = stringResource(Res.string.profile_cancel),
            onConfirm = {
                if (confirmUnfollow) {
                    confirmUnfollow = false
                    callbacks.onAction(PublicProfileAction.ToggleFollow)
                }
            },
            onDismiss = { confirmUnfollow = false },
        )
    }
}
@Composable
private fun PublicProfileUnavailable(state: PublicProfileState, visibilityPending: Boolean, onRetry: () -> Unit) {
    if (state.isLoading || visibilityPending) {
        ProfileLoadingSkeleton()
    }
}

@Composable
internal fun PublicProfileBlocked(profile: PublicProfile, authorActions: ProfileAuthorActions) {
    val author = ProfileAuthor(profile.authorId, profile.slug, profile.nickname, profile.avatarUrl)
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CoffeePeekIcon(CoffeePeekIcons.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp))
        Text(stringResource(Res.string.profile_blocked_title), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(stringResource(Res.string.profile_blocked_message, profile.nickname), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        CoffeePeekFilledButton({ authorActions.requestUnblock(author) }) { Text(stringResource(Res.string.profile_unblock)) }
    }
}

@Composable
private fun PublicProfileLoadedContent(state: PublicProfileState, profile: PublicProfile, viewingOwn: Boolean,
    authorActions: ProfileAuthorActions, slots: ProfileSlots, callbacks: PublicProfileCallbacks, own: OwnProfileExtras?,
    onFollow: () -> Unit) {
    val checkInList = rememberLazyListState()
    ProfileContentTabs(
        profile.slug,
        checkIns = {},
        checkInsList = { modifier, header ->
            PublicProfileCheckInsTab(state, viewingOwn, authorActions, slots, callbacks,
                checkInList, modifier, own?.bottomContentPadding ?: 20.dp, header)
        },
        collections = { PublicProfileCollections(profile, viewingOwn, slots, own) },
        onOpenCollections = own?.onOpenFavorites ?: slots.onOpenOwnCollections.takeIf { viewingOwn },
        shelf = { slots.shelfPreview(profile.slug, viewingOwn) },
        modifier = Modifier.fillMaxSize().then(if (own == null) Modifier.navigationBarsPadding() else Modifier),
        ownerShelf = own?.shelf, ownerHistory = own?.history, bottomPadding = own?.bottomContentPadding ?: 20.dp,
        ownerCollections = own?.collectionsRequest,
    ) { selectCheckIns ->
        PublicProfileOverview(state, profile, viewingOwn, slots, callbacks, own, onFollow, selectCheckIns)
    }
}

@Composable
private fun PublicProfileOverview(state: PublicProfileState, profile: PublicProfile, viewingOwn: Boolean,
    slots: ProfileSlots, callbacks: PublicProfileCallbacks, own: OwnProfileExtras?, onFollow: () -> Unit,
    selectCheckIns: () -> Unit) {
    Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PublicProfileIdentity(state, profile, viewingOwn, slots, callbacks, onFollow)
            PublicProfileRefreshErrors(state, viewingOwn, callbacks.onAction, onFollow)
        }
        // Edge to edge, so the row visibly continues past the screen.
        ProfileStatCards(profile.stats.copy(wantToTry = own?.wantToTry ?: profile.stats.wantToTry), state.favoritesCount, city = profile.city,
            destinations = statDestinations(viewingOwn, slots, own, callbacks, profile.city), ownRank = viewingOwn)
        Box(Modifier.padding(horizontal = 16.dp)) {
            if (own != null) own.history.calendar()
            else ProfileCheckInCalendar(state, profile, slots.image, callbacks.onAction) { date ->
                callbacks.onAction(PublicProfileAction.SelectCheckInDate(date))
                if (date != null) selectCheckIns()
            }
        }
    }
}

private fun statDestinations(viewingOwn: Boolean, slots: ProfileSlots, own: OwnProfileExtras?, callbacks: PublicProfileCallbacks,
    city: String?): ProfileStatDestinations {
    val openRank = { callbacks.onOpenLeaderboard(city) }
    if (!viewingOwn) return ProfileStatDestinations(streak = callbacks.onOpenStreak, rank = openRank)
    val contributions = own?.onOpenContributions ?: slots.onOwnContributions
    return ProfileStatDestinations(own?.onOpenFavorites ?: slots.onOpenOwnCollections,
        { contributions(ProfileContribution.Shops) }, { contributions(ProfileContribution.Roasters) }, own?.onOpenWantToTry,
        callbacks.onOpenStreak, openRank)
}

@Composable
private fun PublicProfileIdentity(state: PublicProfileState, profile: PublicProfile, viewingOwn: Boolean,
    slots: ProfileSlots, callbacks: PublicProfileCallbacks, onFollow: () -> Unit) {
    fun open(kind: PublicProfileConnectionKind): () -> Unit = { callbacks.onAction(PublicProfileAction.OpenConnections(kind)) }
    PublicProfileHeader(profile.nickname, profile.avatarUrl, profile.about, slots.image, profile.stats,
        ProfileConnectionCounts(state.followingCount, open(PublicProfileConnectionKind.Followers),
            open(PublicProfileConnectionKind.Following)),
        city = profile.city, socialLinks = profile.socialLinks,
        isFollowing = state.isFollowing, followEnabled = !state.isFollowLoading && !state.isLoading,
        onFollow = onFollow.takeUnless { viewingOwn },
        onAvatarClick = { profile.avatarUrl?.let { callbacks.onPhotoClick(listOf(it), listOf(it), 0) } })
}

@Composable
private fun PublicProfileRefreshErrors(state: PublicProfileState, viewingOwn: Boolean, onAction: (PublicProfileAction) -> Unit,
    onFollow: () -> Unit) {
    if (!viewingOwn && state.followError != null)
        InlineProfileError(stringResource(Res.string.profile_follow_failed), onRetry = onFollow)
}

@Composable
private fun PublicProfileCollections(profile: PublicProfile, viewingOwn: Boolean, slots: ProfileSlots, own: OwnProfileExtras?) {
    when {
        own != null -> own.favoritesPreview {}
        viewingOwn -> slots.ownerCollection()
        else -> slots.featuredCollection(profile.slug)
    }
}
