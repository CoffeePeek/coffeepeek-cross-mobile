package com.coffeepeek.feature.profile.impl.ui.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekSelectField
import com.coffeepeek.core.designsystem.component.CoffeePeekSelectOption
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton
import com.coffeepeek.core.designsystem.component.rememberCoffeePeekSyncedText
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.profile.api.ProfileDetails
import com.coffeepeek.feature.profile.domain.ProfileSocialNetwork
import com.coffeepeek.feature.profile.domain.profileSocialUsername
import com.coffeepeek.feature.profile.impl.resources.Res
import com.coffeepeek.feature.profile.impl.resources.*
import com.coffeepeek.feature.profile.impl.ui.compose.component.icon
import com.coffeepeek.feature.profile.impl.ui.model.EditProfileAction
import com.coffeepeek.feature.profile.impl.ui.model.EditProfileState
import org.jetbrains.compose.ui.tooling.preview.Preview

/** City and social networks of the public profile. Every field is optional. */
@Composable
internal fun EditProfileDetailsFields(state: EditProfileState, onAction: (EditProfileAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
        Column {
            FieldLabel(stringResource(Res.string.profile_edit_city_label))
            EditProfileCity(state, onAction)
        }
        Column {
            FieldLabel(stringResource(Res.string.profile_edit_socials_label))
            Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
                ProfileSocialNetwork.entries.forEach { EditProfileSocial(it, state, onAction) }
            }
        }
    }
}

@Composable
private fun EditProfileCity(state: EditProfileState, onAction: (EditProfileAction) -> Unit) {
    val city = state.details.city
    val none = CoffeePeekSelectOption("none", stringResource(Res.string.profile_edit_city_none), city.isEmpty()) {
        onAction(EditProfileAction.CityChanged(""))
    }
    val cities = state.cities.map { name -> CoffeePeekSelectOption("city:$name", name, name == city) { onAction(EditProfileAction.CityChanged(name)) } }
    CoffeePeekSelectField(
        value = city.ifEmpty { stringResource(Res.string.profile_edit_city_placeholder) },
        // A saved city stays removable even while the list is unavailable.
        options = if (cities.isEmpty() && city.isEmpty()) emptyList() else listOf(none) + cities,
        contentDescription = stringResource(Res.string.profile_edit_city_label),
        modifier = Modifier.fillMaxWidth(),
        enabled = !state.isSaving,
        isPlaceholder = city.isEmpty(),
        leadingIcon = { FieldIcon(CoffeePeekIcons.Location) },
        containerColor = MaterialTheme.colorScheme.surface,
    )
    if (state.citiesFailed) Row(verticalAlignment = Alignment.CenterVertically) {
        FieldError(stringResource(Res.string.profile_edit_city_failed), Modifier.weight(1f))
        CoffeePeekTextButton(onClick = { onAction(EditProfileAction.LoadCities) }) { Text(stringResource(Res.string.profile_retry)) }
    }
}

@Composable
private fun EditProfileSocial(network: ProfileSocialNetwork, state: EditProfileState, onAction: (EditProfileAction) -> Unit) {
    val username = rememberCoffeePeekSyncedText(state.details.socials[network].orEmpty())
    val invalid = network in state.invalidSocials
    var focused by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = username.value,
        onValueChange = { updated ->
            val name = profileSocialUsername(updated.text)
            username.value = if (name == updated.text) updated else TextFieldValue(name, TextRange(name.length))
            onAction(EditProfileAction.SocialChanged(network, name))
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = CoffeePeekDimens.buttonHeight).semantics { contentDescription = network.name }
            .onFocusChanged { focused = it.isFocused },
        enabled = !state.isSaving,
        placeholder = { Placeholder(stringResource(Res.string.profile_edit_social_placeholder)) },
        leadingIcon = { FieldIcon(network.icon()) },
        textStyle = MaterialTheme.typography.bodyLarge,
        isError = invalid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri,
            imeAction = if (network == ProfileSocialNetwork.entries.last()) ImeAction.Done else ImeAction.Next),
        shape = RoundedCornerShape(percent = 50),
        colors = fieldColors(),
    )
    if (invalid) SocialError(network, username.value.text.takeIf { focused })
}

/** The system scrolls only to the field itself, so while [typed] changes the error is kept above the save button. */
@Composable
private fun SocialError(network: ProfileSocialNetwork, typed: String?) {
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(typed) { if (typed != null) place.bringIntoView() }
    FieldError(stringResource(
        if (network == ProfileSocialNetwork.Telegram) Res.string.profile_edit_telegram_invalid else Res.string.profile_edit_social_invalid,
    ), Modifier.bringIntoViewRequester(place))
}

@Composable
private fun FieldIcon(icon: ImageVector) =
    CoffeePeekIcon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun FieldError(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)

@Composable
private fun EditProfileDetailsFieldsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val details = ProfileDetails("Minsk", mapOf(ProfileSocialNetwork.Instagram to "coffeepeek", ProfileSocialNetwork.Telegram to "не латиница"))
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            EditProfileDetailsFields(EditProfileState(details = details, cities = listOf("Minsk", "Brest"), isLoading = false)) {}
            EditProfileDetailsFields(EditProfileState(citiesFailed = true, isLoading = false)) {}
        }
    }
}

@Preview @Composable private fun EditProfileDetailsFieldsLightPreview() = EditProfileDetailsFieldsPreview(false)
@Preview @Composable private fun EditProfileDetailsFieldsDarkPreview() = EditProfileDetailsFieldsPreview(true)
