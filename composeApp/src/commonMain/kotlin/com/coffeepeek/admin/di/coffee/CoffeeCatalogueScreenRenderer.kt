package com.coffeepeek.admin.di.coffee

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.admin.di.attribution.SharePlacement
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.core.designsystem.component.CoffeePeekBrandedImage
import com.coffeepeek.admin.di.media.PlatformPhotoViewer
import com.coffeepeek.core.designsystem.component.CoffeePeekPhotoViewerImages
import com.coffeepeek.admin.ui.screen.coffee.CoffeeScreenRenderer
import com.coffeepeek.admin.utils.OpenInBrowser
import com.coffeepeek.admin.utils.ShareHelper
import com.coffeepeek.admin.utils.utcIsoToLocalDateTime
import com.coffeepeek.feature.coffee.api.CoffeeDetailEntry
import com.coffeepeek.feature.coffee.domain.repository.CoffeeRepository
import com.coffeepeek.feature.coffee.impl.createCoffeeDetailEntry

/**
 * Routes to coffee details on both platforms; root navigation, browser, share and photo viewer stay app-owned.
 */
internal class FeatureCoffeeScreenRenderer(
    private val detail: CoffeeDetailEntry,
) : CoffeeScreenRenderer {
    @Composable
    override fun Detail(slug: String) {
        detail.Content(slug, onBack = Navigator::popBack,
            onOpenCoffee = { Navigator.navigate(Navigator.Screen.CoffeeDetail(it)) },
            onOpenRoaster = { Navigator.navigate(Navigator.Screen.RoasterDetail(it)) },
            onOpenSeller = OpenInBrowser::openInBrowser,
            onShare = { name, path -> com.coffeepeek.admin.di.attribution.AppAttribution.shareAction(path, SharePlacement.Coffee, name) }, modifier = Modifier)
    }
}

internal fun featureCoffeeScreenRenderer(repository: CoffeeRepository): FeatureCoffeeScreenRenderer {
    val image: @Composable (String, String, Modifier, androidx.compose.ui.layout.ContentScale) -> Unit =
        { url, description, modifier, scale ->
            CoffeePeekBrandedImage(imageUrl = url, modifier = modifier, contentDescription = description, contentScale = scale)
        }
    return FeatureCoffeeScreenRenderer(
        createCoffeeDetailEntry(repository, image,
            { urls, index, onDismiss -> PlatformPhotoViewer(CoffeePeekPhotoViewerImages(urls), index, onDismiss = onDismiss) },
            ::utcIsoToLocalDateTime, CoffeeCatalogueAnalytics, CoffeeCatalogueScreenAnalytics),
    )
}
