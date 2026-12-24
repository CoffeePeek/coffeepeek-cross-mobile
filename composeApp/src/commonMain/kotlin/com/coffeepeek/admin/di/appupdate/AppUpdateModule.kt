package com.coffeepeek.admin.di.appupdate

import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.room.repository.SettingRepository
import org.koin.dsl.module

/** One process-wide update: the root toast, the required window and the Settings row read the same coordinator. */
internal fun appUpdateModule(settings: SettingRepository) = module {
    single<AppUpdateRepository> { appUpdateRepository(get<ApiClients>().plainClient, settings) }
    single { AppUpdateController(get(), AppConfigUpdateEnvironment, minimumManualCheckMillis = MINIMUM_CHECK_MILLIS) }
    single { UpdateCoordinator(get(), get(), AppConfigUpdateEnvironment) }
}

/** A check can finish in a few milliseconds; hold "Checking" so the tap visibly does something. */
private const val MINIMUM_CHECK_MILLIS = 700L
