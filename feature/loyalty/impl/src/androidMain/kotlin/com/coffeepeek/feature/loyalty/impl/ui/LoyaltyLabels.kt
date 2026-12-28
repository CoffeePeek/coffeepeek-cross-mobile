package com.coffeepeek.feature.loyalty.impl.ui

import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.resources.LocalCoffeePeekLanguageTag
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource
import com.coffeepeek.feature.loyalty.domain.LoyaltyDrink

@Composable
internal fun LoyaltyDrink.label(): String = label(LocalCoffeePeekLanguageTag.current)

@Composable
internal fun LoyaltyText.value(): String = coffeePeekStringResource(resource, *args.toTypedArray())
