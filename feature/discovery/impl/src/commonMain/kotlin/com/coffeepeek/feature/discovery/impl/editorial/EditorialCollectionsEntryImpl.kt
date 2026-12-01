package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.feature.discovery.api.*
import com.coffeepeek.feature.discovery.domain.model.CityEntry
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository

fun createEditorialCollectionsEntry(
    repository: EditorialCollectionsRepository, favorites: DiscoveryFavorites, account: DiscoveryAccount,
    analytics: EditorialCollectionsAnalytics = NoEditorialCollectionsAnalytics,
    host: EditorialCollectionsHost = EditorialCollectionsHost(),
    cities: suspend () -> Result<List<CityEntry>> = { Result.success(emptyList()) },
    discoveryHost: DiscoveryHost = DiscoveryHost(),
): EditorialCollectionsEntry {
    return EditorialCollectionsEntryImpl(repository, favorites, account, analytics, host, cities, discoveryHost)
}

private class EditorialCollectionsEntryImpl(
    private val repository: EditorialCollectionsRepository,
    private val favorites: DiscoveryFavorites,
    private val account: DiscoveryAccount,
    private val analytics: EditorialCollectionsAnalytics,
    private val host: EditorialCollectionsHost,
    private val cities: suspend () -> Result<List<CityEntry>>,
    private val discoveryHost: DiscoveryHost,
) : EditorialCollectionsEntry {
    @Composable
    override fun DiscoverySection(
        citySlug: String?, active: Boolean, refreshing: Boolean,
        onOpenCatalog: (String?) -> Unit, onOpenCollection: (String) -> Unit, modifier: Modifier, refreshRevision: Long,
    ) {
        val model = model(EditorialPlacement.Feed)
        val state by model.state.collectAsStateWithLifecycle()
        EditorialLifecycleEffect(model, citySlug, active)
        EditorialRefreshEffect(model, active, refreshing, refreshRevision)
        EditorialNavigationEffect(model) { event ->
            when (event) {
                is EditorialEvent.OpenCatalog -> onOpenCatalog(event.citySlug)
                is EditorialEvent.OpenCollection -> onOpenCollection(event.slug)
                else -> Unit
            }
        }
        if (active) EditorialFeedSectionContent(state, host, model::onAction, modifier)
    }

    @Composable
    override fun Catalog(citySlug: String?, onBack: () -> Unit, onOpenCollection: (String) -> Unit, modifier: Modifier) {
        val model = model(EditorialPlacement.Catalog, initialCity = citySlug)
        val state by model.state.collectAsStateWithLifecycle()
        EditorialLifecycleEffect(model, citySlug, true, preserveSelectedCity = true)
        EditorialNavigationEffect(model) { event -> if (event is EditorialEvent.OpenCollection) onOpenCollection(event.slug) }
        EditorialCatalogScreenContent(state, host, onBack, model::onAction, modifier)
    }

    @Composable
    override fun Detail(slug: String, onBack: () -> Unit, onOpenShop: (String) -> Unit,
        onSignIn: () -> Unit, onShare: (String) -> Unit, modifier: Modifier) {
        val model = model(EditorialPlacement.Detail, slug)
        val state by model.state.collectAsStateWithLifecycle()
        EditorialLifecycleEffect(model, null, true)
        host.contentReady(state.detail?.summary?.canonicalPath, state.active && state.detail != null && !state.isRefreshing)
        EditorialNavigationEffect(model) { event ->
            when (event) {
                is EditorialEvent.OpenShop -> onOpenShop(event.slug)
                is EditorialEvent.Share -> onShare(event.canonicalPath)
                EditorialEvent.SignIn -> onSignIn()
                else -> Unit
            }
        }
        EditorialDetailScreenContent(state, discoveryHost, onBack, model::onAction, modifier)
    }

    @Composable
    private fun model(placement: EditorialPlacement, slug: String? = null, initialCity: String? = null): EditorialViewModel =
        viewModel(key = "editorial-${placement.name}-$slug-$initialCity") {
            EditorialViewModel(repository, favorites, account, placement, slug, analytics, cities, initialCity)
        }
}

@Composable
private fun EditorialNavigationEffect(model: EditorialViewModel, onEvent: (EditorialEvent) -> Unit) {
    val callback by rememberUpdatedState(onEvent)
    LaunchedEffect(model) { model.events.collect { callback(it) } }
}

@Composable
private fun EditorialRefreshEffect(model: EditorialViewModel, active: Boolean, refreshing: Boolean, revision: Long) {
    var observed by remember(model) { mutableLongStateOf(revision) }
    LaunchedEffect(model, refreshing, revision) {
        if (active && (refreshing || revision != observed)) model.onAction(EditorialAction.Refresh)
        observed = revision
    }
}
