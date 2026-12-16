package com.coffeepeek.feature.discovery.impl.search

import com.coffeepeek.feature.discovery.domain.model.CoffeeWave

internal val waveFilterStops: List<CoffeeWave?> = listOf(null) + CoffeeWave.entries

internal fun waveFilterStop(level: CoffeeWave?): Int = level?.level ?: 0
