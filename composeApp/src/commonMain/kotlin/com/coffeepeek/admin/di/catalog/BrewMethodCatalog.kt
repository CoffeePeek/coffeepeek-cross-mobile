package com.coffeepeek.admin.di.catalog

/** Public brewing methods shared by shop and home preparation forms. */
internal data class BrewMethodOption(val slug: String, val name: String)

internal fun interface BrewMethodCatalog {
    suspend fun load(): Result<List<BrewMethodOption>>
}

/** [otherLabel] is prepared by UI; non-rendering adapters pass the original code through. */
internal fun String.methodLabel(otherLabel: String): String = when (this) {
    "espresso" -> "Espresso"
    "pour_over" -> "Pour over"
    "batch_drip" -> "Batch filter"
    "moka_pot" -> "Moka pot"
    "cezve" -> "Cezve"
    "aeropress" -> "AeroPress"
    "french_press" -> "French press"
    "other" -> otherLabel
    "hario-v60" -> "Hario V60"
    "chemex" -> "Chemex"
    "cold-brew" -> "Cold Brew"
    "batch-brew" -> "Batch Brew"
    "moka-pot" -> "Moka Pot"
    "cezve-turkish-coffee" -> "Cezve (Turkish Coffee)"
    else -> this
}

/** Old home entries keep their stored code; the selector displays the current catalog name. */
internal fun String.catalogBrewMethodSlug(): String = when (this) {
    "pour_over" -> "hario-v60"
    "batch_drip" -> "batch-brew"
    "moka_pot" -> "moka-pot"
    "cezve" -> "cezve-turkish-coffee"
    else -> this
}
