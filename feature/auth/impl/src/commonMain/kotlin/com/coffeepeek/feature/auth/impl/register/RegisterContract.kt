package com.coffeepeek.feature.auth.impl.register

import com.coffeepeek.feature.auth.domain.EmailIssue
import com.coffeepeek.feature.auth.domain.PasswordIssue
import com.coffeepeek.feature.auth.domain.RegistrationIssue
import com.coffeepeek.feature.auth.domain.SocialFailure

internal enum class RegisterStep { Form, Success }

/** A failed request: the server's own message when there was one, otherwise the screen shows its generic text. */
internal data class RequestFailure(val message: String?, val checkingEmail: Boolean = false)

internal data class RegisterState(
    val step: RegisterStep = RegisterStep.Form,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val termsAccepted: Boolean = false,
    val analyticsAccepted: Boolean = true,
    val newsletterConsent: Boolean = true,
    val emailIssue: EmailIssue? = null,
    /** The e-mail check answered "taken". */
    val emailTaken: Boolean = false,
    val passwordIssue: PasswordIssue? = null,
    /** The single message a submit with invalid fields reports (the previous priority); the button gating keeps it out of reach from the UI. */
    val reported: RegistrationIssue? = null,
    val failure: RequestFailure? = null,
    /** Why the last social sign-in failed; cleared by any edit. */
    val socialFailure: SocialFailure? = null,
    /** A request is running: the primary button shows a loader and the form ignores a second submit. */
    val busy: Boolean = false,
)

internal sealed interface RegisterAction {
    data class NameChanged(val value: String) : RegisterAction
    data class EmailChanged(val value: String) : RegisterAction
    data class PasswordChanged(val value: String) : RegisterAction
    data class TermsChanged(val checked: Boolean) : RegisterAction
    data class AnalyticsChanged(val checked: Boolean) : RegisterAction
    data object Submit : RegisterAction
    data object SubmitWithNewsletter : RegisterAction
    data class NewsletterChanged(val checked: Boolean) : RegisterAction
    data object AppleSignIn : RegisterAction
    data class GoogleToken(val idToken: String) : RegisterAction
    data class GoogleFailed(val message: String) : RegisterAction
}

internal sealed interface RegisterEvent {
    /** A social sign-in finished: the account is signed in. */
    data object SignedIn : RegisterEvent
}
