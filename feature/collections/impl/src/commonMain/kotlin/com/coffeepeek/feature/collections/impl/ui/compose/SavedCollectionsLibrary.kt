package com.coffeepeek.feature.collections.impl.ui.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.collections.domain.model.*
import com.coffeepeek.feature.collections.impl.ui.compose.component.SAVED_COLLECTION_CARD_WIDTH
import com.coffeepeek.feature.collections.impl.ui.compose.component.SavedCollectionCard
import com.coffeepeek.feature.collections.impl.ui.model.*
import com.coffeepeek.feature.collections.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

@Composable
internal fun SavedCollectionsLibrary(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit,
    modifier: Modifier = Modifier, image: @Composable (SavedCollectionSummary, Modifier) -> Unit = { _, m -> CoffeePeekImagePlaceholder(m) }) {
    CoffeePeekScaffold(modifier, topBar = {
        CoffeePeekTopBar(stringResource(Res.string.collections_library), stringResource(Res.string.collections_back),
            onBack = { action(SavedCollectionsAction.Back) }, actions = {
                CoffeePeekPlainIconButton({ action(SavedCollectionsAction.OpenEditor(null)) }, enabled = state.signedIn && !state.busy) {
                    CoffeePeekIcon(CoffeePeekIcons.Add, stringResource(Res.string.collections_new_list))
                }
            })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.signedIn && state.loading && !state.listsLoaded) {
                SavedCollectionsLibraryShimmer()
                return@Column
            }
            SavedCollectionsStatus(state, action)
            SavedCollectionsLibraryBody(state, action, image)
        }
    }
}

@Composable
private fun SavedCollectionsLibraryBody(
    state: SavedCollectionsState,
    action: (SavedCollectionsAction) -> Unit,
    image: @Composable (SavedCollectionSummary, Modifier) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SavedCollectionsSearch(state, action, Modifier.padding(horizontal = 16.dp)) }
        SavedCollectionVisibility.entries.reversed().forEach { visibility ->
            val lists = state.lists.filter { it.visibility == visibility && matchesCollectionQuery(it.title, state.query) }
            if (lists.isNotEmpty()) {
                item(key = "title-${visibility.name}") { SavedCollectionSectionTitle(visibility, Modifier.padding(horizontal = 16.dp)) }
                item(key = "row-${visibility.name}") { SavedCollectionsRow(lists, { action(SavedCollectionsAction.OpenEditor(it)) }, image) }
            }
        }
        if (!state.loading && state.signedIn && state.failure != SavedCollectionsFailure.Load && state.lists.isEmpty()) item {
            Text(stringResource(Res.string.collections_library_empty), Modifier.padding(horizontal = 16.dp))
        }
        if (state.lists.isNotEmpty() && state.lists.none { matchesCollectionQuery(it.title, state.query) }) item {
            Text(stringResource(Res.string.collections_no_matches), Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun SavedCollectionsRow(
    lists: List<SavedCollectionSummary>,
    open: (String) -> Unit,
    image: @Composable (SavedCollectionSummary, Modifier) -> Unit,
) {
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(lists, key = { it.id }) { value ->
            SavedCollectionCard(value, { open(value.id) }, Modifier.width(SAVED_COLLECTION_CARD_WIDTH)) { image(value, it) }
        }
    }
}

@Composable
private fun SavedCollectionsLibraryShimmer() {
    val loading = stringResource(Res.string.collections_loading)
    Column(Modifier.semantics { contentDescription = loading }.padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CoffeePeekShimmer(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp))
        CoffeePeekShimmer(Modifier.padding(horizontal = 16.dp).width(112.dp).height(24.dp))
        LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), userScrollEnabled = false) {
            items(3) { CoffeePeekShimmer(Modifier.width(SAVED_COLLECTION_CARD_WIDTH).aspectRatio(1.25f)) }
        }
    }
}

@Composable
internal fun SavedCollectionsSearch(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit, modifier: Modifier = Modifier) {
    CoffeePeekSearchField(state.query, { action(SavedCollectionsAction.Query(it)) },
        stringResource(Res.string.collections_search_lists), stringResource(Res.string.collections_clear_search),
        enabled = !state.busy, modifier = modifier.fillMaxWidth())
}

@Composable
internal fun SavedCollectionSectionTitle(visibility: SavedCollectionVisibility, modifier: Modifier = Modifier) {
    Text(stringResource(if (visibility == SavedCollectionVisibility.Public) Res.string.collections_public_lists else Res.string.collections_private_lists),
        style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(top = 8.dp))
}

@Composable private fun SavedCollectionsLibrarySample(dark: Boolean, includePublic: Boolean = true) = CoffeePeekTheme(darkTheme = dark) {
    SavedCollectionsLibrary(SavedCollectionsState(SavedCollectionsMode.Library, signedIn = true, loading = false,
        lists = listOfNotNull(SavedCollectionSummary("one", "Любимые кофейни", visibility = SavedCollectionVisibility.Public,
            itemCount = 8).takeIf { includePublic }, SavedCollectionSummary("two", "Избранное", itemCount = 3))), {})
}
@Preview @Composable private fun SavedCollectionsLibraryLightPreview() = SavedCollectionsLibrarySample(false)
@Preview @Composable private fun SavedCollectionsLibraryDarkPreview() = SavedCollectionsLibrarySample(true)
@Preview @Composable private fun SavedCollectionsPrivateOnlyLightPreview() = SavedCollectionsLibrarySample(false, includePublic = false)
@Preview @Composable private fun SavedCollectionsPrivateOnlyDarkPreview() = SavedCollectionsLibrarySample(true, includePublic = false)
@Composable private fun SavedCollectionsLoadingSample(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    SavedCollectionsLibrary(SavedCollectionsState(SavedCollectionsMode.Library, signedIn = true, loading = true), {})
}
@Preview @Composable private fun SavedCollectionsLoadingLightPreview() = SavedCollectionsLoadingSample(false)
@Preview @Composable private fun SavedCollectionsLoadingDarkPreview() = SavedCollectionsLoadingSample(true)
@Composable private fun SavedCollectionsRefreshingSample(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    SavedCollectionsLibrary(SavedCollectionsState(SavedCollectionsMode.Library, signedIn = true,
        loading = false, listsLoaded = true, refreshing = true,
        lists = listOf(SavedCollectionSummary("cached", "Избранное", itemCount = 2))), {})
}
@Preview @Composable private fun SavedCollectionsRefreshingLightPreview() = SavedCollectionsRefreshingSample(false)
@Preview @Composable private fun SavedCollectionsRefreshingDarkPreview() = SavedCollectionsRefreshingSample(true)
