package com.coffeepeek.feature.discovery.api

/** Shared catalog display contract. Unknown methods remain after the supported eight, without losing their IDs. */
fun brewMethodDisplayOrder(value: String): Int = when (value.trim().lowercase().replace('_', '-')) {
    "espresso", "эспрессо", "эспрэса" -> 0
    "batch", "batch-brew", "batch-drip", "batch brew", "фильтр batch", "батч-брю" -> 1
    "v60", "hario-v60", "hario v60", "pour-over", "пуровер" -> 2
    "cold-brew", "cold brew", "колд брю", "халоднае заварванне" -> 3
    "chemex", "кемекс" -> 4
    "aeropress", "аэропресс", "аэрапрэс" -> 5
    "moka", "moka-pot", "moka pot", "гейзерная кофеварка", "гейзерная кававарка" -> 6
    "cezve", "cezve-turkish-coffee", "cezve (turkish coffee)", "turkish coffee", "турка", "джезва" -> 7
    else -> Int.MAX_VALUE
}
