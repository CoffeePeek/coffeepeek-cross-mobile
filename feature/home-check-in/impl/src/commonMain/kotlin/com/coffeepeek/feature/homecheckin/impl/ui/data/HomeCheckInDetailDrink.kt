package com.coffeepeek.feature.homecheckin.impl.ui.data

import com.coffeepeek.feature.homecheckin.domain.model.HomePreparation

internal fun HomePreparation.detailDrinkName(): String? =
    customDrinkName?.takeIf(String::isNotBlank) ?: drinkName?.takeIf(String::isNotBlank)
