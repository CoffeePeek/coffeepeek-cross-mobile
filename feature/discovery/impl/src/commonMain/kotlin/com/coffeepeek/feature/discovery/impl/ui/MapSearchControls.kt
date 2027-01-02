package com.coffeepeek.feature.discovery.impl.ui


import com.coffeepeek.feature.discovery.impl.resources.Res
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_collapse
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_search_placeholder
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_truncated
import com.coffeepeek.feature.discovery.impl.resources.discovery_picker_back_to_list
import com.coffeepeek.feature.discovery.impl.resources.discovery_picker_search
import com.coffeepeek.feature.discovery.impl.resources.discovery_search_clear
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekCircularBackButton
import com.coffeepeek.core.designsystem.component.CoffeePeekSearchField
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.modifier.CoffeePeekGlassIconButton
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.DiscoveryFilters
import com.coffeepeek.feature.discovery.impl.map.MapAction
import com.coffeepeek.feature.discovery.impl.map.MapState
import com.coffeepeek.feature.discovery.impl.search.SearchAction
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** From the top down: the search row, the quick filters, [notice], then the truncation message or the suggestions. */
@Composable
internal fun MapSearchControls(
    state: MapState, dismissInput: () -> Unit, onAction: (MapAction) -> Unit,
    onToggleExpand: (() -> Unit)?, onOpenFilters: (() -> Unit)?, modifier: Modifier = Modifier,
    onSearchAction: (SearchAction) -> Unit,
    picker: MapPickerActions? = null,
    notice: @Composable () -> Unit = {},
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        Row(Modifier.padding(horizontal = CoffeePeekDimens.spacing4), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            if (picker != null) CoffeePeekCircularBackButton({ dismissInput(); picker.onShowList() }, stringResource(Res.string.discovery_picker_back_to_list))
            if (onToggleExpand != null) {
                CoffeePeekGlassIconButton({ dismissInput(); onToggleExpand() }, stringResource(Res.string.discovery_map_collapse), hazeState = null) {
                    CoffeePeekIcon(CoffeePeekIcons.Close, null, Modifier.size(22.dp))
                }
            }
            CoffeePeekSearchField(
                value = state.query, onValueChange = { onSearchAction(SearchAction.Query(it)) },
                placeholder = stringResource(if (picker != null) Res.string.discovery_picker_search else Res.string.discovery_map_search_placeholder),
                clearDescription = stringResource(Res.string.discovery_search_clear),
                fieldHeight = CoffeePeekDimens.buttonHeight, onSearch = dismissInput, modifier = Modifier.weight(1f),
            )
            if (onOpenFilters != null) DiscoveryFilterButton(state.filters.activeCount, { dismissInput(); onOpenFilters() })
        }
        if (onOpenFilters != null) DiscoveryQuickFilters(state.filters, { dismissInput(); onSearchAction(it) }, placesFirst = true)
        notice()
        if (state.isTruncated && !state.showSuggestions) Box(Modifier.padding(horizontal = CoffeePeekDimens.spacing4)) { MapTruncationNotice() }
        if (state.showSuggestions) Box(Modifier.padding(horizontal = CoffeePeekDimens.spacing4)) {
            MapSuggestions(state, onSelect = { dismissInput(); onAction(MapAction.SelectSuggestion(it)) })
        }
    }
}

@Composable
private fun MapTruncationNotice() {
    Surface(shape = RoundedCornerShape(CoffeePeekDimens.radiusMd), color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp, shadowElevation = 3.dp) {
        Text(stringResource(Res.string.discovery_map_truncated), style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = CoffeePeekDimens.spacing3, vertical = CoffeePeekDimens.spacing2))
    }
}

@Preview
@Composable
private fun MapSearchControlsPreview() = MapSearchControlsPreviewContent(false)

@Preview @Composable private fun MapSearchControlsDarkPreview() = MapSearchControlsPreviewContent(true)

@Composable
private fun MapSearchControlsPreviewContent(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    MapSearchControls(MapState(filters = DiscoveryFilters(tagIds = setOf("laptop-friendly")), isTruncated = true),
        {}, {}, {}, {}, onSearchAction = {})
}

