package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekSecondaryAccent
import com.coffeepeek.core.designsystem.theme.coffeePeekStatusForeground
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val MAX_LOGOS = 3
private val LogoSize = 36.dp
private val LogoStep = 22.dp

/**
 * The coffee shop card of the catalogue, the discovery row and the search results. It knows no feature models and loads no images: the cover, the roaster logos,
 * the brew method chips and the favorite control are slots, the texts come from the caller (so they are localized there).
 *
 * @param rating a badge at the top start of the cover with the value and, when [ratingCount] is above zero, the count; none without a rating.
 * @param statusLabel the open/closed pill beside the title (null hides it), green when [isOpen], red otherwise.
 * @param kindLabel the kind of the place, followed by the price marks ([priceLevel]) and the first [tag] when there are any.
 * @param roasterLogoCount at most three overlapping logos at the bottom end of the cover; [roasterLogo] draws the one of an index.
 * @param favorite placed at the top end of the cover, opposite the rating.
 * A null [onClick] makes a read-only card.
 */
@Composable
fun CoffeePeekShopCard(
    title: String,
    kindLabel: String,
    modifier: Modifier = Modifier,
    rating: Double? = null,
    ratingText: String = "",
    ratingCount: Int = 0,
    isNew: Boolean = false,
    newLabel: String = "",
    statusLabel: String? = null,
    isOpen: Boolean = false,
    locationSummary: String? = null,
    priceLevel: Int? = null,
    tag: String? = null,
    onClick: (() -> Unit)? = null,
    cover: @Composable BoxScope.() -> Unit,
    roasterLogoCount: Int = 0,
    roasterLogo: @Composable BoxScope.(Int) -> Unit = {},
    brewMethods: (@Composable () -> Unit)? = null,
    favorite: (@Composable () -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(enabled = onClick != null, role = Role.Button, onClick = { onClick?.invoke() }),
        shape = RoundedCornerShape(CoffeePeekDimens.radiusXl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = coffeePeekCardBorder(),
    ) {
        Column {
            ShopCardCover(rating, ratingText, ratingCount, isNew, newLabel, cover, roasterLogoCount, roasterLogo, favorite)
            ShopCardDetails(title, statusLabel, isOpen, locationSummary, kindLabel, priceLevel, tag, brewMethods)
        }
    }
}

@Composable
private fun ShopCardCover(
    rating: Double?, ratingText: String, ratingCount: Int, isNew: Boolean, newLabel: String,
    cover: @Composable BoxScope.() -> Unit, roasterLogoCount: Int,
    roasterLogo: @Composable BoxScope.(Int) -> Unit, favorite: (@Composable () -> Unit)?,
) {
    CoffeePeekPhotoBackdrop(
        Modifier.fillMaxWidth().aspectRatio(2f)
            .clip(RoundedCornerShape(topStart = CoffeePeekDimens.radiusXl, topEnd = CoffeePeekDimens.radiusXl))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        photo = cover,
        overlay = {
            if (rating != null && rating > 0) {
                RatingBadge(ratingText, ratingCount, Modifier.align(Alignment.TopStart).padding(CoffeePeekDimens.spacing3))
            }
            if (isNew) NewBadge(newLabel, Modifier.align(Alignment.BottomStart).padding(CoffeePeekDimens.spacing3))
            Box(Modifier.align(Alignment.TopEnd).padding(CoffeePeekDimens.spacing1)) {
                favorite?.invoke()
            }
            ShopCardLogos(roasterLogoCount, roasterLogo)
        },
    )
}

@Composable
private fun BoxScope.ShopCardLogos(roasterLogoCount: Int, roasterLogo: @Composable BoxScope.(Int) -> Unit) {
    val logos = roasterLogoCount.coerceIn(0, MAX_LOGOS)
    if (logos > 0) Box(Modifier.align(Alignment.BottomEnd).padding(CoffeePeekDimens.spacing3).width(LogoSize + LogoStep * (logos - 1)).height(LogoSize)) {
        repeat(logos) { index ->
            Box(
                Modifier.offset(x = LogoStep * index).size(LogoSize).clip(CircleShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) { roasterLogo(index) }
        }
    }
}

@Composable
private fun ShopCardDetails(
    title: String, statusLabel: String?, isOpen: Boolean, locationSummary: String?,
    kindLabel: String, priceLevel: Int?, tag: String?, brewMethods: (@Composable () -> Unit)?,
) {
    Column(
        Modifier.padding(start = CoffeePeekDimens.spacing4, top = CoffeePeekDimens.spacing3, end = CoffeePeekDimens.spacing4, bottom = CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
    ) {
        ShopCardTitle(title, statusLabel, isOpen)
        brewMethods?.invoke()
        if (!locationSummary.isNullOrBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            CoffeePeekIcon(CoffeePeekIcons.Location, contentDescription = null,
                tint = MaterialTheme.colorScheme.coffeePeekSecondaryAccent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(2.dp))
            Text(locationSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (LocalDensity.current.fontScale > 1.2f) 3 else 1, overflow = TextOverflow.Ellipsis)
        }
        ShopCardSummary(kindLabel, priceLevel, tag)
    }
}

@Composable
private fun ShopCardTitle(title: String, statusLabel: String?, isOpen: Boolean) {
    if (LocalDensity.current.fontScale > 1.2f) {
        Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (statusLabel != null) StatusBadge(statusLabel, isOpen, Modifier)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (statusLabel != null) StatusBadge(statusLabel, isOpen, Modifier.padding(start = CoffeePeekDimens.spacing2))
    }
}

@Composable
private fun ShopCardSummary(kindLabel: String, priceLevel: Int?, tag: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(kindLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (priceLevel != null && priceLevel > 0) {
                Separator()
                // Prod proportions: the symbol drawn at 90% of 8 dp, one dp apart.
                CoffeePeekBynPriceIndicators(priceLevel, iconWidth = 8.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant, spacing = 2.dp)
            }
            if (!tag.isNullOrBlank()) {
                Separator()
                Text(
                    tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        CoffeePeekIcon(CoffeePeekIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/** A small rounded chip with an optional icon, for the brew methods of a card. */
@Composable
fun CoffeePeekShopInfoChip(text: String, modifier: Modifier = Modifier, icon: (@Composable () -> Unit)? = null) {
    val shape = RoundedCornerShape(CoffeePeekDimens.radiusLg)
    Row(
        modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = CoffeePeekDimens.spacing2, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.invoke()
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NewBadge(label: String, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(CoffeePeekDimens.radiusLg)).background(CoffeePeekColors.DarkSurface)
            .padding(horizontal = CoffeePeekDimens.spacing3, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1),
    ) {
        CoffeePeekIcon(CoffeePeekIcons.Sparkle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RatingBadge(text: String, count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(CoffeePeekDimens.radiusLg)).background(CoffeePeekColors.PhotoBadgeOverlay).padding(horizontal = CoffeePeekDimens.spacing2, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoffeePeekIcon(CoffeePeekIcons.StarFilled, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
        if (count > 0) Text("($count)", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
    }
}

@Composable
private fun StatusBadge(label: String, isOpen: Boolean, modifier: Modifier) {
    val color = if (isOpen) CoffeePeekColors.Success else MaterialTheme.colorScheme.error
    val foreground = MaterialTheme.colorScheme.coffeePeekStatusForeground(isOpen)
    Row(
        modifier.clip(RoundedCornerShape(CoffeePeekDimens.radiusSm)).background(color.copy(alpha = 0.14f)).padding(horizontal = CoffeePeekDimens.spacing2, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(foreground))
        Text(label, style = MaterialTheme.typography.labelSmall, color = foreground, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Separator() = Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun ShopCardPreviewContent(darkTheme: Boolean) = CoffeePeekTheme(darkTheme = darkTheme) {
    androidx.compose.material3.Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CoffeePeekShopCard(
                title = "Sandbox Cafe", kindLabel = "Specialty", rating = 4.5, ratingText = "4.5", ratingCount = 12, isNew = true, newLabel = "Новое",
                statusLabel = "ОТКРЫТО", isOpen = true, locationSummary = "Тестовая улица, 1 • 250 м от вас", priceLevel = 2, tag = "Wi-Fi", onClick = {},
                cover = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) }, roasterLogoCount = 2,
                roasterLogo = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.outline)) },
                brewMethods = { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { CoffeePeekShopInfoChip("V60"); CoffeePeekShopInfoChip("+1") } },
                favorite = { CoffeePeekLikeButton(selected = true, contentDescription = "В избранном", onClick = {}, overImage = true) },
            )
            CoffeePeekShopCard(
                title = "Закрытая кофейня с очень длинным названием для проверки обрезки", kindLabel = "Кофейня", statusLabel = "ЗАКРЫТО",
                cover = { Box(Modifier.fillMaxSize()) },
            )
        }
    }
}

@Preview @Composable private fun CoffeePeekShopCardLightPreview() = ShopCardPreviewContent(darkTheme = false)
@Preview @Composable private fun CoffeePeekShopCardDarkPreview() = ShopCardPreviewContent(darkTheme = true)

@Composable
private fun ShopCardLargePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
        CoffeePeekShopCard(
            title = "Кофейня с собственной обжаркой на длинной улице", kindLabel = "Кофейня",
            statusLabel = "ОТКРЫТО", isOpen = true, modifier = Modifier.width(280.dp),
            rating = 4.8, ratingText = "4.8", ratingCount = 128, isNew = true, newLabel = "Новое",
            locationSummary = "Проспект Независимости, 123, вход со стороны внутреннего двора",
            cover = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
        )
    }
}

@Preview @Composable private fun CoffeePeekShopCardLargeLightPreview() = ShopCardLargePreview(false)
@Preview @Composable private fun CoffeePeekShopCardLargeDarkPreview() = ShopCardLargePreview(true)
