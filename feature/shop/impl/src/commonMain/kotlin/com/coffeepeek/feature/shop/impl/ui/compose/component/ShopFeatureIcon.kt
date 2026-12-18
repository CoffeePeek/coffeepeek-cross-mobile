package com.coffeepeek.feature.shop.impl.ui.compose.component

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.icons.CoffeePeekBrewIcons
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekShopTagIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shop.domain.model.ShopFeature
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Decorative icon: the adjacent feature label supplies its accessible meaning. */
@Composable
internal fun ShopFeatureIcon(feature: ShopFeature, modifier: Modifier = Modifier) {
    CoffeePeekIcon(shopFeaturePainter(feature), null, modifier)
}

@Composable
internal fun shopFeaturePainter(feature: ShopFeature): Painter = if (feature.isBrewMethod) {
    painterResource(shopBrewArtwork(feature.name))
} else rememberVectorPainter(CoffeePeekShopTagIcons.forSlug(feature.slug ?: feature.name))

internal fun shopBrewArtwork(value: String): org.jetbrains.compose.resources.DrawableResource =
    CoffeePeekBrewIcons.forCatalogName(value)

@Preview @Composable private fun ShopFeatureIconLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopFeatureIcon(ShopFeature("V60", "v60", true), Modifier.size(28.dp))
}
@Preview @Composable private fun ShopFeatureIconDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopFeatureIcon(ShopFeature("V60", "v60", true), Modifier.size(28.dp))
}
@Preview @Composable private fun ShopTagIconLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopFeatureIcon(ShopFeature("Можно с животными", "pet_friendly", false), Modifier.size(28.dp))
}
@Preview @Composable private fun ShopTagIconDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopFeatureIcon(ShopFeature("Можно с животными", "pet_friendly", false), Modifier.size(28.dp))
}
