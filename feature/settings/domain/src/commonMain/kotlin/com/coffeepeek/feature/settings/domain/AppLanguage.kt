package com.coffeepeek.feature.settings.domain

/** Supported application languages; the tags are also the persisted values. English is the default. */
enum class AppLanguage(val languageTag: String) {
    ENGLISH("en"),
    RUSSIAN("ru"),
    BELARUSIAN("be"),
}
