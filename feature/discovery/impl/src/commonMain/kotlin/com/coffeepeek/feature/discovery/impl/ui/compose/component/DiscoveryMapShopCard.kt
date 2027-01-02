package com.coffeepeek.feature.discovery.impl.ui.compose.component


import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.MapShopDetails
import com.coffeepeek.feature.discovery.api.MapOpeningHours
import com.coffeepeek.feature.discovery.domain.model.CoffeeWave
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.MapMarker
import com.coffeepeek.feature.discovery.impl.resources.*
import com.coffeepeek.feature.discovery.impl.ui.distanceLabel
import com.coffeepeek.feature.discovery.impl.ui.oneDecimal
import com.coffeepeek.feature.discovery.impl.ui.shopKindLabel
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * A shop on the map. Every card has the same three single-line rows, whatever is known about the shop:
 * [isPending] rows hold a placeholder and missing values are named, so the carousel never changes height.
 * With [onChoose] the card also has the picker's one action.
 */
@Composable
internal fun DiscoveryMapShopCard(shop: MapMarker, details: MapShopDetails?, isPending: Boolean,
    distance: Double?, onOpen: () -> Unit, onChoose: (() -> Unit)? = null) {
    CoffeePeekCard(onClick = onOpen, shape = RoundedCornerShape(CoffeePeekDimens.cardRadius), elevation = 6.dp,
        border = coffeePeekCardBorder(), contentPadding = PaddingValues(CoffeePeekDimens.spacing3)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            MapShopPhotos(shop, details?.photoUrls.orEmpty(), isPending)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
                    MapCardText(shop.title, MaterialTheme.typography.titleMedium, MaterialTheme.colorScheme.onSurface,
                        FontWeight.SemiBold, Modifier.weight(1f))
                    MapShopRating(details, isPending)
                }
                MapShopKind(shop, details, distance)
                MapShopHours(details, isPending)
            }
        }
        if (onChoose != null) CoffeePeekFilledButton(onChoose, Modifier.fillMaxWidth().padding(top = CoffeePeekDimens.spacing3)) {
            Text(stringResource(Res.string.discovery_picker_here))
        }
    }
}

/** Up to two more photos look out from behind the cover; a shop with one photo has no imitation of a stack. */
@Composable
private fun MapShopPhotos(shop: MapMarker, photos: List<String>, isPending: Boolean) {
    val shape = RoundedCornerShape(CoffeePeekDimens.radiusMd)
    Box(Modifier.size(92.dp), contentAlignment = if (photos.size > 1) Alignment.BottomStart else Alignment.Center) {
        photos.drop(1).take(MapStackTilts.size).withIndex().reversed().forEach { (index, photo) ->
            CoffeePeekImage(photo, modifier = Modifier.align(Alignment.TopEnd).size(80.dp).rotate(MapStackTilts[index]).clip(shape), contentDescription = null,
                contentScale = ContentScale.Crop)
        }
        val cover = Modifier.size(80.dp).clip(shape)
        val photo = photos.firstOrNull()
        when {
            photo != null -> CoffeePeekBrandedImage(photo, cover, shop.title, placeholderLabelSize = 8.sp)
            isPending -> CoffeePeekShimmer(cover)
            else -> CoffeePeekImagePlaceholder(cover, labelSize = 8.sp,
                contentDescription = stringResource(Res.string.discovery_map_photo_missing, shop.title))
        }
    }
}

private val MapStackTilts = listOf(4f, 11f)

@Composable
private fun MapShopRating(details: MapShopDetails?, isPending: Boolean) {
    val style = MaterialTheme.typography.labelMedium
    val rating = details?.rating?.takeIf { it > 0 }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isPending) MapCardPlaceholder(style, 48.dp)
        else {
            if (rating != null) {
                CoffeePeekIcon(CoffeePeekIcons.StarFilled, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(CoffeePeekDimens.spacing1))
                MapCardText(oneDecimal(rating), style, MaterialTheme.colorScheme.onSurface)
            }
            MapCardText(visitsLabel(details, rating != null), style)
        }
    }
}

@Composable
private fun visitsLabel(details: MapShopDetails?, rated: Boolean): String = when {
    details == null -> "—"
    rated -> if (details.reviewCount > 0) " (${details.reviewCount})" else ""
    details.reviewCount > 0 -> stringResource(Res.string.discovery_map_card_checkins, details.reviewCount)
    else -> stringResource(Res.string.discovery_map_card_no_checkins)
}

/** The kind comes with the marker, so this row is filled before the details arrive. */
@Composable
private fun MapShopKind(shop: MapMarker, details: MapShopDetails?, distance: Double?) {
    val wave = (details?.coffeeWave ?: shop.coffeeWave)?.let { stringResource(Res.string.discovery_wave_value, it.level) }
    val style = MaterialTheme.typography.bodySmall
    Row(horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        MapCardText(listOfNotNull(shopKindLabel(shop.kind), wave).joinToString(" · "), style, modifier = Modifier.weight(1f, fill = false))
        if (distance != null) MapCardText(distanceLabel(distance), style)
    }
}

@Composable
private fun MapShopHours(details: MapShopDetails?, isPending: Boolean) {
    val style = MaterialTheme.typography.bodySmall
    if (isPending) {
        val loading = stringResource(Res.string.discovery_map_card_loading)
        MapCardPlaceholder(style, 128.dp, Modifier.semantics { contentDescription = loading })
        return
    }
    val interval = details?.hours?.intervalLabel()
    val open = details?.isOpen == true && interval != null
    MapCardText(when {
        details == null -> stringResource(Res.string.discovery_map_card_unavailable)
        details.hours?.isClosed == true -> stringResource(Res.string.discovery_map_card_closed)
        interval == null -> stringResource(Res.string.discovery_map_card_hours_missing)
        else -> stringResource(Res.string.discovery_map_card_hours,
            stringResource(if (open) Res.string.discovery_map_card_open else Res.string.discovery_map_card_closed), interval)
    }, style, if (open) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MapCardText(text: String, style: TextStyle, color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    weight: FontWeight? = null, modifier: Modifier = Modifier) {
    Text(text, modifier, style = style, color = color, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** As tall as a line of [style] at the current font scale, so the value replaces it without moving anything. */
@Composable
private fun MapCardPlaceholder(style: TextStyle, width: Dp, modifier: Modifier = Modifier) {
    Box(modifier.width(width)) {
        Text(" ", style = style, maxLines = 1)
        CoffeePeekShimmer(Modifier.matchParentSize().padding(vertical = 2.dp), RoundedCornerShape(CoffeePeekDimens.spacing1))
    }
}

internal fun MapOpeningHours.intervalLabel(): String? {
    if (isClosed) return null
    val open = openTime?.split(":")?.take(2)?.joinToString(":") ?: return null
    val close = closeTime?.split(":")?.take(2)?.joinToString(":") ?: return null
    return "$open – $close"
}

@Composable private fun MapShopCardPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val shop = MapMarker("shop", "Coffee shop with quite a long name", Coordinates(53.9, 27.5), coffeeWave = CoffeeWave.Third)
    Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        DiscoveryMapShopCard(shop, MapShopDetails(null, 4.7, 3, true, MapOpeningHours(false, "09:00", "23:00"), photoUrls = listOf("a", "b", "c")), false, 350.0, {})
        DiscoveryMapShopCard(shop, null, true, 350.0, {})
        DiscoveryMapShopCard(shop.copy(title = "Cafe", coffeeWave = null), MapShopDetails(null, null, 0, false, null), false, null, {})
        DiscoveryMapShopCard(shop, null, false, null, {}, onChoose = {})
    }
}
@Preview @Composable private fun DiscoveryMapShopCardLightPreview() = MapShopCardPreview(false)
@Preview @Composable private fun DiscoveryMapShopCardDarkPreview() = MapShopCardPreview(true)
