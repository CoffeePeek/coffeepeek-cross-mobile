package com.coffeepeek.admin.sandbox

import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.feature.contributions.api.ContributionKind

/** The screen where a chosen mode can be seen; the app opens there by itself. [guest] screens exist only without an account. */
internal enum class SandboxPlace(val guest: Boolean = false) {
    Search, Feed, Profile, Settings, Submissions, NewShop, Cities, SignIn(guest = true), Registration(guest = true), PasswordRecovery(guest = true);

    fun open() = when (this) {
        Search -> Navigator.selectTab(Navigator.Screen.SearchTab)
        Feed -> Navigator.selectTab(Navigator.Screen.CommunityTab)
        Profile -> Navigator.selectTab(Navigator.Screen.ProfileTab)
        Settings -> Navigator.selectTab(Navigator.Screen.SettingsTab)
        Submissions -> Navigator.openAppLink(Navigator.Screen.MyContributions(ContributionKind.Shops.name))
        NewShop -> Navigator.openAppLink(Navigator.Screen.AddShop)
        Cities -> Navigator.openAppLink(Navigator.Screen.CitySettings)
        SignIn -> Navigator.openAppLink(Navigator.Screen.Auth)
        Registration -> Navigator.openAppLink(Navigator.Screen.Register)
        PasswordRecovery -> Navigator.openAppLink(Navigator.Screen.ForgotPassword())
    }
}
