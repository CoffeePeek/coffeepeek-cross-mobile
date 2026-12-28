package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

private val StatusHeight = 28.dp
private val ChevronHeight = 18.dp

/** [CoffeePeekShopCard] before its data arrives. The same cover and rows, so the real card takes its place without a jump. */
@Composable
fun CoffeePeekShopCardSkeleton(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(CoffeePeekDimens.cardRadius)
    val type = MaterialTheme.typography
    Column(modifier.clip(shape).background(MaterialTheme.colorScheme.surface).border(coffeePeekCardBorder(), shape)) {
        CoffeePeekShimmer(Modifier.fillMaxWidth().aspectRatio(2f), RectangleShape)
        Column(
            Modifier.padding(start = CoffeePeekDimens.spacing4, top = CoffeePeekDimens.spacing3,
                end = CoffeePeekDimens.spacing4, bottom = CoffeePeekDimens.spacing4),
            verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
        ) {
            SkeletonLine(type.titleLarge, 0.6f, StatusHeight)
            SkeletonLine(type.labelSmall, 0.8f)
            SkeletonLine(type.labelSmall, 0.45f, ChevronHeight)
        }
    }
}

@Composable
private fun SkeletonLine(style: TextStyle, widthFraction: Float, minimumHeight: Dp = 0.dp) {
    val line = with(LocalDensity.current) { style.lineHeight.toDp() }
    Box(Modifier.fillMaxWidth().height(line.coerceAtLeast(minimumHeight)), contentAlignment = Alignment.CenterStart) {
        CoffeePeekShimmer(Modifier.fillMaxWidth(widthFraction).height(line * 0.7f), RoundedCornerShape(CoffeePeekDimens.radiusSm))
    }
}

@Composable
private fun ShopCardSkeletonPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CoffeePeekShopCardSkeleton(Modifier.width(280.dp))
}

@Preview @Composable private fun CoffeePeekShopCardSkeletonLightPreview() = ShopCardSkeletonPreview(false)
@Preview @Composable private fun CoffeePeekShopCardSkeletonDarkPreview() = ShopCardSkeletonPreview(true)
