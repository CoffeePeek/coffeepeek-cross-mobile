package com.coffeepeek.feature.community.impl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.*
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.api.*
import io.github.alexzhirkevich.qrose.ImageFormat
import io.github.alexzhirkevich.qrose.toByteArray
import kotlinx.coroutines.*
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun CommunityStoryShareSheet(story: CommunityStory, host: CommunityHost, sender: CommunityStorySender,
    initialDark: Boolean, valid: () -> Boolean, dismiss: () -> Unit) {
    val pager = rememberPagerState(initialPage = if (initialDark) 2 else 0) { CommunityStoryStyle.entries.size }
    val busy = remember(story.key) { mutableStateOf(false) }
    var attempt by remember(story.key) { mutableIntStateOf(0) }
    var page by remember(story.key) { mutableIntStateOf(0) }
    val type = CommunityStoryType(rememberTextMeasurer(cacheSize = 0), MaterialTheme.typography.bodyLarge)
    val pages = communityStoryPages(story, true) { type.measure(it).size.height.toDouble() }
    val selected = pages[page.coerceIn(pages.indices)]
    val photos = key(story.key, page, attempt) { storyPainters(story, selected, host) }
    val star = coffeePeekIconPainter(CoffeePeekIcons.StarFilled)
    val cup = coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop)
    val heart = coffeePeekIconPainter(CoffeePeekIcons.FavoriteFilled)
    val brews = communityStoryBrewArtwork().map { painterResource(it) }
    val painters = CommunityStoryStyle.entries.map { style -> CommunityStoryPainter(story, selected, type, photos,
        star, cup, heart, brews, style, if (pages.size == 1) "" else "${page + 1} / ${pages.size}") }
    CoffeePeekSwipeDismissModalBottomSheet(dismiss, story.labels.close, expandToMaxHeight = true) {
        CommunityStorySheetContent(story, painters, pager, page, pages.size, busy.value,
            { if (!busy.value) page = it }) {
            key(story.key, page, pager.currentPage, attempt) {
                StoryDeliveryControls(story, painters[pager.currentPage], selected.photos.all(photos::containsKey),
                    sender, valid, busy, !pager.isScrollInProgress) { attempt++ }
            }
        }
    }
}

@Composable
private fun storyPainters(story: CommunityStory, page: CommunityStoryPage, host: CommunityHost): Map<String, Painter> = buildMap {
    story.avatar?.let { url -> host.storyImage(url)?.let { put(url, it) } }
    page.photos.forEach { url -> host.storyImage(url)?.let { put(url, it) } }
}

@Composable
private fun CommunityStorySheetContent(story: CommunityStory, painters: List<Painter>, pager: PagerState, page: Int,
    pageCount: Int, busy: Boolean, onPage: (Int) -> Unit, delivery: @Composable () -> Unit) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val labels = listOf(story.labels.light, story.labels.lightPattern, story.labels.dark, story.labels.darkPattern)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = maxOf(maxHeight, 620.dp * fontScale)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().height(height).padding(horizontal = 20.dp).padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(story.labels.title, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.titleLarge)
                StoryPreviewCarousel(story, painters, pager, !busy, Modifier.weight(1f))
                CoffeePeekPagerIndicator(pager, labels, enabled = !busy)
                if (pageCount > 1) StoryPageControls(page, pageCount, story.labels, !busy, onPage)
                Spacer(Modifier.height(12.dp))
                delivery()
            }
        }
    }
}

@Composable
private fun StoryPreviewCarousel(story: CommunityStory, painters: List<Painter>, pager: PagerState,
    enabled: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth * .88f, maxHeight * 9f / 16f)
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = enabled) { index ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CommunityStoryPoster(painters[index], listOfNotNull(story.author, story.title, story.date,
                    story.note, story.drink).joinToString(", "), Modifier.width(width))
            }
        }
    }
}

@Composable
private fun StoryPageControls(page: Int, count: Int, labels: CommunityStoryLabels, enabled: Boolean, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        CoffeePeekIconButton({ change(page - 1) }, enabled = enabled && page > 0, glass = false, contentDescription = labels.previous) {
            Icon(CoffeePeekIcons.ChevronLeft, null)
        }
        Text("${page + 1} / $count", style = MaterialTheme.typography.bodySmall)
        CoffeePeekIconButton({ change(page + 1) }, enabled = enabled && page + 1 < count, glass = false, contentDescription = labels.next) {
            Icon(CoffeePeekIcons.ChevronRight, null)
        }
    }
}

@Composable
private fun StoryDeliveryControls(story: CommunityStory, painter: Painter, ready: Boolean,
    sender: CommunityStorySender, valid: () -> Boolean, busy: MutableState<Boolean>, settled: Boolean, retry: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    var timedOut by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        timedOut = false
        if (!ready) {
            delay(12_000)
            timedOut = true
        }
    }
    val deliver = rememberStoryDelivery(story, painter, ready && settled, sender, valid, busy) { message = it }
    if (!ready) Text(if (timedOut) story.labels.failed else story.labels.loading, style = MaterialTheme.typography.bodySmall)
    if (timedOut && !ready) TextButton(retry) { Text(story.labels.retry) }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    StoryDeliveryButtons(story.labels, ready && settled && !busy.value, deliver)
}

@Composable
private fun rememberStoryDelivery(story: CommunityStory, painter: Painter, ready: Boolean,
    sender: CommunityStorySender, valid: () -> Boolean, busy: MutableState<Boolean>,
    message: (String?) -> Unit): (CommunityStoryDestination) -> Unit {
    val scope = rememberCoroutineScope()
    return { target ->
        if (!busy.value && ready && valid()) {
            busy.value = true
            scope.launch {
                try {
                    val bytes = painter.toByteArray(1080, 1920, ImageFormat.PNG)
                    if (valid()) message(when (sender.send(bytes, story.caption, target)) {
                        CommunityStoryDelivery.Success -> story.labels.saved.takeIf { target == CommunityStoryDestination.Save }
                        CommunityStoryDelivery.Cancelled -> null
                        CommunityStoryDelivery.Failure -> story.labels.failed
                    })
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    message(story.labels.failed)
                } finally {
                    busy.value = false
                }
            }
        }
    }
}

@Composable
private fun StoryDeliveryButtons(labels: CommunityStoryLabels, enabled: Boolean, send: (CommunityStoryDestination) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        StoryDeliveryButton(labels.instagram, CoffeePeekIcons.Instagram, enabled) { send(CommunityStoryDestination.Instagram) }
        StoryDeliveryButton(labels.save, CoffeePeekIcons.Photo, enabled) { send(CommunityStoryDestination.Save) }
        StoryDeliveryButton(labels.more, CoffeePeekIcons.MoreHorizontal, enabled) { send(CommunityStoryDestination.More) }
    }
}

@Composable
private fun StoryDeliveryButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean, click: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CoffeePeekIconButton(click, Modifier.size(60.dp).background(
            CoffeePeekColors.Primary.copy(alpha = if (enabled) 1f else .4f), CircleShape), enabled = enabled,
            glass = false, contentDescription = label,
            colors = IconButtonDefaults.iconButtonColors(contentColor = CoffeePeekColors.LightTextPrimary)) {
            Icon(icon, null, Modifier.size(27.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StoryShareSheetPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val story = CommunityStory("preview", "Матвей", null, "28 ноября 2026", "LoveCoffee", "Рекомендую однозначно.",
        4.7, "V60 / воронка", listOf("preview-photo"), "", communityStoryLabels())
    val type = CommunityStoryType(rememberTextMeasurer(), MaterialTheme.typography.bodyLarge)
    val pager = rememberPagerState(initialPage = if (dark) 2 else 0) { 4 }
    val painters = CommunityStoryStyle.entries.map { style ->
        CommunityStoryPainter(story, CommunityStoryPage(story.note, emptyList()), type, emptyMap(),
            coffeePeekIconPainter(CoffeePeekIcons.StarFilled), coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop),
            coffeePeekIconPainter(CoffeePeekIcons.FavoriteFilled), communityStoryBrewArtwork().map { painterResource(it) }, style, "")
    }
    Surface(Modifier.size(390.dp, 760.dp)) {
        CommunityStorySheetContent(story, painters, pager, 0, 1, false, {}) {
            StoryDeliveryButtons(story.labels, true) {}
        }
    }
}

@Preview @Composable private fun StoryShareSheetLightPreview() = StoryShareSheetPreview(false)
@Preview @Composable private fun StoryShareSheetDarkPreview() = StoryShareSheetPreview(true)
