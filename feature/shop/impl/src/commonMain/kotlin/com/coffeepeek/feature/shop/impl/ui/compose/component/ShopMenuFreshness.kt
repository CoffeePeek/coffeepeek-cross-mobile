package com.coffeepeek.feature.shop.impl.ui.compose.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_menu_updated
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ShopMenuFreshness(
    updatedLabel: String?,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (updatedLabel.isNullOrBlank()) return
    Text(stringResource(Res.string.shop_menu_updated, updatedLabel), modifier,
        style = MaterialTheme.typography.labelSmall, color = contentColor)
}

@Preview @Composable private fun ShopMenuFreshnessLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopMenuFreshness("03.10.2026")
}
@Preview @Composable private fun ShopMenuFreshnessDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopMenuFreshness("03.10.2026")
}
