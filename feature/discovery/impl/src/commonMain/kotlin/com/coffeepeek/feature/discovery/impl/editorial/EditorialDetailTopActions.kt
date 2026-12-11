package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.icons.PlatformBack
import com.coffeepeek.core.designsystem.modifier.CoffeePeekGlassIcon
import com.coffeepeek.core.designsystem.modifier.CoffeePeekGlassIconButton
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialDetailTopActions(onBack: () -> Unit, onShare: () -> Unit, shareEnabled: Boolean, showShare: Boolean = true) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(CoffeePeekDimens.spacing3),
        horizontalArrangement = Arrangement.SpaceBetween) {
        CoffeePeekGlassIconButton(onBack, stringResource(Res.string.discovery_editorial_back), nativeIcon = CoffeePeekGlassIcon.Back) {
            CoffeePeekIcon(CoffeePeekIcons.PlatformBack, null)
        }
        if (showShare) CoffeePeekGlassIconButton(onShare, stringResource(Res.string.discovery_editorial_share),
            enabled = shareEnabled, nativeIcon = CoffeePeekGlassIcon.Share) { CoffeePeekIcon(CoffeePeekIcons.Share, null) }
    }
}

@Preview @Composable private fun EditorialActionsLightPreview() = CoffeePeekTheme(darkTheme = false) {
    EditorialDetailTopActions({}, {}, true)
}
@Preview @Composable private fun EditorialActionsDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    EditorialDetailTopActions({}, {}, true)
}
