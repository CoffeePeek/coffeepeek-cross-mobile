package com.coffeepeek.admin.di.community

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import com.coffeepeek.admin.analytics.LocalAnalyticsVisible
import com.coffeepeek.admin.analytics.TrackFeedViewed
import com.coffeepeek.admin.analytics.analyticsExposure
import com.coffeepeek.admin.di.attribution.SharePlacement
import com.coffeepeek.admin.di.catalog.methodLabel
import com.coffeepeek.admin.di.discovery.PreferenceDiscoveryCity
import com.coffeepeek.admin.ui.screen.community.CommunityScreenRenderer
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.di.media.PlatformPhotoViewer
import com.coffeepeek.admin.ui.component.LocalFloatingNavClearance
import com.coffeepeek.core.designsystem.component.CoffeePeekPhotoViewerImages
import com.coffeepeek.admin.ui.component.rememberReviewDisplayDate
import com.coffeepeek.core.designsystem.component.CoffeePeekImage
import com.coffeepeek.core.media.PrefetchListPhotos
import com.coffeepeek.admin.utils.ShareHelper
import com.coffeepeek.feature.community.api.CommunityEntry
import com.coffeepeek.feature.community.api.CommunityHost
import com.coffeepeek.feature.community.api.ExposureKind
import com.coffeepeek.feature.community.impl.createCommunityEntry
import com.coffeepeek.feature.authorblocking.api.AuthorBlockActions
import com.coffeepeek.feature.authorblocking.api.AuthorVisibility
import com.coffeepeek.feature.community.api.CommunityAccount
import com.coffeepeek.feature.community.api.CommunityAnalytics
import com.coffeepeek.feature.community.api.ConsumedDrinks
import com.coffeepeek.feature.community.domain.repository.CommunityRepository
import com.coffeepeek.feature.discovery.api.EditorialCollectionsEntry
import org.koin.compose.koinInject

/** Both platforms use one migrated feed; navigation, protected media and analytics remain app-owned. */
internal class FeatureCommunityScreenRenderer(private val entry: CommunityEntry) : CommunityScreenRenderer {
    @Composable
    override fun Content(notificationsAction: @Composable () -> Unit,
        onRefreshChange: ((() -> Unit)?) -> Unit) {
        entry.Content(
            onSignIn = { Navigator.navigate(Navigator.Screen.Auth) },
            onOpenAuthor = { slug, name, avatar -> Navigator.navigate(Navigator.Screen.UserProfile(slug, name, avatar)) },
            onOpenShop = { Navigator.navigate(Navigator.Screen.ShopDetail(it)) },
            onOpenCoffee = { Navigator.navigate(Navigator.Screen.CoffeeDetail(it)) },
            onEditHome = { Navigator.navigate(Navigator.Screen.EditHomeCheckIn(it)) },
            onOpenPost = { Navigator.navigate(Navigator.Screen.CheckInDetail(it)) },
            modifier = Modifier,
            headerAction = notificationsAction,
            bottomClearance = LocalFloatingNavClearance.current,
            floatingAction = { floating ->
                DisposableEffect(floating.refresh) {
                    onRefreshChange(floating.refresh)
                    onDispose { onRefreshChange(null) }
                }
            },
        )
    }
}

internal fun communityHost() = CommunityHost(
    image = { url, highQuality, modifier, scale, onDecodedSize ->
        CoffeePeekImage(data = url, highQualityData = highQuality, contentScale = scale, modifier = modifier,
            showLoader = onDecodedSize != null, onDecodedSize = onDecodedSize)
    },
    displayDate = { rememberReviewDisplayDate(it) },
    brewMethodLabel = { it.methodLabel(it) },
    prefetchPhotos = { state, posts -> PrefetchListPhotos(state, posts) },
    photoViewer = { thumbnails, originals, index, onDismiss -> PlatformPhotoViewer(CoffeePeekPhotoViewerImages(thumbnails, originals), index, onDismiss) },
    exposure = ::communityExposure,
    feedViewed = { count, isPublic -> TrackFeedViewed(count, isPublic) },
    snackbar = { state, clearance -> CommunitySnackbar(state, clearance) },
    leaders = null,
    share = { com.coffeepeek.admin.di.attribution.AppAttribution.shareTextAction(it, SharePlacement.CheckIn) },
    postReady = { com.coffeepeek.admin.di.attribution.AttributionLoaded(it, it != null) },
    nativeCard = nativeCommunityCardRenderer(),
    storyImage = { url -> (com.coffeepeek.core.media.image.rememberImageResource(url) as? io.kamel.core.Resource.Success)?.value },
    storyScope = { communityStoryScope() },
    prepareStoryCaption = { com.coffeepeek.admin.di.attribution.AppAttribution.shareCaption(it, SharePlacement.CheckIn) },
    editorial = { CommunityEditorialSection() },
)

private fun communityExposure(modifier: Modifier, kind: ExposureKind): Modifier = when (kind) {
    ExposureKind.Feed -> modifier.analyticsExposure("feed", "feed", "feed")
    ExposureKind.ShopPost -> modifier.analyticsExposure("feed_shop_check_in", "feed", "feed")
    ExposureKind.HomePost -> modifier.analyticsExposure("feed_home_check_in", "feed", "feed")
}

@Composable
private fun CommunityEditorialSection() {
    val editorial = koinInject<EditorialCollectionsEntry>()
    val city = koinInject<PreferenceDiscoveryCity>()
    val citySlug = city.selected.collectAsState().value?.id
    editorial.DiscoverySection(
        citySlug = citySlug,
        active = LocalAnalyticsVisible.current,
        onOpenCatalog = { Navigator.navigate(Navigator.Screen.EditorialCollections(it)) },
        onOpenCollection = { Navigator.navigate(Navigator.Screen.EditorialCollection(it)) },
    )
}

@Composable
private fun communityStoryScope(): String {
    val accounts = org.koin.compose.koinInject<com.coffeepeek.core.session.SessionReader>()
    val session = accounts.observeSession().collectAsState(accounts.peekSession()).value
    return "${accounts.accountGeneration()}:${session?.userId}"
}

internal fun featureCommunityScreenRenderer(
    repository: CommunityRepository, account: CommunityAccount, analytics: CommunityAnalytics, drinks: ConsumedDrinks,
    visibility: AuthorVisibility, blockActions: AuthorBlockActions, saved: com.coffeepeek.feature.community.api.CommunitySavedPosts,
): CommunityScreenRenderer = FeatureCommunityScreenRenderer(
    createCommunityEntry(repository, account, analytics, drinks, visibility, blockActions, communityHost(), saved),
)
