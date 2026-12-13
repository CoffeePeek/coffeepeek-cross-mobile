package com.coffeepeek.feature.coffee.api

data class CoffeePickerItem(val slug: String, val name: String, val roasterName: String, val weightsGrams: List<Int> = emptyList())
