package com.coffeepeek.admin.di

import com.coffeepeek.admin.di.shop.AppShopCheckInDateFormatter
import com.coffeepeek.admin.di.shop.FeatureShopCheckInFormRenderer
import com.coffeepeek.admin.di.shop.FeatureShopDetailScreenRenderer
import com.coffeepeek.admin.di.shop.FeatureShopCheckInListScreenRenderer
import com.coffeepeek.admin.di.shop.shopBrowsingModule
import com.coffeepeek.admin.di.shop.shopCheckInModule
import com.coffeepeek.admin.di.shop.shopFavoritePickerIntent
import org.koin.core.scope.Scope
import com.coffeepeek.admin.di.collections.collectionsModule
import com.coffeepeek.admin.di.collections.collectionFavoritesModule
import com.coffeepeek.admin.di.checkinhistory.checkInHistoryModule
import com.coffeepeek.admin.di.contentreport.contentReportModule
import com.coffeepeek.admin.di.contentreport.FeatureContentReportRenderer
import com.coffeepeek.admin.di.homecheckin.homeCheckInModule
import com.coffeepeek.feature.shopreport.data.repository.createShopIssueReportRepository
import com.coffeepeek.feature.shopreport.impl.createShopReportEntry
import com.coffeepeek.feature.shop.data.repository.createShopMenuGalleryRepository
import com.coffeepeek.feature.shop.impl.createShopMenuGalleryEntry
import com.coffeepeek.admin.di.appupdate.IosAppUpdateRenderer
import com.coffeepeek.admin.di.contributions.contributionsModule
import com.coffeepeek.admin.di.contributions.featureContributionsScreenRenderer
import com.coffeepeek.admin.di.auth.iosAuthScreenRenderer
import com.coffeepeek.admin.di.community.featureCommunityScreenRenderer
import com.coffeepeek.admin.di.coffee.coffeeModule
import com.coffeepeek.admin.di.coffee.featureCoffeeScreenRenderer
import com.coffeepeek.admin.di.profile.featureAccountScreenRenderer
import com.coffeepeek.admin.di.profile.featureOwnProfileScreenRenderer
import com.coffeepeek.admin.di.profile.featurePublicProfileScreenRenderer
import com.coffeepeek.admin.di.discovery.featureDiscoveryScreenRenderer
import com.coffeepeek.admin.di.favorites.serverFavoritesModule
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.admin.di.notifications.featureNotificationsRenderer
import com.coffeepeek.admin.di.settings.featureSettingsScreenRenderer
import com.coffeepeek.admin.utils.ErrorHandler
import com.coffeepeek.admin.di.profile.profileSnapshotModule
import com.coffeepeek.admin.di.shelf.iosShelfScreenRenderer
import com.coffeepeek.admin.di.shelf.iosShelfModule
import com.coffeepeek.admin.locator.Constants

internal fun iosPlatformModules(apiBaseUrl: String = Constants.BASE_URL) = listOf(
    org.koin.dsl.module {
        single<com.coffeepeek.admin.di.shop.ShopFavoriteIntent> { shopFavoritePickerIntent(get(), get()) }
    },
    contributionsModule(),
    serverFavoritesModule(),
    coffeeModule(),
    collectionsModule(apiBaseUrl, trackPickerFavorites = true),
    collectionFavoritesModule(),
    shopBrowsingModule(),
    shopCheckInModule(AppShopCheckInDateFormatter()),
    homeCheckInModule(apiBaseUrl),
    checkInHistoryModule(apiBaseUrl),
    contentReportModule(),
    iosShelfModule(apiBaseUrl),
    profileSnapshotModule(),
)

actual fun initPlatformKoin() {
    initKoin(
        platformModules = iosPlatformModules(),
        checkInRenderers = featureCheckInRendererFactories(),
        contentReportRendererFactory = { get<FeatureContentReportRenderer>() },
        shopReportRendererFactory = ::iosShopReportRenderer,
        shopGalleryRendererFactory = ::iosShopGalleryRenderer,
        shopCheckInRendererFactory = { FeatureShopCheckInFormRenderer(get()) },
        shopDetailRendererFactory = { iosShopDetailRenderer() },
        shopCheckInListRendererFactory = { iosShopCheckInListRenderer() },
        settingsRendererFactory = { iosSettingsRenderer() },
        appUpdateRendererFactory = { IosAppUpdateRenderer(get(), get(), get()) },
        notificationsRendererFactory = { featureNotificationsRenderer(get(), get(), get()) },
        authRendererFactory = { iosAuthScreenRenderer(get(), get()) },
        checkInDetailRendererFactory = { com.coffeepeek.admin.di.community.featureCheckInDetailScreenRenderer(get(), get(), get(), get(), get(), get(), get()) },
        communityRendererFactory = { featureCommunityScreenRenderer(get(), get(), get(), get(), get(), get(), get()) },
        coffeeRendererFactory = {
            featureCoffeeScreenRenderer(get())
        },
        shelfRendererFactory = {
            iosShelfScreenRenderer()
        },
        publicProfileRendererFactory = { featurePublicProfileScreenRenderer(get(), get(), get(), get(), get(), get()) },
        ownProfileRendererFactory = { featureOwnProfileScreenRenderer(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) },
        contributionsRendererFactory = { featureContributionsScreenRenderer(get(), get(), get(), get()) },
        accountRendererFactory = { featureAccountScreenRenderer(get(), get(), get()) },
        discoveryRendererFactory = { featureDiscoveryScreenRenderer(get<ApiClients>().client, get(), get(), get(), get(), get(), get(), get(), getOrNull(), get()) },
    )
}

private fun iosShopReportRenderer(client: ApiClients) =
    FeatureShopReportScreenRenderer(createShopReportEntry(createShopIssueReportRepository(client.client)))

private fun iosShopGalleryRenderer(client: ApiClients) =
    FeatureShopMenuGalleryScreenRenderer(createShopMenuGalleryEntry(createShopMenuGalleryRepository(client.client)))

private fun Scope.iosShopDetailRenderer() =
    FeatureShopDetailScreenRenderer(sessions = get(), accounts = get(), details = get(), votes = get(),
        favorites = get(), favoriteIntent = get(), favoriteCollections = get(), checkInForm = get(),
        visibility = get(), blockActions = get())

private fun Scope.iosShopCheckInListRenderer() =
    FeatureShopCheckInListScreenRenderer(sessions = get(), accounts = get(), details = get(), votes = get(),
        visibility = get(), blockActions = get())

private fun Scope.iosSettingsRenderer() =
    featureSettingsScreenRenderer(get(), get(), get(), get(), get(), notify = ErrorHandler::showError)
