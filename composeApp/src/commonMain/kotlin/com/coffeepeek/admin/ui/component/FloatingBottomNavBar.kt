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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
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
import androidx.compose.ui.util.lerp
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
            if (selectedIndex >= 0) FloatingNavSelection(selection, pitch, items.lastIndex)
            Row(Modifier.fillMaxSize().selectableGroup()) {
                items.forEachIndexed { index, item ->
                    val progress = selection.animateFloat(transitionSpec = { selectionMotion() }, label = item.title) {
                        if (it == index) 1f else 0f
                    }
                    FloatingNavBarItem(item, progress, Modifier.weight(1f).fillMaxHeight())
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
        .semantics { text = AnnotatedString(item.title) }) {
        FloatingNavBarCaption(item, selection)
    }
}

@Composable
private fun FloatingNavBarCaption(item: FloatingNavItem, selection: State<Float>) {
    val colors = MaterialTheme.colorScheme
    val activeTint = if (colors.surface.luminance() < 0.5f) colors.primary else LightNavActiveYellow
    val icon = coffeePeekIconPainter(item.icon)
    val iconMetrics = remember(item.icon) { measureIconVerticalMetrics(item.icon) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val (inactive, active) = rememberNavCaptions(item.title, constraints.maxWidth)
        Canvas(Modifier.fillMaxSize()) {
            val springProgress = selection.value.coerceIn(0f, 1.08f)
            val progress = selection.value.coerceIn(0f, 1f)
            val iconSlotHeight = 32.dp.toPx()
            val baseIconSize = lerp(28.dp.toPx(), 31.dp.toPx(), springProgress)
            val drawSize = (baseIconSize * iconMetrics.opticalScale).coerceAtMost((size.width - 6.dp.toPx()).coerceAtLeast(baseIconSize))
            val gap = 1.5.dp.toPx()
            val captionSlotHeight = maxOf(12.dp.toPx(), active.size.height.toFloat())
            val contentTop = (size.height - iconSlotHeight - gap - captionSlotHeight) / 2f
            val iconCenterY = contentTop + iconSlotHeight / 2f
            val tint = lerp(colors.onSurfaceVariant, activeTint, progress)
            translate(
                left = (size.width - drawSize) / 2f,
                top = iconCenterY - drawSize / 2f + drawSize * iconMetrics.verticalCenterOffset,
            ) {
                with(icon) { draw(Size(drawSize, drawSize), colorFilter = ColorFilter.tint(tint)) }
            }
            val labelCenter = Offset(size.width / 2f, contentTop + iconSlotHeight + gap + captionSlotHeight / 2f)
            drawNavCaption(inactive, active, labelCenter, tint, progress, springProgress)
        }
    }
}

private val LightNavActiveYellow = Color(0xFFB88200)

private data class IconVerticalMetrics(val opticalScale: Float, val verticalCenterOffset: Float)

/** Normalize short wide icons (e.g. person.2) so every nav icon shares the same visual height and baseline. */
private fun measureIconVerticalMetrics(icon: ImageVector): IconVerticalMetrics {
    val bounds = NavIconVerticalBounds()
    bounds.visit(icon.root)
    val minY = bounds.minY
    val maxY = bounds.maxY
    if (!minY.isFinite() || !maxY.isFinite() || maxY <= minY || icon.viewportHeight <= 0f) {
        return IconVerticalMetrics(opticalScale = 1f, verticalCenterOffset = 0f)
    }
    val inkHeight = maxY - minY
    val targetInkHeight = icon.viewportHeight * 0.8125f
    val opticalScale = (targetInkHeight / inkHeight).coerceIn(1f, 1.38f)
    val inkCenterY = (minY + maxY) / 2f
    val verticalCenterOffset = (icon.viewportHeight / 2f - inkCenterY) / icon.viewportHeight
    return IconVerticalMetrics(opticalScale = opticalScale, verticalCenterOffset = verticalCenterOffset)
}

private class NavIconVerticalBounds {
    var minY = Float.POSITIVE_INFINITY
        private set
    var maxY = Float.NEGATIVE_INFINITY
        private set

    private fun include(y: Float, pad: Float) {
        if (y - pad < minY) minY = y - pad
        if (y + pad > maxY) maxY = y + pad
    }

    fun visit(group: VectorGroup) {
        for (node in group) {
            when (node) {
                is VectorGroup -> visit(node)
                is VectorPath -> visit(node)
            }
        }
    }

    private fun visit(path: VectorPath) {
        val pad = if (path.stroke != null) path.strokeLineWidth / 2f else 0f
        var currentY = 0f
        var startY = 0f
        for (command in path.pathData) {
            if (command == PathNode.Close) {
                currentY = startY
                continue
            }
            includeControlPoints(command, currentY, pad)
            currentY = command.endY(currentY) ?: continue
            if (command is PathNode.MoveTo || command is PathNode.RelativeMoveTo) startY = currentY
            include(currentY, pad)
        }
    }

    private fun includeControlPoints(command: PathNode, originY: Float, pad: Float) {
        when (command) {
            is PathNode.CurveTo -> {
                include(command.y1, pad)
                include(command.y2, pad)
            }
            is PathNode.RelativeCurveTo -> {
                include(originY + command.dy1, pad)
                include(originY + command.dy2, pad)
            }
            is PathNode.ReflectiveCurveTo -> include(command.y1, pad)
            is PathNode.RelativeReflectiveCurveTo -> include(originY + command.dy1, pad)
            is PathNode.QuadTo -> include(command.y1, pad)
            is PathNode.RelativeQuadTo -> include(originY + command.dy1, pad)
            else -> Unit
        }
    }

    private fun PathNode.endY(originY: Float): Float? = when (this) {
        is PathNode.MoveTo -> y
        is PathNode.RelativeMoveTo -> originY + dy
        is PathNode.LineTo -> y
        is PathNode.RelativeLineTo -> originY + dy
        is PathNode.VerticalTo -> y
        is PathNode.RelativeVerticalTo -> originY + dy
        is PathNode.CurveTo -> y3
        is PathNode.RelativeCurveTo -> originY + dy3
        is PathNode.ReflectiveCurveTo -> y2
        is PathNode.RelativeReflectiveCurveTo -> originY + dy2
        is PathNode.QuadTo -> y2
        is PathNode.RelativeQuadTo -> originY + dy2
        is PathNode.ReflectiveQuadTo -> y
        is PathNode.RelativeReflectiveQuadTo -> originY + dy
        is PathNode.ArcTo -> arcStartY
        is PathNode.RelativeArcTo -> originY + arcStartDy
        else -> null
    }
}

@Composable
private fun rememberNavCaptions(title: String, width: Int): Pair<TextLayoutResult, TextLayoutResult> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)
    val density = LocalDensity.current.density
    return remember(title, width, measurer, style, density) {
        val compactDensity = Density(density, fontScale = 1f)
        val activeInset = with(compactDensity) { 2.dp.roundToPx() * 2 }
        val active = measurer.measureNavCaption(title, style.copy(fontWeight = FontWeight.SemiBold),
            compactDensity, (width - activeInset).coerceAtLeast(0))
        val inactiveFontSize = (active.layoutInput.style.fontSize.value - 0.5f).coerceAtLeast(8.5f).sp
        val inactive = measurer.measure(AnnotatedString(title),
            style.copy(fontWeight = FontWeight.Medium, fontSize = inactiveFontSize),
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = (width - activeInset).coerceAtLeast(0)), density = compactDensity)
        inactive to active
    }
}

/** Fit the stable slot endpoints once. Animation scales the cached glyphs instead of fitting every frame. */
private fun TextMeasurer.measureNavCaption(title: String, style: TextStyle, density: Density, width: Int): TextLayoutResult {
    val text = AnnotatedString(title)
    val constraints = Constraints(maxWidth = width)
    var fontSize = style.fontSize.value
    while (fontSize > 8.5f) {
        val layout = measure(text, style.copy(fontSize = fontSize.sp), maxLines = 1,
            softWrap = false, constraints = constraints, density = density)
        if (!layout.hasVisualOverflow) return layout
        fontSize -= 0.25f
    }
    return measure(text, style.copy(fontSize = 8.5.sp), maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis, constraints = constraints, density = density)
}

private fun DrawScope.drawNavCaption(
    inactive: TextLayoutResult, active: TextLayoutResult, center: Offset, color: Color, progress: Float, springProgress: Float,
) {
    val fontSize = lerp(inactive.layoutInput.style.fontSize.value, active.layoutInput.style.fontSize.value, springProgress)
    if (progress < 1f) drawScaledNavCaption(inactive, center, color, fontSize, 1f - progress)
    if (progress > 0f) drawScaledNavCaption(active, center, color, fontSize, progress)
}

private fun DrawScope.drawScaledNavCaption(
    layout: TextLayoutResult, center: Offset, color: Color, fontSize: Float, alpha: Float,
) {
    val textScale = fontSize / layout.layoutInput.style.fontSize.value
    val topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f)
    scale(textScale, textScale, pivot = center) { drawText(layout, color, topLeft, alpha = alpha) }
}

@Composable
private fun FloatingBottomNavBarPreview(dark: Boolean, scale: Float = 1f, width: Dp = 402.dp) =
    CoffeePeekTheme(darkTheme = dark) {
        var selected by remember { mutableIntStateOf(0) }
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
            Surface {
                FloatingBottomNavBar(listOf(
                    FloatingNavItem("Поиск", CoffeePeekIcons.Search, selected == 0, { selected = 0 }),
                    FloatingNavItem("Лента", CoffeePeekIcons.Community, selected == 1, { selected = 1 }),
                    FloatingNavItem("Добавить", CoffeePeekIcons.Add, false, {}, isAction = true),
                    FloatingNavItem("Профиль", CoffeePeekIcons.Profile, selected == 3, { selected = 3 }),
                    FloatingNavItem("Настройки", CoffeePeekIcons.Settings, selected == 4, { selected = 4 }),
                ), Modifier.width(width))
            }
        }
    }

@Preview @Composable private fun FloatingBottomNavBarLightPreview() = FloatingBottomNavBarPreview(false)
@Preview @Composable private fun FloatingBottomNavBarDarkPreview() = FloatingBottomNavBarPreview(true)

@Preview @Composable private fun FloatingBottomNavBarLargeLightPreview() = FloatingBottomNavBarPreview(false, 2f, 320.dp)
@Preview @Composable private fun FloatingBottomNavBarLargeDarkPreview() = FloatingBottomNavBarPreview(true, 2f, 320.dp)
