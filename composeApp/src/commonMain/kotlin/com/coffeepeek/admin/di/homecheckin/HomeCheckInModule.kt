package com.coffeepeek.admin.di.homecheckin

import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.di.catalog.BrewMethodCatalog
import com.coffeepeek.feature.coffee.api.CoffeePicker
import com.coffeepeek.admin.di.discovery.AppDiscoveryLocation
import com.coffeepeek.admin.locator.Constants
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.feature.discovery.data.repository.createDiscoveryRepository
import com.coffeepeek.feature.homecheckin.data.repository.createHomePreparationRepository
import com.coffeepeek.feature.homecheckin.data.repository.createHomePreparationShelfBagReader
import com.coffeepeek.feature.homecheckin.domain.repository.HomePreparationReader
import com.coffeepeek.feature.homecheckin.domain.repository.HomePreparationRepository
import com.coffeepeek.feature.notifications.api.NotificationFeature
import com.coffeepeek.feature.homecheckin.domain.repository.HomePreparationShelfBagReader
import com.coffeepeek.admin.di.settings.countCheckInForAppReview
import com.coffeepeek.admin.di.shelf.ShelfHomeCheckInBags
import org.koin.dsl.module

/** History and global creation share Home data and shelf bags. Resolving performs no account or network work. */
internal fun homeCheckInModule(apiBaseUrl: String = Constants.BASE_URL) = module {
    single<HomePreparationRepository> {
        val client = get<ApiClients>()
        com.coffeepeek.admin.di.community.HomeCommunityWrites(
            createHomePreparationRepository(client.client, client.uploadClient, apiBaseUrl), get(), get())
    }
    single<HomePreparationReader> { get<HomePreparationRepository>() }
    single<HomePreparationShelfBagReader> { createHomePreparationShelfBagReader(get<ApiClients>().client, apiBaseUrl) }
    single {
        val repository = get<HomePreparationRepository>()
        val picker = get<CoffeePicker>()
        val methods = get<BrewMethodCatalog>()
        val shelfBags = ShelfHomeCheckInBags(get())
        FeatureCheckInCreateFlowRenderer(get(), loadShops = { lease ->
            AppCheckInCreateShops(get(), get(), createDiscoveryRepository(get<ApiClients>().client, { emptySet() }, { Result.success(emptyList()) }),
                get<AppDiscoveryLocation>()).load(lease)
        }, onCreated = {
            get<NotificationFeature>().onCheckInCreated()
            countCheckInForAppReview()
        }) { lease, tracker ->
            appHomeCheckInEditor(lease, repository, picker, methods, CheckInSource.Global, tracker, shelfBags)
        }
    }
}
