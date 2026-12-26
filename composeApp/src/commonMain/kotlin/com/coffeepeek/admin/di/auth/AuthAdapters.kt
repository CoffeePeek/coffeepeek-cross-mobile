package com.coffeepeek.admin.di.auth

import com.coffeepeek.admin.session.UserSessionCleaner
import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsConsent
import com.coffeepeek.admin.analytics.signInAnalytics
import com.coffeepeek.feature.auth.api.AuthAnalytics
import com.coffeepeek.feature.auth.api.AuthEntry
import com.coffeepeek.feature.auth.api.LocalUserData
import com.coffeepeek.feature.auth.api.SignInMethod

/** The application's cleanup of an account's local data: the stored session, its favorites and the caches. */
class UserSessionLocalUserData(private val cleaner: UserSessionCleaner) : LocalUserData {
    override suspend fun clear() = cleaner.clear()
}

/** The analytics side of sign-in: events, properties and consent handling. */
class AppAuthAnalytics(private val onAccountCreated: (userId: String?) -> Unit = {}) : AuthAnalytics {
    override fun signedIn(userId: String?, method: SignInMethod, entry: AuthEntry, email: String?, accountCreated: Boolean) {
        signInAnalytics(
            userId,
            method = when (method) {
                SignInMethod.Password -> "password"
                SignInMethod.Google -> "google"
                SignInMethod.Apple -> "apple"
            },
            entry = when (entry) {
                AuthEntry.Login -> "login"
                AuthEntry.Register -> "register"
            },
            email = email,
            accountCreated = accountCreated,
        )
        if (accountCreated) onAccountCreated(userId)
    }

    override suspend fun saveAnalyticsConsent(accepted: Boolean) {
        Analytics.service?.setConsent(if (accepted) AnalyticsConsent.Accepted else AnalyticsConsent.Declined)
    }

    override fun passwordSignUpCompleted(email: String) {
        Analytics.service?.rememberPasswordSignUp(email)
    }
}
