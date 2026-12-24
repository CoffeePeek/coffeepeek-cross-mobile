package com.coffeepeek.admin.di.appupdate

import com.coffeepeek.admin.config.AppConfig
import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.api.DismissedUpdateStore
import com.coffeepeek.feature.appupdate.api.KnownUpdateStore
import com.coffeepeek.feature.appupdate.data.AppUpdateRepositoryImpl
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.room.model.Setting
import com.coffeepeek.room.repository.SettingRepository
import io.ktor.client.HttpClient

/** The installed version, platform and update channel come from the build configuration. */
object AppConfigUpdateEnvironment : AppUpdateEnvironment {
    override val checksEnabled: Boolean get() = appUpdateChecksEnabled(AppConfig.isDebug, AppConfig.isSandbox)
    override val versionCode: Long? get() = AppConfig.versionCode
    override val platform: String get() = AppConfig.updatePlatform
    override val channel: String? get() = AppConfig.updateChannel
}

/** Development apps must not offer production APK/store updates for a different installation; the Sandbox only ever sees fake ones. */
internal fun appUpdateChecksEnabled(debug: Boolean, sandbox: Boolean): Boolean = !debug || sandbox

/** Keeps the dismissed version in the app's settings table under the key earlier releases already use. */
class SettingsDismissedUpdateStore(private val settings: SettingRepository) : DismissedUpdateStore {
    override suspend fun read(): Long? = settings.read(KEY)?.value?.toLongOrNull()
    override suspend fun write(version: Long) = settings.save(Setting(KEY, version.toString()))

    companion object {
        const val KEY = "dismissed_app_version"
    }
}

/** Keeps the last server policy in the app's settings table as `versionCode|minVersionCode|url`. */
class SettingsKnownUpdateStore(private val settings: SettingRepository) : KnownUpdateStore {
    override suspend fun read(): AppUpdate? {
        val parts = settings.read(KEY)?.value?.split('|', limit = 3)?.takeIf { it.size == 3 } ?: return null
        return AppUpdate(parts[0].toLongOrNull() ?: return null, parts[1].toLongOrNull() ?: return null, parts[2])
    }

    override suspend fun write(update: AppUpdate) =
        settings.save(Setting(KEY, "${update.versionCode}|${update.minVersionCode}|${update.url}"))

    companion object {
        const val KEY = "known_app_update"
    }
}

/** [client] is the unauthenticated API client; both stores share the app's settings table. */
internal fun appUpdateRepository(client: HttpClient, settings: SettingRepository): AppUpdateRepository =
    AppUpdateRepositoryImpl(client, AppConfigUpdateEnvironment, SettingsDismissedUpdateStore(settings), SettingsKnownUpdateStore(settings))
