package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/** Owner-only destinations; a card without one is plain text. */
internal class ProfileStatDestinations(val favorites: (() -> Unit)? = null, val shops: (() -> Unit)? = null,
    val roasters: (() -> Unit)? = null, val wantToTry: (() -> Unit)? = null)

/** One scrolling row of numbers. A value that is not known yet has no card, so nothing here is a placeholder. */
@Composable
internal fun ProfileStatCards(stats: PublicProfileStats, favorites: Int?, modifier: Modifier = Modifier, city: String? = null,
    destinations: ProfileStatDestinations = ProfileStatDestinations()) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.streakWeeks?.let { ProfileStreakCard(it) }
        stats.leaderboardRank?.let { ProfileRankCard(it, city?.takeIf(String::isNotBlank)) }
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
private fun ProfileStreakCard(weeks: Int) {
    val label = pluralStringResource(Res.plurals.profile_stat_weeks, weeks)
    ProfileStatCard(weeks, label, if (weeks > 0) CoffeePeekIcons.FireFilled else CoffeePeekIcons.Fire, highlighted = weeks > 0,
        description = stringResource(Res.string.profile_stat_streak_description, weeks, label))
}

/** The place stands on a medal beside the city it was won in; without a city it is an ordinary card. */
@Composable
private fun ProfileRankCard(rank: Int, city: String?) {
    val label = stringResource(Res.string.profile_stat_rank)
    if (city == null) return ProfileStatCard(rank, label, CoffeePeekIcons.Trophy)
    ProfileStatSurface(Modifier.semantics(mergeDescendants = true) {}) {
        Row(Modifier.padding(start = 10.dp, end = 14.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileRankMedal(rank)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(city, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** Mother-of-pearl: soft tints around a silver disc, the same in both themes, so the number is always dark. */
private val MedalPearl = listOf(0xFFF7F8FA, 0xFFC9EFD8, 0xFFFBFBFC, 0xFFD6D0F6, 0xFFF3F4F7, 0xFFFBD3DA, 0xFFFCFCFD, 0xFFC6E2FA, 0xFFF7F8FA)
    .map { Color(it) }
private val MedalRim = Color(0xFFC9CDD5)
private val MedalInk = Color(0xFF1A1412)

@Composable
private fun ProfileRankMedal(rank: Int) {
    Box(Modifier.defaultMinSize(38.dp, 38.dp).background(Brush.sweepGradient(MedalPearl), CircleShape)
        .border(1.dp, MedalRim, CircleShape).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text(rank.toString(), color = MedalInk, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ProfileStatCard(value: Int, label: String, icon: ImageVector, onClick: (() -> Unit)? = null,
    actionLabel: String = label, highlighted: Boolean = false, description: String? = null) {
    val action = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick)
    val semantics = if (description == null) Modifier.semantics(mergeDescendants = true) {}
        else Modifier.clearAndSetSemantics { contentDescription = description }
    ProfileStatSurface(action.then(semantics), highlighted) {
        Column(Modifier.widthIn(min = 72.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                CoffeePeekIcon(icon, null, Modifier.size(20.dp), tint = LocalContentColor.current)
                Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                color = if (highlighted) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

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
        }
    }
}

@Preview @Composable private fun ProfileStatCardsLightPreview() = ProfileStatCardsPreview(false)
@Preview @Composable private fun ProfileStatCardsDarkPreview() = ProfileStatCardsPreview(true)
