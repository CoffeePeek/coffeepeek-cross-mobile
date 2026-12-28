package com.coffeepeek.feature.homecheckin.impl.ui.compose.component

import androidx.compose.foundation.layout.*
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.feature.homecheckin.impl.resources.Res
import com.coffeepeek.feature.homecheckin.impl.resources.home_check_in_choose_method
import com.coffeepeek.feature.homecheckin.impl.resources.home_check_in_method_action
import com.coffeepeek.feature.homecheckin.impl.resources.home_check_in_method_other
import com.coffeepeek.feature.homecheckin.impl.resources.home_check_in_omit
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekCoffeeIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.homecheckin.impl.ui.data.HomeCheckInBrewMethod

@Composable
internal fun HomeCheckInEditorMethod(
    selected: String?, methods: List<HomeCheckInBrewMethod>, enabled: Boolean,
    error: String?, formatMethod: (String) -> String,
    artwork: @Composable (String, Modifier) -> Unit, onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedMethod = methods.firstOrNull { it.code == selected || selected in it.previousCodes }
    val label = selectedMethod?.name ?: selected?.takeIf { error == null }?.let {
        if (it == "other") stringResource(Res.string.home_check_in_method_other) else formatMethod(it)
    }
    Box {
        HomeCheckInEditorSelect(label ?: stringResource(Res.string.home_check_in_choose_method), null,
            stringResource(Res.string.home_check_in_method_action), enabled, error,
            artwork = { modifier ->
                if (label != null) artwork(label, modifier)
                else CoffeePeekCoffeeIcon(null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }) { expanded = true }
        DropdownMenu(expanded && enabled, { expanded = false }, modifier = Modifier.widthIn(min = 240.dp, max = 320.dp)
            .heightIn(max = 360.dp), shape = RoundedCornerShape(CoffeePeekDimens.radiusMd), containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp) {
            DropdownMenuItem(text = { Text(stringResource(Res.string.home_check_in_omit)) },
                onClick = { expanded = false; onSelect(null) })
            methods.forEach { method ->
                DropdownMenuItem(text = { Text(method.name, style = MaterialTheme.typography.bodyMedium) },
                    onClick = { expanded = false; onSelect(method.code) },
                    leadingIcon = { artwork(method.name, Modifier.size(24.dp)) },
                    trailingIcon = { if (selectedMethod == method) CoffeePeekIcon(CoffeePeekIcons.Check, null, Modifier.size(18.dp)) })
            }
        }
    }
}

@Composable private fun HomeCheckInEditorMethodPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface { HomeCheckInEditorMethod("hario-v60", listOf(HomeCheckInBrewMethod("hario-v60", "Hario V60")),
        true, null, { it }, { _, modifier -> CoffeePeekCoffeeIcon(null, modifier) }, {}) }
}
@Preview @Composable private fun HomeCheckInEditorMethodLightPreview() = HomeCheckInEditorMethodPreview(false)
@Preview @Composable private fun HomeCheckInEditorMethodDarkPreview() = HomeCheckInEditorMethodPreview(true)
