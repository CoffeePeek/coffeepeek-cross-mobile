package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

const val CoffeePeekCollectionPhotoRatio = 3f / 2f

/** Shared photo treatment for personal/editorial collections. Callers own text, images and actions. */
@Composable
fun CoffeePeekCollectionCard(
    title: String, subtitle: String, modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null, enabled: Boolean = true, aspectRatio: Float? = null,
    prominent: Boolean = false, shape: Shape = RoundedCornerShape(CoffeePeekDimens.radiusLg),
    image: @Composable (Modifier) -> Unit = { CoffeePeekImagePlaceholder(it) },
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val minimumHeight = (if (prominent) 280.dp else 128.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val action = if (onClick == null) Modifier else Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    // List photos keep their frame even with large text; explicit rail and hero sizes retain their caption minimum.
    val frame = if (aspectRatio == null) Modifier.aspectRatio(CoffeePeekCollectionPhotoRatio)
        else Modifier.heightIn(min = minimumHeight).aspectRatio(aspectRatio)
    CoffeePeekPhotoBackdrop(modifier.fillMaxWidth().then(frame)
        .clip(shape).then(action).semantics(mergeDescendants = true) {},
        photo = { image(Modifier.matchParentSize().clearAndSetSemantics {}) },
        overlay = {
            CollectionCardCaption(title, subtitle, prominent, Modifier.matchParentSize())
            overlay()
        })
}

@Composable
private fun CollectionCardCaption(title: String, subtitle: String, prominent: Boolean, modifier: Modifier) {
    Box(modifier.background(Brush.verticalGradient(
        0f to Color.Black.copy(alpha = .16f), .3f to Color.Transparent,
        .6f to Color.Black.copy(alpha = .3f), 1f to Color.Black.copy(alpha = .88f),
    ))) {
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
            .padding(if (prominent) CoffeePeekDimens.spacing5 else CoffeePeekDimens.spacing3),
            verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
            Text(title, Modifier.semantics { if (prominent) heading() },
                style = if (prominent) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                color = Color.White, maxLines = if (prominent) 3 else 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = if (prominent) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = .9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CollectionCardPreview(dark: Boolean, large: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, if (large) 2f else 1f)) {
        Column(Modifier.width(360.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CoffeePeekCollectionCard("Coffee weekend", "Minsk · Coffee shops: 4", onClick = {})
            CoffeePeekCollectionCard("Coffee weekend", "Minsk · Coffee shops: 4", prominent = true, aspectRatio = 1.5f,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
        }
    }
}
@Preview @Composable private fun CoffeePeekCollectionCardLightPreview() = CollectionCardPreview(false)
@Preview @Composable private fun CoffeePeekCollectionCardDarkPreview() = CollectionCardPreview(true)
@Preview @Composable private fun CoffeePeekCollectionCardLargeLightPreview() = CollectionCardPreview(false, true)
@Preview @Composable private fun CoffeePeekCollectionCardLargeDarkPreview() = CollectionCardPreview(true, true)
