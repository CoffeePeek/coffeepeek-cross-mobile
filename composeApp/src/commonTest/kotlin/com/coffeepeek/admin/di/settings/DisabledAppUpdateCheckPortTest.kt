package com.coffeepeek.admin.di.settings

import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.feature.appupdate.domain.InstallationState
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.feature.settings.domain.UpdateRowState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class DisabledAppUpdateCheckPortTest {
    @Test fun disabledCheckDoesNotClaimTheInstalledVersionIsUpToDate() = runTest {
        val environment = object : AppUpdateEnvironment {
            override val checksEnabled = false
            override val versionCode = 1L
            override val platform = "ios"
            override val channel: String? = null
        }
        val controller = AppUpdateController(UnusedRepository, environment, backgroundScope)
        val port = AppUpdateRowPort(UpdateCoordinator(controller, UnusedInstaller, environment, backgroundScope))
        port.activate()
        runCurrent()
        assertEquals(UpdateRowState(), port.observe().first())
    }

    private object UnusedInstaller : UpdateInstaller {
        override val state = MutableStateFlow(InstallationState())
        override fun download(update: AppUpdate) = error("No download in disabled builds")
        override fun install() = error("No installation in disabled builds")
        override fun cancel() = Unit
        override fun refresh() = Unit
    }

    private object UnusedRepository : AppUpdateRepository {
        override suspend fun fetch(): AppUpdate? = error("No version request in disabled builds")
        override suspend fun lastKnown(): AppUpdate? = error("No settings access in disabled builds")
        override suspend fun dismissedVersion(): Long? = error("No settings access in disabled builds")
        override suspend fun dismiss(version: Long) = error("No settings writes in disabled builds")
    }
}
