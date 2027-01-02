package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekAvatar
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.api.ProfileImage
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.profile.domain.LeaderboardPerson
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.resources.Res
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** One place; [isMe] outlines the signed-in person's own card. */
@Composable
internal fun LeaderboardPersonCard(person: LeaderboardPerson, period: LeaderboardPeriod, isMe: Boolean, image: ProfileImage,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val openLabel = stringResource(Res.string.profile_open_user)
    Surface(onClick, modifier.fillMaxWidth().semantics { role = Role.Button; onClick(openLabel, null) },
        shape = RoundedCornerShape(CoffeePeekDimens.radiusLg), color = colors.surface, contentColor = colors.onSurface,
        border = if (isMe) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CoffeePeekAvatar(person.userName.trimStart('@'), Modifier.size(56.dp)) { place ->
                person.avatarUrl?.takeIf(String::isNotBlank)?.let { image(it, null, place) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LeaderboardName(person.userName, isMe)
                Text(stringResource(period.score, pluralStringResource(Res.plurals.profile_leaderboard_actions, person.actions, person.actions)),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            LeaderboardPlace(person.rank)
        }
    }
}

@Composable
private fun LeaderboardName(userName: String, isMe: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("@${userName.trimStart('@')}", Modifier.weight(1f, fill = false).alignByBaseline(), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (isMe) Text(stringResource(Res.string.profile_leaderboard_you), Modifier.alignByBaseline(),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LeaderboardPlace(rank: Int) {
    val description = stringResource(Res.string.profile_leaderboard_place, rank)
    val modifier = Modifier.clearAndSetSemantics { contentDescription = description }
    ProfileMedal.ofPlace(rank)?.let { ProfileRankMedal(rank, it, modifier) }
        ?: Text("#$rank", modifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

private val LeaderboardPeriod.score get() = when (this) {
    LeaderboardPeriod.Week -> Res.string.profile_leaderboard_score_week
    LeaderboardPeriod.Month -> Res.string.profile_leaderboard_score_month
    LeaderboardPeriod.AllTime -> Res.string.profile_leaderboard_score_all_time
}

@Composable
private fun LeaderboardPersonCardPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LeaderboardPersonCard(LeaderboardPerson(1, "coffeepeek", null, "a", 42), LeaderboardPeriod.Month, false, { _, _, _ -> }) {}
            LeaderboardPersonCard(LeaderboardPerson(128, "a.very.long.nickname.that.does.not.fit", null, "b", 1), LeaderboardPeriod.AllTime, true, { _, _, _ -> }) {}
        }
    }
}

@Preview @Composable private fun LeaderboardPersonCardLightPreview() = LeaderboardPersonCardPreview(false)
@Preview @Composable private fun LeaderboardPersonCardDarkPreview() = LeaderboardPersonCardPreview(true)
