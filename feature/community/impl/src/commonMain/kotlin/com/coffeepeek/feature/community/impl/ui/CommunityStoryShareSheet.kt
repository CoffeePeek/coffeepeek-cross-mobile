package com.coffeepeek.feature.community.impl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import kotlin.math.abs

@Composable
internal fun CommunityStoryShareSheet(story: CommunityStory, host: CommunityHost, sender: CommunityStorySender,
    initialDark: Boolean, valid: () -> Boolean, dismiss: () -> Unit) {
    var dark by remember(story.key) { mutableStateOf(initialDark) }
    var format by remember(story.key) { mutableIntStateOf(if (story.photos.isEmpty()) 0 else 1) }
    val busy = remember(story.key) { mutableStateOf(false) }
    var attempt by remember(story.key) { mutableIntStateOf(0) }
    var page by remember(story.key, format) { mutableIntStateOf(0) }
    val type = CommunityStoryType(rememberTextMeasurer(cacheSize = 0), MaterialTheme.typography.bodyLarge)
    val pages = communityStoryPages(story, format != 0, if (format == 2) 1 else 2) { type.measure(it).size.height.toDouble() }
    val selected = pages[page.coerceIn(pages.indices)]
    val painters = key(story.key, page, format, attempt) { storyPainters(story, selected, host, format != 0) }
    val painter = CommunityStoryPainter(story, selected, type, painters, coffeePeekIconPainter(CoffeePeekIcons.StarFilled),
        coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop), dark, format == 2,
        if (pages.size == 1) "" else "${page + 1} / ${pages.size}")
    CoffeePeekSwipeDismissModalBottomSheet(dismiss, story.labels.close, expandToMaxHeight = true) {
        CommunityStorySheetContent(story, painter, format, page, pages.size, dark, busy.value,
            { if (!busy.value) format = it }, { if (!busy.value) page = it }, { dark = !dark }) {
            key(story.key, page, format, attempt) {
                StoryDeliveryControls(story, painter, selected.photos.all(painters::containsKey), sender, valid, busy) { attempt++ }
            }
        }
    }
}

@Composable
private fun storyPainters(story: CommunityStory, page: CommunityStoryPage, host: CommunityHost,
    includePhotos: Boolean): Map<String, Painter> = buildMap {
    story.avatar?.let { url -> host.storyImage(url)?.let { put(url, it) } }
    if (includePhotos) page.photos.forEach { url -> host.storyImage(url)?.let { put(url, it) } }
}

@Composable
private fun CommunityStorySheetContent(story: CommunityStory, painter: Painter, format: Int, page: Int,
    pageCount: Int, dark: Boolean, busy: Boolean, onFormat: (Int) -> Unit, onPage: (Int) -> Unit,
    onTheme: () -> Unit, delivery: @Composable () -> Unit) {
    val formats = if (story.photos.isEmpty()) listOf(0) else listOf(1, 0, 2)
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = maxOf(maxHeight, 620.dp * fontScale)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().height(height).padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
                StoryShareHeading(story.labels, dark, !busy, onTheme)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val width = minOf(maxWidth * .88f, maxHeight * 9f / 16f)
                    CommunityStoryPoster(painter, listOfNotNull(story.author, story.title, story.date, story.note, story.drink).joinToString(", "), Modifier.width(width)
                        .storyFormatSwipe(formats, format, !busy, onFormat))
                }
                StoryFormatDots(formats, format, story.labels, !busy, onFormat)
                if (pageCount > 1) StoryPageControls(page, pageCount, story.labels, !busy, onPage)
                Spacer(Modifier.height(12.dp))
                delivery()
            }
        }
    }
}

@Composable
private fun StoryShareHeading(labels: CommunityStoryLabels, dark: Boolean, enabled: Boolean, onTheme: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(labels.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        CoffeePeekIconButton(onTheme, enabled = enabled, glass = false,
            contentDescription = if (dark) labels.light else labels.dark) {
            Icon(if (dark) CoffeePeekIcons.ThemeLight else CoffeePeekIcons.ThemeDark, null, Modifier.size(22.dp))
        }
    }
}

private fun Modifier.storyFormatSwipe(formats: List<Int>, format: Int, enabled: Boolean, change: (Int) -> Unit): Modifier =
    pointerInput(formats, format, enabled) {
        var distance = 0f
        detectHorizontalDragGestures(onDragStart = { distance = 0f }, onHorizontalDrag = { _, delta -> distance += delta },
            onDragEnd = {
                if (enabled && abs(distance) > size.width * .12f) {
                    val index = formats.indexOf(format) + if (distance < 0) 1 else -1
                    change(formats[index.coerceIn(formats.indices)])
                }
            })
    }

@Composable
private fun StoryFormatDots(formats: List<Int>, selectedFormat: Int, labels: CommunityStoryLabels,
    enabled: Boolean, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        formats.forEach { format ->
            CoffeePeekIconButton({ change(format) }, Modifier.semantics { selected = format == selectedFormat },
                enabled = enabled, glass = false, contentDescription = storyFormatLabel(format, labels)) {
                Box(Modifier.size(8.dp).background(if (format == selectedFormat) CoffeePeekColors.Primary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = .18f), CircleShape))
            }
        }
    }
}

private fun storyFormatLabel(format: Int, labels: CommunityStoryLabels): String = when (format) {
    0 -> labels.card
    1 -> labels.collage
    else -> labels.photo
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
    sender: CommunityStorySender, valid: () -> Boolean, busy: MutableState<Boolean>, retry: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    var timedOut by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        timedOut = false
        if (!ready) {
            delay(12_000)
            timedOut = true
        }
    }
    val deliver = rememberStoryDelivery(story, painter, ready, sender, valid, busy) { message = it }
    if (!ready) Text(if (timedOut) story.labels.failed else story.labels.loading, style = MaterialTheme.typography.bodySmall)
    if (timedOut && !ready) TextButton(retry) { Text(story.labels.retry) }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    StoryDeliveryButtons(story.labels, ready && !busy.value, deliver)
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
    val painter = CommunityStoryPainter(story, CommunityStoryPage(story.note, emptyList()), type, emptyMap(),
        coffeePeekIconPainter(CoffeePeekIcons.StarFilled), coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop), dark, false, "")
    Surface(Modifier.size(390.dp, 760.dp)) {
        CommunityStorySheetContent(story, painter, 1, 0, 1, dark, false, {}, {}, {}) {
            StoryDeliveryButtons(story.labels, true) {}
        }
    }
}

@Preview @Composable private fun StoryShareSheetLightPreview() = StoryShareSheetPreview(false)
@Preview @Composable private fun StoryShareSheetDarkPreview() = StoryShareSheetPreview(true)
