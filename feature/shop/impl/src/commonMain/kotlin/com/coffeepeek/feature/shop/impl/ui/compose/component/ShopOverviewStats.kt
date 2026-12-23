package com.coffeepeek.feature.shop.impl.ui.compose.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.text.coffeePeekPluralForm
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shop.domain.model.ShopOverview
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_overview_distance
import com.coffeepeek.feature.shop.impl.resources.shop_overview_no_rating
import com.coffeepeek.feature.shop.impl.resources.shop_overview_no_rating_value
import com.coffeepeek.feature.shop.impl.resources.shop_overview_reviews
import com.coffeepeek.feature.shop.impl.resources.shop_overview_reviews_few
import com.coffeepeek.feature.shop.impl.resources.shop_overview_reviews_one
import com.coffeepeek.feature.shop.impl.resources.shop_price_average_value
import com.coffeepeek.feature.shop.impl.resources.shop_price_high_value
import com.coffeepeek.feature.shop.impl.resources.shop_price_low_value
import com.coffeepeek.feature.shop.impl.resources.shop_price_title
import com.coffeepeek.feature.shop.impl.resources.shop_wave_title
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopPriceLevel
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopWave
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlin.math.round

private data class OverviewStatItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val weight: Float,
    val titleDescription: String? = null,
    val onClick: (() -> Unit)? = null,
    val showChevron: Boolean = false,
)

/** Distance comes from app composition's existing location state, without permission requests here. */
@Composable
internal fun ShopOverviewStats(
    overview: ShopOverview,
    onOpenCheckIns: () -> Unit,
    onOpenPriceInfo: () -> Unit,
    onOpenWaveInfo: () -> Unit,
    modifier: Modifier = Modifier,
    distanceLabel: String? = null,
) {
    val items = overviewStatItems(overview, distanceLabel, onOpenCheckIns, onOpenPriceInfo, onOpenWaveInfo)
    val rows = if (items.size <= 3) listOf(items) else items.chunked(2)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        rows.forEach { rowItems ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
            ) {
                rowItems.forEach { item ->
                    ShopOverviewInfoCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        icon = item.icon,
                        modifier = Modifier.weight(if (rows.size > 1) 1f else item.weight).fillMaxHeight(),
                        titleDescription = item.titleDescription,
                        onClick = item.onClick,
                        showChevron = item.showChevron,
                    )
                }
            }
        }
    }
}

@Composable
private fun overviewStatItems(
    overview: ShopOverview,
    distanceLabel: String?,
    onOpenCheckIns: () -> Unit,
    onOpenPriceInfo: () -> Unit,
    onOpenWaveInfo: () -> Unit,
): List<OverviewStatItem> = buildList {
    add(ratingItem(overview, onOpenCheckIns))
    distanceLabel?.takeIf(String::isNotBlank)?.let { label ->
        add(OverviewStatItem(label, stringResource(Res.string.shop_overview_distance), CoffeePeekIcons.Distance, 1f))
    }
    ShopPriceLevel.from(overview.priceRange)?.let { level ->
        add(
            OverviewStatItem(
                title = stringResource(level.valueResource()),
                subtitle = stringResource(Res.string.shop_price_title),
                icon = CoffeePeekIcons.AverageCheck,
                weight = 1.2f,
                onClick = onOpenPriceInfo,
            ),
        )
    }
    ShopWave.from(overview.coffeeWave)?.let { level ->
        add(
            OverviewStatItem(
                title = level.numeral,
                subtitle = stringResource(Res.string.shop_wave_title),
                icon = CoffeePeekIcons.CoffeeBean,
                weight = 1.1f,
                onClick = onOpenWaveInfo,
            ),
        )
    }
}

@Composable
private fun ratingItem(overview: ShopOverview, onOpenCheckIns: () -> Unit) = OverviewStatItem(
    title = overview.rating?.let(::formatRating) ?: stringResource(Res.string.shop_overview_no_rating_value),
    subtitle = stringResource(
        coffeePeekPluralForm(
            overview.reviewCount,
            Res.string.shop_overview_reviews_one,
            Res.string.shop_overview_reviews_few,
            Res.string.shop_overview_reviews,
        ),
        overview.reviewCount,
    ),
    icon = CoffeePeekIcons.StarFilled,
    weight = 1.3f,
    titleDescription = if (overview.rating == null) stringResource(Res.string.shop_overview_no_rating) else null,
    onClick = onOpenCheckIns,
    showChevron = true,
)

private fun ShopPriceLevel.valueResource(): StringResource = when (this) {
    ShopPriceLevel.Low -> Res.string.shop_price_low_value
    ShopPriceLevel.Average -> Res.string.shop_price_average_value
    ShopPriceLevel.High -> Res.string.shop_price_high_value
}

private fun formatRating(rating: Double): String {
    val tenths = round(rating * 10.0).toInt()
    return "${tenths / 10}.${tenths % 10}"
}

@Preview @Composable private fun ShopOverviewStatsLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopOverviewStats(previewOverview(), {}, {}, {}, distanceLabel = "350 m")
}

@Preview @Composable private fun ShopOverviewStatsDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopOverviewStats(previewOverview().copy(isOpen = false), {}, {}, {}, distanceLabel = "350 m")
}

private fun previewOverview() = ShopOverview(
    id = "preview", title = "Coffee shop", description = null,
    address = null, latitude = null, longitude = null,
    rating = 4.6, reviewCount = 12, isOpen = true, photos = emptyList(),
    priceRange = "$$",
    coffeeWave = 3,
)
