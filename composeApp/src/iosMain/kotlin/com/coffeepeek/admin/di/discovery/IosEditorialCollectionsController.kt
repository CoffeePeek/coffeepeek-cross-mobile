package com.coffeepeek.admin.di.discovery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.admin.locator.Constants
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.ui.editorialCollectionShareLink
import com.coffeepeek.admin.utils.ShareHelper
import com.coffeepeek.core.media.ImageUrlFetcher
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.discovery.impl.editorial.EditorialEvent
import com.coffeepeek.feature.discovery.impl.editorial.EditorialPlacement
import com.coffeepeek.feature.settings.api.LanguagePort
import org.koin.compose.koinInject
import platform.UIKit.UIViewController

object IosEditorialCollectionsControllers {
    private lateinit var factory: (IosEditorialCollections) -> UIViewController
    fun configure(factory: (IosEditorialCollections) -> UIViewController) { this.factory = factory }
    internal fun controller(source: IosEditorialCollections) = factory(source)
}

@Composable
internal fun iosEditorialCollectionsContent(citySlug: String?, slug: String?): () -> UIViewController {
    val sessions = koinInject<NativeEditorialCollectionsSessionFactory>()
    val accounts = koinInject<SessionReader>()
    val language = koinInject<LanguagePort>()
    val fetcher = koinInject<ImageUrlFetcher>()
    return remember(sessions, accounts, language, fetcher, citySlug, slug) {
        { IosEditorialCollectionsControllers.controller(IosEditorialCollections(
            sessions.create(if (slug == null) EditorialPlacement.Catalog else EditorialPlacement.Detail, slug),
            language, accounts, IosCatalogueMedia(fetcher, Constants.BASE_URL), citySlug,
            ::routeEditorialEvent, Navigator::popBack)) }
    }
}

internal fun routeEditorialEvent(event: EditorialEvent) {
    when (event) {
        is EditorialEvent.OpenCollection -> Navigator.navigate(Navigator.Screen.EditorialCollection(event.slug))
        is EditorialEvent.OpenCatalog -> Navigator.navigate(Navigator.Screen.EditorialCollections(event.citySlug))
        is EditorialEvent.OpenShop -> Navigator.navigate(Navigator.Screen.ShopDetail(event.slug))
        EditorialEvent.SignIn -> Navigator.navigate(Navigator.Screen.Auth)
        is EditorialEvent.Share -> editorialCollectionShareLink(event.canonicalPath)?.let(ShareHelper::shareText)
    }
}
