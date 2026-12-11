package com.coffeepeek.feature.roaster.impl.ui.compose.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coffeepeek.core.designsystem.component.CoffeePeekActivityIndicator
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekImage
import com.coffeepeek.core.designsystem.component.CoffeePeekShelfLedge
import com.coffeepeek.core.designsystem.component.CoffeePeekShelfLedgeHeight
import com.coffeepeek.core.designsystem.component.CoffeePeekShelfLedgeOverlap
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.roaster.domain.model.RoasterCoffeeShelf
import com.coffeepeek.feature.roaster.domain.model.RoasterShelfBag
import com.coffeepeek.feature.roaster.domain.model.RoasterShelfBagImage
import com.coffeepeek.feature.roaster.impl.resources.Res
import com.coffeepeek.feature.roaster.impl.resources.roaster_coffee_price
import com.coffeepeek.feature.roaster.impl.resources.roaster_coffee_price_weight
import com.coffeepeek.feature.roaster.impl.resources.roaster_coffees_empty
import com.coffeepeek.feature.roaster.impl.resources.roaster_coffees_load_failed
import com.coffeepeek.feature.roaster.impl.resources.roaster_coffees_show_all
import com.coffeepeek.feature.roaster.impl.resources.roaster_coffees_title
import com.coffeepeek.feature.roaster.impl.resources.roaster_detail_retry
import com.coffeepeek.feature.roaster.impl.resources.roaster_loading
import com.coffeepeek.feature.roaster.impl.resources.roaster_open_coffee
import com.coffeepeek.feature.roaster.impl.ui.compose.model.RoasterImage
import com.coffeepeek.feature.roaster.impl.ui.data.formatRoasterPrice
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val SHELF_COLUMNS = 3
private val ShelfBagHeight = 136.dp
private val ShelfBagShape = RoundedCornerShape(12.dp)

/**
 * Available coffees on glass shelves, three bags per shelf, one lazy item per shelf. While [RoasterCoffeeShelf.hasMore],
 * the next bags stand blurred under a button that reveals the next page (and retries a failed one).
 */
internal fun LazyListScope.roasterCoffeeShelfSection(
    shelf: RoasterCoffeeShelf, loadingMore: Boolean, loadMoreFailed: Boolean,
    onOpenCoffee: (String) -> Unit, onLoadMore: () -> Unit, image: RoasterImage,
) {
    item(key = "coffee-shelf-title") { RoasterCoffeeShelfTitle(empty = shelf.items.isEmpty()) }
    items(shelf.items.chunked(SHELF_COLUMNS), key = { "coffee-shelf-${it.first().id}" }) { row ->
        RoasterShelfRow(row, image, onOpenCoffee, Modifier.padding(horizontal = CoffeePeekDimens.spacing4))
    }
    if (shelf.hasMore) item(key = "coffee-shelf-more") {
        RoasterShelfMore(shelf.previewItems, loadingMore, loadMoreFailed, onLoadMore, image)
    }
}

@Composable
private fun RoasterCoffeeShelfTitle(empty: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        Text(stringResource(Res.string.roaster_coffees_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (empty) Text(stringResource(Res.string.roaster_coffees_empty), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Bags stand on one glass ledge that blurs what is behind it; [onOpen] is null for the inert preview row. */
@Composable
private fun RoasterShelfRow(bags: List<RoasterShelfBag>, image: RoasterImage, onOpen: ((String) -> Unit)?, modifier: Modifier = Modifier) {
    val haze = rememberHazeState()
    Box(modifier.fillMaxWidth().padding(bottom = CoffeePeekDimens.spacing4)) {
        Row(Modifier.fillMaxWidth().hazeSource(haze), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(SHELF_COLUMNS) { index ->
                val bag = bags.getOrNull(index)
                if (bag == null) Spacer(Modifier.weight(1f))
                else RoasterShelfBagTile(bag, image, onOpen?.let { open -> { open(bag.slug) } }, Modifier.weight(1f))
            }
        }
        CoffeePeekShelfLedge(Modifier.offset(y = ShelfBagHeight - CoffeePeekShelfLedgeOverlap), haze)
    }
}

@Composable
private fun RoasterShelfBagTile(bag: RoasterShelfBag, image: RoasterImage, onOpen: (() -> Unit)?, modifier: Modifier) {
    val openLabel = stringResource(Res.string.roaster_open_coffee, bag.name)
    val clickable = if (onOpen == null) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
    Column(modifier.then(clickable).semantics(mergeDescendants = true) { }) {
        // The caption names the bag; the picture itself is decorative for accessibility.
        Box(Modifier.fillMaxWidth().height(ShelfBagHeight).clearAndSetSemantics { }) {
            RoasterShelfBagPicture(bag.image, bag.name, image, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(CoffeePeekShelfLedgeHeight - CoffeePeekShelfLedgeOverlap + CoffeePeekDimens.spacing1))
        Text(bag.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(roasterShelfPrice(bag), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun roasterShelfPrice(bag: RoasterShelfBag): String {
    val price = formatRoasterPrice(bag.minPrice)
    val weight = bag.weightGrams ?: return stringResource(Res.string.roaster_coffee_price, price, bag.currency)
    return stringResource(Res.string.roaster_coffee_price_weight, price, bag.currency, weight.toString())
}

/** A cutout stands on the shelf; a card (or a cutout that cannot be loaded) shows the original photo. */
@Composable
private fun RoasterShelfBagPicture(value: RoasterShelfBagImage, name: String, image: RoasterImage, modifier: Modifier) {
    var cutoutFailed by remember(value) { mutableStateOf(false) }
    if (value is RoasterShelfBagImage.Cutout && !cutoutFailed) {
        RoasterShelfCutout(value, name, modifier) { cutoutFailed = true }
        return
    }
    val url = when (value) {
        is RoasterShelfBagImage.Cutout -> value.fallbackUrl
        is RoasterShelfBagImage.Card -> value.url
    }
    image(url.orEmpty(), name, modifier.shadow(4.dp, ShelfBagShape).clip(ShelfBagShape), ContentScale.Crop, 14.sp)
}

@Composable
private fun RoasterShelfCutout(value: RoasterShelfBagImage.Cutout, name: String, modifier: Modifier, onFailed: () -> Unit) {
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        // A soft contact shadow where the bag meets the shelf.
        Canvas(Modifier.fillMaxWidth(.75f).height(12.dp).offset(y = 4.dp)) {
            scale(1f, size.height / size.width) {
                val radius = size.width / 2
                drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = .3f), Color.Transparent), radius = radius), radius)
            }
        }
        val fit = value.aspectRatio?.let { Modifier.fillMaxHeight().aspectRatio(it, matchHeightConstraintsFirst = true) }
            ?: Modifier.fillMaxSize()
        CoffeePeekImage(value.url, contentScale = ContentScale.Fit, modifier = fit, contentDescription = name,
            alignment = Alignment.BottomCenter, onFailed = onFailed)
    }
}

/** The blurred next shelf; Modifier.blur is a no-op before Android 12, so the scrim alone hides it there. */
@Composable
private fun RoasterShelfMore(preview: List<RoasterShelfBag>, loading: Boolean, failed: Boolean, onLoadMore: () -> Unit, image: RoasterImage) {
    val background = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4), contentAlignment = Alignment.Center) {
        if (preview.isNotEmpty()) {
            RoasterShelfRow(preview, image, onOpen = null, modifier = Modifier.blur(10.dp).clearAndSetSemantics { })
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(background.copy(alpha = .35f), background))))
        }
        RoasterShelfMoreAction(loading, failed, onLoadMore)
    }
}

@Composable
private fun RoasterShelfMoreAction(loading: Boolean, failed: Boolean, onLoadMore: () -> Unit) {
    Column(Modifier.padding(CoffeePeekDimens.spacing4), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        if (loading) {
            CoffeePeekActivityIndicator(stringResource(Res.string.roaster_loading))
            return@Column
        }
        if (failed) Text(stringResource(Res.string.roaster_coffees_load_failed), style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center)
        val label = stringResource(if (failed) Res.string.roaster_detail_retry else Res.string.roaster_coffees_show_all)
        CoffeePeekButton(label, onLoadMore, fillWidth = false)
    }
}

private fun previewBag(index: Int, cutout: Boolean = index % 2 == 0) = RoasterShelfBag(
    id = "bag-$index", slug = "coffee-$index", name = listOf("Эфиопия Гуджи", "Колумбия Уила", "Кения АА")[index % 3],
    subtitle = "Эфиопия · Мытая",
    image = if (cutout) RoasterShelfBagImage.Cutout("https://preview.invalid/$index.webp", null, .72f) else RoasterShelfBagImage.Card(null),
    minPrice = 32.0 + index, currency = "BYN", weightGrams = if (index % 4 == 3) null else 250,
)

@Composable
private fun RoasterCoffeeShelfPreview(dark: Boolean, count: Int, loading: Boolean = false, failed: Boolean = false) =
    CoffeePeekTheme(darkTheme = dark) {
        val shelf = RoasterCoffeeShelf(totalAvailableCount = 30, hasMore = count > 9, shelfVersion = "preview",
            items = List(minOf(count, 9)) { previewBag(it) }, previewItems = List(if (count > 9) 3 else 0) { previewBag(9 + it) }, nextOffset = 9)
        val image: RoasterImage = { _, _, modifier, _, _ -> Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) }
        LazyColumn(Modifier.background(MaterialTheme.colorScheme.background)) {
            roasterCoffeeShelfSection(shelf, loading, failed, {}, {}, image)
        }
    }

@Preview @Composable private fun RoasterCoffeeShelfFewLightPreview() = RoasterCoffeeShelfPreview(false, 5)
@Preview @Composable private fun RoasterCoffeeShelfFewDarkPreview() = RoasterCoffeeShelfPreview(true, 5)
@Preview @Composable private fun RoasterCoffeeShelfMoreLightPreview() = RoasterCoffeeShelfPreview(false, 30)
@Preview @Composable private fun RoasterCoffeeShelfMoreDarkPreview() = RoasterCoffeeShelfPreview(true, 30)
@Preview @Composable private fun RoasterCoffeeShelfLoadingLightPreview() = RoasterCoffeeShelfPreview(false, 30, loading = true)
@Preview @Composable private fun RoasterCoffeeShelfLoadingDarkPreview() = RoasterCoffeeShelfPreview(true, 30, loading = true)
@Preview @Composable private fun RoasterCoffeeShelfFailedLightPreview() = RoasterCoffeeShelfPreview(false, 30, failed = true)
@Preview @Composable private fun RoasterCoffeeShelfFailedDarkPreview() = RoasterCoffeeShelfPreview(true, 30, failed = true)
@Preview @Composable private fun RoasterCoffeeShelfEmptyLightPreview() = RoasterCoffeeShelfPreview(false, 0)
@Preview @Composable private fun RoasterCoffeeShelfEmptyDarkPreview() = RoasterCoffeeShelfPreview(true, 0)
