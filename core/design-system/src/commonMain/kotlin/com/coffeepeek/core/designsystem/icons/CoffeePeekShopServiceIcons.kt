package com.coffeepeek.core.designsystem.icons

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Shared shop-service artwork, rendered from the same paths on Android and iOS. */
internal object CoffeePeekShopServiceIcons {
    val TakeawayCup by lazy {
        serviceGlyph("takeaway-cup", "M7 8h10l-1.4 12H8.4L7 8Z M6 5h12l1 3H5l1-3Z M9 5V3h6v2 M8 12h8 M8.7 16h6.6")
    }
    val CoffeeBeanBag by lazy {
        serviceGlyph("coffee-bean-bag", "M7 3h10v3l2 4v11H5V10l2-4V3Z M7 6h10 M7 3l2 3 M17 3l-2 3 M14.3 11.2c1.4 1.3.8 3.8-1 5.2-1.8 1.5-3.8 1.5-4.9.2-1.1-1.3-.5-3.5 1.2-5 1.7-1.4 3.6-1.5 4.7-.4Z M13.7 10.8c.2 1.7-.7 2.5-2 3.2-1.4.8-2 1.8-1.8 3.2")
    }
}

private fun serviceGlyph(name: String, data: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = PathParser().parsePathString(data).toNodes(),
        stroke = SolidColor(Color.Black), strokeLineWidth = 1.65f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    ).build()

@Composable
private fun CoffeePeekShopServiceIconsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Row {
        CoffeePeekIcon(CoffeePeekIcons.TakeawayCup, null, Modifier.size(28.dp))
        CoffeePeekIcon(CoffeePeekIcons.CoffeeBeanBag, null, Modifier.size(28.dp))
    }
}

@Preview @Composable private fun CoffeePeekShopServiceIconsLightPreview() = CoffeePeekShopServiceIconsPreview(false)
@Preview @Composable private fun CoffeePeekShopServiceIconsDarkPreview() = CoffeePeekShopServiceIconsPreview(true)
