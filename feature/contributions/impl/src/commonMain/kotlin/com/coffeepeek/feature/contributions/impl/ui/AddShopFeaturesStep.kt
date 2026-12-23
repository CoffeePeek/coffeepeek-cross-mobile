package com.coffeepeek.feature.contributions.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekActionRow
import com.coffeepeek.core.designsystem.component.CoffeePeekRowSeparator
import com.coffeepeek.core.designsystem.component.CoffeePeekSearchField
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.contributions.domain.model.CatalogOption
import com.coffeepeek.feature.contributions.domain.model.Catalogs
import com.coffeepeek.feature.contributions.impl.resources.*
import com.coffeepeek.feature.contributions.impl.shop.AddShopAction
import com.coffeepeek.feature.contributions.impl.shop.AddShopState
import com.coffeepeek.feature.contributions.impl.ui.component.ContributionBrewMethodIcon
import com.coffeepeek.feature.contributions.impl.ui.component.ContributionPriceSelector
import com.coffeepeek.feature.contributions.impl.ui.component.ContributionRoasterLogo
import com.coffeepeek.feature.contributions.impl.ui.component.ContributionWaveSelector
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun StepFeatures(state: AddShopState, onAddRoaster: () -> Unit, onAction: (AddShopAction) -> Unit) {
    OptionalLegend()
    Text(
        stringResource(Res.string.contributions_shop_features_intro), style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = CoffeePeekDimens.spacing4),
    )
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing6)) {
        ContributionWaveSelector(state.coffeeWave) { onAction(AddShopAction.Wave(it)) }
        ContributionPriceSelector(state.priceRange) { onAction(AddShopAction.Price(it)) }
        val catalogs = state.catalogs
        CompactShopOptions(
            stringResource(Res.string.contributions_shop_roasters), catalogs.roasters, state.roasterIds,
            { onAction(AddShopAction.ToggleRoaster(it)) }, leading = { ContributionRoasterLogo(it) },
            search = true, footer = stringResource(Res.string.contributions_shop_roasters_footer), onAddRoaster = onAddRoaster,
        )
        CompactShopOptions(
            stringResource(Res.string.contributions_shop_brew_methods), catalogs.brewMethods, state.brewMethodIds,
            { onAction(AddShopAction.ToggleBrewMethod(it)) },
            leading = { item -> Box(Modifier.size(22.dp)) { ContributionBrewMethodIcon(item.name) } },
        )
        CheckmarkSection(stringResource(Res.string.contributions_shop_beans), catalogs.beans, state.beanIds, { onAction(AddShopAction.ToggleBean(it)) })
        CheckmarkSection(stringResource(Res.string.contributions_shop_equipment), catalogs.equipment, state.equipmentIds, { onAction(AddShopAction.ToggleEquipment(it)) })
    }
}

@Composable
private fun CompactShopOptions(
    title: String, items: List<CatalogOption>, selected: Set<String>, onToggle: (String) -> Unit,
    leading: @Composable (CatalogOption) -> Unit, search: Boolean = false,
    footer: String? = null, onAddRoaster: (() -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()
    val collapsed = compactShopOptions(items, selected)
    val visible = when {
        searching -> matchingShopRoasters(items, query)
        expanded -> items
        else -> collapsed
    }
    val canExpand = !searching && (expanded || collapsed.size < items.size)
    val noMatches = searching && visible.isEmpty()
    CheckmarkSection(
        title, visible, selected, onToggle, footer, leading,
        headerRow = if (search && items.isNotEmpty()) ({ ShopRoasterSearch(query) { query = it } }) else null,
        extraRows = if (canExpand || noMatches || onAddRoaster != null) ({
            if (noMatches) Text(
                stringResource(Res.string.contributions_shop_roaster_no_matches),
                modifier = Modifier.padding(CoffeePeekDimens.spacing4),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canExpand) {
                CoffeePeekActionRow(
                    if (expanded) stringResource(Res.string.contributions_editor_collapse)
                    else stringResource(Res.string.contributions_shop_show_all, items.size),
                    { expanded = !expanded },
                )
            }
            if (onAddRoaster != null) {
                if (canExpand || noMatches) CoffeePeekRowSeparator()
                CoffeePeekActionRow(stringResource(Res.string.contributions_shop_add_roaster), onAddRoaster, CoffeePeekIcons.Add)
            }
        }) else null,
    )
}

@Composable
private fun ShopRoasterSearch(query: String, onQuery: (String) -> Unit) {
    CoffeePeekSearchField(
        query, onQuery, stringResource(Res.string.contributions_shop_roaster_search),
        stringResource(Res.string.contributions_shop_roaster_clear_search),
        modifier = Modifier.fillMaxWidth().padding(CoffeePeekDimens.spacing3),
    )
}

internal fun compactShopOptions(items: List<CatalogOption>, selected: Set<String>): List<CatalogOption> =
    items.filterIndexed { index, item -> index < 5 || item.id in selected }

internal fun matchingShopRoasters(items: List<CatalogOption>, query: String): List<CatalogOption> =
    items.filter { it.name.contains(query.trim(), ignoreCase = true) }

@Composable
private fun ShopFeaturesPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val roasters = List(7) { CatalogOption("r$it", "Roaster ${it + 1}") }
    val methods = List(7) { CatalogOption("b$it", "Brew method ${it + 1}") }
    Surface {
        Column(Modifier.padding(16.dp)) {
            StepFeatures(AddShopState(catalogs = Catalogs(roasters = roasters, brewMethods = methods)), {}, {})
        }
    }
}

@Preview @Composable private fun ShopFeaturesLightPreview() = ShopFeaturesPreview(false)
@Preview @Composable private fun ShopFeaturesDarkPreview() = ShopFeaturesPreview(true)
