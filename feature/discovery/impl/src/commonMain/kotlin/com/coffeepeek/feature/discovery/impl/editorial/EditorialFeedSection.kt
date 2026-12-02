package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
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
        EditorialCollectionGrid(state.collections.take(2), state, host, onAction,
            Modifier.padding(horizontal = CoffeePeekDimens.spacing4))
    }
}

@Composable
private fun EditorialFeedSkeleton(modifier: Modifier = Modifier) {
    val description = stringResource(Res.string.discovery_editorial_loading)
    Row(modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4).semantics {
        contentDescription = description
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        repeat(2) { CoffeePeekShimmer(Modifier.weight(1f).height(160.dp)) }
    }
}

@Composable
private fun EditorialFeedPreview(dark: Boolean, loading: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    EditorialFeedSectionContent(EditorialState(EditorialPlacement.Feed, isLoading = loading,
        collections = if (loading) emptyList() else listOf(editorialPreviewSummary(), editorialPreviewSummary("На завтрак"))),
        EditorialCollectionsHost(), {}, Modifier.width(380.dp))
}
@Preview @Composable private fun EditorialFeedLightPreview() = EditorialFeedPreview(false)
@Preview @Composable private fun EditorialFeedDarkPreview() = EditorialFeedPreview(true)
@Preview @Composable private fun EditorialFeedLoadingLightPreview() = EditorialFeedPreview(false, true)
@Preview @Composable private fun EditorialFeedLoadingDarkPreview() = EditorialFeedPreview(true, true)
