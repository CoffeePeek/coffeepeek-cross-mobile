package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.DiscoveryHost
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.impl.resources.*
import com.coffeepeek.feature.discovery.impl.ui.FavoriteFailureFeedback
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialDetailScreenContent(
    state: EditorialState, host: DiscoveryHost, onBack: () -> Unit,
    onAction: (EditorialAction) -> Unit, modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CoffeePeekTopBar(stringResource(Res.string.discovery_editorial_title),
            stringResource(Res.string.discovery_editorial_back), onBack = onBack,
            actions = { EditorialShareAction(state.detail != null && !state.isRefreshing, onAction) })
        Box(Modifier.weight(1f)) {
            CoffeePeekPullToRefresh(list, state.isRefreshing, { onAction(EditorialAction.Refresh) },
                stringResource(Res.string.discovery_editorial_refresh), stringResource(Res.string.discovery_editorial_loading)) { scroll ->
                EditorialDetailList(state, host, onAction, list, scroll)
            }
            FavoriteFailureFeedback(state.favoriteFailure?.hashCode()?.toLong(),
                { onAction(EditorialAction.DismissFavoriteFailure) }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

@Composable
private fun EditorialShareAction(enabled: Boolean, onAction: (EditorialAction) -> Unit) {
    CoffeePeekIconButton({ onAction(EditorialAction.Share) }, enabled = enabled,
        contentDescription = stringResource(Res.string.discovery_editorial_share)) {
        CoffeePeekIcon(CoffeePeekIcons.Share, null, Modifier.size(24.dp))
    }
}

@Composable
private fun EditorialDetailList(
    state: EditorialState, host: DiscoveryHost, onAction: (EditorialAction) -> Unit,
    list: LazyListState, modifier: Modifier,
) {
    LazyColumn(state = list, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
        item("status") { EditorialDetailStatus(state, onAction) }
        state.detail?.let { detail -> item("header") { EditorialDetailHeader(detail.summary) } }
        items(state.places, key = { it.shop.id }) { place ->
            EditorialPlaceCard(place, state, host, onAction, Modifier.padding(horizontal = CoffeePeekDimens.spacing4))
        }
        if (state.detail != null && state.places.isEmpty()) item("empty") {
            CoffeePeekEmptyState(stringResource(Res.string.discovery_editorial_title),
                stringResource(Res.string.discovery_editorial_empty_places), CoffeePeekIcons.VisibilityOff)
        }
        item("pagination") { EditorialPagination(state, onAction) }
        item("inset") { Spacer(Modifier.navigationBarsPadding()) }
    }
}

@Composable
private fun EditorialDetailStatus(state: EditorialState, onAction: (EditorialAction) -> Unit) {
    when {
        state.isLoading -> CoffeePeekShimmer(Modifier.fillMaxWidth().height(220.dp).padding(16.dp))
        state.unavailable -> CoffeePeekEmptyState(stringResource(Res.string.discovery_editorial_unavailable),
            stringResource(Res.string.discovery_editorial_unavailable_message), CoffeePeekIcons.VisibilityOff,
            actionLabel = stringResource(Res.string.discovery_editorial_retry), onAction = { onAction(EditorialAction.Refresh) })
        state.failed -> CoffeePeekLoadErrorContent({ onAction(EditorialAction.Refresh) },
            retryLabel = stringResource(Res.string.discovery_editorial_retry))
    }
}

@Composable
private fun EditorialDetailPreview(dark: Boolean, fontScale: Float = 1f) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        EditorialDetailScreenContent(EditorialState(EditorialPlacement.Detail,
            detail = EditorialCollectionDetail(editorialPreviewSummary(), listOf(EditorialCollectionPlace(ShopSummary("coffee", "Why Knot?"),
                note = "Здесь варят отличный фильтр.")))), DiscoveryHost(), {}, {}, Modifier.width(380.dp).height(900.dp))
    }
}
@Preview @Composable private fun EditorialDetailLightPreview() = EditorialDetailPreview(false)
@Preview @Composable private fun EditorialDetailDarkPreview() = EditorialDetailPreview(true)
@Preview @Composable private fun EditorialDetailLargeLightPreview() = EditorialDetailPreview(false, 2f)
@Preview @Composable private fun EditorialDetailLargeDarkPreview() = EditorialDetailPreview(true, 2f)
