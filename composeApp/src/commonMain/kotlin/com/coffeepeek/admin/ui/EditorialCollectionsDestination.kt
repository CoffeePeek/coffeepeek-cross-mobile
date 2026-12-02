package com.coffeepeek.admin.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.coffeepeek.admin.utils.ShareHelper
import com.coffeepeek.feature.discovery.api.EditorialCollectionsEntry
import org.koin.compose.koinInject

@Composable
internal expect fun PlatformEditorialCollectionsContent(citySlug: String?, slug: String?, modifier: Modifier): Boolean

@Composable
internal fun EditorialCollectionsDestination(citySlug: String?) {
    if (PlatformEditorialCollectionsContent(citySlug, null, Modifier)) return
    koinInject<EditorialCollectionsEntry>().Catalog(citySlug, onBack = Navigator::popBack,
        onOpenCollection = { Navigator.navigate(Navigator.Screen.EditorialCollection(it)) }, modifier = Modifier)
}

@Composable
internal fun EditorialCollectionDestination(slug: String) {
    if (PlatformEditorialCollectionsContent(null, slug, Modifier)) return
    koinInject<EditorialCollectionsEntry>().Detail(slug, onBack = Navigator::popBack,
        onOpenShop = { Navigator.navigate(Navigator.Screen.ShopDetail(it)) },
        onSignIn = { Navigator.navigate(Navigator.Screen.Auth) },
        onShare = { path -> editorialCollectionShareLink(path)?.let(ShareHelper::shareText) }, modifier = Modifier)
}

internal fun editorialCollectionShareLink(path: String): String? =
    path.takeIf { it.matches(Regex("/picks/[a-z0-9]+(?:-[a-z0-9]+)*")) }?.let { "https://coffeepeek.by$it" }

internal fun NavGraphBuilder.editorialCollectionsRoutes() {
    composable<Navigator.Screen.EditorialCollections> { EditorialCollectionsDestination(it.toRoute<Navigator.Screen.EditorialCollections>().citySlug) }
    composable<Navigator.Screen.EditorialCollection> { EditorialCollectionDestination(it.toRoute<Navigator.Screen.EditorialCollection>().slug) }
}

@Composable
internal fun EditorialRootDestination(screen: Navigator.Screen) {
    when (screen) {
        is Navigator.Screen.EditorialCollections -> EditorialCollectionsDestination(screen.citySlug)
        is Navigator.Screen.EditorialCollection -> EditorialCollectionDestination(screen.slug)
        else -> error("Expected an editorial collection destination")
    }
}

internal fun Navigator.Screen.isEditorialCollectionsRoute() =
    this is Navigator.Screen.EditorialCollections || this is Navigator.Screen.EditorialCollection
