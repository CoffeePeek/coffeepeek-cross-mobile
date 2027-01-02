package com.coffeepeek.feature.shop.impl.ui.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import com.coffeepeek.core.designsystem.component.CoffeePeekLoadErrorContent
import com.coffeepeek.core.designsystem.component.CoffeePeekScaffold as Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.coffeepeek.feature.shop.impl.ui.data.LocalShopAnalytics
import com.coffeepeek.feature.shop.impl.ui.data.trackShopAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.reducedMotionDuration
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.feature.shop.domain.model.ShopCheckIn
import com.coffeepeek.feature.shop.domain.model.ShopCoffeeDetails
import com.coffeepeek.feature.shop.domain.model.ShopContact
import com.coffeepeek.feature.shop.domain.model.ShopDetails
import com.coffeepeek.feature.shop.domain.model.ShopFeature
import com.coffeepeek.feature.shop.domain.model.ShopMenu
import com.coffeepeek.feature.shop.domain.model.ShopMenuItem
import com.coffeepeek.feature.shop.domain.model.ShopOverview
import com.coffeepeek.feature.shop.domain.model.ShopRating
import com.coffeepeek.feature.shop.domain.model.ShopRoaster
import com.coffeepeek.feature.shop.domain.model.ShopSchedule
import com.coffeepeek.feature.shop.domain.model.ScheduleInterval
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopCoffeeDetailsSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopBranchShelf
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopContactSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopPriceInfoSheet
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopPriceLevel
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopDescriptionSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopFeaturesSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopDetailTopActions
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopWantToTryButton
import com.coffeepeek.feature.shop.impl.ui.compose.component.LocalShopBusinessIdentity
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopBusinessIdentity
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopDetailLoading
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopDetailRefreshStatus
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopDetailBottomBar
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopWaveInfoSheet
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopReportIssueSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopMenuSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopOverviewHero
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopOverviewStats
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopPublicCheckInsSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopScheduleSection
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopSimilarSection
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailAction
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailEvent
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailState
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopWave
import com.coffeepeek.feature.shop.impl.ui.ShopDetailViewModel
import com.coffeepeek.feature.shop.impl.ui.data.formatShopMenuDate
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_detail_favorite_error
import com.coffeepeek.feature.shop.impl.resources.shop_want_to_try_error
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_list_vote_error
import kotlinx.coroutines.launch
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Runtime adapter delegates every effect to the caller; root navigation stays in the app. */
@Composable
internal fun ShopDetailScreen(
    viewModel: ShopDetailViewModel,
    onEvent: (ShopDetailEvent) -> Unit,
    sessionGeneration: Int,
    formatDistance: (Double, Double) -> String? = { _, _ -> null },
    formatCheckInDate: (String) -> String = { it.take(10) },
    formatMenuDate: (String) -> String = ::formatShopMenuDate,
    refreshGeneration: Long = 0,
    openCheckIn: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val changed = com.coffeepeek.feature.ownership.api.LocalBusinessOwnership.current?.ProfileChanges() ?: 0L
    LaunchedEffect(changed) { if (changed > 0) viewModel.onAction(ShopDetailAction.Retry) }
    val snackbarHostState = remember { SnackbarHostState() }
    ObserveShopDetailEvents(viewModel, sessionGeneration, snackbarHostState, onEvent)
    LaunchedEffect(viewModel, sessionGeneration) {
        viewModel.onAction(ShopDetailAction.SessionChanged(sessionGeneration))
    }
    LaunchedEffect(viewModel, refreshGeneration) {
        viewModel.onAction(ShopDetailAction.Refresh(refreshGeneration))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(ShopDetailAction.Resume) }
    val visibleState = state.takeIf { it.sessionGeneration == sessionGeneration }
        ?: ShopDetailState(sessionGeneration = sessionGeneration)
    val analytics = LocalShopAnalytics.current
    analytics.TrackDetail(visibleState.details != null, visibleState.details?.overview?.canonicalPath)
    OpenLinkedCheckIn(openCheckIn, visibleState.isLoggedIn && visibleState.details != null) {
        trackShopAction(ShopDetailAction.OpenCheckIn, visibleState, analytics)
        viewModel.onAction(ShopDetailAction.OpenCheckIn)
    }
    val overview = visibleState.details?.overview
    val latitude = overview?.latitude
    val longitude = overview?.longitude
    val distance = if (latitude != null && longitude != null)
        formatDistance(latitude, longitude) else null
    key(sessionGeneration) {
        ShopDetailPresentationContent(visibleState, { action ->
            trackShopAction(action, visibleState, analytics)
            viewModel.onAction(action)
        }, distance,
            formatCheckInDate, formatMenuDate, snackbarHostState)
    }
}

@Composable
private fun ObserveShopDetailEvents(
    viewModel: ShopDetailViewModel,
    sessionGeneration: Int,
    snackbarHostState: SnackbarHostState,
    onEvent: (ShopDetailEvent) -> Unit,
) {
    val currentOnEvent by rememberUpdatedState(onEvent)
    val currentGeneration by rememberUpdatedState(sessionGeneration)
    val favoriteError by rememberUpdatedState(stringResource(Res.string.shop_detail_favorite_error))
    val wantToTryError by rememberUpdatedState(stringResource(Res.string.shop_want_to_try_error))
    val voteError by rememberUpdatedState(stringResource(Res.string.shop_checkin_list_vote_error))
    LaunchedEffect(viewModel, sessionGeneration) {
        viewModel.events.collect { envelope ->
            if (envelope.sessionGeneration != currentGeneration) return@collect
            when (val event = envelope.event) {
                ShopDetailEvent.FavoriteFailed -> launch { snackbarHostState.showSnackbar(favoriteError) }
                ShopDetailEvent.WantToTryFailed -> launch { snackbarHostState.showSnackbar(wantToTryError) }
                ShopDetailEvent.VoteFailed -> launch { snackbarHostState.showSnackbar(voteError) }
                else -> currentOnEvent(event)
            }
        }
    }
}

@Composable
private fun OpenLinkedCheckIn(requested: Boolean, ready: Boolean, onOpen: () -> Unit) {
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(requested, ready) {
        if (requested && ready && !opened) {
            opened = true
            onOpen()
        }
    }
}

/** Previewable composition; app-owned platform renderers select the entry without feature navigation/DI lookups. */
@Composable
internal fun ShopDetailScreenContent(
    state: ShopDetailState,
    onAction: (ShopDetailAction) -> Unit,
    distanceLabel: String? = null,
    formatCheckInDate: (String) -> String = { it.take(10) },
    formatMenuDate: (String) -> String = ::formatShopMenuDate,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val priceLevel = ShopPriceLevel.from(state.details?.overview?.priceRange)
    if (state.priceInfoVisible && priceLevel != null) {
        ShopPriceInfoSheet(priceLevel, onDismiss = { onAction(ShopDetailAction.DismissPriceInfo) })
    }
    val waveLevel = ShopWave.from(state.details?.overview?.coffeeWave)
    if (state.waveInfoVisible && waveLevel != null) {
        ShopWaveInfoSheet(waveLevel, onDismiss = { onAction(ShopDetailAction.DismissWaveInfo) })
    }
    val hazeState = rememberHazeState()
    val listState = rememberLazyListState()
    val floatingActionsClearance = 72.dp
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        ShopDetailScaffold(state, onAction, distanceLabel, formatCheckInDate, formatMenuDate,
            snackbarHostState, listState, hazeState, floatingActionsClearance)
        ShopDetailScrollingActions(state, listState, onAction, hazeState)
        ShopDetailBottomAction(state, onAction, hazeState, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ShopDetailScaffold(
    state: ShopDetailState, onAction: (ShopDetailAction) -> Unit, distanceLabel: String?,
    formatCheckInDate: (String) -> String, formatMenuDate: (String) -> String,
    snackbarHostState: SnackbarHostState, listState: LazyListState, hazeState: HazeState, clearance: Dp,
) {
    Scaffold(modifier = Modifier.hazeSource(hazeState), contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.navigationBarsPadding().padding(bottom = clearance)) },
        containerColor = MaterialTheme.colorScheme.background) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.Center) {
            val currentDetails = state.details
            val status = when {
                currentDetails != null -> ShopDetailDisplay.Content
                state.isLoading -> ShopDetailDisplay.Loading
                state.hasError -> ShopDetailDisplay.Error
                else -> ShopDetailDisplay.Empty
            }
            Crossfade(targetState = status,
                animationSpec = tween(reducedMotionDuration(220)), label = "shop-status") { display ->
                when (display) {
                    ShopDetailDisplay.Loading -> ShopDetailLoading()
                    ShopDetailDisplay.Content -> if (currentDetails != null) {
                        ShopDetailList(currentDetails, state, onAction, distanceLabel, formatCheckInDate,
                            formatMenuDate, listState, clearance)
                    }
                    ShopDetailDisplay.Error -> CoffeePeekLoadErrorContent(onRetry = { onAction(ShopDetailAction.Retry) })
                    ShopDetailDisplay.Empty -> Unit
                }
            }
        }
    }
}

private enum class ShopDetailDisplay { Loading, Content, Error, Empty }

@Composable
private fun ShopDetailList(
    details: ShopDetails, state: ShopDetailState, onAction: (ShopDetailAction) -> Unit,
    distanceLabel: String?, formatCheckInDate: (String) -> String, formatMenuDate: (String) -> String,
    listState: LazyListState, clearance: Dp,
) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().clipToBounds(),
        contentPadding = PaddingValues(bottom = clearance + CoffeePeekDimens.spacing4 +
            CoffeePeekDimens.spacing6 + bottomInset)) {
        item { ShopDetailHeader(state, onAction, distanceLabel) }
        shopDetailIntroItems(details, state.isLoading)
        item {
            val slug = details.overview.canonicalPath?.trimEnd('/')?.substringAfterLast('/') ?: details.overview.id
            com.coffeepeek.feature.shop.api.LocalShopMembership.current(slug)
        }
        shopDetailCoffeeItems(details, state, onAction)
        shopDetailMenuItems(details, formatMenuDate, onAction)
        shopDetailContactItems(details, state, onAction)
        item { ShopDetailCheckIns(details, state, formatCheckInDate, onAction) }
        if (state.similarShops.isNotEmpty()) item {
            ShopSimilarSection(state.similarShops, { onAction(ShopDetailAction.OpenSimilarShop(it)) },
                Modifier.padding(vertical = CoffeePeekDimens.spacing3))
        }
        item { ShopReportIssueSection(onReport = { onAction(ShopDetailAction.ReportShop) },
            modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2)) }
    }
}

private fun LazyListScope.shopDetailIntroItems(details: ShopDetails, isLoading: Boolean) {
    if (isLoading) item {
        ShopDetailRefreshStatus(
            modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing3))
    }
    details.overview.description?.let { description -> item {
        ShopDescriptionSection(description,
            Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = 6.dp))
    } }
}

private fun LazyListScope.shopDetailCoffeeItems(details: ShopDetails, state: ShopDetailState,
    onAction: (ShopDetailAction) -> Unit) {
    state.shelf?.coffees?.takeIf { it.isNotEmpty() }?.let { coffees ->
        item { ShopBranchShelf(coffees) { onAction(ShopDetailAction.OpenCoffee(it)) } }
    }
    item { ShopCoffeeDetailsSection(details.coffee,
        onOpenRoaster = { onAction(ShopDetailAction.OpenRoaster(it)) },
        modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = 6.dp)) }
    if (details.schedules.isNotEmpty()) item {
        ShopScheduleSection(details.schedules, state.todayDayOfWeek, state.scheduleExpanded,
            onToggle = { onAction(ShopDetailAction.ToggleSchedule) },
            isOpen = details.overview.isOpen, minuteOfDay = state.todayMinuteOfDay,
            modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing3))
    }
}

private fun LazyListScope.shopDetailMenuItems(details: ShopDetails, formatMenuDate: (String) -> String,
    onAction: (ShopDetailAction) -> Unit) {
    details.menu?.takeIf { menu ->
        menu.photos.isNotEmpty() || menu.items.any { it.availability.equals("Present", true) }
    }?.let { menu -> item {
        ShopMenuSection(menu, onOpenPhoto = { index ->
            onAction(ShopDetailAction.OpenPhoto(menu.photos.map { it.previewUrl }, index, menu.photos.map { it.fullUrl }))
        }, modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = 6.dp),
            formatDate = formatMenuDate)
    } }
}

private fun LazyListScope.shopDetailContactItems(details: ShopDetails, state: ShopDetailState,
    onAction: (ShopDetailAction) -> Unit) {
    details.contact?.let { contact -> item {
        ShopContactSection(contact,
            onOpenLink = { onAction(ShopDetailAction.OpenLink(it)) },
            onCopyPhone = { onAction(ShopDetailAction.CopyPhone(it)) },
            modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing4))
    } }
    if (details.features.isNotEmpty()) item {
        ShopFeaturesSection(details.features, state.featuresExpanded,
            onToggle = { onAction(ShopDetailAction.ToggleFeatures) },
            modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4)
                .padding(top = CoffeePeekDimens.spacing6, bottom = CoffeePeekDimens.spacing3))
    }
}

@Composable
private fun ShopDetailCheckIns(details: ShopDetails, state: ShopDetailState,
    formatDate: (String) -> String, onAction: (ShopDetailAction) -> Unit) {
    val ownCheckInIds = remember(details.userCheckIns) { details.userCheckIns.mapTo(HashSet()) { it.id } }
    ShopPublicCheckInsSection(details.checkIns, details.overview.title,
        state.isLoggedIn, state.currentUserId, ownCheckInIds, state.pendingCheckInVoteId,
        onOpenPhoto = { checkIn, index -> onAction(ShopDetailAction.OpenCheckInPhoto(checkIn.id, index)) },
        onVote = { onAction(ShopDetailAction.VoteCheckInHelpful(it)) },
        onReport = { onAction(ShopDetailAction.ReportCheckIn(it)) },
        onBlockAuthor = { onAction(ShopDetailAction.BlockAuthor(it)) },
        onOpenAuthor = { onAction(ShopDetailAction.OpenAuthor(it)) },
        onOpenAll = { onAction(ShopDetailAction.OpenCheckIns) },
        onSignIn = { onAction(ShopDetailAction.SignIn) },
        onRegister = { onAction(ShopDetailAction.Register) },
        overallRating = details.overview.rating, checkInCount = details.overview.reviewCount,
        formatDate = formatDate, isRefreshing = state.isLoading,
        contentPadding = CoffeePeekDimens.spacing4,
        modifier = Modifier.padding(top = CoffeePeekDimens.spacing3, bottom = CoffeePeekDimens.spacing2))
}

@Composable
private fun ShopDetailBottomAction(state: ShopDetailState,
    onAction: (ShopDetailAction) -> Unit, hazeState: HazeState, modifier: Modifier) {
    val overview = state.details?.overview ?: return
    ShopDetailBottomBar(canOpenRoute = overview.latitude != null && overview.longitude != null,
        onRoute = { onAction(ShopDetailAction.OpenRoute) },
        onCheckIn = { onAction(ShopDetailAction.OpenCheckIn) },
        modifier = modifier, hazeState = hazeState)
}

@Composable
private fun ShopDetailScrollingActions(
    state: ShopDetailState,
    listState: LazyListState,
    onAction: (ShopDetailAction) -> Unit,
    hazeState: HazeState,
) {
    if (state.details != null && listState.firstVisibleItemIndex != 0) return
    val scrollModifier = if (state.details == null) Modifier else Modifier.offset {
        IntOffset(0, -listState.firstVisibleItemScrollOffset)
    }
    val overview = state.details?.overview
    val identity = overview?.let { ShopBusinessIdentity(it.id, it.canonicalPath?.substringAfterLast('/') ?: it.id) }
    CompositionLocalProvider(LocalShopBusinessIdentity provides identity) {
        ShopDetailTopActions(
            showShopActions = overview != null,
            isFavorite = state.isFavorite,
            favoriteAvailable = state.favoriteAvailable || state.selectCollectionsOnFavorite,
            favoriteSelection = state.selectCollectionsOnFavorite,
            isFavoriteLoading = state.isFavoriteLoading,
            onBack = { onAction(ShopDetailAction.Back) },
            onSuggestChange = { onAction(ShopDetailAction.SuggestChange) },
            onToggleFavorite = { onAction(ShopDetailAction.ToggleFavorite) },
            onShare = { onAction(ShopDetailAction.Share) },
            modifier = scrollModifier,
            hazeState = hazeState,
            wantToTry = {
                ShopWantToTryButton(state.isWantToTry, state.isWantToTryLoading,
                    onClick = { onAction(ShopDetailAction.ToggleWantToTry) }, hazeState = hazeState)
            },
        )
    }
}

@Composable
private fun ShopDetailHeader(
    state: ShopDetailState,
    onAction: (ShopDetailAction) -> Unit,
    distanceLabel: String?,
) {
    val overview = state.details?.overview ?: return
    val identity = ShopBusinessIdentity(overview.id, overview.canonicalPath?.substringAfterLast('/') ?: overview.id)
    CompositionLocalProvider(LocalShopBusinessIdentity provides identity) {
        Column {
            ShopOverviewHero(overview,
                onOpenPhoto = { urls, originals, index -> onAction(ShopDetailAction.OpenPhoto(urls, index, originals)) },
                onOpenMap = { onAction(ShopDetailAction.OpenMap) })
            ShopOverviewStats(overview,
                onOpenCheckIns = { onAction(ShopDetailAction.OpenCheckIns) },
                onOpenPriceInfo = { onAction(ShopDetailAction.OpenPriceInfo) },
                onOpenWaveInfo = { onAction(ShopDetailAction.OpenWaveInfo) },
                distanceLabel = distanceLabel,
                modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing3))
        }
    }
}

@Preview @Composable private fun ShopDetailScreenLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopDetailScreenContent(previewState(), onAction = {}, distanceLabel = "350 m")
}

@Preview @Composable private fun ShopDetailScreenDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopDetailScreenContent(previewState().copy(scheduleExpanded = true, featuresExpanded = true),
        onAction = {}, distanceLabel = "350 m")
}

@Preview @Composable private fun ShopDetailLoadingLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopDetailScreenContent(ShopDetailState(), {})
}
@Preview @Composable private fun ShopDetailLoadingDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopDetailScreenContent(ShopDetailState(), {})
}
@Preview @Composable private fun ShopDetailUnavailableLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopDetailScreenContent(ShopDetailState(isLoading = false, hasError = true), {})
}
@Preview @Composable private fun ShopDetailUnavailableDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopDetailScreenContent(ShopDetailState(isLoading = false, hasError = true), {})
}
@Preview @Composable private fun ShopDetailRefreshErrorLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopDetailScreenContent(previewState().copy(hasError = true), {}, distanceLabel = "350 m")
}
@Preview @Composable private fun ShopDetailRefreshErrorDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopDetailScreenContent(previewState().copy(hasError = true), {}, distanceLabel = "350 m")
}

private fun previewState(): ShopDetailState {
    val overview = ShopOverview("shop-1", "Coffee shop", "A cozy coffee shop with its own roastery.",
        "1 Lenina St, Minsk", 53.9, 27.5, 4.6, 12, true, emptyList(), coffeeWave = 3)
    return ShopDetailState(
        details = ShopDetails(
            overview = overview,
            menu = ShopMenu(items = listOf(ShopMenuItem("flat-white", "Флэт уайт", "Flat white",
                "Espresso", "Present", 5.5, "BYN"))),
            schedules = listOf(ShopSchedule(1, false, listOf(ScheduleInterval("09:00", "21:00")))),
            coffee = ShopCoffeeDetails(beans = listOf("Ethiopia"),
                roasters = listOf(ShopRoaster("roaster-1", "Local roaster", null)),
                equipment = listOf("V60")),
            contact = ShopContact(phone = "+375 29 123 45 67", website = "coffeepeek.app"),
            features = listOf(ShopFeature("Wi-Fi", "wifi", false)),
            userCheckIns = listOf(ShopCheckIn("check-in-1", "user-1", "shop-1", "Tasty filter coffee",
                "2026-10-01", "2026-10-01", null, emptyList(), emptyList(), null)),
            checkIns = listOf(ShopCheckIn("public-check-in", "user-1", "shop-1", "Nice atmosphere",
                "2026-10-01", "2026-10-01", null, emptyList(), emptyList(), ShopRating(5, 4, 5),
                username = "Alexey", helpfulCount = 3)),
        ),
        isLoading = false,
        isLoggedIn = true,
        currentUserId = "user-2",
        todayDayOfWeek = 1,
        todayMinuteOfDay = 12 * 60,
    )
}

@Composable
private fun ShopDetailPresentationContent(state: ShopDetailState, onAction: (ShopDetailAction) -> Unit,
    distanceLabel: String?, formatCheckInDate: (String) -> String, formatMenuDate: (String) -> String,
    snackbarHostState: SnackbarHostState) {
    ShopDetailScreenContent(state, onAction, distanceLabel, formatCheckInDate, formatMenuDate, snackbarHostState)
}
