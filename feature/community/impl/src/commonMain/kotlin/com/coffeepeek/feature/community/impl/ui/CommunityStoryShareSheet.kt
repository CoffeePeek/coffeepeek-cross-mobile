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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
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
    val feedback = remember(story.key) { SnackbarHostState() }
    var attempt by remember(story.key) { mutableIntStateOf(0) }
    val type = CommunityStoryType(rememberTextMeasurer(cacheSize = 0), MaterialTheme.typography.bodyLarge)
    val star = coffeePeekIconPainter(CoffeePeekIcons.StarFilled)
    val cup = coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop)
    val header = CommunityStoryHeader(story, type, star, cup, initialDark)
    val selected = communityStoryPage(story, true, header.availableHeight) { type.measure(it).size.height.toDouble() }
    val photos = key(story.key, attempt) { storyPainters(story, selected, host) }
    val requiredImages = selected.photos + listOfNotNull(story.coffeeBag?.imageUrl)
    val brews = communityStoryBrewArtwork().map { painterResource(it) }
    val painters = CommunityStoryStyle.entries.map { style -> CommunityStoryPainter(story, selected, type, photos,
        star, cup, brews, style) }
    CoffeePeekSwipeDismissModalBottomSheet(dismiss, story.labels.close, expandToMaxHeight = true) {
        CommunityStorySheetContent(story, painters, pager, busy.value, feedback) {
            key(story.key, pager.currentPage, attempt) {
                StoryDeliveryControls(story, painters[pager.currentPage], requiredImages.all(photos::containsKey),
                    sender, valid, busy, !pager.isScrollInProgress, feedback) { attempt++ }
            }
        }
    }
}

@Composable
private fun storyPainters(story: CommunityStory, page: CommunityStoryPage, host: CommunityHost): Map<String, Painter> = buildMap {
    story.avatar?.let { url -> host.storyImage(url)?.let { put(url, it) } }
    story.coffeeBag?.imageUrl?.let { url -> host.storyImage(url)?.let { put(url, it) } }
    page.photos.forEach { url -> host.storyImage(url)?.let { put(url, it) } }
}

@Composable
private fun CommunityStorySheetContent(story: CommunityStory, painters: List<Painter>, pager: PagerState,
    busy: Boolean, feedback: SnackbarHostState, delivery: @Composable () -> Unit) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val labels = listOf(story.labels.light, story.labels.lightPattern, story.labels.dark, story.labels.darkPattern)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = maxOf(maxHeight, 620.dp * fontScale)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().height(height).padding(horizontal = 20.dp).padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(story.labels.title, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                StoryPreviewCarousel(story, painters, pager, !busy, Modifier.weight(1f))
                CoffeePeekPagerIndicator(pager, labels, enabled = !busy)
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { delivery() }
            }
        }
        SnackbarHost(feedback, Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 100.dp))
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
                    story.note, story.drink, story.coffeeBag?.roaster).joinToString(", "), Modifier.width(width))
            }
        }
    }
}

@Composable
private fun StoryDeliveryControls(story: CommunityStory, painter: Painter, ready: Boolean,
    sender: CommunityStorySender, valid: () -> Boolean, busy: MutableState<Boolean>, settled: Boolean,
    feedback: SnackbarHostState, retry: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(ready) {
        if (!ready) {
            val loading = launch { feedback.showSnackbar(story.labels.loading, duration = SnackbarDuration.Indefinite) }
            delay(12_000)
            loading.cancelAndJoin()
            if (feedback.showSnackbar(story.labels.failed, story.labels.retry, duration = SnackbarDuration.Indefinite) ==
                SnackbarResult.ActionPerformed) retry()
        }
    }
    val deliver = rememberStoryDelivery(story, painter, ready && settled, sender, valid, busy) { message ->
        if (message != null) scope.launch {
            feedback.currentSnackbarData?.dismiss()
            feedback.showSnackbar(message)
        }
    }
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)) {
        StoryDeliveryButton(labels.instagram, CoffeePeekIcons.Instagram, enabled) {
            send(CommunityStoryDestination.Instagram)
        }
        StoryDeliveryButton(labels.save, CoffeePeekIcons.Photo, enabled) {
            send(CommunityStoryDestination.Save)
        }
        StoryDeliveryButton(labels.more, CoffeePeekIcons.MoreHorizontal, enabled) {
            send(CommunityStoryDestination.More)
        }
    }
}

@Composable
private fun StoryDeliveryButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean, click: () -> Unit) {
    Column(Modifier.width(66.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CoffeePeekIconButton(click, Modifier.size(66.dp).background(
            CoffeePeekColors.Primary.copy(alpha = if (enabled) 1f else .4f), CircleShape), enabled = enabled,
            glass = false, contentDescription = label,
            colors = IconButtonDefaults.iconButtonColors(contentColor = CoffeePeekColors.LightTextPrimary)) {
            Icon(icon, null, Modifier.size(27.dp))
        }
        Text(label, Modifier.wrapContentWidth(unbounded = true), style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center, softWrap = false)
    }
}

@Composable
private fun StoryShareSheetPreview(dark: Boolean, showFeedback: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    val story = CommunityStory("preview", "Matvey", null, "November 28, 2026", "LoveCoffee", "Definitely recommend it.",
        4.7, "V60 / pour-over", listOf("preview-photo"), "", communityStoryLabels())
    val type = CommunityStoryType(rememberTextMeasurer(), MaterialTheme.typography.bodyLarge)
    val pager = rememberPagerState(initialPage = if (dark) 2 else 0) { 4 }
    val feedback = remember { SnackbarHostState() }
    LaunchedEffect(showFeedback) {
        if (showFeedback) feedback.showSnackbar(story.labels.saved, duration = SnackbarDuration.Indefinite)
    }
    val painters = CommunityStoryStyle.entries.map { style ->
        CommunityStoryPainter(story, CommunityStoryPage(story.note, emptyList()), type, emptyMap(),
            coffeePeekIconPainter(CoffeePeekIcons.StarFilled), coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop),
            communityStoryBrewArtwork().map { painterResource(it) }, style)
    }
    Surface(Modifier.size(390.dp, 760.dp)) {
        CommunityStorySheetContent(story, painters, pager, false, feedback) {
            StoryDeliveryButtons(story.labels, true) {}
        }
    }
}

@Preview @Composable private fun StoryShareSheetLightPreview() = StoryShareSheetPreview(false)
@Preview @Composable private fun StoryShareSheetDarkPreview() = StoryShareSheetPreview(true)
@Preview @Composable private fun StoryShareSheetSavedLightPreview() = StoryShareSheetPreview(false, showFeedback = true)
@Preview @Composable private fun StoryShareSheetSavedDarkPreview() = StoryShareSheetPreview(true, showFeedback = true)

@Composable
private fun StoryDeliveryLabelsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
        Surface {
            Box(Modifier.width(320.dp).padding(20.dp)) {
                StoryDeliveryButtons(communityStoryLabels(), true) {}
            }
        }
    }
}

@Preview @Composable private fun StoryDeliveryLabelsLightPreview() = StoryDeliveryLabelsPreview(false)
@Preview @Composable private fun StoryDeliveryLabelsDarkPreview() = StoryDeliveryLabelsPreview(true)
