package com.coffeepeek.feature.discovery.impl.ui



import com.coffeepeek.feature.discovery.impl.resources.Res
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_my_location
import com.coffeepeek.feature.discovery.impl.resources.discovery_picker_list
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.modifier.CoffeePeekGlassIconButton
import com.coffeepeek.core.designsystem.modifier.coffeePeekLiquidGlass
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.feature.discovery.impl.map.MapAction
import com.coffeepeek.feature.discovery.impl.map.MapState
import com.coffeepeek.feature.discovery.impl.search.SearchAction
import com.coffeepeek.feature.discovery.api.MapOpeningHours
import com.coffeepeek.feature.discovery.api.MapShopDetails
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.MapMarker

/** From the bottom up: the selected card, the quick filters, the map buttons. [onSearchAction] is null where there are no filters. */
@Composable
internal fun BoxScope.MapOverlayControls(
    state: MapState, bottomClearance: Dp, dismissInput: () -> Unit, onAction: (MapAction) -> Unit,
    picker: MapPickerActions? = null, onSearchAction: ((SearchAction) -> Unit)? = null,
) {
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = bottomClearance + CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        MapButtons(onAction, picker?.let { { dismissInput(); it.onShowList() } })
        if (onSearchAction != null) DiscoveryQuickFilters(state.filters, { dismissInput(); onSearchAction(it) }, placesFirst = true)
        MapSelection(state, dismissInput, onAction, picker != null)
    }
}

@Preview
@Composable
private fun MapOverlayControlsPreview() = MapOverlayControlsPreviewContent(false)

@Preview
@Composable
private fun MapOverlayControlsDarkPreview() = MapOverlayControlsPreviewContent(true)

@Preview @Composable private fun MapPickerControlsPreview() = MapOverlayControlsPreviewContent(false, picker = true)
@Preview @Composable private fun MapPickerControlsDarkPreview() = MapOverlayControlsPreviewContent(true, picker = true)

@Composable
private fun MapOverlayControlsPreviewContent(dark: Boolean, picker: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    val shop = MapMarker("preview", "CoffeePeek Specialty Coffee", Coordinates(53.9, 27.56))
    val details = MapShopDetails(null, 4.5, 12, true, MapOpeningHours(false, "09:00", "21:00"))
    val state = MapState(carouselShops = listOf(shop), cardDetails = mapOf(shop.id to details))
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Box(Modifier.fillMaxWidth().height(480.dp)) {
            MapOverlayControls(state, 0.dp, {}, {}, MapPickerActions({}).takeIf { picker }, { _: SearchAction -> }.takeUnless { picker })
        }
    }
}


@Composable
private fun MapButtons(onAction: (MapAction) -> Unit, onShowList: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4), verticalAlignment = Alignment.CenterVertically) {
        if (onShowList != null) MapListControl(onShowList, Modifier)
        Spacer(Modifier.weight(1f))
        CoffeePeekGlassIconButton(
            { onAction(MapAction.RequestMyLocation) }, stringResource(Res.string.discovery_map_my_location),
        ) {
            CoffeePeekIcon(CoffeePeekIcons.Navigation, null, Modifier.size(24.dp))
        }
    }
}

@Composable
private fun MapListControl(onClick: () -> Unit, modifier: Modifier) {
    Row(modifier.heightIn(min = CoffeePeekDimens.glassControlSize).coffeePeekLiquidGlass(CircleShape, hazeState = null)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = CoffeePeekDimens.spacing4),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        CoffeePeekIcon(CoffeePeekIcons.List, null, Modifier.size(20.dp))
        Text(stringResource(Res.string.discovery_picker_list), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun MapSelection(state: MapState, dismissInput: () -> Unit, onAction: (MapAction) -> Unit, picksShop: Boolean) {
    val zone = state.selectedZone
    if (zone != null) {
        MapZoneCard(zone, { onAction(MapAction.ShowZoneShops) }, { onAction(MapAction.ClearZone) },
            Modifier.padding(horizontal = CoffeePeekDimens.spacing4))
    } else if (state.hasCarousel) MapShopCarousel(state, dismissInput, onAction, picksShop = picksShop)
}
