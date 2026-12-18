package com.coffeepeek.admin.di.contributions

import com.coffeepeek.admin.settings.CityPreference
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.contributions.api.ContributionCatalogs
import com.coffeepeek.feature.contributions.api.ContributionCurrentCity
import com.coffeepeek.feature.contributions.data.repository.createContributionCatalogSource
import com.coffeepeek.feature.contributions.data.repository.createContributionsRepository
import com.coffeepeek.feature.contributions.domain.repository.ContributionsRepository
import org.koin.dsl.module

internal fun contributionsModule() = module {
    single<ContributionCurrentCity> {
        val preference = get<CityPreference>()
        ContributionCurrentCity { preference.selected.value?.id }
    }
    single<ContributionsRepository> {
        val client = get<ApiClients>()
        val sessions = get<SessionReader>()
        createContributionsRepository(client.client, client.uploadClient, accountScope = {
            val generation = sessions.accountGeneration()
            sessions.peekSession()?.takeIf(sessions::isActiveSession)?.userId
                ?.takeIf(String::isNotBlank)?.let { it to generation }
        }, utcOffsetMinutes = ::contributionUtcOffsetMinutes)
    }
    single<ContributionCatalogs> {
        SourceContributionCatalogs(createContributionCatalogSource(get<ApiClients>().client, roasterOptions(get())), get(), get())
    }
}
