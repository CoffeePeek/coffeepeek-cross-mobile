package com.coffeepeek.feature.collections.impl.ui.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.collections.domain.model.*
import com.coffeepeek.feature.collections.impl.ui.compose.component.CollectionPlaceRow
import com.coffeepeek.feature.collections.impl.ui.model.*
import com.coffeepeek.feature.collections.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

/** The owner reads a collection here and opens its places; changing it is a separate, explicit step. */
@Composable
internal fun SavedCollectionDetail(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit,
    delete: () -> Unit, modifier: Modifier = Modifier, image: @Composable (Modifier) -> Unit = { CoffeePeekImagePlaceholder(it) }) {
    val value = state.collection ?: return
    CoffeePeekScaffold(modifier, topBar = { SavedDetailToolbar(state, action, delete) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SavedCollectionsStatus(state, action)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = coffeePeekScrollContentPadding(PaddingValues(16.dp))) {
                item("cover") { image(Modifier.fillMaxWidth().aspectRatio(CoffeePeekCollectionPhotoRatio)
                    .clip(RoundedCornerShape(CoffeePeekDimens.cardRadius))) }
                item("summary") { SavedDetailSummary(value.summary, value.places.size) }
                itemsIndexed(value.places, key = { _, place -> place.key }) { index, place ->
                    CollectionPlaceRow(place, null, !state.busy, first = index == 0, last = index == value.places.lastIndex) {
                        action(SavedCollectionsAction.OpenPlace(place))
                    }
                }
                if (value.places.isEmpty()) item("empty") { SavedDetailEmpty() }
            }
        }
    }
}

@Composable
private fun SavedDetailToolbar(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit, delete: () -> Unit) {
    // The large heading below names the collection, so the bar does not repeat a title.
    CoffeePeekTopBar("", stringResource(Res.string.collections_back),
        onBack = { action(SavedCollectionsAction.Back) }, actions = {
            SavedCollectionMenu(state, action, delete)
        })
}

@Composable
private fun SavedDetailSummary(value: SavedCollectionSummary, count: Int) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val isPublic = value.visibility == SavedCollectionVisibility.Public
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(value.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CoffeePeekIcon(if (isPublic) CoffeePeekIcons.Globe else CoffeePeekIcons.Lock, null, Modifier.size(16.dp), tint = secondary)
            Text(stringResource(if (isPublic) Res.string.collections_public_label else Res.string.collections_private_label) + " · " +
                stringResource(Res.string.collections_saved_count, count), style = MaterialTheme.typography.bodyMedium, color = secondary)
        }
        if (value.description.isNotBlank()) Text(value.description, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SavedDetailEmpty() {
    CoffeePeekEmptyState(stringResource(Res.string.collections_saved_empty), stringResource(Res.string.collections_add_places_hint),
        CoffeePeekIcons.Favorite)
}

@Composable private fun SavedDetailSample(dark: Boolean, empty: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    val places = if (empty) emptyList() else listOf(
        CollectionPlace(CollectionPlaceKind.CoffeeShop, "one", "Favorite coffee shop", city = "Minsk", address = "1 Coffee St"),
        CollectionPlace(CollectionPlaceKind.Roaster, "two", "Local roaster"))
    SavedCollectionDetail(SavedCollectionsState(SavedCollectionsMode.Editor, signedIn = true, loading = false,
        title = "Weekend", description = "For a slow morning", places = places, selectedPlaces = places.map { it.key }.toSet(),
        collection = SavedCollection(SavedCollectionSummary("sample", "Weekend", "For a slow morning", itemCount = places.size), places)), {}, {})
}
@Preview @Composable private fun SavedDetailLightPreview() = SavedDetailSample(false)
@Preview @Composable private fun SavedDetailDarkPreview() = SavedDetailSample(true)
@Preview @Composable private fun SavedDetailEmptyLightPreview() = SavedDetailSample(false, empty = true)
@Preview @Composable private fun SavedDetailEmptyDarkPreview() = SavedDetailSample(true, empty = true)
