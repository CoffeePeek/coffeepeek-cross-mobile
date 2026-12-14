package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.LoyaltyEntry
import com.coffeepeek.feature.loyalty.data.LoyaltyAccountReads
import com.coffeepeek.feature.loyalty.data.createLoyaltyRepository
import com.coffeepeek.feature.loyalty.domain.WalletRepository
import com.coffeepeek.feature.loyalty.domain.WorkAccessRepository
import com.coffeepeek.feature.loyalty.impl.createLoyaltyEntry
import io.ktor.client.HttpClient
import org.koin.dsl.module

internal fun loyaltyModule() = module {
    factory {
        val sessions = get<SessionReader>()
        LoyaltyAccountReads(get<ApiClients>().client) {
            val generation = sessions.accountGeneration()
            sessions.peekSession()?.takeIf(sessions::isActiveSession)?.userId
                ?.takeIf(String::isNotBlank)?.let { it to generation }
        }
    }
    factory<WalletRepository> { get<LoyaltyAccountReads>() }
    factory<WorkAccessRepository> { get<LoyaltyAccountReads>() }
    single<LoyaltyEntry> {
        assembleLoyalty(get<ApiClients>().plainClient, get<SessionReader>()::accountGeneration)
    }
}

internal fun assembleLoyalty(client: HttpClient, generation: () -> Long): LoyaltyEntry =
    createLoyaltyEntry(createLoyaltyRepository(client), generation)
