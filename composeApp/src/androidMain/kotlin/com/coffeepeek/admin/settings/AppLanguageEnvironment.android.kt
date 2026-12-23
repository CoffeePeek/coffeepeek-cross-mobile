package com.coffeepeek.admin.settings

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import android.view.ContextThemeWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.coffeepeek.admin.locator.Locator
import java.util.Locale

private val appRegion by lazy { Locale.getDefault().country }
private val initialSystemLanguageTags: List<String> = captureSystemLanguageTags()

@Suppress("DEPRECATION")
private fun captureSystemLanguageTags(): List<String> {
    val systemConfig = runCatching { Resources.getSystem().configuration }.getOrNull()
    if (systemConfig != null) {
        val tags = if (Build.VERSION.SDK_INT >= 24) {
            val locales = systemConfig.locales
            List(locales.size()) { index -> locales[index].toLanguageTag() }
        } else {
            listOfNotNull(systemConfig.locale?.toLanguageTag())
        }
        if (tags.isNotEmpty()) return tags
    }
    return listOf(Locale.getDefault().toLanguageTag())
}

internal actual fun platformSystemLanguageTags(): List<String> =
    captureSystemLanguageTags().ifEmpty { initialSystemLanguageTags }

private fun appLocale(tag: String): Locale = Locale.Builder().setLanguage(tag).apply {
    if (appRegion.isNotEmpty()) setRegion(appRegion)
}.build()

private const val LANG_PREFS_NAME = "coffeepeek_language"
private const val KEY_LANGUAGE_TAG = "language_tag"

internal actual fun readCachedPlatformLanguageTag(): String? {
    val context = (Locator.platformContext as? Context)
        ?: runCatching { com.coffeepeek.admin.CoffeePeekApplication.context }.getOrNull()
        ?: return null
    return context.getSharedPreferences(LANG_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_LANGUAGE_TAG, null)
}

internal actual fun persistPlatformLanguageTag(languageTag: String) {
    val context = (Locator.platformContext as? Context)
        ?: runCatching { com.coffeepeek.admin.CoffeePeekApplication.context }.getOrNull()
        ?: return
    context.getSharedPreferences(LANG_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_LANGUAGE_TAG, languageTag)
        .apply()
}

@Suppress("DEPRECATION")
internal actual fun applyPlatformAppLanguage(languageTag: String) {
    com.coffeepeek.admin.notifications.NativePushBridge.updateStreakEnvironment(java.util.TimeZone.getDefault().id, languageTag)
    val locale = appLocale(languageTag)
    if (Locale.getDefault() != locale) Locale.setDefault(locale)
    val resources = (Locator.platformContext as? Context)?.resources ?: return
    val configuration = languageConfiguration(resources.configuration, languageTag)
    if (resources.configuration != configuration) {
        resources.updateConfiguration(configuration, resources.displayMetrics)
    }
}

@Suppress("DEPRECATION")
private fun languageConfiguration(base: Configuration, tag: String) = Configuration(base).apply {
    val locale = appLocale(tag)
    if (Build.VERSION.SDK_INT >= 24) {
        setLocales(if (tag == "en") LocaleList(locale) else LocaleList(locale, appLocale("en")))
    } else setLocale(locale)
}

@Composable
internal actual fun PlatformAppLanguageContext(languageTag: String, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val configuration = LocalConfiguration.current
    val localized = remember(configuration, languageTag) { languageConfiguration(configuration, languageTag) }
    val context = remember(base, localized) {
        ContextThemeWrapper(base, base.theme).apply { applyOverrideConfiguration(localized) }
    }
    SideEffect { applyPlatformAppLanguage(languageTag) }
    CompositionLocalProvider(LocalConfiguration provides localized, LocalContext provides context, content = content)
}
