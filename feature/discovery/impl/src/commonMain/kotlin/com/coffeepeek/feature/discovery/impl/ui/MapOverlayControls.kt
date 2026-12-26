package com.coffeepeek.feature.discovery.impl.ui



import com.coffeepeek.feature.discovery.impl.resources.Res
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_my_location
import com.coffeepeek.feature.discovery.impl.resources.discovery_picker_list
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import com.coffeepeek.feature.discovery.api.MapOpeningHours
import com.coffeepeek.feature.discovery.api.MapShopDetails
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.MapMarker

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MapOverlayControls(
    state: MapState, bottomClearance: Dp, dismissInput: () -> Unit, onAction: (MapAction) -> Unit,
    picker: MapPickerActions? = null,
) {
    var selectionHeightPx by remember { mutableIntStateOf(0) }
    val selectionHeight = with(LocalDensity.current) { selectionHeightPx.toDp() }
    val hasCard = state.selectedZone != null || state.hasCarousel
    val controlsBottom = bottomClearance + CoffeePeekDimens.spacing4 +
        if (hasCard) selectionHeight + CoffeePeekDimens.spacing3 else 0.dp
    MapLocationControl(controlsBottom, onAction)
    if (picker != null) MapListControl({ dismissInput(); picker.onShowList() },
        Modifier.align(Alignment.BottomStart).padding(start = CoffeePeekDimens.spacing4, bottom = controlsBottom))
    MapSelection(state, bottomClearance, dismissInput, onAction, picker != null) { selectionHeightPx = it }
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
            MapOverlayControls(state, 0.dp, {}, {}, MapPickerActions({}).takeIf { picker })
        }
    }
}


/** Stays just above whichever card is shown, so neither the shop nor the zone card can cover it. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.MapLocationControl(
    bottom: Dp, onAction: (MapAction) -> Unit,
) {
    CoffeePeekGlassIconButton(
        { onAction(MapAction.RequestMyLocation) }, stringResource(Res.string.discovery_map_my_location),
        Modifier.align(Alignment.BottomEnd).padding(end = CoffeePeekDimens.spacing4, bottom = bottom),
    ) {
        CoffeePeekIcon(CoffeePeekIcons.Navigation, null, Modifier.size(24.dp))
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
private fun androidx.compose.foundation.layout.BoxScope.MapSelection(
    state: MapState, bottomClearance: Dp, dismissInput: () -> Unit, onAction: (MapAction) -> Unit, picksShop: Boolean,
    onHeight: (Int) -> Unit,
) {
    val zone = state.selectedZone
    if (zone != null) {
        MapZoneCard(
            zone, { onAction(MapAction.ShowZoneShops) }, { onAction(MapAction.ClearZone) },
            Modifier.align(Alignment.BottomCenter).padding(start = CoffeePeekDimens.spacing4, end = CoffeePeekDimens.spacing4, bottom = bottomClearance + CoffeePeekDimens.spacing4)
                .onSizeChanged { onHeight(it.height) },
        )
    } else if (state.hasCarousel) {
        MapShopCarousel(state, dismissInput, onAction, Modifier.align(Alignment.BottomCenter)
            .padding(bottom = bottomClearance + CoffeePeekDimens.spacing4).onSizeChanged { onHeight(it.height) }, picksShop)
    }
}
