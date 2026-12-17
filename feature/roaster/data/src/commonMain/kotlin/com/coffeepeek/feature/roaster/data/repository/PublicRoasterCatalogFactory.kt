package com.coffeepeek.feature.roaster.data.repository

import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.roaster.api.PublicRoasterCatalog
import com.coffeepeek.feature.roaster.api.PublicRoasterCatalogEntry
import com.coffeepeek.feature.roaster.domain.repository.RoasterRepository

fun createPublicRoasterCatalog(repository: RoasterRepository): PublicRoasterCatalog = PublicRoasterCatalog {
    requestResult {
        repository.getRoasters().getOrThrow().mapNotNull { row ->
            row.address?.slug?.takeIf(String::isNotBlank)?.let { PublicRoasterCatalogEntry(it, row.name, row.photoUrl) }
        }.sortedWith(roasterCatalogComparator)
    }
}

private val roasterCatalogComparator: Comparator<PublicRoasterCatalogEntry> =
    compareBy(
        { scriptBucket(it.name) },
        { normalizedName(it.name) },
        { it.name.trim().lowercase() },
        { it.slug },
    )

private fun scriptBucket(name: String): Int {
    val first = name.trimStart().firstOrNull() ?: return 2
    return when {
        first in 'A'..'Z' || first in 'a'..'z' -> 0
        first in 'А'..'Я' || first in 'а'..'я' || first in "ЁёІіЎў" -> 1
        else -> 2
    }
}

private fun normalizedName(name: String): String =
    name.trim().lowercase().replace('ё', 'е').replace('і', 'и').replace('ў', 'у')
