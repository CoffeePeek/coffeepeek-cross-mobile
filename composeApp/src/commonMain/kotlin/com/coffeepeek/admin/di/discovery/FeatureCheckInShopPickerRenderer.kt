package com.coffeepeek.admin.di.discovery

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.coffeepeek.admin.di.shop.ShopBrowsingHost
import com.coffeepeek.admin.di.shop.ShopBrowsingHostSession
import com.coffeepeek.admin.di.shop.CheckInFlowHandoff
import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.ui.screen.checkins.CheckInCreateFlow
import com.coffeepeek.admin.ui.screen.checkins.CheckInShopPickerRenderer
import com.coffeepeek.feature.discovery.api.CheckInShopPickerActions
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.shop.api.PublicShopPreviews
import com.coffeepeek.feature.roaster.api.PublicRoasterCatalog
import com.coffeepeek.feature.discovery.data.repository.createDiscoveryRepository
import com.coffeepeek.feature.favorites.domain.repository.FavoritesRepository
import com.coffeepeek.feature.checkinhistory.domain.repository.CheckInHistoryRepository
import com.coffeepeek.feature.shop.domain.repository.ShopDetailsRepository
import io.ktor.client.HttpClient

internal class FeatureCheckInShopPickerRenderer(
    private val client: HttpClient, private val shops: PublicShopPreviews, private val catalog: PublicRoasterCatalog,
    private val sessions: SessionReader,
    private val favorites: FavoritesRepository, private val city: PreferenceDiscoveryCity,
    private val location: AppDiscoveryLocation,
    private val history: CheckInHistoryRepository, private val details: ShopDetailsRepository,
) : CheckInShopPickerRenderer, NativeCheckInShopPickerSessionFactory {
    override fun createNativeSession(session: ShopBrowsingHostSession, history: CheckInHistorySession) =
        assembly(session).nativeSession(picker = true, recentShops = recent(session, history))
    @Composable
    override fun Content() {
        ShopBrowsingHost("check-in-shop-picker", sessions) { session -> Picker(session) }
    }

    @Composable
    private fun Picker(session: ShopBrowsingHostSession) {
        val historySession = remember(session) { CheckInHistorySession(sessions) }
        DisposableEffect(historySession) { onDispose { historySession.revoke() } }
        val entry = remember(session) { entry(session, historySession) }
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val firstCheckIn = remember(session) { CheckInFlowHandoff.isFirstCheckIn }
        var home by rememberSaveable(session.generation) { mutableStateOf(false) }
        val navigation = remember(session) {
            CheckInShopPickerNavigation(session.lease::isCurrent, { route ->
                focus.clearFocus(force = true)
                keyboard?.hide()
                Navigator.popThenNavigate(route)
            }, Navigator::popBack, { home = true })
        }
        DisposableEffect(navigation) { onDispose { navigation.dispose() } }
        // An open home form already owns the intent, also after a rotation.
        LaunchedEffect(session) { if (!home) CheckInFlowHandoff.enterShopPicker() }
        entry.Content(navigation.actions { if (session.lease.isCurrent()) Navigator.navigate(Navigator.Screen.Auth) }, Modifier, firstCheckIn)
        if (home) CheckInCreateFlow(onDismiss = { home = false; navigation.homeDismissed() }, onSaved = navigation::homeSaved)
    }

    private fun CheckInShopPickerNavigation.actions(onSignIn: () -> Unit) = CheckInShopPickerActions(
        onBack = { close(back = true) }, onClose = { close(back = false) }, onSelectShop = ::select, onSignIn = onSignIn,
        onHome = ::home, onShelfBag = ::shelfBag,
    )

    private fun assembly(session: ShopBrowsingHostSession) =
        AppDiscoveryFavorites(session.lease.favorites(favorites)).let { favoriteAdapter ->
            AppDiscoverySessions(
                createDiscoveryRepository(client, favoriteAdapter::favoriteIds, roasterEntries(catalog)),
                favoriteAdapter, city, location,
                SessionDiscoveryAccount(sessions), ShopDiscoveryDetails(shops),
            )
        }

    private fun recent(session: ShopBrowsingHostSession, historySession: CheckInHistorySession) =
        RecentCheckInShops(historySession.bind(history), session.lease.details(details))

    private fun entry(session: ShopBrowsingHostSession, historySession: CheckInHistorySession) =
        assembly(session).pickerEntry(discoveryHost(), recent(session, historySession))
}
