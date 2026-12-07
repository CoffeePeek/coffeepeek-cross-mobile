@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.coffeepeek.core.designsystem.icons.coffeePeekMapIconPainter
import com.coffeepeek.core.designsystem.resources.Res
import com.coffeepeek.core.designsystem.resources.coffeepeek_actions
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import platform.UIKit.*

@Composable
internal actual fun CoffeePeekNativeDeferredMenu(
    actions: List<CoffeePeekMenuAction>?, onRequest: () -> Unit, modifier: Modifier, enabled: Boolean,
    content: @Composable (open: () -> Unit) -> Unit,
): Boolean {
    val pending = remember { CoffeePeekDeferredMenuState<UIMenuElement>() }
    val request by rememberUpdatedState(onRequest)
    val latest by rememberUpdatedState(actions)
    val active by rememberUpdatedState(enabled)
    val colors = MaterialTheme.colorScheme
    val description = stringResource(Res.string.coffeepeek_actions)
    val images = actions.orEmpty().map { action ->
        action.mapIcon?.let { coffeePeekNativeImage(coffeePeekMapIconPainter(it)) }
            ?: action.icon?.let { coffeePeekNativeImage(it) }
    }
    val elements = actions?.let { coffeePeekMenuElements(it, images) { if (active) latest.orEmpty() else emptyList() } }
    SideEffect { pending.update(elements) }
    DisposableEffect(pending) { onDispose { pending.close() } }
    Box(modifier) {
        Box(Modifier.clearAndSetSemantics {}) { content {} }
        CoffeePeekNativeGlassView(
            factory = { deferredMenuButton(pending) { request() } }, modifier = Modifier.matchParentSize(),
            update = { button ->
                button.overrideUserInterfaceStyle = coffeePeekUserInterfaceStyle(colors.background)
                button.tintColor = colors.primary.toUIColor()
                button.accessibilityLabel = description
                button.enabled = enabled
            }, onRelease = { pending.close(); it.menu = null },
        )
    }
    return true
}

private fun deferredMenuButton(pending: CoffeePeekDeferredMenuState<UIMenuElement>, request: () -> Unit): UIButton =
    UIButton.buttonWithType(UIButtonTypeCustom).apply {
        showsMenuAsPrimaryAction = true
        backgroundColor = UIColor.clearColor
        menu = UIMenu.menuWithTitle("", null, null, 0uL, listOf(
            UIDeferredMenuElement.elementWithUncachedProvider { complete ->
                pending.request({ complete?.invoke(it) }, request)
            },
        ))
    }
