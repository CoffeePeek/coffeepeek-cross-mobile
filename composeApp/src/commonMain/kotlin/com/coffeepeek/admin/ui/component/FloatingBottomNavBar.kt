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
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coffeepeek.admin.ui.NavMetrics
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.modifier.LocalCoffeePeekGlassHazeState
import com.coffeepeek.core.designsystem.modifier.coffeePeekLiquidGlass
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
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
)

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
    ) {
        val availableSideSpace = (maxWidth - CoffeePeekDimens.glassControlSize * items.size - 16.dp) / 2
        val sideInset = availableSideSpace.coerceIn(0.dp, 18.dp)
        FloatingNavPill(items, Modifier.fillMaxWidth().padding(horizontal = sideInset), hazeState)
    }
}

@Composable
private fun FloatingNavPill(items: List<FloatingNavItem>, modifier: Modifier, hazeState: HazeState?) {
    BoxWithConstraints(modifier.height(NavMetrics.floatingNavBarHeight)
        .coffeePeekLiquidGlass(RoundedCornerShape(50), hazeState, shadowElevation = 10.dp).padding(4.dp)) {
        key(items.map { it.icon }) {
            val selectedIndex = items.indexOfFirst { it.selected && !it.isAction }
            val selection = updateTransition(selectedIndex, label = "navigation-selection")
            val pitch = maxWidth / items.size
            val captions = rememberNavCaptions(items.map { it.title }, pitch)
            if (selectedIndex >= 0) FloatingNavSelection(selection, pitch, items.lastIndex)
            Row(Modifier.fillMaxSize().selectableGroup()) {
                items.forEachIndexed { index, item ->
                    val progress = selection.animateFloat(transitionSpec = { selectionMotion() }, label = item.title) {
                        if (it == index) 1f else 0f
                    }
                    FloatingNavBarItem(item, captions[index], progress, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun Transition.Segment<Int>.selectionMotion() =
    if (initialState < 0 || targetState < 0 || coffeePeekReduceMotion()) snap<Float>()
    else spring<Float>(dampingRatio = 0.82f, stiffness = 420f)

@Composable
private fun FloatingNavSelection(selection: Transition<Int>, pitch: Dp, lastIndex: Int) {
    val position = selection.animateFloat(transitionSpec = { selectionMotion() }, label = "selection-position") {
        it.coerceAtLeast(0).toFloat()
    }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val background = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Box(Modifier.width(pitch).fillMaxHeight().graphicsLayer {
        translationX = pitch.toPx() * position.value.coerceIn(0f, lastIndex.toFloat()) * direction
    }.background(background, RoundedCornerShape(50)))
}

@Composable
private fun FloatingNavBarItem(item: FloatingNavItem, caption: NavCaption, selection: State<Float>, modifier: Modifier) {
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
        .semantics { text = AnnotatedString(item.title) }) {
        FloatingNavBarCaption(item, caption, selection)
    }
}

@Composable
private fun FloatingNavBarCaption(item: FloatingNavItem, caption: NavCaption, selection: State<Float>) {
    val colors = MaterialTheme.colorScheme
    val activeTint = if (colors.surface.luminance() < 0.5f) colors.primary else LightNavActiveYellow
    val icon = coffeePeekIconPainter(item.icon)
    val iconBounds = remember(item.icon) { measureNavIconBounds(item.icon) }
    Canvas(Modifier.fillMaxSize()) {
        val iconSlotHeight = 30.dp.toPx()
        val gap = 2.dp.toPx()
        val contentTop = (size.height - iconSlotHeight - gap - caption.height) / 2f
        val iconCenter = Offset(size.width / 2f, contentTop + iconSlotHeight / 2f)
        val progress = selection.value
        val tint = lerp(colors.onSurfaceVariant, activeTint, progress.coerceIn(0f, 1f))
        val iconSize = (24.dp + 3.dp * progress.coerceIn(0f, 1.08f)).toPx()
        drawNavIcon(icon, item.icon, iconBounds, iconCenter, iconSize, tint)
        val captionTop = contentTop + iconSlotHeight + gap + caption.baseline - caption.layout.firstBaseline
        drawText(caption.layout, tint, Offset((size.width - caption.layout.size.width) / 2f, captionTop))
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
    val availableWidth = (size.width - 6.dp.toPx()).coerceAtLeast(1f)
    // Wide artwork needs a small optical allowance to stay legible in a square slot.
    val opticalSize = if (bounds.width > bounds.height * 1.3f) inkSize * 1.15f else inkSize
    val scale = minOf(opticalSize / maxOf(bounds.width, bounds.height), availableWidth / bounds.width)
    val drawSize = Size(icon.viewportWidth * scale, icon.viewportHeight * scale)
    val origin = center - bounds.center * scale
    translate(origin.x, origin.y) {
        with(painter) { draw(drawSize, colorFilter = ColorFilter.tint(tint)) }
    }
}

private data class NavCaption(val layout: TextLayoutResult, val baseline: Float, val height: Float)

@Composable
private fun rememberNavCaptions(titles: List<String>, pitch: Dp): List<NavCaption> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium)
    val density = Density(LocalDensity.current.density, fontScale = 1f)
    val width = with(density) { (pitch - 4.dp).roundToPx().coerceAtLeast(0) }
    return remember(titles, width, measurer, style, density) {
        val layouts = measurer.measureNavCaptions(titles, style, density, width)
        val baseline = layouts.maxOf { it.firstBaseline }
        val height = baseline + layouts.maxOf { it.size.height - it.firstBaseline }
        layouts.map { NavCaption(it, baseline, height) }
    }
}

/** Fit the longest label once so all tabs use the same type size and baseline. */
private fun TextMeasurer.measureNavCaptions(titles: List<String>, style: TextStyle, density: Density, width: Int): List<TextLayoutResult> {
    val constraints = Constraints(maxWidth = width)
    var fontSize = style.fontSize.value
    while (true) {
        val layouts = titles.map { title ->
            measure(AnnotatedString(title), style.copy(fontSize = fontSize.sp), maxLines = 1,
                softWrap = false, overflow = TextOverflow.Ellipsis, constraints = constraints, density = density)
        }
        if (fontSize <= 8.5f || layouts.none { it.hasVisualOverflow || it.isLineEllipsized(0) }) return layouts
        fontSize -= 0.25f
    }
}

@Composable
private fun FloatingBottomNavBarPreview(dark: Boolean, scale: Float = 1f, width: Dp = 402.dp, initialSelection: Int = 4) =
    CoffeePeekTheme(darkTheme = dark) {
        var selected by remember { mutableIntStateOf(initialSelection) }
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
            Surface {
                FloatingBottomNavBar(listOf(
                    FloatingNavItem("поиск", CoffeePeekIcons.Search, selected == 0, { selected = 0 }),
                    FloatingNavItem("лента", CoffeePeekIcons.Community, selected == 1, { selected = 1 }),
                    FloatingNavItem("добавить", CoffeePeekIcons.Add, false, {}, isAction = true),
                    FloatingNavItem("профиль", CoffeePeekIcons.Profile, selected == 3, { selected = 3 }),
                    FloatingNavItem("настройки", CoffeePeekIcons.Settings, selected == 4, { selected = 4 }),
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
