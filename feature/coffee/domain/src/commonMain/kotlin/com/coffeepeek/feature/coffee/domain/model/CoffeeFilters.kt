package com.coffeepeek.feature.coffee.domain.model

data class CoffeeFilters(
    val values: Map<String, Set<String>> = emptyMap(),
    val availableOnly: Boolean = false,
    val roasters: Set<String> = emptySet(),
)
