package com.coffeepeek.feature.community.impl.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekIconButton
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.impl.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Presentation-only prototype; all people are fictional and no contacts are read. */
@Composable
internal fun MessagesScreen(bottomClearance: Dp) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val unavailable = stringResource(Res.string.community_messages_unavailable)
    Box(Modifier.fillMaxSize()) {
        MessagesScreenContent(bottomClearance, expanded, { expanded = !expanded }) {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(unavailable)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomClearance + 8.dp))
    }
}

@Composable
private fun MessagesScreenContent(
    bottomClearance: Dp,
    expanded: Boolean,
    onExpand: () -> Unit,
    onMockAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background = Brush.verticalGradient(listOf(colors.surface, colors.primaryContainer.copy(alpha = 0.30f), colors.surface))
    Column(Modifier.fillMaxSize().background(colors.background).background(background)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp,
            bottom = bottomClearance + 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MessagesHeader(onMockAction)
        MessagesEmptyCard()
        MessageFriendsCard(onMockAction)
        MessageInvitesCard(expanded, onExpand, onMockAction)
    }
}

@Composable
private fun MessagesHeader(onCompose: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            CoffeePeekIconButton(onCompose, contentDescription = stringResource(Res.string.community_messages_new)) {
                CoffeePeekIcon(CoffeePeekIcons.NoteEdit, null, Modifier.size(24.dp))
            }
        }
        Text(stringResource(Res.string.community_messages_title), style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold)
        Text(stringResource(Res.string.community_messages_demo), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview
@Composable
private fun MessagesLightPreview() = CoffeePeekTheme(darkTheme = false) {
    MessagesScreenContent(88.dp, false, {}, {})
}

@Preview
@Composable
private fun MessagesDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    MessagesScreenContent(88.dp, false, {}, {})
}
