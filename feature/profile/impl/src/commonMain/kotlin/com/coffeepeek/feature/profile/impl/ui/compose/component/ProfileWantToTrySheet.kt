package com.coffeepeek.feature.profile.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekIconButton
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.api.ProfileImage
import com.coffeepeek.feature.profile.api.ProfileWantToTryShop
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.ui.model.WantToTryAction
import com.coffeepeek.feature.profile.impl.ui.model.WantToTryState
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ProfileWantToTrySheet(state: WantToTryState, image: ProfileImage, onAction: (WantToTryAction) -> Unit,
    onOpenShop: (String) -> Unit) {
    if (!state.isOpen) return
    val close = stringResource(Res.string.profile_close)
    CoffeePeekSwipeDismissModalBottomSheet(onDismissRequest = { onAction(WantToTryAction.Close) }, dismissDescription = close,
        maxSheetHeightFraction = 0.9f) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.profile_stat_want_to_try), Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            CoffeePeekIconButton(onClick = { onAction(WantToTryAction.Close) }) { CoffeePeekIcon(CoffeePeekIcons.Close, close) }
        }
        ProfileWantToTryList(state, image, onAction, onOpenShop, Modifier.weight(1f, fill = false))
    }
}

@Composable
private fun ProfileWantToTryList(state: WantToTryState, image: ProfileImage, onAction: (WantToTryAction) -> Unit,
    onOpenShop: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 32.dp)) {
        if (state.removeFailed) item {
            Text(stringResource(Res.string.profile_want_to_try_remove_failed), Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        items(state.shops.orEmpty(), key = { it.slug }) { shop ->
            ProfileWantToTryRow(shop, image, removing = shop.slug in state.removing, onOpen = { onOpenShop(shop.slug) },
                onRemove = { onAction(WantToTryAction.Remove(shop.slug)) })
        }
        if (state.shops.isNullOrEmpty()) wantToTryStatus(state) { onAction(WantToTryAction.Retry) }
    }
}

private fun LazyListScope.wantToTryStatus(state: WantToTryState, onRetry: () -> Unit) = item {
    Box(Modifier.fillMaxWidth().padding(end = 8.dp).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        when {
            state.shops != null -> ProfileEmptyCard(stringResource(Res.string.profile_want_to_try_empty), CoffeePeekIcons.Bookmark)
            state.isLoading -> ProfileSectionLoader(48.dp)
            else -> InlineProfileError(stringResource(Res.string.profile_want_to_try_failed), onRetry)
        }
    }
}

@Composable
private fun ProfileWantToTryRow(shop: ProfileWantToTryShop, image: ProfileImage, removing: Boolean, onOpen: () -> Unit,
    onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
        .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.profile_want_to_try_open), onClick = onOpen)
        .padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center) {
            CoffeePeekIcon(CoffeePeekIcons.Storefront, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            shop.photoUrl?.let { image(it, null, Modifier.fillMaxSize()) }
        }
        Text(shop.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        CoffeePeekIconButton(onClick = onRemove, enabled = !removing) {
            CoffeePeekIcon(CoffeePeekIcons.BookmarkFilled, stringResource(Res.string.profile_want_to_try_remove, shop.name),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = if (removing) 0.38f else 1f))
        }
    }
}

@Composable
private fun ProfileWantToTryListPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val shops = listOf(ProfileWantToTryShop("one", "Coffee shop", null), ProfileWantToTryShop("two", "Roastery bar", null))
    Surface {
        Column {
            listOf(WantToTryState(shops, isLoading = false, removeFailed = true), WantToTryState(emptyList(), isLoading = false),
                WantToTryState(isLoading = false)).forEach { ProfileWantToTryList(it, { _, _, _ -> }, {}, {}) }
        }
    }
}

@Preview @Composable private fun ProfileWantToTryListLightPreview() = ProfileWantToTryListPreview(false)
@Preview @Composable private fun ProfileWantToTryListDarkPreview() = ProfileWantToTryListPreview(true)
