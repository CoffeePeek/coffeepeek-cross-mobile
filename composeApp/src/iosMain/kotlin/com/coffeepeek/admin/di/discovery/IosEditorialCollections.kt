package com.coffeepeek.admin.di.discovery

import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.admin.analytics.NativeScreenAnalytics
import com.coffeepeek.admin.di.attribution.AppAttribution
import com.coffeepeek.admin.ui.editorialCollectionShareLink
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.discovery.impl.editorial.*
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import platform.UIKit.UIImage

/** Native lifetime and media bridge. Loading, visibility, paging and favorites belong to the shared session. */
class IosEditorialCollections internal constructor(
    private val session: NativeEditorialCollectionsSession, private val language: LanguagePort,
    private val accounts: SessionReader, private val media: IosCatalogueMedia, citySlug: String?,
    private val navigate: (EditorialEvent) -> Unit, private val onBack: () -> Unit,
    private val analyticsPage: String = "editorial_collections",
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val account = accounts.discoveryAccount()
    private val binding = NativeEditorialCollectionsIosSession(session, language.observe().map { it.languageTag })
    private val output = MutableStateFlow(binding.presentations.value.toNative())
    private var closed = false
    private val screenVisible = MutableStateFlow(false)
    private val measured = MutableStateFlow(false)
    private val pickerVisible = MutableStateFlow(false)
    init {
        session.context(citySlug, language.current().languageTag, false)
        observe()
        trackExposure()
        trackLoadedLink()
    }
    private fun observe() {
        scope.launch { binding.presentations.collect { if (isCurrent()) output.value = it.toNative() } }
        scope.launch { session.events.collect { if (isCurrent() && screenVisible.value) navigate(it) } }
        scope.launch { language.observe().collect { syncVisibility() } }
        scope.launch { accounts.observeSession().catch {
            if (it is CancellationException) throw it
            close()
        }.collect { if (!isCurrent()) close() } }
    }
    fun current() = output.value
    fun observe(onState: (IosEditorialCollectionsState) -> Unit) = IosDiscoveryObservation(scope.launch { output.collect(onState) })
    fun setVisible(visible: Boolean) {
        if (!isCurrent()) return
        screenVisible.value = visible
        syncVisibility()
    }
    private fun syncVisibility() {
        if (isCurrent()) session.context(session.current().citySlug, language.current().languageTag, screenVisible.value)
    }
    fun perform(name: String, id: String) {
        if (isCurrent() && screenVisible.value) routeAction(name, id)
    }
    private fun routeAction(name: String, id: String) {
        when (name) {
            "open" -> session.openShop(id)
            "favorite" -> session.favorite(id)
            "collection" -> session.openCollection(id)
            "all" -> session.openCatalog()
            "refresh" -> session.refresh()
            "more" -> session.loadMore()
            "city" -> session.selectCity(id.takeIf(String::isNotBlank))
            "share" -> session.share()
            "dismiss" -> session.dismissFavoriteFailure()
            "back" -> onBack()
        }
    }
    fun visible(name: String, shown: Boolean) {
        if (!isCurrent()) return
        when (name) {
            "editorial-catalog" -> measured.value = shown
            "editorial-city-picker" -> pickerVisible.value = shown
        }
    }
    private fun trackExposure() {
        NativeScreenAnalytics(scope, analyticsPage, screenVisible).feature("editorial_collections", "editorial_collections",
            combine(measured, output, pickerVisible) { shown, state, covered ->
                shown && !covered && state.active && !state.detailMode && state.collections.isNotEmpty() })
    }
    private fun trackLoadedLink() {
        scope.launch {
            combine(output, screenVisible, ::loadedPath).distinctUntilChanged().collectLatest { path ->
                if (path != null && isCurrent()) AppAttribution.visible(path)
            }
        }
    }
    private fun loadedPath(state: IosEditorialCollectionsState, visible: Boolean): String? {
        if (!visible || !isCurrent() || !state.active || state.loading || state.refreshing || state.failed || state.unavailable) return null
        val snapshot = session.current()
        if (!snapshot.active || snapshot.isLoading || snapshot.isRefreshing || snapshot.failed || snapshot.unavailable) return null
        val summary = snapshot.detail?.summary ?: return null
        val path = summary.canonicalPath.takeIf { it == "/picks/${summary.slug}" } ?: return null
        return path.takeIf { state.detail?.slug == summary.slug && editorialCollectionShareLink(it) != null }
    }
    fun loadImage(url: String, onImage: (UIImage?) -> Unit) = IosDiscoveryObservation(scope.launch {
        try {
            accounts.observeSession().collectLatest {
                if (!isCurrent()) onImage(null)
                else media.observeImage(url, ::isCurrent).collect { onImage(it.takeIf { isCurrent() }) }
            }
        } catch (cancelled: CancellationException) {
            onImage(null)
            throw cancelled
        } catch (_: Exception) { onImage(null) }
    })
    fun close() {
        if (closed) return
        closed = true
        screenVisible.value = false
        measured.value = false
        pickerVisible.value = false
        output.value = EditorialIosPresentation(loading = false).toNative()
        binding.close()
        scope.cancel()
    }
    private fun isCurrent() = !closed && accounts.discoveryAccount() == account
}
