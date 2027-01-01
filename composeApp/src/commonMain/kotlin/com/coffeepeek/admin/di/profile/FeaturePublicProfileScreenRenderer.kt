package com.coffeepeek.admin.di.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.coffeepeek.admin.di.attribution.SharePlacement
import com.coffeepeek.feature.profile.domain.PublicProfileData
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.di.media.PlatformPhotoViewer
import com.coffeepeek.core.designsystem.component.CoffeePeekPhotoViewerImages
import com.coffeepeek.admin.ui.component.rememberReviewDisplayDate
import com.coffeepeek.admin.ui.screen.profile.PublicProfileScreenRenderer
import com.coffeepeek.core.designsystem.component.CoffeePeekImage
import com.coffeepeek.core.media.PrefetchListPhotos
import com.coffeepeek.admin.utils.ShareHelper
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.api.ProfileCheckInLikes
import com.coffeepeek.feature.authorblocking.api.AuthorBlockActions
import com.coffeepeek.feature.authorblocking.api.AuthorReference
import com.coffeepeek.feature.authorblocking.api.AuthorVisibility
import com.coffeepeek.feature.profile.api.ProfileAuthor
import com.coffeepeek.feature.profile.api.ProfileAuthorActions
import com.coffeepeek.feature.profile.api.ProfileSlots
import com.coffeepeek.feature.profile.api.PublicCheckInsPort
import com.coffeepeek.feature.profile.api.ProfileSnapshotStore
import com.coffeepeek.feature.profile.api.PublicProfileEntry
import com.coffeepeek.feature.profile.impl.createPublicProfileEntry

/** Both platforms use the feature public profile; navigation and platform media stay app-owned. */
internal class FeaturePublicProfileScreenRenderer(private val entry: PublicProfileEntry) : PublicProfileScreenRenderer {
    @Composable
    override fun Content(slug: String, nickname: String?, avatarUrl: String?, checkInsOnly: Boolean) {
        entry.Content(slug, nickname, avatarUrl,
            onBack = Navigator::popBack,
            onOpenShop = { Navigator.navigate(Navigator.Screen.ShopDetail(it)) },
            onOpenRoaster = { Navigator.navigate(Navigator.Screen.RoasterDetail(it)) },
            onLogin = { Navigator.navigate(Navigator.Screen.Auth) },
            onOpenUser = { userSlug, userNickname, avatar -> Navigator.navigate(Navigator.Screen.UserProfile(userSlug, userNickname, avatar)) },
            onShare = { url -> com.coffeepeek.admin.di.attribution.AppAttribution.shareTextAction(url, SharePlacement.Profile) },
            onOpenLeaderboard = ::openLeaderboard,
            checkInsOnly = checkInsOnly, modifier = Modifier)
    }
}

internal class AppProfileAuthorActions(private val blocks: AuthorBlockActions) : ProfileAuthorActions {
    override fun requestBlock(author: ProfileAuthor) = blocks.requestBlock(author.toReference())
    override fun requestUnblock(author: ProfileAuthor) = blocks.requestUnblock(author.toReference())
}

private fun ProfileAuthor.toReference() = AuthorReference(id, slug, name, avatarUrl)

internal fun featurePublicProfileScreenRenderer(
    repository: PublicProfileData,
    checkIns: PublicCheckInsPort,
    accounts: ProfileAccountPort,
    likes: ProfileCheckInLikes,
    visibility: AuthorVisibility,
    blocks: AuthorBlockActions,
    snapshots: ProfileSnapshotStore = ProfileSnapshotStore.None,
): FeaturePublicProfileScreenRenderer {
    val slots = profileSlots()
    return FeaturePublicProfileScreenRenderer(createPublicProfileEntry(
        data = repository,
        checkIns = checkIns,
        accounts = accounts,
        likes = likes,
        visibility = AppProfileAuthorVisibility(visibility),
        authorActions = AppProfileAuthorActions(blocks),
        slots = slots,
        snapshots = snapshots,
    ))
}


/** Platform media, formatting and routing; feature-owned card content is never injected here. */
internal fun profileSlots(): ProfileSlots {
    return ProfileSlots(
        contentReady = { com.coffeepeek.admin.di.attribution.AttributionLoaded(it, it != null) },
        featuredCollection = { slug -> ProfileFeaturedCollection(slug) },
        shelfPreview = { slug, ownerView -> ProfileShelfPreview(slug, ownerView) },
        ownerCollection = { ProfileOwnerCollection() },
        onOpenOwnCollections = ::openProfileCollections,
        onOwnContributions = ::openProfileContributions,
        onOpenCoffee = { Navigator.navigate(Navigator.Screen.CoffeeDetail(it)) },
        image = { url, description, modifier -> CoffeePeekImage(data = url, modifier = modifier, contentScale = ContentScale.Crop, contentDescription = description) },
        photoViewer = { previews, originals, index, onDismiss -> PlatformPhotoViewer(CoffeePeekPhotoViewerImages(previews, originals), index, onDismiss) },
        logoImage = { url, description, modifier -> CoffeePeekImage(data = url, modifier = modifier, contentScale = ContentScale.Fit, contentDescription = description) },
        displayDate = { rememberReviewDisplayDate(it) },
        progressiveImage = { preview, detail, modifier, scale, onSize -> CoffeePeekImage(data = preview, highQualityData = detail,
            modifier = modifier, contentScale = scale, showLoader = true, onDecodedSize = onSize) },
        reportCheckIn = { Navigator.navigate(Navigator.Screen.ReportCheckIn(it)) },
        checkInMenu = { id, changed ->
            org.koin.compose.koinInject<com.coffeepeek.admin.ui.screen.community.CheckInDetailScreenRenderer>().Menu(id, changed, false)
        },
        photoPrefetch = { listState, items -> PrefetchListPhotos(listState, items) },
    )
}
