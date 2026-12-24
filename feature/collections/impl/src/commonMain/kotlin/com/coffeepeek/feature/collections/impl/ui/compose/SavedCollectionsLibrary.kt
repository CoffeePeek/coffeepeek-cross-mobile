package com.coffeepeek.feature.collections.impl.ui.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.collections.domain.model.*
import com.coffeepeek.feature.collections.impl.ui.compose.component.SavedCollectionRow
import com.coffeepeek.feature.collections.impl.ui.model.*
import com.coffeepeek.feature.collections.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

/** Search earns its place only once the lists no longer fit on one screen. */
private const val SearchableListCount = 8

@Composable
internal fun SavedCollectionsLibrary(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit,
    modifier: Modifier = Modifier, image: @Composable (SavedCollectionSummary, Modifier) -> Unit = { _, m -> CoffeePeekImagePlaceholder(m) }) {
    CoffeePeekScaffold(modifier, topBar = { SavedLibraryToolbar(state, action) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.signedIn && state.loading && !state.listsLoaded) SavedCollectionsLibraryShimmer()
            else {
                SavedCollectionsStatus(state, action)
                if (state.signedIn) SavedLibraryList(state, action, image)
            }
        }
    }
}

@Composable
private fun SavedLibraryToolbar(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit) {
    CoffeePeekTopBar(stringResource(Res.string.collections_library), stringResource(Res.string.collections_back),
        onBack = { action(SavedCollectionsAction.Back) }, actions = {
            CoffeePeekPlainIconButton({ action(SavedCollectionsAction.OpenEditor(null)) }, enabled = state.signedIn && !state.busy) {
                CoffeePeekIcon(CoffeePeekIcons.Add, stringResource(Res.string.collections_new_list))
            }
        })
}

@Composable
private fun SavedLibraryList(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit,
    image: @Composable (SavedCollectionSummary, Modifier) -> Unit) {
    val listState = rememberLazyListState()
    CoffeePeekPullToRefresh(listState, state.refreshing, { action(SavedCollectionsAction.Refresh) },
        stringResource(Res.string.collections_refresh), stringResource(Res.string.collections_loading), Modifier.fillMaxSize()) { scroll ->
        LazyColumn(scroll.fillMaxSize(), state = listState, contentPadding = coffeePeekScrollContentPadding(PaddingValues(16.dp))) {
            if (state.lists.size >= SearchableListCount || state.query.isNotEmpty())
                item("search") { SavedCollectionsSearch(state, action) }
            SavedCollectionVisibility.entries.reversed().forEach { visibility ->
                savedLibrarySection(visibility, state.lists.filter {
                    it.visibility == visibility && matchesCollectionQuery(it.title, state.query)
                }, action, image)
            }
            savedLibraryPlaceholders(state, action)
        }
    }
}

private fun LazyListScope.savedLibrarySection(visibility: SavedCollectionVisibility, lists: List<SavedCollectionSummary>,
    action: (SavedCollectionsAction) -> Unit, image: @Composable (SavedCollectionSummary, Modifier) -> Unit) {
    if (lists.isEmpty()) return
    item(visibility.name) { SavedLibrarySectionTitle(visibility) }
    itemsIndexed(lists, key = { _, value -> value.id }) { index, value ->
        SavedCollectionRow(value, first = index == 0, last = index == lists.lastIndex,
            onClick = { action(SavedCollectionsAction.OpenEditor(value.id)) }) { image(value, it) }
    }
}

private fun LazyListScope.savedLibraryPlaceholders(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit) {
    if (state.lists.isEmpty()) {
        if (!state.loading && state.failure != SavedCollectionsFailure.Load) item("empty") {
            CoffeePeekEmptyState(stringResource(Res.string.collections_library_empty),
                stringResource(Res.string.collections_library_empty_hint), CoffeePeekIcons.ListStar, Modifier.padding(top = 48.dp),
                stringResource(Res.string.collections_new_list)) { action(SavedCollectionsAction.OpenEditor(null)) }
        }
    } else if (state.lists.none { matchesCollectionQuery(it.title, state.query) }) item("no-matches") {
        Text(stringResource(Res.string.collections_no_matches), Modifier.fillMaxWidth().padding(vertical = 32.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SavedLibrarySectionTitle(visibility: SavedCollectionVisibility) {
    Text(stringResource(if (visibility == SavedCollectionVisibility.Public) Res.string.collections_public_lists else Res.string.collections_private_lists),
        Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SavedCollectionsLibraryShimmer() {
    val loading = stringResource(Res.string.collections_loading)
    Column(Modifier.padding(16.dp).semantics { contentDescription = loading }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CoffeePeekShimmer(Modifier.width(112.dp).height(20.dp))
        repeat(5) { CoffeePeekShimmer(Modifier.fillMaxWidth().height(76.dp)) }
    }
}

@Composable
internal fun SavedCollectionsSearch(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit) {
    CoffeePeekSearchField(state.query, { action(SavedCollectionsAction.Query(it)) },
        stringResource(Res.string.collections_search_lists), stringResource(Res.string.collections_clear_search),
        enabled = !state.busy, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun SavedCollectionSectionTitle(visibility: SavedCollectionVisibility) {
    Text(stringResource(if (visibility == SavedCollectionVisibility.Public) Res.string.collections_public_lists else Res.string.collections_private_lists),
        style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

@Composable private fun SavedCollectionsLibrarySample(dark: Boolean, includePublic: Boolean = true) = CoffeePeekTheme(darkTheme = dark) {
    SavedCollectionsLibrary(SavedCollectionsState(SavedCollectionsMode.Library, signedIn = true, loading = false,
        lists = listOfNotNull(SavedCollectionSummary("one", "Favorite coffee shops", visibility = SavedCollectionVisibility.Public,
            itemCount = 8).takeIf { includePublic }, SavedCollectionSummary("two", "Favorites", itemCount = 3))), {})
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
        lists = listOf(SavedCollectionSummary("cached", "Favorites", itemCount = 2))), {})
}
@Preview @Composable private fun SavedCollectionsRefreshingLightPreview() = SavedCollectionsRefreshingSample(false)
@Preview @Composable private fun SavedCollectionsRefreshingDarkPreview() = SavedCollectionsRefreshingSample(true)
@Preview @Composable private fun SavedCollectionsEmptyLightPreview() = SavedCollectionsEmptySample(false)
@Preview @Composable private fun SavedCollectionsEmptyDarkPreview() = SavedCollectionsEmptySample(true)
@Composable private fun SavedCollectionsEmptySample(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    SavedCollectionsLibrary(SavedCollectionsState(SavedCollectionsMode.Library, signedIn = true, loading = false), {})
}
