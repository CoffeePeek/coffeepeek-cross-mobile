package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.coffeepeek.core.designsystem.component.CoffeePeekBrandedImage
import com.coffeepeek.core.designsystem.component.CoffeePeekCard
import com.coffeepeek.core.designsystem.component.CoffeePeekImagePlaceholder
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.ShopSummary
import com.coffeepeek.feature.discovery.domain.rules.distanceMeters
import org.jetbrains.compose.ui.tooling.preview.Preview

/** A choice of place, with only the details needed to identify its branch. */
@Composable
internal fun CheckInShopPickerRow(shop: ShopSummary, location: Coordinates?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val distance = shop.distanceMeters ?: location?.let { user ->
        shop.coordinates?.let { distanceMeters(user, it) }
    }
    CoffeePeekCard(modifier = modifier, onClick = onClick, elevation = 0.dp,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(CoffeePeekDimens.spacing3)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            val photo = shop.photoUrl
            val thumbnail = Modifier.size(56.dp).clip(RoundedCornerShape(CoffeePeekDimens.radiusSm))
            if (photo.isNullOrBlank()) CoffeePeekImagePlaceholder(thumbnail, labelSize = 7.sp)
            else CoffeePeekBrandedImage(photo, thumbnail, shop.title, placeholderLabelSize = 7.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(shop.title, style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                PickerRowPlace(shop.address?.takeIf(String::isNotBlank), distance?.let { distanceLabel(it) })
            }
        }
    }
}

/** A long address is cut before the distance, which tells two branches apart. */
@Composable
private fun PickerRowPlace(address: String?, distance: String?) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row {
        if (address != null) Text(address, Modifier.weight(1f, fill = false), style = style, color = color,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (distance != null) Text(if (address != null) " · $distance" else distance, style = style, color = color, maxLines = 1)
    }
}

@Preview @Composable private fun CheckInShopPickerRowLightPreview() = CoffeePeekTheme(darkTheme = false) {
    CheckInShopPickerRow(ShopSummary("shop", "The Coffee Room", address = "20 Petra Mstislavtsa St",
        distanceMeters = 850.0), null, onClick = {})
}

@Preview @Composable private fun CheckInShopPickerRowDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    CheckInShopPickerRow(ShopSummary("shop", "The Coffee Room", address = "20 Petra Mstislavtsa St",
        distanceMeters = 850.0), null, onClick = {})
}
