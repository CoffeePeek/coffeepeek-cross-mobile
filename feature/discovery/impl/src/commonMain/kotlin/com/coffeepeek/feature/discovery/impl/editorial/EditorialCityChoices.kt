package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekCheckmarkRow
import com.coffeepeek.core.designsystem.component.CoffeePeekCityLandmark
import com.coffeepeek.core.designsystem.component.CoffeePeekGroupSection
import com.coffeepeek.core.designsystem.component.CoffeePeekRowSeparator
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.CityEntry
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialCityChoices(cities: List<CityEntry>, selectedCity: String?, onSelect: (String?) -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
        CoffeePeekGroupSection(title = stringResource(Res.string.discovery_editorial_city)) {
            CoffeePeekCheckmarkRow(stringResource(Res.string.discovery_editorial_global), selectedCity == null, { onSelect(null) }) { CoffeePeekCityLandmark(null) }
            cities.forEach { city ->
                CoffeePeekRowSeparator()
                CoffeePeekCheckmarkRow(city.name, city.id == selectedCity, { onSelect(city.id) }) { CoffeePeekCityLandmark(city.id) }
            }
        }
    }
}

@Composable
private fun EditorialCityChoicesPreview(dark: Boolean, fontScale: Float = 1f) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        Box(Modifier.width(320.dp).heightIn(max = 600.dp)) {
            EditorialCityChoices(listOf(CityEntry("minsk", "Минск"), CityEntry("long", "Город с очень длинным названием")), "minsk", {})
        }
    }
}
@Preview @Composable private fun EditorialCitiesLightPreview() = EditorialCityChoicesPreview(false)
@Preview @Composable private fun EditorialCitiesDarkPreview() = EditorialCityChoicesPreview(true)
@Preview @Composable private fun EditorialCitiesLargeLightPreview() = EditorialCityChoicesPreview(false, 2f)
@Preview @Composable private fun EditorialCitiesLargeDarkPreview() = EditorialCityChoicesPreview(true, 2f)
