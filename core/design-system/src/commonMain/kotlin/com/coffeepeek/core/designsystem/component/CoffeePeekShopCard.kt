package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekSecondaryAccent
import com.coffeepeek.core.designsystem.theme.coffeePeekStatusContainer
import com.coffeepeek.core.designsystem.theme.coffeePeekStatusForeground
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val MAX_LOGOS = 3
private val LogoSize = 36.dp
private val LogoStep = 22.dp
private const val CaptionedPhotoAspectRatio = 1.7f

/**
 * The coffee shop card of the catalogue, the discovery row and the search results. It knows no feature models and loads no images: the cover, the roaster logos,
 * the brew method chips and the favorite control are slots, the texts come from the caller (so they are localized there).
 *
 * @param rating a badge at the top start of the cover with the value and, when [ratingCount] is above zero, the count; none without a rating.
 * @param statusLabel the open/closed pill (null hides it), green when [isOpen], neutral otherwise.
 * @param kindLabel the kind of the place, followed by the coffee wave ([waveLabel]) and the first [tag] when there are any.
 * @param roasterLogoCount at most three overlapping logos on the cover or in the lower content; [roasterLogo] draws the one of an index.
 * @param favorite placed at the top end of the cover, opposite the rating.
 * @param supportingText optional full-length context rendered inside the card below its metadata.
 * @param detailsOnPhoto places metadata over a darkened cover, with optional lower supporting content.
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
    waveLabel: String? = null,
    tag: String? = null,
    supportingText: String? = null,
    detailsOnPhoto: Boolean = false,
    onClick: (() -> Unit)? = null,
    cover: @Composable BoxScope.() -> Unit,
    roasterLogoCount: Int = 0,
    roasterLogo: @Composable BoxScope.(Int) -> Unit = {},
    brewMethods: (@Composable () -> Unit)? = null,
    favorite: (@Composable () -> Unit)? = null,
) {
    // The click goes through the Card overload so the press feedback is clipped to the card shape.
    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CoffeePeekDimens.cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = coffeePeekCardBorder(),
    ) {
        Column {
            val hasLowerContent = !supportingText.isNullOrBlank() || brewMethods != null || roasterLogoCount > 0
            val details: @Composable () -> Unit = {
                if (detailsOnPhoto) ShopCardPhotoDetails(title, statusLabel, isOpen, locationSummary, waveLabel, tag)
                else ShopCardDetails(title, statusLabel, isOpen, locationSummary, kindLabel, waveLabel, tag, brewMethods, supportingText)
            }
            ShopCardCover(rating, ratingText, ratingCount, isNew, newLabel, cover, roasterLogoCount, roasterLogo, favorite,
                caption = details.takeIf { detailsOnPhoto })
            if (detailsOnPhoto && hasLowerContent) ShopCardDescription(supportingText, brewMethods, roasterLogoCount, roasterLogo)
            else if (!detailsOnPhoto) details()
        }
    }
}

@Composable
private fun ShopCardCover(
    rating: Double?, ratingText: String, ratingCount: Int, isNew: Boolean, newLabel: String,
    cover: @Composable BoxScope.() -> Unit, roasterLogoCount: Int,
    roasterLogo: @Composable BoxScope.(Int) -> Unit, favorite: (@Composable () -> Unit)?,
    caption: (@Composable () -> Unit)? = null,
) {
    if (caption != null) {
        ShopCardCaptionedCover(cover, caption) {
            ShopCardPhotoBadges(rating, ratingText, ratingCount, isNew, newLabel, favorite)
        }
        return
    }
    CoffeePeekPhotoBackdrop(
        Modifier.fillMaxWidth().aspectRatio(2f)
            .clip(RoundedCornerShape(topStart = CoffeePeekDimens.cardRadius, topEnd = CoffeePeekDimens.cardRadius))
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
    Box(Modifier.align(Alignment.BottomEnd).padding(CoffeePeekDimens.spacing3)) {
        ShopCardLogoStack(roasterLogoCount, roasterLogo)
    }
}

@Composable
private fun ShopCardLogoStack(roasterLogoCount: Int, roasterLogo: @Composable BoxScope.(Int) -> Unit) {
    val logos = roasterLogoCount.coerceIn(0, MAX_LOGOS)
    if (logos > 0) Box(Modifier.width(LogoSize + LogoStep * (logos - 1)).height(LogoSize)) {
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
    kindLabel: String, waveLabel: String?, tag: String?, brewMethods: (@Composable () -> Unit)?, supportingText: String?,
) {
    Column(
        Modifier.padding(start = CoffeePeekDimens.spacing4, top = CoffeePeekDimens.spacing3, end = CoffeePeekDimens.spacing4, bottom = CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
    ) {
        ShopCardTitle(title, statusLabel, isOpen)
        brewMethods?.invoke()
        ShopCardLocation(locationSummary, onPhoto = false)
        ShopCardSummary(kindLabel, waveLabel, tag)
        if (!supportingText.isNullOrBlank()) {
            Text(supportingText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ShopCardLocation(locationSummary: String?, onPhoto: Boolean) {
    if (locationSummary.isNullOrBlank()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        CoffeePeekIcon(CoffeePeekIcons.Location, contentDescription = null,
            tint = if (onPhoto) CoffeePeekColors.Primary else MaterialTheme.colorScheme.coffeePeekSecondaryAccent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(2.dp))
        Text(locationSummary, style = MaterialTheme.typography.labelSmall,
            color = if (onPhoto) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (LocalDensity.current.fontScale > 1.2f) 3 else 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ShopCardPhotoDetails(
    title: String, statusLabel: String?, isOpen: Boolean, locationSummary: String?, waveLabel: String?, tag: String?,
) {
    val padding = Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing3)
    if (LocalDensity.current.fontScale > 1.2f) {
        Column(padding, verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            ShopCardPhotoMainInfo(title, locationSummary, waveLabel, tag, Modifier)
            if (statusLabel != null) StatusBadge(statusLabel, isOpen, Modifier.align(Alignment.End), onPhoto = true)
        }
    } else Row(padding, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        ShopCardPhotoMainInfo(title, locationSummary, waveLabel, tag, Modifier.weight(1f))
        if (statusLabel != null) StatusBadge(statusLabel, isOpen, Modifier, onPhoto = true)
    }
}

@Composable
private fun ShopCardPhotoMainInfo(title: String, locationSummary: String?, waveLabel: String?, tag: String?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        ShopCardTitle(title, null, false, onPhoto = true)
        ShopCardLocation(locationSummary, onPhoto = true)
        if (!waveLabel.isNullOrBlank() || !tag.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!waveLabel.isNullOrBlank()) {
                    Text(waveLabel, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
                }
                if (!tag.isNullOrBlank()) Text(tag, style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ShopCardTitle(title: String, statusLabel: String?, isOpen: Boolean, onPhoto: Boolean = false) {
    val foreground = if (onPhoto) Color.White else MaterialTheme.colorScheme.onSurface
    if (LocalDensity.current.fontScale > 1.2f) {
        Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = foreground, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (statusLabel != null) StatusBadge(statusLabel, isOpen, Modifier, onPhoto)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = foreground,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (statusLabel != null) StatusBadge(statusLabel, isOpen, Modifier.padding(start = CoffeePeekDimens.spacing2), onPhoto)
    }
}

@Composable
private fun ShopCardSummary(kindLabel: String, waveLabel: String?, tag: String?) {
    val foreground = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(kindLabel, style = MaterialTheme.typography.labelSmall, color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!waveLabel.isNullOrBlank()) {
                Separator(foreground)
                // Prod proportions: the symbol drawn at 90% of 8 dp, one dp apart.
                Text(waveLabel, style = MaterialTheme.typography.labelSmall, color = foreground, maxLines = 1)
            }
            if (!tag.isNullOrBlank()) {
                Separator(foreground)
                Text(
                    tag, style = MaterialTheme.typography.labelSmall, color = foreground, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        ShopCardChevron()
    }
}

@Composable
private fun ShopCardCaptionedCover(
    cover: @Composable BoxScope.() -> Unit, caption: @Composable () -> Unit, badges: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)) {
        val minimumHeight = maxWidth / CaptionedPhotoAspectRatio
        CoffeePeekPhotoBackdrop(photo = cover, overlay = {
            Column(Modifier.fillMaxWidth().heightIn(min = minimumHeight), verticalArrangement = Arrangement.SpaceBetween) {
                badges()
                Box(Modifier.fillMaxWidth().drawBehind {
                    val fade = CoffeePeekDimens.spacing6.toPx()
                    val shade = Brush.verticalGradient(0f to Color.Transparent, 0.25f to Color.Black.copy(alpha = 0.6f),
                        1f to Color.Black.copy(alpha = 0.88f), startY = -fade, endY = size.height)
                    drawRect(shade, topLeft = Offset(0f, -fade), size = Size(size.width, size.height + fade))
                }) { caption() }
            }
        })
    }
}

@Composable
private fun ShopCardPhotoBadges(
    rating: Double?, ratingText: String, ratingCount: Int, isNew: Boolean, newLabel: String,
    favorite: (@Composable () -> Unit)?,
) {
    Row(Modifier.fillMaxWidth().padding(CoffeePeekDimens.spacing3), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
            if (rating != null && rating > 0) RatingBadge(ratingText, ratingCount)
            if (isNew) NewBadge(newLabel, Modifier)
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.TopEnd) { favorite?.invoke() }
    }
}

@Composable
private fun ShopCardDescription(
    supportingText: String?, brewMethods: (@Composable () -> Unit)?, roasterLogoCount: Int,
    roasterLogo: @Composable BoxScope.(Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(CoffeePeekDimens.spacing4), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        brewMethods?.invoke()
        ShopCardLogoStack(roasterLogoCount, roasterLogo)
        if (!supportingText.isNullOrBlank()) {
            Text(supportingText, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ShopCardChevron() {
    CoffeePeekIcon(CoffeePeekIcons.ChevronRight, contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
private fun StatusBadge(label: String, isOpen: Boolean, modifier: Modifier, onPhoto: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val foreground = if (onPhoto) Color.White else colors.coffeePeekStatusForeground(isOpen)
    val dot = if (onPhoto && isOpen) CoffeePeekColors.Success else if (onPhoto) CoffeePeekColors.DarkTextSecondary else foreground
    Row(
        modifier.clip(RoundedCornerShape(CoffeePeekDimens.radiusSm))
            .background(if (onPhoto) CoffeePeekColors.PhotoBadgeOverlay else colors.coffeePeekStatusContainer(isOpen))
            .padding(horizontal = CoffeePeekDimens.spacing2, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(dot))
        Text(label, style = MaterialTheme.typography.labelSmall, color = foreground, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Separator(color: Color = MaterialTheme.colorScheme.onSurfaceVariant) = Text("·", style = MaterialTheme.typography.labelSmall, color = color)

@Composable
private fun ShopCardPreviewContent(darkTheme: Boolean) = CoffeePeekTheme(darkTheme = darkTheme) {
    androidx.compose.material3.Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CoffeePeekShopCard(
                title = "Sandbox Cafe", kindLabel = "Specialty", rating = 4.5, ratingText = "4.5", ratingCount = 12, isNew = true, newLabel = "New",
                statusLabel = "OPEN", isOpen = true, locationSummary = "1 Test Street • 250 m away", waveLabel = "2nd wave", tag = "Wi-Fi", onClick = {},
                cover = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) }, roasterLogoCount = 2,
                roasterLogo = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.outline)) },
                brewMethods = { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { CoffeePeekShopInfoChip("V60"); CoffeePeekShopInfoChip("+1") } },
                favorite = { CoffeePeekLikeButton(selected = true, contentDescription = "In favorites", onClick = {}, overImage = true) },
                supportingText = "Try the seasonal filter and fresh pastries — a great place to start a walk around the city.",
                detailsOnPhoto = true,
            )
            CoffeePeekShopCard(
                title = "A closed coffee shop with a very long name to check truncation", kindLabel = "Coffee shop", statusLabel = "CLOSED",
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
            title = "A coffee shop with its own roastery on a long street", kindLabel = "Coffee shop",
            statusLabel = "OPEN", isOpen = true, modifier = Modifier.width(280.dp),
            rating = 4.8, ratingText = "4.8", ratingCount = 128, isNew = true, newLabel = "New",
            locationSummary = "123 Independence Avenue, entrance from the courtyard",
            supportingText = "A slow breakfast, filter coffee, and desserts. Courtyard entrance next to the bookstore.",
            detailsOnPhoto = true,
            cover = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
        )
    }
}

@Preview @Composable private fun CoffeePeekShopCardLargeLightPreview() = ShopCardLargePreview(false)
@Preview @Composable private fun CoffeePeekShopCardLargeDarkPreview() = ShopCardLargePreview(true)

@Composable
private fun ShopCardNoDescriptionPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CoffeePeekShopCard("Why Knot?", "Coffee shop", Modifier.width(380.dp), rating = 4.9, ratingText = "4.9", ratingCount = 8,
        statusLabel = "OPEN", isOpen = true, locationSummary = "21 Volodarskogo St", detailsOnPhoto = true,
        cover = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) })
}
@Preview @Composable private fun CoffeePeekShopCardNoDescriptionLightPreview() = ShopCardNoDescriptionPreview(false)
@Preview @Composable private fun CoffeePeekShopCardNoDescriptionDarkPreview() = ShopCardNoDescriptionPreview(true)
