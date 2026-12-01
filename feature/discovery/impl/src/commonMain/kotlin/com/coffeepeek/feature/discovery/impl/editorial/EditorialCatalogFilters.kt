package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekFilterChip
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.CityEntry
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialCatalogFilters(state: EditorialState, onAction: (EditorialAction) -> Unit) {
    var showingCities by remember { mutableStateOf(false) }
    val name = state.cities.firstOrNull { it.id == state.citySlug }?.name
    val label = name ?: state.citySlug ?: stringResource(Res.string.discovery_editorial_global)
    LaunchedEffect(state.active) { if (!state.active) showingCities = false }
    CoffeePeekFilterChip(label, state.citySlug != null, { showingCities = true },
        leadingIcon = CoffeePeekIcons.Location, trailingIcon = CoffeePeekIcons.ChevronDown, maxLines = 2)
    if (showingCities && state.active) {
        CoffeePeekSwipeDismissModalBottomSheet({ showingCities = false },
            stringResource(Res.string.discovery_editorial_city_close), maxSheetHeightFraction = 0.75f) {
            EditorialCityChoices(state.cities, state.citySlug) { slug ->
                showingCities = false
                onAction(EditorialAction.SelectCity(slug))
            }
        }
    }
}

@Composable
private fun EditorialFiltersPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Box(Modifier.width(360.dp).padding(16.dp)) {
        EditorialCatalogFilters(EditorialState(EditorialPlacement.Catalog, citySlug = "minsk",
            cities = listOf(CityEntry("minsk", "Мінск"), CityEntry("brest", "Брэст"))), {})
    }
}
@Preview @Composable private fun EditorialFiltersLightPreview() = EditorialFiltersPreview(false)
@Preview @Composable private fun EditorialFiltersDarkPreview() = EditorialFiltersPreview(true)
