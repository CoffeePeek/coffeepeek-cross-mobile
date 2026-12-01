package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.CityEntry
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialCatalogFilters(state: EditorialState, onAction: (EditorialAction) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        EditorialCitySelector(state, onAction)
        CoffeePeekFilterChip(stringResource(Res.string.discovery_editorial_only_global), state.onlyGlobal,
            { onAction(EditorialAction.GlobalOnly(!state.onlyGlobal)) }, maxLines = 2)
    }
}

@Composable
private fun EditorialCitySelector(state: EditorialState, onAction: (EditorialAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val name = state.cities.firstOrNull { it.id == state.citySlug }?.name
    val label = name ?: state.citySlug ?: stringResource(Res.string.discovery_editorial_global)
    Box {
        CoffeePeekTextButton({ expanded = true }, enabled = state.cities.isNotEmpty()) {
            CoffeePeekIcon(CoffeePeekIcons.Location, null, Modifier.size(18.dp))
            Text("${stringResource(Res.string.discovery_editorial_city)}: $label", Modifier.padding(horizontal = 8.dp),
                style = MaterialTheme.typography.bodyLarge)
            CoffeePeekIcon(CoffeePeekIcons.ChevronDown, null, Modifier.size(16.dp))
        }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(Res.string.discovery_editorial_global)) },
                onClick = {
                    expanded = false
                    onAction(EditorialAction.SelectCity(null))
                })
            state.cities.forEach { city ->
                DropdownMenuItem(text = { Text(city.name) },
                    onClick = {
                        expanded = false
                        onAction(EditorialAction.SelectCity(city.id))
                    })
            }
        }
    }
}

@Composable
private fun EditorialFiltersPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    EditorialCatalogFilters(EditorialState(EditorialPlacement.Catalog, citySlug = "minsk",
        cities = listOf(CityEntry("minsk", "Мінск"), CityEntry("brest", "Брэст"))), {})
}
@Preview @Composable private fun EditorialFiltersLightPreview() = EditorialFiltersPreview(false)
@Preview @Composable private fun EditorialFiltersDarkPreview() = EditorialFiltersPreview(true)
