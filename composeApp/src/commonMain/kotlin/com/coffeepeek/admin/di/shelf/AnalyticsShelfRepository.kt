package com.coffeepeek.admin.di.shelf

import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsEvent
import com.coffeepeek.feature.shelf.domain.model.ShelfBagCard
import com.coffeepeek.feature.shelf.domain.model.ShelfBagDetails
import com.coffeepeek.feature.shelf.domain.repository.ShelfRepository

/** Reports which confirmed changes happen on a shelf, never which coffee, rating or note they concern. */
internal class AnalyticsShelfRepository(
    private val source: ShelfRepository,
    private val report: (action: String) -> Unit = { Analytics.track(AnalyticsEvent.SHELF_CHANGED, "action" to it) },
) : ShelfRepository by source {
    override suspend fun add(details: ShelfBagDetails, card: ShelfBagCard?) =
        source.add(details, card).onSuccess { report("bag_added") }

    override suspend fun finish(id: String, rating: Int?, buyAgain: Boolean?) =
        source.finish(id, rating, buyAgain).onSuccess { report("bag_finished") }

    override suspend fun restore(id: String, position: Int?) =
        source.restore(id, position).onSuccess { report("bag_restored") }

    override suspend fun delete(id: String) = source.delete(id).onSuccess { report("bag_deleted") }
}
