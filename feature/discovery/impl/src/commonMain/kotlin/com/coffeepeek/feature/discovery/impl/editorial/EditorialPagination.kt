package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekPaginationStatus
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialPagination(state: EditorialState, onAction: (EditorialAction) -> Unit) {
    CoffeePeekPaginationStatus(state.loadingMore, state.loadMoreFailed, { onAction(EditorialAction.LoadMore) },
        fallbackMessage = stringResource(Res.string.discovery_editorial_error),
        retryLabel = stringResource(Res.string.discovery_editorial_retry))
    if (state.nextCursor != null && !state.loadingMore && !state.loadMoreFailed) {
        CoffeePeekTextButton({ onAction(EditorialAction.LoadMore) }, enabled = !state.isRefreshing) {
            Text(stringResource(Res.string.discovery_editorial_load_more))
        }
    }
}

@Composable
private fun EditorialPaginationPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Column(Modifier.padding(16.dp)) {
        EditorialPagination(EditorialState(EditorialPlacement.Catalog, nextCursor = "opaque"), {})
        EditorialPagination(EditorialState(EditorialPlacement.Detail, loadMoreFailed = true), {})
    }
}
@Preview @Composable private fun EditorialPaginationLightPreview() = EditorialPaginationPreview(false)
@Preview @Composable private fun EditorialPaginationDarkPreview() = EditorialPaginationPreview(true)
