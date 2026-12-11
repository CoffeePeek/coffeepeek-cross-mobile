package com.coffeepeek.feature.roaster.impl

import com.coffeepeek.core.designsystem.component.CoffeePeekLoadErrorContent
import com.coffeepeek.core.designsystem.component.CoffeePeekBrandedImage
import com.coffeepeek.core.designsystem.component.CoffeePeekPhotoViewer
import com.coffeepeek.feature.roaster.impl.ui.compose.component.RoasterCatalogSuggestion
import com.coffeepeek.feature.roaster.impl.ui.compose.component.RoasterSearchHeader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.feature.roaster.api.RoasterAnalytics
import com.coffeepeek.feature.roaster.api.RoasterDetailEntry
import com.coffeepeek.feature.roaster.api.RoasterDiscoveryEntry
import com.coffeepeek.feature.roaster.api.RoasterFavoritesPort
import com.coffeepeek.feature.roaster.impl.ui.compose.model.RoasterImage
import com.coffeepeek.feature.roaster.impl.ui.compose.model.RoasterPhotoViewer
import com.coffeepeek.feature.roaster.api.RoasterScreenAnalytics
import com.coffeepeek.feature.roaster.api.RoasterShopPhotos
import com.coffeepeek.feature.roaster.domain.repository.RoasterRepository
import com.coffeepeek.feature.roaster.impl.ui.RoasterDetailViewModel
import com.coffeepeek.feature.roaster.impl.ui.RoasterListViewModel
import com.coffeepeek.feature.roaster.impl.ui.compose.RoasterDetailScreen
import com.coffeepeek.feature.roaster.impl.ui.compose.RoasterDiscoverySection
import com.coffeepeek.feature.roaster.impl.ui.compose.roasterDiscoveryState
import com.coffeepeek.feature.roaster.impl.ui.compose.RoasterListScreen
import com.coffeepeek.feature.roaster.impl.ui.model.RoasterDetailEvent
import com.coffeepeek.feature.roaster.impl.ui.model.RoasterListEvent
import kotlin.uuid.Uuid

/**
 * Construct once and call [RoasterDiscoveryEntry.Section] and [RoasterDiscoveryEntry.Search] in the same
 * ViewModel-store owner: both use one list ViewModel, like the previous Discovery. The application supplies
 * data, analytics and haptics; feature owns search/empty/error content and creates no network client or navigation.
 */
fun createRoasterDiscoveryEntry(
    repository: RoasterRepository,
    favorites: RoasterFavoritesPort = RoasterFavoritesPort.None,
    analytics: RoasterAnalytics = RoasterAnalytics.None,
    screenAnalytics: RoasterScreenAnalytics = RoasterScreenAnalytics.None,
    onFavoriteFeedback: () -> Unit = {},
    nativeContent: NativeRoasterDiscoveryContent? = null,
): RoasterDiscoveryEntry = RoasterDiscoveryApiImpl(repository, favorites, analytics, screenAnalytics, roasterImage(), onFavoriteFeedback, nativeContent)

/** Caller owns navigation/browser and destination lifetime; shared visuals are assembled inside the feature. */
fun createRoasterDetailEntry(
    repository: RoasterRepository,
    favorites: RoasterFavoritesPort = RoasterFavoritesPort.None,
    shopPhotos: RoasterShopPhotos = RoasterShopPhotos.None,
    analytics: RoasterAnalytics = RoasterAnalytics.None,
    screenAnalytics: RoasterScreenAnalytics = RoasterScreenAnalytics.None,
    onFavoriteFeedback: () -> Unit = {},
    nativeContent: NativeRoasterDetailContent? = null,
): RoasterDetailEntry {
    return RoasterDetailApiImpl(repository, favorites, shopPhotos, analytics, screenAnalytics, roasterImage(),
        { url, dismiss -> CoffeePeekPhotoViewer(url, dismiss) }, onFavoriteFeedback, nativeContent)
}

private class RoasterDiscoveryApiImpl(
    private val repository: RoasterRepository,
    private val favorites: RoasterFavoritesPort,
    private val analytics: RoasterAnalytics,
    private val screenAnalytics: RoasterScreenAnalytics,
    private val image: RoasterImage,
    private val onFavoriteFeedback: () -> Unit,
    private val nativeContent: NativeRoasterDiscoveryContent?,
) : RoasterDiscoveryEntry {
    private val instanceKey = Uuid.random().toString()

    @Composable
    private fun model(): RoasterListViewModel =
        viewModel(key = "roaster-discovery:$instanceKey") { RoasterListViewModel(repository, favorites, analytics.list()) }

    @Composable
    override fun hasResults(query: String, selectedRoasters: Set<String>, favoritesOnly: Boolean): Boolean? = key(this) {
        val state = roasterDiscoveryState(model(), query, selectedRoasters, favoritesOnly)
        state.hasResults(query, selectedRoasters, favoritesOnly)
    }

    @Composable
    override fun Section(query: String, selectedRoasters: Set<String>, favoritesOnly: Boolean,
        onOpenRoaster: (String) -> Unit, onAddRoaster: () -> Unit, modifier: Modifier) {
        key(this) {
            val model = model()
            val session = remember(model) { NativeRoasterListSession(model) }
            val host = NativeRoasterDiscoveryHost(query, selectedRoasters, favoritesOnly, false,
                onOpenRoaster, onAddRoaster, {}, {}, onFavoriteFeedback, modifier, 0f)
            if (nativeContent?.invoke(session, host) != true) {
                RoasterDiscoverySection(model, query, selectedRoasters, favoritesOnly, image, { CoffeePeekLoadErrorContent(it) }, { RoasterCatalogSuggestion(onAddRoaster, it) }, screenAnalytics,
                    onFavoriteFeedback, modifier) { event -> when (event) { is RoasterListEvent.OpenRoaster -> onOpenRoaster(event.slug) } }
            }
        }
    }

    @Composable
    override fun Search(query: String, selectedRoasters: Set<String>, favoritesOnly: Boolean,
        onOpenRoaster: (String) -> Unit, onAddRoaster: () -> Unit, onQueryChange: (String) -> Unit,
        onCancel: () -> Unit, modifier: Modifier, bottomClearance: Dp) {
        key(this) {
            val model = model()
            val session = remember(model) { NativeRoasterListSession(model) }
            val host = NativeRoasterDiscoveryHost(query, selectedRoasters, favoritesOnly, true,
                onOpenRoaster, onAddRoaster, onQueryChange, onCancel, onFavoriteFeedback, modifier, bottomClearance.value)
            if (nativeContent?.invoke(session, host) != true) {
                RoasterListScreen(model, query, selectedRoasters, favoritesOnly, image, { CoffeePeekLoadErrorContent(it) }, { RoasterCatalogSuggestion(onAddRoaster, it) }, screenAnalytics,
                    onFavoriteFeedback, bottomClearance, modifier,
                    header = { RoasterSearchHeader(query, onQueryChange, onCancel, screenAnalytics) }) { event ->
                    when (event) { is RoasterListEvent.OpenRoaster -> onOpenRoaster(event.slug) }
                }
            }
        }
    }
}

/** Both entries share the core/media pipeline configured once by application composition. */
private fun roasterImage(): RoasterImage = { url, description, modifier, scale, labelSize ->
    CoffeePeekBrandedImage(url, modifier, description, scale, labelSize)
}

private class RoasterDetailApiImpl(
    private val repository: RoasterRepository,
    private val favorites: RoasterFavoritesPort,
    private val shopPhotos: RoasterShopPhotos,
    private val analytics: RoasterAnalytics,
    private val screenAnalytics: RoasterScreenAnalytics,
    private val image: RoasterImage,
    private val photoViewer: RoasterPhotoViewer,
    private val onFavoriteFeedback: () -> Unit,
    private val nativeContent: NativeRoasterDetailContent?,
) : RoasterDetailEntry {
    private val instanceKey = Uuid.random().toString()

    @Composable
    override fun Content(slug: String, onBack: () -> Unit, onOpenShop: (String) -> Unit, onOpenCoffee: (String) -> Unit,
        onOpenLink: (String) -> Unit, onShare: (String) -> Unit, modifier: Modifier) {
        key(this, slug) {
            val model = viewModel(key = "roaster-detail:$instanceKey:$slug") {
                RoasterDetailViewModel(slug, repository, favorites, shopPhotos, analytics.detail())
            }
            val session = remember(model) { NativeRoasterDetailSession(model) }
            val host = NativeRoasterDetailHost(onBack, onOpenShop, onOpenCoffee, onOpenLink, onShare, onFavoriteFeedback, modifier)
            if (nativeContent?.invoke(session, host) != true) legacyContent(model, host)
            }
        }

    @Composable
    private fun legacyContent(model: RoasterDetailViewModel, host: NativeRoasterDetailHost) {
        androidx.compose.runtime.CompositionLocalProvider(com.coffeepeek.feature.roaster.impl.ui.compose.component.LocalRoasterShare provides host.onShare) {
            RoasterDetailScreen(model, image, photoViewer, screenAnalytics, onFavoriteFeedback, host.modifier) { event ->
                when (event) {
                    RoasterDetailEvent.Back -> host.onBack()
                    is RoasterDetailEvent.OpenShop -> host.onOpenShop(event.slug)
                    is RoasterDetailEvent.OpenCoffee -> host.onOpenCoffee(event.slug)
                    is RoasterDetailEvent.OpenLink -> host.onOpenLink(event.url)
                }
            }
        }
    }
}
