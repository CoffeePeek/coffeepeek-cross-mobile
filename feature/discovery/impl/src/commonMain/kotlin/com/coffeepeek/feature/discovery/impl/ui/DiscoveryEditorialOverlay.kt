package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.impl.editorial.EditorialCatalogScreenContent
import com.coffeepeek.feature.discovery.impl.editorial.EditorialState
import com.coffeepeek.feature.discovery.impl.editorial.EditorialPlacement
import com.coffeepeek.feature.discovery.impl.editorial.editorialPreviewSummary
import com.coffeepeek.feature.discovery.domain.model.CityEntry
import com.coffeepeek.feature.discovery.api.EditorialCollectionsHost
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.feature.discovery.api.EditorialCollectionsEntry

/** Catalog disclosure stays in the destination so discovery state and scroll are retained. */
@Composable
internal fun DiscoveryEditorialOverlay(
    ui: DiscoveryTabState, entry: EditorialCollectionsEntry?, visible: Boolean, reduceMotion: Boolean,
    bottomClearance: Dp, onOpenCollection: (String) -> Unit,
) {
    AnimatedVisibility(visible = ui.showEditorial && entry != null, modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(if (reduceMotion) 0 else 300)) + slideInVertically(tween(if (reduceMotion) 0 else 360)) { it / 5 },
        exit = fadeOut(tween(if (reduceMotion) 0 else 240)) + slideOutVertically(tween(if (reduceMotion) 0 else 360)) { -it / 5 }) {
        entry?.Catalog(ui.editorialCitySlug, ui::closeEditorial, onOpenCollection, Modifier.fillMaxSize(),
            active = visible && ui.showEditorial, bottomClearance = bottomClearance + 88.dp)
    }
}

@Composable
internal fun discoveryEditorialOpen(ui: DiscoveryTabState): (String?) -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return { city ->
        focus.clearFocus(force = true)
        keyboard?.hide()
        ui.openEditorial(city)
    }
}

@Composable
private fun DiscoveryEditorialOverlayPreview(dark: Boolean, fontScale: Float = 1f) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides
        Density(LocalDensity.current.density, fontScale)) {
        val ui = remember {
            DiscoveryTabState(LazyListState(), LazyListState(),
                LazyListState(), mutableStateOf(false),
                mutableStateOf(true), mutableStateOf<String?>("minsk"))
        }
        Box(Modifier.width(if (fontScale > 1f) 320.dp else 380.dp).height(900.dp)) {
            DiscoveryEditorialOverlay(ui, PreviewEditorialEntry, true, true, 16.dp, {})
        }
    }
}

private object PreviewEditorialEntry : EditorialCollectionsEntry {
    @Composable
    override fun DiscoverySection(citySlug: String?, active: Boolean, onOpenCatalog: (String?) -> Unit,
        onOpenCollection: (String) -> Unit, modifier: Modifier) = Unit

    @Composable
    override fun Catalog(citySlug: String?, onBack: () -> Unit, onOpenCollection: (String) -> Unit, modifier: Modifier,
        active: Boolean, bottomClearance: Dp) {
        EditorialCatalogScreenContent(
            EditorialState(EditorialPlacement.Catalog,
                citySlug = citySlug, active = active, cities = listOf(CityEntry("minsk", "Минск")),
                collections = listOf(editorialPreviewSummary())),
            EditorialCollectionsHost(), onBack, {}, modifier, bottomClearance)
    }

    @Composable
    override fun Detail(slug: String, onBack: () -> Unit, onOpenShop: (String) -> Unit,
        onSignIn: () -> Unit, onShare: (String) -> Unit, modifier: Modifier) = Unit
}

@Preview
@Composable private fun EditorialDisclosureLightPreview() = DiscoveryEditorialOverlayPreview(false)
@Preview
@Composable private fun EditorialDisclosureDarkPreview() = DiscoveryEditorialOverlayPreview(true)
@Preview
@Composable private fun EditorialDisclosureLargeLightPreview() = DiscoveryEditorialOverlayPreview(false, 2f)
@Preview
@Composable private fun EditorialDisclosureLargeDarkPreview() = DiscoveryEditorialOverlayPreview(true, 2f)
