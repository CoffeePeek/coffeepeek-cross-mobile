package com.coffeepeek.admin.di.shelf

import com.coffeepeek.admin.locator.Constants
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.shelf.api.ShelfEntry
import com.coffeepeek.feature.shelf.api.ShelfScannerPreparation
import com.coffeepeek.feature.shelf.api.ShelfTimeZone
import com.coffeepeek.feature.shelf.data.repository.createShelfRepository
import com.coffeepeek.feature.shelf.data.scan.IosBagScannerModel
import com.coffeepeek.feature.shelf.data.scan.createIosBagScanner
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.domain.repository.ShelfRepository
import com.coffeepeek.feature.shelf.impl.ShelfPorts
import com.coffeepeek.feature.shelf.impl.IosShelfFeature
import com.coffeepeek.feature.shelf.impl.createIosShelfFeature
import com.coffeepeek.feature.shelf.impl.createShelfScannerPreparation
import org.koin.dsl.module
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.localTimeZone

/**
 * Shelf data, scanner and screens for iOS; resolving definitions performs no network, session, file or model work.
 */
internal fun iosShelfModule(apiBaseUrl: String = Constants.BASE_URL, modelUrl: (String) -> String = ::infoPlistString) = module {
    includes(shelfProfileModule(apiBaseUrl))
    single<ShelfRepository> {
        val client = get<ApiClients>()
        AnalyticsShelfRepository(
            createShelfRepository(client.client, client.uploadClient, apiBaseUrl, SessionShelfAccount(get<SessionReader>())))
    }
    // Sources are configured lazily; application startup prepares missing capabilities through the feature policy.
    single<BagScanner> {
        createIosBagScanner(
            IosBagScannerModel(SEGMENTER_FILE, SEGMENTER_BYTES, SEGMENTER_SHA256, modelUrl("ShelfSegmenterURL")),
            IosBagScannerModel(INPAINTER_FILE, INPAINTER_BYTES, INPAINTER_SHA256, modelUrl("ShelfInpainterURL")),
        )
    }
    single<ShelfScannerPreparation> { createShelfScannerPreparation(get()) }
    single<IosShelfFeature> {
        val brews = ShelfHomeBrews(get(), SessionShelfAccount(get()))
        createIosShelfFeature(get(), ShelfPorts(get(), ShelfCatalogSearch(get(), get()), ShelfCardImage, IosShelfGallery, IosShelfCamera,
            IosShelfTimeZone, brews))
    }
    single<ShelfEntry> { get<IosShelfFeature>().entry }
}

/** Read on every call, so a time-zone change while the app runs is picked up. */
internal val IosShelfTimeZone = ShelfTimeZone { epochSeconds ->
    NSTimeZone.localTimeZone.secondsFromGMTForDate(NSDate.dateWithTimeIntervalSince1970(epochSeconds.toDouble())).toInt()
}

private fun infoPlistString(key: String): String = (NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String).orEmpty().trim()
