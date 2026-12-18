package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.EditorialExposure
import com.coffeepeek.feature.discovery.api.EditorialCollectionsHost
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialCatalogScreenContent(
    state: EditorialState, host: EditorialCollectionsHost, onBack: () -> Unit,
    onAction: (EditorialAction) -> Unit, modifier: Modifier = Modifier, bottomClearance: Dp = 0.dp,
) {
    val list = rememberLazyListState()
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CoffeePeekTopBar(stringResource(Res.string.discovery_editorial_title),
            stringResource(Res.string.discovery_editorial_back), onBack = onBack)
        EditorialCatalogList(state, host, onAction, list, Modifier.weight(1f), bottomClearance)
    }
}

@Composable
private fun EditorialCatalogList(
    state: EditorialState, host: EditorialCollectionsHost, onAction: (EditorialAction) -> Unit,
    list: LazyListState, modifier: Modifier, bottomClearance: Dp,
) {
    LazyColumn(state = list, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomClearance + 24.dp),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
        item("filters") { EditorialCatalogFilters(state, onAction) }
        item("status") { EditorialCatalogStatus(state, onAction) }
        itemsIndexed(state.collections, key = { _, collection -> collection.id }) { index, collection ->
            val exposure = EditorialExposure(state.placement.name.lowercase(), state.citySlug,
                collection.slug, collection.publishedRevisionId, index + 1)
            EditorialCollectionCard(collection, { onAction(EditorialAction.OpenCollection(collection.slug)) },
                host.exposure(Modifier.fillMaxWidth(), exposure), enabled = !state.isRefreshing)
        }
        item("pagination") { EditorialPagination(state, onAction) }
        item("inset") { Spacer(Modifier.navigationBarsPadding()) }
    }
}

@Composable
private fun EditorialCatalogStatus(state: EditorialState, onAction: (EditorialAction) -> Unit) {
    when {
        state.isLoading -> CoffeePeekShimmer(Modifier.fillMaxWidth().aspectRatio(CoffeePeekCollectionPhotoRatio))
        state.failed -> CoffeePeekLoadErrorContent({ onAction(EditorialAction.Refresh) },
            retryLabel = stringResource(Res.string.discovery_editorial_retry))
        state.collections.isEmpty() -> CoffeePeekEmptyState(stringResource(Res.string.discovery_editorial_title),
            stringResource(Res.string.discovery_editorial_empty), CoffeePeekIcons.VisibilityOff)
    }
}

@Composable
private fun EditorialCatalogPreview(dark: Boolean, fontScale: Float = 1f) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        EditorialCatalogScreenContent(EditorialState(EditorialPlacement.Catalog,
            collections = listOf(editorialPreviewSummary(), editorialPreviewSummary("For breakfast", "breakfast"))),
            EditorialCollectionsHost(), {}, {}, Modifier.width(380.dp).height(800.dp))
    }
}
@Preview @Composable private fun EditorialCatalogLightPreview() = EditorialCatalogPreview(false)
@Preview @Composable private fun EditorialCatalogDarkPreview() = EditorialCatalogPreview(true)
@Preview @Composable private fun EditorialCatalogLargeLightPreview() = EditorialCatalogPreview(false, 2f)
@Preview @Composable private fun EditorialCatalogLargeDarkPreview() = EditorialCatalogPreview(true, 2f)
