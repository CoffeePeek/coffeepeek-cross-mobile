package com.coffeepeek.feature.auth.api

/**
 * Forgets everything the app stored for the account that was signed in: the stored session, the account's favorites and
 * the caches. The application owns that data, so it supplies this.
 */
interface LocalUserData {
    suspend fun clear()
}

enum class SignInMethod { Password, Google, Apple }

/** The screen the sign-in started from, as the analytics event reports it. */
enum class AuthEntry { Login, Register }

interface AuthAnalytics {
    /** A sign-in finished. [accountCreated] is the server's result for social sign-in. */
    fun signedIn(userId: String?, method: SignInMethod, entry: AuthEntry, email: String? = null, accountCreated: Boolean = false)

    /** The optional analytics choice of the registration form; stored before the account is created and never blocks it. */
    suspend fun saveAnalyticsConsent(accepted: Boolean)

    /** The account was created with a password: remembered so the first sign-in with this e-mail completes the sign-up. */
    fun passwordSignUpCompleted(email: String)
}

/** Android Google sign-in: the web client id of the OAuth project. A blank id hides the Google button. */
interface GoogleSignInConfig {
    val webClientId: String
}

/**
 * The platform's Google account chooser. [rememberSignIn] returns the action that opens it: a token goes to [onToken],
 * a failure to [onFailure] (a cancelled chooser reports nothing). A platform without one passes null and the button is hidden.
 */
interface GoogleSignInLauncher {
    @androidx.compose.runtime.Composable
    fun rememberSignIn(onToken: (String) -> Unit, onFailure: (String) -> Unit): () -> Unit
}
