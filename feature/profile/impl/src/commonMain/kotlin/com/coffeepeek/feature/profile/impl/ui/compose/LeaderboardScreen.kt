package com.coffeepeek.feature.profile.impl.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.CoffeePeekEmptyState
import com.coffeepeek.core.designsystem.component.CoffeePeekLoadErrorContent
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.component.CoffeePeekTopBar
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.api.ProfileImage
import com.coffeepeek.feature.profile.domain.ActivityLeaderboard
import com.coffeepeek.feature.profile.domain.LeaderboardPerson
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.ui.LeaderboardViewModel
import com.coffeepeek.feature.profile.impl.ui.compose.component.LeaderboardFilters
import com.coffeepeek.feature.profile.impl.ui.compose.component.LeaderboardPersonCard
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardAction
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardState
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun LeaderboardScreen(vm: LeaderboardViewModel, image: ProfileImage, onBack: () -> Unit,
    onOpenUser: (slug: String, nickname: String, avatarUrl: String?) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    LeaderboardScreenContent(state, image, onBack, vm::onAction) { onOpenUser(it.slug, it.userName, it.avatarUrl) }
}

@Composable
internal fun LeaderboardScreenContent(state: LeaderboardState, image: ProfileImage, onBack: () -> Unit,
    onAction: (LeaderboardAction) -> Unit, onOpen: (LeaderboardPerson) -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CoffeePeekTopBar(stringResource(Res.string.profile_leaderboard_title), stringResource(Res.string.profile_back), onBack = onBack)
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { LeaderboardHeading(state, onAction) }
            leaderboardPeople(state, image, onAction, onOpen)
            // The pinned row already keeps the list above the system bar.
            item { Spacer(if (state.pinnedMe == null) Modifier.navigationBarsPadding() else Modifier) }
        }
        state.pinnedMe?.let { me -> LeaderboardPinnedRow { LeaderboardPersonCard(me, state.period, true, image) { onOpen(me) } } }
    }
}

@Composable
private fun LeaderboardHeading(state: LeaderboardState, onAction: (LeaderboardAction) -> Unit) {
    Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Res.string.profile_leaderboard_rule), Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        LeaderboardFilters(state, onAction)
    }
}

private fun LazyListScope.leaderboardPeople(state: LeaderboardState, image: ProfileImage, onAction: (LeaderboardAction) -> Unit,
    onOpen: (LeaderboardPerson) -> Unit) {
    val people = state.people
    when {
        state.failed -> item { CoffeePeekLoadErrorContent({ onAction(LeaderboardAction.Retry) }, Modifier.padding(top = 24.dp)) }
        people == null -> item {
            Box(Modifier.fillMaxWidth().padding(CoffeePeekDimens.spacing12), contentAlignment = Alignment.Center) {
                CoffeePeekLoader(stringResource(Res.string.profile_leaderboard_loading))
            }
        }
        people.isEmpty() -> item {
            CoffeePeekEmptyState(stringResource(Res.string.profile_leaderboard_empty_title),
                stringResource(Res.string.profile_leaderboard_empty_message), CoffeePeekIcons.Trophy)
        }
        else -> items(people) { LeaderboardPersonCard(it, state.period, it.slug == state.mySlug, image) { onOpen(it) } }
    }
}

@Composable
private fun LeaderboardPinnedRow(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) { content() }
    }
}

@Composable
private fun LeaderboardPreview(dark: Boolean, state: LeaderboardState) = CoffeePeekTheme(darkTheme = dark) {
    LeaderboardScreenContent(state, { _, _, _ -> }, {}, {}, {})
}

private val previewState = LeaderboardState("Minsk", board = ActivityLeaderboard(
    listOf("anna" to 42, "petr" to 31, "coffeepeek" to 12, "filter" to 7).mapIndexed { index, (name, actions) ->
        LeaderboardPerson(index + 1, name, null, name, actions)
    }, LeaderboardPerson(128, "me", null, "me", 1)))

@Preview @Composable private fun LeaderboardLightPreview() = LeaderboardPreview(false, previewState)
@Preview @Composable private fun LeaderboardDarkPreview() = LeaderboardPreview(true, previewState)
@Preview @Composable private fun LeaderboardEmptyPreview() = LeaderboardPreview(false, LeaderboardState(board = ActivityLeaderboard(emptyList(), null)))
@Preview @Composable private fun LeaderboardFailedPreview() = LeaderboardPreview(true, LeaderboardState("Minsk", failed = true))
