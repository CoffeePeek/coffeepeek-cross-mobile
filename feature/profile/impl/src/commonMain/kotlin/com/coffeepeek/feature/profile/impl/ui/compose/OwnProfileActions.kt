package com.coffeepeek.feature.profile.impl.ui.compose

import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.resources.profile_actions
import com.coffeepeek.feature.profile.impl.resources.profile_menu_blocked_authors
import com.coffeepeek.feature.profile.impl.resources.profile_menu_logout
import com.coffeepeek.feature.profile.impl.resources.profile_menu_shop_changes
import com.coffeepeek.feature.profile.impl.resources.profile_menu_submitted_roasters
import com.coffeepeek.feature.profile.impl.resources.profile_menu_submitted_shops
import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.component.CoffeePeekIconButton as IconButton
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.component.CoffeePeekActionMenu
import com.coffeepeek.core.designsystem.component.CoffeePeekMenuAction
import com.coffeepeek.core.designsystem.component.CoffeePeekMenuIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.api.ProfileContribution
import com.coffeepeek.feature.profile.impl.resources.*

@Composable
internal fun OwnProfileActions(
    onEditProfile: () -> Unit, onContributions: (ProfileContribution) -> Unit,
    onBlockedAuthors: () -> Unit, onLogout: () -> Unit, onLoyalty: (() -> Unit)? = null,
) {
    val actions = buildList {
        add(CoffeePeekMenuAction(stringResource(Res.string.profile_edit), CoffeePeekIcons.Edit,
            onClick = onEditProfile))
        if (onLoyalty != null) {
            add(CoffeePeekMenuAction(stringResource(Res.string.profile_menu_loyalty_wallet), CoffeePeekIcons.Star,
                onClick = onLoyalty))
        }
        add(CoffeePeekMenuAction(stringResource(Res.string.profile_menu_shop_changes), CoffeePeekIcons.NoteEdit,
            nativeIcon = CoffeePeekMenuIcon.NoteEdit, onClick = { onContributions(ProfileContribution.Changes) }))
        add(CoffeePeekMenuAction(stringResource(Res.string.profile_menu_submitted_shops), CoffeePeekIcons.Add,
            nativeIcon = CoffeePeekMenuIcon.Add, onClick = { onContributions(ProfileContribution.Shops) }))
        add(CoffeePeekMenuAction(stringResource(Res.string.profile_menu_submitted_roasters), CoffeePeekIcons.CoffeeBean,
            nativeIcon = CoffeePeekMenuIcon.CoffeeBean, onClick = { onContributions(ProfileContribution.Roasters) }))
        add(CoffeePeekMenuAction(stringResource(Res.string.profile_menu_blocked_authors), CoffeePeekIcons.VisibilityOff,
            nativeIcon = CoffeePeekMenuIcon.Hide, onClick = onBlockedAuthors))
        add(CoffeePeekMenuAction(stringResource(Res.string.profile_menu_logout), CoffeePeekIcons.Logout,
            destructive = true, nativeIcon = CoffeePeekMenuIcon.Logout, onClick = onLogout))
    }
    CoffeePeekActionMenu(actions) { open ->
        IconButton(onClick = open) {
            CoffeePeekIcon(CoffeePeekIcons.MoreHorizontal, stringResource(Res.string.profile_actions))
        }
    }
}

@Composable
private fun OwnProfileActionsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    OwnProfileActions({}, {}, {}, {})
}

@Preview @Composable private fun OwnProfileActionsLightPreview() = OwnProfileActionsPreview(false)
@Preview @Composable private fun OwnProfileActionsDarkPreview() = OwnProfileActionsPreview(true)
