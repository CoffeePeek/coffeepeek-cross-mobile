package com.coffeepeek.admin.settings

import androidx.compose.runtime.Composable
import platform.Foundation.NSGlobalDomain
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

private const val IOS_LANGUAGE_KEY = "coffeepeek_language_tag"
private const val APPLE_LANGUAGES_KEY = "AppleLanguages"

internal actual fun platformSystemLanguageTags(): List<String> {
    val defaults = NSUserDefaults.standardUserDefaults
    val globalLanguages = defaults.persistentDomainForName(NSGlobalDomain)
        ?.get(APPLE_LANGUAGES_KEY) as? List<*>
    val globalTags = globalLanguages.orEmpty().mapNotNull { it as? String }
    if (globalTags.isNotEmpty()) return globalTags

    val previousOverride = defaults.objectForKey(APPLE_LANGUAGES_KEY)
    if (previousOverride != null) {
        defaults.removeObjectForKey(APPLE_LANGUAGES_KEY)
    }
    val systemTags = (defaults.arrayForKey(APPLE_LANGUAGES_KEY) as? List<*>)
        .orEmpty()
        .mapNotNull { it as? String }
    if (previousOverride != null) {
        defaults.setObject(previousOverride, forKey = APPLE_LANGUAGES_KEY)
    }
    if (systemTags.isNotEmpty()) return systemTags

    return NSLocale.preferredLanguages.mapNotNull { it as? String }
}

internal actual fun readCachedPlatformLanguageTag(): String? =
    NSUserDefaults.standardUserDefaults.stringForKey(IOS_LANGUAGE_KEY)

internal actual fun persistPlatformLanguageTag(languageTag: String) {
    NSUserDefaults.standardUserDefaults.setObject(languageTag, forKey = IOS_LANGUAGE_KEY)
}

internal actual fun applyPlatformAppLanguage(languageTag: String) {
    NSUserDefaults.standardUserDefaults.setObject(listOf(languageTag, "en").distinct(), forKey = APPLE_LANGUAGES_KEY)
    com.coffeepeek.admin.notifications.NativePushBridge.updateStreakEnvironment(kotlinx.datetime.TimeZone.currentSystemDefault().id, languageTag)
}

@Composable
internal actual fun PlatformAppLanguageContext(languageTag: String, content: @Composable () -> Unit) = content()
