package com.coffeepeek.admin.di.discovery

import com.coffeepeek.feature.discovery.impl.editorial.EditorialPlacement
import com.coffeepeek.feature.discovery.impl.editorial.NativeEditorialCollectionsSession

internal fun interface NativeEditorialCollectionsSessionFactory {
    fun create(placement: EditorialPlacement, slug: String?): NativeEditorialCollectionsSession
}
