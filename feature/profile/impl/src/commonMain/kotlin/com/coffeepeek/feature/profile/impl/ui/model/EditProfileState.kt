package com.coffeepeek.feature.profile.impl.ui.model

import com.coffeepeek.feature.profile.api.ProfileAvatarImage
import com.coffeepeek.feature.profile.api.ProfileDetails
import com.coffeepeek.feature.profile.domain.ProfileSocialNetwork
import com.coffeepeek.feature.profile.domain.profileSocialLink

internal enum class UsernameError { Empty, TooShort, TooLong, Invalid }

internal enum class EditProfileError {
    Load, AvatarTooLarge, Avatar, Username, About, Details, UsernameLimit, UsernameTaken, InvalidUsername, SignInRequired,
}

internal data class EditProfileState(
    val username: String = "",
    val about: String = "",
    val avatarUrl: String? = null,
    val pendingAvatar: ProfileAvatarImage? = null,
    val originalUsername: String = "",
    val originalAbout: String = "",
    val details: ProfileDetails = ProfileDetails(),
    val originalDetails: ProfileDetails = ProfileDetails(),
    val cities: List<String> = emptyList(),
    val citiesFailed: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: EditProfileError? = null,
    val usernameRetryAtUtc: String? = null,
    val usernameToConfirm: String? = null,
) {
    /** Validate the same trimmed username sent to the server. */
    val usernameError: UsernameError? get() = when {
        username.isBlank() -> UsernameError.Empty
        username.trim().length < MIN_USERNAME -> UsernameError.TooShort
        username.trim().length > MAX_USERNAME -> UsernameError.TooLong
        !username.trim().first().isLetter() || !username.trim().all { it.isLetterOrDigit() || it == '.' || it == '_' } -> UsernameError.Invalid
        else -> null
    }
    val aboutTooLong: Boolean get() = about.length > MAX_ABOUT
    val hasChanges: Boolean get() = username.trim() != originalUsername || about.trim() != originalAbout ||
        details != originalDetails || pendingAvatar != null
    val invalidSocials: Set<ProfileSocialNetwork>
        get() = details.socials.filter { (network, username) -> profileSocialLink(network, username) == null }.keys
    val canSave: Boolean get() = !isLoading && usernameError == null && !aboutTooLong && invalidSocials.isEmpty() && hasChanges && !isSaving

    companion object {
        const val MIN_USERNAME = 3
        const val MAX_USERNAME = 30
        const val MAX_ABOUT = 600
        const val MAX_AVATAR_BYTES = 5 * 1024 * 1024
    }
}

internal sealed interface EditProfileAction {
    data class UsernameChanged(val value: String) : EditProfileAction
    data class AboutChanged(val value: String) : EditProfileAction
    data class CityChanged(val name: String) : EditProfileAction
    data class SocialChanged(val network: ProfileSocialNetwork, val value: String) : EditProfileAction
    data object LoadCities : EditProfileAction
    data class AvatarPicked(val image: ProfileAvatarImage) : EditProfileAction
    data object DismissError : EditProfileAction
    data object Reload : EditProfileAction
    data object ConfirmUsernameChange : EditProfileAction
    data object CancelUsernameChange : EditProfileAction
    data object Save : EditProfileAction
}

internal sealed interface EditProfileEvent {
    /** Everything that changed was saved. */
    data object Saved : EditProfileEvent
}
