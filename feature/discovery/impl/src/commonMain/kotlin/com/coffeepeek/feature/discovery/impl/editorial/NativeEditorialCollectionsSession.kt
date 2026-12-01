package com.coffeepeek.feature.discovery.impl.editorial

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.discovery.api.*
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository
import com.coffeepeek.feature.discovery.domain.model.CityEntry

fun createNativeEditorialCollectionsSession(
    repository: EditorialCollectionsRepository, favorites: DiscoveryFavorites, account: DiscoveryAccount,
    placement: EditorialPlacement, slug: String? = null,
    analytics: EditorialCollectionsAnalytics = NoEditorialCollectionsAnalytics,
    cities: suspend () -> Result<List<CityEntry>> = { Result.success(emptyList()) },
): NativeEditorialCollectionsSession {
    val model = EditorialViewModel(repository, favorites, account, placement, slug, analytics, cities)
    val store = ViewModelStore().apply { put("editorial", model) }
    return NativeEditorialCollectionsSession(model, store::clear)
}

/** A native destination owns this lifecycle; platform wrappers only map values and effects. */
class NativeEditorialCollectionsSession internal constructor(
    private val model: EditorialViewModel, private val dispose: () -> Unit,
) {
    internal val state = model.state
    val events = model.events
    private var closed = false
    fun current(): EditorialState = state.value
    fun context(citySlug: String?, locale: String, active: Boolean) = act(EditorialAction.Context(citySlug, locale, active))
    fun refresh() = act(EditorialAction.Refresh)
    fun loadMore() = act(EditorialAction.LoadMore)
    fun globalOnly(enabled: Boolean) = act(EditorialAction.GlobalOnly(enabled))
    fun selectCity(slug: String?) = act(EditorialAction.SelectCity(slug))
    fun openCollection(slug: String) = act(EditorialAction.OpenCollection(slug))
    fun openCatalog() = act(EditorialAction.OpenCatalog)
    fun openShop(slug: String) = act(EditorialAction.OpenShop(slug))
    fun favorite(slug: String) = act(EditorialAction.Favorite(slug))
    fun share() = act(EditorialAction.Share)
    fun dismissFavoriteFailure() = act(EditorialAction.DismissFavoriteFailure)
    fun close() {
        if (closed) return
        closed = true
        dispose()
    }
    private fun act(action: EditorialAction) { if (!closed) model.onAction(action) }
}
