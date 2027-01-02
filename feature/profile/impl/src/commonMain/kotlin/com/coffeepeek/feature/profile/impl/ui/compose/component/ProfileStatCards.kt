package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.domain.PublicProfileStats
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** A card without a destination is plain text; only the streak and the rank open for other people too. */
internal class ProfileStatDestinations(val favorites: (() -> Unit)? = null, val shops: (() -> Unit)? = null,
    val roasters: (() -> Unit)? = null, val wantToTry: (() -> Unit)? = null,
    val streak: ((weeks: Int) -> Unit)? = null, val rank: (() -> Unit)? = null)

/**
 * One scrolling row of numbers. A value that is not known yet has no card, so nothing here is a placeholder.
 * Only the owner keeps the rank card without a place ([ownRank]): it is their way into the leaderboard.
 */
@Composable
internal fun ProfileStatCards(stats: PublicProfileStats, favorites: Int?, modifier: Modifier = Modifier, city: String? = null,
    destinations: ProfileStatDestinations = ProfileStatDestinations(), ownRank: Boolean = false) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.streakWeeks?.let { ProfileStreakCard(it, destinations.streak) }
        val rank = stats.leaderboardRank
        if (rank != null || ownRank) ProfileRankCard(rank, city?.takeIf(String::isNotBlank), destinations.rank)
        ProfileStatCard(stats.checkIns, stringResource(Res.string.profile_stat_check_ins), CoffeePeekIcons.Globe)
        stats.wantToTry?.let {
            ProfileStatCard(it, stringResource(Res.string.profile_stat_want_to_try), CoffeePeekIcons.Bookmark, destinations.wantToTry)
        }
        favorites?.let {
            ProfileStatCard(it, stringResource(Res.string.profile_stat_favorites), CoffeePeekIcons.Favorite, destinations.favorites)
        }
        ProfileStatCard(stats.coffeeShops, stringResource(Res.string.profile_stat_shops), CoffeePeekIcons.Storefront,
            destinations.shops, stringResource(Res.string.profile_menu_submitted_shops))
        ProfileStatCard(stats.roasters, stringResource(Res.string.profile_stat_roasters), CoffeePeekIcons.Factory,
            destinations.roasters, stringResource(Res.string.profile_menu_submitted_roasters))
    }
}

@Composable
private fun ProfileStreakCard(weeks: Int, onOpen: ((Int) -> Unit)?) {
    val label = pluralStringResource(Res.plurals.profile_stat_weeks, weeks)
    ProfileStatCard(weeks, label, if (weeks > 0) CoffeePeekIcons.FireFilled else CoffeePeekIcons.Fire,
        onOpen?.let { { it(weeks) } }, stringResource(Res.string.profile_streak_open), highlighted = weeks > 0,
        description = stringResource(Res.string.profile_stat_streak_description, weeks, label))
}

/** The place stands on a medal beside the city it was won in; without a city or a place it is an ordinary card. */
@Composable
private fun ProfileRankCard(rank: Int?, city: String?, onOpen: (() -> Unit)?) {
    val label = stringResource(if (rank == null) Res.string.profile_leaderboard_title else Res.string.profile_stat_rank)
    val openLabel = stringResource(Res.string.profile_leaderboard_open)
    if (rank == null || city == null) return ProfileStatCard(rank, label, CoffeePeekIcons.Trophy, onOpen, openLabel)
    ProfileStatSurface(Modifier.statAction(onOpen, openLabel).semantics(mergeDescendants = true) {}) {
        Row(Modifier.padding(start = 10.dp, end = 14.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileRankMedal(rank, ProfileMedal.Pearl)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(city, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ProfileStatCard(value: Int?, label: String, icon: ImageVector, onClick: (() -> Unit)? = null,
    actionLabel: String = label, highlighted: Boolean = false, description: String? = null) {
    val action = Modifier.statAction(onClick, actionLabel)
    // Only the contents are replaced by the description, so an openable card stays a button for a screen reader.
    val semantics = if (description == null) Modifier.semantics(mergeDescendants = true) {}
        else Modifier.semantics(mergeDescendants = true) { contentDescription = description }
    ProfileStatSurface(action.then(semantics), highlighted) {
        Column((if (description == null) Modifier else Modifier.clearAndSetSemantics {}).widthIn(min = 72.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Without a number the empty text still gives the row its height, so all cards stay equal.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (value == null) 0.dp else 5.dp)) {
                CoffeePeekIcon(icon, null, Modifier.size(20.dp), tint = LocalContentColor.current)
                Text(value?.toString().orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                color = if (highlighted) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun Modifier.statAction(onClick: (() -> Unit)?, label: String): Modifier =
    if (onClick == null) this else clickable(role = Role.Button, onClickLabel = label, onClick = onClick)

@Composable
private fun ProfileStatSurface(modifier: Modifier, highlighted: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(CoffeePeekDimens.radiusLg)
    Surface(Modifier.clip(shape).then(modifier), shape = shape, color = if (highlighted) colors.primary else colors.surface,
        contentColor = if (highlighted) colors.onPrimary else colors.onSurface,
        border = BorderStroke(1.dp, if (highlighted) colors.primary else colors.outlineVariant), content = content)
}

@Composable
private fun ProfileStatCardsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileStatCards(PublicProfileStats(29, 29, 3, 5, streakWeeks = 156, leaderboardRank = 20, wantToTry = 14), 8, city = "Minsk")
            ProfileStatCards(PublicProfileStats(1, 0, 0, 0, streakWeeks = 0, leaderboardRank = 1204), null)
            ProfileStatCards(PublicProfileStats(1, 0, 0, 0, streakWeeks = 1), null, city = "Minsk", ownRank = true)
        }
    }
}

@Preview @Composable private fun ProfileStatCardsLightPreview() = ProfileStatCardsPreview(false)
@Preview @Composable private fun ProfileStatCardsDarkPreview() = ProfileStatCardsPreview(true)
