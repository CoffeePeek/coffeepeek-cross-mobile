package com.coffeepeek.admin.di.discovery

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.locator.Constants
import com.coffeepeek.admin.analytics.analyticsExposure
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.feature.discovery.api.*
import com.coffeepeek.feature.discovery.data.repository.createEditorialCollectionsRepository
import com.coffeepeek.feature.discovery.domain.model.CityEntry
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository
import com.coffeepeek.feature.discovery.impl.editorial.createEditorialCollectionsEntry
import com.coffeepeek.feature.discovery.impl.editorial.createNativeEditorialCollectionsSession
import org.koin.core.module.Module
import org.koin.core.scope.Scope

internal fun Module.editorialCollectionsBindings() {
    single<EditorialCollectionsRepository> { createEditorialCollectionsRepository(get<ApiClients>().plainClient, Constants.BASE_URL) }
    single<EditorialCollectionsEntry> {
        createEditorialCollectionsEntry(get(), AppDiscoveryFavorites(get(), get()), SessionDiscoveryAccount(get()),
            AppEditorialCollectionsAnalytics(), editorialCollectionsHost(), editorialCities(), discoveryHost())
    }
    single<NativeEditorialCollectionsSessionFactory> {
        val repository = get<EditorialCollectionsRepository>()
        val favorites = AppDiscoveryFavorites(get(), get())
        val account = SessionDiscoveryAccount(get())
        val cities = editorialCities()
        NativeEditorialCollectionsSessionFactory { placement, slug ->
            createNativeEditorialCollectionsSession(repository, favorites, account, placement, slug, AppEditorialCollectionsAnalytics(), cities)
        }
    }
}

private fun Scope.editorialCities(): suspend () -> Result<List<CityEntry>> {
    val catalog = get<PublicDiscoveryCatalogs>()
    return { catalog.cities().map { rows -> rows.map { CityEntry(it.id, it.name) } } }
}

private fun editorialCollectionsHost() = EditorialCollectionsHost(
    exposure = ::editorialExposure,
    contentReady = { path, loaded -> com.coffeepeek.admin.di.attribution.AttributionLoaded(path, loaded) },
)

private fun editorialExposure(modifier: Modifier, exposure: EditorialExposure): Modifier = modifier.composed {
    val page = Analytics.service?.state?.collectAsState()?.value?.page
    val placement = if (exposure.placement == "feed") "discovery" else "editorial_collections"
    analyticsExposure("editorial_collections", placement, editorialExposurePage(page, exposure.placement))
}

internal fun editorialExposurePage(currentPage: String?, placement: String): String =
    currentPage?.takeIf { it in setOf("feed", "discovery", "editorial_collections") }
        ?: if (placement == "feed") "discovery" else "editorial_collections"
