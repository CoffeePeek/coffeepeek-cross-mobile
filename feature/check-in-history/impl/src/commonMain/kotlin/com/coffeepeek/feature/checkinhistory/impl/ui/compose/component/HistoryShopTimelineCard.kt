package com.coffeepeek.feature.checkinhistory.impl.ui.compose.component

import com.coffeepeek.feature.checkinhistory.domain.model.HistoryModeration
import com.coffeepeek.feature.checkinhistory.domain.model.HistoryVisibility
import com.coffeepeek.feature.checkinhistory.domain.model.HistoryDrink
import com.coffeepeek.feature.checkinhistory.domain.model.HistoryRating
import com.coffeepeek.feature.checkinhistory.domain.model.HistoryAddress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekTimelineContent
import com.coffeepeek.core.designsystem.component.CoffeePeekTimelineHeader
import com.coffeepeek.core.designsystem.component.CoffeePeekTimelineFooter
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.checkinhistory.domain.model.PersonalCheckIn
import com.coffeepeek.feature.checkinhistory.api.ProfileHistoryAuthor
import com.coffeepeek.feature.checkinhistory.impl.resources.*
import com.coffeepeek.feature.checkinhistory.impl.ui.data.displayName
import com.coffeepeek.feature.checkinhistory.impl.ui.data.timelinePhotos
import com.coffeepeek.feature.checkinhistory.impl.ui.data.completeTimelineRating
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

@Composable
internal fun HistoryShopTimelineCard(entry: PersonalCheckIn, dateLabel: String, onClick: () -> Unit,
    onPhoto: (Int) -> Unit, image: HistoryImageContent?, author: ProfileHistoryAuthor? = null, actions: @Composable () -> Unit = {}) {
    val name = entry.username.ifBlank { author?.name?.takeIf(String::isNotBlank) ?: stringResource(Res.string.history_you) }
    val photos = entry.timelinePhotos()
    CoffeePeekTimelineContent(entry.note, Modifier.clickable(role = Role.Button, onClick = onClick),
        header = {
            CoffeePeekTimelineHeader(name, dateLabel, avatar = { modifier ->
                (entry.authorAvatarUrl?.takeIf(String::isNotBlank) ?: author?.avatarUrl)
                    ?.takeIf(String::isNotBlank)?.let { HistoryPhoto(it, modifier, imageContent = image) }
            }, actions = actions)
        }, heading = { HistoryTimelineShopHeading(entry, onClick) },
        photos = { HistoryTimelinePhotosContent(photos, onPhoto, image) },
        footer = {
            CoffeePeekTimelineFooter(entry.helpfulCount.takeIf { it > 0 }, entry.isHelpfulByCurrentUser,
                stringResource(Res.string.history_helpful_count, entry.helpfulCount), entry.drink.displayName(Locale.current.language))
        })
}

@Composable
private fun HistoryTimelineShopHeading(entry: PersonalCheckIn, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(entry.shopName.ifBlank { stringResource(Res.string.history_shop) },
            Modifier.then(if (!entry.shop?.slug.isNullOrBlank()) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        entry.rating.completeTimelineRating()?.let { HistoryCheckInRating(it) }
    }
}

@Composable private fun ShopTimelinePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    HistoryShopTimelineCard(previewHistoryCheckIn(), "October 14, 2026", {}, {}, null,
        ProfileHistoryAuthor("Anna", "preview-avatar"), actions = { Text("…", Modifier.padding(12.dp)) })
}
@Preview @Composable private fun ShopTimelineLightPreview() = ShopTimelinePreview(false)
@Preview @Composable private fun ShopTimelineDarkPreview() = ShopTimelinePreview(true)

internal fun previewHistoryCheckIn() = PersonalCheckIn(
    id = "preview", shop = HistoryAddress("coffee", "/coffee-shop/coffee"), shopName = "Coffee shop",
    author = null, username = "Anna", note = "Cozy place and great coffee.",
    createdAt = "2026-10-14T10:00:00Z", visitedAt = "2026-10-14T10:00:00Z", rating = HistoryRating(4, 4, 5),
    photoUrls = emptyList(), drink = HistoryDrink("cappuccino", null, "Капучино", "Cappuccino"),
    visibility = HistoryVisibility.Private, moderation = HistoryModeration.NotSubmitted, contentRevision = 0,
    rejectionReason = null, helpfulCount = 0, isHelpfulByCurrentUser = false,
)
