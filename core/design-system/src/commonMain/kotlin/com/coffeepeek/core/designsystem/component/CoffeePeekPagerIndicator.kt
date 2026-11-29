package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import org.jetbrains.compose.ui.tooling.preview.Preview


@Composable
fun CoffeePeekPagerIndicator(pager: PagerState, labels: List<String>, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val slideCount = labels.size
    require(slideCount > 0)
    Row(modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        repeat(slideCount) { index ->
            val selected = index == pager.currentPage % slideCount
            val label = labels[index]
            Box(
                Modifier.size(width = CoffeePeekDimens.spacing6, height = CoffeePeekDimens.minimumTouchTarget)
                    .clip(CircleShape)
                    .selectable(selected = selected, enabled = enabled, role = Role.Tab) {
                        scope.launch { pager.animateScrollToPage(coffeePeekNearestIndicatorPage(pager.currentPage, index, slideCount, pager.pageCount)) }
                    }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                CoffeePeekPagerDot(pager, index, slideCount)
            }
        }
    }
}

@Composable
private fun CoffeePeekPagerDot(pager: PagerState, index: Int, slideCount: Int) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(CoffeePeekDimens.spacing5, CoffeePeekDimens.spacing2).drawBehind {
        val currentPage = pager.currentPage
        val delta = coffeePeekNearestIndicatorPage(currentPage, index, slideCount, pager.pageCount) - currentPage
        val emphasis = (1f - abs(delta - pager.currentPageOffsetFraction)).coerceIn(0f, 1f)
        val width = lerp(CoffeePeekDimens.spacing2.toPx(), size.width, emphasis)
        drawRoundRect(
            color = lerp(colors.outlineVariant, colors.primary, emphasis),
            topLeft = Offset((size.width - width) / 2f, 0f),
            size = Size(width, size.height),
            cornerRadius = CornerRadius(size.height / 2f),
        )
    })
}

internal fun coffeePeekNearestIndicatorPage(currentPage: Int, index: Int, slideCount: Int, pageCount: Int): Int {
    require(slideCount > 0 && pageCount >= slideCount && currentPage in 0 until pageCount && index in 0 until slideCount)
    val forward = (index - currentPage % slideCount + slideCount) % slideCount
    val nearest = currentPage.toLong() + if (forward <= slideCount / 2) forward else forward - slideCount
    return when {
        nearest < 0 -> nearest + slideCount
        nearest >= pageCount -> nearest - slideCount
        else -> nearest
    }.toInt()
}

@Composable
private fun CoffeePeekPagerIndicatorPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CoffeePeekPagerIndicator(rememberPagerState(initialPage = 1) { 4 }, List(4) { "Page ${it + 1} of 4" })
}

@Preview @Composable private fun CoffeePeekPagerIndicatorLightPreview() = CoffeePeekPagerIndicatorPreview(false)
@Preview @Composable private fun CoffeePeekPagerIndicatorDarkPreview() = CoffeePeekPagerIndicatorPreview(true)
