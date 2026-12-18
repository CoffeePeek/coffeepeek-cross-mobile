package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekShimmer
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.EditorialCollectionsHost
import com.coffeepeek.feature.discovery.api.EditorialExposure
import com.coffeepeek.feature.discovery.impl.resources.*
import com.coffeepeek.feature.discovery.impl.ui.DiscoverySectionTitle
import org.jetbrains.compose.ui.tooling.preview.Preview

private val EditorialFeedCardWidth = 216.dp

@Composable
internal fun EditorialFeedSectionContent(
    state: EditorialState, host: EditorialCollectionsHost, onAction: (EditorialAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.collections.isEmpty()) {
        if (state.isLoading) EditorialFeedSkeleton(modifier)
        return
    }
    Column(host.exposure(modifier.fillMaxWidth(), EditorialExposure("feed", state.citySlug)),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        DiscoverySectionTitle(stringResource(Res.string.discovery_editorial_title),
            { onAction(EditorialAction.OpenCatalog) }, Modifier.padding(horizontal = CoffeePeekDimens.spacing4),
            actionLabel = stringResource(Res.string.discovery_editorial_all))
        LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = CoffeePeekDimens.spacing4),
            horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            itemsIndexed(state.collections, key = { _, item -> item.slug }) { index, item ->
                val exposure = EditorialExposure(state.placement.name.lowercase(), state.citySlug,
                    item.slug, item.publishedRevisionId, index + 1)
                EditorialCollectionCard(item, { onAction(EditorialAction.OpenCollection(item.slug)) },
                    host.exposure(Modifier.width(EditorialFeedCardWidth), exposure), enabled = !state.isRefreshing,
                    aspectRatio = 1.25f)
            }
        }
    }
}

@Composable
private fun EditorialFeedSkeleton(modifier: Modifier = Modifier) {
    val description = stringResource(Res.string.discovery_editorial_loading)
    LazyRow(modifier.fillMaxWidth().semantics {
        contentDescription = description
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }, contentPadding = PaddingValues(horizontal = CoffeePeekDimens.spacing4),
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3), userScrollEnabled = false) {
        items(3) { CoffeePeekShimmer(Modifier.width(EditorialFeedCardWidth).aspectRatio(1.25f)) }
    }
}

@Composable
private fun EditorialFeedPreview(dark: Boolean, loading: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    EditorialFeedSectionContent(EditorialState(EditorialPlacement.Feed, isLoading = loading,
        collections = if (loading) emptyList() else listOf(editorialPreviewSummary(), editorialPreviewSummary("For breakfast", "breakfast"))),
        EditorialCollectionsHost(), {}, Modifier.width(380.dp))
}
@Preview @Composable private fun EditorialFeedLightPreview() = EditorialFeedPreview(false)
@Preview @Composable private fun EditorialFeedDarkPreview() = EditorialFeedPreview(true)
@Preview @Composable private fun EditorialFeedLoadingLightPreview() = EditorialFeedPreview(false, true)
@Preview @Composable private fun EditorialFeedLoadingDarkPreview() = EditorialFeedPreview(true, true)
