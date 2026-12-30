package com.coffeepeek.admin.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import com.coffeepeek.core.designsystem.component.coffeePeekIconPainter
import com.coffeepeek.core.designsystem.component.CoffeePeekAvatar
import com.coffeepeek.core.designsystem.component.CoffeePeekImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.coffeepeek.admin.ui.NavMetrics
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.modifier.LocalCoffeePeekGlassHazeState
import com.coffeepeek.core.designsystem.modifier.coffeePeekLiquidGlass
import com.coffeepeek.core.designsystem.theme.coffeePeekReduceMotion
import com.coffeepeek.core.designsystem.theme.reducedMotionDuration
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import dev.chrisbanes.haze.HazeState
import org.jetbrains.compose.ui.tooling.preview.Preview

val LocalFloatingNavClearance = compositionLocalOf { 0.dp }

@Composable
fun ProvideFloatingNavClearance(clearance: Dp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFloatingNavClearance provides clearance, content = content)
}

data class FloatingNavItem(
    val title: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
    val isAction: Boolean = false,
    val modifier: Modifier = Modifier,
    val avatar: FloatingNavAvatar? = null,
)

data class FloatingNavAvatar(val name: String, val url: String?)

/** Compact glass navigation on Android; iOS uses its native UITabBarController. */
@Composable
fun FloatingBottomNavBar(
    items: List<FloatingNavItem>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalCoffeePeekGlassHazeState.current,
) {
    if (items.isEmpty()) return
    val systemBars = WindowInsets.navigationBars
    val bottomGap = NavMetrics.floatingNavBottomGap(systemBars.asPaddingValues().calculateBottomPadding())
    BoxWithConstraints(
        modifier.fillMaxWidth()
            .windowInsetsPadding(systemBars.only(WindowInsetsSides.Horizontal))
            .padding(bottom = bottomGap)
            .consumeWindowInsets(systemBars),
        contentAlignment = Alignment.Center,
    ) {
        val tabs = items.filterNot { it.isAction }
        val action = items.firstOrNull { it.isAction }
        val actionWidth = if (action == null) 0.dp else NavMetrics.floatingNavBarHeight + NavBarActionGap
        val naturalTabsWidth = if (tabs.isEmpty()) 0.dp else NavMetrics.floatingNavMaxTabPitch * tabs.size + NavPillInset * 2
        val availableWidth = (maxWidth - NavHorizontalMargin * 2).coerceAtLeast(minOf(maxWidth, 280.dp))
        val barWidth = minOf(availableWidth, naturalTabsWidth + actionWidth)
        Row(Modifier.width(barWidth), horizontalArrangement = Arrangement.spacedBy(NavBarActionGap)) {
            if (tabs.isNotEmpty()) FloatingNavPill(tabs, Modifier.weight(1f), hazeState)
            action?.let { FloatingNavAction(it, hazeState) }
        }
    }
}

private val NavHorizontalMargin = 16.dp
private val NavBarActionGap = 8.dp
private val NavPillInset = 6.dp

@Composable
private fun FloatingNavPill(items: List<FloatingNavItem>, modifier: Modifier, hazeState: HazeState?) {
    BoxWithConstraints(modifier.height(NavMetrics.floatingNavBarHeight)
        .coffeePeekLiquidGlass(RoundedCornerShape(50), hazeState, shadowElevation = 10.dp)
        .padding(NavPillInset)) {
        key(items.map { it.icon }) {
            val selectedIndex = items.indexOfFirst { it.selected }
            val selection = updateTransition(selectedIndex, label = "navigation-selection")
            val pitch = maxWidth / items.size
            if (selectedIndex >= 0) FloatingNavSelection(selection, pitch, items.lastIndex, Modifier.align(Alignment.CenterStart))
            Row(Modifier.fillMaxSize().selectableGroup()) {
                items.forEachIndexed { index, item ->
                    val progress = selection.animateFloat(transitionSpec = { selectionMotion() }, label = item.title) {
                        if (it == index) 1f else 0f
                    }
                    FloatingNavBarItem(item, progress, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FloatingNavAction(item: FloatingNavItem, hazeState: HazeState?) {
    Box(Modifier.size(NavMetrics.floatingNavBarHeight)
        .coffeePeekLiquidGlass(RoundedCornerShape(50), hazeState, shadowElevation = 10.dp)) {
        FloatingNavBarItem(item, rememberUpdatedState(0f), Modifier.fillMaxSize())
    }
}

@Composable
private fun Transition.Segment<Int>.selectionMotion() =
    if (initialState < 0 || targetState < 0 || coffeePeekReduceMotion()) snap<Float>()
    else spring<Float>(dampingRatio = 0.82f, stiffness = 420f)

@Composable
private fun FloatingNavSelection(selection: Transition<Int>, pitch: Dp, lastIndex: Int, modifier: Modifier) {
    val position = selection.animateFloat(transitionSpec = { selectionMotion() }, label = "selection-position") {
        it.coerceAtLeast(0).toFloat()
    }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val background = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(modifier.width(pitch).fillMaxHeight().graphicsLayer {
        translationX = pitch.toPx() * position.value.coerceIn(0f, lastIndex.toFloat()) * direction
    }.background(background, RoundedCornerShape(50)))
}

@Composable
private fun FloatingNavBarItem(item: FloatingNavItem, selection: State<Float>, modifier: Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val colors = MaterialTheme.colorScheme
    val highlight by animateColorAsState(if (pressed) colors.onSurface.copy(alpha = 0.12f) else Color.Transparent,
        tween(reducedMotionDuration(160)), label = "glass-tab-press")
    // No large-content magnifier on long press (#70): a hold must not grow the tab.
    Box(modifier.then(item.modifier).fillMaxSize()
        .background(highlight, RoundedCornerShape(50))
        .then(if (item.isAction) Modifier.clickable(interactions, indication = null,
            role = Role.Button, onClick = item.onClick)
            else Modifier.selectable(item.selected, interactions, indication = null,
                role = Role.Tab, onClick = item.onClick))
        .semantics { contentDescription = item.title }, contentAlignment = Alignment.Center) {
        val avatar = item.avatar
        if (avatar != null) FloatingProfileAvatar(avatar)
        else FloatingNavBarIcon(item, selection)
    }
}

@Composable
private fun FloatingProfileAvatar(avatar: FloatingNavAvatar) {
    // The tab's accessible label describes the destination; the initial is decorative.
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        CoffeePeekAvatar(avatar.name, Modifier.size(28.dp).clearAndSetSemantics {}) { modifier ->
            avatar.url?.takeIf(String::isNotBlank)?.let { url ->
                CoffeePeekImage(data = url, modifier = modifier, placeholderContent = { fallback ->
                    CoffeePeekAvatar(avatar.name, fallback)
                })
            }
        }
    }
}

@Composable
private fun FloatingNavBarIcon(item: FloatingNavItem, selection: State<Float>) {
    val colors = MaterialTheme.colorScheme
    val activeTint = if (colors.surface.luminance() < 0.5f) colors.primary else LightNavActiveYellow
    val icon = coffeePeekIconPainter(item.icon)
    val iconBounds = remember(item.icon) { measureNavIconBounds(item.icon) }
    Canvas(Modifier.fillMaxSize()) {
        val progress = selection.value.coerceIn(0f, 1f)
        val tint = lerp(colors.onSurfaceVariant, activeTint, progress)
        val targetInk = if (item.isAction) 20.5.dp.toPx() else 21.dp.toPx()
        drawNavIcon(icon, item.icon, iconBounds, center, targetInk, tint)
    }
}

private val LightNavActiveYellow = Color(0xFFB88200)

/** Use the rendered outlines, including arcs and strokes, for centering and fitting. */
private fun measureNavIconBounds(icon: ImageVector): Rect =
    icon.root.navInkBounds()?.takeIf { it.width > 0f && it.height > 0f }
        ?: Rect(0f, 0f, icon.viewportWidth, icon.viewportHeight)

private fun VectorGroup.navInkBounds(): Rect? {
    var bounds: Rect? = null
    for (node in this) {
        val next = when (node) {
            is VectorGroup -> node.navInkBounds()
            is VectorPath -> node.pathData.toPath().getBounds().inflate(if (node.stroke != null) node.strokeLineWidth / 2f else 0f)
        } ?: continue
        bounds = bounds?.let {
            Rect(minOf(it.left, next.left), minOf(it.top, next.top), maxOf(it.right, next.right), maxOf(it.bottom, next.bottom))
        } ?: next
    }
    return bounds
}

private fun DrawScope.drawNavIcon(painter: Painter, icon: ImageVector, bounds: Rect, center: Offset, inkSize: Float, tint: Color) {
    val availableWidth = (size.width - 8.dp.toPx()).coerceAtLeast(1f)
    val opticalInk = if (bounds.width > bounds.height * 1.25f) inkSize * 1.08f else inkSize
    val scale = minOf(opticalInk / maxOf(bounds.width, bounds.height), availableWidth / bounds.width)
    val drawSize = Size(icon.viewportWidth * scale, icon.viewportHeight * scale)
    val origin = center - bounds.center * scale
    translate(origin.x, origin.y) {
        with(painter) { draw(drawSize, colorFilter = ColorFilter.tint(tint)) }
    }
}

@Composable
private fun FloatingBottomNavBarPreview(dark: Boolean, scale: Float = 1f, width: Dp = 402.dp, initialSelection: Int = 2) =
    CoffeePeekTheme(darkTheme = dark) {
        var selected by remember { mutableIntStateOf(initialSelection) }
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
            Surface {
                FloatingBottomNavBar(listOf(
                    FloatingNavItem("лента", CoffeePeekIcons.Community, selected == 0, { selected = 0 }),
                    FloatingNavItem("сообщения", CoffeePeekIcons.Send, selected == 1, { selected = 1 }),
                    FloatingNavItem("главная", CoffeePeekIcons.Home, selected == 2, { selected = 2 }),
                    FloatingNavItem("профиль", CoffeePeekIcons.Profile, selected == 3, { selected = 3 },
                        avatar = FloatingNavAvatar("Анна", null)),
                    FloatingNavItem("настройки", CoffeePeekIcons.Settings, selected == 4, { selected = 4 }),
                    FloatingNavItem("добавить", CoffeePeekIcons.Add, false, {}, isAction = true),
                ), Modifier.width(width))
            }
        }
    }

@Preview @Composable private fun FloatingBottomNavBarLightPreview() = FloatingBottomNavBarPreview(false)
@Preview @Composable private fun FloatingBottomNavBarDarkPreview() = FloatingBottomNavBarPreview(true)
@Preview @Composable private fun FloatingBottomNavBarFeedLightPreview() = FloatingBottomNavBarPreview(false, initialSelection = 1)
@Preview @Composable private fun FloatingBottomNavBarFeedDarkPreview() = FloatingBottomNavBarPreview(true, initialSelection = 1)

@Preview @Composable private fun FloatingBottomNavBarLargeLightPreview() = FloatingBottomNavBarPreview(false, 2f, 320.dp, 0)
@Preview @Composable private fun FloatingBottomNavBarLargeDarkPreview() = FloatingBottomNavBarPreview(true, 2f, 320.dp, 0)
