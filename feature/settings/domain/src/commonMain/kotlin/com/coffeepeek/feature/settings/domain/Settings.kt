package com.coffeepeek.feature.settings.domain

/** The app appearance choice. The names match the persisted values of the previous theme setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** A city the user can pick as the default for discovery. */
data class SettingsCity(val id: String, val name: String)

/**
 * The analytics consent switch. [available] is true only for a signed-in user whose analytics identity is ready; the row is
 * not shown otherwise. [accepted] is false for both "declined" and "never asked".
 */
data class UsageConsentState(val available: Boolean, val accepted: Boolean, val syncFailed: Boolean = false) {
    companion object {
        val Unavailable = UsageConsentState(available = false, accepted = false)
    }
}

/** Where the app update stands; the app's own update messages show the same step. */
enum class UpdateStep {
    Idle, Checking, UpToDate, Available, Downloading, Ready, Installing, CheckFailed, DownloadFailed, InstallFailed
}

/** The app-update row. [progress] is 0..1 while downloading, or null when the size is unknown. */
data class UpdateRowState(val step: UpdateStep = UpdateStep.Idle, val progress: Float? = null)
