package com.coffeepeek.feature.shop.impl.ui.compose.component

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.modifier.CoffeePeekGlassIconButton
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_want_to_try_add
import com.coffeepeek.feature.shop.impl.resources.shop_want_to_try_remove
import dev.chrisbanes.haze.HazeState
import org.jetbrains.compose.ui.tooling.preview.Preview

/** One tap plans a visit or drops the plan; the heart beside it is for places already loved. */
@Composable
internal fun ShopWantToTryButton(wanted: Boolean, isLoading: Boolean, onClick: () -> Unit, hazeState: HazeState? = null) {
    CoffeePeekGlassIconButton(onClick, enabled = !isLoading, hazeState = hazeState,
        modifier = Modifier.semantics { selected = wanted },
        contentDescription = stringResource(if (wanted) Res.string.shop_want_to_try_remove else Res.string.shop_want_to_try_add)) {
        CoffeePeekIcon(if (wanted) CoffeePeekIcons.BookmarkFilled else CoffeePeekIcons.Bookmark, contentDescription = null,
            tint = if (wanted && !isLoading) MaterialTheme.colorScheme.primary else LocalContentColor.current)
    }
}

@Composable
private fun ShopWantToTryButtonPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface { Row { listOf(false, true).forEach { ShopWantToTryButton(it, isLoading = false, onClick = {}) } } }
}

@Preview @Composable private fun ShopWantToTryButtonLightPreview() = ShopWantToTryButtonPreview(false)
@Preview @Composable private fun ShopWantToTryButtonDarkPreview() = ShopWantToTryButtonPreview(true)
