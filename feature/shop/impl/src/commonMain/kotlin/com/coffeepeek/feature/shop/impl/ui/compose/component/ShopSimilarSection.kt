package com.coffeepeek.feature.shop.impl.ui.compose.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekBrandedImage
import com.coffeepeek.core.designsystem.component.CoffeePeekImagePlaceholder
import com.coffeepeek.core.designsystem.component.CoffeePeekShopCard
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shop.api.ShopExposure
import com.coffeepeek.feature.shop.domain.model.SimilarShop
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_similar_title
import com.coffeepeek.feature.shop.impl.ui.data.formatShopRating
import com.coffeepeek.feature.shop.impl.ui.data.shopExposure
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ShopSimilarSection(shops: List<SimilarShop>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val inset = CoffeePeekDimens.spacing4
    Column(modifier.fillMaxWidth().shopExposure(ShopExposure.Similar),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        Box(Modifier.padding(horizontal = inset)) { ShopSectionTitle(stringResource(Res.string.shop_similar_title)) }
        LazyRow(contentPadding = PaddingValues(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            items(shops, key = { it.slug }) { shop -> ShopSimilarCard(shop, Modifier.width(260.dp)) { onOpen(shop.slug) } }
        }
    }
}

@Composable
private fun ShopSimilarCard(shop: SimilarShop, modifier: Modifier, onOpen: () -> Unit) {
    CoffeePeekShopCard(
        title = shop.title,
        kindLabel = "",
        modifier = modifier,
        rating = shop.rating,
        ratingText = shop.rating?.let(::formatShopRating).orEmpty(),
        ratingCount = shop.reviewCount,
        locationSummary = shop.address,
        detailsOnPhoto = true,
        onClick = onOpen,
        cover = {
            val photo = shop.photoUrl
            if (photo != null) CoffeePeekBrandedImage(photo, Modifier.fillMaxSize(), shop.title)
            else CoffeePeekImagePlaceholder(Modifier.fillMaxSize(), contentDescription = shop.title)
        },
    )
}

private val sampleSimilar = listOf(
    SimilarShop("lab", "Taste Lab", "12 Quiet Street", rating = 4.8, reviewCount = 24),
    SimilarShop("corner", "A corner coffee shop with a long name by the park", "3 Station Square, entrance from the yard"),
)
@Preview @Composable private fun ShopSimilarSectionLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopSimilarSection(sampleSimilar, {})
}
@Preview @Composable private fun ShopSimilarSectionDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopSimilarSection(sampleSimilar, {})
}
