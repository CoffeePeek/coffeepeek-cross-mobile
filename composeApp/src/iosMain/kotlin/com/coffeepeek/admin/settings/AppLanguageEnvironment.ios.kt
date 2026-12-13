package com.coffeepeek.admin.settings

import androidx.compose.runtime.Composable
import platform.Foundation.NSUserDefaults

private const val IOS_LANGUAGE_KEY = "coffeepeek_language_tag"

internal actual fun readCachedPlatformLanguageTag(): String? =
    NSUserDefaults.standardUserDefaults.stringForKey(IOS_LANGUAGE_KEY)

internal actual fun persistPlatformLanguageTag(languageTag: String) {
    NSUserDefaults.standardUserDefaults.setObject(languageTag, forKey = IOS_LANGUAGE_KEY)
}

internal actual fun applyPlatformAppLanguage(languageTag: String) {
    NSUserDefaults.standardUserDefaults.setObject(listOf(languageTag, "ru").distinct(), forKey = "AppleLanguages")
}

@Composable
internal actual fun PlatformAppLanguageContext(languageTag: String, content: @Composable () -> Unit) = content()
