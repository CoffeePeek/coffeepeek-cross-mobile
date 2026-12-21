package com.coffeepeek.feature.checkinhistory.impl.ui.compose.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekTimelineContent
import com.coffeepeek.core.designsystem.component.CoffeePeekTimelineHeader
import com.coffeepeek.core.designsystem.component.CoffeePeekTimelineFooter
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.checkinhistory.domain.model.*
import com.coffeepeek.feature.checkinhistory.api.ProfileHistoryAuthor
import com.coffeepeek.feature.checkinhistory.impl.resources.*
import com.coffeepeek.feature.checkinhistory.impl.ui.data.visibilityLabel
import com.coffeepeek.feature.checkinhistory.impl.ui.data.timelinePhotos
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

@Composable
internal fun HistoryHomeTimelineCard(entry: HomeHistoryEntry, dateLabel: String, onClick: () -> Unit,
    onPhoto: (Int) -> Unit, image: HistoryImageContent?, author: ProfileHistoryAuthor? = null, actions: @Composable () -> Unit = {}) {
    val photos = entry.timelinePhotos()
    val status = entry.visibilityLabel()
    val drink = entry.customDrinkName?.takeIf(String::isNotBlank) ?: entry.drinkName?.takeIf(String::isNotBlank)
    val name = author?.name?.takeIf(String::isNotBlank) ?: stringResource(Res.string.history_you)
    CoffeePeekTimelineContent(entry.note.orEmpty(), Modifier.clickable(role = Role.Button, onClick = onClick),
        header = {
            CoffeePeekTimelineHeader(name, dateLabel, avatar = { modifier ->
                author?.avatarUrl?.takeIf(String::isNotBlank)?.let { HistoryPhoto(it, modifier, imageContent = image) }
            }, actions = actions)
        }, heading = { HistoryTimelineHomeRecipe(entry, image) },
        photos = { HistoryTimelinePhotosContent(photos, onPhoto, image) },
        footer = { CoffeePeekTimelineFooter(entry.helpfulCount.takeIf { it > 0 }, entry.isHelpfulByCurrentUser,
            stringResource(Res.string.history_helpful_count, entry.helpfulCount), drink,
            actions = status?.let { { HistoryHomeVisibilityIcon(entry, it) } }) })
}

/** Icon only; the existing visibility label stays as the screen-reader description. */
@Composable
private fun HistoryHomeVisibilityIcon(entry: HomeHistoryEntry, label: String) {
    val hidden = entry.visibility == HistoryVisibility.Private || entry.moderation == HistoryModeration.Rejected
    CoffeePeekIcon(if (hidden) CoffeePeekIcons.VisibilityOff else CoffeePeekIcons.Visibility, label,
        Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun previewHomeHistoryEntry() = HomeHistoryEntry("home", "2026-10-14", "2026-10-14T08:00:00Z",
    "2026-10-14T08:00:00Z", "Sweet and balanced coffee.",
    HomeHistoryRecipe("hario-v60", null, "Ethiopia", "18.00", 180, 4), null, null, null, emptyList(),
    HistoryVisibility.Private, HistoryModeration.NotSubmitted)

@Composable private fun HomeTimelinePreview(dark: Boolean, bag: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    // The bag variant also covers a public entry with likes; the plain one a private entry without them.
    val entry = previewHomeHistoryEntry().let { base ->
        if (bag) base.copy(shelfBagCard = HomeHistoryPhoto("bag", "preview-bag"), visibility = HistoryVisibility.Public,
            moderation = HistoryModeration.Approved, helpfulCount = 3, isHelpfulByCurrentUser = true) else base
    }
    HistoryHomeTimelineCard(entry, "October 14, 2026", {}, {}, null, ProfileHistoryAuthor("Anna", "preview-avatar"),
        actions = { Text("…", Modifier.padding(12.dp)) })
}
@Preview @Composable private fun HomeTimelineLightPreview() = HomeTimelinePreview(false)
@Preview @Composable private fun HomeTimelineDarkPreview() = HomeTimelinePreview(true)
@Preview @Composable private fun HomeTimelineBagLightPreview() = HomeTimelinePreview(false, bag = true)
@Preview @Composable private fun HomeTimelineBagDarkPreview() = HomeTimelinePreview(true, bag = true)
