package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** [CoffeePeekRoasterCard] before its data arrives: the same logo, text and counter places. */
@Composable
fun CoffeePeekRoasterCardSkeleton(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(CoffeePeekDimens.cardRadius)
    val line = RoundedCornerShape(CoffeePeekDimens.radiusSm)
    Column(
        modifier.clip(shape).background(MaterialTheme.colorScheme.surface).border(coffeePeekCardBorder(), shape)
            .padding(CoffeePeekDimens.spacing3),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            CoffeePeekShimmer(Modifier.size(64.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
                CoffeePeekShimmer(Modifier.fillMaxWidth(0.6f).height(18.dp), line)
                CoffeePeekShimmer(Modifier.fillMaxWidth(0.9f).height(12.dp), line)
                CoffeePeekShimmer(Modifier.fillMaxWidth(0.7f).height(12.dp), line)
            }
        }
        CoffeePeekShimmer(Modifier.fillMaxWidth(0.8f).height(20.dp), line)
    }
}

@Composable
private fun RoasterCardSkeletonPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CoffeePeekRoasterCardSkeleton(Modifier.width(320.dp))
}

@Preview @Composable private fun CoffeePeekRoasterCardSkeletonLightPreview() = RoasterCardSkeletonPreview(false)
@Preview @Composable private fun CoffeePeekRoasterCardSkeletonDarkPreview() = RoasterCardSkeletonPreview(true)
