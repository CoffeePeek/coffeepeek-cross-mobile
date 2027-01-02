package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekActionMenu
import com.coffeepeek.core.designsystem.component.CoffeePeekCapsuleSegmentedControl
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekMenuAction
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardAction
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardState
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The city of the profile or everyone, and the period; large text puts them on separate lines. */
@Composable
internal fun LeaderboardFilters(state: LeaderboardState, onAction: (LeaderboardAction) -> Unit, modifier: Modifier = Modifier) {
    val city = @Composable { place: Modifier -> LeaderboardCityFilter(state, onAction, place) }
    val period = @Composable { LeaderboardPeriodFilter(state.period) { onAction(LeaderboardAction.SelectPeriod(it)) } }
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { city(Modifier.fillMaxWidth()); period() }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) { city(Modifier.weight(1f)); period() }
    }
}

@Composable
private fun LeaderboardCityFilter(state: LeaderboardState, onAction: (LeaderboardAction) -> Unit, modifier: Modifier) {
    val everywhere = stringResource(Res.string.profile_leaderboard_everywhere)
    CoffeePeekCapsuleSegmentedControl(listOfNotNull(true.takeIf { state.city != null }, false), state.inCity,
        label = { inCity -> if (inCity) state.city.orEmpty() else everywhere },
        onSelected = { onAction(LeaderboardAction.SelectCity(it)) }, modifier = modifier)
}

@Composable
private fun LeaderboardPeriodFilter(selected: LeaderboardPeriod, onSelected: (LeaderboardPeriod) -> Unit) {
    val actions = LeaderboardPeriod.entries.map { period ->
        CoffeePeekMenuAction(stringResource(period.label), CoffeePeekIcons.Check.takeIf { period == selected }) { onSelected(period) }
    }
    val label = stringResource(selected.label)
    val description = stringResource(Res.string.profile_leaderboard_period, label)
    val colors = MaterialTheme.colorScheme
    CoffeePeekActionMenu(actions) { open ->
        Surface(open, Modifier.semantics { contentDescription = description }, shape = CircleShape, color = colors.surface,
            contentColor = colors.onSurface, border = BorderStroke(1.dp, colors.outlineVariant)) {
            Row(Modifier.heightIn(min = CoffeePeekDimens.minimumTouchTarget).padding(start = 16.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                CoffeePeekIcon(CoffeePeekIcons.ChevronDown, null, Modifier.size(16.dp))
            }
        }
    }
}

private val LeaderboardPeriod.label get() = when (this) {
    LeaderboardPeriod.Week -> Res.string.profile_leaderboard_week
    LeaderboardPeriod.Month -> Res.string.profile_leaderboard_month
    LeaderboardPeriod.AllTime -> Res.string.profile_leaderboard_all_time
}

@Composable
private fun LeaderboardFiltersPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LeaderboardFilters(LeaderboardState("Minsk"), {})
            LeaderboardFilters(LeaderboardState(period = LeaderboardPeriod.AllTime), {})
        }
    }
}

@Preview @Composable private fun LeaderboardFiltersLightPreview() = LeaderboardFiltersPreview(false)
@Preview @Composable private fun LeaderboardFiltersDarkPreview() = LeaderboardFiltersPreview(true)
