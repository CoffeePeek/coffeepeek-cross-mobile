package com.coffeepeek.feature.homecheckin.impl.ui.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekCard
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekIconBadge
import com.coffeepeek.core.designsystem.component.CoffeePeekIconBadgePalette
import com.coffeepeek.core.designsystem.component.CoffeePeekScrollableColumn
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekSecondaryAccent
import com.coffeepeek.feature.homecheckin.api.CheckInCreateActions
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShop
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShops
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShopsOrigin
import com.coffeepeek.feature.homecheckin.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Three explained choices; the coffee shops the person probably means are one tap away. */
@Composable
internal fun CheckInCreatePickerContent(shops: CheckInCreateShops, actions: CheckInCreateActions, modifier: Modifier = Modifier) {
    CoffeePeekScrollableColumn(
        modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4).padding(bottom = CoffeePeekDimens.spacing6),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
    ) {
        Text(stringResource(Res.string.home_check_in_create_what), Modifier.padding(bottom = CoffeePeekDimens.spacing1).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        CheckInCreateShopCard(shops, actions)
        CheckInCreateOption(stringResource(Res.string.home_check_in_create_home),
            stringResource(Res.string.home_check_in_create_home_hint), CoffeePeekIcons.Home, actions.onHome)
        CheckInCreateOption(stringResource(Res.string.home_check_in_create_shelf_title),
            stringResource(Res.string.home_check_in_create_shelf_body), CoffeePeekIcons.Camera, actions.onShelfBag)
    }
}

@Composable
private fun CheckInCreateShopCard(shops: CheckInCreateShops, actions: CheckInCreateActions) {
    val hint = when {
        shops.items.isEmpty() -> Res.string.home_check_in_create_shop_hint
        shops.origin == CheckInCreateShopsOrigin.Recent -> Res.string.home_check_in_create_shop_recent
        else -> Res.string.home_check_in_create_shop_nearby
    }
    CoffeePeekCard(elevation = 0.dp, border = menuBorder(), contentPadding = PaddingValues(0.dp)) {
        CheckInCreateTitle(stringResource(Res.string.home_check_in_create_shop), stringResource(hint), CoffeePeekIcons.Location,
            Modifier.clickable(role = Role.Button, onClick = actions.onOtherShop).padding(CoffeePeekDimens.spacing3))
        shops.items.forEach { shop -> CheckInCreateShopRow(shop.title, shop.distance) { actions.onSelectShop(shop.id) } }
        CheckInCreateShopRow(
            stringResource(if (shops.items.isEmpty()) Res.string.home_check_in_create_shop_choose else Res.string.home_check_in_create_shop_other),
            icon = CoffeePeekIcons.Search, onClick = actions.onOtherShop)
    }
}

@Composable
private fun CheckInCreateShopRow(title: String, distance: String? = null, icon: ImageVector? = null, onClick: () -> Unit) {
    val color = if (icon == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.coffeePeekSecondaryAccent
    HorizontalDivider(Modifier.padding(horizontal = CoffeePeekDimens.spacing3), color = MaterialTheme.colorScheme.outline)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp)
        .padding(horizontal = CoffeePeekDimens.spacing3, vertical = CoffeePeekDimens.spacing2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        if (icon != null) CoffeePeekIcon(icon, null, Modifier.size(18.dp), tint = color)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = color,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (distance != null) Text(distance, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        CoffeePeekIcon(CoffeePeekIcons.ChevronRight, null, Modifier.size(14.dp),
            tint = if (icon == null) MaterialTheme.colorScheme.onSurfaceVariant else color)
    }
}

@Composable
private fun CheckInCreateOption(title: String, description: String, icon: ImageVector, onClick: () -> Unit) {
    CoffeePeekCard(onClick = onClick, elevation = 0.dp, border = menuBorder(),
        contentPadding = PaddingValues(CoffeePeekDimens.spacing3)) { CheckInCreateTitle(title, description, icon) }
}

@Composable
private fun CheckInCreateTitle(title: String, description: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        CoffeePeekIconBadge(icon, CoffeePeekIconBadgePalette.Gold)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun menuBorder() = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

@Composable
private fun CheckInCreatePickerPreview(dark: Boolean, shops: CheckInCreateShops) = CoffeePeekTheme(darkTheme = dark) {
    CheckInCreatePickerContent(shops, CheckInCreateActions({}, {}, {}, {}))
}

private val previewShops = CheckInCreateShops(items = listOf(
    CheckInCreateShop("first", "The Coffee Room", "590 m"), CheckInCreateShop("second", "CoffeePeek Specialty")))

@Preview @Composable private fun CheckInCreatePickerLightPreview() = CheckInCreatePickerPreview(false, previewShops)
@Preview @Composable private fun CheckInCreatePickerDarkPreview() = CheckInCreatePickerPreview(true, previewShops)
@Preview @Composable private fun CheckInCreatePickerEmptyLightPreview() = CheckInCreatePickerPreview(false, CheckInCreateShops())
@Preview @Composable private fun CheckInCreatePickerEmptyDarkPreview() = CheckInCreatePickerPreview(true, CheckInCreateShops())
