package com.coffeepeek.feature.shop.impl.ui.compose.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shop.domain.model.BranchCoffee
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_branch_shelf
import com.coffeepeek.feature.shop.impl.resources.shop_branch_weights
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ShopBranchShelf(coffees: List<BranchCoffee>, onOpen: (String) -> Unit) {
    val inset = CoffeePeekDimens.spacing4
    Column(Modifier.fillMaxWidth().padding(vertical = CoffeePeekDimens.spacing3),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        Box(Modifier.padding(horizontal = inset)) { ShopSectionTitle(stringResource(Res.string.shop_branch_shelf)) }
        key(coffees) {
            LazyRow(contentPadding = PaddingValues(horizontal = inset),
                horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
                items(coffees, key = { it.slug }) { coffee ->
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.width(220.dp).clickable(role = Role.Button) { onOpen(coffee.slug) }.padding(inset),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(coffee.name, style = MaterialTheme.typography.titleMedium)
                            Text(coffee.roaster, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(Res.string.shop_branch_weights, coffee.grams.joinToString(" · ")),
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

private val sampleShelf = listOf(BranchCoffee("sample", "Эфиопия", "Местная обжарка", listOf(250, 500)))
@Preview @Composable private fun ShopBranchShelfLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopBranchShelf(sampleShelf) {}
}
@Preview @Composable private fun ShopBranchShelfDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopBranchShelf(sampleShelf) {}
}
