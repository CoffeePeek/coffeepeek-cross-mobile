package com.coffeepeek.feature.loyalty.impl

import com.coffeepeek.feature.loyalty.api.LoyaltyEntry
import com.coffeepeek.feature.loyalty.api.ShopProgram
import com.coffeepeek.feature.loyalty.domain.LoyaltyRepository
import com.coffeepeek.feature.loyalty.domain.ProgramStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

fun createLoyaltyEntry(repository: LoyaltyRepository, accountGeneration: () -> Long) = LoyaltyEntry { slug ->
    currentCoroutineContext().ensureActive()
    val generation = accountGeneration()
    val result = repository.programByShop(slug)
    currentCoroutineContext().ensureActive()
    if (generation != accountGeneration()) throw CancellationException("Session changed")
    result.map { program ->
        program?.let { ShopProgram(it.id, it.name, it.status == ProgramStatus.Paused, it.localThreshold, it.shopId) }
    }
}
