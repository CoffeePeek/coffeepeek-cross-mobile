package com.coffeepeek.feature.community.impl.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.api.*
import com.coffeepeek.feature.community.impl.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import io.github.alexzhirkevich.qrose.ImageFormat
import io.github.alexzhirkevich.qrose.toByteArray
import kotlinx.coroutines.*

@Composable
internal fun CommunityStoryShareSheet(story: CommunityStory, host: CommunityHost, sender: CommunityStorySender,
    initialDark: Boolean, valid: () -> Boolean, dismiss: () -> Unit) {
    var dark by remember(story.key) { mutableStateOf(initialDark) }
    var includePhotos by remember(story.key) { mutableStateOf(story.photos.isNotEmpty()) }
    var background by remember(story.key) { mutableStateOf(false) }
    var attempt by remember(story.key) { mutableIntStateOf(0) }
    var page by remember(story.key, includePhotos, background) { mutableIntStateOf(0) }
    val type = CommunityStoryType(rememberTextMeasurer(cacheSize = 0), MaterialTheme.typography.bodyLarge)
    val pages = communityStoryPages(story, includePhotos, if (background) 1 else 2) { type.measure(it).size.height.toDouble() }
    val selected = pages[page.coerceIn(pages.indices)]
    val painters = key(story.key, page, attempt) { storyPainters(story, selected, host, includePhotos) }
    val star = coffeePeekIconPainter(CoffeePeekIcons.StarFilled)
    val number = if (pages.size == 1) "" else "${page + 1} / ${pages.size}"
    val painter = CommunityStoryPainter(story, selected, type, painters, star, dark, background && includePhotos, number,
        painterResource(Res.drawable.community_story_brand))
    CoffeePeekSwipeDismissModalBottomSheet(dismiss, story.labels.close, expandToMaxHeight = true) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(story.labels.title, style = MaterialTheme.typography.titleLarge)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CommunityStoryPoster(painter, listOfNotNull(story.author, story.title, story.date, selected.note, story.drink).joinToString(", "))
            }
            StoryPageControls(page, pages.size, story.labels) { page = it }
            StoryAppearance(story, dark, includePhotos, background, { dark = it }, { includePhotos = it }, { background = it })
            StoryDeliveryControls(story, painter, selected.photos.all(painters::containsKey), sender, valid) { attempt++ }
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
private fun StoryPageControls(page: Int, count: Int, labels: CommunityStoryLabels, change: (Int) -> Unit) {
    if (count < 2) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        CoffeePeekIconButton({ change(page - 1) }, enabled = page > 0, contentDescription = labels.previous) {
            Icon(CoffeePeekIcons.ChevronLeft, labels.previous)
        }
        Text("${page + 1} / $count")
        CoffeePeekIconButton({ change(page + 1) }, enabled = page + 1 < count, contentDescription = labels.next) {
            Icon(CoffeePeekIcons.ChevronRight, labels.next)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryAppearance(story: CommunityStory, dark: Boolean, photos: Boolean, background: Boolean,
    onDark: (Boolean) -> Unit, onPhotos: (Boolean) -> Unit, onBackground: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CoffeePeekCapsuleSegmentedControl(listOf(false, true), dark,
            { if (it) story.labels.dark else story.labels.light }, onDark)
        if (story.photos.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoffeePeekFilterChip(story.labels.card, !photos, { onPhotos(false); onBackground(false) })
            CoffeePeekFilterChip(story.labels.collage, photos && !background,
                { onPhotos(true); onBackground(false) }, leadingIcon = CoffeePeekIcons.Photo)
            CoffeePeekFilterChip(story.labels.photo, background, { onPhotos(true); onBackground(true) })
        }
    }
}

@Composable
private fun StoryDeliveryControls(story: CommunityStory, painter: Painter, ready: Boolean,
    sender: CommunityStorySender, valid: () -> Boolean, retry: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var timedOut by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        timedOut = false
        if (!ready) { delay(12_000); timedOut = true }
    }
    val scope = rememberCoroutineScope()
    val deliver: (CommunityStoryDestination) -> Unit = { target ->
        if (!busy && ready && valid()) {
            busy = true
            scope.launch {
                try {
                    val bytes = painter.toByteArray(1080, 1920, ImageFormat.PNG)
                    if (valid()) message = when (sender.send(bytes, story.caption, target)) {
                        CommunityStoryDelivery.Success -> story.labels.saved.takeIf { target == CommunityStoryDestination.Save }
                        CommunityStoryDelivery.Cancelled -> null
                        CommunityStoryDelivery.Failure -> story.labels.failed
                    }
                } catch (cancelled: CancellationException) { throw cancelled
                } catch (_: Exception) { message = story.labels.failed
                } finally { busy = false }
            }
        }
    }
    if (!ready) Text(if (timedOut) story.labels.failed else story.labels.loading, style = MaterialTheme.typography.bodySmall)
    if (timedOut && !ready) TextButton({ timedOut = false; retry() }) { Text(story.labels.retry) }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    StoryDeliveryButtons(story.labels, ready && !busy, deliver)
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
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CoffeePeekIconButton(click, enabled = enabled, prominent = true, contentDescription = label) { Icon(icon, null) }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun StoryControlsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val story = CommunityStory("preview", "CoffeePeek", null, "", "LoveCoffee", "", 4.7, null,
        listOf("preview-photo"), "", communityStoryLabels())
    Surface {
        Column(Modifier.width(300.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StoryAppearance(story, dark, true, false, {}, {}, {})
            StoryDeliveryButtons(story.labels, true) {}
        }
    }
}

@Preview @Composable private fun StoryControlsLightPreview() = StoryControlsPreview(false)
@Preview @Composable private fun StoryControlsDarkPreview() = StoryControlsPreview(true)
