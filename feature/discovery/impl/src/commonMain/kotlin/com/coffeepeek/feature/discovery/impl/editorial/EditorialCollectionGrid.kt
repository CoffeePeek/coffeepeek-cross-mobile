package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.EditorialCollectionsHost
import com.coffeepeek.feature.discovery.api.EditorialExposure
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionSummary
import org.jetbrains.compose.ui.tooling.preview.Preview

internal fun editorialColumnCount(width: Dp, fontScale: Float): Int = if (width < 340.dp || fontScale > 1.2f) 1 else 2

@Composable
internal fun EditorialCollectionGrid(
    collections: List<EditorialCollectionSummary>, state: EditorialState, host: EditorialCollectionsHost,
    onAction: (EditorialAction) -> Unit, modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = editorialColumnCount(maxWidth, LocalDensity.current.fontScale)
        Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            collections.chunked(columns).forEachIndexed { row, values ->
                EditorialCollectionGridRow(values, row * columns, columns, state, host, onAction)
            }
        }
    }
}

@Composable
internal fun EditorialCollectionGridRow(
    items: List<EditorialCollectionSummary>, offset: Int, columns: Int, state: EditorialState,
    host: EditorialCollectionsHost, onAction: (EditorialAction) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        items.forEachIndexed { index, item ->
            val exposure = EditorialExposure(state.placement.name.lowercase(), state.citySlug,
                item.slug, item.publishedRevisionId, offset + index + 1)
            EditorialCollectionCard(item, { onAction(EditorialAction.OpenCollection(item.slug)) },
                host.exposure(Modifier.weight(1f), exposure), enabled = !state.isRefreshing)
        }
        repeat(columns - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun EditorialGridPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    EditorialCollectionGrid(listOf(editorialPreviewSummary(), editorialPreviewSummary("На завтрак")),
        EditorialState(EditorialPlacement.Feed), EditorialCollectionsHost(), {}, Modifier.width(380.dp).padding(16.dp))
}
@Preview @Composable private fun EditorialGridLightPreview() = EditorialGridPreview(false)
@Preview @Composable private fun EditorialGridDarkPreview() = EditorialGridPreview(true)
