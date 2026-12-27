package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.admin.settings.FakeSettingRepository
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.network.SessionCredentials
import com.coffeepeek.core.network.SessionTokens
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionReader
import kotlinx.coroutines.flow.Flow
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertSame

class LoyaltyModuleTest {
    @get:Rule val temporary = TemporaryFolder()

    /** The app has no SettingRepository definition: requiring one from the graph crashed every launch of 2.7.0. */
    @Test fun modelsResolveFromTheDefinitionsTheAppReallyHas() {
        val app = koinApplication {
            modules(module { single { client() }; single<SessionReader> { UntouchedSessions } }, loyaltyModule { FakeSettingRepository() })
        }
        try {
            assertSame(app.koin.get<LoyaltyViewModels>(), app.koin.get<LoyaltyViewModels>())
        } finally { app.close() }
    }

    private fun client() = ApiClients("https://fixture.invalid", temporary.newFolder("cache").path, false,
        credentials = object : SessionCredentials {
            override suspend fun load(): SessionTokens? = error("Unexpected credentials read")
            override suspend fun save(tokens: SessionTokens?) = error("Unexpected credentials write")
            override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?): Boolean = false
        },
        refreshWith = { { Result.failure(IllegalStateException("unused")) } })

    private object UntouchedSessions : SessionReader {
        override fun peekSession(): Session? = error("Resolving the graph must not read the session")
        override fun isActiveSession(session: Session?): Boolean = error("Unexpected session check")
        override fun observeSession(): Flow<Session?> = error("Unexpected session observation")
        override suspend fun getSession(): Session? = error("Unexpected session load")
    }
}
