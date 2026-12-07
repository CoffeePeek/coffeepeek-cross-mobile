package com.coffeepeek.feature.profile.impl.ui.compose

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.api.EditProfileSlots
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.resources.profile_edit_avatar_description
import com.coffeepeek.feature.profile.impl.resources.profile_edit_change_photo
import com.coffeepeek.feature.profile.impl.resources.profile_loading
import com.coffeepeek.feature.profile.impl.ui.model.EditProfileState
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditProfileAvatarPicker(
    state: EditProfileState,
    slots: EditProfileSlots,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val changePhoto = stringResource(Res.string.profile_edit_change_photo)
    val avatarDescription = stringResource(Res.string.profile_edit_avatar_description)
    val interactions = remember { MutableInteractionSource() }
    // Clip each visual separately so the camera stays outside the avatar's circular mask.
    Box(Modifier.size(104.dp).clickable(
        interactionSource = interactions, indication = null,
        enabled = !loading && !state.isSaving, onClickLabel = changePhoto, onClick = onClick,
    )) {
        Box(
            Modifier.align(Alignment.Center).size(96.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(CoffeePeekColors.Primary, CoffeePeekColors.GoldWarm)))
                .indication(interactions, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            val pending = state.pendingAvatar
            when {
                pending != null -> slots.pickedAvatar(pending, Modifier.fillMaxSize().semantics { contentDescription = avatarDescription })
                !state.avatarUrl.isNullOrBlank() -> slots.image(state.avatarUrl, avatarDescription, Modifier.fillMaxSize())
                else -> Text(
                    state.username.take(2).uppercase().ifEmpty { "?" },
                    style = MaterialTheme.typography.headlineMedium, color = CoffeePeekColors.DarkTextOnPrimary, fontWeight = FontWeight.Bold,
                )
            }
            if (loading) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                CoffeePeekLoader(stringResource(Res.string.profile_loading), size = 20.dp, strokeWidth = 2.dp)
            }
        }
        if (!loading) EditProfileCameraBadge(Modifier.align(Alignment.BottomEnd), interactions)
    }
}

@Composable
private fun EditProfileCameraBadge(modifier: Modifier, interactions: MutableInteractionSource) {
    Box(
        modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .indication(interactions, LocalIndication.current),
        contentAlignment = Alignment.Center,
    ) {
        CoffeePeekIcon(CoffeePeekIcons.Camera, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun EditProfileAvatarPickerPreview(dark: Boolean) {
    CoffeePeekTheme(darkTheme = dark) {
        Box(Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) {
            EditProfileAvatarPicker(
                state = EditProfileState(username = "Андрэй", originalUsername = "Андрэй", isLoading = false),
                slots = EditProfileSlots(image = { _, _, _ -> }, pickedAvatar = { _, _ -> }, photoPicker = { _, _, _, _, _ -> }),
                loading = false, onClick = {},
            )
        }
    }
}

@Preview @Composable private fun EditProfileAvatarPickerLightPreview() = EditProfileAvatarPickerPreview(false)
@Preview @Composable private fun EditProfileAvatarPickerDarkPreview() = EditProfileAvatarPickerPreview(true)
