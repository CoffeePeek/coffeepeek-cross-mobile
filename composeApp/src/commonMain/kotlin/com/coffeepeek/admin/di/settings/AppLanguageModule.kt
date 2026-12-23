package com.coffeepeek.admin.di.settings

import com.coffeepeek.admin.settings.AppLanguagePreference
import com.coffeepeek.admin.settings.applyPlatformAppLanguage
import com.coffeepeek.admin.settings.persistPlatformLanguageTag
import com.coffeepeek.admin.settings.readCachedPlatformLanguageTag
import com.coffeepeek.admin.settings.resolveSystemAppLanguage
import com.coffeepeek.feature.settings.api.LanguagePort
import com.coffeepeek.feature.settings.api.LanguageEntry
import com.coffeepeek.feature.settings.domain.AppLanguage
import com.coffeepeek.feature.settings.impl.createLanguageEntry
import com.coffeepeek.room.repository.SettingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.module

/** The app lifetime owns persistence and the platform locale, outside feature UI. */
internal fun appLanguageModule(repository: SettingRepository) = module {
    single {
        val cached = readCachedPlatformLanguageTag()?.let { tag ->
            AppLanguage.entries.firstOrNull { it.languageTag == tag }
        }
        AppLanguagePreference(
            repository = repository,
            scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob()),
            applyLanguage = ::applyPlatformAppLanguage,
            initial = cached,
            persistCache = ::persistPlatformLanguageTag,
            defaultLanguage = ::resolveSystemAppLanguage,
        )
    }
    single<LanguagePort> { get<AppLanguagePreference>() }
    single<LanguageEntry> { createLanguageEntry(get()) }
}
