package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.LoyaltyCheckIns
import com.coffeepeek.feature.loyalty.data.LoyaltyCustomerTransport
import com.coffeepeek.feature.loyalty.api.LoyaltyEntry
import com.coffeepeek.feature.loyalty.api.LoyaltyStaffSessionProvider
import com.coffeepeek.feature.loyalty.data.LoyaltyAccountReads
import com.coffeepeek.feature.loyalty.data.createLoyaltyRepository
import com.coffeepeek.feature.loyalty.data.createLoyaltyStaffSessionProvider
import com.coffeepeek.feature.loyalty.domain.WalletRepository
import com.coffeepeek.feature.loyalty.domain.WorkAccessRepository
import com.coffeepeek.feature.loyalty.impl.createLoyaltyEntry
import io.ktor.client.HttpClient
import org.koin.dsl.module

internal fun loyaltyModule() = module {
    factory<LoyaltyCheckIns> {
        val sessions = get<SessionReader>()
        LoyaltyCustomerTransport(get<ApiClients>().client, sessions::loyaltyAccount)
    }
    factory {
        val sessions = get<SessionReader>()
        LoyaltyAccountReads(get<ApiClients>().client, sessions::loyaltyAccount)
    }
    single<LoyaltyStaffSessionProvider> {
        val sessions = get<SessionReader>()
        createLoyaltyStaffSessionProvider(get<ApiClients>().client, sessions::loyaltyAccount)
    }
    factory<WalletRepository> { get<LoyaltyAccountReads>() }
    factory<WorkAccessRepository> { get<LoyaltyAccountReads>() }
    single<LoyaltyEntry> {
        assembleLoyalty(get<ApiClients>().plainClient, get<SessionReader>()::accountGeneration)
    }
}

internal fun assembleLoyalty(client: HttpClient, generation: () -> Long): LoyaltyEntry =
    createLoyaltyEntry(createLoyaltyRepository(client), generation)

internal fun SessionReader.loyaltyAccount(): Pair<String, Long>? {
    val generation = accountGeneration()
    return peekSession()?.takeIf(::isActiveSession)?.userId
        ?.takeIf(String::isNotBlank)?.let { it to generation }
}
