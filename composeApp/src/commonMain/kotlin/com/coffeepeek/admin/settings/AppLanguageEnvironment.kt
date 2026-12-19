package com.coffeepeek.admin.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.coffeepeek.core.designsystem.resources.LocalCoffeePeekLanguageTag
import com.coffeepeek.feature.settings.domain.AppLanguage

internal expect fun platformSystemLanguageTags(): List<String>

internal fun resolveSystemAppLanguage(): AppLanguage =
    AppLanguage.fromPreferredTags(platformSystemLanguageTags())

internal expect fun applyPlatformAppLanguage(languageTag: String)

internal expect fun readCachedPlatformLanguageTag(): String?

internal expect fun persistPlatformLanguageTag(languageTag: String)

@Composable
internal expect fun PlatformAppLanguageContext(languageTag: String, content: @Composable () -> Unit)

/** Refresh resource consumers without recreating navigation or its screen state. */
@Composable
internal fun AppLanguageEnvironment(languageTag: String, content: @Composable () -> Unit) {
    PlatformAppLanguageContext(languageTag) {
        CompositionLocalProvider(LocalCoffeePeekLanguageTag provides languageTag, content = content)
    }
}
