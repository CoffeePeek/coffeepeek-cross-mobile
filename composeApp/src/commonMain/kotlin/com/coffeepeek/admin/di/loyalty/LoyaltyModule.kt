package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.LoyaltyEntry
import com.coffeepeek.feature.loyalty.data.createLoyaltyRepository
import com.coffeepeek.feature.loyalty.impl.createLoyaltyEntry
import io.ktor.client.HttpClient
import org.koin.dsl.module

internal fun loyaltyModule() = module {
    single<LoyaltyEntry> {
        assembleLoyalty(get<ApiClients>().plainClient, get<SessionReader>()::accountGeneration)
    }
}

internal fun assembleLoyalty(client: HttpClient, generation: () -> Long): LoyaltyEntry =
    createLoyaltyEntry(createLoyaltyRepository(client), generation)
